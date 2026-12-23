package com.panamatrip.app.domain.health

import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.track.CubittMetrics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Contrato de telemetría unificada: Health Connect (Pixel Watch / Wear OS y
 * compatibles) con deduplicación frente a sensores del teléfono y respaldo
 * manual/captura para relojes cerrados como Cubitt Aura Pro 2.
 */
interface HealthConnectRepository {
    val state: StateFlow<HealthSyncState>

    /** Conjunto de permisos Health Connect solicitados al usuario. */
    val requiredPermissions: Set<String>

    /** Actualiza disponibilidad de Health Connect y permisos concedidos. */
    suspend fun refreshStatus()

    /** Sincroniza la ventana reciente aplicando deduplicación frente al teléfono. */
    suspend fun syncRecent(
        windowHours: Int = 24,
        phoneFallback: PhoneSensorSnapshot? = null,
    ): UnifiedHealthSummary

    /** Enriquece una pista grabada en su ventana temporal exacta, sin doble conteo. */
    suspend fun readTelemetryForTrack(
        track: RecordedTrack,
    ): Pair<CubittMetrics?, TelemetrySource>

    /** Respaldo manual/captura Cubitt Aura Pro 2 guardado localmente para una pista. */
    fun observeManualCubitt(trackId: String): Flow<ManualCubittEntry?>

    /** Guarda de forma local y offline el respaldo manual/captura de una pista. */
    suspend fun saveManualCubitt(trackId: String, entry: ManualCubittEntry)
}
