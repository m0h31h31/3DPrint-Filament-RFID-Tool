package com.m0h31h31.bamburfidreader.data

import com.m0h31h31.bamburfidreader.AppLanguage
import com.m0h31h31.bamburfidreader.utils.ConfigManager
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class CatalogNamesTest {
    @Test
    fun resolvesRegionalAndLegacyLanguageCodesWithoutReloadingTheCatalog() {
        CatalogNames.update(
            """{"data":[
                {"fila_id":"SAMPLE","color_code":"B01","fila_color_name":{
                    "pt":"Genérico","pt-BR":"Marrom","pt-PT":"Castanho","he":"חום","id":"Cokelat",
                    "nb":"Brun","fil":"Kayumanggi"
                }},
                {"fila_id":"SAMPLE","color_code":"B02","fila_color_name":{"pt":"Azul"}}
            ]}"""
        )
        fun resolve(tag: String, code: String = "B01") = CatalogNames.color(
            "sample", code, "", "", Locale.forLanguageTag(tag)
        )
        assertEquals("Marrom", resolve("pt-BR"))
        assertEquals("Castanho", resolve("pt-PT"))
        assertEquals("Azul", resolve("pt-BR", "B02"))
        assertEquals("חום", resolve("iw-IL"))
        assertEquals("Cokelat", resolve("in-ID"))
        assertEquals("Brun", resolve("no-NO"))
        assertEquals("Kayumanggi", resolve("tl-PH"))
    }

    @Test
    fun downloadedNoticesUseMatchingRegionalTranslationsOnly() {
        val bundled = JSONObject("""{"messageEn":"User","messagePtPT":"Utilizador","messagePtBR":"Usuário"}""")
        val current = JSONObject("""{"messageEn":"User","messagePtBR":"Pessoa"}""")
        fun resolve(tag: String) = ConfigManager.localizedNotice(
            current, "message", requireNotNull(AppLanguage.forLocale(Locale.forLanguageTag(tag)))
        ) { bundled }
        assertEquals("Pessoa", resolve("pt-BR"))
        assertEquals("Utilizador", resolve("pt-PT"))
        current.put("messageEn", "Customer")
        assertEquals("Customer", resolve("pt-PT"))
    }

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
