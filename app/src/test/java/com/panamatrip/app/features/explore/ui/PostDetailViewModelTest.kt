package com.panamatrip.app.features.explore.ui

import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.core.testing.MainDispatcherRule
import com.panamatrip.app.data.track.LoadedDestinationTrails
import com.panamatrip.app.domain.affinity.AffinitySnapshot
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.DestinationReview
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.NewCommunityPost
import com.panamatrip.app.domain.model.PostComment
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.model.TerrainStatus
import com.panamatrip.app.domain.model.TrackPoint
import com.panamatrip.app.domain.model.TrackProgress
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.ExportFormat
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.TrackRepository
import com.panamatrip.app.domain.track.CuratedTrailCatalog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class PostDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `state exposes the post with the local user rating`() = runTest {
        val viewModel = createViewModel()

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect {}
        }

        val state = viewModel.state.value as PostDetailViewModel.UiState.Content

        assertEquals("Ana", state.post.authorName)
        assertEquals(4, state.myRating)
    }

    @Test
    fun `missing post surfaces Missing instead of blank content`() = runTest {
        val viewModel = createViewModel(community = FakeCommunityRepository(initial = emptyList()))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect {}
        }

        val state = viewModel.state.value

        assertTrue(state is PostDetailViewModel.UiState.Missing)
    }

    @Test
    fun `linked track id resolves recorded GPX track and points`() = runTest {
        val linkedPost = POST.copy(linkedTrackId = TRACK_ID)
        val recorded = RecordedTrack(
            id = TRACK_ID,
            destinationId = DESTINATION_ID,
            destinationName = "La Yeguada · Cumbre",
            startedAtEpochMillis = 1_700_000_000_000L,
            finishedAtEpochMillis = 1_700_003_600_000L,
            distanceMeters = 4_850,
            activeDurationMillis = 3_600_000L,
            averageSpeedKmh = 4.85,
            elevationGainMeters = 420,
            pointCount = 3,
        )
        val trackPoints = listOf(
            TrackPoint(GeoPoint(8.500, -80.900), 600.0, 5f, 1_000L, 0L, sequence = 0),
            TrackPoint(GeoPoint(8.505, -80.905), 710.0, 5f, 2_000L, 1_000L, sequence = 1),
            TrackPoint(GeoPoint(8.512, -80.912), 1020.0, 5f, 3_000L, 2_000L, sequence = 2),
        )
        val viewModel = createViewModel(
            community = FakeCommunityRepository(listOf(linkedPost)),
            tracks = FakeTrackRepository(
                tracks = listOf(recorded),
                pointsByTrackId = mapOf(TRACK_ID to trackPoints),
            ),
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect {}
        }

        val state = viewModel.state.value as PostDetailViewModel.UiState.Content
        val summary = state.routeSummary as PostRouteSummary.GpxTrack
        assertEquals(PostRouteSource.RECORDED_TRACK, summary.source)
        assertEquals(TRACK_ID, summary.track.id)
        assertEquals(3, summary.path.size)
        assertEquals(3, summary.track.points.size)
        assertEquals(4_850, summary.distanceMeters)
        assertEquals(420, summary.elevationGainMeters)
    }

    @Test
    fun `destination with curated GPX resolves curated route summary`() = runTest {
        val silampaPost = POST.copy(
            destination = POST.destination.copy(
                id = CuratedTrailCatalog.LA_SILAMPA_ID,
                name = "La Silampa",
            ),
            linkedTrackId = null,
        )
        val viewModel = createViewModel(
            community = FakeCommunityRepository(listOf(silampaPost)),
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect {}
        }

        val state = viewModel.state.value as PostDetailViewModel.UiState.Content
        val summary = state.routeSummary as PostRouteSummary.GpxTrack
        assertEquals(PostRouteSource.CURATED_GPX, summary.source)
        assertEquals(CuratedTrailCatalog.laSilampaOutbound.distanceMeters, summary.distanceMeters)
        assertEquals(CuratedTrailCatalog.laSilampaOutbound.elevationGainMeters, summary.elevationGainMeters)
        assertTrue(summary.path.size >= 2)
        assertNotNull(summary.cubittMetrics)
    }

    @Test
    fun `post without GPX keeps destination parking to attraction reference path`() = runTest {
        val viewModel = createViewModel()

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect {}
        }

        val state = viewModel.state.value as PostDetailViewModel.UiState.Content
        val summary = state.routeSummary as PostRouteSummary.NoGpx
        assertEquals(listOf(POST.destination.parking, POST.destination.attraction), summary.referencePath)
        assertEquals(POST.walkDistanceMeters, summary.distanceMeters)
        assertEquals(POST.destination.elevationGainMeters, summary.elevationGainMeters)
    }

    @Test
    fun `post without GPX and identical coordinates yields clean empty fallback`() = runTest {
        val samePoint = GeoPoint(latitude = 8.5, longitude = -80.9)
        val postWithoutCoords = POST.copy(
            destination = POST.destination.copy(parking = samePoint, attraction = samePoint),
            linkedTrackId = "deleted-track-id",
        )
        val viewModel = createViewModel(
            community = FakeCommunityRepository(listOf(postWithoutCoords)),
            tracks = FakeTrackRepository(),
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect {}
        }

        val state = viewModel.state.value as PostDetailViewModel.UiState.Content
        val summary = state.routeSummary as PostRouteSummary.NoGpx
        assertTrue(summary.referencePath.isEmpty())
    }

    @Test
    fun `rate upserts the destination review with the guest identity`() = runTest {
        val destinations = FakeDestinationRepository()
        val viewModel = createViewModel(destinations = destinations)

        viewModel.rate(POST, 5)

        assertEquals(5, destinations.rated.single().rating)
        assertEquals(GUEST_NAME, destinations.rated.single().authorName)
        assertEquals(GUEST_ROLE, destinations.rated.single().authorRole)
        assertEquals(DESTINATION_ID, destinations.rated.single().destinationId)
    }

    @Test
    fun `rating outside 1 to 5 never reaches the repository`() = runTest {
        val destinations = FakeDestinationRepository()
        val viewModel = createViewModel(destinations = destinations)

        viewModel.rate(POST, 0)
        viewModel.rate(POST, 6)

        assertTrue(destinations.rated.isEmpty())
    }

    @Test
    fun `simplifyTraceForPreview preserva extremos y curvatura sin exceder limite`() {
        val dense = (0..180).map { i ->
            val t = i / 180.0
            GeoPoint(
                latitude = 8.47 - t * 0.01 + kotlin.math.sin(t * Math.PI * 2.0) * 0.0025,
                longitude = -80.90 - t * 0.02,
            )
        }
        val simplified = simplifyTraceForPreview(dense, maxPoints = 48)
        assertEquals(dense.first(), simplified.first())
        assertEquals(dense.last(), simplified.last())
        assertTrue("Debe mantenerse <= 48 puntos (${simplified.size})", simplified.size in 8..48)

        val projected = projectFeedTrace(simplified, width = 264f, height = 168f)
        assertEquals(simplified.size, projected.size)
        assertTrue(projected.all { it.x in 0f..264f && it.y in 0f..168f })
    }

    @Test
    fun `submitComment sends the trimmed body with the guest author`() = runTest {
        val community = FakeCommunityRepository(initial = listOf(POST))
        val viewModel = createViewModel(community = community)

        viewModel.submitComment("  Vía despejada hoy  ", TerrainStatus.ROAD_CLEAR)

        val comment = community.comments.single()
        assertEquals(POST_ID, comment.postId)
        assertEquals("Vía despejada hoy", comment.body)
        assertEquals(GUEST_NAME, comment.authorName)
        assertEquals(TerrainStatus.ROAD_CLEAR, comment.terrainStatus)
    }

    private fun createViewModel(
        community: FakeCommunityRepository = FakeCommunityRepository(listOf(POST)),
        destinations: FakeDestinationRepository = FakeDestinationRepository(),
        tracks: TrackRepository = FakeTrackRepository(),
        loadDestinationTrails: suspend (String) -> LoadedDestinationTrails? = { null },
    ): PostDetailViewModel = PostDetailViewModel(
        postId = POST_ID,
        communityRepository = community,
        destinationRepository = destinations,
        preferencesRepository = FakePreferencesRepository(),
        guestAuthorName = GUEST_NAME,
        guestAuthorRole = GUEST_ROLE,
        trackRepository = tracks,
        loadDestinationTrails = loadDestinationTrails,
    )

    private class FakeTrackRepository(
        private val tracks: List<RecordedTrack> = emptyList(),
        private val pointsByTrackId: Map<String, List<TrackPoint>> = emptyMap(),
    ) : TrackRepository {
        override fun observeTracks(): Flow<List<RecordedTrack>> = flowOf(tracks)

        override fun observeTrackPoints(trackId: String): Flow<List<TrackPoint>> =
            flowOf(pointsByTrackId[trackId].orEmpty())

        override suspend fun save(track: RecordedTrack) = Unit
        override suspend fun startTrack(track: RecordedTrack) = Unit
        override suspend fun persistBatch(
            trackId: String,
            points: List<TrackPoint>,
            progress: TrackProgress,
        ) = Unit
        override suspend fun updateProgress(trackId: String, progress: TrackProgress) = Unit
        override suspend fun findResumable(): List<RecordedTrack> = emptyList()
        override suspend fun discard(trackId: String) = Unit
        override suspend fun exportTrack(trackId: String, format: ExportFormat): File =
            throw UnsupportedOperationException()
    }

    private class FakeCommunityRepository(
        initial: List<CommunityPost>,
    ) : CommunityRepository {
        private val state = MutableStateFlow(initial)
        val comments = mutableListOf<FakeComment>()

        override fun observePosts(): Flow<List<CommunityPost>> = state

        override fun observeComments(postId: String, authorName: String): Flow<List<PostComment>> =
            state.map { posts ->
                posts.filter { it.id == postId }.map { post ->
                    PostComment(
                        id = "comment-${post.id}",
                        authorName = post.authorName,
                        body = "Cuerpo",
                        terrainStatus = null,
                        createdAt = 0L,
                    )
                }
            }

        override suspend fun toggleLike(postId: String) = Unit

        override suspend fun addComment(
            postId: String,
            body: String,
            terrainStatus: TerrainStatus?,
            authorName: String,
        ) {
            comments += FakeComment(postId, body, terrainStatus, authorName)
        }

        override suspend fun publishPost(post: NewCommunityPost) = Unit
    }

    private data class FakeComment(
        val postId: String,
        val body: String,
        val terrainStatus: TerrainStatus?,
        val authorName: String,
    )

    private class FakeDestinationRepository : DestinationRepository {
        val rated = mutableListOf<FakeRating>()

        override fun observeDestinations(): Flow<List<Destination>> = flowOf(emptyList())

        override fun observeDestination(id: String): Flow<Destination?> = flowOf(null)

        override fun observeReviews(destinationId: String): Flow<List<DestinationReview>> =
            flowOf(
                listOf(
                    DestinationReview(
                        id = "review-1",
                        authorName = GUEST_NAME,
                        authorRole = GUEST_ROLE,
                        rating = 4,
                        body = "",
                        visitLabel = "12/2026",
                    ),
                ),
            )

        override suspend fun rateDestination(
            destinationId: String,
            rating: Int,
            authorName: String,
            authorRole: String,
        ) {
            rated += FakeRating(destinationId, rating, authorName, authorRole)
        }
    }

    private data class FakeRating(
        val destinationId: String,
        val rating: Int,
        val authorName: String,
        val authorRole: String,
    )

    private class FakePreferencesRepository : PreferencesRepository {
        private val state = MutableStateFlow(UserPreferences())

        override val preferences: Flow<UserPreferences> = state
        override val affinity: Flow<AffinitySnapshot> = state.map { it.affinity }

        override suspend fun setPreferredVehicle(vehicle: VehicleType?) = Unit

        override suspend fun setActiveRoute(destinationId: String?) = Unit

        override suspend fun recordLike(destination: Destination) = Unit
        override suspend fun recordSave(destination: Destination) = Unit
        override suspend fun recordView(destination: Destination) = Unit
    }

    private companion object {
        const val POST_ID = "post-1"
        const val DESTINATION_ID = "destination-1"
        const val TRACK_ID = "track-recorded-1"
        const val GUEST_NAME = "Invitado"
        const val GUEST_ROLE = "Explorador local"

        val POST = CommunityPost(
            id = POST_ID,
            destination = Destination(
                id = DESTINATION_ID,
                name = "La Yeguada",
                province = "Veraguas",
                ecosystem = Ecosystem.CLOUD_FOREST,
                summary = "Resumen",
                description = "Descripción",
                accessNotes = "Notas",
                parking = GeoPoint(latitude = 8.5, longitude = -80.9),
                attraction = GeoPoint(latitude = 8.51, longitude = -80.91),
                heroImageUrl = "",
                walkDistanceMeters = 1200,
                walkMinutes = 35,
                elevationGainMeters = 300,
                recommendedVehicle = VehicleType.SUV,
                vehicleAccess = emptyMap(),
                averageRating = 4.5,
                reviewCount = 12,
                featuredOrder = 0,
            ),
            authorName = "Ana",
            authorRole = "Guía local",
            authorInitials = "AN",
            caption = "Ruta verificada",
            imageUrl = "",
            visitedYear = 2026,
            visitedMonth = 1,
            vehicleUsed = VehicleType.SUV,
            walkDistanceMeters = 1200,
            walkMinutes = 35,
            activityTag = null,
            likeCount = 0,
            isLiked = false,
            commentCount = 0,
            savedCollectionIds = emptySet(),
            createdAt = 0L,
        )
    }
}
