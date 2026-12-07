package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.SwapHoriz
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
import com.example.data.analytics.DashboardAnalyticsEngine
import com.example.data.model.AdminStats
import com.example.data.model.CommissionRecord
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyInquiry
import com.example.data.model.PropertyWithDetails
import com.example.data.model.ReportWithDetails
import com.example.data.model.User
import com.example.data.model.VisitRequest
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import com.example.util.CurrencyFormatter

@Composable
fun AdminAnalyticsDashboard(
    adminStats: AdminStats,
    allProperties: List<PropertyWithDetails>,
    allUsers: List<User> = emptyList(),
    allVisits: List<VisitRequest> = emptyList(),
    allInquiries: List<PropertyInquiry> = emptyList(),
    contracts: List<PropertyContract> = emptyList(),
    paymentTransactions: List<PaymentTransaction> = emptyList(),
    paymentReceipts: List<PaymentReceipt> = emptyList(),
    commissions: List<CommissionRecord> = emptyList(),
    reports: List<ReportWithDetails> = emptyList(),
    modifier: Modifier = Modifier
) {
    val globalPeriods = listOf(
        ChartTimeFilter.SEVEN_DAYS,
        ChartTimeFilter.THIRTY_DAYS,
        ChartTimeFilter.THREE_MONTHS,
        ChartTimeFilter.SIX_MONTHS,
        ChartTimeFilter.ONE_YEAR,
        ChartTimeFilter.ALL
    )

    var selectedGlobalPeriod by remember { mutableStateOf(ChartTimeFilter.THIRTY_DAYS) }

    val snapshot = remember(
        allProperties,
        allUsers,
        allVisits,
        allInquiries,
        contracts,
        paymentTransactions,
        paymentReceipts,
        commissions,
        reports,
        selectedGlobalPeriod
    ) {
        DashboardAnalyticsEngine.computeAdminSnapshot(
            allProperties = allProperties,
            allUsers = allUsers,
            allVisits = allVisits,
            allInquiries = allInquiries,
            allContracts = contracts,
            allPaymentTransactions = paymentTransactions,
            allPaymentReceipts = paymentReceipts,
            allCommissions = commissions,
            reports = reports,
            periodDays = selectedGlobalPeriod.days,
            isAllTime = selectedGlobalPeriod == ChartTimeFilter.ALL
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_analytics_dashboard"),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = "Synthèse Générale de la Plateforme",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Indicateurs temps réel calculés directement depuis la base de données",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(Spacing.xxs))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 600.dp

                val confirmedTransactions = snapshot.propertyStatusCounts.rented + snapshot.propertyStatusCounts.sold

                if (isWide) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            StatCard("Total utilisateurs", "${snapshot.totalUsers}", "Comptes enregistrés", Icons.Default.Group, DesignColors.Primary, DesignColors.PrimaryContainer, Modifier.weight(1f))
                            StatCard("Biens immobiliers", "${snapshot.propertyStatusCounts.total}", "Catalogue global", Icons.Default.HomeWork, DesignColors.Secondary, DesignColors.SecondaryContainer, Modifier.weight(1f))
                            StatCard("Biens disponibles", "${snapshot.propertyStatusCounts.available}", "Publiés en ligne", Icons.Default.CheckCircle, Color(0xFF10B981), Color(0xFFD1FAE5), Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            StatCard("Loués / Vendus", "$confirmedTransactions", "${snapshot.propertyStatusCounts.rented} loués · ${snapshot.propertyStatusCounts.sold} vendus", Icons.Default.MonetizationOn, Color(0xFF8B5CF6), Color(0xFFEDE9FE), Modifier.weight(1f))
                            StatCard("Approbations pro", "${snapshot.pendingProApprovalsCount}", "Propriétaires & Agents", Icons.Default.HourglassTop, DesignColors.Warning, DesignColors.WarningContainer, Modifier.weight(1f))
                            StatCard("Demandes de visite", "${snapshot.visitStatusCounts.total}", "${snapshot.visitStatusCounts.completed} effectuées", Icons.Default.CalendarMonth, DesignColors.Secondary, DesignColors.SecondaryContainer, Modifier.weight(1f))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        StatCard("Utilisateurs", "${snapshot.totalUsers}", "Comptes", Icons.Default.Group, DesignColors.Primary, DesignColors.PrimaryContainer, Modifier.width(135.dp))
                        StatCard("Total biens", "${snapshot.propertyStatusCounts.total}", "Catalogue", Icons.Default.HomeWork, DesignColors.Secondary, DesignColors.SecondaryContainer, Modifier.width(135.dp))
                        StatCard("Disponibles", "${snapshot.propertyStatusCounts.available}", "Publiés", Icons.Default.CheckCircle, Color(0xFF10B981), Color(0xFFD1FAE5), Modifier.width(135.dp))
                        StatCard("Loués", "${snapshot.propertyStatusCounts.rented}", "En location", Icons.Default.MonetizationOn, Color(0xFF2563EB), Color(0xFFDBEAFE), Modifier.width(135.dp))
                        StatCard("Vendus", "${snapshot.propertyStatusCounts.sold}", "Cédés", Icons.Default.MonetizationOn, Color(0xFFD97706), Color(0xFFFEF3C7), Modifier.width(135.dp))
                        StatCard("Approbations", "${snapshot.pendingProApprovalsCount}", "Pro en attente", Icons.Default.HourglassTop, DesignColors.Warning, DesignColors.WarningContainer, Modifier.width(135.dp))
                        StatCard("Visites", "${snapshot.visitStatusCounts.total}", "${snapshot.visitStatusCounts.completed} faites", Icons.Default.CalendarMonth, DesignColors.Secondary, DesignColors.SecondaryContainer, Modifier.width(135.dp))
                    }
                }
            }
        }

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

        val publishedSeries = remember(snapshot.publishedPropertiesSeries) {
            snapshot.publishedPropertiesSeries.toTimePoints()
        }
        ChartContainer(
            title = "1. Évolution des biens immobiliers publiés",
            subtitle = "Annonces publiées sur la plateforme (${selectedGlobalPeriod.label})",
            icon = Icons.Default.Publish,
            isEmpty = publishedSeries.isEmpty() || publishedSeries.all { it.value == 0f },
            emptyMessage = "Aucun bien publié enregistré sur cette période."
        ) {
            InteractiveLineChart(
                points = publishedSeries,
                lineColor = Color(0xFF10B981),
                unit = "biens publiés"
            )
        }

        val catCounts = snapshot.propertyCategoryCounts
        val propertyCategorySlices = remember(catCounts) {
            listOf(
                DonutSliceData("Maisons", catCounts.houses.toFloat(), Color(0xFF059669)),
                DonutSliceData("Appartements", catCounts.apartments.toFloat(), Color(0xFF2563EB)),
                DonutSliceData("Terrains", catCounts.lands.toFloat(), Color(0xFFD97706)),
                DonutSliceData("Locaux com.", catCounts.commercial.toFloat(), Color(0xFF6366F1))
            ).filter { it.value > 0f }
        }
        ChartContainer(
            title = "2. Répartition des biens par catégorie",
            subtitle = "Maisons/Villas, Appartements/Studios, Terrains et Locaux commerciaux",
            icon = Icons.Default.Category,
            isEmpty = propertyCategorySlices.isEmpty(),
            emptyMessage = "Aucun bien répertorié dans la base."
        ) {
            InteractiveDonutChart(
                slices = propertyCategorySlices,
                centerLabel = "Biens"
            )
        }

        val statusCounts = snapshot.propertyStatusCounts
        val propertyStatusSlices = remember(statusCounts) {
            listOf(
                DonutSliceData("Disponibles", statusCounts.available.toFloat(), Color(0xFF10B981)),
                DonutSliceData("Loués", statusCounts.rented.toFloat(), Color(0xFF2563EB)),
                DonutSliceData("Vendus", statusCounts.sold.toFloat(), Color(0xFFD97706)),
                DonutSliceData("En attente", statusCounts.pending.toFloat(), Color(0xFFF59E0B)),
                DonutSliceData("Archivées", statusCounts.archivedOrDraft.toFloat(), Color(0xFF6B7280)),
                DonutSliceData("Refusées", statusCounts.rejected.toFloat(), Color(0xFFEF4444))
            ).filter { it.value > 0f }
        }
        ChartContainer(
            title = "3. Biens disponibles, loués et vendus",
            subtitle = "${statusCounts.available} disponibles · ${statusCounts.rented} loués · ${statusCounts.sold} vendus",
            icon = Icons.Default.PieChart,
            isEmpty = propertyStatusSlices.isEmpty(),
            emptyMessage = "Aucune annonce disponible en base."
        ) {
            InteractiveDonutChart(
                slices = propertyStatusSlices,
                centerLabel = "Statuts"
            )
        }

        val registrationPoints = remember(snapshot.registrationSeries) {
            snapshot.registrationSeries.toTimePoints()
        }
        ChartContainer(
            title = "4. Évolution des inscriptions",
            subtitle = "Nouveaux utilisateurs enregistrés (${selectedGlobalPeriod.label})",
            icon = Icons.AutoMirrored.Filled.ShowChart,
            isEmpty = registrationPoints.isEmpty() || registrationPoints.all { it.value == 0f },
            emptyMessage = "Aucune inscription enregistrée sur cette période."
        ) {
            InteractiveLineChart(
                points = registrationPoints,
                lineColor = Color(0xFF7C3AED),
                unit = "utilisateurs"
            )
        }

        val userRolesBars = remember(snapshot) {
            listOf(
                BarItemData("USER", snapshot.regularUsersCount.toFloat(), "${snapshot.regularUsersCount}", Color(0xFF3B82F6)),
                BarItemData("Proprios", snapshot.ownersCount.toFloat(), "${snapshot.ownersCount} (${snapshot.approvedOwnersCount} actifs)", Color(0xFF10B981)),
                BarItemData("Agents", snapshot.agentsCount.toFloat(), "${snapshot.agentsCount} (${snapshot.approvedAgentsCount} actifs)", Color(0xFFF59E0B)),
                BarItemData("ADMIN", snapshot.adminsCount.toFloat(), "${snapshot.adminsCount}", Color(0xFFEF4444))
            )
        }
        ChartContainer(
            title = "5. Statistiques des propriétaires & agents",
            subtitle = "Répartition par rôle et comptes professionnels validés (${snapshot.pendingProApprovalsCount} en attente)",
            icon = Icons.Default.SupervisorAccount,
            isEmpty = snapshot.totalUsers == 0,
            emptyMessage = "Aucun utilisateur trouvé en base."
        ) {
            InteractiveBarChart(bars = userRolesBars)
        }

        val leaders = remember(snapshot.topProfessionals) {
            snapshot.topProfessionals.take(5).map { perf ->
                PerformanceLeader(
                    name = perf.user.fullName,
                    roleLabel = if (perf.user.role == com.example.data.model.UserRole.AGENT) "Agent" else "Propriétaire",
                    propertiesCount = perf.propertiesCount,
                    requestsCount = perf.requestsCount,
                    email = perf.user.email,
                    photoUrl = perf.user.photoUrl
                )
            }
        }
        ChartContainer(
            title = "6. Activité des propriétaires & agents",
            subtitle = "Classement réel selon les annonces gérées et demandes reçues",
            icon = Icons.Default.Leaderboard,
            isEmpty = leaders.isEmpty(),
            emptyMessage = "Aucun propriétaire ou agent enregistré."
        ) {
            PerformanceLeaderboard(leaders = leaders)
        }

        val transactionPoints = remember(snapshot.transactionsSeries) {
            snapshot.transactionsSeries.toTimePoints()
        }
        ChartContainer(
            title = "7. Évolution des transactions immobilières",
            subtitle = "Contrats, ventes et locations finalisés (${selectedGlobalPeriod.label})",
            icon = Icons.Default.SwapHoriz,
            isEmpty = transactionPoints.isEmpty() || transactionPoints.all { it.value == 0f },
            emptyMessage = "Aucune transaction immobilière réalisée sur cette période."
        ) {
            InteractiveLineChart(
                points = transactionPoints,
                lineColor = Color(0xFF0284C7),
                unit = "transactions"
            )
        }

        val salesVsRentalsBars = remember(snapshot.confirmedRentalsInPeriod, snapshot.confirmedSalesInPeriod) {
            listOf(
                BarItemData(
                    label = "Locations réalisées",
                    value = snapshot.confirmedRentalsInPeriod.toFloat(),
                    formattedValue = "${snapshot.confirmedRentalsInPeriod} loués",
                    color = Color(0xFF0284C7)
                ),
                BarItemData(
                    label = "Ventes réalisées",
                    value = snapshot.confirmedSalesInPeriod.toFloat(),
                    formattedValue = "${snapshot.confirmedSalesInPeriod} vendus",
                    color = Color(0xFF10B981)
                )
            )
        }
        ChartContainer(
            title = "8. Comparaison des ventes et locations",
            subtitle = "Transactions réellement confirmées sur la période (${selectedGlobalPeriod.label})",
            icon = Icons.Default.BarChart,
            isEmpty = snapshot.confirmedRentalsInPeriod == 0 && snapshot.confirmedSalesInPeriod == 0,
            emptyMessage = "Aucune vente ou location confirmée pour la période sélectionnée."
        ) {
            InteractiveBarChart(bars = salesVsRentalsBars)
        }

        val visitStatusBars = remember(snapshot.visitStatusCounts) {
            val vc = snapshot.visitStatusCounts
            listOf(
                BarItemData("En attente", vc.pending.toFloat(), "${vc.pending}", Color(0xFFF59E0B)),
                BarItemData("Confirmées", vc.accepted.toFloat(), "${vc.accepted}", Color(0xFF0284C7)),
                BarItemData("Effectuées", vc.completed.toFloat(), "${vc.completed}", Color(0xFF10B981)),
                BarItemData("Annul./Ref.", vc.declinedOrCancelled.toFloat(), "${vc.declinedOrCancelled}", Color(0xFFEF4444))
            )
        }
        val visitPoints = remember(snapshot.visitsSeries) {
            snapshot.visitsSeries.toTimePoints()
        }
        ChartContainer(
            title = "9. Statistiques des demandes de visite",
            subtitle = "Total : ${snapshot.visitStatusCounts.total} demandes (${selectedGlobalPeriod.label})",
            icon = Icons.Default.CalendarMonth,
            isEmpty = snapshot.visitStatusCounts.total == 0,
            emptyMessage = "Aucune demande de visite enregistrée en base."
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                InteractiveBarChart(bars = visitStatusBars)
                if (visitPoints.any { it.value > 0f }) {
                    InteractiveLineChart(
                        points = visitPoints,
                        lineColor = Color(0xFF8B5CF6),
                        unit = "visites"
                    )
                }
            }
        }

        val revenuePoints = remember(snapshot.revenueSeries) {
            snapshot.revenueSeries.toTimePoints()
        }
        ChartContainer(
            title = "10. Évolution des revenus confirmés",
            subtitle = if (snapshot.totalRevenueInPeriodMga > 0) {
                "Total période : ${CurrencyFormatter.formatAriary(snapshot.totalRevenueInPeriodMga)}"
            } else {
                "Revenus issus des paiements confirmés, contrats et transactions"
            },
            icon = Icons.Default.MonetizationOn,
            isEmpty = revenuePoints.isEmpty() || revenuePoints.all { it.value == 0f },
            emptyMessage = "Aucun revenu confirmé enregistré sur cette période."
        ) {
            InteractiveLineChart(
                points = revenuePoints,
                lineColor = Color(0xFF059669),
                unit = "Ar",
                valueFormatter = { CurrencyFormatter.formatAriary(it.toDouble()) }
            )
        }

        val commissionPoints = remember(snapshot.commissionsSeries) {
            snapshot.commissionsSeries.toTimePoints()
        }
        val cs = snapshot.commissionSummary
        ChartContainer(
            title = "11. Évolution des commissions (MGA)",
            subtitle = if (cs.count > 0) {
                "Brut : ${CurrencyFormatter.formatAriary(cs.totalGrossMga)} · Plateforme : ${CurrencyFormatter.formatAriary(cs.totalPlatformMga)}"
            } else {
                "Suivi des commissions calculées, validées et versées"
            },
            icon = Icons.Default.MonetizationOn,
            isEmpty = commissionPoints.isEmpty() || commissionPoints.all { it.value == 0f },
            emptyMessage = "Aucune commission enregistrée sur cette période."
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                InteractiveLineChart(
                    points = commissionPoints,
                    lineColor = Color(0xFFD97706),
                    unit = "Ar",
                    valueFormatter = { CurrencyFormatter.formatAriary(it.toDouble()) }
                )
                InteractiveBarChart(
                    bars = listOf(
                        BarItemData(
                            label = "Calculées",
                            value = cs.calculatedMga.toFloat(),
                            formattedValue = CurrencyFormatter.formatAriary(cs.calculatedMga),
                            color = Color(0xFFF59E0B)
                        ),
                        BarItemData(
                            label = "Validées",
                            value = cs.validatedMga.toFloat(),
                            formattedValue = CurrencyFormatter.formatAriary(cs.validatedMga),
                            color = Color(0xFF0284C7)
                        ),
                        BarItemData(
                            label = "Versées",
                            value = cs.paidMga.toFloat(),
                            formattedValue = CurrencyFormatter.formatAriary(cs.paidMga),
                            color = Color(0xFF10B981)
                        )
                    )
                )
            }
        }
    }
}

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
