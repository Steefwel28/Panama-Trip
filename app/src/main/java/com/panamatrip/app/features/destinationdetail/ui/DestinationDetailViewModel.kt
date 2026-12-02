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

@OptIn(ExperimentalCoroutinesApi::class)
class DestinationDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val destinationRepository: DestinationRepository,
    private val preferencesRepository: PreferencesRepository,
    private val communityRepository: CommunityRepository,
    private val guideRepository: GuideRepository,
    /** Última ubicación válida del dispositivo; nula sin permiso o sin señal GPS. */
    private val locationSource: suspend () -> GeoPoint?,
    /** Nombre con el que firma el autor local (usuario o invitado). */
    private val authorName: suspend () -> String,
) : ViewModel() {

    private val destinationId: String = savedStateHandle.get<String>(ARG_DESTINATION_ID).orEmpty()
    private val retryTrigger = MutableStateFlow(0)
    private val siteStatus = MutableStateFlow(SiteReportStatus())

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
        private const val STOP_TIMEOUT_MILLIS = 5_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                DestinationDetailViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    destinationRepository = container.destinationRepository,
                    preferencesRepository = container.preferencesRepository,
                    communityRepository = container.communityRepository,
                    guideRepository = container.guideRepository,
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
