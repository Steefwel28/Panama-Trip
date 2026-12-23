package com.panamatrip.app.features.profile.ui

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.data.photo.ImageCropper
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Encuadre interactivo a pantalla completa en su propia ventana: queda por
 * encima de cualquier bottom sheet o modal abierto. El fondo es la imagen
 * elegida desenfocada (API 31+) o un scrim oscuro sólido antes; el marco de
 * recorte vive centrado con cuadrícula guía de tercios y la imagen se
 * arrastra y acerca con pinza. Confirmar emite la ventana visible en
 * píxeles para que el ViewModel recorte y persista; el gesto vive aquí
 * porque es estado puramente visual, sin lógica de negocio.
 */
@Composable
fun ImageCropSheet(
    request: ProfileViewModel.ImageCropRequest,
    decoder: suspend (Uri) -> Bitmap?,
    onConfirm: (ImageCropper.CropWindow) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPanamaHaptics()
    val gesture = remember(request.uri) { CropGestureState() }
    val bitmap by produceState<Bitmap?>(key1 = request.uri, initialValue = null) {
        value = decoder(request.uri)
    }
    val blurredBackdropAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            // Desenfoque NATIVO solo sobre la imagen de fondo (API 31+);
            // en API 26–30 el modificador es no-op y queda el scrim sólido.
            bitmap?.let { source ->
                if (blurredBackdropAvailable) {
                    Image(
                        bitmap = source.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(BACKDROP_BLUR),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Color.Black.copy(
                            alpha = if (blurredBackdropAvailable) SCRIM_BLURRED else SCRIM_SOLID,
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = CropDimens.horizontal,
                            end = CropDimens.horizontal,
                            top = CropDimens.vertical,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(
                            if (request.target == ImageCropper.Target.AVATAR) {
                                R.string.crop_title_avatar
                            } else {
                                R.string.crop_title_banner
                            },
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.crop_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    val current = bitmap
                    if (current == null) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(40.dp),
                        )
                    } else {
                        CropCanvas(
                            bitmap = current,
                            aspectRatio = request.target.aspectRatio,
                            circular = request.target == ImageCropper.Target.AVATAR,
                            gesture = gesture,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = CropDimens.horizontal,
                            end = CropDimens.horizontal,
                            top = CropDimens.vertical,
                            bottom = CropDimens.vertical,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(CropDimens.vertical),
                ) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.crop_cancel))
                    }
                    Button(
                        onClick = {
                            gesture.snapshot()?.let { window ->
                                haptics.confirm()
                                onConfirm(window)
                            }
                        },
                        enabled = bitmap != null,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.crop_confirm))
                    }
                }
            }
        }
    }
}

/** Estado del gesto de encuadre: escala, pan y máscara vigentes. */
private class CropGestureState {
    var coverScale by mutableStateOf(1f)
        private set
    var scale by mutableStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var windowWidthPx by mutableStateOf(0f)
        private set
    var windowHeightPx by mutableStateOf(0f)
        private set

    fun initialize(
        coverScale: Float,
        windowWidthPx: Float,
        windowHeightPx: Float,
        bitmapWidth: Float,
        bitmapHeight: Float,
    ) {
        this.coverScale = coverScale
        this.windowWidthPx = windowWidthPx
        this.windowHeightPx = windowHeightPx
        scale = coverScale
        // Arranque centrado, como el encuadre por defecto de Facebook.
        offset = clampOffset(
            Offset(
                (windowWidthPx - bitmapWidth * coverScale) / 2f,
                (windowHeightPx - bitmapHeight * coverScale) / 2f,
            ),
            coverScale,
            bitmapWidth,
            bitmapHeight,
        )
    }

    fun onTransform(centroid: Offset, pan: Offset, zoom: Float, bitmapWidth: Float, bitmapHeight: Float) {
        val newScale = (scale * zoom).coerceIn(coverScale, coverScale * MAX_ZOOM)
        val ratio = newScale / scale
        // Ancla el punto bajo los dedos mientras se acerca.
        val anchored = Offset(
            centroid.x - (centroid.x - offset.x) * ratio + pan.x,
            centroid.y - (centroid.y - offset.y) * ratio + pan.y,
        )
        scale = newScale
        offset = clampOffset(anchored, newScale, bitmapWidth, bitmapHeight)
    }

    /** Ventana visible en píxeles de pantalla; null si aún no hay gesto/máscara. */
    fun snapshot(): ImageCropper.CropWindow? =
        if (windowWidthPx > 0f && windowHeightPx > 0f) {
            ImageCropper.CropWindow(
                scale = scale,
                offsetX = offset.x,
                offsetY = offset.y,
                windowWidthPx = windowWidthPx,
                windowHeightPx = windowHeightPx,
            )
        } else {
            null
        }

    private fun clampOffset(candidate: Offset, atScale: Float, bitmapWidth: Float, bitmapHeight: Float): Offset {
        val maxX = (windowWidthPx - bitmapWidth * atScale).coerceAtMost(0f)
        val maxY = (windowHeightPx - bitmapHeight * atScale).coerceAtMost(0f)
        return Offset(candidate.x.coerceIn(maxX, 0f), candidate.y.coerceIn(maxY, 0f))
    }
}

@Composable
private fun CropCanvas(
    bitmap: Bitmap,
    aspectRatio: Float,
    circular: Boolean,
    gesture: CropGestureState,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val horizontalMargin = with(density) { CropDimens.horizontal.toPx() }
        val windowWidthPx = with(density) {
            (maxWidth.toPx() - horizontalMargin * 2).coerceAtLeast(1f)
        }
        val windowHeightPx = (windowWidthPx / aspectRatio).coerceAtMost(
            with(density) { maxHeight.toPx() },
        )
        val bitmapWidth = bitmap.width.toFloat()
        val bitmapHeight = bitmap.height.toFloat()
        val coverScale = max(
            windowWidthPx / bitmapWidth,
            windowHeightPx / bitmapHeight,
        )

        // Recalcula el encuadre de arranque solo cuando cambia la imagen o la máscara.
        LaunchedEffect(bitmap, windowWidthPx, windowHeightPx) {
            gesture.initialize(coverScale, windowWidthPx, windowHeightPx, bitmapWidth, bitmapHeight)
        }

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .width(with(density) { windowWidthPx.toDp() })
                .height(with(density) { windowHeightPx.toDp() })
                .clipToBounds()
                .pointerInput(bitmap, layoutDirection) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        gesture.onTransform(centroid, pan, zoom, bitmapWidth, bitmapHeight)
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val image = bitmap.asImageBitmap()
                drawImage(
                    image = image,
                    dstOffset = IntOffset(gesture.offset.x.roundToInt(), gesture.offset.y.roundToInt()),
                    dstSize = IntSize(
                        (bitmapWidth * gesture.scale).roundToInt(),
                        (bitmapHeight * gesture.scale).roundToInt(),
                    ),
                )
                if (circular) {
                    val bounds = Rect(Offset.Zero, size)
                    val circlePath = Path().apply { addOval(bounds) }
                    // Cuadrícula guía de tercios confinada al círculo del avatar.
                    clipPath(circlePath) {
                        repeat(GRID_DIVISIONS - 1) { index ->
                            val fraction = (index + 1) / GRID_DIVISIONS.toFloat()
                            val x = size.width * fraction
                            val y = size.height * fraction
                            drawLine(
                                color = GRID_COLOR,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = GRID_STROKE_PX,
                            )
                            drawLine(
                                color = GRID_COLOR,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = GRID_STROKE_PX,
                            )
                        }
                    }
                    // Máscara oscura exterior para previsualizar exactamente el recorte circular.
                    val scrimPath = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(bounds)
                        addOval(bounds)
                    }
                    drawPath(
                        path = scrimPath,
                        color = Color.Black.copy(alpha = 0.62f),
                    )
                    drawOval(
                        color = Color.White.copy(alpha = 0.9f),
                        topLeft = Offset.Zero,
                        size = size,
                        style = Stroke(width = MASK_STROKE_PX),
                    )
                } else {
                    // Cuadrícula guía de tercios sobre la imagen encuadrada (portada 16:9).
                    repeat(GRID_DIVISIONS - 1) { index ->
                        val fraction = (index + 1) / GRID_DIVISIONS.toFloat()
                        val x = size.width * fraction
                        val y = size.height * fraction
                        drawLine(
                            color = GRID_COLOR,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = GRID_STROKE_PX,
                        )
                        drawLine(
                            color = GRID_COLOR,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = GRID_STROKE_PX,
                        )
                    }
                    // Borde blanco sutil: guía visual de la máscara rectangular.
                    drawRect(
                        color = Color.White.copy(alpha = 0.85f),
                        topLeft = Offset.Zero,
                        size = size,
                        style = Stroke(width = MASK_STROKE_PX),
                    )
                }
            }
        }
    }
}

private object CropDimens {
    val horizontal = 24.dp
    val vertical = 16.dp
}

private const val MAX_ZOOM = 8f
private const val MASK_STROKE_PX = 2f
private const val GRID_DIVISIONS = 3
private const val GRID_STROKE_PX = 1.5f
private val GRID_COLOR = Color.White.copy(alpha = 0.45f)
private val BACKDROP_BLUR = 24.dp
private const val SCRIM_BLURRED = 0.62f
private const val SCRIM_SOLID = 1f
