package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentVerificationHistory
import com.example.data.model.DocumentVerificationStatus
import com.example.data.model.LegalCategorySlot
import com.example.data.model.LegalDossierPublicSummary
import com.example.data.model.LegalTenureRegime
import com.example.data.model.PropertyLegalDossierDetail
import com.example.data.model.SecureDocumentContent
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.Spacing
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatLegalDate(millis: Long?): String {
    if (millis == null || millis <= 0L) return "—"
    return SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date(millis))
}

fun formatLegalDateTime(millis: Long): String {
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date(millis))
}

fun parseLegalDateInput(input: String): Long? {
    val clean = input.trim()
    if (clean.isBlank()) return null
    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).apply { isLenient = false }
    return runCatching { sdf.parse(clean)?.time }.getOrNull()
}

fun formatFileSizeLabel(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes o"
        bytes < 1024L * 1024L -> "${bytes / 1024L} Ko"
        else -> String.format(Locale.FRANCE, "%.1f Mo", bytes / (1024.0 * 1024.0))
    }
}

@Composable
fun legalStatusColors(status: DocumentVerificationStatus): Triple<Color, Color, ImageVector> {
    return when (status) {
        DocumentVerificationStatus.VERIFIED ->
            Triple(DesignColors.Success, DesignColors.SuccessContainer, Icons.Default.VerifiedUser)
        DocumentVerificationStatus.PENDING ->
            Triple(DesignColors.Warning, DesignColors.WarningContainer, Icons.Default.HourglassTop)
        DocumentVerificationStatus.REJECTED ->
            Triple(DesignColors.Error, DesignColors.ErrorContainer, Icons.Default.ErrorOutline)
        DocumentVerificationStatus.EXPIRED ->
            Triple(Color(0xFFB45309), Color(0xFFFEF3C7), Icons.Default.Schedule)
        DocumentVerificationStatus.MISSING ->
            Triple(Color(0xFF64748B), Color(0xFFF1F5F9), Icons.Default.WarningAmber)
    }
}

@Composable
fun LegalStatusBadge(
    status: DocumentVerificationStatus,
    modifier: Modifier = Modifier
) {
    val (fg, bg, icon) = legalStatusColors(status)
    Surface(
        shape = RoundedCornerShape(CornerRadius.pill),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = status.label,
                color = fg,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Indicateur public strictement anonymisé : affiche uniquement le statut de vérification du dossier
 * aux visiteurs publics, sans jamais exposer aucun document confidentiel ni chemin privé.
 */
@Composable
fun PublicLegalVerificationBadgeCard(
    summary: LegalDossierPublicSummary,
    modifier: Modifier = Modifier
) {
    val (fg, bg, icon) = legalStatusColors(summary.overallStatus)
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = modifier
            .fillMaxWidth()
            .testTag("public_legal_verification_card")
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = CircleShape,
                        color = bg,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = summary.publicStatusLabel,
                                tint = fg,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Column {
                        Text(
                            text = "Dossier juridique",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = summary.publicStatusLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = fg
                        )
                    }
                }
                LegalStatusBadge(status = summary.overallStatus)
            }

            Spacer(modifier = Modifier.height(Spacing.sm))
            Text(
                text = summary.publicStatusDescription,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 17.sp
            )

            Spacer(modifier = Modifier.height(Spacing.xs))
            Surface(
                shape = RoundedCornerShape(CornerRadius.sm),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pièces originales confidentielles (${summary.verifiedCount}/${maxOf(summary.requiredCount, summary.verifiedCount)} vérifiées) • Accès réservé aux parties habilitées.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Section complète "Dossier juridique" pour les utilisateurs autorisés :
 * Propriétaire du bien, Agent mandaté ou Administrateur.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PropertyLegalDossierSection(
    dossier: PropertyLegalDossierDetail,
    isAdmin: Boolean,
    onUploadOrReplace: (
        category: DocumentCategory,
        uri: Uri,
        title: String,
        description: String,
        issuedAt: Long,
        expiresAt: Long?
    ) -> Unit,
    onOpenDocument: (Long) -> Unit,
    onDeleteDocument: (Long) -> Unit,
    onUpdateLegalProfile: (LegalTenureRegime, Boolean, Boolean) -> Unit,
    onToggleCategoryApplicability: (categoryCode: String, isApplicable: Boolean, isRequired: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNonApplicable by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var uploadTargetSlot by remember { mutableStateOf<LegalCategorySlot?>(null) }
    var deleteDocConfirmId by remember { mutableStateOf<Pair<Long, String>?>(null) }

    val visibleSlots = remember(dossier.slots, showNonApplicable) {
        if (showNonApplicable) dossier.slots
        else dossier.slots.filter { it.isApplicable || it.activeDocument != null || it.requestedByAdmin }
    }

    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = modifier
            .fillMaxWidth()
            .testTag("authorized_legal_dossier_section")
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            // En-tête Dossier Juridique
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.md),
                        color = DesignColors.PrimaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Gavel,
                                contentDescription = null,
                                tint = DesignColors.Primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Column {
                        Text(
                            text = "Dossier juridique",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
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

            // Compteurs synthèse
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                DossierCountChip("Vérifiés", dossier.verifiedCount, DesignColors.Success)
                DossierCountChip("En attente", dossier.pendingCount, DesignColors.Warning)
                DossierCountChip("Manquants", dossier.missingRequiredCount, Color(0xFF64748B))
                if (dossier.rejectedCount > 0) {
                    DossierCountChip("Refusés", dossier.rejectedCount, DesignColors.Error)
                }
                if (dossier.expiredCount > 0) {
                    DossierCountChip("Expirés", dossier.expiredCount, Color(0xFFB45309))
                }
            }

            // Configuration statut juridique & affichage catégories optionnelles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showProfileDialog = true },
                    shape = RoundedCornerShape(CornerRadius.md),
                    contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("legal_profile_config_btn")
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Configurer statut juridique", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = { showNonApplicable = !showNonApplicable },
                    shape = RoundedCornerShape(CornerRadius.md),
                    contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 6.dp),
                    modifier = Modifier.testTag("toggle_all_categories_btn")
                ) {
                    Icon(
                        if (showNonApplicable) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        if (showNonApplicable) "Masquer N/A" else "Toutes (${dossier.slots.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

            // Liste des catégories du dossier
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                visibleSlots.forEach { slot ->
                    LegalDocumentSlotCard(
                        slot = slot,
                        isAdmin = isAdmin,
                        onUploadClick = { uploadTargetSlot = slot },
                        onViewClick = { slot.activeDocument?.let { onOpenDocument(it.id) } },
                        onDeleteClick = {
                            slot.activeDocument?.let { doc ->
                                deleteDocConfirmId = doc.id to doc.fileName
                            }
                        },
                        onToggleApplicability = { applicable, required ->
                            onToggleCategoryApplicability(slot.category.code, applicable, required)
                        }
                    )
                }
            }

            // Historique des modifications du dossier juridique
            if (dossier.history.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showHistory = !showHistory },
                    shape = RoundedCornerShape(CornerRadius.md),
                    modifier = Modifier.fillMaxWidth().testTag("legal_dossier_history_toggle")
                ) {
                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Historique juridique (${dossier.history.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        if (showHistory) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null
                    )
                }

                if (showHistory) {
                    LegalHistoryTimelineCard(history = dossier.history)
                }
            }
        }
    }

    if (uploadTargetSlot != null) {
        val targetSlot = uploadTargetSlot!!
        LegalDocumentUploadDialog(
            category = targetSlot.category,
            existingDocument = targetSlot.activeDocument,
            onDismiss = { uploadTargetSlot = null },
            onSubmit = { uri, title, description, issuedAt, expiresAt ->
                onUploadOrReplace(targetSlot.category, uri, title, description, issuedAt, expiresAt)
                uploadTargetSlot = null
            }
        )
    }

    if (showProfileDialog) {
        PropertyLegalProfileDialog(
            propertyTypeLabel = dossier.property.propertyType.label,
            currentProfile = dossier.legalProfile,
            onDismiss = { showProfileDialog = false },
            onSave = { regime, isCoOwn, isBuilt ->
                onUpdateLegalProfile(regime, isCoOwn, isBuilt)
                showProfileDialog = false
            }
        )
    }

    if (deleteDocConfirmId != null) {
        val (docId, fileName) = deleteDocConfirmId!!
        AlertDialog(
            onDismissRequest = { deleteDocConfirmId = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = DesignColors.Error) },
            title = { Text("Supprimer ce document ?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Confirmez-vous la suppression de « $fileName » ? Le statut de cette catégorie repassera à Manquant et l'action sera tracée dans l'historique.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDocument(docId)
                        deleteDocConfirmId = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error)
                ) {
                    Text("Supprimer", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteDocConfirmId = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun DossierCountChip(label: String, count: Int, accentColor: Color) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.pill),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f))
    ) {
        Text(
            text = "$label : $count",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = accentColor,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 4.dp)
        )
    }
}

@Composable
private fun LegalDocumentSlotCard(
    slot: LegalCategorySlot,
    isAdmin: Boolean,
    onUploadClick: () -> Unit,
    onViewClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onToggleApplicability: (isApplicable: Boolean, isRequired: Boolean) -> Unit
) {
    val doc = slot.activeDocument
    val verif = slot.verification
    val borderColor = when {
        !slot.isApplicable -> MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
        slot.effectiveStatus == DocumentVerificationStatus.REJECTED -> DesignColors.Error.copy(alpha = 0.45f)
        slot.effectiveStatus == DocumentVerificationStatus.EXPIRED -> Color(0xFFD97706).copy(alpha = 0.45f)
        slot.effectiveStatus == DocumentVerificationStatus.VERIFIED -> DesignColors.Success.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    }

    Surface(
        shape = RoundedCornerShape(CornerRadius.md),
        color = if (slot.isApplicable) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("legal_slot_${slot.category.code}")
    ) {
        Column(
            modifier = Modifier.padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = Spacing.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = slot.category.label,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (slot.isApplicable) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        if (!slot.isApplicable) {
                            MiniTag("Non applicable", Color(0xFF64748B))
                        } else if (slot.isRequired) {
                            MiniTag("Obligatoire", DesignColors.Primary)
                        } else {
                            MiniTag("Optionnel", Color(0xFF0284C7))
                        }
                        if (slot.requestedByAdmin) {
                            MiniTag("Demandé par Admin", DesignColors.Error)
                        }
                    }
                }

                if (slot.isApplicable) {
                    LegalStatusBadge(status = slot.effectiveStatus)
                } else {
                    TextButton(
                        onClick = { onToggleApplicability(true, false) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Activer", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(
                text = slot.category.description,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 15.sp
            )

            // Demande complémentaire explicite de l'administrateur
            if (!slot.adminRequestNote.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(CornerRadius.sm),
                    color = DesignColors.WarningContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Demande Admin : ${slot.adminRequestNote}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF92400E),
                        modifier = Modifier.padding(Spacing.sm)
                    )
                }
            }

            // Motif de refus si rejeté
            if (slot.effectiveStatus == DocumentVerificationStatus.REJECTED && !verif?.rejectionReason.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(CornerRadius.sm),
                    color = DesignColors.ErrorContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Motif du refus : ${verif?.rejectionReason}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DesignColors.Error,
                        modifier = Modifier.padding(Spacing.sm)
                    )
                }
            }

            // Détails du fichier déposé
            if (doc != null) {
                Surface(
                    shape = RoundedCornerShape(CornerRadius.sm),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(Spacing.sm), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (doc.mimeType == "application/pdf") Icons.Default.PictureAsPdf else Icons.Default.Image,
                                contentDescription = null,
                                tint = if (doc.mimeType == "application/pdf") Color(0xFFDC2626) else DesignColors.Primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${doc.fileName} (v${doc.version} • ${formatFileSizeLabel(doc.fileSizeBytes)})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (doc.description.isNotBlank()) {
                            Text(
                                text = doc.description,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            Text(
                                text = "Émis le : ${formatLegalDate(doc.issuedAt)}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (doc.expiresAt != null) {
                                Text(
                                    text = "Expire le : ${formatLegalDate(doc.expiresAt)}",
                                    fontSize = 10.sp,
                                    fontWeight = if (slot.effectiveStatus == DocumentVerificationStatus.EXPIRED) FontWeight.Bold else FontWeight.Normal,
                                    color = if (slot.effectiveStatus == DocumentVerificationStatus.EXPIRED) DesignColors.Error
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (slot.uploader != null) {
                            Text(
                                text = "Déposé par : ${slot.uploader.fullName}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (slot.isApplicable) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (doc != null) {
                        OutlinedButton(
                            onClick = onViewClick,
                            shape = RoundedCornerShape(CornerRadius.sm),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f).height(36.dp).testTag("legal_view_${slot.category.code}")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Consulter", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Button(
                            onClick = onUploadClick,
                            shape = RoundedCornerShape(CornerRadius.sm),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f).height(36.dp).testTag("legal_replace_${slot.category.code}")
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remplacer", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        IconButton(
                            onClick = onDeleteClick,
                            modifier = Modifier.size(36.dp).testTag("legal_delete_${slot.category.code}")
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Supprimer le document",
                                tint = DesignColors.Error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Button(
                            onClick = onUploadClick,
                            shape = RoundedCornerShape(CornerRadius.sm),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f).height(38.dp).testTag("legal_upload_${slot.category.code}")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ajouter (PDF / JPG / PNG)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        if (!slot.requestedByAdmin || isAdmin) {
                            OutlinedButton(
                                onClick = { onToggleApplicability(false, false) },
                                shape = RoundedCornerShape(CornerRadius.sm),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text("N/A", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniTag(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.sm),
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun LegalHistoryTimelineCard(
    history: List<DocumentVerificationHistory>,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.md),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            history.take(30).forEachIndexed { idx, entry ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${entry.action} • ${entry.categoryCode}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = formatLegalDateTime(entry.timestamp),
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (entry.comment.isNotBlank()) {
                        Text(text = entry.comment, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        text = "Par : ${entry.actorName.ifBlank { "Système" }} (${entry.actorRole})",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (idx < minOf(history.size, 30) - 1) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                }
            }
        }
    }
}

@Composable
fun LegalDocumentUploadDialog(
    category: DocumentCategory,
    existingDocument: com.example.data.model.PropertyDocument?,
    onDismiss: () -> Unit,
    onSubmit: (uri: Uri, title: String, description: String, issuedAt: Long, expiresAt: Long?) -> Unit
) {
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedDisplayInfo by remember { mutableStateOf<String?>(null) }
    var titleInput by remember { mutableStateOf(existingDocument?.title ?: category.label) }
    var descriptionInput by remember { mutableStateOf(existingDocument?.description ?: "") }
    var issuedAtInput by remember {
        mutableStateOf(
            if (existingDocument != null) formatLegalDate(existingDocument.issuedAt)
            else formatLegalDate(System.currentTimeMillis())
        )
    }
    var hasExpiration by remember {
        mutableStateOf(existingDocument?.expiresAt != null || category.requiresExpirationDate)
    }
    var expiresAtInput by remember {
        mutableStateOf(existingDocument?.expiresAt?.let { formatLegalDate(it) } ?: "")
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedUri = uri
            selectedDisplayInfo = resolveUriDisplayName(context, uri)
            validationError = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = {
            Text(
                text = if (existingDocument != null) "Remplacer : ${category.label}" else "Ajouter : ${category.label}",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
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
                    text = category.description,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = {
                        documentPickerLauncher.launch(
                            arrayOf("application/pdf", "image/jpeg", "image/png")
                        )
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    modifier = Modifier.fillMaxWidth().testTag("pick_legal_file_btn")
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = selectedDisplayInfo ?: "Sélectionner un fichier (PDF, JPG, JPEG, PNG)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Intitulé du document") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = descriptionInput,
                    onValueChange = { descriptionInput = it },
                    label = { Text("Description / Référence (numéro de titre, notaire...)") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = issuedAtInput,
                    onValueChange = {
                        issuedAtInput = it
                        validationError = null
                    },
                    label = { Text("Date d'émission (JJ/MM/AAAA) *") },
                    placeholder = { Text("Ex: 15/03/2025") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { hasExpiration = !hasExpiration }
                ) {
                    Checkbox(
                        checked = hasExpiration,
                        onCheckedChange = { hasExpiration = it }
                    )
                    Text(
                        text = "Ce document comporte une date d'expiration",
                        fontSize = 12.sp
                    )
                }

                if (hasExpiration) {
                    OutlinedTextField(
                        value = expiresAtInput,
                        onValueChange = {
                            expiresAtInput = it
                            validationError = null
                        },
                        label = { Text("Date d'expiration (JJ/MM/AAAA)") },
                        placeholder = { Text("Ex: 15/03/2027") },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DesignColors.Error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val uri = selectedUri
                    if (uri == null) {
                        validationError = "Veuillez sélectionner un fichier PDF, JPG, JPEG ou PNG."
                        return@Button
                    }
                    val issuedMillis = parseLegalDateInput(issuedAtInput)
                    if (issuedMillis == null) {
                        validationError = "Date d'émission invalide. Format attendu : JJ/MM/AAAA."
                        return@Button
                    }
                    val expiresMillis = if (hasExpiration && expiresAtInput.isNotBlank()) {
                        parseLegalDateInput(expiresAtInput) ?: run {
                            validationError = "Date d'expiration invalide. Format attendu : JJ/MM/AAAA."
                            return@Button
                        }
                    } else null
                    if (expiresMillis != null && expiresMillis < issuedMillis) {
                        validationError = "La date d'expiration doit être postérieure à la date d'émission."
                        return@Button
                    }
                    onSubmit(uri, titleInput.trim(), descriptionInput.trim(), issuedMillis, expiresMillis)
                },
                shape = RoundedCornerShape(CornerRadius.md),
                modifier = Modifier.testTag("confirm_upload_legal_file_btn")
            ) {
                Text("Enregistrer", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

private fun resolveUriDisplayName(context: Context, uri: Uri): String {
    var name = "Document sélectionné"
    runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = c.getString(idx) ?: name
            }
        }
    }
    return name
}

@Composable
fun PropertyLegalProfileDialog(
    propertyTypeLabel: String,
    currentProfile: com.example.data.model.PropertyLegalProfile,
    onDismiss: () -> Unit,
    onSave: (LegalTenureRegime, Boolean, Boolean) -> Unit
) {
    var selectedRegime by remember { mutableStateOf(currentProfile.tenureRegime) }
    var isCoOwnership by remember { mutableStateOf(currentProfile.isCoOwnership) }
    var isExistingConstruction by remember { mutableStateOf(currentProfile.isExistingConstruction) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = { Text("Statut juridique ($propertyTypeLabel)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = "Adaptez les pièces exigées au régime foncier et à la situation réelle du bien :",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LegalTenureRegime.entries.forEach { regime ->
                    val selected = selectedRegime == regime
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.md),
                        color = if (selected) DesignColors.PrimaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) DesignColors.Primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedRegime = regime }
                    ) {
                        Row(
                            modifier = Modifier.padding(Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = regime.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) DesignColors.Primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = DesignColors.Primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bien en copropriété", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Switch(checked = isCoOwnership, onCheckedChange = { isCoOwnership = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Construction bâtie existante", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Switch(checked = isExistingConstruction, onCheckedChange = { isExistingConstruction = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedRegime, isCoOwnership, isExistingConstruction) }) {
                Text("Appliquer", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

/**
 * Visionneuse interne sécurisée pour PDF (PdfRenderer) et Images (JPG/JPEG/PNG)
 * depuis le stockage privé interne de l'application.
 */
@Composable
fun SecureDocumentViewerDialog(
    content: SecureDocumentContent,
    onDismiss: () -> Unit
) {
    val doc = content.document
    val isPdf = doc.mimeType == "application/pdf"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(CornerRadius.xl),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(min = 340.dp, max = 660.dp)
                .testTag("secure_document_viewer_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${doc.fileName} • v${doc.version} • Coffre privé sécurisé",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Fermer")
                    }
                }

                // Body preview
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF111827)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPdf) {
                        PdfPagesViewer(file = File(doc.privateStoragePath), rawBytes = content.bytes)
                    } else {
                        val bitmap = remember(content.bytes) {
                            BitmapFactory.decodeByteArray(content.bytes, 0, content.bytes.size)
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = doc.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(Spacing.sm)
                            )
                        } else {
                            Text(
                                text = "Impossible de décoder cette image.",
                                color = Color.White,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                // Metadata footer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (doc.description.isNotBlank()) {
                        Text(text = doc.description, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Text(
                        text = "Émission : ${formatLegalDate(doc.issuedAt)} • Expiration : ${formatLegalDate(doc.expiresAt)} • SHA-256 : ${doc.sha256Checksum.take(12)}…",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PdfPagesViewer(file: File, rawBytes: ByteArray) {
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pdfError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    DisposableEffect(file.absolutePath, pageIndex) {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var tempCopy: File? = null
        try {
            val target = if (file.exists()) file else File.createTempFile("preview_", ".pdf", context.cacheDir).also {
                it.writeBytes(rawBytes)
                tempCopy = it
            }
            pfd = ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            pageCount = renderer.pageCount
            if (pageCount > 0) {
                val safeIndex = pageIndex.coerceIn(0, pageCount - 1)
                renderer.openPage(safeIndex).use { page ->
                    val bmp = Bitmap.createBitmap(
                        (page.width * 2).coerceAtLeast(1),
                        (page.height * 2).coerceAtLeast(1),
                        Bitmap.Config.ARGB_8888
                    )
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    renderedBitmap = bmp
                }
            }
        } catch (e: Exception) {
            pdfError = "Aperçu PDF indisponible (${e.message ?: "format non pris en charge"})"
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            runCatching { tempCopy?.delete() }
        }
        onDispose { }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        when {
            pdfError != null -> {
                Text(text = pdfError!!, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(Spacing.md))
            }
            renderedBitmap != null -> {
                Image(
                    bitmap = renderedBitmap!!.asImageBitmap(),
                    contentDescription = "Page PDF ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(Spacing.sm)
                )
                if (pageCount > 1) {
                    Row(
                        modifier = Modifier.padding(bottom = Spacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { if (pageIndex > 0) pageIndex-- },
                            enabled = pageIndex > 0
                        ) {
                            Text("Précédent", color = Color.White)
                        }
                        Text(
                            text = "Page ${pageIndex + 1} / $pageCount",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = { if (pageIndex < pageCount - 1) pageIndex++ },
                            enabled = pageIndex < pageCount - 1
                        ) {
                            Text("Suivant", color = Color.White)
                        }
                    }
                }
            }
            else -> {
                Text("Chargement du document PDF…", color = Color.White, fontSize = 12.sp)
            }
        }
    }
}
