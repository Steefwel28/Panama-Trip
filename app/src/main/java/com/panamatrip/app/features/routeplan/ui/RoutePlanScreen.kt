package com.panamatrip.app.features.routeplan.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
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
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.intents.MapIntents
import com.panamatrip.app.core.intents.launchFirstAvailable
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.core.ui.noticeTextRes
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.logistics.ScheduleTimeMode
import com.panamatrip.app.domain.model.Destination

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
            context.launchFirstAvailable(MapIntents.waze(destination.parking))
        },
        onGoogleMaps = { destination ->
            context.launchFirstAvailable(MapIntents.googleMaps(destination.parking, destination.name))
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
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            RouteHeader(
                canChangeDestination = state is RoutePlanUiState.Content,
                onBack = onBack,
                onChangeDestination = onExplore,
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
            )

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
                    modifier = Modifier.padding(top = Dimens.tightGap),
                )
                is RoutePlanUiState.Content -> RoutePlanContent(
                    content = state,
                    onWaze = onWaze,
                    onGoogleMaps = onGoogleMaps,
                    onExplore = onExplore,
                    onSelectFuel = onSelectFuel,
                    onSetSurcharge = onSetSurcharge,
                    onSelectScheduleMode = onSelectScheduleMode,
                    onSelectScheduleTime = onSelectScheduleTime,
                    onSelectOrigin = onSelectOrigin,
                    onSavePlan = onSavePlan,
                    onOpenRecorder = { onOpenRecorder(state.destination.id) },
                )
            }
        }

    }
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
            .padding(horizontal = Dimens.cardPadding, vertical = Dimens.itemGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        val backAction = onBack ?: onChangeDestination.takeIf { canChangeDestination }
        if (backAction != null) {
            IconButton(onClick = backAction) {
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
            )
        }
        if (canChangeDestination) {
            FilledTonalButton(
                onClick = onChangeDestination,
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
                )
            }
        }
    }
}

@Composable
private fun RoutePlanContent(
    content: RoutePlanUiState.Content,
    onWaze: (Destination) -> Unit,
    onGoogleMaps: (Destination) -> Unit,
    onExplore: () -> Unit,
    onSelectFuel: (FuelType) -> Unit,
    onSetSurcharge: (Boolean) -> Unit,
    onSelectScheduleMode: (ScheduleTimeMode) -> Unit,
    onSelectScheduleTime: (Int, Int) -> Unit,
    onSelectOrigin: (OriginMode) -> Unit,
    onSavePlan: () -> Unit,
    onOpenRecorder: () -> Unit,
) {
    val destination = content.destination
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(
            start = Dimens.cardPadding,
            end = Dimens.cardPadding,
            top = Dimens.tightGap,
            bottom = Dimens.sectionGap,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
    ) {
        item(key = "destination") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = destination.name,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.route_header_summary,
                        destination.province,
                        destination.summary,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "map") {
            ParkingMapPanel(destination = destination)
        }

        item(key = "origin") {
            OriginSelector(
                content = content,
                onSelectOrigin = onSelectOrigin,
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

        item(key = "recorder") {
            RecorderEntryCard(onOpenRecorder = onOpenRecorder)
        }

        item(key = "details_header") {
            SectionHeader(
                title = stringResource(R.string.route_logistics_title),
                eyebrow = stringResource(R.string.route_logistics_eyebrow),
            )
        }

        item(key = "details") {
            RouteDetailsCard(content = content)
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
