package com.panamatrip.app.data.update

import com.panamatrip.app.domain.update.RemoteRelease
import com.panamatrip.app.domain.update.VersionComparator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/**
 * Consulta los releases públicos de GitHub (`Steefwel28/Panama-Trip/releases?per_page=10`)
 * para incluir pre-releases `alpha` con `User-Agent`, timeout controlado y sin
 * dependencias extra. Siempre corre fuera del hilo principal.
 */
class GitHubReleaseDataSource(
    private val ioDispatcher: CoroutineDispatcher,
    private val endpoint: String = DEFAULT_ENDPOINT,
    private val userAgentVersion: String = "0.12.3-alpha",
) : ReleaseDataSource {

    override suspend fun fetchLatest(): ReleaseFetchResult = withContext(ioDispatcher) {
        val connection = try {
            URL(endpoint).openConnection() as HttpURLConnection
        } catch (_: SecurityException) {
            return@withContext ReleaseFetchResult.NoNetwork
        } catch (_: Exception) {
            return@withContext ReleaseFetchResult.Error
        }
        try {
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("X-GitHub-Api-Version", GITHUB_API_VERSION)
            connection.setRequestProperty("User-Agent", "Panama-Trip-Android/$userAgentVersion")
            connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
            connection.readTimeout = READ_TIMEOUT_MILLIS
            when (val code = connection.responseCode) {
                in 200..299 -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    parseReleasesJson(body)
                }
                HTTP_FORBIDDEN, HTTP_TOO_MANY_REQUESTS -> ReleaseFetchResult.RateLimited
                HTTP_NOT_FOUND -> ReleaseFetchResult.NotFound
                else -> ReleaseFetchResult.ApiError(code)
            }
        } catch (_: SocketTimeoutException) {
            ReleaseFetchResult.Timeout
        } catch (_: IOException) {
            ReleaseFetchResult.NoNetwork
        } catch (_: Exception) {
            ReleaseFetchResult.Error
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseReleasesJson(body: String): ReleaseFetchResult {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return ReleaseFetchResult.Error
        return runCatching {
            val candidates = if (trimmed.startsWith("[")) {
                val array = JSONArray(trimmed)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        parseSingleRelease(obj)?.let(::add)
                    }
                }
            } else {
                listOfNotNull(parseSingleRelease(JSONObject(trimmed)))
            }
            if (candidates.isEmpty()) {
                ReleaseFetchResult.NotFound
            } else {
                val newest = candidates.maxWith(
                    compareBy<RemoteRelease> { VersionComparator.normalize(it.tag) },
                )
                ReleaseFetchResult.Success(newest)
            }
        }.getOrDefault(ReleaseFetchResult.Error)
    }

    private fun parseSingleRelease(json: JSONObject): RemoteRelease? {
        if (json.optBoolean("draft", false)) return null
        val tag = json.optString("tag_name").trim().takeIf { it.isNotBlank() } ?: return null
        val htmlUrl = json.optString("html_url").trim().takeIf { it.isNotBlank() }
            ?: FALLBACK_RELEASES_URL
        val apkUrl = extractApkDownloadUrl(json.optJSONArray("assets"))
        return RemoteRelease(
            tag = tag,
            name = json.optString("name").trim().takeIf { it.isNotBlank() },
            notes = json.optString("body").trim().takeIf { it.isNotBlank() },
            htmlUrl = htmlUrl,
            apkUrl = apkUrl,
            isPrerelease = json.optBoolean("prerelease", false),
        )
    }

    private fun extractApkDownloadUrl(assets: JSONArray?): String? {
        if (assets == null) return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name").trim()
            val url = asset.optString("browser_download_url").trim()
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                return url
            }
        }
        return null
    }

    companion object {
        const val DEFAULT_ENDPOINT =
            "https://api.github.com/repos/Steefwel28/Panama-Trip/releases?per_page=10"
        private const val FALLBACK_RELEASES_URL =
            "https://github.com/Steefwel28/Panama-Trip/releases"
        private const val GITHUB_API_VERSION = "2022-11-28"
        private const val CONNECT_TIMEOUT_MILLIS = 8_000
        private const val READ_TIMEOUT_MILLIS = 10_000
        private const val HTTP_FORBIDDEN = 403
        private const val HTTP_NOT_FOUND = 404
        private const val HTTP_TOO_MANY_REQUESTS = 429
    }
}

/** Origen de releases: la interfaz permite fingir respuestas en tests. */
interface ReleaseDataSource {
    /** Resultado clasificado: distingue sin red, timeout, límite de tasa y error API. */
    suspend fun fetchLatest(): ReleaseFetchResult
}

sealed interface ReleaseFetchResult {
    data class Success(val release: RemoteRelease) : ReleaseFetchResult

    /** Sin conectividad: no se toca el caché previo. */
    data object NoNetwork : ReleaseFetchResult

    /** Tiempo de espera agotado al contactar con GitHub. */
    data object Timeout : ReleaseFetchResult

    /** GitHub API rechazó por límite de peticiones anónimas (HTTP 403/429). */
    data object RateLimited : ReleaseFetchResult

    /** El repo no tiene releases publicados (HTTP 404 o lista vacía). */
    data object NotFound : ReleaseFetchResult

    /** Error HTTP de la API de GitHub (p. ej. 500/502/503). */
    data class ApiError(val httpCode: Int) : ReleaseFetchResult

    /** Respuesta inesperada o ilegible. */
    data object Error : ReleaseFetchResult
}
