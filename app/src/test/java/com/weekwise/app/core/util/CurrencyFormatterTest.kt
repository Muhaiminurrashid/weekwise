package com.weekwise.app.core.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CurrencyFormatterTest {

    @Test
    fun `format handles zero, whole, fractional, negative, and plus sign`() {
        assertThat(CurrencyFormatter.format(0L, "BDT")).isEqualTo("৳0")
        assertThat(CurrencyFormatter.format(0L, "BDT", showDecimalsIfWhole = true)).isEqualTo("৳0.00")
        assertThat(CurrencyFormatter.format(125_000L, "USD")).isEqualTo("$1,250")
        assertThat(CurrencyFormatter.format(125_050L, "USD")).isEqualTo("$1,250.50")
        assertThat(CurrencyFormatter.format(125_005L, "USD")).isEqualTo("$1,250.05")
        assertThat(CurrencyFormatter.format(-50_000L, "EUR")).isEqualTo("-€500")
        assertThat(CurrencyFormatter.format(50_000L, "BDT", showPlusSign = true)).isEqualTo("+৳500")
    }

    @Test
    fun `format handles JPY zero-decimal currency and Long MIN_VALUE safely`() {
        assertThat(CurrencyFormatter.format(150_000L, "JPY", showDecimalsIfWhole = true)).isEqualTo("¥1,500")
        val minFormatted = CurrencyFormatter.format(Long.MIN_VALUE, "USD")
        assertThat(minFormatted).startsWith("-$")
    }

    @Test
    fun `formatCompact abbreviates thousands and millions cleanly`() {
        assertThat(CurrencyFormatter.formatCompact(45_000L, "BDT")).isEqualTo("৳450")
        assertThat(CurrencyFormatter.formatCompact(125_000L, "BDT")).isEqualTo("৳1.2k")
        assertThat(CurrencyFormatter.formatCompact(200_000L, "USD")).isEqualTo("$2k")
        assertThat(CurrencyFormatter.formatCompact(150_000_000L, "BDT")).isEqualTo("৳1.5M")
    }
}
