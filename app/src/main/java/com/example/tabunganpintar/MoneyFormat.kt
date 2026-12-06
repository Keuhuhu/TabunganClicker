package com.example.tabunganpintar

import android.content.res.Resources
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Suffixes and decimal mark for [formatCompactMoney], read from string resources so they follow the
 * app language: Indonesian K / Jt / M / T with a decimal comma, English K / M / B / T with a decimal
 * point. MainActivity calls [configure] in onCreate, which runs again after a language change.
 */
internal object MoneyText {
    var thousand = "K"
        private set
    var million = "Jt"
        private set
    var billion = "M"
        private set
    var trillion = "T"
        private set
    var decimalSeparator = ','
        private set

    fun configure(resources: Resources) {
        thousand = resources.getString(R.string.money_suffix_thousand)
        million = resources.getString(R.string.money_suffix_million)
        billion = resources.getString(R.string.money_suffix_billion)
        trillion = resources.getString(R.string.money_suffix_trillion)
        decimalSeparator = resources.getString(R.string.money_decimal_separator).firstOrNull() ?: ','
    }
}

/** Full Rupiah value with Indonesian grouping, e.g. Rp1.234.567, in both languages. */
internal fun formatMoney(amount: Long): String {
    val symbols = DecimalFormatSymbols(Locale.forLanguageTag("id-ID"))
    val formatter = DecimalFormat("#,##0", symbols)
    return if (amount < 0) "-Rp${formatter.format(-amount)}" else "Rp${formatter.format(amount)}"
}

/** Short Rupiah value, e.g. Rp2,3Jt in Indonesian or Rp2.3M in English. */
internal fun formatCompactMoney(amount: Long): String {
    val negative = amount < 0
    val value = if (amount == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(amount)
    val (divisor, suffix) = when {
        value >= 999_950_000_000L -> 1_000_000_000_000.0 to MoneyText.trillion
        value >= 999_950_000L -> 1_000_000_000.0 to MoneyText.billion
        value >= 999_950L -> 1_000_000.0 to MoneyText.million
        value >= 1_000L -> 1_000.0 to MoneyText.thousand
        else -> return formatMoney(amount)
    }
    val symbols = DecimalFormatSymbols(Locale.ROOT).apply { decimalSeparator = MoneyText.decimalSeparator }
    val formatter = DecimalFormat("0.#", symbols).apply { roundingMode = RoundingMode.HALF_UP }
    val prefix = if (negative) "-Rp" else "Rp"
    return "$prefix${formatter.format(value / divisor)}$suffix"
}
