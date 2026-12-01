package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.util.CurrencyFormatter

// =========================================================================
// 1. HISTORIQUE IMMUABLE DES CONTRATS
// =========================================================================

@Entity(
    tableName = "contract_events",
    indices = [
        Index(value = ["contractId"]),
        Index(value = ["propertyId"]),
        Index(value = ["timestamp"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = PropertyContract::class,
            parentColumns = ["id"],
            childColumns = ["contractId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ContractEvent(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val contractId: Long,
    val propertyId: Long,
    val actorUserId: Long,
    val actorName: String,
    val actorRole: String,
    val eventType: String, // CREATED, STATUS_CHANGED, CLIENT_CONFIRMED, SCHEDULE_GENERATED
    val previousStatus: String = "",
    val newStatus: String = "",
    val description: String,
    val timestamp: Long = System.currentTimeMillis()
)

// =========================================================================
// 2. PAIEMENTS, LOYERS & QUITTANCES EN ARIARY (MGA)
// =========================================================================

enum class PaymentMethod(val label: String) {
    MVOLA("MVola (Telma)"),
    ORANGE_MONEY("Orange Money"),
    AIRTEL_MONEY("Airtel Money"),
    BANK_TRANSFER("Virement bancaire"),
    CASH("Espèces (contre reçu)")
}

enum class RentScheduleStatus(val label: String) {
    UPCOMING("À venir"),
    DUE("À payer"),
    LATE("En retard"),
    PENDING_CONFIRMATION("Validation en attente"),
    PAID("Payé"),
    WAIVED("Annulé / Clôturé")
}

enum class PaymentTransactionStatus(val label: String) {
    PENDING_CONFIRMATION("En attente de confirmation"),
    CONFIRMED("Confirmé"),
    REJECTED("Rejeté")
}

@Entity(
    tableName = "rent_schedules",
    indices = [
        Index(value = ["contractId"]),
        Index(value = ["propertyId"]),
        Index(value = ["payerUserId"]),
        Index(value = ["ownerId"]),
        Index(value = ["agentId"]),
        Index(value = ["status"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = PropertyContract::class,
            parentColumns = ["id"],
            childColumns = ["contractId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class RentSchedule(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val contractId: Long,
    val propertyId: Long,
    val payerUserId: Long? = null,
    val payerEmail: String = "",
    val ownerId: Long,
    val agentId: Long? = null,
    val installmentNumber: Int,
    val periodLabel: String, // ex: "Loyer Décembre 2026" ou "Acompte / Solde Vente"
    val dueDateMillis: Long,
    val dueDateLabel: String,
    val amountMga: Double,
    val status: RentScheduleStatus = RentScheduleStatus.DUE,
    val paidAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val formattedAmount: String
        get() = CurrencyFormatter.formatAriary(amountMga)
}

@Entity(
    tableName = "payment_transactions",
    indices = [
        Index(value = ["scheduleId"]),
        Index(value = ["contractId"]),
        Index(value = ["propertyId"]),
        Index(value = ["payerUserId"]),
        Index(value = ["beneficiaryUserId"]),
        Index(value = ["status"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = RentSchedule::class,
            parentColumns = ["id"],
            childColumns = ["scheduleId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PaymentTransaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val scheduleId: Long,
    val contractId: Long,
    val propertyId: Long,
    val payerUserId: Long,
    val beneficiaryUserId: Long,
    val amountMga: Double,
    val paymentMethod: PaymentMethod = PaymentMethod.MVOLA,
    val referenceCode: String,
    val note: String = "",
    val status: PaymentTransactionStatus = PaymentTransactionStatus.PENDING_CONFIRMATION,
    val submittedAt: Long = System.currentTimeMillis(),
    val confirmedByUserId: Long? = null,
    val confirmedAt: Long? = null,
    val rejectionReason: String = ""
) {
    val formattedAmount: String
        get() = CurrencyFormatter.formatAriary(amountMga)
}

@Entity(
    tableName = "payment_receipts",
    indices = [
        Index(value = ["receiptNumber"], unique = true),
        Index(value = ["transactionId"]),
        Index(value = ["contractId"]),
        Index(value = ["payerUserId"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = PaymentTransaction::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.RESTRICT
        )
    ]
)
data class PaymentReceipt(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val receiptNumber: String, // ex: "QUITT-MDG-2026-0001"
    val transactionId: Long,
    val scheduleId: Long,
    val contractId: Long,
    val propertyId: Long,
    val payerUserId: Long,
    val payerName: String,
    val beneficiaryName: String,
    val propertyTitle: String,
    val periodLabel: String,
    val amountMga: Double,
    val paymentMethod: PaymentMethod,
    val referenceCode: String,
    val issuedAt: Long = System.currentTimeMillis()
) {
    val formattedAmount: String
        get() = CurrencyFormatter.formatAriary(amountMga)
}

@Entity(
    tableName = "financial_audit_logs",
    indices = [
        Index(value = ["contractId"]),
        Index(value = ["transactionId"]),
        Index(value = ["timestamp"])
    ]
)
data class FinancialAuditLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val contractId: Long,
    val scheduleId: Long? = null,
    val transactionId: Long? = null,
    val actorUserId: Long,
    val actorRole: String,
    val action: String, // SCHEDULE_CREATED, PAYMENT_SUBMITTED, PAYMENT_CONFIRMED, PAYMENT_REJECTED, RECEIPT_ISSUED
    val details: String,
    val amountMga: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)

data class RentScheduleWithContext(
    val schedule: RentSchedule,
    val contract: PropertyContract,
    val propertyTitle: String,
    val latestTransaction: PaymentTransaction?,
    val receipt: PaymentReceipt?
)

// =========================================================================
// 6. VÉRIFICATION DES IDENTITÉS (KYC PRIVÉ TOUS RÔLES)
// =========================================================================

enum class IdentityDocType(val label: String) {
    CIN("Carte d'Identité Nationale (CIN)"),
    PASSPORT("Passeport"),
    PRO_CARD("Carte professionnelle / Mandat"),
    NIF_STAT("Attestation NIF / STAT")
}

enum class IdentityVerificationStatus(val label: String) {
    PENDING("En cours d'examen"),
    APPROVED("Vérifiée"),
    REJECTED("Refusée")
}

@Entity(
    tableName = "identity_documents",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["status"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class IdentityDocument(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val userId: Long,
    val userRole: String,
    val documentType: IdentityDocType = IdentityDocType.CIN,
    val documentNumber: String,
    val professionalReference: String = "",
    val originalFileName: String,
    val storedFilePath: String, // Chemin strictement confiné dans filesDir/private_identity_docs
    val mimeType: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val status: IdentityVerificationStatus = IdentityVerificationStatus.PENDING,
    val reviewNotes: String = "",
    val reviewedByAdminId: Long? = null,
    val reviewedAt: Long? = null,
    val submittedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "identity_review_logs",
    indices = [
        Index(value = ["targetUserId"]),
        Index(value = ["documentId"]),
        Index(value = ["timestamp"])
    ]
)
data class IdentityReviewLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val documentId: Long,
    val targetUserId: Long,
    val actorUserId: Long,
    val actorRole: String,
    val action: String, // SUBMITTED, APPROVED, REJECTED
    val previousStatus: String,
    val newStatus: String,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

// =========================================================================
// 7. GESTION DES COMMISSIONS EN ARIARY (MGA)
// =========================================================================

enum class CommissionStatus(val label: String) {
    CALCULATED("Calculée"),
    VALIDATED("Validée"),
    PAID("Versée"),
    CANCELLED("Annulée")
}

@Entity(tableName = "commission_config")
data class CommissionConfig(
    @PrimaryKey
    val id: Long = 1L,
    val saleRatePercent: Double = 5.0,
    val rentRatePercent: Double = 10.0,
    val agentSharePercent: Double = 70.0,
    val platformSharePercent: Double = 30.0,
    val updatedByAdminId: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "commission_records",
    indices = [
        Index(value = ["contractId"]),
        Index(value = ["propertyId"]),
        Index(value = ["agentId"]),
        Index(value = ["status"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = PropertyContract::class,
            parentColumns = ["id"],
            childColumns = ["contractId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CommissionRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val contractId: Long,
    val propertyId: Long,
    val paymentTransactionId: Long? = null,
    val agentId: Long,
    val ownerId: Long,
    val transactionType: TransactionType,
    val baseAmountMga: Double,
    val ratePercent: Double,
    val totalCommissionMga: Double,
    val agentAmountMga: Double,
    val platformAmountMga: Double,
    val status: CommissionStatus = CommissionStatus.CALCULATED,
    val payoutReference: String = "",
    val validatedByAdminId: Long? = null,
    val validatedAt: Long? = null,
    val paidByAdminId: Long? = null,
    val paidAt: Long? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val formattedTotalMga: String
        get() = CurrencyFormatter.formatAriary(totalCommissionMga)
    val formattedAgentMga: String
        get() = CurrencyFormatter.formatAriary(agentAmountMga)
    val formattedPlatformMga: String
        get() = CurrencyFormatter.formatAriary(platformAmountMga)
}

data class CommissionWithDetails(
    val commission: CommissionRecord,
    val propertyTitle: String,
    val contractReference: String,
    val agentName: String,
    val ownerName: String
)
