package com.panamatrip.app.features.saved.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.PrimaryActionButton
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.durationLabel
import com.panamatrip.app.core.designsystem.labels.elevationLabel
import com.panamatrip.app.core.designsystem.labels.speedLabel
import com.panamatrip.app.core.designsystem.labels.trackTimestampLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.model.TrackPoint
import com.panamatrip.app.domain.track.CubittMetrics
import com.panamatrip.app.domain.track.CuratedTrailCatalog
import com.panamatrip.app.domain.track.TrailPoi
import com.panamatrip.app.domain.track.TrailPoiKind
import com.panamatrip.app.features.trackrecorder.ui.LiveTrackMap
import kotlinx.coroutines.flow.Flow
import java.text.NumberFormat

/**
 * Hoja de detalle de una pista grabada o curada: mapa vectorial real encuadrado
 * a la polilínea completa, métricas base, bloque opcional de telemetría Cubitt
 * con suavizado de altitud y exportación GPX / GeoJSON.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TrackDetailSheet(
    track: RecordedTrack,
    pointsFlow: Flow<List<TrackPoint>>,
    onExport: ((String) -> Unit)? = null,
    cubittMetrics: CubittMetrics? = null,
    pois: List<TrailPoi> = emptyList(),
    terrainTags: List<String> = emptyList(),
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val points by pointsFlow.collectAsStateWithLifecycle(initialValue = track.points)
    val path = points.map { it.point }
    val effectiveCubitt = cubittMetrics ?: CuratedTrailCatalog.cubittForTrackId(track.id)
    val effectivePois = remember(pois, track.destinationId) {
        if (pois.isNotEmpty()) pois else track.destinationId?.let(CuratedTrailCatalog::poisFor).orEmpty()
    }
    val effectiveTerrain = remember(terrainTags, track.destinationId) {
        if (terrainTags.isNotEmpty()) {
            terrainTags
        } else {
            track.destinationId?.let(CuratedTrailCatalog::terrainTagsFor).orEmpty()
        }
    }
    val resolvedMetrics = remember(track, points, effectiveCubitt) {
        CubittMetrics.resolve(track = track, points = points, override = effectiveCubitt)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = track.destinationName
                        ?: stringResource(R.string.recorder_no_destination),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = trackTimestampLabel(track.startedAtEpochMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                TonalTag(
                    text = track.activity.displayName(),
                    tone = Tone.Secondary,
                )
                effectiveTerrain.forEach { tag ->
                    TonalTag(
                        text = tag,
                        tone = Tone.Neutral,
                    )
                }
            }

            LiveTrackMap(
                path = path,
                fitFullPath = true,
            )

            // ── Métricas principales (Inter tnum) ───────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                TrackMetricTile(
                    label = stringResource(R.string.recorder_stat_distance),
                    value = distanceLabel(resolvedMetrics.distanceMeters),
                    modifier = Modifier.weight(1f),
                )
                TrackMetricTile(
                    label = stringResource(R.string.recorder_stat_time),
                    value = durationLabel(resolvedMetrics.durationMillis),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                TrackMetricTile(
                    label = stringResource(R.string.recorder_stat_elevation),
                    value = elevationLabel(resolvedMetrics.elevationGainMeters),
                    modifier = Modifier.weight(1f),
                )
                TrackMetricTile(
                    label = if (resolvedMetrics.averagePaceSecPerKm != null) {
                        stringResource(R.string.cubitt_stat_pace)
                    } else {
                        stringResource(R.string.recorder_stat_speed)
                    },
                    value = resolvedMetrics.averagePaceSecPerKm?.let { pace ->
                        stringResource(R.string.cubitt_pace_value, CubittMetrics.formatPace(pace))
                    } ?: speedLabel(track.averageSpeedKmh),
                    modifier = Modifier.weight(1f),
                )
            }

            // ── Métricas opcionales Cubitt + altitud máxima suavizada ───────
            val extraTiles = buildList {
                resolvedMetrics.maxElevationMeters?.let { maxEle ->
                    add(
                        stringResource(R.string.cubitt_stat_max_elevation) to
                            stringResource(R.string.cubitt_elevation_max_value, maxEle),
                    )
                }
                resolvedMetrics.averageHeartRateBpm?.let { hr ->
                    add(
                        stringResource(R.string.cubitt_stat_hr_avg) to
                            stringResource(R.string.cubitt_hr_value, hr),
                    )
                }
                if (resolvedMetrics.minHeartRateBpm != null && resolvedMetrics.maxHeartRateBpm != null) {
                    add(
                        stringResource(R.string.cubitt_stat_hr_range) to
                            stringResource(
                                R.string.cubitt_hr_range_value,
                                resolvedMetrics.minHeartRateBpm,
                                resolvedMetrics.maxHeartRateBpm,
                            ),
                    )
                }
                resolvedMetrics.steps?.takeIf { it > 0 }?.let { steps ->
                    add(
                        stringResource(R.string.cubitt_stat_steps) to
                            NumberFormat.getIntegerInstance().format(steps),
                    )
                }
                resolvedMetrics.caloriesKcal?.let { kcal ->
                    add(
                        stringResource(R.string.cubitt_stat_calories) to
                            stringResource(R.string.cubitt_calories_value, kcal),
                    )
                }
                resolvedMetrics.averagePowerWatts?.let { watts ->
                    add(
                        stringResource(R.string.cubitt_stat_power) to
                            stringResource(R.string.cubitt_power_value, watts),
                    )
                }
            }

            if (extraTiles.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    if (resolvedMetrics.hasWatchTelemetry) {
                        Text(
                            text = stringResource(R.string.cubitt_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    extraTiles.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                        ) {
                            pair.forEach { (label, value) ->
                                TrackMetricTile(
                                    label = label,
                                    value = value,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    if (resolvedMetrics.elevationSmoothed) {
                        Text(
                            text = stringResource(R.string.cubitt_elevation_smoothed_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (effectivePois.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    Text(
                        text = stringResource(R.string.track_pois_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    effectivePois.forEach { poi ->
                        val poiTitle = when (poi.kind) {
                            TrailPoiKind.PARKING -> stringResource(R.string.map_poi_parking)
                            TrailPoiKind.SHELTER -> stringResource(R.string.map_poi_shelter)
                            TrailPoiKind.POOL -> stringResource(R.string.map_poi_pool)
                        }
                        ThemeAwareCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(Dimens.innerCorner),
                            baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Dimens.itemGap, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = poiTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = poi.point.formatted,
                                        style = MetricType.Small,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (poi.elevationMeters > 0) {
                                    TonalTag(
                                        text = stringResource(R.string.cubitt_elevation_max_value, poi.elevationMeters),
                                        tone = Tone.Secondary,
                                        style = MetricType.Small,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (onExport != null) {
                PrimaryActionButton(
                    text = stringResource(R.string.track_export_title),
                    onClick = { onExport(track.id) },
                    icon = Icons.Rounded.Share,
                )
            }
        }
    }
}

@Composable
private fun TrackMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    ThemeAwareCard(
        modifier = modifier,
        baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.itemGap),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MetricType.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
