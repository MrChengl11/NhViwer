package com.mangaviewer.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.model.GalleryUi
import com.mangaviewer.app.i18n.AppLocale
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.ui.GalleryPreviewCache
import com.mangaviewer.app.ui.components.EmptyBox
import com.mangaviewer.app.ui.components.ErrorBox
import com.mangaviewer.app.ui.components.GalleryCard
import com.mangaviewer.app.ui.components.LoadingBox
import com.mangaviewer.app.ui.components.browse.BrowseLoadMoreFooter
import com.mangaviewer.app.ui.components.browse.BrowseSkeletonGrid
import com.mangaviewer.app.ui.components.browse.BrowseStateCard
import com.mangaviewer.app.ui.components.browse.BrowseTopBar
import com.mangaviewer.app.ui.components.browse.GalleryResultsGrid
import com.mangaviewer.app.ui.components.browse.LoadMoreState
import com.mangaviewer.app.ui.components.browse.SegmentedCapsuleSwitch
import com.mangaviewer.app.ui.components.browse.SegmentedOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val SORTS = listOf("date", "popular")

/**
 * Tag 详情列表状态放在 ViewModel 里，从详情页返回时列表不会丢；
 * 分页改为滑到末尾自动续页，不再有「加载更多」按钮。
 */
internal class TagViewModel(
    private val container: AppContainer,
    private val tagId: Long,
) : ViewModel() {

    var sort by mutableStateOf("date")
        private set
    var items by mutableStateOf<List<GalleryUi>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var endReached by mutableStateOf(false)
        private set
    var loadMoreError by mutableStateOf<String?>(null)
        private set

    private var page = 0
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun ensureLoaded() {
        if (items.isEmpty() && !loading && error == null) load(reset = true)
    }

    fun changeSort(value: String) {
        if (sort == value) return
        sort = value
        reload()
    }

    fun retry() = reload()

    fun loadMore() {
        if (loading || endReached) return
        if (loadMoreError != null) return
        load(reset = false)
    }

    fun retryLoadMore() {
        loadMoreError = null
        load(reset = false)
    }

    private fun reload() {
        job?.cancel()
        loading = false
        page = 0
        endReached = false
        error = null
        loadMoreError = null
        items = emptyList()
        load(reset = true)
    }

    fun load(reset: Boolean) {
        if (loading) return
        if (!reset && (endReached || loadMoreError != null)) return
        val targetPage = if (reset) 1 else page + 1
        loading = true
        if (reset) error = null
        loadMoreError = null
        job = scope.launch {
            runCatching { container.galleries.tagged(tagId, targetPage, sort) }
                .onSuccess { list ->
                    val before = items.size
                    // 按 id 去重：两次请求之间榜单排序会变化，直接拼接会出现重复 key，
                    // LazyGrid 抛 "Key was already used" 直接崩溃。
                    val merged = if (reset) list else items + list
                    items = merged.distinctBy { it.id }
                    page = targetPage
                    endReached = list.isEmpty() || list.size < PAGE_SIZE
                    // 整页都是已有条目时去重后没有增长，继续取下一页。
                    if (!reset && items.size == before) load(false)
                }
                .onFailure {
                    val msg = it.message ?: AppLocale.strings().common.loadFailed
                    if (reset || items.isEmpty()) error = msg else loadMoreError = msg
                }
            loading = false
        }
    }

    override fun onCleared() {
        scope.cancel()
        super.onCleared()
    }

    companion object {
        /** 与 GalleryRepository 的默认 perPage 保持一致。 */
        const val PAGE_SIZE = 25
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagScreen(
    container: AppContainer,
    tagType: String,
    tagId: Long,
    tagName: String,
    navController: NavController,
) {
    val vm: TagViewModel = viewModel(key = "tag_$tagId") { TagViewModel(container, tagId) }
    val s = LocalStrings.current
    val gridState = rememberLazyGridState()
    val favorites by container.favorites.observeIds().collectAsState(initial = emptySet())
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val sortOptions = listOf(
        SegmentedOption("date", s.tag.latest),
        SegmentedOption("popular", s.tag.popular),
    )

    LaunchedEffect(Unit) { vm.ensureLoaded() }

    LaunchedEffect(gridState) {
        snapshotFlow {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            vm.items.isNotEmpty() &&
                !vm.loading &&
                !vm.endReached &&
                vm.loadMoreError == null &&
                lastVisible >= vm.items.size - 4
        }.distinctUntilChanged().collect { nearEnd -> if (nearEnd) vm.loadMore() }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            BrowseTopBar(
                title = if (tagName.isBlank()) "#$tagId" else tagName,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.common.back)
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SegmentedCapsuleSwitch(
                options = sortOptions,
                selected = vm.sort,
                onSelected = { vm.changeSort(it) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            when {
                vm.items.isEmpty() && (vm.loading || (!vm.endReached && vm.error == null)) -> BrowseSkeletonGrid(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 24.dp + navBottom,
                    ),
                )
                vm.items.isEmpty() && vm.error != null -> BrowseStateCard(
                    message = vm.error!!,
                    icon = Icons.Filled.ErrorOutline,
                    actionLabel = s.common.retry,
                    onAction = { vm.retry() },
                )
                vm.items.isEmpty() -> BrowseStateCard(
                    message = s.common.noResults,
                    icon = Icons.Filled.Sell,
                )
                else -> GalleryResultsGrid(
                    items = vm.items,
                    favoriteIds = favorites,
                    onItemClick = { item ->
                        GalleryPreviewCache.put(item)
                        navController.navigate("detail/${item.id}")
                    },
                    entranceKey = vm.sort,
                    gridState = gridState,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 24.dp + navBottom,
                    ),
                    footer = {
                        val state = when {
                            vm.loading -> LoadMoreState.LOADING
                            vm.loadMoreError != null -> LoadMoreState.ERROR
                            vm.endReached -> LoadMoreState.END
                            else -> LoadMoreState.IDLE
                        }
                        BrowseLoadMoreFooter(
                            state = state,
                            idleText = s.common.swipeUpLoadMore,
                            endText = s.common.endOfList,
                            retryText = s.common.loadFailedTapRetry,
                            onRetry = { vm.retryLoadMore() },
                        )
                    },
                )
            }
        }
    }
}
