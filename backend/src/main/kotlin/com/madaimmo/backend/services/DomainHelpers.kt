package com.madaimmo.backend.services

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.security.PasswordHasher
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

object MadagascarGeoValidator {
    const val MIN_LAT = -26.0
    const val MAX_LAT = -11.5
    const val MIN_LON = 43.0
    const val MAX_LON = 51.0

    fun validateCoordinates(latitude: Double?, longitude: Double?) {
        if ((latitude == null) != (longitude == null)) {
            throw BadRequestException("Les coordonnées latitude et longitude doivent être fournies ensemble ou rester toutes deux nulles.")
        }
        if (latitude != null && longitude != null) {
            if (latitude.isNaN() || longitude.isNaN() ||
                latitude < MIN_LAT || latitude > MAX_LAT ||
                longitude < MIN_LON || longitude > MAX_LON
            ) {
                throw BadRequestException(
                    "Coordonnées géographiques hors de Madagascar (attendu lat [$MIN_LAT..$MAX_LAT], lon [$MIN_LON..$MAX_LON])."
                )
            }
        }
    }
}

object MoneyMath {
    val HUNDRED: BigDecimal = BigDecimal("100.00")

    fun money(value: Double): BigDecimal {
        if (value.isNaN() || value.isInfinite()) {
            throw BadRequestException("Montant financier invalide.")
        }
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP)
    }

    fun money(value: BigDecimal): BigDecimal = value.setScale(2, RoundingMode.HALF_UP)

    fun percentOf(baseAmount: BigDecimal, ratePercent: BigDecimal): BigDecimal =
        baseAmount.multiply(ratePercent)
            .divide(HUNDRED, 2, RoundingMode.HALF_UP)

    fun splitCommission(
        totalCommission: BigDecimal,
        agentSharePercent: BigDecimal
    ): Pair<BigDecimal, BigDecimal> {
        val total = money(totalCommission)
        val agentAmount = total.multiply(agentSharePercent)
            .divide(HUNDRED, 2, RoundingMode.HALF_UP)
        val platformAmount = money(total.subtract(agentAmount))
        return agentAmount to platformAmount
    }
}

object DateTimeUtils {
    private val frenchDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    fun nowUtc(): OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC)

    fun fromMillis(millis: Long): OffsetDateTime =
        OffsetDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC)

    fun OffsetDateTime.toEpochMillis(): Long = this.toInstant().toEpochMilli()

    fun parseLocalDate(raw: String): LocalDate {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            throw BadRequestException("La date est obligatoire.")
        }
        return runCatching { LocalDate.parse(trimmed) }
            .recoverCatching { LocalDate.parse(trimmed, frenchDateFormatter) }
            .getOrElse {
                throw BadRequestException("Format de date invalide '$raw' (attendu YYYY-MM-DD ou DD/MM/YYYY).")
            }
    }

    fun parseUuidOrNull(raw: String?): UUID? {
        if (raw.isNullOrBlank()) return null
        return runCatching { UUID.fromString(raw.trim()) }.getOrElse {
            throw BadRequestException("Identifiant UUID invalide : $raw")
        }
    }

    fun formatReceiptNumber(txId: Long): String =
        "QUITT-MDG-${LocalDate.now(ZoneOffset.UTC).year}-${txId.toString().padStart(6, '0')}"

    fun formatContractReference(): String =
        "CTR-MDG-${LocalDate.now(ZoneOffset.UTC).year}-${PasswordHasher.generateNumericOtp(6)}"
}
