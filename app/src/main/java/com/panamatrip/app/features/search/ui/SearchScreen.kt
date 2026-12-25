package com.panamatrip.app.features.search.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.EmptyState
import com.panamatrip.app.core.designsystem.component.ErrorState
import com.panamatrip.app.core.designsystem.component.ScreenLoading
import com.panamatrip.app.core.designsystem.component.TonalImage
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.haptic.rememberPanamaHaptics
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.distanceFromYouLabel
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.ThemeAwareCard
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.VehicleType
import com.panamatrip.app.domain.search.AuthorHit
import com.panamatrip.app.domain.search.HashtagHit
import com.panamatrip.app.domain.search.SearchFilter
import com.panamatrip.app.domain.social.SocialFeedFilter
import com.panamatrip.app.features.explore.ui.RouteTraceCard

/**
 * Pestaña Lupa:
 * - En reposo muestra sugerencias/descubrimiento de cuentas que NO sigue.
 * - Al buscar, ofrece filtros por Todo, Lugares, Personas y Hashtags sin tildes,
 *   reutilizando `RouteTraceCard` y navegando con `post/{postId}`.
 */
@Composable
fun SearchRoute(
    container: AppContainer,
    onOpenDestination: (String) -> Unit,
    onOpenPost: (String) -> Unit = {},
) {
    val viewModel: SearchViewModel = viewModel(factory = SearchViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()

    SearchScreen(
        state = state,
        query = query,
        activeFilter = filter,
        onQueryChange = viewModel::updateQuery,
        onFilterSelect = viewModel::selectFilter,
        onHashtagClick = viewModel::selectHashtag,
        onToggleFollow = viewModel::toggleFollowAuthor,
        onBlockAuthor = viewModel::blockAuthor,
        onRetry = viewModel::retry,
        onOpenDestination = onOpenDestination,
        onOpenPost = onOpenPost,
        onAuthorClick = viewModel::updateQuery,
    )
}

@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onOpenDestination: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    query: String = (state as? SearchUiState.Results)?.query.orEmpty(),
    activeFilter: SearchFilter = SearchFilter.ALL,
    onFilterSelect: (SearchFilter) -> Unit = {},
    onHashtagClick: (String) -> Unit = {},
    onToggleFollow: (String) -> Unit = {},
    onBlockAuthor: (String) -> Unit = {},
    onOpenPost: (String) -> Unit = {},
    onRetry: () -> Unit = {},
) {
    val haptics = rememberPanamaHaptics()

    Column(modifier = modifier.fillMaxSize()) {
        // Barra fija con safeDrawing: nunca invade reloj ni notificaciones.
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                        ),
                    ),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(text = stringResource(R.string.search_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.size(Dimens.minimumTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.search_clear),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(Dimens.innerCorner),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = Dimens.cardPadding,
                            end = Dimens.cardPadding,
                            top = Dimens.tightGap,
                            bottom = Dimens.tightGap,
                        ),
                )
                if (query.isNotBlank()) {
                    SearchFilterRow(
                        activeFilter = activeFilter,
                        onSelect = { selected ->
                            haptics.segment()
                            onFilterSelect(selected)
                        },
                    )
                }
            }
        }

        when (state) {
            SearchUiState.Loading -> ScreenLoading()
            SearchUiState.Error -> ErrorState(
                title = stringResource(R.string.error_title),
                body = stringResource(R.string.error_body),
                retryLabel = stringResource(R.string.error_retry),
                onRetry = onRetry,
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            is SearchUiState.NoMatches -> EmptyState(
                title = stringResource(R.string.search_no_matches_title),
                body = stringResource(R.string.search_no_matches_body),
                actionLabel = stringResource(R.string.search_clear_action),
                onAction = {
                    onFilterSelect(SearchFilter.ALL)
                    onQueryChange("")
                },
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            is SearchUiState.Discover -> {
                if (state.suggestedAuthors.isEmpty() && state.posts.isEmpty()) {
                    EmptyState(
                        title = stringResource(R.string.search_discover_empty_title),
                        body = stringResource(R.string.search_discover_empty_body),
                        modifier = Modifier.padding(top = Dimens.sectionGap),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = Dimens.cardPadding,
                            end = Dimens.cardPadding,
                            top = Dimens.itemGap,
                            bottom = Dimens.sectionGap,
                        ),
                        verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
                    ) {
                        if (state.suggestedAuthors.isNotEmpty()) {
                            item(key = "discover-people-header") {
                                SectionHeader(text = stringResource(R.string.search_discover_people_title))
                            }
                            items(
                                items = state.suggestedAuthors,
                                key = { "discover-author-${it.name}" },
                            ) { author ->
                                AuthorHitRow(
                                    author = author,
                                    isFollowed = false,
                                    onClick = {
                                        haptics.segment()
                                        onAuthorClick(author.name)
                                    },
                                    onToggleFollow = {
                                        haptics.confirm()
                                        onToggleFollow(author.name)
                                    },
                                    onExclude = {
                                        haptics.segment()
                                        onBlockAuthor(author.name)
                                    },
                                )
                            }
                        }
                        if (state.posts.isNotEmpty()) {
                            item(key = "discover-posts-header") {
                                SectionHeader(text = stringResource(R.string.search_discover_posts_title))
                            }
                            items(
                                items = state.posts,
                                key = { "discover-post-${it.post.id}" },
                            ) { item ->
                                SearchPostTraceCard(
                                    item = item,
                                    onOpenPost = {
                                        haptics.segment()
                                        onOpenPost(item.post.id)
                                    },
                                    onToggleFollow = {
                                        haptics.confirm()
                                        onToggleFollow(item.post.authorName)
                                    },
                                )
                            }
                        }
                    }
                }
            }
            is SearchUiState.Results -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Dimens.cardPadding,
                    end = Dimens.cardPadding,
                    top = Dimens.itemGap,
                    bottom = Dimens.sectionGap,
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            ) {
                val results = state.results
                if (results.destinations.isNotEmpty()) {
                    item(key = "destinations-header") {
                        SectionHeader(text = stringResource(R.string.search_section_destinations))
                    }
                    items(
                        count = results.destinations.size,
                        key = { "destination-${results.destinations[it].destination.id}" },
                    ) { index ->
                        val hit = results.destinations[index]
                        DestinationHitRow(
                            name = hit.destination.name,
                            province = hit.destination.province,
                            ecosystem = hit.destination.ecosystem,
                            vehicle = hit.destination.recommendedVehicle,
                            distanceMeters = hit.distanceMeters,
                            imageUrl = hit.destination.heroImageUrl,
                            seed = hit.destination.id,
                            onClick = {
                                haptics.segment()
                                onOpenDestination(hit.destination.id)
                            },
                        )
                    }
                }
                if (results.authors.isNotEmpty()) {
                    item(key = "authors-header") {
                        SectionHeader(text = stringResource(R.string.search_section_people))
                    }
                    items(
                        count = results.authors.size,
                        key = { "author-${results.authors[it].name}" },
                    ) { index ->
                        val author = results.authors[index]
                        val isFollowed = SocialFeedFilter.normalizeAuthorKey(author.name) in state.followedAuthorKeys
                        AuthorHitRow(
                            author = author,
                            isFollowed = isFollowed,
                            onClick = {
                                haptics.segment()
                                onAuthorClick(author.name)
                            },
                            onToggleFollow = {
                                haptics.confirm()
                                onToggleFollow(author.name)
                            },
                            onExclude = null,
                        )
                    }
                }
                if (results.hashtags.isNotEmpty()) {
                    item(key = "hashtags-header") {
                        SectionHeader(text = stringResource(R.string.search_section_hashtags))
                    }
                    item(key = "hashtags-row") {
                        HashtagHitsRow(
                            hashtags = results.hashtags,
                            onHashtagClick = { tag ->
                                haptics.segment()
                                onHashtagClick(tag)
                            },
                        )
                    }
                }
                if (state.postItems.isNotEmpty()) {
                    item(key = "posts-header") {
                        SectionHeader(text = stringResource(R.string.search_section_posts))
                    }
                    items(
                        items = state.postItems,
                        key = { "post-${it.post.id}" },
                    ) { item ->
                        SearchPostTraceCard(
                            item = item,
                            onOpenPost = {
                                haptics.segment()
                                onOpenPost(item.post.id)
                            },
                            onToggleFollow = {
                                haptics.confirm()
                                onToggleFollow(item.post.authorName)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchFilterRow(
    activeFilter: SearchFilter,
    onSelect: (SearchFilter) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(
            start = Dimens.cardPadding,
            end = Dimens.cardPadding,
            bottom = Dimens.tightGap,
        ),
        horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        items(items = SearchFilter.entries, key = { it.name }) { filter ->
            val labelRes = when (filter) {
                SearchFilter.ALL -> R.string.search_filter_all
                SearchFilter.PLACES -> R.string.search_filter_places
                SearchFilter.PEOPLE -> R.string.search_filter_people
                SearchFilter.HASHTAGS -> R.string.search_filter_hashtags
            }
            FilterChip(
                selected = activeFilter == filter,
                onClick = { onSelect(filter) },
                modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                label = {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )
        }
    }
}

@Composable
private fun HashtagHitsRow(
    hashtags: List<HashtagHit>,
    onHashtagClick: (String) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
        items(items = hashtags, key = { it.tag }) { hit ->
            Surface(
                onClick = { onHashtagClick(hit.tag) },
                modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(Dimens.innerCorner),
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tag,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.search_hashtag_count, hit.tag, hit.postCount),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.padding(top = Dimens.tightGap),
    )
}

@Composable
private fun DestinationHitRow(
    name: String,
    province: String,
    ecosystem: Ecosystem,
    vehicle: VehicleType,
    distanceMeters: Int,
    imageUrl: String,
    seed: String,
    onClick: () -> Unit,
) {
    ThemeAwareCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Row(
            modifier = Modifier.padding(Dimens.itemGap),
            horizontalArrangement = Arrangement.spacedBy(Dimens.itemGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TonalImage(
                imageUrl = imageUrl,
                contentDescription = stringResource(R.string.photo_of, name),
                seed = seed,
                corner = Dimens.innerCorner,
                modifier = Modifier.size(72.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.destination_meta,
                        province,
                        ecosystem.displayName(),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap)) {
                    TonalTag(text = distanceFromYouLabel(distanceMeters), tone = Tone.Neutral)
                    TonalTag(text = vehicle.displayName(), tone = Tone.Secondary)
                }
            }
            Icon(
                imageVector = PanamaIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AuthorHitRow(
    author: AuthorHit,
    isFollowed: Boolean,
    onClick: () -> Unit,
    onToggleFollow: () -> Unit,
    onExclude: (() -> Unit)?,
) {
    ThemeAwareCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.itemGap),
            horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(48.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = author.initials,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = author.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = author.role,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isFollowed) {
                OutlinedButton(
                    onClick = onToggleFollow,
                    modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.social_following_action),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onToggleFollow,
                    modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.social_follow_action),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            if (onExclude != null) {
                IconButton(
                    onClick = onExclude,
                    modifier = Modifier.size(Dimens.minimumTouchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = stringResource(R.string.social_exclude_author_cd, author.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta de publicación en Lupa (descubrimiento y resultados de búsqueda):
 * reutiliza [RouteTraceCard] y abre el detalle mediante `post/{postId}`.
 */
@Composable
private fun SearchPostTraceCard(
    item: SearchPostCardUi,
    onOpenPost: () -> Unit,
    onToggleFollow: () -> Unit,
) {
    val post = item.post
    ThemeAwareCard(
        onClick = onOpenPost,
        modifier = Modifier.fillMaxWidth(),
        baseColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(Dimens.cardCorner),
    ) {
        Column(
            modifier = Modifier.padding(Dimens.itemGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.tightGap),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = post.authorInitials,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${post.destination.name} · ${distanceFromYouLabel(item.distanceMeters)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!item.isAuthorFollowed) {
                    FilledTonalButton(
                        onClick = onToggleFollow,
                        modifier = Modifier.defaultMinSize(minHeight = Dimens.minimumTouchTarget),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.social_follow_action),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            if (post.imageUrl.isNotBlank()) {
                TonalImage(
                    imageUrl = post.imageUrl,
                    contentDescription = stringResource(R.string.photo_of, post.destination.name),
                    seed = post.destination.id,
                    corner = Dimens.innerCorner,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                )
            }
            Text(
                text = post.caption,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            RouteTraceCard(
                destinationName = post.destination.name,
                path = item.trackPath,
                walkDistanceMeters = post.walkDistanceMeters,
                elevationGainMeters = post.destination.elevationGainMeters,
                onClick = onOpenPost,
            )
        }
    }
}
