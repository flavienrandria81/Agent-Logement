package com.madaimmo.backend.services

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.config.ConflictException
import com.madaimmo.backend.config.ForbiddenException
import com.madaimmo.backend.config.NotFoundException
import com.madaimmo.backend.db.tables.CommissionConfigTable
import com.madaimmo.backend.db.tables.CommissionRecordsTable
import com.madaimmo.backend.db.tables.ContractEventsTable
import com.madaimmo.backend.db.tables.FinancialAuditLogsTable
import com.madaimmo.backend.db.tables.NotificationsTable
import com.madaimmo.backend.db.tables.PaymentReceiptsTable
import com.madaimmo.backend.db.tables.PaymentTransactionsTable
import com.madaimmo.backend.db.tables.PropertiesTable
import com.madaimmo.backend.db.tables.PropertyChangeLogsTable
import com.madaimmo.backend.db.tables.PropertyContractsTable
import com.madaimmo.backend.db.tables.PropertyInquiriesTable
import com.madaimmo.backend.db.tables.RentSchedulesTable
import com.madaimmo.backend.db.tables.UsersTable
import com.madaimmo.backend.models.dto.CommissionConfigDto
import com.madaimmo.backend.models.dto.CommissionRecordDto
import com.madaimmo.backend.models.dto.ContractDto
import com.madaimmo.backend.models.dto.ContractEventDto
import com.madaimmo.backend.models.dto.CreateContractRequestDto
import com.madaimmo.backend.models.dto.FinancialAuditLogDto
import com.madaimmo.backend.models.dto.PayCommissionRequestDto
import com.madaimmo.backend.models.dto.PaymentReceiptDto
import com.madaimmo.backend.models.dto.PaymentTransactionDto
import com.madaimmo.backend.models.dto.RejectPaymentRequestDto
import com.madaimmo.backend.models.dto.RentScheduleDto
import com.madaimmo.backend.models.dto.SubmitPaymentRequestDto
import com.madaimmo.backend.models.dto.UpdateCommissionConfigRequestDto
import com.madaimmo.backend.models.dto.UpdateContractStatusRequestDto
import com.madaimmo.backend.models.dto.ValidateCommissionRequestDto
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.services.DateTimeUtils.toEpochMillis
import com.madaimmo.backend.services.messaging.MessagingGateway
import com.madaimmo.backend.services.messaging.NotificationDispatchCommand
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.math.BigDecimal
import java.time.format.DateTimeFormatter
import java.util.Locale

class ExposedFinanceService(
    private val messagingGateway: MessagingGateway? = null
) : FinanceService {

    companion object {
        private val ALLOWED_PAYMENT_METHODS = setOf("MVOLA", "ORANGE_MONEY", "AIRTEL_MONEY", "BANK_TRANSFER", "CASH")
        private val periodFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH)
    }

    override fun listContracts(principal: AuthPrincipal): List<ContractDto> = transaction {
        val query = if (principal.role == "ADMIN") {
            PropertyContractsTable.selectAll()
        } else {
            PropertyContractsTable.selectAll().where {
                (PropertyContractsTable.ownerId eq principal.userId) or
                    (PropertyContractsTable.agentId eq principal.userId) or
                    (PropertyContractsTable.clientUserId eq principal.userId)
            }
        }
        query.orderBy(PropertyContractsTable.createdAt, SortOrder.DESC).map(::mapContract)
    }

    override fun getContractEvents(principal: AuthPrincipal, contractId: Long): List<ContractEventDto> = transaction {
        val contract = PropertyContractsTable.selectAll().where { PropertyContractsTable.id eq contractId }.singleOrNull()
            ?: throw NotFoundException("Contrat #$contractId introuvable.")
        assertContractAccess(principal, contract)
        ContractEventsTable.selectAll()
            .where { ContractEventsTable.contractId eq contractId }
            .orderBy(ContractEventsTable.timestamp, SortOrder.DESC)
            .map {
                ContractEventDto(
                    id = it[ContractEventsTable.id].value,
                    contractId = it[ContractEventsTable.contractId].value,
                    propertyId = it[ContractEventsTable.propertyId].value,
                    actorUserId = it[ContractEventsTable.actorUserId]?.value,
                    actorName = it[ContractEventsTable.actorName],
                    actorRole = it[ContractEventsTable.actorRole],
                    eventType = it[ContractEventsTable.eventType],
                    previousStatus = it[ContractEventsTable.previousStatus],
                    newStatus = it[ContractEventsTable.newStatus],
                    description = it[ContractEventsTable.description],
                    timestampMillis = it[ContractEventsTable.timestamp].toEpochMillis()
                )
            }
    }

    override fun createContract(principal: AuthPrincipal, request: CreateContractRequestDto): ContractDto {
        val (dto, command) = transaction {
            val prop = PropertiesTable.selectAll()
                .where { (PropertiesTable.id eq request.propertyId) and PropertiesTable.deletedAt.isNull() }
                .singleOrNull() ?: throw NotFoundException("Bien immobilier #${request.propertyId} introuvable.")

            val ownerId = prop[PropertiesTable.ownerId].value
            val agentId = prop[PropertiesTable.managedByAgentId]?.value
            if (principal.role != "ADMIN" && principal.userId != ownerId && principal.userId != agentId) {
                throw ForbiddenException("Seul le propriétaire, l'agent mandaté ou l'administrateur peut créer un contrat.")
            }
            if (prop[PropertiesTable.status] !in setOf("PUBLISHED", "RESERVED")) {
                throw ConflictException("Le bien est dans un statut incompatible avec un nouveau contrat (${prop[PropertiesTable.status]}).")
            }

            val contractType = request.contractType.trim().uppercase()
            if (contractType !in setOf("RENT", "SALE")) {
                throw BadRequestException("Type de contrat invalide : $contractType.")
            }
            if (request.amountMga <= 0.0 || request.depositAmountMga < 0.0) {
                throw BadRequestException("Les montants du contrat doivent être positifs.")
            }

            val clientEmailNorm = request.clientEmail.trim().lowercase()
            val clientRow = UsersTable.selectAll()
                .where { (UsersTable.email eq clientEmailNorm) and UsersTable.deletedAt.isNull() }
                .singleOrNull() ?: throw NotFoundException("Client introuvable avec l'email '$clientEmailNorm'.")
            val clientUserId = clientRow[UsersTable.id].value

            if (clientUserId == ownerId) {
                throw BadRequestException("Le client du contrat ne peut pas être le propriétaire du bien.")
            }
            if (agentId != null && clientUserId == agentId) {
                throw BadRequestException("L'agent mandaté ne peut pas être client du contrat sur son propre mandat.")
            }

            if (request.sourceInquiryId != null) {
                val inq = PropertyInquiriesTable.selectAll()
                    .where { (PropertyInquiriesTable.id eq request.sourceInquiryId) and PropertyInquiriesTable.deletedAt.isNull() }
                    .singleOrNull() ?: throw NotFoundException("Offre source #${request.sourceInquiryId} introuvable.")
                if (inq[PropertyInquiriesTable.propertyId].value != request.propertyId) {
                    throw BadRequestException("L'offre #${request.sourceInquiryId} ne porte pas sur le bien #${request.propertyId}.")
                }
                if (inq[PropertyInquiriesTable.status] !in setOf("ACCEPTED", "COMPLETED")) {
                    throw ConflictException("Un contrat lié à une offre nécessite le statut ACCEPTED ou COMPLETED.")
                }
            }

            val duplicateConflict = when (contractType) {
                "SALE" -> PropertyContractsTable.selectAll().where {
                    (PropertyContractsTable.propertyId eq request.propertyId) and
                        (PropertyContractsTable.contractType eq "SALE") and
                        (PropertyContractsTable.status inList listOf("ACTIVE", "COMPLETED"))
                }.any()
                else -> PropertyContractsTable.selectAll().where {
                    (PropertyContractsTable.propertyId eq request.propertyId) and
                        (PropertyContractsTable.contractType eq "RENT") and
                        (PropertyContractsTable.status eq "ACTIVE")
                }.any()
            }
            if (duplicateConflict) {
                throw ConflictException("Un contrat actif ou finalisé existe déjà pour ce bien.")
            }

            val startDate = DateTimeUtils.parseLocalDate(request.startDate)
            val endDate = request.endDate?.takeIf { it.isNotBlank() }?.let(DateTimeUtils::parseLocalDate)
            if (endDate != null && endDate.isBefore(startDate)) {
                throw BadRequestException("La date de fin du contrat ne peut pas précéder la date de début.")
            }

            val config = loadOrInitCommissionConfig()
            val appliedCommissionRate = if (agentId == null) {
                BigDecimal.ZERO.setScale(2)
            } else if (contractType == "SALE") {
                config[CommissionConfigTable.saleRatePercent]
            } else {
                config[CommissionConfigTable.rentRatePercent]
            }

            val initialStatus = if (request.activateImmediately) "ACTIVE" else "DRAFT"
            val now = DateTimeUtils.nowUtc()
            val reference = DateTimeUtils.formatContractReference()

            val contractId = PropertyContractsTable.insertAndGetId {
                it[contractReference] = reference
                it[propertyId] = request.propertyId
                it[sourceInquiryId] = request.sourceInquiryId
                it[PropertyContractsTable.ownerId] = ownerId
                it[PropertyContractsTable.clientUserId] = clientUserId
                it[PropertyContractsTable.agentId] = agentId
                it[clientName] = request.clientName.trim().ifBlank {
                    "${clientRow[UsersTable.firstName]} ${clientRow[UsersTable.lastName]}".trim()
                }
                it[clientEmail] = clientEmailNorm
                it[clientPhone] = request.clientPhone.trim()
                it[PropertyContractsTable.contractType] = contractType
                it[amount] = MoneyMath.money(request.amountMga)
                it[depositAmount] = MoneyMath.money(request.depositAmountMga)
                it[commissionRate] = appliedCommissionRate
                it[PropertyContractsTable.startDate] = startDate
                it[PropertyContractsTable.endDate] = endDate
                it[specialTerms] = request.specialTerms.trim()
                it[status] = initialStatus
                it[createdAt] = now
                it[updatedAt] = now
            }.value

            val actorName = loadUserFullName(principal.userId)
            ContractEventsTable.insert {
                it[ContractEventsTable.contractId] = contractId
                it[propertyId] = request.propertyId
                it[actorUserId] = principal.userId
                it[ContractEventsTable.actorName] = actorName
                it[actorRole] = principal.role
                it[eventType] = "CREATED"
                it[previousStatus] = ""
                it[newStatus] = initialStatus
                it[description] = "Création du contrat $reference ($contractType)."
                it[timestamp] = now
            }

            // Generate rent schedules for RENT contracts
            if (contractType == "RENT") {
                val monthsCount = request.rentalMonthsCount.coerceIn(1, 36)
                val amountBd = MoneyMath.money(request.amountMga)
                for (i in 0 until monthsCount) {
                    val due = startDate.plusMonths(i.toLong())
                    val periodLabel = periodFormatter.format(due).replaceFirstChar { c -> c.titlecase(Locale.FRENCH) }
                    RentSchedulesTable.insert {
                        it[RentSchedulesTable.contractId] = contractId
                        it[propertyId] = request.propertyId
                        it[payerUserId] = clientUserId
                        it[payerEmail] = clientEmailNorm
                        it[RentSchedulesTable.ownerId] = ownerId
                        it[RentSchedulesTable.agentId] = agentId
                        it[installmentNumber] = i + 1
                        it[RentSchedulesTable.periodLabel] = periodLabel
                        it[dueDate] = due
                        it[amountMga] = amountBd
                        it[status] = if (i == 0) "DUE" else "UPCOMING"
                        it[createdAt] = now
                        it[updatedAt] = now
                    }
                }
            }

            // Put property into RESERVED while waiting for client signature + payment confirmation
            if (prop[PropertiesTable.status] == "PUBLISHED") {
                PropertiesTable.update({ PropertiesTable.id eq request.propertyId }) {
                    it[status] = "RESERVED"
                    it[updatedAt] = now
                }
            }

            val notifTitle = "Nouveau contrat à confirmer"
            val notifBody = "Le contrat $reference pour '${prop[PropertiesTable.title]}' attend votre confirmation."
            val notifId = insertFinanceNotification(
                userId = clientUserId,
                title = notifTitle,
                message = notifBody,
                type = "CONTRACT",
                entityId = contractId
            )

            mapContract(PropertyContractsTable.selectAll().where { PropertyContractsTable.id eq contractId }.single()) to
                NotificationDispatchCommand(
                    userId = clientUserId,
                    notificationId = notifId,
                    eventType = "CONTRACT_CREATED",
                    title = notifTitle,
                    body = notifBody,
                    data = mapOf("contractId" to contractId.toString()),
                    sendEmail = true,
                    sendSms = true,
                    sendPush = true
                )
        }
        messagingGateway?.dispatchNotification(command)
        return dto
    }

    override fun clientConfirmContract(principal: AuthPrincipal, contractId: Long): ContractDto {
        val (dto, commands) = transaction {
            val contract = PropertyContractsTable.selectAll().where { PropertyContractsTable.id eq contractId }.singleOrNull()
                ?: throw NotFoundException("Contrat #$contractId introuvable.")
            if (contract[PropertyContractsTable.clientUserId].value != principal.userId &&
                !contract[PropertyContractsTable.clientEmail].equals(principal.email, ignoreCase = true)
            ) {
                throw ForbiddenException("Seul le client désigné peut confirmer ce contrat.")
            }
            if (contract[PropertyContractsTable.status] == "CANCELLED") {
                throw ConflictException("Un contrat annulé ne peut plus être confirmé.")
            }
            val now = DateTimeUtils.nowUtc()
            val prevStatus = contract[PropertyContractsTable.status]
            val newStatus = if (prevStatus == "DRAFT") "ACTIVE" else prevStatus

            PropertyContractsTable.update({ PropertyContractsTable.id eq contractId }) {
                it[clientUserId] = principal.userId
                it[clientConfirmedAt] = contract[clientConfirmedAt] ?: now
                it[status] = newStatus
                it[updatedAt] = now
            }

            val propertyId = contract[PropertyContractsTable.propertyId].value
            val prop = PropertiesTable.selectAll().where { PropertiesTable.id eq propertyId }.single()
            val hasConfirmedPayment = PaymentTransactionsTable.selectAll().where {
                (PaymentTransactionsTable.contractId eq contractId) and
                    (PaymentTransactionsTable.status eq "CONFIRMED")
            }.any()

            if (contract[PropertyContractsTable.contractType] == "RENT" &&
                newStatus == "ACTIVE" &&
                hasConfirmedPayment &&
                prop[PropertiesTable.status] !in setOf("RENTED", "SOLD")
            ) {
                val prevPropStatus = prop[PropertiesTable.status]
                PropertiesTable.update({ PropertiesTable.id eq propertyId }) {
                    it[status] = "RENTED"
                    it[finalizedTransactionType] = "RENT"
                    it[transactionDate] = now
                    it[finalPrice] = contract[PropertyContractsTable.amount]
                    it[updatedAt] = now
                }
                recordPropertyAudit(propertyId, principal, "FINALIZED_RENTAL", prevPropStatus, "RENTED")
            }

            ContractEventsTable.insert {
                it[ContractEventsTable.contractId] = contractId
                it[ContractEventsTable.propertyId] = propertyId
                it[actorUserId] = principal.userId
                it[actorName] = loadUserFullName(principal.userId)
                it[actorRole] = principal.role
                it[eventType] = "CLIENT_CONFIRMED"
                it[previousStatus] = prevStatus
                it[ContractEventsTable.newStatus] = newStatus
                it[description] = "Le client a confirmé son engagement sur le contrat."
                it[timestamp] = now
            }

            val ref = contract[PropertyContractsTable.contractReference]
            val recipients = buildSet {
                add(contract[PropertyContractsTable.ownerId].value)
                contract[PropertyContractsTable.agentId]?.value?.let(::add)
            }
            val notifTitle = "Contrat confirmé par le client"
            val notifBody = "Le client a confirmé le contrat $ref (${prop[PropertiesTable.title]})."
            val pendingCommands = recipients.map { recipientId ->
                val notifId = insertFinanceNotification(
                    userId = recipientId,
                    title = notifTitle,
                    message = notifBody,
                    type = "CONTRACT",
                    entityId = contractId
                )
                NotificationDispatchCommand(
                    userId = recipientId,
                    notificationId = notifId,
                    eventType = "CONTRACT_CLIENT_CONFIRMED",
                    title = notifTitle,
                    body = notifBody,
                    data = mapOf("contractId" to contractId.toString()),
                    sendEmail = true,
                    sendSms = true,
                    sendPush = true
                )
            }

            mapContract(PropertyContractsTable.selectAll().where { PropertyContractsTable.id eq contractId }.single()) to pendingCommands
        }
        commands.forEach { messagingGateway?.dispatchNotification(it) }
        return dto
    }

    override fun updateContractStatus(
        principal: AuthPrincipal,
        contractId: Long,
        request: UpdateContractStatusRequestDto
    ): ContractDto {
        val (dto, commands) = transaction {
            val newStatus = request.status.trim().uppercase()
            if (newStatus !in setOf("DRAFT", "ACTIVE", "COMPLETED", "CANCELLED")) {
                throw BadRequestException("Statut de contrat invalide : $newStatus.")
            }
            val contract = PropertyContractsTable.selectAll().where { PropertyContractsTable.id eq contractId }.singleOrNull()
                ?: throw NotFoundException("Contrat #$contractId introuvable.")
            assertContractManagerOrAdmin(principal, contract)

            val prevStatus = contract[PropertyContractsTable.status]
            val propertyId = contract[PropertyContractsTable.propertyId].value
            val contractType = contract[PropertyContractsTable.contractType]
            val now = DateTimeUtils.nowUtc()

            if (prevStatus == "COMPLETED" && newStatus == "CANCELLED") {
                throw ConflictException("Un contrat déjà finalisé ne peut pas être annulé.")
            }

            if (newStatus == "COMPLETED") {
                if (contract[PropertyContractsTable.clientConfirmedAt] == null) {
                    throw ConflictException("La clôture exige la confirmation préalable du client.")
                }
                val confirmedTotal = sumConfirmedPayments(contractId)
                if (contractType == "SALE" && confirmedTotal < contract[PropertyContractsTable.amount]) {
                    throw ConflictException(
                        "Vente incomplète : total confirmé ($confirmedTotal MGA) inférieur au montant du contrat (${contract[PropertyContractsTable.amount]} MGA)."
                    )
                }
                if (contractType == "RENT" && confirmedTotal <= BigDecimal.ZERO) {
                    throw ConflictException("Un contrat de location nécessite au moins un paiement confirmé.")
                }
            }

            PropertyContractsTable.update({ PropertyContractsTable.id eq contractId }) {
                it[status] = newStatus
                if (newStatus == "COMPLETED") it[completedAt] = now
                if (newStatus == "CANCELLED" && request.reason.isNotBlank()) it[cancellationReason] = request.reason.trim()
                it[updatedAt] = now
            }

            if (newStatus == "COMPLETED" && contractType == "SALE") {
                PropertiesTable.update({ PropertiesTable.id eq propertyId }) {
                    it[status] = "SOLD"
                    it[finalizedTransactionType] = "SALE"
                    it[transactionDate] = now
                    it[finalPrice] = contract[PropertyContractsTable.amount]
                    it[updatedAt] = now
                }
                recordPropertyAudit(propertyId, principal, "FINALIZED_SALE", prevStatus, "SOLD")
            } else if (newStatus == "COMPLETED" && contractType == "RENT") {
                val currentPropStatus = PropertiesTable.selectAll()
                    .where { PropertiesTable.id eq propertyId }
                    .single()[PropertiesTable.status]
                if (currentPropStatus !in setOf("RENTED", "SOLD")) {
                    PropertiesTable.update({ PropertiesTable.id eq propertyId }) {
                        it[status] = "RENTED"
                        it[finalizedTransactionType] = "RENT"
                        it[transactionDate] = now
                        it[finalPrice] = contract[PropertyContractsTable.amount]
                        it[updatedAt] = now
                    }
                    recordPropertyAudit(propertyId, principal, "FINALIZED_RENTAL", currentPropStatus, "RENTED")
                }
            } else if (newStatus == "CANCELLED") {
                RentSchedulesTable.update({
                    (RentSchedulesTable.contractId eq contractId) and
                        (RentSchedulesTable.status inList listOf("UPCOMING", "DUE", "LATE", "PENDING_CONFIRMATION"))
                }) {
                    it[status] = "WAIVED"
                    it[updatedAt] = now
                }
                val currentPropStatus = PropertiesTable.selectAll()
                    .where { PropertiesTable.id eq propertyId }
                    .single()[PropertiesTable.status]
                val hasOtherActiveContract = PropertyContractsTable.selectAll().where {
                    (PropertyContractsTable.propertyId eq propertyId) and
                        (PropertyContractsTable.id neq contractId) and
                        (PropertyContractsTable.status eq "ACTIVE")
                }.any()
                if (currentPropStatus == "RESERVED" && !hasOtherActiveContract) {
                    PropertiesTable.update({ PropertiesTable.id eq propertyId }) {
                        it[status] = "PUBLISHED"
                        it[updatedAt] = now
                    }
                    recordPropertyAudit(propertyId, principal, "CONTRACT_CANCELLED_PROPERTY_RELEASED", "RESERVED", "PUBLISHED")
                }
            }

            ContractEventsTable.insert {
                it[ContractEventsTable.contractId] = contractId
                it[ContractEventsTable.propertyId] = propertyId
                it[actorUserId] = principal.userId
                it[actorName] = loadUserFullName(principal.userId)
                it[actorRole] = principal.role
                it[eventType] = "STATUS_CHANGED"
                it[previousStatus] = prevStatus
                it[ContractEventsTable.newStatus] = newStatus
                it[description] = request.reason.ifBlank { "Passage du statut $prevStatus vers $newStatus." }
                it[timestamp] = now
            }

            val ref = contract[PropertyContractsTable.contractReference]
            val recipients = buildSet {
                add(contract[PropertyContractsTable.clientUserId].value)
                add(contract[PropertyContractsTable.ownerId].value)
                contract[PropertyContractsTable.agentId]?.value?.let(::add)
            }.filter { it != principal.userId }
            val notifTitle = "Contrat $ref : statut $newStatus"
            val notifBody = "Le contrat $ref est passé au statut $newStatus."
            val pendingCommands = recipients.map { recipientId ->
                val notifId = insertFinanceNotification(
                    userId = recipientId,
                    title = notifTitle,
                    message = notifBody,
                    type = "CONTRACT",
                    entityId = contractId
                )
                NotificationDispatchCommand(
                    userId = recipientId,
                    notificationId = notifId,
                    eventType = "CONTRACT_STATUS_$newStatus",
                    title = notifTitle,
                    body = notifBody,
                    data = mapOf("contractId" to contractId.toString()),
                    sendEmail = true,
                    sendSms = newStatus in setOf("COMPLETED", "CANCELLED"),
                    sendPush = true
                )
            }

            mapContract(PropertyContractsTable.selectAll().where { PropertyContractsTable.id eq contractId }.single()) to pendingCommands
        }
        commands.forEach { messagingGateway?.dispatchNotification(it) }
        return dto
    }

    override fun listRentSchedules(principal: AuthPrincipal): List<RentScheduleDto> = transaction {
        val query = if (principal.role == "ADMIN") {
            RentSchedulesTable.selectAll()
        } else {
            RentSchedulesTable.selectAll().where {
                (RentSchedulesTable.payerUserId eq principal.userId) or
                    (RentSchedulesTable.ownerId eq principal.userId) or
                    (RentSchedulesTable.agentId eq principal.userId)
            }
        }
        query.orderBy(RentSchedulesTable.dueDate, SortOrder.ASC).map(::mapSchedule)
    }

    override fun listPayments(principal: AuthPrincipal): List<PaymentTransactionDto> = transaction {
        val query = if (principal.role == "ADMIN") {
            PaymentTransactionsTable.selectAll()
        } else {
            val accessibleContracts = PropertyContractsTable.selectAll().where {
                (PropertyContractsTable.ownerId eq principal.userId) or
                    (PropertyContractsTable.agentId eq principal.userId) or
                    (PropertyContractsTable.clientUserId eq principal.userId)
            }.map { it[PropertyContractsTable.id].value }
            PaymentTransactionsTable.selectAll().where {
                val direct = (PaymentTransactionsTable.payerUserId eq principal.userId) or
                    (PaymentTransactionsTable.beneficiaryUserId eq principal.userId)
                if (accessibleContracts.isEmpty()) direct else direct or (PaymentTransactionsTable.contractId inList accessibleContracts)
            }
        }
        query.orderBy(PaymentTransactionsTable.submittedAt, SortOrder.DESC).map(::mapPayment)
    }

    override fun submitPayment(
        principal: AuthPrincipal,
        request: SubmitPaymentRequestDto
    ): PaymentTransactionDto {
        val (dto, commands) = transaction {
            val mutationUuid = DateTimeUtils.parseUuidOrNull(request.clientMutationUuid)
            if (mutationUuid != null) {
                val existing = PaymentTransactionsTable.selectAll()
                    .where { PaymentTransactionsTable.clientMutationUuid eq mutationUuid }
                    .singleOrNull()
                if (existing != null) return@transaction mapPayment(existing) to emptyList<NotificationDispatchCommand>()
            }

            val method = request.paymentMethod.trim().uppercase()
            if (method !in ALLOWED_PAYMENT_METHODS) {
                throw BadRequestException("Moyen de paiement invalide : $method.")
            }
            if (request.amountMga <= 0.0) throw BadRequestException("Le montant payé doit être strictement positif.")
            if (request.referenceCode.isBlank()) throw BadRequestException("La référence de paiement est obligatoire.")

            val contract = PropertyContractsTable.selectAll()
                .where { PropertyContractsTable.id eq request.contractId }
                .singleOrNull() ?: throw NotFoundException("Contrat #${request.contractId} introuvable.")

            if (contract[PropertyContractsTable.status] == "CANCELLED") {
                throw ConflictException("Impossible de payer sur un contrat annulé.")
            }
            val clientUserId = contract[PropertyContractsTable.clientUserId].value
            if (principal.role != "ADMIN" && principal.userId != clientUserId) {
                throw ForbiddenException("Seul le client du contrat peut soumettre un paiement.")
            }

            val contractType = contract[PropertyContractsTable.contractType]
            if (contractType == "RENT" && request.scheduleId == null) {
                throw BadRequestException("Un paiement de location doit référencer une échéance (scheduleId).")
            }

            if (request.scheduleId != null) {
                val schedule = RentSchedulesTable.selectAll()
                    .where { RentSchedulesTable.id eq request.scheduleId }
                    .singleOrNull() ?: throw NotFoundException("Échéance #${request.scheduleId} introuvable.")
                if (schedule[RentSchedulesTable.contractId].value != request.contractId) {
                    throw BadRequestException("Cette échéance n'appartient pas au contrat #${request.contractId}.")
                }
                if (schedule[RentSchedulesTable.status] == "PAID") {
                    throw ConflictException("Cette échéance est déjà réglée.")
                }
                val pendingExists = PaymentTransactionsTable.selectAll().where {
                    (PaymentTransactionsTable.scheduleId eq request.scheduleId) and
                        (PaymentTransactionsTable.status eq "PENDING_CONFIRMATION")
                }.any()
                if (pendingExists) {
                    throw ConflictException("Un paiement est déjà en attente de validation pour cette échéance.")
                }
            }

            val beneficiaryId = contract[PropertyContractsTable.ownerId].value
            if (principal.userId == beneficiaryId) {
                throw ConflictException("Le payeur et le bénéficiaire doivent être distincts.")
            }

            val now = DateTimeUtils.nowUtc()
            val amountBd = MoneyMath.money(request.amountMga)
            val txId = PaymentTransactionsTable.insertAndGetId {
                it[scheduleId] = request.scheduleId
                it[contractId] = request.contractId
                it[propertyId] = contract[PropertyContractsTable.propertyId].value
                it[payerUserId] = clientUserId
                it[beneficiaryUserId] = beneficiaryId
                it[amountMga] = amountBd
                it[paymentMethod] = method
                it[referenceCode] = request.referenceCode.trim()
                it[note] = request.note.trim()
                it[status] = "PENDING_CONFIRMATION"
                it[submittedAt] = now
                it[clientMutationUuid] = mutationUuid
                it[updatedAt] = now
            }.value

            if (request.scheduleId != null) {
                RentSchedulesTable.update({ RentSchedulesTable.id eq request.scheduleId }) {
                    it[status] = "PENDING_CONFIRMATION"
                    it[updatedAt] = now
                }
            }

            FinancialAuditLogsTable.insert {
                it[contractId] = request.contractId
                it[scheduleId] = request.scheduleId
                it[transactionId] = txId
                it[actorUserId] = principal.userId
                it[actorRole] = principal.role
                it[action] = "PAYMENT_SUBMITTED"
                it[details] = "Paiement déclaré (${request.referenceCode.trim()}) via $method."
                it[amountMga] = amountBd
                it[timestamp] = now
            }

            val recipients = buildSet {
                add(beneficiaryId)
                contract[PropertyContractsTable.agentId]?.value?.let(::add)
            }
            val notifTitle = "Paiement déclaré à valider"
            val notifBody = "Un paiement de $amountBd Ar ($method, réf. ${request.referenceCode.trim()}) attend votre validation."
            val pendingCommands = recipients.map { recipientId ->
                val notifId = insertFinanceNotification(
                    userId = recipientId,
                    title = notifTitle,
                    message = notifBody,
                    type = "PAYMENT",
                    entityId = txId
                )
                NotificationDispatchCommand(
                    userId = recipientId,
                    notificationId = notifId,
                    eventType = "PAYMENT_SUBMITTED",
                    title = notifTitle,
                    body = notifBody,
                    data = mapOf("transactionId" to txId.toString(), "contractId" to request.contractId.toString()),
                    sendEmail = true,
                    sendSms = false,
                    sendPush = true
                )
            }

            mapPayment(PaymentTransactionsTable.selectAll().where { PaymentTransactionsTable.id eq txId }.single()) to pendingCommands
        }
        commands.forEach { messagingGateway?.dispatchNotification(it) }
        return dto
    }

    override fun confirmPayment(principal: AuthPrincipal, transactionId: Long): PaymentReceiptDto {
        val (dto, command) = transaction {
            val tx = PaymentTransactionsTable.selectAll()
                .where { PaymentTransactionsTable.id eq transactionId }
                .singleOrNull() ?: throw NotFoundException("Transaction #$transactionId introuvable.")

            if (tx[PaymentTransactionsTable.payerUserId].value == principal.userId) {
                throw ForbiddenException("Le payeur ne peut jamais confirmer son propre paiement.")
            }

            val contract = PropertyContractsTable.selectAll()
                .where { PropertyContractsTable.id eq tx[PaymentTransactionsTable.contractId].value }
                .single()
            assertContractManagerOrAdmin(principal, contract)

            if (tx[PaymentTransactionsTable.status] == "CONFIRMED") {
                val existingReceipt = PaymentReceiptsTable.selectAll()
                    .where { PaymentReceiptsTable.transactionId eq transactionId }
                    .singleOrNull()
                if (existingReceipt != null) return@transaction mapReceipt(existingReceipt) to null
                throw ConflictException("Ce paiement est déjà confirmé.")
            }
            if (tx[PaymentTransactionsTable.status] == "REJECTED") {
                throw ConflictException("Un paiement déjà rejeté ne peut pas être confirmé.")
            }

            val now = DateTimeUtils.nowUtc()
            val contractId = contract[PropertyContractsTable.id].value
            val propertyId = contract[PropertyContractsTable.propertyId].value
            val scheduleId = tx[PaymentTransactionsTable.scheduleId]?.value
            val amountBd = tx[PaymentTransactionsTable.amountMga]

            // 1) Confirm transaction
            PaymentTransactionsTable.update({ PaymentTransactionsTable.id eq transactionId }) {
                it[status] = "CONFIRMED"
                it[confirmedByUserId] = principal.userId
                it[confirmedAt] = now
                it[updatedAt] = now
            }

            // 2) Mark linked schedule PAID
            val periodLabel = if (scheduleId != null) {
                RentSchedulesTable.update({ RentSchedulesTable.id eq scheduleId }) {
                    it[status] = "PAID"
                    it[paidAt] = now
                    it[updatedAt] = now
                }
                RentSchedulesTable.selectAll().where { RentSchedulesTable.id eq scheduleId }
                    .single()[RentSchedulesTable.periodLabel]
            } else {
                if (contract[PropertyContractsTable.contractType] == "SALE") "Acquisition / Acompte" else "Loyer"
            }

            // 3) Issue single PaymentReceipt
            val prop = PropertiesTable.selectAll().where { PropertiesTable.id eq propertyId }.single()
            val payerId = tx[PaymentTransactionsTable.payerUserId].value
            val payerName = loadUserFullName(payerId)
            val beneficiaryName = loadUserFullName(tx[PaymentTransactionsTable.beneficiaryUserId].value)
            val receiptNumber = DateTimeUtils.formatReceiptNumber(transactionId)

            val receiptId = PaymentReceiptsTable.insertAndGetId {
                it[PaymentReceiptsTable.receiptNumber] = receiptNumber
                it[PaymentReceiptsTable.transactionId] = transactionId
                it[PaymentReceiptsTable.scheduleId] = scheduleId
                it[PaymentReceiptsTable.contractId] = contractId
                it[PaymentReceiptsTable.propertyId] = propertyId
                it[payerUserId] = payerId
                it[PaymentReceiptsTable.payerName] = payerName
                it[PaymentReceiptsTable.beneficiaryName] = beneficiaryName
                it[propertyTitle] = prop[PropertiesTable.title]
                it[PaymentReceiptsTable.periodLabel] = periodLabel
                it[amountMga] = amountBd
                it[paymentMethod] = tx[PaymentTransactionsTable.paymentMethod]
                it[referenceCode] = tx[PaymentTransactionsTable.referenceCode]
                it[issuedAt] = now
            }.value

            // 4) Financial audit log
            FinancialAuditLogsTable.insert {
                it[FinancialAuditLogsTable.contractId] = contractId
                it[FinancialAuditLogsTable.scheduleId] = scheduleId
                it[FinancialAuditLogsTable.transactionId] = transactionId
                it[actorUserId] = principal.userId
                it[actorRole] = principal.role
                it[action] = "PAYMENT_CONFIRMED"
                it[details] = "Paiement #$transactionId confirmé. Quittance $receiptNumber émise."
                it[amountMga] = amountBd
                it[timestamp] = now
            }

            // 5) Commission ONLY when an AGENT is mandated on the contract (0 rows for unagented OWNER!)
            val agentId = contract[PropertyContractsTable.agentId]?.value
            if (agentId != null && contract[PropertyContractsTable.commissionRate] > BigDecimal.ZERO) {
                val config = loadOrInitCommissionConfig()
                val rate = contract[PropertyContractsTable.commissionRate]
                val totalCommission = MoneyMath.percentOf(amountBd, rate)
                val (agentAmount, platformAmount) = MoneyMath.splitCommission(
                    totalCommission,
                    config[CommissionConfigTable.agentSharePercent]
                )
                CommissionRecordsTable.insert {
                    it[CommissionRecordsTable.contractId] = contractId
                    it[CommissionRecordsTable.propertyId] = propertyId
                    it[paymentTransactionId] = transactionId
                    it[CommissionRecordsTable.agentId] = agentId
                    it[ownerId] = contract[PropertyContractsTable.ownerId].value
                    it[transactionType] = contract[PropertyContractsTable.contractType]
                    it[baseAmountMga] = amountBd
                    it[ratePercent] = rate
                    it[totalCommissionMga] = totalCommission
                    it[agentAmountMga] = agentAmount
                    it[platformAmountMga] = platformAmount
                    it[status] = "CALCULATED"
                    it[notes] = "Commission automatique sur quittance $receiptNumber"
                    it[createdAt] = now
                    it[updatedAt] = now
                }
            }

            // 6) Finalize RENT property cleanly only if contract is ACTIVE and clientConfirmedAt != null
            if (contract[PropertyContractsTable.contractType] == "RENT" &&
                contract[PropertyContractsTable.status] == "ACTIVE" &&
                contract[PropertyContractsTable.clientConfirmedAt] != null &&
                prop[PropertiesTable.status] != "RENTED"
            ) {
                val prevPropStatus = prop[PropertiesTable.status]
                PropertiesTable.update({ PropertiesTable.id eq propertyId }) {
                    it[status] = "RENTED"
                    it[finalizedTransactionType] = "RENT"
                    it[transactionDate] = now
                    it[finalPrice] = contract[PropertyContractsTable.amount]
                    it[updatedAt] = now
                }
                recordPropertyAudit(propertyId, principal, "FINALIZED_RENTAL", prevPropStatus, "RENTED")
            }

            val notifTitle = "Paiement confirmé — $receiptNumber"
            val notifBody = "Votre règlement de $amountBd Ar a été confirmé."
            val notifId = insertFinanceNotification(
                userId = payerId,
                title = notifTitle,
                message = notifBody,
                type = "PAYMENT",
                entityId = receiptId
            )

            mapReceipt(PaymentReceiptsTable.selectAll().where { PaymentReceiptsTable.id eq receiptId }.single()) to
                NotificationDispatchCommand(
                    userId = payerId,
                    notificationId = notifId,
                    eventType = "PAYMENT_CONFIRMED",
                    title = notifTitle,
                    body = notifBody,
                    data = mapOf("receiptId" to receiptId.toString(), "receiptNumber" to receiptNumber),
                    sendEmail = true,
                    sendSms = true,
                    sendPush = true
                )
        }
        if (command != null) {
            messagingGateway?.dispatchNotification(command)
        }
        return dto
    }

    override fun rejectPayment(
        principal: AuthPrincipal,
        transactionId: Long,
        request: RejectPaymentRequestDto
    ): PaymentTransactionDto {
        val (dto, command) = transaction {
            val reason = request.reason.trim()
            if (reason.isBlank()) throw BadRequestException("Le motif de rejet est obligatoire.")

            val tx = PaymentTransactionsTable.selectAll()
                .where { PaymentTransactionsTable.id eq transactionId }
                .singleOrNull() ?: throw NotFoundException("Transaction #$transactionId introuvable.")
            val contract = PropertyContractsTable.selectAll()
                .where { PropertyContractsTable.id eq tx[PaymentTransactionsTable.contractId].value }
                .single()
            assertContractManagerOrAdmin(principal, contract)
            val payerId = tx[PaymentTransactionsTable.payerUserId].value
            if (payerId == principal.userId) {
                throw ForbiddenException("Le payeur ne peut pas rejeter sa propre déclaration de paiement.")
            }

            if (tx[PaymentTransactionsTable.status] != "PENDING_CONFIRMATION") {
                throw ConflictException("Seul un paiement PENDING_CONFIRMATION peut être rejeté.")
            }

            val now = DateTimeUtils.nowUtc()
            PaymentTransactionsTable.update({ PaymentTransactionsTable.id eq transactionId }) {
                it[status] = "REJECTED"
                it[rejectionReason] = reason
                it[updatedAt] = now
            }

            val scheduleId = tx[PaymentTransactionsTable.scheduleId]?.value
            if (scheduleId != null) {
                RentSchedulesTable.update({ RentSchedulesTable.id eq scheduleId }) {
                    it[status] = "DUE"
                    it[updatedAt] = now
                }
            }

            FinancialAuditLogsTable.insert {
                it[contractId] = contract[PropertyContractsTable.id].value
                it[FinancialAuditLogsTable.scheduleId] = scheduleId
                it[FinancialAuditLogsTable.transactionId] = transactionId
                it[actorUserId] = principal.userId
                it[actorRole] = principal.role
                it[action] = "PAYMENT_REJECTED"
                it[details] = "Paiement #$transactionId rejeté : $reason"
                it[amountMga] = tx[PaymentTransactionsTable.amountMga]
                it[timestamp] = now
            }

            val notifTitle = "Paiement rejeté"
            val notifBody = "Votre paiement #${transactionId} (${tx[PaymentTransactionsTable.referenceCode]}) a été rejeté : $reason"
            val notifId = insertFinanceNotification(
                userId = payerId,
                title = notifTitle,
                message = notifBody,
                type = "PAYMENT",
                entityId = transactionId
            )

            mapPayment(PaymentTransactionsTable.selectAll().where { PaymentTransactionsTable.id eq transactionId }.single()) to
                NotificationDispatchCommand(
                    userId = payerId,
                    notificationId = notifId,
                    eventType = "PAYMENT_REJECTED",
                    title = notifTitle,
                    body = notifBody,
                    data = mapOf("transactionId" to transactionId.toString()),
                    sendEmail = true,
                    sendSms = true,
                    sendPush = true
                )
        }
        messagingGateway?.dispatchNotification(command)
        return dto
    }

    override fun listReceipts(principal: AuthPrincipal): List<PaymentReceiptDto> = transaction {
        val query = if (principal.role == "ADMIN") {
            PaymentReceiptsTable.selectAll()
        } else {
            val accessibleContracts = PropertyContractsTable.selectAll().where {
                (PropertyContractsTable.ownerId eq principal.userId) or
                    (PropertyContractsTable.agentId eq principal.userId) or
                    (PropertyContractsTable.clientUserId eq principal.userId)
            }.map { it[PropertyContractsTable.id].value }
            PaymentReceiptsTable.selectAll().where {
                val direct = PaymentReceiptsTable.payerUserId eq principal.userId
                if (accessibleContracts.isEmpty()) direct else direct or (PaymentReceiptsTable.contractId inList accessibleContracts)
            }
        }
        query.orderBy(PaymentReceiptsTable.issuedAt, SortOrder.DESC).map(::mapReceipt)
    }

    override fun listFinancialAuditLogs(principal: AuthPrincipal): List<FinancialAuditLogDto> = transaction {
        val query = if (principal.role == "ADMIN") {
            FinancialAuditLogsTable.selectAll()
        } else {
            val contractIds = PropertyContractsTable.selectAll().where {
                (PropertyContractsTable.ownerId eq principal.userId) or
                    (PropertyContractsTable.agentId eq principal.userId) or
                    (PropertyContractsTable.clientUserId eq principal.userId)
            }.map { it[PropertyContractsTable.id].value }
            if (contractIds.isEmpty()) return@transaction emptyList()
            FinancialAuditLogsTable.selectAll().where { FinancialAuditLogsTable.contractId inList contractIds }
        }
        query.orderBy(FinancialAuditLogsTable.timestamp, SortOrder.DESC).map {
            FinancialAuditLogDto(
                id = it[FinancialAuditLogsTable.id].value,
                contractId = it[FinancialAuditLogsTable.contractId].value,
                scheduleId = it[FinancialAuditLogsTable.scheduleId]?.value,
                transactionId = it[FinancialAuditLogsTable.transactionId]?.value,
                actorUserId = it[FinancialAuditLogsTable.actorUserId]?.value,
                actorRole = it[FinancialAuditLogsTable.actorRole],
                action = it[FinancialAuditLogsTable.action],
                details = it[FinancialAuditLogsTable.details],
                amountMga = it[FinancialAuditLogsTable.amountMga].toDouble(),
                timestampMillis = it[FinancialAuditLogsTable.timestamp].toEpochMillis()
            )
        }
    }

    override fun getCommissionConfig(): CommissionConfigDto = transaction {
        val row = loadOrInitCommissionConfig()
        CommissionConfigDto(
            id = row[CommissionConfigTable.id].toInt(),
            saleRatePercent = row[CommissionConfigTable.saleRatePercent].toDouble(),
            rentRatePercent = row[CommissionConfigTable.rentRatePercent].toDouble(),
            agentSharePercent = row[CommissionConfigTable.agentSharePercent].toDouble(),
            platformSharePercent = row[CommissionConfigTable.platformSharePercent].toDouble(),
            updatedByAdminId = row[CommissionConfigTable.updatedByAdminId]?.value,
            updatedAtMillis = row[CommissionConfigTable.updatedAt].toEpochMillis()
        )
    }

    override fun updateCommissionConfig(
        principal: AuthPrincipal,
        request: UpdateCommissionConfigRequestDto
    ): CommissionConfigDto = transaction {
        if (principal.role != "ADMIN") {
            throw ForbiddenException("Seul l'administrateur peut configurer les taux de commission.")
        }
        val saleRate = MoneyMath.money(request.saleRatePercent)
        val rentRate = MoneyMath.money(request.rentRatePercent)
        val agentShare = MoneyMath.money(request.agentSharePercent)
        val platformShare = MoneyMath.money(request.platformSharePercent)

        if (saleRate < BigDecimal.ZERO || saleRate > MoneyMath.HUNDRED ||
            rentRate < BigDecimal.ZERO || rentRate > MoneyMath.HUNDRED ||
            agentShare < BigDecimal.ZERO || platformShare < BigDecimal.ZERO
        ) {
            throw BadRequestException("Les pourcentages doivent être compris entre 0 et 100.")
        }
        if (agentShare.add(platformShare).compareTo(MoneyMath.HUNDRED) != 0) {
            throw BadRequestException("La somme part agent + part plateforme doit être exactement égale à 100.00%.")
        }

        loadOrInitCommissionConfig()
        val now = DateTimeUtils.nowUtc()
        CommissionConfigTable.update({ CommissionConfigTable.id eq 1.toShort() }) {
            it[saleRatePercent] = saleRate
            it[rentRatePercent] = rentRate
            it[agentSharePercent] = agentShare
            it[platformSharePercent] = platformShare
            it[updatedByAdminId] = principal.userId
            it[updatedAt] = now
        }
        getCommissionConfig()
    }

    override fun listCommissions(principal: AuthPrincipal): List<CommissionRecordDto> = transaction {
        val query = when (principal.role) {
            "ADMIN" -> CommissionRecordsTable.selectAll()
            "AGENT" -> CommissionRecordsTable.selectAll().where { CommissionRecordsTable.agentId eq principal.userId }
            "OWNER" -> CommissionRecordsTable.selectAll().where { CommissionRecordsTable.ownerId eq principal.userId }
            else -> throw ForbiddenException("Accès refusé aux commissions.")
        }
        query.orderBy(CommissionRecordsTable.createdAt, SortOrder.DESC).map(::mapCommission)
    }

    override fun validateCommission(
        principal: AuthPrincipal,
        commissionId: Long,
        request: ValidateCommissionRequestDto
    ): CommissionRecordDto {
        val (dto, command) = transaction {
            if (principal.role != "ADMIN") throw ForbiddenException("Seul l'administrateur peut valider une commission.")
            val row = CommissionRecordsTable.selectAll().where { CommissionRecordsTable.id eq commissionId }.singleOrNull()
                ?: throw NotFoundException("Commission #$commissionId introuvable.")
            if (row[CommissionRecordsTable.status] != "CALCULATED") {
                throw ConflictException("Seule une commission CALCULATED peut être validée.")
            }
            val now = DateTimeUtils.nowUtc()
            CommissionRecordsTable.update({ CommissionRecordsTable.id eq commissionId }) {
                it[status] = "VALIDATED"
                it[validatedByAdminId] = principal.userId
                it[validatedAt] = now
                if (request.notes.isNotBlank()) it[notes] = request.notes.trim()
                it[updatedAt] = now
            }
            val agentId = row[CommissionRecordsTable.agentId]?.value
            val cmd = agentId?.let { aid ->
                val title = "Commission validée"
                val body = "Votre part de commission (${row[CommissionRecordsTable.agentAmountMga]} Ar) a été validée."
                val notifId = insertFinanceNotification(aid, title, body, "COMMISSION", commissionId)
                NotificationDispatchCommand(
                    userId = aid,
                    notificationId = notifId,
                    eventType = "COMMISSION_VALIDATED",
                    title = title,
                    body = body,
                    data = mapOf("commissionId" to commissionId.toString()),
                    sendEmail = true,
                    sendSms = false,
                    sendPush = true
                )
            }
            mapCommission(CommissionRecordsTable.selectAll().where { CommissionRecordsTable.id eq commissionId }.single()) to cmd
        }
        if (command != null) {
            messagingGateway?.dispatchNotification(command)
        }
        return dto
    }

    override fun payCommission(
        principal: AuthPrincipal,
        commissionId: Long,
        request: PayCommissionRequestDto
    ): CommissionRecordDto {
        val (dto, command) = transaction {
            if (principal.role != "ADMIN") throw ForbiddenException("Seul l'administrateur peut marquer une commission payée.")
            if (request.payoutReference.isBlank()) throw BadRequestException("La référence de versement est obligatoire.")

            val row = CommissionRecordsTable.selectAll().where { CommissionRecordsTable.id eq commissionId }.singleOrNull()
                ?: throw NotFoundException("Commission #$commissionId introuvable.")
            if (row[CommissionRecordsTable.status] !in setOf("CALCULATED", "VALIDATED")) {
                throw ConflictException("Cette commission ne peut pas être payée (statut=${row[CommissionRecordsTable.status]}).")
            }
            val now = DateTimeUtils.nowUtc()
            CommissionRecordsTable.update({ CommissionRecordsTable.id eq commissionId }) {
                it[status] = "PAID"
                it[payoutReference] = request.payoutReference.trim()
                it[paidByAdminId] = principal.userId
                it[paidAt] = now
                if (request.notes.isNotBlank()) it[notes] = request.notes.trim()
                it[updatedAt] = now
            }
            val agentId = row[CommissionRecordsTable.agentId]?.value
            val cmd = agentId?.let { aid ->
                val title = "Commission versée"
                val body = "Votre commission (${row[CommissionRecordsTable.agentAmountMga]} Ar) a été versée (réf. ${request.payoutReference.trim()})."
                val notifId = insertFinanceNotification(aid, title, body, "COMMISSION", commissionId)
                NotificationDispatchCommand(
                    userId = aid,
                    notificationId = notifId,
                    eventType = "COMMISSION_PAID",
                    title = title,
                    body = body,
                    data = mapOf("commissionId" to commissionId.toString()),
                    sendEmail = true,
                    sendSms = true,
                    sendPush = true
                )
            }
            mapCommission(CommissionRecordsTable.selectAll().where { CommissionRecordsTable.id eq commissionId }.single()) to cmd
        }
        if (command != null) {
            messagingGateway?.dispatchNotification(command)
        }
        return dto
    }

    private fun loadOrInitCommissionConfig(): ResultRow {
        val existing = CommissionConfigTable.selectAll().where { CommissionConfigTable.id eq 1.toShort() }.singleOrNull()
        if (existing != null) return existing
        CommissionConfigTable.insert {
            it[id] = 1.toShort()
            it[saleRatePercent] = BigDecimal("5.00")
            it[rentRatePercent] = BigDecimal("10.00")
            it[agentSharePercent] = BigDecimal("70.00")
            it[platformSharePercent] = BigDecimal("30.00")
            it[updatedAt] = DateTimeUtils.nowUtc()
        }
        return CommissionConfigTable.selectAll().where { CommissionConfigTable.id eq 1.toShort() }.single()
    }

    private fun assertContractAccess(principal: AuthPrincipal, contract: ResultRow) {
        if (principal.role == "ADMIN") return
        val allowed = contract[PropertyContractsTable.ownerId].value == principal.userId ||
            contract[PropertyContractsTable.agentId]?.value == principal.userId ||
            contract[PropertyContractsTable.clientUserId].value == principal.userId
        if (!allowed) throw ForbiddenException("Accès refusé à ce contrat.")
    }

    private fun assertContractManagerOrAdmin(principal: AuthPrincipal, contract: ResultRow) {
        if (principal.role == "ADMIN") return
        val allowed = contract[PropertyContractsTable.ownerId].value == principal.userId ||
            contract[PropertyContractsTable.agentId]?.value == principal.userId
        if (!allowed) throw ForbiddenException("Seul le propriétaire, l'agent mandaté ou l'administrateur peut effectuer cette action.")
    }

    private fun sumConfirmedPayments(contractId: Long): BigDecimal =
        PaymentTransactionsTable.selectAll().where {
            (PaymentTransactionsTable.contractId eq contractId) and
                (PaymentTransactionsTable.status eq "CONFIRMED")
        }.fold(BigDecimal.ZERO.setScale(2)) { acc, row ->
            acc.add(row[PaymentTransactionsTable.amountMga])
        }

    private fun loadUserFullName(userId: Long): String {
        val row = UsersTable.selectAll().where { UsersTable.id eq userId }.singleOrNull() ?: return "Utilisateur"
        return "${row[UsersTable.firstName]} ${row[UsersTable.lastName]}".trim()
    }

    private fun insertFinanceNotification(userId: Long, title: String, message: String, type: String, entityId: Long): Long =
        NotificationsTable.insertAndGetId {
            it[NotificationsTable.userId] = userId
            it[NotificationsTable.title] = title
            it[NotificationsTable.message] = message
            it[NotificationsTable.type] = type
            it[isRead] = false
            it[relatedEntityType] = type
            it[relatedEntityId] = entityId
            it[createdAt] = DateTimeUtils.nowUtc()
        }.value

    private fun recordPropertyAudit(
        propertyId: Long,
        principal: AuthPrincipal,
        actionType: String,
        oldValue: String,
        newValue: String
    ) {
        val prop = PropertiesTable.selectAll().where { PropertiesTable.id eq propertyId }.single()
        PropertyChangeLogsTable.insert {
            it[PropertyChangeLogsTable.propertyId] = propertyId
            it[actorUserId] = principal.userId
            it[propertyTitle] = prop[PropertiesTable.title]
            it[authorName] = loadUserFullName(principal.userId)
            it[authorRole] = principal.role
            it[PropertyChangeLogsTable.actionType] = actionType
            it[description] = "Finalisation $actionType ($oldValue -> $newValue)"
            it[PropertyChangeLogsTable.oldValue] = oldValue
            it[PropertyChangeLogsTable.newValue] = newValue
            it[timestamp] = DateTimeUtils.nowUtc()
        }
    }

    private fun mapContract(row: ResultRow): ContractDto = ContractDto(
        id = row[PropertyContractsTable.id].value,
        contractReference = row[PropertyContractsTable.contractReference],
        propertyId = row[PropertyContractsTable.propertyId].value,
        sourceInquiryId = row[PropertyContractsTable.sourceInquiryId]?.value,
        ownerId = row[PropertyContractsTable.ownerId].value,
        clientUserId = row[PropertyContractsTable.clientUserId].value,
        agentId = row[PropertyContractsTable.agentId]?.value,
        clientName = row[PropertyContractsTable.clientName],
        clientEmail = row[PropertyContractsTable.clientEmail],
        clientPhone = row[PropertyContractsTable.clientPhone],
        contractType = row[PropertyContractsTable.contractType],
        amountMga = row[PropertyContractsTable.amount].toDouble(),
        depositAmountMga = row[PropertyContractsTable.depositAmount].toDouble(),
        commissionRatePercent = row[PropertyContractsTable.commissionRate].toDouble(),
        startDate = row[PropertyContractsTable.startDate].toString(),
        endDate = row[PropertyContractsTable.endDate]?.toString(),
        specialTerms = row[PropertyContractsTable.specialTerms],
        status = row[PropertyContractsTable.status],
        clientConfirmedAtMillis = row[PropertyContractsTable.clientConfirmedAt]?.toEpochMillis(),
        completedAtMillis = row[PropertyContractsTable.completedAt]?.toEpochMillis(),
        cancellationReason = row[PropertyContractsTable.cancellationReason],
        createdAtMillis = row[PropertyContractsTable.createdAt].toEpochMillis(),
        updatedAtMillis = row[PropertyContractsTable.updatedAt].toEpochMillis()
    )

    private fun mapSchedule(row: ResultRow): RentScheduleDto = RentScheduleDto(
        id = row[RentSchedulesTable.id].value,
        contractId = row[RentSchedulesTable.contractId].value,
        propertyId = row[RentSchedulesTable.propertyId].value,
        payerUserId = row[RentSchedulesTable.payerUserId]?.value,
        payerEmail = row[RentSchedulesTable.payerEmail],
        ownerId = row[RentSchedulesTable.ownerId].value,
        agentId = row[RentSchedulesTable.agentId]?.value,
        installmentNumber = row[RentSchedulesTable.installmentNumber],
        periodLabel = row[RentSchedulesTable.periodLabel],
        dueDate = row[RentSchedulesTable.dueDate].toString(),
        amountMga = row[RentSchedulesTable.amountMga].toDouble(),
        status = row[RentSchedulesTable.status],
        paidAtMillis = row[RentSchedulesTable.paidAt]?.toEpochMillis(),
        createdAtMillis = row[RentSchedulesTable.createdAt].toEpochMillis()
    )

    private fun mapPayment(row: ResultRow): PaymentTransactionDto = PaymentTransactionDto(
        id = row[PaymentTransactionsTable.id].value,
        scheduleId = row[PaymentTransactionsTable.scheduleId]?.value,
        contractId = row[PaymentTransactionsTable.contractId].value,
        propertyId = row[PaymentTransactionsTable.propertyId].value,
        payerUserId = row[PaymentTransactionsTable.payerUserId].value,
        beneficiaryUserId = row[PaymentTransactionsTable.beneficiaryUserId].value,
        amountMga = row[PaymentTransactionsTable.amountMga].toDouble(),
        paymentMethod = row[PaymentTransactionsTable.paymentMethod],
        referenceCode = row[PaymentTransactionsTable.referenceCode],
        note = row[PaymentTransactionsTable.note],
        status = row[PaymentTransactionsTable.status],
        submittedAtMillis = row[PaymentTransactionsTable.submittedAt].toEpochMillis(),
        confirmedByUserId = row[PaymentTransactionsTable.confirmedByUserId]?.value,
        confirmedAtMillis = row[PaymentTransactionsTable.confirmedAt]?.toEpochMillis(),
        rejectionReason = row[PaymentTransactionsTable.rejectionReason],
        clientMutationUuid = row[PaymentTransactionsTable.clientMutationUuid]?.toString()
    )

    private fun mapReceipt(row: ResultRow): PaymentReceiptDto = PaymentReceiptDto(
        id = row[PaymentReceiptsTable.id].value,
        receiptNumber = row[PaymentReceiptsTable.receiptNumber],
        transactionId = row[PaymentReceiptsTable.transactionId].value,
        scheduleId = row[PaymentReceiptsTable.scheduleId]?.value,
        contractId = row[PaymentReceiptsTable.contractId].value,
        propertyId = row[PaymentReceiptsTable.propertyId].value,
        payerUserId = row[PaymentReceiptsTable.payerUserId].value,
        payerName = row[PaymentReceiptsTable.payerName],
        beneficiaryName = row[PaymentReceiptsTable.beneficiaryName],
        propertyTitle = row[PaymentReceiptsTable.propertyTitle],
        periodLabel = row[PaymentReceiptsTable.periodLabel],
        amountMga = row[PaymentReceiptsTable.amountMga].toDouble(),
        paymentMethod = row[PaymentReceiptsTable.paymentMethod],
        referenceCode = row[PaymentReceiptsTable.referenceCode],
        issuedAtMillis = row[PaymentReceiptsTable.issuedAt].toEpochMillis()
    )

    private fun mapCommission(row: ResultRow): CommissionRecordDto = CommissionRecordDto(
        id = row[CommissionRecordsTable.id].value,
        contractId = row[CommissionRecordsTable.contractId].value,
        propertyId = row[CommissionRecordsTable.propertyId].value,
        paymentTransactionId = row[CommissionRecordsTable.paymentTransactionId]?.value,
        agentId = row[CommissionRecordsTable.agentId]?.value,
        ownerId = row[CommissionRecordsTable.ownerId].value,
        transactionType = row[CommissionRecordsTable.transactionType],
        baseAmountMga = row[CommissionRecordsTable.baseAmountMga].toDouble(),
        ratePercent = row[CommissionRecordsTable.ratePercent].toDouble(),
        totalCommissionMga = row[CommissionRecordsTable.totalCommissionMga].toDouble(),
        agentAmountMga = row[CommissionRecordsTable.agentAmountMga].toDouble(),
        platformAmountMga = row[CommissionRecordsTable.platformAmountMga].toDouble(),
        status = row[CommissionRecordsTable.status],
        payoutReference = row[CommissionRecordsTable.payoutReference],
        validatedByAdminId = row[CommissionRecordsTable.validatedByAdminId]?.value,
        validatedAtMillis = row[CommissionRecordsTable.validatedAt]?.toEpochMillis(),
        paidByAdminId = row[CommissionRecordsTable.paidByAdminId]?.value,
        paidAtMillis = row[CommissionRecordsTable.paidAt]?.toEpochMillis(),
        notes = row[CommissionRecordsTable.notes],
        createdAtMillis = row[CommissionRecordsTable.createdAt].toEpochMillis()
    )
}
