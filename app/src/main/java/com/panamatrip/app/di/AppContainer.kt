package com.panamatrip.app.di

import android.content.Context
import com.panamatrip.app.BuildConfig
import com.panamatrip.app.R
import com.panamatrip.app.core.database.DatabaseSeeder
import com.panamatrip.app.core.database.PanamaTripDatabase
import com.panamatrip.app.core.datastore.PreferencesStore
import com.panamatrip.app.core.datastore.panamaTripPreferences
import com.panamatrip.app.core.location.DeviceLocationProvider
import com.panamatrip.app.core.ui.isMapNetworkAvailable
import com.panamatrip.app.data.health.HealthConnectDataSource
import com.panamatrip.app.data.health.HealthConnectRepositoryImpl
import com.panamatrip.app.data.health.ManualCubittBackupStore
import com.panamatrip.app.data.logistics.OsrmRoadRoutingProvider
import com.panamatrip.app.data.update.GitHubReleaseDataSource
import com.panamatrip.app.data.repository.BadgeRepositoryImpl
import com.panamatrip.app.data.repository.CollectionRepositoryImpl
import com.panamatrip.app.data.repository.CommunityRepositoryImpl
import com.panamatrip.app.data.repository.DestinationRepositoryImpl
import com.panamatrip.app.data.repository.GuideRepositoryImpl
import com.panamatrip.app.data.repository.RoomLocalDataWiper
import com.panamatrip.app.data.photo.ImageCropper
import com.panamatrip.app.data.photo.PhotoInspector
import com.panamatrip.app.data.photo.RecentMediaScanner
import com.panamatrip.app.data.track.AssetGpxTrackLoader
import com.panamatrip.app.data.repository.PreferencesRepositoryImpl
import com.panamatrip.app.data.repository.RoutePlanRepositoryImpl
import com.panamatrip.app.data.repository.TrackRepositoryImpl
import com.panamatrip.app.data.repository.ReferenceRouteRepositoryImpl
import com.panamatrip.app.data.repository.UpdateRepositoryImpl
import com.panamatrip.app.domain.health.HealthConnectRepository
import com.panamatrip.app.domain.logistics.RoadRoutingProvider
import com.panamatrip.app.domain.repository.BadgeRepository
import com.panamatrip.app.domain.repository.CollectionRepository
import com.panamatrip.app.domain.repository.CommunityRepository
import com.panamatrip.app.domain.repository.DestinationRepository
import com.panamatrip.app.domain.repository.GuideRepository
import com.panamatrip.app.domain.repository.PreferencesRepository
import com.panamatrip.app.domain.repository.RoutePlanRepository
import com.panamatrip.app.domain.repository.TrackRepository
import com.panamatrip.app.domain.repository.TrackExportRepository
import com.panamatrip.app.domain.repository.ReferenceRouteRepository
import com.panamatrip.app.domain.repository.UpdateRepository
import com.panamatrip.app.features.trackrecorder.data.ServiceTrackRecorderController
import com.panamatrip.app.features.trackrecorder.data.TrackRecorderController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Inyección manual: una sola instancia de Room, DataStore y repositorios por
 * proceso. Sin frameworks extra para mantener la v0.1 auditable.
 */
class AppContainer(context: Context) {

    private val appContext: Context = context.applicationContext
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: PanamaTripDatabase by lazy { PanamaTripDatabase.build(appContext) }

    private val preferencesStore: PreferencesStore by lazy {
        PreferencesStore(appContext.panamaTripPreferences)
    }

    val destinationRepository: DestinationRepository by lazy {
        DestinationRepositoryImpl(
            database = database,
            destinationDao = database.destinationDao(),
            vehicleReportDao = database.vehicleReportDao(),
            signalReportDao = database.signalReportDao(),
            reviewDao = database.reviewDao(),
        )
    }

    val communityRepository: CommunityRepository by lazy {
        CommunityRepositoryImpl(
            database = database,
            postDao = database.postDao(),
            collectionDao = database.collectionDao(),
            vehicleReportDao = database.vehicleReportDao(),
            signalReportDao = database.signalReportDao(),
            destinationRepository = destinationRepository,
        )
    }

    val badgeRepository: BadgeRepository by lazy {
        BadgeRepositoryImpl(
            trackDao = database.trackDao(),
            destinationDao = database.destinationDao(),
            badgeDao = database.badgeAchievementDao(),
            ioDispatcher = Dispatchers.IO,
        )
    }

    val localDataWiper: com.panamatrip.app.domain.repository.LocalDataWiper by lazy {
        RoomLocalDataWiper(
            appContext = appContext,
            database = database,
            seeder = DatabaseSeeder(database),
            preferencesStore = preferencesStore,
            ioDispatcher = Dispatchers.IO,
        )
    }

    val collectionRepository: CollectionRepository by lazy {
        CollectionRepositoryImpl(
            database = database,
            collectionDao = database.collectionDao(),
            postDao = database.postDao(),
        )
    }

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepositoryImpl(preferencesStore)
    }

    val routePlanRepository: RoutePlanRepository by lazy {
        RoutePlanRepositoryImpl(routePlanDao = database.routePlanDao())
    }

    val roadRoutingProvider: RoadRoutingProvider by lazy {
        OsrmRoadRoutingProvider(
            ioDispatcher = Dispatchers.IO,
            cacheFile = java.io.File(appContext.cacheDir, "road_routes_cache.json"),
            userAgentVersion = appVersion,
            isNetworkAvailable = { isMapNetworkAvailable(appContext) },
        )
    }

    val guideRepository: GuideRepository by lazy {
        GuideRepositoryImpl(guideDao = database.guideDao())
    }

    private val trackRepositoryImpl: TrackRepositoryImpl by lazy {
        TrackRepositoryImpl(
            database = database,
            cacheDir = appContext.cacheDir,
            ioDispatcher = Dispatchers.IO,
        )
    }

    val trackRepository: TrackRepository get() = trackRepositoryImpl

    /** Contrato de exportación; la misma instancia que el repositorio de tracks. */
    val trackExportRepository: TrackExportRepository get() = trackRepositoryImpl

    val referenceRouteRepository: ReferenceRouteRepository by lazy {
        ReferenceRouteRepositoryImpl(referenceRouteDao = database.referenceRouteDao())
    }

    /** Versión instalada, única fuente para splash largo y bloque Actualizar. */
    val appVersion: String get() = BuildConfig.VERSION_NAME

    val updateRepository: UpdateRepository by lazy {
        UpdateRepositoryImpl(
            preferencesStore = preferencesStore,
            dataSource = GitHubReleaseDataSource(
                ioDispatcher = Dispatchers.IO,
                userAgentVersion = appVersion,
            ),
            currentVersion = appVersion,
        )
    }

    val healthConnectRepository: HealthConnectRepository by lazy {
        HealthConnectRepositoryImpl(
            dataSource = HealthConnectDataSource(
                appContext = appContext,
                ioDispatcher = Dispatchers.IO,
            ),
            manualBackupStore = ManualCubittBackupStore(
                appContext = appContext,
                ioDispatcher = Dispatchers.IO,
            ),
        )
    }

    val photoInspector: PhotoInspector by lazy { PhotoInspector(appContext) }
    val imageCropper: ImageCropper by lazy { ImageCropper(appContext) }

    val recentMediaScanner: RecentMediaScanner by lazy { RecentMediaScanner(appContext) }

    val gpxTrackLoader: AssetGpxTrackLoader by lazy {
        AssetGpxTrackLoader(context = appContext, ioDispatcher = Dispatchers.IO)
    }

    val locationProvider: DeviceLocationProvider by lazy { DeviceLocationProvider(appContext) }

    val trackRecorderController: TrackRecorderController by lazy {
        ServiceTrackRecorderController(appContext)
    }

    val guestAuthorName: String get() = appContext.getString(R.string.guest_author)

    val guestAuthorRole: String get() = appContext.getString(R.string.post_author_role)

    val guestAuthorInitials: String get() = appContext.getString(R.string.guest_author_initials)

    fun warmUp() {
        // Nada de esto puede tumbar ni bloquear el arranque: el sembrado de
        // insignias corre aislado en Dispatchers.IO y cualquier fallo queda
        // registrado en silencio; la app sigue usable sin vitrina.
        applicationScope.launch {
            // Siembra completa si la DB nace vacía y completado idempotente
            // de destinos nuevos para instalaciones ya sembradas (v0.10.1).
            runCatching {
                val seeder = DatabaseSeeder(database)
                seeder.seedIfEmpty()
                seeder.topUpDestinations()
            }
            // Siembra idempotente del conteo de insignias (xN) desde el historial real.
            runCatching { badgeRepository.syncFromHistory() }
        }
    }
}
