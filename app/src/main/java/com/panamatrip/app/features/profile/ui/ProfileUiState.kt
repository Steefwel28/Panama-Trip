package com.panamatrip.app.features.profile.ui

import com.panamatrip.app.core.ui.UiError
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.passport.BadgeAchievement
import com.panamatrip.app.domain.passport.PassportBadge
import com.panamatrip.app.domain.profile.BloodType
import com.panamatrip.app.domain.profile.UserGender
import com.panamatrip.app.domain.profile.EmergencyProfile
import com.panamatrip.app.domain.profile.HeightUnit
import com.panamatrip.app.domain.profile.OdometerTier
import com.panamatrip.app.domain.profile.WeightUnit

enum class ProfileTab {
    POSTS,
    ROUTES,
    SAVED,
    LIKES,
}

data class ExpeditionStats(
    val totalMeters: Int,
    val elevationGainMeters: Int,
    val completedRoutes: Int,
) {
    val totalKilometers: Double get() = totalMeters / METERS_PER_KILOMETER

    private companion object {
        const val METERS_PER_KILOMETER = 1_000.0
    }
}

/** Pasaporte resumido para la UI: regiones desbloqueadas e insignias. */
data class PassportUi(
    val unlockedRegionCodes: Set<String>,
    val badges: Set<PassportBadge>,
    val unlockedRegions: Int,
    val totalRegions: Int,
)

/** Porción de afinidad del usuario por ecosistema (suma 1.0). */
data class EcosystemShareUi(
    val ecosystem: com.panamatrip.app.domain.model.Ecosystem,
    val share: Float,
)

data class ProfileRouteUi(
    val id: String,
    val name: String,
    val distanceMeters: Int,
    val elevationGainMeters: Int,
    val averageSpeedKmh: Double,
    val finishedAtEpochMillis: Long,
)

sealed interface ProfileUiState {

    data object Loading : ProfileUiState

    data class Content(
        val stats: ExpeditionStats,
        val tab: ProfileTab,
        val posts: List<CommunityPost>,
        val routes: List<ProfileRouteUi>,
        val likes: List<CommunityPost>,
        /** Pistas completadas reales para abrir su detalle con mapa y métricas. */
        val completedTracks: List<RecordedTrack> = emptyList(),
        val preferredVehicle: VehicleType?,
        val preferredFuelType: FuelType? = null,
        val cashAlertsEnabled: Boolean,
        val guestMode: Boolean,
        val userName: String = "",
        val userHandle: String = "",
        val userBio: String = "",
        val avatarPath: String? = null,
        val bannerPath: String? = null,
        /** Datos privados de la ficha de emergencia; nunca van al feed. */
        val emergency: EmergencyProfile = EmergencyProfile(),
        /** Unidad activa de biometría: presentación, el dato sigue en cm/kg. */
        val heightUnit: HeightUnit = HeightUnit.CM,
        val weightUnit: WeightUnit = WeightUnit.KG,
        val odometerMeters: Int = 0,
        val odometerTier: OdometerTier = OdometerTier.PRIMER_PASO,
        val metersToNextTier: Int = 0,
        val ecosystems: List<EcosystemShareUi> = emptyList(),
        /** Vitrina unificada: conteo acumulado (xN) por insignia. */
        val badges: List<BadgeAchievement> = emptyList(),
        val passport: PassportUi = PassportUi(
            unlockedRegionCodes = emptySet(),
            badges = emptySet(),
            unlockedRegions = 0,
            totalRegions = 0,
        ),
    ) : ProfileUiState

    data class Error(val error: UiError) : ProfileUiState
}

/** Motivos de rechazo al guardar la edición de perfil. */
enum class ProfileEditError {
    NAME_REQUIRED,
    HANDLE_INVALID,
    HEIGHT_INVALID,
    WEIGHT_INVALID,
    SAVE_FAILED,
}

/** Borrador editable del perfil ampliado, cargado una vez desde DataStore. */
sealed interface ProfileEditUiState {

    data object Loading : ProfileEditUiState

    data class Content(
        val name: String,
        val handle: String,
        val bio: String,
        val gender: UserGender,
        val heightInput: String,
        val weightInput: String,
        /** Unidad activa: el input viaja en ella y se convierte al guardar. */
        val heightUnit: HeightUnit = HeightUnit.CM,
        val weightUnit: WeightUnit = WeightUnit.KG,
        val bloodType: BloodType?,
        val error: ProfileEditError? = null,
        val saved: Boolean = false,
    ) : ProfileEditUiState
}
