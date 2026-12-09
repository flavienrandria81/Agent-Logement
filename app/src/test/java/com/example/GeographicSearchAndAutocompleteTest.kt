package com.example

import com.example.data.local.PropertyDao
import com.example.data.model.LocationHierarchyItem
import com.example.data.model.LocationLevel
import com.example.data.model.Property
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.TransactionType
import com.example.data.repository.PropertyRepository
import com.example.util.LocationSuggestionEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GeographicSearchAndAutocompleteTest {

    private lateinit var dao: InMemoryLocationPropertyDao
    private lateinit var repository: PropertyRepository

    @Before
    fun setUp() {
        val seededProperties = mutableListOf(
            Property(
                id = 1L,
                ownerId = 2L,
                title = "Villa Moderne Ivandry",
                description = "Villa avec piscine",
                price = 6_500_000.0,
                propertyType = PropertyType.VILLA,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.PUBLISHED,
                address = "Rue du Lycée Français",
                city = "Antananarivo Renivohitra",
                district = "Ivandry",
                commune = "Antananarivo Renivohitra",
                fokontany = "Ivandry",
                quartier = "Ambodivoanjo Ivandry",
                bedrooms = 4,
                parking = true
            ),
            Property(
                id = 2L,
                ownerId = 2L,
                title = "Appartement Standing Ivandry",
                description = "Lumineux",
                price = 2_800_000.0,
                propertyType = PropertyType.APARTMENT,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.PUBLISHED,
                address = "Route d'Alarobia",
                city = "Antananarivo Renivohitra",
                district = "Ivandry",
                commune = "Antananarivo Renivohitra",
                fokontany = "Ivandry",
                quartier = "Ivandry Alarobia",
                bedrooms = 2,
                parking = true
            ),
            Property(
                id = 3L,
                ownerId = 2L,
                title = "Maison Familiale Ambatobe",
                description = "Jardin arboré",
                price = 450_000_000.0,
                propertyType = PropertyType.HOUSE,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Route d'Ambatobe",
                city = "Antananarivo Renivohitra",
                district = "Ambatobe",
                commune = "Antananarivo Renivohitra",
                fokontany = "Ambatobe",
                quartier = "Ambatobe Résidentiel",
                bedrooms = 4,
                parking = true
            ),
            Property(
                id = 4L,
                ownerId = 3L,
                title = "Terrain Constructible Ilafy",
                description = "Plat et titré",
                price = 180_000_000.0,
                propertyType = PropertyType.LAND,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Colline d'Ilafy",
                city = "Antananarivo Avaradrano",
                district = "Ankadikely Ilafy",
                commune = "Antananarivo Avaradrano",
                fokontany = "Ankadikely Ilafy",
                quartier = "Ilafy Centre",
                bedrooms = 0,
                parking = false
            ),
            Property(
                id = 5L,
                ownerId = 3L,
                title = "Maison Tanjombato",
                description = "Proche Forello",
                price = 320_000_000.0,
                propertyType = PropertyType.HOUSE,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Zone Forello",
                city = "Antananarivo Atsimondrano",
                district = "Tanjombato",
                commune = "Antananarivo Atsimondrano",
                fokontany = "Tanjombato",
                quartier = "Tanjombato Forello",
                bedrooms = 3,
                parking = true
            ),
            Property(
                id = 6L,
                ownerId = 2L,
                title = "Villa Nosy Be Ambatoloaka",
                description = "Vue mer",
                price = 890_000_000.0,
                propertyType = PropertyType.VILLA,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Plage Ambatoloaka",
                city = "Nosy Be",
                district = "Ambatoloaka",
                commune = "Nosy Be",
                fokontany = "Ambatoloaka",
                quartier = "Baie d'Ambatoloaka",
                bedrooms = 4,
                parking = true
            ),

            Property(
                id = 7L,
                ownerId = 2L,
                title = "Bien En Attente Mahajanga",
                description = "En modération",
                price = 150_000_000.0,
                propertyType = PropertyType.HOUSE,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PENDING,
                address = "Bord de mer",
                city = "Mahajanga I",
                district = "Mahabibo",
                commune = "Mahajanga I",
                fokontany = "Mahabibo",
                quartier = "Mahabibo Centre",
                bedrooms = 3
            )
        )
        dao = InMemoryLocationPropertyDao(seededProperties)
        repository = PropertyRepository(propertyDao = dao, ioDispatcher = Dispatchers.Unconfined)
    }

    @Test
    fun emptyQueryImmediatelyReturnsPopularCommunesFokontanyAndQuartiers() = runBlocking {
        val hierarchy = repository.getLocationHierarchy().first()
        val suggestions = LocationSuggestionEngine.buildSuggestions(
            hierarchyItems = hierarchy,
            query = "",
            selectedCommune = null,
            selectedFokontany = null,
            selectedQuartier = null
        )

        assertTrue("La liste ne doit jamais être vide lors d'un clic avec champ vide", suggestions.isNotEmpty())
        assertTrue(
            "Doit contenir des communes réelles",
            suggestions.any { it.level == LocationLevel.COMMUNE && it.value == "Antananarivo Renivohitra" }
        )
        assertTrue(
            "Doit contenir des fokontany réels",
            suggestions.any { it.level == LocationLevel.FOKONTANY && it.value == "Ivandry" }
        )
        assertTrue(
            "Doit contenir des quartiers réels",
            suggestions.any { it.level == LocationLevel.QUARTIER && it.value == "Ambodivoanjo Ivandry" }
        )

        val topSixLevels = suggestions.take(6).map { it.level }.toSet()
        assertTrue(topSixLevels.contains(LocationLevel.COMMUNE))
        assertTrue(topSixLevels.contains(LocationLevel.FOKONTANY))
        assertTrue(topSixLevels.contains(LocationLevel.QUARTIER))

        val firstCommune = suggestions.first { it.level == LocationLevel.COMMUNE }
        assertEquals("Antananarivo Renivohitra", firstCommune.value)
        assertEquals(3, firstCommune.propertyCount)

        val firstFokontany = suggestions.first { it.level == LocationLevel.FOKONTANY }
        assertEquals("Ivandry", firstFokontany.value)
        assertEquals(2, firstFokontany.propertyCount)

        assertFalse(suggestions.any { it.value.contains("Mahajanga", ignoreCase = true) || it.value.contains("Mahabibo", ignoreCase = true) })
    }

    @Test
    fun typingStartsFilteringImmediatelyToMatchingOnly() = runBlocking {
        val hierarchy = repository.getLocationHierarchy().first()
        val suggestions = LocationSuggestionEngine.buildSuggestions(
            hierarchyItems = hierarchy,
            query = "Iva",
            selectedCommune = null,
            selectedFokontany = null,
            selectedQuartier = null
        )

        assertTrue(suggestions.isNotEmpty())
        assertTrue(suggestions.all { it.value.contains("Iva", ignoreCase = true) })
        assertTrue(suggestions.any { it.level == LocationLevel.FOKONTANY && it.value == "Ivandry" })
        assertTrue(suggestions.any { it.level == LocationLevel.QUARTIER && it.value == "Ambodivoanjo Ivandry" })
        assertFalse(suggestions.any { it.value == "Ambatobe" })
    }

    @Test
    fun typingAntananarivoReturnsMatchingCommunesFromDatabase() = runBlocking {
        val hierarchy = repository.getLocationHierarchy().first()
        val suggestions = LocationSuggestionEngine.buildSuggestions(
            hierarchyItems = hierarchy,
            query = "Antananarivo",
            selectedCommune = null,
            selectedFokontany = null,
            selectedQuartier = null
        )

        val communeValues = suggestions.filter { it.level == LocationLevel.COMMUNE }.map { it.value }
        assertTrue(communeValues.contains("Antananarivo Renivohitra"))
        assertTrue(communeValues.contains("Antananarivo Avaradrano"))
        assertTrue(communeValues.contains("Antananarivo Atsimondrano"))
        assertFalse("Nosy Be ne doit pas apparaître pour 'Antananarivo'", communeValues.contains("Nosy Be"))
        assertFalse("Mahajanga I (PENDING) ne doit pas apparaître dans les suggestions publiques", communeValues.contains("Mahajanga I"))
    }

    @Test
    fun selectingCommuneProposesAssociatedFokontanyOnly() = runBlocking {
        val hierarchy = repository.getLocationHierarchy().first()
        val suggestions = LocationSuggestionEngine.buildSuggestions(
            hierarchyItems = hierarchy,
            query = "",
            selectedCommune = "Antananarivo Renivohitra",
            selectedFokontany = null,
            selectedQuartier = null
        )

        assertTrue(suggestions.all { it.level == LocationLevel.FOKONTANY })
        val fktValues = suggestions.map { it.value }
        assertEquals(setOf("Ivandry", "Ambatobe"), fktValues.toSet())
        assertFalse(fktValues.contains("Tanjombato"))
        assertFalse(fktValues.contains("Ambatoloaka"))
    }

    @Test
    fun selectingFokontanyProposesAssociatedQuartiersOnly() = runBlocking {
        val hierarchy = repository.getLocationHierarchy().first()
        val suggestions = LocationSuggestionEngine.buildSuggestions(
            hierarchyItems = hierarchy,
            query = "",
            selectedCommune = "Antananarivo Renivohitra",
            selectedFokontany = "Ivandry",
            selectedQuartier = null
        )

        assertTrue(suggestions.all { it.level == LocationLevel.QUARTIER })
        val qValues = suggestions.map { it.value }.toSet()
        assertEquals(setOf("Ambodivoanjo Ivandry", "Ivandry Alarobia"), qValues)
        assertFalse(qValues.contains("Ambatobe Résidentiel"))
    }

    @Test
    fun filterPropertiesByCommuneFokontanyQuartierReturnsExactMatches() = runBlocking {
        val inRenivohitra = repository.filterProperties(commune = "Antananarivo Renivohitra").first()
        assertEquals(3, inRenivohitra.size)
        assertTrue(inRenivohitra.all { it.effectiveCommune == "Antananarivo Renivohitra" })

        val inIvandry = repository.filterProperties(
            commune = "Antananarivo Renivohitra",
            fokontany = "Ivandry"
        ).first()
        assertEquals(2, inIvandry.size)
        assertTrue(inIvandry.all { it.effectiveFokontany == "Ivandry" })

        val inAlarobia = repository.filterProperties(
            commune = "Antananarivo Renivohitra",
            fokontany = "Ivandry",
            quartier = "Ivandry Alarobia"
        ).first()
        assertEquals(1, inAlarobia.size)
        assertEquals("Appartement Standing Ivandry", inAlarobia.first().title)
    }

    @Test
    fun combineLocationWithTypePriceAndTransactionFilters() = runBlocking {

        val result = repository.filterProperties(
            commune = "Antananarivo Renivohitra",
            fokontany = "Ivandry",
            category = "APARTMENTS",
            transaction = TransactionType.RENT,
            maxPrice = 3_000_000.0
        ).first()
        assertEquals(1, result.size)
        assertEquals(2L, result.first().id)

        val housesForSale = repository.filterProperties(
            commune = "Antananarivo Renivohitra",
            category = "HOUSES",
            transaction = TransactionType.SALE,
            maxPrice = 500_000_000.0
        ).first()
        assertEquals(1, housesForSale.size)
        assertEquals("Ambatobe", housesForSale.first().effectiveFokontany)
    }

    @Test
    fun newPublishedPropertyAppearsDynamicallyInAutocompleteSuggestions() = runBlocking {

        val newProp = Property(
            id = 99L,
            ownerId = 2L,
            title = "Duplex Neuf Talatamaty",
            description = "Proche aéroport Ivato",
            price = 2_200_000.0,
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED,
            address = "Rue de l'Aéroport",
            city = "Ambohidratrimo",
            district = "Talatamaty",
            commune = "Ambohidratrimo",
            fokontany = "Talatamaty",
            quartier = "Talatamaty Centre"
        )
        repository.insertProperty(newProp)

        val hierarchy = repository.getLocationHierarchy().first()
        val suggestionsForTalatamaty = LocationSuggestionEngine.buildSuggestions(
            hierarchyItems = hierarchy,
            query = "Talata",
            selectedCommune = null,
            selectedFokontany = null,
            selectedQuartier = null
        )

        assertTrue(suggestionsForTalatamaty.any { it.level == LocationLevel.FOKONTANY && it.value == "Talatamaty" })
        assertTrue(suggestionsForTalatamaty.any { it.level == LocationLevel.QUARTIER && it.value == "Talatamaty Centre" })
    }

    private class InMemoryLocationPropertyDao(
        private val items: MutableList<Property>
    ) : PropertyDao {
        private val flow = MutableStateFlow(items.toList())

        private fun notifyChange() {
            flow.value = items.toList()
        }

        override fun getPropertiesByStatus(status: PropertyStatus): Flow<List<Property>> =
            flow.map { list -> list.filter { it.status == status } }

        override fun getAllProperties(): Flow<List<Property>> = flow

        override fun getPropertiesByOwner(ownerId: Long): Flow<List<Property>> =
            flow.map { list -> list.filter { it.ownerId == ownerId } }

        override suspend fun getPropertiesByOwnerSync(ownerId: Long): List<Property> =
            items.filter { it.ownerId == ownerId }

        override fun getPropertiesByAgent(agentId: Long): Flow<List<Property>> =
            flow.map { list -> list.filter { it.managedByAgentId == agentId } }

        override suspend fun getPropertiesByAgentSync(agentId: Long): List<Property> =
            items.filter { it.managedByAgentId == agentId }

        override fun getArchivedProperties(): Flow<List<Property>> =
            flow.map { list -> list.filter { it.isArchivedLifecycle } }

        override fun getArchivedPropertiesByOwner(ownerId: Long): Flow<List<Property>> =
            flow.map { list -> list.filter { it.ownerId == ownerId && it.isArchivedLifecycle } }

        override fun getArchivedPropertiesByAgent(agentId: Long): Flow<List<Property>> =
            flow.map { list -> list.filter { it.managedByAgentId == agentId && it.isArchivedLifecycle } }

        override fun getPropertyById(id: Long): Flow<Property?> =
            flow.map { list -> list.firstOrNull { it.id == id } }

        override suspend fun getPropertyByIdSync(id: Long): Property? =
            items.firstOrNull { it.id == id }

        override suspend fun insertProperty(property: Property): Long {
            items.removeAll { it.id == property.id }
            items.add(property)
            notifyChange()
            return property.id
        }

        override suspend fun insertProperties(properties: List<Property>) {
            items.addAll(properties)
            notifyChange()
        }

        override suspend fun updateProperty(property: Property) {
            val idx = items.indexOfFirst { it.id == property.id }
            if (idx != -1) {
                items[idx] = property
                notifyChange()
            }
        }

        override suspend fun updatePropertyStatus(id: Long, status: PropertyStatus, rejectionReason: String?, updatedAt: Long) {}
        override suspend fun incrementViewCount(id: Long) {}
        override suspend fun deleteProperty(id: Long) {
            items.removeAll { it.id == id }
            notifyChange()
        }

        override fun getAllPropertyImages(): Flow<List<PropertyImage>> = MutableStateFlow(emptyList())
        override suspend fun getAllPropertyImagesSync(): List<PropertyImage> = emptyList()
        override fun getImagesForProperty(propertyId: Long): Flow<List<PropertyImage>> = MutableStateFlow(emptyList())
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
        ): Flow<List<Property>> = flow.map { list ->
            list.filter { prop ->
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
                    prop.quartier.contains(city, ignoreCase = true) ||
                    prop.district.contains(city, ignoreCase = true) ||
                    prop.address.contains(city, ignoreCase = true) ||
                    prop.title.contains(city, ignoreCase = true) ||
                    prop.description.contains(city, ignoreCase = true)
                val matchesCommune = commune == null || prop.effectiveCommune.equals(commune, ignoreCase = true)
                val matchesFokontany = fokontany == null || prop.effectiveFokontany.equals(fokontany, ignoreCase = true)
                val matchesQuartier = quartier == null || prop.effectiveQuartier.equals(quartier, ignoreCase = true)
                val matchesType = type == null ||
                    prop.propertyType == type ||
                    (type == PropertyType.HOUSE && prop.propertyType == PropertyType.VILLA) ||
                    (type == PropertyType.VILLA && prop.propertyType == PropertyType.HOUSE) ||
                    (type == PropertyType.APARTMENT && prop.propertyType == PropertyType.STUDIO) ||
                    (type == PropertyType.STUDIO && prop.propertyType == PropertyType.APARTMENT)
                val matchesTrans = transaction == null || prop.transactionType == transaction
                val matchesPrice = maxPrice == null || prop.price <= maxPrice
                val matchesBedrooms = minBedrooms == null || prop.bedrooms >= minBedrooms
                val matchesParking = hasParking == null || prop.parking == hasParking

                matchesStatus && matchesCategory && matchesCity && matchesCommune &&
                    matchesFokontany && matchesQuartier && matchesType && matchesTrans &&
                    matchesPrice && matchesBedrooms && matchesParking
            }
        }

        override fun getLocationHierarchy(
            status: PropertyStatus?,
            isHistory: Boolean,
            allowAnyStatus: Boolean
        ): Flow<List<LocationHierarchyItem>> = flow.map { list ->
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
                .map { (key, matched) ->
                    LocationHierarchyItem(
                        commune = key.first,
                        fokontany = key.second,
                        quartier = key.third,
                        propertyCount = matched.size
                    )
                }
                .sortedByDescending { it.propertyCount }
        }

        override fun getPropertiesInCoordinates(
            minLat: Double,
            maxLat: Double,
            minLng: Double,
            maxLng: Double,
            status: PropertyStatus?
        ): Flow<List<Property>> = MutableStateFlow(emptyList())

        override suspend fun getPropertiesInCoordinatesSync(
            minLat: Double,
            maxLat: Double,
            minLng: Double,
            maxLng: Double,
            status: PropertyStatus?
        ): List<Property> = emptyList()

        override suspend fun getPropertyByServerIdSync(serverId: Long): Property? =
            items.firstOrNull { it.serverId == serverId }

        override suspend fun getPropertyByMutationUuidSync(uuid: String): Property? =
            items.firstOrNull { it.clientMutationUuid == uuid }

        override suspend fun getPendingSyncProperties(): List<Property> =
            items.filter { it.syncStatus.startsWith("PENDING") }

        override suspend fun updatePropertySyncState(
            id: Long,
            serverId: Long?,
            syncStatus: String,
            lastSyncedAt: Long?,
            mutationUuid: String?
        ) {
            val idx = items.indexOfFirst { it.id == id }
            if (idx != -1) {
                val p = items[idx]
                items[idx] = p.copy(
                    serverId = serverId,
                    syncStatus = syncStatus,
                    lastSyncedAt = lastSyncedAt,
                    clientMutationUuid = p.clientMutationUuid ?: mutationUuid
                )
                notifyChange()
            }
        }
    }
}
