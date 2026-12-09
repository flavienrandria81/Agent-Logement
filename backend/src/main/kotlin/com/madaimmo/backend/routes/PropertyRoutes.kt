package com.madaimmo.backend.routes

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.models.dto.CreatePropertyRequestDto
import com.madaimmo.backend.models.dto.ModeratePropertyRequestDto
import com.madaimmo.backend.models.dto.PropertyArchiveRequestDto
import com.madaimmo.backend.models.dto.ReactivatePropertyRequestDto
import com.madaimmo.backend.models.dto.UpdatePropertyRequestDto
import com.madaimmo.backend.security.SecurityAuditLogger
import com.madaimmo.backend.security.optionalAuthPrincipal
import com.madaimmo.backend.security.requireAuth
import com.madaimmo.backend.services.PropertyService
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Route.registerPropertyRoutes(
    service: PropertyService,
    auditLogger: SecurityAuditLogger
) {
    route("/api/v1/properties") {
        authenticate("auth-jwt", optional = true) {
            get {
                val principal = call.optionalAuthPrincipal()
                val params = call.request.queryParameters
                val results = service.searchProperties(
                    principal = principal,
                    query = params["query"],
                    city = params["city"],
                    commune = params["commune"],
                    fokontany = params["fokontany"],
                    quartier = params["quartier"],
                    region = params["region"],
                    category = params["category"],
                    propertyType = params["propertyType"],
                    transactionType = params["transactionType"],
                    status = params["status"],
                    maxPrice = params["maxPrice"]?.toDoubleOrNull(),
                    minBedrooms = params["minBedrooms"]?.toIntOrNull(),
                    hasParking = params["hasParking"]?.toBooleanStrictOrNull(),
                    minLat = params["minLat"]?.toDoubleOrNull(),
                    maxLat = params["maxLat"]?.toDoubleOrNull(),
                    minLng = params["minLng"]?.toDoubleOrNull(),
                    maxLng = params["maxLng"]?.toDoubleOrNull(),
                    limit = params["limit"]?.toIntOrNull() ?: 100
                )
                call.respond(HttpStatusCode.OK, results)
            }

            get("/{id}") {
                val principal = call.optionalAuthPrincipal()
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw BadRequestException("Identifiant de bien invalide.")
                val recordView = call.request.queryParameters["recordView"]?.toBooleanStrictOrNull() ?: true
                call.respond(HttpStatusCode.OK, service.getPropertyById(principal, id, recordView))
            }
        }

        authenticate("auth-jwt") {
            get("/mine") {
                val principal = call.requireAuth(auditLogger)
                call.respond(HttpStatusCode.OK, service.listMyProperties(principal))
            }

            post {
                val principal = call.requireAuth(
                    auditLogger = auditLogger,
                    allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                    requireActiveAccount = true
                )
                val request = call.receive<CreatePropertyRequestDto>()
                call.respond(HttpStatusCode.Created, service.createProperty(principal, request))
            }

            put("/{id}") {
                val principal = call.requireAuth(
                    auditLogger = auditLogger,
                    allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                    requireActiveAccount = true
                )
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw BadRequestException("Identifiant de bien invalide.")
                val request = call.receive<UpdatePropertyRequestDto>()
                call.respond(HttpStatusCode.OK, service.updateProperty(principal, id, request))
            }

            post("/{id}/moderate") {
                val principal = call.requireAuth(
                    auditLogger = auditLogger,
                    allowedRoles = setOf("ADMIN")
                )
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw BadRequestException("Identifiant de bien invalide.")
                val request = call.receive<ModeratePropertyRequestDto>()
                call.respond(HttpStatusCode.OK, service.moderateProperty(principal, id, request))
            }

            post("/{id}/archive") {
                val principal = call.requireAuth(
                    auditLogger = auditLogger,
                    allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                    requireActiveAccount = true
                )
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw BadRequestException("Identifiant de bien invalide.")
                val request = call.receive<PropertyArchiveRequestDto>()
                call.respond(HttpStatusCode.OK, service.archiveProperty(principal, id, request))
            }

            post("/{id}/reactivate") {
                val principal = call.requireAuth(
                    auditLogger = auditLogger,
                    allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                    requireActiveAccount = true
                )
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw BadRequestException("Identifiant de bien invalide.")
                val request = call.receive<ReactivatePropertyRequestDto>()
                call.respond(HttpStatusCode.OK, service.reactivateProperty(principal, id, request))
            }

            delete("/{id}") {
                val principal = call.requireAuth(
                    auditLogger = auditLogger,
                    allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                    requireActiveAccount = true
                )
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw BadRequestException("Identifiant de bien invalide.")
                call.respond(HttpStatusCode.OK, service.deleteProperty(principal, id))
            }

            get("/{id}/change-logs") {
                val principal = call.requireAuth(
                    auditLogger = auditLogger,
                    allowedRoles = setOf("OWNER", "AGENT", "ADMIN")
                )
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw BadRequestException("Identifiant de bien invalide.")
                call.respond(HttpStatusCode.OK, service.listPropertyChangeLogs(principal, id))
            }
        }
    }
}
