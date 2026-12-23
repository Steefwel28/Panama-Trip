package com.panamatrip.app.features.postcomposer.ui

import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.PostMediaType
import com.panamatrip.app.domain.model.TrackActivity
import com.panamatrip.app.domain.photo.ExifCheck
import com.panamatrip.app.domain.photo.ExifMetadata

/** Dificultad percibida por el usuario al guardar su actividad. */
enum class PerceivedDifficulty {
    EASY,
    MODERATE,
    CHALLENGING,
    EPIC,
}

/** Resumen de actividad recién guardada tras la animación corta de cierre. */
data class SavedActivitySummary(
    val title: String,
    val description: String,
    val destinationName: String,
    val activityType: TrackActivity,
    val difficulty: PerceivedDifficulty,
    val mediaCount: Int,
    val hasLinkedTrack: Boolean,
)

/** Medio ya copiado al almacenamiento interno y listo para publicar. */
data class ComposerMediaUi(
    val id: String,
    val fileUri: String,
    val mimeType: String,
    val type: PostMediaType,
    val width: Int,
    val height: Int,
    val durationMillis: Long? = null,
    val check: ExifCheck? = null,
    val metadata: ExifMetadata? = null,
    val capturedAtEpochMillis: Long? = null,
)

/** Destino más cercano al GPS actual; nunca se autoselecciona. */
data class NearbyDestinationUi(
    val destination: Destination,
    val distanceMeters: Int,
)

/** Ruta grabada que se puede vincular (máximo una por publicación). */
data class TrackOptionUi(
    val id: String,
    val name: String,
    val distanceMeters: Int,
    val finishedAtEpochMillis: Long,
)

sealed interface PostComposerUiState {

    data object Loading : PostComposerUiState

    data class Content(
        val destinations: List<Destination>,
        val selectedDestination: Destination?,
        val title: String = "",
        val caption: String,
        val activityType: TrackActivity = TrackActivity.CAMINATA,
        val difficulty: PerceivedDifficulty = PerceivedDifficulty.MODERATE,
        val mentionSuggestions: List<String> = emptyList(),
        val media: List<ComposerMediaUi>,
        val searchQuery: String,
        val nearby: NearbyDestinationUi?,
        val tracks: List<TrackOptionUi>,
        val linkedTrackId: String?,
        val isBusy: Boolean,
        val savedSummary: SavedActivitySummary? = null,
    ) : PostComposerUiState {
        val canPublish: Boolean
            get() = !isBusy &&
                selectedDestination != null &&
                media.isNotEmpty() &&
                (caption.isNotBlank() || title.isNotBlank())
    }

    data object Empty : PostComposerUiState

    data class Error(val error: UiError) : PostComposerUiState
}
