package com.panamatrip.app.data.repository

import com.panamatrip.app.core.datastore.PreferencesStore
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.domain.affinity.AffinitySnapshot
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.profile.BloodType
import com.panamatrip.app.domain.profile.UserGender
import com.panamatrip.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PreferencesRepositoryImpl(
    private val store: PreferencesStore,
) : PreferencesRepository {

    override val preferences: Flow<UserPreferences> = store.preferences

    override val affinity: Flow<AffinitySnapshot> = store.preferences.map { it.affinity }

    override val cashAlerts: Flow<Boolean> = store.preferences.map { it.cashAlertsEnabled }

    override suspend fun setPreferredVehicle(vehicle: VehicleType?) = store.setPreferredVehicle(vehicle)

    override suspend fun setPreferredFuelType(fuelType: FuelType?) = store.setPreferredFuelType(fuelType)

    override suspend fun setVehicleConsumptionMultiplier(vehicle: VehicleType, multiplier: Double) =
        store.setVehicleConsumptionMultiplier(vehicle, multiplier)

    override suspend fun toggleFollowAuthor(authorName: String) = store.toggleFollowAuthor(authorName)

    override suspend fun blockAuthor(authorName: String) = store.blockAuthor(authorName)

    override suspend fun unblockAuthor(authorName: String) = store.unblockAuthor(authorName)

    override suspend fun setActiveRoute(destinationId: String?) = store.setActiveRoute(destinationId)

    override suspend fun setCashAlertsEnabled(enabled: Boolean) = store.setCashAlertsEnabled(enabled)

    override suspend fun setThemeMode(mode: com.panamatrip.app.core.datastore.ThemeMode) =
        store.setThemeMode(mode)

    override suspend fun setThemeStyle(style: com.panamatrip.app.domain.theme.AppThemeStyle) =
        store.setThemeStyle(style)

    override suspend fun setAppLanguage(language: com.panamatrip.app.domain.i18n.AppLanguage) =
        store.setAppLanguage(language)

    override suspend fun setPreferredCurrency(currency: com.panamatrip.app.domain.currency.AppCurrency) =
        store.setPreferredCurrency(currency)

    override suspend fun applySettings(
        themeMode: com.panamatrip.app.core.datastore.ThemeMode,
        themeStyle: com.panamatrip.app.domain.theme.AppThemeStyle,
        appLanguage: com.panamatrip.app.domain.i18n.AppLanguage,
        preferredCurrency: com.panamatrip.app.domain.currency.AppCurrency,
        preferredVehicle: VehicleType?,
        preferredFuelType: FuelType?,
        cashAlertsEnabled: Boolean,
    ) = store.applySettings(
        themeMode = themeMode,
        themeStyle = themeStyle,
        appLanguage = appLanguage,
        preferredCurrency = preferredCurrency,
        preferredVehicle = preferredVehicle,
        preferredFuelType = preferredFuelType,
        cashAlertsEnabled = cashAlertsEnabled,
    )

    override suspend fun completeOnboarding(name: String, handle: String, bio: String, guest: Boolean) =
        store.completeOnboarding(name, handle, bio, guest)

    override suspend fun signInLocal(): Boolean = store.signInLocal()

    override suspend fun enterAsGuest() = store.enterAsGuest()

    override suspend fun updateProfile(name: String, handle: String, bio: String) =
        store.updateProfile(name, handle, bio)

    override suspend fun updateIdentity(
        name: String,
        handle: String,
        bio: String,
        gender: UserGender,
        heightCm: Int?,
        weightKg: Int?,
        bloodType: BloodType?,
    ) = store.updateIdentity(name, handle, bio, gender, heightCm, weightKg, bloodType)

    override suspend fun setAvatarPath(path: String?) = store.setAvatarPath(path)

    override suspend fun setBannerPath(path: String?) = store.setBannerPath(path)

    override suspend fun setBodyUnits(
        heightUnit: com.panamatrip.app.domain.profile.HeightUnit,
        weightUnit: com.panamatrip.app.domain.profile.WeightUnit,
    ) = store.setBodyUnits(heightUnit, weightUnit)

    override suspend fun recordLike(destination: Destination) =
        store.recordLike(destination.id, destination.ecosystem)

    override suspend fun recordSave(destination: Destination) =
        store.recordSave(destination.id, destination.ecosystem)

    override suspend fun recordView(destination: Destination) =
        store.recordView(destination.id, destination.ecosystem)

    override suspend fun clearAll() = store.clearAll()
}
