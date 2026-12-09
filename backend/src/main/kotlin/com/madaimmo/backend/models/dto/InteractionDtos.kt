package com.madaimmo.backend.models.dto

import kotlinx.serialization.Serializable

@Serializable
data class InquiryDto(
    val id: Long,
    val userId: Long,
    val propertyId: Long,
    val ownerId: Long,
    val agentId: Long? = null,
    val inquiryType: String,
    val applicantName: String,
    val applicantEmail: String,
    val applicantPhone: String = "",
    val message: String = "",
    val proposedPrice: Double? = null,
    val monthlyIncome: Double? = null,
    val guarantorAvailable: Boolean = false,
    val status: String,
    val processedByUserId: Long? = null,
    val rejectionReason: String? = null,
    val propertyTitle: String? = null,
    val clientMutationUuid: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class CreateInquiryRequestDto(
    val propertyId: Long,
    val inquiryType: String = "RENTAL",
    val applicantPhone: String = "",
    val message: String = "",
    val proposedPrice: Double? = null,
    val monthlyIncome: Double? = null,
    val guarantorAvailable: Boolean = false,
    val clientMutationUuid: String? = null
)

@Serializable
data class UpdateInquiryStatusRequestDto(
    val status: String,
    val rejectionReason: String? = null
)

@Serializable
data class VisitDto(
    val id: Long,
    val userId: Long,
    val propertyId: Long,
    val ownerId: Long,
    val agentId: Long? = null,
    val requestedDate: String,
    val requestedTime: String,
    val message: String = "",
    val status: String,
    val completedNotes: String = "",
    val cancellationReason: String = "",
    val rescheduledFromVisitId: Long? = null,
    val completedAtMillis: Long? = null,
    val clientMutationUuid: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class CreateVisitRequestDto(
    val propertyId: Long,
    val requestedDate: String,
    val requestedTime: String,
    val message: String = "",
    val clientMutationUuid: String? = null
)

@Serializable
data class UpdateVisitStatusRequestDto(
    val status: String,
    val reason: String = "",
    val completedNotes: String = ""
)

@Serializable
data class RescheduleVisitRequestDto(
    val requestedDate: String,
    val requestedTime: String,
    val reason: String = ""
)

@Serializable
data class ConversationDto(
    val id: Long,
    val propertyId: Long,
    val propertyTitle: String = "",
    val participantIds: List<Long>,
    val lastMessage: String? = null,
    val unreadCount: Int = 0,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class StartConversationRequestDto(
    val propertyId: Long,
    val recipientId: Long
)

@Serializable
data class MessageDto(
    val id: Long,
    val conversationId: Long,
    val senderId: Long,
    val senderName: String = "",
    val content: String,
    val isRead: Boolean = false,
    val isEdited: Boolean = false,
    val clientMutationUuid: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Serializable
data class SendMessageRequestDto(
    val content: String,
    val clientMutationUuid: String? = null
)

@Serializable
data class EditMessageRequestDto(
    val content: String
)

@Serializable
data class NotificationDto(
    val id: Long,
    val userId: Long,
    val title: String,
    val message: String,
    val type: String,
    val isRead: Boolean,
    val relatedEntityType: String? = null,
    val relatedEntityId: Long? = null,
    val createdAtMillis: Long
)

@Serializable
data class FavoriteDto(
    val userId: Long,
    val propertyId: Long,
    val createdAtMillis: Long
)

@Serializable
data class PropertyAlertDto(
    val id: Long,
    val userId: Long,
    val title: String,
    val query: String = "",
    val city: String = "",
    val propertyType: String? = null,
    val transactionType: String? = null,
    val maxPrice: Double? = null,
    val minArea: Double? = null,
    val isActive: Boolean = true,
    val createdAtMillis: Long
)

@Serializable
data class SaveAlertRequestDto(
    val title: String,
    val query: String = "",
    val city: String = "",
    val propertyType: String? = null,
    val transactionType: String? = null,
    val maxPrice: Double? = null,
    val minArea: Double? = null
)

@Serializable
data class ReportDto(
    val id: Long,
    val userId: Long,
    val propertyId: Long,
    val reason: String,
    val description: String = "",
    val status: String,
    val resolvedBy: Long? = null,
    val resolvedAtMillis: Long? = null,
    val createdAtMillis: Long
)

@Serializable
data class CreateReportRequestDto(
    val propertyId: Long,
    val reason: String,
    val description: String = ""
)

@Serializable
data class ResolveReportRequestDto(
    val status: String
)
