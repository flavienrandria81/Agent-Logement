package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentVerification
import com.example.data.model.DocumentVerificationHistory
import com.example.data.model.DocumentVerificationStatus
import com.example.data.model.PropertyDocument
import com.example.data.model.PropertyLegalProfile
import com.example.data.model.PropertyLegalRequirement
import kotlinx.coroutines.flow.Flow

@Dao
interface LegalDocumentDao {

    // Document Categories
    @Query("SELECT * FROM document_categories ORDER BY displayOrder ASC")
    fun getAllCategories(): Flow<List<DocumentCategory>>

    @Query("SELECT * FROM document_categories ORDER BY displayOrder ASC")
    suspend fun getAllCategoriesSync(): List<DocumentCategory>

    @Query("SELECT * FROM document_categories WHERE code = :code LIMIT 1")
    suspend fun getCategoryByCode(code: String): DocumentCategory?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategoriesIgnore(categories: List<DocumentCategory>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<DocumentCategory>)

    // Property Legal Profiles
    @Query("SELECT * FROM property_legal_profiles")
    fun getAllLegalProfiles(): Flow<List<PropertyLegalProfile>>

    @Query("SELECT * FROM property_legal_profiles WHERE propertyId = :propertyId LIMIT 1")
    suspend fun getLegalProfileForPropertySync(propertyId: Long): PropertyLegalProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLegalProfile(profile: PropertyLegalProfile)

    // Property Legal Requirements (applicability per property & category)
    @Query("SELECT * FROM property_legal_configs")
    fun getAllRequirements(): Flow<List<PropertyLegalRequirement>>

    @Query("SELECT * FROM property_legal_configs WHERE propertyId = :propertyId")
    fun getRequirementsForProperty(propertyId: Long): Flow<List<PropertyLegalRequirement>>

    @Query("SELECT * FROM property_legal_configs WHERE propertyId = :propertyId")
    suspend fun getRequirementsForPropertySync(propertyId: Long): List<PropertyLegalRequirement>

    @Query("SELECT * FROM property_legal_configs WHERE propertyId = :propertyId AND categoryCode = :categoryCode LIMIT 1")
    suspend fun getRequirementSync(propertyId: Long, categoryCode: String): PropertyLegalRequirement?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRequirement(requirement: PropertyLegalRequirement): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRequirements(requirements: List<PropertyLegalRequirement>)

    // Property Documents
    @Query("SELECT * FROM property_documents WHERE isActive = 1 ORDER BY updatedAt DESC")
    fun getAllActiveDocuments(): Flow<List<PropertyDocument>>

    @Query("SELECT * FROM property_documents WHERE isActive = 1 ORDER BY updatedAt DESC")
    suspend fun getAllActiveDocumentsSync(): List<PropertyDocument>

    @Query("SELECT * FROM property_documents WHERE propertyId = :propertyId AND isActive = 1 ORDER BY updatedAt DESC")
    fun getActiveDocumentsForProperty(propertyId: Long): Flow<List<PropertyDocument>>

    @Query("SELECT * FROM property_documents WHERE propertyId = :propertyId AND isActive = 1 ORDER BY updatedAt DESC")
    suspend fun getActiveDocumentsForPropertySync(propertyId: Long): List<PropertyDocument>

    @Query("SELECT * FROM property_documents WHERE propertyId = :propertyId AND categoryCode = :categoryCode AND isActive = 1 LIMIT 1")
    suspend fun getActiveDocumentForCategorySync(propertyId: Long, categoryCode: String): PropertyDocument?

    @Query("SELECT MAX(version) FROM property_documents WHERE propertyId = :propertyId AND categoryCode = :categoryCode")
    suspend fun getMaxVersionForCategorySync(propertyId: Long, categoryCode: String): Int?

    @Query("SELECT * FROM property_documents WHERE id = :documentId LIMIT 1")
    suspend fun getDocumentByIdSync(documentId: Long): PropertyDocument?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: PropertyDocument): Long

    @Query("UPDATE property_documents SET isActive = 0, updatedAt = :updatedAt WHERE propertyId = :propertyId AND categoryCode = :categoryCode AND isActive = 1")
    suspend fun deactivateActiveDocumentsForCategory(propertyId: Long, categoryCode: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE property_documents SET isActive = 0, updatedAt = :updatedAt WHERE id = :documentId")
    suspend fun deactivateDocumentById(documentId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM property_documents WHERE id = :documentId")
    suspend fun deleteDocumentById(documentId: Long)

    // Document Verifications
    @Query("SELECT * FROM document_verifications ORDER BY updatedAt DESC")
    fun getAllVerifications(): Flow<List<DocumentVerification>>

    @Query("SELECT * FROM document_verifications ORDER BY updatedAt DESC")
    suspend fun getAllVerificationsSync(): List<DocumentVerification>

    @Query("SELECT * FROM document_verifications WHERE propertyId = :propertyId")
    fun getVerificationsForProperty(propertyId: Long): Flow<List<DocumentVerification>>

    @Query("SELECT * FROM document_verifications WHERE propertyId = :propertyId")
    suspend fun getVerificationsForPropertySync(propertyId: Long): List<DocumentVerification>

    @Query("SELECT * FROM document_verifications WHERE propertyId = :propertyId AND categoryCode = :categoryCode LIMIT 1")
    suspend fun getVerificationSync(propertyId: Long, categoryCode: String): DocumentVerification?

    @Query("SELECT * FROM document_verifications WHERE documentId = :documentId LIMIT 1")
    suspend fun getVerificationByDocumentIdSync(documentId: Long): DocumentVerification?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVerification(verification: DocumentVerification): Long

    @Query("UPDATE document_verifications SET status = :status, updatedAt = :updatedAt WHERE id = :verificationId")
    suspend fun updateVerificationStatus(
        verificationId: Long,
        status: DocumentVerificationStatus,
        updatedAt: Long = System.currentTimeMillis()
    )

    // History
    @Query("SELECT * FROM document_verification_history WHERE propertyId = :propertyId ORDER BY timestamp DESC")
    fun getHistoryForProperty(propertyId: Long): Flow<List<DocumentVerificationHistory>>

    @Query("SELECT * FROM document_verification_history WHERE propertyId = :propertyId ORDER BY timestamp DESC")
    suspend fun getHistoryForPropertySync(propertyId: Long): List<DocumentVerificationHistory>

    @Query("SELECT * FROM document_verification_history ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentHistory(limit: Int = 100): Flow<List<DocumentVerificationHistory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: DocumentVerificationHistory): Long
}
