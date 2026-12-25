package com.panamatrip.app.features.search.ui

import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.core.testing.MainDispatcherRule
import com.panamatrip.app.domain.affinity.AffinitySnapshot
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.DestinationReview
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.NewCommunityPost
import com.panamatrip.app.domain.model.PostComment
import com.panamatrip.app.domain.model.TerrainStatus
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.search.SearchFilter
import com.panamatrip.app.domain.social.SocialFeedFilter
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `lupa en reposo muestra solo cuentas que no sigue y respeta bloqueos`() = runTest {
        val preferences = FakePreferencesRepository(
            UserPreferences(
                userName = "Lázaro",
                followedAuthors = setOf("Ana"),
                blockedAuthors = setOf("Carlos"),
            ),
        )
        val viewModel = createViewModel(preferences = preferences)
        startCollecting(viewModel)
        advanceUntilIdle()

        val discover = viewModel.state.value as SearchUiState.Discover
        assertEquals(listOf("Mariela"), discover.suggestedAuthors.map { it.name })
        assertEquals(listOf("post-mariela"), discover.posts.map { it.post.id })
        assertTrue(discover.posts.single().trackPath.size >= 2)

        // Al seguir a Mariela, desaparece de sugerencias de no seguidos.
        viewModel.toggleFollowAuthor("Mariela")
        advanceUntilIdle()

        val afterFollow = viewModel.state.value as SearchUiState.Discover
        assertTrue(afterFollow.suggestedAuthors.isEmpty())
        assertTrue(afterFollow.posts.isEmpty())
    }

    @Test
    fun `buscar con filtro Hashtags sin tildes encuentra posts y oculta bloqueados`() = runTest {
        val preferences = FakePreferencesRepository(
            UserPreferences(blockedAuthors = setOf("Carlos")),
        )
        val viewModel = createViewModel(preferences = preferences)
        startCollecting(viewModel)
        advanceUntilIdle()

        viewModel.selectFilter(SearchFilter.HASHTAGS)
        viewModel.updateQuery("cocle")
        advanceUntilIdle()

        val results = viewModel.state.value as SearchUiState.Results
        assertEquals(SearchFilter.HASHTAGS, results.filter)
        assertEquals(listOf("#Coclé"), results.results.hashtags.map { it.tag })
        assertEquals(listOf("post-mariela"), results.postItems.map { it.post.id })
    }

    private fun TestScope.startCollecting(viewModel: SearchViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect {}
        }
    }

    private fun createViewModel(
        preferences: FakePreferencesRepository,
    ): SearchViewModel {
        val dest = destination("la-silampa")
        val posts = listOf(
            post("post-own", dest, authorName = "Lázaro", caption = "Mi ruta #Veraguas", createdAt = 4L),
            post("post-ana", dest, authorName = "Ana", caption = "Sendero #Panamá", createdAt = 3L),
            post("post-carlos", dest, authorName = "Carlos", caption = "Bloqueado #Coclé", createdAt = 2L),
            post("post-mariela", dest, authorName = "Mariela", caption = "Poza increíble #Coclé", createdAt = 1L),
        )
        return SearchViewModel(
            destinationRepository = FakeDestinationRepository(listOf(dest)),
            communityRepository = FakeCommunityRepository(posts),
            preferencesRepository = preferences,
            queryDebounceMillis = 0L,
        )
    }

    private fun destination(id: String): Destination = Destination(
        id = id,
        name = "La Silampa",
        province = "Veraguas",
        ecosystem = Ecosystem.WATERFALL,
        summary = "Poza",
        description = "Descripción",
        accessNotes = "4x4",
        parking = GeoPoint(8.4712, -80.9001),
        attraction = GeoPoint(8.4750, -80.9050),
        heroImageUrl = "",
        walkDistanceMeters = 3200,
        walkMinutes = 75,
        elevationGainMeters = 280,
        recommendedVehicle = VehicleType.FOUR_BY_FOUR,
        vehicleAccess = emptyMap(),
        averageRating = 4.8,
        reviewCount = 4,
        featuredOrder = 1,
    )

    private fun post(
        id: String,
        destination: Destination,
        authorName: String,
        caption: String,
        createdAt: Long,
    ): CommunityPost = CommunityPost(
        id = id,
        destination = destination,
        authorName = authorName,
        authorRole = "Explorador",
        authorInitials = authorName.take(2).uppercase(),
        caption = caption,
        imageUrl = "",
        visitedYear = 2026,
        visitedMonth = 12,
        vehicleUsed = VehicleType.FOUR_BY_FOUR,
        walkDistanceMeters = 3200,
        walkMinutes = 75,
        activityTag = null,
        likeCount = 0,
        isLiked = false,
        commentCount = 0,
        savedCollectionIds = emptySet(),
        createdAt = createdAt,
    )

    private class FakeDestinationRepository(
        destinations: List<Destination>,
    ) : DestinationRepository {
        private val state = MutableStateFlow(destinations)
        override fun observeDestinations(): Flow<List<Destination>> = state
        override fun observeDestination(id: String): Flow<Destination?> =
            state.map { list -> list.firstOrNull { it.id == id } }
        override fun observeReviews(destinationId: String): Flow<List<DestinationReview>> = flowOf(emptyList())
    }

    private class FakeCommunityRepository(
        posts: List<CommunityPost>,
    ) : CommunityRepository {
        private val state = MutableStateFlow(posts)
        override fun observePosts(): Flow<List<CommunityPost>> = state
        override fun observeComments(postId: String, authorName: String): Flow<List<PostComment>> = flowOf(emptyList())
        override suspend fun toggleLike(postId: String) = Unit
        override suspend fun addComment(postId: String, body: String, terrainStatus: TerrainStatus?, authorName: String) = Unit
        override suspend fun publishPost(post: NewCommunityPost) = Unit
    }

    private class FakePreferencesRepository(
        initial: UserPreferences,
    ) : PreferencesRepository {
        private val state = MutableStateFlow(initial)
        override val preferences: Flow<UserPreferences> = state
        override val affinity: Flow<AffinitySnapshot> = state.map { it.affinity }
        override suspend fun setPreferredVehicle(vehicle: VehicleType?) = Unit
        override suspend fun setActiveRoute(destinationId: String?) = Unit
        override suspend fun recordLike(destination: Destination) = Unit
        override suspend fun recordSave(destination: Destination) = Unit
        override suspend fun recordView(destination: Destination) = Unit
        override suspend fun toggleFollowAuthor(authorName: String) {
            val key = SocialFeedFilter.normalizeAuthorKey(authorName)
            state.update { prefs ->
                val exists = prefs.followedAuthors.any { SocialFeedFilter.normalizeAuthorKey(it) == key }
                val updated = if (exists) {
                    prefs.followedAuthors.filterNot { SocialFeedFilter.normalizeAuthorKey(it) == key }.toSet()
                } else {
                    prefs.followedAuthors + authorName
                }
                prefs.copy(followedAuthors = updated)
            }
        }
        override suspend fun blockAuthor(authorName: String) {
            state.update { it.copy(blockedAuthors = it.blockedAuthors + authorName) }
        }
    }
}
