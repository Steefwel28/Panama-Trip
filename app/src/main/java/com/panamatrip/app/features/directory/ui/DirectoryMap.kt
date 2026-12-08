package com.panamatrip.app.features.directory.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.labels.distanceFromYouLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.domain.geo.GeoBounds
import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.model.GeoPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

/**
 * Pestaña Mapa del directorio: MapLibre con pines de destinos, círculo de
 * radio ajustable y búsqueda por zona visible. Respaldo offline automático
 * con el mismo patrón del grabador: si el estilo no carga en 4 s se muestra
 * un aviso sólido y el usuario vuelve a la lista.
 */
@Composable
fun DirectoryMapContent(
    content: DirectoryUiState.Content,
    onRadiusChange: (Int) -> Unit,
    onEnableZone: (GeoBounds) -> Unit,
    onDisableZone: () -> Unit,
    onSelectPin: (String?) -> Unit,
    onOpenDestination: (String) -> Unit,
    onFallbackToList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedPin = content.pins.firstOrNull { it.destination.id == content.selectedPinId }
    Column(modifier = modifier.fillMaxSize()) {
        DirectoryRadiusRow(
            radiusKm = content.radiusKm,
            onRadiusChange = onRadiusChange,
            modifier = Modifier.padding(horizontal = Dimens.cardPadding, vertical = Dimens.tightGap),
        )
        DirectoryPinsMap(
            pins = content.pins,
            origin = content.origin,
            radiusKm = content.radiusKm,
            zoneActive = content.zoneSearchActive,
            selectedPinId = content.selectedPinId,
            onEnableZone = onEnableZone,
            onDisableZone = onDisableZone,
            onSelectPin = onSelectPin,
            onFallbackToList = onFallbackToList,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = Dimens.cardPadding),
        )
        AnimatedVisibility(
            visible = selectedPin != null,
            enter = expandVertically(PanamaMotion.spatial()) + fadeIn(PanamaMotion.spatial()),
            exit = shrinkVertically(PanamaMotion.spatial()) + fadeOut(PanamaMotion.spatial()),
            modifier = Modifier.padding(horizontal = Dimens.cardPadding, vertical = Dimens.tightGap),
        ) {
            selectedPin?.let { pin ->
                SelectedPinCard(
                    pin = pin,
                    onOpen = { onOpenDestination(pin.destination.id) },
                    onClose = { onSelectPin(null) },
                )
            }
        }
    }
}

/** Cápsulas compactas para elegir el radio del círculo del mapa. */
@Composable
private fun DirectoryRadiusRow(
    radiusKm: Int,
    onRadiusChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPanamaHaptics()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        Text(
            text = stringResource(R.string.directory_radius_label),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
            RADIUS_OPTIONS_KM.forEach { option ->
                val selected = option == radiusKm
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.96f,
                    animationSpec = PanamaMotion.bouncy(),
                    label = "radiusPillScale",
                )
                FilterChip(
                    selected = selected,
                    onClick = {
                        haptics.toggle(!selected)
                        onRadiusChange(option)
                    },
                    label = { Text(stringResource(R.string.directory_radius_km, option)) },
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
                )
            }
        }
    }
}

/**
 * Mapa del directorio: el `MapView` nace una sola vez y sobrevive a los
 * cambios de estilo. Tocar un pin lo selecciona (no navega); el botón de zona
 * lee el viewport y jamás mueve la cámara.
 */
@Composable
private fun DirectoryPinsMap(
    pins: List<DirectoryMapPin>,
    origin: GeoPoint,
    radiusKm: Int,
    zoneActive: Boolean,
    selectedPinId: String?,
    onEnableZone: (GeoBounds) -> Unit,
    onDisableZone: () -> Unit,
    onSelectPin: (String?) -> Unit,
    onFallbackToList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberPanamaHaptics()
    var layer by rememberSaveable { mutableStateOf(DirectoryMapLayer.STREET) }
    var engine by remember { mutableStateOf(DirectoryMapEngine.CHECKING) }
    var handle by remember { mutableStateOf<DirectoryMapHandle?>(null) }
    /** El `MapView` nace una sola vez y sobrevive a los cambios de estilo. */
    var composeRealMap by remember { mutableStateOf(false) }
    /** Intento vigente: un deferred fresco por cada estilo elegido. */
    var styleAttempt by remember { mutableStateOf<CompletableDeferred<DirectoryMapHandle>?>(null) }
    val pinColor = MaterialTheme.colorScheme.primary
    val fadedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val userColor = MaterialTheme.colorScheme.tertiary

    // Timeout estricto por estilo: en la montaña no se cuelga el arranque.
    LaunchedEffect(layer) {
        engine = DirectoryMapEngine.CHECKING
        if (!isNetworkAvailable(context)) {
            engine = DirectoryMapEngine.OFFLINE
            return@LaunchedEffect
        }
        composeRealMap = true
        val attempt = CompletableDeferred<DirectoryMapHandle>()
        styleAttempt = attempt
        val loaded = withTimeoutOrNull(LOAD_TIMEOUT_MILLIS) { attempt.await() }
        handle = loaded
        engine = if (loaded == null) DirectoryMapEngine.OFFLINE else DirectoryMapEngine.READY
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.cardCorner)),
    ) {
        if (composeRealMap) {
            RealDirectoryMap(
                layer = layer,
                origin = origin,
                radiusKm = radiusKm,
                pins = pins,
                selectedPinId = selectedPinId,
                pinColor = pinColor,
                fadedColor = fadedColor,
                userColor = userColor,
                visible = engine == DirectoryMapEngine.READY,
                onPinTap = { destinationId ->
                    if (destinationId != null) haptics.segment()
                    onSelectPin(destinationId)
                },
                onStyleReady = { loaded ->
                    // Un cambio tardío de un estilo anterior no interrumpe al actual.
                    if (loaded.layer == layer) {
                        styleAttempt?.complete(loaded)
                        handle = loaded
                    }
                },
            )
        }
        if (engine != DirectoryMapEngine.READY) {
            DirectoryMapFallback(
                loading = engine == DirectoryMapEngine.CHECKING,
                onFallbackToList = onFallbackToList,
            )
        }
        if (engine == DirectoryMapEngine.READY) {
            val currentHandle = handle
            DirectoryZoneChip(
                active = zoneActive,
                onClick = {
                    if (zoneActive || currentHandle == null) {
                        haptics.toggle(false)
                        onDisableZone()
                    } else {
                        val bounds = currentHandle.map.projection.visibleRegion.latLngBounds
                        haptics.toggle(true)
                        onEnableZone(
                            GeoBounds(
                                southWest = GeoPoint(
                                    bounds.southWest.latitude,
                                    bounds.southWest.longitude,
                                ),
                                northEast = GeoPoint(
                                    bounds.northEast.latitude,
                                    bounds.northEast.longitude,
                                ),
                            ),
                        )
                    }
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )
            MapLayerButton(
                onClick = {
                    haptics.toggle(true)
                    layer = if (layer == DirectoryMapLayer.STREET) {
                        DirectoryMapLayer.SATELLITE
                    } else {
                        DirectoryMapLayer.STREET
                    }
                },
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
    }
}

/** Botón compacto de capas base sobre la esquina superior-end del mapa. */
@Composable
private fun MapLayerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = modifier
            .padding(Dimens.tightGap)
            .size(Dimens.minimumTouchTarget),
    ) {
        Icon(
            imageVector = Icons.Rounded.Layers,
            contentDescription = stringResource(R.string.recorder_layer_toggle),
            modifier = Modifier.size(Dimens.iconSize),
        )
    }
}

/** Cápsula flotante de búsqueda por zona visible; nunca re-centra la cámara. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DirectoryZoneChip(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.padding(Dimens.tightGap),
        shape = RoundedCornerShape(ZONE_CHIP_CORNER),
        color = if (active) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        tonalElevation = Dimens.tonalElevation,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.itemGap, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Icon(
                imageVector = Icons.Rounded.MyLocation,
                contentDescription = null,
                modifier = Modifier.size(Dimens.iconSize),
            )
            Text(
                text = stringResource(
                    if (active) {
                        R.string.directory_search_zone_active
                    } else {
                        R.string.directory_search_zone
                    },
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

/** Tarjeta compacta del pin seleccionado, anclada bajo el mapa. */
@Composable
private fun SelectedPinCard(
    pin: DirectoryMapPin,
    onOpen: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(Dimens.innerCorner),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = Dimens.raisedElevation,
    ) {
        Row(
            modifier = Modifier.padding(Dimens.itemGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pin.destination.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = distanceFromYouLabel(pin.distanceMeters),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(onClick = onOpen) {
                Text(text = stringResource(R.string.directory_view_detail))
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.directory_deselect_pin),
                    modifier = Modifier.size(Dimens.iconSize),
                )
            }
        }
    }
}

/** Aviso sólido mientras carga el estilo y respaldo cuando no hay conexión. */
@Composable
private fun DirectoryMapFallback(
    loading: Boolean,
    onFallbackToList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        if (loading) {
            Box(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = stringResource(R.string.directory_map_loading),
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
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.directory_map_offline_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.directory_map_offline_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(onClick = onFallbackToList) {
                    Text(text = stringResource(R.string.directory_back_to_list))
                }
            }
        }
    }
}

/** Motor del mapa del directorio: real si la red carga el estilo a tiempo. */
private enum class DirectoryMapEngine { CHECKING, READY, OFFLINE }

/** Capa base del mapa del directorio: vectorial libre o satelital raster. */
private enum class DirectoryMapLayer(val styleJson: String) {
    STREET(OPENFREEMAP_STYLE_URL),
    SATELLITE(ESRI_SATELLITE_STYLE_JSON),
}

/** Referencias mínimas para actualizar pines, radio y ubicación del usuario. */
private data class DirectoryMapHandle(
    val layer: DirectoryMapLayer,
    val map: MapLibreMap,
    val pinsSource: GeoJsonSource,
    val radiusSource: GeoJsonSource,
    val userSource: GeoJsonSource,
)

/**
 * `MapView` MapLibre reutilizado entre estilos: el `AndroidView` se crea una
 * vez y cada capa base se aplica con `setStyle` sobre el mismo mapa. Tras cada
 * carga reinstala pines, círculo de radio y marcador de ubicación.
 */
@Composable
private fun RealDirectoryMap(
    layer: DirectoryMapLayer,
    origin: GeoPoint,
    radiusKm: Int,
    pins: List<DirectoryMapPin>,
    selectedPinId: String?,
    pinColor: Color,
    fadedColor: Color,
    userColor: Color,
    visible: Boolean,
    onPinTap: (String?) -> Unit,
    onStyleReady: (DirectoryMapHandle) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var handle by remember { mutableStateOf<DirectoryMapHandle?>(null) }
    var hasCentered by remember { mutableStateOf(false) }
    val currentOnPinTap by rememberUpdatedState(onPinTap)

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

    // Cada cambio de capa base recarga el estilo en el mismo MapView; al
    // terminar reinstala las capas y avisa a la pantalla con el handle nuevo.
    LaunchedEffect(map, layer, pinColor, fadedColor, userColor) {
        val activeMap = map ?: return@LaunchedEffect
        activeMap.setStyle(
            Style.Builder().fromJson(layer.styleJson),
        ) { loadedStyle ->
            val installed = installDirectoryLayers(loadedStyle, pinColor, fadedColor, userColor)
            if (installed != null) {
                val installedHandle = DirectoryMapHandle(
                    layer = layer,
                    map = activeMap,
                    pinsSource = installed.first,
                    radiusSource = installed.second,
                    userSource = installed.third,
                )
                handle = installedHandle
                onStyleReady(installedHandle)
            }
        }
    }

    // Los pines se redibujan sobre el estilo que esté vivo; la selección viaja
    // como propiedad del feature para que el anillo resaltado se actualice.
    LaunchedEffect(handle, pins, selectedPinId) {
        handle?.pinsSource?.setGeoJson(pinFeatures(pins, selectedPinId))
    }

    // El círculo de radio y el marcador de origen se recalculan al cambiar el
    // radio o la ubicación, sin tocar la cámara.
    LaunchedEffect(handle, origin, radiusKm) {
        val activeHandle = handle ?: return@LaunchedEffect
        val vertices = GeoCalculator.circularArea(origin, radiusKm * METERS_PER_KM)
            .map { vertex -> Point.fromLngLat(vertex.longitude, vertex.latitude) }
        val polygon = Polygon.fromLngLats(listOf(vertices))
        activeHandle.radiusSource.setGeoJson(Feature.fromGeometry(polygon))
        activeHandle.userSource.setGeoJson(userFeature(origin))
    }

    // Centrado inicial único: después el usuario manda sobre la cámara.
    LaunchedEffect(handle, origin) {
        val activeMap = handle?.map ?: return@LaunchedEffect
        if (!hasCentered) {
            activeMap.moveCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(origin.latitude, origin.longitude),
                    INITIAL_ZOOM,
                ),
            )
            hasCentered = true
        }
    }

    // Tocar un pin lo selecciona leyendo las capas de símbolos renderizadas.
    DisposableEffect(map) {
        val activeMap = map
        if (activeMap == null) {
            onDispose { }
        } else {
            val listener = org.maplibre.android.maps.MapLibreMap.OnMapClickListener { latLng ->
                val screenPoint = activeMap.projection.toScreenLocation(latLng)
                val hit = activeMap.queryRenderedFeatures(
                    screenPoint,
                    PIN_IN_LAYER_ID,
                    PIN_OUT_LAYER_ID,
                ).firstOrNull()
                currentOnPinTap(hit?.getStringProperty(PIN_ID_KEY))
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
 * Instala sobre un estilo recién cargado: relleno y borde del círculo de
 * radio, pines activos (dentro del área), pines tenues (fuera), anillo de
 * selección y marcador del usuario. Devuelve las fuentes que la UI
 * actualizará, o `null` si el estilo no admitió las capas.
 */
private fun installDirectoryLayers(
    style: Style,
    pinColor: Color,
    fadedColor: Color,
    userColor: Color,
): Triple<GeoJsonSource, GeoJsonSource, GeoJsonSource>? = runCatching {
    val pinsSource = GeoJsonSource(PINS_SOURCE_ID)
    val radiusSource = GeoJsonSource(RADIUS_SOURCE_ID)
    val userSource = GeoJsonSource(USER_SOURCE_ID)
    style.addSource(pinsSource)
    style.addSource(radiusSource)
    style.addSource(userSource)

    // El relleno del radio va debajo de todo lo demás.
    style.addLayer(
        FillLayer(RADIUS_FILL_LAYER_ID, RADIUS_SOURCE_ID).withProperties(
            PropertyFactory.fillColor(pinColor.toArgb()),
            PropertyFactory.fillOpacity(RADIUS_FILL_OPACITY),
        ),
    )
    style.addLayer(
        LineLayer(RADIUS_LINE_LAYER_ID, RADIUS_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(pinColor.toArgb()),
            PropertyFactory.lineWidth(RADIUS_LINE_WIDTH),
            PropertyFactory.lineOpacity(RADIUS_LINE_OPACITY),
        ),
    )
    // Anillo de selección, debajo del pin que resalta.
    style.addLayer(
        CircleLayer(PIN_SELECTED_LAYER_ID, PINS_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleColor(pinColor.toArgb()),
                PropertyFactory.circleRadius(PIN_SELECTED_RADIUS),
                PropertyFactory.circleOpacity(PIN_SELECTED_OPACITY),
            )
            .withFilter(
                Expression.eq(Expression.get(PIN_SELECTED_KEY), PIN_SELECTED_YES),
            ),
    )
    style.addLayer(
        CircleLayer(PIN_IN_LAYER_ID, PINS_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleColor(pinColor.toArgb()),
                PropertyFactory.circleRadius(PIN_RADIUS),
                PropertyFactory.circleStrokeWidth(PIN_STROKE_WIDTH),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
            )
            .withFilter(
                Expression.eq(Expression.get(PIN_PRESENCE_KEY), PIN_PRESENCE_IN),
            ),
    )
    style.addLayer(
        CircleLayer(PIN_OUT_LAYER_ID, PINS_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleColor(fadedColor.toArgb()),
                PropertyFactory.circleRadius(PIN_RADIUS),
                PropertyFactory.circleOpacity(PIN_FADED_OPACITY),
                PropertyFactory.circleStrokeWidth(PIN_STROKE_WIDTH),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
            )
            .withFilter(
                Expression.neq(Expression.get(PIN_PRESENCE_KEY), PIN_PRESENCE_IN),
            ),
    )
    style.addLayer(
        CircleLayer(USER_LAYER_ID, USER_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleColor(userColor.toArgb()),
                PropertyFactory.circleRadius(USER_RADIUS),
                PropertyFactory.circleStrokeWidth(PIN_STROKE_WIDTH),
                PropertyFactory.circleStrokeColor(Color.White.toArgb()),
            ),
    )
    Triple(pinsSource, radiusSource, userSource)
}.getOrNull()

/** Colección de features de pines con propiedades de presencia y selección. */
private fun pinFeatures(
    pins: List<DirectoryMapPin>,
    selectedPinId: String?,
): FeatureCollection = FeatureCollection.fromFeatures(
    pins.map { pin ->
        Feature.fromGeometry(
            Point.fromLngLat(
                pin.destination.parking.longitude,
                pin.destination.parking.latitude,
            ),
        ).apply {
            addStringProperty(PIN_ID_KEY, pin.destination.id)
            addStringProperty(
                PIN_PRESENCE_KEY,
                if (pin.inArea) PIN_PRESENCE_IN else PIN_PRESENCE_OUT,
            )
            addStringProperty(
                PIN_SELECTED_KEY,
                if (pin.destination.id == selectedPinId) PIN_SELECTED_YES else PIN_SELECTED_NO,
            )
        }
    },
)

/** Feature único del origen (ubicación del usuario o respaldo guardado). */
private fun userFeature(origin: GeoPoint): Feature =
    Feature.fromGeometry(Point.fromLngLat(origin.longitude, origin.latitude))

private fun isNetworkAvailable(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

private val RADIUS_OPTIONS_KM = listOf(5, 10, 25, 50, 100)
private val ZONE_CHIP_CORNER = 20.dp
private const val METERS_PER_KM = 1_000
private const val LOAD_TIMEOUT_MILLIS = 4_000L
private const val INITIAL_ZOOM = 10.5
private const val RADIUS_FILL_OPACITY = 0.12f
private const val RADIUS_LINE_WIDTH = 2f
private const val RADIUS_LINE_OPACITY = 0.5f
private const val PIN_RADIUS = 7f
private const val PIN_STROKE_WIDTH = 2f
private const val PIN_FADED_OPACITY = 0.45f
private const val PIN_SELECTED_RADIUS = 14f
private const val PIN_SELECTED_OPACITY = 0.35f
private const val USER_RADIUS = 8f
private const val PINS_SOURCE_ID = "directory-pins"
private const val RADIUS_SOURCE_ID = "directory-radius"
private const val USER_SOURCE_ID = "directory-user"
private const val RADIUS_FILL_LAYER_ID = "directory-radius-fill"
private const val RADIUS_LINE_LAYER_ID = "directory-radius-line"
private const val PIN_SELECTED_LAYER_ID = "directory-pin-selected"
private const val PIN_IN_LAYER_ID = "directory-pin-in"
private const val PIN_OUT_LAYER_ID = "directory-pin-out"
private const val USER_LAYER_ID = "directory-user-layer"
private const val PIN_ID_KEY = "destinationId"
private const val PIN_PRESENCE_KEY = "presence"
private const val PIN_PRESENCE_IN = "in"
private const val PIN_PRESENCE_OUT = "out"
private const val PIN_SELECTED_KEY = "selected"
private const val PIN_SELECTED_YES = "yes"
private const val PIN_SELECTED_NO = "no"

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
