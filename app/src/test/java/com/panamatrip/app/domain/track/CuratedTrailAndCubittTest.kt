package com.panamatrip.app.domain.track

import com.panamatrip.app.core.database.seed.SeedCatalog
import com.panamatrip.app.domain.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CuratedTrailAndCubittTest {

    @Test
    fun `La Silampa tiene ambos trazos GPX reales y los 3 POIs esperados`() {
        val tracks = CuratedTrailCatalog.tracksFor(CuratedTrailCatalog.LA_SILAMPA_ID)
        val pois = CuratedTrailCatalog.poisFor(CuratedTrailCatalog.LA_SILAMPA_ID)

        assertEquals(2, tracks.size)
        assertEquals("La Silampa - Ida", tracks[0].name)
        assertEquals(TrailDirection.OUTBOUND, tracks[0].direction)
        assertEquals("La Silampa - regreso", tracks[1].name)
        assertEquals(TrailDirection.RETURN, tracks[1].direction)

        assertEquals(3, pois.size)
        val parking = pois.first { it.kind == TrailPoiKind.PARKING }
        assertEquals(8.471275, parking.point.latitude, 0.000001)
        assertEquals(-80.900096, parking.point.longitude, 0.000001)
        assertTrue(pois.any { it.kind == TrailPoiKind.SHELTER })
        assertTrue(pois.any { it.kind == TrailPoiKind.POOL })
    }

    @Test
    fun `ficha de La Silampa refleja Calobre Veraguas y terreno rocoso sin lodo ni bosque cerrado`() {
        val silampa = SeedCatalog.destinations.first { it.id == CuratedTrailCatalog.LA_SILAMPA_ID }

        assertEquals("Veraguas", silampa.province)
        assertEquals(8.471275, silampa.parkingLatitude, 0.000001)
        assertEquals(-80.900096, silampa.parkingLongitude, 0.000001)

        val fullText = "${silampa.summary} ${silampa.description} ${silampa.accessNotes}".lowercase()
        assertTrue(fullText.contains("rocoso"))
        assertTrue(fullText.contains("sabana"))
        assertTrue(fullText.contains("poza"))
        assertFalse("No debe contener etiquetas genéricas de lodo", fullText.contains("lodo"))
        assertFalse("No debe contener bosque nuboso ni cerrado", fullText.contains("bosque"))
    }

    @Test
    fun `suavizado ligero de altitud elimina picos barometricos espurios`() {
        val rawWithSpike = listOf(400.0, 410.0, 420.0, 980.0, 430.0, 440.0, 450.0)
        val smoothed = ElevationGainCalculator.smoothElevations(rawWithSpike)
        val maxSmoothed = ElevationGainCalculator.smoothedMaxElevationMeters(rawWithSpike)

        assertEquals(rawWithSpike.size, smoothed.size)
        assertNotNull(maxSmoothed)
        assertTrue("El pico barométrico de 980 m debe filtrarse", maxSmoothed!! < 500)
    }

    @Test
    fun `CubittMetrics resuelve ritmo promedio y conserva telemetria del reloj`() {
        val outbound = CuratedTrailCatalog.laSilampaOutbound
        val recorded = outbound.toRecordedTrack()
        val resolved = CubittMetrics.resolve(
            track = recorded,
            points = recorded.points,
            override = outbound.cubittMetrics,
        )

        assertEquals(3_200, resolved.distanceMeters)
        assertEquals(703, resolved.maxElevationMeters)
        assertEquals(136, resolved.averageHeartRateBpm)
        assertEquals(96, resolved.minHeartRateBpm)
        assertEquals(168, resolved.maxHeartRateBpm)
        assertEquals(3_320, resolved.steps)
        assertEquals(482, resolved.caloriesKcal)
        assertEquals(214, resolved.averagePowerWatts)
        assertEquals("25:02", CubittMetrics.formatPace(resolved.averagePaceSecPerKm!!))
        assertTrue(resolved.hasWatchTelemetry)
    }
}
