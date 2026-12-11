package com.example.data.remote

import androidx.room.withTransaction
import com.example.data.auth.DataStoreTokenStorage
import com.example.data.local.AppDatabase
import com.example.data.model.AccountStatus
import com.example.data.model.CommissionRecord
import com.example.data.model.CommissionStatus
import com.example.data.model.ContractStatus
import com.example.data.model.InquiryStatus
import com.example.data.model.InquiryType
import com.example.data.model.Notification
import com.example.data.model.NotificationType
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PaymentTransactionStatus
import com.example.data.model.Property
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyInquiry
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.RentSchedule
import com.example.data.model.RentScheduleStatus
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.VisitRequest
import com.example.data.model.VisitStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

data class SyncReport(
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
    val offlineSkipped: Boolean = false,
    val errorMessage: String? = null
)

class SyncManager(
    private val database: AppDatabase,
    private val apiClient: MadaImmoApiClient,
    private val tokenStorage: DataStoreTokenStorage,
    private val fcmTokenManager: com.example.notifications.FcmTokenManager? = null
) {
    private val userDao = database.userDao()
    private val propertyDao = database.propertyDao()
    private val interactionDao = database.interactionDao()
    private val extensionDao = database.extensionDao()

    suspend fun syncAll(currentUser: User?): SyncReport = withContext(Dispatchers.IO) {
        val currentAccountKey = currentUser?.let { "${it.serverId ?: it.id}:${it.email.trim().lowercase()}" }
        runCatching { fcmTokenManager?.flushPendingRevocation(currentAccountKey = currentAccountKey) }

        val accessToken = tokenStorage.getAccessToken()
        if (accessToken.isNullOrBlank()) {
            return@withContext SyncReport(offlineSkipped = true)
        }

        var pushed = 0
        pushed += pushPendingProperties()
        pushed += pushPendingInquiries()
        pushed += pushPendingVisits()
        pushed += pushPendingMessages()
        pushed += pushPendingContracts()
        pushed += pushPendingPayments()

        if (currentUser?.role == UserRole.AGENT || currentUser?.role == UserRole.ADMIN) {
            apiClient.listOwners().onSuccess { owners ->
                syncOwnersIntoRoom(owners)
            }
        }

        val lastSync = tokenStorage.getLastSyncAtMillis()
        val pullResult = apiClient.pullSync(lastSync)
        if (pullResult.isFailure) {
            val err = pullResult.exceptionOrNull()
            return@withContext if (MadaImmoApiClient.isConnectivityFailure(err)) {
                SyncReport(pushedCount = pushed, offlineSkipped = true)
            } else {
                SyncReport(pushedCount = pushed, errorMessage = err?.message)
            }
        }

        val pull = pullResult.getOrNull() ?: return@withContext SyncReport(pushedCount = pushed)
        val pulledCount = mergePullIntoRoom(pull)
        if (pull.serverTimestampMillis > 0L) {
            tokenStorage.saveLastSyncAtMillis(pull.serverTimestampMillis)
        }

        SyncReport(pushedCount = pushed, pulledCount = pulledCount, offlineSkipped = false)
    }

    private suspend fun pushPendingProperties(): Int {
        var count = 0
        val pending = propertyDao.getPendingSyncProperties()
        for (prop in pending) {
            val mutationUuid = prop.clientMutationUuid ?: UUID.randomUUID().toString()
            val storedImages = propertyDao.getImagesForPropertySync(prop.id)
            val resolvedImages = mutableListOf<PropertyImage>()
            var uploadBlockedOffline = false

            for ((index, img) in storedImages.withIndex()) {
                val rawUrl = img.imageUrl.trim()
                if (rawUrl.startsWith("file:")) {
                    val file = runCatching { java.io.File(java.net.URI(rawUrl)) }.getOrNull()
                        ?: java.io.File(rawUrl.removePrefix("file://").removePrefix("file:"))
                    if (file.exists() && file.isFile && file.length() in 1L..(15L * 1024L * 1024L)) {
                        val bytes = runCatching { file.readBytes() }.getOrNull()
                        if (bytes != null && bytes.isNotEmpty()) {
                            val uploadRes = apiClient.uploadMedia(
                                fileName = file.name.ifBlank { "property_${prop.id}_$index.jpg" },
                                category = "properties",
                                bytes = bytes
                            )
                            if (uploadRes.isSuccess) {
                                val remoteUrl = apiClient.resolveMediaUrl(uploadRes.getOrThrow().url)
                                resolvedImages.add(img.copy(imageUrl = remoteUrl))
                            } else {
                                val err = uploadRes.exceptionOrNull()
                                if (MadaImmoApiClient.isConnectivityFailure(err)) {
                                    uploadBlockedOffline = true
                                    break
                                }
                                resolvedImages.add(img)
                            }
                        }
                    }
                } else if (!rawUrl.startsWith("content://")) {
                    resolvedImages.add(img)
                }
            }
            if (uploadBlockedOffline) {
                continue
            }
            if (resolvedImages != storedImages && resolvedImages.isNotEmpty()) {
                propertyDao.deleteImagesForProperty(prop.id)
                propertyDao.insertPropertyImages(resolvedImages)
            }

            val images = resolvedImages.map { it.imageUrl }
            val primaryIdx = resolvedImages
                .indexOfFirst { it.isPrimary }
                .takeIf { it >= 0 } ?: 0

            val ownerServerId = userDao.getUserByIdSync(prop.ownerId)?.serverId ?: continue
            val agentServerId = if (prop.managedByAgentId != null) {
                userDao.getUserByIdSync(prop.managedByAgentId)?.serverId ?: continue
            } else {
                null
            }

            val remoteResult = when {
                prop.serverId == null -> apiClient.createProperty(
                    CreatePropertyRequestDto(
                        ownerId = ownerServerId,
                        managedByAgentId = agentServerId,
                        title = prop.title,
                        description = prop.description,
                        price = prop.price,
                        currency = prop.currency,
                        propertyType = prop.propertyType.name,
                        transactionType = prop.transactionType.name,
                        address = prop.address,
                        city = prop.city,
                        district = prop.district,
                        region = prop.region,
                        adminDistrict = prop.adminDistrict,
                        commune = prop.commune,
                        fokontany = prop.fokontany,
                        quartier = prop.quartier,
                        latitude = prop.latitude.takeIf { prop.hasValidCoordinates },
                        longitude = prop.longitude.takeIf { prop.hasValidCoordinates },
                        area = prop.area,
                        bedrooms = prop.bedrooms,
                        bathrooms = prop.bathrooms,
                        rooms = prop.rooms,
                        floor = prop.floor,
                        parking = prop.parking,
                        imageUrls = images,
                        primaryImageIndex = primaryIdx,
                        submitForValidation = prop.status != PropertyStatus.DRAFT,
                        clientMutationUuid = mutationUuid
                    )
                )
                prop.syncStatus == "PENDING_ARCHIVE" -> apiClient.archiveProperty(
                    propertyServerId = prop.serverId,
                    reason = prop.archivedReason.orEmpty()
                )
                prop.syncStatus == "PENDING_REACTIVATE" -> apiClient.reactivateProperty(
                    propertyServerId = prop.serverId,
                    request = ReactivatePropertyRequestDto(
                        confirmEndOfRental = true,
                        confirmAvailabilityChecked = true,
                        verificationNote = "Synchronisation hors ligne"
                    )
                )
                prop.syncStatus == "PENDING_MODERATE" -> apiClient.moderateProperty(
                    propertyServerId = prop.serverId,
                    status = prop.status.name,
                    reason = prop.rejectionReason
                )
                else -> apiClient.updateProperty(
                    propertyServerId = prop.serverId,
                    request = UpdatePropertyRequestDto(
                        title = prop.title,
                        description = prop.description,
                        price = prop.price,
                        propertyType = prop.propertyType.name,
                        transactionType = prop.transactionType.name,
                        address = prop.address,
                        city = prop.city,
                        district = prop.district,
                        region = prop.region,
                        adminDistrict = prop.adminDistrict,
                        commune = prop.commune,
                        fokontany = prop.fokontany,
                        quartier = prop.quartier,
                        latitude = prop.latitude.takeIf { prop.hasValidCoordinates },
                        longitude = prop.longitude.takeIf { prop.hasValidCoordinates },
                        area = prop.area,
                        bedrooms = prop.bedrooms,
                        bathrooms = prop.bathrooms,
                        rooms = prop.rooms,
                        floor = prop.floor,
                        parking = prop.parking,
                        imageUrls = images,
                        primaryImageIndex = primaryIdx,
                        submitForValidation = prop.status == PropertyStatus.PENDING
                    )
                )
            }

            remoteResult.onSuccess { dto ->
                propertyDao.updatePropertySyncState(
                    id = prop.id,
                    serverId = dto.id,
                    syncStatus = "SYNCED",
                    lastSyncedAt = System.currentTimeMillis(),
                    mutationUuid = mutationUuid
                )
                count++
            }.onFailure { err ->
                if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                    propertyDao.updatePropertySyncState(
                        id = prop.id,
                        serverId = prop.serverId,
                        syncStatus = "SYNC_CONFLICT",
                        lastSyncedAt = prop.lastSyncedAt,
                        mutationUuid = mutationUuid
                    )
                }
            }
        }
        return count
    }

    private suspend fun pushPendingInquiries(): Int {
        var count = 0
        for (inq in interactionDao.getPendingSyncInquiries()) {
            val localProp = propertyDao.getPropertyByIdSync(inq.propertyId) ?: continue
            val targetPropServerId = localProp.serverId ?: continue
            val mutationUuid = inq.clientMutationUuid ?: UUID.randomUUID().toString()
            if (inq.serverId == null) {
                apiClient.createInquiry(
                    CreateInquiryRequestDto(
                        propertyId = targetPropServerId,
                        inquiryType = inq.inquiryType.name,
                        applicantPhone = inq.applicantPhone,
                        message = inq.message,
                        proposedPrice = inq.proposedPrice,
                        monthlyIncome = inq.monthlyIncome,
                        guarantorAvailable = inq.guarantorAvailable,
                        clientMutationUuid = mutationUuid
                    )
                ).onSuccess { dto ->
                    var finalResult: Result<InquiryDto> = Result.success(dto)
                    if (inq.status != InquiryStatus.PENDING) {
                        finalResult = apiClient.updateInquiryStatus(dto.id, inq.status.name, inq.rejectionReason)
                    }
                    finalResult.onSuccess { updatedDto ->
                        interactionDao.updateInquirySyncState(
                            id = inq.id,
                            serverId = updatedDto.id,
                            syncStatus = "SYNCED",
                            lastSyncedAt = System.currentTimeMillis()
                        )
                        count++
                    }.onFailure { err ->
                        val nextStatus = if (MadaImmoApiClient.isConnectivityFailure(err)) "PENDING_UPDATE" else "SYNC_CONFLICT"
                        interactionDao.updateInquirySyncState(inq.id, dto.id, nextStatus, inq.lastSyncedAt)
                    }
                }.onFailure { err ->
                    if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                        interactionDao.updateInquirySyncState(inq.id, inq.serverId, "SYNC_CONFLICT", inq.lastSyncedAt)
                    }
                }
            } else {
                apiClient.updateInquiryStatus(
                    inquiryServerId = inq.serverId,
                    status = inq.status.name,
                    rejectionReason = inq.rejectionReason
                ).onSuccess { dto ->
                    interactionDao.updateInquirySyncState(
                        id = inq.id,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = System.currentTimeMillis()
                    )
                    count++
                }.onFailure { err ->
                    if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                        interactionDao.updateInquirySyncState(inq.id, inq.serverId, "SYNC_CONFLICT", inq.lastSyncedAt)
                    }
                }
            }
        }
        return count
    }

    private suspend fun pushPendingVisits(): Int {
        var count = 0
        for (visit in interactionDao.getPendingSyncVisits()) {
            val localProp = propertyDao.getPropertyByIdSync(visit.propertyId) ?: continue
            val targetPropServerId = localProp.serverId ?: continue
            val mutationUuid = visit.clientMutationUuid ?: UUID.randomUUID().toString()
            if (visit.serverId == null) {
                apiClient.createVisit(
                    CreateVisitRequestDto(
                        propertyId = targetPropServerId,
                        requestedDate = visit.requestedDate,
                        requestedTime = visit.requestedTime,
                        message = visit.message,
                        clientMutationUuid = mutationUuid
                    )
                ).onSuccess { dto ->
                    var finalResult: Result<VisitDto> = Result.success(dto)
                    if (visit.status != VisitStatus.PENDING) {
                        finalResult = apiClient.updateVisitStatus(
                            visitServerId = dto.id,
                            status = visit.status.name,
                            reason = if (visit.status == VisitStatus.REJECTED || visit.status == VisitStatus.CANCELLED) {
                                visit.cancellationReason
                            } else "",
                            completedNotes = if (visit.status == VisitStatus.COMPLETED) visit.completedNotes else ""
                        )
                    }
                    finalResult.onSuccess { updatedDto ->
                        interactionDao.updateVisitSyncState(
                            id = visit.id,
                            serverId = updatedDto.id,
                            syncStatus = "SYNCED",
                            lastSyncedAt = System.currentTimeMillis()
                        )
                        count++
                    }.onFailure { err ->
                        val nextStatus = if (MadaImmoApiClient.isConnectivityFailure(err)) "PENDING_UPDATE" else "SYNC_CONFLICT"
                        interactionDao.updateVisitSyncState(visit.id, dto.id, nextStatus, visit.lastSyncedAt)
                    }
                }.onFailure { err ->
                    if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                        interactionDao.updateVisitSyncState(visit.id, visit.serverId, "SYNC_CONFLICT", visit.lastSyncedAt)
                    }
                }
            } else if (visit.syncStatus == "PENDING_RESCHEDULE") {
                apiClient.rescheduleVisit(
                    visitServerId = visit.serverId,
                    requestedDate = visit.requestedDate,
                    requestedTime = visit.requestedTime,
                    reason = visit.cancellationReason
                ).onSuccess { dto ->
                    interactionDao.updateVisitRescheduledSyncState(
                        id = visit.id,
                        serverId = dto.id,
                        rescheduledFromVisitId = dto.rescheduledFromVisitId ?: visit.serverId,
                        syncStatus = "SYNCED",
                        lastSyncedAt = System.currentTimeMillis()
                    )
                    count++
                }.onFailure { err ->
                    if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                        interactionDao.updateVisitSyncState(visit.id, visit.serverId, "SYNC_CONFLICT", visit.lastSyncedAt)
                    }
                }
            } else {
                apiClient.updateVisitStatus(
                    visitServerId = visit.serverId,
                    status = visit.status.name,
                    reason = if (visit.status == VisitStatus.REJECTED || visit.status == VisitStatus.CANCELLED) {
                        visit.cancellationReason
                    } else "",
                    completedNotes = if (visit.status == VisitStatus.COMPLETED) visit.completedNotes else ""
                ).onSuccess { dto ->
                    interactionDao.updateVisitSyncState(
                        id = visit.id,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = System.currentTimeMillis()
                    )
                    count++
                }.onFailure { err ->
                    if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                        interactionDao.updateVisitSyncState(visit.id, visit.serverId, "SYNC_CONFLICT", visit.lastSyncedAt)
                    }
                }
            }
        }
        return count
    }

    private suspend fun pushPendingMessages(): Int {
        var count = 0
        for (msg in interactionDao.getPendingSyncMessages()) {
            val conv = interactionDao.getConversationByIdSync(msg.conversationId) ?: continue
            val convServerId = conv.serverId ?: continue
            val mutationUuid = msg.clientMutationUuid ?: UUID.randomUUID().toString()
            apiClient.sendMessage(
                conversationServerId = convServerId,
                request = SendMessageRequestDto(
                    content = msg.content,
                    clientMutationUuid = mutationUuid
                )
            ).onSuccess { dto ->
                interactionDao.updateMessageSyncState(
                    id = msg.id,
                    serverId = dto.id,
                    syncStatus = "SYNCED",
                    lastSyncedAt = System.currentTimeMillis()
                )
                count++
            }
        }
        return count
    }

    private suspend fun pushPendingContracts(): Int {
        var count = 0
        for (c in interactionDao.getPendingSyncContracts()) {
            val prop = propertyDao.getPropertyByIdSync(c.propertyId) ?: continue
            val propServerId = prop.serverId ?: continue
            val now = System.currentTimeMillis()
            if (c.serverId == null) {
                val localSchedules = extensionDao.getRentSchedulesForContractSync(c.id)
                val monthsCount = localSchedules.size.takeIf { it > 0 } ?: 6
                apiClient.createContract(
                    CreateContractRequestDto(
                        propertyId = propServerId,
                        clientName = c.clientName,
                        clientEmail = c.clientEmail,
                        clientPhone = c.clientPhone,
                        contractType = c.contractType.name,
                        amountMga = c.amount,
                        depositAmountMga = c.depositAmount,
                        startDate = c.startDate,
                        endDate = c.endDate.ifBlank { null },
                        specialTerms = c.specialTerms,
                        activateImmediately = (c.status != ContractStatus.DRAFT),
                        rentalMonthsCount = monthsCount
                    )
                ).onSuccess { dto ->
                    if (localSchedules.isNotEmpty()) {
                        apiClient.listRentSchedules().onSuccess { remoteSchedules ->
                            val matchingRemote = remoteSchedules.filter { it.contractId == dto.id }
                            for (localSched in localSchedules) {
                                val remoteSched = matchingRemote.firstOrNull {
                                    it.installmentNumber == localSched.installmentNumber
                                }
                                if (remoteSched != null) {
                                    extensionDao.updateRentScheduleSyncState(
                                        id = localSched.id,
                                        serverId = remoteSched.id,
                                        syncStatus = "SYNCED",
                                        lastSyncedAt = now
                                    )
                                }
                            }
                        }
                    }

                    if (c.clientConfirmedAt != null) {
                        apiClient.clientConfirmContract(dto.id)
                    }
                    if (c.status == ContractStatus.COMPLETED || c.status == ContractStatus.CANCELLED) {
                        apiClient.updateContractStatus(dto.id, c.status.name, c.cancellationReason)
                    }

                    interactionDao.updateContractServerReferenceAndSyncState(
                        id = c.id,
                        contractReference = dto.contractReference,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now
                    )
                    count++
                }.onFailure { err ->
                    if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                        interactionDao.updateContractSyncState(c.id, c.serverId, "SYNC_CONFLICT", c.lastSyncedAt)
                    }
                }
            } else {
                val remoteResult = if (c.syncStatus == "PENDING_CLIENT_CONFIRM") {
                    apiClient.clientConfirmContract(c.serverId)
                } else {
                    apiClient.updateContractStatus(c.serverId, c.status.name, c.cancellationReason)
                }
                remoteResult.onSuccess { dto ->
                    interactionDao.updateContractSyncState(
                        id = c.id,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now
                    )
                    count++
                }.onFailure { err ->
                    if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                        interactionDao.updateContractSyncState(c.id, c.serverId, "SYNC_CONFLICT", c.lastSyncedAt)
                    }
                }
            }
        }
        return count
    }

    private suspend fun pushPendingPayments(): Int {
        var count = 0
        for (tx in extensionDao.getPendingSyncPaymentTransactions()) {
            val contract = interactionDao.getContractById(tx.contractId) ?: continue
            val contractServerId = contract.serverId ?: continue
            val now = System.currentTimeMillis()
            if (tx.serverId == null) {
                var scheduleServerId: Long? = null
                if (tx.scheduleId != null) {
                    val localSched = extensionDao.getRentScheduleById(tx.scheduleId)
                    scheduleServerId = localSched?.serverId
                    if (localSched != null && scheduleServerId == null) {
                        apiClient.listRentSchedules().onSuccess { remoteList ->
                            val matched = remoteList.firstOrNull {
                                it.contractId == contractServerId && it.installmentNumber == localSched.installmentNumber
                            }
                            if (matched != null) {
                                scheduleServerId = matched.id
                                extensionDao.updateRentScheduleSyncState(
                                    id = localSched.id,
                                    serverId = matched.id,
                                    syncStatus = "SYNCED",
                                    lastSyncedAt = now
                                )
                            }
                        }
                    }
                    if (contract.contractType == TransactionType.RENT && scheduleServerId == null) {
                        continue
                    }
                }

                val mutationUuid = tx.clientMutationUuid ?: UUID.randomUUID().toString()
                apiClient.submitPayment(
                    SubmitPaymentRequestDto(
                        contractId = contractServerId,
                        scheduleId = scheduleServerId,
                        amountMga = tx.amountMga,
                        paymentMethod = tx.paymentMethod.name,
                        referenceCode = tx.referenceCode,
                        note = tx.note,
                        clientMutationUuid = mutationUuid
                    )
                ).onSuccess { dto ->
                    var finalResult: Result<Unit> = Result.success(Unit)
                    if (tx.status == PaymentTransactionStatus.CONFIRMED) {
                        finalResult = apiClient.confirmPayment(dto.id).map { }
                    } else if (tx.status == PaymentTransactionStatus.REJECTED) {
                        finalResult = apiClient.rejectPayment(dto.id, tx.rejectionReason).map { }
                    }
                    finalResult.onSuccess {
                        extensionDao.updatePaymentTransactionSyncState(
                            id = tx.id,
                            serverId = dto.id,
                            syncStatus = "SYNCED",
                            lastSyncedAt = now
                        )
                        count++
                    }.onFailure { err ->
                        val nextStatus = if (MadaImmoApiClient.isConnectivityFailure(err)) "PENDING_DECISION" else "SYNC_CONFLICT"
                        extensionDao.updatePaymentTransactionSyncState(tx.id, dto.id, nextStatus, tx.lastSyncedAt)
                    }
                }.onFailure { err ->
                    if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                        extensionDao.updatePaymentTransactionSyncState(tx.id, tx.serverId, "SYNC_CONFLICT", tx.lastSyncedAt)
                    }
                }
            } else if (tx.syncStatus == "PENDING_DECISION") {
                val decisionResult = when (tx.status) {
                    PaymentTransactionStatus.CONFIRMED -> apiClient.confirmPayment(tx.serverId).map { }
                    PaymentTransactionStatus.REJECTED -> apiClient.rejectPayment(tx.serverId, tx.rejectionReason).map { }
                    else -> Result.success(Unit)
                }
                decisionResult.onSuccess {
                    extensionDao.updatePaymentTransactionSyncState(
                        id = tx.id,
                        serverId = tx.serverId,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now
                    )
                    count++
                }.onFailure { err ->
                    if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                        extensionDao.updatePaymentTransactionSyncState(tx.id, tx.serverId, "SYNC_CONFLICT", tx.lastSyncedAt)
                    }
                }
            }
        }
        return count
    }

    private suspend fun syncOwnersIntoRoom(owners: List<OwnerSummaryDto>) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            for (dto in owners) {
                val existing = userDao.getUserByServerIdSync(dto.id)
                    ?: userDao.getUserByEmail(dto.email.trim().lowercase())
                val parts = dto.fullName.trim().split(" ", limit = 2)
                val firstName = parts.getOrNull(0)?.ifBlank { "Propriétaire" } ?: "Propriétaire"
                val lastName = parts.getOrNull(1).orEmpty()
                if (existing == null) {
                    userDao.insertUser(
                        User(
                            firstName = firstName,
                            lastName = lastName,
                            email = dto.email.trim().lowercase(),
                            phone = dto.phone,
                            passwordHash = "",
                            role = UserRole.OWNER,
                            accountStatus = AccountStatus.ACTIVE,
                            serverId = dto.id,
                            syncStatus = "SYNCED",
                            lastSyncedAt = now
                        )
                    )
                } else if (existing.serverId != dto.id || existing.syncStatus != "SYNCED") {
                    userDao.updateUserSyncState(
                        id = existing.id,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now
                    )
                }
            }
        }
    }

    suspend fun mergePullIntoRoom(pull: SyncPullResponseDto): Int {
        val now = System.currentTimeMillis()
        var merged = 0
        database.withTransaction {
            for (dto in pull.properties) {
                val localOwnerId = ensureLocalUser(dto.ownerId, dto.ownerName, null, UserRole.OWNER, now)
                val localAgentId = dto.managedByAgentId?.let { ensureLocalUser(it, dto.agentName, null, UserRole.AGENT, now) }

                val existing = propertyDao.getPropertyByServerIdSync(dto.id)
                    ?: dto.clientMutationUuid?.let { propertyDao.getPropertyByMutationUuidSync(it) }
                if (existing != null && existing.syncStatus.startsWith("PENDING")) {
                    continue
                }

                val mapped = Property(
                    id = existing?.id ?: 0L,
                    ownerId = localOwnerId,
                    managedByAgentId = localAgentId,
                    title = dto.title,
                    description = dto.description,
                    price = dto.price,
                    currency = dto.currency,
                    propertyType = runCatching { PropertyType.valueOf(dto.propertyType) }.getOrDefault(PropertyType.APARTMENT),
                    transactionType = runCatching { TransactionType.valueOf(dto.transactionType) }.getOrDefault(TransactionType.RENT),
                    status = runCatching { PropertyStatus.valueOf(dto.status) }.getOrDefault(PropertyStatus.PUBLISHED),
                    address = dto.address,
                    city = dto.city,
                    district = dto.district,
                    region = dto.region,
                    adminDistrict = dto.adminDistrict,
                    commune = dto.commune,
                    fokontany = dto.fokontany,
                    quartier = dto.quartier,
                    latitude = dto.latitude ?: 0.0,
                    longitude = dto.longitude ?: 0.0,
                    area = dto.area,
                    bedrooms = dto.bedrooms,
                    bathrooms = dto.bathrooms,
                    rooms = dto.rooms,
                    floor = dto.floor,
                    parking = dto.parking,
                    viewCount = dto.viewCount,
                    rejectionReason = dto.rejectionReason,
                    archivedAt = dto.archivedAtMillis,
                    transactionDate = dto.transactionDateMillis,
                    finalPrice = dto.finalPrice,
                    archivedReason = dto.archivedReason,
                    finalizedTransactionType = dto.finalizedTransactionType?.let {
                        runCatching { TransactionType.valueOf(it) }.getOrNull()
                    },
                    createdAt = dto.createdAtMillis,
                    updatedAt = dto.updatedAtMillis,
                    serverId = dto.id,
                    syncStatus = "SYNCED",
                    lastSyncedAt = now,
                    clientMutationUuid = dto.clientMutationUuid ?: existing?.clientMutationUuid
                )
                val imgEntities = dto.images.map { img ->
                    PropertyImage(
                        propertyId = mapped.id,
                        imageUrl = apiClient.resolveMediaUrl(img.imageUrl),
                        isPrimary = img.isPrimary,
                        displayOrder = img.displayOrder
                    )
                }
                if (existing == null) {
                    propertyDao.insertPropertyWithImages(mapped, imgEntities)
                } else {
                    propertyDao.updatePropertyWithImages(mapped, imgEntities)
                }
                merged++
            }

            for (dto in pull.inquiries) {
                val localPropId = propertyDao.getPropertyByServerIdSync(dto.propertyId)?.id
                    ?: propertyDao.getPropertyByIdSync(dto.propertyId)?.id
                    ?: continue
                val localApplicantId = ensureLocalUser(dto.userId, dto.applicantName, dto.applicantEmail, UserRole.USER, now)
                val existing = interactionDao.getInquiryByServerIdSync(dto.id)
                    ?: dto.clientMutationUuid?.let { interactionDao.getInquiryByMutationUuidSync(it) }
                if (existing != null && existing.syncStatus.startsWith("PENDING")) continue

                interactionDao.insertInquiry(
                    PropertyInquiry(
                        id = existing?.id ?: 0L,
                        userId = localApplicantId,
                        propertyId = localPropId,
                        inquiryType = runCatching { InquiryType.valueOf(dto.inquiryType) }.getOrDefault(InquiryType.RENTAL),
                        applicantName = dto.applicantName,
                        applicantEmail = dto.applicantEmail,
                        applicantPhone = dto.applicantPhone,
                        message = dto.message,
                        proposedPrice = dto.proposedPrice,
                        monthlyIncome = dto.monthlyIncome,
                        guarantorAvailable = dto.guarantorAvailable,
                        status = runCatching { InquiryStatus.valueOf(dto.status) }.getOrDefault(InquiryStatus.PENDING),
                        processedByUserId = dto.processedByUserId,
                        rejectionReason = dto.rejectionReason,
                        createdAt = dto.createdAtMillis,
                        updatedAt = dto.updatedAtMillis,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now,
                        clientMutationUuid = dto.clientMutationUuid
                    )
                )
                merged++
            }

            for (dto in pull.visits) {
                val localPropId = propertyDao.getPropertyByServerIdSync(dto.propertyId)?.id
                    ?: propertyDao.getPropertyByIdSync(dto.propertyId)?.id
                    ?: continue
                val localVisitorId = ensureLocalUser(dto.userId, null, null, UserRole.USER, now)
                val existing = interactionDao.getVisitByServerIdSync(dto.id)
                    ?: dto.clientMutationUuid?.let { interactionDao.getVisitByMutationUuidSync(it) }
                if (existing != null && existing.syncStatus.startsWith("PENDING")) continue

                interactionDao.insertVisitRequest(
                    VisitRequest(
                        id = existing?.id ?: 0L,
                        userId = localVisitorId,
                        propertyId = localPropId,
                        requestedDate = dto.requestedDate,
                        requestedTime = dto.requestedTime,
                        message = dto.message,
                        status = runCatching { VisitStatus.valueOf(dto.status) }.getOrDefault(VisitStatus.PENDING),
                        completedNotes = dto.completedNotes,
                        cancellationReason = dto.cancellationReason,
                        rescheduledFromVisitId = dto.rescheduledFromVisitId,
                        completedAt = dto.completedAtMillis,
                        createdAt = dto.createdAtMillis,
                        updatedAt = dto.updatedAtMillis,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now,
                        clientMutationUuid = dto.clientMutationUuid
                    )
                )
                merged++
            }

            for (dto in pull.contracts) {
                val localPropId = propertyDao.getPropertyByServerIdSync(dto.propertyId)?.id
                    ?: propertyDao.getPropertyByIdSync(dto.propertyId)?.id
                    ?: continue
                val localOwnerId = ensureLocalUser(dto.ownerId, null, null, UserRole.OWNER, now)
                val localClientId = dto.clientUserId?.let { ensureLocalUser(it, dto.clientName, dto.clientEmail, UserRole.USER, now) }
                val localAgentId = dto.agentId?.let { ensureLocalUser(it, null, null, UserRole.AGENT, now) }
                val existing = interactionDao.getContractByServerIdSync(dto.id)
                    ?: interactionDao.getContractByReferenceSync(dto.contractReference)
                if (existing != null && existing.syncStatus.startsWith("PENDING")) continue

                interactionDao.insertContract(
                    PropertyContract(
                        id = existing?.id ?: 0L,
                        contractReference = dto.contractReference,
                        propertyId = localPropId,
                        ownerId = localOwnerId,
                        clientUserId = localClientId,
                        agentId = localAgentId,
                        clientName = dto.clientName,
                        clientEmail = dto.clientEmail,
                        clientPhone = dto.clientPhone,
                        contractType = runCatching { TransactionType.valueOf(dto.contractType) }.getOrDefault(TransactionType.RENT),
                        amount = dto.amountMga,
                        depositAmount = dto.depositAmountMga,
                        commissionRate = dto.commissionRatePercent,
                        startDate = dto.startDate,
                        endDate = dto.endDate.orEmpty(),
                        specialTerms = dto.specialTerms,
                        status = runCatching { ContractStatus.valueOf(dto.status) }.getOrDefault(ContractStatus.ACTIVE),
                        clientConfirmedAt = dto.clientConfirmedAtMillis,
                        completedAt = dto.completedAtMillis,
                        cancellationReason = dto.cancellationReason,
                        createdAt = dto.createdAtMillis,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now
                    )
                )
                merged++
            }

            for (dto in pull.rentSchedules) {
                val localContract = interactionDao.getContractByServerIdSync(dto.contractId) ?: continue
                val existing = interactionDao.getRentScheduleByServerIdSync(dto.id)
                    ?: interactionDao.getRentScheduleByContractAndInstallmentSync(localContract.id, dto.installmentNumber)
                val dueMillis = parseDateMillis(dto.dueDate, dto.createdAtMillis)
                interactionDao.insertRentScheduleSync(
                    RentSchedule(
                        id = existing?.id ?: 0L,
                        contractId = localContract.id,
                        propertyId = localContract.propertyId,
                        payerUserId = dto.payerUserId?.let { ensureLocalUser(it, null, dto.payerEmail, UserRole.USER, now) },
                        payerEmail = dto.payerEmail,
                        ownerId = localContract.ownerId,
                        agentId = localContract.agentId,
                        installmentNumber = dto.installmentNumber,
                        periodLabel = dto.periodLabel,
                        dueDateMillis = dueMillis,
                        dueDateLabel = dto.dueDate,
                        amountMga = dto.amountMga,
                        status = runCatching { RentScheduleStatus.valueOf(dto.status) }.getOrDefault(RentScheduleStatus.DUE),
                        paidAt = dto.paidAtMillis,
                        createdAt = dto.createdAtMillis,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now
                    )
                )
                merged++
            }

            for (dto in pull.payments) {
                val localContract = interactionDao.getContractByServerIdSync(dto.contractId) ?: continue
                val localScheduleId = if (dto.scheduleId != null) {
                    interactionDao.getRentScheduleByServerIdSync(dto.scheduleId)?.id ?: continue
                } else {
                    null
                }
                val localPayerId = ensureLocalUser(dto.payerUserId, null, null, UserRole.USER, now)
                val localBeneficiaryId = ensureLocalUser(dto.beneficiaryUserId, null, null, UserRole.OWNER, now)
                val existing = interactionDao.getPaymentTransactionByServerIdSync(dto.id)
                    ?: dto.clientMutationUuid?.let { extensionDao.getPaymentTransactionByMutationUuidSync(it) }
                if (existing != null && existing.syncStatus.startsWith("PENDING")) continue

                interactionDao.insertPaymentTransactionSync(
                    PaymentTransaction(
                        id = existing?.id ?: 0L,
                        scheduleId = localScheduleId,
                        contractId = localContract.id,
                        propertyId = localContract.propertyId,
                        payerUserId = localPayerId,
                        beneficiaryUserId = localBeneficiaryId,
                        amountMga = dto.amountMga,
                        paymentMethod = runCatching { PaymentMethod.valueOf(dto.paymentMethod) }.getOrDefault(PaymentMethod.MVOLA),
                        referenceCode = dto.referenceCode,
                        note = dto.note,
                        status = runCatching { PaymentTransactionStatus.valueOf(dto.status) }
                            .getOrDefault(PaymentTransactionStatus.PENDING_CONFIRMATION),
                        submittedAt = dto.submittedAtMillis,
                        confirmedByUserId = dto.confirmedByUserId,
                        confirmedAt = dto.confirmedAtMillis,
                        rejectionReason = dto.rejectionReason,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now,
                        clientMutationUuid = dto.clientMutationUuid
                    )
                )
                merged++
            }

            for (dto in pull.receipts) {
                val localTx = interactionDao.getPaymentTransactionByServerIdSync(dto.transactionId) ?: continue
                val existing = interactionDao.getPaymentReceiptByServerIdOrNumberSync(dto.id, dto.receiptNumber)
                interactionDao.insertPaymentReceiptSync(
                    PaymentReceipt(
                        id = existing?.id ?: 0L,
                        receiptNumber = dto.receiptNumber,
                        transactionId = localTx.id,
                        scheduleId = localTx.scheduleId,
                        contractId = localTx.contractId,
                        propertyId = localTx.propertyId,
                        payerUserId = localTx.payerUserId,
                        payerName = dto.payerName,
                        beneficiaryName = dto.beneficiaryName,
                        propertyTitle = dto.propertyTitle,
                        periodLabel = dto.periodLabel,
                        amountMga = dto.amountMga,
                        paymentMethod = runCatching { PaymentMethod.valueOf(dto.paymentMethod) }.getOrDefault(PaymentMethod.MVOLA),
                        referenceCode = dto.referenceCode,
                        issuedAt = dto.issuedAtMillis,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now
                    )
                )
                merged++
            }

            for (dto in pull.commissions) {
                val localContract = interactionDao.getContractByServerIdSync(dto.contractId) ?: continue
                val localAgentId = dto.agentId?.let { ensureLocalUser(it, null, null, UserRole.AGENT, now) }
                val existing = interactionDao.getCommissionByServerIdSync(dto.id)
                interactionDao.insertCommissionRecordSync(
                    CommissionRecord(
                        id = existing?.id ?: 0L,
                        contractId = localContract.id,
                        propertyId = localContract.propertyId,
                        paymentTransactionId = dto.paymentTransactionId?.let {
                            interactionDao.getPaymentTransactionByServerIdSync(it)?.id
                        },
                        agentId = localAgentId,
                        ownerId = localContract.ownerId,
                        transactionType = runCatching { TransactionType.valueOf(dto.transactionType) }
                            .getOrDefault(TransactionType.RENT),
                        baseAmountMga = dto.baseAmountMga,
                        ratePercent = dto.ratePercent,
                        totalCommissionMga = dto.totalCommissionMga,
                        agentAmountMga = dto.agentAmountMga,
                        platformAmountMga = dto.platformAmountMga,
                        status = runCatching { CommissionStatus.valueOf(dto.status) }.getOrDefault(CommissionStatus.CALCULATED),
                        payoutReference = dto.payoutReference,
                        validatedByAdminId = dto.validatedByAdminId,
                        validatedAt = dto.validatedAtMillis,
                        paidByAdminId = dto.paidByAdminId,
                        paidAt = dto.paidAtMillis,
                        notes = dto.notes,
                        createdAt = dto.createdAtMillis,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now
                    )
                )
                merged++
            }

            for (dto in pull.notifications) {
                val localUserId = ensureLocalUser(dto.userId, null, null, UserRole.USER, now)
                val existing = interactionDao.getNotificationByServerIdSync(dto.id)
                interactionDao.insertNotification(
                    Notification(
                        id = existing?.id ?: 0L,
                        userId = localUserId,
                        title = dto.title,
                        message = dto.message,
                        type = runCatching { NotificationType.valueOf(dto.type) }.getOrDefault(NotificationType.SYSTEM),
                        isRead = dto.isRead,
                        relatedEntityId = dto.relatedEntityId,
                        createdAt = dto.createdAtMillis,
                        serverId = dto.id,
                        syncStatus = "SYNCED",
                        lastSyncedAt = now
                    )
                )
                merged++
            }
        }
        return merged
    }

    private suspend fun ensureLocalUser(
        serverUserId: Long,
        fullName: String?,
        email: String?,
        defaultRole: UserRole,
        nowMillis: Long
    ): Long {
        userDao.getUserByServerIdSync(serverUserId)?.let { return it.id }
        val cleanEmail = email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        if (cleanEmail != null) {
            userDao.getUserByEmail(cleanEmail)?.let { existing ->
                userDao.updateUserSyncState(existing.id, serverUserId, "SYNCED", nowMillis)
                return existing.id
            }
        }
        val names = fullName.orEmpty().trim().split(" ", limit = 2)
        val firstName = names.getOrNull(0)?.ifBlank { null } ?: defaultRole.name.lowercase().replaceFirstChar { it.uppercase() }
        val lastName = names.getOrNull(1).orEmpty()
        return userDao.insertUser(
            User(
                firstName = firstName,
                lastName = lastName,
                email = cleanEmail ?: "sync_user_${serverUserId}@madaimmo.local",
                passwordHash = "",
                role = defaultRole,
                accountStatus = AccountStatus.ACTIVE,
                serverId = serverUserId,
                syncStatus = "SYNCED",
                lastSyncedAt = nowMillis
            )
        )
    }

    private fun parseDateMillis(dateStr: String, fallbackMillis: Long): Long {
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateStr)?.time
        }.getOrNull() ?: fallbackMillis
    }
}
