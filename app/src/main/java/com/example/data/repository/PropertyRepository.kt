package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.InteractionDao
import com.example.data.local.PropertyDao
import com.example.data.local.UserDao
import com.example.data.model.Property
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.PropertyWithDetails
import com.example.data.model.TransactionType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class PropertyRepository(
    private val propertyDao: PropertyDao,
    private val userDao: UserDao? = null,
    private val interactionDao: InteractionDao? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    constructor(context: Context) : this(
        propertyDao = AppDatabase.getDatabase(context).propertyDao(),
        userDao = AppDatabase.getDatabase(context).userDao(),
        interactionDao = AppDatabase.getDatabase(context).interactionDao(),
        ioDispatcher = Dispatchers.IO
    )

    fun getAllProperties(): Flow<List<Property>> =
        propertyDao.getAllProperties().flowOn(ioDispatcher)

    fun getPropertiesByStatus(status: PropertyStatus): Flow<List<Property>> =
        propertyDao.getPropertiesByStatus(status).flowOn(ioDispatcher)

    fun getPublishedProperties(): Flow<List<Property>> =
        propertyDao.getPropertiesByStatus(PropertyStatus.PUBLISHED).flowOn(ioDispatcher)

    fun getPropertiesByOwner(ownerId: Long): Flow<List<Property>> =
        propertyDao.getPropertiesByOwner(ownerId).flowOn(ioDispatcher)

    fun getPropertiesByAgent(agentId: Long): Flow<List<Property>> =
        propertyDao.getPropertiesByAgent(agentId).flowOn(ioDispatcher)

    fun getPropertyById(id: Long): Flow<Property?> =
        propertyDao.getPropertyById(id).flowOn(ioDispatcher)

    fun getImagesForProperty(propertyId: Long): Flow<List<PropertyImage>> =
        propertyDao.getImagesForProperty(propertyId).flowOn(ioDispatcher)

    fun filterProperties(
        city: String? = null,
        commune: String? = null,
        fokontany: String? = null,
        quartier: String? = null,
        category: String? = null,
        type: PropertyType? = null,
        transaction: TransactionType? = null,
        status: PropertyStatus? = null,
        isHistory: Boolean = false,
        allowAnyStatus: Boolean = false,
        maxPrice: Double? = null,
        minBedrooms: Int? = null,
        hasParking: Boolean? = null
    ): Flow<List<Property>> =
        propertyDao.filterProperties(
            city = city,
            commune = commune,
            fokontany = fokontany,
            quartier = quartier,
            category = category,
            type = type,
            transaction = transaction,
            status = status,
            isHistory = isHistory,
            allowAnyStatus = allowAnyStatus,
            maxPrice = maxPrice,
            minBedrooms = minBedrooms,
            hasParking = hasParking
        ).flowOn(ioDispatcher)

    fun getLocationHierarchy(
        status: PropertyStatus? = PropertyStatus.PUBLISHED,
        isHistory: Boolean = false,
        allowAnyStatus: Boolean = false
    ): Flow<List<com.example.data.model.LocationHierarchyItem>> =
        propertyDao.getLocationHierarchy(
            status = status,
            isHistory = isHistory,
            allowAnyStatus = allowAnyStatus
        ).flowOn(ioDispatcher)

    fun getSoldProperties(): Flow<List<Property>> =
        propertyDao.getPropertiesByStatus(PropertyStatus.SOLD).flowOn(ioDispatcher)

    fun getRentedProperties(): Flow<List<Property>> =
        propertyDao.getPropertiesByStatus(PropertyStatus.RENTED).flowOn(ioDispatcher)

    fun getHistoryProperties(): Flow<List<Property>> =
        propertyDao.filterProperties(isHistory = true).flowOn(ioDispatcher)

    fun getPublishedPropertiesWithDetails(): Flow<List<PropertyWithDetails>> {
        val uDao = userDao ?: return propertyDao.getPropertiesByStatus(PropertyStatus.PUBLISHED)
            .combine(propertyDao.getAllPropertyImages()) { props, images ->
                val imagesByProp = images.groupBy { it.propertyId }
                props.map { PropertyWithDetails(property = it, images = imagesByProp[it.id].orEmpty()) }
            }.flowOn(ioDispatcher)

        return combine(
            propertyDao.getPropertiesByStatus(PropertyStatus.PUBLISHED),
            propertyDao.getAllPropertyImages(),
            uDao.getAllUsers()
        ) { properties, allImages, users ->
            val imagesByProp = allImages.groupBy { it.propertyId }
            val usersById = users.associateBy { it.id }
            properties.map { prop ->
                val images = imagesByProp[prop.id].orEmpty()
                val owner = usersById[prop.ownerId]
                val agent = prop.managedByAgentId?.let { agentId -> usersById[agentId] }
                PropertyWithDetails(
                    property = prop,
                    images = images,
                    owner = owner,
                    agent = agent
                )
            }
        }.flowOn(ioDispatcher)
    }

    fun getPropertyDetails(propertyId: Long, currentUserId: Long? = null): Flow<PropertyWithDetails?> {
        val uDao = userDao
        if (uDao == null) {
            return combine(
                propertyDao.getPropertyById(propertyId),
                propertyDao.getImagesForProperty(propertyId)
            ) { prop, images ->
                if (prop == null) null else PropertyWithDetails(property = prop, images = images)
            }.flowOn(ioDispatcher)
        }

        return combine(
            propertyDao.getPropertyById(propertyId),
            propertyDao.getImagesForProperty(propertyId),
            uDao.getAllUsers()
        ) { prop, images, users ->
            if (prop == null) return@combine null
            val usersById = users.associateBy { it.id }
            val owner = usersById[prop.ownerId]
            val agent = prop.managedByAgentId?.let { agentId -> usersById[agentId] }
            val isFav = if (currentUserId != null && interactionDao != null) {
                interactionDao.getFavorite(currentUserId, prop.id) != null
            } else false

            PropertyWithDetails(
                property = prop,
                images = images,
                owner = owner,
                agent = agent,
                isFavorite = isFav
            )
        }.flowOn(ioDispatcher)
    }

    suspend fun getPropertyByIdSync(id: Long): Property? = withContext(ioDispatcher) {
        propertyDao.getPropertyByIdSync(id)
    }

    suspend fun getPropertiesByOwnerSync(ownerId: Long): List<Property> = withContext(ioDispatcher) {
        propertyDao.getPropertiesByOwnerSync(ownerId)
    }

    suspend fun getPropertiesByAgentSync(agentId: Long): List<Property> = withContext(ioDispatcher) {
        propertyDao.getPropertiesByAgentSync(agentId)
    }

    suspend fun insertProperty(property: Property): Long = withContext(ioDispatcher) {
        propertyDao.insertProperty(property)
    }

    suspend fun insertProperties(properties: List<Property>) = withContext(ioDispatcher) {
        propertyDao.insertProperties(properties)
    }

    suspend fun updateProperty(property: Property) = withContext(ioDispatcher) {
        propertyDao.updateProperty(property)
    }

    suspend fun updatePropertyStatus(
        id: Long,
        status: PropertyStatus,
        rejectionReason: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    ) = withContext(ioDispatcher) {
        propertyDao.updatePropertyStatus(id = id, status = status, rejectionReason = rejectionReason, updatedAt = updatedAt)
    }

    suspend fun incrementViewCount(id: Long) = withContext(ioDispatcher) {
        propertyDao.incrementViewCount(id)
    }

    suspend fun deleteProperty(id: Long) = withContext(ioDispatcher) {
        propertyDao.deleteProperty(id)
    }

    suspend fun insertPropertyWithImages(property: Property, images: List<PropertyImage>): Long =
        withContext(ioDispatcher) {
            propertyDao.insertPropertyWithImages(property, images)
        }

    suspend fun updatePropertyWithImages(property: Property, images: List<PropertyImage>) =
        withContext(ioDispatcher) {
            propertyDao.updatePropertyWithImages(property, images)
        }

    suspend fun insertPropertyImage(image: PropertyImage): Long = withContext(ioDispatcher) {
        propertyDao.insertPropertyImage(image)
    }

    suspend fun insertPropertyImages(images: List<PropertyImage>) = withContext(ioDispatcher) {
        propertyDao.insertPropertyImages(images)
    }

    suspend fun deleteImagesForProperty(propertyId: Long) = withContext(ioDispatcher) {
        propertyDao.deleteImagesForProperty(propertyId)
    }

    fun getPropertiesInCoordinates(
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        status: PropertyStatus? = PropertyStatus.PUBLISHED
    ): Flow<List<Property>> =
        propertyDao.getPropertiesInCoordinates(minLat, maxLat, minLng, maxLng, status).flowOn(ioDispatcher)

    suspend fun getPropertiesInCoordinatesSync(
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        status: PropertyStatus? = PropertyStatus.PUBLISHED
    ): List<Property> = withContext(ioDispatcher) {
        propertyDao.getPropertiesInCoordinatesSync(minLat, maxLat, minLng, maxLng, status)
    }
}
