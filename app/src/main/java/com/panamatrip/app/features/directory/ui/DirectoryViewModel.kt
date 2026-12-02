package com.panamatrip.app.features.directory.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.ranking.DirectoryFilter
import com.panamatrip.app.domain.ranking.DirectoryFilters
import com.panamatrip.app.domain.ranking.DestinationWithDistance
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Entrada del directorio completo: destino + métricas de ruta reales. */
data class DirectoryEntryUi(
    val destination: Destination,
    val distanceMeters: Int,
    val driveMinutes: Int,
)

sealed interface DirectoryUiState {

    data object Loading : DirectoryUiState

    data class Content(
        val entries: List<DirectoryEntryUi>,
        val filters: DirectoryFilters,
    ) : DirectoryUiState

    data object Empty : DirectoryUiState

    data class Error(val error: UiError) : DirectoryUiState
}

/**
 * Directorio completo de destinos (antes pestaña de Inicio). Filtros solo de
 * sesión y distancias reales (Haversine) desde la última ubicación conocida;
 * sin fix GPS cae al origen guardado sin bloquear la pantalla.
 */
class DirectoryViewModel(
    private val destinationRepository: DestinationRepository,
    private val preferencesRepository: PreferencesRepository,
    private val locationSource: suspend () -> GeoPoint? = { null },
) : ViewModel() {

    private val filters = MutableStateFlow(DirectoryFilters())
    private val retryTrigger = MutableStateFlow(0)
    private val userLocation = MutableStateFlow<GeoPoint?>(null)

    val state: StateFlow<DirectoryUiState> = combine(
        retryTrigger,
        destinationRepository.observeDestinations(),
        preferencesRepository.preferences,
        filters,
    ) { _, destinations, preferences, activeFilters ->
        Triple(destinations, preferences, activeFilters)
    }.combine(userLocation) { bundle, location ->
        val destinations = bundle.first
        val preferences = bundle.second
        val activeFilters = bundle.third
        val origin = location ?: preferences.origin
        val entries = DirectoryFilter.apply(
            destinations.map { destination ->
                DestinationWithDistance(
                    destination = destination,
                    distanceMeters = GeoCalculator.distanceMeters(origin, destination.parking),
                )
            },
            activeFilters,
        ).map { hit ->
            DirectoryEntryUi(
                destination = hit.destination,
                distanceMeters = hit.distanceMeters,
                driveMinutes = GeoCalculator.estimatedDriveMinutes(hit.distanceMeters),
            )
        }
        if (destinations.isEmpty()) DirectoryUiState.Empty
        else DirectoryUiState.Content(entries, activeFilters)
    }.catch { emit(DirectoryUiState.Error(UiError.DATABASE)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DirectoryUiState.Loading,
        )

    init {
        refreshUserLocation()
    }

    /** Consulta silenciosa: sin permiso cae al origen guardado, sin avisos. */
    fun refreshUserLocation() {
        viewModelScope.launch {
            userLocation.value = runCatching { locationSource() }.getOrNull()
        }
    }

    /** El filtro de vehículo es de sesión: no pisa la preferencia persistida. */
    fun toggleVehicleFilter(vehicle: VehicleType) {
        filters.update { it.toggleVehicle(vehicle) }
    }

    fun toggleEcosystemFilter(ecosystem: Ecosystem) {
        filters.update { it.toggleEcosystem(ecosystem) }
    }

    fun toggleDistanceFilter(limitMeters: Int) {
        filters.update { it.toggleDistance(limitMeters) }
    }

    fun clearFilters() {
        filters.value = DirectoryFilters()
    }

    fun retry() {
        retryTrigger.update { it + 1 }
        refreshUserLocation()
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                DirectoryViewModel(
                    destinationRepository = container.destinationRepository,
                    preferencesRepository = container.preferencesRepository,
                    locationSource = { container.locationProvider.lastKnownLocation() },
                )
            }
        }
    }
}
