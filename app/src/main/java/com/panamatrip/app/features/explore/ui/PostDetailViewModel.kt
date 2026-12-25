package com.panamatrip.app.features.explore.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.data.track.LoadedDestinationTrails
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.PostComment
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.model.TerrainStatus
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.TrackRepository
import com.panamatrip.app.domain.track.CubittMetrics
import com.panamatrip.app.domain.track.CuratedTrailCatalog
import com.panamatrip.app.domain.track.TrailPoi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Origen del trazo GPX mostrado en el detalle de publicación. */
enum class PostRouteSource {
    RECORDED_TRACK,
    CURATED_GPX,
}

/**
 * Resumen de trayecto y mapa resuelto en `PostDetailViewModel` sin duplicar
 * lógica en la UI ni perder datos al entrar desde el feed o el buscador.
 */
sealed interface PostRouteSummary {

    /** Recorrido GPX completo (pista grabada adjunta o trazo curado del destino). */
    data class GpxTrack(
        val track: RecordedTrack,
        val path: List<GeoPoint>,
        val title: String,
        val distanceMeters: Int,
        val elevationGainMeters: Int,
        val source: PostRouteSource,
        val cubittMetrics: CubittMetrics? = null,
        val pois: List<TrailPoi> = emptyList(),
        val terrainTags: List<String> = emptyList(),
    ) : PostRouteSummary

    /**
     * Publicación sin GPX adjunto: conserva el segmento de referencia del
     * destino (`parking → attraction`) cuando existe, o queda vacío para el
     * estado fallback limpio.
     */
    data class NoGpx(
        val referencePath: List<GeoPoint> = emptyList(),
        val distanceMeters: Int = 0,
        val elevationGainMeters: Int = 0,
    ) : PostRouteSummary
}

/**
 * Segmento de referencia mínimo de un destino cuando no hay GPX adjunto ni curado.
 * Compartido por `ExploreViewModel` y `PostDetailViewModel`.
 */
internal fun resolveDestinationFallbackPath(destination: Destination): List<GeoPoint> =
    resolveDestinationFallbackPath(destination.parking, destination.attraction)

internal fun resolveDestinationFallbackPath(
    parking: GeoPoint,
    attraction: GeoPoint,
): List<GeoPoint> = if (parking != attraction) listOf(parking, attraction) else emptyList()

@OptIn(ExperimentalCoroutinesApi::class)
class PostDetailViewModel(
    private val postId: String,
    private val communityRepository: CommunityRepository,
    private val destinationRepository: DestinationRepository,
    private val preferencesRepository: PreferencesRepository,
    private val guestAuthorName: String,
    private val guestAuthorRole: String,
    private val trackRepository: TrackRepository? = null,
    private val loadDestinationTrails: suspend (String) -> LoadedDestinationTrails? = { null },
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
            /** Trazo GPX o referencia de mapa asociada al post. */
            val routeSummary: PostRouteSummary = PostRouteSummary.NoGpx(),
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

    private data class RouteLookupKey(
        val destinationId: String,
        val destinationName: String,
        val linkedTrackId: String?,
        val parking: GeoPoint,
        val attraction: GeoPoint,
        val walkDistanceMeters: Int,
        val destinationElevationGainMeters: Int,
    )

    private val postFlow: Flow<CommunityPost?> = communityRepository.observePost(postId)

    private val routeSummaryFlow: Flow<PostRouteSummary> = postFlow
        .map { post ->
            post?.let {
                RouteLookupKey(
                    destinationId = it.destination.id,
                    destinationName = it.destination.name,
                    linkedTrackId = it.linkedTrackId,
                    parking = it.destination.parking,
                    attraction = it.destination.attraction,
                    walkDistanceMeters = it.walkDistanceMeters,
                    destinationElevationGainMeters = it.destination.elevationGainMeters,
                )
            }
        }
        .distinctUntilChanged()
        .flatMapLatest { key ->
            if (key == null) {
                flowOf(PostRouteSummary.NoGpx())
            } else {
                observeRouteSummary(key)
            }
        }

    val state: StateFlow<UiState> = preferencesRepository.preferences.flatMapLatest { preferences ->
        val authorName = preferences.userName.ifBlank { guestAuthorName }
        combine(
            postFlow,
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
                combine(
                    destinationRepository.observeReviews(post.destination.id),
                    routeSummaryFlow,
                ) { reviews, routeSummary ->
                    UiState.Content(
                        post = post,
                        comments = snapshot.comments,
                        guestMode = snapshot.guestMode,
                        myRating = reviews.firstOrNull { it.authorName == snapshot.authorName }?.rating,
                        routeSummary = routeSummary,
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private fun observeRouteSummary(key: RouteLookupKey): Flow<PostRouteSummary> {
        val curatedFlow = observeCuratedTrails(key.destinationId)
        val fallback = PostRouteSummary.NoGpx(
            referencePath = resolveDestinationFallbackPath(key.parking, key.attraction),
            distanceMeters = key.walkDistanceMeters,
            elevationGainMeters = key.destinationElevationGainMeters,
        )
        val linkedId = key.linkedTrackId
        val repo = trackRepository
        val rawFlow = if (!linkedId.isNullOrBlank() && repo != null) {
            combine(
                repo.observeTracks().map { tracks -> tracks.firstOrNull { it.id == linkedId } },
                repo.observeTrackPoints(linkedId),
                curatedFlow,
            ) { linkedTrack, linkedPoints, curated ->
                val resolvedPoints = if (linkedTrack != null) {
                    linkedPoints.ifEmpty { linkedTrack.points }
                } else {
                    emptyList()
                }
                if (linkedTrack != null && resolvedPoints.size >= MIN_TRACE_POINTS) {
                    PostRouteSummary.GpxTrack(
                        track = linkedTrack.copy(
                            points = resolvedPoints,
                            pointCount = resolvedPoints.size,
                        ),
                        path = resolvedPoints.map { it.point },
                        title = linkedTrack.destinationName?.takeIf { it.isNotBlank() }
                            ?: key.destinationName,
                        distanceMeters = linkedTrack.distanceMeters.takeIf { it > 0 }
                            ?: key.walkDistanceMeters,
                        elevationGainMeters = linkedTrack.elevationGainMeters.takeIf { it > 0 }
                            ?: key.destinationElevationGainMeters,
                        source = PostRouteSource.RECORDED_TRACK,
                        pois = curated.pois,
                        terrainTags = curated.terrainTags,
                    )
                } else {
                    resolveCuratedOrFallback(curated, fallback)
                }
            }
        } else {
            curatedFlow.map { curated -> resolveCuratedOrFallback(curated, fallback) }
        }
        return rawFlow.catch { emit(fallback) }
    }

    private fun observeCuratedTrails(destinationId: String): Flow<LoadedDestinationTrails> = flow {
        val catalog = LoadedDestinationTrails(
            tracks = CuratedTrailCatalog.tracksFor(destinationId),
            pois = CuratedTrailCatalog.poisFor(destinationId),
            terrainTags = CuratedTrailCatalog.terrainTagsFor(destinationId),
        )
        emit(catalog)
        val loaded = runCatching { loadDestinationTrails(destinationId) }.getOrNull()
        if (loaded != null && loaded.tracks.isNotEmpty()) {
            emit(
                LoadedDestinationTrails(
                    tracks = loaded.tracks,
                    pois = loaded.pois.ifEmpty { catalog.pois },
                    terrainTags = loaded.terrainTags.ifEmpty { catalog.terrainTags },
                ),
            )
        }
    }

    private fun resolveCuratedOrFallback(
        curated: LoadedDestinationTrails,
        fallback: PostRouteSummary.NoGpx,
    ): PostRouteSummary {
        val primary = curated.tracks.firstOrNull { it.points.size >= MIN_TRACE_POINTS }
            ?: return fallback
        val recorded = primary.toRecordedTrack()
        return PostRouteSummary.GpxTrack(
            track = recorded,
            path = primary.points.map { it.point },
            title = primary.name,
            distanceMeters = primary.distanceMeters,
            elevationGainMeters = primary.elevationGainMeters,
            source = PostRouteSource.CURATED_GPX,
            cubittMetrics = primary.cubittMetrics,
            pois = curated.pois,
            terrainTags = curated.terrainTags,
        )
    }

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
        private const val MIN_TRACE_POINTS = 2

        fun factory(container: AppContainer, postId: String) = viewModelFactory {
            initializer {
                PostDetailViewModel(
                    postId = postId,
                    communityRepository = container.communityRepository,
                    destinationRepository = container.destinationRepository,
                    preferencesRepository = container.preferencesRepository,
                    guestAuthorName = container.guestAuthorName,
                    guestAuthorRole = container.guestAuthorRole,
                    trackRepository = container.trackRepository,
                    loadDestinationTrails = { destinationId ->
                        container.gpxTrackLoader.loadForDestination(destinationId)
                    },
                )
            }
        }
    }
}
