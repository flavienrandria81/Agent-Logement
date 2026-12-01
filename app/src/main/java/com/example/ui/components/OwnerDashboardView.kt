package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HighlightOff
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.InquiryStatus
import com.example.data.model.InquiryType
import com.example.data.model.OwnerStats
import com.example.data.model.Property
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
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dashboard & Analytics pour le rôle OWNER (Propriétaire)
 * Contient :
 * A. 10 Cartes statistiques réelles
 * B. 7 Graphiques interactifs calculés sur ses propres données :
 *    1. Ses annonces par statut
 *    2. Ses biens par type
 *    3. Ses biens en location et en vente
 *    4. Évolution de ses demandes reçues
 *    5. Visites demandées par période
 *    6. Distribution des prix de ses biens
 *    7. Demandes acceptées, en attente et refusées
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerDashboardAnalytics(
    ownerStats: OwnerStats,
    myProperties: List<PropertyWithDetails>,
    inquiries: List<PropertyInquiryWithDetails>,
    visits: List<VisitRequestWithDetails>,
    modifier: Modifier = Modifier
) {
    val periods = listOf(ChartTimeFilter.DAY, ChartTimeFilter.WEEK, ChartTimeFilter.MONTH, ChartTimeFilter.ALL)
    var periodInquiries by remember { mutableStateOf(ChartTimeFilter.ALL) }
    var periodVisits by remember { mutableStateOf(ChartTimeFilter.ALL) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        // =========================================================================
        // SECTION A : 10 CARTES STATISTIQUES PERSONNELLES OWNER
        // =========================================================================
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

            OwnerStatCard(
                title = "Total de mes biens",
                value = "${ownerStats.totalProperties}",
                icon = Icons.Default.Apartment,
                color = DesignColors.Primary,
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Annonces publiées",
                value = "${ownerStats.publishedCount}",
                icon = Icons.Default.CheckCircle,
                color = DesignColors.Success,
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "En attente modération",
                value = "${ownerStats.pendingCount}",
                icon = Icons.Default.HourglassTop,
                color = DesignColors.Warning,
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Annonces refusées",
                value = "${ownerStats.rejectedCount}",
                icon = Icons.Default.HighlightOff,
                color = DesignColors.Error,
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Demandes de location",
                value = "${ownerStats.rentalInquiriesCount}",
                icon = Icons.Default.MonetizationOn,
                color = Color(0xFF0284C7),
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Demandes d'achat",
                value = "${ownerStats.purchaseInquiriesCount}",
                icon = Icons.Default.MonetizationOn,
                color = Color(0xFF10B981),
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Visites demandées",
                value = "${ownerStats.visitRequestsCount}",
                icon = Icons.Default.CalendarMonth,
                color = Color(0xFF8B5CF6),
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Demandes en attente",
                value = "${ownerStats.pendingRequestsCount}",
                icon = Icons.Default.PendingActions,
                color = Color(0xFFF59E0B),
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Demandes acceptées",
                value = "${ownerStats.acceptedRequestsCount}",
                icon = Icons.Default.CheckCircleOutline,
                color = Color(0xFF059669),
                modifier = itemWidth
            )
            OwnerStatCard(
                title = "Demandes refusées",
                value = "${ownerStats.rejectedRequestsCount}",
                icon = Icons.Default.Clear,
                color = Color(0xFFDC2626),
                modifier = itemWidth
            )
        }

        Spacer(modifier = Modifier.height(Spacing.xs))

        // =========================================================================
        // SECTION B : LES 7 GRAPHIQUES RÉELS DU PROPRIÉTAIRE
        // =========================================================================
        Text(
            text = "Analyses & Graphiques Décisionnels Personnels",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        // 1. Ses annonces par statut
        val pub = myProperties.count { it.property.status == PropertyStatus.PUBLISHED }
        val pend = myProperties.count { it.property.status == PropertyStatus.PENDING }
        val rej = myProperties.count { it.property.status == PropertyStatus.REJECTED }
        val arch = myProperties.count { it.property.status == PropertyStatus.ARCHIVED || it.property.status == PropertyStatus.DRAFT }
        val done = myProperties.count { it.property.status == PropertyStatus.RENTED || it.property.status == PropertyStatus.SOLD }

        val ownerStatusSlices = listOf(
            DonutSliceData("Publiées", pub.toFloat(), Color(0xFF10B981)),
            DonutSliceData("En attente", pend.toFloat(), Color(0xFFF59E0B)),
            DonutSliceData("Refusées", rej.toFloat(), Color(0xFFEF4444)),
            DonutSliceData("Louées/Vendues", done.toFloat(), Color(0xFF3B82F6)),
            DonutSliceData("Archivées", arch.toFloat(), Color(0xFF6B7280))
        ).filter { it.value > 0f }

        ChartContainer(
            title = "1. Mes annonces par statut",
            subtitle = "Répartition du statut de validation et disponibilité de vos biens",
            icon = Icons.Default.PieChart,
            isEmpty = ownerStatusSlices.isEmpty(),
            emptyMessage = "Aucun bien enregistré dans votre espace."
        ) {
            InteractiveDonutChart(slices = ownerStatusSlices, centerLabel = "Biens")
        }

        // 2. Ses biens par type
        val aptCount = myProperties.count { it.property.propertyType == PropertyType.APARTMENT || it.property.propertyType == PropertyType.STUDIO }
        val houseCount = myProperties.count { it.property.propertyType == PropertyType.HOUSE || it.property.propertyType == PropertyType.VILLA }
        val landCount = myProperties.count { it.property.propertyType == PropertyType.LAND }
        val comCount = myProperties.count { it.property.propertyType == PropertyType.COMMERCIAL }

        val ownerTypeSlices = listOf(
            DonutSliceData("Appartements", aptCount.toFloat(), Color(0xFF2563EB)),
            DonutSliceData("Maisons/Villas", houseCount.toFloat(), Color(0xFF059669)),
            DonutSliceData("Terrains", landCount.toFloat(), Color(0xFFD97706)),
            DonutSliceData("Commerce", comCount.toFloat(), Color(0xFF7C3AED))
        ).filter { it.value > 0f }

        ChartContainer(
            title = "2. Mes biens par type",
            subtitle = "Typologie de votre patrimoine immobilier",
            icon = Icons.Default.Category,
            isEmpty = ownerTypeSlices.isEmpty(),
            emptyMessage = "Aucun bien répertorié."
        ) {
            InteractiveDonutChart(slices = ownerTypeSlices, centerLabel = "Total")
        }

        // 3. Ses biens en location et en vente
        val rentCount = myProperties.count { it.property.transactionType == TransactionType.RENT }
        val saleCount = myProperties.count { it.property.transactionType == TransactionType.SALE }

        val ownerTxBars = listOf(
            BarItemData("Location", rentCount.toFloat(), "$rentCount biens", Color(0xFF0284C7)),
            BarItemData("Vente", saleCount.toFloat(), "$saleCount biens", Color(0xFF10B981))
        )

        ChartContainer(
            title = "3. Mes biens en location et en vente",
            subtitle = "Proportion entre biens à louer et biens à vendre",
            icon = Icons.Default.MonetizationOn,
            isEmpty = myProperties.isEmpty(),
            emptyMessage = "Aucune annonce enregistrée."
        ) {
            InteractiveBarChart(bars = ownerTxBars)
        }

        // 4. L'évolution de ses demandes reçues
        val now = System.currentTimeMillis()
        val inqCutoff = now - (periodInquiries.days.toLong() * 86_400_000L)
        val filteredInqs = inquiries.filter {
            periodInquiries == ChartTimeFilter.ALL || it.inquiry.createdAt >= inqCutoff
        }
        val inqPoints = computeOwnerTimePoints(filteredInqs.map { it.inquiry.createdAt }, periodInquiries)

        ChartContainer(
            title = "4. Évolution des demandes reçues",
            subtitle = "Dossiers de location et offres d'achat reçus dans le temps",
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

        // 5. Les visites demandées par période
        val visitCutoff = now - (periodVisits.days.toLong() * 86_400_000L)
        val filteredVisits = visits.filter {
            periodVisits == ChartTimeFilter.ALL || it.request.createdAt >= visitCutoff
        }
        val visitPoints = computeOwnerTimePoints(filteredVisits.map { it.request.createdAt }, periodVisits)

        ChartContainer(
            title = "5. Visites demandées par période",
            subtitle = "Fréquence des demandes de visite de vos logements",
            icon = Icons.Default.CalendarMonth,
            periods = periods,
            selectedPeriod = periodVisits,
            onPeriodSelected = { periodVisits = it },
            isEmpty = visitPoints.all { it.value == 0f },
            emptyMessage = "Aucune demande de visite sur cette période."
        ) {
            InteractiveLineChart(
                points = visitPoints,
                lineColor = Color(0xFFF59E0B),
                unit = "visites"
            )
        }

        // 6. La distribution des prix de ses biens
        val ownerPriceBrackets = computeOwnerPriceBrackets(myProperties)

        ChartContainer(
            title = "6. Distribution des prix de mes biens",
            subtitle = "Répartition tarifaire de vos annonces actuelles",
            icon = Icons.Default.MonetizationOn,
            isEmpty = ownerPriceBrackets.all { it.second == 0 },
            emptyMessage = "Aucun bien répertorié."
        ) {
            PriceDistributionChart(brackets = ownerPriceBrackets, color = DesignColors.Primary)
        }

        // 7. Les demandes acceptées, en attente et refusées
        val pendInqs = inquiries.count { it.inquiry.status == InquiryStatus.PENDING }
        val accInqs = inquiries.count { it.inquiry.status == InquiryStatus.ACCEPTED }
        val rejInqs = inquiries.count { it.inquiry.status == InquiryStatus.REJECTED }

        val ownerDecisionsBars = listOf(
            BarItemData("En attente", pendInqs.toFloat(), "$pendInqs en cours", Color(0xFFF59E0B)),
            BarItemData("Acceptées", accInqs.toFloat(), "$accInqs validées", Color(0xFF10B981)),
            BarItemData("Refusées", rejInqs.toFloat(), "$rejInqs refusées", Color(0xFFEF4444))
        )

        ChartContainer(
            title = "7. Demandes acceptées, en attente et refusées",
            subtitle = "Taux de traitement de vos candidatures locataires et acquéreurs",
            icon = Icons.Default.QuestionAnswer,
            isEmpty = pendInqs == 0 && accInqs == 0 && rejInqs == 0,
            emptyMessage = "Aucune candidature reçue pour l'instant."
        ) {
            InteractiveBarChart(bars = ownerDecisionsBars)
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

private fun computeOwnerTimePoints(timestamps: List<Long>, filter: ChartTimeFilter): List<TimePoint> {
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

private fun computeOwnerPriceBrackets(properties: List<PropertyWithDetails>): List<Pair<String, Int>> {
    val b1 = properties.count { it.property.price < 2_000_000.0 }
    val b2 = properties.count { it.property.price in 2_000_000.0..5_000_000.0 }
    val b3 = properties.count { it.property.price in 5_000_000.0..100_000_000.0 }
    val b4 = properties.count { it.property.price in 100_000_000.0..400_000_000.0 }
    val b5 = properties.count { it.property.price > 400_000_000.0 }

    return listOf(
        "< 2 M Ar" to b1,
        "2 M - 5 M Ar" to b2,
        "5 M - 100 M Ar" to b3,
        "100 M - 400 M Ar" to b4,
        "> 400 M Ar" to b5
    )
}
