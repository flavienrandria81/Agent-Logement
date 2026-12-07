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
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TaskAlt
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
import com.example.data.model.Agency
import com.example.data.model.AgentStats
import com.example.data.model.CommissionRecord
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyInquiryWithDetails
import com.example.data.model.PropertyWithDetails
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
fun AgentDashboardAnalytics(
    agentStats: AgentStats,
    managedProperties: List<PropertyWithDetails>,
    inquiries: List<PropertyInquiryWithDetails>,
    visits: List<VisitRequestWithDetails>,
    contracts: List<PropertyContract> = emptyList(),
    paymentTransactions: List<PaymentTransaction> = emptyList(),
    paymentReceipts: List<PaymentReceipt> = emptyList(),
    commissions: List<CommissionRecord> = emptyList(),
    agency: Agency? = null,
    currentAgentId: Long? = null,
    modifier: Modifier = Modifier
) {
    val periods = listOf(ChartTimeFilter.DAY, ChartTimeFilter.WEEK, ChartTimeFilter.MONTH, ChartTimeFilter.ALL)
    var periodInquiries by remember { mutableStateOf(ChartTimeFilter.ALL) }
    var periodVisits by remember { mutableStateOf(ChartTimeFilter.ALL) }
    var periodPublishes by remember { mutableStateOf(ChartTimeFilter.ALL) }
    var periodFinance by remember { mutableStateOf(ChartTimeFilter.ALL) }

    val resolvedAgentId = currentAgentId
        ?: managedProperties.firstNotNullOfOrNull { it.property.managedByAgentId }
        ?: contracts.firstNotNullOfOrNull { it.agentId }
        ?: commissions.firstOrNull()?.agentId
        ?: 0L

    val snapshot = remember(
        resolvedAgentId,
        managedProperties,
        inquiries,
        visits,
        contracts,
        paymentTransactions,
        paymentReceipts,
        commissions,
        periodInquiries,
        periodVisits,
        periodPublishes,
        periodFinance
    ) {
        DashboardAnalyticsEngine.computeAgentSnapshot(
            agentId = resolvedAgentId,
            managedProperties = managedProperties,
            inquiries = inquiries,
            visits = visits,
            contracts = contracts,
            paymentTransactions = paymentTransactions,
            paymentReceipts = paymentReceipts,
            commissions = commissions,
            periodInquiriesDays = periodInquiries.days,
            isAllInquiries = periodInquiries == ChartTimeFilter.ALL,
            periodVisitsDays = periodVisits.days,
            isAllVisits = periodVisits == ChartTimeFilter.ALL,
            periodPublishesDays = periodPublishes.days,
            isAllPublishes = periodPublishes == ChartTimeFilter.ALL,
            periodFinanceDays = periodFinance.days,
            isAllFinance = periodFinance == ChartTimeFilter.ALL
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("agent_analytics_dashboard"),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        if (agency != null) {
            Card(
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.sm),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Business, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(IconSize.lg))
                        }
                    }
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Column {
                        Text(agency.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(agency.address, fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                    }
                }
            }
        }

        Text(
            text = "Indicateurs d'Activité Mandataire",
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

            AgentStatCard(
                title = "Biens gérés",
                value = "${propStatus.total}",
                icon = Icons.Default.SupportAgent,
                color = DesignColors.Primary,
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Biens disponibles",
                value = "${propStatus.available}",
                icon = Icons.Default.CheckCircle,
                color = DesignColors.Success,
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Biens loués / vendus",
                value = "${propStatus.rented} / ${propStatus.sold}",
                icon = Icons.Default.HomeWork,
                color = Color(0xFF2563EB),
                modifier = itemWidth
            )
            AgentStatCard(
                title = "En attente modération",
                value = "${propStatus.pending}",
                icon = Icons.Default.HourglassTop,
                color = DesignColors.Warning,
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Visites reçues",
                value = "${vc.total}",
                icon = Icons.Default.CalendarMonth,
                color = Color(0xFF8B5CF6),
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Visites effectuées",
                value = "${vc.completed}",
                icon = Icons.Default.TaskAlt,
                color = Color(0xFF059669),
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Visites en attente",
                value = "${vc.activeScheduled}",
                icon = Icons.Default.PendingActions,
                color = Color(0xFFF59E0B),
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Transactions réalisées",
                value = "${snapshot.realizedRentalsCount + snapshot.realizedSalesCount}",
                icon = Icons.Default.SwapHoriz,
                color = Color(0xFF0284C7),
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Commissions agent",
                value = CurrencyFormatter.formatAriary(snapshot.commissionSummary.totalAgentMga),
                icon = Icons.Default.MonetizationOn,
                color = Color(0xFFD97706),
                modifier = itemWidth
            )
            val totalInqs = snapshot.assignedInquiriesCount
            val conversionRate = if (totalInqs > 0) ((snapshot.processedInquiriesCount.toFloat() / totalInqs) * 100).toInt() else 0
            AgentStatCard(
                title = "Taux de traitement",
                value = "$conversionRate %",
                icon = Icons.Default.CheckCircleOutline,
                color = Color(0xFF6366F1),
                modifier = itemWidth
            )
        }

        Spacer(modifier = Modifier.height(Spacing.xs))

        Text(
            text = "Graphiques de Pilotage de l'Agence",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        val propStatus = snapshot.propertyStatusCounts
        val agentStatusSlices = remember(propStatus) {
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
            title = "1. Biens disponibles, loués et vendus",
            subtitle = "${propStatus.available} disponibles · ${propStatus.rented} loués · ${propStatus.sold} vendus",
            icon = Icons.Default.PieChart,
            isEmpty = agentStatusSlices.isEmpty(),
            emptyMessage = "Aucun mandat attribué à cet agent."
        ) {
            InteractiveDonutChart(slices = agentStatusSlices, centerLabel = "Mandats")
        }

        val pubPoints = remember(snapshot.publishedSeries) { snapshot.publishedSeries.toTimePoints() }
        ChartContainer(
            title = "2. Évolution des publications",
            subtitle = "Croissance du catalogue d'annonces publiées par l'agent",
            icon = Icons.Default.CheckCircle,
            periods = periods,
            selectedPeriod = periodPublishes,
            onPeriodSelected = { periodPublishes = it },
            isEmpty = pubPoints.isEmpty() || pubPoints.all { it.value == 0f },
            emptyMessage = "Aucun mandat publié sur cette période."
        ) {
            InteractiveLineChart(
                points = pubPoints,
                lineColor = Color(0xFF059669),
                unit = "mandats"
            )
        }

        val catCounts = snapshot.propertyCategoryCounts
        val agentTypeSlices = remember(catCounts) {
            listOf(
                DonutSliceData("Appartements", catCounts.apartments.toFloat(), Color(0xFF2563EB)),
                DonutSliceData("Maisons/Villas", catCounts.houses.toFloat(), Color(0xFF059669)),
                DonutSliceData("Terrains", catCounts.lands.toFloat(), Color(0xFFD97706)),
                DonutSliceData("Commerces", catCounts.commercial.toFloat(), Color(0xFF7C3AED))
            ).filter { it.value > 0f }
        }
        ChartContainer(
            title = "3. Typologie des mandats",
            subtitle = "Catégories de biens gérés dans le portefeuille agence",
            icon = Icons.Default.Category,
            isEmpty = agentTypeSlices.isEmpty(),
            emptyMessage = "Aucun bien répertorié."
        ) {
            InteractiveDonutChart(slices = agentTypeSlices, centerLabel = "Total")
        }

        val agentTxBars = remember(snapshot.rentMandatesCount, snapshot.saleMandatesCount) {
            listOf(
                BarItemData("Location", snapshot.rentMandatesCount.toFloat(), "${snapshot.rentMandatesCount} mandats", Color(0xFF0284C7)),
                BarItemData("Vente", snapshot.saleMandatesCount.toFloat(), "${snapshot.saleMandatesCount} mandats", Color(0xFF10B981))
            )
        }
        ChartContainer(
            title = "4. Mandats en location et en vente",
            subtitle = "Rapport entre mandats de gestion locative et mandats de transaction",
            icon = Icons.Default.HomeWork,
            isEmpty = snapshot.propertyStatusCounts.total == 0,
            emptyMessage = "Aucun mandat enregistré."
        ) {
            InteractiveBarChart(bars = agentTxBars)
        }

        val vc = snapshot.visitStatusCounts
        val visitStatusBars = remember(vc) {
            listOf(
                BarItemData("En attente", vc.pending.toFloat(), "${vc.pending}", Color(0xFFF59E0B)),
                BarItemData("Planifiées", vc.accepted.toFloat(), "${vc.accepted}", Color(0xFF0284C7)),
                BarItemData("Effectuées", vc.completed.toFloat(), "${vc.completed}", Color(0xFF10B981)),
                BarItemData("Annul./Ref.", vc.declinedOrCancelled.toFloat(), "${vc.declinedOrCancelled}", Color(0xFFEF4444))
            )
        }
        val visitPoints = remember(snapshot.visitsSeries) { snapshot.visitsSeries.toTimePoints() }
        ChartContainer(
            title = "5. Visites reçues, effectuées et en attente",
            subtitle = "Total : ${vc.total} visites (${vc.completed} effectuées · ${vc.activeScheduled} en attente)",
            icon = Icons.Default.CalendarMonth,
            periods = periods,
            selectedPeriod = periodVisits,
            onPeriodSelected = { periodVisits = it },
            isEmpty = vc.total == 0,
            emptyMessage = "Aucune visite enregistrée pour vos mandats."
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

        val inqPoints = remember(snapshot.inquiriesSeries) { snapshot.inquiriesSeries.toTimePoints() }
        ChartContainer(
            title = "6. Demandes reçues par période",
            subtitle = "Flux entrant des dossiers locataires et propositions d'acquéreurs",
            icon = Icons.AutoMirrored.Filled.ShowChart,
            periods = periods,
            selectedPeriod = periodInquiries,
            onPeriodSelected = { periodInquiries = it },
            isEmpty = inqPoints.isEmpty() || inqPoints.all { it.value == 0f },
            emptyMessage = "Aucune demande reçue sur cette période."
        ) {
            InteractiveLineChart(
                points = inqPoints,
                lineColor = Color(0xFF0284C7),
                unit = "demandes"
            )
        }

        val agentDecisionsBars = remember(snapshot) {
            listOf(
                BarItemData("À traiter", snapshot.pendingInquiriesCount.toFloat(), "${snapshot.pendingInquiriesCount} dossiers", Color(0xFFF59E0B)),
                BarItemData("Acceptées", snapshot.acceptedInquiriesCount.toFloat(), "${snapshot.acceptedInquiriesCount} validées", Color(0xFF10B981)),
                BarItemData("Refusées", snapshot.rejectedInquiriesCount.toFloat(), "${snapshot.rejectedInquiriesCount} classées", Color(0xFFEF4444))
            )
        }
        ChartContainer(
            title = "7. Demandes en attente, acceptées et refusées",
            subtitle = "Statut d'instruction des candidatures confiées à l'agent",
            icon = Icons.Default.QuestionAnswer,
            isEmpty = snapshot.assignedInquiriesCount == 0,
            emptyMessage = "Aucun dossier attribué."
        ) {
            InteractiveBarChart(bars = agentDecisionsBars)
        }

        val realizedTxPoints = remember(snapshot.realizedTransactionsSeries) {
            snapshot.realizedTransactionsSeries.toTimePoints()
        }
        ChartContainer(
            title = "8. Évolution des transactions réalisées",
            subtitle = "${snapshot.realizedRentalsCount} locations · ${snapshot.realizedSalesCount} ventes (Volume : ${CurrencyFormatter.formatAriary(snapshot.totalRealizedTransactionVolumeMga)})",
            icon = Icons.Default.SwapHoriz,
            periods = periods,
            selectedPeriod = periodFinance,
            onPeriodSelected = { periodFinance = it },
            isEmpty = realizedTxPoints.isEmpty() || realizedTxPoints.all { it.value == 0f },
            emptyMessage = "Aucune transaction réalisée enregistrée sur cette période."
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                InteractiveLineChart(
                    points = realizedTxPoints,
                    lineColor = Color(0xFF0284C7),
                    unit = "transactions"
                )
                InteractiveBarChart(
                    bars = listOf(
                        BarItemData("Locations", snapshot.realizedRentalsCount.toFloat(), "${snapshot.realizedRentalsCount} réalisées", Color(0xFF0284C7)),
                        BarItemData("Ventes", snapshot.realizedSalesCount.toFloat(), "${snapshot.realizedSalesCount} réalisées", Color(0xFF10B981))
                    )
                )
            }
        }

        val commPoints = remember(snapshot.commissionsSeries) { snapshot.commissionsSeries.toTimePoints() }
        val cs = snapshot.commissionSummary
        ChartContainer(
            title = "9. Revenus et commissions générés",
            subtitle = if (cs.count > 0 || snapshot.collectedPaymentsMga > 0) {
                "Part agent : ${CurrencyFormatter.formatAriary(cs.totalAgentMga)} · Encaissés : ${CurrencyFormatter.formatAriary(snapshot.collectedPaymentsMga)}"
            } else {
                "Commissions et honoraires calculés sur vos transactions"
            },
            icon = Icons.Default.MonetizationOn,
            periods = periods,
            selectedPeriod = periodFinance,
            onPeriodSelected = { periodFinance = it },
            isEmpty = (commPoints.isEmpty() || commPoints.all { it.value == 0f }) && cs.count == 0,
            emptyMessage = "Aucune commission enregistrée sur cette période."
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (commPoints.any { it.value > 0f }) {
                    InteractiveLineChart(
                        points = commPoints,
                        lineColor = Color(0xFFD97706),
                        unit = "Ar",
                        valueFormatter = { CurrencyFormatter.formatAriary(it.toDouble()) }
                    )
                }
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
fun AgentStatCard(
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
