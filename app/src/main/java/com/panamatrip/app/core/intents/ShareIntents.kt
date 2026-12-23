package com.panamatrip.app.core.intents

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/**
 * Intents de compartir archivos exportados. El URI se entrega vía FileProvider
 * con permiso de lectura granular: la app receptora solo ve ese archivo, nunca
 * el cacheDir completo.
 */
object ShareIntents {

    /** Mime de una pista GPX 1.1. */
    const val MIME_GPX = "application/gpx+xml"

    /** Mime de una colección GeoJSON. */
    const val MIME_GEOJSON = "application/geo+json"

    /** Autoridad registrada en el AndroidManifest, única para la app. */
    private const val FILE_PROVIDER_AUTHORITY = "com.panamatrip.app.fileprovider"

    /**
     * Construye el `ACTION_SEND` listo para lanzar con
     * `Intent.createChooser(...)`: stream en `EXTRA_STREAM`, `clipData` espejo
     * y permiso de lectura solo para este URI.
     */
    fun shareTrackFile(context: Context, file: File, mime: String): Intent {
        val uri = FileProvider.getUriForFile(context, FILE_PROVIDER_AUTHORITY, file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
