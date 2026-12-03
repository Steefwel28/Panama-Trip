package com.panamatrip.app.domain.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Las unidades de biometría solo cambian presentación: el dato canónico
 * (cm/kg) debe sobrevivir ida y vuelta sin acumular redondeos.
 */
class BodyUnitsTest {

    @Test
    fun `centimetros y kilogramos son identidad pura`() {
        assertEquals(180, HeightUnit.CM.fromCanonical(180))
        assertEquals(180, HeightUnit.CM.toCanonical(180))
        assertEquals(70, WeightUnit.KG.fromCanonical(70))
        assertEquals(70, WeightUnit.KG.toCanonical(70))
    }

    @Test
    fun `pulgadas redondean limpio en ambos sentidos`() {
        assertEquals(71, HeightUnit.IN.fromCanonical(180))
        assertEquals(180, HeightUnit.IN.toCanonical(71))
    }

    @Test
    fun `libras redondean limpio en ambos sentidos`() {
        assertEquals(154, WeightUnit.LB.fromCanonical(70))
        assertEquals(70, WeightUnit.LB.toCanonical(154))
    }

    @Test
    fun `la ida y vuelta por pulgadas conserva el centimetro canonico`() {
        IdentityValidator.MIN_HEIGHT_CM.rangeTo(IdentityValidator.MAX_HEIGHT_CM)
            .map(HeightUnit.IN::fromCanonical)
            .map(HeightUnit.IN::toCanonical)
            .forEach { centimeters ->
                val drift = centimeters - HeightUnit.CM.fromCanonical(centimeters)
                assertTrue("Deriva de $drift cm en $centimeters", kotlin.math.abs(drift) <= 1)
            }
    }

    @Test
    fun `la ida y vuelta por libras conserva el kilo canonico`() {
        IdentityValidator.MIN_WEIGHT_KG.rangeTo(IdentityValidator.MAX_WEIGHT_KG)
            .map(WeightUnit.LB::fromCanonical)
            .map(WeightUnit.LB::toCanonical)
            .forEach { kilograms ->
                val drift = kilograms - WeightUnit.KG.fromCanonical(kilograms)
                assertTrue("Deriva de $drift kg en $kilograms", kotlin.math.abs(drift) <= 1)
            }
    }

    @Test
    fun `los rangos por unidad cubren el rango canonico completo`() {
        assertTrue(HeightUnit.IN.validRange.first <= HeightUnit.IN.fromCanonical(IdentityValidator.MIN_HEIGHT_CM))
        assertTrue(HeightUnit.IN.validRange.last >= HeightUnit.IN.fromCanonical(IdentityValidator.MAX_HEIGHT_CM))
        assertTrue(WeightUnit.LB.validRange.first <= WeightUnit.LB.fromCanonical(IdentityValidator.MIN_WEIGHT_KG))
        assertTrue(WeightUnit.LB.validRange.last >= WeightUnit.LB.fromCanonical(IdentityValidator.MAX_WEIGHT_KG))
    }
}
