package com.madaimmo.backend.models.dto

import kotlinx.serialization.Serializable

@Serializable
data class ContractDto(
    val id: Long,
    val contractReference: String,
    val propertyId: Long,
    val sourceInquiryId: Long? = null,
    val ownerId: Long,
    val clientUserId: Long? = null,
    val agentId: Long? = null,
    val clientName: String,
    val clientEmail: String,
    val clientPhone: String = "",
    val contractType: String,
    val amountMga: Double,
    val depositAmountMga: Double = 0.0,
    val commissionRatePercent: Double = 0.0,
    val startDate: String,
    val endDate: String? = null,
    val specialTerms: String = "",
    val status: String,
    val clientConfirmedAtMillis: Long? = null,
    val completedAtMillis: Long? = null,
    val cancellationReason: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class CreateContractRequestDto(
    val propertyId: Long,
    val sourceInquiryId: Long? = null,
    val clientName: String,
    val clientEmail: String,
    val clientPhone: String = "",
    val contractType: String = "RENT",
    val amountMga: Double,
    val depositAmountMga: Double = 0.0,
    val startDate: String,
    val endDate: String? = null,
    val specialTerms: String = "",
    val activateImmediately: Boolean = true,
    val rentalMonthsCount: Int = 6
)

@Serializable
data class UpdateContractStatusRequestDto(
    val status: String,
    val reason: String = ""
)

@Serializable
data class ContractEventDto(
    val id: Long,
    val contractId: Long,
    val propertyId: Long,
    val actorUserId: Long? = null,
    val actorName: String,
    val actorRole: String,
    val eventType: String,
    val previousStatus: String = "",
    val newStatus: String = "",
    val description: String,
    val timestampMillis: Long
)

@Serializable
data class RentScheduleDto(
    val id: Long,
    val contractId: Long,
    val propertyId: Long,
    val payerUserId: Long? = null,
    val payerEmail: String = "",
    val ownerId: Long,
    val agentId: Long? = null,
    val installmentNumber: Int,
    val periodLabel: String,
    val dueDate: String,
    val amountMga: Double,
    val status: String,
    val paidAtMillis: Long? = null,
    val createdAtMillis: Long
)

@Serializable
data class PaymentTransactionDto(
    val id: Long,
    val scheduleId: Long? = null,
    val contractId: Long,
    val propertyId: Long,
    val payerUserId: Long,
    val beneficiaryUserId: Long,
    val amountMga: Double,
    val paymentMethod: String,
    val referenceCode: String,
    val note: String = "",
    val status: String,
    val submittedAtMillis: Long,
    val confirmedByUserId: Long? = null,
    val confirmedAtMillis: Long? = null,
    val rejectionReason: String = "",
    val clientMutationUuid: String? = null
)

@Serializable
data class SubmitPaymentRequestDto(
    val contractId: Long,
    val scheduleId: Long? = null,
    val amountMga: Double,
    val paymentMethod: String = "MVOLA",
    val referenceCode: String,
    val note: String = "",
    val clientMutationUuid: String? = null
)

@Serializable
data class RejectPaymentRequestDto(
    val reason: String
)

@Serializable
data class PaymentReceiptDto(
    val id: Long,
    val receiptNumber: String,
    val transactionId: Long,
    val scheduleId: Long? = null,
    val contractId: Long,
    val propertyId: Long,
    val payerUserId: Long,
    val payerName: String,
    val beneficiaryName: String,
    val propertyTitle: String,
    val periodLabel: String,
    val amountMga: Double,
    val paymentMethod: String,
    val referenceCode: String,
    val issuedAtMillis: Long
)

@Serializable
data class FinancialAuditLogDto(
    val id: Long,
    val contractId: Long,
    val scheduleId: Long? = null,
    val transactionId: Long? = null,
    val actorUserId: Long? = null,
    val actorRole: String,
    val action: String,
    val details: String,
    val amountMga: Double,
    val timestampMillis: Long
)

@Serializable
data class CommissionConfigDto(
    val id: Int = 1,
    val saleRatePercent: Double,
    val rentRatePercent: Double,
    val agentSharePercent: Double,
    val platformSharePercent: Double,
    val updatedByAdminId: Long? = null,
    val updatedAtMillis: Long
)

@Serializable
data class UpdateCommissionConfigRequestDto(
    val saleRatePercent: Double,
    val rentRatePercent: Double,
    val agentSharePercent: Double,
    val platformSharePercent: Double
)

@Serializable
data class CommissionRecordDto(
    val id: Long,
    val contractId: Long,
    val propertyId: Long,
    val paymentTransactionId: Long? = null,
    val agentId: Long? = null,
    val ownerId: Long,
    val transactionType: String,
    val baseAmountMga: Double,
    val ratePercent: Double,
    val totalCommissionMga: Double,
    val agentAmountMga: Double,
    val platformAmountMga: Double,
    val status: String,
    val payoutReference: String = "",
    val validatedByAdminId: Long? = null,
    val validatedAtMillis: Long? = null,
    val paidByAdminId: Long? = null,
    val paidAtMillis: Long? = null,
    val notes: String = "",
    val createdAtMillis: Long
)

@Serializable
data class ValidateCommissionRequestDto(
    val notes: String = ""
)

@Serializable
data class PayCommissionRequestDto(
    val payoutReference: String,
    val notes: String = ""
)
