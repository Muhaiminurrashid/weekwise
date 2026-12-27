package com.weekwise.app.core.util

import java.math.BigDecimal
import java.math.RoundingMode

data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val name: String,
    val decimalDigits: Int = 2
)

object CurrencyFormatter {
    private val HUNDRED = BigDecimal(100)

    val supportedCurrencies = listOf(
        CurrencyInfo("BDT", "৳", "Bangladeshi Taka"),
        CurrencyInfo("USD", "$", "US Dollar"),
        CurrencyInfo("EUR", "€", "Euro"),
        CurrencyInfo("GBP", "£", "British Pound"),
        CurrencyInfo("INR", "₹", "Indian Rupee"),
        CurrencyInfo("JPY", "¥", "Japanese Yen", decimalDigits = 0),
        CurrencyInfo("CAD", "C$", "Canadian Dollar"),
        CurrencyInfo("AUD", "A$", "Australian Dollar")
    )

    private val currencyByCode: Map<String, CurrencyInfo> =
        supportedCurrencies.associateBy { it.code }

    fun symbolFor(code: String): String =
        currencyByCode[code]?.symbol ?: "৳"

    fun decimalDigitsFor(code: String): Int =
        currencyByCode[code]?.decimalDigits ?: 2

    fun format(
        amountMinor: Long,
        currencyCode: String = "BDT",
        showDecimalsIfWhole: Boolean = false,
        showPlusSign: Boolean = false
    ): String {
        val info = currencyByCode[currencyCode]
        val symbol = info?.symbol ?: "৳"
        val decimalDigits = info?.decimalDigits ?: 2

        val isNegative = amountMinor < 0L
        val wholePart: Long
        val fractionPart: Int
        if (amountMinor == Long.MIN_VALUE) {
            // Avoid -Long.MIN_VALUE overflow: |Long.MIN_VALUE| = 9223372036854775808
            wholePart = 92_233_720_368_547_758L
            fractionPart = 8
        } else {
            val absMinor = if (isNegative) -amountMinor else amountMinor
            wholePart = absMinor / 100L
            fractionPart = (absMinor % 100L).toInt()
        }

        val prefix = when {
            isNegative -> "-$symbol"
            showPlusSign && amountMinor > 0L -> "+$symbol"
            else -> symbol
        }

        val sb = StringBuilder(24)
        sb.append(prefix)
        appendGroupedLong(sb, wholePart)

        if (decimalDigits > 0 && (fractionPart != 0 || showDecimalsIfWhole)) {
            sb.append('.')
            if (fractionPart < 10) sb.append('0')
            sb.append(fractionPart)
        }
        return sb.toString()
    }

    /**
     * Compact currency label for tight spaces like bar-chart headers (e.g., ৳1.2k, $450, ৳2.5M).
     */
    fun formatCompact(
        amountMinor: Long,
        currencyCode: String = "BDT"
    ): String {
        val symbol = symbolFor(currencyCode)
        val isNegative = amountMinor < 0L
        val absMinor = if (amountMinor == Long.MIN_VALUE) Long.MAX_VALUE else if (isNegative) -amountMinor else amountMinor
        val major = absMinor / 100.0
        val sign = if (isNegative) "-" else ""

        return when {
            major >= 1_000_000.0 -> {
                val scaled = ((major / 100_000.0).toLong())
                val whole = scaled / 10
                val tenth = scaled % 10
                if (tenth == 0L) "$sign$symbol${whole}M" else "$sign$symbol$whole.${tenth}M"
            }
            major >= 1_000.0 -> {
                val scaled = ((major / 100.0).toLong())
                val whole = scaled / 10
                val tenth = scaled % 10
                if (tenth == 0L) "$sign$symbol${whole}k" else "$sign$symbol$whole.${tenth}k"
            }
            else -> format(amountMinor, currencyCode, showDecimalsIfWhole = false)
        }
    }

    private fun appendGroupedLong(sb: StringBuilder, value: Long) {
        val digits = value.toString()
        val len = digits.length
        for (i in 0 until len) {
            if (i > 0 && (len - i) % 3 == 0) {
                sb.append(',')
            }
            sb.append(digits[i])
        }
    }

    fun parseToMinorUnits(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun minorToEditableString(amountMinor: Long): String {
        if (amountMinor <= 0L) return ""
        val bd = BigDecimal(amountMinor).divide(HUNDRED, 2, RoundingMode.HALF_UP)
        return if (amountMinor % 100L == 0L) {
            bd.setScale(0, RoundingMode.UNNECESSARY).toPlainString()
        } else {
            bd.stripTrailingZeros().toPlainString()
        }
    }
}
