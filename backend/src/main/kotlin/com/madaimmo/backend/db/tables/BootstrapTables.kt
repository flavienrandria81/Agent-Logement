package com.madaimmo.backend.db.tables

import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone

object BackendBootstrapMetadataTable : Table("backend_bootstrap_metadata") {
    val id = short("id")
    val serviceName = varchar("service_name", 64)
    val schemaPhase = varchar("schema_phase", 32)
    val initializedAt = timestampWithTimeZone("initialized_at")

    override val primaryKey = PrimaryKey(id)
}
