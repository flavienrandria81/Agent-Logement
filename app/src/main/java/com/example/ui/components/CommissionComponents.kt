package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CommissionConfig
import com.example.data.model.CommissionRecord
import com.example.data.model.CommissionStatus
import com.example.data.model.Property
import com.example.data.model.PropertyContract
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import com.example.util.CurrencyFormatter

@Composable
fun CommissionConfigBanner(
    config: CommissionConfig?,
    isAdmin: Boolean,
    onEditConfigClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Percent, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(IconSize.lg))
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Barème officiel des commissions MGA", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                if (isAdmin) {
                    OutlinedButton(
                        onClick = onEditConfigClick,
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp).testTag("edit_commission_config_btn")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Modifier barème", modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Configurer", fontSize = 11.sp)
                    }
                }
            }

            if (config != null) {
                Text(
                    text = "Vente : ${config.saleRatePercent}% • Location : ${config.rentRatePercent}% • Répartition Agent ${config.agentSharePercent}% / Plateforme ${config.platformSharePercent}%",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun CommissionSummaryBanner(
    commissions: List<CommissionRecord>,
    modifier: Modifier = Modifier
) {
    val totalCalculated = remember(commissions) {
        commissions.filter { it.status == CommissionStatus.CALCULATED }.sumOf { it.agentAmountMga }
    }
    val totalValidated = remember(commissions) {
        commissions.filter { it.status == CommissionStatus.VALIDATED }.sumOf { it.agentAmountMga }
    }
    val totalPaid = remember(commissions) {
        commissions.filter { it.status == CommissionStatus.PAID }.sumOf { it.agentAmountMga }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        CommissionKpiTile("Calculées", CurrencyFormatter.formatCompact(totalCalculated), DesignColors.Warning, Modifier.weight(1f))
        CommissionKpiTile("Validées", CurrencyFormatter.formatCompact(totalValidated), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        CommissionKpiTile("Versées", CurrencyFormatter.formatCompact(totalPaid), DesignColors.Success, Modifier.weight(1f))
    }
}

@Composable
private fun CommissionKpiTile(label: String, amount: String, tint: Color, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.md),
        color = tint.copy(alpha = 0.1f),
        border = BorderStroke(BorderWidth.hairline, tint.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(Spacing.sm)) {
            Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = amount, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tint, maxLines = 1)
        }
    }
}

@Composable
fun CommissionCard(
    commission: CommissionRecord,
    property: Property?,
    contract: PropertyContract?,
    agentName: String,
    isAdmin: Boolean,
    onValidateClick: () -> Unit,
    onMarkPaidClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (commission.status) {
        CommissionStatus.CALCULATED -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        CommissionStatus.VALIDATED -> Color(0xFFE0E7FF) to Color(0xFF3730A3)
        CommissionStatus.PAID -> Color(0xFFDCFCE7) to Color(0xFF166534)
        CommissionStatus.CANCELLED -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
    }

    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = modifier.fillMaxWidth().testTag("commission_card_${commission.id}")
    ) {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = Spacing.xs)) {
                    Text(
                        text = property?.title ?: "Bien #${commission.propertyId}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Contrat ${contract?.contractReference ?: "#${commission.contractId}"} • Agent : $agentName",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(shape = RoundedCornerShape(CornerRadius.pill), color = bg) {
                    Text(
                        text = commission.status.label,
                        color = fg,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Part Agent (${commission.ratePercent}%)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(commission.formattedAgentMga, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Total / Plateforme", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${commission.formattedTotalMga} (${commission.formattedPlatformMga})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (commission.payoutReference.isNotBlank()) {
                Text(
                    text = "Réf. versement : ${commission.payoutReference}",
                    fontSize = 11.sp,
                    color = DesignColors.Success,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (commission.notes.isNotBlank()) {
                Text(
                    text = commission.notes,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isAdmin && (commission.status == CommissionStatus.CALCULATED || commission.status == CommissionStatus.VALIDATED)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    if (commission.status == CommissionStatus.CALCULATED) {
                        OutlinedButton(
                            onClick = onValidateClick,
                            shape = RoundedCornerShape(CornerRadius.md),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("validate_commission_btn_${commission.id}")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Valider commission", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Valider", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Button(
                        onClick = onMarkPaidClick,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("pay_commission_btn_${commission.id}")
                    ) {
                        Icon(Icons.Default.Paid, contentDescription = "Marquer versée", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Marquer versée", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun EditCommissionConfigDialog(
    current: CommissionConfig?,
    onConfirm: (saleRate: Double, rentRate: Double, agentShare: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var saleRateText by remember { mutableStateOf((current?.saleRatePercent ?: 5.0).toString()) }
    var rentRateText by remember { mutableStateOf((current?.rentRatePercent ?: 10.0).toString()) }
    var agentShareText by remember { mutableStateOf((current?.agentSharePercent ?: 70.0).toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = { Text("Configurer les taux de commission", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (errorMsg != null) {
                    Text(errorMsg!!, color = DesignColors.Error, fontSize = 12.sp)
                }
                OutlinedTextField(
                    value = saleRateText,
                    onValueChange = { saleRateText = it },
                    label = { Text("Taux sur Vente (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rentRateText,
                    onValueChange = { rentRateText = it },
                    label = { Text("Taux sur Location (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = agentShareText,
                    onValueChange = { agentShareText = it },
                    label = { Text("Part Agent (%) — le reste revient à MadaImmo") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val s = saleRateText.replace(',', '.').toDoubleOrNull()
                    val r = rentRateText.replace(',', '.').toDoubleOrNull()
                    val a = agentShareText.replace(',', '.').toDoubleOrNull()
                    if (s == null || r == null || a == null) {
                        errorMsg = "Valeurs numériques invalides."
                        return@Button
                    }
                    onConfirm(s, r, a)
                    onDismiss()
                },
                shape = RoundedCornerShape(CornerRadius.md)
            ) {
                Text("Enregistrer", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
fun MarkCommissionPaidDialog(
    commission: CommissionRecord,
    onConfirm: (payoutRef: String, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var payoutRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = { Text("Confirmer le versement", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = "Montant agent à verser : ${commission.formattedAgentMga}",
                    fontWeight = FontWeight.Bold,
                    color = DesignColors.Success
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = DesignColors.Error, fontSize = 12.sp)
                }
                OutlinedTextField(
                    value = payoutRef,
                    onValueChange = { payoutRef = it },
                    label = { Text("Référence MVola / Virement *") },
                    placeholder = { Text("Ex: VIR-MDG-2026-884") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("commission_payout_ref_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Commentaire (optionnel)") },
                    minLines = 2,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (payoutRef.trim().length < 4) {
                        errorMsg = "Référence de versement requise (min 4 caractères)."
                        return@Button
                    }
                    onConfirm(payoutRef.trim(), notes.trim())
                    onDismiss()
                },
                shape = RoundedCornerShape(CornerRadius.md),
                colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success)
            ) {
                Text("Confirmer versement", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
