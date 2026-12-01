package com.example.util

import com.example.data.model.GeoFlatLocationRow
import com.example.data.model.LocationHierarchyItem
import com.example.data.model.LocationLevel
import com.example.data.model.LocationSuggestion

/**
 * Moteur de suggestions géographiques dynamiques à 3 niveaux (Commune -> Fokontany -> Quartier)
 * enrichi avec la hiérarchie complète de Madagascar (Région -> District -> Commune -> Fokontany -> Quartier)
 * alimentée exclusivement par la base de données Room.
 */
object LocationSuggestionEngine {

    /**
     * Fusionne le référentiel territorial complet de Madagascar ([geoRows]) avec les compteurs réels
     * d'annonces ([propertyHierarchy]) sans perte ni doublon.
     */
    fun mergeCatalogWithPropertyCounts(
        geoRows: List<GeoFlatLocationRow>,
        propertyHierarchy: List<LocationHierarchyItem>
    ): List<LocationHierarchyItem> {
        if (geoRows.isEmpty()) return propertyHierarchy

        data class GeoKey(val commune: String, val fokontany: String, val quartier: String)

        val propMap = mutableMapOf<GeoKey, LocationHierarchyItem>()
        for (item in propertyHierarchy) {
            val key = GeoKey(
                commune = item.commune.trim().lowercase(),
                fokontany = item.fokontany.trim().lowercase(),
                quartier = item.quartier.trim().lowercase()
            )
            val prev = propMap[key]
            propMap[key] = if (prev == null) item else prev.copy(propertyCount = prev.propertyCount + item.propertyCount)
        }

        val merged = mutableMapOf<GeoKey, LocationHierarchyItem>()
        for (row in geoRows) {
            val key = GeoKey(
                commune = row.communeName.trim().lowercase(),
                fokontany = row.fokontanyName.trim().lowercase(),
                quartier = row.quartierName.trim().lowercase()
            )
            val matchedProp = propMap[key]
            val existing = merged[key]
            if (existing == null) {
                merged[key] = LocationHierarchyItem(
                    commune = row.communeName.trim(),
                    fokontany = row.fokontanyName.trim(),
                    quartier = row.quartierName.trim(),
                    propertyCount = matchedProp?.propertyCount ?: 0,
                    region = row.regionName.trim(),
                    district = row.districtName.trim(),
                    province = row.province.trim(),
                    latitude = row.latitude,
                    longitude = row.longitude
                )
            }
        }

        // Conserver également toute localisation issue d'une annonce personnalisée non encore présente dans le référentiel
        for ((key, propItem) in propMap) {
            if (!merged.containsKey(key) && propItem.commune.isNotBlank()) {
                merged[key] = propItem
            }
        }

        return merged.values.sortedWith(
            compareByDescending<LocationHierarchyItem> { it.propertyCount }
                .thenBy { it.region }
                .thenBy { it.commune }
                .thenBy { it.fokontany }
                .thenBy { it.quartier }
        )
    }

    fun buildSuggestions(
        hierarchyItems: List<LocationHierarchyItem>,
        query: String,
        selectedCommune: String?,
        selectedFokontany: String?,
        selectedQuartier: String?
    ): List<LocationSuggestion> {
        if (hierarchyItems.isEmpty()) return emptyList()
        val cleanQuery = query.trim()

        // Cas 1 : Commune ET Fokontany sélectionnés -> proposer les Quartiers correspondants
        if (!selectedCommune.isNullOrBlank() && !selectedFokontany.isNullOrBlank()) {
            val quartiersInFokontany = hierarchyItems
                .filter {
                    it.commune.equals(selectedCommune, ignoreCase = true) &&
                        it.fokontany.equals(selectedFokontany, ignoreCase = true) &&
                        it.quartier.isNotBlank()
                }
                .groupBy { it.quartier.trim() }
                .map { (quartierName, rows) ->
                    val first = rows.first()
                    LocationSuggestion(
                        level = LocationLevel.QUARTIER,
                        value = quartierName,
                        commune = first.commune,
                        fokontany = first.fokontany,
                        quartier = quartierName,
                        region = first.region,
                        district = first.district,
                        province = first.province,
                        latitude = first.latitude,
                        longitude = first.longitude,
                        propertyCount = rows.sumOf { it.propertyCount }
                    )
                }
                .filter { cleanQuery.isBlank() || it.value.contains(cleanQuery, ignoreCase = true) }
                .sortedWith(
                    compareByDescending<LocationSuggestion> {
                        cleanQuery.isNotBlank() && it.value.startsWith(cleanQuery, ignoreCase = true)
                    }.thenByDescending { it.propertyCount }.thenBy { it.value }
                )

            if (quartiersInFokontany.isNotEmpty() || cleanQuery.isBlank()) {
                return quartiersInFokontany
            }
        }

        // Cas 2 : Commune sélectionnée (sans Fokontany) -> proposer les Fokontany associés (et Quartiers si saisie)
        if (!selectedCommune.isNullOrBlank() && selectedFokontany.isNullOrBlank()) {
            val rowsInCommune = hierarchyItems.filter {
                it.commune.equals(selectedCommune, ignoreCase = true)
            }

            val fokontanyInCommune = rowsInCommune
                .filter { it.fokontany.isNotBlank() }
                .groupBy { it.fokontany.trim() }
                .map { (fktName, rows) ->
                    val first = rows.first()
                    LocationSuggestion(
                        level = LocationLevel.FOKONTANY,
                        value = fktName,
                        commune = first.commune,
                        fokontany = fktName,
                        region = first.region,
                        district = first.district,
                        province = first.province,
                        latitude = first.latitude,
                        longitude = first.longitude,
                        propertyCount = rows.sumOf { it.propertyCount }
                    )
                }
                .filter { cleanQuery.isBlank() || it.value.contains(cleanQuery, ignoreCase = true) }
                .sortedWith(
                    compareByDescending<LocationSuggestion> {
                        cleanQuery.isNotBlank() && it.value.startsWith(cleanQuery, ignoreCase = true)
                    }.thenByDescending { it.propertyCount }.thenBy { it.value }
                )

            val quartiersInCommune = if (cleanQuery.isNotBlank()) {
                rowsInCommune
                    .filter { it.quartier.isNotBlank() && it.quartier.contains(cleanQuery, ignoreCase = true) }
                    .groupBy { it.fokontany.trim() to it.quartier.trim() }
                    .map { (key, rows) ->
                        val first = rows.first()
                        LocationSuggestion(
                            level = LocationLevel.QUARTIER,
                            value = key.second,
                            commune = first.commune,
                            fokontany = key.first,
                            quartier = key.second,
                            region = first.region,
                            district = first.district,
                            province = first.province,
                            latitude = first.latitude,
                            longitude = first.longitude,
                            propertyCount = rows.sumOf { it.propertyCount }
                        )
                    }
                    .sortedWith(
                        compareByDescending<LocationSuggestion> {
                            it.value.startsWith(cleanQuery, ignoreCase = true)
                        }.thenByDescending { it.propertyCount }.thenBy { it.value }
                    )
            } else {
                emptyList()
            }

            val combinedInCommune = fokontanyInCommune + quartiersInCommune
            if (combinedInCommune.isNotEmpty() || cleanQuery.isBlank()) {
                return combinedInCommune
            }
        }

        // Cas 3 : Aucune commune verrouillée et champ vide
        // Afficher immédiatement les localisations les plus pertinentes et des pôles de toutes les régions
        if (cleanQuery.isBlank()) {
            val allCommunes = hierarchyItems
                .filter { it.commune.isNotBlank() }
                .groupBy { it.commune.trim() }
                .map { (communeName, rows) ->
                    val first = rows.firstOrNull { it.region.isNotBlank() } ?: rows.first()
                    LocationSuggestion(
                        level = LocationLevel.COMMUNE,
                        value = communeName,
                        commune = communeName,
                        region = first.region,
                        district = first.district,
                        province = first.province,
                        latitude = first.latitude,
                        longitude = first.longitude,
                        propertyCount = rows.sumOf { it.propertyCount }
                    )
                }
                .sortedWith(
                    compareByDescending<LocationSuggestion> { it.propertyCount }
                        .thenBy { it.value }
                )

            val allFokontany = hierarchyItems
                .filter { it.fokontany.isNotBlank() }
                .groupBy { it.commune.trim() to it.fokontany.trim() }
                .map { (key, rows) ->
                    val first = rows.firstOrNull { it.region.isNotBlank() } ?: rows.first()
                    LocationSuggestion(
                        level = LocationLevel.FOKONTANY,
                        value = key.second,
                        commune = key.first,
                        fokontany = key.second,
                        region = first.region,
                        district = first.district,
                        province = first.province,
                        latitude = first.latitude,
                        longitude = first.longitude,
                        propertyCount = rows.sumOf { it.propertyCount }
                    )
                }
                .sortedWith(
                    compareByDescending<LocationSuggestion> { it.propertyCount }
                        .thenBy { it.value }
                )

            val allQuartiers = hierarchyItems
                .filter { it.quartier.isNotBlank() }
                .groupBy { Triple(it.commune.trim(), it.fokontany.trim(), it.quartier.trim()) }
                .map { (key, rows) ->
                    val first = rows.firstOrNull { it.region.isNotBlank() } ?: rows.first()
                    LocationSuggestion(
                        level = LocationLevel.QUARTIER,
                        value = key.third,
                        commune = key.first,
                        fokontany = key.second,
                        quartier = key.third,
                        region = first.region,
                        district = first.district,
                        province = first.province,
                        latitude = first.latitude,
                        longitude = first.longitude,
                        propertyCount = rows.sumOf { it.propertyCount }
                    )
                }
                .sortedWith(
                    compareByDescending<LocationSuggestion> { it.propertyCount }
                        .thenBy { it.value }
                )

            // Mettre en avant les 3 niveaux dès les 6 premiers éléments tout en donnant accès à toutes les communes/fokontany
            return buildList {
                addAll(allCommunes.take(2))
                addAll(allFokontany.take(2))
                addAll(allQuartiers.take(2))
                addAll(allCommunes.drop(2).take(28))
                addAll(allFokontany.drop(2).take(14))
                addAll(allQuartiers.drop(2).take(14))
            }.distinctBy { Triple(it.level, it.commune, it.value) }
        }

        // Recherche multi-niveaux en temps réel sur Commune, Fokontany et Quartier (et par Région / District)
        val matchingCommunes = hierarchyItems
            .filter {
                it.commune.isNotBlank() && (
                    it.commune.contains(cleanQuery, ignoreCase = true) ||
                        (cleanQuery.length >= 3 && (
                            it.region.contains(cleanQuery, ignoreCase = true) ||
                                it.district.contains(cleanQuery, ignoreCase = true)
                            ))
                    )
            }
            .groupBy { it.commune.trim() }
            .map { (communeName, rows) ->
                val first = rows.firstOrNull { it.region.isNotBlank() } ?: rows.first()
                LocationSuggestion(
                    level = LocationLevel.COMMUNE,
                    value = communeName,
                    commune = communeName,
                    region = first.region,
                    district = first.district,
                    province = first.province,
                    latitude = first.latitude,
                    longitude = first.longitude,
                    propertyCount = rows.sumOf { it.propertyCount }
                )
            }
            .sortedWith(
                compareByDescending<LocationSuggestion> { it.value.startsWith(cleanQuery, ignoreCase = true) }
                    .thenByDescending { it.value.contains(cleanQuery, ignoreCase = true) }
                    .thenByDescending { it.propertyCount }
                    .thenBy { it.value }
            )

        val matchingFokontany = hierarchyItems
            .filter { it.fokontany.isNotBlank() && it.fokontany.contains(cleanQuery, ignoreCase = true) }
            .groupBy { it.commune.trim() to it.fokontany.trim() }
            .map { (key, rows) ->
                val first = rows.firstOrNull { it.region.isNotBlank() } ?: rows.first()
                LocationSuggestion(
                    level = LocationLevel.FOKONTANY,
                    value = key.second,
                    commune = key.first,
                    fokontany = key.second,
                    region = first.region,
                    district = first.district,
                    province = first.province,
                    latitude = first.latitude,
                    longitude = first.longitude,
                    propertyCount = rows.sumOf { it.propertyCount }
                )
            }
            .sortedWith(
                compareByDescending<LocationSuggestion> { it.value.startsWith(cleanQuery, ignoreCase = true) }
                    .thenByDescending { it.propertyCount }
                    .thenBy { it.value }
            )

        val matchingQuartiers = hierarchyItems
            .filter { it.quartier.isNotBlank() && it.quartier.contains(cleanQuery, ignoreCase = true) }
            .groupBy { Triple(it.commune.trim(), it.fokontany.trim(), it.quartier.trim()) }
            .map { (key, rows) ->
                val first = rows.firstOrNull { it.region.isNotBlank() } ?: rows.first()
                LocationSuggestion(
                    level = LocationLevel.QUARTIER,
                    value = key.third,
                    commune = key.first,
                    fokontany = key.second,
                    quartier = key.third,
                    region = first.region,
                    district = first.district,
                    province = first.province,
                    latitude = first.latitude,
                    longitude = first.longitude,
                    propertyCount = rows.sumOf { it.propertyCount }
                )
            }
            .sortedWith(
                compareByDescending<LocationSuggestion> { it.value.startsWith(cleanQuery, ignoreCase = true) }
                    .thenByDescending { it.propertyCount }
                    .thenBy { it.value }
            )

        return (matchingCommunes + matchingFokontany + matchingQuartiers)
            .distinctBy { Triple(it.level, it.commune, it.value) }
            .take(40)
    }

    fun getRegions(items: List<LocationHierarchyItem>): List<String> =
        items.map { it.region.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    fun getDistricts(items: List<LocationHierarchyItem>, region: String? = null): List<String> =
        items.filter { region.isNullOrBlank() || it.region.equals(region.trim(), ignoreCase = true) }
            .map { it.district.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    fun getCommunes(
        items: List<LocationHierarchyItem>,
        region: String? = null,
        district: String? = null
    ): List<String> =
        items.filter {
            (region.isNullOrBlank() || it.region.equals(region.trim(), ignoreCase = true)) &&
                (district.isNullOrBlank() || it.district.equals(district.trim(), ignoreCase = true))
        }
            .map { it.commune.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    fun getFokontany(items: List<LocationHierarchyItem>, commune: String?): List<String> =
        items.filter { commune.isNullOrBlank() || it.commune.equals(commune.trim(), ignoreCase = true) }
            .map { it.fokontany.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    fun getQuartiers(items: List<LocationHierarchyItem>, commune: String?, fokontany: String?): List<String> =
        items.filter {
            (commune.isNullOrBlank() || it.commune.equals(commune.trim(), ignoreCase = true)) &&
                (fokontany.isNullOrBlank() || it.fokontany.equals(fokontany.trim(), ignoreCase = true))
        }
            .map { it.quartier.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    fun resolveCoordinatesForLocation(
        items: List<LocationHierarchyItem>,
        commune: String?,
        district: String? = null,
        region: String? = null
    ): Pair<Double, Double> {
        val byCommune = if (!commune.isNullOrBlank()) {
            items.firstOrNull {
                it.commune.equals(commune.trim(), ignoreCase = true) && it.latitude != null && it.longitude != null
            }
        } else null
        if (byCommune?.latitude != null && byCommune.longitude != null) {
            return byCommune.latitude to byCommune.longitude
        }

        val byDistrict = if (!district.isNullOrBlank()) {
            items.firstOrNull {
                it.district.equals(district.trim(), ignoreCase = true) && it.latitude != null && it.longitude != null
            }
        } else null
        if (byDistrict?.latitude != null && byDistrict.longitude != null) {
            return byDistrict.latitude to byDistrict.longitude
        }

        val byRegion = if (!region.isNullOrBlank()) {
            items.firstOrNull {
                it.region.equals(region.trim(), ignoreCase = true) && it.latitude != null && it.longitude != null
            }
        } else null
        if (byRegion?.latitude != null && byRegion.longitude != null) {
            return byRegion.latitude to byRegion.longitude
        }

        return -18.8792 to 47.5079
    }
}
