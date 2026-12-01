package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.UserRole
import com.example.data.model.VisitRequestWithDetails
import com.example.data.model.VisitStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusPill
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

@Composable
fun VisitsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val visitRequests by viewModel.visitRequests.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    var selectedStatusFilter by remember { mutableStateOf<VisitStatus?>(null) }
    var rescheduleTarget by remember { mutableStateOf<VisitRequestWithDetails?>(null) }
    var reasonTarget by remember { mutableStateOf<Pair<VisitRequestWithDetails, VisitStatus>?>(null) }
    var completeTarget by remember { mutableStateOf<VisitRequestWithDetails?>(null) }
    var reasonOrNotesInput by remember { mutableStateOf("") }

    val filteredVisits = visitRequests.filter {
        selectedStatusFilter == null || it.request.status == selectedStatusFilter
    }

    val isOwnerOrAgent = currentUser?.role == UserRole.OWNER || currentUser?.role == UserRole.AGENT

    // Protection compte en attente de validation ADMIN pour les professionnels
    val isPendingPro = currentUser != null && !currentUser!!.isApproved && isOwnerOrAgent
    if (isPendingPro) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = androidx.compose.foundation.shape.CircleShape,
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
                text = "Votre compte est en attente de validation par l'administrateur. Vos fonctionnalités de gestion des visites seront disponibles après approbation.",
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Column(modifier = Modifier.padding(Spacing.lg)) {
            Text(
                text = if (isOwnerOrAgent) "Visites Reçues" else "Mes Rendez-vous de Visite",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(Spacing.xxs))
            Text(
                text = if (isOwnerOrAgent) "Gérez les plannings et confirmez les créneaux pour vos biens."
                else "Suivez la validation de vos demandes de visite en direct.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(Spacing.md))

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                FilterChip(
                    selected = selectedStatusFilter == null,
                    onClick = { selectedStatusFilter = null },
                    shape = RoundedCornerShape(CornerRadius.pill),
                    border = madaChipBorder(selectedStatusFilter == null),
                    label = { Text("Toutes (${visitRequests.size})", style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    )
                )

                VisitStatus.entries.forEach { status ->
                    val count = visitRequests.count { it.request.status == status }
                    FilterChip(
                        selected = selectedStatusFilter == status,
                        onClick = { selectedStatusFilter = status },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selectedStatusFilter == status),
                        label = { Text("${status.label} ($count)", style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        // Visits List
        if (filteredVisits.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.CalendarMonth,
                title = "Aucune visite trouvée",
                description = if (isOwnerOrAgent) "Aucun candidat n'a réservé de créneau pour ce filtre."
                else "Explorez les biens et planifiez vos premières visites en quelques clics.",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
                modifier = Modifier.fillMaxSize().testTag("visits_list")
            ) {
                items(filteredVisits, key = { it.request.id }) { item ->
                    VisitRequestCard(
                        item = item,
                        isOwnerOrAgent = isOwnerOrAgent,
                        onAccept = { viewModel.updateVisitStatus(item.request.id, VisitStatus.ACCEPTED) },
                        onReject = {
                            reasonOrNotesInput = ""
                            reasonTarget = item to VisitStatus.REJECTED
                        },
                        onCancel = {
                            reasonOrNotesInput = ""
                            reasonTarget = item to VisitStatus.CANCELLED
                        },
                        onComplete = {
                            reasonOrNotesInput = ""
                            completeTarget = item
                        },
                        onReschedule = { rescheduleTarget = item }
                    )
                }
            }
        }
    }

    if (rescheduleTarget != null) {
        val target = rescheduleTarget!!
        val dateOptions = listOf("Demain", "Ce samedi", "Lundi prochain", "Mardi prochain", "Mercredi prochain")
        val timeOptions = listOf("09:30", "10:00", "11:30", "14:30", "16:00", "17:30")
        var selectedDate by remember(target.request.id) {
            mutableStateOf(if (target.request.requestedDate in dateOptions) target.request.requestedDate else dateOptions[0])
        }
        var selectedTime by remember(target.request.id) {
            mutableStateOf(if (target.request.requestedTime in timeOptions) target.request.requestedTime else timeOptions[3])
        }
        AlertDialog(
            onDismissRequest = { rescheduleTarget = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text("Reporter le rendez-vous", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "Bien : ${target.property.title}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Nouvelle date :", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        dateOptions.forEach { d ->
                            FilterChip(
                                selected = selectedDate == d,
                                onClick = { selectedDate = d },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(selectedDate == d),
                                label = { Text(d, fontSize = 12.sp) }
                            )
                        }
                    }
                    Text("Nouvel horaire :", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        timeOptions.forEach { t ->
                            FilterChip(
                                selected = selectedTime == t,
                                onClick = { selectedTime = t },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(selectedTime == t),
                                label = { Text(t, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.rescheduleVisit(target.request.id, selectedDate, selectedTime)
                        rescheduleTarget = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md)
                ) {
                    Text("Confirmer le report", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { rescheduleTarget = null }) { Text("Annuler") }
            }
        )
    }

    if (reasonTarget != null) {
        val (target, targetStatus) = reasonTarget!!
        AlertDialog(
            onDismissRequest = { reasonTarget = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = {
                Text(
                    if (targetStatus == VisitStatus.REJECTED) "Refuser la demande de visite" else "Annuler le rendez-vous",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "Vous pouvez préciser un motif pour ${target.property.title} :",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = reasonOrNotesInput,
                        onValueChange = { reasonOrNotesInput = it },
                        label = { Text("Motif (recommandé)") },
                        placeholder = { Text("Ex: Indisponibilité sur ce créneau") },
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
                        viewModel.updateVisitStatus(target.request.id, targetStatus, reasonOrNotesInput.trim())
                        reasonTarget = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error)
                ) {
                    Text("Confirmer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { reasonTarget = null }) { Text("Fermer") }
            }
        )
    }

    if (completeTarget != null) {
        val target = completeTarget!!
        AlertDialog(
            onDismissRequest = { completeTarget = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text("Visite effectuée", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "Enregistrez un compte-rendu pour la visite de ${target.requester.fullName} :",
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = reasonOrNotesInput,
                        onValueChange = { reasonOrNotesInput = it },
                        label = { Text("Notes / suite à donner (optionnel)") },
                        placeholder = { Text("Ex: Visite réalisée avec succès, souhait de déposer dossier") },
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
                        viewModel.updateVisitStatus(target.request.id, VisitStatus.COMPLETED, reasonOrNotesInput.trim())
                        completeTarget = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md)
                ) {
                    Text("Marquer effectuée", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { completeTarget = null }) { Text("Annuler") }
            }
        )
    }
}

@Composable
private fun VisitRequestCard(
    item: VisitRequestWithDetails,
    isOwnerOrAgent: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onCancel: () -> Unit,
    onComplete: () -> Unit,
    onReschedule: () -> Unit
) {
    val req = item.request
    val prop = item.property

    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.lg)) {
            // Header: Property Preview & Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = item.propertyImageUrl,
                    contentDescription = prop.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(CornerRadius.md))
                )

                Spacer(modifier = Modifier.width(Spacing.md))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = prop.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${prop.city} (${prop.district}) • ${prop.formattedPrice}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                StatusPill(
                    text = req.status.label,
                    backgroundColor = when (req.status) {
                        VisitStatus.ACCEPTED -> DesignColors.Secondary
                        VisitStatus.PENDING -> DesignColors.Warning
                        VisitStatus.REJECTED -> DesignColors.Error
                        VisitStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant
                        VisitStatus.COMPLETED -> DesignColors.Primary
                    }
                )
            }

            Spacer(modifier = Modifier.height(Spacing.md))

            // Time & Date Strip
            Surface(
                shape = RoundedCornerShape(CornerRadius.md),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(
                            text = req.requestedDate,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(
                            text = req.requestedTime,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Requester Details
            Spacer(modifier = Modifier.height(Spacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text(
                    text = "Demandeur : ${item.requester.fullName} • ${item.requester.phone}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }

            if (req.message.isNotBlank()) {
                Spacer(modifier = Modifier.height(Spacing.xxs))
                Text(
                    text = "\"${req.message}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    modifier = Modifier.padding(start = 20.dp)
                )
            }

            if (req.completedNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(Spacing.xxs))
                Text(
                    text = "Compte-rendu : ${req.completedNotes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 20.dp)
                )
            }

            if (req.cancellationReason.isNotBlank()) {
                Spacer(modifier = Modifier.height(Spacing.xxs))
                Text(
                    text = "Motif : ${req.cancellationReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = DesignColors.Error,
                    modifier = Modifier.padding(start = 20.dp)
                )
            }

            // Action Buttons
            if (req.status == VisitStatus.PENDING || req.status == VisitStatus.ACCEPTED) {
                Spacer(modifier = Modifier.height(Spacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    if (req.status == VisitStatus.PENDING && isOwnerOrAgent) {
                        OutlinedButton(
                            onClick = onReject,
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                            border = BorderStroke(BorderWidth.hairline, DesignColors.Error.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = ButtonHeight.standard)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Refuser", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = onReschedule,
                            shape = RoundedCornerShape(CornerRadius.md),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = ButtonHeight.standard)
                        ) {
                            Icon(Icons.Default.EditCalendar, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reporter", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = onAccept,
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Secondary),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = ButtonHeight.standard)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Accepter", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else if (req.status == VisitStatus.ACCEPTED && isOwnerOrAgent) {
                        Button(
                            onClick = onComplete,
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = ButtonHeight.standard)
                        ) {
                            Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Effectuée", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onReschedule,
                            shape = RoundedCornerShape(CornerRadius.md),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = ButtonHeight.standard)
                        ) {
                            Icon(Icons.Default.EditCalendar, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reporter", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = ButtonHeight.standard)
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Annuler", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onReschedule,
                            shape = RoundedCornerShape(CornerRadius.md),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = ButtonHeight.standard)
                        ) {
                            Icon(Icons.Default.EditCalendar, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reporter", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = ButtonHeight.standard)
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Annuler", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
