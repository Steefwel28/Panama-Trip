package com.panamatrip.app.features.profile.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.data.photo.PreparedPhoto
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.TrackStatus
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.passport.BadgeAchievement
import com.panamatrip.app.domain.passport.HikeEvidence
import com.panamatrip.app.domain.passport.PassportEvaluator
import com.panamatrip.app.domain.profile.OdometerComparator
import com.panamatrip.app.domain.repository.BadgeRepository
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.LocalDataWiper
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.TrackRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    private val communityRepository: CommunityRepository,
    private val trackRepository: TrackRepository,
    private val preferencesRepository: PreferencesRepository,
    private val destinationRepository: DestinationRepository,
    private val badgeRepository: BadgeRepository,
    private val localDataWiper: com.panamatrip.app.domain.repository.LocalDataWiper,
    /** Comprime la imagen elegida a almacenamiento interno; inyectable para tests. */
    private val photoPreparer: suspend (Uri) -> PreparedPhoto,
    private val guestAuthorName: String,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(ProfileTab.POSTS)
    private val retryTrigger = MutableStateFlow(0)

    init {
        // Re-siembra idempotente: el conteo de insignias siempre refleja el historial real.
        viewModelScope.launch {
            runCatching { badgeRepository.syncFromHistory() }
        }
    }

    val state: StateFlow<ProfileUiState> = retryTrigger.flatMapLatest {
        val flow: kotlinx.coroutines.flow.Flow<ProfileUiState> = combine(
            combine(
                communityRepository.observePosts(),
                trackRepository.observeTracks(),
                preferencesRepository.preferences,
                selectedTab,
                destinationRepository.observeDestinations(),
            ) { posts, tracks, preferences, tab, destinations ->
                ProfileContext(posts, tracks, preferences, tab, destinations)
            },
            badgeRepository.observeBadges(),
        ) { (posts, tracks, preferences, tab, destinations), badges ->
            val completed = tracks.filter { it.status == TrackStatus.COMPLETED }
            // Los tracks históricos sin evidencia de velocidad cuentan su
            // distancia completa: no se infla ni se borra el historial.
            val odometerMeters = completed.sumOf { track ->
                if (track.evidenceAvailable) {
                    track.validWalkingDistanceMeters
                } else {
                    track.distanceMeters
                }
            }
            val provinceById = destinations.associate { it.id to it.province }
            val hikes = completed.map { track ->
                HikeEvidence(
                    province = track.destinationId?.let(provinceById::get),
                    startedAtEpochMillis = track.startedAtEpochMillis,
                    elevationGainMeters = track.elevationGainMeters,
                )
            }
            val passport = PassportEvaluator.evaluate(hikes, odometerMeters)
            val odometerKm = odometerMeters / METERS_PER_KILOMETER
            ProfileUiState.Content(
                stats = ExpeditionStats(
                    totalMeters = completed.sumOf { it.distanceMeters },
                    elevationGainMeters = completed.sumOf { it.elevationGainMeters },
                    completedRoutes = completed.size,
                ),
                tab = tab,
                posts = posts
                    .filter { it.authorName == guestAuthorName }
                    .sortedByDescending { it.createdAt },
                routes = completed.map { track ->
                    ProfileRouteUi(
                        id = track.id,
                        name = track.destinationName.orEmpty(),
                        distanceMeters = track.distanceMeters,
                        elevationGainMeters = track.elevationGainMeters,
                        averageSpeedKmh = track.averageSpeedKmh,
                        finishedAtEpochMillis = track.finishedAtEpochMillis,
                    )
                },
                likes = posts.filter { it.isLiked }.sortedByDescending { it.createdAt },
                preferredVehicle = preferences.preferredVehicle,
                preferredFuelType = preferences.preferredFuelType,
                cashAlertsEnabled = preferences.cashAlertsEnabled,
                guestMode = preferences.guestMode,
                userName = preferences.userName,
                userHandle = preferences.userHandle,
                userBio = preferences.userBio,
                avatarPath = preferences.avatarPath,
                bannerPath = preferences.bannerPath,
                odometerMeters = odometerMeters,
                odometerTier = OdometerComparator.tierFor(odometerKm),
                metersToNextTier = OdometerComparator.metersToNextTier(odometerKm),
                ecosystems = ecosystemShares(preferences.affinity.ecosystemScores),
                badges = badges.sortedByDescending { it.lastEarnedEpochMillis },
                passport = PassportUi(
                    unlockedRegionCodes = passport.unlockedRegionCodes,
                    badges = passport.badges,
                    unlockedRegions = passport.unlockedRegions,
                    totalRegions = passport.totalRegions,
                ),
            )
        }
        flow.catch { emit(ProfileUiState.Error(UiError.DATABASE)) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ProfileUiState.Loading,
    )

    fun selectTab(tab: ProfileTab) {
        selectedTab.value = tab
    }

    fun setPreferredVehicle(vehicle: VehicleType) {
        viewModelScope.launch {
            runCatching { preferencesRepository.setPreferredVehicle(vehicle) }
        }
    }

    fun setCashAlerts(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { preferencesRepository.setCashAlertsEnabled(enabled) }
        }
    }

    fun setPreferredFuelType(fuelType: FuelType) {
        viewModelScope.launch {
            runCatching { preferencesRepository.setPreferredFuelType(fuelType) }
        }
    }

    /** Apaga las etiquetas «Nuevo» cuando el usuario cierra la vitrina. */
    fun onBadgesReviewed() {
        viewModelScope.launch {
            runCatching { badgeRepository.clearNewFlags() }
        }
    }

    /** Borrado total de fábrica: Room + DataStore + medios; vuelve al onboarding. */
    fun wipeAllData() {
        viewModelScope.launch {
            runCatching { localDataWiper.wipeAll() }
        }
    }

    /** Copia la imagen al almacenamiento interno y la fija como avatar. */
    fun setAvatar(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val prepared = photoPreparer(uri)
                preferencesRepository.setAvatarPath(prepared.fileUri)
            }
        }
    }

    /** Copia la imagen al almacenamiento interno y la fija como portada. */
    fun setBanner(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val prepared = photoPreparer(uri)
                preferencesRepository.setBannerPath(prepared.fileUri)
            }
        }
    }

    fun toggleLike(post: CommunityPost) {
        viewModelScope.launch {
            runCatching {
                communityRepository.toggleLike(post.id)
                if (!post.isLiked) preferencesRepository.recordLike(post.destination)
            }
        }
    }

    fun retry() {
        retryTrigger.value += 1
    }

    /** Reparte la afinidad por ecosistema en porciones que suman 1.0. */
    private fun ecosystemShares(scores: Map<String, Double>): List<EcosystemShareUi> {
        val ranked = scores.entries
            .mapNotNull { (key, score) ->
                val ecosystem = Ecosystem.entries.firstOrNull { it.name == key }
                if (ecosystem == null || score <= 0.0) null else ecosystem to score
            }
            .sortedByDescending { (_, score) -> score }
            .take(MAX_ECOSYSTEM_SLICES)
        val total = ranked.sumOf { (_, score) -> score }
        if (total <= 0.0) return emptyList()
        return ranked.map { (ecosystem, score) ->
            EcosystemShareUi(ecosystem = ecosystem, share = (score / total).toFloat())
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L
        private const val METERS_PER_KILOMETER = 1_000.0
        private const val MAX_ECOSYSTEM_SLICES = 4

        /** Agrupa los 5 flujos base para poder combinarlos con el de insignias. */
        private data class ProfileContext(
            val posts: List<CommunityPost>,
            val tracks: List<com.panamatrip.app.domain.model.RecordedTrack>,
            val preferences: com.panamatrip.app.core.datastore.UserPreferences,
            val tab: ProfileTab,
            val destinations: List<com.panamatrip.app.domain.model.Destination>,
        )

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ProfileViewModel(
                    communityRepository = container.communityRepository,
                    trackRepository = container.trackRepository,
                    preferencesRepository = container.preferencesRepository,
                    destinationRepository = container.destinationRepository,
                    badgeRepository = container.badgeRepository,
                    localDataWiper = container.localDataWiper,
                    photoPreparer = { uri -> container.photoInspector.preparePhoto(uri) },
                    guestAuthorName = container.guestAuthorName,
                )
            }
        }
    }
}
