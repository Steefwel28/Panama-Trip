package com.panamatrip.app.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Recorte interactivo de la foto de perfil y del fondo del perfil, estilo
 * Facebook: la UI captura pan + pinch-zoom sobre una ventana fija y esta
 * clase traduce esa ventana a coordenadas de bitmap, decodifica con
 * `inSampleSize`, corrige la orientación EXIF y guarda un JPEG 80 en
 * `filesDir/profile_images`. Toda la decodificación corre fuera del hilo
 * principal con el dispatcher inyectado.
 */
class ImageCropper(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Destino del recorte: proporción de la máscara y píxeles de salida. */
    enum class Target(val aspectRatio: Float, val outputWidthPx: Int, val outputHeightPx: Int) {
        AVATAR(aspectRatio = 1f, outputWidthPx = AVATAR_OUTPUT_PX, outputHeightPx = AVATAR_OUTPUT_PX),
        BANNER(aspectRatio = 16f / 9f, outputWidthPx = BANNER_OUTPUT_PX, outputHeightPx = BANNER_OUTPUT_HEIGHT_PX),
    }

    /**
     * Ventana visible capturada por la UI: `scale` es la escala final del
     * bitmap en pantalla (incluye el ajuste inicial de «cover») y el offset
     * es la esquina superior izquierda del bitmap escalado respecto a la
     * esquina de la máscara, ambos en píxeles.
     */
    data class CropWindow(
        val scale: Float,
        val offsetX: Float,
        val offsetY: Float,
        val windowWidthPx: Float,
        val windowHeightPx: Float,
    )

    /** Decodifica una vista previa de la fuente para el gesto de encuadre. */
    suspend fun decodePreview(source: Uri, maxDimensionPx: Int = PREVIEW_MAX_PX): Bitmap? =
        withContext(ioDispatcher) { decodeOriented(source, maxDimensionPx) }

    /**
     * Aplica la ventana de encuadre y devuelve la ruta absoluta del JPEG
     * guardado en almacenamiento interno.
     */
    suspend fun crop(source: Uri, target: Target, window: CropWindow): String =
        withContext(ioDispatcher) {
            val bitmap = decodeOriented(source, DECODE_MAX_PX)
                ?: throw IllegalStateException("No se pudo decodificar la imagen")
            require(window.scale > 0f && window.windowWidthPx > 0f && window.windowHeightPx > 0f) {
                "Ventana de recorte inválida"
            }

            // Rectángulo visible expresado en píxeles del bitmap original.
            val cropLeft = (-window.offsetX / window.scale).coerceIn(0f, bitmap.width.toFloat())
            val cropTop = (-window.offsetY / window.scale).coerceIn(0f, bitmap.height.toFloat())
            val cropWidth = (window.windowWidthPx / window.scale)
                .coerceAtMost(bitmap.width - cropLeft)
            val cropHeight = (window.windowHeightPx / window.scale)
                .coerceAtMost(bitmap.height - cropTop)
            if (cropWidth < MIN_CROP_PX || cropHeight < MIN_CROP_PX) {
                bitmap.recycle()
                throw IllegalStateException("Encuadre demasiado pequeño")
            }

            val cropped = Bitmap.createBitmap(
                bitmap,
                cropLeft.toInt(),
                cropTop.toInt(),
                cropWidth.toInt().coerceAtLeast(1),
                cropHeight.toInt().coerceAtLeast(1),
            )
            if (cropped != bitmap) bitmap.recycle()
            val scaled = Bitmap.createScaledBitmap(
                cropped,
                target.outputWidthPx,
                target.outputHeightPx,
                true,
            )
            if (scaled != cropped) cropped.recycle()

            val outputDir = File(context.filesDir, OUTPUT_DIR).apply { mkdirs() }
            val outputFile = File(outputDir, "crop-${System.currentTimeMillis()}.jpg")
            outputFile.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            scaled.recycle()
            outputFile.absolutePath
        }

    private fun decodeOriented(source: Uri, maxDimensionPx: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var inSampleSize = 1
        var longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / 2 >= maxDimensionPx) {
            inSampleSize *= 2
            longest /= 2
        }
        val options = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        val decoded = resolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null

        val orientation = resolver.openInputStream(source)?.use { stream ->
            runCatching { ExifInterface(stream).rotationDegrees }.getOrDefault(0)
        } ?: 0
        if (orientation == 0) return decoded

        val matrix = Matrix().apply { postRotate(orientation.toFloat()) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated != decoded) decoded.recycle()
        return rotated
    }

    private companion object {
        const val PREVIEW_MAX_PX = 2048
        const val DECODE_MAX_PX = 4096
        const val MIN_CROP_PX = 16f
        const val AVATAR_OUTPUT_PX = 1024
        const val BANNER_OUTPUT_PX = 1600
        const val BANNER_OUTPUT_HEIGHT_PX = 900
        const val JPEG_QUALITY = 80
        const val OUTPUT_DIR = "profile_images"
    }
}
