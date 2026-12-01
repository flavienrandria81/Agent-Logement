package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AccountStatus
import com.example.data.model.AdminStats
import com.example.data.model.InquiryStatus
import com.example.data.model.InquiryType
import com.example.data.model.PropertyInquiry
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.PropertyWithDetails
import com.example.data.model.ReportWithDetails
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.model.VisitRequest
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Dashboard Analytique Administrateur MadaImmo
 * Intègre strictement :
 * - 6 Cartes Statistiques Réelles
 * - Filtres de période interactifs (7 jours, 30 jours, 3 mois, 6 mois, 1 an)
 * - 6 Graphiques Métier branchés en temps réel sur la base de données Room SQLite :
 *   1. Évolution des inscriptions (Courbe temporelle)
 *   2. Répartition des biens immobiliers (Maisons, Appartements, Terrains - Graphique circulaire)
 *   3. Comparaison des ventes et locations (Barres par mois / période)
 *   4. Répartition des annonces (Disponibles, Vendues, Louées, Archivées - Graphique circulaire)
 *   5. Répartition des utilisateurs par rôle (USER, OWNER, AGENT, ADMIN - Graphique en barres)
 *   6. Évolution des revenus confirmés (Transactions réellement confirmées avec montants réels - Courbe)
 */
@Composable
fun AdminAnalyticsDashboard(
    adminStats: AdminStats,
    allProperties: List<PropertyWithDetails>,
    allUsers: List<User> = emptyList(),
    allVisits: List<VisitRequest> = emptyList(),
    allInquiries: List<PropertyInquiry> = emptyList(),
    reports: List<ReportWithDetails> = emptyList(),
    modifier: Modifier = Modifier
) {
    // Les 5 filtres de période interactifs requis
    val globalPeriods = listOf(
        ChartTimeFilter.SEVEN_DAYS,
        ChartTimeFilter.THIRTY_DAYS,
        ChartTimeFilter.THREE_MONTHS,
        ChartTimeFilter.SIX_MONTHS,
        ChartTimeFilter.ONE_YEAR
    )

    var selectedGlobalPeriod by remember { mutableStateOf(ChartTimeFilter.THIRTY_DAYS) }

    val now = System.currentTimeMillis()
    val periodCutoff = now - (selectedGlobalPeriod.days.toLong() * 86_400_000L)

    // Filtrage dynamique selon la période sélectionnée
    val periodUsers = remember(allUsers, selectedGlobalPeriod) {
        allUsers.filter { it.createdAt >= periodCutoff }
    }

    val periodInquiries = remember(allInquiries, selectedGlobalPeriod) {
        allInquiries.filter { it.createdAt >= periodCutoff }
    }

    // Transactions réellement confirmées dans la période (Demandes de location / achat avec statut ACCEPTED)
    val periodConfirmedInquiries = remember(periodInquiries) {
        periodInquiries.filter { it.status == InquiryStatus.ACCEPTED }
    }

    // Biens avec statut Vendu / Loué dans la période
    val periodConfirmedSales = remember(periodConfirmedInquiries, allProperties) {
        periodConfirmedInquiries.filter { inq ->
            inq.inquiryType == InquiryType.PURCHASE ||
            allProperties.any { it.property.id == inq.propertyId && it.property.transactionType == TransactionType.SALE }
        }
    }

    val periodConfirmedRentals = remember(periodConfirmedInquiries, allProperties) {
        periodConfirmedInquiries.filter { inq ->
            inq.inquiryType == InquiryType.RENTAL ||
            allProperties.any { it.property.id == inq.propertyId && it.property.transactionType == TransactionType.RENT }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_analytics_dashboard"),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        // =========================================================================
        // SECTION 1 : LES 6 CARTES STATISTIQUES RÉSUMÉES
        // =========================================================================
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = "Synthèse Générale de la Plateforme",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "6 indicateurs clés calculés directement depuis la base de données",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(Spacing.xxs))

            // Cartes en grille responsive (2 lignes de 3 ou défilement harmonieux)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 600.dp

                // 1. Total Utilisateurs
                val totalUsers = allUsers.size
                // 2. Total Biens Immobiliers
                val totalProperties = allProperties.size
                // 3. Annonces Disponibles (Statut PUBLISHED)
                val availableProperties = allProperties.count { it.property.status == PropertyStatus.PUBLISHED }
                // 4. Transactions Confirmées (Demandes ACCEPTED ou Biens VENDUS/LOUÉS)
                val confirmedTransactions = allInquiries.count { it.status == InquiryStatus.ACCEPTED }
                    .coerceAtLeast(allProperties.count { it.property.status == PropertyStatus.SOLD || it.property.status == PropertyStatus.RENTED })
                // 5. Demandes d'approbation Pro (OWNER et AGENT en attente)
                val pendingProApprovals = allUsers.count {
                    it.accountStatus == AccountStatus.PENDING_APPROVAL || (!it.isApproved && (it.role == UserRole.OWNER || it.role == UserRole.AGENT))
                }
                // 6. Demandes de visite
                val totalVisitRequests = allVisits.size

                if (isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            StatCard("Total utilisateurs", "$totalUsers", "Comptes enregistrés", Icons.Default.Group, DesignColors.Primary, DesignColors.PrimaryContainer, Modifier.weight(1f))
                            StatCard("Biens immobiliers", "$totalProperties", "Catalogue global", Icons.Default.HomeWork, DesignColors.Secondary, DesignColors.SecondaryContainer, Modifier.weight(1f))
                            StatCard("Annonces disponibles", "$availableProperties", "En ligne actuellement", Icons.Default.CheckCircle, Color(0xFF10B981), Color(0xFFD1FAE5), Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            StatCard("Transactions confirmées", "$confirmedTransactions", "Ventes & locations validées", Icons.Default.MonetizationOn, Color(0xFF8B5CF6), Color(0xFFEDE9FE), Modifier.weight(1f))
                            StatCard("Demandes approbation", "$pendingProApprovals", "Propriétaires & Agents", Icons.Default.HourglassTop, DesignColors.Warning, DesignColors.WarningContainer, Modifier.weight(1f))
                            StatCard("Demandes de visite", "$totalVisitRequests", "Créneaux sollicités", Icons.Default.CalendarMonth, DesignColors.Secondary, DesignColors.SecondaryContainer, Modifier.weight(1f))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        StatCard("Total utilisateurs", "$totalUsers", "Comptes", Icons.Default.Group, DesignColors.Primary, DesignColors.PrimaryContainer, Modifier.width(135.dp))
                        StatCard("Total biens", "$totalProperties", "Catalogue", Icons.Default.HomeWork, DesignColors.Secondary, DesignColors.SecondaryContainer, Modifier.width(135.dp))
                        StatCard("Disponibles", "$availableProperties", "En ligne", Icons.Default.CheckCircle, Color(0xFF10B981), Color(0xFFD1FAE5), Modifier.width(135.dp))
                        StatCard("Transactions", "$confirmedTransactions", "Confirmées", Icons.Default.MonetizationOn, Color(0xFF8B5CF6), Color(0xFFEDE9FE), Modifier.width(135.dp))
                        StatCard("Approbations", "$pendingProApprovals", "Pro en attente", Icons.Default.HourglassTop, DesignColors.Warning, DesignColors.WarningContainer, Modifier.width(135.dp))
                        StatCard("Visites", "$totalVisitRequests", "Créneaux", Icons.Default.CalendarMonth, DesignColors.Secondary, DesignColors.SecondaryContainer, Modifier.width(135.dp))
                    }
                }
            }
        }

        // =========================================================================
        // SECTION 2 : BARRE DE FILTRE DE PÉRIODE GLOBALE POUR LES GRAPHIQUES
        // =========================================================================
        Card(
            shape = RoundedCornerShape(CornerRadius.lg),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(Spacing.md)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(IconSize.sm)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text(
                        text = "Période d'analyse :",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(Spacing.xs))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    globalPeriods.forEach { period ->
                        val isSelected = period == selectedGlobalPeriod
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedGlobalPeriod = period },
                            label = {
                                Text(
                                    text = period.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White
                            ),
                            border = madaChipBorder(isSelected),
                            shape = RoundedCornerShape(CornerRadius.pill),
                            modifier = Modifier.testTag("admin_period_${period.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // =========================================================================
        // GRAPHIQUE 1 : ÉVOLUTION DES INSCRIPTIONS (Courbe chronologique)
        // Table : users | Date : createdAt
        // =========================================================================
        val userRegistrationsTimePoints = remember(allUsers, selectedGlobalPeriod) {
            computeRegistrationTimePoints(allUsers.map { it.createdAt }, selectedGlobalPeriod)
        }

        ChartContainer(
            title = "1. Évolution des inscriptions",
            subtitle = "Nouveaux utilisateurs enregistrés (${selectedGlobalPeriod.label})",
            icon = Icons.AutoMirrored.Filled.ShowChart,
            isEmpty = userRegistrationsTimePoints.isEmpty() || userRegistrationsTimePoints.all { it.value == 0f },
            emptyMessage = "Aucune inscription enregistrée sur cette période."
        ) {
            InteractiveLineChart(
                points = userRegistrationsTimePoints,
                lineColor = Color(0xFF7C3AED),
                unit = "utilisateurs"
            )
        }

        // =========================================================================
        // GRAPHIQUE 2 : RÉPARTITION DES BIENS IMMOBILIERS (Graphique circulaire)
        // Table : properties | Colonne : propertyType
        // Catégories : Maisons, Appartements, Terrains
        // =========================================================================
        val housesCount = allProperties.count {
            it.property.propertyType == PropertyType.HOUSE || it.property.propertyType == PropertyType.VILLA
        }
        val apartmentsCount = allProperties.count {
            it.property.propertyType == PropertyType.APARTMENT || it.property.propertyType == PropertyType.STUDIO
        }
        val landsCount = allProperties.count {
            it.property.propertyType == PropertyType.LAND
        }
        val commercialCount = allProperties.count {
            it.property.propertyType == PropertyType.COMMERCIAL
        }

        val propertyCategorySlices = remember(housesCount, apartmentsCount, landsCount, commercialCount) {
            listOf(
                DonutSliceData("Maisons", housesCount.toFloat(), Color(0xFF059669)),
                DonutSliceData("Appartements", apartmentsCount.toFloat(), Color(0xFF2563EB)),
                DonutSliceData("Terrains", landsCount.toFloat(), Color(0xFFD97706)),
                DonutSliceData("Locaux com.", commercialCount.toFloat(), Color(0xFF6366F1))
            ).filter { it.value > 0f }
        }

        ChartContainer(
            title = "2. Répartition des biens immobiliers",
            subtitle = "Proportion réelle des Maisons, Appartements et Terrains",
            icon = Icons.Default.Category,
            isEmpty = propertyCategorySlices.isEmpty(),
            emptyMessage = "Aucun bien répertorié dans la base."
        ) {
            InteractiveDonutChart(
                slices = propertyCategorySlices,
                centerLabel = "Biens"
            )
        }

        // =========================================================================
        // GRAPHIQUE 3 : COMPARAISON DES VENTES ET LOCATIONS (Graphique en barres)
        // Transactions réellement confirmées par type (Vente vs Location)
        // =========================================================================
        val confirmedSalesCount = periodConfirmedSales.size
        val confirmedRentalsCount = periodConfirmedRentals.size

        val salesVsRentalsBars = remember(confirmedSalesCount, confirmedRentalsCount, selectedGlobalPeriod) {
            listOf(
                BarItemData(
                    label = "Locations confirmées",
                    value = confirmedRentalsCount.toFloat(),
                    formattedValue = "$confirmedRentalsCount loués",
                    color = Color(0xFF0284C7)
                ),
                BarItemData(
                    label = "Ventes confirmées",
                    value = confirmedSalesCount.toFloat(),
                    formattedValue = "$confirmedSalesCount vendus",
                    color = Color(0xFF10B981)
                )
            )
        }

        ChartContainer(
            title = "3. Comparaison des ventes et locations",
            subtitle = "Transactions réellement confirmées sur la période (${selectedGlobalPeriod.label})",
            icon = Icons.Default.BarChart,
            isEmpty = confirmedSalesCount == 0 && confirmedRentalsCount == 0,
            emptyMessage = "Aucune vente ou location confirmée pour la période sélectionnée."
        ) {
            InteractiveBarChart(bars = salesVsRentalsBars)
        }

        // =========================================================================
        // GRAPHIQUE 4 : RÉPARTITION DES ANNONCES (Graphique circulaire)
        // Table : properties | Statuts réels : Disponibles, Vendues, Louées, Archivées
        // =========================================================================
        val availableCount = allProperties.count { it.property.status == PropertyStatus.PUBLISHED }
        val soldPropertiesCount = allProperties.count { it.property.status == PropertyStatus.SOLD }
        val rentedPropertiesCount = allProperties.count { it.property.status == PropertyStatus.RENTED }
        val archivedPropertiesCount = allProperties.count {
            it.property.status == PropertyStatus.ARCHIVED || it.property.status == PropertyStatus.DRAFT
        }
        val pendingReviewCount = allProperties.count { it.property.status == PropertyStatus.PENDING }

        val propertyStatusSlices = remember(availableCount, soldPropertiesCount, rentedPropertiesCount, archivedPropertiesCount, pendingReviewCount) {
            listOf(
                DonutSliceData("Disponibles", availableCount.toFloat(), Color(0xFF10B981)),
                DonutSliceData("Vendues", soldPropertiesCount.toFloat(), Color(0xFFD97706)),
                DonutSliceData("Louées", rentedPropertiesCount.toFloat(), Color(0xFF2563EB)),
                DonutSliceData("Archivées", archivedPropertiesCount.toFloat(), Color(0xFF6B7280)),
                DonutSliceData("En attente", pendingReviewCount.toFloat(), Color(0xFFF59E0B))
            ).filter { it.value > 0f }
        }

        ChartContainer(
            title = "4. Répartition des annonces par statut",
            subtitle = "Statut réel des annonces : Disponibles, Vendues, Louées et Archivées",
            icon = Icons.Default.PieChart,
            isEmpty = propertyStatusSlices.isEmpty(),
            emptyMessage = "Aucune annonce disponible en base."
        ) {
            InteractiveDonutChart(
                slices = propertyStatusSlices,
                centerLabel = "Annonces"
            )
        }

        // =========================================================================
        // GRAPHIQUE 5 : RÉPARTITION DES UTILISATEURS PAR RÔLE (Graphique en barres)
        // Table : users | Rôles : USER, OWNER, AGENT, ADMIN
        // =========================================================================
        val usersRoleUser = allUsers.count { it.role == UserRole.USER }
        val usersRoleOwner = allUsers.count { it.role == UserRole.OWNER }
        val usersRoleAgent = allUsers.count { it.role == UserRole.AGENT }
        val usersRoleAdmin = allUsers.count { it.role == UserRole.ADMIN }

        val userRolesBars = remember(usersRoleUser, usersRoleOwner, usersRoleAgent, usersRoleAdmin) {
            listOf(
                BarItemData("USER", usersRoleUser.toFloat(), "$usersRoleUser", Color(0xFF3B82F6)),
                BarItemData("OWNER", usersRoleOwner.toFloat(), "$usersRoleOwner", Color(0xFF10B981)),
                BarItemData("AGENT", usersRoleAgent.toFloat(), "$usersRoleAgent", Color(0xFFF59E0B)),
                BarItemData("ADMIN", usersRoleAdmin.toFloat(), "$usersRoleAdmin", Color(0xFFEF4444))
            )
        }

        ChartContainer(
            title = "5. Répartition des utilisateurs par rôle",
            subtitle = "Effectif réel des comptes USER, OWNER, AGENT et ADMIN",
            icon = Icons.Default.SupervisorAccount,
            isEmpty = allUsers.isEmpty(),
            emptyMessage = "Aucun utilisateur trouvé en base."
        ) {
            InteractiveBarChart(bars = userRolesBars)
        }

        // =========================================================================
        // GRAPHIQUE 6 : ÉVOLUTION DES REVENUS CONFIRMÉS (Courbe chronologique)
        // Calculé EXCLUSIVEMENT à partir des transactions financières réellement
        // confirmées (status = ACCEPTED) avec montants réels en Ariary (Ar)
        // =========================================================================
        val revenueTimePoints = remember(periodConfirmedInquiries, allProperties, selectedGlobalPeriod) {
            computeConfirmedRevenueTimePoints(periodConfirmedInquiries, allProperties, selectedGlobalPeriod)
        }

        val totalConfirmedRevenue = remember(periodConfirmedInquiries, allProperties) {
            periodConfirmedInquiries.sumOf { inq ->
                inq.proposedPrice ?: allProperties.find { it.property.id == inq.propertyId }?.property?.price ?: 0.0
            }
        }

        ChartContainer(
            title = "6. Évolution des revenus confirmés",
            subtitle = if (totalConfirmedRevenue > 0) {
                "Total : ${com.example.util.CurrencyFormatter.formatAriary(totalConfirmedRevenue)} (transactions validées)"
            } else {
                "Revenus issus des transactions réellement confirmées"
            },
            icon = Icons.Default.MonetizationOn,
            isEmpty = revenueTimePoints.isEmpty() || revenueTimePoints.all { it.value == 0f },
            emptyMessage = "Aucune transaction confirmée avec revenus financiers pour cette période."
        ) {
            InteractiveLineChart(
                points = revenueTimePoints,
                lineColor = Color(0xFF059669),
                unit = "Ar"
            )
        }
    }
}

/**
 * Carte statistique standardisée et élégante pour les 6 cartes de résumé
 */
@Composable
private fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(CornerRadius.sm),
                    color = backgroundColor,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(imageVector = icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(IconSize.md))
                    }
                }
            }
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}

/**
 * Calcul dynamique des points temporels pour les inscriptions selon la période demandée.
 */
private fun computeRegistrationTimePoints(timestamps: List<Long>, filter: ChartTimeFilter): List<TimePoint> {
    if (timestamps.isEmpty()) {
        return emptyList()
    }

    val now = System.currentTimeMillis()
    val sdf = when (filter) {
        ChartTimeFilter.SEVEN_DAYS -> SimpleDateFormat("EEE", Locale.FRANCE)
        ChartTimeFilter.THIRTY_DAYS -> SimpleDateFormat("dd MMM", Locale.FRANCE)
        ChartTimeFilter.THREE_MONTHS -> SimpleDateFormat("dd MMM", Locale.FRANCE)
        ChartTimeFilter.SIX_MONTHS -> SimpleDateFormat("MMM", Locale.FRANCE)
        ChartTimeFilter.ONE_YEAR -> SimpleDateFormat("MMM", Locale.FRANCE)
        ChartTimeFilter.DAY -> SimpleDateFormat("HH'h'", Locale.FRANCE)
        ChartTimeFilter.WEEK -> SimpleDateFormat("EEE", Locale.FRANCE)
        ChartTimeFilter.MONTH -> SimpleDateFormat("dd MMM", Locale.FRANCE)
        ChartTimeFilter.YEAR -> SimpleDateFormat("MMM", Locale.FRANCE)
        ChartTimeFilter.ALL -> SimpleDateFormat("yyyy", Locale.FRANCE)
    }

    val numSegments = when (filter) {
        ChartTimeFilter.SEVEN_DAYS -> 7
        ChartTimeFilter.THIRTY_DAYS -> 6
        ChartTimeFilter.THREE_MONTHS -> 6
        ChartTimeFilter.SIX_MONTHS -> 6
        ChartTimeFilter.ONE_YEAR -> 12
        else -> 6
    }

    val segmentDuration = (filter.days.toLong() * 86_400_000L) / numSegments
    val result = mutableListOf<TimePoint>()

    for (i in 0 until numSegments) {
        val segStart = now - ((numSegments - i) * segmentDuration)
        val segEnd = segStart + segmentDuration
        val count = timestamps.count { it in segStart..segEnd }
        val label = sdf.format(Date(segEnd))
        result.add(TimePoint(label = label, value = count.toFloat(), timestamp = segEnd))
    }

    return result
}

/**
 * Calcul dynamique des revenus issus des transactions RÉELLEMENT confirmées.
 */
private fun computeConfirmedRevenueTimePoints(
    confirmedInquiries: List<PropertyInquiry>,
    allProperties: List<PropertyWithDetails>,
    filter: ChartTimeFilter
): List<TimePoint> {
    if (confirmedInquiries.isEmpty()) {
        return emptyList()
    }

    val now = System.currentTimeMillis()
    val sdf = when (filter) {
        ChartTimeFilter.SEVEN_DAYS -> SimpleDateFormat("EEE", Locale.FRANCE)
        ChartTimeFilter.THIRTY_DAYS -> SimpleDateFormat("dd MMM", Locale.FRANCE)
        ChartTimeFilter.THREE_MONTHS -> SimpleDateFormat("dd MMM", Locale.FRANCE)
        ChartTimeFilter.SIX_MONTHS -> SimpleDateFormat("MMM", Locale.FRANCE)
        ChartTimeFilter.ONE_YEAR -> SimpleDateFormat("MMM", Locale.FRANCE)
        else -> SimpleDateFormat("MMM", Locale.FRANCE)
    }

    val numSegments = when (filter) {
        ChartTimeFilter.SEVEN_DAYS -> 7
        ChartTimeFilter.THIRTY_DAYS -> 6
        ChartTimeFilter.THREE_MONTHS -> 6
        ChartTimeFilter.SIX_MONTHS -> 6
        ChartTimeFilter.ONE_YEAR -> 12
        else -> 6
    }

    val segmentDuration = (filter.days.toLong() * 86_400_000L) / numSegments
    val result = mutableListOf<TimePoint>()

    for (i in 0 until numSegments) {
        val segStart = now - ((numSegments - i) * segmentDuration)
        val segEnd = segStart + segmentDuration

        val segInquiries = confirmedInquiries.filter { it.updatedAt in segStart..segEnd || it.createdAt in segStart..segEnd }
        val totalSegmentRevenue = segInquiries.sumOf { inq ->
            inq.proposedPrice ?: allProperties.find { it.property.id == inq.propertyId }?.property?.price ?: 0.0
        }

        val label = sdf.format(Date(segEnd))
        result.add(TimePoint(label = label, value = totalSegmentRevenue.toFloat(), timestamp = segEnd))
    }

    return result
}
