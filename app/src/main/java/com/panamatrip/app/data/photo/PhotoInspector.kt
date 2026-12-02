package com.panamatrip.app.data.photo

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.panamatrip.app.domain.photo.ExifMetadata
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Foto ya comprimida en almacenamiento interno junto a sus metadatos EXIF. */
data class PreparedPhoto(
    val fileUri: String,
    val metadata: ExifMetadata,
    val width: Int = 0,
    val height: Int = 0,
)

/** Video copiado al almacenamiento interno con su proporción y duración. */
data class PreparedVideo(
    val fileUri: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val durationMillis: Long,
    val capturedAtEpochMillis: Long? = null,
)

/**
 * Lee la doble llave EXIF (GPS + fecha original) antes de comprimir y guarda
 * una copia local apta para subida diferida. La compresión elimina el EXIF
 * físico, por lo que la verificación se persiste por separado en Room.
 *
 * Toda la E/S (EXIF, decodificación y compresión) corre en [ioDispatcher];
 * el constructor sin dispatcher mantiene el default para inyección simple.
 */
class PhotoInspector(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun preparePhoto(uri: Uri): PreparedPhoto = withContext(ioDispatcher) {
        val rawExif = readRawExif(uri)
        val compressed = compressToPendingUploads(uri, rawExif.orientation)
        PreparedPhoto(
            fileUri = compressed.first,
            metadata = rawExif.metadata,
            width = compressed.second,
            height = compressed.third,
        )
    }

    /**
     * Copia el video al almacenamiento interno para que el borrador sobreviva
     * reinicios y permisos temporales del picker. La E/S corre en [ioDispatcher].
     */
    suspend fun prepareVideo(uri: Uri): PreparedVideo = withContext(ioDispatcher) {
        val mime = mimeTypeOf(uri)
        val extension = when {
            mime.contains("webm") -> "webm"
            mime.contains("3gpp") -> "3gp"
            mime.contains("quicktime") -> "mov"
            else -> "mp4"
        }
        val directory = File(context.filesDir, PENDING_UPLOADS_DIR).apply { mkdirs() }
        val target = File(directory, "post-${UUID.randomUUID()}.$extension")
        val copied = context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        require(copied != null && target.length() > 0L) { "El video no se pudo copiar" }

        val retriever = MediaMetadataRetriever()
        return@withContext try {
            retriever.setDataSource(target.absolutePath)
            val rawWidth = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val rawHeight = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val rotated = rotation == 90 || rotation == 270
            PreparedVideo(
                fileUri = Uri.fromFile(target).toString(),
                mimeType = mime,
                width = if (rotated) rawHeight else rawWidth,
                height = if (rotated) rawWidth else rawHeight,
                durationMillis = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L,
            )
        } finally {
            retriever.release()
        }
    }

    fun mimeTypeOf(uri: Uri): String =
        context.contentResolver.getType(uri)
            ?: if (uri.toString().endsWith(".mp4", ignoreCase = true)) "video/mp4" else "image/jpeg"

    suspend fun readExif(uri: Uri): ExifMetadata = withContext(ioDispatcher) {
        readRawExif(uri).metadata
    }

    private fun readRawExif(uri: Uri): RawExif {
        val exif = runCatching {
            openStream(uri)?.use { stream -> ExifInterface(stream) }
        }.getOrNull()
            ?: return RawExif(ExifMetadata(null, null, null), ExifInterface.ORIENTATION_NORMAL)

        val latitude = exif.gpsCoordinate(
            valueTag = ExifInterface.TAG_GPS_LATITUDE,
            refTag = ExifInterface.TAG_GPS_LATITUDE_REF,
            positiveRef = "N",
            negativeRef = "S",
        )
        val longitude = exif.gpsCoordinate(
            valueTag = ExifInterface.TAG_GPS_LONGITUDE,
            refTag = ExifInterface.TAG_GPS_LONGITUDE_REF,
            positiveRef = "E",
            negativeRef = "W",
        )
        val capturedAt = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            ?.trim('\u0000', ' ')
            ?.takeIf { it.isNotEmpty() }
            ?.let(::parseExifDate)
        val orientation = exif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
        return RawExif(
            metadata = ExifMetadata(
                latitude = latitude,
                longitude = longitude,
                capturedAtEpochMillis = capturedAt,
            ),
            orientation = orientation,
        )
    }

    /** Devuelve uri comprimida + ancho + alto ya orientados. */
    private fun compressToPendingUploads(uri: Uri, orientation: Int): Triple<String, Int, Int> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "La imagen seleccionada no se pudo decodificar"
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = openStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: error("La imagen seleccionada no se pudo decodificar")

        val scaled = scaleDown(decoded, MAX_DIMENSION_PX)
        val oriented = applyOrientation(scaled, orientation)

        val directory = File(context.filesDir, PENDING_UPLOADS_DIR).apply { mkdirs() }
        val target = File(directory, "post-${UUID.randomUUID()}.jpg")
        FileOutputStream(target).use { output ->
            check(oriented.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                "No se pudo comprimir la foto"
            }
        }
        val width = oriented.width
        val height = oriented.height
        if (oriented !== scaled) oriented.recycle()
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        return Triple(Uri.fromFile(target).toString(), width, height)
    }

    /**
     * Pide el archivo original de MediaStore: la versión "curada" que entrega
     * el picker suele llegar redactada y sin GPS. Sin permiso de ubicación de
     * medios el proveedor lanza SecurityException, por eso runCatching.
     */
    private fun originalUri(uri: Uri): Uri =
        if (uri.scheme == ContentResolver.SCHEME_CONTENT && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { MediaStore.setRequireOriginal(uri) }.getOrDefault(uri)
        } else {
            uri
        }

    /** Intenta el original con GPS y, si el proveedor lo niega, cae a la Uri recibida. */
    private fun openStream(uri: Uri): InputStream? {
        val original = originalUri(uri)
        runCatching { context.contentResolver.openInputStream(original) }
            .getOrNull()
            ?.let { return it }
        return if (original != uri) {
            runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
        } else {
            null
        }
    }

    private fun calculateSampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (max(width, height) / sample > MAX_DIMENSION_PX * SAMPLE_HEADROOM) {
            sample *= 2
        }
        return sample
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun ExifInterface.gpsCoordinate(
        valueTag: String,
        refTag: String,
        positiveRef: String,
        negativeRef: String,
    ): Double? {
        val value = getAttributeDouble(valueTag, Double.NaN)
        if (value.isNaN()) return null
        return when (getAttribute(refTag)?.trim()?.uppercase()) {
            negativeRef -> -abs(value)
            positiveRef -> abs(value)
            else -> value
        }
    }

    private fun parseExifDate(raw: String): Long? = runCatching {
        LocalDateTime.parse(raw, EXIF_DATE_FORMAT)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }.getOrNull()

    private data class RawExif(
        val metadata: ExifMetadata,
        val orientation: Int,
    )

    companion object {
        /** Carpeta interna de medios copiados; el borrado total la vacía. */
        const val PENDING_UPLOADS_DIR = "pending_uploads"

        private const val MAX_DIMENSION_PX = 1600
        private const val SAMPLE_HEADROOM = 2
        private const val JPEG_QUALITY = 80

        val EXIF_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")
    }
}
