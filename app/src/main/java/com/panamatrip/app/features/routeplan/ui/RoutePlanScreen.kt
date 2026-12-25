package com.panamatrip.app.features.routeplan.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.ErrorState
import com.panamatrip.app.core.designsystem.component.InfoNotice
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.component.SecondaryActionButton
import com.panamatrip.app.core.designsystem.component.SectionHeader
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.LocalReducedMotion
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.core.intents.MapIntents
import com.panamatrip.app.core.intents.launchFirstAvailable
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.core.ui.noticeTextRes
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.health.HealthConnectRepository
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.logistics.ScheduleTimeMode
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.track.CuratedGpxTrack
import com.panamatrip.app.features.saved.ui.TrackDetailSheet
import kotlinx.coroutines.flow.flowOf

@Composable
fun RoutePlanRoute(
    container: AppContainer,
    onExplore: () -> Unit,
    onOpenRecorder: (String?) -> Unit,
    onBack: () -> Unit = onExplore,
) {
    val viewModel: RoutePlanViewModel = viewModel(factory = RoutePlanViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbarHostState = LocalSnackbarHostState.current

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            snackbarHostState.showSnackbar(resources.getString(notice.noticeTextRes()))
        }
    }

    // Si el permiso de ubicación ya existe, refresca silenciosamente «Mi ubicación actual»
    // al abrir Planificar (tanto con destino activo como en el picker).
    LaunchedEffect(Unit) {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            viewModel.refreshLocation(silent = true)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.any { it }) {
            viewModel.selectOrigin(OriginMode.CURRENT_LOCATION)
        } else {
            viewModel.onLocationDenied()
        }
    }

    val onSelectOrigin: (OriginMode) -> Unit = { mode ->
        if (mode != OriginMode.CURRENT_LOCATION) {
            viewModel.selectOrigin(mode)
        } else {
            val fine = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            if (fine || coarse) {
                viewModel.selectOrigin(OriginMode.CURRENT_LOCATION)
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            }
        }
    }

    // El botón o gesto Atrás con un destino activo regresa siempre al buscador
    // de destinos dentro de Mi Ruta en vez de salir a Inicio.
    BackHandler(enabled = state is RoutePlanUiState.Content) {
        viewModel.clearRoute()
    }

    RoutePlanScreen(
        state = state,
        onBack = onBack,
        onRetry = viewModel::retry,
        onExplore = viewModel::clearRoute,
        onWaze = { destination ->
            val target = (state as? RoutePlanUiState.Content)?.effectiveParking ?: destination.parking
            context.launchFirstAvailable(MapIntents.waze(target))
        },
        onGoogleMaps = { destination ->
            val target = (state as? RoutePlanUiState.Content)?.effectiveParking ?: destination.parking
            context.launchFirstAvailable(MapIntents.googleMaps(target, destination.name))
        },
        onSelectFuel = viewModel::selectFuel,
        onSetSurcharge = viewModel::setSurcharge,
        onSelectScheduleMode = viewModel::selectScheduleMode,
        onSelectScheduleTime = viewModel::selectScheduleTime,
        onSelectOrigin = onSelectOrigin,
        onSavePlan = viewModel::saveCurrentPlan,
        onOpenRecorder = onOpenRecorder,
        onPickerQueryChange = viewModel::updatePickerQuery,
        onPickerRadiusChange = viewModel::updatePickerRadius,
        onSelectPick = viewModel::selectPick,
        onSelectVehicle = viewModel::selectVehicle,
        onSelectLeg = viewModel::selectLeg,
        onSelectCustomOrigin = viewModel::selectCustomOrigin,
        onSelectCustomDestinationParking = viewModel::selectCustomDestinationParking,
        healthConnectRepository = container.healthConnectRepository,
    )
}

@Composable
fun RoutePlanScreen(
    state: RoutePlanUiState,
    onRetry: () -> Unit,
    onExplore: () -> Unit,
    onWaze: (Destination) -> Unit,
    onGoogleMaps: (Destination) -> Unit,
    onSelectFuel: (FuelType) -> Unit,
    onSetSurcharge: (Boolean) -> Unit,
    onSelectScheduleMode: (ScheduleTimeMode) -> Unit,
    onSelectScheduleTime: (Int, Int) -> Unit,
    onSelectOrigin: (OriginMode) -> Unit,
    onSavePlan: () -> Unit,
    onOpenRecorder: (String?) -> Unit,
    onPickerQueryChange: (String) -> Unit,
    onPickerRadiusChange: (Int?) -> Unit,
    onSelectPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onSelectVehicle: (VehicleType) -> Unit = {},
    onSelectLeg: (RouteLegTab) -> Unit = {},
    onSelectCustomOrigin: (GeoPoint, String?) -> Unit = { _, _ -> },
    onSelectCustomDestinationParking: (GeoPoint, String?, String?) -> Unit = { _, _, _ -> },
    healthConnectRepository: HealthConnectRepository? = null,
) {
    var activePickerField by rememberSaveable { mutableStateOf<RouteEndpointField?>(null) }
    var activeMapPickerField by rememberSaveable { mutableStateOf<RouteEndpointField?>(null) }
    var openedCuratedTrack by remember { mutableStateOf<CuratedGpxTrack?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Barra superior fija con insets safeDrawing: nunca pisa reloj ni notificaciones.
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                RouteHeader(
                    canChangeDestination = state is RoutePlanUiState.Content,
                    onBack = onBack,
                    onChangeDestination = onExplore,
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                        ),
                    ),
                )
            }

            when (state) {
                RoutePlanUiState.Loading -> ScreenLoading()
                is RoutePlanUiState.Error -> ErrorState(
                    title = stringResource(R.string.error_title),
                    body = stringResource(R.string.error_body),
                    retryLabel = stringResource(R.string.error_retry),
                    onRetry = onRetry,
                    modifier = Modifier.padding(top = Dimens.sectionGap),
                )
                is RoutePlanUiState.PickDestination -> RouteDestinationPicker(
                    state = state,
                    onSelectOrigin = onSelectOrigin,
                    onQueryChange = onPickerQueryChange,
                    onRadiusChange = onPickerRadiusChange,
                    onSelectPick = onSelectPick,
                    onEditOrigin = { activePickerField = RouteEndpointField.ORIGIN },
                    onEditDestination = { activePickerField = RouteEndpointField.DESTINATION },
                    modifier = Modifier.padding(top = Dimens.tightGap),
                )
                is RoutePlanUiState.Content -> RoutePlanContent(
                    content = state,
                    onEditOrigin = { activePickerField = RouteEndpointField.ORIGIN },
                    onEditDestination = { activePickerField = RouteEndpointField.DESTINATION },
                    onSelectLeg = onSelectLeg,
                    onSelectVehicle = onSelectVehicle,
                    onWaze = onWaze,
                    onGoogleMaps = onGoogleMaps,
                    onExplore = onExplore,
                    onSelectFuel = onSelectFuel,
                    onSetSurcharge = onSetSurcharge,
                    onSelectScheduleMode = onSelectScheduleMode,
                    onSelectScheduleTime = onSelectScheduleTime,
                    onSavePlan = onSavePlan,
                    onOpenRecorder = { onOpenRecorder(state.destination.id) },
                    onOpenCuratedTrack = { track -> openedCuratedTrack = track },
                )
            }
        }
    }

    // Hoja de búsqueda, favoritos, recientes y «Elegir en el mapa».
    val endpointOrigin = when (state) {
        is RoutePlanUiState.Content -> state.origin
        is RoutePlanUiState.PickDestination -> state.origin
        else -> null
    }
    val endpointDestinations = when (state) {
        is RoutePlanUiState.Content -> state.allDestinations
        is RoutePlanUiState.PickDestination -> state.allDestinations
        else -> emptyList()
    }
    val endpointFavorites = when (state) {
        is RoutePlanUiState.Content -> state.favoritePlaces
        is RoutePlanUiState.PickDestination -> state.favoritePlaces
        else -> emptyList()
    }
    val endpointRecents = when (state) {
        is RoutePlanUiState.Content -> state.recentPlaces
        is RoutePlanUiState.PickDestination -> state.recentPlaces
        else -> emptyList()
    }

    activePickerField?.let { field ->
        if (endpointOrigin != null) {
            RouteEndpointPickerSheet(
                field = field,
                originPoint = endpointOrigin,
                destinations = endpointDestinations,
                favoritePlaces = endpointFavorites,
                recentPlaces = endpointRecents,
                onUseCurrentLocation = {
                    activePickerField = null
                    onSelectOrigin(OriginMode.CURRENT_LOCATION)
                },
                onOpenMapPicker = {
                    activePickerField = null
                    activeMapPickerField = field
                },
                onSelectOption = { option ->
                    activePickerField = null
                    when (field) {
                        RouteEndpointField.ORIGIN -> onSelectCustomOrigin(option.point, option.name)
                        RouteEndpointField.DESTINATION -> {
                            val destId = option.destinationId
                            if (destId != null) {
                                onSelectPick(destId)
                            } else {
                                onSelectCustomDestinationParking(option.point, option.name, null)
                            }
                        }
                    }
                },
                onDismiss = { activePickerField = null },
            )
        }
    }

    activeMapPickerField?.let { field ->
        val initialPoint = when {
            field == RouteEndpointField.DESTINATION && state is RoutePlanUiState.Content ->
                state.effectiveParking
            endpointOrigin != null -> endpointOrigin
            else -> GeoPoint(8.9824, -79.5199)
        }
        RouteMapPinPickerDialog(
            field = field,
            initialPoint = initialPoint,
            destinations = endpointDestinations,
            onConfirm = { point, label ->
                activeMapPickerField = null
                when (field) {
                    RouteEndpointField.ORIGIN -> onSelectCustomOrigin(point, label)
                    RouteEndpointField.DESTINATION ->
                        onSelectCustomDestinationParking(point, label, null)
                }
            },
            onDismiss = { activeMapPickerField = null },
        )
    }

    openedCuratedTrack?.let { curated ->
        val content = state as? RoutePlanUiState.Content
        val recorded = remember(curated.id, curated.points.size) { curated.toRecordedTrack() }
        val pointsFlow = remember(curated.id, curated.points.size) { flowOf(recorded.points) }
        TrackDetailSheet(
            track = recorded,
            pointsFlow = pointsFlow,
            cubittMetrics = curated.cubittMetrics,
            pois = content?.trailPois.orEmpty(),
            terrainTags = content?.terrainTags.orEmpty(),
            healthConnectRepository = healthConnectRepository,
            onDismiss = { openedCuratedTrack = null },
        )
    }
}

private enum class RouteMapSheetMode {
    METRICS_EXPANDED,
    BALANCED,
    MAP_EXPANDED,
}

@Composable
private fun RouteHeader(
    canChangeDestination: Boolean,
    onBack: (() -> Unit)?,
    onChangeDestination: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.cardPadding, vertical = Dimens.tightGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        val backAction = onBack ?: onChangeDestination.takeIf { canChangeDestination }
        if (backAction != null) {
            IconButton(
                onClick = backAction,
                modifier = Modifier.size(Dimens.minimumTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.route_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                text = stringResource(R.string.route_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (canChangeDestination) {
            FilledTonalButton(
                onClick = onChangeDestination,
                modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.route_change_destination),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RoutePlanContent(
    content: RoutePlanUiState.Content,
    onEditOrigin: () -> Unit,
    onEditDestination: () -> Unit,
    onSelectLeg: (RouteLegTab) -> Unit,
    onSelectVehicle: (VehicleType) -> Unit,
    onWaze: (Destination) -> Unit,
    onGoogleMaps: (Destination) -> Unit,
    onExplore: () -> Unit,
    onSelectFuel: (FuelType) -> Unit,
    onSetSurcharge: (Boolean) -> Unit,
    onSelectScheduleMode: (ScheduleTimeMode) -> Unit,
    onSelectScheduleTime: (Int, Int) -> Unit,
    onSavePlan: () -> Unit,
    onOpenRecorder: () -> Unit,
    onOpenCuratedTrack: (CuratedGpxTrack) -> Unit,
) {
    val destination = content.destination
    val haptics = rememberPanamaHaptics()
    val reducedMotion = LocalReducedMotion.current
    var sheetMode by rememberSaveable(destination.id) { mutableStateOf(RouteMapSheetMode.BALANCED) }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val availableHeight = maxHeight
        val targetMapHeight = when (sheetMode) {
            RouteMapSheetMode.METRICS_EXPANDED -> 136.dp
            RouteMapSheetMode.BALANCED -> (availableHeight * 0.30f).coerceIn(190.dp, 250.dp)
            RouteMapSheetMode.MAP_EXPANDED -> (availableHeight * 0.56f).coerceIn(280.dp, 460.dp)
        }
        val animatedMapHeight by animateDpAsState(
            targetValue = targetMapHeight,
            animationSpec = PanamaMotion.spatial(reducedMotion),
            label = "routeMapHeight",
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Controles fijos: campos apilados estilo inDrive + selector de 2 tramos.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.cardPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                RouteEndpointsCard(
                    originMode = content.originMode,
                    originLabel = content.originLabel,
                    originPoint = content.origin,
                    isLocatingOrigin = content.isLocatingOrigin,
                    destinationName = destination.name,
                    customParkingLabel = content.customParkingLabel,
                    onEditOrigin = onEditOrigin,
                    onEditDestination = onEditDestination,
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val tabs = RouteLegTab.entries
                    tabs.forEachIndexed { index, leg ->
                        SegmentedButton(
                            selected = content.activeLeg == leg,
                            onClick = {
                                haptics.segment()
                                onSelectLeg(leg)
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, tabs.size),
                            modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                            icon = {
                                Icon(
                                    imageVector = if (leg == RouteLegTab.ROAD_TO_PARKING) {
                                        Icons.Rounded.DirectionsCar
                                    } else {
                                        Icons.AutoMirrored.Rounded.DirectionsWalk
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(
                                        if (leg == RouteLegTab.ROAD_TO_PARKING) {
                                            R.string.route_leg_road_tab
                                        } else {
                                            R.string.route_leg_trail_tab
                                        },
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Dimens.tightGap))

            // Un solo MapView compartido entre Tramo 1 y Tramo 2 con altura colapsable.
            UnifiedRouteMapPanel(
                content = content,
                modifier = Modifier
                    .padding(horizontal = Dimens.cardPadding)
                    .height(animatedMapHeight),
            )

            // Barra de agarre colapsable: arrastrar abajo expande el mapa; arriba sube métricas/POIs.
            CollapsibleViewerHandle(
                mapExpanded = sheetMode == RouteMapSheetMode.MAP_EXPANDED,
                metricsExpanded = sheetMode == RouteMapSheetMode.METRICS_EXPANDED,
                onDragDelta = { deltaY ->
                    dragAccumulated += deltaY
                },
                onDragFinish = {
                    when {
                        dragAccumulated > COLLAPSE_DRAG_THRESHOLD_PX -> {
                            haptics.segment()
                            sheetMode = when (sheetMode) {
                                RouteMapSheetMode.METRICS_EXPANDED -> RouteMapSheetMode.BALANCED
                                RouteMapSheetMode.BALANCED,
                                RouteMapSheetMode.MAP_EXPANDED,
                                -> RouteMapSheetMode.MAP_EXPANDED
                            }
                        }
                        dragAccumulated < -COLLAPSE_DRAG_THRESHOLD_PX -> {
                            haptics.segment()
                            sheetMode = when (sheetMode) {
                                RouteMapSheetMode.MAP_EXPANDED -> RouteMapSheetMode.BALANCED
                                RouteMapSheetMode.BALANCED,
                                RouteMapSheetMode.METRICS_EXPANDED,
                                -> RouteMapSheetMode.METRICS_EXPANDED
                            }
                        }
                    }
                    dragAccumulated = 0f
                },
                onToggleClick = {
                    haptics.segment()
                    sheetMode = when (sheetMode) {
                        RouteMapSheetMode.BALANCED -> RouteMapSheetMode.MAP_EXPANDED
                        RouteMapSheetMode.MAP_EXPANDED -> RouteMapSheetMode.METRICS_EXPANDED
                        RouteMapSheetMode.METRICS_EXPANDED -> RouteMapSheetMode.BALANCED
                    }
                },
            )

            // Hoja inferior con el contenido del tramo activo.
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                        ),
                    )
                    .imePadding(),
                contentPadding = PaddingValues(
                    start = Dimens.cardPadding,
                    end = Dimens.cardPadding,
                    top = Dimens.tightGap,
                    bottom = Dimens.sectionGap,
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            ) {
                when (content.activeLeg) {
                    RouteLegTab.ROAD_TO_PARKING -> {
                        item(key = "road-summary") {
                            RouteLegDetailsCard(content = content)
                        }
                        item(key = "vehicle-filter") {
                            VehicleFilterCard(
                                content = content,
                                onSelectVehicle = onSelectVehicle,
                            )
                        }
                        item(key = "actions") {
                            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                                SecondaryActionButton(
                                    text = stringResource(R.string.action_waze),
                                    onClick = { onWaze(destination) },
                                    modifier = Modifier.weight(1f),
                                )
                                SecondaryActionButton(
                                    text = stringResource(R.string.action_google_maps),
                                    onClick = { onGoogleMaps(destination) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        item(key = "notice") {
                            InfoNotice(
                                text = stringResource(R.string.route_notice_v02),
                                icon = PanamaIcons.Route,
                            )
                        }
                        item(key = "engine_header") {
                            SectionHeader(
                                title = stringResource(R.string.route_engine_title),
                                eyebrow = stringResource(R.string.route_engine_eyebrow),
                                subtitle = stringResource(R.string.route_engine_subtitle),
                            )
                        }
                        item(key = "engine") {
                            LogisticsControls(
                                content = content,
                                onSelectFuel = onSelectFuel,
                                onSetSurcharge = onSetSurcharge,
                                onSelectScheduleMode = onSelectScheduleMode,
                                onSelectScheduleTime = onSelectScheduleTime,
                            )
                        }
                        item(key = "fuel") {
                            FuelCard(
                                plan = content.plan,
                                currency = content.preferredCurrency,
                            )
                        }
                        item(key = "fuel_note") {
                            Text(
                                text = stringResource(R.string.routeplan_estimate_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = Dimens.cardPadding,
                                        vertical = Dimens.tightGap,
                                    ),
                            )
                        }
                        item(key = "tolls_header") {
                            SectionHeader(
                                title = stringResource(R.string.route_tolls_title),
                                eyebrow = stringResource(R.string.route_tolls_eyebrow),
                            )
                        }
                        item(key = "tolls") {
                            TollSection(
                                plan = content.plan,
                                showCashAlert = content.cashAlertsEnabled,
                                currency = content.preferredCurrency,
                            )
                        }
                        item(key = "weather_header") {
                            SectionHeader(
                                title = stringResource(R.string.route_weather_title),
                                eyebrow = stringResource(R.string.route_weather_eyebrow),
                            )
                        }
                        item(key = "weather") {
                            WeatherCard(weather = content.plan.weather)
                        }
                        item(key = "food_header") {
                            SectionHeader(
                                title = stringResource(R.string.route_food_title),
                                eyebrow = stringResource(R.string.route_food_eyebrow),
                            )
                        }
                        item(key = "food") {
                            FoodStopsSection(suggestions = content.plan.foodStops)
                        }
                        item(key = "saved_header") {
                            SectionHeader(
                                title = stringResource(R.string.route_saved_title),
                                eyebrow = stringResource(R.string.route_saved_eyebrow),
                            )
                        }
                        item(key = "saved") {
                            SavedPlansSection(
                                savedPlans = content.savedPlans,
                                currency = content.preferredCurrency,
                                onSavePlan = onSavePlan,
                            )
                        }
                    }

                    RouteLegTab.TRAIL_FROM_PARKING -> {
                        item(key = "trail-section") {
                            TrailLegSection(
                                content = content,
                                onOpenCuratedTrack = onOpenCuratedTrack,
                            )
                        }
                        item(key = "recorder") {
                            RecorderEntryCard(onOpenRecorder = onOpenRecorder)
                        }
                    }
                }

                item(key = "change") {
                    Spacer(modifier = Modifier.height(Dimens.tightGap))
                    TextButton(onClick = onExplore) {
                        Text(
                            text = stringResource(R.string.route_change_destination),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsibleViewerHandle(
    mapExpanded: Boolean,
    metricsExpanded: Boolean,
    onDragDelta: (Float) -> Unit,
    onDragFinish: () -> Unit,
    onToggleClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minimumTouchTarget)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = onDragFinish,
                    onDragCancel = onDragFinish,
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount)
                    },
                )
            }
            .padding(horizontal = Dimens.cardPadding, vertical = 4.dp),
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
            onClick = onToggleClick,
            modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
        ) {
            Text(
                text = stringResource(
                    when {
                        mapExpanded -> R.string.route_sheet_raise_metrics
                        metricsExpanded -> R.string.route_sheet_balanced
                        else -> R.string.route_sheet_expand_map
                    },
                ),
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = if (mapExpanded) {
                    Icons.Rounded.KeyboardArrowUp
                } else {
                    Icons.Rounded.KeyboardArrowDown
                },
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private const val COLLAPSE_DRAG_THRESHOLD_PX = 48f
