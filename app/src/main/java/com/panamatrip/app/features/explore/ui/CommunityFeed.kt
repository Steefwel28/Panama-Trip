package com.panamatrip.app.features.explore.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.EmptyState
import com.panamatrip.app.core.designsystem.component.MetricCapsule
import com.panamatrip.app.core.designsystem.component.MetricItem
import com.panamatrip.app.core.designsystem.component.OverlayTag
import com.panamatrip.app.core.designsystem.component.SocialAction
import com.panamatrip.app.core.designsystem.component.TonalImage
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.commentsLabel
import com.panamatrip.app.core.designsystem.labels.distanceFromYouLabel
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.elevationLabel
import com.panamatrip.app.core.designsystem.labels.likesLabel
import com.panamatrip.app.core.designsystem.labels.monthYearLabel
import com.panamatrip.app.core.designsystem.labels.walkLabel
import com.panamatrip.app.core.designsystem.theme.BrandPalette
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.MetricType
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.core.database.seed.SeedCatalog
import com.panamatrip.app.domain.model.CommunityPost
import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.PostMediaItem
import com.panamatrip.app.domain.model.PostMediaType
import kotlin.math.cos
import kotlin.math.min

@Composable
fun CommunityFeed(
    posts: List<FeedPostUi>,
    guestMode: Boolean,
    onLike: (CommunityPost) -> Unit,
    onOpenComments: (String) -> Unit,
    onOpenSaveSheet: (String) -> Unit,
    onPlanRoute: (Destination) -> Unit,
    onOpenPost: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (posts.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.feed_empty_title),
            body = stringResource(R.string.feed_empty_body),
            modifier = modifier,
            icon = PanamaIcons.Chat,
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Dimens.sectionGap),
        verticalArrangement = Arrangement.spacedBy(Dimens.sectionGap),
    ) {
        items(items = posts, key = { it.post.id }) { item ->
            CommunityPostCard(
                item = item,
                guestMode = guestMode,
                onLike = onLike,
                onOpenComments = onOpenComments,
                onOpenSaveSheet = onOpenSaveSheet,
                onPlanRoute = onPlanRoute,
                onOpenPost = onOpenPost,
            )
        }
    }
}

@Composable
private fun CommunityPostCard(
    item: FeedPostUi,
    guestMode: Boolean,
    onLike: (CommunityPost) -> Unit,
    onOpenComments: (String) -> Unit,
    onOpenSaveSheet: (String) -> Unit,
    onPlanRoute: (Destination) -> Unit,
    onOpenPost: (String) -> Unit,
) {
    val post = item.post
    val destination = post.destination
    val openDetailLabel = stringResource(R.string.action_open_post)
    val haptics = rememberPanamaHaptics()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = PanamaMotion.spatial()),
    ) {
        PostMediaHero(
            post = post,
            contentDescription = stringResource(R.string.photo_of, destination.name),
            onClickLabel = openDetailLabel,
            onOpenDetail = {
                haptics.segment()
                onOpenPost(post.id)
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.overlayPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                AuthorBadge(initials = post.authorInitials)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Text(
                        text = post.authorRole,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.90f),
                    )
                }
                OverlayTag(text = monthYearLabel(post.visitedMonth, post.visitedYear))
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(Dimens.overlayPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                OverlayTag(text = distanceFromYouLabel(item.distanceMeters))
                if (SeedCatalog.isSeedPostId(post.id)) {
                    OverlayTag(text = stringResource(R.string.post_seed_badge))
                }
                post.activityTag?.let { tag -> OverlayTag(text = tag) }
                if (post.photoVerified) {
                    OverlayTag(text = stringResource(R.string.post_verified_on_site))
                }
                Text(
                    text = destination.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
                Text(
                    text = stringResource(
                        R.string.destination_meta,
                        destination.province,
                        destination.ecosystem.displayName(),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Spacer(modifier = Modifier.height(4.dp))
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

        Column(
            modifier = Modifier.padding(horizontal = Dimens.overlayPadding, vertical = Dimens.itemGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            // Orden estricto en Inicio: primero las fotos arriba, luego el mapa/trazo.
            if (item.trackPath.size >= 2) {
                FeedRouteTraceCard(
                    destinationName = destination.name,
                    path = item.trackPath,
                    walkDistanceMeters = post.walkDistanceMeters,
                    elevationGainMeters = destination.elevationGainMeters,
                    onClick = {
                        haptics.segment()
                        onOpenPost(post.id)
                    },
                )
            }
            val mentionColor = MaterialTheme.colorScheme.primary
            val annotatedCaption = remember(post.caption, mentionColor) {
                buildMentionAnnotatedString(post.caption, mentionColor)
            }
            Text(
                text = annotatedCaption,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = CAPTION_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SocialAction(
                    icon = if (post.isLiked) PanamaIcons.Heart else PanamaIcons.HeartOutline,
                    contentDescription = stringResource(R.string.action_like),
                    onClick = {
                        haptics.toggle(!post.isLiked)
                        onLike(post)
                    },
                    label = likesLabel(post.likeCount),
                    selected = post.isLiked,
                    // Invitado = solo lectura: el corazón se ve apagado.
                    enabled = !guestMode,
                )
                SocialAction(
                    icon = PanamaIcons.Chat,
                    contentDescription = stringResource(R.string.action_comment),
                    onClick = { onOpenComments(post.id) },
                    label = commentsLabel(post.commentCount),
                )
                SocialAction(
                    icon = if (post.savedCollectionIds.isEmpty()) {
                        PanamaIcons.BookmarkOutline
                    } else {
                        PanamaIcons.Bookmark
                    },
                    contentDescription = stringResource(R.string.action_save),
                    onClick = {
                        haptics.segment()
                        onOpenSaveSheet(post.id)
                    },
                    selected = post.savedCollectionIds.isNotEmpty(),
                    selectedTint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.weight(1f))
                PlanRouteButton(onClick = { onPlanRoute(destination) })
            }
        }
    }
}

/**
 * Lista efectiva de medios de una publicación: usa `post.media` si existe y,
 * para publicaciones legacy o semilla editoriales, sintetiza su portada para
 * que siempre sea tocable y navegable en el visor a pantalla completa.
 */
fun CommunityPost.effectiveMediaItems(): List<PostMediaItem> = when {
    media.isNotEmpty() -> media
    imageUrl.isNotBlank() -> listOf(
        PostMediaItem(
            id = "cover-$id",
            uri = imageUrl,
            mimeType = "image/*",
            type = PostMediaType.PHOTO,
            width = 1200,
            height = 1500,
        ),
    )
    else -> emptyList()
}

/**
 * Carrusel de media de una publicación: fotos y videos en un HorizontalPager
 * con proporción coherente (sin aplastar verticales ni panorámicas) y contador
 * "n/total". Los videos usan Media3 ExoPlayer real en `AndroidView`.
 */
@Composable
fun PostMediaCarousel(
    post: CommunityPost,
    modifier: Modifier = Modifier,
    seed: String = post.id,
    aspect: Float? = null,
    inlineVideoPlayback: Boolean = false,
    onVideoOpen: (String) -> Unit = {},
    onPhotoClick: (() -> Unit)? = null,
    onMediaClick: ((Int) -> Unit)? = null,
) {
    val media = remember(post.id, post.media, post.imageUrl) { post.effectiveMediaItems() }
    if (media.isEmpty()) {
        val tapAction: (() -> Unit)? = when {
            onMediaClick != null -> ({ onMediaClick(0) })
            onPhotoClick != null -> onPhotoClick
            else -> null
        }
        TonalImage(
            imageUrl = post.imageUrl,
            contentDescription = null,
            seed = seed,
            modifier = modifier
                .aspectRatio(aspect ?: DEFAULT_PORTRAIT_ASPECT)
                .then(if (tapAction != null) Modifier.clickable(onClick = tapAction) else Modifier),
        )
        return
    }
    val pagerState = rememberPagerState(pageCount = { media.size })
    val current = media[pagerState.currentPage.coerceIn(0, media.lastIndex)]
    val resolvedAspect = aspect ?: resolveMediaAspectRatio(current)

    Box(modifier = modifier.aspectRatio(resolvedAspect)) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val item = media[page]
            val isActivePage = pagerState.currentPage == page
            if (item.type == PostMediaType.VIDEO) {
                if (inlineVideoPlayback) {
                    ExoVideoPlayer(
                        uri = item.uri,
                        isActivePage = isActivePage,
                        autoPlay = false,
                        showController = true,
                        onOpenFullscreen = {
                            if (onMediaClick != null) {
                                onMediaClick(page)
                            } else {
                                onVideoOpen(item.uri)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    // En el feed nunca montamos un ExoPlayer por tarjeta para evitar
                    // saturar los decoders de hardware al hacer scroll; la reproducción
                    // real con Media3 abre al tocar o en el detalle.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .clickable {
                                if (onMediaClick != null) {
                                    onMediaClick(page)
                                } else {
                                    onVideoOpen(item.uri)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        TonalImage(
                            imageUrl = post.imageUrl.takeIf { it.isNotBlank() && it != item.uri },
                            contentDescription = stringResource(R.string.video_play),
                            seed = "$seed-video-$page",
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.36f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .background(Color.Black.copy(alpha = 0.64f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = PanamaIcons.Play,
                                    contentDescription = stringResource(R.string.video_play),
                                    modifier = Modifier.size(32.dp),
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }
            } else {
                val tapAction: (() -> Unit)? = when {
                    onMediaClick != null -> ({ onMediaClick(page) })
                    onPhotoClick != null -> onPhotoClick
                    else -> null
                }
                TonalImage(
                    imageUrl = item.uri,
                    contentDescription = null,
                    seed = "$seed-$page",
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (tapAction != null) Modifier.clickable(onClick = tapAction) else Modifier),
                )
            }
        }
        if (media.size > 1) {
            OverlayTag(
                text = "${pagerState.currentPage + 1}/${media.size}",
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
            )
        }
    }
}

internal fun resolveMediaAspectRatio(item: PostMediaItem): Float = when {
    item.type == PostMediaType.VIDEO ->
        if (item.width > 0 && item.height > 0) {
            item.aspectRatio.coerceIn(MIN_VIDEO_ASPECT, MAX_MEDIA_ASPECT)
        } else {
            VIDEO_FALLBACK_ASPECT
        }
    item.width > 0 && item.height > 0 ->
        item.aspectRatio.coerceIn(MIN_PHOTO_ASPECT, MAX_MEDIA_ASPECT)
    else -> DEFAULT_PORTRAIT_ASPECT
}

/**
 * Portada del post: foto en 1:1 o 3:4 según sus dimensiones reales; video en
 * 3:4 con botón play que abre el visor a pantalla completa.
 */
@Composable
private fun PostMediaHero(
    post: CommunityPost,
    contentDescription: String?,
    onClickLabel: String,
    onOpenDetail: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    var videoUri by remember(post.id) { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxWidth()) {
        PostMediaCarousel(
            post = post,
            seed = post.id,
            onVideoOpen = { uri -> videoUri = uri },
            onPhotoClick = onOpenDetail,
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Black.copy(alpha = 0.64f),
                            0.45f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.88f),
                        ),
                    ),
                ),
        )

        content()
    }

    videoUri?.let { uri ->
        PostVideoViewer(uri = uri, onDismiss = { videoUri = null })
    }
}

@Composable
fun AuthorBadge(
    initials: String,
    containerColor: Color = Color.Black.copy(alpha = 0.56f),
    contentColor: Color = Color.White,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(containerColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
        )
    }
}

@Composable
private fun PlanRouteButton(onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(Dimens.innerCorner),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = PanamaIcons.Route,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.action_plan_route),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/**
 * Vista compacta de mapa/trazo debajo de las fotos en el feed de Inicio:
 * muestra el trazo real de la ruta con inicio, fin, distancia y desnivel.
 */
@Composable
private fun FeedRouteTraceCard(
    destinationName: String,
    path: List<GeoPoint>,
    walkDistanceMeters: Int,
    elevationGainMeters: Int,
    onClick: () -> Unit,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    val routeColor = MaterialTheme.colorScheme.primary
    val startColor = Color(BrandPalette.TrackStart)
    val endColor = MaterialTheme.colorScheme.tertiary

    ThemeAwareCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.innerCorner),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .size(width = 88.dp, height = 56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                val stepX = size.width / 4f
                val stepY = size.height / 3f
                for (i in 1..3) {
                    drawLine(gridColor, Offset(stepX * i, 0f), Offset(stepX * i, size.height), 1f)
                }
                for (j in 1..2) {
                    drawLine(gridColor, Offset(0f, stepY * j), Offset(size.width, stepY * j), 1f)
                }
                val pts = projectFeedTrace(path, size.width, size.height)
                if (pts.size >= 2) {
                    val line = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        pts.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        path = line,
                        color = routeColor,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawCircle(color = startColor, radius = 5f, center = pts.first())
                    drawCircle(color = endColor, radius = 5f, center = pts.last())
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.feed_route_trace_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                Text(
                    text = destinationName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${distanceLabel(walkDistanceMeters)} · ${elevationLabel(elevationGainMeters)}",
                    style = MetricType.Small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TonalTag(
                text = stringResource(R.string.feed_route_trace_open),
                tone = Tone.Primary,
            )
        }
    }
}

private fun projectFeedTrace(path: List<GeoPoint>, width: Float, height: Float): List<Offset> {
    val minLat = path.minOf { it.latitude }
    val maxLat = path.maxOf { it.latitude }
    val minLng = path.minOf { it.longitude }
    val maxLng = path.maxOf { it.longitude }
    val meanLat = (minLat + maxLat) / 2.0
    val lngScale = cos(Math.toRadians(meanLat)).coerceAtLeast(0.2)
    val spanX = ((maxLng - minLng) * lngScale).coerceAtLeast(0.0004)
    val spanY = (maxLat - minLat).coerceAtLeast(0.0004)
    val pad = min(width, height) * 0.16f
    val scale = min((width - pad * 2f) / spanX.toFloat(), (height - pad * 2f) / spanY.toFloat())
    val midLng = (minLng + maxLng) / 2.0
    val midLat = (minLat + maxLat) / 2.0
    return path.map { pt ->
        Offset(
            x = width / 2f + ((pt.longitude - midLng) * lngScale * scale).toFloat(),
            y = height / 2f - ((pt.latitude - midLat) * scale).toFloat(),
        )
    }
}

private fun buildMentionAnnotatedString(text: String, mentionColor: Color) = buildAnnotatedString {
    val regex = Regex("@[\\p{L}0-9_.-]+")
    var cursor = 0
    for (match in regex.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        withStyle(SpanStyle(color = mentionColor, fontWeight = FontWeight.SemiBold)) {
            append(match.value)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

private const val CAPTION_MAX_LINES = 4
private const val DEFAULT_PORTRAIT_ASPECT = 4f / 5f
private const val VIDEO_FALLBACK_ASPECT = 3f / 4f
private const val MIN_PHOTO_ASPECT = 0.75f
private const val MIN_VIDEO_ASPECT = 0.65f
private const val MAX_MEDIA_ASPECT = 1.5f
