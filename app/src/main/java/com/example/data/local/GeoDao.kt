package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.GeoCommune
import com.example.data.model.GeoDistrict
import com.example.data.model.GeoFlatLocationRow
import com.example.data.model.GeoFokontany
import com.example.data.model.GeoQuartier
import com.example.data.model.GeoRegion
import com.example.data.model.GeoSyncMetadata
import kotlinx.coroutines.flow.Flow

@Dao
interface GeoDao {

    // =========================================================================
    // RÉGIONS
    // =========================================================================
    @Query("SELECT * FROM geo_regions ORDER BY name ASC")
    fun getAllRegions(): Flow<List<GeoRegion>>

    @Query("SELECT * FROM geo_regions ORDER BY name ASC")
    suspend fun getAllRegionsSync(): List<GeoRegion>

    @Query("SELECT * FROM geo_regions WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findRegionByName(name: String): GeoRegion?

    @Query("SELECT * FROM geo_regions WHERE id = :id LIMIT 1")
    suspend fun getRegionById(id: Long): GeoRegion?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRegionIgnore(region: GeoRegion): Long

    @Update
    suspend fun updateRegion(region: GeoRegion)

    @Query("DELETE FROM geo_regions WHERE id = :id")
    suspend fun deleteRegion(id: Long)

    @Query("SELECT COUNT(*) FROM geo_regions")
    suspend fun countRegionsSync(): Int

    // =========================================================================
    // DISTRICTS
    // =========================================================================
    @Query("SELECT * FROM geo_districts ORDER BY name ASC")
    fun getAllDistricts(): Flow<List<GeoDistrict>>

    @Query("SELECT * FROM geo_districts ORDER BY name ASC")
    suspend fun getAllDistrictsSync(): List<GeoDistrict>

    @Query("SELECT * FROM geo_districts WHERE regionId = :regionId ORDER BY name ASC")
    suspend fun getDistrictsByRegionSync(regionId: Long): List<GeoDistrict>

    @Query("SELECT * FROM geo_districts WHERE regionId = :regionId AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findDistrictByRegionAndName(regionId: Long, name: String): GeoDistrict?

    @Query("SELECT * FROM geo_districts WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findDistrictByName(name: String): GeoDistrict?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDistrictIgnore(district: GeoDistrict): Long

    @Update
    suspend fun updateDistrict(district: GeoDistrict)

    @Query("DELETE FROM geo_districts WHERE id = :id")
    suspend fun deleteDistrict(id: Long)

    @Query("SELECT COUNT(*) FROM geo_districts")
    suspend fun countDistrictsSync(): Int

    // =========================================================================
    // COMMUNES
    // =========================================================================
    @Query("SELECT * FROM geo_communes ORDER BY name ASC")
    fun getAllCommunes(): Flow<List<GeoCommune>>

    @Query("SELECT * FROM geo_communes ORDER BY name ASC")
    suspend fun getAllCommunesSync(): List<GeoCommune>

    @Query("SELECT * FROM geo_communes WHERE districtId = :districtId ORDER BY name ASC")
    suspend fun getCommunesByDistrictSync(districtId: Long): List<GeoCommune>

    @Query("SELECT * FROM geo_communes WHERE districtId = :districtId AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findCommuneByDistrictAndName(districtId: Long, name: String): GeoCommune?

    @Query("SELECT * FROM geo_communes WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findCommuneByName(name: String): GeoCommune?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCommuneIgnore(commune: GeoCommune): Long

    @Update
    suspend fun updateCommune(commune: GeoCommune)

    @Query("DELETE FROM geo_communes WHERE id = :id")
    suspend fun deleteCommune(id: Long)

    @Query("SELECT COUNT(*) FROM geo_communes")
    suspend fun countCommunesSync(): Int

    // =========================================================================
    // FOKONTANY
    // =========================================================================
    @Query("SELECT * FROM geo_fokontany ORDER BY name ASC")
    fun getAllFokontany(): Flow<List<GeoFokontany>>

    @Query("SELECT * FROM geo_fokontany WHERE communeId = :communeId ORDER BY name ASC")
    suspend fun getFokontanyByCommuneSync(communeId: Long): List<GeoFokontany>

    @Query("SELECT * FROM geo_fokontany WHERE communeId = :communeId AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findFokontanyByCommuneAndName(communeId: Long, name: String): GeoFokontany?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFokontanyIgnore(fokontany: GeoFokontany): Long

    @Update
    suspend fun updateFokontany(fokontany: GeoFokontany)

    @Query("DELETE FROM geo_fokontany WHERE id = :id")
    suspend fun deleteFokontany(id: Long)

    @Query("SELECT COUNT(*) FROM geo_fokontany")
    suspend fun countFokontanySync(): Int

    // =========================================================================
    // QUARTIERS
    // =========================================================================
    @Query("SELECT * FROM geo_quartiers ORDER BY name ASC")
    fun getAllQuartiers(): Flow<List<GeoQuartier>>

    @Query("SELECT * FROM geo_quartiers WHERE communeId = :communeId AND LOWER(TRIM(fokontanyName)) = LOWER(TRIM(:fokontanyName)) AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findQuartierByKeys(communeId: Long, fokontanyName: String, name: String): GeoQuartier?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuartierIgnore(quartier: GeoQuartier): Long

    @Update
    suspend fun updateQuartier(quartier: GeoQuartier)

    @Query("DELETE FROM geo_quartiers WHERE id = :id")
    suspend fun deleteQuartier(id: Long)

    @Query("SELECT COUNT(*) FROM geo_quartiers")
    suspend fun countQuartiersSync(): Int

    // =========================================================================
    // REQUÊTE HIÉRARCHIQUE COMPLÈTE (RÉGION -> DISTRICT -> COMMUNE -> FOKONTANY -> QUARTIER)
    // =========================================================================
    @Query("""
        SELECT
            r.id AS regionId,
            r.name AS regionName,
            r.province AS province,
            d.id AS districtId,
            d.name AS districtName,
            c.id AS communeId,
            c.name AS communeName,
            c.communeType AS communeType,
            c.latitude AS latitude,
            c.longitude AS longitude,
            f.id AS fokontanyId,
            COALESCE(f.name, '') AS fokontanyName,
            q.id AS quartierId,
            COALESCE(q.name, '') AS quartierName
        FROM geo_regions r
        INNER JOIN geo_districts d ON d.regionId = r.id
        INNER JOIN geo_communes c ON c.districtId = d.id
        LEFT JOIN geo_fokontany f ON f.communeId = c.id
        LEFT JOIN geo_quartiers q ON q.fokontanyId = f.id
        ORDER BY r.name ASC, d.name ASC, c.name ASC, f.name ASC, q.name ASC
    """)
    fun getAllFlatGeoLocations(): Flow<List<GeoFlatLocationRow>>

    @Query("""
        SELECT
            r.id AS regionId,
            r.name AS regionName,
            r.province AS province,
            d.id AS districtId,
            d.name AS districtName,
            c.id AS communeId,
            c.name AS communeName,
            c.communeType AS communeType,
            c.latitude AS latitude,
            c.longitude AS longitude,
            f.id AS fokontanyId,
            COALESCE(f.name, '') AS fokontanyName,
            q.id AS quartierId,
            COALESCE(q.name, '') AS quartierName
        FROM geo_regions r
        INNER JOIN geo_districts d ON d.regionId = r.id
        INNER JOIN geo_communes c ON c.districtId = d.id
        LEFT JOIN geo_fokontany f ON f.communeId = c.id
        LEFT JOIN geo_quartiers q ON q.fokontanyId = f.id
        ORDER BY r.name ASC, d.name ASC, c.name ASC, f.name ASC, q.name ASC
    """)
    suspend fun getAllFlatGeoLocationsSync(): List<GeoFlatLocationRow>

    @Query("SELECT r.name FROM geo_regions r LEFT JOIN geo_districts d ON d.regionId = r.id WHERE d.id IS NULL ORDER BY r.name ASC")
    suspend fun getRegionsWithoutDistricts(): List<String>

    @Query("SELECT d.name FROM geo_districts d LEFT JOIN geo_communes c ON c.districtId = d.id WHERE c.id IS NULL ORDER BY d.name ASC")
    suspend fun getDistrictsWithoutCommunes(): List<String>

    // =========================================================================
    // MÉTADONNÉES DE SYNCHRONISATION
    // =========================================================================
    @Query("SELECT * FROM geo_sync_metadata WHERE id = 1 LIMIT 1")
    fun getSyncMetadata(): Flow<GeoSyncMetadata?>

    @Query("SELECT * FROM geo_sync_metadata WHERE id = 1 LIMIT 1")
    suspend fun getSyncMetadataSync(): GeoSyncMetadata?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncMetadata(metadata: GeoSyncMetadata)
}
