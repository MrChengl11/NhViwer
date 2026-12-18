package com.mangaviewer.app.ui.screens

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.model.CommentUi
import com.mangaviewer.app.data.repo.CommentRepository
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.commentsTitle
import com.mangaviewer.app.i18n.writeComment
import com.mangaviewer.app.ui.components.expressive.tabularNumbers
import kotlinx.coroutines.launch

/**
 * 评论区直接展开到详情页的 LazyColumn 中，避免嵌套无限高度的 Column。
 */
fun LazyListScope.commentSectionItems(
    container: AppContainer,
    galleryId: Long,
    comments: List<CommentUi>,
    draft: String,
    onDraftChange: (String) -> Unit,
    onPosted: () -> Unit,
    snackbar: SnackbarHostState,
) {
    item(key = "comments-header-$galleryId") {
        val s = LocalStrings.current
        Text(
            text = s.commentsTitle(comments.size),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .padding(top = 22.dp, bottom = 8.dp)
                .semantics { heading() },
        )
    }
    item(key = "comments-composer-$galleryId") {
        CommentComposer(
            container = container,
            galleryId = galleryId,
            draft = draft,
            onDraftChange = onDraftChange,
            onPosted = onPosted,
            snackbar = snackbar,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
    }
    if (comments.isEmpty()) {
        item(key = "comments-empty-$galleryId") {
            CommentEmptyCard(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }
    } else {
        items(comments, key = { "comment-${it.id}" }) { comment ->
            CommentCard(
                comment = comment,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun CommentComposer(
    container: AppContainer,
    galleryId: Long,
    draft: String,
    onDraftChange: (String) -> Unit,
    onPosted: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    var posting by remember { mutableStateOf(false) }
    var captcha by rememberSaveable(galleryId, "captcha") { mutableStateOf("") }
    var showCaptcha by rememberSaveable(galleryId, "show_captcha") { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current

    LaunchedEffect(galleryId) {
        val saved = container.comments.draft(galleryId)
        if (!saved.isNullOrBlank() && draft.isBlank()) onDraftChange(saved)
    }
    LaunchedEffect(draft) {
        container.comments.saveDraft(galleryId, draft)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(14.dp)) {
            OutlinedTextField(
                value = draft,
                onValueChange = {
                    if (!posting && it.length <= CommentRepository.MAX_LENGTH) onDraftChange(it)
                },
                label = {
                    Text(s.writeComment(CommentRepository.MIN_LENGTH, CommentRepository.MAX_LENGTH))
                },
                minLines = 3,
                maxLines = 6,
                enabled = !posting,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = showCaptcha,
                    onClick = { showCaptcha = !showCaptcha },
                    label = {
                        Text(if (showCaptcha) s.comments.hideCaptcha else s.comments.showCaptcha)
                    },
                )
                Text(
                    text = "${draft.length}/${CommentRepository.MAX_LENGTH}",
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            AnimatedVisibility(
                visible = showCaptcha,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(Modifier.padding(top = 6.dp)) {
                    OutlinedTextField(
                        value = captcha,
                        onValueChange = { captcha = it },
                        label = { Text(s.comments.tokenLabel) },
                        singleLine = true,
                        enabled = !posting,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = s.comments.tokenNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                    )
                }
            }
            Button(
                onClick = {
                    scope.launch {
                        posting = true
                        runCatching {
                            container.comments.post(galleryId, draft, captcha.ifBlank { null })
                        }.onSuccess {
                            onDraftChange("")
                            snackbar.showSnackbar(s.comments.posted)
                            onPosted()
                        }.onFailure {
                            snackbar.showSnackbar(it.message ?: s.comments.postFailed)
                        }
                        posting = false
                    }
                },
                enabled = !posting && draft.trim().length >= CommentRepository.MIN_LENGTH,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(52.dp),
            ) {
                if (posting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        text = s.comments.solvingPow,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                } else {
                    Text(s.comments.post)
                }
            }
        }
    }
}

@Composable
private fun CommentEmptyCard(modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = s.comments.empty,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CommentCard(
    comment: CommentUi,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val bucket = ((comment.author.hashCode().toLong() and 0x7fffffffL) % 3).toInt()
    val avatarContainer = when (bucket) {
        0 -> scheme.primaryContainer
        1 -> scheme.secondaryContainer
        else -> scheme.tertiaryContainer
    }
    val avatarContent = when (bucket) {
        0 -> scheme.onPrimaryContainer
        1 -> scheme.onSecondaryContainer
        else -> scheme.onTertiaryContainer
    }
    val initial = comment.author.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(avatarContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.labelLarge,
                    color = avatarContent,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = comment.author,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    comment.postedAt?.let { timestamp ->
                        Text(
                            text = DateUtils.getRelativeTimeSpanString(
                                timestamp,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS,
                            ).toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = comment.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 5.dp),
                )
            }
        }
    }
}
