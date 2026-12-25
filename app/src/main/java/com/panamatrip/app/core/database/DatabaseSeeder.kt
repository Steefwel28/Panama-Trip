package com.panamatrip.app.core.database

import androidx.room.withTransaction
import com.panamatrip.app.core.database.entity.CollectionEntity
import com.panamatrip.app.core.database.entity.CollectionPostEntity
import com.panamatrip.app.core.database.entity.CommentEntity
import com.panamatrip.app.core.database.entity.DestinationEntity
import com.panamatrip.app.core.database.entity.GuideEntity
import com.panamatrip.app.core.database.entity.PostEntity
import com.panamatrip.app.core.database.entity.ReviewEntity
import com.panamatrip.app.core.database.entity.VehicleReportEntity
import com.panamatrip.app.core.database.seed.SeedCatalog
import com.panamatrip.app.core.database.seed.SeedDestination
import com.panamatrip.app.core.database.seed.SeedGuide
import com.panamatrip.app.core.database.seed.SeedReview
import com.panamatrip.app.core.database.seed.SeedVehicleReport
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Precarga idempotente de la base editorial. Se ejecuta en el arranque desde
 * un scope de aplicación, nunca desde la UI. [topUpDestinations] completa
 * instalaciones ya sembradas (p. ej. v0.10.1) con los destinos que hayan
 * llegado al catálogo después.
 */
class DatabaseSeeder(
    private val database: PanamaTripDatabase,
    /** Envoltorio de transacción inyectable: los tests JVM corren el bloque directo. */
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { body ->
        database.withTransaction { body() }
    },
) {

    suspend fun seedIfEmpty(now: Long = System.currentTimeMillis()) {
        seedDestinations()
        seedVehicleReports(now)
        seedPosts(now)
        seedComments(now)
        seedCollections(now)
        seedReviews(now)
        seedGuides()
    }

    /**
     * Completado idempotente para instalaciones existentes: dentro de una
     * transacción inserta los destinos del catálogo que falten (con sus
     * reportes vehiculares, reseñas y guías), sin tocar lo ya sembrado ni
     * duplicar nada. Seguro llamarlo en cada arranque.
     */
    suspend fun topUpDestinations(now: Long = System.currentTimeMillis()) {
        runInTransaction {
            val missing = SeedCatalog.destinations.filter { seed ->
                database.destinationDao().getById(seed.id) == null
            }
            if (missing.isNotEmpty()) {
                // Mapeo del catálogo completo una sola vez: los índices de
                // reportes preservan las marcas de tiempo de una siembra fresca.
                val vehicleReports = SeedCatalog.vehicleReports
                    .mapIndexed { index, report -> report.toEntity(now, index) }
                val reviews = SeedCatalog.reviews.map { it.toEntity(now) }
                val guides = SeedCatalog.guides.map { it.toEntity() }
                missing.forEach { seed ->
                    database.destinationDao().insertAll(listOf(seed.toEntity()))
                    database.vehicleReportDao()
                        .insertAll(vehicleReports.filter { it.destinationId == seed.id })
                    database.reviewDao().insertAll(reviews.filter { it.destinationId == seed.id })
                    database.guideDao().insertAll(guides.filter { it.destinationId == seed.id })
                }
            }
            // Refresco editorial idempotente de La Silampa (v0.12.1: Calobre/Veraguas,
            // terreno rocoso y sabana abierta) para instalaciones que venían de v0.11.0.
            val existingSilampa = database.destinationDao().getById(LA_SILAMPA_ID)
            if (existingSilampa != null && existingSilampa.province != VERAGUAS_PROVINCE) {
                val updated = SeedCatalog.destinations.firstOrNull { it.id == LA_SILAMPA_ID }
                if (updated != null) {
                    database.destinationDao().insertAll(listOf(updated.toEntity()))
                }
            }
            // Refresco editorial idempotente de Bahía de Portobelo a ecosistema costero (v0.12.8).
            val existingPortobelo = database.destinationDao().getById(PORTOBELO_ID)
            if (existingPortobelo != null && existingPortobelo.ecosystem != COAST_ECOSYSTEM) {
                val updated = SeedCatalog.destinations.firstOrNull { it.id == PORTOBELO_ID }
                if (updated != null) {
                    database.destinationDao().insertAll(listOf(updated.toEntity()))
                }
            }
        }
    }

    private suspend fun seedDestinations() {
        if (database.destinationDao().count() > 0) return
        database.destinationDao().insertAll(SeedCatalog.destinations.map { it.toEntity() })
    }

    private suspend fun seedVehicleReports(now: Long) {
        if (database.vehicleReportDao().count() > 0) return
        database.vehicleReportDao().insertAll(
            SeedCatalog.vehicleReports.mapIndexed { index, report -> report.toEntity(now, index) },
        )
    }

    private suspend fun seedPosts(now: Long) {
        if (database.postDao().count() > 0) return
        val zone = ZoneId.systemDefault()
        val posts = SeedCatalog.posts.mapIndexed { index, seed ->
            val createdAt = now - seed.visitedDaysAgo * MILLIS_PER_DAY
            val visit = Instant.ofEpochMilli(createdAt).atZone(zone)
            PostEntity(
                id = seed.id,
                destinationId = seed.destinationId,
                authorName = seed.authorName,
                authorRole = seed.authorRole,
                authorInitials = seed.authorInitials,
                caption = seed.caption,
                imageUrl = seed.imageUrl,
                visitedYear = visit.year,
                visitedMonth = visit.monthValue,
                vehicleUsed = seed.vehicleUsed.name,
                walkDistanceMeters = seed.walkDistanceMeters,
                walkMinutes = seed.walkMinutes,
                activityTag = seed.activityTag,
                baseLikeCount = seed.baseLikeCount,
                createdAt = createdAt - index * MILLIS_PER_MINUTE,
            )
        }
        database.postDao().insertAll(posts)
    }

    private suspend fun seedComments(now: Long) {
        if (database.postDao().commentCount() > 0) return
        database.postDao().insertComments(
            SeedCatalog.comments.map { seed ->
                CommentEntity(
                    id = seed.id,
                    postId = seed.postId,
                    authorName = seed.authorName,
                    body = seed.body,
                    terrainStatus = seed.terrainStatus?.name,
                    createdAt = now - seed.daysAgo * MILLIS_PER_DAY,
                )
            },
        )
    }

    private suspend fun seedCollections(now: Long) {
        if (database.collectionDao().count() > 0) return
        database.collectionDao().insertCollections(
            SeedCatalog.collections.map { seed ->
                CollectionEntity(
                    id = seed.id,
                    name = seed.name,
                    symbol = seed.symbol,
                    sortOrder = seed.sortOrder,
                    createdAt = now,
                )
            },
        )
        database.collectionDao().insertEntries(
            SeedCatalog.collections.flatMap { collection ->
                collection.postIds.map { postId ->
                    CollectionPostEntity(
                        collectionId = collection.id,
                        postId = postId,
                        savedAt = now,
                    )
                }
            },
        )
    }

    private suspend fun seedReviews(now: Long) {
        if (database.reviewDao().count() > 0) return
        database.reviewDao().insertAll(SeedCatalog.reviews.map { it.toEntity(now) })
    }

    private suspend fun seedGuides() {
        if (database.guideDao().count() > 0) return
        database.guideDao().insertAll(SeedCatalog.guides.map { it.toEntity() })
    }

    private fun SeedDestination.toEntity() = DestinationEntity(
        id = id,
        name = name,
        province = province,
        ecosystem = ecosystem.name,
        summary = summary,
        description = description,
        accessNotes = accessNotes,
        parkingLatitude = parkingLatitude,
        parkingLongitude = parkingLongitude,
        attractionLatitude = attractionLatitude,
        attractionLongitude = attractionLongitude,
        heroImageUrl = heroImageUrl,
        walkDistanceMeters = walkDistanceMeters,
        walkMinutes = walkMinutes,
        elevationGainMeters = elevationGainMeters,
        recommendedVehicle = recommendedVehicle.name,
        featuredOrder = featuredOrder,
        movilSignal = movilSignal.name,
        tigoSignal = tigoSignal.name,
    )

    private fun SeedVehicleReport.toEntity(now: Long, index: Int) = VehicleReportEntity(
        id = id,
        destinationId = destinationId,
        vehicleType = vehicle.name,
        verdict = verdict.name,
        authorName = authorName,
        createdAt = now - index * MILLIS_PER_HOUR,
    )

    private fun SeedReview.toEntity(now: Long): ReviewEntity {
        val visitEpoch = now - daysAgo * MILLIS_PER_DAY
        return ReviewEntity(
            id = id,
            destinationId = destinationId,
            authorName = authorName,
            authorRole = authorRole,
            rating = rating,
            body = body,
            visitLabel = VISIT_LABEL_FORMATTER
                .format(Instant.ofEpochMilli(visitEpoch).atZone(ZoneId.systemDefault())),
            createdAt = visitEpoch,
        )
    }

    private fun SeedGuide.toEntity() = GuideEntity(
        id = id,
        destinationId = destinationId,
        name = name,
        headline = headline,
        languages = languages.joinToString(separator = LANGUAGE_SEPARATOR),
        rateCents = rateCents,
        verified = verified,
        whatsappNumber = whatsappNumber,
    )

    private companion object {
        const val LA_SILAMPA_ID = "la-silampa"
        const val VERAGUAS_PROVINCE = "Veraguas"
        const val PORTOBELO_ID = "bahia-portobelo"
        const val COAST_ECOSYSTEM = "COAST"
        const val MILLIS_PER_MINUTE = 60_000L
        const val MILLIS_PER_HOUR = 3_600_000L
        const val MILLIS_PER_DAY = 86_400_000L
        const val LANGUAGE_SEPARATOR = ","
        val VISIT_LABEL_FORMATTER =
            DateTimeFormatter.ofPattern("MM/yyyy", Locale.forLanguageTag("es-PA"))
    }
}
