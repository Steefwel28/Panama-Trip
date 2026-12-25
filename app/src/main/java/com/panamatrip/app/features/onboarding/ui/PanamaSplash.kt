package com.panamatrip.app.features.onboarding.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.theme.LocalReducedMotion
import com.panamatrip.app.core.designsystem.theme.LocalResolvedTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Splash navideño corto y limpio (~1.7 s, saltable al instante):
 * - Respeta estrictamente `#000000` puro cuando el modo OLED está activo.
 * - Transición de entrada y salida suave (sin salto brusco ni destello en blanco),
 *   respetando «Quitar animaciones» y adaptando el tamaño en ventana dividida.
 * - Cierra con **Panamá Trip** y **"Con paso firme"**.
 */
@Composable
fun PanamaSplash(
    onFinished: () -> Unit,
    full: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val resolvedTheme = LocalResolvedTheme.current
    val reducedMotion = LocalReducedMotion.current
    val compactHeight = LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP
    val haptics = rememberPanamaHaptics()
    val emblemReveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val snowDrift = remember { Animatable(0f) }
    val closingReveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val exitAlpha = remember { Animatable(1f) }
    var skipped by rememberSaveable { mutableStateOf(false) }
    val skipHint = stringResource(R.string.splash_skip_hint)

    LaunchedEffect(reducedMotion) {
        if (skipped) {
            onFinished()
            return@LaunchedEffect
        }
        if (reducedMotion) {
            delay(REDUCED_MOTION_HOLD_MILLIS)
            if (!skipped) onFinished()
            return@LaunchedEffect
        }
        // Caída suave de copos en paralelo durante toda la secuencia corta.
        launch {
            snowDrift.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (full) FULL_SNOW_MILLIS else SHORT_SNOW_MILLIS,
                    easing = LinearEasing,
                ),
            )
        }
        // Solapamiento suave de emblema y marca para evitar cortes bruscos al abrir.
        launch {
            delay(CLOSING_OVERLAP_DELAY_MILLIS)
            if (!skipped) {
                haptics.confirm()
                closingReveal.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = CLOSING_TWEEN_MILLIS,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
        }
        emblemReveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = EMBLEM_REVEAL_MILLIS,
                easing = FastOutSlowInEasing,
            ),
        )
        delay(if (full) FULL_CLOSING_HOLD_MILLIS else SHORT_CLOSING_HOLD_MILLIS)
        if (skipped) return@LaunchedEffect

        exitAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = EXIT_FADE_MILLIS, easing = FastOutSlowInEasing),
        )
        if (!skipped) onFinished()
    }

    // OLED aislado: fondo #000000 puro garantizado.
    val surfaceColor = if (resolvedTheme.isOled) {
        Color.Black
    } else {
        MaterialTheme.colorScheme.surface
    }
    val emblemSize = if (compactHeight) COMPACT_EMBLEM_SIZE else EMBLEM_SIZE

    Surface(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures {
                    if (!skipped) {
                        skipped = true
                        onFinished()
                    }
                }
            }
            .semantics { contentDescription = skipHint },
        color = surfaceColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .graphicsLayer { alpha = exitAlpha.value },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            HolidaySplashEmblem(
                reveal = emblemReveal.value,
                snowProgress = snowDrift.value,
                isDarkOrOled = resolvedTheme.darkTheme || resolvedTheme.isOled,
                emblemSize = emblemSize,
            )
            Spacer(modifier = Modifier.height(if (compactHeight) 14.dp else 22.dp))
            Text(
                text = stringResource(R.string.splash_brand_title),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = (-1.1).sp,
                ),
                color = if (resolvedTheme.isOled) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.graphicsLayer {
                    alpha = closingReveal.value
                    translationY = (1f - closingReveal.value) * 10.dp.toPx()
                },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.titleSmall,
                color = HolidayGold,
                modifier = Modifier.graphicsLayer {
                    alpha = closingReveal.value
                    translationY = (1f - closingReveal.value) * 6.dp.toPx()
                },
            )
        }
    }
}

@Composable
private fun HolidaySplashEmblem(
    reveal: Float,
    snowProgress: Float,
    isDarkOrOled: Boolean,
    emblemSize: Dp,
) {
    val pinePrimary = MaterialTheme.colorScheme.primary
    val pineHighlight = if (isDarkOrOled) Color(0xFF4F9D75) else Color(0xFF2B6F50)
    val ringColor = if (isDarkOrOled) HolidayGold.copy(alpha = 0.55f) else HolidayGold.copy(alpha = 0.70f)
    val snowColor = if (isDarkOrOled) Color.White.copy(alpha = 0.72f) else pinePrimary.copy(alpha = 0.35f)

    Canvas(
        modifier = Modifier
            .size(emblemSize)
            .graphicsLayer {
                val s = 0.92f + 0.08f * reveal.coerceIn(0f, 1f)
                scaleX = s
                scaleY = s
                alpha = reveal.coerceIn(0f, 1f)
            },
    ) {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h / 2f)

        // Aro navideño limpio
        drawCircle(
            color = ringColor,
            radius = w * 0.43f,
            center = center,
            style = Stroke(width = 2.4.dp.toPx()),
        )

        // Copos suaves cayendo dentro del emblema
        snowSeeds.forEach { seed ->
            val driftY = ((seed.y + snowProgress * seed.speed) % 0.78f) + 0.11f
            val driftX = seed.x + sin((snowProgress * 2f * PI + seed.phase).toFloat()) * 0.025f
            val pt = Offset(w * driftX, h * driftY)
            if ((pt - center).getDistance() < w * 0.40f) {
                drawCircle(
                    color = snowColor,
                    radius = seed.radiusDp.dp.toPx(),
                    center = pt,
                )
            }
        }

        // Silueta geométrica limpia de pino navideño en 3 niveles
        val tree = Path().apply {
            moveTo(center.x, h * 0.25f)
            lineTo(center.x + w * 0.13f, h * 0.44f)
            lineTo(center.x + w * 0.07f, h * 0.44f)
            lineTo(center.x + w * 0.19f, h * 0.60f)
            lineTo(center.x + w * 0.11f, h * 0.60f)
            lineTo(center.x + w * 0.24f, h * 0.75f)
            lineTo(center.x - w * 0.24f, h * 0.75f)
            lineTo(center.x - w * 0.11f, h * 0.60f)
            lineTo(center.x - w * 0.19f, h * 0.60f)
            lineTo(center.x - w * 0.07f, h * 0.44f)
            lineTo(center.x - w * 0.13f, h * 0.44f)
            close()
        }
        drawPath(path = tree, color = pinePrimary)

        // Brillo lateral sutil sobre el pino
        val innerHighlight = Path().apply {
            moveTo(center.x, h * 0.28f)
            lineTo(center.x + w * 0.10f, h * 0.44f)
            lineTo(center.x, h * 0.44f)
            lineTo(center.x + w * 0.15f, h * 0.60f)
            lineTo(center.x, h * 0.60f)
            lineTo(center.x + w * 0.19f, h * 0.74f)
            lineTo(center.x, h * 0.74f)
            close()
        }
        drawPath(path = innerHighlight, color = pineHighlight.copy(alpha = 0.45f))

        // Esferas festivas minimalistas (rojo navideño + dorado)
        drawCircle(color = HolidayCrimson, radius = 3.8.dp.toPx(), center = Offset(center.x - w * 0.06f, h * 0.52f))
        drawCircle(color = HolidayGold, radius = 3.4.dp.toPx(), center = Offset(center.x + w * 0.07f, h * 0.56f))
        drawCircle(color = HolidayCrimson, radius = 4.0.dp.toPx(), center = Offset(center.x + w * 0.09f, h * 0.69f))
        drawCircle(color = HolidayGold, radius = 3.6.dp.toPx(), center = Offset(center.x - w * 0.10f, h * 0.67f))

        // Sendero limpio al pie del pino ("Con paso firme")
        drawLine(
            color = HolidayGold.copy(alpha = 0.85f),
            start = Offset(center.x - w * 0.12f, h * 0.80f),
            end = Offset(center.x + w * 0.12f, h * 0.80f),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Estrella dorada de 5 puntas en la cima
        drawFivePointStar(
            center = Offset(center.x, h * 0.21f),
            outerRadius = w * 0.068f,
            innerRadius = w * 0.030f,
            color = HolidayGold,
        )
    }
}

private fun DrawScope.drawFivePointStar(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    color: Color,
) {
    val path = Path()
    val startAngle = -PI / 2.0
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) outerRadius else innerRadius
        val angle = startAngle + i * (PI / 5.0)
        val x = center.x + (cos(angle) * radius).toFloat()
        val y = center.y + (sin(angle) * radius).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}

private data class SnowSeed(
    val x: Float,
    val y: Float,
    val radiusDp: Float,
    val speed: Float,
    val phase: Float,
)

private val snowSeeds = listOf(
    SnowSeed(0.24f, 0.18f, 2.2f, 0.42f, 0.3f),
    SnowSeed(0.76f, 0.22f, 2.5f, 0.36f, 1.4f),
    SnowSeed(0.32f, 0.45f, 1.9f, 0.48f, 2.1f),
    SnowSeed(0.68f, 0.48f, 2.1f, 0.40f, 3.0f),
    SnowSeed(0.20f, 0.62f, 2.4f, 0.34f, 4.2f),
    SnowSeed(0.80f, 0.60f, 2.0f, 0.45f, 5.1f),
    SnowSeed(0.42f, 0.20f, 1.8f, 0.50f, 0.9f),
    SnowSeed(0.58f, 0.26f, 2.3f, 0.38f, 2.7f),
)

private val EMBLEM_SIZE = 196.dp
private val COMPACT_EMBLEM_SIZE = 136.dp
private const val COMPACT_HEIGHT_DP = 480
private val HolidayGold = Color(0xFFE6B655)
private val HolidayCrimson = Color(0xFFD64545)

private const val FULL_SNOW_MILLIS = 1_900
private const val SHORT_SNOW_MILLIS = 1_400
private const val EMBLEM_REVEAL_MILLIS = 520
private const val CLOSING_OVERLAP_DELAY_MILLIS = 180L
private const val CLOSING_TWEEN_MILLIS = 420
private const val FULL_CLOSING_HOLD_MILLIS = 780L
private const val SHORT_CLOSING_HOLD_MILLIS = 520L
private const val EXIT_FADE_MILLIS = 220
private const val REDUCED_MOTION_HOLD_MILLIS = 450L
