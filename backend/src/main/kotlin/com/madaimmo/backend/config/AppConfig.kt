package com.madaimmo.backend.config

import io.ktor.server.application.ApplicationEnvironment
import org.slf4j.LoggerFactory
import java.security.SecureRandom
import java.util.Base64

data class DatabaseConfig(
    val jdbcUrl: String,
    val driverClassName: String,
    val username: String,
    val password: String,
    val maximumPoolSize: Int
)

data class JwtConfig(
    val secret: String = generateEphemeralDevSecret(),
    val issuer: String = "madaimmo-backend",
    val audience: String = "madaimmo-clients",
    val accessTtlMinutes: Long = 60L,
    val refreshTtlDays: Long = 30L
) {
    companion object {
        fun generateEphemeralDevSecret(): String {
            val bytes = ByteArray(48)
            SecureRandom().nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }
}

data class StorageConfig(
    val uploadDir: String = "./backend/storage",
    val maxFileSizeBytes: Long = 15L * 1024L * 1024L
)

data class RateLimitConfig(
    val loginMaxPerMinute: Int = 15,
    val registerMaxPerMinute: Int = 10,
    val refreshMaxPerMinute: Int = 30,
    val passwordResetMaxPerMinute: Int = 10,
    val windowMillis: Long = 60_000L
)

data class ExternalMessagingConfig(
    val smtpConfigured: Boolean = false,
    val fcmConfigured: Boolean = false,
    val smsConfigured: Boolean = false
)

data class AppConfig(
    val environment: String,
    val port: Int,
    val database: DatabaseConfig,
    val jwt: JwtConfig = JwtConfig(),
    val storage: StorageConfig = StorageConfig(),
    val corsAllowedOrigins: List<String> = listOf("http://localhost:8080", "http://10.0.2.2:8080"),
    val rateLimit: RateLimitConfig = RateLimitConfig(),
    val messaging: ExternalMessagingConfig = ExternalMessagingConfig()
) {
    companion object {
        private val logger = LoggerFactory.getLogger(AppConfig::class.java)

        fun fromEnvironment(env: ApplicationEnvironment): AppConfig = fromConfig(env.config)

        fun fromConfig(config: io.ktor.server.config.ApplicationConfig): AppConfig {
            val port = config.propertyOrNull("ktor.deployment.port")?.getString()?.toIntOrNull() ?: 8080
            val environmentName = config.propertyOrNull("madaimmo.environment")?.getString()?.trim().orEmpty()
                .ifBlank { "development" }

            val dbConfig = DatabaseConfig(
                jdbcUrl = config.propertyOrNull("madaimmo.database.jdbcUrl")?.getString()
                    ?: "jdbc:postgresql://localhost:5432/madaimmo",
                driverClassName = config.propertyOrNull("madaimmo.database.driverClassName")?.getString()
                    ?: "org.postgresql.Driver",
                username = config.propertyOrNull("madaimmo.database.username")?.getString() ?: "madaimmo",
                password = config.propertyOrNull("madaimmo.database.password")?.getString() ?: "",
                maximumPoolSize = config.propertyOrNull("madaimmo.database.maximumPoolSize")?.getString()?.toIntOrNull() ?: 10
            )

            val rawSecret = config.propertyOrNull("madaimmo.jwt.secret")?.getString()?.trim().orEmpty()
            val isPlaceholderSecret = rawSecret.isBlank() ||
                rawSecret.startsWith("change_me", ignoreCase = true) ||
                rawSecret.length < 32

            val effectiveSecret = if (isPlaceholderSecret) {
                if (environmentName.equals("production", ignoreCase = true)) {
                    throw IllegalStateException(
                        "JWT_SECRET must be provided in production with at least 32 characters and must not be a placeholder."
                    )
                }
                logger.warn(
                    "JWT_SECRET is missing or placeholder in environment '{}'; using an ephemeral per-process CSPRNG secret.",
                    environmentName
                )
                JwtConfig.generateEphemeralDevSecret()
            } else {
                rawSecret
            }

            val jwtConfig = JwtConfig(
                secret = effectiveSecret,
                issuer = config.propertyOrNull("madaimmo.jwt.issuer")?.getString()?.ifBlank { "madaimmo-backend" }
                    ?: "madaimmo-backend",
                audience = config.propertyOrNull("madaimmo.jwt.audience")?.getString()?.ifBlank { "madaimmo-clients" }
                    ?: "madaimmo-clients",
                accessTtlMinutes = config.propertyOrNull("madaimmo.jwt.accessTtlMinutes")?.getString()?.toLongOrNull()
                    ?.coerceIn(5L, 1440L) ?: 60L,
                refreshTtlDays = config.propertyOrNull("madaimmo.jwt.refreshTtlDays")?.getString()?.toLongOrNull()
                    ?.coerceIn(1L, 90L) ?: 30L
            )

            val storageConfig = StorageConfig(
                uploadDir = config.propertyOrNull("madaimmo.storage.uploadDir")?.getString()?.ifBlank { "./backend/storage" }
                    ?: "./backend/storage",
                maxFileSizeBytes = config.propertyOrNull("madaimmo.storage.maxFileSizeBytes")?.getString()?.toLongOrNull()
                    ?.coerceAtLeast(1024L) ?: (15L * 1024L * 1024L)
            )

            val rawOrigins = config.propertyOrNull("madaimmo.cors.allowedOrigins")?.getString().orEmpty()
            val allowedOrigins = rawOrigins.split(',')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .ifEmpty { listOf("http://localhost:8080", "http://10.0.2.2:8080") }

            val messagingConfig = ExternalMessagingConfig(
                smtpConfigured = !System.getenv("SMTP_HOST").isNullOrBlank() &&
                    !System.getenv("SMTP_FROM").isNullOrBlank(),
                fcmConfigured = !System.getenv("FCM_CREDENTIALS_PATH").isNullOrBlank(),
                smsConfigured = !System.getenv("SMS_API_KEY").isNullOrBlank()
            )

            return AppConfig(
                environment = environmentName,
                port = port,
                database = dbConfig,
                jwt = jwtConfig,
                storage = storageConfig,
                corsAllowedOrigins = allowedOrigins,
                messaging = messagingConfig
            )
        }
    }
}
