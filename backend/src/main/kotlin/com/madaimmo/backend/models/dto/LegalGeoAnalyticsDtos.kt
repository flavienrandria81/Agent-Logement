package com.madaimmo.backend.models.dto

import kotlinx.serialization.Serializable

@Serializable
data class DocumentCategoryDto(
    val id: Long,
    val code: String,
    val label: String,
    val description: String,
    val applicablePropertyTypesCsv: String,
    val defaultRequired: Boolean,
    val requiresExpirationDate: Boolean,
    val displayOrder: Int
)

@Serializable
data class PropertyLegalProfileDto(
    val propertyId: Long,
    val tenureRegime: String,
    val isCoOwnership: Boolean,
    val isExistingConstruction: Boolean,
    val updatedByUserId: Long? = null,
    val updatedAtMillis: Long
)

@Serializable
data class UpdateLegalProfileRequestDto(
    val tenureRegime: String,
    val isCoOwnership: Boolean,
    val isExistingConstruction: Boolean
)

@Serializable
data class UpdateLegalConfigRequestDto(
    val categoryCode: String,
    val isApplicable: Boolean,
    val isRequired: Boolean,
    val requestedByAdmin: Boolean = false,
    val adminRequestNote: String? = null
)

@Serializable
data class PropertyDocumentDto(
    val id: Long,
    val propertyId: Long,
    val categoryCode: String,
    val uploadedByUserId: Long? = null,
    val title: String,
    val description: String = "",
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val version: Int,
    val isActive: Boolean,
    val issuedAtMillis: Long,
    val expiresAtMillis: Long? = null,
    val verificationStatus: String = "MISSING",
    val rejectionReason: String? = null,
    val requestedAdditionalInfo: String? = null,
    val createdAtMillis: Long
)

@Serializable
data class UploadLegalDocumentRequestDto(
    val categoryCode: String,
    val title: String,
    val description: String = "",
    val fileName: String,
    val contentBase64: String,
    val issuedAtMillis: Long? = null,
    val expiresAtMillis: Long? = null
)

@Serializable
data class ReviewLegalDocumentRequestDto(
    val status: String,
    val reason: String? = null
)

@Serializable
data class LegalCategoryChecklistItemDto(
    val category: DocumentCategoryDto,
    val isApplicable: Boolean,
    val isRequired: Boolean,
    val requestedByAdmin: Boolean,
    val adminRequestNote: String? = null,
    val verificationStatus: String,
    val activeDocument: PropertyDocumentDto? = null
)

@Serializable
data class PropertyLegalDossierDto(
    val propertyId: Long,
    val profile: PropertyLegalProfileDto,
    val items: List<LegalCategoryChecklistItemDto>,
    val requiredCount: Int,
    val verifiedRequiredCount: Int,
    val completionPercent: Int,
    val overallStatus: String
)

@Serializable
data class LegalDossierPublicSummaryDto(
    val propertyId: Long,
    val overallStatus: String,
    val verifiedRequiredCount: Int,
    val requiredCount: Int,
    val hasVerifiedTitle: Boolean,
    val badgeLabel: String
)

@Serializable
data class GeoRegionDto(
    val id: Long,
    val code: String,
    val name: String,
    val province: String,
    val chefLieu: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val source: String
)

@Serializable
data class GeoDistrictDto(
    val id: Long,
    val regionId: Long,
    val code: String,
    val name: String,
    val chefLieu: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val source: String
)

@Serializable
data class GeoCommuneDto(
    val id: Long,
    val districtId: Long,
    val code: String,
    val name: String,
    val communeType: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val source: String
)

@Serializable
data class GeoFokontanyDto(
    val id: Long,
    val communeId: Long,
    val code: String,
    val name: String,
    val source: String
)

@Serializable
data class GeoQuartierDto(
    val id: Long,
    val communeId: Long,
    val fokontanyId: Long? = null,
    val fokontanyName: String,
    val name: String,
    val source: String
)

@Serializable
data class GeoCoverageDto(
    val regionsCount: Int,
    val districtsCount: Int,
    val communesCount: Int,
    val fokontanyCount: Int,
    val quartiersCount: Int,
    val dataSource: String,
    val statusMessage: String,
    val lastSyncAtMillis: Long? = null
)

@Serializable
data class MadagascarLocationDto(
    val id: Long,
    val province: String,
    val region: String,
    val city: String,
    val districts: String,
    val activePropertyCount: Int,
    val isEnabled: Boolean
)

@Serializable
data class CreateMadagascarLocationRequestDto(
    val province: String,
    val region: String,
    val city: String,
    val districts: String,
    val isEnabled: Boolean = true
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
data class OwnerAnalyticsDto(
    val ownerId: Long,
    val totalProperties: Int,
    val publishedProperties: Int,
    val rentedProperties: Int,
    val soldProperties: Int,
    val finalizedRentalsCount: Int,
    val finalizedSalesCount: Int,
    val collectedPaymentsMga: Double,
    val pendingSchedulesMga: Double,
    val activeContractsCount: Int,
    val completedContractsCount: Int,
    val openInquiriesCount: Int,
    val totalVisitsCount: Int
)

@Serializable
data class AgentAnalyticsDto(
    val agentId: Long,
    val managedPropertiesCount: Int,
    val publishedProperties: Int,
    val finalizedRentalsCount: Int,
    val finalizedSalesCount: Int,
    val totalAgentCommissionsMga: Double,
    val validatedAgentCommissionsMga: Double,
    val paidAgentCommissionsMga: Double,
    val collectedManagedPaymentsMga: Double,
    val openInquiriesCount: Int,
    val totalVisitsCount: Int
)

@Serializable
data class SyncPullResponseDto(
    val serverTimestampMillis: Long,
    val properties: List<PropertyDto>,
    val inquiries: List<InquiryDto>,
    val visits: List<VisitDto>,
    val contracts: List<ContractDto>,
    val rentSchedules: List<RentScheduleDto>,
    val payments: List<PaymentTransactionDto>,
    val receipts: List<PaymentReceiptDto>,
    val commissions: List<CommissionRecordDto>,
    val notifications: List<NotificationDto>
)
