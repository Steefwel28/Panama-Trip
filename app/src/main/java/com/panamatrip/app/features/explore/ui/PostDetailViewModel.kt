package com.panamatrip.app.features.explore.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.PostComment
import com.panamatrip.app.domain.model.TerrainStatus
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class PostDetailViewModel(
    private val postId: String,
    private val communityRepository: CommunityRepository,
    private val destinationRepository: DestinationRepository,
    private val preferencesRepository: PreferencesRepository,
    private val guestAuthorName: String,
    private val guestAuthorRole: String,
) : ViewModel() {

    sealed interface UiState {
        data object Loading : UiState

        data class Content(
            val post: CommunityPost,
            val comments: List<PostComment>,
            /** Calificación vigente del usuario local en el destino del post. */
            val myRating: Int?,
            /** Invitado = solo lectura: sin composer ni like en el detalle. */
            val guestMode: Boolean = false,
        ) : UiState

        /** La publicación ya no existe o su destino se retiró del catálogo. */
        data object Missing : UiState
    }

    private data class PostSnapshot(
        val post: CommunityPost?,
        val comments: List<PostComment>,
        val authorName: String,
        val guestMode: Boolean,
    )

    val state: StateFlow<UiState> = preferencesRepository.preferences.flatMapLatest { preferences ->
        val authorName = preferences.userName.ifBlank { guestAuthorName }
        combine(
            communityRepository.observePost(postId),
            // Los likes de comentario dependen del autor local: la consulta
            // de conteos lleva su nombre para calcular `likedByMe`.
            communityRepository.observeComments(postId, authorName),
        ) { post, comments ->
            PostSnapshot(
                post = post,
                comments = comments,
                authorName = authorName,
                guestMode = preferences.guestMode,
            )
        }
    }
        .flatMapLatest { snapshot ->
            val post = snapshot.post
            if (post == null) {
                flowOf(UiState.Missing)
            } else {
                // La calificación del usuario es su reseña vigente en el
                // destino del post; si califica desde otra pantalla, la
                // vista refleja el cambio por Room reactivo.
                destinationRepository.observeReviews(post.destination.id).map { reviews ->
                    UiState.Content(
                        post = post,
                        comments = snapshot.comments,
                        guestMode = snapshot.guestMode,
                        myRating = reviews.firstOrNull { it.authorName == snapshot.authorName }?.rating,
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    fun toggleLike(post: CommunityPost) {
        viewModelScope.launch {
            runCatching {
                communityRepository.toggleLike(post.id)
                if (!post.isLiked) preferencesRepository.recordLike(post.destination)
            }
        }
    }

    /** Like de comentario: idempotente por autor local (un like por comentario). */
    fun toggleCommentLike(comment: PostComment) {
        viewModelScope.launch {
            runCatching {
                val author = preferencesRepository.preferences.first()
                    .userName.ifBlank { guestAuthorName }
                communityRepository.toggleCommentLike(comment.id, author)
            }
        }
    }

    /** Comentario directo: exige texto o chip de estado de vía, como el feed. */
    fun submitComment(body: String, terrainStatus: TerrainStatus?) {
        val trimmed = body.trim()
        if (trimmed.isEmpty() && terrainStatus == null) return
        viewModelScope.launch {
            runCatching {
                val author = preferencesRepository.preferences.first()
                    .userName.ifBlank { guestAuthorName }
                communityRepository.addComment(
                    postId = postId,
                    body = trimmed,
                    terrainStatus = terrainStatus,
                    authorName = author,
                )
            }
        }
    }

    /** Califica el destino de la publicación con 1 a 5 estrellas (upsert). */
    fun rate(post: CommunityPost, rating: Int) {
        if (rating !in MIN_RATING..MAX_RATING) return
        viewModelScope.launch {
            runCatching {
                val author = preferencesRepository.preferences.first()
                    .userName.ifBlank { guestAuthorName }
                destinationRepository.rateDestination(
                    destinationId = post.destination.id,
                    rating = rating,
                    authorName = author,
                    authorRole = guestAuthorRole,
                )
            }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L
        private const val MIN_RATING = 1
        private const val MAX_RATING = 5

        fun factory(container: AppContainer, postId: String) = viewModelFactory {
            initializer {
                PostDetailViewModel(
                    postId = postId,
                    communityRepository = container.communityRepository,
                    destinationRepository = container.destinationRepository,
                    preferencesRepository = container.preferencesRepository,
                    guestAuthorName = container.guestAuthorName,
                    guestAuthorRole = container.guestAuthorRole,
                )
            }
        }
    }
}
