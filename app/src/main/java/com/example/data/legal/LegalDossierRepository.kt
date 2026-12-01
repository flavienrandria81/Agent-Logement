package com.example.data.legal

import com.example.data.auth.ForbiddenException
import com.example.data.auth.UnauthorizedException
import com.example.data.local.InteractionDao
import com.example.data.local.LegalDocumentDao
import com.example.data.local.PropertyDao
import com.example.data.local.SecurityDao
import com.example.data.local.UserDao
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentVerification
import com.example.data.model.DocumentVerificationHistory
import com.example.data.model.DocumentVerificationStatus
import com.example.data.model.LegalDossierPublicSummary
import com.example.data.model.LegalDossierSummaryItem
import com.example.data.model.LegalTenureRegime
import com.example.data.model.Notification
import com.example.data.model.NotificationType
import com.example.data.model.Property
import com.example.data.model.PropertyDocument
import com.example.data.model.PropertyLegalDossierDetail
import com.example.data.model.PropertyLegalProfile
import com.example.data.model.PropertyLegalRequirement
import com.example.data.model.SecureDocumentContent
import com.example.data.model.SecurityAuditLog
import com.example.data.model.User
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Repository sécurisé gérant les dossiers juridiques immobiliers de MadaImmo :
 * - Contrôle d'autorisation strict par rôle & propriété (OWNER, AGENT mandaté, ADMIN)
 * - Stockage strictement privé interne (jamais d'URL publique ni d'accès non authentifié)
 * - Validation réelle des fichiers (extension, MIME, signature magique, taille, SHA-256)
 * - Journalisation complète des accès, modifications, refus et tentatives d'intrusion
 */
class LegalDossierRepository(
    private val userDao: UserDao,
    private val propertyDao: PropertyDao,
    private val interactionDao: InteractionDao,
    private val securityDao: SecurityDao,
    private val legalDocumentDao: LegalDocumentDao,
    private val privateStorageRootDir: File,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    init {
        if (!privateStorageRootDir.exists()) {
            privateStorageRootDir.mkdirs()
        }
    }

    suspend fun ensureCategoriesSeeded() = withContext(Dispatchers.IO) {
        val existing = legalDocumentDao.getAllCategoriesSync()
        val defaults = LegalDossierEngine.defaultCatalogCategories()
        val existingCodes = existing.map { it.code }.toSet()
        val missing = defaults.filter { it.code !in existingCodes }
        if (missing.isNotEmpty()) {
            legalDocumentDao.insertCategoriesIgnore(missing)
        }
    }

    fun getAllCategories(): Flow<List<DocumentCategory>> =
        legalDocumentDao.getAllCategories().flowOn(Dispatchers.IO)

    fun getPublicSummaryForProperty(propertyId: Long): Flow<LegalDossierPublicSummary?> {
        return combine(
            propertyDao.getPropertyById(propertyId),
            legalDocumentDao.getAllCategories(),
            legalDocumentDao.getAllLegalProfiles(),
            legalDocumentDao.getRequirementsForProperty(propertyId),
            legalDocumentDao.getActiveDocumentsForProperty(propertyId),
            legalDocumentDao.getVerificationsForProperty(propertyId)
        ) { args ->
            val prop = args[0] as Property? ?: return@combine null
            @Suppress("UNCHECKED_CAST")
            val categories = (args[1] as List<DocumentCategory>).ifEmpty { LegalDossierEngine.defaultCatalogCategories() }
            @Suppress("UNCHECKED_CAST")
            val profiles = args[2] as List<PropertyLegalProfile>
            @Suppress("UNCHECKED_CAST")
            val reqs = args[3] as List<PropertyLegalRequirement>
            @Suppress("UNCHECKED_CAST")
            val docs = args[4] as List<PropertyDocument>
            @Suppress("UNCHECKED_CAST")
            val verifs = args[5] as List<DocumentVerification>

            val detail = LegalDossierEngine.assembleDossierDetail(
                property = prop,
                owner = null,
                agent = null,
                categories = categories,
                storedProfile = profiles.firstOrNull { it.propertyId == prop.id },
                storedRequirements = reqs,
                activeDocuments = docs,
                verifications = verifs,
                usersById = emptyMap(),
                history = emptyList(),
                nowMillis = clock()
            )
            LegalDossierEngine.toPublicSummary(detail)
        }.flowOn(Dispatchers.IO)
    }

    fun getAuthorizedDossierForProperty(
        propertyId: Long,
        actorUserId: Long?
    ): Flow<PropertyLegalDossierDetail?> {
        if (actorUserId == null || actorUserId <= 0L) return flowOf(null)
        return combine(
            userDao.getUserById(actorUserId),
            propertyDao.getPropertyById(propertyId),
            userDao.getAllUsers(),
            legalDocumentDao.getAllCategories(),
            legalDocumentDao.getAllLegalProfiles(),
            legalDocumentDao.getRequirementsForProperty(propertyId),
            legalDocumentDao.getActiveDocumentsForProperty(propertyId),
            legalDocumentDao.getVerificationsForProperty(propertyId),
            legalDocumentDao.getHistoryForProperty(propertyId)
        ) { args ->
            val actor = args[0] as User? ?: return@combine null
            val prop = args[1] as Property? ?: return@combine null
            if (!canViewOrManageDossier(actor, prop)) return@combine null

            @Suppress("UNCHECKED_CAST")
            val users = args[2] as List<User>
            val usersById = users.associateBy { it.id }
            @Suppress("UNCHECKED_CAST")
            val categories = (args[3] as List<DocumentCategory>).ifEmpty { LegalDossierEngine.defaultCatalogCategories() }
            @Suppress("UNCHECKED_CAST")
            val profiles = args[4] as List<PropertyLegalProfile>
            @Suppress("UNCHECKED_CAST")
            val reqs = args[5] as List<PropertyLegalRequirement>
            @Suppress("UNCHECKED_CAST")
            val docs = args[6] as List<PropertyDocument>
            @Suppress("UNCHECKED_CAST")
            val verifs = args[7] as List<DocumentVerification>
            @Suppress("UNCHECKED_CAST")
            val history = args[8] as List<DocumentVerificationHistory>

            LegalDossierEngine.assembleDossierDetail(
                property = prop,
                owner = usersById[prop.ownerId],
                agent = prop.managedByAgentId?.let { usersById[it] },
                categories = categories,
                storedProfile = profiles.firstOrNull { it.propertyId == prop.id },
                storedRequirements = reqs,
                activeDocuments = docs,
                verifications = verifs,
                usersById = usersById,
                history = history,
                nowMillis = clock()
            )
        }.flowOn(Dispatchers.IO)
    }

    fun getDossierSummariesForActor(actorUserId: Long?): Flow<List<LegalDossierSummaryItem>> {
        if (actorUserId == null || actorUserId <= 0L) return flowOf(emptyList())
        return combine(
            userDao.getUserById(actorUserId),
            propertyDao.getAllProperties(),
            userDao.getAllUsers(),
            legalDocumentDao.getAllCategories(),
            legalDocumentDao.getAllLegalProfiles(),
            legalDocumentDao.getAllRequirements(),
            legalDocumentDao.getAllActiveDocuments(),
            legalDocumentDao.getAllVerifications()
        ) { args ->
            val actor = args[0] as User? ?: return@combine emptyList()
            if (actor.role == UserRole.USER || actor.isSuspended) return@combine emptyList()
            if (actor.role != UserRole.ADMIN && !actor.isApproved) return@combine emptyList()

            @Suppress("UNCHECKED_CAST")
            val allProps = args[1] as List<Property>
            @Suppress("UNCHECKED_CAST")
            val users = args[2] as List<User>
            val usersById = users.associateBy { it.id }
            @Suppress("UNCHECKED_CAST")
            val categories = (args[3] as List<DocumentCategory>).ifEmpty { LegalDossierEngine.defaultCatalogCategories() }
            @Suppress("UNCHECKED_CAST")
            val profilesByProp = (args[4] as List<PropertyLegalProfile>).associateBy { it.propertyId }
            @Suppress("UNCHECKED_CAST")
            val reqsByProp = (args[5] as List<PropertyLegalRequirement>).groupBy { it.propertyId }
            @Suppress("UNCHECKED_CAST")
            val docsByProp = (args[6] as List<PropertyDocument>).groupBy { it.propertyId }
            @Suppress("UNCHECKED_CAST")
            val verifsByProp = (args[7] as List<DocumentVerification>).groupBy { it.propertyId }

            val visibleProps = when (actor.role) {
                UserRole.ADMIN -> allProps
                UserRole.OWNER -> allProps.filter { it.ownerId == actor.id }
                UserRole.AGENT -> allProps.filter { it.managedByAgentId == actor.id }
                UserRole.USER -> emptyList()
            }

            val now = clock()
            visibleProps.map { prop ->
                val detail = LegalDossierEngine.assembleDossierDetail(
                    property = prop,
                    owner = usersById[prop.ownerId],
                    agent = prop.managedByAgentId?.let { usersById[it] },
                    categories = categories,
                    storedProfile = profilesByProp[prop.id],
                    storedRequirements = reqsByProp[prop.id].orEmpty(),
                    activeDocuments = docsByProp[prop.id].orEmpty(),
                    verifications = verifsByProp[prop.id].orEmpty(),
                    usersById = usersById,
                    history = emptyList(),
                    nowMillis = now
                )
                LegalDossierEngine.toSummaryItem(detail)
            }.sortedByDescending { it.lastUpdatedAt }
        }.flowOn(Dispatchers.IO)
    }

    suspend fun getDossierDetailSync(
        propertyId: Long,
        actorUserId: Long?
    ): Result<PropertyLegalDossierDetail> = withContext(Dispatchers.IO) {
        val authRes = requireAuthorizedDossierActor(
            actorUserId = actorUserId,
            propertyId = propertyId,
            action = "CONSULT_LEGAL_DOSSIER"
        )
        val (actor, property) = authRes.getOrElse { return@withContext Result.failure(it) }

        ensureCategoriesSeeded()
        val categories = legalDocumentDao.getAllCategoriesSync()
        val profile = legalDocumentDao.getLegalProfileForPropertySync(propertyId)
        val reqs = legalDocumentDao.getRequirementsForPropertySync(propertyId)
        val docs = legalDocumentDao.getActiveDocumentsForPropertySync(propertyId)
        val verifs = legalDocumentDao.getVerificationsForPropertySync(propertyId)
        val history = legalDocumentDao.getHistoryForPropertySync(propertyId)
        val owner = userDao.getUserByIdSync(property.ownerId)
        val agent = property.managedByAgentId?.let { userDao.getUserByIdSync(it) }

        val userIds = buildSet {
            add(property.ownerId)
            property.managedByAgentId?.let { add(it) }
            docs.mapNotNullTo(this) { it.uploadedByUserId }
            add(actor.id)
        }
        val usersMap = userIds.mapNotNull { uid -> userDao.getUserByIdSync(uid)?.let { uid to it } }.toMap()

        Result.success(
            LegalDossierEngine.assembleDossierDetail(
                property = property,
                owner = owner,
                agent = agent,
                categories = categories,
                storedProfile = profile,
                storedRequirements = reqs,
                activeDocuments = docs,
                verifications = verifs,
                usersById = usersMap,
                history = history,
                nowMillis = clock()
            )
        )
    }

    suspend fun updatePropertyLegalProfile(
        actorUserId: Long?,
        propertyId: Long,
        tenureRegime: LegalTenureRegime,
        isCoOwnership: Boolean,
        isExistingConstruction: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val (actor, property) = requireAuthorizedDossierActor(
            actorUserId = actorUserId,
            propertyId = propertyId,
            action = "UPDATE_LEGAL_PROFILE"
        ).getOrElse { return@withContext Result.failure(it) }

        ensureCategoriesSeeded()
        val now = clock()
        val profile = PropertyLegalProfile(
            propertyId = propertyId,
            tenureRegime = tenureRegime,
            isCoOwnership = isCoOwnership,
            isExistingConstruction = isExistingConstruction,
            updatedByUserId = actor.id,
            updatedAt = now
        )
        legalDocumentDao.upsertLegalProfile(profile)

        // Réactualise uniquement les exigences n'ayant pas été explicitement demandées par un admin
        val existingReqs = legalDocumentDao.getRequirementsForPropertySync(propertyId).associateBy { it.categoryCode }
        val updatedReqs = legalDocumentDao.getAllCategoriesSync().map { cat ->
            val computed = LegalDossierEngine.defaultRequirementForCategory(property, profile, cat.code)
            val prev = existingReqs[cat.code]
            if (prev != null && prev.requestedByAdmin) {
                prev.copy(isApplicable = true, isRequired = true, updatedAt = now)
            } else {
                computed.copy(id = prev?.id ?: 0L, updatedAt = now)
            }
        }
        legalDocumentDao.upsertRequirements(updatedReqs)

        legalDocumentDao.insertHistory(
            DocumentVerificationHistory(
                propertyId = propertyId,
                categoryCode = "DOSSIER_PROFILE",
                actorUserId = actor.id,
                actorName = actor.fullName,
                actorRole = actor.role.name,
                action = "CONFIG_UPDATED",
                comment = "Statut juridique configuré : ${tenureRegime.label}" +
                    if (isCoOwnership) " • Copropriété" else "",
                timestamp = now
            )
        )
        Result.success(Unit)
    }

    suspend fun updateCategoryApplicability(
        actorUserId: Long?,
        propertyId: Long,
        categoryCode: String,
        isApplicable: Boolean,
        isRequired: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val (actor, property) = requireAuthorizedDossierActor(
            actorUserId = actorUserId,
            propertyId = propertyId,
            action = "UPDATE_CATEGORY_APPLICABILITY"
        ).getOrElse { return@withContext Result.failure(it) }

        ensureCategoriesSeeded()
        val category = legalDocumentDao.getCategoryByCode(categoryCode)
            ?: return@withContext Result.failure(IllegalArgumentException("Catégorie de document inconnue : $categoryCode"))

        val profile = legalDocumentDao.getLegalProfileForPropertySync(propertyId)
            ?: LegalDossierEngine.defaultProfileForProperty(property)
        val existing = legalDocumentDao.getRequirementSync(propertyId, categoryCode)
            ?: LegalDossierEngine.defaultRequirementForCategory(property, profile, categoryCode)

        if (existing.requestedByAdmin && !isApplicable && actor.role != UserRole.ADMIN) {
            return@withContext Result.failure(
                ForbiddenException("Ce document a été expressément exigé par l'administration et ne peut pas être désactivé.")
            )
        }

        val now = clock()
        legalDocumentDao.upsertRequirement(
            existing.copy(
                isApplicable = isApplicable,
                isRequired = if (isApplicable) isRequired else false,
                requestedByAdmin = if (actor.role == UserRole.ADMIN && !isApplicable) false else existing.requestedByAdmin,
                updatedAt = now
            )
        )

        legalDocumentDao.insertHistory(
            DocumentVerificationHistory(
                propertyId = propertyId,
                categoryCode = categoryCode,
                actorUserId = actor.id,
                actorName = actor.fullName,
                actorRole = actor.role.name,
                action = "CONFIG_UPDATED",
                comment = "${category.label} : ${if (isApplicable) if (isRequired) "Obligatoire" else "Optionnel" else "Non applicable"}",
                timestamp = now
            )
        )
        Result.success(Unit)
    }

    suspend fun uploadOrReplaceDocument(
        actorUserId: Long?,
        propertyId: Long,
        categoryCode: String,
        originalFileName: String,
        declaredMimeType: String?,
        fileBytes: ByteArray,
        title: String,
        description: String,
        issuedAt: Long,
        expiresAt: Long?
    ): Result<PropertyDocument> = withContext(Dispatchers.IO) {
        val (actor, property) = requireAuthorizedDossierActor(
            actorUserId = actorUserId,
            propertyId = propertyId,
            action = "UPLOAD_LEGAL_DOCUMENT"
        ).getOrElse { return@withContext Result.failure(it) }

        ensureCategoriesSeeded()
        val category = legalDocumentDao.getCategoryByCode(categoryCode)
            ?: return@withContext Result.failure(IllegalArgumentException("Catégorie juridique inconnue : $categoryCode"))

        if (issuedAt <= 0L) {
            return@withContext Result.failure(IllegalArgumentException("La date d'émission du document est obligatoire."))
        }
        if (expiresAt != null && expiresAt < issuedAt) {
            return@withContext Result.failure(
                IllegalArgumentException("La date d'expiration doit être postérieure à la date d'émission.")
            )
        }

        val validated = LegalDocumentSecurityValidator.validateFilePayload(
            originalFileName = originalFileName,
            declaredMimeType = declaredMimeType,
            bytes = fileBytes
        ).getOrElse { err ->
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "INVALID_LEGAL_FILE_REJECTED",
                    resource = "/legal/properties/$propertyId/$categoryCode",
                    statusCode = 400,
                    details = "Fichier rejeté ($originalFileName) : ${err.message}",
                    isThreat = true
                )
            )
            return@withContext Result.failure(err)
        }

        val now = clock()
        val previousDoc = legalDocumentDao.getActiveDocumentForCategorySync(propertyId, categoryCode)
        val previousVerif = legalDocumentDao.getVerificationSync(propertyId, categoryCode)
        val maxVersion = legalDocumentDao.getMaxVersionForCategorySync(propertyId, categoryCode) ?: 0
        val newVersion = maxVersion + 1

        val uniqueLeafName = "doc_${categoryCode.lowercase()}_v${newVersion}_${UUID.randomUUID().toString().take(8)}.${validated.detectedExtension}"
        val targetFile = LegalDocumentSecurityValidator.resolveConfinedPropertyFile(
            privateRootDir = privateStorageRootDir,
            propertyId = propertyId,
            storedFileName = uniqueLeafName
        )
        targetFile.parentFile?.mkdirs()
        targetFile.writeBytes(validated.bytes)

        // Désactive l'ancienne version si remplacement
        if (previousDoc != null) {
            legalDocumentDao.deactivateActiveDocumentsForCategory(propertyId, categoryCode, now)
            runCatching {
                val oldFile = File(previousDoc.privateStoragePath)
                if (LegalDocumentSecurityValidator.isConfinedPrivatePath(privateStorageRootDir, oldFile.absolutePath) && oldFile.exists()) {
                    oldFile.delete()
                }
            }
        }

        val cleanTitle = title.trim().ifBlank { category.label }
        val newDoc = PropertyDocument(
            propertyId = propertyId,
            categoryCode = categoryCode,
            uploadedByUserId = actor.id,
            title = cleanTitle,
            description = description.trim(),
            fileName = validated.sanitizedFileName,
            mimeType = validated.normalizedMimeType,
            fileSizeBytes = validated.fileSizeBytes,
            sha256Checksum = validated.sha256Checksum,
            privateStoragePath = targetFile.canonicalPath,
            issuedAt = issuedAt,
            expiresAt = expiresAt,
            version = newVersion,
            isActive = true,
            createdAt = now,
            updatedAt = now
        )
        val newDocId = legalDocumentDao.insertDocument(newDoc)
        val savedDoc = newDoc.copy(id = newDocId)

        // S'assurer que la catégorie est marquée applicable
        val req = legalDocumentDao.getRequirementSync(propertyId, categoryCode)
        if (req != null && !req.isApplicable) {
            legalDocumentDao.upsertRequirement(req.copy(isApplicable = true, updatedAt = now))
        }

        val initialStatus = if (expiresAt != null && expiresAt <= now) {
            DocumentVerificationStatus.EXPIRED
        } else {
            DocumentVerificationStatus.PENDING
        }

        legalDocumentDao.upsertVerification(
            DocumentVerification(
                id = previousVerif?.id ?: 0L,
                propertyId = propertyId,
                documentId = newDocId,
                categoryCode = categoryCode,
                status = initialStatus,
                reviewedByAdminId = null,
                rejectionReason = null,
                requestedAdditionalInfo = req?.adminRequestNote,
                verifiedAt = null,
                updatedAt = now
            )
        )

        val actionName = if (previousDoc != null) "REPLACED" else "UPLOADED"
        legalDocumentDao.insertHistory(
            DocumentVerificationHistory(
                propertyId = propertyId,
                documentId = newDocId,
                categoryCode = categoryCode,
                actorUserId = actor.id,
                actorName = actor.fullName,
                actorRole = actor.role.name,
                action = actionName,
                previousStatus = previousVerif?.status ?: DocumentVerificationStatus.MISSING,
                newStatus = initialStatus,
                comment = if (previousDoc != null) {
                    "Remplacement v$newVersion (${validated.sanitizedFileName}) • ${description.trim().ifBlank { cleanTitle }}"
                } else {
                    "Dépôt v$newVersion (${validated.sanitizedFileName}) • ${description.trim().ifBlank { cleanTitle }}"
                },
                timestamp = now
            )
        )

        securityDao.insertLog(
            SecurityAuditLog(
                userId = actor.id,
                userEmail = actor.email,
                userRole = actor.role.name,
                action = "LEGAL_DOCUMENT_$actionName",
                resource = "/legal/properties/$propertyId/$categoryCode/$newDocId",
                statusCode = 200,
                details = "Document privé v$newVersion chiffré/stocké localement (${validated.normalizedMimeType}, ${validated.fileSizeBytes} o) pour '${property.title}'.",
                isThreat = false
            )
        )

        Result.success(savedDoc)
    }

    suspend fun deleteDocument(
        actorUserId: Long?,
        documentId: Long
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val doc = legalDocumentDao.getDocumentByIdSync(documentId)
            ?: return@withContext Result.failure(IllegalArgumentException("Document introuvable."))

        val (actor, _) = requireAuthorizedDossierActor(
            actorUserId = actorUserId,
            propertyId = doc.propertyId,
            action = "DELETE_LEGAL_DOCUMENT"
        ).getOrElse { return@withContext Result.failure(it) }

        val now = clock()
        val prevVerif = legalDocumentDao.getVerificationSync(doc.propertyId, doc.categoryCode)
        legalDocumentDao.deactivateDocumentById(doc.id, now)

        runCatching {
            val file = File(doc.privateStoragePath)
            if (LegalDocumentSecurityValidator.isConfinedPrivatePath(privateStorageRootDir, file.absolutePath) && file.exists()) {
                file.delete()
            }
        }

        legalDocumentDao.upsertVerification(
            DocumentVerification(
                id = prevVerif?.id ?: 0L,
                propertyId = doc.propertyId,
                documentId = null,
                categoryCode = doc.categoryCode,
                status = DocumentVerificationStatus.MISSING,
                reviewedByAdminId = null,
                rejectionReason = null,
                requestedAdditionalInfo = prevVerif?.requestedAdditionalInfo,
                verifiedAt = null,
                updatedAt = now
            )
        )

        legalDocumentDao.insertHistory(
            DocumentVerificationHistory(
                propertyId = doc.propertyId,
                documentId = doc.id,
                categoryCode = doc.categoryCode,
                actorUserId = actor.id,
                actorName = actor.fullName,
                actorRole = actor.role.name,
                action = "DELETED",
                previousStatus = prevVerif?.status ?: DocumentVerificationStatus.PENDING,
                newStatus = DocumentVerificationStatus.MISSING,
                comment = "Document supprimé : ${doc.fileName} (v${doc.version})",
                timestamp = now
            )
        )

        securityDao.insertLog(
            SecurityAuditLog(
                userId = actor.id,
                userEmail = actor.email,
                userRole = actor.role.name,
                action = "LEGAL_DOCUMENT_DELETED",
                resource = "/legal/properties/${doc.propertyId}/documents/${doc.id}",
                statusCode = 200,
                details = "Suppression autorisée du document ${doc.fileName} (catégorie ${doc.categoryCode}).",
                isThreat = false
            )
        )

        Result.success(Unit)
    }

    /**
     * Lecture sécurisée du contenu binaire d'un document confidentiel.
     * Bloque et journalise toute tentative d'accès par un visiteur public ou un tiers non autorisé.
     */
    suspend fun openSecureDocumentContent(
        actorUserId: Long?,
        documentId: Long
    ): Result<SecureDocumentContent> = withContext(Dispatchers.IO) {
        val doc = legalDocumentDao.getDocumentByIdSync(documentId)
            ?: return@withContext Result.failure(IllegalArgumentException("Document juridique introuvable."))

        val (actor, _) = requireAuthorizedDossierActor(
            actorUserId = actorUserId,
            propertyId = doc.propertyId,
            action = "READ_PRIVATE_LEGAL_DOCUMENT"
        ).getOrElse { return@withContext Result.failure(it) }

        if (!LegalDocumentSecurityValidator.isConfinedPrivatePath(privateStorageRootDir, doc.privateStoragePath)) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "BLOCKED_UNCONFINED_DOCUMENT_PATH",
                    resource = "/legal/documents/$documentId",
                    statusCode = 403,
                    details = "Chemin de document hors coffre privé rejeté.",
                    isThreat = true
                )
            )
            return@withContext Result.failure(SecurityException("Chemin de stockage non sécurisé rejeté."))
        }

        val file = File(doc.privateStoragePath)
        if (!file.exists() || !file.isFile) {
            return@withContext Result.failure(IllegalStateException("Le fichier privé n'est plus présent sur l'appareil."))
        }

        val bytes = file.readBytes()
        val now = clock()
        legalDocumentDao.insertHistory(
            DocumentVerificationHistory(
                propertyId = doc.propertyId,
                documentId = doc.id,
                categoryCode = doc.categoryCode,
                actorUserId = actor.id,
                actorName = actor.fullName,
                actorRole = actor.role.name,
                action = "VIEWED",
                comment = "Consultation sécurisée de ${doc.fileName}",
                timestamp = now
            )
        )
        securityDao.insertLog(
            SecurityAuditLog(
                userId = actor.id,
                userEmail = actor.email,
                userRole = actor.role.name,
                action = "LEGAL_DOCUMENT_VIEWED",
                resource = "/legal/properties/${doc.propertyId}/documents/${doc.id}",
                statusCode = 200,
                details = "Consultation sécurisée par ${actor.role.name} (${actor.email}).",
                isThreat = false
            )
        )

        Result.success(SecureDocumentContent(document = doc, bytes = bytes))
    }

    suspend fun approveDocument(
        adminUserId: Long?,
        propertyId: Long,
        categoryCode: String,
        adminNotes: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val admin = requireAdminActor(
            actorUserId = adminUserId,
            resource = "/admin/legal/properties/$propertyId/$categoryCode/approve",
            action = "APPROVE_LEGAL_DOCUMENT"
        ).getOrElse { return@withContext Result.failure(it) }

        val property = propertyDao.getPropertyByIdSync(propertyId)
            ?: return@withContext Result.failure(IllegalArgumentException("Bien immobilier introuvable."))
        val doc = legalDocumentDao.getActiveDocumentForCategorySync(propertyId, categoryCode)
            ?: return@withContext Result.failure(IllegalStateException("Aucun document actif déposé pour cette catégorie."))

        val now = clock()
        if (doc.expiresAt != null && doc.expiresAt <= now) {
            return@withContext Result.failure(
                IllegalStateException("Ce document est expiré et ne peut pas être validé avant son renouvellement.")
            )
        }

        val prevVerif = legalDocumentDao.getVerificationSync(propertyId, categoryCode)
        val prevStatus = LegalDossierEngine.resolveEffectiveStatus(doc, prevVerif, now)

        legalDocumentDao.upsertVerification(
            DocumentVerification(
                id = prevVerif?.id ?: 0L,
                propertyId = propertyId,
                documentId = doc.id,
                categoryCode = categoryCode,
                status = DocumentVerificationStatus.VERIFIED,
                reviewedByAdminId = admin.id,
                rejectionReason = null,
                requestedAdditionalInfo = null,
                verifiedAt = now,
                updatedAt = now
            )
        )

        val existingReq = legalDocumentDao.getRequirementSync(propertyId, categoryCode)
        if (existingReq != null && existingReq.requestedByAdmin) {
            legalDocumentDao.upsertRequirement(
                existingReq.copy(requestedByAdmin = false, adminRequestNote = null, updatedAt = now)
            )
        }

        val categoryLabel = legalDocumentDao.getCategoryByCode(categoryCode)?.label ?: categoryCode
        legalDocumentDao.insertHistory(
            DocumentVerificationHistory(
                propertyId = propertyId,
                documentId = doc.id,
                categoryCode = categoryCode,
                actorUserId = admin.id,
                actorName = admin.fullName,
                actorRole = admin.role.name,
                action = "APPROVED",
                previousStatus = prevStatus,
                newStatus = DocumentVerificationStatus.VERIFIED,
                comment = adminNotes.trim().ifBlank { "$categoryLabel vérifié et accepté." },
                timestamp = now
            )
        )

        notifyDepositors(
            property = property,
            title = "Document juridique validé",
            message = "Votre document « $categoryLabel » pour le bien « ${property.title} » a été vérifié et approuvé par l'administration."
        )

        securityDao.insertLog(
            SecurityAuditLog(
                userId = admin.id,
                userEmail = admin.email,
                userRole = admin.role.name,
                action = "LEGAL_DOCUMENT_APPROVED",
                resource = "/admin/legal/properties/$propertyId/$categoryCode",
                statusCode = 200,
                details = "Document ${doc.fileName} approuvé par l'administrateur.",
                isThreat = false
            )
        )

        Result.success(Unit)
    }

    suspend fun rejectDocument(
        adminUserId: Long?,
        propertyId: Long,
        categoryCode: String,
        rejectionReason: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val admin = requireAdminActor(
            actorUserId = adminUserId,
            resource = "/admin/legal/properties/$propertyId/$categoryCode/reject",
            action = "REJECT_LEGAL_DOCUMENT"
        ).getOrElse { return@withContext Result.failure(it) }

        val cleanReason = rejectionReason.trim()
        if (cleanReason.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Le motif du refus est obligatoire."))
        }

        val property = propertyDao.getPropertyByIdSync(propertyId)
            ?: return@withContext Result.failure(IllegalArgumentException("Bien immobilier introuvable."))
        val doc = legalDocumentDao.getActiveDocumentForCategorySync(propertyId, categoryCode)
            ?: return@withContext Result.failure(IllegalStateException("Aucun document actif à refuser pour cette catégorie."))

        val now = clock()
        val prevVerif = legalDocumentDao.getVerificationSync(propertyId, categoryCode)
        val prevStatus = LegalDossierEngine.resolveEffectiveStatus(doc, prevVerif, now)

        legalDocumentDao.upsertVerification(
            DocumentVerification(
                id = prevVerif?.id ?: 0L,
                propertyId = propertyId,
                documentId = doc.id,
                categoryCode = categoryCode,
                status = DocumentVerificationStatus.REJECTED,
                reviewedByAdminId = admin.id,
                rejectionReason = cleanReason,
                requestedAdditionalInfo = prevVerif?.requestedAdditionalInfo,
                verifiedAt = null,
                updatedAt = now
            )
        )

        val categoryLabel = legalDocumentDao.getCategoryByCode(categoryCode)?.label ?: categoryCode
        legalDocumentDao.insertHistory(
            DocumentVerificationHistory(
                propertyId = propertyId,
                documentId = doc.id,
                categoryCode = categoryCode,
                actorUserId = admin.id,
                actorName = admin.fullName,
                actorRole = admin.role.name,
                action = "REJECTED",
                previousStatus = prevStatus,
                newStatus = DocumentVerificationStatus.REJECTED,
                comment = "Refus : $cleanReason",
                timestamp = now
            )
        )

        notifyDepositors(
            property = property,
            title = "Document juridique refusé",
            message = "Le document « $categoryLabel » pour le bien « ${property.title} » a été refusé.\nMotif : $cleanReason\nVeuillez téléverser une nouvelle version conforme."
        )

        securityDao.insertLog(
            SecurityAuditLog(
                userId = admin.id,
                userEmail = admin.email,
                userRole = admin.role.name,
                action = "LEGAL_DOCUMENT_REJECTED",
                resource = "/admin/legal/properties/$propertyId/$categoryCode",
                statusCode = 200,
                details = "Document ${doc.fileName} refusé. Motif : $cleanReason",
                isThreat = false
            )
        )

        Result.success(Unit)
    }

    suspend fun requestAdditionalDocument(
        adminUserId: Long?,
        propertyId: Long,
        categoryCode: String,
        requestNote: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val admin = requireAdminActor(
            actorUserId = adminUserId,
            resource = "/admin/legal/properties/$propertyId/$categoryCode/request",
            action = "REQUEST_ADDITIONAL_LEGAL_DOCUMENT"
        ).getOrElse { return@withContext Result.failure(it) }

        val cleanNote = requestNote.trim()
        if (cleanNote.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Veuillez préciser la nature de la pièce demandée."))
        }

        val property = propertyDao.getPropertyByIdSync(propertyId)
            ?: return@withContext Result.failure(IllegalArgumentException("Bien immobilier introuvable."))
        ensureCategoriesSeeded()
        val category = legalDocumentDao.getCategoryByCode(categoryCode)
            ?: return@withContext Result.failure(IllegalArgumentException("Catégorie de document inconnue."))

        val now = clock()
        val existingReq = legalDocumentDao.getRequirementSync(propertyId, categoryCode)
        legalDocumentDao.upsertRequirement(
            PropertyLegalRequirement(
                id = existingReq?.id ?: 0L,
                propertyId = propertyId,
                categoryCode = categoryCode,
                isApplicable = true,
                isRequired = true,
                requestedByAdmin = true,
                adminRequestNote = cleanNote,
                updatedAt = now
            )
        )

        val activeDoc = legalDocumentDao.getActiveDocumentForCategorySync(propertyId, categoryCode)
        val prevVerif = legalDocumentDao.getVerificationSync(propertyId, categoryCode)
        val currentStatus = LegalDossierEngine.resolveEffectiveStatus(activeDoc, prevVerif, now)

        legalDocumentDao.upsertVerification(
            DocumentVerification(
                id = prevVerif?.id ?: 0L,
                propertyId = propertyId,
                documentId = activeDoc?.id,
                categoryCode = categoryCode,
                status = currentStatus,
                reviewedByAdminId = admin.id,
                rejectionReason = prevVerif?.rejectionReason,
                requestedAdditionalInfo = cleanNote,
                verifiedAt = prevVerif?.verifiedAt,
                updatedAt = now
            )
        )

        legalDocumentDao.insertHistory(
            DocumentVerificationHistory(
                propertyId = propertyId,
                documentId = activeDoc?.id,
                categoryCode = categoryCode,
                actorUserId = admin.id,
                actorName = admin.fullName,
                actorRole = admin.role.name,
                action = "REQUESTED_ADDITIONAL",
                previousStatus = currentStatus,
                newStatus = currentStatus,
                comment = "Pièce complémentaire demandée (${category.label}) : $cleanNote",
                timestamp = now
            )
        )

        notifyDepositors(
            property = property,
            title = "Pièce juridique complémentaire demandée",
            message = "L'administrateur demande la pièce « ${category.label} » pour le bien « ${property.title} ».\nPrécision : $cleanNote"
        )

        Result.success(Unit)
    }

    private suspend fun notifyDepositors(
        property: Property,
        title: String,
        message: String
    ) {
        val recipients = buildSet {
            add(property.ownerId)
            property.managedByAgentId?.let { add(it) }
        }
        recipients.forEach { recipientId ->
            interactionDao.insertNotification(
                Notification(
                    userId = recipientId,
                    title = title,
                    message = message,
                    type = NotificationType.SYSTEM,
                    relatedEntityId = property.id
                )
            )
        }
    }

    private suspend fun requireAuthorizedDossierActor(
        actorUserId: Long?,
        propertyId: Long,
        action: String
    ): Result<Pair<User, Property>> {
        if (actorUserId == null || actorUserId <= 0L) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = null,
                    userEmail = null,
                    userRole = "ANONYMOUS",
                    action = "UNAUTHORIZED_$action",
                    resource = "/legal/properties/$propertyId",
                    statusCode = 401,
                    details = "Accès anonyme bloqué sur un dossier juridique confidentiel.",
                    isThreat = true
                )
            )
            return Result.failure(UnauthorizedException("Authentification requise pour accéder aux documents juridiques."))
        }

        val actor = userDao.getUserByIdSync(actorUserId)
        if (actor == null) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actorUserId,
                    userEmail = null,
                    userRole = "UNKNOWN",
                    action = "UNAUTHORIZED_$action",
                    resource = "/legal/properties/$propertyId",
                    statusCode = 401,
                    details = "Utilisateur inconnu bloqué sur un dossier juridique.",
                    isThreat = true
                )
            )
            return Result.failure(UnauthorizedException("Session utilisateur invalide."))
        }

        val property = propertyDao.getPropertyByIdSync(propertyId)
            ?: return Result.failure(IllegalArgumentException("Bien immobilier introuvable."))

        if (!canViewOrManageDossier(actor, property)) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "FORBIDDEN_$action",
                    resource = "/legal/properties/$propertyId",
                    statusCode = 403,
                    details = "Accès interdit au dossier juridique du bien #$propertyId par ${actor.email} (${actor.role}).",
                    isThreat = true
                )
            )
            return Result.failure(
                ForbiddenException("Accès refusé : seuls le propriétaire du bien, l'agent mandaté ou un administrateur peuvent accéder à ce dossier juridique.")
            )
        }

        return Result.success(actor to property)
    }

    private suspend fun requireAdminActor(
        actorUserId: Long?,
        resource: String,
        action: String
    ): Result<User> {
        if (actorUserId == null || actorUserId <= 0L) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = null,
                    userEmail = null,
                    userRole = "ANONYMOUS",
                    action = "UNAUTHORIZED_$action",
                    resource = resource,
                    statusCode = 401,
                    details = "Tentative anonyme de validation documentaire.",
                    isThreat = true
                )
            )
            return Result.failure(UnauthorizedException("Authentification administrateur requise."))
        }
        val actor = userDao.getUserByIdSync(actorUserId)
            ?: return Result.failure(UnauthorizedException("Utilisateur introuvable."))
        if (actor.role != UserRole.ADMIN || actor.isSuspended) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "FORBIDDEN_$action",
                    resource = resource,
                    statusCode = 403,
                    details = "Tentative d'action administrative sur un dossier juridique par ${actor.role}.",
                    isThreat = true
                )
            )
            return Result.failure(ForbiddenException("Action réservée exclusivement aux administrateurs."))
        }
        return Result.success(actor)
    }

    companion object {
        fun canViewOrManageDossier(actor: User, property: Property): Boolean {
            if (actor.isSuspended) return false
            return when (actor.role) {
                UserRole.ADMIN -> true
                UserRole.OWNER -> actor.isApproved && property.ownerId == actor.id
                UserRole.AGENT -> actor.isApproved && property.managedByAgentId == actor.id
                UserRole.USER -> false
            }
        }
    }
}
