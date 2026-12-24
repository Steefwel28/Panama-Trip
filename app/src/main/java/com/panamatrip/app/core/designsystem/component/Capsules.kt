package com.panamatrip.app.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.semanticTone
import com.panamatrip.app.core.designsystem.theme.BrandPalette
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.LocalThemeStyleTokens
import com.panamatrip.app.core.designsystem.theme.themeAwareChrome
import com.panamatrip.app.domain.model.TerrainStatus
import com.panamatrip.app.core.designsystem.theme.MetricType

data class MetricItem(
    val label: String,
    val value: String,
    /** Las métricas numéricas usan cifras tabulares para no bailar al actualizarse. */
    val numeric: Boolean = false,
)

/**
 * Cápsula translúcida estilo Strava: se apoya sobre la foto y separa los
 * datos verificados de la publicación.
 */
@Composable
fun MetricCapsule(
    items: List<MetricItem>,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalThemeStyleTokens.current
    val shape = RoundedCornerShape(Dimens.innerCorner)
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    Surface(
        modifier = if (tokens.activeStyle != null) {
            modifier.themeAwareChrome(shape = shape, baseColor = baseColor, elevation = tokens.chipElevation)
        } else {
            modifier
        },
        color = if (tokens.activeStyle != null) Color.Transparent else baseColor,
        shape = shape,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        FlowRow(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEachIndexed { index, item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (index != 0) {
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                    }
                    MetricCell(item)
                }
            }
        }
    }
}

@Composable
private fun MetricCell(item: MetricItem) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.value,
            style = if (item.numeric) {
                MetricType.Small
            } else {
                MaterialTheme.typography.labelMedium
            },
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Etiqueta compacta con tono tonal de marca y acabado consciente del tema global. */
@Composable
fun TonalTag(
    text: String,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Primary,
    style: TextStyle = MaterialTheme.typography.labelSmall,
) {
    val tokens = LocalThemeStyleTokens.current
    val shape = RoundedCornerShape(50)
    val baseColor = tone.containerColor()
    Surface(
        modifier = if (tokens.activeStyle != null) {
            modifier.themeAwareChrome(shape = shape, baseColor = baseColor, elevation = tokens.chipElevation)
        } else {
            modifier
        },
        color = if (tokens.activeStyle != null) Color.Transparent else baseColor,
        contentColor = tone.contentColor(),
        shape = shape,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Chip rápido opcional de estado de vía: verde favorable, rojo adverso y desmarcable al tocar. */
@Composable
fun TerrainStatusChip(
    status: TerrainStatus,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        label = { Text(status.displayName()) },
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.comments_chip_clear),
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = status.semanticTone().containerColor(),
            selectedLabelColor = status.semanticTone().contentColor(),
            selectedTrailingIconColor = status.semanticTone().contentColor(),
        ),
    )
}

/** Etiqueta translúcida para usar sobre fotografía. */
@Composable
fun OverlayTag(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

enum class Tone {
    Primary,
    Secondary,
    Tertiary,
    Neutral,
    /** Condiciones favorables: verde. */
    Success,
    /** Condiciones adversas o de riesgo: rojo. */
    Danger,
}

@Composable
fun Tone.containerColor(): Color = when (this) {
    Tone.Primary -> MaterialTheme.colorScheme.primaryContainer
    Tone.Secondary -> MaterialTheme.colorScheme.secondaryContainer
    Tone.Tertiary -> MaterialTheme.colorScheme.tertiaryContainer
    Tone.Neutral -> MaterialTheme.colorScheme.surfaceContainerHigh
    Tone.Success -> if (isAppDark()) {
        Color(BrandPalette.SuccessContainerDark)
    } else {
        Color(BrandPalette.SuccessContainerLight)
    }
    Tone.Danger -> if (isAppDark()) {
        Color(BrandPalette.DangerContainerDark)
    } else {
        Color(BrandPalette.DangerContainerLight)
    }
}

@Composable
fun Tone.contentColor(): Color = when (this) {
    Tone.Primary -> MaterialTheme.colorScheme.onPrimaryContainer
    Tone.Secondary -> MaterialTheme.colorScheme.onSecondaryContainer
    Tone.Tertiary -> MaterialTheme.colorScheme.onTertiaryContainer
    Tone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
    Tone.Success -> if (isAppDark()) {
        Color(BrandPalette.OnSuccessContainerDark)
    } else {
        Color(BrandPalette.OnSuccessContainerLight)
    }
    Tone.Danger -> if (isAppDark()) {
        Color(BrandPalette.OnDangerContainerDark)
    } else {
        Color(BrandPalette.OnDangerContainerLight)
    }
}

@Composable
private fun isAppDark(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f
