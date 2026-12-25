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
import com.panamatrip.app.data.track.AssetGpxTrackLoader
import com.panamatrip.app.data.track.LoadedDestinationTrails
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.logistics.LogisticsEngine
import com.panamatrip.app.domain.logistics.LogisticsInput
import com.panamatrip.app.domain.logistics.PanamaPlaceCatalog
import com.panamatrip.app.domain.logistics.RoadRouteCacheKey
import com.panamatrip.app.domain.logistics.RoadRouteResult
import com.panamatrip.app.domain.logistics.RoadRoutingProvider
import com.panamatrip.app.domain.logistics.RoutePicker
import com.panamatrip.app.domain.logistics.RoutePlaceOption
import com.panamatrip.app.domain.logistics.SavedRoutePlan
import com.panamatrip.app.domain.logistics.ScheduleTimeMode
import com.panamatrip.app.domain.logistics.VehicleConsumptionMultipliers
import com.panamatrip.app.domain.logistics.VehicleParkingCriteria
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.CollectionRepository
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.RoutePlanRepository
import com.panamatrip.app.domain.track.CuratedTrailCatalog
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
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
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class RoutePlanViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val destinationRepository: DestinationRepository,
    private val preferencesRepository: PreferencesRepository,
    private val routePlanRepository: RoutePlanRepository,
    private val locationSource: suspend () -> GeoPoint? = { null },
    private val clock: () -> Long = System::currentTimeMillis,
    private val collectionRepository: CollectionRepository? = null,
    private val communityRepository: CommunityRepository? = null,
    private val gpxTrackLoader: AssetGpxTrackLoader? = null,
    private val roadRoutingProvider: RoadRoutingProvider? = null,
    private val roadRouteDebounceMillis: Long = DEFAULT_ROAD_ROUTE_DEBOUNCE_MILLIS,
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
    private val vehicleOverride = MutableStateFlow<VehicleType?>(null)
    private val fuelOverride = MutableStateFlow<FuelType?>(null)
    private val surchargeOverride = MutableStateFlow<Boolean?>(null)
    private val multiplierOverrides = MutableStateFlow<Map<VehicleType, Double>>(emptyMap())
    private val manualMapStyle = MutableStateFlow<RouteMapStyle?>(null)
    private val scheduleMode = MutableStateFlow(ScheduleTimeMode.DEPARTURE)
    private val selectedMinuteOfDay = MutableStateFlow(DEFAULT_SCHEDULE_MINUTE)
    private val activeLeg = MutableStateFlow(RouteLegTab.ROAD_TO_PARKING)
    private val originMode = MutableStateFlow(OriginMode.CURRENT_LOCATION)
    private val gpsLocation = MutableStateFlow<GeoPoint?>(null)
    private val customOriginPoint = MutableStateFlow<GeoPoint?>(null)
    private val customOriginLabel = MutableStateFlow<String?>(null)
    private val customParkingPoint = MutableStateFlow<GeoPoint?>(null)
    private val customParkingLabel = MutableStateFlow<String?>(null)
    private val locatingOrigin = MutableStateFlow(false)
    private val pickerQuery = MutableStateFlow("")
    private val pickerRadiusKm = MutableStateFlow<Int?>(RoutePicker.DEFAULT_RADIUS_KM)
    private val recentPlacesState = MutableStateFlow<List<RoutePlaceOption>>(emptyList())
    private val loadedTrailsByDestination = MutableStateFlow<Map<String, LoadedDestinationTrails>>(emptyMap())
    private var locationJob: Job? = null
    private var locationRequest = 0
    private var lastDestinationId: String? = null
    private var latestDestinations: List<Destination> = emptyList()

    private val noticeChannel = MutableSharedFlow<UiNotice>(
        extraBufferCapacity = NOTICE_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val notices: SharedFlow<UiNotice> = noticeChannel.asSharedFlow()

    private val favoritePlacesFlow: Flow<List<RoutePlaceOption>> =
        if (collectionRepository != null && communityRepository != null) {
            combine(
                collectionRepository.observeSavedPostIds(),
                communityRepository.observePosts(),
            ) { savedIds, posts ->
                posts
                    .asSequence()
                    .filter { it.id in savedIds }
                    .map { it.destination }
                    .distinctBy { it.id }
                    .map { dest ->
                        RoutePlaceOption(
                            id = "fav-${dest.id}",
                            name = dest.name,
                            subtitle = dest.province,
                            point = dest.parking,
                            destinationId = dest.id,
                            isFavorite = true,
                        )
                    }
                    .toList()
            }.catch { emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }

    val state: StateFlow<RoutePlanUiState> = retryTrigger.flatMapLatest {
        combine(
            destinationRepository.observeDestinations(),
            preferencesRepository.preferences,
            requestedDestinationId,
        ) { destinations, preferences, requestedId ->
            latestDestinations = destinations
            val destinationId = requestedId ?: preferences.activeRouteDestinationId
            Triple(destinations, destinations.firstOrNull { it.id == destinationId }, preferences)
        }.flatMapLatest { (destinations, destination, preferences) ->
            if (destination == null) {
                pickerFlow(destinations, preferences)
            } else {
                loadCuratedTrailsIfNeeded(destination.id)
                planFlow(destinations, destination, preferences)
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
        customOriginPoint.value = null
        customOriginLabel.value = null
        originMode.value = OriginMode.CURRENT_LOCATION
        refreshLocation()
    }

    /**
     * Fija un punto de salida personalizado (desde búsqueda, favoritos/recientes
     * o «Elegir en el mapa») y actualiza el trayecto al instante.
     */
    fun selectCustomOrigin(point: GeoPoint, label: String?) {
        cancelLocationRequest()
        originMode.value = OriginMode.CUSTOM
        customOriginPoint.value = point
        val resolvedLabel = label?.takeIf { it.isNotBlank() }
            ?: PanamaPlaceCatalog.nearestPlaceLabel(point, latestDestinations)
        customOriginLabel.value = resolvedLabel
        recordRecentPlace(
            RoutePlaceOption(
                id = "recent-origin-${point.latitude}-${point.longitude}",
                name = resolvedLabel ?: point.formatted,
                subtitle = point.formatted,
                point = point,
                isRecent = true,
            ),
        )
    }

    /**
     * Fija o ajusta el destino/estacionamiento desde búsqueda, favoritos/recientes
     * o «Elegir en el mapa». Si no hay destino activo, selecciona el destino más
     * cercano del catálogo con el pin elegido como estacionamiento efectivo.
     */
    fun selectCustomDestinationParking(
        point: GeoPoint,
        label: String?,
        destinationId: String? = null,
    ) {
        val currentDestination = (state.value as? RoutePlanUiState.Content)?.destination
        val resolvedLabel = label?.takeIf { it.isNotBlank() }
            ?: PanamaPlaceCatalog.nearestPlaceLabel(point, latestDestinations)
        val targetDestination = when {
            destinationId != null -> latestDestinations.firstOrNull { it.id == destinationId }
            currentDestination != null -> currentDestination
            else -> PanamaPlaceCatalog.nearestDestination(point, latestDestinations)
        }
        if (targetDestination != null) {
            val isSameDestination = currentDestination?.id == targetDestination.id
            val usesCustomParking = targetDestination.parking != point
            if (!isSameDestination) {
                requestedDestinationId.value = null
                savedStateHandle[ARG_DESTINATION_ID] = null
                lastDestinationId = targetDestination.id
                persistRoute(targetDestination.id)
            }
            if (usesCustomParking) {
                customParkingPoint.value = point
                customParkingLabel.value = resolvedLabel
            } else {
                customParkingPoint.value = null
                customParkingLabel.value = null
            }
            recordRecentPlace(
                RoutePlaceOption(
                    id = "recent-dest-${targetDestination.id}",
                    name = resolvedLabel ?: targetDestination.name,
                    subtitle = targetDestination.province,
                    point = point,
                    destinationId = targetDestination.id,
                    isRecent = true,
                ),
            )
        }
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
        vehicleOverride.value = null
        fuelOverride.value = null
        surchargeOverride.value = null
        scheduleMode.value = ScheduleTimeMode.DEPARTURE
        selectedMinuteOfDay.value = DEFAULT_SCHEDULE_MINUTE
        activeLeg.value = RouteLegTab.ROAD_TO_PARKING
        customParkingPoint.value = null
        customParkingLabel.value = null
        cancelLocationRequest()
        originMode.value = OriginMode.CUSTOM
        gpsLocation.value = null
    }

    fun selectLeg(leg: RouteLegTab) {
        activeLeg.value = leg
    }

    fun selectVehicle(vehicle: VehicleType) {
        vehicleOverride.value = vehicle
    }

    /**
     * Ajusta el multiplicador de consumo configurable para el vehículo activo
     * (Sedán, SUV o 4x4) y lo persiste en preferencias locales.
     */
    fun setConsumptionMultiplier(multiplier: Double) {
        val currentVehicle = (state.value as? RoutePlanUiState.Content)?.vehicle
            ?: vehicleOverride.value
            ?: VehicleType.SUV
        val safe = VehicleConsumptionMultipliers.clamp(multiplier)
        multiplierOverrides.update { it + (currentVehicle to safe) }
        viewModelScope.launch {
            runCatching { preferencesRepository.setVehicleConsumptionMultiplier(currentVehicle, safe) }
        }
    }

    /**
     * Alterna el estilo de mapa manualmente. Una vez elegido por el usuario,
     * se conserva durante toda la sesión activa sin ser pisado al cambiar de
     * tramo o al recomponer.
     */
    fun cycleMapStyle() {
        val resolvedCurrent = RouteMapStyle.resolve(activeLeg.value, manualMapStyle.value)
        manualMapStyle.value = resolvedCurrent.next()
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
        customParkingPoint.value = null
        customParkingLabel.value = null
        requestedDestinationId.value = null
        savedStateHandle[ARG_DESTINATION_ID] = null
        latestDestinations.firstOrNull { it.id == destinationId }?.let { dest ->
            recordRecentPlace(
                RoutePlaceOption(
                    id = "recent-dest-${dest.id}",
                    name = dest.name,
                    subtitle = dest.province,
                    point = dest.parking,
                    destinationId = dest.id,
                    isRecent = true,
                ),
            )
        }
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
        customParkingPoint.value = null
        customParkingLabel.value = null
        requestedDestinationId.value = null
        savedStateHandle[ARG_DESTINATION_ID] = null
        viewModelScope.launch {
            runCatching { preferencesRepository.setActiveRoute(null) }
        }
    }

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    private fun recordRecentPlace(place: RoutePlaceOption) {
        recentPlacesState.update { current ->
            (listOf(place) + current.filterNot {
                it.name.equals(place.name, ignoreCase = true) ||
                    (place.destinationId != null && it.destinationId == place.destinationId)
            }).take(MAX_RECENT_PLACES)
        }
    }

    private fun loadCuratedTrailsIfNeeded(destinationId: String) {
        val loader = gpxTrackLoader ?: return
        if (loadedTrailsByDestination.value.containsKey(destinationId)) return
        viewModelScope.launch {
            val loaded = runCatching { loader.loadForDestination(destinationId) }.getOrNull()
                ?: return@launch
            if (loaded.tracks.isNotEmpty() || loaded.pois.isNotEmpty()) {
                loadedTrailsByDestination.update { it + (destinationId to loaded) }
            }
        }
    }

    private fun originSelectionFlow(): Flow<OriginSelection> = combine(
        originMode,
        gpsLocation,
        locatingOrigin,
        customOriginPoint,
        customOriginLabel,
    ) { mode, gps, locating, customPt, customLabel ->
        OriginSelection(
            mode = mode,
            gps = gps,
            locating = locating,
            customPoint = customPt,
            customLabel = customLabel,
        )
    }

    /**
     * Picker sin destino activo: lista por distancia real desde el origen
     * (guardado al instante, GPS al llegar el fix — re-orden silencioso).
     * La coincidencia de búsqueda gana al radio, marcada «fuera del radio».
     */
    private fun pickerFlow(
        destinations: List<Destination>,
        preferences: UserPreferences,
    ): Flow<RoutePlanUiState> =
        combine(
            pickerQuery,
            pickerRadiusKm,
            originSelectionFlow(),
            favoritePlacesFlow,
            recentPlacesState,
        ) { query, radiusKm, originSel, favorites, recents ->
            val origin = resolveOriginPoint(originSel, preferences)
            val originLabel = if (originSel.mode == OriginMode.CUSTOM) {
                originSel.customLabel
            } else {
                null
            }
            RoutePlanUiState.PickDestination(
                origin = origin,
                originMode = originSel.mode,
                isLocatingOrigin = originSel.locating,
                query = query,
                radiusKm = radiusKm,
                picks = RoutePicker.select(
                    destinations = destinations,
                    origin = origin,
                    query = query,
                    radiusKm = radiusKm,
                ),
                originLabel = originLabel,
                favoritePlaces = favorites,
                recentPlaces = recents,
                allDestinations = destinations,
            )
        }

    private fun planFlow(
        destinations: List<Destination>,
        destination: Destination,
        preferences: UserPreferences,
    ): Flow<RoutePlanUiState> {
        val defaultVehicle = preferences.preferredVehicle ?: destination.recommendedVehicle
        val defaultFuel = preferences.preferredFuelType ?: DEFAULT_FUEL
        val suggestedSurcharge = LogisticsEngine.suggestsMountainSurcharge(destination)
        val scheduleSelection = combine(scheduleMode, selectedMinuteOfDay) { mode, minute ->
            mode to minute
        }
        val logisticsSelection = combine(
            vehicleOverride,
            fuelOverride,
            surchargeOverride,
            scheduleSelection,
            activeLeg,
        ) { vehicle, fuel, surcharge, schedule, leg ->
            LogisticsSelection(
                vehicle = vehicle,
                fuel = fuel,
                surcharge = surcharge,
                scheduleMode = schedule.first,
                selectedMinuteOfDay = schedule.second,
                activeLeg = leg,
            )
        }.combine(multiplierOverrides) { selection, mults ->
            selection.copy(multiplierOverrides = mults)
        }.combine(manualMapStyle) { selection, styleOverride ->
            selection.copy(manualMapStyle = styleOverride)
        }
        val endpointsSelection = combine(
            originSelectionFlow(),
            customParkingPoint,
            customParkingLabel,
        ) { originSel, parkingPt, parkingLabel ->
            Triple(originSel, parkingPt, parkingLabel)
        }
        val roadRouteFlow: Flow<RoadRouteState> = if (roadRoutingProvider == null) {
            flowOf(RoadRouteState.Idle)
        } else {
            endpointsSelection
                .map { (originSel, parkingOverride, _) ->
                    val origin = resolveOriginPoint(originSel, preferences)
                    val parking = parkingOverride ?: destination.parking
                    origin to parking
                }
                .distinctUntilChanged { a, b ->
                    RoadRouteCacheKey.of(a.first, a.second) == RoadRouteCacheKey.of(b.first, b.second)
                }
                .debounce(roadRouteDebounceMillis)
                .flatMapLatest { (origin, parking) ->
                    flow {
                        emit(RoadRouteState.Loading)
                        when (val result = roadRoutingProvider.route(origin, parking)) {
                            is RoadRouteResult.Success -> emit(RoadRouteState.Ready(result.route))
                            is RoadRouteResult.OfflineFallback ->
                                emit(RoadRouteState.OfflineFallback(result.reason))
                        }
                    }
                }
        }
        val placesAndTrails = combine(
            favoritePlacesFlow,
            recentPlacesState,
            loadedTrailsByDestination,
        ) { favorites, recents, trailsMap ->
            Triple(favorites, recents, trailsMap[destination.id])
        }

        return combine(
            routePlanRepository.observeSavedPlans(destination.id, SAVED_PLANS_LIMIT),
            logisticsSelection,
            endpointsSelection,
            placesAndTrails,
            roadRouteFlow,
        ) { savedPlans, logistics, (originSel, parkingOverride, parkingLabel), (favorites, recents, loadedTrails), roadRouteState ->
            val vehicle = logistics.vehicle ?: defaultVehicle
            val fuel = logistics.fuel ?: defaultFuel
            val surcharge = logistics.surcharge ?: suggestedSurcharge
            val consumptionMultiplier = logistics.multiplierOverrides[vehicle]
                ?: preferences.vehicleConsumptionMultipliers.forVehicle(vehicle)
            val origin = resolveOriginPoint(originSel, preferences)
            val originLabel = if (originSel.mode == OriginMode.CUSTOM) {
                originSel.customLabel
            } else {
                null
            }
            val effectiveParking = parkingOverride ?: destination.parking
            val effectiveDestination = if (parkingOverride != null) {
                destination.copy(parking = parkingOverride)
            } else {
                destination
            }
            val resolvedRoadRoute = (roadRouteState as? RoadRouteState.Ready)?.route
            val plan = LogisticsEngine.plan(
                LogisticsInput(
                    origin = origin,
                    destination = effectiveDestination,
                    vehicle = vehicle,
                    fuelType = fuel,
                    mountainSurcharge = surcharge,
                    departureMinuteOfDay = logistics.selectedMinuteOfDay,
                    month = currentMonth(),
                    targetArrivalMinuteOfDay = logistics.selectedMinuteOfDay
                        .takeIf { logistics.scheduleMode == ScheduleTimeMode.ARRIVAL },
                    consumptionMultiplier = consumptionMultiplier,
                    roadRouteOverride = resolvedRoadRoute,
                ),
            )
            val curatedTracks = loadedTrails?.tracks?.takeIf { it.isNotEmpty() }
                ?: CuratedTrailCatalog.tracksFor(destination.id)
            val trailPois = loadedTrails?.pois?.takeIf { it.isNotEmpty() }
                ?: CuratedTrailCatalog.poisFor(destination.id)
            val terrainTags = loadedTrails?.terrainTags?.takeIf { it.isNotEmpty() }
                ?: CuratedTrailCatalog.terrainTagsFor(destination.id)
            val resolvedMapStyle = RouteMapStyle.resolve(
                leg = logistics.activeLeg,
                manualOverride = logistics.manualMapStyle,
            )

            RoutePlanUiState.Content(
                destination = destination,
                origin = origin,
                originMode = originSel.mode,
                isLocatingOrigin = originSel.locating,
                vehicle = vehicle,
                fuelType = fuel,
                surchargeEnabled = surcharge,
                scheduleMode = logistics.scheduleMode,
                selectedMinuteOfDay = logistics.selectedMinuteOfDay,
                cashAlertsEnabled = preferences.cashAlertsEnabled,
                preferredCurrency = preferences.preferredCurrency,
                plan = plan,
                savedPlans = savedPlans.map { it.toUi() },
                originLabel = originLabel,
                effectiveParking = effectiveParking,
                customParkingLabel = parkingLabel,
                activeLeg = logistics.activeLeg,
                curatedTracks = curatedTracks,
                trailPois = trailPois,
                terrainTags = terrainTags,
                favoritePlaces = favorites,
                recentPlaces = recents,
                allDestinations = destinations,
                consumptionMultiplier = consumptionMultiplier,
                parkingApproach = VehicleParkingCriteria.evaluate(
                    vehicle = vehicle,
                    recommendedVehicle = destination.recommendedVehicle,
                    communityStatus = destination.vehicleAccess[vehicle]?.status,
                ),
                roadRouteState = roadRouteState,
                mapStyle = resolvedMapStyle,
                manualMapStyleOverride = logistics.manualMapStyle != null,
            )
        }
    }

    private fun resolveOriginPoint(
        selection: OriginSelection,
        preferences: UserPreferences,
    ): GeoPoint = if (selection.mode == OriginMode.CURRENT_LOCATION) {
        selection.gps ?: preferences.origin
    } else {
        selection.customPoint ?: preferences.origin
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

    private data class OriginSelection(
        val mode: OriginMode,
        val gps: GeoPoint?,
        val locating: Boolean,
        val customPoint: GeoPoint?,
        val customLabel: String?,
    )

    private data class LogisticsSelection(
        val vehicle: VehicleType?,
        val fuel: FuelType?,
        val surcharge: Boolean?,
        val scheduleMode: ScheduleTimeMode,
        val selectedMinuteOfDay: Int,
        val activeLeg: RouteLegTab,
        val multiplierOverrides: Map<VehicleType, Double> = emptyMap(),
        val manualMapStyle: RouteMapStyle? = null,
    )

    companion object {
        const val ARG_DESTINATION_ID = "destinationId"
        private const val STOP_TIMEOUT_MILLIS = 5_000L
        private const val NOTICE_BUFFER = 4
        private const val SAVED_PLANS_LIMIT = 3
        private const val MAX_RECENT_PLACES = 6
        private const val DEFAULT_ROAD_ROUTE_DEBOUNCE_MILLIS = 350L
        private val DEFAULT_FUEL = FuelType.GASOLINE_95

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                RoutePlanViewModel(
                    savedStateHandle = createSavedStateHandle(),
                    destinationRepository = container.destinationRepository,
                    preferencesRepository = container.preferencesRepository,
                    routePlanRepository = container.routePlanRepository,
                    locationSource = { container.locationProvider.lastKnownLocation() },
                    collectionRepository = container.collectionRepository,
                    communityRepository = container.communityRepository,
                    gpxTrackLoader = container.gpxTrackLoader,
                    roadRoutingProvider = container.roadRoutingProvider,
                )
            }
        }
    }
}
