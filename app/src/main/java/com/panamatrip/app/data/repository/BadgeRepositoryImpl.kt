package com.panamatrip.app.data.repository

import com.panamatrip.app.core.database.dao.BadgeAchievementDao
import com.panamatrip.app.core.database.dao.DestinationDao
import com.panamatrip.app.core.database.dao.TrackDao
import com.panamatrip.app.core.database.entity.BadgeAchievementEntity
import com.panamatrip.app.domain.passport.BadgeAchievement
import com.panamatrip.app.domain.passport.BadgeCounter
import com.panamatrip.app.domain.passport.HikeEvidence
import com.panamatrip.app.domain.repository.BadgeRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Conteo acumulado de insignias (xN). La siembra es idempotente: se recalcula
 * desde los tracks COMPLETED reales del usuario, solo sube (nunca degrada ni
 * inventa logros) y marca «Nuevo» únicamente lo que acaba de crecer.
 */
class BadgeRepositoryImpl(
    private val trackDao: TrackDao,
    private val destinationDao: DestinationDao,
    private val badgeDao: BadgeAchievementDao,
    private val ioDispatcher: CoroutineDispatcher,
) : BadgeRepository {

    override fun observeBadges(): Flow<List<BadgeAchievement>> =
        badgeDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun syncFromHistory() = withContext(ioDispatcher) {
        val provinceById = destinationDao.getAll().associate { it.id to it.province }
        val tracks = trackDao.getCompleted()
        val hikes = tracks.map { track ->
            HikeEvidence(
                province = track.destinationId?.let { provinceById[it] },
                startedAtEpochMillis = track.startedAt,
                elevationGainMeters = track.elevationGainMeters,
                finishedAtEpochMillis = track.finishedAt,
            )
        }
        val odometerMeters = tracks.sumOf { track ->
            if (track.evidenceAvailable) track.validWalkingDistanceMeters else track.distanceMeters
        }
        val computed = BadgeCounter.count(hikes, odometerMeters)
        val storedById = badgeDao.getAll().associateBy { it.badgeId }

        val updates = computed.mapNotNull { count ->
            val stored = storedById[count.badgeId]
            when {
                stored == null -> count.toEntity(isNew = true)
                count.count > stored.count -> count.toEntity(isNew = true)
                // Mismo conteo: se conserva la fila tal cual (no se apaga un Nuevo vigente).
                else -> null
            }
        }
        if (updates.isNotEmpty()) badgeDao.upsertAll(updates)
    }

    override suspend fun clearNewFlags() = withContext(ioDispatcher) {
        badgeDao.clearNewFlags()
    }

    private fun BadgeAchievementEntity.toDomain(): BadgeAchievement = BadgeAchievement(
        badgeId = badgeId,
        count = count,
        lastEarnedEpochMillis = lastEarnedEpochMillis,
        isNew = isNew,
    )

    private fun com.panamatrip.app.domain.passport.BadgeCount.toEntity(isNew: Boolean) =
        BadgeAchievementEntity(
            badgeId = badgeId,
            count = count,
            lastEarnedEpochMillis = lastEarnedEpochMillis,
            isNew = isNew,
        )
}
