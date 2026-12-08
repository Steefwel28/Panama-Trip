package com.panamatrip.app.features.directory.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.geo.GeoBounds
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

/** Modo de la pantalla del directorio: lista con filtros o mapa con pines. */
enum class DirectoryViewMode { LIST, MAP }

/** Pin del mapa: destino + distancia real y si cae dentro del filtro activo. */
data class DirectoryMapPin(
    val destination: Destination,
    val distanceMeters: Int,
    val inArea: Boolean,
)

sealed interface DirectoryUiState {

    companion object {
        /** Radio inicial del mapa: cubre el área metropolitana y sus alrededores. */
        const val DEFAULT_RADIUS_KM = 25
    }

    data object Loading : DirectoryUiState

    data class Content(
        val entries: List<DirectoryEntryUi>,
        val filters: DirectoryFilters,
        val viewMode: DirectoryViewMode = DirectoryViewMode.LIST,
        /** Ordenados por cercanía real, cercanos primero. */
        val pins: List<DirectoryMapPin> = emptyList(),
        val origin: GeoPoint = UserPreferences.DEFAULT_ORIGIN,
        val radiusKm: Int = DEFAULT_RADIUS_KM,
        val zoneSearchActive: Boolean = false,
        val selectedPinId: String? = null,
    ) : DirectoryUiState

    data object Empty : DirectoryUiState

    data class Error(val error: UiError) : DirectoryUiState
}

/** Estado de sesión del mapa: capa de vista, radio y zona visible activa. */
private data class DirectoryMapConfig(
    val viewMode: DirectoryViewMode = DirectoryViewMode.LIST,
    val radiusKm: Int = DirectoryUiState.DEFAULT_RADIUS_KM,
    /** Cuando existe, la búsqueda por zona visible reemplaza al filtro de radio. */
    val zoneBounds: GeoBounds? = null,
    val selectedPinId: String? = null,
)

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
    private val mapConfig = MutableStateFlow(DirectoryMapConfig())

    val state: StateFlow<DirectoryUiState> = combine(
        retryTrigger,
        destinationRepository.observeDestinations(),
        preferencesRepository.preferences,
        filters,
    ) { _, destinations, preferences, activeFilters ->
        Triple(destinations, preferences, activeFilters)
    }.combine(mapConfig) { bundle, config ->
        bundle to config
    }.combine(userLocation) { pair, location ->
        val (bundle, config) = pair
        val destinations = bundle.first
        val preferences = bundle.second
        val activeFilters = bundle.third
        val origin = location ?: preferences.origin
        val filtered = DirectoryFilter.apply(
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
        val radiusMeters = config.radiusKm * METERS_PER_KILOMETER
        val pins = filtered.map { hit ->
            DirectoryMapPin(
                destination = hit.destination,
                distanceMeters = hit.distanceMeters,
                inArea = config.zoneBounds?.contains(hit.destination.parking)
                    ?: (hit.distanceMeters <= radiusMeters),
            )
        }
        if (destinations.isEmpty()) DirectoryUiState.Empty
        else DirectoryUiState.Content(
            entries = filtered,
            filters = activeFilters,
            viewMode = config.viewMode,
            pins = pins,
            origin = origin,
            radiusKm = config.radiusKm,
            zoneSearchActive = config.zoneBounds != null,
            selectedPinId = config.selectedPinId,
        )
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

    /** Cambia la vista del directorio entre lista y mapa. */
    fun selectViewMode(mode: DirectoryViewMode) {
        mapConfig.update { it.copy(viewMode = mode) }
    }

    /** Radio del círculo del mapa, en kilómetros. */
    fun setRadiusKm(kilometers: Int) {
        mapConfig.update { it.copy(radiusKm = kilometers.coerceAtLeast(1)) }
    }

    /** Selecciona (o deselecciona con la misma llamada) un pin del mapa. */
    fun selectPin(destinationId: String?) {
        mapConfig.update { config ->
            config.copy(
                selectedPinId = if (config.selectedPinId == destinationId) null else destinationId,
            )
        }
    }

    /**
     * La zona visible toma prioridad sobre el filtro de radio mientras esté
     * activa; desactivarla devuelve el control al radio.
     */
    fun enableZoneSearch(bounds: GeoBounds) {
        mapConfig.update { it.copy(zoneBounds = bounds) }
    }

    fun disableZoneSearch() {
        mapConfig.update { it.copy(zoneBounds = null) }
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
        private const val METERS_PER_KILOMETER = 1_000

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
