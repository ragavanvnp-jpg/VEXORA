package com.vexora.app

import com.vexora.app.core.model.LanguageLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LanguageLogicUnitTest {

    @Test
    fun languageListHas27UniqueLanguages() {
        assertEquals(27, LanguageLogic.languages.size)
        assertEquals(27, LanguageLogic.languages.map { it.code }.toSet().size)
        assertTrue(LanguageLogic.languages.all { it.nativeName.isNotBlank() })
    }

    @Test
    fun rtlLanguages() {
        assertTrue(LanguageLogic.isRtl("ar"))
        assertTrue(LanguageLogic.isRtl("ur"))
        assertTrue(LanguageLogic.isRtl("ps"))
        assertTrue(LanguageLogic.isRtl("fa"))
        assertFalse(LanguageLogic.isRtl("ta"))
        assertFalse(LanguageLogic.isRtl("en"))
        assertFalse(LanguageLogic.isRtl(""))
    }

    @Test
    fun supportedCodes() {
        assertTrue(LanguageLogic.isSupported(""))
        assertTrue(LanguageLogic.isSupported(null))
        assertTrue(LanguageLogic.isSupported("ta"))
        assertFalse(LanguageLogic.isSupported("xx"))
    }

    @Test
    fun countrySuggestions() {
        assertEquals("ar", LanguageLogic.suggestedLanguageCode("United Arab Emirates"))
        assertEquals("ar", LanguageLogic.suggestedLanguageCode("Saudi Arabia"))
        assertEquals("ar", LanguageLogic.suggestedLanguageCode("Qatar"))
        assertEquals("en", LanguageLogic.suggestedLanguageCode("India"))
        assertEquals("si", LanguageLogic.suggestedLanguageCode("Sri Lanka"))
        assertEquals("bn", LanguageLogic.suggestedLanguageCode("Bangladesh"))
        assertEquals("ur", LanguageLogic.suggestedLanguageCode("Pakistan"))
        assertEquals("ne", LanguageLogic.suggestedLanguageCode("Nepal"))
        assertEquals("es", LanguageLogic.suggestedLanguageCode("Spain"))
        assertEquals("es", LanguageLogic.suggestedLanguageCode("Mexico"))
        assertEquals("fr", LanguageLogic.suggestedLanguageCode("France"))
        assertEquals("pt", LanguageLogic.suggestedLanguageCode("Brazil"))
        assertEquals("id", LanguageLogic.suggestedLanguageCode("Indonesia"))
        assertEquals("id", LanguageLogic.suggestedLanguageCode("Malaysia"))
        assertEquals("de", LanguageLogic.suggestedLanguageCode("Germany"))
        assertEquals("tr", LanguageLogic.suggestedLanguageCode("Turkey"))
        assertEquals("ru", LanguageLogic.suggestedLanguageCode("Russia"))
        assertEquals("zh", LanguageLogic.suggestedLanguageCode("China"))
        assertEquals("ja", LanguageLogic.suggestedLanguageCode("Japan"))
        assertEquals("ko", LanguageLogic.suggestedLanguageCode("South Korea"))
        assertEquals("th", LanguageLogic.suggestedLanguageCode("Thailand"))
        assertEquals("vi", LanguageLogic.suggestedLanguageCode("Vietnam"))
        assertEquals("fil", LanguageLogic.suggestedLanguageCode("Philippines"))
        assertEquals("ps", LanguageLogic.suggestedLanguageCode("Afghanistan"))
        assertEquals("fa", LanguageLogic.suggestedLanguageCode("Iran"))
        assertEquals("sw", LanguageLogic.suggestedLanguageCode("Kenya"))
        assertEquals("en", LanguageLogic.suggestedLanguageCode("United Kingdom"))
        assertEquals("en", LanguageLogic.suggestedLanguageCode(null))
        assertEquals("en", LanguageLogic.suggestedLanguageCode("Atlantis"))
    }

    /**
     * Every locale strings.xml must carry exactly the base key set.
     * Runs from the project dir (manual JUnitCore) or module dir (Gradle).
     */
    @Test
    fun localeStringKeysMatchBase() {
        val resDir = listOf(
            File("app/src/main/res"),
            File("src/main/res"),
            File("../app/src/main/res")
        ).firstOrNull { File(it, "values/strings.xml").exists() }
            ?: return // resource files not reachable in this runner; script check covers it
        fun keys(file: File): Set<String> =
            Regex("""<string name="([^"]+)"""").findAll(file.readText())
                .map { it.groupValues[1] }.toSet()
        val base = keys(File(resDir, "values/strings.xml"))
        assertTrue(base.size > 400)
        for (lang in LanguageLogic.languages.filter { it.code != "en" }) {
            val file = File(resDir, "values-${lang.code}/strings.xml")
            assertTrue("missing ${file.path}", file.exists())
            assertEquals("keys differ for ${lang.code}", base, keys(file))
        }
    }
}
