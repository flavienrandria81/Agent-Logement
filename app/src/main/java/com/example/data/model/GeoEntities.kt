package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "geo_regions",
    indices = [
        Index(value = ["name"], unique = true),
        Index(value = ["province"])
    ]
)
data class GeoRegion(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val code: String = "",
    val name: String,
    val province: String,
    val chefLieu: String = "",
    val latitude: Double = -18.8792,
    val longitude: Double = 47.5079,
    val source: String = "SEED",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "geo_districts",
    indices = [
        Index(value = ["regionId", "name"], unique = true),
        Index(value = ["name"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = GeoRegion::class,
            parentColumns = ["id"],
            childColumns = ["regionId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class GeoDistrict(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val regionId: Long,
    val code: String = "",
    val name: String,
    val chefLieu: String = "",
    val latitude: Double = -18.8792,
    val longitude: Double = 47.5079,
    val source: String = "SEED",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "geo_communes",
    indices = [
        Index(value = ["districtId", "name"], unique = true),
        Index(value = ["name"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = GeoDistrict::class,
            parentColumns = ["id"],
            childColumns = ["districtId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class GeoCommune(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val districtId: Long,
    val code: String = "",
    val name: String,
    val communeType: String = "Rurale",
    val latitude: Double = -18.8792,
    val longitude: Double = 47.5079,
    val source: String = "SEED",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "geo_fokontany",
    indices = [
        Index(value = ["communeId", "name"], unique = true),
        Index(value = ["name"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = GeoCommune::class,
            parentColumns = ["id"],
            childColumns = ["communeId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class GeoFokontany(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val communeId: Long,
    val code: String = "",
    val name: String,
    val source: String = "SEED",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "geo_quartiers",
    indices = [
        Index(value = ["communeId", "fokontanyName", "name"], unique = true),
        Index(value = ["fokontanyId"]),
        Index(value = ["name"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = GeoCommune::class,
            parentColumns = ["id"],
            childColumns = ["communeId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = GeoFokontany::class,
            parentColumns = ["id"],
            childColumns = ["fokontanyId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class GeoQuartier(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val communeId: Long,
    val fokontanyId: Long? = null,
    val fokontanyName: String = "",
    val name: String,
    val source: String = "SEED",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "geo_sync_metadata")
data class GeoSyncMetadata(
    @PrimaryKey
    val id: Int = 1,
    val lastSyncAt: Long = 0L,
    val source: String = "Référentiel local MadaImmo",
    val apiBaseUrl: String = "https://localization.digital.gov.mg",
    val statusMessage: String = "Prêt",
    val regionsCount: Int = 0,
    val districtsCount: Int = 0,
    val communesCount: Int = 0,
    val fokontanyCount: Int = 0,
    val quartiersCount: Int = 0
)

/**
 * Vue plate relationnelle combinant Région -> District -> Commune -> Fokontany -> Quartier.
 */
data class GeoFlatLocationRow(
    val regionId: Long,
    val regionName: String,
    val province: String,
    val districtId: Long,
    val districtName: String,
    val communeId: Long,
    val communeName: String,
    val communeType: String,
    val latitude: Double,
    val longitude: Double,
    val fokontanyId: Long?,
    val fokontanyName: String,
    val quartierId: Long?,
    val quartierName: String
)

data class GeoCoverageStats(
    val regionsCount: Int = 0,
    val districtsCount: Int = 0,
    val communesCount: Int = 0,
    val fokontanyCount: Int = 0,
    val quartiersCount: Int = 0,
    val coveredProvincesCount: Int = 0,
    val regionsWithoutDistricts: List<String> = emptyList(),
    val districtsWithoutCommunes: List<String> = emptyList(),
    val lastSyncAt: Long = 0L,
    val source: String = "",
    val statusMessage: String = ""
)
