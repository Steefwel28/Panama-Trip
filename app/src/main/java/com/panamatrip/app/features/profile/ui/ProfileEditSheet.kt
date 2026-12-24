package com.panamatrip.app.features.profile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.panamatrip.app.domain.profile.HeightUnit
import com.panamatrip.app.domain.profile.UserGender
import com.panamatrip.app.domain.profile.WeightUnit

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
    onPickBanner: () -> Unit,
    onEditName: (String) -> Unit,
    onEditHandle: (String) -> Unit,
    onEditBio: (String) -> Unit,
    onEditGender: (UserGender) -> Unit,
    onEditHeight: (String) -> Unit,
    onSelectHeightUnit: (HeightUnit) -> Unit,
    onEditWeight: (String) -> Unit,
    onSelectWeightUnit: (WeightUnit) -> Unit,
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
                    .navigationBarsPadding()
                    .imePadding()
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

                // Un solo lugar para cambiar foto y fondo: sin lápices
                // sueltos compitiendo en la cabecera del perfil.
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
                    Column(modifier = Modifier.weight(1f)) {
                        TextButton(onClick = onPickAvatar) {
                            Text(stringResource(R.string.profile_edit_change_photo))
                        }
                        TextButton(onClick = onPickBanner) {
                            Text(stringResource(R.string.profile_banner_edit))
                        }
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

                // Altura y peso en la unidad activa: el selector convierte el
                // número al vuelo y el dato canónico (cm/kg) se escribe al guardar.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    OutlinedTextField(
                        value = state.heightInput,
                        onValueChange = onEditHeight,
                        label = { Text(stringResource(R.string.profile_edit_height)) },
                        suffix = { Text(text = state.heightUnit.symbol) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    SingleChoiceSegmentedButtonRow {
                        HeightUnit.entries.forEachIndexed { index, unit ->
                            SegmentedButton(
                                selected = state.heightUnit == unit,
                                onClick = {
                                    haptics.segment()
                                    onSelectHeightUnit(unit)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = HeightUnit.entries.size,
                                ),
                                label = { Text(text = unit.symbol) },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    OutlinedTextField(
                        value = state.weightInput,
                        onValueChange = onEditWeight,
                        label = { Text(stringResource(R.string.profile_edit_weight)) },
                        suffix = { Text(text = state.weightUnit.symbol) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    SingleChoiceSegmentedButtonRow {
                        WeightUnit.entries.forEachIndexed { index, unit ->
                            SegmentedButton(
                                selected = state.weightUnit == unit,
                                onClick = {
                                    haptics.segment()
                                    onSelectWeightUnit(unit)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = WeightUnit.entries.size,
                                ),
                                label = { Text(text = unit.symbol) },
                            )
                        }
                    }
                }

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
                    val message = when (error) {
                        ProfileEditError.HEIGHT_INVALID -> stringResource(
                            R.string.profile_edit_error_height,
                            rangeLabel(state.heightUnit.validRange, state.heightUnit.symbol),
                        )
                        ProfileEditError.WEIGHT_INVALID -> stringResource(
                            R.string.profile_edit_error_weight,
                            rangeLabel(state.weightUnit.validRange, state.weightUnit.symbol),
                        )
                        else -> stringResource(editErrorLabel(error))
                    }
                    Text(
                        text = message,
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

/** Rango válido en la unidad activa, listo para el mensaje de error. */
private fun rangeLabel(range: IntRange, symbol: String): String =
    "${range.first}–${range.last} $symbol"
