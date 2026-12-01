package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.IdentityDocument
import com.example.data.model.IdentityReviewLog
import com.example.data.model.IdentityVerificationStatus
import com.example.data.model.User
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Spacing

@Composable
fun AdminVerificationDialog(
    user: User,
    identityDocuments: List<IdentityDocument> = emptyList(),
    reviewLogs: List<IdentityReviewLog> = emptyList(),
    onPreviewDocument: (Long) -> Unit = {},
    onApproveDocument: ((documentId: Long, notes: String) -> Unit)? = null,
    onRejectDocument: ((documentId: Long, notes: String) -> Unit)? = null,
    onApprove: (notes: String) -> Unit,
    onReject: (notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var adminNotes by remember { mutableStateOf("") }
    var rejectionError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val latestPendingOrAnyDoc = remember(identityDocuments) {
        identityDocuments.firstOrNull { it.status == IdentityVerificationStatus.PENDING }
            ?: identityDocuments.firstOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(Spacing.sm))
                Column {
                    Text(text = "Vérification d'identité (KYC)", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(text = "${user.fullName} • Rôle ${user.role.name}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Card(
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(Spacing.sm)) {
                        Text(text = "Demandeur : ${user.fullName}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(text = "Email : ${user.email} • Tél : ${user.phone}", fontSize = 11.sp)
                        Text(text = "Statut global : ${user.verificationStatus}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (identityDocuments.isNotEmpty()) {
                    Text("Pièces déposées en coffre privé (${identityDocuments.size}) :", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    identityDocuments.forEach { doc ->
                        IdentityDocumentRow(
                            doc = doc,
                            onPreview = { onPreviewDocument(doc.id) }
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.md),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(Spacing.xs))
                                Text(
                                    text = "Numéro d'identité (CIN) : " + (user.idCardNumber.ifBlank { "CIN non renseigné" }),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Business, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(Spacing.xs))
                                Text(
                                    text = "Licence / NIF / Statut Pro : " + (user.professionalLicense.ifBlank { "Non renseigné" }),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            if (user.verificationDocumentUrl.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(text = "Aperçu de la pièce justificative :", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(130.dp)
                                        .clip(RoundedCornerShape(CornerRadius.sm))
                                ) {
                                    val docRequest = remember(user.verificationDocumentUrl) {
                                        ImageRequest.Builder(context)
                                            .data(user.verificationDocumentUrl)
                                            .crossfade(true)
                                            .error(R.drawable.hero_real_estate)
                                            .fallback(R.drawable.hero_real_estate)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = docRequest,
                                        contentDescription = "Document justificatif",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }

                if (reviewLogs.isNotEmpty()) {
                    Text("Journal des contrôles :", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    reviewLogs.take(4).forEach { log ->
                        Text(
                            text = "• [${log.action}] ${log.notes} (${formatLegalDateTime(log.timestamp)})",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (rejectionError != null) {
                    Text(text = rejectionError!!, color = DesignColors.Error, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedTextField(
                    value = adminNotes,
                    onValueChange = {
                        adminNotes = it
                        if (it.isNotBlank()) rejectionError = null
                    },
                    label = { Text("Observations ou motif d'examen") },
                    placeholder = { Text("Obligatoire en cas de refus (ex : CIN illisible ou expirée)") },
                    minLines = 2,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("admin_verification_notes_input")
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OutlinedButton(
                    onClick = {
                        val cleanReason = adminNotes.trim()
                        if (cleanReason.isBlank()) {
                            rejectionError = "Veuillez saisir un motif précis avant de refuser le dossier."
                            return@OutlinedButton
                        }
                        if (latestPendingOrAnyDoc != null && onRejectDocument != null) {
                            onRejectDocument(latestPendingOrAnyDoc.id, cleanReason)
                        } else {
                            onReject(cleanReason)
                        }
                        onDismiss()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                    shape = RoundedCornerShape(CornerRadius.md),
                    modifier = Modifier.testTag("admin_reject_docs_btn")
                ) {
                    Text("Refuser dossier", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val okNotes = adminNotes.trim().ifBlank { "Pièces d'identité conformes et vérifiées par l'administration." }
                        if (latestPendingOrAnyDoc != null && onApproveDocument != null) {
                            onApproveDocument(latestPendingOrAnyDoc.id, okNotes)
                        } else {
                            onApprove(okNotes)
                        }
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                    shape = RoundedCornerShape(CornerRadius.md),
                    modifier = Modifier.testTag("admin_approve_docs_btn")
                ) {
                    Text("Approuver & Certifier", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}
