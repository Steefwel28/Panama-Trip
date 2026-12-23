package com.panamatrip.app.features.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.datastore.EmojiStyle
import com.panamatrip.app.core.datastore.ThemeMode
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.shortLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.logistics.FuelType
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.repository.UpdateCheckOutcome
import com.panamatrip.app.domain.repository.UpdateStatus
import java.util.concurrent.TimeUnit

/**
 * Pantalla de Configuración (ítem del menú ☰ del Perfil): tema, preferencias
 * de ruta/combustible, privacidad y el bloque Actualizar al final con la
 * versión instalada y el estado contra GitHub.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoute(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val updateNotice by viewModel.updateNotice.collectAsStateWithLifecycle()
    val snackbarHost = LocalSnackbarHostState.current
    val context = LocalContext.current

    // Aviso honesto del resultado de la verificación manual: sin red no se
    // fakea nada, se explica que el estado previo sigue vigente.
    LaunchedEffect(updateNotice) {
        updateNotice?.let { outcome ->
            snackbarHost.showSnackbar(context.getString(updateOutcomeTextRes(outcome)))
            viewModel.consumeUpdateNotice()
        }
    }

    SettingsScreen(
        state = state,
        appVersion = container.appVersion,
        onBack = onBack,
        onSelectTheme = viewModel::setThemeMode,
        onSelectEmoji = viewModel::setEmojiStyle,
        onSetPreferredVehicle = viewModel::setPreferredVehicle,
        onSetPreferredFuel = viewModel::setPreferredFuelType,
        onSetCashAlerts = viewModel::setCashAlerts,
        onCheckUpdates = viewModel::checkForUpdates,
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
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectEmoji: (EmojiStyle) -> Unit,
    onSetPreferredVehicle: (VehicleType) -> Unit,
    onSetPreferredFuel: (FuelType) -> Unit,
    onSetCashAlerts: (Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
    onWipeAllData: () -> Unit,
    onWipeConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPanamaHaptics()
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showLegal by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back_action),
                    )
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = Dimens.cardPadding,
                    end = Dimens.cardPadding,
                    bottom = Dimens.sectionGap,
                ),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            // ── Tema ──────────────────────────────────────────────────────
            Text(
                text = stringResource(R.string.settings_theme_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val themes = listOf(ThemeMode.LIGHT, ThemeMode.NIGHT, ThemeMode.SYSTEM)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                themes.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = state.themeMode == mode,
                        onClick = {
                            haptics.segment()
                            onSelectTheme(mode)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, themes.size),
                        label = {
                            Text(
                                text = when (mode) {
                                    ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                                    ThemeMode.NIGHT -> stringResource(R.string.settings_theme_night)
                                    ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }

            // ── Estilo de emojis ─────────────────────────────────────────
            Text(
                text = stringResource(R.string.settings_emoji_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val emojiStyles = listOf(EmojiStyle.SYSTEM, EmojiStyle.NOTO_3D)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                emojiStyles.forEachIndexed { index, styleOption ->
                    SegmentedButton(
                        selected = state.emojiStyle == styleOption,
                        onClick = {
                            haptics.segment()
                            onSelectEmoji(styleOption)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, emojiStyles.size),
                        label = {
                            Text(
                                text = when (styleOption) {
                                    EmojiStyle.SYSTEM -> stringResource(R.string.settings_emoji_system)
                                    EmojiStyle.NOTO_3D -> stringResource(R.string.settings_emoji_noto)
                                },
                            )
                        },
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_emoji_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // ── Ruta y combustible ────────────────────────────────────────
            Text(
                text = stringResource(R.string.settings_vehicle_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_vehicle_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val options = VehicleType.entries
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, vehicle ->
                    SegmentedButton(
                        selected = state.preferredVehicle == vehicle,
                        onClick = {
                            haptics.segment()
                            onSetPreferredVehicle(vehicle)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        label = { Text(vehicle.displayName()) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_fuel_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val fuels = FuelType.entries
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                fuels.forEachIndexed { index, fuel ->
                    SegmentedButton(
                        selected = state.preferredFuelType == fuel,
                        onClick = {
                            haptics.segment()
                            onSetPreferredFuel(fuel)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, fuels.size),
                        label = { Text(fuel.shortLabel()) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_cash_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_cash_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(Dimens.itemGap))
                Switch(
                    checked = state.cashAlertsEnabled,
                    onCheckedChange = { enabled ->
                        haptics.toggle(enabled)
                        onSetCashAlerts(enabled)
                    },
                )
            }

            // ── Privacidad ────────────────────────────────────────────────
            Text(
                text = stringResource(R.string.settings_privacy_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedButton(
                onClick = { showLegal = LEGAL_PRIVACY },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_privacy_policy))
            }
            OutlinedButton(
                onClick = { showLegal = LEGAL_TERMS },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_terms_of_use))
            }
            OutlinedButton(
                onClick = { showLegal = LEGAL_LICENSES },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_open_licenses))
            }
            Button(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_delete_account))
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(Dimens.innerCorner),
            ) {
                Column(modifier = Modifier.padding(Dimens.itemGap)) {
                    Text(
                        text = stringResource(R.string.settings_offline_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_offline_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // ── Actualizar (siempre al final) ─────────────────────────────
            UpdateBlock(
                state = state.update,
                appVersion = appVersion,
                onCheck = onCheckUpdates,
            )
        }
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
        val snackbarHost = com.panamatrip.app.core.ui.LocalSnackbarHostState.current
        val context = androidx.compose.ui.platform.LocalContext.current
        val succeeded = state.wipeSucceeded == true
        androidx.compose.runtime.LaunchedEffect(succeeded) {
            onWipeConsumed()
            snackbarHost.showSnackbar(
                context.getString(
                    if (succeeded) R.string.settings_wipe_done else R.string.settings_wipe_failed,
                ),
            )
        }
    }
}

/**
 * Bloque Actualizar: versión instalada + estado contra GitHub. Sin señal
 * muestra la última verificación útil con su antigüedad; nunca finge al día.
 */
@Composable
private fun UpdateBlock(
    state: UpdateStatus,
    appVersion: String,
    onCheck: () -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
        modifier = Modifier.fillMaxWidth(),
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
            when (state) {
                UpdateStatus.NotCheckedYet -> Text(
                    text = stringResource(R.string.settings_update_never_checked),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                is UpdateStatus.UpToDate -> Text(
                    text = when {
                        state.verified -> stringResource(R.string.settings_update_up_to_date)
                        else -> stringResource(
                            R.string.settings_update_last_check,
                            relativeTimeLabel(state.checkedAtEpochMillis),
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                is UpdateStatus.Available -> Column(
                    verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                ) {
                    Text(
                        text = stringResource(R.string.settings_update_available, state.version),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    if (!state.notes.isNullOrBlank()) {
                        Text(
                            text = state.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            OutlinedButton(onClick = { haptics.segment(); onCheck() }) {
                Text(stringResource(R.string.settings_update_check_action))
            }
        }
    }
}

/** «hace 2 h» / «hace 3 d» a partir de la marca de la última verificación. */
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

/** Confirmación doble con texto ELIMINAR: borrado total de fábrica. */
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

/** Vista offline del texto legal: sin red, siempre disponible. */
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

private const val LEGAL_PRIVACY = "privacy"
private const val LEGAL_TERMS = "terms"
private const val LEGAL_LICENSES = "licenses"
private const val CONFIRM_WORD = "ELIMINAR"

/** Texto honesto del aviso según el resultado de la verificación manual. */
private fun updateOutcomeTextRes(outcome: UpdateCheckOutcome): Int = when (outcome) {
    UpdateCheckOutcome.NO_NETWORK -> R.string.settings_update_notice_no_network
    UpdateCheckOutcome.RATE_LIMITED -> R.string.settings_update_notice_rate_limited
    UpdateCheckOutcome.CHECK_FAILED -> R.string.settings_update_notice_failed
    UpdateCheckOutcome.CHECK_COMPLETED -> R.string.settings_update_notice_completed
}
