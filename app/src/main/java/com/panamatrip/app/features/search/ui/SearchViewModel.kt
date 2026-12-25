package com.panamatrip.app.features.search.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.search.AuthorHit
import com.panamatrip.app.domain.search.SearchFilter
import com.panamatrip.app.domain.search.SearchMatcher
import com.panamatrip.app.domain.search.SearchResults
import com.panamatrip.app.domain.social.SocialFeedFilter
import com.panamatrip.app.domain.track.CuratedTrailCatalog
import com.panamatrip.app.features.explore.ui.resolveDestinationFallbackPath
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Publicación enriquecida con distancia y polilínea para reutilizar `RouteTraceCard`. */
data class SearchPostCardUi(
    val post: CommunityPost,
    val distanceMeters: Int,
    val trackPath: List<GeoPoint>,
    val isAuthorFollowed: Boolean,
)

sealed interface SearchUiState {

    /**
     * Lupa en reposo: sugerencias y descubrimiento de personas y publicaciones
     * que el usuario aún NO sigue (respetando exclusiones/bloqueos).
     */
    data class Discover(
        val suggestedAuthors: List<AuthorHit>,
        val posts: List<SearchPostCardUi>,
    ) : SearchUiState

    /** Consulta en curso mientras carga el índice local. */
    data object Loading : SearchUiState

    data class Results(
        val query: String,
        val filter: SearchFilter,
        val results: SearchResults,
        val postItems: List<SearchPostCardUi>,
        val followedAuthorKeys: Set<String>,
    ) : SearchUiState

    data class NoMatches(
        val query: String,
        val filter: SearchFilter,
    ) : SearchUiState

    data object Error : SearchUiState
}

/**
 * Pestaña Lupa:
 * - En reposo muestra descubrimiento de personas y rutas de cuentas que el
 *   usuario aún NO sigue, respetando exclusiones/bloqueos.
 * - Al buscar, soporta filtros por Todo, Lugares, Personas y Hashtags con
 *   normalización sin tildes, reutilizando `RouteTraceCard` y `post/{postId}`.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(
    destinationRepository: DestinationRepository,
    communityRepository: CommunityRepository,
    private val preferencesRepository: PreferencesRepository,
    private val guestAuthorName: String = "",
    locationSource: suspend () -> GeoPoint? = { null },
    queryDebounceMillis: Long = QUERY_DEBOUNCE_MILLIS,
) : ViewModel() {

    private val _query = MutableStateFlow("")

    /** Texto inmediato del buscador: nunca se pierde durante el debounce ni en NoMatches. */
    val query: StateFlow<String> = _query.asStateFlow()

    private val _filter = MutableStateFlow(SearchFilter.ALL)
    val filter: StateFlow<SearchFilter> = _filter.asStateFlow()

    private val userLocation = MutableStateFlow<GeoPoint?>(null)
    private val retryTick = MutableStateFlow(0)

    val state: StateFlow<SearchUiState> = combine(
        _query.debounce(queryDebounceMillis),
        _filter,
        retryTick,
    ) { text, activeFilter, _ -> text to activeFilter }
        .flatMapLatest { (text, activeFilter) ->
            combine(
                destinationRepository.observeDestinations(),
                communityRepository.observePosts(),
                preferencesRepository.preferences,
                userLocation,
            ) { destinations, posts, preferences, location ->
                val origin = location ?: preferences.origin
                val followedKeys = preferences.followedAuthors
                    .map(SocialFeedFilter::normalizeAuthorKey)
                    .filter { it.isNotEmpty() }
                    .toSet()

                if (text.isBlank()) {
                    val discoverAuthors = SocialFeedFilter.discoverAuthors(
                        posts = posts,
                        currentUserName = preferences.userName,
                        currentUserHandle = preferences.userHandle,
                        followedAuthors = preferences.followedAuthors,
                        blockedAuthors = preferences.blockedAuthors,
                        guestAuthorName = guestAuthorName,
                    )
                    val discoverPosts = SocialFeedFilter.discoverPosts(
                        posts = posts,
                        currentUserName = preferences.userName,
                        currentUserHandle = preferences.userHandle,
                        followedAuthors = preferences.followedAuthors,
                        blockedAuthors = preferences.blockedAuthors,
                        guestAuthorName = guestAuthorName,
                    ).map { post ->
                        toPostCardUi(post, origin, isAuthorFollowed = false)
                    }
                    SearchUiState.Discover(
                        suggestedAuthors = discoverAuthors,
                        posts = discoverPosts,
                    )
                } else {
                    val results = SearchMatcher.search(
                        query = text,
                        destinations = destinations,
                        posts = posts,
                        origin = origin,
                        filter = activeFilter,
                        blockedAuthors = preferences.blockedAuthors,
                    )
                    if (results.isEmpty) {
                        SearchUiState.NoMatches(query = text, filter = activeFilter)
                    } else {
                        val enrichedPosts = results.posts.map { hit ->
                            val isFollowed = SocialFeedFilter.normalizeAuthorKey(hit.post.authorName) in followedKeys
                            toPostCardUi(hit.post, origin, isAuthorFollowed = isFollowed)
                        }
                        SearchUiState.Results(
                            query = text,
                            filter = activeFilter,
                            results = results,
                            postItems = enrichedPosts,
                            followedAuthorKeys = followedKeys,
                        )
                    }
                }
            }.onStart {
                emit(SearchUiState.Loading)
            }.catch {
                emit(SearchUiState.Error)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SearchUiState.Loading,
        )

    init {
        viewModelScope.launch { userLocation.value = runCatching { locationSource() }.getOrNull() }
    }

    fun updateQuery(text: String) {
        _query.value = text
    }

    fun selectFilter(filter: SearchFilter) {
        _filter.value = filter
    }

    fun selectHashtag(tag: String) {
        _filter.value = SearchFilter.HASHTAGS
        _query.value = tag
    }

    fun toggleFollowAuthor(authorName: String) {
        viewModelScope.launch {
            runCatching { preferencesRepository.toggleFollowAuthor(authorName) }
        }
    }

    fun blockAuthor(authorName: String) {
        viewModelScope.launch {
            runCatching { preferencesRepository.blockAuthor(authorName) }
        }
    }

    fun retry() {
        retryTick.value++
    }

    private fun toPostCardUi(
        post: CommunityPost,
        origin: GeoPoint,
        isAuthorFollowed: Boolean,
    ): SearchPostCardUi {
        val curatedPoints = CuratedTrailCatalog.tracksFor(post.destination.id)
            .firstOrNull()
            ?.points
            ?.map { it.point }
        return SearchPostCardUi(
            post = post,
            distanceMeters = GeoCalculator.distanceMeters(origin, post.destination.parking),
            trackPath = curatedPoints ?: resolveDestinationFallbackPath(post.destination),
            isAuthorFollowed = isAuthorFollowed,
        )
    }

    companion object {
        private const val QUERY_DEBOUNCE_MILLIS = 150L
        private const val STOP_TIMEOUT_MILLIS = 5_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SearchViewModel(
                    destinationRepository = container.destinationRepository,
                    communityRepository = container.communityRepository,
                    preferencesRepository = container.preferencesRepository,
                    guestAuthorName = container.guestAuthorName,
                    locationSource = { container.locationProvider.lastKnownLocation() },
                )
            }
        }
    }
}
