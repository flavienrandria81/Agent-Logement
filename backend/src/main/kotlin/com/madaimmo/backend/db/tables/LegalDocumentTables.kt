package com.madaimmo.backend.db.tables

import org.jetbrains.exposed.dao.id.LongIdTable
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone

object DocumentCategoriesTable : LongIdTable("document_categories") {
    val code = varchar("code", 64).uniqueIndex("uq_document_categories_code")
    val label = varchar("label", 160)
    val description = text("description")
    val applicablePropertyTypesCsv = text("applicable_property_types_csv")
    val defaultRequired = bool("default_required").default(false)
    val requiresExpirationDate = bool("requires_expiration_date").default(false)
    val displayOrder = integer("display_order").default(0)
}

object PropertyLegalProfilesTable : Table("property_legal_profiles") {
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val tenureRegime = varchar("tenure_regime", 40).default("TITRE_FONCIER")
    val isCoOwnership = bool("is_co_ownership").default(false)
    val isExistingConstruction = bool("is_existing_construction").default(true)
    val updatedByUserId = reference("updated_by_user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val updatedAt = timestampWithTimeZone("updated_at")

    override val primaryKey = PrimaryKey(propertyId)
}

object PropertyLegalConfigsTable : LongIdTable("property_legal_configs") {
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val categoryCode = reference("category_code", DocumentCategoriesTable.code, onDelete = ReferenceOption.RESTRICT)
    val isApplicable = bool("is_applicable").default(true)
    val isRequired = bool("is_required").default(false)
    val requestedByAdmin = bool("requested_by_admin").default(false)
    val adminRequestNote = text("admin_request_note").nullable()
    val updatedAt = timestampWithTimeZone("updated_at")

    init {
        uniqueIndex("uq_legal_configs_property_category", propertyId, categoryCode)
    }
}

object PropertyDocumentsTable : LongIdTable("property_documents") {
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val categoryCode = reference("category_code", DocumentCategoriesTable.code, onDelete = ReferenceOption.RESTRICT)
    val uploadedByUserId = reference("uploaded_by_user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val title = varchar("title", 200)
    val description = text("description").default("")
    val fileName = varchar("file_name", 255)
    val mimeType = varchar("mime_type", 120)
    val fileSizeBytes = long("file_size_bytes")
    val sha256Checksum = varchar("sha256_checksum", 64)
    val privateStoragePath = text("private_storage_path")
    val issuedAt = timestampWithTimeZone("issued_at")
    val expiresAt = timestampWithTimeZone("expires_at").nullable()
    val version = integer("version").default(1)
    val isActive = bool("is_active").default(true)
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}

object DocumentVerificationsTable : LongIdTable("document_verifications") {
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val documentId = reference("document_id", PropertyDocumentsTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val categoryCode = reference("category_code", DocumentCategoriesTable.code, onDelete = ReferenceOption.RESTRICT)
    val status = varchar("status", 20).default("MISSING")
    val reviewedByAdminId = reference("reviewed_by_admin_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val rejectionReason = text("rejection_reason").nullable()
    val requestedAdditionalInfo = text("requested_additional_info").nullable()
    val verifiedAt = timestampWithTimeZone("verified_at").nullable()
    val updatedAt = timestampWithTimeZone("updated_at")

    init {
        uniqueIndex("uq_doc_verifications_property_category", propertyId, categoryCode)
    }
}

object DocumentVerificationHistoryTable : LongIdTable("document_verification_history") {
    val propertyId = reference("property_id", PropertiesTable, onDelete = ReferenceOption.RESTRICT)
    val documentId = reference("document_id", PropertyDocumentsTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val categoryCode = varchar("category_code", 64)
    val actorUserId = reference("actor_user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val actorName = varchar("actor_name", 180).default("")
    val actorRole = varchar("actor_role", 20).default("")
    val action = varchar("action", 64)
    val previousStatus = varchar("previous_status", 20).nullable()
    val newStatus = varchar("new_status", 20).nullable()
    val comment = text("comment").default("")
    val timestamp = timestampWithTimeZone("timestamp")
}
