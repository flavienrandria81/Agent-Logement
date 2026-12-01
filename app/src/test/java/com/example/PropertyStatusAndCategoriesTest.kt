package com.example

import com.example.data.local.InteractionDao
import com.example.data.local.PropertyDao
import com.example.data.local.UserDao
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
 * Tests unitaires validant l'organisation des listes immobilières selon la catégorie,
 * le mode de transaction et le statut (Disponibles, Vendus, Loués, Historique),
 * ainsi que le passage automatique au statut Vendu/Loué et la non-régression des autorisations.
 */
class PropertyStatusAndCategoriesTest {

    private lateinit var propertyDao: TestPropertyDao
    private lateinit var repository: PropertyRepository

    private val houseForSale = Property(
        id = 1L,
        ownerId = 10L,
        title = "Villa Contemporaine Ambatobe",
        description = "Grande villa 4 chambres",
        price = 650_000_000.0,
        currency = "Ar",
        propertyType = PropertyType.VILLA,
        transactionType = TransactionType.SALE,
        status = PropertyStatus.PUBLISHED,
        city = "Antananarivo"
    )

    private val houseForRent = Property(
        id = 2L,
        ownerId = 10L,
        title = "Maison de Charme Ilafy",
        description = "Maison avec jardin",
        price = 2_500_000.0,
        currency = "Ar",
        propertyType = PropertyType.HOUSE,
        transactionType = TransactionType.RENT,
        status = PropertyStatus.PUBLISHED,
        city = "Antananarivo"
    )

    private val aptForRent = Property(
        id = 3L,
        ownerId = 10L,
        title = "Appartement T3 Ivandry",
        description = "Appartement standing",
        price = 2_800_000.0,
        currency = "Ar",
        propertyType = PropertyType.APARTMENT,
        transactionType = TransactionType.RENT,
        status = PropertyStatus.PUBLISHED,
        city = "Antananarivo"
    )

    private val aptForSale = Property(
        id = 4L,
        ownerId = 10L,
        title = "Studio Meublé Analakely",
        description = "Studio centre-ville",
        price = 120_000_000.0,
        currency = "Ar",
        propertyType = PropertyType.STUDIO,
        transactionType = TransactionType.SALE,
        status = PropertyStatus.PUBLISHED,
        city = "Antananarivo"
    )

    private val landForSale = Property(
        id = 5L,
        ownerId = 10L,
        title = "Terrain Constructible Ambohibao",
        description = "Terrain plat 1500m2 titré borné",
        price = 120_000_000.0,
        currency = "Ar",
        propertyType = PropertyType.LAND,
        transactionType = TransactionType.SALE,
        status = PropertyStatus.PUBLISHED,
        city = "Antananarivo"
    )

    private val soldHouse = Property(
        id = 6L,
        ownerId = 10L,
        title = "Maison Talatamaty (Déjà Vendue)",
        description = "Vente clôturée",
        price = 350_000_000.0,
        currency = "Ar",
        propertyType = PropertyType.HOUSE,
        transactionType = TransactionType.SALE,
        status = PropertyStatus.SOLD,
        city = "Antananarivo"
    )

    private val rentedApartment = Property(
        id = 7L,
        ownerId = 10L,
        title = "Appartement Ankatso (Déjà Loué)",
        description = "Bail locatif signé",
        price = 1_200_000.0,
        currency = "Ar",
        propertyType = PropertyType.APARTMENT,
        transactionType = TransactionType.RENT,
        status = PropertyStatus.RENTED,
        city = "Antananarivo"
    )

    @Before
    fun setUp() {
        propertyDao = TestPropertyDao(
            mutableListOf(
                houseForSale,
                houseForRent,
                aptForRent,
                aptForSale,
                landForSale,
                soldHouse,
                rentedApartment
            )
        )
        repository = PropertyRepository(
            propertyDao = propertyDao,
            ioDispatcher = Dispatchers.Unconfined
        )
    }

    @Test
    fun testCategoryFilteringHouses() = runBlocking {
        // Catégorie Maisons : doit inclure HOUSE et VILLA, statut PUBLISHED par défaut
        val houses = repository.filterProperties(category = "HOUSES").first()
        assertEquals(2, houses.size)
        assertTrue(houses.all { it.propertyType in listOf(PropertyType.HOUSE, PropertyType.VILLA) })
        assertTrue(houses.all { it.status == PropertyStatus.PUBLISHED })
    }

    @Test
    fun testCategoryFilteringApartments() = runBlocking {
        // Catégorie Appartements : doit inclure APARTMENT et STUDIO
        val apartments = repository.filterProperties(category = "APARTMENTS").first()
        assertEquals(2, apartments.size)
        assertTrue(apartments.all { it.propertyType in listOf(PropertyType.APARTMENT, PropertyType.STUDIO) })
        assertTrue(apartments.all { it.status == PropertyStatus.PUBLISHED })
    }

    @Test
    fun testCategoryFilteringLands() = runBlocking {
        // Catégorie Terrains : LAND uniquement
        val lands = repository.filterProperties(category = "LANDS").first()
        assertEquals(1, lands.size)
        assertEquals(PropertyType.LAND, lands.first().propertyType)
    }

    @Test
    fun testTransactionModesForCategory() = runBlocking {
        // Maisons À VENDRE
        val housesForSale = repository.filterProperties(
            category = "HOUSES",
            transaction = TransactionType.SALE
        ).first()
        assertEquals(1, housesForSale.size)
        assertEquals("Villa Contemporaine Ambatobe", housesForSale.first().title)

        // Maisons À LOUER
        val housesForRent = repository.filterProperties(
            category = "HOUSES",
            transaction = TransactionType.RENT
        ).first()
        assertEquals(1, housesForRent.size)
        assertEquals("Maison de Charme Ilafy", housesForRent.first().title)
    }

    @Test
    fun testAvailablePropertiesExcludesSoldAndRented() = runBlocking {
        // Les biens disponibles ne doivent contenir ni Vendu (id=6), ni Loué (id=7)
        val available = repository.getPublishedProperties().first()
        val availableIds = available.map { it.id }
        assertFalse(availableIds.contains(6L))
        assertFalse(availableIds.contains(7L))
        assertEquals(5, available.size)
    }

    @Test
    fun testSoldAndRentedSeparation() = runBlocking {
        val sold = repository.getSoldProperties().first()
        assertEquals(1, sold.size)
        assertEquals(PropertyStatus.SOLD, sold.first().status)
        assertEquals(6L, sold.first().id)

        val rented = repository.getRentedProperties().first()
        assertEquals(1, rented.size)
        assertEquals(PropertyStatus.RENTED, rented.first().status)
        assertEquals(7L, rented.first().id)
    }

    @Test
    fun testHistoryRetention() = runBlocking {
        // L'historique conserve les biens dont la transaction est finalisée (Vendus + Loués)
        val history = repository.getHistoryProperties().first()
        assertEquals(2, history.size)
        val historyIds = history.map { it.id }.toSet()
        assertTrue(historyIds.contains(6L))
        assertTrue(historyIds.contains(7L))
        assertTrue(history.all { it.status in listOf(PropertyStatus.SOLD, PropertyStatus.RENTED) })
    }

    @Test
    fun testFinalizeSaleTransitionsPropertyAndRemovesFromAvailable() = runBlocking {
        // 1. Avant finalisation, houseForSale (id=1) est disponible
        val initialAvailableSales = repository.filterProperties(
            category = "HOUSES",
            transaction = TransactionType.SALE
        ).first()
        assertTrue(initialAvailableSales.any { it.id == 1L })

        // 2. Finalisation de la vente
        repository.updatePropertyStatus(1L, PropertyStatus.SOLD)

        // 3. Après finalisation, la maison ne doit plus être dans la liste des biens à vendre disponibles
        val updatedAvailableSales = repository.filterProperties(
            category = "HOUSES",
            transaction = TransactionType.SALE
        ).first()
        assertFalse(updatedAvailableSales.any { it.id == 1L })

        // 4. Elle doit être présente dans les biens vendus et dans l'historique
        val soldList = repository.getSoldProperties().first()
        assertTrue(soldList.any { it.id == 1L })

        val historyList = repository.getHistoryProperties().first()
        assertTrue(historyList.any { it.id == 1L })
    }

    @Test
    fun testFinalizeRentalTransitionsPropertyAndRemovesFromAvailable() = runBlocking {
        // 1. Avant finalisation, aptForRent (id=3) est disponible
        val initialAvailableRentals = repository.filterProperties(
            category = "APARTMENTS",
            transaction = TransactionType.RENT
        ).first()
        assertTrue(initialAvailableRentals.any { it.id == 3L })

        // 2. Finalisation de la location
        repository.updatePropertyStatus(3L, PropertyStatus.RENTED)

        // 3. Après finalisation, l'appartement ne doit plus être dans la liste des biens à louer disponibles
        val updatedAvailableRentals = repository.filterProperties(
            category = "APARTMENTS",
            transaction = TransactionType.RENT
        ).first()
        assertFalse(updatedAvailableRentals.any { it.id == 3L })

        // 4. Il doit être présent dans les biens loués et dans l'historique
        val rentedList = repository.getRentedProperties().first()
        assertTrue(rentedList.any { it.id == 3L })

        val historyList = repository.getHistoryProperties().first()
        assertTrue(historyList.any { it.id == 3L })
    }

    @Test
    fun testReopenPropertyTransitionsBackToPublished() = runBlocking {
        // Remettre en disponibilité le bien vendu (id=6)
        repository.updatePropertyStatus(6L, PropertyStatus.PUBLISHED)

        val available = repository.getPublishedProperties().first()
        assertTrue(available.any { it.id == 6L })

        val sold = repository.getSoldProperties().first()
        assertFalse(sold.any { it.id == 6L })
    }

    @Test
    fun testPropertyCategoryEnumMatches() {
        assertTrue(PropertyCategory.HOUSES.matches(PropertyType.HOUSE))
        assertTrue(PropertyCategory.HOUSES.matches(PropertyType.VILLA))
        assertFalse(PropertyCategory.HOUSES.matches(PropertyType.APARTMENT))

        assertTrue(PropertyCategory.APARTMENTS.matches(PropertyType.APARTMENT))
        assertTrue(PropertyCategory.APARTMENTS.matches(PropertyType.STUDIO))
        assertFalse(PropertyCategory.APARTMENTS.matches(PropertyType.HOUSE))

        assertTrue(PropertyCategory.LANDS.matches(PropertyType.LAND))
        assertFalse(PropertyCategory.LANDS.matches(PropertyType.APARTMENT))

        assertTrue(PropertyCategory.ALL.matches(PropertyType.HOUSE))
        assertTrue(PropertyCategory.ALL.matches(PropertyType.APARTMENT))
        assertTrue(PropertyCategory.ALL.matches(PropertyType.LAND))
    }

    @Test
    fun testAvailabilityFilterEnumMatches() {
        assertTrue(AvailabilityFilter.AVAILABLE.matches(houseForSale))
        assertFalse(AvailabilityFilter.AVAILABLE.matches(soldHouse))
        assertFalse(AvailabilityFilter.AVAILABLE.matches(rentedApartment))

        assertTrue(AvailabilityFilter.FOR_SALE.matches(houseForSale))
        assertFalse(AvailabilityFilter.FOR_SALE.matches(houseForRent))
        assertFalse(AvailabilityFilter.FOR_SALE.matches(soldHouse))

        assertTrue(AvailabilityFilter.FOR_RENT.matches(houseForRent))
        assertFalse(AvailabilityFilter.FOR_RENT.matches(houseForSale))

        assertTrue(AvailabilityFilter.SOLD.matches(soldHouse))
        assertFalse(AvailabilityFilter.SOLD.matches(houseForSale))

        assertTrue(AvailabilityFilter.RENTED.matches(rentedApartment))
        assertFalse(AvailabilityFilter.RENTED.matches(aptForRent))

        assertTrue(AvailabilityFilter.HISTORY.matches(soldHouse))
        assertTrue(AvailabilityFilter.HISTORY.matches(rentedApartment))
        assertFalse(AvailabilityFilter.HISTORY.matches(houseForSale))
    }

    // =========================================================================
    // Test DAO implementation
    // =========================================================================
    private class TestPropertyDao(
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
            flowOf(list.firstOrNull { it.id == id })

        override suspend fun getPropertyByIdSync(id: Long): Property? =
            list.firstOrNull { it.id == id }

        override suspend fun insertProperty(property: Property): Long {
            list.removeAll { it.id == property.id }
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
