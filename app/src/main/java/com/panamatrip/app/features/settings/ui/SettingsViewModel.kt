package com.panamatrip.app.features.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.core.datastore.ThemeMode
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.currency.AppCurrency
import com.panamatrip.app.domain.health.HealthConnectRepository
import com.panamatrip.app.domain.health.HealthSyncState
import com.panamatrip.app.domain.health.PhoneSensorSnapshot
import com.panamatrip.app.domain.health.TelemetrySource
import com.panamatrip.app.domain.i18n.AppLanguage
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.model.TrackStatus
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.LocalDataWiper
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.TrackRepository
import com.panamatrip.app.domain.repository.UpdateCheckOutcome
import com.panamatrip.app.domain.repository.UpdateRepository
import com.panamatrip.app.domain.repository.UpdateStatus
import com.panamatrip.app.domain.theme.AppThemeStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** Valores editables de Configuración que participan en la barra de cambios pendientes. */
data class SettingsValues(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeStyle: AppThemeStyle = AppThemeStyle.NEOMORPHISM,
    val appLanguage: AppLanguage = AppLanguage.SPANISH,
    val preferredCurrency: AppCurrency = AppCurrency.USD,
    val preferredVehicle: VehicleType? = null,
    val preferredFuelType: FuelType? = null,
    val cashAlertsEnabled: Boolean = true,
) {
    /** Cantidad exacta de preferencias que difieren respecto a [saved]. */
    fun diffCountFrom(saved: SettingsValues): Int {
        var count = 0
        if (themeMode != saved.themeMode) count++
        if (themeStyle != saved.themeStyle) count++
        if (appLanguage != saved.appLanguage) count++
        if (preferredCurrency != saved.preferredCurrency) count++
        if (preferredVehicle != saved.preferredVehicle) count++
        if (preferredFuelType != saved.preferredFuelType) count++
        if (cashAlertsEnabled != saved.cashAlertsEnabled) count++
        return count
    }

    companion object {
        fun from(preferences: UserPreferences): SettingsValues = SettingsValues(
            themeMode = preferences.themeMode,
            themeStyle = preferences.themeStyle,
            appLanguage = preferences.appLanguage,
            preferredCurrency = preferences.preferredCurrency,
            preferredVehicle = preferences.preferredVehicle,
            preferredFuelType = preferences.preferredFuelType,
            cashAlertsEnabled = preferences.cashAlertsEnabled,
        )
    }
}

sealed interface SettingsUiState {
    data object Loading : SettingsUiState

    data class Content(
        val saved: SettingsValues,
        val current: SettingsValues,
        val pendingChangesCount: Int,
        val update: UpdateStatus = UpdateStatus.NotCheckedYet,
        val isCheckingUpdate: Boolean = false,
        val lastUpdateError: UpdateCheckOutcome? = null,
        val health: HealthSyncState = HealthSyncState(),
        val wipeSucceeded: Boolean? = null,
    ) : SettingsUiState {
        val hasPendingChanges: Boolean get() = pendingChangesCount > 0
        val themeMode: ThemeMode get() = current.themeMode
        val themeStyle: AppThemeStyle get() = current.themeStyle
        val appLanguage: AppLanguage get() = current.appLanguage
        val preferredCurrency: AppCurrency get() = current.preferredCurrency
        val preferredVehicle: VehicleType? get() = current.preferredVehicle
        val preferredFuelType: FuelType? get() = current.preferredFuelType
        val cashAlertsEnabled: Boolean get() = current.cashAlertsEnabled
    }
}

/**
 * Configuración moderna de Panama-Trip:
 * - Acumula cambios en un borrador local hasta pulsar «Aplicar» o «Descartar».
 * - Cambiar a OLED bloquea el selector de temas sin borrar `themeStyle`, de modo
 *   que al salir de OLED se recupera exactamente el tema elegido.
 */
class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val updateRepository: UpdateRepository,
    private val dataWiper: LocalDataWiper,
    private val healthConnectRepository: HealthConnectRepository? = null,
    private val trackRepository: TrackRepository? = null,
) : ViewModel() {

    private val draftOverride = MutableStateFlow<SettingsValues?>(null)
    private val wipeResult = MutableStateFlow<Boolean?>(null)
    private val checkingUpdate = MutableStateFlow(false)
    private val lastUpdateError = MutableStateFlow<UpdateCheckOutcome?>(null)
    private val pendingUpdateNotice = MutableStateFlow<UpdateCheckOutcome?>(null)
    private val pendingAppliedNotice = MutableStateFlow(false)
    private val pendingHealthNotice = MutableStateFlow<TelemetrySource?>(null)

    val updateNotice: StateFlow<UpdateCheckOutcome?> = pendingUpdateNotice
    val appliedNotice: StateFlow<Boolean> = pendingAppliedNotice
    val healthNotice: StateFlow<TelemetrySource?> = pendingHealthNotice

    val healthRequiredPermissions: Set<String>
        get() = healthConnectRepository?.requiredPermissions.orEmpty()

    private val healthFlow = healthConnectRepository?.state ?: MutableStateFlow(HealthSyncState())

    private val updateUiFlow = combine(
        updateRepository.status,
        checkingUpdate,
        lastUpdateError,
    ) { status, checking, error ->
        Triple(status, checking, error)
    }

    val state: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        draftOverride,
        updateUiFlow,
        healthFlow,
        wipeResult,
    ) { preferences, draft, (update, checking, updateError), health, wiped ->
        val saved = SettingsValues.from(preferences)
        val current = draft ?: saved
        val pending = current.diffCountFrom(saved)
        SettingsUiState.Content(
            saved = saved,
            current = current,
            pendingChangesCount = pending,
            update = update,
            isCheckingUpdate = checking,
            lastUpdateError = updateError,
            health = health,
            wipeSucceeded = wiped,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = SettingsUiState.Loading,
    )

    init {
        refreshHealthStatus()
    }

    fun refreshHealthStatus() {
        val repo = healthConnectRepository ?: return
        viewModelScope.launch {
            runCatching { repo.refreshStatus() }
        }
    }

    fun syncHealthConnect() {
        val repo = healthConnectRepository ?: return
        viewModelScope.launch {
            val phoneFallback = buildRecentPhoneSnapshot()
            runCatching { repo.syncRecent(windowHours = RECENT_HEALTH_WINDOW_HOURS, phoneFallback = phoneFallback) }
                .onSuccess { summary -> pendingHealthNotice.value = summary.primarySource }
        }
    }

    /** Construye el respaldo de sensores locales (GPS + podómetro) de las últimas 24 h para deduplicar contra el reloj. */
    private suspend fun buildRecentPhoneSnapshot(): PhoneSensorSnapshot? {
        val tracksRepo = trackRepository ?: return null
        val now = System.currentTimeMillis()
        val windowStart = now - TimeUnit.HOURS.toMillis(RECENT_HEALTH_WINDOW_HOURS.toLong())
        val recentTracks = runCatching { tracksRepo.observeTracks().first() }
            .getOrDefault(emptyList())
            .filter {
                it.status == TrackStatus.COMPLETED &&
                    (it.finishedAtEpochMillis >= windowStart || it.startedAtEpochMillis >= windowStart)
            }
        if (recentTracks.isEmpty()) return null
        val totalSteps = recentTracks.sumOf { it.stepCount.coerceAtLeast(0) }
        val totalDistance = recentTracks.sumOf { it.distanceMeters.coerceAtLeast(0) }
        if (totalSteps == 0 && totalDistance == 0) return null
        val start = recentTracks.minOf { it.startedAtEpochMillis }
        val end = recentTracks.maxOf {
            it.finishedAtEpochMillis.takeIf { f -> f > it.startedAtEpochMillis }
                ?: (it.startedAtEpochMillis + it.activeDurationMillis)
        }
        return PhoneSensorSnapshot(
            startEpochMillis = start,
            endEpochMillis = end,
            steps = totalSteps,
            distanceMeters = totalDistance,
        )
    }

    fun consumeHealthNotice() {
        pendingHealthNotice.value = null
    }

    fun selectThemeMode(mode: ThemeMode) {
        updateDraft { it.copy(themeMode = mode) }
    }

    fun selectThemeStyle(style: AppThemeStyle) {
        val current = currentValues() ?: return
        // Regla estricta: con OLED activo el selector de temas está bloqueado.
        if (current.themeMode == ThemeMode.OLED) return
        updateDraft { it.copy(themeStyle = style) }
    }

    fun selectLanguage(language: AppLanguage) {
        if (!language.isEnabled) return
        updateDraft { it.copy(appLanguage = language) }
    }

    fun selectCurrency(currency: AppCurrency) {
        updateDraft { it.copy(preferredCurrency = currency) }
    }

    fun selectPreferredVehicle(vehicle: VehicleType) {
        updateDraft { it.copy(preferredVehicle = vehicle) }
    }

    fun selectPreferredFuelType(fuelType: FuelType) {
        updateDraft { it.copy(preferredFuelType = fuelType) }
    }

    fun setCashAlerts(enabled: Boolean) {
        updateDraft { it.copy(cashAlertsEnabled = enabled) }
    }

    fun discardPendingChanges() {
        draftOverride.value = null
    }

    fun applyPendingChanges() {
        val content = state.value as? SettingsUiState.Content ?: return
        if (!content.hasPendingChanges) return
        val values = content.current
        viewModelScope.launch {
            preferencesRepository.applySettings(
                themeMode = values.themeMode,
                themeStyle = values.themeStyle,
                appLanguage = values.appLanguage,
                preferredCurrency = values.preferredCurrency,
                preferredVehicle = values.preferredVehicle,
                preferredFuelType = values.preferredFuelType,
                cashAlertsEnabled = values.cashAlertsEnabled,
            )
            draftOverride.value = null
            pendingAppliedNotice.value = true
        }
    }

    fun consumeAppliedNotice() {
        pendingAppliedNotice.value = false
    }

    fun checkForUpdates() {
        if (checkingUpdate.value) return
        viewModelScope.launch {
            checkingUpdate.value = true
            lastUpdateError.value = null
            try {
                val outcome = updateRepository.checkForUpdates()
                if (outcome != UpdateCheckOutcome.CHECK_COMPLETED) {
                    lastUpdateError.value = outcome
                    pendingUpdateNotice.value = outcome
                } else {
                    lastUpdateError.value = null
                }
            } finally {
                checkingUpdate.value = false
            }
        }
    }

    fun consumeUpdateNotice() {
        pendingUpdateNotice.value = null
    }

    fun wipeAllData() {
        viewModelScope.launch {
            draftOverride.value = null
            wipeResult.value = runCatching { dataWiper.wipeAll() }.getOrNull()
        }
    }

    fun consumeWipeResult() {
        wipeResult.value = null
    }

    private fun currentValues(): SettingsValues? = (state.value as? SettingsUiState.Content)?.current

    private fun updateDraft(transform: (SettingsValues) -> SettingsValues) {
        val content = state.value as? SettingsUiState.Content ?: return
        val base = draftOverride.value ?: content.saved
        val next = transform(base)
        draftOverride.update { if (next == content.saved) null else next }
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L
        private const val RECENT_HEALTH_WINDOW_HOURS = 24

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    preferencesRepository = container.preferencesRepository,
                    updateRepository = container.updateRepository,
                    dataWiper = container.localDataWiper,
                    healthConnectRepository = container.healthConnectRepository,
                    trackRepository = container.trackRepository,
                )
            }
        }
    }
}
