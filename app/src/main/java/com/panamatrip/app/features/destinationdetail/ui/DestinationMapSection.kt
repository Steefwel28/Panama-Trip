package com.panamatrip.app.features.destinationdetail.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.view.ViewTreeObserver
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.repository.ReferenceRoute
import com.panamatrip.app.domain.repository.ReferenceRouteStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.MapLibre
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

/**
 * Sección «Mapa del destino»: MapLibre con estacionamiento y atractivo,
 * polilíneas de rutas de referencia (punteadas) y verificadas por GPS
 * (sólidas), y modo de dibujo donde cada tap añade un punto. Si el estilo
 * no carga en 10 s o no hay red, se muestra un respaldo sólido con las
 * coordenadas y una línea esquemática, sin pantalla en blanco.
 */
@Composable
fun DestinationMapSection(
    destination: Destination,
    referenceRoutes: List<ReferenceRoute>,
    drawState: ReferenceDrawState,
    onDrawToggle: () -> Unit,
    onMapTap: (Double, Double) -> Unit,
    onUndoDrawPoint: () -> Unit,
    onSaveDrawRoute: (List<LatLng>) -> Unit,
    onCancelDrawing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberPanamaHaptics()
    var layer by rememberSaveable { mutableStateOf(DestinationMapLayer.STREET) }
    var engine by remember { mutableStateOf(DestinationMapEngine.CHECKING) }
    /** El `MapView` nace una sola vez y sobrevive a los cambios de estilo. */
    var composeRealMap by remember { mutableStateOf(false) }
    /** Intento vigente: un deferred fresco por cada estilo o reintento. */
    var styleAttempt by remember { mutableStateOf<CompletableDeferred<DestinationMapHandle>?>(null) }
    var retryAttempt by remember { mutableStateOf(0) }
    val parkingColor = MaterialTheme.colorScheme.primary
    val attractionColor = MaterialTheme.colorScheme.tertiary
    val verifiedColor = MaterialTheme.colorScheme.primary
    val referenceColor = MaterialTheme.colorScheme.tertiary

    // Timeout estricto por estilo: en la montaña no se cuelga la ficha.
    LaunchedEffect(layer, retryAttempt) {
        engine = DestinationMapEngine.CHECKING
        if (!isNetworkAvailable(context)) {
            engine = DestinationMapEngine.OFFLINE
            return@LaunchedEffect
        }
        composeRealMap = true
        val attempt = CompletableDeferred<DestinationMapHandle>()
        styleAttempt = attempt
        val loaded = withTimeoutOrNull(LOAD_TIMEOUT_MILLIS) { attempt.await() }
        engine = if (loaded == null) DestinationMapEngine.OFFLINE else DestinationMapEngine.READY
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(MAP_HEIGHT)
                .clip(RoundedCornerShape(Dimens.cardCorner)),
        ) {
            if (composeRealMap) {
                RealDestinationDetailMap(
                    layer = layer,
                    destination = destination,
                    referenceRoutes = referenceRoutes,
                    drawState = drawState,
                    parkingColor = parkingColor,
                    attractionColor = attractionColor,
                    verifiedColor = verifiedColor,
                    referenceColor = referenceColor,
                    visible = engine == DestinationMapEngine.READY,
                    onMapTap = { latitude, longitude ->
                        haptics.segment()
                        onMapTap(latitude, longitude)
                    },
                    onStyleReady = { loaded ->
                        // Un cambio tardío de un estilo anterior no interrumpe al actual.
                        if (loaded.layer == layer) {
                            styleAttempt?.complete(loaded)
                        }
                    },
                )
            }
            if (engine != DestinationMapEngine.READY) {
                DestinationMapFallback(
                    destination = destination,
                    loading = engine == DestinationMapEngine.CHECKING,
                    onRetry = { retryAttempt = retryAttempt + 1 },
                )
            }
            // Chips de estado del mapa: encapsulados con la superficie más
            // alta del tono; sin blur porque no hay imagen detrás (API 26+).
            if (engine == DestinationMapEngine.READY) {
                val drawing = drawState as? ReferenceDrawState.Drawing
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
                        .padding(Dimens.tightGap),
                )
                MapStatusChip(
                    text = stringResource(
                        if (layer == DestinationMapLayer.STREET) {
                            R.string.recorder_layer_street
                        } else {
                            R.string.recorder_layer_satellite
                        },
                    ),
                    icon = Icons.Rounded.Layers,
                    onClick = {
                        haptics.toggle(true)
                        layer = if (layer == DestinationMapLayer.STREET) {
                            DestinationMapLayer.SATELLITE
                        } else {
                            DestinationMapLayer.STREET
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(Dimens.tightGap),
                )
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
                            .padding(Dimens.tightGap),
                    )
                }
            }
        }

        // Leyenda de rutas: la referencia siempre declara que es aproximada.
        if (referenceRoutes.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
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

        // Controles del modo de dibujo: entran con spring tras activarse.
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

/** Cápsula sólida de estado sobre el mapa: elevación tonal, sin bordes. */
@Composable
private fun MapStatusChip(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(CHIP_CORNER),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            tonalElevation = Dimens.raisedElevation,
        ) {
            ChipRow(text = text, icon = icon)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(CHIP_CORNER),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            tonalElevation = Dimens.raisedElevation,
        ) {
            ChipRow(text = text, icon = icon)
        }
    }
}

@Composable
private fun ChipRow(
    text: String,
    icon: ImageVector?,
) {
    Row(
        modifier = Modifier.padding(horizontal = Dimens.itemGap, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(Dimens.iconSize),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

/** Respaldo sólido: coordenadas reales + línea esquemática + reintento. */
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
                // Línea esquemática parking → atractivo, punteada como la
                // polilínea de referencia que no pudimos descargar.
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

/** Motor del mapa de la ficha: real si la red carga el estilo a tiempo. */
private enum class DestinationMapEngine { CHECKING, READY, OFFLINE }

/** Capa base: vectorial libre de OpenFreeMap o satélite raster público. */
private enum class DestinationMapLayer(val styleJson: String) {
    STREET(OPENFREEMAP_STYLE_URL),
    SATELLITE(ESRI_SATELLITE_STYLE_JSON),
}

/** Fuentes actualizables que la UI repinta sin recargar el estilo. */
private data class DestinationMapHandle(
    val layer: DestinationMapLayer,
    val map: MapLibreMap,
    val markerSource: GeoJsonSource,
    val routesSource: GeoJsonSource,
    val drawSource: GeoJsonSource,
)

/**
 * `MapView` reutilizado entre estilos: mismo patrón que el mapa del
 * directorio. Instala marcadores y capas de rutas tras cada carga; el
 * centrado inicial encuadra parking + atractivo una sola vez.
 */
@Composable
private fun RealDestinationDetailMap(
    layer: DestinationMapLayer,
    destination: Destination,
    referenceRoutes: List<ReferenceRoute>,
    drawState: ReferenceDrawState,
    parkingColor: Color,
    attractionColor: Color,
    verifiedColor: Color,
    referenceColor: Color,
    visible: Boolean,
    onMapTap: (Double, Double) -> Unit,
    onStyleReady: (DestinationMapHandle) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var handle by remember { mutableStateOf<DestinationMapHandle?>(null) }
    var hasCentered by remember { mutableStateOf(false) }
    /** Encuadre en espera: el `MapView` aún no mide más que 0×0. */
    var pendingBounds by remember { mutableStateOf<LatLngBounds?>(null) }
    val drawingActive by rememberUpdatedState(drawState is ReferenceDrawState.Drawing)
    val currentOnMapTap by rememberUpdatedState(onMapTap)

    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (visible) 1f else 0f },
        factory = { ctx ->
            MapLibre.getInstance(ctx)
            MapView(ctx).also { view ->
                mapView = view
                view.getMapAsync { loaded -> map = loaded }
            }
        },
    )

    // Cada cambio de capa recarga el estilo sobre el mismo MapView.
    LaunchedEffect(map, layer, parkingColor, attractionColor, verifiedColor, referenceColor) {
        val activeMap = map ?: return@LaunchedEffect
        activeMap.setStyle(
            Style.Builder().fromJson(layer.styleJson),
        ) { loadedStyle ->
            val installed = installDestinationLayers(
                style = loadedStyle,
                parkingColor = parkingColor,
                attractionColor = attractionColor,
                verifiedColor = verifiedColor,
                referenceColor = referenceColor,
            )
            if (installed != null) {
                val installedHandle = DestinationMapHandle(
                    layer = layer,
                    map = activeMap,
                    markerSource = installed.first,
                    routesSource = installed.second,
                    drawSource = installed.third,
                )
                handle = installedHandle
                onStyleReady(installedHandle)
            }
        }
    }

    // Marcadores: estacionamiento + atractivo.
    LaunchedEffect(handle, destination.id) {
        handle?.markerSource?.setGeoJson(markerFeatures(destination))
    }

    // Rutas de referencia: REFERENCE punteada, GPS_VERIFIED sólida.
    LaunchedEffect(handle, referenceRoutes) {
        handle?.routesSource?.setGeoJson(referenceRouteFeatures(referenceRoutes))
    }

    // Trazo provisional del modo de dibujo.
    LaunchedEffect(handle, drawState) {
        handle?.drawSource?.setGeoJson(drawFeatures(drawState))
    }

    // Encuadre inicial único: después el usuario manda sobre la cámara. El
    // `MapView` puede cargar el estilo antes de medirse (0×0) y
    // `newLatLngBounds` con viewport vacío revienta en MapLibre, así que el
    // encuadre se pospone al primer layout con medidas reales.
    LaunchedEffect(handle, destination.id) {
        val activeMap = handle?.map ?: return@LaunchedEffect
        if (hasCentered) return@LaunchedEffect
        val bounds = LatLngBounds.Builder()
            .include(LatLng(destination.parking.latitude, destination.parking.longitude))
            .include(LatLng(destination.attraction.latitude, destination.attraction.longitude))
            .build()
        val view = mapView
        if (view != null && view.width > 0 && view.height > 0) {
            activeMap.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, CAMERA_PADDING_PX))
            hasCentered = true
        } else {
            pendingBounds = bounds
        }
    }

    // El encuadre pendiente se aplica en cuanto el view queda medido de verdad.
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

    // En modo de dibujo cada tap añade un punto; fuera de él, nada.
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
 * Instala sobre el estilo cargado: rutas sólidas (verificadas), rutas
 * punteadas (referencia), trazo provisional con vértices y los dos
 * marcadores del destino. Devuelve las fuentes o `null` si el estilo
 * no admitió las capas.
 */
private fun installDestinationLayers(
    style: Style,
    parkingColor: Color,
    attractionColor: Color,
    verifiedColor: Color,
    referenceColor: Color,
): Triple<GeoJsonSource, GeoJsonSource, GeoJsonSource>? = runCatching {
    val markerSource = GeoJsonSource(MARKER_SOURCE_ID)
    val routesSource = GeoJsonSource(ROUTES_SOURCE_ID)
    val drawSource = GeoJsonSource(DRAW_SOURCE_ID)
    style.addSource(markerSource)
    style.addSource(routesSource)
    style.addSource(drawSource)

    // GPS_VERIFIED: línea sólida.
    style.addLayer(
        LineLayer(ROUTE_VERIFIED_LAYER_ID, ROUTES_SOURCE_ID)
            .withProperties(
                PropertyFactory.lineColor(verifiedColor.toArgb()),
                PropertyFactory.lineWidth(ROUTE_VERIFIED_WIDTH),
            )
            .withFilter(
                Expression.eq(Expression.get(ROUTE_STATUS_KEY), STATUS_VERIFIED),
            ),
    )
    // REFERENCE: línea punteada.
    style.addLayer(
        LineLayer(ROUTE_REFERENCE_LAYER_ID, ROUTES_SOURCE_ID)
            .withProperties(
                PropertyFactory.lineColor(referenceColor.toArgb()),
                PropertyFactory.lineWidth(ROUTE_REFERENCE_WIDTH),
                PropertyFactory.lineDasharray(ROUTE_DASH_PATTERN),
            )
            .withFilter(
                Expression.eq(Expression.get(ROUTE_STATUS_KEY), STATUS_REFERENCE),
            ),
    )
    // Trazo provisional del dibujo: punteado + vértices visibles.
    style.addLayer(
        LineLayer(DRAW_LINE_LAYER_ID, DRAW_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(referenceColor.toArgb()),
            PropertyFactory.lineWidth(ROUTE_REFERENCE_WIDTH),
            PropertyFactory.lineDasharray(ROUTE_DASH_PATTERN),
        ),
    )
    style.addLayer(
        CircleLayer(DRAW_VERTEX_LAYER_ID, DRAW_SOURCE_ID).withProperties(
            PropertyFactory.circleColor(referenceColor.toArgb()),
            PropertyFactory.circleRadius(DRAW_VERTEX_RADIUS),
            PropertyFactory.circleStrokeWidth(MARKER_STROKE_WIDTH),
            PropertyFactory.circleStrokeColor(Color.White.toArgb()),
        ),
    )
    // Marcadores del destino encima de todo.
    style.addLayer(
        CircleLayer(PARKING_LAYER_ID, MARKER_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleColor(parkingColor.toArgb()),
                PropertyFactory.circleRadius(MARKER_RADIUS),
                PropertyFactory.circleStrokeWidth(MARKER_STROKE_WIDTH),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
            )
            .withFilter(
                Expression.eq(Expression.get(MARKER_KIND_KEY), KIND_PARKING),
            ),
    )
    style.addLayer(
        CircleLayer(ATTRACTION_LAYER_ID, MARKER_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleColor(attractionColor.toArgb()),
                PropertyFactory.circleRadius(MARKER_RADIUS),
                PropertyFactory.circleStrokeWidth(MARKER_STROKE_WIDTH),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
            )
            .withFilter(
                Expression.eq(Expression.get(MARKER_KIND_KEY), KIND_ATTRACTION),
            ),
    )
    Triple(markerSource, routesSource, drawSource)
}.getOrNull()

/** Marcadores del destino con la clase de cada uno como propiedad. */
private fun markerFeatures(destination: Destination): FeatureCollection = FeatureCollection.fromFeatures(
    listOf(
        Feature.fromGeometry(
            Point.fromLngLat(destination.parking.longitude, destination.parking.latitude),
        ).apply { addStringProperty(MARKER_KIND_KEY, KIND_PARKING) },
        Feature.fromGeometry(
            Point.fromLngLat(destination.attraction.longitude, destination.attraction.latitude),
        ).apply { addStringProperty(MARKER_KIND_KEY, KIND_ATTRACTION) },
    ),
)

/** Colección de rutas con su estado como propiedad para filtrar capas. */
private fun referenceRouteFeatures(routes: List<ReferenceRoute>): FeatureCollection = FeatureCollection.fromFeatures(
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

/** Trazo provisional: una polilínea y un vértice por punto. */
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

private fun isNetworkAvailable(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

private val MAP_HEIGHT = 320.dp
private val SCHEMATIC_LINE_HEIGHT = 56.dp
private val CHIP_CORNER = 20.dp
private const val MINIMUM_DRAW_POINTS = 2
private const val LOAD_TIMEOUT_MILLIS = 10_000L
private const val CAMERA_PADDING_PX = 96
private const val MARKER_RADIUS = 9f
private const val MARKER_STROKE_WIDTH = 2f
private const val DRAW_VERTEX_RADIUS = 5f
private const val ROUTE_VERIFIED_WIDTH = 5f
private const val ROUTE_REFERENCE_WIDTH = 4f
private val ROUTE_DASH_PATTERN = arrayOf(2f, 2f)
private const val MARKER_SOURCE_ID = "detail-markers"
private const val ROUTES_SOURCE_ID = "detail-routes"
private const val DRAW_SOURCE_ID = "detail-draw"
private const val ROUTE_VERIFIED_LAYER_ID = "detail-route-verified"
private const val ROUTE_REFERENCE_LAYER_ID = "detail-route-reference"
private const val DRAW_LINE_LAYER_ID = "detail-draw-line"
private const val DRAW_VERTEX_LAYER_ID = "detail-draw-vertex"
private const val PARKING_LAYER_ID = "detail-marker-parking"
private const val ATTRACTION_LAYER_ID = "detail-marker-attraction"
private const val ROUTE_STATUS_KEY = "routeStatus"
private const val STATUS_REFERENCE = "REFERENCE"
private const val STATUS_VERIFIED = "GPS_VERIFIED"
private const val MARKER_KIND_KEY = "kind"
private const val KIND_PARKING = "parking"
private const val KIND_ATTRACTION = "attraction"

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
