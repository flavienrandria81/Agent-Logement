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

data class SmtpConfig(
    val host: String = "",
    val port: Int = 587,
    val user: String = "",
    val password: String = "",
    val from: String = "",
    val startTls: Boolean = true,
    val ssl: Boolean = false,
    val timeoutMs: Int = 10_000
) {
    val isConfigured: Boolean
        get() = host.isNotBlank() && from.isNotBlank()
}

data class SmsConfig(
    val providerUrl: String = "https://messaging.mapi.mg/api",
    val apiKey: String = "",
    val timeoutMs: Long = 10_000L
) {
    val isConfigured: Boolean
        get() = providerUrl.isNotBlank() && apiKey.isNotBlank()
}

data class FcmConfig(
    val credentialsPath: String = ""
) {
    val isConfigured: Boolean
        get() = credentialsPath.isNotBlank() &&
            java.io.File(credentialsPath).let { it.exists() && it.isFile && it.canRead() }
}

data class ExternalMessagingConfig(
    val smtpConfigured: Boolean = false,
    val fcmConfigured: Boolean = false,
    val smsConfigured: Boolean = false,
    val smtp: SmtpConfig = SmtpConfig(),
    val sms: SmsConfig = SmsConfig(),
    val fcm: FcmConfig = FcmConfig()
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

            val smtpHost = config.propertyOrNull("madaimmo.messaging.smtp.host")?.getString()?.trim()
                ?.ifBlank { null } ?: System.getenv("SMTP_HOST")?.trim().orEmpty()
            val smtpPort = config.propertyOrNull("madaimmo.messaging.smtp.port")?.getString()?.trim()?.toIntOrNull()
                ?: System.getenv("SMTP_PORT")?.trim()?.toIntOrNull()
                ?: 587
            val smtpUser = config.propertyOrNull("madaimmo.messaging.smtp.user")?.getString()?.trim()
                ?.ifBlank { null } ?: System.getenv("SMTP_USER")?.trim().orEmpty()
            val smtpPassword = config.propertyOrNull("madaimmo.messaging.smtp.password")?.getString()
                ?.ifBlank { null } ?: System.getenv("SMTP_PASSWORD").orEmpty()
            val smtpFrom = config.propertyOrNull("madaimmo.messaging.smtp.from")?.getString()?.trim()
                ?.ifBlank { null } ?: System.getenv("SMTP_FROM")?.trim().orEmpty()
            val smtpStartTls = config.propertyOrNull("madaimmo.messaging.smtp.startTls")?.getString()?.trim()
                ?.toBooleanStrictOrNull()
                ?: System.getenv("SMTP_STARTTLS")?.trim()?.toBooleanStrictOrNull()
                ?: (smtpPort != 465)
            val smtpSsl = config.propertyOrNull("madaimmo.messaging.smtp.ssl")?.getString()?.trim()
                ?.toBooleanStrictOrNull()
                ?: System.getenv("SMTP_SSL")?.trim()?.toBooleanStrictOrNull()
                ?: (smtpPort == 465)
            val smtpTimeoutMs = (config.propertyOrNull("madaimmo.messaging.smtp.timeoutMs")?.getString()?.trim()?.toIntOrNull()
                ?: System.getenv("SMTP_TIMEOUT_MS")?.trim()?.toIntOrNull()
                ?: 10_000).coerceIn(2_000, 30_000)

            val smtpConfig = SmtpConfig(
                host = smtpHost,
                port = smtpPort,
                user = smtpUser,
                password = smtpPassword,
                from = smtpFrom,
                startTls = smtpStartTls,
                ssl = smtpSsl,
                timeoutMs = smtpTimeoutMs
            )

            val smsProviderUrl = config.propertyOrNull("madaimmo.messaging.sms.providerUrl")?.getString()?.trim()
                ?.ifBlank { null }
                ?: System.getenv("SMS_PROVIDER_URL")?.trim()?.ifBlank { null }
                ?: "https://messaging.mapi.mg/api"
            val smsApiKey = config.propertyOrNull("madaimmo.messaging.sms.apiKey")?.getString()?.trim()
                ?.ifBlank { null }
                ?: System.getenv("SMS_API_KEY")?.trim().orEmpty()
            val smsTimeoutMs = (config.propertyOrNull("madaimmo.messaging.sms.timeoutMs")?.getString()?.trim()?.toLongOrNull()
                ?: System.getenv("SMS_TIMEOUT_MS")?.trim()?.toLongOrNull()
                ?: 10_000L).coerceIn(2_000L, 30_000L)
            val smsConfig = SmsConfig(
                providerUrl = smsProviderUrl.trimEnd('/'),
                apiKey = smsApiKey,
                timeoutMs = smsTimeoutMs
            )

            val fcmPath = config.propertyOrNull("madaimmo.messaging.fcm.credentialsPath")?.getString()?.trim()
                ?.ifBlank { null }
                ?: System.getenv("FCM_CREDENTIALS_PATH")?.trim().orEmpty()
            val fcmConfig = FcmConfig(credentialsPath = fcmPath)

            val messagingConfig = ExternalMessagingConfig(
                smtpConfigured = smtpConfig.isConfigured,
                fcmConfigured = fcmConfig.isConfigured,
                smsConfigured = smsConfig.isConfigured,
                smtp = smtpConfig,
                sms = smsConfig,
                fcm = fcmConfig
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
