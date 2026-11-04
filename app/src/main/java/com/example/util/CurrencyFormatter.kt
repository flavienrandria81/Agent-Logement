package com.example.util

import com.example.data.model.TransactionType
import java.text.NumberFormat
import java.util.Locale

/**
 * Formateur centralisé et réutilisable pour la monnaie officielle de Madagascar (Ariary / MGA).
 * Garantit un affichage uniforme conforme aux normes françaises et malgaches :
 * séparateurs d'espaces pour les milliers, manipulation en Long pour éviter les débordements d'entiers.
 */
object CurrencyFormatter {
    const val CURRENCY_CODE = "MGA"
    const val CURRENCY_SYMBOL = "Ar"

    private val numberFormat: NumberFormat = NumberFormat.getIntegerInstance(Locale.FRANCE).apply {
        isGroupingUsed = true
    }

    /**
     * Formate un montant numérique en Ariary avec séparateurs de milliers.
     * Exemple : 250000.0 -> "250 000 Ar"
     */
    fun formatAriary(amount: Double, withUnit: Boolean = true): String {
        val formatted = numberFormat.format(amount.toLong()).replace(',', ' ')
        return if (withUnit) "$formatted $CURRENCY_SYMBOL" else formatted
    }

    /**
     * Formate un montant selon le type de transaction (Location ou Vente).
     * Exemple Location : "2 500 000 Ar / mois"
     * Exemple Vente : "650 000 000 Ar"
     */
    fun formatPrice(amount: Double, transactionType: TransactionType, customCurrency: String? = null): String {
        val unit = if (!customCurrency.isNullOrBlank()) customCurrency else CURRENCY_SYMBOL
        val formatted = numberFormat.format(amount.toLong()).replace(',', ' ')
        return if (transactionType == TransactionType.RENT) {
            "$formatted $unit / mois"
        } else {
            "$formatted $unit"
        }
    }

    fun formatRent(amount: Double, customCurrency: String? = null): String {
        return formatPrice(amount, TransactionType.RENT, customCurrency)
    }

    fun formatSale(amount: Double, customCurrency: String? = null): String {
        return formatPrice(amount, TransactionType.SALE, customCurrency)
    }

    /**
     * Formatage compact pour badges, filtres rapides et graphiques.
     * Exemples : 2 500 000 -> "2,5M Ar", 650 000 000 -> "650M Ar"
     */
    fun formatCompact(amount: Double): String {
        val abs = Math.abs(amount)
        return when {
            abs >= 1_000_000_000.0 -> {
                val b = amount / 1_000_000_000.0
                if (b % 1.0 == 0.0) "${b.toLong()} Mrd $CURRENCY_SYMBOL" else "%.1f Mrd $CURRENCY_SYMBOL".format(Locale.FRANCE, b)
            }
            abs >= 1_000_000.0 -> {
                val m = amount / 1_000_000.0
                if (m % 1.0 == 0.0) "${m.toLong()}M $CURRENCY_SYMBOL" else "%.1fM $CURRENCY_SYMBOL".format(Locale.FRANCE, m)
            }
            abs >= 1_000.0 -> {
                val k = amount / 1_000.0
                if (k % 1.0 == 0.0) "${k.toLong()}k $CURRENCY_SYMBOL" else "%.0fk $CURRENCY_SYMBOL".format(Locale.FRANCE, k)
            }
            else -> formatAriary(amount)
        }
    }
}
