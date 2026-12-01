package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ContractEvent
import com.example.data.model.ContractStatus
import com.example.data.model.Property
import com.example.data.model.PropertyContract
import com.example.data.model.PropertyInquiryWithDetails
import com.example.data.model.TransactionType
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ContractCard(
    contract: PropertyContract,
    propertyTitle: String = "Bien immobilier",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(CornerRadius.lg),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("contract_card_${contract.id}")
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(CornerRadius.pill),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = contract.contractReference,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp)
                    )
                }

                ContractStatusPill(status = contract.status)
            }

            Spacer(modifier = Modifier.height(Spacing.xs))

            Text(
                text = propertyTitle,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Client : ${contract.clientName}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (contract.clientConfirmedAt != null) {
                    Text(
                        text = "Accord client ✓",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = DesignColors.Success
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.sm))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (contract.contractType == TransactionType.RENT) "Loyer mensuel" else "Montant de la vente",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = contract.formattedAmount,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (contract.contractType == TransactionType.SALE) DesignColors.Sale else DesignColors.Rent
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Event,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Du ${contract.startDate}" + if (contract.endDate.isNotBlank()) " au ${contract.endDate}" else "",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun ContractStatusPill(status: ContractStatus) {
    val (bg, fg) = when (status) {
        ContractStatus.ACTIVE -> Color(0xFFDCFCE7) to Color(0xFF166534)
        ContractStatus.COMPLETED -> Color(0xFFE0E7FF) to Color(0xFF3730A3)
        ContractStatus.DRAFT -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        ContractStatus.CANCELLED -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
    }

    Surface(
        shape = RoundedCornerShape(CornerRadius.pill),
        color = bg
    ) {
        Text(
            text = status.label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp)
        )
    }
}

@Composable
fun ContractDetailDialog(
    contract: PropertyContract,
    propertyTitle: String,
    contractEvents: List<ContractEvent> = emptyList(),
    canManageStatus: Boolean = true,
    canConfirmAsClient: Boolean = false,
    onConfirmAsClient: () -> Unit = {},
    onOpenPayments: (() -> Unit)? = null,
    onStatusChange: (ContractStatus, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pendingStatusChange by remember { mutableStateOf<ContractStatus?>(null) }
    var statusReasonText by remember { mutableStateOf("") }
    var reasonError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.sm))
                Column {
                    Text(
                        text = "Contrat officiel ${contract.contractReference}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (contract.contractType == TransactionType.RENT) "Bail d'habitation certifié MadaImmo" else "Acte notarié de vente immobilière",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Surface(
                    shape = RoundedCornerShape(CornerRadius.md),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(Spacing.md)) {
                        Text(text = "Bien concerné : $propertyTitle", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(Spacing.xs))
                        Text(text = "Bénéficiaire : ${contract.clientName}", fontSize = 12.sp)
                        if (contract.clientPhone.isNotBlank()) {
                            Text(text = "Tél : ${contract.clientPhone}", fontSize = 12.sp)
                        }
                        if (contract.clientEmail.isNotBlank()) {
                            Text(text = "Email : ${contract.clientEmail}", fontSize = 12.sp)
                        }
                        if (contract.commissionRate > 0.0) {
                            Text(text = "Taux commission appliqué : ${contract.commissionRate}%", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = if (contract.clientConfirmedAt != null) {
                                "Accord client confirmé le ${SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date(contract.clientConfirmedAt))}"
                            } else {
                                "En attente de confirmation par le client"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (contract.clientConfirmedAt != null) DesignColors.Success else DesignColors.Warning
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(text = "Montant contractuel :", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(text = contract.formattedAmount, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                    }

                    if (contract.depositAmount > 0) {
                        Column {
                            Text(text = "Dépôt de garantie / Acompte :", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = contract.formattedDeposit, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }

                Text(
                    text = "Période : Du ${contract.startDate}" + if (contract.endDate.isNotBlank()) " au ${contract.endDate}" else " (Durée indéterminée)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )

                if (contract.cancellationReason.isNotBlank()) {
                    Text(
                        text = "Motif de résiliation : ${contract.cancellationReason}",
                        fontSize = 11.sp,
                        color = DesignColors.Error,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (contract.specialTerms.isNotBlank()) {
                    Text(text = "Clauses particulières :", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.sm),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = contract.specialTerms,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(Spacing.sm),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (canConfirmAsClient && contract.clientConfirmedAt == null && contract.status != ContractStatus.CANCELLED) {
                    Button(
                        onClick = onConfirmAsClient,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Success),
                        modifier = Modifier.fillMaxWidth().testTag("client_confirm_contract_btn")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Confirmer mon contrat", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                if (onOpenPayments != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenPayments()
                        },
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier.fillMaxWidth().testTag("contract_open_payments_btn")
                    ) {
                        Icon(Icons.Default.MonetizationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Voir échéancier & paiements MGA", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                if (canManageStatus) {
                    Spacer(modifier = Modifier.height(Spacing.xs))
                    Text(text = "Modifier le statut du contrat :", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        ContractStatus.entries.forEach { st ->
                            FilterChip(
                                selected = contract.status == st,
                                onClick = {
                                    if (st != contract.status) {
                                        statusReasonText = ""
                                        reasonError = null
                                        pendingStatusChange = st
                                    }
                                },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(contract.status == st),
                                label = { Text(st.label, fontSize = 10.sp, fontWeight = FontWeight.Medium) }
                            )
                        }
                    }
                }

                if (contractEvents.isNotEmpty()) {
                    Text(text = "Historique du contrat :", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    contractEvents.take(6).forEach { ev ->
                        val dateTxt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date(ev.timestamp))
                        Text(
                            text = "• $dateTxt — ${ev.description} (${ev.actorName})",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(CornerRadius.md)
            ) {
                Text("Fermer")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    val shareText = "Contrat MadaImmo ${contract.contractReference}\nBien : $propertyTitle\nBénéficiaire : ${contract.clientName}\nMontant : ${contract.formattedAmount}\nStatut : ${contract.status.label}"
                    val sendIntent = android.content.Intent().apply {
                        action = android.content.Intent.ACTION_SEND
                        putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                        type = "text/plain"
                    }
                    val shareIntent = android.content.Intent.createChooser(sendIntent, "Partager le contrat")
                    context.startActivity(shareIntent)
                },
                shape = RoundedCornerShape(CornerRadius.md)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text("Partager")
            }
        }
    )

    if (pendingStatusChange != null) {
        val targetStatus = pendingStatusChange!!
        AlertDialog(
            onDismissRequest = { pendingStatusChange = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text("Confirmer le changement de statut", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "Passer le contrat ${contract.contractReference} de « ${contract.status.label} » à « ${targetStatus.label} » ?",
                        fontSize = 13.sp
                    )
                    if (reasonError != null) {
                        Text(text = reasonError!!, color = DesignColors.Error, fontSize = 11.sp)
                    }
                    OutlinedTextField(
                        value = statusReasonText,
                        onValueChange = {
                            statusReasonText = it
                            if (it.isNotBlank()) reasonError = null
                        },
                        label = {
                            Text(if (targetStatus == ContractStatus.CANCELLED) "Motif de résiliation (obligatoire) *" else "Note / commentaire (optionnel)")
                        },
                        minLines = 2,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(CornerRadius.md),
                    onClick = {
                        if (targetStatus == ContractStatus.CANCELLED && statusReasonText.trim().isBlank()) {
                            reasonError = "Un motif est obligatoire pour résilier ce contrat."
                            return@Button
                        }
                        onStatusChange(targetStatus, statusReasonText.trim())
                        pendingStatusChange = null
                    }
                ) {
                    Text("Confirmer", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingStatusChange = null }) { Text("Annuler") }
            }
        )
    }
}

@Composable
fun NewContractDialog(
    properties: List<Property>,
    preselectedPropertyId: Long? = null,
    inquiryApplicant: PropertyInquiryWithDetails? = null,
    onConfirm: (
        propertyId: Long,
        clientName: String,
        clientEmail: String,
        clientPhone: String,
        contractType: TransactionType,
        amount: Double,
        depositAmount: Double,
        startDate: String,
        endDate: String,
        specialTerms: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedPropertyId by remember {
        mutableStateOf(preselectedPropertyId ?: properties.firstOrNull()?.id ?: 0L)
    }
    val targetProperty = properties.find { it.id == selectedPropertyId }

    var clientName by remember { mutableStateOf(inquiryApplicant?.applicant?.fullName ?: inquiryApplicant?.inquiry?.applicantName ?: "") }
    var clientEmail by remember { mutableStateOf(inquiryApplicant?.applicant?.email ?: inquiryApplicant?.inquiry?.applicantEmail ?: "") }
    var clientPhone by remember { mutableStateOf(inquiryApplicant?.applicant?.phone ?: inquiryApplicant?.inquiry?.applicantPhone ?: "") }
    var contractType by remember {
        mutableStateOf(targetProperty?.transactionType ?: TransactionType.RENT)
    }
    var amountText by remember {
        mutableStateOf((inquiryApplicant?.inquiry?.proposedPrice ?: targetProperty?.price ?: 0.0).toLong().toString())
    }
    var depositText by remember {
        mutableStateOf(if (contractType == TransactionType.RENT) ((inquiryApplicant?.inquiry?.proposedPrice ?: targetProperty?.price ?: 0.0) * 2).toLong().toString() else "0")
    }
    var startDate by remember { mutableStateOf("01/12/2026") }
    var endDate by remember { mutableStateOf(if (contractType == TransactionType.RENT) "30/11/2027" else "") }
    var terms by remember {
        mutableStateOf(
            if (contractType == TransactionType.RENT)
                "Bail d'habitation loi Malagasy. Paiement avant le 5 du mois. Charges de copropriété comprises."
            else
                "Vente en l'état sous acte authentique de Maître Notaire avec remise du certificat juridique."
        )
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = {
            Text(text = "Rédiger un contrat officiel", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                if (errorText != null) {
                    Text(text = errorText!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }

                Text("Bien immobilier concerné :", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                if (properties.size > 1 && inquiryApplicant == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        properties.forEach { p ->
                            FilterChip(
                                selected = p.id == selectedPropertyId,
                                onClick = {
                                    selectedPropertyId = p.id
                                    contractType = p.transactionType
                                    amountText = p.price.toLong().toString()
                                },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                border = madaChipBorder(p.id == selectedPropertyId),
                                label = { Text("${p.title} (${p.city})", fontSize = 11.sp, maxLines = 1, fontWeight = FontWeight.Medium) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else if (targetProperty != null) {
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.sm),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${targetProperty.title} (${targetProperty.city})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(Spacing.sm)
                        )
                    }
                }

                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("Nom du locataire ou acquéreur") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("contract_client_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(
                        value = clientPhone,
                        onValueChange = { clientPhone = it },
                        label = { Text("Téléphone") },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = clientEmail,
                        onValueChange = { clientEmail = it },
                        label = { Text("Email") },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text(if (contractType == TransactionType.RENT) "Loyer (Ar/mois)" else "Prix vente (Ar)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.weight(1f).testTag("contract_amount_input")
                    )

                    OutlinedTextField(
                        value = depositText,
                        onValueChange = { depositText = it },
                        label = { Text(if (contractType == TransactionType.RENT) "Caution (Ar)" else "Acompte (Ar)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("Date de début") },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text("Date d'échéance") },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = terms,
                    onValueChange = { terms = it },
                    label = { Text("Conditions et clauses particulières") },
                    minLines = 3,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amountVal = amountText.toDoubleOrNull()
                    if (amountVal == null || amountVal <= 0) {
                        errorText = "Veuillez saisir un montant valide."
                        return@Button
                    }
                    if (clientName.isBlank()) {
                        errorText = "Veuillez indiquer le nom du client."
                        return@Button
                    }
                    onConfirm(
                        selectedPropertyId,
                        clientName.trim(),
                        clientEmail.trim(),
                        clientPhone.trim(),
                        contractType,
                        amountVal,
                        depositText.toDoubleOrNull() ?: 0.0,
                        startDate.trim(),
                        endDate.trim(),
                        terms.trim()
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(CornerRadius.md),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("submit_contract_btn")
            ) {
                Text("Générer et activer le contrat", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}
