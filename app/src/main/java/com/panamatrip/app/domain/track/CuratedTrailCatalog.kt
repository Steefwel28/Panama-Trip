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

    /**
     * Puntos reales muestreados (RDP 12 m) desde `assets/gpx/la-silampa/la_silampa_ida.gpx`
     * (277 puntos originales; 2 851 m GPS haversine, descenso neto 621 m → 374 m con
     * +228 m de ganancia positiva y -475 m de descenso, 127,6 m de curvatura lateral).
     * Las métricas de reloj (`cubittMetrics`: 3 200 m / +511 m) se conservan intactas
     * desde las capturas reales del Cubitt Aura Pro 2 sin inventar datos.
     */
    private val laSilampaOutboundPoints: List<CuratedTrailPoint> = listOf(
        CuratedTrailPoint(GeoPoint(8.472085, -80.900389), 621.0),
        CuratedTrailPoint(GeoPoint(8.471717, -80.900660), 619.0),
        CuratedTrailPoint(GeoPoint(8.471827, -80.901012), 625.0),
        CuratedTrailPoint(GeoPoint(8.472101, -80.901218), 633.0),
        CuratedTrailPoint(GeoPoint(8.471953, -80.901642), 654.0),
        CuratedTrailPoint(GeoPoint(8.472336, -80.902665), 645.0),
        CuratedTrailPoint(GeoPoint(8.472293, -80.902947), 645.0),
        CuratedTrailPoint(GeoPoint(8.471857, -80.903438), 637.0),
        CuratedTrailPoint(GeoPoint(8.471698, -80.904228), 632.0),
        CuratedTrailPoint(GeoPoint(8.470908, -80.904705), 616.0),
        CuratedTrailPoint(GeoPoint(8.470552, -80.905825), 609.0),
        CuratedTrailPoint(GeoPoint(8.469531, -80.906384), 630.0),
        CuratedTrailPoint(GeoPoint(8.468719, -80.907581), 690.0),
        CuratedTrailPoint(GeoPoint(8.468365, -80.908966), 670.0),
        CuratedTrailPoint(GeoPoint(8.468028, -80.909503), 660.0),
        CuratedTrailPoint(GeoPoint(8.468151, -80.909835), 657.0),
        CuratedTrailPoint(GeoPoint(8.467677, -80.910363), 644.0),
        CuratedTrailPoint(GeoPoint(8.467701, -80.911961), 617.0),
        CuratedTrailPoint(GeoPoint(8.467449, -80.912450), 614.0),
        CuratedTrailPoint(GeoPoint(8.467602, -80.913736), 613.0),
        CuratedTrailPoint(GeoPoint(8.467954, -80.914276), 609.0),
        CuratedTrailPoint(GeoPoint(8.467886, -80.915075), 600.0),
        CuratedTrailPoint(GeoPoint(8.467511, -80.915800), 586.0),
        CuratedTrailPoint(GeoPoint(8.467040, -80.916205), 574.0),
        CuratedTrailPoint(GeoPoint(8.466910, -80.916676), 559.0),
        CuratedTrailPoint(GeoPoint(8.466888, -80.916481), 552.0),
        CuratedTrailPoint(GeoPoint(8.466520, -80.916756), 544.0),
        CuratedTrailPoint(GeoPoint(8.466218, -80.918173), 471.0),
        CuratedTrailPoint(GeoPoint(8.465870, -80.918308), 461.0),
        CuratedTrailPoint(GeoPoint(8.464644, -80.919730), 398.0),
        CuratedTrailPoint(GeoPoint(8.464857, -80.920452), 385.0),
        CuratedTrailPoint(GeoPoint(8.464551, -80.920795), 374.0),
    )

    /**
     * Puntos reales muestreados (RDP 12 m) desde `assets/gpx/la-silampa/la_silampa_regreso.gpx`
     * (236 puntos originales; 2 805 m GPS haversine, ascenso neto 372 m → 616 m con
     * +510 m de ganancia positiva y -266 m de descenso).
     */
    private val laSilampaReturnPoints: List<CuratedTrailPoint> = listOf(
        CuratedTrailPoint(GeoPoint(8.464638, -80.920643), 372.0),
        CuratedTrailPoint(GeoPoint(8.464879, -80.920440), 385.0),
        CuratedTrailPoint(GeoPoint(8.464658, -80.920057), 396.0),
        CuratedTrailPoint(GeoPoint(8.464704, -80.919669), 406.0),
        CuratedTrailPoint(GeoPoint(8.465811, -80.918341), 459.0),
        CuratedTrailPoint(GeoPoint(8.466259, -80.918071), 476.0),
        CuratedTrailPoint(GeoPoint(8.466206, -80.917339), 499.0),
        CuratedTrailPoint(GeoPoint(8.466463, -80.916644), 523.0),
        CuratedTrailPoint(GeoPoint(8.467006, -80.916505), 549.0),
        CuratedTrailPoint(GeoPoint(8.467010, -80.916231), 563.0),
        CuratedTrailPoint(GeoPoint(8.467510, -80.915799), 575.0),
        CuratedTrailPoint(GeoPoint(8.467854, -80.915174), 590.0),
        CuratedTrailPoint(GeoPoint(8.468029, -80.912738), 626.0),
        CuratedTrailPoint(GeoPoint(8.467660, -80.912046), 617.0),
        CuratedTrailPoint(GeoPoint(8.467681, -80.910346), 629.0),
        CuratedTrailPoint(GeoPoint(8.468127, -80.909879), 646.0),
        CuratedTrailPoint(GeoPoint(8.468017, -80.909491), 652.0),
        CuratedTrailPoint(GeoPoint(8.468329, -80.909041), 663.0),
        CuratedTrailPoint(GeoPoint(8.468862, -80.907348), 666.0),
        CuratedTrailPoint(GeoPoint(8.469552, -80.906387), 629.0),
        CuratedTrailPoint(GeoPoint(8.470577, -80.905800), 607.0),
        CuratedTrailPoint(GeoPoint(8.470855, -80.904793), 612.0),
        CuratedTrailPoint(GeoPoint(8.471769, -80.904082), 631.0),
        CuratedTrailPoint(GeoPoint(8.471886, -80.903410), 633.0),
        CuratedTrailPoint(GeoPoint(8.472315, -80.902659), 641.0),
        CuratedTrailPoint(GeoPoint(8.471928, -80.901653), 648.0),
        CuratedTrailPoint(GeoPoint(8.472107, -80.901242), 634.0),
        CuratedTrailPoint(GeoPoint(8.471730, -80.900729), 619.0),
        CuratedTrailPoint(GeoPoint(8.472031, -80.900288), 616.0),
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
            elevationMeters = 621,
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
            elevationMeters = 372,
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
