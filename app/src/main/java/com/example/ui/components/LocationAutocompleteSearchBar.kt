package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LocationLevel
import com.example.data.model.LocationSuggestion
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing

/**
 * Barre de recherche géographique avancée à 3 niveaux (Commune -> Fokontany -> Quartier)
 * avec autocomplétion dynamique alimentée en temps réel depuis la base de données Room.
 */
@Composable
fun LocationAutocompleteSearchBar(
    query: String,
    selectedCommune: String?,
    selectedFokontany: String?,
    selectedQuartier: String?,
    suggestions: List<LocationSuggestion>,
    resultsCount: Int,
    onQueryChange: (String) -> Unit,
    onSelectSuggestion: (LocationSuggestion) -> Unit,
    onClearCommune: () -> Unit,
    onClearFokontany: () -> Unit,
    onClearQuartier: () -> Unit,
    onClearAllLocation: () -> Unit,
    modifier: Modifier = Modifier,
    onFilterClick: (() -> Unit)? = null,
    isFilterActive: Boolean = false,
    searchFieldTestTag: String = "search_text_field"
) {
    val focusManager = LocalFocusManager.current
    var isDropdownVisible by remember { mutableStateOf(false) }
    var activeLevelFilter by remember { mutableStateOf<LocationLevel?>(null) }
    val searchInteractionSource = remember { MutableInteractionSource() }

    // Ouvrir immédiatement la liste de suggestions dès qu'on clique/tape sur la barre,
    // même si le champ est vide ou déjà focalisé.
    LaunchedEffect(searchInteractionSource) {
        searchInteractionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) {
                isDropdownVisible = true
            }
        }
    }

    LaunchedEffect(selectedCommune, selectedFokontany) {
        activeLevelFilter = null
    }

    val dynamicPlaceholder = when {
        !selectedCommune.isNullOrBlank() && !selectedFokontany.isNullOrBlank() && selectedQuartier.isNullOrBlank() ->
            "Quartier dans $selectedFokontany..."
        !selectedCommune.isNullOrBlank() && selectedFokontany.isNullOrBlank() ->
            "Fokontany dans $selectedCommune ou mot-clé..."
        !selectedQuartier.isNullOrBlank() ->
            "Mot-clé dans $selectedQuartier..."
        else ->
            "Commune, fokontany ou quartier (ex: Antananarivo...)"
    }

    val hasAnyLocation = !selectedCommune.isNullOrBlank() ||
        !selectedFokontany.isNullOrBlank() ||
        !selectedQuartier.isNullOrBlank()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("location_autocomplete_container")
    ) {
        // Champ de saisie principal
        OutlinedTextField(
            value = query,
            onValueChange = { newValue ->
                activeLevelFilter = null
                onQueryChange(newValue)
                isDropdownVisible = true
            },
            interactionSource = searchInteractionSource,
            placeholder = {
                Text(
                    text = dynamicPlaceholder,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Rechercher une localisation",
                    tint = if (query.isNotBlank() || hasAnyLocation) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(IconSize.lg)
                )
            },
            trailingIcon = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    if (query.isNotBlank() || hasAnyLocation) {
                        IconButton(
                            onClick = {
                                onClearAllLocation()
                                isDropdownVisible = false
                                focusManager.clearFocus()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("clear_location_search_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Effacer la recherche",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(IconSize.md)
                            )
                        }
                    }

                    if (onFilterClick != null) {
                        IconButton(
                            onClick = {
                                isDropdownVisible = false
                                focusManager.clearFocus()
                                onFilterClick()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("open_filters_btn")
                        ) {
                            Box {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Filtres avancés",
                                    tint = if (isFilterActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(IconSize.lg)
                                )
                                if (isFilterActive) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .align(Alignment.TopEnd)
                                            .background(DesignColors.Secondary, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    isDropdownVisible = false
                    focusManager.clearFocus()
                }
            ),
            shape = RoundedCornerShape(CornerRadius.lg),
            colors = madaOutlinedTextFieldColors(highlightBorder = hasAnyLocation),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        isDropdownVisible = true
                    }
                }
                .testTag(searchFieldTestTag)
        )

        // Fil d'Ariane interactif à 3 niveaux : Commune -> Fokontany -> Quartier
        AnimatedVisibility(
            visible = hasAnyLocation,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.xs)
                    .horizontalScroll(rememberScrollState())
                    .testTag("location_breadcrumb_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!selectedCommune.isNullOrBlank()) {
                    LocationLevelPill(
                        levelLabel = "Commune",
                        value = selectedCommune,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onTapPill = { isDropdownVisible = true },
                        onClear = {
                            onClearCommune()
                            isDropdownVisible = false
                        },
                        testTag = "breadcrumb_commune_pill"
                    )
                }

                if (!selectedCommune.isNullOrBlank()) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )

                    if (!selectedFokontany.isNullOrBlank()) {
                        LocationLevelPill(
                            levelLabel = "Fokontany",
                            value = selectedFokontany,
                            containerColor = DesignColors.SecondaryContainer,
                            contentColor = DesignColors.Secondary,
                            onTapPill = { isDropdownVisible = true },
                            onClear = {
                                onClearFokontany()
                                isDropdownVisible = true
                            },
                            testTag = "breadcrumb_fokontany_pill"
                        )
                    } else {
                        PromptLevelPill(
                            label = "Choisir Fokontany",
                            onClick = { isDropdownVisible = true },
                            testTag = "prompt_fokontany_pill"
                        )
                    }
                }

                if (!selectedFokontany.isNullOrBlank()) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )

                    if (!selectedQuartier.isNullOrBlank()) {
                        LocationLevelPill(
                            levelLabel = "Quartier",
                            value = selectedQuartier,
                            containerColor = Color(0xFFE0F2FE),
                            contentColor = Color(0xFF0369A1),
                            onTapPill = { isDropdownVisible = true },
                            onClear = {
                                onClearQuartier()
                                isDropdownVisible = true
                            },
                            testTag = "breadcrumb_quartier_pill"
                        )
                    } else {
                        PromptLevelPill(
                            label = "Choisir Quartier",
                            onClick = { isDropdownVisible = true },
                            testTag = "prompt_quartier_pill"
                        )
                    }
                }
            }
        }

        // Liste déroulante d'autocomplétion directement sous la barre de recherche
        AnimatedVisibility(
            visible = isDropdownVisible,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Card(
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                elevation = CardDefaults.cardElevation(defaultElevation = Elevation.medium),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.xs)
                    .testTag("location_autocomplete_dropdown")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // En-tête contextuel du menu déroulant
                    val headerTitle = when {
                        query.isNotBlank() -> "Suggestions pour « ${query.trim()} »"
                        !selectedCommune.isNullOrBlank() && !selectedFokontany.isNullOrBlank() ->
                            "Quartiers dans $selectedFokontany"
                        !selectedCommune.isNullOrBlank() ->
                            "Fokontany dans $selectedCommune"
                        else ->
                            "Localisations Madagascar (24 régions)"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .padding(start = Spacing.md, end = Spacing.xs, top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = headerTitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        TextButton(
                            onClick = {
                                isDropdownVisible = false
                                focusManager.clearFocus()
                            },
                            contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 2.dp),
                            modifier = Modifier.testTag("close_autocomplete_dropdown_btn")
                        ) {
                            Text(
                                text = "Voir $resultsCount bien(s)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Fermer les suggestions",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    // Filtres rapides par niveau lorsque plusieurs niveaux sont proposés
                    val availableLevels = remember(suggestions) {
                        suggestions.map { it.level }.distinct()
                    }
                    if (availableLevels.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = Spacing.md, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DropdownLevelChip(
                                label = "Toutes",
                                selected = activeLevelFilter == null,
                                onClick = { activeLevelFilter = null },
                                testTag = "level_filter_all"
                            )
                            if (availableLevels.contains(LocationLevel.COMMUNE)) {
                                DropdownLevelChip(
                                    label = "Communes",
                                    selected = activeLevelFilter == LocationLevel.COMMUNE,
                                    onClick = {
                                        activeLevelFilter = if (activeLevelFilter == LocationLevel.COMMUNE) null else LocationLevel.COMMUNE
                                    },
                                    testTag = "level_filter_commune"
                                )
                            }
                            if (availableLevels.contains(LocationLevel.FOKONTANY)) {
                                DropdownLevelChip(
                                    label = "Fokontany",
                                    selected = activeLevelFilter == LocationLevel.FOKONTANY,
                                    onClick = {
                                        activeLevelFilter = if (activeLevelFilter == LocationLevel.FOKONTANY) null else LocationLevel.FOKONTANY
                                    },
                                    testTag = "level_filter_fokontany"
                                )
                            }
                            if (availableLevels.contains(LocationLevel.QUARTIER)) {
                                DropdownLevelChip(
                                    label = "Quartiers",
                                    selected = activeLevelFilter == LocationLevel.QUARTIER,
                                    onClick = {
                                        activeLevelFilter = if (activeLevelFilter == LocationLevel.QUARTIER) null else LocationLevel.QUARTIER
                                    },
                                    testTag = "level_filter_quartier"
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

                    val displayedSuggestions = remember(suggestions, activeLevelFilter) {
                        if (activeLevelFilter == null) suggestions
                        else suggestions.filter { it.level == activeLevelFilter }
                    }

                    if (displayedSuggestions.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Spacing.md),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (query.isNotBlank()) {
                                    "Aucune commune, fokontany ou quartier ne correspond à « ${query.trim()} »."
                                } else {
                                    "Aucun sous-niveau supplémentaire enregistré pour cette zone."
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp)
                                .testTag("location_suggestions_list")
                        ) {
                            items(
                                items = displayedSuggestions,
                                key = { "${it.level.name}_${it.commune}_${it.fokontany}_${it.value}" }
                            ) { suggestion ->
                                LocationSuggestionRow(
                                    suggestion = suggestion,
                                    onClick = {
                                        activeLevelFilter = null
                                        onSelectSuggestion(suggestion)
                                        // Garder la liste déroulante ouverte pour enchaîner Commune -> Fokontany -> Quartier,
                                        // puis fermer automatiquement dès qu'un Quartier final est sélectionné.
                                        if (suggestion.level == LocationLevel.QUARTIER) {
                                            isDropdownVisible = false
                                            focusManager.clearFocus()
                                        }
                                    }
                                )
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f),
                                    modifier = Modifier.padding(horizontal = Spacing.md)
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
private fun DropdownLevelChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.pill),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = madaChipBorder(selected),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun LocationSuggestionRow(
    suggestion: LocationSuggestion,
    onClick: () -> Unit
) {
    val (icon, badgeBg, badgeFg) = when (suggestion.level) {
        LocationLevel.COMMUNE -> Triple(
            Icons.Default.LocationCity,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        LocationLevel.FOKONTANY -> Triple(
            Icons.Default.Place,
            DesignColors.SecondaryContainer,
            DesignColors.Secondary
        )
        LocationLevel.QUARTIER -> Triple(
            Icons.Default.LocationOn,
            Color(0xFFE0F2FE),
            Color(0xFF0369A1)
        )
    }

    val regionDistrictSuffix = buildString {
        if (suggestion.district.isNotBlank() && !suggestion.district.equals(suggestion.commune, ignoreCase = true)) {
            append(suggestion.district)
        }
        if (suggestion.region.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(suggestion.region)
        }
    }

    val contextSubtitle = when (suggestion.level) {
        LocationLevel.COMMUNE -> if (regionDistrictSuffix.isNotBlank()) {
            "Commune • $regionDistrictSuffix"
        } else {
            "Commune • Sélectionner pour voir les fokontany"
        }
        LocationLevel.FOKONTANY -> buildString {
            append("Commune : ${suggestion.commune}")
            if (suggestion.region.isNotBlank()) append(" (${suggestion.region})")
        }
        LocationLevel.QUARTIER -> buildString {
            append("${suggestion.fokontany} • ${suggestion.commune}")
            if (suggestion.region.isNotBlank()) append(" (${suggestion.region})")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm)
            .testTag("location_suggestion_${suggestion.level.name.lowercase()}_${suggestion.value}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Surface(
            shape = CircleShape,
            color = badgeBg,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = suggestion.level.label,
                    tint = badgeFg,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = suggestion.value,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = contextSubtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(CornerRadius.pill),
                color = badgeBg
            ) {
                Text(
                    text = suggestion.level.label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Text(
                text = if (suggestion.propertyCount > 0) {
                    "${suggestion.propertyCount} bien${if (suggestion.propertyCount > 1) "s" else ""}"
                } else {
                    "Catalogue"
                },
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LocationLevelPill(
    levelLabel: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    onTapPill: () -> Unit,
    onClear: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.pill),
        color = containerColor,
        modifier = Modifier
            .clickable(onClick = onTapPill)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "$levelLabel: $value",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Retirer $levelLabel",
                tint = contentColor,
                modifier = Modifier
                    .size(15.dp)
                    .clickable(onClick = onClear)
                    .testTag("${testTag}_clear")
            )
        }
    }
}

@Composable
private fun PromptLevelPill(
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.pill),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
