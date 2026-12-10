package com.madaimmo.backend.config

import com.auth0.jwt.interfaces.Payload
import com.madaimmo.backend.models.dto.ApiErrorResponse
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.security.JwtService
import com.madaimmo.backend.security.RateLimitExceededException
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.Principal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.plugins.BadRequestException as KtorBadRequestException
import io.ktor.server.plugins.ContentTransformationException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.response.respond
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import org.slf4j.event.Level
import java.net.URI

class BadRequestException(message: String) : RuntimeException(message)
class UnauthorizedException(message: String) : RuntimeException(message)
class ForbiddenException(message: String) : RuntimeException(message)
class NotFoundException(message: String) : RuntimeException(message)
class ConflictException(message: String) : RuntimeException(message)

class MadaJwtPrincipal(
    val payload: Payload,
    val livePrincipal: AuthPrincipal? = null
) : Principal

fun Application.configurePlugins(
    appConfig: AppConfig = AppConfig(
        environment = "development",
        port = 8080,
        database = DatabaseConfig("", "", "", "", 2)
    ),
    jwtService: JwtService = JwtService(appConfig.jwt),
    activeUserValidator: ((Long) -> Boolean)? = null,
    livePrincipalResolver: ((Long) -> AuthPrincipal?)? = null
) {
    val logger = LoggerFactory.getLogger("MadaImmoPlugins")

    install(ContentNegotiation) {
        json(
            Json {
                prettyPrint = true
                isLenient = false
                ignoreUnknownKeys = true
                encodeDefaults = true
            }
        )
    }

    install(CallLogging) {
        level = Level.INFO
        filter { call -> call.request.path().startsWith("/api") || call.request.path() == "/health" }
    }

    install(CORS) {
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Patch)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)
        appConfig.corsAllowedOrigins.forEach { rawOrigin ->
            if (rawOrigin == "*" && !appConfig.environment.equals("production", ignoreCase = true)) {
                anyHost()
            } else if (rawOrigin != "*") {
                runCatching {
                    val uri = URI(rawOrigin)
                    val hostWithPort = if (uri.port > 0) "${uri.host}:${uri.port}" else uri.host
                    val scheme = uri.scheme ?: "http"
                    if (!hostWithPort.isNullOrBlank()) {
                        allowHost(hostWithPort, schemes = listOf(scheme))
                    }
                }
            }
        }
        if (!appConfig.environment.equals("production", ignoreCase = true)) {
            allowHost("localhost:8080", schemes = listOf("http", "https"))
            allowHost("10.0.2.2:8080", schemes = listOf("http"))
            allowHost("127.0.0.1:8080", schemes = listOf("http"))
        }
    }

    install(Authentication) {
        jwt("auth-jwt") {
            realm = "MadaImmo API"
            verifier(jwtService.verifier)
            validate { credential ->
                val userId = credential.payload.subject?.toLongOrNull() ?: return@validate null
                val email = credential.payload.getClaim("email").asString() ?: return@validate null
                val role = credential.payload.getClaim("role").asString() ?: return@validate null
                val isUserStillValid = activeUserValidator?.invoke(userId) ?: true
                if (!isUserStillValid || email.isBlank() || role.isBlank()) {
                    null
                } else {
                    val live = livePrincipalResolver?.invoke(userId)
                    MadaJwtPrincipal(credential.payload, live)
                }
            }
            challenge { _, _ ->
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiErrorResponse(
                        status = HttpStatusCode.Unauthorized.value,
                        error = "UNAUTHORIZED",
                        message = "Authentification requise : jeton d'accès absent, invalide ou expiré.",
                        path = call.request.path()
                    )
                )
            }
        }
    }

    install(StatusPages) {
        exception<BadRequestException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiErrorResponse(
                    status = HttpStatusCode.BadRequest.value,
                    error = "BAD_REQUEST",
                    message = cause.message ?: "Requête invalide.",
                    path = call.request.path()
                )
            )
        }
        exception<KtorBadRequestException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiErrorResponse(
                    status = HttpStatusCode.BadRequest.value,
                    error = "BAD_REQUEST",
                    message = cause.message ?: "Corps de requête JSON invalide.",
                    path = call.request.path()
                )
            )
        }
        exception<ContentTransformationException> { call, _ ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiErrorResponse(
                    status = HttpStatusCode.BadRequest.value,
                    error = "BAD_REQUEST",
                    message = "Format JSON de la requête invalide ou champs requis manquants.",
                    path = call.request.path()
                )
            )
        }
        exception<SerializationException> { call, _ ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiErrorResponse(
                    status = HttpStatusCode.BadRequest.value,
                    error = "BAD_REQUEST",
                    message = "Données JSON invalides.",
                    path = call.request.path()
                )
            )
        }
        exception<IllegalArgumentException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiErrorResponse(
                    status = HttpStatusCode.BadRequest.value,
                    error = "BAD_REQUEST",
                    message = cause.message ?: "Paramètre invalide.",
                    path = call.request.path()
                )
            )
        }
        exception<UnauthorizedException> { call, cause ->
            call.respond(
                HttpStatusCode.Unauthorized,
                ApiErrorResponse(
                    status = HttpStatusCode.Unauthorized.value,
                    error = "UNAUTHORIZED",
                    message = cause.message ?: "Authentification requise.",
                    path = call.request.path()
                )
            )
        }
        exception<ForbiddenException> { call, cause ->
            call.respond(
                HttpStatusCode.Forbidden,
                ApiErrorResponse(
                    status = HttpStatusCode.Forbidden.value,
                    error = "FORBIDDEN",
                    message = cause.message ?: "Accès refusé.",
                    path = call.request.path()
                )
            )
        }
        exception<NotFoundException> { call, cause ->
            call.respond(
                HttpStatusCode.NotFound,
                ApiErrorResponse(
                    status = HttpStatusCode.NotFound.value,
                    error = "NOT_FOUND",
                    message = cause.message ?: "Ressource introuvable.",
                    path = call.request.path()
                )
            )
        }
        exception<ConflictException> { call, cause ->
            call.respond(
                HttpStatusCode.Conflict,
                ApiErrorResponse(
                    status = HttpStatusCode.Conflict.value,
                    error = "CONFLICT",
                    message = cause.message ?: "Conflit d'état de la ressource.",
                    path = call.request.path()
                )
            )
        }
        exception<RateLimitExceededException> { call, cause ->
            call.response.headers.append(HttpHeaders.RetryAfter, cause.retryAfterSeconds.toString())
            call.respond(
                HttpStatusCode.TooManyRequests,
                ApiErrorResponse(
                    status = HttpStatusCode.TooManyRequests.value,
                    error = "RATE_LIMITED",
                    message = cause.message ?: "Trop de requêtes effectuées. Réessayez plus tard.",
                    path = call.request.path()
                )
            )
        }
        exception<Throwable> { call, cause ->
            logger.error("Unhandled exception on ${call.request.path()}", cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ApiErrorResponse(
                    status = HttpStatusCode.InternalServerError.value,
                    error = "INTERNAL_SERVER_ERROR",
                    message = "Une erreur interne est survenue sur le serveur.",
                    path = call.request.path()
                )
            )
        }
        status(HttpStatusCode.NotFound) { call, status ->
            call.respond(
                status,
                ApiErrorResponse(
                    status = status.value,
                    error = "ROUTE_NOT_FOUND",
                    message = "Endpoint introuvable : ${call.request.path()}",
                    path = call.request.path()
                )
            )
        }
    }
}
