package com.m0h31h31.bamburfidreader.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class CatalogNamesTest {
    @Test
    fun resolvesLocalizedColorByMaterialAndNormalizedCodeWithEnglishFallback() {
        CatalogNames.update(
            """{"data":[
                {"fila_id":"SAMPLE","color_code":"B01","fila_color_name":{"zh":"浅蓝色","en":"Light blue","de":"Hellblau"}},
                {"fila_id":"OTHER","color_code":"B01","fila_color_name":{"de":"Blau"}},
                {"fila_id":"SAMPLE","fila_color_name":{"de":"Unbekannt"}}
            ]}"""
        )
        fun resolve(language: String) = CatalogNames.color(
            "sample", "A01-B1", "Light blue", "Light blue", Locale.forLanguageTag(language)
        )
        assertEquals("Hellblau", resolve("de-AT"))
        assertEquals("Light blue", resolve("fr-CA"))
        assertEquals("浅蓝色", resolve("zh-CN"))
        assertEquals("淺藍色", resolve("zh-Hant-HK"))
        assertEquals("Light blue", resolve("it-IT"))
        assertEquals("Blue", CatalogNames.color("SAMPLE", "", "蓝色", "Blue", Locale.GERMAN))
    }
}
