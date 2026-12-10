package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AuthTokens
import com.example.data.auth.DataStoreTokenStorage
import com.example.data.auth.JwtManager
import com.example.data.local.AppDatabase
import com.example.data.local.DatabaseInitializer
import com.example.data.model.AccountStatus
import com.example.data.model.InquiryType
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.remote.ApiHttpException
import com.example.data.remote.AuthResponseDto
import com.example.data.remote.AuthTokensDto
import com.example.data.remote.ContractDto
import com.example.data.remote.MadaImmoApiClient
import com.example.data.remote.MediaUploadResponseDto
import com.example.data.remote.UserDto
import com.example.data.repository.RealEstateRepository
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProductionReadinessClientTest {

    private lateinit var context: Context
    private val json = Json { ignoreUnknownKeys = true }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `JwtManager hashes passwords with salted PBKDF2 and remains backward compatible with legacy sha256`() {
        val hash1 = JwtManager.hashPasswordSalted("SecretMada@2026")
        val hash2 = JwtManager.hashPasswordSalted("SecretMada@2026")
        assertTrue(hash1.startsWith("PBKDF2$"))
        assertNotEquals(hash1, hash2)
        assertTrue(JwtManager.verifyPassword("SecretMada@2026", hash1))
        assertFalse(JwtManager.verifyPassword("WrongPassword", hash1))

        val legacyHash = JwtManager.hashPassword("admin123")
        assertFalse(legacyHash.startsWith("PBKDF2$"))
        assertTrue(JwtManager.verifyPassword("admin123", legacyHash))
        assertFalse(JwtManager.verifyPassword("admin124", legacyHash))
    }

    @Test
    fun `MadaImmoApiClient handles login 401 refresh retry media upload and contract confirmation`(): Unit = runBlocking {
        val tokenStorage = DataStoreTokenStorage(context)
        val userDto = UserDto(
            id = 42L,
            firstName = "Claire",
            lastName = "Martin",
            email = "claire@mada.mg",
            role = "OWNER",
            accountStatus = "ACTIVE",
            photoUrl = "/api/v1/media/avatars/claire.png",
            createdAtMillis = 100L,
            updatedAtMillis = 100L
        )
        tokenStorage.saveTokens(
            AuthTokens(accessToken = "expired_access", refreshToken = "valid_refresh", expiresIn = 60L),
            User(
                id = 42L,
                firstName = "Claire",
                lastName = "Martin",
                email = "claire@mada.mg",
                role = UserRole.OWNER,
                accountStatus = AccountStatus.ACTIVE
            )
        )

        var confirmCalls = 0
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path == "/api/v1/auth/refresh" -> respond(
                    content = json.encodeToString(
                        AuthResponseDto(
                            tokens = AuthTokensDto(accessToken = "fresh_access", refreshToken = "fresh_refresh", expiresIn = 900L),
                            user = userDto
                        )
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/api/v1/contracts/99/confirm" -> {
                    confirmCalls++
                    val authHeader = request.headers[HttpHeaders.Authorization]
                    if (authHeader == "Bearer expired_access") {
                        respond(
                            content = """{"error":"UNAUTHORIZED","message":"expired"}""",
                            status = HttpStatusCode.Unauthorized,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                        )
                    } else {
                        respond(
                            content = json.encodeToString(
                                ContractDto(
                                    id = 99L,
                                    contractReference = "CTR-MDG-000099",
                                    propertyId = 10L,
                                    ownerId = 42L,
                                    clientUserId = 55L,
                                    clientName = "Jean Rakoto",
                                    clientEmail = "jean@mada.mg",
                                    contractType = "RENT",
                                    amountMga = 1_500_000.0,
                                    startDate = "01/01/2026",
                                    status = "ACTIVE",
                                    clientConfirmedAtMillis = 5000L,
                                    createdAtMillis = 1000L,
                                    updatedAtMillis = 5000L
                                )
                            ),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                        )
                    }
                }
                path == "/api/v1/media/upload" -> respond(
                    content = json.encodeToString(
                        MediaUploadResponseDto(
                            relativePath = "media_properties/photo.jpg",
                            url = "/api/v1/media/properties/photo.jpg",
                            mimeType = "image/jpeg",
                            fileSizeBytes = 4L,
                            sha256Checksum = "abcd"
                        )
                    ),
                    status = HttpStatusCode.Created,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/api/v1/users/me/photo" -> respond(
                    content = json.encodeToString(userDto),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond(
                    content = """{"error":"TOO_MANY_REQUESTS","message":"Trop de tentatives"}""",
                    status = HttpStatusCode.TooManyRequests,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
        }

        val apiClient = MadaImmoApiClient(tokenStorage = tokenStorage, baseUrl = "https://api.madaimmo.mg", engine = engine)
        val confirmResult = apiClient.clientConfirmContract(99L)
        assertTrue(confirmResult.isSuccess)
        assertEquals(2, confirmCalls)

        val mediaResult = apiClient.uploadMedia("photo.jpg", "properties", byteArrayOf(1, 2, 3, 4)).getOrThrow()
        assertEquals("https://api.madaimmo.mg/api/v1/media/properties/photo.jpg", apiClient.resolveMediaUrl(mediaResult.url))

        val photoResult = apiClient.uploadMyPhoto("avatar.png", byteArrayOf(5, 6, 7, 8)).getOrThrow()
        assertEquals("https://api.madaimmo.mg/api/v1/media/avatars/claire.png", apiClient.resolveMediaUrl(photoResult.photoUrl))

        val rateLimitResult = apiClient.login("x@mada.mg", "secret")
        assertTrue(rateLimitResult.isFailure)
        val exc = rateLimitResult.exceptionOrNull() as ApiHttpException
        assertEquals(429, exc.statusCode)
        assertFalse(MadaImmoApiClient.isConnectivityFailure(exc))
        tokenStorage.clearSession()
        Unit
    }

    @Test
    fun `RealEstateRepository createInquiry blocks self-inquiry and duplicate active inquiry`(): Unit = runBlocking {
        val db = AppDatabase.getDatabase(context)
        DatabaseInitializer.seedDatabaseIfEmpty(db)
        val repo = RealEstateRepository(context)
        val userDao = db.userDao()

        val ownerId = userDao.insertUser(
            User(
                firstName = "Hery",
                lastName = "Rasoa",
                email = "hery.owner.${System.nanoTime()}@mada.mg",
                passwordHash = JwtManager.hashPasswordSalted("pass1234"),
                role = UserRole.OWNER,
                accountStatus = AccountStatus.ACTIVE,
                emailVerified = true
            )
        )
        val buyerId = userDao.insertUser(
            User(
                firstName = "Lanto",
                lastName = "Rabe",
                email = "lanto.buyer.${System.nanoTime()}@mada.mg",
                passwordHash = JwtManager.hashPasswordSalted("pass1234"),
                role = UserRole.USER,
                accountStatus = AccountStatus.ACTIVE,
                emailVerified = true
            )
        )

        val propId = repo.createProperty(
            userId = ownerId,
            title = "Appartement Analakely",
            description = "Bel appartement lumineux",
            price = 1_200_000.0,
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            address = "Analakely",
            city = "Antananarivo",
            district = "Analakely",
            latitude = -18.908,
            longitude = 47.523,
            area = 65.0,
            bedrooms = 2,
            bathrooms = 1,
            rooms = 3,
            floor = 2,
            parking = false,
            images = listOf("https://example.com/img.jpg"),
            submitForValidation = true
        ).getOrThrow()

        assertFalse(repo.isPropertySynced(propId))
        db.propertyDao().updatePropertyStatus(propId, PropertyStatus.PUBLISHED)

        val selfAttempt = repo.createInquiry(
            userId = ownerId,
            propertyId = propId,
            inquiryType = InquiryType.RENTAL,
            applicantName = "Hery",
            applicantEmail = "hery@mada.mg",
            applicantPhone = "",
            message = "Test auto-offre"
        )
        assertTrue(selfAttempt.isFailure)

        val firstOffer = repo.createInquiry(
            userId = buyerId,
            propertyId = propId,
            inquiryType = InquiryType.RENTAL,
            applicantName = "Lanto",
            applicantEmail = "lanto@mada.mg",
            applicantPhone = "0341234567",
            message = "Très intéressé"
        )
        assertTrue(firstOffer.isSuccess)

        val duplicateOffer = repo.createInquiry(
            userId = buyerId,
            propertyId = propId,
            inquiryType = InquiryType.RENTAL,
            applicantName = "Lanto",
            applicantEmail = "lanto@mada.mg",
            applicantPhone = "0341234567",
            message = "Doublon"
        )
        assertTrue(duplicateOffer.isFailure)
    }
}
