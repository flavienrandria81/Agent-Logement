package com.madaimmo.backend.routes

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.models.dto.CreateInquiryRequestDto
import com.madaimmo.backend.models.dto.CreateReportRequestDto
import com.madaimmo.backend.models.dto.CreateVisitRequestDto
import com.madaimmo.backend.models.dto.EditMessageRequestDto
import com.madaimmo.backend.models.dto.RescheduleVisitRequestDto
import com.madaimmo.backend.models.dto.ResolveReportRequestDto
import com.madaimmo.backend.models.dto.SaveAlertRequestDto
import com.madaimmo.backend.models.dto.SendMessageRequestDto
import com.madaimmo.backend.models.dto.StartConversationRequestDto
import com.madaimmo.backend.models.dto.UpdateInquiryStatusRequestDto
import com.madaimmo.backend.models.dto.UpdateVisitStatusRequestDto
import com.madaimmo.backend.security.SecurityAuditLogger
import com.madaimmo.backend.security.requireAuth
import com.madaimmo.backend.services.InteractionService
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Route.registerInteractionRoutes(
    service: InteractionService,
    auditLogger: SecurityAuditLogger
) {
    route("/api/v1") {
        authenticate("auth-jwt") {
            route("/inquiries") {
                post {
                    val principal = call.requireAuth(auditLogger)
                    val request = call.receive<CreateInquiryRequestDto>()
                    call.respond(HttpStatusCode.Created, service.createInquiry(principal, request))
                }
                get {
                    val principal = call.requireAuth(auditLogger)
                    call.respond(HttpStatusCode.OK, service.listInquiries(principal))
                }
                patch("/{id}/status") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant d'offre invalide.")
                    val request = call.receive<UpdateInquiryStatusRequestDto>()
                    call.respond(HttpStatusCode.OK, service.updateInquiryStatus(principal, id, request))
                }
                delete("/{id}") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant d'offre invalide.")
                    call.respond(HttpStatusCode.OK, service.deleteInquiry(principal, id))
                }
            }

            route("/visits") {
                post {
                    val principal = call.requireAuth(auditLogger)
                    val request = call.receive<CreateVisitRequestDto>()
                    call.respond(HttpStatusCode.Created, service.createVisit(principal, request))
                }
                get {
                    val principal = call.requireAuth(auditLogger)
                    call.respond(HttpStatusCode.OK, service.listVisits(principal))
                }
                patch("/{id}/status") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de visite invalide.")
                    val request = call.receive<UpdateVisitStatusRequestDto>()
                    call.respond(HttpStatusCode.OK, service.updateVisitStatus(principal, id, request))
                }
                post("/{id}/reschedule") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de visite invalide.")
                    val request = call.receive<RescheduleVisitRequestDto>()
                    call.respond(HttpStatusCode.Created, service.rescheduleVisit(principal, id, request))
                }
            }

            route("/conversations") {
                post {
                    val principal = call.requireAuth(auditLogger)
                    val request = call.receive<StartConversationRequestDto>()
                    call.respond(HttpStatusCode.OK, service.startOrGetConversation(principal, request))
                }
                get {
                    val principal = call.requireAuth(auditLogger)
                    call.respond(HttpStatusCode.OK, service.listConversations(principal))
                }
                get("/{id}/messages") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de conversation invalide.")
                    call.respond(HttpStatusCode.OK, service.listMessages(principal, id))
                }
                post("/{id}/messages") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de conversation invalide.")
                    val request = call.receive<SendMessageRequestDto>()
                    call.respond(HttpStatusCode.Created, service.sendMessage(principal, id, request))
                }
                post("/{id}/read") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de conversation invalide.")
                    call.respond(HttpStatusCode.OK, service.markConversationRead(principal, id))
                }
            }

            route("/messages") {
                put("/{id}") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de message invalide.")
                    val request = call.receive<EditMessageRequestDto>()
                    call.respond(HttpStatusCode.OK, service.editMessage(principal, id, request))
                }
                delete("/{id}") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de message invalide.")
                    call.respond(HttpStatusCode.OK, service.deleteMessage(principal, id))
                }
            }

            route("/notifications") {
                get {
                    val principal = call.requireAuth(auditLogger)
                    call.respond(HttpStatusCode.OK, service.listNotifications(principal))
                }
                post("/{id}/read") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de notification invalide.")
                    call.respond(HttpStatusCode.OK, service.markNotificationRead(principal, id))
                }
                post("/read-all") {
                    val principal = call.requireAuth(auditLogger)
                    call.respond(HttpStatusCode.OK, service.markAllNotificationsRead(principal))
                }
            }

            route("/favorites") {
                get {
                    val principal = call.requireAuth(auditLogger)
                    call.respond(HttpStatusCode.OK, service.listFavorites(principal))
                }
                post("/{propertyId}/toggle") {
                    val principal = call.requireAuth(auditLogger)
                    val propId = call.parameters["propertyId"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de bien invalide.")
                    call.respond(HttpStatusCode.OK, service.toggleFavorite(principal, propId))
                }
            }

            route("/alerts") {
                get {
                    val principal = call.requireAuth(auditLogger)
                    call.respond(HttpStatusCode.OK, service.listAlerts(principal))
                }
                post {
                    val principal = call.requireAuth(auditLogger)
                    val request = call.receive<SaveAlertRequestDto>()
                    call.respond(HttpStatusCode.Created, service.createAlert(principal, request))
                }
                delete("/{id}") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant d'alerte invalide.")
                    call.respond(HttpStatusCode.OK, service.deleteAlert(principal, id))
                }
            }

            route("/reports") {
                post {
                    val principal = call.requireAuth(auditLogger)
                    val request = call.receive<CreateReportRequestDto>()
                    call.respond(HttpStatusCode.Created, service.createReport(principal, request))
                }
                get {
                    val principal = call.requireAuth(auditLogger)
                    call.respond(HttpStatusCode.OK, service.listReports(principal))
                }
                post("/{id}/resolve") {
                    val principal = call.requireAuth(auditLogger, allowedRoles = setOf("ADMIN"))
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de signalement invalide.")
                    val request = call.receive<ResolveReportRequestDto>()
                    call.respond(HttpStatusCode.OK, service.resolveReport(principal, id, request))
                }
            }
        }
    }
}
