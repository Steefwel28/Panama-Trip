package com.panamatrip.app.data.repository

import com.panamatrip.app.core.datastore.PreferencesStore
import com.panamatrip.app.core.datastore.UpdateInfo
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.data.update.ReleaseDataSource
import com.panamatrip.app.data.update.ReleaseFetchResult
import com.panamatrip.app.domain.update.VersionComparator
import com.panamatrip.app.domain.repository.UpdateCheckOutcome
import com.panamatrip.app.domain.repository.UpdateRepository
import com.panamatrip.app.domain.repository.UpdateStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Verificación de actualizaciones contra los releases de GitHub, cacheada
 * en DataStore: sin señal se muestra la última verificación útil, nunca un
 * «(Actualizado)» falso.
 */
class UpdateRepositoryImpl(
    private val preferencesStore: PreferencesStore,
    private val dataSource: ReleaseDataSource,
    private val currentVersion: String,
    private val clock: () -> Long = System::currentTimeMillis,
) : UpdateRepository {

    override val status: Flow<UpdateStatus> = preferencesStore.preferences.map { prefs ->
        prefs.toStatus()
    }

    /**
     * Consulta GitHub y cachea el resultado:
     * - Con respuesta: refresca el caché completo.
     * - Con red pero fallo (403/429, 404 o error): solo refresca la marca
     *   de tiempo para mostrar «última verificación» honesta.
     * - Sin red: no toca nada; el estado previo sobrevive intacto.
     */
    override suspend fun checkForUpdates(): UpdateCheckOutcome {
        return when (val result = dataSource.fetchLatest()) {
            is ReleaseFetchResult.Success -> {
                preferencesStore.recordUpdateCheck(
                    UpdateInfo(
                        latestVersion = result.release.tag,
                        notes = result.release.notes,
                        htmlUrl = result.release.htmlUrl,
                        checkedAtEpochMillis = clock(),
                        checkSucceeded = true,
                        apkUrl = result.release.apkUrl,
                    ),
                )
                UpdateCheckOutcome.CHECK_COMPLETED
            }
            ReleaseFetchResult.NoNetwork -> UpdateCheckOutcome.NO_NETWORK
            ReleaseFetchResult.Timeout -> UpdateCheckOutcome.TIMEOUT
            ReleaseFetchResult.RateLimited -> {
                preferencesStore.recordFailedUpdateCheck(clock())
                UpdateCheckOutcome.RATE_LIMITED
            }
            ReleaseFetchResult.NotFound -> {
                preferencesStore.recordFailedUpdateCheck(clock())
                UpdateCheckOutcome.NOT_FOUND
            }
            is ReleaseFetchResult.ApiError -> {
                preferencesStore.recordFailedUpdateCheck(clock())
                UpdateCheckOutcome.API_ERROR
            }
            ReleaseFetchResult.Error -> {
                preferencesStore.recordFailedUpdateCheck(clock())
                UpdateCheckOutcome.CHECK_FAILED
            }
        }
    }

    override suspend fun dismissUpdate(version: String) {
        preferencesStore.dismissUpdate(version)
    }

    private fun UserPreferences.toStatus(): UpdateStatus {
        val info = updateInfo ?: return UpdateStatus.NotCheckedYet
        return when {
            !info.checkSucceeded && info.latestVersion.isBlank() -> UpdateStatus.NotCheckedYet
            VersionComparator.isNewer(info.latestVersion, currentVersion) -> UpdateStatus.Available(
                version = info.latestVersion,
                notes = info.notes,
                htmlUrl = info.htmlUrl,
                checkedAtEpochMillis = info.checkedAtEpochMillis,
                dismissed = dismissedUpdateVersion == info.latestVersion,
                apkUrl = info.apkUrl,
            )
            else -> UpdateStatus.UpToDate(
                version = info.latestVersion,
                checkedAtEpochMillis = info.checkedAtEpochMillis,
                verified = info.checkSucceeded,
            )
        }
    }
}
