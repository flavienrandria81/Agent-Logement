package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bathtub
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.DocumentVerificationStatus
import com.example.data.model.PropertyWithDetails
import com.example.data.model.TransactionType
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Spacing
import com.example.util.CurrencyFormatter

@Composable
fun PropertyComparatorDialog(
    comparedProperties: List<PropertyWithDetails>,
    legalStatusMap: Map<Long, DocumentVerificationStatus> = emptyMap(),
    onDismiss: () -> Unit,
    onRemoveProperty: (Long) -> Unit,
    onClearAll: () -> Unit,
    onOpenPropertyDetail: (Long) -> Unit
) {
    val bestPricePerM2 = remember(comparedProperties) {
        comparedProperties.mapNotNull { item ->
            if (item.property.area > 0) item.property.price / item.property.area else null
        }.minOrNull()
    }
    val canHighlightBestPrice = remember(comparedProperties) {
        comparedProperties.count { it.property.area > 0 } > 1
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(CornerRadius.xl),
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize(0.96f)
                .testTag("property_comparator_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(Spacing.lg)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.CompareArrows,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Column {
                            Text(
                                text = "Comparateur de logements",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${comparedProperties.size} bien(s) sélectionné(s) côte à côte (max 3)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        if (comparedProperties.isNotEmpty()) {
                            TextButton(
                                onClick = onClearAll,
                                modifier = Modifier.testTag("clear_comparator_btn")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Vider", fontSize = 12.sp)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Fermer")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.md))

                if (comparedProperties.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Aucun bien sélectionné dans le comparateur.\nAjoutez des biens depuis les cartes ou les détails d'annonces.",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    // Table de comparaison scrollable
                    val horizontalScrollState = rememberScrollState()
                    val verticalScrollState = rememberScrollState()

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(verticalScrollState)
                            .horizontalScroll(horizontalScrollState)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                            modifier = Modifier.padding(bottom = Spacing.lg)
                        ) {
                            // Colonne d'en-tête des caractéristiques
                            ComparatorLabelsColumn()

                            // Colonnes des biens
                            comparedProperties.forEach { propDetails ->
                                PropertyComparatorColumn(
                                    details = propDetails,
                                    bestPricePerM2 = bestPricePerM2,
                                    canHighlightBestPrice = canHighlightBestPrice,
                                    legalStatus = legalStatusMap[propDetails.property.id],
                                    onRemove = { onRemoveProperty(propDetails.property.id) },
                                    onOpen = {
                                        onDismiss()
                                        onOpenPropertyDetail(propDetails.property.id)
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.testTag("close_comparator_btn")
                    ) {
                        Text("Fermer le comparateur", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparatorLabelsColumn() {
    Column(
        modifier = Modifier
            .width(160.dp)
            .padding(top = 180.dp), // align with property cards below photo
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        ComparatorRowHeader(title = "Type & Opération")
        ComparatorRowHeader(title = "Prix en Ariary")
        ComparatorRowHeader(title = "Prix au m²")
        ComparatorRowHeader(title = "Superficie")
        ComparatorRowHeader(title = "Chambres / Pièces")
        ComparatorRowHeader(title = "Salles d'eau")
        ComparatorRowHeader(title = "Étage & Parking")
        ComparatorRowHeader(title = "Localisation Mada")
        ComparatorRowHeader(title = "Dossier juridique")
        ComparatorRowHeader(title = "Statut annonce")
        ComparatorRowHeader(title = "Action")
    }
}

@Composable
private fun ComparatorRowHeader(title: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PropertyComparatorColumn(
    details: PropertyWithDetails,
    bestPricePerM2: Double?,
    canHighlightBestPrice: Boolean,
    legalStatus: DocumentVerificationStatus?,
    onRemove: () -> Unit,
    onOpen: () -> Unit
) {
    val prop = details.property
    val context = LocalContext.current
    val imageRequest = remember(details.primaryImageUrl) {
        ImageRequest.Builder(context)
            .data(details.primaryImageUrl)
            .crossfade(true)
            .error(R.drawable.hero_real_estate)
            .fallback(R.drawable.hero_real_estate)
            .build()
    }

    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        modifier = Modifier
            .width(220.dp)
            .testTag("comparator_card_${prop.id}")
    ) {
        Column(
            modifier = Modifier.padding(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            // Photo & Header Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            ) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = prop.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(CornerRadius.md))
                )

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(32.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(
                        Icons.Default.Clear,
                        contentDescription = "Retirer",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = prop.title,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp,
                modifier = Modifier.height(40.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            // 1. Type & Opération
            ComparatorCell(height = 52.dp) {
                Column {
                    Text(
                        text = "${prop.propertyType.label} • ${prop.transactionType.label}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 2. Prix en Ariary
            ComparatorCell(height = 52.dp) {
                Text(
                    text = prop.formattedPrice,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (prop.transactionType == TransactionType.SALE) DesignColors.Sale else DesignColors.Rent
                )
            }

            // 3. Prix au m² (mise en avant du meilleur rapport prix/m²)
            ComparatorCell(height = 52.dp) {
                val pricePerM2 = if (prop.area > 0) prop.price / prop.area else 0.0
                val isBest = bestPricePerM2 != null && pricePerM2 > 0 && kotlin.math.abs(pricePerM2 - bestPricePerM2) < 1.0 && canHighlightBestPrice
                Column {
                    Text(
                        text = if (pricePerM2 > 0) "${CurrencyFormatter.formatAriary(pricePerM2)} / m²" else "N/A",
                        fontSize = 12.sp,
                        fontWeight = if (isBest) FontWeight.Bold else FontWeight.Medium,
                        color = if (isBest) DesignColors.Success else MaterialTheme.colorScheme.onSurface
                    )
                    if (isBest) {
                        Text(
                            text = "Meilleur prix/m²",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DesignColors.Success
                        )
                    }
                }
            }

            // 4. Superficie
            ComparatorCell(height = 52.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SquareFoot, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = if (prop.area > 0) "${prop.area.toInt()} m²" else "Non précisée", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // 5. Chambres / Pièces
            ComparatorCell(height = 52.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bed, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "${prop.bedrooms} ch. • ${prop.rooms} pces", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }

            // 6. Salles d'eau
            ComparatorCell(height = 52.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bathtub, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "${prop.bathrooms} sdb", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }

            // 7. Étage & Parking
            ComparatorCell(height = 52.dp) {
                Column {
                    Text(text = if (prop.floor > 0) "Étage ${prop.floor}" else "RDC", fontSize = 11.sp)
                    Text(
                        text = if (prop.parking) "Parking inclus" else "Sans parking",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (prop.parking) DesignColors.Success else Color.Gray
                    )
                }
            }

            // 8. Localisation hiérarchique Madagascar
            ComparatorCell(height = 52.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.width(4.dp))
                    val geoLabel = listOf(prop.region, prop.commune.ifBlank { prop.city }, prop.fokontany.ifBlank { prop.district })
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" > ")
                    Text(
                        text = geoLabel.ifBlank { "${prop.district}, ${prop.city}" },
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 9. Dossier juridique
            ComparatorCell(height = 52.dp) {
                if (legalStatus != null) {
                    LegalStatusBadge(status = legalStatus)
                } else {
                    Text("Non renseigné", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // 10. Statut
            ComparatorCell(height = 52.dp) {
                MadaStatusBadge(status = prop.status)
            }

            // 10. Action Fiche
            ComparatorCell(height = 52.dp) {
                OutlinedButton(
                    onClick = onOpen,
                    shape = RoundedCornerShape(CornerRadius.sm),
                    contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 4.dp),
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Consulter", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ComparatorCell(
    height: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = RoundedCornerShape(CornerRadius.sm),
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.sm),
            contentAlignment = Alignment.CenterStart
        ) {
            content()
        }
    }
}
