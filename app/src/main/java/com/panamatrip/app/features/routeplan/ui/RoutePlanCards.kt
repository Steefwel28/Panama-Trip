package com.panamatrip.app.features.routeplan.ui

import android.view.ViewTreeObserver
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.InfoNotice
import com.panamatrip.app.core.designsystem.component.OverlayTag
import com.panamatrip.app.core.designsystem.component.PrimaryActionButton
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.component.tonalGradient
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.clock12hLabel
import com.panamatrip.app.core.designsystem.labels.clockLabel
import com.panamatrip.app.core.designsystem.labels.compactMinutesLabel
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.driveLabel
import com.panamatrip.app.core.designsystem.labels.elevationLabel
import com.panamatrip.app.core.designsystem.labels.gallonsPriceLabel
import com.panamatrip.app.core.designsystem.labels.kilometersLabel
import com.panamatrip.app.core.designsystem.labels.litersLabel
import com.panamatrip.app.core.designsystem.labels.planTimestampLabel
import com.panamatrip.app.core.designsystem.labels.shortLabel
import com.panamatrip.app.core.designsystem.labels.usdLabel
import com.panamatrip.app.core.designsystem.labels.walkLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.core.designsystem.theme.ThemeAwareDivider
import com.panamatrip.app.core.ui.BindMapViewLifecycle
import com.panamatrip.app.core.ui.ESRI_SATELLITE_STYLE_JSON
import com.panamatrip.app.core.ui.OPENFREEMAP_LIBERTY_STYLE_URL
import com.panamatrip.app.core.ui.createTextureMapView
import com.panamatrip.app.core.ui.isMapNetworkAvailable
import com.panamatrip.app.core.ui.mapLibreStyleBuilder
import com.panamatrip.app.domain.currency.AppCurrency
import com.panamatrip.app.domain.logistics.FoodStopSuggestion
import com.panamatrip.app.domain.logistics.FuelCalculator
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.logistics.LogisticsPlan
import com.panamatrip.app.domain.logistics.ScheduleTimeMode
import com.panamatrip.app.domain.logistics.WeatherOutlook
import com.panamatrip.app.domain.model.Destination
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private enum class RouteMapEngine { CHECKING, READY, OFFLINE }

private enum class RouteMapLayer(val styleSpec: String, val labelRes: Int) {
    STREET(OPENFREEMAP_LIBERTY_STYLE_URL, R.string.recorder_layer_street),
    SATELLITE(ESRI_SATELLITE_STYLE_JSON, R.string.recorder_layer_satellite),
}

private data class RouteMapHandle(
    val layer: RouteMapLayer,
    val map: MapLibreMap,
    val markerSource: GeoJsonSource,
    val legSource: GeoJsonSource,
)

@Composable
internal fun ParkingMapPanel(destination: Destination) {
    val context = LocalContext.current
    val haptics = rememberPanamaHaptics()
    var layer by rememberSaveable { mutableStateOf(RouteMapLayer.STREET) }
    var engine by remember { mutableStateOf(RouteMapEngine.CHECKING) }
    var composeRealMap by remember { mutableStateOf(false) }
    var styleAttempt by remember { mutableStateOf<CompletableDeferred<RouteMapHandle>?>(null) }
    val parkingColor = MaterialTheme.colorScheme.primary
    val attractionColor = MaterialTheme.colorScheme.tertiary

    LaunchedEffect(layer) {
        engine = RouteMapEngine.CHECKING
        if (!isMapNetworkAvailable(context)) {
            engine = RouteMapEngine.OFFLINE
            return@LaunchedEffect
        }
        composeRealMap = true
        val attempt = CompletableDeferred<RouteMapHandle>()
        styleAttempt = attempt
        val loaded = withTimeoutOrNull(ROUTE_MAP_TIMEOUT_MILLIS) { attempt.await() }
        engine = if (loaded != null) RouteMapEngine.READY else RouteMapEngine.OFFLINE
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(MAP_PANEL_HEIGHT)
            .clip(RoundedCornerShape(Dimens.cardCorner))
            .background(tonalGradient("parking-${destination.id}")),
    ) {
        if (composeRealMap) {
            RealRouteMap(
                destination = destination,
                layer = layer,
                parkingColor = parkingColor,
                attractionColor = attractionColor,
                visible = engine == RouteMapEngine.READY,
                onStyleReady = { loaded ->
                    if (loaded.layer == layer) {
                        styleAttempt?.complete(loaded)
                        engine = RouteMapEngine.READY
                    }
                },
            )
        }
        if (engine != RouteMapEngine.READY) {
            ParkingMapFallback(
                destination = destination,
                loading = engine == RouteMapEngine.CHECKING,
            )
        }
        OverlayTag(
            text = stringResource(R.string.route_parking_label),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(Dimens.itemGap),
        )
        val layerRotation by animateFloatAsState(
            targetValue = if (layer == RouteMapLayer.SATELLITE) 180f else 0f,
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            label = "routeLayerIcon",
        )
        FilledIconButton(
            onClick = {
                haptics.toggle(true)
                layer = if (layer == RouteMapLayer.STREET) {
                    RouteMapLayer.SATELLITE
                } else {
                    RouteMapLayer.STREET
                }
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(Dimens.tightGap)
                .size(40.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = stringResource(R.string.recorder_layer_toggle) +
                    " " + stringResource(R.string.separator_dot) + " " +
                    stringResource(layer.labelRes),
                modifier = Modifier.rotate(layerRotation),
            )
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(Dimens.innerCorner),
            tonalElevation = Dimens.raisedElevation,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(Dimens.tightGap),
        ) {
            Text(
                text = destination.parking.formatted,
                style = MetricType.Small,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = Dimens.itemGap, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun ParkingMapFallback(
    destination: Destination,
    loading: Boolean,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        TopographicContours(
            color = MaterialTheme.colorScheme.primary.copy(alpha = CONTOUR_ALPHA),
            modifier = Modifier.matchParentSize(),
        )
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(Dimens.innerCorner),
                tonalElevation = Dimens.raisedElevation,
            ) {
                Icon(
                    imageVector = PanamaIcons.Pin,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(Dimens.itemGap)
                        .size(28.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = if (loading) {
                    stringResource(R.string.map_loading)
                } else {
                    destination.parking.formatted
                },
                style = MetricType.Small,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun RealRouteMap(
    destination: Destination,
    layer: RouteMapLayer,
    parkingColor: Color,
    attractionColor: Color,
    visible: Boolean,
    onStyleReady: (RouteMapHandle) -> Unit,
) {
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var handle by remember { mutableStateOf<RouteMapHandle?>(null) }
    var pendingBounds by remember { mutableStateOf<LatLngBounds?>(null) }

    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (visible) 1f else 0f },
        factory = { ctx ->
            createTextureMapView(ctx).also { view ->
                mapView = view
                view.getMapAsync { loaded -> map = loaded }
            }
        },
    )

    LaunchedEffect(map, layer, parkingColor, attractionColor) {
        val activeMap = map ?: return@LaunchedEffect
        activeMap.setStyle(mapLibreStyleBuilder(layer.styleSpec)) { style ->
            val sources = installRoutePlanLayers(style, parkingColor, attractionColor)
            if (sources != null) {
                val built = RouteMapHandle(
                    layer = layer,
                    map = activeMap,
                    markerSource = sources.first,
                    legSource = sources.second,
                )
                handle = built
                onStyleReady(built)
            }
        }
    }

    LaunchedEffect(handle, destination.id) {
        val active = handle ?: return@LaunchedEffect
        val parkingPt = Point.fromLngLat(destination.parking.longitude, destination.parking.latitude)
        val attractionPt = Point.fromLngLat(destination.attraction.longitude, destination.attraction.latitude)
        val markers = FeatureCollection.fromFeatures(
            listOf(
                Feature.fromGeometry(parkingPt).apply { addStringProperty(ROLE_KEY, ROLE_PARKING) },
                Feature.fromGeometry(attractionPt).apply { addStringProperty(ROLE_KEY, ROLE_ATTRACTION) },
            ),
        )
        active.markerSource.setGeoJson(markers)
        active.legSource.setGeoJson(
            Feature.fromGeometry(LineString.fromLngLats(listOf(parkingPt, attractionPt))),
        )
        val parkingLatLng = LatLng(destination.parking.latitude, destination.parking.longitude)
        val attractionLatLng = LatLng(destination.attraction.latitude, destination.attraction.longitude)
        val samePoint = destination.parking.latitude == destination.attraction.latitude &&
            destination.parking.longitude == destination.attraction.longitude
        if (samePoint) {
            active.map.moveCamera(CameraUpdateFactory.newLatLngZoom(parkingLatLng, 14.5))
        } else {
            val bounds = LatLngBounds.Builder()
                .include(parkingLatLng)
                .include(attractionLatLng)
                .build()
            val view = mapView
            if (view != null && view.width > 0 && view.height > 0) {
                active.map.moveCamera(
                    CameraUpdateFactory.newLatLngBounds(bounds, ROUTE_MAP_PADDING_PX),
                )
            } else {
                pendingBounds = bounds
            }
        }
    }

    DisposableEffect(mapView) {
        val view = mapView
        if (view == null) {
            onDispose { }
        } else {
            val listener = ViewTreeObserver.OnGlobalLayoutListener {
                val bounds = pendingBounds ?: return@OnGlobalLayoutListener
                if (view.width > 0 && view.height > 0) {
                    map?.moveCamera(
                        CameraUpdateFactory.newLatLngBounds(bounds, ROUTE_MAP_PADDING_PX),
                    )
                    pendingBounds = null
                }
            }
            view.viewTreeObserver.addOnGlobalLayoutListener(listener)
            onDispose { view.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
        }
    }

    BindMapViewLifecycle(mapView)
}

private fun installRoutePlanLayers(
    style: Style,
    parkingColor: Color,
    attractionColor: Color,
): Pair<GeoJsonSource, GeoJsonSource>? = runCatching {
    val legSource = GeoJsonSource(ROUTE_LEG_SOURCE_ID)
    val markerSource = GeoJsonSource(ROUTE_MARKER_SOURCE_ID)
    style.addSource(legSource)
    style.addSource(markerSource)
    style.addLayer(
        LineLayer(ROUTE_LEG_LAYER_ID, ROUTE_LEG_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(parkingColor.toArgb()),
            PropertyFactory.lineWidth(3.5f),
            PropertyFactory.lineDasharray(arrayOf(2f, 2f)),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
        ),
    )
    style.addLayer(
        CircleLayer(ROUTE_PARKING_LAYER_ID, ROUTE_MARKER_SOURCE_ID)
            .withFilter(Expression.eq(Expression.get(ROLE_KEY), Expression.literal(ROLE_PARKING)))
            .withProperties(
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleColor(parkingColor.toArgb()),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
                PropertyFactory.circleStrokeWidth(2.5f),
            ),
    )
    style.addLayer(
        CircleLayer(ROUTE_ATTRACTION_LAYER_ID, ROUTE_MARKER_SOURCE_ID)
            .withFilter(Expression.eq(Expression.get(ROLE_KEY), Expression.literal(ROLE_ATTRACTION)))
            .withProperties(
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleColor(attractionColor.toArgb()),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
                PropertyFactory.circleStrokeWidth(2.5f),
            ),
    )
    markerSource to legSource
}.getOrNull()

private const val ROUTE_MAP_TIMEOUT_MILLIS = 6_000L
private const val ROUTE_MAP_PADDING_PX = 96
private const val ROUTE_LEG_SOURCE_ID = "route-plan-leg-source"
private const val ROUTE_MARKER_SOURCE_ID = "route-plan-marker-source"
private const val ROUTE_LEG_LAYER_ID = "route-plan-leg-layer"
private const val ROUTE_PARKING_LAYER_ID = "route-plan-parking-layer"
private const val ROUTE_ATTRACTION_LAYER_ID = "route-plan-attraction-layer"
private const val ROLE_KEY = "role"
private const val ROLE_PARKING = "parking"
private const val ROLE_ATTRACTION = "attraction"

@Composable
internal fun OriginSelector(
    content: RoutePlanUiState.Content,
    onSelectOrigin: (OriginMode) -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(R.string.route_origin_selector_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            val options = OriginMode.entries
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = content.originMode == mode,
                        onClick = {
                            haptics.segment()
                            onSelectOrigin(mode)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        label = {
                            Text(
                                text = stringResource(
                                    when (mode) {
                                        OriginMode.CURRENT_LOCATION ->
                                            R.string.route_origin_current
                                        OriginMode.CUSTOM -> R.string.route_origin_custom
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            Text(
                text = if (content.isLocatingOrigin) {
                    stringResource(R.string.route_origin_locating)
                } else {
                    stringResource(
                        if (content.originMode == OriginMode.CURRENT_LOCATION) {
                            R.string.route_origin_current_value
                        } else {
                            R.string.route_origin_custom_value
                        },
                        content.origin.formatted,
                    )
                },
                style = MetricType.Small,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun RouteDetailsCard(content: RoutePlanUiState.Content) {
    val destination = content.destination
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            InfoRow(
                label = stringResource(R.string.route_origin_label),
                value = stringResource(
                    R.string.route_origin_value,
                    distanceLabel(content.plan.oneWayDistanceMeters),
                    driveLabel(content.plan.driveMinutes),
                ),
            )
            InfoRow(
                label = stringResource(R.string.route_walk_label),
                value = walkLabel(destination.walkDistanceMeters, destination.walkMinutes),
            )
            InfoRow(
                label = stringResource(R.string.route_elevation_label),
                value = elevationLabel(destination.elevationGainMeters),
            )
            InfoRow(
                label = stringResource(R.string.route_attraction_coords_label),
                value = destination.attraction.formatted,
            )
        }
    }
}

@Composable
internal fun LogisticsControls(
    content: RoutePlanUiState.Content,
    onSelectFuel: (FuelType) -> Unit,
    onSetSurcharge: (Boolean) -> Unit,
    onSelectScheduleMode: (ScheduleTimeMode) -> Unit,
    onSelectScheduleTime: (Int, Int) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
    ) {
        val haptics = rememberPanamaHaptics()
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.cardPadding),
        ) {
            VehicleBlock(content = content)
            FuelBlock(
                fuelType = content.fuelType,
                onSelectFuel = { fuel ->
                    haptics.segment()
                    onSelectFuel(fuel)
                },
            )
            SurchargeBlock(
                enabled = content.surchargeEnabled,
                onSetSurcharge = { enabled ->
                    haptics.toggle(enabled)
                    onSetSurcharge(enabled)
                },
            )
            DynamicScheduleBlock(
                mode = content.scheduleMode,
                selectedMinuteOfDay = content.selectedMinuteOfDay,
                plan = content.plan,
                onSelectMode = { mode ->
                    haptics.segment()
                    onSelectScheduleMode(mode)
                },
                onSelectTime = { hour, minute ->
                    haptics.confirm()
                    onSelectScheduleTime(hour, minute)
                },
            )
        }
    }
}

@Composable
private fun VehicleBlock(content: RoutePlanUiState.Content) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.route_vehicle_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = content.vehicle.displayName(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        TonalTag(
            text = stringResource(
                R.string.route_vehicle_value,
                FuelCalculator.consumptionLitersPer100Km(content.vehicle).toFloat(),
            ),
            tone = Tone.Neutral,
            style = MetricType.Small,
        )
    }
}

@Composable
private fun FuelBlock(
    fuelType: FuelType,
    onSelectFuel: (FuelType) -> Unit,
) {
    val options = FuelType.entries
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
        Text(
            text = stringResource(R.string.route_fuel_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, fuel ->
                SegmentedButton(
                    selected = fuelType == fuel,
                    onClick = { onSelectFuel(fuel) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    label = {
                        Text(
                            text = fuel.shortLabel(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SurchargeBlock(
    enabled: Boolean,
    onSetSurcharge: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Row(
            modifier = Modifier.padding(Dimens.itemGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.route_surcharge_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.route_surcharge_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(Dimens.tightGap))
            Switch(checked = enabled, onCheckedChange = onSetSurcharge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DynamicScheduleBlock(
    mode: ScheduleTimeMode,
    selectedMinuteOfDay: Int,
    plan: LogisticsPlan,
    onSelectMode: (ScheduleTimeMode) -> Unit,
    onSelectTime: (Int, Int) -> Unit,
) {
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    val modes = ScheduleTimeMode.entries
    val initialHour = (selectedMinuteOfDay / 60).coerceIn(0, 23)
    val initialMinute = (selectedMinuteOfDay % 60).coerceIn(0, 59)

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { index, item ->
                SegmentedButton(
                    selected = mode == item,
                    onClick = { onSelectMode(item) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    label = {
                        Text(
                            text = stringResource(
                                when (item) {
                                    ScheduleTimeMode.DEPARTURE -> R.string.route_schedule_mode_departure
                                    ScheduleTimeMode.ARRIVAL -> R.string.route_schedule_mode_arrival
                                },
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }

        // Disparador del reloj dinámico (dial circular + teclado con a. m. / p. m.).
        Surface(
            onClick = { showTimePicker = true },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(Dimens.innerCorner),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.itemGap, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (mode == ScheduleTimeMode.DEPARTURE) {
                                R.string.route_schedule_mode_departure
                            } else {
                                R.string.route_schedule_mode_arrival
                            },
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = clock12hLabel(selectedMinuteOfDay),
                        style = MetricType.Large,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                FilledTonalButton(
                    onClick = { showTimePicker = true },
                    shape = RoundedCornerShape(Dimens.innerCorner),
                ) {
                    Text(
                        text = stringResource(R.string.route_schedule_pick_action),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        // Resumen Sales -> Llegas + paradas recomendadas dentro de ese lapso.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(Dimens.innerCorner),
        ) {
            Column(
                modifier = Modifier.padding(Dimens.itemGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                ) {
                    Text(
                        text = stringResource(
                            R.string.route_schedule_summary,
                            clock12hLabel(plan.departureMinuteOfDay),
                            clock12hLabel(plan.arrivalMinuteOfDay),
                        ),
                        style = MetricType.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TonalTag(
                        text = stringResource(
                            R.string.route_schedule_drive_tag,
                            compactMinutesLabel(plan.driveMinutes),
                        ),
                        tone = Tone.Primary,
                        style = MetricType.Small,
                    )
                }
                if (plan.leavesPreviousDay) {
                    TonalTag(
                        text = stringResource(R.string.route_schedule_previous_day),
                        tone = Tone.Tertiary,
                    )
                }
                ThemeAwareDivider()
                Text(
                    text = stringResource(R.string.route_schedule_stops_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                if (plan.foodStops.isEmpty()) {
                    Text(
                        text = stringResource(R.string.route_schedule_stops_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        plan.foodStops.forEach { suggestion ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                            ) {
                                Text(
                                    text = clock12hLabel(suggestion.clockMinuteOfDay),
                                    style = MetricType.Small,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = suggestion.stop.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${suggestion.stop.town} · ${
                                            stringResource(
                                                R.string.route_food_km,
                                                suggestion.absoluteKilometer.roundToInt(),
                                            )
                                        }",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TonalTag(
                                    text = suggestion.leg.displayName(),
                                    tone = Tone.Neutral,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        RouteTimePickerDialog(
            mode = mode,
            initialHour = initialHour,
            initialMinute = initialMinute,
            onDismiss = { showTimePicker = false },
            onConfirm = { hour, minute ->
                showTimePicker = false
                onSelectTime(hour, minute)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RouteTimePickerDialog(
    mode: ScheduleTimeMode,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    val pickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = false,
    )
    var useKeyboard by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(
                        if (mode == ScheduleTimeMode.DEPARTURE) {
                            R.string.route_time_picker_title_departure
                        } else {
                            R.string.route_time_picker_title_arrival
                        },
                    ),
                    style = MaterialTheme.typography.titleLarge,
                )
                IconButton(onClick = { useKeyboard = !useKeyboard }) {
                    Icon(
                        imageVector = if (useKeyboard) Icons.Rounded.Schedule else Icons.Rounded.Keyboard,
                        contentDescription = stringResource(
                            if (useKeyboard) {
                                R.string.route_time_picker_switch_dial
                            } else {
                                R.string.route_time_picker_switch_keyboard
                            },
                        ),
                    )
                }
            }
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (useKeyboard) {
                    TimeInput(state = pickerState)
                } else {
                    TimePicker(state = pickerState)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(pickerState.hour, pickerState.minute) }) {
                Text(stringResource(R.string.route_time_picker_confirm))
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
internal fun FuelCard(
    plan: LogisticsPlan,
    currency: AppCurrency = AppCurrency.USD,
) {
    val fuel = plan.fuel
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = PanamaIcons.Fuel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(Dimens.tightGap))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.route_fuel_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = fuel.fuelType.displayName(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                if (fuel.surchargeApplied) {
                    TonalTag(
                        text = stringResource(R.string.route_surcharge_tag),
                        tone = Tone.Tertiary,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.route_cost_usd_base, usdLabel(fuel.costCents)),
                    style = MetricType.Large,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                if (!currency.isBaseCurrency) {
                    CurrencyConversionLine(
                        usdCents = fuel.costCents,
                        currency = currency,
                        textColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
                FuelStat(
                    label = stringResource(R.string.route_fuel_round_trip),
                    value = kilometersLabel(fuel.roundTripKilometers),
                    numeric = true,
                    modifier = Modifier.weight(1f),
                )
                FuelStat(
                    label = stringResource(R.string.route_fuel_liters),
                    value = litersLabel(fuel.effectiveLiters),
                    numeric = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
                FuelStat(
                    label = stringResource(R.string.route_fuel_price),
                    value = gallonsPriceLabel(fuel.pricePerGallonCents),
                    numeric = true,
                    modifier = Modifier.weight(1f),
                )
                FuelStat(
                    label = stringResource(R.string.route_fuel_vehicle),
                    value = fuel.vehicle.displayName(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CurrencyConversionLine(
    usdCents: Int,
    currency: AppCurrency,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text = stringResource(
            R.string.route_currency_conversion_offline,
            currency.formatConvertedFromUsdCents(usdCents),
            currency.code,
        ),
        style = MaterialTheme.typography.labelMedium,
        color = textColor,
    )
}

@Composable
private fun FuelStat(
    label: String,
    value: String,
    numeric: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = LABEL_ALPHA),
        )
        Text(
            text = value,
            style = if (numeric) MetricType.Medium else MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
internal fun TollSection(
    plan: LogisticsPlan,
    showCashAlert: Boolean = true,
    currency: AppCurrency = AppCurrency.USD,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
        if (plan.tollSegments.isEmpty()) {
            InfoNotice(
                text = stringResource(R.string.route_tolls_none),
                icon = PanamaIcons.Pin,
            )
            return@Column
        }

        if (showCashAlert && plan.cashOnlyRoundTripCents > 0) {
            CashOnlyAlert(plan = plan, currency = currency)
        }

        ThemeAwareCard(
            modifier = Modifier.fillMaxWidth(),
            baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(Dimens.cardCorner),
        ) {
            Column(
                modifier = Modifier.padding(Dimens.cardPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            ) {
                plan.tollSegments.forEach { segment ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = segment.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(
                                    R.string.route_tolls_each_way_value,
                                    stringResource(R.string.route_tolls_each_way),
                                    usdLabel(segment.oneWayCents),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TonalTag(
                            text = segment.payment.displayName(),
                            tone = if (segment.isCashOnly) Tone.Tertiary else Tone.Secondary,
                        )
                    }
                }
                ThemeAwareDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.route_tolls_total),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(
                                R.string.route_cost_usd_base,
                                usdLabel(plan.tollRoundTripCents),
                            ),
                            style = MetricType.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!currency.isBaseCurrency) {
                            CurrencyConversionLine(
                                usdCents = plan.tollRoundTripCents,
                                currency = currency,
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.route_total_trip_cost),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(
                                R.string.route_cost_usd_base,
                                usdLabel(plan.totalRoundTripCents),
                            ),
                            style = MetricType.Medium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (!currency.isBaseCurrency) {
                            CurrencyConversionLine(
                                usdCents = plan.totalRoundTripCents,
                                currency = currency,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CashOnlyAlert(
    plan: LogisticsPlan,
    currency: AppCurrency = AppCurrency.USD,
) {
    val separator = stringResource(R.string.route_cash_alert_names_separator)
    val names = plan.cashOnlyTollSegments.joinToString(separator = separator) { it.name }
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = PanamaIcons.Pin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(Dimens.tightGap))
                Text(
                    text = stringResource(R.string.route_cash_alert_title),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                AlertTag(text = stringResource(R.string.route_cash_alert_tag))
            }
            Text(
                text = stringResource(
                    R.string.route_cash_alert_body,
                    names,
                    usdLabel(plan.cashOnlyRoundTripCents),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            if (!currency.isBaseCurrency) {
                CurrencyConversionLine(
                    usdCents = plan.cashOnlyRoundTripCents,
                    currency = currency,
                    textColor = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun AlertTag(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = ALERT_TAG_ALPHA),
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(percent = 50),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
}

@Composable
internal fun WeatherCard(weather: WeatherOutlook) {
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(Dimens.innerCorner),
                ) {
                    Icon(
                        imageVector = PanamaIcons.Sun,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(Dimens.itemGap)
                            .size(26.dp),
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                }
                Spacer(modifier = Modifier.width(Dimens.itemGap))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = weather.condition.displayName(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.route_weather_range,
                            weather.minTemperatureC,
                            weather.maxTemperatureC,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            R.string.route_weather_rain,
                            weather.rainChancePercent,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                weather.advice.forEach { advice ->
                    TonalTag(text = advice.displayName(), tone = Tone.Neutral)
                }
            }
            Text(
                text = stringResource(R.string.route_weather_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun FoodStopsSection(suggestions: List<FoodStopSuggestion>) {
    if (suggestions.isEmpty()) {
        InfoNotice(
            text = stringResource(R.string.route_food_empty),
            icon = PanamaIcons.Fork,
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
        suggestions.forEach { suggestion ->
            FoodStopCard(suggestion = suggestion)
        }
    }
}

@Composable
private fun FoodStopCard(suggestion: FoodStopSuggestion) {
    val stop = suggestion.stop
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Row(
            modifier = Modifier.padding(Dimens.itemGap),
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(Dimens.innerCorner),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = Dimens.itemGap, vertical = Dimens.tightGap),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = clockLabel(suggestion.clockMinuteOfDay),
                        style = MetricType.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = suggestion.leg.displayName(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stop.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stop.town,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        R.string.route_food_km,
                        suggestion.absoluteKilometer.roundToInt(),
                    ),
                    style = MetricType.Small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stop.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    stop.kinds.forEach { kind ->
                        TonalTag(text = kind.displayName(), tone = Tone.Primary)
                    }
                    TonalTag(
                        text = stringResource(
                            R.string.route_food_price,
                            stop.priceRange.displayName(),
                        ),
                        tone = Tone.Neutral,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SavedPlansSection(
    savedPlans: List<SavedPlanUi>,
    currency: AppCurrency = AppCurrency.USD,
    onSavePlan: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
        PrimaryActionButton(
            text = stringResource(R.string.route_saved_save),
            onClick = onSavePlan,
            icon = PanamaIcons.Bookmark,
        )
        if (savedPlans.isEmpty()) {
            InfoNotice(
                text = stringResource(R.string.route_saved_empty),
                icon = PanamaIcons.BookmarkOutline,
            )
            return@Column
        }
        savedPlans.forEach { plan ->
            SavedPlanRow(plan = plan, currency = currency)
        }
    }
}

@Composable
private fun SavedPlanRow(
    plan: SavedPlanUi,
    currency: AppCurrency = AppCurrency.USD,
) {
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Row(
            modifier = Modifier.padding(Dimens.itemGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = planTimestampLabel(plan.createdAtEpochMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        R.string.route_saved_meta,
                        plan.fuelType.displayName(),
                        clockLabel(plan.departureMinuteOfDay),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (plan.mountainSurcharge) {
                    Text(
                        text = stringResource(R.string.route_surcharge_tag),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.route_saved_total, usdLabel(plan.totalCents)),
                    style = MetricType.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!currency.isBaseCurrency) {
                    CurrencyConversionLine(
                        usdCents = plan.totalCents,
                        currency = currency,
                    )
                }
                if (plan.cashOnlyCents > 0) {
                    Text(
                        text = stringResource(
                            R.string.route_saved_cash,
                            usdLabel(plan.cashOnlyCents),
                        ),
                        style = MetricType.Small,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
    }
}

@Composable
internal fun RecorderEntryCard(onOpenRecorder: () -> Unit) {
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Text(
                text = stringResource(R.string.route_recorder_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                text = stringResource(R.string.route_recorder_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.route_recorder_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            PrimaryActionButton(
                text = stringResource(R.string.route_recorder_action),
                onClick = onOpenRecorder,
                icon = PanamaIcons.Play,
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MetricType.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Curvas de nivel dibujadas con Canvas: dan contexto de mapa topográfico
 * mientras el Bloque 4 integra el mapa real, sin añadir dependencias ni assets.
 */
@Composable
private fun TopographicContours(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width * CONTOUR_CENTER_X, size.height * CONTOUR_CENTER_Y)
        val shortestSide = minOf(size.width, size.height)
        val stroke = Stroke(width = CONTOUR_STROKE.toPx(), cap = StrokeCap.Round)
        repeat(CONTOUR_COUNT) { index ->
            val radius = shortestSide * (CONTOUR_BASE_RADIUS + index * CONTOUR_STEP)
            if (radius <= 0f) return@repeat
            val path = Path()
            for (step in 0..CONTOUR_SEGMENTS) {
                val angle = step.toFloat() / CONTOUR_SEGMENTS * TWO_PI
                val wobble = 1f +
                    CONTOUR_WOBBLE * sin(angle * 3f + index * 0.8f) +
                    CONTOUR_WOBBLE_DETAIL * cos(angle * 5f - index * 0.6f)
                val x = center.x + cos(angle) * radius * CONTOUR_ASPECT * wobble
                val y = center.y + sin(angle) * radius * wobble
                if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path = path, color = color, style = stroke)
        }
    }
}

private val MAP_PANEL_HEIGHT = 220.dp

private const val LABEL_ALPHA = 0.72f
private const val ALERT_TAG_ALPHA = 0.14f

private const val CONTOUR_ALPHA = 0.16f
private const val CONTOUR_CENTER_X = 0.5f
private const val CONTOUR_CENTER_Y = 0.54f
private const val CONTOUR_BASE_RADIUS = 0.12f
private const val CONTOUR_STEP = 0.09f
private const val CONTOUR_ASPECT = 1.5f
private const val CONTOUR_WOBBLE = 0.12f
private const val CONTOUR_WOBBLE_DETAIL = 0.05f
private const val CONTOUR_SEGMENTS = 96
private const val CONTOUR_COUNT = 7
private val CONTOUR_STROKE = 1.dp
private val TWO_PI = (2 * PI).toFloat()
