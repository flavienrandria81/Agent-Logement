package com.madaimmo.backend.db.tables

import java.math.BigDecimal
import org.jetbrains.exposed.dao.id.LongIdTable
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone

object PropertiesTable : LongIdTable("properties") {
    val ownerId = reference("owner_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val managedByAgentId = reference("managed_by_agent_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val title = varchar("title", 255)
    val description = text("description")
    val price = decimal("price", 18, 2)
    val currency = varchar("currency", 8).default("Ar")
    val propertyType = varchar("property_type", 30).default("APARTMENT")
    val transactionType = varchar("transaction_type", 20).default("RENT")
    val status = varchar("status", 30).default("DRAFT")
    val address = text("address").default("")
    val city = varchar("city", 120).default("")
    val district = varchar("district", 120).default("")
    val region = varchar("region", 120).default("")
    val adminDistrict = varchar("admin_district", 120).default("")
    val commune = varchar("commune", 120).default("")
    val fokontany = varchar("fokontany", 120).default("")
    val quartier = varchar("quartier", 120).default("")
    val communeGeoId = reference("commune_geo_id", GeoCommunesTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val latitude = double("latitude").nullable()
    val longitude = double("longitude").nullable()
    val area = decimal("area", 12, 2).default(BigDecimal.ZERO)
    val bedrooms = integer("bedrooms").default(0)
    val bathrooms = integer("bathrooms").default(0)
    val rooms = integer("rooms").default(0)
    val floor = integer("floor").default(0)
    val parking = bool("parking").default(false)
    val viewCount = integer("view_count").default(0)
    val rejectionReason = text("rejection_reason").nullable()
    val archivedAt = timestampWithTimeZone("archived_at").nullable()
    val transactionDate = timestampWithTimeZone("transaction_date").nullable()
    val finalPrice = decimal("final_price", 18, 2).nullable()
    val archivedReason = text("archived_reason").nullable()
    val finalizedTransactionType = varchar("finalized_transaction_type", 20).nullable()
    val clientMutationUuid = uuid("client_mutation_uuid").uniqueIndex("uq_properties_mutation_uuid").nullable()
    val deletedAt = timestampWithTimeZone("deleted_at").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}

object PropertyImagesTable : LongIdTable("property_images") {
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.CASCADE)
    val imageUrl = text("image_url")
    val storageKey = text("storage_key").nullable()
    val isPrimary = bool("is_primary").default(false)
    val displayOrder = integer("display_order").default(0)
    val createdAt = timestampWithTimeZone("created_at")
}

object PropertyChangeLogsTable : LongIdTable("property_change_logs") {
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val actorUserId = reference("actor_user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val propertyTitle = varchar("property_title", 255)
    val authorName = varchar("author_name", 180)
    val authorRole = varchar("author_role", 20)
    val actionType = varchar("action_type", 64)
    val description = text("description")
    val oldValue = text("old_value").default("")
    val newValue = text("new_value").default("")
    val timestamp = timestampWithTimeZone("timestamp")
}
