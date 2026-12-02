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

    override suspend fun fetchLatest(): RemoteRelease? = withContext(ioDispatcher) {
        runCatching {
            val connection = URL(endpoint).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                // Sin token: 60 peticiones/h por IP sobran para una app de rutas.
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.connectTimeout = TIMEOUT_MILLIS
                connection.readTimeout = TIMEOUT_MILLIS
                if (connection.responseCode !in 200..299) return@runCatching null
                val body = connection.inputStream.bufferedReader().use { reader -> reader.readText() }
                parse(body)
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    private fun parse(body: String): RemoteRelease? {
        val json = JSONObject(body)
        val tag = json.optString("tag_name").takeIf { it.isNotBlank() } ?: return null
        return RemoteRelease(
            tag = tag,
            name = json.optString("name").takeIf { it.isNotBlank() },
            notes = json.optString("body").takeIf { it.isNotBlank() },
            htmlUrl = json.optString("html_url").takeIf { it.isNotBlank() }
                ?: "https://github.com/Steefwel28/Panama-Trip/releases",
        )
    }

    private companion object {
        const val DEFAULT_ENDPOINT = "https://api.github.com/repos/Steefwel28/Panama-Trip/releases/latest"
        const val TIMEOUT_MILLIS = 8_000
    }
}

/** Origen de releases: la interfaz permite fingir respuestas en tests. */
interface ReleaseDataSource {
    /** `null` = sin respuesta útil (sin conexión, sin releases o HTTP >= 300). */
    suspend fun fetchLatest(): RemoteRelease?
}
