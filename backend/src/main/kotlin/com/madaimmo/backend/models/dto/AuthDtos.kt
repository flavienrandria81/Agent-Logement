package com.madaimmo.backend.models.dto

import kotlinx.serialization.Serializable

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
data class ChangePasswordRequestDto(
    val currentPassword: String,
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
data class MessageResponseDto(
    val message: String
)

@Serializable
data class KycUploadRequestDto(
    val documentType: String = "CIN",
    val documentNumber: String,
    val professionalReference: String = "",
    val fileName: String,
    val contentBase64: String
)

@Serializable
data class KycReviewRequestDto(
    val approved: Boolean,
    val notes: String = ""
)

@Serializable
data class IdentityDocumentDto(
    val id: Long,
    val userId: Long,
    val userRole: String,
    val documentType: String,
    val documentNumber: String,
    val professionalReference: String = "",
    val originalFileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val status: String,
    val reviewNotes: String = "",
    val reviewedByAdminId: Long? = null,
    val reviewedAtMillis: Long? = null,
    val submittedAtMillis: Long
)

@Serializable
data class IdentityReviewLogDto(
    val id: Long,
    val documentId: Long,
    val targetUserId: Long,
    val actorUserId: Long? = null,
    val actorRole: String,
    val action: String,
    val previousStatus: String,
    val newStatus: String,
    val notes: String = "",
    val timestampMillis: Long
)

@Serializable
data class SecurityAuditLogDto(
    val id: Long,
    val timestampMillis: Long,
    val userId: Long? = null,
    val userEmail: String? = null,
    val userRole: String? = null,
    val action: String,
    val resource: String,
    val statusCode: Int,
    val details: String,
    val isThreat: Boolean
)

@Serializable
data class AgencyDto(
    val id: Long,
    val name: String,
    val logoUrl: String = "",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val website: String = "",
    val isActive: Boolean = true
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
data class NotificationDeliveryLogDto(
    val id: Long,
    val notificationId: Long? = null,
    val userId: Long? = null,
    val channel: String,
    val eventType: String,
    val recipientMasked: String = "",
    val status: String,
    val providerMessageId: String? = null,
    val errorSummary: String = "",
    val createdAtMillis: Long
)

