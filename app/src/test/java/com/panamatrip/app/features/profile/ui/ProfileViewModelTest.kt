package com.panamatrip.app.features.profile.ui

import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.core.testing.MainDispatcherRule
import com.panamatrip.app.domain.affinity.AffinitySnapshot
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.passport.BadgeAchievement
import com.panamatrip.app.domain.repository.BadgeRepository
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.LocalDataWiper
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.TrackRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `borrado total de datos locales pasa por el wiper una sola vez`() = runTest {
        val wiper = FakeLocalDataWiper()
        val viewModel = createViewModel(wiper = wiper)

        viewModel.wipeAllData()
        advanceUntilIdle()

        assertEquals(1, wiper.wipeCalls)
    }

    @Test
    fun `revisar la vitrina apaga las etiquetas de novedad`() = runTest {
        val badges = FakeBadgeRepository()
        val viewModel = createViewModel(badges = badges)

        viewModel.onBadgesReviewed()
        advanceUntilIdle()

        assertEquals(1, badges.clearNewFlagsCalls)
    }

    @Test
    fun `las insignias llegan ordenadas por fecha de ultima captura`() = runTest {
        val badges = FakeBadgeRepository(
            achievements = listOf(
                BadgeAchievement("PA-CHI", count = 3, lastEarnedEpochMillis = 100L),
                BadgeAchievement("FIRST_STEP", count = 1, lastEarnedEpochMillis = 900L),
            ),
        )
        val viewModel = createViewModel(badges = badges)
        val job = launchCollecting(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as ProfileUiState.Content
        assertEquals("FIRST_STEP", content.badges.first().badgeId)
        assertEquals(2, content.badges.size)

        job.cancel()
    }

    @Test
    fun `el combustible predeterminado se refleja en el estado del perfil`() = runTest {
        val preferences = FakePreferencesRepository(
            UserPreferences(preferredFuelType = com.panamatrip.app.domain.logistics.FuelType.GASOLINE_91),
        )
        val viewModel = createViewModel(preferences = preferences)
        val job = launchCollecting(viewModel)
        advanceUntilIdle()

        val content = viewModel.state.value as ProfileUiState.Content
        assertEquals(com.panamatrip.app.domain.logistics.FuelType.GASOLINE_91, content.preferredFuelType)

        job.cancel()
    }

    private fun kotlinx.coroutines.test.TestScope.launchCollecting(viewModel: ProfileViewModel) =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect {}
        }

    private fun createViewModel(
        preferences: FakePreferencesRepository = FakePreferencesRepository(),
        badges: FakeBadgeRepository = FakeBadgeRepository(),
        wiper: FakeLocalDataWiper = FakeLocalDataWiper(),
    ): ProfileViewModel = ProfileViewModel(
        communityRepository = FakeCommunityRepository(),
        trackRepository = FakeTrackRepository(),
        preferencesRepository = preferences,
        destinationRepository = FakeDestinationRepository(),
        badgeRepository = badges,
        localDataWiper = wiper,
        imageCropper = { _, _, _ -> error("No se usa en esta prueba") },
        guestAuthorName = "Invitado",
    )

    private class FakeCommunityRepository : CommunityRepository {
        override fun observePosts(): Flow<List<com.panamatrip.app.domain.model.CommunityPost>> = flowOf(emptyList())
        override fun observeComments(postId: String): Flow<List<com.panamatrip.app.domain.model.PostComment>> = flowOf(emptyList())
        override suspend fun toggleLike(postId: String) = Unit
        override suspend fun addComment(
            postId: String,
            body: String,
            terrainStatus: com.panamatrip.app.domain.model.TerrainStatus?,
            authorName: String,
        ) = Unit

        override suspend fun publishPost(post: com.panamatrip.app.domain.model.NewCommunityPost) = Unit
    }

    private class FakeTrackRepository : TrackRepository {
        override fun observeTracks(): Flow<List<com.panamatrip.app.domain.model.RecordedTrack>> = flowOf(emptyList())
        override fun observeTrackPoints(trackId: String): Flow<List<com.panamatrip.app.domain.model.TrackPoint>> = flowOf(emptyList())
        override suspend fun save(track: com.panamatrip.app.domain.model.RecordedTrack) = Unit
        override suspend fun startTrack(track: com.panamatrip.app.domain.model.RecordedTrack) = Unit
        override suspend fun persistBatch(
            trackId: String,
            points: List<com.panamatrip.app.domain.model.TrackPoint>,
            progress: com.panamatrip.app.domain.model.TrackProgress,
        ) = Unit

        override suspend fun updateProgress(
            trackId: String,
            progress: com.panamatrip.app.domain.model.TrackProgress,
        ) = Unit

        override suspend fun findResumable(): List<com.panamatrip.app.domain.model.RecordedTrack> = emptyList()
        override suspend fun discard(trackId: String) = Unit
    }

    private class FakeDestinationRepository : DestinationRepository {
        override fun observeDestinations(): Flow<List<Destination>> = flowOf(emptyList())
        override fun observeDestination(id: String): Flow<Destination?> = flowOf(null)
        override fun observeReviews(destinationId: String): Flow<List<com.panamatrip.app.domain.model.DestinationReview>> =
            flowOf(emptyList())
    }

    private class FakePreferencesRepository(
        initial: UserPreferences = UserPreferences(),
    ) : PreferencesRepository {
        private val state = MutableStateFlow(initial)
        override val preferences: Flow<UserPreferences> = state
        override val affinity: Flow<AffinitySnapshot> = flowOf(AffinitySnapshot())
        override suspend fun setPreferredVehicle(vehicle: VehicleType?) = Unit
        override suspend fun setActiveRoute(destinationId: String?) = Unit
        override suspend fun recordLike(destination: Destination) = Unit
        override suspend fun recordSave(destination: Destination) = Unit
        override suspend fun recordView(destination: Destination) = Unit
    }

    private class FakeBadgeRepository(
        achievements: List<BadgeAchievement> = emptyList(),
    ) : BadgeRepository {
        private val state: StateFlow<List<BadgeAchievement>> = MutableStateFlow(achievements)
        var syncCalls = 0
        var clearNewFlagsCalls = 0

        override fun observeBadges(): Flow<List<BadgeAchievement>> = state
        override suspend fun syncFromHistory() {
            syncCalls += 1
        }

        override suspend fun clearNewFlags() {
            clearNewFlagsCalls += 1
        }
    }

    private class FakeLocalDataWiper : LocalDataWiper {
        var wipeCalls = 0
        override suspend fun wipeAll(): Boolean {
            wipeCalls += 1
            return true
        }
    }
}
