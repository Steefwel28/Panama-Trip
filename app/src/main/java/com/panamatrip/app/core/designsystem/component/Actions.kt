package com.panamatrip.app.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.LocalThemeStyleTokens
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.core.designsystem.theme.themeAwareChrome
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Acción principal de pantalla: consciente del estilo global (OLED / Neo / Skeuo). */
@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    val tokens = LocalThemeStyleTokens.current
    val shape = RoundedCornerShape(Dimens.innerCorner)
    val effectiveEnabled = enabled && !loading
    val baseColor = if (effectiveEnabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    }
    val styledModifier = if (effectiveEnabled && tokens.activeStyle != null) {
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.buttonHeight)
            .themeAwareChrome(shape = shape, baseColor = baseColor, elevation = tokens.buttonElevation)
    } else {
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.buttonHeight)
    }
    Button(
        onClick = onClick,
        modifier = styledModifier,
        enabled = effectiveEnabled,
        shape = shape,
        colors = if (effectiveEnabled && tokens.activeStyle != null) {
            ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            ButtonDefaults.buttonColors()
        },
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(Dimens.iconSize))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Acción secundaria, consciente del estilo global (OLED / Neo / Skeuo). */
@Composable
fun SecondaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val tokens = LocalThemeStyleTokens.current
    val shape = RoundedCornerShape(Dimens.innerCorner)
    val baseColor = MaterialTheme.colorScheme.secondaryContainer
    val styledModifier = if (enabled && tokens.activeStyle != null) {
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.buttonHeight)
            .themeAwareChrome(shape = shape, baseColor = baseColor, elevation = tokens.chipElevation)
    } else {
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.buttonHeight)
    }
    FilledTonalButton(
        onClick = onClick,
        modifier = styledModifier,
        enabled = enabled,
        shape = shape,
        colors = if (enabled && tokens.activeStyle != null) {
            ButtonDefaults.filledTonalButtonColors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        } else {
            ButtonDefaults.filledTonalButtonColors()
        },
        elevation = ButtonDefaults.filledTonalButtonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(Dimens.iconSize))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Acción social compacta (corazón, comentario, guardado). */
@Composable
fun SocialAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    selected: Boolean = false,
    /** `false` en modo invitado: el like se ve pero no responde. */
    enabled: Boolean = true,
    selectedTint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.tertiary,
) {
    val tint by animateColorAsState(
        targetValue = if (selected && enabled) {
            selectedTint
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = PanamaMotion.spatial(),
        label = "socialActionTint",
    )
    // Resorte calmado: la reacción se siente natural y pausada, sin saltos.
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.9f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "socialActionScale",
    )
    // Like Burst: al marcar, un halo breve y discreto; un solo pop suave.
    var hasBurst by remember { mutableStateOf(false) }
    val burst = remember { Animatable(initialValue = BURST_DONE) }
    LaunchedEffect(selected) {
        if (selected && hasBurst) {
            burst.snapTo(0f)
            burst.animateTo(
                targetValue = BURST_DONE,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
        hasBurst = true
    }
    val pop = if (burst.value < BURST_DONE) {
        1f + (sin(PI * burst.value) * BURST_POP).toFloat()
    } else {
        1f
    }

    Row(
        modifier = modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.drawBehind {
                if (burst.value < BURST_DONE) {
                    val progress = burst.value
                    val radius = size.minDimension / 2f * (1f + progress * BURST_SPREAD)
                    val alpha = (1f - progress).coerceIn(0f, 1f)
                    val dot = with(density) { BURST_DOT_RADIUS_DP.dp.toPx() } * (1f - progress / 2f)
                    repeat(BURST_DOTS) { index ->
                        val angle = (2.0 * PI / BURST_DOTS) * index
                        drawCircle(
                            color = tint,
                            radius = dot,
                            alpha = alpha,
                            center = center + Offset(
                                x = (cos(angle) * radius).toFloat(),
                                y = (sin(angle) * radius).toFloat(),
                            ),
                        )
                    }
                }
            },
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = scale * pop
                        scaleY = scale * pop
                    },
                tint = tint,
            )
        }
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val BURST_DONE = 1f
private const val BURST_DOTS = 6
private const val BURST_POP = 0.18f
private const val BURST_SPREAD = 0.9f
private const val BURST_DOT_RADIUS_DP = 2.5f
