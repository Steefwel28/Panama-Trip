package com.panamatrip.app.data.repository

import android.content.Context
import android.content.Intent
import com.panamatrip.app.core.database.DatabaseSeeder
import com.panamatrip.app.core.database.PanamaTripDatabase
import com.panamatrip.app.core.datastore.PreferencesStore
import com.panamatrip.app.data.photo.PhotoInspector
import com.panamatrip.app.domain.repository.LocalDataWiper
import com.panamatrip.app.features.trackrecorder.service.LocationTrackingService
import com.panamatrip.app.features.trackrecorder.service.RecorderSession
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Borrado total de fábrica, en orden seguro:
 * 1. Detiene y descarta la grabación activa esperando a que el escritor del
 *    servicio publique `Idle` (canal de persistencia cerrado) o venza el plazo.
 * 2. Vacía Room por completo y re-siembra el catálogo editorial.
 * 3. Vacía DataStore (la app vuelve sola al onboarding).
 * 4. Borra los medios internos copiados (fotos de posts, avatar y portada).
 */
class RoomLocalDataWiper(
    private val appContext: Context,
    private val database: PanamaTripDatabase,
    private val seeder: DatabaseSeeder,
    private val preferencesStore: PreferencesStore,
    private val ioDispatcher: CoroutineDispatcher,
) : com.panamatrip.app.domain.repository.LocalDataWiper {

    override suspend fun wipeAll() = withContext(ioDispatcher) {
        // 1. Grabación activa: descartar y esperar el cierre del escritor.
        LocationTrackingService.discard(appContext)
        withTimeoutOrNull(SHUTDOWN_TIMEOUT_MILLIS) {
            LocationTrackingService.session.first { it is RecorderSession.Idle }
        }
        appContext.stopService(Intent(appContext, LocationTrackingService::class.java))

        // 2. Room de fábrica + catálogo editorial de nuevo.
        database.clearAllTables()
        seeder.seedIfEmpty()

        // 3. Preferencias vacías: onboarding incluido.
        preferencesStore.clearAll()

        // 4. Medios internos copiados por la app (fotos, avatar, portada).
        File(appContext.filesDir, PhotoInspector.PENDING_UPLOADS_DIR).deleteRecursively()
    }

    private companion object {
        /** Margen para el lote final del escritor del servicio. */
        const val SHUTDOWN_TIMEOUT_MILLIS = 5_000L
    }
}
