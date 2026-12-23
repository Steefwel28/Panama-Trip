package com.panamatrip.app.domain.theme

import com.panamatrip.app.core.datastore.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeResolverTest {

    @Test
    fun `modo OLED fuerza negro puro y deshabilita temas sin borrar el guardado`() {
        val resolved = ThemeResolver.resolve(
            mode = ThemeMode.OLED,
            selectedStyle = AppThemeStyle.SKEUOMORPHISM,
            isSystemInDarkTheme = false,
        )

        assertTrue(resolved.darkTheme)
        assertTrue(resolved.isOled)
        assertNull(resolved.activeStyle)
        assertFalse(resolved.themeSelectorEnabled)
        assertEquals(AppThemeStyle.SKEUOMORPHISM, resolved.preservedStyle)
    }

    @Test
    fun `modo Dia habilita el tema seleccionado en claro`() {
        val resolved = ThemeResolver.resolve(
            mode = ThemeMode.LIGHT,
            selectedStyle = AppThemeStyle.NEOMORPHISM,
            isSystemInDarkTheme = true,
        )

        assertFalse(resolved.darkTheme)
        assertFalse(resolved.isOled)
        assertEquals(AppThemeStyle.NEOMORPHISM, resolved.activeStyle)
        assertTrue(resolved.themeSelectorEnabled)
    }

    @Test
    fun `modo Noche habilita el tema seleccionado en oscuro no OLED`() {
        val resolved = ThemeResolver.resolve(
            mode = ThemeMode.NIGHT,
            selectedStyle = AppThemeStyle.SKEUOMORPHISM,
            isSystemInDarkTheme = false,
        )

        assertTrue(resolved.darkTheme)
        assertFalse(resolved.isOled)
        assertEquals(AppThemeStyle.SKEUOMORPHISM, resolved.activeStyle)
        assertTrue(resolved.themeSelectorEnabled)
    }

    @Test
    fun `modo Segun sistema sigue claro y oscuro en vivo aplicando el tema encima`() {
        val lightSystem = ThemeResolver.resolve(
            mode = ThemeMode.SYSTEM,
            selectedStyle = AppThemeStyle.NEOMORPHISM,
            isSystemInDarkTheme = false,
        )
        val darkSystem = ThemeResolver.resolve(
            mode = ThemeMode.SYSTEM,
            selectedStyle = AppThemeStyle.SKEUOMORPHISM,
            isSystemInDarkTheme = true,
        )

        assertFalse(lightSystem.darkTheme)
        assertFalse(lightSystem.isOled)
        assertEquals(AppThemeStyle.NEOMORPHISM, lightSystem.activeStyle)
        assertTrue(lightSystem.themeSelectorEnabled)

        assertTrue(darkSystem.darkTheme)
        assertFalse(darkSystem.isOled)
        assertEquals(AppThemeStyle.SKEUOMORPHISM, darkSystem.activeStyle)
        assertTrue(darkSystem.themeSelectorEnabled)
    }

    @Test
    fun `al salir de OLED se recupera el tema guardado del usuario`() {
        val inOled = ThemeResolver.resolve(
            mode = ThemeMode.OLED,
            selectedStyle = AppThemeStyle.SKEUOMORPHISM,
            isSystemInDarkTheme = false,
        )
        val afterOled = ThemeResolver.resolve(
            mode = ThemeMode.NIGHT,
            selectedStyle = inOled.preservedStyle,
            isSystemInDarkTheme = false,
        )

        assertNull(inOled.activeStyle)
        assertEquals(AppThemeStyle.SKEUOMORPHISM, afterOled.activeStyle)
        assertTrue(afterOled.themeSelectorEnabled)
    }
}
