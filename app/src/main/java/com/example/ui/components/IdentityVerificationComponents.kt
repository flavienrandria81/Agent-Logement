package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.IdentityDocType
import com.example.data.model.IdentityDocument
import com.example.data.model.IdentityReviewLog
import com.example.data.model.IdentityVerificationStatus
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.repository.SecureIdentityDocumentContent
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.Spacing
import java.io.File

@Composable
fun UserIdentityVerificationCard(
    user: User,
    documents: List<IdentityDocument>,
    reviewLogs: List<IdentityReviewLog>,
    isBusy: Boolean,
    onSubmitDocument: (docType: IdentityDocType, docNumber: String, proRef: String, uri: Uri) -> Unit,
    onOpenPrivateDocument: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSubmitDialog by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(CornerRadius.xl),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = modifier.fillMaxWidth().testTag("user_kyc_verification_card")
    ) {
        Column(modifier = Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Column {
                        Text(
                            text = "Vérification d'identité (KYC)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Stockage privé chiffré • Accessible uniquement par vous et l'admin",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IdentityGlobalStatusBadge(user.verificationStatus)
            }

            if (user.verificationNotes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(CornerRadius.sm),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Décision administration : ${user.verificationNotes}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(Spacing.sm)
                    )
                }
            }

            if (documents.isEmpty()) {
                Text(
                    text = "Aucune pièce d'identité déposée dans le coffre privé. Soumettez votre CIN, passeport ou justificatif pour obtenir le badge vérifié.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    documents.forEach { doc ->
                        IdentityDocumentRow(doc = doc, onPreview = { onOpenPrivateDocument(doc.id) })
                    }
                }
            }

            if (reviewLogs.isNotEmpty()) {
                val latest = reviewLogs.first()
                Text(
                    text = "Dernier suivi : ${latest.notes} (${formatLegalDateTime(latest.timestamp)})",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = { showSubmitDialog = true },
                enabled = !isBusy,
                shape = RoundedCornerShape(CornerRadius.md),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("kyc_submit_document_btn")
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (documents.isEmpty()) "Déposer ma pièce d'identité" else "Ajouter ou renouveler une pièce",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showSubmitDialog) {
        SubmitIdentityDocumentDialog(
            userRole = user.role,
            initialIdNumber = user.idCardNumber,
            initialProRef = user.professionalLicense,
            onSubmit = { type, num, proRef, uri ->
                onSubmitDocument(type, num, proRef, uri)
                showSubmitDialog = false
            },
            onDismiss = { showSubmitDialog = false }
        )
    }
}

@Composable
private fun IdentityGlobalStatusBadge(status: String) {
    val (label, bg, fg) = when (status.uppercase()) {
        "VERIFIE", "VERIFIED" -> Triple("Identité vérifiée", Color(0xFFDCFCE7), Color(0xFF166534))
        "EN_ATTENTE", "SUBMITTED", "PENDING" -> Triple("En examen", Color(0xFFFEF3C7), Color(0xFF92400E))
        "REJETE", "REJECTED" -> Triple("Refusée", Color(0xFFFEE2E2), Color(0xFF991B1B))
        else -> Triple("Non vérifiée", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Surface(shape = RoundedCornerShape(CornerRadius.pill), color = bg) {
        Text(
            text = label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 3.dp)
        )
    }
}

@Composable
fun IdentityDocumentRow(
    doc: IdentityDocument,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (doc.status) {
        IdentityVerificationStatus.APPROVED -> Color(0xFFDCFCE7) to Color(0xFF166534)
        IdentityVerificationStatus.PENDING -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        IdentityVerificationStatus.REJECTED -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
    }

    Surface(
        shape = RoundedCornerShape(CornerRadius.md),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (doc.mimeType == "application/pdf") Icons.Default.PictureAsPdf else Icons.Default.Badge,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(Spacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "${doc.documentType.label} • ${doc.documentNumber}", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${doc.originalFileName} (${formatFileSizeLabel(doc.fileSizeBytes)})",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (doc.reviewNotes.isNotBlank()) {
                    Text(text = doc.reviewNotes, fontSize = 10.sp, color = fg, maxLines = 2)
                }
            }
            Spacer(modifier = Modifier.width(Spacing.xs))
            Surface(shape = RoundedCornerShape(CornerRadius.pill), color = bg) {
                Text(
                    doc.status.label,
                    color = fg,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            IconButton(
                onClick = onPreview,
                modifier = Modifier.size(48.dp).testTag("preview_kyc_doc_${doc.id}")
            ) {
                Icon(Icons.Default.Visibility, contentDescription = "Consulter en coffre privé", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubmitIdentityDocumentDialog(
    userRole: UserRole,
    initialIdNumber: String,
    initialProRef: String,
    onSubmit: (docType: IdentityDocType, docNumber: String, proRef: String, uri: Uri) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(IdentityDocType.CIN) }
    var docNumber by remember { mutableStateOf(initialIdNumber) }
    var proRef by remember { mutableStateOf(initialProRef) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            errorMsg = null
        }
    }
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            errorMsg = null
        }
    }

    val availableTypes = if (userRole == UserRole.OWNER || userRole == UserRole.AGENT) {
        IdentityDocType.entries
    } else {
        listOf(IdentityDocType.CIN, IdentityDocType.PASSPORT)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = { Text("Dépôt sécurisé d'identité", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Fichier confiné en coffre privé interne (PDF, JPG ou PNG, max 15 Mo).", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = DesignColors.Error, fontSize = 12.sp)
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    availableTypes.forEach { t ->
                        val isSelected = selectedType == t
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedType = t },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(isSelected),
                            label = { Text(t.label, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium) }
                        )
                    }
                }

                OutlinedTextField(
                    value = docNumber,
                    onValueChange = { docNumber = it },
                    label = { Text("Numéro de pièce officiel *") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("kyc_doc_number_input")
                )

                if (userRole == UserRole.OWNER || userRole == UserRole.AGENT) {
                    OutlinedTextField(
                        value = proRef,
                        onValueChange = { proRef = it },
                        label = { Text("NIF / STAT / Carte pro (optionnel)") },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            imagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = "Choisir photo", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Photo", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    OutlinedButton(
                        onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Choisir PDF", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDF", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }

                if (pickedUri != null) {
                    Text(
                        text = "Document prêt : ${pickedUri!!.lastPathSegment ?: "fichier sélectionné"}",
                        fontSize = 11.sp,
                        color = DesignColors.Success,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (docNumber.trim().length < 4) {
                        errorMsg = "Numéro d'identité requis (au moins 4 caractères)."
                        return@Button
                    }
                    val uri = pickedUri
                    if (uri == null) {
                        errorMsg = "Veuillez sélectionner une photo ou un PDF de votre pièce."
                        return@Button
                    }
                    onSubmit(selectedType, docNumber.trim(), proRef.trim(), uri)
                },
                shape = RoundedCornerShape(CornerRadius.md),
                modifier = Modifier.testTag("kyc_confirm_upload_btn")
            ) {
                Text("Déposer", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
fun IdentitySecureDocumentViewerDialog(
    content: SecureIdentityDocumentContent,
    onDismiss: () -> Unit
) {
    val doc = content.document
    val isPdf = doc.mimeType == "application/pdf"
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(CornerRadius.lg),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(min = 320.dp, max = 640.dp)
                .testTag("kyc_secure_viewer_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${doc.documentType.label} • ${doc.documentNumber}", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Coffre privé KYC • SHA-256 : ${doc.sha256Checksum.take(12)}…", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Fermer l'aperçu")
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().background(Color(0xFF111827)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPdf) {
                        var pageIndex by remember { mutableIntStateOf(0) }
                        var pageCount by remember { mutableIntStateOf(0) }
                        var rendered by remember { mutableStateOf<Bitmap?>(null) }
                        var pdfErr by remember { mutableStateOf<String?>(null) }
                        DisposableEffect(doc.storedFilePath, pageIndex) {
                            var pfd: ParcelFileDescriptor? = null
                            var renderer: PdfRenderer? = null
                            var tmp: File? = null
                            try {
                                val src = File(doc.storedFilePath)
                                val target = if (src.exists()) src else File.createTempFile("kyc_", ".pdf", context.cacheDir).also {
                                    it.writeBytes(content.bytes)
                                    tmp = it
                                }
                                pfd = ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY)
                                renderer = PdfRenderer(pfd)
                                pageCount = renderer.pageCount
                                if (pageCount > 0) {
                                    renderer.openPage(pageIndex.coerceIn(0, pageCount - 1)).use { page ->
                                        val bmp = Bitmap.createBitmap((page.width * 2).coerceAtLeast(1), (page.height * 2).coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                                        bmp.eraseColor(android.graphics.Color.WHITE)
                                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        rendered = bmp
                                    }
                                }
                            } catch (e: Exception) {
                                pdfErr = "Aperçu PDF indisponible (${e.message ?: "format"})"
                            } finally {
                                runCatching { renderer?.close() }
                                runCatching { pfd?.close() }
                                runCatching { tmp?.delete() }
                            }
                            onDispose { }
                        }
                        if (pdfErr != null) {
                            Text(pdfErr!!, color = Color.White, fontSize = 12.sp)
                        } else if (rendered != null) {
                            Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(
                                    bitmap = rendered!!.asImageBitmap(),
                                    contentDescription = doc.originalFileName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.weight(1f).fillMaxWidth().padding(Spacing.sm)
                                )
                                if (pageCount > 1) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                                        TextButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                                            Text("Précédent", color = Color.White)
                                        }
                                        Text("Page ${pageIndex + 1}/$pageCount", color = Color.White, modifier = Modifier.align(Alignment.CenterVertically))
                                        TextButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }, enabled = pageIndex < pageCount - 1) {
                                            Text("Suivant", color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val bitmap = remember(content.bytes) {
                            BitmapFactory.decodeByteArray(content.bytes, 0, content.bytes.size)
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = doc.originalFileName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(Spacing.sm)
                            )
                        } else {
                            Text("Impossible d'afficher l'image.", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
