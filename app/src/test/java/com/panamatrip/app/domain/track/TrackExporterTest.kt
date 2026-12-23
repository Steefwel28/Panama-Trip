package com.panamatrip.app.domain.track

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TrackExporterTest {

    private val timeMillis = Instant.parse("2026-12-23T15:04:05Z").toEpochMilli()

    private val points = listOf(
        TrackPointData(lat = 8.47206, lon = -80.90034, ele = 369.0, time = timeMillis),
        TrackPointData(lat = 8.46459, lon = -80.92072, ele = null, time = timeMillis + 60_000L),
    )

    @Test
    fun `buildGpx arma un gpx 1-1 valido con ele y time iso`() {
        val gpx = TrackExporter.buildGpx("Filo de La Silampa", points)

        val expected = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="Panama-Trip" xmlns="http://www.topografix.com/GPX/1/1">
            <trk><name>Filo de La Silampa</name><trkseg><trkpt lat="8.47206" lon="-80.90034"><ele>369.0</ele><time>2026-12-23T15:04:05Z</time></trkpt><trkpt lat="8.46459" lon="-80.92072"><time>2026-12-23T15:05:05Z</time></trkpt></trkseg></trk>
            </gpx>
        """.trimIndent() + "\n"

        assertEquals(expected, gpx)
    }

    @Test
    fun `buildGpx escapa ampersand y angulos en el nombre`() {
        val gpx = TrackExporter.buildGpx("Ruta & <sendero> 4x4", points)

        assertTrue(gpx.contains("<name>Ruta &amp; &lt;sendero&gt; 4x4</name>"))
        assertTrue("El nombre crudo no debe colarse en el XML", !gpx.contains("<sendero>"))
    }

    @Test
    fun `buildGeoJson arma un featurecollection con linestring lon-lat`() {
        val geoJson = TrackExporter.buildGeoJson("Filo de La Silampa", points)

        val expected = "{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\"," +
            "\"properties\":{\"name\":\"Filo de La Silampa\"}," +
            "\"geometry\":{\"type\":\"LineString\",\"coordinates\":" +
            "[[-80.90034,8.47206],[-80.92072,8.46459]]}}]}\n"

        assertEquals(expected, geoJson)
    }

    @Test
    fun `buildGeoJson escampa comillas y barra invertida en el nombre`() {
        val geoJson = TrackExporter.buildGeoJson("Ruta \"sur\" \\ norte", points)

        assertTrue(geoJson.contains("\"name\":\"Ruta \\\"sur\\\" \\\\ norte\""))
        assertTrue(
            "El nombre crudo no debe romper el JSON",
            !geoJson.contains("name\":\"Ruta \""),
        )
    }
}
