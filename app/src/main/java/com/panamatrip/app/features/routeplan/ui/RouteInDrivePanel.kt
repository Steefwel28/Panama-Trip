package com.panamatrip.app.features.routeplan.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.PrimaryActionButton
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.LocalReducedMotion
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.core.designsystem.theme.ThemeAwareDivider
import com.panamatrip.app.core.ui.BindMapViewLifecycle
import com.panamatrip.app.core.ui.ESRI_SATELLITE_STYLE_JSON
import com.panamatrip.app.core.ui.OPENFREEMAP_LIBERTY_STYLE_URL
import com.panamatrip.app.core.ui.createTextureMapView
import com.panamatrip.app.core.ui.isMapNetworkAvailable
import com.panamatrip.app.core.ui.mapLibreStyleBuilder
import com.panamatrip.app.domain.geo.GeoCalculator
import com.panamatrip.app.domain.logistics.PanamaPlaceCatalog
import com.panamatrip.app.domain.logistics.RoutePlaceOption
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/**
 * Dos campos apilados y editables estilo inDrive:
 * - Origen (etiqueta limpia «Mi ubicación actual» con respaldo seguro o lugar elegido)
 * - Destino / Parking
 */
@Composable
internal fun RouteEndpointsCard(
    originMode: OriginMode,
    originLabel: String?,
    originPoint: GeoPoint,
    isLocatingOrigin: Boolean,
    destinationName: String?,
    customParkingLabel: String?,
    onEditOrigin: () -> Unit,
    onEditDestination: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPanamaHaptics()
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val connectorColor = MaterialTheme.colorScheme.outlineVariant

    val resolvedOriginTitle = when {
        originMode == OriginMode.CURRENT_LOCATION -> stringResource(R.string.route_origin_current_clean)
        !originLabel.isNullOrBlank() -> originLabel
        else -> stringResource(R.string.route_origin_saved_clean)
    }
    val resolvedOriginSubtitle = when {
        isLocatingOrigin -> stringResource(R.string.route_origin_locating)
        originMode == OriginMode.CURRENT_LOCATION -> null
        else -> originPoint.formatted
    }

    val resolvedDestinationTitle = destinationName
        ?: stringResource(R.string.route_destination_placeholder)
    val resolvedDestinationSubtitle = when {
        destinationName == null -> stringResource(R.string.route_destination_placeholder_sub)
        !customParkingLabel.isNullOrBlank() -> stringResource(
            R.string.route_parking_custom_subtitle,
            customParkingLabel,
        )
        else -> stringResource(R.string.route_parking_field_subtitle)
    }

    ThemeAwareCard(
        modifier = modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.itemGap, vertical = Dimens.tightGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            // Conector vertical estilo inDrive: punto origen → línea punteada → punto destino.
            Canvas(
                modifier = Modifier
                    .width(16.dp)
                    .height(84.dp),
            ) {
                val centerX = size.width / 2f
                val topY = 16.dp.toPx()
                val bottomY = size.height - 16.dp.toPx()
                drawLine(
                    color = connectorColor,
                    start = Offset(centerX, topY + 8.dp.toPx()),
                    end = Offset(centerX, bottomY - 8.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                )
                drawCircle(
                    color = primaryColor,
                    radius = 6.dp.toPx(),
                    center = Offset(centerX, topY),
                )
                drawCircle(
                    color = Color.White,
                    radius = 2.5.dp.toPx(),
                    center = Offset(centerX, topY),
                )
                drawCircle(
                    color = tertiaryColor,
                    radius = 6.dp.toPx(),
                    center = Offset(centerX, bottomY),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                EndpointFieldRow(
                    eyebrow = stringResource(R.string.route_field_origin_label),
                    value = resolvedOriginTitle,
                    subtitle = resolvedOriginSubtitle,
                    isPlaceholder = false,
                    onClick = {
                        haptics.segment()
                        onEditOrigin()
                    },
                )
                ThemeAwareDivider(modifier = Modifier.padding(vertical = 2.dp))
                EndpointFieldRow(
                    eyebrow = stringResource(R.string.route_field_destination_label),
                    value = resolvedDestinationTitle,
                    subtitle = resolvedDestinationSubtitle,
                    isPlaceholder = destinationName == null,
                    onClick = {
                        haptics.segment()
                        onEditDestination()
                    },
                )
            }
        }
    }
}

@Composable
private fun EndpointFieldRow(
    eyebrow: String,
    value: String,
    subtitle: String?,
    isPlaceholder: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minimumTouchTarget)
            .clip(RoundedCornerShape(Dimens.innerCorner))
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.tightGap, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = if (isPlaceholder) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.EditLocationAlt,
            contentDescription = eyebrow,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Hoja de selección estilo inDrive al tocar Origen o Destino/Parking:
 * búsqueda instantánea, «Mi ubicación actual», «Elegir en el mapa»,
 * favoritos guardados y recientes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RouteEndpointPickerSheet(
    field: RouteEndpointField,
    originPoint: GeoPoint,
    destinations: List<Destination>,
    favoritePlaces: List<RoutePlaceOption>,
    recentPlaces: List<RoutePlaceOption>,
    onUseCurrentLocation: () -> Unit,
    onOpenMapPicker: () -> Unit,
    onSelectOption: (RoutePlaceOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberPanamaHaptics()
    var query by rememberSaveable(field.name) { mutableStateOf("") }

    val favoriteIds = remember(favoritePlaces) {
        favoritePlaces.mapNotNull { it.destinationId }.toSet()
    }
    val recentIds = remember(recentPlaces) {
        recentPlaces.mapNotNull { it.destinationId }.toSet()
    }
    val filteredOptions = remember(query, destinations, field, originPoint, favoriteIds, recentIds) {
        PanamaPlaceCatalog.filterOptions(
            query = query,
            destinations = destinations,
            includeHubs = field == RouteEndpointField.ORIGIN,
            referenceOrigin = originPoint,
            favoriteIds = favoriteIds,
            recentIds = recentIds,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .imePadding()
                .padding(horizontal = Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(
                    if (field == RouteEndpointField.ORIGIN) {
                        R.string.route_pick_sheet_origin_title
                    } else {
                        R.string.route_pick_sheet_destination_title
                    },
                ),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        text = stringResource(
                            if (field == RouteEndpointField.ORIGIN) {
                                R.string.route_pick_sheet_origin_hint
                            } else {
                                R.string.route_pick_sheet_destination_hint
                            },
                        ),
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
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

            // Accesos directos: «Mi ubicación actual» (si es Origen) + «Elegir en el mapa».
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                if (field == RouteEndpointField.ORIGIN) {
                    FilledTonalButton(
                        onClick = {
                            haptics.confirm()
                            onUseCurrentLocation()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                        shape = RoundedCornerShape(Dimens.innerCorner),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.route_origin_current_clean),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                FilledTonalButton(
                    onClick = {
                        haptics.segment()
                        onOpenMapPicker()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                    shape = RoundedCornerShape(Dimens.innerCorner),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Place,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.route_pick_on_map),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = Dimens.sectionGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                if (query.isBlank() && favoritePlaces.isNotEmpty()) {
                    item(key = "favorites-header") {
                        Text(
                            text = stringResource(R.string.route_pick_favorites_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    item(key = "favorites-row") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                        ) {
                            items(items = favoritePlaces, key = { it.id }) { place ->
                                QuickPlaceChip(
                                    label = place.name,
                                    isFavorite = true,
                                    onClick = {
                                        haptics.confirm()
                                        onSelectOption(place)
                                    },
                                )
                            }
                        }
                    }
                }

                if (query.isBlank() && recentPlaces.isNotEmpty()) {
                    val relevantRecents = if (field == RouteEndpointField.DESTINATION) {
                        recentPlaces.filter { it.destinationId != null }
                    } else {
                        recentPlaces
                    }
                    if (relevantRecents.isNotEmpty()) {
                        item(key = "recents-header") {
                            Text(
                                text = stringResource(R.string.route_pick_recents_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        items(items = relevantRecents, key = { "recent-${it.id}" }) { place ->
                            PlaceOptionRow(
                                option = place,
                                distanceMeters = GeoCalculator.distanceMeters(originPoint, place.point),
                                icon = Icons.Rounded.History,
                                onClick = {
                                    haptics.confirm()
                                    onSelectOption(place)
                                },
                            )
                        }
                    }
                }

                item(key = "results-header") {
                    Text(
                        text = stringResource(
                            if (field == RouteEndpointField.ORIGIN) {
                                R.string.route_pick_suggestions_origin
                            } else {
                                R.string.route_pick_suggestions_destination
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                items(items = filteredOptions, key = { it.id }) { option ->
                    PlaceOptionRow(
                        option = option,
                        distanceMeters = GeoCalculator.distanceMeters(originPoint, option.point),
                        icon = if (option.isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.LocationOn,
                        onClick = {
                            haptics.confirm()
                            onSelectOption(option)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickPlaceChip(
    label: String,
    isFavorite: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(Dimens.innerCorner),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.History,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlaceOptionRow(
    option: RoutePlaceOption,
    distanceMeters: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    ThemeAwareCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minimumTouchTarget),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.itemGap, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = option.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = option.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = distanceLabel(distanceMeters),
                style = MetricType.Small,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

/**
 * Selector «Elegir en el mapa» a pantalla completa con pin central movible
 * (el usuario desplaza el mapa o toca un punto) y botón «Hecho» que confirma
 * el punto al instante. Funciona con MapLibre real y con respaldo offline.
 */
@Composable
internal fun RouteMapPinPickerDialog(
    field: RouteEndpointField,
    initialPoint: GeoPoint,
    destinations: List<Destination>,
    onConfirm: (GeoPoint, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberPanamaHaptics()
    val reducedMotion = LocalReducedMotion.current
    var selectedPoint by remember(initialPoint) { mutableStateOf(initialPoint) }
    var isDraggingMap by remember { mutableStateOf(false) }
    var useSatellite by rememberSaveable { mutableStateOf(false) }
    var mapReady by remember { mutableStateOf(false) }
    var mapOffline by remember { mutableStateOf(false) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var styleAttempt by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }

    val nearestLabel = remember(selectedPoint, destinations) {
        PanamaPlaceCatalog.nearestPlaceLabel(selectedPoint, destinations)
    }

    LaunchedEffect(useSatellite) {
        mapReady = false
        if (!isMapNetworkAvailable(context)) {
            mapOffline = true
            return@LaunchedEffect
        }
        mapOffline = false
        val attempt = CompletableDeferred<Boolean>()
        styleAttempt = attempt
        val loaded = withTimeoutOrNull(MAP_PICKER_TIMEOUT_MILLIS) { attempt.await() }
        if (loaded == true) {
            mapReady = true
        } else {
            mapOffline = true
        }
    }

    val pinLift by animateDpAsState(
        targetValue = if (isDraggingMap) (-12).dp else 0.dp,
        animationSpec = PanamaMotion.spatial(reducedMotion),
        label = "mapPinLift",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
        ) {
            // Mapa interactivo MapLibre con pin central fijo y lectura de cámara en vivo.
            if (!mapOffline) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (mapReady) 1f else 0f },
                    factory = { ctx ->
                        createTextureMapView(ctx).also { view ->
                            mapView = view
                            view.getMapAsync { loaded ->
                                loaded.uiSettings.isScrollGesturesEnabled = true
                                loaded.uiSettings.isZoomGesturesEnabled = true
                                loaded.uiSettings.isRotateGesturesEnabled = false
                                loaded.moveCamera(
                                    CameraUpdateFactory.newCameraPosition(
                                        CameraPosition.Builder()
                                            .target(LatLng(initialPoint.latitude, initialPoint.longitude))
                                            .zoom(MAP_PICKER_INITIAL_ZOOM)
                                            .build(),
                                    ),
                                )
                                loaded.addOnCameraMoveStartedListener {
                                    isDraggingMap = true
                                }
                                loaded.addOnCameraIdleListener {
                                    isDraggingMap = false
                                    loaded.cameraPosition.target?.let { target ->
                                        selectedPoint = GeoPoint(
                                            latitude = target.latitude.coerceIn(7.0, 9.8),
                                            longitude = target.longitude.coerceIn(-83.2, -77.0),
                                        )
                                    }
                                }
                                loaded.addOnMapClickListener { clicked ->
                                    selectedPoint = GeoPoint(clicked.latitude, clicked.longitude)
                                    val update = CameraUpdateFactory.newLatLng(clicked)
                                    if (reducedMotion) {
                                        loaded.moveCamera(update)
                                    } else {
                                        loaded.animateCamera(update, MAP_PICKER_TAP_ANIM_MILLIS)
                                    }
                                    true
                                }
                                mapRef = loaded
                            }
                        }
                    },
                )

                LaunchedEffect(mapRef, useSatellite) {
                    val activeMap = mapRef ?: return@LaunchedEffect
                    val spec = if (useSatellite) ESRI_SATELLITE_STYLE_JSON else OPENFREEMAP_LIBERTY_STYLE_URL
                    activeMap.setStyle(mapLibreStyleBuilder(spec)) {
                        styleAttempt?.complete(true)
                        mapReady = true
                    }
                }
                BindMapViewLifecycle(mapView)
            }

            // Respaldo táctil offline: permite arrastrar el pin sin señal.
            if (!mapReady) {
                OfflinePinPickerCanvas(
                    loading = !mapOffline,
                    onDragDelta = { dx, dy ->
                        // ~0.00018 grados por pixel a zoom medio para ajuste fino offline.
                        val nextLat = (selectedPoint.latitude + dy * 0.00018).coerceIn(7.1, 9.7)
                        val nextLng = (selectedPoint.longitude - dx * 0.00018).coerceIn(-83.0, -77.1)
                        selectedPoint = GeoPoint(nextLat, nextLng)
                    },
                    onDragStateChange = { dragging -> isDraggingMap = dragging },
                )
            }

            // Pin central movible estilo inDrive (permanece al centro mientras se mueve el mapa).
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = if (field == RouteEndpointField.ORIGIN) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    },
                    contentColor = if (field == RouteEndpointField.ORIGIN) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onTertiary
                    },
                    shape = CircleShape,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .offset(y = pinLift - 20.dp)
                        .size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Place,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .offset(y = (-16).dp)
                        .size(width = 10.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f)),
                )
            }

            // Barra superior fija con insets seguros (nunca pisa reloj/notificaciones).
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    )
                    .padding(horizontal = Dimens.cardPadding, vertical = Dimens.tightGap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = CircleShape,
                    tonalElevation = 0.dp,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(Dimens.minimumTouchTarget),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(Dimens.innerCorner),
                    tonalElevation = 0.dp,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(
                            if (field == RouteEndpointField.ORIGIN) {
                                R.string.route_map_picker_origin_title
                            } else {
                                R.string.route_map_picker_destination_title
                            },
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = CircleShape,
                    tonalElevation = 0.dp,
                ) {
                    IconButton(
                        onClick = {
                            haptics.toggle(!useSatellite)
                            useSatellite = !useSatellite
                        },
                        modifier = Modifier.size(Dimens.minimumTouchTarget),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = stringResource(R.string.recorder_layer_toggle),
                        )
                    }
                }
            }

            // Tarjeta inferior sólida con ubicación en vivo + botón «Hecho».
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(topStart = Dimens.cardCorner, topEnd = Dimens.cardCorner),
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                        )
                        .padding(Dimens.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    Text(
                        text = stringResource(R.string.route_map_picker_drag_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = nearestLabel ?: stringResource(R.string.route_map_picker_custom_pin),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = selectedPoint.formatted,
                            style = MetricType.Small,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PrimaryActionButton(
                        text = stringResource(R.string.action_done),
                        onClick = {
                            haptics.confirm()
                            onConfirm(selectedPoint, nearestLabel)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflinePinPickerCanvas(
    loading: Boolean,
    onDragDelta: (Float, Float) -> Unit,
    onDragStateChange: (Boolean) -> Unit,
) {
    val grid = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { onDragStateChange(true) },
                    onDragEnd = { onDragStateChange(false) },
                    onDragCancel = { onDragStateChange(false) },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = size.minDimension / 8f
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
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(Dimens.innerCorner),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 48.dp),
        ) {
            Text(
                text = stringResource(
                    if (loading) R.string.map_loading else R.string.recorder_map_offline,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

private const val MAP_PICKER_TIMEOUT_MILLIS = 6_000L
private const val MAP_PICKER_INITIAL_ZOOM = 12.0
private const val MAP_PICKER_TAP_ANIM_MILLIS = 350
