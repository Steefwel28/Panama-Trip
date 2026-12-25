package com.panamatrip.app.features.search.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

/**
 * Pestaña Buscar: una consulta contra todo lo que la app conoce — destinos
 * (con distancia real), publicaciones de la comunidad y personas. El tap en
 * una persona la convierte en consulta para ver su contenido.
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

    SearchScreen(
        state = state,
        query = query,
        onQueryChange = viewModel::updateQuery,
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
    onOpenPost: (String) -> Unit = {},
    onRetry: () -> Unit = {},
) {
    val haptics = rememberPanamaHaptics()

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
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
                        IconButton(onClick = { onQueryChange("") }) {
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
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                        ),
                    )
                    .padding(
                        start = Dimens.cardPadding,
                        end = Dimens.cardPadding,
                        top = Dimens.tightGap,
                        bottom = Dimens.tightGap,
                    ),
            )
        }

        when (state) {
            SearchUiState.Idle -> EmptyState(
                title = stringResource(R.string.search_idle_title),
                body = stringResource(R.string.search_idle_body),
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            SearchUiState.Loading -> ScreenLoading()
            SearchUiState.Error -> ErrorState(
                title = stringResource(R.string.error_title),
                body = stringResource(R.string.error_body),
                retryLabel = stringResource(R.string.error_retry),
                onRetry = onRetry,
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            SearchUiState.NoMatches -> EmptyState(
                title = stringResource(R.string.search_no_matches_title),
                body = stringResource(R.string.search_no_matches_body),
                actionLabel = stringResource(R.string.search_clear_action),
                onAction = { onQueryChange("") },
                modifier = Modifier.padding(top = Dimens.sectionGap),
            )
            is SearchUiState.Results -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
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
                        AuthorHitRow(
                            name = author.name,
                            role = author.role,
                            initials = author.initials,
                            onClick = {
                                haptics.segment()
                                onAuthorClick(author.name)
                            },
                        )
                    }
                }
                if (results.posts.isNotEmpty()) {
                    item(key = "posts-header") {
                        SectionHeader(text = stringResource(R.string.search_section_posts))
                    }
                    items(
                        count = results.posts.size,
                        key = { "post-${results.posts[it].post.id}" },
                    ) { index ->
                        val post = results.posts[index].post
                        PostHitRow(
                            authorName = post.authorName,
                            caption = post.caption,
                            destinationName = post.destination.name,
                            imageUrl = post.imageUrl,
                            onClick = {
                                haptics.segment()
                                onOpenPost(post.id)
                            },
                        )
                    }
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
    name: String,
    role: String,
    initials: String,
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
                        text = initials,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = role,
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
private fun PostHitRow(
    authorName: String,
    caption: String,
    destinationName: String,
    imageUrl: String,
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
                contentDescription = stringResource(R.string.photo_of, destinationName),
                seed = destinationName,
                corner = Dimens.innerCorner,
                modifier = Modifier.size(56.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = authorName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.search_post_destination, destinationName),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
