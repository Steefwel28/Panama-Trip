package com.panamatrip.app.core.database

import com.panamatrip.app.core.database.dao.BadgeAchievementDao
import com.panamatrip.app.core.database.dao.CollectionDao
import com.panamatrip.app.core.database.dao.CollectionEntryProjection
import com.panamatrip.app.core.database.dao.CommentCountProjection
import com.panamatrip.app.core.database.dao.CommentLikeStatProjection
import com.panamatrip.app.core.database.dao.DestinationDao
import com.panamatrip.app.core.database.dao.GuideDao
import com.panamatrip.app.core.database.dao.GuideWithDestinationProjection
import com.panamatrip.app.core.database.dao.PostDao
import com.panamatrip.app.core.database.dao.PostWithMedia
import com.panamatrip.app.core.database.dao.ReferenceRouteDao
import com.panamatrip.app.core.database.dao.ReviewDao
import com.panamatrip.app.core.database.dao.RoutePlanDao
import com.panamatrip.app.core.database.dao.SignalReportDao
import com.panamatrip.app.core.database.dao.TrackDao
import com.panamatrip.app.core.database.dao.VehicleReportDao
import com.panamatrip.app.core.database.entity.CollectionEntity
import com.panamatrip.app.core.database.entity.CollectionPostEntity
import com.panamatrip.app.core.database.entity.CommentEntity
import com.panamatrip.app.core.database.entity.CommentLikeEntity
import com.panamatrip.app.core.database.entity.DestinationEntity
import com.panamatrip.app.core.database.entity.GuideEntity
import com.panamatrip.app.core.database.entity.PostEntity
import com.panamatrip.app.core.database.entity.PostLikeEntity
import com.panamatrip.app.core.database.entity.PostMediaEntity
import com.panamatrip.app.core.database.entity.ReviewEntity
import com.panamatrip.app.core.database.entity.VehicleReportEntity
import com.panamatrip.app.core.database.seed.SeedCatalog
import androidx.room.InvalidationTracker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LA_SILAMPA = "la-silampa"
private const val NOW = 1_767_000_000_000L
private const val SEEDER_FAKE_STUB = "Método no usado por DatabaseSeeder"

/**
 * Prueba JVM del ciclo de siembra + completado del catálogo:
 * 1. DB vacía → `seedIfEmpty` siembra el catálogo completo, La Silampa
 *    incluida.
 * 2. Instalación v0.10.1 (catálogo viejo sin La Silampa) →
 *    `topUpDestinations` inserta solo lo faltante, con sus reportes,
 *    reseñas y guía, dentro de una sola transacción.
 * 3. Segunda ejecución del top-up → no duplica nada.
 */
class DatabaseSeederTopUpTest {

    @Test
    fun `base de datos vacia recibe el catalogo completo con la silampa`() = runTest {
        val db = FakeSeederDatabase()
        val seeder = DatabaseSeeder(db, runInTransaction = { body -> body() })

        seeder.seedIfEmpty(now = NOW)

        assertEquals(SeedCatalog.destinations.size, db.destinations.rows.size)
        assertEquals(SeedCatalog.vehicleReports.size, db.vehicleReports.rows.size)
        assertEquals(SeedCatalog.reviews.size, db.reviews.rows.size)
        assertEquals(SeedCatalog.guides.size, db.guides.rows.size)
        assertTrue("La Silampa debe existir tras la siembra completa", db.destinations.anyId(LA_SILAMPA))
    }

    @Test
    fun `instalacion v0_10_1 sin la silampa recibe solo lo faltante`() = runTest {
        val db = FakeSeederDatabase()
        val seeder = DatabaseSeeder(db, runInTransaction = { body -> body() })
        seeder.seedIfEmpty(now = NOW)
        // Simula el catálogo v0.10.1: ese destino (y lo suyo) no existía.
        db.removeDestinationTree(LA_SILAMPA)

        seeder.topUpDestinations(now = NOW + 1)

        // La Silampa regresa con sus reportes, reseñas y guía.
        assertTrue(db.destinations.anyId(LA_SILAMPA))
        assertEquals(
            SeedCatalog.vehicleReports.count { it.destinationId == LA_SILAMPA },
            db.vehicleReports.rows.count { it.destinationId == LA_SILAMPA },
        )
        assertEquals(
            SeedCatalog.reviews.count { it.destinationId == LA_SILAMPA },
            db.reviews.rows.count { it.destinationId == LA_SILAMPA },
        )
        assertEquals(
            SeedCatalog.guides.count { it.destinationId == LA_SILAMPA },
            db.guides.rows.count { it.destinationId == LA_SILAMPA },
        )
        // Nada más se movió: los totales quedan como el catálogo completo.
        assertEquals(SeedCatalog.destinations.size, db.destinations.rows.size)
        assertEquals(SeedCatalog.vehicleReports.size, db.vehicleReports.rows.size)
        assertEquals(SeedCatalog.reviews.size, db.reviews.rows.size)
        assertEquals(SeedCatalog.guides.size, db.guides.rows.size)
    }

    @Test
    fun `top up repetido no duplica nada`() = runTest {
        val db = FakeSeederDatabase()
        val seeder = DatabaseSeeder(db, runInTransaction = { body -> body() })
        seeder.seedIfEmpty(now = NOW)
        db.removeDestinationTree(LA_SILAMPA)
        seeder.topUpDestinations(now = NOW + 1)

        seeder.topUpDestinations(now = NOW + 2)

        assertEquals(SeedCatalog.destinations.size, db.destinations.rows.size)
        assertEquals(SeedCatalog.vehicleReports.size, db.vehicleReports.rows.size)
        assertEquals(SeedCatalog.reviews.size, db.reviews.rows.size)
        assertEquals(SeedCatalog.guides.size, db.guides.rows.size)
        assertEquals(db.vehicleReports.rows.size, db.vehicleReports.rows.distinctBy { it.id }.size)
        assertEquals(db.reviews.rows.size, db.reviews.rows.distinctBy { it.id }.size)
        assertEquals(db.guides.rows.size, db.guides.rows.distinctBy { it.id }.size)
    }
}

/** Base falsa en JVM: solo los DAO que toca el seeder; el resto revienta si se usa. */
private class FakeSeederDatabase : PanamaTripDatabase() {
    val destinations = FakeDestinationDao()
    val vehicleReports = FakeVehicleReportDao()
    val posts = FakePostDao()
    val collections = FakeCollectionDao()
    val reviews = FakeReviewDao()
    val guides = FakeGuideDao()

    override fun destinationDao(): DestinationDao = destinations

    override fun vehicleReportDao(): VehicleReportDao = vehicleReports

    override fun postDao(): PostDao = posts

    override fun collectionDao(): CollectionDao = collections

    override fun reviewDao(): ReviewDao = reviews

    override fun guideDao(): GuideDao = guides

    override fun routePlanDao(): RoutePlanDao = error(SEEDER_FAKE_STUB)

    override fun trackDao(): TrackDao = error(SEEDER_FAKE_STUB)

    override fun badgeAchievementDao(): BadgeAchievementDao = error(SEEDER_FAKE_STUB)

    override fun signalReportDao(): SignalReportDao = error(SEEDER_FAKE_STUB)

    override fun referenceRouteDao(): ReferenceRouteDao = error(SEEDER_FAKE_STUB)

    override fun createInvalidationTracker(): InvalidationTracker = error(SEEDER_FAKE_STUB)

    override fun clearAllTables() {}

    /** Simula una instalación v0.10.1: arranca el destino y todo lo suyo. */
    fun removeDestinationTree(destinationId: String) {
        destinations.rows.removeAll { it.id == destinationId }
        vehicleReports.rows.removeAll { it.destinationId == destinationId }
        reviews.rows.removeAll { it.destinationId == destinationId }
        guides.rows.removeAll { it.destinationId == destinationId }
    }
}

private class FakeDestinationDao : DestinationDao {
    val rows = mutableListOf<DestinationEntity>()

    fun anyId(id: String) = rows.any { it.id == id }

    override fun observeAll(): Flow<List<DestinationEntity>> = error(SEEDER_FAKE_STUB)

    override fun observeById(id: String): Flow<DestinationEntity?> = error(SEEDER_FAKE_STUB)

    override suspend fun getById(id: String): DestinationEntity? = rows.firstOrNull { it.id == id }

    override suspend fun getAll(): List<DestinationEntity> = rows.toList()

    override suspend fun count(): Int = rows.size

    override suspend fun insertAll(items: List<DestinationEntity>) {
        rows += items
    }
}

private class FakeVehicleReportDao : VehicleReportDao {
    val rows = mutableListOf<VehicleReportEntity>()

    override fun observeAll(): Flow<List<VehicleReportEntity>> = error(SEEDER_FAKE_STUB)

    override suspend fun insertAll(items: List<VehicleReportEntity>) {
        rows += items
    }

    override suspend fun count(): Int = rows.size

    override suspend fun deleteByAuthorForDestination(destinationId: String, authorName: String) =
        error(SEEDER_FAKE_STUB)
}

private class FakeReviewDao : ReviewDao {
    val rows = mutableListOf<ReviewEntity>()

    override fun observeAll(): Flow<List<ReviewEntity>> = error(SEEDER_FAKE_STUB)

    override fun observeForDestination(destinationId: String): Flow<List<ReviewEntity>> =
        error(SEEDER_FAKE_STUB)

    override suspend fun findForAuthor(destinationId: String, authorName: String): ReviewEntity? =
        rows.firstOrNull { it.destinationId == destinationId && it.authorName == authorName }

    override suspend fun insertAll(items: List<ReviewEntity>) {
        rows += items
    }

    override suspend fun insert(review: ReviewEntity) {
        rows += review
    }

    override suspend fun count(): Int = rows.size
}

private class FakeGuideDao : GuideDao {
    val rows = mutableListOf<GuideEntity>()

    override fun observeAll(): Flow<List<GuideWithDestinationProjection>> = error(SEEDER_FAKE_STUB)

    override fun observeForDestination(destinationId: String): Flow<List<GuideWithDestinationProjection>> =
        error(SEEDER_FAKE_STUB)

    override suspend fun insertAll(items: List<GuideEntity>) {
        rows += items
    }

    override suspend fun count(): Int = rows.size
}

private class FakePostDao : PostDao {
    val posts = mutableListOf<PostEntity>()
    val comments = mutableListOf<CommentEntity>()

    override fun observeAll(): Flow<List<PostEntity>> = error(SEEDER_FAKE_STUB)

    override fun observeAllWithMedia(): Flow<List<PostWithMedia>> = error(SEEDER_FAKE_STUB)

    override suspend fun getById(id: String): PostEntity? = posts.firstOrNull { it.id == id }

    override fun observeLikedPostIds(): Flow<List<String>> = error(SEEDER_FAKE_STUB)

    override fun observeCommentCounts(): Flow<List<CommentCountProjection>> = error(SEEDER_FAKE_STUB)

    override fun observeComments(postId: String): Flow<List<CommentEntity>> = error(SEEDER_FAKE_STUB)

    override suspend fun insertAll(items: List<PostEntity>) {
        posts += items
    }

    override suspend fun insertPost(post: PostEntity) {
        posts += post
    }

    override suspend fun insertMedia(items: List<PostMediaEntity>) = error(SEEDER_FAKE_STUB)

    override suspend fun insertLike(like: PostLikeEntity) = error(SEEDER_FAKE_STUB)

    override suspend fun upsertLike(like: PostLikeEntity) = error(SEEDER_FAKE_STUB)

    override suspend fun isLiked(postId: String): Int = error(SEEDER_FAKE_STUB)

    override suspend fun deleteLike(postId: String) = error(SEEDER_FAKE_STUB)

    override suspend fun insertComment(comment: CommentEntity) {
        comments += comment
    }

    override suspend fun insertComments(items: List<CommentEntity>) {
        comments += items
    }

    override fun observeCommentLikeStats(postId: String, author: String): Flow<List<CommentLikeStatProjection>> =
        error(SEEDER_FAKE_STUB)

    override suspend fun upsertCommentLike(like: CommentLikeEntity) = error(SEEDER_FAKE_STUB)

    override suspend fun isCommentLiked(commentId: String, author: String): Int =
        error(SEEDER_FAKE_STUB)

    override suspend fun deleteCommentLike(commentId: String, author: String) =
        error(SEEDER_FAKE_STUB)

    override suspend fun count(): Int = posts.size

    override suspend fun commentCount(): Int = comments.size
}

private class FakeCollectionDao : CollectionDao {
    val collections = mutableListOf<CollectionEntity>()
    val entries = mutableListOf<CollectionPostEntity>()

    override fun observeCollections(): Flow<List<CollectionEntity>> = error(SEEDER_FAKE_STUB)

    override fun observeEntries(): Flow<List<CollectionEntryProjection>> = error(SEEDER_FAKE_STUB)

    override fun observeSavedPostIds(): Flow<List<String>> = error(SEEDER_FAKE_STUB)

    override suspend fun insertCollections(items: List<CollectionEntity>) {
        collections += items
    }

    override suspend fun insertEntry(entry: CollectionPostEntity) {
        entries += entry
    }

    override suspend fun hasEntry(collectionId: String, postId: String): Int =
        entries.count { it.collectionId == collectionId && it.postId == postId }

    override suspend fun deleteEntry(collectionId: String, postId: String) = error(SEEDER_FAKE_STUB)

    override suspend fun insertEntries(items: List<CollectionPostEntity>) {
        entries += items
    }

    override suspend fun count(): Int = collections.size
}
