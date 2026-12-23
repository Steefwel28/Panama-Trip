package com.panamatrip.app.features.saved.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.EmptyState
import com.panamatrip.app.core.designsystem.component.ErrorState
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.component.SectionHeader
import com.panamatrip.app.core.designsystem.component.TonalImage
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.durationLabel
import com.panamatrip.app.core.designsystem.labels.trackTimestampLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.core.ui.noticeTextRes
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.RecordedTrack
import com.panamatrip.app.domain.repository.ExportFormat
import kotlinx.coroutines.launch

@Composable
fun SavedRoute(
    container: AppContainer,
    onOpenDestination: (String) -> Unit,
    onExplore: () -> Unit,
    showHeader: Boolean = true,
) {
    val viewModel: SavedViewModel = viewModel(factory = SavedViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val shareTrack = rememberTrackShareLauncher()
    var exportTrackId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            snackbarHostState.showSnackbar(resources.getString(notice.noticeTextRes()))
        }
    }

    // Exporta vía repositorio y comparte; éxito y error por snackbar raíz.
    val runExport: (String, ExportFormat) -> Unit = { trackId, format ->
        scope.launch {
            viewModel.exportTrack(trackId, format)
                .onSuccess { file ->
                    shareTrack(file, format)
                    snackbarHostState.showSnackbar(resources.getString(R.string.saved_export_success))
                }
                .onFailure {
                    snackbarHostState.showSnackbar(resources.getString(R.string.saved_export_error))
                }
        }
    }

    SavedScreen(
        state = state,
        onSelectCollection = viewModel::selectCollection,
        onCreateCollection = viewModel::createCollection,
        onUnsave = viewModel::unsave,
        onRetry = viewModel::retry,
        onOpenDestination = onOpenDestination,
        onExplore = onExplore,
        onExportTrack = { trackId -> exportTrackId = trackId },
        showHeader = showHeader,
    )

    if (exportTrackId != null) {
        TrackExportSheet(
            onDismiss = { exportTrackId = null },
            onExport = { format ->
                val trackId = exportTrackId
                exportTrackId = null
                if (trackId != null) runExport(trackId, format)
            },
        )
    }
}

@Composable
fun SavedScreen(
    state: SavedUiState,
    onSelectCollection: (String?) -> Unit,
    onCreateCollection: (String) -> Unit,
    onUnsave: (CommunityPost, String) -> Unit,
    onRetry: () -> Unit,
    onOpenDestination: (String) -> Unit,
    onExplore: () -> Unit,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
    onExportTrack: (String) -> Unit = {},
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        if (showHeader) {
            SavedHeader(
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
                onCreateCollection = { showCreateDialog = true },
            )
        } else {
            // Dentro de Perfil la cabecera se oculta, pero crear colecciones
            // debe seguir siendo una acción visible y no un gesto escondido.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.cardPadding, vertical = Dimens.tightGap),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = { showCreateDialog = true }) {
                    Icon(
                        imageVector = PanamaIcons.Plus,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.saved_new_collection))
                }
            }
        }

        when (state) {
            SavedUiState.Loading -> ScreenLoading()
            is SavedUiState.Error -> ErrorState(
                title = stringResource(R.string.error_title),
                body = stringResource(R.string.error_body),
                retryLabel = stringResource(R.string.error_retry),
                onRetry = onRetry,
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            SavedUiState.Empty -> EmptyState(
                title = stringResource(R.string.saved_empty_title),
                body = stringResource(R.string.saved_empty_body),
                actionLabel = stringResource(R.string.saved_empty_action),
                onAction = onExplore,
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            is SavedUiState.Content -> SavedContent(
                state = state,
                onSelectCollection = onSelectCollection,
                onUnsave = onUnsave,
                onOpenDestination = onOpenDestination,
                onExplore = onExplore,
                onExportTrack = onExportTrack,
            )
        }
    }

    if (showCreateDialog) {
        CreateCollectionDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onCreateCollection(name)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun SavedHeader(
    onCreateCollection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.cardPadding, vertical = Dimens.itemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.saved_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                text = stringResource(R.string.saved_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        IconButton(onClick = onCreateCollection) {
            Icon(
                imageVector = PanamaIcons.Plus,
                contentDescription = stringResource(R.string.saved_new_collection),
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SavedContent(
    state: SavedUiState.Content,
    onSelectCollection: (String?) -> Unit,
    onUnsave: (CommunityPost, String) -> Unit,
    onOpenDestination: (String) -> Unit,
    onExplore: () -> Unit,
    onExportTrack: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Fila de colecciones estilo Instagram: las suyas + «Ver todos» al
        // final. «Ver todos» quita el filtro y revela el historial completo.
        LazyRow(
            contentPadding = PaddingValues(horizontal = Dimens.cardPadding),
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            if (state.collections.isEmpty()) {
                item(key = "collections-empty") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                    ) {
                        Text(
                            text = stringResource(R.string.saved_collections_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ViewAllTile(
                            selected = state.selectedCollectionId == null,
                            postCount = 0,
                            onClick = { onSelectCollection(null) },
                        )
                    }
                }
            } else {
                items(items = state.collections, key = { it.id }) { collection ->
                    CollectionTile(
                        collection = collection,
                        onClick = { onSelectCollection(collection.id) },
                    )
                }
                item(key = "view-all") {
                    ViewAllTile(
                        selected = state.selectedCollectionId == null,
                        postCount = state.collections.sumOf { it.postCount },
                        onClick = { onSelectCollection(null) },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(Dimens.itemGap))

        // Pistas GPS recientes: exportación directa sin salir de guardados.
        if (state.tracks.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(horizontal = Dimens.cardPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                SectionHeader(
                    title = stringResource(R.string.saved_tracks_title),
                    eyebrow = null,
                    subtitle = null,
                )
                state.tracks
                    .take(RECENT_TRACKS_COUNT)
                    .forEach { track ->
                        SavedTrackRow(
                            track = track,
                            onExport = { onExportTrack(track.id) },
                        )
                    }
            }
            Spacer(modifier = Modifier.height(Dimens.itemGap))
        }

        if (!state.hasSavedPosts) {
            EmptyState(
                title = stringResource(R.string.saved_no_posts_title),
                body = stringResource(R.string.saved_no_posts_body),
                actionLabel = stringResource(R.string.saved_empty_action),
                onAction = onExplore,
            )
        } else {
            // Historial cronológico de guardados (más reciente primero): miniatura
            // grande arriba y título corto debajo, para deslizar de un vistazo.
            LazyVerticalGrid(
                columns = GridCells.Fixed(SAVED_GRID_COLUMNS),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    start = Dimens.cardPadding,
                    end = Dimens.cardPadding,
                    bottom = Dimens.sectionGap,
                ),
                horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            ) {
                items(items = state.posts, key = { it.id }) { post ->
                    SavedGridCard(
                        post = post,
                        onOpen = { onOpenDestination(post.destination.id) },
                        onUnsave = {
                            val collectionId = state.selectedCollectionId
                                ?: post.savedCollectionIds.firstOrNull()
                            if (collectionId != null) onUnsave(post, collectionId)
                        },
                    )
                }
            }
        }
    }
}

/** Losa de «Ver todos»: círculo tonal con conteo total, como los highlights. */
@Composable
private fun ViewAllTile(
    selected: Boolean,
    postCount: Int,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .width(148.dp)
            .clickable(onClick = onClick),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
    ) {
        Column(
            modifier = Modifier.height(132.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = PanamaIcons.HeartOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.saved_view_all),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = stringResource(R.string.saved_collection_count, postCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SavedGridCard(
    post: CommunityPost,
    onOpen: () -> Unit,
    onUnsave: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
    ) {
        Column {
            Box {
                TonalImage(
                    imageUrl = post.imageUrl,
                    contentDescription = stringResource(R.string.photo_of, post.destination.name),
                    seed = post.id,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(SAVED_THUMB_RATIO),
                )
                // Cápsula sólida tonal (sin translucidez) para desguardar
                // sin salir de la miniatura.
                IconButton(
                    onClick = onUnsave,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(Dimens.tightGap)
                        .size(32.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = CircleShape,
                        ),
                ) {
                    Icon(
                        imageVector = PanamaIcons.Bookmark,
                        contentDescription = stringResource(R.string.action_remove_saved),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Column(
                modifier = Modifier.padding(Dimens.tightGap),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = post.destination.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = post.destination.province,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CollectionTile(
    collection: SavedCollectionUi,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .width(148.dp)
            .clickable(onClick = onClick),
        color = if (collection.selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
    ) {
        Column {
            TonalImage(
                imageUrl = collection.previewImageUrl,
                contentDescription = null,
                seed = collection.id,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp),
            )
            Column(modifier = Modifier.padding(Dimens.tightGap)) {
            Text(
                text = stringResource(
                    R.string.saved_collection_title,
                    collection.symbol,
                    collection.name,
                ),
                style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.saved_collection_count, collection.postCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CreateCollectionDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.saved_new_collection)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                Text(
                    text = stringResource(R.string.saved_new_collection_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.saved_new_collection_placeholder)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
            ) {
                Text(text = stringResource(R.string.saved_new_collection_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

/** Fila compacta de pista grabada, con exportar a un toque. */
@Composable
private fun SavedTrackRow(
    track: RecordedTrack,
    onExport: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
        tonalElevation = Dimens.tonalElevation,
    ) {
        Row(
            modifier = Modifier.padding(Dimens.itemGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Icon(
                imageVector = PanamaIcons.Route,
                contentDescription = null,
                modifier = Modifier.size(Dimens.iconSize),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = track.destinationName
                        ?: stringResource(R.string.recorder_no_destination),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = trackTimestampLabel(track.startedAtEpochMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        R.string.recorder_history_meta,
                        distanceLabel(track.distanceMeters),
                        durationLabel(track.activeDurationMillis),
                    ),
                    style = MetricType.Small,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            IconButton(onClick = onExport) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.track_export_title),
                    modifier = Modifier.size(Dimens.iconSize),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private const val SAVED_GRID_COLUMNS = 2
private const val SAVED_THUMB_RATIO = 4f / 3f

/** Pistas visibles en guardados: las más recientes, el historial completo vive en el grabador. */
private const val RECENT_TRACKS_COUNT = 3
