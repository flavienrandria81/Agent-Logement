package com.madaimmo.backend.routes

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.config.NotFoundException
import com.madaimmo.backend.models.dto.MediaUploadRequestDto
import com.madaimmo.backend.models.dto.MediaUploadResponseDto
import com.madaimmo.backend.models.dto.ProfileUpdateRequestDto
import com.madaimmo.backend.security.PrivateFileStorage
import com.madaimmo.backend.security.requireAuth
import com.madaimmo.backend.services.AuthAndUserService
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

private val ALLOWED_IMAGE_KINDS = setOf(
    PrivateFileStorage.AllowedFileKind.JPEG,
    PrivateFileStorage.AllowedFileKind.PNG,
    PrivateFileStorage.AllowedFileKind.WEBP
)

private val ALLOWED_MEDIA_FOLDERS = setOf("properties", "avatars")

fun Route.registerMediaRoutes(
    fileStorage: PrivateFileStorage,
    authService: AuthAndUserService
) {
    route("/api/v1") {
        authenticate("auth-jwt") {
            post("/media/upload") {
                val principal = call.requireAuth(authService, requireActiveAccount = true)
                val request = call.receive<MediaUploadRequestDto>()
                val category = request.category.trim().lowercase().let {
                    if (it in ALLOWED_MEDIA_FOLDERS) it else throw BadRequestException("Catégorie média invalide ($it).")
                }
                val bytes = fileStorage.decodeBase64WithinLimit(request.contentBase64)
                val stored = fileStorage.storePrivateDocument(
                    subDirectory = "media_$category",
                    originalFileName = request.fileName.ifBlank { "media_${principal.userId}.jpg" },
                    bytes = bytes,
                    allowedKinds = ALLOWED_IMAGE_KINDS
                )
                val storedFileName = stored.relativePath.substringAfterLast('/')
                call.respond(
                    HttpStatusCode.Created,
                    MediaUploadResponseDto(
                        relativePath = stored.relativePath,
                        url = "/api/v1/media/$category/$storedFileName",
                        mimeType = stored.mimeType,
                        fileSizeBytes = stored.fileSizeBytes,
                        sha256Checksum = stored.sha256Checksum
                    )
                )
            }

            post("/users/me/photo") {
                val principal = call.requireAuth(authService)
                val request = call.receive<MediaUploadRequestDto>()
                val bytes = fileStorage.decodeBase64WithinLimit(request.contentBase64)
                val stored = fileStorage.storePrivateDocument(
                    subDirectory = "media_avatars",
                    originalFileName = request.fileName.ifBlank { "avatar_${principal.userId}.jpg" },
                    bytes = bytes,
                    allowedKinds = ALLOWED_IMAGE_KINDS
                )
                val storedFileName = stored.relativePath.substringAfterLast('/')
                val mediaUrl = "/api/v1/media/avatars/$storedFileName"
                val currentProfile = authService.getProfile(principal)
                val updated = authService.updateProfile(
                    principal,
                    ProfileUpdateRequestDto(
                        firstName = currentProfile.firstName,
                        lastName = currentProfile.lastName,
                        phone = currentProfile.phone,
                        bio = currentProfile.bio,
                        photoUrl = mediaUrl
                    )
                )
                call.respond(HttpStatusCode.OK, updated)
            }
        }

        get("/media/{folder}/{fileName}") {
            val folder = call.parameters["folder"]?.trim()?.lowercase()
                ?: throw BadRequestException("Dossier média manquant.")
            val fileName = call.parameters["fileName"]?.trim()
                ?: throw BadRequestException("Nom de fichier manquant.")

            if (folder !in ALLOWED_MEDIA_FOLDERS) {
                throw NotFoundException("Ressource média introuvable.")
            }
            if (fileName.contains("..") || fileName.contains('/') || fileName.contains('\\') || fileName.isBlank()) {
                throw BadRequestException("Nom de fichier invalide.")
            }

            val loaded = fileStorage.readPrivateFile("media_$folder/$fileName")
                ?: throw NotFoundException("Fichier média introuvable.")

            val ext = loaded.first.fileName.toString().substringAfterLast('.', "").lowercase()
            val contentType = when (ext) {
                "jpg", "jpeg" -> ContentType.Image.JPEG
                "png" -> ContentType.Image.PNG
                "webp" -> ContentType.parse("image/webp")
                else -> throw BadRequestException("Type média non autorisé.")
            }

            call.response.header("X-Content-Type-Options", "nosniff")
            call.response.header(HttpHeaders.CacheControl, "public, max-age=86400")
            call.respondBytes(loaded.second, contentType, HttpStatusCode.OK)
        }
    }
}
