package com.panamatrip.app.features.update.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.PanamaMotion

/**
 * Modal de actualización sobre la pantalla subyacente: el padre desenfoca su
 * contenido (API 31+) y aquí se dibuja el scrim sólido (API 26–30) y la
 * tarjeta con novedades y los botones «Más tarde» / «Actualizar».
 */
@Composable
fun UpdateGateOverlay(
    state: UpdateGateState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gate = state as? UpdateGateState.Visible ?: return
    if (!gate.showGate) return
    val context = LocalContext.current
    val haptics = rememberPanamaHaptics()

    BackHandler(onBack = onDismiss)

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim sólido que intercepta toques hacia el fondo desenfocado.
        Surface(
            color = Color.Black.copy(alpha = 0.60f),
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {}
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 0.dp,
            modifier = Modifier
                .align(Alignment.Center)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.sectionGap, vertical = Dimens.itemGap)
                .fillMaxWidth(),
        ) {
                Column(
                    modifier = Modifier.padding(Dimens.sectionGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdateAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = stringResource(R.string.update_available_title),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Black,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.update_available_version, gate.version),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    if (!gate.notes.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(Dimens.innerCorner),
                        ) {
                            Column(
                                modifier = Modifier
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(Dimens.cardPadding),
                            ) {
                                Text(
                                    text = stringResource(R.string.update_available_notes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                                Spacer(modifier = Modifier.height(Dimens.tightGap))
                                Text(
                                    text = gate.notes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                    ) {
                        OutlinedButton(
                            onClick = {
                                haptics.segment()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                        ) {
                            Text(stringResource(R.string.update_dismiss))
                        }
                        Button(
                            onClick = {
                                haptics.confirm()
                                // Abre descarga directa del APK si está adjunto, o el release en GitHub.
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(gate.downloadUrl)),
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                        ) {
                            Text(stringResource(R.string.update_install))
                        }
                    }
                }
            }
        }
}
