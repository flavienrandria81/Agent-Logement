package com.example.data.geo

import com.example.data.local.GeoDao
import com.example.data.model.GeoCommune
import com.example.data.model.GeoDistrict
import com.example.data.model.GeoFokontany
import com.example.data.model.GeoRegion
import com.example.data.model.GeoSyncMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class ApiRemoteRegionDto(
    val remoteId: String,
    val code: String,
    val name: String,
    val province: String,
    val chefLieu: String,
    val latitude: Double?,
    val longitude: Double?
)

data class ApiRemoteDistrictDto(
    val remoteId: String,
    val regionRemoteId: String,
    val regionName: String,
    val code: String,
    val name: String,
    val latitude: Double?,
    val longitude: Double?
)

data class ApiRemoteCommuneDto(
    val remoteId: String,
    val districtRemoteId: String,
    val districtName: String,
    val code: String,
    val name: String,
    val type: String,
    val latitude: Double?,
    val longitude: Double?
)

data class ApiRemoteFokontanyDto(
    val remoteId: String,
    val communeRemoteId: String,
    val communeName: String,
    val code: String,
    val name: String
)

data class GeoApiSyncResult(
    val success: Boolean,
    val endpointUsed: String,
    val regionsFetched: Int = 0,
    val districtsFetched: Int = 0,
    val communesFetched: Int = 0,
    val fokontanyFetched: Int = 0,
    val insertedCount: Int = 0,
    val message: String
)

/**
 * Client réseau pour l'API officielle de localisation de Madagascar (Unité de Gouvernance Digitale) :
 * https://localization.digital.gov.mg/swaggers
 *
 * Découvre et interroge les endpoints REST standards (`/api/v1/regions`, `/api/regions`, `/regions`, etc.),
 * puis fusionne les entités récupérées dans Room sans créer de doublons.
 */
class LocalizationApiService(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val httpFetcher: (String) -> HttpFetchResponse = ::defaultHttpGet
) {
    companion object {
        const val DEFAULT_BASE_URL = "https://localization.digital.gov.mg"
        private const val CONNECT_TIMEOUT_MS = 6000
        private const val READ_TIMEOUT_MS = 8000

        fun defaultHttpGet(urlString: String): HttpFetchResponse {
            val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "MadaImmo-Android/1.0")
            }
            return try {
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = if (stream != null) {
                    BufferedReader(InputStreamReader(stream)).use { it.readText() }
                } else ""
                HttpFetchResponse(statusCode = status, body = body, error = null)
            } catch (e: Exception) {
                HttpFetchResponse(statusCode = -1, body = "", error = e.message ?: e::class.java.simpleName)
            } finally {
                connection.disconnect()
            }
        }
    }

    data class HttpFetchResponse(
        val statusCode: Int,
        val body: String,
        val error: String?
    )

    suspend fun syncWithRoom(geoDao: GeoDao): GeoApiSyncResult = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val discoveredPrefix = discoverApiPrefix(cleanBase)

        val regionCandidates = listOfNotNull(
            discoveredPrefix?.let { "$cleanBase$it/regions" },
            "$cleanBase/api/v1/regions",
            "$cleanBase/api/regions",
            "$cleanBase/regions"
        ).distinct()

        var usedEndpoint = regionCandidates.first()
        var regionPayload: List<Any?>? = null
        var lastError = "Service API inaccessible"

        for (candidate in regionCandidates) {
            usedEndpoint = candidate
            val resp = httpFetcher(candidate)
            if (resp.statusCode in 200..299 && resp.body.isNotBlank()) {
                val arr = extractJsonArray(resp.body)
                if (arr != null && arr.isNotEmpty()) {
                    regionPayload = arr
                    break
                } else {
                    lastError = "Réponse JSON inattendue depuis $candidate"
                }
            } else if (resp.error != null) {
                lastError = "Connexion impossible vers $candidate (${resp.error})"
            } else {
                lastError = "HTTP ${resp.statusCode} sur $candidate"
            }
        }

        if (regionPayload == null) {
            val now = System.currentTimeMillis()
            val prevMeta = geoDao.getSyncMetadataSync()
            geoDao.upsertSyncMetadata(
                GeoSyncMetadata(
                    id = 1,
                    lastSyncAt = prevMeta?.lastSyncAt ?: now,
                    source = prevMeta?.source ?: "Référentiel national MadaImmo",
                    apiBaseUrl = cleanBase,
                    statusMessage = "API digital.gov.mg indisponible ($lastError) — référentiel local complet actif.",
                    regionsCount = geoDao.countRegionsSync(),
                    districtsCount = geoDao.countDistrictsSync(),
                    communesCount = geoDao.countCommunesSync(),
                    fokontanyCount = geoDao.countFokontanySync(),
                    quartiersCount = geoDao.countQuartiersSync()
                )
            )
            return@withContext GeoApiSyncResult(
                success = false,
                endpointUsed = usedEndpoint,
                message = "Synchronisation distante impossible ($lastError). Le référentiel local complet reste actif."
            )
        }

        val prefixRoot = usedEndpoint.substringBeforeLast("/regions")
        val remoteRegions = parseRegions(regionPayload)
        val remoteDistricts = fetchArray("$prefixRoot/districts")?.let { parseDistricts(it) }.orEmpty()
        val remoteCommunes = fetchArray("$prefixRoot/communes")?.let { parseCommunes(it) }.orEmpty()
        val remoteFokontany = fetchArray("$prefixRoot/fokontany")?.let { parseFokontany(it) }.orEmpty()

        val inserted = mergeIntoRoom(
            geoDao = geoDao,
            regions = remoteRegions,
            districts = remoteDistricts,
            communes = remoteCommunes,
            fokontany = remoteFokontany
        )

        val now = System.currentTimeMillis()
        val totalRegions = geoDao.countRegionsSync()
        val totalDistricts = geoDao.countDistrictsSync()
        val totalCommunes = geoDao.countCommunesSync()
        val totalFokontany = geoDao.countFokontanySync()
        val totalQuartiers = geoDao.countQuartiersSync()

        geoDao.upsertSyncMetadata(
            GeoSyncMetadata(
                id = 1,
                lastSyncAt = now,
                source = "API localization.digital.gov.mg",
                apiBaseUrl = cleanBase,
                statusMessage = "Synchronisé via $usedEndpoint (+$inserted ajouts, $totalRegions régions, $totalDistricts districts, $totalCommunes communes).",
                regionsCount = totalRegions,
                districtsCount = totalDistricts,
                communesCount = totalCommunes,
                fokontanyCount = totalFokontany,
                quartiersCount = totalQuartiers
            )
        )

        GeoApiSyncResult(
            success = true,
            endpointUsed = usedEndpoint,
            regionsFetched = remoteRegions.size,
            districtsFetched = remoteDistricts.size,
            communesFetched = remoteCommunes.size,
            fokontanyFetched = remoteFokontany.size,
            insertedCount = inserted,
            message = "Synchronisation réussie avec localization.digital.gov.mg (+$inserted nouvelles entrées)."
        )
    }

    private fun discoverApiPrefix(cleanBase: String): String? {
        val swaggerUrls = listOf(
            "$cleanBase/v3/api-docs",
            "$cleanBase/swagger.json",
            "$cleanBase/swaggers/swagger.json"
        )
        for (url in swaggerUrls) {
            val resp = httpFetcher(url)
            if (resp.statusCode in 200..299 && resp.body.trimStart().startsWith("{")) {
                val doc = GeoJsonParser.parseObjectOrNull(resp.body) ?: continue
                val paths = doc.optObj("paths") ?: continue
                for (path in paths.keys) {
                    if (path.endsWith("/regions")) {
                        return path.removeSuffix("/regions")
                    }
                }
            }
        }
        return null
    }

    private fun fetchArray(url: String): List<Any?>? {
        val resp = httpFetcher(url)
        if (resp.statusCode !in 200..299 || resp.body.isBlank()) return null
        return extractJsonArray(resp.body)
    }

    internal fun extractJsonArray(rawBody: String): List<Any?>? {
        val trimmed = rawBody.trim()
        return when {
            trimmed.startsWith("[") -> GeoJsonParser.parseArrayOrNull(trimmed)
            trimmed.startsWith("{") -> {
                val obj = GeoJsonParser.parseObjectOrNull(trimmed) ?: return null
                obj.optArr("data")
                    ?: obj.optArr("items")
                    ?: obj.optArr("results")
                    ?: obj.optArr("content")
                    ?: obj.optArr("regions")
                    ?: obj.optArr("districts")
                    ?: obj.optArr("communes")
                    ?: obj.optArr("fokontany")
            }
            else -> null
        }
    }

    internal fun parseRegions(arr: List<Any?>): List<ApiRemoteRegionDto> = buildList {
        for (item in arr) {
            val o = item.asJsonObject() ?: continue
            val name = o.firstNonBlank("name", "nom", "libelle", "label", "region_name")
            if (name.isBlank()) continue
            add(
                ApiRemoteRegionDto(
                    remoteId = o.firstNonBlank("id", "_id", "region_id", "code"),
                    code = o.firstNonBlank("code", "code_region", "iso"),
                    name = name,
                    province = o.firstNonBlank("province", "faritany", "province_name").ifBlank { "Madagascar" },
                    chefLieu = o.firstNonBlank("chef_lieu", "chefLieu", "capital"),
                    latitude = o.optNullableDbl("latitude", "lat"),
                    longitude = o.optNullableDbl("longitude", "lng", "lon")
                )
            )
        }
    }

    internal fun parseDistricts(arr: List<Any?>): List<ApiRemoteDistrictDto> = buildList {
        for (item in arr) {
            val o = item.asJsonObject() ?: continue
            val name = o.firstNonBlank("name", "nom", "libelle", "label", "district_name")
            if (name.isBlank()) continue
            add(
                ApiRemoteDistrictDto(
                    remoteId = o.firstNonBlank("id", "_id", "district_id", "code"),
                    regionRemoteId = o.firstNonBlank("region_id", "regionId"),
                    regionName = o.firstNonBlank("region", "region_name", "regionName"),
                    code = o.firstNonBlank("code", "code_district"),
                    name = name,
                    latitude = o.optNullableDbl("latitude", "lat"),
                    longitude = o.optNullableDbl("longitude", "lng", "lon")
                )
            )
        }
    }

    internal fun parseCommunes(arr: List<Any?>): List<ApiRemoteCommuneDto> = buildList {
        for (item in arr) {
            val o = item.asJsonObject() ?: continue
            val name = o.firstNonBlank("name", "nom", "libelle", "label", "commune_name")
            if (name.isBlank()) continue
            add(
                ApiRemoteCommuneDto(
                    remoteId = o.firstNonBlank("id", "_id", "commune_id", "code"),
                    districtRemoteId = o.firstNonBlank("district_id", "districtId"),
                    districtName = o.firstNonBlank("district", "district_name", "districtName"),
                    code = o.firstNonBlank("code", "code_commune"),
                    name = name,
                    type = o.firstNonBlank("type", "category", "statut").ifBlank { "Rurale" },
                    latitude = o.optNullableDbl("latitude", "lat"),
                    longitude = o.optNullableDbl("longitude", "lng", "lon")
                )
            )
        }
    }

    internal fun parseFokontany(arr: List<Any?>): List<ApiRemoteFokontanyDto> = buildList {
        for (item in arr) {
            val o = item.asJsonObject() ?: continue
            val name = o.firstNonBlank("name", "nom", "libelle", "label", "fokontany_name")
            if (name.isBlank()) continue
            add(
                ApiRemoteFokontanyDto(
                    remoteId = o.firstNonBlank("id", "_id", "fokontany_id", "code"),
                    communeRemoteId = o.firstNonBlank("commune_id", "communeId"),
                    communeName = o.firstNonBlank("commune", "commune_name", "communeName"),
                    code = o.firstNonBlank("code", "code_fokontany"),
                    name = name
                )
            )
        }
    }

    internal suspend fun mergeIntoRoom(
        geoDao: GeoDao,
        regions: List<ApiRemoteRegionDto>,
        districts: List<ApiRemoteDistrictDto>,
        communes: List<ApiRemoteCommuneDto>,
        fokontany: List<ApiRemoteFokontanyDto>
    ): Int {
        val now = System.currentTimeMillis()
        var inserted = 0
        val regionIdByRemoteId = mutableMapOf<String, Long>()
        val districtIdByRemoteId = mutableMapOf<String, Long>()
        val communeIdByRemoteId = mutableMapOf<String, Long>()

        regions.forEach { dto ->
            val existing = geoDao.findRegionByName(dto.name)
            val id = if (existing != null) {
                existing.id
            } else {
                val newId = geoDao.insertRegionIgnore(
                    GeoRegion(
                        code = dto.code,
                        name = dto.name,
                        province = dto.province,
                        chefLieu = dto.chefLieu,
                        latitude = dto.latitude ?: -18.8792,
                        longitude = dto.longitude ?: 47.5079,
                        source = "API",
                        updatedAt = now
                    )
                )
                if (newId > 0L) {
                    inserted++
                    newId
                } else geoDao.findRegionByName(dto.name)?.id ?: -1L
            }
            if (id > 0L && dto.remoteId.isNotBlank()) {
                regionIdByRemoteId[dto.remoteId] = id
            }
        }

        districts.forEach { dto ->
            val parentRegionId = regionIdByRemoteId[dto.regionRemoteId]
                ?: dto.regionName.takeIf { it.isNotBlank() }?.let { geoDao.findRegionByName(it)?.id }
                ?: return@forEach
            val existing = geoDao.findDistrictByRegionAndName(parentRegionId, dto.name)
            val id = if (existing != null) {
                existing.id
            } else {
                val newId = geoDao.insertDistrictIgnore(
                    GeoDistrict(
                        regionId = parentRegionId,
                        code = dto.code,
                        name = dto.name,
                        latitude = dto.latitude ?: -18.8792,
                        longitude = dto.longitude ?: 47.5079,
                        source = "API",
                        updatedAt = now
                    )
                )
                if (newId > 0L) {
                    inserted++
                    newId
                } else geoDao.findDistrictByRegionAndName(parentRegionId, dto.name)?.id ?: -1L
            }
            if (id > 0L && dto.remoteId.isNotBlank()) {
                districtIdByRemoteId[dto.remoteId] = id
            }
        }

        communes.forEach { dto ->
            val parentDistrictId = districtIdByRemoteId[dto.districtRemoteId]
                ?: dto.districtName.takeIf { it.isNotBlank() }?.let { geoDao.findDistrictByName(it)?.id }
                ?: return@forEach
            val existing = geoDao.findCommuneByDistrictAndName(parentDistrictId, dto.name)
            val id = if (existing != null) {
                existing.id
            } else {
                val newId = geoDao.insertCommuneIgnore(
                    GeoCommune(
                        districtId = parentDistrictId,
                        code = dto.code,
                        name = dto.name,
                        communeType = dto.type,
                        latitude = dto.latitude ?: -18.8792,
                        longitude = dto.longitude ?: 47.5079,
                        source = "API",
                        updatedAt = now
                    )
                )
                if (newId > 0L) {
                    inserted++
                    newId
                } else geoDao.findCommuneByDistrictAndName(parentDistrictId, dto.name)?.id ?: -1L
            }
            if (id > 0L && dto.remoteId.isNotBlank()) {
                communeIdByRemoteId[dto.remoteId] = id
            }
        }

        fokontany.forEach { dto ->
            val parentCommuneId = communeIdByRemoteId[dto.communeRemoteId]
                ?: dto.communeName.takeIf { it.isNotBlank() }?.let { geoDao.findCommuneByName(it)?.id }
                ?: return@forEach
            val existing = geoDao.findFokontanyByCommuneAndName(parentCommuneId, dto.name)
            if (existing == null) {
                val newId = geoDao.insertFokontanyIgnore(
                    GeoFokontany(
                        communeId = parentCommuneId,
                        code = dto.code,
                        name = dto.name,
                        source = "API",
                        updatedAt = now
                    )
                )
                if (newId > 0L) inserted++
            }
        }
        return inserted
    }

    private fun Map<String, Any?>.firstNonBlank(vararg keys: String): String {
        for (k in keys) {
            val v = optStr(k, "").trim()
            if (v.isNotBlank() && !v.equals("null", ignoreCase = true)) return v
        }
        return ""
    }
}
