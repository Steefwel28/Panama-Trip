package com.panamatrip.app.data.track

import android.content.Context
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.track.CubittMetrics
import com.panamatrip.app.domain.track.CuratedGpxTrack
import com.panamatrip.app.domain.track.CuratedTrailPoint
import com.panamatrip.app.domain.track.GpxTrackParser
import com.panamatrip.app.domain.track.TrailDirection
import com.panamatrip.app.domain.track.TrailPoi
import com.panamatrip.app.domain.track.TrailPoiKind
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Resultado completo cargado desde `assets/gpx/<destino>/` y, si existe,
 * enriquecido con `assets/cubitt/<destino>/manifest.json`.
 */
data class LoadedDestinationTrails(
    val tracks: List<CuratedGpxTrack>,
    val pois: List<TrailPoi>,
    val terrainTags: List<String>,
)

/**
 * Cargador genérico de GPX y manifiestos Cubitt desde `assets/`.
 * Escanea `assets/gpx/` dinámicamente sin depender de nombres fijos de archivo;
 * todo el I/O corre en [ioDispatcher].
 */
class AssetGpxTrackLoader(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val appContext = context.applicationContext
    private val cache = mutableMapOf<String, LoadedDestinationTrails>()

    /**
     * Carga todos los `.gpx` presentes en `assets/gpx/<destinationId>/` (o raíz `assets/gpx/`)
     * y los vincula con el `manifest.json` en `assets/cubitt/<destinationId>/manifest.json`.
     */
    suspend fun loadForDestination(destinationId: String): LoadedDestinationTrails =
        withContext(ioDispatcher) {
            cache[destinationId]?.let { return@withContext it }

            val assets = appContext.assets
            val manifest = readManifest("cubitt/$destinationId/manifest.json")
            val manifestByPath = manifest?.tracks?.associateBy { it.gpxAssetPath }.orEmpty()

            val gpxFiles = discoverGpxFiles(directory = "gpx/$destinationId")
            val parsedTracks = mutableListOf<CuratedGpxTrack>()

            gpxFiles.forEachIndexed { index, assetPath ->
                val parsed = runCatching {
                    assets.open(assetPath).use { stream -> GpxTrackParser.parse(stream) }
                }.getOrNull() ?: return@forEachIndexed

                if (parsed.points.isEmpty()) return@forEachIndexed
                val meta = manifestByPath[assetPath]
                val fileBaseName = assetPath.substringAfterLast('/').substringBeforeLast('.')
                val direction = meta?.direction ?: inferDirection(parsed.name ?: fileBaseName, index)
                val trailPoints = parsed.points.map { pt ->
                    CuratedTrailPoint(
                        point = pt.point,
                        elevationMeters = pt.elevationMeters ?: 0.0,
                    )
                }
                val distance = meta?.cubitt?.distanceMeters ?: parsed.distanceMeters
                val duration = meta?.cubitt?.durationMillis ?: parsed.durationMillis
                val gain = meta?.cubitt?.elevationGainMeters ?: parsed.elevationGainMeters
                val cubitt = meta?.cubitt ?: CubittMetrics(
                    distanceMeters = distance,
                    durationMillis = duration,
                    maxElevationMeters = parsed.maxElevationMeters,
                    elevationGainMeters = gain,
                    averagePaceSecPerKm = CubittMetrics.computePaceSecPerKm(distance, duration),
                    elevationSmoothed = parsed.maxElevationMeters != null,
                )

                parsedTracks += CuratedGpxTrack(
                    id = meta?.id ?: "gpx-$destinationId-$fileBaseName",
                    destinationId = destinationId,
                    name = meta?.name ?: parsed.name ?: fileBaseName.replace('_', ' '),
                    direction = direction,
                    assetPath = assetPath,
                    points = trailPoints,
                    distanceMeters = distance,
                    durationMillis = duration,
                    elevationGainMeters = gain,
                    cubittMetrics = cubitt,
                    cubittImageAssetPath = meta?.cubittImageAssetPath,
                )
            }

            // Mantener orden: primero ida (OUTBOUND), luego regreso (RETURN).
            val orderedTracks = parsedTracks.sortedBy { if (it.direction == TrailDirection.OUTBOUND) 0 else 1 }
            val result = LoadedDestinationTrails(
                tracks = orderedTracks,
                pois = manifest?.pois.orEmpty(),
                terrainTags = manifest?.terrainTags.orEmpty(),
            )
            if (orderedTracks.isNotEmpty()) {
                cache[destinationId] = result
            }
            result
        }

    /** Descubre todos los archivos `.gpx` bajo `assets/gpx/` (sin nombres rígidos). */
    suspend fun discoverAllGpxAssets(): List<String> = withContext(ioDispatcher) {
        discoverGpxFiles("gpx")
    }

    private fun discoverGpxFiles(directory: String): List<String> {
        val entries = runCatching { appContext.assets.list(directory).orEmpty() }.getOrDefault(emptyArray())
        val found = mutableListOf<String>()
        for (entry in entries.sorted()) {
            val childPath = "$directory/$entry"
            if (entry.endsWith(".gpx", ignoreCase = true)) {
                found += childPath
            } else if (!entry.contains('.')) {
                found += discoverGpxFiles(childPath)
            }
        }
        return found
    }

    private fun inferDirection(rawName: String, index: Int): TrailDirection {
        val lower = rawName.lowercase()
        return when {
            lower.contains("regreso") || lower.contains("vuelta") || lower.contains("return") ->
                TrailDirection.RETURN
            lower.contains("ida") || lower.contains("outbound") ->
                TrailDirection.OUTBOUND
            index == 1 -> TrailDirection.RETURN
            else -> TrailDirection.OUTBOUND
        }
    }

    private fun readManifest(assetPath: String): CubittManifest? = runCatching {
        val jsonText = appContext.assets.open(assetPath).bufferedReader().use { it.readText() }
        parseManifestJson(jsonText)
    }.getOrNull()

    companion object {
        /** Parser JSON puro y testeable en JVM sin necesidad de `AssetManager`. */
        fun parseManifestJson(jsonText: String): CubittManifest {
            val root = JSONObject(jsonText)
            val terrainTags = root.optJSONArray("terrainTags").toStringList()
            val pois = root.optJSONArray("pois").toPoiList()
            val tracks = root.optJSONArray("tracks").toManifestTrackList()
            return CubittManifest(
                destinationId = root.optString("destinationId"),
                terrainTags = terrainTags,
                pois = pois,
                tracks = tracks,
            )
        }

        private fun JSONArray?.toStringList(): List<String> {
            if (this == null) return emptyList()
            return (0 until length()).mapNotNull { idx -> optString(idx).takeIf { it.isNotBlank() } }
        }

        private fun JSONArray?.toPoiList(): List<TrailPoi> {
            if (this == null) return emptyList()
            return (0 until length()).mapNotNull { idx ->
                val obj = optJSONObject(idx) ?: return@mapNotNull null
                val kind = runCatching { TrailPoiKind.valueOf(obj.optString("kind")) }.getOrNull()
                    ?: return@mapNotNull null
                val lat = obj.optDouble("lat", Double.NaN)
                val lon = obj.optDouble("lon", Double.NaN)
                if (!lat.isFinite() || !lon.isFinite()) return@mapNotNull null
                TrailPoi(
                    id = obj.optString("id", "poi-$idx"),
                    kind = kind,
                    point = GeoPoint(latitude = lat, longitude = lon),
                    elevationMeters = obj.optInt("elevationMeters", 0),
                )
            }
        }

        private fun JSONArray?.toManifestTrackList(): List<ManifestTrackEntry> {
            if (this == null) return emptyList()
            return (0 until length()).mapNotNull { idx ->
                val obj = optJSONObject(idx) ?: return@mapNotNull null
                val gpxPath = obj.optString("gpxAssetPath").takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val dir = runCatching { TrailDirection.valueOf(obj.optString("direction")) }
                    .getOrDefault(TrailDirection.OUTBOUND)
                val cubittObj = obj.optJSONObject("cubitt")
                val cubitt = cubittObj?.let { c ->
                    CubittMetrics(
                        distanceMeters = c.optInt("distanceMeters", 0),
                        durationMillis = c.optLong("durationMillis", 0L),
                        maxElevationMeters = c.optInt("maxElevationMeters", -1).takeIf { it >= 0 },
                        elevationGainMeters = c.optInt("elevationGainMeters", 0),
                        averagePaceSecPerKm = c.optInt("averagePaceSecPerKm", -1).takeIf { it > 0 },
                        averageHeartRateBpm = c.optInt("averageHeartRateBpm", -1).takeIf { it > 0 },
                        minHeartRateBpm = c.optInt("minHeartRateBpm", -1).takeIf { it > 0 },
                        maxHeartRateBpm = c.optInt("maxHeartRateBpm", -1).takeIf { it > 0 },
                        steps = c.optInt("steps", -1).takeIf { it > 0 },
                        caloriesKcal = c.optInt("caloriesKcal", -1).takeIf { it > 0 },
                        averagePowerWatts = c.optInt("averagePowerWatts", -1).takeIf { it > 0 },
                        elevationSmoothed = c.optBoolean("elevationSmoothed", true),
                    )
                }
                ManifestTrackEntry(
                    id = obj.optString("id").takeIf { it.isNotBlank() },
                    name = obj.optString("name").takeIf { it.isNotBlank() },
                    direction = dir,
                    gpxAssetPath = gpxPath,
                    cubittImageAssetPath = obj.optString("cubittImageAssetPath").takeIf { it.isNotBlank() },
                    cubitt = cubitt,
                )
            }
        }
    }
}

data class CubittManifest(
    val destinationId: String,
    val terrainTags: List<String>,
    val pois: List<TrailPoi>,
    val tracks: List<ManifestTrackEntry>,
)

data class ManifestTrackEntry(
    val id: String?,
    val name: String?,
    val direction: TrailDirection,
    val gpxAssetPath: String,
    val cubittImageAssetPath: String?,
    val cubitt: CubittMetrics?,
)
