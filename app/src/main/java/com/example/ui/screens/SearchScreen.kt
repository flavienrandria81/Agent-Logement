package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import com.example.data.model.AvailabilityFilter
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyType
import com.example.data.model.TransactionType
import com.example.ui.components.PropertyComparatorDialog
import com.example.ui.components.CreateAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FilterBottomSheet
import com.example.ui.components.LocationAutocompleteSearchBar
import com.example.ui.components.OsmPropertyMapView
import com.example.ui.components.InteractiveMapCanvas
import com.example.ui.components.PropertyCard
import com.example.ui.components.madaChipBorder
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.ButtonHeight
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SearchDisplayMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val filteredProperties by viewModel.filteredProperties.collectAsStateWithLifecycle()
    val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
    val locationSuggestions by viewModel.locationSuggestions.collectAsStateWithLifecycle()
    val locationHierarchyItems by viewModel.locationHierarchyItems.collectAsStateWithLifecycle()
    val displayMode by viewModel.searchDisplayMode.collectAsStateWithLifecycle()
    val selectedPropertyId by viewModel.selectedPropertyId.collectAsStateWithLifecycle()
    val mapFocusedPropertyId by viewModel.mapFocusedPropertyId.collectAsStateWithLifecycle()
    val isAuthenticated by viewModel.isAuthenticated.collectAsStateWithLifecycle()
    val comparedPropertyIds by viewModel.comparedPropertyIds.collectAsStateWithLifecycle()
    val comparedProperties by viewModel.comparedProperties.collectAsStateWithLifecycle()
    val comparedLegalStatus by viewModel.comparedPropertiesLegalStatus.collectAsStateWithLifecycle()
    val showComparatorDialog by viewModel.showComparatorDialog.collectAsStateWithLifecycle()
    var showCreateAlertDialog by remember { mutableStateOf(false) }
    var authRequiredAction by remember { mutableStateOf<String?>(null) }

    var showFilterSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Search Header Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md)
        ) {
            val isAdvancedFilterActive = searchFilter.maxPrice != null ||
                searchFilter.propertyType != null ||
                searchFilter.transactionType != null ||
                searchFilter.minBedrooms != null ||
                searchFilter.hasParking != null ||
                searchFilter.isLocationFilterActive

            LocationAutocompleteSearchBar(
                query = searchFilter.query,
                selectedCommune = searchFilter.commune,
                selectedFokontany = searchFilter.fokontany,
                selectedQuartier = searchFilter.quartier,
                suggestions = locationSuggestions,
                resultsCount = filteredProperties.size,
                onQueryChange = { viewModel.updateSearchQuery(it) },
                onSelectSuggestion = { viewModel.selectLocationSuggestion(it) },
                onClearCommune = { viewModel.selectCommune(null) },
                onClearFokontany = { viewModel.selectFokontany(null) },
                onClearQuartier = { viewModel.selectQuartier(null) },
                onClearAllLocation = { viewModel.clearLocationFilters() },
                onFilterClick = { showFilterSheet = true },
                isFilterActive = isAdvancedFilterActive,
                searchFieldTestTag = "search_query_input",
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(Spacing.xs))

            // Ligne 1 : Catégories de biens (Maisons, Appartements, Terrains, Commercial)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PropertyCategory.entries.forEach { cat ->
                    val isCatSelected = searchFilter.category == cat
                    FilterChip(
                        selected = isCatSelected,
                        onClick = { viewModel.updateCategory(cat) },
                        leadingIcon = {
                            val icon = when (cat) {
                                PropertyCategory.ALL -> Icons.Default.Search
                                PropertyCategory.HOUSES -> Icons.Default.Home
                                PropertyCategory.APARTMENTS -> Icons.Default.Apartment
                                PropertyCategory.LANDS -> Icons.Default.Place
                                PropertyCategory.COMMERCIAL -> Icons.Default.Apartment
                            }
                            Icon(
                                icon,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = if (isCatSelected) Color.White else MaterialTheme.colorScheme.primary
                            )
                        },
                        label = { Text(cat.label, fontSize = 12.sp, fontWeight = if (isCatSelected) FontWeight.SemiBold else FontWeight.Medium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        ),
                        border = madaChipBorder(isCatSelected),
                        shape = RoundedCornerShape(CornerRadius.pill),
                        modifier = Modifier.testTag("search_cat_${cat.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Ligne 2 : Modes de transaction & Disponibilité (Disponibles, À vendre, À louer uniquement)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvailabilityFilter.publicFilters.forEach { avail ->
                    val isAvailSelected = searchFilter.availability == avail
                    FilterChip(
                        selected = isAvailSelected,
                        onClick = { viewModel.updateAvailability(avail) },
                        label = { Text(avail.label, fontSize = 11.sp, fontWeight = if (isAvailSelected) FontWeight.SemiBold else FontWeight.Medium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = when (avail) {
                                AvailabilityFilter.FOR_SALE -> DesignColors.Sale
                                AvailabilityFilter.FOR_RENT -> DesignColors.Rent
                                else -> MaterialTheme.colorScheme.primary
                            },
                            selectedLabelColor = Color.White
                        ),
                        border = madaChipBorder(isAvailSelected),
                        shape = RoundedCornerShape(CornerRadius.pill),
                        modifier = Modifier.testTag("search_avail_${avail.name.lowercase()}")
                    )
                }
            }


            Spacer(modifier = Modifier.height(Spacing.xs))

            // Subheader Controls: Count & List/Map Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${filteredProperties.size} bien(s) trouvé(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (searchFilter.isGeoFilterActive) {
                        Surface(
                            shape = RoundedCornerShape(CornerRadius.pill),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clickable { viewModel.clearGeoFilter() }
                                .padding(top = 2.dp)
                                .testTag("active_geo_zone_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "📍 ${searchFilter.geoZoneLabel ?: "Zone carte"}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Effacer la zone",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    // Create Alert Pill Button
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.pill),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .clickable {
                                if (!isAuthenticated) {
                                    authRequiredAction = "Créer une alerte de recherche"
                                } else {
                                    showCreateAlertDialog = true
                                }
                            }
                            .testTag("create_alert_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.NotificationsActive,
                                contentDescription = "Créer une alerte",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Alerte",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // List vs Map Toggle Switch
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.pill),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            val isList = displayMode == SearchDisplayMode.LIST
                            Surface(
                                shape = RoundedCornerShape(CornerRadius.pill),
                                color = if (isList) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .testTag("list_mode_btn")
                            ) {
                                IconButton(
                                    onClick = { viewModel.setSearchDisplayMode(SearchDisplayMode.LIST) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.FormatListBulleted,
                                        contentDescription = "Liste",
                                        tint = if (isList) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(CornerRadius.pill),
                                color = if (!isList) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier
                                    .testTag("map_mode_btn")
                            ) {
                                IconButton(
                                    onClick = { viewModel.setSearchDisplayMode(SearchDisplayMode.MAP) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Map,
                                        contentDescription = "Carte",
                                        tint = if (!isList) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // View Mode: Map or List with Floating Comparator Bar
        Box(modifier = Modifier.fillMaxSize()) {
            if (displayMode == SearchDisplayMode.MAP) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = Spacing.md, vertical = Spacing.xs)
                ) {
                    OsmPropertyMapView(
                        properties = filteredProperties,
                        selectedPropertyId = mapFocusedPropertyId ?: selectedPropertyId,
                        onSelectProperty = { propId -> viewModel.openPropertyDetail(propId) },
                        onSearchInZone = { minLat, maxLat, minLon, maxLon, label ->
                            viewModel.searchByGeoBoundingBox(minLat, maxLat, minLon, maxLon, label)
                        },
                        onClearZone = {
                            viewModel.clearGeoFilter()
                        },
                        isZoneFilterActive = searchFilter.isGeoFilterActive,
                        activeZoneLabel = searchFilter.geoZoneLabel,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                if (filteredProperties.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Default.Search,
                        title = "Aucun logement ne correspond",
                        description = "Essayez d'élargir vos filtres ou de modifier votre terme de recherche.",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isTwoColumns = maxWidth >= 600.dp
                        if (isTwoColumns) {
                            val chunkedList = remember(filteredProperties) { filteredProperties.chunked(2) }
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(Spacing.md),
                                modifier = Modifier.fillMaxSize().testTag("search_results_list")
                            ) {
                                items(chunkedList, key = { chunk -> chunk.first().property.id }) { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
                                    ) {
                                        pair.forEach { item ->
                                            Box(modifier = Modifier.weight(1f)) {
                                                PropertyCard(
                                                    propertyDetails = item,
                                                    isCompared = comparedPropertyIds.contains(item.property.id),
                                                    onToggleCompare = { viewModel.toggleCompareProperty(item.property.id) },
                                                    onClick = { viewModel.openPropertyDetail(item.property.id) },
                                                    onToggleFavorite = {
                                                        if (!isAuthenticated) {
                                                            authRequiredAction = "Ajouter aux favoris"
                                                        } else {
                                                            viewModel.toggleFavorite(item.property.id)
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(Spacing.md),
                                modifier = Modifier.fillMaxSize().testTag("search_results_list")
                            ) {
                                items(filteredProperties, key = { it.property.id }) { item ->
                                    PropertyCard(
                                        propertyDetails = item,
                                        isCompared = comparedPropertyIds.contains(item.property.id),
                                        onToggleCompare = { viewModel.toggleCompareProperty(item.property.id) },
                                        onClick = { viewModel.openPropertyDetail(item.property.id) },
                                        onToggleFavorite = {
                                            if (!isAuthenticated) {
                                                authRequiredAction = "Ajouter aux favoris"
                                            } else {
                                                viewModel.toggleFavorite(item.property.id)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Comparator Bar
            if (comparedPropertyIds.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(CornerRadius.pill),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = Spacing.lg)
                        .clickable { viewModel.openComparator() }
                        .testTag("floating_comparator_bar")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.CompareArrows,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(
                            text = "Comparateur (${comparedPropertyIds.size}/3)",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Surface(
                            shape = RoundedCornerShape(CornerRadius.pill),
                            color = Color.White.copy(alpha = 0.25f)
                        ) {
                            Text(
                                text = "Comparer",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showComparatorDialog) {
        PropertyComparatorDialog(
            comparedProperties = comparedProperties,
            legalStatusMap = comparedLegalStatus,
            onDismiss = { viewModel.closeComparator() },
            onRemoveProperty = { id -> viewModel.removeComparedProperty(id) },
            onClearAll = { viewModel.clearComparedProperties() },
            onOpenPropertyDetail = { id -> viewModel.openPropertyDetail(id) }
        )
    }

    if (showCreateAlertDialog) {
        CreateAlertDialog(
            initialCity = searchFilter.commune ?: searchFilter.query.ifBlank { "" },
            initialQuery = searchFilter.query,
            initialPropertyType = searchFilter.propertyType,
            initialTransactionType = searchFilter.transactionType,
            initialMaxPrice = searchFilter.maxPrice,
            onConfirm = { title, query, city, propertyType, transactionType, maxPrice, minArea ->
                viewModel.createSearchAlert(
                    title = title,
                    query = query,
                    city = city,
                    propertyType = propertyType,
                    transactionType = transactionType,
                    maxPrice = maxPrice,
                    minArea = minArea
                )
            },
            onDismiss = { showCreateAlertDialog = false }
        )
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            sheetState = sheetState,
            currentFilter = searchFilter,
            onApplyFilter = { newFilter -> viewModel.applySearchFilter(newFilter) },
            onDismiss = { showFilterSheet = false },
            locationHierarchyItems = locationHierarchyItems
        )
    }

    if (authRequiredAction != null) {
        val actionName = authRequiredAction!!
        AlertDialog(
            onDismissRequest = { authRequiredAction = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            icon = {
                Surface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            },
            title = {
                Text(
                    text = "Connexion requise",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "Pour pouvoir \"$actionName\", vous devez disposer d'un compte actif sur la plateforme.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Button(
                        onClick = {
                            authRequiredAction = null
                            viewModel.requestAuth("LOGIN")
                        },
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().height(ButtonHeight.standard)
                    ) {
                        Text("Se connecter", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            authRequiredAction = null
                            viewModel.requestAuth("REGISTER")
                        },
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier.fillMaxWidth().height(ButtonHeight.standard)
                    ) {
                        Text("Créer un compte", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { authRequiredAction = null },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Continuer la recherche", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}