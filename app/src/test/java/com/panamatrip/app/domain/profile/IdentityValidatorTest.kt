package com.panamatrip.app.domain.profile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentityValidatorTest {

    @Test
    fun `el nombre exige contenido y un largo razonable`() {
        assertTrue(IdentityValidator.validName("Lázaro"))
        assertFalse(IdentityValidator.validName("   "))
        assertFalse(IdentityValidator.validName("x".repeat(IdentityValidator.MAX_NAME_LENGTH + 1)))
    }

    @Test
    fun `el usuario acepta arroba inicial y normaliza a minusculas`() {
        assertTrue(IdentityValidator.validHandle("@lazaro_trip"))
        assertTrue(IdentityValidator.validHandle("Lazaro.Trip_99"))
        assertFalse(IdentityValidator.validHandle("ab"))
        assertFalse(IdentityValidator.validHandle("con espacios"))
        assertFalse(IdentityValidator.validHandle("-invalido-"))
    }

    @Test
    fun `la altura nula es valida pero fuera de rango no`() {
        assertTrue(IdentityValidator.validHeightCm(null))
        assertTrue(IdentityValidator.validHeightCm(IdentityValidator.MIN_HEIGHT_CM))
        assertTrue(IdentityValidator.validHeightCm(IdentityValidator.MAX_HEIGHT_CM))
        assertFalse(IdentityValidator.validHeightCm(IdentityValidator.MIN_HEIGHT_CM - 1))
        assertFalse(IdentityValidator.validHeightCm(IdentityValidator.MAX_HEIGHT_CM + 1))
    }

    @Test
    fun `el peso nulo es valido pero fuera de rango no`() {
        assertTrue(IdentityValidator.validWeightKg(null))
        assertTrue(IdentityValidator.validWeightKg(IdentityValidator.MIN_WEIGHT_KG))
        assertTrue(IdentityValidator.validWeightKg(IdentityValidator.MAX_WEIGHT_KG))
        assertFalse(IdentityValidator.validWeightKg(IdentityValidator.MIN_WEIGHT_KG - 1))
        assertFalse(IdentityValidator.validWeightKg(IdentityValidator.MAX_WEIGHT_KG + 1))
    }

    @Test
    fun `la ficha vacia se detecta para mostrar el aviso de completar`() {
        assertTrue(EmergencyProfile().isEmpty)
        assertFalse(
            EmergencyProfile(bloodType = BloodType.O_POSITIVE).isEmpty,
        )
    }
}
