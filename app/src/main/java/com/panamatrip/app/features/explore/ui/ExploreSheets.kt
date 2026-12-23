package com.panamatrip.app.features.explore.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.panamatrip.app.R
import com.panamatrip.app.core.designsystem.component.TonalTag
import com.panamatrip.app.core.designsystem.component.TerrainStatusChip
import com.panamatrip.app.core.designsystem.component.Tone
import com.panamatrip.app.core.designsystem.icons.PanamaIcons
import com.panamatrip.app.core.designsystem.labels.displayName
import com.panamatrip.app.core.designsystem.labels.likesLabel
import com.panamatrip.app.core.designsystem.labels.semanticTone
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.domain.model.PostComment
import com.panamatrip.app.domain.model.TerrainStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(
    sheet: CommentSheetUi,
    guestMode: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, TerrainStatus?) -> Unit,
    onToggleCommentLike: (PostComment) -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by rememberSaveable(sheet.postId) { mutableStateOf("") }
    var terrainName by rememberSaveable(sheet.postId) { mutableStateOf<String?>(null) }
    val terrain = terrainName?.let { runCatching { TerrainStatus.valueOf(it) }.getOrNull() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = Dimens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.itemGap),
        ) {
            Text(
                text = stringResource(R.string.comments_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = sheet.destinationName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Los comentarios existentes siempre arriba, claros y legibles.
            CommentList(
                comments = sheet.comments,
                onToggleLike = onToggleCommentLike.takeIf { !guestMode },
                likesEnabled = !guestMode,
            )

            if (guestMode) {
                // Invitado = solo lectura: un aviso sereno, sin composer.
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
                            onSubmit(sheet.postId, draft, terrain)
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
            Spacer(modifier = Modifier.size(Dimens.tightGap))
        }
    }
}

@Composable
fun CommentList(
    comments: List<PostComment>,
    modifier: Modifier = Modifier,
    onToggleLike: ((PostComment) -> Unit)? = null,
    likesEnabled: Boolean = true,
) {
    if (comments.isEmpty()) {
        Text(
            text = stringResource(R.string.comments_sheet_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = Dimens.itemGap),
        )
        return
    }
    LazyColumn(
        modifier = modifier.heightIn(max = COMMENTS_MAX_HEIGHT),
        verticalArrangement = Arrangement.spacedBy(Dimens.tightGap),
    ) {
        items(items = comments, key = { it.id }) { comment ->
            Row(verticalAlignment = Alignment.Top) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = comment.authorName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        comment.terrainStatus?.let { status ->
                            Spacer(modifier = Modifier.width(Dimens.tightGap))
                            TonalTag(text = status.displayName(), tone = status.semanticTone())
                        }
                    }
                    if (comment.body.isNotBlank()) {
                        Text(
                            text = comment.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (onToggleLike != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = if (comment.likedByMe) {
                                PanamaIcons.Heart
                            } else {
                                PanamaIcons.HeartOutline
                            },
                            contentDescription = stringResource(R.string.comment_like),
                            tint = if (comment.likedByMe) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(),
                                    enabled = likesEnabled,
                                ) {
                                    onToggleLike(comment)
                                }
                                .padding(6.dp)
                                .size(20.dp),
                        )
                        if (comment.likeCount > 0) {
                            Text(
                                text = likesLabel(comment.likeCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (comment.likedByMe) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private val COMMENTS_MAX_HEIGHT = 280.dp
