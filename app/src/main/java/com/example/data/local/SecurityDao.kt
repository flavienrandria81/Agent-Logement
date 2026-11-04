package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.SecurityAuditLog
import kotlinx.coroutines.flow.Flow

@Dao
interface SecurityDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: SecurityAuditLog): Long

    @Query("SELECT * FROM security_audit_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<SecurityAuditLog>>

    @Query("SELECT * FROM security_audit_logs WHERE isThreat = 1 ORDER BY timestamp DESC")
    fun getThreatLogs(): Flow<List<SecurityAuditLog>>

    @Query("SELECT COUNT(*) FROM security_audit_logs WHERE isThreat = 1")
    fun getThreatCount(): Flow<Int>

    @Query("SELECT * FROM security_audit_logs ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentLogsSync(limit: Int = 100): List<SecurityAuditLog>

    @Query("DELETE FROM security_audit_logs")
    suspend fun clearAllLogs()
}
