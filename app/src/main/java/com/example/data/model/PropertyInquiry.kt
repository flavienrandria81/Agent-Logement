package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.text.NumberFormat
import java.util.Locale

enum class InquiryType(val label: String) {
    RENTAL("Location"),
    PURCHASE("Achat"),
    INFORMATION("Renseignement")
}

enum class InquiryStatus(val label: String) {
    PENDING("En attente"),
    ACCEPTED("Acceptée"),
    REJECTED("Refusée"),
    ARCHIVED("Archivée")
}

@Entity(
    tableName = "property_inquiries",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["propertyId"]),
        Index(value = ["status"]),
        Index(value = ["inquiryType"]),
        Index(value = ["serverId"]),
        Index(value = ["syncStatus"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Property::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PropertyInquiry(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val userId: Long,
    val propertyId: Long,
    val inquiryType: InquiryType = InquiryType.RENTAL,
    val applicantName: String,
    val applicantEmail: String,
    val applicantPhone: String = "",
    val message: String = "",
    val proposedPrice: Double? = null,
    val monthlyIncome: Double? = null,
    val guarantorAvailable: Boolean = false,
    val status: InquiryStatus = InquiryStatus.PENDING,
    val processedByUserId: Long? = null,
    val rejectionReason: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val serverId: Long? = null,
    val syncStatus: String = "LOCAL_ONLY",
    val lastSyncedAt: Long? = null,
    val clientMutationUuid: String? = null
) {
    val formattedProposedPrice: String?
        get() = proposedPrice?.let {
            com.example.util.CurrencyFormatter.formatAriary(it)
        }

    val formattedMonthlyIncome: String?
        get() = monthlyIncome?.let {
            com.example.util.CurrencyFormatter.formatRent(it)
        }
}

data class PropertyInquiryWithDetails(
    val inquiry: PropertyInquiry,
    val property: Property,
    val applicant: User,
    val propertyImageUrl: String = ""
)
