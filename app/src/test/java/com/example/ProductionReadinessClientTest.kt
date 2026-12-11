package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AuthRepository
import com.example.data.auth.AuthTokens
import com.example.data.auth.DataStoreTokenStorage
import com.example.data.auth.JwtManager
import com.example.data.auth.LoginRequest
import com.example.data.local.AppDatabase
import com.example.data.local.DatabaseInitializer
import com.example.data.model.AccountStatus
import com.example.data.model.ContractStatus
import com.example.data.model.InquiryStatus
import com.example.data.model.InquiryType
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentTransactionStatus
import com.example.data.model.Property
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyInquiry
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.Report
import com.example.data.model.ReportStatus
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.VisitRequest
import com.example.data.model.VisitStatus
import com.example.data.remote.ApiHttpException
import com.example.data.remote.AuthResponseDto
import com.example.data.remote.AuthTokensDto
import com.example.data.remote.ContractDto
import com.example.data.remote.CreateContractRequestDto
import com.example.data.remote.CreatePropertyRequestDto
import com.example.data.remote.EmailVerificationConfirmDto
import com.example.data.remote.EmailVerificationRequestDto
import com.example.data.remote.FcmTokenDeleteRequestDto
import com.example.data.remote.FcmTokenRegisterRequestDto
import com.example.data.remote.FcmTokenResponseDto
import com.example.data.remote.InquiryDto
import com.example.data.remote.MadaImmoApiClient
import com.example.data.remote.MediaUploadResponseDto
import com.example.data.remote.MessageResponseDto
import com.example.data.remote.PaymentReceiptDto
import com.example.data.remote.PaymentTransactionDto
import com.example.data.remote.PropertyDto
import com.example.data.remote.PropertyImageDto
import com.example.data.remote.RentScheduleDto
import com.example.data.remote.ReportDto
import com.example.data.remote.ResolveReportRequestDto
import com.example.data.remote.SubmitPaymentRequestDto
import com.example.data.remote.SyncManager
import com.example.data.remote.SyncPullResponseDto
import com.example.data.remote.UpdateInquiryStatusRequestDto
import com.example.data.remote.UserDto
import com.example.data.remote.VisitDto
import com.example.data.repository.FinanceAndContractRepository
import com.example.data.repository.RealEstateRepository
import com.example.notifications.FcmTokenManager
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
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

    @Test
    fun `FcmTokenManager and MadaImmoApiClient safely handle missing FirebaseApp, FCM register and unregister, and email OTP endpoints`(): Unit = runBlocking {
        val tokenStorage = DataStoreTokenStorage(context)
        tokenStorage.saveTokens(
            AuthTokens(accessToken = "valid_access", refreshToken = "valid_refresh", expiresIn = 3600L),
            User(
                id = 77L,
                firstName = "Aina",
                lastName = "Ravelo",
                email = "aina@mada.mg",
                role = UserRole.USER,
                accountStatus = AccountStatus.ACTIVE,
                emailVerified = false
            )
        )

        var registeredPayload: FcmTokenRegisterRequestDto? = null
        var deletedPayload: FcmTokenDeleteRequestDto? = null
        var requestedEmailOtp: EmailVerificationRequestDto? = null
        var confirmedEmailOtp: EmailVerificationConfirmDto? = null

        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            val bodyBytes = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.toString(Charsets.UTF_8).orEmpty()
            when {
                path == "/api/v1/users/me/fcm-token" && request.method == HttpMethod.Post -> {
                    registeredPayload = json.decodeFromString<FcmTokenRegisterRequestDto>(bodyBytes)
                    respond(
                        content = json.encodeToString(
                            FcmTokenResponseDto(
                                id = 11L,
                                userId = 77L,
                                platform = registeredPayload!!.platform,
                                deviceId = registeredPayload!!.deviceId,
                                isActive = true,
                                lastSeenAtMillis = 9999L
                            )
                        ),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path == "/api/v1/users/me/fcm-token" && request.method == HttpMethod.Delete -> {
                    deletedPayload = json.decodeFromString<FcmTokenDeleteRequestDto>(bodyBytes)
                    respond(
                        content = json.encodeToString(MessageResponseDto("Jeton FCM désactivé")),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path == "/api/v1/auth/verify-email/request" && request.method == HttpMethod.Post -> {
                    requestedEmailOtp = json.decodeFromString<EmailVerificationRequestDto>(bodyBytes)
                    respond(
                        content = json.encodeToString(MessageResponseDto("Code OTP envoyé")),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path == "/api/v1/auth/verify-email/confirm" && request.method == HttpMethod.Post -> {
                    confirmedEmailOtp = json.decodeFromString<EmailVerificationConfirmDto>(bodyBytes)
                    respond(
                        content = json.encodeToString(MessageResponseDto("Email vérifié")),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                else -> respond(
                    content = """{"error":"NOT_FOUND","message":"Unexpected"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
        }

        val apiClient = MadaImmoApiClient(tokenStorage = tokenStorage, baseUrl = "https://api.madaimmo.mg", engine = engine)

        // Default manager without google-services.json must return false safely without throwing
        val safeNoFirebaseManager = FcmTokenManager(
            context = context,
            apiClient = apiClient,
            tokenStorage = tokenStorage
        )
        assertFalse(safeNoFirebaseManager.syncTokenIfAuthenticated())

        // With an injected token provider, sync registers FCM token and unregister deletes it
        val fcmManager = FcmTokenManager(
            context = context,
            apiClient = apiClient,
            tokenStorage = tokenStorage,
            tokenFetcher = { "fcm_device_token_abc123456" }
        )
        assertTrue(fcmManager.syncTokenIfAuthenticated())
        assertEquals("fcm_device_token_abc123456", registeredPayload?.fcmToken)
        assertEquals("ANDROID", registeredPayload?.platform)
        assertTrue(registeredPayload?.deviceId?.startsWith("android-") == true)

        assertTrue(fcmManager.unregisterCurrentToken())
        assertEquals("fcm_device_token_abc123456", deletedPayload?.fcmToken)
        assertEquals(registeredPayload?.deviceId, deletedPayload?.deviceId)

        val otpReq = apiClient.requestEmailVerification("aina@mada.mg")
        assertTrue(otpReq.isSuccess)
        assertEquals("aina@mada.mg", requestedEmailOtp?.email)

        val otpConfirm = apiClient.confirmEmailVerification("aina@mada.mg", "482910")
        assertTrue(otpConfirm.isSuccess)
        assertEquals("482910", confirmedEmailOtp?.code)

        tokenStorage.clearSession()
    }

    @Test
    fun `FcmTokenManager retains token on offline logout, replays revocation on reconnect, and respects account switches`(): Unit = runBlocking {
        context.getSharedPreferences("madaimmo_fcm_prefs", Context.MODE_PRIVATE).edit().clear().apply()
        val tokenStorage = DataStoreTokenStorage(context)
        tokenStorage.saveTokens(
            AuthTokens(accessToken = "user_a_access", refreshToken = "user_a_refresh", expiresIn = 3600L),
            User(
                id = 101L,
                serverId = 101L,
                firstName = "User",
                lastName = "Alpha",
                email = "alpha@mada.mg",
                role = UserRole.USER,
                accountStatus = AccountStatus.ACTIVE
            )
        )

        var networkOnline = false
        val observedRequests = mutableListOf<Triple<String, String?, String>>()

        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            val auth = request.headers[HttpHeaders.Authorization]
            val bodyBytes = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.toString(Charsets.UTF_8).orEmpty()
            observedRequests += Triple("${request.method.value} $path", auth, bodyBytes)

            if (!networkOnline) {
                throw java.io.IOException("Simulated offline state")
            }

            when {
                path == "/api/v1/users/me/fcm-token" && request.method == HttpMethod.Post -> respond(
                    content = json.encodeToString(
                        FcmTokenResponseDto(
                            id = 21L,
                            userId = if (auth == "Bearer user_a_access") 101L else 202L,
                            platform = "ANDROID",
                            deviceId = "dev-x",
                            isActive = true,
                            lastSeenAtMillis = 1000L
                        )
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/api/v1/auth/logout" && request.method == HttpMethod.Post -> respond(
                    content = json.encodeToString(MessageResponseDto("Déconnexion effectuée.")),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond(
                    content = """{"error":"NOT_FOUND","message":"Unexpected"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
        }

        val apiClient = MadaImmoApiClient(tokenStorage = tokenStorage, baseUrl = "https://api.madaimmo.mg", engine = engine)
        val fcmManager = FcmTokenManager(
            context = context,
            apiClient = apiClient,
            tokenStorage = tokenStorage,
            tokenFetcher = { "fcm_shared_device_token_12345" }
        )

        // 1. User A becomes online briefly to register FCM token
        networkOnline = true
        assertTrue(fcmManager.syncTokenIfAuthenticated("101:alpha@mada.mg"))
        assertEquals("fcm_shared_device_token_12345", fcmManager.getCachedFcmToken())

        // 2. Network drops -> User A logs out offline: token must NOT be deleted locally and revocation must be queued
        networkOnline = false
        assertFalse(fcmManager.unregisterCurrentToken(accountKey = "101:alpha@mada.mg", refreshToken = "user_a_refresh"))
        assertEquals("fcm_shared_device_token_12345", fcmManager.getCachedFcmToken())
        assertTrue(fcmManager.hasPendingRevocation())
        tokenStorage.clearSession()

        // 3. Still offline: reconnect flush fails safely and preserves pending revocation & cached token
        assertFalse(fcmManager.flushPendingRevocation())
        assertEquals("fcm_shared_device_token_12345", fcmManager.getCachedFcmToken())
        assertTrue(fcmManager.hasPendingRevocation())

        // 4. Network recovers while logged out -> deferred logout replays without JWT and clears cached token
        networkOnline = true
        assertTrue(fcmManager.flushPendingRevocation())
        assertFalse(fcmManager.hasPendingRevocation())
        assertEquals(null, fcmManager.getCachedFcmToken())
        val guestReplay = observedRequests.last()
        assertEquals("POST /api/v1/auth/logout", guestReplay.first)
        assertEquals(null, guestReplay.second)
        assertTrue(guestReplay.third.contains("user_a_refresh"))
        assertTrue(guestReplay.third.contains("fcm_shared_device_token_12345"))

        // 5. Multi-account switch: User A logs out offline, then User B logs in online on the same device
        observedRequests.clear()
        tokenStorage.saveTokens(
            AuthTokens(accessToken = "user_a_access", refreshToken = "user_a_refresh_2", expiresIn = 3600L),
            User(id = 101L, serverId = 101L, firstName = "User", lastName = "Alpha", email = "alpha@mada.mg", role = UserRole.USER, accountStatus = AccountStatus.ACTIVE)
        )
        assertTrue(fcmManager.syncTokenIfAuthenticated("101:alpha@mada.mg"))
        networkOnline = false
        assertFalse(fcmManager.unregisterCurrentToken(accountKey = "101:alpha@mada.mg", refreshToken = "user_a_refresh_2"))
        tokenStorage.clearSession()

        // User B signs in while online
        networkOnline = true
        observedRequests.clear()
        tokenStorage.saveTokens(
            AuthTokens(accessToken = "user_b_access", refreshToken = "user_b_refresh", expiresIn = 3600L),
            User(id = 202L, serverId = 202L, firstName = "User", lastName = "Beta", email = "beta@mada.mg", role = UserRole.OWNER, accountStatus = AccountStatus.ACTIVE)
        )
        assertTrue(fcmManager.syncTokenIfAuthenticated("202:beta@mada.mg"))
        assertFalse(fcmManager.hasPendingRevocation())
        assertEquals("fcm_shared_device_token_12345", fcmManager.getCachedFcmToken())

        // Verify User A's replay happened WITHOUT User B's Bearer token, followed by User B registering the device token
        assertEquals(2, observedRequests.size)
        assertEquals("POST /api/v1/auth/logout", observedRequests[0].first)
        assertEquals(null, observedRequests[0].second)
        assertTrue(observedRequests[0].third.contains("user_a_refresh_2"))
        assertEquals("POST /api/v1/users/me/fcm-token", observedRequests[1].first)
        assertEquals("Bearer user_b_access", observedRequests[1].second)

        tokenStorage.clearSession()
    }

    @Test
    fun `SyncManager uploads pending file photos before creating property and clears session on 401 refresh failure`(): Unit = runBlocking {
        val db = AppDatabase.getDatabase(context)
        val tokenStorage = DataStoreTokenStorage(context)
        tokenStorage.clearSession()
        tokenStorage.saveComparedPropertyIds(listOf(10L, 20L))

        val ownerId = db.userDao().insertUser(
            User(
                firstName = "Miora",
                lastName = "Rakoto",
                email = "miora.sync.${System.nanoTime()}@mada.mg",
                passwordHash = JwtManager.hashPasswordSalted("pass1234"),
                role = UserRole.OWNER,
                accountStatus = AccountStatus.ACTIVE,
                emailVerified = true,
                serverId = 808L,
                syncStatus = "SYNCED"
            )
        )
        tokenStorage.saveTokens(
            AuthTokens(accessToken = "sync_access", refreshToken = "sync_refresh", expiresIn = 3600L),
            User(
                id = ownerId,
                serverId = 808L,
                firstName = "Miora",
                lastName = "Rakoto",
                email = "miora.sync@mada.mg",
                role = UserRole.OWNER,
                accountStatus = AccountStatus.ACTIVE
            )
        )

        val tempPhoto = File(context.cacheDir, "offline_villa_${System.nanoTime()}.jpg").apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()))
        }
        val localPropId = db.propertyDao().insertPropertyWithImages(
            Property(
                ownerId = ownerId,
                title = "Villa Offline Sync",
                description = "Avec photo locale",
                price = 180_000_000.0,
                propertyType = PropertyType.VILLA,
                transactionType = TransactionType.SALE,
                address = "Ivandry",
                city = "Antananarivo",
                district = "Ivandry",
                latitude = -18.879,
                longitude = 47.521,
                area = 210.0,
                bedrooms = 4,
                bathrooms = 2,
                rooms = 6,
                status = PropertyStatus.PENDING,
                syncStatus = "PENDING_CREATE",
                clientMutationUuid = "mut-photo-${System.nanoTime()}"
            ),
            listOf(PropertyImage(propertyId = 0L, imageUrl = tempPhoto.toURI().toString(), isPrimary = true, displayOrder = 0))
        )

        var capturedCreateDto: CreatePropertyRequestDto? = null
        var mediaUploadedFirst = false

        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            val bodyBytes = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.toString(Charsets.UTF_8).orEmpty()
            when {
                path == "/api/v1/media/upload" -> {
                    mediaUploadedFirst = capturedCreateDto == null
                    respond(
                        content = json.encodeToString(
                            MediaUploadResponseDto(
                                relativePath = "media_properties/villa.jpg",
                                url = "/api/v1/media/properties/villa.jpg",
                                mimeType = "image/jpeg",
                                fileSizeBytes = 4L,
                                sha256Checksum = "deadbeef"
                            )
                        ),
                        status = HttpStatusCode.Created,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path == "/api/v1/properties" && request.method == HttpMethod.Post -> {
                    val created = json.decodeFromString<CreatePropertyRequestDto>(bodyBytes)
                    capturedCreateDto = created
                    respond(
                        content = json.encodeToString(
                            PropertyDto(
                                id = 950L,
                                ownerId = 808L,
                                title = created.title,
                                description = created.description,
                                price = created.price,
                                propertyType = created.propertyType,
                                transactionType = created.transactionType,
                                status = "PENDING",
                                address = created.address,
                                city = created.city,
                                district = created.district,
                                images = listOf(PropertyImageDto(id = 1L, propertyId = 950L, imageUrl = "/api/v1/media/properties/villa.jpg", isPrimary = true, displayOrder = 0)),
                                clientMutationUuid = created.clientMutationUuid,
                                createdAtMillis = 1000L,
                                updatedAtMillis = 1000L
                            )
                        ),
                        status = HttpStatusCode.Created,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path == "/api/v1/sync/pull" -> respond(
                    content = json.encodeToString(SyncPullResponseDto(serverTimestampMillis = 5555L)),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/api/v1/auth/refresh" -> respond(
                    content = """{"error":"UNAUTHORIZED","message":"Refresh expiré"}""",
                    status = HttpStatusCode.Unauthorized,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/api/v1/users/me" -> respond(
                    content = """{"error":"UNAUTHORIZED","message":"Token expiré"}""",
                    status = HttpStatusCode.Unauthorized,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond(
                    content = """{"error":"NOT_FOUND","message":"Unexpected $path"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
        }

        val apiClient = MadaImmoApiClient(tokenStorage = tokenStorage, baseUrl = "https://api.madaimmo.mg", engine = engine)
        val syncManager = SyncManager(db, apiClient, tokenStorage)
        val report = syncManager.syncAll(db.userDao().getUserByIdSync(ownerId))

        assertTrue(report.pushedCount >= 1)
        assertTrue(mediaUploadedFirst)
        assertEquals(listOf("https://api.madaimmo.mg/api/v1/media/properties/villa.jpg"), capturedCreateDto?.imageUrls)
        val syncedProp = db.propertyDao().getPropertyByIdSync(localPropId)
        assertEquals(950L, syncedProp?.serverId)
        assertEquals("SYNCED", syncedProp?.syncStatus)
        val persistedImages = db.propertyDao().getImagesForPropertySync(localPropId)
        assertEquals("https://api.madaimmo.mg/api/v1/media/properties/villa.jpg", persistedImages.first().imageUrl)

        // When both access and refresh tokens are rejected with 401, session is cleared cleanly
        val meFailure = apiClient.getMe()
        assertTrue(meFailure.isFailure)
        assertEquals(null, tokenStorage.getAccessToken())
        assertEquals(null, tokenStorage.getRefreshToken())
        tempPhoto.delete()
        tokenStorage.clearSession()
    }

    @Test
    fun `RealEstateRepository updates serverId on visit reschedule and syncs report resolution and account-switch cursor reset`(): Unit = runBlocking {
        val db = AppDatabase.getDatabase(context)
        val tokenStorage = DataStoreTokenStorage(context)
        tokenStorage.clearSession()

        val unique = System.nanoTime()
        val adminId = db.userDao().insertUser(
            User(
                firstName = "Admin",
                lastName = "Mada",
                email = "admin.$unique@mada.mg",
                passwordHash = JwtManager.hashPasswordSalted("Admin123!"),
                role = UserRole.ADMIN,
                accountStatus = AccountStatus.ACTIVE,
                emailVerified = true,
                serverId = 1001L,
                syncStatus = "SYNCED"
            )
        )
        val ownerId = db.userDao().insertUser(
            User(
                firstName = "Owner",
                lastName = "One",
                email = "owner.$unique@mada.mg",
                passwordHash = JwtManager.hashPasswordSalted("Owner123!"),
                role = UserRole.OWNER,
                accountStatus = AccountStatus.ACTIVE,
                emailVerified = true,
                serverId = 1002L,
                syncStatus = "SYNCED"
            )
        )
        val visitorId = db.userDao().insertUser(
            User(
                firstName = "Visitor",
                lastName = "Two",
                email = "visitor.$unique@mada.mg",
                passwordHash = JwtManager.hashPasswordSalted("Visitor123!"),
                role = UserRole.USER,
                accountStatus = AccountStatus.ACTIVE,
                emailVerified = true,
                serverId = 1003L,
                syncStatus = "SYNCED"
            )
        )

        tokenStorage.saveTokens(
            AuthTokens(accessToken = "admin_access", refreshToken = "admin_refresh", expiresIn = 3600L),
            User(
                id = adminId,
                serverId = 1001L,
                firstName = "Admin",
                lastName = "Mada",
                email = "admin.$unique@mada.mg",
                role = UserRole.ADMIN,
                accountStatus = AccountStatus.ACTIVE
            )
        )
        tokenStorage.saveLastSyncAtMillis(987654321L)

        val propId = db.propertyDao().insertProperty(
            Property(
                ownerId = ownerId,
                title = "Maison Ambatobe",
                description = "Maison familiale",
                price = 200_000_000.0,
                propertyType = PropertyType.HOUSE,
                transactionType = TransactionType.SALE,
                address = "Ambatobe",
                city = "Antananarivo",
                district = "Ambatobe",
                latitude = -18.870,
                longitude = 47.550,
                area = 180.0,
                bedrooms = 3,
                bathrooms = 2,
                rooms = 5,
                status = PropertyStatus.PUBLISHED,
                serverId = 500L,
                syncStatus = "SYNCED"
            )
        )
        val visitId = db.interactionDao().insertVisitRequest(
            VisitRequest(
                userId = visitorId,
                propertyId = propId,
                requestedDate = "2026-06-10",
                requestedTime = "10:00",
                status = VisitStatus.ACCEPTED,
                serverId = 600L,
                syncStatus = "SYNCED"
            )
        )
        val reportId = db.interactionDao().insertReport(
            Report(
                userId = visitorId,
                propertyId = propId,
                reason = "FAKE",
                description = "Vérification requise",
                status = ReportStatus.PENDING,
                serverId = 700L,
                syncStatus = "SYNCED"
            )
        )

        var resolvedReportPayload: ResolveReportRequestDto? = null
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            val bodyBytes = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.toString(Charsets.UTF_8).orEmpty()
            when {
                path == "/api/v1/visits/600/reschedule" && request.method == HttpMethod.Post -> respond(
                    content = json.encodeToString(
                        VisitDto(
                            id = 601L,
                            userId = 1003L,
                            propertyId = 500L,
                            ownerId = 1002L,
                            requestedDate = "2026-06-15",
                            requestedTime = "14:30",
                            status = "PENDING",
                            rescheduledFromVisitId = 600L,
                            createdAtMillis = 1000L,
                            updatedAtMillis = 2000L
                        )
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/api/v1/reports/700/resolve" && request.method == HttpMethod.Post -> {
                    resolvedReportPayload = json.decodeFromString<ResolveReportRequestDto>(bodyBytes)
                    respond(
                        content = json.encodeToString(
                            ReportDto(
                                id = 700L,
                                userId = 1003L,
                                propertyId = 500L,
                                reason = "FAKE",
                                description = "Vérification requise",
                                status = resolvedReportPayload!!.status,
                                resolvedBy = 1001L,
                                resolvedAtMillis = 3000L,
                                createdAtMillis = 1000L
                            )
                        ),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path == "/api/v1/auth/login" && request.method == HttpMethod.Post -> respond(
                    content = json.encodeToString(
                        AuthResponseDto(
                            tokens = AuthTokensDto(accessToken = "owner_access", refreshToken = "owner_refresh", expiresIn = 3600L),
                            user = UserDto(
                                id = 1002L,
                                firstName = "Owner",
                                lastName = "One",
                                email = "owner.$unique@mada.mg",
                                role = "OWNER",
                                accountStatus = "ACTIVE",
                                emailVerified = true,
                                createdAtMillis = 1000L,
                                updatedAtMillis = 2000L
                            )
                        )
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond(
                    content = """{"error":"NOT_FOUND","message":"Unexpected $path"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
        }

        val apiClient = MadaImmoApiClient(tokenStorage = tokenStorage, baseUrl = "https://api.madaimmo.mg", engine = engine)
        val repo = RealEstateRepository(context = context, apiClientOverride = apiClient)

        val reschedResult = repo.rescheduleVisit(visitorId, visitId, "2026-06-15", "14:30")
        assertTrue(reschedResult.isSuccess)
        val updatedVisit = db.interactionDao().getVisitById(visitId)
        assertEquals(601L, updatedVisit?.serverId)
        assertEquals(600L, updatedVisit?.rescheduledFromVisitId)
        assertEquals("SYNCED", updatedVisit?.syncStatus)

        val resolveResult = repo.resolveReport(adminId, reportId, ReportStatus.RESOLVED)
        assertTrue(resolveResult.isSuccess)
        assertEquals("RESOLVED", resolvedReportPayload?.status)
        val updatedReport = db.interactionDao().getReportById(reportId)
        assertEquals(ReportStatus.RESOLVED, updatedReport?.status)
        assertEquals("SYNCED", updatedReport?.syncStatus)

        // Account switch resets incremental sync timestamp to 0L
        val authRepo = AuthRepository(
            context = context,
            apiClient = apiClient,
            fcmTokenManager = FcmTokenManager(context, apiClient, tokenStorage)
        )
        val switchLogin = authRepo.login(LoginRequest("owner.$unique@mada.mg", "Owner123!"))
        assertTrue(switchLogin.isSuccess)
        assertEquals(0L, tokenStorage.getLastSyncAtMillis())

        tokenStorage.clearSession()
    }

    @Test
    fun `SyncManager replays offline inquiry status update, visit reschedule, and property archive reactivate cleanly`(): Unit = runBlocking {
        val db = AppDatabase.getDatabase(context)
        val tokenStorage = DataStoreTokenStorage(context)
        tokenStorage.clearSession()

        val unique = System.nanoTime()
        val ownerId = db.userDao().insertUser(
            User(
                firstName = "Hanja",
                lastName = "Owner",
                email = "hanja.offline.$unique@mada.mg",
                passwordHash = JwtManager.hashPasswordSalted("Owner123!"),
                role = UserRole.OWNER,
                accountStatus = AccountStatus.ACTIVE,
                emailVerified = true,
                serverId = 2001L,
                syncStatus = "SYNCED"
            )
        )
        val buyerId = db.userDao().insertUser(
            User(
                firstName = "Faly",
                lastName = "Client",
                email = "faly.offline.$unique@mada.mg",
                passwordHash = JwtManager.hashPasswordSalted("Client123!"),
                role = UserRole.USER,
                accountStatus = AccountStatus.ACTIVE,
                emailVerified = true,
                serverId = 2002L,
                syncStatus = "SYNCED"
            )
        )

        tokenStorage.saveTokens(
            AuthTokens(accessToken = "offline_sync_access", refreshToken = "offline_sync_refresh", expiresIn = 3600L),
            User(
                id = ownerId,
                serverId = 2001L,
                firstName = "Hanja",
                lastName = "Owner",
                email = "hanja.offline.$unique@mada.mg",
                role = UserRole.OWNER,
                accountStatus = AccountStatus.ACTIVE
            )
        )

        val propId = db.propertyDao().insertProperty(
            Property(
                ownerId = ownerId,
                title = "Loft Ankorondrano",
                description = "Bien de test offline",
                price = 2_400_000.0,
                propertyType = PropertyType.APARTMENT,
                transactionType = TransactionType.RENT,
                address = "Ankorondrano",
                city = "Antananarivo",
                district = "Ankorondrano",
                latitude = -18.885,
                longitude = 47.525,
                area = 95.0,
                bedrooms = 2,
                bathrooms = 1,
                rooms = 3,
                status = PropertyStatus.PUBLISHED,
                serverId = 3001L,
                syncStatus = "SYNCED"
            )
        )

        val inquiryId = db.interactionDao().insertInquiry(
            PropertyInquiry(
                userId = buyerId,
                propertyId = propId,
                inquiryType = InquiryType.RENTAL,
                applicantName = "Faly Client",
                applicantEmail = "faly.offline.$unique@mada.mg",
                applicantPhone = "0341122334",
                message = "Offre offline",
                status = InquiryStatus.PENDING,
                serverId = 4001L,
                syncStatus = "SYNCED",
                clientMutationUuid = "inq-mut-$unique"
            )
        )

        val visitId = db.interactionDao().insertVisitRequest(
            VisitRequest(
                userId = buyerId,
                propertyId = propId,
                requestedDate = "2026-07-01",
                requestedTime = "09:00",
                status = VisitStatus.ACCEPTED,
                serverId = 5001L,
                syncStatus = "SYNCED",
                clientMutationUuid = "vis-mut-$unique"
            )
        )

        var networkOnline = false
        val calledEndpoints = mutableListOf<String>()
        val engine = MockEngine { request ->
            if (!networkOnline) {
                throw java.io.IOException("Offline mode")
            }
            val path = request.url.encodedPath
            val bodyBytes = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.toString(Charsets.UTF_8).orEmpty()
            calledEndpoints += "${request.method.value} $path"
            when {
                path == "/api/v1/inquiries/4001/status" && request.method == HttpMethod.Patch -> {
                    val req = json.decodeFromString<UpdateInquiryStatusRequestDto>(bodyBytes)
                    respond(
                        content = json.encodeToString(
                            InquiryDto(
                                id = 4001L,
                                userId = 2002L,
                                propertyId = 3001L,
                                ownerId = 2001L,
                                inquiryType = "RENTAL",
                                applicantName = "Faly Client",
                                applicantEmail = "faly.offline.$unique@mada.mg",
                                status = req.status,
                                processedByUserId = 2001L,
                                createdAtMillis = 1000L,
                                updatedAtMillis = 2000L
                            )
                        ),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path == "/api/v1/visits/5001/reschedule" && request.method == HttpMethod.Post -> respond(
                    content = json.encodeToString(
                        VisitDto(
                            id = 5002L,
                            userId = 2002L,
                            propertyId = 3001L,
                            ownerId = 2001L,
                            requestedDate = "2026-07-10",
                            requestedTime = "15:00",
                            status = "PENDING",
                            rescheduledFromVisitId = 5001L,
                            createdAtMillis = 1000L,
                            updatedAtMillis = 2000L
                        )
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/api/v1/properties/3001/archive" && request.method == HttpMethod.Post -> respond(
                    content = json.encodeToString(
                        PropertyDto(
                            id = 3001L,
                            ownerId = 2001L,
                            title = "Loft Ankorondrano",
                            description = "Bien de test offline",
                            price = 2_400_000.0,
                            propertyType = "APARTMENT",
                            transactionType = "RENT",
                            status = "ARCHIVED",
                            archivedReason = "Pause travaux",
                            createdAtMillis = 1000L,
                            updatedAtMillis = 2500L
                        )
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/api/v1/sync/pull" -> respond(
                    content = json.encodeToString(SyncPullResponseDto(serverTimestampMillis = 9000L)),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond(
                    content = """{"error":"NOT_FOUND","message":"Unexpected $path"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
        }

        val apiClient = MadaImmoApiClient(tokenStorage = tokenStorage, baseUrl = "https://api.madaimmo.mg", engine = engine)
        val repo = RealEstateRepository(context = context, apiClientOverride = apiClient)

        // Perform mutations offline
        assertTrue(repo.updateInquiryStatus(ownerId, inquiryId, InquiryStatus.ACCEPTED, null).isSuccess)
        assertTrue(repo.rescheduleVisit(buyerId, visitId, "2026-07-10", "15:00").isSuccess)
        assertTrue(repo.archivePropertyManually(ownerId, propId, "Pause travaux").isSuccess)

        assertEquals("PENDING_UPDATE", db.interactionDao().getInquiryById(inquiryId)?.syncStatus)
        assertEquals("PENDING_RESCHEDULE", db.interactionDao().getVisitById(visitId)?.syncStatus)
        assertEquals("PENDING_ARCHIVE", db.propertyDao().getPropertyByIdSync(propId)?.syncStatus)

        // Go online and run SyncManager
        networkOnline = true
        val syncManager = SyncManager(db, apiClient, tokenStorage)
        val report = syncManager.syncAll(db.userDao().getUserByIdSync(ownerId))

        assertTrue(report.pushedCount >= 3)
        assertTrue(calledEndpoints.contains("PATCH /api/v1/inquiries/4001/status"))
        assertTrue(calledEndpoints.contains("POST /api/v1/visits/5001/reschedule"))
        assertTrue(calledEndpoints.contains("POST /api/v1/properties/3001/archive"))

        val syncedInquiry = db.interactionDao().getInquiryById(inquiryId)
        val syncedVisit = db.interactionDao().getVisitById(visitId)
        val syncedProperty = db.propertyDao().getPropertyByIdSync(propId)
        assertEquals("SYNCED", syncedInquiry?.syncStatus)
        assertEquals(5002L, syncedVisit?.serverId)
        assertEquals(5001L, syncedVisit?.rescheduledFromVisitId)
        assertEquals("SYNCED", syncedVisit?.syncStatus)
        assertEquals("SYNCED", syncedProperty?.syncStatus)

        tokenStorage.clearSession()
    }

    @Test
    fun `SyncManager replays offline contract, rent schedule reconciliation, and payment submission without duplicates`(): Unit = runBlocking {
        val db = AppDatabase.getDatabase(context)
        val tokenStorage = DataStoreTokenStorage(context)
        tokenStorage.clearSession()

        val unique = System.nanoTime()
        val ownerId = db.userDao().insertUser(
            User(
                firstName = "Koto",
                lastName = "Owner",
                email = "koto.finance.$unique@mada.mg",
                passwordHash = JwtManager.hashPasswordSalted("Owner123!"),
                role = UserRole.OWNER,
                accountStatus = AccountStatus.ACTIVE,
                emailVerified = true,
                serverId = 6001L,
                syncStatus = "SYNCED"
            )
        )
        val clientId = db.userDao().insertUser(
            User(
                firstName = "Bema",
                lastName = "Tenant",
                email = "bema.finance.$unique@mada.mg",
                passwordHash = JwtManager.hashPasswordSalted("Tenant123!"),
                role = UserRole.USER,
                accountStatus = AccountStatus.ACTIVE,
                emailVerified = true,
                serverId = 6002L,
                syncStatus = "SYNCED"
            )
        )
        val propId = db.propertyDao().insertProperty(
            Property(
                ownerId = ownerId,
                title = "Studio Isoraka",
                description = "Pour contrat offline",
                price = 900_000.0,
                propertyType = PropertyType.STUDIO,
                transactionType = TransactionType.RENT,
                address = "Isoraka",
                city = "Antananarivo",
                district = "Isoraka",
                latitude = -18.905,
                longitude = 47.520,
                area = 38.0,
                bedrooms = 1,
                bathrooms = 1,
                rooms = 2,
                status = PropertyStatus.PUBLISHED,
                serverId = 7001L,
                syncStatus = "SYNCED"
            )
        )

        tokenStorage.saveTokens(
            AuthTokens(accessToken = "finance_access", refreshToken = "finance_refresh", expiresIn = 3600L),
            User(
                id = ownerId,
                serverId = 6001L,
                firstName = "Koto",
                lastName = "Owner",
                email = "koto.finance.$unique@mada.mg",
                role = UserRole.OWNER,
                accountStatus = AccountStatus.ACTIVE
            )
        )

        var networkOnline = false
        var submittedPaymentScheduleServerId: Long? = null
        var confirmedPaymentServerId: Long? = null
        val remoteScheduleDto = RentScheduleDto(
            id = 8801L,
            contractId = 8501L,
            propertyId = 7001L,
            payerUserId = 6002L,
            payerEmail = "bema.finance.$unique@mada.mg",
            ownerId = 6001L,
            installmentNumber = 1,
            periodLabel = "Loyer Mois 1",
            dueDate = "2026-08-05",
            amountMga = 900_000.0,
            status = "DUE",
            createdAtMillis = 1000L
        )

        val engine = MockEngine { request ->
            if (!networkOnline) {
                throw java.io.IOException("Network unavailable")
            }
            val path = request.url.encodedPath
            val bodyBytes = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.toString(Charsets.UTF_8).orEmpty()
            when {
                path == "/api/v1/contracts" && request.method == HttpMethod.Post -> {
                    val req = json.decodeFromString<CreateContractRequestDto>(bodyBytes)
                    respond(
                        content = json.encodeToString(
                            ContractDto(
                                id = 8501L,
                                contractReference = "CTR-SRV-8501",
                                propertyId = req.propertyId,
                                ownerId = 6001L,
                                clientUserId = 6002L,
                                clientName = req.clientName,
                                clientEmail = req.clientEmail,
                                contractType = req.contractType,
                                amountMga = req.amountMga,
                                depositAmountMga = req.depositAmountMga,
                                startDate = req.startDate,
                                status = "ACTIVE",
                                createdAtMillis = 1000L,
                                updatedAtMillis = 1500L
                            )
                        ),
                        status = HttpStatusCode.Created,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path == "/api/v1/rent-schedules" && request.method == HttpMethod.Get -> respond(
                    content = json.encodeToString(listOf(remoteScheduleDto)),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path == "/api/v1/payments" && request.method == HttpMethod.Post -> {
                    val req = json.decodeFromString<SubmitPaymentRequestDto>(bodyBytes)
                    submittedPaymentScheduleServerId = req.scheduleId
                    respond(
                        content = json.encodeToString(
                            PaymentTransactionDto(
                                id = 9101L,
                                scheduleId = req.scheduleId,
                                contractId = req.contractId,
                                propertyId = 7001L,
                                payerUserId = 6002L,
                                beneficiaryUserId = 6001L,
                                amountMga = req.amountMga,
                                paymentMethod = req.paymentMethod,
                                referenceCode = req.referenceCode,
                                status = "PENDING_CONFIRMATION",
                                submittedAtMillis = 2000L,
                                clientMutationUuid = req.clientMutationUuid
                            )
                        ),
                        status = HttpStatusCode.Created,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path == "/api/v1/payments/9101/confirm" && request.method == HttpMethod.Post -> {
                    confirmedPaymentServerId = 9101L
                    respond(
                        content = json.encodeToString(
                            PaymentReceiptDto(
                                id = 9201L,
                                receiptNumber = "QUITT-SRV-9201",
                                transactionId = 9101L,
                                scheduleId = 8801L,
                                contractId = 8501L,
                                propertyId = 7001L,
                                payerUserId = 6002L,
                                payerName = "Bema Tenant",
                                beneficiaryName = "Koto Owner",
                                propertyTitle = "Studio Isoraka",
                                periodLabel = "Loyer Mois 1",
                                amountMga = 900_000.0,
                                paymentMethod = "MVOLA",
                                referenceCode = "MVL-998877",
                                issuedAtMillis = 3000L
                            )
                        ),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
                path == "/api/v1/sync/pull" -> respond(
                    content = json.encodeToString(
                        SyncPullResponseDto(
                            serverTimestampMillis = 9999L,
                            rentSchedules = listOf(remoteScheduleDto)
                        )
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond(
                    content = """{"error":"NOT_FOUND","message":"Unexpected $path"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
        }

        val apiClient = MadaImmoApiClient(tokenStorage = tokenStorage, baseUrl = "https://api.madaimmo.mg", engine = engine)
        val financeRepo = FinanceAndContractRepository(
            database = db,
            apiClientProvider = { apiClient },
            tokenProvider = { tokenStorage.getAccessToken() }
        )

        // 1. Offline contract creation
        val contract = financeRepo.createContractWithSchedule(
            actorUserId = ownerId,
            propertyId = propId,
            clientName = "Bema Tenant",
            clientEmail = "bema.finance.$unique@mada.mg",
            clientPhone = "0345566778",
            contractType = TransactionType.RENT,
            amountMga = 900_000.0,
            depositAmountMga = 900_000.0,
            startDate = "05/08/2026",
            endDate = "",
            specialTerms = "Paiement mensuel",
            activateImmediately = true,
            rentalMonthsCount = 2
        ).getOrThrow()
        assertEquals("PENDING_CREATE", contract.syncStatus)

        val localSchedulesBefore = db.extensionDao().getRentSchedulesForContractSync(contract.id)
        assertEquals(2, localSchedulesBefore.size)
        val firstSchedule = localSchedulesBefore.first()

        // 2. Offline payment declaration + owner offline confirmation
        val tx = financeRepo.submitPaymentDeclaration(
            payerUserId = clientId,
            scheduleId = firstSchedule.id,
            amountMga = 900_000.0,
            paymentMethod = PaymentMethod.MVOLA,
            referenceCode = "MVL-998877"
        ).getOrThrow()
        assertEquals("PENDING_CREATE", tx.syncStatus)

        financeRepo.confirmOrRejectPayment(
            actorUserId = ownerId,
            transactionId = tx.id,
            confirm = true
        ).getOrThrow()

        // 3. Online SyncManager replays contract, reconciles schedule serverId, submits payment, confirms it, and pulls without duplicating schedule #1
        networkOnline = true
        val syncManager = SyncManager(db, apiClient, tokenStorage)
        val report = syncManager.syncAll(db.userDao().getUserByIdSync(ownerId))

        assertTrue(report.pushedCount >= 2)
        assertEquals(8801L, submittedPaymentScheduleServerId)
        assertEquals(9101L, confirmedPaymentServerId)

        val syncedContract = db.interactionDao().getContractById(contract.id)
        assertEquals(8501L, syncedContract?.serverId)
        assertEquals("CTR-SRV-8501", syncedContract?.contractReference)
        assertEquals("SYNCED", syncedContract?.syncStatus)

        val syncedTx = db.extensionDao().getPaymentTransactionById(tx.id)
        assertEquals(9101L, syncedTx?.serverId)
        assertEquals(PaymentTransactionStatus.CONFIRMED, syncedTx?.status)
        assertEquals("SYNCED", syncedTx?.syncStatus)

        val localSchedulesAfter = db.extensionDao().getRentSchedulesForContractSync(contract.id)
        assertEquals(2, localSchedulesAfter.size)
        assertEquals(8801L, localSchedulesAfter.first { it.installmentNumber == 1 }.serverId)

        tokenStorage.clearSession()
    }
}
