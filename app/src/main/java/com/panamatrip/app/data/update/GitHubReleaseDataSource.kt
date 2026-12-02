package com.panamatrip.app.data.update

import com.panamatrip.app.domain.update.RemoteRelease
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lee el último release público de GitHub
 * (`Steefwel28/Panama-Trip`) con `HttpURLConnection`: sin dependencias de
 * red nuevas y siempre fuera del hilo principal.
 */
class GitHubReleaseDataSource(
    private val ioDispatcher: CoroutineDispatcher,
    private val endpoint: String = DEFAULT_ENDPOINT,
) : ReleaseDataSource {

    override suspend fun fetchLatest(): ReleaseFetchResult = withContext(ioDispatcher) {
        val connection = try {
            URL(endpoint).openConnection() as HttpURLConnection
        } catch (security: SecurityException) {
            return@withContext ReleaseFetchResult.Error
        }
        try {
            connection.requestMethod = "GET"
            // Sin token: 60 peticiones/h por IP sobran para una app de rutas.
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            when (val code = connection.responseCode) {
                in 200..299 -> parse(connection.inputStream.bufferedReader().use { it.readText() })
                HTTP_FORBIDDEN, HTTP_TOO_MANY_REQUESTS -> ReleaseFetchResult.RateLimited
                HTTP_NOT_FOUND -> ReleaseFetchResult.NotFound
                else -> ReleaseFetchResult.Error
            }
        } catch (io: java.io.IOException) {
            // UnknownHostException/ConnectException: sin red o apagado el dato móvil.
            ReleaseFetchResult.NoNetwork
        } catch (failure: Exception) {
            ReleaseFetchResult.Error
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(body: String): ReleaseFetchResult {
        return runCatching {
            val json = JSONObject(body)
            val tag = json.optString("tag_name").takeIf { it.isNotBlank() }
                ?: return ReleaseFetchResult.Error
            ReleaseFetchResult.Success(
                release = RemoteRelease(
                    tag = tag,
                    name = json.optString("name").takeIf { it.isNotBlank() },
                    notes = json.optString("body").takeIf { it.isNotBlank() },
                    htmlUrl = json.optString("html_url").takeIf { it.isNotBlank() }
                        ?: "https://github.com/Steefwel28/Panama-Trip/releases",
                ),
            )
        }.getOrDefault(ReleaseFetchResult.Error)
    }

    private companion object {
        const val DEFAULT_ENDPOINT = "https://api.github.com/repos/Steefwel28/Panama-Trip/releases/latest"
        const val TIMEOUT_MILLIS = 8_000
        const val HTTP_FORBIDDEN = 403
        const val HTTP_NOT_FOUND = 404
        const val HTTP_TOO_MANY_REQUESTS = 429
    }
}

/** Origen de releases: la interfaz permite fingir respuestas en tests. */
interface ReleaseDataSource {
    /** Resultado clasificado: distingue sin red, límite de tasa y error. */
    suspend fun fetchLatest(): ReleaseFetchResult
}

sealed interface ReleaseFetchResult {
    data class Success(val release: RemoteRelease) : ReleaseFetchResult

    /** Sin conectividad: no se toca el caché previo. */
    data object NoNetwork : ReleaseFetchResult

    /** GitHub API rechazó por límite de peticiones anónimas (HTTP 403/429). */
    data object RateLimited : ReleaseFetchResult

    /** El repo no tiene releases publicados (HTTP 404). */
    data object NotFound : ReleaseFetchResult

    /** Respuesta inesperada o ilegible. */
    data object Error : ReleaseFetchResult
}
