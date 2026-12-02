package com.panamatrip.app.features.directory.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.EmptyState
import com.panamatrip.app.core.designsystem.component.ErrorState
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.di.AppContainer

/**
 * Directorio completo de destinos: accesible desde el menú ☰ del Perfil.
 * Mantiene los filtros de sesión (vehículo, ecosistema, distancia) y las
 * métricas reales por card, pero fuera del feed social de Inicio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectoryRoute(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenDestination: (String) -> Unit,
) {
    val viewModel: DirectoryViewModel = viewModel(factory = DirectoryViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.directory_title),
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
        when (val content = state) {
            DirectoryUiState.Loading -> ScreenLoading(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.sectionGap),
            )
            is DirectoryUiState.Error -> ErrorState(
                title = stringResource(R.string.error_title),
                body = stringResource(R.string.error_body),
                retryLabel = stringResource(R.string.error_retry),
                onRetry = viewModel::retry,
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            DirectoryUiState.Empty -> EmptyState(
                title = stringResource(R.string.directory_empty_title),
                body = stringResource(R.string.directory_empty_body),
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            is DirectoryUiState.Content -> DirectoryContent(
                entries = content.entries,
                filters = content.filters,
                onToggleVehicle = viewModel::toggleVehicleFilter,
                onToggleEcosystem = viewModel::toggleEcosystemFilter,
                onToggleDistance = viewModel::toggleDistanceFilter,
                onClearFilters = viewModel::clearFilters,
                onOpenDestination = onOpenDestination,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
