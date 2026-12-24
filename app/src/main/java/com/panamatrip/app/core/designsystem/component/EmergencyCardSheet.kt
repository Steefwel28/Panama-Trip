package com.panamatrip.app.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.domain.profile.EmergencyProfile
import com.panamatrip.app.domain.profile.HeightUnit
import com.panamatrip.app.domain.profile.WeightUnit

/**
 * Ficha de emergencia: resumen local y privado del perfil (grupo sanguíneo,
 * altura, peso) con marcado directo al 911. Nunca muestra datos del feed.
 * Los datos viven solo en este teléfono; el rescatista debe desbloquear.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencyCardSheet(
    userName: String,
    emergency: EmergencyProfile,
    onCall911: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: (() -> Unit)? = null,
    heightUnit: HeightUnit = HeightUnit.CM,
    weightUnit: WeightUnit = WeightUnit.KG,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    start = Dimens.cardPadding,
                    end = Dimens.cardPadding,
                    bottom = Dimens.sectionGap,
                ),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(R.string.emergency_card_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = userName.ifBlank { stringResource(R.string.emergency_card_no_name) },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (emergency.isEmpty) {
                Text(
                    text = stringResource(R.string.emergency_card_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                EmergencyMetricRow(
                    label = stringResource(R.string.emergency_card_blood),
                    value = emergency.bloodType?.symbol
                        ?: stringResource(R.string.emergency_card_unknown),
                    emphasized = true,
                )
                emergency.heightCm?.let { centimeters ->
                    EmergencyMetricRow(
                        label = stringResource(R.string.emergency_card_height),
                        // La ficha respeta la unidad activa; el dato sigue
                        // siendo canónico en cm y se convierte solo al pintar.
                        value = stringResource(
                            R.string.emergency_card_height_value,
                            heightUnit.fromCanonical(centimeters),
                            heightUnit.symbol,
                        ),
                    )
                }
                emergency.weightKg?.let { kilograms ->
                    EmergencyMetricRow(
                        label = stringResource(R.string.emergency_card_weight),
                        value = stringResource(
                            R.string.emergency_card_weight_value,
                            weightUnit.fromCanonical(kilograms),
                            weightUnit.symbol,
                        ),
                    )
                }
            }

            Button(
                onClick = onCall911,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = Dimens.buttonHeight),
                shape = RoundedCornerShape(Dimens.innerCorner),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = null,
                )
                Text(
                    text = stringResource(R.string.emergency_call_911),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = Dimens.tightGap),
                )
            }

            if (onEdit != null) {
                TextButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.emergency_card_edit))
                }
            }

            Text(
                text = stringResource(R.string.emergency_card_privacy),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmergencyMetricRow(
    label: String,
    value: String,
    emphasized: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = if (emphasized) {
                MaterialTheme.typography.displaySmall
            } else {
                MaterialTheme.typography.titleLarge
            },
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
