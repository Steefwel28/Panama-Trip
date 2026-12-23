package com.panamatrip.app.features.settings.ui

import com.panamatrip.app.core.datastore.ThemeMode
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.core.testing.MainDispatcherRule
import com.panamatrip.app.domain.affinity.AffinitySnapshot
import com.panamatrip.app.domain.currency.AppCurrency
import com.panamatrip.app.domain.i18n.AppLanguage
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.LocalDataWiper
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.UpdateCheckOutcome
import com.panamatrip.app.domain.repository.UpdateRepository
import com.panamatrip.app.domain.repository.UpdateStatus
import com.panamatrip.app.domain.theme.AppThemeStyle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `acumula cambios pendientes, los descarta y los aplica atomicamente`() = runTest {
        val prefsRepo = FakeSettingsPreferencesRepository()
        val vm = SettingsViewModel(
            preferencesRepository = prefsRepo,
            updateRepository = FakeUpdateRepository(),
            dataWiper = FakeWiper(),
        )
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.state.collect {}
        }

        val initial = vm.state.value as SettingsUiState.Content
        assertFalse(initial.hasPendingChanges)
        assertEquals(0, initial.pendingChangesCount)

        vm.selectThemeMode(ThemeMode.NIGHT)
        vm.selectThemeStyle(AppThemeStyle.SKEUOMORPHISM)
        vm.selectLanguage(AppLanguage.ENGLISH)
        vm.selectCurrency(AppCurrency.EUR)

        val edited = vm.state.value as SettingsUiState.Content
        assertTrue(edited.hasPendingChanges)
        assertEquals(4, edited.pendingChangesCount)
        assertEquals(AppCurrency.EUR, edited.preferredCurrency)

        vm.discardPendingChanges()
        val discarded = vm.state.value as SettingsUiState.Content
        assertFalse(discarded.hasPendingChanges)
        assertEquals(ThemeMode.SYSTEM, discarded.themeMode)
        assertEquals(AppThemeStyle.NEOMORPHISM, discarded.themeStyle)
        assertEquals(AppCurrency.USD, discarded.preferredCurrency)

        vm.selectThemeMode(ThemeMode.OLED)
        vm.selectThemeStyle(AppThemeStyle.SKEUOMORPHISM) // bloqueado por OLED
        vm.selectCurrency(AppCurrency.MXN)
        val withOled = vm.state.value as SettingsUiState.Content
        assertEquals(2, withOled.pendingChangesCount)
        assertEquals(AppThemeStyle.NEOMORPHISM, withOled.themeStyle)

        vm.applyPendingChanges()
        val applied = vm.state.value as SettingsUiState.Content
        assertFalse(applied.hasPendingChanges)
        assertEquals(ThemeMode.OLED, applied.themeMode)
        assertEquals(AppThemeStyle.NEOMORPHISM, applied.themeStyle)
        assertEquals(AppCurrency.MXN, applied.preferredCurrency)

        collectJob.cancel()
    }

    @Test
    fun `verificador de actualizaciones expone errores especificos y limpia estado al completar`() = runTest {
        val updateRepo = FakeUpdateRepository(nextOutcome = UpdateCheckOutcome.TIMEOUT)
        val vm = SettingsViewModel(
            preferencesRepository = FakeSettingsPreferencesRepository(),
            updateRepository = updateRepo,
            dataWiper = FakeWiper(),
        )
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.state.collect {}
        }

        vm.checkForUpdates()
        val failed = vm.state.value as SettingsUiState.Content
        assertFalse(failed.isCheckingUpdate)
        assertEquals(UpdateCheckOutcome.TIMEOUT, failed.lastUpdateError)
        assertEquals(UpdateCheckOutcome.TIMEOUT, vm.updateNotice.value)

        vm.consumeUpdateNotice()
        updateRepo.nextOutcome = UpdateCheckOutcome.CHECK_COMPLETED
        vm.checkForUpdates()
        val ok = vm.state.value as SettingsUiState.Content
        assertFalse(ok.isCheckingUpdate)
        assertEquals(null, ok.lastUpdateError)

        collectJob.cancel()
    }

    private class FakeSettingsPreferencesRepository : PreferencesRepository {
        private val flow = MutableStateFlow(UserPreferences())
        override val preferences: Flow<UserPreferences> = flow
        override val affinity: Flow<AffinitySnapshot> = flow.map { it.affinity }
        override suspend fun setPreferredVehicle(vehicle: VehicleType?) = Unit
        override suspend fun setActiveRoute(destinationId: String?) = Unit
        override suspend fun recordLike(destination: Destination) = Unit
        override suspend fun recordSave(destination: Destination) = Unit
        override suspend fun recordView(destination: Destination) = Unit
        override suspend fun applySettings(
            themeMode: ThemeMode,
            themeStyle: AppThemeStyle,
            appLanguage: AppLanguage,
            preferredCurrency: AppCurrency,
            preferredVehicle: VehicleType?,
            preferredFuelType: FuelType?,
            cashAlertsEnabled: Boolean,
        ) {
            flow.value = flow.value.copy(
                themeMode = themeMode,
                themeStyle = themeStyle,
                appLanguage = appLanguage,
                preferredCurrency = preferredCurrency,
                preferredVehicle = preferredVehicle,
                preferredFuelType = preferredFuelType,
                cashAlertsEnabled = cashAlertsEnabled,
            )
        }
    }

    private class FakeUpdateRepository(
        var nextOutcome: UpdateCheckOutcome = UpdateCheckOutcome.CHECK_COMPLETED,
    ) : UpdateRepository {
        override val status: Flow<UpdateStatus> = MutableStateFlow(UpdateStatus.NotCheckedYet)
        override suspend fun checkForUpdates(): UpdateCheckOutcome = nextOutcome
        override suspend fun dismissUpdate(version: String) = Unit
    }

    private class FakeWiper : LocalDataWiper {
        override suspend fun wipeAll(): Boolean = true
    }
}
