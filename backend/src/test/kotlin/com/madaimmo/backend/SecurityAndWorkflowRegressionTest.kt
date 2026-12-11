package com.madaimmo.backend

import com.madaimmo.backend.config.AppConfig
import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.config.ConflictException
import com.madaimmo.backend.config.DatabaseConfig
import com.madaimmo.backend.config.JwtConfig
import com.madaimmo.backend.config.StorageConfig
import com.madaimmo.backend.models.dto.*
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.security.JwtService
import com.madaimmo.backend.security.PrivateFileStorage
import com.madaimmo.backend.services.*
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.Database
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.Base64

class SecurityAndWorkflowRegressionTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun testConfig(tempDir: Path): AppConfig = AppConfig(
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
        storage = StorageConfig(uploadDir = tempDir.toString(), maxFileSizeBytes = 1024L),
        corsAllowedOrigins = listOf("http://localhost:8080")
    )

    @Test
    fun `private file storage rejects oversized base64 payloads before decoding`(@TempDir tempDir: Path) {
        val storage = PrivateFileStorage(tempDir.toString(), maxFileSizeBytes = 64L)
        val oversized = Base64.getEncoder().encodeToString(ByteArray(256) { 0x41 })
        assertThrows(BadRequestException::class.java) {
            storage.decodeBase64WithinLimit(oversized)
        }

        val validPdf = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".toByteArray()
        val validB64 = Base64.getEncoder().encodeToString(validPdf)
        assertArrayEquals(validPdf, storage.decodeBase64WithinLimit(validB64))
    }

    @Test
    fun `live principal resolution overrides stale JWT role and blocks demoted or rejected accounts`(@TempDir tempDir: Path) = testApplication {
        val config = testConfig(tempDir)
        val jwtService = JwtService(config.jwt)

        // User 42 previously received an ACTIVE AGENT JWT before being demoted to USER / SUSPENDED in DB.
        val (staleAgentToken, _) = jwtService.generateAccessToken(
            userId = 42L,
            email = "demoted@mada.mg",
            role = "AGENT",
            accountStatus = "ACTIVE",
            fullName = "Ex Agent"
        )
        var currentLivePrincipal = AuthPrincipal(
            userId = 42L,
            email = "demoted@mada.mg",
            role = "USER",
            accountStatus = "ACTIVE"
        )

        val services = buildRegressionServices(jwtService, tempDir) { userId ->
            if (userId == 42L) currentLivePrincipal else null
        }

        application {
            module(configOverride = config, skipDatabaseInit = true, servicesOverride = services)
        }

        // Demoted to USER -> AGENT-only route must immediately reject 403 even with valid unexpired AGENT JWT
        val demotedAttempt = client.get("/api/v1/properties/mine") {
            header(HttpHeaders.Authorization, "Bearer $staleAgentToken")
        }
        assertEquals(HttpStatusCode.Forbidden, demotedAttempt.status)
        assertEquals("FORBIDDEN", json.decodeFromString<ApiErrorResponse>(demotedAttempt.bodyAsText()).error)

        // Rejected user -> active check rejects token with 401
        currentLivePrincipal = AuthPrincipal(
            userId = 42L,
            email = "demoted@mada.mg",
            role = "AGENT",
            accountStatus = "REJECTED"
        )
        val rejectedAttempt = client.get("/api/v1/properties/mine") {
            header(HttpHeaders.Authorization, "Bearer $staleAgentToken")
        }
        assertEquals(HttpStatusCode.Unauthorized, rejectedAttempt.status)
    }

    @Test
    fun `property service rejects unsafe image URI schemes before persistence`(@TempDir tempDir: Path) {
        val lazyDb = Database.connect("jdbc:postgresql://127.0.0.1:59999/unused", driver = "org.postgresql.Driver")
        val service = ExposedPropertyService(db = lazyDb, auditLogger = com.madaimmo.backend.security.NoOpSecurityAuditLogger)
        val owner = AuthPrincipal(userId = 1L, email = "owner@mada.mg", role = "OWNER", accountStatus = "ACTIVE")

        assertThrows(BadRequestException::class.java) {
            service.createProperty(
                principal = owner,
                request = CreatePropertyRequestDto(
                    title = "Villa Ivandry",
                    description = "Test",
                    price = 250_000_000.0,
                    propertyType = "VILLA",
                    transactionType = "SALE",
                    imageUrls = listOf("javascript:alert(1)")
                )
            )
        }

        assertThrows(BadRequestException::class.java) {
            service.createProperty(
                principal = owner,
                request = CreatePropertyRequestDto(
                    title = "Villa Ivandry",
                    description = "Test",
                    price = 250_000_000.0,
                    propertyType = "VILLA",
                    transactionType = "SALE",
                    imageUrls = listOf("data:text/html,<script>alert(1)</script>")
                )
            )
        }
    }

    @Test
    fun `visit lifecycle guardrails block invalid transitions and non-active reschedules`() {
        // Valid transitions
        ExposedInteractionService.validateVisitStatusTransition("PENDING", "ACCEPTED")
        ExposedInteractionService.validateVisitStatusTransition("PENDING", "REJECTED")
        ExposedInteractionService.validateVisitStatusTransition("PENDING", "CANCELLED")
        ExposedInteractionService.validateVisitStatusTransition("ACCEPTED", "COMPLETED")
        ExposedInteractionService.validateVisitStatusTransition("ACCEPTED", "CANCELLED")

        // Terminal statuses cannot transition again
        assertThrows(ConflictException::class.java) {
            ExposedInteractionService.validateVisitStatusTransition("COMPLETED", "CANCELLED")
        }
        assertThrows(ConflictException::class.java) {
            ExposedInteractionService.validateVisitStatusTransition("CANCELLED", "ACCEPTED")
        }
        assertThrows(ConflictException::class.java) {
            ExposedInteractionService.validateVisitStatusTransition("REJECTED", "ACCEPTED")
        }

        // Cannot revert back to PENDING or jump directly from PENDING -> COMPLETED
        assertThrows(BadRequestException::class.java) {
            ExposedInteractionService.validateVisitStatusTransition("ACCEPTED", "PENDING")
        }
        assertThrows(ConflictException::class.java) {
            ExposedInteractionService.validateVisitStatusTransition("PENDING", "COMPLETED")
        }

        // Reschedule guardrails
        ExposedInteractionService.validateVisitReschedulable("PENDING")
        ExposedInteractionService.validateVisitReschedulable("ACCEPTED")
        assertThrows(ConflictException::class.java) {
            ExposedInteractionService.validateVisitReschedulable("COMPLETED")
        }
        assertThrows(ConflictException::class.java) {
            ExposedInteractionService.validateVisitReschedulable("CANCELLED")
        }
        assertThrows(ConflictException::class.java) {
            ExposedInteractionService.validateVisitReschedulable("REJECTED")
        }
    }

    private fun buildRegressionServices(
        jwtService: JwtService,
        tempDir: Path,
        liveResolver: (Long) -> AuthPrincipal?
    ): BackendServices {
        val lazyDb = Database.connect("jdbc:postgresql://127.0.0.1:59999/unused", driver = "org.postgresql.Driver")
        val authStub = object : AuthAndUserService {
            override fun log(
                userId: Long?, userEmail: String?, userRole: String?, action: String, resource: String,
                statusCode: Int, details: String, isThreat: Boolean, ipAddress: String?, userAgent: String?
            ) = Unit
            override fun isUserActive(userId: Long): Boolean {
                val p = liveResolver(userId) ?: return true
                return p.accountStatus !in setOf("SUSPENDED", "REJECTED")
            }
            override fun resolveActivePrincipal(userId: Long): AuthPrincipal? = liveResolver(userId)
            override fun register(request: RegisterRequestDto, ipAddress: String?, userAgent: String?) = error("unused")
            override fun login(request: LoginRequestDto, ipAddress: String?, userAgent: String?) = error("unused")
            override fun refresh(request: RefreshTokenRequestDto, ipAddress: String?, userAgent: String?) = error("unused")
            override fun logout(principal: AuthPrincipal?, request: LogoutRequestDto?) = Unit
            override fun requestPasswordReset(request: PasswordResetRequestDto) = MessageResponseDto("ok")
            override fun resetPassword(request: PasswordResetConfirmDto) = MessageResponseDto("ok")
            override fun changePassword(principal: AuthPrincipal, request: ChangePasswordRequestDto) = MessageResponseDto("ok")
            override fun getProfile(principal: AuthPrincipal) = UserDto(
                id = principal.userId,
                firstName = "User",
                lastName = "Test",
                email = principal.email,
                role = principal.role,
                accountStatus = principal.accountStatus,
                createdAtMillis = 1L,
                updatedAtMillis = 1L
            )
            override fun updateProfile(principal: AuthPrincipal, request: ProfileUpdateRequestDto) = getProfile(principal)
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
        }

        val propStub = ExposedPropertyService(db = lazyDb, auditLogger = authStub)
        val interactionStub = ExposedInteractionService()
        val financeStub = ExposedFinanceService()
        val legalGeoStub = ExposedLegalGeoAnalyticsService(
            PrivateFileStorage(tempDir.toString()), propStub, interactionStub, financeStub
        )
        return BackendServices(authStub, propStub, interactionStub, financeStub, legalGeoStub)
    }
}
