package com.panamatrip.app.features.trackrecorder.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Kayaking
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.withResumed
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.EmptyState
import com.panamatrip.app.core.designsystem.component.ErrorState
import com.panamatrip.app.core.designsystem.component.InfoNotice
import com.panamatrip.app.core.designsystem.component.PrimaryActionButton
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.component.SecondaryActionButton
import com.panamatrip.app.core.designsystem.component.SectionHeader
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.durationLabel
import com.panamatrip.app.core.designsystem.labels.elevationLabel
import com.panamatrip.app.core.designsystem.labels.speedLabel
import com.panamatrip.app.core.designsystem.labels.trackTimestampLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.core.ui.noticeTextRes
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.health.HealthConnectAvailability
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.model.RecorderStatus
import com.panamatrip.app.domain.model.TrackActivity
import com.panamatrip.app.domain.model.TrackStatus
import com.panamatrip.app.domain.repository.ExportFormat
import com.panamatrip.app.features.saved.ui.TrackDetailSheet
import com.panamatrip.app.features.saved.ui.TrackExportSheet
import com.panamatrip.app.features.saved.ui.rememberTrackShareLauncher
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@Composable
fun TrackRecorderRoute(
    container: AppContainer,
    onBack: () -> Unit,
    onTrackSaved: (String) -> Unit = {},
) {
    val viewModel: TrackRecorderViewModel = viewModel(
        factory = TrackRecorderViewModel.factory(container),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val healthState by container.healthConnectRepository.state.collectAsStateWithLifecycle()
    val savedTrackId by viewModel.savedTrackId.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val resources = LocalResources.current
    val context = LocalContext.current
    val haptics = rememberPanamaHaptics()
    val scope = rememberCoroutineScope()
    val shareTrack = rememberTrackShareLauncher()
    val lifecycleOwner = LocalLifecycleOwner.current
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var auxiliaryPermissionsAsked by rememberSaveable { mutableStateOf(false) }
    var pendingStartAfterPermission by remember { mutableStateOf(false) }

    // Resumen congelado al pulsar Finalizar: alimenta la hoja de cierre antes
    // de abrir el compositor. Sin snapshot activo se navega como antes.
    var postRouteSummary by remember { mutableStateOf<PostRouteSummary?>(null) }
    var pendingNavTrackId by remember { mutableStateOf<String?>(null) }
    var exportTrackId by remember { mutableStateOf<String?>(null) }
    var openedTrack by remember { mutableStateOf<RecordedTrackUi?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            snackbarHostState.showSnackbar(resources.getString(notice.noticeTextRes()))
        }
    }

    // Al cerrar la grabación se congela el resumen; la navegación al
    // compositor espera a que el usuario cierre la hoja de resumen.
    LaunchedEffect(viewModel) {
        viewModel.savedTrackId.filterNotNull().collect { trackId ->
            if (postRouteSummary == null) {
                viewModel.consumeSavedTrack()
                onTrackSaved(trackId)
            } else {
                pendingNavTrackId = trackId
            }
        }
    }

    val continueToComposer: () -> Unit = {
        val trackId = pendingNavTrackId
        postRouteSummary = null
        pendingNavTrackId = null
        if (trackId != null) {
            viewModel.consumeSavedTrack()
            onTrackSaved(trackId)
        }
    }

    // Exporta vía repositorio y comparte; éxito y error por snackbar raíz.
    val runExport: (String, ExportFormat) -> Unit = { trackId, format ->
        scope.launch {
            viewModel.exportTrack(trackId, format)
                .onSuccess { file ->
                    shareTrack(file, format)
                    snackbarHostState.showSnackbar(resources.getString(R.string.saved_export_success))
                }
                .onFailure {
                    snackbarHostState.showSnackbar(resources.getString(R.string.saved_export_error))
                }
        }
    }

    // En Android 14–17 el callback de permisos corre antes de volver a RESUMED;
    // esperar a RESUMED evita ForegroundServiceStartNotAllowedException.
    LaunchedEffect(pendingStartAfterPermission, lifecycleOwner) {
        if (pendingStartAfterPermission) {
            lifecycleOwner.lifecycle.withResumed {
                pendingStartAfterPermission = false
                viewModel.start()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = context.hasLocationPermission() ||
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        permissionDenied = !granted
        if (granted) {
            pendingStartAfterPermission = true
        }
    }

    TrackRecorderScreen(
        state = state,
        permissionDenied = permissionDenied,
        healthConnectReady = healthState.canReadTelemetry,
        onBack = onBack,
        onStart = {
            haptics.confirm()
            val needsLocation = !context.hasLocationPermission()
            val needsSteps = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACTIVITY_RECOGNITION,
                ) != PackageManager.PERMISSION_GRANTED
            val needsNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            val shouldAskAuxiliary = !auxiliaryPermissionsAsked && (needsSteps || needsNotifications)
            if (!needsLocation && !shouldAskAuxiliary) {
                permissionDenied = false
                viewModel.start()
            } else {
                if (shouldAskAuxiliary) auxiliaryPermissionsAsked = true
                permissionLauncher.launch(
                    buildList {
                        if (needsLocation) {
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                        if (needsSteps) add(Manifest.permission.ACTIVITY_RECOGNITION)
                        if (needsNotifications) add(Manifest.permission.POST_NOTIFICATIONS)
                    }.toTypedArray(),
                )
            }
        },
        onPause = {
            haptics.toggle(false)
            viewModel.pause()
        },
        onResume = {
            haptics.toggle(true)
            viewModel.resume()
        },
        onFinish = {
            haptics.confirm()
            val active = (state as? TrackRecorderUiState.Content)?.active
            postRouteSummary = active
                ?.takeIf { it.distanceMeters > 0 || it.pointCount > 0 }
                ?.let { snapshot ->
                    PostRouteSummary(
                        destinationName = snapshot.destinationName,
                        activity = snapshot.activity,
                        distanceMeters = snapshot.distanceMeters,
                        elevationGainMeters = snapshot.elevationGainMeters,
                        activeDurationMillis = snapshot.activeDurationMillis,
                        totalDurationMillis = System.currentTimeMillis() - snapshot.startedAtEpochMillis,
                        averageSpeedKmh = snapshot.averageSpeedKmh,
                    )
                }
            viewModel.finish()
        },
        onDiscard = {
            haptics.toggle(false)
            viewModel.discard()
        },
        onKeepRecovered = viewModel::keepRecovered,
        onDiscardRecovered = viewModel::discardRecovered,
        onRetry = viewModel::retry,
        onActivitySelected = viewModel::selectActivity,
        onExportTrack = { trackId -> exportTrackId = trackId },
        onOpenTrack = { track -> openedTrack = track },
    )

    openedTrack?.let { selected ->
        val recorded = remember(selected.id) {
            RecordedTrack(
                id = selected.id,
                destinationId = null,
                destinationName = selected.destinationName,
                startedAtEpochMillis = selected.startedAtEpochMillis,
                finishedAtEpochMillis = selected.startedAtEpochMillis + selected.activeDurationMillis,
                distanceMeters = selected.distanceMeters,
                activeDurationMillis = selected.activeDurationMillis,
                averageSpeedKmh = selected.averageSpeedKmh,
                elevationGainMeters = selected.elevationGainMeters,
                pointCount = 0,
                status = TrackStatus.COMPLETED,
                validWalkingDistanceMeters = selected.validWalkingDistanceMeters,
                stepCount = selected.stepCount,
                activity = selected.activity,
            )
        }
        val pointsFlow = remember(selected.id) {
            container.trackRepository.observeTrackPoints(selected.id)
        }
        TrackDetailSheet(
            track = recorded,
            pointsFlow = pointsFlow,
            healthConnectRepository = container.healthConnectRepository,
            onExport = { id ->
                openedTrack = null
                exportTrackId = id
            },
            onDismiss = { openedTrack = null },
        )
    }

    // Hoja de resumen post-ruta: bento de métricas + exportar o continuar.
    val summary = postRouteSummary
    if (summary != null && pendingNavTrackId != null) {
        PostRouteSummarySheet(
            summary = summary,
            onExport = {
                val trackId = pendingNavTrackId
                if (trackId != null) exportTrackId = trackId
            },
            onContinue = continueToComposer,
        )
    }

    if (exportTrackId != null) {
        TrackExportSheet(
            onDismiss = { exportTrackId = null },
            onExport = { format ->
                val trackId = exportTrackId
                exportTrackId = null
                if (trackId != null) runExport(trackId, format)
            },
        )
    }
}

@Composable
fun TrackRecorderScreen(
    state: TrackRecorderUiState,
    permissionDenied: Boolean,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    onKeepRecovered: () -> Unit = {},
    onDiscardRecovered: () -> Unit = {},
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    healthConnectReady: Boolean = false,
    onActivitySelected: (TrackActivity) -> Unit = {},
    onExportTrack: (String) -> Unit = {},
    onOpenTrack: (RecordedTrackUi) -> Unit = {},
) {
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    val mapController = rememberLiveTrackMapController()
    val activeTrack = (state as? TrackRecorderUiState.Content)?.active

    BackHandler(enabled = mapController.isExpanded) {
        mapController.isExpanded = false
    }

    // Misma instancia de MapView entre la tarjeta compacta y pantalla completa.
    val movableLiveMap = remember {
        movableContentOf<List<GeoPoint>, Modifier> { path, slotModifier ->
            LiveTrackMapViewport(
                path = path,
                controller = mapController,
                expandable = true,
                modifier = slotModifier,
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TrackRecorderHeader(
                active = activeTrack,
                onBack = onBack,
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
            )

            when (state) {
                TrackRecorderUiState.Loading -> ScreenLoading()
                is TrackRecorderUiState.Error -> ErrorState(
                    title = stringResource(R.string.error_title),
                    body = stringResource(R.string.error_body),
                    retryLabel = stringResource(R.string.error_retry),
                    onRetry = onRetry,
                    modifier = Modifier.padding(top = Dimens.sectionGap),
                )
                is TrackRecorderUiState.Content -> TrackRecorderContent(
                    content = state,
                    permissionDenied = permissionDenied,
                    healthConnectReady = healthConnectReady,
                    isMapExpanded = mapController.isExpanded,
                    mapSlot = { path, slotModifier -> movableLiveMap(path, slotModifier) },
                    onStart = onStart,
                    onPause = onPause,
                    onResume = onResume,
                    onFinish = onFinish,
                    onDiscard = { showDiscardDialog = true },
                    onKeepRecovered = onKeepRecovered,
                    onDiscardRecovered = onDiscardRecovered,
                    onActivitySelected = onActivitySelected,
                    onExportTrack = onExportTrack,
                    onOpenTrack = onOpenTrack,
                )
            }
        }

        // Modo mapa expandido a pantalla completa sin perder cronómetro ni trazo.
        if (mapController.isExpanded && activeTrack != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                movableLiveMap(activeTrack.path, Modifier.fillMaxSize())
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(Dimens.tightGap),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(50),
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = durationLabel(activeTrack.activeDurationMillis),
                            style = MetricType.Small,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = distanceLabel(activeTrack.distanceMeters),
                            style = MetricType.Small,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.recorder_discard_title)) },
            text = { Text(stringResource(R.string.recorder_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDiscard()
                    },
                ) {
                    Text(stringResource(R.string.recorder_discard_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun TrackRecorderHeader(
    active: ActiveTrackUi?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.cardPadding, vertical = Dimens.itemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = PanamaIcons.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                modifier = Modifier.size(Dimens.iconSize),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.recorder_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                text = stringResource(R.string.recorder_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (active != null) {
            TonalTag(
                text = stringResource(
                    if (active.status == RecorderStatus.RECORDING) {
                        R.string.recorder_status_recording
                    } else {
                        R.string.recorder_status_paused
                    },
                ),
                tone = if (active.status == RecorderStatus.RECORDING) {
                    Tone.Primary
                } else {
                    Tone.Tertiary
                },
            )
        }
    }
}

@Composable
private fun TrackRecorderContent(
    content: TrackRecorderUiState.Content,
    permissionDenied: Boolean,
    healthConnectReady: Boolean,
    isMapExpanded: Boolean,
    mapSlot: @Composable (List<GeoPoint>, Modifier) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    onKeepRecovered: () -> Unit,
    onDiscardRecovered: () -> Unit,
    onActivitySelected: (TrackActivity) -> Unit,
    onExportTrack: (String) -> Unit,
    onOpenTrack: (RecordedTrackUi) -> Unit,
) {
    val active = content.active
    val resumable = content.resumable
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = Dimens.cardPadding,
            end = Dimens.cardPadding,
            top = Dimens.tightGap,
            bottom = Dimens.sectionGap,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
    ) {
        if (permissionDenied) {
            item(key = "permission") {
                InfoNotice(text = stringResource(R.string.recorder_permission_needed))
            }
        }

        // Solo en Idle: el ViewModel anula `resumable` mientras hay sesión
        // activa, así el track en grabación nunca aparece como interrumpido.
        if (resumable != null && active == null) {
            item(key = "recover") {
                ResumeTrackCard(
                    track = resumable,
                    onKeep = onKeepRecovered,
                    onDiscard = onDiscardRecovered,
                )
            }
        }

        item(key = "status") {
            if (active == null) {
                RecorderIdleCard(
                    selectedActivity = content.selectedActivity,
                    healthConnectReady = healthConnectReady,
                    onSelectActivity = onActivitySelected,
                    onStart = onStart,
                )
            } else {
                ActiveTrackCard(active = active)
            }
        }

        if (active != null) {
            item(key = "map") {
                if (!isMapExpanded) {
                    ThemeAwareCard(
                        modifier = Modifier.fillMaxWidth(),
                        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(Dimens.cardCorner),
                    ) {
                        mapSlot(
                            active.path,
                            Modifier
                                .fillMaxWidth()
                                .height(240.dp),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                    )
                }
            }
            item(key = "controls") {
                RecorderControls(
                    active = active,
                    onPause = onPause,
                    onResume = onResume,
                    onFinish = onFinish,
                    onDiscard = onDiscard,
                )
            }
            item(key = "background") {
                InfoNotice(text = stringResource(R.string.recorder_background_notice))
            }
        }

        item(key = "history_header") {
            SectionHeader(
                title = stringResource(R.string.recorder_history_title),
                eyebrow = stringResource(R.string.recorder_history_eyebrow),
            )
        }

        if (content.history.isEmpty()) {
            item(key = "history_empty") {
                EmptyState(
                    title = stringResource(R.string.recorder_history_empty_title),
                    body = stringResource(R.string.recorder_history_empty_body),
                    icon = PanamaIcons.Route,
                )
            }
        } else {
            items(items = content.history, key = { it.id }) { track ->
                RecordedTrackRow(
                    track = track,
                    onOpen = { onOpenTrack(track) },
                    onExport = { onExportTrack(track.id) },
                )
            }
        }
    }
}

@Composable
private fun ResumeTrackCard(
    track: RecordedTrackUi,
    onKeep: () -> Unit,
    onDiscard: () -> Unit,
) {
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(R.string.recorder_recover_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.recorder_recover_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.recorder_history_meta,
                    distanceLabel(track.distanceMeters),
                    durationLabel(track.activeDurationMillis),
                ),
                style = MetricType.Small,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                text = trackTimestampLabel(track.startedAtEpochMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TonalTag(
                text = track.activity.displayName(),
                tone = Tone.Secondary,
                style = MetricType.Small,
                modifier = Modifier.align(Alignment.Start),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                PrimaryActionButton(
                    text = stringResource(R.string.recorder_recover_save),
                    onClick = onKeep,
                    icon = PanamaIcons.Check,
                    modifier = Modifier.weight(1f),
                )
                SecondaryActionButton(
                    text = stringResource(R.string.recorder_recover_discard),
                    onClick = onDiscard,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecorderIdleCard(
    selectedActivity: TrackActivity,
    healthConnectReady: Boolean,
    onSelectActivity: (TrackActivity) -> Unit,
    onStart: () -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(R.string.recorder_intro_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.recorder_intro_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TonalTag(
                text = stringResource(
                    if (healthConnectReady) {
                        R.string.health_recorder_watch_ready
                    } else {
                        R.string.health_recorder_phone_fallback
                    },
                ),
                tone = if (healthConnectReady) Tone.Primary else Tone.Neutral,
            )
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                Text(
                    text = stringResource(R.string.recorder_activity_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Caminata destacada como modo principal a ancho completo para
                // garantizar legibilidad total sin recorte de texto.
                ActivityCapsule(
                    activity = TrackActivity.CAMINATA,
                    selected = selectedActivity == TrackActivity.CAMINATA,
                    primaryMode = true,
                    onClick = {
                        haptics.segment()
                        onSelectActivity(TrackActivity.CAMINATA)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                ) {
                    TrackActivity.entries
                        .filter { it != TrackActivity.CAMINATA }
                        .forEach { activity ->
                            ActivityCapsule(
                                activity = activity,
                                selected = activity == selectedActivity,
                                primaryMode = false,
                                onClick = {
                                    haptics.segment()
                                    onSelectActivity(activity)
                                },
                            )
                        }
                }
            }
            PrimaryActionButton(
                text = stringResource(R.string.recorder_start),
                onClick = onStart,
                icon = PanamaIcons.Play,
            )
        }
    }
}

/** Cápsula del selector de actividad: tono sólido, sin bordes ni recortes. */
@Composable
private fun ActivityCapsule(
    activity: TrackActivity,
    selected: Boolean,
    primaryMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(),
        label = "activityContainer",
    )
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val icon = when (activity) {
        TrackActivity.CAMINATA -> Icons.Rounded.DirectionsWalk
        TrackActivity.BICICLETA -> Icons.Rounded.DirectionsBike
        TrackActivity.VEHICULO_4X4 -> Icons.Rounded.DirectionsCar
        TrackActivity.KAYAK -> Icons.Rounded.Kayaking
    }
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = Dimens.itemGap,
                vertical = if (primaryMode) 12.dp else 10.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(if (primaryMode) 20.dp else 18.dp),
            )
            Text(
                text = activity.displayName(),
                style = if (primaryMode) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp)
                },
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = if (primaryMode) Modifier.weight(1f) else Modifier,
            )
            if (primaryMode) {
                TonalTag(
                    text = stringResource(R.string.recorder_activity_primary_badge),
                    tone = if (selected) Tone.Primary else Tone.Neutral,
                )
            }
        }
    }
}

@Composable
private fun ActiveTrackCard(active: ActiveTrackUi) {
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = active.destinationName ?: stringResource(R.string.recorder_no_destination),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    R.string.recorder_started_at,
                    trackTimestampLabel(active.startedAtEpochMillis),
                    active.pointCount,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TonalTag(
                text = active.activity.displayName(),
                tone = Tone.Primary,
                style = MetricType.Small,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
                TrackStatTile(
                    label = stringResource(R.string.recorder_stat_distance),
                    value = distanceLabel(active.distanceMeters),
                    modifier = Modifier.weight(1f),
                )
                TrackStatTile(
                    label = stringResource(R.string.recorder_stat_time),
                    value = durationLabel(active.activeDurationMillis),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
                TrackStatTile(
                    label = stringResource(R.string.recorder_stat_speed),
                    value = speedLabel(active.averageSpeedKmh),
                    modifier = Modifier.weight(1f),
                )
                TrackStatTile(
                    label = stringResource(R.string.recorder_stat_elevation),
                    value = elevationLabel(active.elevationGainMeters),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
                TrackStatTile(
                    label = stringResource(R.string.recorder_stat_valid_distance),
                    value = distanceLabel(active.validWalkingDistanceMeters),
                    modifier = Modifier.weight(1f),
                )
                TrackStatTile(
                    label = stringResource(R.string.recorder_stat_steps),
                    value = if (active.stepCount > 0) {
                        active.stepCount.toString()
                    } else {
                        stringResource(R.string.recorder_steps_unavailable)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TrackStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.tightGap),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MetricType.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun RecorderControls(
    active: ActiveTrackUi,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
            SecondaryActionButton(
                text = stringResource(
                    if (active.status == RecorderStatus.RECORDING) {
                        R.string.recorder_pause
                    } else {
                        R.string.recorder_resume
                    },
                ),
                onClick = if (active.status == RecorderStatus.RECORDING) onPause else onResume,
                icon = if (active.status == RecorderStatus.RECORDING) {
                    PanamaIcons.Pause
                } else {
                    PanamaIcons.Play
                },
                modifier = Modifier.weight(1f),
            )
            PrimaryActionButton(
                text = stringResource(R.string.recorder_finish),
                onClick = onFinish,
                icon = PanamaIcons.Check,
                modifier = Modifier.weight(1f),
            )
        }
        TextButton(onClick = onDiscard, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.recorder_discard))
        }
    }
}

@Composable
private fun RecordedTrackRow(
    track: RecordedTrackUi,
    onOpen: () -> Unit,
    onExport: () -> Unit,
) {
    ThemeAwareCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Row(
            modifier = Modifier.padding(Dimens.itemGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Icon(
                imageVector = PanamaIcons.Route,
                contentDescription = null,
                modifier = Modifier.size(Dimens.iconSize),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = track.destinationName ?: stringResource(R.string.recorder_no_destination),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TonalTag(
                    text = track.activity.displayName(),
                    tone = Tone.Tertiary,
                    style = MetricType.Small,
                    modifier = Modifier.align(Alignment.Start),
                )
                Text(
                    text = trackTimestampLabel(track.startedAtEpochMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        R.string.recorder_history_meta,
                        distanceLabel(track.distanceMeters),
                        durationLabel(track.activeDurationMillis),
                    ),
                    style = MetricType.Small,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            TonalTag(
                text = elevationLabel(track.elevationGainMeters),
                tone = Tone.Secondary,
                style = MetricType.Small,
            )
            IconButton(onClick = onExport) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.track_export_title),
                    modifier = Modifier.size(Dimens.iconSize),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** Métricas congeladas al finalizar la grabación, para la hoja de cierre. */
private data class PostRouteSummary(
    val destinationName: String?,
    val activity: TrackActivity,
    val distanceMeters: Int,
    val elevationGainMeters: Int,
    val activeDurationMillis: Long,
    /** De startedAt a Finalizar: incluye pausas, a diferencia del activo. */
    val totalDurationMillis: Long,
    val averageSpeedKmh: Double,
)

/**
 * Hoja sólida de cierre: bento post-ruta (distancia y desnivel
 * protagonistas, tiempo activo vs tiempo de registro, velocidad) con
 * exportar la pista o continuar al compositor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostRouteSummarySheet(
    summary: PostRouteSummary,
    onExport: () -> Unit,
    onContinue: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onContinue,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            SectionHeader(
                title = stringResource(R.string.recorder_summary_title),
                eyebrow = null,
                subtitle = null,
            )
            if (summary.destinationName != null) {
                Text(
                    text = summary.destinationName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            TonalTag(
                text = summary.activity.displayName(),
                tone = Tone.Primary,
                style = MetricType.Small,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
                BentoStatTile(
                    label = stringResource(R.string.recorder_stat_distance),
                    value = distanceLabel(summary.distanceMeters),
                    valueStyle = MetricType.Large,
                    modifier = Modifier.weight(DISTANCE_CELL_WEIGHT),
                )
                BentoStatTile(
                    label = stringResource(R.string.recorder_stat_elevation),
                    value = elevationLabel(summary.elevationGainMeters),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
                BentoStatTile(
                    label = stringResource(R.string.recorder_stat_time),
                    value = durationLabel(summary.activeDurationMillis),
                    modifier = Modifier.weight(1f),
                )
                BentoStatTile(
                    label = stringResource(R.string.recorder_stat_total_time),
                    value = durationLabel(summary.totalDurationMillis),
                    modifier = Modifier.weight(1f),
                )
            }
            BentoStatTile(
                label = stringResource(R.string.recorder_stat_speed),
                value = speedLabel(summary.averageSpeedKmh),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                SecondaryActionButton(
                    text = stringResource(R.string.track_export_title),
                    onClick = onExport,
                    modifier = Modifier.weight(1f),
                )
                PrimaryActionButton(
                    text = stringResource(R.string.recorder_summary_continue),
                    onClick = onContinue,
                    icon = PanamaIcons.Check,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Celda bento de métrica: etiqueta, valor monoespaciado y tono alto. */
@Composable
private fun BentoStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueStyle: TextStyle = MetricType.Medium,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.tightGap),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = valueStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private const val DISTANCE_CELL_WEIGHT = 1.3f

private fun Context.hasLocationPermission(): Boolean {
    val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
    val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
    return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
}
