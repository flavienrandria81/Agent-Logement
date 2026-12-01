package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PublishedWithChanges
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.AccountStatus
import com.example.data.model.CommissionRecord
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PaymentTransactionStatus
import com.example.data.model.Property
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.PropertyWithDetails
import com.example.data.model.RentScheduleStatus
import com.example.data.model.ReportStatus
import com.example.data.model.ReportWithDetails
import com.example.data.model.SecurityAuditLog
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.VisitRequestWithDetails
import com.example.data.model.VisitStatus
import com.example.ui.components.AdminAnalyticsDashboard
import com.example.ui.components.AdminGeographyTab
import com.example.ui.components.AdminLegalDossiersTab
import com.example.ui.components.ArchivesSection
import com.example.ui.components.AvatarWithBadge
import com.example.ui.components.CommissionCard
import com.example.ui.components.CommissionConfigBanner
import com.example.ui.components.CommissionSummaryBanner
import com.example.ui.components.ConfirmPaymentDialog
import com.example.ui.components.ContractCard
import com.example.ui.components.ContractDetailDialog
import com.example.ui.components.EditCommissionConfigDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FinalizeTransactionDialog
import com.example.ui.components.FinancialAuditCard
import com.example.ui.components.IdentitySecureDocumentViewerDialog
import com.example.ui.components.ManualArchiveDialog
import com.example.ui.components.MarkCommissionPaidDialog
import com.example.ui.components.PaymentReceiptDialog
import com.example.ui.components.PaymentsSummaryBanner
import com.example.ui.components.PropertyHistoryDialog
import com.example.ui.components.ReactivatePropertyDialog
import com.example.ui.components.RentScheduleCard
import com.example.ui.components.RentScheduleStatusChips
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
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel

@Composable
fun AdminScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val adminStats by viewModel.adminStats.collectAsStateWithLifecycle()
    val pendingProperties by viewModel.pendingProperties.collectAsStateWithLifecycle()
    val allProperties by viewModel.allProperties.collectAsStateWithLifecycle()
    val allReports by viewModel.allReports.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val pendingApprovalUsers by viewModel.pendingApprovalUsers.collectAsStateWithLifecycle()
    val visitRequests by viewModel.visitRequests.collectAsStateWithLifecycle()
    val allVisits by viewModel.allVisits.collectAsStateWithLifecycle()
    val allInquiries by viewModel.allInquiries.collectAsStateWithLifecycle()
    val securityAuditLogs by viewModel.securityAuditLogs.collectAsStateWithLifecycle()
    val archivedProperties by viewModel.archivedProperties.collectAsStateWithLifecycle()
    val allIdentityDocuments by viewModel.allIdentityDocuments.collectAsStateWithLifecycle()
    val identityReviewLogs by viewModel.identityReviewLogs.collectAsStateWithLifecycle()
    val openedPrivateIdentityDoc by viewModel.openedPrivateIdentityDoc.collectAsStateWithLifecycle()
    val contracts by viewModel.contracts.collectAsStateWithLifecycle()
    val rentSchedules by viewModel.rentSchedules.collectAsStateWithLifecycle()
    val paymentTransactions by viewModel.paymentTransactions.collectAsStateWithLifecycle()
    val paymentReceipts by viewModel.paymentReceipts.collectAsStateWithLifecycle()
    val financialAuditLogs by viewModel.financialAuditLogs.collectAsStateWithLifecycle()
    val commissionConfig by viewModel.commissionConfig.collectAsStateWithLifecycle()
    val commissions by viewModel.commissions.collectAsStateWithLifecycle()

    var selectedAdminTab by remember { mutableIntStateOf(0) }
    var propertyToDelete by remember { mutableStateOf<Property?>(null) }
    var propertyToReject by remember { mutableStateOf<Property?>(null) }
    var propertyToReview by remember { mutableStateOf<PropertyWithDetails?>(null) }
    var userToDelete by remember { mutableStateOf<User?>(null) }
    var userToReview by remember { mutableStateOf<User?>(null) }
    var propertyToMarkSold by remember { mutableStateOf<Property?>(null) }
    var propertyToMarkRented by remember { mutableStateOf<Property?>(null) }
    var propertyToArchiveManually by remember { mutableStateOf<Property?>(null) }
    var propertyToReactivate by remember { mutableStateOf<Property?>(null) }
    var selectedPropertyForHistory by remember { mutableStateOf<Property?>(null) }
    var selectedContractForDetail by remember { mutableStateOf<PropertyContract?>(null) }
    var scheduleFilter by remember { mutableStateOf<RentScheduleStatus?>(null) }
    var txToConfirm by remember { mutableStateOf<Pair<PaymentTransaction, String>?>(null) }
    var receiptToView by remember { mutableStateOf<PaymentReceipt?>(null) }
    var showEditCommissionConfig by remember { mutableStateOf(false) }
    var commissionToMarkPaid by remember { mutableStateOf<CommissionRecord?>(null) }

    // Search and filters for properties tab
    var propertySearchQuery by remember { mutableStateOf("") }
    var propertyStatusFilter by remember { mutableStateOf<PropertyStatus?>(null) }
    var propertyTypeFilter by remember { mutableStateOf<PropertyType?>(null) }

    // Search and filters for users tab
    var userSearchQuery by remember { mutableStateOf("") }
    var userRoleFilter by remember { mutableStateOf<String>("TOUS") }

    // Search and filters for visits tab
    var visitsStatusFilter by remember { mutableStateOf<VisitStatus?>(null) }
    var visitsSubTab by remember { mutableIntStateOf(0) }

    // Search and filters for security logs tab
    var securityThreatFilterOnly by remember { mutableStateOf(false) }

    // Règle stricte d'accès : Seul le rôle ADMIN authentifié peut accéder à cet écran
    if (currentUser?.role != UserRole.ADMIN) {
        // Enregistrement automatique de la tentative d'accès interdite
        LaunchedEffect(currentUser) {
            viewModel.recordUnauthorizedAccessAttempt("/admin", currentUser?.role?.name ?: "ANONYMOUS")
        }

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
                color = DesignColors.Error.copy(alpha = 0.15f),
                modifier = Modifier.size(80.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = DesignColors.Error,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(Spacing.lg))
            Text(
                text = "Accès refusé : vous n'avez pas les autorisations nécessaires.",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = DesignColors.Error,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(
                text = "L'espace d'administration et la supervision globale sont strictement réservés aux comptes avec le rôle Administrateur. Cette tentative a été consignée dans le journal d'audit de sécurité.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(Spacing.xl))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedButton(
                    onClick = { viewModel.navigateToTab(AppTab.HOME) },
                    shape = RoundedCornerShape(CornerRadius.md)
                ) {
                    Text("Retour à l'espace autorisé", fontWeight = FontWeight.SemiBold)
                }
                if (currentUser == null) {
                    Button(
                        onClick = { viewModel.requestAuth("ADMIN_LOGIN") },
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error)
                    ) {
                        Text("Connexion Admin", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // En-tête fixe du Dashboard Administrateur
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = Elevation.none,
            border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(CornerRadius.pill),
                            color = DesignColors.PrimaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Security,
                                    contentDescription = null,
                                    tint = DesignColors.Primary,
                                    modifier = Modifier.size(IconSize.xs)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "ESPACE ADMIN",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DesignColors.Primary
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Supervision & Pilotage",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { viewModel.navigateToTab(AppTab.PUBLISH) },
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.xs),
                        modifier = Modifier.testTag("admin_create_property_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text("Créer annonce", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.width(Spacing.xs))

                    IconButton(
                        onClick = { viewModel.logout() },
                        modifier = Modifier.size(ButtonHeight.compact).testTag("admin_logout_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Déconnexion",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(IconSize.md)
                        )
                    }
                }
            }
        }

        // Barre d'onglets de gestion scrollable
        ScrollableTabRow(
            selectedTabIndex = selectedAdminTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = Spacing.sm,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedAdminTab]),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        ) {
            Tab(
                selected = selectedAdminTab == 0,
                onClick = { selectedAdminTab = 0 },
                text = {
                    Text(
                        text = "Tableau de bord",
                        fontWeight = if (selectedAdminTab == 0) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            )
            Tab(
                selected = selectedAdminTab == 1,
                onClick = { selectedAdminTab = 1 },
                text = {
                    Text(
                        text = "Gestion des annonces (${allProperties.size})",
                        fontWeight = if (selectedAdminTab == 1) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            )
            Tab(
                selected = selectedAdminTab == 2,
                onClick = { selectedAdminTab = 2 },
                text = {
                    Text(
                        text = "Utilisateurs (${allUsers.size})" + if (pendingApprovalUsers.isNotEmpty()) " • ${pendingApprovalUsers.size} attente" else "",
                        fontWeight = if (selectedAdminTab == 2) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            )
            Tab(
                selected = selectedAdminTab == 3,
                onClick = { selectedAdminTab = 3 },
                text = {
                    Text(
                        text = "Demandes & Visites (${visitRequests.size})",
                        fontWeight = if (selectedAdminTab == 3) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            )
            Tab(
                selected = selectedAdminTab == 4,
                onClick = { selectedAdminTab = 4 },
                text = {
                    val pendingReportsCount = allReports.count { it.report.status == ReportStatus.PENDING }
                    Text(
                        text = "Signalements ($pendingReportsCount)",
                        fontWeight = if (selectedAdminTab == 4) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            )
            Tab(
                selected = selectedAdminTab == 5,
                onClick = { selectedAdminTab = 5 },
                text = {
                    val threatCount = securityAuditLogs.count { it.isThreat || it.statusCode in listOf(401, 403) }
                    Text(
                        text = "Sécurité & Audit (${securityAuditLogs.size})" + if (threatCount > 0) " • ⚠️ $threatCount" else "",
                        fontWeight = if (selectedAdminTab == 5) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp,
                        color = if (threatCount > 0 && selectedAdminTab == 5) DesignColors.Error else Color.Unspecified
                    )
                }
            )
            val geoRegions by viewModel.geoRegions.collectAsStateWithLifecycle()
            Tab(
                selected = selectedAdminTab == 6,
                onClick = { selectedAdminTab = 6 },
                text = {
                    Text(
                        text = "Localisations Mada (${geoRegions.size})",
                        fontWeight = if (selectedAdminTab == 6) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            )
            val legalSummaries by viewModel.legalDossierSummaries.collectAsStateWithLifecycle()
            val pendingLegalCount = legalSummaries.count { it.pendingCount > 0 }
            Tab(
                selected = selectedAdminTab == 7,
                onClick = { selectedAdminTab = 7 },
                text = {
                    Text(
                        text = "Dossiers juridiques (${legalSummaries.size})" + if (pendingLegalCount > 0) " • $pendingLegalCount à vérifier" else "",
                        fontWeight = if (selectedAdminTab == 7) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            )
            Tab(
                selected = selectedAdminTab == 8,
                onClick = { selectedAdminTab = 8 },
                modifier = Modifier.testTag("admin_archives_tab"),
                text = {
                    Text(
                        text = "Archives (${archivedProperties.size})",
                        fontWeight = if (selectedAdminTab == 8) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            )
            Tab(
                selected = selectedAdminTab == 9,
                onClick = { selectedAdminTab = 9 },
                modifier = Modifier.testTag("admin_contracts_payments_tab"),
                text = {
                    val pendPay = rentSchedules.count { it.status == RentScheduleStatus.PENDING_CONFIRMATION }
                    Text(
                        text = "Contrats & Loyers (${contracts.size})" + if (pendPay > 0) " • $pendPay à valider" else "",
                        fontWeight = if (selectedAdminTab == 9) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            )
            Tab(
                selected = selectedAdminTab == 10,
                onClick = { selectedAdminTab = 10 },
                modifier = Modifier.testTag("admin_commissions_tab"),
                text = {
                    Text(
                        text = "Commissions MGA (${commissions.size})",
                        fontWeight = if (selectedAdminTab == 10) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            )
        }

        // Contenu des onglets
        when (selectedAdminTab) {
            // =========================================================================
            // TAB 0 : TABLEAU DE BORD (KPIS RÉELS & GRAPHIQUES INTERACTIFS)
            // =========================================================================
            0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                ) {
                    AdminAnalyticsDashboard(
                        adminStats = adminStats,
                        allProperties = allProperties,
                        allUsers = allUsers,
                        allVisits = allVisits,
                        allInquiries = allInquiries,
                        reports = allReports,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(Spacing.xxl))
                }
            }

            // =========================================================================
            // TAB 1 : GESTION DES ANNONCES (CRUD COMPLET AVEC RECHERCHE ET ACTIONS)
            // =========================================================================
            1 -> {
                val filteredProps = remember(allProperties, propertySearchQuery, propertyStatusFilter, propertyTypeFilter) {
                    allProperties.filter { item ->
                        val p = item.property
                        val matchesQuery = propertySearchQuery.isBlank() ||
                                p.title.contains(propertySearchQuery, ignoreCase = true) ||
                                p.city.contains(propertySearchQuery, ignoreCase = true) ||
                                (item.owner?.fullName?.contains(propertySearchQuery, ignoreCase = true) == true)
                        val matchesStatus = propertyStatusFilter == null || p.status == propertyStatusFilter
                        val matchesType = propertyTypeFilter == null || p.propertyType == propertyTypeFilter
                        matchesQuery && matchesStatus && matchesType
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    modifier = Modifier.fillMaxSize().testTag("admin_properties_management_list")
                ) {
                    // Barre de recherche
                    item {
                        OutlinedTextField(
                            value = propertySearchQuery,
                            onValueChange = { propertySearchQuery = it },
                            placeholder = { Text("Rechercher par titre, ville, propriétaire...", fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(IconSize.md)) },
                            trailingIcon = {
                                if (propertySearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { propertySearchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Effacer", modifier = Modifier.size(IconSize.sm))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(CornerRadius.lg),
                            modifier = Modifier.fillMaxWidth().testTag("admin_property_search_input"),
                            colors = madaOutlinedTextFieldColors()
                        )
                    }

                    // Filtres par statut
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                FilterChip(
                                    selected = propertyStatusFilter == null,
                                    onClick = { propertyStatusFilter = null },
                                    shape = RoundedCornerShape(CornerRadius.pill),
                                    border = madaChipBorder(selected = propertyStatusFilter == null),
                                    label = { Text("Tous statuts (${allProperties.size})", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                            PropertyStatus.entries.forEach { status ->
                                val count = allProperties.count { it.property.status == status }
                                item {
                                    FilterChip(
                                        selected = propertyStatusFilter == status,
                                        onClick = { propertyStatusFilter = if (propertyStatusFilter == status) null else status },
                                        shape = RoundedCornerShape(CornerRadius.pill),
                                        border = madaChipBorder(selected = propertyStatusFilter == status),
                                        label = { Text("${status.label} ($count)", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Filtres par type de bien
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                FilterChip(
                                    selected = propertyTypeFilter == null,
                                    onClick = { propertyTypeFilter = null },
                                    shape = RoundedCornerShape(CornerRadius.pill),
                                    border = madaChipBorder(selected = propertyTypeFilter == null),
                                    label = { Text("Tous types", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DesignColors.Secondary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                            PropertyType.entries.forEach { type ->
                                val count = allProperties.count { it.property.propertyType == type }
                                if (count > 0) {
                                    item {
                                        FilterChip(
                                            selected = propertyTypeFilter == type,
                                            onClick = { propertyTypeFilter = if (propertyTypeFilter == type) null else type },
                                            shape = RoundedCornerShape(CornerRadius.pill),
                                            border = madaChipBorder(selected = propertyTypeFilter == type),
                                            label = { Text("${type.label} ($count)", fontSize = 11.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = DesignColors.Secondary,
                                                selectedLabelColor = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredProps.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Default.HomeWork,
                                title = "Aucune annonce trouvée",
                                description = "Aucun bien ne correspond aux filtres appliqués.",
                                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xxl)
                            )
                        }
                    } else {
                        items(filteredProps, key = { it.property.id }) { item ->
                            val prop = item.property
                            Card(
                                shape = RoundedCornerShape(CornerRadius.lg),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                                elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(Spacing.md)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = item.primaryImageUrl,
                                            contentDescription = prop.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(CornerRadius.sm))
                                        )
                                        Spacer(modifier = Modifier.width(Spacing.md))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = prop.title,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = "${prop.city} (${prop.district}) • ${prop.formattedPrice}",
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = "${prop.propertyType.label} • ${prop.transactionType.label} • Par : ${item.owner?.fullName ?: "Inconnu"}",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        StatusPill(
                                            text = prop.status.label,
                                            backgroundColor = when (prop.status) {
                                                PropertyStatus.PUBLISHED -> DesignColors.SecondaryContainer
                                                PropertyStatus.PENDING -> DesignColors.WarningContainer
                                                PropertyStatus.REJECTED -> DesignColors.ErrorContainer
                                                else -> MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        )
                                    }

                                    // Affichage du motif de refus si l'annonce est actuellement rejetée
                                    if (prop.status == PropertyStatus.REJECTED && !prop.rejectionReason.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        Surface(
                                            shape = RoundedCornerShape(CornerRadius.md),
                                            color = DesignColors.ErrorContainer.copy(alpha = 0.5f),
                                            border = BorderStroke(BorderWidth.hairline, DesignColors.Error.copy(alpha = 0.3f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.Info, contentDescription = null, tint = DesignColors.Error, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(Spacing.xs))
                                                Text(
                                                    text = "Motif de refus : ${prop.rejectionReason}",
                                                    fontSize = 11.sp,
                                                    color = DesignColors.Error,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(Spacing.sm))

                                    // Ligne d'actions de modération et CRUD pour l'Admin
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // 1. Examiner (Modal complet avec galerie, propriétaire/agent, prix, description et localisation)
                                        OutlinedButton(
                                            onClick = { propertyToReview = item },
                                            shape = RoundedCornerShape(CornerRadius.md),
                                            modifier = Modifier.weight(1.1f).height(ButtonHeight.compact).testTag("admin_review_prop_${prop.id}"),
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                                        ) {
                                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(if (prop.status == PropertyStatus.PENDING) "Examiner" else "Détails", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }

                                        // 2. Bouton APPROUVER
                                        if (prop.status != PropertyStatus.PUBLISHED && !prop.isArchivedLifecycle) {
                                            Button(
                                                onClick = { viewModel.updatePropertyStatus(prop.id, PropertyStatus.PUBLISHED) },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                modifier = Modifier.weight(1.1f).height(ButtonHeight.compact).testTag("admin_approve_prop_${prop.id}"),
                                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text("Approuver", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }

                                        // 3. Bouton REFUSER (Ouvre dialogue avec champ obligatoire d'explication)
                                        if (prop.status != PropertyStatus.REJECTED && !prop.isArchivedLifecycle) {
                                            OutlinedButton(
                                                onClick = { propertyToReject = prop },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                modifier = Modifier.weight(1.1f).height(ButtonHeight.compact).testTag("admin_reject_prop_${prop.id}"),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                                                border = BorderStroke(BorderWidth.hairline, DesignColors.Error.copy(alpha = 0.5f)),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }

                                        // 4. Modifier
                                        IconButton(
                                            onClick = { viewModel.startEditingProperty(prop) },
                                            modifier = Modifier.size(ButtonHeight.compact).testTag("admin_edit_prop_${prop.id}")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(IconSize.sm))
                                        }

                                        // 5. Supprimer (avec dialogue de confirmation)
                                        IconButton(
                                            onClick = { propertyToDelete = prop },
                                            modifier = Modifier.size(ButtonHeight.compact).testTag("admin_delete_prop_${prop.id}")
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = DesignColors.Error, modifier = Modifier.size(IconSize.sm))
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(Spacing.xs))

                                    // Ligne d'actions cycle de vie (Vendu, Loué, Archiver, Réactiver, Historique)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (!prop.isArchivedLifecycle) {
                                            OutlinedButton(
                                                onClick = { propertyToMarkSold = prop },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                modifier = Modifier.weight(1f).heightIn(min = ButtonHeight.standard).testTag("admin_mark_sold_${prop.id}"),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Sold),
                                                border = BorderStroke(BorderWidth.hairline, DesignColors.Sold.copy(alpha = 0.45f)),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Text("Vendu", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = { propertyToMarkRented = prop },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                modifier = Modifier.weight(1f).heightIn(min = ButtonHeight.standard).testTag("admin_mark_rented_${prop.id}"),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Rented),
                                                border = BorderStroke(BorderWidth.hairline, DesignColors.Rented.copy(alpha = 0.45f)),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Text("Loué", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = { propertyToArchiveManually = prop },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                modifier = Modifier.weight(1f).heightIn(min = ButtonHeight.standard).testTag("admin_archive_prop_${prop.id}"),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF475569)),
                                                border = BorderStroke(BorderWidth.hairline, Color(0xFF475569).copy(alpha = 0.45f)),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("Archiver", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            }
                                        } else if (prop.status == PropertyStatus.SOLD) {
                                            Surface(
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                color = DesignColors.ErrorContainer.copy(alpha = 0.5f),
                                                modifier = Modifier.weight(1.4f).heightIn(min = ButtonHeight.standard)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(Icons.Default.Lock, contentDescription = null, tint = DesignColors.Error, modifier = Modifier.size(IconSize.xs))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Vendu • Archivé", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = DesignColors.Error)
                                                }
                                            }
                                        } else {
                                            Button(
                                                onClick = { propertyToReactivate = prop },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                modifier = Modifier.weight(1.3f).heightIn(min = ButtonHeight.standard).testTag("admin_reactivate_${prop.id}"),
                                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.PublishedWithChanges, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Réactiver", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }

                                        IconButton(
                                            onClick = { selectedPropertyForHistory = prop },
                                            modifier = Modifier.size(ButtonHeight.standard).testTag("admin_history_prop_${prop.id}")
                                        ) {
                                            Icon(Icons.Default.History, contentDescription = "Historique de l'annonce", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(IconSize.md))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 2 : GESTION DES UTILISATEURS (AUTORISATION, SUSPENSION, SUPPRESSION)
            // =========================================================================
            2 -> {
                val filteredUsers = remember(allUsers, userSearchQuery, userRoleFilter) {
                    allUsers.filter { u ->
                        val matchesQuery = userSearchQuery.isBlank() ||
                                u.fullName.contains(userSearchQuery, ignoreCase = true) ||
                                u.email.contains(userSearchQuery, ignoreCase = true) ||
                                u.phone.contains(userSearchQuery, ignoreCase = true)
                        val matchesRole = when (userRoleFilter) {
                            "PENDING" -> u.accountStatus == AccountStatus.PENDING_APPROVAL
                            "OWNER" -> u.role == UserRole.OWNER
                            "AGENT" -> u.role == UserRole.AGENT
                            "USER" -> u.role == UserRole.USER
                            "ADMIN" -> u.role == UserRole.ADMIN
                            else -> true
                        }
                        matchesQuery && matchesRole
                    }.sortedWith(
                        compareByDescending<User> { it.accountStatus == AccountStatus.PENDING_APPROVAL }
                            .thenBy { it.id }
                    )
                }

                LazyColumn(
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    modifier = Modifier.fillMaxSize().testTag("admin_users_list")
                ) {
                    // Champ de recherche utilisateurs
                    item {
                        OutlinedTextField(
                            value = userSearchQuery,
                            onValueChange = { userSearchQuery = it },
                            placeholder = { Text("Rechercher par nom, email, téléphone...", fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(IconSize.md)) },
                            trailingIcon = {
                                if (userSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { userSearchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Effacer", modifier = Modifier.size(IconSize.sm))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(CornerRadius.lg),
                            modifier = Modifier.fillMaxWidth().testTag("admin_user_search_input"),
                            colors = madaOutlinedTextFieldColors()
                        )
                    }

                    // Filtres par rôle
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val roleOptions = listOf(
                                "TOUS" to "Tous (${allUsers.size})",
                                "PENDING" to "En attente (${pendingApprovalUsers.size})",
                                "OWNER" to "Propriétaires (${allUsers.count { it.role == UserRole.OWNER }})",
                                "AGENT" to "Agents (${allUsers.count { it.role == UserRole.AGENT }})",
                                "USER" to "Chercheurs (${allUsers.count { it.role == UserRole.USER }})"
                            )

                            roleOptions.forEach { (key, label) ->
                                item {
                                    FilterChip(
                                        selected = userRoleFilter == key,
                                        onClick = { userRoleFilter = key },
                                        shape = RoundedCornerShape(CornerRadius.pill),
                                        border = madaChipBorder(selected = userRoleFilter == key),
                                        label = { Text(label, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = if (key == "PENDING") DesignColors.Warning else MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (filteredUsers.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Default.Person,
                                title = "Aucun utilisateur trouvé",
                                description = "Aucun compte ne correspond à vos critères de recherche.",
                                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xxl)
                            )
                        }
                    } else {
                        items(filteredUsers, key = { it.id }) { user ->
                            UserManagementCard(
                                user = user,
                                isCurrentAdmin = user.id == currentUser?.id,
                                onApprove = { viewModel.approveUser(user.id) },
                                onReject = { viewModel.rejectUser(user.id) },
                                onToggleSuspension = { viewModel.toggleUserSuspension(user.id) },
                                onChangeRole = { newRole -> viewModel.updateUserRole(user.id, newRole) },
                                onReviewDocuments = { userToReview = user },
                                onDelete = { userToDelete = user }
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 3 : GESTION DES DEMANDES ET DES VISITES
            // =========================================================================
            3 -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(Spacing.md)
                ) {
                    // Sous-onglets : Visites / Candidatures
                    TabRow(
                        selectedTabIndex = visitsSubTab,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clip(RoundedCornerShape(CornerRadius.md))
                    ) {
                        Tab(
                            selected = visitsSubTab == 0,
                            onClick = { visitsSubTab = 0 },
                            text = { Text("Demandes de Visite (${visitRequests.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                        Tab(
                            selected = visitsSubTab == 1,
                            onClick = { visitsSubTab = 1 },
                            text = { Text("Candidatures Location / Achat (${adminStats.rentalAndPurchaseRequestsCount})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing.sm))

                    if (visitsSubTab == 0) {
                        // Filtres par statut de visite
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                            modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.sm)
                        ) {
                            item {
                                FilterChip(
                                    selected = visitsStatusFilter == null,
                                    onClick = { visitsStatusFilter = null },
                                    shape = RoundedCornerShape(CornerRadius.pill),
                                    border = madaChipBorder(selected = visitsStatusFilter == null),
                                    label = { Text("Toutes (${visitRequests.size})", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = Color.White)
                                )
                            }
                            VisitStatus.entries.forEach { status ->
                                val count = visitRequests.count { it.request.status == status }
                                item {
                                    FilterChip(
                                        selected = visitsStatusFilter == status,
                                        onClick = { visitsStatusFilter = if (visitsStatusFilter == status) null else status },
                                        shape = RoundedCornerShape(CornerRadius.pill),
                                        border = madaChipBorder(selected = visitsStatusFilter == status),
                                        label = { Text("${status.label} ($count)", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = Color.White)
                                    )
                                }
                            }
                        }

                        val filteredVisits = remember(visitRequests, visitsStatusFilter) {
                            visitRequests.filter { visitsStatusFilter == null || it.request.status == visitsStatusFilter }
                        }

                        if (filteredVisits.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Default.CalendarMonth,
                                title = "Aucune visite",
                                description = "Aucune demande de visite ne correspond au filtre sélectionné.",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                                modifier = Modifier.fillMaxSize().testTag("admin_visits_list")
                            ) {
                                items(filteredVisits, key = { it.request.id }) { item ->
                                    val req = item.request
                                    val prop = item.property
                                    Card(
                                        shape = RoundedCornerShape(CornerRadius.lg),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                                        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(Spacing.md)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                AsyncImage(
                                                    model = item.propertyImageUrl,
                                                    contentDescription = prop.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(50.dp).clip(RoundedCornerShape(CornerRadius.sm))
                                                )
                                                Spacer(modifier = Modifier.width(Spacing.sm))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(text = prop.title, fontWeight = FontWeight.Bold, maxLines = 1, fontSize = 13.sp)
                                                    Text(text = "${prop.city} • Demandeur : ${item.requester.fullName}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text(text = "Tél : ${item.requester.phone}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                                }
                                                StatusPill(
                                                    text = req.status.label,
                                                    backgroundColor = when (req.status) {
                                                        VisitStatus.ACCEPTED -> DesignColors.SecondaryContainer
                                                        VisitStatus.PENDING -> DesignColors.WarningContainer
                                                        VisitStatus.REJECTED -> DesignColors.ErrorContainer
                                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                                    }
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(Spacing.xs))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Créneau : ${req.requestedDate} à ${req.requestedTime}",
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.sp
                                                )
                                                if (req.message.isNotBlank()) {
                                                    Text(
                                                        text = "« ${req.message.take(30)} »",
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(Spacing.xs))
                                            // Actions Administrateur sur la visite
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { viewModel.openPropertyDetail(prop.id) },
                                                    shape = RoundedCornerShape(CornerRadius.md),
                                                    modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                                    contentPadding = PaddingValues(0.dp)
                                                ) {
                                                    Text("Voir bien", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                                if (req.status == VisitStatus.PENDING) {
                                                    Button(
                                                        onClick = { viewModel.updateVisitStatus(req.id, VisitStatus.ACCEPTED) },
                                                        shape = RoundedCornerShape(CornerRadius.md),
                                                        modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                                        colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                                        contentPadding = PaddingValues(0.dp)
                                                    ) {
                                                        Text("Confirmer", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                    OutlinedButton(
                                                        onClick = { viewModel.updateVisitStatus(req.id, VisitStatus.REJECTED) },
                                                        shape = RoundedCornerShape(CornerRadius.md),
                                                        modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                                                        contentPadding = PaddingValues(0.dp)
                                                    ) {
                                                        Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                    }
                                                } else {
                                                    OutlinedButton(
                                                        onClick = { viewModel.updateVisitStatus(req.id, VisitStatus.CANCELLED) },
                                                        shape = RoundedCornerShape(CornerRadius.md),
                                                        modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                                                        contentPadding = PaddingValues(0.dp)
                                                    ) {
                                                        Text("Annuler", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Section Candidatures Location & Achat
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                            modifier = Modifier.fillMaxSize().testTag("admin_applications_list")
                        ) {
                            items(allProperties.filter { it.property.status == PropertyStatus.PUBLISHED }.take(10), key = { it.property.id }) { item ->
                                val prop = item.property
                                Card(
                                    shape = RoundedCornerShape(CornerRadius.lg),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(Spacing.md)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = prop.title,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                modifier = Modifier.weight(1f)
                                            )
                                            StatusPill(
                                                text = if (prop.transactionType == com.example.data.model.TransactionType.RENT) "LOCATION" else "ACHAT",
                                                backgroundColor = if (prop.transactionType == com.example.data.model.TransactionType.RENT) DesignColors.PrimaryContainer else DesignColors.SecondaryContainer
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(Spacing.xxs))
                                        Text(
                                            text = "Prix demandé : ${prop.formattedPrice} • Propriétaire : ${item.owner?.fullName ?: "Bailleur"}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        Surface(
                                            shape = RoundedCornerShape(CornerRadius.xs),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "Dossiers de candidatures et offres d'achat transmises aux bailleurs pour cette annonce.",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 4 : SIGNALEMENTS
            // =========================================================================
            4 -> {
                if (allReports.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Default.Check,
                        title = "Aucun signalement",
                        description = "Tous les signalements ont été traités par l'administration.",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                        modifier = Modifier.fillMaxSize().testTag("admin_reports_list")
                    ) {
                        items(allReports, key = { it.report.id }) { item ->
                            ReportCard(
                                reportWithDetails = item,
                                onResolve = { viewModel.resolveReport(item.report.id, ReportStatus.RESOLVED) },
                                onDismiss = { viewModel.resolveReport(item.report.id, ReportStatus.DISMISSED) },
                                onViewProperty = { viewModel.openPropertyDetail(item.property.id) },
                                onDeleteProperty = {
                                    viewModel.adminDeleteReportedProperty(item.report.id, item.property.id)
                                }
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 5 : SÉCURITÉ & AUDIT (JOURNAUX D'ACCÈS, TENTATIVES BLOQUÉES & POLITIQUES RBAC)
            // =========================================================================
            5 -> {
                val displayedLogs = remember(securityAuditLogs, securityThreatFilterOnly) {
                    if (securityThreatFilterOnly) {
                        securityAuditLogs.filter { it.isThreat || it.statusCode in listOf(401, 403) }
                    } else {
                        securityAuditLogs
                    }
                }

                val threatCount = remember(securityAuditLogs) {
                    securityAuditLogs.count { it.isThreat || it.statusCode in listOf(401, 403) }
                }

                LazyColumn(
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    modifier = Modifier.fillMaxSize().testTag("admin_security_logs_list")
                ) {
                    // Carte de synthèse de la politique de sécurité
                    item {
                        Card(
                            shape = RoundedCornerShape(CornerRadius.lg),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(Spacing.md)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (threatCount > 0) DesignColors.Warning.copy(alpha = 0.15f) else DesignColors.Success.copy(alpha = 0.15f),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Security,
                                                    contentDescription = null,
                                                    tint = if (threatCount > 0) DesignColors.Warning else DesignColors.Success,
                                                    modifier = Modifier.size(IconSize.md)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(Spacing.sm))
                                        Column {
                                            Text(
                                                text = "Sécurité & Contrôle d'Accès",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = "Protection Zero-Trust & Traçabilité Complète",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    StatusPill(
                                        text = if (threatCount > 0) "$threatCount Menaces" else "Système Sûr",
                                        backgroundColor = if (threatCount > 0) DesignColors.Warning.copy(alpha = 0.2f) else DesignColors.Success.copy(alpha = 0.2f),
                                        contentColor = if (threatCount > 0) DesignColors.Warning else DesignColors.Success
                                    )
                                }

                                Spacer(modifier = Modifier.height(Spacing.md))

                                // Badges des mécanismes actifs
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                                ) {
                                    SecurityFeatureBadge("HMAC-SHA256 JWT")
                                    SecurityFeatureBadge("RBAC Room SQLite")
                                    SecurityFeatureBadge("Hachage SHA-256")
                                    SecurityFeatureBadge("Anti-Escalade Rôle")
                                    SecurityFeatureBadge("Isolation des Requêtes")
                                }
                            }
                        }
                    }

                    // Filtres d'audit
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            FilterChip(
                                selected = !securityThreatFilterOnly,
                                onClick = { securityThreatFilterOnly = false },
                                label = { Text("Tous les journaux (${securityAuditLogs.size})", fontSize = 11.sp) },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(selected = !securityThreatFilterOnly)
                            )
                            FilterChip(
                                selected = securityThreatFilterOnly,
                                onClick = { securityThreatFilterOnly = true },
                                label = { Text("Menaces & Refus ($threatCount)", fontSize = 11.sp) },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(selected = securityThreatFilterOnly),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DesignColors.Error.copy(alpha = 0.15f),
                                    selectedLabelColor = DesignColors.Error
                                )
                            )
                        }
                    }

                    if (displayedLogs.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Default.Security,
                                title = "Aucun événement d'audit",
                                description = "Aucune tentative d'accès interdite ni journal à afficher avec les filtres sélectionnés.",
                                modifier = Modifier.fillMaxWidth().padding(Spacing.xxl)
                            )
                        }
                    } else {
                        items(displayedLogs, key = { it.id }) { log ->
                            SecurityLogCard(log = log)
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 6 : RÉFÉRENTIEL TERRITORIAL COMPLET DE MADAGASCAR (24 RÉGIONS / 120 DISTRICTS)
            // =========================================================================
            6 -> {
                AdminGeographyTab(viewModel = viewModel)
            }

            // =========================================================================
            // TAB 7 : VÉRIFICATION DES DOSSIERS JURIDIQUES IMMOBILIERS
            // =========================================================================
            7 -> {
                AdminLegalDossiersTab(viewModel = viewModel)
            }

            // =========================================================================
            // TAB 8 : RUBRIQUE ARCHIVES GLOBALES (VENDUS, LOUÉS, ARCHIVÉS MANUELLEMENT)
            // =========================================================================
            8 -> {
                ArchivesSection(
                    archivedProperties = archivedProperties,
                    isAdmin = true,
                    onOpenDetails = { propId -> viewModel.openPropertyDetail(propId) },
                    onOpenLegalDossier = { selectedAdminTab = 7 },
                    onOpenHistory = { prop -> selectedPropertyForHistory = prop },
                    onReactivateClick = { prop -> propertyToReactivate = prop }
                )
            }

            // =========================================================================
            // TAB 9 : CONTRATS, ÉCHÉANCES MGA & VALIDATION DES PAIEMENTS
            // =========================================================================
            9 -> {
                val filteredSchedules = rentSchedules.filter { sched ->
                    when (scheduleFilter) {
                        null -> true
                        RentScheduleStatus.DUE -> sched.status == RentScheduleStatus.DUE || sched.status == RentScheduleStatus.LATE
                        else -> sched.status == scheduleFilter
                    }
                }
                LazyColumn(
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    modifier = Modifier.fillMaxSize().testTag("admin_contracts_payments_list")
                ) {
                    item {
                        PaymentsSummaryBanner(schedules = rentSchedules)
                    }
                    item {
                        Text(
                            text = "Contrats de vente & location (${contracts.size})",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (contracts.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Default.ReceiptLong,
                                title = "Aucun contrat actif",
                                description = "Les contrats établis par les propriétaires et agents apparaîtront ici.",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        items(contracts, key = { it.id }) { contract ->
                            val prop = allProperties.find { it.property.id == contract.propertyId }?.property
                            ContractCard(
                                contract = contract,
                                propertyTitle = prop?.title ?: "Bien #${contract.propertyId}",
                                onClick = { selectedContractForDetail = contract }
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(Spacing.xs))
                        Text(
                            text = "Échéancier des loyers & règlements (${rentSchedules.size})",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(Spacing.xs))
                        RentScheduleStatusChips(
                            selectedFilter = scheduleFilter,
                            schedules = rentSchedules,
                            onSelect = { scheduleFilter = it }
                        )
                    }

                    items(filteredSchedules, key = { it.id }) { schedule ->
                        val contract = contracts.find { it.id == schedule.contractId }
                        val property = allProperties.find { it.property.id == schedule.propertyId }?.property
                        val pendingTx = paymentTransactions.firstOrNull {
                            it.scheduleId == schedule.id && it.status == PaymentTransactionStatus.PENDING_CONFIRMATION
                        }
                        val receipt = paymentReceipts.firstOrNull { it.scheduleId == schedule.id }
                        RentScheduleCard(
                            schedule = schedule,
                            contract = contract,
                            property = property,
                            pendingTransaction = pendingTx,
                            receipt = receipt,
                            canDeclarePayment = false,
                            canConfirmPayment = true,
                            onDeclarePaymentClick = {},
                            onConfirmOrRejectClick = { tx -> txToConfirm = tx to schedule.periodLabel },
                            onOpenReceiptClick = { receiptToView = it }
                        )
                    }

                    if (financialAuditLogs.isNotEmpty()) {
                        item {
                            Text(
                                text = "Journal d'audit financier (${financialAuditLogs.size})",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        items(financialAuditLogs.take(20), key = { it.id }) { log ->
                            FinancialAuditCard(log = log)
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 10 : GESTION DES COMMISSIONS MGA & BARÈME ADMIN
            // =========================================================================
            10 -> {
                LazyColumn(
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    modifier = Modifier.fillMaxSize().testTag("admin_commissions_list")
                ) {
                    item {
                        CommissionConfigBanner(
                            config = commissionConfig,
                            isAdmin = true,
                            onEditConfigClick = { showEditCommissionConfig = true }
                        )
                    }
                    item {
                        CommissionSummaryBanner(commissions = commissions)
                    }
                    if (commissions.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Default.Percent,
                                title = "Aucune commission calculée",
                                description = "Les commissions en Ariary sont calculées automatiquement lors des contrats et paiements confirmés avec agent.",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        items(commissions, key = { it.id }) { commission ->
                            val prop = allProperties.find { it.property.id == commission.propertyId }?.property
                            val contract = contracts.find { it.id == commission.contractId }
                            val agent = allUsers.find { it.id == commission.agentId }
                            CommissionCard(
                                commission = commission,
                                property = prop,
                                contract = contract,
                                agentName = agent?.fullName ?: "Agent #${commission.agentId}",
                                isAdmin = true,
                                onValidateClick = { viewModel.validateCommission(commission.id) },
                                onMarkPaidClick = { commissionToMarkPaid = commission }
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialogue de confirmation de suppression d'annonce
    if (propertyToDelete != null) {
        AlertDialog(
            onDismissRequest = { propertyToDelete = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = DesignColors.Error) },
            title = { Text("Supprimer l'annonce ?", fontWeight = FontWeight.Bold) },
            text = { Text("Êtes-vous sûr de vouloir supprimer définitivement l'annonce « ${propertyToDelete?.title} » ? Cette action supprimera également les images et données associées dans la base de données.") },
            confirmButton = {
                Button(
                    onClick = {
                        propertyToDelete?.let { viewModel.deleteProperty(it.id) }
                        propertyToDelete = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error)
                ) {
                    Text("Supprimer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { propertyToDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    // Dialogue de confirmation de suppression d'utilisateur
    if (userToDelete != null) {
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = DesignColors.Error) },
            title = { Text("Supprimer l'utilisateur ?", fontWeight = FontWeight.Bold) },
            text = { Text("Êtes-vous sûr de vouloir supprimer définitivement ${userToDelete?.fullName} ? Ses annonces et ses demandes associées seront retirées.") },
            confirmButton = {
                Button(
                    onClick = {
                        userToDelete?.let { viewModel.deleteUser(it.id) }
                        userToDelete = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error)
                ) {
                    Text("Supprimer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { userToDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    // Dialogue d'examen des pièces d'identité KYC (Admin — coffre privé)
    if (userToReview != null) {
        val targetUser = userToReview!!
        val userDocs = allIdentityDocuments.filter { it.userId == targetUser.id }
        val userLogs = identityReviewLogs.filter { it.targetUserId == targetUser.id }
        com.example.ui.components.AdminVerificationDialog(
            user = targetUser,
            identityDocuments = userDocs,
            reviewLogs = userLogs,
            onPreviewDocument = { docId -> viewModel.openPrivateIdentityDocument(docId) },
            onApproveDocument = { docId, notes ->
                viewModel.reviewIdentityDocument(docId, true, notes)
            },
            onRejectDocument = { docId, notes ->
                viewModel.reviewIdentityDocument(docId, false, notes)
            },
            onApprove = { notes ->
                viewModel.reviewUserVerification(targetUser.id, true, notes)
                userToReview = null
            },
            onReject = { notes ->
                viewModel.reviewUserVerification(targetUser.id, false, notes)
                userToReview = null
            },
            onDismiss = { userToReview = null }
        )
    }

    // Dialogue de refus obligatoire avec motif
    if (propertyToReject != null) {
        val prop = propertyToReject!!
        var rejectionReasonInput by remember { mutableStateOf("") }
        var hasError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { propertyToReject = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            icon = {
                Surface(
                    shape = CircleShape,
                    color = DesignColors.ErrorContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = DesignColors.Error, modifier = Modifier.size(IconSize.xl))
                    }
                }
            },
            title = {
                Text(
                    text = "Refuser l'annonce",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "Veuillez expliquer clairement au propriétaire ou agent le motif du refus pour « ${prop.title} » :",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = rejectionReasonInput,
                        onValueChange = {
                            rejectionReasonInput = it
                            if (it.isNotBlank()) hasError = false
                        },
                        label = { Text("Motif du refus (obligatoire) *") },
                        placeholder = { Text("Ex: Photos floues, prix incohérent, description incomplète...") },
                        isError = hasError,
                        supportingText = {
                            if (hasError) {
                                Text("Le motif de refus est obligatoire pour orienter le déposant.", color = DesignColors.Error, fontSize = 11.sp)
                            } else {
                                Text("Ce motif sera notifié au propriétaire et affiché dans son espace.", fontSize = 11.sp)
                            }
                        },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("admin_rejection_reason_input")
                    )

                    // Motifs rapides prédéfinis
                    Text(text = "Motifs fréquents :", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf(
                            "Photos insuffisantes ou floues",
                            "Prix non conforme au marché",
                            "Description incomplète",
                            "Titre ou adresse imprécis",
                            "Informations de contact en description"
                        ).forEach { quickReason ->
                            Surface(
                                shape = RoundedCornerShape(CornerRadius.pill),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable {
                                    rejectionReasonInput = quickReason
                                    hasError = false
                                }
                            ) {
                                Text(
                                    text = quickReason,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = rejectionReasonInput.trim()
                        if (trimmed.isBlank()) {
                            hasError = true
                            return@Button
                        }
                        viewModel.updatePropertyStatus(prop.id, PropertyStatus.REJECTED, trimmed)
                        propertyToReject = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error),
                    modifier = Modifier.testTag("admin_confirm_reject_btn")
                ) {
                    Text("Confirmer le refus", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { propertyToReject = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    // Modal d'examen complet d'une annonce (Galerie photos, Description, Prix, Localisation, Déposant)
    if (propertyToReview != null) {
        val details = propertyToReview!!
        val prop = details.property
        AlertDialog(
            onDismissRequest = { propertyToReview = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(CornerRadius.pill),
                            color = when (prop.status) {
                                PropertyStatus.PENDING -> DesignColors.WarningContainer
                                PropertyStatus.PUBLISHED -> DesignColors.SecondaryContainer
                                PropertyStatus.REJECTED -> DesignColors.ErrorContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = "STATUT : ${prop.status.label.uppercase()}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                color = when (prop.status) {
                                    PropertyStatus.PENDING -> DesignColors.Warning
                                    PropertyStatus.PUBLISHED -> DesignColors.Primary
                                    PropertyStatus.REJECTED -> DesignColors.Error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        IconButton(onClick = { propertyToReview = null }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Fermer", modifier = Modifier.size(IconSize.md))
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = prop.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    // Galerie de photos
                    if (details.images.isNotEmpty()) {
                        Text(text = "Galerie photos (${details.images.size}) :", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            items(details.images) { img ->
                                AsyncImage(
                                    model = img.imageUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(110.dp)
                                        .clip(RoundedCornerShape(CornerRadius.sm))
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(CornerRadius.sm))
                                )
                            }
                        }
                    }

                    // Caractéristiques clés
                    Card(
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(Spacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Prix :", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(prop.formattedPrice, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Type :", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${prop.propertyType.label} • ${prop.transactionType.label}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Superficie :", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${prop.area.toInt()} m² (${prop.rooms} pièces, ${prop.bedrooms} ch.)", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Localisation :", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${prop.city} (${prop.district})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (prop.address.isNotBlank()) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Adresse :", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(prop.address, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Informations sur le déposant (Propriétaire ou Agent)
                    Card(
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(Spacing.sm), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(text = "Informations sur le déposant :", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            val owner = details.owner
                            val agent = details.agent
                            Text(
                                text = "Propriétaire : ${owner?.fullName ?: "Inconnu"} (${owner?.email ?: "Pas d'email"})",
                                fontSize = 12.sp
                            )
                            if (owner?.phone?.isNotBlank() == true) {
                                Text(text = "Téléphone : ${owner.phone}", fontSize = 12.sp)
                            }
                            if (agent != null) {
                                Text(
                                    text = "Mandataire : ${agent.fullName} • ${agent.email}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Description complète
                    Text(text = "Description :", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = prop.description,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )

                    // Motif de refus actuel si existant
                    if (!prop.rejectionReason.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(CornerRadius.sm),
                            color = DesignColors.ErrorContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(Spacing.sm)) {
                                Text("Dernier motif de refus :", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = DesignColors.Error)
                                Text(prop.rejectionReason, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (prop.status != PropertyStatus.PUBLISHED && !prop.isArchivedLifecycle) {
                        Button(
                            onClick = {
                                viewModel.updatePropertyStatus(prop.id, PropertyStatus.PUBLISHED)
                                propertyToReview = null
                            },
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                            modifier = Modifier.testTag("modal_approve_prop_btn")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Approuver", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    } else if (prop.status == PropertyStatus.RENTED || prop.status == PropertyStatus.ARCHIVED) {
                        Button(
                            onClick = {
                                val target = prop
                                propertyToReview = null
                                propertyToReactivate = target
                            },
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                            modifier = Modifier.testTag("modal_reactivate_prop_btn")
                        ) {
                            Icon(Icons.Default.PublishedWithChanges, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Réactiver", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    if (prop.status != PropertyStatus.REJECTED && !prop.isArchivedLifecycle) {
                        OutlinedButton(
                            onClick = {
                                val target = prop
                                propertyToReview = null
                                propertyToReject = target
                            },
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                            border = BorderStroke(BorderWidth.hairline, DesignColors.Error.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("modal_reject_prop_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Refuser avec motif", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { propertyToReview = null }) {
                    Text("Fermer")
                }
            }
        )
    }

    if (selectedPropertyForHistory != null) {
        val prop = selectedPropertyForHistory!!
        val logs by viewModel.getChangeLogsForProperty(prop.id).collectAsStateWithLifecycle(initialValue = emptyList())
        PropertyHistoryDialog(
            propertyTitle = prop.title,
            logs = logs,
            onDismiss = { selectedPropertyForHistory = null }
        )
    }

    if (propertyToMarkSold != null) {
        val targetProp = propertyToMarkSold!!
        FinalizeTransactionDialog(
            property = targetProp,
            targetStatus = PropertyStatus.SOLD,
            onConfirm = { finalPrice, txDate, reason ->
                viewModel.markPropertyAsSold(targetProp.id, finalPrice, txDate, reason)
                propertyToMarkSold = null
            },
            onDismiss = { propertyToMarkSold = null }
        )
    }

    if (propertyToMarkRented != null) {
        val targetProp = propertyToMarkRented!!
        FinalizeTransactionDialog(
            property = targetProp,
            targetStatus = PropertyStatus.RENTED,
            onConfirm = { finalPrice, txDate, reason ->
                viewModel.markPropertyAsRented(targetProp.id, finalPrice, txDate, reason)
                propertyToMarkRented = null
            },
            onDismiss = { propertyToMarkRented = null }
        )
    }

    if (propertyToArchiveManually != null) {
        val targetProp = propertyToArchiveManually!!
        ManualArchiveDialog(
            property = targetProp,
            onConfirm = { reason ->
                viewModel.archivePropertyManually(targetProp.id, reason)
                propertyToArchiveManually = null
            },
            onDismiss = { propertyToArchiveManually = null }
        )
    }

    if (propertyToReactivate != null) {
        val targetProp = propertyToReactivate!!
        ReactivatePropertyDialog(
            property = targetProp,
            isAdmin = true,
            onConfirm = { confirmEndOfRental, confirmAvailabilityChecked, note ->
                viewModel.reactivateProperty(
                    propertyId = targetProp.id,
                    confirmEndOfRental = confirmEndOfRental,
                    confirmAvailabilityChecked = confirmAvailabilityChecked,
                    verificationNote = note
                )
                propertyToReactivate = null
            },
            onDismiss = { propertyToReactivate = null }
        )
    }

    if (openedPrivateIdentityDoc != null) {
        IdentitySecureDocumentViewerDialog(
            content = openedPrivateIdentityDoc!!,
            onDismiss = { viewModel.closePrivateIdentityDocumentPreview() }
        )
    }

    if (selectedContractForDetail != null) {
        val c = selectedContractForDetail!!
        val matchedProp = allProperties.find { it.property.id == c.propertyId }?.property
        val contractEvents by viewModel.getContractEvents(c.id).collectAsStateWithLifecycle(initialValue = emptyList())
        ContractDetailDialog(
            contract = c,
            propertyTitle = matchedProp?.title ?: "Bien #${c.propertyId}",
            contractEvents = contractEvents,
            canManageStatus = true,
            canConfirmAsClient = false,
            onOpenPayments = {
                selectedContractForDetail = null
                selectedAdminTab = 9
            },
            onStatusChange = { newStatus, reason ->
                viewModel.updateContractStatus(c.id, newStatus, reason)
                selectedContractForDetail = c.copy(status = newStatus)
            },
            onDismiss = { selectedContractForDetail = null }
        )
    }

    if (txToConfirm != null) {
        val (tx, periodLabel) = txToConfirm!!
        ConfirmPaymentDialog(
            transaction = tx,
            periodLabel = periodLabel,
            onConfirmPayment = {
                viewModel.confirmOrRejectPayment(tx.id, true)
                txToConfirm = null
            },
            onRejectPayment = { reason ->
                viewModel.confirmOrRejectPayment(tx.id, false, reason)
                txToConfirm = null
            },
            onDismiss = { txToConfirm = null }
        )
    }

    if (receiptToView != null) {
        PaymentReceiptDialog(
            receipt = receiptToView!!,
            onDismiss = { receiptToView = null }
        )
    }

    if (showEditCommissionConfig) {
        EditCommissionConfigDialog(
            current = commissionConfig,
            onConfirm = { saleRate, rentRate, agentShare ->
                viewModel.updateCommissionConfig(saleRate, rentRate, agentShare)
            },
            onDismiss = { showEditCommissionConfig = false }
        )
    }

    if (commissionToMarkPaid != null) {
        val target = commissionToMarkPaid!!
        MarkCommissionPaidDialog(
            commission = target,
            onConfirm = { payoutRef, notes ->
                viewModel.markCommissionPaid(target.id, payoutRef, notes)
            },
            onDismiss = { commissionToMarkPaid = null }
        )
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(Spacing.sm)) {
            Surface(
                shape = RoundedCornerShape(CornerRadius.sm),
                color = backgroundColor,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(IconSize.sm))
                }
            }
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(text = title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun ReportCard(
    reportWithDetails: ReportWithDetails,
    onResolve: () -> Unit,
    onDismiss: () -> Unit,
    onViewProperty: () -> Unit,
    onDeleteProperty: () -> Unit
) {
    val rep = reportWithDetails.report
    val prop = reportWithDetails.property

    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = rep.reason,
                    backgroundColor = DesignColors.ErrorContainer,
                    contentColor = DesignColors.Error
                )

                StatusPill(
                    text = rep.status.label,
                    backgroundColor = when (rep.status) {
                        ReportStatus.PENDING -> DesignColors.Warning
                        ReportStatus.RESOLVED -> DesignColors.Success
                        ReportStatus.DISMISSED -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Spacer(modifier = Modifier.height(Spacing.sm))

            Text(
                text = "Bien : ${prop.title} (${prop.city})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            if (rep.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = "\"${rep.description}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(Spacing.xs))

            Text(
                text = "Signalé par : ${reportWithDetails.reportingUser.fullName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )

            if (rep.status == ReportStatus.PENDING) {
                Spacer(modifier = Modifier.height(Spacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    OutlinedButton(
                        onClick = onViewProperty,
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier.weight(1f).height(38.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("Voir bien", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier.weight(1f).height(38.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("Classer", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = onResolve,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Secondary),
                        modifier = Modifier.weight(1f).height(38.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("Résoudre", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onDeleteProperty,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error),
                        modifier = Modifier.weight(1.2f).height(38.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("Supprimer bien", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun UserManagementCard(
    user: User,
    isCurrentAdmin: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onToggleSuspension: () -> Unit,
    onChangeRole: (UserRole) -> Unit,
    onReviewDocuments: () -> Unit,
    onDelete: () -> Unit
) {
    var showRoleMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(
            containerColor = if (user.isSuspended) DesignColors.ErrorContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            BorderWidth.hairline,
            if (user.isSuspended) DesignColors.Error.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvatarWithBadge(
                    photoUrl = user.photoUrl,
                    fullName = user.fullName,
                    size = 48.dp,
                    isVerified = user.emailVerified
                )

                Spacer(modifier = Modifier.width(Spacing.md))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = user.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (user.isSuspended) {
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            Surface(
                                shape = RoundedCornerShape(CornerRadius.pill),
                                color = DesignColors.Error
                            ) {
                                Text(
                                    text = "SUSPENDU",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(text = user.email, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(text = user.phone, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                // Role Pill with Dropdown
                Box {
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.pill),
                        color = when (user.role) {
                            UserRole.ADMIN -> DesignColors.Primary
                            UserRole.AGENT -> DesignColors.Secondary
                            UserRole.OWNER -> DesignColors.Accent
                            UserRole.USER -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.clickable { if (!isCurrentAdmin) showRoleMenu = true }
                    ) {
                        Text(
                            text = "${user.role.name} ▼",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 4.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showRoleMenu,
                        onDismissRequest = { showRoleMenu = false },
                        shape = RoundedCornerShape(CornerRadius.md)
                    ) {
                        UserRole.entries.forEach { roleOption ->
                            DropdownMenuItem(
                                text = { Text(roleOption.name, fontWeight = if (user.role == roleOption) FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    onChangeRole(roleOption)
                                    showRoleMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Statut de validation & Actions d'approbation ADMIN
            val isPendingApproval = user.accountStatus == AccountStatus.PENDING_APPROVAL
            if (isPendingApproval) {
                Spacer(modifier = Modifier.height(Spacing.xs))
                Surface(
                    shape = RoundedCornerShape(CornerRadius.md),
                    color = DesignColors.Warning.copy(alpha = 0.15f),
                    border = BorderStroke(BorderWidth.hairline, DesignColors.Warning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.HourglassTop,
                            contentDescription = null,
                            tint = DesignColors.Warning,
                            modifier = Modifier.size(IconSize.xs)
                        )
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(
                            text = "En attente d'approbation ADMIN (${user.role.name})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (!isCurrentAdmin) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Bouton Examen des pièces d'identité KYC (tous rôles sauf ADMIN)
                    if (user.role != UserRole.ADMIN) {
                        OutlinedButton(
                            onClick = onReviewDocuments,
                            shape = RoundedCornerShape(CornerRadius.md),
                            modifier = Modifier.height(ButtonHeight.compact).testTag("review_docs_btn_${user.id}"),
                            contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (user.verificationStatus == "VERIFIED") "KYC ✓" else "Pièces KYC",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.width(Spacing.xs))
                    }

                    if (isPendingApproval) {
                        Button(
                            onClick = onApprove,
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                            modifier = Modifier.height(ButtonHeight.compact).testTag("approve_user_${user.id}"),
                            contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(IconSize.xs)
                            )
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            Text("Autoriser", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        Spacer(modifier = Modifier.width(Spacing.xs))

                        OutlinedButton(
                            onClick = onReject,
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                            modifier = Modifier.height(ButtonHeight.compact).testTag("reject_user_${user.id}"),
                            contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 0.dp)
                        ) {
                            Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Spacer(modifier = Modifier.width(Spacing.xs))
                    }

                    OutlinedButton(
                        onClick = onToggleSuspension,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (user.isSuspended) DesignColors.Success else DesignColors.Warning
                        ),
                        modifier = Modifier.height(ButtonHeight.compact),
                        contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 0.dp)
                    ) {
                        Icon(
                            imageVector = if (user.isSuspended) Icons.Default.CheckCircle else Icons.Default.Block,
                            contentDescription = null,
                            modifier = Modifier.size(IconSize.xs)
                        )
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(
                            text = if (user.isSuspended) "Rétablir" else "Suspendre",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.width(Spacing.sm))

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(ButtonHeight.compact).testTag("delete_user_${user.id}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Supprimer utilisateur",
                            tint = DesignColors.Error,
                            modifier = Modifier.size(IconSize.md)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SecurityFeatureBadge(label: String) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.pill),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SecurityLogCard(log: SecurityAuditLog) {
    val isThreat = log.isThreat || log.statusCode in listOf(401, 403)
    val statusColor = when (log.statusCode) {
        200 -> DesignColors.Success
        401 -> DesignColors.Error
        403 -> DesignColors.Error
        else -> DesignColors.Warning
    }

    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(
            containerColor = if (isThreat) DesignColors.Error.copy(alpha = 0.04f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            BorderWidth.hairline,
            if (isThreat) DesignColors.Error.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
        modifier = Modifier.fillMaxWidth().testTag("security_log_card_${log.id}")
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.sm),
                        color = statusColor.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "HTTP ${log.statusCode}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = Spacing.xs, vertical = 2.dp)
                        )
                    }

                    Text(
                        text = log.action,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm:ss", java.util.Locale.FRANCE).format(java.util.Date(log.timestamp)),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(Spacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ressource : ${log.resource}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Rôle: ${log.userRole ?: "ANONYMOUS"} ${if (!log.userEmail.isNullOrBlank()) "(${log.userEmail})" else ""}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(Spacing.xs))

            Text(
                text = log.details,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

