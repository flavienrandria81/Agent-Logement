package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

/**
 * MadaImmoLogo: Composant dédié et harmonisé pour l'affichage moderne du logo MadaImmo.
 *
 * Caractéristiques :
 * - Proportions originales strictement préservées (ContentScale.Fit).
 * - Rendu net et contrasté sur fonds sombres et clairs via un badge circulaire blanc épuré ou sans conteneur.
 * - Aucune ombre excessive ni déformation (object-fit: contain équivalent Compose).
 * - Tailles adaptées pour barre de navigation (compacte), rail latéral, cartes de profil et en-tête.
 */
@Composable
fun MadaImmoLogo(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    showContainer: Boolean = true,
    containerColor: Color = Color.White,
    testTag: String = "madaimmo_logo"
) {
    if (showContainer) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            shadowElevation = 0.5.dp,
            modifier = modifier
                .size(size)
                .testTag(testTag)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.clip(CircleShape)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.madaimmo_logo),
                    contentDescription = "Logo officiel MadaImmo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(size)
                )
            }
        }
    } else {
        Image(
            painter = painterResource(id = R.drawable.madaimmo_logo),
            contentDescription = "Logo officiel MadaImmo",
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .testTag(testTag)
        )
    }
}
