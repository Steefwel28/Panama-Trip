package com.panamatrip.app.features.onboarding.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.rememberArtworkBitmap
import com.panamatrip.app.core.designsystem.haptic.rememberElasticSplashHaptics
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Los tres actos del splash: puente â†’ Ã¡guila harpÃ­a â†’ volcÃ¡n BarÃº. */
private enum class SplashAct { BRIDGE, EAGLE, VOLCANO }

private val acts = SplashAct.entries.toList()

/**
 * Splash Bento mutante: una Ãºnica ventana central grande rodeada de dos
 * anillos concÃ©ntricos finos que muta en tres actos (~1.4 s cada uno) con
 * resortes [PanamaMotion.bouncy] y hÃ¡ptica en crescendo. Se ejecuta una sola
 * vez por arranque de Activity (lo controla `rememberSaveable` en Main) y un
 * toque en cualquier parte lo salta al instante.
 *
 * `full = true` (primer arranque tras instalar o actualizar) recorre los tres
 * actos (~4.5 s) para apreciar las tres ilustraciones; los arranques diarios
 * ejecutan un acto corto (~1.6 s) con el wordmark.
 */
@Composable
fun PanamaSplash(
    onFinished: () -> Unit,
    full: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberElasticSplashHaptics()
    val scope = rememberCoroutineScope()
    val act = remember { Animatable(0f) }
    val wordmark = remember { Animatable(0f) }
    var skipped by rememberSaveable { mutableStateOf(false) }
    val skipHint = stringResource(R.string.splash_skip_hint)
    val performedActs = if (full) acts else listOf(SplashAct.VOLCANO)

    LaunchedEffect(Unit) {
        // Rotar a mitad del splash no lo reinicia: si ya se saltÃ³, se cierra al instante.
        if (skipped) {
            onFinished()
            return@LaunchedEffect
        }
        haptics.play(scope)
        // Tres actos completos (~1.4 s cada uno) o el acto corto del día a día.
        performedActs.forEachIndexed { index, _ ->
            if (skipped) return@LaunchedEffect
            act.animateTo(targetValue = index + 1f, animationSpec = PanamaMotion.bouncy())
            delay(if (full) ACT_HOLD_MILLIS else SHORT_ACT_HOLD_MILLIS)
        }
        // Remate: el wordmark emerge con el THUD final de la coreografÃ­a.
        wordmark.animateTo(1f, animationSpec = tween(durationMillis = WORDMARK_TWEEN_MILLIS))
        delay(if (full) WORDMARK_HOLD_MILLIS else SHORT_WORDMARK_HOLD_MILLIS)
        if (!skipped) onFinished()
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures {
                    if (!skipped) {
                        skipped = true
                        haptics.cancel()
                        onFinished()
                    }
                }
            }
            .semantics { contentDescription = skipHint },
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MorphingSplashWindow(act = act.value, sequence = performedActs)
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = stringResource(R.string.home_brand),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = (-1.4).sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.graphicsLayer {
                    alpha = wordmark.value
                    translationY = (1f - wordmark.value) * 18.dp.toPx()
                },
            )
            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.graphicsLayer { alpha = wordmark.value },
            )
        }
    }
}

/**
 * Ventana central + dos anillos concÃ©ntricos finos. El arte oficial de cada
 * acto (puente, Ã¡guila, volcÃ¡n) vive enmarcado dentro de la geometrÃ­a Pixel.
 * Entre actos la geometrÃ­a saliente se desvanece mientras la entrante aterriza
 * con un resorte: la mutaciÃ³n es continua, nunca un corte seco.
 */
@Composable
private fun MorphingSplashWindow(act: Float, sequence: List<SplashAct>) {
    val background = MaterialTheme.colorScheme.primaryContainer
    val ringColor = MaterialTheme.colorScheme.tertiary
    val ringOutline = MaterialTheme.colorScheme.outlineVariant
    // Arte oficial decodificado fuera del hilo principal con submuestreo.
    val bridgeArt = rememberArtworkBitmap(R.drawable.badge_puente_americas)
    val eagleArt = rememberArtworkBitmap(R.drawable.badge_aguila_harpia)
    val volcanoArt = rememberArtworkBitmap(R.drawable.badge_volcan_baru)
    val artwork = mapOf(
        SplashAct.BRIDGE to bridgeArt.value,
        SplashAct.EAGLE to eagleArt.value,
        SplashAct.VOLCANO to volcanoArt.value,
    )

    Canvas(modifier = Modifier.size(SPLASH_WINDOW_SIZE)) {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h / 2f)

        // Dos anillos concÃ©ntricos finos que respiran con el progreso del acto.
        val pulse = 1f + 0.02f * kotlin.math.sin(act * PULSE_WAVES * Math.PI.toFloat())
        val ringStroke = h * 0.008f
        drawCircle(
            color = ringOutline,
            radius = w * 0.42f * pulse,
            center = center,
            style = Stroke(width = ringStroke),
        )
        drawCircle(
            color = ringColor.copy(alpha = 0.65f),
            radius = w * 0.48f * pulse,
            center = center,
            style = Stroke(width = ringStroke * 0.8f),
        )

        val index = act.toInt().coerceIn(0, sequence.size - 1)
        val blend = (act - index).coerceIn(0f, 1f)
        val outgoing = windowPath(sequence[index], size)
        val incoming = if (index + 1 < sequence.size) windowPath(sequence[index + 1], size) else null

        val tilt = when (sequence[index]) {
            SplashAct.BRIDGE -> PILLED_TILT_DEGREES
            else -> 0f
        }

        // GeometrÃ­a saliente (acto en curso que aÃºn no termina de mutar).
        drawWindow(
            path = outgoing,
            background = background,
            artwork = artwork[sequence[index]],
            alpha = 1f,
            tiltDegrees = tilt,
        )

        // MutaciÃ³n elÃ¡stica hacia el siguiente acto.
        if (incoming != null && blend > 0f) {
            drawWindow(
                path = incoming,
                background = background,
                artwork = artwork[sequence[index + 1]],
                alpha = blend,
                tiltDegrees = 0f,
            )
        }
    }
}

/** Pinta la ventana sÃ³lida y enmarca el arte del acto recortado dentro de ella. */
private fun DrawScope.drawWindow(
    path: Path,
    background: Color,
    artwork: ImageBitmap?,
    alpha: Float,
    tiltDegrees: Float,
) {
    rotate(degrees = tiltDegrees, pivot = Offset(size.width / 2f, size.height / 2f)) {
        clipPath(path) {
            drawRect(color = background.copy(alpha = alpha))
            if (artwork != null) {
                drawArtworkInside(artwork, alpha)
            }
        }
    }
}

/** Arte centrado con sangrado leve: llena la ventana sin salirse del marco. */
private fun DrawScope.drawArtworkInside(artwork: ImageBitmap, alpha: Float) {
    if (artwork.width <= 0 || artwork.height <= 0) return
    val scale = min(
        size.width / artwork.width,
        size.height / artwork.height,
    ) * ARTWORK_BLEED
    val dstWidth = artwork.width * scale
    val dstHeight = artwork.height * scale
    drawImage(
        image = artwork,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(artwork.width, artwork.height),
        dstOffset = IntOffset(
            ((size.width - dstWidth) / 2f).toInt(),
            ((size.height - dstHeight) / 2f).toInt(),
        ),
        dstSize = IntSize(dstWidth.toInt(), dstHeight.toInt()),
        alpha = alpha,
    )
}

/** GeometrÃ­a Pixel de la ventana por acto: pÃ­ldora, trÃ©bol y sello festoneado. */
private fun windowPath(act: SplashAct, size: Size): Path = Path().apply {
    fillType = PathFillType.NonZero
    when (act) {
        SplashAct.BRIDGE -> {
            // PÃ­ldora inclinada Pixel.
            addRoundRect(
                RoundRect(
                    Rect(
                        Offset(size.width * 0.09f, size.height * 0.26f),
                        Size(size.width * 0.82f, size.height * 0.48f),
                    ),
                    CornerRadius(size.height * 0.24f, size.height * 0.24f),
                ),
            )
        }

        SplashAct.EAGLE -> {
            // TrÃ©bol de 4 lÃ³bulos Pixel.
            val radius = size.minDimension * 0.27f
            addOval(Rect(center = Offset(size.width * 0.32f, size.height * 0.32f), radius = radius))
            addOval(Rect(center = Offset(size.width * 0.68f, size.height * 0.32f), radius = radius))
            addOval(Rect(center = Offset(size.width * 0.32f, size.height * 0.68f), radius = radius))
            addOval(Rect(center = Offset(size.width * 0.68f, size.height * 0.68f), radius = radius))
        }

        SplashAct.VOLCANO -> {
            // Sello festoneado Pixel.
            val middle = Offset(size.width / 2f, size.height / 2f)
            addOval(Rect(center = middle, radius = size.minDimension * 0.32f))
            repeat(8) { index ->
                val angle = Math.toRadians((index * 45).toDouble())
                val cx = middle.x + (Math.cos(angle) * size.width * 0.26f).toFloat()
                val cy = middle.y + (Math.sin(angle) * size.height * 0.26f).toFloat()
                addOval(Rect(center = Offset(cx, cy), radius = size.minDimension * 0.13f))
            }
        }
    }
}


private val SPLASH_WINDOW_SIZE = 260.dp

/** Respiración entre actos del splash completo (~1.4 s por acto). */
private const val ACT_HOLD_MILLIS = 380L
private const val SHORT_ACT_HOLD_MILLIS = 80L
private const val WORDMARK_TWEEN_MILLIS = 360
private const val WORDMARK_HOLD_MILLIS = 420L
private const val SHORT_WORDMARK_HOLD_MILLIS = 300L
private const val PULSE_WAVES = 3f
private const val PILLED_TILT_DEGREES = -8f
private const val ARTWORK_BLEED = 1.18f
