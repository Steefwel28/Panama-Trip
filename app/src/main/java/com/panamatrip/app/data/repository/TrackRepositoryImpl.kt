package com.panamatrip.app.data.repository

import androidx.room.withTransaction
import com.panamatrip.app.core.database.PanamaTripDatabase
import com.panamatrip.app.data.mapper.toDomain
import com.panamatrip.app.data.mapper.toEntity
import com.panamatrip.app.data.mapper.toPointData
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.model.TrackPoint
import com.panamatrip.app.domain.model.TrackProgress
import com.panamatrip.app.domain.model.TrackStatus
import com.panamatrip.app.domain.repository.TrackRepository
import com.panamatrip.app.domain.repository.TrackExportRepository
import com.panamatrip.app.domain.repository.ExportFormat
import com.panamatrip.app.domain.track.TrackExportException
import com.panamatrip.app.domain.track.TrackExporter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Persistencia de recorridos GPS. Todas las escrituras que tocan cabecera y
 * puntos pasan por `withTransaction` para que un cierre abrupto nunca deje un
 * track a medias con métricas que no correspondan a sus puntos. También cumple
 * el contrato de exportación de [TrackExportRepository] con el mismo método.
 */
class TrackRepositoryImpl(
    private val database: PanamaTripDatabase,
    private val cacheDir: File,
    private val ioDispatcher: CoroutineDispatcher,
) : TrackRepository, TrackExportRepository {

    private val trackDao = database.trackDao()

    override fun observeTracks(): Flow<List<RecordedTrack>> =
        trackDao.observeAll().map { tracks -> tracks.map { it.toDomain() } }

    override fun observeTrackPoints(trackId: String): Flow<List<TrackPoint>> =
        trackDao.observePoints(trackId).map { points -> points.map { it.toDomain() } }

    override suspend fun save(track: RecordedTrack) {
        database.withTransaction {
            trackDao.insertTrack(track.toEntity())
            insertPoints(track.id, track.points)
            promoteReferenceRoutes(track)
        }
    }

    override suspend fun startTrack(track: RecordedTrack) {
        database.withTransaction {
            trackDao.insertTrack(track.copy(status = TrackStatus.IN_PROGRESS).toEntity())
            insertPoints(track.id, track.points)
        }
    }

    override suspend fun persistBatch(
        trackId: String,
        points: List<TrackPoint>,
        progress: TrackProgress,
    ) {
        database.withTransaction {
            // La secuencia viene fijada por el motor al capturar: un reintento
            // del mismo lote reemplaza las mismas filas en lugar de duplicarlas.
            insertPoints(trackId, points)
            trackDao.updateProgress(
                trackId = trackId,
                status = progress.status.name,
                finishedAt = progress.finishedAtEpochMillis,
                distanceMeters = progress.distanceMeters,
                activeDurationMillis = progress.activeDurationMillis,
                averageSpeedKmh = progress.averageSpeedKmh,
                elevationGainMeters = progress.elevationGainMeters,
                pointCount = progress.pointCount,
            )
        }
    }

    override suspend fun updateProgress(trackId: String, progress: TrackProgress) {
        database.withTransaction {
            trackDao.updateProgress(
                trackId = trackId,
                status = progress.status.name,
                finishedAt = progress.finishedAtEpochMillis,
                distanceMeters = progress.distanceMeters,
                activeDurationMillis = progress.activeDurationMillis,
                averageSpeedKmh = progress.averageSpeedKmh,
                elevationGainMeters = progress.elevationGainMeters,
                pointCount = progress.pointCount,
            )
        }
    }

    override suspend fun findResumable(): List<RecordedTrack> =
        database.withTransaction {
            trackDao.findResumable().map { entity ->
                entity.toDomain(trackDao.getPoints(entity.id))
            }
        }

    override suspend fun discard(trackId: String) {
        database.withTransaction {
            trackDao.deletePoints(trackId)
            trackDao.deleteTrack(trackId)
        }
    }

    override suspend fun exportTrack(trackId: String, format: ExportFormat): File =
        withContext(ioDispatcher) {
            val track = trackDao.getTrack(trackId)
            if (track == null) {
                throw TrackExportException("Track inexistente: $trackId")
            }
            val points = trackDao.getPoints(trackId)
            if (points.isEmpty()) {
                throw TrackExportException("Track sin puntos: $trackId")
            }
            val name = track.destinationName ?: trackId
            val content = when (format) {
                ExportFormat.GPX -> TrackExporter.buildGpx(name, points.map { it.toPointData() })
                ExportFormat.GEOJSON ->
                    TrackExporter.buildGeoJson(name, points.map { it.toPointData() })
            }
            purgeStaleExportFiles(now = System.currentTimeMillis())
            File(cacheDir, "track_$trackId.${format.fileExtension}").apply { writeText(content) }
        }

    /**
     * La primera pista real completada del destino confirma sus rutas de
     * referencia: REFERENCE pasa a GPS_VERIFIED dentro de la misma
     * transacción que guarda el track.
     */
    private suspend fun promoteReferenceRoutes(track: RecordedTrack) {
        val destinationId = track.destinationId ?: return
        if (track.status != TrackStatus.COMPLETED) return
        database.referenceRouteDao().promoteToGpsVerified(destinationId)
    }

    private suspend fun insertPoints(
        trackId: String,
        points: List<TrackPoint>,
    ) {
        if (points.isEmpty()) return
        trackDao.insertPoints(points.map { point -> point.toEntity(trackId) })
    }

    /**
     * Los archivos de exportación son desechables: se borra lo que supere la
     * semana para que `cacheDir` no acumule un archivo por pista y formato
     * compartidos. Nunca se toca lo recién compartido.
     */
    private fun purgeStaleExportFiles(now: Long) {
        cacheDir.listFiles { file ->
            file.isFile && file.name.startsWith(EXPORT_FILE_PREFIX)
        }?.forEach { file ->
            if (now - file.lastModified() > EXPORT_TTL_MILLIS) file.delete()
        }
    }
}

private const val EXPORT_FILE_PREFIX = "track_"
private const val EXPORT_TTL_MILLIS = 7 * 24 * 60 * 60 * 1000L
