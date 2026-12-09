package com.madaimmo.backend.routes

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.models.dto.CreateContractRequestDto
import com.madaimmo.backend.models.dto.PayCommissionRequestDto
import com.madaimmo.backend.models.dto.RejectPaymentRequestDto
import com.madaimmo.backend.models.dto.SubmitPaymentRequestDto
import com.madaimmo.backend.models.dto.UpdateCommissionConfigRequestDto
import com.madaimmo.backend.models.dto.UpdateContractStatusRequestDto
import com.madaimmo.backend.models.dto.ValidateCommissionRequestDto
import com.madaimmo.backend.security.SecurityAuditLogger
import com.madaimmo.backend.security.requireAuth
import com.madaimmo.backend.services.FinanceService
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Route.registerFinanceRoutes(
    service: FinanceService,
    auditLogger: SecurityAuditLogger
) {
    route("/api/v1") {
        authenticate("auth-jwt") {
            route("/contracts") {
                get {
                    val principal = call.requireAuth(auditLogger)
                    call.respond(HttpStatusCode.OK, service.listContracts(principal))
                }
                post {
                    val principal = call.requireAuth(
                        auditLogger = auditLogger,
                        allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                        requireActiveAccount = true
                    )
                    val request = call.receive<CreateContractRequestDto>()
                    call.respond(HttpStatusCode.Created, service.createContract(principal, request))
                }
                get("/{id}/events") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de contrat invalide.")
                    call.respond(HttpStatusCode.OK, service.getContractEvents(principal, id))
                }
                post("/{id}/confirm") {
                    val principal = call.requireAuth(auditLogger)
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de contrat invalide.")
                    call.respond(HttpStatusCode.OK, service.clientConfirmContract(principal, id))
                }
                patch("/{id}/status") {
                    val principal = call.requireAuth(
                        auditLogger = auditLogger,
                        allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                        requireActiveAccount = true
                    )
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de contrat invalide.")
                    val request = call.receive<UpdateContractStatusRequestDto>()
                    call.respond(HttpStatusCode.OK, service.updateContractStatus(principal, id, request))
                }
            }

            get("/rent-schedules") {
                val principal = call.requireAuth(auditLogger)
                call.respond(HttpStatusCode.OK, service.listRentSchedules(principal))
            }

            route("/payments") {
                get {
                    val principal = call.requireAuth(auditLogger)
                    call.respond(HttpStatusCode.OK, service.listPayments(principal))
                }
                post {
                    val principal = call.requireAuth(auditLogger)
                    val request = call.receive<SubmitPaymentRequestDto>()
                    call.respond(HttpStatusCode.Created, service.submitPayment(principal, request))
                }
                post("/{id}/confirm") {
                    val principal = call.requireAuth(
                        auditLogger = auditLogger,
                        allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                        requireActiveAccount = true
                    )
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de transaction invalide.")
                    call.respond(HttpStatusCode.OK, service.confirmPayment(principal, id))
                }
                post("/{id}/reject") {
                    val principal = call.requireAuth(
                        auditLogger = auditLogger,
                        allowedRoles = setOf("OWNER", "AGENT", "ADMIN"),
                        requireActiveAccount = true
                    )
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de transaction invalide.")
                    val request = call.receive<RejectPaymentRequestDto>()
                    call.respond(HttpStatusCode.OK, service.rejectPayment(principal, id, request))
                }
            }

            get("/receipts") {
                val principal = call.requireAuth(auditLogger)
                call.respond(HttpStatusCode.OK, service.listReceipts(principal))
            }

            get("/financial-audit-logs") {
                val principal = call.requireAuth(auditLogger)
                call.respond(HttpStatusCode.OK, service.listFinancialAuditLogs(principal))
            }

            route("/commissions") {
                get("/config") {
                    call.requireAuth(auditLogger)
                    call.respond(HttpStatusCode.OK, service.getCommissionConfig())
                }
                put("/config") {
                    val principal = call.requireAuth(auditLogger, allowedRoles = setOf("ADMIN"))
                    val request = call.receive<UpdateCommissionConfigRequestDto>()
                    call.respond(HttpStatusCode.OK, service.updateCommissionConfig(principal, request))
                }
                get {
                    val principal = call.requireAuth(
                        auditLogger = auditLogger,
                        allowedRoles = setOf("OWNER", "AGENT", "ADMIN")
                    )
                    call.respond(HttpStatusCode.OK, service.listCommissions(principal))
                }
                post("/{id}/validate") {
                    val principal = call.requireAuth(auditLogger, allowedRoles = setOf("ADMIN"))
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de commission invalide.")
                    val request = call.receive<ValidateCommissionRequestDto>()
                    call.respond(HttpStatusCode.OK, service.validateCommission(principal, id, request))
                }
                post("/{id}/pay") {
                    val principal = call.requireAuth(auditLogger, allowedRoles = setOf("ADMIN"))
                    val id = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant de commission invalide.")
                    val request = call.receive<PayCommissionRequestDto>()
                    call.respond(HttpStatusCode.OK, service.payCommission(principal, id, request))
                }
            }
        }
    }
}
