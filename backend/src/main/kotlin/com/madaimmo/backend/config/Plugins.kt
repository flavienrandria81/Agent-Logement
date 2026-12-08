package com.madaimmo.backend.config

import com.madaimmo.backend.models.dto.ApiErrorResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.response.respond
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import org.slf4j.event.Level

class BadRequestException(message: String) : RuntimeException(message)
class UnauthorizedException(message: String) : RuntimeException(message)
class ForbiddenException(message: String) : RuntimeException(message)
class NotFoundException(message: String) : RuntimeException(message)
class ConflictException(message: String) : RuntimeException(message)

fun Application.configurePlugins() {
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
        anyHost()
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
