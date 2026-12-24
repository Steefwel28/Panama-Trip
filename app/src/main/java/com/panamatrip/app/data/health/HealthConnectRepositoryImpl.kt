package com.panamatrip.app.data.health

import com.panamatrip.app.domain.health.HealthConnectAvailability
import com.panamatrip.app.domain.health.HealthConnectRepository
import com.panamatrip.app.domain.health.HealthDeduplicator
import com.panamatrip.app.domain.health.HealthSyncState
import com.panamatrip.app.domain.health.ManualCubittEntry
import com.panamatrip.app.domain.health.PhoneSensorSnapshot
import com.panamatrip.app.domain.health.TelemetrySource
import com.panamatrip.app.domain.health.UnifiedHealthSummary
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.track.CubittMetrics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.TimeUnit

class HealthConnectRepositoryImpl(
    private val dataSource: HealthConnectDataSource,
    private val manualBackupStore: ManualCubittBackupStore,
    private val clock: () -> Long = System::currentTimeMillis,
) : HealthConnectRepository {

    private val _state = MutableStateFlow(
        HealthSyncState(
            availability = dataSource.checkAvailability(),
            requiredPermissionsCount = dataSource.requiredPermissions.size,
        ),
    )
    override val state: StateFlow<HealthSyncState> = _state.asStateFlow()

    override val requiredPermissions: Set<String> = dataSource.requiredPermissions

    override suspend fun refreshStatus() {
        val availability = dataSource.checkAvailability()
        val granted = if (availability == HealthConnectAvailability.AVAILABLE) {
            dataSource.getGrantedPermissions()
        } else {
            emptySet()
        }
        _state.update {
            it.copy(
                availability = availability,
                permissionsGranted = granted.size == requiredPermissions.size,
                grantedPermissionsCount = granted.size,
                requiredPermissionsCount = requiredPermissions.size,
            )
        }
    }

    override suspend fun syncRecent(
        windowHours: Int,
        phoneFallback: PhoneSensorSnapshot?,
    ): UnifiedHealthSummary {
        val now = clock()
        val start = now - TimeUnit.HOURS.toMillis(windowHours.coerceAtLeast(1).toLong())
        _state.update { it.copy(isSyncing = true) }
        return try {
            val availability = dataSource.checkAvailability()
            val granted = if (availability == HealthConnectAvailability.AVAILABLE) {
                dataSource.getGrantedPermissions()
            } else {
                emptySet()
            }
            val bundle = if (granted.isNotEmpty()) {
                dataSource.readWindow(start, now)
            } else {
                HealthConnectWindowBundle()
            }
            val summary = HealthDeduplicator.unify(
                stepRecords = bundle.steps,
                distanceRecords = bundle.distances,
                calorieRecords = bundle.calories,
                heartRate = bundle.heartRate,
                sessions = bundle.sessions,
                phoneFallback = phoneFallback,
                syncedAtEpochMillis = now,
            )
            _state.update {
                it.copy(
                    availability = availability,
                    permissionsGranted = granted.size == requiredPermissions.size,
                    grantedPermissionsCount = granted.size,
                    requiredPermissionsCount = requiredPermissions.size,
                    isSyncing = false,
                    summary = summary,
                )
            }
            summary
        } finally {
            _state.update { it.copy(isSyncing = false) }
        }
    }

    override suspend fun readTelemetryForTrack(
        track: RecordedTrack,
    ): Pair<CubittMetrics?, TelemetrySource> {
        val manual = manualBackupStore.get(track.id)
        val endMillis = track.finishedAtEpochMillis
            .takeIf { it > track.startedAtEpochMillis }
            ?: (track.startedAtEpochMillis + track.activeDurationMillis.coerceAtLeast(60_000L))
        val phoneSnapshot = PhoneSensorSnapshot(
            startEpochMillis = track.startedAtEpochMillis,
            endEpochMillis = endMillis,
            steps = track.stepCount,
            distanceMeters = track.distanceMeters,
        )
        val bundle = if (dataSource.hasAnyReadPermission()) {
            dataSource.readWindow(track.startedAtEpochMillis, endMillis)
        } else {
            HealthConnectWindowBundle()
        }
        val summary = HealthDeduplicator.unify(
            stepRecords = bundle.steps,
            distanceRecords = bundle.distances,
            calorieRecords = bundle.calories,
            heartRate = bundle.heartRate,
            sessions = bundle.sessions,
            phoneFallback = phoneSnapshot,
            manualCubitt = manual,
            syncedAtEpochMillis = clock(),
        )
        val metrics = HealthDeduplicator.toTrackMetrics(
            track = track,
            summary = summary,
            manualCubitt = manual,
        )
        return metrics to summary.primarySource
    }

    override fun observeManualCubitt(trackId: String): Flow<ManualCubittEntry?> =
        manualBackupStore.observe(trackId)

    override suspend fun saveManualCubitt(trackId: String, entry: ManualCubittEntry) {
        manualBackupStore.save(trackId, entry.copy(updatedAtEpochMillis = clock()))
    }
}
