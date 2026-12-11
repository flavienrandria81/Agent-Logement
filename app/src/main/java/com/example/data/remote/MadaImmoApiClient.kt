package com.example.data.remote

import com.example.BuildConfig
import com.example.data.auth.AuthTokens
import com.example.data.auth.DataStoreTokenStorage
import com.example.data.model.AccountStatus
import com.example.data.model.User
import com.example.data.model.UserRole
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiHttpException(
    val statusCode: Int,
    val errorCode: String,
    override val message: String
) : Exception(message)

class MadaImmoApiClient(
    private val tokenStorage: DataStoreTokenStorage,
    baseUrl: String = BuildConfig.API_BASE_URL,
    engine: HttpClientEngine? = null
) {
    private val normalizedBaseUrl = baseUrl.trim().ifBlank { "http://10.0.2.2:8080" }.trimEnd('/')
    private val refreshMutex = Mutex()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val client: HttpClient = if (engine != null) {
        HttpClient(engine) {
            expectSuccess = false
            install(ContentNegotiation) {
                json(json)
            }
        }
    } else {
        HttpClient(OkHttp) {
            expectSuccess = false
            engine {
                config {
                    connectTimeout(4, TimeUnit.SECONDS)
                    readTimeout(10, TimeUnit.SECONDS)
                    writeTimeout(10, TimeUnit.SECONDS)
                }
            }
            install(ContentNegotiation) {
                json(json)
            }
        }
    }

    private fun url(path: String): String = "$normalizedBaseUrl${if (path.startsWith("/")) path else "/$path"}"

    fun resolveMediaUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("/")) "$normalizedBaseUrl$trimmed" else trimmed
    }

    private fun encodeBase64(bytes: ByteArray): String = try {
        android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    } catch (_: Throwable) {
        java.util.Base64.getEncoder().encodeToString(bytes)
    }

    suspend fun uploadMedia(fileName: String, category: String, bytes: ByteArray): Result<MediaUploadResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/media/upload")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(
                    MediaUploadRequestDto(
                        fileName = fileName,
                        category = category,
                        contentBase64 = encodeBase64(bytes)
                    )
                )
            }
        }

    suspend fun uploadMyPhoto(fileName: String, bytes: ByteArray): Result<UserDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/users/me/photo")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(
                    MediaUploadRequestDto(
                        fileName = fileName,
                        category = "avatars",
                        contentBase64 = encodeBase64(bytes)
                    )
                )
            }
        }

    suspend fun login(email: String, password: String): Result<AuthResponseDto> =
        safeCall(requiresAuth = false) {
            client.post(url("/api/v1/auth/login")) {
                contentType(ContentType.Application.Json)
                setBody(LoginRequestDto(email = email, password = password))
            }
        }

    suspend fun register(request: RegisterRequestDto): Result<UserDto> =
        safeCall(requiresAuth = false) {
            client.post(url("/api/v1/auth/register")) {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun refresh(refreshToken: String): Result<AuthResponseDto> =
        safeCall(requiresAuth = false) {
            client.post(url("/api/v1/auth/refresh")) {
                contentType(ContentType.Application.Json)
                setBody(RefreshTokenRequestDto(refreshToken))
            }
        }

    suspend fun logout(
        refreshToken: String?,
        fcmToken: String? = null,
        deviceId: String? = null
    ): Result<MessageResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/auth/logout")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(LogoutRequestDto(refreshToken = refreshToken, fcmToken = fcmToken, deviceId = deviceId))
            }
        }

    suspend fun replayOfflineLogout(
        refreshToken: String?,
        fcmToken: String?,
        deviceId: String?
    ): Result<MessageResponseDto> =
        safeCall(requiresAuth = false) {
            client.post(url("/api/v1/auth/logout")) {
                contentType(ContentType.Application.Json)
                setBody(LogoutRequestDto(refreshToken = refreshToken, fcmToken = fcmToken, deviceId = deviceId))
            }
        }

    suspend fun requestPasswordReset(email: String): Result<MessageResponseDto> =
        safeCall(requiresAuth = false) {
            client.post(url("/api/v1/auth/password-reset/request")) {
                contentType(ContentType.Application.Json)
                setBody(PasswordResetRequestDto(email = email))
            }
        }

    suspend fun confirmPasswordReset(email: String, code: String, newPassword: String): Result<MessageResponseDto> =
        safeCall(requiresAuth = false) {
            client.post(url("/api/v1/auth/password-reset/confirm")) {
                contentType(ContentType.Application.Json)
                setBody(PasswordResetConfirmDto(email = email, code = code, newPassword = newPassword))
            }
        }

    suspend fun requestEmailVerification(email: String? = null): Result<MessageResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/auth/verify-email/request")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(EmailVerificationRequestDto(email = email))
            }
        }

    suspend fun confirmEmailVerification(email: String, code: String): Result<MessageResponseDto> =
        safeCall(requiresAuth = false) {
            client.post(url("/api/v1/auth/verify-email/confirm")) {
                contentType(ContentType.Application.Json)
                setBody(EmailVerificationConfirmDto(email = email, code = code))
            }
        }

    suspend fun registerFcmToken(
        fcmToken: String,
        deviceId: String,
        platform: String = "ANDROID"
    ): Result<FcmTokenResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/users/me/fcm-token")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(
                    FcmTokenRegisterRequestDto(
                        fcmToken = fcmToken,
                        deviceId = deviceId,
                        platform = platform
                    )
                )
            }
        }

    suspend fun deleteFcmToken(
        fcmToken: String? = null,
        deviceId: String? = null
    ): Result<MessageResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.delete(url("/api/v1/users/me/fcm-token")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(FcmTokenDeleteRequestDto(fcmToken = fcmToken, deviceId = deviceId))
            }
        }

    suspend fun getMe(): Result<UserDto> =
        safeCall(requiresAuth = true) { token ->
            client.get(url("/api/v1/users/me")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun updateMe(request: ProfileUpdateRequestDto): Result<UserDto> =
        safeCall(requiresAuth = true) { token ->
            client.put(url("/api/v1/users/me")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun listOwners(): Result<List<OwnerSummaryDto>> =
        safeCall(requiresAuth = true) { token ->
            client.get(url("/api/v1/users/owners")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun listPublicProperties(limit: Int = 100): Result<List<PropertyDto>> =
        safeCall(requiresAuth = false) {
            client.get(url("/api/v1/properties?limit=$limit"))
        }

    suspend fun listMyProperties(): Result<List<PropertyDto>> =
        safeCall(requiresAuth = true) { token ->
            client.get(url("/api/v1/properties/mine")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun createProperty(request: CreatePropertyRequestDto): Result<PropertyDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/properties")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun updateProperty(propertyServerId: Long, request: UpdatePropertyRequestDto): Result<PropertyDto> =
        safeCall(requiresAuth = true) { token ->
            client.put(url("/api/v1/properties/$propertyServerId")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun moderateProperty(propertyServerId: Long, status: String, reason: String? = null): Result<PropertyDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/properties/$propertyServerId/moderate")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(ModeratePropertyRequestDto(status = status, rejectionReason = reason))
            }
        }

    suspend fun archiveProperty(propertyServerId: Long, reason: String): Result<PropertyDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/properties/$propertyServerId/archive")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(PropertyArchiveRequestDto(reason = reason))
            }
        }

    suspend fun deleteProperty(propertyServerId: Long): Result<MessageResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.delete(url("/api/v1/properties/$propertyServerId")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun createInquiry(request: CreateInquiryRequestDto): Result<InquiryDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/inquiries")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun updateInquiryStatus(
        inquiryServerId: Long,
        status: String,
        rejectionReason: String? = null
    ): Result<InquiryDto> =
        safeCall(requiresAuth = true) { token ->
            client.patch(url("/api/v1/inquiries/$inquiryServerId/status")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(UpdateInquiryStatusRequestDto(status = status, rejectionReason = rejectionReason))
            }
        }

    suspend fun createVisit(request: CreateVisitRequestDto): Result<VisitDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/visits")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun updateVisitStatus(
        visitServerId: Long,
        status: String,
        reason: String = "",
        completedNotes: String = ""
    ): Result<VisitDto> =
        safeCall(requiresAuth = true) { token ->
            client.patch(url("/api/v1/visits/$visitServerId/status")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(UpdateVisitStatusRequestDto(status = status, reason = reason, completedNotes = completedNotes))
            }
        }

    suspend fun rescheduleVisit(
        visitServerId: Long,
        requestedDate: String,
        requestedTime: String,
        reason: String = ""
    ): Result<VisitDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/visits/$visitServerId/reschedule")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(RescheduleVisitRequestDto(requestedDate = requestedDate, requestedTime = requestedTime, reason = reason))
            }
        }

    suspend fun startOrGetConversation(propertyServerId: Long, recipientServerId: Long): Result<ConversationDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/conversations")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(StartConversationRequestDto(propertyId = propertyServerId, recipientId = recipientServerId))
            }
        }

    suspend fun sendMessage(conversationServerId: Long, request: SendMessageRequestDto): Result<MessageDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/conversations/$conversationServerId/messages")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun createContract(request: CreateContractRequestDto): Result<ContractDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/contracts")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun clientConfirmContract(contractServerId: Long): Result<ContractDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/contracts/$contractServerId/confirm")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun updateContractStatus(contractServerId: Long, status: String, reason: String = ""): Result<ContractDto> =
        safeCall(requiresAuth = true) { token ->
            client.patch(url("/api/v1/contracts/$contractServerId/status")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(UpdateContractStatusRequestDto(status = status, reason = reason))
            }
        }

    suspend fun listRentSchedules(): Result<List<RentScheduleDto>> =
        safeCall(requiresAuth = true) { token ->
            client.get(url("/api/v1/rent-schedules")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun submitPayment(request: SubmitPaymentRequestDto): Result<PaymentTransactionDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/payments")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun confirmPayment(paymentServerId: Long): Result<PaymentReceiptDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/payments/$paymentServerId/confirm")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun rejectPayment(paymentServerId: Long, reason: String): Result<PaymentTransactionDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/payments/$paymentServerId/reject")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(RejectPaymentRequestDto(reason = reason))
            }
        }

    suspend fun getAdminAnalytics(): Result<AdminAnalyticsDto> =
        safeCall(requiresAuth = true) { token ->
            client.get(url("/api/v1/analytics/admin")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun pullSync(sinceMillis: Long): Result<SyncPullResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.get(url("/api/v1/sync/pull?since=$sinceMillis")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun approveUser(targetUserServerId: Long): Result<UserDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/admin/users/$targetUserServerId/approve")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun rejectUser(targetUserServerId: Long): Result<UserDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/admin/users/$targetUserServerId/reject")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun toggleFavorite(propertyServerId: Long): Result<MessageResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/favorites/$propertyServerId/toggle")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun createReport(propertyServerId: Long, reason: String, description: String): Result<ReportDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/reports")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(CreateReportRequestDto(propertyId = propertyServerId, reason = reason, description = description))
            }
        }

    suspend fun resolveReport(reportServerId: Long, status: String): Result<ReportDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/reports/$reportServerId/resolve")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(ResolveReportRequestDto(status = status))
            }
        }

    suspend fun listReports(): Result<List<ReportDto>> =
        safeCall(requiresAuth = true) { token ->
            client.get(url("/api/v1/reports")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun deleteInquiry(inquiryServerId: Long): Result<MessageResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.delete(url("/api/v1/inquiries/$inquiryServerId")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun editMessage(messageServerId: Long, content: String): Result<MessageDto> =
        safeCall(requiresAuth = true) { token ->
            client.put(url("/api/v1/messages/$messageServerId")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(EditMessageRequestDto(content = content))
            }
        }

    suspend fun deleteMessage(messageServerId: Long): Result<MessageResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.delete(url("/api/v1/messages/$messageServerId")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun markConversationRead(conversationServerId: Long): Result<MessageResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/conversations/$conversationServerId/read")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun markNotificationRead(notificationServerId: Long): Result<MessageResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/notifications/$notificationServerId/read")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun markAllNotificationsRead(): Result<MessageResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/notifications/read-all")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    suspend fun reactivateProperty(propertyServerId: Long, request: ReactivatePropertyRequestDto): Result<PropertyDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/properties/$propertyServerId/reactivate")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun adminCreateUser(request: AdminCreateUserRequestDto): Result<UserDto> =
        safeCall(requiresAuth = true) { token ->
            client.post(url("/api/v1/admin/users")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun adminChangeUserRole(targetUserServerId: Long, role: String): Result<UserDto> =
        safeCall(requiresAuth = true) { token ->
            client.patch(url("/api/v1/admin/users/$targetUserServerId/role")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(AdminChangeRoleRequestDto(role = role))
            }
        }

    suspend fun adminSetSuspended(targetUserServerId: Long, suspended: Boolean, reason: String = ""): Result<UserDto> =
        safeCall(requiresAuth = true) { token ->
            client.patch(url("/api/v1/admin/users/$targetUserServerId/suspend")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(AdminSuspendRequestDto(suspended = suspended, reason = reason))
            }
        }

    suspend fun adminDeleteUser(targetUserServerId: Long): Result<MessageResponseDto> =
        safeCall(requiresAuth = true) { token ->
            client.delete(url("/api/v1/admin/users/$targetUserServerId")) {
                if (!token.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $token")
            }
        }

    private suspend inline fun <reified T> safeCall(
        requiresAuth: Boolean,
        crossinline requestBlock: suspend (accessToken: String?) -> HttpResponse
    ): Result<T> {
        return try {
            val initialToken = if (requiresAuth) tokenStorage.getAccessToken() else null
            var response = requestBlock(initialToken)

            if (response.status == HttpStatusCode.Unauthorized && requiresAuth) {
                val refreshedToken = tryRefreshAccessToken(initialToken)
                if (!refreshedToken.isNullOrBlank()) {
                    response = requestBlock(refreshedToken)
                }
            }

            if (response.status.isSuccess()) {
                Result.success(response.body<T>())
            } else {
                val rawBody = response.bodyAsText()
                val parsed = runCatching { json.decodeFromString<ApiErrorResponse>(rawBody) }.getOrNull()
                val message = parsed?.message?.ifBlank { null }
                    ?: "Erreur serveur (${response.status.value})"
                Result.failure(
                    ApiHttpException(
                        statusCode = response.status.value,
                        errorCode = parsed?.error ?: response.status.description,
                        message = message
                    )
                )
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun tryRefreshAccessToken(failedAccessToken: String?): String? {
        return refreshMutex.withLock {
            val currentToken = tokenStorage.getAccessToken()
            if (!currentToken.isNullOrBlank() && currentToken != failedAccessToken) {
                return@withLock currentToken
            }
            val refreshToken = tokenStorage.getRefreshToken() ?: return@withLock null
            val refreshResponse = runCatching {
                client.post(url("/api/v1/auth/refresh")) {
                    contentType(ContentType.Application.Json)
                    setBody(RefreshTokenRequestDto(refreshToken))
                }
            }.getOrNull() ?: return@withLock null

            if (!refreshResponse.status.isSuccess()) {
                if (refreshResponse.status == HttpStatusCode.Unauthorized ||
                    refreshResponse.status == HttpStatusCode.Forbidden
                ) {
                    tokenStorage.clearSession()
                }
                return@withLock null
            }

            val authDto = runCatching { refreshResponse.body<AuthResponseDto>() }.getOrNull()
                ?: return@withLock null
            val mappedUser = authDto.user.toLocalUserSkeleton()
            tokenStorage.saveTokens(
                AuthTokens(
                    accessToken = authDto.tokens.accessToken,
                    refreshToken = authDto.tokens.refreshToken,
                    tokenType = authDto.tokens.tokenType,
                    expiresIn = authDto.tokens.expiresIn
                ),
                mappedUser
            )
            authDto.tokens.accessToken
        }
    }

    companion object {
        fun isConnectivityFailure(error: Throwable?): Boolean {
            if (error == null) return false
            if (error is ApiHttpException) return false
            if (error is IOException) return true
            val name = error::class.java.name
            return name.contains("Connect", ignoreCase = true) ||
                name.contains("Timeout", ignoreCase = true) ||
                name.contains("UnresolvedAddress", ignoreCase = true) ||
                name.contains("Socket", ignoreCase = true) ||
                error.cause?.let { isConnectivityFailure(it) } == true
        }
    }
}

private fun UserDto.toLocalUserSkeleton(): User = User(
    id = id,
    firstName = firstName,
    lastName = lastName,
    email = email,
    phone = phone,
    role = runCatching { UserRole.valueOf(role) }.getOrDefault(UserRole.USER),
    accountStatus = runCatching { AccountStatus.valueOf(accountStatus) }.getOrDefault(AccountStatus.ACTIVE),
    photoUrl = photoUrl,
    bio = bio,
    emailVerified = emailVerified,
    isSuspended = isSuspended,
    agencyId = agencyId,
    idCardNumber = idCardNumber,
    professionalLicense = professionalLicense,
    verificationStatus = verificationStatus,
    verificationNotes = verificationNotes,
    createdAt = createdAtMillis,
    serverId = id,
    syncStatus = "SYNCED"
)
