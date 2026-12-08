package com.madaimmo.backend

import com.madaimmo.backend.config.AppConfig
import com.madaimmo.backend.config.DatabaseConfig
import com.madaimmo.backend.config.DatabaseFactory
import com.madaimmo.backend.models.dto.HealthResponse
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers

@Testcontainers(disabledWithoutDocker = true)
class PostgresFlywayIntegrationTest {

    companion object {
        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer<*> = PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("madaimmo_test")
            .withUsername("madaimmo_test")
            .withPassword("madaimmo_test_pwd")
    }

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `ktor starts, runs flyway V1 to V6 migrations on real postgresql, and health endpoint returns UP`() {
        val config = AppConfig(
            environment = "integration-test",
            port = 8080,
            database = DatabaseConfig(
                jdbcUrl = postgres.jdbcUrl,
                driverClassName = postgres.driverClassName,
                username = postgres.username,
                password = postgres.password,
                maximumPoolSize = 4
            )
        )

        DatabaseFactory(config.database).use { factory ->
            factory.init()
            val health = factory.checkHealth()
            assertTrue(health.isHealthy, "PostgreSQL health should be true, error=${health.errorMessage}")
            assertEquals("6", health.flywayCurrentVersion)
            assertEquals("PHASE_3_POSTGRES_SCHEMA", health.schemaPhase)
        }

        testApplication {
            application {
                module(configOverride = config, skipDatabaseInit = false)
            }

            val rootHealth = client.get("/health")
            assertEquals(HttpStatusCode.OK, rootHealth.status)

            val apiHealth = client.get("/api/v1/health")
            assertEquals(HttpStatusCode.OK, apiHealth.status)

            val payload = json.decodeFromString<HealthResponse>(apiHealth.bodyAsText())
            assertEquals("UP", payload.status)
            assertEquals("UP", payload.database.status)
            assertEquals("6", payload.database.flywayVersion)
            assertEquals("PHASE_3_POSTGRES_SCHEMA", payload.database.schemaPhase)
            assertTrue(payload.database.product.contains("PostgreSQL", ignoreCase = true))
        }
    }
}
