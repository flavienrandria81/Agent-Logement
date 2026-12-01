package com.example

import com.example.data.auth.ForbiddenException
import com.example.data.auth.UnauthorizedException
import com.example.data.local.InteractionDao
import com.example.data.local.PropertyDao
import com.example.data.local.SecurityDao
import com.example.data.local.UserDao
import com.example.data.model.AccountStatus
import com.example.data.model.ArchiveStatusFilter
import com.example.data.model.AvailabilityFilter
import com.example.data.model.ContractStatus
import com.example.data.model.Notification
import com.example.data.model.Property
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyChangeLog
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.SecurityAuditLog
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.repository.PropertyLifecycleRepository
import com.example.data.repository.PropertyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicLong

class PropertyLifecycleArchiveTest {

    private lateinit var lifecycleRepository: PropertyLifecycleRepository
    private lateinit var propertyRepository: PropertyRepository

    private val propertiesFlow = MutableStateFlow<List<Property>>(emptyList())
    private val imagesFlow = MutableStateFlow<List<PropertyImage>>(emptyList())
    private val usersFlow = MutableStateFlow<List<User>>(emptyList())
    private val contracts = mutableListOf<PropertyContract>()
    private val changeLogs = mutableListOf<PropertyChangeLog>()
    private val notifications = mutableListOf<Notification>()
    private val securityLogs = mutableListOf<SecurityAuditLog>()
    private val idGen = AtomicLong(1000L)

    private lateinit var adminUser: User
    private lateinit var ownerA: User
    private lateinit var ownerB: User
    private lateinit var agentA: User
    private lateinit var unapprovedAgent: User
    private lateinit var standardUser: User

    private lateinit var houseProp: Property
    private lateinit var apartmentProp: Property
    private lateinit var landProp: Property
    private lateinit var otherOwnerProp: Property

    @Before
    fun setup() {
        adminUser = User(
            id = 1L,
            email = "admin@madaimmo.mg",
            role = UserRole.ADMIN,
            firstName = "Hery",
            lastName = "Admin",
            accountStatus = AccountStatus.ACTIVE
        )
        ownerA = User(
            id = 2L,
            email = "ownerA@madaimmo.mg",
            role = UserRole.OWNER,
            firstName = "Miora",
            lastName = "Rasoanaivo",
            accountStatus = AccountStatus.ACTIVE
        )
        ownerB = User(
            id = 3L,
            email = "ownerB@madaimmo.mg",
            role = UserRole.OWNER,
            firstName = "Tiana",
            lastName = "Rakoto",
            accountStatus = AccountStatus.ACTIVE
        )
        agentA = User(
            id = 4L,
            email = "agentA@madaimmo.mg",
            role = UserRole.AGENT,
            firstName = "Lova",
            lastName = "Mandataire",
            accountStatus = AccountStatus.ACTIVE
        )
        unapprovedAgent = User(
            id = 5L,
            email = "pendingagent@madaimmo.mg",
            role = UserRole.AGENT,
            firstName = "Bema",
            lastName = "EnAttente",
            accountStatus = AccountStatus.PENDING_APPROVAL
        )
        standardUser = User(
            id = 6L,
            email = "user@madaimmo.mg",
            role = UserRole.USER,
            firstName = "Koto",
            lastName = "Visiteur",
            accountStatus = AccountStatus.ACTIVE
        )
        usersFlow.value = listOf(adminUser, ownerA, ownerB, agentA, unapprovedAgent, standardUser)

        houseProp = Property(
            id = 101L,
            ownerId = ownerA.id,
            managedByAgentId = agentA.id,
            title = "Maison contemporaine Ivandry",
            description = "Belle maison sécurisée",
            price = 450_000_000.0,
            propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo",
            district = "Ivandry",
            commune = "Antananarivo Renivohitra",
            fokontany = "Ivandry",
            quartier = "Ivandry Nord",
            region = "Analamanga"
        )
        apartmentProp = Property(
            id = 102L,
            ownerId = ownerA.id,
            managedByAgentId = agentA.id,
            title = "Appartement T3 Ankorondrano",
            description = "Appartement moderne avec parking",
            price = 3_200_000.0,
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo",
            district = "Ankorondrano",
            commune = "Antananarivo Renivohitra",
            fokontany = "Ankorondrano Est",
            quartier = "Zone Galaxy",
            region = "Analamanga"
        )
        landProp = Property(
            id = 103L,
            ownerId = ownerA.id,
            managedByAgentId = null,
            title = "Terrain titré borné Ambatobe",
            description = "Terrain constructible plat",
            price = 280_000_000.0,
            propertyType = PropertyType.LAND,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo",
            district = "Ambatobe",
            commune = "Antananarivo Renivohitra",
            fokontany = "Ambatobe",
            quartier = "Lycée Français",
            region = "Analamanga"
        )
        otherOwnerProp = Property(
            id = 104L,
            ownerId = ownerB.id,
            managedByAgentId = null,
            title = "Villa Nosy Be",
            description = "Vue mer exceptionnelle",
            price = 620_000_000.0,
            propertyType = PropertyType.VILLA,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED,
            city = "Nosy Be",
            district = "Ambatoloaka",
            commune = "Nosy Be",
            fokontany = "Ambatoloaka",
            region = "Diana"
        )

        propertiesFlow.value = listOf(houseProp, apartmentProp, landProp, otherOwnerProp)
        imagesFlow.value = listOf(
            PropertyImage(id = 1L, propertyId = houseProp.id, imageUrl = "https://img/house1.jpg", isPrimary = true),
            PropertyImage(id = 2L, propertyId = houseProp.id, imageUrl = "https://img/house2.jpg", isPrimary = false),
            PropertyImage(id = 3L, propertyId = apartmentProp.id, imageUrl = "https://img/apt1.jpg", isPrimary = true),
            PropertyImage(id = 4L, propertyId = landProp.id, imageUrl = "https://img/land1.jpg", isPrimary = true)
        )
        contracts.clear()
        contracts.add(
            PropertyContract(
                id = 50L,
                contractReference = "CTR-MDG-2026-050",
                propertyId = apartmentProp.id,
                ownerId = ownerA.id,
                clientName = "Rabe Jean",
                clientEmail = "jean@client.mg",
                clientPhone = "0341122334",
                contractType = TransactionType.RENT,
                amount = 3_000_000.0,
                depositAmount = 6_000_000.0,
                startDate = "01/01/2026",
                endDate = "31/12/2026",
                status = ContractStatus.ACTIVE
            )
        )
        changeLogs.clear()
        notifications.clear()
        securityLogs.clear()

        val userDao = createUserDaoProxy()
        val propertyDao = createPropertyDaoProxy()
        val interactionDao = createInteractionDaoProxy()
        val securityDao = createSecurityDaoProxy()

        lifecycleRepository = PropertyLifecycleRepository(
            userDao = userDao,
            propertyDao = propertyDao,
            interactionDao = interactionDao,
            securityDao = securityDao,
            runInTransaction = { block -> block() }
        )
        propertyRepository = PropertyRepository(propertyDao)
    }

    @Test
    fun `mark house as sold updates status records transaction and excludes from public searches without deleting data`() = runBlocking {
        val txDate = 1_760_000_000_000L
        val result = lifecycleRepository.markPropertyAsSold(
            actorUserId = ownerA.id,
            propertyId = houseProp.id,
            finalPrice = 435_000_000.0,
            transactionDate = txDate,
            reason = "Acte authentique signé"
        )

        assertTrue(result.isSuccess)
        val soldProp = result.getOrThrow()
        assertEquals(PropertyStatus.SOLD, soldProp.status)
        assertEquals(TransactionType.SALE, soldProp.finalizedTransactionType)
        assertEquals(435_000_000.0, soldProp.finalPrice!!, 0.01)
        assertEquals(txDate, soldProp.transactionDate)
        assertNotNull(soldProp.archivedAt)
        assertEquals("Acte authentique signé", soldProp.archivedReason)

        // Immediately removed from public published, category filter, and search flows
        val publicPublished = propertyRepository.getPublishedProperties().first()
        assertFalse(publicPublished.any { it.id == houseProp.id })
        val housesPublic = propertyRepository.filterProperties(
            category = PropertyCategory.HOUSES.name,
            status = PropertyStatus.PUBLISHED
        ).first()
        assertFalse(housesPublic.any { it.id == houseProp.id })

        // Preserved in database (zero deletion), images preserved, change log created
        assertEquals(4, propertiesFlow.value.size)
        assertEquals(2, imagesFlow.value.count { it.propertyId == houseProp.id })
        assertTrue(changeLogs.any { it.propertyId == houseProp.id && it.actionType == "VENTE_FINALISEE" })

        // Visible in Archives for Owner, Agent, and Admin
        assertTrue(lifecycleRepository.getArchivedPropertiesForActor(ownerA).first().any { it.property.id == houseProp.id })
        assertTrue(lifecycleRepository.getArchivedPropertiesForActor(agentA).first().any { it.property.id == houseProp.id })
        assertTrue(lifecycleRepository.getArchivedPropertiesForActor(adminUser).first().any { it.property.id == houseProp.id })
    }

    @Test
    fun `mark apartment as rented and land as sold preserve all data and archive both`() = runBlocking {
        val rentRes = lifecycleRepository.markPropertyAsRented(
            actorUserId = agentA.id,
            propertyId = apartmentProp.id,
            finalPrice = 3_000_000.0,
            transactionDate = 1_761_000_000_000L,
            reason = "Bail habitation 1 an"
        )
        val landRes = lifecycleRepository.markPropertyAsSold(
            actorUserId = ownerA.id,
            propertyId = landProp.id,
            finalPrice = 275_000_000.0,
            transactionDate = 1_762_000_000_000L,
            reason = "Mutation foncière finalisée"
        )

        assertTrue(rentRes.isSuccess)
        assertTrue(landRes.isSuccess)
        assertEquals(PropertyStatus.RENTED, rentRes.getOrThrow().status)
        assertEquals(TransactionType.RENT, rentRes.getOrThrow().finalizedTransactionType)
        assertEquals(PropertyStatus.SOLD, landRes.getOrThrow().status)
        assertEquals(TransactionType.SALE, landRes.getOrThrow().finalizedTransactionType)

        // Both excluded from public listings & category tabs
        val publicIds = propertyRepository.getPublishedProperties().first().map { it.id }
        assertFalse(publicIds.contains(apartmentProp.id))
        assertFalse(publicIds.contains(landProp.id))
        assertTrue(publicIds.contains(houseProp.id))
        assertTrue(publicIds.contains(otherOwnerProp.id))

        // Both visible in Owner A archives
        val ownerArchives = lifecycleRepository.getArchivedPropertiesForActor(ownerA).first()
        assertEquals(2, ownerArchives.size)
        assertTrue(ownerArchives.any { it.property.id == apartmentProp.id && it.images.size == 1 })
        assertTrue(ownerArchives.any { it.property.id == landProp.id && it.images.size == 1 })
    }

    @Test
    fun `manual archive removes from public search and supports conditional reactivation`() = runBlocking {
        val archiveRes = lifecycleRepository.archivePropertyManually(
            actorUserId = ownerA.id,
            propertyId = houseProp.id,
            reason = "Travaux de rénovation"
        )
        assertTrue(archiveRes.isSuccess)
        val archived = archiveRes.getOrThrow()
        assertEquals(PropertyStatus.ARCHIVED, archived.status)
        assertEquals("Travaux de rénovation", archived.archivedReason)
        assertNotNull(archived.archivedAt)
        assertFalse(propertyRepository.getPublishedProperties().first().any { it.id == houseProp.id })
        assertTrue(changeLogs.any { it.propertyId == houseProp.id && it.actionType == "ARCHIVAGE_MANUEL" })

        // Reactivation without verification fails
        val blockedWithoutCheck = lifecycleRepository.reactivateProperty(
            actorUserId = ownerA.id,
            propertyId = houseProp.id,
            confirmAvailabilityChecked = false
        )
        assertTrue(blockedWithoutCheck.isFailure)

        // Owner reactivation submits to PENDING for admin validation
        val ownerReactivate = lifecycleRepository.reactivateProperty(
            actorUserId = ownerA.id,
            propertyId = houseProp.id,
            confirmAvailabilityChecked = true,
            verificationNote = "Travaux achevés"
        )
        assertTrue(ownerReactivate.isSuccess)
        assertEquals(PropertyStatus.PENDING, ownerReactivate.getOrThrow().status)
        assertNull(ownerReactivate.getOrThrow().archivedAt)
        assertTrue(changeLogs.any { it.propertyId == houseProp.id && it.actionType == "REACTIVATION" })

        // Admin archiving & reactivating publishes directly
        lifecycleRepository.archivePropertyManually(adminUser.id, landProp.id, "Contrôle administratif").getOrThrow()
        val adminReactivate = lifecycleRepository.reactivateProperty(
            actorUserId = adminUser.id,
            propertyId = landProp.id,
            confirmAvailabilityChecked = true,
            verificationNote = "Dossier validé"
        )
        assertTrue(adminReactivate.isSuccess)
        assertEquals(PropertyStatus.PUBLISHED, adminReactivate.getOrThrow().status)
        assertTrue(propertyRepository.getPublishedProperties().first().any { it.id == landProp.id })
    }

    @Test
    fun `reactivating rented property requires end of lease confirmation and completes active rent contract`() = runBlocking {
        lifecycleRepository.markPropertyAsRented(agentA.id, apartmentProp.id, 3_100_000.0).getOrThrow()

        // Missing end-of-lease checkbox fails
        val failWithoutEndOfRental = lifecycleRepository.reactivateProperty(
            actorUserId = adminUser.id,
            propertyId = apartmentProp.id,
            confirmEndOfRental = false,
            confirmAvailabilityChecked = true
        )
        assertTrue(failWithoutEndOfRental.isFailure)

        // Valid confirmation succeeds and completes active RENT contract
        val successReactivate = lifecycleRepository.reactivateProperty(
            actorUserId = adminUser.id,
            propertyId = apartmentProp.id,
            confirmEndOfRental = true,
            confirmAvailabilityChecked = true,
            verificationNote = "État des lieux de sortie OK"
        )
        assertTrue(successReactivate.isSuccess)
        val reactivated = successReactivate.getOrThrow()
        assertEquals(PropertyStatus.PUBLISHED, reactivated.status)
        assertNull(reactivated.transactionDate)
        assertNull(reactivated.finalPrice)
        assertNull(reactivated.archivedAt)
        assertEquals(ContractStatus.COMPLETED, contracts.first { it.propertyId == apartmentProp.id }.status)
    }

    @Test
    fun `sold property cannot be automatically reactivated and blocks with audit log`() = runBlocking {
        lifecycleRepository.markPropertyAsSold(ownerA.id, houseProp.id, 440_000_000.0).getOrThrow()

        val attemptByAdmin = lifecycleRepository.reactivateProperty(
            actorUserId = adminUser.id,
            propertyId = houseProp.id,
            confirmEndOfRental = true,
            confirmAvailabilityChecked = true,
            verificationNote = "Tentative"
        )
        assertTrue(attemptByAdmin.isFailure)
        assertTrue(attemptByAdmin.exceptionOrNull() is IllegalStateException)
        assertEquals(PropertyStatus.SOLD, propertiesFlow.value.first { it.id == houseProp.id }.status)
        assertTrue(securityLogs.any { it.action == "REACTIVATE_SOLD_BLOCKED" && it.statusCode == 409 })
    }

    @Test
    fun `strict role based access control blocks USER anonymous and unrelated owners or agents`() = runBlocking {
        lifecycleRepository.markPropertyAsSold(ownerA.id, houseProp.id, 450_000_000.0).getOrThrow()
        lifecycleRepository.markPropertyAsSold(ownerB.id, otherOwnerProp.id, 620_000_000.0).getOrThrow()

        // USER & anonymous & unapproved agent receive zero archives
        assertTrue(lifecycleRepository.getArchivedPropertiesForActor(null).first().isEmpty())
        assertTrue(lifecycleRepository.getArchivedPropertiesForActor(standardUser).first().isEmpty())
        assertTrue(lifecycleRepository.getArchivedPropertiesForActor(unapprovedAgent).first().isEmpty())

        // OWNER A sees only own archive, not OWNER B's archive
        val ownerAArchives = lifecycleRepository.getArchivedPropertiesForActor(ownerA).first()
        assertEquals(listOf(houseProp.id), ownerAArchives.map { it.property.id })

        // AGENT A sees only assigned archive (houseProp), not landProp or otherOwnerProp
        lifecycleRepository.archivePropertyManually(ownerA.id, landProp.id, "Perso").getOrThrow()
        val agentAArchives = lifecycleRepository.getArchivedPropertiesForActor(agentA).first()
        assertEquals(listOf(houseProp.id), agentAArchives.map { it.property.id })

        // ADMIN sees all 3 archives
        val adminArchives = lifecycleRepository.getArchivedPropertiesForActor(adminUser).first()
        assertEquals(3, adminArchives.size)

        // Direct unauthorized mutations and reads fail with security audit trail
        val userReadAttempt = lifecycleRepository.canActorAccessArchive(standardUser.id, houseProp.id)
        assertTrue(userReadAttempt.exceptionOrNull() is ForbiddenException)

        val anonArchiveAttempt = lifecycleRepository.archivePropertyManually(0L, apartmentProp.id, "Hack")
        assertTrue(anonArchiveAttempt.exceptionOrNull() is UnauthorizedException)

        val crossOwnerAttempt = lifecycleRepository.markPropertyAsSold(ownerA.id, otherOwnerProp.id, 100.0)
        assertTrue(crossOwnerAttempt.exceptionOrNull() is ForbiddenException)

        val unassignedAgentAttempt = lifecycleRepository.archivePropertyManually(agentA.id, landProp.id, "Sans mandat")
        assertTrue(unassignedAgentAttempt.exceptionOrNull() is ForbiddenException)

        assertTrue(securityLogs.count { it.isThreat } >= 4)
    }

    @Test
    fun `archive filters and public filter set behave accurately`() = runBlocking {
        lifecycleRepository.markPropertyAsSold(ownerA.id, houseProp.id, 450_000_000.0).getOrThrow()
        lifecycleRepository.markPropertyAsRented(ownerA.id, apartmentProp.id, 3_000_000.0).getOrThrow()
        lifecycleRepository.archivePropertyManually(ownerA.id, landProp.id, "Pause").getOrThrow()

        val allArchived = lifecycleRepository.getArchivedPropertiesForActor(adminUser).first()
        assertEquals(3, allArchived.size)

        assertEquals(1, allArchived.count { ArchiveStatusFilter.SOLD.matches(it.property.status) })
        assertEquals(1, allArchived.count { ArchiveStatusFilter.RENTED.matches(it.property.status) })
        assertEquals(1, allArchived.count { ArchiveStatusFilter.ARCHIVED.matches(it.property.status) })

        assertEquals(1, allArchived.count { PropertyCategory.HOUSES.matches(it.property.propertyType) })
        assertEquals(1, allArchived.count { PropertyCategory.APARTMENTS.matches(it.property.propertyType) })
        assertEquals(1, allArchived.count { PropertyCategory.LANDS.matches(it.property.propertyType) })

        // Public filters exclude SOLD / RENTED / HISTORY chips
        assertEquals(
            listOf(AvailabilityFilter.AVAILABLE, AvailabilityFilter.FOR_SALE, AvailabilityFilter.FOR_RENT),
            AvailabilityFilter.publicFilters
        )
    }

    private fun createUserDaoProxy(): UserDao {
        return Proxy.newProxyInstance(
            UserDao::class.java.classLoader,
            arrayOf(UserDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getUserByIdSync" -> {
                    val id = args?.getOrNull(0) as? Long
                    usersFlow.value.find { it.id == id }
                }
                "getAllUsers" -> usersFlow
                else -> null
            }
        } as UserDao
    }

    private fun createPropertyDaoProxy(): PropertyDao {
        val archivedStatuses = setOf(PropertyStatus.SOLD, PropertyStatus.RENTED, PropertyStatus.ARCHIVED)
        return Proxy.newProxyInstance(
            PropertyDao::class.java.classLoader,
            arrayOf(PropertyDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getPropertyByIdSync" -> {
                    val id = args?.getOrNull(0) as? Long
                    propertiesFlow.value.find { it.id == id }
                }
                "updateProperty" -> {
                    val updated = args?.getOrNull(0) as Property
                    propertiesFlow.value = propertiesFlow.value.map { if (it.id == updated.id) updated else it }
                    Unit
                }
                "getAllProperties" -> propertiesFlow
                "getPropertiesByStatus" -> {
                    val status = args?.getOrNull(0) as PropertyStatus
                    propertiesFlow.map { list -> list.filter { it.status == status } }
                }
                "getPublishedProperties" -> propertiesFlow.map { list -> list.filter { it.status == PropertyStatus.PUBLISHED } }
                "filterProperties" -> {
                    val status = args?.getOrNull(7) as PropertyStatus?
                    propertiesFlow.map { list ->
                        list.filter { prop ->
                            (status == null && prop.status == PropertyStatus.PUBLISHED) || prop.status == status
                        }
                    }
                }
                "getArchivedProperties" -> propertiesFlow.map { list ->
                    list.filter { it.status in archivedStatuses }
                }
                "getArchivedPropertiesByOwner" -> {
                    val ownerId = args?.getOrNull(0) as Long
                    propertiesFlow.map { list ->
                        list.filter { it.ownerId == ownerId && it.status in archivedStatuses }
                    }
                }
                "getArchivedPropertiesByAgent" -> {
                    val agentId = args?.getOrNull(0) as Long
                    propertiesFlow.map { list ->
                        list.filter { it.managedByAgentId == agentId && it.status in archivedStatuses }
                    }
                }
                "getAllPropertyImages" -> imagesFlow
                "getImagesForPropertySync" -> {
                    val propId = args?.getOrNull(0) as Long
                    imagesFlow.value.filter { it.propertyId == propId }
                }
                "searchProperties" -> {
                    val minPrice = args?.getOrNull(0) as Double
                    val maxPrice = args?.getOrNull(1) as Double
                    val minArea = args?.getOrNull(2) as Double
                    val minBedrooms = args?.getOrNull(3) as Int
                    val txType = args?.getOrNull(4) as TransactionType?
                    val propType = args?.getOrNull(5) as PropertyType?
                    val query = (args?.getOrNull(6) as String?).orEmpty()
                    val status = args?.getOrNull(7) as PropertyStatus?
                    propertiesFlow.map { list ->
                        list.filter { prop ->
                            prop.price in minPrice..maxPrice &&
                                prop.area >= minArea &&
                                prop.bedrooms >= minBedrooms &&
                                (txType == null || prop.transactionType == txType) &&
                                (propType == null || prop.propertyType == propType) &&
                                (status == null || prop.status == status) &&
                                (query.isBlank() || prop.city.contains(query, ignoreCase = true) || prop.title.contains(query, ignoreCase = true))
                        }
                    }
                }
                else -> defaultReturnValue(method.returnType)
            }
        } as PropertyDao
    }

    private fun createInteractionDaoProxy(): InteractionDao {
        return Proxy.newProxyInstance(
            InteractionDao::class.java.classLoader,
            arrayOf(InteractionDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "insertChangeLog" -> {
                    val log = args?.getOrNull(0) as PropertyChangeLog
                    val saved = if (log.id == 0L) log.copy(id = idGen.incrementAndGet()) else log
                    changeLogs.add(saved)
                    saved.id
                }
                "getChangeLogsForPropertySync" -> {
                    val propId = args?.getOrNull(0) as Long
                    changeLogs.filter { it.propertyId == propId }
                }
                "insertNotification" -> {
                    val notif = args?.getOrNull(0) as Notification
                    val saved = if (notif.id == 0L) notif.copy(id = idGen.incrementAndGet()) else notif
                    notifications.add(saved)
                    saved.id
                }
                "updateContractsStatusForProperty" -> {
                    val propId = args?.getOrNull(0) as Long
                    val txType = args?.getOrNull(1) as TransactionType
                    val newStatus = args?.getOrNull(2) as ContractStatus
                    contracts.replaceAll { contract ->
                        if (contract.propertyId == propId && contract.contractType == txType) {
                            contract.copy(status = newStatus)
                        } else {
                            contract
                        }
                    }
                    Unit
                }
                else -> defaultReturnValue(method.returnType)
            }
        } as InteractionDao
    }

    private fun createSecurityDaoProxy(): SecurityDao {
        return Proxy.newProxyInstance(
            SecurityDao::class.java.classLoader,
            arrayOf(SecurityDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "insertLog" -> {
                    val log = args?.getOrNull(0) as SecurityAuditLog
                    val saved = if (log.id == 0L) log.copy(id = idGen.incrementAndGet()) else log
                    securityLogs.add(saved)
                    saved.id
                }
                else -> defaultReturnValue(method.returnType)
            }
        } as SecurityDao
    }

    private fun defaultReturnValue(returnType: Class<*>): Any? = when (returnType) {
        Flow::class.java -> MutableStateFlow(emptyList<Any>())
        Long::class.javaPrimitiveType, Long::class.java -> 0L
        Int::class.javaPrimitiveType, Int::class.java -> 0
        Boolean::class.javaPrimitiveType, Boolean::class.java -> false
        Unit::class.java -> Unit
        else -> null
    }
}
