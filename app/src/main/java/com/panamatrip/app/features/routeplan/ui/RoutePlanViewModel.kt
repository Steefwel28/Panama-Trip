package com.panamatrip.app.features.routeplan.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.core.ui.UiNotice
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.logistics.LogisticsEngine
import com.panamatrip.app.domain.logistics.LogisticsInput
import com.panamatrip.app.domain.logistics.RoutePicker
import com.panamatrip.app.domain.logistics.SavedRoutePlan
import com.panamatrip.app.domain.logistics.ScheduleTimeMode
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.RoutePlanRepository
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RoutePlanViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val destinationRepository: DestinationRepository,
    private val preferencesRepository: PreferencesRepository,
    private val routePlanRepository: RoutePlanRepository,
    private val locationSource: suspend () -> GeoPoint? = { null },
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    /**
     * Destino solicitado vía argumento de navegación. Mutable para que
     * `clearRoute()` pueda volver al buscador de destinos aunque se haya
     * llegado desde "Planificar ruta".
     */
    private val requestedDestinationId = MutableStateFlow(
        savedStateHandle.get<String>(ARG_DESTINATION_ID)?.takeIf { it.isNotBlank() },
    )
    private val retryTrigger = MutableStateFlow(0)
    private val fuelOverride = MutableStateFlow<FuelType?>(null)
    private val surchargeOverride = MutableStateFlow<Boolean?>(null)
    private val scheduleMode = MutableStateFlow(ScheduleTimeMode.DEPARTURE)
    private val selectedMinuteOfDay = MutableStateFlow(DEFAULT_SCHEDULE_MINUTE)
    private val originMode = MutableStateFlow(OriginMode.CURRENT_LOCATION)
    private val gpsLocation = MutableStateFlow<GeoPoint?>(null)
    private val locatingOrigin = MutableStateFlow(false)
    private val pickerQuery = MutableStateFlow("")
    private val pickerRadiusKm = MutableStateFlow<Int?>(RoutePicker.DEFAULT_RADIUS_KM)
    private var locationJob: Job? = null
    private var locationRequest = 0
    private var lastDestinationId: String? = null

    private val noticeChannel = MutableSharedFlow<UiNotice>(
        extraBufferCapacity = NOTICE_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val notices: SharedFlow<UiNotice> = noticeChannel.asSharedFlow()

    val state: StateFlow<RoutePlanUiState> = retryTrigger.flatMapLatest {
        combine(
            destinationRepository.observeDestinations(),
            preferencesRepository.preferences,
            requestedDestinationId,
        ) { destinations, preferences, requestedId ->
            val destinationId = requestedId ?: preferences.activeRouteDestinationId
            destinations.firstOrNull { it.id == destinationId } to preferences
        }.flatMapLatest { (destination, preferences) ->
            if (destination == null) {
                pickerFlow(preferences)
            } else {
                planFlow(destination, preferences)
            }
        }.catch { emit(RoutePlanUiState.Error(UiError.DATABASE)) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = RoutePlanUiState.Loading,
    )

    init {
        requestedDestinationId.value?.let(::persistRoute)
        // Al entrar al picker sin destino, «Mi ubicación» se consulta sola y en
        // silencio: mientras llega el fix la lista usa el origen guardado y el
        // re-orden al llegar es silencioso (pickerFlow ya lo hace). Sin permiso
        // GPS simplemente queda el origen guardado, sin avisos molestos.
        viewModelScope.launch {
            state.filterIsInstance<RoutePlanUiState.PickDestination>().first()
            if (originMode.value == OriginMode.CURRENT_LOCATION && gpsLocation.value == null) {
                refreshLocation(silent = true)
            }
        }
        viewModelScope.launch {
            combine(
                destinationRepository.observeDestinations(),
                preferencesRepository.preferences,
                requestedDestinationId,
            ) { _, preferences, requestedId ->
                requestedId ?: preferences.activeRouteDestinationId
            }
                .distinctUntilChanged()
                .collect { destinationId ->
                    if (lastDestinationId != null && lastDestinationId != destinationId) {
                        resetTransientSelection()
                    }
                    lastDestinationId = destinationId
                }
        }
    }

    /**
     * «Mi ubicación» siempre consulta coordenadas frescas: no reutiliza la
     * caché de una selección anterior. Al volver a origen personalizado se
     * cancela la consulta pendiente y se descarta cualquier respuesta tardía.
     */
    fun selectOrigin(mode: OriginMode) {
        if (mode == OriginMode.CUSTOM) {
            cancelLocationRequest()
            originMode.value = OriginMode.CUSTOM
            return
        }
        originMode.value = OriginMode.CURRENT_LOCATION
        refreshLocation()
    }

    /** `silent` (arranque del picker) no emite el aviso de permiso denegado. */
    fun refreshLocation(silent: Boolean = false) {
        val request = ++locationRequest
        locationJob?.cancel()
        locatingOrigin.value = true
        locationJob = viewModelScope.launch {
            val point = runCatching { locationSource() }.getOrNull()
            // Respuesta tardía: cambió el destino, el usuario volvió a origen
            // personalizado o ya hay una consulta más nueva en curso.
            if (request != locationRequest || originMode.value != OriginMode.CURRENT_LOCATION) {
                return@launch
            }
            if (point == null) {
                originMode.value = OriginMode.CUSTOM
                locatingOrigin.value = false
                if (!silent) noticeChannel.tryEmit(UiNotice.LOCATION_DENIED)
            } else {
                gpsLocation.value = point
                locatingOrigin.value = false
            }
        }
    }

    fun onLocationDenied() {
        cancelLocationRequest()
        originMode.value = OriginMode.CUSTOM
        noticeChannel.tryEmit(UiNotice.LOCATION_DENIED)
    }

    private fun cancelLocationRequest() {
        locationRequest++
        locationJob?.cancel()
        locationJob = null
        locatingOrigin.value = false
    }

    private fun resetTransientSelection() {
        fuelOverride.value = null
        surchargeOverride.value = null
        scheduleMode.value = ScheduleTimeMode.DEPARTURE
        selectedMinuteOfDay.value = DEFAULT_SCHEDULE_MINUTE
        cancelLocationRequest()
        originMode.value = OriginMode.CUSTOM
        gpsLocation.value = null
    }

    fun selectFuel(fuelType: FuelType) {
        fuelOverride.value = fuelType
    }

    fun setSurcharge(enabled: Boolean) {
        surchargeOverride.value = enabled
    }

    fun selectScheduleMode(mode: ScheduleTimeMode) {
        scheduleMode.value = mode
    }

    fun selectScheduleTime(hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        selectedMinuteOfDay.value = safeHour * 60 + safeMinute
    }

    /** Buscador del picker: texto libre por nombre o provincia. */
    fun updatePickerQuery(query: String) {
        pickerQuery.value = query
    }

    /**
     * Radio de recomendación en kilómetros (5–150). `null` = «Sin límite»:
     * la lista muestra todos los destinos ordenados por cercanía.
     */
    fun updatePickerRadius(radiusKm: Int?) {
        pickerRadiusKm.value = radiusKm?.coerceIn(RoutePicker.MIN_RADIUS_KM, RoutePicker.MAX_RADIUS_KM)
    }

    /** Elige el destino del picker: persiste y dispara el cálculo logístico. */
    fun selectPick(destinationId: String) {
        requestedDestinationId.value = null
        savedStateHandle[ARG_DESTINATION_ID] = null
        persistRoute(destinationId)
    }

    fun saveCurrentPlan() {
        val content = state.value as? RoutePlanUiState.Content ?: return
        val now = clock()
        viewModelScope.launch {
            runCatching { routePlanRepository.save(content.toSavedPlan(now)) }
                .onSuccess { noticeChannel.tryEmit(UiNotice.PLAN_SAVED) }
                .onFailure { noticeChannel.tryEmit(UiNotice.ACTION_FAILED) }
        }
    }

    fun persistRoute(destinationId: String) {
        viewModelScope.launch {
            runCatching { preferencesRepository.setActiveRoute(destinationId) }
        }
    }

    fun clearRoute() {
        requestedDestinationId.value = null
        savedStateHandle[ARG_DESTINATION_ID] = null
        viewModelScope.launch {
            runCatching { preferencesRepository.setActiveRoute(null) }
        }
    }

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    /**
     * Picker sin destino activo: lista por distancia real desde el origen
     * (guardado al instante, GPS al llegar el fix — re-orden silencioso).
     * La coincidencia de búsqueda gana al radio, marcada «fuera del radio».
     */
    private fun pickerFlow(preferences: UserPreferences): Flow<RoutePlanUiState> =
        combine(
            destinationRepository.observeDestinations(),
            pickerQuery,
            pickerRadiusKm,
            combine(originMode, gpsLocation, locatingOrigin) { mode, gps, locating ->
                Triple(mode, gps, locating)
            },
        ) { destinations, query, radiusKm, (mode, gps, locating) ->
            val origin = if (mode == OriginMode.CURRENT_LOCATION) {
                gps ?: preferences.origin
            } else {
                preferences.origin
            }
            RoutePlanUiState.PickDestination(
                origin = origin,
                originMode = mode,
                isLocatingOrigin = locating,
                query = query,
                radiusKm = radiusKm,
                picks = RoutePicker.select(
                    destinations = destinations,
                    origin = origin,
                    query = query,
                    radiusKm = radiusKm,
                ),
            )
        }

    private fun planFlow(
        destination: Destination,
        preferences: UserPreferences,
    ): Flow<RoutePlanUiState> {
        val vehicle = preferences.preferredVehicle ?: destination.recommendedVehicle
        val defaultFuel = preferences.preferredFuelType ?: DEFAULT_FUEL
        val suggestedSurcharge = LogisticsEngine.suggestsMountainSurcharge(destination)
        val scheduleSelection = combine(scheduleMode, selectedMinuteOfDay) { mode, minute ->
            mode to minute
        }
        val selection = combine(
            combine(fuelOverride, surchargeOverride, scheduleSelection) { fuel, surcharge, schedule ->
                Triple(fuel, surcharge, schedule)
            },
            combine(originMode, gpsLocation, locatingOrigin) { mode, gps, locating ->
                Triple(mode, gps, locating)
            },
        ) { (fuel, surcharge, schedule), (mode, gps, locating) ->
            PlanSelection(
                fuel = fuel,
                surcharge = surcharge,
                scheduleMode = schedule.first,
                selectedMinuteOfDay = schedule.second,
                originMode = mode,
                gps = gps,
                locating = locating,
            )
        }

        return combine(
            routePlanRepository.observeSavedPlans(destination.id, SAVED_PLANS_LIMIT),
            selection,
        ) { savedPlans, current ->
            val fuel = current.fuel ?: defaultFuel
            val surcharge = current.surcharge ?: suggestedSurcharge
            val origin = if (current.originMode == OriginMode.CURRENT_LOCATION) {
                current.gps ?: preferences.origin
            } else {
                preferences.origin
            }
            val plan = LogisticsEngine.plan(
                LogisticsInput(
                    origin = origin,
                    destination = destination,
                    vehicle = vehicle,
                    fuelType = fuel,
                    mountainSurcharge = surcharge,
                    departureMinuteOfDay = current.selectedMinuteOfDay,
                    month = currentMonth(),
                    targetArrivalMinuteOfDay = current.selectedMinuteOfDay
                        .takeIf { current.scheduleMode == ScheduleTimeMode.ARRIVAL },
                ),
            )
            RoutePlanUiState.Content(
                destination = destination,
                origin = origin,
                originMode = current.originMode,
                isLocatingOrigin = current.locating,
                vehicle = vehicle,
                fuelType = fuel,
                surchargeEnabled = surcharge,
                scheduleMode = current.scheduleMode,
                selectedMinuteOfDay = current.selectedMinuteOfDay,
                cashAlertsEnabled = preferences.cashAlertsEnabled,
                preferredCurrency = preferences.preferredCurrency,
                plan = plan,
                savedPlans = savedPlans.map { it.toUi() },
            )
        }
    }

    private fun currentMonth(): Int =
        Instant.ofEpochMilli(clock()).atZone(ZoneId.systemDefault()).monthValue

    private fun RoutePlanUiState.Content.toSavedPlan(now: Long): SavedRoutePlan = SavedRoutePlan(
        id = "plan-${destination.id}-$now",
        destinationId = destination.id,
        destinationName = destination.name,
        fuelType = fuelType,
        vehicle = vehicle,
        mountainSurcharge = surchargeEnabled,
        departureMinuteOfDay = plan.departureMinuteOfDay,
        distanceMeters = plan.oneWayDistanceMeters,
        driveMinutes = plan.driveMinutes,
        roundTripKilometers = plan.fuel.roundTripKilometers,
        fuelLiters = plan.fuel.effectiveLiters,
        fuelCostCents = plan.fuel.costCents,
        tollCostCents = plan.tollRoundTripCents,
        cashOnlyCents = plan.cashOnlyRoundTripCents,
        totalCents = plan.totalRoundTripCents,
        createdAtEpochMillis = now,
    )

    private fun SavedRoutePlan.toUi(): SavedPlanUi = SavedPlanUi(
        id = id,
        fuelType = fuelType,
        mountainSurcharge = mountainSurcharge,
        departureMinuteOfDay = departureMinuteOfDay,
        totalCents = totalCents,
        cashOnlyCents = cashOnlyCents,
        createdAtEpochMillis = createdAtEpochMillis,
    )

    private data class PlanSelection(
        val fuel: FuelType?,
        val surcharge: Boolean?,
        val scheduleMode: ScheduleTimeMode,
        val selectedMinuteOfDay: Int,
        val originMode: OriginMode,
        val gps: GeoPoint?,
        val locating: Boolean,
    )

    companion object {
        const val ARG_DESTINATION_ID = "destinationId"
        private const val STOP_TIMEOUT_MILLIS = 5_000L
        private const val NOTICE_BUFFER = 4
        private const val SAVED_PLANS_LIMIT = 3
        private val DEFAULT_FUEL = FuelType.GASOLINE_95

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RoutePlanViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    destinationRepository = container.destinationRepository,
                    preferencesRepository = container.preferencesRepository,
                    routePlanRepository = container.routePlanRepository,
                    locationSource = { container.locationProvider.lastKnownLocation() },
                )
            }
        }
    }
}
