package com.m0h31h31.bamburfidreader.cost

import com.m0h31h31.bamburfidreader.AppLanguage
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Locale

internal fun numberLocale(): Locale =
    Locale.getDefault().takeIf { AppLanguage.forLocale(it) != null } ?: Locale.ENGLISH

// A localized keyboard may use Arabic-Indic digits and the locale's decimal separator.
// Keep accepting an ASCII period, but do not strip grouping separators.
private fun String.normalizedCostInput(locale: Locale): String {
    val decimal = DecimalFormatSymbols.getInstance(locale).decimalSeparator
    return buildString {
        for (char in this@normalizedCostInput.trim()) {
            append(when {
                char == decimal -> '.'
                char.isDigit() -> '0' + char.digitToInt()
                else -> char
            })
        }
    }
}

internal fun String.toCostDecimalOrNull(locale: Locale = numberLocale()): Double? =
    normalizedCostInput(locale).toDoubleOrNull()?.takeIf { it.isFinite() }

internal fun String.withCostDecimal(locale: Locale = numberLocale()): String =
    replace('.', DecimalFormatSymbols.getInstance(locale).decimalSeparator)

// Scale the typed decimal exactly. Math.round(Double) loses decimal ties and
// silently clamps oversized inputs to Long.MAX_VALUE.
internal fun String.toScaledCostOrNull(scale: Int, locale: Locale): Long? {
    val raw = normalizedCostInput(locale)
    if (raw.any { it !in '0'..'9' && it != '.' && it != '-' && it != '+' }) return null
    val decimal = raw.toBigDecimalOrNull() ?: return null
    val rounding = if (decimal.signum() < 0) RoundingMode.HALF_DOWN else RoundingMode.HALF_UP
    return try {
        decimal.movePointRight(scale).setScale(0, rounding).longValueExact()
    } catch (_: ArithmeticException) {
        null
    }
}

/** 金额(分)与显示/输入互转工具。 */
object Money {
    /** 货币符号:中文环境 ¥,其它 $。 */
    fun symbol(locale: Locale = numberLocale()): String =
        if (locale.language == "zh") "¥" else "$"

    /** 分 → "¥12.34" / "$12.34"(按当前语言)。 */
    fun format(cents: Long, locale: Locale = numberLocale()): String {
        val value = toPlain(cents, locale)
        return if (cents < 0) "-${symbol(locale)}${value.removePrefix("-")}" else "${symbol(locale)}$value"
    }

    /** 分 → "12.34"(用于输入框)。 */
    fun toPlain(cents: Long, locale: Locale = numberLocale()): String {
        return BigDecimal.valueOf(cents, 2).toPlainString().withCostDecimal(locale)
    }

    /** "12.34"/"12" → 分;非法返回 null。 */
    fun parse(text: String, locale: Locale = numberLocale()): Long? {
        val raw = text.trim()
        val amount = raw.removePrefix("-").removePrefix("¥").removePrefix("$").trim()
        val t = if (raw.startsWith("-")) "-$amount" else amount
        return t.toScaledCostOrNull(2, locale)
    }
}
