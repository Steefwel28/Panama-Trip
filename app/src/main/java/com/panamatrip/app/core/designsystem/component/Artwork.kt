package com.panamatrip.app.core.designsystem.component

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Arte oficial (PNG grande) decodificado fuera del hilo principal y con
 * submuestreo calculado contra el tamaño real del recurso: baja con pasos de
 * 2 hasta quedar a la resolución nativa del canvas destino. Con `inSampleSize`
 * fijo de 4 el bitmap quedaba por debajo de la resolución de la ventana del
 * splash y el héroe se veía borroso al ampliarlo. Nunca bloquea el arranque.
 */
@Composable
fun rememberArtworkBitmap(
    resId: Int,
    targetSizePx: Int = ARTWORK_TARGET_SIZE_PX,
): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, resId, targetSizePx) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, resId, bounds)
                val options = BitmapFactory.Options().apply {
                    inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, targetSizePx)
                }
                BitmapFactory.decodeResource(context.resources, resId, options)
            }.getOrNull()
                ?.let(Bitmap::asImageBitmap)
        }
    }
}

/**
 * El mayor submuestreo (potencias de 2) que aún deja el lado corto del bitmap
 * por encima de [targetSizePx]: decodificar de más no agrega nitidez y de
 * menos se ve borroso al reescalar.
 */
private fun computeSampleSize(width: Int, height: Int, targetSizePx: Int): Int {
    if (width <= 0 || height <= 0 || targetSizePx <= 0) return 1
    val shortestSide = minOf(width, height)
    var sample = 1
    while (shortestSide / (sample * 2) >= targetSizePx) {
        sample *= 2
    }
    return sample
}

/** La ventana del splash mide 260 dp: ~3x de densidad típica + sangrado. */
private const val ARTWORK_TARGET_SIZE_PX = 900
