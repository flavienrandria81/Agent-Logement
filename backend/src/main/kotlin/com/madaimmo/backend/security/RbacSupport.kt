package com.madaimmo.backend.security

import com.madaimmo.backend.config.ForbiddenException
import com.madaimmo.backend.config.MadaJwtPrincipal
import com.madaimmo.backend.config.UnauthorizedException
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authentication
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.userAgent

interface SecurityAuditLogger {
    fun log(
        userId: Long? = null,
        userEmail: String? = null,
        userRole: String? = null,
        action: String,
        resource: String,
        statusCode: Int,
        details: String,
        isThreat: Boolean,
        ipAddress: String? = null,
        userAgent: String? = null
    )
}

object NoOpSecurityAuditLogger : SecurityAuditLogger {
    override fun log(
        userId: Long?,
        userEmail: String?,
        userRole: String?,
        action: String,
        resource: String,
        statusCode: Int,
        details: String,
        isThreat: Boolean,
        ipAddress: String?,
        userAgent: String?
    ) = Unit
}

fun ApplicationCall.optionalAuthPrincipal(): AuthPrincipal? {
    val jwt = authentication.principal<MadaJwtPrincipal>() ?: return null
    jwt.livePrincipal?.let { return it }
    val userId = jwt.payload.subject?.toLongOrNull() ?: return null
    val email = jwt.payload.getClaim("email").asString() ?: return null
    val role = jwt.payload.getClaim("role").asString() ?: return null
    val status = jwt.payload.getClaim("status").asString() ?: "ACTIVE"
    return AuthPrincipal(
        userId = userId,
        email = email,
        role = role,
        accountStatus = status
    )
}

fun ApplicationCall.requireAuth(
    auditLogger: SecurityAuditLogger,
    allowedRoles: Set<String>? = null,
    requireActiveAccount: Boolean = false
): AuthPrincipal {
    val principal = optionalAuthPrincipal() ?: run {
        auditLogger.log(
            userId = null,
            userEmail = null,
            userRole = "ANONYMOUS",
            action = "UNAUTHENTICATED_${request.httpMethod.value}",
            resource = request.path(),
            statusCode = 401,
            details = "Requête non authentifiée sur ressource protégée.",
            isThreat = true,
            userAgent = request.userAgent()
        )
        throw UnauthorizedException("Authentification Bearer JWT requise.")
    }

    if (allowedRoles != null && principal.role !in allowedRoles) {
        auditLogger.log(
            userId = principal.userId,
            userEmail = principal.email,
            userRole = principal.role,
            action = "FORBIDDEN_ROLE_${request.httpMethod.value}",
            resource = request.path(),
            statusCode = 403,
            details = "Rôle '${principal.role}' refusé (requis: ${allowedRoles.joinToString()}).",
            isThreat = true,
            userAgent = request.userAgent()
        )
        throw ForbiddenException("Accès refusé pour le rôle ${principal.role}.")
    }

    if (requireActiveAccount && principal.accountStatus != "ACTIVE" && principal.role != "ADMIN") {
        auditLogger.log(
            userId = principal.userId,
            userEmail = principal.email,
            userRole = principal.role,
            action = "ACCOUNT_NOT_ACTIVE",
            resource = request.path(),
            statusCode = 403,
            details = "Compte non activé (statut=${principal.accountStatus}).",
            isThreat = true,
            userAgent = request.userAgent()
        )
        throw ForbiddenException("Votre compte n'est pas encore activé (statut : ${principal.accountStatus}).")
    }

    return principal
}
