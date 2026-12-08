package com.madaimmo.backend.config

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
import org.slf4j.LoggerFactory

data class DatabaseHealthStatus(
    val isHealthy: Boolean,
    val databaseProduct: String,
    val flywayCurrentVersion: String?,
    val schemaPhase: String?,
    val errorMessage: String? = null
)

interface DatabaseHealthChecker {
    fun checkHealth(): DatabaseHealthStatus
}

class DatabaseFactory(private val config: DatabaseConfig) : DatabaseHealthChecker, AutoCloseable {
    private val logger = LoggerFactory.getLogger(DatabaseFactory::class.java)

    @Volatile
    private var dataSource: HikariDataSource? = null

    @Volatile
    private var database: Database? = null

    fun init(): Database {
        val existingDb = database
        if (existingDb != null) return existingDb

        val hikariConfig = HikariConfig().apply {
            jdbcUrl = config.jdbcUrl
            driverClassName = config.driverClassName
            username = config.username
            password = config.password
            maximumPoolSize = config.maximumPoolSize
            isAutoCommit = false
            transactionIsolation = "TRANSACTION_REPEATABLE_READ"
            validate()
        }

        val ds = HikariDataSource(hikariConfig)
        dataSource = ds

        logger.info("Running Flyway migrations against PostgreSQL (${config.jdbcUrl})...")
        val flywayResult = Flyway.configure()
            .dataSource(ds)
            .locations("classpath:db/migration")
            .baselineOnMigrate(true)
            .load()
            .migrate()

        logger.info("Flyway applied ${flywayResult.migrationsExecuted} migration(s).")

        val db = Database.connect(ds)
        database = db
        return db
    }

    override fun checkHealth(): DatabaseHealthStatus {
        val ds = dataSource ?: return DatabaseHealthStatus(
            isHealthy = false,
            databaseProduct = "PostgreSQL",
            flywayCurrentVersion = null,
            schemaPhase = null,
            errorMessage = "Database connection pool is not initialized."
        )

        return try {
            val db = database ?: Database.connect(ds)
            var pingOk = false
            var productVersion = "PostgreSQL"
            var schemaPhase: String? = null

            transaction(db) {
                val conn = TransactionManager.current().connection
                conn.prepareStatement("SELECT version()", false).executeQuery().use { rs ->
                    if (rs.next()) {
                        productVersion = rs.getString(1) ?: "PostgreSQL"
                    }
                }
                conn.prepareStatement(
                    "SELECT schema_phase FROM backend_bootstrap_metadata WHERE id = 1",
                    false
                ).executeQuery().use { rs ->
                    if (rs.next()) {
                        schemaPhase = rs.getString(1)
                    }
                }
                pingOk = true
            }

            val flywayInfo = Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .load()
                .info()
                .current()
                ?.version
                ?.version

            DatabaseHealthStatus(
                isHealthy = pingOk,
                databaseProduct = productVersion,
                flywayCurrentVersion = flywayInfo,
                schemaPhase = schemaPhase
            )
        } catch (ex: Exception) {
            logger.error("PostgreSQL health check failed", ex)
            DatabaseHealthStatus(
                isHealthy = false,
                databaseProduct = "PostgreSQL",
                flywayCurrentVersion = null,
                schemaPhase = null,
                errorMessage = ex.message ?: "Database connectivity error"
            )
        }
    }

    override fun close() {
        dataSource?.close()
        dataSource = null
        database = null
    }
}
