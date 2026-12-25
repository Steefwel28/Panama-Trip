package com.panamatrip.app.features.settings.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Watch
import androidx.health.connect.client.PermissionController
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.datastore.ThemeMode
import com.panamatrip.app.core.designsystem.component.InfoNotice
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.shortLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.LocalThemeStyleTokens
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.core.designsystem.theme.ThemeAwareDivider
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.data.health.HealthConnectDataSource
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.currency.AppCurrency
import com.panamatrip.app.domain.health.HealthConnectAvailability
import com.panamatrip.app.domain.health.HealthSyncState
import com.panamatrip.app.domain.health.TelemetrySource
import com.panamatrip.app.domain.i18n.AppLanguage
import com.panamatrip.app.domain.logistics.FuelCalculator
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.UpdateCheckOutcome
import com.panamatrip.app.domain.repository.UpdateStatus
import com.panamatrip.app.domain.theme.AppThemeStyle
import com.panamatrip.app.domain.theme.ThemeResolver
import java.util.concurrent.TimeUnit

private enum class SettingsSheet {
    APPEARANCE,
    LANGUAGE,
    CURRENCY,
    ALERTS,
    HEALTH,
    PRIVACY,
}

@Composable
fun SettingsRoute(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val updateNotice by viewModel.updateNotice.collectAsStateWithLifecycle()
    val appliedNotice by viewModel.appliedNotice.collectAsStateWithLifecycle()
    val healthNotice by viewModel.healthNotice.collectAsStateWithLifecycle()
    val snackbarHost = LocalSnackbarHostState.current
    val resources = LocalResources.current
    val context = LocalContext.current

    val healthPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract(),
    ) { _ ->
        viewModel.refreshHealthStatus()
        viewModel.syncHealthConnect()
    }

    LaunchedEffect(updateNotice) {
        updateNotice?.let { outcome ->
            snackbarHost.showSnackbar(resources.getString(updateOutcomeTextRes(outcome)))
            viewModel.consumeUpdateNotice()
        }
    }

    LaunchedEffect(appliedNotice) {
        if (appliedNotice) {
            snackbarHost.showSnackbar(resources.getString(R.string.settings_applied_notice))
            viewModel.consumeAppliedNotice()
        }
    }

    LaunchedEffect(healthNotice) {
        healthNotice?.let { source ->
            val msgRes = if (source == TelemetrySource.PHONE_SENSORS) {
                R.string.health_sync_fallback
            } else {
                R.string.health_sync_done
            }
            snackbarHost.showSnackbar(resources.getString(msgRes))
            viewModel.consumeHealthNotice()
        }
    }

    SettingsScreen(
        state = state,
        appVersion = container.appVersion,
        onBack = onBack,
        onSelectThemeMode = viewModel::selectThemeMode,
        onSelectThemeStyle = viewModel::selectThemeStyle,
        onSelectLanguage = viewModel::selectLanguage,
        onSelectCurrency = viewModel::selectCurrency,
        onSetPreferredVehicle = viewModel::selectPreferredVehicle,
        onSetPreferredFuel = viewModel::selectPreferredFuelType,
        onSetCashAlerts = viewModel::setCashAlerts,
        onDiscardChanges = viewModel::discardPendingChanges,
        onApplyChanges = viewModel::applyPendingChanges,
        onCheckUpdates = viewModel::checkForUpdates,
        onRequestHealthPermissions = {
            val perms = viewModel.healthRequiredPermissions
            if (perms.isNotEmpty()) {
                runCatching { healthPermissionLauncher.launch(perms) }
            }
        },
        onSyncHealth = viewModel::syncHealthConnect,
        onOpenHealthProvider = {
            val uri = Uri.parse(
                "market://details?id=${HealthConnectDataSource.PROVIDER_PACKAGE}",
            )
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                .onFailure {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://play.google.com/store/apps/details?id=${HealthConnectDataSource.PROVIDER_PACKAGE}"),
                            ),
                        )
                    }
                }
        },
        onWipeAllData = viewModel::wipeAllData,
        onWipeConsumed = viewModel::consumeWipeResult,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    appVersion: String,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectThemeStyle: (AppThemeStyle) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectCurrency: (AppCurrency) -> Unit,
    onSetPreferredVehicle: (VehicleType) -> Unit,
    onSetPreferredFuel: (FuelType) -> Unit,
    onSetCashAlerts: (Boolean) -> Unit,
    onDiscardChanges: () -> Unit,
    onApplyChanges: () -> Unit,
    onCheckUpdates: () -> Unit,
    onRequestHealthPermissions: () -> Unit = {},
    onSyncHealth: () -> Unit = {},
    onOpenHealthProvider: () -> Unit = {},
    onWipeAllData: () -> Unit,
    onWipeConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPanamaHaptics()
    var activeSheet by rememberSaveable { mutableStateOf<SettingsSheet?>(null) }
    var showReviewDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showLegal by rememberSaveable { mutableStateOf<String?>(null) }

    when (state) {
        SettingsUiState.Loading -> ScreenLoading(modifier = modifier)
        is SettingsUiState.Content -> {
            val resolvedDraft = ThemeResolver.resolve(
                mode = state.themeMode,
                selectedStyle = state.themeStyle,
                isSystemInDarkTheme = isSystemInDarkTheme(),
            )
            val modeLabel = themeModeLabel(state.themeMode)
            val styleLabel = themeStyleLabel(state.themeStyle)
            val appearanceSummary = if (resolvedDraft.isOled) {
                stringResource(R.string.settings_appearance_summary_oled)
            } else {
                stringResource(R.string.settings_appearance_summary_styled, modeLabel, styleLabel)
            }
            val languageSummary = stringResource(
                R.string.settings_language_summary,
                state.appLanguage.nativeName,
                state.appLanguage.codeLabel,
            )
            val currencySummary = stringResource(
                R.string.settings_currency_summary,
                currencyNameLabel(state.preferredCurrency),
                state.preferredCurrency.referenceRateLabel(),
            )
            val vehicleLabel = (state.preferredVehicle ?: VehicleType.SUV).displayName()
            val fuelLabel = (state.preferredFuelType ?: FuelType.GASOLINE_95).shortLabel()
            val alertsSummary = stringResource(
                if (state.cashAlertsEnabled) {
                    R.string.settings_alerts_cash_summary_on
                } else {
                    R.string.settings_alerts_cash_summary_off
                },
                vehicleLabel,
                fuelLabel,
            )

            Box(
                modifier = modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = Dimens.cardPadding)
                        .padding(
                            top = Dimens.tightGap,
                            bottom = if (state.hasPendingChanges) PENDING_BAR_CLEARANCE else Dimens.sectionGap,
                        ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    // ── Encabezado limpio ───────────────────────────────────
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape,
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.back_action),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.settings_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // ── Tarjeta superior rápida: Modo base ──────────────────
                    ThemeAwareCard(
                        modifier = Modifier.fillMaxWidth(),
                        baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Dimens.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                            ) {
                                Icon(
                                    imageVector = themeModeIcon(state.themeMode),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.settings_base_mode_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                TonalTag(
                                    text = modeLabel,
                                    tone = if (resolvedDraft.isOled) Tone.Tertiary else Tone.Primary,
                                )
                            }
                            Text(
                                text = stringResource(R.string.settings_base_mode_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            BaseModeSelector(
                                selected = state.themeMode,
                                onSelect = { mode ->
                                    haptics.segment()
                                    onSelectThemeMode(mode)
                                },
                            )
                            if (!resolvedDraft.themeSelectorEnabled) {
                                InfoNotice(
                                    text = stringResource(R.string.settings_oled_note, styleLabel),
                                    icon = Icons.Rounded.DarkMode,
                                )
                            }
                        }
                    }

                    // ── Personalización ─────────────────────────────────────
                    SettingsGroupLabel(text = stringResource(R.string.settings_section_personalization))
                    ThemeAwareCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SettingsGroupRow(
                                icon = Icons.Rounded.Palette,
                                title = stringResource(R.string.settings_appearance_title),
                                subtitle = appearanceSummary,
                                onClick = {
                                    haptics.segment()
                                    activeSheet = SettingsSheet.APPEARANCE
                                },
                            )
                            ThemeAwareDivider(
                                modifier = Modifier.padding(horizontal = Dimens.cardPadding),
                            )
                            SettingsGroupRow(
                                icon = Icons.Rounded.Language,
                                title = stringResource(R.string.settings_language_title),
                                subtitle = languageSummary,
                                onClick = {
                                    haptics.segment()
                                    activeSheet = SettingsSheet.LANGUAGE
                                },
                            )
                            ThemeAwareDivider(
                                modifier = Modifier.padding(horizontal = Dimens.cardPadding),
                            )
                            SettingsGroupRow(
                                icon = Icons.Rounded.CurrencyExchange,
                                title = stringResource(R.string.settings_currency_title),
                                subtitle = currencySummary,
                                onClick = {
                                    haptics.segment()
                                    activeSheet = SettingsSheet.CURRENCY
                                },
                            )
                        }
                    }

                    // ── Alertas ─────────────────────────────────────────────
                    SettingsGroupLabel(text = stringResource(R.string.settings_section_alerts))
                    ThemeAwareCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsGroupRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = stringResource(R.string.settings_alerts_route_title),
                            subtitle = alertsSummary,
                            onClick = {
                                haptics.segment()
                                activeSheet = SettingsSheet.ALERTS
                            },
                        )
                    }

                    // ── Salud y sensores (Health Connect + Cubitt) ──────────
                    val healthSummary = when {
                        state.health.availability == HealthConnectAvailability.AVAILABLE &&
                            state.health.permissionsGranted ->
                            stringResource(R.string.settings_health_summary_connected)
                        state.health.availability == HealthConnectAvailability.AVAILABLE &&
                            state.health.hasPartialPermissions ->
                            stringResource(
                                R.string.settings_health_summary_partial,
                                state.health.grantedPermissionsCount,
                                state.health.requiredPermissionsCount,
                            )
                        state.health.availability == HealthConnectAvailability.AVAILABLE ->
                            stringResource(R.string.settings_health_summary_pending)
                        else -> stringResource(R.string.settings_health_summary_unavailable)
                    }
                    SettingsGroupLabel(text = stringResource(R.string.settings_section_health))
                    ThemeAwareCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsGroupRow(
                            icon = Icons.Rounded.Watch,
                            title = stringResource(R.string.settings_health_title),
                            subtitle = healthSummary,
                            onClick = {
                                haptics.segment()
                                activeSheet = SettingsSheet.HEALTH
                            },
                        )
                    }

                    // ── Privacidad ──────────────────────────────────────────
                    SettingsGroupLabel(text = stringResource(R.string.settings_section_privacy))
                    ThemeAwareCard(modifier = Modifier.fillMaxWidth()) {
                        SettingsGroupRow(
                            icon = Icons.Rounded.PrivacyTip,
                            title = stringResource(R.string.settings_privacy_section),
                            subtitle = stringResource(R.string.settings_privacy_summary),
                            onClick = {
                                haptics.segment()
                                activeSheet = SettingsSheet.PRIVACY
                            },
                        )
                    }

                    // ── Actualizar (al final) ───────────────────────────────
                    val context = LocalContext.current
                    UpdateBlock(
                        state = state.update,
                        isChecking = state.isCheckingUpdate,
                        lastError = state.lastUpdateError,
                        appVersion = appVersion,
                        onCheck = onCheckUpdates,
                        onOpenUrl = { url ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        },
                    )
                }

                // ── Barra inferior flotante de cambios pendientes ───────────
                AnimatedVisibility(
                    visible = state.hasPendingChanges,
                    enter = slideInVertically(PanamaMotion.spatial()) { it } + fadeIn(PanamaMotion.spatial()),
                    exit = slideOutVertically(PanamaMotion.spatial()) { it } + fadeOut(PanamaMotion.spatial()),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = Dimens.cardPadding, vertical = Dimens.itemGap),
                ) {
                    PendingChangesBar(
                        pendingCount = state.pendingChangesCount,
                        onDiscard = {
                            haptics.toggle(false)
                            onDiscardChanges()
                        },
                        onReview = {
                            haptics.segment()
                            showReviewDialog = true
                        },
                        onApply = {
                            haptics.confirm()
                            onApplyChanges()
                        },
                    )
                }
            }

            // ── Hojas de sección (dentro de SettingsScreen) ─────────────────
            when (activeSheet) {
                SettingsSheet.APPEARANCE -> AppearanceSheet(
                    mode = state.themeMode,
                    style = state.themeStyle,
                    themeSelectorEnabled = resolvedDraft.themeSelectorEnabled,
                    onSelectMode = { mode ->
                        haptics.segment()
                        onSelectThemeMode(mode)
                    },
                    onSelectStyle = { style ->
                        haptics.segment()
                        onSelectThemeStyle(style)
                    },
                    onDismiss = { activeSheet = null },
                )
                SettingsSheet.LANGUAGE -> LanguageSheet(
                    selected = state.appLanguage,
                    onSelect = { language ->
                        haptics.segment()
                        onSelectLanguage(language)
                    },
                    onDismiss = { activeSheet = null },
                )
                SettingsSheet.CURRENCY -> CurrencySheet(
                    selected = state.preferredCurrency,
                    onSelect = { currency ->
                        haptics.segment()
                        onSelectCurrency(currency)
                    },
                    onDismiss = { activeSheet = null },
                )
                SettingsSheet.ALERTS -> AlertsRouteSheet(
                    preferredVehicle = state.preferredVehicle,
                    preferredFuelType = state.preferredFuelType,
                    cashAlertsEnabled = state.cashAlertsEnabled,
                    onSetPreferredVehicle = { vehicle ->
                        haptics.segment()
                        onSetPreferredVehicle(vehicle)
                    },
                    onSetPreferredFuel = { fuel ->
                        haptics.segment()
                        onSetPreferredFuel(fuel)
                    },
                    onSetCashAlerts = { enabled ->
                        haptics.toggle(enabled)
                        onSetCashAlerts(enabled)
                    },
                    onDismiss = { activeSheet = null },
                )
                SettingsSheet.HEALTH -> HealthDevicesSheet(
                    state = state.health,
                    onRequestPermissions = {
                        haptics.confirm()
                        onRequestHealthPermissions()
                    },
                    onSync = {
                        haptics.segment()
                        onSyncHealth()
                    },
                    onOpenProvider = {
                        haptics.segment()
                        onOpenHealthProvider()
                    },
                    onDismiss = { activeSheet = null },
                )
                SettingsSheet.PRIVACY -> PrivacySheet(
                    onOpenLegal = { key ->
                        activeSheet = null
                        showLegal = key
                    },
                    onRequestDelete = {
                        activeSheet = null
                        showDeleteConfirm = true
                    },
                    onDismiss = { activeSheet = null },
                )
                null -> Unit
            }

            if (showReviewDialog && state.hasPendingChanges) {
                ReviewChangesDialog(
                    saved = state.saved,
                    current = state.current,
                    onDismiss = { showReviewDialog = false },
                    onApply = {
                        showReviewDialog = false
                        haptics.confirm()
                        onApplyChanges()
                    },
                )
            }

            if (showDeleteConfirm) {
                DeleteAllDataDialog(
                    onDismiss = { showDeleteConfirm = false },
                    onConfirm = {
                        showDeleteConfirm = false
                        haptics.confirm()
                        onWipeAllData()
                    },
                )
            }

            when (showLegal) {
                LEGAL_PRIVACY -> LegalTextDialog(
                    titleRes = R.string.legal_privacy_title,
                    bodyRes = R.string.legal_privacy_body,
                    onDismiss = { showLegal = null },
                )
                LEGAL_TERMS -> LegalTextDialog(
                    titleRes = R.string.legal_terms_title,
                    bodyRes = R.string.legal_terms_body,
                    onDismiss = { showLegal = null },
                )
                LEGAL_LICENSES -> LegalTextDialog(
                    titleRes = R.string.legal_licenses_title,
                    bodyRes = R.string.legal_licenses_body,
                    onDismiss = { showLegal = null },
                )
            }

            if (state.wipeSucceeded != null) {
                val snackbarHost = LocalSnackbarHostState.current
                val resources = LocalResources.current
                val succeeded = state.wipeSucceeded == true
                LaunchedEffect(succeeded) {
                    onWipeConsumed()
                    snackbarHost.showSnackbar(
                        resources.getString(
                            if (succeeded) R.string.settings_wipe_done else R.string.settings_wipe_failed,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun SettingsGroupRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.cardPadding, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun BaseModeSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val modes = listOf(ThemeMode.LIGHT, ThemeMode.NIGHT, ThemeMode.OLED, ThemeMode.SYSTEM)
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
        modes.chunked(2).forEach { rowModes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                rowModes.forEach { mode ->
                    val active = selected == mode
                    Surface(
                        onClick = { onSelect(mode) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.minimumTouchTarget)
                            .clip(RoundedCornerShape(Dimens.innerCorner))
                            .semantics { this.selected = active },
                        shape = RoundedCornerShape(Dimens.innerCorner),
                        color = if (active) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        contentColor = if (active) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = themeModeIcon(mode),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = themeModeLabel(mode),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingChangesBar(
    pendingCount: Int,
    onDiscard: () -> Unit,
    onReview: () -> Unit,
    onApply: () -> Unit,
) {
    val tokens = LocalThemeStyleTokens.current
    val countLabel = if (pendingCount == 1) {
        stringResource(R.string.settings_pending_one)
    } else {
        stringResource(R.string.settings_pending_many, pendingCount)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.cardCorner),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = if (tokens.activeStyle == null) 0.dp else Dimens.raisedElevation,
        shadowElevation = if (tokens.activeStyle == null) 0.dp else 8.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TonalTag(
                text = countLabel,
                tone = Tone.Primary,
            )
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDiscard) {
                Text(stringResource(R.string.settings_pending_discard))
            }
            FilledTonalButton(
                onClick = onReview,
                shape = RoundedCornerShape(Dimens.innerCorner),
            ) {
                Text(stringResource(R.string.settings_pending_review))
            }
            Button(
                onClick = onApply,
                shape = RoundedCornerShape(Dimens.innerCorner),
            ) {
                Text(stringResource(R.string.settings_pending_apply))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceSheet(
    mode: ThemeMode,
    style: AppThemeStyle,
    themeSelectorEnabled: Boolean,
    onSelectMode: (ThemeMode) -> Unit,
    onSelectStyle: (AppThemeStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(R.string.settings_appearance_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_base_mode_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            BaseModeSelector(selected = mode, onSelect = onSelectMode)

            if (!themeSelectorEnabled) {
                InfoNotice(
                    text = stringResource(R.string.settings_oled_note, themeStyleLabel(style)),
                    icon = Icons.Rounded.DarkMode,
                )
            } else {
                Text(
                    text = stringResource(R.string.settings_theme_style_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                AppThemeStyle.entries.forEach { option ->
                    val selected = style == option
                    Surface(
                        onClick = { onSelectStyle(option) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(Dimens.innerCorner),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(Dimens.itemGap),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectStyle(option) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = themeStyleLabel(option),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = themeStyleDescription(option),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSheet(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(R.string.settings_language_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_language_active_section),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppLanguage.activeLanguages.forEach { language ->
                val active = selected == language
                Surface(
                    onClick = { onSelect(language) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.innerCorner),
                    color = if (active) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(Dimens.itemGap),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                    ) {
                        TonalTag(
                            text = language.codeLabel,
                            tone = if (active) Tone.Primary else Tone.Secondary,
                        )
                        Text(
                            text = language.nativeName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (active) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            Text(
                text = stringResource(R.string.settings_language_upcoming_section),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                AppLanguage.upcomingLanguages.forEach { language ->
                    TonalTag(
                        text = "${language.nativeName} (${language.codeLabel})",
                        tone = Tone.Secondary,
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_language_upcoming_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlertsRouteSheet(
    preferredVehicle: VehicleType?,
    preferredFuelType: FuelType?,
    cashAlertsEnabled: Boolean,
    onSetPreferredVehicle: (VehicleType) -> Unit,
    onSetPreferredFuel: (FuelType) -> Unit,
    onSetCashAlerts: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(R.string.settings_alerts_route_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_cash_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_cash_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(Dimens.itemGap))
                Switch(
                    checked = cashAlertsEnabled,
                    onCheckedChange = onSetCashAlerts,
                )
            }
            Text(
                text = stringResource(R.string.settings_vehicle_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val vehicles = VehicleType.entries
            val activeVehicle = preferredVehicle ?: VehicleType.SUV
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                vehicles.forEachIndexed { index, vehicle ->
                    SegmentedButton(
                        selected = preferredVehicle == vehicle,
                        onClick = { onSetPreferredVehicle(vehicle) },
                        shape = SegmentedButtonDefaults.itemShape(index, vehicles.size),
                        modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                        label = { Text(vehicle.displayName()) },
                    )
                }
            }
            Text(
                text = stringResource(
                    R.string.settings_vehicle_base_consumption,
                    activeVehicle.displayName(),
                    FuelCalculator.baseConsumptionLitersPer100Km(activeVehicle).toFloat(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.settings_fuel_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val fuels = FuelType.entries
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                fuels.forEachIndexed { index, fuel ->
                    SegmentedButton(
                        selected = preferredFuelType == fuel,
                        onClick = { onSetPreferredFuel(fuel) },
                        shape = SegmentedButtonDefaults.itemShape(index, fuels.size),
                        modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                        label = { Text(fuel.shortLabel()) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HealthDevicesSheet(
    state: HealthSyncState,
    onRequestPermissions: () -> Unit,
    onSync: () -> Unit,
    onOpenProvider: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(R.string.health_sheet_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.health_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val statusText = when {
                state.availability == HealthConnectAvailability.AVAILABLE && state.permissionsGranted ->
                    stringResource(R.string.health_status_connected)
                state.availability == HealthConnectAvailability.AVAILABLE && state.hasPartialPermissions ->
                    stringResource(
                        R.string.health_status_partial,
                        state.grantedPermissionsCount,
                        state.requiredPermissionsCount,
                    )
                state.availability == HealthConnectAvailability.AVAILABLE ->
                    stringResource(R.string.health_status_permissions_needed)
                state.availability == HealthConnectAvailability.UPDATE_REQUIRED ->
                    stringResource(R.string.health_status_update_required)
                state.availability == HealthConnectAvailability.NOT_INSTALLED ->
                    stringResource(R.string.health_status_not_installed)
                else -> stringResource(R.string.health_status_not_supported)
            }
            val statusTone = when {
                state.availability == HealthConnectAvailability.AVAILABLE && state.permissionsGranted ->
                    Tone.Primary
                state.availability == HealthConnectAvailability.AVAILABLE -> Tone.Tertiary
                else -> Tone.Neutral
            }
            TonalTag(text = statusText, tone = statusTone)

            if (state.isSyncing) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = stringResource(R.string.health_syncing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                when (state.availability) {
                    HealthConnectAvailability.AVAILABLE -> {
                        if (state.canReadTelemetry) {
                            FilledTonalButton(
                                onClick = onSync,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                                shape = RoundedCornerShape(Dimens.innerCorner),
                            ) {
                                Text(stringResource(R.string.health_action_sync))
                            }
                        }
                        if (!state.permissionsGranted) {
                            Button(
                                onClick = onRequestPermissions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                                shape = RoundedCornerShape(Dimens.innerCorner),
                            ) {
                                Text(
                                    text = if (state.hasPartialPermissions) {
                                        stringResource(
                                            R.string.health_action_complete_permissions,
                                            state.grantedPermissionsCount,
                                            state.requiredPermissionsCount,
                                        )
                                    } else {
                                        stringResource(R.string.health_action_grant)
                                    },
                                )
                            }
                        }
                    }
                    HealthConnectAvailability.UPDATE_REQUIRED,
                    HealthConnectAvailability.NOT_INSTALLED,
                    -> {
                        OutlinedButton(
                            onClick = onOpenProvider,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.health_action_install))
                        }
                    }
                    HealthConnectAvailability.NOT_SUPPORTED -> Unit
                }
            }

            state.summary?.let { summary ->
                ThemeAwareCard(
                    modifier = Modifier.fillMaxWidth(),
                    baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(Dimens.innerCorner),
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.itemGap),
                        verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                    ) {
                        Text(
                            text = stringResource(
                                when (summary.primarySource) {
                                    TelemetrySource.HEALTH_CONNECT_WATCH -> R.string.health_source_watch
                                    TelemetrySource.HEALTH_CONNECT_PHONE -> R.string.health_source_hc_phone
                                    TelemetrySource.PHONE_SENSORS -> R.string.health_source_phone
                                    TelemetrySource.CUBITT_MANUAL -> R.string.health_source_cubitt
                                },
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.cubitt_stat_steps),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = java.text.NumberFormat.getIntegerInstance().format(summary.steps),
                                    style = MetricType.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.recorder_stat_distance),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = distanceLabel(summary.distanceMeters),
                                    style = MetricType.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                        ) {
                            summary.caloriesKcal?.let { kcal ->
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.cubitt_stat_calories),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = stringResource(R.string.cubitt_calories_value, kcal),
                                        style = MetricType.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            summary.avgHeartRateBpm?.let { bpm ->
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.cubitt_stat_hr_avg),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = stringResource(R.string.cubitt_hr_value, bpm),
                                        style = MetricType.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                        if (summary.sessions.isNotEmpty() || summary.deduplicatedOverlapCount > 0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                                if (summary.sessions.isNotEmpty()) {
                                    TonalTag(
                                        text = stringResource(
                                            R.string.health_sessions_count,
                                            summary.sessions.size,
                                        ),
                                        tone = Tone.Secondary,
                                    )
                                }
                                if (summary.deduplicatedOverlapCount > 0) {
                                    TonalTag(
                                        text = stringResource(
                                            R.string.health_dedup_badge,
                                            summary.deduplicatedOverlapCount,
                                        ),
                                        tone = Tone.Primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Respaldo explícito para relojes cerrados como Cubitt Aura Pro 2.
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(Dimens.innerCorner),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(Dimens.itemGap),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.health_cubitt_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.health_cubitt_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrivacySheet(
    onOpenLegal: (String) -> Unit,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Text(
                text = stringResource(R.string.settings_privacy_section),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(Dimens.innerCorner),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(Dimens.itemGap),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_offline_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_offline_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(
                onClick = { onOpenLegal(LEGAL_PRIVACY) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_privacy_policy))
            }
            OutlinedButton(
                onClick = { onOpenLegal(LEGAL_TERMS) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_terms_of_use))
            }
            OutlinedButton(
                onClick = { onOpenLegal(LEGAL_LICENSES) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_open_licenses))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRequestDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_delete_account))
            }
        }
    }
}

@Composable
private fun ReviewChangesDialog(
    saved: SettingsValues,
    current: SettingsValues,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = { Text(stringResource(R.string.settings_review_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                Text(
                    text = stringResource(R.string.settings_review_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (current.themeMode != saved.themeMode) {
                    Text(
                        text = stringResource(
                            R.string.settings_review_item_mode,
                            themeModeLabel(current.themeMode),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (current.themeStyle != saved.themeStyle) {
                    Text(
                        text = stringResource(
                            R.string.settings_review_item_style,
                            themeStyleLabel(current.themeStyle),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (current.appLanguage != saved.appLanguage) {
                    Text(
                        text = stringResource(
                            R.string.settings_review_item_language,
                            current.appLanguage.nativeName,
                            current.appLanguage.codeLabel,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (current.preferredCurrency != saved.preferredCurrency) {
                    Text(
                        text = stringResource(
                            R.string.settings_review_item_currency,
                            currencyNameLabel(current.preferredCurrency),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (current.preferredVehicle != saved.preferredVehicle && current.preferredVehicle != null) {
                    Text(
                        text = stringResource(
                            R.string.settings_review_item_vehicle,
                            current.preferredVehicle.displayName(),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (current.preferredFuelType != saved.preferredFuelType && current.preferredFuelType != null) {
                    Text(
                        text = stringResource(
                            R.string.settings_review_item_fuel,
                            current.preferredFuelType.displayName(),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (current.cashAlertsEnabled != saved.cashAlertsEnabled) {
                    Text(
                        text = stringResource(
                            R.string.settings_review_item_cash,
                            stringResource(
                                if (current.cashAlertsEnabled) {
                                    R.string.settings_toggle_on
                                } else {
                                    R.string.settings_toggle_off
                                },
                            ),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onApply) {
                Text(stringResource(R.string.settings_pending_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun UpdateBlock(
    state: UpdateStatus,
    isChecking: Boolean,
    lastError: UpdateCheckOutcome?,
    appVersion: String,
    onCheck: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Text(
                text = stringResource(R.string.settings_update_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_update_current_version, appVersion),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isChecking) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = stringResource(R.string.settings_update_checking),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                when (state) {
                    UpdateStatus.NotCheckedYet -> Text(
                        text = stringResource(R.string.settings_update_never_checked),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    is UpdateStatus.UpToDate -> Text(
                        text = when {
                            state.verified -> stringResource(
                                R.string.settings_update_up_to_date_detail,
                                appVersion,
                            )
                            else -> stringResource(
                                R.string.settings_update_last_check,
                                relativeTimeLabel(state.checkedAtEpochMillis),
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.verified) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    is UpdateStatus.Available -> Column(
                        verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.settings_update_available,
                                state.version.removePrefix("v").removePrefix("V"),
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                        if (!state.notes.isNullOrBlank()) {
                            Text(
                                text = state.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = {
                                    haptics.confirm()
                                    onOpenUrl(state.downloadUrl)
                                },
                                shape = RoundedCornerShape(Dimens.innerCorner),
                            ) {
                                Text(stringResource(R.string.settings_update_download_apk))
                            }
                            if (!state.apkUrl.isNullOrBlank()) {
                                TextButton(
                                    onClick = {
                                        haptics.segment()
                                        onOpenUrl(state.htmlUrl)
                                    },
                                ) {
                                    Text(stringResource(R.string.settings_update_open_release))
                                }
                            }
                        }
                    }
                }
                if (lastError != null) {
                    Text(
                        text = stringResource(updateOutcomeTextRes(lastError)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            OutlinedButton(
                onClick = { haptics.segment(); onCheck() },
                enabled = !isChecking,
            ) {
                Text(stringResource(R.string.settings_update_check_action))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencySheet(
    selected: AppCurrency,
    onSelect: (AppCurrency) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Text(
                text = stringResource(R.string.settings_currency_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_currency_offline_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            AppCurrency.entries.forEach { currency ->
                val active = selected == currency
                ThemeAwareCard(
                    onClick = { onSelect(currency) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.innerCorner),
                    baseColor = if (active) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.itemGap, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                    ) {
                        RadioButton(
                            selected = active,
                            onClick = { onSelect(currency) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currencyNameLabel(currency),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = currency.referenceRateLabel(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (currency.isBaseCurrency) {
                            TonalTag(
                                text = stringResource(R.string.settings_currency_base_tag),
                                tone = Tone.Primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun currencyNameLabel(currency: AppCurrency): String = stringResource(
    when (currency) {
        AppCurrency.USD -> R.string.currency_usd
        AppCurrency.EUR -> R.string.currency_eur
        AppCurrency.BRL -> R.string.currency_brl
        AppCurrency.CAD -> R.string.currency_cad
        AppCurrency.MXN -> R.string.currency_mxn
        AppCurrency.COP -> R.string.currency_cop
        AppCurrency.GBP -> R.string.currency_gbp
    },
)

@Composable
private fun themeModeLabel(mode: ThemeMode): String = stringResource(
    when (mode) {
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.NIGHT -> R.string.settings_theme_night
        ThemeMode.OLED -> R.string.settings_theme_oled
        ThemeMode.SYSTEM -> R.string.settings_theme_system
    },
)

private fun themeModeIcon(mode: ThemeMode): ImageVector = when (mode) {
    ThemeMode.LIGHT -> Icons.Rounded.LightMode
    ThemeMode.NIGHT -> Icons.Rounded.Brightness4
    ThemeMode.OLED -> Icons.Rounded.DarkMode
    ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
}

@Composable
private fun themeStyleLabel(style: AppThemeStyle): String = stringResource(
    when (style) {
        AppThemeStyle.NEOMORPHISM -> R.string.settings_theme_style_neomorphism
        AppThemeStyle.SKEUOMORPHISM -> R.string.settings_theme_style_skeuomorphism
    },
)

@Composable
private fun themeStyleDescription(style: AppThemeStyle): String = stringResource(
    when (style) {
        AppThemeStyle.NEOMORPHISM -> R.string.settings_theme_style_neomorphism_desc
        AppThemeStyle.SKEUOMORPHISM -> R.string.settings_theme_style_skeuomorphism_desc
    },
)

@Composable
private fun relativeTimeLabel(epochMillis: Long): String {
    val elapsed = System.currentTimeMillis() - epochMillis
    val hours = TimeUnit.MILLISECONDS.toHours(elapsed)
    return when {
        elapsed <= 0 -> stringResource(R.string.settings_update_last_check_now)
        hours < 1 -> stringResource(R.string.settings_update_last_check_minutes)
        hours < 24 -> stringResource(R.string.settings_update_last_check_hours, hours.toInt())
        else -> stringResource(
            R.string.settings_update_last_check_days,
            TimeUnit.MILLISECONDS.toDays(elapsed).toInt(),
        )
    }
}

@Composable
private fun DeleteAllDataDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var confirmation by rememberSaveable { mutableStateOf("") }
    val enabled = confirmation.trim().equals(CONFIRM_WORD, ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        title = { Text(stringResource(R.string.settings_delete_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
                Text(
                    text = stringResource(R.string.settings_delete_confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    label = { Text(stringResource(R.string.settings_delete_confirm_type_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(stringResource(R.string.settings_delete_confirm_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_delete_cancel))
            }
        },
    )
}

@Composable
private fun LegalTextDialog(
    titleRes: Int,
    bodyRes: Int,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
        title = { Text(stringResource(titleRes)) },
        text = {
            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
    )
}

private val PENDING_BAR_CLEARANCE = 112.dp
private const val LEGAL_PRIVACY = "privacy"
private const val LEGAL_TERMS = "terms"
private const val LEGAL_LICENSES = "licenses"
private const val CONFIRM_WORD = "ELIMINAR"

private fun updateOutcomeTextRes(outcome: UpdateCheckOutcome): Int = when (outcome) {
    UpdateCheckOutcome.NO_NETWORK -> R.string.settings_update_notice_no_network
    UpdateCheckOutcome.TIMEOUT -> R.string.settings_update_notice_timeout
    UpdateCheckOutcome.RATE_LIMITED -> R.string.settings_update_notice_rate_limited
    UpdateCheckOutcome.NOT_FOUND -> R.string.settings_update_notice_not_found
    UpdateCheckOutcome.API_ERROR -> R.string.settings_update_notice_api_error
    UpdateCheckOutcome.CHECK_FAILED -> R.string.settings_update_notice_failed
    UpdateCheckOutcome.CHECK_COMPLETED -> R.string.settings_update_notice_completed
}
