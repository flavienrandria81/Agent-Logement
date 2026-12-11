package com.madaimmo.backend

import com.madaimmo.backend.config.AppConfig
import com.madaimmo.backend.config.DatabaseConfig
import com.madaimmo.backend.config.JwtConfig
import com.madaimmo.backend.config.StorageConfig
import com.madaimmo.backend.models.dto.*
import com.madaimmo.backend.security.PasswordHasher
import io.ktor.client.HttpClient
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import java.nio.file.Path
import java.util.Base64

@Testcontainers(disabledWithoutDocker = true)
class PostgresApiEndToEndTest {

    companion object {
        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer<*> = PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("madaimmo_e2e")
            .withUsername("madaimmo_e2e")
            .withPassword("madaimmo_e2e_pwd")
    }

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `full real estate workflow over postgresql - agent mandate, offer accepted not finalizing, contract, payment, receipt, commission split, zero commission for direct owner, analytics`(
        @TempDir tempDir: Path
    ) = testApplication {
        val config = AppConfig(
            environment = "integration-test",
            port = 8080,
            database = DatabaseConfig(postgres.jdbcUrl, postgres.driverClassName, postgres.username, postgres.password, 4),
            jwt = JwtConfig("pg_e2e_test_secret_32_characters_min", "madaimmo-e2e", "madaimmo-e2e-clients", 30, 7),
            storage = StorageConfig(uploadDir = tempDir.toString(), maxFileSizeBytes = 5L * 1024L * 1024L)
        )

        application {
            module(configOverride = config, skipDatabaseInit = false)
        }

        // 1. Register users: OWNER, AGENT, CLIENT
        val ownerReg = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"firstName":"Rindra","lastName":"Owner","email":"owner1@mada.mg","password":"Password@123","role":"OWNER"}""")
        }
        assertEquals(HttpStatusCode.Created, ownerReg.status)
        val ownerUser = json.decodeFromString<UserDto>(ownerReg.bodyAsText())

        val agentReg = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"firstName":"Miora","lastName":"Agent","email":"agent1@mada.mg","password":"Password@123","role":"AGENT"}""")
        }
        assertEquals(HttpStatusCode.Created, agentReg.status)
        val agentUser = json.decodeFromString<UserDto>(agentReg.bodyAsText())

        val clientReg = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"firstName":"Tiana","lastName":"Client","email":"client1@mada.mg","password":"Password@123","role":"USER"}""")
        }
        assertEquals(HttpStatusCode.Created, clientReg.status)

        val agentToken = json.decodeFromString<AuthResponseDto>(
            client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"agent1@mada.mg","password":"Password@123"}""")
            }.bodyAsText()
        ).tokens.accessToken

        val clientToken = json.decodeFromString<AuthResponseDto>(
            client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"client1@mada.mg","password":"Password@123"}""")
            }.bodyAsText()
        ).tokens.accessToken

        // Newly registered OWNER/AGENT is PENDING_APPROVAL until ADMIN approves
        val blockedCreate = client.post("/api/v1/properties") {
            header(HttpHeaders.Authorization, "Bearer $agentToken")
            contentType(ContentType.Application.Json)
            setBody("""{"ownerId":${ownerUser.id},"title":"Blocked","description":"Pending account","price":1000000,"propertyType":"APARTMENT","transactionType":"RENT"}""")
        }
        assertEquals(HttpStatusCode.Forbidden, blockedCreate.status)

        // Seed ADMIN directly in DB for E2E moderation tests
        val adminEmail = "admin-e2e@mada.mg"
        java.sql.DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password).use { conn ->
            conn.createStatement().use { st ->
                val hash = PasswordHasher.hashPassword("AdminPass@123")
                st.executeUpdate(
                    "INSERT INTO users(first_name, last_name, email, password_hash, role, account_status) " +
                        "VALUES ('Admin','Mada','$adminEmail','$hash','ADMIN','ACTIVE')"
                )
            }
        }
        val adminToken = json.decodeFromString<AuthResponseDto>(
            client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"$adminEmail","password":"AdminPass@123"}""")
            }.bodyAsText()
        ).tokens.accessToken

        // Approve OWNER and AGENT
        assertEquals(HttpStatusCode.OK, client.post("/api/v1/admin/users/${ownerUser.id}/approve") {
            header(HttpHeaders.Authorization, "Bearer $adminToken")
        }.status)
        assertEquals(HttpStatusCode.OK, client.post("/api/v1/admin/users/${agentUser.id}/approve") {
            header(HttpHeaders.Authorization, "Bearer $adminToken")
        }.status)

        val activeAgentToken = json.decodeFromString<AuthResponseDto>(
            client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"agent1@mada.mg","password":"Password@123"}""")
            }.bodyAsText()
        ).tokens.accessToken
        val activeOwnerToken = json.decodeFromString<AuthResponseDto>(
            client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"owner1@mada.mg","password":"Password@123"}""")
            }.bodyAsText()
        ).tokens.accessToken

        // 2. Agent creates property ON BEHALF OF distinct owner (must keep ownerId != managedByAgentId)
        val agentPropRes = client.post("/api/v1/properties") {
            header(HttpHeaders.Authorization, "Bearer $activeAgentToken")
            contentType(ContentType.Application.Json)
            setBody(
                """{"ownerId":${ownerUser.id},"title":"Appartement Ivandry","description":"T3 lumineux","price":2500000,"propertyType":"APARTMENT","transactionType":"RENT","city":"Antananarivo","commune":"Antananarivo Renivohitra","latitude":-18.8792,"longitude":47.5079}"""
            )
        }
        assertEquals(HttpStatusCode.Created, agentPropRes.status)
        val agentProp = json.decodeFromString<PropertyDto>(agentPropRes.bodyAsText())
        assertEquals(ownerUser.id, agentProp.ownerId)
        assertEquals(agentUser.id, agentProp.managedByAgentId)

        // Direct owner creates property without agent
        val ownerPropRes = client.post("/api/v1/properties") {
            header(HttpHeaders.Authorization, "Bearer $activeOwnerToken")
            contentType(ContentType.Application.Json)
            setBody(
                """{"title":"Studio Ankorondrano","description":"Direct owner","price":1000000,"propertyType":"STUDIO","transactionType":"RENT","city":"Antananarivo"}"""
            )
        }
        assertEquals(HttpStatusCode.Created, ownerPropRes.status)
        val ownerProp = json.decodeFromString<PropertyDto>(ownerPropRes.bodyAsText())
        assertNull(ownerProp.managedByAgentId)
        assertNull(ownerProp.latitude)

        // Admin publishes both
        assertEquals(HttpStatusCode.OK, client.post("/api/v1/properties/${agentProp.id}/moderate") {
            header(HttpHeaders.Authorization, "Bearer $adminToken")
            contentType(ContentType.Application.Json)
            setBody("""{"status":"PUBLISHED"}""")
        }.status)
        assertEquals(HttpStatusCode.OK, client.post("/api/v1/properties/${ownerProp.id}/moderate") {
            header(HttpHeaders.Authorization, "Bearer $adminToken")
            contentType(ContentType.Application.Json)
            setBody("""{"status":"PUBLISHED"}""")
        }.status)

        // 3. Client submits offer -> ACCEPTED does NOT finalize property!
        val inqRes = client.post("/api/v1/inquiries") {
            header(HttpHeaders.Authorization, "Bearer $clientToken")
            contentType(ContentType.Application.Json)
            setBody("""{"propertyId":${agentProp.id},"inquiryType":"RENTAL","message":"Je souhaite louer","proposedPrice":2500000}""")
        }
        assertEquals(HttpStatusCode.Created, inqRes.status)
        val inquiry = json.decodeFromString<InquiryDto>(inqRes.bodyAsText())

        assertEquals(HttpStatusCode.OK, client.patch("/api/v1/inquiries/${inquiry.id}/status") {
            header(HttpHeaders.Authorization, "Bearer $activeAgentToken")
            contentType(ContentType.Application.Json)
            setBody("""{"status":"ACCEPTED"}""")
        }.status)

        val propAfterAccept = json.decodeFromString<PropertyDto>(
            client.get("/api/v1/properties/${agentProp.id}").bodyAsText()
        )
        assertEquals("PUBLISHED", propAfterAccept.status)

        // 4. Analytics before any confirmed contract/payment MUST be 0 finalized rentals and 0 revenue
        val statsBefore = json.decodeFromString<AdminAnalyticsDto>(
            client.get("/api/v1/analytics/admin") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }.bodyAsText()
        )
        assertEquals(0, statsBefore.finalizedRentalsCount)
        assertEquals(0.0, statsBefore.finalizedRevenueMga)

        // 5. Create contract + client confirm + submit payment + confirm payment -> receipt + commission + RENTED
        val contractRes = client.post("/api/v1/contracts") {
            header(HttpHeaders.Authorization, "Bearer $activeAgentToken")
            contentType(ContentType.Application.Json)
            setBody(
                """{"propertyId":${agentProp.id},"sourceInquiryId":${inquiry.id},"clientName":"Tiana Client","clientEmail":"client1@mada.mg","contractType":"RENT","amountMga":2500000,"startDate":"2026-06-01","rentalMonthsCount":3}"""
            )
        }
        assertEquals(HttpStatusCode.Created, contractRes.status)
        val contract = json.decodeFromString<ContractDto>(contractRes.bodyAsText())

        assertEquals(HttpStatusCode.OK, client.post("/api/v1/contracts/${contract.id}/confirm") {
            header(HttpHeaders.Authorization, "Bearer $clientToken")
        }.status)

        val schedules = json.decodeFromString<List<RentScheduleDto>>(
            client.get("/api/v1/rent-schedules") {
                header(HttpHeaders.Authorization, "Bearer $clientToken")
            }.bodyAsText()
        )
        val firstSchedule = schedules.first { it.contractId == contract.id }

        val payRes = client.post("/api/v1/payments") {
            header(HttpHeaders.Authorization, "Bearer $clientToken")
            contentType(ContentType.Application.Json)
            setBody("""{"contractId":${contract.id},"scheduleId":${firstSchedule.id},"amountMga":2500000,"paymentMethod":"MVOLA","referenceCode":"MV-12345"}""")
        }
        assertEquals(HttpStatusCode.Created, payRes.status)
        val payment = json.decodeFromString<PaymentTransactionDto>(payRes.bodyAsText())

        val confirmRes = client.post("/api/v1/payments/${payment.id}/confirm") {
            header(HttpHeaders.Authorization, "Bearer $activeOwnerToken")
        }
        assertEquals(HttpStatusCode.OK, confirmRes.status)
        val receipt = json.decodeFromString<PaymentReceiptDto>(confirmRes.bodyAsText())
        assertTrue(receipt.receiptNumber.startsWith("QUITT-MDG-"))

        val propAfterPayment = json.decodeFromString<PropertyDto>(
            client.get("/api/v1/properties/${agentProp.id}").bodyAsText()
        )
        assertEquals("RENTED", propAfterPayment.status)

        // Agent receives commission record
        val commissions = json.decodeFromString<List<CommissionRecordDto>>(
            client.get("/api/v1/commissions") {
                header(HttpHeaders.Authorization, "Bearer $activeAgentToken")
            }.bodyAsText()
        )
        assertEquals(1, commissions.size)
        assertEquals(250_000.0, commissions.first().totalCommissionMga)
        assertEquals(175_000.0, commissions.first().agentAmountMga)
        assertEquals(75_000.0, commissions.first().platformAmountMga)

        // 6. Direct unagented OWNER contract + payment creates 0 commission records
        val directContract = json.decodeFromString<ContractDto>(
            client.post("/api/v1/contracts") {
                header(HttpHeaders.Authorization, "Bearer $activeOwnerToken")
                contentType(ContentType.Application.Json)
                setBody(
                    """{"propertyId":${ownerProp.id},"clientName":"Tiana Client","clientEmail":"client1@mada.mg","contractType":"RENT","amountMga":1000000,"startDate":"2026-06-01","rentalMonthsCount":1}"""
                )
            }.bodyAsText()
        )
        client.post("/api/v1/contracts/${directContract.id}/confirm") {
            header(HttpHeaders.Authorization, "Bearer $clientToken")
        }
        val directSchedule = json.decodeFromString<List<RentScheduleDto>>(
            client.get("/api/v1/rent-schedules") {
                header(HttpHeaders.Authorization, "Bearer $clientToken")
            }.bodyAsText()
        ).first { it.contractId == directContract.id }
        val directPay = json.decodeFromString<PaymentTransactionDto>(
            client.post("/api/v1/payments") {
                header(HttpHeaders.Authorization, "Bearer $clientToken")
                contentType(ContentType.Application.Json)
                setBody("""{"contractId":${directContract.id},"scheduleId":${directSchedule.id},"amountMga":1000000,"paymentMethod":"CASH","referenceCode":"CASH-99"}""")
            }.bodyAsText()
        )
        assertEquals(HttpStatusCode.OK, client.post("/api/v1/payments/${directPay.id}/confirm") {
            header(HttpHeaders.Authorization, "Bearer $activeOwnerToken")
        }.status)

        val ownerCommissions = json.decodeFromString<List<CommissionRecordDto>>(
            client.get("/api/v1/commissions") {
                header(HttpHeaders.Authorization, "Bearer $activeOwnerToken")
            }.bodyAsText()
        )
        assertTrue(ownerCommissions.none { it.contractId == directContract.id })

        // 7. Legal document privacy RBAC (upload by owner, forbidden download for unrelated user, allowed for admin)
        val pdfB64 = Base64.getEncoder().encodeToString("%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".toByteArray())
        val docRes = client.post("/api/v1/legal/properties/${agentProp.id}/documents") {
            header(HttpHeaders.Authorization, "Bearer $activeOwnerToken")
            contentType(ContentType.Application.Json)
            setBody("""{"categoryCode":"TITRE_FONCIER","title":"Titre 1234-B","fileName":"titre.pdf","contentBase64":"$pdfB64"}""")
        }
        assertEquals(HttpStatusCode.Created, docRes.status)
        val doc = json.decodeFromString<PropertyDocumentDto>(docRes.bodyAsText())

        assertEquals(HttpStatusCode.Forbidden, client.get("/api/v1/legal/documents/${doc.id}/download") {
            header(HttpHeaders.Authorization, "Bearer $clientToken")
        }.status)
        assertEquals(HttpStatusCode.OK, client.get("/api/v1/legal/documents/${doc.id}/download") {
            header(HttpHeaders.Authorization, "Bearer $adminToken")
        }.status)

        // 8. Finalized analytics verify both rentals now counted
        val statsAfter = json.decodeFromString<AdminAnalyticsDto>(
            client.get("/api/v1/analytics/admin") {
                header(HttpHeaders.Authorization, "Bearer $adminToken")
            }.bodyAsText()
        )
        assertEquals(2, statsAfter.finalizedRentalsCount)
        assertEquals(3_500_000.0, statsAfter.finalizedRevenueMga)

        // 9. Password reset request returns generic 200 without user enumeration
        val resetExisting = client.post("/api/v1/auth/password-reset/request") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"client1@mada.mg"}""")
        }
        val resetUnknown = client.post("/api/v1/auth/password-reset/request") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"nobody@mada.mg"}""")
        }
        assertEquals(HttpStatusCode.OK, resetExisting.status)
        assertEquals(HttpStatusCode.OK, resetUnknown.status)
        assertEquals(
            json.decodeFromString<MessageResponseDto>(resetExisting.bodyAsText()).message,
            json.decodeFromString<MessageResponseDto>(resetUnknown.bodyAsText()).message
        )

        // 10. Out-of-order rental finalization (payment confirmed BEFORE client confirms contract) + cancellation release
        val prop3 = json.decodeFromString<PropertyDto>(
            client.post("/api/v1/properties") {
                header(HttpHeaders.Authorization, "Bearer $activeOwnerToken")
                contentType(ContentType.Application.Json)
                setBody("""{"title":"Villa Out-Of-Order","description":"Test order","price":1500000,"propertyType":"VILLA","transactionType":"RENT","city":"Toamasina"}""")
            }.bodyAsText()
        )
        assertEquals(HttpStatusCode.OK, client.post("/api/v1/properties/${prop3.id}/moderate") {
            header(HttpHeaders.Authorization, "Bearer $adminToken")
            contentType(ContentType.Application.Json)
            setBody("""{"status":"PUBLISHED"}""")
        }.status)
        val contract3 = json.decodeFromString<ContractDto>(
            client.post("/api/v1/contracts") {
                header(HttpHeaders.Authorization, "Bearer $activeOwnerToken")
                contentType(ContentType.Application.Json)
                setBody("""{"propertyId":${prop3.id},"clientName":"Tiana Client","clientEmail":"client1@mada.mg","contractType":"RENT","amountMga":1500000,"startDate":"2026-08-01","rentalMonthsCount":2}""")
            }.bodyAsText()
        )
        val sched3 = json.decodeFromString<List<RentScheduleDto>>(
            client.get("/api/v1/rent-schedules") {
                header(HttpHeaders.Authorization, "Bearer $clientToken")
            }.bodyAsText()
        ).first { it.contractId == contract3.id }
        val pay3 = json.decodeFromString<PaymentTransactionDto>(
            client.post("/api/v1/payments") {
                header(HttpHeaders.Authorization, "Bearer $clientToken")
                contentType(ContentType.Application.Json)
                setBody("""{"contractId":${contract3.id},"scheduleId":${sched3.id},"amountMga":1500000,"paymentMethod":"MVOLA","referenceCode":"MV-777888"}""")
            }.bodyAsText()
        )
        assertEquals(HttpStatusCode.OK, client.post("/api/v1/payments/${pay3.id}/confirm") {
            header(HttpHeaders.Authorization, "Bearer $activeOwnerToken")
        }.status)
        // Not RENTED yet because client has not confirmed contract3
        assertNotEquals("RENTED", json.decodeFromString<PropertyDto>(client.get("/api/v1/properties/${prop3.id}").bodyAsText()).status)
        // Client confirms contract3 now -> property must finalize to RENTED
        assertEquals(HttpStatusCode.OK, client.post("/api/v1/contracts/${contract3.id}/confirm") {
            header(HttpHeaders.Authorization, "Bearer $clientToken")
        }.status)
        assertEquals("RENTED", json.decodeFromString<PropertyDto>(client.get("/api/v1/properties/${prop3.id}").bodyAsText()).status)

        // 11 & 12. Offline FCM account-switch isolation + OTP reliability/lockout
        verifyOfflineFcmAndOtpSecurity(client)
    }

    private suspend fun verifyOfflineFcmAndOtpSecurity(client: HttpClient) {
        // 11. Offline FCM logout with refreshToken + account switch isolation on same device token
        val sharedDeviceToken = "shared_fcm_device_token_pg_e2e_123456"
        val ownerLogin = json.decodeFromString<AuthResponseDto>(
            client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"owner1@mada.mg","password":"Password@123"}""")
            }.bodyAsText()
        )
        val clientLogin = json.decodeFromString<AuthResponseDto>(
            client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"client1@mada.mg","password":"Password@123"}""")
            }.bodyAsText()
        )
        assertEquals(
            HttpStatusCode.OK,
            client.post("/api/v1/users/me/fcm-token") {
                header(HttpHeaders.Authorization, "Bearer ${ownerLogin.tokens.accessToken}")
                contentType(ContentType.Application.Json)
                setBody("""{"fcmToken":"$sharedDeviceToken","deviceId":"shared-dev","platform":"ANDROID"}""")
            }.status
        )
        // User B (client1) switches onto the same device before User A's deferred offline logout arrives
        assertEquals(
            HttpStatusCode.OK,
            client.post("/api/v1/users/me/fcm-token") {
                header(HttpHeaders.Authorization, "Bearer ${clientLogin.tokens.accessToken}")
                contentType(ContentType.Application.Json)
                setBody("""{"fcmToken":"$sharedDeviceToken","deviceId":"shared-dev","platform":"ANDROID"}""")
            }.status
        )
        // User A's deferred offline logout replays without JWT: revokes A's refresh token but MUST NOT deactivate B's FCM token
        assertEquals(
            HttpStatusCode.OK,
            client.post("/api/v1/auth/logout") {
                contentType(ContentType.Application.Json)
                setBody("""{"refreshToken":"${ownerLogin.tokens.refreshToken}","fcmToken":"$sharedDeviceToken","deviceId":"shared-dev"}""")
            }.status
        )
        assertEquals(
            HttpStatusCode.Unauthorized,
            client.post("/api/v1/auth/refresh") {
                contentType(ContentType.Application.Json)
                setBody("""{"refreshToken":"${ownerLogin.tokens.refreshToken}"}""")
            }.status
        )
        java.sql.DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password).use { conn ->
            conn.prepareStatement("SELECT user_id, is_active FROM user_fcm_tokens WHERE fcm_token = ?").use { ps ->
                ps.setString(1, sharedDeviceToken)
                val rs = ps.executeQuery()
                assertTrue(rs.next())
                assertEquals(clientLogin.user.id, rs.getLong("user_id"))
                assertTrue(rs.getBoolean("is_active"))
            }
        }

        // 12. OTP provider-unavailability consistency + brute-force lockout (5 attempts -> 429) + request throttling
        // Unconfigured SMTP/SMS in E2E means dispatchOtp invalidates undelivered OTP tokens (used_at IS NOT NULL)
        Thread.sleep(250)
        java.sql.DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password).use { conn ->
            conn.prepareStatement("SELECT COUNT(*) FROM password_reset_tokens WHERE email = 'client1@mada.mg' AND used_at IS NULL").use { ps ->
                val rs = ps.executeQuery()
                assertTrue(rs.next())
                assertEquals(0L, rs.getLong(1))
            }
            // Insert an active delivered OTP manually for client1 to test max 5 wrong verify attempts -> burn + 429
            val knownHash = PasswordHasher.sha256Hex("778899")
            conn.prepareStatement(
                "INSERT INTO password_reset_tokens (user_id, email, purpose, code_hash, expires_at, created_at) " +
                    "VALUES (?, 'client1@mada.mg', 'PASSWORD_RESET', ?, NOW() + INTERVAL '15 minutes', NOW())"
            ).use { ps ->
                ps.setLong(1, clientLogin.user.id)
                ps.setString(2, knownHash)
                ps.executeUpdate()
            }
        }
        repeat(4) {
            val bad = client.post("/api/v1/auth/password-reset/confirm") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"client1@mada.mg","code":"000000","newPassword":"NewPassword@123"}""")
            }
            assertEquals(HttpStatusCode.Unauthorized, bad.status)
        }
        val fifthBad = client.post("/api/v1/auth/password-reset/confirm") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"client1@mada.mg","code":"000000","newPassword":"NewPassword@123"}""")
        }
        assertEquals(HttpStatusCode.TooManyRequests, fifthBad.status)
        // Even the real code must now fail because the 5th bad attempt burned the token
        val afterBurn = client.post("/api/v1/auth/password-reset/confirm") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"client1@mada.mg","code":"778899","newPassword":"NewPassword@123"}""")
        }
        assertEquals(HttpStatusCode.Unauthorized, afterBurn.status)
    }
}

