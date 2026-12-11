package com.madaimmo.backend.services

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.config.ConflictException
import com.madaimmo.backend.config.ForbiddenException
import com.madaimmo.backend.config.NotFoundException
import com.madaimmo.backend.db.tables.*
import com.madaimmo.backend.models.dto.*
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.security.SecurityAuditLogger
import com.madaimmo.backend.services.DateTimeUtils.toEpochMillis
import com.madaimmo.backend.services.messaging.MessagingGateway
import com.madaimmo.backend.services.messaging.NotificationDispatchCommand
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.math.BigDecimal

class ExposedPropertyService(
    private val db: Database,
    private val auditLogger: SecurityAuditLogger,
    private val messagingGateway: MessagingGateway? = null
) : PropertyService {

    companion object {
        private val VALID_PROPERTY_TYPES = setOf("APARTMENT", "HOUSE", "VILLA", "STUDIO", "COMMERCIAL", "LAND")
        private val VALID_TX_TYPES = setOf("RENT", "SALE")
        private val VALID_STATUSES = setOf("DRAFT", "PENDING", "PUBLISHED", "RESERVED", "REJECTED", "RENTED", "SOLD", "ARCHIVED")
    }

    override fun searchProperties(
        principal: AuthPrincipal?,
        query: String?,
        city: String?,
        commune: String?,
        fokontany: String?,
        quartier: String?,
        region: String?,
        category: String?,
        propertyType: String?,
        transactionType: String?,
        status: String?,
        maxPrice: Double?,
        minBedrooms: Int?,
        hasParking: Boolean?,
        minLat: Double?,
        maxLat: Double?,
        minLng: Double?,
        maxLng: Double?,
        limit: Int
    ): List<PropertyDto> = transaction(db) {
        val effectiveStatus = when {
            principal?.role == "ADMIN" && !status.isNullOrBlank() -> status.trim().uppercase()
            principal?.role == "ADMIN" -> null
            else -> "PUBLISHED"
        }

        val rows = PropertiesTable.selectAll()
            .where { PropertiesTable.deletedAt.isNull() }
            .orderBy(PropertiesTable.updatedAt to SortOrder.DESC)
            .toList()

        val q = query?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        val filtered = rows.filter { row ->
            val rowStatus = row[PropertiesTable.status]
            val matchesStatus = effectiveStatus == null || rowStatus == effectiveStatus
            val rowType = row[PropertiesTable.propertyType]
            val matchesCategory = when (category?.trim()?.uppercase()) {
                "HOUSES" -> rowType in setOf("HOUSE", "VILLA")
                "APARTMENTS" -> rowType in setOf("APARTMENT", "STUDIO")
                "LANDS" -> rowType == "LAND"
                "COMMERCIAL" -> rowType == "COMMERCIAL"
                else -> true
            }
            val matchesType = propertyType.isNullOrBlank() || rowType == propertyType.trim().uppercase()
            val matchesTx = transactionType.isNullOrBlank() || row[PropertiesTable.transactionType] == transactionType.trim().uppercase()
            val matchesQuery = q == null || listOf(
                row[PropertiesTable.title],
                row[PropertiesTable.description],
                row[PropertiesTable.city],
                row[PropertiesTable.commune],
                row[PropertiesTable.fokontany],
                row[PropertiesTable.quartier],
                row[PropertiesTable.region]
            ).any { it.lowercase().contains(q) }
            val matchesCity = city.isNullOrBlank() || listOf(
                row[PropertiesTable.city],
                row[PropertiesTable.commune],
                row[PropertiesTable.fokontany],
                row[PropertiesTable.quartier]
            ).any { it.contains(city.trim(), ignoreCase = true) }
            val matchesCommune = commune.isNullOrBlank() || row[PropertiesTable.commune].equals(commune.trim(), ignoreCase = true)
            val matchesFkt = fokontany.isNullOrBlank() || row[PropertiesTable.fokontany].equals(fokontany.trim(), ignoreCase = true)
            val matchesQtr = quartier.isNullOrBlank() || row[PropertiesTable.quartier].equals(quartier.trim(), ignoreCase = true)
            val matchesRegion = region.isNullOrBlank() || row[PropertiesTable.region].equals(region.trim(), ignoreCase = true)
            val matchesPrice = maxPrice == null || row[PropertiesTable.price].toDouble() <= maxPrice
            val matchesBeds = minBedrooms == null || row[PropertiesTable.bedrooms] >= minBedrooms
            val matchesParking = hasParking == null || row[PropertiesTable.parking] == hasParking

            val lat = row[PropertiesTable.latitude]
            val lon = row[PropertiesTable.longitude]
            val matchesCoords = if (minLat != null && maxLat != null && minLng != null && maxLng != null) {
                lat != null && lon != null && lat in minLat..maxLat && lon in minLng..maxLng
            } else true

            matchesStatus && matchesCategory && matchesType && matchesTx && matchesQuery &&
                matchesCity && matchesCommune && matchesFkt && matchesQtr && matchesRegion &&
                matchesPrice && matchesBeds && matchesParking && matchesCoords
        }.take(limit.coerceIn(1, 200))

        hydrateProperties(filtered)
    }

    override fun listMyProperties(principal: AuthPrincipal): List<PropertyDto> = transaction(db) {
        val rows = when (principal.role) {
            "ADMIN" -> PropertiesTable.selectAll().where { PropertiesTable.deletedAt.isNull() }
            "OWNER" -> PropertiesTable.selectAll().where {
                PropertiesTable.deletedAt.isNull() and (PropertiesTable.ownerId eq principal.userId)
            }
            "AGENT" -> PropertiesTable.selectAll().where {
                PropertiesTable.deletedAt.isNull() and (PropertiesTable.managedByAgentId eq principal.userId)
            }
            else -> throw ForbiddenException("Espace réservé aux propriétaires, agents et administrateurs.")
        }.orderBy(PropertiesTable.updatedAt to SortOrder.DESC).toList()

        hydrateProperties(rows)
    }

    override fun getPropertyById(principal: AuthPrincipal?, propertyId: Long, recordView: Boolean): PropertyDto {
        return transaction(db) {
            val row = PropertiesTable.selectAll()
                .where { (PropertiesTable.id eq propertyId) and PropertiesTable.deletedAt.isNull() }
                .singleOrNull()
                ?: throw NotFoundException("Bien immobilier introuvable (ID=$propertyId).")

            val status = row[PropertiesTable.status]
            val ownerId = row[PropertiesTable.ownerId].value
            val agentId = row[PropertiesTable.managedByAgentId]?.value
            val isManager = principal != null && (
                principal.role == "ADMIN" ||
                    principal.userId == ownerId ||
                    principal.userId == agentId
                )

            if (status != "PUBLISHED" && !isManager) {
                throw ForbiddenException("Ce bien n'est pas accessible publiquement (statut : $status).")
            }

            if (recordView && status == "PUBLISHED") {
                val now = DateTimeUtils.nowUtc()
                PropertiesTable.update({ PropertiesTable.id eq propertyId }) {
                    with(SqlExpressionBuilder) {
                        it[viewCount] = viewCount + 1
                    }
                }
                PropertyViewsTable.insert {
                    it[PropertyViewsTable.propertyId] = propertyId
                    it[userId] = principal?.userId
                    it[viewedAt] = now
                }
            }

            val refreshed = PropertiesTable.selectAll().where { PropertiesTable.id eq propertyId }.single()
            hydrateProperties(listOf(refreshed)).first()
        }
    }

    override fun createProperty(principal: AuthPrincipal, request: CreatePropertyRequestDto): PropertyDto {
        if (principal.role == "USER") {
            auditLogger.log(
                userId = principal.userId,
                userEmail = principal.email,
                userRole = principal.role,
                action = "FORBIDDEN_PROPERTY_CREATE",
                resource = "/api/v1/properties",
                statusCode = 403,
                details = "Un compte USER ne peut pas publier d'annonce.",
                isThreat = true
            )
            throw ForbiddenException("Seuls les propriétaires (OWNER), agents (AGENT) et administrateurs peuvent publier un bien.")
        }
        if (principal.role != "ADMIN" && principal.accountStatus != "ACTIVE") {
            throw ForbiddenException("Votre compte doit être approuvé par un administrateur avant de publier.")
        }

        if (request.title.isBlank() || request.description.isBlank()) {
            throw BadRequestException("Le titre et la description du bien sont obligatoires.")
        }
        if (request.price <= 0.0) {
            throw BadRequestException("Le prix doit être strictement positif.")
        }
        val propType = request.propertyType.trim().uppercase()
        val txType = request.transactionType.trim().uppercase()
        if (propType !in VALID_PROPERTY_TYPES) throw BadRequestException("Type de bien invalide : $propType.")
        if (txType !in VALID_TX_TYPES) throw BadRequestException("Type de transaction invalide : $txType.")

        MadagascarGeoValidator.validateCoordinates(request.latitude, request.longitude)
        validateImageUrls(request.imageUrls)
        val mutationUuid = DateTimeUtils.parseUuidOrNull(request.clientMutationUuid)

        return transaction(db) {
            if (mutationUuid != null) {
                PropertiesTable.selectAll()
                    .where { PropertiesTable.clientMutationUuid eq mutationUuid }
                    .limit(1)
                    .firstOrNull()
                    ?.let { return@transaction hydrateProperties(listOf(it)).first() }
            }

            val (resolvedOwnerId, resolvedAgentId) = resolveOwnerAndAgent(principal, request)
            val initialStatus = when {
                principal.role == "ADMIN" -> if (request.submitForValidation) "PUBLISHED" else "DRAFT"
                request.submitForValidation -> "PENDING"
                else -> "DRAFT"
            }
            val now = DateTimeUtils.nowUtc()
            val priceBd = MoneyMath.money(request.price)
            val areaBd = MoneyMath.money(request.area.coerceAtLeast(0.0))

            val propId = PropertiesTable.insertAndGetId {
                it[ownerId] = resolvedOwnerId
                it[managedByAgentId] = resolvedAgentId
                it[title] = request.title.trim()
                it[description] = request.description.trim()
                it[price] = priceBd
                it[currency] = request.currency.ifBlank { "Ar" }.take(8)
                it[propertyType] = propType
                it[transactionType] = txType
                it[status] = initialStatus
                it[address] = request.address.trim()
                it[city] = request.city.trim().ifBlank { request.commune.trim() }
                it[district] = request.district.trim().ifBlank { request.fokontany.trim() }
                it[region] = request.region.trim()
                it[adminDistrict] = request.adminDistrict.trim()
                it[commune] = request.commune.trim().ifBlank { request.city.trim() }
                it[fokontany] = request.fokontany.trim().ifBlank { request.district.trim() }
                it[quartier] = request.quartier.trim().ifBlank { request.address.trim() }
                it[communeGeoId] = request.communeGeoId
                it[latitude] = request.latitude
                it[longitude] = request.longitude
                it[area] = areaBd
                it[bedrooms] = request.bedrooms.coerceAtLeast(0)
                it[bathrooms] = request.bathrooms.coerceAtLeast(0)
                it[rooms] = request.rooms.coerceAtLeast(0)
                it[floor] = request.floor
                it[parking] = request.parking
                it[clientMutationUuid] = mutationUuid
                it[createdAt] = now
                it[updatedAt] = now
            }.value

            request.imageUrls.forEachIndexed { idx, url ->
                val cleanUrl = url.trim()
                if (cleanUrl.isNotBlank()) {
                    PropertyImagesTable.insert {
                        it[propertyId] = propId
                        it[imageUrl] = cleanUrl
                        it[isPrimary] = idx == request.primaryImageIndex ||
                            (request.primaryImageIndex !in request.imageUrls.indices && idx == 0)
                        it[displayOrder] = idx
                        it[createdAt] = now
                    }
                }
            }

            val actorName = loadUserFullName(principal.userId)
            PropertyChangeLogsTable.insert {
                it[propertyId] = propId
                it[actorUserId] = principal.userId
                it[propertyTitle] = request.title.trim()
                it[authorName] = actorName
                it[authorRole] = principal.role
                it[actionType] = "PROPERTY_CREATED"
                it[description] = "Annonce créée (${initialStatus}) pour le propriétaire ID=$resolvedOwnerId" +
                    (resolvedAgentId?.let { aid -> " via agent mandaté ID=$aid." } ?: ".")
                it[oldValue] = ""
                it[newValue] = initialStatus
                it[timestamp] = now
            }

            val createdRow = PropertiesTable.selectAll().where { PropertiesTable.id eq propId }.single()
            hydrateProperties(listOf(createdRow)).first()
        }
    }

    override fun updateProperty(
        principal: AuthPrincipal,
        propertyId: Long,
        request: UpdatePropertyRequestDto
    ): PropertyDto {
        if (principal.role != "ADMIN" && principal.accountStatus != "ACTIVE") {
            throw ForbiddenException("Votre compte doit être actif pour modifier un bien.")
        }
        val propType = request.propertyType.trim().uppercase()
        val txType = request.transactionType.trim().uppercase()
        if (propType !in VALID_PROPERTY_TYPES) throw BadRequestException("Type de bien invalide.")
        if (txType !in VALID_TX_TYPES) throw BadRequestException("Type de transaction invalide.")
        if (request.title.isBlank() || request.description.isBlank() || request.price <= 0.0) {
            throw BadRequestException("Titre, description et prix positif requis.")
        }
        MadagascarGeoValidator.validateCoordinates(request.latitude, request.longitude)
        validateImageUrls(request.imageUrls)

        return transaction(db) {
            val existing = PropertiesTable.selectAll()
                .where { (PropertiesTable.id eq propertyId) and PropertiesTable.deletedAt.isNull() }
                .singleOrNull()
                ?: throw NotFoundException("Bien introuvable.")

            val ownerId = existing[PropertiesTable.ownerId].value
            val agentId = existing[PropertiesTable.managedByAgentId]?.value
            val canManage = principal.role == "ADMIN" || principal.userId == ownerId || principal.userId == agentId
            if (!canManage) {
                throw ForbiddenException("Vous n'êtes pas autorisé à modifier ce bien.")
            }

            val oldStatus = existing[PropertiesTable.status]
            if (oldStatus == "SOLD") {
                throw ConflictException("Un bien déjà vendu ne peut plus être modifié.")
            }

            val nextStatus = when {
                principal.role == "ADMIN" -> if (request.submitForValidation && oldStatus in setOf("DRAFT", "PENDING", "REJECTED")) "PUBLISHED" else oldStatus
                oldStatus == "PUBLISHED" -> "PUBLISHED"
                request.submitForValidation -> "PENDING"
                else -> oldStatus
            }
            val now = DateTimeUtils.nowUtc()

            PropertiesTable.update({ PropertiesTable.id eq propertyId }) {
                it[title] = request.title.trim()
                it[description] = request.description.trim()
                it[price] = MoneyMath.money(request.price)
                it[propertyType] = propType
                it[transactionType] = txType
                it[status] = nextStatus
                if (nextStatus in setOf("PENDING", "PUBLISHED")) {
                    it[rejectionReason] = null
                }
                it[address] = request.address.trim()
                it[city] = request.city.trim().ifBlank { request.commune.trim() }
                it[district] = request.district.trim().ifBlank { request.fokontany.trim() }
                it[region] = request.region.trim()
                it[adminDistrict] = request.adminDistrict.trim()
                it[commune] = request.commune.trim().ifBlank { request.city.trim() }
                it[fokontany] = request.fokontany.trim().ifBlank { request.district.trim() }
                it[quartier] = request.quartier.trim().ifBlank { request.address.trim() }
                it[communeGeoId] = request.communeGeoId
                it[latitude] = request.latitude
                it[longitude] = request.longitude
                it[area] = MoneyMath.money(request.area.coerceAtLeast(0.0))
                it[bedrooms] = request.bedrooms.coerceAtLeast(0)
                it[bathrooms] = request.bathrooms.coerceAtLeast(0)
                it[rooms] = request.rooms.coerceAtLeast(0)
                it[floor] = request.floor
                it[parking] = request.parking
                it[updatedAt] = now
            }

            if (request.imageUrls.isNotEmpty()) {
                PropertyImagesTable.deleteWhere { PropertyImagesTable.propertyId eq propertyId }
                request.imageUrls.forEachIndexed { idx, url ->
                    if (url.isNotBlank()) {
                        PropertyImagesTable.insert {
                            it[PropertyImagesTable.propertyId] = propertyId
                            it[imageUrl] = url.trim()
                            it[isPrimary] = idx == request.primaryImageIndex ||
                                (request.primaryImageIndex !in request.imageUrls.indices && idx == 0)
                            it[displayOrder] = idx
                            it[createdAt] = now
                        }
                    }
                }
            }

            PropertyChangeLogsTable.insert {
                it[PropertyChangeLogsTable.propertyId] = propertyId
                it[actorUserId] = principal.userId
                it[propertyTitle] = request.title.trim()
                it[authorName] = loadUserFullName(principal.userId)
                it[authorRole] = principal.role
                it[actionType] = "PROPERTY_UPDATED"
                it[description] = "Caractéristiques de l'annonce mises à jour."
                it[oldValue] = oldStatus
                it[newValue] = nextStatus
                it[timestamp] = now
            }

            val updated = PropertiesTable.selectAll().where { PropertiesTable.id eq propertyId }.single()
            hydrateProperties(listOf(updated)).first()
        }
    }

    override fun moderateProperty(
        principal: AuthPrincipal,
        propertyId: Long,
        request: ModeratePropertyRequestDto
    ): PropertyDto {
        if (principal.role != "ADMIN") {
            throw ForbiddenException("La modération des annonces est réservée aux administrateurs.")
        }
        val targetStatus = request.status.trim().uppercase()
        if (targetStatus !in setOf("PUBLISHED", "REJECTED")) {
            throw BadRequestException("Statut de modération invalide : $targetStatus (attendu PUBLISHED ou REJECTED).")
        }
        if (targetStatus == "REJECTED" && request.rejectionReason.isNullOrBlank()) {
            throw BadRequestException("Un motif de refus est requis.")
        }

        val now = DateTimeUtils.nowUtc()
        val (dto, commands) = transaction(db) {
            val row = PropertiesTable.selectAll()
                .where { (PropertiesTable.id eq propertyId) and PropertiesTable.deletedAt.isNull() }
                .singleOrNull()
                ?: throw NotFoundException("Bien introuvable.")

            val prev = row[PropertiesTable.status]
            PropertiesTable.update({ PropertiesTable.id eq propertyId }) {
                it[status] = targetStatus
                it[rejectionReason] = if (targetStatus == "REJECTED") request.rejectionReason?.trim() else null
                it[updatedAt] = now
            }

            val propTitle = row[PropertiesTable.title]
            val ownerId = row[PropertiesTable.ownerId].value
            val agentId = row[PropertiesTable.managedByAgentId]?.value
            val notifTitle = if (targetStatus == "PUBLISHED") "Annonce publiée" else "Annonce refusée"
            val notifMessage = if (targetStatus == "PUBLISHED") {
                "Votre annonce « $propTitle » est désormais en ligne."
            } else {
                "Votre annonce « $propTitle » a été refusée : ${request.rejectionReason?.trim()}."
            }
            val eventType = if (targetStatus == "PUBLISHED") "PROPERTY_PUBLISHED" else "PROPERTY_REJECTED"

            val recipients = buildSet {
                if (agentId != null) add(agentId)
                add(ownerId)
            }
            val pendingCommands = recipients.map { recipientId ->
                val notifId = NotificationsTable.insertAndGetId {
                    it[userId] = recipientId
                    it[title] = notifTitle
                    it[message] = notifMessage
                    it[type] = "PROPERTY_STATUS"
                    it[relatedEntityType] = "PROPERTY"
                    it[relatedEntityId] = propertyId
                    it[createdAt] = now
                }.value
                NotificationDispatchCommand(
                    userId = recipientId,
                    notificationId = notifId,
                    eventType = eventType,
                    title = notifTitle,
                    body = notifMessage,
                    data = mapOf("propertyId" to propertyId.toString()),
                    sendEmail = true,
                    sendSms = true,
                    sendPush = true
                )
            }

            PropertyChangeLogsTable.insert {
                it[PropertyChangeLogsTable.propertyId] = propertyId
                it[actorUserId] = principal.userId
                it[propertyTitle] = propTitle
                it[authorName] = loadUserFullName(principal.userId)
                it[authorRole] = principal.role
                it[actionType] = if (targetStatus == "PUBLISHED") "MODERATED_PUBLISHED" else "MODERATED_REJECTED"
                it[description] = if (targetStatus == "PUBLISHED") "Annonce approuvée par l'administrateur." else "Annonce refusée : ${request.rejectionReason}"
                it[oldValue] = prev
                it[newValue] = targetStatus
                it[timestamp] = now
            }

            val refreshed = PropertiesTable.selectAll().where { PropertiesTable.id eq propertyId }.single()
            hydrateProperties(listOf(refreshed)).first() to pendingCommands
        }
        commands.forEach { messagingGateway?.dispatchNotification(it) }
        return dto
    }

    override fun archiveProperty(
        principal: AuthPrincipal,
        propertyId: Long,
        request: PropertyArchiveRequestDto
    ): PropertyDto {
        val now = DateTimeUtils.nowUtc()
        return transaction(db) {
            val row = PropertiesTable.selectAll()
                .where { (PropertiesTable.id eq propertyId) and PropertiesTable.deletedAt.isNull() }
                .singleOrNull()
                ?: throw NotFoundException("Bien introuvable.")

            val ownerId = row[PropertiesTable.ownerId].value
            val agentId = row[PropertiesTable.managedByAgentId]?.value
            if (principal.role != "ADMIN" && principal.userId != ownerId && principal.userId != agentId) {
                throw ForbiddenException("Accès refusé pour l'archivage de ce bien.")
            }

            val prev = row[PropertiesTable.status]
            if (prev in setOf("SOLD", "RENTED", "ARCHIVED")) {
                throw ConflictException("Le bien est déjà archivé ou finalisé ($prev).")
            }

            val reason = request.reason.trim().ifBlank { "Archivage manuel" }
            PropertiesTable.update({ PropertiesTable.id eq propertyId }) {
                it[status] = "ARCHIVED"
                it[archivedAt] = now
                it[archivedReason] = reason
                it[updatedAt] = now
            }

            PropertyChangeLogsTable.insert {
                it[PropertyChangeLogsTable.propertyId] = propertyId
                it[actorUserId] = principal.userId
                it[propertyTitle] = row[PropertiesTable.title]
                it[authorName] = loadUserFullName(principal.userId)
                it[authorRole] = principal.role
                it[actionType] = "ARCHIVAGE_MANUEL"
                it[description] = "Annonce archivée manuellement ($reason)."
                it[oldValue] = prev
                it[newValue] = "ARCHIVED"
                it[timestamp] = now
            }

            val refreshed = PropertiesTable.selectAll().where { PropertiesTable.id eq propertyId }.single()
            hydrateProperties(listOf(refreshed)).first()
        }
    }

    override fun reactivateProperty(
        principal: AuthPrincipal,
        propertyId: Long,
        request: ReactivatePropertyRequestDto
    ): PropertyDto {
        val now = DateTimeUtils.nowUtc()
        return transaction(db) {
            val row = PropertiesTable.selectAll()
                .where { (PropertiesTable.id eq propertyId) and PropertiesTable.deletedAt.isNull() }
                .singleOrNull()
                ?: throw NotFoundException("Bien introuvable.")

            val ownerId = row[PropertiesTable.ownerId].value
            val agentId = row[PropertiesTable.managedByAgentId]?.value
            if (principal.role != "ADMIN" && principal.userId != ownerId && principal.userId != agentId) {
                throw ForbiddenException("Accès refusé pour la réactivation de ce bien.")
            }

            val currentStatus = row[PropertiesTable.status]
            if (currentStatus == "SOLD") {
                throw ConflictException("Un bien vendu ne peut jamais être réactivé.")
            }
            if (currentStatus == "RENTED" && (!request.confirmEndOfRental || !request.confirmAvailabilityChecked)) {
                throw BadRequestException("Confirmation de fin de bail et vérification de disponibilité obligatoires.")
            }
            if (currentStatus == "ARCHIVED" && !request.confirmAvailabilityChecked) {
                throw BadRequestException("Vérification préalable requise pour réactiver une annonce archivée.")
            }
            if (currentStatus !in setOf("ARCHIVED", "RENTED", "RESERVED")) {
                throw ConflictException("Réactivation impossible depuis le statut $currentStatus.")
            }

            if (currentStatus == "RENTED") {
                PropertyContractsTable.update({
                    (PropertyContractsTable.propertyId eq propertyId) and
                        (PropertyContractsTable.contractType eq "RENT") and
                        (PropertyContractsTable.status eq "ACTIVE")
                }) {
                    it[status] = "COMPLETED"
                    it[completedAt] = now
                    it[updatedAt] = now
                }
            }

            val nextStatus = if (principal.role == "ADMIN") "PUBLISHED" else "PENDING"
            PropertiesTable.update({ PropertiesTable.id eq propertyId }) {
                it[status] = nextStatus
                it[archivedAt] = null
                it[archivedReason] = null
                it[transactionDate] = null
                it[finalPrice] = null
                it[finalizedTransactionType] = null
                it[rejectionReason] = null
                it[updatedAt] = now
            }

            PropertyChangeLogsTable.insert {
                it[PropertyChangeLogsTable.propertyId] = propertyId
                it[actorUserId] = principal.userId
                it[propertyTitle] = row[PropertiesTable.title]
                it[authorName] = loadUserFullName(principal.userId)
                it[authorRole] = principal.role
                it[actionType] = "REACTIVATION"
                it[description] = "Annonce réactivée (${request.verificationNote.trim().ifBlank { "remise sur le marché" }})."
                it[oldValue] = currentStatus
                it[newValue] = nextStatus
                it[timestamp] = now
            }

            val refreshed = PropertiesTable.selectAll().where { PropertiesTable.id eq propertyId }.single()
            hydrateProperties(listOf(refreshed)).first()
        }
    }

    override fun deleteProperty(principal: AuthPrincipal, propertyId: Long): MessageResponseDto {
        val now = DateTimeUtils.nowUtc()
        transaction(db) {
            val row = PropertiesTable.selectAll()
                .where { (PropertiesTable.id eq propertyId) and PropertiesTable.deletedAt.isNull() }
                .singleOrNull()
                ?: throw NotFoundException("Bien introuvable.")
            val ownerId = row[PropertiesTable.ownerId].value
            val agentId = row[PropertiesTable.managedByAgentId]?.value
            if (principal.role != "ADMIN" && principal.userId != ownerId && principal.userId != agentId) {
                throw ForbiddenException("Suppression refusée.")
            }
            val hasContracts = PropertyContractsTable.selectAll()
                .where { PropertyContractsTable.propertyId eq propertyId }
                .any()
            if (hasContracts) {
                throw ConflictException("Ce bien possède un historique contractuel/financier et doit être archivé plutôt que supprimé.")
            }
            PropertiesTable.update({ PropertiesTable.id eq propertyId }) {
                it[deletedAt] = now
                it[status] = "ARCHIVED"
                it[updatedAt] = now
            }
        }
        return MessageResponseDto("Annonce retirée avec succès.")
    }

    override fun listPropertyChangeLogs(principal: AuthPrincipal, propertyId: Long): List<PropertyChangeLogDto> = transaction(db) {
        val prop = PropertiesTable.selectAll()
            .where { (PropertiesTable.id eq propertyId) and PropertiesTable.deletedAt.isNull() }
            .singleOrNull()
            ?: throw NotFoundException("Bien introuvable.")
        val ownerId = prop[PropertiesTable.ownerId].value
        val agentId = prop[PropertiesTable.managedByAgentId]?.value
        if (principal.role != "ADMIN" && principal.userId != ownerId && principal.userId != agentId) {
            throw ForbiddenException("Historique réservé au propriétaire, à l'agent mandaté ou à l'administrateur.")
        }
        PropertyChangeLogsTable.selectAll()
            .where { PropertyChangeLogsTable.propertyId eq propertyId }
            .orderBy(PropertyChangeLogsTable.timestamp to SortOrder.DESC)
            .map {
                PropertyChangeLogDto(
                    id = it[PropertyChangeLogsTable.id].value,
                    propertyId = it[PropertyChangeLogsTable.propertyId].value,
                    actorUserId = it[PropertyChangeLogsTable.actorUserId]?.value,
                    propertyTitle = it[PropertyChangeLogsTable.propertyTitle],
                    authorName = it[PropertyChangeLogsTable.authorName],
                    authorRole = it[PropertyChangeLogsTable.authorRole],
                    actionType = it[PropertyChangeLogsTable.actionType],
                    description = it[PropertyChangeLogsTable.description],
                    oldValue = it[PropertyChangeLogsTable.oldValue],
                    newValue = it[PropertyChangeLogsTable.newValue],
                    timestampMillis = it[PropertyChangeLogsTable.timestamp].toEpochMillis()
                )
            }
    }

    private fun resolveOwnerAndAgent(principal: AuthPrincipal, request: CreatePropertyRequestDto): Pair<Long, Long?> {
        return when (principal.role) {
            "OWNER" -> {
                if (request.ownerId != null && request.ownerId != principal.userId) {
                    throw ForbiddenException("Un propriétaire ne peut pas publier un bien au nom d'un autre propriétaire.")
                }
                val agentId = request.managedByAgentId?.also { aid ->
                    val agentRow = UsersTable.selectAll()
                        .where { (UsersTable.id eq aid) and UsersTable.deletedAt.isNull() }
                        .singleOrNull()
                        ?: throw BadRequestException("Agent mandaté introuvable (ID=$aid).")
                    if (agentRow[UsersTable.role] != "AGENT" || agentRow[UsersTable.accountStatus] != "ACTIVE") {
                        throw BadRequestException("L'utilisateur ID=$aid n'est pas un AGENT actif.")
                    }
                }
                principal.userId to agentId
            }
            "AGENT" -> {
                val targetOwnerId = request.ownerId
                    ?: throw BadRequestException("Un agent immobilier doit obligatoirement sélectionner un propriétaire (ownerId distinct).")
                if (targetOwnerId == principal.userId) {
                    throw ForbiddenException("Un agent ne peut jamais se déclarer lui-même propriétaire du bien.")
                }
                val ownerRow = UsersTable.selectAll()
                    .where { (UsersTable.id eq targetOwnerId) and UsersTable.deletedAt.isNull() }
                    .singleOrNull()
                    ?: throw BadRequestException("Propriétaire introuvable (ID=$targetOwnerId).")
                if (ownerRow[UsersTable.role] != "OWNER") {
                    throw BadRequestException("Le compte sélectionné (ID=$targetOwnerId) n'a pas le rôle OWNER.")
                }
                if (ownerRow[UsersTable.isSuspended]) {
                    throw BadRequestException("Le propriétaire sélectionné est suspendu.")
                }
                if (ownerRow[UsersTable.accountStatus] != "ACTIVE") {
                    throw BadRequestException("Le compte du propriétaire sélectionné (ID=$targetOwnerId) doit être approuvé (ACTIVE).")
                }
                targetOwnerId to principal.userId
            }
            "ADMIN" -> {
                val targetOwnerId = request.ownerId
                    ?: throw BadRequestException("L'administrateur doit spécifier le propriétaire (ownerId).")
                val ownerRow = UsersTable.selectAll()
                    .where { (UsersTable.id eq targetOwnerId) and UsersTable.deletedAt.isNull() }
                    .singleOrNull()
                    ?: throw BadRequestException("Propriétaire introuvable (ID=$targetOwnerId).")
                if (ownerRow[UsersTable.role] != "OWNER") {
                    throw BadRequestException("ownerId=$targetOwnerId doit avoir le rôle OWNER.")
                }
                if (ownerRow[UsersTable.isSuspended] || ownerRow[UsersTable.accountStatus] == "REJECTED") {
                    throw BadRequestException("Le propriétaire sélectionné (ID=$targetOwnerId) est suspendu ou refusé.")
                }
                val agentId = request.managedByAgentId?.also { aid ->
                    val agentRow = UsersTable.selectAll()
                        .where { (UsersTable.id eq aid) and UsersTable.deletedAt.isNull() }
                        .singleOrNull()
                        ?: throw BadRequestException("Agent introuvable (ID=$aid).")
                    if (agentRow[UsersTable.role] != "AGENT" || agentRow[UsersTable.isSuspended]) {
                        throw BadRequestException("managedByAgentId=$aid doit être un AGENT actif.")
                    }
                }
                targetOwnerId to agentId
            }
            else -> throw ForbiddenException("Rôle non autorisé à publier.")
        }
    }

    private fun validateImageUrls(imageUrls: List<String>) {
        imageUrls.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                val lower = trimmed.lowercase()
                val allowed = lower.startsWith("https://") ||
                    lower.startsWith("http://") ||
                    lower.startsWith("content://") ||
                    lower.startsWith("file://") ||
                    lower.startsWith("android.resource://") ||
                    lower.startsWith("/")
                if (!allowed) {
                    throw BadRequestException("URL d'image non autorisée : schéma invalide.")
                }
            }
        }
    }

    private fun hydrateProperties(rows: List<ResultRow>): List<PropertyDto> {
        if (rows.isEmpty()) return emptyList()
        val propIds = rows.map { it[PropertiesTable.id].value }
        val userIds = rows.flatMap {
            listOfNotNull(it[PropertiesTable.ownerId].value, it[PropertiesTable.managedByAgentId]?.value)
        }.distinct()

        val imagesByProp = PropertyImagesTable.selectAll()
            .where { PropertyImagesTable.propertyId inList propIds }
            .orderBy(PropertyImagesTable.displayOrder to SortOrder.ASC)
            .map {
                PropertyImageDto(
                    id = it[PropertyImagesTable.id].value,
                    propertyId = it[PropertyImagesTable.propertyId].value,
                    imageUrl = it[PropertyImagesTable.imageUrl],
                    isPrimary = it[PropertyImagesTable.isPrimary],
                    displayOrder = it[PropertyImagesTable.displayOrder]
                )
            }
            .groupBy { it.propertyId }

        val userNames = if (userIds.isNotEmpty()) {
            UsersTable.selectAll()
                .where { UsersTable.id inList userIds }
                .associate { it[UsersTable.id].value to "${it[UsersTable.firstName]} ${it[UsersTable.lastName]}" }
        } else emptyMap()

        return rows.map { row ->
            val propId = row[PropertiesTable.id].value
            val ownerId = row[PropertiesTable.ownerId].value
            val agentId = row[PropertiesTable.managedByAgentId]?.value
            PropertyDto(
                id = propId,
                ownerId = ownerId,
                ownerName = userNames[ownerId],
                managedByAgentId = agentId,
                agentName = agentId?.let { userNames[it] },
                title = row[PropertiesTable.title],
                description = row[PropertiesTable.description],
                price = row[PropertiesTable.price].toDouble(),
                currency = row[PropertiesTable.currency],
                propertyType = row[PropertiesTable.propertyType],
                transactionType = row[PropertiesTable.transactionType],
                status = row[PropertiesTable.status],
                address = row[PropertiesTable.address],
                city = row[PropertiesTable.city],
                district = row[PropertiesTable.district],
                region = row[PropertiesTable.region],
                adminDistrict = row[PropertiesTable.adminDistrict],
                commune = row[PropertiesTable.commune],
                fokontany = row[PropertiesTable.fokontany],
                quartier = row[PropertiesTable.quartier],
                communeGeoId = row[PropertiesTable.communeGeoId]?.value,
                latitude = row[PropertiesTable.latitude],
                longitude = row[PropertiesTable.longitude],
                area = row[PropertiesTable.area].toDouble(),
                bedrooms = row[PropertiesTable.bedrooms],
                bathrooms = row[PropertiesTable.bathrooms],
                rooms = row[PropertiesTable.rooms],
                floor = row[PropertiesTable.floor],
                parking = row[PropertiesTable.parking],
                viewCount = row[PropertiesTable.viewCount],
                rejectionReason = row[PropertiesTable.rejectionReason],
                archivedAtMillis = row[PropertiesTable.archivedAt]?.toEpochMillis(),
                transactionDateMillis = row[PropertiesTable.transactionDate]?.toEpochMillis(),
                finalPrice = row[PropertiesTable.finalPrice]?.toDouble(),
                archivedReason = row[PropertiesTable.archivedReason],
                finalizedTransactionType = row[PropertiesTable.finalizedTransactionType],
                images = imagesByProp[propId].orEmpty(),
                clientMutationUuid = row[PropertiesTable.clientMutationUuid]?.toString(),
                createdAtMillis = row[PropertiesTable.createdAt].toEpochMillis(),
                updatedAtMillis = row[PropertiesTable.updatedAt].toEpochMillis()
            )
        }
    }

    private fun loadUserFullName(userId: Long): String =
        UsersTable.selectAll()
            .where { UsersTable.id eq userId }
            .singleOrNull()
            ?.let { "${it[UsersTable.firstName]} ${it[UsersTable.lastName]}" }
            ?: "Utilisateur #$userId"
}
