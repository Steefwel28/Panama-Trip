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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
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
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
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
    var openedTrackId by rememberSaveable { mutableStateOf<String?>(null) }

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
        onOpenTrack = { track -> openedTrackId = track.id },
        showHeader = showHeader,
    )

    val openedTrack = (state as? SavedUiState.Content)
        ?.tracks
        ?.firstOrNull { it.id == openedTrackId }
    if (openedTrack != null) {
        val pointsFlow = remember(openedTrack.id) {
            container.trackRepository.observeTrackPoints(openedTrack.id)
        }
        TrackDetailSheet(
            track = openedTrack,
            pointsFlow = pointsFlow,
            healthConnectRepository = container.healthConnectRepository,
            onExport = { id ->
                openedTrackId = null
                exportTrackId = id
            },
            onDismiss = { openedTrackId = null },
        )
    }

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
    onOpenTrack: (RecordedTrack) -> Unit = {},
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        if (showHeader) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                SavedHeader(
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                        ),
                    ),
                    onCreateCollection = { showCreateDialog = true },
                )
            }
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            savedTabItems(
                state = state,
                showNewCollectionButton = !showHeader,
                onRequestNewCollection = { showCreateDialog = true },
                onSelectCollection = onSelectCollection,
                onUnsave = onUnsave,
                onRetry = onRetry,
                onOpenDestination = onOpenDestination,
                onExplore = onExplore,
                onExportTrack = onExportTrack,
                onOpenTrack = onOpenTrack,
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

/**
 * Ítems de «Por visitar» insertables directamente en cualquier [LazyColumn]
 * padre (usado tanto en Perfil con scroll unificado como en [SavedScreen]).
 * Mantiene el scroll horizontal para colecciones y cuadrícula de 2 columnas.
 */
fun LazyListScope.savedTabItems(
    state: SavedUiState,
    showNewCollectionButton: Boolean,
    onRequestNewCollection: () -> Unit,
    onSelectCollection: (String?) -> Unit,
    onUnsave: (CommunityPost, String) -> Unit,
    onRetry: () -> Unit,
    onOpenDestination: (String) -> Unit,
    onExplore: () -> Unit,
    onExportTrack: (String) -> Unit,
    onOpenTrack: (RecordedTrack) -> Unit,
) {
    if (showNewCollectionButton) {
        item(key = "saved-new-collection") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.cardPadding, vertical = Dimens.tightGap),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onRequestNewCollection) {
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
    }

    when (state) {
        SavedUiState.Loading -> item(key = "saved-loading") { ScreenLoading() }
        is SavedUiState.Error -> item(key = "saved-error") {
            ErrorState(
                title = stringResource(R.string.error_title),
                body = stringResource(R.string.error_body),
                retryLabel = stringResource(R.string.error_retry),
                onRetry = onRetry,
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
        }
        SavedUiState.Empty -> item(key = "saved-empty") {
            EmptyState(
                title = stringResource(R.string.saved_empty_title),
                body = stringResource(R.string.saved_empty_body),
                actionLabel = stringResource(R.string.saved_empty_action),
                onAction = onExplore,
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
        }
        is SavedUiState.Content -> {
            // Fila horizontal de colecciones estilo Instagram + «Ver todos».
            item(key = "saved-collections-row") {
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
            }

            // Pistas GPS grabadas: abrir al tocar para ver mapa/métricas, o exportar directo.
            if (state.tracks.isNotEmpty()) {
                item(key = "saved-tracks-header") {
                    Box(modifier = Modifier.padding(horizontal = Dimens.cardPadding)) {
                        SectionHeader(
                            title = stringResource(R.string.saved_tracks_title),
                            eyebrow = null,
                            subtitle = null,
                        )
                    }
                }
                items(
                    items = state.tracks.take(RECENT_TRACKS_COUNT),
                    key = { "saved-track-${it.id}" },
                ) { track ->
                    Box(modifier = Modifier.padding(horizontal = Dimens.cardPadding)) {
                        SavedTrackRow(
                            track = track,
                            onOpen = { onOpenTrack(track) },
                            onExport = { onExportTrack(track.id) },
                        )
                    }
                }
            }

            if (!state.hasSavedPosts) {
                item(key = "saved-no-posts") {
                    EmptyState(
                        title = stringResource(R.string.saved_no_posts_title),
                        body = stringResource(R.string.saved_no_posts_body),
                        actionLabel = stringResource(R.string.saved_empty_action),
                        onAction = onExplore,
                    )
                }
            } else {
                val rows = state.posts.chunked(SAVED_GRID_COLUMNS)
                items(
                    items = rows,
                    key = { row -> "saved-grid-row-${row.first().id}" },
                ) { rowPosts ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.cardPadding),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                    ) {
                        rowPosts.forEach { post ->
                            Box(modifier = Modifier.weight(1f)) {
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
                        repeat(SAVED_GRID_COLUMNS - rowPosts.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CreateCollectionDialogPublic(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    CreateCollectionDialog(onDismiss = onDismiss, onConfirm = onConfirm)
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

/** Losa de «Ver todos»: círculo tonal con conteo total, como los highlights. */
@Composable
private fun ViewAllTile(
    selected: Boolean,
    postCount: Int,
    onClick: () -> Unit,
) {
    ThemeAwareCard(
        onClick = onClick,
        modifier = Modifier.width(148.dp),
        baseColor = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        val titleColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        val subtitleColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = PanamaIcons.HeartOutline,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.saved_view_all),
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.saved_collection_count, postCount),
                style = MaterialTheme.typography.labelSmall,
                color = subtitleColor,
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
    ThemeAwareCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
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
                // Área táctil garantizada de 48dp con cápsula visual compacta de 32dp.
                IconButton(
                    onClick = onUnsave,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(Dimens.minimumTouchTarget),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = PanamaIcons.Bookmark,
                            contentDescription = stringResource(R.string.action_remove_saved),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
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
    ThemeAwareCard(
        onClick = onClick,
        modifier = Modifier.width(148.dp),
        baseColor = if (collection.selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = RoundedCornerShape(Dimens.cardCorner),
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
            val titleColor = if (collection.selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            val countColor = if (collection.selected) {
                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Column(modifier = Modifier.padding(Dimens.tightGap)) {
                Text(
                    text = stringResource(
                        R.string.saved_collection_title,
                        collection.symbol,
                        collection.name,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.saved_collection_count, collection.postCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = countColor,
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

/** Fila compacta de pista grabada: se abre al tocarla para ver mapa/detalle y permite exportar. */
@Composable
private fun SavedTrackRow(
    track: RecordedTrack,
    onOpen: () -> Unit,
    onExport: () -> Unit,
) {
    ThemeAwareCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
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
            IconButton(onClick = onOpen) {
                Icon(
                    imageVector = Icons.Rounded.Map,
                    contentDescription = stringResource(R.string.saved_track_open_map),
                    modifier = Modifier.size(Dimens.iconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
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

/** Pistas visibles en guardados: hasta 20 recientes, clicables para abrir mapa y detalle. */
private const val RECENT_TRACKS_COUNT = 20
