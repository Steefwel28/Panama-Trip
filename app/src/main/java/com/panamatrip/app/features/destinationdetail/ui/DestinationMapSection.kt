package com.panamatrip.app.features.destinationdetail.ui

import android.view.ViewTreeObserver
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.core.ui.BindMapViewLifecycle
import com.panamatrip.app.core.ui.ESRI_RELIEF_STYLE_JSON
import com.panamatrip.app.core.ui.ESRI_SATELLITE_STYLE_JSON
import com.panamatrip.app.core.ui.OPENFREEMAP_LIBERTY_STYLE_URL
import com.panamatrip.app.core.ui.createTextureMapView
import com.panamatrip.app.core.ui.isMapNetworkAvailable
import com.panamatrip.app.core.ui.mapLibreStyleBuilder
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.repository.ReferenceRoute
import com.panamatrip.app.domain.repository.ReferenceRouteStatus
import com.panamatrip.app.domain.track.CuratedGpxTrack
import com.panamatrip.app.domain.track.TrailDirection
import com.panamatrip.app.domain.track.TrailPoi
import com.panamatrip.app.domain.track.TrailPoiKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Capa base del mapa de destino: Calle, Satélite o Relieve. */
enum class DestinationMapLayer(val styleJson: String, val labelRes: Int) {
    STREET(OPENFREEMAP_LIBERTY_STYLE_URL, R.string.recorder_layer_street),
    SATELLITE(ESRI_SATELLITE_STYLE_JSON, R.string.recorder_layer_satellite),
    RELIEF(ESRI_RELIEF_STYLE_JSON, R.string.map_layer_relief);

    fun next(): DestinationMapLayer = entries[(ordinal + 1) % entries.size]
}

/** Estado compartido entre la vista compacta y la expandida (mismo `MapView`). */
class DestinationMapController {
    var layer by mutableStateOf(DestinationMapLayer.STREET)
    var is3dEnabled by mutableStateOf(false)
    var recenterTrigger by mutableIntStateOf(0)
    var retryAttempt by mutableIntStateOf(0)
    var isExpanded by mutableStateOf(false)

    fun cycleLayer() {
        layer = layer.next()
    }

    fun toggle3d() {
        is3dEnabled = !is3dEnabled
    }

    fun recenter() {
        recenterTrigger += 1
    }

    fun retry() {
        retryAttempt += 1
    }
}

@Composable
fun rememberDestinationMapController(): DestinationMapController = remember {
    DestinationMapController()
}

/**
 * Viewport reutilizable del mapa de destino. Se envuelve en `movableContentOf`
 * desde `DestinationDetailScreen` para alternar entre tarjeta compacta y
 * pantalla completa **sin reiniciar MapLibre ni perder el trazo ni la cámara**.
 */
@Composable
fun DestinationMapViewport(
    controller: DestinationMapController,
    destination: Destination,
    referenceRoutes: List<ReferenceRoute>,
    curatedTracks: List<CuratedGpxTrack>,
    pois: List<TrailPoi>,
    drawState: ReferenceDrawState,
    onDrawToggle: () -> Unit,
    onMapTap: (Double, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberPanamaHaptics()
    var engine by remember { mutableStateOf(DestinationMapEngine.CHECKING) }
    var composeRealMap by remember { mutableStateOf(false) }
    var styleAttempt by remember { mutableStateOf<CompletableDeferred<DestinationMapHandle>?>(null) }

    val parkingColor = MaterialTheme.colorScheme.primary
    val shelterColor = MaterialTheme.colorScheme.secondary
    val attractionColor = MaterialTheme.colorScheme.tertiary
    val outboundColor = MaterialTheme.colorScheme.primary
    val returnColor = MaterialTheme.colorScheme.tertiary

    LaunchedEffect(controller.layer, controller.retryAttempt) {
        engine = DestinationMapEngine.CHECKING
        if (!isMapNetworkAvailable(context)) {
            engine = DestinationMapEngine.OFFLINE
            return@LaunchedEffect
        }
        composeRealMap = true
        val attempt = CompletableDeferred<DestinationMapHandle>()
        styleAttempt = attempt
        val loaded = withTimeoutOrNull(LOAD_TIMEOUT_MILLIS) { attempt.await() }
        engine = if (loaded == null) DestinationMapEngine.OFFLINE else DestinationMapEngine.READY
    }

    val expanded = controller.isExpanded
    val shape = if (expanded) RoundedCornerShape(0.dp) else RoundedCornerShape(Dimens.cardCorner)

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        if (composeRealMap) {
            RealDestinationDetailMap(
                layer = controller.layer,
                is3dEnabled = controller.is3dEnabled,
                recenterTrigger = controller.recenterTrigger,
                destination = destination,
                referenceRoutes = referenceRoutes,
                curatedTracks = curatedTracks,
                pois = pois,
                drawState = drawState,
                parkingColor = parkingColor,
                shelterColor = shelterColor,
                attractionColor = attractionColor,
                outboundColor = outboundColor,
                returnColor = returnColor,
                visible = engine == DestinationMapEngine.READY,
                onMapTap = { latitude, longitude ->
                    haptics.segment()
                    onMapTap(latitude, longitude)
                },
                onStyleReady = { loaded ->
                    if (loaded.layer == controller.layer) {
                        styleAttempt?.complete(loaded)
                        engine = DestinationMapEngine.READY
                    }
                },
            )
        }
        if (engine != DestinationMapEngine.READY) {
            DestinationMapFallback(
                destination = destination,
                loading = engine == DestinationMapEngine.CHECKING,
                onRetry = { controller.retry() },
            )
        }

        val insetTopModifier = if (expanded) {
            Modifier.windowInsetsPadding(WindowInsets.statusBars)
        } else {
            Modifier
        }
        val insetBottomModifier = if (expanded) {
            Modifier.navigationBarsPadding()
        } else {
            Modifier
        }

        if (engine == DestinationMapEngine.READY) {
            val drawing = drawState as? ReferenceDrawState.Drawing

            // Top-Start: distancia del recorrido o estimado de dibujo
            MapStatusChip(
                text = if (drawing != null) {
                    stringResource(
                        R.string.reference_route_distance_est,
                        distanceLabel(drawing.distanceMeters),
                    )
                } else {
                    stringResource(
                        R.string.map_chip_walk_distance,
                        distanceLabel(destination.walkDistanceMeters),
                    )
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .then(insetTopModifier)
                    .padding(Dimens.tightGap),
            )

            // Top-End: Capa (Calle/Satélite/Relieve) + Expandir/Contraer
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(insetTopModifier)
                    .padding(Dimens.tightGap),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MapStatusChip(
                    text = stringResource(controller.layer.labelRes),
                    icon = Icons.Rounded.Layers,
                    onClick = {
                        haptics.toggle(true)
                        controller.cycleLayer()
                    },
                )
                MapIconChip(
                    icon = if (expanded) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                    contentDescription = stringResource(
                        if (expanded) R.string.map_collapse else R.string.map_expand,
                    ),
                    onClick = {
                        haptics.segment()
                        controller.isExpanded = !expanded
                    },
                )
            }

            // Bottom-Start: 3D toggle + Recentrar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .then(insetBottomModifier)
                    .padding(Dimens.tightGap),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MapStatusChip(
                    text = stringResource(
                        if (controller.is3dEnabled) R.string.map_toggle_3d else R.string.map_toggle_2d,
                    ),
                    icon = Icons.Rounded.ViewInAr,
                    active = controller.is3dEnabled,
                    onClick = {
                        haptics.toggle(!controller.is3dEnabled)
                        controller.toggle3d()
                    },
                )
                MapIconChip(
                    icon = Icons.Rounded.MyLocation,
                    contentDescription = stringResource(R.string.map_recenter),
                    onClick = {
                        haptics.segment()
                        controller.recenter()
                    },
                )
            }

            // Bottom-End: Dibujar ruta de referencia (si no está dibujando)
            if (drawing == null) {
                MapStatusChip(
                    text = stringResource(R.string.reference_route_draw),
                    icon = Icons.Rounded.Edit,
                    onClick = {
                        haptics.toggle(true)
                        onDrawToggle()
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .then(insetBottomModifier)
                        .padding(Dimens.tightGap),
                )
            }
        }
    }
}

/**
 * Sección completa del mapa en la ficha: contenedor compacto (o espacio reservado
 * cuando está expandido), leyendas de trazos Ida/Regreso y POIs, más controles
 * del modo de dibujo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DestinationMapSection(
    destination: Destination,
    referenceRoutes: List<ReferenceRoute>,
    curatedTracks: List<CuratedGpxTrack>,
    pois: List<TrailPoi>,
    drawState: ReferenceDrawState,
    isExpanded: Boolean,
    mapViewportSlot: @Composable (Modifier) -> Unit,
    onUndoDrawPoint: () -> Unit,
    onSaveDrawRoute: (List<LatLng>) -> Unit,
    onCancelDrawing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPanamaHaptics()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        if (!isExpanded) {
            mapViewportSlot(
                Modifier
                    .fillMaxWidth()
                    .height(MAP_HEIGHT),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MAP_HEIGHT),
            )
        }

        // Leyenda de trazos reales Ida / Regreso y POIs del destino
        if (curatedTracks.isNotEmpty() || pois.isNotEmpty() || referenceRoutes.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                curatedTracks.forEach { track ->
                    val label = when (track.direction) {
                        TrailDirection.OUTBOUND -> stringResource(
                            R.string.map_track_outbound,
                            distanceLabel(track.distanceMeters),
                        )
                        TrailDirection.RETURN -> stringResource(
                            R.string.map_track_return,
                            distanceLabel(track.distanceMeters),
                        )
                    }
                    TonalTag(
                        text = label,
                        tone = if (track.direction == TrailDirection.OUTBOUND) Tone.Primary else Tone.Tertiary,
                        style = MetricType.Small,
                    )
                }
                pois.forEach { poi ->
                    val label = when (poi.kind) {
                        TrailPoiKind.PARKING -> stringResource(R.string.map_poi_parking)
                        TrailPoiKind.SHELTER -> stringResource(R.string.map_poi_shelter)
                        TrailPoiKind.POOL -> stringResource(R.string.map_poi_pool)
                    }
                    TonalTag(
                        text = label,
                        tone = Tone.Secondary,
                    )
                }
                if (referenceRoutes.any { it.status == ReferenceRouteStatus.REFERENCE }) {
                    TonalTag(
                        text = stringResource(R.string.route_status_reference),
                        tone = Tone.Tertiary,
                        style = MetricType.Small,
                    )
                }
                if (referenceRoutes.any { it.status == ReferenceRouteStatus.GPS_VERIFIED }) {
                    TonalTag(
                        text = stringResource(R.string.route_status_gps_verified),
                        tone = Tone.Primary,
                        style = MetricType.Small,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = drawState is ReferenceDrawState.Drawing,
            enter = expandVertically(PanamaMotion.spatial()) + fadeIn(PanamaMotion.spatial()),
            exit = shrinkVertically(PanamaMotion.spatial()) + fadeOut(PanamaMotion.spatial()),
        ) {
            val drawing = drawState as? ReferenceDrawState.Drawing
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Text(
                    text = stringResource(R.string.map_draw_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    FilledTonalButton(
                        onClick = {
                            haptics.toggle(false)
                            onUndoDrawPoint()
                        },
                        enabled = drawing != null && drawing.points.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.innerCorner),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.reference_route_clear_last),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                    Button(
                        onClick = {
                            val points = drawing?.points ?: return@Button
                            haptics.confirm()
                            onSaveDrawRoute(points.map { point -> LatLng(point.latitude, point.longitude) })
                        },
                        enabled = drawing != null && drawing.points.size >= MINIMUM_DRAW_POINTS,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.innerCorner),
                    ) {
                        Text(
                            text = stringResource(R.string.reference_route_save),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
                TextButton(
                    onClick = {
                        haptics.toggle(false)
                        onCancelDrawing()
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    }
}

@Composable
private fun MapStatusChip(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    active: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val bgColor = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val fgColor = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
            shape = RoundedCornerShape(CHIP_CORNER),
            color = bgColor,
            contentColor = fgColor,
            tonalElevation = 0.dp,
        ) {
            ChipRow(text = text, icon = icon, contentColor = fgColor)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(CHIP_CORNER),
            color = bgColor,
            contentColor = fgColor,
            tonalElevation = 0.dp,
        ) {
            ChipRow(text = text, icon = icon, contentColor = fgColor)
        }
    }
}

@Composable
private fun MapIconChip(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(Dimens.minimumTouchTarget),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ChipRow(
    text: String,
    icon: ImageVector?,
    contentColor: Color,
) {
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = contentColor,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun DestinationMapFallback(
    destination: Destination,
    loading: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val parkingColor = MaterialTheme.colorScheme.primary
    val attractionColor = MaterialTheme.colorScheme.tertiary
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        if (loading) {
            Box(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = stringResource(R.string.map_loading),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(Dimens.cardPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.map_fallback_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.map_fallback_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Canvas(modifier = Modifier.fillMaxWidth().height(SCHEMATIC_LINE_HEIGHT)) {
                    val start = Offset(12f, size.height - 12f)
                    val end = Offset(size.width - 12f, 12f)
                    val path = Path().apply {
                        moveTo(start.x, start.y)
                        lineTo(end.x, end.y)
                    }
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(
                            width = 4f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f)),
                        ),
                    )
                    drawCircle(color = parkingColor, radius = 10f, center = start)
                    drawCircle(color = attractionColor, radius = 10f, center = end)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_parking_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = destination.parking.formatted,
                            style = MetricType.Small,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_attraction_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = destination.attraction.formatted,
                            style = MetricType.Small,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(Dimens.innerCorner),
                ) {
                    Text(stringResource(R.string.map_retry))
                }
            }
        }
    }
}

private enum class DestinationMapEngine { CHECKING, READY, OFFLINE }

private data class DestinationMapHandle(
    val layer: DestinationMapLayer,
    val map: MapLibreMap,
    val markerSource: GeoJsonSource,
    val curatedSource: GeoJsonSource,
    val routesSource: GeoJsonSource,
    val drawSource: GeoJsonSource,
)

@Composable
private fun RealDestinationDetailMap(
    layer: DestinationMapLayer,
    is3dEnabled: Boolean,
    recenterTrigger: Int,
    destination: Destination,
    referenceRoutes: List<ReferenceRoute>,
    curatedTracks: List<CuratedGpxTrack>,
    pois: List<TrailPoi>,
    drawState: ReferenceDrawState,
    parkingColor: Color,
    shelterColor: Color,
    attractionColor: Color,
    outboundColor: Color,
    returnColor: Color,
    visible: Boolean,
    onMapTap: (Double, Double) -> Unit,
    onStyleReady: (DestinationMapHandle) -> Unit,
) {
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var handle by remember { mutableStateOf<DestinationMapHandle?>(null) }
    var hasCentered by remember { mutableStateOf(false) }
    var pendingBounds by remember { mutableStateOf<LatLngBounds?>(null) }
    val drawingActive by rememberUpdatedState(drawState is ReferenceDrawState.Drawing)
    val currentOnMapTap by rememberUpdatedState(onMapTap)

    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (visible) 1f else 0f },
        factory = { ctx ->
            createTextureMapView(ctx).also { view ->
                mapView = view
                view.getMapAsync { loaded ->
                    loaded.uiSettings.isTiltGesturesEnabled = true
                    loaded.uiSettings.isRotateGesturesEnabled = true
                    map = loaded
                }
            }
        },
    )

    LaunchedEffect(
        map,
        layer,
        parkingColor,
        shelterColor,
        attractionColor,
        outboundColor,
        returnColor,
    ) {
        val activeMap = map ?: return@LaunchedEffect
        activeMap.setStyle(mapLibreStyleBuilder(layer.styleJson)) { loadedStyle ->
            val installed = installDestinationLayers(
                style = loadedStyle,
                parkingColor = parkingColor,
                shelterColor = shelterColor,
                attractionColor = attractionColor,
                outboundColor = outboundColor,
                returnColor = returnColor,
            )
            if (installed != null) {
                val installedHandle = DestinationMapHandle(
                    layer = layer,
                    map = activeMap,
                    markerSource = installed.markerSource,
                    curatedSource = installed.curatedSource,
                    routesSource = installed.routesSource,
                    drawSource = installed.drawSource,
                )
                handle = installedHandle
                onStyleReady(installedHandle)
            }
        }
    }

    LaunchedEffect(handle, destination.id, pois) {
        handle?.markerSource?.setGeoJson(markerFeatures(destination, pois))
    }

    LaunchedEffect(handle, curatedTracks) {
        handle?.curatedSource?.setGeoJson(curatedTrackFeatures(curatedTracks))
    }

    LaunchedEffect(handle, referenceRoutes) {
        handle?.routesSource?.setGeoJson(referenceRouteFeatures(referenceRoutes))
    }

    LaunchedEffect(handle, drawState) {
        handle?.drawSource?.setGeoJson(drawFeatures(drawState))
    }

    // Toggle 3D / 2D con inclinación suave de cámara sin recargar estilo.
    LaunchedEffect(handle, is3dEnabled) {
        val activeMap = handle?.map ?: return@LaunchedEffect
        val current = activeMap.cameraPosition
        val targetTilt = if (is3dEnabled) TILT_3D_DEGREES else 0.0
        if (current.tilt != targetTilt) {
            val updated = CameraPosition.Builder(current)
                .tilt(targetTilt)
                .build()
            activeMap.animateCamera(CameraUpdateFactory.newCameraPosition(updated), CAMERA_ANIM_MS)
        }
    }

    // Encuadre inicial único y recentrar bajo demanda (botón Recentrar).
    LaunchedEffect(handle, destination.id, recenterTrigger) {
        val activeMap = handle?.map ?: return@LaunchedEffect
        if (hasCentered && recenterTrigger == 0) return@LaunchedEffect
        val bounds = buildDestinationBounds(destination, curatedTracks, pois)
        val view = mapView
        if (view != null && view.width > 0 && view.height > 0) {
            val update = CameraUpdateFactory.newLatLngBounds(bounds, CAMERA_PADDING_PX)
            if (recenterTrigger > 0) {
                activeMap.animateCamera(update, CAMERA_ANIM_MS)
            } else {
                activeMap.moveCamera(update)
            }
            hasCentered = true
        } else {
            pendingBounds = bounds
        }
    }

    DisposableEffect(mapView) {
        val view = mapView
        if (view == null) {
            onDispose { }
        } else {
            val observer = ViewTreeObserver.OnGlobalLayoutListener {
                if (view.width > 0 && view.height > 0) {
                    val bounds = pendingBounds ?: return@OnGlobalLayoutListener
                    map?.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, CAMERA_PADDING_PX))
                    pendingBounds = null
                    hasCentered = true
                }
            }
            view.viewTreeObserver.addOnGlobalLayoutListener(observer)
            onDispose { view.viewTreeObserver.removeOnGlobalLayoutListener(observer) }
        }
    }

    DisposableEffect(map) {
        val activeMap = map
        if (activeMap == null) {
            onDispose { }
        } else {
            val listener = MapLibreMap.OnMapClickListener { latLng ->
                if (drawingActive) {
                    currentOnMapTap(latLng.latitude, latLng.longitude)
                }
                true
            }
            activeMap.addOnMapClickListener(listener)
            onDispose { activeMap.removeOnMapClickListener(listener) }
        }
    }

    BindMapViewLifecycle(mapView)
}

private data class InstalledSources(
    val markerSource: GeoJsonSource,
    val curatedSource: GeoJsonSource,
    val routesSource: GeoJsonSource,
    val drawSource: GeoJsonSource,
)

private fun installDestinationLayers(
    style: Style,
    parkingColor: Color,
    shelterColor: Color,
    attractionColor: Color,
    outboundColor: Color,
    returnColor: Color,
): InstalledSources? = runCatching {
    val markerSource = GeoJsonSource(MARKER_SOURCE_ID)
    val curatedSource = GeoJsonSource(CURATED_SOURCE_ID)
    val routesSource = GeoJsonSource(ROUTES_SOURCE_ID)
    val drawSource = GeoJsonSource(DRAW_SOURCE_ID)
    style.addSource(markerSource)
    style.addSource(curatedSource)
    style.addSource(routesSource)
    style.addSource(drawSource)

    // Trazos GPX curados: Ida sólida y Regreso diferenciado.
    style.addLayer(
        LineLayer(CURATED_OUTBOUND_LAYER_ID, CURATED_SOURCE_ID)
            .withProperties(
                PropertyFactory.lineColor(outboundColor.toArgb()),
                PropertyFactory.lineWidth(CURATED_OUTBOUND_WIDTH),
            )
            .withFilter(Expression.eq(Expression.get(DIRECTION_KEY), DIRECTION_OUTBOUND)),
    )
    style.addLayer(
        LineLayer(CURATED_RETURN_LAYER_ID, CURATED_SOURCE_ID)
            .withProperties(
                PropertyFactory.lineColor(returnColor.toArgb()),
                PropertyFactory.lineWidth(CURATED_RETURN_WIDTH),
                PropertyFactory.lineDasharray(RETURN_DASH_PATTERN),
            )
            .withFilter(Expression.eq(Expression.get(DIRECTION_KEY), DIRECTION_RETURN)),
    )

    // Rutas de referencia de Room: GPS_VERIFIED sólida, REFERENCE punteada.
    style.addLayer(
        LineLayer(ROUTE_VERIFIED_LAYER_ID, ROUTES_SOURCE_ID)
            .withProperties(
                PropertyFactory.lineColor(outboundColor.toArgb()),
                PropertyFactory.lineWidth(ROUTE_VERIFIED_WIDTH),
            )
            .withFilter(Expression.eq(Expression.get(ROUTE_STATUS_KEY), STATUS_VERIFIED)),
    )
    style.addLayer(
        LineLayer(ROUTE_REFERENCE_LAYER_ID, ROUTES_SOURCE_ID)
            .withProperties(
                PropertyFactory.lineColor(returnColor.toArgb()),
                PropertyFactory.lineWidth(ROUTE_REFERENCE_WIDTH),
                PropertyFactory.lineDasharray(ROUTE_DASH_PATTERN),
            )
            .withFilter(Expression.eq(Expression.get(ROUTE_STATUS_KEY), STATUS_REFERENCE)),
    )

    // Trazo provisional del dibujo manual.
    style.addLayer(
        LineLayer(DRAW_LINE_LAYER_ID, DRAW_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(returnColor.toArgb()),
            PropertyFactory.lineWidth(ROUTE_REFERENCE_WIDTH),
            PropertyFactory.lineDasharray(ROUTE_DASH_PATTERN),
        ),
    )
    style.addLayer(
        CircleLayer(DRAW_VERTEX_LAYER_ID, DRAW_SOURCE_ID).withProperties(
            PropertyFactory.circleColor(returnColor.toArgb()),
            PropertyFactory.circleRadius(DRAW_VERTEX_RADIUS),
            PropertyFactory.circleStrokeWidth(MARKER_STROKE_WIDTH),
            PropertyFactory.circleStrokeColor(Color.White.toArgb()),
        ),
    )

    // POIs: estacionamiento, refugio intermedio y atractivo/poza.
    style.addLayer(
        CircleLayer(PARKING_LAYER_ID, MARKER_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleColor(parkingColor.toArgb()),
                PropertyFactory.circleRadius(MARKER_RADIUS),
                PropertyFactory.circleStrokeWidth(MARKER_STROKE_WIDTH),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
            )
            .withFilter(Expression.eq(Expression.get(MARKER_KIND_KEY), KIND_PARKING)),
    )
    style.addLayer(
        CircleLayer(SHELTER_LAYER_ID, MARKER_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleColor(shelterColor.toArgb()),
                PropertyFactory.circleRadius(SHELTER_MARKER_RADIUS),
                PropertyFactory.circleStrokeWidth(MARKER_STROKE_WIDTH),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
            )
            .withFilter(Expression.eq(Expression.get(MARKER_KIND_KEY), KIND_SHELTER)),
    )
    style.addLayer(
        CircleLayer(ATTRACTION_LAYER_ID, MARKER_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleColor(attractionColor.toArgb()),
                PropertyFactory.circleRadius(MARKER_RADIUS),
                PropertyFactory.circleStrokeWidth(MARKER_STROKE_WIDTH),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
            )
            .withFilter(Expression.eq(Expression.get(MARKER_KIND_KEY), KIND_ATTRACTION)),
    )
    InstalledSources(markerSource, curatedSource, routesSource, drawSource)
}.getOrNull()

private fun buildDestinationBounds(
    destination: Destination,
    curatedTracks: List<CuratedGpxTrack>,
    pois: List<TrailPoi>,
): LatLngBounds {
    val builder = LatLngBounds.Builder()
        .include(LatLng(destination.parking.latitude, destination.parking.longitude))
        .include(LatLng(destination.attraction.latitude, destination.attraction.longitude))
    pois.forEach { poi ->
        builder.include(LatLng(poi.point.latitude, poi.point.longitude))
    }
    curatedTracks.forEach { track ->
        track.points.forEach { sample ->
            builder.include(LatLng(sample.point.latitude, sample.point.longitude))
        }
    }
    return builder.build()
}

private fun markerFeatures(
    destination: Destination,
    pois: List<TrailPoi>,
): FeatureCollection {
    if (pois.isNotEmpty()) {
        val features = pois.map { poi ->
            val kind = when (poi.kind) {
                TrailPoiKind.PARKING -> KIND_PARKING
                TrailPoiKind.SHELTER -> KIND_SHELTER
                TrailPoiKind.POOL -> KIND_ATTRACTION
            }
            Feature.fromGeometry(
                Point.fromLngLat(poi.point.longitude, poi.point.latitude),
            ).apply { addStringProperty(MARKER_KIND_KEY, kind) }
        }
        return FeatureCollection.fromFeatures(features)
    }
    return FeatureCollection.fromFeatures(
        listOf(
            Feature.fromGeometry(
                Point.fromLngLat(destination.parking.longitude, destination.parking.latitude),
            ).apply { addStringProperty(MARKER_KIND_KEY, KIND_PARKING) },
            Feature.fromGeometry(
                Point.fromLngLat(destination.attraction.longitude, destination.attraction.latitude),
            ).apply { addStringProperty(MARKER_KIND_KEY, KIND_ATTRACTION) },
        ),
    )
}

private fun curatedTrackFeatures(tracks: List<CuratedGpxTrack>): FeatureCollection =
    FeatureCollection.fromFeatures(
        tracks.filter { it.points.size >= 2 }.map { track ->
            Feature.fromGeometry(
                LineString.fromLngLats(
                    track.points.map { sample ->
                        Point.fromLngLat(sample.point.longitude, sample.point.latitude)
                    },
                ),
            ).apply {
                addStringProperty(
                    DIRECTION_KEY,
                    if (track.direction == TrailDirection.OUTBOUND) DIRECTION_OUTBOUND else DIRECTION_RETURN,
                )
            }
        },
    )

private fun referenceRouteFeatures(routes: List<ReferenceRoute>): FeatureCollection =
    FeatureCollection.fromFeatures(
        routes.filter { route -> route.points.size >= 2 }.map { route ->
            Feature.fromGeometry(
                LineString.fromLngLats(
                    route.points.map { (latitude, longitude) -> Point.fromLngLat(longitude, latitude) },
                ),
            ).apply {
                addStringProperty(
                    ROUTE_STATUS_KEY,
                    if (route.status == ReferenceRouteStatus.GPS_VERIFIED) STATUS_VERIFIED else STATUS_REFERENCE,
                )
            }
        },
    )

private fun drawFeatures(drawState: ReferenceDrawState): FeatureCollection {
    val drawing = drawState as? ReferenceDrawState.Drawing ?: return FeatureCollection.fromFeatures(emptyList())
    val features = mutableListOf<Feature>()
    if (drawing.points.size >= 2) {
        features += Feature.fromGeometry(
            LineString.fromLngLats(
                drawing.points.map { point -> Point.fromLngLat(point.longitude, point.latitude) },
            ),
        )
    }
    drawing.points.forEach { point ->
        features += Feature.fromGeometry(
            Point.fromLngLat(point.longitude, point.latitude),
        )
    }
    return FeatureCollection.fromFeatures(features)
}

private val MAP_HEIGHT = 280.dp
private val SCHEMATIC_LINE_HEIGHT = 56.dp
private val CHIP_CORNER = 20.dp
private const val MINIMUM_DRAW_POINTS = 2
private const val LOAD_TIMEOUT_MILLIS = 10_000L
private const val CAMERA_PADDING_PX = 100
private const val CAMERA_ANIM_MS = 450
private const val TILT_3D_DEGREES = 52.0

private const val MARKER_SOURCE_ID = "destination-markers-source"
private const val CURATED_SOURCE_ID = "destination-curated-gpx-source"
private const val ROUTES_SOURCE_ID = "destination-routes-source"
private const val DRAW_SOURCE_ID = "destination-draw-source"

private const val CURATED_OUTBOUND_LAYER_ID = "destination-curated-outbound-layer"
private const val CURATED_RETURN_LAYER_ID = "destination-curated-return-layer"
private const val ROUTE_VERIFIED_LAYER_ID = "destination-route-verified-layer"
private const val ROUTE_REFERENCE_LAYER_ID = "destination-route-reference-layer"
private const val DRAW_LINE_LAYER_ID = "destination-draw-line-layer"
private const val DRAW_VERTEX_LAYER_ID = "destination-draw-vertex-layer"
private const val PARKING_LAYER_ID = "destination-parking-layer"
private const val SHELTER_LAYER_ID = "destination-shelter-layer"
private const val ATTRACTION_LAYER_ID = "destination-attraction-layer"

private const val DIRECTION_KEY = "direction"
private const val DIRECTION_OUTBOUND = "outbound"
private const val DIRECTION_RETURN = "return"
private const val ROUTE_STATUS_KEY = "status"
private const val STATUS_VERIFIED = "verified"
private const val STATUS_REFERENCE = "reference"
private const val MARKER_KIND_KEY = "kind"
private const val KIND_PARKING = "parking"
private const val KIND_SHELTER = "shelter"
private const val KIND_ATTRACTION = "attraction"

private const val CURATED_OUTBOUND_WIDTH = 4.5f
private const val CURATED_RETURN_WIDTH = 3.8f
private const val ROUTE_VERIFIED_WIDTH = 4.0f
private const val ROUTE_REFERENCE_WIDTH = 3.2f
private const val MARKER_RADIUS = 8.0f
private const val SHELTER_MARKER_RADIUS = 7.0f
private const val DRAW_VERTEX_RADIUS = 5.5f
private const val MARKER_STROKE_WIDTH = 2.5f
private val ROUTE_DASH_PATTERN = arrayOf(2f, 2f)
private val RETURN_DASH_PATTERN = arrayOf(4f, 2f)
