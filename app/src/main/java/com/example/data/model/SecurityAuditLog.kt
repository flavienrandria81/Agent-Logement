package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "security_audit_logs")
data class SecurityAuditLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val userId: Long? = null,
    val userEmail: String? = null,
    val userRole: String? = null,
    val action: String,
    val resource: String,
    val statusCode: Int = 403,
    val details: String,
    val isThreat: Boolean = true
) {
    val formattedTime: String
        get() {
            val sdf = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.FRANCE)
            return sdf.format(java.util.Date(timestamp))
        }
}
