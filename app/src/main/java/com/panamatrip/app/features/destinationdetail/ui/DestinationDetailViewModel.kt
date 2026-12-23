package com.panamatrip.app.features.destinationdetail.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.Carrier
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.DestinationReview
import com.panamatrip.app.domain.model.LocalGuide
import com.panamatrip.app.domain.model.SignalLevel
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.GuideRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.ReferenceRoute
import com.panamatrip.app.domain.repository.ReferenceRouteRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.maplibre.android.geometry.LatLng

/** Cobertura del botón «Reportar estado en sitio»: exige estar a ≤ 2 km. */
data class SiteReportStatus(
    val checking: Boolean = true,
    val distanceMeters: Int? = null,
    val canReport: Boolean = false,
)

sealed interface DestinationDetailUiState {

    data object Loading : DestinationDetailUiState

    data class Content(
        val destination: Destination,
        val reviews: List<DestinationReview>,
        val site: SiteReportStatus = SiteReportStatus(),
        /** Guías locales de este destino; vacía oculta la sección completa. */
        val guides: List<LocalGuide> = emptyList(),
    ) : DestinationDetailUiState

    data object Empty : DestinationDetailUiState

    data class Error(val error: UiError) : DestinationDetailUiState
}

/**
 * Modo de dibujo de ruta de referencia sobre el mapa del destino. La
 * distancia acumulada se recalcula con el haversine del dominio en cada
 * punto añadido; nunca se duplica la fórmula en la UI.
 */
sealed interface ReferenceDrawState {

    data object Idle : ReferenceDrawState

    data class Drawing(
        val points: List<GeoPoint>,
        val distanceMeters: Int,
    ) : ReferenceDrawState
}

@OptIn(ExperimentalCoroutinesApi::class)
class DestinationDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val destinationRepository: DestinationRepository,
    private val preferencesRepository: PreferencesRepository,
    private val communityRepository: CommunityRepository,
    private val guideRepository: GuideRepository,
    private val referenceRouteRepository: ReferenceRouteRepository,
    /** Última ubicación válida del dispositivo; nula sin permiso o sin señal GPS. */
    private val locationSource: suspend () -> GeoPoint?,
    /** Nombre con el que firma el autor local (usuario o invitado). */
    private val authorName: suspend () -> String,
) : ViewModel() {

    private val destinationId: String = savedStateHandle.get<String>(ARG_DESTINATION_ID).orEmpty()
    private val retryTrigger = MutableStateFlow(0)
    private val siteStatus = MutableStateFlow(SiteReportStatus())
    private val pendingDraw = MutableStateFlow<ReferenceDrawState>(ReferenceDrawState.Idle)
    private val pendingRouteSaveResult = MutableStateFlow<Boolean?>(null)

    /** Puntos trazados a mano sobre el mapa; solo se dibuja en modo edición. */
    val drawState: StateFlow<ReferenceDrawState> = pendingDraw

    /** Última resultado de guardar la ruta dibujada; null mientras no hay evento. */
    val routeSaveResult: StateFlow<Boolean?> = pendingRouteSaveResult

    /** Rutas de referencia (dibujadas o verificadas) del destino para el mapa. */
    val referenceRoutes: StateFlow<List<ReferenceRoute>> = referenceRouteRepository
        .observeRoutes(destinationId)
        .catch { emit(emptyList()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList(),
        )

    val state: StateFlow<DestinationDetailUiState> = retryTrigger.flatMapLatest {
        if (destinationId.isBlank()) {
            flowOf(DestinationDetailUiState.Empty)
        } else {
            combine(
                destinationRepository.observeDestination(destinationId),
                destinationRepository.observeReviews(destinationId),
                guideRepository.observeGuidesFor(destinationId),
                siteStatus,
            ) { destination, reviews, guides, site ->
                if (destination == null) {
                    DestinationDetailUiState.Empty
                } else {
                    DestinationDetailUiState.Content(
                        destination = destination,
                        reviews = reviews,
                        guides = guides,
                        site = site,
                    )
                }
            }.catch { emit(DestinationDetailUiState.Error(UiError.DATABASE)) }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DestinationDetailUiState.Loading,
    )

    init {
        viewModelScope.launch {
            runCatching {
                val destination = destinationRepository.observeDestination(destinationId)
                    .filterNotNull()
                    .first()
                preferencesRepository.recordView(destination)
            }
        }
    }

    fun rememberRoute(destination: Destination) {
        viewModelScope.launch {
            runCatching { preferencesRepository.setActiveRoute(destination.id) }
        }
    }

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    /** Entra al modo de dibujo: cada tap sobre el mapa añade un punto. */
    fun startDrawing() {
        pendingDraw.value = ReferenceDrawState.Drawing(points = emptyList(), distanceMeters = 0)
    }

    /** Añade un punto al trazo y acumula la distancia con el haversine del dominio. */
    fun addDrawPoint(latitude: Double, longitude: Double) {
        val current = pendingDraw.value as? ReferenceDrawState.Drawing ?: return
        val point = GeoPoint(latitude, longitude)
        val addedMeters = current.points.lastOrNull()
            ?.let { last -> GeoCalculator.distanceMeters(last, point) }
            ?: 0
        pendingDraw.value = ReferenceDrawState.Drawing(
            points = current.points + point,
            distanceMeters = current.distanceMeters + addedMeters,
        )
    }

    /** Deshace el último punto del trazo en curso. */
    fun undoLastDrawPoint() {
        val current = pendingDraw.value as? ReferenceDrawState.Drawing ?: return
        if (current.points.isEmpty()) return
        val remaining = current.points.dropLast(1)
        val distance = remaining.zipWithNext().sumOf { (from, to) ->
            GeoCalculator.distanceMeters(from, to)
        }
        pendingDraw.value = ReferenceDrawState.Drawing(remaining, distance)
    }

    fun cancelDrawing() {
        pendingDraw.value = ReferenceDrawState.Idle
    }

    /**
     * Guarda la ruta dibujada como referencia del destino. El nombre llega
     * localizado desde la UI para no quemar textos en el ViewModel.
     */
    fun saveReferenceRoute(points: List<LatLng>, name: String) {
        if (pendingDraw.value !is ReferenceDrawState.Drawing) return
        if (points.size < MINIMUM_ROUTE_POINTS) return
        viewModelScope.launch {
            val saved = runCatching {
                referenceRouteRepository.save(
                    name = name,
                    destinationId = destinationId,
                    points = points.map { point -> point.latitude to point.longitude },
                )
            }.isSuccess
            pendingRouteSaveResult.value = saved
            if (saved) pendingDraw.value = ReferenceDrawState.Idle
        }
    }

    /** La Route consume el resultado del guardado tras mostrarlo por snackbar. */
    fun consumeRouteSaveResult() {
        pendingRouteSaveResult.value = null
    }

    /** Evalúa una sola vez si el usuario está en el sitio (≤ 2 km del estacionamiento). */
    fun checkSiteStatus() {
        if (!siteStatus.value.checking) return
        viewModelScope.launch {
            val status = runCatching {
                val destination = destinationRepository.observeDestination(destinationId)
                    .filterNotNull()
                    .first()
                val here = locationSource()
                if (here == null) {
                    SiteReportStatus(checking = false, distanceMeters = null, canReport = false)
                } else {
                    val distance = GeoCalculator.distanceMeters(here, destination.parking)
                    SiteReportStatus(
                        checking = false,
                        distanceMeters = distance,
                        canReport = distance <= SITE_REPORT_RADIUS_METERS,
                    )
                }
            }.getOrElse { SiteReportStatus(checking = false, distanceMeters = null, canReport = false) }
            siteStatus.value = status
        }
    }

    /**
     * Reporta el estado del acceso (con qué vehículo se pasó o vía cerrada) y,
     * de forma independiente, la cobertura de +Móvil y Tigo. Vigencia de 48 h.
     */
    fun submitSiteReport(
        vehiclePassed: VehicleType?,
        comment: String?,
        movilLevel: SignalLevel?,
        tigoLevel: SignalLevel?,
    ) {
        if (!siteStatus.value.canReport) return
        viewModelScope.launch {
            runCatching {
                val author = authorName()
                communityRepository.submitAccessReport(
                    destinationId = destinationId,
                    vehiclePassed = vehiclePassed,
                    comment = comment,
                    authorName = author,
                )
                movilLevel?.let { level ->
                    communityRepository.submitSignalReport(destinationId, Carrier.MOVIL, level, author)
                }
                tigoLevel?.let { level ->
                    communityRepository.submitSignalReport(destinationId, Carrier.TIGO, level, author)
                }
            }
        }
    }

    companion object {
        const val ARG_DESTINATION_ID = "destinationId"

        /** Margen para deriva GPS en montaña y estacionamientos rurales. */
        const val SITE_REPORT_RADIUS_METERS = 2_000

        /** Mínimo de puntos para que un trazo merezca guardarse como ruta. */
        const val MINIMUM_ROUTE_POINTS = 2
        private const val STOP_TIMEOUT_MILLIS = 5_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                DestinationDetailViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    destinationRepository = container.destinationRepository,
                    preferencesRepository = container.preferencesRepository,
                    communityRepository = container.communityRepository,
                    guideRepository = container.guideRepository,
                    referenceRouteRepository = container.referenceRouteRepository,
                    locationSource = { container.locationProvider.lastKnownLocation() },
                    authorName = {
                        val preferences = container.preferencesRepository.preferences.first()
                        preferences.userName.ifBlank { container.guestAuthorName }
                    },
                )
            }
        }
    }
}
