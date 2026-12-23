package com.panamatrip.app.features.saved.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.SectionHeader
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.intents.ShareIntents
import com.panamatrip.app.domain.repository.ExportFormat
import java.io.File

/**
 * Hoja sólida de exportación de pista: superficie `surfaceContainerHighest`
 * sin translucidez, con las dos opciones de formato. La acción de compartir
 * (ACTION_SEND + FileProvider) vive en [rememberTrackShareLauncher] para
 * reutilizarla desde el grabador y desde el historial de guardados.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackExportSheet(
    onDismiss: () -> Unit,
    onExport: (ExportFormat) -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            SectionHeader(
                title = stringResource(R.string.track_export_title),
                eyebrow = null,
                subtitle = null,
            )
            ExportFormat.entries.forEach { format ->
                Surface(
                    onClick = {
                        haptics.confirm()
                        onExport(format)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(Dimens.innerCorner),
                ) {
                    Row(
                        modifier = Modifier.padding(Dimens.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.iconSize),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(
                                when (format) {
                                    ExportFormat.GPX -> R.string.track_export_gpx
                                    ExportFormat.GEOJSON -> R.string.track_export_geojson
                                },
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(Dimens.itemGap))
        }
    }
}

/**
 * Launcher tipo ShareSheet: exporta el archivo vía `FileProvider`
 * (authority `com.panamatrip.app.fileprovider`) y abre el selector del
 * sistema con permiso de lectura otorgado por URI. El intent lo construye
 * [ShareIntents.shareTrackFile], única fuente del `clipData` + flag.
 */
@Composable
fun rememberTrackShareLauncher(): (File, ExportFormat) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { }

    return { file, format ->
        val sendIntent = ShareIntents.shareTrackFile(context, file, format.mimeType)
        launcher.launch(Intent.createChooser(sendIntent, file.nameWithoutExtension))
    }
}
