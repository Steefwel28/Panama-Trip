package com.panamatrip.app.domain.health

import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.track.CubittMetrics
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Motor puro de deduplicación por ventana de tiempo entre Health Connect
 * (relojes Pixel Watch / Wear OS y apps compatibles), sensores nativos del
 * teléfono (GPS + podómetro) y respaldo manual Cubitt Aura Pro 2.
 *
 * Regla clave: nunca suma pasos ni distancia de dos fuentes que cubran la misma
 * ventana temporal; prioriza reloj > Health Connect teléfono > sensores locales.
 */
object HealthDeduplicator {

    /** Tolerancia de 2 minutos para absorber deriva de reloj entre pulsera y teléfono. */
    private const val OVERLAP_TOLERANCE_MILLIS = 120_000L

    data class DeduplicatedMetric(
        val total: Double,
        val overlapsAvoided: Int,
        val usedWearable: Boolean,
        val usedHealthConnect: Boolean,
    )

    /**
     * Unifica lecturas de Health Connect frente al respaldo del teléfono y una
     * entrada manual Cubitt opcional, evitando doble conteo en intervalos solapados.
     */
    fun unify(
        stepRecords: List<HealthIntervalRecord>,
        distanceRecords: List<HealthIntervalRecord>,
        calorieRecords: List<HealthIntervalRecord>,
        heartRate: HealthHeartRateSummary?,
        sessions: List<HealthSessionSample>,
        phoneFallback: PhoneSensorSnapshot? = null,
        manualCubitt: ManualCubittEntry? = null,
        syncedAtEpochMillis: Long = System.currentTimeMillis(),
    ): UnifiedHealthSummary {
        val dedupSteps = deduplicateMetric(stepRecords)
        val dedupDistance = deduplicateMetric(distanceRecords)
        val dedupCalories = deduplicateMetric(calorieRecords)

        var overlapsAvoided = dedupSteps.overlapsAvoided +
            dedupDistance.overlapsAvoided +
            dedupCalories.overlapsAvoided

        val hcCoversPhoneSteps = phoneFallback != null &&
            phoneFallback.steps > 0 &&
            stepRecords.any { overlapsWindow(it.startEpochMillis, it.endEpochMillis, phoneFallback.startEpochMillis, phoneFallback.endEpochMillis) }

        val hcCoversPhoneDistance = phoneFallback != null &&
            phoneFallback.distanceMeters > 0 &&
            distanceRecords.any { overlapsWindow(it.startEpochMillis, it.endEpochMillis, phoneFallback.startEpochMillis, phoneFallback.endEpochMillis) }

        if (hcCoversPhoneSteps) overlapsAvoided++
        if (hcCoversPhoneDistance) overlapsAvoided++

        val hcStepsInt = dedupSteps.total.roundToInt().coerceAtLeast(0)
        val hcDistanceInt = dedupDistance.total.roundToInt().coerceAtLeast(0)
        val hcCaloriesInt = dedupCalories.total.roundToInt().takeIf { it > 0 }

        val mergedSteps = when {
            manualCubitt?.steps != null && manualCubitt.steps > 0 -> manualCubitt.steps
            hcStepsInt > 0 && hcCoversPhoneSteps -> hcStepsInt
            hcStepsInt > 0 && phoneFallback != null && phoneFallback.steps > 0 ->
                // Intervalo disjunto: suma únicamente lo que no se solapa.
                hcStepsInt + phoneFallback.steps
            hcStepsInt > 0 -> hcStepsInt
            else -> phoneFallback?.steps?.coerceAtLeast(0) ?: 0
        }

        val mergedDistance = when {
            manualCubitt?.distanceMeters != null && manualCubitt.distanceMeters > 0 ->
                manualCubitt.distanceMeters
            hcDistanceInt > 0 && hcCoversPhoneDistance -> hcDistanceInt
            hcDistanceInt > 0 && phoneFallback != null && phoneFallback.distanceMeters > 0 ->
                hcDistanceInt + phoneFallback.distanceMeters
            hcDistanceInt > 0 -> hcDistanceInt
            else -> phoneFallback?.distanceMeters?.coerceAtLeast(0) ?: 0
        }

        val mergedCalories = manualCubitt?.caloriesKcal?.takeIf { it > 0 }
            ?: hcCaloriesInt
            ?: phoneFallback?.caloriesKcal?.takeIf { it > 0 }

        val avgHr = manualCubitt?.avgHeartRateBpm?.takeIf { it > 0 } ?: heartRate?.averageBpm
        val minHr = manualCubitt?.minHeartRateBpm?.takeIf { it > 0 } ?: heartRate?.minBpm
        val maxHr = manualCubitt?.maxHeartRateBpm?.takeIf { it > 0 } ?: heartRate?.maxBpm

        val anyWearable = dedupSteps.usedWearable ||
            dedupDistance.usedWearable ||
            dedupCalories.usedWearable ||
            (heartRate?.isWearable == true) ||
            sessions.any { it.isWearable }

        val anyHealthConnect = dedupSteps.usedHealthConnect ||
            dedupDistance.usedHealthConnect ||
            dedupCalories.usedHealthConnect ||
            heartRate != null ||
            sessions.isNotEmpty()

        val primarySource = when {
            manualCubitt?.hasAnyData == true -> TelemetrySource.CUBITT_MANUAL
            anyWearable -> TelemetrySource.HEALTH_CONNECT_WATCH
            anyHealthConnect -> TelemetrySource.HEALTH_CONNECT_PHONE
            else -> TelemetrySource.PHONE_SENSORS
        }

        return UnifiedHealthSummary(
            steps = mergedSteps,
            distanceMeters = mergedDistance,
            caloriesKcal = mergedCalories,
            avgHeartRateBpm = avgHr,
            minHeartRateBpm = minHr,
            maxHeartRateBpm = maxHr,
            sessions = sessions.sortedByDescending { it.startEpochMillis },
            primarySource = primarySource,
            deduplicatedOverlapCount = overlapsAvoided,
            syncedAtEpochMillis = syncedAtEpochMillis,
        )
    }

    /**
     * Deduplica registros de una misma métrica (pasos, distancia o calorías):
     * los registros de reloj tienen prioridad sobre los del teléfono cuando
     * sus ventanas de tiempo se solapan.
     */
    fun deduplicateMetric(records: List<HealthIntervalRecord>): DeduplicatedMetric {
        if (records.isEmpty()) {
            return DeduplicatedMetric(
                total = 0.0,
                overlapsAvoided = 0,
                usedWearable = false,
                usedHealthConnect = false,
            )
        }
        // Prioridad: wearables primero, luego mayor valor/ventana más temprana.
        val prioritized = records
            .filter { it.value > 0.0 && it.endEpochMillis >= it.startEpochMillis }
            .sortedWith(
                compareByDescending<HealthIntervalRecord> { it.isWearable }
                    .thenBy { it.startEpochMillis }
                    .thenByDescending { it.value },
            )
        val accepted = mutableListOf<HealthIntervalRecord>()
        var overlapsAvoided = 0

        for (candidate in prioritized) {
            val overlapsExisting = accepted.any { kept ->
                // Misma fuente no se descarta salvo solape real; fuentes distintas solapadas sí.
                val sameSource = kept.sourcePackage == candidate.sourcePackage
                val hasStrictOverlap = overlapMillis(
                    kept.startEpochMillis,
                    kept.endEpochMillis,
                    candidate.startEpochMillis,
                    candidate.endEpochMillis,
                ) > 0L
                val hasCrossSourceOverlap = !sameSource && overlapsWindow(
                    kept.startEpochMillis,
                    kept.endEpochMillis,
                    candidate.startEpochMillis,
                    candidate.endEpochMillis,
                )
                hasStrictOverlap || hasCrossSourceOverlap
            }
            if (overlapsExisting) {
                overlapsAvoided++
            } else {
                accepted += candidate
            }
        }

        return DeduplicatedMetric(
            total = accepted.sumOf { it.value },
            overlapsAvoided = overlapsAvoided,
            usedWearable = accepted.any { it.isWearable },
            usedHealthConnect = accepted.isNotEmpty(),
        )
    }

    /** Convierte la telemetría unificada en `CubittMetrics` para `TrackDetailSheet`. */
    fun toTrackMetrics(
        track: RecordedTrack,
        summary: UnifiedHealthSummary?,
        manualCubitt: ManualCubittEntry?,
    ): CubittMetrics? {
        val hasManual = manualCubitt?.hasAnyData == true
        val hasHealth = summary != null && (
            summary.primarySource == TelemetrySource.HEALTH_CONNECT_WATCH ||
                summary.primarySource == TelemetrySource.HEALTH_CONNECT_PHONE
            )
        if (!hasManual && !hasHealth) return null

        val distance = manualCubitt?.distanceMeters?.takeIf { it > 0 }
            ?: track.distanceMeters.takeIf { it > 0 }
            ?: summary?.distanceMeters
            ?: 0
        val steps = manualCubitt?.steps?.takeIf { it > 0 }
            ?: summary?.steps?.takeIf { it > 0 }
            ?: track.stepCount.takeIf { it > 0 }
        val calories = manualCubitt?.caloriesKcal?.takeIf { it > 0 } ?: summary?.caloriesKcal
        val avgHr = manualCubitt?.avgHeartRateBpm?.takeIf { it > 0 } ?: summary?.avgHeartRateBpm
        val minHr = manualCubitt?.minHeartRateBpm?.takeIf { it > 0 } ?: summary?.minHeartRateBpm
        val maxHr = manualCubitt?.maxHeartRateBpm?.takeIf { it > 0 } ?: summary?.maxHeartRateBpm
        val power = manualCubitt?.averagePowerWatts?.takeIf { it > 0 }

        return CubittMetrics(
            distanceMeters = distance,
            durationMillis = track.activeDurationMillis,
            elevationGainMeters = track.elevationGainMeters,
            averagePaceSecPerKm = CubittMetrics.computePaceSecPerKm(distance, track.activeDurationMillis),
            averageHeartRateBpm = avgHr,
            minHeartRateBpm = minHr,
            maxHeartRateBpm = maxHr,
            steps = steps,
            caloriesKcal = calories,
            averagePowerWatts = power,
        )
    }

    internal fun overlapsWindow(
        startA: Long,
        endA: Long,
        startB: Long,
        endB: Long,
        toleranceMillis: Long = OVERLAP_TOLERANCE_MILLIS,
    ): Boolean {
        val expandedStartA = startA - toleranceMillis
        val expandedEndA = endA + toleranceMillis
        return max(expandedStartA, startB) <= min(expandedEndA, endB)
    }

    private fun overlapMillis(
        startA: Long,
        endA: Long,
        startB: Long,
        endB: Long,
    ): Long = (min(endA, endB) - max(startA, startB)).coerceAtLeast(0L)
}
