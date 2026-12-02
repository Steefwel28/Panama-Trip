package com.panamatrip.app.data.repository

import com.panamatrip.app.core.database.dao.DestinationDao
import com.panamatrip.app.core.database.dao.ReviewDao
import com.panamatrip.app.core.database.dao.SignalReportDao
import com.panamatrip.app.core.database.dao.VehicleReportDao
import com.panamatrip.app.data.mapper.toDomain
import com.panamatrip.app.data.mapper.toTrafficLightReport
import com.panamatrip.app.domain.model.Carrier
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.DestinationReview
import com.panamatrip.app.domain.model.SignalLevel
import com.panamatrip.app.domain.model.VehicleAccessSummary
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.ranking.VehicleReportFreshness
import com.panamatrip.app.domain.ranking.VehicleTrafficLight
import com.panamatrip.app.domain.repository.DestinationRepository
import androidx.room.withTransaction
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class DestinationRepositoryImpl(
    private val database: com.panamatrip.app.core.database.PanamaTripDatabase,
    private val destinationDao: DestinationDao,
    private val vehicleReportDao: VehicleReportDao,
    private val signalReportDao: SignalReportDao,
    private val reviewDao: ReviewDao,
    private val clock: () -> Long = System::currentTimeMillis,
) : DestinationRepository {

    override fun observeDestinations(): Flow<List<Destination>> = combine(
        destinationDao.observeAll(),
        vehicleReportDao.observeAll(),
        signalReportDao.observeAll(),
        reviewDao.observeAll(),
        clockTicker,
    ) { destinations, reports, signalReports, reviews, now ->
        val freshReports = reports.filter { report ->
            VehicleReportFreshness.isFresh(report.createdAt, now)
        }
        val accessByDestination: Map<String, Map<VehicleType, VehicleAccessSummary>> =
            freshReports.groupBy { it.destinationId }
                .mapValues { (_, destinationReports) ->
                    VehicleTrafficLight.aggregate(destinationReports.map { it.toTrafficLightReport() })
                }
        // Cobertura votada en sitio: gana el voto vigente más reciente por operadora.
        val signalsByDestination: Map<String, Map<Carrier, SignalLevel>> =
            signalReports
                .filter { VehicleReportFreshness.isFresh(it.createdAt, now) }
                .groupBy { it.destinationId }
                .mapValues { (_, destinationVotes) ->
                    destinationVotes
                        .groupBy { it.carrier }
                        .mapNotNull { (carrier, votes) ->
                            votes.maxByOrNull { it.createdAt }?.let { latest ->
                                runCatching { Carrier.valueOf(carrier) to SignalLevel.valueOf(latest.level) }
                                    .getOrNull()
                            }
                        }
                        .toMap()
                }
        val reviewsByDestination = reviews
            .groupBy { it.destinationId }
            .mapValues { (_, destinationReviews) -> destinationReviews.map { it.toDomain() } }

        destinations.map { entity ->
            entity.toDomain(
                access = accessByDestination[entity.id].orEmpty(),
                reviews = reviewsByDestination[entity.id].orEmpty(),
                signalOverrides = signalsByDestination[entity.id].orEmpty(),
            )
        }
    }

    override fun observeDestination(id: String): Flow<Destination?> =
        observeDestinations().map { destinations -> destinations.firstOrNull { it.id == id } }

    override fun observeReviews(destinationId: String): Flow<List<DestinationReview>> =
        reviewDao.observeForDestination(destinationId).map { reviews -> reviews.map { it.toDomain() } }

    override suspend fun rateDestination(
        destinationId: String,
        rating: Int,
        authorName: String,
        authorRole: String,
    ) {
        require(rating in MIN_RATING..MAX_RATING) { "La calificación debe ir de 1 a 5 estrellas" }
        // Escritura atómica: validar destino + buscar reseña previa + reemplazar.
        database.withTransaction {
            val destination = destinationDao.getById(destinationId) ?: return@withTransaction
            val existing = reviewDao.findForAuthor(destinationId, authorName)
            val now = clock()
            val visitDate = java.time.Instant.ofEpochMilli(now)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate()
            reviewDao.insert(
                com.panamatrip.app.core.database.entity.ReviewEntity(
                    id = existing?.id ?: "review-${java.util.UUID.randomUUID()}",
                    destinationId = destination.id,
                    authorName = authorName,
                    authorRole = authorRole,
                    rating = rating,
                    body = existing?.body.orEmpty(),
                    visitLabel = existing?.visitLabel
                        ?: com.panamatrip.app.core.designsystem.labels.monthYearLabel(
                            visitDate.monthValue,
                            visitDate.year,
                        ),
                    createdAt = now,
                ),
            )
        }
    }

    /**
     * Emite cada minuto para que la caducidad de 48 h sea en vivo: un reporte
     * deja de pesar en el semáforo sin reiniciar la app.
     */
    private val clockTicker: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(EXPIRY_TICK_MILLIS)
        }
    }

    private companion object {
        const val EXPIRY_TICK_MILLIS = 60_000L
        const val MIN_RATING = 1
        const val MAX_RATING = 5
    }
}
