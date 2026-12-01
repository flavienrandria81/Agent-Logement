package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.Spacing
import java.text.NumberFormat
import java.util.Locale

enum class ChartTimeFilter(val label: String, val days: Int) {
    SEVEN_DAYS("7 derniers jours", 7),
    THIRTY_DAYS("30 derniers jours", 30),
    THREE_MONTHS("3 derniers mois", 90),
    SIX_MONTHS("6 derniers mois", 180),
    ONE_YEAR("1 dernière année", 365),
    DAY("Jour", 1),
    WEEK("Semaine", 7),
    MONTH("Mois", 30),
    YEAR("Année", 365),
    ALL("Tout", 3650)
}

data class DonutSliceData(
    val label: String,
    val value: Float,
    val color: Color
)

data class BarItemData(
    val label: String,
    val value: Float,
    val formattedValue: String = value.toInt().toString(),
    val color: Color
)

data class TimePoint(
    val label: String,
    val value: Float,
    val timestamp: Long = 0L
)

/**
 * Conteneur unifié et élégant pour chaque graphique avec titre, sous-titre, filtres temporels et gestion des états vides.
 */
@Composable
fun ChartContainer(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    periods: List<ChartTimeFilter> = emptyList(),
    selectedPeriod: ChartTimeFilter = ChartTimeFilter.MONTH,
    onPeriodSelected: (ChartTimeFilter) -> Unit = {},
    isEmpty: Boolean = false,
    emptyMessage: String = "Aucune donnée disponible pour cette période.",
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f), RoundedCornerShape(CornerRadius.lg))
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.sm),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Period Filter Chips
            if (periods.isNotEmpty()) {
                Spacer(modifier = Modifier.height(Spacing.xs))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    periods.forEach { period ->
                        val isSelected = period == selectedPeriod
                        FilterChip(
                            selected = isSelected,
                            onClick = { onPeriodSelected(period) },
                            label = { Text(period.label, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            border = madaChipBorder(isSelected),
                            shape = RoundedCornerShape(CornerRadius.pill),
                            modifier = Modifier.height(32.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.sm))

            if (isEmpty) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(CornerRadius.md)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(Spacing.md)) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(Spacing.xs))
                        Text(
                            text = emptyMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                content()
            }
        }
    }
}

/**
 * 1. Graphique Courbe Interactif (Évolution temporelle) avec gradient et infobulle au toucher
 */
@Composable
fun InteractiveLineChart(
    points: List<TimePoint>,
    lineColor: Color = DesignColors.Primary,
    unit: String = "annonces",
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return

    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(points) {
        animatedProgress.snapTo(0f)
        animatedProgress.animateTo(1f, animationSpec = tween(700, easing = FastOutSlowInEasing))
    }

    var selectedIndex by remember { mutableIntStateOf(-1) }
    val maxVal = (points.maxOfOrNull { it.value } ?: 1f).coerceAtLeast(1f)

    Column(modifier = modifier.fillMaxWidth()) {
        // Tooltip display
        if (selectedIndex in points.indices) {
            val pt = points[selectedIndex]
            Surface(
                shape = RoundedCornerShape(CornerRadius.sm),
                color = MaterialTheme.colorScheme.inverseSurface,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = Spacing.xs)
            ) {
                Text(
                    text = "${pt.label} : ${pt.value.toInt()} $unit",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp)
                )
            }
        } else {
            Spacer(modifier = Modifier.height(18.dp))
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val step = size.width / (points.size - 1).coerceAtLeast(1)
                        val idx = (offset.x / step).toInt().coerceIn(0, points.lastIndex)
                        selectedIndex = if (selectedIndex == idx) -1 else idx
                    }
                }
        ) {
            val width = size.width
            val height = size.height
            val bottomPadding = 18.dp.toPx()
            val usableHeight = height - bottomPadding
            val stepX = if (points.size > 1) width / (points.size - 1) else width

            // Background horizontal grid lines
            val gridColor = Color.LightGray.copy(alpha = 0.35f)
            drawLine(gridColor, Offset(0f, usableHeight), Offset(width, usableHeight), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, usableHeight * 0.5f), Offset(width, usableHeight * 0.5f), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, 0f), Offset(width, 0f), strokeWidth = 1f)

            // Calculate path points
            val coords = points.mapIndexed { index, pt ->
                val x = index * stepX
                val normalizedY = (pt.value / maxVal) * animatedProgress.value
                val y = usableHeight - (normalizedY * usableHeight)
                Offset(x, y)
            }

            // Path creation with cubic beziers
            val strokePath = Path().apply {
                if (coords.isNotEmpty()) {
                    moveTo(coords[0].x, coords[0].y)
                    for (i in 1 until coords.size) {
                        val p0 = coords[i - 1]
                        val p1 = coords[i]
                        val cx = (p0.x + p1.x) / 2
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }
            }

            // Gradient Fill under curve
            val fillPath = Path().apply {
                addPath(strokePath)
                lineTo(coords.last().x, usableHeight)
                lineTo(coords.first().x, usableHeight)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.35f), lineColor.copy(alpha = 0.02f)),
                    startY = 0f,
                    endY = usableHeight
                )
            )

            // Line Stroke
            drawPath(
                path = strokePath,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // Data Points
            coords.forEachIndexed { idx, offset ->
                val isSelected = idx == selectedIndex
                drawCircle(
                    color = Color.White,
                    radius = if (isSelected) 6.dp.toPx() else 4.dp.toPx(),
                    center = offset
                )
                drawCircle(
                    color = lineColor,
                    radius = if (isSelected) 4.5.dp.toPx() else 2.5.dp.toPx(),
                    center = offset
                )
            }
        }

        // X Axis labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.filterIndexed { index, _ ->
                if (points.size <= 5) true
                else index == 0 || index == points.size / 2 || index == points.lastIndex
            }.forEach { pt ->
                Text(
                    text = pt.label,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 2. Graphique Anneau Donut (Répartition circulaire) avec segments interactifs et pourcentages réels
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveDonutChart(
    slices: List<DonutSliceData>,
    centerLabel: String = "Total",
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.value.toDouble() }.toFloat()
    if (total <= 0f) return

    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        animatedProgress.snapTo(0f)
        animatedProgress.animateTo(1f, animationSpec = tween(800, easing = FastOutSlowInEasing))
    }

    var selectedIndex by remember { mutableIntStateOf(-1) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Donut Canvas
        Box(
            modifier = Modifier
                .size(140.dp)
                .padding(Spacing.xs),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(slices) {
                        detectTapGestures {
                            selectedIndex = if (selectedIndex == -1) 0 else (selectedIndex + 1) % slices.size
                        }
                    }
            ) {
                val strokeWidth = 18.dp.toPx()
                val radius = (size.minDimension - strokeWidth) / 2
                val centerOffset = Offset(size.width / 2, size.height / 2)
                var startAngle = -90f

                slices.forEachIndexed { index, slice ->
                    val sweepAngle = (slice.value / total) * 360f * animatedProgress.value
                    val isSelected = index == selectedIndex

                    drawArc(
                        color = slice.color,
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = Offset(centerOffset.x - radius, centerOffset.y - radius),
                        size = Size(radius * 2, radius * 2),
                        style = Stroke(
                            width = if (isSelected) strokeWidth * 1.25f else strokeWidth,
                            cap = StrokeCap.Butt
                        )
                    )
                    startAngle += sweepAngle
                }
            }

            // Center Label
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (selectedIndex in slices.indices) {
                        "${slices[selectedIndex].value.toInt()}"
                    } else {
                        "${total.toInt()}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (selectedIndex in slices.indices) slices[selectedIndex].label else centerLabel,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.width(Spacing.md))

        // Legend
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            slices.forEachIndexed { index, slice ->
                val pct = if (total > 0f) (slice.value / total * 100).toInt() else 0
                val isSelected = index == selectedIndex

                Surface(
                    shape = RoundedCornerShape(CornerRadius.sm),
                    color = if (isSelected) slice.color.copy(alpha = 0.15f) else Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedIndex = if (isSelected) -1 else index }
                        .padding(vertical = 1.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = Spacing.xs, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(slice.color, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            Text(
                                text = slice.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                        Text(
                            text = "${slice.value.toInt()} ($pct%)",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * 3. Graphique Barres Comparatives (Location vs Vente, Statuts, Demandes)
 */
@Composable
fun InteractiveBarChart(
    bars: List<BarItemData>,
    modifier: Modifier = Modifier
) {
    if (bars.isEmpty()) return

    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(bars) {
        animatedProgress.snapTo(0f)
        animatedProgress.animateTo(1f, animationSpec = tween(700, easing = FastOutSlowInEasing))
    }

    val maxVal = (bars.maxOfOrNull { it.value } ?: 1f).coerceAtLeast(1f)
    var selectedBarIndex by remember { mutableIntStateOf(-1) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEachIndexed { index, bar ->
                val ratio = (bar.value / maxVal) * animatedProgress.value
                val isSelected = index == selectedBarIndex

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedBarIndex = if (isSelected) -1 else index }
                        .padding(horizontal = Spacing.xxs)
                ) {
                    // Top Value
                    Text(
                        text = bar.formattedValue,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isSelected) bar.color else MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(Spacing.xs))

                    // Bar Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height((ratio * 90.dp.value).dp.coerceAtLeast(4.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(bar.color, bar.color.copy(alpha = 0.75f))
                                ),
                                RoundedCornerShape(topStart = CornerRadius.sm, topEnd = CornerRadius.sm)
                            )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xs))

        // X Labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            bars.forEach { bar ->
                Text(
                    text = bar.label,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * 4. Graphique Histogramme de Distribution des Prix (Fourchettes de prix réelles)
 */
@Composable
fun PriceDistributionChart(
    brackets: List<Pair<String, Int>>,
    color: Color = DesignColors.Primary,
    modifier: Modifier = Modifier
) {
    val total = brackets.sumOf { it.second }
    val maxCount = (brackets.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        brackets.forEach { (bracketLabel, count) ->
            val ratio = if (maxCount > 0) count.toFloat() / maxCount else 0f
            val pct = if (total > 0) (count.toFloat() / total * 100).toInt() else 0

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bracketLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(90.dp)
                )

                Spacer(modifier = Modifier.width(Spacing.xs))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(18.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(CornerRadius.sm))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(ratio.coerceIn(0f, 1f))
                            .background(color, RoundedCornerShape(CornerRadius.sm))
                    )
                }

                Spacer(modifier = Modifier.width(Spacing.xs))

                Text(
                    text = "$count ($pct%)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(55.dp),
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

/**
 * 5. Classement Répartition Géographique (Top villes / régions réelles)
 */
@Composable
fun GeoDistributionList(
    cities: List<Pair<String, Int>>,
    modifier: Modifier = Modifier
) {
    if (cities.isEmpty()) {
        Text("Aucune donnée géographique enregistrée", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }

    val total = cities.sumOf { it.second }
    val max = cities.maxOfOrNull { it.second } ?: 1

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        cities.take(5).forEachIndexed { index, (city, count) ->
            val ratio = count.toFloat() / max
            val pct = if (total > 0) (count.toFloat() / total * 100).toInt() else 0

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (index == 0) DesignColors.Primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(20.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${index + 1}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (index == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(Spacing.xs))

                Text(
                    text = city,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(85.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.width(Spacing.xs))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(CornerRadius.sm))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(ratio)
                            .background(DesignColors.Primary.copy(alpha = 0.85f), RoundedCornerShape(CornerRadius.sm))
                    )
                }

                Spacer(modifier = Modifier.width(Spacing.xs))

                Text(
                    text = "$count biens ($pct%)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(75.dp),
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

/**
 * 6. Cartes de Performance (Propriétaires & Agents réels)
 */
data class PerformanceLeader(
    val name: String,
    val roleLabel: String,
    val propertiesCount: Int,
    val requestsCount: Int,
    val email: String,
    val photoUrl: String = ""
)

@Composable
fun PerformanceLeaderboard(
    leaders: List<PerformanceLeader>,
    modifier: Modifier = Modifier
) {
    if (leaders.isEmpty()) {
        Text("Aucun professionnel enregistré", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        leaders.forEachIndexed { index, leader ->
            Card(
                shape = RoundedCornerShape(CornerRadius.md),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = CircleShape,
                            color = DesignColors.PrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = leader.name.take(2).uppercase(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DesignColors.Primary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(Spacing.sm))

                        Column {
                            Text(
                                text = leader.name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = leader.email,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Surface(
                            shape = RoundedCornerShape(CornerRadius.pill),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.padding(2.dp)
                        ) {
                            Text(
                                text = "${leader.propertiesCount} annonces",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(CornerRadius.pill),
                            color = DesignColors.SuccessContainer,
                            modifier = Modifier.padding(2.dp)
                        ) {
                            Text(
                                text = "${leader.requestsCount} demandes",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DesignColors.Success,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
