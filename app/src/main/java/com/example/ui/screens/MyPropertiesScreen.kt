package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PublishedWithChanges
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Visibility
import com.example.data.model.ContractStatus
import com.example.data.model.PropertyContract
import com.example.ui.components.ContractCard
import com.example.ui.components.ContractDetailDialog
import com.example.ui.components.NewContractDialog
import com.example.ui.components.PropertyHistoryDialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.AccountStatus
import com.example.data.model.InquiryStatus
import com.example.data.model.InquiryType
import com.example.data.model.Property
import com.example.data.model.PropertyInquiryWithDetails
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.PropertyWithDetails
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.data.model.VisitRequestWithDetails
import com.example.data.model.VisitStatus
import com.example.ui.components.AgentDashboardAnalytics
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MadaPriceTag
import com.example.ui.components.MadaStatusBadge
import com.example.ui.components.MadaTransactionBadge
import com.example.ui.components.OwnerDashboardAnalytics
import com.example.ui.components.StatusPill
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.ButtonHeight
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.DocumentVerificationStatus
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PaymentTransactionStatus
import com.example.data.model.RentScheduleStatus
import com.example.ui.components.ArchivesSection
import com.example.ui.components.CommissionCard
import com.example.ui.components.CommissionConfigBanner
import com.example.ui.components.CommissionSummaryBanner
import com.example.ui.components.ConfirmPaymentDialog
import com.example.ui.components.FinalizeTransactionDialog
import com.example.ui.components.FinancialAuditCard
import com.example.ui.components.LegalStatusBadge
import com.example.ui.components.ManualArchiveDialog
import com.example.ui.components.PaymentReceiptDialog
import com.example.ui.components.PaymentsSummaryBanner
import com.example.ui.components.PropertyLegalDossierSection
import com.example.ui.components.ReactivatePropertyDialog
import com.example.ui.components.RentScheduleCard
import com.example.ui.components.RentScheduleStatusChips
import com.example.ui.components.SecureDocumentViewerDialog
import com.example.ui.components.madaChipBorder
import com.example.ui.components.madaOutlinedTextFieldColors
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Percent

@Composable
fun MyPropertiesScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val myProperties by viewModel.myProperties.collectAsStateWithLifecycle()
    val archivedProperties by viewModel.archivedProperties.collectAsStateWithLifecycle()
    val ownerStats by viewModel.ownerStats.collectAsStateWithLifecycle()
    val agentStats by viewModel.agentStats.collectAsStateWithLifecycle()
    val agency by viewModel.agencyForCurrentAgent.collectAsStateWithLifecycle()
    val inquiries by viewModel.inquiriesWithDetails.collectAsStateWithLifecycle()
    val visits by viewModel.visitRequests.collectAsStateWithLifecycle()
    val contracts by viewModel.contracts.collectAsStateWithLifecycle()
    val legalDossierSummaries by viewModel.legalDossierSummaries.collectAsStateWithLifecycle()
    val openedSecureDoc by viewModel.openedSecureDocumentPreview.collectAsStateWithLifecycle()
    val rentSchedules by viewModel.rentSchedules.collectAsStateWithLifecycle()
    val paymentTransactions by viewModel.paymentTransactions.collectAsStateWithLifecycle()
    val paymentReceipts by viewModel.paymentReceipts.collectAsStateWithLifecycle()
    val financialAuditLogs by viewModel.financialAuditLogs.collectAsStateWithLifecycle()
    val commissions by viewModel.commissions.collectAsStateWithLifecycle()
    val commissionConfig by viewModel.commissionConfig.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val isAgent = currentUser?.role == UserRole.AGENT

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var selectedLegalPropertyId by remember { mutableStateOf<Long?>(null) }
    var selectedFilterStatus by remember { mutableStateOf<PropertyStatus?>(null) }
    var propertyToDelete by remember { mutableStateOf<Property?>(null) }
    var propertyToMarkSold by remember { mutableStateOf<Property?>(null) }
    var propertyToMarkRented by remember { mutableStateOf<Property?>(null) }
    var propertyToArchiveManually by remember { mutableStateOf<Property?>(null) }
    var propertyToReactivate by remember { mutableStateOf<Property?>(null) }
    var inquiryToRefuse by remember { mutableStateOf<PropertyInquiryWithDetails?>(null) }
    var refuseReasonText by remember { mutableStateOf("") }
    var selectedContractForDetail by remember { mutableStateOf<PropertyContract?>(null) }
    var showNewContractDialog by remember { mutableStateOf(false) }
    var selectedPropertyForHistory by remember { mutableStateOf<Property?>(null) }
    var inquiryForContract by remember { mutableStateOf<PropertyInquiryWithDetails?>(null) }
    var scheduleFilter by remember { mutableStateOf<RentScheduleStatus?>(null) }
    var txToConfirm by remember { mutableStateOf<Pair<PaymentTransaction, String>?>(null) }
    var receiptToView by remember { mutableStateOf<PaymentReceipt?>(null) }
    var visitToComplete by remember { mutableStateOf<VisitRequestWithDetails?>(null) }
    var visitToRejectOrCancel by remember { mutableStateOf<Pair<VisitRequestWithDetails, VisitStatus>?>(null) }
    var visitReasonNotes by remember { mutableStateOf("") }

    val filteredProperties = myProperties.filter {
        selectedFilterStatus == null || it.property.status == selectedFilterStatus
    }

    // Protection compte en attente de validation ADMIN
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
                text = "Votre compte est en attente de validation par l'administrateur. Vos fonctionnalités et votre espace personnel seront activés dès validation.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(Spacing.xl))
            OutlinedButton(
                onClick = { viewModel.navigateToTab(AppTab.HOME) },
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
        // Top Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = Spacing.sm)
                    ) {
                        Text(
                            text = if (isAgent) "Espace Agent Immobilier" else "Espace Propriétaire Bailleurs",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isAgent) "Gestion des mandats agence, des dossiers acquéreurs et visites"
                            else "Gérez vos annonces, vos dossiers locataires et vos créneaux de visite",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = { viewModel.navigateToTab(AppTab.PUBLISH) },
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.xs),
                        modifier = Modifier
                            .wrapContentWidth()
                            .defaultMinSize(minHeight = ButtonHeight.compact)
                            .testTag("publish_new_property_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            Text(
                                text = if (isAgent) "Nouveau mandat" else "Déposer un bien",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.xs))

                // Navigation Tabs
                ScrollableTabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    edgePadding = 0.dp,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = { selectedTabIndex = 0 },
                        text = {
                            Text(
                                text = if (isAgent) "Tableau de bord (9 KPIs • 7 graphiques)" else "Tableau de bord (10 KPIs • 7 graphiques)",
                                fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = { selectedTabIndex = 1 },
                        text = {
                            Text(
                                text = if (isAgent) "Mes mandats (${myProperties.size})" else "Mes biens (${myProperties.size})",
                                fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTabIndex == 2,
                        onClick = { selectedTabIndex = 2 },
                        text = {
                            val pendInq = inquiries.count { it.inquiry.status == InquiryStatus.PENDING }
                            Text(
                                text = "Demandes reçues (${inquiries.size})" + if (pendInq > 0) " • $pendInq en attente" else "",
                                fontWeight = if (selectedTabIndex == 2) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTabIndex == 3,
                        onClick = { selectedTabIndex = 3 },
                        text = {
                            val pendVis = visits.count { it.request.status == VisitStatus.PENDING }
                            Text(
                                text = "Visites (${visits.size})" + if (pendVis > 0) " • $pendVis en attente" else "",
                                fontWeight = if (selectedTabIndex == 3) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTabIndex == 4,
                        onClick = { selectedTabIndex = 4 },
                        text = {
                            val activeContr = contracts.count { it.status == ContractStatus.ACTIVE }
                            Text(
                                text = "Contrats (${contracts.size})" + if (activeContr > 0) " • $activeContr actifs" else "",
                                fontWeight = if (selectedTabIndex == 4) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTabIndex == 5,
                        onClick = { selectedTabIndex = 5 },
                        text = {
                            val attentionCount = legalDossierSummaries.count {
                                it.overallStatus == DocumentVerificationStatus.MISSING ||
                                    it.overallStatus == DocumentVerificationStatus.REJECTED ||
                                    it.overallStatus == DocumentVerificationStatus.EXPIRED
                            }
                            Text(
                                text = "Dossiers juridiques (${legalDossierSummaries.size})" + if (attentionCount > 0) " • $attentionCount à compléter" else "",
                                fontWeight = if (selectedTabIndex == 5) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTabIndex == 6,
                        onClick = { selectedTabIndex = 6 },
                        modifier = Modifier.testTag("my_properties_archives_tab"),
                        text = {
                            Text(
                                text = "Archives (${archivedProperties.size})",
                                fontWeight = if (selectedTabIndex == 6) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTabIndex == 7,
                        onClick = { selectedTabIndex = 7 },
                        modifier = Modifier.testTag("my_properties_payments_tab"),
                        text = {
                            val pendingConf = rentSchedules.count { it.status == RentScheduleStatus.PENDING_CONFIRMATION }
                            Text(
                                text = "Loyers & Paiements (${rentSchedules.size})" + if (pendingConf > 0) " • $pendingConf à valider" else "",
                                fontWeight = if (selectedTabIndex == 7) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTabIndex == 8,
                        onClick = { selectedTabIndex = 8 },
                        modifier = Modifier.testTag("my_properties_commissions_tab"),
                        text = {
                            Text(
                                text = "Commissions (${commissions.size})",
                                fontWeight = if (selectedTabIndex == 8) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
            }
        }

        // Tab Content
        when (selectedTabIndex) {
            // =========================================================================
            // TAB 0 : TABLEAU DE BORD PERSONNEL AVEC LES GRAPHIKES RÉELS
            // =========================================================================
            0 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("owner_agent_dashboard_tab"),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    item {
                        if (isAgent) {
                            AgentDashboardAnalytics(
                                agentStats = agentStats,
                                managedProperties = myProperties,
                                inquiries = inquiries,
                                visits = visits,
                                agency = agency
                            )
                        } else {
                            OwnerDashboardAnalytics(
                                ownerStats = ownerStats,
                                myProperties = myProperties,
                                inquiries = inquiries,
                                visits = visits
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 1 : MES BIENS / MANDATS (CRUD COMPLET : CRÉER, VOIR, MODIFIER, ARCHIVER, SUPPRIMER)
            // =========================================================================
            1 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("owner_agent_crud_tab"),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    // Filter Chips
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedFilterStatus == null,
                                    onClick = { selectedFilterStatus = null },
                                    shape = RoundedCornerShape(CornerRadius.pill),
                                    border = madaChipBorder(selected = selectedFilterStatus == null),
                                    label = { Text("Tous (${myProperties.size})", fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                            PropertyStatus.entries.forEach { status ->
                                val count = myProperties.count { it.property.status == status }
                                item {
                                    FilterChip(
                                        selected = selectedFilterStatus == status,
                                        onClick = { selectedFilterStatus = status },
                                        shape = RoundedCornerShape(CornerRadius.pill),
                                        border = madaChipBorder(selected = selectedFilterStatus == status),
                                        label = { Text("${status.label} ($count)", fontSize = 12.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (filteredProperties.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Default.Home,
                                title = "Aucun bien trouvé",
                                description = "Vous n'avez pas d'annonce correspondant à ces critères.",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        items(filteredProperties, key = { it.property.id }) { item ->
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
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        AsyncImage(
                                            model = item.primaryImageUrl,
                                            contentDescription = prop.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(80.dp)
                                                .clip(RoundedCornerShape(CornerRadius.md))
                                        )
                                        Spacer(modifier = Modifier.width(Spacing.md))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                MadaTransactionBadge(transactionType = prop.transactionType)
                                                IconButton(
                                                    onClick = { propertyToDelete = prop },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Supprimer",
                                                        tint = DesignColors.Error.copy(alpha = 0.8f),
                                                        modifier = Modifier.size(IconSize.md)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = prop.title,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = prop.city,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 12.sp
                                            )
                                            Spacer(modifier = Modifier.height(Spacing.xxs))
                                            MadaPriceTag(
                                                formattedPrice = prop.formattedPrice,
                                                transactionType = prop.transactionType
                                            )
                                            Spacer(modifier = Modifier.height(Spacing.xs))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                                            ) {
                                                MadaStatusBadge(status = prop.status)
                                                Text(
                                                    text = "• ${prop.viewCount} vues",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(Spacing.sm))

                                    // Actions secondaires bien réparties (Voir, Modifier, Archiver)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                                    ) {
                                        OutlinedButton(
                                            onClick = { viewModel.openPropertyDetail(prop.id) },
                                            modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                            shape = RoundedCornerShape(CornerRadius.md),
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Consulter", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                        }

                                        OutlinedButton(
                                            onClick = { viewModel.startEditingProperty(prop) },
                                            modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                            shape = RoundedCornerShape(CornerRadius.md),
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Modifier", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                        }

                                        if (!prop.isArchivedLifecycle) {
                                            OutlinedButton(
                                                onClick = { propertyToArchiveManually = prop },
                                                modifier = Modifier.weight(1f).height(ButtonHeight.compact).testTag("my_prop_archive_btn_${prop.id}"),
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("Archiver", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                            }
                                        }

                                        OutlinedButton(
                                            onClick = { selectedPropertyForHistory = prop },
                                            modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                            shape = RoundedCornerShape(CornerRadius.md),
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Historique", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                        }
                                    }

                                    val propLegalSummary = legalDossierSummaries.firstOrNull { it.property.id == prop.id }
                                    Spacer(modifier = Modifier.height(Spacing.xs))
                                    OutlinedButton(
                                        onClick = {
                                            selectedLegalPropertyId = prop.id
                                            selectedTabIndex = 5
                                        },
                                        shape = RoundedCornerShape(CornerRadius.md),
                                        contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth().height(ButtonHeight.compact).testTag("my_prop_legal_btn_${prop.id}")
                                    ) {
                                        Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Dossier juridique" + (propLegalSummary?.let { " • ${it.overallStatus.label} (${it.verifiedCount}/${it.totalApplicableCount})" } ?: ""),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }

                                    // Affichage du motif de refus si l'annonce a été rejetée par l'admin
                                    if (prop.status == PropertyStatus.REJECTED && !prop.rejectionReason.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        Card(
                                            shape = RoundedCornerShape(CornerRadius.md),
                                            colors = CardDefaults.cardColors(containerColor = DesignColors.ErrorContainer.copy(alpha = 0.7f)),
                                            border = BorderStroke(BorderWidth.hairline, DesignColors.Error.copy(alpha = 0.4f)),
                                            modifier = Modifier.fillMaxWidth().testTag("my_property_rejection_card_${prop.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(Spacing.sm),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = null,
                                                    tint = DesignColors.Error,
                                                    modifier = Modifier.size(IconSize.sm).padding(top = 1.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Column {
                                                    Text(
                                                        text = "Motif du refus administratif :",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.sp,
                                                        color = DesignColors.Error
                                                    )
                                                    Text(
                                                        text = prop.rejectionReason ?: "",
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Action principale de transition de statut (Vendu, Loué, Soumettre, Réactiver)
                                    if (prop.status == PropertyStatus.REJECTED) {
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        Button(
                                            onClick = { viewModel.startEditingProperty(prop) },
                                            shape = RoundedCornerShape(CornerRadius.md),
                                            colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Primary),
                                            modifier = Modifier.fillMaxWidth().height(ButtonHeight.compact),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Corriger et soumettre à nouveau", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    } else if (prop.status == PropertyStatus.DRAFT) {
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        Button(
                                            onClick = { viewModel.updatePropertyStatus(prop.id, PropertyStatus.PENDING) },
                                            shape = RoundedCornerShape(CornerRadius.md),
                                            colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Primary),
                                            modifier = Modifier.fillMaxWidth().height(ButtonHeight.compact),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Soumettre pour validation", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    } else if (prop.status == PropertyStatus.PUBLISHED || prop.status == PropertyStatus.RESERVED) {
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                                        ) {
                                            Button(
                                                onClick = { propertyToMarkSold = prop },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Sold),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(ButtonHeight.compact)
                                                    .testTag("my_prop_mark_sold_btn_${prop.id}"),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Marquer vendu", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                            Button(
                                                onClick = { propertyToMarkRented = prop },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Rented),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(ButtonHeight.compact)
                                                    .testTag("my_prop_mark_rented_btn_${prop.id}"),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Marquer loué", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                        }
                                    } else if (prop.status == PropertyStatus.RENTED || prop.status == PropertyStatus.ARCHIVED) {
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        Button(
                                            onClick = { propertyToReactivate = prop },
                                            shape = RoundedCornerShape(CornerRadius.md),
                                            colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(ButtonHeight.compact)
                                                .testTag("my_prop_reactivate_btn_${prop.id}"),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.PublishedWithChanges, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (prop.status == PropertyStatus.RENTED) "Fin de location : réactiver" else "Réactiver après vérification",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else if (prop.status == PropertyStatus.SOLD) {
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        Surface(
                                            shape = RoundedCornerShape(CornerRadius.md),
                                            color = DesignColors.ErrorContainer.copy(alpha = 0.4f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Bien vendu • Archivé définitivement (réactivation bloquée)",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = DesignColors.Error,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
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
            // TAB 2 : DEMANDES REÇUES (DOSSIERS LOCATION & OFFRES D'ACHAT)
            // =========================================================================
            2 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("owner_agent_inquiries_tab"),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    if (inquiries.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Default.QuestionAnswer,
                                title = "Aucune demande reçue",
                                description = "Les dossiers de location et les offres d'achat pour vos biens apparaîtront ici.",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        items(inquiries, key = { it.inquiry.id }) { inqDetails ->
                            val inq = inqDetails.inquiry
                            val prop = inqDetails.property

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
                                                shape = RoundedCornerShape(CornerRadius.xs),
                                                color = if (inq.inquiryType == InquiryType.RENTAL) Color(0xFF0284C7).copy(alpha = 0.15f) else Color(0xFF10B981).copy(alpha = 0.15f),
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Default.MonetizationOn,
                                                        contentDescription = null,
                                                        tint = if (inq.inquiryType == InquiryType.RENTAL) Color(0xFF0284C7) else Color(0xFF10B981),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(Spacing.xs))
                                            Column {
                                                Text(
                                                    text = "Demande ${inq.inquiryType.label} • ${inq.applicantName}",
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Text(
                                                    text = "Bien : ${prop.title}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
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

                                    // Détails financiers du candidat
                                    Surface(
                                        shape = RoundedCornerShape(CornerRadius.sm),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(Spacing.sm)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                                                if (inq.monthlyIncome != null) {
                                                    Text(
                                                        text = "Revenus : ${inq.formattedMonthlyIncome}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                if (inq.proposedPrice != null) {
                                                    Text(
                                                        text = "Offre : ${inq.formattedProposedPrice}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                if (inq.guarantorAvailable) {
                                                    Text(
                                                        text = "• Garant certifié",
                                                        fontSize = 11.sp,
                                                        color = DesignColors.Success,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            if (inq.message.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "« ${inq.message} »",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (!inq.rejectionReason.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "Motif de refus : ${inq.rejectionReason}",
                                                    fontSize = 11.sp,
                                                    color = DesignColors.Error,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(Spacing.sm))

                                    // Action Buttons pour le Propriétaire / Agent
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                                    ) {
                                        if (inq.status == InquiryStatus.PENDING) {
                                            Button(
                                                onClick = { viewModel.updateInquiryStatus(inq.id, InquiryStatus.ACCEPTED) },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                                modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text("Accepter", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    inquiryToRefuse = inqDetails
                                                    refuseReasonText = ""
                                                },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                                                modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        if (inq.status == InquiryStatus.ACCEPTED) {
                                            Button(
                                                onClick = { inquiryForContract = inqDetails },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                modifier = Modifier.weight(1.3f).height(ButtonHeight.compact),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.MonetizationOn, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text("Établir contrat", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        if (inq.status != InquiryStatus.ARCHIVED) {
                                            OutlinedButton(
                                                onClick = { viewModel.updateInquiryStatus(inq.id, InquiryStatus.ARCHIVED) },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                modifier = Modifier.weight(0.9f).height(ButtonHeight.compact),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Text("Archiver", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }

                                        IconButton(
                                            onClick = { viewModel.deleteInquiry(inq.id) },
                                            modifier = Modifier.size(ButtonHeight.compact)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = DesignColors.Error, modifier = Modifier.size(IconSize.sm))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 3 : GESTION DES VISITES REÇUES / PLANIFIÉES
            // =========================================================================
            3 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("owner_agent_visits_tab"),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    if (visits.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Default.CalendarMonth,
                                title = "Aucun créneau de visite",
                                description = "Les demandes de visite formulées par les visiteurs pour vos logements apparaîtront ici.",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        items(visits, key = { it.request.id }) { visitDetails ->
                            val visit = visitDetails.request
                            val prop = visitDetails.property
                            val requester = visitDetails.requester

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
                                        Column {
                                            Text(
                                                text = "${visit.requestedDate} à ${visit.requestedTime}",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = "Logement : ${prop.title} (${prop.city})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 11.sp
                                            )
                                            Text(
                                                text = "Visiteur : ${requester.fullName} • ${requester.phone}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 11.sp
                                            )
                                        }

                                        StatusPill(
                                            text = visit.status.label,
                                            backgroundColor = when (visit.status) {
                                                VisitStatus.ACCEPTED -> DesignColors.Success
                                                VisitStatus.PENDING -> DesignColors.Warning
                                                VisitStatus.COMPLETED -> Color(0xFF6366F1)
                                                VisitStatus.REJECTED, VisitStatus.CANCELLED -> DesignColors.Error
                                            }
                                        )
                                    }

                                    if (visit.message.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        Text(
                                            text = "Message : « ${visit.message} »",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (visit.completedNotes.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Compte-rendu : ${visit.completedNotes}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (visit.cancellationReason.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Motif : ${visit.cancellationReason}",
                                            fontSize = 11.sp,
                                            color = DesignColors.Error
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(Spacing.sm))

                                    // Action buttons
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                                    ) {
                                        if (visit.status == VisitStatus.PENDING) {
                                            Button(
                                                onClick = { viewModel.updateVisitStatus(visit.id, VisitStatus.ACCEPTED) },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                                modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Text("Confirmer", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    visitReasonNotes = ""
                                                    visitToRejectOrCancel = visitDetails to VisitStatus.REJECTED
                                                },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                                                modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Text("Décliner", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        } else if (visit.status == VisitStatus.ACCEPTED) {
                                            Button(
                                                onClick = {
                                                    visitReasonNotes = ""
                                                    visitToComplete = visitDetails
                                                },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                                                modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text("Effectuée", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    visitReasonNotes = ""
                                                    visitToRejectOrCancel = visitDetails to VisitStatus.CANCELLED
                                                },
                                                shape = RoundedCornerShape(CornerRadius.md),
                                                modifier = Modifier.weight(1f).height(ButtonHeight.compact),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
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
            }

            // =========================================================================
            // TAB 4 : CONTRATS & TRANSACTIONS OFFICIELLES
            // =========================================================================
            4 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("contracts_tab"),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(CornerRadius.lg),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(Spacing.md)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = "Gestion des contrats & transactions", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text(
                                            text = "${contracts.count { it.status == ContractStatus.ACTIVE }} contrat(s) actif(s) sur vos biens",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Button(
                                        onClick = { showNewContractDialog = true },
                                        shape = RoundedCornerShape(CornerRadius.md),
                                        contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.xs),
                                        modifier = Modifier.defaultMinSize(minHeight = ButtonHeight.compact).testTag("create_new_contract_btn")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Nouveau contrat", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    if (contracts.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Default.MonetizationOn,
                                title = "Aucun contrat enregistré",
                                description = "Générez des contrats de location ou des actes de vente pour formaliser vos transactions avec vos clients.",
                                modifier = Modifier.fillMaxWidth().height(260.dp)
                            )
                        }
                    } else {
                        items(contracts, key = { it.id }) { contract ->
                            val matchedProp = myProperties.find { it.property.id == contract.propertyId }?.property
                            ContractCard(
                                contract = contract,
                                propertyTitle = matchedProp?.title ?: "Bien #${contract.propertyId}",
                                onClick = { selectedContractForDetail = contract }
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 5 : GESTION DES DOSSIERS JURIDIQUES (PROPRIÉTAIRE & AGENT MANDATÉ)
            // =========================================================================
            5 -> {
                if (selectedLegalPropertyId != null) {
                    val detailFlow = remember(selectedLegalPropertyId) {
                        viewModel.observeAuthorizedDossierForProperty(selectedLegalPropertyId!!)
                    }
                    val detail by detailFlow.collectAsStateWithLifecycle(initialValue = null)
                    BackHandler { selectedLegalPropertyId = null }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("owner_agent_legal_dossier_detail"),
                        contentPadding = PaddingValues(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { selectedLegalPropertyId = null }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour à la liste")
                                }
                                Column {
                                    Text(
                                        text = detail?.property?.title ?: "Dossier juridique",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Retour à tous mes dossiers juridiques",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (detail != null) {
                            item {
                                PropertyLegalDossierSection(
                                    dossier = detail!!,
                                    isAdmin = currentUser?.role == UserRole.ADMIN,
                                    onUploadOrReplace = { category, uri, title, description, issuedAt, expiresAt ->
                                        viewModel.uploadLegalDocumentFromUri(
                                            propertyId = detail!!.property.id,
                                            categoryCode = category.code,
                                            uri = uri,
                                            context = context,
                                            title = title,
                                            description = description,
                                            issuedAt = issuedAt,
                                            expiresAt = expiresAt
                                        )
                                    },
                                    onOpenDocument = { docId -> viewModel.openSecureLegalDocument(docId) },
                                    onDeleteDocument = { docId -> viewModel.deleteLegalDocument(docId) },
                                    onUpdateLegalProfile = { regime, isCoOwn, isBuilt ->
                                        viewModel.updatePropertyLegalProfile(detail!!.property.id, regime, isCoOwn, isBuilt)
                                    },
                                    onToggleCategoryApplicability = { code, applicable, required ->
                                        viewModel.updateLegalCategoryApplicability(detail!!.property.id, code, applicable, required)
                                    }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("owner_agent_legal_dossiers_tab"),
                        contentPadding = PaddingValues(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        if (legalDossierSummaries.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Default.Gavel,
                                    title = "Aucun dossier juridique",
                                    description = "Déposez un bien immobilier pour constituer et suivre son dossier juridique.",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            items(legalDossierSummaries, key = { it.property.id }) { summary ->
                                Card(
                                    shape = RoundedCornerShape(CornerRadius.lg),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedLegalPropertyId = summary.property.id }
                                ) {
                                    Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = Spacing.xs)) {
                                                Text(
                                                    text = summary.property.title,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${summary.property.propertyType.label} • ${summary.property.city}",
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            LegalStatusBadge(status = summary.overallStatus)
                                        }
                                        Text(
                                            text = "${summary.verifiedCount} vérifié(s) • ${summary.pendingCount} en attente • ${summary.missingRequiredCount} requis manquant(s)" +
                                                if (summary.rejectedCount > 0) " • ${summary.rejectedCount} refusé(s)" else "",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(
                                            onClick = { selectedLegalPropertyId = summary.property.id },
                                            shape = RoundedCornerShape(CornerRadius.md),
                                            modifier = Modifier.fillMaxWidth().height(ButtonHeight.compact),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Gérer les documents juridiques", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 6 : RUBRIQUE ARCHIVES (BIENS VENDUS, LOUÉS ET ARCHIVÉS MANUELLEMENT)
            // =========================================================================
            6 -> {
                ArchivesSection(
                    archivedProperties = archivedProperties,
                    isAdmin = currentUser?.role == UserRole.ADMIN,
                    onOpenDetails = { propId -> viewModel.openPropertyDetail(propId) },
                    onOpenLegalDossier = { propId ->
                        selectedLegalPropertyId = propId
                        selectedTabIndex = 5
                    },
                    onOpenHistory = { prop -> selectedPropertyForHistory = prop },
                    onReactivateClick = { prop -> propertyToReactivate = prop }
                )
            }

            // =========================================================================
            // TAB 7 : LOYERS & PAIEMENTS MGA (VALIDATION EN 2 ÉTAPES + QUITTANCES)
            // =========================================================================
            7 -> {
                val filteredSchedules = rentSchedules.filter { sched ->
                    when (scheduleFilter) {
                        null -> true
                        RentScheduleStatus.DUE -> sched.status == RentScheduleStatus.DUE || sched.status == RentScheduleStatus.LATE
                        else -> sched.status == scheduleFilter
                    }
                }
                val contractIds = contracts.map { it.id }.toSet()
                val myAuditLogs = financialAuditLogs.filter { it.contractId in contractIds }.take(10)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("owner_agent_payments_tab"),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    item {
                        PaymentsSummaryBanner(schedules = rentSchedules)
                    }
                    item {
                        RentScheduleStatusChips(
                            selectedFilter = scheduleFilter,
                            schedules = rentSchedules,
                            onSelect = { scheduleFilter = it }
                        )
                    }
                    if (filteredSchedules.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = "Aucune échéance en Ariary",
                                description = "Créez un contrat de location ou de vente pour générer automatiquement son échéancier de paiement.",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        items(filteredSchedules, key = { it.id }) { schedule ->
                            val contract = contracts.find { it.id == schedule.contractId }
                            val property = myProperties.find { it.property.id == schedule.propertyId }?.property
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
                    }
                    if (myAuditLogs.isNotEmpty()) {
                        item {
                            Text(
                                text = "Journal d'audit financier récent",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(top = Spacing.sm)
                            )
                        }
                        items(myAuditLogs, key = { it.id }) { log ->
                            FinancialAuditCard(log = log)
                        }
                    }
                }
            }

            // =========================================================================
            // TAB 8 : SUIVI DES COMMISSIONS MGA
            // =========================================================================
            8 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("owner_agent_commissions_tab"),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    item {
                        CommissionConfigBanner(
                            config = commissionConfig,
                            isAdmin = false,
                            onEditConfigClick = {}
                        )
                    }
                    item {
                        CommissionSummaryBanner(commissions = commissions)
                    }
                    if (commissions.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Default.Percent,
                                title = "Aucune commission enregistrée",
                                description = "Les commissions MGA sont calculées automatiquement lors des contrats et encaissements confirmés avec mandat.",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        items(commissions, key = { it.id }) { commission ->
                            val prop = myProperties.find { it.property.id == commission.propertyId }?.property
                            val contract = contracts.find { it.id == commission.contractId }
                            CommissionCard(
                                commission = commission,
                                property = prop,
                                contract = contract,
                                agentName = currentUser?.fullName ?: "Agent mandaté",
                                isAdmin = false,
                                onValidateClick = {},
                                onMarkPaidClick = {}
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal Confirmation Suppression Bien
    if (propertyToDelete != null) {
        AlertDialog(
            onDismissRequest = { propertyToDelete = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text("Supprimer cette annonce ?", fontWeight = FontWeight.Bold) },
            text = { Text("Êtes-vous sûr de vouloir supprimer définitivement l'annonce « ${propertyToDelete?.title} » ? Cette action est irréversible.") },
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

    // Modal Refus de Demande avec Motif
    if (inquiryToRefuse != null) {
        AlertDialog(
            onDismissRequest = { inquiryToRefuse = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text("Refuser la demande", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Indiquez le motif de refus pour ${inquiryToRefuse?.inquiry?.applicantName} (ex: dossier incomplet, revenus insuffisants, bien déjà réservé) :",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(Spacing.sm))
                    OutlinedTextField(
                        value = refuseReasonText,
                        onValueChange = { refuseReasonText = it },
                        label = { Text("Motif du refus") },
                        placeholder = { Text("Ex: Garant insuffisant ou profil non retenu") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        inquiryToRefuse?.let { inq ->
                            viewModel.updateInquiryStatus(
                                inquiryId = inq.inquiry.id,
                                status = InquiryStatus.REJECTED,
                                reason = refuseReasonText.ifBlank { "Profil non retenu pour ce logement" }
                            )
                        }
                        inquiryToRefuse = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error)
                ) {
                    Text("Confirmer le refus", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { inquiryToRefuse = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (selectedContractForDetail != null) {
        val c = selectedContractForDetail!!
        val matchedProp = myProperties.find { it.property.id == c.propertyId }?.property
        val contractEvents by viewModel.getContractEvents(c.id).collectAsStateWithLifecycle(initialValue = emptyList())
        ContractDetailDialog(
            contract = c,
            propertyTitle = matchedProp?.title ?: "Bien #${c.propertyId}",
            contractEvents = contractEvents,
            canManageStatus = true,
            canConfirmAsClient = false,
            onOpenPayments = {
                selectedContractForDetail = null
                selectedTabIndex = 7
            },
            onStatusChange = { newStatus, reason ->
                viewModel.updateContractStatus(c.id, newStatus, reason)
                selectedContractForDetail = c.copy(status = newStatus)
            },
            onDismiss = { selectedContractForDetail = null }
        )
    }

    if (showNewContractDialog || inquiryForContract != null) {
        NewContractDialog(
            properties = myProperties.map { it.property },
            preselectedPropertyId = inquiryForContract?.property?.id,
            inquiryApplicant = inquiryForContract,
            onConfirm = { propertyId, clientName, clientEmail, clientPhone, contractType, amount, depositAmount, startDate, endDate, specialTerms ->
                viewModel.createContract(
                    propertyId = propertyId,
                    clientName = clientName,
                    clientEmail = clientEmail,
                    clientPhone = clientPhone,
                    contractType = contractType,
                    amount = amount,
                    depositAmount = depositAmount,
                    startDate = startDate,
                    endDate = endDate,
                    specialTerms = specialTerms
                )
                showNewContractDialog = false
                inquiryForContract = null
            },
            onDismiss = {
                showNewContractDialog = false
                inquiryForContract = null
            }
        )
    }

    if (selectedPropertyForHistory != null) {
        val prop = selectedPropertyForHistory!!
        val logs by viewModel.getChangeLogsForProperty(prop.id).collectAsStateWithLifecycle(initialValue = emptyList<com.example.data.model.PropertyChangeLog>())
        PropertyHistoryDialog(
            propertyTitle = prop.title,
            logs = logs,
            onDismiss = { selectedPropertyForHistory = null }
        )
    }

    if (openedSecureDoc != null) {
        SecureDocumentViewerDialog(
            content = openedSecureDoc!!,
            onDismiss = { viewModel.closeSecureDocumentPreview() }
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
            isAdmin = currentUser?.role == UserRole.ADMIN,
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

    if (visitToComplete != null) {
        val target = visitToComplete!!
        AlertDialog(
            onDismissRequest = { visitToComplete = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text("Clôturer la visite", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "Visite de ${target.requester.fullName} pour « ${target.property.title} ».",
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = visitReasonNotes,
                        onValueChange = { visitReasonNotes = it },
                        label = { Text("Compte-rendu de visite (optionnel)") },
                        placeholder = { Text("Ex: Client très intéressé, dossier complet à suivre") },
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
                        viewModel.updateVisitStatus(target.request.id, VisitStatus.COMPLETED, visitReasonNotes.trim())
                        visitToComplete = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md)
                ) {
                    Text("Confirmer effectuée", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { visitToComplete = null }) { Text("Annuler") }
            }
        )
    }

    if (visitToRejectOrCancel != null) {
        val (target, targetStatus) = visitToRejectOrCancel!!
        AlertDialog(
            onDismissRequest = { visitToRejectOrCancel = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = {
                Text(
                    if (targetStatus == VisitStatus.REJECTED) "Décliner la visite" else "Annuler le créneau",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "Indiquez le motif transmis à ${target.requester.fullName} :",
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = visitReasonNotes,
                        onValueChange = { visitReasonNotes = it },
                        label = { Text("Motif") },
                        placeholder = { Text("Ex: Créneau déjà occupé, propriétaire indisponible") },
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
                        viewModel.updateVisitStatus(target.request.id, targetStatus, visitReasonNotes.trim())
                        visitToRejectOrCancel = null
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error)
                ) {
                    Text("Confirmer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { visitToRejectOrCancel = null }) { Text("Fermer") }
            }
        )
    }
}
