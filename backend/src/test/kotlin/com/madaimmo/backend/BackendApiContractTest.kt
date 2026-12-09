package com.madaimmo.backend

import com.madaimmo.backend.config.AppConfig
import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.config.DatabaseConfig
import com.madaimmo.backend.config.JwtConfig
import com.madaimmo.backend.config.StorageConfig
import com.madaimmo.backend.models.dto.*
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.security.JwtService
import com.madaimmo.backend.security.PasswordHasher
import com.madaimmo.backend.security.PrivateFileStorage
import com.madaimmo.backend.services.*
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.math.BigDecimal
import java.nio.file.Path

class BackendApiContractTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun testConfig(tempDir: Path): AppConfig = AppConfig(
        environment = "test",
        port = 8080,
        database = DatabaseConfig("jdbc:postgresql://localhost:5432/madaimmo", "org.postgresql.Driver", "u", "p", 2),
        jwt = JwtConfig(
            secret = "test_secret_key_for_madaimmo_jwt_signing_at_least_32_bytes",
            issuer = "madaimmo-test",
            audience = "madaimmo-test-clients",
            accessTtlMinutes = 15,
            refreshTtlDays = 7
        ),
        storage = StorageConfig(uploadDir = tempDir.toString(), maxFileSizeBytes = 5L * 1024L * 1024L),
        corsAllowedOrigins = listOf("http://localhost:8080")
    )

    @Test
    fun `password hasher uses argon2id and rejects wrong password`() {
        val hash = PasswordHasher.hashPassword("MadaImmo@2026!")
        assertTrue(hash.startsWith("\$argon2id\$"))
        assertTrue(PasswordHasher.verifyPassword("MadaImmo@2026!", hash))
        assertFalse(PasswordHasher.verifyPassword("WrongPassword", hash))
    }

    @Test
    fun `production config rejects placeholder or short jwt secret`() {
        val cfg = MapApplicationConfig(
            "madaimmo.environment" to "production",
            "madaimmo.jwt.secret" to "change_me_in_production_minimum_32_chars"
        )
        assertThrows(IllegalStateException::class.java) {
            AppConfig.fromConfig(cfg)
        }

        val shortCfg = MapApplicationConfig(
            "madaimmo.environment" to "production",
            "madaimmo.jwt.secret" to "short"
        )
        assertThrows(IllegalStateException::class.java) {
            AppConfig.fromConfig(shortCfg)
        }
    }

    @Test
    fun `private file storage validates magic bytes and prevents path traversal`(@TempDir tempDir: Path) {
        val storage = PrivateFileStorage(tempDir.toString(), maxFileSizeBytes = 1024 * 1024)
        val validPdf = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".toByteArray()
        val stored = storage.storePrivateDocument("kyc/user_1", "../../../evil.pdf", validPdf)

        assertFalse(stored.relativePath.contains(".."))
        assertEquals("application/pdf", stored.mimeType)
        assertEquals(64, stored.sha256Checksum.length)
        assertNotNull(storage.readPrivateFile(stored.relativePath))
        assertNull(storage.readPrivateFile("../../etc/passwd"))

        assertThrows(BadRequestException::class.java) {
            storage.storePrivateDocument("kyc/user_1", "script.sh", "#!/bin/sh\nrm -rf /".toByteArray())
        }
    }

    @Test
    fun `madagascar geo validator allows valid coords and null pair, rejects paris or half pair`() {
        MadagascarGeoValidator.validateCoordinates(null, null)
        MadagascarGeoValidator.validateCoordinates(-18.8792, 47.5079)

        assertThrows(BadRequestException::class.java) {
            MadagascarGeoValidator.validateCoordinates(-18.8792, null)
        }
        assertThrows(BadRequestException::class.java) {
            MadagascarGeoValidator.validateCoordinates(48.8566, 2.3522)
        }
    }

    @Test
    fun `money math commission split uses BigDecimal HALF_UP with zero cent drift`() {
        val total = MoneyMath.percentOf(MoneyMath.money(123_456.78), BigDecimal("5.00"))
        val (agent, platform) = MoneyMath.splitCommission(total, BigDecimal("70.00"))
        assertEquals(total, agent.add(platform))
    }

    @Test
    fun `http routes enforce 401 unauthorized and 403 rbac boundaries with real jwt`(@TempDir tempDir: Path) = testApplication {
        val config = testConfig(tempDir)
        val jwtService = JwtService(config.jwt)
        val stubServices = buildStubServices(jwtService, tempDir)

        application {
            module(configOverride = config, skipDatabaseInit = true, servicesOverride = stubServices)
        }

        // Unauthenticated requests to protected resources -> 401 JSON
        val unauthMe = client.get("/api/v1/users/me")
        assertEquals(HttpStatusCode.Unauthorized, unauthMe.status)
        assertEquals("UNAUTHORIZED", json.decodeFromString<ApiErrorResponse>(unauthMe.bodyAsText()).error)

        val unauthContracts = client.get("/api/v1/contracts")
        assertEquals(HttpStatusCode.Unauthorized, unauthContracts.status)

        // Authenticated USER cannot call ADMIN or OWNER analytics endpoints -> 403 Forbidden
        val (userToken, _) = jwtService.generateAccessToken(10L, "client@mada.mg", "USER", "ACTIVE", "Client Test")
        val userAdminRes = client.get("/api/v1/admin/users") {
            header(HttpHeaders.Authorization, "Bearer $userToken")
        }
        assertEquals(HttpStatusCode.Forbidden, userAdminRes.status)
        assertEquals("FORBIDDEN", json.decodeFromString<ApiErrorResponse>(userAdminRes.bodyAsText()).error)

        val userAnalytics = client.get("/api/v1/analytics/admin") {
            header(HttpHeaders.Authorization, "Bearer $userToken")
        }
        assertEquals(HttpStatusCode.Forbidden, userAnalytics.status)

        // Authenticated ADMIN can access /admin/users -> 200
        val (adminToken, _) = jwtService.generateAccessToken(1L, "admin@mada.mg", "ADMIN", "ACTIVE", "Admin Test")
        val adminRes = client.get("/api/v1/admin/users") {
            header(HttpHeaders.Authorization, "Bearer $adminToken")
        }
        assertEquals(HttpStatusCode.OK, adminRes.status)

        // AGENT creating property without ownerId -> propagated BadRequest 400
        val (agentToken, _) = jwtService.generateAccessToken(5L, "agent@mada.mg", "AGENT", "ACTIVE", "Agent Test")
        val badCreate = client.post("/api/v1/properties") {
            header(HttpHeaders.Authorization, "Bearer $agentToken")
            contentType(ContentType.Application.Json)
            setBody("""{"title":"Villa Ivandry","description":"Test villa","price":500000000,"propertyType":"VILLA","transactionType":"SALE"}""")
        }
        assertEquals(HttpStatusCode.BadRequest, badCreate.status)
        assertEquals("BAD_REQUEST", json.decodeFromString<ApiErrorResponse>(badCreate.bodyAsText()).error)
    }

    private fun buildStubServices(jwtService: JwtService, tempDir: Path): BackendServices {
        val authStub = object : AuthAndUserService {
            override fun log(
                userId: Long?, userEmail: String?, userRole: String?, action: String, resource: String,
                statusCode: Int, details: String, isThreat: Boolean, ipAddress: String?, userAgent: String?
            ) = Unit
            override fun isUserActive(userId: Long) = true
            override fun register(request: RegisterRequestDto, ipAddress: String?, userAgent: String?) = error("unused")
            override fun login(request: LoginRequestDto, ipAddress: String?, userAgent: String?): AuthResponseDto {
                val (token, exp) = jwtService.generateAccessToken(10L, request.email, "USER", "ACTIVE", "Client Test")
                return AuthResponseDto(
                    user = UserDto(
                        id = 10L,
                        firstName = "Client",
                        lastName = "Test",
                        email = request.email,
                        role = "USER",
                        accountStatus = "ACTIVE",
                        createdAtMillis = 1L,
                        updatedAtMillis = 1L
                    ),
                    tokens = AuthTokensDto(accessToken = token, refreshToken = "refresh", expiresIn = exp)
                )
            }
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
            override fun listOwners(): List<OwnerSummaryDto> = emptyList()
            override fun listUsers(principal: AuthPrincipal): List<UserDto> = listOf(getProfile(principal))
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

        val propStub = object : PropertyService {
            override fun searchProperties(
                principal: AuthPrincipal?, query: String?, city: String?, commune: String?, fokontany: String?,
                quartier: String?, region: String?, category: String?, propertyType: String?, transactionType: String?,
                status: String?, maxPrice: Double?, minBedrooms: Int?, hasParking: Boolean?, minLat: Double?,
                maxLat: Double?, minLng: Double?, maxLng: Double?, limit: Int
            ) = emptyList<PropertyDto>()
            override fun listMyProperties(principal: AuthPrincipal) = emptyList<PropertyDto>()
            override fun getPropertyById(principal: AuthPrincipal?, propertyId: Long, recordView: Boolean) = error("unused")
            override fun createProperty(principal: AuthPrincipal, request: CreatePropertyRequestDto): PropertyDto {
                if (principal.role == "AGENT" && request.ownerId == null) {
                    throw BadRequestException("Un agent doit spécifier le propriétaire.")
                }
                error("unused")
            }
            override fun updateProperty(principal: AuthPrincipal, propertyId: Long, request: UpdatePropertyRequestDto) = error("unused")
            override fun moderateProperty(principal: AuthPrincipal, propertyId: Long, request: ModeratePropertyRequestDto) = error("unused")
            override fun archiveProperty(principal: AuthPrincipal, propertyId: Long, request: PropertyArchiveRequestDto) = error("unused")
            override fun reactivateProperty(principal: AuthPrincipal, propertyId: Long, request: ReactivatePropertyRequestDto) = error("unused")
            override fun deleteProperty(principal: AuthPrincipal, propertyId: Long) = MessageResponseDto("ok")
            override fun listPropertyChangeLogs(principal: AuthPrincipal, propertyId: Long) = emptyList<PropertyChangeLogDto>()
        }

        val interactionStub = ExposedInteractionService()
        val financeStub = ExposedFinanceService()
        val legalGeoStub = ExposedLegalGeoAnalyticsService(
            PrivateFileStorage(tempDir.toString()), propStub, interactionStub, financeStub
        )
        return BackendServices(authStub, propStub, interactionStub, financeStub, legalGeoStub)
    }
}
