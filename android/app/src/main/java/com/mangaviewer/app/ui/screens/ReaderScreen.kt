package com.mangaviewer.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.local.ReaderLayout
import com.mangaviewer.app.data.local.ReaderStartMode
import com.mangaviewer.app.data.model.GalleryUi
import com.mangaviewer.app.data.remote.ImageProxyInterceptor
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.UiStrings
import com.mangaviewer.app.i18n.pageN
import com.mangaviewer.app.ui.screens.reader.PageThumbnailSheet
import com.mangaviewer.app.ui.screens.reader.pageThumbnailPaths
import com.mangaviewer.app.ui.screens.reader.ReaderBottomCapsule
import com.mangaviewer.app.ui.screens.reader.ReaderColors
import com.mangaviewer.app.ui.screens.reader.ReaderPagePill
import com.mangaviewer.app.ui.screens.reader.ReaderTopCapsule
import com.mangaviewer.app.ui.screens.reader.ReaderTransformState
import com.mangaviewer.app.ui.theme.MangaMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(container: AppContainer, galleryId: Long, initialPage: Int, navController: NavController) {
    val s = LocalStrings.current
    val settingsState by container.settings.settingsFlow.collectAsState(initial = null)
    val settings = settingsState ?: return
    var paths by remember { mutableStateOf<List<String>?>(null) }
    var pageThumbPaths by remember { mutableStateOf<List<String?>>(emptyList()) }
    var title by remember { mutableStateOf("") }
    var startIndex by remember(galleryId) { mutableIntStateOf(-1) }
    var galleryUi by remember { mutableStateOf<GalleryUi?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    // HUD 显隐状态：初始显示一次，3 秒无交互自动隐藏；页码面板/菜单/拖拽/缩放期间保持常显。
    var hudVisible by remember { mutableStateOf(true) }
    var lastInteraction by remember { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val transform = remember(scope) { ReaderTransformState(scope) }
    val isZoomed = transform.isZoomed
    val focusRequester = remember { FocusRequester() }
    var pagePickerOpen by remember { mutableStateOf(false) }
    var refreshTarget by remember { mutableIntStateOf(-1) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    val stepRef = remember {
        object {
            var handler: (Int) -> Unit = {}
            var jump: (Int) -> Unit = {}
            var current: () -> Int = { 0 }
        }
    }
    val bumpHud: () -> Unit = { lastInteraction += 1 }
    val hudPinned = pagePickerOpen || menuOpen || scrubbing || isZoomed

    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    LaunchedEffect(pagePickerOpen) {
        if (!pagePickerOpen) runCatching { focusRequester.requestFocus() }
    }
    LaunchedEffect(hudVisible, lastInteraction, hudPinned) {
        if (hudVisible && !hudPinned) {
            delay(3000)
            hudVisible = false
        }
    }

    LaunchedEffect(galleryId) {
        error = null
        pageThumbPaths = emptyList()
        startIndex = if (initialPage >= 1) {
            initialPage - 1
        } else {
            val lastName = container.historyDao.find(galleryId)?.lastPage
            if (settings.readerStartMode == ReaderStartMode.RESUME && lastName != null && lastName > 0) {
                lastName
            } else {
                0
            }
        }
        // 优先离线：已下载的页面直接用本地文件 / 自定义目录里的 content:// URI。
        val (localPages, localEntity) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            container.downloads.localPages(galleryId) to container.downloadDao.find(galleryId)
        }
        if (localPages.isNotEmpty()) {
            paths = localPages
            pageThumbPaths = localPages
            title = localEntity?.title?.takeIf { it.isNotBlank() }
                ?: title.ifBlank { s.reader.localReading }
            galleryUi = localEntity?.let {
                GalleryUi(
                    id = it.galleryId,
                    mediaId = 0L,
                    title = it.title,
                    subtitle = null,
                    thumbPath = it.thumbPath,
                    numPages = localPages.size,
                    numFavorites = 0L,
                    uploadDate = null,
                )
            }
            return@LaunchedEffect
        }
        runCatching { container.galleries.detail(galleryId) }
            .onSuccess { d ->
                paths = d.pages.map { it.path }
                pageThumbPaths = pageThumbnailPaths(d.pages)
                title = d.ui.title
                galleryUi = d.ui
                runCatching { container.history.record(d.ui, startIndex.coerceAtLeast(0), d.pages.size) }
            }
            .onFailure { error = it.message ?: s.common.loadFailed }
    }

    val reverse = settings.readerRtl
    val refreshKeyFor: (Int) -> Int = { index -> if (index == refreshTarget) refreshNonce else 0 }
    val toggleZoomAtCenter: () -> Unit = {
        if (isZoomed) {
            transform.reset()
        } else {
            val w = viewportSize.width.toFloat().takeIf { it > 0f }
            val h = viewportSize.height.toFloat().takeIf { it > 0f }
            if (w != null && h != null) {
                transform.onDoubleTap(Offset(w / 2f, h / 2f), w, h)
            }
        }
        bumpHud()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(ReaderColors.Backdrop)
            .onSizeChanged { viewportSize = it }
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (!settings.volumeKeyPaging || event.type != KeyEventType.KeyDown) {
                    false
                } else {
                    when (event.key) {
                        Key.VolumeDown -> {
                            stepRef.handler(1)
                            if (hudVisible) bumpHud()
                            true
                        }
                        Key.VolumeUp -> {
                            stepRef.handler(-1)
                            if (hudVisible) bumpHud()
                            true
                        }
                        else -> false
                    }
                }
            }
            // 底边上滑唤出缩略图页码面板（保留原 Initial 阶段手势，避免干扰翻页与滚动）。
            .pointerInput(isZoomed, pagePickerOpen, paths) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (isZoomed || pagePickerOpen || paths.isNullOrEmpty()) return@awaitEachGesture
                    val edgeHeightPx = minOf(64.dp.toPx(), size.height * 0.15f)
                    if (down.position.y < size.height - edgeHeightPx) return@awaitEachGesture
                    val triggerPx = 24.dp.toPx()
                    val slop = viewConfiguration.touchSlop
                    val startPos = down.position
                    var lockedVerticalUp = false
                    var triggered = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } > 1) break
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val dx = change.position.x - startPos.x
                        val dy = change.position.y - startPos.y
                        val up = -dy
                        if (!lockedVerticalUp) {
                            val dist = kotlin.math.hypot(dx, dy)
                            if (dist > slop) {
                                if (up > kotlin.math.abs(dx) && up > 0f) {
                                    lockedVerticalUp = true
                                } else {
                                    break
                                }
                            }
                        }
                        if (lockedVerticalUp) {
                            change.consume()
                            if (!triggered && up >= triggerPx) {
                                triggered = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                pagePickerOpen = true
                            }
                        }
                        if (!change.pressed) break
                    }
                }
            }
            .pointerInput(reverse, isZoomed) {
                detectTapGestures(
                    onDoubleTap = { point ->
                        if (!pagePickerOpen) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            transform.onDoubleTap(point, size.width.toFloat(), size.height.toFloat())
                            bumpHud()
                        }
                    },
                    onTap = { offset ->
                        if (!pagePickerOpen && !transform.animating) {
                            if (isZoomed || transform.isZoomed) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                transform.reset()
                                bumpHud()
                            } else {
                                val edge = 16.dp.toPx()
                                val third = size.width / 3f
                                val inEdge = offset.x < edge || offset.x > size.width - edge
                                if (!inEdge) {
                                    when {
                                        offset.x < third -> {
                                            stepRef.handler(if (reverse) 1 else -1)
                                            if (hudVisible) bumpHud()
                                        }
                                        offset.x > third * 2 -> {
                                            stepRef.handler(if (reverse) -1 else 1)
                                            if (hudVisible) bumpHud()
                                        }
                                        else -> {
                                            hudVisible = !hudVisible
                                            bumpHud()
                                        }
                                    }
                                }
                            }
                        }
                    },
                )
            },
    ) {
        val list = paths
        if (error != null || list == null || list.isEmpty()) {
            ReaderPlaceholderState(
                loading = list == null && error == null,
                error = error,
                noPages = list != null && list.isEmpty(),
                onRetry = {
                    error = null
                    paths = null
                },
                onBack = { navController.popBackStack() },
            )
        } else {
        val start = startIndex.coerceIn(0, list.lastIndex)
        val uiSnapshot = galleryUi
        val recordPage: (Int) -> Unit = { pageIndex ->
            if (uiSnapshot != null) {
                scope.launch {
                    runCatching {
                        container.history.record(uiSnapshot, pageIndex, list.size)
                    }
                }
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = transform.zoom.value
                    scaleY = transform.zoom.value
                    translationX = transform.panX.value
                    translationY = transform.panY.value
                },
        ) {
            when (settings.readerLayout) {
                ReaderLayout.PAGED_DOUBLE -> {
                    val spreads = (list.size + 1) / 2
                    val pagerState = rememberPagerState(
                        initialPage = (start / 2).coerceIn(0, (spreads - 1).coerceAtLeast(0)),
                    ) { spreads }
                    LaunchedEffect(pagerState.currentPage) {
                        delay(400)
                        recordPage(pagerState.currentPage * 2)
                    }
                    HorizontalPager(
                        state = pagerState,
                        reverseLayout = reverse,
                        key = { it },
                        beyondViewportPageCount = settings.preloadCount.coerceIn(0, 3),
                        modifier = Modifier.fillMaxSize(),
                    ) { spread ->
                        val first = spread * 2
                        PagerPageTransition(page = spread, pagerState = pagerState, vertical = false) {
                            Row(Modifier.fillMaxSize()) {
                                Box(Modifier.weight(1f).fillMaxHeight()) {
                                    PageImage(
                                        path = list[first],
                                        container = container,
                                        isLocal = isLocalPath(list[first]),
                                        preload = settings.preloadCount,
                                        refreshKey = refreshKeyFor(first),
                                        index = first,
                                        total = list.size,
                                        pager = { pagerState.currentPage * 2 },
                                    )
                                }
                                if (first + 1 <= list.lastIndex) {
                                    Box(Modifier.weight(1f).fillMaxHeight()) {
                                        PageImage(
                                            path = list[first + 1],
                                            container = container,
                                            isLocal = isLocalPath(list[first + 1]),
                                            preload = settings.preloadCount,
                                            refreshKey = refreshKeyFor(first + 1),
                                            index = first + 1,
                                            total = list.size,
                                            pager = { pagerState.currentPage * 2 },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    stepRef.handler = { step ->
                        val target = (pagerState.currentPage + step).coerceIn(0, spreads - 1)
                        scope.launch {
                            pagerState.animateScrollToPage(target, animationSpec = MangaMotion.defaultSpatial)
                        }
                    }
                    stepRef.jump = { pageIndex ->
                        val target = (pageIndex / 2).coerceIn(0, spreads - 1)
                        scope.launch {
                            pagerState.animateScrollToPage(target, animationSpec = MangaMotion.defaultSpatial)
                        }
                    }
                    stepRef.current = { (pagerState.currentPage * 2).coerceAtMost(list.lastIndex) }
                }

                ReaderLayout.PAGED_HORIZONTAL -> {
                    val pagerState = rememberPagerState(initialPage = start) { list.size }
                    LaunchedEffect(pagerState.currentPage) {
                        delay(400)
                        recordPage(pagerState.currentPage)
                    }
                    HorizontalPager(
                        state = pagerState,
                        reverseLayout = reverse,
                        key = { it },
                        beyondViewportPageCount = settings.preloadCount.coerceIn(0, 3),
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        PagerPageTransition(page = page, pagerState = pagerState, vertical = false) {
                            PageImage(
                                path = list[page],
                                container = container,
                                isLocal = isLocalPath(list[page]),
                                preload = settings.preloadCount,
                                refreshKey = refreshKeyFor(page),
                                index = page,
                                total = list.size,
                                pager = { pagerState.currentPage },
                            )
                        }
                    }
                    stepRef.handler = { step ->
                        val target = (pagerState.currentPage + step).coerceIn(0, list.lastIndex)
                        scope.launch {
                            pagerState.animateScrollToPage(target, animationSpec = MangaMotion.defaultSpatial)
                        }
                    }
                    stepRef.jump = { pageIndex ->
                        val target = pageIndex.coerceIn(0, list.lastIndex)
                        scope.launch {
                            pagerState.animateScrollToPage(target, animationSpec = MangaMotion.defaultSpatial)
                        }
                    }
                    stepRef.current = { pagerState.currentPage }
                }

                ReaderLayout.PAGED_VERTICAL -> {
                    val pagerState = rememberPagerState(initialPage = start) { list.size }
                    LaunchedEffect(pagerState.currentPage) {
                        delay(400)
                        recordPage(pagerState.currentPage)
                    }
                    VerticalPager(
                        state = pagerState,
                        key = { it },
                        beyondViewportPageCount = settings.preloadCount.coerceIn(0, 3),
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        PagerPageTransition(page = page, pagerState = pagerState, vertical = true) {
                            PageImage(
                                path = list[page],
                                container = container,
                                isLocal = isLocalPath(list[page]),
                                preload = settings.preloadCount,
                                refreshKey = refreshKeyFor(page),
                                index = page,
                                total = list.size,
                                pager = { pagerState.currentPage },
                            )
                        }
                    }
                    stepRef.handler = { step ->
                        val target = (pagerState.currentPage + step).coerceIn(0, list.lastIndex)
                        scope.launch {
                            pagerState.animateScrollToPage(target, animationSpec = MangaMotion.defaultSpatial)
                        }
                    }
                    stepRef.jump = { pageIndex ->
                        val target = pageIndex.coerceIn(0, list.lastIndex)
                        scope.launch {
                            pagerState.animateScrollToPage(target, animationSpec = MangaMotion.defaultSpatial)
                        }
                    }
                    stepRef.current = { pagerState.currentPage }
                }

                ReaderLayout.CONTINUOUS -> {
                    val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
                    LaunchedEffect(state.firstVisibleItemIndex) {
                        delay(400)
                        recordPage(state.firstVisibleItemIndex)
                    }
                    LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(list, key = { index, _ -> index }) { index, path ->
                            PageImage(
                                path = path,
                                container = container,
                                isLocal = isLocalPath(path),
                                preload = settings.preloadCount,
                                refreshKey = refreshKeyFor(index),
                                index = index,
                                total = list.size,
                                pager = { state.firstVisibleItemIndex },
                            )
                        }
                    }
                    stepRef.handler = { step ->
                        val target = (state.firstVisibleItemIndex + step).coerceIn(0, list.lastIndex)
                        scope.launch { state.animateScrollToItem(target) }
                    }
                    stepRef.jump = { pageIndex ->
                        val target = pageIndex.coerceIn(0, list.lastIndex)
                        scope.launch {
                            val distance = kotlin.math.abs(target - state.firstVisibleItemIndex)
                            if (distance > 20) state.scrollToItem(target) else state.animateScrollToItem(target)
                        }
                    }
                    stepRef.current = { state.firstVisibleItemIndex }
                }
            }
        }

        // 放大后才挂拖动/双指层，避免吃掉未放大时 Pager 的翻页手势。
        if (isZoomed) {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        transform.onTransform(
                            pan = pan,
                            zoomChange = gestureZoom,
                            width = size.width.toFloat(),
                            height = size.height.toFloat(),
                        )
                    }
                },
            )
        }

        val currentPage = stepRef.current().coerceIn(0, list.lastIndex)
        val isDouble = settings.readerLayout == ReaderLayout.PAGED_DOUBLE
        val labelForPage: (Int) -> String = { p ->
            val raw = p.coerceIn(0, list.lastIndex)
            if (isDouble) {
                val first = (raw / 2) * 2 + 1
                val end = (first + 1).coerceAtMost(list.size)
                if (first == end) "$first / ${list.size}" else "$first-$end / ${list.size}"
            } else {
                "${raw + 1} / ${list.size}"
            }
        }
        val currentLabel = labelForPage(currentPage)

        val scrimAlpha = animateFloatAsState(
            targetValue = if (hudVisible) 1f else 0f,
            animationSpec = MangaMotion.defaultEffects,
            label = "hudScrim",
        )
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val a = scrimAlpha.value
                    if (a > 0.01f) {
                        val topH = 120.dp.toPx()
                        val bottomH = 160.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    ReaderColors.Scrim.copy(alpha = 0.55f * a),
                                    Color.Transparent,
                                ),
                                startY = 0f,
                                endY = topH,
                            ),
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    ReaderColors.Scrim.copy(alpha = 0.55f * a),
                                ),
                                startY = size.height - bottomH,
                                endY = size.height,
                            ),
                        )
                    }
                },
        )

        AnimatedVisibility(
            visible = hudVisible,
            enter = slideInVertically(animationSpec = MangaMotion.slowSpatialOffset) { -it } +
                fadeIn(tween(durationMillis = 160, delayMillis = 40)),
            exit = slideOutVertically(animationSpec = MangaMotion.fastSpatialOffset) { -it } +
                fadeOut(tween(durationMillis = 110)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            ReaderTopCapsule(
                title = title,
                isZoomed = isZoomed,
                layoutLabel = readerLayoutLabel(settings.readerLayout, s),
                onBack = { navController.popBackStack() },
                onZoomToggle = toggleZoomAtCenter,
                onRefresh = {
                    refreshTarget = stepRef.current()
                    refreshNonce++
                    bumpHud()
                },
                onSwitchLayout = {
                    val next = when (settings.readerLayout) {
                        ReaderLayout.PAGED_HORIZONTAL -> ReaderLayout.PAGED_DOUBLE
                        ReaderLayout.PAGED_DOUBLE -> ReaderLayout.PAGED_VERTICAL
                        ReaderLayout.PAGED_VERTICAL -> ReaderLayout.CONTINUOUS
                        ReaderLayout.CONTINUOUS -> ReaderLayout.PAGED_HORIZONTAL
                    }
                    scope.launch { container.settings.setLayout(next) }
                    bumpHud()
                },
                onOpenPagePanel = {
                    pagePickerOpen = true
                    bumpHud()
                },
                onMenuExpandedChange = { menuOpen = it },
            )
        }

        AnimatedVisibility(
            visible = hudVisible,
            enter = slideInVertically(animationSpec = MangaMotion.defaultSpatialOffset) { it } +
                fadeIn(tween(durationMillis = 160, delayMillis = 60)),
            exit = slideOutVertically(animationSpec = MangaMotion.fastSpatialOffset) { it } +
                fadeOut(tween(durationMillis = 110)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            ReaderBottomCapsule(
                currentPage = currentPage,
                totalPages = list.size,
                reversed = reverse,
                labelForPage = labelForPage,
                isZoomed = isZoomed,
                onScrubStart = {
                    scrubbing = true
                    bumpHud()
                },
                onScrubEnd = { target ->
                    scrubbing = false
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    stepRef.jump(target)
                    bumpHud()
                },
                onZoomToggle = toggleZoomAtCenter,
                onRefresh = {
                    refreshTarget = stepRef.current()
                    refreshNonce++
                    bumpHud()
                },
                onSwitchLayout = {
                    val next = when (settings.readerLayout) {
                        ReaderLayout.PAGED_HORIZONTAL -> ReaderLayout.PAGED_DOUBLE
                        ReaderLayout.PAGED_DOUBLE -> ReaderLayout.PAGED_VERTICAL
                        ReaderLayout.PAGED_VERTICAL -> ReaderLayout.CONTINUOUS
                        ReaderLayout.CONTINUOUS -> ReaderLayout.PAGED_HORIZONTAL
                    }
                    scope.launch { container.settings.setLayout(next) }
                    bumpHud()
                },
                onOpenPagePanel = {
                    pagePickerOpen = true
                    bumpHud()
                },
            )
        }

        AnimatedVisibility(
            visible = !hudVisible && settings.showPageNumber,
            enter = fadeIn(tween(durationMillis = 180, delayMillis = 120)) +
                scaleIn(initialScale = 0.9f, animationSpec = MangaMotion.fastSpatial),
            exit = fadeOut(tween(durationMillis = 100)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        ) {
            ReaderPagePill(
                label = currentLabel,
                onClick = {
                    pagePickerOpen = true
                    bumpHud()
                },
            )
        }

        if (pagePickerOpen) {
            PageThumbnailSheet(
                total = list.size,
                currentPage = currentPage,
                paths = list,
                thumbPaths = pageThumbPaths,
                isLocal = ::isLocalPath,
                onPick = { index ->
                    pagePickerOpen = false
                    stepRef.jump(index)
                },
                onDismiss = { pagePickerOpen = false },
            )
        }
        }
    }
}

/** 页面切换时的轻微缩放/淡出/位移（在 graphicsLayer 绘制阶段读取 Pager 偏移，避免逐帧重组）。 */
@Composable
private fun PagerPageTransition(
    page: Int,
    pagerState: PagerState,
    vertical: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                val absOffset = kotlin.math.abs(offset).coerceIn(0f, 1f)
                val scale = 1f - 0.08f * absOffset
                scaleX = scale
                scaleY = scale
                alpha = 1f - 0.55f * absOffset
                if (vertical) {
                    translationY = offset * size.height * 0.03f
                } else {
                    translationX = offset * size.width * 0.03f
                }
            },
        content = content,
    )
}

@Composable
private fun ReaderPlaceholderState(
    loading: Boolean,
    error: String?,
    noPages: Boolean,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    val s = LocalStrings.current
    Box(modifier = Modifier.fillMaxSize().background(ReaderColors.Backdrop)) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(8.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = s.common.back,
                tint = ReaderColors.TextPrimary,
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                error != null -> {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = ReaderColors.Card,
                        modifier = Modifier.widthIn(max = 360.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ReaderColors.TextPrimary,
                            )
                            FilledTonalButton(
                                onClick = onRetry,
                                modifier = Modifier.padding(top = 16.dp),
                            ) {
                                Text(s.common.retry)
                            }
                        }
                    }
                }
                loading -> {
                    CircularProgressIndicator(
                        color = ReaderColors.Accent,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = s.common.loading,
                        style = MaterialTheme.typography.labelMedium,
                        color = ReaderColors.TextSecondary,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                noPages -> {
                    Text(
                        text = s.reader.noPages,
                        style = MaterialTheme.typography.bodyLarge,
                        color = ReaderColors.TextPrimary,
                    )
                }
            }
        }
    }
}

/** 本地页面：应用私有目录的绝对路径，或自定义下载目录的 content:// URI。 */
private fun isLocalPath(path: String): Boolean =
    path.startsWith("/") || path.startsWith("content://") || path.startsWith("file://")

private fun readerLayoutLabel(layout: ReaderLayout, s: UiStrings): String = when (layout) {
    ReaderLayout.PAGED_HORIZONTAL -> s.settings.layoutH
    ReaderLayout.PAGED_DOUBLE -> s.settings.layoutDouble
    ReaderLayout.PAGED_VERTICAL -> s.settings.layoutV
    ReaderLayout.CONTINUOUS -> s.settings.layoutContinuous
}

@Composable
private fun PageImage(
    path: String,
    container: AppContainer,
    isLocal: Boolean,
    preload: Int,
    index: Int,
    total: Int,
    pager: () -> Int,
    refreshKey: Int = 0,
) {
    // 在线页有多个图床候选：i* 在本机常年 520，失败时自动换到 t*，避免整屏黑。
    val s = LocalStrings.current
    val candidates = remember(path, isLocal, refreshKey) {
        if (isLocal) listOf<String>(path) else ImageProxyInterceptor.candidates(path, thumb = false)
    }
    var hostIndex by remember(path, refreshKey) { mutableIntStateOf(0) }
    val model = remember(candidates, hostIndex, isLocal) {
        val current = candidates.getOrNull(hostIndex.coerceIn(0, candidates.lastIndex))
        if (isLocal) current?.let {
            if (it.startsWith("content://") || it.startsWith("file://")) it else File(it)
        } else current
    }
    val context = LocalContext.current
    val request = remember(model, refreshKey, hostIndex, isLocal) {
        if (refreshKey <= 0) {
            model
        } else {
            val token = "$refreshKey-$hostIndex-" + path.hashCode()
            ImageRequest.Builder(context).data(model).apply {
                memoryCacheKey("reader-refresh-$token")
                if (!isLocal) diskCacheKey("reader-refresh-$token")
            }.build()
        }
    }
    var refreshing by remember(refreshKey) { mutableStateOf(refreshKey > 0) }
    LaunchedEffect(refreshKey) { refreshing = refreshKey > 0 }
    var loaded by remember(path) { mutableStateOf(false) }
    val fade = animateFloatAsState(
        targetValue = if (loaded) 1f else 0f,
        animationSpec = MangaMotion.defaultEffects,
        label = "pageFade",
    )
    Box(Modifier.fillMaxSize().fillMaxHeight(), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = request,
            contentDescription = s.pageN(index + 1),
            contentScale = ContentScale.Fit,
            onLoading = { if (refreshKey > 0) refreshing = true },
            onSuccess = {
                refreshing = false
                loaded = true
            },
            onError = {
                refreshing = false
                if (!isLocal && hostIndex < candidates.lastIndex) hostIndex++
            },
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = fade.value },
        )
        if (refreshing) {
            CircularProgressIndicator(
                color = ReaderColors.Accent,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(36.dp),
            )
        }
        @Suppress("UNUSED_EXPRESSION")
        (preload >= 0 && kotlin.math.abs(pager() - index) <= preload)
    }
}
