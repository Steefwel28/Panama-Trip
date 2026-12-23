package com.panamatrip.app.data.health

import android.content.Context
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.panamatrip.app.domain.health.HealthConnectAvailability
import com.panamatrip.app.domain.health.HealthHeartRateSummary
import com.panamatrip.app.domain.health.HealthIntervalRecord
import com.panamatrip.app.domain.health.HealthSessionSample
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.Instant
import kotlin.math.roundToInt

/** Lectura cruda de Health Connect para una ventana temporal. */
data class HealthConnectWindowBundle(
    val steps: List<HealthIntervalRecord> = emptyList(),
    val distances: List<HealthIntervalRecord> = emptyList(),
    val calories: List<HealthIntervalRecord> = emptyList(),
    val heartRate: HealthHeartRateSummary? = null,
    val sessions: List<HealthSessionSample> = emptyList(),
)

/**
 * Fuente de datos Android para Health Connect (`androidx.health.connect:connect-client`).
 * Toda operación corre en [ioDispatcher] y degrada limpiamente si Health Connect
 * no está instalado, requiere actualización o el usuario deniega permisos.
 */
class HealthConnectDataSource(
    private val appContext: Context,
    private val ioDispatcher: CoroutineDispatcher,
) {

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
    )

    fun checkAvailability(): HealthConnectAvailability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return HealthConnectAvailability.NOT_SUPPORTED
        }
        return when (runCatching { HealthConnectClient.getSdkStatus(appContext, PROVIDER_PACKAGE) }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.NOT_INSTALLED
        }
    }

    suspend fun hasAllPermissions(): Boolean = withContext(ioDispatcher) {
        if (checkAvailability() != HealthConnectAvailability.AVAILABLE) return@withContext false
        runCatching {
            val client = HealthConnectClient.getOrCreate(appContext)
            val granted = client.permissionController.getGrantedPermissions()
            requiredPermissions.all { it in granted }
        }.getOrDefault(false)
    }

    suspend fun readWindow(
        startEpochMillis: Long,
        endEpochMillis: Long,
    ): HealthConnectWindowBundle = withContext(ioDispatcher) {
        if (endEpochMillis <= startEpochMillis) return@withContext HealthConnectWindowBundle()
        if (checkAvailability() != HealthConnectAvailability.AVAILABLE) {
            return@withContext HealthConnectWindowBundle()
        }
        val client = runCatching { HealthConnectClient.getOrCreate(appContext) }.getOrNull()
            ?: return@withContext HealthConnectWindowBundle()
        val granted = runCatching { client.permissionController.getGrantedPermissions() }
            .getOrDefault(emptySet())
        if (granted.isEmpty()) return@withContext HealthConnectWindowBundle()

        val filter = TimeRangeFilter.between(
            Instant.ofEpochMilli(startEpochMillis),
            Instant.ofEpochMilli(endEpochMillis),
        )

        val steps = if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
            runCatching {
                client.readRecords(ReadRecordsRequest(StepsRecord::class, timeRangeFilter = filter))
                    .records
                    .map { record ->
                        HealthIntervalRecord(
                            startEpochMillis = record.startTime.toEpochMilli(),
                            endEpochMillis = record.endTime.toEpochMilli(),
                            value = record.count.toDouble(),
                            sourcePackage = record.metadata.dataOrigin.packageName,
                            isWearable = isWearableOrigin(record.metadata),
                        )
                    }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val distances = if (HealthPermission.getReadPermission(DistanceRecord::class) in granted) {
            runCatching {
                client.readRecords(ReadRecordsRequest(DistanceRecord::class, timeRangeFilter = filter))
                    .records
                    .map { record ->
                        HealthIntervalRecord(
                            startEpochMillis = record.startTime.toEpochMilli(),
                            endEpochMillis = record.endTime.toEpochMilli(),
                            value = record.distance.inMeters,
                            sourcePackage = record.metadata.dataOrigin.packageName,
                            isWearable = isWearableOrigin(record.metadata),
                        )
                    }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val calories = if (HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) in granted) {
            runCatching {
                client.readRecords(
                    ReadRecordsRequest(TotalCaloriesBurnedRecord::class, timeRangeFilter = filter),
                )
                    .records
                    .map { record ->
                        HealthIntervalRecord(
                            startEpochMillis = record.startTime.toEpochMilli(),
                            endEpochMillis = record.endTime.toEpochMilli(),
                            value = record.energy.inKilocalories,
                            sourcePackage = record.metadata.dataOrigin.packageName,
                            isWearable = isWearableOrigin(record.metadata),
                        )
                    }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val heartRate = if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
            runCatching {
                val hrRecords = client.readRecords(
                    ReadRecordsRequest(HeartRateRecord::class, timeRangeFilter = filter),
                ).records
                val bpms = hrRecords.flatMap { it.samples }.map { it.beatsPerMinute.toInt() }.filter { it > 0 }
                if (bpms.isEmpty()) {
                    null
                } else {
                    HealthHeartRateSummary(
                        averageBpm = bpms.average().roundToInt(),
                        minBpm = bpms.min(),
                        maxBpm = bpms.max(),
                        isWearable = hrRecords.any { isWearableOrigin(it.metadata) },
                    )
                }
            }.getOrNull()
        } else {
            null
        }

        val sessions = if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) {
            runCatching {
                client.readRecords(
                    ReadRecordsRequest(ExerciseSessionRecord::class, timeRangeFilter = filter),
                )
                    .records
                    .map { record ->
                        HealthSessionSample(
                            id = record.metadata.id,
                            startEpochMillis = record.startTime.toEpochMilli(),
                            endEpochMillis = record.endTime.toEpochMilli(),
                            title = record.title?.takeIf { it.isNotBlank() },
                            sourcePackage = record.metadata.dataOrigin.packageName,
                            isWearable = isWearableOrigin(record.metadata),
                        )
                    }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        HealthConnectWindowBundle(
            steps = steps,
            distances = distances,
            calories = calories,
            heartRate = heartRate,
            sessions = sessions,
        )
    }

    private fun isWearableOrigin(metadata: Metadata): Boolean {
        val deviceType = metadata.device?.type
        if (deviceType == Device.TYPE_WATCH ||
            deviceType == Device.TYPE_FITNESS_BAND ||
            deviceType == Device.TYPE_CHEST_STRAP ||
            deviceType == Device.TYPE_RING
        ) {
            return true
        }
        val pkg = metadata.dataOrigin.packageName.lowercase()
        return WEARABLE_PACKAGE_HINTS.any { hint -> pkg.contains(hint) }
    }

    companion object {
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
        private val WEARABLE_PACKAGE_HINTS = listOf(
            "wear",
            "fitbit",
            "garmin",
            "shealth",
            "polar",
            "suunto",
            "coros",
            "amazfit",
            "zepp",
        )
    }
}
