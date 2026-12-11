package com.madaimmo.backend

import com.madaimmo.backend.config.AppConfig
import com.madaimmo.backend.config.DatabaseFactory
import com.madaimmo.backend.config.DatabaseHealthChecker
import com.madaimmo.backend.config.DatabaseHealthStatus
import com.madaimmo.backend.config.configurePlugins
import com.madaimmo.backend.routes.registerAuthAndUserRoutes
import com.madaimmo.backend.routes.registerFinanceRoutes
import com.madaimmo.backend.routes.registerHealthRoutes
import com.madaimmo.backend.routes.registerInteractionRoutes
import com.madaimmo.backend.routes.registerLegalGeoAnalyticsRoutes
import com.madaimmo.backend.routes.registerMediaRoutes
import com.madaimmo.backend.routes.registerPropertyRoutes
import com.madaimmo.backend.security.JwtService
import com.madaimmo.backend.security.PrivateFileStorage
import com.madaimmo.backend.security.SlidingWindowRateLimiter
import com.madaimmo.backend.services.BackendServices
import com.madaimmo.backend.services.ExposedAuthAndUserService
import com.madaimmo.backend.services.ExposedFinanceService
import com.madaimmo.backend.services.ExposedInteractionService
import com.madaimmo.backend.services.ExposedLegalGeoAnalyticsService
import com.madaimmo.backend.services.ExposedPropertyService
import com.madaimmo.backend.services.messaging.EmailNotificationService
import com.madaimmo.backend.services.messaging.MessagingGateway
import com.madaimmo.backend.services.messaging.PushNotificationService
import com.madaimmo.backend.services.messaging.SmsNotificationService
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.netty.EngineMain
import io.ktor.server.routing.routing
import java.util.concurrent.Executors

fun main(args: Array<String>) {
    EngineMain.main(args)
}

fun Application.module(
    configOverride: AppConfig? = null,
    healthCheckerOverride: DatabaseHealthChecker? = null,
    skipDatabaseInit: Boolean = false,
    servicesOverride: BackendServices? = null
) {
    val appConfig = configOverride ?: AppConfig.fromEnvironment(environment)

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

    val jwtService = JwtService(appConfig.jwt)
    val fileStorage = PrivateFileStorage(
        rootDirPath = appConfig.storage.uploadDir,
        maxFileSizeBytes = appConfig.storage.maxFileSizeBytes
    )
    val rateLimiter = SlidingWindowRateLimiter()
    val services = servicesOverride ?: databaseFactory?.let { factory ->
        val db = factory.init()
        val emailService = EmailNotificationService(appConfig.messaging.smtp)
        val smsService = SmsNotificationService(appConfig.messaging.sms)
        val pushService = PushNotificationService(appConfig.messaging.fcm)
        val messagingExecutor = Executors.newFixedThreadPool(2) { runnable ->
            Thread(runnable, "madaimmo-messaging").apply { isDaemon = true }
        }
        val messagingGateway = MessagingGateway(
            db = db,
            emailService = emailService,
            smsService = smsService,
            pushService = pushService,
            backgroundExecutor = messagingExecutor
        )
        monitor.subscribe(ApplicationStopped) {
            messagingGateway.close()
        }

        val authAndUserService = ExposedAuthAndUserService(
            db = db,
            jwtConfig = appConfig.jwt,
            jwtService = jwtService,
            fileStorage = fileStorage,
            messagingGateway = messagingGateway
        )
        val propertyService = ExposedPropertyService(
            db = db,
            auditLogger = authAndUserService,
            messagingGateway = messagingGateway
        )
        val interactionService = ExposedInteractionService(messagingGateway = messagingGateway)
        val financeService = ExposedFinanceService(messagingGateway = messagingGateway)
        val legalGeoAnalyticsService = ExposedLegalGeoAnalyticsService(
            fileStorage = fileStorage,
            propertyService = propertyService,
            interactionService = interactionService,
            financeService = financeService
        )
        BackendServices(
            authAndUserService = authAndUserService,
            propertyService = propertyService,
            interactionService = interactionService,
            financeService = financeService,
            legalGeoAnalyticsService = legalGeoAnalyticsService
        )
    }

    configurePlugins(
        appConfig = appConfig,
        jwtService = jwtService,
        activeUserValidator = { userId ->
            if (services == null) {
                true
            } else {
                services.authAndUserService.isUserActive(userId)
            }
        },
        livePrincipalResolver = { userId ->
            services?.authAndUserService?.resolveActivePrincipal(userId)
        }
    )

    routing {
        registerHealthRoutes(
            appConfig = appConfig,
            healthChecker = effectiveHealthChecker
        )
        if (services != null) {
            registerAuthAndUserRoutes(
                service = services.authAndUserService,
                rateLimiter = rateLimiter,
                rateLimitConfig = appConfig.rateLimit
            )
            registerMediaRoutes(fileStorage, services.authAndUserService)
            registerPropertyRoutes(services.propertyService, services.authAndUserService)
            registerInteractionRoutes(services.interactionService, services.authAndUserService)
            registerFinanceRoutes(services.financeService, services.authAndUserService)
            registerLegalGeoAnalyticsRoutes(services.legalGeoAnalyticsService, services.authAndUserService)
        }
    }
}
