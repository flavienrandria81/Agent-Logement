package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FinancialAuditLog
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransaction
import com.example.data.model.PaymentTransactionStatus
import com.example.data.model.Property
import com.example.data.model.PropertyContract
import com.example.data.model.RentSchedule
import com.example.data.model.RentScheduleStatus
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.Spacing
import com.example.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PaymentsSummaryBanner(
    schedules: List<RentSchedule>,
    modifier: Modifier = Modifier
) {
    val totalPaid = remember(schedules) {
        schedules.filter { it.status == RentScheduleStatus.PAID }.sumOf { it.amountMga }
    }
    val totalPending = remember(schedules) {
        schedules.filter { it.status == RentScheduleStatus.PENDING_CONFIRMATION }.sumOf { it.amountMga }
    }
    val totalDue = remember(schedules) {
        schedules.filter { it.status == RentScheduleStatus.DUE || it.status == RentScheduleStatus.LATE }
            .sumOf { it.amountMga }
    }

    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text(
                    text = "Synthèse financière en Ariary (MGA)",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                FinanceKpiBox(
                    label = "Encaissé / Payé",
                    amount = CurrencyFormatter.formatCompact(totalPaid),
                    tint = DesignColors.Success,
                    modifier = Modifier.weight(1f)
                )
                FinanceKpiBox(
                    label = "À confirmer",
                    amount = CurrencyFormatter.formatCompact(totalPending),
                    tint = DesignColors.Warning,
                    modifier = Modifier.weight(1f)
                )
                FinanceKpiBox(
                    label = "À régler",
                    amount = CurrencyFormatter.formatCompact(totalDue),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FinanceKpiBox(
    label: String,
    amount: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.md),
        color = tint.copy(alpha = 0.1f),
        border = BorderStroke(BorderWidth.hairline, tint.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(Spacing.sm)) {
            Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = amount, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tint, maxLines = 1)
        }
    }
}

@Composable
fun RentScheduleStatusChips(
    selectedFilter: RentScheduleStatus?,
    schedules: List<RentSchedule>,
    onSelect: (RentScheduleStatus?) -> Unit,
    modifier: Modifier = Modifier
) {
    val filters = listOf(
        null to "Toutes (${schedules.size})",
        RentScheduleStatus.DUE to "À payer (${schedules.count { it.status == RentScheduleStatus.DUE || it.status == RentScheduleStatus.LATE }})",
        RentScheduleStatus.PENDING_CONFIRMATION to "En attente (${schedules.count { it.status == RentScheduleStatus.PENDING_CONFIRMATION }})",
        RentScheduleStatus.PAID to "Payées (${schedules.count { it.status == RentScheduleStatus.PAID }})"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        filters.forEach { (status, label) ->
            FilterChip(
                selected = selectedFilter == status,
                onClick = { onSelect(status) },
                shape = RoundedCornerShape(CornerRadius.pill),
                border = madaChipBorder(selectedFilter == status),
                label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
            )
        }
    }
}

@Composable
fun RentScheduleCard(
    schedule: RentSchedule,
    contract: PropertyContract?,
    property: Property?,
    pendingTransaction: PaymentTransaction?,
    receipt: PaymentReceipt?,
    canDeclarePayment: Boolean,
    canConfirmPayment: Boolean,
    onDeclarePaymentClick: () -> Unit,
    onConfirmOrRejectClick: (PaymentTransaction) -> Unit,
    onOpenReceiptClick: (PaymentReceipt) -> Unit,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (schedule.status) {
        RentScheduleStatus.PAID -> Color(0xFFDCFCE7) to Color(0xFF166534)
        RentScheduleStatus.PENDING_CONFIRMATION -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        RentScheduleStatus.DUE, RentScheduleStatus.LATE -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
        RentScheduleStatus.UPCOMING -> Color(0xFFE0E7FF) to Color(0xFF3730A3)
        RentScheduleStatus.WAIVED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = modifier
            .fillMaxWidth()
            .testTag("rent_schedule_card_${schedule.id}")
    ) {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = Spacing.xs)) {
                    Text(
                        text = schedule.periodLabel,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = (property?.title ?: "Bien #${schedule.propertyId}") +
                            (contract?.let { " • ${it.contractReference}" } ?: ""),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(shape = RoundedCornerShape(CornerRadius.pill), color = bg) {
                    Text(
                        text = schedule.status.label,
                        color = fg,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = schedule.formattedAmount,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Échéance : ${schedule.dueDateLabel}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (pendingTransaction != null && pendingTransaction.status == PaymentTransactionStatus.PENDING_CONFIRMATION) {
                Surface(
                    shape = RoundedCornerShape(CornerRadius.sm),
                    color = DesignColors.WarningContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Déclaré via ${pendingTransaction.paymentMethod.label} • Réf : ${pendingTransaction.referenceCode} (${pendingTransaction.formattedAmount})",
                        fontSize = 11.sp,
                        color = Color(0xFF92400E),
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(Spacing.sm)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                if (canDeclarePayment && (schedule.status == RentScheduleStatus.DUE ||
                        schedule.status == RentScheduleStatus.LATE ||
                        schedule.status == RentScheduleStatus.UPCOMING)
                ) {
                    Button(
                        onClick = onDeclarePaymentClick,
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("declare_payment_btn_${schedule.id}")
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = "Déclarer un paiement", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Déclarer paiement", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (canConfirmPayment && pendingTransaction != null &&
                    pendingTransaction.status == PaymentTransactionStatus.PENDING_CONFIRMATION
                ) {
                    Button(
                        onClick = { onConfirmOrRejectClick(pendingTransaction) },
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("confirm_payment_btn_${pendingTransaction.id}")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Vérifier et confirmer", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Confirmer / Rejeter", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (receipt != null) {
                    OutlinedButton(
                        onClick = { onOpenReceiptClick(receipt) },
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("open_receipt_btn_${receipt.id}")
                    ) {
                        Icon(Icons.Default.Receipt, contentDescription = "Voir la quittance", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Quittance ${receipt.receiptNumber}", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubmitPaymentDialog(
    schedule: RentSchedule,
    onConfirm: (amountMga: Double, method: PaymentMethod, referenceCode: String, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMethod by remember { mutableStateOf(PaymentMethod.MVOLA) }
    var amountText by remember { mutableStateOf(schedule.amountMga.toLong().toString()) }
    var referenceText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = { Text("Déclarer un paiement MGA", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Text(
                    text = "${schedule.periodLabel} • Attendu : ${schedule.formattedAmount}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Étape 1/2 : Votre déclaration sera transmise au bailleur/agent qui devra confirmer l'encaissement avant émission de la quittance.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (errorMsg != null) {
                    Text(text = errorMsg!!, color = DesignColors.Error, fontSize = 12.sp)
                }

                Text("Mode de règlement :", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            border = madaChipBorder(selectedMethod == method),
                            label = { Text(method.label, fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Montant versé (Ar)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("payment_amount_input")
                )

                OutlinedTextField(
                    value = referenceText,
                    onValueChange = { referenceText = it },
                    label = {
                        Text(
                            if (selectedMethod == PaymentMethod.CASH) "N° reçu / Bordereau (optionnel)"
                            else "Référence transaction (${selectedMethod.label}) *"
                        )
                    },
                    placeholder = { Text("Ex: MV-84920144") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("payment_reference_input")
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Précision (optionnel)") },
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
                    val amt = amountText.trim().toDoubleOrNull()
                    if (amt == null || amt <= 0.0) {
                        errorMsg = "Veuillez saisir un montant valide en Ariary."
                        return@Button
                    }
                    if (selectedMethod != PaymentMethod.CASH && referenceText.trim().length < 4) {
                        errorMsg = "Référence de transaction requise (minimum 4 caractères)."
                        return@Button
                    }
                    onConfirm(amt, selectedMethod, referenceText.trim(), noteText.trim())
                },
                shape = RoundedCornerShape(CornerRadius.md),
                modifier = Modifier.testTag("submit_payment_declaration_btn")
            ) {
                Text("Transmettre", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
fun ConfirmPaymentDialog(
    transaction: PaymentTransaction,
    periodLabel: String,
    onConfirmPayment: () -> Unit,
    onRejectPayment: (reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    var rejectReason by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = { Text("Validation d'encaissement (Étape 2/2)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(text = "Échéance : $periodLabel", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(text = "Montant déclaré : ${transaction.formattedAmount}", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                Text(text = "Moyen : ${transaction.paymentMethod.label} • Réf : ${transaction.referenceCode}", fontSize = 12.sp)
                if (transaction.note.isNotBlank()) {
                    Text(text = "Note payeur : « ${transaction.note} »", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (errorMsg != null) {
                    Text(text = errorMsg!!, color = DesignColors.Error, fontSize = 11.sp)
                }
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it },
                    label = { Text("Motif en cas de rejet *") },
                    placeholder = { Text("Ex: Référence introuvable sur relevé MVola") },
                    minLines = 2,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("payment_reject_reason_input")
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OutlinedButton(
                    onClick = {
                        if (rejectReason.trim().isBlank()) {
                            errorMsg = "Indiquez un motif pour rejeter ce paiement."
                            return@OutlinedButton
                        }
                        onRejectPayment(rejectReason.trim())
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DesignColors.Error),
                    modifier = Modifier.testTag("reject_payment_confirm_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Rejeter", fontSize = 12.sp)
                }
                Button(
                    onClick = onConfirmPayment,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                    modifier = Modifier.testTag("approve_payment_confirm_btn")
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Confirmer & Quittance", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )
}

@Composable
fun PaymentReceiptDialog(
    receipt: PaymentReceipt,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dateLabel = remember(receipt.issuedAt) {
        SimpleDateFormat("dd/MM/yyyy à HH:mm", Locale.FRANCE).format(Date(receipt.issuedAt))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        icon = { Icon(Icons.Default.Receipt, contentDescription = null, tint = DesignColors.Success) },
        title = { Text("Quittance ${receipt.receiptNumber}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(text = receipt.propertyTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                HorizontalDivider()
                Text(text = "Période / Libellé : ${receipt.periodLabel}", fontSize = 12.sp)
                Text(text = "Payeur : ${receipt.payerName}", fontSize = 12.sp)
                Text(text = "Confirmé par : ${receipt.beneficiaryName}", fontSize = 12.sp)
                Text(text = "Montant encaissé : ${receipt.formattedAmount}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DesignColors.Success)
                Text(text = "Mode : ${receipt.paymentMethod.label} • Réf : ${receipt.referenceCode}", fontSize = 12.sp)
                Text(text = "Émise le $dateLabel", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = RoundedCornerShape(CornerRadius.md)) { Text("Fermer") }
        },
        dismissButton = {
            OutlinedButton(
                shape = RoundedCornerShape(CornerRadius.md),
                onClick = {
                    val shareText = "Quittance MadaImmo ${receipt.receiptNumber}\nBien : ${receipt.propertyTitle}\nPériode : ${receipt.periodLabel}\nPayeur : ${receipt.payerName}\nMontant : ${receipt.formattedAmount}\nMoyen : ${receipt.paymentMethod.label} (${receipt.referenceCode})\nÉmise le $dateLabel"
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Partager la quittance"))
                }
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Partager")
            }
        }
    )
}

@Composable
fun FinancialAuditCard(log: FinancialAuditLog) {
    val dateText = remember(log.timestamp) {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date(log.timestamp))
    }
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = log.action, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                Text(text = dateText, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(text = log.details, fontSize = 12.sp)
            if (log.amountMga > 0) {
                Text(
                    text = "Montant : ${CurrencyFormatter.formatAriary(log.amountMga)} • Rôle : ${log.actorRole}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
