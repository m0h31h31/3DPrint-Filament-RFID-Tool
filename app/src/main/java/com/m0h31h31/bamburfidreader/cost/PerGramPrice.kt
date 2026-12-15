package com.m0h31h31.bamburfidreader.cost

import java.util.Locale

/** Yuan-per-gram values stored as thousandths of a yuan per gram. */
object PerGramPrice {
    fun parse(text: String, locale: Locale = numberLocale()): Long? {
        val t = text.trim().removePrefix("¥").removePrefix("$").trim()
        return t.toScaledCostOrNull(3, locale)
    }

    fun toPlain(value: Long, locale: Locale = numberLocale()): String =
        java.math.BigDecimal.valueOf(value, 3).toPlainString().withCostDecimal(locale)

    fun materialCents(weightGrams: Double, pricePerGram: Long): Double =
        weightGrams * pricePerGram / 10.0
}
