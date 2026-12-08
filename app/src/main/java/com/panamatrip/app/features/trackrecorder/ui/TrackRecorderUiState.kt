package com.panamatrip.app.features.trackrecorder.ui

import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.RecorderStatus
import com.panamatrip.app.domain.model.TrackActivity

/** Recorrido guardado que se muestra como trofeo en el historial. */
data class RecordedTrackUi(
    val id: String,
    val destinationName: String?,
    val startedAtEpochMillis: Long,
    val distanceMeters: Int,
    val activeDurationMillis: Long,
    val averageSpeedKmh: Double,
    val elevationGainMeters: Int,
    val validWalkingDistanceMeters: Int = distanceMeters,
    val stepCount: Int = 0,
    val activity: TrackActivity = TrackActivity.CAMINATA,
)

/** Sesión activa mientras el ForegroundService graba en segundo plano. */
data class ActiveTrackUi(
    val status: RecorderStatus,
    val destinationName: String?,
    val startedAtEpochMillis: Long,
    val distanceMeters: Int,
    val activeDurationMillis: Long,
    val averageSpeedKmh: Double,
    val elevationGainMeters: Int,
    val pointCount: Int,
    val validWalkingDistanceMeters: Int = distanceMeters,
    val stepCount: Int = 0,
    val path: List<GeoPoint> = emptyList(),
    val activity: TrackActivity = TrackActivity.CAMINATA,
)

sealed interface TrackRecorderUiState {

    data object Loading : TrackRecorderUiState

    data class Content(
        val active: ActiveTrackUi?,
        val history: List<RecordedTrackUi>,
        /** Track que quedó IN_PROGRESS tras morir el proceso y puede rescatarse. */
        val resumable: RecordedTrackUi? = null,
        /** Actividad elegida antes de iniciar; fija mientras el servicio graba. */
        val selectedActivity: TrackActivity = TrackActivity.CAMINATA,
    ) : TrackRecorderUiState

    data class Error(val error: UiError) : TrackRecorderUiState
}
