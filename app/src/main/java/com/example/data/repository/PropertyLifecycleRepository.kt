package com.example.data.repository

import com.example.data.auth.ForbiddenException
import com.example.data.auth.UnauthorizedException
import com.example.data.local.InteractionDao
import com.example.data.local.PropertyDao
import com.example.data.local.SecurityDao
import com.example.data.local.UserDao
import com.example.data.model.ContractStatus
import com.example.data.model.Notification
import com.example.data.model.NotificationType
import com.example.data.model.Property
import com.example.data.model.PropertyChangeLog
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyWithDetails
import com.example.data.model.SecurityAuditLog
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Moteur métier dédié au cycle de vie des annonces immobilières MadaImmo :
 * - Finalisation de vente (SOLD) et de location (RENTED) avec archivage automatique
 * - Archivage manuel (ARCHIVED) sans suppression des données ni des dossiers juridiques
 * - Contrôle d'accès strict par rôle (ADMIN / OWNER / AGENT / USER)
 * - Réactivation conditionnelle (interdite pour SOLD, conditionnée à la fin de bail pour RENTED, soumise à vérification pour ARCHIVED)
 */
class PropertyLifecycleRepository(
    private val userDao: UserDao,
    private val propertyDao: PropertyDao,
    private val interactionDao: InteractionDao,
    private val securityDao: SecurityDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit
) {

    suspend fun markPropertyAsSold(
        actorUserId: Long,
        propertyId: Long,
        finalPrice: Double? = null,
        transactionDate: Long? = null,
        reason: String? = null
    ): Result<Property> = finalizeTransaction(
        actorUserId = actorUserId,
        propertyId = propertyId,
        targetStatus = PropertyStatus.SOLD,
        finalizedType = TransactionType.SALE,
        finalPrice = finalPrice,
        transactionDate = transactionDate,
        reason = reason
    )

    suspend fun markPropertyAsRented(
        actorUserId: Long,
        propertyId: Long,
        finalPrice: Double? = null,
        transactionDate: Long? = null,
        reason: String? = null
    ): Result<Property> = finalizeTransaction(
        actorUserId = actorUserId,
        propertyId = propertyId,
        targetStatus = PropertyStatus.RENTED,
        finalizedType = TransactionType.RENT,
        finalPrice = finalPrice,
        transactionDate = transactionDate,
        reason = reason
    )

    private suspend fun finalizeTransaction(
        actorUserId: Long,
        propertyId: Long,
        targetStatus: PropertyStatus,
        finalizedType: TransactionType,
        finalPrice: Double?,
        transactionDate: Long?,
        reason: String?
    ): Result<Property> = withContext(Dispatchers.IO) {
        val actionKey = if (targetStatus == PropertyStatus.SOLD) "MARK_SOLD" else "MARK_RENTED"
        val resourcePath = "/api/properties/$propertyId/${if (targetStatus == PropertyStatus.SOLD) "sold" else "rented"}"

        val authResult = authorizeManager(actorUserId, propertyId, actionKey, resourcePath)
        val (actor, existing) = authResult.getOrElse { return@withContext Result.failure(it) }

        if (existing.status == PropertyStatus.SOLD) {
            return@withContext Result.failure(
                IllegalStateException("Ce bien est déjà marqué comme vendu.")
            )
        }
        if (targetStatus == PropertyStatus.RENTED && existing.status == PropertyStatus.RENTED) {
            return@withContext Result.failure(
                IllegalStateException("Ce bien est déjà marqué comme loué.")
            )
        }
        if (finalPrice != null && finalPrice <= 0.0) {
            return@withContext Result.failure(
                IllegalArgumentException("Le prix final de transaction doit être supérieur à zéro.")
            )
        }

        val now = System.currentTimeMillis()
        val effectiveTxDate = transactionDate ?: now
        val effectiveFinalPrice = finalPrice?.takeIf { it > 0.0 } ?: existing.price
        val defaultReason = if (targetStatus == PropertyStatus.SOLD) "Bien vendu" else "Bien loué"
        val effectiveReason = reason?.trim()?.takeIf { it.isNotBlank() } ?: defaultReason

        val updatedProperty = existing.copy(
            status = targetStatus,
            transactionType = finalizedType,
            finalizedTransactionType = finalizedType,
            finalPrice = effectiveFinalPrice,
            transactionDate = effectiveTxDate,
            archivedAt = now,
            archivedReason = effectiveReason,
            rejectionReason = null,
            updatedAt = now
        )

        val formattedFinal = CurrencyFormatter.formatPrice(effectiveFinalPrice, finalizedType, existing.currency)
        val formattedTxDate = formatDateLabel(effectiveTxDate)
        val logActionType = if (targetStatus == PropertyStatus.SOLD) "VENTE_FINALISEE" else "LOCATION_FINALISEE"
        val logDescription = if (targetStatus == PropertyStatus.SOLD) {
            "Bien marqué comme vendu le $formattedTxDate au prix final de $formattedFinal et déplacé vers les Archives ($effectiveReason)."
        } else {
            "Bien marqué comme loué le $formattedTxDate au loyer final de $formattedFinal et déplacé vers les Archives ($effectiveReason)."
        }

        runInTransaction {
            propertyDao.updateProperty(updatedProperty)
            interactionDao.insertChangeLog(
                PropertyChangeLog(
                    propertyId = existing.id,
                    propertyTitle = existing.title,
                    authorName = actor.fullName,
                    authorRole = actor.role.name,
                    actionType = logActionType,
                    description = logDescription,
                    oldValue = existing.status.name,
                    newValue = targetStatus.name,
                    timestamp = now
                )
            )
            notifyLifecycleStakeholders(
                actor = actor,
                property = updatedProperty,
                title = if (targetStatus == PropertyStatus.SOLD) "Bien vendu et archivé" else "Bien loué et archivé",
                message = "L'annonce « ${existing.title} » a été retirée des résultats publics et archivée ($effectiveReason • $formattedFinal)."
            )
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = if (targetStatus == PropertyStatus.SOLD) "PROPERTY_MARKED_SOLD" else "PROPERTY_MARKED_RENTED",
                    resource = resourcePath,
                    statusCode = 200,
                    details = "$logDescription (Acteur ID=${actor.id})",
                    isThreat = false
                )
            )
        }

        Result.success(updatedProperty)
    }

    suspend fun archivePropertyManually(
        actorUserId: Long,
        propertyId: Long,
        reason: String? = null
    ): Result<Property> = withContext(Dispatchers.IO) {
        val resourcePath = "/api/properties/$propertyId/archive"
        val authResult = authorizeManager(actorUserId, propertyId, "ARCHIVE_MANUAL", resourcePath)
        val (actor, existing) = authResult.getOrElse { return@withContext Result.failure(it) }

        if (existing.status == PropertyStatus.SOLD || existing.status == PropertyStatus.RENTED) {
            return@withContext Result.failure(
                IllegalStateException("Ce bien est déjà archivé sous le statut ${existing.status.label}.")
            )
        }
        if (existing.status == PropertyStatus.ARCHIVED) {
            return@withContext Result.failure(
                IllegalStateException("Cette annonce est déjà archivée.")
            )
        }

        val now = System.currentTimeMillis()
        val effectiveReason = reason?.trim()?.takeIf { it.isNotBlank() } ?: "Archivage manuel"
        val updatedProperty = existing.copy(
            status = PropertyStatus.ARCHIVED,
            archivedAt = now,
            archivedReason = effectiveReason,
            updatedAt = now
        )

        runInTransaction {
            propertyDao.updateProperty(updatedProperty)
            interactionDao.insertChangeLog(
                PropertyChangeLog(
                    propertyId = existing.id,
                    propertyTitle = existing.title,
                    authorName = actor.fullName,
                    authorRole = actor.role.name,
                    actionType = "ARCHIVAGE_MANUEL",
                    description = "Annonce archivée manuellement et retirée de l'affichage public ($effectiveReason). Données et dossier juridique conservés.",
                    oldValue = existing.status.name,
                    newValue = PropertyStatus.ARCHIVED.name,
                    timestamp = now
                )
            )
            notifyLifecycleStakeholders(
                actor = actor,
                property = updatedProperty,
                title = "Annonce archivée",
                message = "L'annonce « ${existing.title} » a été archivée manuellement ($effectiveReason)."
            )
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "PROPERTY_ARCHIVED_MANUALLY",
                    resource = resourcePath,
                    statusCode = 200,
                    details = "Archivage manuel du bien ID=$propertyId par ${actor.role.name} ID=${actor.id}. Motif : $effectiveReason",
                    isThreat = false
                )
            )
        }

        Result.success(updatedProperty)
    }

    suspend fun reactivateProperty(
        actorUserId: Long,
        propertyId: Long,
        confirmEndOfRental: Boolean = false,
        confirmAvailabilityChecked: Boolean = false,
        verificationNote: String = ""
    ): Result<Property> = withContext(Dispatchers.IO) {
        val resourcePath = "/api/properties/$propertyId/reactivate"
        val authResult = authorizeManager(actorUserId, propertyId, "REACTIVATE_PROPERTY", resourcePath)
        val (actor, existing) = authResult.getOrElse { return@withContext Result.failure(it) }

        if (existing.status == PropertyStatus.SOLD) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "REACTIVATE_SOLD_BLOCKED",
                    resource = resourcePath,
                    statusCode = 409,
                    details = "Réactivation refusée : un bien vendu (ID=$propertyId) ne peut pas être republié automatiquement.",
                    isThreat = false
                )
            )
            return@withContext Result.failure(
                IllegalStateException("Un bien vendu ne peut pas être republié automatiquement.")
            )
        }

        if (existing.status == PropertyStatus.RENTED && (!confirmEndOfRental || !confirmAvailabilityChecked)) {
            return@withContext Result.failure(
                IllegalArgumentException("Confirmation de fin de location et vérification de disponibilité requises pour réactiver un bien loué.")
            )
        }

        if (existing.status == PropertyStatus.ARCHIVED && !confirmAvailabilityChecked) {
            return@withContext Result.failure(
                IllegalArgumentException("Veuillez confirmer la vérification préalable avant de réactiver cette annonce archivée.")
            )
        }

        if (existing.status !in listOf(PropertyStatus.ARCHIVED, PropertyStatus.RENTED, PropertyStatus.RESERVED)) {
            return@withContext Result.failure(
                IllegalStateException("Réactivation impossible depuis le statut ${existing.status.label}.")
            )
        }

        // Respect strict de la modération : seul ADMIN publie directement en PUBLISHED.
        // Un OWNER/AGENT soumet à nouveau l'annonce en PENDING pour validation administrative.
        val targetStatus = if (actor.role == UserRole.ADMIN) PropertyStatus.PUBLISHED else PropertyStatus.PENDING
        val now = System.currentTimeMillis()

        val previousSummary = buildString {
            append("Ancien statut : ${existing.status.label}")
            existing.formattedFinalPrice?.let { append(" • Dernier montant : $it") }
            existing.transactionDate?.let { append(" (${formatDateLabel(it)})") }
            val cleanNote = verificationNote.trim()
            if (cleanNote.isNotBlank()) append(" • Note : $cleanNote")
        }

        val updatedProperty = existing.copy(
            status = targetStatus,
            archivedAt = null,
            archivedReason = null,
            transactionDate = null,
            finalPrice = null,
            finalizedTransactionType = null,
            rejectionReason = null,
            updatedAt = now
        )

        runInTransaction {
            if (existing.status == PropertyStatus.RENTED) {
                interactionDao.updateContractsStatusForProperty(
                    propertyId = existing.id,
                    contractType = TransactionType.RENT,
                    newStatus = ContractStatus.COMPLETED
                )
            }
            propertyDao.updateProperty(updatedProperty)
            interactionDao.insertChangeLog(
                PropertyChangeLog(
                    propertyId = existing.id,
                    propertyTitle = existing.title,
                    authorName = actor.fullName,
                    authorRole = actor.role.name,
                    actionType = "REACTIVATION",
                    description = "Réactivation demandée après vérification ($previousSummary). Nouveau statut : ${targetStatus.label}.",
                    oldValue = existing.status.name,
                    newValue = targetStatus.name,
                    timestamp = now
                )
            )
            notifyLifecycleStakeholders(
                actor = actor,
                property = updatedProperty,
                title = if (targetStatus == PropertyStatus.PUBLISHED) "Annonce réactivée et publiée" else "Réactivation soumise à modération",
                message = if (targetStatus == PropertyStatus.PUBLISHED) {
                    "L'annonce « ${existing.title} » a été réactivée et est de nouveau visible publiquement."
                } else {
                    "L'annonce « ${existing.title} » a été réactivée et transmise à l'administrateur pour validation finale."
                }
            )
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "PROPERTY_REACTIVATED",
                    resource = resourcePath,
                    statusCode = 200,
                    details = "Bien ID=$propertyId réactivé de ${existing.status.name} vers ${targetStatus.name} par ${actor.role.name} ID=${actor.id}.",
                    isThreat = false
                )
            )
        }

        Result.success(updatedProperty)
    }

    fun getArchivedPropertiesForActor(actorUser: User?): Flow<List<PropertyWithDetails>> {
        if (actorUser == null || actorUser.role == UserRole.USER || actorUser.isSuspended) {
            return flowOf(emptyList())
        }
        if (actorUser.role != UserRole.ADMIN && !actorUser.isApproved) {
            return flowOf(emptyList())
        }

        val archivedPropsFlow = when (actorUser.role) {
            UserRole.ADMIN -> propertyDao.getArchivedProperties()
            UserRole.OWNER -> propertyDao.getArchivedPropertiesByOwner(actorUser.id)
            UserRole.AGENT -> propertyDao.getArchivedPropertiesByAgent(actorUser.id)
            UserRole.USER -> return flowOf(emptyList())
        }

        return combine(
            archivedPropsFlow,
            propertyDao.getAllPropertyImages(),
            userDao.getAllUsers()
        ) { properties, allImages, users ->
            val imagesByProp = allImages.groupBy { it.propertyId }
            val usersById = users.associateBy { it.id }
            properties.map { prop ->
                PropertyWithDetails(
                    property = prop,
                    images = imagesByProp[prop.id].orEmpty(),
                    owner = usersById[prop.ownerId],
                    agent = prop.managedByAgentId?.let { usersById[it] }
                )
            }
        }.flowOn(Dispatchers.IO)
    }

    suspend fun canActorAccessArchive(actorUserId: Long, propertyId: Long): Result<PropertyWithDetails> =
        withContext(Dispatchers.IO) {
            val resourcePath = "/api/archives/$propertyId"
            val authResult = authorizeManager(actorUserId, propertyId, "READ_ARCHIVE", resourcePath)
            val (_, prop) = authResult.getOrElse { return@withContext Result.failure(it) }
            if (!prop.isArchivedLifecycle) {
                return@withContext Result.failure(IllegalStateException("Ce bien ne figure pas dans les archives."))
            }
            val images = propertyDao.getImagesForPropertySync(prop.id)
            val owner = userDao.getUserByIdSync(prop.ownerId)
            val agent = prop.managedByAgentId?.let { userDao.getUserByIdSync(it) }
            Result.success(
                PropertyWithDetails(
                    property = prop,
                    images = images,
                    owner = owner,
                    agent = agent
                )
            )
        }

    private suspend fun authorizeManager(
        actorUserId: Long,
        propertyId: Long,
        action: String,
        resource: String
    ): Result<Pair<User, Property>> {
        if (actorUserId <= 0L) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = null,
                    userEmail = null,
                    userRole = "ANONYMOUS",
                    action = "UNAUTHORIZED_$action",
                    resource = resource,
                    statusCode = 401,
                    details = "Tentative anonyme d'accès/action sur le bien ID=$propertyId.",
                    isThreat = true
                )
            )
            return Result.failure(UnauthorizedException("Authentification requise pour effectuer cette action."))
        }

        val actor = userDao.getUserByIdSync(actorUserId)
        if (actor == null) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actorUserId,
                    userEmail = null,
                    userRole = "UNKNOWN",
                    action = "UNAUTHORIZED_$action",
                    resource = resource,
                    statusCode = 401,
                    details = "Utilisateur ID=$actorUserId introuvable pour l'action $action sur bien ID=$propertyId.",
                    isThreat = true
                )
            )
            return Result.failure(UnauthorizedException("Session utilisateur invalide."))
        }

        if (actor.isSuspended) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "SUSPENDED_$action",
                    resource = resource,
                    statusCode = 403,
                    details = "Compte suspendu (${actor.email}) bloqué pour l'action $action.",
                    isThreat = true
                )
            )
            return Result.failure(ForbiddenException("Compte suspendu : action refusée.", 403, actor.role))
        }

        if (actor.role == UserRole.USER) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "FORBIDDEN_$action",
                    resource = resource,
                    statusCode = 403,
                    details = "Utilisateur standard (${actor.email}) non autorisé à gérer les archives ou statuts.",
                    isThreat = true
                )
            )
            return Result.failure(
                ForbiddenException("Accès refusé : les utilisateurs standards ne gèrent pas les archives privées.", 403, actor.role)
            )
        }

        if (actor.role != UserRole.ADMIN && !actor.isApproved) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "UNAPPROVED_$action",
                    resource = resource,
                    statusCode = 403,
                    details = "Compte professionnel non approuvé (${actor.email}) bloqué pour $action.",
                    isThreat = true
                )
            )
            return Result.failure(
                ForbiddenException("Votre compte professionnel doit être approuvé par l'administrateur.", 403, actor.role)
            )
        }

        val property = propertyDao.getPropertyByIdSync(propertyId)
            ?: return Result.failure(IllegalArgumentException("Bien introuvable."))

        val hasAccess = when (actor.role) {
            UserRole.ADMIN -> true
            UserRole.OWNER -> property.ownerId == actor.id
            UserRole.AGENT -> property.managedByAgentId == actor.id
            UserRole.USER -> false
        }

        if (!hasAccess) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "FORBIDDEN_$action",
                    resource = resource,
                    statusCode = 403,
                    details = "Tentative non autorisée sur le bien ID=$propertyId par ${actor.role.name} ID=${actor.id}.",
                    isThreat = true
                )
            )
            return Result.failure(
                ForbiddenException("Action non autorisée : vous n'êtes pas gestionnaire de ce bien.", 403, actor.role)
            )
        }

        return Result.success(actor to property)
    }

    private suspend fun notifyLifecycleStakeholders(
        actor: User,
        property: Property,
        title: String,
        message: String
    ) {
        val recipients = linkedSetOf(property.ownerId)
        property.managedByAgentId?.let { recipients.add(it) }
        recipients.forEach { recipientId ->
            if (recipientId != actor.id || actor.role != UserRole.ADMIN) {
                interactionDao.insertNotification(
                    Notification(
                        userId = recipientId,
                        title = title,
                        message = message,
                        type = NotificationType.PROPERTY_STATUS,
                        relatedEntityId = property.id
                    )
                )
            }
        }
    }

    private fun formatDateLabel(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE)
        return sdf.format(Date(timestamp))
    }
}
