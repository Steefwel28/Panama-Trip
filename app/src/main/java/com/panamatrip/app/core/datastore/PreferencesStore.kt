package com.panamatrip.app.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.panamatrip.app.domain.affinity.AffinityCodec
import com.panamatrip.app.domain.affinity.AffinitySnapshot
import com.panamatrip.app.domain.affinity.AffinityWeights
import com.panamatrip.app.domain.currency.AppCurrency
import com.panamatrip.app.domain.i18n.AppLanguage
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.profile.BloodType
import com.panamatrip.app.domain.profile.HeightUnit
import com.panamatrip.app.domain.profile.UserGender
import com.panamatrip.app.domain.profile.WeightUnit
import com.panamatrip.app.domain.theme.AppThemeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Modo base de apariencia persistido en DataStore y aplicado en `MainActivity`.
 */
enum class ThemeMode { LIGHT, NIGHT, OLED, SYSTEM }

/**
 * Última verificación de actualizaciones cacheada: sobrevive sin señal y
 * alimenta el bloque «Actualizar» de Configuración y el modal de novedades.
 */
data class UpdateInfo(
    val latestVersion: String,
    val notes: String?,
    val htmlUrl: String,
    val checkedAtEpochMillis: Long,
    val checkSucceeded: Boolean,
    val apkUrl: String? = null,
) {
    companion object {
        const val RELEASES_URL = "https://github.com/Steefwel28/Panama-Trip/releases"
    }
}

/**
 * Estado local del invitado: origen, filtro preferido, ruta activa, afinidad y
 * perfil offline-first. `guestMode` es la única fuente de verdad del invitado:
 * el onboarding escribe aquí, no en una preferencia paralela.
 */
data class UserPreferences(
    val guestMode: Boolean = true,
    val preferredVehicle: VehicleType? = null,
    val preferredFuelType: FuelType? = null,
    val origin: GeoPoint = DEFAULT_ORIGIN,
    val activeRouteDestinationId: String? = null,
    val cashAlertsEnabled: Boolean = true,
    val affinity: AffinitySnapshot = AffinitySnapshot(),
    val hasCompletedOnboarding: Boolean = false,
    val userName: String = "",
    val userHandle: String = "",
    val userBio: String = "",
    val avatarPath: String? = null,
    val bannerPath: String? = null,
    /** Datos sensibles de la ficha de emergencia: nunca salen del teléfono. */
    val gender: UserGender = UserGender.UNSPECIFIED,
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    val bloodType: BloodType? = null,
    /** Unidad activa de biometría: el dato canónico sigue siendo cm/kg. */
    val heightUnit: HeightUnit = HeightUnit.CM,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Tema visual seleccionado; se preserva incluso cuando OLED está activo. */
    val themeStyle: AppThemeStyle = AppThemeStyle.NEOMORPHISM,
    /** Idioma elegido por el usuario; ES y EN activos con respaldo hacia EN. */
    val appLanguage: AppLanguage = AppLanguage.SPANISH,
    /** Moneda de referencia para mostrar conversión offline en Planificar. */
    val preferredCurrency: AppCurrency = AppCurrency.USD,
    /** Última verificación de versiones; nulo = nunca se ha comprobado. */
    val updateInfo: UpdateInfo? = null,
    /** Versión del modal «Más tarde»: no vuelve a molestar para esa versión. */
    val dismissedUpdateVersion: String? = null,
) {
    companion object {
        val DEFAULT_ORIGIN = GeoPoint(latitude = 8.9824, longitude = -79.5199)
    }
}

/**
 * Motor silencioso de afinidad persistido en DataStore. Cada interacción se
 * escribe de forma atómica para sobrevivir al cierre de la app sin cuenta.
 */
class PreferencesStore(private val dataStore: DataStore<Preferences>) {

    val preferences: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            guestMode = prefs[KEY_GUEST_MODE] ?: true,
            preferredVehicle = prefs[KEY_PREFERRED_VEHICLE]
                ?.let { runCatching { VehicleType.valueOf(it) }.getOrNull() },
            preferredFuelType = prefs[KEY_PREFERRED_FUEL]
                ?.let { runCatching { FuelType.valueOf(it) }.getOrNull() },
            origin = readOrigin(prefs),
            activeRouteDestinationId = prefs[KEY_ACTIVE_ROUTE],
            cashAlertsEnabled = prefs[KEY_CASH_ALERTS] ?: true,
            affinity = AffinityCodec.decodeSnapshot(
                destinationScores = prefs[KEY_AFFINITY_DESTINATIONS],
                ecosystemScores = prefs[KEY_AFFINITY_ECOSYSTEMS],
                interactions = prefs[KEY_AFFINITY_INTERACTIONS] ?: 0,
            ),
            hasCompletedOnboarding = prefs[KEY_ONBOARDING_DONE] ?: false,
            userName = prefs[KEY_USER_NAME].orEmpty(),
            userHandle = prefs[KEY_USER_HANDLE].orEmpty(),
            userBio = prefs[KEY_USER_BIO].orEmpty(),
            avatarPath = prefs[KEY_AVATAR_PATH],
            bannerPath = prefs[KEY_BANNER_PATH],
            gender = prefs[KEY_USER_GENDER]
                ?.let { runCatching { UserGender.valueOf(it) }.getOrNull() }
                ?: UserGender.UNSPECIFIED,
            heightCm = prefs[KEY_HEIGHT_CM]?.takeIf { it > 0 },
            weightKg = prefs[KEY_WEIGHT_KG]?.takeIf { it > 0 },
            bloodType = prefs[KEY_BLOOD_TYPE]
                ?.let { runCatching { BloodType.valueOf(it) }.getOrNull() },
            heightUnit = prefs[KEY_HEIGHT_UNIT]
                ?.let { runCatching { HeightUnit.valueOf(it) }.getOrNull() }
                ?: HeightUnit.CM,
            weightUnit = prefs[KEY_WEIGHT_UNIT]
                ?.let { runCatching { WeightUnit.valueOf(it) }.getOrNull() }
                ?: WeightUnit.KG,
            themeMode = prefs[KEY_THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            themeStyle = prefs[KEY_THEME_STYLE]
                ?.let { runCatching { AppThemeStyle.valueOf(it) }.getOrNull() }
                ?: AppThemeStyle.NEOMORPHISM,
            appLanguage = AppLanguage.fromStorage(prefs[KEY_APP_LANGUAGE]),
            preferredCurrency = AppCurrency.fromStorage(prefs[KEY_PREFERRED_CURRENCY]),
            updateInfo = readUpdateInfo(prefs),
            dismissedUpdateVersion = prefs[KEY_DISMISSED_UPDATE],
        )
    }

    /**
     * Cierra el onboarding en una sola escritura atómica. Cancelar la pantalla
     * no llama aquí, así que `hasCompletedOnboarding` sigue en false.
     */
    suspend fun completeOnboarding(
        name: String,
        handle: String,
        bio: String,
        guest: Boolean,
    ) {
        dataStore.edit { prefs ->
            if (guest) {
                prefs[KEY_GUEST_MODE] = true
            } else {
                prefs[KEY_GUEST_MODE] = false
                prefs[KEY_USER_NAME] = name.trim()
                prefs[KEY_USER_HANDLE] = normalizeHandle(handle)
                prefs[KEY_USER_BIO] = bio.trim()
            }
            prefs[KEY_ONBOARDING_DONE] = true
        }
    }

    /**
     * «Iniciar sesión» local: recupera el perfil guardado en este teléfono.
     * Devuelve false si nunca hubo un perfil registrado.
     */
    suspend fun signInLocal(): Boolean {
        var found = false
        dataStore.edit { prefs ->
            found = !prefs[KEY_USER_HANDLE].isNullOrBlank()
            if (found) prefs[KEY_GUEST_MODE] = false
        }
        return found
    }

    suspend fun enterAsGuest() {
        dataStore.edit { prefs ->
            prefs[KEY_GUEST_MODE] = true
            prefs[KEY_ONBOARDING_DONE] = true
        }
    }

    suspend fun updateProfile(name: String, handle: String, bio: String) {
        dataStore.edit { prefs ->
            prefs[KEY_USER_NAME] = name.trim()
            prefs[KEY_USER_HANDLE] = normalizeHandle(handle)
            prefs[KEY_USER_BIO] = bio.trim()
        }
    }

    /**
     * Perfil ampliado en una sola escritura atómica: identidad visible +
     * datos sensibles de la ficha de emergencia. `null` borra el campo.
     * Guardar identidad NO abre sesión: el modo invitado solo se apaga al
     * registrar/recuperar cuenta (onboarding o `signInLocal`).
     */
    suspend fun updateIdentity(
        name: String,
        handle: String,
        bio: String,
        gender: UserGender,
        heightCm: Int?,
        weightKg: Int?,
        bloodType: BloodType?,
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_USER_NAME] = name.trim()
            prefs[KEY_USER_HANDLE] = normalizeHandle(handle)
            prefs[KEY_USER_BIO] = bio.trim()
            prefs[KEY_USER_GENDER] = gender.name
            if (heightCm == null) prefs.remove(KEY_HEIGHT_CM) else prefs[KEY_HEIGHT_CM] = heightCm
            if (weightKg == null) prefs.remove(KEY_WEIGHT_KG) else prefs[KEY_WEIGHT_KG] = weightKg
            if (bloodType == null) prefs.remove(KEY_BLOOD_TYPE) else prefs[KEY_BLOOD_TYPE] = bloodType.name
        }
    }

    /**
     * Unidad activa de altura y peso en una escritura atómica: es solo una
     * preferencia de visualización, el dato canónico nunca se reescribe.
     */
    suspend fun setBodyUnits(heightUnit: HeightUnit, weightUnit: WeightUnit) {
        dataStore.edit { prefs ->
            prefs[KEY_HEIGHT_UNIT] = heightUnit.name
            prefs[KEY_WEIGHT_UNIT] = weightUnit.name
        }
    }

    suspend fun setAvatarPath(path: String?) {
        dataStore.edit { prefs ->
            if (path == null) prefs.remove(KEY_AVATAR_PATH) else prefs[KEY_AVATAR_PATH] = path
        }
    }

    suspend fun setBannerPath(path: String?) {
        dataStore.edit { prefs ->
            if (path == null) prefs.remove(KEY_BANNER_PATH) else prefs[KEY_BANNER_PATH] = path
        }
    }

    private fun normalizeHandle(raw: String): String {
        // Nunca persiste @@: se pelan todas las @ iniciales que el usuario escriba.
        val trimmed = raw.trim().trimStart('@').lowercase()
        return if (trimmed.isEmpty()) "" else "@$trimmed"
    }

    suspend fun setPreferredVehicle(vehicle: VehicleType?) {
        dataStore.edit { prefs ->
            if (vehicle == null) prefs.remove(KEY_PREFERRED_VEHICLE)
            else prefs[KEY_PREFERRED_VEHICLE] = vehicle.name
        }
    }

    /** Combustible predeterminado de la calculadora de ruta; nulo = 95 octanos. */
    suspend fun setPreferredFuelType(fuelType: FuelType?) {
        dataStore.edit { prefs ->
            if (fuelType == null) prefs.remove(KEY_PREFERRED_FUEL)
            else prefs[KEY_PREFERRED_FUEL] = fuelType.name
        }
    }

    suspend fun setActiveRoute(destinationId: String?) {
        dataStore.edit { prefs ->
            if (destinationId == null) prefs.remove(KEY_ACTIVE_ROUTE)
            else prefs[KEY_ACTIVE_ROUTE] = destinationId
        }
    }

    suspend fun setCashAlertsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_CASH_ALERTS] = enabled }
    }

    suspend fun recordInteraction(destinationId: String, ecosystem: Ecosystem, weight: Double) {
        dataStore.edit { prefs ->
            val current = AffinityCodec.decodeSnapshot(
                destinationScores = prefs[KEY_AFFINITY_DESTINATIONS],
                ecosystemScores = prefs[KEY_AFFINITY_ECOSYSTEMS],
                interactions = prefs[KEY_AFFINITY_INTERACTIONS] ?: 0,
            )
            val updated = current.withInteraction(destinationId, ecosystem, weight)
            prefs[KEY_AFFINITY_DESTINATIONS] = AffinityCodec.encode(updated.destinationScores)
            prefs[KEY_AFFINITY_ECOSYSTEMS] = AffinityCodec.encode(updated.ecosystemScores)
            prefs[KEY_AFFINITY_INTERACTIONS] = updated.totalInteractions
        }
    }

    suspend fun recordLike(destinationId: String, ecosystem: Ecosystem) =
        recordInteraction(destinationId, ecosystem, AffinityWeights.LIKE)

    suspend fun recordSave(destinationId: String, ecosystem: Ecosystem) =
        recordInteraction(destinationId, ecosystem, AffinityWeights.SAVE)

    suspend fun recordView(destinationId: String, ecosystem: Ecosystem) =
        recordInteraction(destinationId, ecosystem, AffinityWeights.VIEW)

    /**
     * Borrado total de fábrica: vacía las preferencias del dispositivo.
     * La app vuelve al estado de instalación limpia (onboarding incluido).
     */
    suspend fun clearAll() {
        dataStore.edit { prefs -> prefs.clear() }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setThemeStyle(style: AppThemeStyle) {
        dataStore.edit { prefs -> prefs[KEY_THEME_STYLE] = style.name }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        dataStore.edit { prefs -> prefs[KEY_APP_LANGUAGE] = language.name }
    }

    suspend fun setPreferredCurrency(currency: AppCurrency) {
        dataStore.edit { prefs -> prefs[KEY_PREFERRED_CURRENCY] = currency.name }
    }

    /**
     * Aplica en una sola escritura atómica todos los ajustes editados en la
     * pantalla de Configuración. Cambiar a OLED nunca borra `themeStyle`.
     */
    suspend fun applySettings(
        themeMode: ThemeMode,
        themeStyle: AppThemeStyle,
        appLanguage: AppLanguage,
        preferredCurrency: AppCurrency = AppCurrency.USD,
        preferredVehicle: VehicleType?,
        preferredFuelType: FuelType?,
        cashAlertsEnabled: Boolean,
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = themeMode.name
            prefs[KEY_THEME_STYLE] = themeStyle.name
            prefs[KEY_APP_LANGUAGE] = appLanguage.name
            prefs[KEY_PREFERRED_CURRENCY] = preferredCurrency.name
            if (preferredVehicle == null) {
                prefs.remove(KEY_PREFERRED_VEHICLE)
            } else {
                prefs[KEY_PREFERRED_VEHICLE] = preferredVehicle.name
            }
            if (preferredFuelType == null) {
                prefs.remove(KEY_PREFERRED_FUEL)
            } else {
                prefs[KEY_PREFERRED_FUEL] = preferredFuelType.name
            }
            prefs[KEY_CASH_ALERTS] = cashAlertsEnabled
        }
    }

    /** Cachea el resultado de la última verificación de actualizaciones. */
    suspend fun recordUpdateCheck(info: UpdateInfo) {
        dataStore.edit { prefs ->
            prefs[KEY_UPDATE_LATEST] = info.latestVersion
            if (info.notes == null) {
                prefs.remove(KEY_UPDATE_NOTES)
            } else {
                prefs[KEY_UPDATE_NOTES] = info.notes
            }
            prefs[KEY_UPDATE_URL] = info.htmlUrl
            if (info.apkUrl.isNullOrBlank()) {
                prefs.remove(KEY_UPDATE_APK_URL)
            } else {
                prefs[KEY_UPDATE_APK_URL] = info.apkUrl
            }
            prefs[KEY_UPDATE_CHECKED_AT] = info.checkedAtEpochMillis
            prefs[KEY_UPDATE_SUCCEEDED] = info.checkSucceeded
        }
    }

    /** «Más tarde»: el modal no vuelve a aparecer para esa versión. */
    suspend fun dismissUpdate(version: String) {
        dataStore.edit { prefs -> prefs[KEY_DISMISSED_UPDATE] = version }
    }

    private fun readOrigin(prefs: Preferences): GeoPoint {
        val latitude = prefs[KEY_ORIGIN_LATITUDE]?.toDoubleOrNull()
            ?: return UserPreferences.DEFAULT_ORIGIN
        val longitude = prefs[KEY_ORIGIN_LONGITUDE]?.toDoubleOrNull()
            ?: return UserPreferences.DEFAULT_ORIGIN
        return GeoPoint(latitude, longitude)
    }

    private fun readUpdateInfo(prefs: Preferences): UpdateInfo? {
        val latest = prefs[KEY_UPDATE_LATEST] ?: return null
        return UpdateInfo(
            latestVersion = latest,
            notes = prefs[KEY_UPDATE_NOTES],
            htmlUrl = prefs[KEY_UPDATE_URL] ?: UpdateInfo.RELEASES_URL,
            checkedAtEpochMillis = prefs[KEY_UPDATE_CHECKED_AT] ?: 0L,
            checkSucceeded = prefs[KEY_UPDATE_SUCCEEDED] ?: false,
            apkUrl = prefs[KEY_UPDATE_APK_URL],
        )
    }

    /**
     * Fallo de red: conserva el último resultado útil y solo refresca la
     * marca. Nada de fingir «(Actualizado)» sin señal.
     */
    suspend fun recordFailedUpdateCheck(checkedAtEpochMillis: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_UPDATE_CHECKED_AT] = checkedAtEpochMillis
            prefs[KEY_UPDATE_SUCCEEDED] = false
        }
    }

    private companion object {
        val KEY_GUEST_MODE = booleanPreferencesKey("guest_mode")
        val KEY_PREFERRED_VEHICLE = stringPreferencesKey("preferred_vehicle")
        val KEY_PREFERRED_FUEL = stringPreferencesKey("preferred_fuel_type")
        val KEY_ORIGIN_LATITUDE = stringPreferencesKey("origin_latitude")
        val KEY_ORIGIN_LONGITUDE = stringPreferencesKey("origin_longitude")
        val KEY_ACTIVE_ROUTE = stringPreferencesKey("active_route_destination_id")
        val KEY_CASH_ALERTS = booleanPreferencesKey("cash_alerts_enabled")
        val KEY_AFFINITY_DESTINATIONS = stringPreferencesKey("affinity_destinations")
        val KEY_AFFINITY_ECOSYSTEMS = stringPreferencesKey("affinity_ecosystems")
        val KEY_AFFINITY_INTERACTIONS = intPreferencesKey("affinity_interactions")
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("has_completed_onboarding")
        val KEY_USER_NAME = stringPreferencesKey("user_name")
        val KEY_USER_HANDLE = stringPreferencesKey("user_handle")
        val KEY_USER_BIO = stringPreferencesKey("user_bio")
        val KEY_AVATAR_PATH = stringPreferencesKey("avatar_path")
        val KEY_BANNER_PATH = stringPreferencesKey("banner_path")
        val KEY_USER_GENDER = stringPreferencesKey("user_gender")
        val KEY_HEIGHT_CM = intPreferencesKey("height_cm")
        val KEY_WEIGHT_KG = intPreferencesKey("weight_kg")
        val KEY_BLOOD_TYPE = stringPreferencesKey("blood_type")
        val KEY_HEIGHT_UNIT = stringPreferencesKey("height_unit")
        val KEY_WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_THEME_STYLE = stringPreferencesKey("theme_style")
        val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        val KEY_PREFERRED_CURRENCY = stringPreferencesKey("preferred_currency")
        val KEY_UPDATE_LATEST = stringPreferencesKey("update_latest_version")
        val KEY_UPDATE_NOTES = stringPreferencesKey("update_notes")
        val KEY_UPDATE_URL = stringPreferencesKey("update_url")
        val KEY_UPDATE_APK_URL = stringPreferencesKey("update_apk_url")
        val KEY_UPDATE_CHECKED_AT = longPreferencesKey("update_checked_at")
        val KEY_UPDATE_SUCCEEDED = booleanPreferencesKey("update_check_succeeded")
        val KEY_DISMISSED_UPDATE = stringPreferencesKey("dismissed_update_version")
    }
}
