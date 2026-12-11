package com.madaimmo.backend.db.tables

import org.jetbrains.exposed.dao.id.LongIdTable
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone

object AgenciesTable : LongIdTable("agencies") {
    val name = varchar("name", 200)
    val logoUrl = text("logo_url").default("")
    val address = text("address").default("")
    val phone = varchar("phone", 40).default("")
    val email = varchar("email", 180).default("")
    val website = varchar("website", 255).default("")
    val isActive = bool("is_active").default(true)
    val deletedAt = timestampWithTimeZone("deleted_at").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}

object UsersTable : LongIdTable("users") {
    val firstName = varchar("first_name", 120)
    val lastName = varchar("last_name", 120)
    val email = varchar("email", 180).uniqueIndex("uq_users_email")
    val phone = varchar("phone", 40).default("")
    val passwordHash = text("password_hash")
    val role = varchar("role", 20).default("USER")
    val accountStatus = varchar("account_status", 30).default("ACTIVE")
    val photoUrl = text("photo_url").default("")
    val bio = text("bio").default("")
    val emailVerified = bool("email_verified").default(false)
    val isSuspended = bool("is_suspended").default(false)
    val agencyId = reference("agency_id", AgenciesTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val idCardNumber = varchar("id_card_number", 80).default("")
    val professionalLicense = varchar("professional_license", 120).default("")
    val verificationDocumentUrl = text("verification_document_url").default("")
    val verificationNotes = text("verification_notes").default("")
    val verificationStatus = varchar("verification_status", 30).default("NON_SOUMIS")
    val clientMutationUuid = uuid("client_mutation_uuid").uniqueIndex("uq_users_mutation_uuid").nullable()
    val deletedAt = timestampWithTimeZone("deleted_at").nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}

object IdentityDocumentsTable : LongIdTable("identity_documents") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val userRole = varchar("user_role", 20)
    val documentType = varchar("document_type", 30).default("CIN")
    val documentNumber = varchar("document_number", 120)
    val professionalReference = varchar("professional_reference", 160).default("")
    val originalFileName = varchar("original_file_name", 255)
    val storedFilePath = text("stored_file_path")
    val mimeType = varchar("mime_type", 120)
    val fileSizeBytes = long("file_size_bytes")
    val sha256Checksum = varchar("sha256_checksum", 64)
    val status = varchar("status", 20).default("PENDING")
    val reviewNotes = text("review_notes").default("")
    val reviewedByAdminId = reference("reviewed_by_admin_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val reviewedAt = timestampWithTimeZone("reviewed_at").nullable()
    val submittedAt = timestampWithTimeZone("submitted_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}

object IdentityReviewLogsTable : LongIdTable("identity_review_logs") {
    val documentId = reference("document_id", IdentityDocumentsTable, onDelete = ReferenceOption.RESTRICT)
    val targetUserId = reference("target_user_id", UsersTable, onDelete = ReferenceOption.RESTRICT)
    val actorUserId = reference("actor_user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val actorRole = varchar("actor_role", 20)
    val action = varchar("action", 64)
    val previousStatus = varchar("previous_status", 30)
    val newStatus = varchar("new_status", 30)
    val notes = text("notes").default("")
    val timestamp = timestampWithTimeZone("timestamp")
}

object SecurityAuditLogsTable : LongIdTable("security_audit_logs") {
    val timestamp = timestampWithTimeZone("timestamp")
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val userEmail = varchar("user_email", 180).nullable()
    val userRole = varchar("user_role", 20).nullable()
    val action = varchar("action", 100)
    val resource = varchar("resource", 255)
    val statusCode = integer("status_code").default(403)
    val details = text("details")
    val isThreat = bool("is_threat").default(true)
    val ipAddress = varchar("ip_address", 64).nullable()
    val userAgent = text("user_agent").nullable()
}

object RefreshTokensTable : LongIdTable("refresh_tokens") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val tokenHash = varchar("token_hash", 128).uniqueIndex("uq_refresh_tokens_hash")
    val expiresAt = timestampWithTimeZone("expires_at")
    val revokedAt = timestampWithTimeZone("revoked_at").nullable()
    val replacedByTokenId = reference("replaced_by_token_id", RefreshTokensTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val userAgent = text("user_agent").default("")
    val ipAddress = varchar("ip_address", 64).nullable()
    val createdAt = timestampWithTimeZone("created_at")
}

object PasswordResetTokensTable : LongIdTable("password_reset_tokens") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val email = varchar("email", 180)
    val purpose = varchar("purpose", 32).default("PASSWORD_RESET")
    val codeHash = varchar("code_hash", 128)
    val expiresAt = timestampWithTimeZone("expires_at")
    val usedAt = timestampWithTimeZone("used_at").nullable()
    val createdAt = timestampWithTimeZone("created_at")
}

object UserFcmTokensTable : LongIdTable("user_fcm_tokens") {
    val userId = reference("user_id", UsersTable, onDelete = ReferenceOption.CASCADE)
    val fcmToken = text("fcm_token").uniqueIndex("uq_user_fcm_tokens_token")
    val deviceId = varchar("device_id", 120).default("")
    val platform = varchar("platform", 20).default("ANDROID")
    val isActive = bool("is_active").default(true)
    val lastSeenAt = timestampWithTimeZone("last_seen_at")
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
}

