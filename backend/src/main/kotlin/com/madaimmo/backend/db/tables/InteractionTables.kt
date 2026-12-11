package com.madaimmo.backend.db.tables

import org.jetbrains.exposed.dao.id.LongIdTable
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone

object PropertyInquiriesTable : LongIdTable("property_inquiries") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val ownerId = reference("owner_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val agentId = reference("agent_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val inquiryType = varchar("inquiry_type", 20).default("RENTAL")
    val applicantName = varchar("applicant_name", 180)
    val applicantEmail = varchar("applicant_email", 180)
    val applicantPhone = varchar("applicant_phone", 40).default("")
    val message = text("message").default("")
    val proposedPrice = decimal("proposed_price", 18, 2).nullable()
    val monthlyIncome = decimal("monthly_income", 18, 2).nullable()
    val guarantorAvailable = bool("guarantor_available").default(false)
    val status = varchar("status", 20).default("PENDING")
    val processedByUserId = reference("processed_by_user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val rejectionReason = text("rejection_reason").nullable()
    val clientMutationUuid = uuid("client_mutation_uuid").uniqueIndex("uq_inquiries_mutation_uuid").nullable()
    val deletedAt = timestampWithTimeZone("deleted_at").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}

object VisitRequestsTable : LongIdTable("visit_requests") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val ownerId = reference("owner_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val agentId = reference("agent_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val requestedDate = date("requested_date")
    val requestedTime = varchar("requested_time", 16)
    val message = text("message").default("")
    val status = varchar("status", 20).default("PENDING")
    val completedNotes = text("completed_notes").default("")
    val cancellationReason = text("cancellation_reason").default("")
    val rescheduledFromVisitId = reference("rescheduled_from_visit_id", VisitRequestsTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val completedAt = timestampWithTimeZone("completed_at").nullable()
    val clientMutationUuid = uuid("client_mutation_uuid").uniqueIndex("uq_visits_mutation_uuid").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}

object ConversationsTable : LongIdTable("conversations") {
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
    val archivedAt = timestampWithTimeZone("archived_at").nullable()
}

object ConversationParticipantsTable : Table("conversation_participants") {
    val conversationId = reference("conversation_id", ConversationsTable, onDelete = ReferenceOption.CASCADE)
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val joinedAt = timestampWithTimeZone("joined_at")

    override val primaryKey = PrimaryKey(conversationId, userId)
}

object MessagesTable : LongIdTable("messages") {
    val conversationId = reference("conversation_id", ConversationsTable, onDelete = ReferenceOption.CASCADE)
    val senderId = reference("sender_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val content = text("content")
    val isRead = bool("is_read").default(false)
    val isEdited = bool("is_edited").default(false)
    val clientMutationUuid = uuid("client_mutation_uuid").uniqueIndex("uq_messages_mutation_uuid").nullable()
    val deletedAt = timestampWithTimeZone("deleted_at").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}

object NotificationsTable : LongIdTable("notifications") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val title = varchar("title", 255)
    val message = text("message")
    val type = varchar("type", 40).default("SYSTEM")
    val isRead = bool("is_read").default(false)
    val relatedEntityType = varchar("related_entity_type", 40).nullable()
    val relatedEntityId = long("related_entity_id").nullable()
    val createdAt = timestampWithTimeZone("created_at")
}

object NotificationDeliveryLogsTable : LongIdTable("notification_delivery_logs") {
    val notificationId = reference("notification_id", NotificationsTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val channel = varchar("channel", 20)
    val eventType = varchar("event_type", 80)
    val recipientMasked = varchar("recipient_masked", 180).default("")
    val status = varchar("status", 30)
    val providerMessageId = varchar("provider_message_id", 160).nullable()
    val errorSummary = text("error_summary").default("")
    val createdAt = timestampWithTimeZone("created_at")
}

object FavoritesTable : Table("favorites") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.CASCADE)
    val createdAt = timestampWithTimeZone("created_at")

    override val primaryKey = PrimaryKey(userId, propertyId)
}

object PropertyAlertsTable : LongIdTable("property_alerts") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val title = varchar("title", 180)
    val query = varchar("query", 255).default("")
    val city = varchar("city", 120).default("")
    val propertyType = varchar("property_type", 30).nullable()
    val transactionType = varchar("transaction_type", 20).nullable()
    val maxPrice = decimal("max_price", 18, 2).nullable()
    val minArea = decimal("min_area", 12, 2).nullable()
    val isActive = bool("is_active").default(true)
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}

object PropertyViewsTable : LongIdTable("property_views") {
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.CASCADE)
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val viewedAt = timestampWithTimeZone("viewed_at")
}

object ReportsTable : LongIdTable("reports") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val reason = varchar("reason", 160)
    val description = text("description").default("")
    val status = varchar("status", 20).default("PENDING")
    val resolvedBy = reference("resolved_by", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val resolvedAt = timestampWithTimeZone("resolved_at").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}
