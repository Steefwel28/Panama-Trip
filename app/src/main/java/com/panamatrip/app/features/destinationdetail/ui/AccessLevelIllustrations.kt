package com.panamatrip.app.features.destinationdetail.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.panamatrip.app.domain.model.VehicleType

/** Niveles ilustrados a plumilla en la guía de acceso vehicular. */
internal enum class AccessGuideLevel(val stringKeySuffix: String) {
    SEDAN("sedan"),
    SUV("suv"),
    FOUR_BY_FOUR("4x4"),
    CLOSED("closed"),
}

internal fun VehicleType.guideLevel(): AccessGuideLevel = when (this) {
    VehicleType.SEDAN -> AccessGuideLevel.SEDAN
    VehicleType.SUV -> AccessGuideLevel.SUV
    VehicleType.FOUR_BY_FOUR -> AccessGuideLevel.FOUR_BY_FOUR
}

/**
 * Ilustración vectorial minimalista a plumilla (trazo fino redondeado de
 * 1.75 dp) para cada nivel de acceso vehicular.
 */
@Composable
internal fun AccessLevelIllustration(
    level: AccessGuideLevel,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.error
    Canvas(modifier = modifier.size(ILLUSTRATION_SIZE)) {
        val stroke = Stroke(
            width = ILLUSTRATION_STROKE.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        when (level) {
            AccessGuideLevel.SEDAN -> drawSedan(ink, stroke)
            AccessGuideLevel.SUV -> drawSuv(ink, stroke)
            AccessGuideLevel.FOUR_BY_FOUR -> drawFourByFour(ink, stroke)
            AccessGuideLevel.CLOSED -> drawClosed(ink, accent, stroke)
        }
    }
}

/** Sedán: perfil bajo rodando sobre una línea recta continua. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSedan(
    ink: Color,
    stroke: Stroke,
) {
    val w = size.width
    val h = size.height

    // Asfalto parejo: una sola línea continua.
    drawLine(ink, Offset(w * 0.05f, h * 0.82f), Offset(w * 0.95f, h * 0.82f), stroke.width, StrokeCap.Round)

    // Carrocería de perfil bajo.
    val body = Path().apply {
        moveTo(w * 0.16f, h * 0.66f)
        lineTo(w * 0.28f, h * 0.62f)
        cubicTo(w * 0.38f, h * 0.5f, w * 0.58f, h * 0.5f, w * 0.7f, h * 0.62f)
        lineTo(w * 0.84f, h * 0.66f)
    }
    drawPath(body, ink, style = stroke)

    // Ventanilla.
    val window = Path().apply {
        moveTo(w * 0.34f, h * 0.61f)
        cubicTo(w * 0.4f, h * 0.55f, w * 0.52f, h * 0.55f, w * 0.58f, h * 0.61f)
    }
    drawPath(window, ink, style = stroke)

    // Ruedas.
    drawCircle(ink, radius = h * 0.07f, center = Offset(w * 0.32f, h * 0.7f), style = stroke)
    drawCircle(ink, radius = h * 0.07f, center = Offset(w * 0.7f, h * 0.7f), style = stroke)
}

/** SUV: carrocería despejada librando línea ondulada con piedras y baches. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSuv(
    ink: Color,
    stroke: Stroke,
) {
    val w = size.width
    val h = size.height

    // Camino ondulado con baches.
    val road = Path().apply {
        moveTo(w * 0.05f, h * 0.86f)
        cubicTo(w * 0.2f, h * 0.78f, w * 0.3f, h * 0.92f, w * 0.45f, h * 0.86f)
        cubicTo(w * 0.6f, h * 0.8f, w * 0.7f, h * 0.94f, w * 0.95f, h * 0.86f)
    }
    drawPath(road, ink, style = stroke)

    // Piedras sobre la vía.
    drawCircle(ink, radius = h * 0.025f, center = Offset(w * 0.42f, h * 0.92f), style = stroke)
    drawCircle(ink, radius = h * 0.035f, center = Offset(w * 0.58f, h * 0.9f), style = stroke)

    // Carrocería despejada (más alta que el sedán).
    val body = Path().apply {
        moveTo(w * 0.14f, h * 0.68f)
        lineTo(w * 0.26f, h * 0.6f)
        lineTo(w * 0.34f, h * 0.44f)
        lineTo(w * 0.6f, h * 0.44f)
        lineTo(w * 0.7f, h * 0.6f)
        lineTo(w * 0.86f, h * 0.68f)
    }
    drawPath(body, ink, style = stroke)

    // Ventanillas.
    drawLine(ink, Offset(w * 0.38f, h * 0.58f), Offset(w * 0.38f, h * 0.48f), stroke.width, StrokeCap.Round)
    drawLine(ink, Offset(w * 0.52f, h * 0.58f), Offset(w * 0.52f, h * 0.48f), stroke.width, StrokeCap.Round)

    // Ruedas grandes.
    drawCircle(ink, radius = h * 0.085f, center = Offset(w * 0.3f, h * 0.7f), style = stroke)
    drawCircle(ink, radius = h * 0.085f, center = Offset(w * 0.72f, h * 0.7f), style = stroke)
}

/** 4x4 obligatorio: silueta alta tipo pickup trepando pendiente quebrada y cruce de agua. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFourByFour(
    ink: Color,
    stroke: Stroke,
) {
    val w = size.width
    val h = size.height

    // Pendiente quebrada.
    val slope = Path().apply {
        moveTo(w * 0.05f, h * 0.9f)
        lineTo(w * 0.35f, h * 0.9f)
        lineTo(w * 0.55f, h * 0.72f)
        lineTo(w * 0.72f, h * 0.8f)
        lineTo(w * 0.95f, h * 0.6f)
    }
    drawPath(slope, ink, style = stroke)

    // Cruce de agua bajo la pendiente.
    drawLine(ink, Offset(w * 0.3f, h * 0.96f), Offset(w * 0.62f, h * 0.96f), stroke.width, StrokeCap.Round)
    drawLine(ink, Offset(w * 0.36f, h * 0.99f), Offset(w * 0.56f, h * 0.99f), stroke.width * 0.6f, StrokeCap.Round)

    // Silueta alta tipo pickup inclinada trepando.
    val body = Path().apply {
        moveTo(w * 0.18f, h * 0.7f)
        lineTo(w * 0.34f, h * 0.54f)
        lineTo(w * 0.46f, h * 0.52f)
        lineTo(w * 0.56f, h * 0.62f)
        lineTo(w * 0.78f, h * 0.58f)
        lineTo(w * 0.9f, h * 0.66f)
    }
    drawPath(body, ink, style = stroke)

    // Cabina.
    val cabin = Path().apply {
        moveTo(w * 0.36f, h * 0.53f)
        lineTo(w * 0.4f, h * 0.4f)
        lineTo(w * 0.5f, h * 0.4f)
        lineTo(w * 0.54f, h * 0.55f)
    }
    drawPath(cabin, ink, style = stroke)

    // Ruedas todoterreno.
    drawCircle(ink, radius = h * 0.09f, center = Offset(w * 0.32f, h * 0.64f), style = stroke)
    drawCircle(ink, radius = h * 0.09f, center = Offset(w * 0.76f, h * 0.58f), style = stroke)
}

/** Paso cerrado: valla de bloqueo frente a un derrumbe en acento rojo. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawClosed(
    ink: Color,
    accent: Color,
    stroke: Stroke,
) {
    val w = size.width
    val h = size.height

    // Vía cortada.
    drawLine(ink, Offset(w * 0.05f, h * 0.88f), Offset(w * 0.6f, h * 0.88f), stroke.width, StrokeCap.Round)

    // Derrumbe (piedras caídas) en acento rojo.
    drawCircle(accent, radius = h * 0.07f, center = Offset(w * 0.74f, h * 0.82f), style = stroke)
    drawCircle(accent, radius = h * 0.05f, center = Offset(w * 0.84f, h * 0.86f), style = stroke)
    drawCircle(accent, radius = h * 0.04f, center = Offset(w * 0.8f, h * 0.76f), style = stroke)
    drawCircle(accent, radius = h * 0.03f, center = Offset(w * 0.68f, h * 0.88f), style = stroke)

    // Postes de la valla.
    drawLine(ink, Offset(w * 0.36f, h * 0.88f), Offset(w * 0.36f, h * 0.58f), stroke.width, StrokeCap.Round)
    drawLine(ink, Offset(w * 0.6f, h * 0.88f), Offset(w * 0.6f, h * 0.62f), stroke.width, StrokeCap.Round)

    // Travesaño bloqueado (rayas tipo barrera).
    drawLine(accent, Offset(w * 0.36f, h * 0.62f), Offset(w * 0.6f, h * 0.66f), stroke.width, StrokeCap.Round)
    drawLine(accent, Offset(w * 0.44f, h * 0.63f), Offset(w * 0.44f, h * 0.7f), stroke.width * 0.7f, StrokeCap.Round)
    drawLine(accent, Offset(w * 0.52f, h * 0.64f), Offset(w * 0.52f, h * 0.71f), stroke.width * 0.7f, StrokeCap.Round)
}

private val ILLUSTRATION_SIZE = 84.dp
private val ILLUSTRATION_STROKE = 1.75.dp
