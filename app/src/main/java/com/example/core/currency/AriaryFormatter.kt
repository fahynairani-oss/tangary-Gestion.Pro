package com.example.core.currency

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Formateur monétaire pour l'Ariary malgache (MGA / Ar).
 * Utilise exclusivement des entiers Long pour éviter toute erreur d'arrondi en virgule flottante.
 */
object AriaryFormatter {
    private val symbols = DecimalFormatSymbols(Locale.FRENCH).apply {
        groupingSeparator = ' '
    }
    private val formatter = DecimalFormat("#,##0", symbols)

    fun format(amountAr: Long, withUnit: Boolean = true): String {
        val formatted = formatter.format(amountAr)
        return if (withUnit) "$formatted Ar" else formatted
    }

    fun formatSigned(amountAr: Long): String {
        val prefix = if (amountAr > 0) "+" else ""
        return "$prefix${format(amountAr, true)}"
    }

    fun formatCompact(amountAr: Long): String {
        val abs = kotlin.math.abs(amountAr)
        val sign = if (amountAr < 0L) "-" else ""
        return when {
            abs >= 1_000_000_000L -> "${sign}${abs / 1_000_000_000L} Md Ar"
            abs >= 1_000_000L -> {
                val tenths = (abs / 100_000L) % 10L
                val whole = abs / 1_000_000L
                if (tenths == 0L) "${sign}${whole} M Ar" else "${sign}${whole},${tenths} M Ar"
            }
            abs >= 10_000L -> "${sign}${abs / 1_000L} k Ar"
            else -> format(amountAr, true)
        }
    }

    fun parseToLong(input: String): Long? {
        val cleaned = input
            .replace("Ar", "", ignoreCase = true)
            .replace("MGA", "", ignoreCase = true)
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace(",", "")
            .replace(".", "")
            .trim()
        if (cleaned.isEmpty()) return null
        return cleaned.toLongOrNull()
    }
}
