package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "property_alerts",
    indices = [Index(value = ["userId"])],
    foreignKeys = [
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PropertyAlert(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val userId: Long,
    val title: String,
    val query: String = "",
    val city: String = "",
    val propertyType: PropertyType? = null,
    val transactionType: TransactionType? = null,
    val maxPrice: Double? = null,
    val minArea: Double? = null,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    val formattedMaxPrice: String?
        get() = maxPrice?.let { com.example.util.CurrencyFormatter.formatAriary(it) }

    fun matches(property: Property): Boolean {
        if (!isActive) return false
        if (city.isNotBlank() && !property.city.equals(city, ignoreCase = true)) return false
        if (propertyType != null && property.propertyType != propertyType) return false
        if (transactionType != null && property.transactionType != transactionType) return false
        if (maxPrice != null && property.price > maxPrice) return false
        if (minArea != null && property.area < minArea) return false
        if (query.isNotBlank()) {
            val q = query.lowercase().trim()
            val inTitle = property.title.lowercase().contains(q)
            val inDesc = property.description.lowercase().contains(q)
            val inDistrict = property.district.lowercase().contains(q)
            val inAddress = property.address.lowercase().contains(q)
            if (!inTitle && !inDesc && !inDistrict && !inAddress) return false
        }
        return true
    }
}
