package com.panamatrip.app.features.destinationdetail.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.EmptyState
import com.panamatrip.app.core.designsystem.component.ErrorState
import com.panamatrip.app.core.designsystem.component.InfoNotice
import com.panamatrip.app.core.designsystem.component.OverlayTag
import com.panamatrip.app.core.designsystem.component.PhotoHero
import com.panamatrip.app.core.designsystem.component.PrimaryActionButton
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.component.SectionHeader
import com.panamatrip.app.core.designsystem.component.StarRating
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.component.VehicleTrafficLightCard
import com.panamatrip.app.core.designsystem.component.accessStatusColor
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.durationLabel
import com.panamatrip.app.core.designsystem.labels.elevationLabel
import com.panamatrip.app.core.designsystem.labels.ratingOverlayLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.LocalReducedMotion
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.intents.MapIntents
import com.panamatrip.app.core.intents.WhatsAppIntents
import com.panamatrip.app.core.intents.launchFirstAvailable
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.data.track.AssetGpxTrackLoader
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.model.AccessStatus
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.DestinationReview
import com.panamatrip.app.domain.model.Carrier
import com.panamatrip.app.domain.model.LocalGuide
import com.panamatrip.app.domain.model.SignalLevel
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.core.database.seed.SeedCatalog
import com.panamatrip.app.core.designsystem.labels.usdLabel
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.domain.model.SeedVerificationStatus
import com.panamatrip.app.domain.repository.ReferenceRoute
import com.panamatrip.app.domain.track.CuratedGpxTrack
import com.panamatrip.app.domain.track.CuratedTrailCatalog
import com.panamatrip.app.domain.track.TrailPoi
import com.panamatrip.app.features.saved.ui.TrackDetailSheet
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.maplibre.android.geometry.LatLng

@Composable
fun DestinationDetailRoute(
    container: AppContainer,
    onBack: () -> Unit,
    onPlanRoute: (String) -> Unit,
    onOpenGuides: () -> Unit,
) {
    val viewModel: DestinationDetailViewModel = viewModel(
        factory = DestinationDetailViewModel.factory(container),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val referenceRoutes by viewModel.referenceRoutes.collectAsStateWithLifecycle()
    val drawState by viewModel.drawState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHost = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()

    // Una sola evaluación por visita: habilita el reporte si estás en el sitio.
    LaunchedEffect(Unit) { viewModel.checkSiteStatus() }

    // Resultado del guardado de ruta dibujada: snackbar raíz, nunca hija.
    LaunchedEffect(viewModel) {
        viewModel.routeSaveResult.filterNotNull().collect { saved ->
            snackbarHost.showSnackbar(
                context.getString(
                    if (saved) R.string.map_route_saved else R.string.map_route_save_error,
                ),
            )
            viewModel.consumeRouteSaveResult()
        }
    }

    DestinationDetailScreen(
        state = state,
        referenceRoutes = referenceRoutes,
        drawState = drawState,
        gpxTrackLoader = container.gpxTrackLoader,
        onBack = onBack,
        onRetry = viewModel::retry,
        onWaze = { destination ->
            context.launchFirstAvailable(MapIntents.waze(destination.parking))
        },
        onGoogleMaps = { destination ->
            context.launchFirstAvailable(MapIntents.googleMaps(destination.parking, destination.name))
        },
        onPlanRoute = { destination ->
            viewModel.rememberRoute(destination)
            onPlanRoute(destination.id)
        },
        onOpenAllGuides = onOpenGuides,
        onWhatsApp = { guide ->
            val message = context.getString(
                R.string.guides_whatsapp_message,
                guide.name,
                guide.destinationName,
            )
            val launched = context.launchFirstAvailable(
                WhatsAppIntents.chat(guide.whatsappNumber, message),
            )
            if (!launched) {
                scope.launch {
                    snackbarHost.showSnackbar(context.getString(R.string.guides_whatsapp_unavailable))
                }
            }
        },
        onSubmitSiteReport = { vehiclePassed, comment, movil, tigo ->
            viewModel.submitSiteReport(vehiclePassed, comment, movil, tigo)
            scope.launch {
                snackbarHost.showSnackbar(context.getString(R.string.detail_report_sent))
            }
        },
        onDrawToggle = viewModel::startDrawing,
        onMapTap = { latitude, longitude ->
            viewModel.addDrawPoint(latitude, longitude)
        },
        onUndoDrawPoint = viewModel::undoLastDrawPoint,
        onSaveReferenceRoute = { points, name ->
            viewModel.saveReferenceRoute(points, name)
        },
        onCancelDrawing = viewModel::cancelDrawing,
    )
}

@Composable
fun DestinationDetailScreen(
    state: DestinationDetailUiState,
    referenceRoutes: List<ReferenceRoute> = emptyList(),
    drawState: ReferenceDrawState = ReferenceDrawState.Idle,
    gpxTrackLoader: AssetGpxTrackLoader? = null,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onWaze: (Destination) -> Unit,
    onGoogleMaps: (Destination) -> Unit,
    onPlanRoute: (Destination) -> Unit,
    onSubmitSiteReport: (VehicleType?, String?, SignalLevel?, SignalLevel?) -> Unit,
    onWhatsApp: (LocalGuide) -> Unit,
    onOpenAllGuides: () -> Unit,
    onDrawToggle: () -> Unit = {},
    onMapTap: (Double, Double) -> Unit = { _, _ -> },
    onUndoDrawPoint: () -> Unit = {},
    onSaveReferenceRoute: (List<LatLng>, String) -> Unit = { _, _ -> },
    onCancelDrawing: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPanamaHaptics()
    var showAccessGuide by rememberSaveable { mutableStateOf(false) }
    var showReportSheet by rememberSaveable { mutableStateOf(false) }
    var selectedCuratedTrack by remember { mutableStateOf<CuratedGpxTrack?>(null) }
    val mapController = rememberDestinationMapController()

    BackHandler(enabled = mapController.isExpanded) {
        mapController.isExpanded = false
    }

    val contentState = state as? DestinationDetailUiState.Content
    val destinationId = contentState?.destination?.id
    var loadedTracks by remember(destinationId) {
        mutableStateOf(destinationId?.let(CuratedTrailCatalog::tracksFor).orEmpty())
    }
    var loadedPois by remember(destinationId) {
        mutableStateOf(destinationId?.let(CuratedTrailCatalog::poisFor).orEmpty())
    }
    var loadedTerrainTags by remember(destinationId) {
        mutableStateOf(destinationId?.let(CuratedTrailCatalog::terrainTagsFor).orEmpty())
    }
    LaunchedEffect(destinationId, gpxTrackLoader) {
        val id = destinationId ?: return@LaunchedEffect
        val loader = gpxTrackLoader ?: return@LaunchedEffect
        val loaded = runCatching { loader.loadForDestination(id) }.getOrNull() ?: return@LaunchedEffect
        if (loaded.tracks.isNotEmpty()) loadedTracks = loaded.tracks
        if (loaded.pois.isNotEmpty()) loadedPois = loaded.pois
        if (loaded.terrainTags.isNotEmpty()) loadedTerrainTags = loaded.terrainTags
    }
    val curatedTracks = loadedTracks
    val trailPois = loadedPois

    // `movableContentOf` mueve la misma instancia de `MapView` entre el slot
    // compacto y pantalla completa sin reiniciar MapLibre ni perder el trazo.
    val movableMapViewport = remember(contentState?.destination?.id) {
        movableContentOf<Modifier> { slotModifier ->
            val currentContent = contentState
            if (currentContent != null) {
                DestinationMapViewport(
                    controller = mapController,
                    destination = currentContent.destination,
                    referenceRoutes = referenceRoutes,
                    curatedTracks = curatedTracks,
                    pois = trailPois,
                    drawState = drawState,
                    onDrawToggle = onDrawToggle,
                    onMapTap = onMapTap,
                    modifier = slotModifier,
                )
            }
        }
    }

    // En API 26–30 el blur es no-op y el scrim del modal hace el trabajo.
    val blurredModifier = if (showAccessGuide || showReportSheet) {
        Modifier.blur(BACKGROUND_BLUR)
    } else {
        Modifier
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().then(blurredModifier)) {
            when (state) {
                DestinationDetailUiState.Loading -> ScreenLoading()
                is DestinationDetailUiState.Error -> ErrorState(
                    title = stringResource(R.string.error_title),
                    body = stringResource(R.string.error_body),
                    retryLabel = stringResource(R.string.error_retry),
                    onRetry = onRetry,
                    modifier = Modifier.padding(top = Dimens.sectionGap),
                )
                DestinationDetailUiState.Empty -> EmptyState(
                    title = stringResource(R.string.detail_empty_title),
                    body = stringResource(R.string.detail_empty_body),
                    actionLabel = stringResource(R.string.detail_empty_action),
                    onAction = onBack,
                    modifier = Modifier.padding(top = Dimens.sectionGap),
                )
                is DestinationDetailUiState.Content -> DetailContent(
                    destination = state.destination,
                    reviews = state.reviews,
                    guides = state.guides,
                    site = state.site,
                    referenceRoutes = referenceRoutes,
                    curatedTracks = curatedTracks,
                    pois = trailPois,
                    drawState = drawState,
                    isMapExpanded = mapController.isExpanded,
                    mapViewportSlot = movableMapViewport,
                    onWaze = onWaze,
                    onGoogleMaps = onGoogleMaps,
                    onPlanRoute = onPlanRoute,
                    onWhatsApp = onWhatsApp,
                    onOpenAllGuides = onOpenAllGuides,
                    onOpenCuratedTrack = { track ->
                        haptics.segment()
                        selectedCuratedTrack = track
                    },
                    onOpenAccessGuide = {
                        haptics.toggle(on = true)
                        showAccessGuide = true
                    },
                    onOpenReportSheet = {
                        haptics.confirm()
                        showReportSheet = true
                    },
                    onUndoDrawPoint = onUndoDrawPoint,
                    onSaveReferenceRoute = onSaveReferenceRoute,
                    onCancelDrawing = onCancelDrawing,
                )
            }
        }

        if (!mapController.isExpanded) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(Dimens.tightGap),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = CircleShape,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = PanamaIcons.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        // Mapa expandido a pantalla completa usando el mismo `MapView` vivo.
        if (mapController.isExpanded && contentState != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                movableMapViewport(Modifier.fillMaxSize())
            }
        }
    }

    if (showAccessGuide) {
        AccessGuideSheet(onDismiss = { showAccessGuide = false })
    }
    if (showReportSheet && state is DestinationDetailUiState.Content) {
        SiteReportSheet(
            site = state.site,
            onDismiss = { showReportSheet = false },
            onSubmit = { vehiclePassed, comment, movil, tigo ->
                haptics.confirm()
                onSubmitSiteReport(vehiclePassed, comment, movil, tigo)
                showReportSheet = false
            },
        )
    }
    selectedCuratedTrack?.let { curated ->
        val recorded = remember(curated.id, curated.points.size) { curated.toRecordedTrack() }
        val pointsFlow = remember(curated.id, curated.points.size) { flowOf(recorded.points) }
        TrackDetailSheet(
            track = recorded,
            pointsFlow = pointsFlow,
            cubittMetrics = curated.cubittMetrics,
            pois = trailPois,
            terrainTags = loadedTerrainTags,
            onDismiss = { selectedCuratedTrack = null },
        )
    }
}

@Composable
private fun DetailContent(
    destination: Destination,
    reviews: List<DestinationReview>,
    guides: List<LocalGuide>,
    site: SiteReportStatus,
    referenceRoutes: List<ReferenceRoute>,
    curatedTracks: List<CuratedGpxTrack>,
    pois: List<TrailPoi>,
    drawState: ReferenceDrawState,
    isMapExpanded: Boolean,
    mapViewportSlot: @Composable (Modifier) -> Unit,
    onWaze: (Destination) -> Unit,
    onGoogleMaps: (Destination) -> Unit,
    onPlanRoute: (Destination) -> Unit,
    onWhatsApp: (LocalGuide) -> Unit,
    onOpenAllGuides: () -> Unit,
    onOpenCuratedTrack: (CuratedGpxTrack) -> Unit,
    onOpenAccessGuide: () -> Unit,
    onOpenReportSheet: () -> Unit,
    onUndoDrawPoint: () -> Unit,
    onSaveReferenceRoute: (List<LatLng>, String) -> Unit,
    onCancelDrawing: () -> Unit,
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val reducedMotion = LocalReducedMotion.current
    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = Dimens.itemGap),
        ) {
            item(key = "hero") {
                Box(
                    modifier = Modifier.graphicsLayer {
                        translationY = if (!reducedMotion && listState.firstVisibleItemIndex == 0) {
                            listState.firstVisibleItemScrollOffset * PARALLAX_FACTOR
                        } else {
                            0f
                        }
                    },
                ) {
                    DetailHero(destination = destination)
                }
            }
            item(key = "intro") {
                Column(
                    modifier = Modifier.padding(
                        horizontal = Dimens.cardPadding,
                        vertical = Dimens.itemGap,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    Text(
                        text = destination.summary,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = destination.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DestinationMetricsBento(destination = destination)
                    InfoNotice(
                        text = destination.accessNotes,
                        icon = PanamaIcons.Pin,
                    )
                    SeedCatalog.attributionFor(destination.id)?.let { attr ->
                        val statusLabel = stringResource(
                            when (attr.status) {
                                SeedVerificationStatus.VERIFIED -> R.string.seed_status_verified
                                SeedVerificationStatus.COMMUNITY -> R.string.seed_status_community
                                SeedVerificationStatus.PENDING -> R.string.seed_status_pending
                            },
                        )
                        val elevNote = if (attr.elevationEstimated) {
                            " · ${stringResource(R.string.route_elevation_estimated_tag)}"
                        } else {
                            ""
                        }
                        Text(
                            text = stringResource(
                                R.string.seed_attribution_line,
                                attr.geoSource,
                                attr.geoLicense,
                                attr.verifiedDate,
                                statusLabel,
                            ) + elevNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TouristGuideFlowCard(
                        curatedTracks = curatedTracks,
                        primaryGuide = guides.firstOrNull(),
                        onOpenCuratedTrack = onOpenCuratedTrack,
                        onContactGuide = { guide -> onWhatsApp(guide) },
                        onViewZoneGuides = {
                            if (guides.isNotEmpty()) {
                                coroutineScope.launch { listState.animateScrollToItem(6) }
                            } else {
                                onOpenAllGuides()
                            }
                        },
                    )
                }
            }
            item(key = "access") {
                Column(
                    modifier = Modifier.padding(
                        horizontal = Dimens.cardPadding,
                        vertical = Dimens.itemGap,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionHeader(
                            title = stringResource(R.string.detail_semaphore_title),
                            eyebrow = stringResource(R.string.detail_semaphore_eyebrow),
                            subtitle = stringResource(R.string.detail_semaphore_subtitle),
                            modifier = Modifier.weight(1f),
                        )
                        val guideDescription = stringResource(R.string.detail_access_guide_open)
                        IconButton(
                            onClick = onOpenAccessGuide,
                            modifier = Modifier
                                .size(Dimens.minimumTouchTarget)
                                .semantics { contentDescription = guideDescription },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    VehicleTrafficLightCard(summaries = destination.vehicleAccess)
                    CarrierSignalCard(signal = destination.carrierSignal)
                    SiteReportCard(
                        site = site,
                        onOpenReport = onOpenReportSheet,
                    )
                }
            }
            item(key = "coordinates") {
                Column(
                    modifier = Modifier.padding(
                        horizontal = Dimens.cardPadding,
                        vertical = Dimens.itemGap,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    SectionHeader(
                        title = stringResource(R.string.detail_arrive_title),
                        eyebrow = stringResource(R.string.detail_arrive_eyebrow),
                        subtitle = stringResource(R.string.detail_arrive_subtitle),
                    )
                    ParkingCard(
                        destination = destination,
                        onWaze = onWaze,
                        onGoogleMaps = onGoogleMaps,
                    )
                    AttractionCard(destination = destination)
                }
            }
            item(key = "map") {
                Column(
                    modifier = Modifier.padding(
                        horizontal = Dimens.cardPadding,
                        vertical = Dimens.itemGap,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    SectionHeader(
                        title = stringResource(R.string.destination_map_title),
                        eyebrow = null,
                        subtitle = null,
                    )
                    val defaultRouteName = stringResource(R.string.map_reference_route_name)
                    DestinationMapSection(
                        destination = destination,
                        referenceRoutes = referenceRoutes,
                        curatedTracks = curatedTracks,
                        pois = pois,
                        drawState = drawState,
                        isExpanded = isMapExpanded,
                        mapViewportSlot = mapViewportSlot,
                        onUndoDrawPoint = onUndoDrawPoint,
                        onSaveDrawRoute = { points ->
                            onSaveReferenceRoute(points, defaultRouteName)
                        },
                        onCancelDrawing = onCancelDrawing,
                    )
                }
            }
            item(key = "reviews") {
                Column(
                    modifier = Modifier.padding(
                        horizontal = Dimens.cardPadding,
                        vertical = Dimens.itemGap,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    SectionHeader(
                        title = stringResource(R.string.detail_reviews_title),
                        eyebrow = stringResource(R.string.detail_reviews_eyebrow),
                    )
                    if (reviews.isEmpty()) {
                        Text(
                            text = stringResource(R.string.detail_reviews_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        reviews.forEach { review -> ReviewCard(review) }
                    }
                }
            }
            // Sección condicional: sin guías asociados, el bloque desaparece.
            if (guides.isNotEmpty()) {
                item(key = "guides") {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = Dimens.cardPadding,
                            vertical = Dimens.itemGap,
                        ),
                        verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                    ) {
                        SectionHeader(
                            title = stringResource(R.string.detail_guides_title),
                            eyebrow = stringResource(R.string.detail_guides_eyebrow),
                        )
                        guides.forEach { guide ->
                            DestinationGuideCard(
                                guide = guide,
                                onWhatsApp = { onWhatsApp(guide) },
                            )
                        }
                        TextButton(onClick = onOpenAllGuides) {
                            Text(stringResource(R.string.detail_guides_view_all))
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
        ) {
            Box(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(
                        horizontal = Dimens.cardPadding,
                        vertical = Dimens.itemGap,
                    ),
            ) {
                PrimaryActionButton(
                    text = stringResource(R.string.action_plan_route),
                    onClick = { onPlanRoute(destination) },
                    icon = PanamaIcons.Route,
                )
            }
        }
    }
}

/** Fila compacta de guía local: monograma, titular, tarifa y contacto directo. */
@Composable
private fun DestinationGuideCard(
    guide: LocalGuide,
    onWhatsApp: () -> Unit,
) {
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GuideInitials(name = guide.name)
                Spacer(modifier = Modifier.width(Dimens.itemGap))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = guide.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (guide.verified) {
                        TonalTag(
                            text = stringResource(R.string.guides_verified),
                            tone = Tone.Tertiary,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(Dimens.itemGap))
                Text(
                    text = usdLabel(guide.rateUsdCents),
                    style = MetricType.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = guide.headline,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(
                onClick = onWhatsApp,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.innerCorner),
            ) {
                Icon(
                    imageVector = PanamaIcons.Chat,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.guides_whatsapp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun GuideInitials(name: String) {
    val initials = remember(name) {
        name.split(' ')
            .asSequence()
            .mapNotNull { part -> part.firstOrNull()?.uppercaseChar() }
            .take(2)
            .joinToString(separator = "")
    }
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = CircleShape,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .padding(Dimens.tightGap),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun DetailHero(destination: Destination) {
    PhotoHero(
        imageUrl = destination.heroImageUrl,
        contentDescription = stringResource(R.string.photo_of, destination.name),
        height = Dimens.detailHeroHeight,
        seed = destination.id,
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(Dimens.overlayPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            OverlayTag(text = destination.ecosystem.displayName())
            Text(
                text = destination.name,
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
            )
            Text(
                text = destination.province,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = PanamaIcons.Star,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Color.White,
                )
                Text(
                    text = ratingOverlayLabel(destination.averageRating, destination.reviewCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun ParkingCard(
    destination: Destination,
    onWaze: (Destination) -> Unit,
    onGoogleMaps: (Destination) -> Unit,
) {
    CoordinateCard(
        title = stringResource(R.string.detail_parking_title),
        subtitle = stringResource(R.string.detail_parking_subtitle),
        coordinates = destination.parking.formatted,
        accent = true,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
            MapButton(
                text = stringResource(R.string.action_waze),
                onClick = { onWaze(destination) },
                modifier = Modifier.weight(1f),
            )
            MapButton(
                text = stringResource(R.string.action_google_maps),
                onClick = { onGoogleMaps(destination) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AttractionCard(destination: Destination) {
    CoordinateCard(
        title = stringResource(R.string.detail_attraction_title),
        subtitle = stringResource(R.string.detail_attraction_subtitle),
        coordinates = destination.attraction.formatted,
        accent = false,
    ) {
        Text(
            text = stringResource(
                R.string.detail_attraction_walk,
                distanceLabel(destination.walkDistanceMeters),
                destination.walkMinutes,
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CoordinateCard(
    title: String,
    subtitle: String,
    coordinates: String,
    accent: Boolean,
    content: @Composable () -> Unit,
) {
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = if (accent) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = PanamaIcons.Pin,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = coordinates,
                style = MetricType.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            content()
        }
    }
}

@Composable
private fun MapButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(Dimens.minimumTouchTarget),
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ReviewCard(review: DestinationReview) {
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = review.authorName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = review.authorRole,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StarRating(rating = review.rating)
            }
            Text(
                text = review.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.detail_review_visit, review.visitLabel),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

/** Cápsulas separadas por operadora: +Móvil y Tigo nunca se mezclan. */
@Composable
private fun CarrierSignalCard(signal: Map<Carrier, SignalLevel>) {
    if (signal.isEmpty()) return
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Text(
                text = stringResource(R.string.carrier_signal_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                CarrierCapsule(
                    label = stringResource(R.string.carrier_movil),
                    level = signal[Carrier.MOVIL],
                )
                CarrierCapsule(
                    label = stringResource(R.string.carrier_tigo),
                    level = signal[Carrier.TIGO],
                )
            }
            Text(
                text = stringResource(R.string.carrier_signal_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CarrierCapsule(label: String, level: SignalLevel?) {
    val resolved = level ?: SignalLevel.NONE
    val textRes = when (resolved) {
        SignalLevel.NONE -> R.string.signal_none
        SignalLevel.LOW -> R.string.signal_low
        SignalLevel.MEDIUM -> R.string.signal_medium
        SignalLevel.HIGH -> R.string.signal_high
    }
    TonalTag(
        text = "$label · ${stringResource(textRes)}",
        tone = when (resolved) {
            SignalLevel.NONE -> Tone.Neutral
            SignalLevel.LOW -> Tone.Tertiary
            SignalLevel.MEDIUM, SignalLevel.HIGH -> Tone.Primary
        },
    )
}

/** Botón de reporte en sitio: habilitado solo a ≤ 2 km del destino. */
@Composable
private fun SiteReportCard(
    site: SiteReportStatus,
    onOpenReport: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        val enabled = site.canReport
        Button(
            onClick = onOpenReport,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.detail_report_in_site))
        }
        if (!enabled) {
            Text(
                text = stringResource(R.string.detail_report_disabled_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InfoNotice(
            text = stringResource(R.string.detail_report_access_note),
            icon = PanamaIcons.Compass,
        )
    }
}

/** Diálogo sólido con la guía a plumilla de cada nivel vehicular. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccessGuideSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = Dimens.cardPadding,
                    vertical = Dimens.cardPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            SectionHeader(
                title = stringResource(R.string.detail_access_guide_title),
                eyebrow = null,
                subtitle = null,
            )
            AccessGuideLevel.entries.forEach { level ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(Dimens.cardCorner),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.cardPadding),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AccessLevelIllustration(level = level)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    when (level) {
                                        AccessGuideLevel.SEDAN -> R.string.detail_guide_sedan_title
                                        AccessGuideLevel.SUV -> R.string.detail_guide_suv_title
                                        AccessGuideLevel.FOUR_BY_FOUR -> R.string.detail_guide_4x4_title
                                        AccessGuideLevel.CLOSED -> R.string.detail_guide_closed_title
                                    },
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(
                                    when (level) {
                                        AccessGuideLevel.SEDAN -> R.string.detail_guide_sedan_note
                                        AccessGuideLevel.SUV -> R.string.detail_guide_suv_note
                                        AccessGuideLevel.FOUR_BY_FOUR -> R.string.detail_guide_4x4_note
                                        AccessGuideLevel.CLOSED -> R.string.detail_guide_closed_note
                                    },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(Dimens.itemGap))
        }
    }
}

/** Estado reportado por el usuario: con qué pasó, o vía cerrada. */
internal enum class SiteAccessChoice { SEDAN, SUV, FOUR_BY_FOUR, CLOSED }

/** Modal de reporte en sitio: estado + comentario + cobertura independiente. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SiteReportSheet(
    site: SiteReportStatus,
    onDismiss: () -> Unit,
    onSubmit: (VehicleType?, String?, SignalLevel?, SignalLevel?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var choice by rememberSaveable { mutableStateOf(SiteAccessChoice.SEDAN) }
    var comment by rememberSaveable { mutableStateOf("") }
    var movilLevel by rememberSaveable { mutableStateOf<SignalLevel?>(null) }
    var tigoLevel by rememberSaveable { mutableStateOf<SignalLevel?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            SectionHeader(
                title = stringResource(R.string.detail_report_title),
                eyebrow = null,
                subtitle = null,
            )

            SiteAccessChoice.entries.forEach { option ->
                val selected = choice == option
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = {
                            choice = option
                        },
                    )
                    Text(
                        text = stringResource(
                            when (option) {
                                SiteAccessChoice.SEDAN -> R.string.detail_report_option_sedan
                                SiteAccessChoice.SUV -> R.string.detail_report_option_suv
                                SiteAccessChoice.FOUR_BY_FOUR -> R.string.detail_report_option_4x4
                                SiteAccessChoice.CLOSED -> R.string.detail_report_option_closed
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it.take(COMMENT_MAX_LENGTH) },
                label = { Text(stringResource(R.string.detail_report_comment_label)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
            )

            Text(
                text = stringResource(R.string.detail_report_signal_section),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                SignalVote(
                    label = stringResource(R.string.carrier_movil),
                    level = movilLevel,
                    onLevelChange = { movilLevel = it },
                    modifier = Modifier.weight(1f),
                )
                SignalVote(
                    label = stringResource(R.string.carrier_tigo),
                    level = tigoLevel,
                    onLevelChange = { tigoLevel = it },
                    modifier = Modifier.weight(1f),
                )
            }

            Button(
                onClick = {
                    val vehiclePassed = when (choice) {
                        SiteAccessChoice.SEDAN -> VehicleType.SEDAN
                        SiteAccessChoice.SUV -> VehicleType.SUV
                        SiteAccessChoice.FOUR_BY_FOUR -> VehicleType.FOUR_BY_FOUR
                        SiteAccessChoice.CLOSED -> null
                    }
                    onSubmit(
                        vehiclePassed,
                        comment.trim().takeIf { it.isNotEmpty() },
                        movilLevel,
                        tigoLevel,
                    )
                },
                enabled = site.canReport,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.detail_report_submit))
            }
        }
    }
}

/** Voto de cobertura por operadora: independiente y opcional. */
@Composable
private fun SignalVote(
    label: String,
    level: SignalLevel?,
    onLevelChange: (SignalLevel?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            SignalLevel.entries.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "$label: ${option.name}" },
                    horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = level == option,
                        onClick = { onLevelChange(if (level == option) null else option) },
                    )
                    Text(
                        text = stringResource(
                            when (option) {
                                SignalLevel.NONE -> R.string.signal_none
                                SignalLevel.LOW -> R.string.signal_low
                                SignalLevel.MEDIUM -> R.string.signal_medium
                                SignalLevel.HIGH -> R.string.signal_high
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private const val COMMENT_MAX_LENGTH = 200
private val BACKGROUND_BLUR = 16.dp

/** La caminata es la celda protagonista del bento: ocupa más ancho. */
private const val WALK_CELL_WEIGHT = 1.4f

/** Velocidad de la portada respecto al scroll: medio paso (parallax). */
private const val PARALLAX_FACTOR = 0.5f

/**
 * Bento de métricas del destino: celdas tonales de tamaño variable (la
 * caminata manda), desnivel compacto y semáforo vehicular en chips. Sin
 * bordes ni translucidez: solo superficies y esquinas generosas.
 */
@Composable
private fun DestinationMetricsBento(destination: Destination) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
            BentoCell(
                title = stringResource(R.string.destination_metric_walk_title),
                value = distanceLabel(destination.walkDistanceMeters),
                detail = stringResource(
                    R.string.destination_metric_walk_minutes,
                    destination.walkMinutes,
                ),
                valueStyle = MetricType.Large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                corner = Dimens.cardCorner,
                modifier = Modifier.weight(WALK_CELL_WEIGHT),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            ) {
                BentoCell(
                    title = stringResource(R.string.destination_metric_elevation_title),
                    value = elevationLabel(destination.elevationGainMeters),
                    valueStyle = MetricType.Medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    corner = Dimens.innerCorner,
                    modifier = Modifier.fillMaxWidth(),
                )
                TonalTag(
                    text = destination.recommendedVehicle.displayName(),
                    tone = Tone.Primary,
                    modifier = Modifier.align(Alignment.Start),
                )
            }
        }
        VehicleAccessCell(destination = destination)
    }
}

/** Celda tonal del bento: título, métrica monoespaciada y detalle opcional. */
@Composable
private fun BentoCell(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    valueStyle: TextStyle = MetricType.Medium,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    corner: Dp = Dimens.innerCorner,
) {
    ThemeAwareCard(
        modifier = modifier,
        baseColor = color,
        shape = RoundedCornerShape(corner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = valueStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Semáforo vehicular compacto: chip por vehículo con punto de estado. */
@Composable
private fun VehicleAccessCell(destination: Destination) {
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Text(
                text = stringResource(R.string.destination_metric_vehicle_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VehicleType.entries.forEach { vehicle ->
                    VehicleSemaphoreChip(
                        vehicle = vehicle,
                        status = destination.vehicleAccess[vehicle]?.status,
                    )
                }
            }
        }
    }
}

/** Chip Sedán/SUV/4x4 con punto de color según el veredicto comunitario. */
@Composable
private fun VehicleSemaphoreChip(
    vehicle: VehicleType,
    status: AccessStatus?,
) {
    val resolved = status ?: AccessStatus.CAUTION
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.itemGap, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(color = accessStatusColor(resolved), shape = CircleShape),
            )
            Text(
                text = vehicle.displayName(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

/**
 * Doble flujo turista / guía:
 * - Por cuenta propia: trazo GPX real verificable (cuando existe), terreno
 *   y precauciones claras; tocar cada tramo abre `TrackDetailSheet` con Cubitt.
 * - Con guía local: botón visible y discreto que no estorba al viajero
 *   independiente (`Contactar guía` / `Ver guías de esta zona`).
 */
@Composable
private fun TouristGuideFlowCard(
    curatedTracks: List<CuratedGpxTrack>,
    primaryGuide: LocalGuide?,
    onOpenCuratedTrack: (CuratedGpxTrack) -> Unit,
    onContactGuide: (LocalGuide) -> Unit,
    onViewZoneGuides: () -> Unit,
) {
    ThemeAwareCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Text(
                    text = stringResource(R.string.detail_self_guided_eyebrow),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (curatedTracks.isNotEmpty()) {
                    TonalTag(
                        text = stringResource(R.string.detail_self_guided_gpx_badge),
                        tone = Tone.Primary,
                    )
                }
            }
            Text(
                text = stringResource(R.string.detail_self_guided_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.detail_self_guided_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (curatedTracks.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.silampa_tracks_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.silampa_tracks_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                curatedTracks.forEach { track ->
                    Surface(
                        onClick = { onOpenCuratedTrack(track) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(Dimens.innerCorner),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.itemGap, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${distanceLabel(track.distanceMeters)} · " +
                                        "${durationLabel(track.durationMillis)} · " +
                                        elevationLabel(track.elevationGainMeters),
                                    style = MetricType.Small,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TonalTag(
                                text = stringResource(
                                    R.string.cubitt_elevation_max_value,
                                    track.cubittMetrics.maxElevationMeters ?: 0,
                                ),
                                tone = Tone.Secondary,
                                style = MetricType.Small,
                            )
                        }
                    }
                }
            }

            // Botón discreto para ir con guía local sin estorbar al viajero independiente.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (primaryGuide != null) {
                    FilledTonalButton(
                        onClick = { onContactGuide(primaryGuide) },
                        shape = RoundedCornerShape(Dimens.innerCorner),
                    ) {
                        Icon(
                            imageVector = PanamaIcons.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.detail_contact_guide_action),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                TextButton(onClick = onViewZoneGuides) {
                    Text(
                        text = stringResource(R.string.detail_view_zone_guides_action),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
