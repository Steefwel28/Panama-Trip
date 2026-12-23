package com.panamatrip.app.domain.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageTest {

    @Test
    fun `solo espanol e ingles estan activos inicialmente`() {
        assertEquals(
            listOf(AppLanguage.SPANISH, AppLanguage.ENGLISH),
            AppLanguage.activeLanguages,
        )
        assertEquals(
            listOf(AppLanguage.PORTUGUESE, AppLanguage.FRENCH, AppLanguage.GERMAN),
            AppLanguage.upcomingLanguages,
        )
    }

    @Test
    fun `idiomas futuros caen al respaldo de ingles sin romperse`() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolveEffective(AppLanguage.PORTUGUESE))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolveEffective(AppLanguage.FRENCH))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolveEffective(AppLanguage.GERMAN))
        assertEquals("en", AppLanguage.FRENCH.toLocale().language)
    }

    @Test
    fun `idiomas activos conservan su locale exacto`() {
        assertEquals("es", AppLanguage.SPANISH.toLocale().language)
        assertEquals("en", AppLanguage.ENGLISH.toLocale().language)
        assertTrue(AppLanguage.SPANISH.isEnabled)
        assertTrue(AppLanguage.ENGLISH.isEnabled)
    }
}
