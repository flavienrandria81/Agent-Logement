package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.auth.ForbiddenException
import com.example.data.auth.ServerSecurityManager
import com.example.data.legal.LegalDocumentSecurityValidator
import com.example.data.local.AppDatabase
import com.example.data.model.AccountStatus
import com.example.data.model.IdentityDocType
import com.example.data.model.IdentityDocument
import com.example.data.model.IdentityReviewLog
import com.example.data.model.IdentityVerificationStatus
import com.example.data.model.Notification
import com.example.data.model.NotificationType
import com.example.data.model.SecurityAuditLog
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class SecureIdentityDocumentContent(
    val document: IdentityDocument,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SecureIdentityDocumentContent) return false
        return document == other.document && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = document.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

/**
 * Dépôt sécurisé de vérification d'identité (KYC) pour tous les rôles (USER, OWNER, AGENT).
 * Les pièces (CIN, Passeport, Carte Pro, NIF/STAT) sont validées par signatures magiques,
 * hachées en SHA-256 et stockées uniquement dans un répertoire interne privé confiné.
 */
class IdentityVerificationRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val privateStorageRootDir: File? = null,
    private val runInTransaction: suspend (suspend () -> Any?) -> Any? = { block ->
        database.withTransaction { block() }
    }
) {
    companion object {
        const val PRIVATE_IDENTITY_DIR = "private_identity_docs"
    }

    private val userDao = database.userDao()
    private val extensionDao = database.extensionDao()
    private val interactionDao = database.interactionDao()
    private val securityDao = database.securityDao()
    private val securityManager = ServerSecurityManager.fromDatabase(database)

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T> inTx(block: suspend () -> T): T = runInTransaction { block() } as T

    private fun privateRootDir(): File {
        val dir = privateStorageRootDir ?: File(context.filesDir, PRIVATE_IDENTITY_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun resolveUserPrivateFile(userId: Long, storedFileName: String): File {
        require(userId > 0L) { "Identifiant utilisateur invalide." }
        val safeLeaf = LegalDocumentSecurityValidator.sanitizeFileName(storedFileName)
        if (safeLeaf.contains("..") || safeLeaf.startsWith('.')) {
            throw SecurityException("Nom de fichier non autorisé.")
        }
        val root = privateRootDir()
        val userDir = File(root, "user_$userId")
        val target = File(userDir, safeLeaf)
        if (!target.canonicalPath.startsWith(root.canonicalPath + File.separator)) {
            throw SecurityException("Chemin de stockage hors coffre privé interdit.")
        }
        return target
    }

    fun getDocumentsForUser(userId: Long): Flow<List<IdentityDocument>> =
        extensionDao.getIdentityDocumentsForUser(userId).flowOn(Dispatchers.IO)

    fun getAllDocumentsForAdmin(): Flow<List<IdentityDocument>> =
        extensionDao.getAllIdentityDocuments().flowOn(Dispatchers.IO)

    fun getReviewLogsForUser(userId: Long): Flow<List<IdentityReviewLog>> =
        extensionDao.getIdentityReviewLogsForUser(userId).flowOn(Dispatchers.IO)

    fun getAllReviewLogs(): Flow<List<IdentityReviewLog>> =
        extensionDao.getAllIdentityReviewLogs().flowOn(Dispatchers.IO)

    suspend fun submitIdentityDocument(
        actorUserId: Long,
        documentType: IdentityDocType,
        documentNumber: String,
        professionalReference: String,
        originalFileName: String,
        declaredMimeType: String?,
        fileBytes: ByteArray
    ): Result<IdentityDocument> = withContext(Dispatchers.IO) {
        val user = userDao.getUserByIdSync(actorUserId)
            ?: return@withContext Result.failure(IllegalArgumentException("Utilisateur introuvable."))

        if (user.isSuspended) {
            return@withContext Result.failure(ForbiddenException("Compte suspendu."))
        }

        val trimmedDocNum = documentNumber.trim()
        if (trimmedDocNum.length < 4) {
            return@withContext Result.failure(
                IllegalArgumentException("Veuillez saisir un numéro de pièce d'identité valide (au moins 4 caractères).")
            )
        }

        val validated = LegalDocumentSecurityValidator.validateFilePayload(
            originalFileName = originalFileName,
            declaredMimeType = declaredMimeType,
            bytes = fileBytes
        ).getOrElse { err ->
            return@withContext Result.failure(err)
        }

        val uniqueLeaf = "kyc_${user.id}_${UUID.randomUUID().toString().take(8)}_${validated.sanitizedFileName}"
        val targetFile = resolveUserPrivateFile(user.id, uniqueLeaf)
        targetFile.parentFile?.mkdirs()
        targetFile.writeBytes(validated.bytes)

        val now = System.currentTimeMillis()
        val cleanProRef = professionalReference.trim()

        val savedDoc = inTx {
            val doc = IdentityDocument(
                userId = user.id,
                userRole = user.role.name,
                documentType = documentType,
                documentNumber = trimmedDocNum,
                professionalReference = cleanProRef,
                originalFileName = validated.sanitizedFileName,
                storedFilePath = targetFile.canonicalPath,
                mimeType = validated.normalizedMimeType,
                fileSizeBytes = validated.fileSizeBytes,
                sha256Checksum = validated.sha256Checksum,
                status = IdentityVerificationStatus.PENDING,
                submittedAt = now
            )
            val newId = extensionDao.insertIdentityDocument(doc)
            val created = doc.copy(id = newId)

            userDao.submitVerificationDocuments(
                userId = user.id,
                idCard = trimmedDocNum,
                license = cleanProRef.ifBlank { user.professionalLicense },
                docUrl = targetFile.canonicalPath,
                status = "EN_ATTENTE"
            )

            extensionDao.insertIdentityReviewLog(
                IdentityReviewLog(
                    documentId = newId,
                    targetUserId = user.id,
                    actorUserId = user.id,
                    actorRole = user.role.name,
                    action = "SUBMITTED",
                    previousStatus = user.verificationStatus,
                    newStatus = IdentityVerificationStatus.PENDING.name,
                    notes = "${documentType.label} ($trimmedDocNum) déposé dans le coffre privé.",
                    timestamp = now
                )
            )

            // Notifier tous les administrateurs actifs
            val allUsers = userDao.getAllUsers().firstOrNull().orEmpty()
            allUsers.filter { it.role == UserRole.ADMIN && !it.isSuspended }.forEach { admin ->
                interactionDao.insertNotification(
                    Notification(
                        userId = admin.id,
                        title = "Nouveau dossier d'identité à vérifier",
                        message = "${user.fullName} (${user.role.name}) a déposé : ${documentType.label}.",
                        type = NotificationType.IDENTITY_VERIFICATION,
                        relatedEntityId = newId
                    )
                )
            }

            securityDao.insertLog(
                SecurityAuditLog(
                    userId = user.id,
                    userEmail = user.email,
                    userRole = user.role.name,
                    action = "IDENTITY_DOCUMENT_SUBMITTED",
                    resource = "/api/kyc/documents/$newId",
                    statusCode = 200,
                    details = "Pièce KYC ${documentType.name} déposée en stockage privé (SHA-256=${validated.sha256Checksum.take(12)}...).",
                    isThreat = false
                )
            )

            created
        }

        Result.success(savedDoc)
    }

    suspend fun reviewIdentityDocument(
        adminUserId: Long,
        documentId: Long,
        approve: Boolean,
        notes: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val admin = userDao.getUserByIdSync(adminUserId)
        val authCheck = securityManager.verifyAdminUser(
            adminUser = admin,
            action = "REVIEW_IDENTITY_DOCUMENT",
            resource = "/api/admin/kyc/documents/$documentId"
        )
        if (authCheck.isFailure) {
            return@withContext Result.failure(authCheck.exceptionOrNull() ?: ForbiddenException())
        }

        val doc = extensionDao.getIdentityDocumentById(documentId)
            ?: return@withContext Result.failure(IllegalArgumentException("Pièce d'identité introuvable."))

        val cleanNotes = notes.trim()
        if (!approve && cleanNotes.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Un motif de refus explicite est obligatoire pour rejeter une pièce d'identité.")
            )
        }

        val targetUser = userDao.getUserByIdSync(doc.userId)
            ?: return@withContext Result.failure(IllegalArgumentException("Titulaire du dossier introuvable."))

        val now = System.currentTimeMillis()
        val newDocStatus = if (approve) IdentityVerificationStatus.APPROVED else IdentityVerificationStatus.REJECTED
        val finalNotes = cleanNotes.ifBlank { "Pièce d'identité conforme et validée par l'administration." }

        inTx {
            extensionDao.updateIdentityDocumentReview(
                docId = documentId,
                status = newDocStatus,
                notes = finalNotes,
                adminId = adminUserId,
                reviewedAt = now
            )

            // Recalcul du statut global de l'utilisateur à partir de ses pièces
            val allDocs = extensionDao.getIdentityDocumentsForUserSync(doc.userId)
            val hasApproved = allDocs.any { it.id == documentId && approve || it.id != documentId && it.status == IdentityVerificationStatus.APPROVED }
            val hasPending = allDocs.any { it.id != documentId && it.status == IdentityVerificationStatus.PENDING }

            val userVerifStatus = when {
                hasApproved -> "VERIFIE"
                hasPending -> "EN_ATTENTE"
                else -> "REJETE"
            }

            val nextAccountStatus = when {
                approve && targetUser.accountStatus == AccountStatus.PENDING_APPROVAL -> AccountStatus.ACTIVE
                !approve && targetUser.role in listOf(UserRole.OWNER, UserRole.AGENT) && !hasApproved -> AccountStatus.REJECTED
                else -> targetUser.accountStatus
            }

            userDao.reviewUserVerification(
                userId = doc.userId,
                status = nextAccountStatus,
                verifStatus = userVerifStatus,
                notes = finalNotes
            )

            extensionDao.insertIdentityReviewLog(
                IdentityReviewLog(
                    documentId = documentId,
                    targetUserId = doc.userId,
                    actorUserId = adminUserId,
                    actorRole = UserRole.ADMIN.name,
                    action = if (approve) "APPROVED" else "REJECTED",
                    previousStatus = doc.status.name,
                    newStatus = newDocStatus.name,
                    notes = finalNotes,
                    timestamp = now
                )
            )

            interactionDao.insertNotification(
                Notification(
                    userId = doc.userId,
                    title = if (approve) "Identité vérifiée avec succès" else "Pièce d'identité refusée",
                    message = if (approve) {
                        "Votre ${doc.documentType.label} a été validée. Votre profil bénéficie désormais du badge vérifié."
                    } else {
                        "Votre ${doc.documentType.label} a été refusée : $finalNotes"
                    },
                    type = NotificationType.IDENTITY_VERIFICATION,
                    relatedEntityId = documentId
                )
            )

            securityDao.insertLog(
                SecurityAuditLog(
                    userId = adminUserId,
                    userEmail = admin?.email,
                    userRole = UserRole.ADMIN.name,
                    action = if (approve) "IDENTITY_APPROVED" else "IDENTITY_REJECTED",
                    resource = "/api/admin/kyc/documents/$documentId",
                    statusCode = 200,
                    details = "Décision KYC ${newDocStatus.name} pour utilisateur ID=${doc.userId} par ADMIN ID=$adminUserId.",
                    isThreat = false
                )
            )
        }

        Result.success(Unit)
    }

    suspend fun openPrivateIdentityDocument(
        requesterUserId: Long,
        documentId: Long
    ): Result<SecureIdentityDocumentContent> = withContext(Dispatchers.IO) {
        val requester = userDao.getUserByIdSync(requesterUserId)
            ?: return@withContext Result.failure(ForbiddenException("Session invalide."))

        if (requester.isSuspended) {
            return@withContext Result.failure(ForbiddenException("Compte suspendu."))
        }

        val doc = extensionDao.getIdentityDocumentById(documentId)
            ?: return@withContext Result.failure(IllegalArgumentException("Pièce d'identité introuvable."))

        val isOwner = doc.userId == requester.id
        val isAdmin = requester.role == UserRole.ADMIN
        if (!isOwner && !isAdmin) {
            securityDao.insertLog(
                SecurityAuditLog(
                    userId = requester.id,
                    userEmail = requester.email,
                    userRole = requester.role.name,
                    action = "UNAUTHORIZED_KYC_DOCUMENT_ACCESS",
                    resource = "/api/kyc/documents/$documentId",
                    statusCode = 403,
                    details = "Tentative d'accès illégal à la pièce d'identité ID=$documentId de l'utilisateur ${doc.userId}.",
                    isThreat = true
                )
            )
            return@withContext Result.failure(
                ForbiddenException("Accès refusé : les pièces d'identité sont strictement privées.")
            )
        }

        val root = privateRootDir()
        if (!LegalDocumentSecurityValidator.isConfinedPrivatePath(root, doc.storedFilePath)) {
            return@withContext Result.failure(
                SecurityException("Chemin de pièce d'identité invalide ou non confiné.")
            )
        }

        val file = File(doc.storedFilePath)
        if (!file.exists() || !file.isFile) {
            return@withContext Result.failure(
                IllegalStateException("Le fichier privé n'est plus disponible sur cet appareil.")
            )
        }

        Result.success(SecureIdentityDocumentContent(document = doc, bytes = file.readBytes()))
    }
}
