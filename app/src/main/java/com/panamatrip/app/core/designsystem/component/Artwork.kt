package com.panamatrip.app.core.designsystem.component

import android.graphics.BitmapFactory
import android.graphics.Bitmap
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
 * submuestreo: el splash y la vitrina lo enmarcan en ventanas pequeñas, así
 * que cargar 2048 px completos sería tirar memoria. Mientras decodifica,
 * el consumidor dibuja la geometría pura; nunca bloquea el arranque.
 */
@Composable
fun rememberArtworkBitmap(
    resId: Int,
    sampleSize: Int = ARTWORK_SAMPLE_SIZE,
): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, resId, sampleSize) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                BitmapFactory.decodeResource(context.resources, resId, options)
            }.getOrNull()
                ?.let(Bitmap::asImageBitmap)
        }
    }
}

private const val ARTWORK_SAMPLE_SIZE = 4
