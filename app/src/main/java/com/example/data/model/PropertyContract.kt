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
        Index(value = ["status"]),
        Index(value = ["serverId"])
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
    val contractReference: String,
    val propertyId: Long,
    val ownerId: Long,
    val clientUserId: Long? = null,
    val agentId: Long? = null,
    val clientName: String,
    val clientEmail: String,
    val clientPhone: String = "",
    val contractType: TransactionType = TransactionType.RENT,
    val amount: Double,
    val depositAmount: Double = 0.0,
    val commissionRate: Double = 0.0,
    val startDate: String,
    val endDate: String = "",
    val specialTerms: String = "",
    val status: ContractStatus = ContractStatus.ACTIVE,
    val clientConfirmedAt: Long? = null,
    val completedAt: Long? = null,
    val cancellationReason: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val serverId: Long? = null,
    val syncStatus: String = "LOCAL_ONLY",
    val lastSyncedAt: Long? = null,
    val clientMutationUuid: String? = null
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
