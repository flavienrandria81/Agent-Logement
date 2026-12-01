package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.Property
import com.example.data.model.PropertyType
import com.example.data.model.PropertyWithDetails
import com.example.data.model.TransactionType
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import kotlinx.coroutines.delay

data class OsmMadagascarCity(
    val name: String,
    val geoPoint: GeoPoint,
    val zoom: Double,
    val icon: String
)

val OSM_MADAGASCAR_CITIES = listOf(
    OsmMadagascarCity("Toute l'île", GeoPoint(-18.8, 47.0), 6.5, "🇲🇬"),
    OsmMadagascarCity("Antananarivo", GeoPoint(-18.8792, 47.5079), 13.0, "🏙️"),
    OsmMadagascarCity("Nosy Be", GeoPoint(-13.3500, 48.2700), 12.0, "🏝️"),
    OsmMadagascarCity("Toamasina", GeoPoint(-18.1500, 49.4100), 13.0, "🚢"),
    OsmMadagascarCity("Mahajanga", GeoPoint(-15.7167, 46.3167), 12.5, "☀️"),
    OsmMadagascarCity("Antsiranana", GeoPoint(-12.2800, 49.2917), 12.5, "⛵")
)

/**
 * Vue cartographique interactive basée sur OpenStreetMap (OSM)
 * 100% libre et gratuite, sans clé API Google Maps ni carte bancaire.
 * Intègre la recherche par zone géographique visible ou sélectionnée via osmdroid BoundingBox et Polygon.
 */
@Composable
fun OsmPropertyMapView(
    properties: List<PropertyWithDetails>,
    selectedPropertyId: Long?,
    onSelectProperty: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onSearchInZone: ((minLat: Double, maxLat: Double, minLon: Double, maxLon: Double, label: String) -> Unit)? = null,
    onClearZone: (() -> Unit)? = null,
    isZoneFilterActive: Boolean = false,
    activeZoneLabel: String? = null
) {
    val context = LocalContext.current

    // Initialisation de la configuration OSM avec User-Agent respectueux de la politique OpenStreetMap
    remember {
        val sharedPrefs = context.getSharedPreferences("madaimmo_osm_prefs", Context.MODE_PRIVATE)
        Configuration.getInstance().load(context, sharedPrefs)
        Configuration.getInstance().userAgentValue = context.packageName
        true
    }

    var focusedPropertyId by remember { mutableStateOf<Long?>(selectedPropertyId) }
    var selectedCityName by remember { mutableStateOf("Toute l'île") }
    var mapViewInstance by remember { mutableStateOf<MapView?>(null) }
    var locationOverlayInstance by remember { mutableStateOf<MyLocationNewOverlay?>(null) }
    var isLocating by remember { mutableStateOf(false) }
    var locationBannerMessage by remember { mutableStateOf<String?>(null) }

    // Zone géographique active délimitée
    var activeBoundingBox by remember { mutableStateOf<BoundingBox?>(null) }
    var zonePolygonOverlay by remember { mutableStateOf<Polygon?>(null) }

    // Demande d'autorisation de localisation à l'exécution (Runtime Permission)
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            locationOverlayInstance?.enableMyLocation()
            isLocating = true
            locationBannerMessage = "Recherche de votre position GPS..."
            locationOverlayInstance?.runOnFirstFix {
                val loc = locationOverlayInstance?.myLocation
                if (loc != null) {
                    mapViewInstance?.post {
                        mapViewInstance?.controller?.animateTo(loc)
                        mapViewInstance?.controller?.setZoom(15.5)
                        isLocating = false
                        locationBannerMessage = "Position actuelle trouvée"
                    }
                }
            }
        } else {
            locationBannerMessage = "Autorisation de localisation refusée"
        }
    }

    // Activer l'overlay de position au démarrage si l'autorisation est déjà accordée
    LaunchedEffect(locationOverlayInstance) {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            locationOverlayInstance?.enableMyLocation()
        }
    }

    // Disparition automatique du message d'état après 3.5 secondes
    LaunchedEffect(locationBannerMessage) {
        if (locationBannerMessage != null && !isLocating) {
            delay(3500)
            locationBannerMessage = null
        }
    }

    // Déclencher la recherche dans la zone visible actuelle de la carte
    val triggerSearchInCurrentZone: () -> Unit = {
        val mapView = mapViewInstance
        if (mapView != null) {
            val bb = mapView.boundingBox
            if (bb != null) {
                activeBoundingBox = bb
                val minLat = minOf(bb.latSouth, bb.latNorth)
                val maxLat = maxOf(bb.latSouth, bb.latNorth)
                val minLon = minOf(bb.lonWest, bb.lonEast)
                val maxLon = maxOf(bb.lonWest, bb.lonEast)

                val label = if (selectedCityName != "Toute l'île") {
                    "Zone $selectedCityName délimitée"
                } else {
                    "Zone cartographique visible"
                }

                // Mettre à jour le polygone de contour de zone
                updateZonePolygon(mapView, bb)
                locationBannerMessage = "Recherche appliquée à la zone visible (${properties.size} bien(s))"
                onSearchInZone?.invoke(minLat, maxLat, minLon, maxLon, label)
            }
        }
    }

    // Réinitialiser la zone géographique
    val resetZoneSearch: () -> Unit = {
        activeBoundingBox = null
        val mapView = mapViewInstance
        if (mapView != null) {
            mapView.overlays.removeAll { it is Polygon }
            mapView.invalidate()
        }
        locationBannerMessage = "Zone géographique effacée - Affichage complet"
        onClearZone?.invoke()
    }

    // Action déclenchée par le bouton 'Ma position'
    val onMyLocationClicked: () -> Unit = {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            locationOverlayInstance?.enableMyLocation()
            val currentLocation = locationOverlayInstance?.myLocation
            if (currentLocation != null) {
                mapViewInstance?.controller?.animateTo(currentLocation)
                mapViewInstance?.controller?.setZoom(15.5)
                locationBannerMessage = "Centré sur votre position"
            } else {
                isLocating = true
                locationBannerMessage = "Recherche du signal GPS..."
                locationOverlayInstance?.runOnFirstFix {
                    val fixedLocation = locationOverlayInstance?.myLocation
                    if (fixedLocation != null) {
                        mapViewInstance?.post {
                            mapViewInstance?.controller?.animateTo(fixedLocation)
                            mapViewInstance?.controller?.setZoom(15.5)
                            isLocating = false
                            locationBannerMessage = "Position actuelle trouvée"
                        }
                    }
                }
            }
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Synchronisation avec une sélection externe
    LaunchedEffect(selectedPropertyId) {
        if (selectedPropertyId != null) {
            focusedPropertyId = selectedPropertyId
            val match = properties.firstOrNull { it.property.id == selectedPropertyId }
            if (match != null && mapViewInstance != null) {
                mapViewInstance?.controller?.animateTo(
                    GeoPoint(match.property.latitude, match.property.longitude)
                )
                mapViewInstance?.controller?.setZoom(14.5)
            }
        }
    }

    val focusedProperty = properties.firstOrNull { it.property.id == focusedPropertyId }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(CornerRadius.lg))
            .testTag("osm_map_container")
    ) {
        // Vue cartographique OpenStreetMap
        AndroidView(
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                    controller.setZoom(6.8)
                    controller.setCenter(GeoPoint(-18.8792, 47.5079)) // Madagascar / Antananarivo

                    // Intégration de MyLocationNewOverlay pour afficher la position de l'utilisateur
                    val myLocOverlay = MyLocationNewOverlay(GpsMyLocationProvider(ctx), this).apply {
                        setDrawAccuracyEnabled(true)
                    }
                    overlays.add(myLocOverlay)
                    locationOverlayInstance = myLocOverlay

                    // Marqueurs initiaux
                    updateOsmMarkers(this, properties, focusedPropertyId) { clickedId ->
                        focusedPropertyId = clickedId
                    }

                    mapViewInstance = this
                }
            },
            update = { mapView ->
                mapViewInstance = mapView
                updateOsmMarkers(mapView, properties, focusedPropertyId) { clickedId ->
                    focusedPropertyId = clickedId
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        DisposableEffect(Unit) {
            onDispose {
                locationOverlayInstance?.disableMyLocation()
                mapViewInstance?.onDetach()
            }
        }

        // =========================================================================
        // BANDEAU SUPÉRIEUR : SÉLECTEUR DE VILLES MALGACHES
        // =========================================================================
        Surface(
            shape = RoundedCornerShape(CornerRadius.pill),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            shadowElevation = Elevation.low,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = Spacing.sm, start = Spacing.sm, end = Spacing.sm)
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.xs, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OSM_MADAGASCAR_CITIES.forEach { city ->
                    val isSelected = selectedCityName == city.name
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedCityName = city.name
                            mapViewInstance?.controller?.animateTo(city.geoPoint)
                            mapViewInstance?.controller?.setZoom(city.zoom)
                        },
                        label = {
                            Text(
                                text = "${city.icon} ${city.name}",
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        ),
                        border = madaChipBorder(isSelected),
                        shape = RoundedCornerShape(CornerRadius.pill),
                        modifier = Modifier.testTag("osm_city_chip_${city.name.lowercase().replace(" ", "_")}")
                    )
                }
            }
        }

        // =========================================================================
        // BANNIÈRE D'ÉTAT DU SIGNAL GPS / MA POSITION
        // =========================================================================
        AnimatedVisibility(
            visible = locationBannerMessage != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 58.dp)
        ) {
            locationBannerMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(CornerRadius.pill),
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f),
                    shadowElevation = Elevation.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isLocating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(Spacing.xs))
                        }
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // =========================================================================
        // CONTRÔLES FLOTTANTS : MA POSITION, ZOOM (+/-) ET RECENTRAGE
        // =========================================================================
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            horizontalAlignment = Alignment.End
        ) {
            // Bouton 'Ma position' avec MyLocationNewOverlay
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = Elevation.high,
                border = BorderStroke(1.5.dp, Color.White),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = onMyLocationClicked,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("osm_my_location_btn")
                ) {
                    if (isLocating) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            Icons.Default.MyLocation,
                            contentDescription = "Ma position",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Zoom Avant (+)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = Elevation.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.size(44.dp)
            ) {
                IconButton(
                    onClick = { mapViewInstance?.controller?.zoomIn() },
                    modifier = Modifier.fillMaxSize().testTag("osm_zoom_in_btn")
                ) {
                    Icon(
                        Icons.Default.ZoomIn,
                        contentDescription = "Zoom avant",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Zoom Arrière (-)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = Elevation.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.size(44.dp)
            ) {
                IconButton(
                    onClick = { mapViewInstance?.controller?.zoomOut() },
                    modifier = Modifier.fillMaxSize().testTag("osm_zoom_out_btn")
                ) {
                    Icon(
                        Icons.Default.ZoomOut,
                        contentDescription = "Zoom arrière",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Recentrer sur Antananarivo
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = Elevation.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.size(44.dp)
            ) {
                IconButton(
                    onClick = {
                        selectedCityName = "Antananarivo"
                        mapViewInstance?.controller?.animateTo(GeoPoint(-18.8792, 47.5079))
                        mapViewInstance?.controller?.setZoom(13.0)
                    },
                    modifier = Modifier.fillMaxSize().testTag("osm_recenter_btn")
                ) {
                    Icon(
                        Icons.Default.Place,
                        contentDescription = "Recentrer Antananarivo",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // =========================================================================
        // BOUTON FLOTTANT CENTRAL : RECHERCHER DANS CETTE ZONE
        // =========================================================================
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (locationBannerMessage != null) 96.dp else 52.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(CornerRadius.pill),
                color = if (isZoneFilterActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = Elevation.medium,
                border = BorderStroke(1.5.dp, if (isZoneFilterActive) Color.White else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier
                    .testTag("osm_search_in_zone_fab")
            ) {
                Row(
                    modifier = Modifier
                        .clickable {
                            if (isZoneFilterActive) {
                                resetZoneSearch()
                            } else {
                                triggerSearchInCurrentZone()
                            }
                        }
                        .padding(horizontal = Spacing.md, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isZoneFilterActive) Icons.Default.Close else Icons.Default.CropFree,
                        contentDescription = null,
                        tint = if (isZoneFilterActive) Color.White else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text(
                        text = if (isZoneFilterActive) {
                            "Effacer la zone (${properties.size} bien(s))"
                        } else {
                            "Rechercher dans cette zone"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isZoneFilterActive) Color.White else MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (isZoneFilterActive) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(CornerRadius.pill),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier.testTag("osm_zone_active_badge")
                ) {
                    Text(
                        text = "📍 ${activeZoneLabel ?: "Zone délimitée"} • ${properties.size} annonce(s)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // =========================================================================
        // ATTRIBUTION OFFICIELLE OPENSTREETMAP (Obligation légale & transparence)
        // =========================================================================
        Surface(
            shape = RoundedCornerShape(CornerRadius.pill),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = Spacing.md, bottom = if (focusedProperty != null) 160.dp else Spacing.md)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "© OpenStreetMap contributeurs",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // =========================================================================
        // CARTE D'APERÇU DU BIEN SÉLECTIONNÉ (Bas de l'écran)
        // =========================================================================
        AnimatedVisibility(
            visible = focusedProperty != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(Spacing.md)
        ) {
            focusedProperty?.let { propertyWithDetails ->
                OsmPropertyPreviewCard(
                    propertyWithDetails = propertyWithDetails,
                    onDismiss = { focusedPropertyId = null },
                    onOpenDetail = { onSelectProperty(propertyWithDetails.property.id) }
                )
            }
        }
    }
}

/**
 * Dessine ou met à jour le polygone de la zone délimitée sur la carte osmdroid
 */
private fun updateZonePolygon(mapView: MapView, boundingBox: BoundingBox) {
    // Supprimer les anciens polygones de zone
    mapView.overlays.removeAll { it is Polygon }

    val polygon = Polygon(mapView).apply {
        // Points du rectangle délimitant la zone
        val p1 = GeoPoint(boundingBox.latNorth, boundingBox.lonWest)
        val p2 = GeoPoint(boundingBox.latNorth, boundingBox.lonEast)
        val p3 = GeoPoint(boundingBox.latSouth, boundingBox.lonEast)
        val p4 = GeoPoint(boundingBox.latSouth, boundingBox.lonWest)
        setPoints(listOf(p1, p2, p3, p4, p1))

        // Style moderne : Bleu semi-transparent avec bordure contrastée
        fillColor = 0x222563EB // Bleu primaire avec ~14% d'opacité
        strokeColor = 0xFF2563EB.toInt() // Bordure bleu vive
        strokeWidth = 3.5f
        title = "Périmètre de recherche"
    }

    mapView.overlays.add(0, polygon) // Ajouter en arrière-plan sous les marqueurs
    mapView.invalidate()
}

/**
 * Met à jour les repères sur la MapView OpenStreetMap
 */
private fun updateOsmMarkers(
    mapView: MapView,
    properties: List<PropertyWithDetails>,
    focusedPropertyId: Long?,
    onMarkerClick: (Long) -> Unit
) {
    // Supprimer les anciens marqueurs de biens
    mapView.overlays.removeAll { it is Marker }

    val context = mapView.context
    properties.forEach { item ->
        val prop = item.property
        val isSelected = prop.id == focusedPropertyId

        val marker = Marker(mapView).apply {
            position = GeoPoint(prop.latitude, prop.longitude)
            title = prop.title
            subDescription = prop.formattedPrice
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            icon = createOsmMarkerDrawable(context, prop, isSelected)
            setOnMarkerClickListener { _, _ ->
                onMarkerClick(prop.id)
                mapView.controller.animateTo(GeoPoint(prop.latitude, prop.longitude))
                true
            }
        }
        mapView.overlays.add(marker)
    }
    mapView.invalidate()
}

/**
 * Génère un repère visuel dynamique et esthétique pour OpenStreetMap
 */
private fun createOsmMarkerDrawable(
    context: Context,
    property: Property,
    isSelected: Boolean
): Drawable {
    val density = context.resources.displayMetrics.density
    val width = ((if (isSelected) 44 else 34) * density).toInt()
    val height = ((if (isSelected) 56 else 44) * density).toInt()

    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Couleur selon le type de transaction (Bleu = Location, Ambre = Vente)
    val baseColor = when (property.transactionType) {
        TransactionType.RENT -> 0xFF2563EB.toInt()
        TransactionType.SALE -> 0xFFD97706.toInt()
    }

    val centerX = width / 2f
    val radius = width * 0.40f
    val centerY = radius + (4 * density)

    // Ombre sous le marqueur
    paint.color = 0x40000000
    canvas.drawCircle(centerX, height - (4 * density), 6 * density, paint)

    // Pointe inférieure du repère
    val path = Path().apply {
        moveTo(centerX - (radius * 0.70f), centerY + (radius * 0.20f))
        lineTo(centerX, height - (6 * density))
        lineTo(centerX + (radius * 0.70f), centerY + (radius * 0.20f))
        close()
    }
    paint.color = baseColor
    paint.style = Paint.Style.FILL
    canvas.drawPath(path, paint)

    // Corps circulaire du repère
    canvas.drawCircle(centerX, centerY, radius, paint)

    // Bordure blanche extérieure
    paint.color = android.graphics.Color.WHITE
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = if (isSelected) 3f * density else 2f * density
    canvas.drawCircle(centerX, centerY, radius, paint)
    canvas.drawPath(path, paint)

    // Halo doré si sélectionné
    if (isSelected) {
        paint.color = 0xFFF59E0B.toInt()
        paint.strokeWidth = 2f * density
        canvas.drawCircle(centerX, centerY, radius + (3 * density), paint)
    }

    // Pastille blanche intérieure
    paint.style = Paint.Style.FILL
    paint.color = android.graphics.Color.WHITE
    canvas.drawCircle(centerX, centerY, radius * 0.55f, paint)

    // Symbole distinctif selon le type de bien
    paint.color = baseColor
    paint.textSize = 11f * density
    paint.textAlign = Paint.Align.CENTER
    val symbol = when (property.propertyType) {
        PropertyType.HOUSE -> "H"
        PropertyType.APARTMENT -> "A"
        PropertyType.LAND -> "T"
        PropertyType.VILLA -> "V"
        else -> "B"
    }
    val textY = centerY - ((paint.descent() + paint.ascent()) / 2f)
    canvas.drawText(symbol, centerX, textY, paint)

    return BitmapDrawable(context.resources, bitmap)
}

/**
 * Carte d'aperçu dynamique du bien affichée en bas de l'écran cartographique OSM
 */
@Composable
fun OsmPropertyPreviewCard(
    propertyWithDetails: PropertyWithDetails,
    onDismiss: () -> Unit,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prop = propertyWithDetails.property
    val context = LocalContext.current
    val photoUrl = propertyWithDetails.images.firstOrNull()?.imageUrl.orEmpty()

    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.high),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("osm_property_preview_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Vignette Photo
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(RoundedCornerShape(CornerRadius.md))
            ) {
                val imageRequest = remember(photoUrl) {
                    ImageRequest.Builder(context)
                        .data(photoUrl)
                        .crossfade(true)
                        .error(R.drawable.hero_real_estate)
                        .fallback(R.drawable.hero_real_estate)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = prop.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Badge Transaction
                Surface(
                    color = if (prop.transactionType == TransactionType.RENT) DesignColors.PrimaryLight else DesignColors.Secondary,
                    shape = RoundedCornerShape(bottomEnd = CornerRadius.sm),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        text = prop.transactionType.label.uppercase(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(Spacing.sm))

            // Infos du bien
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = prop.formattedPrice,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Fermer",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Text(
                    text = prop.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${prop.district}, ${prop.city}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Caractéristiques
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (prop.area > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.SquareFoot,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "${prop.area.toInt()} m²",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (prop.bedrooms > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Bed,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "${prop.bedrooms} ch.",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Bouton Consulter
                    Button(
                        onClick = onOpenDetail,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 2.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("osm_card_view_details_btn")
                    ) {
                        Text("Consulter", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.width(Spacing.xxs))
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(IconSize.xs)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Mini-carte OpenStreetMap pour l'écran de détail d'un bien
 */
@Composable
fun OsmMiniMapView(
    latitude: Double,
    longitude: Double,
    property: Property,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    remember {
        val sharedPrefs = context.getSharedPreferences("madaimmo_osm_prefs", Context.MODE_PRIVATE)
        Configuration.getInstance().load(context, sharedPrefs)
        Configuration.getInstance().userAgentValue = context.packageName
        true
    }

    var miniMapInstance by remember { mutableStateOf<MapView?>(null) }

    AndroidView(
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(false)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                controller.setZoom(14.5)
                val targetPoint = GeoPoint(latitude, longitude)
                controller.setCenter(targetPoint)

                val marker = Marker(this).apply {
                    position = targetPoint
                    title = property.title
                    subDescription = property.formattedPrice
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    icon = createOsmMarkerDrawable(ctx, property, true)
                }
                overlays.add(marker)
                miniMapInstance = this
            }
        },
        update = { mapView ->
            miniMapInstance = mapView
            val targetPoint = GeoPoint(latitude, longitude)
            mapView.controller.setCenter(targetPoint)
        },
        modifier = modifier
    )

    DisposableEffect(Unit) {
        onDispose {
            miniMapInstance?.onDetach()
        }
    }
}
