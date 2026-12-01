package com.example.data.legal

import java.io.File
import java.security.MessageDigest
import java.util.Locale

data class ValidatedLegalFile(
    val sanitizedFileName: String,
    val detectedExtension: String,
    val normalizedMimeType: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ValidatedLegalFile) return false
        return sanitizedFileName == other.sanitizedFileName &&
            detectedExtension == other.detectedExtension &&
            normalizedMimeType == other.normalizedMimeType &&
            fileSizeBytes == other.fileSizeBytes &&
            sha256Checksum == other.sha256Checksum &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = sanitizedFileName.hashCode()
        result = 31 * result + detectedExtension.hashCode()
        result = 31 * result + normalizedMimeType.hashCode()
        result = 31 * result + fileSizeBytes.hashCode()
        result = 31 * result + sha256Checksum.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

class LegalFileValidationException(message: String) : IllegalArgumentException(message)

/**
 * Validateur strict de fichiers juridiques :
 * - Vérifie la taille (non vide, <= 15 Mo)
 * - Vérifie l'extension (pdf, jpg, jpeg, png)
 * - Vérifie le type MIME déclaré
 * - Inspecte les signatures magiques réelles du fichier (PDF, JPEG, PNG)
 * - Empêche toute traversée de répertoire dans le stockage privé interne
 */
object LegalDocumentSecurityValidator {
    const val MAX_DOCUMENT_SIZE_BYTES: Long = 15L * 1024L * 1024L // 15 Mo
    const val PRIVATE_DOCS_DIR_NAME: String = "private_legal_docs"

    val ALLOWED_MIME_TYPES: Set<String> = setOf(
        "application/pdf",
        "image/jpeg",
        "image/jpg",
        "image/png"
    )

    val ALLOWED_EXTENSIONS: Set<String> = setOf("pdf", "jpg", "jpeg", "png")

    private val PDF_MAGIC = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D) // %PDF-
    private val JPEG_MAGIC = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
    private val PNG_MAGIC = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    fun validateFilePayload(
        originalFileName: String,
        declaredMimeType: String?,
        bytes: ByteArray
    ): Result<ValidatedLegalFile> {
        if (bytes.isEmpty()) {
            return Result.failure(LegalFileValidationException("Le fichier sélectionné est vide."))
        }
        if (bytes.size.toLong() > MAX_DOCUMENT_SIZE_BYTES) {
            return Result.failure(
                LegalFileValidationException("Le document dépasse la taille maximale autorisée de 15 Mo.")
            )
        }

        val sanitizedName = sanitizeFileName(originalFileName)
        val ext = sanitizedName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext.isBlank() || ext !in ALLOWED_EXTENSIONS) {
            return Result.failure(
                LegalFileValidationException("Format non pris en charge. Formats autorisés : PDF, JPG, JPEG, PNG.")
            )
        }

        val cleanMime = declaredMimeType?.trim()?.lowercase(Locale.ROOT)
        if (!cleanMime.isNullOrBlank() && cleanMime !in ALLOWED_MIME_TYPES) {
            return Result.failure(
                LegalFileValidationException("Type MIME non autorisé ($cleanMime). Seuls PDF, JPG et PNG sont acceptés.")
            )
        }

        val magicFormat = detectMagicFormat(bytes)
            ?: return Result.failure(
                LegalFileValidationException("Contenu binaire invalide ou corrompu : signature PDF/JPEG/PNG non reconnue.")
            )

        val expectedFormatFromExt = when (ext) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            else -> null
        }

        if (expectedFormatFromExt != magicFormat) {
            return Result.failure(
                LegalFileValidationException(
                    "Incohérence de sécurité détectée : l'extension .$ext ne correspond pas au contenu réel du fichier."
                )
            )
        }

        if (!cleanMime.isNullOrBlank()) {
            val normalizedDeclared = if (cleanMime == "image/jpg") "image/jpeg" else cleanMime
            if (normalizedDeclared != magicFormat) {
                return Result.failure(
                    LegalFileValidationException(
                        "Le type MIME déclaré ($cleanMime) ne correspond pas au contenu réel ($magicFormat)."
                    )
                )
            }
        }

        val checksum = sha256Hex(bytes)
        return Result.success(
            ValidatedLegalFile(
                sanitizedFileName = sanitizedName,
                detectedExtension = ext,
                normalizedMimeType = magicFormat,
                fileSizeBytes = bytes.size.toLong(),
                sha256Checksum = checksum,
                bytes = bytes
            )
        )
    }

    private fun startsWith(data: ByteArray, prefix: ByteArray): Boolean {
        if (data.size < prefix.size) return false
        for (i in prefix.indices) {
            if (data[i] != prefix[i]) return false
        }
        return true
    }

    fun detectMagicFormat(bytes: ByteArray): String? {
        if (startsWith(bytes, PDF_MAGIC)) return "application/pdf"
        if (startsWith(bytes, JPEG_MAGIC)) return "image/jpeg"
        if (startsWith(bytes, PNG_MAGIC)) return "image/png"
        return null
    }

    fun sanitizeFileName(rawName: String): String {
        val base = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()
            .ifBlank { "document.pdf" }
        return base.replace(Regex("[^A-Za-z0-9._-]"), "_")
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Garantit que tout chemin écrit ou lu reste strictement confiné dans le répertoire privé interne de l'application.
     */
    fun resolveConfinedPropertyFile(
        privateRootDir: File,
        propertyId: Long,
        storedFileName: String
    ): File {
        require(propertyId > 0L) { "Identifiant de propriété invalide." }
        val safeLeaf = sanitizeFileName(storedFileName)
        if (safeLeaf.contains("..") || safeLeaf.startsWith('.')) {
            throw SecurityException("Nom de fichier non autorisé : tentative de traversée de chemin.")
        }
        val propertyDir = File(privateRootDir, "prop_$propertyId")
        val target = File(propertyDir, safeLeaf)
        val rootCanonical = privateRootDir.canonicalPath
        val targetCanonical = target.canonicalPath
        if (!targetCanonical.startsWith(rootCanonical + File.separator)) {
            throw SecurityException("Chemin de stockage hors zone privée interdite.")
        }
        return target
    }

    /**
     * Vérifie qu'un chemin stocké correspond exclusivement au coffre privé interne et jamais à une URL publique.
     */
    fun isConfinedPrivatePath(privateRootDir: File, candidatePath: String): Boolean {
        val trimmed = candidatePath.trim()
        if (trimmed.isBlank()) return false
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("content://", ignoreCase = true)
        ) {
            return false
        }
        return try {
            val rootCanonical = privateRootDir.canonicalPath
            val candidateCanonical = File(trimmed).canonicalPath
            candidateCanonical.startsWith(rootCanonical + File.separator)
        } catch (_: Exception) {
            false
        }
    }
}
