package com.panamatrip.app.domain.health

/** Fuente efectiva de telemetría tras aplicar prioridad y deduplicación. */
enum class TelemetrySource {
    /** Reloj inteligente (Pixel Watch / Wear OS u otro wearable) vía Health Connect. */
    HEALTH_CONNECT_WATCH,

    /** Lectura desde Health Connect originada en una app del teléfono. */
    HEALTH_CONNECT_PHONE,

    /** Caída limpia al GPS y podómetro nativo del teléfono sin reloj. */
    PHONE_SENSORS,

    /** Respaldo manual / captura para relojes cerrados (p. ej. Cubitt Aura Pro 2). */
    CUBITT_MANUAL,
}

/** Estado de disponibilidad del proveedor Health Connect en el dispositivo. */
enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    NOT_INSTALLED,
    NOT_SUPPORTED,
}

/** Registro numérico por intervalo temporal leído desde Health Connect. */
data class HealthIntervalRecord(
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val value: Double,
    val sourcePackage: String,
    val isWearable: Boolean,
)

/** Sesión de ejercicio registrada en Health Connect. */
data class HealthSessionSample(
    val id: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val title: String?,
    val sourcePackage: String,
    val isWearable: Boolean,
)

/** Resumen agregado de frecuencia cardíaca en una ventana. */
data class HealthHeartRateSummary(
    val averageBpm: Int,
    val minBpm: Int,
    val maxBpm: Int,
    val isWearable: Boolean,
)

/** Lectura del teléfono (GPS + podómetro) para deduplicar contra Health Connect. */
data class PhoneSensorSnapshot(
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val steps: Int,
    val distanceMeters: Int,
    val caloriesKcal: Int? = null,
)

/**
 * Respaldo manual y captura para relojes cerrados sin integración Health Connect
 * (como Cubitt Aura Pro 2).
 */
data class ManualCubittEntry(
    val steps: Int? = null,
    val distanceMeters: Int? = null,
    val caloriesKcal: Int? = null,
    val avgHeartRateBpm: Int? = null,
    val minHeartRateBpm: Int? = null,
    val maxHeartRateBpm: Int? = null,
    val averagePowerWatts: Int? = null,
    val captureUri: String? = null,
    val updatedAtEpochMillis: Long = 0L,
) {
    val hasAnyData: Boolean
        get() = steps != null ||
            distanceMeters != null ||
            caloriesKcal != null ||
            avgHeartRateBpm != null ||
            minHeartRateBpm != null ||
            maxHeartRateBpm != null ||
            averagePowerWatts != null ||
            !captureUri.isNullOrBlank()
}

/** Resumen unificado tras deduplicar por ventana de tiempo. */
data class UnifiedHealthSummary(
    val steps: Int,
    val distanceMeters: Int,
    val caloriesKcal: Int?,
    val avgHeartRateBpm: Int?,
    val minHeartRateBpm: Int?,
    val maxHeartRateBpm: Int?,
    val sessions: List<HealthSessionSample>,
    val primarySource: TelemetrySource,
    val deduplicatedOverlapCount: Int,
    val syncedAtEpochMillis: Long,
)

/** Estado reactivo de Health Connect expuesto a Ajustes y Grabador. */
data class HealthSyncState(
    val availability: HealthConnectAvailability = HealthConnectAvailability.NOT_SUPPORTED,
    val permissionsGranted: Boolean = false,
    val grantedPermissionsCount: Int = 0,
    val requiredPermissionsCount: Int = 5,
    val isSyncing: Boolean = false,
    val summary: UnifiedHealthSummary? = null,
) {
    /** Verdadero cuando el usuario concedió parte de los permisos (p. ej. pasos sin calorías). */
    val hasPartialPermissions: Boolean
        get() = !permissionsGranted && grantedPermissionsCount > 0

    /** Permite leer las métricas concedidas aunque falte algún permiso opcional. */
    val canReadTelemetry: Boolean
        get() = availability == HealthConnectAvailability.AVAILABLE &&
            (permissionsGranted || grantedPermissionsCount > 0)
}
