package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.Conversation
import com.example.data.model.ConversationParticipant
import com.example.data.model.Favorite
import com.example.data.model.Message
import com.example.data.model.Notification
import com.example.data.model.PropertyView
import com.example.data.model.Report
import com.example.data.model.ReportStatus
import com.example.data.model.VisitRequest
import com.example.data.model.VisitStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface InteractionDao {

    @Query("SELECT * FROM favorites WHERE userId = :userId")
    fun getFavoritesForUser(userId: Long): Flow<List<Favorite>>

    @Query("SELECT * FROM favorites WHERE userId = :userId AND propertyId = :propertyId LIMIT 1")
    suspend fun getFavorite(userId: Long, propertyId: Long): Favorite?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: Favorite): Long

    @Query("DELETE FROM favorites WHERE userId = :userId AND propertyId = :propertyId")
    suspend fun deleteFavorite(userId: Long, propertyId: Long)

    @Query("SELECT * FROM visit_requests WHERE userId = :userId ORDER BY createdAt DESC")
    fun getVisitsByUser(userId: Long): Flow<List<VisitRequest>>

    @Query("SELECT vr.* FROM visit_requests vr INNER JOIN properties p ON vr.propertyId = p.id WHERE p.ownerId = :ownerId ORDER BY vr.createdAt DESC")
    fun getVisitsForOwner(ownerId: Long): Flow<List<VisitRequest>>

    @Query("SELECT vr.* FROM visit_requests vr INNER JOIN properties p ON vr.propertyId = p.id WHERE p.managedByAgentId = :agentId ORDER BY vr.createdAt DESC")
    fun getVisitsForAgent(agentId: Long): Flow<List<VisitRequest>>

    @Query("SELECT * FROM visit_requests ORDER BY createdAt DESC")
    fun getAllVisits(): Flow<List<VisitRequest>>

    @Query("SELECT * FROM visit_requests WHERE id = :requestId LIMIT 1")
    suspend fun getVisitById(requestId: Long): VisitRequest?

    @Query("""
        SELECT COUNT(*) FROM visit_requests
        WHERE propertyId = :propertyId
          AND requestedDate = :requestedDate
          AND requestedTime = :requestedTime
          AND status IN ('PENDING', 'ACCEPTED')
          AND id != :excludeVisitId
    """)
    suspend fun countConflictingVisits(
        propertyId: Long,
        requestedDate: String,
        requestedTime: String,
        excludeVisitId: Long = -1L
    ): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisitRequest(request: VisitRequest): Long

    @Query("UPDATE visit_requests SET status = :status, updatedAt = :updatedAt WHERE id = :requestId")
    suspend fun updateVisitStatus(requestId: Long, status: VisitStatus, updatedAt: Long = System.currentTimeMillis())

    @Query("""
        UPDATE visit_requests
        SET status = :status,
            cancellationReason = :cancellationReason,
            completedNotes = :completedNotes,
            completedAt = :completedAt,
            updatedAt = :updatedAt
        WHERE id = :requestId
    """)
    suspend fun updateVisitDetails(
        requestId: Long,
        status: VisitStatus,
        cancellationReason: String,
        completedNotes: String,
        completedAt: Long?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("""
        UPDATE visit_requests
        SET requestedDate = :newDate,
            requestedTime = :newTime,
            status = 'PENDING',
            rescheduledFromVisitId = COALESCE(:rescheduledFromVisitId, rescheduledFromVisitId),
            updatedAt = :updatedAt
        WHERE id = :requestId
    """)
    suspend fun rescheduleVisitSlot(
        requestId: Long,
        newDate: String,
        newTime: String,
        rescheduledFromVisitId: Long? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM visit_requests WHERE id = :requestId")
    suspend fun deleteVisitRequest(requestId: Long)

    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun getAllConversations(): Flow<List<Conversation>>

    @Query("SELECT c.* FROM conversations c INNER JOIN conversation_participants cp ON c.id = cp.conversationId WHERE cp.userId = :userId ORDER BY c.updatedAt DESC")
    fun getConversationsForUser(userId: Long): Flow<List<Conversation>>

    @Query("SELECT * FROM conversations WHERE propertyId = :propertyId LIMIT 1")
    suspend fun getConversationForProperty(propertyId: Long): Conversation?

    @Query("""
        SELECT c.* FROM conversations c
        INNER JOIN conversation_participants cp1 ON c.id = cp1.conversationId AND cp1.userId = :userId1
        INNER JOIN conversation_participants cp2 ON c.id = cp2.conversationId AND cp2.userId = :userId2
        WHERE c.propertyId = :propertyId
        LIMIT 1
    """)
    suspend fun getConversationBetweenUsersForProperty(propertyId: Long, userId1: Long, userId2: Long): Conversation?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: Conversation): Long

    @Query("DELETE FROM conversations WHERE id = :conversationId")
    suspend fun deleteConversation(conversationId: Long)

    @Query("UPDATE conversations SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateConversationTimestamp(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParticipant(participant: ConversationParticipant)

    @Query("SELECT * FROM conversation_participants WHERE conversationId = :conversationId")
    suspend fun getParticipants(conversationId: Long): List<ConversationParticipant>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun getMessagesForConversation(conversationId: Long): Flow<List<Message>>

    @Query("SELECT * FROM messages ORDER BY createdAt DESC")
    fun getAllMessages(): Flow<List<Message>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLastMessageForConversation(conversationId: Long): Message?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: Message): Long

    @Query("UPDATE messages SET isRead = 1 WHERE conversationId = :conversationId AND senderId != :currentUserId")
    suspend fun markMessagesAsRead(conversationId: Long, currentUserId: Long)

    @Query("SELECT * FROM messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: Long): Message?

    @Query("UPDATE messages SET content = :newContent, isEdited = 1 WHERE id = :messageId")
    suspend fun updateMessageContent(messageId: Long, newContent: String)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: Long)

    @Query("SELECT COUNT(*) FROM messages WHERE conversationId = :conversationId AND senderId != :userId AND isRead = 0")
    suspend fun getUnreadCountForConversation(conversationId: Long, userId: Long): Int

    @Query("SELECT * FROM notifications WHERE userId = :userId ORDER BY createdAt DESC")
    fun getNotificationsForUser(userId: Long): Flow<List<Notification>>

    @Query("SELECT COUNT(*) FROM notifications WHERE userId = :userId AND isRead = 0")
    fun getUnreadNotificationCount(userId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: Notification): Long

    @Query("SELECT * FROM notifications WHERE id = :id LIMIT 1")
    suspend fun getNotificationById(id: Long): Notification?

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationAsRead(id: Long)

    @Query("UPDATE notifications SET isRead = 1 WHERE userId = :userId")
    suspend fun markAllNotificationsAsRead(userId: Long)

    @Query("SELECT * FROM reports ORDER BY createdAt DESC")
    fun getAllReports(): Flow<List<Report>>

    @Query("SELECT * FROM reports WHERE id = :id LIMIT 1")
    suspend fun getReportById(id: Long): Report?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: Report): Long

    @Query("UPDATE reports SET serverId = :serverId, syncStatus = :syncStatus, lastSyncedAt = :lastSyncedAt WHERE id = :id")
    suspend fun updateReportSyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?)

    @Query("UPDATE reports SET status = :status, resolvedBy = :adminId WHERE id = :reportId")
    suspend fun updateReportStatus(reportId: Long, status: ReportStatus, adminId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPropertyView(view: PropertyView)

    @Query("SELECT * FROM property_inquiries WHERE userId = :userId ORDER BY createdAt DESC")
    fun getInquiriesByUser(userId: Long): Flow<List<com.example.data.model.PropertyInquiry>>

    @Query("SELECT pi.* FROM property_inquiries pi INNER JOIN properties p ON pi.propertyId = p.id WHERE p.ownerId = :ownerId ORDER BY pi.createdAt DESC")
    fun getInquiriesForOwner(ownerId: Long): Flow<List<com.example.data.model.PropertyInquiry>>

    @Query("SELECT pi.* FROM property_inquiries pi INNER JOIN properties p ON pi.propertyId = p.id WHERE p.managedByAgentId = :agentId ORDER BY pi.createdAt DESC")
    fun getInquiriesForAgent(agentId: Long): Flow<List<com.example.data.model.PropertyInquiry>>

    @Query("SELECT * FROM property_inquiries ORDER BY createdAt DESC")
    fun getAllInquiries(): Flow<List<com.example.data.model.PropertyInquiry>>

    @Query("SELECT * FROM property_inquiries WHERE id = :id LIMIT 1")
    suspend fun getInquiryById(id: Long): com.example.data.model.PropertyInquiry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInquiry(inquiry: com.example.data.model.PropertyInquiry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInquiries(inquiries: List<com.example.data.model.PropertyInquiry>)

    @Query("UPDATE property_inquiries SET status = :status, processedByUserId = :processedBy, rejectionReason = :reason, updatedAt = :updatedAt WHERE id = :inquiryId")
    suspend fun updateInquiryStatus(inquiryId: Long, status: com.example.data.model.InquiryStatus, processedBy: Long?, reason: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM property_inquiries WHERE id = :inquiryId")
    suspend fun deleteInquiry(inquiryId: Long)

    @Query("SELECT * FROM property_alerts WHERE userId = :userId ORDER BY createdAt DESC")
    fun getAlertsForUser(userId: Long): Flow<List<com.example.data.model.PropertyAlert>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: com.example.data.model.PropertyAlert): Long

    @Query("DELETE FROM property_alerts WHERE id = :alertId")
    suspend fun deleteAlert(alertId: Long)

    @Query("UPDATE property_alerts SET isActive = :isActive WHERE id = :alertId")
    suspend fun updateAlertActiveState(alertId: Long, isActive: Boolean)

    @Query("SELECT * FROM property_contracts WHERE ownerId = :ownerId ORDER BY createdAt DESC")
    fun getContractsForOwner(ownerId: Long): Flow<List<com.example.data.model.PropertyContract>>

    @Query("""
        SELECT pc.* FROM property_contracts pc
        INNER JOIN properties p ON pc.propertyId = p.id
        WHERE pc.agentId = :agentId OR p.managedByAgentId = :agentId
        ORDER BY pc.createdAt DESC
    """)
    fun getContractsForAgent(agentId: Long): Flow<List<com.example.data.model.PropertyContract>>

    @Query("""
        SELECT * FROM property_contracts
        WHERE clientUserId = :userId OR (LOWER(TRIM(clientEmail)) = LOWER(TRIM(:email)) AND :email != '')
        ORDER BY createdAt DESC
    """)
    fun getContractsForClient(userId: Long, email: String): Flow<List<com.example.data.model.PropertyContract>>

    @Query("SELECT * FROM property_contracts ORDER BY createdAt DESC")
    fun getAllContracts(): Flow<List<com.example.data.model.PropertyContract>>

    @Query("SELECT * FROM property_contracts WHERE id = :contractId LIMIT 1")
    suspend fun getContractById(contractId: Long): com.example.data.model.PropertyContract?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContract(contract: com.example.data.model.PropertyContract): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContracts(contracts: List<com.example.data.model.PropertyContract>)

    @Query("UPDATE property_contracts SET status = :status WHERE id = :contractId")
    suspend fun updateContractStatus(contractId: Long, status: com.example.data.model.ContractStatus)

    @Query("UPDATE property_contracts SET status = :status, completedAt = :completedAt, cancellationReason = :reason WHERE id = :contractId")
    suspend fun updateContractStatusWithMetadata(
        contractId: Long,
        status: com.example.data.model.ContractStatus,
        completedAt: Long?,
        reason: String
    )

    @Query("UPDATE property_contracts SET clientUserId = :clientUserId, clientConfirmedAt = :confirmedAt WHERE id = :contractId")
    suspend fun markContractConfirmedByClient(contractId: Long, clientUserId: Long, confirmedAt: Long)

    @Query("UPDATE property_contracts SET status = :newStatus WHERE propertyId = :propertyId AND contractType = :contractType AND status = 'ACTIVE'")
    suspend fun updateContractsStatusForProperty(
        propertyId: Long,
        contractType: com.example.data.model.TransactionType,
        newStatus: com.example.data.model.ContractStatus
    )

    @Query("SELECT * FROM property_change_logs WHERE propertyId = :propertyId ORDER BY timestamp DESC")
    fun getChangeLogsForProperty(propertyId: Long): Flow<List<com.example.data.model.PropertyChangeLog>>

    @Query("SELECT * FROM property_change_logs WHERE propertyId = :propertyId ORDER BY timestamp DESC")
    suspend fun getChangeLogsForPropertySync(propertyId: Long): List<com.example.data.model.PropertyChangeLog>

    @Query("SELECT * FROM property_change_logs ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentChangeLogs(limit: Int = 100): Flow<List<com.example.data.model.PropertyChangeLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChangeLog(log: com.example.data.model.PropertyChangeLog): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChangeLogs(logs: List<com.example.data.model.PropertyChangeLog>)

    @Query("SELECT * FROM madagascar_locations ORDER BY province ASC, region ASC, city ASC")
    fun getAllLocations(): Flow<List<com.example.data.model.MadagascarLocation>>

    @Query("SELECT * FROM madagascar_locations WHERE LOWER(TRIM(city)) = LOWER(TRIM(:city)) AND LOWER(TRIM(region)) = LOWER(TRIM(:region)) LIMIT 1")
    suspend fun findLocationByCityAndRegion(city: String, region: String): com.example.data.model.MadagascarLocation?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocation(location: com.example.data.model.MadagascarLocation): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocations(locations: List<com.example.data.model.MadagascarLocation>)

    @androidx.room.Update
    suspend fun updateLocation(location: com.example.data.model.MadagascarLocation)

    @Query("UPDATE madagascar_locations SET isEnabled = :isEnabled WHERE id = :locationId")
    suspend fun updateLocationStatus(locationId: Long, isEnabled: Boolean)

    @Query("DELETE FROM madagascar_locations WHERE id = :locationId")
    suspend fun deleteLocation(locationId: Long)

    @Query("SELECT * FROM property_inquiries WHERE serverId = :serverId LIMIT 1")
    suspend fun getInquiryByServerIdSync(serverId: Long): com.example.data.model.PropertyInquiry?

    @Query("SELECT * FROM property_inquiries WHERE clientMutationUuid = :uuid LIMIT 1")
    suspend fun getInquiryByMutationUuidSync(uuid: String): com.example.data.model.PropertyInquiry?

    @Query("SELECT * FROM property_inquiries WHERE syncStatus LIKE 'PENDING%' ORDER BY updatedAt ASC")
    suspend fun getPendingSyncInquiries(): List<com.example.data.model.PropertyInquiry>

    @Query("UPDATE property_inquiries SET serverId = :serverId, syncStatus = :syncStatus, lastSyncedAt = :lastSyncedAt WHERE id = :id")
    suspend fun updateInquirySyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?)

    @Query("SELECT * FROM visit_requests WHERE serverId = :serverId LIMIT 1")
    suspend fun getVisitByServerIdSync(serverId: Long): VisitRequest?

    @Query("SELECT * FROM visit_requests WHERE clientMutationUuid = :uuid LIMIT 1")
    suspend fun getVisitByMutationUuidSync(uuid: String): VisitRequest?

    @Query("SELECT * FROM visit_requests WHERE syncStatus LIKE 'PENDING%' ORDER BY updatedAt ASC")
    suspend fun getPendingSyncVisits(): List<VisitRequest>

    @Query("UPDATE visit_requests SET serverId = :serverId, syncStatus = :syncStatus, lastSyncedAt = :lastSyncedAt WHERE id = :id")
    suspend fun updateVisitSyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?)

    @Query("""
        UPDATE visit_requests
        SET serverId = :serverId,
            rescheduledFromVisitId = COALESCE(:rescheduledFromVisitId, rescheduledFromVisitId),
            syncStatus = :syncStatus,
            lastSyncedAt = :lastSyncedAt
        WHERE id = :id
    """)
    suspend fun updateVisitRescheduledSyncState(
        id: Long,
        serverId: Long?,
        rescheduledFromVisitId: Long?,
        syncStatus: String,
        lastSyncedAt: Long?
    )

    @Query("SELECT * FROM property_contracts WHERE serverId = :serverId LIMIT 1")
    suspend fun getContractByServerIdSync(serverId: Long): com.example.data.model.PropertyContract?

    @Query("SELECT * FROM property_contracts WHERE contractReference = :ref LIMIT 1")
    suspend fun getContractByReferenceSync(ref: String): com.example.data.model.PropertyContract?

    @Query("SELECT * FROM property_contracts WHERE syncStatus LIKE 'PENDING%' ORDER BY createdAt ASC")
    suspend fun getPendingSyncContracts(): List<com.example.data.model.PropertyContract>

    @Query("SELECT * FROM rent_schedules WHERE serverId = :serverId LIMIT 1")
    suspend fun getRentScheduleByServerIdSync(serverId: Long): com.example.data.model.RentSchedule?

    @Query("SELECT * FROM rent_schedules WHERE contractId = :contractId AND installmentNumber = :installmentNumber LIMIT 1")
    suspend fun getRentScheduleByContractAndInstallmentSync(contractId: Long, installmentNumber: Int): com.example.data.model.RentSchedule?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRentScheduleSync(schedule: com.example.data.model.RentSchedule): Long

    @Query("SELECT * FROM payment_transactions WHERE serverId = :serverId LIMIT 1")
    suspend fun getPaymentTransactionByServerIdSync(serverId: Long): com.example.data.model.PaymentTransaction?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentTransactionSync(transaction: com.example.data.model.PaymentTransaction): Long

    @Query("SELECT * FROM payment_receipts WHERE serverId = :serverId OR receiptNumber = :receiptNumber LIMIT 1")
    suspend fun getPaymentReceiptByServerIdOrNumberSync(serverId: Long, receiptNumber: String): com.example.data.model.PaymentReceipt?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentReceiptSync(receipt: com.example.data.model.PaymentReceipt): Long

    @Query("SELECT * FROM commission_records WHERE serverId = :serverId LIMIT 1")
    suspend fun getCommissionByServerIdSync(serverId: Long): com.example.data.model.CommissionRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommissionRecordSync(record: com.example.data.model.CommissionRecord): Long

    @Query("SELECT * FROM notifications WHERE serverId = :serverId LIMIT 1")
    suspend fun getNotificationByServerIdSync(serverId: Long): Notification?

    @Query("SELECT * FROM messages WHERE serverId = :serverId LIMIT 1")
    suspend fun getMessageByServerIdSync(serverId: Long): Message?

    @Query("SELECT * FROM messages WHERE syncStatus LIKE 'PENDING%' ORDER BY createdAt ASC")
    suspend fun getPendingSyncMessages(): List<Message>

    @Query("UPDATE messages SET serverId = :serverId, syncStatus = :syncStatus, lastSyncedAt = :lastSyncedAt WHERE id = :id")
    suspend fun updateMessageSyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?)

    @Query("""
        SELECT COUNT(*) FROM property_inquiries
        WHERE userId = :userId
          AND propertyId = :propertyId
          AND inquiryType = :inquiryType
          AND status IN ('PENDING', 'ACCEPTED')
    """)
    suspend fun countActiveInquiriesForProperty(
        userId: Long,
        propertyId: Long,
        inquiryType: com.example.data.model.InquiryType
    ): Int

    @Query("UPDATE property_contracts SET serverId = :serverId, syncStatus = :syncStatus, lastSyncedAt = :lastSyncedAt WHERE id = :id")
    suspend fun updateContractSyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?)

    @Query("UPDATE property_contracts SET contractReference = :contractReference, serverId = :serverId, syncStatus = :syncStatus, lastSyncedAt = :lastSyncedAt WHERE id = :id")
    suspend fun updateContractServerReferenceAndSyncState(
        id: Long,
        contractReference: String,
        serverId: Long?,
        syncStatus: String,
        lastSyncedAt: Long?
    )

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationByIdSync(id: Long): Conversation?

    @Query("SELECT * FROM conversations WHERE serverId = :serverId LIMIT 1")
    suspend fun getConversationByServerIdSync(serverId: Long): Conversation?

    @Query("UPDATE conversations SET serverId = :serverId, syncStatus = :syncStatus, lastSyncedAt = :lastSyncedAt WHERE id = :id")
    suspend fun updateConversationSyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?)
}
