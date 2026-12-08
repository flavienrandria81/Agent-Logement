package com.madaimmo.backend

import com.madaimmo.backend.config.AppConfig
import com.madaimmo.backend.config.DatabaseConfig
import com.madaimmo.backend.models.dto.ApiErrorResponse
import com.madaimmo.backend.models.dto.HealthResponse
import com.madaimmo.backend.models.dto.ServiceInfoResponse
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ServerBootstrapTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun testConfig(): AppConfig = AppConfig(
        environment = "test",
        port = 8080,
        database = DatabaseConfig(
            jdbcUrl = "jdbc:postgresql://localhost:5432/madaimmo",
            driverClassName = "org.postgresql.Driver",
            username = "madaimmo",
            password = "test_password",
            maximumPoolSize = 2
        )
    )

    @Test
    fun `application conf loads default port 8080 and postgresql settings`() {
        val rawConfig = ApplicationConfig("application.conf")
        val loaded = AppConfig.fromConfig(rawConfig)
        assertEquals(8080, loaded.port)
        assertEquals("org.postgresql.Driver", loaded.database.driverClassName)
        assertTrue(loaded.database.jdbcUrl.startsWith("jdbc:postgresql://"))
    }

    @Test
    fun `root endpoint returns service metadata when server starts`() = testApplication {
        application {
            module(configOverride = testConfig(), skipDatabaseInit = true)
        }

        val response = client.get("/")
        assertEquals(HttpStatusCode.OK, response.status)

        val payload = json.decodeFromString<ServiceInfoResponse>(response.bodyAsText())
        assertEquals("MadaImmo Backend API", payload.service)
        assertEquals("/api/v1", payload.apiBase)
        assertEquals("test", payload.environment)
    }

    @Test
    fun `health endpoint returns 503 when database is not initialized`() = testApplication {
        application {
            module(configOverride = testConfig(), skipDatabaseInit = true)
        }

        val response = client.get("/api/v1/health")
        assertEquals(HttpStatusCode.ServiceUnavailable, response.status)

        val payload = json.decodeFromString<HealthResponse>(response.bodyAsText())
        assertEquals("DEGRADED", payload.status)
        assertEquals("DOWN", payload.database.status)
    }

    @Test
    fun `unknown route returns standardized json 404 error`() = testApplication {
        application {
            module(configOverride = testConfig(), skipDatabaseInit = true)
        }

        val response = client.get("/api/v1/nonexistent")
        assertEquals(HttpStatusCode.NotFound, response.status)

        val error = json.decodeFromString<ApiErrorResponse>(response.bodyAsText())
        assertEquals(404, error.status)
        assertEquals("ROUTE_NOT_FOUND", error.error)
        assertEquals("/api/v1/nonexistent", error.path)
    }
}
