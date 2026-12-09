package com.example

import com.example.data.local.PropertyDao
import com.example.data.model.Property
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.TransactionType
import com.example.data.repository.PropertyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PropertyRepositoryTest {

    private lateinit var fakePropertyDao: FakePropertyDao
    private lateinit var repository: PropertyRepository

    private val sampleProperty = Property(
        id = 1L,
        ownerId = 10L,
        title = "Villa Bord de Mer Nosy Be",
        description = "Magnifique villa avec accès direct à la plage",
        price = 600_000_000.0,
        currency = "Ar",
        propertyType = PropertyType.VILLA,
        transactionType = TransactionType.SALE,
        status = PropertyStatus.PUBLISHED,
        city = "Nosy Be",
        district = "Hell-Ville",
        latitude = -13.4000,
        longitude = 48.2667,
        area = 350.0,
        bedrooms = 5,
        bathrooms = 4,
        parking = true
    )

    @Before
    fun setUp() {
        fakePropertyDao = FakePropertyDao(mutableListOf(sampleProperty))
        repository = PropertyRepository(
            propertyDao = fakePropertyDao,
            ioDispatcher = Dispatchers.Unconfined
        )
    }

    @Test
    fun testGetAllPropertiesFlow() = runBlocking {
        val properties = repository.getAllProperties().first()
        assertEquals(1, properties.size)
        assertEquals("Villa Bord de Mer Nosy Be", properties.first().title)
    }

    @Test
    fun testGetPublishedPropertiesFlow() = runBlocking {
        val published = repository.getPublishedProperties().first()
        assertEquals(1, published.size)
        assertEquals(PropertyStatus.PUBLISHED, published.first().status)
    }

    @Test
    fun testInsertAndGetPropertyById() = runBlocking {
        val newProperty = Property(
            id = 2L,
            ownerId = 20L,
            title = "Studio T1 Analakely",
            description = "Studio rénové",
            price = 500_000.0,
            currency = "Ar",
            propertyType = PropertyType.STUDIO,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo"
        )

        val insertedId = repository.insertProperty(newProperty)
        assertEquals(2L, insertedId)

        val retrieved = repository.getPropertyById(2L).first()
        assertNotNull(retrieved)
        assertEquals("Studio T1 Analakely", retrieved?.title)
        assertEquals(500_000.0, retrieved?.price ?: 0.0, 0.001)
    }

    @Test
    fun testUpdateProperty() = runBlocking {
        val updated = sampleProperty.copy(
            price = 580_000_000.0,
            title = "Villa Bord de Mer Nosy Be (Prix en baisse)"
        )

        repository.updateProperty(updated)

        val retrieved = repository.getPropertyById(sampleProperty.id).first()
        assertNotNull(retrieved)
        assertEquals("Villa Bord de Mer Nosy Be (Prix en baisse)", retrieved?.title)
        assertEquals(580_000_000.0, retrieved?.price ?: 0.0, 0.001)
    }

    @Test
    fun testUpdatePropertyStatus() = runBlocking {
        repository.updatePropertyStatus(sampleProperty.id, PropertyStatus.SOLD)

        val retrieved = repository.getPropertyById(sampleProperty.id).first()
        assertEquals(PropertyStatus.SOLD, retrieved?.status)
    }

    @Test
    fun testDeleteProperty() = runBlocking {
        repository.deleteProperty(sampleProperty.id)

        val retrieved = repository.getPropertyById(sampleProperty.id).first()
        assertNull(retrieved)
    }

    @Test
    fun testIncrementViewCount() = runBlocking {
        val initialViews = sampleProperty.viewCount
        repository.incrementViewCount(sampleProperty.id)

        val retrieved = repository.getPropertyById(sampleProperty.id).first()
        assertEquals(initialViews + 1, retrieved?.viewCount)
    }

    @Test
    fun testInsertPropertyWithImages() = runBlocking {
        val propToInsert = Property(
            id = 3L,
            ownerId = 15L,
            title = "Terrain constructible Tamatave",
            description = "Terrain plat viabilisé",
            price = 80_000_000.0,
            currency = "Ar",
            propertyType = PropertyType.LAND,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED,
            city = "Toamasina"
        )

        val images = listOf(
            PropertyImage(id = 101L, propertyId = 3L, imageUrl = "https://img.example.com/terrain1.jpg", isPrimary = true),
            PropertyImage(id = 102L, propertyId = 3L, imageUrl = "https://img.example.com/terrain2.jpg", isPrimary = false)
        )

        val newId = repository.insertPropertyWithImages(propToInsert, images)
        assertEquals(3L, newId)

        val retrievedImages = repository.getImagesForProperty(newId).first()
        assertEquals(2, retrievedImages.size)
        assertTrue(retrievedImages.any { it.isPrimary })
    }

    private class FakePropertyDao(
        private val properties: MutableList<Property> = mutableListOf(),
        private val images: MutableList<PropertyImage> = mutableListOf()
    ) : PropertyDao {

        private val propertiesFlow = MutableStateFlow<List<Property>>(properties)
        private val imagesFlow = MutableStateFlow<List<PropertyImage>>(images)

        private fun notifyChange() {
            propertiesFlow.value = properties.toList()
            imagesFlow.value = images.toList()
        }

        override fun getPropertiesByStatus(status: PropertyStatus): Flow<List<Property>> =
            flowOf(properties.filter { it.status == status })

        override fun getAllProperties(): Flow<List<Property>> = propertiesFlow

        override fun getPropertiesByOwner(ownerId: Long): Flow<List<Property>> =
            flowOf(properties.filter { it.ownerId == ownerId })

        override suspend fun getPropertiesByOwnerSync(ownerId: Long): List<Property> =
            properties.filter { it.ownerId == ownerId }

        override fun getPropertiesByAgent(agentId: Long): Flow<List<Property>> =
            flowOf(properties.filter { it.managedByAgentId == agentId })

        override suspend fun getPropertiesByAgentSync(agentId: Long): List<Property> =
            properties.filter { it.managedByAgentId == agentId }

        override fun getArchivedProperties(): Flow<List<Property>> =
            propertiesFlow.map { list -> list.filter { it.isArchivedLifecycle } }

        override fun getArchivedPropertiesByOwner(ownerId: Long): Flow<List<Property>> =
            propertiesFlow.map { list -> list.filter { it.ownerId == ownerId && it.isArchivedLifecycle } }

        override fun getArchivedPropertiesByAgent(agentId: Long): Flow<List<Property>> =
            propertiesFlow.map { list -> list.filter { it.managedByAgentId == agentId && it.isArchivedLifecycle } }

        override fun getPropertyById(id: Long): Flow<Property?> =
            flowOf(properties.firstOrNull { it.id == id })

        override suspend fun getPropertyByIdSync(id: Long): Property? =
            properties.firstOrNull { it.id == id }

        override suspend fun insertProperty(property: Property): Long {
            properties.removeAll { it.id == property.id }
            properties.add(property)
            notifyChange()
            return property.id
        }

        override suspend fun insertProperties(properties: List<Property>) {
            this.properties.addAll(properties)
            notifyChange()
        }

        override suspend fun updateProperty(property: Property) {
            val index = properties.indexOfFirst { it.id == property.id }
            if (index != -1) {
                properties[index] = property
                notifyChange()
            }
        }

        override suspend fun updatePropertyStatus(id: Long, status: PropertyStatus, rejectionReason: String?, updatedAt: Long) {
            val index = properties.indexOfFirst { it.id == id }
            if (index != -1) {
                properties[index] = properties[index].copy(status = status, rejectionReason = rejectionReason, updatedAt = updatedAt)
                notifyChange()
            }
        }

        override suspend fun incrementViewCount(id: Long) {
            val index = properties.indexOfFirst { it.id == id }
            if (index != -1) {
                properties[index] = properties[index].copy(viewCount = properties[index].viewCount + 1)
                notifyChange()
            }
        }

        override suspend fun deleteProperty(id: Long) {
            properties.removeAll { it.id == id }
            images.removeAll { it.propertyId == id }
            notifyChange()
        }

        override fun getAllPropertyImages(): Flow<List<PropertyImage>> = imagesFlow

        override suspend fun getAllPropertyImagesSync(): List<PropertyImage> = images.toList()

        override fun getImagesForProperty(propertyId: Long): Flow<List<PropertyImage>> =
            flowOf(images.filter { it.propertyId == propertyId })

        override suspend fun getImagesForPropertySync(propertyId: Long): List<PropertyImage> =
            images.filter { it.propertyId == propertyId }

        override suspend fun insertPropertyImage(image: PropertyImage): Long {
            images.removeAll { it.id == image.id }
            images.add(image)
            notifyChange()
            return image.id
        }

        override suspend fun insertPropertyImages(images: List<PropertyImage>) {
            this.images.addAll(images)
            notifyChange()
        }

        override suspend fun deleteImagesForProperty(propertyId: Long) {
            images.removeAll { it.propertyId == propertyId }
            notifyChange()
        }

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
            return flowOf(properties.filter { prop ->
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
            properties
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
        ): Flow<List<Property>> = flowOf(properties.filter {
            (status == null || it.status == status) && it.latitude in minLat..maxLat && it.longitude in minLng..maxLng
        })

        override suspend fun getPropertiesInCoordinatesSync(
            minLat: Double,
            maxLat: Double,
            minLng: Double,
            maxLng: Double,
            status: PropertyStatus?
        ): List<Property> = properties.filter {
            (status == null || it.status == status) && it.latitude in minLat..maxLat && it.longitude in minLng..maxLng
        }

        override suspend fun getPropertyByServerIdSync(serverId: Long): Property? =
            properties.firstOrNull { it.serverId == serverId }

        override suspend fun getPropertyByMutationUuidSync(uuid: String): Property? =
            properties.firstOrNull { it.clientMutationUuid == uuid }

        override suspend fun getPendingSyncProperties(): List<Property> =
            properties.filter { it.syncStatus.startsWith("PENDING") }

        override suspend fun updatePropertySyncState(
            id: Long,
            serverId: Long?,
            syncStatus: String,
            lastSyncedAt: Long?,
            mutationUuid: String?
        ) {
            val idx = properties.indexOfFirst { it.id == id }
            if (idx != -1) {
                val p = properties[idx]
                properties[idx] = p.copy(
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
