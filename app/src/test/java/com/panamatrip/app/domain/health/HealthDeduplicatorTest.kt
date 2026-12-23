package com.panamatrip.app.domain.health

import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.model.TrackActivity
import com.panamatrip.app.domain.model.TrackStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthDeduplicatorTest {

    @Test
    fun `deduplica pasos y distancia cuando el reloj solapa la ventana del telefono`() {
        val watchSteps = HealthIntervalRecord(
            startEpochMillis = 1_000_000L,
            endEpochMillis = 4_600_000L,
            value = 6_183.0,
            sourcePackage = "com.google.android.wearable.app",
            isWearable = true,
        )
        val phoneHcSteps = HealthIntervalRecord(
            startEpochMillis = 1_020_000L,
            endEpochMillis = 4_580_000L,
            value = 5_900.0,
            sourcePackage = "com.google.android.apps.fitness",
            isWearable = false,
        )
        val watchDistance = HealthIntervalRecord(
            startEpochMillis = 1_000_000L,
            endEpochMillis = 4_600_000L,
            value = 3_200.0,
            sourcePackage = "com.google.android.wearable.app",
            isWearable = true,
        )
        val localPhone = PhoneSensorSnapshot(
            startEpochMillis = 1_010_000L,
            endEpochMillis = 4_590_000L,
            steps = 5_800,
            distanceMeters = 3_150,
        )

        val summary = HealthDeduplicator.unify(
            stepRecords = listOf(phoneHcSteps, watchSteps),
            distanceRecords = listOf(watchDistance),
            calorieRecords = emptyList(),
            heartRate = HealthHeartRateSummary(averageBpm = 128, minBpm = 78, maxBpm = 166, isWearable = true),
            sessions = listOf(
                HealthSessionSample(
                    id = "s-1",
                    startEpochMillis = 1_000_000L,
                    endEpochMillis = 4_600_000L,
                    title = "Caminata",
                    sourcePackage = "com.google.android.wearable.app",
                    isWearable = true,
                ),
            ),
            phoneFallback = localPhone,
            syncedAtEpochMillis = 5_000_000L,
        )

        // Prioriza el reloj y evita sumar el duplicado del teléfono (nada de 12 000 pasos).
        assertEquals(6_183, summary.steps)
        assertEquals(3_200, summary.distanceMeters)
        assertEquals(128, summary.avgHeartRateBpm)
        assertEquals(TelemetrySource.HEALTH_CONNECT_WATCH, summary.primarySource)
        assertTrue(summary.deduplicatedOverlapCount >= 2)
    }

    @Test
    fun `sin datos de Health Connect cae limpiamente a los sensores del telefono`() {
        val localPhone = PhoneSensorSnapshot(
            startEpochMillis = 1_000_000L,
            endEpochMillis = 3_000_000L,
            steps = 4_200,
            distanceMeters = 2_850,
            caloriesKcal = 240,
        )

        val summary = HealthDeduplicator.unify(
            stepRecords = emptyList(),
            distanceRecords = emptyList(),
            calorieRecords = emptyList(),
            heartRate = null,
            sessions = emptyList(),
            phoneFallback = localPhone,
            syncedAtEpochMillis = 4_000_000L,
        )

        assertEquals(4_200, summary.steps)
        assertEquals(2_850, summary.distanceMeters)
        assertEquals(240, summary.caloriesKcal)
        assertEquals(TelemetrySource.PHONE_SENSORS, summary.primarySource)
        assertEquals(0, summary.deduplicatedOverlapCount)
    }

    @Test
    fun `respaldo manual Cubitt Aura Pro 2 prevalece y construye CubittMetrics`() {
        val track = RecordedTrack(
            id = "track-test-1",
            destinationId = "la-silampa",
            destinationName = "La Silampa",
            startedAtEpochMillis = 1_000_000L,
            finishedAtEpochMillis = 5_806_000L,
            distanceMeters = 3_200,
            activeDurationMillis = 4_806_000L,
            averageSpeedKmh = 2.4,
            elevationGainMeters = 511,
            pointCount = 24,
            status = TrackStatus.COMPLETED,
            stepCount = 5_100,
            activity = TrackActivity.CAMINATA,
        )
        val manual = ManualCubittEntry(
            steps = 6_183,
            caloriesKcal = 598,
            avgHeartRateBpm = 121,
            minHeartRateBpm = 74,
            maxHeartRateBpm = 170,
            averagePowerWatts = 88,
            captureUri = "content://media/external/images/cubitt.jpg",
        )

        val summary = HealthDeduplicator.unify(
            stepRecords = emptyList(),
            distanceRecords = emptyList(),
            calorieRecords = emptyList(),
            heartRate = null,
            sessions = emptyList(),
            phoneFallback = PhoneSensorSnapshot(1_000_000L, 5_806_000L, 5_100, 3_200),
            manualCubitt = manual,
        )
        val metrics = HealthDeduplicator.toTrackMetrics(track, summary, manual)

        assertEquals(TelemetrySource.CUBITT_MANUAL, summary.primarySource)
        assertEquals(6_183, summary.steps)
        assertNotNull(metrics)
        assertEquals(6_183, metrics!!.steps)
        assertEquals(598, metrics.caloriesKcal)
        assertEquals(121, metrics.averageHeartRateBpm)
        assertEquals(88, metrics.averagePowerWatts)
    }
}
