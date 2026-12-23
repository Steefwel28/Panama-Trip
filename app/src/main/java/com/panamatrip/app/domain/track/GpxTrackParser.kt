package com.panamatrip.app.domain.track

import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.TrackPoint
import java.io.InputStream
import java.time.Instant
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

/**
 * Punto extraído de un archivo GPX (`<trkpt>`).
 * Soporta latitud, longitud, altitud opcional y marca de tiempo ISO-8601.
 */
data class ParsedGpxPoint(
    val point: GeoPoint,
    val elevationMeters: Double?,
    val timestampEpochMillis: Long?,
    val segmentIndex: Int,
)

/**
 * Resultado inmutable de parsear cualquier archivo GPX 1.0/1.1 estándar
 * (Organic Maps, Garmin, Strava, etc.) sin depender de nombres rígidos.
 */
data class ParsedGpxTrack(
    val name: String?,
    val description: String?,
    val points: List<ParsedGpxPoint>,
    val distanceMeters: Int,
    val durationMillis: Long,
    val elevationGainMeters: Int,
    val maxElevationMeters: Int?,
) {
    /** Convierte los puntos GPX a [TrackPoint] listos para mapas y `TrackDetailSheet`. */
    fun toTrackPoints(fallbackBaseEpochMillis: Long = DEFAULT_BASE_EPOCH): List<TrackPoint> {
        if (points.isEmpty()) return emptyList()
        val firstTimestamp = points.firstNotNullOfOrNull { it.timestampEpochMillis } ?: fallbackBaseEpochMillis
        val stepFallback = if (points.size > 1 && durationMillis > 0L) {
            durationMillis / (points.size - 1)
        } else {
            0L
        }
        return points.mapIndexed { idx, sample ->
            val recordedAt = sample.timestampEpochMillis ?: (firstTimestamp + idx * stepFallback)
            TrackPoint(
                point = sample.point,
                elevationMeters = sample.elevationMeters,
                accuracyMeters = 4.5f,
                recordedAtEpochMillis = recordedAt,
                activeElapsedMillis = (recordedAt - firstTimestamp).coerceAtLeast(0L),
                segmentIndex = sample.segmentIndex,
                sequence = idx,
            )
        }
    }

    private companion object {
        const val DEFAULT_BASE_EPOCH = 1_797_766_200_000L
    }
}

/**
 * Parser XML genérico de GPX (`<trkpt>` con `lat`, `lon`, `ele`, `time`).
 * Funciona de forma pura en Android y JVM sin depender de nombres fijos ni
 * librerías externas, y aplica suavizado ligero de altitud vía
 * [ElevationGainCalculator].
 */
object GpxTrackParser {

    fun parse(input: InputStream): ParsedGpxTrack {
        val factory = SAXParserFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val handler = GpxHandler()
        factory.newSAXParser().parse(input, handler)
        return handler.build()
    }

    fun parse(xml: String): ParsedGpxTrack = parse(xml.byteInputStream(Charsets.UTF_8))

    private class GpxHandler : DefaultHandler() {
        private var trackName: String? = null
        private var metadataName: String? = null
        private var trackDesc: String? = null
        private var inMetadata = false
        private var inTrk = false
        private var inTrkPt = false
        private var segmentIndex = -1

        private var currentLat: Double? = null
        private var currentLon: Double? = null
        private var currentEle: Double? = null
        private var currentTime: Long? = null

        private val textBuffer = StringBuilder()
        private val points = mutableListOf<ParsedGpxPoint>()

        override fun startElement(
            uri: String?,
            localName: String?,
            qName: String?,
            attributes: Attributes?,
        ) {
            val tag = stripPrefix(qName ?: localName.orEmpty())
            textBuffer.setLength(0)
            when (tag) {
                "metadata" -> inMetadata = true
                "trk" -> inTrk = true
                "trkseg" -> segmentIndex += 1
                "trkpt" -> {
                    inTrkPt = true
                    currentLat = attributes?.getValue("lat")?.trim()?.toDoubleOrNull()
                    currentLon = attributes?.getValue("lon")?.trim()?.toDoubleOrNull()
                    currentEle = null
                    currentTime = null
                }
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            textBuffer.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            val tag = stripPrefix(qName ?: localName.orEmpty())
            val text = textBuffer.toString().trim()
            when (tag) {
                "metadata" -> inMetadata = false
                "trk" -> inTrk = false
                "name" -> {
                    if (text.isNotEmpty()) {
                        if (inTrk && !inTrkPt && trackName == null) {
                            trackName = text
                        } else if (inMetadata && metadataName == null) {
                            metadataName = text
                        }
                    }
                }
                "desc" -> {
                    if (inTrk && !inTrkPt && text.isNotEmpty() && trackDesc == null) {
                        trackDesc = text
                    }
                }
                "ele" -> if (inTrkPt) currentEle = text.toDoubleOrNull()
                "time" -> if (inTrkPt) currentTime = parseIsoTimestamp(text)
                "trkpt" -> {
                    val lat = currentLat
                    val lon = currentLon
                    if (lat != null && lon != null && lat.isFinite() && lon.isFinite()) {
                        points += ParsedGpxPoint(
                            point = GeoPoint(latitude = lat, longitude = lon),
                            elevationMeters = currentEle?.takeIf { it.isFinite() },
                            timestampEpochMillis = currentTime,
                            segmentIndex = segmentIndex.coerceAtLeast(0),
                        )
                    }
                    inTrkPt = false
                    currentLat = null
                    currentLon = null
                    currentEle = null
                    currentTime = null
                }
            }
            textBuffer.setLength(0)
        }

        fun build(): ParsedGpxTrack {
            var totalDistance = 0
            for (index in 1 until points.size) {
                val prev = points[index - 1]
                val curr = points[index]
                if (prev.segmentIndex == curr.segmentIndex) {
                    totalDistance += GeoCalculator.distanceMeters(prev.point, curr.point)
                }
            }
            val firstTime = points.firstNotNullOfOrNull { it.timestampEpochMillis }
            val lastTime = points.lastOrNull { it.timestampEpochMillis != null }?.timestampEpochMillis
            val durationMillis = if (firstTime != null && lastTime != null && lastTime >= firstTime) {
                lastTime - firstTime
            } else {
                0L
            }
            val trackPoints = points.mapIndexed { idx, sample ->
                TrackPoint(
                    point = sample.point,
                    elevationMeters = sample.elevationMeters,
                    accuracyMeters = null,
                    recordedAtEpochMillis = sample.timestampEpochMillis ?: 0L,
                    activeElapsedMillis = 0L,
                    segmentIndex = sample.segmentIndex,
                    sequence = idx,
                )
            }
            val gain = ElevationGainCalculator.gainMeters(trackPoints)
            val maxEle = ElevationGainCalculator.smoothedMaxElevationMeters(
                points.map { it.elevationMeters },
            )
            return ParsedGpxTrack(
                name = (trackName ?: metadataName)?.trim()?.takeIf { it.isNotEmpty() },
                description = trackDesc?.trim()?.takeIf { it.isNotEmpty() },
                points = points.toList(),
                distanceMeters = totalDistance,
                durationMillis = durationMillis,
                elevationGainMeters = gain,
                maxElevationMeters = maxEle,
            )
        }

        private fun stripPrefix(name: String): String =
            name.substringAfter(':', name).lowercase()

        private fun parseIsoTimestamp(raw: String): Long? =
            raw.takeIf { it.isNotEmpty() }?.let {
                runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
            }
    }
}
