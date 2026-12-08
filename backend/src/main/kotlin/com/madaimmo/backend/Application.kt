package com.madaimmo.backend

import com.madaimmo.backend.config.AppConfig
import com.madaimmo.backend.config.DatabaseFactory
import com.madaimmo.backend.config.DatabaseHealthChecker
import com.madaimmo.backend.config.DatabaseHealthStatus
import com.madaimmo.backend.config.configurePlugins
import com.madaimmo.backend.routes.registerHealthRoutes
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.netty.EngineMain
import io.ktor.server.routing.routing

fun main(args: Array<String>) {
    EngineMain.main(args)
}

fun Application.module(
    configOverride: AppConfig? = null,
    healthCheckerOverride: DatabaseHealthChecker? = null,
    skipDatabaseInit: Boolean = false
) {
    val appConfig = configOverride ?: AppConfig.fromEnvironment(environment)
    configurePlugins()

    val databaseFactory = if (!skipDatabaseInit) {
        DatabaseFactory(appConfig.database).also { factory ->
            factory.init()
            monitor.subscribe(ApplicationStopped) {
                factory.close()
            }
        }
    } else {
        null
    }

    val effectiveHealthChecker = healthCheckerOverride ?: databaseFactory ?: object : DatabaseHealthChecker {
        override fun checkHealth(): DatabaseHealthStatus = DatabaseHealthStatus(
            isHealthy = false,
            databaseProduct = "PostgreSQL",
            flywayCurrentVersion = null,
            schemaPhase = null,
            errorMessage = "Database initialization was skipped."
        )
    }

    routing {
        registerHealthRoutes(
            appConfig = appConfig,
            healthChecker = effectiveHealthChecker
        )
    }
}
