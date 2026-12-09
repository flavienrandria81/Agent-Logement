package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.example.data.analytics.DashboardAnalyticsEngine
import com.example.data.auth.AuthTokens
import com.example.data.auth.DataStoreTokenStorage
import com.example.data.local.AppDatabase
import com.example.data.local.DatabaseMigrations
import com.example.data.model.AccountStatus
import com.example.data.model.ContractStatus
import com.example.data.model.InquiryStatus
import com.example.data.model.InquiryType
import com.example.data.model.PaymentMethod
import com.example.data.model.Property
import com.example.data.model.PropertyInquiry
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.remote.AuthResponseDto
import com.example.data.remote.AuthTokensDto
import com.example.data.remote.CommissionRecordDto
import com.example.data.remote.ContractDto
import com.example.data.remote.InquiryDto
import com.example.data.remote.MadaImmoApiClient
import com.example.data.remote.OwnerSummaryDto
import com.example.data.remote.PaymentReceiptDto
import com.example.data.remote.PaymentTransactionDto
import com.example.data.remote.PropertyDto
import com.example.data.remote.SyncManager
import com.example.data.remote.SyncPullResponseDto
import com.example.data.remote.UserDto
import com.example.data.repository.FinanceAndContractRepository
import com.example.data.repository.RealEstateRepository
import com.example.di.DatabaseModule
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationAndSyncIntegrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var roomDb: AppDatabase
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    @Before
    fun setUp() {
        DatabaseModule.resetForTesting()
        context = ApplicationProvider.getApplicationContext()
        roomDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        DatabaseModule.setInstanceForTesting(roomDb)
    }

    @After
    fun tearDown() {
        runCatching { roomDb.close() }
        DatabaseModule.resetForTesting()
    }

    @Test
    fun migration14To15PreservesAllExistingRowsAndAddsSyncMetadataColumns() {
        val dbFile = tempFolder.newFile("legacy_v14.db")
        val legacySqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        legacySqlite.use { db ->
            val legacyTables = listOf(
                "users" to "CREATE TABLE users (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, firstName TEXT NOT NULL, lastName TEXT NOT NULL, email TEXT NOT NULL)",
                "properties" to "CREATE TABLE properties (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, ownerId INTEGER NOT NULL, title TEXT NOT NULL, price REAL NOT NULL)",
                "visit_requests" to "CREATE TABLE visit_requests (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, userId INTEGER NOT NULL, propertyId INTEGER NOT NULL, status TEXT NOT NULL)",
                "conversations" to "CREATE TABLE conversations (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, propertyId INTEGER NOT NULL)",
                "messages" to "CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, conversationId INTEGER NOT NULL, content TEXT NOT NULL)",
                "notifications" to "CREATE TABLE notifications (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, userId INTEGER NOT NULL, title TEXT NOT NULL)",
                "reports" to "CREATE TABLE reports (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, propertyId INTEGER NOT NULL, reason TEXT NOT NULL)",
                "property_inquiries" to "CREATE TABLE property_inquiries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, userId INTEGER NOT NULL, propertyId INTEGER NOT NULL, status TEXT NOT NULL)",
                "property_contracts" to "CREATE TABLE property_contracts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, contractReference TEXT NOT NULL, propertyId INTEGER NOT NULL)",
                "rent_schedules" to "CREATE TABLE rent_schedules (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, contractId INTEGER NOT NULL, installmentNumber INTEGER NOT NULL)",
                "payment_transactions" to "CREATE TABLE payment_transactions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, scheduleId INTEGER NOT NULL, amountMga REAL NOT NULL)",
                "payment_receipts" to "CREATE TABLE payment_receipts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, receiptNumber TEXT NOT NULL, transactionId INTEGER NOT NULL)",
                "commission_records" to "CREATE TABLE commission_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, contractId INTEGER NOT NULL, agentId INTEGER NOT NULL)"
            )
            legacyTables.forEach { (_, ddl) -> db.execSQL(ddl) }
            db.execSQL("INSERT INTO users (id, firstName, lastName, email) VALUES (10, 'Rova', 'Rakoto', 'rova@mada.mg')")
            db.execSQL("INSERT INTO properties (id, ownerId, title, price) VALUES (20, 10, 'Villa Ivandry', 350000000.0)")
            db.version = 14
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(15) {
                    override fun onCreate(db: SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        if (oldVersion == 14 && newVersion == 15) {
                            DatabaseMigrations.MIGRATION_14_15.migrate(db)
                        }
                    }
                })
                .build()
        )

        helper.writableDatabase.use { migratedDb ->
            migratedDb.query("SELECT id, firstName, email, serverId, syncStatus FROM users WHERE id = 10").use { c ->
                assertTrue("Pre-existing user row must survive v14->v15 migration", c.moveToFirst())
                assertEquals("Rova", c.getString(1))
                assertEquals("rova@mada.mg", c.getString(2))
                assertTrue(c.isNull(3))
                assertEquals("LOCAL_ONLY", c.getString(4))
            }
            migratedDb.query("SELECT id, ownerId, title, price, syncStatus, clientMutationUuid FROM properties WHERE id = 20").use { c ->
                assertTrue("Pre-existing property row must survive v14->v15 migration", c.moveToFirst())
                assertEquals(10L, c.getLong(1))
                assertEquals("Villa Ivandry", c.getString(2))
                assertEquals(350000000.0, c.getDouble(3), 0.01)
                assertEquals("LOCAL_ONLY", c.getString(4))
                assertTrue(c.isNull(5))
            }
            migratedDb.query("PRAGMA index_list('properties')").use { idxCursor ->
                val indexNames = mutableListOf<String>()
                while (idxCursor.moveToNext()) {
                    indexNames.add(idxCursor.getString(1))
                }
                assertTrue(indexNames.contains("index_properties_serverId"))
                assertTrue(indexNames.contains("index_properties_syncStatus"))
            }
        }
        helper.close()
    }

    @Test
    fun apiClientRefreshesTokenOn401AndSyncManagerRoundTripsOutboxAndPull() = runBlocking {
        val tokenStorage = DataStoreTokenStorage(context)
        val agent = User(
            id = 5L,
            firstName = "Hery",
            lastName = "Rabe",
            email = "hery.agent@madaimmo.mg",
            phone = "+261340000005",
            role = UserRole.AGENT,
            accountStatus = AccountStatus.ACTIVE,
            serverId = 500L,
            syncStatus = "SYNCED"
        )
        val owner = User(
            id = 6L,
            firstName = "Solo",
            lastName = "Andria",
            email = "solo.owner@madaimmo.mg",
            phone = "+261340000006",
            role = UserRole.OWNER,
            accountStatus = AccountStatus.ACTIVE,
            serverId = 600L,
            syncStatus = "SYNCED"
        )
        roomDb.userDao().insertUsers(listOf(agent, owner))
        tokenStorage.saveTokens(
            AuthTokens(accessToken = "expired_token", refreshToken = "valid_refresh_token"),
            agent
        )

        val localPendingProp = Property(
            id = 77L,
            ownerId = owner.id,
            managedByAgentId = agent.id,
            title = "Appartement Sambava",
            description = "Proche centre",
            price = 1_500_000.0,
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PENDING,
            commune = "Sambava",
            fokontany = "Sambava Centre",
            city = "Sambava",
            district = "Sambava Centre",
            latitude = -14.2667,
            longitude = 50.1667,
            area = 80.0,
            syncStatus = "PENDING_CREATE",
            clientMutationUuid = "mut-prop-001"
        )
        roomDb.propertyDao().insertProperty(localPendingProp)

        val seenAuthHeaders = mutableListOf<String?>()
        val now = System.currentTimeMillis()
        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path == "/api/v1/users/me" -> {
                    val auth = request.headers[HttpHeaders.Authorization]
                    seenAuthHeaders.add(auth)
                    if (auth == "Bearer expired_token") {
                        respond(
                            content = """{"status":401,"error":"UNAUTHORIZED","message":"Expired"}""",
                            status = HttpStatusCode.Unauthorized,
                            headers = headersOf(HttpHeaders.ContentType, "application/json")
                        )
                    } else {
                        respond(
                            content = json.encodeToString(
                                UserDto(
                                    id = 500L,
                                    firstName = "Hery",
                                    lastName = "Rabe",
                                    email = "hery.agent@madaimmo.mg",
                                    role = "AGENT",
                                    accountStatus = "ACTIVE",
                                    createdAtMillis = now,
                                    updatedAtMillis = now
                                )
                            ),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json")
                        )
                    }
                }
                path == "/api/v1/auth/refresh" -> respond(
                    content = json.encodeToString(
                        AuthResponseDto(
                            user = UserDto(
                                id = 500L,
                                firstName = "Hery",
                                lastName = "Rabe",
                                email = "hery.agent@madaimmo.mg",
                                role = "AGENT",
                                accountStatus = "ACTIVE",
                                createdAtMillis = now,
                                updatedAtMillis = now
                            ),
                            tokens = AuthTokensDto(
                                accessToken = "fresh_access_token",
                                refreshToken = "fresh_refresh_token",
                                expiresIn = 3600L
                            )
                        )
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
                path == "/api/v1/properties" -> respond(
                    content = json.encodeToString(
                        PropertyDto(
                            id = 9001L,
                            ownerId = 600L,
                            managedByAgentId = 500L,
                            title = "Appartement Sambava",
                            description = "Proche centre",
                            price = 1_500_000.0,
                            propertyType = "APARTMENT",
                            transactionType = "RENT",
                            status = "PENDING",
                            commune = "Sambava",
                            fokontany = "Sambava Centre",
                            city = "Sambava",
                            district = "Sambava Centre",
                            latitude = -14.2667,
                            longitude = 50.1667,
                            area = 80.0,
                            clientMutationUuid = "mut-prop-001",
                            createdAtMillis = now,
                            updatedAtMillis = now
                        )
                    ),
                    status = HttpStatusCode.Created,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
                path == "/api/v1/users/owners" -> respond(
                    content = json.encodeToString(
                        listOf(
                            OwnerSummaryDto(
                                id = 600L,
                                fullName = "Solo Andria",
                                email = "solo.owner@madaimmo.mg",
                                phone = "+261340000006"
                            )
                        )
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
                path == "/api/v1/sync/pull" -> respond(
                    content = json.encodeToString(
                        SyncPullResponseDto(
                            serverTimestampMillis = now,
                            properties = listOf(
                                PropertyDto(
                                    id = 9002L,
                                    ownerId = 600L,
                                    managedByAgentId = 500L,
                                    title = "Villa Nosy Be Synchronisée",
                                    description = "Vue mer",
                                    price = 420_000_000.0,
                                    propertyType = "VILLA",
                                    transactionType = "SALE",
                                    status = "PUBLISHED",
                                    commune = "Nosy Be",
                                    fokontany = "Ambatoloaka",
                                    city = "Nosy Be",
                                    district = "Ambatoloaka",
                                    latitude = -13.3833,
                                    longitude = 48.2167,
                                    area = 210.0,
                                    createdAtMillis = now,
                                    updatedAtMillis = now
                                )
                            ),
                            inquiries = listOf(
                                InquiryDto(
                                    id = 8001L,
                                    userId = 700L,
                                    propertyId = 9002L,
                                    ownerId = 600L,
                                    agentId = 500L,
                                    inquiryType = "PURCHASE",
                                    applicantName = "Miora Rasoa",
                                    applicantEmail = "miora@test.mg",
                                    proposedPrice = 400_000_000.0,
                                    status = "PENDING",
                                    createdAtMillis = now,
                                    updatedAtMillis = now
                                )
                            )
                        )
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
                else -> respond(
                    content = """{"status":404,"error":"NOT_FOUND","message":"Not found"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        }

        val apiClient = MadaImmoApiClient(tokenStorage = tokenStorage, baseUrl = "http://localhost:8080", engine = mockEngine)
        val meResult = apiClient.getMe()
        assertTrue("getMe must succeed after automatic 401 -> refresh -> replay", meResult.isSuccess)
        assertEquals(listOf("Bearer expired_token", "Bearer fresh_access_token"), seenAuthHeaders)

        val syncManager = SyncManager(database = roomDb, apiClient = apiClient, tokenStorage = tokenStorage)
        val report = syncManager.syncAll(agent)
        assertEquals(1, report.pushedCount)
        assertEquals(2, report.pulledCount)

        val pushedProp = roomDb.propertyDao().getPropertyByIdSync(77L)
        assertEquals(9001L, pushedProp?.serverId)
        assertEquals("SYNCED", pushedProp?.syncStatus)

        val pulledProp = roomDb.propertyDao().getPropertyByServerIdSync(9002L)
        assertNotNull("Pulled property must be inserted into Room", pulledProp)
        assertEquals(owner.id, pulledProp?.ownerId)
        assertEquals(agent.id, pulledProp?.managedByAgentId)

        val pulledInquiry = roomDb.interactionDao().getInquiryByServerIdSync(8001L)
        assertNotNull("Pulled inquiry must be inserted into Room", pulledInquiry)
        assertEquals(pulledProp?.id, pulledInquiry?.propertyId)
    }

    @Test
    fun businessRulesEnforceAgentOwnerSeparationReservationAndZeroDirectOwnerCommission() = runBlocking {
        val owner = User(
            id = 10L,
            firstName = "Owner",
            lastName = "Direct",
            email = "owner.direct@mada.mg",
            role = UserRole.OWNER,
            accountStatus = AccountStatus.ACTIVE
        )
        val agent = User(
            id = 11L,
            firstName = "Agent",
            lastName = "Mandate",
            email = "agent.mandate@mada.mg",
            role = UserRole.AGENT,
            accountStatus = AccountStatus.ACTIVE
        )
        val buyer = User(
            id = 12L,
            firstName = "Buyer",
            lastName = "Client",
            email = "buyer.client@mada.mg",
            role = UserRole.USER,
            accountStatus = AccountStatus.ACTIVE
        )
        roomDb.userDao().insertUsers(listOf(owner, agent, buyer))
        val repo = RealEstateRepository(context)

        // 1. AGENT sans ownerId doit échouer
        val missingOwner = repo.createProperty(
            userId = agent.id,
            title = "Bien sans proprio",
            description = "Test",
            price = 1_000_000.0,
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            address = "Lot 1",
            city = "Toamasina",
            district = "Tanambao",
            latitude = -18.15,
            longitude = 49.41,
            area = 60.0,
            bedrooms = 2,
            bathrooms = 1,
            rooms = 3,
            floor = 1,
            parking = false,
            images = listOf("https://example.com/1.jpg"),
            submitForValidation = true,
            ownerId = null
        )
        assertTrue(missingOwner.isFailure)

        // 2. AGENT avec ownerId == agent.id doit échouer
        val selfOwner = repo.createProperty(
            userId = agent.id,
            title = "Bien auto-attribué",
            description = "Test",
            price = 1_000_000.0,
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            address = "Lot 1",
            city = "Toamasina",
            district = "Tanambao",
            latitude = -18.15,
            longitude = 49.41,
            area = 60.0,
            bedrooms = 2,
            bathrooms = 1,
            rooms = 3,
            floor = 1,
            parking = false,
            images = listOf("https://example.com/1.jpg"),
            submitForValidation = true,
            ownerId = agent.id
        )
        assertTrue(selfOwner.isFailure)

        // 3. AGENT avec ownerId distinct valide -> ownerId != managedByAgentId
        val validAgentPropId = repo.createProperty(
            userId = agent.id,
            title = "Villa Mandat Toamasina",
            description = "Mandat distinct",
            price = 320_000_000.0,
            propertyType = PropertyType.VILLA,
            transactionType = TransactionType.SALE,
            address = "Bord de mer",
            city = "Toamasina",
            district = "Tanambao",
            latitude = -18.15,
            longitude = 49.41,
            area = 200.0,
            bedrooms = 4,
            bathrooms = 2,
            rooms = 6,
            floor = 1,
            parking = true,
            images = listOf("https://example.com/1.jpg"),
            submitForValidation = true,
            ownerId = owner.id
        ).getOrThrow()

        val savedProp = roomDb.propertyDao().getPropertyByIdSync(validAgentPropId)!!
        assertEquals(owner.id, savedProp.ownerId)
        assertEquals(agent.id, savedProp.managedByAgentId)
        assertNotEquals(savedProp.ownerId, savedProp.managedByAgentId)
        roomDb.propertyDao().updatePropertyStatus(validAgentPropId, PropertyStatus.PUBLISHED)

        // 4. Accepter une offre passe en RESERVED (jamais SOLD/RENTED automatique)
        val inqId = repo.createInquiry(
            userId = buyer.id,
            propertyId = validAgentPropId,
            inquiryType = InquiryType.PURCHASE,
            applicantName = buyer.fullName,
            applicantEmail = buyer.email,
            applicantPhone = "",
            message = "Offre ferme",
            proposedPrice = 310_000_000.0
        ).getOrThrow()

        repo.updateInquiryStatus(agent.id, inqId, InquiryStatus.ACCEPTED).getOrThrow()
        val afterAccept = roomDb.propertyDao().getPropertyByIdSync(validAgentPropId)!!
        assertEquals(PropertyStatus.RESERVED, afterAccept.status)
        assertNull(afterAccept.finalPrice)
        assertNull(afterAccept.archivedAt)

        // 5. DashboardAnalyticsEngine ne compte PAS une offre acceptée non finalisée comme revenu/transaction
        val analytics = DashboardAnalyticsEngine.computeAdminSnapshot(
            allProperties = listOf(com.example.data.model.PropertyWithDetails(property = afterAccept)),
            allUsers = listOf(owner, agent, buyer),
            allVisits = emptyList(),
            allInquiries = listOf(roomDb.interactionDao().getInquiryById(inqId)!!),
            allContracts = emptyList(),
            allPaymentTransactions = emptyList(),
            allPaymentReceipts = emptyList(),
            allCommissions = emptyList(),
            reports = emptyList()
        )
        assertEquals(0, analytics.confirmedSalesInPeriod)
        assertEquals(0, analytics.confirmedRentalsInPeriod)
        assertEquals(0.0, analytics.totalRevenueInPeriodMga, 0.01)

        // 6. Contrat OWNER direct sans AGENT -> 0 CommissionRecord
        val directOwnerPropId = repo.createProperty(
            userId = owner.id,
            title = "Appart Direct Mahajanga",
            description = "Sans agent",
            price = 1_200_000.0,
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            address = "Mahajanga Be",
            city = "Mahajanga",
            district = "Mahajanga Be",
            latitude = -15.7167,
            longitude = 46.3167,
            area = 70.0,
            bedrooms = 2,
            bathrooms = 1,
            rooms = 3,
            floor = 1,
            parking = false,
            images = listOf("https://example.com/2.jpg"),
            submitForValidation = true
        ).getOrThrow()

        val financeRepo = FinanceAndContractRepository(roomDb)
        val directContract = financeRepo.createContractWithSchedule(
            actorUserId = owner.id,
            propertyId = directOwnerPropId,
            clientName = buyer.fullName,
            clientEmail = buyer.email,
            clientPhone = "",
            contractType = TransactionType.RENT,
            amountMga = 1_200_000.0,
            depositAmountMga = 1_200_000.0,
            startDate = "2026-07-01",
            endDate = "2027-06-30",
            specialTerms = "",
            activateImmediately = true,
            rentalMonthsCount = 3
        ).getOrThrow()

        assertNull(directContract.agentId)
        assertEquals(0.0, directContract.commissionRate, 0.001)
        val schedules = roomDb.extensionDao().getRentSchedulesForContractSync(directContract.id)
        val firstTx = financeRepo.submitPaymentDeclaration(
            payerUserId = buyer.id,
            scheduleId = schedules.first().id,
            amountMga = 1_200_000.0,
            paymentMethod = PaymentMethod.MVOLA,
            referenceCode = "MVL-998877"
        ).getOrThrow()
        financeRepo.confirmOrRejectPayment(owner.id, firstTx.id, confirm = true).getOrThrow()

        assertNull(roomDb.extensionDao().getBaseCommissionForContractSync(directContract.id))
        assertNull(roomDb.extensionDao().getCommissionForPaymentSync(firstTx.id))
    }

    @Test
    fun migration15To16PreservesAllFinanceRowsAndAllowsNullableForeignKeys() {
        val dbFile = tempFolder.newFile("legacy_v15.db")
        val legacySqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        legacySqlite.use { db ->
            db.execSQL("CREATE TABLE property_contracts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, contractReference TEXT NOT NULL, propertyId INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE rent_schedules (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, contractId INTEGER NOT NULL, installmentNumber INTEGER NOT NULL)")
            db.execSQL(
                """
                CREATE TABLE payment_transactions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    scheduleId INTEGER NOT NULL,
                    contractId INTEGER NOT NULL,
                    propertyId INTEGER NOT NULL,
                    payerUserId INTEGER NOT NULL,
                    beneficiaryUserId INTEGER NOT NULL,
                    amountMga REAL NOT NULL,
                    paymentMethod TEXT NOT NULL,
                    referenceCode TEXT NOT NULL,
                    note TEXT NOT NULL,
                    status TEXT NOT NULL,
                    submittedAt INTEGER NOT NULL,
                    confirmedByUserId INTEGER DEFAULT NULL,
                    confirmedAt INTEGER DEFAULT NULL,
                    rejectionReason TEXT NOT NULL,
                    serverId INTEGER DEFAULT NULL,
                    syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                    lastSyncedAt INTEGER DEFAULT NULL,
                    clientMutationUuid TEXT DEFAULT NULL,
                    FOREIGN KEY(scheduleId) REFERENCES rent_schedules(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE payment_receipts (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    receiptNumber TEXT NOT NULL,
                    transactionId INTEGER NOT NULL,
                    scheduleId INTEGER NOT NULL,
                    contractId INTEGER NOT NULL,
                    propertyId INTEGER NOT NULL,
                    payerUserId INTEGER NOT NULL,
                    payerName TEXT NOT NULL,
                    beneficiaryName TEXT NOT NULL,
                    propertyTitle TEXT NOT NULL,
                    periodLabel TEXT NOT NULL,
                    amountMga REAL NOT NULL,
                    paymentMethod TEXT NOT NULL,
                    referenceCode TEXT NOT NULL,
                    issuedAt INTEGER NOT NULL,
                    serverId INTEGER DEFAULT NULL,
                    syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                    lastSyncedAt INTEGER DEFAULT NULL,
                    clientMutationUuid TEXT DEFAULT NULL,
                    FOREIGN KEY(transactionId) REFERENCES payment_transactions(id) ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE commission_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    contractId INTEGER NOT NULL,
                    propertyId INTEGER NOT NULL,
                    paymentTransactionId INTEGER DEFAULT NULL,
                    agentId INTEGER NOT NULL,
                    ownerId INTEGER NOT NULL,
                    transactionType TEXT NOT NULL,
                    baseAmountMga REAL NOT NULL,
                    ratePercent REAL NOT NULL,
                    totalCommissionMga REAL NOT NULL,
                    agentAmountMga REAL NOT NULL,
                    platformAmountMga REAL NOT NULL,
                    status TEXT NOT NULL,
                    payoutReference TEXT NOT NULL,
                    validatedByAdminId INTEGER DEFAULT NULL,
                    validatedAt INTEGER DEFAULT NULL,
                    paidByAdminId INTEGER DEFAULT NULL,
                    paidAt INTEGER DEFAULT NULL,
                    notes TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    serverId INTEGER DEFAULT NULL,
                    syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                    lastSyncedAt INTEGER DEFAULT NULL,
                    clientMutationUuid TEXT DEFAULT NULL,
                    FOREIGN KEY(contractId) REFERENCES property_contracts(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("INSERT INTO property_contracts (id, contractReference, propertyId) VALUES (1, 'CTR-001', 1)")
            db.execSQL("INSERT INTO rent_schedules (id, contractId, installmentNumber) VALUES (1, 1, 1)")
            db.execSQL(
                """
                INSERT INTO payment_transactions (
                    id, scheduleId, contractId, propertyId, payerUserId, beneficiaryUserId,
                    amountMga, paymentMethod, referenceCode, note, status, submittedAt, rejectionReason
                ) VALUES (1, 1, 1, 1, 2, 3, 1500000.0, 'MVOLA', 'MV-01', '', 'CONFIRMED', 1000, '')
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO payment_receipts (
                    id, receiptNumber, transactionId, scheduleId, contractId, propertyId,
                    payerUserId, payerName, beneficiaryName, propertyTitle, periodLabel,
                    amountMga, paymentMethod, referenceCode, issuedAt
                ) VALUES (1, 'QUITT-1', 1, 1, 1, 1, 2, 'Client', 'Owner', 'Villa', 'Mois 1', 1500000.0, 'MVOLA', 'MV-01', 1000)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO commission_records (
                    id, contractId, propertyId, agentId, ownerId, transactionType,
                    baseAmountMga, ratePercent, totalCommissionMga, agentAmountMga, platformAmountMga,
                    status, payoutReference, notes, createdAt
                ) VALUES (1, 1, 1, 4, 3, 'RENT', 1500000.0, 10.0, 150000.0, 105000.0, 45000.0, 'CALCULATED', '', '', 1000)
                """.trimIndent()
            )
            db.version = 15
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(16) {
                    override fun onCreate(db: SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        if (oldVersion == 15 && newVersion == 16) {
                            DatabaseMigrations.MIGRATION_15_16.migrate(db)
                        }
                    }
                })
                .build()
        )

        helper.writableDatabase.use { migratedDb ->
            migratedDb.query("SELECT id, scheduleId, amountMga FROM payment_transactions WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1L, c.getLong(1))
                assertEquals(1500000.0, c.getDouble(2), 0.01)
            }
            migratedDb.execSQL(
                """
                INSERT INTO payment_transactions (
                    scheduleId, contractId, propertyId, payerUserId, beneficiaryUserId,
                    amountMga, paymentMethod, referenceCode, note, status, submittedAt, rejectionReason
                ) VALUES (NULL, 1, 1, 2, 3, 250000000.0, 'BANK_TRANSFER', 'VIR-SALE', '', 'CONFIRMED', 2000, '')
                """.trimIndent()
            )
            migratedDb.execSQL(
                """
                INSERT INTO payment_receipts (
                    receiptNumber, transactionId, scheduleId, contractId, propertyId,
                    payerUserId, payerName, beneficiaryName, propertyTitle, periodLabel,
                    amountMga, paymentMethod, referenceCode, issuedAt
                ) VALUES ('QUITT-SALE-1', 2, NULL, 1, 1, 2, 'Client', 'Owner', 'Villa', 'Acquisition', 250000000.0, 'BANK_TRANSFER', 'VIR-SALE', 2000)
                """.trimIndent()
            )
            migratedDb.execSQL(
                """
                INSERT INTO commission_records (
                    contractId, propertyId, agentId, ownerId, transactionType,
                    baseAmountMga, ratePercent, totalCommissionMga, agentAmountMga, platformAmountMga,
                    status, payoutReference, notes, createdAt
                ) VALUES (1, 1, NULL, 3, 'SALE', 250000000.0, 5.0, 12500000.0, 0.0, 12500000.0, 'CALCULATED', '', 'Plateforme', 2000)
                """.trimIndent()
            )
            migratedDb.query("SELECT scheduleId FROM payment_transactions WHERE referenceCode = 'VIR-SALE'").use { c ->
                assertTrue(c.moveToFirst())
                assertTrue(c.isNull(0))
            }
            migratedDb.query("SELECT agentId FROM commission_records WHERE transactionType = 'SALE'").use { c ->
                assertTrue(c.moveToFirst())
                assertTrue(c.isNull(0))
            }
        }
        helper.close()
    }

    @Test
    fun syncManagerPreservesSalePaymentsAndPlatformCommissionsAndSkipsUnsyncedOwnerPush() = runBlocking {
        val tokenStorage = DataStoreTokenStorage(context)
        val localUnsyncedOwner = User(
            id = 88L,
            firstName = "Local",
            lastName = "Owner",
            email = "localonly@mada.mg",
            role = UserRole.OWNER,
            accountStatus = AccountStatus.ACTIVE,
            serverId = null,
            syncStatus = "LOCAL_ONLY"
        )
        roomDb.userDao().insertUser(localUnsyncedOwner)
        roomDb.propertyDao().insertProperty(
            Property(
                id = 89L,
                ownerId = localUnsyncedOwner.id,
                title = "Bien avec proprio non sync",
                description = "Doit attendre serverId du propriétaire",
                price = 100_000_000.0,
                propertyType = PropertyType.LAND,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PENDING,
                commune = "Antsirabe",
                fokontany = "Centre",
                city = "Antsirabe",
                district = "Centre",
                latitude = -19.8659,
                longitude = 47.0333,
                syncStatus = "PENDING_CREATE",
                clientMutationUuid = "mut-unsynced-owner"
            )
        )

        var propertyPostAttempted = false
        val now = System.currentTimeMillis()
        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            when (path) {
                "/api/v1/properties" -> {
                    propertyPostAttempted = true
                    respond("{}", HttpStatusCode.Created, headersOf(HttpHeaders.ContentType, "application/json"))
                }
                "/api/v1/sync/pull" -> respond(
                    content = json.encodeToString(
                        SyncPullResponseDto(
                            serverTimestampMillis = now,
                            properties = listOf(
                                PropertyDto(
                                    id = 9100L,
                                    ownerId = 610L,
                                    title = "Terrain Vente Directe",
                                    description = "Sans agent",
                                    price = 150_000_000.0,
                                    propertyType = "LAND",
                                    transactionType = "SALE",
                                    status = "SOLD",
                                    city = "Antananarivo",
                                    commune = "Antananarivo",
                                    createdAtMillis = now,
                                    updatedAtMillis = now
                                )
                            ),
                            contracts = listOf(
                                ContractDto(
                                    id = 9200L,
                                    contractReference = "CTR-SALE-9200",
                                    propertyId = 9100L,
                                    ownerId = 610L,
                                    clientUserId = 611L,
                                    agentId = null,
                                    clientName = "Acheteur Sale",
                                    clientEmail = "acheteur@mada.mg",
                                    contractType = "SALE",
                                    amountMga = 150_000_000.0,
                                    startDate = "2026-09-01",
                                    status = "COMPLETED",
                                    createdAtMillis = now,
                                    updatedAtMillis = now
                                )
                            ),
                            payments = listOf(
                                PaymentTransactionDto(
                                    id = 9300L,
                                    scheduleId = null,
                                    contractId = 9200L,
                                    propertyId = 9100L,
                                    payerUserId = 611L,
                                    beneficiaryUserId = 610L,
                                    amountMga = 150_000_000.0,
                                    paymentMethod = "BANK_TRANSFER",
                                    referenceCode = "VIR-9300",
                                    status = "CONFIRMED",
                                    submittedAtMillis = now,
                                    confirmedAtMillis = now
                                )
                            ),
                            receipts = listOf(
                                PaymentReceiptDto(
                                    id = 9400L,
                                    receiptNumber = "QUITT-MDG-2026-9400",
                                    transactionId = 9300L,
                                    scheduleId = null,
                                    contractId = 9200L,
                                    propertyId = 9100L,
                                    payerUserId = 611L,
                                    payerName = "Acheteur Sale",
                                    beneficiaryName = "Propriétaire",
                                    propertyTitle = "Terrain Vente Directe",
                                    periodLabel = "Acquisition",
                                    amountMga = 150_000_000.0,
                                    paymentMethod = "BANK_TRANSFER",
                                    referenceCode = "VIR-9300",
                                    issuedAtMillis = now
                                )
                            ),
                            commissions = listOf(
                                CommissionRecordDto(
                                    id = 9500L,
                                    contractId = 9200L,
                                    propertyId = 9100L,
                                    paymentTransactionId = 9300L,
                                    agentId = null,
                                    ownerId = 610L,
                                    transactionType = "SALE",
                                    baseAmountMga = 150_000_000.0,
                                    ratePercent = 2.0,
                                    totalCommissionMga = 3_000_000.0,
                                    agentAmountMga = 0.0,
                                    platformAmountMga = 3_000_000.0,
                                    status = "CALCULATED",
                                    notes = "Plateforme uniquement",
                                    createdAtMillis = now
                                )
                            )
                        )
                    ),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
                else -> respond("{}", HttpStatusCode.NotFound)
            }
        }

        val apiClient = MadaImmoApiClient(tokenStorage = tokenStorage, baseUrl = "http://localhost:8080", engine = mockEngine)
        tokenStorage.saveTokens(AuthTokens("tok", "ref"), localUnsyncedOwner)
        val syncManager = SyncManager(database = roomDb, apiClient = apiClient, tokenStorage = tokenStorage)
        val report = syncManager.syncAll(localUnsyncedOwner)

        assertTrue("Property without owner serverId must not push raw local ID to backend", !propertyPostAttempted)
        assertEquals(0, report.pushedCount)
        assertEquals(5, report.pulledCount)

        val syncedSalePay = roomDb.interactionDao().getPaymentTransactionByServerIdSync(9300L)
        assertNotNull("SALE payment with null scheduleId must be persisted in Room", syncedSalePay)
        assertNull(syncedSalePay?.scheduleId)

        val syncedSaleReceipt = roomDb.interactionDao().getPaymentReceiptByServerIdOrNumberSync(9400L, "QUITT-MDG-2026-9400")
        assertNotNull("SALE receipt with null scheduleId must be persisted in Room", syncedSaleReceipt)
        assertNull(syncedSaleReceipt?.scheduleId)

        val syncedPlatformComm = roomDb.extensionDao().getCommissionForPaymentSync(syncedSalePay!!.id)
        assertNotNull("Platform-only commission with null agentId must be persisted in Room", syncedPlatformComm)
        assertNull(syncedPlatformComm?.agentId)
    }
}

