package com.panamatrip.app.features.onboarding.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.di.AppContainer

@Composable
fun OnboardingRoute(container: AppContainer) {
    val viewModel: OnboardingViewModel = viewModel(factory = OnboardingViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnboardingScreen(
        state = state,
        onShowRegister = viewModel::showRegister,
        onShowLogin = viewModel::showLogin,
        onBack = viewModel::backToLanding,
        onNameChange = viewModel::updateName,
        onHandleChange = viewModel::updateHandle,
        onBioChange = viewModel::updateBio,
        onPrivacyChange = viewModel::setPrivacyAccepted,
        onRegister = viewModel::register,
        onSignIn = viewModel::signIn,
        onGuest = viewModel::continueAsGuest,
    )
}

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onShowRegister: () -> Unit,
    onShowLogin: () -> Unit,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onHandleChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onPrivacyChange: (Boolean) -> Unit,
    onRegister: () -> Unit,
    onSignIn: () -> Unit,
    onGuest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.cardPadding, vertical = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Spacer(modifier = Modifier.height(Dimens.sectionGap))
            Text(
                text = stringResource(R.string.onboarding_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = stringResource(R.string.onboarding_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(Dimens.tightGap))

            when (state.step) {
                OnboardingStep.LANDING -> LandingActions(
                    onShowRegister = onShowRegister,
                    onShowLogin = onShowLogin,
                    onGuest = onGuest,
                    enabled = !state.isSubmitting,
                )
                OnboardingStep.REGISTER -> RegisterForm(
                    state = state,
                    onNameChange = onNameChange,
                    onHandleChange = onHandleChange,
                    onBioChange = onBioChange,
                    onSubmit = onRegister,
                    onBack = onBack,
                )
                OnboardingStep.LOGIN -> LoginActions(
                    state = state,
                    onSignIn = onSignIn,
                    onBack = onBack,
                )
            }
            OnboardingErrorNotice(error = state.error)
            PrivacyAcceptance(
                accepted = state.privacyAccepted,
                onAcceptChange = onPrivacyChange,
            )
        }
    }
}

/** Aviso textual del error vigente del onboarding. */
@Composable
private fun OnboardingErrorNotice(error: OnboardingError?) {
    error ?: return
    Text(
        text = stringResource(error.messageRes()),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Casilla de aceptación de Política de Privacidad y Términos (Ley 81). */
@Composable
private fun PrivacyAcceptance(
    accepted: Boolean,
    onAcceptChange: (Boolean) -> Unit,
) {
    var showLegal by rememberSaveable { mutableStateOf<String?>(null) }
    val haptics = rememberPanamaHaptics()

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = accepted,
                    role = Role.Checkbox,
                    onValueChange = {
                        haptics.toggle(on = it)
                        onAcceptChange(it)
                    },
                ),
            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = accepted, onCheckedChange = null)
            Text(
                text = stringResource(R.string.onboarding_privacy_checkbox),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
            TextButton(onClick = { showLegal = LEGAL_PRIVACY }) {
                Text(stringResource(R.string.onboarding_privacy_view_policy))
            }
            TextButton(onClick = { showLegal = LEGAL_TERMS }) {
                Text(stringResource(R.string.onboarding_privacy_view_terms))
            }
        }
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
    }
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
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
}

private const val LEGAL_PRIVACY = "privacy"
private const val LEGAL_TERMS = "terms"

@Composable
private fun LandingActions(
    onShowRegister: () -> Unit,
    onShowLogin: () -> Unit,
    onGuest: () -> Unit,
    enabled: Boolean,
) {
    val haptics = rememberPanamaHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
        Button(
            onClick = {
                haptics.confirm()
                onShowRegister()
            },
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp),
            shape = MaterialTheme.shapes.large,
        ) {
            Text(text = stringResource(R.string.onboarding_register))
        }
        FilledTonalButton(
            onClick = {
                haptics.segment()
                onShowLogin()
            },
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp),
            shape = MaterialTheme.shapes.large,
        ) {
            Text(text = stringResource(R.string.onboarding_sign_in))
        }
        TextButton(
            onClick = {
                haptics.segment()
                onGuest()
            },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.onboarding_guest))
        }
        Text(
            text = stringResource(R.string.onboarding_offline_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RegisterForm(
    state: OnboardingUiState,
    onNameChange: (String) -> Unit,
    onHandleChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
        OutlinedTextField(
            value = state.name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.onboarding_name_label)) },
            singleLine = true,
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
        )
        OutlinedTextField(
            value = state.handle,
            onValueChange = onHandleChange,
            label = { Text(stringResource(R.string.onboarding_handle_label)) },
            prefix = { Text("@") },
            singleLine = true,
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            value = state.bio,
            onValueChange = onBioChange,
            label = { Text(stringResource(R.string.onboarding_bio_label)) },
            minLines = 2,
            maxLines = 4,
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
        )
        Button(
            onClick = {
                haptics.confirm()
                onSubmit()
            },
            enabled = !state.isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(),
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(end = Dimens.tightGap)
                        .size(18.dp),
                    strokeWidth = 2.dp,
                )
            }
            Text(
                text = stringResource(
                    if (state.isSubmitting) R.string.onboarding_saving else R.string.onboarding_create_account,
                ),
            )
        }
        TextButton(
            onClick = onBack,
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.onboarding_back))
        }
    }
}

@Composable
private fun LoginActions(
    state: OnboardingUiState,
    onSignIn: () -> Unit,
    onBack: () -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.itemGap)) {
        Text(
            text = stringResource(R.string.onboarding_login_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = {
                haptics.confirm()
                onSignIn()
            },
            enabled = !state.isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp),
            shape = MaterialTheme.shapes.large,
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(end = Dimens.tightGap)
                        .size(18.dp),
                    strokeWidth = 2.dp,
                )
            }
            Text(
                text = stringResource(
                    if (state.isSubmitting) R.string.onboarding_saving else R.string.onboarding_recover_profile,
                ),
            )
        }
        TextButton(
            onClick = onBack,
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.onboarding_back))
        }
    }
}

private fun OnboardingError.messageRes(): Int = when (this) {
    OnboardingError.NAME_REQUIRED -> R.string.onboarding_error_name
    OnboardingError.HANDLE_INVALID -> R.string.onboarding_error_handle
    OnboardingError.NO_LOCAL_ACCOUNT -> R.string.onboarding_error_no_account
    OnboardingError.SAVE_FAILED -> R.string.onboarding_error_save
    OnboardingError.PRIVACY_REQUIRED -> R.string.onboarding_error_privacy
}
