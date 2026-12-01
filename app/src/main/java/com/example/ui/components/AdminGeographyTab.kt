package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.GeoCommune
import com.example.data.model.GeoDistrict
import com.example.data.model.GeoFokontany
import com.example.data.model.GeoQuartier
import com.example.data.model.GeoRegion
import com.example.data.model.MadagascarLocation
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import com.example.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class GeoAdminLevel(val label: String) {
    REGIONS("Régions"),
    DISTRICTS("Districts"),
    COMMUNES("Communes"),
    FOKONTANY("Fokontany"),
    QUARTIERS("Quartiers"),
    SYNTHESIS("Synthèses zones")
}

@Composable
fun AdminGeographyTab(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val regions by viewModel.geoRegions.collectAsStateWithLifecycle()
    val districts by viewModel.geoDistricts.collectAsStateWithLifecycle()
    val communes by viewModel.geoCommunes.collectAsStateWithLifecycle()
    val fokontany by viewModel.geoFokontany.collectAsStateWithLifecycle()
    val quartiers by viewModel.geoQuartiers.collectAsStateWithLifecycle()
    val stats by viewModel.geoCoverageStats.collectAsStateWithLifecycle()
    val syncMeta by viewModel.geoSyncMetadata.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingGeography.collectAsStateWithLifecycle()
    val madagascarLocations by viewModel.madagascarLocations.collectAsStateWithLifecycle()

    var selectedLevel by remember { mutableStateOf(GeoAdminLevel.REGIONS) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedProvinceFilter by remember { mutableStateOf("TOUTES") }
    var selectedRegionIdFilter by remember { mutableStateOf<Long?>(null) }

    // États des dialogues Ajout / Correction
    var showRegionDialog by remember { mutableStateOf(false) }
    var editingRegion by remember { mutableStateOf<GeoRegion?>(null) }

    var showDistrictDialog by remember { mutableStateOf(false) }
    var editingDistrict by remember { mutableStateOf<GeoDistrict?>(null) }

    var showCommuneDialog by remember { mutableStateOf(false) }
    var editingCommune by remember { mutableStateOf<GeoCommune?>(null) }

    var showFokontanyDialog by remember { mutableStateOf(false) }
    var editingFokontany by remember { mutableStateOf<GeoFokontany?>(null) }

    var showQuartierDialog by remember { mutableStateOf(false) }
    var editingQuartier by remember { mutableStateOf<GeoQuartier?>(null) }

    var showSynthesisDialog by remember { mutableStateOf(false) }
    var editingSynthesis by remember { mutableStateOf<MadagascarLocation?>(null) }

    val regionsById = remember(regions) { regions.associateBy { it.id } }
    val districtsById = remember(districts) { districts.associateBy { it.id } }
    val communesById = remember(communes) { communes.associateBy { it.id } }
    val fokontanyById = remember(fokontany) { fokontany.associateBy { it.id } }

    val provinces = remember(regions) {
        listOf("TOUTES") + regions.map { it.province }.filter { it.isNotBlank() }.distinct().sorted()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_geo_tab_list"),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        // 1. En-tête + bouton Ajouter contextuel
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Référentiel Territorial Madagascar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${stats.coveredProvincesCount} provinces • ${stats.regionsCount}/24 régions • ${stats.districtsCount}/120 districts",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = {
                        when (selectedLevel) {
                            GeoAdminLevel.REGIONS -> {
                                editingRegion = null
                                showRegionDialog = true
                            }
                            GeoAdminLevel.DISTRICTS -> {
                                editingDistrict = null
                                showDistrictDialog = true
                            }
                            GeoAdminLevel.COMMUNES -> {
                                editingCommune = null
                                showCommuneDialog = true
                            }
                            GeoAdminLevel.FOKONTANY -> {
                                editingFokontany = null
                                showFokontanyDialog = true
                            }
                            GeoAdminLevel.QUARTIERS -> {
                                editingQuartier = null
                                showQuartierDialog = true
                            }
                            GeoAdminLevel.SYNTHESIS -> {
                                editingSynthesis = null
                                showSynthesisDialog = true
                            }
                        }
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.xs),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("add_location_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ajouter", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 2. Carte Audit de Couverture & Synchronisation API digital.gov.mg
        item {
            Card(
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("geo_coverage_audit_card")
            ) {
                Column(
                    modifier = Modifier.padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (stats.regionsCount >= 24 && stats.districtsCount >= 120 && stats.districtsWithoutCommunes.isEmpty()) {
                                    Icons.Default.CheckCircle
                                } else {
                                    Icons.Default.Map
                                },
                                contentDescription = null,
                                tint = if (stats.regionsCount >= 24 && stats.districtsWithoutCommunes.isEmpty()) DesignColors.Success else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Audit de couverture nationale",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        if (syncMeta != null && syncMeta!!.lastSyncAt > 0L) {
                            val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.FRANCE) }
                            Text(
                                text = dateFmt.format(Date(syncMeta!!.lastSyncAt)),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Grille des 5 compteurs territoriaux
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GeoStatBadge(
                            label = "Régions",
                            value = "${stats.regionsCount}/24",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        GeoStatBadge(
                            label = "Districts",
                            value = "${stats.districtsCount}/120",
                            accent = DesignColors.Secondary,
                            modifier = Modifier.weight(1f)
                        )
                        GeoStatBadge(
                            label = "Communes",
                            value = "${stats.communesCount}",
                            accent = Color(0xFF0369A1),
                            modifier = Modifier.weight(1f)
                        )
                        GeoStatBadge(
                            label = "Fokontany",
                            value = "${stats.fokontanyCount}",
                            accent = DesignColors.Accent,
                            modifier = Modifier.weight(1f)
                        )
                        GeoStatBadge(
                            label = "Quartiers",
                            value = "${stats.quartiersCount}",
                            accent = Color(0xFF6D28D9),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Identification automatique des données manquantes
                    val hasGaps = stats.regionsWithoutDistricts.isNotEmpty() || stats.districtsWithoutCommunes.isNotEmpty()
                    if (hasGaps) {
                        Surface(
                            shape = RoundedCornerShape(CornerRadius.sm),
                            color = DesignColors.WarningContainer.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, DesignColors.Warning.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(Spacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = DesignColors.Warning, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                val msg = buildString {
                                    if (stats.regionsWithoutDistricts.isNotEmpty()) {
                                        append("Régions sans district : ${stats.regionsWithoutDistricts.joinToString(", ")}. ")
                                    }
                                    if (stats.districtsWithoutCommunes.isNotEmpty()) {
                                        append("Districts sans commune : ${stats.districtsWithoutCommunes.take(4).joinToString(", ")}")
                                        if (stats.districtsWithoutCommunes.size > 4) append(" (+${stats.districtsWithoutCommunes.size - 4})")
                                    }
                                }
                                Text(text = msg, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    } else if (stats.statusMessage.isNotBlank()) {
                        Text(
                            text = "${stats.source} • ${stats.statusMessage}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Boutons de synchronisation API officielle & réimport
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        Button(
                            onClick = { viewModel.syncGeographyFromApi() },
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(CornerRadius.md),
                            contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("sync_digital_gov_api_btn")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else {
                                Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(15.dp))
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("API digital.gov.mg", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { viewModel.reimportBundledGeography() },
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(CornerRadius.md),
                            contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("reimport_bundled_geo_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Vérifier / Réimporter", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // 3. Onglets par niveau territorial
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(GeoAdminLevel.entries) { level ->
                    val count = when (level) {
                        GeoAdminLevel.REGIONS -> regions.size
                        GeoAdminLevel.DISTRICTS -> districts.size
                        GeoAdminLevel.COMMUNES -> communes.size
                        GeoAdminLevel.FOKONTANY -> fokontany.size
                        GeoAdminLevel.QUARTIERS -> quartiers.size
                        GeoAdminLevel.SYNTHESIS -> madagascarLocations.size
                    }
                    FilterChip(
                        selected = selectedLevel == level,
                        onClick = { selectedLevel = level },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selectedLevel == level),
                        label = { Text("${level.label} ($count)", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("geo_level_chip_${level.name.lowercase()}")
                    )
                }
            }
        }

        // 4. Barre de recherche + Filtre province / région
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Rechercher une région, district, commune, fokontany...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(IconSize.md)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Effacer", modifier = Modifier.size(IconSize.sm))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("geo_admin_search_input")
                )

                // Filtre province
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    items(provinces) { prov ->
                        FilterChip(
                            selected = selectedProvinceFilter == prov,
                            onClick = {
                                selectedProvinceFilter = prov
                                selectedRegionIdFilter = null
                            },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(selectedProvinceFilter == prov),
                            label = { Text(prov, fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DesignColors.Secondary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                // Filtre rapide par région pour Districts / Communes / Fokontany / Quartiers
                if (selectedLevel in listOf(
                        GeoAdminLevel.DISTRICTS,
                        GeoAdminLevel.COMMUNES,
                        GeoAdminLevel.FOKONTANY,
                        GeoAdminLevel.QUARTIERS
                    )
                ) {
                    val regionsInProv = regions.filter {
                        selectedProvinceFilter == "TOUTES" || it.province.equals(selectedProvinceFilter, ignoreCase = true)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        item {
                            FilterChip(
                                selected = selectedRegionIdFilter == null,
                                onClick = { selectedRegionIdFilter = null },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(selectedRegionIdFilter == null),
                                label = { Text("Toutes régions (${regionsInProv.size})", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                            )
                        }
                        items(regionsInProv, key = { it.id }) { reg ->
                            FilterChip(
                                selected = selectedRegionIdFilter == reg.id,
                                onClick = {
                                    selectedRegionIdFilter = if (selectedRegionIdFilter == reg.id) null else reg.id
                                },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(selectedRegionIdFilter == reg.id),
                                label = { Text(reg.name, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                            )
                        }
                    }
                }
            }
        }

        // 5. Contenu filtré selon le niveau sélectionné
        val q = searchQuery.trim()
        when (selectedLevel) {
            GeoAdminLevel.REGIONS -> {
                val filtered = regions.filter { reg ->
                    (selectedProvinceFilter == "TOUTES" || reg.province.equals(selectedProvinceFilter, ignoreCase = true)) &&
                        (q.isBlank() || reg.name.contains(q, true) || reg.chefLieu.contains(q, true) || reg.province.contains(q, true))
                }
                if (filtered.isEmpty()) {
                    item { EmptyGeoState() }
                } else {
                    items(filtered, key = { "reg_${it.id}" }) { reg ->
                        val distCount = districts.count { it.regionId == reg.id }
                        GeoAdminCard(
                            title = reg.name,
                            badge = reg.province,
                            subtitle = "Chef-lieu : ${reg.chefLieu.ifBlank { "-" }} • $distCount district(s) • Source : ${reg.source}",
                            icon = Icons.Default.Map,
                            onEdit = {
                                editingRegion = reg
                                showRegionDialog = true
                            }
                        )
                    }
                }
            }

            GeoAdminLevel.DISTRICTS -> {
                val filtered = districts.filter { dist ->
                    val reg = regionsById[dist.regionId]
                    val matchesProv = selectedProvinceFilter == "TOUTES" || (reg?.province?.equals(selectedProvinceFilter, true) == true)
                    val matchesReg = selectedRegionIdFilter == null || dist.regionId == selectedRegionIdFilter
                    val matchesQ = q.isBlank() || dist.name.contains(q, true) || (reg?.name?.contains(q, true) == true)
                    matchesProv && matchesReg && matchesQ
                }
                if (filtered.isEmpty()) {
                    item { EmptyGeoState() }
                } else {
                    items(filtered, key = { "dist_${it.id}" }) { dist ->
                        val reg = regionsById[dist.regionId]
                        val comCount = communes.count { it.districtId == dist.id }
                        GeoAdminCard(
                            title = dist.name,
                            badge = reg?.name ?: "Région",
                            subtitle = "Province : ${reg?.province ?: "-"} • $comCount commune(s) • Chef-lieu : ${dist.chefLieu.ifBlank { dist.name }}",
                            icon = Icons.Default.Apartment,
                            onEdit = {
                                editingDistrict = dist
                                showDistrictDialog = true
                            }
                        )
                    }
                }
            }

            GeoAdminLevel.COMMUNES -> {
                val filtered = communes.filter { com ->
                    val dist = districtsById[com.districtId]
                    val reg = dist?.let { regionsById[it.regionId] }
                    val matchesProv = selectedProvinceFilter == "TOUTES" || (reg?.province?.equals(selectedProvinceFilter, true) == true)
                    val matchesReg = selectedRegionIdFilter == null || reg?.id == selectedRegionIdFilter
                    val matchesQ = q.isBlank() ||
                        com.name.contains(q, true) ||
                        (dist?.name?.contains(q, true) == true) ||
                        (reg?.name?.contains(q, true) == true)
                    matchesProv && matchesReg && matchesQ
                }
                if (filtered.isEmpty()) {
                    item { EmptyGeoState() }
                } else {
                    items(filtered.take(120), key = { "com_${it.id}" }) { com ->
                        val dist = districtsById[com.districtId]
                        val reg = dist?.let { regionsById[it.regionId] }
                        val fktCount = fokontany.count { it.communeId == com.id }
                        GeoAdminCard(
                            title = com.name,
                            badge = com.communeType,
                            subtitle = "District : ${dist?.name ?: "-"} (${reg?.name ?: "-"}) • $fktCount fokontany",
                            icon = Icons.Default.LocationCity,
                            onEdit = {
                                editingCommune = com
                                showCommuneDialog = true
                            }
                        )
                    }
                }
            }

            GeoAdminLevel.FOKONTANY -> {
                val filtered = fokontany.filter { fkt ->
                    val com = communesById[fkt.communeId]
                    val dist = com?.let { districtsById[it.districtId] }
                    val reg = dist?.let { regionsById[it.regionId] }
                    val matchesProv = selectedProvinceFilter == "TOUTES" || (reg?.province?.equals(selectedProvinceFilter, true) == true)
                    val matchesReg = selectedRegionIdFilter == null || reg?.id == selectedRegionIdFilter
                    val matchesQ = q.isBlank() ||
                        fkt.name.contains(q, true) ||
                        (com?.name?.contains(q, true) == true) ||
                        (reg?.name?.contains(q, true) == true)
                    matchesProv && matchesReg && matchesQ
                }
                if (filtered.isEmpty()) {
                    item { EmptyGeoState() }
                } else {
                    items(filtered.take(120), key = { "fkt_${it.id}" }) { fkt ->
                        val com = communesById[fkt.communeId]
                        val dist = com?.let { districtsById[it.districtId] }
                        val reg = dist?.let { regionsById[it.regionId] }
                        GeoAdminCard(
                            title = fkt.name,
                            badge = com?.name ?: "Commune",
                            subtitle = "District : ${dist?.name ?: "-"} • Région : ${reg?.name ?: "-"}",
                            icon = Icons.Default.Place,
                            onEdit = {
                                editingFokontany = fkt
                                showFokontanyDialog = true
                            }
                        )
                    }
                }
            }

            GeoAdminLevel.QUARTIERS -> {
                val filtered = quartiers.filter { qItem ->
                    val com = communesById[qItem.communeId]
                    val dist = com?.let { districtsById[it.districtId] }
                    val reg = dist?.let { regionsById[it.regionId] }
                    val matchesProv = selectedProvinceFilter == "TOUTES" || (reg?.province?.equals(selectedProvinceFilter, true) == true)
                    val matchesReg = selectedRegionIdFilter == null || reg?.id == selectedRegionIdFilter
                    val matchesQ = q.isBlank() ||
                        qItem.name.contains(q, true) ||
                        qItem.fokontanyName.contains(q, true) ||
                        (com?.name?.contains(q, true) == true)
                    matchesProv && matchesReg && matchesQ
                }
                if (filtered.isEmpty()) {
                    item { EmptyGeoState() }
                } else {
                    items(filtered.take(120), key = { "q_${it.id}" }) { qItem ->
                        val com = communesById[qItem.communeId]
                        val dist = com?.let { districtsById[it.districtId] }
                        val reg = dist?.let { regionsById[it.regionId] }
                        GeoAdminCard(
                            title = qItem.name,
                            badge = qItem.fokontanyName.ifBlank { "Quartier" },
                            subtitle = "Commune : ${com?.name ?: "-"} • Région : ${reg?.name ?: "-"}",
                            icon = Icons.Default.LocationOn,
                            onEdit = {
                                editingQuartier = qItem
                                showQuartierDialog = true
                            }
                        )
                    }
                }
            }

            GeoAdminLevel.SYNTHESIS -> {
                val filtered = madagascarLocations.filter { loc ->
                    (selectedProvinceFilter == "TOUTES" || loc.province.equals(selectedProvinceFilter, true)) &&
                        (q.isBlank() || loc.city.contains(q, true) || loc.region.contains(q, true) || loc.districts.contains(q, true))
                }
                if (filtered.isEmpty()) {
                    item { EmptyGeoState() }
                } else {
                    items(filtered, key = { "syn_${it.id}" }) { loc ->
                        Card(
                            shape = RoundedCornerShape(CornerRadius.lg),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(Spacing.md),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (loc.isEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Apartment,
                                            contentDescription = null,
                                            tint = if (loc.isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(Spacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(text = loc.city, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(CornerRadius.pill),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = loc.province,
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Région : ${loc.region} • ${loc.districts}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = loc.isEnabled,
                                    onCheckedChange = { viewModel.toggleLocationStatus(loc.id, it) }
                                )
                                IconButton(
                                    onClick = {
                                        editingSynthesis = loc
                                        showSynthesisDialog = true
                                    }
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Modifier zone", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.deleteLocation(loc.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Supprimer localisation", tint = DesignColors.Error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // DIALOGUES AJOUT / CORRECTION SANS DOUBLONS
    // =========================================================================
    if (showRegionDialog) {
        var name by remember(editingRegion) { mutableStateOf(editingRegion?.name ?: "") }
        var province by remember(editingRegion) { mutableStateOf(editingRegion?.province ?: "Antananarivo") }
        var chefLieu by remember(editingRegion) { mutableStateOf(editingRegion?.chefLieu ?: "") }
        var code by remember(editingRegion) { mutableStateOf(editingRegion?.code ?: "") }

        AlertDialog(
            onDismissRequest = { showRegionDialog = false },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text(if (editingRegion != null) "Corriger la région" else "Ajouter une région", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom de la région *") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = province, onValueChange = { province = it }, label = { Text("Province *") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = chefLieu, onValueChange = { chefLieu = it }, label = { Text("Chef-lieu") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code administratif") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(CornerRadius.md),
                    onClick = {
                        if (name.isNotBlank() && province.isNotBlank()) {
                            viewModel.saveGeoRegion(editingRegion?.id, name, province, code, chefLieu) {
                                showRegionDialog = false
                            }
                        }
                    }
                ) { Text(if (editingRegion != null) "Enregistrer" else "Ajouter", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { showRegionDialog = false }) { Text("Annuler") } }
        )
    }

    if (showDistrictDialog) {
        var selectedRegionId by remember(editingDistrict, regions) {
            mutableStateOf(editingDistrict?.regionId ?: selectedRegionIdFilter ?: regions.firstOrNull()?.id ?: 0L)
        }
        var name by remember(editingDistrict) { mutableStateOf(editingDistrict?.name ?: "") }
        var chefLieu by remember(editingDistrict) { mutableStateOf(editingDistrict?.chefLieu ?: "") }
        var code by remember(editingDistrict) { mutableStateOf(editingDistrict?.code ?: "") }

        AlertDialog(
            onDismissRequest = { showDistrictDialog = false },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text(if (editingDistrict != null) "Corriger le district" else "Ajouter un district", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ParentDropdownSelector(
                        label = "Région parente *",
                        selectedLabel = regionsById[selectedRegionId]?.name ?: "Choisir une région",
                        options = regions.map { it.id to "${it.name} (${it.province})" },
                        onSelect = { selectedRegionId = it }
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom du district *") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = chefLieu, onValueChange = { chefLieu = it }, label = { Text("Chef-lieu") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code administratif") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(CornerRadius.md),
                    onClick = {
                        if (selectedRegionId > 0L && name.isNotBlank()) {
                            viewModel.saveGeoDistrict(editingDistrict?.id, selectedRegionId, name, code, chefLieu) {
                                showDistrictDialog = false
                            }
                        }
                    }
                ) { Text(if (editingDistrict != null) "Enregistrer" else "Ajouter", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { showDistrictDialog = false }) { Text("Annuler") } }
        )
    }

    if (showCommuneDialog) {
        val candidateDistricts = remember(districts, selectedRegionIdFilter) {
            if (selectedRegionIdFilter == null) districts else districts.filter { it.regionId == selectedRegionIdFilter }
        }
        var selectedDistrictId by remember(editingCommune, candidateDistricts) {
            mutableStateOf(editingCommune?.districtId ?: candidateDistricts.firstOrNull()?.id ?: districts.firstOrNull()?.id ?: 0L)
        }
        var name by remember(editingCommune) { mutableStateOf(editingCommune?.name ?: "") }
        var communeType by remember(editingCommune) { mutableStateOf(editingCommune?.communeType ?: "Rurale") }
        var code by remember(editingCommune) { mutableStateOf(editingCommune?.code ?: "") }

        AlertDialog(
            onDismissRequest = { showCommuneDialog = false },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text(if (editingCommune != null) "Corriger la commune" else "Ajouter une commune", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ParentDropdownSelector(
                        label = "District parent *",
                        selectedLabel = districtsById[selectedDistrictId]?.let { "${it.name} (${regionsById[it.regionId]?.name ?: ""})" } ?: "Choisir un district",
                        options = candidateDistricts.map { it.id to "${it.name} (${regionsById[it.regionId]?.name ?: ""})" },
                        onSelect = { selectedDistrictId = it }
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom de la commune *") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        listOf("Urbaine", "Rurale").forEach { typeOpt ->
                            FilterChip(
                                selected = communeType.equals(typeOpt, true),
                                onClick = { communeType = typeOpt },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(communeType.equals(typeOpt, true)),
                                label = { Text(typeOpt, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                            )
                        }
                    }
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code administratif") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(CornerRadius.md),
                    onClick = {
                        if (selectedDistrictId > 0L && name.isNotBlank()) {
                            viewModel.saveGeoCommune(editingCommune?.id, selectedDistrictId, name, communeType, code) {
                                showCommuneDialog = false
                            }
                        }
                    }
                ) { Text(if (editingCommune != null) "Enregistrer" else "Ajouter", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { showCommuneDialog = false }) { Text("Annuler") } }
        )
    }

    if (showFokontanyDialog) {
        val candidateCommunes = remember(communes, selectedRegionIdFilter, districtsById) {
            communes.filter { com ->
                selectedRegionIdFilter == null || districtsById[com.districtId]?.regionId == selectedRegionIdFilter
            }
        }
        var selectedCommuneId by remember(editingFokontany, candidateCommunes) {
            mutableStateOf(editingFokontany?.communeId ?: candidateCommunes.firstOrNull()?.id ?: communes.firstOrNull()?.id ?: 0L)
        }
        var name by remember(editingFokontany) { mutableStateOf(editingFokontany?.name ?: "") }
        var code by remember(editingFokontany) { mutableStateOf(editingFokontany?.code ?: "") }

        AlertDialog(
            onDismissRequest = { showFokontanyDialog = false },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text(if (editingFokontany != null) "Corriger le fokontany" else "Ajouter un fokontany", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ParentDropdownSelector(
                        label = "Commune parente *",
                        selectedLabel = communesById[selectedCommuneId]?.let { "${it.name} (${districtsById[it.districtId]?.name ?: ""})" } ?: "Choisir une commune",
                        options = candidateCommunes.map { it.id to "${it.name} (${districtsById[it.districtId]?.name ?: ""})" },
                        onSelect = { selectedCommuneId = it }
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom du fokontany *") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code administratif") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(CornerRadius.md),
                    onClick = {
                        if (selectedCommuneId > 0L && name.isNotBlank()) {
                            viewModel.saveGeoFokontany(editingFokontany?.id, selectedCommuneId, name, code) {
                                showFokontanyDialog = false
                            }
                        }
                    }
                ) { Text(if (editingFokontany != null) "Enregistrer" else "Ajouter", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { showFokontanyDialog = false }) { Text("Annuler") } }
        )
    }

    if (showQuartierDialog) {
        var selectedCommuneId by remember(editingQuartier, communes) {
            mutableStateOf(editingQuartier?.communeId ?: communes.firstOrNull()?.id ?: 0L)
        }
        val fktInCommune = remember(fokontany, selectedCommuneId) {
            fokontany.filter { it.communeId == selectedCommuneId }
        }
        var selectedFktId by remember(editingQuartier, fktInCommune) {
            mutableStateOf(editingQuartier?.fokontanyId ?: fktInCommune.firstOrNull()?.id)
        }
        var fokontanyNameInput by remember(editingQuartier, selectedFktId, fktInCommune) {
            mutableStateOf(
                editingQuartier?.fokontanyName
                    ?: fokontanyById[selectedFktId]?.name
                    ?: fktInCommune.firstOrNull()?.name
                    ?: ""
            )
        }
        var name by remember(editingQuartier) { mutableStateOf(editingQuartier?.name ?: "") }

        AlertDialog(
            onDismissRequest = { showQuartierDialog = false },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text(if (editingQuartier != null) "Corriger le quartier" else "Ajouter un quartier", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ParentDropdownSelector(
                        label = "Commune parente *",
                        selectedLabel = communesById[selectedCommuneId]?.name ?: "Choisir une commune",
                        options = communes.map { it.id to it.name },
                        onSelect = { newComId ->
                            selectedCommuneId = newComId
                            val firstFkt = fokontany.firstOrNull { it.communeId == newComId }
                            selectedFktId = firstFkt?.id
                            fokontanyNameInput = firstFkt?.name ?: ""
                        }
                    )
                    if (fktInCommune.isNotEmpty()) {
                        ParentDropdownSelector(
                            label = "Fokontany associé",
                            selectedLabel = fokontanyById[selectedFktId]?.name ?: fokontanyNameInput.ifBlank { "Choisir un fokontany" },
                            options = fktInCommune.map { it.id to it.name },
                            onSelect = { fId ->
                                selectedFktId = fId
                                fokontanyNameInput = fokontanyById[fId]?.name ?: ""
                            }
                        )
                    } else {
                        OutlinedTextField(
                            value = fokontanyNameInput,
                            onValueChange = { fokontanyNameInput = it },
                            label = { Text("Fokontany") },
                            singleLine = true,
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = madaOutlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom du quartier / lotissement *") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(CornerRadius.md),
                    onClick = {
                        if (selectedCommuneId > 0L && name.isNotBlank()) {
                            viewModel.saveGeoQuartier(
                                editingId = editingQuartier?.id,
                                communeId = selectedCommuneId,
                                fokontanyId = selectedFktId,
                                fokontanyName = fokontanyNameInput,
                                name = name
                            ) {
                                showQuartierDialog = false
                            }
                        }
                    }
                ) { Text(if (editingQuartier != null) "Enregistrer" else "Ajouter", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { showQuartierDialog = false }) { Text("Annuler") } }
        )
    }

    if (showSynthesisDialog) {
        var newCity by remember(editingSynthesis) { mutableStateOf(editingSynthesis?.city ?: "") }
        var newRegion by remember(editingSynthesis) { mutableStateOf(editingSynthesis?.region ?: "") }
        var newProvince by remember(editingSynthesis) { mutableStateOf(editingSynthesis?.province ?: "Antananarivo") }
        var newDistricts by remember(editingSynthesis) { mutableStateOf(editingSynthesis?.districts ?: "") }

        AlertDialog(
            onDismissRequest = { showSynthesisDialog = false },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = {
                Text(
                    text = if (editingSynthesis != null) "Modifier la zone Madagascar" else "Ajouter une zone Madagascar",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(value = newCity, onValueChange = { newCity = it }, label = { Text("Ville / Commune *") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newRegion, onValueChange = { newRegion = it }, label = { Text("Région *") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newProvince, onValueChange = { newProvince = it }, label = { Text("Province *") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newDistricts, onValueChange = { newDistricts = it }, label = { Text("Districts / Quartiers") }, singleLine = true, shape = RoundedCornerShape(CornerRadius.md), colors = madaOutlinedTextFieldColors(), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(CornerRadius.md),
                    onClick = {
                        if (newCity.isNotBlank()) {
                            val existing = editingSynthesis
                            if (existing != null) {
                                viewModel.updateLocation(
                                    existing.copy(
                                        province = newProvince.trim(),
                                        region = newRegion.trim(),
                                        city = newCity.trim(),
                                        districts = newDistricts.trim()
                                    )
                                )
                            } else {
                                viewModel.createLocation(newProvince, newRegion, newCity, newDistricts)
                            }
                            showSynthesisDialog = false
                        }
                    }
                ) { Text(if (editingSynthesis != null) "Enregistrer" else "Ajouter", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { showSynthesisDialog = false }) { Text("Annuler") } }
        )
    }
}

@Composable
private fun GeoStatBadge(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.sm),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(BorderWidth.hairline, accent.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
            Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GeoAdminCard(
    title: String,
    badge: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onEdit: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.width(Spacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (badge.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(CornerRadius.pill),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = badge,
                                fontSize = 10.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Corriger $title",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ParentDropdownSelector(
    label: String,
    selectedLabel: String,
    options: List<Pair<Long, String>>,
    onSelect: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var filterText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(4.dp))
        Box {
            Surface(
                shape = RoundedCornerShape(CornerRadius.sm),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = true }
            ) {
                Text(
                    text = selectedLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = 10.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                if (options.size > 8) {
                    OutlinedTextField(
                        value = filterText,
                        onValueChange = { filterText = it },
                        placeholder = { Text("Filtrer...", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .padding(horizontal = Spacing.sm, vertical = 4.dp)
                            .width(240.dp)
                    )
                }
                val filtered = options.filter { filterText.isBlank() || it.second.contains(filterText, true) }.take(40)
                filtered.forEach { (id, text) ->
                    DropdownMenuItem(
                        text = { Text(text, fontSize = 12.sp) },
                        onClick = {
                            onSelect(id)
                            expanded = false
                            filterText = ""
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyGeoState() {
    EmptyStateView(
        icon = Icons.Default.HomeWork,
        title = "Aucune localisation trouvée",
        description = "Ajustez votre recherche ou ajoutez une nouvelle zone géographique.",
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xxl)
    )
}
