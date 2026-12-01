package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentVerificationStatus
import com.example.data.model.LegalCategorySlot
import com.example.data.model.LegalDossierSummaryItem
import com.example.data.model.PropertyLegalDossierDetail
import com.example.data.model.User
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import com.example.ui.viewmodel.MainViewModel

@Composable
fun AdminLegalDossiersTab(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val summaries by viewModel.legalDossierSummaries.collectAsStateWithLifecycle()
    val openedPreview by viewModel.openedSecureDocumentPreview.collectAsStateWithLifecycle()
    var selectedPropertyId by remember { mutableStateOf<Long?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<DocumentVerificationStatus?>(null) }

    if (selectedPropertyId != null) {
        val detailFlow = remember(selectedPropertyId) {
            viewModel.observeAuthorizedDossierForProperty(selectedPropertyId!!)
        }
        val detail by detailFlow.collectAsStateWithLifecycle(initialValue = null)

        BackHandler { selectedPropertyId = null }

        if (detail != null) {
            AdminLegalDossierReviewDetail(
                dossier = detail!!,
                onBack = { selectedPropertyId = null },
                onViewDocument = { docId -> viewModel.openSecureLegalDocument(docId) },
                onApproveDocument = { categoryCode ->
                    viewModel.approveLegalDocument(detail!!.property.id, categoryCode)
                },
                onRejectDocument = { categoryCode, reason ->
                    viewModel.rejectLegalDocument(detail!!.property.id, categoryCode, reason)
                },
                onRequestAdditionalDocument = { categoryCode, note ->
                    viewModel.requestAdditionalLegalDocument(detail!!.property.id, categoryCode, note)
                }
            )
        } else {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Chargement du dossier juridique…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else {
        val filtered = remember(summaries, searchQuery, statusFilter) {
            summaries.filter { item ->
                val matchesSearch = searchQuery.isBlank() ||
                    item.property.title.contains(searchQuery, ignoreCase = true) ||
                    item.property.city.contains(searchQuery, ignoreCase = true) ||
                    (item.owner?.fullName?.contains(searchQuery, ignoreCase = true) == true) ||
                    (item.agent?.fullName?.contains(searchQuery, ignoreCase = true) == true)
                val matchesStatus = when (statusFilter) {
                    null -> true
                    DocumentVerificationStatus.PENDING ->
                        item.overallStatus == DocumentVerificationStatus.PENDING || item.pendingCount > 0
                    else -> item.overallStatus == statusFilter
                }
                matchesSearch && matchesStatus
            }
        }

        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("admin_legal_dossiers_list"),
            contentPadding = PaddingValues(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(CornerRadius.lg),
                    colors = CardDefaults.cardColors(containerColor = DesignColors.PrimaryContainer.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, DesignColors.Primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Gavel, contentDescription = null, tint = DesignColors.Primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Contrôle juridique des propriétés",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "${summaries.count { it.pendingCount > 0 }} dossier(s) avec pièces en attente • ${summaries.count { it.overallStatus == DocumentVerificationStatus.VERIFIED }} dossier(s) vérifié(s)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Rechercher un bien, propriétaire ou agent...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(IconSize.md)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Effacer", modifier = Modifier.size(IconSize.sm))
                            }
                        }
                    },
                    singleLine = true,
                    colors = madaOutlinedTextFieldColors(),
                    shape = RoundedCornerShape(CornerRadius.md),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    item {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(statusFilter == null),
                            label = { Text("Tous (${summaries.size})", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                    DocumentVerificationStatus.entries.forEach { st ->
                        val count = if (st == DocumentVerificationStatus.PENDING) {
                            summaries.count { it.overallStatus == st || it.pendingCount > 0 }
                        } else {
                            summaries.count { it.overallStatus == st }
                        }
                        item {
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(statusFilter == st),
                                label = { Text("${st.label} ($count)", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Default.Gavel,
                        title = "Aucun dossier juridique",
                        description = "Aucun dossier ne correspond aux filtres sélectionnés.",
                        modifier = Modifier.fillMaxWidth().padding(Spacing.xl)
                    )
                }
            } else {
                items(filtered, key = { it.property.id }) { item ->
                    AdminLegalSummaryCard(
                        item = item,
                        onOpen = { selectedPropertyId = item.property.id }
                    )
                }
            }
        }
    }

    if (openedPreview != null) {
        SecureDocumentViewerDialog(
            content = openedPreview!!,
            onDismiss = { viewModel.closeSecureDocumentPreview() }
        )
    }
}

@Composable
private fun AdminLegalSummaryCard(
    item: LegalDossierSummaryItem,
    onOpen: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .testTag("admin_legal_card_${item.property.id}")
    ) {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = Spacing.sm)) {
                    Text(
                        text = item.property.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.property.propertyType.label} • ${item.property.city}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LegalStatusBadge(status = item.overallStatus)
            }

            Text(
                text = "Propriétaire : ${item.owner?.fullName ?: "Inconnu"}" +
                    if (item.agent != null) " • Agent : ${item.agent.fullName}" else "",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.verifiedCount} vérifiés • ${item.pendingCount} en attente • ${item.missingRequiredCount} requis manquants",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(CornerRadius.sm),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("Examiner", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun AdminLegalDossierReviewDetail(
    dossier: PropertyLegalDossierDetail,
    onBack: () -> Unit,
    onViewDocument: (Long) -> Unit,
    onApproveDocument: (categoryCode: String) -> Unit,
    onRejectDocument: (categoryCode: String, reason: String) -> Unit,
    onRequestAdditionalDocument: (categoryCode: String, note: String) -> Unit
) {
    var slotToReject by remember { mutableStateOf<LegalCategorySlot?>(null) }
    var rejectReason by remember { mutableStateOf("") }
    var rejectError by remember { mutableStateOf(false) }

    var showRequestDialog by remember { mutableStateOf(false) }
    var preselectedRequestCategory by remember { mutableStateOf<DocumentCategory?>(null) }

    val applicableSlots = remember(dossier.slots) {
        dossier.slots.filter { it.isApplicable || it.activeDocument != null || it.requestedByAdmin }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_legal_dossier_detail"),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                    Column {
                        Text(
                            text = dossier.property.title,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${dossier.property.propertyType.label} • ${dossier.legalProfile.tenureRegime.label}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                LegalStatusBadge(status = dossier.overallStatus)
            }
        }

        // Vérification d'identité et des autorisations du déposant
        item {
            DepositorAuthorizationCard(
                owner = dossier.owner,
                agent = dossier.agent
            )
        }

        // Bouton demander pièce complémentaire
        item {
            Button(
                onClick = {
                    preselectedRequestCategory = null
                    showRequestDialog = true
                },
                shape = RoundedCornerShape(CornerRadius.md),
                modifier = Modifier.fillMaxWidth().testTag("admin_request_extra_doc_btn")
            ) {
                Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Demander un document supplémentaire", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        items(applicableSlots, key = { it.category.code }) { slot ->
            val doc = slot.activeDocument
            Card(
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = slot.category.label,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                        LegalStatusBadge(status = slot.effectiveStatus)
                    }

                    if (!slot.adminRequestNote.isNullOrBlank()) {
                        Text(
                            text = "Demande envoyée : ${slot.adminRequestNote}",
                            fontSize = 11.sp,
                            color = Color(0xFF92400E),
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (doc != null) {
                        Text(
                            text = "Fichier : ${doc.fileName} (v${doc.version} • ${formatFileSizeLabel(doc.fileSizeBytes)})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (doc.description.isNotBlank()) {
                            Text(text = doc.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "Émis le ${formatLegalDate(doc.issuedAt)} • Expiration : ${formatLegalDate(doc.expiresAt)} • Déposant : ${slot.uploader?.fullName ?: "ID #${doc.uploadedByUserId}"}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (!slot.verification?.rejectionReason.isNullOrBlank()) {
                            Text(
                                text = "Motif du refus : ${slot.verification?.rejectionReason}",
                                fontSize = 11.sp,
                                color = DesignColors.Error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            OutlinedButton(
                                onClick = { onViewDocument(doc.id) },
                                shape = RoundedCornerShape(CornerRadius.sm),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).height(36.dp)
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ouvrir", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (slot.effectiveStatus != DocumentVerificationStatus.VERIFIED &&
                                slot.effectiveStatus != DocumentVerificationStatus.EXPIRED
                            ) {
                                Button(
                                    onClick = { onApproveDocument(slot.category.code) },
                                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                    shape = RoundedCornerShape(CornerRadius.sm),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(1f).height(36.dp).testTag("admin_approve_doc_${slot.category.code}")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Accepter", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    slotToReject = slot
                                    rejectReason = ""
                                    rejectError = false
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                                border = BorderStroke(1.dp, DesignColors.Error.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(CornerRadius.sm),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).height(36.dp).testTag("admin_reject_doc_${slot.category.code}")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Text(
                            text = if (slot.isRequired) "Document obligatoire non encore déposé." else "Aucun document déposé.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                preselectedRequestCategory = slot.category
                                showRequestDialog = true
                            },
                            shape = RoundedCornerShape(CornerRadius.sm),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Relancer / Exiger cette pièce", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        if (dossier.history.isNotEmpty()) {
            item {
                Text(
                    text = "Historique complet du dossier (${dossier.history.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(Spacing.xs))
                LegalHistoryTimelineCard(history = dossier.history)
            }
        }
    }

    // Dialog Refus obligatoire avec motif
    if (slotToReject != null) {
        val target = slotToReject!!
        AlertDialog(
            onDismissRequest = { slotToReject = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text("Refuser : ${target.category.label}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "Saisissez le motif du refus qui sera transmis au propriétaire / agent :",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = {
                            rejectReason = it
                            if (it.isNotBlank()) rejectError = false
                        },
                        label = { Text("Motif du refus (obligatoire) *") },
                        placeholder = { Text("Ex: Document illisible, cachet manquant, date dépassée...") },
                        isError = rejectError,
                        supportingText = {
                            if (rejectError) {
                                Text("Le motif de refus est obligatoire.", color = DesignColors.Error, fontSize = 11.sp)
                            }
                        },
                        minLines = 2,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = rejectReason.trim()
                        if (trimmed.isBlank()) {
                            rejectError = true
                            return@Button
                        }
                        onRejectDocument(target.category.code, trimmed)
                        slotToReject = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error)
                ) {
                    Text("Confirmer le refus", fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { slotToReject = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    // Dialog Demande de document supplémentaire
    if (showRequestDialog) {
        var chosenCategory by remember {
            mutableStateOf(preselectedRequestCategory ?: dossier.slots.first().category)
        }
        var requestNote by remember { mutableStateOf("") }
        var noteError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showRequestDialog = false },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text("Demander un document", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    Text("Catégorie demandée :", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(dossier.slots, key = { it.category.code }) { s ->
                            FilterChip(
                                selected = chosenCategory.code == s.category.code,
                                onClick = { chosenCategory = s.category },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(chosenCategory.code == s.category.code),
                                label = { Text(s.category.label, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = requestNote,
                        onValueChange = {
                            requestNote = it
                            if (it.isNotBlank()) noteError = false
                        },
                        label = { Text("Précision pour le déposant (obligatoire) *") },
                        placeholder = { Text("Ex: Merci de fournir le certificat de situation juridique daté de moins de 3 mois.") },
                        isError = noteError,
                        minLines = 3,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = requestNote.trim()
                        if (trimmed.isBlank()) {
                            noteError = true
                            return@Button
                        }
                        onRequestAdditionalDocument(chosenCategory.code, trimmed)
                        showRequestDialog = false
                    },
                    shape = RoundedCornerShape(CornerRadius.md)
                ) {
                    Text("Envoyer la demande", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRequestDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun DepositorAuthorizationCard(
    owner: User?,
    agent: User?
) {
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Badge, contentDescription = null, tint = DesignColors.Primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Identité & autorisations du déposant",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            if (owner != null) {
                Text(
                    text = "Propriétaire : ${owner.fullName} • ${owner.email} • ${owner.phone}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Statut compte : ${owner.accountStatus.label} (${owner.verificationStatus})" +
                        if (owner.idCardNumber.isNotBlank()) " • CIN : ${owner.idCardNumber}" else "",
                    fontSize = 11.sp,
                    color = if (owner.isApproved && !owner.isSuspended) DesignColors.Success else DesignColors.Error
                )
            }
            if (agent != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                Text(
                    text = "Agent mandaté : ${agent.fullName} • ${agent.email}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DesignColors.Primary
                )
                Text(
                    text = "Statut compte : ${agent.accountStatus.label}" +
                        if (agent.professionalLicense.isNotBlank()) " • Carte Pro : ${agent.professionalLicense}" else "",
                    fontSize = 11.sp,
                    color = if (agent.isApproved && !agent.isSuspended) DesignColors.Success else DesignColors.Error
                )
            }
        }
    }
}
