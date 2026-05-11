package com.memoryai.core.language

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguagesTest {
    @Test
    fun `default language follows supported device locale`() {
        assertEquals(AppLanguages.PORTUGUESE_BRAZIL, AppLanguages.defaultFromDevice(Locale.forLanguageTag("pt-BR")))
        assertEquals(AppLanguages.ENGLISH_US, AppLanguages.defaultFromDevice(Locale.forLanguageTag("en-US")))
        assertEquals(AppLanguages.SPANISH, AppLanguages.defaultFromDevice(Locale.forLanguageTag("es-ES")))
    }

    @Test
    fun `unsupported device locale falls back to auto`() {
        assertEquals(AppLanguages.AUTO, AppLanguages.defaultFromDevice(Locale.forLanguageTag("fr-FR")))
    }

    @Test
    fun `normalizes language aliases`() {
        assertEquals(AppLanguages.PORTUGUESE_BRAZIL, AppLanguages.normalizeTag("pt_BR"))
        assertEquals(AppLanguages.ENGLISH_US, AppLanguages.normalizeTag("english"))
        assertEquals(AppLanguages.SPANISH, AppLanguages.normalizeTag("espanol"))
        assertEquals(AppLanguages.AUTO, AppLanguages.normalizeTag("unknown"))
    }

    @Test
    fun `prompt names only exist for concrete language selections`() {
        assertNull(AppLanguages.promptName(AppLanguages.AUTO))
        assertEquals("Brazilian Portuguese", AppLanguages.promptName(AppLanguages.PORTUGUESE_BRAZIL))
        assertTrue(AppLanguages.isConcreteLanguage(AppLanguages.PORTUGUESE_BRAZIL))
        assertFalse(AppLanguages.isConcreteLanguage(AppLanguages.AUTO))
    }
}
