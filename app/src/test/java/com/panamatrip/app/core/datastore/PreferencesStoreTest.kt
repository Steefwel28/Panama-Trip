package com.panamatrip.app.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.panamatrip.app.domain.profile.BloodType
import com.panamatrip.app.domain.profile.HeightUnit
import com.panamatrip.app.domain.profile.UserGender
import com.panamatrip.app.domain.profile.WeightUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Contrato del modo invitado y de las unidades de biometría: guardar
 * identidad jamás abre sesión y la preferencia de unidad es atómica.
 */
class PreferencesStoreTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private fun newStore(): PreferencesStore {
        val file: File = tmpFolder.newFile("test.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { file })
        return PreferencesStore(dataStore)
    }

    @Test
    fun `guardar identidad no apaga el modo invitado`() = runBlocking {
        val store = newStore()

        store.enterAsGuest()
        store.updateIdentity(
            name = "Lázaro",
            handle = "lazaro",
            bio = "",
            gender = UserGender.MALE,
            heightCm = 180,
            weightKg = 70,
            bloodType = BloodType.O_POSITIVE,
        )

        val preferences = store.preferences.first()
        assertTrue(preferences.guestMode)
        assertEquals("Lázaro", preferences.userName)
        assertEquals(180, preferences.heightCm)
    }

    @Test
    fun `iniciar sesion local apaga el invitado solo si hay perfil guardado`() = runBlocking {
        val store = newStore()

        assertFalse(store.signInLocal())

        store.updateIdentity(
            name = "María",
            handle = "maria",
            bio = "",
            gender = UserGender.FEMALE,
            heightCm = 165,
            weightKg = 58,
            bloodType = null,
        )
        assertTrue(store.signInLocal())
        assertFalse(store.preferences.first().guestMode)
    }

    @Test
    fun `las unidades se persisten sin reescribir el dato canonico`() = runBlocking {
        val store = newStore()

        store.updateIdentity(
            name = "Ana",
            handle = "ana",
            bio = "",
            gender = UserGender.FEMALE,
            heightCm = 170,
            weightKg = 60,
            bloodType = null,
        )
        store.setBodyUnits(heightUnit = HeightUnit.IN, weightUnit = WeightUnit.LB)

        val preferences = store.preferences.first()
        assertEquals(HeightUnit.IN, preferences.heightUnit)
        assertEquals(WeightUnit.LB, preferences.weightUnit)
        assertEquals(170, preferences.heightCm)
        assertEquals(60, preferences.weightKg)
    }

    @Test
    fun `las unidades por defecto son metricas`() = runBlocking {
        val store = newStore()

        val preferences = store.preferences.first()

        assertEquals(HeightUnit.CM, preferences.heightUnit)
        assertEquals(WeightUnit.KG, preferences.weightUnit)
    }

    @Test
    fun `entrar y salir de OLED preserva el tema visual elegido`() = runBlocking {
        val store = newStore()

        store.setThemeStyle(com.panamatrip.app.domain.theme.AppThemeStyle.SKEUOMORPHISM)
        store.setThemeMode(ThemeMode.OLED)

        val inOled = store.preferences.first()
        assertEquals(ThemeMode.OLED, inOled.themeMode)
        assertEquals(com.panamatrip.app.domain.theme.AppThemeStyle.SKEUOMORPHISM, inOled.themeStyle)

        store.setThemeMode(ThemeMode.LIGHT)
        val afterOled = store.preferences.first()
        assertEquals(ThemeMode.LIGHT, afterOled.themeMode)
        assertEquals(com.panamatrip.app.domain.theme.AppThemeStyle.SKEUOMORPHISM, afterOled.themeStyle)
    }
}
