package com.example.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorResponse(
    val status: Int = 500,
    val error: String = "ERROR",
    val message: String = "Erreur réseau ou serveur.",
    val path: String = "",
    val timestampMillis: Long = 0L
)

@Serializable
data class MessageResponseDto(
    val message: String
)

@Serializable
data class RegisterRequestDto(
    val firstName: String,
    val lastName: String,
    val email: String,
    val phone: String = "",
    val password: String,
    val role: String = "USER",
    val agencyId: Long? = null,
    val idCardNumber: String = "",
    val professionalLicense: String = "",
    val clientMutationUuid: String? = null
)

@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String
)

@Serializable
data class RefreshTokenRequestDto(
    val refreshToken: String
)

@Serializable
data class LogoutRequestDto(
    val refreshToken: String? = null,
    val fcmToken: String? = null,
    val deviceId: String? = null
)

@Serializable
data class PasswordResetRequestDto(
    val email: String
)

@Serializable
data class PasswordResetConfirmDto(
    val email: String,
    val code: String,
    val newPassword: String
)

@Serializable
data class ProfileUpdateRequestDto(
    val firstName: String,
    val lastName: String,
    val phone: String = "",
    val bio: String = "",
    val photoUrl: String? = null
)

@Serializable
data class AuthTokensDto(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresIn: Long
)

@Serializable
data class UserDto(
    val id: Long,
    val firstName: String,
    val lastName: String,
    val email: String,
    val phone: String = "",
    val role: String,
    val accountStatus: String,
    val photoUrl: String = "",
    val bio: String = "",
    val emailVerified: Boolean = false,
    val isSuspended: Boolean = false,
    val agencyId: Long? = null,
    val idCardNumber: String = "",
    val professionalLicense: String = "",
    val verificationStatus: String = "NON_SOUMIS",
    val verificationNotes: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class AuthResponseDto(
    val user: UserDto,
    val tokens: AuthTokensDto
)

@Serializable
data class OwnerSummaryDto(
    val id: Long,
    val fullName: String,
    val email: String,
    val phone: String = ""
)

@Serializable
data class PropertyImageDto(
    val id: Long,
    val propertyId: Long,
    val imageUrl: String,
    val isPrimary: Boolean = false,
    val displayOrder: Int = 0
)

@Serializable
data class PropertyDto(
    val id: Long,
    val ownerId: Long,
    val ownerName: String? = null,
    val managedByAgentId: Long? = null,
    val agentName: String? = null,
    val title: String,
    val description: String,
    val price: Double,
    val currency: String = "Ar",
    val propertyType: String,
    val transactionType: String,
    val status: String,
    val address: String = "",
    val city: String = "",
    val district: String = "",
    val region: String = "",
    val adminDistrict: String = "",
    val commune: String = "",
    val fokontany: String = "",
    val quartier: String = "",
    val communeGeoId: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val area: Double = 0.0,
    val bedrooms: Int = 0,
    val bathrooms: Int = 0,
    val rooms: Int = 0,
    val floor: Int = 0,
    val parking: Boolean = false,
    val viewCount: Int = 0,
    val rejectionReason: String? = null,
    val archivedAtMillis: Long? = null,
    val transactionDateMillis: Long? = null,
    val finalPrice: Double? = null,
    val archivedReason: String? = null,
    val finalizedTransactionType: String? = null,
    val images: List<PropertyImageDto> = emptyList(),
    val clientMutationUuid: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class CreatePropertyRequestDto(
    val ownerId: Long? = null,
    val managedByAgentId: Long? = null,
    val title: String,
    val description: String,
    val price: Double,
    val currency: String = "Ar",
    val propertyType: String = "APARTMENT",
    val transactionType: String = "RENT",
    val address: String = "",
    val city: String = "",
    val district: String = "",
    val region: String = "",
    val adminDistrict: String = "",
    val commune: String = "",
    val fokontany: String = "",
    val quartier: String = "",
    val communeGeoId: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val area: Double = 0.0,
    val bedrooms: Int = 0,
    val bathrooms: Int = 0,
    val rooms: Int = 0,
    val floor: Int = 0,
    val parking: Boolean = false,
    val imageUrls: List<String> = emptyList(),
    val primaryImageIndex: Int = 0,
    val submitForValidation: Boolean = true,
    val clientMutationUuid: String? = null
)

@Serializable
data class UpdatePropertyRequestDto(
    val title: String,
    val description: String,
    val price: Double,
    val propertyType: String,
    val transactionType: String,
    val address: String = "",
    val city: String = "",
    val district: String = "",
    val region: String = "",
    val adminDistrict: String = "",
    val commune: String = "",
    val fokontany: String = "",
    val quartier: String = "",
    val communeGeoId: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val area: Double = 0.0,
    val bedrooms: Int = 0,
    val bathrooms: Int = 0,
    val rooms: Int = 0,
    val floor: Int = 0,
    val parking: Boolean = false,
    val imageUrls: List<String> = emptyList(),
    val primaryImageIndex: Int = 0,
    val submitForValidation: Boolean = false
)

@Serializable
data class ModeratePropertyRequestDto(
    val status: String,
    val rejectionReason: String? = null
)

@Serializable
data class PropertyArchiveRequestDto(
    val reason: String = ""
)

@Serializable
data class ReactivatePropertyRequestDto(
    val confirmEndOfRental: Boolean = false,
    val confirmAvailabilityChecked: Boolean = false,
    val verificationNote: String = ""
)

@Serializable
data class InquiryDto(
    val id: Long,
    val userId: Long,
    val propertyId: Long,
    val ownerId: Long,
    val agentId: Long? = null,
    val inquiryType: String,
    val applicantName: String,
    val applicantEmail: String,
    val applicantPhone: String = "",
    val message: String = "",
    val proposedPrice: Double? = null,
    val monthlyIncome: Double? = null,
    val guarantorAvailable: Boolean = false,
    val status: String,
    val processedByUserId: Long? = null,
    val rejectionReason: String? = null,
    val propertyTitle: String? = null,
    val clientMutationUuid: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class CreateInquiryRequestDto(
    val propertyId: Long,
    val inquiryType: String = "RENTAL",
    val applicantPhone: String = "",
    val message: String = "",
    val proposedPrice: Double? = null,
    val monthlyIncome: Double? = null,
    val guarantorAvailable: Boolean = false,
    val clientMutationUuid: String? = null
)

@Serializable
data class UpdateInquiryStatusRequestDto(
    val status: String,
    val rejectionReason: String? = null
)

@Serializable
data class VisitDto(
    val id: Long,
    val userId: Long,
    val propertyId: Long,
    val ownerId: Long,
    val agentId: Long? = null,
    val requestedDate: String,
    val requestedTime: String,
    val message: String = "",
    val status: String,
    val completedNotes: String = "",
    val cancellationReason: String = "",
    val rescheduledFromVisitId: Long? = null,
    val completedAtMillis: Long? = null,
    val clientMutationUuid: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class CreateVisitRequestDto(
    val propertyId: Long,
    val requestedDate: String,
    val requestedTime: String,
    val message: String = "",
    val clientMutationUuid: String? = null
)

@Serializable
data class UpdateVisitStatusRequestDto(
    val status: String,
    val reason: String = "",
    val completedNotes: String = ""
)

@Serializable
data class RescheduleVisitRequestDto(
    val requestedDate: String,
    val requestedTime: String,
    val reason: String = ""
)

@Serializable
data class ConversationDto(
    val id: Long,
    val propertyId: Long,
    val propertyTitle: String = "",
    val participantIds: List<Long>,
    val lastMessage: String? = null,
    val unreadCount: Int = 0,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class StartConversationRequestDto(
    val propertyId: Long,
    val recipientId: Long
)

@Serializable
data class MessageDto(
    val id: Long,
    val conversationId: Long,
    val senderId: Long,
    val senderName: String = "",
    val content: String,
    val isRead: Boolean = false,
    val isEdited: Boolean = false,
    val clientMutationUuid: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class SendMessageRequestDto(
    val content: String,
    val clientMutationUuid: String? = null
)

@Serializable
data class NotificationDto(
    val id: Long,
    val userId: Long,
    val title: String,
    val message: String,
    val type: String,
    val isRead: Boolean,
    val relatedEntityType: String? = null,
    val relatedEntityId: Long? = null,
    val createdAtMillis: Long
)

@Serializable
data class FavoriteDto(
    val userId: Long,
    val propertyId: Long,
    val createdAtMillis: Long
)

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

@Serializable
data class AdminAnalyticsDto(
    val totalUsers: Int,
    val ownersCount: Int,
    val agentsCount: Int,
    val standardUsersCount: Int,
    val pendingApprovalsCount: Int,
    val suspendedUsersCount: Int,
    val totalProperties: Int,
    val publishedProperties: Int,
    val pendingProperties: Int,
    val reservedProperties: Int,
    val rentedProperties: Int,
    val soldProperties: Int,
    val archivedProperties: Int,
    val finalizedRentalsCount: Int,
    val finalizedSalesCount: Int,
    val finalizedRevenueMga: Double,
    val confirmedPaymentsCount: Int,
    val confirmedPaymentsMga: Double,
    val totalCommissionsMga: Double,
    val validatedCommissionsMga: Double,
    val paidCommissionsMga: Double,
    val totalVisits: Int,
    val pendingReports: Int,
    val openInquiries: Int
)

@Serializable
data class SyncPullResponseDto(
    val serverTimestampMillis: Long,
    val properties: List<PropertyDto> = emptyList(),
    val inquiries: List<InquiryDto> = emptyList(),
    val visits: List<VisitDto> = emptyList(),
    val contracts: List<ContractDto> = emptyList(),
    val rentSchedules: List<RentScheduleDto> = emptyList(),
    val payments: List<PaymentTransactionDto> = emptyList(),
    val receipts: List<PaymentReceiptDto> = emptyList(),
    val commissions: List<CommissionRecordDto> = emptyList(),
    val notifications: List<NotificationDto> = emptyList()
)

@Serializable
data class ReportDto(
    val id: Long,
    val userId: Long,
    val propertyId: Long,
    val reason: String,
    val description: String = "",
    val status: String,
    val resolvedBy: Long? = null,
    val resolvedAtMillis: Long? = null,
    val createdAtMillis: Long
)

@Serializable
data class CreateReportRequestDto(
    val propertyId: Long,
    val reason: String,
    val description: String = ""
)

@Serializable
data class ResolveReportRequestDto(
    val status: String
)

@Serializable
data class MediaUploadRequestDto(
    val fileName: String,
    val category: String = "properties",
    val contentBase64: String
)

@Serializable
data class MediaUploadResponseDto(
    val relativePath: String,
    val url: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String
)

@Serializable
data class FcmTokenRegisterRequestDto(
    val fcmToken: String,
    val deviceId: String = "",
    val platform: String = "ANDROID"
)

@Serializable
data class FcmTokenDeleteRequestDto(
    val fcmToken: String? = null,
    val deviceId: String? = null
)

@Serializable
data class FcmTokenResponseDto(
    val id: Long,
    val userId: Long,
    val platform: String,
    val deviceId: String,
    val isActive: Boolean,
    val lastSeenAtMillis: Long
)

@Serializable
data class EmailVerificationRequestDto(
    val email: String? = null
)

@Serializable
data class EmailVerificationConfirmDto(
    val email: String,
    val code: String
)

@Serializable
data class EditMessageRequestDto(
    val content: String
)

@Serializable
data class AdminCreateUserRequestDto(
    val firstName: String,
    val lastName: String,
    val email: String,
    val phone: String = "",
    val password: String,
    val role: String,
    val agencyId: Long? = null,
    val approveImmediately: Boolean = true
)

@Serializable
data class AdminChangeRoleRequestDto(
    val role: String
)

@Serializable
data class AdminSuspendRequestDto(
    val suspended: Boolean,
    val reason: String = ""
)
