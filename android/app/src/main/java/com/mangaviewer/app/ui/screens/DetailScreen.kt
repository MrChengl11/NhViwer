package com.mangaviewer.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.model.groupTags
import com.mangaviewer.app.data.repo.GalleryDetail
import com.mangaviewer.app.download.DownloadService
import com.mangaviewer.app.i18n.AppLocale
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.statsDetail
import com.mangaviewer.app.ui.GalleryPreviewCache
import com.mangaviewer.app.ui.mangaSharedBounds
import com.mangaviewer.app.ui.components.browse.BrowseIconButton
import com.mangaviewer.app.ui.components.browse.BrowseStateCard
import com.mangaviewer.app.ui.components.browse.ConnectedDetailActions
import com.mangaviewer.app.ui.components.browse.HeroBackdrop
import com.mangaviewer.app.ui.components.browse.HeroPoster
import com.mangaviewer.app.ui.components.browse.RelatedCarousel
import com.mangaviewer.app.ui.components.browse.TagGroupBlock
import com.mangaviewer.app.ui.components.expressive.tabularNumbers
import com.mangaviewer.app.ui.theme.headlineLargeExp
import kotlinx.coroutines.launch

/**
 * 详情页数据放 ViewModel：从 tag 页 / 阅读器返回时详情内容、收藏态原地保留，
 * 不会因为页面离开组合而重新进入 loading 或重置滚动位置。
 */
internal class DetailViewModel(
    private val container: AppContainer,
    private val galleryId: Long,
) : ViewModel() {
    var detail by mutableStateOf<GalleryDetail?>(null)
        private set
    var preview by mutableStateOf(GalleryPreviewCache.get(galleryId))
    var error by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var favorite by mutableStateOf(false)
        private set

    fun syncPreview() {
        preview = GalleryPreviewCache.get(galleryId)
    }

    suspend fun syncFavorite() {
        favorite = container.favorites.isFavorite(galleryId)
    }

    fun updateFavorite(value: Boolean) {
        favorite = value
    }

    suspend fun reload() {
        loading = true
        error = null
        runCatching { container.galleries.detail(galleryId) }
            .onSuccess {
                detail = it
                favorite = container.favorites.isFavorite(galleryId)
                runCatching { container.favorites.fillMetadata(it.ui) }
            }
            .onFailure { error = it.message ?: AppLocale.strings().common.loadFailed }
        loading = false
    }
}

@Composable
fun DetailScreen(container: AppContainer, galleryId: Long, navController: NavController) {
    val vm: DetailViewModel = viewModel(key = "detail_$galleryId") {
        DetailViewModel(container, galleryId)
    }
    val detail = vm.detail
    val preview = vm.preview
    val error = vm.error
    val loading = vm.loading
    val favorite = vm.favorite
    var commentDraft by rememberSaveable(galleryId) { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val s = LocalStrings.current
    val favorites by container.favorites.observeIds().collectAsState(initial = emptySet())
    val listState = rememberLazyListState()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val controlsScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 220
        }
    }
    val controlBarColor by animateColorAsState(
        targetValue = if (controlsScrolled) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(160),
        label = "detailControlBar",
    )

    LaunchedEffect(galleryId) {
        vm.syncPreview()
        if (vm.detail == null) {
            vm.reload()
        } else {
            vm.syncFavorite()
        }
    }

    Box(Modifier.fillMaxSize().imePadding()) {
        val d = detail
        val heroUi = d?.ui ?: preview
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp + navBottom),
        ) {
            item(key = "hero-$galleryId") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp + statusTop),
                ) {
                    HeroBackdrop(
                        thumbPath = heroUi?.thumbPath.orEmpty(),
                        modifier = Modifier.matchParentSize(),
                    )
                    HeroPoster(
                        thumbPath = heroUi?.thumbPath.orEmpty(),
                        title = heroUi?.title.orEmpty(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 26.dp)
                            .size(width = 164.dp, height = 228.dp)
                            .mangaSharedBounds(key = "cover-$galleryId"),
                    )
                }
            }
            if (heroUi != null) {
                item(key = "summary-$galleryId") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 14.dp, bottom = 16.dp),
                    ) {
                        val longTitle = heroUi.title.length > 56 || heroUi.title.lines().size > 1
                        Text(
                            text = heroUi.title,
                            style = if (longTitle) {
                                MaterialTheme.typography.headlineSmall
                            } else {
                                MaterialTheme.typography.headlineLargeExp
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                        )
                        if (!heroUi.subtitle.isNullOrBlank() && heroUi.subtitle != heroUi.title) {
                            Text(
                                text = heroUi.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp),
                                maxLines = 3,
                            )
                        }
                        if (d != null) {
                            Surface(
                                modifier = Modifier.padding(top = 12.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = s.statsDetail(d.ui.numPages, d.ui.numFavorites, d.commentCount),
                                    style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
            if (d == null) {
                item(key = "state-$galleryId") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (error != null) 240.dp else 160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            error != null -> BrowseStateCard(
                                message = error!!,
                                icon = Icons.Filled.ErrorOutline,
                                actionLabel = s.common.retry,
                                onAction = { scope.launch { vm.reload() } },
                            )
                            else -> BrowseStateCard(
                                message = s.common.loading,
                                icon = Icons.Filled.FavoriteBorder,
                                loading = loading,
                            )
                        }
                    }
                }
            } else {
                item(key = "actions-$galleryId") {
                    ConnectedDetailActions(
                        onRead = { navController.navigate("reader/${d.ui.id}?page=0") },
                        onDownload = {
                            scope.launch {
                                container.downloads.enqueue(d.ui, d.pages.map { it.path })
                                if (container.settings.current().foregroundDownloads) {
                                    DownloadService.start(context)
                                }
                                snackbar.showSnackbar(s.detail.queued)
                            }
                        },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
                val groups = groupTags(d.ui.tags)
                groups.forEach { group ->
                    item(key = "tag-${group.type}") {
                        TagGroupBlock(
                            group = group,
                            onTagClick = { tag ->
                                val encoded = java.net.URLEncoder.encode(tag.name, "UTF-8")
                                navController.navigate("tag/${tag.type}/${tag.id}?name=$encoded")
                            },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                    }
                }
                val related = d.related.filterNot { it.id == d.ui.id }
                if (related.isNotEmpty()) {
                    item(key = "related-$galleryId") {
                        RelatedCarousel(
                            items = related,
                            favoriteIds = favorites,
                            onItemClick = { item ->
                                GalleryPreviewCache.put(item)
                                navController.navigate("detail/${item.id}")
                            },
                            modifier = Modifier.padding(top = 18.dp),
                        )
                    }
                }
                commentSectionItems(
                    container = container,
                    galleryId = galleryId,
                    comments = d.comments,
                    draft = commentDraft,
                    onDraftChange = { commentDraft = it },
                    onPosted = { scope.launch { vm.reload() } },
                    snackbar = snackbar,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(controlBarColor)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrowseIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = s.common.back,
                onClick = { navController.popBackStack() },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.90f),
            )
            BrowseIconButton(
                icon = if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = s.detail.favorite,
                onClick = {
                    scope.launch {
                        val current = detail ?: return@launch
                        val now = container.favorites.toggle(current.ui)
                        vm.updateFavorite(now)
                        val pushed = runCatching {
                            container.account.pushFavorite(current.ui.id, now)
                        }.getOrDefault(false)
                        snackbar.showSnackbar(
                            when {
                                !container.authStore.state.value.isLoggedIn ->
                                    if (now) s.detail.favAddedLocal else s.detail.favRemoved
                                pushed -> if (now) s.detail.favAddedSynced else s.detail.favRemovedSynced
                                else -> if (now) s.detail.favAddedSyncFailed else s.detail.favRemovedSyncFailed
                            },
                        )
                    }
                },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.90f),
                contentColor = if (favorite) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp),
        )
    }
}
