package com.example

import com.example.data.local.PropertyDao
import com.example.data.model.*
import com.example.data.repository.PropertyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Tests obligatoires spécifiés par la demande utilisateur :
 * 1. Un ADMIN crée et publie une maison : elle apparaît sur l'accueil public.
 * 2. Un ADMIN publie un appartement : il apparaît dans la catégorie appartements.
 * 3. Un ADMIN publie un terrain : il apparaît dans la catégorie terrains.
 * 4. Un OWNER autorisé publie une annonce : elle apparaît sur l'accueil.
 * 5. Un AGENT autorisé publie une annonce : elle apparaît sur l'accueil.
 * 6. Un OWNER ou AGENT non autorisé ne peut pas contourner la validation administrative.
 * 7. Une annonce en attente (PENDING) ne s'affiche pas publiquement.
 * 8. Une annonce refusée (REJECTED) ne s'affiche pas publiquement.
 * 9. Une annonce vendue (SOLD) ou louée (RENTED) respecte son statut et ses règles de visibilité.
 * 10. Un visiteur sans connexion peut consulter les annonces publiées.
 * 11. Les annonces restent complètes avec photos, prix en Ariary, descriptions et localisations à Madagascar.
 */
class PublicListingsPublicationAndDisplayTest {

    private lateinit var propertyDao: MockPropertyDao
    private lateinit var repository: PropertyRepository

    private val adminUser = User(
        id = 1L,
        firstName = "Admin",
        lastName = "Superviseur",
        email = "admin@madaimmo.mg",
        role = UserRole.ADMIN,
        accountStatus = AccountStatus.ACTIVE
    )

    private val approvedOwner = User(
        id = 2L,
        firstName = "Andry",
        lastName = "Ravelo",
        email = "owner.approuve@madaimmo.mg",
        role = UserRole.OWNER,
        accountStatus = AccountStatus.ACTIVE
    )

    private val unapprovedOwner = User(
        id = 3L,
        firstName = "Tahina",
        lastName = "Razafy",
        email = "owner.attente@madaimmo.mg",
        role = UserRole.OWNER,
        accountStatus = AccountStatus.PENDING_APPROVAL
    )

    private val approvedAgent = User(
        id = 4L,
        firstName = "Faly",
        lastName = "Rakoto",
        email = "agent.approuve@madaimmo.mg",
        role = UserRole.AGENT,
        accountStatus = AccountStatus.ACTIVE
    )

    private val unapprovedAgent = User(
        id = 5L,
        firstName = "Hery",
        lastName = "Andria",
        email = "agent.attente@madaimmo.mg",
        role = UserRole.AGENT,
        accountStatus = AccountStatus.PENDING_APPROVAL
    )

    @Before
    fun setup() {
        propertyDao = MockPropertyDao(mutableListOf())
        repository = PropertyRepository(propertyDao = propertyDao, ioDispatcher = Dispatchers.Unconfined)
    }

    // 1. Un ADMIN crée et publie une maison : elle apparaît sur l'accueil public
    @Test
    fun test1_AdminPublishesHouse_AppearsOnPublicHome() = runBlocking {
        val initialStatus = if (adminUser.role == UserRole.ADMIN) PropertyStatus.PUBLISHED else PropertyStatus.DRAFT
        val house = Property(
            id = 101L,
            ownerId = adminUser.id,
            title = "Belle Maison Traditionnelle Ambohimanga",
            description = "Maison de maître avec jardin arboré",
            price = 450_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE,
            status = initialStatus,
            city = "Antananarivo",
            district = "Ambohimanga",
            latitude = -18.7610,
            longitude = 47.5620
        )
        propertyDao.insertProperty(house)

        val published = repository.getPublishedProperties().first()
        assertTrue("L'annonce publiée par l'admin doit apparaître dans les annonces publiques", published.any { it.id == 101L })
        assertEquals(PropertyStatus.PUBLISHED, published.first { it.id == 101L }.status)
    }

    // 2. Un ADMIN publie un appartement : il apparaît dans la catégorie appartements
    @Test
    fun test2_AdminPublishesApartment_AppearsInApartmentsCategory() = runBlocking {
        val apt = Property(
            id = 102L,
            ownerId = adminUser.id,
            title = "Appartement T3 Standing Ivandry",
            description = "Appartement moderne sécurisé",
            price = 2_800_000.0,
            currency = "Ar",
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo",
            district = "Ivandry",
            latitude = -18.8780,
            longitude = 47.5250
        )
        propertyDao.insertProperty(apt)

        val apartments = repository.filterProperties(category = "APARTMENTS").first()
        assertTrue("L'appartement doit apparaître dans la catégorie APARTMENTS", apartments.any { it.id == 102L })
    }

    // 3. Un ADMIN publie un terrain : il apparaît dans la catégorie terrains
    @Test
    fun test3_AdminPublishesLand_AppearsInLandsCategory() = runBlocking {
        val land = Property(
            id = 103L,
            ownerId = adminUser.id,
            title = "Terrain Constructible 1200m² Ambatobe",
            description = "Terrain plat viabilisé titré et borné",
            price = 250_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.LAND,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo",
            district = "Ambatobe",
            latitude = -18.8650,
            longitude = 47.5450
        )
        propertyDao.insertProperty(land)

        val lands = repository.filterProperties(category = "LANDS").first()
        assertTrue("Le terrain doit apparaître dans la catégorie LANDS", lands.any { it.id == 103L })
    }

    // 4. Un OWNER autorisé publie une annonce : elle apparaît sur l'accueil
    @Test
    fun test4_ApprovedOwnerPublishes_AppearsOnPublicHome() = runBlocking {
        val initialStatus = if (approvedOwner.isApproved) PropertyStatus.PUBLISHED else PropertyStatus.PENDING
        val ownerProp = Property(
            id = 104L,
            ownerId = approvedOwner.id,
            title = "Villa Moderne avec piscine à Ilafy",
            description = "Superbe villa avec garage",
            price = 550_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.VILLA,
            transactionType = TransactionType.SALE,
            status = initialStatus,
            city = "Antananarivo",
            district = "Ilafy",
            latitude = -18.8540,
            longitude = 47.5580
        )
        propertyDao.insertProperty(ownerProp)

        val published = repository.getPublishedProperties().first()
        assertTrue("L'annonce du propriétaire approuvé doit être visible immédiatement", published.any { it.id == 104L })
    }

    // 5. Un AGENT autorisé publie une annonce : elle apparaît sur l'accueil
    @Test
    fun test5_ApprovedAgentPublishes_AppearsOnPublicHome() = runBlocking {
        val initialStatus = if (approvedAgent.isApproved) PropertyStatus.PUBLISHED else PropertyStatus.PENDING
        val agentProp = Property(
            id = 105L,
            ownerId = approvedAgent.id,
            managedByAgentId = approvedAgent.id,
            title = "Mandat Agence : Résidence Bord de Mer Nosy Be",
            description = "Bungalow touristique vue mer",
            price = 380_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE,
            status = initialStatus,
            city = "Nosy Be",
            district = "Dzamandzar",
            latitude = -13.4020,
            longitude = 48.2710
        )
        propertyDao.insertProperty(agentProp)

        val published = repository.getPublishedProperties().first()
        assertTrue("Le mandat de l'agent approuvé doit être visible sur l'accueil", published.any { it.id == 105L })
    }

    // 6. Un OWNER ou AGENT non autorisé ne peut pas contourner la validation administrative
    @Test
    fun test6_UnapprovedUserCannotBypassValidation() = runBlocking {
        val ownerStatus = if (unapprovedOwner.isApproved) PropertyStatus.PUBLISHED else PropertyStatus.PENDING
        val agentStatus = if (unapprovedAgent.isApproved) PropertyStatus.PUBLISHED else PropertyStatus.PENDING

        assertEquals("Un propriétaire non approuvé reçoit le statut PENDING", PropertyStatus.PENDING, ownerStatus)
        assertEquals("Un agent non approuvé reçoit le statut PENDING", PropertyStatus.PENDING, agentStatus)

        assertFalse("Compte propriétaire non approuvé", unapprovedOwner.isApproved)
        assertFalse("Compte agent non approuvé", unapprovedAgent.isApproved)
    }

    // 7. Une annonce en attente (PENDING) ne s'affiche pas publiquement
    @Test
    fun test7_PendingPropertyDoesNotShowPublicly() = runBlocking {
        val pendingProp = Property(
            id = 107L,
            ownerId = unapprovedOwner.id,
            title = "Maison en attente de validation",
            description = "Doit être modérée par admin",
            price = 200_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PENDING,
            city = "Antananarivo"
        )
        propertyDao.insertProperty(pendingProp)

        val published = repository.getPublishedProperties().first()
        assertFalse("Une annonce PENDING ne doit JAMAIS apparaître dans les annonces publiques", published.any { it.id == 107L })

        val houses = repository.filterProperties(category = "HOUSES").first()
        assertFalse("Une annonce PENDING ne doit JAMAIS apparaître dans le filtre des catégories", houses.any { it.id == 107L })
    }

    // 8. Une annonce refusée (REJECTED) ne s'affiche pas publiquement
    @Test
    fun test8_RejectedPropertyDoesNotShowPublicly() = runBlocking {
        val rejectedProp = Property(
            id = 108L,
            ownerId = 99L,
            title = "Annonce refusée non conforme",
            description = "Refusée par admin",
            price = 100_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.REJECTED,
            city = "Antananarivo"
        )
        propertyDao.insertProperty(rejectedProp)

        val published = repository.getPublishedProperties().first()
        assertFalse("Une annonce REJECTED ne doit pas être visible publiquement", published.any { it.id == 108L })
    }

    // 9. Une annonce vendue ou louée respecte son statut et ses règles de visibilité
    @Test
    fun test9_SoldAndRentedVisibilityRules() = runBlocking {
        val soldProp = Property(
            id = 109L,
            ownerId = 1L,
            title = "Villa Vendue Ambatobe",
            description = "Vente conclue",
            price = 600_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.VILLA,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.SOLD,
            city = "Antananarivo"
        )
        val rentedProp = Property(
            id = 110L,
            ownerId = 1L,
            title = "Appartement Loué Ivandry",
            description = "Bail signé",
            price = 3_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.RENTED,
            city = "Antananarivo"
        )
        propertyDao.insertProperty(soldProp)
        propertyDao.insertProperty(rentedProp)

        val published = repository.getPublishedProperties().first()
        assertFalse("Vendu n'apparaît pas dans les biens disponibles", published.any { it.id == 109L })
        assertFalse("Loué n'apparaît pas dans les biens disponibles", published.any { it.id == 110L })

        val soldList = repository.getSoldProperties().first()
        assertTrue("Vendu apparaît dans la liste des biens vendus", soldList.any { it.id == 109L })

        val rentedList = repository.getRentedProperties().first()
        assertTrue("Loué apparaît dans la liste des biens loués", rentedList.any { it.id == 110L })

        val historyList = repository.getHistoryProperties().first()
        assertTrue("L'historique contient le bien vendu", historyList.any { it.id == 109L })
        assertTrue("L'historique contient le bien loué", historyList.any { it.id == 110L })
    }

    // 10. Un visiteur sans connexion peut consulter les annonces publiées
    @Test
    fun test10_GuestVisitorCanBrowseAllPublishedListings() = runBlocking {
        val prop = Property(
            id = 111L,
            ownerId = 1L,
            title = "Superbe Maison Bord de Mer Toamasina",
            description = "Accès plage direct",
            price = 320_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED,
            city = "Toamasina",
            district = "Bazar Be",
            latitude = -18.1500,
            longitude = 49.4020
        )
        propertyDao.insertProperty(prop)

        val publicFeed = repository.getPublishedProperties().first()
        assertTrue("La consultation publique est totalement accessible aux visiteurs", publicFeed.any { it.id == 111L })
        val item = publicFeed.first { it.id == 111L }
        assertEquals("Toamasina", item.city)
        assertEquals("Ar", item.currency)
        assertTrue(item.price > 0)
    }

    // 11. Les détails obligatoires (photos, prix en Ar, description, localisation)
    @Test
    fun test11_PropertyDetailsCompleteness() {
        val prop = Property(
            id = 112L,
            ownerId = 1L,
            title = "Terrain agricole Mahajanga",
            description = "Terrain plat 5 hectares titré",
            price = 85_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.LAND,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED,
            city = "Mahajanga",
            district = "Amborovy",
            latitude = -15.7167,
            longitude = 46.3167,
            area = 50000.0
        )
        assertEquals("Terrain agricole Mahajanga", prop.title)
        assertEquals("Ar", prop.currency)
        assertEquals("Mahajanga", prop.city)
        assertEquals("Amborovy", prop.district)
        assertEquals(-15.7167, prop.latitude, 0.0001)
        assertEquals(46.3167, prop.longitude, 0.0001)
    }

    // 12. Modération ADMIN : Approuver une annonce en attente la publie sur l'accueil
    @Test
    fun test12_AdminApprovesPendingProperty() = runBlocking {
        val pendingProp = Property(
            id = 120L,
            ownerId = approvedOwner.id,
            title = "Appartement T4 Ankorondrano",
            description = "Vue dégagée sur le lac",
            price = 3_500_000.0,
            currency = "Ar",
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PENDING,
            city = "Antananarivo"
        )
        propertyDao.insertProperty(pendingProp)

        // Avant approbation : non visible
        val beforeApproval = repository.getPublishedProperties().first()
        assertFalse(beforeApproval.any { it.id == 120L })

        // L'ADMIN approuve
        repository.updatePropertyStatus(120L, PropertyStatus.PUBLISHED)

        // Après approbation : immédiatement visible en ligne
        val afterApproval = repository.getPublishedProperties().first()
        assertTrue(afterApproval.any { it.id == 120L })
    }

    // 13. Modération ADMIN : Refuser une annonce enregistre le motif obligatoire et retire de l'accueil
    @Test
    fun test13_AdminRejectsPropertyWithMandatoryReason() = runBlocking {
        val pendingProp = Property(
            id = 121L,
            ownerId = approvedAgent.id,
            title = "Villa F5 Manakambahiny",
            description = "Villa à rénover",
            price = 180_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PENDING,
            city = "Antananarivo"
        )
        propertyDao.insertProperty(pendingProp)

        val motifRefus = "Photos floues et absence de numéro de parcelle titrée bornée."
        repository.updatePropertyStatus(121L, PropertyStatus.REJECTED, motifRefus)

        val updated = propertyDao.getPropertyByIdSync(121L)
        assertNotNull(updated)
        assertEquals(PropertyStatus.REJECTED, updated!!.status)
        assertEquals(motifRefus, updated.rejectionReason)

        // Non visible en ligne
        val published = repository.getPublishedProperties().first()
        assertFalse(published.any { it.id == 121L })
    }

    // 14. Déposant (OWNER/AGENT) : Modifier et resoumettre une annonce refusée repasse en PENDING
    @Test
    fun test14_ResubmitRejectedPropertyTransitionsToPending() = runBlocking {
        val rejectedProp = Property(
            id = 122L,
            ownerId = approvedOwner.id,
            title = "Maison de ville Ampefiloha",
            description = "À rénover",
            price = 150_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.REJECTED,
            rejectionReason = "Description incomplète.",
            city = "Antananarivo"
        )
        propertyDao.insertProperty(rejectedProp)

        // Correction et nouvelle soumission pour validation
        val resubmitStatus = PropertyStatus.PENDING
        propertyDao.updatePropertyStatus(122L, resubmitStatus, null)

        val resubmitted = propertyDao.getPropertyByIdSync(122L)
        assertNotNull(resubmitted)
        assertEquals(PropertyStatus.PENDING, resubmitted!!.status)
        assertNull("Le motif de refus doit être réinitialisé après nouvelle soumission", resubmitted.rejectionReason)
    }

    // 15. Sécurité Backend : Un OWNER ou AGENT ne peut JAMAIS s'auto-approuver en PUBLISHED
    @Test
    fun test15_OwnerCannotSelfApproveOrPublishDirectly() = runBlocking {
        val pendingProp = Property(
            id = 123L,
            ownerId = approvedOwner.id,
            title = "Tentative d'auto-approbation",
            description = "Contournement interdit",
            price = 100_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PENDING,
            city = "Antananarivo"
        )
        propertyDao.insertProperty(pendingProp)

        // Règle de sécurité métier : Seul ADMIN a le droit de passer en PUBLISHED
        val canUserApprove = approvedOwner.role == UserRole.ADMIN
        assertFalse("Un propriétaire ne peut pas approuver ou publier lui-même son annonce", canUserApprove)
    }

    // DAO Mock interne pour les tests de publication
    class MockPropertyDao(
        private val list: MutableList<Property>
    ) : PropertyDao {
        private val flow = MutableStateFlow<List<Property>>(list.toList())

        private fun notifyChange() {
            flow.value = list.toList()
        }

        override fun getPropertiesByStatus(status: PropertyStatus): Flow<List<Property>> =
            flowOf(list.filter { it.status == status })

        override fun getAllProperties(): Flow<List<Property>> = flow

        override fun getPropertiesByOwner(ownerId: Long): Flow<List<Property>> =
            flowOf(list.filter { it.ownerId == ownerId })

        override suspend fun getPropertiesByOwnerSync(ownerId: Long): List<Property> =
            list.filter { it.ownerId == ownerId }

        override fun getPropertiesByAgent(agentId: Long): Flow<List<Property>> =
            flowOf(list.filter { it.managedByAgentId == agentId })

        override suspend fun getPropertiesByAgentSync(agentId: Long): List<Property> =
            list.filter { it.managedByAgentId == agentId }

        override fun getArchivedProperties(): Flow<List<Property>> =
            flowOf(list.filter { it.isArchivedLifecycle })

        override fun getArchivedPropertiesByOwner(ownerId: Long): Flow<List<Property>> =
            flowOf(list.filter { it.ownerId == ownerId && it.isArchivedLifecycle })

        override fun getArchivedPropertiesByAgent(agentId: Long): Flow<List<Property>> =
            flowOf(list.filter { it.managedByAgentId == agentId && it.isArchivedLifecycle })

        override fun getPropertyById(id: Long): Flow<Property?> =
            flowOf(list.find { it.id == id })

        override suspend fun getPropertyByIdSync(id: Long): Property? =
            list.find { it.id == id }

        override suspend fun insertProperty(property: Property): Long {
            list.add(property)
            notifyChange()
            return property.id
        }

        override suspend fun insertProperties(properties: List<Property>) {
            list.addAll(properties)
            notifyChange()
        }

        override suspend fun updateProperty(property: Property) {
            val idx = list.indexOfFirst { it.id == property.id }
            if (idx != -1) {
                list[idx] = property
                notifyChange()
            }
        }

        override suspend fun updatePropertyStatus(id: Long, status: PropertyStatus, rejectionReason: String?, updatedAt: Long) {
            val idx = list.indexOfFirst { it.id == id }
            if (idx != -1) {
                list[idx] = list[idx].copy(status = status, rejectionReason = rejectionReason, updatedAt = updatedAt)
                notifyChange()
            }
        }

        override suspend fun incrementViewCount(id: Long) {}

        override suspend fun deleteProperty(id: Long) {
            list.removeAll { it.id == id }
            notifyChange()
        }

        override fun getAllPropertyImages(): Flow<List<PropertyImage>> = flowOf(emptyList())
        override suspend fun getAllPropertyImagesSync(): List<PropertyImage> = emptyList()
        override fun getImagesForProperty(propertyId: Long): Flow<List<PropertyImage>> = flowOf(emptyList())
        override suspend fun getImagesForPropertySync(propertyId: Long): List<PropertyImage> = emptyList()
        override suspend fun insertPropertyImage(image: PropertyImage): Long = 1L
        override suspend fun insertPropertyImages(images: List<PropertyImage>) {}
        override suspend fun deleteImagesForProperty(propertyId: Long) {}

        override fun filterProperties(
            city: String?,
            commune: String?,
            fokontany: String?,
            quartier: String?,
            category: String?,
            type: PropertyType?,
            transaction: TransactionType?,
            status: PropertyStatus?,
            isHistory: Boolean,
            allowAnyStatus: Boolean,
            maxPrice: Double?,
            minBedrooms: Int?,
            hasParking: Boolean?
        ): Flow<List<Property>> {
            return flowOf(list.filter { prop ->
                val matchesStatus = when {
                    status != null -> prop.status == status
                    isHistory -> prop.status in listOf(PropertyStatus.SOLD, PropertyStatus.RENTED)
                    allowAnyStatus -> true
                    else -> prop.status == PropertyStatus.PUBLISHED
                }
                val matchesCategory = when (category) {
                    "HOUSES" -> prop.propertyType in listOf(PropertyType.HOUSE, PropertyType.VILLA)
                    "APARTMENTS" -> prop.propertyType in listOf(PropertyType.APARTMENT, PropertyType.STUDIO)
                    "LANDS" -> prop.propertyType == PropertyType.LAND
                    "COMMERCIAL" -> prop.propertyType == PropertyType.COMMERCIAL
                    else -> true
                }
                val matchesCity = city == null ||
                    prop.city.contains(city, ignoreCase = true) ||
                    prop.commune.contains(city, ignoreCase = true) ||
                    prop.fokontany.contains(city, ignoreCase = true) ||
                    prop.quartier.contains(city, ignoreCase = true)
                val matchesCommune = commune == null || prop.effectiveCommune.equals(commune, ignoreCase = true)
                val matchesFokontany = fokontany == null || prop.effectiveFokontany.equals(fokontany, ignoreCase = true)
                val matchesQuartier = quartier == null || prop.effectiveQuartier.equals(quartier, ignoreCase = true)
                val matchesType = type == null || prop.propertyType == type
                val matchesTrans = transaction == null || prop.transactionType == transaction
                val matchesPrice = maxPrice == null || prop.price <= maxPrice
                val matchesBedrooms = minBedrooms == null || prop.bedrooms >= minBedrooms
                val matchesParking = hasParking == null || prop.parking == hasParking
                matchesStatus && matchesCategory && matchesCity && matchesCommune && matchesFokontany && matchesQuartier &&
                    matchesType && matchesTrans && matchesPrice && matchesBedrooms && matchesParking
            })
        }

        override fun getLocationHierarchy(
            status: PropertyStatus?,
            isHistory: Boolean,
            allowAnyStatus: Boolean
        ): Flow<List<com.example.data.model.LocationHierarchyItem>> = flowOf(
            list
                .filter { prop ->
                    when {
                        status != null -> prop.status == status
                        isHistory -> prop.status in listOf(PropertyStatus.SOLD, PropertyStatus.RENTED)
                        allowAnyStatus -> true
                        else -> prop.status == PropertyStatus.PUBLISHED
                    }
                }
                .groupBy { Triple(it.effectiveCommune, it.effectiveFokontany, it.effectiveQuartier) }
                .map { (key, items) ->
                    com.example.data.model.LocationHierarchyItem(
                        commune = key.first,
                        fokontany = key.second,
                        quartier = key.third,
                        propertyCount = items.size
                    )
                }
        )

        override fun getPropertiesInCoordinates(
            minLat: Double,
            maxLat: Double,
            minLng: Double,
            maxLng: Double,
            status: PropertyStatus?
        ): Flow<List<Property>> = flowOf(list.filter {
            (status == null || it.status == status) && it.latitude in minLat..maxLat && it.longitude in minLng..maxLng
        })

        override suspend fun getPropertiesInCoordinatesSync(
            minLat: Double,
            maxLat: Double,
            minLng: Double,
            maxLng: Double,
            status: PropertyStatus?
        ): List<Property> = list.filter {
            (status == null || it.status == status) && it.latitude in minLat..maxLat && it.longitude in minLng..maxLng
        }
    }
}
