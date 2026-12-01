package com.example

import com.example.data.geo.LocalizationApiService
import com.example.data.geo.MadagascarLocalizationImporter
import com.example.data.local.GeoDao
import com.example.data.model.GeoCommune
import com.example.data.model.GeoDistrict
import com.example.data.model.GeoFlatLocationRow
import com.example.data.model.GeoFokontany
import com.example.data.model.GeoQuartier
import com.example.data.model.GeoRegion
import com.example.data.model.GeoSyncMetadata
import com.example.data.model.LocationHierarchyItem
import com.example.data.model.LocationLevel
import com.example.util.LocationSuggestionEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Vérification complète du référentiel géographique national de Madagascar :
 * - 6 provinces, 24 régions administratives, 120 districts
 * - Aucun district sans commune, aucune région sans district
 * - Import idempotent sans doublons
 * - Synchronisation API https://localization.digital.gov.mg/swaggers
 * - Recherche et autocomplétion multi-régions + association aux annonces
 */
class MadagascarGeographyCompletenessTest {

    private fun loadAssetJson(): String {
        val candidates = listOf(
            File("src/main/assets/madagascar_geography.json"),
            File("app/src/main/assets/madagascar_geography.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Fichier madagascar_geography.json introuvable depuis ${File(".").absolutePath}")
        return file.readText(Charsets.UTF_8)
    }

    @Test
    fun nationalCatalogCoversAll24RegionsAnd120DistrictsWithoutGapsOrDuplicates() = runBlocking {
        val geoDao = InMemoryGeoDao()
        val json = loadAssetJson()

        // 1. Premier import complet
        val firstSummary = MadagascarLocalizationImporter.importFromJson(
            jsonText = json,
            geoDao = geoDao,
            sourceLabel = "Référentiel national MadaImmo"
        )
        val stats = MadagascarLocalizationImporter.computeCoverageStats(geoDao)

        // Vérifier les 24 régions et 6 provinces
        assertEquals("Madagascar doit compter 24 régions administratives", 24, stats.regionsCount)
        assertEquals("Toutes les 6 provinces doivent être couvertes", 6, stats.coveredProvincesCount)

        // Vérifier les 120 districts
        assertEquals("Madagascar doit compter 120 districts", 120, stats.districtsCount)

        // Vérifier l'absence de trous hiérarchiques
        assertTrue(
            "Aucune région ne doit être sans district : ${stats.regionsWithoutDistricts}",
            stats.regionsWithoutDistricts.isEmpty()
        )
        assertTrue(
            "Aucun district ne doit être sans commune : ${stats.districtsWithoutCommunes}",
            stats.districtsWithoutCommunes.isEmpty()
        )

        // Vérifier la richesse des communes, fokontany et quartiers au-delà d'Antananarivo
        assertTrue("Doit contenir au moins 150 communes réelles (actuel=${stats.communesCount})", stats.communesCount >= 150)
        assertTrue("Doit contenir au moins 180 fokontany réels (actuel=${stats.fokontanyCount})", stats.fokontanyCount >= 180)
        assertTrue("Doit contenir des quartiers répertoriés (actuel=${stats.quartiersCount})", stats.quartiersCount >= 50)

        // Vérifier les 24 régions nommément (dont Vatovavy, Fitovinany et Ambatosoa)
        val regionNames = geoDao.getAllRegionsSync().map { it.name }.toSet()
        listOf(
            "Analamanga", "Bongolava", "Itasy", "Vakinankaratra",
            "Ambatosoa", "Alaotra-Mangoro", "Analanjirofo", "Atsinanana",
            "Betsiboka", "Boeny", "Melaky", "Sofia",
            "Amoron'i Mania", "Atsimo-Atsinanana", "Fitovinany", "Haute Matsiatra", "Ihorombe", "Vatovavy",
            "Diana", "Sava",
            "Androy", "Anosy", "Atsimo-Andrefana", "Menabe"
        ).forEach { expectedRegion ->
            assertTrue("Région manquante : $expectedRegion", regionNames.contains(expectedRegion))
        }

        // Vérifier l'idempotence (zéro doublon lors d'une réimportation)
        val secondSummary = MadagascarLocalizationImporter.importFromJson(
            jsonText = json,
            geoDao = geoDao,
            sourceLabel = "Référentiel national MadaImmo"
        )
        assertEquals(0, secondSummary.regionsAdded)
        assertEquals(0, secondSummary.districtsAdded)
        assertEquals(0, secondSummary.communesAdded)
        assertEquals(0, secondSummary.fokontanyAdded)
        assertEquals(0, secondSummary.quartiersAdded)
        assertTrue(secondSummary.duplicatesSkipped > 0)
        assertEquals(firstSummary.totalRegions, secondSummary.totalRegions)
        assertEquals(firstSummary.totalDistricts, secondSummary.totalDistricts)
        assertEquals(firstSummary.totalCommunes, secondSummary.totalCommunes)
    }

    @Test
    fun searchAndAutocompleteWorkAcrossAllMadagascarRegionsWithPropertyCounts() = runBlocking {
        val geoDao = InMemoryGeoDao()
        MadagascarLocalizationImporter.importFromJson(loadAssetJson(), geoDao)
        val flatRows = geoDao.getAllFlatGeoLocationsSync()

        // Simuler des annonces publiées dans différentes régions de Madagascar
        val publishedPropertyHierarchy = listOf(
            LocationHierarchyItem(
                commune = "Antananarivo Renivohitra",
                fokontany = "Ivandry",
                quartier = "Ambodivoanjo Ivandry",
                propertyCount = 3,
                region = "Analamanga",
                district = "Antananarivo Renivohitra"
            ),
            LocationHierarchyItem(
                commune = "Mahajanga I",
                fokontany = "Mahabibo",
                quartier = "Mahabibo Centre",
                propertyCount = 2,
                region = "Boeny",
                district = "Mahajanga I"
            ),
            LocationHierarchyItem(
                commune = "Sambava",
                fokontany = "Sambava Centre",
                quartier = "Besopaka",
                propertyCount = 1,
                region = "Sava",
                district = "Sambava"
            ),
            LocationHierarchyItem(
                commune = "Toliara I",
                fokontany = "Tanambao I",
                quartier = "Tanambao Centre",
                propertyCount = 1,
                region = "Atsimo-Andrefana",
                district = "Toliara I"
            ),
            LocationHierarchyItem(
                commune = "Fianarantsoa I",
                fokontany = "Isaha",
                quartier = "Isaha Centre",
                propertyCount = 1,
                region = "Haute Matsiatra",
                district = "Fianarantsoa I"
            )
        )

        val mergedHierarchy = LocationSuggestionEngine.mergeCatalogWithPropertyCounts(
            geoRows = flatRows,
            propertyHierarchy = publishedPropertyHierarchy
        )

        // 1. Clic champ vide : suggestions immédiates incluant les 3 niveaux
        val emptySuggestions = LocationSuggestionEngine.buildSuggestions(
            hierarchyItems = mergedHierarchy,
            query = "",
            selectedCommune = null,
            selectedFokontany = null,
            selectedQuartier = null
        )
        assertTrue(emptySuggestions.isNotEmpty())
        val top6Levels = emptySuggestions.take(6).map { it.level }.toSet()
        assertEquals(setOf(LocationLevel.COMMUNE, LocationLevel.FOKONTANY, LocationLevel.QUARTIER), top6Levels)

        // 2. Recherche hors Antananarivo : Sambava (Sava)
        val sambavaResults = LocationSuggestionEngine.buildSuggestions(mergedHierarchy, "Sambava", null, null, null)
        assertTrue(sambavaResults.any { it.level == LocationLevel.COMMUNE && it.value == "Sambava" && it.region == "Sava" && it.propertyCount >= 1 })
        assertTrue(sambavaResults.any { it.level == LocationLevel.FOKONTANY && it.value == "Sambava Centre" })

        // 3. Recherche par nom de région (Vatovavy, Ambatosoa) et communes côtières/rurales
        val manakaraResults = LocationSuggestionEngine.buildSuggestions(mergedHierarchy, "Manakara", null, null, null)
        assertTrue(manakaraResults.any { it.level == LocationLevel.COMMUNE && it.value == "Manakara" && it.region == "Fitovinany" })

        val maroantsetraResults = LocationSuggestionEngine.buildSuggestions(mergedHierarchy, "Maroantsetra", null, null, null)
        assertTrue(maroantsetraResults.any { it.level == LocationLevel.COMMUNE && it.value == "Maroantsetra" && it.region == "Ambatosoa" })

        val taolagnaroResults = LocationSuggestionEngine.buildSuggestions(mergedHierarchy, "Taolagnaro", null, null, null)
        assertTrue(taolagnaroResults.any { it.level == LocationLevel.COMMUNE && it.value == "Taolagnaro (Fort-Dauphin)" && it.region == "Anosy" })
        val fortDauphinResults = LocationSuggestionEngine.buildSuggestions(mergedHierarchy, "Fort-Dauphin", null, null, null)
        assertTrue(fortDauphinResults.any { it.level == LocationLevel.COMMUNE && it.value == "Taolagnaro (Fort-Dauphin)" && it.region == "Anosy" })

        // 4. Cascade Commune -> Fokontany hors Antananarivo (Toliara I)
        val toliaraFokontany = LocationSuggestionEngine.buildSuggestions(mergedHierarchy, "", "Toliara I", null, null)
        assertTrue(toliaraFokontany.isNotEmpty())
        assertTrue(toliaraFokontany.all { it.level == LocationLevel.FOKONTANY && it.commune == "Toliara I" })

        // 5. Résolution des coordonnées GPS réelles hors Antananarivo
        val (sambavaLat, sambavaLng) = LocationSuggestionEngine.resolveCoordinatesForLocation(mergedHierarchy, "Sambava")
        assertTrue("Sambava latitude doit être au nord (-14.x), reçu $sambavaLat", sambavaLat > -15.5 && sambavaLat < -13.0)
        assertTrue("Sambava longitude doit être ~50.x, reçu $sambavaLng", sambavaLng > 49.0)

        val (toliaraLat, _) = LocationSuggestionEngine.resolveCoordinatesForLocation(mergedHierarchy, "Toliara I")
        assertTrue("Toliara latitude doit être au sud (-23.x), reçu $toliaraLat", toliaraLat < -22.5)
    }

    @Test
    fun localizationApiServiceDiscoversSwaggerAndMergesWithoutDuplicates() = runBlocking {
        val geoDao = InMemoryGeoDao()
        MadagascarLocalizationImporter.importFromJson(loadAssetJson(), geoDao)
        val initialDistricts = geoDao.countDistrictsSync()
        val initialCommunes = geoDao.countCommunesSync()

        val fakeResponses = mapOf(
            "https://localization.digital.gov.mg/v3/api-docs" to LocalizationApiService.HttpFetchResponse(
                statusCode = 200,
                body = """{"paths":{"/api/v2/regions":{}}}""",
                error = null
            ),
            "https://localization.digital.gov.mg/api/v2/regions" to LocalizationApiService.HttpFetchResponse(
                statusCode = 200,
                body = """{"data":[{"id":"R-ANAL","name":"Analamanga","province":"Antananarivo"},{"id":"R-SAVA","name":"Sava","province":"Antsiranana"}]}""",
                error = null
            ),
            "https://localization.digital.gov.mg/api/v2/districts" to LocalizationApiService.HttpFetchResponse(
                statusCode = 200,
                body = """[{"id":"D-SAM","region_id":"R-SAVA","name":"Sambava"}]""",
                error = null
            ),
            "https://localization.digital.gov.mg/api/v2/communes" to LocalizationApiService.HttpFetchResponse(
                statusCode = 200,
                body = """[
                    {"id":"C-SAM","district_id":"D-SAM","name":"Sambava","type":"Urbaine"},
                    {"id":"C-BEMA","district_id":"D-SAM","name":"Bemanevika","type":"Rurale"}
                ]""",
                error = null
            ),
            "https://localization.digital.gov.mg/api/v2/fokontany" to LocalizationApiService.HttpFetchResponse(
                statusCode = 200,
                body = """[
                    {"id":"F-1","commune_id":"C-BEMA","name":"Bemanevika Centre"},
                    {"id":"F-2","commune_id":"C-SAM","name":"Sambava Centre"}
                ]""",
                error = null
            )
        )

        val apiService = LocalizationApiService(
            httpFetcher = { url ->
                fakeResponses[url] ?: LocalizationApiService.HttpFetchResponse(404, "", null)
            }
        )

        val syncResult = apiService.syncWithRoom(geoDao)
        assertTrue(syncResult.success)
        assertEquals("https://localization.digital.gov.mg/api/v2/regions", syncResult.endpointUsed)
        // Sambava & Analamanga existaient déjà -> ne sont pas dupliqués ; Bemanevika + Bemanevika Centre sont ajoutés !
        assertEquals(initialDistricts, geoDao.countDistrictsSync())
        assertEquals(initialCommunes + 1, geoDao.countCommunesSync())
        assertNotNull(geoDao.findCommuneByName("Bemanevika"))

        // Deuxième synchronisation identique : +0 ajout
        val secondSync = apiService.syncWithRoom(geoDao)
        assertTrue(secondSync.success)
        assertEquals(0, secondSync.insertedCount)

        // Mode hors-ligne : échec propre sans écraser les données locales
        val offlineApi = LocalizationApiService(
            httpFetcher = { LocalizationApiService.HttpFetchResponse(-1, "", "Network unreachable") }
        )
        val offlineResult = offlineApi.syncWithRoom(geoDao)
        assertFalse(offlineResult.success)
        assertEquals(24, geoDao.countRegionsSync())
    }

    private class InMemoryGeoDao : GeoDao {
        private var nextId = 1L
        private val regions = mutableListOf<GeoRegion>()
        private val districts = mutableListOf<GeoDistrict>()
        private val communes = mutableListOf<GeoCommune>()
        private val fokontany = mutableListOf<GeoFokontany>()
        private val quartiers = mutableListOf<GeoQuartier>()
        private var metadata: GeoSyncMetadata? = null

        private val regionsFlow = MutableStateFlow<List<GeoRegion>>(emptyList())
        private val districtsFlow = MutableStateFlow<List<GeoDistrict>>(emptyList())
        private val communesFlow = MutableStateFlow<List<GeoCommune>>(emptyList())
        private val fokontanyFlow = MutableStateFlow<List<GeoFokontany>>(emptyList())
        private val quartiersFlow = MutableStateFlow<List<GeoQuartier>>(emptyList())
        private val flatFlow = MutableStateFlow<List<GeoFlatLocationRow>>(emptyList())
        private val metaFlow = MutableStateFlow<GeoSyncMetadata?>(null)

        override fun getAllRegions(): Flow<List<GeoRegion>> = regionsFlow
        override suspend fun getAllRegionsSync(): List<GeoRegion> = regions.toList()
        override suspend fun findRegionByName(name: String): GeoRegion? =
            regions.firstOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) }
        override suspend fun getRegionById(id: Long): GeoRegion? = regions.firstOrNull { it.id == id }
        override suspend fun insertRegionIgnore(region: GeoRegion): Long {
            if (findRegionByName(region.name) != null) return -1L
            val saved = region.copy(id = nextId++)
            regions.add(saved)
            regionsFlow.value = regions.toList()
            return saved.id
        }
        override suspend fun updateRegion(region: GeoRegion) {}
        override suspend fun deleteRegion(id: Long) {}
        override suspend fun countRegionsSync(): Int = regions.size

        override fun getAllDistricts(): Flow<List<GeoDistrict>> = districtsFlow
        override suspend fun getAllDistrictsSync(): List<GeoDistrict> = districts.toList()
        override suspend fun getDistrictsByRegionSync(regionId: Long): List<GeoDistrict> =
            districts.filter { it.regionId == regionId }
        override suspend fun findDistrictByRegionAndName(regionId: Long, name: String): GeoDistrict? =
            districts.firstOrNull { it.regionId == regionId && it.name.trim().equals(name.trim(), ignoreCase = true) }
        override suspend fun findDistrictByName(name: String): GeoDistrict? =
            districts.firstOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) }
        override suspend fun insertDistrictIgnore(district: GeoDistrict): Long {
            if (findDistrictByRegionAndName(district.regionId, district.name) != null) return -1L
            val saved = district.copy(id = nextId++)
            districts.add(saved)
            districtsFlow.value = districts.toList()
            return saved.id
        }
        override suspend fun updateDistrict(district: GeoDistrict) {}
        override suspend fun deleteDistrict(id: Long) {}
        override suspend fun countDistrictsSync(): Int = districts.size

        override fun getAllCommunes(): Flow<List<GeoCommune>> = communesFlow
        override suspend fun getAllCommunesSync(): List<GeoCommune> = communes.toList()
        override suspend fun getCommunesByDistrictSync(districtId: Long): List<GeoCommune> =
            communes.filter { it.districtId == districtId }
        override suspend fun findCommuneByDistrictAndName(districtId: Long, name: String): GeoCommune? =
            communes.firstOrNull { it.districtId == districtId && it.name.trim().equals(name.trim(), ignoreCase = true) }
        override suspend fun findCommuneByName(name: String): GeoCommune? =
            communes.firstOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) }
        override suspend fun insertCommuneIgnore(commune: GeoCommune): Long {
            if (findCommuneByDistrictAndName(commune.districtId, commune.name) != null) return -1L
            val saved = commune.copy(id = nextId++)
            communes.add(saved)
            communesFlow.value = communes.toList()
            return saved.id
        }
        override suspend fun updateCommune(commune: GeoCommune) {}
        override suspend fun deleteCommune(id: Long) {}
        override suspend fun countCommunesSync(): Int = communes.size

        override fun getAllFokontany(): Flow<List<GeoFokontany>> = fokontanyFlow
        override suspend fun getFokontanyByCommuneSync(communeId: Long): List<GeoFokontany> =
            fokontany.filter { it.communeId == communeId }
        override suspend fun findFokontanyByCommuneAndName(communeId: Long, name: String): GeoFokontany? =
            fokontany.firstOrNull { it.communeId == communeId && it.name.trim().equals(name.trim(), ignoreCase = true) }
        override suspend fun insertFokontanyIgnore(fokontany: GeoFokontany): Long {
            if (findFokontanyByCommuneAndName(fokontany.communeId, fokontany.name) != null) return -1L
            val saved = fokontany.copy(id = nextId++)
            this.fokontany.add(saved)
            fokontanyFlow.value = this.fokontany.toList()
            return saved.id
        }
        override suspend fun updateFokontany(fokontany: GeoFokontany) {}
        override suspend fun deleteFokontany(id: Long) {}
        override suspend fun countFokontanySync(): Int = fokontany.size

        override fun getAllQuartiers(): Flow<List<GeoQuartier>> = quartiersFlow
        override suspend fun findQuartierByKeys(communeId: Long, fokontanyName: String, name: String): GeoQuartier? =
            quartiers.firstOrNull {
                it.communeId == communeId &&
                    it.fokontanyName.trim().equals(fokontanyName.trim(), ignoreCase = true) &&
                    it.name.trim().equals(name.trim(), ignoreCase = true)
            }
        override suspend fun insertQuartierIgnore(quartier: GeoQuartier): Long {
            if (findQuartierByKeys(quartier.communeId, quartier.fokontanyName, quartier.name) != null) return -1L
            val saved = quartier.copy(id = nextId++)
            quartiers.add(saved)
            quartiersFlow.value = quartiers.toList()
            return saved.id
        }
        override suspend fun updateQuartier(quartier: GeoQuartier) {}
        override suspend fun deleteQuartier(id: Long) {}
        override suspend fun countQuartiersSync(): Int = quartiers.size

        override fun getAllFlatGeoLocations(): Flow<List<GeoFlatLocationRow>> = flatFlow
        override suspend fun getAllFlatGeoLocationsSync(): List<GeoFlatLocationRow> {
            val regMap = regions.associateBy { it.id }
            val distMap = districts.associateBy { it.id }
            val fktByCom = fokontany.groupBy { it.communeId }
            val qByFkt = quartiers.groupBy { it.fokontanyId }

            return buildList {
                for (c in communes) {
                    val d = distMap[c.districtId] ?: continue
                    val r = regMap[d.regionId] ?: continue
                    val fkts = fktByCom[c.id].orEmpty()
                    if (fkts.isEmpty()) {
                        add(
                            GeoFlatLocationRow(
                                regionId = r.id,
                                regionName = r.name,
                                province = r.province,
                                districtId = d.id,
                                districtName = d.name,
                                communeId = c.id,
                                communeName = c.name,
                                communeType = c.communeType,
                                latitude = c.latitude,
                                longitude = c.longitude,
                                fokontanyId = null,
                                fokontanyName = "",
                                quartierId = null,
                                quartierName = ""
                            )
                        )
                    } else {
                        for (f in fkts) {
                            val qs = qByFkt[f.id].orEmpty()
                            if (qs.isEmpty()) {
                                add(
                                    GeoFlatLocationRow(
                                        regionId = r.id,
                                        regionName = r.name,
                                        province = r.province,
                                        districtId = d.id,
                                        districtName = d.name,
                                        communeId = c.id,
                                        communeName = c.name,
                                        communeType = c.communeType,
                                        latitude = c.latitude,
                                        longitude = c.longitude,
                                        fokontanyId = f.id,
                                        fokontanyName = f.name,
                                        quartierId = null,
                                        quartierName = ""
                                    )
                                )
                            } else {
                                for (q in qs) {
                                    add(
                                        GeoFlatLocationRow(
                                            regionId = r.id,
                                            regionName = r.name,
                                            province = r.province,
                                            districtId = d.id,
                                            districtName = d.name,
                                            communeId = c.id,
                                            communeName = c.name,
                                            communeType = c.communeType,
                                            latitude = c.latitude,
                                            longitude = c.longitude,
                                            fokontanyId = f.id,
                                            fokontanyName = f.name,
                                            quartierId = q.id,
                                            quartierName = q.name
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        override suspend fun getRegionsWithoutDistricts(): List<String> =
            regions.filter { r -> districts.none { it.regionId == r.id } }.map { it.name }

        override suspend fun getDistrictsWithoutCommunes(): List<String> =
            districts.filter { d -> communes.none { it.districtId == d.id } }.map { it.name }

        override fun getSyncMetadata(): Flow<GeoSyncMetadata?> = metaFlow
        override suspend fun getSyncMetadataSync(): GeoSyncMetadata? = metadata
        override suspend fun upsertSyncMetadata(metadata: GeoSyncMetadata) {
            this.metadata = metadata
            metaFlow.value = metadata
        }
    }
}
