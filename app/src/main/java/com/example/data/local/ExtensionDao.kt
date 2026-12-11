package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.CommissionConfig
import com.example.data.model.CommissionRecord
import com.example.data.model.CommissionStatus
import com.example.data.model.ContractEvent
import com.example.data.model.FinancialAuditLog
import com.example.data.model.IdentityDocument
import com.example.data.model.IdentityReviewLog
import com.example.data.model.IdentityVerificationStatus
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PaymentTransactionStatus
import com.example.data.model.RentSchedule
import com.example.data.model.RentScheduleStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ExtensionDao {

    @Query("SELECT * FROM contract_events WHERE contractId = :contractId ORDER BY timestamp DESC")
    fun getEventsForContract(contractId: Long): Flow<List<ContractEvent>>

    @Query("SELECT * FROM contract_events WHERE contractId = :contractId ORDER BY timestamp DESC")
    suspend fun getEventsForContractSync(contractId: Long): List<ContractEvent>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertContractEvent(event: ContractEvent): Long

    @Query("SELECT * FROM rent_schedules ORDER BY dueDateMillis ASC, installmentNumber ASC")
    fun getAllRentSchedules(): Flow<List<RentSchedule>>

    @Query("SELECT * FROM rent_schedules WHERE contractId = :contractId ORDER BY installmentNumber ASC")
    fun getRentSchedulesForContract(contractId: Long): Flow<List<RentSchedule>>

    @Query("SELECT * FROM rent_schedules WHERE contractId = :contractId ORDER BY installmentNumber ASC")
    suspend fun getRentSchedulesForContractSync(contractId: Long): List<RentSchedule>

    @Query("""
        SELECT * FROM rent_schedules
        WHERE payerUserId = :userId OR (LOWER(TRIM(payerEmail)) = LOWER(TRIM(:email)) AND :email != '')
        ORDER BY dueDateMillis ASC, installmentNumber ASC
    """)
    fun getRentSchedulesForClient(userId: Long, email: String): Flow<List<RentSchedule>>

    @Query("SELECT * FROM rent_schedules WHERE ownerId = :ownerId ORDER BY dueDateMillis ASC, installmentNumber ASC")
    fun getRentSchedulesForOwner(ownerId: Long): Flow<List<RentSchedule>>

    @Query("""
        SELECT rs.* FROM rent_schedules rs
        INNER JOIN properties p ON rs.propertyId = p.id
        WHERE rs.agentId = :agentId OR p.managedByAgentId = :agentId
        ORDER BY rs.dueDateMillis ASC, rs.installmentNumber ASC
    """)
    fun getRentSchedulesForAgent(agentId: Long): Flow<List<RentSchedule>>

    @Query("SELECT * FROM rent_schedules WHERE id = :scheduleId LIMIT 1")
    suspend fun getRentScheduleById(scheduleId: Long): RentSchedule?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRentSchedules(schedules: List<RentSchedule>): List<Long>

    @Query("UPDATE rent_schedules SET status = :status, paidAt = :paidAt WHERE id = :scheduleId")
    suspend fun updateRentScheduleStatus(scheduleId: Long, status: RentScheduleStatus, paidAt: Long? = null)

    @Query("UPDATE rent_schedules SET serverId = :serverId, syncStatus = :syncStatus, lastSyncedAt = :lastSyncedAt WHERE id = :id")
    suspend fun updateRentScheduleSyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?)

    @Query("UPDATE rent_schedules SET status = 'WAIVED' WHERE contractId = :contractId AND status IN ('UPCOMING', 'DUE', 'LATE')")
    suspend fun waiveUnpaidSchedulesForContract(contractId: Long)

    @Query("SELECT * FROM payment_transactions ORDER BY submittedAt DESC")
    fun getAllPaymentTransactions(): Flow<List<PaymentTransaction>>

    @Query("""
        SELECT pt.* FROM payment_transactions pt
        INNER JOIN property_contracts pc ON pt.contractId = pc.id
        INNER JOIN properties p ON pt.propertyId = p.id
        WHERE pc.ownerId = :ownerId OR p.ownerId = :ownerId
        ORDER BY pt.submittedAt DESC
    """)
    fun getPaymentTransactionsForOwner(ownerId: Long): Flow<List<PaymentTransaction>>

    @Query("""
        SELECT pt.* FROM payment_transactions pt
        INNER JOIN property_contracts pc ON pt.contractId = pc.id
        INNER JOIN properties p ON pt.propertyId = p.id
        WHERE pc.agentId = :agentId OR p.managedByAgentId = :agentId
        ORDER BY pt.submittedAt DESC
    """)
    fun getPaymentTransactionsForAgent(agentId: Long): Flow<List<PaymentTransaction>>

    @Query("SELECT * FROM payment_transactions WHERE payerUserId = :userId ORDER BY submittedAt DESC")
    fun getPaymentTransactionsForClient(userId: Long): Flow<List<PaymentTransaction>>

    @Query("SELECT * FROM payment_transactions WHERE contractId = :contractId ORDER BY submittedAt DESC")
    fun getTransactionsForContract(contractId: Long): Flow<List<PaymentTransaction>>

    @Query("SELECT * FROM payment_transactions WHERE id = :transactionId LIMIT 1")
    suspend fun getPaymentTransactionById(transactionId: Long): PaymentTransaction?

    @Query("SELECT * FROM payment_transactions WHERE clientMutationUuid = :uuid LIMIT 1")
    suspend fun getPaymentTransactionByMutationUuidSync(uuid: String): PaymentTransaction?

    @Query("SELECT * FROM payment_transactions WHERE syncStatus LIKE 'PENDING%' ORDER BY submittedAt ASC")
    suspend fun getPendingSyncPaymentTransactions(): List<PaymentTransaction>

    @Query("""
        SELECT COUNT(*) FROM payment_transactions
        WHERE scheduleId = :scheduleId AND status = 'PENDING_CONFIRMATION'
    """)
    suspend fun countPendingTransactionsForSchedule(scheduleId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPaymentTransaction(transaction: PaymentTransaction): Long

    @Query("""
        UPDATE payment_transactions
        SET status = :status,
            confirmedByUserId = :actorUserId,
            confirmedAt = :confirmedAt,
            rejectionReason = :rejectionReason
        WHERE id = :transactionId
    """)
    suspend fun updatePaymentTransactionDecision(
        transactionId: Long,
        status: PaymentTransactionStatus,
        actorUserId: Long,
        confirmedAt: Long,
        rejectionReason: String = ""
    )

    @Query("UPDATE payment_transactions SET serverId = :serverId, syncStatus = :syncStatus, lastSyncedAt = :lastSyncedAt WHERE id = :id")
    suspend fun updatePaymentTransactionSyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?)

    @Query("SELECT * FROM payment_receipts ORDER BY issuedAt DESC")
    fun getAllPaymentReceipts(): Flow<List<PaymentReceipt>>

    @Query("SELECT * FROM payment_receipts WHERE payerUserId = :userId ORDER BY issuedAt DESC")
    fun getPaymentReceiptsForUser(userId: Long): Flow<List<PaymentReceipt>>

    @Query("""
        SELECT pr.* FROM payment_receipts pr
        INNER JOIN property_contracts pc ON pr.contractId = pc.id
        INNER JOIN properties p ON pr.propertyId = p.id
        WHERE pc.ownerId = :ownerId OR p.ownerId = :ownerId
        ORDER BY pr.issuedAt DESC
    """)
    fun getPaymentReceiptsForOwner(ownerId: Long): Flow<List<PaymentReceipt>>

    @Query("""
        SELECT pr.* FROM payment_receipts pr
        INNER JOIN property_contracts pc ON pr.contractId = pc.id
        INNER JOIN properties p ON pr.propertyId = p.id
        WHERE pc.agentId = :agentId OR p.managedByAgentId = :agentId
        ORDER BY pr.issuedAt DESC
    """)
    fun getPaymentReceiptsForAgent(agentId: Long): Flow<List<PaymentReceipt>>

    @Query("SELECT * FROM payment_receipts WHERE transactionId = :transactionId LIMIT 1")
    suspend fun getReceiptByTransactionId(transactionId: Long): PaymentReceipt?

    @Query("SELECT COUNT(*) FROM payment_receipts")
    suspend fun countReceiptsSync(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPaymentReceipt(receipt: PaymentReceipt): Long

    @Query("SELECT * FROM financial_audit_logs ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentFinancialAuditLogs(limit: Int = 200): Flow<List<FinancialAuditLog>>

    @Query("""
        SELECT fal.* FROM financial_audit_logs fal
        INNER JOIN property_contracts pc ON fal.contractId = pc.id
        WHERE pc.ownerId = :ownerId
        ORDER BY fal.timestamp DESC LIMIT :limit
    """)
    fun getFinancialAuditLogsForOwner(ownerId: Long, limit: Int = 200): Flow<List<FinancialAuditLog>>

    @Query("""
        SELECT fal.* FROM financial_audit_logs fal
        INNER JOIN property_contracts pc ON fal.contractId = pc.id
        INNER JOIN properties p ON pc.propertyId = p.id
        WHERE pc.agentId = :agentId OR p.managedByAgentId = :agentId
        ORDER BY fal.timestamp DESC LIMIT :limit
    """)
    fun getFinancialAuditLogsForAgent(agentId: Long, limit: Int = 200): Flow<List<FinancialAuditLog>>

    @Query("SELECT * FROM financial_audit_logs WHERE contractId = :contractId ORDER BY timestamp DESC")
    fun getFinancialAuditLogsForContract(contractId: Long): Flow<List<FinancialAuditLog>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFinancialAuditLog(log: FinancialAuditLog): Long

    @Query("SELECT * FROM identity_documents WHERE userId = :userId ORDER BY submittedAt DESC")
    fun getIdentityDocumentsForUser(userId: Long): Flow<List<IdentityDocument>>

    @Query("SELECT * FROM identity_documents WHERE userId = :userId ORDER BY submittedAt DESC")
    suspend fun getIdentityDocumentsForUserSync(userId: Long): List<IdentityDocument>

    @Query("SELECT * FROM identity_documents ORDER BY submittedAt DESC")
    fun getAllIdentityDocuments(): Flow<List<IdentityDocument>>

    @Query("SELECT * FROM identity_documents WHERE id = :docId LIMIT 1")
    suspend fun getIdentityDocumentById(docId: Long): IdentityDocument?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIdentityDocument(doc: IdentityDocument): Long

    @Query("""
        UPDATE identity_documents
        SET status = :status,
            reviewNotes = :notes,
            reviewedByAdminId = :adminId,
            reviewedAt = :reviewedAt
        WHERE id = :docId
    """)
    suspend fun updateIdentityDocumentReview(
        docId: Long,
        status: IdentityVerificationStatus,
        notes: String,
        adminId: Long,
        reviewedAt: Long
    )

    @Query("SELECT * FROM identity_review_logs WHERE targetUserId = :userId ORDER BY timestamp DESC")
    fun getIdentityReviewLogsForUser(userId: Long): Flow<List<IdentityReviewLog>>

    @Query("SELECT * FROM identity_review_logs ORDER BY timestamp DESC LIMIT :limit")
    fun getAllIdentityReviewLogs(limit: Int = 200): Flow<List<IdentityReviewLog>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertIdentityReviewLog(log: IdentityReviewLog): Long

    @Query("SELECT * FROM commission_config WHERE id = 1 LIMIT 1")
    fun getCommissionConfig(): Flow<CommissionConfig?>

    @Query("SELECT * FROM commission_config WHERE id = 1 LIMIT 1")
    suspend fun getCommissionConfigSync(): CommissionConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommissionConfig(config: CommissionConfig)

    @Query("SELECT * FROM commission_records ORDER BY createdAt DESC")
    fun getAllCommissions(): Flow<List<CommissionRecord>>

    @Query("SELECT * FROM commission_records WHERE agentId = :agentId ORDER BY createdAt DESC")
    fun getCommissionsForAgent(agentId: Long): Flow<List<CommissionRecord>>

    @Query("SELECT * FROM commission_records WHERE ownerId = :ownerId ORDER BY createdAt DESC")
    fun getCommissionsForOwner(ownerId: Long): Flow<List<CommissionRecord>>

    @Query("SELECT * FROM commission_records WHERE id = :commissionId LIMIT 1")
    suspend fun getCommissionById(commissionId: Long): CommissionRecord?

    @Query("SELECT * FROM commission_records WHERE contractId = :contractId AND paymentTransactionId IS NULL LIMIT 1")
    suspend fun getBaseCommissionForContractSync(contractId: Long): CommissionRecord?

    @Query("SELECT * FROM commission_records WHERE paymentTransactionId = :transactionId LIMIT 1")
    suspend fun getCommissionForPaymentSync(transactionId: Long): CommissionRecord?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCommissionRecord(record: CommissionRecord): Long

    @Query("""
        UPDATE commission_records
        SET status = 'VALIDATED',
            validatedByAdminId = :adminId,
            validatedAt = :validatedAt,
            notes = :notes
        WHERE id = :commissionId
    """)
    suspend fun markCommissionValidated(
        commissionId: Long,
        adminId: Long,
        validatedAt: Long,
        notes: String
    )

    @Query("""
        UPDATE commission_records
        SET status = 'PAID',
            paidByAdminId = :adminId,
            paidAt = :paidAt,
            payoutReference = :payoutReference,
            notes = :notes
        WHERE id = :commissionId
    """)
    suspend fun markCommissionPaid(
        commissionId: Long,
        adminId: Long,
        paidAt: Long,
        payoutReference: String,
        notes: String
    )

    @Query("UPDATE commission_records SET status = 'CANCELLED', notes = :notes WHERE id = :commissionId")
    suspend fun markCommissionCancelled(commissionId: Long, notes: String)
}
