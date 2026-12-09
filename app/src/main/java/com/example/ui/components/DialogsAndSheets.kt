package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LocationHierarchyItem
import com.example.data.model.PropertyType
import com.example.data.model.TransactionType
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Spacing
import com.example.ui.viewmodel.SearchFilter
import com.example.util.LocationSuggestionEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBottomSheet(
    sheetState: SheetState,
    currentFilter: SearchFilter,
    onApplyFilter: (SearchFilter) -> Unit,
    onDismiss: () -> Unit,
    locationHierarchyItems: List<LocationHierarchyItem> = emptyList()
) {
    var selectedRegion by remember { mutableStateOf<String?>(null) }
    var communeQuickFilter by remember { mutableStateOf("") }
    var selectedCommune by remember { mutableStateOf(currentFilter.commune) }
    var selectedFokontany by remember { mutableStateOf(currentFilter.fokontany) }
    var selectedQuartier by remember { mutableStateOf(currentFilter.quartier) }
    var selectedTransaction by remember { mutableStateOf(currentFilter.transactionType) }
    var selectedPropertyType by remember { mutableStateOf(currentFilter.propertyType) }
    var maxPrice by remember { mutableStateOf<Double?>(currentFilter.maxPrice) }
    var minBedrooms by remember { mutableStateOf(currentFilter.minBedrooms) }
    var hasParking by remember { mutableStateOf(currentFilter.hasParking ?: false) }

    val availableRegions = remember(locationHierarchyItems) {
        LocationSuggestionEngine.getRegions(locationHierarchyItems)
    }
    val availableCommunes = remember(locationHierarchyItems, selectedRegion, communeQuickFilter) {
        val countsByCommune = locationHierarchyItems
            .groupBy { it.commune.trim() }
            .mapValues { (_, items) -> items.sumOf { it.propertyCount } }

        LocationSuggestionEngine.getCommunes(locationHierarchyItems, region = selectedRegion)
            .filter { communeQuickFilter.isBlank() || it.contains(communeQuickFilter.trim(), ignoreCase = true) }
            .sortedWith(
                compareByDescending<String> { countsByCommune[it] ?: 0 }
                    .thenBy { it }
            )
            .take(40)
    }
    val availableFokontany = remember(locationHierarchyItems, selectedCommune) {
        if (selectedCommune.isNullOrBlank()) emptyList()
        else LocationSuggestionEngine.getFokontany(locationHierarchyItems, selectedCommune)
    }
    val availableQuartiers = remember(locationHierarchyItems, selectedCommune, selectedFokontany) {
        if (selectedFokontany.isNullOrBlank()) emptyList()
        else LocationSuggestionEngine.getQuartiers(locationHierarchyItems, selectedCommune, selectedFokontany)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = CornerRadius.xl, topEnd = CornerRadius.xl),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xl)
                .padding(bottom = Spacing.xxxl)
                .verticalScroll(rememberScrollState())
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filtres de recherche",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = {
                    selectedRegion = null
                    communeQuickFilter = ""
                    selectedCommune = null
                    selectedFokontany = null
                    selectedQuartier = null
                    selectedTransaction = null
                    selectedPropertyType = null
                    maxPrice = null
                    minBedrooms = null
                    hasParking = false
                }) {
                    Text("Réinitialiser", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(Spacing.md))

            if (availableCommunes.isNotEmpty() || availableRegions.isNotEmpty() || communeQuickFilter.isNotBlank()) {
                Text(text = "Localisation (Région / Commune / Fokontany / Quartier)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(Spacing.xs))

                if (availableRegions.isNotEmpty()) {
                    Text(text = "Région (${availableRegions.size} disponibles)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        FilterChip(
                            selected = selectedRegion == null,
                            onClick = { selectedRegion = null },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(selectedRegion == null),
                            label = { Text("Toutes régions", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                        )
                        availableRegions.forEach { regName ->
                            val isRegSel = selectedRegion.equals(regName, ignoreCase = true)
                            FilterChip(
                                selected = isRegSel,
                                onClick = {
                                    selectedRegion = if (isRegSel) null else regName
                                    selectedCommune = null
                                    selectedFokontany = null
                                    selectedQuartier = null
                                },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(isRegSel),
                                label = { Text(regName, fontSize = 11.sp, fontWeight = if (isRegSel) FontWeight.SemiBold else FontWeight.Medium) },
                                modifier = Modifier.testTag("sheet_region_$regName")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(Spacing.xs))
                }

                OutlinedTextField(
                    value = communeQuickFilter,
                    onValueChange = { communeQuickFilter = it },
                    placeholder = { Text("Filtrer une commune (ex: Sambava, Toliara...)", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(highlightBorder = communeQuickFilter.isNotBlank()),
                    modifier = Modifier.fillMaxWidth().testTag("sheet_commune_search_input")
                )
                Spacer(modifier = Modifier.height(6.dp))

                Text(text = "1. Commune", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    FilterChip(
                        selected = selectedCommune == null,
                        onClick = {
                            selectedCommune = null
                            selectedFokontany = null
                            selectedQuartier = null
                        },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selectedCommune == null),
                        label = { Text("Toutes", fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                    )
                    availableCommunes.forEach { communeName ->
                        val isSel = selectedCommune.equals(communeName, ignoreCase = true)
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                if (isSel) {
                                    selectedCommune = null
                                    selectedFokontany = null
                                    selectedQuartier = null
                                } else {
                                    selectedCommune = communeName
                                    selectedFokontany = null
                                    selectedQuartier = null
                                }
                            },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isSel),
                            label = { Text(communeName, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("sheet_commune_$communeName")
                        )
                    }
                }

                if (availableFokontany.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(Spacing.xs))
                    Text(text = "2. Fokontany (${selectedCommune ?: ""})", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        FilterChip(
                            selected = selectedFokontany == null,
                            onClick = {
                                selectedFokontany = null
                                selectedQuartier = null
                            },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(selectedFokontany == null),
                            label = { Text("Tous", fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                        )
                        availableFokontany.forEach { fktName ->
                            val isSel = selectedFokontany.equals(fktName, ignoreCase = true)
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    if (isSel) {
                                        selectedFokontany = null
                                        selectedQuartier = null
                                    } else {
                                        selectedFokontany = fktName
                                        selectedQuartier = null
                                    }
                                },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(isSel),
                                label = { Text(fktName, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DesignColors.Secondary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("sheet_fokontany_$fktName")
                            )
                        }
                    }
                }

                if (availableQuartiers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(Spacing.xs))
                    Text(text = "3. Quartier (${selectedFokontany ?: ""})", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        FilterChip(
                            selected = selectedQuartier == null,
                            onClick = { selectedQuartier = null },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(selectedQuartier == null),
                            label = { Text("Tous", fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                        )
                        availableQuartiers.forEach { qName ->
                            val isSel = selectedQuartier.equals(qName, ignoreCase = true)
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedQuartier = if (isSel) null else qName
                                },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(isSel),
                                label = { Text(qName, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF0369A1),
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("sheet_quartier_$qName")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.lg))
            }

            Text(text = "Type de projet", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(Spacing.xs))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                listOf(null to "Tous", TransactionType.RENT to "Location", TransactionType.SALE to "Vente").forEach { (type, label) ->
                    val isSelected = selectedTransaction == type
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedTransaction = type },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(isSelected),
                        label = { Text(label, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            Text(text = "Type de bien", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(Spacing.xs))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                FilterChip(
                    selected = selectedPropertyType == null,
                    onClick = { selectedPropertyType = null },
                    shape = RoundedCornerShape(CornerRadius.pill),
                    border = madaChipBorder(selectedPropertyType == null),
                    label = { Text("Tous", fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                )
                PropertyType.entries.forEach { pType ->
                    val isSelected = selectedPropertyType == pType
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedPropertyType = pType },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(isSelected),
                        label = { Text(pType.label, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            Text(text = "Nombre minimum de chambres", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(Spacing.xs))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                FilterChip(
                    selected = minBedrooms == null,
                    onClick = { minBedrooms = null },
                    shape = RoundedCornerShape(CornerRadius.pill),
                    border = madaChipBorder(minBedrooms == null),
                    label = { Text("Peu importe", fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                )
                listOf(1, 2, 3, 4).forEach { count ->
                    val isSelected = minBedrooms == count
                    FilterChip(
                        selected = isSelected,
                        onClick = { minBedrooms = if (minBedrooms == count) null else count },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(isSelected),
                        label = { Text("$count+ ch.", fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            val isSale = selectedTransaction == TransactionType.SALE
            val unitLabel = if (isSale) "Ar" else "Ar / mois"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Budget maximal", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                val formattedDisplay = if (maxPrice != null) {
                    val p = maxPrice!!.toLong()
                    if (p >= 1_000_000 && p % 1_000_000 == 0L) {
                        "${p / 1_000_000} M $unitLabel"
                    } else {
                        "${String.format("%,d", p).replace(',', ' ')} $unitLabel"
                    }
                } else "Non limité"
                Text(
                    text = formattedDisplay,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.sp
                )
            }
            Spacer(modifier = Modifier.height(Spacing.xs))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                FilterChip(
                    selected = maxPrice == null,
                    onClick = { maxPrice = null },
                    shape = RoundedCornerShape(CornerRadius.pill),
                    border = madaChipBorder(maxPrice == null),
                    label = { Text("Illimité", fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                )
                if (isSale) {
                    listOf(
                        150_000_000.0 to "≤ 150 M Ar",
                        300_000_000.0 to "≤ 300 M Ar",
                        500_000_000.0 to "≤ 500 M Ar",
                        800_000_000.0 to "≤ 800 M Ar"
                    ).forEach { (price, lbl) ->
                        val isSelected = maxPrice == price
                        FilterChip(
                            selected = isSelected,
                            onClick = { maxPrice = if (maxPrice == price) null else price },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isSelected),
                            label = { Text(lbl, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium) }
                        )
                    }
                } else {
                    listOf(
                        1_000_000.0 to "≤ 1 M Ar",
                        2_000_000.0 to "≤ 2 M Ar",
                        3_500_000.0 to "≤ 3,5 M Ar",
                        5_000_000.0 to "≤ 5 M Ar"
                    ).forEach { (price, lbl) ->
                        val isSelected = maxPrice == price
                        FilterChip(
                            selected = isSelected,
                            onClick = { maxPrice = if (maxPrice == price) null else price },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isSelected),
                            label = { Text(lbl, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { hasParking = !hasParking },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = hasParking,
                    onCheckedChange = { hasParking = it },
                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                )
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text(text = "Parking ou garage obligatoire", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }

            Spacer(modifier = Modifier.height(Spacing.xl))

            Button(
                onClick = {
                    onApplyFilter(
                        currentFilter.copy(
                            commune = selectedCommune,
                            fokontany = selectedFokontany,
                            quartier = selectedQuartier,
                            transactionType = selectedTransaction,
                            propertyType = selectedPropertyType,
                            maxPrice = maxPrice,
                            minBedrooms = minBedrooms,
                            hasParking = if (hasParking) true else null
                        )
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(CornerRadius.md),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("apply_filter_btn")
            ) {
                Text("Appliquer les critères", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun VisitRequestDialog(
    propertyTitle: String,
    onConfirm: (date: String, time: String, message: String) -> Unit,
    onDismiss: () -> Unit
) {
    val dateOptions = listOf("Demain", "Ce samedi", "Lundi prochain", "Mardi prochain")
    val timeOptions = listOf("10:00", "11:30", "14:30", "16:00", "18:00")

    var selectedDate by remember { mutableStateOf(dateOptions[0]) }
    var selectedTime by remember { mutableStateOf(timeOptions[2]) }
    var message by remember { mutableStateOf("Bonjour, je souhaite visiter ce logement, mon dossier est prêt.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = {
            Text(text = "Demande de visite", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(
                    text = "Bien concerné : $propertyTitle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(Spacing.md))

                Text(text = "Date souhaitée :", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(Spacing.xs))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    dateOptions.forEach { d ->
                        val isSelected = selectedDate == d
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedDate = d },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isSelected),
                            label = { Text(d, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.md))

                Text(text = "Créneau horaire :", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(Spacing.xs))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    timeOptions.forEach { t ->
                        val isSelected = selectedTime == t
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedTime = t },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isSelected),
                            label = { Text(t, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.md))

                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message au bailleur") },
                    maxLines = 3,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("visit_message_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedDate, selectedTime, message) },
                shape = RoundedCornerShape(CornerRadius.md),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("confirm_visit_btn")
            ) {
                Text("Confirmer la demande", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@Composable
fun ReportDialog(
    propertyTitle: String,
    onConfirm: (reason: String, description: String) -> Unit,
    onDismiss: () -> Unit
) {
    val reasons = listOf(
        "Prix trompeur ou abusif",
        "Logement déjà loué ou vendu",
        "Photos ou description non conformes",
        "Suspicion d'arnaque / faux bailleur",
        "Autre motif de non-conformité"
    )
    var selectedReason by remember { mutableStateOf(reasons[0]) }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        icon = {
            Surface(
                shape = CircleShape,
                color = DesignColors.ErrorContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Flag,
                        contentDescription = null,
                        tint = DesignColors.Error,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        title = {
            Text(text = "Signaler cette annonce", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(
                    text = "Aidez notre équipe de modération à garantir la sécurité de la communauté.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(Spacing.md))

                reasons.forEach { r ->
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.sm),
                        color = if (selectedReason == r) DesignColors.ErrorContainer.copy(alpha = 0.35f) else Color.Transparent,
                        border = if (selectedReason == r) BorderStroke(1.dp, DesignColors.Error.copy(alpha = 0.4f)) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = r }
                            .padding(vertical = 2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
                        ) {
                            RadioButton(
                                selected = selectedReason == r,
                                onClick = { selectedReason = r },
                                colors = RadioButtonDefaults.colors(selectedColor = DesignColors.Error)
                            )
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            Text(text = r, style = MaterialTheme.typography.bodyMedium, fontWeight = if (selectedReason == r) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.md))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Détails complémentaires (facultatif)") },
                    maxLines = 3,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedReason, description) },
                shape = RoundedCornerShape(CornerRadius.md),
                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error)
            ) {
                Text("Transmettre le signalement", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@Composable
fun ForgotPasswordDialog(
    onDismiss: () -> Unit,
    onRequestReset: (String, (Boolean, String) -> Unit) -> Unit,
    onConfirmReset: (String, String, String, (Boolean, String) -> Unit) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var resetCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var step by remember { mutableStateOf(1) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = {
            Text(
                text = if (step == 1) "Récupération du mot de passe" else "Définir un nouveau mot de passe",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (statusMessage != null) {
                    Surface(
                        color = if (isSuccess) DesignColors.SuccessContainer else DesignColors.ErrorContainer,
                        shape = RoundedCornerShape(CornerRadius.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage!!,
                            color = if (isSuccess) DesignColors.Success else DesignColors.Error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(Spacing.sm)
                        )
                    }
                }

                if (step == 1) {
                    Text(
                        text = "Saisissez l'adresse email liée à votre compte. Un lien de réinitialisation sécurisé vous permettra de définir un nouveau mot de passe.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; statusMessage = null },
                        label = { Text("Adresse email") },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("forgot_pwd_email_input")
                    )
                } else {
                    Text(
                        text = "Saisissez le code de réinitialisation (si envoyé par le serveur) et définissez votre nouveau mot de passe pour $email :",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = resetCode,
                        onValueChange = { resetCode = it; statusMessage = null },
                        label = { Text("Code de vérification (serveur)") },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("forgot_pwd_code_input")
                    )
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it; statusMessage = null },
                        label = { Text("Nouveau mot de passe (min. 6 caractères)") },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("forgot_pwd_new_password_input")
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; statusMessage = null },
                        label = { Text("Confirmer le mot de passe") },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("forgot_pwd_confirm_password_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (step == 1) {
                        if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
                            statusMessage = "Veuillez renseigner une adresse email valide."
                            isSuccess = false
                            return@Button
                        }
                        isLoading = true
                        onRequestReset(email.trim()) { ok, msg ->
                            isLoading = false
                            statusMessage = msg
                            isSuccess = ok
                            if (ok) {
                                step = 2
                            }
                        }
                    } else {
                        if (newPassword.length < 6) {
                            statusMessage = "Le mot de passe doit comporter au moins 6 caractères."
                            isSuccess = false
                            return@Button
                        }
                        if (newPassword != confirmPassword) {
                            statusMessage = "Les deux mots de passe ne correspondent pas."
                            isSuccess = false
                            return@Button
                        }
                        isLoading = true
                        onConfirmReset(email.trim(), newPassword, resetCode.trim()) { ok, msg ->
                            isLoading = false
                            statusMessage = msg
                            isSuccess = ok
                            if (ok) {

                                onDismiss()
                            }
                        }
                    }
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(CornerRadius.md),
                modifier = Modifier.testTag("forgot_pwd_confirm_btn")
            ) {
                Text(
                    text = if (isLoading) "Patientez..." else if (step == 1) "Continuer" else "Valider le mot de passe",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}
