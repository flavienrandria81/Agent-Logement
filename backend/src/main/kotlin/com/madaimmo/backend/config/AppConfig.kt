package com.madaimmo.backend.config

import io.ktor.server.application.ApplicationEnvironment

data class DatabaseConfig(
    val jdbcUrl: String,
    val driverClassName: String,
    val username: String,
    val password: String,
    val maximumPoolSize: Int
)

data class AppConfig(
    val environment: String,
    val port: Int,
    val database: DatabaseConfig
) {
    companion object {
        fun fromEnvironment(env: ApplicationEnvironment): AppConfig = fromConfig(env.config)

        fun fromConfig(config: io.ktor.server.config.ApplicationConfig): AppConfig {
            val port = config.propertyOrNull("ktor.deployment.port")?.getString()?.toIntOrNull() ?: 8080
            val environmentName = config.propertyOrNull("madaimmo.environment")?.getString() ?: "development"

            val dbConfig = DatabaseConfig(
                jdbcUrl = config.propertyOrNull("madaimmo.database.jdbcUrl")?.getString()
                    ?: "jdbc:postgresql://localhost:5432/madaimmo",
                driverClassName = config.propertyOrNull("madaimmo.database.driverClassName")?.getString()
                    ?: "org.postgresql.Driver",
                username = config.propertyOrNull("madaimmo.database.username")?.getString() ?: "madaimmo",
                password = config.propertyOrNull("madaimmo.database.password")?.getString() ?: "",
                maximumPoolSize = config.propertyOrNull("madaimmo.database.maximumPoolSize")?.getString()?.toIntOrNull() ?: 10
            )

            return AppConfig(
                environment = environmentName,
                port = port,
                database = dbConfig
            )
        }
    }
}
