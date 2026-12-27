package com.weekwise.app.core.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val name: String
)

object CurrencyFormatter {
    val supportedCurrencies = listOf(
        CurrencyInfo("BDT", "৳", "Bangladeshi Taka"),
        CurrencyInfo("USD", "$", "US Dollar"),
        CurrencyInfo("EUR", "€", "Euro"),
        CurrencyInfo("GBP", "£", "British Pound"),
        CurrencyInfo("INR", "₹", "Indian Rupee"),
        CurrencyInfo("JPY", "¥", "Japanese Yen"),
        CurrencyInfo("CAD", "C$", "Canadian Dollar"),
        CurrencyInfo("AUD", "A$", "Australian Dollar")
    )

    fun symbolFor(code: String): String =
        supportedCurrencies.firstOrNull { it.code == code }?.symbol ?: "৳"

    fun format(
        amountMinor: Long,
        currencyCode: String = "BDT",
        showDecimalsIfWhole: Boolean = false,
        showPlusSign: Boolean = false
    ): String {
        val symbol = symbolFor(currencyCode)
        val isNegative = amountMinor < 0
        val absMinor = abs(amountMinor)
        val decimal = BigDecimal(absMinor).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)

        val symbols = DecimalFormatSymbols(Locale.US)
        val hasFraction = absMinor % 100L != 0L
        val pattern = if (hasFraction || showDecimalsIfWhole) "#,##0.00" else "#,##0"
        val formattedNumber = DecimalFormat(pattern, symbols).format(decimal)

        val prefix = when {
            isNegative -> "-$symbol"
            showPlusSign && amountMinor > 0 -> "+$symbol"
            else -> symbol
        }
        return "$prefix$formattedNumber"
    }

    fun parseToMinorUnits(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun minorToEditableString(amountMinor: Long): String {
        if (amountMinor <= 0L) return ""
        val bd = BigDecimal(amountMinor).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
        return if (amountMinor % 100L == 0L) {
            bd.setScale(0, RoundingMode.UNNECESSARY).toPlainString()
        } else {
            bd.stripTrailingZeros().toPlainString()
        }
    }
}
