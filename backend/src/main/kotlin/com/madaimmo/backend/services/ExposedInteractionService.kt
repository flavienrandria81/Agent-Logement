package com.madaimmo.backend.services

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.config.ConflictException
import com.madaimmo.backend.config.ForbiddenException
import com.madaimmo.backend.config.NotFoundException
import com.madaimmo.backend.db.tables.ConversationParticipantsTable
import com.madaimmo.backend.db.tables.ConversationsTable
import com.madaimmo.backend.db.tables.FavoritesTable
import com.madaimmo.backend.db.tables.MessagesTable
import com.madaimmo.backend.db.tables.NotificationsTable
import com.madaimmo.backend.db.tables.PropertiesTable
import com.madaimmo.backend.db.tables.PropertyAlertsTable
import com.madaimmo.backend.db.tables.PropertyInquiriesTable
import com.madaimmo.backend.db.tables.ReportsTable
import com.madaimmo.backend.db.tables.UsersTable
import com.madaimmo.backend.db.tables.VisitRequestsTable
import com.madaimmo.backend.models.dto.ConversationDto
import com.madaimmo.backend.models.dto.CreateInquiryRequestDto
import com.madaimmo.backend.models.dto.CreateReportRequestDto
import com.madaimmo.backend.models.dto.CreateVisitRequestDto
import com.madaimmo.backend.models.dto.EditMessageRequestDto
import com.madaimmo.backend.models.dto.FavoriteDto
import com.madaimmo.backend.models.dto.InquiryDto
import com.madaimmo.backend.models.dto.MessageDto
import com.madaimmo.backend.models.dto.MessageResponseDto
import com.madaimmo.backend.models.dto.NotificationDto
import com.madaimmo.backend.models.dto.PropertyAlertDto
import com.madaimmo.backend.models.dto.ReportDto
import com.madaimmo.backend.models.dto.RescheduleVisitRequestDto
import com.madaimmo.backend.models.dto.ResolveReportRequestDto
import com.madaimmo.backend.models.dto.SaveAlertRequestDto
import com.madaimmo.backend.models.dto.SendMessageRequestDto
import com.madaimmo.backend.models.dto.StartConversationRequestDto
import com.madaimmo.backend.models.dto.UpdateInquiryStatusRequestDto
import com.madaimmo.backend.models.dto.UpdateVisitStatusRequestDto
import com.madaimmo.backend.models.dto.VisitDto
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.services.DateTimeUtils.toEpochMillis
import com.madaimmo.backend.services.messaging.MessagingGateway
import com.madaimmo.backend.services.messaging.NotificationDispatchCommand
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update

class ExposedInteractionService(
    private val messagingGateway: MessagingGateway? = null
) : InteractionService {

    companion object {
        private val ALLOWED_INQUIRY_TYPES = setOf("RENTAL", "PURCHASE", "INFORMATION")
        private val ALLOWED_INQUIRY_STATUSES = setOf(
            "PENDING", "NEGOTIATION", "ACCEPTED", "REJECTED", "CANCELLED", "COMPLETED", "ARCHIVED"
        )
        private val ALLOWED_VISIT_STATUSES = setOf("PENDING", "ACCEPTED", "REJECTED", "CANCELLED", "COMPLETED")
        private val ALLOWED_REPORT_STATUSES = setOf("PENDING", "RESOLVED", "DISMISSED")

        internal fun validateVisitStatusTransition(currentStatus: String, newStatus: String) {
            val current = currentStatus.trim().uppercase()
            val target = newStatus.trim().uppercase()
            if (current in setOf("COMPLETED", "CANCELLED", "REJECTED")) {
                throw ConflictException("Une visite clôturée ($current) ne peut plus changer de statut.")
            }
            if (target == "PENDING") {
                throw BadRequestException("Impossible de repasser une visite au statut PENDING.")
            }
            if (target == "COMPLETED" && current != "ACCEPTED") {
                throw ConflictException("Seule une visite confirmée (ACCEPTED) peut être marquée comme effectuée.")
            }
        }

        internal fun validateVisitReschedulable(currentStatus: String) {
            val current = currentStatus.trim().uppercase()
            if (current !in setOf("PENDING", "ACCEPTED")) {
                throw ConflictException("Seule une visite en attente ou confirmée peut être reprogrammée (statut actuel : $current).")
            }
        }
    }

    override fun createInquiry(principal: AuthPrincipal, request: CreateInquiryRequestDto): InquiryDto {
        val (dto, commands) = transaction {
            val inquiryType = request.inquiryType.trim().uppercase()
            if (inquiryType !in ALLOWED_INQUIRY_TYPES) {
                throw BadRequestException("Type de demande invalide : $inquiryType.")
            }
            val mutationUuid = DateTimeUtils.parseUuidOrNull(request.clientMutationUuid)
            if (mutationUuid != null) {
                val existing = PropertyInquiriesTable.selectAll()
                    .where { PropertyInquiriesTable.clientMutationUuid eq mutationUuid }
                    .singleOrNull()
                if (existing != null) {
                    return@transaction mapInquiry(existing, loadPropertyTitle(existing[PropertyInquiriesTable.propertyId].value)) to emptyList<NotificationDispatchCommand>()
                }
            }

            val prop = PropertiesTable.selectAll()
                .where { (PropertiesTable.id eq request.propertyId) and PropertiesTable.deletedAt.isNull() }
                .singleOrNull() ?: throw NotFoundException("Bien immobilier #${request.propertyId} introuvable.")

            val ownerId = prop[PropertiesTable.ownerId].value
            val agentId = prop[PropertiesTable.managedByAgentId]?.value
            if (principal.userId == ownerId) {
                throw ForbiddenException("Le propriétaire ne peut pas soumettre une offre sur son propre bien.")
            }
            if (agentId != null && principal.userId == agentId) {
                throw ForbiddenException("L'agent mandaté ne peut pas soumettre une offre client sur le bien qu'il gère.")
            }
            if (prop[PropertiesTable.status] !in setOf("PUBLISHED", "RESERVED")) {
                throw ConflictException("Ce bien n'accepte pas de nouvelles offres dans son statut actuel (${prop[PropertiesTable.status]}).")
            }

            val hasActiveSame = PropertyInquiriesTable.selectAll().where {
                (PropertyInquiriesTable.propertyId eq request.propertyId) and
                    (PropertyInquiriesTable.userId eq principal.userId) and
                    (PropertyInquiriesTable.inquiryType eq inquiryType) and
                    (PropertyInquiriesTable.status inList listOf("PENDING", "NEGOTIATION")) and
                    PropertyInquiriesTable.deletedAt.isNull()
            }.any()
            if (hasActiveSame) {
                throw ConflictException("Vous avez déjà une demande active de ce type pour ce bien.")
            }

            val userRow = UsersTable.selectAll().where { UsersTable.id eq principal.userId }.single()
            val now = DateTimeUtils.nowUtc()
            val fullName = "${userRow[UsersTable.firstName]} ${userRow[UsersTable.lastName]}".trim()

            val id = PropertyInquiriesTable.insertAndGetId {
                it[PropertyInquiriesTable.userId] = principal.userId
                it[PropertyInquiriesTable.propertyId] = request.propertyId
                it[PropertyInquiriesTable.ownerId] = ownerId
                it[PropertyInquiriesTable.agentId] = agentId
                it[PropertyInquiriesTable.inquiryType] = inquiryType
                it[PropertyInquiriesTable.applicantName] = fullName
                it[PropertyInquiriesTable.applicantEmail] = userRow[UsersTable.email]
                it[PropertyInquiriesTable.applicantPhone] = request.applicantPhone.ifBlank { userRow[UsersTable.phone] }
                it[PropertyInquiriesTable.message] = request.message.trim()
                it[PropertyInquiriesTable.proposedPrice] = request.proposedPrice?.let { p ->
                    if (p < 0) throw BadRequestException("Le prix proposé ne peut pas être négatif.")
                    MoneyMath.money(p)
                }
                it[PropertyInquiriesTable.monthlyIncome] = request.monthlyIncome?.let { m ->
                    if (m < 0) throw BadRequestException("Le revenu mensuel ne peut pas être négatif.")
                    MoneyMath.money(m)
                }
                it[PropertyInquiriesTable.guarantorAvailable] = request.guarantorAvailable
                it[PropertyInquiriesTable.status] = "PENDING"
                it[PropertyInquiriesTable.clientMutationUuid] = mutationUuid
                it[PropertyInquiriesTable.createdAt] = now
                it[PropertyInquiriesTable.updatedAt] = now
            }.value

            val title = prop[PropertiesTable.title]
            val recipients = buildSet {
                add(ownerId)
                if (agentId != null) add(agentId)
            }
            val notifTitle = "Nouvelle demande ($inquiryType)"
            val notifBody = "$fullName a soumis une demande sur '$title'."
            val pendingCommands = recipients.map { targetId ->
                val notifId = insertNotification(
                    userId = targetId,
                    title = notifTitle,
                    message = notifBody,
                    type = "SYSTEM",
                    entityType = "INQUIRY",
                    entityId = id
                )
                NotificationDispatchCommand(
                    userId = targetId,
                    notificationId = notifId,
                    eventType = "INQUIRY_CREATED",
                    title = notifTitle,
                    body = notifBody,
                    data = mapOf("inquiryId" to id.toString(), "propertyId" to request.propertyId.toString()),
                    sendEmail = true,
                    sendSms = false,
                    sendPush = true
                )
            }

            val row = PropertyInquiriesTable.selectAll().where { PropertyInquiriesTable.id eq id }.single()
            mapInquiry(row, title) to pendingCommands
        }
        commands.forEach { messagingGateway?.dispatchNotification(it) }
        return dto
    }

    override fun listInquiries(principal: AuthPrincipal): List<InquiryDto> = transaction {
        val baseQuery = PropertyInquiriesTable.selectAll().where {
            val notDeleted = PropertyInquiriesTable.deletedAt.isNull()
            when (principal.role) {
                "ADMIN" -> notDeleted
                else -> notDeleted and (
                    (PropertyInquiriesTable.userId eq principal.userId) or
                        (PropertyInquiriesTable.ownerId eq principal.userId) or
                        (PropertyInquiriesTable.agentId eq principal.userId)
                    )
            }
        }.orderBy(PropertyInquiriesTable.createdAt, SortOrder.DESC)

        val rows = baseQuery.toList()
        val titles = loadPropertyTitles(rows.map { it[PropertyInquiriesTable.propertyId].value }.distinct())
        rows.map { mapInquiry(it, titles[it[PropertyInquiriesTable.propertyId].value]) }
    }

    override fun updateInquiryStatus(
        principal: AuthPrincipal,
        inquiryId: Long,
        request: UpdateInquiryStatusRequestDto
    ): InquiryDto {
        val (dto, command) = transaction {
            val newStatus = request.status.trim().uppercase()
            if (newStatus !in ALLOWED_INQUIRY_STATUSES) {
                throw BadRequestException("Statut d'offre invalide : $newStatus.")
            }

            val row = PropertyInquiriesTable.selectAll()
                .where { (PropertyInquiriesTable.id eq inquiryId) and PropertyInquiriesTable.deletedAt.isNull() }
                .singleOrNull() ?: throw NotFoundException("Offre/demande #$inquiryId introuvable.")

            val isApplicant = row[PropertyInquiriesTable.userId].value == principal.userId
            val isManager = row[PropertyInquiriesTable.ownerId].value == principal.userId ||
                row[PropertyInquiriesTable.agentId]?.value == principal.userId
            val isAdmin = principal.role == "ADMIN"

            if (newStatus == "CANCELLED") {
                if (!isApplicant && !isAdmin) {
                    throw ForbiddenException("Seul le demandeur ou un administrateur peut annuler cette offre.")
                }
            } else if (!isManager && !isAdmin) {
                throw ForbiddenException("Seul le propriétaire, l'agent mandaté ou l'administrateur peut traiter cette offre.")
            }

            val currentStatus = row[PropertyInquiriesTable.status]
            if (currentStatus in setOf("COMPLETED", "CANCELLED")) {
                throw ConflictException("Une offre déjà finalisée ou annulée ($currentStatus) ne peut plus être modifiée.")
            }
            if (newStatus == "ACCEPTED") {
                val propStatus = PropertiesTable.selectAll()
                    .where { PropertiesTable.id eq row[PropertyInquiriesTable.propertyId].value }
                    .singleOrNull()
                    ?.get(PropertiesTable.status)
                if (propStatus != null && propStatus !in setOf("PUBLISHED", "RESERVED")) {
                    throw ConflictException("Impossible d'accepter une offre sur un bien déjà finalisé ou archivé ($propStatus).")
                }
            }
            if (newStatus == "REJECTED" && request.rejectionReason.isNullOrBlank()) {
                throw BadRequestException("Un motif de refus est recommandé/requis lors du rejet d'une offre.")
            }

            // CRITICAL DOMAIN RULE: Accepting an inquiry NEVER marks the property RENTED or SOLD!
            // Finalization exclusively goes through PropertyContracts + confirmed payments.
            val now = DateTimeUtils.nowUtc()
            PropertyInquiriesTable.update({ PropertyInquiriesTable.id eq inquiryId }) {
                it[status] = newStatus
                it[processedByUserId] = principal.userId
                if (request.rejectionReason != null) {
                    it[rejectionReason] = request.rejectionReason.trim()
                }
                it[updatedAt] = now
            }

            val title = loadPropertyTitle(row[PropertyInquiriesTable.propertyId].value)
            val applicantId = row[PropertyInquiriesTable.userId].value
            val notifTitle = "Mise à jour de votre demande"
            val notifBody = "Votre demande sur '${title ?: "bien"}' est passée au statut $newStatus."
            val notifId = insertNotification(
                userId = applicantId,
                title = notifTitle,
                message = notifBody,
                type = "PROPERTY_STATUS",
                entityType = "INQUIRY",
                entityId = inquiryId
            )

            val updated = PropertyInquiriesTable.selectAll().where { PropertyInquiriesTable.id eq inquiryId }.single()
            mapInquiry(updated, title) to NotificationDispatchCommand(
                userId = applicantId,
                notificationId = notifId,
                eventType = "INQUIRY_STATUS_$newStatus",
                title = notifTitle,
                body = notifBody,
                data = mapOf("inquiryId" to inquiryId.toString()),
                sendEmail = true,
                sendSms = newStatus in setOf("ACCEPTED", "REJECTED"),
                sendPush = true
            )
        }
        messagingGateway?.dispatchNotification(command)
        return dto
    }

    override fun deleteInquiry(principal: AuthPrincipal, inquiryId: Long): MessageResponseDto = transaction {
        val row = PropertyInquiriesTable.selectAll()
            .where { (PropertyInquiriesTable.id eq inquiryId) and PropertyInquiriesTable.deletedAt.isNull() }
            .singleOrNull() ?: throw NotFoundException("Offre #$inquiryId introuvable.")

        val allowed = principal.role == "ADMIN" ||
            row[PropertyInquiriesTable.userId].value == principal.userId ||
            row[PropertyInquiriesTable.ownerId].value == principal.userId ||
            row[PropertyInquiriesTable.agentId]?.value == principal.userId
        if (!allowed) {
            throw ForbiddenException("Accès refusé pour supprimer cette offre.")
        }
        val now = DateTimeUtils.nowUtc()
        PropertyInquiriesTable.update({ PropertyInquiriesTable.id eq inquiryId }) {
            it[deletedAt] = now
            it[updatedAt] = now
        }
        MessageResponseDto("Offre #$inquiryId supprimée.")
    }

    override fun createVisit(principal: AuthPrincipal, request: CreateVisitRequestDto): VisitDto {
        val (dto, commands) = transaction {
            val requestedDate = DateTimeUtils.parseLocalDate(request.requestedDate)
            val requestedTime = request.requestedTime.trim()
            if (requestedTime.isBlank()) throw BadRequestException("L'heure souhaitée est obligatoire.")

            val mutationUuid = DateTimeUtils.parseUuidOrNull(request.clientMutationUuid)
            if (mutationUuid != null) {
                val existing = VisitRequestsTable.selectAll()
                    .where { VisitRequestsTable.clientMutationUuid eq mutationUuid }
                    .singleOrNull()
                if (existing != null) return@transaction mapVisit(existing) to emptyList<NotificationDispatchCommand>()
            }

            val prop = PropertiesTable.selectAll()
                .where { (PropertiesTable.id eq request.propertyId) and PropertiesTable.deletedAt.isNull() }
                .singleOrNull() ?: throw NotFoundException("Bien immobilier #${request.propertyId} introuvable.")

            val propStatus = prop[PropertiesTable.status]
            if (propStatus !in setOf("PUBLISHED", "RESERVED")) {
                throw ConflictException("Ce bien n'accepte pas de demandes de visite dans son statut actuel ($propStatus).")
            }

            val ownerId = prop[PropertiesTable.ownerId].value
            val agentId = prop[PropertiesTable.managedByAgentId]?.value
            if (principal.userId == ownerId || (agentId != null && principal.userId == agentId)) {
                throw ForbiddenException("Le propriétaire ou l'agent mandaté ne peut pas demander une visite client sur ce bien.")
            }

            val slotBusy = VisitRequestsTable.selectAll().where {
                (VisitRequestsTable.propertyId eq request.propertyId) and
                    (VisitRequestsTable.requestedDate eq requestedDate) and
                    (VisitRequestsTable.requestedTime eq requestedTime) and
                    (VisitRequestsTable.status inList listOf("PENDING", "ACCEPTED"))
            }.any()
            if (slotBusy) {
                throw ConflictException("Ce créneau ($requestedDate à $requestedTime) est déjà réservé sur ce bien.")
            }

            val now = DateTimeUtils.nowUtc()
            val id = VisitRequestsTable.insertAndGetId {
                it[userId] = principal.userId
                it[propertyId] = request.propertyId
                it[VisitRequestsTable.ownerId] = ownerId
                it[VisitRequestsTable.agentId] = agentId
                it[VisitRequestsTable.requestedDate] = requestedDate
                it[VisitRequestsTable.requestedTime] = requestedTime
                it[message] = request.message.trim()
                it[status] = "PENDING"
                it[clientMutationUuid] = mutationUuid
                it[createdAt] = now
                it[updatedAt] = now
            }.value

            val recipients = buildSet {
                add(ownerId)
                if (agentId != null) add(agentId)
            }
            val notifTitle = "Nouvelle demande de visite"
            val notifBody = "Visite souhaitée le $requestedDate à $requestedTime pour '${prop[PropertiesTable.title]}'."
            val pendingCommands = recipients.map { targetId ->
                val notifId = insertNotification(
                    userId = targetId,
                    title = notifTitle,
                    message = notifBody,
                    type = "VISIT_REQUEST",
                    entityType = "VISIT",
                    entityId = id
                )
                NotificationDispatchCommand(
                    userId = targetId,
                    notificationId = notifId,
                    eventType = "VISIT_REQUEST_CREATED",
                    title = notifTitle,
                    body = notifBody,
                    data = mapOf("visitId" to id.toString(), "propertyId" to request.propertyId.toString()),
                    sendEmail = true,
                    sendSms = false,
                    sendPush = true
                )
            }

            mapVisit(VisitRequestsTable.selectAll().where { VisitRequestsTable.id eq id }.single()) to pendingCommands
        }
        commands.forEach { messagingGateway?.dispatchNotification(it) }
        return dto
    }

    override fun listVisits(principal: AuthPrincipal): List<VisitDto> = transaction {
        val query = VisitRequestsTable.selectAll().let { base ->
            if (principal.role == "ADMIN") base else base.where {
                (VisitRequestsTable.userId eq principal.userId) or
                    (VisitRequestsTable.ownerId eq principal.userId) or
                    (VisitRequestsTable.agentId eq principal.userId)
            }
        }
        query.orderBy(VisitRequestsTable.requestedDate, SortOrder.DESC).map(::mapVisit)
    }

    override fun updateVisitStatus(
        principal: AuthPrincipal,
        visitId: Long,
        request: UpdateVisitStatusRequestDto
    ): VisitDto {
        val (dto, command) = transaction {
            val newStatus = request.status.trim().uppercase()
            if (newStatus !in ALLOWED_VISIT_STATUSES) {
                throw BadRequestException("Statut de visite invalide : $newStatus.")
            }

            val row = VisitRequestsTable.selectAll().where { VisitRequestsTable.id eq visitId }.singleOrNull()
                ?: throw NotFoundException("Visite #$visitId introuvable.")

            val isApplicant = row[VisitRequestsTable.userId].value == principal.userId
            val isManager = row[VisitRequestsTable.ownerId].value == principal.userId ||
                row[VisitRequestsTable.agentId]?.value == principal.userId
            val isAdmin = principal.role == "ADMIN"

            if (newStatus == "CANCELLED") {
                if (!isApplicant && !isManager && !isAdmin) {
                    throw ForbiddenException("Accès refusé pour annuler cette visite.")
                }
            } else if (!isManager && !isAdmin) {
                throw ForbiddenException("Seul le propriétaire, l'agent mandaté ou l'administrateur peut modifier ce statut.")
            }

            validateVisitStatusTransition(row[VisitRequestsTable.status], newStatus)

            val now = DateTimeUtils.nowUtc()
            VisitRequestsTable.update({ VisitRequestsTable.id eq visitId }) {
                it[status] = newStatus
                if (newStatus in setOf("REJECTED", "CANCELLED") && request.reason.isNotBlank()) {
                    it[cancellationReason] = request.reason.trim()
                }
                if (newStatus == "COMPLETED") {
                    it[completedNotes] = request.completedNotes.trim()
                    it[completedAt] = now
                }
                it[updatedAt] = now
            }

            val visitorId = row[VisitRequestsTable.userId].value
            val notifTitle = "Statut de visite mis à jour"
            val notifBody = "Votre demande de visite du ${row[VisitRequestsTable.requestedDate]} est maintenant $newStatus."
            val notifId = insertNotification(
                userId = visitorId,
                title = notifTitle,
                message = notifBody,
                type = "VISIT_REQUEST",
                entityType = "VISIT",
                entityId = visitId
            )

            mapVisit(VisitRequestsTable.selectAll().where { VisitRequestsTable.id eq visitId }.single()) to
                NotificationDispatchCommand(
                    userId = visitorId,
                    notificationId = notifId,
                    eventType = "VISIT_STATUS_$newStatus",
                    title = notifTitle,
                    body = notifBody,
                    data = mapOf("visitId" to visitId.toString()),
                    sendEmail = true,
                    sendSms = newStatus in setOf("ACCEPTED", "REJECTED", "CANCELLED"),
                    sendPush = true
                )
        }
        messagingGateway?.dispatchNotification(command)
        return dto
    }

    override fun rescheduleVisit(
        principal: AuthPrincipal,
        visitId: Long,
        request: RescheduleVisitRequestDto
    ): VisitDto {
        val (dto, commands) = transaction {
            val oldRow = VisitRequestsTable.selectAll().where { VisitRequestsTable.id eq visitId }.singleOrNull()
                ?: throw NotFoundException("Visite #$visitId introuvable.")
            val isAllowed = principal.role == "ADMIN" ||
                oldRow[VisitRequestsTable.userId].value == principal.userId ||
                oldRow[VisitRequestsTable.ownerId].value == principal.userId ||
                oldRow[VisitRequestsTable.agentId]?.value == principal.userId
            if (!isAllowed) throw ForbiddenException("Accès refusé pour reprogrammer cette visite.")

            validateVisitReschedulable(oldRow[VisitRequestsTable.status])

            val newDate = DateTimeUtils.parseLocalDate(request.requestedDate)
            val newTime = request.requestedTime.trim()
            if (newTime.isBlank()) throw BadRequestException("L'heure souhaitée est obligatoire.")

            val propId = oldRow[VisitRequestsTable.propertyId].value
            val slotBusy = VisitRequestsTable.selectAll().where {
                (VisitRequestsTable.propertyId eq propId) and
                    (VisitRequestsTable.id neq visitId) and
                    (VisitRequestsTable.requestedDate eq newDate) and
                    (VisitRequestsTable.requestedTime eq newTime) and
                    (VisitRequestsTable.status inList listOf("PENDING", "ACCEPTED"))
            }.any()
            if (slotBusy) {
                throw ConflictException("Ce créneau ($newDate à $newTime) est déjà réservé sur ce bien.")
            }

            val now = DateTimeUtils.nowUtc()
            VisitRequestsTable.update({ VisitRequestsTable.id eq visitId }) {
                it[status] = "CANCELLED"
                it[cancellationReason] = request.reason.ifBlank { "Reprogrammée" }
                it[updatedAt] = now
            }

            val visitorId = oldRow[VisitRequestsTable.userId].value
            val ownerId = oldRow[VisitRequestsTable.ownerId].value
            val agentId = oldRow[VisitRequestsTable.agentId]?.value

            val newId = VisitRequestsTable.insertAndGetId {
                it[userId] = visitorId
                it[propertyId] = propId
                it[VisitRequestsTable.ownerId] = ownerId
                it[VisitRequestsTable.agentId] = agentId
                it[requestedDate] = newDate
                it[requestedTime] = newTime
                it[message] = oldRow[VisitRequestsTable.message]
                it[status] = "PENDING"
                it[rescheduledFromVisitId] = visitId
                it[createdAt] = now
                it[updatedAt] = now
            }.value

            val recipients = buildSet {
                add(visitorId)
                add(ownerId)
                if (agentId != null) add(agentId)
            }.filter { it != principal.userId }
            val notifTitle = "Visite reprogrammée"
            val notifBody = "La visite a été reprogrammée pour le $newDate à $newTime."
            val pendingCommands = recipients.map { targetId ->
                val notifId = insertNotification(
                    userId = targetId,
                    title = notifTitle,
                    message = notifBody,
                    type = "VISIT_REQUEST",
                    entityType = "VISIT",
                    entityId = newId
                )
                NotificationDispatchCommand(
                    userId = targetId,
                    notificationId = notifId,
                    eventType = "VISIT_RESCHEDULED",
                    title = notifTitle,
                    body = notifBody,
                    data = mapOf("visitId" to newId.toString()),
                    sendEmail = true,
                    sendSms = false,
                    sendPush = true
                )
            }

            mapVisit(VisitRequestsTable.selectAll().where { VisitRequestsTable.id eq newId }.single()) to pendingCommands
        }
        commands.forEach { messagingGateway?.dispatchNotification(it) }
        return dto
    }

    override fun startOrGetConversation(
        principal: AuthPrincipal,
        request: StartConversationRequestDto
    ): ConversationDto = transaction {
        if (request.recipientId == principal.userId) {
            throw BadRequestException("Impossible de démarrer une conversation avec vous-même.")
        }
        val prop = PropertiesTable.selectAll()
            .where { (PropertiesTable.id eq request.propertyId) and PropertiesTable.deletedAt.isNull() }
            .singleOrNull() ?: throw NotFoundException("Bien immobilier #${request.propertyId} introuvable.")
        val recipientRow = UsersTable.selectAll()
            .where { (UsersTable.id eq request.recipientId) and UsersTable.deletedAt.isNull() }
            .singleOrNull() ?: throw NotFoundException("Destinataire #${request.recipientId} introuvable.")
        if (recipientRow[UsersTable.isSuspended] || recipientRow[UsersTable.accountStatus] == "REJECTED") {
            throw ForbiddenException("Le destinataire sélectionné n'est pas joignable.")
        }

        val ownerId = prop[PropertiesTable.ownerId].value
        val agentId = prop[PropertiesTable.managedByAgentId]?.value
        val participantIds = setOf(principal.userId, request.recipientId)
        val involvesManagerOrAdmin = principal.role == "ADMIN" ||
            recipientRow[UsersTable.role] == "ADMIN" ||
            ownerId in participantIds ||
            (agentId != null && agentId in participantIds)
        if (!involvesManagerOrAdmin) {
            throw ForbiddenException("Une conversation sur ce bien doit impliquer son propriétaire, son agent mandaté ou un administrateur.")
        }
        val callerIsManagerOrAdmin = principal.role == "ADMIN" || principal.userId == ownerId || principal.userId == agentId
        if (prop[PropertiesTable.status] !in setOf("PUBLISHED", "RESERVED") && !callerIsManagerOrAdmin) {
            throw ConflictException("Ce bien n'accepte pas de nouveaux messages dans son statut actuel (${prop[PropertiesTable.status]}).")
        }

        val myConversations = ConversationParticipantsTable.selectAll()
            .where { ConversationParticipantsTable.userId eq principal.userId }
            .map { it[ConversationParticipantsTable.conversationId].value }
            .toSet()

        val candidateConvId = if (myConversations.isEmpty()) {
            null
        } else {
            ConversationsTable.selectAll()
                .where { (ConversationsTable.propertyId eq request.propertyId) and (ConversationsTable.id inList myConversations) }
                .map { it[ConversationsTable.id].value }
                .firstOrNull { convId ->
                    ConversationParticipantsTable.selectAll().where {
                        (ConversationParticipantsTable.conversationId eq convId) and
                            (ConversationParticipantsTable.userId eq request.recipientId)
                    }.any()
                }
        }

        val now = DateTimeUtils.nowUtc()
        val convId = candidateConvId ?: ConversationsTable.insertAndGetId {
            it[propertyId] = request.propertyId
            it[createdAt] = now
            it[updatedAt] = now
        }.value.also { newConvId ->
            listOf(principal.userId, request.recipientId).distinct().forEach { participantId ->
                ConversationParticipantsTable.insert {
                    it[conversationId] = newConvId
                    it[userId] = participantId
                    it[joinedAt] = now
                }
            }
        }

        buildConversationDto(convId, principal.userId, prop[PropertiesTable.title])
    }

    override fun listConversations(principal: AuthPrincipal): List<ConversationDto> = transaction {
        val convIds = if (principal.role == "ADMIN") {
            ConversationsTable.selectAll().map { it[ConversationsTable.id].value }
        } else {
            ConversationParticipantsTable.selectAll()
                .where { ConversationParticipantsTable.userId eq principal.userId }
                .map { it[ConversationParticipantsTable.conversationId].value }
        }
        if (convIds.isEmpty()) return@transaction emptyList()

        val convRows = ConversationsTable.selectAll()
            .where { (ConversationsTable.id inList convIds) and ConversationsTable.archivedAt.isNull() }
            .orderBy(ConversationsTable.updatedAt, SortOrder.DESC)
            .toList()
        val titles = loadPropertyTitles(convRows.map { it[ConversationsTable.propertyId].value }.distinct())
        convRows.map { row ->
            buildConversationDto(
                convId = row[ConversationsTable.id].value,
                viewerUserId = principal.userId,
                propertyTitle = titles[row[ConversationsTable.propertyId].value] ?: ""
            )
        }
    }

    override fun listMessages(principal: AuthPrincipal, conversationId: Long): List<MessageDto> = transaction {
        assertConversationAccess(principal, conversationId)
        val rows = MessagesTable.selectAll()
            .where { (MessagesTable.conversationId eq conversationId) and MessagesTable.deletedAt.isNull() }
            .orderBy(MessagesTable.createdAt, SortOrder.ASC)
            .toList()
        val senderNames = loadUserFullNames(rows.map { it[MessagesTable.senderId].value }.distinct())
        rows.map { mapMessage(it, senderNames[it[MessagesTable.senderId].value] ?: "") }
    }

    override fun sendMessage(
        principal: AuthPrincipal,
        conversationId: Long,
        request: SendMessageRequestDto
    ): MessageDto {
        val (dto, commands) = transaction {
            assertConversationAccess(principal, conversationId)
            val content = request.content.trim()
            if (content.isBlank()) throw BadRequestException("Le contenu du message ne peut pas être vide.")

            val mutationUuid = DateTimeUtils.parseUuidOrNull(request.clientMutationUuid)
            if (mutationUuid != null) {
                val existing = MessagesTable.selectAll()
                    .where { MessagesTable.clientMutationUuid eq mutationUuid }
                    .singleOrNull()
                if (existing != null) {
                    val senderName = loadUserFullNames(listOf(existing[MessagesTable.senderId].value))[existing[MessagesTable.senderId].value] ?: ""
                    return@transaction mapMessage(existing, senderName) to emptyList<NotificationDispatchCommand>()
                }
            }

            val now = DateTimeUtils.nowUtc()
            val msgId = MessagesTable.insertAndGetId {
                it[MessagesTable.conversationId] = conversationId
                it[senderId] = principal.userId
                it[MessagesTable.content] = content
                it[isRead] = false
                it[isEdited] = false
                it[clientMutationUuid] = mutationUuid
                it[createdAt] = now
                it[updatedAt] = now
            }.value

            ConversationsTable.update({ ConversationsTable.id eq conversationId }) {
                it[updatedAt] = now
            }

            val participants = ConversationParticipantsTable.selectAll()
                .where { ConversationParticipantsTable.conversationId eq conversationId }
                .map { it[ConversationParticipantsTable.userId].value }
                .filter { it != principal.userId }
            val senderName = loadUserFullNames(listOf(principal.userId))[principal.userId] ?: "Utilisateur"

            val notifTitle = "Nouveau message de $senderName"
            val notifBody = content.take(120)
            val pendingCommands = participants.map { targetId ->
                val notifId = insertNotification(
                    userId = targetId,
                    title = notifTitle,
                    message = notifBody,
                    type = "MESSAGE",
                    entityType = "CONVERSATION",
                    entityId = conversationId
                )
                NotificationDispatchCommand(
                    userId = targetId,
                    notificationId = notifId,
                    eventType = "NEW_MESSAGE",
                    title = notifTitle,
                    body = notifBody,
                    data = mapOf("conversationId" to conversationId.toString()),
                    sendEmail = false,
                    sendSms = false,
                    sendPush = true
                )
            }

            val row = MessagesTable.selectAll().where { MessagesTable.id eq msgId }.single()
            mapMessage(row, senderName) to pendingCommands
        }
        commands.forEach { messagingGateway?.dispatchNotification(it) }
        return dto
    }

    override fun editMessage(
        principal: AuthPrincipal,
        messageId: Long,
        request: EditMessageRequestDto
    ): MessageDto = transaction {
        val content = request.content.trim()
        if (content.isBlank()) throw BadRequestException("Le contenu du message ne peut pas être vide.")
        val row = MessagesTable.selectAll()
            .where { (MessagesTable.id eq messageId) and MessagesTable.deletedAt.isNull() }
            .singleOrNull() ?: throw NotFoundException("Message #$messageId introuvable.")
        if (row[MessagesTable.senderId].value != principal.userId && principal.role != "ADMIN") {
            throw ForbiddenException("Vous ne pouvez modifier que vos propres messages.")
        }
        val now = DateTimeUtils.nowUtc()
        MessagesTable.update({ MessagesTable.id eq messageId }) {
            it[MessagesTable.content] = content
            it[isEdited] = true
            it[updatedAt] = now
        }
        val updated = MessagesTable.selectAll().where { MessagesTable.id eq messageId }.single()
        val senderName = loadUserFullNames(listOf(updated[MessagesTable.senderId].value))[updated[MessagesTable.senderId].value] ?: ""
        mapMessage(updated, senderName)
    }

    override fun deleteMessage(principal: AuthPrincipal, messageId: Long): MessageResponseDto = transaction {
        val row = MessagesTable.selectAll()
            .where { (MessagesTable.id eq messageId) and MessagesTable.deletedAt.isNull() }
            .singleOrNull() ?: throw NotFoundException("Message #$messageId introuvable.")
        if (row[MessagesTable.senderId].value != principal.userId && principal.role != "ADMIN") {
            throw ForbiddenException("Vous ne pouvez supprimer que vos propres messages.")
        }
        val now = DateTimeUtils.nowUtc()
        MessagesTable.update({ MessagesTable.id eq messageId }) {
            it[deletedAt] = now
            it[updatedAt] = now
        }
        MessageResponseDto("Message #$messageId supprimé.")
    }

    override fun markConversationRead(principal: AuthPrincipal, conversationId: Long): MessageResponseDto = transaction {
        assertConversationAccess(principal, conversationId)
        val now = DateTimeUtils.nowUtc()
        MessagesTable.update({
            (MessagesTable.conversationId eq conversationId) and
                (MessagesTable.senderId neq principal.userId) and
                (MessagesTable.isRead eq false)
        }) {
            it[isRead] = true
            it[updatedAt] = now
        }
        MessageResponseDto("Conversation #$conversationId marquée comme lue.")
    }

    override fun listNotifications(principal: AuthPrincipal): List<NotificationDto> = transaction {
        NotificationsTable.selectAll()
            .where { NotificationsTable.userId eq principal.userId }
            .orderBy(NotificationsTable.createdAt, SortOrder.DESC)
            .limit(100)
            .map(::mapNotification)
    }

    override fun markNotificationRead(principal: AuthPrincipal, notificationId: Long): MessageResponseDto = transaction {
        val row = NotificationsTable.selectAll().where { NotificationsTable.id eq notificationId }.singleOrNull()
            ?: throw NotFoundException("Notification #$notificationId introuvable.")
        if (row[NotificationsTable.userId].value != principal.userId && principal.role != "ADMIN") {
            throw ForbiddenException("Accès refusé à cette notification.")
        }
        NotificationsTable.update({ NotificationsTable.id eq notificationId }) {
            it[isRead] = true
        }
        MessageResponseDto("Notification marquée comme lue.")
    }

    override fun markAllNotificationsRead(principal: AuthPrincipal): MessageResponseDto = transaction {
        NotificationsTable.update({ NotificationsTable.userId eq principal.userId }) {
            it[isRead] = true
        }
        MessageResponseDto("Toutes les notifications ont été marquées comme lues.")
    }

    override fun listFavorites(principal: AuthPrincipal): List<FavoriteDto> = transaction {
        FavoritesTable.selectAll()
            .where { FavoritesTable.userId eq principal.userId }
            .orderBy(FavoritesTable.createdAt, SortOrder.DESC)
            .map {
                FavoriteDto(
                    userId = it[FavoritesTable.userId].value,
                    propertyId = it[FavoritesTable.propertyId].value,
                    createdAtMillis = it[FavoritesTable.createdAt].toEpochMillis()
                )
            }
    }

    override fun toggleFavorite(principal: AuthPrincipal, propertyId: Long): Map<String, Boolean> = transaction {
        val propExists = PropertiesTable.selectAll()
            .where { (PropertiesTable.id eq propertyId) and PropertiesTable.deletedAt.isNull() }
            .any()
        if (!propExists) throw NotFoundException("Bien immobilier #$propertyId introuvable.")

        val alreadyFavorite = FavoritesTable.selectAll().where {
            (FavoritesTable.userId eq principal.userId) and (FavoritesTable.propertyId eq propertyId)
        }.any()
        if (alreadyFavorite) {
            FavoritesTable.deleteWhere {
                (userId eq principal.userId) and (FavoritesTable.propertyId eq propertyId)
            }
            mapOf("isFavorite" to false)
        } else {
            FavoritesTable.insert {
                it[userId] = principal.userId
                it[FavoritesTable.propertyId] = propertyId
                it[createdAt] = DateTimeUtils.nowUtc()
            }
            mapOf("isFavorite" to true)
        }
    }

    override fun listAlerts(principal: AuthPrincipal): List<PropertyAlertDto> = transaction {
        PropertyAlertsTable.selectAll()
            .where { PropertyAlertsTable.userId eq principal.userId }
            .orderBy(PropertyAlertsTable.createdAt, SortOrder.DESC)
            .map(::mapAlert)
    }

    override fun createAlert(principal: AuthPrincipal, request: SaveAlertRequestDto): PropertyAlertDto = transaction {
        val title = request.title.trim()
        if (title.isBlank()) throw BadRequestException("Le titre de l'alerte est obligatoire.")
        val now = DateTimeUtils.nowUtc()
        val id = PropertyAlertsTable.insertAndGetId {
            it[userId] = principal.userId
            it[PropertyAlertsTable.title] = title
            it[query] = request.query.trim()
            it[city] = request.city.trim()
            it[propertyType] = request.propertyType?.trim()?.uppercase()?.ifBlank { null }
            it[transactionType] = request.transactionType?.trim()?.uppercase()?.ifBlank { null }
            it[maxPrice] = request.maxPrice?.let(MoneyMath::money)
            it[minArea] = request.minArea?.let(MoneyMath::money)
            it[isActive] = true
            it[createdAt] = now
            it[updatedAt] = now
        }.value
        mapAlert(PropertyAlertsTable.selectAll().where { PropertyAlertsTable.id eq id }.single())
    }

    override fun deleteAlert(principal: AuthPrincipal, alertId: Long): MessageResponseDto = transaction {
        val row = PropertyAlertsTable.selectAll().where { PropertyAlertsTable.id eq alertId }.singleOrNull()
            ?: throw NotFoundException("Alerte #$alertId introuvable.")
        if (row[PropertyAlertsTable.userId].value != principal.userId && principal.role != "ADMIN") {
            throw ForbiddenException("Accès refusé pour supprimer cette alerte.")
        }
        PropertyAlertsTable.deleteWhere { id eq alertId }
        MessageResponseDto("Alerte #$alertId supprimée.")
    }

    override fun createReport(principal: AuthPrincipal, request: CreateReportRequestDto): ReportDto {
        val reason = request.reason.trim()
        if (reason.isBlank()) throw BadRequestException("Le motif du signalement est obligatoire.")
        val reportDto = transaction {
            val propExists = PropertiesTable.selectAll()
                .where { (PropertiesTable.id eq request.propertyId) and PropertiesTable.deletedAt.isNull() }
                .any()
            if (!propExists) throw NotFoundException("Bien immobilier #${request.propertyId} introuvable.")

            val now = DateTimeUtils.nowUtc()
            val id = ReportsTable.insertAndGetId {
                it[userId] = principal.userId
                it[propertyId] = request.propertyId
                it[ReportsTable.reason] = reason
                it[description] = request.description.trim()
                it[status] = "PENDING"
                it[createdAt] = now
                it[updatedAt] = now
            }.value
            mapReport(ReportsTable.selectAll().where { ReportsTable.id eq id }.single())
        }
        messagingGateway?.dispatchToActiveAdmins(
            eventType = "PROPERTY_REPORTED",
            title = "Nouveau signalement d'annonce (#${request.propertyId})",
            body = "Motif : $reason",
            sendEmail = true,
            sendSms = false,
            sendPush = true
        )
        return reportDto
    }

    override fun listReports(principal: AuthPrincipal): List<ReportDto> = transaction {
        val query = if (principal.role == "ADMIN") {
            ReportsTable.selectAll()
        } else {
            ReportsTable.selectAll().where { ReportsTable.userId eq principal.userId }
        }
        query.orderBy(ReportsTable.createdAt, SortOrder.DESC).map(::mapReport)
    }

    override fun resolveReport(
        principal: AuthPrincipal,
        reportId: Long,
        request: ResolveReportRequestDto
    ): ReportDto = transaction {
        if (principal.role != "ADMIN") {
            throw ForbiddenException("Seul l'administrateur peut clôturer un signalement.")
        }
        val status = request.status.trim().uppercase()
        if (status !in ALLOWED_REPORT_STATUSES) {
            throw BadRequestException("Statut de signalement invalide : $status.")
        }
        ReportsTable.selectAll().where { ReportsTable.id eq reportId }.singleOrNull()
            ?: throw NotFoundException("Signalement #$reportId introuvable.")

        val now = DateTimeUtils.nowUtc()
        ReportsTable.update({ ReportsTable.id eq reportId }) {
            it[ReportsTable.status] = status
            it[resolvedBy] = principal.userId
            it[resolvedAt] = now
            it[updatedAt] = now
        }
        mapReport(ReportsTable.selectAll().where { ReportsTable.id eq reportId }.single())
    }

    private fun assertConversationAccess(principal: AuthPrincipal, conversationId: Long) {
        val convExists = ConversationsTable.selectAll()
            .where { (ConversationsTable.id eq conversationId) and ConversationsTable.archivedAt.isNull() }
            .any()
        if (!convExists) throw NotFoundException("Conversation #$conversationId introuvable.")
        if (principal.role == "ADMIN") return
        val isParticipant = ConversationParticipantsTable.selectAll().where {
            (ConversationParticipantsTable.conversationId eq conversationId) and
                (ConversationParticipantsTable.userId eq principal.userId)
        }.any()
        if (!isParticipant) {
            throw ForbiddenException("Vous ne participez pas à cette conversation.")
        }
    }

    private fun buildConversationDto(convId: Long, viewerUserId: Long, propertyTitle: String): ConversationDto {
        val convRow = ConversationsTable.selectAll().where { ConversationsTable.id eq convId }.single()
        val participants = ConversationParticipantsTable.selectAll()
            .where { ConversationParticipantsTable.conversationId eq convId }
            .map { it[ConversationParticipantsTable.userId].value }
        val lastMsg = MessagesTable.selectAll()
            .where { (MessagesTable.conversationId eq convId) and MessagesTable.deletedAt.isNull() }
            .orderBy(MessagesTable.createdAt, SortOrder.DESC)
            .limit(1)
            .singleOrNull()
        val unread = MessagesTable.selectAll().where {
            (MessagesTable.conversationId eq convId) and
                MessagesTable.deletedAt.isNull() and
                (MessagesTable.senderId neq viewerUserId) and
                (MessagesTable.isRead eq false)
        }.count().toInt()
        return ConversationDto(
            id = convId,
            propertyId = convRow[ConversationsTable.propertyId].value,
            propertyTitle = propertyTitle,
            participantIds = participants,
            lastMessage = lastMsg?.get(MessagesTable.content),
            unreadCount = unread,
            createdAtMillis = convRow[ConversationsTable.createdAt].toEpochMillis(),
            updatedAtMillis = convRow[ConversationsTable.updatedAt].toEpochMillis()
        )
    }

    private fun insertNotification(
        userId: Long,
        title: String,
        message: String,
        type: String,
        entityType: String?,
        entityId: Long?
    ): Long = NotificationsTable.insertAndGetId {
        it[NotificationsTable.userId] = userId
        it[NotificationsTable.title] = title.take(255)
        it[NotificationsTable.message] = message
        it[NotificationsTable.type] = type
        it[isRead] = false
        it[relatedEntityType] = entityType
        it[relatedEntityId] = entityId
        it[createdAt] = DateTimeUtils.nowUtc()
    }.value

    private fun loadPropertyTitle(propertyId: Long): String? =
        PropertiesTable.selectAll()
            .where { PropertiesTable.id eq propertyId }
            .singleOrNull()
            ?.get(PropertiesTable.title)

    private fun loadPropertyTitles(propertyIds: List<Long>): Map<Long, String> {
        if (propertyIds.isEmpty()) return emptyMap()
        return PropertiesTable.selectAll()
            .where { PropertiesTable.id inList propertyIds }
            .associate { it[PropertiesTable.id].value to it[PropertiesTable.title] }
    }

    private fun loadUserFullNames(userIds: List<Long>): Map<Long, String> {
        if (userIds.isEmpty()) return emptyMap()
        return UsersTable.selectAll()
            .where { UsersTable.id inList userIds }
            .associate {
                it[UsersTable.id].value to "${it[UsersTable.firstName]} ${it[UsersTable.lastName]}".trim()
            }
    }

    private fun mapInquiry(row: ResultRow, propertyTitle: String?): InquiryDto = InquiryDto(
        id = row[PropertyInquiriesTable.id].value,
        userId = row[PropertyInquiriesTable.userId].value,
        propertyId = row[PropertyInquiriesTable.propertyId].value,
        ownerId = row[PropertyInquiriesTable.ownerId].value,
        agentId = row[PropertyInquiriesTable.agentId]?.value,
        inquiryType = row[PropertyInquiriesTable.inquiryType],
        applicantName = row[PropertyInquiriesTable.applicantName],
        applicantEmail = row[PropertyInquiriesTable.applicantEmail],
        applicantPhone = row[PropertyInquiriesTable.applicantPhone],
        message = row[PropertyInquiriesTable.message],
        proposedPrice = row[PropertyInquiriesTable.proposedPrice]?.toDouble(),
        monthlyIncome = row[PropertyInquiriesTable.monthlyIncome]?.toDouble(),
        guarantorAvailable = row[PropertyInquiriesTable.guarantorAvailable],
        status = row[PropertyInquiriesTable.status],
        processedByUserId = row[PropertyInquiriesTable.processedByUserId]?.value,
        rejectionReason = row[PropertyInquiriesTable.rejectionReason],
        propertyTitle = propertyTitle,
        clientMutationUuid = row[PropertyInquiriesTable.clientMutationUuid]?.toString(),
        createdAtMillis = row[PropertyInquiriesTable.createdAt].toEpochMillis(),
        updatedAtMillis = row[PropertyInquiriesTable.updatedAt].toEpochMillis()
    )

    private fun mapVisit(row: ResultRow): VisitDto = VisitDto(
        id = row[VisitRequestsTable.id].value,
        userId = row[VisitRequestsTable.userId].value,
        propertyId = row[VisitRequestsTable.propertyId].value,
        ownerId = row[VisitRequestsTable.ownerId].value,
        agentId = row[VisitRequestsTable.agentId]?.value,
        requestedDate = row[VisitRequestsTable.requestedDate].toString(),
        requestedTime = row[VisitRequestsTable.requestedTime],
        message = row[VisitRequestsTable.message],
        status = row[VisitRequestsTable.status],
        completedNotes = row[VisitRequestsTable.completedNotes],
        cancellationReason = row[VisitRequestsTable.cancellationReason],
        rescheduledFromVisitId = row[VisitRequestsTable.rescheduledFromVisitId]?.value,
        completedAtMillis = row[VisitRequestsTable.completedAt]?.toEpochMillis(),
        clientMutationUuid = row[VisitRequestsTable.clientMutationUuid]?.toString(),
        createdAtMillis = row[VisitRequestsTable.createdAt].toEpochMillis(),
        updatedAtMillis = row[VisitRequestsTable.updatedAt].toEpochMillis()
    )

    private fun mapMessage(row: ResultRow, senderName: String): MessageDto = MessageDto(
        id = row[MessagesTable.id].value,
        conversationId = row[MessagesTable.conversationId].value,
        senderId = row[MessagesTable.senderId].value,
        senderName = senderName,
        content = row[MessagesTable.content],
        isRead = row[MessagesTable.isRead],
        isEdited = row[MessagesTable.isEdited],
        clientMutationUuid = row[MessagesTable.clientMutationUuid]?.toString(),
        createdAtMillis = row[MessagesTable.createdAt].toEpochMillis(),
        updatedAtMillis = row[MessagesTable.updatedAt].toEpochMillis()
    )

    private fun mapNotification(row: ResultRow): NotificationDto = NotificationDto(
        id = row[NotificationsTable.id].value,
        userId = row[NotificationsTable.userId].value,
        title = row[NotificationsTable.title],
        message = row[NotificationsTable.message],
        type = row[NotificationsTable.type],
        isRead = row[NotificationsTable.isRead],
        relatedEntityType = row[NotificationsTable.relatedEntityType],
        relatedEntityId = row[NotificationsTable.relatedEntityId],
        createdAtMillis = row[NotificationsTable.createdAt].toEpochMillis()
    )

    private fun mapAlert(row: ResultRow): PropertyAlertDto = PropertyAlertDto(
        id = row[PropertyAlertsTable.id].value,
        userId = row[PropertyAlertsTable.userId].value,
        title = row[PropertyAlertsTable.title],
        query = row[PropertyAlertsTable.query],
        city = row[PropertyAlertsTable.city],
        propertyType = row[PropertyAlertsTable.propertyType],
        transactionType = row[PropertyAlertsTable.transactionType],
        maxPrice = row[PropertyAlertsTable.maxPrice]?.toDouble(),
        minArea = row[PropertyAlertsTable.minArea]?.toDouble(),
        isActive = row[PropertyAlertsTable.isActive],
        createdAtMillis = row[PropertyAlertsTable.createdAt].toEpochMillis()
    )

    private fun mapReport(row: ResultRow): ReportDto = ReportDto(
        id = row[ReportsTable.id].value,
        userId = row[ReportsTable.userId].value,
        propertyId = row[ReportsTable.propertyId].value,
        reason = row[ReportsTable.reason],
        description = row[ReportsTable.description],
        status = row[ReportsTable.status],
        resolvedBy = row[ReportsTable.resolvedBy]?.value,
        resolvedAtMillis = row[ReportsTable.resolvedAt]?.toEpochMillis(),
        createdAtMillis = row[ReportsTable.createdAt].toEpochMillis()
    )
}
