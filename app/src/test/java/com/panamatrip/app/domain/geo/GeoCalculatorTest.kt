package com.panamatrip.app.domain.geo

import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.logistics.PanamanianCorridor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoCalculatorTest {

    @Test
    fun `distance between Panama City and Colon is plausible`() {
        val panamaCity = GeoPoint(8.9824, -79.5199)
        val colon = GeoPoint(9.3592, -79.9014)

        val distance = GeoCalculator.distanceMeters(panamaCity, colon)

        assertTrue("distancia fue $distance", distance in 45_000..70_000)
    }

    @Test
    fun `same point yields zero distance`() {
        val point = GeoPoint(8.6421, -79.9538)
        assertEquals(0, GeoCalculator.distanceMeters(point, point))
    }

    @Test
    fun `drive estimate is never below one minute`() {
        val point = GeoPoint(8.6421, -79.9538)
        assertEquals(1, GeoCalculator.estimatedDriveMinutes(GeoCalculator.distanceMeters(point, point)))
    }

    @Test
    fun `corridor speed calibrates the drive estimate`() {
        val distance = 60_000
        val metro = GeoCalculator.estimatedDriveMinutes(distance, PanamanianCorridor.METRO)
        val highway = GeoCalculator.estimatedDriveMinutes(
            distance,
            PanamanianCorridor.COLON_HIGHWAY,
        )

        assertTrue(highway < metro)
    }

    @Test
    fun `distance bands classify thresholds`() {
        assertEquals(DistanceBand.NEAR, DistanceBand.of(14_000))
        assertEquals(DistanceBand.NEAR, DistanceBand.of(DistanceBand.NEAR_LIMIT_METERS))
        assertEquals(DistanceBand.MID, DistanceBand.of(DistanceBand.NEAR_LIMIT_METERS + 1))
        assertEquals(DistanceBand.FAR, DistanceBand.of(DistanceBand.MID_LIMIT_METERS + 1))
    }

    @Test
    fun `plausibility check rejects points outside the isthmus`() {
        assertTrue(GeoCalculator.isPlausiblePanamaPoint(GeoPoint(8.6421, -79.9538)))
        assertFalse(GeoCalculator.isPlausiblePanamaPoint(GeoPoint(40.7128, -74.0060)))
    }

    @Test
    fun `manual coordinate parsing rejects garbage`() {
        assertEquals(GeoPoint(8.5, -80.1), GeoCalculator.fromDegreesMinutes(" 8.5 ", "-80.1"))
        assertEquals(null, GeoCalculator.fromDegreesMinutes("ocho", "-80.1"))
    }

    @Test
    fun `circular area has the requested vertices on the radius`() {
        val center = GeoPoint(8.9824, -79.5199)
        val circle = GeoCalculator.circularArea(center, 25_000, vertices = 16)

        assertEquals(16, circle.size)
        circle.forEach { vertex ->
            val distance = GeoCalculator.distanceMeters(center, vertex)
            assertTrue("distancia fue $distance", distance in 23_500..26_500)
        }
    }

    @Test
    fun `circular area default vertex count is the constant`() {
        val center = GeoPoint(8.6421, -79.9538)
        assertEquals(GeoCalculator.CIRCLE_VERTICES, GeoCalculator.circularArea(center, 10_000).size)
    }

    @Test
    fun `bounds containment is inclusive at the border`() {
        val bounds = GeoBounds(GeoPoint(8.0, -80.0), GeoPoint(9.0, -79.0))

        assertTrue(bounds.contains(GeoPoint(8.5, -79.5)))
        // Diafragma: un punto exactamente en el borde sigue dentro.
        assertTrue(bounds.contains(GeoPoint(8.0, -80.0)))
        assertTrue(bounds.contains(GeoPoint(9.0, -79.0)))
        assertFalse(bounds.contains(GeoPoint(9.1, -79.5)))
        assertFalse(bounds.contains(GeoPoint(8.5, -80.1)))
    }

    @Test
    fun `circle vertices sit on the radius within a meter`() {
        val center = GeoPoint(8.9824, -79.5199)
        val radiusMeters = 25_000

        GeoCalculator.circularArea(center, radiusMeters).forEach { vertex ->
            // Fórmula de punto destino exacta: cada vértice cae a un metro del
            // radio pedido, sin el descuadre del offset lineal en grados.
            val distance = GeoCalculator.distanceMeters(center, vertex)
            assertEquals("vértice $vertex a $distance m", radiusMeters.toDouble(), distance.toDouble(), 1.0)
            assertTrue(vertex.latitude in 7.0..10.0)
            assertTrue(vertex.longitude in -84.0..-76.0)
        }
    }

    @Test
    fun `circular area clamps degenerate vertex counts to three distinct points`() {
        val center = GeoPoint(8.9824, -79.5199)
        val circle = GeoCalculator.circularArea(center, 10_000, vertices = 1)

        assertEquals(3, circle.size)
        assertEquals(3, circle.toSet().size)
    }
}
