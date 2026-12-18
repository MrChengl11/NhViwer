package com.mangaviewer.app.ui.screens.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.mangaviewer.app.data.remote.ImageProxyInterceptor
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.pageN
import com.mangaviewer.app.i18n.pageOfTotal
import com.mangaviewer.app.ui.components.expressive.tabularNumbers
import com.mangaviewer.app.ui.theme.MangaMotion
import kotlinx.coroutines.launch
import java.io.File

/**
 * 底部缩略图页码面板：真实页面缩略图网格 + 当前页高亮 + 迷你可拖拽进度条。
 * 点缩略图跳页并关闭；拖拽迷你进度条只滚动网格定位，不直接离开阅读。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageThumbnailSheet(
    total: Int,
    currentPage: Int,
    paths: List<String>,
    thumbPaths: List<String?>,
    isLocal: (String) -> Boolean,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = (currentPage - 2).coerceAtLeast(0),
    )
    var previewPage by remember { mutableIntStateOf(currentPage.coerceIn(0, (total - 1).coerceAtLeast(0))) }

    LaunchedEffect(Unit) {
        if (total > 0) {
            gridState.scrollToItem((previewPage - 2).coerceAtLeast(0))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = s.reader.jumpToPage,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = s.pageOfTotal(previewPage + 1, total),
                        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = s.common.cancel,
                    )
                }
            }
            ReaderScrubber(
                currentPage = previewPage,
                totalPages = total,
                reversed = false,
                labelForPage = { page ->
                    val p = page.coerceIn(0, (total - 1).coerceAtLeast(0))
                    "${p + 1} / $total"
                },
                onScrubStart = { },
                onScrubEnd = { target ->
                    val p = target.coerceIn(0, (total - 1).coerceAtLeast(0))
                    previewPage = p
                    scope.launch { gridState.animateScrollToItem(p) }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                fillColor = MaterialTheme.colorScheme.primary,
                thumbColor = MaterialTheme.colorScheme.primary,
                textColor = MaterialTheme.colorScheme.onSurface,
            )
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 84.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 460.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(
                    count = total,
                    key = { index -> index },
                ) { index ->
                    val path = paths.getOrNull(index).orEmpty()
                    val thumbPath = thumbPaths.getOrNull(index)
                    val selected = index == previewPage
                    PageThumbItem(
                        path = path,
                        thumbPath = thumbPath,
                        index = index,
                        selected = selected,
                        isLocal = isLocal,
                        onClick = {
                            previewPage = index
                            onPick(index)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PageThumbItem(
    path: String,
    thumbPath: String?,
    index: Int,
    selected: Boolean,
    isLocal: (String) -> Boolean,
    onClick: () -> Unit,
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(12.dp)
    val local = isLocal(path)
    val source = remember(path, thumbPath, local) {
        pageThumbnailSource(path, thumbPath, local)
    }
    val sourceLocal = isLocal(source.path)
    val model: Any? = remember(source, sourceLocal) {
        when {
            source.path.isBlank() -> null
            sourceLocal -> if (
                source.path.startsWith("content://") || source.path.startsWith("file://")
            ) {
                source.path
            } else {
                File(source.path)
            }
            else -> ImageProxyInterceptor.candidates(
                source.path,
                thumb = source.useThumbnailHosts,
            ).firstOrNull()
        }
    }
    val request = remember(model) {
        if (model == null) {
            null
        } else {
            ImageRequest.Builder(context).data(model).size(160, 224).build()
        }
    }
    var loaded by remember(request) { mutableStateOf(false) }
    val scale = animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = MangaMotion.fastSpatial,
        label = "thumbScale",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.70f)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = shape,
            )
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
    ) {
        if (!loaded) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = s.pageN(index + 1),
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                onError = { loaded = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
        // 页码徽章
        Surface(
            shape = if (selected) CircleShape else RoundedCornerShape(8.dp),
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                Color.Black.copy(alpha = 0.62f)
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(4.dp),
        ) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}
