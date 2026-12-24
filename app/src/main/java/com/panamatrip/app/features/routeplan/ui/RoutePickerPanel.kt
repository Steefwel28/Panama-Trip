package com.panamatrip.app.features.routeplan.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.EmptyState
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.domain.logistics.RoutePick
import com.panamatrip.app.domain.logistics.RoutePicker
import kotlin.math.roundToInt

/**
 * Pantalla de selección de destino de «Mi Ruta» cuando no hay ruta activa:
 * buscador por nombre/provincia, radio ajustable 5–150 km y orden por
 * distancia real (Haversine) desde el punto guardado o el GPS. Cuando
 * llega el fix GPS la lista se re-ordena sola, sin bloquear la pantalla.
 */
@Composable
fun RouteDestinationPicker(
    state: RoutePlanUiState.PickDestination,
    onSelectOrigin: (OriginMode) -> Unit,
    onQueryChange: (String) -> Unit,
    onRadiusChange: (Int?) -> Unit,
    onSelectPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPanamaHaptics()

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = Dimens.cardPadding),
    ) {
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(text = stringResource(R.string.route_picker_search_hint))
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.route_picker_clear_search),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(Dimens.innerCorner),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(Dimens.itemGap))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = state.originMode == OriginMode.CURRENT_LOCATION,
                onClick = {
                    haptics.segment()
                    onSelectOrigin(OriginMode.CURRENT_LOCATION)
                },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                label = { Text(stringResource(R.string.route_origin_current)) },
            )
            SegmentedButton(
                selected = state.originMode == OriginMode.CUSTOM,
                onClick = {
                    haptics.segment()
                    onSelectOrigin(OriginMode.CUSTOM)
                },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                label = { Text(stringResource(R.string.route_origin_custom)) },
            )
        }
        if (state.isLocatingOrigin) {
            Text(
                text = stringResource(R.string.route_origin_locating),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Dimens.tightGap),
            )
        }

        Spacer(modifier = Modifier.height(Dimens.itemGap))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.route_picker_radius_label),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = state.radiusKm?.let { kilometers ->
                    stringResource(R.string.route_picker_radius_km, kilometers)
                } ?: stringResource(R.string.route_picker_radius_no_limit),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Slider(
                value = (state.radiusKm ?: RoutePicker.DEFAULT_RADIUS_KM).toFloat(),
                onValueChange = { value -> onRadiusChange(value.roundToInt()) },
                onValueChangeFinished = { haptics.confirm() },
                valueRange = RoutePicker.MIN_RADIUS_KM.toFloat()..RoutePicker.MAX_RADIUS_KM.toFloat(),
                // «Sin límite» congela el slider: solo el chip lo reactiva.
                enabled = state.radiusKm != null,
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = state.radiusKm == null,
                onClick = {
                    haptics.toggle(state.radiusKm != null)
                    onRadiusChange(
                        if (state.radiusKm == null) RoutePicker.DEFAULT_RADIUS_KM else null,
                    )
                },
                label = { Text(stringResource(R.string.route_picker_radius_no_limit)) },
            )
        }

        Spacer(modifier = Modifier.height(Dimens.tightGap))

        if (state.picks.isEmpty()) {
            val searching = state.query.isNotBlank()
            EmptyState(
                title = stringResource(R.string.route_picker_empty_title),
                body = stringResource(
                    if (searching) {
                        R.string.route_picker_empty_search_body
                    } else {
                        R.string.route_picker_empty_radius_body
                    },
                ),
                actionLabel = stringResource(
                    if (searching) {
                        R.string.route_picker_clear_search
                    } else {
                        R.string.route_picker_empty_action
                    },
                ),
                onAction = {
                    if (searching) {
                        onQueryChange("")
                    } else {
                        onRadiusChange(RoutePicker.MAX_RADIUS_KM)
                    }
                },
                icon = PanamaIcons.Route,
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            items(items = state.picks, key = { it.destination.id }) { pick ->
                RoutePickCard(
                    pick = pick,
                    onClick = {
                        haptics.confirm()
                        onSelectPick(pick.destination.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun RoutePickCard(
    pick: RoutePick,
    onClick: () -> Unit,
) {
    val destination = pick.destination
    ThemeAwareCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = destination.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = distanceLabel(pick.distanceMeters),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Text(
                    text = destination.province,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // La búsqueda gana al radio: la coincidencia se muestra, marcada.
                if (!pick.withinRadius) {
                    TonalTag(
                        text = stringResource(R.string.route_picker_out_of_radius),
                        tone = Tone.Secondary,
                    )
                }
            }
        }
    }
}
