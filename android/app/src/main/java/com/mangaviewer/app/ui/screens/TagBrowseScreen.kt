package com.mangaviewer.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.model.TagUi
import com.mangaviewer.app.data.repo.TagIndexRepository.Companion.LETTERS
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.loadedOf
import com.mangaviewer.app.i18n.startsWith
import com.mangaviewer.app.ui.components.browse.BrowseSkeletonGrid
import com.mangaviewer.app.ui.components.browse.BrowseStateCard
import com.mangaviewer.app.ui.components.browse.BrowseTopBar
import com.mangaviewer.app.ui.components.browse.TagTile
import com.mangaviewer.app.ui.components.browse.rememberGridEntranceState
import com.mangaviewer.app.ui.components.browse.staggeredEntrance
import com.mangaviewer.app.ui.components.expressive.rememberReduceMotion
import kotlinx.coroutines.CancellationException

private const val TYPE_TAG = "tag"
private const val LETTERS_STORAGE_KEY = "tag_browse_letter"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagBrowseScreen(container: AppContainer, navController: NavController) {
    val s = LocalStrings.current
    var letter by rememberSaveable(LETTERS_STORAGE_KEY) { mutableStateOf("A") }
    // 返回分类页/切回 Tab 时先用仓库里的内存缓存同步初始化，避免首帧闪骨架屏再补数据。
    val cachedInitial = remember { container.tagIndex.cached(TYPE_TAG, letter) }
    var tagList by remember { mutableStateOf<List<TagUi>>(cachedInitial.orEmpty()) }
    var loading by remember { mutableStateOf(cachedInitial == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var total by rememberSaveable { mutableStateOf(0) }
    var reloadKey by remember { mutableStateOf(0) }
    // 仅在用户实际切换字母时滚动字母条并回到网格顶部；从 Tag 页返回时保留原滚动位置。
    var syncedLetter by rememberSaveable { mutableStateOf(letter) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val alphabetState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val reduceMotion = rememberReduceMotion()
    val entranceState = rememberGridEntranceState(letter)

    LaunchedEffect(letter, reloadKey) {
        val requestedLetter = letter
        val requestedReload = reloadKey
        val cached = container.tagIndex.cached(TYPE_TAG, requestedLetter)
        // 已有缓存时不再显示加载态，直接刷新（缓存命中是同步返回的）。
        loading = cached == null
        error = null
        tagList = cached.orEmpty()
        try {
            val totalCount = container.tagIndex.totalTags(TYPE_TAG)
            val list = container.tagIndex.tagsForLetter(TYPE_TAG, requestedLetter)
            if (requestedLetter == letter && requestedReload == reloadKey) {
                total = totalCount
                tagList = list
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            if (requestedLetter == letter && requestedReload == reloadKey) {
                error = failure.message ?: s.common.loadFailed
            }
        } finally {
            if (requestedLetter == letter && requestedReload == reloadKey) {
                loading = false
            }
        }
    }

    LaunchedEffect(letter) {
        if (letter == syncedLetter) return@LaunchedEffect
        syncedLetter = letter
        val index = LETTERS.indexOf(letter)
        if (index >= 0) {
            val target = (index - 1).coerceAtLeast(0)
            if (reduceMotion) alphabetState.scrollToItem(target) else alphabetState.animateScrollToItem(target)
        }
        gridState.scrollToItem(0)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            BrowseTopBar(
                title = s.tagBrowse.title,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            AlphabetRail(
                selected = letter,
                onSelect = { next ->
                    if (next != letter) {
                        letter = next
                        val cachedNext = container.tagIndex.cached(TYPE_TAG, next)
                        tagList = cachedNext.orEmpty()
                        loading = cachedNext == null
                        error = null
                        total = 0
                    }
                },
                listState = alphabetState,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (letter == "#") s.tagBrowse.digits else s.startsWith(letter),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                        Text(
                            text = if (loading && tagList.isEmpty()) {
                                s.common.loading
                            } else {
                                s.loadedOf(tagList.size, total)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                when {
                    tagList.isEmpty() && loading -> BrowseSkeletonGrid(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 96.dp + navBottom,
                        ),
                    )
                    tagList.isEmpty() && error != null -> BrowseStateCard(
                        message = error!!,
                        icon = Icons.Filled.ErrorOutline,
                        actionLabel = s.common.retry,
                        onAction = { reloadKey += 1 },
                    )
                    tagList.isEmpty() -> BrowseStateCard(
                        message = s.tagBrowse.empty,
                        icon = Icons.Filled.Sell,
                    )
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(150.dp),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 96.dp + navBottom,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        gridItemsIndexed(tagList, key = { _, tag -> tag.id }) { index, tag ->
                            val encoded = java.net.URLEncoder.encode(tag.name, "UTF-8")
                            TagTile(
                                tag = tag,
                                onClick = {
                                    navController.navigate("tag/${tag.type}/${tag.id}?name=$encoded")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .staggeredEntrance(
                                        state = entranceState,
                                        itemId = tag.id,
                                        index = index,
                                        reduceMotion = reduceMotion,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlphabetRail(
    selected: String,
    onSelect: (String) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(LETTERS, key = { it }) { item ->
                LetterPill(
                    letter = item,
                    label = item,
                    selected = item == selected,
                    onClick = { onSelect(item) },
                )
            }
        }
    }
}

@Composable
private fun LetterPill(
    letter: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val container by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        label = "letterContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "letterContent",
    )
    Box(
        modifier = Modifier
            .height(48.dp)
            .width(48.dp)
            .clip(CircleShape)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(4.dp),
            shape = CircleShape,
            color = container,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = content,
                )
            }
        }
    }
}
