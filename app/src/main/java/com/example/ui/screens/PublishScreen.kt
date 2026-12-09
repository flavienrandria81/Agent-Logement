package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.compose.material.icons.filled.CameraAlt
import java.io.File
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.HourglassTop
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.ui.components.madaChipBorder
import com.example.ui.components.madaOutlinedTextFieldColors
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.ButtonHeight
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import com.example.ui.viewmodel.MainViewModel
import com.example.util.LocationSuggestionEngine

val SAMPLE_PHOTOS = listOf(
    "https://images.unsplash.com/photo-1600585154340-be6161a56a0c?auto=format&fit=crop&w=800&q=80",
    "https://images.unsplash.com/photo-1600596542815-ffad4c1539a9?auto=format&fit=crop&w=800&q=80",
    "https://images.unsplash.com/photo-1560448204-e02f11c3d0e2?auto=format&fit=crop&w=800&q=80",
    "https://images.unsplash.com/photo-1512918728675-ed5a9ecdebfd?auto=format&fit=crop&w=800&q=80",
    "https://images.unsplash.com/photo-1522708323590-d24dbb6b0267?auto=format&fit=crop&w=800&q=80"
)

@Composable
fun PublishScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val editingProperty by viewModel.editingProperty.collectAsStateWithLifecycle()
    val editingPropertyImages by viewModel.editingPropertyImages.collectAsStateWithLifecycle()
    val isUploadingPhoto by viewModel.isUploadingPhoto.collectAsStateWithLifecycle()
    val photoUploadError by viewModel.photoUploadError.collectAsStateWithLifecycle()
    val allLocationHierarchyItems by viewModel.allLocationHierarchyItems.collectAsStateWithLifecycle()
    val availableOwners by viewModel.availableOwners.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var selectedTransaction by remember { mutableStateOf(TransactionType.RENT) }
    var selectedType by remember { mutableStateOf(PropertyType.APARTMENT) }
    var selectedOwnerId by remember { mutableStateOf<Long?>(null) }
    var address by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf("") }
    var selectedAdminDistrict by remember { mutableStateOf("") }
    var commune by remember { mutableStateOf("") }
    var fokontany by remember { mutableStateOf("") }
    var quartier by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var areaText by remember { mutableStateOf("65") }
    var bedrooms by remember { mutableIntStateOf(2) }
    var bathrooms by remember { mutableIntStateOf(1) }
    var rooms by remember { mutableIntStateOf(3) }
    var floor by remember { mutableIntStateOf(2) }
    var hasParking by remember { mutableStateOf(false) }

    val selectedImages = remember { mutableStateListOf<String>().apply { add(SAMPLE_PHOTOS[0]) } }
    var primaryImageIndex by remember { mutableIntStateOf(0) }
    var customImageUrl by remember { mutableStateOf("") }
    var showUrlInput by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirmationDialog by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(uiMessage) {
        if (uiMessage != null) {
            isSaving = false
        }
    }

    LaunchedEffect(currentUser?.id, currentUser?.role) {
        if ((currentUser?.role == UserRole.AGENT || currentUser?.role == UserRole.ADMIN) && availableOwners.isEmpty()) {
            viewModel.syncNow()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importPropertyImages(context, uris) { newPaths ->
                selectedImages.addAll(newPaths)
            }
        }
    }

    var pendingCameraPhotoFile by remember { mutableStateOf<File?>(null) }
    var cameraPermissionDeniedMessage by remember { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && pendingCameraPhotoFile != null) {
            val file = pendingCameraPhotoFile!!
            if (file.exists() && file.length() > 0) {
                val fileUriString = "file://${file.absolutePath}"
                selectedImages.add(fileUriString)
                cameraPermissionDeniedMessage = null
            }
        }
    }

    fun launchCameraCapture() {
        try {
            val propertyImagesDir = File(context.filesDir, "property_images")
            if (!propertyImagesDir.exists()) {
                propertyImagesDir.mkdirs()
            }
            val photoFile = File(
                propertyImagesDir,
                "prop_camera_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}.jpg"
            )
            pendingCameraPhotoFile = photoFile
            val photoUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            takePictureLauncher.launch(photoUri)
        } catch (e: Exception) {
            cameraPermissionDeniedMessage = "Impossible d'accéder à l'appareil photo : ${e.message}"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            cameraPermissionDeniedMessage = null
            launchCameraCapture()
        } else {
            cameraPermissionDeniedMessage = "L'accès à l'appareil photo est requis pour capturer directement des photos de votre logement."
        }
    }

    LaunchedEffect(editingProperty, editingPropertyImages) {
        editingProperty?.let { p ->
            title = p.title
            description = p.description
            priceText = p.price.toInt().toString()
            selectedTransaction = p.transactionType
            selectedType = p.propertyType
            address = p.address
            city = p.city
            district = p.district
            selectedRegion = p.region
            selectedAdminDistrict = p.adminDistrict
            commune = p.effectiveCommune
            fokontany = p.effectiveFokontany
            quartier = p.effectiveQuartier
            areaText = p.area.toInt().toString()
            bedrooms = p.bedrooms
            bathrooms = p.bathrooms
            rooms = p.rooms
            floor = p.floor
            hasParking = p.parking
            if (editingPropertyImages.isNotEmpty()) {
                selectedImages.clear()
                selectedImages.addAll(editingPropertyImages)
                primaryImageIndex = 0
            }
        }
    }

    val isPendingAccount = currentUser != null && !currentUser!!.isApproved && (currentUser!!.role == UserRole.OWNER || currentUser!!.role == UserRole.AGENT)
    if (isPendingAccount) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = DesignColors.Warning.copy(alpha = 0.15f),
                modifier = Modifier.size(80.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.HourglassTop,
                        contentDescription = null,
                        tint = DesignColors.Warning,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(Spacing.lg))
            Text(
                text = "Compte en attente de validation",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(
                text = "Votre compte est en attente de validation par l'administrateur. Vous ne pouvez pas déposer d'annonce tant qu'un administrateur n'a pas validé votre compte.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(Spacing.xl))
            OutlinedButton(
                onClick = { viewModel.navigateToTab(com.example.ui.viewmodel.AppTab.HOME) },
                shape = RoundedCornerShape(CornerRadius.md)
            ) {
                Text("Retour à l'accueil", fontWeight = FontWeight.SemiBold)
            }
        }
        return
    }

    if (currentUser?.role == UserRole.USER) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(Spacing.xl),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = DesignColors.WarningContainer,
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = DesignColors.Warning,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            Text(
                text = "Espace Réservé aux Bailleurs",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(Spacing.xs))

            Text(
                text = "Votre profil actuel est Chercheur de logement (USER). Seuls les propriétaires (OWNER) et les agents immobiliers (AGENT) peuvent publier des annonces.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(Spacing.xl))

            Button(
                onClick = { viewModel.navigateToTab(com.example.ui.viewmodel.AppTab.HOME) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(CornerRadius.md),
                modifier = Modifier.fillMaxWidth(0.85f).testTag("user_back_home_btn")
            ) {
                Text("Consulter les annonces", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(Spacing.sm))

            OutlinedButton(
                onClick = {
                    viewModel.logout()
                    viewModel.requestAuth("REGISTER")
                },
                shape = RoundedCornerShape(CornerRadius.md),
                modifier = Modifier.fillMaxWidth(0.85f).testTag("user_switch_to_owner_agent_btn")
            ) {
                Text("Créer un compte Propriétaire ou Agent", fontWeight = FontWeight.SemiBold)
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg)
            .testTag("publish_screen_scroll"),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = when {
                            editingProperty != null -> "Modifier l'annonce"
                            currentUser?.role == UserRole.AGENT -> "Nouveau mandat agence"
                            currentUser?.role == UserRole.ADMIN -> "Créer une annonce (Admin)"
                            else -> "Déposer un bien immobilier"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(Spacing.xxs))
                    Text(
                        text = when {
                            editingProperty != null -> "Mettez à jour les caractéristiques et informations du logement."
                            currentUser?.role == UserRole.AGENT -> "Renseignez les détails du mandat confié à votre agence."
                            currentUser?.role == UserRole.ADMIN -> "Créez une annonce directement avec validation administrative."
                            else -> "Renseignez les détails de votre bien pour le proposer en location ou en vente."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (editingProperty != null) {
                    OutlinedButton(
                        onClick = { viewModel.cancelEditingProperty() },
                        shape = RoundedCornerShape(CornerRadius.sm)
                    ) {
                        Text("Annuler", fontSize = 12.sp)
                    }
                }
            }
        }

        if (editingProperty?.status == PropertyStatus.REJECTED && !editingProperty?.rejectionReason.isNullOrBlank()) {
            Card(
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = CardDefaults.cardColors(containerColor = DesignColors.ErrorContainer.copy(alpha = 0.8f)),
                border = BorderStroke(BorderWidth.hairline, DesignColors.Error.copy(alpha = 0.5f)),
                elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                modifier = Modifier.fillMaxWidth().testTag("rejected_property_banner")
            ) {
                Column(modifier = Modifier.padding(Spacing.md)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = DesignColors.Error, modifier = Modifier.size(IconSize.lg))
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(
                            text = "Annonce refusée par l'administrateur",
                            color = DesignColors.Error,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Motif communiqué : \"${editingProperty?.rejectionReason}\"",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Veuillez corriger les informations ou visuels mentionnés ci-dessus, puis enregistrez pour soumettre à nouveau l'annonce à la modération.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }
        }

        if (errorMessage != null) {
            Card(
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = CardDefaults.cardColors(containerColor = DesignColors.ErrorContainer),
                border = BorderStroke(BorderWidth.hairline, DesignColors.Error.copy(alpha = 0.3f)),
                elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = DesignColors.Error, modifier = Modifier.size(IconSize.lg))
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Text(text = errorMessage!!, color = DesignColors.Error, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                }
            }
        }

        if (editingProperty == null && (currentUser?.role == UserRole.AGENT || (currentUser?.role == UserRole.ADMIN && availableOwners.isNotEmpty()))) {
            FormSectionCard(
                title = if (currentUser?.role == UserRole.AGENT) {
                    "Propriétaire mandatant (OWNER) *"
                } else {
                    "Propriétaire du bien (optionnel)"
                }
            ) {
                Box(modifier = Modifier.fillMaxWidth().testTag("owner_selector_section")) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(
                            text = if (currentUser?.role == UserRole.AGENT) {
                                "Un agent publie pour le compte d'un propriétaire actif. Sélectionnez le propriétaire mandatant :"
                            } else {
                                "Attribuez ce bien à un propriétaire ou laissez non sélectionné pour votre compte Admin."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (availableOwners.isEmpty()) {
                            Text(
                                text = "Aucun propriétaire actif disponible hors-ligne. Synchronisez ou créez d'abord un compte OWNER actif.",
                                style = MaterialTheme.typography.bodySmall,
                                color = DesignColors.Error
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                items(availableOwners) { owner ->
                                    val isSelected = selectedOwnerId == owner.id
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedOwnerId = if (isSelected) null else owner.id
                                            errorMessage = null
                                        },
                                        shape = RoundedCornerShape(CornerRadius.pill),
                                        border = madaChipBorder(isSelected),
                                        label = {
                                            Text(
                                                text = "${owner.fullName} (${owner.email})",
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("owner_chip_${owner.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FormSectionCard(title = "Type d'offre et catégorie") {
            Text(text = "Projet immobilier :", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(Spacing.xs))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                listOf(TransactionType.RENT to "Location", TransactionType.SALE to "Vente").forEach { (type, label) ->
                    val isSelected = selectedTransaction == type
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedTransaction = type },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(isSelected),
                        label = { Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.md))

            Text(text = "Type de bien :", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(Spacing.xs))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                items(PropertyType.entries) { pType ->
                    val isSelected = selectedType == pType
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedType = pType },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(isSelected),
                        label = { Text(pType.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        FormSectionCard(title = "Titre & Description") {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Titre de l'annonce *") },
                placeholder = { Text("Ex: Villa contemporaine avec piscine à Ambatobe") },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadius.md),
                colors = outlinedColors(),
                modifier = Modifier.fillMaxWidth().testTag("title_input")
            )

            Spacer(modifier = Modifier.height(Spacing.md))

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description détaillée") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(CornerRadius.md),
                colors = outlinedColors(),
                modifier = Modifier.fillMaxWidth().testTag("description_input")
            )

            Spacer(modifier = Modifier.height(Spacing.md))

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text(if (selectedTransaction == TransactionType.RENT) "Loyer mensuel *" else "Prix de vente *") },
                    placeholder = { Text(if (selectedTransaction == TransactionType.RENT) "Ex: 1 200 000" else "Ex: 250 000 000") },
                    suffix = { Text("Ar", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = outlinedColors(),
                    modifier = Modifier.weight(1f).testTag("price_input")
                )

                OutlinedTextField(
                    value = areaText,
                    onValueChange = { areaText = it },
                    label = { Text("Superficie *") },
                    placeholder = { Text("Ex: 120") },
                    suffix = { Text("m²", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = outlinedColors(),
                    modifier = Modifier.weight(1f).testTag("area_input")
                )
            }
        }

        FormSectionCard(title = "Localisation à Madagascar (Région, District, Commune, Fokontany)") {
            val regionSuggestions = remember(allLocationHierarchyItems, selectedRegion) {
                LocationSuggestionEngine.getRegions(allLocationHierarchyItems)
                    .filter { selectedRegion.isBlank() || it.contains(selectedRegion, ignoreCase = true) }
                    .take(8)
            }
            val adminDistrictSuggestions = remember(allLocationHierarchyItems, selectedRegion, selectedAdminDistrict) {
                LocationSuggestionEngine.getDistricts(allLocationHierarchyItems, selectedRegion.ifBlank { null })
                    .filter { selectedAdminDistrict.isBlank() || it.contains(selectedAdminDistrict, ignoreCase = true) }
                    .take(8)
            }
            val communeSuggestions = remember(allLocationHierarchyItems, selectedRegion, selectedAdminDistrict, commune) {
                LocationSuggestionEngine.getCommunes(
                    items = allLocationHierarchyItems,
                    region = selectedRegion.ifBlank { null },
                    district = selectedAdminDistrict.ifBlank { null }
                )
                    .filter { commune.isBlank() || it.contains(commune, ignoreCase = true) }
                    .take(8)
            }
            val fokontanySuggestions = remember(allLocationHierarchyItems, commune, fokontany) {
                LocationSuggestionEngine.getFokontany(allLocationHierarchyItems, commune.ifBlank { null })
                    .filter { fokontany.isBlank() || it.contains(fokontany, ignoreCase = true) }
                    .take(8)
            }
            val quartierSuggestions = remember(allLocationHierarchyItems, commune, fokontany, quartier) {
                LocationSuggestionEngine.getQuartiers(allLocationHierarchyItems, commune.ifBlank { null }, fokontany.ifBlank { null })
                    .filter { quartier.isBlank() || it.contains(quartier, ignoreCase = true) }
                    .take(8)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = selectedRegion,
                    onValueChange = { selectedRegion = it },
                    label = { Text("Région") },
                    placeholder = { Text("Ex: Analamanga, Boeny...") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = outlinedColors(),
                    modifier = Modifier.weight(1f).testTag("publish_region_input")
                )
                OutlinedTextField(
                    value = selectedAdminDistrict,
                    onValueChange = { selectedAdminDistrict = it },
                    label = { Text("District") },
                    placeholder = { Text("Ex: Mahajanga I, Sambava...") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = outlinedColors(),
                    modifier = Modifier.weight(1f).testTag("publish_admin_district_input")
                )
            }
            if (regionSuggestions.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    items(regionSuggestions) { reg ->
                        val isRegSelected = selectedRegion.equals(reg, ignoreCase = true)
                        FilterChip(
                            selected = isRegSelected,
                            onClick = {
                                if (isRegSelected) {
                                    selectedRegion = ""
                                    selectedAdminDistrict = ""
                                } else {
                                    selectedRegion = reg
                                    selectedAdminDistrict = ""
                                    val firstDist = LocationSuggestionEngine.getDistricts(allLocationHierarchyItems, reg).firstOrNull()
                                    if (!firstDist.isNullOrBlank()) selectedAdminDistrict = firstDist
                                }
                            },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isRegSelected),
                            label = { Text(reg, fontSize = 11.sp) }
                        )
                    }
                }
            }
            if (adminDistrictSuggestions.isNotEmpty() && selectedRegion.isNotBlank()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    items(adminDistrictSuggestions) { dist ->
                        val isDistSelected = selectedAdminDistrict.equals(dist, ignoreCase = true)
                        FilterChip(
                            selected = isDistSelected,
                            onClick = {
                                selectedAdminDistrict = dist
                                val firstCommune = LocationSuggestionEngine.getCommunes(allLocationHierarchyItems, selectedRegion, dist).firstOrNull()
                                if (!firstCommune.isNullOrBlank()) {
                                    commune = firstCommune
                                    city = firstCommune
                                }
                            },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isDistSelected),
                            label = { Text("Dist. $dist", fontSize = 11.sp) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.md))

            OutlinedTextField(
                value = commune,
                onValueChange = {
                    commune = it
                    city = it
                },
                label = { Text("Commune *") },
                placeholder = { Text("Ex: Antananarivo Renivohitra, Sambava...") },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadius.md),
                colors = outlinedColors(),
                modifier = Modifier.fillMaxWidth().testTag("publish_commune_input")
            )
            if (communeSuggestions.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    items(communeSuggestions) { item ->
                        val isCommuneSelected = commune.equals(item, ignoreCase = true)
                        FilterChip(
                            selected = isCommuneSelected,
                            onClick = {
                                commune = item
                                city = item
                                val match = allLocationHierarchyItems.firstOrNull {
                                    it.commune.equals(item, ignoreCase = true) && it.region.isNotBlank()
                                }
                                if (match != null) {
                                    selectedRegion = match.region
                                    if (match.district.isNotBlank()) selectedAdminDistrict = match.district
                                }
                            },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isCommuneSelected),
                            label = { Text(item, fontSize = 11.sp) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.md))

            OutlinedTextField(
                value = fokontany,
                onValueChange = {
                    fokontany = it
                    district = it
                },
                label = { Text("Fokontany *") },
                placeholder = { Text("Ex: Ivandry, Ambatobe, Analakely...") },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadius.md),
                colors = outlinedColors(),
                modifier = Modifier.fillMaxWidth().testTag("publish_fokontany_input")
            )
            if (fokontanySuggestions.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    items(fokontanySuggestions) { item ->
                        val isFokSelected = fokontany.equals(item, ignoreCase = true)
                        FilterChip(
                            selected = isFokSelected,
                            onClick = {
                                fokontany = item
                                district = item
                            },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isFokSelected),
                            label = { Text(item, fontSize = 11.sp) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.md))

            OutlinedTextField(
                value = quartier,
                onValueChange = { quartier = it },
                label = { Text("Quartier / Lotissement") },
                placeholder = { Text("Ex: Ambodivoanjo Ivandry, Tanjombato Forello...") },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadius.md),
                colors = outlinedColors(),
                modifier = Modifier.fillMaxWidth().testTag("publish_quartier_input")
            )
            if (quartierSuggestions.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    items(quartierSuggestions) { item ->
                        val isQSelected = quartier.equals(item, ignoreCase = true)
                        FilterChip(
                            selected = isQSelected,
                            onClick = { quartier = item },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isQSelected),
                            label = { Text(item, fontSize = 11.sp) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.md))

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Adresse ou rue") },
                placeholder = { Text("Ex: Route des Hydrocarbures") },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadius.md),
                colors = outlinedColors(),
                modifier = Modifier.fillMaxWidth().testTag("publish_address_input")
            )
        }

        FormSectionCard(title = if (selectedType == PropertyType.LAND) "Caractéristiques du terrain" else "Caractéristiques") {
            if (selectedType == PropertyType.LAND) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Terrain viabilisé / constructible", fontWeight = FontWeight.Medium)
                    Switch(
                        checked = hasParking,
                        onCheckedChange = { hasParking = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Chambres : $bedrooms", fontWeight = FontWeight.Medium)
                    Row {
                        OutlinedButton(onClick = { if (bedrooms > 0) bedrooms-- }, modifier = Modifier.size(36.dp), contentPadding = PaddingValues(0.dp)) { Text("-") }
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        OutlinedButton(onClick = { bedrooms++ }, modifier = Modifier.size(36.dp), contentPadding = PaddingValues(0.dp)) { Text("+") }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pièces au total : $rooms", fontWeight = FontWeight.Medium)
                    Row {
                        OutlinedButton(onClick = { if (rooms > 1) rooms-- }, modifier = Modifier.size(36.dp), contentPadding = PaddingValues(0.dp)) { Text("-") }
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        OutlinedButton(onClick = { rooms++ }, modifier = Modifier.size(36.dp), contentPadding = PaddingValues(0.dp)) { Text("+") }
                    }
                }

                if (selectedType != PropertyType.HOUSE && selectedType != PropertyType.VILLA) {
                    Spacer(modifier = Modifier.height(Spacing.sm))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Étage : ${if (floor == 0) "RDC" else "${floor}e"}", fontWeight = FontWeight.Medium)
                        Row {
                            OutlinedButton(onClick = { if (floor > 0) floor-- }, modifier = Modifier.size(36.dp), contentPadding = PaddingValues(0.dp)) { Text("-") }
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            OutlinedButton(onClick = { floor++ }, modifier = Modifier.size(36.dp), contentPadding = PaddingValues(0.dp)) { Text("+") }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Stationnement / Parking inclus", fontWeight = FontWeight.Medium)
                    Switch(
                        checked = hasParking,
                        onCheckedChange = { hasParking = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }

        FormSectionCard(title = "Photographies du bien") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = "Prenez des photos en direct avec votre appareil photo, importez depuis votre galerie ou ajoutez une URL d'image. Vous pouvez définir la photo principale et retirer des photos à tout moment.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(ButtonHeight.standard)
                            .testTag("pick_photos_gallery_btn"),
                        contentPadding = PaddingValues(horizontal = Spacing.xs, vertical = 0.dp)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Galerie", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            val hasCameraPermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCameraPermission) {
                                cameraPermissionDeniedMessage = null
                                launchCameraCapture()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(ButtonHeight.standard)
                            .testTag("camera_photo_button"),
                        contentPadding = PaddingValues(horizontal = Spacing.xs, vertical = 0.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Appareil photo", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { showUrlInput = !showUrlInput },
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier
                            .height(ButtonHeight.standard)
                            .testTag("toggle_custom_url_btn"),
                        contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 0.dp)
                    ) {
                        Icon(Icons.Default.AddLink, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(if (showUrlInput) "Fermer" else "URL", fontSize = 12.sp)
                    }
                }

                if (cameraPermissionDeniedMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(CornerRadius.sm),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("camera_permission_message_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = cameraPermissionDeniedMessage!!,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { cameraPermissionDeniedMessage = null },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Fermer",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                if (isUploadingPhoto) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Traitement et enregistrement persistant des photos...", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }

                if (photoUploadError != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DesignColors.ErrorContainer),
                        shape = RoundedCornerShape(CornerRadius.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = photoUploadError!!,
                            color = DesignColors.Error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(Spacing.sm)
                        )
                    }
                }

                if (showUrlInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        OutlinedTextField(
                            value = customImageUrl,
                            onValueChange = { customImageUrl = it },
                            placeholder = { Text("https://exemple.com/photo.jpg", fontSize = 12.sp) },
                            singleLine = true,
                            colors = outlinedColors(),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(CornerRadius.md)
                        )
                        Button(
                            onClick = {
                                if (customImageUrl.isNotBlank()) {
                                    selectedImages.add(customImageUrl.trim())
                                    customImageUrl = ""
                                    showUrlInput = false
                                }
                            },
                            shape = RoundedCornerShape(CornerRadius.md),
                            modifier = Modifier.height(ButtonHeight.standard).testTag("add_custom_image_url_btn")
                        ) {
                            Text("Ajouter", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (selectedImages.isNotEmpty()) {
                    Text(
                        text = "Photos sélectionnées (${selectedImages.size}) • Cliquez sur ★ pour définir la photo principale :",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing.xs)
                            .testTag("selected_photos_row")
                    ) {
                        itemsIndexed(selectedImages) { index, url ->
                            val isPrimary = index == primaryImageIndex || (primaryImageIndex !in selectedImages.indices && index == 0)
                            Card(
                                shape = RoundedCornerShape(CornerRadius.md),
                                border = if (isPrimary) BorderStroke(2.dp, DesignColors.Secondary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .width(130.dp)
                                    .height(145.dp)
                                    .testTag("photo_card_$index")
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(95.dp)
                                    ) {
                                        val photoRequest = remember(url) {
                                            ImageRequest.Builder(context)
                                                .data(url)
                                                .crossfade(true)
                                                .error(R.drawable.hero_real_estate)
                                                .build()
                                        }
                                        AsyncImage(
                                            model = photoRequest,
                                            contentDescription = "Photo ${index + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        if (isPrimary) {
                                            Surface(
                                                color = DesignColors.Secondary,
                                                shape = RoundedCornerShape(bottomEnd = CornerRadius.sm),
                                                modifier = Modifier.align(Alignment.TopStart)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Default.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                                    Spacer(modifier = Modifier.width(2.dp))
                                                    Text("Principale", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }

                                        if (url.contains("prop_camera_")) {
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(topEnd = CornerRadius.sm),
                                                modifier = Modifier.align(Alignment.BottomStart)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                                                    Spacer(modifier = Modifier.width(2.dp))
                                                    Text("Appareil", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                                }
                                            }
                                        }

                                        IconButton(
                                            onClick = {
                                                if (selectedImages.size > 1) {
                                                    selectedImages.removeAt(index)
                                                    if (primaryImageIndex >= selectedImages.size) {
                                                        primaryImageIndex = 0
                                                    }
                                                } else {
                                                    errorMessage = "Une annonce doit contenir au moins une photo."
                                                }
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(2.dp)
                                                .size(26.dp)
                                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                                .testTag("delete_photo_$index")
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Supprimer", tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .background(if (isPrimary) DesignColors.SecondaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                            .clickable { primaryImageIndex = index }
                                            .testTag("set_primary_photo_$index"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isPrimary) "★ Couverture active" else "Définir couverture",
                                            fontSize = 10.sp,
                                            fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isPrimary) DesignColors.Secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(text = "Ou ajoutez des visuels architecturaux certifiés :", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    items(SAMPLE_PHOTOS) { url ->
                        val isAdded = selectedImages.contains(url)
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(CornerRadius.sm))
                                .border(
                                    width = if (isAdded) 2.dp else 1.dp,
                                    color = if (isAdded) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(CornerRadius.sm)
                                )
                                .clickable {
                                    if (isAdded && selectedImages.size > 1) {
                                        selectedImages.remove(url)
                                        if (primaryImageIndex >= selectedImages.size) primaryImageIndex = 0
                                    } else if (!isAdded) {
                                        selectedImages.add(url)
                                    }
                                }
                        ) {
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isAdded) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (editingProperty != null) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Button(
                    onClick = {
                        val resolvedCommune = commune.trim().ifBlank { city.trim() }
                        val resolvedFokontany = fokontany.trim().ifBlank { district.trim() }
                        if (resolvedCommune.isBlank() || resolvedFokontany.isBlank()) {
                            errorMessage = "Veuillez renseigner la commune et le fokontany à Madagascar."
                            return@Button
                        }
                        val price = priceText.toDoubleOrNull() ?: 1000.0
                        val area = areaText.toDoubleOrNull() ?: 50.0
                        val validPrimaryIndex = primaryImageIndex.coerceIn(0, (selectedImages.size - 1).coerceAtLeast(0))
                        errorMessage = null
                        isSaving = true
                        val resolvedQuartier = quartier.trim().ifBlank { resolvedFokontany }
                        val resolvedCity = resolvedCommune
                        val resolvedDistrict = resolvedFokontany
                        val (resolvedLat, resolvedLon) = LocationSuggestionEngine.resolveCoordinatesForLocation(
                            items = allLocationHierarchyItems,
                            commune = resolvedCommune,
                            district = selectedAdminDistrict,
                            region = selectedRegion
                        )
                        viewModel.saveEditedProperty(
                            propertyId = editingProperty!!.id,
                            title = title,
                            description = description,
                            price = price,
                            propertyType = selectedType,
                            transactionType = selectedTransaction,
                            address = address.ifBlank { resolvedQuartier },
                            city = resolvedCity,
                            district = resolvedDistrict,
                            commune = resolvedCommune,
                            fokontany = resolvedFokontany,
                            quartier = resolvedQuartier,
                            region = selectedRegion.trim(),
                            adminDistrict = selectedAdminDistrict.trim(),
                            latitude = resolvedLat,
                            longitude = resolvedLon,
                            area = area,
                            bedrooms = bedrooms,
                            bathrooms = bathrooms,
                            rooms = rooms,
                            floor = floor,
                            parking = hasParking,
                            images = selectedImages.toList(),
                            primaryImageIndex = validPrimaryIndex,
                            submitForValidation = true
                        )
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ButtonHeight.large)
                        .testTag("save_edited_property_btn")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(Spacing.sm))
                    }
                    Text(
                        text = if (isSaving) "Enregistrement..." else "Enregistrer les modifications",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.cancelEditingProperty() },
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier
                            .weight(1f)
                            .height(ButtonHeight.standard)
                            .testTag("cancel_edit_btn")
                    ) {
                        Text("Annuler", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = { showDeleteConfirmationDialog = true },
                        shape = RoundedCornerShape(CornerRadius.md),
                        border = BorderStroke(BorderWidth.hairline, DesignColors.Error.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                        modifier = Modifier
                            .weight(1f)
                            .height(ButtonHeight.standard)
                            .testTag("delete_property_btn")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Supprimer", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                OutlinedButton(
                    onClick = {
                        if (title.isBlank()) {
                            errorMessage = "Veuillez renseigner un titre."
                            return@OutlinedButton
                        }
                        if (currentUser?.role == UserRole.AGENT && selectedOwnerId == null) {
                            errorMessage = "Veuillez sélectionner le propriétaire mandatant (OWNER) de ce bien."
                            return@OutlinedButton
                        }
                        val resolvedCommune = commune.trim().ifBlank { city.trim() }
                        val resolvedFokontany = fokontany.trim().ifBlank { district.trim() }
                        if (resolvedCommune.isBlank() || resolvedFokontany.isBlank()) {
                            errorMessage = "Veuillez renseigner la commune et le fokontany à Madagascar."
                            return@OutlinedButton
                        }
                        val price = priceText.toDoubleOrNull() ?: 1200.0
                        val area = areaText.toDoubleOrNull() ?: 60.0
                        val validPrimaryIndex = primaryImageIndex.coerceIn(0, (selectedImages.size - 1).coerceAtLeast(0))
                        val resolvedQuartier = quartier.trim().ifBlank { resolvedFokontany }
                        val (resolvedLat, resolvedLon) = LocationSuggestionEngine.resolveCoordinatesForLocation(
                            items = allLocationHierarchyItems,
                            commune = resolvedCommune,
                            district = selectedAdminDistrict,
                            region = selectedRegion
                        )
                        errorMessage = null
                        isSaving = true
                        viewModel.publishProperty(
                            title = title,
                            description = description.ifBlank { "Charmant logement situé à $resolvedFokontany, $resolvedCommune." },
                            price = price,
                            propertyType = selectedType,
                            transactionType = selectedTransaction,
                            address = address.ifBlank { resolvedQuartier },
                            city = resolvedCommune,
                            district = resolvedFokontany,
                            commune = resolvedCommune,
                            fokontany = resolvedFokontany,
                            quartier = resolvedQuartier,
                            region = selectedRegion.trim(),
                            adminDistrict = selectedAdminDistrict.trim(),
                            latitude = resolvedLat,
                            longitude = resolvedLon,
                            area = area,
                            bedrooms = bedrooms,
                            bathrooms = bathrooms,
                            rooms = rooms,
                            floor = floor,
                            parking = hasParking,
                            images = selectedImages.toList(),
                            primaryImageIndex = validPrimaryIndex,
                            submitForValidation = false,
                            ownerId = selectedOwnerId
                        )
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    modifier = Modifier
                        .weight(1f)
                        .height(ButtonHeight.large)
                        .testTag("save_draft_btn")
                ) {
                    Text("Brouillon", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }

                val isApprovedOrAdmin = currentUser?.role == UserRole.ADMIN || currentUser?.isApproved == true
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            errorMessage = "Veuillez renseigner un titre."
                            return@Button
                        }
                        if (currentUser?.role == UserRole.AGENT && selectedOwnerId == null) {
                            errorMessage = "Veuillez sélectionner le propriétaire mandatant (OWNER) de ce bien."
                            return@Button
                        }
                        val resolvedCommune = commune.trim().ifBlank { city.trim() }
                        val resolvedFokontany = fokontany.trim().ifBlank { district.trim() }
                        if (resolvedCommune.isBlank() || resolvedFokontany.isBlank()) {
                            errorMessage = "Veuillez renseigner la commune et le fokontany à Madagascar."
                            return@Button
                        }
                        val price = priceText.toDoubleOrNull()
                        if (price == null || price <= 0) {
                            errorMessage = "Veuillez entrer un montant valide."
                            return@Button
                        }
                        val area = areaText.toDoubleOrNull()
                        if (area == null || area <= 0) {
                            errorMessage = "Veuillez entrer une surface valide."
                            return@Button
                        }
                        if (selectedImages.isEmpty()) {
                            errorMessage = "Veuillez ajouter au moins une photo."
                            return@Button
                        }

                        val isLand = selectedType == PropertyType.LAND
                        val validPrimaryIndex = primaryImageIndex.coerceIn(0, (selectedImages.size - 1).coerceAtLeast(0))
                        val resolvedQuartier = quartier.trim().ifBlank { resolvedFokontany }
                        val (resolvedLat, resolvedLon) = LocationSuggestionEngine.resolveCoordinatesForLocation(
                            items = allLocationHierarchyItems,
                            commune = resolvedCommune,
                            district = selectedAdminDistrict,
                            region = selectedRegion
                        )
                        errorMessage = null
                        isSaving = true
                        viewModel.publishProperty(
                            title = title,
                            description = description.ifBlank { "Magnifique logement lumineux et idéalement situé à $resolvedFokontany, $resolvedCommune." },
                            price = price,
                            propertyType = selectedType,
                            transactionType = selectedTransaction,
                            address = address.ifBlank { resolvedQuartier },
                            city = resolvedCommune,
                            district = resolvedFokontany,
                            commune = resolvedCommune,
                            fokontany = resolvedFokontany,
                            quartier = resolvedQuartier,
                            region = selectedRegion.trim(),
                            adminDistrict = selectedAdminDistrict.trim(),
                            latitude = resolvedLat,
                            longitude = resolvedLon,
                            area = area,
                            bedrooms = if (isLand) 0 else bedrooms,
                            bathrooms = if (isLand) 0 else bathrooms,
                            rooms = if (isLand) 0 else rooms,
                            floor = if (isLand) 0 else floor,
                            parking = hasParking,
                            images = selectedImages.toList(),
                            primaryImageIndex = validPrimaryIndex,
                            submitForValidation = true,
                            ownerId = selectedOwnerId
                        )
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Secondary),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(ButtonHeight.large)
                        .testTag("submit_publish_btn")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(Spacing.xs))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isApprovedOrAdmin) "Publier l'annonce" else "Soumettre pour validation",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        if (isApprovedOrAdmin && !isSaving) {
                            Text("Visible en ligne immédiatement", fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xxl))
    }

    if (showDeleteConfirmationDialog && editingProperty != null) {
        val propToDelete = editingProperty!!
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteConfirmationDialog = false },
            shape = RoundedCornerShape(CornerRadius.xl),
            icon = {
                Surface(
                    shape = CircleShape,
                    color = DesignColors.ErrorContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            tint = DesignColors.Error,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            },
            title = {
                Text(
                    text = "Supprimer cette annonce ?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = "Êtes-vous certain de vouloir supprimer l'annonce « ${propToDelete.title} » ? Cette action est irréversible et retirera le bien de la plateforme.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteProperty(propToDelete.id)
                        viewModel.cancelEditingProperty()
                        showDeleteConfirmationDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error),
                    shape = RoundedCornerShape(CornerRadius.md),
                    modifier = Modifier.testTag("confirm_delete_property_dialog_btn")
                ) {
                    Text("Confirmer la suppression", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { showDeleteConfirmationDialog = false }
                ) {
                    Text("Conserver l'annonce")
                }
            }
        )
    }
}

@Composable
private fun FormSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.lg)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(Spacing.md))
            content()
        }
    }
}

@Composable
private fun outlinedColors() = madaOutlinedTextFieldColors()
