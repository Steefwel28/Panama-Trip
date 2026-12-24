package com.panamatrip.app.features.explore.ui

import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.OverlayTag
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.domain.model.PostMediaItem
import com.panamatrip.app.domain.model.PostMediaType
import java.io.File

/**
 * Resuelve una URI reproducible para Media3: soporta `content://`, `file://`,
 * URLs remotas y rutas absolutas locales guardadas en el almacenamiento interno.
 */
internal fun resolvePlayableVideoUri(raw: String): Uri {
    val trimmed = raw.trim()
    if (trimmed.startsWith("/")) {
        return Uri.fromFile(File(trimmed))
    }
    return Uri.parse(trimmed)
}

/**
 * Reproductor real con Media3 / ExoPlayer montado en `AndroidView`.
 * Pausa automáticamente al cambiar de página del carrusel o ir a segundo plano,
 * y libera recursos en `DisposableEffect` para no dejar audio ni decoders colgados.
 */
@Composable
fun ExoVideoPlayer(
    uri: String,
    isActivePage: Boolean,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = false,
    showController: Boolean = true,
    onOpenFullscreen: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var playbackError by remember(uri) { mutableStateOf(false) }
    var isBuffering by remember(uri) { mutableStateOf(true) }

    val exoPlayer = remember(context, uri) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            setMediaItem(MediaItem.fromUri(resolvePlayableVideoUri(uri)))
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = false
            prepare()
        }
    }

    LaunchedEffect(exoPlayer, isActivePage, autoPlay) {
        if (!isActivePage) {
            exoPlayer.pause()
        } else if (autoPlay) {
            exoPlayer.playWhenReady = true
            exoPlayer.play()
        }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val playerListener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = true
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playbackError = false
                }
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
            }
        }
        exoPlayer.addListener(playerListener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(playerListener)
            exoPlayer.stop()
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (playbackError) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(Dimens.innerCorner),
                modifier = Modifier.padding(Dimens.cardPadding),
            ) {
                Column(
                    modifier = Modifier.padding(Dimens.cardPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = stringResource(R.string.post_media_video_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FilledTonalButton(
                        onClick = {
                            playbackError = false
                            isBuffering = true
                            exoPlayer.prepare()
                            if (autoPlay || isActivePage) {
                                exoPlayer.playWhenReady = true
                                exoPlayer.play()
                            }
                        },
                        shape = RoundedCornerShape(Dimens.innerCorner),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.post_media_retry),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        } else {
            AndroidView(
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        player = exoPlayer
                        useController = showController
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        setBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = { playerView ->
                    if (playerView.player !== exoPlayer) {
                        playerView.player = exoPlayer
                    }
                    playerView.useController = showController
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (isBuffering) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(32.dp),
                )
            }
            if (onOpenFullscreen != null) {
                FilledTonalIconButton(
                    onClick = {
                        exoPlayer.pause()
                        onOpenFullscreen()
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.66f),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(Dimens.tightGap)
                        .size(Dimens.minimumTouchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = stringResource(R.string.post_media_fullscreen_open),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

/**
 * Visor multimedia a pantalla completa con `HorizontalPager` para fotos y videos:
 * - Fotos: *pinch-to-zoom* (`detectTransformGestures` + `graphicsLayer`) y doble toque.
 * - Videos: Media3 / ExoPlayer con pausa automática al cambiar de página y liberación al cerrar.
 */
@Composable
fun PostMediaFullscreenDialog(
    items: List<PostMediaItem>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    title: String? = null,
) {
    if (items.isEmpty()) return
    val safeInitial = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { items.size })
    var currentPageZoomed by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        currentPageZoomed = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Box(modifier = Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !currentPageZoomed,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    val item = items[page]
                    val isActive = pagerState.currentPage == page
                    if (item.type == PostMediaType.VIDEO) {
                        ExoVideoPlayer(
                            uri = item.uri,
                            isActivePage = isActive,
                            autoPlay = isActive,
                            showController = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .navigationBarsPadding(),
                        )
                    } else {
                        ZoomableFullscreenPhoto(
                            uri = item.uri,
                            contentDescription = stringResource(
                                R.string.post_media_photo_description,
                                page + 1,
                                items.size,
                            ),
                            isActivePage = isActive,
                            singlePage = items.size == 1,
                            onZoomChanged = { zoomed ->
                                if (isActive) currentPageZoomed = zoomed
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Barra superior limpia: título/contador + botón cerrar sólido.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = Dimens.cardPadding, vertical = Dimens.tightGap),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                ) {
                    if (!title.isNullOrBlank()) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.62f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    if (items.size > 1) {
                        OverlayTag(text = "${pagerState.currentPage + 1}/${items.size}")
                    }
                    Box(modifier = Modifier.weight(1f))
                    FilledTonalIconButton(
                        onClick = onDismiss,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.7f),
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = PanamaIcons.Close,
                            contentDescription = stringResource(R.string.video_close),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableFullscreenPhoto(
    uri: String,
    contentDescription: String,
    isActivePage: Boolean,
    singlePage: Boolean,
    onZoomChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var scale by remember(uri) { mutableFloatStateOf(MIN_ZOOM) }
    var offset by remember(uri) { mutableStateOf(Offset.Zero) }
    var isLoading by remember(uri) { mutableStateOf(true) }
    var hasError by remember(uri) { mutableStateOf(false) }
    var retryNonce by remember(uri) { mutableIntStateOf(0) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage) {
            scale = MIN_ZOOM
            offset = Offset.Zero
        }
    }

    LaunchedEffect(scale) {
        onZoomChanged(scale > ZOOM_ACTIVE_THRESHOLD)
    }

    val zoomModifier = if (singlePage || scale > ZOOM_ACTIVE_THRESHOLD) {
        Modifier.pointerInput(uri, singlePage, scale > ZOOM_ACTIVE_THRESHOLD) {
            detectTransformGestures { _, pan, zoom, _ ->
                val nextScale = (scale * zoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
                scale = nextScale
                offset = if (nextScale <= ZOOM_ACTIVE_THRESHOLD) {
                    Offset.Zero
                } else {
                    val maxOffsetX = (size.width * (nextScale - 1f)) / 2f
                    val maxOffsetY = (size.height * (nextScale - 1f)) / 2f
                    Offset(
                        x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                        y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY),
                    )
                }
            }
        }
    } else {
        // Sin zoom en galería multi-página: deja deslizar al HorizontalPager con 1 dedo
        // y activa pinch-to-zoom inmediatamente en cuanto entran 2 dedos.
        Modifier.pointerInput(uri) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                    val event = awaitPointerEvent()
                    if (event.changes.size >= 2) {
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val nextScale = (scale * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
                        scale = nextScale
                        if (nextScale > ZOOM_ACTIVE_THRESHOLD) {
                            val maxOffsetX = (size.width * (nextScale - 1f)) / 2f
                            val maxOffsetY = (size.height * (nextScale - 1f)) / 2f
                            offset = Offset(
                                x = (offset.x + panChange.x).coerceIn(-maxOffsetX, maxOffsetX),
                                y = (offset.y + panChange.y).coerceIn(-maxOffsetY, maxOffsetY),
                            )
                            event.changes.forEach { it.consume() }
                        }
                    }
                } while (event.changes.any { it.pressed })
            }
        }
    }

    Box(
        modifier = modifier
            .pointerInput(uri) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > ZOOM_ACTIVE_THRESHOLD) {
                            scale = MIN_ZOOM
                            offset = Offset.Zero
                        } else {
                            scale = DOUBLE_TAP_ZOOM
                            offset = Offset.Zero
                        }
                    },
                )
            }
            .then(zoomModifier),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(uri)
                .memoryCacheKey("$uri-$retryNonce")
                .crossfade(true)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            onLoading = {
                isLoading = true
                hasError = false
            },
            onSuccess = {
                isLoading = false
                hasError = false
            },
            onError = {
                isLoading = false
                hasError = true
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
        if (isLoading && !hasError) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(32.dp),
            )
        }
        if (hasError) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(Dimens.innerCorner),
                modifier = Modifier.padding(Dimens.cardPadding),
            ) {
                Column(
                    modifier = Modifier.padding(Dimens.cardPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = stringResource(R.string.post_media_photo_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FilledTonalButton(
                        onClick = {
                            hasError = false
                            isLoading = true
                            retryNonce++
                        },
                        shape = RoundedCornerShape(Dimens.innerCorner),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.post_media_retry),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Visor directo de un solo video a pantalla completa con Media3 / ExoPlayer.
 */
@Composable
fun PostVideoViewer(
    uri: String,
    onDismiss: () -> Unit,
) {
    PostMediaFullscreenDialog(
        items = listOf(
            PostMediaItem(
                id = "video-$uri",
                uri = uri,
                mimeType = "video/*",
                type = PostMediaType.VIDEO,
                width = 0,
                height = 0,
            ),
        ),
        initialIndex = 0,
        onDismiss = onDismiss,
    )
}

private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 4f
private const val DOUBLE_TAP_ZOOM = 2.5f
private const val ZOOM_ACTIVE_THRESHOLD = 1.02f
