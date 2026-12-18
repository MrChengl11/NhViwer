package com.mangaviewer.app.ui.components.browse

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed as lazyItemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mangaviewer.app.data.model.GalleryUi
import com.mangaviewer.app.data.model.TagGroup
import com.mangaviewer.app.data.model.TagUi
import com.mangaviewer.app.data.remote.ImageProxyInterceptor
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.ui.GalleryPreviewCache
import com.mangaviewer.app.ui.components.GalleryCard
import com.mangaviewer.app.ui.components.GalleryThumb
import com.mangaviewer.app.ui.components.expressive.pressScale
import com.mangaviewer.app.ui.components.expressive.rememberReduceMotion
import com.mangaviewer.app.ui.components.expressive.tabularNumbers
import com.mangaviewer.app.ui.theme.MangaShapes
import com.mangaviewer.app.ui.theme.headlineLargeExp
import com.mangaviewer.app.ui.theme.labelLargeExp

@Composable
fun HeroBackdrop(
    thumbPath: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val model: Any? = remember(thumbPath) {
        when {
            thumbPath.isBlank() -> null
            thumbPath.startsWith("content://") || thumbPath.startsWith("file://") -> thumbPath
            thumbPath.startsWith("/") -> java.io.File(thumbPath)
            else -> ImageProxyInterceptor.candidates(thumbPath, thumb = true).firstOrNull()
        }
    }
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                listOf(
                    scheme.primaryContainer.copy(alpha = 0.62f),
                    scheme.surfaceContainerHigh,
                    scheme.surface,
                ),
            ),
        ),
    ) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(32.dp),
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Black.copy(alpha = 0.54f),
                            0.48f to Color.Black.copy(alpha = 0.16f),
                            1f to scheme.surface,
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(scheme.primary.copy(alpha = 0.05f)),
        )
    }
}

@Composable
fun HeroPoster(
    thumbPath: String,
    title: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MangaShapes.cardOuter,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
    ) {
        Box(Modifier.fillMaxSize().padding(4.dp)) {
            GalleryThumb(
                path = thumbPath,
                contentDescription = title,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MangaShapes.cardCover),
            )
        }
    }
}

@Composable
fun ConnectedDetailActions(
    onRead: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val fontScale = LocalDensity.current.fontScale
    if (fontScale >= 1.5f) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onRead,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 18.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(
                    text = s.detail.startReading,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(start = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledTonalButton(
                onClick = onDownload,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 18.dp),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(
                    text = s.detail.download,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth().height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onRead,
                modifier = Modifier.weight(1.6f).height(56.dp),
                shape = RoundedCornerShape(
                    topStart = 28.dp,
                    bottomStart = 28.dp,
                    topEnd = 16.dp,
                    bottomEnd = 16.dp,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(
                    text = s.detail.startReading,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(start = 6.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledTonalButton(
                onClick = onDownload,
                modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    bottomStart = 16.dp,
                    topEnd = 28.dp,
                    bottomEnd = 28.dp,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(19.dp))
                Text(
                    text = s.detail.download,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 6.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun TagGroupBlock(
    group: TagGroup,
    onTagClick: (TagUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = tagToneFor(group.type)
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MangaShapes.cardOuter,
        color = scheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(tone.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = tagIconFor(group.type),
                        contentDescription = null,
                        tint = tone.accent,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Text(
                    text = group.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
            }
            LazyRow(
                modifier = Modifier.padding(top = 6.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(group.tags, key = { it.id }) { tag ->
                    DetailTagCapsule(
                        tag = tag,
                        tone = tone,
                        onClick = { onTagClick(tag) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailTagCapsule(
    tag: TagUi,
    tone: TagTone,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .pressScale(interaction, 0.97f)
            .padding(vertical = 6.dp),
    ) {
        Surface(
            modifier = Modifier.height(36.dp),
            shape = CircleShape,
            color = tone.container,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = tag.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = tone.content,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 220.dp),
                )
                tag.count?.let { count ->
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = tone.content.copy(alpha = 0.76f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun RelatedCarousel(
    items: List<GalleryUi>,
    favoriteIds: Set<Long>,
    onItemClick: (GalleryUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val reduceMotion = rememberReduceMotion()
    val listState = rememberLazyListState()
    val entranceState = rememberGridEntranceState(items.firstOrNull()?.id)
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = s.detail.related,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = items.size.toString(),
                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        LazyRow(
            modifier = Modifier.padding(top = 10.dp).fillMaxWidth(),
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(listState),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            lazyItemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                Box(Modifier.width(156.dp)) {
                    GalleryCard(
                        item = item,
                        onClick = {
                            GalleryPreviewCache.put(item)
                            onItemClick(item)
                        },
                        favorite = item.id in favoriteIds,
                        sharedElementKey = null,
                        modifier = Modifier.fillMaxWidth().staggeredEntrance(
                            state = entranceState,
                            itemId = item.id,
                            index = index,
                            reduceMotion = reduceMotion,
                        ),
                    )
                }
            }
        }
    }
}
