package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.data.model.OwnerStats
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyInquiryWithDetails
import com.example.data.model.PropertyWithDetails
import com.example.data.model.RentSchedule
import com.example.data.model.VisitRequestWithDetails
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import com.example.util.CurrencyFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerDashboardAnalytics(
    ownerStats: OwnerStats,
    myProperties: List<PropertyWithDetails>,
    inquiries: List<PropertyInquiryWithDetails>,
    visits: List<VisitRequestWithDetails>,
    contracts: List<PropertyContract> = emptyList(),
    rentSchedules: List<RentSchedule> = emptyList(),
    paymentTransactions: List<PaymentTransaction> = emptyList(),
    paymentReceipts: List<PaymentReceipt> = emptyList(),
    currentOwnerId: Long? = null,
    modifier: Modifier = Modifier
) {
    val periods = listOf(ChartTimeFilter.DAY, ChartTimeFilter.WEEK, ChartTimeFilter.MONTH, ChartTimeFilter.ALL)
    var periodListings by remember { mutableStateOf(ChartTimeFilter.ALL) }
    var periodInquiries by remember { mutableStateOf(ChartTimeFilter.ALL) }
    var periodVisits by remember { mutableStateOf(ChartTimeFilter.ALL) }
    var periodFinance by remember { mutableStateOf(ChartTimeFilter.ALL) }

    val resolvedOwnerId = currentOwnerId
        ?: myProperties.firstOrNull()?.property?.ownerId
        ?: contracts.firstOrNull()?.ownerId
        ?: rentSchedules.firstOrNull()?.ownerId
        ?: 0L

    val snapshot = remember(
        resolvedOwnerId,
        myProperties,
        inquiries,
        visits,
        contracts,
        rentSchedules,
        paymentTransactions,
        paymentReceipts,
        periodListings,
        periodInquiries,
        periodVisits,
        periodFinance
    ) {
        DashboardAnalyticsEngine.computeOwnerSnapshot(
            ownerId = resolvedOwnerId,
            myProperties = myProperties,
            inquiries = inquiries,
            visits = visits,
            contracts = contracts,
            rentSchedules = rentSchedules,
            paymentTransactions = paymentTransactions,
            paymentReceipts = paymentReceipts,
            periodListingsDays = periodListings.days,
            isAllListings = periodListings == ChartTimeFilter.ALL,
            periodInquiriesDays = periodInquiries.days,
            isAllInquiries = periodInquiries == ChartTimeFilter.ALL,
            periodVisitsDays = periodVisits.days,
            isAllVisits = periodVisits == ChartTimeFilter.ALL,
            periodFinanceDays = periodFinance.days,
            isAllFinance = periodFinance == ChartTimeFilter.ALL
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("owner_analytics_dashboard"),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Text(
            text = "Indicateurs de Performance Propriétaire",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            maxItemsInEachRow = 2
        ) {
            val itemWidth = Modifier.weight(1f)
            val propStatus = snapshot.propertyStatusCounts
            val vc = snapshot.visitStatusCounts

            OwnerStatCard(
                title = "Total de mes biens",
                value = "${propStatus.total}",
                icon = Icons.Default.Apartment,
                color = DesignColors.Primary,
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Biens disponibles",
                value = "${propStatus.available}",
                icon = Icons.Default.CheckCircle,
                color = DesignColors.Success,
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Biens loués / vendus",
                value = "${propStatus.rented} / ${propStatus.sold}",
                icon = Icons.Default.HomeWork,
                color = Color(0xFF2563EB),
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "En attente modération",
                value = "${propStatus.pending}",
                icon = Icons.Default.HourglassTop,
                color = DesignColors.Warning,
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Visites demandées",
                value = "${vc.total}",
                icon = Icons.Default.CalendarMonth,
                color = Color(0xFF8B5CF6),
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Contrats actifs / clos",
                value = "${snapshot.activeContractsCount} / ${snapshot.completedContractsCount}",
                icon = Icons.Default.SwapHoriz,
                color = Color(0xFF0284C7),
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Revenus encaissés",
                value = CurrencyFormatter.formatAriary(snapshot.totalCollectedIncomeMga),
                icon = Icons.Default.AccountBalanceWallet,
                color = Color(0xFF059669),
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Loyers à percevoir",
                value = CurrencyFormatter.formatAriary(snapshot.pendingSchedulesAmountMga),
                icon = Icons.Default.EventNote,
                color = Color(0xFFF59E0B),
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Demandes acceptées",
                value = "${snapshot.acceptedInquiriesCount}",
                icon = Icons.Default.CheckCircleOutline,
                color = Color(0xFF059669),
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Demandes refusées",
                value = "${snapshot.rejectedInquiriesCount}",
                icon = Icons.Default.Clear,
                color = Color(0xFFDC2626),
                modifier = itemWidth
            )
        }

        Spacer(modifier = Modifier.height(Spacing.xs))

        Text(
            text = "Analyses & Graphiques Décisionnels Personnels",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        val propStatus = snapshot.propertyStatusCounts
        val ownerStatusSlices = remember(propStatus) {
            listOf(
                DonutSliceData("Disponibles", propStatus.available.toFloat(), Color(0xFF10B981)),
                DonutSliceData("Loués", propStatus.rented.toFloat(), Color(0xFF2563EB)),
                DonutSliceData("Vendus", propStatus.sold.toFloat(), Color(0xFFD97706)),
                DonutSliceData("En attente", propStatus.pending.toFloat(), Color(0xFFF59E0B)),
                DonutSliceData("Refusées", propStatus.rejected.toFloat(), Color(0xFFEF4444)),
                DonutSliceData("Archivées", propStatus.archivedOrDraft.toFloat(), Color(0xFF6B7280))
            ).filter { it.value > 0f }
        }
        ChartContainer(
            title = "1. Répartition : disponibles, loués et vendus",
            subtitle = "${propStatus.available} disponibles · ${propStatus.rented} loués · ${propStatus.sold} vendus",
            icon = Icons.Default.PieChart,
            isEmpty = ownerStatusSlices.isEmpty(),
            emptyMessage = "Aucun bien enregistré dans votre espace."
        ) {
            InteractiveDonutChart(slices = ownerStatusSlices, centerLabel = "Biens")
        }

        val listingPoints = remember(snapshot.listingsSeries) { snapshot.listingsSeries.toTimePoints() }
        ChartContainer(
            title = "2. Évolution de mes annonces immobilières",
            subtitle = "Annonces créées et publiées dans votre patrimoine",
            icon = Icons.Default.Publish,
            periods = periods,
            selectedPeriod = periodListings,
            onPeriodSelected = { periodListings = it },
            isEmpty = listingPoints.isEmpty() || listingPoints.all { it.value == 0f },
            emptyMessage = "Aucune annonce enregistrée sur cette période."
        ) {
            InteractiveLineChart(
                points = listingPoints,
                lineColor = Color(0xFF10B981),
                unit = "annonces"
            )
        }

        val catCounts = snapshot.propertyCategoryCounts
        val ownerTypeSlices = remember(catCounts) {
            listOf(
                DonutSliceData("Appartements", catCounts.apartments.toFloat(), Color(0xFF2563EB)),
                DonutSliceData("Maisons/Villas", catCounts.houses.toFloat(), Color(0xFF059669)),
                DonutSliceData("Terrains", catCounts.lands.toFloat(), Color(0xFFD97706)),
                DonutSliceData("Commerce", catCounts.commercial.toFloat(), Color(0xFF7C3AED))
            ).filter { it.value > 0f }
        }
        ChartContainer(
            title = "3. Mes biens par catégorie",
            subtitle = "Typologie de votre patrimoine immobilier",
            icon = Icons.Default.Category,
            isEmpty = ownerTypeSlices.isEmpty(),
            emptyMessage = "Aucun bien répertorié."
        ) {
            InteractiveDonutChart(slices = ownerTypeSlices, centerLabel = "Total")
        }

        val ownerTxBars = remember(snapshot.rentPropertiesCount, snapshot.salePropertiesCount) {
            listOf(
                BarItemData("Location", snapshot.rentPropertiesCount.toFloat(), "${snapshot.rentPropertiesCount} biens", Color(0xFF0284C7)),
                BarItemData("Vente", snapshot.salePropertiesCount.toFloat(), "${snapshot.salePropertiesCount} biens", Color(0xFF10B981))
            )
        }
        ChartContainer(
            title = "4. Mes biens en location et en vente",
            subtitle = "Proportion entre biens à louer et biens à vendre",
            icon = Icons.Default.HomeWork,
            isEmpty = snapshot.propertyStatusCounts.total == 0,
            emptyMessage = "Aucune annonce enregistrée."
        ) {
            InteractiveBarChart(bars = ownerTxBars)
        }

        val vc = snapshot.visitStatusCounts
        val visitPoints = remember(snapshot.visitsSeries) { snapshot.visitsSeries.toTimePoints() }
        val visitStatusBars = remember(vc) {
            listOf(
                BarItemData("En attente", vc.pending.toFloat(), "${vc.pending}", Color(0xFFF59E0B)),
                BarItemData("Confirmées", vc.accepted.toFloat(), "${vc.accepted}", Color(0xFF0284C7)),
                BarItemData("Effectuées", vc.completed.toFloat(), "${vc.completed}", Color(0xFF10B981)),
                BarItemData("Annul./Ref.", vc.declinedOrCancelled.toFloat(), "${vc.declinedOrCancelled}", Color(0xFFEF4444))
            )
        }
        ChartContainer(
            title = "5. Demandes de visite reçues",
            subtitle = "Total : ${vc.total} visites (${vc.completed} effectuées · ${vc.pending} en attente)",
            icon = Icons.Default.CalendarMonth,
            periods = periods,
            selectedPeriod = periodVisits,
            onPeriodSelected = { periodVisits = it },
            isEmpty = vc.total == 0,
            emptyMessage = "Aucune demande de visite reçue pour vos biens."
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                InteractiveBarChart(bars = visitStatusBars)
                if (visitPoints.any { it.value > 0f }) {
                    InteractiveLineChart(
                        points = visitPoints,
                        lineColor = Color(0xFFF59E0B),
                        unit = "visites"
                    )
                }
            }
        }

        val rentalAndSalesPoints = remember(snapshot.rentalsAndSalesSeries) {
            snapshot.rentalsAndSalesSeries.toTimePoints()
        }
        ChartContainer(
            title = "6. Évolution des locations et ventes",
            subtitle = "${snapshot.realizedRentalsCount} locations · ${snapshot.realizedSalesCount} ventes réalisées",
            icon = Icons.Default.SwapHoriz,
            periods = periods,
            selectedPeriod = periodFinance,
            onPeriodSelected = { periodFinance = it },
            isEmpty = (rentalAndSalesPoints.isEmpty() || rentalAndSalesPoints.all { it.value == 0f }) &&
                snapshot.realizedRentalsCount == 0 && snapshot.realizedSalesCount == 0,
            emptyMessage = "Aucune location ni vente finalisée sur cette période."
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (rentalAndSalesPoints.any { it.value > 0f }) {
                    InteractiveLineChart(
                        points = rentalAndSalesPoints,
                        lineColor = Color(0xFF0284C7),
                        unit = "opérations"
                    )
                }
                InteractiveBarChart(
                    bars = listOf(
                        BarItemData("Locations", snapshot.realizedRentalsCount.toFloat(), "${snapshot.realizedRentalsCount} loués", Color(0xFF2563EB)),
                        BarItemData("Ventes", snapshot.realizedSalesCount.toFloat(), "${snapshot.realizedSalesCount} vendus", Color(0xFF10B981))
                    )
                )
            }
        }

        val paymentPoints = remember(snapshot.paymentHistorySeries) {
            snapshot.paymentHistorySeries.toTimePoints()
        }
        val totalSchedules = snapshot.paidSchedulesCount + snapshot.dueSchedulesCount +
            snapshot.lateSchedulesCount + snapshot.pendingValidationSchedulesCount + snapshot.upcomingSchedulesCount
        ChartContainer(
            title = "7. Historique des paiements & revenus locatifs",
            subtitle = "Encaissés : ${CurrencyFormatter.formatAriary(snapshot.totalCollectedIncomeMga)} · À percevoir : ${CurrencyFormatter.formatAriary(snapshot.pendingSchedulesAmountMga)}",
            icon = Icons.Default.AccountBalanceWallet,
            periods = periods,
            selectedPeriod = periodFinance,
            onPeriodSelected = { periodFinance = it },
            isEmpty = (paymentPoints.isEmpty() || paymentPoints.all { it.value == 0f }) && totalSchedules == 0,
            emptyMessage = "Aucun paiement ni échéance locative enregistré."
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (paymentPoints.any { it.value > 0f }) {
                    InteractiveLineChart(
                        points = paymentPoints,
                        lineColor = Color(0xFF059669),
                        unit = "Ar",
                        valueFormatter = { CurrencyFormatter.formatAriary(it.toDouble()) }
                    )
                }
                if (totalSchedules > 0) {
                    InteractiveBarChart(
                        bars = listOf(
                            BarItemData("Payées", snapshot.paidSchedulesCount.toFloat(), "${snapshot.paidSchedulesCount}", Color(0xFF10B981)),
                            BarItemData("Dues", snapshot.dueSchedulesCount.toFloat(), "${snapshot.dueSchedulesCount}", Color(0xFF0284C7)),
                            BarItemData("En retard", snapshot.lateSchedulesCount.toFloat(), "${snapshot.lateSchedulesCount}", Color(0xFFEF4444)),
                            BarItemData("À valider", snapshot.pendingValidationSchedulesCount.toFloat(), "${snapshot.pendingValidationSchedulesCount}", Color(0xFFF59E0B))
                        )
                    )
                }
            }
        }

        val inqPoints = remember(snapshot.inquiriesSeries) { snapshot.inquiriesSeries.toTimePoints() }
        val ownerDecisionsBars = remember(snapshot) {
            listOf(
                BarItemData("En attente", snapshot.pendingInquiriesCount.toFloat(), "${snapshot.pendingInquiriesCount} en cours", Color(0xFFF59E0B)),
                BarItemData("Acceptées", snapshot.acceptedInquiriesCount.toFloat(), "${snapshot.acceptedInquiriesCount} validées", Color(0xFF10B981)),
                BarItemData("Refusées", snapshot.rejectedInquiriesCount.toFloat(), "${snapshot.rejectedInquiriesCount} refusées", Color(0xFFEF4444))
            )
        }
        ChartContainer(
            title = "8. Statistiques des transactions & candidatures",
            subtitle = "${snapshot.activeContractsCount} contrats actifs · ${snapshot.completedContractsCount} clos · ${snapshot.rentalInquiriesCount + snapshot.purchaseInquiriesCount} dossiers",
            icon = Icons.Default.QuestionAnswer,
            periods = periods,
            selectedPeriod = periodInquiries,
            onPeriodSelected = { periodInquiries = it },
            isEmpty = snapshot.rentalInquiriesCount == 0 && snapshot.purchaseInquiriesCount == 0 && snapshot.activeContractsCount == 0 && snapshot.completedContractsCount == 0,
            emptyMessage = "Aucune candidature ni transaction enregistrée pour l'instant."
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                InteractiveBarChart(bars = ownerDecisionsBars)
                if (inqPoints.any { it.value > 0f }) {
                    InteractiveLineChart(
                        points = inqPoints,
                        lineColor = Color(0xFF0284C7),
                        unit = "demandes"
                    )
                }
            }
        }

        val ownerPriceBrackets = remember(myProperties) { computeOwnerPriceBrackets(myProperties) }
        ChartContainer(
            title = "9. Distribution des prix de mes biens",
            subtitle = "Répartition tarifaire de vos annonces actuelles",
            icon = Icons.Default.MonetizationOn,
            isEmpty = myProperties.isEmpty(),
            emptyMessage = "Aucun bien répertorié."
        ) {
            PriceDistributionChart(brackets = ownerPriceBrackets, color = DesignColors.Primary)
        }
    }
}

@Composable
fun OwnerStatCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = modifier
            .border(BorderWidth.hairline, color.copy(alpha = 0.22f), RoundedCornerShape(CornerRadius.lg))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(CornerRadius.sm),
                color = color.copy(alpha = 0.12f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(IconSize.lg))
                }
            }
            Spacer(modifier = Modifier.width(Spacing.sm))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

private fun computeOwnerPriceBrackets(properties: List<PropertyWithDetails>): List<Pair<String, Int>> {
    val b1 = properties.count { it.property.price < 2_000_000.0 }
    val b2 = properties.count { it.property.price >= 2_000_000.0 && it.property.price < 5_000_000.0 }
    val b3 = properties.count { it.property.price >= 5_000_000.0 && it.property.price < 100_000_000.0 }
    val b4 = properties.count { it.property.price >= 100_000_000.0 && it.property.price <= 400_000_000.0 }
    val b5 = properties.count { it.property.price > 400_000_000.0 }

    return listOf(
        "< 2 M Ar" to b1,
        "2 M - 5 M Ar" to b2,
        "5 M - 100 M Ar" to b3,
        "100 M - 400 M Ar" to b4,
        "> 400 M Ar" to b5
    )
}
