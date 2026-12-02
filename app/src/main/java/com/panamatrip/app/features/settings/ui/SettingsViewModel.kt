package com.panamatrip.app.features.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.core.datastore.ThemeMode
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.LocalDataWiper
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.UpdateRepository
import com.panamatrip.app.domain.repository.UpdateStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val loading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val preferredVehicle: VehicleType? = null,
    val preferredFuelType: FuelType? = null,
    val cashAlertsEnabled: Boolean = true,
    val update: UpdateStatus = UpdateStatus.NotCheckedYet,
    val wipeSucceeded: Boolean? = null,
)

/**
 * Configuración (pantalla propia separada del menú ☰): tema, preferencias de
 * ruta/combustible, privacidad y, al final, el bloque Actualizar con el
 * resultado de la última verificación contra GitHub.
 */
class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val updateRepository: UpdateRepository,
    private val dataWiper: LocalDataWiper,
) : ViewModel() {

    private val wipeResult = MutableStateFlow<Boolean?>(null)

    val state: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        updateRepository.status,
        wipeResult,
    ) { preferences, update, wiped ->
        SettingsUiState(
            loading = false,
            themeMode = preferences.themeMode,
            preferredVehicle = preferences.preferredVehicle,
            preferredFuelType = preferences.preferredFuelType,
            cashAlertsEnabled = preferences.cashAlertsEnabled,
            update = update,
            wipeSucceeded = wiped,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setPreferredVehicle(vehicle: VehicleType) {
        viewModelScope.launch { preferencesRepository.setPreferredVehicle(vehicle) }
    }

    fun setPreferredFuelType(fuelType: FuelType) {
        viewModelScope.launch { preferencesRepository.setPreferredFuelType(fuelType) }
    }

    fun setCashAlerts(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setCashAlertsEnabled(enabled) }
    }

    /** Verificación manual desde el bloque Actualizar. */
    fun checkForUpdates() {
        viewModelScope.launch { updateRepository.checkForUpdates() }
    }

    fun dismissUpdate(version: String) {
        viewModelScope.launch { updateRepository.dismissUpdate(version) }
    }

    fun wipeAllData() {
        viewModelScope.launch {
            wipeResult.value = runCatching { dataWiper.wipeAll() }.getOrNull()
        }
    }

    fun consumeWipeResult() {
        wipeResult.value = null
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    preferencesRepository = container.preferencesRepository,
                    updateRepository = container.updateRepository,
                    dataWiper = container.localDataWiper,
                )
            }
        }
    }
}
