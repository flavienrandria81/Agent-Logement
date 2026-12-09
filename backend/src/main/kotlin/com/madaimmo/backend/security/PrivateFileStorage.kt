package com.madaimmo.backend.security

import com.madaimmo.backend.config.BadRequestException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.UUID

data class StoredFileInfo(
    val relativePath: String,
    val originalFileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String
)

class PrivateFileStorage(
    rootDirPath: String,
    private val maxFileSizeBytes: Long = 15L * 1024L * 1024L
) {
    private val rootDir: Path = Paths.get(rootDirPath).toAbsolutePath().normalize()

    init {
        Files.createDirectories(rootDir)
    }

    fun decodeBase64WithinLimit(rawBase64: String): ByteArray {
        val trimmed = rawBase64.trim()
        if (trimmed.isBlank()) {
            throw BadRequestException("Le contenu encodé Base64 est requis.")
        }
        val maxBase64Chars = ((maxFileSizeBytes + 2L) / 3L) * 4L
        if (trimmed.length.toLong() > maxBase64Chars * 2L) {
            throw BadRequestException("La taille du fichier dépasse la limite autorisée (${maxFileSizeBytes / (1024 * 1024)} Mo).")
        }
        val compact = buildString(trimmed.length) {
            for (ch in trimmed) {
                if (!ch.isWhitespace()) append(ch)
            }
        }
        if (compact.isEmpty()) {
            throw BadRequestException("Le contenu encodé Base64 est vide.")
        }
        val estimatedDecodedBytes = (compact.length.toLong() * 3L) / 4L
        if (estimatedDecodedBytes > maxFileSizeBytes + 3L) {
            throw BadRequestException("La taille du fichier dépasse la limite autorisée (${maxFileSizeBytes / (1024 * 1024)} Mo).")
        }
        val decoded = runCatching { java.util.Base64.getDecoder().decode(compact) }
            .getOrElse { throw BadRequestException("Contenu Base64 invalide.") }
        if (decoded.size.toLong() > maxFileSizeBytes) {
            throw BadRequestException("La taille du fichier dépasse la limite autorisée (${maxFileSizeBytes / (1024 * 1024)} Mo).")
        }
        return decoded
    }

    fun storePrivateDocument(
        subDirectory: String,
        originalFileName: String,
        bytes: ByteArray,
        allowedKinds: Set<AllowedFileKind> = setOf(AllowedFileKind.PDF, AllowedFileKind.JPEG, AllowedFileKind.PNG, AllowedFileKind.WEBP)
    ): StoredFileInfo {
        if (bytes.isEmpty()) {
            throw BadRequestException("Le fichier envoyé est vide.")
        }
        if (bytes.size.toLong() > maxFileSizeBytes) {
            throw BadRequestException("La taille du fichier dépasse la limite autorisée (${maxFileSizeBytes / (1024 * 1024)} Mo).")
        }

        val detected = detectMagicBytes(bytes)
            ?: throw BadRequestException("Format de fichier non autorisé. Formats acceptés : ${allowedKinds.joinToString { it.mimeType }}.")
        if (detected !in allowedKinds) {
            throw BadRequestException("Type MIME interdit pour cette ressource : ${detected.mimeType}.")
        }

        val cleanSub = sanitizeSegment(subDirectory)
        val cleanName = sanitizeFileName(originalFileName)
        val storedFileName = "${UUID.randomUUID()}_$cleanName.${detected.extension}"
        val targetDir = rootDir.resolve(cleanSub).normalize()
        if (!targetDir.startsWith(rootDir)) {
            throw BadRequestException("Chemin de stockage invalide.")
        }
        Files.createDirectories(targetDir)

        val targetFile = targetDir.resolve(storedFileName).normalize()
        if (!targetFile.startsWith(targetDir)) {
            throw BadRequestException("Nom de fichier invalide (traversée détectée).")
        }

        Files.write(targetFile, bytes)
        val relativePath = rootDir.relativize(targetFile).toString().replace('\\', '/')
        return StoredFileInfo(
            relativePath = relativePath,
            originalFileName = cleanName,
            mimeType = detected.mimeType,
            fileSizeBytes = bytes.size.toLong(),
            sha256Checksum = PasswordHasher.sha256Hex(bytes)
        )
    }

    fun readPrivateFile(relativePath: String): Pair<Path, ByteArray>? {
        val candidate = rootDir.resolve(relativePath).normalize()
        if (!candidate.startsWith(rootDir)) {
            return null
        }
        if (!Files.exists(candidate) || !Files.isRegularFile(candidate)) {
            return null
        }
        return candidate to Files.readAllBytes(candidate)
    }

    fun deletePrivateFile(relativePath: String): Boolean {
        val candidate = rootDir.resolve(relativePath).normalize()
        if (!candidate.startsWith(rootDir)) return false
        return Files.deleteIfExists(candidate)
    }

    private fun sanitizeSegment(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "default" }

    private fun sanitizeFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .trim('.')
        return base.ifBlank { "document" }.take(80)
    }

    private fun detectMagicBytes(bytes: ByteArray): AllowedFileKind? {
        if (bytes.size >= 5 &&
            bytes[0] == 0x25.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x44.toByte() && bytes[3] == 0x46.toByte() && bytes[4] == 0x2D.toByte()
        ) {
            return AllowedFileKind.PDF
        }
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        ) {
            return AllowedFileKind.JPEG
        }
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() && bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() && bytes[7] == 0x0A.toByte()
        ) {
            return AllowedFileKind.PNG
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        ) {
            return AllowedFileKind.WEBP
        }
        return null
    }

    enum class AllowedFileKind(val mimeType: String, val extension: String) {
        PDF("application/pdf", "pdf"),
        JPEG("image/jpeg", "jpg"),
        PNG("image/png", "png"),
        WEBP("image/webp", "webp")
    }
}
