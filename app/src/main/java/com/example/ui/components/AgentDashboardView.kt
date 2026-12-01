package com.example.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.SupportAgent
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
import com.example.data.model.Agency
import com.example.data.model.AgentStats
import com.example.data.model.InquiryStatus
import com.example.data.model.PropertyInquiryWithDetails
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.PropertyWithDetails
import com.example.data.model.TransactionType
import com.example.data.model.VisitRequestWithDetails
import com.example.data.model.VisitStatus
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dashboard & Analytics pour le rôle AGENT IMMOBILIER
 * Contient :
 * A. 9 Cartes statistiques réelles
 * B. 7 Graphiques interactifs calculés sur ses propres mandats :
 *    1. Ses annonces par statut
 *    2. Ses biens par type
 *    3. Ses biens en location et en vente
 *    4. Les demandes reçues par période
 *    5. Les visites planifiées par période
 *    6. Les demandes en attente, acceptées et refusées
 *    7. Évolution du nombre d'annonces publiées
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentDashboardAnalytics(
    agentStats: AgentStats,
    managedProperties: List<PropertyWithDetails>,
    inquiries: List<PropertyInquiryWithDetails>,
    visits: List<VisitRequestWithDetails>,
    agency: Agency? = null,
    modifier: Modifier = Modifier
) {
    val periods = listOf(ChartTimeFilter.DAY, ChartTimeFilter.WEEK, ChartTimeFilter.MONTH, ChartTimeFilter.ALL)
    var periodInquiries by remember { mutableStateOf(ChartTimeFilter.ALL) }
    var periodVisits by remember { mutableStateOf(ChartTimeFilter.ALL) }
    var periodPublishes by remember { mutableStateOf(ChartTimeFilter.ALL) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        // Agency Card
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

        // =========================================================================
        // SECTION A : 9 CARTES STATISTIQUES PERSONNELLES AGENT
        // =========================================================================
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

            AgentStatCard(
                title = "Mandats attribués",
                value = "${agentStats.managedPropertiesCount}",
                icon = Icons.Default.SupportAgent,
                color = DesignColors.Primary,
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Mandats publiés",
                value = "${agentStats.publishedCount}",
                icon = Icons.Default.CheckCircle,
                color = DesignColors.Success,
                modifier = itemWidth
            )
            AgentStatCard(
                title = "En attente modération",
                value = "${agentStats.pendingCount}",
                icon = Icons.Default.HourglassTop,
                color = DesignColors.Warning,
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Demandes assignées",
                value = "${agentStats.assignedInquiriesCount}",
                icon = Icons.Default.QuestionAnswer,
                color = Color(0xFF0284C7),
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Visites planifiées",
                value = "${agentStats.scheduledVisitsCount}",
                icon = Icons.Default.CalendarMonth,
                color = Color(0xFF8B5CF6),
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Visites réalisées",
                value = "${agentStats.completedVisitsCount}",
                icon = Icons.Default.TaskAlt,
                color = Color(0xFF059669),
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Demandes en cours",
                value = "${agentStats.pendingInquiriesCount}",
                icon = Icons.Default.PendingActions,
                color = Color(0xFFF59E0B),
                modifier = itemWidth
            )
            AgentStatCard(
                title = "Demandes traitées",
                value = "${agentStats.processedInquiriesCount}",
                icon = Icons.Default.DoneAll,
                color = Color(0xFF10B981),
                modifier = itemWidth
            )
            val totalInqs = agentStats.assignedInquiriesCount
            val conversionRate = if (totalInqs > 0) ((agentStats.processedInquiriesCount.toFloat() / totalInqs) * 100).toInt() else 100
            AgentStatCard(
                title = "Taux de traitement",
                value = "$conversionRate %",
                icon = Icons.Default.CheckCircleOutline,
                color = Color(0xFF6366F1),
                modifier = itemWidth
            )
        }

        Spacer(modifier = Modifier.height(Spacing.xs))

        // =========================================================================
        // SECTION B : LES 7 GRAPHIQUES DE L'AGENT
        // =========================================================================
        Text(
            text = "Graphiques de Pilotage de l'Agence",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        // 1. Ses annonces par statut
        val pub = managedProperties.count { it.property.status == PropertyStatus.PUBLISHED }
        val pend = managedProperties.count { it.property.status == PropertyStatus.PENDING }
        val rej = managedProperties.count { it.property.status == PropertyStatus.REJECTED }
        val done = managedProperties.count { it.property.status == PropertyStatus.RENTED || it.property.status == PropertyStatus.SOLD }
        val arch = managedProperties.count { it.property.status == PropertyStatus.ARCHIVED || it.property.status == PropertyStatus.DRAFT }

        val agentStatusSlices = listOf(
            DonutSliceData("Publiées", pub.toFloat(), Color(0xFF10B981)),
            DonutSliceData("En attente", pend.toFloat(), Color(0xFFF59E0B)),
            DonutSliceData("Refusées", rej.toFloat(), Color(0xFFEF4444)),
            DonutSliceData("Louées/Vendues", done.toFloat(), Color(0xFF3B82F6)),
            DonutSliceData("Archivées", arch.toFloat(), Color(0xFF6B7280))
        ).filter { it.value > 0f }

        ChartContainer(
            title = "1. Mandats par statut",
            subtitle = "Répartition opérationnelle des mandats gérés par l'agence",
            icon = Icons.Default.PieChart,
            isEmpty = agentStatusSlices.isEmpty(),
            emptyMessage = "Aucun mandat attribué à cet agent."
        ) {
            InteractiveDonutChart(slices = agentStatusSlices, centerLabel = "Mandats")
        }

        // 2. Ses biens par type
        val aptCount = managedProperties.count { it.property.propertyType == PropertyType.APARTMENT || it.property.propertyType == PropertyType.STUDIO }
        val houseCount = managedProperties.count { it.property.propertyType == PropertyType.HOUSE || it.property.propertyType == PropertyType.VILLA }
        val landCount = managedProperties.count { it.property.propertyType == PropertyType.LAND }
        val comCount = managedProperties.count { it.property.propertyType == PropertyType.COMMERCIAL }

        val agentTypeSlices = listOf(
            DonutSliceData("Appartements", aptCount.toFloat(), Color(0xFF2563EB)),
            DonutSliceData("Maisons/Villas", houseCount.toFloat(), Color(0xFF059669)),
            DonutSliceData("Terrains", landCount.toFloat(), Color(0xFFD97706)),
            DonutSliceData("Commerces", comCount.toFloat(), Color(0xFF7C3AED))
        ).filter { it.value > 0f }

        ChartContainer(
            title = "2. Typologie des mandats",
            subtitle = "Catégories de biens gérés dans le portefeuille agence",
            icon = Icons.Default.Category,
            isEmpty = agentTypeSlices.isEmpty(),
            emptyMessage = "Aucun bien répertorié."
        ) {
            InteractiveDonutChart(slices = agentTypeSlices, centerLabel = "Total")
        }

        // 3. Ses biens en location et en vente
        val rentCount = managedProperties.count { it.property.transactionType == TransactionType.RENT }
        val saleCount = managedProperties.count { it.property.transactionType == TransactionType.SALE }

        val agentTxBars = listOf(
            BarItemData("Location", rentCount.toFloat(), "$rentCount mandats", Color(0xFF0284C7)),
            BarItemData("Vente", saleCount.toFloat(), "$saleCount mandats", Color(0xFF10B981))
        )

        ChartContainer(
            title = "3. Mandats en location et en vente",
            subtitle = "Rapport entre mandats de gestion locative et mandats de transaction",
            icon = Icons.Default.MonetizationOn,
            isEmpty = managedProperties.isEmpty(),
            emptyMessage = "Aucun mandat enregistré."
        ) {
            InteractiveBarChart(bars = agentTxBars)
        }

        // 4. Les demandes reçues par période
        val now = System.currentTimeMillis()
        val inqCutoff = now - (periodInquiries.days.toLong() * 86_400_000L)
        val filteredInqs = inquiries.filter {
            periodInquiries == ChartTimeFilter.ALL || it.inquiry.createdAt >= inqCutoff
        }
        val inqPoints = computeAgentTimePoints(filteredInqs.map { it.inquiry.createdAt }, periodInquiries)

        ChartContainer(
            title = "4. Demandes reçues par période",
            subtitle = "Flux entrant des dossiers locataires et propositions d'acquéreurs",
            icon = Icons.AutoMirrored.Filled.ShowChart,
            periods = periods,
            selectedPeriod = periodInquiries,
            onPeriodSelected = { periodInquiries = it },
            isEmpty = inqPoints.all { it.value == 0f },
            emptyMessage = "Aucune demande reçue sur cette période."
        ) {
            InteractiveLineChart(
                points = inqPoints,
                lineColor = Color(0xFF0284C7),
                unit = "demandes"
            )
        }

        // 5. Les visites planifiées par période
        val visitCutoff = now - (periodVisits.days.toLong() * 86_400_000L)
        val filteredVisits = visits.filter {
            periodVisits == ChartTimeFilter.ALL || it.request.createdAt >= visitCutoff
        }
        val visitPoints = computeAgentTimePoints(filteredVisits.map { it.request.createdAt }, periodVisits)

        ChartContainer(
            title = "5. Visites planifiées par période",
            subtitle = "Calendrier et charge des rendez-vous de visite sur le terrain",
            icon = Icons.Default.CalendarMonth,
            periods = periods,
            selectedPeriod = periodVisits,
            onPeriodSelected = { periodVisits = it },
            isEmpty = visitPoints.all { it.value == 0f },
            emptyMessage = "Aucune visite planifiée sur cette période."
        ) {
            InteractiveLineChart(
                points = visitPoints,
                lineColor = Color(0xFF8B5CF6),
                unit = "visites"
            )
        }

        // 6. Les demandes en attente, acceptées et refusées
        val pendInqs = inquiries.count { it.inquiry.status == InquiryStatus.PENDING }
        val accInqs = inquiries.count { it.inquiry.status == InquiryStatus.ACCEPTED }
        val rejInqs = inquiries.count { it.inquiry.status == InquiryStatus.REJECTED }

        val agentDecisionsBars = listOf(
            BarItemData("À traiter", pendInqs.toFloat(), "$pendInqs dossiers", Color(0xFFF59E0B)),
            BarItemData("Acceptées", accInqs.toFloat(), "$accInqs validées", Color(0xFF10B981)),
            BarItemData("Refusées", rejInqs.toFloat(), "$rejInqs classées", Color(0xFFEF4444))
        )

        ChartContainer(
            title = "6. Demandes en attente, acceptées et refusées",
            subtitle = "Statut d'instruction des dossiers de candidatures confiés à l'agent",
            icon = Icons.Default.QuestionAnswer,
            isEmpty = pendInqs == 0 && accInqs == 0 && rejInqs == 0,
            emptyMessage = "Aucun dossier attribué."
        ) {
            InteractiveBarChart(bars = agentDecisionsBars)
        }

        // 7. Évolution du nombre d'annonces publiées
        val publishedProps = managedProperties.filter { it.property.status == PropertyStatus.PUBLISHED }
        val pubCutoff = now - (periodPublishes.days.toLong() * 86_400_000L)
        val filteredPubs = publishedProps.filter {
            periodPublishes == ChartTimeFilter.ALL || it.property.createdAt >= pubCutoff
        }
        val pubPoints = computeAgentTimePoints(filteredPubs.map { it.property.createdAt }, periodPublishes)

        ChartContainer(
            title = "7. Évolution des annonces publiées",
            subtitle = "Croissance du catalogue d'annonces actives de l'agent",
            icon = Icons.Default.CheckCircle,
            periods = periods,
            selectedPeriod = periodPublishes,
            onPeriodSelected = { periodPublishes = it },
            isEmpty = pubPoints.all { it.value == 0f },
            emptyMessage = "Aucun mandat publié sur cette période."
        ) {
            InteractiveLineChart(
                points = pubPoints,
                lineColor = Color(0xFF059669),
                unit = "mandats"
            )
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

private fun computeAgentTimePoints(timestamps: List<Long>, filter: ChartTimeFilter): List<TimePoint> {
    if (timestamps.isEmpty()) {
        return listOf(TimePoint("P-3", 0f), TimePoint("P-2", 0f), TimePoint("P-1", 0f), TimePoint("Actuel", 0f))
    }
    val now = System.currentTimeMillis()
    val sdf = SimpleDateFormat("dd MMM", Locale.FRANCE)
    val numSegments = 5
    val segmentDuration = (filter.days.toLong() * 86_400_000L) / numSegments
    val result = mutableListOf<TimePoint>()

    for (i in 0 until numSegments) {
        val segStart = now - ((numSegments - i) * segmentDuration)
        val segEnd = segStart + segmentDuration
        val count = timestamps.count { it in segStart..segEnd }
        result.add(TimePoint(label = sdf.format(Date(segEnd)), value = count.toFloat(), timestamp = segEnd))
    }
    return result
}
