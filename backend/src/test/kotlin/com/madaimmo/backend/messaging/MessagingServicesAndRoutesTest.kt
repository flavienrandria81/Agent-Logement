package com.madaimmo.backend.messaging

import com.madaimmo.backend.config.AppConfig
import com.madaimmo.backend.config.DatabaseConfig
import com.madaimmo.backend.config.ExternalMessagingConfig
import com.madaimmo.backend.config.FcmConfig
import com.madaimmo.backend.config.JwtConfig
import com.madaimmo.backend.config.SmsConfig
import com.madaimmo.backend.config.SmtpConfig
import com.madaimmo.backend.config.StorageConfig
import com.madaimmo.backend.models.dto.*
import com.madaimmo.backend.module
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.security.JwtService
import com.madaimmo.backend.services.*
import com.madaimmo.backend.services.messaging.*
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.*
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.close
import io.ktor.utils.io.readRemaining
import jakarta.mail.internet.MimeMessage
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.io.readString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Path

class MessagingServicesAndRoutesTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `SmsNotificationService normalizes Malagasy phone numbers accurately`() {
        assertEquals("+261341234567", SmsNotificationService.normalizeRecipientPhone("+261 34 12 345 67"))
        assertEquals("+261329988776", SmsNotificationService.normalizeRecipientPhone("261329988776"))
        assertEquals("0341234567", SmsNotificationService.normalizeRecipientPhone("034 12 345 67"))
        assertNull(SmsNotificationService.normalizeRecipientPhone("abc"))
        assertNull(SmsNotificationService.normalizeRecipientPhone(""))
    }

    @Test
    fun `SmsNotificationService sends Mapi multipart request with Token header and handles success`() = runBlocking {
        var capturedUrl = ""
        var capturedTokenHeader: String? = null
        var capturedMethod: HttpMethod? = null
        var capturedBodyText = ""

        val mockEngine = MockEngine { request ->
            capturedUrl = request.url.toString()
            capturedTokenHeader = request.headers["Token"]
            capturedMethod = request.method
            val body = request.body
            if (body is MultiPartFormDataContent) {
                capturedBodyText = coroutineScope {
                    val channel = ByteChannel(autoFlush = true)
                    launch {
                        body.writeTo(channel)
                        channel.close()
                    }
                    channel.readRemaining().readString()
                }
            }
            respond(
                content = """{"status":true,"id":"mapi-msg-001","message":"Accepted"}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }

        val service = SmsNotificationService(
            config = SmsConfig(providerUrl = "https://messaging.mapi.mg/api", apiKey = "mapi_secret_xyz"),
            engine = mockEngine
        )
        val result = service.sendSms("+261 34 12 345 67", "Code OTP: 123456")

        assertEquals(HttpMethod.Post, capturedMethod)
        assertEquals("https://messaging.mapi.mg/api/msg/send", capturedUrl)
        assertEquals("mapi_secret_xyz", capturedTokenHeader)
        assertTrue(
            Regex("""name="?Recipient"?""").containsMatchIn(capturedBodyText),
            "Unexpected multipart body: $capturedBodyText"
        )
        assertTrue(capturedBodyText.contains("+261341234567"), "Missing normalized phone in: $capturedBodyText")
        assertTrue(
            Regex("""name="?Message"?""").containsMatchIn(capturedBodyText),
            "Unexpected multipart body: $capturedBodyText"
        )
        assertTrue(capturedBodyText.contains("Code OTP: 123456"), "Missing message in: $capturedBodyText")
        assertTrue(
            Regex("""name="?Channel"?""").containsMatchIn(capturedBodyText),
            "Unexpected multipart body: $capturedBodyText"
        )
        assertTrue(capturedBodyText.contains("sms"), "Missing sms channel in: $capturedBodyText")

        assertEquals(DeliveryChannel.SMS, result.channel)
        assertEquals(DeliveryStatus.SENT, result.status)
        assertEquals("mapi-msg-001", result.providerMessageId)
        assertFalse(result.recipientMasked.contains("3412345"))
        service.close()
    }

    @Test
    fun `SmsNotificationService isolates errors, skips when unconfigured, and redacts api key`() = runBlocking {
        val unconfigured = SmsNotificationService(SmsConfig(providerUrl = "https://messaging.mapi.mg/api", apiKey = ""))
        val skipResult = unconfigured.sendSms("0341234567", "Hello")
        assertEquals(DeliveryStatus.SKIPPED_UNCONFIGURED, skipResult.status)
        unconfigured.close()

        val failingEngine = MockEngine {
            respond(
                content = """{"status":false,"message":"Bad token mapi_secret_leak_check"}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }
        val failingService = SmsNotificationService(
            config = SmsConfig(providerUrl = "https://messaging.mapi.mg/api", apiKey = "mapi_secret_leak_check"),
            engine = failingEngine
        )
        val failed = failingService.sendSms("0341234567", "Test fail", extraSecrets = listOf("918273"))
        assertEquals(DeliveryStatus.FAILED, failed.status)
        assertFalse(failed.errorSummary.contains("mapi_secret_leak_check"))
        assertTrue(failed.errorSummary.contains("[REDACTED]"))
        failingService.close()

        val otpEchoEngine = MockEngine {
            respond(
                content = """{"status":false,"message":"Rejected payload containing 918273 and mapi_secret_leak_check"}""",
                status = HttpStatusCode.BadRequest,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }
        val otpEchoService = SmsNotificationService(
            config = SmsConfig(providerUrl = "https://messaging.mapi.mg/api", apiKey = "mapi_secret_leak_check"),
            engine = otpEchoEngine
        )
        val otpEchoFailed = otpEchoService.sendSms("0341234567", "Code 918273", extraSecrets = listOf("918273"))
        assertEquals(DeliveryStatus.FAILED, otpEchoFailed.status)
        assertFalse(otpEchoFailed.errorSummary.contains("918273"))
        assertFalse(otpEchoFailed.errorSummary.contains("mapi_secret_leak_check"))
        otpEchoService.close()

        val networkErrorEngine = MockEngine { throw IOException("Connection timed out for mapi_secret_leak_check") }
        val networkErrorService = SmsNotificationService(
            config = SmsConfig(providerUrl = "https://messaging.mapi.mg/api", apiKey = "mapi_secret_leak_check"),
            engine = networkErrorEngine
        )
        val netFailed = networkErrorService.sendSms("0341234567", "Timeout test")
        assertEquals(DeliveryStatus.FAILED, netFailed.status)
        assertFalse(netFailed.errorSummary.contains("mapi_secret_leak_check"))
        networkErrorService.close()
    }

    @Test
    fun `EmailNotificationService builds STARTTLS properties with timeouts, sends MimeMessage, and redacts password and OTP on error`() {
        var sentMessage: MimeMessage? = null
        val fakeAdapter = object : SmtpTransportAdapter {
            override fun send(message: MimeMessage, username: String, password: String) {
                sentMessage = message
            }
        }
        val config = SmtpConfig(
            host = "smtp.madaimmo.mg",
            port = 587,
            user = "no-reply@madaimmo.mg",
            password = "super_smtp_password",
            from = "no-reply@madaimmo.mg",
            startTls = true,
            ssl = false,
            timeoutMs = 7_500
        )
        val service = EmailNotificationService(config, fakeAdapter)
        val props = service.buildMailProperties()
        assertEquals("smtp.madaimmo.mg", props.getProperty("mail.smtp.host"))
        assertEquals("587", props.getProperty("mail.smtp.port"))
        assertEquals("true", props.getProperty("mail.smtp.auth"))
        assertEquals("true", props.getProperty("mail.smtp.starttls.enable"))
        assertEquals("7500", props.getProperty("mail.smtp.connectiontimeout"))
        assertEquals("7500", props.getProperty("mail.smtp.timeout"))
        assertEquals("7500", props.getProperty("mail.smtp.writetimeout"))

        val ok = service.sendEmail("client@mada.mg", "Code OTP MadaImmo", "Votre code est 654321", extraSecrets = listOf("654321"))
        assertEquals(DeliveryStatus.SENT, ok.status)
        assertEquals("Code OTP MadaImmo", sentMessage?.subject)
        assertTrue(ok.recipientMasked.startsWith("cl***@mada.mg"))

        val errorService = EmailNotificationService(
            config,
            object : SmtpTransportAdapter {
                override fun send(message: MimeMessage, username: String, password: String) {
                    throw IllegalStateException("Auth failed for super_smtp_password with OTP 654321")
                }
            }
        )
        val failed = errorService.sendEmail("client@mada.mg", "Test", "Body", extraSecrets = listOf("654321"))
        assertEquals(DeliveryStatus.FAILED, failed.status)
        assertFalse(failed.errorSummary.contains("super_smtp_password"))
        assertFalse(failed.errorSummary.contains("654321"))
        assertTrue(failed.errorSummary.contains("[REDACTED]"))

        val unconfigured = EmailNotificationService(SmtpConfig())
        assertEquals(DeliveryStatus.SKIPPED_UNCONFIGURED, unconfigured.sendEmail("a@b.mg", "S", "B").status)
    }

    @Test
    fun `PushNotificationService handles SENT, TOKEN_INVALID, deduplication, and unconfigured adapter`() {
        val adapter = object : FcmSenderAdapter {
            override fun isReady(): Boolean = true
            override fun sendBatch(messages: List<PushTargetMessage>): List<ChannelDeliveryResult> {
                return messages.map { target ->
                    if (target.token == "dead-token-123456789") {
                        ChannelDeliveryResult(
                            channel = DeliveryChannel.PUSH,
                            status = DeliveryStatus.TOKEN_INVALID,
                            recipientMasked = RecipientMasker.maskToken(target.token),
                            errorSummary = "UNREGISTERED",
                            invalidatedToken = target.token
                        )
                    } else {
                        ChannelDeliveryResult(
                            channel = DeliveryChannel.PUSH,
                            status = DeliveryStatus.SENT,
                            recipientMasked = RecipientMasker.maskToken(target.token),
                            providerMessageId = "projects/mada/messages/1"
                        )
                    }
                }
            }
        }
        val pushService = PushNotificationService(adapter)
        val results = pushService.sendToTokens(
            tokens = listOf("live-token-123456789", "live-token-123456789", "  ", "dead-token-123456789"),
            title = "Visite confirmée",
            body = "Votre visite est confirmée"
        )
        assertEquals(2, results.size)
        assertEquals(DeliveryStatus.SENT, results[0].status)
        assertNull(results[0].invalidatedToken)
        assertEquals(DeliveryStatus.TOKEN_INVALID, results[1].status)
        assertEquals("dead-token-123456789", results[1].invalidatedToken)

        val unconfigured = PushNotificationService(object : FcmSenderAdapter {
            override fun isReady(): Boolean = false
            override fun sendBatch(messages: List<PushTargetMessage>) = emptyList<ChannelDeliveryResult>()
        })
        val skipped = unconfigured.sendToTokens(listOf("live-token-123456789"), "T", "B")
        assertEquals(1, skipped.size)
        assertEquals(DeliveryStatus.SKIPPED_UNCONFIGURED, skipped[0].status)
    }

    @Test
    fun `AppConfig reads messaging defaults, Mapi SMS base URL, and clamps timeouts`() {
        val cfg = AppConfig.fromConfig(
            MapApplicationConfig(
                "madaimmo.environment" to "test",
                "madaimmo.messaging.smtp.host" to "smtp.test.mg",
                "madaimmo.messaging.smtp.from" to "no-reply@test.mg",
                "madaimmo.messaging.smtp.timeoutMs" to "500",
                "madaimmo.messaging.sms.apiKey" to "mapi-test-key",
                "madaimmo.messaging.sms.timeoutMs" to "99000"
            )
        )
        assertEquals("https://messaging.mapi.mg/api", cfg.messaging.sms.providerUrl)
        assertEquals(2_000, cfg.messaging.smtp.timeoutMs)
        assertEquals(30_000L, cfg.messaging.sms.timeoutMs)
        assertTrue(cfg.messaging.smtpConfigured)
        assertTrue(cfg.messaging.smsConfigured)
        assertFalse(cfg.messaging.fcmConfigured)
    }

    @Test
    fun `FCM token, email verification, offline logout replay, and admin notification logs routes enforce auth and RBAC`(@TempDir tempDir: Path) = testApplication {
        val jwtConfig = JwtConfig(
            secret = "test_secret_key_for_madaimmo_jwt_signing_at_least_32_bytes",
            issuer = "madaimmo-test",
            audience = "madaimmo-test-clients",
            accessTtlMinutes = 15,
            refreshTtlDays = 7
        )
        val jwtService = JwtService(jwtConfig)
        val config = AppConfig(
            environment = "test",
            port = 8080,
            database = DatabaseConfig("jdbc:postgresql://localhost:5432/madaimmo", "org.postgresql.Driver", "u", "p", 2),
            jwt = jwtConfig,
            storage = StorageConfig(uploadDir = tempDir.toString(), maxFileSizeBytes = 5L * 1024L * 1024L),
            messaging = ExternalMessagingConfig(smtpConfigured = true, fcmConfigured = false, smsConfigured = true)
        )
        var capturedLogoutRequest: LogoutRequestDto? = null
        var capturedLogoutPrincipal: AuthPrincipal? = null
        val authStub = object : AuthAndUserService {
            override fun log(
                userId: Long?, userEmail: String?, userRole: String?, action: String, resource: String,
                statusCode: Int, details: String, isThreat: Boolean, ipAddress: String?, userAgent: String?
            ) = Unit
            override fun isUserActive(userId: Long) = true
            override fun register(request: RegisterRequestDto, ipAddress: String?, userAgent: String?) = error("unused")
            override fun login(request: LoginRequestDto, ipAddress: String?, userAgent: String?) = error("unused")
            override fun refresh(request: RefreshTokenRequestDto, ipAddress: String?, userAgent: String?) = error("unused")
            override fun logout(principal: AuthPrincipal?, request: LogoutRequestDto?) {
                capturedLogoutPrincipal = principal
                capturedLogoutRequest = request
            }
            override fun requestPasswordReset(request: PasswordResetRequestDto) = MessageResponseDto("ok")
            override fun resetPassword(request: PasswordResetConfirmDto) = MessageResponseDto("ok")
            override fun changePassword(principal: AuthPrincipal, request: ChangePasswordRequestDto) = MessageResponseDto("ok")
            override fun getProfile(principal: AuthPrincipal) = error("unused")
            override fun updateProfile(principal: AuthPrincipal, request: ProfileUpdateRequestDto) = error("unused")
            override fun listOwners() = emptyList<OwnerSummaryDto>()
            override fun listUsers(principal: AuthPrincipal) = emptyList<UserDto>()
            override fun adminCreateUser(principal: AuthPrincipal, request: AdminCreateUserRequestDto) = error("unused")
            override fun adminApproveUser(principal: AuthPrincipal, targetUserId: Long) = error("unused")
            override fun adminRejectUser(principal: AuthPrincipal, targetUserId: Long) = error("unused")
            override fun adminChangeUserRole(principal: AuthPrincipal, targetUserId: Long, request: AdminChangeRoleRequestDto) = error("unused")
            override fun adminSetSuspended(principal: AuthPrincipal, targetUserId: Long, request: AdminSuspendRequestDto) = error("unused")
            override fun adminDeleteUser(principal: AuthPrincipal, targetUserId: Long) = MessageResponseDto("ok")
            override fun submitKycDocument(principal: AuthPrincipal, request: KycUploadRequestDto) = error("unused")
            override fun listKycDocuments(principal: AuthPrincipal, targetUserId: Long?) = emptyList<IdentityDocumentDto>()
            override fun downloadKycDocument(principal: AuthPrincipal, docId: Long) = error("unused")
            override fun reviewKycDocument(principal: AuthPrincipal, docId: Long, request: KycReviewRequestDto) = error("unused")
            override fun listIdentityReviewLogs(principal: AuthPrincipal, targetUserId: Long?) = emptyList<IdentityReviewLogDto>()
            override fun listSecurityLogs(principal: AuthPrincipal, threatsOnly: Boolean, limit: Int) = emptyList<SecurityAuditLogDto>()
            override fun listAgencies() = emptyList<AgencyDto>()

            override fun requestEmailVerification(principal: AuthPrincipal?, request: EmailVerificationRequestDto): MessageResponseDto =
                MessageResponseDto("Code de vérification envoyé vers ${request.email ?: principal?.email}")

            override fun confirmEmailVerification(request: EmailVerificationConfirmDto): MessageResponseDto =
                MessageResponseDto("Email confirmé (${request.email})")

            override fun registerFcmToken(principal: AuthPrincipal, request: FcmTokenRegisterRequestDto): FcmTokenResponseDto =
                FcmTokenResponseDto(
                    id = 99L,
                    userId = principal.userId,
                    platform = request.platform,
                    deviceId = request.deviceId,
                    isActive = true,
                    lastSeenAtMillis = 123456L
                )

            override fun deleteFcmToken(principal: AuthPrincipal, request: FcmTokenDeleteRequestDto?): MessageResponseDto =
                MessageResponseDto("Jeton FCM désactivé")

            override fun listNotificationDeliveryLogs(principal: AuthPrincipal, limit: Int): List<NotificationDeliveryLogDto> {
                if (principal.role != "ADMIN") {
                    throw com.madaimmo.backend.config.ForbiddenException("Admin only")
                }
                return listOf(
                    NotificationDeliveryLogDto(
                        id = 1L,
                        userId = 10L,
                        channel = "SMS",
                        eventType = "EMAIL_VERIFICATION",
                        recipientMasked = "+261***67",
                        status = "SENT",
                        providerMessageId = "mapi-1",
                        errorSummary = "",
                        createdAtMillis = 123456L
                    )
                )
            }
        }

        fun <T : Any> stubService(clazz: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            return java.lang.reflect.Proxy.newProxyInstance(
                clazz.classLoader,
                arrayOf(clazz)
            ) { _, method, _ -> error("Unexpected call to ${clazz.simpleName}.${method.name}") } as T
        }
        val services = BackendServices(
            authAndUserService = authStub,
            propertyService = stubService(PropertyService::class.java),
            interactionService = stubService(InteractionService::class.java),
            financeService = stubService(FinanceService::class.java),
            legalGeoAnalyticsService = stubService(LegalGeoAnalyticsService::class.java)
        )

        application {
            module(configOverride = config, skipDatabaseInit = true, servicesOverride = services)
        }

        val healthRes = client.get("/api/v1/health")
        val health = json.decodeFromString<HealthResponse>(healthRes.bodyAsText())
        assertTrue(health.messaging.smtpConfigured)
        assertTrue(health.messaging.smsConfigured)
        assertFalse(health.messaging.fcmConfigured)

        // Unauthenticated FCM registration -> 401
        assertEquals(
            HttpStatusCode.Unauthorized,
            client.post("/api/v1/users/me/fcm-token") {
                contentType(ContentType.Application.Json)
                setBody("""{"fcmToken":"token_123456789012345","deviceId":"dev-1","platform":"ANDROID"}""")
            }.status
        )

        // Unauthenticated offline logout replay forwards refreshToken + fcmToken + deviceId
        val offlineLogout = client.post("/api/v1/auth/logout") {
            contentType(ContentType.Application.Json)
            setBody("""{"refreshToken":"offline_refresh_tok","fcmToken":"token_123456789012345","deviceId":"dev-1"}""")
        }
        assertEquals(HttpStatusCode.OK, offlineLogout.status)
        assertNull(capturedLogoutPrincipal)
        assertEquals("offline_refresh_tok", capturedLogoutRequest?.refreshToken)
        assertEquals("token_123456789012345", capturedLogoutRequest?.fcmToken)
        assertEquals("dev-1", capturedLogoutRequest?.deviceId)

        val (userToken, _) = jwtService.generateAccessToken(10L, "user@mada.mg", "USER", "ACTIVE", "User")
        val fcmCreate = client.post("/api/v1/users/me/fcm-token") {
            header(HttpHeaders.Authorization, "Bearer $userToken")
            contentType(ContentType.Application.Json)
            setBody("""{"fcmToken":"token_123456789012345","deviceId":"dev-1","platform":"ANDROID"}""")
        }
        assertEquals(HttpStatusCode.OK, fcmCreate.status)
        val fcmDto = json.decodeFromString<FcmTokenResponseDto>(fcmCreate.bodyAsText())
        assertEquals(99L, fcmDto.id)
        assertEquals("ANDROID", fcmDto.platform)

        val fcmDelete = client.delete("/api/v1/users/me/fcm-token") {
            header(HttpHeaders.Authorization, "Bearer $userToken")
            contentType(ContentType.Application.Json)
            setBody("""{"fcmToken":"token_123456789012345","deviceId":"dev-1"}""")
        }
        assertEquals(HttpStatusCode.OK, fcmDelete.status)

        val reqOtp = client.post("/api/v1/auth/verify-email/request") {
            header(HttpHeaders.Authorization, "Bearer $userToken")
            contentType(ContentType.Application.Json)
            setBody("""{"email":"user@mada.mg"}""")
        }
        assertEquals(HttpStatusCode.OK, reqOtp.status)

        val confirmOtp = client.post("/api/v1/auth/verify-email/confirm") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"user@mada.mg","code":"123456"}""")
        }
        assertEquals(HttpStatusCode.OK, confirmOtp.status)

        // Non-admin blocked from notification logs -> 403
        val nonAdminLogs = client.get("/api/v1/admin/notification-logs") {
            header(HttpHeaders.Authorization, "Bearer $userToken")
        }
        assertEquals(HttpStatusCode.Forbidden, nonAdminLogs.status)

        // Admin receives masked logs -> 200
        val (adminToken, _) = jwtService.generateAccessToken(1L, "admin@mada.mg", "ADMIN", "ACTIVE", "Admin")
        val adminLogs = client.get("/api/v1/admin/notification-logs") {
            header(HttpHeaders.Authorization, "Bearer $adminToken")
        }
        assertEquals(HttpStatusCode.OK, adminLogs.status)
        val logs = json.decodeFromString<List<NotificationDeliveryLogDto>>(adminLogs.bodyAsText())
        assertEquals(1, logs.size)
        assertEquals("+261***67", logs[0].recipientMasked)
    }
}
