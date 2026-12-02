package com.panamatrip.app.features.trackrecorder.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.domain.model.GeoPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Motor del mapa en vivo: real si la red carga el estilo a tiempo; esquemático si no. */
private enum class LiveMapEngine { CHECKING, READY, OFFLINE }

/** Referencias mínimas para actualizar la polilínea sin ser dueño de los puntos. */
private data class RealMapHandle(
    val mapView: MapView,
    val map: MapLibreMap,
    val source: GeoJsonSource,
)

/**
 * Mapa vivo del grabador sobre el mapa real de Panamá (MapLibre + OpenFreeMap,
 * estilo vectorial libre). Respaldo offline automático: sin conexión o si el
 * estilo no carga en 4 s, la retícula `Canvas` toma el mando por el resto de
 * la sesión de grabación. La polilínea vive en el `StateFlow` del servicio,
 * así que ningún motor es dueño de los puntos y no se pierde un metro.
 */
@Composable
fun LiveTrackMap(
    path: List<GeoPoint>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var engine by remember { mutableStateOf(LiveMapEngine.CHECKING) }
    var realMap by remember { mutableStateOf<RealMapHandle?>(null) }
    val styleReady = remember { CompletableDeferred<RealMapHandle>() }
    val routeColor = MaterialTheme.colorScheme.primary

    LaunchedEffect(Unit) {
        if (!isNetworkAvailable(context)) {
            engine = LiveMapEngine.OFFLINE
            return@LaunchedEffect
        }
        // Timeout estricto: en la montaña no se cuelga el arranque por un estilo.
        val loaded = withTimeoutOrNull(LOAD_TIMEOUT_MILLIS) { styleReady.await() }
        if (loaded == null) {
            engine = LiveMapEngine.OFFLINE
        } else {
            realMap = loaded
            engine = LiveMapEngine.READY
        }
    }

    // La polilínea GPS se redibuja sobre el motor que esté vivo.
    LaunchedEffect(path, realMap) {
        val handle = realMap ?: return@LaunchedEffect
        if (path.isEmpty()) return@LaunchedEffect
        val line = LineString.fromLngLats(
            path.map { point -> Point.fromLngLat(point.longitude, point.latitude) },
        )
        handle.source.setGeoJson(Feature.fromGeometry(line))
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
            if (engine != LiveMapEngine.OFFLINE) {
                RealTrackMap(
                    routeColor = routeColor,
                    styleReady = styleReady,
                    visible = engine == LiveMapEngine.READY,
                )
            }
            if (engine != LiveMapEngine.READY) {
                OfflineTrackCanvas(
                    path = path,
                    loading = engine == LiveMapEngine.CHECKING,
                )
            }
        }
    }
}

/** MapView MapLibre con estilo OpenFreeMap; avisa por `styleReady` al cargar. */
@Composable
private fun RealTrackMap(
    routeColor: Color,
    styleReady: CompletableDeferred<RealMapHandle>,
    visible: Boolean,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapView by remember { mutableStateOf<MapView?>(null) }

    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (visible) 1f else 0f },
        factory = { ctx ->
            MapLibre.getInstance(ctx)
            MapView(ctx).also { view ->
                mapView = view
                view.getMapAsync { map ->
                    map.setStyle(
                        Style.Builder().fromUri(OPENFREEMAP_STYLE_URL),
                    ) { style ->
                        val source = GeoJsonSource(ROUTE_SOURCE_ID)
                        style.addSource(source)
                        style.addLayer(
                            LineLayer(ROUTE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                                PropertyFactory.lineColor(routeColor.toArgb()),
                                PropertyFactory.lineWidth(ROUTE_LINE_WIDTH),
                                PropertyFactory.lineCap("round"),
                            ),
                        )
                        styleReady.complete(RealMapHandle(view, map, source))
                    }
                }
            }
        },
    )

    DisposableEffect(mapView, lifecycleOwner) {
        val view = mapView
        val observer = object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                view?.onStart()
            }

            override fun onStop(owner: LifecycleOwner) {
                view?.onStop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            view?.onDestroy()
        }
    }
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
private const val GRID_DIVISIONS = 8f
private const val MAP_PADDING_FRACTION = 0.12f
private const val MIN_SPAN = 0.0004
private const val LOAD_TIMEOUT_MILLIS = 4_000L
private const val FOLLOW_ZOOM = 15.5
private const val ROUTE_LINE_WIDTH = 4f
private const val ROUTE_SOURCE_ID = "panama-trip-route"
private const val ROUTE_LAYER_ID = "panama-trip-route-layer"
private const val OPENFREEMAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
