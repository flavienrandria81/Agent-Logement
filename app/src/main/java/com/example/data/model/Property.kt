package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.text.NumberFormat
import java.util.Locale

enum class PropertyType(val label: String) {
    APARTMENT("Appartement"),
    HOUSE("Maison"),
    VILLA("Villa"),
    STUDIO("Studio"),
    COMMERCIAL("Local commercial"),
    LAND("Terrain")
}

enum class TransactionType(val label: String) {
    RENT("Location"),
    SALE("Vente")
}

enum class PropertyStatus(val label: String) {
    DRAFT("Brouillon"),
    PENDING("En attente"),
    PUBLISHED("Publié"),
    RESERVED("Réservé"),
    REJECTED("Refusé"),
    RENTED("Loué"),
    SOLD("Vendu"),
    ARCHIVED("Archivé")
}

enum class ArchiveStatusFilter(val label: String) {
    ALL("Tous"),
    SOLD("Vendu"),
    RENTED("Loué"),
    ARCHIVED("Archivé manuellement");

    fun matches(status: PropertyStatus): Boolean = when (this) {
        ALL -> status == PropertyStatus.SOLD || status == PropertyStatus.RENTED || status == PropertyStatus.ARCHIVED
        SOLD -> status == PropertyStatus.SOLD
        RENTED -> status == PropertyStatus.RENTED
        ARCHIVED -> status == PropertyStatus.ARCHIVED
    }
}

enum class PropertyCategory(val label: String) {
    ALL("Tous"),
    HOUSES("Maisons"),
    APARTMENTS("Appartements"),
    LANDS("Terrains"),
    COMMERCIAL("Commercial");

    fun matches(type: PropertyType): Boolean = when (this) {
        ALL -> true
        HOUSES -> type == PropertyType.HOUSE || type == PropertyType.VILLA
        APARTMENTS -> type == PropertyType.APARTMENT || type == PropertyType.STUDIO
        LANDS -> type == PropertyType.LAND
        COMMERCIAL -> type == PropertyType.COMMERCIAL
    }
}

enum class AvailabilityFilter(val label: String) {
    ALL("Tous"),
    AVAILABLE("Disponibles"),
    FOR_SALE("À vendre"),
    FOR_RENT("À louer"),
    SOLD("Vendus"),
    RENTED("Loués"),
    HISTORY("Historique");

    fun matches(property: Property): Boolean = when (this) {
        ALL -> true
        AVAILABLE -> property.status == PropertyStatus.PUBLISHED
        FOR_SALE -> property.status == PropertyStatus.PUBLISHED && property.transactionType == TransactionType.SALE
        FOR_RENT -> property.status == PropertyStatus.PUBLISHED && property.transactionType == TransactionType.RENT
        SOLD -> property.status == PropertyStatus.SOLD
        RENTED -> property.status == PropertyStatus.RENTED
        HISTORY -> property.status == PropertyStatus.SOLD || property.status == PropertyStatus.RENTED
    }

    companion object {
        val publicFilters: List<AvailabilityFilter> = listOf(
            AVAILABLE,
            FOR_SALE,
            FOR_RENT
        )
    }
}

enum class LocationLevel(val label: String) {
    COMMUNE("Commune"),
    FOKONTANY("Fokontany"),
    QUARTIER("Quartier")
}

data class LocationSuggestion(
    val level: LocationLevel,
    val value: String,
    val commune: String = "",
    val fokontany: String = "",
    val quartier: String = "",
    val region: String = "",
    val district: String = "",
    val province: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val propertyCount: Int = 0
)

data class LocationHierarchyItem(
    val commune: String,
    val fokontany: String,
    val quartier: String,
    val propertyCount: Int,
    val region: String = "",
    val district: String = "",
    val province: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null
)

@Entity(
    tableName = "properties",
    indices = [
        Index(value = ["ownerId"]),
        Index(value = ["managedByAgentId"]),
        Index(value = ["city"]),
        Index(value = ["region"]),
        Index(value = ["adminDistrict"]),
        Index(value = ["commune"]),
        Index(value = ["fokontany"]),
        Index(value = ["quartier"]),
        Index(value = ["status"]),
        Index(value = ["transactionType"]),
        Index(value = ["latitude", "longitude"]),
        Index(value = ["serverId"]),
        Index(value = ["syncStatus"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["ownerId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["managedByAgentId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class Property(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val ownerId: Long,
    val managedByAgentId: Long? = null,
    val title: String,
    val description: String,
    val price: Double,
    val currency: String = "Ar",
    val propertyType: PropertyType = PropertyType.APARTMENT,
    val transactionType: TransactionType = TransactionType.RENT,
    val status: PropertyStatus = PropertyStatus.DRAFT,
    val address: String = "",
    val city: String = "",
    val district: String = "",
    val region: String = "",
    val adminDistrict: String = "",
    val commune: String = "",
    val fokontany: String = "",
    val quartier: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val area: Double = 0.0,
    val bedrooms: Int = 0,
    val bathrooms: Int = 0,
    val rooms: Int = 0,
    val floor: Int = 0,
    val parking: Boolean = false,
    val viewCount: Int = 0,
    val rejectionReason: String? = null,
    val archivedAt: Long? = null,
    val transactionDate: Long? = null,
    val finalPrice: Double? = null,
    val archivedReason: String? = null,
    val finalizedTransactionType: TransactionType? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val serverId: Long? = null,
    val syncStatus: String = "LOCAL_ONLY",
    val lastSyncedAt: Long? = null,
    val clientMutationUuid: String? = null
) {
    val hasValidCoordinates: Boolean
        get() = latitude in -26.0..-11.5 && longitude in 43.0..51.0

    val formattedPrice: String
        get() = com.example.util.CurrencyFormatter.formatPrice(price, transactionType, currency)

    val formattedFinalPrice: String?
        get() = finalPrice?.let {
            com.example.util.CurrencyFormatter.formatPrice(it, finalizedTransactionType ?: transactionType, currency)
        }

    val isArchivedLifecycle: Boolean
        get() = status == PropertyStatus.SOLD || status == PropertyStatus.RENTED || status == PropertyStatus.ARCHIVED

    val isPubliclyAvailable: Boolean
        get() = status == PropertyStatus.PUBLISHED

    val effectiveCommune: String
        get() = commune.ifBlank { city }

    val effectiveFokontany: String
        get() = fokontany.ifBlank { district }

    val effectiveQuartier: String
        get() = quartier.ifBlank { address }
}

@Entity(
    tableName = "property_images",
    indices = [Index(value = ["propertyId"])],
    foreignKeys = [
        ForeignKey(
            entity = Property::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PropertyImage(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val propertyId: Long,
    val imageUrl: String,
    val isPrimary: Boolean = false,
    val displayOrder: Int = 0
)
