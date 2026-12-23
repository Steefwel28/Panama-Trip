package com.panamatrip.app.features.search.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.search.SearchMatcher
import com.panamatrip.app.domain.search.SearchResults
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SearchUiState {

    /** Sin consulta: pistas de qué se puede buscar. */
    data object Idle : SearchUiState

    data class Results(
        val query: String,
        val results: SearchResults,
    ) : SearchUiState

    data object NoMatches : SearchUiState
}

/**
 * Buscador global: destinos (por cercanía real), publicaciones (texto y
 * #hashtags) y personas de la comunidad. Consulta con debounce y origen
 * instantáneo (última ubicación conocida o el origen guardado).
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(
    destinationRepository: DestinationRepository,
    communityRepository: CommunityRepository,
    preferencesRepository: PreferencesRepository,
    locationSource: suspend () -> GeoPoint? = { null },
) : ViewModel() {

    private val _query = MutableStateFlow("")
    /** Texto inmediato del buscador: nunca se pierde durante el debounce ni en NoMatches. */
    val query: StateFlow<String> = _query.asStateFlow()
    private val userLocation = MutableStateFlow<GeoPoint?>(null)

    val state: StateFlow<SearchUiState> = _query
        .debounce(QUERY_DEBOUNCE_MILLIS)
        .flatMapLatest { text ->
            if (text.isBlank()) {
                flowOf(SearchUiState.Idle)
            } else {
                combine(
                    destinationRepository.observeDestinations(),
                    communityRepository.observePosts(),
                    preferencesRepository.preferences,
                ) { destinations, posts, preferences ->
                    Triple(destinations, posts, preferences)
                }.combine(userLocation) { (destinations, posts, preferences), location ->
                    val origin = location ?: preferences.origin
                    val results = SearchMatcher.search(
                        query = text,
                        destinations = destinations,
                        posts = posts,
                        origin = origin,
                    )
                    if (results.isEmpty) SearchUiState.NoMatches else SearchUiState.Results(text, results)
                }
            }
        }
        .catch { emit(SearchUiState.Idle) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SearchUiState.Idle,
        )

    init {
        // Silenciosa: sin permiso cae al origen guardado, sin avisos ni bloqueos.
        viewModelScope.launch { userLocation.value = runCatching { locationSource() }.getOrNull() }
    }

    fun updateQuery(text: String) {
        _query.value = text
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
                    locationSource = { container.locationProvider.lastKnownLocation() },
                )
            }
        }
    }
}
