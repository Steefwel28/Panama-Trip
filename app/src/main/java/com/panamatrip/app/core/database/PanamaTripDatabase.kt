package com.panamatrip.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.panamatrip.app.core.database.dao.BadgeAchievementDao
import com.panamatrip.app.core.database.dao.CollectionDao
import com.panamatrip.app.core.database.dao.DestinationDao
import com.panamatrip.app.core.database.dao.GuideDao
import com.panamatrip.app.core.database.dao.PostDao
import com.panamatrip.app.core.database.dao.ReviewDao
import com.panamatrip.app.core.database.dao.ReferenceRouteDao
import com.panamatrip.app.core.database.dao.RoutePlanDao
import com.panamatrip.app.core.database.dao.SignalReportDao
import com.panamatrip.app.core.database.dao.TrackDao
import com.panamatrip.app.core.database.dao.VehicleReportDao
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

@Database(
    entities = [
        DestinationEntity::class,
        VehicleReportEntity::class,
        PostEntity::class,
        PostMediaEntity::class,
        PostLikeEntity::class,
        CommentEntity::class,
        CommentLikeEntity::class,
        CollectionEntity::class,
        CollectionPostEntity::class,
        ReviewEntity::class,
        RoutePlanEntity::class,
        GuideEntity::class,
        TrackEntity::class,
        TrackPointEntity::class,
        BadgeAchievementEntity::class,
        SignalReportEntity::class,
        ReferenceRouteEntity::class,
        ReferenceRoutePointEntity::class,
    ],
    version = PanamaTripDatabase.VERSION,
    exportSchema = true,
)
abstract class PanamaTripDatabase : RoomDatabase() {

    abstract fun destinationDao(): DestinationDao

    abstract fun vehicleReportDao(): VehicleReportDao

    abstract fun postDao(): PostDao

    abstract fun collectionDao(): CollectionDao

    abstract fun reviewDao(): ReviewDao

    abstract fun routePlanDao(): RoutePlanDao

    abstract fun guideDao(): GuideDao

    abstract fun trackDao(): TrackDao

    abstract fun badgeAchievementDao(): BadgeAchievementDao

    abstract fun signalReportDao(): SignalReportDao

    abstract fun referenceRouteDao(): ReferenceRouteDao

    companion object {
        const val VERSION = 10
        private const val DATABASE_NAME = "panama_trip.db"

        /**
         * v1 → v2: aparecen la planificación de ruta guardada y el directorio de guías.
         * Son tablas nuevas, así que no hay pérdida de datos del usuario.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `route_plans` (" +
                        "`id` TEXT NOT NULL, `destinationId` TEXT NOT NULL, " +
                        "`destinationName` TEXT NOT NULL, `fuelType` TEXT NOT NULL, " +
                        "`vehicleType` TEXT NOT NULL, `mountainSurcharge` INTEGER NOT NULL, " +
                        "`departureMinuteOfDay` INTEGER NOT NULL, `distanceMeters` INTEGER NOT NULL, " +
                        "`driveMinutes` INTEGER NOT NULL, `roundTripKilometers` REAL NOT NULL, " +
                        "`fuelLiters` REAL NOT NULL, `fuelCostCents` INTEGER NOT NULL, " +
                        "`tollCostCents` INTEGER NOT NULL, `cashOnlyCents` INTEGER NOT NULL, " +
                        "`totalCents` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_route_plans_destinationId` " +
                        "ON `route_plans` (`destinationId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_route_plans_createdAt` " +
                        "ON `route_plans` (`createdAt`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `guides` (" +
                        "`id` TEXT NOT NULL, `destinationId` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                        "`headline` TEXT NOT NULL, `languages` TEXT NOT NULL, " +
                        "`rateCents` INTEGER NOT NULL, `verified` INTEGER NOT NULL, " +
                        "`whatsappNumber` TEXT NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_guides_destinationId` " +
                        "ON `guides` (`destinationId`)",
                )
            }
        }

        /**
         * v2 → v3: `posts` gana la foto verificada y su EXIF, y nacen los tracks GPS.
         * La columna `photoVerified` es NOT NULL sin default en el esquema v3, por lo
         * que se reconstruye la tabla copiando los datos (0 = no verificado) en vez
         * de usar ALTER TABLE con un DEFAULT que Room luego no reconocería.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `posts_new` (" +
                        "`id` TEXT NOT NULL, `destinationId` TEXT NOT NULL, " +
                        "`authorName` TEXT NOT NULL, `authorRole` TEXT NOT NULL, " +
                        "`authorInitials` TEXT NOT NULL, `caption` TEXT NOT NULL, " +
                        "`imageUrl` TEXT NOT NULL, `visitedYear` INTEGER NOT NULL, " +
                        "`visitedMonth` INTEGER NOT NULL, `vehicleUsed` TEXT NOT NULL, " +
                        "`walkDistanceMeters` INTEGER NOT NULL, `walkMinutes` INTEGER NOT NULL, " +
                        "`activityTag` TEXT, `baseLikeCount` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `photoVerified` INTEGER NOT NULL, " +
                        "`exifCapturedAt` INTEGER, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "INSERT INTO `posts_new` (`id`, `destinationId`, `authorName`, `authorRole`, " +
                        "`authorInitials`, `caption`, `imageUrl`, `visitedYear`, `visitedMonth`, " +
                        "`vehicleUsed`, `walkDistanceMeters`, `walkMinutes`, `activityTag`, " +
                        "`baseLikeCount`, `createdAt`, `photoVerified`, `exifCapturedAt`) " +
                        "SELECT `id`, `destinationId`, `authorName`, `authorRole`, " +
                        "`authorInitials`, `caption`, `imageUrl`, `visitedYear`, `visitedMonth`, " +
                        "`vehicleUsed`, `walkDistanceMeters`, `walkMinutes`, `activityTag`, " +
                        "`baseLikeCount`, `createdAt`, 0, NULL FROM `posts`",
                )
                db.execSQL("DROP TABLE `posts`")
                db.execSQL("ALTER TABLE `posts_new` RENAME TO `posts`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_posts_destinationId` " +
                        "ON `posts` (`destinationId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_posts_createdAt` " +
                        "ON `posts` (`createdAt`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tracks` (" +
                        "`id` TEXT NOT NULL, `destinationId` TEXT, `destinationName` TEXT, " +
                        "`startedAt` INTEGER NOT NULL, `finishedAt` INTEGER NOT NULL, " +
                        "`distanceMeters` INTEGER NOT NULL, `activeDurationMillis` INTEGER NOT NULL, " +
                        "`averageSpeedKmh` REAL NOT NULL, `elevationGainMeters` INTEGER NOT NULL, " +
                        "`pointCount` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_tracks_destinationId` " +
                        "ON `tracks` (`destinationId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_tracks_startedAt` " +
                        "ON `tracks` (`startedAt`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `track_points` (" +
                        "`trackId` TEXT NOT NULL, `sequence` INTEGER NOT NULL, " +
                        "`latitude` REAL NOT NULL, `longitude` REAL NOT NULL, " +
                        "`elevationMeters` REAL, `accuracyMeters` REAL, " +
                        "`recordedAt` INTEGER NOT NULL, `activeElapsedMillis` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`trackId`, `sequence`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_track_points_trackId` " +
                        "ON `track_points` (`trackId`)",
                )
            }
        }

        /**
         * v3 → v4: estado del recorrido para recuperar tracks huérfanos y el índice
         * de segmento en cada punto. Ambos tienen default, así que el ALTER no
         * pierde filas existentes.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE tracks ADD COLUMN status TEXT NOT NULL DEFAULT 'COMPLETED'",
                )
                db.execSQL(
                    "ALTER TABLE track_points ADD COLUMN segmentIndex INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        /**
         * v4 → v5: carrusel multi-media por publicación y evidencia de caminata
         * válida (límite humano de 15 km/h + podómetro) en cada track.
         *
         * Los posts existentes conservan su foto: se copia `imageUrl` a
         * `post_media` como primera imagen del carrusel. Los tracks previos
         * quedan como históricos (`evidenceAvailable = 0`) con su distancia
         * original intacta para que el odómetro no borre ni infle datos.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `post_media` (" +
                        "`id` TEXT NOT NULL, `postId` TEXT NOT NULL, `uri` TEXT NOT NULL, " +
                        "`mimeType` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
                        "`width` INTEGER NOT NULL, `height` INTEGER NOT NULL, " +
                        "`durationMillis` INTEGER, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_post_media_postId` " +
                        "ON `post_media` (`postId`)",
                )
                db.execSQL(
                    "INSERT INTO `post_media` (`id`, `postId`, `uri`, `mimeType`, " +
                        "`position`, `width`, `height`, `durationMillis`) " +
                        "SELECT 'legacy-' || `id`, `id`, `imageUrl`, 'image/*', 0, 0, 0, NULL " +
                        "FROM `posts` WHERE `imageUrl` <> ''",
                )
                db.execSQL("ALTER TABLE `posts` ADD COLUMN `trackId` TEXT")
                db.execSQL(
                    "ALTER TABLE `tracks` ADD COLUMN `validWalkingDistanceMeters` " +
                        "INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE `tracks` ADD COLUMN `stepCount` INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE `tracks` ADD COLUMN `evidenceAvailable` " +
                        "INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        /**
         * v5 → v6: cobertura móvil por operadora en el catálogo editorial.
         * Son columnas nuevas con default, así que ningún dato del usuario
         * (tracks, rutas, fotos) se toca.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `destinations` ADD COLUMN `movilSignal` TEXT NOT NULL DEFAULT 'MEDIUM'",
                )
                db.execSQL(
                    "ALTER TABLE `destinations` ADD COLUMN `tigoSignal` TEXT NOT NULL DEFAULT 'MEDIUM'",
                )
            }
        }

        /**
         * v6 → v7: conteo acumulado de insignias (xN) y votos de cobertura móvil
         * en sitio. Los reportes vehiculares ganan un comentario opcional.
         * Tablas y columnas nuevas: ningún dato del usuario se toca.
         *
         * `comment` nace con DEFAULT NULL tal como lo declara la entidad y el
         * schema 7.json: un ALTER sin DEFAULT hacía que Room reventara la
         * validación post-migración (crash + Loading infinito al actualizar
         * desde v6). Las sentencias viven aparte y planas para poder probarlas
         * contra SQLite real en JVM.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_6_7_STATEMENTS.forEach(db::execSQL)
            }
        }

        val MIGRATION_6_7_STATEMENTS = listOf(
            "CREATE TABLE IF NOT EXISTS `badge_achievements` (" +
                "`badgeId` TEXT NOT NULL, `count` INTEGER NOT NULL, " +
                "`lastEarnedEpochMillis` INTEGER NOT NULL, " +
                "`isNew` INTEGER NOT NULL DEFAULT 0, " +
                "PRIMARY KEY(`badgeId`))",
            "CREATE TABLE IF NOT EXISTS `signal_reports` (" +
                "`id` TEXT NOT NULL, `destinationId` TEXT NOT NULL, " +
                "`carrier` TEXT NOT NULL, `level` TEXT NOT NULL, " +
                "`authorName` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_signal_reports_destinationId` " +
                "ON `signal_reports` (`destinationId`)",
            "ALTER TABLE `vehicle_reports` ADD COLUMN `comment` TEXT DEFAULT NULL",
            "CREATE INDEX IF NOT EXISTS `index_destinations_province` " +
                "ON `destinations` (`province`)",
        )

        /**
         * v7 → v8: actividad del recorrido (caminata, bicicleta, 4x4, kayak)
         * elegida antes de iniciar la grabación. Es una columna nueva con
         * default, así que ningún track del usuario se toca: los históricos
         * quedan como `CAMINATA`.
         *
         * El DEFAULT se declara exactamente como lo genera KSP en `8.json`
         * (`DEFAULT 'CAMINATA'`): un default distinto revienta la validación
         * post-migración de Room, como ya pasó con `comment` en la v7.
         * Las sentencias viven aparte y planas para poder probarlas contra
         * SQLite real en JVM.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_7_8_STATEMENTS.forEach(db::execSQL)
            }
        }

        val MIGRATION_7_8_STATEMENTS = listOf(
            "ALTER TABLE `tracks` ADD COLUMN `activity` TEXT NOT NULL DEFAULT 'CAMINATA'",
        )

        /**
         * v8 → v9: likes de comentario y renombre del chip de vía confuso.
         *
         * 1. Tabla nueva `comment_likes`: un like por autor local por comentario
         *    (PK compuesta). Solo datos nuevos, nada del usuario se toca.
         * 2. `LOW_HANGING_BRANCHES` ("ramas bajas") se renombra a `LANDSLIDE`
         *    ("derrumbe") en los comentarios ya persistidos para que el chip
         *    siga legible tras cambiar el enum de dominio.
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_8_9_STATEMENTS.forEach(db::execSQL)
            }
        }

        val MIGRATION_8_9_STATEMENTS = listOf(
            "CREATE TABLE IF NOT EXISTS `comment_likes` (" +
                "`commentId` TEXT NOT NULL, `authorName` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`commentId`, `authorName`))",
            "UPDATE `comments` SET `terrainStatus` = 'LANDSLIDE' " +
                "WHERE `terrainStatus` = 'LOW_HANGING_BRANCHES'",
        )

        /**
         * v9 → v10: rutas de referencia trazadas a mano sobre el mapa, con su
         * estado (aproximada / GPS verificada) y distancia estimada. Son tablas
         * nuevas: ningún track ni ruta guardada del usuario se toca.
         *
         * Los DEFAULT de `status` y `distanceMeters` se declaran exactamente
         * como los exporta KSP en `10.json`: un default distinto revienta la
         * validación post-migración de Room. Los puntos cuelgan de la ruta con
         * FK CASCADE. Las sentencias viven aparte y planas para poder probarlas
         * contra SQLite real en JVM.
         */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_9_10_STATEMENTS.forEach(db::execSQL)
            }
        }

        val MIGRATION_9_10_STATEMENTS = listOf(
            "CREATE TABLE IF NOT EXISTS `reference_routes` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`destinationId` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`status` TEXT NOT NULL DEFAULT 'REFERENCE', " +
                "`distanceMeters` REAL NOT NULL DEFAULT 0.0, " +
                "`createdAt` INTEGER NOT NULL)",
            "CREATE INDEX IF NOT EXISTS `index_reference_routes_destinationId` " +
                "ON `reference_routes` (`destinationId`)",
            "CREATE TABLE IF NOT EXISTS `reference_route_points` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`routeId` INTEGER NOT NULL, `sequence` INTEGER NOT NULL, " +
                "`lat` REAL NOT NULL, `lon` REAL NOT NULL, " +
                "FOREIGN KEY(`routeId`) REFERENCES `reference_routes`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX IF NOT EXISTS `index_reference_route_points_routeId` " +
                "ON `reference_route_points` (`routeId`)",
        )

        fun build(context: Context): PanamaTripDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                PanamaTripDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                )
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
