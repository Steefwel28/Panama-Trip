package com.panamatrip.app.features.explore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.database.seed.SeedCatalog
import com.panamatrip.app.core.designsystem.component.ErrorState
import com.panamatrip.app.core.designsystem.component.InfoNotice
import com.panamatrip.app.core.designsystem.component.MetricCapsule
import com.panamatrip.app.core.designsystem.component.MetricItem
import com.panamatrip.app.core.designsystem.component.OverlayTag
import com.panamatrip.app.core.designsystem.component.RatingInput
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.component.SecondaryActionButton
import com.panamatrip.app.core.designsystem.component.SocialAction
import com.panamatrip.app.core.designsystem.component.TerrainStatusChip
import com.panamatrip.app.core.designsystem.component.TonalImage
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.elevationLabel
import com.panamatrip.app.core.designsystem.labels.likesLabel
import com.panamatrip.app.core.designsystem.labels.monthYearLabel
import com.panamatrip.app.core.designsystem.labels.walkLabel
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.health.HealthConnectRepository
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.PostComment
import com.panamatrip.app.domain.model.TerrainStatus
import com.panamatrip.app.features.saved.ui.TrackDetailSheet
import com.panamatrip.app.features.trackrecorder.ui.LiveTrackMap
import kotlinx.coroutines.flow.flowOf

@Composable
fun PostDetailRoute(
    container: AppContainer,
    postId: String,
    onBack: () -> Unit,
    onOpenDestination: (String) -> Unit,
    onPlanRoute: (String) -> Unit,
) {
    val viewModel: PostDetailViewModel = viewModel(
        factory = PostDetailViewModel.factory(container, postId),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    PostDetailScreen(
        state = state,
        onBack = onBack,
        onOpenDestination = onOpenDestination,
        onPlanRoute = onPlanRoute,
        onToggleLike = viewModel::toggleLike,
        onToggleCommentLike = viewModel::toggleCommentLike,
        onSubmitComment = viewModel::submitComment,
        onRate = viewModel::rate,
        healthConnectRepository = container.healthConnectRepository,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostDetailScreen(
    state: PostDetailViewModel.UiState,
    onBack: () -> Unit,
    onOpenDestination: (String) -> Unit,
    onPlanRoute: (String) -> Unit,
    onToggleLike: (CommunityPost) -> Unit,
    onToggleCommentLike: (PostComment) -> Unit = {},
    onSubmitComment: (String, TerrainStatus?) -> Unit,
    onRate: (CommunityPost, Int) -> Unit,
    modifier: Modifier = Modifier,
    healthConnectRepository: HealthConnectRepository? = null,
) {
    when (state) {
        PostDetailViewModel.UiState.Loading -> ScreenLoading(modifier = modifier)
        PostDetailViewModel.UiState.Missing -> ErrorState(
            title = stringResource(R.string.post_missing_title),
            body = stringResource(R.string.post_missing_body),
            retryLabel = stringResource(R.string.action_back),
            onRetry = onBack,
            modifier = modifier.padding(top = Dimens.sectionGap),
        )
        is PostDetailViewModel.UiState.Content -> PostDetailContent(
            content = state,
            onBack = onBack,
            onOpenDestination = onOpenDestination,
            onPlanRoute = onPlanRoute,
            onToggleLike = onToggleLike,
            onToggleCommentLike = onToggleCommentLike,
            onSubmitComment = onSubmitComment,
            onRate = onRate,
            healthConnectRepository = healthConnectRepository,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostDetailContent(
    content: PostDetailViewModel.UiState.Content,
    onBack: () -> Unit,
    onOpenDestination: (String) -> Unit,
    onPlanRoute: (String) -> Unit,
    onToggleLike: (CommunityPost) -> Unit,
    onToggleCommentLike: (PostComment) -> Unit = {},
    onSubmitComment: (String, TerrainStatus?) -> Unit,
    onRate: (CommunityPost, Int) -> Unit,
    healthConnectRepository: HealthConnectRepository? = null,
    modifier: Modifier = Modifier,
) {
    val post = content.post
    val destination = post.destination
    val haptics = rememberPanamaHaptics()
    val isSeedPost = remember(post.id) { SeedCatalog.isSeedPostId(post.id) }
    val effectiveMedia = remember(post.id, post.media, post.imageUrl) { post.effectiveMediaItems() }
    val readOnly = content.guestMode || isSeedPost
    var draft by rememberSaveable { mutableStateOf("") }
    var terrainName by rememberSaveable { mutableStateOf<String?>(null) }
    val terrain = terrainName?.let { runCatching { TerrainStatus.valueOf(it) }.getOrNull() }
    var fullscreenMediaIndex by remember { mutableStateOf<Int?>(null) }
    var showExpandedRoute by rememberSaveable(post.id) { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
    ) {
        // Héroe a sangre con proporción coherente (sin aplastar) y toque para abrir visor completo.
        item(key = "hero") {
            Box(modifier = Modifier.fillMaxWidth()) {
                PostMediaCarousel(
                    post = post,
                    seed = post.id,
                    aspect = null,
                    inlineVideoPlayback = true,
                    onMediaClick = { index ->
                        haptics.segment()
                        fullscreenMediaIndex = index
                    },
                    onVideoOpen = { uri ->
                        haptics.segment()
                        val idx = effectiveMedia.indexOfFirst { it.uri == uri }.coerceAtLeast(0)
                        fullscreenMediaIndex = idx
                    },
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Black.copy(alpha = 0.48f),
                                    1f to Color.Transparent,
                                ),
                            ),
                        ),
                )
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(start = Dimens.tightGap),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = Color.White,
                    )
                }
                if (effectiveMedia.isNotEmpty() && effectiveMedia.first().type != com.panamatrip.app.domain.model.PostMediaType.VIDEO) {
                    OverlayTag(
                        text = stringResource(R.string.post_media_tap_zoom),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp),
                    )
                }
            }
        }

        if (isSeedPost) {
            item(key = "seed-readonly-notice") {
                InfoNotice(
                    text = stringResource(R.string.post_seed_readonly_notice),
                    modifier = Modifier.padding(horizontal = Dimens.cardPadding),
                )
            }
        }

        // Autor de la publicación, protagonista del detalle.
        item(key = "author") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.cardPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            ) {
                AuthorBadge(
                    initials = post.authorInitials,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = post.authorRole,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    OverlayTag(text = monthYearLabel(post.visitedMonth, post.visitedYear))
                    if (isSeedPost) {
                        Spacer(modifier = Modifier.height(Dimens.tightGap))
                        OverlayTag(text = stringResource(R.string.post_seed_readonly_tag))
                    } else if (post.photoVerified) {
                        Spacer(modifier = Modifier.height(Dimens.tightGap))
                        OverlayTag(text = stringResource(R.string.post_verified_on_site))
                    }
                }
            }
        }

        // Destino al que apunta la publicación: ficha completa a un toque.
        item(key = "destination") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.cardPadding)
                    .clickable(onClickLabel = stringResource(R.string.action_open_detail)) {
                        onOpenDestination(destination.id)
                    },
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    TonalTag(text = destination.province, tone = Tone.Secondary)
                    TonalTag(text = destination.ecosystem.displayName(), tone = Tone.Tertiary)
                }
                Text(
                    text = destination.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                MetricCapsule(
                    items = listOf(
                        MetricItem(
                            label = stringResource(R.string.metric_vehicle),
                            value = post.vehicleUsed.displayName(),
                        ),
                        MetricItem(
                            label = stringResource(R.string.metric_walk),
                            value = walkLabel(post.walkDistanceMeters, post.walkMinutes),
                            numeric = true,
                        ),
                        MetricItem(
                            label = stringResource(R.string.metric_elevation),
                            value = elevationLabel(destination.elevationGainMeters),
                            numeric = true,
                        ),
                    ),
                )
            }
        }

        item(key = "plan") {
            SecondaryActionButton(
                text = stringResource(R.string.action_plan_route),
                onClick = { onPlanRoute(destination.id) },
                modifier = Modifier.padding(horizontal = Dimens.cardPadding),
            )
        }

        // Sección compacta «Trayecto y mapa»: reutiliza el componente del feed
        // sin duplicar lógica y conecta el tap con la vista ampliada del recorrido.
        item(key = "route-trace") {
            PostRouteSection(
                destinationName = destination.name,
                routeSummary = content.routeSummary,
                onOpenExpandedRoute = {
                    haptics.segment()
                    showExpandedRoute = true
                },
                onOpenDestination = {
                    haptics.segment()
                    onOpenDestination(destination.id)
                },
                modifier = Modifier.padding(horizontal = Dimens.cardPadding),
            )
        }

        item(key = "caption") {
            Text(
                text = post.caption,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = Dimens.cardPadding),
            )
        }

        // Calificación con estrellas del destino al que apunta el post.
        item(key = "rating") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.cardPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Text(
                    text = stringResource(R.string.post_rating_title, destination.name),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                RatingInput(
                    rating = content.myRating,
                    enabled = !readOnly,
                    onRate = { rating ->
                        haptics.segment()
                        onRate(post, rating)
                    },
                )
                Text(
                    text = stringResource(R.string.post_rating_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Like con ráfaga animada, igual que en el feed.
        item(key = "like") {
            SocialAction(
                icon = if (post.isLiked) PanamaIcons.Heart else PanamaIcons.HeartOutline,
                contentDescription = stringResource(R.string.action_like),
                onClick = {
                    haptics.toggle(!post.isLiked)
                    onToggleLike(post)
                },
                label = likesLabel(post.likeCount),
                selected = post.isLiked,
                // Invitado o publicación semilla = solo lectura.
                enabled = !readOnly,
                modifier = Modifier.padding(horizontal = Dimens.cardPadding),
            )
        }

        // Comentarios directos en el mismo LazyColumn (sin scroll vertical anidado).
        item(key = "comments-header") {
            Text(
                text = stringResource(R.string.comments_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = Dimens.cardPadding),
            )
        }
        if (content.comments.isEmpty()) {
            item(key = "comments-empty") {
                Text(
                    text = stringResource(R.string.comments_sheet_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Dimens.cardPadding, vertical = Dimens.itemGap),
                )
            }
        } else {
            items(items = content.comments, key = { "detail-comment-${it.id}" }) { comment ->
                CommentRow(
                    comment = comment,
                    onToggleLike = onToggleCommentLike.takeIf { !readOnly },
                    likesEnabled = !readOnly,
                    modifier = Modifier.padding(horizontal = Dimens.cardPadding),
                )
            }
        }
        item(key = "composer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = Dimens.cardPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                if (isSeedPost) {
                    Text(
                        text = stringResource(R.string.post_seed_readonly_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (content.guestMode) {
                    // Invitado = solo lectura: sin chips ni composer, un
                    // aviso sereno debajo de los comentarios existentes.
                    Text(
                        text = stringResource(R.string.comments_sheet_signin_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.comments_sheet_quick_chips),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TerrainStatus.entries.forEach { status ->
                            TerrainStatusChip(
                                status = status,
                                selected = terrain == status,
                                onClick = {
                                    haptics.segment()
                                    terrainName = if (terrain == status) null else status.name
                                },
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                    ) {
                        TextField(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(stringResource(R.string.comments_sheet_placeholder)) },
                            shape = RoundedCornerShape(Dimens.innerCorner),
                            maxLines = 3,
                        )
                        Button(
                            onClick = {
                                haptics.confirm()
                                onSubmitComment(draft, terrain)
                                draft = ""
                                terrainName = null
                            },
                            enabled = draft.isNotBlank() || terrain != null,
                            modifier = Modifier.heightIn(min = Dimens.minimumTouchTarget),
                        ) {
                            Icon(
                                imageVector = PanamaIcons.Check,
                                contentDescription = stringResource(R.string.comments_sheet_send),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    fullscreenMediaIndex?.let { index ->
        PostMediaFullscreenDialog(
            items = effectiveMedia,
            initialIndex = index,
            title = destination.name,
            onDismiss = { fullscreenMediaIndex = null },
        )
    }

    if (showExpandedRoute) {
        when (val summary = content.routeSummary) {
            is PostRouteSummary.GpxTrack -> {
                val pointsFlow = remember(summary.track.id, summary.track.points.size) {
                    flowOf(summary.track.points)
                }
                TrackDetailSheet(
                    track = summary.track,
                    pointsFlow = pointsFlow,
                    cubittMetrics = summary.cubittMetrics,
                    pois = summary.pois,
                    terrainTags = summary.terrainTags,
                    healthConnectRepository = healthConnectRepository,
                    onDismiss = { showExpandedRoute = false },
                )
            }
            is PostRouteSummary.NoGpx -> {
                if (summary.referencePath.size >= 2) {
                    PostReferenceRouteSheet(
                        destinationName = destination.name,
                        summary = summary,
                        onOpenDestination = {
                            showExpandedRoute = false
                            onOpenDestination(destination.id)
                        },
                        onDismiss = { showExpandedRoute = false },
                    )
                } else {
                    showExpandedRoute = false
                }
            }
        }
    }
}

@Composable
private fun PostRouteSection(
    destinationName: String,
    routeSummary: PostRouteSummary,
    onOpenExpandedRoute: () -> Unit,
    onOpenDestination: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        Text(
            text = stringResource(R.string.post_route_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        when (routeSummary) {
            is PostRouteSummary.GpxTrack -> {
                RouteTraceCard(
                    destinationName = routeSummary.title,
                    path = routeSummary.path,
                    walkDistanceMeters = routeSummary.distanceMeters,
                    elevationGainMeters = routeSummary.elevationGainMeters,
                    onClick = onOpenExpandedRoute,
                )
            }
            is PostRouteSummary.NoGpx -> {
                if (routeSummary.referencePath.size >= 2) {
                    RouteTraceCard(
                        destinationName = destinationName,
                        path = routeSummary.referencePath,
                        walkDistanceMeters = routeSummary.distanceMeters,
                        elevationGainMeters = routeSummary.elevationGainMeters,
                        actionLabel = stringResource(R.string.post_route_open_map),
                        supportingNote = stringResource(R.string.post_route_no_gpx_reference_note),
                        onClick = onOpenExpandedRoute,
                    )
                } else {
                    PostRouteEmptyCard(onOpenDestination = onOpenDestination)
                }
            }
        }
    }
}

@Composable
private fun PostRouteEmptyCard(
    onOpenDestination: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ThemeAwareCard(
        modifier = modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Icon(
                    imageVector = PanamaIcons.Route,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.post_route_empty_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.post_route_empty_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(
                onClick = onOpenDestination,
                shape = RoundedCornerShape(Dimens.innerCorner),
                modifier = Modifier.heightIn(min = Dimens.minimumTouchTarget),
            ) {
                Text(
                    text = stringResource(R.string.post_route_open_destination),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostReferenceRouteSheet(
    destinationName: String,
    summary: PostRouteSummary.NoGpx,
    onOpenDestination: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = Dimens.cardPadding)
                .padding(bottom = Dimens.sectionGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                Text(
                    text = destinationName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TonalTag(
                    text = stringResource(R.string.post_route_no_gpx_badge),
                    tone = Tone.Neutral,
                )
            }
            LiveTrackMap(
                path = summary.referencePath,
                fitFullPath = true,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                ThemeAwareCard(
                    modifier = Modifier.weight(1f),
                    baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(Dimens.innerCorner),
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.itemGap),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.recorder_stat_distance),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = distanceLabel(summary.distanceMeters),
                            style = MetricType.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                ThemeAwareCard(
                    modifier = Modifier.weight(1f),
                    baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(Dimens.innerCorner),
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.itemGap),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.recorder_stat_elevation),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = elevationLabel(summary.elevationGainMeters),
                            style = MetricType.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.post_route_reference_sheet_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SecondaryActionButton(
                text = stringResource(R.string.post_route_open_destination),
                onClick = onOpenDestination,
            )
        }
    }
}
