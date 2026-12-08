package com.madaimmo.backend.db.tables

import org.jetbrains.exposed.dao.id.LongIdTable
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone

object GeoRegionsTable : LongIdTable("geo_regions") {
    val code = varchar("code", 32).default("")
    val name = varchar("name", 120).uniqueIndex("uq_geo_regions_name")
    val province = varchar("province", 120)
    val chefLieu = varchar("chef_lieu", 120).default("")
    val latitude = double("latitude").nullable()
    val longitude = double("longitude").nullable()
    val dataSource = varchar("source", 64).default("SEED")
    val updatedAt = timestampWithTimeZone("updated_at")
}

object GeoDistrictsTable : LongIdTable("geo_districts") {
    val regionId = reference("region_id", GeoRegionsTable, onDelete = ReferenceOption.CASCADE)
    val code = varchar("code", 32).default("")
    val name = varchar("name", 120)
    val chefLieu = varchar("chef_lieu", 120).default("")
    val latitude = double("latitude").nullable()
    val longitude = double("longitude").nullable()
    val dataSource = varchar("source", 64).default("SEED")
    val updatedAt = timestampWithTimeZone("updated_at")

    init {
        uniqueIndex("uq_geo_districts_region_name", regionId, name)
    }
}

object GeoCommunesTable : LongIdTable("geo_communes") {
    val districtId = reference("district_id", GeoDistrictsTable, onDelete = ReferenceOption.CASCADE)
    val code = varchar("code", 32).default("")
    val name = varchar("name", 120)
    val communeType = varchar("commune_type", 40).default("Rurale")
    val latitude = double("latitude").nullable()
    val longitude = double("longitude").nullable()
    val dataSource = varchar("source", 64).default("SEED")
    val updatedAt = timestampWithTimeZone("updated_at")

    init {
        uniqueIndex("uq_geo_communes_district_name", districtId, name)
    }
}

object GeoFokontanyTable : LongIdTable("geo_fokontany") {
    val communeId = reference("commune_id", GeoCommunesTable, onDelete = ReferenceOption.CASCADE)
    val code = varchar("code", 32).default("")
    val name = varchar("name", 140)
    val dataSource = varchar("source", 64).default("SEED")
    val updatedAt = timestampWithTimeZone("updated_at")

    init {
        uniqueIndex("uq_geo_fokontany_commune_name", communeId, name)
    }
}

object GeoQuartiersTable : LongIdTable("geo_quartiers") {
    val communeId = reference("commune_id", GeoCommunesTable, onDelete = ReferenceOption.CASCADE)
    val fokontanyId = reference("fokontany_id", GeoFokontanyTable, onDelete = ReferenceOption.SET_NULL).nullable()
    val fokontanyName = varchar("fokontany_name", 140).default("")
    val name = varchar("name", 140)
    val dataSource = varchar("source", 64).default("SEED")
    val updatedAt = timestampWithTimeZone("updated_at")

    init {
        uniqueIndex("uq_geo_quartiers_commune_fkt_name", communeId, fokontanyName, name)
    }
}

object GeoSyncMetadataTable : Table("geo_sync_metadata") {
    val id = integer("id").default(1)
    val lastSyncAt = timestampWithTimeZone("last_sync_at").nullable()
    val dataSource = varchar("source", 160).default("Référentiel local MadaImmo")
    val apiBaseUrl = varchar("api_base_url", 255).default("https://localization.digital.gov.mg")
    val statusMessage = text("status_message").default("Prêt")
    val regionsCount = integer("regions_count").default(0)
    val districtsCount = integer("districts_count").default(0)
    val communesCount = integer("communes_count").default(0)
    val fokontanyCount = integer("fokontany_count").default(0)
    val quartiersCount = integer("quartiers_count").default(0)

    override val primaryKey = PrimaryKey(id)
}

object MadagascarLocationsTable : LongIdTable("madagascar_locations") {
    val province = varchar("province", 120)
    val region = varchar("region", 120)
    val city = varchar("city", 120)
    val districts = text("districts")
    val activePropertyCount = integer("active_property_count").default(0)
    val isEnabled = bool("is_enabled").default(true)
    val updatedAt = timestampWithTimeZone("updated_at")
}
