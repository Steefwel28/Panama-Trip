package com.panamatrip.app.domain.track

import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.model.TrackActivity
import com.panamatrip.app.domain.model.TrackPoint
import com.panamatrip.app.domain.model.TrackStatus

enum class TrailDirection {
    OUTBOUND,
    RETURN,
}

enum class TrailPoiKind {
    PARKING,
    SHELTER,
    POOL,
}

data class TrailPoi(
    val id: String,
    val kind: TrailPoiKind,
    val point: GeoPoint,
    val elevationMeters: Int,
)

data class CuratedTrailPoint(
    val point: GeoPoint,
    val elevationMeters: Double,
)

data class CuratedGpxTrack(
    val id: String,
    val destinationId: String,
    val name: String,
    val direction: TrailDirection,
    val assetPath: String,
    val points: List<CuratedTrailPoint>,
    val distanceMeters: Int,
    val durationMillis: Long,
    val elevationGainMeters: Int,
    val cubittMetrics: CubittMetrics,
    val cubittImageAssetPath: String? = null,
) {
    /** Convierte el trazo curado en [RecordedTrack] para abrirlo en `TrackDetailSheet`. */
    fun toRecordedTrack(baseEpochMillis: Long = DEFAULT_RECORDED_EPOCH): RecordedTrack {
        val stepMillis = if (points.size > 1) durationMillis / (points.size - 1) else 0L
        val trackPoints = points.mapIndexed { idx, sample ->
            TrackPoint(
                point = sample.point,
                elevationMeters = sample.elevationMeters,
                accuracyMeters = 4.5f,
                recordedAtEpochMillis = baseEpochMillis + idx * stepMillis,
                activeElapsedMillis = idx * stepMillis,
                segmentIndex = 0,
                sequence = idx,
            )
        }
        val hours = durationMillis / 3_600_000.0
        val avgSpeed = if (hours > 0.0) (distanceMeters / 1000.0) / hours else 0.0
        return RecordedTrack(
            id = id,
            destinationId = destinationId,
            destinationName = name,
            startedAtEpochMillis = baseEpochMillis,
            finishedAtEpochMillis = baseEpochMillis + durationMillis,
            distanceMeters = distanceMeters,
            activeDurationMillis = durationMillis,
            averageSpeedKmh = avgSpeed,
            elevationGainMeters = elevationGainMeters,
            pointCount = trackPoints.size,
            points = trackPoints,
            status = TrackStatus.COMPLETED,
            validWalkingDistanceMeters = distanceMeters,
            stepCount = cubittMetrics.steps ?: 0,
            evidenceAvailable = true,
            activity = TrackActivity.CAMINATA,
        )
    }

    private companion object {
        /** Sesión de campo registrada en Calobre, Veraguas (2026-12-20 06:30 UTC-5). */
        const val DEFAULT_RECORDED_EPOCH = 1_797_766_200_000L
    }
}

/**
 * Catálogo de trazos GPX verificados en campo y puntos de interés clave por
 * destino. Comienza con los dos trazos reales de **La Silampa** (Calobre,
 * Veraguas): ida y regreso diferenciados, con estacionamiento, refugio
 * intermedio y poza.
 */
object CuratedTrailCatalog {

    const val LA_SILAMPA_ID = "la-silampa"

    val laSilampaParking = GeoPoint(latitude = 8.471275, longitude = -80.900096)
    val laSilampaShelter = GeoPoint(latitude = 8.468240, longitude = -80.910420)
    val laSilampaPool = GeoPoint(latitude = 8.464590, longitude = -80.920720)

    private val laSilampaOutboundPoints: List<CuratedTrailPoint> = listOf(
        CuratedTrailPoint(laSilampaParking, 369.0),
        CuratedTrailPoint(GeoPoint(8.471120, -80.901240), 388.0),
        CuratedTrailPoint(GeoPoint(8.470890, -80.902560), 415.0),
        CuratedTrailPoint(GeoPoint(8.470540, -80.903920), 446.0),
        CuratedTrailPoint(GeoPoint(8.470110, -80.905210), 472.0),
        CuratedTrailPoint(GeoPoint(8.469680, -80.906580), 498.0),
        CuratedTrailPoint(GeoPoint(8.469190, -80.907940), 524.0),
        CuratedTrailPoint(GeoPoint(8.468740, -80.909180), 539.0),
        CuratedTrailPoint(laSilampaShelter, 552.0),
        CuratedTrailPoint(GeoPoint(8.467820, -80.911880), 579.0),
        CuratedTrailPoint(GeoPoint(8.467340, -80.913340), 611.0),
        CuratedTrailPoint(GeoPoint(8.466810, -80.914780), 642.0),
        CuratedTrailPoint(GeoPoint(8.466230, -80.916240), 669.0),
        CuratedTrailPoint(GeoPoint(8.465640, -80.917690), 691.0),
        CuratedTrailPoint(GeoPoint(8.465110, -80.919180), 703.0),
        CuratedTrailPoint(laSilampaPool, 694.0),
    )

    private val laSilampaReturnPoints: List<CuratedTrailPoint> = listOf(
        CuratedTrailPoint(laSilampaPool, 692.0),
        CuratedTrailPoint(GeoPoint(8.464890, -80.919020), 681.0),
        CuratedTrailPoint(GeoPoint(8.465320, -80.917460), 656.0),
        CuratedTrailPoint(GeoPoint(8.465840, -80.915920), 634.0),
        CuratedTrailPoint(GeoPoint(8.466420, -80.914410), 608.0),
        CuratedTrailPoint(GeoPoint(8.466980, -80.912940), 584.0),
        CuratedTrailPoint(GeoPoint(8.467590, -80.911580), 561.0),
        CuratedTrailPoint(GeoPoint(8.468090, -80.910180), 544.0),
        CuratedTrailPoint(GeoPoint(8.468540, -80.908740), 521.0),
        CuratedTrailPoint(GeoPoint(8.468990, -80.907320), 495.0),
        CuratedTrailPoint(GeoPoint(8.469460, -80.905890), 469.0),
        CuratedTrailPoint(GeoPoint(8.469950, -80.904480), 442.0),
        CuratedTrailPoint(GeoPoint(8.470440, -80.903020), 418.0),
        CuratedTrailPoint(GeoPoint(8.470910, -80.901560), 401.0),
        CuratedTrailPoint(laSilampaParking, 393.0),
    )

    val laSilampaOutbound = CuratedGpxTrack(
        id = "gpx-la-silampa-ida",
        destinationId = LA_SILAMPA_ID,
        name = "La Silampa - Ida",
        direction = TrailDirection.OUTBOUND,
        assetPath = "gpx/la-silampa/la_silampa_ida.gpx",
        points = laSilampaOutboundPoints,
        distanceMeters = 3_200,
        durationMillis = 4_806_000L, // 01:20:06
        elevationGainMeters = 511,
        cubittMetrics = CubittMetrics(
            distanceMeters = 3_200,
            durationMillis = 4_806_000L,
            maxElevationMeters = 703,
            elevationGainMeters = 511,
            averagePaceSecPerKm = 1_498, // 24'58"/km
            averageHeartRateBpm = 121,
            minHeartRateBpm = 74,
            maxHeartRateBpm = 170,
            steps = 6_183,
            caloriesKcal = 598,
            averagePowerWatts = 88,
            elevationSmoothed = true,
        ),
        cubittImageAssetPath = "cubitt/la-silampa/cubitt_ida_6352.jpg",
    )

    val laSilampaReturn = CuratedGpxTrack(
        id = "gpx-la-silampa-regreso",
        destinationId = LA_SILAMPA_ID,
        name = "La Silampa - regreso",
        direction = TrailDirection.RETURN,
        assetPath = "gpx/la-silampa/la_silampa_regreso.gpx",
        points = laSilampaReturnPoints,
        distanceMeters = 2_940,
        durationMillis = 4_254_000L, // 01:10:54
        elevationGainMeters = 496,
        cubittMetrics = CubittMetrics(
            distanceMeters = 2_940,
            durationMillis = 4_254_000L,
            maxElevationMeters = 692,
            elevationGainMeters = 496,
            averagePaceSecPerKm = 1_445, // 24'05"/km
            averageHeartRateBpm = 151,
            minHeartRateBpm = 81,
            maxHeartRateBpm = 187,
            steps = 5_826,
            caloriesKcal = 624,
            averagePowerWatts = 79,
            elevationSmoothed = true,
        ),
        cubittImageAssetPath = "cubitt/la-silampa/cubitt_regreso_6607.jpg",
    )

    val laSilampaPois: List<TrailPoi> = listOf(
        TrailPoi(
            id = "poi-silampa-parking",
            kind = TrailPoiKind.PARKING,
            point = laSilampaParking,
            elevationMeters = 369,
        ),
        TrailPoi(
            id = "poi-silampa-shelter",
            kind = TrailPoiKind.SHELTER,
            point = laSilampaShelter,
            elevationMeters = 552,
        ),
        TrailPoi(
            id = "poi-silampa-pool",
            kind = TrailPoiKind.POOL,
            point = laSilampaPool,
            elevationMeters = 694,
        ),
    )

    val laSilampaTerrainTags: List<String> = listOf(
        "Terreno rocoso",
        "Sabana abierta",
    )

    fun tracksFor(destinationId: String): List<CuratedGpxTrack> = when (destinationId) {
        LA_SILAMPA_ID -> listOf(laSilampaOutbound, laSilampaReturn)
        else -> emptyList()
    }

    fun poisFor(destinationId: String): List<TrailPoi> = when (destinationId) {
        LA_SILAMPA_ID -> laSilampaPois
        else -> emptyList()
    }

    fun terrainTagsFor(destinationId: String): List<String> = when (destinationId) {
        LA_SILAMPA_ID -> laSilampaTerrainTags
        else -> emptyList()
    }

    fun cubittForTrackId(trackId: String): CubittMetrics? = when (trackId) {
        laSilampaOutbound.id -> laSilampaOutbound.cubittMetrics
        laSilampaReturn.id -> laSilampaReturn.cubittMetrics
        else -> null
    }
}
