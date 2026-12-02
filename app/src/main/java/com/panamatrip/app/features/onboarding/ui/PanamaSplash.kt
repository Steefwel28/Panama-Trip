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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.haptic.rememberElasticSplashHaptics
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Los tres actos del splash: puente → águila harpía → volcán Barú. */
private enum class SplashAct { BRIDGE, EAGLE, VOLCANO }

private val acts = SplashAct.entries.toList()

/**
 * Splash Bento mutante: una única ventana central grande rodeada de dos
 * anillos concéntricos finos que muta en tres actos (~950 ms cada uno) con
 * resortes [PanamaMotion.bouncy] y háptica en crescendo. Se ejecuta una sola
 * vez por arranque de Activity (lo controla `rememberSaveable` en Main) y un
 * toque en cualquier parte lo salta al instante.
 */
@Composable
fun PanamaSplash(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberElasticSplashHaptics()
    val scope = rememberCoroutineScope()
    val act = remember { Animatable(0f) }
    val wordmark = remember { Animatable(0f) }
    var skipped by remember { mutableStateOf(false) }
    val skipHint = stringResource(R.string.splash_skip_hint)

    LaunchedEffect(Unit) {
        if (skipped) return@LaunchedEffect
        haptics.play(scope)
        // Tres actos: cada mutación es un resorte bouncy que asienta en ~950 ms.
        repeat(acts.size) { index ->
            if (skipped) return@LaunchedEffect
            act.animateTo(targetValue = index + 1f, animationSpec = PanamaMotion.bouncy())
            delay(ACT_GAP_MILLIS)
        }
        // Remate: el wordmark emerge con el THUD final de la coreografía.
        wordmark.animateTo(1f, animationSpec = tween(durationMillis = 360))
        delay(WORDMARK_HOLD_MILLIS)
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
            MorphingSplashWindow(act = act.value)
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
 * Ventana central + dos anillos concéntricos finos. Entre actos la geometría
 * saliente se desvanece mientras la entrante aterriza con un resorte: la
 * mutación es continua, nunca un corte seco.
 */
@Composable
private fun MorphingSplashWindow(act: Float) {
    val background = MaterialTheme.colorScheme.primaryContainer
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    val accent = MaterialTheme.colorScheme.primary
    val ringColor = MaterialTheme.colorScheme.tertiary
    val ringOutline = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = Modifier.size(SPLASH_WINDOW_SIZE)) {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h / 2f)

        // Dos anillos concéntricos finos que respiran con el progreso del acto.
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

        val index = act.toInt().coerceIn(0, acts.size - 1)
        val blend = (act - index).coerceIn(0f, 1f)
        val outgoing = windowPath(acts[index], size)
        val incoming = if (index + 1 < acts.size) windowPath(acts[index + 1], size) else null

        val tilt = when (acts[index]) {
            SplashAct.BRIDGE -> PILLED_TILT_DEGREES
            else -> 0f
        }

        // Geometría saliente (acto en curso que aún no termina de mutar).
        drawWindow(
            path = outgoing,
            background = background,
            alpha = 1f,
            tiltDegrees = tilt,
        ) { drawScene(acts[index], ink, accent) }

        // Mutación elástica hacia el siguiente acto.
        if (incoming != null && blend > 0f) {
            drawWindow(
                path = incoming,
                background = background,
                alpha = blend,
                tiltDegrees = 0f,
            ) { drawScene(acts[index + 1], ink, accent) }
        }
    }
}

/** Pinta la ventana sólida y recorta la escena dentro de ella. */
private fun DrawScope.drawWindow(
    path: Path,
    background: Color,
    alpha: Float,
    tiltDegrees: Float,
    scene: DrawScope.() -> Unit,
) {
    rotate(degrees = tiltDegrees, pivot = Offset(size.width / 2f, size.height / 2f)) {
        clipPath(path) {
            drawRect(color = background.copy(alpha = alpha))
            scene()
        }
    }
}

/** Geometría Pixel de la ventana por acto: píldora, trébol y sello festoneado. */
private fun windowPath(act: SplashAct, size: Size): Path = Path().apply {
    fillType = PathFillType.NonZero
    when (act) {
        SplashAct.BRIDGE -> {
            // Píldora inclinada Pixel.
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
            // Trébol de 4 lóbulos Pixel.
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

private fun DrawScope.drawScene(act: SplashAct, ink: Color, accent: Color) {
    when (act) {
        SplashAct.BRIDGE -> drawAmericasBridge(ink, accent)
        SplashAct.EAGLE -> drawHarpyEagle(ink, accent)
        SplashAct.VOLCANO -> drawBaruVolcano(ink, accent)
    }
}

/**
 * Puente de las Américas: trazo fino de dos tonos sobre dos líneas paralelas
 * del Canal. Nada de rellenos pesados.
 */
private fun DrawScope.drawAmericasBridge(ink: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val thin = h * 0.014f

    // Dos líneas paralelas del Canal.
    repeat(2) { index ->
        val y = h * (0.78f + index * 0.08f)
        drawLine(
            color = ink.copy(alpha = 0.6f - index * 0.15f),
            start = Offset(w * 0.08f, y),
            end = Offset(w * 0.92f, y),
            strokeWidth = thin,
            cap = StrokeCap.Round,
        )
    }

    // Sol mínimo en dos tonos.
    drawCircle(
        color = accent.copy(alpha = 0.9f),
        radius = w * 0.07f,
        center = Offset(w * 0.82f, h * 0.2f),
    )

    // Tablero del puente (trazo continuo).
    drawLine(
        color = ink,
        start = Offset(w * 0.08f, h * 0.6f),
        end = Offset(w * 0.92f, h * 0.6f),
        strokeWidth = thin * 1.6f,
        cap = StrokeCap.Round,
    )

    // Torres, cables y tirantes en trazo fino de dos tonos.
    listOf(0.32f, 0.68f).forEach { x ->
        drawLine(
            color = ink,
            start = Offset(w * x, h * 0.6f),
            end = Offset(w * x, h * 0.24f),
            strokeWidth = thin,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = accent,
            start = Offset(w * x, h * 0.24f),
            end = Offset(w * (x - 0.2f), h * 0.6f),
            strokeWidth = thin * 0.7f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = accent,
            start = Offset(w * x, h * 0.24f),
            end = Offset(w * (x + 0.2f), h * 0.6f),
            strokeWidth = thin * 0.7f,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = ink,
            radius = thin * 1.1f,
            center = Offset(w * x, h * 0.22f),
        )
    }
}

/**
 * Águila Harpía en 3 trazos limpios: cresta, pico ganchudo y ala; sin
 * relleno negro pesado.
 */
private fun DrawScope.drawHarpyEagle(ink: Color, accent: Color) {
    val w = size.width
    val h = size.height
    val stroke = h * 0.016f

    // Trazo 1: cabeza y cresta de plumas.
    drawCircle(
        color = ink,
        radius = w * 0.11f,
        center = Offset(w * 0.5f, h * 0.32f),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
    repeat(3) { index ->
        val baseX = w * (0.42f + index * 0.08f)
        drawLine(
            color = ink,
            start = Offset(baseX, h * 0.26f),
            end = Offset(baseX + w * 0.02f, h * 0.12f),
            strokeWidth = stroke * 0.8f,
            cap = StrokeCap.Round,
        )
    }

    // Trazo 2: pico ganchudo.
    val beak = Path().apply {
        moveTo(w * 0.6f, h * 0.3f)
        cubicTo(w * 0.7f, h * 0.3f, w * 0.72f, h * 0.4f, w * 0.62f, h * 0.42f)
    }
    drawPath(beak, accent, style = Stroke(width = stroke, cap = StrokeCap.Round))

    // Trazo 3: alas desplegadas.
    val leftWing = Path().apply {
        moveTo(w * 0.46f, h * 0.4f)
        cubicTo(w * 0.26f, h * 0.36f, w * 0.14f, h * 0.5f, w * 0.12f, h * 0.72f)
        cubicTo(w * 0.3f, h * 0.64f, w * 0.4f, h * 0.66f, w * 0.5f, h * 0.58f)
    }
    val rightWing = Path().apply {
        moveTo(w * 0.54f, h * 0.4f)
        cubicTo(w * 0.74f, h * 0.36f, w * 0.86f, h * 0.5f, w * 0.88f, h * 0.72f)
        cubicTo(w * 0.7f, h * 0.64f, w * 0.6f, h * 0.66f, w * 0.5f, h * 0.58f)
    }
    drawPath(leftWing, ink, style = Stroke(width = stroke, cap = StrokeCap.Round))
    drawPath(rightWing, ink, style = Stroke(width = stroke, cap = StrokeCap.Round))

    // Cola en trazo mínimo para cerrar la silueta.
    drawLine(
        color = ink.copy(alpha = 0.8f),
        start = Offset(w * 0.5f, h * 0.58f),
        end = Offset(w * 0.5f, h * 0.86f),
        strokeWidth = stroke * 0.8f,
        cap = StrokeCap.Round,
    )
}

/** Volcán Barú: silueta sólida con un sol minimalista detrás de la cumbre. */
private fun DrawScope.drawBaruVolcano(ink: Color, accent: Color) {
    val w = size.width
    val h = size.height

    // Sol detrás de la cumbre.
    drawCircle(
        color = accent.copy(alpha = 0.95f),
        radius = w * 0.09f,
        center = Offset(w * 0.5f, h * 0.24f),
    )

    val mountain = Path().apply {
        moveTo(w * 0.08f, h * 0.88f)
        lineTo(w * 0.34f, h * 0.44f)
        lineTo(w * 0.44f, h * 0.32f)
        lineTo(w * 0.5f, h * 0.4f)
        lineTo(w * 0.56f, h * 0.32f)
        lineTo(w * 0.66f, h * 0.44f)
        lineTo(w * 0.92f, h * 0.88f)
        close()
    }
    drawPath(mountain, ink)

    // Cráter en tono claro.
    val crater = Path().apply {
        moveTo(w * 0.44f, h * 0.32f)
        lineTo(w * 0.5f, h * 0.4f)
        lineTo(w * 0.56f, h * 0.32f)
        lineTo(w * 0.52f, h * 0.36f)
        lineTo(w * 0.48f, h * 0.36f)
        close()
    }
    drawPath(crater, accent.copy(alpha = 0.85f))

    // Fumarola.
    drawCircle(color = ink.copy(alpha = 0.3f), radius = w * 0.03f, center = Offset(w * 0.5f, h * 0.26f))
    drawCircle(color = ink.copy(alpha = 0.2f), radius = w * 0.045f, center = Offset(w * 0.46f, h * 0.18f))

    // Base de vegetación.
    drawLine(
        color = ink,
        start = Offset(w * 0.06f, h * 0.9f),
        end = Offset(w * 0.94f, h * 0.9f),
        strokeWidth = h * 0.02f,
        cap = StrokeCap.Round,
    )
}

private val SPLASH_WINDOW_SIZE = 260.dp
private const val ACT_GAP_MILLIS = 60L
private const val WORDMARK_HOLD_MILLIS = 420L
private const val PULSE_WAVES = 3f
private const val PILLED_TILT_DEGREES = -8f
