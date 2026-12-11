package com.madaimmo.backend

import com.madaimmo.backend.config.DatabaseConfig
import com.madaimmo.backend.config.DatabaseFactory
import com.madaimmo.backend.db.tables.BackendBootstrapMetadataTable
import com.madaimmo.backend.db.tables.CommissionConfigTable
import com.madaimmo.backend.db.tables.DocumentCategoriesTable
import com.madaimmo.backend.db.tables.GeoSyncMetadataTable
import com.madaimmo.backend.db.tables.PropertiesTable
import com.madaimmo.backend.db.tables.SchemaRegistry
import com.madaimmo.backend.db.tables.UsersTable
import java.math.BigDecimal
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import java.time.OffsetDateTime
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers

@Testcontainers(disabledWithoutDocker = true)
class PostgresSchemaIntegrityTest {

    companion object {
        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer<*> = PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("madaimmo_schema_test")
            .withUsername("madaimmo_test")
            .withPassword("madaimmo_test_pwd")

        @BeforeAll
        @JvmStatic
        fun runMigrations() {
            DatabaseFactory(
                DatabaseConfig(
                    jdbcUrl = postgres.jdbcUrl,
                    driverClassName = postgres.driverClassName,
                    username = postgres.username,
                    password = postgres.password,
                    maximumPoolSize = 4
                )
            ).use { factory ->
                factory.init()
            }
        }
    }

    private fun openConn(): Connection =
        DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password)

    private fun execSql(conn: Connection, sql: String) {
        conn.createStatement().use { it.execute(sql) }
    }

    private fun queryLong(conn: Connection, sql: String): Long {
        conn.createStatement().use { st ->
            st.executeQuery(sql).use { rs ->
                assertTrue(rs.next(), "Expected result row for: $sql")
                return rs.getLong(1)
            }
        }
    }

    @Test
    fun `flyway V1 to V8 ran cleanly without duplicates and created 44 tables plus 3 views`() {
        openConn().use { conn ->
            assertEquals(8L, queryLong(conn, "SELECT COUNT(*) FROM flyway_schema_history WHERE success = TRUE"))
            assertEquals(0L, queryLong(conn, "SELECT COUNT(*) FROM flyway_schema_history WHERE success = FALSE"))
            assertEquals(
                8L,
                queryLong(conn, "SELECT COUNT(DISTINCT version) FROM flyway_schema_history WHERE version IN ('1','2','3','4','5','6','7','8')")
            )
            assertEquals(
                44L,
                queryLong(
                    conn,
                    """
                    SELECT COUNT(*) FROM information_schema.tables
                    WHERE table_schema = 'public'
                      AND table_type = 'BASE TABLE'
                      AND table_name <> 'flyway_schema_history'
                    """.trimIndent()
                )
            )
            assertEquals(
                44L,
                queryLong(
                    conn,
                    """
                    SELECT COUNT(*) FROM information_schema.table_constraints
                    WHERE table_schema = 'public'
                      AND constraint_type = 'PRIMARY KEY'
                      AND table_name <> 'flyway_schema_history'
                    """.trimIndent()
                )
            )
            assertEquals(1L, queryLong(conn, "SELECT COUNT(*) FROM commission_config WHERE id = 1"))
            assertEquals(13L, queryLong(conn, "SELECT COUNT(*) FROM document_categories"))
            assertEquals(1L, queryLong(conn, "SELECT COUNT(*) FROM geo_sync_metadata WHERE id = 1"))
            assertEquals(
                3L,
                queryLong(
                    conn,
                    """
                    SELECT COUNT(*) FROM information_schema.views
                    WHERE table_schema = 'public'
                      AND table_name IN ('v_finalized_transactions_summary', 'v_property_lifecycle_stats', 'v_agent_commission_summary')
                    """.trimIndent()
                )
            )
        }
    }

    @Test
    fun `all 44 exposed tables match postgresql information_schema tables, columns, DATE types, nullabilities, FKs, ON DELETE and triggers`() {
        openConn().use { conn ->
            SchemaRegistry.allTables.forEach { table ->
                val actualCols = mutableMapOf<String, Triple<Boolean, String, String?>>()
                val ps = conn.prepareStatement(
                    """
                    SELECT column_name, is_nullable, data_type, column_default
                    FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = ?
                    """.trimIndent()
                )
                ps.setString(1, table.tableName)
                ps.executeQuery().use { rs ->
                    while (rs.next()) {
                        actualCols[rs.getString("column_name")] = Triple(
                            rs.getString("is_nullable") == "YES",
                            rs.getString("data_type"),
                            rs.getString("column_default")
                        )
                    }
                }
                assertTrue(actualCols.isNotEmpty(), "Missing PostgreSQL table: ${table.tableName}")
                assertEquals(
                    table.columns.map { it.name }.toSet(),
                    actualCols.keys,
                    "Column set mismatch on table ${table.tableName}"
                )
                table.columns.forEach { col ->
                    assertEquals(
                        col.columnType.nullable,
                        actualCols[col.name]?.first,
                        "Nullability mismatch on ${table.tableName}.${col.name}"
                    )
                }
            }

            // DATE columns verification
            listOf(
                "property_contracts" to "start_date",
                "property_contracts" to "end_date",
                "visit_requests" to "requested_date",
                "rent_schedules" to "due_date"
            ).forEach { (table, column) ->
                val ps = conn.prepareStatement(
                    "SELECT data_type FROM information_schema.columns WHERE table_schema = 'public' AND table_name = ? AND column_name = ?"
                )
                ps.setString(1, table)
                ps.setString(2, column)
                ps.executeQuery().use { rs ->
                    assertTrue(rs.next())
                    assertEquals("date", rs.getString("data_type"), "$table.$column must use SQL DATE")
                }
            }

            // Geographic columns have no Antananarivo defaults
            listOf("properties", "geo_regions", "geo_districts", "geo_communes").forEach { table ->
                val ps = conn.prepareStatement(
                    """
                    SELECT column_name, column_default, is_nullable
                    FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = ? AND column_name IN ('latitude', 'longitude')
                    """.trimIndent()
                )
                ps.setString(1, table)
                ps.executeQuery().use { rs ->
                    var count = 0
                    while (rs.next()) {
                        count++
                        assertEquals("YES", rs.getString("is_nullable"), "$table.${rs.getString("column_name")} must be nullable")
                        assertNull(rs.getString("column_default"), "$table.${rs.getString("column_name")} must not have a default value")
                    }
                    assertEquals(2, count)
                }
            }

            // Foreign keys, CHECK constraints, and ON DELETE RESTRICT verification
            assertTrue(
                queryLong(
                    conn,
                    """
                    SELECT COUNT(*) FROM information_schema.table_constraints
                    WHERE table_schema = 'public' AND constraint_type = 'FOREIGN KEY'
                    """.trimIndent()
                ) >= 60L
            )
            assertTrue(
                queryLong(
                    conn,
                    """
                    SELECT COUNT(*) FROM information_schema.table_constraints
                    WHERE table_schema = 'public' AND constraint_type = 'CHECK' AND constraint_name LIKE 'chk_%'
                    """.trimIndent()
                ) >= 35L
            )
            assertTrue(
                queryLong(
                    conn,
                    """
                    SELECT COUNT(*) FROM information_schema.referential_constraints
                    WHERE constraint_schema = 'public' AND delete_rule = 'RESTRICT'
                    """.trimIndent()
                ) >= 25L
            )

            // Partial unique indexes & triggers verification
            assertEquals(
                6L,
                queryLong(
                    conn,
                    """
                    SELECT COUNT(*) FROM pg_indexes
                    WHERE schemaname = 'public'
                      AND indexname IN (
                          'uq_active_inquiry_per_user_property',
                          'uq_property_single_sale_contract',
                          'uq_property_single_active_rent_contract',
                          'uq_pending_payment_per_schedule',
                          'uq_commission_base_per_contract',
                          'uq_commission_per_payment_tx'
                      )
                    """.trimIndent()
                )
            )
            assertTrue(
                queryLong(
                    conn,
                    """
                    SELECT COUNT(DISTINCT trigger_name) FROM information_schema.triggers
                    WHERE trigger_schema = 'public'
                      AND trigger_name IN (
                          'trg_properties_enforce_roles',
                          'trg_inquiries_sync_parties',
                          'trg_visits_sync_parties',
                          'trg_contracts_sync_parties',
                          'trg_rent_schedules_sync_parties',
                          'trg_payment_tx_consistency',
                          'trg_payment_receipts_consistency',
                          'trg_commission_records_consistency',
                          'trg_properties_enforce_finalization'
                      )
                    """.trimIndent()
                ) == 9L
            )
        }

        // Exposed runtime query & insert round-trip verification (rolled back cleanly)
        val db = Database.connect(
            url = postgres.jdbcUrl,
            driver = postgres.driverClassName,
            user = postgres.username,
            password = postgres.password
        )
        transaction(db) {
            assertEquals(1L, BackendBootstrapMetadataTable.selectAll().count())
            assertEquals(1L, CommissionConfigTable.selectAll().count())
            assertEquals(13L, DocumentCategoriesTable.selectAll().count())
            assertEquals(1L, GeoSyncMetadataTable.selectAll().count())

            val now = OffsetDateTime.now()
            val ownerEntityId = UsersTable.insertAndGetId {
                it[firstName] = "Exposed"
                it[lastName] = "Owner"
                it[email] = "exposed.owner@madaimmo.mg"
                it[passwordHash] = "argon2hash"
                it[role] = "OWNER"
                it[accountStatus] = "ACTIVE"
                it[createdAt] = now
                it[updatedAt] = now
            }
            val propEntityId = PropertiesTable.insertAndGetId {
                it[ownerId] = ownerEntityId
                it[title] = "Test Exposed Roundtrip"
                it[description] = "Vérification Exposed NUMERIC et NULL coords"
                it[price] = BigDecimal("125000000.00")
                it[createdAt] = now
                it[updatedAt] = now
            }
            assertTrue(propEntityId.value > 0L)
            rollback()
        }
    }

    @Test
    fun `owner-agent separation, geography, payments, receipts, commissions, finalization and analytics views work end to end`() {
        openConn().use { conn ->
            val ownerId = queryLong(
                conn,
                "INSERT INTO users (first_name, last_name, email, password_hash, role) VALUES ('Rabe', 'Owner', 'owner.it@madaimmo.mg', 'argon2hash', 'OWNER') RETURNING id"
            )
            val agentId = queryLong(
                conn,
                "INSERT INTO users (first_name, last_name, email, password_hash, role) VALUES ('Soa', 'Agent', 'agent.it@madaimmo.mg', 'argon2hash', 'AGENT') RETURNING id"
            )
            val buyerId = queryLong(
                conn,
                "INSERT INTO users (first_name, last_name, email, password_hash, role) VALUES ('Koto', 'Buyer', 'buyer.it@madaimmo.mg', 'argon2hash', 'USER') RETURNING id"
            )
            val adminId = queryLong(
                conn,
                "INSERT INTO users (first_name, last_name, email, password_hash, role) VALUES ('Lala', 'Admin', 'admin.it@madaimmo.mg', 'argon2hash', 'ADMIN') RETURNING id"
            )

            // 1. Role enforcement: AGENT, USER, ADMIN cannot be owner_id; non-AGENT cannot be managed_by_agent_id
            assertThrows(SQLException::class.java) {
                execSql(conn, "INSERT INTO properties (owner_id, title, description, price) VALUES ($agentId, 'AgentAsOwner', 'Desc', 1000000)")
            }
            assertThrows(SQLException::class.java) {
                execSql(conn, "INSERT INTO properties (owner_id, title, description, price) VALUES ($buyerId, 'UserAsOwner', 'Desc', 1000000)")
            }
            assertThrows(SQLException::class.java) {
                execSql(conn, "INSERT INTO properties (owner_id, managed_by_agent_id, title, description, price) VALUES ($ownerId, $adminId, 'AdminAsAgent', 'Desc', 1000000)")
            }

            // 2. Geography checks: partial or out-of-range rejected; NULL preserved without Antananarivo default
            assertThrows(SQLException::class.java) {
                execSql(conn, "INSERT INTO properties (owner_id, title, description, price, latitude) VALUES ($ownerId, 'HalfCoord', 'Desc', 1000000, -18.8)")
            }
            assertThrows(SQLException::class.java) {
                execSql(conn, "INSERT INTO properties (owner_id, title, description, price, latitude, longitude) VALUES ($ownerId, 'OutOfBounds', 'Desc', 1000000, 95.0, 47.5)")
            }

            // OWNER without agent
            val directSalePropId = queryLong(
                conn,
                "INSERT INTO properties (owner_id, managed_by_agent_id, title, description, price, transaction_type, status) VALUES ($ownerId, NULL, 'Villa Directe', 'Sans agent', 250000000.00, 'SALE', 'PUBLISHED') RETURNING id"
            )
            conn.createStatement().use { st ->
                st.executeQuery("SELECT latitude, longitude FROM properties WHERE id = $directSalePropId").use { rs ->
                    assertTrue(rs.next())
                    assertNull(rs.getObject(1))
                    assertNull(rs.getObject(2))
                }
            }

            // AGENT publishing for distinct OWNER
            val managedRentPropId = queryLong(
                conn,
                "INSERT INTO properties (owner_id, managed_by_agent_id, title, description, price, transaction_type, status, latitude, longitude) VALUES ($ownerId, $agentId, 'Appart Mandat', 'Avec agent', 1500000.00, 'RENT', 'PUBLISHED', -18.9100, 47.5200) RETURNING id"
            )

            // 3. Offers & Visits always inherit owner_id and agent_id from property
            val inquiryId = queryLong(
                conn,
                """
                INSERT INTO property_inquiries (user_id, property_id, owner_id, agent_id, inquiry_type, applicant_name, applicant_email, proposed_price, status)
                VALUES ($buyerId, $managedRentPropId, $buyerId, NULL, 'RENTAL', 'Koto', 'buyer.it@madaimmo.mg', 1450000.00, 'PENDING')
                RETURNING id
                """.trimIndent()
            )
            assertEquals(ownerId, queryLong(conn, "SELECT owner_id FROM property_inquiries WHERE id = $inquiryId"))
            assertEquals(agentId, queryLong(conn, "SELECT agent_id FROM property_inquiries WHERE id = $inquiryId"))

            val visitId = queryLong(
                conn,
                """
                INSERT INTO visit_requests (user_id, property_id, owner_id, agent_id, requested_date, requested_time)
                VALUES ($buyerId, $managedRentPropId, $buyerId, NULL, '2026-05-01', '10:00')
                RETURNING id
                """.trimIndent()
            )
            assertEquals(ownerId, queryLong(conn, "SELECT owner_id FROM visit_requests WHERE id = $visitId"))
            assertEquals(agentId, queryLong(conn, "SELECT agent_id FROM visit_requests WHERE id = $visitId"))

            // Duplicate active inquiry rejected
            assertThrows(SQLException::class.java) {
                execSql(
                    conn,
                    """
                    INSERT INTO property_inquiries (user_id, property_id, owner_id, agent_id, inquiry_type, applicant_name, applicant_email, status)
                    VALUES ($buyerId, $managedRentPropId, $ownerId, $agentId, 'RENTAL', 'Koto', 'buyer.it@madaimmo.mg', 'NEGOTIATION')
                    """.trimIndent()
                )
            }

            // Accepted offer NEVER makes transaction finalized or property RENTED/SOLD
            execSql(conn, "UPDATE property_inquiries SET status = 'ACCEPTED' WHERE id = $inquiryId")
            assertEquals(0L, queryLong(conn, "SELECT COUNT(*) FROM v_finalized_transactions_summary"))
            assertThrows(SQLException::class.java) {
                execSql(conn, "UPDATE properties SET status = 'RENTED' WHERE id = $managedRentPropId")
            }

            // 4. Rental workflow: schedule_id required, client_confirmed_at + CONFIRMED payment required before RENTED
            val rentContractId = queryLong(
                conn,
                """
                INSERT INTO property_contracts (contract_reference, property_id, source_inquiry_id, owner_id, client_user_id, client_name, client_email, contract_type, amount, start_date, status)
                VALUES ('CTR-RENT-IT-1', $managedRentPropId, $inquiryId, $buyerId, $buyerId, 'Koto', 'buyer.it@madaimmo.mg', 'RENT', 1500000.00, '2026-05-01', 'ACTIVE')
                RETURNING id
                """.trimIndent()
            )
            assertEquals(ownerId, queryLong(conn, "SELECT owner_id FROM property_contracts WHERE id = $rentContractId"))
            assertEquals(agentId, queryLong(conn, "SELECT agent_id FROM property_contracts WHERE id = $rentContractId"))

            // Payment on RENT without schedule_id must fail
            assertThrows(SQLException::class.java) {
                execSql(
                    conn,
                    """
                    INSERT INTO payment_transactions (schedule_id, contract_id, property_id, payer_user_id, beneficiary_user_id, amount_mga, reference_code, status)
                    VALUES (NULL, $rentContractId, $managedRentPropId, $buyerId, $agentId, 1500000.00, 'MVOLA-FAIL', 'CONFIRMED')
                    """.trimIndent()
                )
            }

            val scheduleId = queryLong(
                conn,
                """
                INSERT INTO rent_schedules (contract_id, property_id, payer_user_id, owner_id, installment_number, period_label, due_date, amount_mga, status)
                VALUES ($rentContractId, $managedRentPropId, $buyerId, $ownerId, 1, 'Loyer Mai 2026', '2026-05-05', 1500000.00, 'DUE')
                RETURNING id
                """.trimIndent()
            )
            val pendingTxId = queryLong(
                conn,
                """
                INSERT INTO payment_transactions (schedule_id, contract_id, property_id, payer_user_id, beneficiary_user_id, amount_mga, reference_code, status)
                VALUES ($scheduleId, $rentContractId, $managedRentPropId, $buyerId, $agentId, 1500000.00, 'MVOLA-WAIT', 'PENDING_CONFIRMATION')
                RETURNING id
                """.trimIndent()
            )
            // Receipt cannot be issued for PENDING_CONFIRMATION payment
            assertThrows(SQLException::class.java) {
                execSql(
                    conn,
                    """
                    INSERT INTO payment_receipts (receipt_number, transaction_id, schedule_id, contract_id, property_id, payer_user_id, payer_name, beneficiary_name, property_title, period_label, amount_mga, payment_method, reference_code)
                    VALUES ('QUITT-BAD-01', $pendingTxId, $scheduleId, $rentContractId, $managedRentPropId, $buyerId, 'Koto', 'Soa', 'Appart Mandat', 'Loyer Mai 2026', 1500000.00, 'MVOLA', 'MVOLA-WAIT')
                    """.trimIndent()
                )
            }
            // Commission linked to unconfirmed payment fails
            assertThrows(SQLException::class.java) {
                execSql(
                    conn,
                    """
                    INSERT INTO commission_records (contract_id, property_id, payment_transaction_id, agent_id, owner_id, transaction_type, base_amount_mga, rate_percent, total_commission_mga, agent_amount_mga, platform_amount_mga)
                    VALUES ($rentContractId, $managedRentPropId, $pendingTxId, $agentId, $ownerId, 'RENT', 1500000.00, 10.00, 150000.00, 105000.00, 45000.00)
                    """.trimIndent()
                )
            }

            execSql(conn, "UPDATE payment_transactions SET status = 'CONFIRMED', confirmed_by_user_id = $agentId, confirmed_at = NOW() WHERE id = $pendingTxId")
            // Still cannot set RENTED before client confirmation
            assertThrows(SQLException::class.java) {
                execSql(conn, "UPDATE properties SET status = 'RENTED' WHERE id = $managedRentPropId")
            }
            execSql(conn, "UPDATE property_contracts SET client_confirmed_at = NOW() WHERE id = $rentContractId")
            execSql(conn, "UPDATE properties SET status = 'RENTED' WHERE id = $managedRentPropId")

            // Agent commission mismatch sum rejected; valid commission accepted
            assertThrows(SQLException::class.java) {
                execSql(
                    conn,
                    """
                    INSERT INTO commission_records (contract_id, property_id, payment_transaction_id, agent_id, owner_id, transaction_type, base_amount_mga, rate_percent, total_commission_mga, agent_amount_mga, platform_amount_mga)
                    VALUES ($rentContractId, $managedRentPropId, $pendingTxId, $agentId, $ownerId, 'RENT', 1500000.00, 10.00, 150000.00, 100000.00, 45000.00)
                    """.trimIndent()
                )
            }
            execSql(
                conn,
                """
                INSERT INTO commission_records (contract_id, property_id, payment_transaction_id, agent_id, owner_id, transaction_type, base_amount_mga, rate_percent, total_commission_mga, agent_amount_mga, platform_amount_mga, status)
                VALUES ($rentContractId, $managedRentPropId, $pendingTxId, $agentId, $ownerId, 'RENT', 1500000.00, 10.00, 150000.00, 105000.00, 45000.00, 'VALIDATED')
                """.trimIndent()
            )

            // 5. SALE workflow: schedule_id = NULL allowed on payment & receipt; OWNER without agent has 0 commission rows by default
            val saleContractId = queryLong(
                conn,
                """
                INSERT INTO property_contracts (contract_reference, property_id, owner_id, client_user_id, client_name, client_email, contract_type, amount, start_date, status, client_confirmed_at)
                VALUES ('CTR-SALE-IT-1', $directSalePropId, $ownerId, $buyerId, 'Koto', 'buyer.it@madaimmo.mg', 'SALE', 250000000.00, '2026-05-10', 'ACTIVE', NOW())
                RETURNING id
                """.trimIndent()
            )
            // Cannot mark SOLD before full payment + COMPLETED
            assertThrows(SQLException::class.java) {
                execSql(conn, "UPDATE properties SET status = 'SOLD' WHERE id = $directSalePropId")
            }

            val saleTxId = queryLong(
                conn,
                """
                INSERT INTO payment_transactions (schedule_id, contract_id, property_id, payer_user_id, beneficiary_user_id, amount_mga, payment_method, reference_code, status, confirmed_by_user_id, confirmed_at)
                VALUES (NULL, $saleContractId, $directSalePropId, $buyerId, $ownerId, 250000000.00, 'BANK_TRANSFER', 'VIR-NOTAIRE-IT', 'CONFIRMED', $ownerId, NOW())
                RETURNING id
                """.trimIndent()
            )
            val saleReceiptId = queryLong(
                conn,
                """
                INSERT INTO payment_receipts (receipt_number, transaction_id, schedule_id, contract_id, property_id, payer_user_id, payer_name, beneficiary_name, property_title, period_label, amount_mga, payment_method, reference_code)
                VALUES ('QUITT-IT-001', $saleTxId, NULL, $saleContractId, $directSalePropId, $buyerId, 'Koto', 'Rabe', 'Villa Directe', 'Acquisition totale', 250000000.00, 'BANK_TRANSFER', 'VIR-NOTAIRE-IT')
                RETURNING id
                """.trimIndent()
            )
            conn.createStatement().use { st ->
                st.executeQuery("SELECT schedule_id FROM payment_receipts WHERE id = $saleReceiptId").use { rs ->
                    assertTrue(rs.next())
                    assertNull(rs.getObject(1))
                }
            }

            execSql(conn, "UPDATE property_contracts SET status = 'COMPLETED', completed_at = NOW() WHERE id = $saleContractId")
            execSql(conn, "UPDATE properties SET status = 'SOLD' WHERE id = $directSalePropId")

            // Direct owner sale has 0 commission records by default
            assertEquals(0L, queryLong(conn, "SELECT COUNT(*) FROM commission_records WHERE contract_id = $saleContractId"))

            // Future platform-only commission (agent_id = NULL) requires agent_amount_mga = 0
            assertThrows(SQLException::class.java) {
                execSql(
                    conn,
                    """
                    INSERT INTO commission_records (contract_id, property_id, agent_id, owner_id, transaction_type, base_amount_mga, rate_percent, total_commission_mga, agent_amount_mga, platform_amount_mga)
                    VALUES ($saleContractId, $directSalePropId, NULL, $ownerId, 'SALE', 250000000.00, 2.00, 5000000.00, 1000000.00, 4000000.00)
                    """.trimIndent()
                )
            }

            // Double sale contract on same property rejected
            assertThrows(SQLException::class.java) {
                execSql(
                    conn,
                    """
                    INSERT INTO property_contracts (contract_reference, property_id, owner_id, client_user_id, client_name, client_email, contract_type, amount, start_date, status)
                    VALUES ('CTR-SALE-DUP', $directSalePropId, $ownerId, $buyerId, 'Koto', 'buyer.it@madaimmo.mg', 'SALE', 260000000.00, '2026-06-01', 'ACTIVE')
                    """.trimIndent()
                )
            }

            // ON DELETE RESTRICT protects financial & property history
            assertThrows(SQLException::class.java) { execSql(conn, "DELETE FROM properties WHERE id = $directSalePropId") }
            assertThrows(SQLException::class.java) { execSql(conn, "DELETE FROM property_contracts WHERE id = $saleContractId") }
            assertThrows(SQLException::class.java) { execSql(conn, "DELETE FROM payment_transactions WHERE id = $saleTxId") }

            // Analytics views report exactly the 2 finalized transactions (1 RENT + 1 SALE) and exact lifecycle/commission sums
            assertEquals(2L, queryLong(conn, "SELECT COUNT(*) FROM v_finalized_transactions_summary"))
            assertEquals(2L, queryLong(conn, "SELECT COALESCE(SUM(properties_count), 0) FROM v_property_lifecycle_stats WHERE status IN ('RENTED', 'SOLD')"))
            assertEquals(105000L, queryLong(conn, "SELECT COALESCE(SUM(agent_amount_mga), 0)::BIGINT FROM v_agent_commission_summary WHERE agent_id = $agentId"))
            assertEquals(45000L, queryLong(conn, "SELECT COALESCE(SUM(platform_amount_mga), 0)::BIGINT FROM v_agent_commission_summary WHERE agent_id = $agentId"))
        }
    }
}
