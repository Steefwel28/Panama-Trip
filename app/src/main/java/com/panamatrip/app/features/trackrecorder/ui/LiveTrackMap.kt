package com.panamatrip.app.features.trackrecorder.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.view.ViewTreeObserver
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.ui.BindMapViewLifecycle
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
 * Capa base del mapa en vivo. Dos estilos completos: vectorial libre de
 * OpenFreeMap y satelital raster de Esri sin API key. Cada uno carga con su
 * propio timeout de 4 s; si falla, el respaldo `Canvas` toma el mando.
 */
private enum class LiveMapLayer(val styleSpec: String, val labelRes: Int) {
    STREET(OPENFREEMAP_LIBERTY_STYLE_URL, R.string.recorder_layer_street),
    SATELLITE(ESRI_SATELLITE_STYLE_JSON, R.string.recorder_layer_satellite),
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
 * Mapa vivo del grabador sobre el mapa real de Panamá (MapLibre + OpenFreeMap
 * o teselas satelitales de Esri). Respaldo offline automático: sin conexión o
 * si el estilo elegido no carga en 4 s, la retícula `Canvas` toma el mando
 * mientras ese estilo sigue intentando en el mismo `MapView`. Cuando
 * [fitFullPath] es `true`, encuadra la ruta completa (ideal para detalle de
 * pistas guardadas).
 */
@Composable
fun LiveTrackMap(
    path: List<GeoPoint>,
    modifier: Modifier = Modifier,
    fitFullPath: Boolean = false,
) {
    val context = LocalContext.current
    val haptics = rememberPanamaHaptics()
    var layer by rememberSaveable { mutableStateOf(LiveMapLayer.STREET) }
    var engine by remember { mutableStateOf(LiveMapEngine.CHECKING) }
    var realMap by remember { mutableStateOf<RealMapHandle?>(null) }
    /** El `MapView` nace una sola vez y sobrevive a los cambios de estilo. */
    var composeRealMap by remember { mutableStateOf(false) }
    /** Intento vigente: un deferred fresco por cada estilo elegido. */
    var styleAttempt by remember { mutableStateOf<CompletableDeferred<RealMapHandle>?>(null) }
    var pendingBounds by remember { mutableStateOf<LatLngBounds?>(null) }
    val routeColor = MaterialTheme.colorScheme.primary

    // Timeout estricto por estilo: en la montaña no se cuelga el arranque.
    LaunchedEffect(layer) {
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
        } else if (realMap?.layer == layer) {
            engine = LiveMapEngine.READY
        } else {
            engine = LiveMapEngine.OFFLINE
        }
    }

    // Encuadra límites diferidos cuando el MapView alcanza dimensiones reales.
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

    // La polilínea GPS y sus extremos se redibujan sobre el estilo que esté vivo.
    LaunchedEffect(path, realMap, fitFullPath) {
        val handle = realMap ?: return@LaunchedEffect
        if (path.isEmpty()) {
            handle.map.moveCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(PANAMA_DEFAULT_LAT, PANAMA_DEFAULT_LNG),
                    PANAMA_DEFAULT_ZOOM,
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
        handle.map.moveCamera(
            CameraUpdateFactory.newLatLngZoom(
                LatLng(last.latitude, last.longitude),
                FOLLOW_ZOOM,
            ),
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(MAP_HEIGHT)
                .clip(RoundedCornerShape(Dimens.cardCorner)),
        ) {
            if (composeRealMap) {
                RealTrackMap(
                    layer = layer,
                    routeColor = routeColor,
                    visible = engine == LiveMapEngine.READY,
                    onStyleReady = { handle ->
                        // Incluso si llegó tras el timeout, activar el mapa real.
                        if (handle.layer == layer) {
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
                )
            }
            MapLayerToggle(
                layer = layer,
                onToggle = {
                    haptics.toggle(true)
                    layer = if (layer == LiveMapLayer.STREET) {
                        LiveMapLayer.SATELLITE
                    } else {
                        LiveMapLayer.STREET
                    }
                },
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
    }
}

/** Botón compacto de capas sobre la esquina superior-end de la tarjeta. */
@Composable
private fun MapLayerToggle(
    layer: LiveMapLayer,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(
        targetValue = if (layer == LiveMapLayer.SATELLITE) LAYER_ICON_ROTATION else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "layerIcon",
    )
    FilledIconButton(
        onClick = onToggle,
        modifier = modifier
            .padding(Dimens.tightGap)
            .size(MAP_BUTTON_SIZE),
    ) {
        Icon(
            imageVector = Icons.Rounded.Layers,
            contentDescription = stringResource(R.string.recorder_layer_toggle) +
                " " + stringResource(R.string.separator_dot) + " " +
                stringResource(layer.labelRes),
            modifier = Modifier.rotate(rotation),
        )
    }
}

/**
 * `MapView` MapLibre reutilizado entre estilos: el `AndroidView` se crea una
 * vez y cada capa base se aplica con `setStyle` sobre el mismo mapa, sin
 * recrear la vista. Tras cada carga reinstala la ruta, las flechas de sentido
 * y los extremos; avisa por `onStyleReady` al terminar.
 */
@Composable
private fun RealTrackMap(
    layer: LiveMapLayer,
    routeColor: Color,
    visible: Boolean,
    onStyleReady: (RealMapHandle) -> Unit,
) {
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    val currentColor by rememberUpdatedState(routeColor)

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

    // Cada cambio de capa base recarga el estilo en el mismo MapView usando
    // fromUri para URLs de OpenFreeMap y fromJson para JSON satelital.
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

/**
 * Instala sobre un estilo recién cargado: polilínea de ruta, flechas de
 * sentido (símbolo alineado a la línea) y círculos de inicio/fin. Devuelve
 * las fuentes que la UI actualizará en cada punto aceptado, o `null` si el
 * estilo no admitió las capas.
 */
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

/** Par de extremos del recorrido: primer punto (inicio) y último (fin). */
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

/** Chevron pequeño pintado en código, rotado por MapLibre a lo largo de la línea. */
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
 * Retícula `Canvas` que funciona sin red ni teselas externas: es el respaldo
 * automático offline y también la vista previa mientras carga el estilo real.
 */
@Composable
private fun OfflineTrackCanvas(
    path: List<GeoPoint>,
    loading: Boolean,
) {
    var pan by remember { mutableStateOf(Offset.Zero) }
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
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        pan += dragAmount
                    }
                },
        ) {
            // Retícula offline: legible sin conexión y sin teselas.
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

            // Triángulos de sentido cada N puntos: silueta ancha sobre la línea.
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

            // Inicio: anillo hueco, distinto del punto de cabeza sólido.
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

        FilledIconButton(
            onClick = { pan = Offset.Zero },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(Dimens.tightGap)
                .size(Dimens.minimumTouchTarget),
        ) {
            Icon(
                imageVector = PanamaIcons.Compass,
                contentDescription = stringResource(R.string.recorder_map_recenter),
            )
        }
    }
}

/** Proyección equirectangular suficiente para un recorrido de senderismo. */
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

private fun isNetworkAvailable(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

private val MAP_HEIGHT = 240.dp
private val MAP_BUTTON_SIZE = 40.dp
private const val GRID_DIVISIONS = 8f
private const val MAP_PADDING_FRACTION = 0.12f
private const val MIN_SPAN = 0.0004
private const val LOAD_TIMEOUT_MILLIS = 6_000L
private const val FOLLOW_ZOOM = 15.5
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
private const val LAYER_ICON_ROTATION = 180f

/** Extremo de inicio en verde y de fin en rojo, con contorno blanco. */
private val TRACK_START_COLOR = Color(0xFF2E7D32)
private val TRACK_END_COLOR = Color(0xFFC62828)
private const val OPENFREEMAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

/** Estilo satelital raster: teselas públicas de Esri World Imagery, sin API key. */
private const val ESRI_SATELLITE_STYLE_JSON = """{
  "version": 8,
  "name": "Esri World Imagery",
  "sources": {
    "esri-imagery": {
      "type": "raster",
      "tiles": [
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
      ],
      "tileSize": 256,
      "attribution": "Esri"
    }
  },
  "layers": [
    { "id": "esri-imagery-layer", "type": "raster", "source": "esri-imagery" }
  ]
}"""
