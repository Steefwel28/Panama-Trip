package com.panamatrip.app.features.routeplan.ui

import androidx.lifecycle.SavedStateHandle
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.core.testing.MainDispatcherRule
import com.panamatrip.app.core.ui.UiNotice
import com.panamatrip.app.domain.affinity.AffinitySnapshot
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.logistics.RoadRoute
import com.panamatrip.app.domain.logistics.RoadRouteFallbackReason
import com.panamatrip.app.domain.logistics.RoadRouteResult
import com.panamatrip.app.domain.logistics.RoadRoutingProvider
import com.panamatrip.app.domain.logistics.SavedRoutePlan
import com.panamatrip.app.domain.logistics.ScheduleTimeMode
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.DestinationReview
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.RoutePlanRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoutePlanViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `elegir mi ubicacion recalcula la distancia desde el GPS`() = runTest {
        val destination = destination(
            id = "portobelo",
            parking = GeoPoint(9.55, -79.65),
        )
        val viewModel = createViewModel(
            destinations = listOf(destination),
            location = GeoPoint(9.50, -79.60),
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        val custom = viewModel.state.value as RoutePlanUiState.Content
        viewModel.selectOrigin(OriginMode.CURRENT_LOCATION)
        advanceUntilIdle()
        val fromGps = viewModel.state.value as RoutePlanUiState.Content

        assertEquals(OriginMode.CURRENT_LOCATION, fromGps.originMode)
        assertEquals(GeoPoint(9.50, -79.60), fromGps.origin)
        assertTrue(fromGps.plan.oneWayDistanceMeters < custom.plan.oneWayDistanceMeters)
    }

    @Test
    fun `cambiar de destino reinicia la ventana de salida`() = runTest {
        val first = destination(id = "a", parking = GeoPoint(8.8, -79.9))
        val second = destination(id = "b", parking = GeoPoint(9.2, -79.4))
        val preferences = FakePreferencesRepository(activeRoute = first.id)
        val viewModel = createViewModel(
            destinations = listOf(first, second),
            preferences = preferences,
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        viewModel.selectScheduleMode(ScheduleTimeMode.ARRIVAL)
        viewModel.selectScheduleTime(hour = 12, minute = 0)
        advanceUntilIdle()
        val beforeChange = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(ScheduleTimeMode.ARRIVAL, beforeChange.scheduleMode)
        assertEquals(12 * 60, beforeChange.selectedMinuteOfDay)
        assertEquals(12 * 60, beforeChange.plan.arrivalMinuteOfDay)

        preferences.updateActiveRoute(second.id)
        advanceUntilIdle()

        val after = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(second.id, after.destination.id)
        assertEquals(ScheduleTimeMode.DEPARTURE, after.scheduleMode)
        assertEquals(DEFAULT_SCHEDULE_MINUTE, after.selectedMinuteOfDay)
        assertEquals(OriginMode.CUSTOM, after.originMode)
    }

    @Test
    fun `modo hora de llegada calcula hora de salida restando duracion vial`() = runTest {
        val destination = destination(id = "chame", parking = GeoPoint(8.6421, -79.9538), province = "Panamá Oeste")
        val viewModel = createViewModel(destinations = listOf(destination))
        startCollecting(viewModel)
        advanceUntilIdle()

        viewModel.selectScheduleMode(ScheduleTimeMode.ARRIVAL)
        viewModel.selectScheduleTime(hour = 9, minute = 30)
        advanceUntilIdle()

        val content = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(ScheduleTimeMode.ARRIVAL, content.scheduleMode)
        assertEquals(9 * 60 + 30, content.plan.arrivalMinuteOfDay)
        val expectedDeparture = ((9 * 60 + 30 - content.plan.driveMinutes) % (24 * 60) + (24 * 60)) % (24 * 60)
        assertEquals(expectedDeparture, content.plan.departureMinuteOfDay)
    }

    @Test
    fun `sin GPS vuelve al punto guardado y avisa`() = runTest {
        val destination = destination(id = "a", parking = GeoPoint(8.8, -79.9))
        val viewModel = createViewModel(destinations = listOf(destination), location = null)
        startCollecting(viewModel)
        val notices = mutableListOf<UiNotice>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.notices.collect { notices += it }
        }
        advanceUntilIdle()

        viewModel.selectOrigin(OriginMode.CURRENT_LOCATION)
        advanceUntilIdle()

        val content = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(OriginMode.CUSTOM, content.originMode)
        assertTrue(notices.contains(UiNotice.LOCATION_DENIED))
    }

    @Test
    fun `el plan refleja la preferencia de avisos de efectivo`() = runTest {
        val destination = destination(id = "colon", parking = GeoPoint(9.35, -79.9), province = "Colón")
        val preferences = FakePreferencesRepository(activeRoute = destination.id, cashAlerts = false)
        val viewModel = createViewModel(
            destinations = listOf(destination),
            preferences = preferences,
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(false, content.cashAlertsEnabled)
        assertTrue(content.plan.cashOnlyRoundTripCents > 0)
    }

    @Test
    fun `el combustible predeterminado se carga automaticamente al abrir el destino`() = runTest {
        val destination = destination(id = "volcan", parking = GeoPoint(8.75, -82.2))
        val viewModel = createViewModel(
            destinations = listOf(destination),
            preferences = FakePreferencesRepository(
                activeRoute = destination.id,
                preferredFuel = FuelType.DIESEL,
            ),
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(FuelType.DIESEL, content.fuelType)
    }

    @Test
    fun `sin combustible guardado la calculadora arranca en 95 octanos`() = runTest {
        val destination = destination(id = "el-valle", parking = GeoPoint(8.6, -80.1))
        val viewModel = createViewModel(
            destinations = listOf(destination),
            preferences = FakePreferencesRepository(activeRoute = destination.id),
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(FuelType.GASOLINE_95, content.fuelType)
    }

    @Test
    fun `sin ruta activa el picker ordena por distancia real desde el origen guardado`() = runTest {
        val near = destination(id = "near", parking = GeoPoint(8.99, -79.52))
        val far = destination(id = "far", parking = GeoPoint(9.3, -79.5))
        val viewModel = createViewModel(
            destinations = listOf(far, near),
            preferences = FakePreferencesRepository(activeRoute = null),
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        val picker = viewModel.state.value as RoutePlanUiState.PickDestination
        assertEquals(listOf("near", "far"), picker.picks.map { it.destination.id })
        assertTrue(picker.picks.all { it.withinRadius })
    }

    @Test
    fun `el radio ajustable filtra destinos fuera del rango`() = runTest {
        val near = destination(id = "near", parking = GeoPoint(8.99, -79.52))
        val far = destination(id = "far", parking = GeoPoint(9.3, -79.5))
        val viewModel = createViewModel(
            destinations = listOf(near, far),
            preferences = FakePreferencesRepository(activeRoute = null),
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        viewModel.updatePickerRadius(5)
        advanceUntilIdle()

        val picker = viewModel.state.value as RoutePlanUiState.PickDestination
        assertEquals(5, picker.radiusKm)
        assertEquals(listOf("near"), picker.picks.map { it.destination.id })
    }

    @Test
    fun `la busqueda gana al radio y marca la coincidencia fuera de radio`() = runTest {
        val near = destination(id = "near", parking = GeoPoint(8.99, -79.52))
        val boquete = destination(id = "boquete", parking = GeoPoint(8.78, -82.44), province = "Chiriquí")
        val viewModel = createViewModel(
            destinations = listOf(near, boquete),
            preferences = FakePreferencesRepository(activeRoute = null),
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        viewModel.updatePickerQuery("Chiriquí")
        advanceUntilIdle()

        val picker = viewModel.state.value as RoutePlanUiState.PickDestination
        assertEquals(listOf("boquete"), picker.picks.map { it.destination.id })
        assertTrue(picker.picks.single().withinRadius.not())
    }

    @Test
    fun `elegir un destino del picker persiste la ruta activa`() = runTest {
        val near = destination(id = "near", parking = GeoPoint(8.99, -79.52))
        val preferences = FakePreferencesRepository(activeRoute = null)
        val viewModel = createViewModel(
            destinations = listOf(near),
            preferences = preferences,
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        viewModel.selectPick("near")
        advanceUntilIdle()

        assertEquals("near", preferences.state.value.activeRouteDestinationId)
        val content = viewModel.state.value as RoutePlanUiState.Content
        assertEquals("near", content.destination.id)
    }

    @Test
    fun `elegir origen personalizado desde mapa o busqueda recalcula plan y guarda reciente`() = runTest {
        val destination = destination(id = "la-silampa", parking = GeoPoint(8.471275, -80.900096), province = "Veraguas")
        val viewModel = createViewModel(destinations = listOf(destination))
        startCollecting(viewModel)
        advanceUntilIdle()

        val initial = viewModel.state.value as RoutePlanUiState.Content
        viewModel.selectCustomOrigin(GeoPoint(8.1000, -80.9833), "Santiago")
        advanceUntilIdle()

        val updated = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(OriginMode.CUSTOM, updated.originMode)
        assertEquals("Santiago", updated.originLabel)
        assertEquals(GeoPoint(8.1000, -80.9833), updated.origin)
        assertTrue(updated.plan.oneWayDistanceMeters < initial.plan.oneWayDistanceMeters)
        assertTrue(updated.recentPlaces.any { it.name == "Santiago" })
    }

    @Test
    fun `ajustar parking en el mapa actualiza distancia y conserva el destino`() = runTest {
        val destination = destination(id = "la-silampa", parking = GeoPoint(8.471275, -80.900096), province = "Veraguas")
        val viewModel = createViewModel(destinations = listOf(destination))
        startCollecting(viewModel)
        advanceUntilIdle()

        val newParking = GeoPoint(8.6000, -80.2000)
        viewModel.selectCustomDestinationParking(newParking, "Parking alterno")
        advanceUntilIdle()

        val updated = viewModel.state.value as RoutePlanUiState.Content
        assertEquals("la-silampa", updated.destination.id)
        assertEquals(newParking, updated.effectiveParking)
        assertEquals("Parking alterno", updated.customParkingLabel)
    }

    @Test
    fun `filtro de vehiculo 4x4 y conmutacion de tramos actualizan el estado`() = runTest {
        val destination = destination(id = "la-silampa", parking = GeoPoint(8.471275, -80.900096), province = "Veraguas")
        val viewModel = createViewModel(destinations = listOf(destination))
        startCollecting(viewModel)
        advanceUntilIdle()

        val initial = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(RouteLegTab.ROAD_TO_PARKING, initial.activeLeg)
        assertEquals(RouteMapStyle.STREET, initial.mapStyle)
        assertTrue(initial.curatedTracks.isNotEmpty())
        assertTrue(initial.trailPois.isNotEmpty())

        viewModel.selectVehicle(VehicleType.FOUR_BY_FOUR)
        viewModel.selectLeg(RouteLegTab.TRAIL_FROM_PARKING)
        advanceUntilIdle()

        val updated = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(VehicleType.FOUR_BY_FOUR, updated.vehicle)
        assertEquals(RouteLegTab.TRAIL_FROM_PARKING, updated.activeLeg)
        assertEquals(RouteMapStyle.RELIEF, updated.mapStyle)
        assertTrue(updated.plan.fuel.costCents > initial.plan.fuel.costCents)
    }

    @Test
    fun `cambio manual de estilo de mapa se respeta al cambiar de tramo`() = runTest {
        val destination = destination(id = "la-silampa", parking = GeoPoint(8.471275, -80.900096), province = "Veraguas")
        val viewModel = createViewModel(destinations = listOf(destination))
        startCollecting(viewModel)
        advanceUntilIdle()

        val initial = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(RouteMapStyle.STREET, initial.mapStyle)

        // STREET -> RELIEF -> SATELLITE_HYBRID
        viewModel.cycleMapStyle()
        viewModel.cycleMapStyle()
        advanceUntilIdle()
        val manual = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(RouteMapStyle.SATELLITE_HYBRID, manual.mapStyle)
        assertTrue(manual.manualMapStyleOverride)

        // Cambiar de tramo no pisa el estilo elegido manualmente durante la sesión.
        viewModel.selectLeg(RouteLegTab.TRAIL_FROM_PARKING)
        advanceUntilIdle()
        assertEquals(
            RouteMapStyle.SATELLITE_HYBRID,
            (viewModel.state.value as RoutePlanUiState.Content).mapStyle,
        )
        viewModel.selectLeg(RouteLegTab.ROAD_TO_PARKING)
        advanceUntilIdle()
        assertEquals(
            RouteMapStyle.SATELLITE_HYBRID,
            (viewModel.state.value as RoutePlanUiState.Content).mapStyle,
        )
    }

    @Test
    fun `calculo en mi ruta usa combustible de configuracion y rendimiento base sin multiplicador manual`() = runTest {
        val destination = destination(id = "chame", parking = GeoPoint(8.6421, -79.9538), province = "Panamá Oeste")
        val preferences = FakePreferencesRepository(
            activeRoute = destination.id,
            preferredFuel = FuelType.DIESEL,
        )
        // Aunque en DataStore existiera un multiplicador histórico, Mi Ruta calcula la estimación referencial base (1.0x, sin recargo manual).
        preferences.setVehicleConsumptionMultiplier(VehicleType.SUV, 1.30)
        val realRoute = RoadRoute(
            polyline = listOf(GeoPoint(8.9824, -79.5199), destination.parking),
            distanceMeters = 80_000,
            durationMinutes = 75,
        )
        val viewModel = createViewModel(
            destinations = listOf(destination),
            preferences = preferences,
            roadRoutingProvider = FakeRoadRoutingProvider { _, _ -> RoadRouteResult.Success(realRoute) },
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(FuelType.DIESEL, content.fuelType)
        assertEquals(1.0, content.consumptionMultiplier, 0.001)
        assertFalse(content.surchargeEnabled)
        assertFalse(content.plan.fuel.surchargeApplied)
        assertTrue(content.plan.usesRealRoadRoute)
        val expectedFuel = com.panamatrip.app.domain.logistics.FuelCalculator.estimateReference(
            oneWayRoadMeters = 80_000,
            vehicle = content.vehicle,
            fuelType = FuelType.DIESEL,
        )
        assertEquals(expectedFuel.costCents, content.plan.fuel.costCents)
    }

    @Test
    fun `ruteo vial real alimenta polilinea distancia tiempo y combustible`() = runTest {
        val destination = destination(id = "chame", parking = GeoPoint(8.6421, -79.9538), province = "Panamá Oeste")
        val realRoute = RoadRoute(
            polyline = listOf(
                GeoPoint(8.9824, -79.5199),
                GeoPoint(8.8100, -79.7500),
                GeoPoint(8.6421, -79.9538),
            ),
            distanceMeters = 92_400,
            durationMinutes = 88,
        )
        val provider = FakeRoadRoutingProvider { _, _ -> RoadRouteResult.Success(realRoute) }
        val viewModel = createViewModel(
            destinations = listOf(destination),
            roadRoutingProvider = provider,
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as RoutePlanUiState.Content
        assertTrue(content.plan.usesRealRoadRoute)
        assertFalse(content.isOfflineRoadFallback)
        assertEquals(92_400, content.plan.oneWayRoadMeters)
        assertEquals(88, content.plan.driveMinutes)
        assertEquals(3, content.roadPolyline.size)
    }

    @Test
    fun `fallo de ruteo activa aviso offline explicito y mantiene estimacion directa`() = runTest {
        val destination = destination(id = "chame", parking = GeoPoint(8.6421, -79.9538), province = "Panamá Oeste")
        val provider = FakeRoadRoutingProvider { _, _ ->
            RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.NO_NETWORK)
        }
        val viewModel = createViewModel(
            destinations = listOf(destination),
            roadRoutingProvider = provider,
        )
        startCollecting(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as RoutePlanUiState.Content
        assertFalse(content.plan.usesRealRoadRoute)
        assertTrue(content.isOfflineRoadFallback)
        assertTrue(content.roadPolyline.isEmpty())
        assertTrue(content.plan.oneWayRoadMeters > 0)
    }

    @Test
    fun `mover el pin rapidamente aplica debounce y cancela rutas previas`() = runTest {
        val destination = destination(id = "chame", parking = GeoPoint(8.6421, -79.9538), province = "Panamá Oeste")
        val calls = mutableListOf<GeoPoint>()
        val provider = FakeRoadRoutingProvider { _, parking ->
            calls += parking
            delay(50)
            RoadRouteResult.Success(
                RoadRoute(
                    polyline = listOf(GeoPoint(8.9824, -79.5199), parking),
                    distanceMeters = 60_000,
                    durationMinutes = 65,
                ),
            )
        }
        val viewModel = createViewModel(
            destinations = listOf(destination),
            roadRoutingProvider = provider,
            roadRouteDebounceMillis = 300L,
        )
        startCollecting(viewModel)

        viewModel.selectCustomDestinationParking(GeoPoint(8.65, -79.94), "Pin 1")
        advanceTimeBy(100)
        viewModel.selectCustomDestinationParking(GeoPoint(8.66, -79.93), "Pin 2")
        advanceTimeBy(100)
        val finalPin = GeoPoint(8.67, -79.92)
        viewModel.selectCustomDestinationParking(finalPin, "Pin final")
        advanceUntilIdle()

        assertEquals(listOf(finalPin), calls)
        val content = viewModel.state.value as RoutePlanUiState.Content
        assertEquals(finalPin, content.roadPolyline.last())
    }

    private fun TestScope.startCollecting(viewModel: RoutePlanViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect {}
        }
    }

    private fun createViewModel(
        destinations: List<Destination>,
        preferences: FakePreferencesRepository = FakePreferencesRepository(activeRoute = destinations.first().id),
        location: GeoPoint? = null,
        roadRoutingProvider: RoadRoutingProvider? = null,
        roadRouteDebounceMillis: Long = 0L,
    ): RoutePlanViewModel = RoutePlanViewModel(
        savedStateHandle = SavedStateHandle(),
        destinationRepository = FakeDestinationRepository(destinations),
        preferencesRepository = preferences,
        routePlanRepository = FakeRoutePlanRepository(),
        locationSource = { location },
        roadRoutingProvider = roadRoutingProvider,
        roadRouteDebounceMillis = roadRouteDebounceMillis,
    )

    private class FakeRoadRoutingProvider(
        private val responder: suspend (GeoPoint, GeoPoint) -> RoadRouteResult,
    ) : RoadRoutingProvider {
        override suspend fun route(origin: GeoPoint, destination: GeoPoint): RoadRouteResult =
            responder(origin, destination)
    }

    private fun destination(
        id: String,
        parking: GeoPoint,
        province: String = "Panamá",
    ): Destination = Destination(
        id = id,
        name = "Destino $id",
        province = province,
        ecosystem = Ecosystem.MOUNTAIN,
        summary = "Resumen",
        description = "Descripción",
        accessNotes = "Notas",
        parking = parking,
        attraction = parking,
        heroImageUrl = "",
        walkDistanceMeters = 800,
        walkMinutes = 25,
        elevationGainMeters = 200,
        recommendedVehicle = VehicleType.SUV,
        vehicleAccess = emptyMap(),
        averageRating = 4.0,
        reviewCount = 3,
        featuredOrder = 0,
    )

    private class FakeDestinationRepository(
        destinations: List<Destination>,
    ) : DestinationRepository {
        private val state = MutableStateFlow(destinations)

        override fun observeDestinations(): Flow<List<Destination>> = state

        override fun observeDestination(id: String): Flow<Destination?> =
            MutableStateFlow(state.value.firstOrNull { it.id == id })

        override fun observeReviews(destinationId: String): Flow<List<DestinationReview>> =
            flowOf(emptyList())
    }

    private class FakePreferencesRepository(
        activeRoute: String?,
        cashAlerts: Boolean = true,
        preferredFuel: FuelType? = null,
    ) : PreferencesRepository {
        val state = MutableStateFlow(
            UserPreferences(
                activeRouteDestinationId = activeRoute,
                cashAlertsEnabled = cashAlerts,
                preferredFuelType = preferredFuel,
            ),
        )

        override val preferences: Flow<UserPreferences> = state

        override val affinity: Flow<AffinitySnapshot> = MutableStateFlow(AffinitySnapshot())

        fun updateActiveRoute(destinationId: String?) {
            state.update { it.copy(activeRouteDestinationId = destinationId) }
        }

        override suspend fun setPreferredVehicle(vehicle: VehicleType?) {
            state.update { it.copy(preferredVehicle = vehicle) }
        }

        override suspend fun setVehicleConsumptionMultiplier(vehicle: VehicleType, multiplier: Double) {
            state.update {
                it.copy(
                    vehicleConsumptionMultipliers = it.vehicleConsumptionMultipliers.updated(vehicle, multiplier),
                )
            }
        }

        override suspend fun setActiveRoute(destinationId: String?) =
            updateActiveRoute(destinationId = destinationId)

        override suspend fun setCashAlertsEnabled(enabled: Boolean) {
            state.update { it.copy(cashAlertsEnabled = enabled) }
        }

        override suspend fun recordLike(destination: Destination) = Unit

        override suspend fun recordSave(destination: Destination) = Unit

        override suspend fun recordView(destination: Destination) = Unit
    }

    private class FakeRoutePlanRepository : RoutePlanRepository {
        override fun observeSavedPlans(
            destinationId: String,
            limit: Int,
        ): Flow<List<SavedRoutePlan>> = flowOf(emptyList())

        override suspend fun save(plan: SavedRoutePlan) = Unit
    }
}
