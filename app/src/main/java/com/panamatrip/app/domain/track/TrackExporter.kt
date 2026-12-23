package com.panamatrip.app.domain.track

import java.time.Instant

/**
 * Proyección mínima de un punto de pista para exportar: lo justo que llevan
 * los formatos GPX y GeoJSON, sin arrastrar la entidad de Room.
 */
data class TrackPointData(
    val lat: Double,
    val lon: Double,
    val ele: Double?,
    /** Epoch millis del registro GPS. */
    val time: Long,
)

/** Falta la pista o no tiene puntos que exportar. */
class TrackExportException(message: String) : IllegalStateException(message)

/**
 * Exportadores de pista en Kotlin puro (testeable en JVM): GPX 1.1 válido y
 * GeoJSON FeatureCollection con geometría LineString.
 */
object TrackExporter {

    fun buildGpx(name: String, points: List<TrackPointData>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<gpx version=\"1.1\" creator=\"Panama-Trip\" ")
        append("xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        append("<trk><name>${escapeXml(name)}</name><trkseg>")
        points.forEach { point ->
            append("<trkpt lat=\"${point.lat}\" lon=\"${point.lon}\">")
            point.ele?.let { ele -> append("<ele>$ele</ele>") }
            append("<time>${Instant.ofEpochMilli(point.time)}</time>")
            append("</trkpt>")
        }
        append("</trkseg></trk>\n")
        append("</gpx>\n")
    }

    fun buildGeoJson(name: String, points: List<TrackPointData>): String {
        val coordinates = points.joinToString(separator = ",") { point ->
            "[${point.lon},${point.lat}]"
        }
        return "{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\"," +
            "\"properties\":{\"name\":\"${escapeJson(name)}\"}," +
            "\"geometry\":{\"type\":\"LineString\",\"coordinates\":[$coordinates]}}]}\n"
    }

    /** Escape mínimo obligatorio de XML para texto (`&`, `<`, `>`). */
    private fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    /** Escape de cadena JSON: comillas, barra invertida y controles. */
    private fun escapeJson(raw: String): String = buildString {
        raw.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char.code < 0x20) {
                    append("\\u%04x".format(char.code))
                } else {
                    append(char)
                }
            }
        }
    }
}
