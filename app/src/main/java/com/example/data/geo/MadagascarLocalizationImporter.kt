package com.example.data.geo

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.GeoDao
import com.example.data.local.InteractionDao
import com.example.data.model.GeoCommune
import com.example.data.model.GeoCoverageStats
import com.example.data.model.GeoDistrict
import com.example.data.model.GeoFokontany
import com.example.data.model.GeoQuartier
import com.example.data.model.GeoRegion
import com.example.data.model.GeoSyncMetadata
import com.example.data.model.MadagascarLocation

data class GeoImportSummary(
    val regionsAdded: Int = 0,
    val districtsAdded: Int = 0,
    val communesAdded: Int = 0,
    val fokontanyAdded: Int = 0,
    val quartiersAdded: Int = 0,
    val duplicatesSkipped: Int = 0,
    val totalRegions: Int = 0,
    val totalDistricts: Int = 0,
    val totalCommunes: Int = 0,
    val totalFokontany: Int = 0,
    val totalQuartiers: Int = 0,
    val source: String = "SEED"
)

/**
 * Importateur idempotent du référentiel géographique complet de Madagascar.
 * - Garantit l'absence totale de doublons (vérification insensible à la casse + contraintes UNIQUE SQL).
 * - Préserve la hiérarchie relationnelle : Région -> District -> Commune -> Fokontany -> Quartier.
 * - Synchronise également les synthèses dans `madagascar_locations` pour la vue historique Admin.
 */
object MadagascarLocalizationImporter {

    const val ASSET_FILE_NAME = "madagascar_geography.json"

    suspend fun importBundledAssetIfNeeded(
        context: Context,
        database: AppDatabase,
        forceRefresh: Boolean = false
    ): GeoImportSummary {
        val geoDao = database.geoDao()
        val existingRegions = geoDao.countRegionsSync()
        val existingDistricts = geoDao.countDistrictsSync()
        // Réimporter si la base est vide ou incomplète (< 24 régions ou < 119 districts)
        if (!forceRefresh && existingRegions >= 24 && existingDistricts >= 119) {
            return buildCurrentSummary(geoDao, source = geoDao.getSyncMetadataSync()?.source ?: "Référentiel local")
        }

        val jsonText = context.assets.open(ASSET_FILE_NAME).bufferedReader().use { it.readText() }
        return database.withTransaction {
            importFromJson(
                jsonText = jsonText,
                geoDao = geoDao,
                interactionDao = database.interactionDao(),
                sourceLabel = "Référentiel national MadaImmo"
            )
        }
    }

    /**
     * Importe et fusionne le JSON hiérarchique dans [geoDao] sans aucun doublon.
     * Utilisable directement en production (dans une transaction Room) et dans les tests JVM.
     */
    suspend fun importFromJson(
        jsonText: String,
        geoDao: GeoDao,
        interactionDao: InteractionDao? = null,
        sourceLabel: String = "Référentiel national MadaImmo"
    ): GeoImportSummary {
        val root = GeoJsonParser.parseObjectOrNull(jsonText) ?: return buildCurrentSummary(geoDao, sourceLabel)
        val regionsArray = root.optArr("regions") ?: return buildCurrentSummary(geoDao, sourceLabel)
        val now = System.currentTimeMillis()

        var regionsAdded = 0
        var districtsAdded = 0
        var communesAdded = 0
        var fokontanyAdded = 0
        var quartiersAdded = 0
        var duplicatesSkipped = 0

        for (rItem in regionsArray) {
            val rObj = rItem.asJsonObject() ?: continue
            val regionName = rObj.optStr("name").trim()
            if (regionName.isBlank()) continue
            val province = rObj.optStr("province").trim()
            val regionCode = rObj.optStr("code").trim()
            val regionChefLieu = rObj.optStr("chefLieu").trim()
            val regionLat = rObj.optDbl("latitude", -18.8792)
            val regionLng = rObj.optDbl("longitude", 47.5079)

            val existingRegion = geoDao.findRegionByName(regionName)
            val regionId = if (existingRegion != null) {
                duplicatesSkipped++
                existingRegion.id
            } else {
                val insertedId = geoDao.insertRegionIgnore(
                    GeoRegion(
                        code = regionCode,
                        name = regionName,
                        province = province,
                        chefLieu = regionChefLieu,
                        latitude = regionLat,
                        longitude = regionLng,
                        source = "SEED",
                        updatedAt = now
                    )
                )
                if (insertedId > 0L) {
                    regionsAdded++
                    insertedId
                } else {
                    duplicatesSkipped++
                    geoDao.findRegionByName(regionName)?.id ?: continue
                }
            }

            val regionCommunesForSummary = mutableListOf<String>()
            val districtsArray = rObj.optArr("districts")
            if (districtsArray != null) {
                for (dItem in districtsArray) {
                    val dObj = dItem.asJsonObject() ?: continue
                    val districtName = dObj.optStr("name").trim()
                    if (districtName.isBlank()) continue
                    val districtCode = dObj.optStr("code").trim()
                    val districtChefLieu = dObj.optStr("chefLieu").trim()
                    val districtLat = dObj.optDbl("latitude", regionLat)
                    val districtLng = dObj.optDbl("longitude", regionLng)

                    val existingDistrict = geoDao.findDistrictByRegionAndName(regionId, districtName)
                    val districtId = if (existingDistrict != null) {
                        duplicatesSkipped++
                        existingDistrict.id
                    } else {
                        val insertedDistId = geoDao.insertDistrictIgnore(
                            GeoDistrict(
                                regionId = regionId,
                                code = districtCode,
                                name = districtName,
                                chefLieu = districtChefLieu,
                                latitude = districtLat,
                                longitude = districtLng,
                                source = "SEED",
                                updatedAt = now
                            )
                        )
                        if (insertedDistId > 0L) {
                            districtsAdded++
                            insertedDistId
                        } else {
                            duplicatesSkipped++
                            geoDao.findDistrictByRegionAndName(regionId, districtName)?.id ?: continue
                        }
                    }

                    val communesArray = dObj.optArr("communes")
                    if (communesArray != null) {
                        for (cItem in communesArray) {
                            val cObj = cItem.asJsonObject() ?: continue
                            val communeName = cObj.optStr("name").trim()
                            if (communeName.isBlank()) continue
                            val communeCode = cObj.optStr("code").trim()
                            val communeType = cObj.optStr("type", "Rurale").trim().ifBlank { "Rurale" }
                            val communeLat = cObj.optDbl("latitude", districtLat)
                            val communeLng = cObj.optDbl("longitude", districtLng)
                            if (regionCommunesForSummary.size < 6 && !regionCommunesForSummary.contains(communeName)) {
                                regionCommunesForSummary.add(communeName)
                            }

                            val existingCommune = geoDao.findCommuneByDistrictAndName(districtId, communeName)
                            val communeId = if (existingCommune != null) {
                                duplicatesSkipped++
                                existingCommune.id
                            } else {
                                val insertedComId = geoDao.insertCommuneIgnore(
                                    GeoCommune(
                                        districtId = districtId,
                                        code = communeCode,
                                        name = communeName,
                                        communeType = communeType,
                                        latitude = communeLat,
                                        longitude = communeLng,
                                        source = "SEED",
                                        updatedAt = now
                                    )
                                )
                                if (insertedComId > 0L) {
                                    communesAdded++
                                    insertedComId
                                } else {
                                    duplicatesSkipped++
                                    geoDao.findCommuneByDistrictAndName(districtId, communeName)?.id ?: continue
                                }
                            }

                            val fktArray = cObj.optArr("fokontany")
                            if (fktArray != null) {
                                for (fItem in fktArray) {
                                    val fObj = fItem.asJsonObject() ?: continue
                                    val fktName = fObj.optStr("name").trim()
                                    if (fktName.isBlank()) continue
                                    val fktCode = fObj.optStr("code").trim()

                                    val existingFkt = geoDao.findFokontanyByCommuneAndName(communeId, fktName)
                                    val fokontanyId = if (existingFkt != null) {
                                        duplicatesSkipped++
                                        existingFkt.id
                                    } else {
                                        val insertedFktId = geoDao.insertFokontanyIgnore(
                                            GeoFokontany(
                                                communeId = communeId,
                                                code = fktCode,
                                                name = fktName,
                                                source = "SEED",
                                                updatedAt = now
                                            )
                                        )
                                        if (insertedFktId > 0L) {
                                            fokontanyAdded++
                                            insertedFktId
                                        } else {
                                            duplicatesSkipped++
                                            geoDao.findFokontanyByCommuneAndName(communeId, fktName)?.id ?: continue
                                        }
                                    }

                                    val qArray = fObj.optArr("quartiers")
                                    if (qArray != null) {
                                        for (qItem in qArray) {
                                            val qName = (qItem as? String)?.trim().orEmpty()
                                            if (qName.isBlank()) continue
                                            val existingQ = geoDao.findQuartierByKeys(communeId, fktName, qName)
                                            if (existingQ != null) {
                                                duplicatesSkipped++
                                            } else {
                                                val insertedQId = geoDao.insertQuartierIgnore(
                                                    GeoQuartier(
                                                        communeId = communeId,
                                                        fokontanyId = fokontanyId,
                                                        fokontanyName = fktName,
                                                        name = qName,
                                                        source = "SEED",
                                                        updatedAt = now
                                                    )
                                                )
                                                if (insertedQId > 0L) {
                                                    quartiersAdded++
                                                } else {
                                                    duplicatesSkipped++
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Synchroniser également la table historique `madagascar_locations` pour chaque région
            if (interactionDao != null && regionChefLieu.isNotBlank()) {
                val existingSummary = interactionDao.findLocationByCityAndRegion(regionChefLieu, regionName)
                if (existingSummary == null) {
                    interactionDao.insertLocation(
                        MadagascarLocation(
                            province = province,
                            region = regionName,
                            city = regionChefLieu,
                            districts = regionCommunesForSummary.joinToString(", ").ifBlank { regionChefLieu },
                            activePropertyCount = 0,
                            isEnabled = true
                        )
                    )
                }
            }
        }

        val totalRegions = geoDao.countRegionsSync()
        val totalDistricts = geoDao.countDistrictsSync()
        val totalCommunes = geoDao.countCommunesSync()
        val totalFokontany = geoDao.countFokontanySync()
        val totalQuartiers = geoDao.countQuartiersSync()

        geoDao.upsertSyncMetadata(
            GeoSyncMetadata(
                id = 1,
                lastSyncAt = now,
                source = sourceLabel,
                apiBaseUrl = "https://localization.digital.gov.mg",
                statusMessage = "Import complet : $totalRegions régions, $totalDistricts districts, $totalCommunes communes, $totalFokontany fokontany.",
                regionsCount = totalRegions,
                districtsCount = totalDistricts,
                communesCount = totalCommunes,
                fokontanyCount = totalFokontany,
                quartiersCount = totalQuartiers
            )
        )

        return GeoImportSummary(
            regionsAdded = regionsAdded,
            districtsAdded = districtsAdded,
            communesAdded = communesAdded,
            fokontanyAdded = fokontanyAdded,
            quartiersAdded = quartiersAdded,
            duplicatesSkipped = duplicatesSkipped,
            totalRegions = totalRegions,
            totalDistricts = totalDistricts,
            totalCommunes = totalCommunes,
            totalFokontany = totalFokontany,
            totalQuartiers = totalQuartiers,
            source = sourceLabel
        )
    }

    suspend fun computeCoverageStats(geoDao: GeoDao): GeoCoverageStats {
        val regions = geoDao.getAllRegionsSync()
        val districtsCount = geoDao.countDistrictsSync()
        val communesCount = geoDao.countCommunesSync()
        val fokontanyCount = geoDao.countFokontanySync()
        val quartiersCount = geoDao.countQuartiersSync()
        val missingDistrictRegions = geoDao.getRegionsWithoutDistricts()
        val missingCommuneDistricts = geoDao.getDistrictsWithoutCommunes()
        val meta = geoDao.getSyncMetadataSync()

        return GeoCoverageStats(
            regionsCount = regions.size,
            districtsCount = districtsCount,
            communesCount = communesCount,
            fokontanyCount = fokontanyCount,
            quartiersCount = quartiersCount,
            coveredProvincesCount = regions.map { it.province.trim().lowercase() }.filter { it.isNotBlank() }.distinct().size,
            regionsWithoutDistricts = missingDistrictRegions,
            districtsWithoutCommunes = missingCommuneDistricts,
            lastSyncAt = meta?.lastSyncAt ?: 0L,
            source = meta?.source ?: "Référentiel local",
            statusMessage = meta?.statusMessage ?: ""
        )
    }

    private suspend fun buildCurrentSummary(geoDao: GeoDao, source: String): GeoImportSummary {
        return GeoImportSummary(
            totalRegions = geoDao.countRegionsSync(),
            totalDistricts = geoDao.countDistrictsSync(),
            totalCommunes = geoDao.countCommunesSync(),
            totalFokontany = geoDao.countFokontanySync(),
            totalQuartiers = geoDao.countQuartiersSync(),
            source = source
        )
    }
}
