package com.madaimmo.backend.routes

import com.madaimmo.backend.config.AppConfig
import com.madaimmo.backend.config.DatabaseHealthChecker
import com.madaimmo.backend.models.dto.DatabaseStatusDto
import com.madaimmo.backend.models.dto.HealthResponse
import com.madaimmo.backend.models.dto.MessagingChannelsStatusDto
import com.madaimmo.backend.models.dto.ServiceInfoResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route

fun Route.registerHealthRoutes(
    appConfig: AppConfig,
    healthChecker: DatabaseHealthChecker
) {
    get("/") {
        call.respond(
            HttpStatusCode.OK,
            ServiceInfoResponse(
                service = "MadaImmo Backend API",
                version = "0.1.0",
                environment = appConfig.environment
            )
        )
    }

    val healthHandler: suspend io.ktor.server.routing.RoutingContext.() -> Unit = {
        val dbHealth = healthChecker.checkHealth()
        val httpStatus = if (dbHealth.isHealthy) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable
        call.respond(
            httpStatus,
            HealthResponse(
                status = if (dbHealth.isHealthy) "UP" else "DEGRADED",
                service = "madaimmo-backend",
                environment = appConfig.environment,
                timestampMillis = System.currentTimeMillis(),
                database = DatabaseStatusDto(
                    status = if (dbHealth.isHealthy) "UP" else "DOWN",
                    product = dbHealth.databaseProduct,
                    flywayVersion = dbHealth.flywayCurrentVersion,
                    schemaPhase = dbHealth.schemaPhase,
                    error = dbHealth.errorMessage
                ),
                messaging = MessagingChannelsStatusDto(
                    smtpConfigured = appConfig.messaging.smtpConfigured,
                    fcmConfigured = appConfig.messaging.fcmConfigured,
                    smsConfigured = appConfig.messaging.smsConfigured
                )
            )
        )
    }

    get("/health", healthHandler)

    route("/api/v1") {
        get("/health", healthHandler)
    }
}
