package com.panamatrip.app.data.repository

import androidx.room.withTransaction
import com.panamatrip.app.core.database.PanamaTripDatabase
import com.panamatrip.app.core.database.dao.CollectionDao
import com.panamatrip.app.core.database.dao.PostDao
import com.panamatrip.app.core.database.dao.SignalReportDao
import com.panamatrip.app.core.database.dao.VehicleReportDao
import com.panamatrip.app.core.database.entity.PostLikeEntity
import com.panamatrip.app.core.database.entity.CommentEntity
import com.panamatrip.app.core.database.entity.CommentLikeEntity
import com.panamatrip.app.core.database.entity.PostEntity
import com.panamatrip.app.core.database.entity.SignalReportEntity
import com.panamatrip.app.core.database.entity.VehicleReportEntity
import com.panamatrip.app.data.mapper.toDomain
import com.panamatrip.app.data.mapper.toEntity
import com.panamatrip.app.domain.model.AccessStatus
import com.panamatrip.app.domain.model.Carrier
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.NewCommunityPost
import com.panamatrip.app.domain.model.PostComment
import com.panamatrip.app.domain.model.SignalLevel
import com.panamatrip.app.domain.model.TerrainStatus
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class CommunityRepositoryImpl(
    private val database: PanamaTripDatabase,
    private val postDao: PostDao,
    private val collectionDao: CollectionDao,
    private val vehicleReportDao: VehicleReportDao,
    private val signalReportDao: SignalReportDao,
    private val destinationRepository: DestinationRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : CommunityRepository {

    override fun observePosts(): Flow<List<CommunityPost>> = combine(
        postDao.observeAllWithMedia(),
        postDao.observeLikedPostIds(),
        postDao.observeCommentCounts(),
        collectionDao.observeEntries(),
        destinationRepository.observeDestinations(),
    ) { posts, likedIds, commentCounts, collectionEntries, destinations ->
        val liked = likedIds.toSet()
        val countsByPost = commentCounts.associate { it.postId to it.total }
        val savedByPost = collectionEntries
            .groupBy { it.postId }
            .mapValues { (_, entries) ->
                entries.map { it.collectionId }.toSet()
            }
        val savedAtByPost = collectionEntries
            .groupBy { it.postId }
            .mapValues { (_, entries) -> entries.maxOf { it.savedAt } }
        val destinationsById = destinations.associateBy { it.id }

        posts.mapNotNull { entry ->
            val post = entry.post
            val destination = destinationsById[post.destinationId] ?: return@mapNotNull null
            post.toDomain(
                destination = destination,
                likeCount = post.baseLikeCount,
                isLiked = post.id in liked,
                commentCount = countsByPost[post.id] ?: 0,
                savedCollectionIds = savedByPost[post.id].orEmpty(),
                savedAt = savedAtByPost[post.id],
                media = entry.media,
            )
        }
    }

    override fun observeComments(postId: String, authorName: String): Flow<List<PostComment>> =
        combine(
            postDao.observeComments(postId),
            postDao.observeCommentLikeStats(postId, authorName),
        ) { comments, stats ->
            val statsById = stats.associateBy { it.commentId }
            comments.map { entity ->
                val stat = statsById[entity.id]
                entity.toDomain(
                    likeCount = stat?.likeCount ?: 0,
                    likedByMe = (stat?.likedByMe ?: 0) > 0,
                )
            }
        }

    override suspend fun toggleCommentLike(commentId: String, authorName: String) {
        database.withTransaction {
            val liked = postDao.isCommentLiked(commentId, authorName) > 0
            if (liked) {
                postDao.deleteCommentLike(commentId, authorName)
            } else {
                postDao.upsertCommentLike(
                    CommentLikeEntity(
                        commentId = commentId,
                        authorName = authorName,
                        createdAt = clock(),
                    ),
                )
            }
        }
    }

    override suspend fun toggleLike(postId: String) {
        database.withTransaction {
            val liked = postDao.isLiked(postId) > 0
            setLiked(postId, !liked)
        }
    }

    /** Idempotente: aplicar dos veces el mismo valor deja el mismo estado. */
    private suspend fun setLiked(postId: String, liked: Boolean) {
        if (liked) {
            postDao.upsertLike(PostLikeEntity(postId = postId, createdAt = clock()))
        } else {
            postDao.deleteLike(postId)
        }
    }

    override suspend fun addComment(postId: String, body: String, terrainStatus: TerrainStatus?, authorName: String) {
        val trimmed = body.trim()
        require(trimmed.isNotEmpty() || terrainStatus != null) { "El comentario no puede estar vacío" }
        postDao.insertComment(
            CommentEntity(
                id = "comment-${UUID.randomUUID()}",
                postId = postId,
                authorName = authorName,
                body = trimmed,
                terrainStatus = terrainStatus?.name,
                createdAt = clock(),
            ),
        )
    }

    override suspend fun publishPost(post: NewCommunityPost) {
        val trimmed = post.caption.trim()
        require(trimmed.isNotEmpty()) { "La publicación necesita una descripción" }
        require(post.media.isNotEmpty() || post.imageUrl.isNotBlank()) {
            "La publicación necesita al menos una foto o video"
        }
        val postId = "post-${UUID.randomUUID()}"
        val cover = post.media.firstOrNull()?.uri ?: post.imageUrl
        database.withTransaction {
            postDao.insertPost(
                PostEntity(
                    id = postId,
                    destinationId = post.destinationId,
                    authorName = post.authorName,
                    authorRole = post.authorRole,
                    authorInitials = post.authorInitials,
                    caption = trimmed,
                    imageUrl = cover,
                    visitedYear = post.visitedYear,
                    visitedMonth = post.visitedMonth,
                    vehicleUsed = post.vehicleUsed.name,
                    walkDistanceMeters = post.walkDistanceMeters,
                    walkMinutes = post.walkMinutes,
                    activityTag = post.activityTag,
                    baseLikeCount = 0,
                    createdAt = clock(),
                    photoVerified = post.photoVerified,
                    exifCapturedAt = post.exifCapturedAtEpochMillis,
                    trackId = post.trackId,
                ),
            )
            if (post.media.isNotEmpty()) {
                postDao.insertMedia(
                    post.media.mapIndexed { index, item -> item.toEntity(postId, index) },
                )
            }
        }
    }

    override suspend fun submitAccessReport(
        destinationId: String,
        vehiclePassed: VehicleType?,
        comment: String?,
        authorName: String,
    ) {
        val now = clock()
        val trimmedComment = comment?.trim()?.takeIf { it.isNotEmpty() }
        val rows = if (vehiclePassed == null) {
            // Vía cerrada: derrumbe o río crecido bloquea a todos los vehículos.
            VehicleType.entries.map { vehicle ->
                VehicleReportEntity(
                    id = "report-${UUID.randomUUID()}",
                    destinationId = destinationId,
                    vehicleType = vehicle.name,
                    verdict = AccessStatus.CLOSED.name,
                    authorName = authorName,
                    createdAt = now,
                    comment = trimmedComment,
                )
            }
        } else {
            listOf(
                VehicleReportEntity(
                    id = "report-${UUID.randomUUID()}",
                    destinationId = destinationId,
                    vehicleType = vehiclePassed.name,
                    verdict = AccessStatus.CLEAR.name,
                    authorName = authorName,
                    createdAt = now,
                    comment = trimmedComment,
                ),
            )
        }
        // Un reporte vigente por autor: el voto nuevo sustituye al anterior.
        vehicleReportDao.upsertForAuthor(destinationId, authorName, rows)
    }

    override suspend fun submitSignalReport(
        destinationId: String,
        carrier: Carrier,
        level: SignalLevel,
        authorName: String,
    ) {
        signalReportDao.upsertForAuthor(
            destinationId = destinationId,
            carrier = carrier.name,
            authorName = authorName,
            report = SignalReportEntity(
                id = "signal-${UUID.randomUUID()}",
                destinationId = destinationId,
                carrier = carrier.name,
                level = level.name,
                authorName = authorName,
                createdAt = clock(),
            ),
        )
    }
}
