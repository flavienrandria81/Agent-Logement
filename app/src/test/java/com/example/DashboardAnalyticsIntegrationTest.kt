package com.example

import android.content.Context
import android.content.ContextWrapper
import com.example.data.analytics.DashboardAnalyticsEngine
import com.example.data.local.AppDatabase
import com.example.data.local.ExtensionDao
import com.example.data.local.GeoDao
import com.example.data.local.InteractionDao
import com.example.data.local.LegalDocumentDao
import com.example.data.local.PropertyDao
import com.example.data.local.SecurityDao
import com.example.data.local.UserDao
import com.example.data.model.AccountStatus
import com.example.data.model.CommissionConfig
import com.example.data.model.CommissionRecord
import com.example.data.model.CommissionStatus
import com.example.data.model.ContractEvent
import com.example.data.model.ContractStatus
import com.example.data.model.FinancialAuditLog
import com.example.data.model.IdentityDocument
import com.example.data.model.IdentityReviewLog
import com.example.data.model.IdentityVerificationStatus
import com.example.data.model.InquiryStatus
import com.example.data.model.InquiryType
import com.example.data.model.Notification
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PaymentTransactionStatus
import com.example.data.model.Property
import com.example.data.model.PropertyChangeLog
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyInquiry
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.RentSchedule
import com.example.data.model.RentScheduleStatus
import com.example.data.model.Report
import com.example.data.model.SecurityAuditLog
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.VisitRequest
import com.example.data.model.VisitStatus
import com.example.data.repository.RealEstateRepository
import com.example.di.DatabaseModule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicLong

class DashboardAnalyticsIntegrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var filesRoot: File
    private lateinit var fakeContext: Context
    private lateinit var fakeDb: AppDatabase
    private lateinit var repository: RealEstateRepository

    private val idGen = AtomicLong(1000L)
    private val dayMs = 86_400_000L

    private val usersFlow = MutableStateFlow<List<User>>(emptyList())
    private val propertiesFlow = MutableStateFlow<List<Property>>(emptyList())
    private val imagesFlow = MutableStateFlow<List<PropertyImage>>(emptyList())
    private val visitsFlow = MutableStateFlow<List<VisitRequest>>(emptyList())
    private val inquiriesFlow = MutableStateFlow<List<PropertyInquiry>>(emptyList())
    private val reportsFlow = MutableStateFlow<List<Report>>(emptyList())
    private val contractsFlow = MutableStateFlow<List<PropertyContract>>(emptyList())
    private val contractEventsFlow = MutableStateFlow<List<ContractEvent>>(emptyList())
    private val schedulesFlow = MutableStateFlow<List<RentSchedule>>(emptyList())
    private val transactionsFlow = MutableStateFlow<List<PaymentTransaction>>(emptyList())
    private val receiptsFlow = MutableStateFlow<List<PaymentReceipt>>(emptyList())
    private val auditLogsFlow = MutableStateFlow<List<FinancialAuditLog>>(emptyList())
    private val commissionConfigFlow = MutableStateFlow<CommissionConfig?>(null)
    private val commissionsFlow = MutableStateFlow<List<CommissionRecord>>(emptyList())
    private val identityDocsFlow = MutableStateFlow<List<IdentityDocument>>(emptyList())
    private val identityLogsFlow = MutableStateFlow<List<IdentityReviewLog>>(emptyList())
    private val notifications = mutableListOf<Notification>()
    private val changeLogs = mutableListOf<PropertyChangeLog>()
    private val securityLogs = mutableListOf<SecurityAuditLog>()

    private val adminUser = User(
        id = 1L,
        firstName = "Admin",
        lastName = "MadaImmo",
        email = "admin@madaimmo.mg",
        role = UserRole.ADMIN,
        accountStatus = AccountStatus.ACTIVE
    )
    private val ownerA = User(
        id = 2L,
        firstName = "Rivo",
        lastName = "Rakoto",
        email = "rivo@owner.mg",
        role = UserRole.OWNER,
        accountStatus = AccountStatus.ACTIVE
    )
    private val ownerB = User(
        id = 3L,
        firstName = "Fanja",
        lastName = "Rabe",
        email = "fanja@owner.mg",
        role = UserRole.OWNER,
        accountStatus = AccountStatus.PENDING_APPROVAL
    )
    private val agentA = User(
        id = 4L,
        firstName = "Hery",
        lastName = "AgentA",
        email = "hery@agenta.mg",
        role = UserRole.AGENT,
        accountStatus = AccountStatus.ACTIVE
    )
    private val agentB = User(
        id = 5L,
        firstName = "Noro",
        lastName = "AgentB",
        email = "noro@agentb.mg",
        role = UserRole.AGENT,
        accountStatus = AccountStatus.ACTIVE
    )
    private val clientUser = User(
        id = 6L,
        firstName = "Aina",
        lastName = "Client",
        email = "aina@client.mg",
        role = UserRole.USER,
        accountStatus = AccountStatus.ACTIVE
    )

    @Before
    fun setUp() {
        filesRoot = tempFolder.newFolder("app_files")
        usersFlow.value = emptyList()
        propertiesFlow.value = emptyList()
        imagesFlow.value = emptyList()
        visitsFlow.value = emptyList()
        inquiriesFlow.value = emptyList()
        reportsFlow.value = emptyList()
        contractsFlow.value = emptyList()
        contractEventsFlow.value = emptyList()
        schedulesFlow.value = emptyList()
        transactionsFlow.value = emptyList()
        receiptsFlow.value = emptyList()
        auditLogsFlow.value = emptyList()
        commissionConfigFlow.value = null
        commissionsFlow.value = emptyList()
        identityDocsFlow.value = emptyList()
        identityLogsFlow.value = emptyList()
        notifications.clear()
        changeLogs.clear()
        securityLogs.clear()

        val fakeUserDao = createFakeUserDao()
        val fakePropertyDao = createFakePropertyDao()
        val fakeInteractionDao = createFakeInteractionDao()
        val fakeSecurityDao = createFakeSecurityDao()
        val fakeExtensionDao = createFakeExtensionDao()
        val mockGeoDao = Proxy.newProxyInstance(
            GeoDao::class.java.classLoader,
            arrayOf(GeoDao::class.java)
        ) { _, _, _ -> null } as GeoDao
        val mockLegalDao = Proxy.newProxyInstance(
            LegalDocumentDao::class.java.classLoader,
            arrayOf(LegalDocumentDao::class.java)
        ) { _, _, _ -> null } as LegalDocumentDao

        fakeDb = object : AppDatabase() {
            override fun userDao(): UserDao = fakeUserDao
            override fun propertyDao(): PropertyDao = fakePropertyDao
            override fun interactionDao(): InteractionDao = fakeInteractionDao
            override fun securityDao(): SecurityDao = fakeSecurityDao
            override fun geoDao(): GeoDao = mockGeoDao
            override fun legalDocumentDao(): LegalDocumentDao = mockLegalDao
            override fun extensionDao(): ExtensionDao = fakeExtensionDao
            override fun clearAllTables() {}
            override fun createInvalidationTracker(): androidx.room.InvalidationTracker {
                throw UnsupportedOperationException()
            }
            override fun createOpenHelper(config: androidx.room.DatabaseConfiguration): androidx.sqlite.db.SupportSQLiteOpenHelper {
                throw UnsupportedOperationException()
            }
        }

        fakeContext = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = filesRoot
        }

        DatabaseModule.setInstanceForTesting(fakeDb)
        repository = RealEstateRepository(fakeContext)
    }

    @After
    fun tearDown() {
        DatabaseModule.resetForTesting()
    }

    @Test
    fun emptyDatabase_returnsZeroCountsAndEmptySeriesWithoutFakeData() = runBlocking {
        usersFlow.value = listOf(adminUser, ownerA, ownerB, agentA, agentB, clientUser)

        val adminSnapshot = repository.analyticsRepository.observeAdminDashboard(
            actor = adminUser,
            periodDays = 30,
            isAllTime = false
        ).first()

        assertEquals(0, adminSnapshot.propertyStatusCounts.total)
        assertEquals(0, adminSnapshot.visitStatusCounts.total)
        assertTrue(adminSnapshot.publishedPropertiesSeries.isEmpty())
        assertTrue(adminSnapshot.transactionsSeries.isEmpty())
        assertTrue(adminSnapshot.revenueSeries.isEmpty())
        assertTrue(adminSnapshot.commissionsSeries.isEmpty())

        val agentSnapshot = repository.analyticsRepository.observeAgentDashboard(actor = agentA).first()
        assertEquals(0, agentSnapshot.propertyStatusCounts.total)
        assertEquals(0, agentSnapshot.visitStatusCounts.total)
        assertTrue(agentSnapshot.publishedSeries.isEmpty())
        assertTrue(agentSnapshot.visitsSeries.isEmpty())
        assertTrue(agentSnapshot.commissionsSeries.isEmpty())

        val ownerSnapshot = repository.analyticsRepository.observeOwnerDashboard(actor = ownerA).first()
        assertEquals(0, ownerSnapshot.propertyStatusCounts.total)
        assertEquals(0, ownerSnapshot.visitStatusCounts.total)
        assertTrue(ownerSnapshot.listingsSeries.isEmpty())
        assertTrue(ownerSnapshot.paymentHistorySeries.isEmpty())
    }

    @Test
    fun adminDashboard_reflectsRealDataAndUpdatesReactively() = runBlocking {
        val now = System.currentTimeMillis()
        usersFlow.value = listOf(
            adminUser.copy(createdAt = now - 20 * dayMs),
            ownerA.copy(createdAt = now - 12 * dayMs),
            ownerB.copy(createdAt = now - 8 * dayMs),
            agentA.copy(createdAt = now - 5 * dayMs),
            agentB.copy(createdAt = now - 2 * dayMs),
            clientUser.copy(createdAt = now - 1 * dayMs)
        )

        propertiesFlow.value = listOf(
            Property(
                id = 101L,
                ownerId = ownerA.id,
                managedByAgentId = agentA.id,
                title = "Villa Ivandry",
                description = "Grande villa",
                price = 450_000_000.0,
                propertyType = PropertyType.VILLA,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                city = "Antananarivo",
                createdAt = now - 10 * dayMs
            ),
            Property(
                id = 102L,
                ownerId = ownerA.id,
                managedByAgentId = agentA.id,
                title = "Appartement Ankorondrano",
                description = "T3 lumineux",
                price = 2_500_000.0,
                propertyType = PropertyType.APARTMENT,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.RENTED,
                city = "Antananarivo",
                createdAt = now - 6 * dayMs,
                transactionDate = now - 3 * dayMs
            ),
            Property(
                id = 103L,
                ownerId = ownerB.id,
                managedByAgentId = agentB.id,
                title = "Terrain Talatamaty",
                description = "Terrain constructible",
                price = 90_000_000.0,
                propertyType = PropertyType.LAND,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.SOLD,
                city = "Antananarivo",
                createdAt = now - 4 * dayMs,
                transactionDate = now - 2 * dayMs
            )
        )

        visitsFlow.value = listOf(
            VisitRequest(
                id = 201L,
                userId = clientUser.id,
                propertyId = 101L,
                requestedDate = "2026-12-01",
                requestedTime = "10:00",
                status = VisitStatus.COMPLETED,
                createdAt = now - 2 * dayMs
            ),
            VisitRequest(
                id = 202L,
                userId = clientUser.id,
                propertyId = 102L,
                requestedDate = "2026-12-10",
                requestedTime = "14:00",
                status = VisitStatus.PENDING,
                createdAt = now - 1 * dayMs
            )
        )

        contractsFlow.value = listOf(
            PropertyContract(
                id = 301L,
                contractReference = "CTR-2026-01",
                propertyId = 102L,
                ownerId = ownerA.id,
                clientUserId = clientUser.id,
                agentId = agentA.id,
                clientName = clientUser.fullName,
                clientEmail = clientUser.email,
                contractType = TransactionType.RENT,
                amount = 2_500_000.0,
                startDate = "2026-12-01",
                status = ContractStatus.ACTIVE,
                createdAt = now - 3 * dayMs
            )
        )
        transactionsFlow.value = listOf(
            PaymentTransaction(
                id = 501L,
                scheduleId = 401L,
                contractId = 301L,
                propertyId = 102L,
                payerUserId = clientUser.id,
                beneficiaryUserId = ownerA.id,
                amountMga = 2_500_000.0,
                paymentMethod = PaymentMethod.MVOLA,
                referenceCode = "MV-001",
                status = PaymentTransactionStatus.CONFIRMED,
                submittedAt = now - dayMs,
                confirmedByUserId = ownerA.id,
                confirmedAt = now - dayMs
            )
        )
        commissionsFlow.value = listOf(
            CommissionRecord(
                id = 601L,
                contractId = 301L,
                propertyId = 102L,
                agentId = agentA.id,
                ownerId = ownerA.id,
                transactionType = TransactionType.RENT,
                baseAmountMga = 2_500_000.0,
                ratePercent = 10.0,
                totalCommissionMga = 250_000.0,
                agentAmountMga = 175_000.0,
                platformAmountMga = 75_000.0,
                status = CommissionStatus.VALIDATED,
                createdAt = now - dayMs
            )
        )

        val initial = repository.analyticsRepository.observeAdminDashboard(
            actor = adminUser,
            periodDays = 30,
            isAllTime = false
        ).first()

        assertEquals(6, initial.totalUsers)
        assertEquals(2, initial.ownersCount)
        assertEquals(2, initial.agentsCount)
        assertEquals(1, initial.pendingProApprovalsCount)
        assertEquals(3, initial.propertyStatusCounts.total)
        assertEquals(1, initial.propertyStatusCounts.available)
        assertEquals(1, initial.propertyStatusCounts.rented)
        assertEquals(1, initial.propertyStatusCounts.sold)
        assertEquals(1, initial.propertyCategoryCounts.houses)
        assertEquals(1, initial.propertyCategoryCounts.apartments)
        assertEquals(1, initial.propertyCategoryCounts.lands)
        assertEquals(2, initial.visitStatusCounts.total)
        assertEquals(1, initial.visitStatusCounts.completed)
        assertEquals(1, initial.visitStatusCounts.pending)
        assertEquals(1, initial.confirmedRentalsInPeriod)
        assertEquals(1, initial.confirmedSalesInPeriod)
        assertEquals(92_500_000.0, initial.totalRevenueInPeriodMga, 0.01)
        assertEquals(250_000.0, initial.commissionSummary.totalGrossMga, 0.01)
        assertEquals(250_000.0, initial.commissionSummary.validatedMga, 0.01)
        assertTrue(initial.publishedPropertiesSeries.sumOf { it.value.toDouble() } >= 1.0)
        assertTrue(initial.topProfessionals.any { it.user.id == agentA.id && it.propertiesCount == 2 })

        // Mutate live state: insert new commercial property and mark Villa Ivandry SOLD
        propertiesFlow.value = propertiesFlow.value.map {
            if (it.id == 101L) it.copy(status = PropertyStatus.SOLD, transactionDate = now, updatedAt = now) else it
        } + Property(
            id = 104L,
            ownerId = ownerA.id,
            title = "Local Analakely",
            description = "Boutique",
            price = 5_000_000.0,
            propertyType = PropertyType.COMMERCIAL,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo",
            createdAt = now
        )

        val updated = repository.analyticsRepository.observeAdminDashboard(
            actor = adminUser,
            periodDays = 30,
            isAllTime = false
        ).first()

        assertEquals(4, updated.propertyStatusCounts.total)
        assertEquals(1, updated.propertyStatusCounts.available)
        assertEquals(1, updated.propertyStatusCounts.rented)
        assertEquals(2, updated.propertyStatusCounts.sold)
        assertEquals(1, updated.propertyCategoryCounts.commercial)
        assertEquals(2, updated.confirmedSalesInPeriod)
    }

    @Test
    fun ownerAndAgentDashboards_enforceStrictUserIsolationAndAccurateFinancials() = runBlocking {
        val now = System.currentTimeMillis()
        usersFlow.value = listOf(adminUser, ownerA, ownerB.copy(accountStatus = AccountStatus.ACTIVE), agentA, agentB, clientUser)

        propertiesFlow.value = listOf(
            Property(
                id = 1L,
                ownerId = ownerA.id,
                managedByAgentId = agentA.id,
                title = "Bien OwnerA + AgentA",
                description = "Desc",
                price = 3_000_000.0,
                propertyType = PropertyType.APARTMENT,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.RENTED,
                city = "Antananarivo",
                createdAt = now - 5 * dayMs,
                transactionDate = now - 2 * dayMs
            ),
            Property(
                id = 2L,
                ownerId = ownerA.id,
                managedByAgentId = agentA.id,
                title = "Maison OwnerA + AgentA",
                description = "Desc",
                price = 300_000_000.0,
                propertyType = PropertyType.HOUSE,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                city = "Antananarivo",
                createdAt = now - 3 * dayMs
            ),
            Property(
                id = 3L,
                ownerId = ownerB.id,
                managedByAgentId = agentB.id,
                title = "Terrain OwnerB + AgentB",
                description = "Desc",
                price = 120_000_000.0,
                propertyType = PropertyType.LAND,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.SOLD,
                city = "Toamasina",
                createdAt = now - 4 * dayMs,
                transactionDate = now - dayMs
            )
        )

        visitsFlow.value = listOf(
            VisitRequest(id = 11L, userId = clientUser.id, propertyId = 1L, requestedDate = "2026-12-01", requestedTime = "09:00", status = VisitStatus.COMPLETED, createdAt = now - 2 * dayMs),
            VisitRequest(id = 12L, userId = clientUser.id, propertyId = 2L, requestedDate = "2026-12-08", requestedTime = "11:00", status = VisitStatus.PENDING, createdAt = now - dayMs),
            VisitRequest(id = 13L, userId = clientUser.id, propertyId = 3L, requestedDate = "2026-12-09", requestedTime = "15:00", status = VisitStatus.PENDING, createdAt = now - dayMs)
        )

        inquiriesFlow.value = listOf(
            PropertyInquiry(id = 21L, userId = clientUser.id, propertyId = 1L, inquiryType = InquiryType.RENTAL, applicantName = "Aina", applicantEmail = "aina@client.mg", status = InquiryStatus.ACCEPTED, createdAt = now - 3 * dayMs),
            PropertyInquiry(id = 22L, userId = clientUser.id, propertyId = 3L, inquiryType = InquiryType.PURCHASE, applicantName = "Aina", applicantEmail = "aina@client.mg", status = InquiryStatus.PENDING, createdAt = now - dayMs)
        )

        contractsFlow.value = listOf(
            PropertyContract(id = 31L, contractReference = "C-A", propertyId = 1L, ownerId = ownerA.id, clientUserId = clientUser.id, agentId = agentA.id, clientName = "Aina", clientEmail = "aina@client.mg", contractType = TransactionType.RENT, amount = 3_000_000.0, startDate = "2026-12-01", status = ContractStatus.ACTIVE, createdAt = now - 2 * dayMs),
            PropertyContract(id = 32L, contractReference = "C-B", propertyId = 3L, ownerId = ownerB.id, clientUserId = clientUser.id, agentId = agentB.id, clientName = "Aina", clientEmail = "aina@client.mg", contractType = TransactionType.SALE, amount = 120_000_000.0, startDate = "2026-12-02", status = ContractStatus.COMPLETED, completedAt = now - dayMs, createdAt = now - dayMs)
        )

        schedulesFlow.value = listOf(
            RentSchedule(id = 41L, contractId = 31L, propertyId = 1L, payerUserId = clientUser.id, ownerId = ownerA.id, agentId = agentA.id, installmentNumber = 1, periodLabel = "Mois 1", dueDateMillis = now - dayMs, dueDateLabel = "2026-12-01", amountMga = 3_000_000.0, status = RentScheduleStatus.PAID, paidAt = now - dayMs),
            RentSchedule(id = 42L, contractId = 31L, propertyId = 1L, payerUserId = clientUser.id, ownerId = ownerA.id, agentId = agentA.id, installmentNumber = 2, periodLabel = "Mois 2", dueDateMillis = now + 20 * dayMs, dueDateLabel = "2027-01-01", amountMga = 3_000_000.0, status = RentScheduleStatus.DUE),
            RentSchedule(id = 43L, contractId = 32L, propertyId = 3L, payerUserId = clientUser.id, ownerId = ownerB.id, agentId = agentB.id, installmentNumber = 1, periodLabel = "Acompte", dueDateMillis = now - dayMs, dueDateLabel = "2026-12-02", amountMga = 120_000_000.0, status = RentScheduleStatus.PAID, paidAt = now - dayMs)
        )

        transactionsFlow.value = listOf(
            PaymentTransaction(id = 51L, scheduleId = 41L, contractId = 31L, propertyId = 1L, payerUserId = clientUser.id, beneficiaryUserId = ownerA.id, amountMga = 3_000_000.0, paymentMethod = PaymentMethod.BANK_TRANSFER, referenceCode = "VIR-A", status = PaymentTransactionStatus.CONFIRMED, submittedAt = now - dayMs, confirmedByUserId = ownerA.id, confirmedAt = now - dayMs),
            PaymentTransaction(id = 52L, scheduleId = 43L, contractId = 32L, propertyId = 3L, payerUserId = clientUser.id, beneficiaryUserId = ownerB.id, amountMga = 120_000_000.0, paymentMethod = PaymentMethod.BANK_TRANSFER, referenceCode = "VIR-B", status = PaymentTransactionStatus.CONFIRMED, submittedAt = now - dayMs, confirmedByUserId = ownerB.id, confirmedAt = now - dayMs)
        )

        receiptsFlow.value = listOf(
            PaymentReceipt(id = 61L, receiptNumber = "QUIT-A", transactionId = 51L, scheduleId = 41L, contractId = 31L, propertyId = 1L, payerUserId = clientUser.id, payerName = "Aina", beneficiaryName = "Rivo", propertyTitle = "Bien OwnerA", periodLabel = "Mois 1", amountMga = 3_000_000.0, paymentMethod = PaymentMethod.BANK_TRANSFER, referenceCode = "VIR-A", issuedAt = now - dayMs),
            PaymentReceipt(id = 62L, receiptNumber = "QUIT-B", transactionId = 52L, scheduleId = 43L, contractId = 32L, propertyId = 3L, payerUserId = clientUser.id, payerName = "Aina", beneficiaryName = "Fanja", propertyTitle = "Terrain OwnerB", periodLabel = "Acompte", amountMga = 120_000_000.0, paymentMethod = PaymentMethod.BANK_TRANSFER, referenceCode = "VIR-B", issuedAt = now - dayMs)
        )

        commissionsFlow.value = listOf(
            CommissionRecord(id = 71L, contractId = 31L, propertyId = 1L, agentId = agentA.id, ownerId = ownerA.id, transactionType = TransactionType.RENT, baseAmountMga = 3_000_000.0, ratePercent = 10.0, totalCommissionMga = 300_000.0, agentAmountMga = 210_000.0, platformAmountMga = 90_000.0, status = CommissionStatus.PAID, createdAt = now - dayMs),
            CommissionRecord(id = 72L, contractId = 32L, propertyId = 3L, agentId = agentB.id, ownerId = ownerB.id, transactionType = TransactionType.SALE, baseAmountMga = 120_000_000.0, ratePercent = 5.0, totalCommissionMga = 6_000_000.0, agentAmountMga = 4_200_000.0, platformAmountMga = 1_800_000.0, status = CommissionStatus.VALIDATED, createdAt = now - dayMs)
        )

        val ownerASnap = repository.analyticsRepository.observeOwnerDashboard(actor = ownerA).first()
        assertEquals(2, ownerASnap.propertyStatusCounts.total)
        assertEquals(1, ownerASnap.propertyStatusCounts.available)
        assertEquals(1, ownerASnap.propertyStatusCounts.rented)
        assertEquals(0, ownerASnap.propertyStatusCounts.sold)
        assertEquals(2, ownerASnap.visitStatusCounts.total)
        assertEquals(1, ownerASnap.visitStatusCounts.completed)
        assertEquals(1, ownerASnap.visitStatusCounts.pending)
        assertEquals(1, ownerASnap.rentalInquiriesCount)
        assertEquals(0, ownerASnap.purchaseInquiriesCount)
        assertEquals(3_000_000.0, ownerASnap.totalCollectedIncomeMga, 0.01)
        assertEquals(3_000_000.0, ownerASnap.pendingSchedulesAmountMga, 0.01)
        assertEquals(1, ownerASnap.paidSchedulesCount)
        assertEquals(1, ownerASnap.dueSchedulesCount)
        assertEquals(1, ownerASnap.activeContractsCount)
        assertEquals(0, ownerASnap.completedContractsCount)

        val agentASnap = repository.analyticsRepository.observeAgentDashboard(actor = agentA).first()
        assertEquals(2, agentASnap.propertyStatusCounts.total)
        assertEquals(1, agentASnap.propertyStatusCounts.available)
        assertEquals(1, agentASnap.propertyStatusCounts.rented)
        assertEquals(0, agentASnap.propertyStatusCounts.sold)
        assertEquals(2, agentASnap.visitStatusCounts.total)
        assertEquals(1, agentASnap.visitStatusCounts.completed)
        assertEquals(1, agentASnap.visitStatusCounts.activeScheduled)
        assertEquals(1, agentASnap.realizedRentalsCount)
        assertEquals(0, agentASnap.realizedSalesCount)
        assertEquals(210_000.0, agentASnap.commissionSummary.totalAgentMga, 0.01)
        assertEquals(210_000.0, agentASnap.commissionSummary.paidMga, 0.01)
        assertEquals(3_000_000.0, agentASnap.collectedPaymentsMga, 0.01)

        val ownerATx = repository.financeAndContractRepository.getPaymentTransactionsForUser(ownerA).first()
        assertEquals(1, ownerATx.size)
        assertEquals("VIR-A", ownerATx.first().referenceCode)

        val agentAReceipts = repository.financeAndContractRepository.getReceiptsForUser(agentA).first()
        assertEquals(1, agentAReceipts.size)
        assertEquals("QUIT-A", agentAReceipts.first().receiptNumber)

        val agentAVisits = repository.getVisitsWithDetails(agentA.id, UserRole.AGENT).first()
        assertEquals(2, agentAVisits.size)
        assertFalse(agentAVisits.any { it.property.id == 3L })

        val nonAdminAttempt = repository.analyticsRepository.observeAdminDashboard(actor = ownerA).first()
        assertEquals(0, nonAdminAttempt.totalUsers)
        assertEquals(0, nonAdminAttempt.propertyStatusCounts.total)
    }

    @Test
    fun periodWindowFiltering_includesOnlyEventsWithinSelectedWindow() {
        val now = 1_800_000_000_000L
        val timestamps = listOf(
            now - 10 * dayMs,
            now - 2 * dayMs,
            now - 1 * dayMs
        )

        val sevenDays = DashboardAnalyticsEngine.buildCountSeries(
            timestamps = timestamps,
            periodDays = 7,
            isAllTime = false,
            nowMillis = now
        )
        assertEquals(7, sevenDays.size)
        assertEquals(2, sevenDays.sumOf { it.value.toInt() })

        val allTime = DashboardAnalyticsEngine.buildCountSeries(
            timestamps = timestamps,
            periodDays = 3650,
            isAllTime = true,
            nowMillis = now
        )
        assertEquals(6, allTime.size)
        assertEquals(3, allTime.sumOf { it.value.toInt() })
    }

    private fun createFakeUserDao(): UserDao {
        return Proxy.newProxyInstance(
            UserDao::class.java.classLoader,
            arrayOf(UserDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getAllUsers" -> usersFlow
                "getUserByIdSync" -> usersFlow.value.firstOrNull { it.id == args[0] as Long }
                "getUserById" -> usersFlow.map { list -> list.firstOrNull { it.id == args[0] as Long } }
                else -> null
            }
        } as UserDao
    }

    private fun createFakePropertyDao(): PropertyDao {
        return Proxy.newProxyInstance(
            PropertyDao::class.java.classLoader,
            arrayOf(PropertyDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getAllProperties" -> propertiesFlow
                "getPropertiesByOwner" -> propertiesFlow.map { list -> list.filter { it.ownerId == args[0] as Long } }
                "getPropertiesByAgent" -> propertiesFlow.map { list -> list.filter { it.managedByAgentId == args[0] as Long } }
                "getAllPropertyImages" -> imagesFlow
                "getPropertyByIdSync" -> propertiesFlow.value.firstOrNull { it.id == args[0] as Long }
                else -> null
            }
        } as PropertyDao
    }

    private fun createFakeInteractionDao(): InteractionDao {
        return Proxy.newProxyInstance(
            InteractionDao::class.java.classLoader,
            arrayOf(InteractionDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getAllVisits" -> visitsFlow
                "getVisitsByUser" -> visitsFlow.map { list -> list.filter { it.userId == args[0] as Long } }
                "getVisitsForOwner" -> visitsFlow.map { list ->
                    val ownerPropIds = propertiesFlow.value.filter { it.ownerId == args[0] as Long }.map { it.id }.toSet()
                    list.filter { it.propertyId in ownerPropIds }
                }
                "getVisitsForAgent" -> visitsFlow.map { list ->
                    val agentPropIds = propertiesFlow.value.filter { it.managedByAgentId == args[0] as Long }.map { it.id }.toSet()
                    list.filter { it.propertyId in agentPropIds }
                }
                "getAllInquiries" -> inquiriesFlow
                "getInquiriesByUser" -> inquiriesFlow.map { list -> list.filter { it.userId == args[0] as Long } }
                "getInquiriesForOwner" -> inquiriesFlow.map { list ->
                    val ownerPropIds = propertiesFlow.value.filter { it.ownerId == args[0] as Long }.map { it.id }.toSet()
                    list.filter { it.propertyId in ownerPropIds }
                }
                "getInquiriesForAgent" -> inquiriesFlow.map { list ->
                    val agentPropIds = propertiesFlow.value.filter { it.managedByAgentId == args[0] as Long }.map { it.id }.toSet()
                    list.filter { it.propertyId in agentPropIds }
                }
                "getAllContracts" -> contractsFlow
                "getContractsForOwner" -> contractsFlow.map { list -> list.filter { it.ownerId == args[0] as Long } }
                "getContractsForAgent" -> contractsFlow.map { list ->
                    val agentId = args[0] as Long
                    val agentPropIds = propertiesFlow.value.filter { it.managedByAgentId == agentId }.map { it.id }.toSet()
                    list.filter { it.agentId == agentId || it.propertyId in agentPropIds }
                }
                "getAllReports" -> reportsFlow
                else -> null
            }
        } as InteractionDao
    }

    private fun createFakeSecurityDao(): SecurityDao {
        return object : SecurityDao {
            override suspend fun insertLog(log: SecurityAuditLog): Long = idGen.incrementAndGet()
            override fun getAllLogs(): Flow<List<SecurityAuditLog>> = MutableStateFlow(securityLogs)
            override fun getThreatLogs(): Flow<List<SecurityAuditLog>> = MutableStateFlow(emptyList())
            override fun getThreatCount(): Flow<Int> = MutableStateFlow(0)
            override suspend fun getRecentLogsSync(limit: Int): List<SecurityAuditLog> = securityLogs
            override suspend fun clearAllLogs() {}
        }
    }

    private fun createFakeExtensionDao(): ExtensionDao {
        return object : ExtensionDao {
            override fun getEventsForContract(contractId: Long): Flow<List<ContractEvent>> = contractEventsFlow
            override suspend fun getEventsForContractSync(contractId: Long): List<ContractEvent> = emptyList()
            override suspend fun insertContractEvent(event: ContractEvent): Long = 1L

            override fun getAllRentSchedules(): Flow<List<RentSchedule>> = schedulesFlow
            override fun getRentSchedulesForContract(contractId: Long): Flow<List<RentSchedule>> = schedulesFlow
            override suspend fun getRentSchedulesForContractSync(contractId: Long): List<RentSchedule> = emptyList()
            override fun getRentSchedulesForClient(userId: Long, email: String): Flow<List<RentSchedule>> = schedulesFlow
            override fun getRentSchedulesForOwner(ownerId: Long): Flow<List<RentSchedule>> =
                schedulesFlow.map { list -> list.filter { it.ownerId == ownerId } }
            override fun getRentSchedulesForAgent(agentId: Long): Flow<List<RentSchedule>> =
                schedulesFlow.map { list ->
                    val agentPropIds = propertiesFlow.value.filter { it.managedByAgentId == agentId }.map { it.id }.toSet()
                    list.filter { it.agentId == agentId || it.propertyId in agentPropIds }
                }
            override suspend fun getRentScheduleById(scheduleId: Long): RentSchedule? = null
            override suspend fun insertRentSchedules(schedules: List<RentSchedule>): List<Long> = emptyList()
            override suspend fun updateRentScheduleStatus(scheduleId: Long, status: RentScheduleStatus, paidAt: Long?) {}
            override suspend fun updateRentScheduleSyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?) {}
            override suspend fun waiveUnpaidSchedulesForContract(contractId: Long) {}

            override fun getAllPaymentTransactions(): Flow<List<PaymentTransaction>> = transactionsFlow
            override fun getPaymentTransactionsForOwner(ownerId: Long): Flow<List<PaymentTransaction>> =
                transactionsFlow.map { list ->
                    val ownerContractIds = contractsFlow.value.filter { it.ownerId == ownerId }.map { it.id }.toSet()
                    val ownerPropIds = propertiesFlow.value.filter { it.ownerId == ownerId }.map { it.id }.toSet()
                    list.filter { it.contractId in ownerContractIds || it.propertyId in ownerPropIds }
                }
            override fun getPaymentTransactionsForAgent(agentId: Long): Flow<List<PaymentTransaction>> =
                transactionsFlow.map { list ->
                    val agentContractIds = contractsFlow.value.filter { it.agentId == agentId }.map { it.id }.toSet()
                    val agentPropIds = propertiesFlow.value.filter { it.managedByAgentId == agentId }.map { it.id }.toSet()
                    list.filter { it.contractId in agentContractIds || it.propertyId in agentPropIds }
                }
            override fun getPaymentTransactionsForClient(userId: Long): Flow<List<PaymentTransaction>> =
                transactionsFlow.map { list -> list.filter { it.payerUserId == userId } }
            override fun getTransactionsForContract(contractId: Long): Flow<List<PaymentTransaction>> = transactionsFlow
            override suspend fun getPaymentTransactionById(transactionId: Long): PaymentTransaction? = null
            override suspend fun getPaymentTransactionByMutationUuidSync(uuid: String): PaymentTransaction? = null
            override suspend fun getPendingSyncPaymentTransactions(): List<PaymentTransaction> = emptyList()
            override suspend fun countPendingTransactionsForSchedule(scheduleId: Long): Int = 0
            override suspend fun insertPaymentTransaction(transaction: PaymentTransaction): Long = 1L
            override suspend fun updatePaymentTransactionDecision(transactionId: Long, status: PaymentTransactionStatus, actorUserId: Long, confirmedAt: Long, rejectionReason: String) {}
            override suspend fun updatePaymentTransactionSyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?) {}

            override fun getAllPaymentReceipts(): Flow<List<PaymentReceipt>> = receiptsFlow
            override fun getPaymentReceiptsForUser(userId: Long): Flow<List<PaymentReceipt>> =
                receiptsFlow.map { list -> list.filter { it.payerUserId == userId } }
            override fun getPaymentReceiptsForOwner(ownerId: Long): Flow<List<PaymentReceipt>> =
                receiptsFlow.map { list ->
                    val ownerContractIds = contractsFlow.value.filter { it.ownerId == ownerId }.map { it.id }.toSet()
                    val ownerPropIds = propertiesFlow.value.filter { it.ownerId == ownerId }.map { it.id }.toSet()
                    list.filter { it.contractId in ownerContractIds || it.propertyId in ownerPropIds }
                }
            override fun getPaymentReceiptsForAgent(agentId: Long): Flow<List<PaymentReceipt>> =
                receiptsFlow.map { list ->
                    val agentContractIds = contractsFlow.value.filter { it.agentId == agentId }.map { it.id }.toSet()
                    val agentPropIds = propertiesFlow.value.filter { it.managedByAgentId == agentId }.map { it.id }.toSet()
                    list.filter { it.contractId in agentContractIds || it.propertyId in agentPropIds }
                }
            override suspend fun getReceiptByTransactionId(transactionId: Long): PaymentReceipt? = null
            override suspend fun countReceiptsSync(): Int = receiptsFlow.value.size
            override suspend fun insertPaymentReceipt(receipt: PaymentReceipt): Long = 1L

            override fun getRecentFinancialAuditLogs(limit: Int): Flow<List<FinancialAuditLog>> = auditLogsFlow
            override fun getFinancialAuditLogsForOwner(ownerId: Long, limit: Int): Flow<List<FinancialAuditLog>> = auditLogsFlow
            override fun getFinancialAuditLogsForAgent(agentId: Long, limit: Int): Flow<List<FinancialAuditLog>> = auditLogsFlow
            override fun getFinancialAuditLogsForContract(contractId: Long): Flow<List<FinancialAuditLog>> = auditLogsFlow
            override suspend fun insertFinancialAuditLog(log: FinancialAuditLog): Long = 1L

            override fun getIdentityDocumentsForUser(userId: Long): Flow<List<IdentityDocument>> = identityDocsFlow
            override suspend fun getIdentityDocumentsForUserSync(userId: Long): List<IdentityDocument> = emptyList()
            override fun getAllIdentityDocuments(): Flow<List<IdentityDocument>> = identityDocsFlow
            override suspend fun getIdentityDocumentById(docId: Long): IdentityDocument? = null
            override suspend fun insertIdentityDocument(doc: IdentityDocument): Long = 1L
            override suspend fun updateIdentityDocumentReview(docId: Long, status: IdentityVerificationStatus, notes: String, adminId: Long, reviewedAt: Long) {}
            override fun getIdentityReviewLogsForUser(userId: Long): Flow<List<IdentityReviewLog>> = identityLogsFlow
            override fun getAllIdentityReviewLogs(limit: Int): Flow<List<IdentityReviewLog>> = identityLogsFlow
            override suspend fun insertIdentityReviewLog(log: IdentityReviewLog): Long = 1L

            override fun getCommissionConfig(): Flow<CommissionConfig?> = commissionConfigFlow
            override suspend fun getCommissionConfigSync(): CommissionConfig? = null
            override suspend fun upsertCommissionConfig(config: CommissionConfig) {}
            override fun getAllCommissions(): Flow<List<CommissionRecord>> = commissionsFlow
            override fun getCommissionsForAgent(agentId: Long): Flow<List<CommissionRecord>> =
                commissionsFlow.map { list -> list.filter { it.agentId == agentId } }
            override fun getCommissionsForOwner(ownerId: Long): Flow<List<CommissionRecord>> =
                commissionsFlow.map { list -> list.filter { it.ownerId == ownerId } }
            override suspend fun getCommissionById(commissionId: Long): CommissionRecord? = null
            override suspend fun getBaseCommissionForContractSync(contractId: Long): CommissionRecord? = null
            override suspend fun getCommissionForPaymentSync(transactionId: Long): CommissionRecord? = null
            override suspend fun insertCommissionRecord(record: CommissionRecord): Long = 1L
            override suspend fun markCommissionValidated(commissionId: Long, adminId: Long, validatedAt: Long, notes: String) {}
            override suspend fun markCommissionPaid(commissionId: Long, adminId: Long, paidAt: Long, payoutReference: String, notes: String) {}
            override suspend fun markCommissionCancelled(commissionId: Long, notes: String) {}
        }
    }
}
