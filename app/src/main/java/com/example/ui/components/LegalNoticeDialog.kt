package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.Spacing

@Composable
fun LegalNoticeDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = {
            Text(
                text = "Confidentialité & Conditions d'utilisation",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Text(
                    text = "1. Protection des données personnelles (Loi n° 2014-038 — Madagascar)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "MadaImmo collecte uniquement les données nécessaires à la gestion de votre compte, à la mise en relation immobilière, aux visites, contrats et déclarations de paiement en Ariary (MGA). Conformément à la législation malagasy en vigueur, vous disposez d'un droit d'accès, de rectification et de suppression de vos données.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "2. Pièces d'identité et justificatifs légaux (KYC / Foncier)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Les pièces d'identité (CIN, passeport, carte professionnelle) et titres fonciers sont stockés dans un répertoire privé chiffré côté client et protégés côté serveur par contrôle d'accès par rôle (RBAC). Aucun justificatif KYC n'est rendu public.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "3. Règles métiers, mandats & transparence financière",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Un agent mandaté agit exclusivement pour le compte du propriétaire désigné sans transfert de propriété. Une offre acceptée réserve le bien mais ne finalise la vente ou la location qu'après signature/confirmation contractuelle et validation des paiements. Les commissions suivent le barème configuré et validé par l'administration.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "4. Contact & exercice des droits",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Pour toute demande relative à vos données ou à un signalement d'annonce, contactez le support MadaImmo : contact@madaimmo.mg.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(Spacing.xs))
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("legal_notice_close_btn")
            ) {
                Text("Fermer", fontWeight = FontWeight.Bold)
            }
        }
    )
}
