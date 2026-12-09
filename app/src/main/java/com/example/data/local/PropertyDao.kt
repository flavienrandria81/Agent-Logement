package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.Property
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface PropertyDao {
    @Query("SELECT * FROM properties WHERE status = :status ORDER BY createdAt DESC")
    fun getPropertiesByStatus(status: PropertyStatus): Flow<List<Property>>

    @Query("SELECT * FROM properties ORDER BY createdAt DESC")
    fun getAllProperties(): Flow<List<Property>>

    @Query("SELECT * FROM properties WHERE ownerId = :ownerId ORDER BY createdAt DESC")
    fun getPropertiesByOwner(ownerId: Long): Flow<List<Property>>

    @Query("SELECT * FROM properties WHERE ownerId = :ownerId")
    suspend fun getPropertiesByOwnerSync(ownerId: Long): List<Property>

    @Query("SELECT * FROM properties WHERE managedByAgentId = :agentId ORDER BY createdAt DESC")
    fun getPropertiesByAgent(agentId: Long): Flow<List<Property>>

    @Query("SELECT * FROM properties WHERE managedByAgentId = :agentId")
    suspend fun getPropertiesByAgentSync(agentId: Long): List<Property>

    @Query("SELECT * FROM properties WHERE status IN ('SOLD', 'RENTED', 'ARCHIVED') ORDER BY COALESCE(archivedAt, updatedAt) DESC")
    fun getArchivedProperties(): Flow<List<Property>>

    @Query("SELECT * FROM properties WHERE ownerId = :ownerId AND status IN ('SOLD', 'RENTED', 'ARCHIVED') ORDER BY COALESCE(archivedAt, updatedAt) DESC")
    fun getArchivedPropertiesByOwner(ownerId: Long): Flow<List<Property>>

    @Query("SELECT * FROM properties WHERE managedByAgentId = :agentId AND status IN ('SOLD', 'RENTED', 'ARCHIVED') ORDER BY COALESCE(archivedAt, updatedAt) DESC")
    fun getArchivedPropertiesByAgent(agentId: Long): Flow<List<Property>>

    @Query("SELECT * FROM properties WHERE id = :id LIMIT 1")
    fun getPropertyById(id: Long): Flow<Property?>

    @Query("SELECT * FROM properties WHERE id = :id LIMIT 1")
    suspend fun getPropertyByIdSync(id: Long): Property?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProperty(property: Property): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProperties(properties: List<Property>)

    @Update
    suspend fun updateProperty(property: Property)

    @Query("UPDATE properties SET status = :status, rejectionReason = :rejectionReason, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updatePropertyStatus(
        id: Long,
        status: PropertyStatus,
        rejectionReason: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE properties SET viewCount = viewCount + 1 WHERE id = :id")
    suspend fun incrementViewCount(id: Long)

    @Query("DELETE FROM properties WHERE id = :id")
    suspend fun deleteProperty(id: Long)

    @Query("SELECT * FROM property_images ORDER BY displayOrder ASC")
    fun getAllPropertyImages(): Flow<List<PropertyImage>>

    @Query("SELECT * FROM property_images ORDER BY displayOrder ASC")
    suspend fun getAllPropertyImagesSync(): List<PropertyImage>

    @Query("SELECT * FROM property_images WHERE propertyId = :propertyId ORDER BY displayOrder ASC")
    fun getImagesForProperty(propertyId: Long): Flow<List<PropertyImage>>

    @Query("SELECT * FROM property_images WHERE propertyId = :propertyId ORDER BY displayOrder ASC")
    suspend fun getImagesForPropertySync(propertyId: Long): List<PropertyImage>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPropertyImage(image: PropertyImage): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPropertyImages(images: List<PropertyImage>)

    @Query("DELETE FROM property_images WHERE propertyId = :propertyId")
    suspend fun deleteImagesForProperty(propertyId: Long)

    @androidx.room.Transaction
    suspend fun insertPropertyWithImages(property: Property, images: List<PropertyImage>): Long {
        val id = insertProperty(property)
        val imagesWithId = images.map { it.copy(propertyId = id) }
        if (imagesWithId.isNotEmpty()) {
            insertPropertyImages(imagesWithId)
        }
        return id
    }

    @androidx.room.Transaction
    suspend fun updatePropertyWithImages(property: Property, images: List<PropertyImage>) {
        updateProperty(property)
        deleteImagesForProperty(property.id)
        if (images.isNotEmpty()) {
            val imagesWithId = images.map { it.copy(propertyId = property.id) }
            insertPropertyImages(imagesWithId)
        }
    }

    @Query("""
        SELECT * FROM properties
        WHERE (
            (:status IS NOT NULL AND status = :status)
            OR (:status IS NULL AND :isHistory = 1 AND status IN ('SOLD', 'RENTED'))
            OR (:status IS NULL AND :isHistory = 0 AND :allowAnyStatus = 1)
            OR (:status IS NULL AND :isHistory = 0 AND :allowAnyStatus = 0 AND status = 'PUBLISHED')
        )
        AND (
            :city IS NULL
            OR city LIKE '%' || :city || '%'
            OR region LIKE '%' || :city || '%'
            OR adminDistrict LIKE '%' || :city || '%'
            OR commune LIKE '%' || :city || '%'
            OR fokontany LIKE '%' || :city || '%'
            OR quartier LIKE '%' || :city || '%'
            OR district LIKE '%' || :city || '%'
            OR address LIKE '%' || :city || '%'
            OR title LIKE '%' || :city || '%'
            OR description LIKE '%' || :city || '%'
        )
        AND (:commune IS NULL OR LOWER(CASE WHEN commune != '' THEN commune ELSE city END) = LOWER(:commune))
        AND (:fokontany IS NULL OR LOWER(CASE WHEN fokontany != '' THEN fokontany ELSE district END) = LOWER(:fokontany))
        AND (:quartier IS NULL OR LOWER(CASE WHEN quartier != '' THEN quartier ELSE address END) = LOWER(:quartier))
        AND (
            :category IS NULL
            OR (:category = 'HOUSES' AND propertyType IN ('HOUSE', 'VILLA'))
            OR (:category = 'APARTMENTS' AND propertyType IN ('APARTMENT', 'STUDIO'))
            OR (:category = 'LANDS' AND propertyType = 'LAND')
            OR (:category = 'COMMERCIAL' AND propertyType = 'COMMERCIAL')
        )
        AND (:type IS NULL
             OR propertyType = :type
             OR (:type = 'HOUSE' AND propertyType = 'VILLA')
             OR (:type = 'VILLA' AND propertyType = 'HOUSE')
             OR (:type = 'APARTMENT' AND propertyType = 'STUDIO')
             OR (:type = 'STUDIO' AND propertyType = 'APARTMENT'))
        AND (:transaction IS NULL OR transactionType = :transaction)
        AND (:maxPrice IS NULL OR price <= :maxPrice)
        AND (:minBedrooms IS NULL OR bedrooms >= :minBedrooms)
        AND (:hasParking IS NULL OR parking = :hasParking)
        ORDER BY createdAt DESC
    """)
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
    ): Flow<List<Property>>

    @Query("""
        SELECT
            CASE WHEN commune != '' THEN commune ELSE city END AS commune,
            CASE WHEN fokontany != '' THEN fokontany ELSE district END AS fokontany,
            CASE WHEN quartier != '' THEN quartier ELSE address END AS quartier,
            COUNT(*) AS propertyCount,
            region AS region,
            adminDistrict AS district,
            '' AS province,
            AVG(latitude) AS latitude,
            AVG(longitude) AS longitude
        FROM properties
        WHERE (
            (:status IS NOT NULL AND status = :status)
            OR (:status IS NULL AND :isHistory = 1 AND status IN ('SOLD', 'RENTED'))
            OR (:status IS NULL AND :isHistory = 0 AND :allowAnyStatus = 1)
            OR (:status IS NULL AND :isHistory = 0 AND :allowAnyStatus = 0 AND status = 'PUBLISHED')
        )
        GROUP BY
            CASE WHEN commune != '' THEN commune ELSE city END,
            CASE WHEN fokontany != '' THEN fokontany ELSE district END,
            CASE WHEN quartier != '' THEN quartier ELSE address END,
            region,
            adminDistrict
        ORDER BY propertyCount DESC, commune ASC, fokontany ASC, quartier ASC
    """)
    fun getLocationHierarchy(
        status: PropertyStatus? = PropertyStatus.PUBLISHED,
        isHistory: Boolean = false,
        allowAnyStatus: Boolean = false
    ): Flow<List<com.example.data.model.LocationHierarchyItem>>

    @Query("""
        SELECT * FROM properties
        WHERE latitude BETWEEN :minLat AND :maxLat
          AND longitude BETWEEN :minLng AND :maxLng
          AND (:status IS NULL OR status = :status)
        ORDER BY createdAt DESC
    """)
    fun getPropertiesInCoordinates(
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        status: PropertyStatus? = PropertyStatus.PUBLISHED
    ): Flow<List<Property>>

    @Query("""
        SELECT * FROM properties
        WHERE latitude BETWEEN :minLat AND :maxLat
          AND longitude BETWEEN :minLng AND :maxLng
          AND (:status IS NULL OR status = :status)
        ORDER BY createdAt DESC
    """)
    suspend fun getPropertiesInCoordinatesSync(
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        status: PropertyStatus? = PropertyStatus.PUBLISHED
    ): List<Property>

    @Query("SELECT * FROM properties WHERE serverId = :serverId LIMIT 1")
    suspend fun getPropertyByServerIdSync(serverId: Long): Property?

    @Query("SELECT * FROM properties WHERE clientMutationUuid = :uuid LIMIT 1")
    suspend fun getPropertyByMutationUuidSync(uuid: String): Property?

    @Query("SELECT * FROM properties WHERE syncStatus LIKE 'PENDING%' ORDER BY updatedAt ASC")
    suspend fun getPendingSyncProperties(): List<Property>

    @Query("UPDATE properties SET serverId = :serverId, syncStatus = :syncStatus, lastSyncedAt = :lastSyncedAt, clientMutationUuid = COALESCE(clientMutationUuid, :mutationUuid) WHERE id = :id")
    suspend fun updatePropertySyncState(
        id: Long,
        serverId: Long?,
        syncStatus: String,
        lastSyncedAt: Long?,
        mutationUuid: String? = null
    )
}
