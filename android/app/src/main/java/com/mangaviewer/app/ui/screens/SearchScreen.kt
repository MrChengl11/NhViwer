package com.mangaviewer.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.model.GalleryUi
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.ui.GalleryPreviewCache
import com.mangaviewer.app.ui.components.browse.BrowseSkeletonGrid
import com.mangaviewer.app.ui.components.browse.BrowseStateCard
import com.mangaviewer.app.ui.components.browse.BrowseTopBar
import com.mangaviewer.app.ui.components.browse.GalleryResultsGrid
import com.mangaviewer.app.ui.components.browse.SearchPill
import com.mangaviewer.app.ui.components.browse.SearchAutocompletePanel
import com.mangaviewer.app.ui.components.browse.SearchQuickFilters
import com.mangaviewer.app.ui.components.browse.appendQuickFilterPrefix
import com.mangaviewer.app.ui.components.browse.quickFilterLabel
import com.mangaviewer.app.ui.components.expressive.rememberReduceMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 独立搜索路由。与首页内嵌搜索共享 SearchBar、快捷筛选与结果网格；
 * 查询语法和接口契约保持不变。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(container: AppContainer, navController: NavController) {
    var query by rememberSaveable { mutableStateOf("") }
    var items by remember { mutableStateOf<List<GalleryUi>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var submitted by remember { mutableStateOf(false) }
    var requestToken by remember { mutableStateOf(0L) }
    var searchFocused by remember { mutableStateOf(false) }
    var autocompleteSuppressed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val favorites by container.favorites.observeIds().collectAsState(initial = emptySet())
    val focusRequester = remember { FocusRequester() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val reduceMotion = rememberReduceMotion()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    fun run() {
        val q = query.trim()
        if (q.isEmpty()) return
        autocompleteSuppressed = true
        requestToken += 1
        val token = requestToken
        scope.launch {
            loading = true
            error = null
            submitted = true
            runCatching { container.galleries.search(q, 1, "date") }
                .onSuccess { result ->
                    if (token == requestToken) {
                        items = result.distinctBy { it.id }
                    }
                }
                .onFailure { failure ->
                    if (failure is CancellationException) throw failure
                    if (token == requestToken) {
                        error = failure.message ?: s.search.searchFailed
                    }
                }
            if (token == requestToken) loading = false
        }
    }

    fun insertPrefix(prefix: String) {
        query = appendQuickFilterPrefix(query, prefix)
        autocompleteSuppressed = false
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(Unit) {
        delay(if (reduceMotion) 0 else 120)
        runCatching { focusRequester.requestFocus() }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            BrowseTopBar(
                title = s.search.title,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            SearchPill(
                value = query,
                onValueChange = {
                    query = it
                    autocompleteSuppressed = false
                },
                placeholder = s.search.hint,
                clearContentDescription = s.home.clearSearch,
                searchContentDescription = s.home.search,
                onClear = {
                    requestToken += 1
                    query = ""
                    autocompleteSuppressed = true
                    items = emptyList()
                    error = null
                    submitted = false
                    loading = false
                    runCatching { focusRequester.requestFocus() }
                },
                onSubmit = { run() },
                onSearchClick = { run() },
                focusRequester = focusRequester,
                onFocusChanged = { searchFocused = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            SearchAutocompletePanel(
                query = query,
                enabled = searchFocused && !autocompleteSuppressed,
                tagIndex = container.tagIndex,
                onQueryChange = {
                    query = it
                    autocompleteSuppressed = false
                },
                focusRequester = focusRequester,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            SearchQuickFilters(
                prefixes = SEARCH_QUICK_FILTERS,
                query = query,
                labelFor = { quickFilterLabel(s, it) },
                onInsert = { insertPrefix(it) },
            )
            Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                loading -> BrowseSkeletonGrid(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 24.dp + navBottom,
                    ),
                )
                error != null -> BrowseStateCard(
                    message = error!!,
                    icon = Icons.Filled.ErrorOutline,
                    actionLabel = s.common.retry,
                    onAction = { run() },
                )
                !submitted -> BrowseStateCard(
                    message = s.home.enterKeyword,
                    icon = Icons.Filled.Search,
                )
                items.isEmpty() -> BrowseStateCard(
                    message = s.common.noResults,
                    icon = Icons.Filled.Search,
                )
                else -> GalleryResultsGrid(
                    items = items,
                    favoriteIds = favorites,
                    onItemClick = { item ->
                        GalleryPreviewCache.put(item)
                        navController.navigate("detail/${item.id}")
                    },
                    entranceKey = query.trim(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 24.dp + navBottom,
                    ),
                )
            }
            }
        }
    }
}

private val SEARCH_QUICK_FILTERS = listOf(
    "language:",
    "tag:",
    "artist:",
    "parody:",
    "character:",
    "group:",
)
