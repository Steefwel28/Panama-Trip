package com.panamatrip.app.features.explore.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.EmptyState
import com.panamatrip.app.core.designsystem.component.ErrorState
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.core.ui.noticeTextRes
import com.panamatrip.app.core.ui.CollectionChoiceUi
import com.panamatrip.app.core.ui.CollectionPickerSheet
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.PostComment
import com.panamatrip.app.domain.model.TerrainStatus

@Composable
fun ExploreRoute(
    container: AppContainer,
    onOpenDestination: (String) -> Unit,
    onOpenPost: (String) -> Unit,
    onPlanRoute: (String) -> Unit,
    onOpenRecorder: () -> Unit,
    onNewPost: () -> Unit,
) {
    val viewModel: ExploreViewModel = viewModel(factory = ExploreViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            snackbarHostState.showSnackbar(resources.getString(notice.noticeTextRes()))
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshUserLocation()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ExploreScreen(
        state = state,
        onRetry = viewModel::retry,
        onOpenDestination = onOpenDestination,
        onOpenPost = onOpenPost,
        onOpenRecorder = onOpenRecorder,
        onNewPost = onNewPost,
        onLike = viewModel::toggleLike,
        onOpenComments = viewModel::openComments,
        onCloseComments = viewModel::closeComments,
        onSubmitComment = viewModel::submitComment,
        onToggleCommentLike = viewModel::toggleCommentLike,
        onOpenSaveSheet = viewModel::openSaveSheet,
        onCloseSheets = viewModel::closeSheets,
        onToggleSave = viewModel::toggleSave,
        onCreateCollection = viewModel::createCollectionAndSave,
        onPlanRoute = { destination ->
            viewModel.rememberRoute(destination)
            onPlanRoute(destination.id)
        },
    )
}

@Composable
fun ExploreScreen(
    state: ExploreUiState,
    onRetry: () -> Unit,
    onOpenDestination: (String) -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenRecorder: () -> Unit,
    onNewPost: () -> Unit,
    onLike: (CommunityPost) -> Unit,
    onOpenComments: (String) -> Unit,
    onCloseComments: () -> Unit,
    onSubmitComment: (String, String, TerrainStatus?) -> Unit,
    onToggleCommentLike: (PostComment) -> Unit = {},
    onOpenSaveSheet: (String) -> Unit,
    onCloseSheets: () -> Unit,
    onToggleSave: (String, CommunityPost) -> Unit,
    onCreateCollection: (String, CommunityPost) -> Unit,
    onPlanRoute: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    var headerVisible by rememberSaveable { mutableStateOf(true) }
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Solo vertical: los gestos horizontales del feed pasan intactos.
                if (source == NestedScrollSource.Drag) {
                    if (available.y < -HEADER_SCROLL_THRESHOLD && headerVisible) {
                        headerVisible = false
                    } else if (available.y > HEADER_SCROLL_THRESHOLD && !headerVisible) {
                        headerVisible = true
                    }
                }
                return Offset.Zero
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
    ) {
        AnimatedVisibility(
            visible = headerVisible,
            enter = expandVertically(animationSpec = PanamaMotion.spatial()) +
                slideInVertically(animationSpec = PanamaMotion.spatial()) { it / 3 },
            exit = shrinkVertically(animationSpec = PanamaMotion.spatial()) +
                slideOutVertically(animationSpec = PanamaMotion.spatial()) { it / 3 },
        ) {
            Column {
                ExploreHeader(
                    guestMode = (state as? ExploreUiState.Content)?.guestMode ?: false,
                    onOpenRecorder = onOpenRecorder,
                    onNewPost = onNewPost,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
                )
            }
        }

        when (state) {
            ExploreUiState.Loading -> ScreenLoading()
            is ExploreUiState.Error -> ErrorState(
                title = stringResource(R.string.error_title),
                body = stringResource(R.string.error_body),
                retryLabel = stringResource(R.string.error_retry),
                onRetry = onRetry,
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            is ExploreUiState.Empty -> EmptyExplore(onOpenRecorder = onOpenRecorder)
            is ExploreUiState.Content -> {
                CommunityFeed(
                    posts = state.posts,
                    guestMode = state.guestMode,
                    onLike = onLike,
                    onOpenComments = onOpenComments,
                    onOpenSaveSheet = onOpenSaveSheet,
                    onPlanRoute = onPlanRoute,
                    onOpenPost = onOpenPost,
                    modifier = Modifier.weight(1f),
                )

                state.commentSheet?.let { sheet ->
                    CommentsSheet(
                        sheet = sheet,
                        guestMode = state.guestMode,
                        onDismiss = onCloseComments,
                        onSubmit = onSubmitComment,
                        onToggleCommentLike = onToggleCommentLike,
                    )
                }
                state.saveSheet?.let { sheet ->
                    CollectionPickerSheet(
                        destinationName = sheet.post.destination.name,
                        choices = sheet.collections.map { collection ->
                            CollectionChoiceUi(
                                id = collection.id,
                                name = collection.name,
                                symbol = collection.symbol,
                                postCount = collection.postCount,
                                selected = collection.containsPost,
                            )
                        },
                        onDismiss = onCloseSheets,
                        onToggle = { collectionId -> onToggleSave(collectionId, sheet.post) },
                        onCreate = { name -> onCreateCollection(name, sheet.post) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreHeader(
    guestMode: Boolean,
    onOpenRecorder: () -> Unit,
    onNewPost: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPanamaHaptics()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.cardPadding, vertical = Dimens.tightGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(
            onClick = {
                haptics.confirm()
                onOpenRecorder()
            },
            modifier = Modifier.size(Dimens.minimumTouchTarget),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                contentDescription = stringResource(R.string.home_recorder_action),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.home_brand),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.2).sp,
                    fontStyle = FontStyle.Italic,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (guestMode) {
                TonalTag(
                    text = stringResource(R.string.explore_guest_mode),
                    tone = Tone.Neutral,
                )
            }
        }
        FilledIconButton(
            onClick = {
                haptics.confirm()
                onNewPost()
            },
            modifier = Modifier.size(Dimens.minimumTouchTarget),
        ) {
            Icon(
                imageVector = PanamaIcons.Plus,
                contentDescription = stringResource(R.string.home_compose_action),
            )
        }
    }
}

@Composable
private fun EmptyExplore(
    onOpenRecorder: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(
            title = stringResource(R.string.explore_empty_title),
            body = stringResource(R.string.explore_empty_body),
            actionLabel = stringResource(R.string.explore_empty_action),
            onAction = onOpenRecorder,
            modifier = Modifier.padding(top = Dimens.sectionGap),
        )
    }
}

/** Deslizamiento mínimo para plegar/desplegar la cabecera sin nervios. */
private const val HEADER_SCROLL_THRESHOLD = 6f
