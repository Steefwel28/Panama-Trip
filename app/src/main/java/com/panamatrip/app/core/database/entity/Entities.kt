package com.panamatrip.app.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "destinations",
    indices = [Index("province")],
)
data class DestinationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val province: String,
    val ecosystem: String,
    val summary: String,
    val description: String,
    val accessNotes: String,
    val parkingLatitude: Double,
    val parkingLongitude: Double,
    val attractionLatitude: Double,
    val attractionLongitude: Double,
    val heroImageUrl: String,
    val walkDistanceMeters: Int,
    val walkMinutes: Int,
    val elevationGainMeters: Int,
    val recommendedVehicle: String,
    val featuredOrder: Int,
    val movilSignal: String = "MEDIUM",
    val tigoSignal: String = "MEDIUM",
)

@Entity(
    tableName = "vehicle_reports",
    indices = [Index("destinationId")],
)
data class VehicleReportEntity(
    @PrimaryKey val id: String,
    val destinationId: String,
    val vehicleType: String,
    val verdict: String,
    val authorName: String,
    val createdAt: Long,
    /** Comentario opcional del reporte en sitio; nulo en semillas editoriales. */
    @ColumnInfo(defaultValue = "NULL")
    val comment: String? = null,
)

@Entity(
    tableName = "posts",
    indices = [Index("destinationId"), Index("createdAt")],
)
data class PostEntity(
    @PrimaryKey val id: String,
    val destinationId: String,
    val authorName: String,
    val authorRole: String,
    val authorInitials: String,
    val caption: String,
    val imageUrl: String,
    val visitedYear: Int,
    val visitedMonth: Int,
    val vehicleUsed: String,
    val walkDistanceMeters: Int,
    val walkMinutes: Int,
    val activityTag: String?,
    val baseLikeCount: Int,
    val createdAt: Long,
    val photoVerified: Boolean = false,
    val exifCapturedAt: Long? = null,
    /** Ruta grabada vinculada (máximo una por publicación). */
    val trackId: String? = null,
)

/**
 * Medio adjunto a una publicación (foto o video). Se guarda como tabla aparte
 * para que un post pueda llevar carrusel sin duplicar la cabecera.
 */
@Entity(
    tableName = "post_media",
    indices = [Index("postId")],
)
data class PostMediaEntity(
    @PrimaryKey val id: String,
    val postId: String,
    val uri: String,
    val mimeType: String,
    val position: Int,
    val width: Int,
    val height: Int,
    val durationMillis: Long?,
)

@Entity(tableName = "post_likes")
data class PostLikeEntity(
    @PrimaryKey val postId: String,
    val createdAt: Long,
)

@Entity(
    tableName = "comments",
    indices = [Index("postId")],
)
data class CommentEntity(
    @PrimaryKey val id: String,
    val postId: String,
    val authorName: String,
    val body: String,
    val terrainStatus: String?,
    val createdAt: Long,
)

/** Like de comentario: un like por autor (nombre local) por comentario. */
@Entity(
    tableName = "comment_likes",
    primaryKeys = ["commentId", "authorName"],
)
data class CommentLikeEntity(
    val commentId: String,
    val authorName: String,
    val createdAt: Long,
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val symbol: String,
    val sortOrder: Int,
    val createdAt: Long,
)

@Entity(
    tableName = "collection_posts",
    primaryKeys = ["collectionId", "postId"],
    indices = [Index("postId")],
)
data class CollectionPostEntity(
    val collectionId: String,
    val postId: String,
    val savedAt: Long,
)

@Entity(
    tableName = "reviews",
    indices = [Index("destinationId")],
)
data class ReviewEntity(
    @PrimaryKey val id: String,
    val destinationId: String,
    val authorName: String,
    val authorRole: String,
    val rating: Int,
    val body: String,
    val visitLabel: String,
    val createdAt: Long,
)

@Entity(
    tableName = "route_plans",
    indices = [Index("destinationId"), Index("createdAt")],
)
data class RoutePlanEntity(
    @PrimaryKey val id: String,
    val destinationId: String,
    val destinationName: String,
    val fuelType: String,
    val vehicleType: String,
    val mountainSurcharge: Boolean,
    val departureMinuteOfDay: Int,
    val distanceMeters: Int,
    val driveMinutes: Int,
    val roundTripKilometers: Double,
    val fuelLiters: Double,
    val fuelCostCents: Int,
    val tollCostCents: Int,
    val cashOnlyCents: Int,
    val totalCents: Int,
    val createdAt: Long,
)

@Entity(
    tableName = "guides",
    indices = [Index("destinationId")],
)
data class GuideEntity(
    @PrimaryKey val id: String,
    val destinationId: String,
    val name: String,
    val headline: String,
    val languages: String,
    val rateCents: Int,
    val verified: Boolean,
    val whatsappNumber: String,
)

@Entity(
    tableName = "tracks",
    indices = [Index("destinationId"), Index("startedAt")],
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val destinationId: String?,
    val destinationName: String?,
    val startedAt: Long,
    val finishedAt: Long,
    val distanceMeters: Int,
    val activeDurationMillis: Long,
    val averageSpeedKmh: Double,
    val elevationGainMeters: Int,
    val pointCount: Int,
    @ColumnInfo(defaultValue = "'COMPLETED'")
    val status: String = "COMPLETED",
    /** Metros a pie dentro del límite humano; nunca suma tramos > 15 km/h. */
    @ColumnInfo(defaultValue = "0")
    val validWalkingDistanceMeters: Int = 0,
    /** Pasos detectados por el podómetro durante la sesión. */
    @ColumnInfo(defaultValue = "0")
    val stepCount: Int = 0,
    /**
     * `false` en tracks históricos anteriores al límite de 15 km/h: el odómetro
     * usa su distancia completa en vez de inventar una evidencia que no existe.
     */
    @ColumnInfo(defaultValue = "0")
    val evidenceAvailable: Boolean = false,
    /** Actividad del recorrido; la migración v8 deja los históricos como caminata. */
    @ColumnInfo(defaultValue = "'CAMINATA'")
    val activity: String = "CAMINATA",
)

@Entity(
    tableName = "track_points",
    primaryKeys = ["trackId", "sequence"],
    indices = [Index("trackId")],
)
data class TrackPointEntity(
    val trackId: String,
    val sequence: Int,
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Double?,
    val accuracyMeters: Float?,
    val recordedAt: Long,
    val activeElapsedMillis: Long,
    @ColumnInfo(defaultValue = "0")
    val segmentIndex: Int = 0,
)

/**
 * Conteo acumulado de veces que se consiguió cada insignia (xN): regiones
 * (`PA-*`) y retos de expedición. `isNew` marca el desbloqueo más reciente
 * para etiquetar "Nuevo" en la vitrina hasta que el usuario la revisa.
 */
@Entity(tableName = "badge_achievements")
data class BadgeAchievementEntity(
    @PrimaryKey val badgeId: String,
    val count: Int,
    val lastEarnedEpochMillis: Long,
    @ColumnInfo(defaultValue = "0")
    val isNew: Boolean = false,
)

/**
 * Voto de cobertura móvil por operadora reportado en sitio; vigencia de 48 h
 * igual que los reportes vehiculares, un voto vigente por autor y operadora.
 */
@Entity(
    tableName = "signal_reports",
    indices = [Index("destinationId")],
)
data class SignalReportEntity(
    @PrimaryKey val id: String,
    val destinationId: String,
    val carrier: String,
    val level: String,
    val authorName: String,
    val createdAt: Long,
)

/**
 * Ruta de referencia trazada a mano sobre el mapa como guía aproximada hacia
 * el atractivo. `status` distingue la estimación editorial (`REFERENCE`) de la
 * confirmada con una pista GPS real del mismo destino (`GPS_VERIFIED`).
 */
@Entity(
    tableName = "reference_routes",
    indices = [Index("destinationId")],
)
data class ReferenceRouteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val destinationId: String,
    val name: String,
    @ColumnInfo(defaultValue = "'REFERENCE'")
    val status: String = "REFERENCE",
    /** Metros estimados del trazo; se recalcula al guardar los puntos. */
    @ColumnInfo(defaultValue = "0.0")
    val distanceMeters: Double = 0.0,
    val createdAt: Long,
)

/** Vértice de una ruta de referencia; borrar la ruta borra sus puntos. */
@Entity(
    tableName = "reference_route_points",
    indices = [Index("routeId")],
    foreignKeys = [
        ForeignKey(
            entity = ReferenceRouteEntity::class,
            parentColumns = ["id"],
            childColumns = ["routeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ReferenceRoutePointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val routeId: Long,
    val sequence: Int,
    val lat: Double,
    val lon: Double,
)
