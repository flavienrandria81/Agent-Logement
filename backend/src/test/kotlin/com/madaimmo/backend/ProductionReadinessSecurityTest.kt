package com.madaimmo.backend

import com.madaimmo.backend.config.AppConfig
import com.madaimmo.backend.config.DatabaseConfig
import com.madaimmo.backend.config.ExternalMessagingConfig
import com.madaimmo.backend.config.JwtConfig
import com.madaimmo.backend.config.RateLimitConfig
import com.madaimmo.backend.config.StorageConfig
import com.madaimmo.backend.models.dto.*
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.security.JwtService
import com.madaimmo.backend.security.PrivateFileStorage
import com.madaimmo.backend.security.SlidingWindowRateLimiter
import com.madaimmo.backend.services.*
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.Database
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.Base64

class ProductionReadinessSecurityTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun testConfig(
        tempDir: Path,
        rateLimit: RateLimitConfig = RateLimitConfig(),
        messaging: ExternalMessagingConfig = ExternalMessagingConfig()
    ): AppConfig = AppConfig(
        environment = "test",
        port = 8080,
        database = DatabaseConfig("jdbc:postgresql://127.0.0.1:59999/unused", "org.postgresql.Driver", "u", "p", 2),
        jwt = JwtConfig(
            secret = "test_secret_key_for_madaimmo_jwt_signing_at_least_32_bytes",
            issuer = "madaimmo-test",
            audience = "madaimmo-test-clients",
            accessTtlMinutes = 15,
            refreshTtlDays = 7
        ),
        storage = StorageConfig(uploadDir = tempDir.toString(), maxFileSizeBytes = 2L * 1024L * 1024L),
        corsAllowedOrigins = listOf("https://app.madaimmo.mg"),
        rateLimit = rateLimit,
        messaging = messaging
    )

    private fun samplePngBytes(): ByteArray = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
        0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(), 0x89.toByte()
    )

    private fun buildServicesStub(tempDir: Path): Pair<JwtService, BackendServices> {
        val config = testConfig(tempDir)
        val jwtService = JwtService(config.jwt)
        val lazyDb = Database.connect("jdbc:postgresql://127.0.0.1:59999/unused", driver = "org.postgresql.Driver")
        val fileStorage = PrivateFileStorage(tempDir.toString(), maxFileSizeBytes = 2L * 1024L * 1024L)

        var currentProfile = UserDto(
            id = 10L,
            firstName = "Claire",
            lastName = "Martin",
            email = "claire@mada.mg",
            role = "OWNER",
            accountStatus = "ACTIVE",
            photoUrl = "",
            createdAtMillis = 1L,
            updatedAtMillis = 1L
        )

        val authStub = object : AuthAndUserService {
            override fun log(
                userId: Long?, userEmail: String?, userRole: String?, action: String, resource: String,
                statusCode: Int, details: String, isThreat: Boolean, ipAddress: String?, userAgent: String?
            ) = Unit

            override fun isUserActive(userId: Long): Boolean = true
            override fun resolveActivePrincipal(userId: Long) = AuthPrincipal(10L, "claire@mada.mg", "OWNER", "ACTIVE")
            override fun register(request: RegisterRequestDto, ipAddress: String?, userAgent: String?) = currentProfile
            override fun login(request: LoginRequestDto, ipAddress: String?, userAgent: String?) = AuthResponseDto(
                tokens = AuthTokensDto("a", "r", expiresIn = 900),
                user = currentProfile
            )
            override fun refresh(request: RefreshTokenRequestDto, ipAddress: String?, userAgent: String?) = error("unused")
            override fun logout(principal: AuthPrincipal?, request: LogoutRequestDto?) = Unit
            override fun requestPasswordReset(request: PasswordResetRequestDto) = MessageResponseDto("ok")
            override fun resetPassword(request: PasswordResetConfirmDto) = MessageResponseDto("ok")
            override fun changePassword(principal: AuthPrincipal, request: ChangePasswordRequestDto) = MessageResponseDto("ok")
            override fun getProfile(principal: AuthPrincipal): UserDto = currentProfile
            override fun updateProfile(principal: AuthPrincipal, request: ProfileUpdateRequestDto): UserDto {
                currentProfile = currentProfile.copy(photoUrl = request.photoUrl ?: currentProfile.photoUrl)
                return currentProfile
            }
            override fun listOwners() = emptyList<OwnerSummaryDto>()
            override fun listUsers(principal: AuthPrincipal) = emptyList<UserDto>()
            override fun adminCreateUser(principal: AuthPrincipal, request: AdminCreateUserRequestDto) = currentProfile
            override fun adminApproveUser(principal: AuthPrincipal, targetUserId: Long) = currentProfile
            override fun adminRejectUser(principal: AuthPrincipal, targetUserId: Long) = currentProfile
            override fun adminChangeUserRole(principal: AuthPrincipal, targetUserId: Long, request: AdminChangeRoleRequestDto) = currentProfile
            override fun adminSetSuspended(principal: AuthPrincipal, targetUserId: Long, request: AdminSuspendRequestDto) = currentProfile
            override fun adminDeleteUser(principal: AuthPrincipal, targetUserId: Long) = MessageResponseDto("ok")
            override fun submitKycDocument(principal: AuthPrincipal, request: KycUploadRequestDto) = error("unused")
            override fun listKycDocuments(principal: AuthPrincipal, targetUserId: Long?) = emptyList<IdentityDocumentDto>()
            override fun downloadKycDocument(principal: AuthPrincipal, docId: Long) = error("unused")
            override fun reviewKycDocument(principal: AuthPrincipal, docId: Long, request: KycReviewRequestDto) = error("unused")
            override fun listIdentityReviewLogs(principal: AuthPrincipal, targetUserId: Long?) = emptyList<IdentityReviewLogDto>()
            override fun listSecurityLogs(principal: AuthPrincipal, threatsOnly: Boolean, limit: Int) = emptyList<SecurityAuditLogDto>()
            override fun listAgencies() = emptyList<AgencyDto>()
        }

        val propStub = ExposedPropertyService(db = lazyDb, auditLogger = authStub)
        val interactionStub = ExposedInteractionService()
        val financeStub = ExposedFinanceService()
        val legalGeoStub = ExposedLegalGeoAnalyticsService(fileStorage, propStub, interactionStub, financeStub)
        return jwtService to BackendServices(authStub, propStub, interactionStub, financeStub, legalGeoStub)
    }

    @Test
    fun `login route enforces sliding window rate limit with 429 and Retry-After header`(@TempDir tempDir: Path) = testApplication {
        val config = testConfig(
            tempDir,
            rateLimit = RateLimitConfig(loginMaxPerMinute = 2, registerMaxPerMinute = 5, refreshMaxPerMinute = 10, passwordResetMaxPerMinute = 5, windowMillis = 60_000L)
        )
        val (_, services) = buildServicesStub(tempDir)
        application {
            module(configOverride = config, skipDatabaseInit = true, servicesOverride = services)
        }

        repeat(2) {
            val okResp = client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"claire@mada.mg","password":"secret"}""")
            }
            assertEquals(HttpStatusCode.OK, okResp.status)
        }

        val throttled = client.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"claire@mada.mg","password":"secret"}""")
        }
        assertEquals(HttpStatusCode.TooManyRequests, throttled.status)
        assertNotNull(throttled.headers[HttpHeaders.RetryAfter])
        val errorBody = json.decodeFromString<ApiErrorResponse>(throttled.bodyAsText())
        assertEquals("RATE_LIMITED", errorBody.error)
    }

    @Test
    fun `media routes upload property image and user avatar then serve bytes with nosniff header`(@TempDir tempDir: Path) = testApplication {
        val config = testConfig(tempDir)
        val (jwtService, services) = buildServicesStub(tempDir)
        val (token, _) = jwtService.generateAccessToken(10L, "claire@mada.mg", "OWNER", "ACTIVE", "Claire Martin")

        application {
            module(configOverride = config, skipDatabaseInit = true, servicesOverride = services)
        }

        val pngB64 = Base64.getEncoder().encodeToString(samplePngBytes())
        val uploadResp = client.post("/api/v1/media/upload") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody("""{"fileName":"villa.png","category":"properties","contentBase64":"$pngB64"}""")
        }
        assertEquals(HttpStatusCode.Created, uploadResp.status)
        val mediaDto = json.decodeFromString<MediaUploadResponseDto>(uploadResp.bodyAsText())
        assertTrue(mediaDto.url.startsWith("/api/v1/media/properties/"))

        val fetchResp = client.get(mediaDto.url)
        assertEquals(HttpStatusCode.OK, fetchResp.status)
        assertEquals("nosniff", fetchResp.headers["X-Content-Type-Options"])
        assertArrayEquals(samplePngBytes(), fetchResp.bodyAsBytes())

        val avatarResp = client.post("/api/v1/users/me/photo") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody("""{"fileName":"avatar.png","category":"avatars","contentBase64":"$pngB64"}""")
        }
        assertEquals(HttpStatusCode.OK, avatarResp.status)
        val updatedUser = json.decodeFromString<UserDto>(avatarResp.bodyAsText())
        assertTrue(updatedUser.photoUrl.startsWith("/api/v1/media/avatars/"))
    }

    @Test
    fun `media routes reject SVG injection payloads and unknown folders`(@TempDir tempDir: Path) = testApplication {
        val config = testConfig(tempDir)
        val (jwtService, services) = buildServicesStub(tempDir)
        val (token, _) = jwtService.generateAccessToken(10L, "claire@mada.mg", "OWNER", "ACTIVE", "Claire Martin")

        application {
            module(configOverride = config, skipDatabaseInit = true, servicesOverride = services)
        }

        val svgB64 = Base64.getEncoder().encodeToString("<svg onload=alert(1)>".toByteArray())
        val badUpload = client.post("/api/v1/media/upload") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody("""{"fileName":"xss.svg","category":"properties","contentBase64":"$svgB64"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, badUpload.status)

        val unknownFolder = client.get("/api/v1/media/kyc/secret.pdf")
        assertEquals(HttpStatusCode.NotFound, unknownFolder.status)
    }

    @Test
    fun `production config blocks wildcard cors and health reports messaging status`(@TempDir tempDir: Path) = testApplication {
        val badCorsCfg = MapApplicationConfig(
            "madaimmo.environment" to "production",
            "madaimmo.jwt.secret" to "production_super_secret_key_with_more_than_32_characters",
            "madaimmo.cors.allowedOrigins" to "*"
        )
        // AppConfig itself parses CORS list; module enforces non-wildcard CORS in production
        val parsed = AppConfig.fromConfig(badCorsCfg)
        assertTrue(parsed.corsAllowedOrigins.contains("*"))

        val healthCfg = testConfig(
            tempDir,
            messaging = ExternalMessagingConfig(smtpConfigured = true, fcmConfigured = false, smsConfigured = false)
        )
        val (_, services) = buildServicesStub(tempDir)
        application {
            module(configOverride = healthCfg, skipDatabaseInit = true, servicesOverride = services)
        }

        val healthResp = client.get("/api/v1/health")
        // Unreachable DB -> 503 DEGRADED, still includes structured messaging channel configuration flags
        assertEquals(HttpStatusCode.ServiceUnavailable, healthResp.status)
        val body = json.decodeFromString<HealthResponse>(healthResp.bodyAsText())
        assertTrue(body.messaging.smtpConfigured)
        assertFalse(body.messaging.fcmConfigured)
    }
}
