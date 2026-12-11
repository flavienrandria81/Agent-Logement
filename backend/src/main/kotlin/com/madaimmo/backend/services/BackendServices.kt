package com.madaimmo.backend.services

import com.madaimmo.backend.models.dto.*
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.security.SecurityAuditLogger

data class BinaryDownloadResult(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray
)

interface AuthAndUserService : SecurityAuditLogger {
    fun isUserActive(userId: Long): Boolean
    fun resolveActivePrincipal(userId: Long): AuthPrincipal? = null
    fun register(request: RegisterRequestDto, ipAddress: String?, userAgent: String?): UserDto
    fun login(request: LoginRequestDto, ipAddress: String?, userAgent: String?): AuthResponseDto
    fun refresh(request: RefreshTokenRequestDto, ipAddress: String?, userAgent: String?): AuthResponseDto
    fun logout(principal: AuthPrincipal?, request: LogoutRequestDto?)
    fun requestPasswordReset(request: PasswordResetRequestDto): MessageResponseDto
    fun resetPassword(request: PasswordResetConfirmDto): MessageResponseDto
    fun changePassword(principal: AuthPrincipal, request: ChangePasswordRequestDto): MessageResponseDto
    fun getProfile(principal: AuthPrincipal): UserDto
    fun updateProfile(principal: AuthPrincipal, request: ProfileUpdateRequestDto): UserDto
    fun listOwners(): List<OwnerSummaryDto>
    fun listUsers(principal: AuthPrincipal): List<UserDto>
    fun adminCreateUser(principal: AuthPrincipal, request: AdminCreateUserRequestDto): UserDto
    fun adminApproveUser(principal: AuthPrincipal, targetUserId: Long): UserDto
    fun adminRejectUser(principal: AuthPrincipal, targetUserId: Long): UserDto
    fun adminChangeUserRole(principal: AuthPrincipal, targetUserId: Long, request: AdminChangeRoleRequestDto): UserDto
    fun adminSetSuspended(principal: AuthPrincipal, targetUserId: Long, request: AdminSuspendRequestDto): UserDto
    fun adminDeleteUser(principal: AuthPrincipal, targetUserId: Long): MessageResponseDto
    fun submitKycDocument(principal: AuthPrincipal, request: KycUploadRequestDto): IdentityDocumentDto
    fun listKycDocuments(principal: AuthPrincipal, targetUserId: Long?): List<IdentityDocumentDto>
    fun downloadKycDocument(principal: AuthPrincipal, docId: Long): BinaryDownloadResult
    fun reviewKycDocument(principal: AuthPrincipal, docId: Long, request: KycReviewRequestDto): IdentityDocumentDto
    fun listIdentityReviewLogs(principal: AuthPrincipal, targetUserId: Long?): List<IdentityReviewLogDto>
    fun listSecurityLogs(principal: AuthPrincipal, threatsOnly: Boolean, limit: Int): List<SecurityAuditLogDto>
    fun listAgencies(): List<AgencyDto>

    fun requestEmailVerification(principal: AuthPrincipal?, request: EmailVerificationRequestDto): MessageResponseDto =
        MessageResponseDto("Vérification email indisponible.")
    fun confirmEmailVerification(request: EmailVerificationConfirmDto): MessageResponseDto =
        MessageResponseDto("Email vérifié.")
    fun registerFcmToken(principal: AuthPrincipal, request: FcmTokenRegisterRequestDto): FcmTokenResponseDto =
        FcmTokenResponseDto(0L, principal.userId, request.platform, request.deviceId, true, System.currentTimeMillis())
    fun deleteFcmToken(principal: AuthPrincipal, request: FcmTokenDeleteRequestDto?): MessageResponseDto =
        MessageResponseDto("Jeton FCM désactivé.")
    fun listNotificationDeliveryLogs(principal: AuthPrincipal, limit: Int = 100): List<NotificationDeliveryLogDto> =
        emptyList()
}

interface PropertyService {
    fun searchProperties(
        principal: AuthPrincipal?,
        query: String? = null,
        city: String? = null,
        commune: String? = null,
        fokontany: String? = null,
        quartier: String? = null,
        region: String? = null,
        category: String? = null,
        propertyType: String? = null,
        transactionType: String? = null,
        status: String? = null,
        maxPrice: Double? = null,
        minBedrooms: Int? = null,
        hasParking: Boolean? = null,
        minLat: Double? = null,
        maxLat: Double? = null,
        minLng: Double? = null,
        maxLng: Double? = null,
        limit: Int = 100
    ): List<PropertyDto>

    fun listMyProperties(principal: AuthPrincipal): List<PropertyDto>
    fun getPropertyById(principal: AuthPrincipal?, propertyId: Long, recordView: Boolean = true): PropertyDto
    fun createProperty(principal: AuthPrincipal, request: CreatePropertyRequestDto): PropertyDto
    fun updateProperty(principal: AuthPrincipal, propertyId: Long, request: UpdatePropertyRequestDto): PropertyDto
    fun moderateProperty(principal: AuthPrincipal, propertyId: Long, request: ModeratePropertyRequestDto): PropertyDto
    fun archiveProperty(principal: AuthPrincipal, propertyId: Long, request: PropertyArchiveRequestDto): PropertyDto
    fun reactivateProperty(principal: AuthPrincipal, propertyId: Long, request: ReactivatePropertyRequestDto): PropertyDto
    fun deleteProperty(principal: AuthPrincipal, propertyId: Long): MessageResponseDto
    fun listPropertyChangeLogs(principal: AuthPrincipal, propertyId: Long): List<PropertyChangeLogDto>
}

interface InteractionService {
    fun createInquiry(principal: AuthPrincipal, request: CreateInquiryRequestDto): InquiryDto
    fun listInquiries(principal: AuthPrincipal): List<InquiryDto>
    fun updateInquiryStatus(principal: AuthPrincipal, inquiryId: Long, request: UpdateInquiryStatusRequestDto): InquiryDto
    fun deleteInquiry(principal: AuthPrincipal, inquiryId: Long): MessageResponseDto

    fun createVisit(principal: AuthPrincipal, request: CreateVisitRequestDto): VisitDto
    fun listVisits(principal: AuthPrincipal): List<VisitDto>
    fun updateVisitStatus(principal: AuthPrincipal, visitId: Long, request: UpdateVisitStatusRequestDto): VisitDto
    fun rescheduleVisit(principal: AuthPrincipal, visitId: Long, request: RescheduleVisitRequestDto): VisitDto

    fun startOrGetConversation(principal: AuthPrincipal, request: StartConversationRequestDto): ConversationDto
    fun listConversations(principal: AuthPrincipal): List<ConversationDto>
    fun listMessages(principal: AuthPrincipal, conversationId: Long): List<MessageDto>
    fun sendMessage(principal: AuthPrincipal, conversationId: Long, request: SendMessageRequestDto): MessageDto
    fun editMessage(principal: AuthPrincipal, messageId: Long, request: EditMessageRequestDto): MessageDto
    fun deleteMessage(principal: AuthPrincipal, messageId: Long): MessageResponseDto
    fun markConversationRead(principal: AuthPrincipal, conversationId: Long): MessageResponseDto

    fun listNotifications(principal: AuthPrincipal): List<NotificationDto>
    fun markNotificationRead(principal: AuthPrincipal, notificationId: Long): MessageResponseDto
    fun markAllNotificationsRead(principal: AuthPrincipal): MessageResponseDto

    fun listFavorites(principal: AuthPrincipal): List<FavoriteDto>
    fun toggleFavorite(principal: AuthPrincipal, propertyId: Long): Map<String, Boolean>

    fun listAlerts(principal: AuthPrincipal): List<PropertyAlertDto>
    fun createAlert(principal: AuthPrincipal, request: SaveAlertRequestDto): PropertyAlertDto
    fun deleteAlert(principal: AuthPrincipal, alertId: Long): MessageResponseDto

    fun createReport(principal: AuthPrincipal, request: CreateReportRequestDto): ReportDto
    fun listReports(principal: AuthPrincipal): List<ReportDto>
    fun resolveReport(principal: AuthPrincipal, reportId: Long, request: ResolveReportRequestDto): ReportDto
}

interface FinanceService {
    fun listContracts(principal: AuthPrincipal): List<ContractDto>
    fun getContractEvents(principal: AuthPrincipal, contractId: Long): List<ContractEventDto>
    fun createContract(principal: AuthPrincipal, request: CreateContractRequestDto): ContractDto
    fun clientConfirmContract(principal: AuthPrincipal, contractId: Long): ContractDto
    fun updateContractStatus(principal: AuthPrincipal, contractId: Long, request: UpdateContractStatusRequestDto): ContractDto

    fun listRentSchedules(principal: AuthPrincipal): List<RentScheduleDto>

    fun listPayments(principal: AuthPrincipal): List<PaymentTransactionDto>
    fun submitPayment(principal: AuthPrincipal, request: SubmitPaymentRequestDto): PaymentTransactionDto
    fun confirmPayment(principal: AuthPrincipal, transactionId: Long): PaymentReceiptDto
    fun rejectPayment(principal: AuthPrincipal, transactionId: Long, request: RejectPaymentRequestDto): PaymentTransactionDto

    fun listReceipts(principal: AuthPrincipal): List<PaymentReceiptDto>
    fun listFinancialAuditLogs(principal: AuthPrincipal): List<FinancialAuditLogDto>

    fun getCommissionConfig(): CommissionConfigDto
    fun updateCommissionConfig(principal: AuthPrincipal, request: UpdateCommissionConfigRequestDto): CommissionConfigDto
    fun listCommissions(principal: AuthPrincipal): List<CommissionRecordDto>
    fun validateCommission(principal: AuthPrincipal, commissionId: Long, request: ValidateCommissionRequestDto): CommissionRecordDto
    fun payCommission(principal: AuthPrincipal, commissionId: Long, request: PayCommissionRequestDto): CommissionRecordDto
}

interface LegalGeoAnalyticsService {
    fun listDocumentCategories(): List<DocumentCategoryDto>
    fun getLegalDossier(principal: AuthPrincipal, propertyId: Long): PropertyLegalDossierDto
    fun getPublicLegalSummary(propertyId: Long): LegalDossierPublicSummaryDto
    fun updateLegalProfile(principal: AuthPrincipal, propertyId: Long, request: UpdateLegalProfileRequestDto): PropertyLegalDossierDto
    fun updateLegalConfig(principal: AuthPrincipal, propertyId: Long, request: UpdateLegalConfigRequestDto): PropertyLegalDossierDto
    fun uploadLegalDocument(principal: AuthPrincipal, propertyId: Long, request: UploadLegalDocumentRequestDto): PropertyDocumentDto
    fun downloadLegalDocument(principal: AuthPrincipal, docId: Long): BinaryDownloadResult
    fun reviewLegalDocument(principal: AuthPrincipal, docId: Long, request: ReviewLegalDocumentRequestDto): PropertyDocumentDto
    fun deleteLegalDocument(principal: AuthPrincipal, docId: Long): MessageResponseDto

    fun listRegions(): List<GeoRegionDto>
    fun listDistricts(regionId: Long?): List<GeoDistrictDto>
    fun listCommunes(districtId: Long?): List<GeoCommuneDto>
    fun listFokontany(communeId: Long?): List<GeoFokontanyDto>
    fun listQuartiers(communeId: Long?, fokontanyId: Long?): List<GeoQuartierDto>
    fun getGeoCoverage(): GeoCoverageDto
    fun listLocations(): List<MadagascarLocationDto>
    fun createLocation(principal: AuthPrincipal, request: CreateMadagascarLocationRequestDto): MadagascarLocationDto
    fun toggleLocation(principal: AuthPrincipal, locationId: Long, isEnabled: Boolean): MadagascarLocationDto

    fun getAdminAnalytics(principal: AuthPrincipal): AdminAnalyticsDto
    fun getOwnerAnalytics(principal: AuthPrincipal): OwnerAnalyticsDto
    fun getAgentAnalytics(principal: AuthPrincipal): AgentAnalyticsDto

    fun pullSync(principal: AuthPrincipal, sinceMillis: Long): SyncPullResponseDto
}

data class BackendServices(
    val authAndUserService: AuthAndUserService,
    val propertyService: PropertyService,
    val interactionService: InteractionService,
    val financeService: FinanceService,
    val legalGeoAnalyticsService: LegalGeoAnalyticsService
)
