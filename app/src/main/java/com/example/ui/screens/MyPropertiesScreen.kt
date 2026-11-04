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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.Spacing
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel

@Composable
fun MyPropertiesScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val myProperties by viewModel.myProperties.collectAsStateWithLifecycle()
    val ownerStats by viewModel.ownerStats.collectAsStateWithLifecycle()
    val agentStats by viewModel.agentStats.collectAsStateWithLifecycle()
    val agency by viewModel.agencyForCurrentAgent.collectAsStateWithLifecycle()
    val inquiries by viewModel.inquiriesWithDetails.collectAsStateWithLifecycle()
    val visits by viewModel.visitRequests.collectAsStateWithLifecycle()

    val isAgent = currentUser?.role == UserRole.AGENT

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var selectedFilterStatus by remember { mutableStateOf<PropertyStatus?>(null) }
    var propertyToDelete by remember { mutableStateOf<Property?>(null) }
    var inquiryToRefuse by remember { mutableStateOf<PropertyInquiryWithDetails?>(null) }
    var refuseReasonText by remember { mutableStateOf("") }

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
                    Column {
                        Text(
                            text = if (isAgent) "Espace Agent Immobilier" else "Espace Propriétaire Bailleurs",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isAgent) "Gestion des mandats agence, des dossiers acquéreurs et visites"
                            else "Gérez vos annonces, vos dossiers locataires et vos créneaux de visite",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = { viewModel.navigateToTab(AppTab.PUBLISH) },
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.xs),
                        modifier = Modifier.testTag("publish_new_property_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(if (isAgent) "Nouveau mandat" else "Déposer un bien", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
                                elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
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
                                                        modifier = Modifier.size(18.dp)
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
                                            modifier = Modifier.weight(1f).height(38.dp),
                                            shape = RoundedCornerShape(CornerRadius.sm),
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(13.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Consulter", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }

                                        OutlinedButton(
                                            onClick = { viewModel.startEditingProperty(prop) },
                                            modifier = Modifier.weight(1f).height(38.dp),
                                            shape = RoundedCornerShape(CornerRadius.sm),
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text("Modifier", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }

                                        if (prop.status != PropertyStatus.ARCHIVED) {
                                            OutlinedButton(
                                                onClick = { viewModel.archiveProperty(prop.id) },
                                                modifier = Modifier.weight(1f).height(38.dp),
                                                shape = RoundedCornerShape(CornerRadius.sm),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(13.dp))
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("Archiver", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }

                                    // Action principale de transition de statut (Vendu, Loué, Soumettre, Remettre en dispo)
                                    if (prop.status == PropertyStatus.DRAFT || prop.status == PropertyStatus.ARCHIVED) {
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        Button(
                                            onClick = { viewModel.updatePropertyStatus(prop.id, PropertyStatus.PENDING) },
                                            shape = RoundedCornerShape(CornerRadius.sm),
                                            colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Primary),
                                            modifier = Modifier.fillMaxWidth().height(38.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Soumettre pour validation", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    } else if (prop.status == PropertyStatus.PUBLISHED) {
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        if (prop.transactionType == TransactionType.SALE) {
                                            Button(
                                                onClick = { viewModel.finalizeSale(prop.id) },
                                                shape = RoundedCornerShape(CornerRadius.sm),
                                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Sold),
                                                modifier = Modifier.fillMaxWidth().height(38.dp),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Marquer Vendu (Passer en Historique)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        } else {
                                            Button(
                                                onClick = { viewModel.finalizeRental(prop.id) },
                                                shape = RoundedCornerShape(CornerRadius.sm),
                                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Rented),
                                                modifier = Modifier.fillMaxWidth().height(38.dp),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Marquer Loué (Passer en Historique)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    } else if (prop.status == PropertyStatus.SOLD || prop.status == PropertyStatus.RENTED) {
                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                        Button(
                                            onClick = { viewModel.reopenProperty(prop.id) },
                                            shape = RoundedCornerShape(CornerRadius.sm),
                                            colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                            modifier = Modifier.fillMaxWidth().height(38.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.PublishedWithChanges, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Remettre en disponibilité", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                                elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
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
                                                shape = RoundedCornerShape(CornerRadius.sm),
                                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                                modifier = Modifier.weight(1f).height(36.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text("Accepter", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    inquiryToRefuse = inqDetails
                                                    refuseReasonText = ""
                                                },
                                                shape = RoundedCornerShape(CornerRadius.sm),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                                                modifier = Modifier.weight(1f).height(36.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text("Refuser", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        if (inq.status != InquiryStatus.ARCHIVED) {
                                            OutlinedButton(
                                                onClick = { viewModel.updateInquiryStatus(inq.id, InquiryStatus.ARCHIVED) },
                                                shape = RoundedCornerShape(CornerRadius.sm),
                                                modifier = Modifier.weight(0.9f).height(36.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Text("Archiver", fontSize = 11.sp)
                                            }
                                        }

                                        IconButton(
                                            onClick = { viewModel.deleteInquiry(inq.id) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = DesignColors.Error, modifier = Modifier.size(16.dp))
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
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
                                elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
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

                                    Spacer(modifier = Modifier.height(Spacing.sm))

                                    // Action buttons
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                                    ) {
                                        if (visit.status == VisitStatus.PENDING) {
                                            Button(
                                                onClick = { viewModel.updateVisitStatus(visit.id, VisitStatus.ACCEPTED) },
                                                shape = RoundedCornerShape(CornerRadius.sm),
                                                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                                                modifier = Modifier.weight(1f).height(36.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Text("Confirmer", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.updateVisitStatus(visit.id, VisitStatus.REJECTED) },
                                                shape = RoundedCornerShape(CornerRadius.sm),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                                                modifier = Modifier.weight(1f).height(36.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Text("Décliner", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        } else if (visit.status == VisitStatus.ACCEPTED) {
                                            Button(
                                                onClick = { viewModel.updateVisitStatus(visit.id, VisitStatus.COMPLETED) },
                                                shape = RoundedCornerShape(CornerRadius.sm),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                                                modifier = Modifier.weight(1f).height(36.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(13.dp))
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text("Effectuée", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.updateVisitStatus(visit.id, VisitStatus.CANCELLED) },
                                                shape = RoundedCornerShape(CornerRadius.sm),
                                                modifier = Modifier.weight(1f).height(36.dp),
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                            ) {
                                                Text("Annuler", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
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
            title = { Text("Supprimer cette annonce ?") },
            text = { Text("Êtes-vous sûr de vouloir supprimer définitivement l'annonce « ${propertyToDelete?.title} » ? Cette action est irréversible.") },
            confirmButton = {
                Button(
                    onClick = {
                        propertyToDelete?.let { viewModel.deleteProperty(it.id) }
                        propertyToDelete = null
                    },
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
            title = { Text("Refuser la demande") },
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
                        shape = RoundedCornerShape(CornerRadius.md)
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
}
