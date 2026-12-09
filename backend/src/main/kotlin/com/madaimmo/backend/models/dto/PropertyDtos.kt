package com.madaimmo.backend.models.dto

import kotlinx.serialization.Serializable

@Serializable
data class PropertyImageDto(
    val id: Long,
    val propertyId: Long,
    val imageUrl: String,
    val isPrimary: Boolean = false,
    val displayOrder: Int = 0
)

@Serializable
data class PropertyDto(
    val id: Long,
    val ownerId: Long,
    val ownerName: String? = null,
    val managedByAgentId: Long? = null,
    val agentName: String? = null,
    val title: String,
    val description: String,
    val price: Double,
    val currency: String = "Ar",
    val propertyType: String,
    val transactionType: String,
    val status: String,
    val address: String = "",
    val city: String = "",
    val district: String = "",
    val region: String = "",
    val adminDistrict: String = "",
    val commune: String = "",
    val fokontany: String = "",
    val quartier: String = "",
    val communeGeoId: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val area: Double = 0.0,
    val bedrooms: Int = 0,
    val bathrooms: Int = 0,
    val rooms: Int = 0,
    val floor: Int = 0,
    val parking: Boolean = false,
    val viewCount: Int = 0,
    val rejectionReason: String? = null,
    val archivedAtMillis: Long? = null,
    val transactionDateMillis: Long? = null,
    val finalPrice: Double? = null,
    val archivedReason: String? = null,
    val finalizedTransactionType: String? = null,
    val images: List<PropertyImageDto> = emptyList(),
    val clientMutationUuid: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class CreatePropertyRequestDto(
    val ownerId: Long? = null,
    val managedByAgentId: Long? = null,
    val title: String,
    val description: String,
    val price: Double,
    val currency: String = "Ar",
    val propertyType: String = "APARTMENT",
    val transactionType: String = "RENT",
    val address: String = "",
    val city: String = "",
    val district: String = "",
    val region: String = "",
    val adminDistrict: String = "",
    val commune: String = "",
    val fokontany: String = "",
    val quartier: String = "",
    val communeGeoId: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val area: Double = 0.0,
    val bedrooms: Int = 0,
    val bathrooms: Int = 0,
    val rooms: Int = 0,
    val floor: Int = 0,
    val parking: Boolean = false,
    val imageUrls: List<String> = emptyList(),
    val primaryImageIndex: Int = 0,
    val submitForValidation: Boolean = true,
    val clientMutationUuid: String? = null
)

@Serializable
data class UpdatePropertyRequestDto(
    val title: String,
    val description: String,
    val price: Double,
    val propertyType: String,
    val transactionType: String,
    val address: String = "",
    val city: String = "",
    val district: String = "",
    val region: String = "",
    val adminDistrict: String = "",
    val commune: String = "",
    val fokontany: String = "",
    val quartier: String = "",
    val communeGeoId: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val area: Double = 0.0,
    val bedrooms: Int = 0,
    val bathrooms: Int = 0,
    val rooms: Int = 0,
    val floor: Int = 0,
    val parking: Boolean = false,
    val imageUrls: List<String> = emptyList(),
    val primaryImageIndex: Int = 0,
    val submitForValidation: Boolean = false
)

@Serializable
data class ModeratePropertyRequestDto(
    val status: String,
    val rejectionReason: String? = null
)

@Serializable
data class PropertyArchiveRequestDto(
    val reason: String = ""
)

@Serializable
data class ReactivatePropertyRequestDto(
    val confirmEndOfRental: Boolean = false,
    val confirmAvailabilityChecked: Boolean = false,
    val verificationNote: String = ""
)

@Serializable
data class PropertyChangeLogDto(
    val id: Long,
    val propertyId: Long,
    val actorUserId: Long? = null,
    val propertyTitle: String,
    val authorName: String,
    val authorRole: String,
    val actionType: String,
    val description: String,
    val oldValue: String = "",
    val newValue: String = "",
    val timestampMillis: Long
)

@Serializable
data class OwnerSummaryDto(
    val id: Long,
    val fullName: String,
    val email: String,
    val phone: String = ""
)
