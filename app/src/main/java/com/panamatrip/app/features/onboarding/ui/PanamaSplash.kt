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
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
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
    // Objetivo del resorte en curso: fija el acto saliente aunque el spring
    // haga overshoot, para que la mutacion no de un salto en el pico.
    var actTarget by remember { mutableStateOf(1f) }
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
            actTarget = index + 1f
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
            MorphingSplashWindow(act = act.value, actTarget = actTarget, sequence = performedActs)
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
 * Ventana central + dos anillos concéntricos finos. El arte oficial de cada
 * acto (puente, águila, volcán) vive enmarcado dentro de la geometría Pixel.
 * Entre actos la geometría MUTA de verdad: se interpola el radio de ambas
 * formas (todas son estelarmente convexas) punto a punto, con el arte
 * encadenándose en crossfade dentro de la misma ventana. Nunca un corte seco.
 */
@Composable
private fun MorphingSplashWindow(
    act: Float,
    actTarget: Float,
    sequence: List<SplashAct>,
) {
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

        // Dos anillos concéntricos finos que respiran con el progreso del acto.
        // Margen de 4 %: el pulso no debe rozar el borde del Canvas.
        val pulse = 1f + 0.02f * kotlin.math.sin(act * PULSE_WAVES * Math.PI.toFloat())
        val ringStroke = h * 0.008f
        drawCircle(
            color = ringOutline,
            radius = w * 0.41f * pulse,
            center = center,
            style = Stroke(width = ringStroke),
        )
        drawCircle(
            color = ringColor.copy(alpha = 0.65f),
            radius = w * 0.46f * pulse,
            center = center,
            style = Stroke(width = ringStroke * 0.8f),
        )

        // El objetivo del spring fija el acto saliente: el overshoot del
        // resorte no hace saltar el índice ni el crossfade de golpe.
        val index = (actTarget.toInt() - 1).coerceIn(0, sequence.size - 1)
        val blend = (act - index).coerceIn(0f, 1f)
        val incomingAct = sequence.getOrNull(index + 1)

        val path = morphedWindowPath(sequence[index], incomingAct, blend, size)
        val tilt = if (sequence[index] == SplashAct.BRIDGE) {
            PILLED_TILT_DEGREES * (1f - blend)
        } else {
            0f
        }

        drawWindow(
            path = path,
            background = background,
            artworkOut = artwork[sequence[index]],
            artworkIn = incomingAct?.let { artwork[it] },
            blend = blend,
            tiltDegrees = tilt,
        )
    }
}

/** Pinta la ventana sólida y enmarca el arte del acto recortado dentro de ella. */
private fun DrawScope.drawWindow(
    path: Path,
    background: Color,
    artworkOut: ImageBitmap?,
    artworkIn: ImageBitmap?,
    blend: Float,
    tiltDegrees: Float,
) {
    rotate(degrees = tiltDegrees, pivot = Offset(size.width / 2f, size.height / 2f)) {
        clipPath(path) {
            drawRect(color = background)
            if (artworkOut != null && blend < 1f) {
                drawArtworkInside(artworkOut, 1f - blend)
            }
            if (artworkIn != null && blend > 0f) {
                drawArtworkInside(artworkIn, blend)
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

/**
 * Geometría Pixel de la ventana por acto: píldora, trébol y sello festoneado.
 * Las tres son estelarmente convexas, así que la mutación interpola el radio
 * punto a punto en vez de hacer crossfade entre formas distintas.
 */
private fun morphedWindowPath(
    outgoing: SplashAct,
    incoming: SplashAct?,
    blend: Float,
    size: Size,
): Path = Path().apply {
    fillType = PathFillType.NonZero
    if (incoming == null || blend <= 0f) {
        addPath(windowPath(outgoing, size))
        return@apply
    }
    val steps = MORPH_SAMPLES
    val centerX = size.width / 2f
    val centerY = size.height / 2f
    var i = 0
    while (i < steps) {
        val angle = (i.toFloat() / steps) * (2.0 * PI).toFloat()
        val radius = lerp(
            windowRadius(outgoing, angle, size),
            windowRadius(incoming, angle, size),
            blend,
        )
        val point = Offset(
            centerX + cos(angle) * radius,
            centerY + sin(angle) * radius,
        )
        if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        i++
    }
    close()
}

/** Distancia del centro al borde de la geometría del acto en el ángulo dado. */
private fun windowRadius(act: SplashAct, angle: Float, size: Size): Float {
    val m = size.minDimension
    val dx = cos(angle)
    val dy = sin(angle)
    return when (act) {
        SplashAct.BRIDGE -> stadiumRadius(dx, dy, m)

        SplashAct.EAGLE -> {
            // Trébol: unión de 4 círculos en las esquinas internas.
            val radius = m * 0.27f
            val offset = m * 0.18f
            maxOf(
                circleExitT(-offset, -offset, radius, dx, dy),
                circleExitT(offset, -offset, radius, dx, dy),
                circleExitT(-offset, offset, radius, dx, dy),
                circleExitT(offset, offset, radius, dx, dy),
            )
        }

        SplashAct.VOLCANO -> {
            // Sello festoneado: óvalo central + 8 pétalos cada 45°.
            var radius = m * 0.32f
            val petalDistance = m * 0.26f
            val petalRadius = m * 0.13f
            repeat(8) { index ->
                val anglePetal = (index * 45f) * (PI.toFloat() / 180f)
                radius = maxOf(
                    radius,
                    circleExitT(
                        cos(anglePetal) * petalDistance,
                        sin(anglePetal) * petalDistance,
                        petalRadius,
                        dx,
                        dy,
                    ),
                )
            }
            radius
        }
    }
}

/** Salida del rayo desde el centro a través de un círculo; -1 si no lo cruza. */
private fun circleExitT(cx: Float, cy: Float, radius: Float, dx: Float, dy: Float): Float {
    val projection = dx * cx + dy * cy
    val discriminant = projection * projection + radius * radius - (cx * cx + cy * cy)
    if (discriminant < 0f) return -1f
    return projection + sqrt(discriminant)
}

/**
 * Píldora (stadium): rectángulo con extremos semicirculares. El Canvas del
 * splash es cuadrado, así que el radio sale de unir el rectángulo interior
 * (half-width `xc`) con los dos círculos de radio `r` en los extremos.
 */
private fun stadiumRadius(dx: Float, dy: Float, m: Float): Float {
    val xc = m * 0.17f
    val r = m * 0.24f
    val ax = abs(dx)
    val ay = abs(dy)
    var t = Float.POSITIVE_INFINITY
    if (ax > 1e-6f) t = min(t, xc / ax)
    if (ay > 1e-6f) t = min(t, r / ay)
    val discriminant = r * r - xc * xc * ay * ay
    if (discriminant >= 0f) {
        t = maxOf(t, ax * xc + sqrt(discriminant))
    }
    return t
}

/** Geometría Pixel de la ventana por acto (respaldo para un solo acto). */
private fun windowPath(act: SplashAct, size: Size): Path = Path().apply {
    fillType = PathFillType.NonZero
    val steps = MORPH_SAMPLES
    val centerX = size.width / 2f
    val centerY = size.height / 2f
    var i = 0
    while (i < steps) {
        val angle = (i.toFloat() / steps) * (2.0 * PI).toFloat()
        val radius = windowRadius(act, angle, size)
        val point = Offset(
            centerX + cos(angle) * radius,
            centerY + sin(angle) * radius,
        )
        if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        i++
    }
    close()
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
/** Muestras del radio al mutar la geometría: suficientes para verse liso. */
private const val MORPH_SAMPLES = 120
