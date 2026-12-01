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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PublishedWithChanges
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.ArchiveStatusFilter
import com.example.data.model.Property
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyWithDetails
import com.example.data.model.TransactionType
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.ButtonHeight
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatArchiveDate(timestamp: Long?): String {
    if (timestamp == null || timestamp <= 0L) return "Non renseignée"
    return SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date(timestamp))
}

private fun parseArchiveDateInput(dateText: String): Long? {
    val trimmed = dateText.trim()
    if (trimmed.isBlank()) return System.currentTimeMillis()
    return try {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).apply { isLenient = false }
        sdf.parse(trimmed)?.time
    } catch (_: Exception) {
        null
    }
}

@Composable
fun FinalizeTransactionDialog(
    property: Property,
    targetStatus: PropertyStatus,
    onConfirm: (finalPrice: Double?, transactionDate: Long, reason: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val isSale = targetStatus == PropertyStatus.SOLD
    val todayFormatted = remember { SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date()) }
    var finalPriceText by remember(property.id) { mutableStateOf(property.price.toLong().toString()) }
    var dateText by remember { mutableStateOf(todayFormatted) }
    var notesText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        icon = {
            Surface(
                shape = CircleShape,
                color = if (isSale) DesignColors.Sold.copy(alpha = 0.14f) else DesignColors.Rented.copy(alpha = 0.14f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (isSale) DesignColors.Sold else DesignColors.Rented,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = if (isSale) "Confirmer la vente du bien" else "Confirmer la location du bien",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Text(
                    text = property.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = RoundedCornerShape(CornerRadius.md),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Cette action retire immédiatement l'annonce des recherches et recommandations publiques, puis la transfère vers la rubrique Archives tout en conservant toutes les photos, contrats et documents juridiques.",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Spacing.sm)
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = DesignColors.Error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedTextField(
                    value = finalPriceText,
                    onValueChange = {
                        finalPriceText = it
                        errorMessage = null
                    },
                    label = {
                        Text(if (isSale) "Prix final de vente (Ar)" else "Loyer final mensuel (Ar / mois)")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finalize_price_input")
                )

                OutlinedTextField(
                    value = dateText,
                    onValueChange = {
                        dateText = it
                        errorMessage = null
                    },
                    label = { Text("Date de transaction (JJ/MM/AAAA)") },
                    placeholder = { Text("Ex: $todayFormatted") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finalize_date_input")
                )

                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Note ou référence (facultatif)") },
                    placeholder = { Text(if (isSale) "Ex: Acte notarié signé" else "Ex: Bail de 12 mois signé") },
                    maxLines = 3,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finalize_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedPrice = finalPriceText.trim()
                    val parsedPrice = if (trimmedPrice.isBlank()) {
                        null
                    } else {
                        trimmedPrice.toDoubleOrNull()
                    }
                    if (trimmedPrice.isNotBlank() && (parsedPrice == null || parsedPrice <= 0.0)) {
                        errorMessage = "Veuillez saisir un montant valide en Ariary."
                        return@Button
                    }
                    val parsedDate = parseArchiveDateInput(dateText)
                    if (parsedDate == null) {
                        errorMessage = "Format de date invalide. Utilisez JJ/MM/AAAA."
                        return@Button
                    }
                    onConfirm(parsedPrice, parsedDate, notesText.trim().ifBlank { null })
                },
                shape = RoundedCornerShape(CornerRadius.md),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSale) DesignColors.Sold else DesignColors.Rented
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_finalize_transaction_btn")
            ) {
                Text(
                    text = if (isSale) "Confirmer vendu" else "Confirmer loué",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("cancel_finalize_transaction_btn")
            ) {
                Text("Annuler")
            }
        }
    )
}

@Composable
fun ManualArchiveDialog(
    property: Property,
    onConfirm: (reason: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var reasonText by remember { mutableStateOf("") }
    val presets = listOf(
        "Bien temporairement indisponible",
        "Négociation en cours",
        "Travaux / rénovation",
        "Retrait volontaire"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        icon = {
            Surface(
                shape = CircleShape,
                color = Color(0xFF475569).copy(alpha = 0.14f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Archive,
                        contentDescription = null,
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "Archiver manuellement l'annonce ?",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Text(
                    text = property.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "L'annonce ne sera plus visible publiquement mais toutes ses données, photos, historiques et documents juridiques resteront conservés dans vos Archives. Vous pourrez la réactiver après vérification.",
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        val isPresetSelected = reasonText == preset
                        FilterChip(
                            selected = isPresetSelected,
                            onClick = { reasonText = preset },
                            label = { Text(preset, fontSize = 11.sp, fontWeight = if (isPresetSelected) FontWeight.SemiBold else FontWeight.Medium) },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isPresetSelected)
                        )
                    }
                }

                OutlinedTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it },
                    label = { Text("Motif d'archivage (facultatif)") },
                    placeholder = { Text("Ex: Retrait temporaire du marché") },
                    maxLines = 3,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_archive_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reasonText.trim().ifBlank { null }) },
                shape = RoundedCornerShape(CornerRadius.md),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF475569)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_manual_archive_btn")
            ) {
                Text("Confirmer l'archivage", fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Annuler")
            }
        }
    )
}

@Composable
fun ReactivatePropertyDialog(
    property: Property,
    isAdmin: Boolean,
    onConfirm: (confirmEndOfRental: Boolean, confirmAvailabilityChecked: Boolean, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val isSold = property.status == PropertyStatus.SOLD
    val isRented = property.status == PropertyStatus.RENTED
    var confirmEndOfRental by remember { mutableStateOf(false) }
    var confirmAvailabilityChecked by remember { mutableStateOf(false) }
    var noteText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        icon = {
            Surface(
                shape = CircleShape,
                color = if (isSold) DesignColors.ErrorContainer else DesignColors.SuccessContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isSold) Icons.Default.Lock else Icons.Default.PublishedWithChanges,
                        contentDescription = null,
                        tint = if (isSold) DesignColors.Error else DesignColors.Success,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = if (isSold) "Réactivation bloquée" else "Réactiver cette annonce ?",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Text(
                    text = property.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

                if (isSold) {
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.md),
                        color = DesignColors.ErrorContainer,
                        border = BorderStroke(1.dp, DesignColors.Error.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Un bien vendu ne peut pas être republié automatiquement. La vente transfère la propriété et clôture juridiquement l'annonce d'origine.",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = DesignColors.Error,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(Spacing.sm)
                        )
                    }
                } else {
                    Text(
                        text = if (isAdmin) {
                            "Après vérification, l'annonce sera republiée directement en statut Disponible."
                        } else {
                            "Après confirmation, l'annonce sera soumise à vérification administrative (statut En attente) avant remise en ligne."
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )

                    if (isRented) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { confirmEndOfRental = !confirmEndOfRental }
                        ) {
                            Checkbox(
                                checked = confirmEndOfRental,
                                onCheckedChange = { confirmEndOfRental = it },
                                colors = CheckboxDefaults.colors(checkedColor = DesignColors.Success),
                                modifier = Modifier.testTag("reactivate_end_rental_checkbox")
                            )
                            Text(
                                text = "Je confirme la fin effective du bail et la libération du logement (clôture le contrat actif).",
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { confirmAvailabilityChecked = !confirmAvailabilityChecked }
                    ) {
                        Checkbox(
                            checked = confirmAvailabilityChecked,
                            onCheckedChange = { confirmAvailabilityChecked = it },
                            colors = CheckboxDefaults.colors(checkedColor = DesignColors.Success),
                            modifier = Modifier.testTag("reactivate_availability_checkbox")
                        )
                        Text(
                            text = "Je confirme avoir vérifié que le bien est disponible, conforme et prêt à être remis sur le marché.",
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Note de vérification (facultatif)") },
                        placeholder = { Text("Ex: État des lieux de sortie validé") },
                        maxLines = 2,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (!isSold) {
                val canProceed = confirmAvailabilityChecked && (!isRented || confirmEndOfRental)
                Button(
                    onClick = { onConfirm(confirmEndOfRental, confirmAvailabilityChecked, noteText.trim()) },
                    enabled = canProceed,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_reactivate_btn")
                ) {
                    Text(
                        text = if (isAdmin) "Republier" else "Réactiver",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            } else {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(CornerRadius.md),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Compris")
                }
            }
        },
        dismissButton = {
            if (!isSold) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Annuler")
                }
            }
        }
    )
}

@Composable
fun ArchivesSection(
    archivedProperties: List<PropertyWithDetails>,
    isAdmin: Boolean,
    onOpenDetails: (Long) -> Unit,
    onOpenLegalDossier: (Long) -> Unit,
    onOpenHistory: (Property) -> Unit,
    onReactivateClick: (Property) -> Unit,
    modifier: Modifier = Modifier
) {
    var locationQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PropertyCategory.ALL) }
    var selectedArchiveStatus by remember { mutableStateOf(ArchiveStatusFilter.ALL) }

    val archiveCategories = remember {
        listOf(
            PropertyCategory.ALL,
            PropertyCategory.HOUSES,
            PropertyCategory.APARTMENTS,
            PropertyCategory.LANDS
        )
    }

    val filteredArchives = remember(archivedProperties, locationQuery, selectedCategory, selectedArchiveStatus) {
        val q = locationQuery.trim()
        archivedProperties.filter { item ->
            val prop = item.property
            val matchesStatus = selectedArchiveStatus.matches(prop.status)
            val matchesCategory = selectedCategory.matches(prop.propertyType)
            val matchesLocation = q.isBlank() || listOf(
                prop.title,
                prop.city,
                prop.district,
                prop.region,
                prop.adminDistrict,
                prop.commune,
                prop.fokontany,
                prop.quartier,
                prop.address
            ).any { it.contains(q, ignoreCase = true) }
            matchesStatus && matchesCategory && matchesLocation
        }
    }

    val soldCount = remember(archivedProperties) { archivedProperties.count { it.property.status == PropertyStatus.SOLD } }
    val rentedCount = remember(archivedProperties) { archivedProperties.count { it.property.status == PropertyStatus.RENTED } }
    val manualCount = remember(archivedProperties) { archivedProperties.count { it.property.status == PropertyStatus.ARCHIVED } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("archives_section_list"),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        // Summary Banner
        item {
            Card(
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAdmin) "Archives globales MadaImmo" else "Vos annonces archivées",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Les biens vendus, loués ou archivés conservent toutes leurs données, photos et dossiers juridiques.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        ArchiveKpiPill("Total", archivedProperties.size, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        ArchiveKpiPill("Vendus", soldCount, DesignColors.Sold, Modifier.weight(1f))
                        ArchiveKpiPill("Loués", rentedCount, DesignColors.Rented, Modifier.weight(1f))
                        ArchiveKpiPill("Manuels", manualCount, Color(0xFF475569), Modifier.weight(1f))
                    }
                }
            }
        }

        // Location Search Bar
        item {
            OutlinedTextField(
                value = locationQuery,
                onValueChange = { locationQuery = it },
                placeholder = { Text("Rechercher par localisation (commune, fokontany, quartier, ville...)", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Rechercher par localisation", modifier = Modifier.size(IconSize.md)) },
                trailingIcon = {
                    if (locationQuery.isNotEmpty()) {
                        IconButton(onClick = { locationQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Effacer la recherche", modifier = Modifier.size(IconSize.sm))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = madaOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("archives_location_search_input")
            )
        }

        // Category Filters (Tous, Maisons, Appartements, Terrains)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                items(archiveCategories) { category ->
                    val selected = selectedCategory == category
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = category },
                        label = { Text(category.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium) },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selected),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("archives_cat_${category.name.lowercase()}")
                    )
                }
            }
        }

        // Archive Status Filters (Tous, Vendu, Loué, Archivé manuellement)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                items(ArchiveStatusFilter.entries) { statusFilter ->
                    val selected = selectedArchiveStatus == statusFilter
                    val count = archivedProperties.count { statusFilter.matches(it.property.status) }
                    FilterChip(
                        selected = selected,
                        onClick = { selectedArchiveStatus = statusFilter },
                        label = { Text("${statusFilter.label} ($count)", fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium) },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selected),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = when (statusFilter) {
                                ArchiveStatusFilter.SOLD -> DesignColors.Sold
                                ArchiveStatusFilter.RENTED -> DesignColors.Rented
                                ArchiveStatusFilter.ARCHIVED -> Color(0xFF475569)
                                ArchiveStatusFilter.ALL -> DesignColors.Secondary
                            },
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("archives_status_${statusFilter.name.lowercase()}")
                    )
                }
            }
        }

        if (filteredArchives.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.Archive,
                    title = "Aucune annonce archivée",
                    description = "Aucun bien vendu, loué ou archivé manuellement ne correspond aux filtres sélectionnés.",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            items(filteredArchives, key = { it.property.id }) { item ->
                val prop = item.property
                Card(
                    shape = RoundedCornerShape(CornerRadius.lg),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("archive_card_${prop.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(Spacing.md),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = item.primaryImageUrl,
                                contentDescription = prop.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(CornerRadius.md))
                            )
                            Spacer(modifier = Modifier.width(Spacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MadaStatusBadge(status = prop.status)
                                    StatusPill(
                                        text = prop.propertyType.label,
                                        backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = prop.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = listOf(prop.effectiveQuartier, prop.effectiveFokontany, prop.effectiveCommune, prop.region)
                                            .filter { it.isNotBlank() }
                                            .distinctBy { it.lowercase() }
                                            .joinToString(" • "),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isAdmin) {
                                    Text(
                                        text = "Propriétaire : ${item.owner?.fullName ?: "Inconnu"}" +
                                            (item.agent?.let { " • Agent : ${it.fullName}" } ?: ""),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Transaction & Archive Metadata Box
                        Surface(
                            shape = RoundedCornerShape(CornerRadius.md),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(Spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val displayedPrice = prop.formattedFinalPrice ?: prop.formattedPrice
                                val txTypeLabel = (prop.finalizedTransactionType ?: prop.transactionType).label
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (prop.status == PropertyStatus.ARCHIVED) "Prix affiché :" else "Prix final ($txTypeLabel) :",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = displayedPrice,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (prop.transactionDate != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Date de transaction :", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatArchiveDate(prop.transactionDate), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Date d'archivage :", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatArchiveDate(prop.archivedAt ?: prop.updatedAt), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                if (!prop.archivedReason.isNullOrBlank()) {
                                    Text(
                                        text = "Motif : ${prop.archivedReason}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Action Buttons Row (Details, Legal Dossier, History)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenDetails(prop.id) },
                                shape = RoundedCornerShape(CornerRadius.sm),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("archive_detail_btn_${prop.id}")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Détails", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onOpenLegalDossier(prop.id) },
                                shape = RoundedCornerShape(CornerRadius.sm),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("archive_legal_btn_${prop.id}")
                            ) {
                                Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Dossier", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onOpenHistory(prop) },
                                shape = RoundedCornerShape(CornerRadius.sm),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("archive_history_btn_${prop.id}")
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Historique", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }

                        // Conditional Reactivation Row
                        if (prop.status == PropertyStatus.SOLD) {
                            Surface(
                                shape = RoundedCornerShape(CornerRadius.sm),
                                color = DesignColors.ErrorContainer.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("archive_sold_locked_${prop.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = "Réactivation bloquée",
                                        tint = DesignColors.Error,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Vente définitive • Réactivation automatique verrouillée",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = DesignColors.Error
                                    )
                                }
                            }
                        } else {
                            Button(
                                onClick = { onReactivateClick(prop) },
                                shape = RoundedCornerShape(CornerRadius.sm),
                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("archive_reactivate_btn_${prop.id}")
                            ) {
                                Icon(Icons.Default.PublishedWithChanges, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (prop.status == PropertyStatus.RENTED) "Fin de location : réactiver" else "Réactiver après vérification",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveKpiPill(
    label: String,
    count: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.md),
        color = accentColor.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = label,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
