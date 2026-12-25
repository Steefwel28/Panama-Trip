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
        val shelter = pois.first { it.kind == TrailPoiKind.SHELTER }
        val pool = pois.first { it.kind == TrailPoiKind.POOL }
        assertEquals(8.471275, parking.point.latitude, 0.000001)
        assertEquals(-80.900096, parking.point.longitude, 0.000001)
        assertEquals(621, parking.elevationMeters)
        assertEquals(552, shelter.elevationMeters)
        assertEquals(372, pool.elevationMeters)
    }

    @Test
    fun `La Silampa conserva curvatura lateral real del GPX en el catalogo`() {
        val points = CuratedTrailCatalog.laSilampaOutbound.points.map { it.point }
        assertTrue("Debe conservar puntos reales muestreados del GPX", points.size >= 20)
        val first = points.first()
        val last = points.last()
        val cosLat = kotlin.math.cos(Math.toRadians((first.latitude + last.latitude) / 2.0))
        val dx = (last.longitude - first.longitude) * cosLat
        val dy = last.latitude - first.latitude
        val len = kotlin.math.hypot(dx, dy)
        val maxDeviationMeters = points.maxOf { p ->
            val px = (p.longitude - first.longitude) * cosLat
            val py = p.latitude - first.latitude
            kotlin.math.abs(dy * px - dx * py) / len * 111_320.0
        }
        assertTrue(
            "La curvatura lateral real de La Silampa debe superar 100 m y fue $maxDeviationMeters m",
            maxDeviationMeters > 100.0,
        )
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
    fun `CubittMetrics resuelve ritmo promedio y conserva telemetria exacta de ida y regreso`() {
        val outbound = CuratedTrailCatalog.laSilampaOutbound
        val recordedOut = outbound.toRecordedTrack()
        val resolvedOut = CubittMetrics.resolve(
            track = recordedOut,
            points = recordedOut.points,
            override = outbound.cubittMetrics,
        )

        assertEquals(3_200, resolvedOut.distanceMeters)
        assertEquals(4_806_000L, resolvedOut.durationMillis)
        assertEquals(703, resolvedOut.maxElevationMeters)
        assertEquals(511, resolvedOut.elevationGainMeters)
        assertEquals(121, resolvedOut.averageHeartRateBpm)
        assertEquals(74, resolvedOut.minHeartRateBpm)
        assertEquals(170, resolvedOut.maxHeartRateBpm)
        assertEquals(6_183, resolvedOut.steps)
        assertEquals(598, resolvedOut.caloriesKcal)
        assertEquals(88, resolvedOut.averagePowerWatts)
        assertEquals("24'58\"", CubittMetrics.formatPace(resolvedOut.averagePaceSecPerKm!!))
        assertTrue(resolvedOut.hasWatchTelemetry)

        val ret = CuratedTrailCatalog.laSilampaReturn
        val recordedRet = ret.toRecordedTrack()
        val resolvedRet = CubittMetrics.resolve(
            track = recordedRet,
            points = recordedRet.points,
            override = ret.cubittMetrics,
        )

        assertEquals(2_940, resolvedRet.distanceMeters)
        assertEquals(4_254_000L, resolvedRet.durationMillis)
        assertEquals(692, resolvedRet.maxElevationMeters)
        assertEquals(496, resolvedRet.elevationGainMeters)
        assertEquals(151, resolvedRet.averageHeartRateBpm)
        assertEquals(81, resolvedRet.minHeartRateBpm)
        assertEquals(187, resolvedRet.maxHeartRateBpm)
        assertEquals(5_826, resolvedRet.steps)
        assertEquals(624, resolvedRet.caloriesKcal)
        assertEquals(79, resolvedRet.averagePowerWatts)
        assertEquals("24'05\"", CubittMetrics.formatPace(resolvedRet.averagePaceSecPerKm!!))
    }
}
