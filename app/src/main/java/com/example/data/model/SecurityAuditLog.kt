package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entité représentant un événement dans le journal d'audit de sécurité de MadaImmo.
 * Enregistre les accès administratifs, les tentatives d'accès non autorisées (401, 403),
 * les tentatives d'élévation de privilèges et les opérations sensibles.
 */
@Entity(tableName = "security_audit_logs")
data class SecurityAuditLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val userId: Long? = null,
    val userEmail: String? = null,
    val userRole: String? = null,
    val action: String, // ex: "ACCESS_DENIED_ADMIN_PAGE", "UNAUTHORIZED_CRUD_ATTEMPT", "ROLE_ESCALATION_ATTEMPT", "ADMIN_LOGIN_SUCCESS", "INVALID_TOKEN"
    val resource: String, // ex: "/admin/dashboard", "/api/admin/users/approve", "/api/auth/register"
    val statusCode: Int = 403, // 401 (Unauthorized), 403 (Forbidden), 200 (Success)
    val details: String, // Description sécurisée sans mot de passe ni jeton
    val isThreat: Boolean = true
) {
    val formattedTime: String
        get() {
            val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.FRANCE)
            return sdf.format(java.util.Date(timestamp))
        }
}
