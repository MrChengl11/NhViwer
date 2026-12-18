package com.mangaviewer.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mangaviewer.app.data.model.GalleryUi
import com.mangaviewer.app.data.remote.ImageProxyInterceptor
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.statsPages
import com.mangaviewer.app.ui.mangaSharedBounds
import com.mangaviewer.app.ui.theme.MangaColors
import com.mangaviewer.app.ui.theme.MangaMotion
import com.mangaviewer.app.ui.theme.MangaShapes
import com.mangaviewer.app.ui.theme.tnum

/** 缩略图：走图片候选列表（t1..t4 优先），反代由 Coil 拦截器完成。 */
@Composable
fun GalleryThumb(
    path: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    // 空路径显示占位；扫描导入的条目在补全前用第一页的本地文件 / content URI 当封面；
    // 其余才是 nhentai 图床路径（需要多主机候选与反代改写）。
    val model: Any? = when {
        path.isBlank() -> null
        path.startsWith("content://") || path.startsWith("file://") -> path
        path.startsWith("/") -> java.io.File(path)
        else -> ImageProxyInterceptor.candidates(path, thumb = true).firstOrNull()
    }
    val placeholder = MangaColors.extended.imagePlaceholder
    Box(
        modifier = modifier.background(placeholder),
        contentAlignment = Alignment.Center,
    ) {
        if (model == null) {
            Icon(
                imageVector = Icons.Filled.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(28.dp),
            )
        } else {
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryCard(
    item: GalleryUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    favorite: Boolean = false,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    sharedElementKey: String? = "cover-${item.id}",
) {
    val s = LocalStrings.current
    val colorScheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = MangaMotion.fastSpatial,
        label = "galleryCardPress",
    )
    val badgeColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
        animationSpec = MangaMotion.fastEffectsSpec<Color>(),
        label = "galleryCardBadge",
    )
    val badgeTint by animateColorAsState(
        targetValue = if (selected) colorScheme.onPrimary else colorScheme.tertiary,
        animationSpec = MangaMotion.fastEffectsSpec<Color>(),
        label = "galleryCardBadgeTint",
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(MangaShapes.cardOuter)
            .background(colorScheme.surfaceContainerLow)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(bounded = true, color = colorScheme.primary),
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(4.dp),
    ) {
        Box(
            modifier = if (sharedElementKey != null) {
                Modifier.mangaSharedBounds(key = sharedElementKey)
            } else {
                Modifier
            },
        ) {
            GalleryThumb(
                path = item.thumbPath,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .clip(MangaShapes.cardCover),
                contentDescription = item.title,
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(MangaShapes.cardCover)
                        .background(colorScheme.scrim.copy(alpha = 0.35f)),
                )
            }
            if (selected || favorite) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(32.dp),
                    shape = CircleShape,
                    color = badgeColor,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (selected) Icons.Filled.Check else Icons.Filled.Favorite,
                            contentDescription = if (selected) s.common.selected else s.detail.favorite,
                            tint = badgeTint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
        )
        Text(
            text = s.statsPages(item.numPages, item.numFavorites),
            style = MaterialTheme.typography.labelSmall.tnum(),
            color = colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp, bottom = 6.dp),
        )
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 3.dp,
            trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        )
    }
}

@Composable
fun ErrorBox(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.errorContainer) {
            Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp).widthIn(max = 320.dp),
        )
        Row(modifier = Modifier.padding(top = 16.dp)) {
            Button(
                onClick = onRetry,
                shape = CircleShape,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            ) { Text(s.common.retry) }
        }
    }
}

@Composable
fun EmptyBox(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Inbox,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp).widthIn(max = 320.dp),
        )
    }
}
