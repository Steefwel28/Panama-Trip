package com.panamatrip.app.data.repository

import com.panamatrip.app.core.datastore.PreferencesStore
import com.panamatrip.app.core.datastore.UpdateInfo
import com.panamatrip.app.core.datastore.UserPreferences
import com.panamatrip.app.data.update.ReleaseDataSource
import com.panamatrip.app.domain.update.RemoteRelease
import com.panamatrip.app.domain.update.VersionComparator
import com.panamatrip.app.domain.repository.UpdateRepository
import com.panamatrip.app.domain.repository.UpdateStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
     * Consulta GitHub y cachea el resultado. Un fallo de red NO borra el
     * caché anterior: solo refresca la marca de tiempo para que Configuración
     * pueda mostrar «última verificación: hace X» con el dato más fresco
     * que haya sobrevivido.
     */
    override suspend fun checkForUpdates(): UpdateStatus {
        val release: RemoteRelease? = dataSource.fetchLatest()
        if (release == null) {
            preferencesStore.recordFailedUpdateCheck(clock())
        } else {
            preferencesStore.recordUpdateCheck(
                UpdateInfo(
                    latestVersion = release.tag,
                    notes = release.notes,
                    htmlUrl = release.htmlUrl,
                    checkedAtEpochMillis = clock(),
                    checkSucceeded = true,
                ),
            )
        }
        return preferencesStore.preferences.first().toStatus()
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
            )
            else -> UpdateStatus.UpToDate(
                version = info.latestVersion,
                checkedAtEpochMillis = info.checkedAtEpochMillis,
                verified = info.checkSucceeded,
            )
        }
    }
}
