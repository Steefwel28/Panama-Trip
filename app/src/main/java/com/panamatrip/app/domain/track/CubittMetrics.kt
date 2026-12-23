package com.panamatrip.app.domain.track

import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.model.TrackPoint
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Métricas opcionales de expedición compatibles con relojes Cubitt:
 * distancia, duración, elevación máx/ganancia suavizada, ritmo promedio,
 * PPM medio/rango, pasos, calorías y potencia (W).
 */
data class CubittMetrics(
    val distanceMeters: Int,
    val durationMillis: Long,
    val maxElevationMeters: Int? = null,
    val elevationGainMeters: Int,
    val averagePaceSecPerKm: Int? = null,
    val averageHeartRateBpm: Int? = null,
    val minHeartRateBpm: Int? = null,
    val maxHeartRateBpm: Int? = null,
    val steps: Int? = null,
    val caloriesKcal: Int? = null,
    val averagePowerWatts: Int? = null,
    val elevationSmoothed: Boolean = false,
) {
    val hasWatchTelemetry: Boolean
        get() = averageHeartRateBpm != null ||
            (minHeartRateBpm != null && maxHeartRateBpm != null) ||
            caloriesKcal != null ||
            averagePowerWatts != null ||
            (steps != null && steps > 0)

    companion object {
        /**
         * Deriva métricas limpias para `TrackDetailSheet`: aplica suavizado
         * ligero de altitud sobre los puntos reales para limpiar picos
         * barométricos y calcula el ritmo promedio si hay distancia y tiempo.
         */
        fun resolve(
            track: RecordedTrack,
            points: List<TrackPoint>,
            override: CubittMetrics? = null,
        ): CubittMetrics {
            val rawElevations = points.map { it.elevationMeters }
            val hasElevationPoints = rawElevations.count { it != null && it.isFinite() } >= 3
            val smoothedMax = ElevationGainCalculator.smoothedMaxElevationMeters(rawElevations)
            val smoothedGain = if (hasElevationPoints) {
                ElevationGainCalculator.gainMeters(points)
            } else {
                track.elevationGainMeters
            }
            val computedPace = computePaceSecPerKm(
                distanceMeters = override?.distanceMeters ?: track.distanceMeters,
                durationMillis = override?.durationMillis ?: track.activeDurationMillis,
            )
            return CubittMetrics(
                distanceMeters = override?.distanceMeters ?: track.distanceMeters,
                durationMillis = override?.durationMillis ?: track.activeDurationMillis,
                maxElevationMeters = override?.maxElevationMeters ?: smoothedMax,
                elevationGainMeters = override?.elevationGainMeters ?: smoothedGain,
                averagePaceSecPerKm = override?.averagePaceSecPerKm ?: computedPace,
                averageHeartRateBpm = override?.averageHeartRateBpm,
                minHeartRateBpm = override?.minHeartRateBpm,
                maxHeartRateBpm = override?.maxHeartRateBpm,
                steps = override?.steps ?: track.stepCount.takeIf { it > 0 },
                caloriesKcal = override?.caloriesKcal,
                averagePowerWatts = override?.averagePowerWatts,
                elevationSmoothed = override?.elevationSmoothed ?: hasElevationPoints,
            )
        }

        fun computePaceSecPerKm(distanceMeters: Int, durationMillis: Long): Int? {
            if (distanceMeters < MIN_PACE_DISTANCE_METERS || durationMillis <= 0L) return null
            val km = distanceMeters / 1000.0
            val totalSeconds = durationMillis / 1000.0
            return (totalSeconds / km).roundToInt().coerceAtLeast(1)
        }

        fun formatPace(secPerKm: Int): String {
            val safe = secPerKm.coerceAtLeast(0)
            val minutes = safe / 60
            val seconds = safe % 60
            return String.format(Locale.US, "%d'%02d\"", minutes, seconds)
        }

        private const val MIN_PACE_DISTANCE_METERS = 50
    }
}
