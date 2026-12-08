package com.panamatrip.app.features.trackrecorder.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.core.ui.noticeTextRes
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.model.RecorderStatus
import com.panamatrip.app.domain.model.TrackActivity
import kotlinx.coroutines.flow.filterNotNull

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
    val savedTrackId by viewModel.savedTrackId.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val resources = LocalResources.current
    val context = LocalContext.current
    val haptics = rememberPanamaHaptics()
    var permissionDenied by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            snackbarHostState.showSnackbar(resources.getString(notice.noticeTextRes()))
        }
    }

    // Al cerrar la grabación se abre el compositor con la ruta y el material
    // capturado durante el recorrido ya cargados.
    LaunchedEffect(viewModel) {
        viewModel.savedTrackId.filterNotNull().collect { trackId ->
            viewModel.consumeSavedTrack()
            onTrackSaved(trackId)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = context.hasLocationPermission() ||
            grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        permissionDenied = !granted
        if (granted) viewModel.start()
    }

    TrackRecorderScreen(
        state = state,
        permissionDenied = permissionDenied,
        onBack = onBack,
        onStart = {
            haptics.confirm()
            val needsLocation = !context.hasLocationPermission()
            val needsSteps = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACTIVITY_RECOGNITION,
                ) != PackageManager.PERMISSION_GRANTED
            if (!needsLocation && !needsSteps) {
                permissionDenied = false
                viewModel.start()
            } else {
                permissionLauncher.launch(
                    buildList {
                        if (needsLocation) {
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                        if (needsSteps) add(Manifest.permission.ACTIVITY_RECOGNITION)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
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
    )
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
    onActivitySelected: (TrackActivity) -> Unit = {},
) {
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TrackRecorderHeader(
                active = (state as? TrackRecorderUiState.Content)?.active,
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
                    onStart = onStart,
                    onPause = onPause,
                    onResume = onResume,
                    onFinish = onFinish,
                    onDiscard = { showDiscardDialog = true },
                    onKeepRecovered = onKeepRecovered,
                    onDiscardRecovered = onDiscardRecovered,
                    onActivitySelected = onActivitySelected,
                )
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
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    onKeepRecovered: () -> Unit,
    onDiscardRecovered: () -> Unit,
    onActivitySelected: (TrackActivity) -> Unit,
) {
    val active = content.active
    val resumable = content.resumable
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
                    onSelectActivity = onActivitySelected,
                    onStart = onStart,
                )
            } else {
                ActiveTrackCard(active = active)
            }
        }

        if (active != null) {
            item(key = "map") {
                LiveTrackMap(path = active.path)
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
                RecordedTrackRow(track = track)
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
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

@Composable
private fun RecorderIdleCard(
    selectedActivity: TrackActivity,
    onSelectActivity: (TrackActivity) -> Unit,
    onStart: () -> Unit,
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
                text = stringResource(R.string.recorder_intro_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.recorder_intro_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                Text(
                    text = stringResource(R.string.recorder_activity_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    TrackActivity.entries.forEach { activity ->
                        ActivityCapsule(
                            activity = activity,
                            selected = activity == selectedActivity,
                            onClick = {
                                haptics.segment()
                                onSelectActivity(activity)
                            },
                            modifier = Modifier.weight(1f),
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

/** Cápsula compacta del selector de actividad: tono sólido, sin bordes. */
@Composable
private fun ActivityCapsule(
    activity: TrackActivity,
    selected: Boolean,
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
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Text(
            text = activity.displayName(),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = Dimens.tightGap, vertical = Dimens.tightGap),
        )
    }
}

@Composable
private fun ActiveTrackCard(active: ActiveTrackUi) {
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
private fun RecordedTrackRow(track: RecordedTrackUi) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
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
        }
    }
}

private fun Context.hasLocationPermission(): Boolean {
    val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
    val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
    return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
}
