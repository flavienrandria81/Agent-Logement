package com.example.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AccountStatus
import com.example.data.model.AdminStats
import com.example.data.model.InquiryStatus
import com.example.data.model.InquiryType
import com.example.data.model.Property
import com.example.data.model.PropertyInquiry
import com.example.data.model.PropertyInquiryWithDetails
import com.example.data.model.PropertyWithDetails
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import com.example.ui.viewmodel.MainViewModel

/**
 * Section Gestion des Propriétaires
 */
@Composable
fun AdminOwnersTab(
    owners: List<User>,
    allProperties: List<PropertyWithDetails>,
    onApprove: (Long) -> Unit,
    onReject: (Long) -> Unit,
    onToggleSuspension: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onViewProperties: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = owners.filter {
        searchQuery.isBlank() ||
        it.fullName.contains(searchQuery, ignoreCase = true) ||
        it.email.contains(searchQuery, ignoreCase = true)
    }

    LazyColumn(
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = modifier.fillMaxSize().testTag("admin_owners_tab")
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Rechercher un propriétaire par nom, email...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(IconSize.md)) },
                singleLine = true,
                colors = madaOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(CornerRadius.md)
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.SupervisorAccount,
                    title = "Aucun propriétaire trouvé",
                    description = "Aucun propriétaire ne correspond à votre recherche.",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            items(filtered, key = { it.id }) { owner ->
                val ownerProps = allProperties.filter { it.property.ownerId == owner.id }
                Card(
                    shape = RoundedCornerShape(CornerRadius.lg),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(Spacing.md)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarWithBadge(photoUrl = owner.photoUrl, fullName = owner.fullName, size = 42.dp, isVerified = owner.emailVerified)
                            Spacer(modifier = Modifier.width(Spacing.sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(owner.fullName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(owner.email, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${owner.phone.ifBlank { "Tél non renseigné" }} • ${ownerProps.size} annonce(s)", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }

                            StatusPill(
                                text = owner.accountStatus.label,
                                backgroundColor = when (owner.accountStatus) {
                                    AccountStatus.ACTIVE -> DesignColors.Success
                                    AccountStatus.PENDING_APPROVAL -> DesignColors.Warning
                                    AccountStatus.REJECTED -> DesignColors.Error
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(Spacing.sm))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (owner.accountStatus == AccountStatus.PENDING_APPROVAL) {
                                Button(
                                    onClick = { onApprove(owner.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                    shape = RoundedCornerShape(CornerRadius.sm),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                    contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                                ) {
                                    Text("Approuver", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(modifier = Modifier.width(Spacing.xs))
                                OutlinedButton(
                                    onClick = { onReject(owner.id) },
                                    shape = RoundedCornerShape(CornerRadius.sm),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                    contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                                ) {
                                    Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                                Spacer(modifier = Modifier.width(Spacing.xs))
                            }

                            OutlinedButton(
                                onClick = { onToggleSuspension(owner.id) },
                                shape = RoundedCornerShape(CornerRadius.sm),
                                modifier = Modifier.heightIn(min = 36.dp),
                                contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                            ) {
                                Text(if (owner.isSuspended) "Rétablir" else "Suspendre", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            IconButton(onClick = { onDelete(owner.id) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = DesignColors.Error, modifier = Modifier.size(IconSize.md))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Section Gestion des Agents Immobiliers
 */
@Composable
fun AdminAgentsTab(
    agents: List<User>,
    allProperties: List<PropertyWithDetails>,
    onApprove: (Long) -> Unit,
    onReject: (Long) -> Unit,
    onToggleSuspension: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = agents.filter {
        searchQuery.isBlank() ||
        it.fullName.contains(searchQuery, ignoreCase = true) ||
        it.email.contains(searchQuery, ignoreCase = true)
    }

    LazyColumn(
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = modifier.fillMaxSize().testTag("admin_agents_tab")
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Rechercher un agent immobilier...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(IconSize.md)) },
                singleLine = true,
                colors = madaOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(CornerRadius.md)
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.SupportAgent,
                    title = "Aucun agent immobilier",
                    description = "Aucun agent ne correspond à vos filtres.",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            items(filtered, key = { it.id }) { agent ->
                val managedProps = allProperties.filter { it.property.managedByAgentId == agent.id }
                Card(
                    shape = RoundedCornerShape(CornerRadius.lg),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(Spacing.md)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarWithBadge(photoUrl = agent.photoUrl, fullName = agent.fullName, size = 42.dp, isVerified = agent.emailVerified)
                            Spacer(modifier = Modifier.width(Spacing.sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(agent.fullName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(agent.email, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${managedProps.size} mandat(s) attribué(s) • Tél : ${agent.phone.ifBlank { "N/A" }}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }

                            StatusPill(
                                text = agent.accountStatus.label,
                                backgroundColor = when (agent.accountStatus) {
                                    AccountStatus.ACTIVE -> DesignColors.Success
                                    AccountStatus.PENDING_APPROVAL -> DesignColors.Warning
                                    AccountStatus.REJECTED -> DesignColors.Error
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(Spacing.sm))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (agent.accountStatus == AccountStatus.PENDING_APPROVAL) {
                                Button(
                                    onClick = { onApprove(agent.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                    shape = RoundedCornerShape(CornerRadius.sm),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                    contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                                ) {
                                    Text("Approuver", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(modifier = Modifier.width(Spacing.xs))
                                OutlinedButton(
                                    onClick = { onReject(agent.id) },
                                    shape = RoundedCornerShape(CornerRadius.sm),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                    contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                                ) {
                                    Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                                Spacer(modifier = Modifier.width(Spacing.xs))
                            }

                            OutlinedButton(
                                onClick = { onToggleSuspension(agent.id) },
                                shape = RoundedCornerShape(CornerRadius.sm),
                                modifier = Modifier.heightIn(min = 36.dp),
                                contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                            ) {
                                Text(if (agent.isSuspended) "Rétablir" else "Suspendre", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            IconButton(onClick = { onDelete(agent.id) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = DesignColors.Error, modifier = Modifier.size(IconSize.md))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Section Gestion des Demandes d'Achat et de Location (CRUD & Supervision ADMIN)
 */
@Composable
fun AdminInquiriesTab(
    inquiries: List<PropertyInquiryWithDetails>,
    onUpdateStatus: (Long, InquiryStatus, String?) -> Unit,
    onDeleteInquiry: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var filterType by remember { mutableStateOf<InquiryType?>(null) }
    var filterStatus by remember { mutableStateOf<InquiryStatus?>(null) }
    var inquiryToRefuse by remember { mutableStateOf<PropertyInquiryWithDetails?>(null) }
    var refuseReasonText by remember { mutableStateOf("") }

    val filtered = inquiries.filter {
        (filterType == null || it.inquiry.inquiryType == filterType) &&
        (filterStatus == null || it.inquiry.status == filterStatus)
    }

    LazyColumn(
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = modifier.fillMaxSize().testTag("admin_inquiries_tab")
    ) {
        // Filter Chips Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                FilterChip(
                    selected = filterType == null && filterStatus == null,
                    onClick = { filterType = null; filterStatus = null },
                    shape = RoundedCornerShape(CornerRadius.pill),
                    border = madaChipBorder(filterType == null && filterStatus == null),
                    label = { Text("Toutes (${inquiries.size})", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                )
                FilterChip(
                    selected = filterType == InquiryType.RENTAL,
                    onClick = { filterType = if (filterType == InquiryType.RENTAL) null else InquiryType.RENTAL },
                    shape = RoundedCornerShape(CornerRadius.pill),
                    border = madaChipBorder(filterType == InquiryType.RENTAL),
                    label = { Text("Locations (${inquiries.count { it.inquiry.inquiryType == InquiryType.RENTAL }})", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                )
                FilterChip(
                    selected = filterType == InquiryType.PURCHASE,
                    onClick = { filterType = if (filterType == InquiryType.PURCHASE) null else InquiryType.PURCHASE },
                    shape = RoundedCornerShape(CornerRadius.pill),
                    border = madaChipBorder(filterType == InquiryType.PURCHASE),
                    label = { Text("Achats (${inquiries.count { it.inquiry.inquiryType == InquiryType.PURCHASE }})", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                )
                FilterChip(
                    selected = filterStatus == InquiryStatus.PENDING,
                    onClick = { filterStatus = if (filterStatus == InquiryStatus.PENDING) null else InquiryStatus.PENDING },
                    shape = RoundedCornerShape(CornerRadius.pill),
                    border = madaChipBorder(filterStatus == InquiryStatus.PENDING),
                    label = { Text("En attente (${inquiries.count { it.inquiry.status == InquiryStatus.PENDING }})", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.QuestionAnswer,
                    title = "Aucune demande",
                    description = "Aucun dossier ne correspond à ces critères.",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            items(filtered, key = { it.inquiry.id }) { item ->
                val inq = item.inquiry
                val prop = item.property
                Card(
                    shape = RoundedCornerShape(CornerRadius.lg),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(Spacing.md)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Demande ${inq.inquiryType.label} • ${inq.applicantName}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "Bien : ${prop.title} (${prop.city})",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Email : ${inq.applicantEmail} • Tél : ${inq.applicantPhone}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = inq.status.label,
                                backgroundColor = when (inq.status) {
                                    InquiryStatus.ACCEPTED -> DesignColors.Success
                                    InquiryStatus.PENDING -> DesignColors.Warning
                                    InquiryStatus.REJECTED -> DesignColors.Error
                                    InquiryStatus.ARCHIVED -> Color(0xFF6B7280)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(Spacing.xs))

                        Surface(
                            shape = RoundedCornerShape(CornerRadius.sm),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(Spacing.sm)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                                    if (inq.monthlyIncome != null) {
                                        Text("Revenus : ${inq.formattedMonthlyIncome}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (inq.proposedPrice != null) {
                                        Text("Offre : ${inq.formattedProposedPrice}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                    }
                                    if (inq.guarantorAvailable) {
                                        Text("• Garant présent", fontSize = 11.sp, color = DesignColors.Success, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (inq.message.isNotBlank()) {
                                    Text("« ${inq.message} »", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(Spacing.sm))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (inq.status == InquiryStatus.PENDING) {
                                Button(
                                    onClick = { onUpdateStatus(inq.id, InquiryStatus.ACCEPTED, null) },
                                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                    shape = RoundedCornerShape(CornerRadius.sm),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                    contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                                ) {
                                    Text("Accepter", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(modifier = Modifier.width(Spacing.xs))
                                OutlinedButton(
                                    onClick = {
                                        inquiryToRefuse = item
                                        refuseReasonText = ""
                                    },
                                    shape = RoundedCornerShape(CornerRadius.sm),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                                    modifier = Modifier.heightIn(min = 36.dp),
                                    contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                                ) {
                                    Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                                Spacer(modifier = Modifier.width(Spacing.xs))
                            }
                            IconButton(onClick = { onDeleteInquiry(inq.id) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = DesignColors.Error, modifier = Modifier.size(IconSize.md))
                            }
                        }
                    }
                }
            }
        }
    }

    if (inquiryToRefuse != null) {
        AlertDialog(
            onDismissRequest = { inquiryToRefuse = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text("Refuser la demande administrativement", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Indiquer le motif pour ${inquiryToRefuse?.inquiry?.applicantName} :", fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(Spacing.xs))
                    OutlinedTextField(
                        value = refuseReasonText,
                        onValueChange = { refuseReasonText = it },
                        label = { Text("Motif de refus") },
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        inquiryToRefuse?.let { onUpdateStatus(it.inquiry.id, InquiryStatus.REJECTED, refuseReasonText) }
                        inquiryToRefuse = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error)
                ) {
                    Text("Confirmer le refus", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { inquiryToRefuse = null }) { Text("Annuler") }
            }
        )
    }
}

/**
 * Section Autorisations Professionnelles (File d'attente prioritaire ADMIN)
 */
@Composable
fun AdminProAuthorizationsTab(
    pendingUsers: List<User>,
    onApprove: (Long) -> Unit,
    onReject: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = modifier.fillMaxSize().testTag("admin_pro_authorizations_tab")
    ) {
        item {
            Card(
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = CardDefaults.cardColors(containerColor = DesignColors.Warning.copy(alpha = 0.12f)),
                border = BorderStroke(BorderWidth.hairline, DesignColors.Warning.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.HourglassTop, contentDescription = null, tint = DesignColors.Warning, modifier = Modifier.size(IconSize.xl))
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Column {
                        Text("Vérification des Comptes Professionnels", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Les propriétaires et agents requièrent votre validation avant de pouvoir publier.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (pendingUsers.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.CheckCircle,
                    title = "File d'attente vide",
                    description = "Aucun compte professionnel n'est en attente de validation.",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            items(pendingUsers, key = { it.id }) { user ->
                Card(
                    shape = RoundedCornerShape(CornerRadius.lg),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(Spacing.md)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarWithBadge(photoUrl = user.photoUrl, fullName = user.fullName, size = 42.dp, isVerified = user.emailVerified)
                            Spacer(modifier = Modifier.width(Spacing.sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.fullName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("${user.role.name} • ${user.email}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Tél : ${user.phone.ifBlank { "Non renseigné" }}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        Spacer(modifier = Modifier.height(Spacing.sm))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { onApprove(user.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                shape = RoundedCornerShape(CornerRadius.sm),
                                modifier = Modifier.heightIn(min = 36.dp),
                                contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                Spacer(modifier = Modifier.width(Spacing.xs))
                                Text("Autoriser le compte", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }

                            Spacer(modifier = Modifier.width(Spacing.xs))

                            OutlinedButton(
                                onClick = { onReject(user.id) },
                                shape = RoundedCornerShape(CornerRadius.sm),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                                modifier = Modifier.heightIn(min = 36.dp),
                                contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                            ) {
                                Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Section Paramètres Administratifs & État Système
 */
@Composable
fun AdminSettingsTab(
    adminStats: AdminStats,
    allProperties: List<PropertyWithDetails>,
    allUsers: List<User>,
    modifier: Modifier = Modifier
) {
    var moderationRequired by remember { mutableStateOf(true) }
    var emailAlerts by remember { mutableStateOf(true) }

    LazyColumn(
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        modifier = modifier.fillMaxSize().testTag("admin_settings_tab")
    ) {
        item {
            Card(
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(Spacing.md)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = DesignColors.Primary)
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text("Intégrité de la Base de Données Room (SQLite)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.height(Spacing.xs))
                    Text("• Base active : MadaImmo Room SQLite (v4)", fontSize = 11.sp)
                    Text("• Nombre total d'enregistrements utilisateurs : ${allUsers.size}", fontSize = 11.sp)
                    Text("• Nombre total d'annonces immobilières : ${allProperties.size}", fontSize = 11.sp)
                    Text("• Demandes & interactions enregistrées : ${adminStats.visitRequestsCount + adminStats.rentalAndPurchaseRequestsCount}", fontSize = 11.sp)
                    Text("• Statut de réactivité : Flux réactifs Flow / StateFlow synchronisés", fontSize = 11.sp, color = DesignColors.Success, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(Spacing.md)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = DesignColors.Primary)
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text("Politiques de Sécurité & Modération", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.height(Spacing.sm))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Validation préalable des annonces", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Exiger l'approbation ADMIN avant publication sur l'accueil", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = moderationRequired, onCheckedChange = { moderationRequired = it })
                    }

                    Spacer(modifier = Modifier.height(Spacing.xs))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Alertes de signalement immédiates", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Recevoir une notification push lors d'un signalement", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = emailAlerts, onCheckedChange = { emailAlerts = it })
                    }
                }
            }
        }
    }
}

/**
 * Dialogue Modal Création d'Utilisateur par ADMIN
 */
@Composable
fun CreateUserDialog(
    onDismiss: () -> Unit,
    onConfirm: (firstName: String, lastName: String, email: String, phone: String, role: UserRole) -> Unit
) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(UserRole.USER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = { Text("Ajouter un utilisateur", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = { Text("Prénom") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = { Text("Nom") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email professionnel") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Téléphone") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(Spacing.xs))
                Text("Rôle attribué :", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    UserRole.entries.forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(selectedRole == role),
                            label = { Text(role.name, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (firstName.isNotBlank() && lastName.isNotBlank() && email.isNotBlank()) {
                        onConfirm(firstName, lastName, email, phone, selectedRole)
                    }
                },
                shape = RoundedCornerShape(CornerRadius.md),
                enabled = firstName.isNotBlank() && lastName.isNotBlank() && email.isNotBlank()
            ) {
                Text("Créer l'utilisateur", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
