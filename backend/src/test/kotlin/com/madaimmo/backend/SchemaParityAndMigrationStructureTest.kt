package com.madaimmo.backend

import com.madaimmo.backend.db.tables.CommissionRecordsTable
import com.madaimmo.backend.db.tables.PaymentReceiptsTable
import com.madaimmo.backend.db.tables.PaymentTransactionsTable
import com.madaimmo.backend.db.tables.PropertiesTable
import com.madaimmo.backend.db.tables.PropertyContractsTable
import com.madaimmo.backend.db.tables.SchemaRegistry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SchemaParityAndMigrationStructureTest {

    private val migrationFiles = listOf(
        "db/migration/V1__init_bootstrap.sql",
        "db/migration/V2__core_users_agencies_properties.sql",
        "db/migration/V3__offers_visits_messaging_notifications.sql",
        "db/migration/V4__contracts_rent_payments_commissions.sql",
        "db/migration/V5__legal_dossiers_geo_reference.sql",
        "db/migration/V6__analytics_views_and_integrity_checks.sql",
        "db/migration/V7__auth_sessions_and_api_support.sql",
        "db/migration/V8__notifications_fcm_tokens_and_delivery_logs.sql"
    )

    private fun readMigrationSql(path: String): String {
        val stream = javaClass.classLoader.getResourceAsStream(path)
        assertNotNull(stream, "Migration resource missing: $path")
        return stream!!.bufferedReader().use { it.readText() }
    }

    @Test
    fun `schema registry contains exact 43 domain tables plus 1 bootstrap table`() {
        assertEquals(1, SchemaRegistry.bootstrapTables.size)
        assertEquals(43, SchemaRegistry.domainTables.size)
        assertEquals(44, SchemaRegistry.allTables.size)

        val names = SchemaRegistry.allTables.map { it.tableName }
        assertEquals(names.size, names.distinct().size, "Duplicate Exposed table names detected")
    }

    @Test
    fun `every exposed table and column exists in flyway V1 to V8 scripts`() {
        val allSql = migrationFiles.joinToString("\n") { readMigrationSql(it) }

        SchemaRegistry.allTables.forEach { table ->
            val tableDeclared = Regex("""CREATE TABLE(?: IF NOT EXISTS)?\s+${Regex.escape(table.tableName)}\b""")
                .containsMatchIn(allSql)
            assertTrue(tableDeclared, "Table ${table.tableName} not declared in Flyway V1..V8")

            table.columns.forEach { col ->
                val colDeclared = Regex("""\b${Regex.escape(col.name)}\b""").containsMatchIn(allSql)
                assertTrue(colDeclared, "Column ${table.tableName}.${col.name} missing from Flyway V1..V8")
            }
        }
    }

    @Test
    fun `flyway V2 does not reference geo_communes before V5 creates it`() {
        val v2 = readMigrationSql("db/migration/V2__core_users_agencies_properties.sql")
        val v5 = readMigrationSql("db/migration/V5__legal_dossiers_geo_reference.sql")

        assertFalse(v2.contains("geo_communes"), "V2 must not reference geo_communes before V5")
        assertTrue(v5.contains("CREATE TABLE geo_communes"), "V5 must create geo_communes")
        assertTrue(
            v5.contains("ADD COLUMN commune_geo_id BIGINT NULL REFERENCES geo_communes(id)"),
            "V5 must add properties.commune_geo_id FK after geo_communes"
        )
    }

    @Test
    fun `antananarivo default coordinates are absent from all SQL migrations`() {
        migrationFiles.forEach { path ->
            val sql = readMigrationSql(path)
            assertFalse(sql.contains("-18.8792"), "$path must not hardcode Antananarivo latitude default")
            assertFalse(sql.contains("47.5079"), "$path must not hardcode Antananarivo longitude default")
        }
    }

    @Test
    fun `nullable columns and business rules match Phase 3 technical requirements`() {
        assertTrue(PropertiesTable.latitude.columnType.nullable, "properties.latitude must be nullable")
        assertTrue(PropertiesTable.longitude.columnType.nullable, "properties.longitude must be nullable")
        assertTrue(PropertiesTable.managedByAgentId.columnType.nullable, "properties.managed_by_agent_id must be nullable")
        assertTrue(PropertyContractsTable.endDate.columnType.nullable, "property_contracts.end_date must be nullable")
        assertTrue(PaymentTransactionsTable.scheduleId.columnType.nullable, "payment_transactions.schedule_id must be nullable for sales")
        assertTrue(PaymentReceiptsTable.scheduleId.columnType.nullable, "payment_receipts.schedule_id must be nullable for sales")
        assertTrue(CommissionRecordsTable.agentId.columnType.nullable, "commission_records.agent_id must be nullable")

        val v4 = readMigrationSql("db/migration/V4__contracts_rent_payments_commissions.sql")
        assertTrue(v4.contains("uq_property_single_sale_contract"))
        assertTrue(v4.contains("uq_property_single_active_rent_contract"))
        assertTrue(v4.contains("enforce_payment_contract_schedule_consistency"))
        assertTrue(v4.contains("enforce_commission_contract_consistency"))
        assertTrue(v4.contains("trg_commission_records_consistency"))
        assertTrue(v4.contains("enforce_property_finalization_workflow"))
        assertTrue(v4.contains("ON DELETE RESTRICT"))

        val v6 = readMigrationSql("db/migration/V6__analytics_views_and_integrity_checks.sql")
        assertTrue(v6.contains("v_finalized_transactions_summary"))
        assertTrue(v6.contains("v_property_lifecycle_stats"))
        assertTrue(v6.contains("v_agent_commission_summary"))

        val v8 = readMigrationSql("db/migration/V8__notifications_fcm_tokens_and_delivery_logs.sql")
        assertTrue(v8.contains("user_fcm_tokens"))
        assertTrue(v8.contains("notification_delivery_logs"))
        assertTrue(v8.contains("chk_password_reset_purpose"))
    }
}
