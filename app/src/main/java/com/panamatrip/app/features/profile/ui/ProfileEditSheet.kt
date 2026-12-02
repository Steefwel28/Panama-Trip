package com.panamatrip.app.features.profile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.component.TonalImage
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.domain.profile.BloodType
import com.panamatrip.app.domain.profile.UserGender

/**
 * Edición de perfil ampliado: nombre, @usuario, biografía, género, altura,
 * peso y grupo sanguíneo. Los tres últimos alimentan la ficha de emergencia
 * y se quedan en este teléfono (nunca en el feed público).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditSheet(
    state: ProfileEditUiState,
    avatarPath: String?,
    onDismiss: () -> Unit,
    onSavedConsumed: () -> Unit,
    onPickAvatar: () -> Unit,
    onEditName: (String) -> Unit,
    onEditHandle: (String) -> Unit,
    onEditBio: (String) -> Unit,
    onEditGender: (UserGender) -> Unit,
    onEditHeight: (String) -> Unit,
    onEditWeight: (String) -> Unit,
    onEditBloodType: (BloodType?) -> Unit,
    onSave: () -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    val snackbarHostState = LocalSnackbarHostState.current
    val context = LocalContext.current

    LaunchedEffect(state) {
        val draft = state as? ProfileEditUiState.Content
        if (draft?.saved == true) {
            onSavedConsumed()
            snackbarHostState.showSnackbar(context.getString(R.string.profile_edit_saved))
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        when (state) {
            ProfileEditUiState.Loading -> ScreenLoading(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp),
            )
            is ProfileEditUiState.Content -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = Dimens.cardPadding,
                        end = Dimens.cardPadding,
                        bottom = Dimens.sectionGap,
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            ) {
                Text(
                    text = stringResource(R.string.profile_edit_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    TonalImage(
                        imageUrl = avatarPath,
                        contentDescription = stringResource(R.string.profile_avatar_description),
                        seed = "profile-avatar",
                        corner = 24.dp,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape),
                    )
                    TextButton(onClick = onPickAvatar) {
                        Text(stringResource(R.string.profile_edit_change_photo))
                    }
                }

                OutlinedTextField(
                    value = state.name,
                    onValueChange = onEditName,
                    label = { Text(stringResource(R.string.profile_edit_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.handle,
                    onValueChange = onEditHandle,
                    label = { Text(stringResource(R.string.profile_edit_handle)) },
                    prefix = { Text(text = "@") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.bio,
                    onValueChange = onEditBio,
                    label = { Text(stringResource(R.string.profile_edit_bio)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.profile_edit_gender),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    // Edición de la ficha de emergencia: Hombre, Mujer o
                    // «Prefiero no decir» — el resto de valores del enum no
                    // se ofrece en el picker.
                    listOf(
                        UserGender.MALE,
                        UserGender.FEMALE,
                        UserGender.UNSPECIFIED,
                    ).forEach { gender ->
                        FilterChip(
                            selected = state.gender == gender,
                            onClick = {
                                haptics.segment()
                                onEditGender(gender)
                            },
                            label = { Text(text = genderLabel(gender)) },
                        )
                    }
                }

                OutlinedTextField(
                    value = state.heightInput,
                    onValueChange = onEditHeight,
                    label = { Text(stringResource(R.string.profile_edit_height)) },
                    suffix = { Text(text = stringResource(R.string.profile_edit_centimeters)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.weightInput,
                    onValueChange = onEditWeight,
                    label = { Text(stringResource(R.string.profile_edit_weight)) },
                    suffix = { Text(text = stringResource(R.string.profile_edit_kilograms)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.profile_edit_blood),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    FilterChip(
                        selected = state.bloodType == null,
                        onClick = {
                            haptics.segment()
                            onEditBloodType(null)
                        },
                        label = { Text(stringResource(R.string.profile_edit_unset)) },
                    )
                    BloodType.entries.forEach { type ->
                        FilterChip(
                            selected = state.bloodType == type,
                            onClick = {
                                haptics.segment()
                                onEditBloodType(type)
                            },
                            label = { Text(text = type.symbol) },
                        )
                    }
                }

                state.error?.let { error ->
                    Text(
                        text = stringResource(editErrorLabel(error)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Button(
                    onClick = {
                        haptics.confirm()
                        onSave()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.profile_edit_save))
                }

                Text(
                    text = stringResource(R.string.profile_edit_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun genderLabel(gender: UserGender): String = when (gender) {
    UserGender.MALE -> stringResource(R.string.profile_gender_male)
    UserGender.FEMALE -> stringResource(R.string.profile_gender_female)
    UserGender.NON_BINARY -> stringResource(R.string.profile_gender_non_binary)
    UserGender.UNSPECIFIED -> stringResource(R.string.profile_gender_unspecified)
}

private fun editErrorLabel(error: ProfileEditError): Int = when (error) {
    ProfileEditError.NAME_REQUIRED -> R.string.profile_edit_error_name
    ProfileEditError.HANDLE_INVALID -> R.string.profile_edit_error_handle
    ProfileEditError.HEIGHT_INVALID -> R.string.profile_edit_error_height
    ProfileEditError.WEIGHT_INVALID -> R.string.profile_edit_error_weight
    ProfileEditError.SAVE_FAILED -> R.string.profile_edit_error_save
}
