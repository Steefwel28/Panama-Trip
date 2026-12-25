package com.panamatrip.app.features.saved.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.FullscreenImageDialog
import com.panamatrip.app.core.designsystem.component.PrimaryActionButton
import com.panamatrip.app.core.designsystem.component.TonalImage
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.durationLabel
import com.panamatrip.app.core.designsystem.labels.elevationLabel
import com.panamatrip.app.core.designsystem.labels.speedLabel
import com.panamatrip.app.core.designsystem.labels.trackTimestampLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.LocalReducedMotion
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.domain.health.HealthConnectRepository
import com.panamatrip.app.domain.health.ManualCubittEntry
import com.panamatrip.app.domain.health.TelemetrySource
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.model.TrackPoint
import com.panamatrip.app.domain.track.CubittMetrics
import com.panamatrip.app.domain.track.CuratedTrailCatalog
import com.panamatrip.app.domain.track.TrailPoi
import com.panamatrip.app.domain.track.TrailPoiKind
import com.panamatrip.app.features.trackrecorder.ui.LiveTrackMapViewport
import com.panamatrip.app.features.trackrecorder.ui.rememberLiveTrackMapController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.NumberFormat

/**
 * Hoja de detalle de una pista grabada o curada: mapa vectorial real encuadrado
 * a la polilínea completa, métricas base, enriquecimiento deduplicado vía Health
 * Connect, respaldo manual/captura para Cubitt Aura Pro 2 y exportación GPX/GeoJSON.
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
    healthConnectRepository: HealthConnectRepository? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberPanamaHaptics()
    val scope = rememberCoroutineScope()
    val points by pointsFlow.collectAsStateWithLifecycle(initialValue = track.points)
    val path = points.map { it.point }

    val manualEntryFlow = remember(track.id, healthConnectRepository) {
        healthConnectRepository?.observeManualCubitt(track.id) ?: flowOf(null)
    }
    val manualEntry by manualEntryFlow.collectAsStateWithLifecycle(initialValue = null)

    var healthTelemetry by remember(track.id) { mutableStateOf<CubittMetrics?>(null) }
    var telemetrySource by remember(track.id) {
        mutableStateOf(
            if (cubittMetrics != null || CuratedTrailCatalog.cubittForTrackId(track.id) != null) {
                TelemetrySource.CUBITT_MANUAL
            } else {
                TelemetrySource.PHONE_SENSORS
            },
        )
    }
    var showManualDialog by rememberSaveable(track.id) { mutableStateOf(false) }
    var fullscreenCaptureUri by rememberSaveable(track.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(track.id, manualEntry, healthConnectRepository) {
        if (cubittMetrics != null || CuratedTrailCatalog.cubittForTrackId(track.id) != null) {
            telemetrySource = TelemetrySource.CUBITT_MANUAL
            return@LaunchedEffect
        }
        val repo = healthConnectRepository ?: return@LaunchedEffect
        val (metrics, source) = runCatching { repo.readTelemetryForTrack(track) }
            .getOrDefault(null to TelemetrySource.PHONE_SENSORS)
        healthTelemetry = metrics
        telemetrySource = source
    }

    val effectiveCubitt = cubittMetrics
        ?: CuratedTrailCatalog.cubittForTrackId(track.id)
        ?: healthTelemetry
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
    val isCuratedTrack = cubittMetrics != null || CuratedTrailCatalog.cubittForTrackId(track.id) != null
    val reducedMotion = LocalReducedMotion.current
    val mapController = rememberLiveTrackMapController()
    var viewerMode by rememberSaveable(track.id) { mutableStateOf(TrackViewerMode.BALANCED) }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
        ) {
            val maxSheetHeight = maxHeight
            val targetMapHeight = when (viewerMode) {
                TrackViewerMode.METRICS_EXPANDED -> 136.dp
                TrackViewerMode.BALANCED -> (maxSheetHeight * 0.34f).coerceIn(200.dp, 260.dp)
                TrackViewerMode.MAP_EXPANDED -> (maxSheetHeight * 0.64f).coerceIn(320.dp, 460.dp)
            }
            val animatedMapHeight by animateDpAsState(
                targetValue = targetMapHeight,
                animationSpec = PanamaMotion.spatial(reducedMotion),
                label = "trackDetailMapHeight",
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                // Cabecera compacta + único mapa colapsable hacia abajo.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                    ThemeAwareCard(
                        modifier = Modifier.fillMaxWidth(),
                        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(Dimens.cardCorner),
                    ) {
                        LiveTrackMapViewport(
                            path = path,
                            controller = mapController,
                            fitFullPath = true,
                            expandable = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(animatedMapHeight),
                        )
                    }
                }

                // Barra colapsable: arrastrar abajo expande mapa; arriba sube métricas y POIs.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Dimens.minimumTouchTarget)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    when {
                                        dragAccumulated > TRACK_DRAG_THRESHOLD_PX -> {
                                            haptics.segment()
                                            viewerMode = when (viewerMode) {
                                                TrackViewerMode.METRICS_EXPANDED -> TrackViewerMode.BALANCED
                                                TrackViewerMode.BALANCED,
                                                TrackViewerMode.MAP_EXPANDED,
                                                -> TrackViewerMode.MAP_EXPANDED
                                            }
                                        }
                                        dragAccumulated < -TRACK_DRAG_THRESHOLD_PX -> {
                                            haptics.segment()
                                            viewerMode = when (viewerMode) {
                                                TrackViewerMode.MAP_EXPANDED -> TrackViewerMode.BALANCED
                                                TrackViewerMode.BALANCED,
                                                TrackViewerMode.METRICS_EXPANDED,
                                                -> TrackViewerMode.METRICS_EXPANDED
                                            }
                                        }
                                    }
                                    dragAccumulated = 0f
                                },
                                onDragCancel = { dragAccumulated = 0f },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragAccumulated += dragAmount
                                },
                            )
                        }
                        .padding(horizontal = Dimens.cardPadding, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    TextButton(
                        onClick = {
                            haptics.segment()
                            viewerMode = when (viewerMode) {
                                TrackViewerMode.BALANCED -> TrackViewerMode.MAP_EXPANDED
                                TrackViewerMode.MAP_EXPANDED -> TrackViewerMode.METRICS_EXPANDED
                                TrackViewerMode.METRICS_EXPANDED -> TrackViewerMode.BALANCED
                            }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                    ) {
                        Text(
                            text = stringResource(
                                when (viewerMode) {
                                    TrackViewerMode.MAP_EXPANDED -> R.string.route_sheet_raise_metrics
                                    TrackViewerMode.METRICS_EXPANDED -> R.string.route_sheet_balanced
                                    TrackViewerMode.BALANCED -> R.string.route_sheet_expand_map
                                },
                            ),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = if (viewerMode == TrackViewerMode.MAP_EXPANDED) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Panel deslizable con etiquetas, métricas, Health Connect, Cubitt y POIs.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Dimens.cardPadding)
                        .padding(bottom = Dimens.sectionGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                        verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                    ) {
                        TonalTag(
                            text = track.activity.displayName(),
                            tone = Tone.Secondary,
                        )
                        TonalTag(
                            text = stringResource(
                                when (telemetrySource) {
                                    TelemetrySource.HEALTH_CONNECT_WATCH -> R.string.health_source_watch
                                    TelemetrySource.HEALTH_CONNECT_PHONE -> R.string.health_source_hc_phone
                                    TelemetrySource.PHONE_SENSORS -> R.string.health_source_phone
                                    TelemetrySource.CUBITT_MANUAL -> R.string.health_source_cubitt
                                },
                            ),
                            tone = if (telemetrySource == TelemetrySource.PHONE_SENSORS) Tone.Neutral else Tone.Primary,
                        )
                        effectiveTerrain.forEach { tag ->
                            TonalTag(
                                text = tag,
                                tone = Tone.Neutral,
                            )
                        }
                    }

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

            // ── Métricas opcionales Health Connect / Cubitt + altitud suavizada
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
                                Spacer(modifier = Modifier.weight(1f))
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

            // Captura adjunta de reloj cerrado (Cubitt Aura Pro 2), tocable para ampliar.
            val captureUri = manualEntry?.captureUri
            if (!captureUri.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    Text(
                        text = stringResource(R.string.cubitt_backup_capture_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    TonalImage(
                        imageUrl = captureUri,
                        contentDescription = stringResource(R.string.cubitt_backup_capture_label),
                        seed = "cubitt-${track.id}",
                        corner = Dimens.innerCorner,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(Dimens.innerCorner))
                            .clickable {
                                haptics.segment()
                                fullscreenCaptureUri = captureUri
                            },
                    )
                }
            }

            // Botón de respaldo manual / captura para pistas del usuario (Cubitt Aura Pro 2).
            if (!isCuratedTrack && healthConnectRepository != null) {
                OutlinedButton(
                    onClick = {
                        haptics.segment()
                        showManualDialog = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Rounded.Watch,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(stringResource(R.string.cubitt_backup_action))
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
    }

    if (showManualDialog && healthConnectRepository != null) {
        CubittManualBackupDialog(
            initial = manualEntry,
            onDismiss = { showManualDialog = false },
            onSave = { entry ->
                showManualDialog = false
                scope.launch {
                    healthConnectRepository.saveManualCubitt(track.id, entry)
                }
            },
        )
    }

    fullscreenCaptureUri?.let { uri ->
        FullscreenImageDialog(
            imagePath = uri,
            contentDescription = stringResource(R.string.cubitt_backup_capture_label),
            onDismiss = { fullscreenCaptureUri = null },
        )
    }
}

@Composable
private fun CubittManualBackupDialog(
    initial: ManualCubittEntry?,
    onDismiss: () -> Unit,
    onSave: (ManualCubittEntry) -> Unit,
) {
    var steps by rememberSaveable { mutableStateOf(initial?.steps?.toString().orEmpty()) }
    var calories by rememberSaveable { mutableStateOf(initial?.caloriesKcal?.toString().orEmpty()) }
    var avgHr by rememberSaveable { mutableStateOf(initial?.avgHeartRateBpm?.toString().orEmpty()) }
    var minHr by rememberSaveable { mutableStateOf(initial?.minHeartRateBpm?.toString().orEmpty()) }
    var maxHr by rememberSaveable { mutableStateOf(initial?.maxHeartRateBpm?.toString().orEmpty()) }
    var power by rememberSaveable { mutableStateOf(initial?.averagePowerWatts?.toString().orEmpty()) }
    var captureUri by rememberSaveable { mutableStateOf(initial?.captureUri) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) captureUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = { Text(stringResource(R.string.cubitt_backup_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Text(
                    text = stringResource(R.string.cubitt_backup_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    NumericBackupField(
                        value = steps,
                        onValueChange = { steps = it.filter(Char::isDigit) },
                        label = stringResource(R.string.cubitt_backup_steps_hint),
                        modifier = Modifier.weight(1f),
                    )
                    NumericBackupField(
                        value = calories,
                        onValueChange = { calories = it.filter(Char::isDigit) },
                        label = stringResource(R.string.cubitt_backup_calories_hint),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    NumericBackupField(
                        value = avgHr,
                        onValueChange = { avgHr = it.filter(Char::isDigit) },
                        label = stringResource(R.string.cubitt_backup_hr_avg_hint),
                        modifier = Modifier.weight(1f),
                    )
                    NumericBackupField(
                        value = power,
                        onValueChange = { power = it.filter(Char::isDigit) },
                        label = stringResource(R.string.cubitt_backup_power_hint),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    NumericBackupField(
                        value = minHr,
                        onValueChange = { minHr = it.filter(Char::isDigit) },
                        label = stringResource(R.string.cubitt_backup_hr_min_hint),
                        modifier = Modifier.weight(1f),
                    )
                    NumericBackupField(
                        value = maxHr,
                        onValueChange = { maxHr = it.filter(Char::isDigit) },
                        label = stringResource(R.string.cubitt_backup_hr_max_hint),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(
                            if (captureUri.isNullOrBlank()) {
                                R.string.cubitt_backup_attach_capture
                            } else {
                                R.string.cubitt_backup_change_capture
                            },
                        ),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ManualCubittEntry(
                            steps = steps.toIntOrNull()?.takeIf { it > 0 },
                            caloriesKcal = calories.toIntOrNull()?.takeIf { it > 0 },
                            avgHeartRateBpm = avgHr.toIntOrNull()?.takeIf { it > 0 },
                            minHeartRateBpm = minHr.toIntOrNull()?.takeIf { it > 0 },
                            maxHeartRateBpm = maxHr.toIntOrNull()?.takeIf { it > 0 },
                            averagePowerWatts = power.toIntOrNull()?.takeIf { it > 0 },
                            captureUri = captureUri,
                        ),
                    )
                },
            ) {
                Text(stringResource(R.string.cubitt_backup_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun NumericBackupField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

private enum class TrackViewerMode {
    METRICS_EXPANDED,
    BALANCED,
    MAP_EXPANDED,
}

private const val TRACK_DRAG_THRESHOLD_PX = 48f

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
