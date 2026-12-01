package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ContractStatus(val label: String) {
    DRAFT("Brouillon / Projet"),
    ACTIVE("Contrat en cours"),
    COMPLETED("Clôturé / Honoré"),
    CANCELLED("Résilié")
}

@Entity(
    tableName = "property_contracts",
    indices = [
        Index(value = ["propertyId"]),
        Index(value = ["ownerId"]),
        Index(value = ["clientUserId"]),
        Index(value = ["agentId"]),
        Index(value = ["status"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = Property::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["ownerId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PropertyContract(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val contractReference: String, // ex: "CTR-MDG-2026-001"
    val propertyId: Long,
    val ownerId: Long,
    val clientUserId: Long? = null,
    val agentId: Long? = null,
    val clientName: String,
    val clientEmail: String,
    val clientPhone: String = "",
    val contractType: TransactionType = TransactionType.RENT,
    val amount: Double, // Loyer mensuel ou prix total de vente en Ariary (MGA)
    val depositAmount: Double = 0.0, // Caution de garantie ou acompte notarié en Ariary (MGA)
    val commissionRate: Double = 0.0,
    val startDate: String,
    val endDate: String = "", // Échéance de bail si location
    val specialTerms: String = "",
    val status: ContractStatus = ContractStatus.ACTIVE,
    val clientConfirmedAt: Long? = null,
    val completedAt: Long? = null,
    val cancellationReason: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val formattedAmount: String
        get() = com.example.util.CurrencyFormatter.formatPrice(amount, contractType)

    val formattedDeposit: String
        get() = com.example.util.CurrencyFormatter.formatAriary(depositAmount)
}

data class PropertyContractWithDetails(
    val contract: PropertyContract,
    val property: Property,
    val owner: User
)
