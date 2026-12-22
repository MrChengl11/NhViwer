package com.mangaviewer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.model.GalleryUi
import com.mangaviewer.app.data.repo.TagIndexRepository
import com.mangaviewer.app.i18n.AppLocale
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.ui.GalleryPreviewCache
import com.mangaviewer.app.i18n.noResultFor
import com.mangaviewer.app.ui.components.EmptyBox
import com.mangaviewer.app.ui.components.ErrorBox
import com.mangaviewer.app.ui.components.GalleryCard
import com.mangaviewer.app.ui.components.LoadingBox
import com.mangaviewer.app.ui.components.browse.BrowseIconButton
import com.mangaviewer.app.ui.components.browse.BrowseLoadMoreFooter
import com.mangaviewer.app.ui.components.browse.BrowseSkeletonGrid
import com.mangaviewer.app.ui.components.browse.BrowseStateCard
import com.mangaviewer.app.ui.components.browse.BrowseTopBar
import com.mangaviewer.app.ui.components.browse.GalleryResultsGrid
import com.mangaviewer.app.ui.components.browse.LoadMoreState
import com.mangaviewer.app.ui.components.browse.SearchPill
import com.mangaviewer.app.ui.components.browse.SearchQuickFilters
import com.mangaviewer.app.ui.components.browse.SegmentedCapsuleSwitch
import com.mangaviewer.app.ui.components.browse.SegmentedOption
import com.mangaviewer.app.ui.components.browse.SearchAutocompletePanel
import com.mangaviewer.app.ui.components.browse.appendQuickFilterPrefix
import com.mangaviewer.app.ui.components.browse.quickFilterLabel
import com.mangaviewer.app.ui.components.expressive.rememberReduceMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

internal enum class Feed {
    LATEST,
    POPULAR,
}

/**
 * 首页数据状态。放在 ViewModel 里，这样从详情页/阅读器返回时列表内容还在，
 * 滚动位置由 rememberSaveable 的 LazyGridState 恢复，不会回到顶部。
 */
internal class HomeViewModel(private val container: AppContainer) : ViewModel() {

    var feed by mutableStateOf(Feed.LATEST)
        private set
    var items by mutableStateOf<List<GalleryUi>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var endReached by mutableStateOf(false)
        private set
    /** 加载更多失败时的提示；上一次成功的列表保持不变。 */
    var loadMoreError by mutableStateOf<String?>(null)
        private set
    /**
     * 搜索页模式：true 时列表区展示「搜索提示 / 搜索结果」，而不是首页发现流。
     * 与 [activeQuery] 分开，是为了支持「清空搜索框但留在搜索页」这种中间态。
     */
    var searchMode by mutableStateOf(false)
        private set
    /** null = 还没提交过关键词；非 null = 正在展示该关键词的搜索结果 */
    var activeQuery by mutableStateOf<String?>(null)
        private set
    var searching by mutableStateOf(false)
        private set
    var searchError by mutableStateOf<String?>(null)
        private set

    private var page = 0
    private var searchGeneration = 0
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val inSearch: Boolean get() = searchMode

    fun ensureLoaded() {
        if (items.isEmpty() && !loading && error == null && !searchMode) load(reset = true)
    }

    fun switchFeed(target: Feed) {
        if (feed == target) return
        searchGeneration++
        feed = target
        searchError = null
        activeQuery = null
        searchMode = false
        reload()
    }

    fun retry() {
        val q = activeQuery
        if (q != null) {
            searchError = null
            search(q)
        } else if (!searchMode) {
            reload()
        }
    }

    /** 滑到列表末尾附近时自动续页（原「加载更多」按钮已移除）。搜索页不分页。 */
    fun loadMore() {
        if (inSearch || endReached || loading) return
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
        loadMoreError = null
        page = 0
        endReached = false
        error = null
        items = emptyList()
        load(reset = true)
    }

    fun load(reset: Boolean) {
        if (loading) return
        if (!reset && (endReached || inSearch)) return
        val targetPage = if (reset) 1 else page + 1
        loading = true
        if (reset) error = null
        loadMoreError = null
        job = scope.launch {
            runCatching {
                when {
                    activeQuery != null -> container.galleries.search(activeQuery!!, 1, "date")
                    feed == Feed.LATEST -> container.galleries.latest(targetPage)
                    else -> container.galleries.popular(targetPage)
                }
            }.onSuccess { list ->
                val before = items.size
                // 按 id 去重：popular 榜两次请求之间排序会变，直接拼接会出现重复 key，
                // LazyGrid 抛 "Key was already used" 导致崩溃。
                val merged = if (reset) list else items + list
                items = merged.distinctBy { it.id }
                page = targetPage
                if (activeQuery != null) {
                    endReached = true
                } else if (list.isEmpty() || list.size < PAGE_SIZE) {
                    endReached = true
                } else {
                    endReached = false
                    // 极端情况：整页都是上一页已有的条目，去重后没有增长，继续取下一页。
                    if (!reset && items.size == before) load(false)
                }
            }.onFailure {
                if (it is CancellationException) throw it
                val msg = it.message ?: AppLocale.strings().common.loadFailed
                if (reset || items.isEmpty()) error = msg else loadMoreError = msg
            }
            loading = false
        }
    }

    /** 提交搜索：进入搜索页并展示该关键词的结果。 */
    fun search(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.isEmpty()) return
        job?.cancel()
        val generation = ++searchGeneration
        searchMode = true
        searching = true
        searchError = null
        activeQuery = q
        items = emptyList()
        page = 0
        endReached = false
        job = scope.launch {
            runCatching { container.galleries.search(q, 1, "date") }
                .onSuccess { list ->
                    if (generation == searchGeneration) {
                        items = list.distinctBy { it.id }
                        page = 1
                        endReached = true
                    }
                }
                .onFailure {
                    if (it is CancellationException) throw it
                    if (generation == searchGeneration) {
                        searchError = it.message ?: AppLocale.strings().home.searchFailed
                    }
                }
            if (generation == searchGeneration) searching = false
        }
    }

    /**
     * 清空搜索框：取消在途请求、清空结果，但**留在搜索页**等用户重新输入。
     * 注意不要退回首页发现流（那是 [exitSearch] 的语义）。
     */
    fun clearSearch() {
        job?.cancel()
        searchGeneration++
        searchMode = true
        activeQuery = null
        searchError = null
        searching = false
        loading = false
        loadMoreError = null
        items = emptyList()
        page = 0
        endReached = false
    }

    /** 已在首页时再次点击底栏首页：退出搜索、切回最新并刷新第一页。 */
    fun refreshLatest() {
        job?.cancel()
        searchGeneration++
        feed = Feed.LATEST
        searchMode = false
        activeQuery = null
        searchError = null
        searching = false
        reload()
    }

    /** 退出搜索：回到首页发现流（「取消」按钮 / 系统返回键）。 */
    fun exitSearch() {
        job?.cancel()
        searchGeneration++
        searchError = null
        searching = false
        activeQuery = null
        searchMode = false
        reload()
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

/**
 * 首页 = 发现流 + 内嵌搜索。
 * 搜索入口放在顶部标题栏（放大镜），展开后是一行输入框；提交后就地切换成搜索结果，
 * 输入框保持可见（内容就是当前关键词），点 × 只清空输入框并留在搜索页，
 * 点「取消」或按系统返回键才回到首页发现流。
 * 上滑直接滚动列表（原来的下拉唤起搜索手势会把上滑吃掉，已移除），滑到末尾自动加载下一页。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    navController: NavController,
    refreshEvents: SharedFlow<Unit>,
) {
    val vm: HomeViewModel = viewModel { HomeViewModel(container) }
    val s = LocalStrings.current
    val favorites by container.favorites.observeIds().collectAsState(initial = emptySet())
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val reduceMotion = rememberReduceMotion()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var wantFocus by remember { mutableStateOf(false) }

    val fieldVisible = searchOpen || vm.searchMode
    val inSearch = vm.searchMode

    LaunchedEffect(Unit) { vm.ensureLoaded() }
    LaunchedEffect(refreshEvents) {
        refreshEvents.collect {
            query = ""
            searchOpen = false
            wantFocus = false
            focusManager.clearFocus()
            gridState.requestScrollToItem(0)
            vm.refreshLatest()
        }
    }
    LaunchedEffect(wantFocus) {
        if (wantFocus) {
            delay(if (reduceMotion) 0 else 140)
            runCatching { focusRequester.requestFocus() }
            wantFocus = false
        }
    }

    LaunchedEffect(gridState) {
        snapshotFlow {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            !vm.searchMode &&
                vm.items.isNotEmpty() &&
                !vm.loading &&
                !vm.endReached &&
                vm.loadMoreError == null &&
                lastVisible >= vm.items.size - 4
        }.distinctUntilChanged().collect { nearEnd -> if (nearEnd) vm.loadMore() }
    }

    fun submitSearch() {
        val q = query.trim()
        if (q.isEmpty()) return
        searchOpen = true
        focusManager.clearFocus()
        vm.search(q)
    }

    fun clearSearchBox() {
        query = ""
        vm.clearSearch()
        wantFocus = true
    }

    fun closeSearch() {
        query = ""
        searchOpen = false
        focusManager.clearFocus()
        if (vm.searchMode) vm.exitSearch()
    }

    fun insertPrefix(prefix: String) {
        query = appendQuickFilterPrefix(query, prefix)
        wantFocus = true
    }

    val feedOptions = listOf(
        SegmentedOption(Feed.LATEST, s.home.latest),
        SegmentedOption(Feed.POPULAR, s.home.mostFavorites),
    )
    val gridPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 12.dp,
        bottom = 96.dp + navBottom,
    )

    BackHandler(enabled = fieldVisible) { closeSearch() }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                BrowseTopBar(
                        title = s.home.discover,
                        scrollBehavior = scrollBehavior,
                        actions = {
                            Row(
                                modifier = Modifier.padding(end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BrowseIconButton(
                                    icon = Icons.Filled.Search,
                                    contentDescription = s.home.search,
                                    onClick = {
                                        searchOpen = true
                                        wantFocus = true
                                    },
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                BrowseIconButton(
                                    icon = Icons.Filled.History,
                                    contentDescription = s.home.history,
                                    onClick = { navController.navigate("history") },
                                )
                                BrowseIconButton(
                                    icon = Icons.Filled.Casino,
                                    contentDescription = s.home.random,
                                    onClick = {
                                        scope.launch {
                                            runCatching { container.galleries.random() }
                                                .onSuccess { item ->
                                                    GalleryPreviewCache.put(item)
                                                    navController.navigate("detail/${item.id}")
                                                }
                                        }
                                    },
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        },
                    )
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (!inSearch && !fieldVisible) {
                    SegmentedCapsuleSwitch(
                        options = feedOptions,
                        selected = vm.feed,
                        onSelected = { vm.switchFeed(it) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                when {
                    vm.searching -> BrowseSkeletonGrid(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = if (fieldVisible) 24.dp else 96.dp + navBottom,
                        ),
                    )
                    vm.searchError != null -> BrowseStateCard(
                        message = vm.searchError!!,
                        icon = Icons.Filled.ErrorOutline,
                        actionLabel = s.common.retry,
                        onAction = { vm.retry() },
                    )
                    inSearch && vm.activeQuery == null -> BrowseStateCard(
                        message = s.home.enterKeyword,
                        icon = Icons.Filled.Search,
                    )
                    vm.items.isEmpty() &&
                        (vm.loading || (!vm.endReached && vm.error == null)) -> BrowseSkeletonGrid(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 96.dp + navBottom,
                        ),
                    )
                    vm.items.isEmpty() && vm.error != null -> BrowseStateCard(
                        message = vm.error!!,
                        icon = Icons.Filled.ErrorOutline,
                        actionLabel = s.common.retry,
                        onAction = { vm.retry() },
                    )
                    vm.items.isEmpty() && inSearch -> BrowseStateCard(
                        message = s.noResultFor(vm.activeQuery.orEmpty()),
                        icon = Icons.Filled.Search,
                    )
                    vm.items.isEmpty() -> BrowseStateCard(
                        message = s.home.noContent,
                        icon = Icons.Filled.Search,
                    )
                    else -> GalleryResultsGrid(
                        items = vm.items,
                        favoriteIds = favorites,
                        onItemClick = { item ->
                            GalleryPreviewCache.put(item)
                            navController.navigate("detail/${item.id}")
                        },
                        entranceKey = vm.feed,
                        gridState = gridState,
                        contentPadding = gridPadding,
                        footer = if (!inSearch) {
                            {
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
                            }
                        } else {
                            null
                        },
                    )
                }
                }
            }
        }

        AnimatedVisibility(
            visible = fieldVisible,
            enter = fadeIn(tween(if (reduceMotion) 1 else 180)) +
                slideInVertically(tween(if (reduceMotion) 1 else 240)) { -it / 14 },
            exit = fadeOut(tween(if (reduceMotion) 1 else 150)) +
                slideOutVertically(tween(if (reduceMotion) 1 else 180)) { -it / 20 },
        ) {
            HomeSearchOverlay(
                query = query,
                onQueryChange = { query = it },
                focusRequester = focusRequester,
                vm = vm,
                favorites = favorites,
                navController = navController,
                onClear = { clearSearchBox() },
                onSubmit = { submitSearch() },
                onCancel = { closeSearch() },
                onInsertPrefix = { insertPrefix(it) },
                tagIndex = container.tagIndex,
                navBottom = navBottom,
            )
        }
    }
}

@Composable
private fun HomeSearchOverlay(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    vm: HomeViewModel,
    favorites: Set<Long>,
    navController: NavController,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
    onInsertPrefix: (String) -> Unit,
    tagIndex: TagIndexRepository,
    navBottom: Dp,
) {
    val s = LocalStrings.current
    var searchFocused by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SearchPill(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = s.home.searchHint,
                    clearContentDescription = s.home.clearSearch,
                    searchContentDescription = s.home.search,
                    onClear = onClear,
                    onSubmit = onSubmit,
                    onSearchClick = onSubmit,
                    focusRequester = focusRequester,
                    onFocusChanged = { searchFocused = it },
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onCancel) {
                    Text(s.common.cancel)
                }
            }
            SearchAutocompletePanel(
                query = query,
                enabled = searchFocused,
                tagIndex = tagIndex,
                onQueryChange = onQueryChange,
                focusRequester = focusRequester,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            SearchQuickFilters(
                prefixes = QUICK_FILTER_PREFIXES,
                query = query,
                labelFor = { quickFilterLabel(s, it) },
                onInsert = onInsertPrefix,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.size(8.dp))
            Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                vm.searching -> BrowseSkeletonGrid(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 24.dp + navBottom,
                    ),
                )
                vm.searchError != null -> BrowseStateCard(
                    message = vm.searchError!!,
                    icon = Icons.Filled.ErrorOutline,
                    actionLabel = s.common.retry,
                    onAction = { vm.retry() },
                )
                vm.activeQuery == null -> BrowseStateCard(
                    message = s.home.enterKeyword,
                    icon = Icons.Filled.Search,
                )
                vm.items.isEmpty() -> BrowseStateCard(
                    message = s.noResultFor(vm.activeQuery.orEmpty()),
                    icon = Icons.Filled.Search,
                )
                else -> GalleryResultsGrid(
                    items = vm.items,
                    favoriteIds = favorites,
                    onItemClick = { item ->
                        GalleryPreviewCache.put(item)
                        navController.navigate("detail/${item.id}")
                    },
                    entranceKey = vm.activeQuery,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 24.dp + navBottom,
                    ),
                )
            }
            }
        }
    }
}

private val QUICK_FILTER_PREFIXES = listOf(
    "language:",
    "tag:",
    "artist:",
    "parody:",
    "character:",
    "group:",
)
