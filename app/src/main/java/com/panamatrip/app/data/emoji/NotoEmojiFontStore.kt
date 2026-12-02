package com.panamatrip.app.data.emoji

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fuente Noto Color Emoji 3D bajo demanda: el APK no empaqueta los ~25 MB
 * de la fuente; al elegir «Noto 3D» en Configuración se descarga una sola
 * vez a `filesDir/fonts` y sobrevive a reinicios. Si la descarta falla o
 * no hay red, la UI cae automáticamente al emoji del sistema.
 */
class NotoEmojiFontStore(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Fuente ya descargada y con tamaño sano; null si no hay caché. */
    suspend fun cachedFontFile(): File? = withContext(ioDispatcher) {
        val file = fontFile()
        if (file.exists() && file.length() >= MIN_VALID_FONT_BYTES) file else null
    }

    /** Devuelve la fuente lista: usa la caché o descarga en su defecto. */
    @Throws(IOException::class)
    suspend fun ensureDownloaded(): File = withContext(ioDispatcher) {
        cachedFontFile()?.let { return@withContext it }
        download()
    }

    private suspend fun download(): File = withContext(ioDispatcher) {
        val outputDir = File(context.filesDir, FONT_DIR).apply { mkdirs() }
        val target = fontFile()
        val partial = File(outputDir, "$FONT_NAME.part")
        val connection = URL(FONT_URL).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            if (connection.responseCode !in 200..299) {
                throw IOException("HTTP ${connection.responseCode} al descargar Noto Color Emoji")
            }
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    input.copyTo(output, bufferSize = DOWNLOAD_BUFFER_BYTES)
                }
            }
            if (partial.length() < MIN_VALID_FONT_BYTES) {
                partial.delete()
                throw IOException("Descarga truncada de Noto Color Emoji")
            }
            // Escritura atómica: el rename solo expone el archivo completo.
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) {
                partial.delete()
                throw IOException("No se pudo mover la fuente descargada")
            }
            target
        } finally {
            connection.disconnect()
        }
    }

    private fun fontFile(): File =
        File(File(context.filesDir, FONT_DIR), FONT_NAME)

    private companion object {
        const val FONT_URL =
            "https://github.com/googlefonts/noto-emoji/raw/main/fonts/NotoColorEmoji.ttf"
        const val FONT_DIR = "fonts"
        const val FONT_NAME = "noto-color-emoji.ttf"
        const val TIMEOUT_MILLIS = 30_000
        const val DOWNLOAD_BUFFER_BYTES = 16 * 1024
        const val MIN_VALID_FONT_BYTES = 1_000_000L
    }
}
