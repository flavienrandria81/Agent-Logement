package com.madaimmo.backend.routes

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.models.dto.CreateMadagascarLocationRequestDto
import com.madaimmo.backend.models.dto.ReviewLegalDocumentRequestDto
import com.madaimmo.backend.models.dto.UpdateLegalConfigRequestDto
import com.madaimmo.backend.models.dto.UpdateLegalProfileRequestDto
import com.madaimmo.backend.models.dto.UploadLegalDocumentRequestDto
import com.madaimmo.backend.security.SecurityAuditLogger
import com.madaimmo.backend.security.requireAuth
import com.madaimmo.backend.services.LegalGeoAnalyticsService
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Route.registerLegalGeoAnalyticsRoutes(
    service: LegalGeoAnalyticsService,
    auditLogger: SecurityAuditLogger
) {
    route("/api/v1") {
        route("/legal") {
            get("/categories") {
                call.respond(HttpStatusCode.OK, service.listDocumentCategories())
            }

            get("/properties/{propertyId}/public-summary") {
                val propId = call.parameters["propertyId"]?.toLongOrNull()
                    ?: throw BadRequestException("Identifiant de bien invalide.")
                call.respond(HttpStatusCode.OK, service.getPublicLegalSummary(propId))
            }

            authenticate("auth-jwt") {
                get("/properties/{propertyId}/dossier") {
                    val principal = call.requireAuth(
                        auditLogger = auditLogger,
                        allowedRoles = setOf("OWNER", "AGENT", "ADMIN")
                    )
                    val propId = call.parameters["propertyId"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de bien invalide.")
                    call.respond(HttpStatusCode.OK, service.getLegalDossier(principal, propId))
                }

                put("/properties/{propertyId}/profile") {
                    val principal = call.requireAuth(
                        auditLogger = auditLogger,
                        allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                        requireActiveAccount = true
                    )
                    val propId = call.parameters["propertyId"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de bien invalide.")
                    val request = call.receive<UpdateLegalProfileRequestDto>()
                    call.respond(HttpStatusCode.OK, service.updateLegalProfile(principal, propId, request))
                }

                put("/properties/{propertyId}/configs") {
                    val principal = call.requireAuth(
                        auditLogger = auditLogger,
                        allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                        requireActiveAccount = true
                    )
                    val propId = call.parameters["propertyId"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de bien invalide.")
                    val request = call.receive<UpdateLegalConfigRequestDto>()
                    call.respond(HttpStatusCode.OK, service.updateLegalConfig(principal, propId, request))
                }

                post("/properties/{propertyId}/documents") {
                    val principal = call.requireAuth(
                        auditLogger = auditLogger,
                        allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                        requireActiveAccount = true
                    )
                    val propId = call.parameters["propertyId"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de bien invalide.")
                    val request = call.receive<UploadLegalDocumentRequestDto>()
                    call.respond(HttpStatusCode.Created, service.uploadLegalDocument(principal, propId, request))
                }

                get("/documents/{docId}/download") {
                    val principal = call.requireAuth(
                        auditLogger = auditLogger,
                        allowedRoles = setOf("OWNER", "AGENT", "ADMIN")
                    )
                    val docId = call.parameters["docId"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant document juridique invalide.")
                    val file = service.downloadLegalDocument(principal, docId)
                    call.response.header(
                        HttpHeaders.ContentDisposition,
                        ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, file.fileName).toString()
                    )
                    call.respondBytes(file.bytes, ContentType.parse(file.mimeType), HttpStatusCode.OK)
                }

                post("/documents/{docId}/review") {
                    val principal = call.requireAuth(auditLogger, allowedRoles = setOf("ADMIN"))
                    val docId = call.parameters["docId"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant document juridique invalide.")
                    val request = call.receive<ReviewLegalDocumentRequestDto>()
                    call.respond(HttpStatusCode.OK, service.reviewLegalDocument(principal, docId, request))
                }

                delete("/documents/{docId}") {
                    val principal = call.requireAuth(
                        auditLogger = auditLogger,
                        allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                        requireActiveAccount = true
                    )
                    val docId = call.parameters["docId"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant document juridique invalide.")
                    call.respond(HttpStatusCode.OK, service.deleteLegalDocument(principal, docId))
                }
            }
        }

        route("/geo") {
            get("/regions") {
                call.respond(HttpStatusCode.OK, service.listRegions())
            }
            get("/districts") {
                val regionId = call.request.queryParameters["regionId"]?.toLongOrNull()
                call.respond(HttpStatusCode.OK, service.listDistricts(regionId))
            }
            get("/communes") {
                val districtId = call.request.queryParameters["districtId"]?.toLongOrNull()
                call.respond(HttpStatusCode.OK, service.listCommunes(districtId))
            }
            get("/fokontany") {
                val communeId = call.request.queryParameters["communeId"]?.toLongOrNull()
                call.respond(HttpStatusCode.OK, service.listFokontany(communeId))
            }
            get("/quartiers") {
                val communeId = call.request.queryParameters["communeId"]?.toLongOrNull()
                val fokontanyId = call.request.queryParameters["fokontanyId"]?.toLongOrNull()
                call.respond(HttpStatusCode.OK, service.listQuartiers(communeId, fokontanyId))
            }
            get("/coverage") {
                call.respond(HttpStatusCode.OK, service.getGeoCoverage())
            }
            get("/locations") {
                call.respond(HttpStatusCode.OK, service.listLocations())
            }
            authenticate("auth-jwt") {
                post("/locations") {
                    val principal = call.requireAuth(auditLogger, allowedRoles = setOf("ADMIN"))
                    val request = call.receive<CreateMadagascarLocationRequestDto>()
                    call.respond(HttpStatusCode.Created, service.createLocation(principal, request))
                }
                patch("/locations/{id}/toggle") {
                    val principal = call.requireAuth(auditLogger, allowedRoles = setOf("ADMIN"))
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant localité invalide.")
                    val isEnabled = call.request.queryParameters["isEnabled"]?.toBooleanStrictOrNull() ?: true
                    call.respond(HttpStatusCode.OK, service.toggleLocation(principal, id, isEnabled))
                }
            }
        }

        authenticate("auth-jwt") {
            route("/analytics") {
                get("/admin") {
                    val principal = call.requireAuth(auditLogger, allowedRoles = setOf("ADMIN"))
                    call.respond(HttpStatusCode.OK, service.getAdminAnalytics(principal))
                }
                get("/owner") {
                    val principal = call.requireAuth(auditLogger, allowedRoles = setOf("OWNER", "ADMIN"))
                    call.respond(HttpStatusCode.OK, service.getOwnerAnalytics(principal))
                }
                get("/agent") {
                    val principal = call.requireAuth(auditLogger, allowedRoles = setOf("AGENT", "ADMIN"))
                    call.respond(HttpStatusCode.OK, service.getAgentAnalytics(principal))
                }
            }

            get("/sync/pull") {
                val principal = call.requireAuth(auditLogger)
                val sinceMillis = call.request.queryParameters["since"]?.toLongOrNull() ?: 0L
                call.respond(HttpStatusCode.OK, service.pullSync(principal, sinceMillis))
            }
        }
    }
}
