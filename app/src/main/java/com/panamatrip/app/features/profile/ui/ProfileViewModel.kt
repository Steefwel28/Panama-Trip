package com.panamatrip.app.features.profile.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.data.photo.ImageCropper
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.TrackStatus
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.passport.BadgeAchievement
import com.panamatrip.app.domain.passport.HikeEvidence
import com.panamatrip.app.domain.passport.PassportEvaluator
import com.panamatrip.app.domain.profile.EmergencyProfile
import com.panamatrip.app.domain.profile.HeightUnit
import com.panamatrip.app.domain.profile.IdentityValidator
import com.panamatrip.app.domain.profile.BloodType
import com.panamatrip.app.domain.profile.OdometerComparator
import com.panamatrip.app.domain.profile.UserGender
import com.panamatrip.app.domain.profile.WeightUnit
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    private val communityRepository: CommunityRepository,
    private val trackRepository: TrackRepository,
    private val preferencesRepository: PreferencesRepository,
    private val destinationRepository: DestinationRepository,
    private val badgeRepository: BadgeRepository,
    private val localDataWiper: com.panamatrip.app.domain.repository.LocalDataWiper,
    /** Recorta la imagen elegida a almacenamiento interno; inyectable para tests. */
    private val imageCropper: suspend (Uri, ImageCropper.Target, ImageCropper.CropWindow) -> String,
    private val guestAuthorName: String,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(ProfileTab.POSTS)
    private val retryTrigger = MutableStateFlow(0)
    /** Borrador de la edición de perfil; se siembra una sola vez desde DataStore. */
    private val editDraft = MutableStateFlow<ProfileEditUiState.Content?>(null)

    /** Encuadre en curso: uri elegida + destino (avatar o fondo). Null = sin recorte. */
    private val pendingCrop = MutableStateFlow<ImageCropRequest?>(null)
    val cropRequest: StateFlow<ImageCropRequest?> = pendingCrop

    init {
        // Re-siembra idempotente: el conteo de insignias siempre refleja el historial real.
        viewModelScope.launch {
            runCatching { badgeRepository.syncFromHistory() }
        }
        viewModelScope.launch {
            runCatching {
                val preferences = preferencesRepository.preferences.first()
                if (editDraft.value == null) {
                    editDraft.value = preferences.toEditDraft()
                }
            }
        }
    }

    /** Estado del modal de edición: `Loading` hasta sembrar el borrador. */
    val editState: StateFlow<ProfileEditUiState> = editDraft
        .filterNotNull()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ProfileEditUiState.Loading,
        )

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
            val completed = tracks.filter {
                it.status == TrackStatus.COMPLETED && (it.distanceMeters > 0 || it.pointCount > 0)
            }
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
                completedTracks = completed,
                preferredVehicle = preferences.preferredVehicle,
                preferredFuelType = preferences.preferredFuelType,
                cashAlertsEnabled = preferences.cashAlertsEnabled,
                guestMode = preferences.guestMode,
                userName = preferences.userName,
                userHandle = preferences.userHandle,
                userBio = preferences.userBio,
                avatarPath = preferences.avatarPath,
                bannerPath = preferences.bannerPath,
                emergency = EmergencyProfile(
                    gender = preferences.gender,
                    heightCm = preferences.heightCm,
                    weightKg = preferences.weightKg,
                    bloodType = preferences.bloodType,
                ),
                heightUnit = preferences.heightUnit,
                weightUnit = preferences.weightUnit,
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

    /** Abre el encuadre de la foto de perfil tras elegirla del picker. */
    fun beginAvatarCrop(uri: Uri) {
        pendingCrop.value = ImageCropRequest(uri, ImageCropper.Target.AVATAR)
    }

    /** Abre el encuadre del fondo tras elegirlo del picker. */
    fun beginBannerCrop(uri: Uri) {
        pendingCrop.value = ImageCropRequest(uri, ImageCropper.Target.BANNER)
    }

    /** Descarta el encuadre sin tocar la imagen vigente. */
    fun cancelCrop() {
        pendingCrop.value = null
    }

    /**
     * Aplica el encuadre capturado: recorta a almacenamiento interno y fija
     * la ruta según el destino; la imagen previa solo se reemplaza si el
     * recorte sale bien.
     */
    fun confirmCrop(window: ImageCropper.CropWindow) {
        val request = pendingCrop.value ?: return
        viewModelScope.launch {
            runCatching {
                imageCropper(request.uri, request.target, window)
            }.onSuccess { path ->
                if (request.target == ImageCropper.Target.AVATAR) {
                    preferencesRepository.setAvatarPath(path)
                } else {
                    preferencesRepository.setBannerPath(path)
                }
                pendingCrop.value = null
            }.onFailure {
                pendingCrop.value = null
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

    fun updateEditName(value: String) = mutateEdit { it.copy(name = value, error = null) }

    fun updateEditHandle(value: String) = mutateEdit { it.copy(handle = value, error = null) }

    fun updateEditBio(value: String) = mutateEdit { it.copy(bio = value, error = null) }

    fun updateEditGender(gender: UserGender) = mutateEdit { it.copy(gender = gender) }

    fun updateEditHeightInput(value: String) = mutateEdit {
        it.copy(heightInput = value.filter(Char::isDigit).take(MAX_BIOMETRIC_DIGITS), error = null)
    }

    fun updateEditWeightInput(value: String) = mutateEdit {
        it.copy(weightInput = value.filter(Char::isDigit).take(MAX_BIOMETRIC_DIGITS), error = null)
    }

    fun updateEditBloodType(bloodType: BloodType?) = mutateEdit { it.copy(bloodType = bloodType) }

    /**
     * Cambia la unidad de altura: convierte el número en pantalla al
     * equivalente redondeado y persiste la preferencia al instante; el
     * dato canónico (cm) no se toca hasta guardar.
     */
    fun selectHeightUnit(unit: HeightUnit) {
        mutateEdit { draft ->
            val canonical = draft.heightInput.toIntOrNull()?.let(draft.heightUnit::toCanonical)
            draft.copy(
                heightUnit = unit,
                heightInput = canonical
                    ?.let(unit::fromCanonical)
                    ?.toString()
                    ?: draft.heightInput,
                error = null,
            )
        }
        persistBodyUnits()
    }

    /** Igual que [selectHeightUnit] para el peso (kg ↔ lb). */
    fun selectWeightUnit(unit: WeightUnit) {
        mutateEdit { draft ->
            val canonical = draft.weightInput.toIntOrNull()?.let(draft.weightUnit::toCanonical)
            draft.copy(
                weightUnit = unit,
                weightInput = canonical
                    ?.let(unit::fromCanonical)
                    ?.toString()
                    ?: draft.weightInput,
                error = null,
            )
        }
        persistBodyUnits()
    }

    private fun persistBodyUnits() {
        val draft = editDraft.value ?: return
        viewModelScope.launch {
            runCatching { preferencesRepository.setBodyUnits(draft.heightUnit, draft.weightUnit) }
        }
    }

    /** Consume el aviso de guardado para que reabrir la hoja no la cierre al instante. */
    fun consumeEditSaved() {
        mutateEdit { it.copy(saved = false) }
    }

    /**
     * Guarda el perfil ampliado: valida nombre, @usuario y biometría antes
     * de tocar DataStore; una sola escritura atómica con la ficha de
     * emergencia. La altura/peso escrita en la unidad activa se convierte
     * a cm/kg canónicos antes de validar. Guardar identidad NO abre sesión.
     */
    fun saveIdentity() {
        val draft = editDraft.value ?: return
        val name = draft.name.trim()
        val handle = draft.handle.trim().trimStart('@').lowercase()
        val heightCm = draft.heightInput.toIntOrNull()?.let(draft.heightUnit::toCanonical)
        val weightKg = draft.weightInput.toIntOrNull()?.let(draft.weightUnit::toCanonical)
        when {
            !IdentityValidator.validName(name) ->
                mutateEdit { it.copy(error = ProfileEditError.NAME_REQUIRED) }
            !IdentityValidator.validHandle(handle) ->
                mutateEdit { it.copy(error = ProfileEditError.HANDLE_INVALID) }
            !IdentityValidator.validHeightCm(heightCm) ->
                mutateEdit { it.copy(error = ProfileEditError.HEIGHT_INVALID) }
            !IdentityValidator.validWeightKg(weightKg) ->
                mutateEdit { it.copy(error = ProfileEditError.WEIGHT_INVALID) }
            else -> viewModelScope.launch {
                runCatching {
                    preferencesRepository.updateIdentity(
                        name = name,
                        handle = handle,
                        bio = draft.bio,
                        gender = draft.gender,
                        heightCm = heightCm,
                        weightKg = weightKg,
                        bloodType = draft.bloodType,
                    )
                }.onSuccess {
                    mutateEdit { it.copy(error = null, saved = true) }
                }.onFailure {
                    mutateEdit { it.copy(error = ProfileEditError.SAVE_FAILED) }
                }
            }
        }
    }

    private fun mutateEdit(block: (ProfileEditUiState.Content) -> ProfileEditUiState.Content) {
        editDraft.update { current -> current?.let(block) }
    }

    private fun com.panamatrip.app.core.datastore.UserPreferences.toEditDraft():
        ProfileEditUiState.Content = ProfileEditUiState.Content(
        name = userName,
        // DataStore persiste el handle con «@»; el campo lo muestra con el
        // prefijo visual del TextField, así que el borrador viaja sin él
        // para no duplicar «@@» al reabrir la hoja.
        handle = userHandle.removePrefix("@"),
        bio = userBio,
        gender = gender,
        heightInput = heightCm
            ?.let(heightUnit::fromCanonical)
            ?.toString()
            .orEmpty(),
        weightInput = weightKg
            ?.let(weightUnit::fromCanonical)
            ?.toString()
            .orEmpty(),
        heightUnit = heightUnit,
        weightUnit = weightUnit,
        bloodType = bloodType,
    )

    /** Petición de encuadre activa sobre la imagen elegida del picker. */
    data class ImageCropRequest(
        val uri: Uri,
        val target: ImageCropper.Target,
    )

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
        private const val MAX_BIOMETRIC_DIGITS = 3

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
                    imageCropper = { uri, target, window ->
                        container.imageCropper.crop(uri, target, window)
                    },
                    guestAuthorName = container.guestAuthorName,
                )
            }
        }
    }
}
