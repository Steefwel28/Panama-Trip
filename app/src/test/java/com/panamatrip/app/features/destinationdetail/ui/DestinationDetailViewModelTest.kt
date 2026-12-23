package com.panamatrip.app.features.destinationdetail.ui

import androidx.lifecycle.SavedStateHandle
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.core.testing.MainDispatcherRule
import com.panamatrip.app.domain.model.Carrier
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.DestinationReview
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.GuideLanguage
import com.panamatrip.app.domain.model.LocalGuide
import com.panamatrip.app.domain.model.SignalLevel
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.NewCommunityPost
import com.panamatrip.app.domain.model.PostComment
import com.panamatrip.app.domain.model.TerrainStatus
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.GuideRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.ReferenceRoute
import com.panamatrip.app.domain.repository.ReferenceRouteRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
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
class DestinationDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `los guias del destino alimentan la seccion condicional`() = runTest {
        val viewModel = createViewModel(
            guides = mapOf(
                "volcan" to listOf(
                    guide(id = "guide-1", name = "Rafael Reyes"),
                    guide(id = "guide-2", name = "Mariela Caballero"),
                ),
            ),
            location = null,
        )
        val job = collect(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as DestinationDetailUiState.Content
        assertEquals(2, content.guides.size)
        assertEquals("Rafael Reyes", content.guides.first().name)

        job.cancel()
    }

    @Test
    fun `sin guias asociados la lista llega vacia y la seccion se oculta`() = runTest {
        val viewModel = createViewModel(guides = emptyMap(), location = null)
        val job = collect(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as DestinationDetailUiState.Content
        assertTrue(content.guides.isEmpty())

        job.cancel()
    }

    @Test
    fun `a menos de dos kilometros el reporte en sitio se habilita`() = runTest {
        val viewModel = createViewModel(location = GeoPoint(9.0005, -79.5))
        val job = collect(viewModel)
        advanceUntilIdle()

        viewModel.checkSiteStatus()
        advanceUntilIdle()

        val content = viewModel.state.value as DestinationDetailUiState.Content
        assertTrue(content.site.canReport)
        assertTrue(content.site.distanceMeters!! <= DestinationDetailViewModel.SITE_REPORT_RADIUS_METERS)

        job.cancel()
    }

    @Test
    fun `a mas de dos kilometros el reporte en sitio queda bloqueado`() = runTest {
        val viewModel = createViewModel(location = GeoPoint(9.5, -79.5))
        val job = collect(viewModel)
        advanceUntilIdle()

        viewModel.checkSiteStatus()
        advanceUntilIdle()

        val content = viewModel.state.value as DestinationDetailUiState.Content
        assertFalse(content.site.canReport)
        assertTrue(content.site.distanceMeters!! > DestinationDetailViewModel.SITE_REPORT_RADIUS_METERS)

        job.cancel()
    }

    @Test
    fun `sin ubicacion el reporte queda bloqueado y sin distancia inventada`() = runTest {
        val viewModel = createViewModel(location = null)
        val job = collect(viewModel)
        advanceUntilIdle()

        viewModel.checkSiteStatus()
        advanceUntilIdle()

        val content = viewModel.state.value as DestinationDetailUiState.Content
        assertFalse(content.site.canReport)
        assertNull(content.site.distanceMeters)

        job.cancel()
    }

    @Test
    fun `reporte en sitio guarda acceso comentario y cobertura independiente`() = runTest {
        val community = FakeCommunityRepository()
        val viewModel = createViewModel(
            community = community,
            location = GeoPoint(9.0005, -79.5),
        )
        val job = collect(viewModel)
        advanceUntilIdle()

        viewModel.checkSiteStatus()
        advanceUntilIdle()
        viewModel.submitSiteReport(
            vehiclePassed = VehicleType.SUV,
            comment = "Pasó tranquilo",
            movilLevel = SignalLevel.HIGH,
            tigoLevel = SignalLevel.NONE,
        )
        advanceUntilIdle()

        assertEquals(1, community.accessReports.size)
        assertEquals(VehicleType.SUV, community.accessReports.single().vehiclePassed)
        assertEquals("Pasó tranquilo", community.accessReports.single().comment)
        assertEquals(
            mapOf(Carrier.MOVIL to SignalLevel.HIGH, Carrier.TIGO to SignalLevel.NONE),
            community.signalReports,
        )

        job.cancel()
    }

    @Test
    fun `via cerrada se reporta como vehiculo nulo`() = runTest {
        val community = FakeCommunityRepository()
        val viewModel = createViewModel(
            community = community,
            location = GeoPoint(9.0005, -79.5),
        )
        val job = collect(viewModel)
        advanceUntilIdle()

        viewModel.checkSiteStatus()
        advanceUntilIdle()
        viewModel.submitSiteReport(
            vehiclePassed = null,
            comment = null,
            movilLevel = null,
            tigoLevel = null,
        )
        advanceUntilIdle()

        assertEquals(1, community.accessReports.size)
        assertNull(community.accessReports.single().vehiclePassed)
        assertTrue(community.signalReports.isEmpty())

        job.cancel()
    }

    @Test
    fun `fuera de rango el reporte no se guarda`() = runTest {
        val community = FakeCommunityRepository()
        val viewModel = createViewModel(
            community = community,
            location = GeoPoint(9.5, -79.5),
        )
        val job = collect(viewModel)
        advanceUntilIdle()

        viewModel.checkSiteStatus()
        advanceUntilIdle()
        viewModel.submitSiteReport(VehicleType.SEDAN, null, null, null)
        advanceUntilIdle()

        assertTrue(community.accessReports.isEmpty())

        job.cancel()
    }

    private fun kotlinx.coroutines.test.TestScope.collect(viewModel: DestinationDetailViewModel) =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect {}
        }

    private fun createViewModel(
        community: CommunityRepository = FakeCommunityRepository(),
        guides: Map<String, List<LocalGuide>> = emptyMap(),
        location: GeoPoint?,
    ): DestinationDetailViewModel = DestinationDetailViewModel(
        savedStateHandle = SavedStateHandle(mapOf(DestinationDetailViewModel.ARG_DESTINATION_ID to "volcan")),
        destinationRepository = FakeDestinationRepository(listOf(destination())),
        preferencesRepository = FakePreferencesRepository(),
        communityRepository = community,
        guideRepository = FakeGuideRepository(guides),
        referenceRouteRepository = FakeReferenceRouteRepository(),
        locationSource = { location },
        authorName = { "Lázaro" },
    )

    private fun guide(id: String, name: String): LocalGuide = LocalGuide(
        id = id,
        destinationId = "volcan",
        destinationName = "Volcán Barú",
        province = "Chiriquí",
        name = name,
        headline = "Guía certificado de montaña",
        languages = listOf(GuideLanguage.SPANISH),
        rateUsdCents = 2_500,
        verified = true,
        whatsappNumber = "+50760000000",
    )

    private fun destination(): Destination = Destination(
        id = "volcan",
        name = "Volcán Barú",
        province = "Chiriquí",
        ecosystem = Ecosystem.MOUNTAIN,
        summary = "Resumen",
        description = "Descripción",
        accessNotes = "4x4",
        parking = GeoPoint(9.0, -79.5),
        attraction = GeoPoint(9.0, -79.5),
        heroImageUrl = "",
        walkDistanceMeters = 1000,
        walkMinutes = 60,
        elevationGainMeters = 500,
        recommendedVehicle = VehicleType.FOUR_BY_FOUR,
        vehicleAccess = emptyMap(),
        averageRating = 4.0,
        reviewCount = 0,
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

    private class FakePreferencesRepository : PreferencesRepository {
        override val preferences: Flow<UserPreferences> = flowOf(UserPreferences())
        override val affinity = flowOf(com.panamatrip.app.domain.affinity.AffinitySnapshot())
        override suspend fun setPreferredVehicle(vehicle: VehicleType?) = Unit
        override suspend fun setActiveRoute(destinationId: String?) = Unit
        override suspend fun recordLike(destination: Destination) = Unit
        override suspend fun recordSave(destination: Destination) = Unit
        override suspend fun recordView(destination: Destination) = Unit
    }

    data class RecordedAccessReport(
        val vehiclePassed: VehicleType?,
        val comment: String?,
        val authorName: String,
    )

    private class FakeGuideRepository(
        guidesByDestination: Map<String, List<LocalGuide>>,
    ) : GuideRepository {
        private val guides = MutableStateFlow(guidesByDestination)

        override fun observeGuides(): Flow<List<LocalGuide>> =
            guides.map { rows -> rows.values.flatten() }

        override fun observeGuidesFor(destinationId: String): Flow<List<LocalGuide>> =
            guides.map { rows -> rows[destinationId].orEmpty() }
    }

    /** Sin rutas sembradas: el mapa del detalle arranca vacío en los tests. */
    private class FakeReferenceRouteRepository : ReferenceRouteRepository {
        override fun observeRoutes(destinationId: String): Flow<List<ReferenceRoute>> =
            flowOf(emptyList())

        override suspend fun save(
            name: String,
            destinationId: String,
            points: List<Pair<Double, Double>>,
        ) = Unit

        override suspend fun deleteRoute(routeId: Long) = Unit
    }

    private class FakeCommunityRepository : CommunityRepository {
        val accessReports = mutableListOf<RecordedAccessReport>()
        val signalReports = mutableMapOf<Carrier, SignalLevel>()

        override fun observePosts(): Flow<List<CommunityPost>> = flowOf(emptyList())
        override fun observeComments(postId: String, authorName: String): Flow<List<PostComment>> = flowOf(emptyList())
        override suspend fun toggleLike(postId: String) = Unit
        override suspend fun addComment(
            postId: String,
            body: String,
            terrainStatus: TerrainStatus?,
            authorName: String,
        ) = Unit

        override suspend fun publishPost(post: NewCommunityPost) = Unit

        override suspend fun submitAccessReport(
            destinationId: String,
            vehiclePassed: VehicleType?,
            comment: String?,
            authorName: String,
        ) {
            accessReports += RecordedAccessReport(vehiclePassed, comment, authorName)
        }

        override suspend fun submitSignalReport(
            destinationId: String,
            carrier: Carrier,
            level: SignalLevel,
            authorName: String,
        ) {
            signalReports[carrier] = level
        }
    }
}
