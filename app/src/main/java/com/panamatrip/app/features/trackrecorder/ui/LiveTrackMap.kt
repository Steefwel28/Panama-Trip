package com.panamatrip.app.features.trackrecorder.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.view.MotionEvent
import android.view.ViewTreeObserver
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.theme.BrandPalette
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.core.ui.BindMapViewLifecycle
import com.panamatrip.app.core.ui.ESRI_RELIEF_STYLE_JSON
import com.panamatrip.app.core.ui.ESRI_SATELLITE_STYLE_JSON
import com.panamatrip.app.core.ui.OPENFREEMAP_LIBERTY_STYLE_URL
import com.panamatrip.app.core.ui.createTextureMapView
import com.panamatrip.app.core.ui.isMapNetworkAvailable
import com.panamatrip.app.core.ui.mapLibreStyleBuilder
import com.panamatrip.app.domain.model.GeoPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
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
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Motor del mapa en vivo: real si la red carga el estilo a tiempo; esquemático si no. */
private enum class LiveMapEngine { CHECKING, READY, OFFLINE }

/**
 * Capa base del mapa en vivo: Calle (OpenFreeMap), Satélite (Esri) y Relieve (Esri).
 */
enum class LiveMapLayer(val styleSpec: String, val labelRes: Int) {
    STREET(OPENFREEMAP_LIBERTY_STYLE_URL, R.string.recorder_layer_street),
    SATELLITE(ESRI_SATELLITE_STYLE_JSON, R.string.recorder_layer_satellite),
    RELIEF(ESRI_RELIEF_STYLE_JSON, R.string.map_layer_relief);

    fun next(): LiveMapLayer = entries[(ordinal + 1) % entries.size]
}

/** Estado compartido del mapa de grabación entre modo compacto y pantalla completa. */
class LiveTrackMapController(
    initialLayer: LiveMapLayer = LiveMapLayer.STREET,
) {
    var layer by mutableStateOf(initialLayer)
    var is3dEnabled by mutableStateOf(false)
    var recenterTrigger by mutableIntStateOf(0)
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
}

@Composable
fun rememberLiveTrackMapController(
    initialLayer: LiveMapLayer = LiveMapLayer.STREET,
): LiveTrackMapController = remember(initialLayer) {
    LiveTrackMapController(initialLayer = initialLayer)
}

/** Referencias mínimas para actualizar la ruta sin ser dueño de los puntos. */
private data class RealMapHandle(
    val layer: LiveMapLayer,
    val map: MapLibreMap,
    val mapView: MapView,
    val routeSource: GeoJsonSource,
    val endpointSource: GeoJsonSource,
)

/**
 * Tarjeta compacta de mapa en vivo o detalle de pista con selector de capas,
 * 3D y recentrado. Para el grabador con modo expandible a pantalla completa
 * (usando `movableContentOf`), usa [LiveTrackMapViewport] directamente.
 */
@Composable
fun LiveTrackMap(
    path: List<GeoPoint>,
    modifier: Modifier = Modifier,
    fitFullPath: Boolean = false,
) {
    val controller = rememberLiveTrackMapController()
    ThemeAwareCard(
        modifier = modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        LiveTrackMapViewport(
            path = path,
            controller = controller,
            fitFullPath = fitFullPath,
            expandable = false,
            modifier = Modifier
                .fillMaxWidth()
                .height(MAP_HEIGHT),
        )
    }
}

/**
 * Viewport reutilizable del mapa de grabación. Se puede mover con `movableContentOf`
 * entre tarjeta compacta y pantalla completa sin reiniciar MapLibre ni perder
 * el trazo. Incluye selector de capas (Calle / Satélite / Relieve), toggle 3D,
 * recentrado y captura limpia de gestos sin robar el scroll accidental.
 */
@Composable
fun LiveTrackMapViewport(
    path: List<GeoPoint>,
    controller: LiveTrackMapController,
    modifier: Modifier = Modifier,
    fitFullPath: Boolean = false,
    expandable: Boolean = true,
    allowSingleFingerPan: Boolean = false,
) {
    val context = LocalContext.current
    val haptics = rememberPanamaHaptics()
    var engine by remember { mutableStateOf(LiveMapEngine.CHECKING) }
    var realMap by remember { mutableStateOf<RealMapHandle?>(null) }
    var composeRealMap by remember { mutableStateOf(false) }
    var styleAttempt by remember { mutableStateOf<CompletableDeferred<RealMapHandle>?>(null) }
    var pendingBounds by remember { mutableStateOf<LatLngBounds?>(null) }
    val routeColor = MaterialTheme.colorScheme.primary
    val expanded = controller.isExpanded
    val shape = if (expanded) RoundedCornerShape(0.dp) else RoundedCornerShape(Dimens.cardCorner)

    LaunchedEffect(controller.layer) {
        engine = LiveMapEngine.CHECKING
        if (!isMapNetworkAvailable(context)) {
            engine = LiveMapEngine.OFFLINE
            return@LaunchedEffect
        }
        composeRealMap = true
        val attempt = CompletableDeferred<RealMapHandle>()
        styleAttempt = attempt
        val loaded = withTimeoutOrNull(LOAD_TIMEOUT_MILLIS) { attempt.await() }
        if (loaded != null) {
            realMap = loaded
            engine = LiveMapEngine.READY
        } else if (realMap?.layer == controller.layer) {
            engine = LiveMapEngine.READY
        } else {
            engine = LiveMapEngine.OFFLINE
        }
    }

    // Actualiza la inclinación 3D en caliente sin recargar el estilo.
    LaunchedEffect(realMap, controller.is3dEnabled) {
        val activeMap = realMap?.map ?: return@LaunchedEffect
        val targetTilt = if (controller.is3dEnabled) TILT_3D_DEGREES else 0.0
        val updated = CameraPosition.Builder(activeMap.cameraPosition)
            .tilt(targetTilt)
            .build()
        activeMap.animateCamera(CameraUpdateFactory.newCameraPosition(updated), CAMERA_ANIM_MILLIS)
    }

    DisposableEffect(realMap?.mapView) {
        val handle = realMap
        if (handle == null) {
            onDispose { }
        } else {
            val view = handle.mapView
            val listener = ViewTreeObserver.OnGlobalLayoutListener {
                val bounds = pendingBounds ?: return@OnGlobalLayoutListener
                if (view.width > 0 && view.height > 0) {
                    handle.map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, TRACK_FIT_PADDING_PX))
                    pendingBounds = null
                }
            }
            view.viewTreeObserver.addOnGlobalLayoutListener(listener)
            onDispose { view.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
        }
    }

    // Dibuja la polilínea y actualiza/recentra la cámara.
    LaunchedEffect(path, realMap, fitFullPath, controller.recenterTrigger) {
        val handle = realMap ?: return@LaunchedEffect
        val tilt = if (controller.is3dEnabled) TILT_3D_DEGREES else 0.0
        if (path.isEmpty()) {
            handle.map.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(LatLng(PANAMA_DEFAULT_LAT, PANAMA_DEFAULT_LNG))
                        .zoom(PANAMA_DEFAULT_ZOOM)
                        .tilt(tilt)
                        .build(),
                ),
            )
            return@LaunchedEffect
        }
        val line = LineString.fromLngLats(
            path.map { point -> Point.fromLngLat(point.longitude, point.latitude) },
        )
        handle.routeSource.setGeoJson(Feature.fromGeometry(line))
        handle.endpointSource.setGeoJson(endpointFeatures(path))
        if (fitFullPath && path.size >= 2) {
            val bounds = buildBounds(path)
            if (bounds != null) {
                if (handle.mapView.width > 0 && handle.mapView.height > 0) {
                    handle.map.moveCamera(
                        CameraUpdateFactory.newLatLngBounds(bounds, TRACK_FIT_PADDING_PX),
                    )
                } else {
                    pendingBounds = bounds
                }
                return@LaunchedEffect
            }
        }
        val last = path.last()
        handle.map.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(last.latitude, last.longitude))
                    .zoom(FOLLOW_ZOOM)
                    .tilt(tilt)
                    .build(),
            ),
            CAMERA_ANIM_MILLIS,
        )
    }

    val insetTopModifier = if (expanded) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier
    val insetBottomModifier = if (expanded) Modifier.navigationBarsPadding() else Modifier

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        if (composeRealMap) {
            RealTrackMap(
                layer = controller.layer,
                routeColor = routeColor,
                visible = engine == LiveMapEngine.READY,
                expanded = expanded,
                allowSingleFingerPan = allowSingleFingerPan,
                onStyleReady = { handle ->
                    if (handle.layer == controller.layer) {
                        styleAttempt?.complete(handle)
                        realMap = handle
                        engine = LiveMapEngine.READY
                    }
                },
            )
        }
        if (engine != LiveMapEngine.READY) {
            OfflineTrackCanvas(
                path = path,
                loading = engine == LiveMapEngine.CHECKING,
                expanded = expanded,
                recenterTrigger = controller.recenterTrigger,
            )
        }

        // Top-End: selector de capas (Calle / Satélite / Relieve) + Expandir/Achicar.
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .then(insetTopModifier)
                .padding(Dimens.tightGap),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MapControlPill(
                text = stringResource(controller.layer.labelRes),
                icon = Icons.Rounded.Layers,
                onClick = {
                    haptics.toggle(true)
                    controller.cycleLayer()
                },
            )
            if (expandable) {
                MapControlIconButton(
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
        }

        // Bottom-Start: 3D toggle + Recentrar.
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .then(insetBottomModifier)
                .padding(Dimens.tightGap),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MapControlPill(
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
            MapControlIconButton(
                icon = Icons.Rounded.MyLocation,
                contentDescription = stringResource(R.string.map_recenter),
                onClick = {
                    haptics.segment()
                    controller.recenter()
                },
            )
        }
    }
}

@Composable
private fun MapControlPill(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = if (active) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        shape = RoundedCornerShape(50),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun MapControlIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        tonalElevation = 0.dp,
        modifier = Modifier.size(Dimens.minimumTouchTarget),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * `MapView` MapLibre reutilizado entre estilos y entre modo compacto/expandido.
 * Captura de gestos limpia: en modo compacto cede el desplazamiento de un dedo
 * al scroll vertical padre para evitar robos accidentales, reservando gestos de
 * dos dedos y tomando control total en pantalla completa.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
private fun RealTrackMap(
    layer: LiveMapLayer,
    routeColor: Color,
    visible: Boolean,
    expanded: Boolean,
    allowSingleFingerPan: Boolean,
    onStyleReady: (RealMapHandle) -> Unit,
) {
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    val currentColor by rememberUpdatedState(routeColor)
    val currentPanEnabled by rememberUpdatedState(expanded || allowSingleFingerPan)

    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (visible) 1f else 0f },
        factory = { ctx ->
            createTextureMapView(ctx).also { view ->
                view.setOnTouchListener { target, event ->
                    val captureMap = currentPanEnabled || event.pointerCount >= 2
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN,
                        MotionEvent.ACTION_POINTER_DOWN,
                        MotionEvent.ACTION_MOVE,
                        -> target.parent?.requestDisallowInterceptTouchEvent(captureMap)
                        MotionEvent.ACTION_UP,
                        MotionEvent.ACTION_CANCEL,
                        -> target.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                    false
                }
                mapView = view
                view.getMapAsync { loaded ->
                    loaded.uiSettings.isScrollGesturesEnabled = currentPanEnabled
                    loaded.uiSettings.isZoomGesturesEnabled = true
                    loaded.uiSettings.isTiltGesturesEnabled = true
                    loaded.uiSettings.isRotateGesturesEnabled = true
                    map = loaded
                }
            }
        },
        update = {
            map?.uiSettings?.isScrollGesturesEnabled = expanded || allowSingleFingerPan
        },
    )

    LaunchedEffect(map, mapView, layer) {
        val activeMap = map ?: return@LaunchedEffect
        val activeView = mapView ?: return@LaunchedEffect
        val color = currentColor
        activeMap.setStyle(
            mapLibreStyleBuilder(layer.styleSpec),
        ) { loadedStyle ->
            val refs = installRouteLayers(loadedStyle, color)
            if (refs != null) {
                val (routeSource, endpointSource) = refs
                onStyleReady(
                    RealMapHandle(
                        layer = layer,
                        map = activeMap,
                        mapView = activeView,
                        routeSource = routeSource,
                        endpointSource = endpointSource,
                    ),
                )
            }
        }
    }

    BindMapViewLifecycle(mapView)
}

private fun buildBounds(path: List<GeoPoint>): LatLngBounds? {
    val distinct = path.distinctBy { it.latitude to it.longitude }
    if (distinct.size < 2) return null
    return runCatching {
        LatLngBounds.Builder().apply {
            distinct.forEach { pt -> include(LatLng(pt.latitude, pt.longitude)) }
        }.build()
    }.getOrNull()
}

private fun installRouteLayers(
    style: Style,
    routeColor: Color,
): Pair<GeoJsonSource, GeoJsonSource>? = runCatching {
    style.addImage(ARROW_IMAGE_ID, routeArrowBitmap(routeColor))
    val routeSource = GeoJsonSource(ROUTE_SOURCE_ID)
    val endpointSource = GeoJsonSource(ENDPOINTS_SOURCE_ID)
    style.addSource(routeSource)
    style.addSource(endpointSource)

    style.addLayer(
        LineLayer(ROUTE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(routeColor.toArgb()),
            PropertyFactory.lineWidth(ROUTE_LINE_WIDTH),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
        ),
    )
    style.addLayer(
        SymbolLayer(ARROW_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
            PropertyFactory.symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
            PropertyFactory.symbolSpacing(ARROW_SPACING),
            PropertyFactory.iconImage(ARROW_IMAGE_ID),
            PropertyFactory.iconSize(ARROW_ICON_SIZE),
            PropertyFactory.iconAllowOverlap(true),
        ),
    )
    style.addLayer(
        CircleLayer(START_LAYER_ID, ENDPOINTS_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleColor(TRACK_START_COLOR.toArgb()),
                PropertyFactory.circleRadius(ENDPOINT_RADIUS),
                PropertyFactory.circleStrokeWidth(ENDPOINT_STROKE_WIDTH),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
            )
            .withFilter(
                Expression.eq(Expression.get(ENDPOINT_ROLE_KEY), ENDPOINT_ROLE_START),
            ),
    )
    style.addLayer(
        CircleLayer(END_LAYER_ID, ENDPOINTS_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleColor(TRACK_END_COLOR.toArgb()),
                PropertyFactory.circleRadius(ENDPOINT_RADIUS),
                PropertyFactory.circleStrokeWidth(ENDPOINT_STROKE_WIDTH),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
            )
            .withFilter(
                Expression.eq(Expression.get(ENDPOINT_ROLE_KEY), ENDPOINT_ROLE_END),
            ),
    )
    routeSource to endpointSource
}.getOrNull()

private fun endpointFeatures(path: List<GeoPoint>): FeatureCollection {
    val first = path.first()
    val last = path.last()
    val start = Feature.fromGeometry(
        Point.fromLngLat(first.longitude, first.latitude),
    ).apply { addStringProperty(ENDPOINT_ROLE_KEY, ENDPOINT_ROLE_START) }
    val end = Feature.fromGeometry(
        Point.fromLngLat(last.longitude, last.latitude),
    ).apply { addStringProperty(ENDPOINT_ROLE_KEY, ENDPOINT_ROLE_END) }
    return FeatureCollection.fromFeatures(listOf(start, end))
}

private fun routeArrowBitmap(color: Color): Bitmap {
    val bitmap = Bitmap.createBitmap(
        ARROW_BITMAP_SIZE,
        ARROW_BITMAP_SIZE,
        Bitmap.Config.ARGB_8888,
    )
    val canvas = AndroidCanvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        style = Paint.Style.STROKE
        strokeWidth = ARROW_STROKE_WIDTH
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val chevron = AndroidPath().apply {
        moveTo(12f, ARROW_BITMAP_SIZE * 0.62f)
        lineTo(ARROW_BITMAP_SIZE / 2f, ARROW_BITMAP_SIZE * 0.28f)
        lineTo(36f, ARROW_BITMAP_SIZE * 0.62f)
    }
    canvas.drawPath(chevron, paint)
    return bitmap
}

/**
 * Retícula `Canvas` offline: en modo compacto no intercepta gestos para no
 * robar el scroll del contenedor padre; en modo expandido permite arrastrar.
 */
@Composable
private fun OfflineTrackCanvas(
    path: List<GeoPoint>,
    loading: Boolean,
    expanded: Boolean,
    recenterTrigger: Int,
) {
    var pan by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(recenterTrigger) { pan = Offset.Zero }
    val outline = MaterialTheme.colorScheme.outlineVariant
    val grid = MaterialTheme.colorScheme.surfaceContainerHighest
    val route = MaterialTheme.colorScheme.primary
    val head = MaterialTheme.colorScheme.tertiary
    val offlineLabel = stringResource(
        if (loading) R.string.recorder_map_loading else R.string.recorder_map_offline,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .then(
                    if (expanded) {
                        Modifier.pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                pan += dragAmount
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            val step = size.minDimension / GRID_DIVISIONS
            var x = 0f
            while (x <= size.width) {
                drawLine(grid, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }

            if (path.size < 2) {
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(color = outline, radius = 10f, center = center)
                drawCircle(color = route, radius = 4f, center = center)
                return@Canvas
            }

            val projected = project(path, size.width, size.height)
            val shifted = projected.map { it + pan }
            val polyline = Path().apply {
                moveTo(shifted.first().x, shifted.first().y)
                shifted.drop(1).forEach { point -> lineTo(point.x, point.y) }
            }
            drawPath(
                path = polyline,
                color = route,
                style = Stroke(
                    width = 6f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )

            var index = DIRECTION_STEP_POINTS
            while (index < shifted.size - 1) {
                val previous = shifted[index - 1]
                val point = shifted[index]
                val angle = Math.toDegrees(
                    atan2(
                        (point.y - previous.y).toDouble(),
                        (point.x - previous.x).toDouble(),
                    ),
                ).toFloat() + TRIANGLE_BASE_ANGLE
                val triangle = Path().apply {
                    moveTo(point.x, point.y - DIRECTION_TRIANGLE_SIZE)
                    lineTo(point.x - DIRECTION_TRIANGLE_SIZE, point.y + DIRECTION_TRIANGLE_SIZE)
                    lineTo(point.x + DIRECTION_TRIANGLE_SIZE, point.y + DIRECTION_TRIANGLE_SIZE)
                    close()
                }
                rotate(degrees = angle, pivot = point) {
                    drawPath(path = triangle, color = route, style = Fill)
                }
                index += DIRECTION_STEP_POINTS
            }

            drawCircle(
                color = route,
                radius = DIRECTION_TRIANGLE_SIZE + 3f,
                center = shifted.first(),
                style = Stroke(width = 4f),
            )
            drawCircle(color = head, radius = 9f, center = shifted.last())
            drawCircle(color = Color.White, radius = 4f, center = shifted.last())
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .then(if (expanded) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier)
                .padding(Dimens.tightGap),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.recorder_map_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = offlineLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun project(
    path: List<GeoPoint>,
    width: Float,
    height: Float,
): List<Offset> {
    val minLat = path.minOf { it.latitude }
    val maxLat = path.maxOf { it.latitude }
    val minLng = path.minOf { it.longitude }
    val maxLng = path.maxOf { it.longitude }
    val meanLat = (minLat + maxLat) / 2.0
    val lngScale = cos(Math.toRadians(meanLat)).coerceAtLeast(0.2)
    val spanX = ((maxLng - minLng) * lngScale).coerceAtLeast(MIN_SPAN)
    val spanY = (maxLat - minLat).coerceAtLeast(MIN_SPAN)
    val padding = min(width, height) * MAP_PADDING_FRACTION
    val usableWidth = (width - padding * 2f).coerceAtLeast(1f)
    val usableHeight = (height - padding * 2f).coerceAtLeast(1f)
    val scale = min(usableWidth / spanX.toFloat(), usableHeight / spanY.toFloat())
    val centerX = width / 2f
    val centerY = height / 2f
    val midLng = (minLng + maxLng) / 2.0
    val midLat = (minLat + maxLat) / 2.0
    return path.map { point ->
        Offset(
            x = centerX + ((point.longitude - midLng) * lngScale * scale).toFloat(),
            y = centerY - ((point.latitude - midLat) * scale).toFloat(),
        )
    }
}

private val MAP_HEIGHT = 240.dp
private const val GRID_DIVISIONS = 8f
private const val MAP_PADDING_FRACTION = 0.12f
private const val MIN_SPAN = 0.0004
private const val LOAD_TIMEOUT_MILLIS = 6_000L
private const val FOLLOW_ZOOM = 15.5
private const val TILT_3D_DEGREES = 48.0
private const val CAMERA_ANIM_MILLIS = 380
private const val PANAMA_DEFAULT_LAT = 8.9824
private const val PANAMA_DEFAULT_LNG = -79.5199
private const val PANAMA_DEFAULT_ZOOM = 8.5
private const val TRACK_FIT_PADDING_PX = 96
private const val ROUTE_LINE_WIDTH = 4f
private const val ROUTE_SOURCE_ID = "panama-trip-route"
private const val ROUTE_LAYER_ID = "panama-trip-route-layer"
private const val ARROW_LAYER_ID = "panama-trip-arrow-layer"
private const val ARROW_IMAGE_ID = "route-arrow"
private const val ARROW_SPACING = 120f
private const val ARROW_ICON_SIZE = 0.4f
private const val ARROW_BITMAP_SIZE = 48
private const val ARROW_STROKE_WIDTH = 7f
private const val ENDPOINTS_SOURCE_ID = "panama-trip-endpoints"
private const val START_LAYER_ID = "panama-trip-start-layer"
private const val END_LAYER_ID = "panama-trip-end-layer"
private const val ENDPOINT_ROLE_KEY = "role"
private const val ENDPOINT_ROLE_START = "start"
private const val ENDPOINT_ROLE_END = "end"
private const val ENDPOINT_RADIUS = 6f
private const val ENDPOINT_STROKE_WIDTH = 2f
private const val DIRECTION_TRIANGLE_SIZE = 9f
private const val DIRECTION_STEP_POINTS = 14
private const val TRIANGLE_BASE_ANGLE = 90f

private val TRACK_START_COLOR = Color(BrandPalette.TrackStart)
private val TRACK_END_COLOR = Color(BrandPalette.TrackEnd)
