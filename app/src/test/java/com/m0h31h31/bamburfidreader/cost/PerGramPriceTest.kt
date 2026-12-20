package com.m0h31h31.bamburfidreader.cost

import org.junit.Assert.assertEquals
import org.junit.Test

class PerGramPriceTest {
    @Test
    fun parsesAndFormatsThreeDecimalYuanPerGram() {
        assertEquals(67L, PerGramPrice.parse("0.067"))
        assertEquals(850L, PerGramPrice.parse("0.850"))
        assertEquals("0.067", PerGramPrice.toPlain(67L, java.util.Locale.US))
        assertEquals("0.850", PerGramPrice.toPlain(850L, java.util.Locale.US))
    }

    @Test
    fun defaultMaterialPricesUseSpecificFilamentTypes() {
        assertEquals(67L, MaterialPriceSeeder.defaultPricePerGram("PLA Basic", "PLA"))
        assertEquals(102L, MaterialPriceSeeder.defaultPricePerGram("ABS-GF", "ABS"))
        assertEquals(850L, MaterialPriceSeeder.defaultPricePerGram("PPA-GF", "PPA"))
        assertEquals(172L, MaterialPriceSeeder.defaultPricePerGram("Support For PLA-PETG", "Support"))
    }

    @Test
    fun localizedDigitsWorkForWeightTimeAndPrices() {
        val arabic = java.util.Locale.forLanguageTag("ar-EG-u-nu-arab")
        assertEquals(1234L, Money.parse("١٢٫٣٤", arabic))
        assertEquals(67L, PerGramPrice.parse("٠٫٠٦٧", arabic))
        assertEquals(2.5, "٢٫٥".toCostDecimalOrNull(arabic)!!, 0.0)
        assertEquals(null, Money.parse("١٬٠٠٠", arabic))
        assertEquals(null, Money.parse("١٢٫٣.٤", arabic))
        assertEquals(1234L, Money.parse("१२.३४", java.util.Locale.forLanguageTag("hi-IN")))
    }

    @Test
    fun localizedMoneyAndPerGramInputsRoundTripWithoutChangingUnits() {
        for (tag in listOf("de-DE", "fr-FR", "es-ES")) {
            val locale = java.util.Locale.forLanguageTag(tag)
            assertEquals("0,067", PerGramPrice.toPlain(67L, locale))
            assertEquals(67L, PerGramPrice.parse("0,067", locale))
            assertEquals(67L, PerGramPrice.parse("0.067", locale))
            assertEquals(1234L, Money.parse("12,34", locale))
            assertEquals(1234L, Money.parse("12.34", locale))
            assertEquals("-$12,34", Money.format(-1234L, locale))
            assertEquals(-1234L, Money.parse(Money.format(-1234L, locale), locale))
            assertEquals(null, Money.parse("12.34,5", locale))
            assertEquals(null, Money.parse("NaN", locale))
            assertEquals(2.5, "2,5".toCostDecimalOrNull(locale)!!, 0.0)
        }
        assertEquals(null, Money.parse("1,000", java.util.Locale.US))
        assertEquals("$12.34", Money.format(1234L, java.util.Locale.US))
    }
}
