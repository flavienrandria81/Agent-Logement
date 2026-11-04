package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.SupportAgent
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.Spacing
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dashboard analytique ADMIN avec les 10 graphiques interactifs alimentés par les données Room réelles :
 * 1. Évolution des annonces (jour/semaine/mois/année/tout)
 * 2. Répartition des biens (Appartements, Maisons, Terrains, etc.)
 * 3. Répartition des transactions (Location vs Vente + prix moyens)
 * 4. Évolution des utilisateurs (inscriptions par période)
 * 5. Statut des annonces (publiées, en attente, refusées, archivées)
 * 6. Demandes immobilières (location, achat et visite)
 * 7. Répartition géographique (annonces par ville)
 * 8. Distribution des prix (fourchettes de prix réelles)
 * 9. Performance des propriétaires (annonces & demandes reçues)
 * 10. Performance des agents (mandats & demandes traitées)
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
    val periods = listOf(
        ChartTimeFilter.DAY,
        ChartTimeFilter.WEEK,
        ChartTimeFilter.MONTH,
        ChartTimeFilter.YEAR,
        ChartTimeFilter.ALL
    )

    var periodProperties by remember { mutableStateOf(ChartTimeFilter.MONTH) }
    var periodUsers by remember { mutableStateOf(ChartTimeFilter.MONTH) }
    var periodInquiries by remember { mutableStateOf(ChartTimeFilter.ALL) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_analytics_dashboard"),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        // En-tête de section
        Card(
            shape = RoundedCornerShape(CornerRadius.lg),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), RoundedCornerShape(CornerRadius.lg))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(Spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(CornerRadius.sm),
                    color = DesignColors.PrimaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Assessment,
                            contentDescription = null,
                            tint = DesignColors.Primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(Spacing.sm))
                Column {
                    Text(
                        text = "Visualisation des Données & Graphiques Interactifs",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "10 graphiques décisionnels calculés en temps réel d'après les données de la base.",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // =========================================================================
        // GRAPHIQUE 1 : ÉVOLUTION DES ANNONCES (Courbe chronologique avec filtres)
        // =========================================================================
        val now = System.currentTimeMillis()
        val propCutoff = now - (periodProperties.days.toLong() * 86_400_000L)
        val filteredProps = allProperties.filter {
            periodProperties == ChartTimeFilter.ALL || it.property.createdAt >= propCutoff
        }
        val propTimePoints = computeTimePoints(filteredProps.map { it.property.createdAt }, periodProperties)

        ChartContainer(
            title = "1. Évolution des annonces créées",
            subtitle = "Nombre d'annonces déposées sur la plateforme par période",
            icon = Icons.AutoMirrored.Filled.ShowChart,
            periods = periods,
            selectedPeriod = periodProperties,
            onPeriodSelected = { periodProperties = it },
            isEmpty = propTimePoints.isEmpty() || propTimePoints.all { it.value == 0f },
            emptyMessage = "Aucune annonce créée pour cette période."
        ) {
            InteractiveLineChart(
                points = propTimePoints,
                lineColor = DesignColors.Primary,
                unit = "annonces"
            )
        }

        // =========================================================================
        // GRAPHIQUE 2 : RÉPARTITION DES BIENS (Donut Maisons, Appartements, Terrains...)
        // =========================================================================
        val totalApartments = allProperties.count { it.property.propertyType == PropertyType.APARTMENT || it.property.propertyType == PropertyType.STUDIO }
        val totalHouses = allProperties.count { it.property.propertyType == PropertyType.HOUSE || it.property.propertyType == PropertyType.VILLA }
        val totalLands = allProperties.count { it.property.propertyType == PropertyType.LAND }
        val totalCommercial = allProperties.count { it.property.propertyType == PropertyType.COMMERCIAL }

        val propertyTypeSlices = listOf(
            DonutSliceData("Appartements", totalApartments.toFloat(), Color(0xFF2563EB)),
            DonutSliceData("Maisons & Villas", totalHouses.toFloat(), Color(0xFF059669)),
            DonutSliceData("Terrains", totalLands.toFloat(), Color(0xFFD97706)),
            DonutSliceData("Locaux com.", totalCommercial.toFloat(), Color(0xFF7C3AED))
        ).filter { it.value > 0f }

        ChartContainer(
            title = "2. Répartition des types de biens",
            subtitle = "Proportion des logements répertoriés au catalogue",
            icon = Icons.Default.Category,
            isEmpty = propertyTypeSlices.isEmpty(),
            emptyMessage = "Aucun bien répertorié."
        ) {
            InteractiveDonutChart(
                slices = propertyTypeSlices,
                centerLabel = "Biens"
            )
        }

        // =========================================================================
        // GRAPHIQUE 3 : RÉPARTITION DES TRANSACTIONS (Location vs Vente + Prix Moyens)
        // =========================================================================
        val rentProperties = allProperties.filter { it.property.transactionType == TransactionType.RENT }
        val saleProperties = allProperties.filter { it.property.transactionType == TransactionType.SALE }
        val avgRent = if (rentProperties.isNotEmpty()) rentProperties.map { it.property.price }.average() else 0.0
        val avgSale = if (saleProperties.isNotEmpty()) saleProperties.map { it.property.price }.average() else 0.0

        val transactionBars = listOf(
            BarItemData(
                label = "Location (${rentProperties.size})",
                value = rentProperties.size.toFloat(),
                formattedValue = "Moy. ${com.example.util.CurrencyFormatter.formatRent(avgRent)}",
                color = Color(0xFF0284C7)
            ),
            BarItemData(
                label = "Vente (${saleProperties.size})",
                value = saleProperties.size.toFloat(),
                formattedValue = "Moy. ${com.example.util.CurrencyFormatter.formatSale(avgSale)}",
                color = Color(0xFF10B981)
            )
        )

        ChartContainer(
            title = "3. Répartition des transactions",
            subtitle = "Comparaison volume et prix moyen des locations et ventes",
            icon = Icons.Default.MonetizationOn,
            isEmpty = allProperties.isEmpty(),
            emptyMessage = "Aucune annonce disponible."
        ) {
            InteractiveBarChart(bars = transactionBars)
        }

        // =========================================================================
        // GRAPHIQUE 4 : ÉVOLUTION DES UTILISATEURS (Inscriptions par période)
        // =========================================================================
        val userCutoff = now - (periodUsers.days.toLong() * 86_400_000L)
        val filteredUsers = allUsers.filter {
            periodUsers == ChartTimeFilter.ALL || it.createdAt >= userCutoff
        }
        val userTimePoints = computeTimePoints(filteredUsers.map { it.createdAt }, periodUsers)

        ChartContainer(
            title = "4. Évolution des inscriptions utilisateurs",
            subtitle = "Nouveaux comptes créés selon la période choisie",
            icon = Icons.Default.Group,
            periods = periods,
            selectedPeriod = periodUsers,
            onPeriodSelected = { periodUsers = it },
            isEmpty = userTimePoints.isEmpty() || userTimePoints.all { it.value == 0f },
            emptyMessage = "Aucun utilisateur inscrit sur cette période."
        ) {
            InteractiveLineChart(
                points = userTimePoints,
                lineColor = Color(0xFF8B5CF6),
                unit = "membres"
            )
        }

        // =========================================================================
        // GRAPHIQUE 5 : STATUT DES ANNONCES (Publiées, En attente, Refusées, Archivées)
        // =========================================================================
        val pubCount = allProperties.count { it.property.status == PropertyStatus.PUBLISHED }
        val pendCount = allProperties.count { it.property.status == PropertyStatus.PENDING }
        val rejCount = allProperties.count { it.property.status == PropertyStatus.REJECTED }
        val archCount = allProperties.count { it.property.status == PropertyStatus.ARCHIVED || it.property.status == PropertyStatus.DRAFT }
        val doneCount = allProperties.count { it.property.status == PropertyStatus.RENTED || it.property.status == PropertyStatus.SOLD }

        val statusSlices = listOf(
            DonutSliceData("Publiées", pubCount.toFloat(), Color(0xFF10B981)),
            DonutSliceData("En attente", pendCount.toFloat(), Color(0xFFF59E0B)),
            DonutSliceData("Refusées", rejCount.toFloat(), Color(0xFFEF4444)),
            DonutSliceData("Louées/Vendues", doneCount.toFloat(), Color(0xFF3B82F6)),
            DonutSliceData("Archivées", archCount.toFloat(), Color(0xFF6B7280))
        ).filter { it.value > 0f }

        ChartContainer(
            title = "5. Statut des annonces immobilières",
            subtitle = "État de modération et cycle de vie des biens",
            icon = Icons.Default.PieChart,
            isEmpty = statusSlices.isEmpty(),
            emptyMessage = "Aucun statut à afficher."
        ) {
            InteractiveDonutChart(
                slices = statusSlices,
                centerLabel = "Total"
            )
        }

        // =========================================================================
        // GRAPHIQUE 6 : DEMANDES IMMOBILIÈRES (Location, Achat, Visites)
        // =========================================================================
        val rentalInqs = allInquiries.count { it.inquiryType == InquiryType.RENTAL }
        val purchaseInqs = allInquiries.count { it.inquiryType == InquiryType.PURCHASE }
        val visitReqs = allVisits.size

        val requestsBars = listOf(
            BarItemData("Location", rentalInqs.toFloat(), "$rentalInqs demandes", Color(0xFF0284C7)),
            BarItemData("Achat", purchaseInqs.toFloat(), "$purchaseInqs offres", Color(0xFF10B981)),
            BarItemData("Visites", visitReqs.toFloat(), "$visitReqs créneaux", Color(0xFFF59E0B))
        )

        ChartContainer(
            title = "6. Demandes immobilières reçues",
            subtitle = "Volume comparatif des dossiers de location, offres d'achat et visites",
            icon = Icons.Default.QuestionAnswer,
            isEmpty = rentalInqs == 0 && purchaseInqs == 0 && visitReqs == 0,
            emptyMessage = "Aucune demande reçue pour le moment."
        ) {
            InteractiveBarChart(bars = requestsBars)
        }

        // =========================================================================
        // GRAPHIQUE 7 : RÉPARTITION GÉOGRAPHIQUE (Annonces par ville)
        // =========================================================================
        val citiesCount = allProperties
            .map { it.property.city.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .toList()
            .sortedByDescending { it.second }

        ChartContainer(
            title = "7. Répartition géographique",
            subtitle = "Concentration des annonces par agglomération",
            icon = Icons.Default.LocationOn,
            isEmpty = citiesCount.isEmpty(),
            emptyMessage = "Aucune localisation renseignée."
        ) {
            GeoDistributionList(cities = citiesCount)
        }

        // =========================================================================
        // GRAPHIQUE 8 : DISTRIBUTION DES PRIX (Fourchettes de prix réelles)
        // =========================================================================
        val priceBrackets = computePriceBrackets(allProperties)

        ChartContainer(
            title = "8. Distribution des prix des biens",
            subtitle = "Fourchettes de loyers mensuels et budgets d'acquisition",
            icon = Icons.Default.BarChart,
            isEmpty = priceBrackets.all { it.second == 0 },
            emptyMessage = "Aucune donnée de prix disponible."
        ) {
            PriceDistributionChart(brackets = priceBrackets, color = Color(0xFF4F46E5))
        }

        // =========================================================================
        // GRAPHIQUE 9 : PERFORMANCE DES PROPRIÉTAIRES (Annonces & demandes reçues)
        // =========================================================================
        val owners = allUsers.filter { it.role == UserRole.OWNER }
        val ownerLeaders = owners.map { owner ->
            val countProps = allProperties.count { it.property.ownerId == owner.id }
            val countReqs = allInquiries.count { inq ->
                allProperties.any { it.property.id == inq.propertyId && it.property.ownerId == owner.id }
            } + allVisits.count { v ->
                allProperties.any { it.property.id == v.propertyId && it.property.ownerId == owner.id }
            }
            PerformanceLeader(
                name = owner.fullName,
                roleLabel = "Propriétaire",
                propertiesCount = countProps,
                requestsCount = countReqs,
                email = owner.email,
                photoUrl = owner.photoUrl
            )
        }.sortedByDescending { it.propertiesCount }

        ChartContainer(
            title = "9. Performance des propriétaires",
            subtitle = "Nombre d'annonces déposées et total des demandes reçues par propriétaire",
            icon = Icons.Default.SupervisorAccount,
            isEmpty = ownerLeaders.isEmpty(),
            emptyMessage = "Aucun propriétaire enregistré."
        ) {
            PerformanceLeaderboard(leaders = ownerLeaders)
        }

        // =========================================================================
        // GRAPHIQUE 10 : PERFORMANCE DES AGENTS (Mandats & demandes traitées)
        // =========================================================================
        val agents = allUsers.filter { it.role == UserRole.AGENT }
        val agentLeaders = agents.map { agent ->
            val countProps = allProperties.count { it.property.managedByAgentId == agent.id }
            val countProcessed = allInquiries.count { inq ->
                allProperties.any { it.property.id == inq.propertyId && it.property.managedByAgentId == agent.id } &&
                (inq.status == InquiryStatus.ACCEPTED || inq.status == InquiryStatus.REJECTED)
            } + allVisits.count { v ->
                allProperties.any { it.property.id == v.propertyId && it.property.managedByAgentId == agent.id } &&
                v.status == com.example.data.model.VisitStatus.ACCEPTED
            }
            PerformanceLeader(
                name = agent.fullName,
                roleLabel = "Agent Immobilier",
                propertiesCount = countProps,
                requestsCount = countProcessed,
                email = agent.email,
                photoUrl = agent.photoUrl
            )
        }.sortedByDescending { it.propertiesCount }

        ChartContainer(
            title = "10. Performance des agents immobiliers",
            subtitle = "Mandats gérés et demandes traitées par agent",
            icon = Icons.Default.SupportAgent,
            isEmpty = agentLeaders.isEmpty(),
            emptyMessage = "Aucun agent immobilier enregistré."
        ) {
            PerformanceLeaderboard(leaders = agentLeaders)
        }
    }
}

/**
 * Calcul dynamique des points temporels pour les graphiques courbes selon le filtre choisi.
 */
private fun computeTimePoints(timestamps: List<Long>, filter: ChartTimeFilter): List<TimePoint> {
    if (timestamps.isEmpty()) {
        return listOf(
            TimePoint("P-3", 0f),
            TimePoint("P-2", 0f),
            TimePoint("P-1", 0f),
            TimePoint("Aujourd'hui", 0f)
        )
    }

    val now = System.currentTimeMillis()
    val sdf = when (filter) {
        ChartTimeFilter.DAY -> SimpleDateFormat("HH'h'", Locale.FRANCE)
        ChartTimeFilter.WEEK -> SimpleDateFormat("EEE", Locale.FRANCE)
        ChartTimeFilter.MONTH -> SimpleDateFormat("dd MMM", Locale.FRANCE)
        ChartTimeFilter.YEAR -> SimpleDateFormat("MMM", Locale.FRANCE)
        ChartTimeFilter.ALL -> SimpleDateFormat("yyyy", Locale.FRANCE)
    }

    val numSegments = when (filter) {
        ChartTimeFilter.DAY -> 6
        ChartTimeFilter.WEEK -> 7
        ChartTimeFilter.MONTH -> 6
        ChartTimeFilter.YEAR -> 6
        ChartTimeFilter.ALL -> 5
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

    // Include any remaining in the current window
    if (result.isEmpty()) {
        result.add(TimePoint(sdf.format(Date(now)), timestamps.size.toFloat(), now))
    }
    return result
}

/**
 * Calcul des tranches de distribution de prix réelles.
 */
private fun computePriceBrackets(properties: List<PropertyWithDetails>): List<Pair<String, Int>> {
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
