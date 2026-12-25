package com.panamatrip.app.domain.repository

import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.DestinationReview
import com.panamatrip.app.domain.model.PostComment
import com.panamatrip.app.domain.model.SavedCollection
import com.panamatrip.app.domain.model.TerrainStatus
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.model.Carrier
import com.panamatrip.app.domain.model.SignalLevel
import com.panamatrip.app.domain.model.LocalGuide
import com.panamatrip.app.domain.model.NewCommunityPost
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.model.TrackPoint
import com.panamatrip.app.domain.model.TrackProgress
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.logistics.SavedRoutePlan
import com.panamatrip.app.domain.passport.BadgeAchievement
import com.panamatrip.app.domain.affinity.AffinitySnapshot
import com.panamatrip.app.core.datastore.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

interface DestinationRepository {
    fun observeDestinations(): Flow<List<Destination>>
    fun observeDestination(id: String): Flow<Destination?>
    fun observeReviews(destinationId: String): Flow<List<DestinationReview>>

    /**
     * Califica el destino con 1..5 estrellas creando o actualizando la
     * reseña del autor; ignora destinos que no existen en el catálogo.
     */
    suspend fun rateDestination(
        destinationId: String,
        rating: Int,
        authorName: String,
        authorRole: String,
    ) = Unit
}

interface CommunityRepository {
    fun observePosts(): Flow<List<CommunityPost>>
    fun observeComments(postId: String, authorName: String = ""): Flow<List<PostComment>>

    /** Publicación vigente por id; null si no existe o su destino fue retirado. */
    fun observePost(postId: String): Flow<CommunityPost?> =
        observePosts().map { posts -> posts.firstOrNull { it.id == postId } }

    suspend fun toggleLike(postId: String)

    /** Like de comentario: idempotente por autor local (un like por comentario). */
    suspend fun toggleCommentLike(commentId: String, authorName: String) = Unit

    suspend fun addComment(
        postId: String,
        body: String,
        terrainStatus: TerrainStatus?,
        authorName: String,
    )

    suspend fun publishPost(post: NewCommunityPost)

    /**
     * Reporte de acceso en sitio: `vehiclePassed` es el vehículo con el que se
     * cruzó; `null` significa vía cerrada (derrumbe o río crecido). Cada autor
     * sobrescribe su reporte vigente (48 h) en ese destino.
     */
    suspend fun submitAccessReport(
        destinationId: String,
        vehiclePassed: VehicleType?,
        comment: String?,
        authorName: String,
    ) = Unit

    /** Voto de cobertura por operadora en sitio; sustituye al voto anterior del autor. */
    suspend fun submitSignalReport(
        destinationId: String,
        carrier: Carrier,
        level: SignalLevel,
        authorName: String,
    ) = Unit
}

interface CollectionRepository {
    fun observeCollections(): Flow<List<SavedCollection>>
    fun observeSavedPostIds(): Flow<Set<String>>
    suspend fun togglePostInCollection(collectionId: String, postId: String)
    suspend fun createCollection(name: String): String
}

/** Estado del bloque «Actualizar» de Configuración y del modal de novedades. */
sealed interface UpdateStatus {

    /** Nunca se ha podido verificar (primera ejecución sin conexión). */
    data object NotCheckedYet : UpdateStatus

    /** Hay versión más nueva en GitHub. `dismissed` = el usuario ya pospuso el modal. */
    data class Available(
        val version: String,
        val notes: String?,
        val htmlUrl: String,
        val checkedAtEpochMillis: Long,
        val dismissed: Boolean = false,
        val apkUrl: String? = null,
    ) : UpdateStatus {
        /** Enlace directo al APK si existe; de lo contrario abre la página del release. */
        val downloadUrl: String get() = apkUrl?.takeIf { it.isNotBlank() } ?: htmlUrl
    }

    /** La instalada es la más reciente conocida; `verified` distingue señal de caché. */
    data class UpToDate(
        val version: String,
        val checkedAtEpochMillis: Long,
        val verified: Boolean,
    ) : UpdateStatus
}

interface UpdateRepository {
    val status: Flow<UpdateStatus>

    /**
     * Consulta GitHub y cachea el resultado; nunca lanza. Sin señal NO se
     * toca el caché previo y el resultado lo refleja para avisos honestos.
     */
    suspend fun checkForUpdates(): UpdateCheckOutcome

    /** «Más tarde» del modal: silencia esa versión concreta. */
    suspend fun dismissUpdate(version: String)
}

/** Resultado de una verificación manual, para avisos de la UI. */
enum class UpdateCheckOutcome {
    /** Hubo respuesta de GitHub y el caché se refrescó. */
    CHECK_COMPLETED,

    /** Sin red: el estado previo queda intacto, sin marca nueva. */
    NO_NETWORK,

    /** Tiempo de espera agotado al consultar la API de GitHub. */
    TIMEOUT,

    /** GitHub API limitó las peticiones anónimas; el caché solo anota el intento. */
    RATE_LIMITED,

    /** No existen releases publicados todavía (HTTP 404 o arreglo vacío). */
    NOT_FOUND,

    /** Error HTTP de la API de GitHub (p. ej. 5xx). */
    API_ERROR,

    /** Sin respuesta útil o JSON ilegible. */
    CHECK_FAILED,
}

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    val affinity: Flow<AffinitySnapshot>
    val cashAlerts: Flow<Boolean> get() = preferences.map { it.cashAlertsEnabled }
    suspend fun setPreferredVehicle(vehicle: VehicleType?)
    suspend fun setPreferredFuelType(fuelType: FuelType?) = Unit
    suspend fun setVehicleConsumptionMultiplier(vehicle: VehicleType, multiplier: Double) = Unit
    suspend fun toggleFollowAuthor(authorName: String) = Unit
    suspend fun blockAuthor(authorName: String) = Unit
    suspend fun unblockAuthor(authorName: String) = Unit
    suspend fun setActiveRoute(destinationId: String?)
    suspend fun setCashAlertsEnabled(enabled: Boolean) = Unit
    suspend fun setThemeMode(mode: com.panamatrip.app.core.datastore.ThemeMode) = Unit
    suspend fun setThemeStyle(style: com.panamatrip.app.domain.theme.AppThemeStyle) = Unit
    suspend fun setAppLanguage(language: com.panamatrip.app.domain.i18n.AppLanguage) = Unit
    suspend fun setPreferredCurrency(currency: com.panamatrip.app.domain.currency.AppCurrency) = Unit

    /** Aplica en una sola escritura atómica los cambios pendientes de Ajustes. */
    suspend fun applySettings(
        themeMode: com.panamatrip.app.core.datastore.ThemeMode,
        themeStyle: com.panamatrip.app.domain.theme.AppThemeStyle,
        appLanguage: com.panamatrip.app.domain.i18n.AppLanguage,
        preferredCurrency: com.panamatrip.app.domain.currency.AppCurrency = com.panamatrip.app.domain.currency.AppCurrency.USD,
        preferredVehicle: VehicleType?,
        preferredFuelType: FuelType?,
        cashAlertsEnabled: Boolean,
    ) = Unit

    /** Cierra onboarding de forma atómica; cancelar nunca marca el flag. */
    suspend fun completeOnboarding(name: String, handle: String, bio: String, guest: Boolean) = Unit

    /** Recupera el perfil local; false si este teléfono no tiene cuenta guardada. */
    suspend fun signInLocal(): Boolean = false

    suspend fun enterAsGuest() = Unit
    suspend fun updateProfile(name: String, handle: String, bio: String) = Unit

    /**
     * Escritura atómica del perfil ampliado: nombre, @usuario, biografía y
     * datos de la ficha de emergencia (género, biometría, grupo sanguíneo).
     */
    suspend fun updateIdentity(
        name: String,
        handle: String,
        bio: String,
        gender: com.panamatrip.app.domain.profile.UserGender,
        heightCm: Int?,
        weightKg: Int?,
        bloodType: com.panamatrip.app.domain.profile.BloodType?,
    ) = Unit
    suspend fun setAvatarPath(path: String?) = Unit
    suspend fun setBannerPath(path: String?) = Unit

    /** Unidad activa de altura/peso: preferencia de visualización, no dato. */
    suspend fun setBodyUnits(
        heightUnit: com.panamatrip.app.domain.profile.HeightUnit,
        weightUnit: com.panamatrip.app.domain.profile.WeightUnit,
    ) = Unit

    suspend fun recordLike(destination: com.panamatrip.app.domain.model.Destination)
    suspend fun recordSave(destination: com.panamatrip.app.domain.model.Destination)
    suspend fun recordView(destination: com.panamatrip.app.domain.model.Destination)

    /** Borrado total de fábrica: vacía las preferencias del dispositivo. */
    suspend fun clearAll() = Unit
}

/**
 * Borrado total de datos locales: detiene la grabación activa, vacía Room,
 * DataStore y los medios internos, y deja la app como recién instalada.
 */
interface LocalDataWiper {
    /** `true` cuando el borrado terminó limpio. */
    suspend fun wipeAll(): Boolean
}

/** Vitrina unificada de insignias con conteo acumulado (xN). */
interface BadgeRepository {
    fun observeBadges(): Flow<List<BadgeAchievement>>

    /**
     * Siembra/actualiza idempotente desde el historial real (tracks COMPLETED):
     * nunca inventa logros ni degrada conteos ya guardados.
     */
    suspend fun syncFromHistory() = Unit

    /** Apaga las etiquetas «Nuevo» cuando el usuario ya revisó la vitrina. */
    suspend fun clearNewFlags() = Unit
}

interface GuideRepository {
    fun observeGuides(): Flow<List<LocalGuide>>

    /** Guías asociados a un destino; vacía si el destino no tiene ninguno. */
    fun observeGuidesFor(destinationId: String): Flow<List<LocalGuide>>
}

interface RoutePlanRepository {
    fun observeSavedPlans(destinationId: String, limit: Int): Flow<List<SavedRoutePlan>>
    suspend fun save(plan: SavedRoutePlan)
}

interface TrackRepository {
    fun observeTracks(): Flow<List<RecordedTrack>>
    fun observeTrackPoints(trackId: String): Flow<List<TrackPoint>>

    /** Atómico: cabecera (upsert) + todos sus puntos. */
    suspend fun save(track: RecordedTrack)

    /** Inserta la cabecera como IN_PROGRESS para poder retomarla si la app muere. */
    suspend fun startTrack(track: RecordedTrack)

    /** Atómico: agrega puntos al lote ya guardado y actualiza el progreso. */
    suspend fun persistBatch(trackId: String, points: List<TrackPoint>, progress: TrackProgress)

    suspend fun updateProgress(trackId: String, progress: TrackProgress)

    /** Tracks IN_PROGRESS/PAUSED con sus puntos, para ofrecer recuperación. */
    suspend fun findResumable(): List<RecordedTrack>

    /** Atómico: borra puntos y cabecera. */
    suspend fun discard(trackId: String)

    /**
     * Exporta la pista cerrada al formato pedido y devuelve el archivo listo
     * para compartir (`cacheDir/track_<id>.gpx|geojson`). Satisface también el
     * contrato enfocado de [TrackExportRepository] con la misma implementación.
     *
     * @throws com.panamatrip.app.domain.track.TrackExportException si la pista
     *   no existe o no tiene puntos.
     */
    suspend fun exportTrack(trackId: String, format: ExportFormat): File
}
