package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PropertyType
import com.example.data.model.TransactionType
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.Spacing

@Composable
fun CreateAlertDialog(
    initialCity: String = "",
    initialQuery: String = "",
    initialPropertyType: PropertyType? = null,
    initialTransactionType: TransactionType? = null,
    initialMaxPrice: Double? = null,
    onConfirm: (
        title: String,
        query: String,
        city: String,
        propertyType: PropertyType?,
        transactionType: TransactionType?,
        maxPrice: Double?,
        minArea: Double?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember {
        mutableStateOf(
            if (initialCity.isNotBlank()) "Alerte $initialCity"
            else if (initialPropertyType != null) "Alerte ${initialPropertyType.label}"
            else "Mon alerte personnalisée"
        )
    }
    var city by remember { mutableStateOf(initialCity) }
    var query by remember { mutableStateOf(initialQuery) }
    var selectedType by remember { mutableStateOf<PropertyType?>(initialPropertyType) }
    var selectedTransaction by remember { mutableStateOf<TransactionType?>(initialTransactionType) }
    var maxPriceText by remember { mutableStateOf(initialMaxPrice?.toLong()?.toString() ?: "") }
    var minAreaText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.xl),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.sm))
                Text(
                    text = "Créer une alerte personnalisée",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Text(
                    text = "Recevez des notifications dès qu'un nouveau bien correspondant à vos critères est publié.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (errorMessage != null) {
                    Text(text = errorMessage!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titre de l'alerte") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("alert_title_input")
                )

                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("Ville ou district (ex: Antananarivo, Nosy Be)") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("alert_city_input")
                )

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Mots-clés (optionnel)") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Type d'opération :", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    FilterChip(
                        selected = selectedTransaction == null,
                        onClick = { selectedTransaction = null },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selectedTransaction == null),
                        label = { Text("Toutes", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                    )
                    FilterChip(
                        selected = selectedTransaction == TransactionType.RENT,
                        onClick = { selectedTransaction = TransactionType.RENT },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selectedTransaction == TransactionType.RENT),
                        label = { Text("Location", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                    )
                    FilterChip(
                        selected = selectedTransaction == TransactionType.SALE,
                        onClick = { selectedTransaction = TransactionType.SALE },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selectedTransaction == TransactionType.SALE),
                        label = { Text("Vente", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                    )
                }

                Text("Type de bien :", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = selectedType == null,
                        onClick = { selectedType = null },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selectedType == null),
                        label = { Text("Tous", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                    )
                    FilterChip(
                        selected = selectedType == PropertyType.APARTMENT,
                        onClick = { selectedType = PropertyType.APARTMENT },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selectedType == PropertyType.APARTMENT),
                        label = { Text("Appartement", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                    )
                    FilterChip(
                        selected = selectedType == PropertyType.HOUSE,
                        onClick = { selectedType = PropertyType.HOUSE },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selectedType == PropertyType.HOUSE),
                        label = { Text("Maison", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                    )
                    FilterChip(
                        selected = selectedType == PropertyType.LAND,
                        onClick = { selectedType = PropertyType.LAND },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(selectedType == PropertyType.LAND),
                        label = { Text("Terrain", fontSize = 11.sp, fontWeight = FontWeight.Medium) }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(
                        value = maxPriceText,
                        onValueChange = { maxPriceText = it },
                        label = { Text("Budget max (Ar)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.weight(1f).testTag("alert_price_input")
                    )

                    OutlinedTextField(
                        value = minAreaText,
                        onValueChange = { minAreaText = it },
                        label = { Text("Surf. min (m²)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorMessage = "Veuillez donner un titre à votre alerte."
                        return@Button
                    }
                    val maxP = maxPriceText.toDoubleOrNull()
                    val minA = minAreaText.toDoubleOrNull()
                    onConfirm(
                        title.trim(),
                        query.trim(),
                        city.trim(),
                        selectedType,
                        selectedTransaction,
                        maxP,
                        minA
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(CornerRadius.md),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("save_alert_btn")
            ) {
                Text("Activer cette alerte", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}
