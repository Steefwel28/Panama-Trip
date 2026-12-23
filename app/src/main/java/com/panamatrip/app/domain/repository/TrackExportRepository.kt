package com.panamatrip.app.domain.repository

import java.io.File

/**
 * Formatos de exportación de una pista GPS. El MIME y la extensión viajan
 * con el formato para que la UI pueda construir el Intent de compartir sin
 * volver a preguntar a la capa de datos.
 */
enum class ExportFormat(val mimeType: String, val fileExtension: String) {
    GPX("application/gpx+xml", "gpx"),
    GEOJSON("application/geo+json", "geojson"),
}

/**
 * Contrato de exportación de pistas grabadas a archivo compartible. La
 * implementación (escritura GPX/GeoJSON) vive en data y se cablea en
 * `AppContainer`.
 */
interface TrackExportRepository {

    /**
     * Exporta la pista al formato pedido y devuelve el archivo listo para
     * compartir (`cacheDir/track_<id>.gpx|geojson`). El id de la pista es el
     * mismo `String` con el que Room la persiste.
     */
    suspend fun exportTrack(trackId: String, format: ExportFormat): File
}
