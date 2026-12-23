package com.panamatrip.app.core.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import com.panamatrip.app.core.database.entity.BadgeAchievementEntity
import com.panamatrip.app.core.database.entity.CollectionEntity
import com.panamatrip.app.core.database.entity.CollectionPostEntity
import com.panamatrip.app.core.database.entity.CommentEntity
import com.panamatrip.app.core.database.entity.CommentLikeEntity
import com.panamatrip.app.core.database.entity.DestinationEntity
import com.panamatrip.app.core.database.entity.GuideEntity
import com.panamatrip.app.core.database.entity.PostEntity
import com.panamatrip.app.core.database.entity.PostLikeEntity
import com.panamatrip.app.core.database.entity.PostMediaEntity
import com.panamatrip.app.core.database.entity.ReferenceRouteEntity
import com.panamatrip.app.core.database.entity.ReferenceRoutePointEntity
import com.panamatrip.app.core.database.entity.ReviewEntity
import com.panamatrip.app.core.database.entity.RoutePlanEntity
import com.panamatrip.app.core.database.entity.SignalReportEntity
import com.panamatrip.app.core.database.entity.TrackEntity
import com.panamatrip.app.core.database.entity.TrackPointEntity
import com.panamatrip.app.core.database.entity.VehicleReportEntity
import kotlinx.coroutines.flow.Flow

data class CommentCountProjection(
    val postId: String,
    val total: Int,
)

/** Conteo de likes por comentario + bandera de like propio del autor actual. */
data class CommentLikeStatProjection(
    val commentId: String,
    val likeCount: Int,
    val likedByMe: Int,
)

data class CollectionEntryProjection(
    val collectionId: String,
    val postId: String,
    /** Último guardado del post en esa colección; alimenta el orden cronológico. */
    val savedAt: Long,
)

/** Publicación con su carrusel ordenado; la cabecera sigue en `posts`. */
data class PostWithMedia(
    @Embedded val post: PostEntity,
    @Relation(parentColumn = "id", entityColumn = "postId")
    val media: List<PostMediaEntity>,
)

@Dao
interface DestinationDao {
    @Query("SELECT * FROM destinations ORDER BY featuredOrder ASC")
    fun observeAll(): Flow<List<DestinationEntity>>

    @Query("SELECT * FROM destinations WHERE id = :id")
    fun observeById(id: String): Flow<DestinationEntity?>

    @Query("SELECT * FROM destinations WHERE id = :id")
    suspend fun getById(id: String): DestinationEntity?

    @Query("SELECT * FROM destinations")
    suspend fun getAll(): List<DestinationEntity>

    @Query("SELECT COUNT(*) FROM destinations")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<DestinationEntity>)
}

@Dao
interface VehicleReportDao {
    @Query("SELECT * FROM vehicle_reports")
    fun observeAll(): Flow<List<VehicleReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<VehicleReportEntity>)

    @Query("SELECT COUNT(*) FROM vehicle_reports")
    suspend fun count(): Int

    @Query(
        "DELETE FROM vehicle_reports WHERE destinationId = :destinationId " +
            "AND authorName = :authorName",
    )
    suspend fun deleteByAuthorForDestination(
        destinationId: String,
        authorName: String,
    )

    /**
     * Un solo reporte vigente por autor y destino: cada dispositivo
     * actualiza (sobrescribe) el suyo en lugar de apilar votos. La versión de
     * lista atómica cubre la vía cerrada (una fila por vehículo).
     */
    @Transaction
    suspend fun upsertForAuthor(
        destinationId: String,
        authorName: String,
        reports: List<VehicleReportEntity>,
    ) {
        deleteByAuthorForDestination(destinationId, authorName)
        insertAll(reports)
    }
}

@Dao
interface BadgeAchievementDao {
    @Query("SELECT * FROM badge_achievements")
    fun observeAll(): Flow<List<BadgeAchievementEntity>>

    @Query("SELECT * FROM badge_achievements")
    suspend fun getAll(): List<BadgeAchievementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<BadgeAchievementEntity>)

    @Query("UPDATE badge_achievements SET isNew = 0 WHERE isNew = 1")
    suspend fun clearNewFlags()
}

@Dao
interface SignalReportDao {
    @Query("SELECT * FROM signal_reports")
    fun observeAll(): Flow<List<SignalReportEntity>>

    @Query("SELECT COUNT(*) FROM signal_reports")
    suspend fun count(): Int

    @Query(
        "DELETE FROM signal_reports WHERE destinationId = :destinationId " +
            "AND carrier = :carrier AND authorName = :authorName",
    )
    suspend fun deleteByAuthor(
        destinationId: String,
        carrier: String,
        authorName: String,
    )

    /** Un voto vigente por autor, destino y operadora; el voto nuevo sustituye al anterior. */
    @Transaction
    suspend fun upsertForAuthor(
        destinationId: String,
        carrier: String,
        authorName: String,
        report: SignalReportEntity,
    ) {
        deleteByAuthor(destinationId, carrier, authorName)
        insert(report)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(report: SignalReportEntity)
}

@Dao
interface PostDao {
    @Query("SELECT * FROM posts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PostEntity>>

    @Transaction
    @Query("SELECT * FROM posts ORDER BY createdAt DESC")
    fun observeAllWithMedia(): Flow<List<PostWithMedia>>

    @Query("SELECT * FROM posts WHERE id = :id")
    suspend fun getById(id: String): PostEntity?

    @Query("SELECT postId FROM post_likes")
    fun observeLikedPostIds(): Flow<List<String>>

    @Query("SELECT postId, COUNT(*) AS total FROM comments GROUP BY postId")
    fun observeCommentCounts(): Flow<List<CommentCountProjection>>

    @Query("SELECT * FROM comments WHERE postId = :postId ORDER BY createdAt ASC")
    fun observeComments(postId: String): Flow<List<CommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PostEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPost(post: PostEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(items: List<PostMediaEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLike(like: PostLikeEntity)

    /** Inserta o reemplaza el like: repetir la misma operación no altera el estado. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLike(like: PostLikeEntity)

    @Query("SELECT COUNT(*) FROM post_likes WHERE postId = :postId")
    suspend fun isLiked(postId: String): Int

    @Query("DELETE FROM post_likes WHERE postId = :postId")
    suspend fun deleteLike(postId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: CommentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComments(items: List<CommentEntity>)

    /** Likes por comentario de un post: conteo y si el autor actual ya dio like. */
    @Query(
        "SELECT cl.commentId AS commentId, COUNT(*) AS likeCount, " +
            "COALESCE(SUM(CASE WHEN cl.authorName = :author THEN 1 ELSE 0 END), 0) AS likedByMe " +
            "FROM comment_likes cl JOIN comments c ON c.id = cl.commentId " +
            "WHERE c.postId = :postId GROUP BY cl.commentId",
    )
    fun observeCommentLikeStats(postId: String, author: String): Flow<List<CommentLikeStatProjection>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommentLike(like: CommentLikeEntity)

    @Query("SELECT COUNT(*) FROM comment_likes WHERE commentId = :commentId AND authorName = :author")
    suspend fun isCommentLiked(commentId: String, author: String): Int

    @Query("DELETE FROM comment_likes WHERE commentId = :commentId AND authorName = :author")
    suspend fun deleteCommentLike(commentId: String, author: String)

    @Query("SELECT COUNT(*) FROM posts")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM comments")
    suspend fun commentCount(): Int
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY sortOrder ASC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT collectionId, postId, savedAt FROM collection_posts")
    fun observeEntries(): Flow<List<CollectionEntryProjection>>

    @Query("SELECT postId FROM collection_posts")
    fun observeSavedPostIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollections(items: List<CollectionEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEntry(entry: CollectionPostEntity)

    @Query("SELECT COUNT(*) FROM collection_posts WHERE collectionId = :collectionId AND postId = :postId")
    suspend fun hasEntry(collectionId: String, postId: String): Int

    @Query("DELETE FROM collection_posts WHERE collectionId = :collectionId AND postId = :postId")
    suspend fun deleteEntry(collectionId: String, postId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(items: List<CollectionPostEntity>)

    @Query("SELECT COUNT(*) FROM collections")
    suspend fun count(): Int
}

@Dao
interface ReviewDao {
    @Query("SELECT * FROM reviews ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ReviewEntity>>

    @Query("SELECT * FROM reviews WHERE destinationId = :destinationId ORDER BY createdAt DESC")
    fun observeForDestination(destinationId: String): Flow<List<ReviewEntity>>

    /** Reseña vigente del autor en ese destino; sustituir evita duplicados. */
    @Query(
        "SELECT * FROM reviews WHERE destinationId = :destinationId " +
            "AND authorName = :authorName LIMIT 1",
    )
    suspend fun findForAuthor(destinationId: String, authorName: String): ReviewEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ReviewEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(review: ReviewEntity)

    @Query("SELECT COUNT(*) FROM reviews")
    suspend fun count(): Int
}

@Dao
interface RoutePlanDao {
    @Query(
        "SELECT * FROM route_plans WHERE destinationId = :destinationId " +
            "ORDER BY createdAt DESC LIMIT :limit",
    )
    fun observeRecentForDestination(
        destinationId: String,
        limit: Int,
    ): Flow<List<RoutePlanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(plan: RoutePlanEntity)

    @Query("SELECT COUNT(*) FROM route_plans")
    suspend fun count(): Int
}

data class GuideWithDestinationProjection(
    val id: String,
    val destinationId: String,
    val name: String,
    val headline: String,
    val languages: String,
    val rateCents: Int,
    val verified: Boolean,
    val whatsappNumber: String,
    val destinationName: String,
    val province: String,
)

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM track_points WHERE trackId = :trackId ORDER BY sequence ASC")
    fun observePoints(trackId: String): Flow<List<TrackPointEntity>>

    @Query("SELECT * FROM track_points WHERE trackId = :trackId ORDER BY sequence ASC")
    suspend fun getPoints(trackId: String): List<TrackPointEntity>

    /** Tracks que quedaron a medias y se pueden retomar al reabrir la app. */
    @Query("SELECT * FROM tracks WHERE status IN ('IN_PROGRESS','PAUSED') ORDER BY startedAt DESC")
    suspend fun findResumable(): List<TrackEntity>

    /** Cabecera de un track concreto; materia prima del exportador GPX/GeoJSON. */
    @Query("SELECT * FROM tracks WHERE id = :trackId")
    suspend fun getTrack(trackId: String): TrackEntity?

    /** Historial cerrado en orden cronológico; materia prima del conteo de insignias. */
    @Query("SELECT * FROM tracks WHERE status = 'COMPLETED' ORDER BY startedAt ASC")
    suspend fun getCompleted(): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: TrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoints(points: List<TrackPointEntity>)

    @Query(
        "UPDATE tracks SET status = :status, finishedAt = :finishedAt, " +
            "distanceMeters = :distanceMeters, activeDurationMillis = :activeDurationMillis, " +
            "averageSpeedKmh = :averageSpeedKmh, elevationGainMeters = :elevationGainMeters, " +
            "pointCount = :pointCount WHERE id = :trackId " +
            "AND status NOT IN ('COMPLETED', 'DISCARDED')",
    )
    suspend fun updateProgress(
        trackId: String,
        status: String,
        finishedAt: Long,
        distanceMeters: Int,
        activeDurationMillis: Long,
        averageSpeedKmh: Double,
        elevationGainMeters: Int,
        pointCount: Int,
    )

    @Query("DELETE FROM track_points WHERE trackId = :trackId")
    suspend fun deletePoints(trackId: String)

    @Query("DELETE FROM tracks WHERE id = :trackId")
    suspend fun deleteTrack(trackId: String)

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun count(): Int
}

@Dao
interface GuideDao {
    @Query(
        "SELECT g.id, g.destinationId, g.name, g.headline, g.languages, g.rateCents, " +
            "g.verified, g.whatsappNumber, d.name AS destinationName, d.province AS province " +
            "FROM guides g INNER JOIN destinations d ON d.id = g.destinationId " +
            "ORDER BY d.featuredOrder ASC, g.verified DESC, g.name ASC",
    )
    fun observeAll(): Flow<List<GuideWithDestinationProjection>>

    /** Solo los guías de un destino; base de la sección condicional del detalle. */
    @Query(
        "SELECT g.id, g.destinationId, g.name, g.headline, g.languages, g.rateCents, " +
            "g.verified, g.whatsappNumber, d.name AS destinationName, d.province AS province " +
            "FROM guides g INNER JOIN destinations d ON d.id = g.destinationId " +
            "WHERE g.destinationId = :destinationId " +
            "ORDER BY g.verified DESC, g.name ASC",
    )
    fun observeForDestination(destinationId: String): Flow<List<GuideWithDestinationProjection>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<GuideEntity>)

    @Query("SELECT COUNT(*) FROM guides")
    suspend fun count(): Int
}

/**
 * Rutas de referencia trazadas a mano. La ruta y sus puntos se guardan en una
 * sola transacción para que un cierre abrupto nunca deje un trazo huérfano.
 */
@Dao
interface ReferenceRouteDao {
    /** Inserta la ruta, rellena el `routeId` autogenerado y cuelga sus puntos. */
    @Transaction
    suspend fun insertRouteWithPoints(
        route: ReferenceRouteEntity,
        points: List<ReferenceRoutePointEntity>,
    ) {
        val routeId = insertRoute(route)
        if (points.isEmpty()) return
        insertPoints(points.map { point -> point.copy(routeId = routeId) })
    }

    @Insert
    suspend fun insertRoute(route: ReferenceRouteEntity): Long

    @Insert
    suspend fun insertPoints(points: List<ReferenceRoutePointEntity>)

    @Query("SELECT * FROM reference_routes WHERE destinationId = :destinationId ORDER BY createdAt DESC")
    fun observeRoutesFor(destinationId: String): Flow<List<ReferenceRouteEntity>>

    /** Rutas del destino con sus puntos ya colgados, para pintar en el mapa. */
    @Transaction
    @Query("SELECT * FROM reference_routes WHERE destinationId = :destinationId ORDER BY createdAt DESC")
    fun observeRoutesWithPoints(destinationId: String): Flow<List<ReferenceRouteWithPoints>>

    @Query("SELECT * FROM reference_route_points WHERE routeId = :routeId ORDER BY sequence ASC")
    fun observePoints(routeId: Long): Flow<List<ReferenceRoutePointEntity>>

    @Query("DELETE FROM reference_routes WHERE id = :routeId")
    suspend fun deleteRoute(routeId: Long)

    @Query("UPDATE reference_routes SET status = :status WHERE id = :routeId")
    suspend fun updateStatus(routeId: Long, status: String)

    /**
     * Promoción a GPS verificado: la primera pista real completada del destino
     * confirma todas sus rutas de referencia aún aproximadas.
     */
    @Query(
        "UPDATE reference_routes SET status = 'GPS_VERIFIED' " +
            "WHERE destinationId = :destinationId AND status = 'REFERENCE'",
    )
    suspend fun promoteToGpsVerified(destinationId: String)
}

/** Ruta de referencia con sus vértices; base del modelo que pinta el mapa. */
data class ReferenceRouteWithPoints(
    @Embedded val route: ReferenceRouteEntity,
    @Relation(parentColumn = "id", entityColumn = "routeId")
    val points: List<ReferenceRoutePointEntity>,
)
