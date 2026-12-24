package com.panamatrip.app.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.ratingLabel
import com.panamatrip.app.core.designsystem.labels.reportsLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.LocalReducedMotion
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.domain.model.AccessStatus
import com.panamatrip.app.domain.model.VehicleAccessSummary
import com.panamatrip.app.domain.model.VehicleType
import kotlinx.coroutines.delay

@Composable
fun accessStatusColor(status: AccessStatus): Color = when (status) {
    AccessStatus.CLEAR -> MaterialTheme.colorScheme.primary
    AccessStatus.CAUTION -> MaterialTheme.colorScheme.tertiary
    AccessStatus.BLOCKED -> MaterialTheme.colorScheme.error
    AccessStatus.CLOSED -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Semáforo vehicular comunitario: un renglón por tipo de vehículo. */
@Composable
fun VehicleTrafficLightCard(
    summaries: Map<VehicleType, VehicleAccessSummary>,
    modifier: Modifier = Modifier,
) {
    ThemeAwareCard(
        modifier = modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            VehicleType.entries.forEach { vehicle ->
                val summary = summaries[vehicle]
                val status = summary?.status ?: AccessStatus.CAUTION
                val vehicleLabel = vehicle.displayName()
                val statusText = status.displayName()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                ) {
                    Text(
                        text = vehicleLabel,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier
                            .semantics {
                                contentDescription = "$vehicleLabel: $statusText"
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(accessStatusColor(status), CircleShape),
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = reportsLabel(summary?.reports ?: 0),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun RatingRow(
    rating: Double,
    reviews: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = PanamaIcons.Star,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Text(
            text = ratingLabel(rating, reviews),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Estrellas de una reseña (1 a 5). */
@Composable
fun StarRating(
    rating: Int,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(MAX_RATING) { index ->
            Icon(
                imageVector = PanamaIcons.Star,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = if (index < rating) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
            )
        }
    }
}

/**
 * Entrada táctil de estrellas (1 a 5) con pop elástico escalonado, estilo
 * «Pebble Rating»: cada estrella salta en cascada al fijar la calificación.
 */
@Composable
fun RatingInput(
    rating: Int?,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val reducedMotion = LocalReducedMotion.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(RATING_INPUT_GAP),
    ) {
        repeat(MAX_RATING) { index ->
            val starValue = index + 1
            val isSelected = rating != null && starValue <= rating
            val starDescription = stringResource(R.string.rating_star_action, starValue, MAX_RATING)
            val pop = remember { Animatable(initialValue = 1f) }
            LaunchedEffect(rating, reducedMotion) {
                if (isSelected && !reducedMotion) {
                    pop.snapTo(0.4f)
                    delay(index * RATING_STAGGER_MILLIS)
                    pop.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                } else {
                    pop.snapTo(1f)
                }
            }
            IconButton(
                onClick = { onRate(starValue) },
                enabled = enabled,
                modifier = Modifier
                    .size(Dimens.minimumTouchTarget)
                    .semantics {
                        contentDescription = starDescription
                        selected = isSelected
                    },
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = null,
                    tint = when {
                        !enabled && isSelected -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                        isSelected -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                    modifier = Modifier
                        .size(RATING_INPUT_STAR_SIZE)
                        .graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        },
                )
            }
        }
    }
}

private const val MAX_RATING = 5
private val RATING_INPUT_GAP = 4.dp
private val RATING_INPUT_STAR_SIZE = 28.dp
private const val RATING_STAGGER_MILLIS = 50L

@Composable
fun VehicleAccessDots(
    summaries: Map<VehicleType, VehicleAccessSummary>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VehicleType.entries.forEach { vehicle ->
            val status = summaries[vehicle]?.status ?: AccessStatus.CAUTION
            val label = "${vehicle.displayName()}: ${status.displayName()}"
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(accessStatusColor(status), CircleShape)
                    .semantics { contentDescription = label },
            )
        }
    }
}
