package com.example

import android.content.Context
import com.example.data.auth.ForbiddenException
import com.example.data.legal.LegalFileValidationException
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
import com.example.data.model.IdentityDocType
import com.example.data.model.IdentityDocument
import com.example.data.model.IdentityReviewLog
import com.example.data.model.IdentityVerificationStatus
import com.example.data.model.Notification
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PaymentTransactionStatus
import com.example.data.model.Property
import com.example.data.model.PropertyChangeLog
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.RentSchedule
import com.example.data.model.RentScheduleStatus
import com.example.data.model.SecurityAuditLog
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.VisitRequest
import com.example.data.model.VisitStatus
import com.example.data.repository.FinanceAndContractRepository
import com.example.data.repository.IdentityVerificationRepository
import com.example.data.repository.RealEstateRepository
import com.example.di.DatabaseModule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicLong

class ExtensionModulesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var filesRoot: File
    private lateinit var privateKycDir: File
    private lateinit var fakeContext: Context
    private lateinit var fakeDb: AppDatabase
    private lateinit var financeRepo: FinanceAndContractRepository
    private lateinit var identityRepo: IdentityVerificationRepository
    private lateinit var realEstateRepo: RealEstateRepository

    private val idGen = AtomicLong(1000L)

    private val usersFlow = MutableStateFlow<List<User>>(emptyList())
    private val propertiesFlow = MutableStateFlow<List<Property>>(emptyList())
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
    private val visitsFlow = MutableStateFlow<List<VisitRequest>>(emptyList())
    private val notifications = mutableListOf<Notification>()
    private val changeLogs = mutableListOf<PropertyChangeLog>()
    private val securityLogs = mutableListOf<SecurityAuditLog>()

    private lateinit var userClient: User
    private lateinit var userOther: User
    private lateinit var ownerUser: User
    private lateinit var agentUser: User
    private lateinit var pendingAgentUser: User
    private lateinit var adminUser: User

    private lateinit var rentalProperty: Property
    private lateinit var saleProperty: Property
    private lateinit var draftProperty: Property

    private val validPdfBytes = "%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF".toByteArray()
    private val validPngBytes = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
    )

    @Before
    fun setUp() {
        filesRoot = tempFolder.newFolder("app_files")
        privateKycDir = File(filesRoot, IdentityVerificationRepository.PRIVATE_IDENTITY_DIR).apply { mkdirs() }

        userClient = User(
            id = 1L, firstName = "Lina", lastName = "Rakoto",
            email = "lina@madaimmo.mg", role = UserRole.USER, accountStatus = AccountStatus.ACTIVE
        )
        userOther = User(
            id = 2L, firstName = "Bema", lastName = "Rabe",
            email = "bema@madaimmo.mg", role = UserRole.USER, accountStatus = AccountStatus.ACTIVE
        )
        ownerUser = User(
            id = 3L, firstName = "Claire", lastName = "Rasoa",
            email = "claire@madaimmo.mg", role = UserRole.OWNER, accountStatus = AccountStatus.ACTIVE
        )
        agentUser = User(
            id = 4L, firstName = "Marc", lastName = "Andria",
            email = "marc@agence.mg", role = UserRole.AGENT, accountStatus = AccountStatus.ACTIVE,
            professionalLicense = "CPI-MDG-077"
        )
        pendingAgentUser = User(
            id = 5L, firstName = "Nivo", lastName = "Randria",
            email = "nivo@agence.mg", role = UserRole.AGENT, accountStatus = AccountStatus.PENDING_APPROVAL
        )
        adminUser = User(
            id = 99L, firstName = "Admin", lastName = "MadaImmo",
            email = "admin@madaimmo.mg", role = UserRole.ADMIN, accountStatus = AccountStatus.ACTIVE
        )
        usersFlow.value = listOf(userClient, userOther, ownerUser, agentUser, pendingAgentUser, adminUser)

        rentalProperty = Property(
            id = 201L, ownerId = ownerUser.id, managedByAgentId = agentUser.id,
            title = "Appartement Ivandry", description = "Standing T3",
            price = 2_400_000.0, propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT, status = PropertyStatus.PUBLISHED,
            city = "Antananarivo"
        )
        saleProperty = Property(
            id = 202L, ownerId = ownerUser.id, managedByAgentId = agentUser.id,
            title = "Villa Ambatobe", description = "Villa T5",
            price = 450_000_000.0, propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE, status = PropertyStatus.PUBLISHED,
            city = "Antananarivo"
        )
        draftProperty = Property(
            id = 203L, ownerId = ownerUser.id, managedByAgentId = null,
            title = "Terrain non publié", description = "En brouillon",
            price = 80_000_000.0, propertyType = PropertyType.LAND,
            transactionType = TransactionType.SALE, status = PropertyStatus.DRAFT,
            city = "Toamasina"
        )
        propertiesFlow.value = listOf(rentalProperty, saleProperty, draftProperty)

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
        visitsFlow.value = emptyList()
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

        fakeContext = object : android.content.ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = filesRoot
        }

        DatabaseModule.setInstanceForTesting(fakeDb)

        val directTx: suspend (suspend () -> Any?) -> Any? = { block -> block() }
        financeRepo = FinanceAndContractRepository(fakeDb, runInTransaction = directTx)
        identityRepo = IdentityVerificationRepository(
            context = fakeContext,
            database = fakeDb,
            privateStorageRootDir = privateKycDir,
            runInTransaction = directTx
        )
        realEstateRepo = RealEstateRepository(fakeContext)
    }

    @After
    fun tearDown() {
        DatabaseModule.resetForTesting()
    }

    @Test
    fun testContractCreationRbacSchedulesClientConfirmationAndCancellation() = runBlocking {

        val unauthorized = financeRepo.createContractWithSchedule(
            actorUserId = userClient.id,
            propertyId = rentalProperty.id,
            clientName = userClient.fullName,
            clientEmail = userClient.email,
            clientPhone = "0341122233",
            contractType = TransactionType.RENT,
            amountMga = 2_400_000.0,
            depositAmountMga = 2_400_000.0,
            startDate = "01/06/2026",
            endDate = "31/12/2026",
            specialTerms = "Charges d'eau incluses",
            activateImmediately = true,
            rentalMonthsCount = 6
        )
        assertTrue(unauthorized.exceptionOrNull() is ForbiddenException)
        assertTrue(securityLogs.any { it.action == "UNAUTHORIZED_CONTRACT_CREATE" && it.isThreat })

        val contract = financeRepo.createContractWithSchedule(
            actorUserId = agentUser.id,
            propertyId = rentalProperty.id,
            clientName = userClient.fullName,
            clientEmail = userClient.email,
            clientPhone = "0341122233",
            contractType = TransactionType.RENT,
            amountMga = 2_400_000.0,
            depositAmountMga = 2_400_000.0,
            startDate = "01/06/2026",
            endDate = "31/12/2026",
            specialTerms = "Bail d'habitation",
            activateImmediately = true,
            rentalMonthsCount = 6
        ).getOrThrow()

        assertEquals(ContractStatus.ACTIVE, contract.status)
        assertEquals(userClient.id, contract.clientUserId)

        val schedules = schedulesFlow.value.filter { it.contractId == contract.id }
        assertEquals(6, schedules.size)
        assertEquals(RentScheduleStatus.DUE, schedules.first().status)
        assertEquals(RentScheduleStatus.UPCOMING, schedules[1].status)

        val events = contractEventsFlow.value.filter { it.contractId == contract.id }
        assertTrue(events.any { it.eventType == "CREATED" })
        assertTrue(events.any { it.eventType == "SCHEDULE_GENERATED" })

        val wrongConfirm = financeRepo.confirmContractAsClient(userOther.id, contract.id)
        assertTrue(wrongConfirm.exceptionOrNull() is ForbiddenException)

        financeRepo.confirmContractAsClient(userClient.id, contract.id).getOrThrow()
        val updatedContract = contractsFlow.value.first { it.id == contract.id }
        assertNotNull(updatedContract.clientConfirmedAt)
        assertTrue(contractEventsFlow.value.any { it.contractId == contract.id && it.eventType == "CLIENT_CONFIRMED" })

        val cancelNoReason = financeRepo.updateContractStatusSecure(
            actorUserId = ownerUser.id,
            contractId = contract.id,
            newStatus = ContractStatus.CANCELLED,
            reason = "   "
        )
        assertTrue(cancelNoReason.isFailure)

        financeRepo.updateContractStatusSecure(
            actorUserId = ownerUser.id,
            contractId = contract.id,
            newStatus = ContractStatus.CANCELLED,
            reason = "Départ anticipé convenu à l'amiable"
        ).getOrThrow()

        assertEquals(ContractStatus.CANCELLED, contractsFlow.value.first { it.id == contract.id }.status)
        assertTrue(schedulesFlow.value.filter { it.contractId == contract.id }.all { it.status == RentScheduleStatus.WAIVED })
        val baseCommission = commissionsFlow.value.first { it.contractId == contract.id }
        assertEquals(CommissionStatus.CANCELLED, baseCommission.status)
    }

    @Test
    fun testTwoStepPaymentFlowRejectRestoreConfirmAndImmutableReceipt() = runBlocking {
        val contract = financeRepo.createContractWithSchedule(
            actorUserId = ownerUser.id,
            propertyId = rentalProperty.id,
            clientName = userClient.fullName,
            clientEmail = userClient.email,
            clientPhone = "0341122233",
            contractType = TransactionType.RENT,
            amountMga = 2_000_000.0,
            depositAmountMga = 2_000_000.0,
            startDate = "01/07/2026",
            endDate = "31/12/2026",
            specialTerms = "",
            activateImmediately = true,
            rentalMonthsCount = 3
        ).getOrThrow()

        val firstSchedule = schedulesFlow.value.first { it.contractId == contract.id && it.installmentNumber == 1 }

        val missingRef = financeRepo.submitPaymentDeclaration(
            payerUserId = userClient.id,
            scheduleId = firstSchedule.id,
            amountMga = 2_000_000.0,
            paymentMethod = PaymentMethod.MVOLA,
            referenceCode = "12"
        )
        assertTrue(missingRef.isFailure)

        val outsiderPay = financeRepo.submitPaymentDeclaration(
            payerUserId = userOther.id,
            scheduleId = firstSchedule.id,
            amountMga = 2_000_000.0,
            paymentMethod = PaymentMethod.MVOLA,
            referenceCode = "MVL-998877"
        )
        assertTrue(outsiderPay.exceptionOrNull() is ForbiddenException)

        val tx1 = financeRepo.submitPaymentDeclaration(
            payerUserId = userClient.id,
            scheduleId = firstSchedule.id,
            amountMga = 2_000_000.0,
            paymentMethod = PaymentMethod.MVOLA,
            referenceCode = "MVL-112233",
            note = "Loyer juillet via MVola"
        ).getOrThrow()

        assertEquals(PaymentTransactionStatus.PENDING_CONFIRMATION, tx1.status)
        assertEquals(RentScheduleStatus.PENDING_CONFIRMATION, schedulesFlow.value.first { it.id == firstSchedule.id }.status)
        assertTrue(receiptsFlow.value.isEmpty())

        val selfConfirm = financeRepo.confirmOrRejectPayment(
            actorUserId = userClient.id,
            transactionId = tx1.id,
            confirm = true
        )
        assertTrue(selfConfirm.exceptionOrNull() is ForbiddenException)

        val emptyReject = financeRepo.confirmOrRejectPayment(
            actorUserId = agentUser.id,
            transactionId = tx1.id,
            confirm = false,
            rejectionReason = "  "
        )
        assertTrue(emptyReject.isFailure)

        val rejectedReceipt = financeRepo.confirmOrRejectPayment(
            actorUserId = agentUser.id,
            transactionId = tx1.id,
            confirm = false,
            rejectionReason = "Référence MVola introuvable sur le relevé"
        ).getOrThrow()
        assertNull(rejectedReceipt)
        assertEquals(PaymentTransactionStatus.REJECTED, transactionsFlow.value.first { it.id == tx1.id }.status)
        val restoredStatus = schedulesFlow.value.first { it.id == firstSchedule.id }.status
        assertTrue(restoredStatus == RentScheduleStatus.DUE || restoredStatus == RentScheduleStatus.LATE)

        val tx2 = financeRepo.submitPaymentDeclaration(
            payerUserId = userClient.id,
            scheduleId = firstSchedule.id,
            amountMga = 2_000_000.0,
            paymentMethod = PaymentMethod.ORANGE_MONEY,
            referenceCode = "OM-445566"
        ).getOrThrow()

        val receipt = financeRepo.confirmOrRejectPayment(
            actorUserId = ownerUser.id,
            transactionId = tx2.id,
            confirm = true
        ).getOrThrow()

        assertNotNull(receipt)
        assertTrue(receipt!!.receiptNumber.startsWith("QUITT-MDG-"))
        assertEquals(RentScheduleStatus.PAID, schedulesFlow.value.first { it.id == firstSchedule.id }.status)
        assertEquals(PaymentTransactionStatus.CONFIRMED, transactionsFlow.value.first { it.id == tx2.id }.status)
        assertTrue(auditLogsFlow.value.any { it.action == "PAYMENT_CONFIRMED" && it.transactionId == tx2.id })

        val rentComm = commissionsFlow.value.firstOrNull { it.paymentTransactionId == tx2.id }
        assertNotNull(rentComm)
        assertEquals(200_000.0, rentComm!!.totalCommissionMga, 0.01)
        assertEquals(140_000.0, rentComm.agentAmountMga, 0.01)
        assertEquals(60_000.0, rentComm.platformAmountMga, 0.01)
    }

    @Test
    fun testCommissionConfigurationCalculationAndAdminValidationPayout() = runBlocking {

        val nonAdminUpdate = financeRepo.updateCommissionConfig(
            adminUserId = agentUser.id,
            saleRatePercent = 8.0,
            rentRatePercent = 12.0,
            agentSharePercent = 80.0
        )
        assertTrue(nonAdminUpdate.exceptionOrNull() is ForbiddenException)

        val updatedCfg = financeRepo.updateCommissionConfig(
            adminUserId = adminUser.id,
            saleRatePercent = 4.0,
            rentRatePercent = 10.0,
            agentSharePercent = 75.0
        ).getOrThrow()
        assertEquals(4.0, updatedCfg.saleRatePercent, 0.001)
        assertEquals(25.0, updatedCfg.platformSharePercent, 0.001)

        val saleContract = financeRepo.createContractWithSchedule(
            actorUserId = agentUser.id,
            propertyId = saleProperty.id,
            clientName = userClient.fullName,
            clientEmail = userClient.email,
            clientPhone = "0349988776",
            contractType = TransactionType.SALE,
            amountMga = 450_000_000.0,
            depositAmountMga = 50_000_000.0,
            startDate = "10/08/2026",
            endDate = "",
            specialTerms = "Sous réserve d'acte notarié",
            activateImmediately = true
        ).getOrThrow()

        val saleSchedules = schedulesFlow.value.filter { it.contractId == saleContract.id }
        assertEquals(2, saleSchedules.size)
        assertEquals(50_000_000.0, saleSchedules[0].amountMga, 0.01)
        assertEquals(400_000_000.0, saleSchedules[1].amountMga, 0.01)

        val comm = commissionsFlow.value.first { it.contractId == saleContract.id }
        assertEquals(18_000_000.0, comm.totalCommissionMga, 0.01)
        assertEquals(13_500_000.0, comm.agentAmountMga, 0.01)
        assertEquals(4_500_000.0, comm.platformAmountMga, 0.01)
        assertEquals(CommissionStatus.CALCULATED, comm.status)

        assertTrue(financeRepo.validateCommission(agentUser.id, comm.id).exceptionOrNull() is ForbiddenException)
        assertTrue(financeRepo.markCommissionPaid(agentUser.id, comm.id, "VIR-001").exceptionOrNull() is ForbiddenException)

        financeRepo.validateCommission(adminUser.id, comm.id, "Dossier complet").getOrThrow()
        assertEquals(CommissionStatus.VALIDATED, commissionsFlow.value.first { it.id == comm.id }.status)

        assertTrue(financeRepo.markCommissionPaid(adminUser.id, comm.id, "12").isFailure)
        financeRepo.markCommissionPaid(adminUser.id, comm.id, "BNI-VIR-2026-881", "Virement effectué").getOrThrow()

        val paidComm = commissionsFlow.value.first { it.id == comm.id }
        assertEquals(CommissionStatus.PAID, paidComm.status)
        assertEquals("BNI-VIR-2026-881", paidComm.payoutReference)
    }

    @Test
    fun testIdentityVerificationAllRolesPrivateVaultSecurityAndAdminDecision() = runBlocking {

        val userDoc = identityRepo.submitIdentityDocument(
            actorUserId = userClient.id,
            documentType = IdentityDocType.CIN,
            documentNumber = "101231045678",
            professionalReference = "",
            originalFileName = "cin_lina.png",
            declaredMimeType = "image/png",
            fileBytes = validPngBytes
        ).getOrThrow()

        assertEquals(UserRole.USER.name, userDoc.userRole)
        assertEquals(IdentityVerificationStatus.PENDING, userDoc.status)
        assertTrue(userDoc.storedFilePath.startsWith(privateKycDir.canonicalPath))
        assertTrue(File(userDoc.storedFilePath).exists())

        val spoofed = identityRepo.submitIdentityDocument(
            actorUserId = ownerUser.id,
            documentType = IdentityDocType.PASSPORT,
            documentNumber = "MG998877",
            professionalReference = "",
            originalFileName = "passport.pdf",
            declaredMimeType = "application/pdf",
            fileBytes = "FAKE_NOT_A_PDF".toByteArray()
        )
        assertTrue(spoofed.exceptionOrNull() is LegalFileValidationException)

        val intruderRead = identityRepo.openPrivateIdentityDocument(userOther.id, userDoc.id)
        assertTrue(intruderRead.exceptionOrNull() is ForbiddenException)
        assertTrue(securityLogs.any { it.action == "UNAUTHORIZED_KYC_DOCUMENT_ACCESS" && it.isThreat })

        assertArrayEquals(validPngBytes, identityRepo.openPrivateIdentityDocument(userClient.id, userDoc.id).getOrThrow().bytes)
        assertArrayEquals(validPngBytes, identityRepo.openPrivateIdentityDocument(adminUser.id, userDoc.id).getOrThrow().bytes)

        val agentDoc = identityRepo.submitIdentityDocument(
            actorUserId = pendingAgentUser.id,
            documentType = IdentityDocType.PRO_CARD,
            documentNumber = "101999888777",
            professionalReference = "CPI-MDG-2026-90",
            originalFileName = "carte_pro.pdf",
            declaredMimeType = "application/pdf",
            fileBytes = validPdfBytes
        ).getOrThrow()

        assertTrue(identityRepo.reviewIdentityDocument(ownerUser.id, agentDoc.id, true, "OK").exceptionOrNull() is ForbiddenException)

        assertTrue(identityRepo.reviewIdentityDocument(adminUser.id, agentDoc.id, false, "   ").isFailure)

        identityRepo.reviewIdentityDocument(adminUser.id, agentDoc.id, true, "Carte professionnelle conforme").getOrThrow()
        val updatedAgent = usersFlow.value.first { it.id == pendingAgentUser.id }
        assertEquals(AccountStatus.ACTIVE, updatedAgent.accountStatus)
        assertEquals("VERIFIE", updatedAgent.verificationStatus)
        assertTrue(identityLogsFlow.value.any { it.documentId == agentDoc.id && it.action == "APPROVED" })
    }

    @Test
    fun testVisitConflictPreventionRescheduleAndCompletionNotes() = runBlocking {

        val draftVisit = realEstateRepo.requestVisit(
            userId = userClient.id,
            propertyId = draftProperty.id,
            requestedDate = "15/09/2026",
            requestedTime = "10:00",
            message = "Visite terrain"
        )
        assertTrue(draftVisit.isFailure)

        val selfVisit = realEstateRepo.requestVisit(
            userId = ownerUser.id,
            propertyId = rentalProperty.id,
            requestedDate = "15/09/2026",
            requestedTime = "10:00",
            message = "Test"
        )
        assertTrue(selfVisit.isFailure)

        val visitId = realEstateRepo.requestVisit(
            userId = userClient.id,
            propertyId = rentalProperty.id,
            requestedDate = "15/09/2026",
            requestedTime = "10:00",
            message = "Disponible le matin"
        ).getOrThrow()

        val conflict = realEstateRepo.requestVisit(
            userId = userOther.id,
            propertyId = rentalProperty.id,
            requestedDate = "15/09/2026",
            requestedTime = "10:00",
            message = "Même créneau"
        )
        assertTrue(conflict.isFailure)

        val prematureComplete = realEstateRepo.updateVisitStatus(
            userId = agentUser.id,
            requestId = visitId,
            status = VisitStatus.COMPLETED,
            reasonOrNotes = "Visite effectuée"
        )
        assertTrue(prematureComplete.isFailure)

        realEstateRepo.rescheduleVisit(userClient.id, visitId, "16/09/2026", "14:30").getOrThrow()
        realEstateRepo.updateVisitStatus(agentUser.id, visitId, VisitStatus.ACCEPTED).getOrThrow()
        realEstateRepo.updateVisitStatus(
            userId = agentUser.id,
            requestId = visitId,
            status = VisitStatus.COMPLETED,
            reasonOrNotes = "Client très intéressé par le T3"
        ).getOrThrow()

        val finalVisit = visitsFlow.value.first { it.id == visitId }
        assertEquals(VisitStatus.COMPLETED, finalVisit.status)
        assertEquals("16/09/2026", finalVisit.requestedDate)
        assertEquals("14:30", finalVisit.requestedTime)
        assertEquals("Client très intéressé par le T3", finalVisit.completedNotes)
        assertNotNull(finalVisit.completedAt)
    }

    private fun createFakeUserDao(): UserDao {
        return Proxy.newProxyInstance(
            UserDao::class.java.classLoader,
            arrayOf(UserDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getUserByIdSync" -> usersFlow.value.firstOrNull { it.id == args[0] as Long }
                "getUserByEmail" -> usersFlow.value.firstOrNull { it.email.equals(args[0] as String, ignoreCase = true) }
                "getUserById" -> usersFlow.map { list -> list.firstOrNull { it.id == args[0] as Long } }
                "getAllUsers" -> usersFlow
                "submitVerificationDocuments" -> {
                    val userId = args[0] as Long
                    val idCard = args[1] as String
                    val license = args[2] as String
                    val docUrl = args[3] as String
                    val status = args[4] as String
                    usersFlow.value = usersFlow.value.map {
                        if (it.id == userId) it.copy(
                            idCardNumber = idCard,
                            professionalLicense = license,
                            verificationDocumentUrl = docUrl,
                            verificationStatus = status
                        ) else it
                    }
                    Unit
                }
                "reviewUserVerification" -> {
                    val userId = args[0] as Long
                    val accStatus = args[1] as AccountStatus
                    val verifStatus = args[2] as String
                    val notes = args[3] as String
                    usersFlow.value = usersFlow.value.map {
                        if (it.id == userId) it.copy(
                            accountStatus = accStatus,
                            verificationStatus = verifStatus,
                            verificationNotes = notes
                        ) else it
                    }
                    Unit
                }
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
                "getPropertyByIdSync" -> propertiesFlow.value.firstOrNull { it.id == args[0] as Long }
                "getPropertyById" -> propertiesFlow.map { list -> list.firstOrNull { it.id == args[0] as Long } }
                "getAllProperties" -> propertiesFlow
                "updatePropertyStatus" -> {
                    val id = args[0] as Long
                    val status = args[1] as PropertyStatus
                    propertiesFlow.value = propertiesFlow.value.map {
                        if (it.id == id) it.copy(status = status) else it
                    }
                    Unit
                }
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
                "insertNotification" -> {
                    val notif = args[0] as Notification
                    val id = idGen.incrementAndGet()
                    notifications.add(notif.copy(id = id))
                    id
                }
                "insertChangeLog" -> {
                    val log = args[0] as PropertyChangeLog
                    val id = idGen.incrementAndGet()
                    changeLogs.add(log.copy(id = id))
                    id
                }
                "insertContract" -> {
                    val contract = args[0] as PropertyContract
                    val id = if (contract.id != 0L) contract.id else idGen.incrementAndGet()
                    val list = contractsFlow.value.toMutableList()
                    list.removeAll { it.id == id }
                    list.add(contract.copy(id = id))
                    contractsFlow.value = list
                    id
                }
                "getContractById" -> contractsFlow.value.firstOrNull { it.id == args[0] as Long }
                "getAllContracts" -> contractsFlow
                "updateContractStatusWithMetadata" -> {
                    val contractId = args[0] as Long
                    val status = args[1] as ContractStatus
                    val completedAt = args[2] as Long?
                    val reason = args[3] as String
                    contractsFlow.value = contractsFlow.value.map {
                        if (it.id == contractId) it.copy(status = status, completedAt = completedAt, cancellationReason = reason) else it
                    }
                    Unit
                }
                "markContractConfirmedByClient" -> {
                    val contractId = args[0] as Long
                    val clientUserId = args[1] as Long
                    val confirmedAt = args[2] as Long
                    contractsFlow.value = contractsFlow.value.map {
                        if (it.id == contractId) it.copy(clientUserId = clientUserId, clientConfirmedAt = confirmedAt) else it
                    }
                    Unit
                }
                "countConflictingVisits" -> {
                    val propertyId = args[0] as Long
                    val date = args[1] as String
                    val time = args[2] as String
                    val excludeId = args[3] as Long
                    visitsFlow.value.count {
                        it.propertyId == propertyId &&
                            it.requestedDate == date &&
                            it.requestedTime == time &&
                            (it.status == VisitStatus.PENDING || it.status == VisitStatus.ACCEPTED) &&
                            it.id != excludeId
                    }
                }
                "insertVisitRequest" -> {
                    val req = args[0] as VisitRequest
                    val id = if (req.id != 0L) req.id else idGen.incrementAndGet()
                    visitsFlow.value = visitsFlow.value + req.copy(id = id)
                    id
                }
                "getVisitById" -> visitsFlow.value.firstOrNull { it.id == args[0] as Long }
                "updateVisitDetails" -> {
                    val reqId = args[0] as Long
                    val status = args[1] as VisitStatus
                    val cancelReason = args[2] as String
                    val compNotes = args[3] as String
                    val compAt = args[4] as Long?
                    val updatedAt = args[5] as Long
                    visitsFlow.value = visitsFlow.value.map {
                        if (it.id == reqId) it.copy(
                            status = status,
                            cancellationReason = cancelReason,
                            completedNotes = compNotes,
                            completedAt = compAt,
                            updatedAt = updatedAt
                        ) else it
                    }
                    Unit
                }
                "rescheduleVisitSlot" -> {
                    val reqId = args[0] as Long
                    val newDate = args[1] as String
                    val newTime = args[2] as String
                    val rescheduledFromId = args[3] as Long?
                    val updatedAt = args[4] as Long
                    visitsFlow.value = visitsFlow.value.map {
                        if (it.id == reqId) it.copy(
                            requestedDate = newDate,
                            requestedTime = newTime,
                            status = VisitStatus.PENDING,
                            rescheduledFromVisitId = rescheduledFromId ?: it.rescheduledFromVisitId,
                            updatedAt = updatedAt
                        ) else it
                    }
                    Unit
                }
                else -> null
            }
        } as InteractionDao
    }

    private fun createFakeSecurityDao(): SecurityDao {
        return object : SecurityDao {
            override suspend fun insertLog(log: SecurityAuditLog): Long {
                val id = idGen.incrementAndGet()
                securityLogs.add(log.copy(id = id))
                return id
            }
            override fun getAllLogs(): Flow<List<SecurityAuditLog>> = MutableStateFlow(securityLogs.toList())
            override fun getThreatLogs(): Flow<List<SecurityAuditLog>> = MutableStateFlow(securityLogs.filter { it.isThreat })
            override fun getThreatCount(): Flow<Int> = MutableStateFlow(securityLogs.count { it.isThreat })
            override suspend fun getRecentLogsSync(limit: Int): List<SecurityAuditLog> = securityLogs.takeLast(limit)
            override suspend fun clearAllLogs() {
                securityLogs.clear()
            }
        }
    }

    private fun createFakeExtensionDao(): ExtensionDao {
        return object : ExtensionDao {
            override fun getEventsForContract(contractId: Long): Flow<List<ContractEvent>> =
                contractEventsFlow.map { list -> list.filter { it.contractId == contractId } }
            override suspend fun getEventsForContractSync(contractId: Long): List<ContractEvent> =
                contractEventsFlow.value.filter { it.contractId == contractId }
            override suspend fun insertContractEvent(event: ContractEvent): Long {
                val id = idGen.incrementAndGet()
                contractEventsFlow.value = contractEventsFlow.value + event.copy(id = id)
                return id
            }

            override fun getAllRentSchedules(): Flow<List<RentSchedule>> = schedulesFlow
            override fun getRentSchedulesForContract(contractId: Long): Flow<List<RentSchedule>> =
                schedulesFlow.map { list -> list.filter { it.contractId == contractId } }
            override suspend fun getRentSchedulesForContractSync(contractId: Long): List<RentSchedule> =
                schedulesFlow.value.filter { it.contractId == contractId }
            override fun getRentSchedulesForClient(userId: Long, email: String): Flow<List<RentSchedule>> =
                schedulesFlow.map { list -> list.filter { it.payerUserId == userId || (email.isNotBlank() && it.payerEmail.equals(email, true)) } }
            override fun getRentSchedulesForOwner(ownerId: Long): Flow<List<RentSchedule>> =
                schedulesFlow.map { list -> list.filter { it.ownerId == ownerId } }
            override fun getRentSchedulesForAgent(agentId: Long): Flow<List<RentSchedule>> =
                schedulesFlow.map { list -> list.filter { it.agentId == agentId } }
            override suspend fun getRentScheduleById(scheduleId: Long): RentSchedule? =
                schedulesFlow.value.firstOrNull { it.id == scheduleId }
            override suspend fun insertRentSchedules(schedules: List<RentSchedule>): List<Long> {
                val addedIds = mutableListOf<Long>()
                val list = schedulesFlow.value.toMutableList()
                schedules.forEach { s ->
                    val id = if (s.id != 0L) s.id else idGen.incrementAndGet()
                    list.add(s.copy(id = id))
                    addedIds.add(id)
                }
                schedulesFlow.value = list
                return addedIds
            }
            override suspend fun updateRentScheduleStatus(scheduleId: Long, status: RentScheduleStatus, paidAt: Long?) {
                schedulesFlow.value = schedulesFlow.value.map {
                    if (it.id == scheduleId) it.copy(status = status, paidAt = paidAt) else it
                }
            }
            override suspend fun updateRentScheduleSyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?) {
                schedulesFlow.value = schedulesFlow.value.map {
                    if (it.id == id) it.copy(serverId = serverId, syncStatus = syncStatus, lastSyncedAt = lastSyncedAt) else it
                }
            }
            override suspend fun waiveUnpaidSchedulesForContract(contractId: Long) {
                schedulesFlow.value = schedulesFlow.value.map {
                    if (it.contractId == contractId && it.status in listOf(RentScheduleStatus.UPCOMING, RentScheduleStatus.DUE, RentScheduleStatus.LATE)) {
                        it.copy(status = RentScheduleStatus.WAIVED)
                    } else it
                }
            }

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
            override fun getTransactionsForContract(contractId: Long): Flow<List<PaymentTransaction>> =
                transactionsFlow.map { list -> list.filter { it.contractId == contractId } }
            override suspend fun getPaymentTransactionById(transactionId: Long): PaymentTransaction? =
                transactionsFlow.value.firstOrNull { it.id == transactionId }
            override suspend fun getPaymentTransactionByMutationUuidSync(uuid: String): PaymentTransaction? =
                transactionsFlow.value.firstOrNull { it.clientMutationUuid == uuid }
            override suspend fun getPendingSyncPaymentTransactions(): List<PaymentTransaction> =
                transactionsFlow.value.filter { it.syncStatus.startsWith("PENDING") }
            override suspend fun countPendingTransactionsForSchedule(scheduleId: Long): Int =
                transactionsFlow.value.count { it.scheduleId == scheduleId && it.status == PaymentTransactionStatus.PENDING_CONFIRMATION }
            override suspend fun insertPaymentTransaction(transaction: PaymentTransaction): Long {
                val id = idGen.incrementAndGet()
                transactionsFlow.value = transactionsFlow.value + transaction.copy(id = id)
                return id
            }
            override suspend fun updatePaymentTransactionDecision(
                transactionId: Long,
                status: PaymentTransactionStatus,
                actorUserId: Long,
                confirmedAt: Long,
                rejectionReason: String
            ) {
                transactionsFlow.value = transactionsFlow.value.map {
                    if (it.id == transactionId) it.copy(
                        status = status,
                        confirmedByUserId = actorUserId,
                        confirmedAt = confirmedAt,
                        rejectionReason = rejectionReason
                    ) else it
                }
            }
            override suspend fun updatePaymentTransactionSyncState(
                id: Long,
                serverId: Long?,
                syncStatus: String,
                lastSyncedAt: Long?
            ) {
                transactionsFlow.value = transactionsFlow.value.map {
                    if (it.id == id) it.copy(serverId = serverId, syncStatus = syncStatus, lastSyncedAt = lastSyncedAt) else it
                }
            }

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
            override suspend fun getReceiptByTransactionId(transactionId: Long): PaymentReceipt? =
                receiptsFlow.value.firstOrNull { it.transactionId == transactionId }
            override suspend fun countReceiptsSync(): Int = receiptsFlow.value.size
            override suspend fun insertPaymentReceipt(receipt: PaymentReceipt): Long {
                val id = idGen.incrementAndGet()
                receiptsFlow.value = receiptsFlow.value + receipt.copy(id = id)
                return id
            }

            override fun getRecentFinancialAuditLogs(limit: Int): Flow<List<FinancialAuditLog>> = auditLogsFlow
            override fun getFinancialAuditLogsForOwner(ownerId: Long, limit: Int): Flow<List<FinancialAuditLog>> =
                auditLogsFlow.map { list ->
                    val ownerContractIds = contractsFlow.value.filter { it.ownerId == ownerId }.map { it.id }.toSet()
                    list.filter { it.contractId in ownerContractIds }.take(limit)
                }
            override fun getFinancialAuditLogsForAgent(agentId: Long, limit: Int): Flow<List<FinancialAuditLog>> =
                auditLogsFlow.map { list ->
                    val agentContractIds = contractsFlow.value.filter { it.agentId == agentId }.map { it.id }.toSet()
                    list.filter { it.contractId in agentContractIds }.take(limit)
                }
            override fun getFinancialAuditLogsForContract(contractId: Long): Flow<List<FinancialAuditLog>> =
                auditLogsFlow.map { list -> list.filter { it.contractId == contractId } }
            override suspend fun insertFinancialAuditLog(log: FinancialAuditLog): Long {
                val id = idGen.incrementAndGet()
                auditLogsFlow.value = auditLogsFlow.value + log.copy(id = id)
                return id
            }

            override fun getIdentityDocumentsForUser(userId: Long): Flow<List<IdentityDocument>> =
                identityDocsFlow.map { list -> list.filter { it.userId == userId } }
            override suspend fun getIdentityDocumentsForUserSync(userId: Long): List<IdentityDocument> =
                identityDocsFlow.value.filter { it.userId == userId }
            override fun getAllIdentityDocuments(): Flow<List<IdentityDocument>> = identityDocsFlow
            override suspend fun getIdentityDocumentById(docId: Long): IdentityDocument? =
                identityDocsFlow.value.firstOrNull { it.id == docId }
            override suspend fun insertIdentityDocument(doc: IdentityDocument): Long {
                val id = if (doc.id != 0L) doc.id else idGen.incrementAndGet()
                identityDocsFlow.value = identityDocsFlow.value + doc.copy(id = id)
                return id
            }
            override suspend fun updateIdentityDocumentReview(
                docId: Long,
                status: IdentityVerificationStatus,
                notes: String,
                adminId: Long,
                reviewedAt: Long
            ) {
                identityDocsFlow.value = identityDocsFlow.value.map {
                    if (it.id == docId) it.copy(
                        status = status,
                        reviewNotes = notes,
                        reviewedByAdminId = adminId,
                        reviewedAt = reviewedAt
                    ) else it
                }
            }
            override fun getIdentityReviewLogsForUser(userId: Long): Flow<List<IdentityReviewLog>> =
                identityLogsFlow.map { list -> list.filter { it.targetUserId == userId } }
            override fun getAllIdentityReviewLogs(limit: Int): Flow<List<IdentityReviewLog>> = identityLogsFlow
            override suspend fun insertIdentityReviewLog(log: IdentityReviewLog): Long {
                val id = idGen.incrementAndGet()
                identityLogsFlow.value = identityLogsFlow.value + log.copy(id = id)
                return id
            }

            override fun getCommissionConfig(): Flow<CommissionConfig?> = commissionConfigFlow
            override suspend fun getCommissionConfigSync(): CommissionConfig? = commissionConfigFlow.value
            override suspend fun upsertCommissionConfig(config: CommissionConfig) {
                commissionConfigFlow.value = config
            }

            override fun getAllCommissions(): Flow<List<CommissionRecord>> = commissionsFlow
            override fun getCommissionsForAgent(agentId: Long): Flow<List<CommissionRecord>> =
                commissionsFlow.map { list -> list.filter { it.agentId == agentId } }
            override fun getCommissionsForOwner(ownerId: Long): Flow<List<CommissionRecord>> =
                commissionsFlow.map { list -> list.filter { it.ownerId == ownerId } }
            override suspend fun getCommissionById(commissionId: Long): CommissionRecord? =
                commissionsFlow.value.firstOrNull { it.id == commissionId }
            override suspend fun getBaseCommissionForContractSync(contractId: Long): CommissionRecord? =
                commissionsFlow.value.firstOrNull { it.contractId == contractId && it.paymentTransactionId == null }
            override suspend fun getCommissionForPaymentSync(transactionId: Long): CommissionRecord? =
                commissionsFlow.value.firstOrNull { it.paymentTransactionId == transactionId }
            override suspend fun insertCommissionRecord(record: CommissionRecord): Long {
                val id = idGen.incrementAndGet()
                commissionsFlow.value = commissionsFlow.value + record.copy(id = id)
                return id
            }
            override suspend fun markCommissionValidated(
                commissionId: Long,
                adminId: Long,
                validatedAt: Long,
                notes: String
            ) {
                commissionsFlow.value = commissionsFlow.value.map {
                    if (it.id == commissionId) it.copy(
                        status = CommissionStatus.VALIDATED,
                        validatedByAdminId = adminId,
                        validatedAt = validatedAt,
                        notes = notes
                    ) else it
                }
            }
            override suspend fun markCommissionPaid(
                commissionId: Long,
                adminId: Long,
                paidAt: Long,
                payoutReference: String,
                notes: String
            ) {
                commissionsFlow.value = commissionsFlow.value.map {
                    if (it.id == commissionId) it.copy(
                        status = CommissionStatus.PAID,
                        paidByAdminId = adminId,
                        paidAt = paidAt,
                        payoutReference = payoutReference,
                        notes = notes
                    ) else it
                }
            }
            override suspend fun markCommissionCancelled(commissionId: Long, notes: String) {
                commissionsFlow.value = commissionsFlow.value.map {
                    if (it.id == commissionId) it.copy(status = CommissionStatus.CANCELLED, notes = notes) else it
                }
            }
        }
    }
}
