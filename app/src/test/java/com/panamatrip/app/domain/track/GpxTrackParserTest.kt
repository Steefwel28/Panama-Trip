package com.panamatrip.app.domain.track

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GpxTrackParserTest {

    @Test
    fun `parsea cualquier GPX generico con trkpt lat lon ele y time`() {
        val sample = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="Test">
              <trk>
                <name>Sendero Prueba</name>
                <trkseg>
                  <trkpt lat="8.472000" lon="-80.900000">
                    <ele>600</ele>
                    <time>2026-12-20T13:30:00Z</time>
                  </trkpt>
                  <trkpt lat="8.471000" lon="-80.901000">
                    <ele>615</ele>
                    <time>2026-12-20T13:35:00Z</time>
                  </trkpt>
                  <trkpt lat="8.470000" lon="-80.902000">
                    <ele>640</ele>
                    <time>2026-12-20T13:40:00Z</time>
                  </trkpt>
                </trkseg>
              </trk>
            </gpx>
        """.trimIndent()

        val parsed = GpxTrackParser.parse(sample)

        assertEquals("Sendero Prueba", parsed.name)
        assertEquals(3, parsed.points.size)
        assertTrue(parsed.distanceMeters > 200)
        assertEquals(600_000L, parsed.durationMillis)
        assertNotNull(parsed.maxElevationMeters)
    }

    @Test
    fun `parsea los archivos GPX reales de La Silampa en assets`() {
        val idaFile = File("src/main/assets/gpx/la-silampa/la_silampa_ida.gpx")
        val regresoFile = File("src/main/assets/gpx/la-silampa/la_silampa_regreso.gpx")
        val manifestFile = File("src/main/assets/cubitt/la-silampa/manifest.json")

        assertTrue("Debe existir la_silampa_ida.gpx", idaFile.exists())
        assertTrue("Debe existir la_silampa_regreso.gpx", regresoFile.exists())
        assertTrue("Debe existir manifest.json", manifestFile.exists())

        val ida = idaFile.inputStream().use(GpxTrackParser::parse)
        val regreso = regresoFile.inputStream().use(GpxTrackParser::parse)

        assertEquals("La Silampa - Ida", ida.name)
        assertTrue("Ida debe tener >100 puntos reales", ida.points.size > 100)
        assertTrue("Ida debe medir >2 km", ida.distanceMeters > 2_000)

        assertEquals("La Silampa - regreso", regreso.name)
        assertTrue("Regreso debe tener >100 puntos reales", regreso.points.size > 100)
        assertTrue("Regreso debe medir >2 km", regreso.distanceMeters > 2_000)

        val manifestText = manifestFile.readText()
        assertTrue(manifestText.contains("la_silampa_ida.gpx"))
        assertTrue(manifestText.contains("la_silampa_regreso.gpx"))
        assertTrue(manifestText.contains("cubitt_ida_6352.jpg"))
        assertTrue(manifestText.contains("cubitt_regreso_6607.jpg"))
    }
}
