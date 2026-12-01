package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Bathtub
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.PropertyWithDetails
import com.example.data.model.TransactionType
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing

/**
 * Carte immobilière professionnelle pour MadaImmo :
 * - Image haute fidélité avec ratio harmonieux et dégradés protecteurs.
 * - Badges clairs pour le mode (Vente/Location), type de bien et statut (Disponible, Vendu, Loué).
 * - Prix proéminent en Ariary (Ar) sans tronquage ni chevauchement.
 * - Caractéristiques (m², chambres, sdb, parking) présentées de manière élégante et responsive.
 */
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Share

@Composable
fun PropertyCard(
    propertyDetails: PropertyWithDetails,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    isCompared: Boolean = false,
    onToggleCompare: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null
) {
    val prop = propertyDetails.property
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "card_scale"
    )

    val animatedElevation by animateDpAsState(
        targetValue = if (isPressed) Elevation.none else Elevation.low,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card_elevation"
    )

    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        elevation = CardDefaults.cardElevation(defaultElevation = animatedElevation),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .testTag("property_card_${prop.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Conteneur Image avec ratio et dégradés
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(204.dp)
                    .clip(RoundedCornerShape(topStart = CornerRadius.lg, topEnd = CornerRadius.lg))
            ) {
                val context = LocalContext.current
                val imageRequest = remember(propertyDetails.primaryImageUrl) {
                    ImageRequest.Builder(context)
                        .data(propertyDetails.primaryImageUrl)
                        .crossfade(true)
                        .error(R.drawable.hero_real_estate)
                        .fallback(R.drawable.hero_real_estate)
                        .build()
                }

                AsyncImage(
                    model = imageRequest,
                    contentDescription = prop.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Dégradé supérieur pour contraster les badges
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                            )
                        )
                )

                // Dégradé inférieur pour contraster le statut et le compteur de vues
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )

                // Ligne supérieure : Badges Vente/Location + Type & Bouton Favori
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MadaTransactionBadge(transactionType = prop.transactionType)

                        Surface(
                            shape = RoundedCornerShape(CornerRadius.pill),
                            color = Color.Black.copy(alpha = 0.65f),
                            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = prop.propertyType.label,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (onToggleCompare != null) {
                            Surface(
                                shape = CircleShape,
                                color = if (isCompared) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.45f),
                                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.25f))
                            ) {
                                IconButton(
                                    onClick = onToggleCompare,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("compare_btn_${prop.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CompareArrows,
                                        contentDescription = "Comparer",
                                        tint = Color.White,
                                        modifier = Modifier.size(IconSize.md)
                                    )
                                }
                            }
                        }

                        // Bouton Favori circulaire tactile accessible
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.45f),
                            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.25f))
                        ) {
                            IconButton(
                                onClick = onToggleFavorite,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("favorite_btn_${prop.id}")
                            ) {
                                Icon(
                                    imageVector = if (propertyDetails.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favori",
                                    tint = if (propertyDetails.isFavorite) Color(0xFFEF4444) else Color.White,
                                    modifier = Modifier.size(IconSize.lg)
                                )
                            }
                        }
                    }
                }

                // Ligne inférieure de l'image : Statut (Vendu, Loué...) et Vues
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (prop.status != PropertyStatus.PUBLISHED) {
                        MadaStatusBadge(status = prop.status)
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Surface(
                        shape = RoundedCornerShape(CornerRadius.pill),
                        color = Color.Black.copy(alpha = 0.6f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Visibility,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(IconSize.xs)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${prop.viewCount} vues",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Corps des informations du bien
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md)
            ) {
                // Prix proéminent avec unité
                MadaPriceTag(
                    formattedPrice = prop.formattedPrice,
                    transactionType = prop.transactionType
                )

                Spacer(modifier = Modifier.height(Spacing.xs))

                // Titre de l'annonce
                Text(
                    text = prop.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Localisation 3 niveaux : Quartier › Fokontany › Commune
                val locationLabel = listOf(
                    prop.effectiveQuartier,
                    prop.effectiveFokontany,
                    prop.effectiveCommune
                )
                    .filter { it.isNotBlank() }
                    .distinctBy { it.lowercase() }
                    .joinToString(" • ")
                    .ifBlank { prop.city }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = locationLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(Spacing.sm))

                // Séparateur subtil
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
                )

                Spacer(modifier = Modifier.height(Spacing.sm))

                // Caractéristiques clés du bien (défilement horizontal si débordement)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpecChip(icon = Icons.Default.SquareFoot, text = "${prop.area.toInt()} m²")
                    if (prop.propertyType != PropertyType.LAND) {
                        if (prop.bedrooms > 0) {
                            SpecChip(icon = Icons.Default.Bed, text = "${prop.bedrooms} ch.")
                        }
                        if (prop.rooms > 0) {
                            SpecChip(icon = Icons.Default.MeetingRoom, text = "${prop.rooms} p.")
                        }
                        if (prop.bathrooms > 0) {
                            SpecChip(icon = Icons.Default.Bathtub, text = "${prop.bathrooms} sdb")
                        }
                    }
                    if (prop.parking) {
                        SpecChip(icon = Icons.Default.DirectionsCar, text = "Parking")
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecChip(
    icon: ImageVector,
    text: String
) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.sm),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(IconSize.xs)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
