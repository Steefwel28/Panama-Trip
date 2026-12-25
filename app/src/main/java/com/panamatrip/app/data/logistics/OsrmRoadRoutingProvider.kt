package com.panamatrip.app.data.logistics

import com.panamatrip.app.domain.logistics.RoadRoute
import com.panamatrip.app.domain.logistics.RoadRouteCacheKey
import com.panamatrip.app.domain.logistics.RoadRouteFallbackReason
import com.panamatrip.app.domain.logistics.RoadRouteResult
import com.panamatrip.app.domain.logistics.RoadRoutingProvider
import com.panamatrip.app.domain.model.GeoPoint
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Respuesta HTTP mínima para desacoplar el transporte y permitir tests JVM. */
data class RoadHttpResponse(
    val code: Int,
    val body: String,
)

/**
 * Proveedor de ruteo vial real para Tramo 1 sobre OSRM público vía HTTPS.
 *
 * - Usa caché local (memoria LRU + persistencia ligera en `cacheDir`) por
 *   coordenadas redondeadas a 4 decimales.
 * - Nunca cachea errores, timeouts ni respuestas sin ruta válida.
 * - Respeta cancelación cooperativa de corrutinas cuando el usuario mueve el pin.
 * - Parser JSON 100 % Kotlin puro (sin depender de stubs Android `org.json` en JVM).
 */
class OsrmRoadRoutingProvider(
    private val ioDispatcher: CoroutineDispatcher,
    private val cacheFile: File? = null,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val userAgentVersion: String = "0.12.7-alpha",
    private val isNetworkAvailable: () -> Boolean = { true },
    private val httpGet: suspend (String) -> RoadHttpResponse = { url ->
        executeHttpsGet(url, userAgentVersion)
    },
) : RoadRoutingProvider {

    private val lock = Any()
    private val memoryCache = LinkedHashMap<String, RoadRoute>(MAX_CACHE_ENTRIES, 0.75f, true)
    private var diskLoaded = false

    override suspend fun route(
        origin: GeoPoint,
        destination: GeoPoint,
    ): RoadRouteResult = withContext(ioDispatcher) {
        ensureActive()
        val key = RoadRouteCacheKey.of(origin, destination)

        readFromCache(key)?.let { cached ->
            return@withContext RoadRouteResult.Success(cached)
        }

        if (!isNetworkAvailable()) {
            return@withContext RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.NO_NETWORK)
        }

        val requestUrl = buildOsrmUrl(baseUrl, origin, destination)
        val result = try {
            ensureActive()
            val response = httpGet(requestUrl)
            ensureActive()
            if (response.code in 200..299) {
                parseOsrmResponse(response.body)
            } else {
                RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.SERVICE_ERROR)
            }
        } catch (_: SocketTimeoutException) {
            RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.TIMEOUT)
        } catch (_: IOException) {
            RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.NO_NETWORK)
        } catch (_: SecurityException) {
            RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.NO_NETWORK)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.SERVICE_ERROR)
        }

        // Solo cachear rutas válidas; jamás cachear errores ni fallbacks offline.
        if (result is RoadRouteResult.Success && result.route.isValid) {
            writeToCache(key, result.route)
        }

        result
    }

    @Suppress("UNCHECKED_CAST")
    internal fun parseOsrmResponse(body: String): RoadRouteResult {
        if (body.isBlank()) {
            return RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.SERVICE_ERROR)
        }
        return runCatching {
            val root = MiniJsonParser(body).parse() as? Map<String, Any?>
                ?: return@runCatching RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.SERVICE_ERROR)
            val code = root["code"] as? String
            if (!code.equals("Ok", ignoreCase = true)) {
                return@runCatching RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.NO_ROUTE)
            }
            val routes = root["routes"] as? List<Any?>
            val primary = routes?.firstOrNull() as? Map<String, Any?>
                ?: return@runCatching RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.NO_ROUTE)
            val distanceMeters = (primary["distance"] as? Number)?.toDouble()?.roundToInt() ?: -1
            val durationSeconds = (primary["duration"] as? Number)?.toDouble() ?: -1.0
            val geometry = primary["geometry"] as? Map<String, Any?>
            val coordinates = geometry?.get("coordinates") as? List<Any?>
                ?: return@runCatching RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.NO_ROUTE)

            val polyline = buildList(coordinates.size) {
                for (entry in coordinates) {
                    val pair = entry as? List<Any?> ?: continue
                    if (pair.size < 2) continue
                    val lng = (pair[0] as? Number)?.toDouble() ?: continue
                    val lat = (pair[1] as? Number)?.toDouble() ?: continue
                    if (!lat.isNaN() && !lng.isNaN()) {
                        add(GeoPoint(latitude = lat, longitude = lng))
                    }
                }
            }
            val durationMinutes = (durationSeconds / 60.0).roundToInt().coerceAtLeast(1)
            val route = RoadRoute(
                polyline = polyline,
                distanceMeters = distanceMeters,
                durationMinutes = durationMinutes,
            )
            if (route.isValid) {
                RoadRouteResult.Success(route)
            } else {
                RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.NO_ROUTE)
            }
        }.getOrElse {
            RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.SERVICE_ERROR)
        }
    }

    private fun readFromCache(key: String): RoadRoute? = synchronized(lock) {
        if (!diskLoaded) {
            loadDiskCacheLocked()
            diskLoaded = true
        }
        memoryCache[key]
    }

    private fun writeToCache(key: String, route: RoadRoute) = synchronized(lock) {
        if (!diskLoaded) {
            loadDiskCacheLocked()
            diskLoaded = true
        }
        memoryCache[key] = route
        while (memoryCache.size > MAX_CACHE_ENTRIES) {
            val eldestKey = memoryCache.entries.firstOrNull()?.key ?: break
            memoryCache.remove(eldestKey)
        }
        persistDiskCacheLocked()
    }

    @Suppress("UNCHECKED_CAST")
    private fun loadDiskCacheLocked() {
        val file = cacheFile ?: return
        if (!file.exists()) return
        runCatching {
            val root = MiniJsonParser(file.readText()).parse() as? Map<String, Any?> ?: return
            for ((key, rawValue) in root) {
                val obj = rawValue as? Map<String, Any?> ?: continue
                val distance = (obj["distanceMeters"] as? Number)?.toInt() ?: 0
                val duration = (obj["durationMinutes"] as? Number)?.toInt() ?: 0
                val coords = obj["polyline"] as? List<Any?> ?: continue
                val polyline = buildList(coords.size) {
                    for (entry in coords) {
                        val pt = entry as? List<Any?> ?: continue
                        if (pt.size < 2) continue
                        val lat = (pt[0] as? Number)?.toDouble() ?: continue
                        val lng = (pt[1] as? Number)?.toDouble() ?: continue
                        add(GeoPoint(latitude = lat, longitude = lng))
                    }
                }
                val route = RoadRoute(
                    polyline = polyline,
                    distanceMeters = distance,
                    durationMinutes = duration,
                )
                if (route.isValid) {
                    memoryCache[key] = route
                }
            }
        }
    }

    private fun persistDiskCacheLocked() {
        val file = cacheFile ?: return
        runCatching {
            file.parentFile?.mkdirs()
            val serialized = buildString {
                append('{')
                var firstEntry = true
                memoryCache.forEach { (key, route) ->
                    if (!firstEntry) append(',')
                    firstEntry = false
                    append('"').append(escapeJsonString(key)).append("\":{")
                    append("\"distanceMeters\":").append(route.distanceMeters).append(',')
                    append("\"durationMinutes\":").append(route.durationMinutes).append(',')
                    append("\"polyline\":[")
                    route.polyline.forEachIndexed { idx, pt ->
                        if (idx > 0) append(',')
                        append('[').append(pt.latitude).append(',').append(pt.longitude).append(']')
                    }
                    append("]}")
                }
                append('}')
            }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(serialized)
            if (!tmp.renameTo(file)) {
                file.writeText(serialized)
                tmp.delete()
            }
        }
    }

    private fun escapeJsonString(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://router.project-osrm.org/route/v1/driving"
        private const val MAX_CACHE_ENTRIES = 64
        private const val CONNECT_TIMEOUT_MILLIS = 6_000
        private const val READ_TIMEOUT_MILLIS = 8_000

        fun buildOsrmUrl(
            baseUrl: String,
            origin: GeoPoint,
            destination: GeoPoint,
        ): String {
            val trimmedBase = baseUrl.trimEnd('/')
            val coords = String.format(
                Locale.US,
                "%.5f,%.5f;%.5f,%.5f",
                origin.longitude,
                origin.latitude,
                destination.longitude,
                destination.latitude,
            )
            return "$trimmedBase/$coords?overview=full&geometries=geojson&steps=false"
        }

        private fun executeHttpsGet(url: String, userAgentVersion: String): RoadHttpResponse {
            val connection = URL(url).openConnection() as HttpURLConnection
            return try {
                connection.requestMethod = "GET"
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("User-Agent", "Panama-Trip-Android/$userAgentVersion")
                connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
                connection.readTimeout = READ_TIMEOUT_MILLIS
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                RoadHttpResponse(code = code, body = body)
            } finally {
                connection.disconnect()
            }
        }
    }
}

/** Parser JSON mínimo en Kotlin puro para evitar dependencias de stubs Android en JVM. */
private class MiniJsonParser(private val source: String) {
    private var pos = 0

    fun parse(): Any? {
        skipWhitespace()
        return parseValue()
    }

    private fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= source.length) error("Unexpected end of JSON")
        return when (source[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> {
                expectLiteral("true")
                true
            }
            'f' -> {
                expectLiteral("false")
                false
            }
            'n' -> {
                expectLiteral("null")
                null
            }
            else -> parseNumber()
        }
    }

    private fun parseObject(): Map<String, Any?> {
        pos++ // '{'
        val map = linkedMapOf<String, Any?>()
        skipWhitespace()
        if (pos < source.length && source[pos] == '}') {
            pos++
            return map
        }
        while (pos < source.length) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            if (pos >= source.length || source[pos] != ':') error("Expected ':' at $pos")
            pos++
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            if (pos < source.length && source[pos] == ',') {
                pos++
            } else if (pos < source.length && source[pos] == '}') {
                pos++
                return map
            } else {
                error("Expected ',' or '}' at $pos")
            }
        }
        error("Unterminated object")
    }

    private fun parseArray(): List<Any?> {
        pos++ // '['
        val list = mutableListOf<Any?>()
        skipWhitespace()
        if (pos < source.length && source[pos] == ']') {
            pos++
            return list
        }
        while (pos < source.length) {
            list += parseValue()
            skipWhitespace()
            if (pos < source.length && source[pos] == ',') {
                pos++
            } else if (pos < source.length && source[pos] == ']') {
                pos++
                return list
            } else {
                error("Expected ',' or ']' at $pos")
            }
        }
        error("Unterminated array")
    }

    private fun parseString(): String {
        if (pos >= source.length || source[pos] != '"') error("Expected '\"' at $pos")
        pos++
        val sb = StringBuilder()
        while (pos < source.length) {
            val ch = source[pos++]
            if (ch == '"') return sb.toString()
            if (ch == '\\') {
                if (pos >= source.length) error("Unterminated escape")
                when (val esc = source[pos++]) {
                    '"', '\\', '/' -> sb.append(esc)
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        val hex = source.substring(pos, pos + 4)
                        sb.append(hex.toInt(16).toChar())
                        pos += 4
                    }
                    else -> sb.append(esc)
                }
            } else {
                sb.append(ch)
            }
        }
        error("Unterminated string")
    }

    private fun parseNumber(): Number {
        val start = pos
        while (pos < source.length && source[pos] in "-+0123456789.eE") {
            pos++
        }
        val token = source.substring(start, pos)
        return token.toDouble()
    }

    private fun expectLiteral(literal: String) {
        if (!source.startsWith(literal, pos)) error("Expected '$literal' at $pos")
        pos += literal.length
    }

    private fun skipWhitespace() {
        while (pos < source.length && source[pos].isWhitespace()) {
            pos++
        }
    }
}
