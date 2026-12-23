package com.panamatrip.app.features.explore.ui

import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.PostComment

data class FeedPostUi(
    val post: CommunityPost,
    val affinity: Float,
    val distanceMeters: Int,
    /** Trazo de la ruta asociada (curada o destino) mostrado debajo de las fotos. */
    val trackPath: List<GeoPoint> = emptyList(),
)

data class CollectionOptionUi(
    val id: String,
    val name: String,
    val symbol: String,
    val postCount: Int,
    val containsPost: Boolean,
)

data class CommentSheetUi(
    val postId: String,
    val destinationName: String,
    val comments: List<PostComment>,
)

data class SaveSheetUi(
    val post: CommunityPost,
    val collections: List<CollectionOptionUi>,
)

/** El feed social de Inicio es una sola vista: sin pestañas ni directorio. */
sealed interface ExploreUiState {

    data object Loading : ExploreUiState

    data class Content(
        val posts: List<FeedPostUi>,
        val guestMode: Boolean,
        val commentSheet: CommentSheetUi? = null,
        val saveSheet: SaveSheetUi? = null,
    ) : ExploreUiState

    data object Empty : ExploreUiState

    data class Error(val error: UiError) : ExploreUiState
}
