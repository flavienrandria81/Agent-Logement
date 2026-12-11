package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.auth.ForbiddenException
import com.example.data.auth.ServerSecurityManager
import com.example.data.local.AppDatabase
import com.example.data.model.CommissionConfig
import com.example.data.model.CommissionRecord
import com.example.data.model.CommissionStatus
import com.example.data.model.ContractEvent
import com.example.data.model.ContractStatus
import com.example.data.model.FinancialAuditLog
import com.example.data.model.Notification
import com.example.data.model.NotificationType
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PaymentTransactionStatus
import com.example.data.model.PropertyChangeLog
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyStatus
import com.example.data.model.RentSchedule
import com.example.data.model.RentScheduleStatus
import com.example.data.model.SecurityAuditLog
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import com.example.data.remote.CreateContractRequestDto
import com.example.data.remote.MadaImmoApiClient
import com.example.data.remote.SubmitPaymentRequestDto

class FinanceAndContractRepository(
    private val database: AppDatabase,
    private val runInTransaction: suspend (suspend () -> Any?) -> Any? = { block ->
        database.withTransaction { block() }
    },
    private val apiClientProvider: (() -> MadaImmoApiClient)? = null,
    private val tokenProvider: (suspend () -> String?)? = null
) {
    private suspend fun activeApiClient(): MadaImmoApiClient? {
        val token = runCatching { tokenProvider?.invoke() }.getOrNull()
        if (token.isNullOrBlank()) return null
        return apiClientProvider?.invoke()
    }
    private val userDao = database.userDao()
    private val propertyDao = database.propertyDao()
    private val interactionDao = database.interactionDao()
    private val extensionDao = database.extensionDao()
    private val securityDao = database.securityDao()
    private val securityManager = ServerSecurityManager.fromDatabase(database)

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T> inTx(block: suspend () -> T): T = runInTransaction { block() } as T

    suspend fun ensureDefaultCommissionConfig(): CommissionConfig = withContext(Dispatchers.IO) {
        val existing = extensionDao.getCommissionConfigSync()
        if (existing != null) return@withContext existing
        val defaultCfg = CommissionConfig(
            id = 1L,
            saleRatePercent = 5.0,
            rentRatePercent = 10.0,
            agentSharePercent = 70.0,
            platformSharePercent = 30.0
        )
        extensionDao.upsertCommissionConfig(defaultCfg)
        defaultCfg
    }

    fun getContractsForUser(user: User?): Flow<List<PropertyContract>> {
        if (user == null) return kotlinx.coroutines.flow.flowOf(emptyList())
        return when (user.role) {
            UserRole.ADMIN -> interactionDao.getAllContracts()
            UserRole.AGENT -> interactionDao.getContractsForAgent(user.id)
            UserRole.OWNER -> interactionDao.getContractsForOwner(user.id)
            UserRole.USER -> interactionDao.getContractsForClient(user.id, user.email)
        }.flowOn(Dispatchers.IO)
    }

    fun getContractEvents(contractId: Long): Flow<List<ContractEvent>> =
        extensionDao.getEventsForContract(contractId).flowOn(Dispatchers.IO)

    fun getRentSchedulesForUser(user: User?): Flow<List<RentSchedule>> {
        if (user == null) return kotlinx.coroutines.flow.flowOf(emptyList())
        return when (user.role) {
            UserRole.ADMIN -> extensionDao.getAllRentSchedules()
            UserRole.AGENT -> extensionDao.getRentSchedulesForAgent(user.id)
            UserRole.OWNER -> extensionDao.getRentSchedulesForOwner(user.id)
            UserRole.USER -> extensionDao.getRentSchedulesForClient(user.id, user.email)
        }.flowOn(Dispatchers.IO)
    }

    fun getAllPaymentTransactions(): Flow<List<PaymentTransaction>> =
        extensionDao.getAllPaymentTransactions().flowOn(Dispatchers.IO)

    fun getPaymentTransactionsForUser(user: User?): Flow<List<PaymentTransaction>> {
        if (user == null) return kotlinx.coroutines.flow.flowOf(emptyList())
        return when (user.role) {
            UserRole.ADMIN -> extensionDao.getAllPaymentTransactions()
            UserRole.OWNER -> extensionDao.getPaymentTransactionsForOwner(user.id)
            UserRole.AGENT -> extensionDao.getPaymentTransactionsForAgent(user.id)
            UserRole.USER -> extensionDao.getPaymentTransactionsForClient(user.id)
        }.flowOn(Dispatchers.IO)
    }

    fun getReceiptsForUser(user: User?): Flow<List<PaymentReceipt>> {
        if (user == null) return kotlinx.coroutines.flow.flowOf(emptyList())
        return when (user.role) {
            UserRole.ADMIN -> extensionDao.getAllPaymentReceipts()
            UserRole.OWNER -> extensionDao.getPaymentReceiptsForOwner(user.id)
            UserRole.AGENT -> extensionDao.getPaymentReceiptsForAgent(user.id)
            UserRole.USER -> extensionDao.getPaymentReceiptsForUser(user.id)
        }.flowOn(Dispatchers.IO)
    }

    fun getFinancialAuditLogs(): Flow<List<FinancialAuditLog>> =
        extensionDao.getRecentFinancialAuditLogs(250).flowOn(Dispatchers.IO)

    fun getFinancialAuditLogsForUser(user: User?): Flow<List<FinancialAuditLog>> {
        if (user == null) return kotlinx.coroutines.flow.flowOf(emptyList())
        return when (user.role) {
            UserRole.ADMIN -> extensionDao.getRecentFinancialAuditLogs(250)
            UserRole.OWNER -> extensionDao.getFinancialAuditLogsForOwner(user.id, 250)
            UserRole.AGENT -> extensionDao.getFinancialAuditLogsForAgent(user.id, 250)
            UserRole.USER -> kotlinx.coroutines.flow.flowOf(emptyList())
        }.flowOn(Dispatchers.IO)
    }

    fun getCommissionConfig(): Flow<CommissionConfig?> =
        extensionDao.getCommissionConfig().flowOn(Dispatchers.IO)

    fun getCommissionsForUser(user: User?): Flow<List<CommissionRecord>> {
        if (user == null) return kotlinx.coroutines.flow.flowOf(emptyList())
        return when (user.role) {
            UserRole.ADMIN -> extensionDao.getAllCommissions()
            UserRole.AGENT -> extensionDao.getCommissionsForAgent(user.id)
            UserRole.OWNER -> extensionDao.getCommissionsForOwner(user.id)
            UserRole.USER -> kotlinx.coroutines.flow.flowOf(emptyList())
        }.flowOn(Dispatchers.IO)
    }

    suspend fun createContractWithSchedule(
        actorUserId: Long,
        propertyId: Long,
        clientName: String,
        clientEmail: String,
        clientPhone: String,
        contractType: TransactionType,
        amountMga: Double,
        depositAmountMga: Double,
        startDate: String,
        endDate: String,
        specialTerms: String,
        activateImmediately: Boolean = true,
        rentalMonthsCount: Int = 6
    ): Result<PropertyContract> = withContext(Dispatchers.IO) {
        val actor = userDao.getUserByIdSync(actorUserId)
            ?: return@withContext Result.failure(ForbiddenException("Session expirée."))
        if (actor.isSuspended) {
            return@withContext Result.failure(ForbiddenException("Votre compte est suspendu."))
        }

        val property = propertyDao.getPropertyByIdSync(propertyId)
            ?: return@withContext Result.failure(IllegalArgumentException("Bien immobilier introuvable."))

        val isAuthorized = actor.role == UserRole.ADMIN ||
            property.ownerId == actor.id ||
            property.managedByAgentId == actor.id
        if (!isAuthorized) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "UNAUTHORIZED_CONTRACT_CREATE",
                    resource = "/api/contracts",
                    statusCode = 403,
                    details = "Tentative non autorisée de création de contrat sur le bien ID=$propertyId.",
                    isThreat = true
                )
            )
            return@withContext Result.failure(ForbiddenException("Vous n'êtes pas habilité à créer un contrat sur ce bien."))
        }

        if (clientName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Le nom du locataire ou acquéreur est obligatoire."))
        }
        if (amountMga <= 0.0) {
            return@withContext Result.failure(IllegalArgumentException("Le montant en Ariary doit être supérieur à 0."))
        }
        if (depositAmountMga < 0.0) {
            return@withContext Result.failure(IllegalArgumentException("Le dépôt de garantie ou acompte ne peut pas être négatif."))
        }

        val cleanEmail = clientEmail.trim().lowercase()
        val matchedClient = if (cleanEmail.isNotBlank()) userDao.getUserByEmail(cleanEmail) else null
        val assignedAgentId = property.managedByAgentId ?: if (actor.role == UserRole.AGENT) actor.id else null
        val config = ensureDefaultCommissionConfig()
        val appliedRate = if (assignedAgentId != null) {
            if (contractType == TransactionType.SALE) config.saleRatePercent else config.rentRatePercent
        } else 0.0

        val ref = "CTR-MDG-${(System.currentTimeMillis() % 1_000_000).toString().padStart(6, '0')}"
        val initialStatus = if (activateImmediately) ContractStatus.ACTIVE else ContractStatus.DRAFT
        val now = System.currentTimeMillis()

        val clientForRemote = activeApiClient()
        var remoteContractDto: com.example.data.remote.ContractDto? = null
        if (clientForRemote != null && property.serverId != null) {
            val remote = clientForRemote.createContract(
                CreateContractRequestDto(
                    propertyId = property.serverId,
                    clientName = clientName.trim(),
                    clientEmail = cleanEmail.ifBlank { clientEmail.trim() },
                    clientPhone = clientPhone.trim(),
                    contractType = contractType.name,
                    amountMga = amountMga,
                    depositAmountMga = depositAmountMga,
                    startDate = startDate.trim().ifBlank { formatShortDate(now) },
                    endDate = endDate.trim().ifBlank { null },
                    specialTerms = specialTerms.trim(),
                    activateImmediately = activateImmediately,
                    rentalMonthsCount = rentalMonthsCount.coerceIn(1, 24)
                )
            )
            if (remote.isSuccess) {
                remoteContractDto = remote.getOrThrow()
            } else {
                val err = remote.exceptionOrNull()
                if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la création du contrat."))
                }
            }
        }

        val created = inTx {
            val contract = PropertyContract(
                contractReference = remoteContractDto?.contractReference ?: ref,
                propertyId = property.id,
                ownerId = property.ownerId,
                clientUserId = matchedClient?.id,
                agentId = assignedAgentId,
                clientName = clientName.trim(),
                clientEmail = cleanEmail.ifBlank { clientEmail.trim() },
                clientPhone = clientPhone.trim(),
                contractType = contractType,
                amount = amountMga,
                depositAmount = depositAmountMga,
                commissionRate = remoteContractDto?.commissionRatePercent ?: appliedRate,
                startDate = startDate.trim().ifBlank { formatShortDate(now) },
                endDate = endDate.trim(),
                specialTerms = specialTerms.trim(),
                status = initialStatus,
                createdAt = now,
                serverId = remoteContractDto?.id,
                syncStatus = if (remoteContractDto != null) "SYNCED" else "PENDING_CREATE",
                lastSyncedAt = if (remoteContractDto != null) now else null
            )
            val newContractId = interactionDao.insertContract(contract)
            val persisted = contract.copy(id = newContractId)

            extensionDao.insertContractEvent(
                ContractEvent(
                    contractId = newContractId,
                    propertyId = property.id,
                    actorUserId = actor.id,
                    actorName = actor.fullName,
                    actorRole = actor.role.name,
                    eventType = "CREATED",
                    previousStatus = "",
                    newStatus = initialStatus.name,
                    description = "Contrat ${persisted.contractReference} établi pour ${persisted.clientName} (${CurrencyFormatter.formatAriary(amountMga)}).",
                    timestamp = now
                )
            )

            interactionDao.insertChangeLog(
                PropertyChangeLog(
                    propertyId = property.id,
                    propertyTitle = property.title,
                    authorName = actor.fullName,
                    authorRole = actor.role.name,
                    actionType = "CONTRAT_CREE",
                    description = "Contrat ${persisted.contractReference} (${initialStatus.label}) pour ${persisted.clientName}.",
                    oldValue = property.status.name,
                    newValue = initialStatus.name,
                    timestamp = now
                )
            )

            if (initialStatus == ContractStatus.ACTIVE) {
                generateSchedulesAndCommissionLocked(
                    contract = persisted,
                    propertyTitle = property.title,
                    config = config,
                    actor = actor,
                    monthsCount = rentalMonthsCount.coerceIn(1, 24),
                    now = now
                )
            }

            if (matchedClient != null) {
                interactionDao.insertNotification(
                    Notification(
                        userId = matchedClient.id,
                        title = "Nouveau contrat disponible (${persisted.contractReference})",
                        message = "Un contrat pour « ${property.title} » (${CurrencyFormatter.formatPrice(amountMga, contractType)}) attend votre consultation.",
                        type = NotificationType.CONTRACT,
                        relatedEntityId = newContractId
                    )
                )
            }

            persisted
        }

        Result.success(created)
    }

    suspend fun updateContractStatusSecure(
        actorUserId: Long,
        contractId: Long,
        newStatus: ContractStatus,
        reason: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val actor = userDao.getUserByIdSync(actorUserId)
            ?: return@withContext Result.failure(ForbiddenException("Session invalide."))
        val contract = interactionDao.getContractById(contractId)
            ?: return@withContext Result.failure(IllegalArgumentException("Contrat introuvable."))
        val property = propertyDao.getPropertyByIdSync(contract.propertyId)
            ?: return@withContext Result.failure(IllegalArgumentException("Bien introuvable."))

        val isAuthorized = actor.role == UserRole.ADMIN ||
            contract.ownerId == actor.id ||
            contract.agentId == actor.id ||
            property.ownerId == actor.id ||
            property.managedByAgentId == actor.id
        if (!isAuthorized) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "UNAUTHORIZED_CONTRACT_UPDATE",
                    resource = "/api/contracts/$contractId",
                    statusCode = 403,
                    details = "Tentative non autorisée de modification du contrat ID=$contractId.",
                    isThreat = true
                )
            )
            return@withContext Result.failure(ForbiddenException("Action réservée au propriétaire, à l'agent mandaté ou à l'administrateur."))
        }

        if (contract.status == newStatus) {
            return@withContext Result.success(Unit)
        }
        if ((contract.status == ContractStatus.COMPLETED || contract.status == ContractStatus.CANCELLED) && actor.role != UserRole.ADMIN) {
            return@withContext Result.failure(IllegalStateException("Un contrat déjà clôturé ou résilié est figé."))
        }
        if (newStatus == ContractStatus.CANCELLED && reason.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Un motif de résiliation est requis."))
        }

        val now = System.currentTimeMillis()
        val config = ensureDefaultCommissionConfig()

        val clientForRemote = activeApiClient()
        var remoteSynced = false
        if (clientForRemote != null && contract.serverId != null) {
            val remote = clientForRemote.updateContractStatus(contract.serverId, newStatus.name, reason.trim())
            if (remote.isSuccess) {
                remoteSynced = true
            } else {
                val err = remote.exceptionOrNull()
                if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la mise à jour du contrat."))
                }
            }
        }

        inTx {
            val completedAt = if (newStatus == ContractStatus.COMPLETED) now else contract.completedAt
            interactionDao.updateContractStatusWithMetadata(
                contractId = contractId,
                status = newStatus,
                completedAt = completedAt,
                reason = if (newStatus == ContractStatus.CANCELLED) reason.trim() else contract.cancellationReason
            )
            if (contract.serverId != null) {
                interactionDao.updateContractSyncState(
                    id = contractId,
                    serverId = contract.serverId,
                    syncStatus = if (remoteSynced) "SYNCED" else "PENDING_STATUS_UPDATE",
                    lastSyncedAt = if (remoteSynced) now else contract.lastSyncedAt
                )
            }

            extensionDao.insertContractEvent(
                ContractEvent(
                    contractId = contractId,
                    propertyId = contract.propertyId,
                    actorUserId = actor.id,
                    actorName = actor.fullName,
                    actorRole = actor.role.name,
                    eventType = "STATUS_CHANGED",
                    previousStatus = contract.status.name,
                    newStatus = newStatus.name,
                    description = buildString {
                        append("Statut modifié : ${contract.status.label} → ${newStatus.label}.")
                        if (reason.isNotBlank()) append(" Motif : ${reason.trim()}")
                    },
                    timestamp = now
                )
            )

            if (contract.status == ContractStatus.DRAFT && newStatus == ContractStatus.ACTIVE) {
                val existingSchedules = extensionDao.getRentSchedulesForContractSync(contractId)
                if (existingSchedules.isEmpty()) {
                    generateSchedulesAndCommissionLocked(
                        contract = contract.copy(status = newStatus),
                        propertyTitle = property.title,
                        config = config,
                        actor = actor,
                        monthsCount = 6,
                        now = now
                    )
                }
            }

            if (newStatus == ContractStatus.CANCELLED) {
                extensionDao.waiveUnpaidSchedulesForContract(contractId)
                val baseComm = extensionDao.getBaseCommissionForContractSync(contractId)
                if (baseComm != null && baseComm.status == CommissionStatus.CALCULATED) {
                    extensionDao.markCommissionCancelled(baseComm.id, "Annulée suite à la résiliation du contrat ${contract.contractReference}.")
                }
            }

            if (newStatus == ContractStatus.COMPLETED && contract.contractType == TransactionType.SALE) {
                propertyDao.updatePropertyStatus(property.id, PropertyStatus.SOLD)
            }

            contract.clientUserId?.let { clientId ->
                interactionDao.insertNotification(
                    Notification(
                        userId = clientId,
                        title = "Mise à jour contrat ${contract.contractReference}",
                        message = "Votre contrat pour « ${property.title} » est désormais : ${newStatus.label}.",
                        type = NotificationType.CONTRACT,
                        relatedEntityId = contractId
                    )
                )
            }
        }

        Result.success(Unit)
    }

    suspend fun confirmContractAsClient(
        actorUserId: Long,
        contractId: Long
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val actor = userDao.getUserByIdSync(actorUserId)
            ?: return@withContext Result.failure(ForbiddenException("Session invalide."))
        val contract = interactionDao.getContractById(contractId)
            ?: return@withContext Result.failure(IllegalArgumentException("Contrat introuvable."))

        val matchesClient = contract.clientUserId == actor.id ||
            (contract.clientEmail.isNotBlank() && contract.clientEmail.equals(actor.email, ignoreCase = true))
        if (!matchesClient) {
            return@withContext Result.failure(ForbiddenException("Ce contrat ne vous est pas destiné."))
        }
        if (contract.clientConfirmedAt != null) {
            return@withContext Result.failure(IllegalStateException("Vous avez déjà confirmé ce contrat."))
        }

        val now = System.currentTimeMillis()
        val clientForRemote = activeApiClient()
        var remoteConfirmed = false
        if (clientForRemote != null && contract.serverId != null) {
            val remote = clientForRemote.clientConfirmContract(contract.serverId)
            if (remote.isSuccess) {
                remoteConfirmed = true
            } else {
                val err = remote.exceptionOrNull()
                if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la confirmation du contrat."))
                }
            }
        }

        inTx {
            interactionDao.markContractConfirmedByClient(contractId, actor.id, now)
            if (contract.serverId != null) {
                interactionDao.updateContractSyncState(
                    id = contractId,
                    serverId = contract.serverId,
                    syncStatus = if (remoteConfirmed) "SYNCED" else "PENDING_CLIENT_CONFIRM",
                    lastSyncedAt = if (remoteConfirmed) now else contract.lastSyncedAt
                )
            }
            extensionDao.insertContractEvent(
                ContractEvent(
                    contractId = contractId,
                    propertyId = contract.propertyId,
                    actorUserId = actor.id,
                    actorName = actor.fullName,
                    actorRole = actor.role.name,
                    eventType = "CLIENT_CONFIRMED",
                    previousStatus = contract.status.name,
                    newStatus = contract.status.name,
                    description = "Accord et signature électronique confirmés par ${actor.fullName}.",
                    timestamp = now
                )
            )
            interactionDao.insertNotification(
                Notification(
                    userId = contract.agentId ?: contract.ownerId,
                    title = "Contrat confirmé par le client",
                    message = "${actor.fullName} a validé le contrat ${contract.contractReference}.",
                    type = NotificationType.CONTRACT,
                    relatedEntityId = contractId
                )
            )
        }

        Result.success(Unit)
    }

    private suspend fun generateSchedulesAndCommissionLocked(
        contract: PropertyContract,
        propertyTitle: String,
        config: CommissionConfig,
        actor: User,
        monthsCount: Int,
        now: Long
    ) {
        val schedules = mutableListOf<RentSchedule>()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.FRANCE)
        val dayFormat = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE)

        if (contract.contractType == TransactionType.RENT) {
            for (index in 1..monthsCount) {
                val itemCal = (cal.clone() as Calendar).apply {
                    add(Calendar.MONTH, index - 1)
                    set(Calendar.DAY_OF_MONTH, 5)
                }
                val periodText = monthFormat.format(Date(itemCal.timeInMillis))
                    .replaceFirstChar { it.uppercase() }
                schedules.add(
                    RentSchedule(
                        contractId = contract.id,
                        propertyId = contract.propertyId,
                        payerUserId = contract.clientUserId,
                        payerEmail = contract.clientEmail,
                        ownerId = contract.ownerId,
                        agentId = contract.agentId,
                        installmentNumber = index,
                        periodLabel = "Loyer $periodText",
                        dueDateMillis = itemCal.timeInMillis,
                        dueDateLabel = dayFormat.format(Date(itemCal.timeInMillis)),
                        amountMga = contract.amount,
                        status = if (index == 1) RentScheduleStatus.DUE else RentScheduleStatus.UPCOMING,
                        createdAt = now
                    )
                )
            }
        } else {
            val depositOrPrice = if (contract.depositAmount > 0.0 && contract.depositAmount < contract.amount) {
                listOf(
                    RentSchedule(
                        contractId = contract.id,
                        propertyId = contract.propertyId,
                        payerUserId = contract.clientUserId,
                        payerEmail = contract.clientEmail,
                        ownerId = contract.ownerId,
                        agentId = contract.agentId,
                        installmentNumber = 1,
                        periodLabel = "Acompte notarié d'acquisition",
                        dueDateMillis = now,
                        dueDateLabel = dayFormat.format(Date(now)),
                        amountMga = contract.depositAmount,
                        status = RentScheduleStatus.DUE,
                        createdAt = now
                    ),
                    RentSchedule(
                        contractId = contract.id,
                        propertyId = contract.propertyId,
                        payerUserId = contract.clientUserId,
                        payerEmail = contract.clientEmail,
                        ownerId = contract.ownerId,
                        agentId = contract.agentId,
                        installmentNumber = 2,
                        periodLabel = "Solde final de vente",
                        dueDateMillis = now + 30L * 86_400_000L,
                        dueDateLabel = dayFormat.format(Date(now + 30L * 86_400_000L)),
                        amountMga = contract.amount - contract.depositAmount,
                        status = RentScheduleStatus.UPCOMING,
                        createdAt = now
                    )
                )
            } else {
                listOf(
                    RentSchedule(
                        contractId = contract.id,
                        propertyId = contract.propertyId,
                        payerUserId = contract.clientUserId,
                        payerEmail = contract.clientEmail,
                        ownerId = contract.ownerId,
                        agentId = contract.agentId,
                        installmentNumber = 1,
                        periodLabel = "Prix d'acquisition ($propertyTitle)",
                        dueDateMillis = now,
                        dueDateLabel = dayFormat.format(Date(now)),
                        amountMga = contract.amount,
                        status = RentScheduleStatus.DUE,
                        createdAt = now
                    )
                )
            }
            schedules.addAll(depositOrPrice)
        }

        extensionDao.insertRentSchedules(schedules)
        extensionDao.insertContractEvent(
            ContractEvent(
                contractId = contract.id,
                propertyId = contract.propertyId,
                actorUserId = actor.id,
                actorName = actor.fullName,
                actorRole = actor.role.name,
                eventType = "SCHEDULE_GENERATED",
                previousStatus = contract.status.name,
                newStatus = contract.status.name,
                description = "${schedules.size} échéance(s) en Ariary générée(s) automatiquement.",
                timestamp = now
            )
        )
        extensionDao.insertFinancialAuditLog(
            FinancialAuditLog(
                contractId = contract.id,
                actorUserId = actor.id,
                actorRole = actor.role.name,
                action = "SCHEDULE_CREATED",
                details = "Échéancier généré (${schedules.size} échéances) pour contrat ${contract.contractReference}.",
                amountMga = contract.amount,
                timestamp = now
            )
        )

        val agentId = contract.agentId
        if (agentId != null && agentId > 0L) {
            val rate = if (contract.commissionRate > 0.0) contract.commissionRate
            else if (contract.contractType == TransactionType.SALE) config.saleRatePercent else config.rentRatePercent
            val (totalComm, agentComm, platformComm) = computeCommissionAmounts(
                baseAmountMga = contract.amount,
                ratePercent = rate,
                agentSharePercent = config.agentSharePercent
            )

            extensionDao.insertCommissionRecord(
                CommissionRecord(
                    contractId = contract.id,
                    propertyId = contract.propertyId,
                    paymentTransactionId = null,
                    agentId = agentId,
                    ownerId = contract.ownerId,
                    transactionType = contract.contractType,
                    baseAmountMga = contract.amount,
                    ratePercent = rate,
                    totalCommissionMga = totalComm,
                    agentAmountMga = agentComm,
                    platformAmountMga = platformComm,
                    status = CommissionStatus.CALCULATED,
                    notes = "Commission automatique (${rate}%) calculée à l'activation du contrat ${contract.contractReference}.",
                    createdAt = now
                )
            )
        }
    }

    private fun computeCommissionAmounts(
        baseAmountMga: Double,
        ratePercent: Double,
        agentSharePercent: Double
    ): Triple<Double, Double, Double> {
        val hundred = BigDecimal(100)
        val totalBd = BigDecimal.valueOf(baseAmountMga)
            .multiply(BigDecimal.valueOf(ratePercent))
            .divide(hundred, 2, RoundingMode.HALF_UP)
        val agentBd = totalBd
            .multiply(BigDecimal.valueOf(agentSharePercent))
            .divide(hundred, 2, RoundingMode.HALF_UP)
        val platformBd = totalBd.subtract(agentBd)
        return Triple(totalBd.toDouble(), agentBd.toDouble(), platformBd.toDouble())
    }

    suspend fun submitPaymentDeclaration(
        payerUserId: Long,
        scheduleId: Long,
        amountMga: Double,
        paymentMethod: PaymentMethod,
        referenceCode: String,
        note: String = ""
    ): Result<PaymentTransaction> = withContext(Dispatchers.IO) {
        val payer = userDao.getUserByIdSync(payerUserId)
            ?: return@withContext Result.failure(ForbiddenException("Veuillez vous connecter pour déclarer un paiement."))
        if (payer.isSuspended) {
            return@withContext Result.failure(ForbiddenException("Compte suspendu."))
        }

        val schedule = extensionDao.getRentScheduleById(scheduleId)
            ?: return@withContext Result.failure(IllegalArgumentException("Échéance introuvable."))
        val contract = interactionDao.getContractById(schedule.contractId)
            ?: return@withContext Result.failure(IllegalArgumentException("Contrat associé introuvable."))

        val isEligiblePayer = payer.id == schedule.payerUserId ||
            payer.id == contract.clientUserId ||
            (schedule.payerEmail.isNotBlank() && schedule.payerEmail.equals(payer.email, ignoreCase = true)) ||
            payer.role == UserRole.ADMIN
        if (!isEligiblePayer) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = payer.id,
                    userEmail = payer.email,
                    userRole = payer.role.name,
                    action = "UNAUTHORIZED_PAYMENT_DECLARATION",
                    resource = "/api/payments/schedules/$scheduleId",
                    statusCode = 403,
                    details = "Tentative de déclaration de paiement sur une échéance appartenant à un tiers.",
                    isThreat = true
                )
            )
            return@withContext Result.failure(ForbiddenException("Vous n'êtes pas autorisé à régler cette échéance."))
        }

        if (schedule.status == RentScheduleStatus.PAID || schedule.status == RentScheduleStatus.WAIVED) {
            return@withContext Result.failure(IllegalStateException("Cette échéance est déjà clôturée (${schedule.status.label})."))
        }
        if (extensionDao.countPendingTransactionsForSchedule(scheduleId) > 0) {
            return@withContext Result.failure(IllegalStateException("Un paiement est déjà en attente de confirmation pour cette échéance."))
        }
        if (amountMga <= 0.0) {
            return@withContext Result.failure(IllegalArgumentException("Le montant versé en Ariary doit être positif."))
        }

        val cleanRef = referenceCode.trim()
        if (paymentMethod != PaymentMethod.CASH && cleanRef.length < 4) {
            return@withContext Result.failure(
                IllegalArgumentException("La référence de transaction (${paymentMethod.label}) est obligatoire (min 4 caractères).")
            )
        }
        val finalRef = cleanRef.ifBlank { "ESP-${System.currentTimeMillis() % 100000}" }
        val now = System.currentTimeMillis()
        val beneficiaryId = contract.ownerId
        val mutationUuid = java.util.UUID.randomUUID().toString()

        val clientForRemote = activeApiClient()
        var remotePaymentDto: com.example.data.remote.PaymentTransactionDto? = null
        if (clientForRemote != null && contract.serverId != null &&
            (contract.contractType != TransactionType.RENT || schedule.serverId != null)
        ) {
            val remote = clientForRemote.submitPayment(
                SubmitPaymentRequestDto(
                    contractId = contract.serverId,
                    scheduleId = schedule.serverId,
                    amountMga = amountMga,
                    paymentMethod = paymentMethod.name,
                    referenceCode = finalRef,
                    note = note.trim(),
                    clientMutationUuid = mutationUuid
                )
            )
            if (remote.isSuccess) {
                remotePaymentDto = remote.getOrThrow()
            } else {
                val err = remote.exceptionOrNull()
                if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la déclaration de paiement."))
                }
            }
        }

        val createdTx = inTx {
            val tx = PaymentTransaction(
                scheduleId = schedule.id,
                contractId = contract.id,
                propertyId = contract.propertyId,
                payerUserId = payer.id,
                beneficiaryUserId = beneficiaryId,
                amountMga = amountMga,
                paymentMethod = paymentMethod,
                referenceCode = finalRef,
                note = note.trim(),
                status = PaymentTransactionStatus.PENDING_CONFIRMATION,
                submittedAt = now,
                serverId = remotePaymentDto?.id,
                syncStatus = if (remotePaymentDto != null) "SYNCED" else "PENDING_CREATE",
                lastSyncedAt = if (remotePaymentDto != null) now else null,
                clientMutationUuid = mutationUuid
            )
            val txId = extensionDao.insertPaymentTransaction(tx)

            extensionDao.updateRentScheduleStatus(
                scheduleId = schedule.id,
                status = RentScheduleStatus.PENDING_CONFIRMATION,
                paidAt = null
            )

            extensionDao.insertFinancialAuditLog(
                FinancialAuditLog(
                    contractId = contract.id,
                    scheduleId = schedule.id,
                    transactionId = txId,
                    actorUserId = payer.id,
                    actorRole = payer.role.name,
                    action = "PAYMENT_SUBMITTED",
                    details = "Déclaration ${paymentMethod.label} Réf=$finalRef (${schedule.periodLabel}) en attente de confirmation.",
                    amountMga = amountMga,
                    timestamp = now
                )
            )

            interactionDao.insertNotification(
                Notification(
                    userId = beneficiaryId,
                    title = "Paiement MGA à confirmer",
                    message = "${payer.fullName} a déclaré ${CurrencyFormatter.formatAriary(amountMga)} (${paymentMethod.label} • Réf $finalRef) pour « ${schedule.periodLabel} ».",
                    type = NotificationType.PAYMENT,
                    relatedEntityId = txId
                )
            )

            tx.copy(id = txId)
        }

        Result.success(createdTx)
    }

    suspend fun confirmOrRejectPayment(
        actorUserId: Long,
        transactionId: Long,
        confirm: Boolean,
        rejectionReason: String = ""
    ): Result<PaymentReceipt?> = withContext(Dispatchers.IO) {
        val actor = userDao.getUserByIdSync(actorUserId)
            ?: return@withContext Result.failure(ForbiddenException("Session invalide."))
        val tx = extensionDao.getPaymentTransactionById(transactionId)
            ?: return@withContext Result.failure(IllegalArgumentException("Transaction introuvable."))
        val contract = interactionDao.getContractById(tx.contractId)
            ?: return@withContext Result.failure(IllegalArgumentException("Contrat introuvable."))
        val schedule = tx.scheduleId?.let { extensionDao.getRentScheduleById(it) }
        if (contract.contractType == com.example.data.model.TransactionType.RENT && schedule == null) {
            return@withContext Result.failure(IllegalArgumentException("Échéance introuvable."))
        }
        val property = propertyDao.getPropertyByIdSync(tx.propertyId)
        val periodLabel = schedule?.periodLabel ?: "Acquisition / Acompte"

        val isAuthorized = actor.role == UserRole.ADMIN ||
            contract.ownerId == actor.id ||
            contract.agentId == actor.id ||
            property?.ownerId == actor.id ||
            property?.managedByAgentId == actor.id
        if (!isAuthorized) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = actor.id,
                    userEmail = actor.email,
                    userRole = actor.role.name,
                    action = "UNAUTHORIZED_PAYMENT_CONFIRMATION",
                    resource = "/api/payments/transactions/$transactionId/confirm",
                    statusCode = 403,
                    details = "Tentative non autorisée de confirmation de paiement ID=$transactionId.",
                    isThreat = true
                )
            )
            return@withContext Result.failure(ForbiddenException("Seul le propriétaire, l'agent gestionnaire ou l'administrateur peut confirmer un paiement."))
        }

        if (tx.status != PaymentTransactionStatus.PENDING_CONFIRMATION) {
            return@withContext Result.failure(IllegalStateException("Cette transaction a déjà été traitée (${tx.status.label})."))
        }

        val cleanReject = rejectionReason.trim()
        if (!confirm && cleanReject.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Veuillez indiquer un motif de rejet précis."))
        }

        val now = System.currentTimeMillis()
        val payerUser = userDao.getUserByIdSync(tx.payerUserId)
        val config = ensureDefaultCommissionConfig()

        val clientForRemote = activeApiClient()
        var remoteConfirmed = false
        if (clientForRemote != null && tx.serverId != null) {
            val remote = if (confirm) {
                clientForRemote.confirmPayment(tx.serverId).map { Unit }
            } else {
                clientForRemote.rejectPayment(tx.serverId, cleanReject).map { Unit }
            }
            if (remote.isSuccess) {
                remoteConfirmed = true
            } else {
                val err = remote.exceptionOrNull()
                if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                    return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors de la validation du paiement."))
                }
            }
        }

        val issuedReceipt = inTx {
            if (confirm) {
                extensionDao.updatePaymentTransactionDecision(
                    transactionId = tx.id,
                    status = PaymentTransactionStatus.CONFIRMED,
                    actorUserId = actor.id,
                    confirmedAt = now,
                    rejectionReason = ""
                )
                if (tx.serverId != null) {
                    extensionDao.updatePaymentTransactionSyncState(
                        id = tx.id,
                        serverId = tx.serverId,
                        syncStatus = if (remoteConfirmed) "SYNCED" else "PENDING_DECISION",
                        lastSyncedAt = if (remoteConfirmed) now else tx.lastSyncedAt
                    )
                }
                schedule?.let { sched ->
                    extensionDao.updateRentScheduleStatus(
                        scheduleId = sched.id,
                        status = RentScheduleStatus.PAID,
                        paidAt = now
                    )
                }

                val seq = extensionDao.countReceiptsSync() + 1
                val receiptNum = "QUITT-MDG-${Calendar.getInstance().get(Calendar.YEAR)}-${seq.toString().padStart(4, '0')}"
                val receipt = PaymentReceipt(
                    receiptNumber = receiptNum,
                    transactionId = tx.id,
                    scheduleId = schedule?.id,
                    contractId = contract.id,
                    propertyId = contract.propertyId,
                    payerUserId = tx.payerUserId,
                    payerName = payerUser?.fullName ?: contract.clientName,
                    beneficiaryName = actor.fullName,
                    propertyTitle = property?.title ?: "Bien #${contract.propertyId}",
                    periodLabel = periodLabel,
                    amountMga = tx.amountMga,
                    paymentMethod = tx.paymentMethod,
                    referenceCode = tx.referenceCode,
                    issuedAt = now
                )
                val receiptId = extensionDao.insertPaymentReceipt(receipt)

                extensionDao.insertFinancialAuditLog(
                    FinancialAuditLog(
                        contractId = contract.id,
                        scheduleId = schedule?.id,
                        transactionId = tx.id,
                        actorUserId = actor.id,
                        actorRole = actor.role.name,
                        action = "PAYMENT_CONFIRMED",
                        details = "Paiement Réf=${tx.referenceCode} confirmé. Quittance $receiptNum générée.",
                        amountMga = tx.amountMga,
                        timestamp = now
                    )
                )

                val agentId = contract.agentId ?: property?.managedByAgentId
                if (agentId != null && agentId > 0L && contract.contractType == TransactionType.RENT &&
                    extensionDao.getCommissionForPaymentSync(tx.id) == null
                ) {
                    val rate = if (contract.commissionRate > 0.0) contract.commissionRate else config.rentRatePercent
                    val (totalComm, agentComm, platformComm) = computeCommissionAmounts(
                        baseAmountMga = tx.amountMga,
                        ratePercent = rate,
                        agentSharePercent = config.agentSharePercent
                    )
                    extensionDao.insertCommissionRecord(
                        CommissionRecord(
                            contractId = contract.id,
                            propertyId = contract.propertyId,
                            paymentTransactionId = tx.id,
                            agentId = agentId,
                            ownerId = contract.ownerId,
                            transactionType = TransactionType.RENT,
                            baseAmountMga = tx.amountMga,
                            ratePercent = rate,
                            totalCommissionMga = totalComm,
                            agentAmountMga = agentComm,
                            platformAmountMga = platformComm,
                            status = CommissionStatus.CALCULATED,
                            notes = "Commission sur loyer confirmé ($periodLabel • Réf ${tx.referenceCode}).",
                            createdAt = now
                        )
                    )
                }

                interactionDao.insertNotification(
                    Notification(
                        userId = tx.payerUserId,
                        title = "Paiement confirmé • Quittance $receiptNum",
                        message = "Votre règlement de ${CurrencyFormatter.formatAriary(tx.amountMga)} ($periodLabel) est confirmé.",
                        type = NotificationType.PAYMENT,
                        relatedEntityId = receiptId
                    )
                )

                receipt.copy(id = receiptId)
            } else {
                extensionDao.updatePaymentTransactionDecision(
                    transactionId = tx.id,
                    status = PaymentTransactionStatus.REJECTED,
                    actorUserId = actor.id,
                    confirmedAt = now,
                    rejectionReason = cleanReject
                )
                if (tx.serverId != null) {
                    extensionDao.updatePaymentTransactionSyncState(
                        id = tx.id,
                        serverId = tx.serverId,
                        syncStatus = if (remoteConfirmed) "SYNCED" else "PENDING_DECISION",
                        lastSyncedAt = if (remoteConfirmed) now else tx.lastSyncedAt
                    )
                }
                schedule?.let { sched ->
                    val restoredStatus = if (sched.dueDateMillis < now) RentScheduleStatus.LATE else RentScheduleStatus.DUE
                    extensionDao.updateRentScheduleStatus(
                        scheduleId = sched.id,
                        status = restoredStatus,
                        paidAt = null
                    )
                }
                extensionDao.insertFinancialAuditLog(
                    FinancialAuditLog(
                        contractId = contract.id,
                        scheduleId = schedule?.id,
                        transactionId = tx.id,
                        actorUserId = actor.id,
                        actorRole = actor.role.name,
                        action = "PAYMENT_REJECTED",
                        details = "Déclaration Réf=${tx.referenceCode} rejetée : $cleanReject",
                        amountMga = tx.amountMga,
                        timestamp = now
                    )
                )
                interactionDao.insertNotification(
                    Notification(
                        userId = tx.payerUserId,
                        title = "Déclaration de paiement rejetée",
                        message = "Votre paiement ($periodLabel) a été refusé : $cleanReject",
                        type = NotificationType.PAYMENT,
                        relatedEntityId = schedule?.id ?: tx.id
                    )
                )
                null
            }
        }

        Result.success(issuedReceipt)
    }

    suspend fun updateCommissionConfig(
        adminUserId: Long,
        saleRatePercent: Double,
        rentRatePercent: Double,
        agentSharePercent: Double
    ): Result<CommissionConfig> = withContext(Dispatchers.IO) {
        val admin = userDao.getUserByIdSync(adminUserId)
        val check = securityManager.verifyAdminUser(admin, "UPDATE_COMMISSION_CONFIG", "/api/admin/commissions/config")
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        if (saleRatePercent !in 0.5..50.0 || rentRatePercent !in 0.5..50.0) {
            return@withContext Result.failure(IllegalArgumentException("Les taux de commission doivent être compris entre 0,5% et 50%."))
        }
        if (agentSharePercent !in 5.0..100.0) {
            return@withContext Result.failure(IllegalArgumentException("La part agent doit être comprise entre 5% et 100%."))
        }

        val platformShare = 100.0 - agentSharePercent
        val updated = CommissionConfig(
            id = 1L,
            saleRatePercent = saleRatePercent,
            rentRatePercent = rentRatePercent,
            agentSharePercent = agentSharePercent,
            platformSharePercent = platformShare,
            updatedByAdminId = adminUserId,
            updatedAt = System.currentTimeMillis()
        )
        extensionDao.upsertCommissionConfig(updated)
        securityManager.recordSecurityLog(
            userId = adminUserId,
            userEmail = admin?.email,
            userRole = UserRole.ADMIN.name,
            action = "COMMISSION_CONFIG_UPDATED",
            resource = "/api/admin/commissions/config",
            statusCode = 200,
            details = "Barème mis à jour : Vente=$saleRatePercent%, Location=$rentRatePercent%, Part Agent=$agentSharePercent%.",
            isThreat = false
        )
        Result.success(updated)
    }

    suspend fun validateCommission(
        adminUserId: Long,
        commissionId: Long,
        notes: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val admin = userDao.getUserByIdSync(adminUserId)
        val check = securityManager.verifyAdminUser(admin, "VALIDATE_COMMISSION", "/api/admin/commissions/$commissionId/validate")
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        val commission = extensionDao.getCommissionById(commissionId)
            ?: return@withContext Result.failure(IllegalArgumentException("Commission introuvable."))
        if (commission.status != CommissionStatus.CALCULATED) {
            return@withContext Result.failure(IllegalStateException("Seule une commission calculée peut être validée."))
        }

        val now = System.currentTimeMillis()
        val finalNotes = notes.trim().ifBlank { commission.notes }
        inTx {
            extensionDao.markCommissionValidated(commissionId, adminUserId, now, finalNotes)
            commission.agentId?.let { agentUserId ->
                interactionDao.insertNotification(
                    Notification(
                        userId = agentUserId,
                        title = "Commission validée",
                        message = "Votre commission de ${commission.formattedAgentMga} a été validée par l'administration.",
                        type = NotificationType.COMMISSION,
                        relatedEntityId = commissionId
                    )
                )
            }
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = adminUserId,
                    userEmail = admin?.email,
                    userRole = UserRole.ADMIN.name,
                    action = "COMMISSION_VALIDATED",
                    resource = "/api/admin/commissions/$commissionId/validate",
                    statusCode = 200,
                    details = "Commission ID=$commissionId validée (${commission.formattedAgentMga}).",
                    isThreat = false
                )
            )
        }
        Result.success(Unit)
    }

    suspend fun markCommissionPaid(
        adminUserId: Long,
        commissionId: Long,
        payoutReference: String,
        notes: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val admin = userDao.getUserByIdSync(adminUserId)
        val check = securityManager.verifyAdminUser(admin, "PAY_COMMISSION", "/api/admin/commissions/$commissionId/pay")
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }
        val commission = extensionDao.getCommissionById(commissionId)
            ?: return@withContext Result.failure(IllegalArgumentException("Commission introuvable."))
        if (commission.status == CommissionStatus.PAID || commission.status == CommissionStatus.CANCELLED) {
            return@withContext Result.failure(IllegalStateException("Cette commission est déjà clôturée (${commission.status.label})."))
        }
        val cleanRef = payoutReference.trim()
        if (cleanRef.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("Veuillez saisir la référence de versement (MVola / Virement)."))
        }

        val now = System.currentTimeMillis()
        val finalNotes = notes.trim().ifBlank { "Versée par virement / Mobile Money (Réf: $cleanRef)." }
        inTx {
            if (commission.status == CommissionStatus.CALCULATED) {
                extensionDao.markCommissionValidated(commissionId, adminUserId, now, finalNotes)
            }
            extensionDao.markCommissionPaid(commissionId, adminUserId, now, cleanRef, finalNotes)
            commission.agentId?.let { agentUserId ->
                interactionDao.insertNotification(
                    Notification(
                        userId = agentUserId,
                        title = "Commission versée (${commission.formattedAgentMga})",
                        message = "Versement effectué sous la référence $cleanRef.",
                        type = NotificationType.COMMISSION,
                        relatedEntityId = commissionId
                    )
                )
            }
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = adminUserId,
                    userEmail = admin?.email,
                    userRole = UserRole.ADMIN.name,
                    action = "COMMISSION_PAID",
                    resource = "/api/admin/commissions/$commissionId/pay",
                    statusCode = 200,
                    details = "Commission ID=$commissionId versée (${commission.formattedAgentMga}, Réf=$cleanRef).",
                    isThreat = false
                )
            )
        }
        Result.success(Unit)
    }

    private fun formatShortDate(millis: Long): String {
        return SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date(millis))
    }
}
