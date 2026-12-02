package com.panamatrip.app.domain.logistics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.panamatrip.app.domain.model.GeoPoint

class TollCatalogTest {

    @Test
    fun `colon corridor is cash only both ways`() {
        val segments = TollCatalog.segmentsFor("Colón")

        assertEquals(1, segments.size)
        val segment = segments.single()
        assertTrue(segment.isCashOnly)
        assertEquals(TollPayment.CASH_ONLY, segment.payment)
        assertEquals(500, TollCatalog.roundTripCents(segments))
        assertEquals(500, TollCatalog.cashOnlyRoundTripCents(segments))
    }

    @Test
    fun `western and interior provinces cross no toll booths`() {
        val provinces = listOf(
            "Panamá Oeste",
            "Coclé",
            "Veraguas",
            "Chiriquí",
            "Herrera",
            "Los Santos",
        )

        provinces.forEach { province ->
            assertTrue("$province no debe tener peaje", TollCatalog.segmentsFor(province).isEmpty())
        }
        assertEquals(0, TollCatalog.roundTripCents(emptyList()))
    }

    @Test
    fun `routes without tolls return an empty plan`() {
        assertTrue(TollCatalog.segmentsFor("Panamá").isEmpty())
        assertTrue(TollCatalog.segmentsFor("Darién").isEmpty())
        assertEquals(0, TollCatalog.roundTripCents(emptyList()))
    }

    @Test
    fun `east panama access skips the toll booths`() {
        assertTrue(
            TollCatalog.segmentsFor("Panamá", GeoPoint(9.1682, -79.4215)).isEmpty(),
        )
    }

    @Test
    fun `every catalogued toll charges a positive amount`() {
        val provinces = listOf(
            "Colón",
            "Panamá Oeste",
            "Coclé",
            "Veraguas",
            "Chiriquí",
            "Herrera",
            "Los Santos",
        )

        provinces.flatMap(TollCatalog::segmentsFor).forEach { segment ->
            assertTrue("${segment.id} sin tarifa", segment.oneWayCents > 0)
        }
    }
}
