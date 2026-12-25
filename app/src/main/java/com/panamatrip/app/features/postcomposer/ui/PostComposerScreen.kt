package com.panamatrip.app.features.postcomposer.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.EmptyState
import com.panamatrip.app.core.designsystem.component.ErrorState
import com.panamatrip.app.core.designsystem.component.PrimaryActionButton
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.component.SecondaryActionButton
import com.panamatrip.app.core.designsystem.component.TonalImage
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.distanceLabel
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.core.ui.LocalSnackbarHostState
import com.panamatrip.app.core.ui.noticeTextRes
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.model.PostMediaType
import com.panamatrip.app.domain.model.TrackActivity
import com.panamatrip.app.domain.photo.ExifCheck
import com.panamatrip.app.domain.photo.ExifVerification
import kotlinx.coroutines.delay

@Composable
fun PostComposerRoute(
    container: AppContainer,
    onBack: () -> Unit,
    onPublished: () -> Unit,
    initialTrackId: String? = null,
) {
    val viewModel: PostComposerViewModel = viewModel(
        factory = PostComposerViewModel.factory(container, initialTrackId),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            snackbarHostState.showSnackbar(resources.getString(notice.noticeTextRes()))
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event == PostComposerEvent.PUBLISHED) onPublished()
        }
    }

    val context = LocalContext.current
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(MAX_MEDIA_ITEMS),
    ) { uris ->
        viewModel.addMedia(uris)
    }
    val mediaLocationPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        mediaPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
        )
    }
    val openPicker = {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_MEDIA_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            mediaLocationPermission.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
        } else {
            mediaPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
            )
        }
    }

    PostComposerScreen(
        state = state,
        onBack = onBack,
        onRetry = viewModel::retry,
        onSelectDestination = viewModel::selectDestination,
        onAddMedia = openPicker,
        onRemoveMedia = viewModel::removeMedia,
        onTitleChange = viewModel::updateTitle,
        onCaptionChange = viewModel::updateCaption,
        onInsertMention = viewModel::insertMention,
        onInsertHashtag = viewModel::insertHashtag,
        onSelectActivityType = viewModel::selectActivityType,
        onSelectDifficulty = viewModel::selectDifficulty,
        onSearchChange = viewModel::updateSearch,
        onSelectTrack = viewModel::selectTrack,
        onPublish = { tagLabel -> viewModel.publish(tagLabel) },
        onFinishSummary = viewModel::finishAfterSummary,
    )
}

@Composable
fun PostComposerScreen(
    state: PostComposerUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectDestination: (String) -> Unit,
    onAddMedia: () -> Unit,
    onRemoveMedia: (String) -> Unit,
    onTitleChange: (String) -> Unit = {},
    onCaptionChange: (String) -> Unit,
    onInsertMention: (String) -> Unit = {},
    onInsertHashtag: (String) -> Unit = {},
    onSelectActivityType: (TrackActivity) -> Unit = {},
    onSelectDifficulty: (PerceivedDifficulty) -> Unit = {},
    onSearchChange: (String) -> Unit,
    onSelectTrack: (String) -> Unit,
    onPublish: (String?) -> Unit,
    onFinishSummary: () -> Unit = onBack,
    modifier: Modifier = Modifier,
) {
    val savedSummary = (state as? PostComposerUiState.Content)?.savedSummary

    Box(modifier = modifier.fillMaxSize()) {
        if (savedSummary != null) {
            SavedActivityClosingStage(
                summary = savedSummary,
                onContinue = onFinishSummary,
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                ComposerHeader(
                    onBack = onBack,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
                )

                when (state) {
                    PostComposerUiState.Loading -> ScreenLoading()
                    is PostComposerUiState.Error -> ErrorState(
                        title = stringResource(R.string.error_title),
                        body = stringResource(R.string.error_body),
                        retryLabel = stringResource(R.string.error_retry),
                        onRetry = onRetry,
                        modifier = Modifier.padding(top = Dimens.sectionGap),
                    )
                    PostComposerUiState.Empty -> EmptyState(
                        title = stringResource(R.string.composer_empty_title),
                        body = stringResource(R.string.composer_empty_body),
                        actionLabel = stringResource(R.string.action_back),
                        onAction = onBack,
                        modifier = Modifier.padding(top = Dimens.sectionGap),
                    )
                    is PostComposerUiState.Content -> ComposerContent(
                        content = state,
                        onSelectDestination = onSelectDestination,
                        onAddMedia = onAddMedia,
                        onRemoveMedia = onRemoveMedia,
                        onTitleChange = onTitleChange,
                        onCaptionChange = onCaptionChange,
                        onInsertMention = onInsertMention,
                        onInsertHashtag = onInsertHashtag,
                        onSelectActivityType = onSelectActivityType,
                        onSelectDifficulty = onSelectDifficulty,
                        onSearchChange = onSearchChange,
                        onSelectTrack = onSelectTrack,
                        onPublish = onPublish,
                    )
                }
            }
        }
    }
}

@Composable
private fun ComposerHeader(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.cardPadding, vertical = Dimens.itemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = PanamaIcons.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                modifier = Modifier.size(Dimens.iconSize),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.composer_eyebrow),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                text = stringResource(R.string.composer_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComposerContent(
    content: PostComposerUiState.Content,
    onSelectDestination: (String) -> Unit,
    onAddMedia: () -> Unit,
    onRemoveMedia: (String) -> Unit,
    onTitleChange: (String) -> Unit,
    onCaptionChange: (String) -> Unit,
    onInsertMention: (String) -> Unit,
    onInsertHashtag: (String) -> Unit,
    onSelectActivityType: (TrackActivity) -> Unit,
    onSelectDifficulty: (PerceivedDifficulty) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectTrack: (String) -> Unit,
    onPublish: (String?) -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val activityLabel = content.activityType.displayName()
    val difficultyLabel = content.difficulty.displayName()
    val composedActivityTag = "$activityLabel · $difficultyLabel"
    val destinationItemIndex = if (content.isBusy) 4 else 3

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(
            start = Dimens.cardPadding,
            end = Dimens.cardPadding,
            top = Dimens.tightGap,
            bottom = Dimens.sectionGap,
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
    ) {
        if (content.isBusy) {
            item(key = "busy") {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        // 1. Título, descripción con `@` solo para cuentas, `#` para lugares/temas y chip de ubicación
        item(key = "title-and-description") {
            ThemeAwareCard(
                modifier = Modifier.fillMaxWidth(),
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(Dimens.cardCorner),
            ) {
                Column(
                    modifier = Modifier.padding(Dimens.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                ) {
                    // Chip/selector estructurado de ubicación vinculado al catálogo o GPX
                    val binding = content.locationBinding
                    val locationChipLabel = when {
                        binding == null -> stringResource(R.string.composer_location_chip_pick)
                        binding.isGpxLinked -> stringResource(
                            R.string.composer_location_chip_gpx,
                            binding.destinationName,
                            binding.linkedTrackName.orEmpty(),
                        )
                        else -> stringResource(
                            R.string.composer_location_chip_catalog,
                            binding.destinationName,
                            binding.province,
                        )
                    }
                    FilterChip(
                        selected = binding != null,
                        onClick = {
                            haptics.segment()
                            scope.launch {
                                listState.animateScrollToItem(destinationItemIndex)
                            }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                        label = {
                            Text(
                                text = locationChipLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (binding?.isGpxLinked == true) {
                                    PanamaIcons.Route
                                } else {
                                    PanamaIcons.Pin
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )

                    OutlinedTextField(
                        value = content.title,
                        onValueChange = onTitleChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.composer_activity_title_label)) },
                        placeholder = { Text(stringResource(R.string.composer_activity_title_placeholder)) },
                        singleLine = true,
                        shape = RoundedCornerShape(Dimens.innerCorner),
                    )
                    OutlinedTextField(
                        value = content.caption,
                        onValueChange = onCaptionChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.composer_caption_label)) },
                        placeholder = { Text(stringResource(R.string.composer_caption_placeholder)) },
                        shape = RoundedCornerShape(Dimens.innerCorner),
                        minLines = 3,
                        maxLines = 5,
                    )
                    if (content.mentionSuggestions.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.composer_mentions_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                        ) {
                            items(content.mentionSuggestions, key = { "m-$it" }) { mention ->
                                AssistChip(
                                    onClick = {
                                        haptics.segment()
                                        onInsertMention(mention)
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                                    label = { Text(mention) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }
                    if (content.hashtagSuggestions.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.composer_hashtags_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                        ) {
                            items(content.hashtagSuggestions, key = { "h-$it" }) { hashtag ->
                                AssistChip(
                                    onClick = {
                                        haptics.segment()
                                        onInsertHashtag(hashtag)
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                                    label = { Text(hashtag) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Tipo de actividad (Senderismo por defecto) + Dificultad percibida
        item(key = "type-and-difficulty") {
            ThemeAwareCard(
                modifier = Modifier.fillMaxWidth(),
                baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(Dimens.cardCorner),
            ) {
                Column(
                    modifier = Modifier.padding(Dimens.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                        Text(
                            text = stringResource(R.string.composer_activity_type_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            TrackActivity.entries.forEach { option ->
                                FilterChip(
                                    selected = content.activityType == option,
                                    onClick = {
                                        haptics.segment()
                                        onSelectActivityType(option)
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                                    label = { Text(option.displayName()) },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                        Text(
                            text = stringResource(R.string.composer_difficulty_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            PerceivedDifficulty.entries.forEach { level ->
                                FilterChip(
                                    selected = content.difficulty == level,
                                    onClick = {
                                        haptics.segment()
                                        onSelectDifficulty(level)
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                                    label = { Text(level.displayName()) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Fotos y video
        item(key = "media") {
            MediaCarouselCard(
                media = content.media,
                enabled = !content.isBusy,
                onAddMedia = onAddMedia,
                onRemoveMedia = onRemoveMedia,
            )
        }

        // 4. Destino (compacto) y ruta vinculada si existe
        item(key = "destination") {
            DestinationSection(
                content = content,
                onSelectDestination = onSelectDestination,
                onSearchChange = onSearchChange,
            )
        }

        if (content.tracks.isNotEmpty()) {
            item(key = "track") {
                TrackSection(
                    content = content,
                    onSelectTrack = onSelectTrack,
                )
            }
        }

        item(key = "publish") {
            PrimaryActionButton(
                text = stringResource(R.string.composer_publish),
                onClick = {
                    haptics.confirm()
                    onPublish(composedActivityTag)
                },
                enabled = content.canPublish,
                icon = PanamaIcons.Check,
            )
        }
    }
}

/**
 * Animación corta de cierre (~850 ms) con resorte expresivo antes de mostrar
 * la tarjeta de resumen de la actividad guardada.
 */
@Composable
private fun SavedActivityClosingStage(
    summary: SavedActivitySummary,
    onContinue: () -> Unit,
) {
    val haptics = rememberPanamaHaptics()
    var showSummaryCard by remember(summary) { mutableStateOf(false) }
    val checkScale = remember(summary) { Animatable(0.55f) }

    LaunchedEffect(summary) {
        haptics.confirm()
        checkScale.animateTo(1f, animationSpec = PanamaMotion.bouncy())
        delay(CLOSING_ANIMATION_HOLD_MILLIS)
        showSummaryCard = true
    }

    AnimatedContent(
        targetState = showSummaryCard,
        transitionSpec = {
            fadeIn(tween(260)) togetherWith fadeOut(tween(200))
        },
        label = "savedActivityTransition",
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding(),
    ) { ready ->
        if (!ready) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(Dimens.sectionGap),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(72.dp)
                        .graphicsLayer {
                            scaleX = checkScale.value
                            scaleY = checkScale.value
                        },
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.composer_saving_done_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(Dimens.cardPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ThemeAwareCard(
                    modifier = Modifier.fillMaxWidth(),
                    baseColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(Dimens.cardCorner),
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = stringResource(R.string.composer_summary_heading),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = summary.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (summary.description.isNotBlank()) {
                            Text(
                                text = summary.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                        ) {
                            TonalTag(text = summary.activityType.displayName(), tone = Tone.Primary)
                            TonalTag(text = summary.difficulty.displayName(), tone = Tone.Tertiary)
                            TonalTag(text = summary.destinationName, tone = Tone.Secondary)
                            TonalTag(
                                text = stringResource(R.string.composer_media_count, summary.mediaCount),
                                tone = Tone.Neutral,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        PrimaryActionButton(
                            text = stringResource(R.string.composer_summary_continue),
                            onClick = {
                                haptics.segment()
                                onContinue()
                            },
                            icon = PanamaIcons.Check,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PerceivedDifficulty.displayName(): String = stringResource(
    when (this) {
        PerceivedDifficulty.EASY -> R.string.composer_difficulty_easy
        PerceivedDifficulty.MODERATE -> R.string.composer_difficulty_moderate
        PerceivedDifficulty.CHALLENGING -> R.string.composer_difficulty_challenging
        PerceivedDifficulty.EPIC -> R.string.composer_difficulty_epic
    },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DestinationSection(
    content: PostComposerUiState.Content,
    onSelectDestination: (String) -> Unit,
    onSearchChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
        Text(
            text = stringResource(R.string.composer_destination_label),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        OutlinedTextField(
            value = content.searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.composer_search_placeholder)) },
            leadingIcon = {
                Icon(
                    imageVector = PanamaIcons.Compass,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.iconSize),
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(Dimens.innerCorner),
        )
        content.nearby?.let { nearby ->
            FilterChip(
                selected = content.selectedDestination?.id == nearby.destination.id,
                onClick = { onSelectDestination(nearby.destination.id) },
                modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                label = {
                    Text(
                        text = stringResource(
                            R.string.composer_nearby_chip,
                            distanceLabel(nearby.distanceMeters),
                        ),
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = PanamaIcons.Pin,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }
        if (content.destinations.isEmpty()) {
            Text(
                text = stringResource(R.string.composer_search_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                content.destinations.forEach { destination ->
                    FilterChip(
                        selected = destination.id == content.selectedDestination?.id,
                        onClick = { onSelectDestination(destination.id) },
                        modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                        label = { Text(destination.name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaCarouselCard(
    media: List<ComposerMediaUi>,
    enabled: Boolean,
    onAddMedia: () -> Unit,
    onRemoveMedia: (String) -> Unit,
) {
    ThemeAwareCard(
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(vertical = Dimens.itemGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = Dimens.cardPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Icon(
                    imageVector = PanamaIcons.Camera,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.iconSize),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.composer_media_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (media.isNotEmpty()) {
                    TonalTag(
                        text = stringResource(R.string.composer_media_count, media.size),
                        tone = Tone.Neutral,
                    )
                }
            }

            if (media.isEmpty()) {
                Text(
                    text = stringResource(R.string.composer_media_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Dimens.cardPadding),
                )
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Dimens.cardPadding),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
                ) {
                    items(items = media, key = { it.id }) { item ->
                        MediaThumbnail(
                            item = item,
                            enabled = enabled,
                            onRemove = { onRemoveMedia(item.id) },
                        )
                    }
                }
                VerificationSummary(media = media)
            }

            SecondaryActionButton(
                text = stringResource(
                    if (media.isEmpty()) {
                        R.string.composer_media_add
                    } else {
                        R.string.composer_media_add_more
                    },
                ),
                onClick = onAddMedia,
                enabled = enabled && media.size < MAX_MEDIA_ITEMS,
                icon = PanamaIcons.Plus,
                modifier = Modifier.padding(horizontal = Dimens.cardPadding),
            )
        }
    }
}

@Composable
private fun MediaThumbnail(
    item: ComposerMediaUi,
    enabled: Boolean,
    onRemove: () -> Unit,
) {
    Box(modifier = Modifier.size(width = 132.dp, height = 176.dp)) {
        if (item.type == PostMediaType.VIDEO) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(Dimens.innerCorner),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = PanamaIcons.Play,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            TonalImage(
                imageUrl = item.fileUri,
                contentDescription = stringResource(R.string.composer_media_selected),
                seed = item.id,
                corner = Dimens.innerCorner,
                modifier = Modifier.fillMaxSize(),
            )
        }
        IconButton(
            onClick = onRemove,
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(Dimens.minimumTouchTarget),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = PanamaIcons.Close,
                    contentDescription = stringResource(R.string.composer_media_remove),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (item.type == PostMediaType.VIDEO) {
            TonalTag(
                text = stringResource(R.string.composer_media_video_tag),
                tone = Tone.Primary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp),
            )
        }
    }
}

@Composable
private fun VerificationSummary(media: List<ComposerMediaUi>) {
    val photo = media.firstOrNull { it.type == PostMediaType.PHOTO && it.check != null }
        ?: return
    val check = photo.check ?: return
    Row(
        modifier = Modifier.padding(horizontal = Dimens.cardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        VerificationTag(check = check)
        check.distanceMeters?.let { distance ->
            TonalTag(
                text = stringResource(
                    R.string.composer_distance_to_destination,
                    distanceLabel(distance),
                ),
                tone = Tone.Neutral,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackSection(
    content: PostComposerUiState.Content,
    onSelectTrack: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
        Text(
            text = stringResource(R.string.composer_track_label),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            content.tracks.forEach { track ->
                FilterChip(
                    selected = content.linkedTrackId == track.id,
                    onClick = { onSelectTrack(track.id) },
                    modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                    label = {
                        Text(
                            text = stringResource(
                                R.string.composer_track_option,
                                track.name.ifBlank { stringResource(R.string.composer_track_unnamed) },
                                distanceLabel(track.distanceMeters),
                            ),
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = PanamaIcons.Route,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun VerificationTag(check: ExifCheck) {
    val textRes = when (check.verification) {
        ExifVerification.VERIFIED_ON_SITE -> R.string.post_verified_on_site
        ExifVerification.OUTSIDE_RADIUS -> R.string.post_outside_radius
        ExifVerification.NO_GPS -> R.string.post_no_gps_verification
    }
    val tone = when (check.verification) {
        ExifVerification.VERIFIED_ON_SITE -> Tone.Primary
        ExifVerification.OUTSIDE_RADIUS -> Tone.Tertiary
        ExifVerification.NO_GPS -> Tone.Neutral
    }
    TonalTag(text = stringResource(textRes), tone = tone)
}

private const val MAX_MEDIA_ITEMS = 10
private const val CLOSING_ANIMATION_HOLD_MILLIS = 680L
