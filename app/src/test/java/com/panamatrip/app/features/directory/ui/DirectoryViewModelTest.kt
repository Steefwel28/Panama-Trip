package com.panamatrip.app.features.directory.ui

import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.core.testing.MainDispatcherRule
import com.panamatrip.app.domain.affinity.AffinitySnapshot
import com.panamatrip.app.domain.geo.GeoBounds
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.DestinationReview
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DirectoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `la vista inicial es la lista y el conmutador cambia a mapa`() = runTest {
        val viewModel = createViewModel()
        startCollecting(viewModel)
        advanceUntilIdle()

        val initial = viewModel.state.value as DirectoryUiState.Content
        assertEquals(DirectoryViewMode.LIST, initial.viewMode)

        viewModel.selectViewMode(DirectoryViewMode.MAP)
        advanceUntilIdle()

        val mapped = viewModel.state.value as DirectoryUiState.Content
        assertEquals(DirectoryViewMode.MAP, mapped.viewMode)
    }

    @Test
    fun `los pines se ordenan por cercania real, cercanos primero`() = runTest {
        val viewModel = createViewModel()
        startCollecting(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as DirectoryUiState.Content
        val distances = content.pins.map { it.distanceMeters }

        assertEquals(distances.sorted(), distances)
    }

    @Test
    fun `el radio por defecto separa los pines dentro y fuera del area`() = runTest {
        val viewModel = createViewModel()
        startCollecting(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as DirectoryUiState.Content
        assertEquals(DirectoryUiState.DEFAULT_RADIUS_KM, content.radiusKm)
        assertEquals(true, content.pins.first { it.destination.id == "near" }.inArea)
        assertEquals(false, content.pins.first { it.destination.id == "far" }.inArea)
    }

    @Test
    fun `ampliar el radio trae destinos lejanos al area`() = runTest {
        val viewModel = createViewModel()
        startCollecting(viewModel)
        advanceUntilIdle()

        viewModel.setRadiusKm(500)
        advanceUntilIdle()

        val content = viewModel.state.value as DirectoryUiState.Content
        assertEquals(500, content.radiusKm)
        assertTrue(content.pins.all { it.inArea })
    }

    @Test
    fun `la zona visible toma prioridad sobre el radio y se puede apagar`() = runTest {
        val viewModel = createViewModel()
        startCollecting(viewModel)
        advanceUntilIdle()

        // Caja solo sobre el destino lejano: queda dentro aunque exceda el radio.
        val zone = GeoBounds(GeoPoint(8.0, -83.0), GeoPoint(9.0, -82.0))
        viewModel.enableZoneSearch(zone)
        advanceUntilIdle()

        val zoned = viewModel.state.value as DirectoryUiState.Content
        assertTrue(zoned.zoneSearchActive)
        assertTrue(zoned.pins.first { it.destination.id == "far" }.inArea)
        assertFalse(zoned.pins.first { it.destination.id == "near" }.inArea)

        viewModel.disableZoneSearch()
        advanceUntilIdle()

        val restored = viewModel.state.value as DirectoryUiState.Content
        assertFalse(restored.zoneSearchActive)
        assertTrue(restored.pins.first { it.destination.id == "near" }.inArea)
        assertFalse(restored.pins.first { it.destination.id == "far" }.inArea)
    }

    @Test
    fun `tocar el mismo pin lo deselecciona`() = runTest {
        val viewModel = createViewModel()
        startCollecting(viewModel)
        advanceUntilIdle()

        viewModel.selectPin("far")
        advanceUntilIdle()
        assertEquals("far", (viewModel.state.value as DirectoryUiState.Content).selectedPinId)

        viewModel.selectPin("far")
        advanceUntilIdle()
        assertNull((viewModel.state.value as DirectoryUiState.Content).selectedPinId)
    }

    @Test
    fun `sin fix gps el origen cae a la preferencia guardada`() = runTest {
        val viewModel = createViewModel()
        startCollecting(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as DirectoryUiState.Content
        assertEquals(UserPreferences.DEFAULT_ORIGIN, content.origin)
    }

    private fun TestScope.startCollecting(viewModel: DirectoryViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect {}
        }
    }

    private fun createViewModel(): DirectoryViewModel = DirectoryViewModel(
        destinationRepository = FakeDestinationRepository(defaultDestinations()),
        preferencesRepository = FakePreferencesRepository(),
        locationSource = { null },
    )

    private fun defaultDestinations(): List<Destination> = listOf(
        destination(id = "far", parking = GeoPoint(8.5, -82.5)),
        destination(id = "mid", parking = GeoPoint(9.35, -79.9)),
        destination(id = "near", parking = GeoPoint(8.983, -79.521)),
    )

    private fun destination(id: String, parking: GeoPoint): Destination = Destination(
        id = id,
        name = "Destino $id",
        province = "Panamá",
        ecosystem = Ecosystem.WATERFALL,
        summary = "Resumen",
        description = "Descripción",
        accessNotes = "Notas",
        parking = parking,
        attraction = GeoPoint(parking.latitude + 0.01, parking.longitude + 0.01),
        heroImageUrl = "",
        walkDistanceMeters = 1200,
        walkMinutes = 35,
        elevationGainMeters = 300,
        recommendedVehicle = VehicleType.SUV,
        vehicleAccess = emptyMap(),
        averageRating = 4.5,
        reviewCount = 12,
        featuredOrder = 0,
    )

    private class FakeDestinationRepository(
        destinations: List<Destination>,
    ) : DestinationRepository {
        private val state = MutableStateFlow(destinations)

        override fun observeDestinations(): Flow<List<Destination>> = state

        override fun observeDestination(id: String): Flow<Destination?> =
            state.map { list -> list.firstOrNull { it.id == id } }

        override fun observeReviews(destinationId: String): Flow<List<DestinationReview>> =
            flowOf(emptyList())
    }

    private class FakePreferencesRepository : PreferencesRepository {
        private val state = MutableStateFlow(UserPreferences())

        override val preferences: Flow<UserPreferences> = state

        override val affinity: Flow<AffinitySnapshot> = state.map { it.affinity }

        override suspend fun setPreferredVehicle(vehicle: VehicleType?) {
            state.update { it.copy(preferredVehicle = vehicle) }
        }

        override suspend fun setActiveRoute(destinationId: String?) {
            state.update { it.copy(activeRouteDestinationId = destinationId) }
        }

        override suspend fun recordLike(destination: Destination) = Unit

        override suspend fun recordSave(destination: Destination) = Unit

        override suspend fun recordView(destination: Destination) = Unit
    }
}
