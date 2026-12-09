package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AccountStatus
import com.example.data.model.Agency
import com.example.data.model.User
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun getUserById(id: Long): Flow<User?>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserByIdSync(id: Long): User?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): User?

    @Query("SELECT * FROM users WHERE id = :id AND role = 'ADMIN' LIMIT 1")
    suspend fun getAdminUserByIdSync(id: Long): User?

    @Query("SELECT * FROM users WHERE email = :email AND role = 'ADMIN' LIMIT 1")
    suspend fun getAdminUserByEmailSync(email: String): User?

    @Query("SELECT EXISTS(SELECT 1 FROM users WHERE id = :id AND role = 'ADMIN' AND isSuspended = 0)")
    suspend fun isUserActiveAdmin(id: Long): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM users WHERE id = :id AND role = 'ADMIN' AND isSuspended = 0)")
    fun observeIsUserActiveAdmin(id: Long): Flow<Boolean>

    @Query("SELECT * FROM users ORDER BY id ASC")
    fun getAllUsers(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE accountStatus = 'PENDING_APPROVAL' ORDER BY createdAt DESC")
    fun getPendingApprovalUsers(): Flow<List<User>>

    @Query("UPDATE users SET accountStatus = :status WHERE id = :userId")
    suspend fun updateUserStatus(userId: Long, status: AccountStatus)

    @Query("UPDATE users SET idCardNumber = :idCard, professionalLicense = :license, verificationDocumentUrl = :docUrl, verificationStatus = :status WHERE id = :userId")
    suspend fun submitVerificationDocuments(userId: Long, idCard: String, license: String, docUrl: String, status: String)

    @Query("UPDATE users SET accountStatus = :status, verificationStatus = :verifStatus, verificationNotes = :notes WHERE id = :userId")
    suspend fun reviewUserVerification(userId: Long, status: AccountStatus, verifStatus: String, notes: String)

    @Query("UPDATE users SET firstName = :firstName, lastName = :lastName, phone = :phone, bio = :bio WHERE id = :userId")
    suspend fun updateUserProfile(userId: Long, firstName: String, lastName: String, phone: String, bio: String)

    @Query("UPDATE users SET photoUrl = :photoUrl WHERE id = :userId")
    suspend fun updateUserPhoto(userId: Long, photoUrl: String)

    @Query("UPDATE users SET passwordHash = :passwordHash WHERE id = :userId")
    suspend fun updateUserPassword(userId: Long, passwordHash: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsers(users: List<User>)

    @Update
    suspend fun updateUser(user: User)

    @Query("DELETE FROM users WHERE id = :id")
    suspend fun deleteUserById(id: Long)

    @Query("SELECT * FROM agencies WHERE id = :id LIMIT 1")
    fun getAgencyById(id: Long): Flow<Agency?>

    @Query("SELECT * FROM agencies WHERE id = :id LIMIT 1")
    suspend fun getAgencyByIdSync(id: Long): Agency?

    @Query("SELECT * FROM agencies ORDER BY name ASC")
    fun getAllAgencies(): Flow<List<Agency>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAgencies(agencies: List<Agency>)

    @Query("SELECT * FROM users WHERE role = 'OWNER' AND accountStatus = 'ACTIVE' AND isSuspended = 0 ORDER BY firstName ASC, lastName ASC")
    fun getActiveOwners(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE serverId = :serverId LIMIT 1")
    suspend fun getUserByServerIdSync(serverId: Long): User?

    @Query("UPDATE users SET serverId = :serverId, syncStatus = :syncStatus, lastSyncedAt = :lastSyncedAt WHERE id = :id")
    suspend fun updateUserSyncState(id: Long, serverId: Long?, syncStatus: String, lastSyncedAt: Long?)
}
