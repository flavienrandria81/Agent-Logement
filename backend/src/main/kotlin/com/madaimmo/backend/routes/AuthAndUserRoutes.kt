package com.madaimmo.backend.routes

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.config.RateLimitConfig
import com.madaimmo.backend.models.dto.AdminChangeRoleRequestDto
import com.madaimmo.backend.models.dto.AdminCreateUserRequestDto
import com.madaimmo.backend.models.dto.AdminSuspendRequestDto
import com.madaimmo.backend.models.dto.ChangePasswordRequestDto
import com.madaimmo.backend.models.dto.EmailVerificationConfirmDto
import com.madaimmo.backend.models.dto.EmailVerificationRequestDto
import com.madaimmo.backend.models.dto.FcmTokenDeleteRequestDto
import com.madaimmo.backend.models.dto.FcmTokenRegisterRequestDto
import com.madaimmo.backend.models.dto.KycReviewRequestDto
import com.madaimmo.backend.models.dto.KycUploadRequestDto
import com.madaimmo.backend.models.dto.LoginRequestDto
import com.madaimmo.backend.models.dto.LogoutRequestDto
import com.madaimmo.backend.models.dto.MessageResponseDto
import com.madaimmo.backend.models.dto.PasswordResetConfirmDto
import com.madaimmo.backend.models.dto.PasswordResetRequestDto
import com.madaimmo.backend.models.dto.ProfileUpdateRequestDto
import com.madaimmo.backend.models.dto.RefreshTokenRequestDto
import com.madaimmo.backend.models.dto.RegisterRequestDto
import com.madaimmo.backend.security.RateLimitExceededException
import com.madaimmo.backend.security.RateLimitPolicy
import com.madaimmo.backend.security.SlidingWindowRateLimiter
import com.madaimmo.backend.security.optionalAuthPrincipal
import com.madaimmo.backend.security.requireAuth
import com.madaimmo.backend.services.AuthAndUserService
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.origin
import io.ktor.server.request.receive
import io.ktor.server.request.receiveNullable
import io.ktor.server.request.userAgent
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

fun Route.registerAuthAndUserRoutes(
    service: AuthAndUserService,
    rateLimiter: SlidingWindowRateLimiter = SlidingWindowRateLimiter(),
    rateLimitConfig: RateLimitConfig = RateLimitConfig()
) {
    fun enforceLimit(
        clientIp: String,
        userAgent: String?,
        resource: String,
        policy: RateLimitPolicy
    ) {
        try {
            rateLimiter.checkOrThrow(clientIp, policy)
        } catch (ex: RateLimitExceededException) {
            runCatching {
                service.log(
                    userId = null,
                    userEmail = null,
                    userRole = "ANONYMOUS",
                    action = "RATE_LIMIT_EXCEEDED_${policy.name}",
                    resource = resource,
                    statusCode = 429,
                    details = "Seuil anti-brute-force dépassé (${policy.maxRequests} req/${policy.windowMillis / 1000}s) depuis $clientIp.",
                    isThreat = true,
                    ipAddress = clientIp,
                    userAgent = userAgent
                )
            }
            throw ex
        }
    }

    route("/api/v1") {
        route("/auth") {
            post("/register") {
                enforceLimit(
                    clientIp = call.request.origin.remoteAddress,
                    userAgent = call.request.userAgent(),
                    resource = "/api/v1/auth/register",
                    policy = RateLimitPolicy("REGISTER", rateLimitConfig.registerMaxPerMinute, rateLimitConfig.windowMillis)
                )
                val request = call.receive<RegisterRequestDto>()
                val created = service.register(
                    request = request,
                    ipAddress = call.request.origin.remoteAddress,
                    userAgent = call.request.userAgent()
                )
                call.respond(HttpStatusCode.Created, created)
            }

            post("/login") {
                enforceLimit(
                    clientIp = call.request.origin.remoteAddress,
                    userAgent = call.request.userAgent(),
                    resource = "/api/v1/auth/login",
                    policy = RateLimitPolicy("LOGIN", rateLimitConfig.loginMaxPerMinute, rateLimitConfig.windowMillis)
                )
                val request = call.receive<LoginRequestDto>()
                val auth = service.login(
                    request = request,
                    ipAddress = call.request.origin.remoteAddress,
                    userAgent = call.request.userAgent()
                )
                call.respond(HttpStatusCode.OK, auth)
            }

            post("/refresh") {
                enforceLimit(
                    clientIp = call.request.origin.remoteAddress,
                    userAgent = call.request.userAgent(),
                    resource = "/api/v1/auth/refresh",
                    policy = RateLimitPolicy("REFRESH", rateLimitConfig.refreshMaxPerMinute, rateLimitConfig.windowMillis)
                )
                val request = call.receive<RefreshTokenRequestDto>()
                val auth = service.refresh(
                    request = request,
                    ipAddress = call.request.origin.remoteAddress,
                    userAgent = call.request.userAgent()
                )
                call.respond(HttpStatusCode.OK, auth)
            }

            post("/password-reset/request") {
                enforceLimit(
                    clientIp = call.request.origin.remoteAddress,
                    userAgent = call.request.userAgent(),
                    resource = "/api/v1/auth/password-reset/request",
                    policy = RateLimitPolicy("PWD_RESET_REQ", rateLimitConfig.passwordResetMaxPerMinute, rateLimitConfig.windowMillis)
                )
                val request = call.receive<PasswordResetRequestDto>()
                call.respond(HttpStatusCode.OK, service.requestPasswordReset(request))
            }

            post("/password-reset/confirm") {
                enforceLimit(
                    clientIp = call.request.origin.remoteAddress,
                    userAgent = call.request.userAgent(),
                    resource = "/api/v1/auth/password-reset/confirm",
                    policy = RateLimitPolicy("PWD_RESET_CONFIRM", rateLimitConfig.passwordResetMaxPerMinute, rateLimitConfig.windowMillis)
                )
                val request = call.receive<PasswordResetConfirmDto>()
                call.respond(HttpStatusCode.OK, service.resetPassword(request))
            }

            authenticate("auth-jwt", optional = true) {
                post("/verify-email/request") {
                    enforceLimit(
                        clientIp = call.request.origin.remoteAddress,
                        userAgent = call.request.userAgent(),
                        resource = "/api/v1/auth/verify-email/request",
                        policy = RateLimitPolicy("EMAIL_VERIFY_REQ", rateLimitConfig.passwordResetMaxPerMinute, rateLimitConfig.windowMillis)
                    )
                    val principal = call.optionalAuthPrincipal()
                    val request = call.receiveNullable<EmailVerificationRequestDto>() ?: EmailVerificationRequestDto()
                    call.respond(HttpStatusCode.OK, service.requestEmailVerification(principal, request))
                }
            }

            post("/verify-email/confirm") {
                enforceLimit(
                    clientIp = call.request.origin.remoteAddress,
                    userAgent = call.request.userAgent(),
                    resource = "/api/v1/auth/verify-email/confirm",
                    policy = RateLimitPolicy("EMAIL_VERIFY_CONFIRM", rateLimitConfig.passwordResetMaxPerMinute, rateLimitConfig.windowMillis)
                )
                val request = call.receive<EmailVerificationConfirmDto>()
                call.respond(HttpStatusCode.OK, service.confirmEmailVerification(request))
            }

            authenticate("auth-jwt", optional = true) {
                post("/logout") {
                    val principal = call.optionalAuthPrincipal()
                    val body = call.receiveNullable<LogoutRequestDto>()
                    service.logout(principal, body)
                    call.respond(HttpStatusCode.OK, MessageResponseDto("Déconnexion effectuée."))
                }
            }

            authenticate("auth-jwt") {
                post("/change-password") {
                    val principal = call.requireAuth(service)
                    val request = call.receive<ChangePasswordRequestDto>()
                    call.respond(HttpStatusCode.OK, service.changePassword(principal, request))
                }
            }
        }

        get("/agencies") {
            call.respond(HttpStatusCode.OK, service.listAgencies())
        }

        authenticate("auth-jwt") {
            get("/users/me") {
                val principal = call.requireAuth(service)
                call.respond(HttpStatusCode.OK, service.getProfile(principal))
            }

            put("/users/me") {
                val principal = call.requireAuth(service)
                val request = call.receive<ProfileUpdateRequestDto>()
                call.respond(HttpStatusCode.OK, service.updateProfile(principal, request))
            }

            post("/users/me/fcm-token") {
                val principal = call.requireAuth(service)
                val request = call.receive<FcmTokenRegisterRequestDto>()
                call.respond(HttpStatusCode.OK, service.registerFcmToken(principal, request))
            }

            delete("/users/me/fcm-token") {
                val principal = call.requireAuth(service)
                val request = call.receiveNullable<FcmTokenDeleteRequestDto>()
                call.respond(HttpStatusCode.OK, service.deleteFcmToken(principal, request))
            }

            get("/users/owners") {
                call.requireAuth(service, allowedRoles = setOf("AGENT", "ADMIN", "OWNER"))
                call.respond(HttpStatusCode.OK, service.listOwners())
            }

            post("/kyc/documents") {
                val principal = call.requireAuth(service)
                val request = call.receive<KycUploadRequestDto>()
                call.respond(HttpStatusCode.Created, service.submitKycDocument(principal, request))
            }

            get("/kyc/documents") {
                val principal = call.requireAuth(service)
                val targetUserId = call.request.queryParameters["userId"]?.toLongOrNull()
                call.respond(HttpStatusCode.OK, service.listKycDocuments(principal, targetUserId))
            }

            get("/kyc/documents/{id}/download") {
                val principal = call.requireAuth(service)
                val docId = call.parameters["id"]?.toLongOrNull()
                    ?: throw BadRequestException("Identifiant document invalide.")
                val file = service.downloadKycDocument(principal, docId)
                call.response.header(
                    HttpHeaders.ContentDisposition,
                    ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, file.fileName).toString()
                )
                call.respondBytes(file.bytes, ContentType.parse(file.mimeType), HttpStatusCode.OK)
            }

            route("/admin") {
                get("/users") {
                    val principal = call.requireAuth(service, allowedRoles = setOf("ADMIN"))
                    call.respond(HttpStatusCode.OK, service.listUsers(principal))
                }

                post("/users") {
                    val principal = call.requireAuth(service, allowedRoles = setOf("ADMIN"))
                    val request = call.receive<AdminCreateUserRequestDto>()
                    call.respond(HttpStatusCode.Created, service.adminCreateUser(principal, request))
                }

                post("/users/{id}/approve") {
                    val principal = call.requireAuth(service, allowedRoles = setOf("ADMIN"))
                    val targetId = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant utilisateur invalide.")
                    call.respond(HttpStatusCode.OK, service.adminApproveUser(principal, targetId))
                }

                post("/users/{id}/reject") {
                    val principal = call.requireAuth(service, allowedRoles = setOf("ADMIN"))
                    val targetId = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant utilisateur invalide.")
                    call.respond(HttpStatusCode.OK, service.adminRejectUser(principal, targetId))
                }

                patch("/users/{id}/role") {
                    val principal = call.requireAuth(service, allowedRoles = setOf("ADMIN"))
                    val targetId = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant utilisateur invalide.")
                    val request = call.receive<AdminChangeRoleRequestDto>()
                    call.respond(HttpStatusCode.OK, service.adminChangeUserRole(principal, targetId, request))
                }

                patch("/users/{id}/suspend") {
                    val principal = call.requireAuth(service, allowedRoles = setOf("ADMIN"))
                    val targetId = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant utilisateur invalide.")
                    val request = call.receive<AdminSuspendRequestDto>()
                    call.respond(HttpStatusCode.OK, service.adminSetSuspended(principal, targetId, request))
                }

                delete("/users/{id}") {
                    val principal = call.requireAuth(service, allowedRoles = setOf("ADMIN"))
                    val targetId = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant utilisateur invalide.")
                    call.respond(HttpStatusCode.OK, service.adminDeleteUser(principal, targetId))
                }

                post("/kyc/documents/{id}/review") {
                    val principal = call.requireAuth(service, allowedRoles = setOf("ADMIN"))
                    val docId = call.parameters["id"]?.toLongOrNull()
                        ?: throw BadRequestException("Identifiant document KYC invalide.")
                    val request = call.receive<KycReviewRequestDto>()
                    call.respond(HttpStatusCode.OK, service.reviewKycDocument(principal, docId, request))
                }

                get("/kyc/logs") {
                    val principal = call.requireAuth(service, allowedRoles = setOf("ADMIN"))
                    val targetUserId = call.request.queryParameters["userId"]?.toLongOrNull()
                    call.respond(HttpStatusCode.OK, service.listIdentityReviewLogs(principal, targetUserId))
                }

                get("/security-logs") {
                    val principal = call.requireAuth(service, allowedRoles = setOf("ADMIN"))
                    val threatsOnly = call.request.queryParameters["threatsOnly"]?.toBooleanStrictOrNull() ?: false
                    val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 100
                    call.respond(HttpStatusCode.OK, service.listSecurityLogs(principal, threatsOnly, limit))
                }

                get("/notification-logs") {
                    val principal = call.requireAuth(service, allowedRoles = setOf("ADMIN"))
                    val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 100
                    call.respond(HttpStatusCode.OK, service.listNotificationDeliveryLogs(principal, limit))
                }
            }
        }
    }
}
