package com.mangaviewer.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.db.DOWNLOAD_STATUS_DONE
import com.mangaviewer.app.data.db.DOWNLOAD_STATUS_FAILED
import com.mangaviewer.app.data.db.DOWNLOAD_STATUS_PAUSED
import com.mangaviewer.app.data.db.DOWNLOAD_STATUS_QUEUED
import com.mangaviewer.app.data.db.DOWNLOAD_STATUS_RUNNING
import com.mangaviewer.app.data.db.DownloadEntity
import com.mangaviewer.app.data.local.DownloadsViewMode
import com.mangaviewer.app.data.repo.DownloadRepository
import com.mangaviewer.app.download.DownloadService
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.UiStrings
import com.mangaviewer.app.i18n.concurrentDownloads
import com.mangaviewer.app.i18n.downloadsTitle
import com.mangaviewer.app.i18n.enriching
import com.mangaviewer.app.i18n.filterDateRange
import com.mangaviewer.app.i18n.moreActionsFor
import com.mangaviewer.app.i18n.pendingInfo
import com.mangaviewer.app.i18n.removeDownloadBody
import com.mangaviewer.app.i18n.removeDownloadTitle
import com.mangaviewer.app.i18n.removeImportedBody
import com.mangaviewer.app.i18n.scanFailed
import com.mangaviewer.app.i18n.scanResult
import com.mangaviewer.app.ui.components.GalleryThumb
import com.mangaviewer.app.ui.components.expressive.DownloadBentoCard
import com.mangaviewer.app.ui.components.expressive.EnterFromBottom
import com.mangaviewer.app.ui.components.expressive.ViewModeToggle
import com.mangaviewer.app.ui.components.expressive.WaveProgressBar
import com.mangaviewer.app.ui.components.expressive.pressScale
import com.mangaviewer.app.ui.theme.MangaMotion
import kotlinx.coroutines.launch

private data class DownloadBucket(val key: String, val label: String, val items: List<DownloadEntity>)

private val BUCKET_ORDER = listOf(
    DOWNLOAD_STATUS_RUNNING,
    DOWNLOAD_STATUS_QUEUED,
    DOWNLOAD_STATUS_PAUSED,
    DOWNLOAD_STATUS_FAILED,
    DOWNLOAD_STATUS_DONE,
)

private fun bucketLabel(key: String, s: UiStrings): String = when (key) {
    DOWNLOAD_STATUS_RUNNING -> s.downloads.filterRunning
    DOWNLOAD_STATUS_QUEUED -> s.downloads.filterQueued
    DOWNLOAD_STATUS_PAUSED -> s.downloads.filterPaused
    DOWNLOAD_STATUS_FAILED -> s.downloads.filterFailed
    DOWNLOAD_STATUS_DONE -> s.downloads.filterDone
    else -> key
}

private fun bucketOf(list: List<DownloadEntity>, s: UiStrings): List<DownloadBucket> =
    BUCKET_ORDER.mapNotNull { key ->
        val items = list.filter { it.status == key }
        if (items.isEmpty()) null else DownloadBucket(key, bucketLabel(key, s), items)
    }

private fun statusColor(key: String, cs: ColorScheme): Color = when (key) {
    DOWNLOAD_STATUS_RUNNING -> cs.primary
    DOWNLOAD_STATUS_QUEUED -> cs.secondary
    DOWNLOAD_STATUS_PAUSED -> cs.outline
    DOWNLOAD_STATUS_FAILED -> cs.error
    else -> cs.tertiary
}

/** 下载页筛选条件。日期基于下载记录的 createdAt（扫描导入的条目用目录修改时间）。 */
private data class DownloadFilter(
    val fromMillis: Long? = null,
    val toMillis: Long? = null,
    val initial: String? = null,
    val artists: Set<String> = emptySet(),
    val categories: Set<String> = emptySet(),
    val statuses: Set<String> = emptySet(),
) {
    val activeCount: Int
        get() = (if (fromMillis != null || toMillis != null) 1 else 0) +
            (if (initial != null) 1 else 0) +
            (if (artists.isNotEmpty()) 1 else 0) +
            (if (categories.isNotEmpty()) 1 else 0) +
            (if (statuses.isNotEmpty()) 1 else 0)

    val isActive: Boolean get() = activeCount > 0

    fun matches(entity: DownloadEntity): Boolean {
        if (fromMillis != null && entity.createdAt < fromMillis) return false
        if (toMillis != null && entity.createdAt >= toMillis) return false
        if (initial != null && titleInitial(entity.title) != initial) return false
        if (artists.isNotEmpty() && entity.artists.none { it in artists }) return false
        if (categories.isNotEmpty() && entity.categories.none { it in categories }) return false
        if (statuses.isNotEmpty() && entity.status !in statuses) return false
        return true
    }
}

private val DownloadFilterSaver = listSaver<DownloadFilter, Any?>(
    save = { f ->
        listOf(
            f.fromMillis,
            f.toMillis,
            f.initial,
            ArrayList(f.artists),
            ArrayList(f.categories),
            ArrayList(f.statuses),
        )
    },
    restore = { v ->
        DownloadFilter(
            fromMillis = v.getOrNull(0) as? Long,
            toMillis = v.getOrNull(1) as? Long,
            initial = v.getOrNull(2) as? String,
            artists = (v.getOrNull(3) as? ArrayList<*>)?.filterIsInstance<String>()?.toSet().orEmpty(),
            categories = (v.getOrNull(4) as? ArrayList<*>)?.filterIsInstance<String>()?.toSet().orEmpty(),
            statuses = (v.getOrNull(5) as? ArrayList<*>)?.filterIsInstance<String>()?.toSet().orEmpty(),
        )
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(container: AppContainer, navController: NavController) {
    val downloads by container.downloads.observeAll().collectAsState(initial = emptyList())
    val settings by container.settings.settingsFlow.collectAsState(initial = null)
    val scan by container.downloads.scanProgress.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val s = LocalStrings.current
    val snackbar = remember { SnackbarHostState() }

    var filter by rememberSaveable(stateSaver = DownloadFilterSaver) {
        mutableStateOf(DownloadFilter())
    }
    var showFilter by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<DownloadEntity?>(null) }
    var lastReportId by rememberSaveable { mutableStateOf(0L) }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()

    val grid = settings?.downloadsViewMode == DownloadsViewMode.GRID
    val visible = remember(downloads, filter) { downloads.filter { filter.matches(it) } }
    val buckets = remember(visible, s) { bucketOf(visible, s) }
    val active = downloads.count {
        it.status == DOWNLOAD_STATUS_RUNNING || it.status == DOWNLOAD_STATUS_QUEUED
    }
    val visibleBytes = visible.sumOf { it.bytes }
    val pendingMetadata = downloads.count { it.isMissingMetadata }
    val canResume = active == 0 && downloads.any { it.status == DOWNLOAD_STATUS_PAUSED }
    val doneCount = downloads.count { it.status == DOWNLOAD_STATUS_DONE }
    val failedCount = downloads.count { it.status == DOWNLOAD_STATUS_FAILED }
    val trackable = downloads.filter { it.totalPages > 0 }
    val totalTrackablePages = trackable.sumOf { it.totalPages }
    val aggregateProgress = if (totalTrackablePages > 0) {
        (trackable.sumOf { it.donePages }.toFloat() / totalTrackablePages).coerceIn(0f, 1f)
    } else {
        null
    }

    val openEntity: (DownloadEntity) -> Unit = { entity ->
        navController.navigate("reader/${entity.galleryId}?page=${maxOf(1, entity.donePages)}")
    }
    val toggleEntity: (DownloadEntity) -> Unit = { entity ->
        if (entity.status == DOWNLOAD_STATUS_DONE) {
            openEntity(entity)
        } else {
            toggleDownload(container, settings?.foregroundDownloads == true, entity)
        }
    }

    LaunchedEffect(Unit) { container.downloads.autoScan() }

    LaunchedEffect(scan.reportId, scan.running) {
        val report = scan.report
        if (!scan.running && report != null && scan.reportId != lastReportId) {
            lastReportId = scan.reportId
            val changes = report.imported + report.matched + report.enriched + report.failed
            if (scan.manual || changes > 0) {
                val text = if (changes == 0) {
                    s.downloads.scanNoChanges
                } else {
                    s.scanResult(report.imported, report.matched, report.enriched) +
                        if (report.failed > 0) s.scanFailed(report.failed) else ""
                }
                snackbar.showSnackbar(text)
            }
        }
    }

    fun requestScan() {
        if (scan.running) {
            scope.launch { snackbar.showSnackbar(s.downloads.scanBusy) }
            return
        }
        container.downloads.requestScan(deep = true)
    }

    fun reloadInfo(entity: DownloadEntity) {
        scope.launch {
            val ok = container.downloads.reloadMetadata(entity.galleryId)
            snackbar.showSnackbar(if (ok) s.downloads.infoUpdated else s.downloads.infoFailed)
        }
    }

    fun pauseAll() {
        container.downloads.pauseAll()
        DownloadService.stop(context)
    }

    fun resumeAll() {
        container.downloads.startPaused()
        if (settings?.foregroundDownloads == true) DownloadService.start(context)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(s.downloadsTitle(downloads.size)) },
                actions = {
                    IconButton(onClick = { showFilter = true }) {
                        BadgedBox(
                            badge = {
                                if (filter.activeCount > 0) Badge { Text(filter.activeCount.toString()) }
                            },
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = s.downloads.filter)
                        }
                    }
                    IconButton(onClick = { requestScan() }, enabled = !scan.running) {
                        if (scan.running) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(20.dp)
                                    .semantics { contentDescription = s.downloads.scanning },
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Filled.FolderOpen, contentDescription = s.downloads.scanLocal)
                        }
                    }
                    ViewModeToggle(
                        isGrid = grid,
                        onToggle = {
                            scope.launch {
                                container.settings.setDownloadsViewMode(
                                    if (grid) DownloadsViewMode.LIST else DownloadsViewMode.GRID,
                                )
                            }
                        },
                        contentDescription = if (grid) s.downloads.viewList else s.downloads.viewGrid,
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (downloads.isEmpty()) {
                DownloadsEmptyState(
                    scanRunning = scan.running,
                    onScan = { requestScan() },
                )
            } else {
                DownloadBentoCard(
                    total = downloads.size,
                    shown = visible.size,
                    active = active,
                    bytesText = formatBytes(visibleBytes),
                    doneCount = doneCount,
                    failedCount = failedCount,
                    pendingMetadata = pendingMetadata,
                    aggregateProgress = aggregateProgress,
                    scan = if (scan.running) scan else null,
                    filterActive = filter.isActive,
                    canPause = active > 0,
                    canResume = canResume,
                    onPauseAll = { pauseAll() },
                    onResumeAll = { resumeAll() },
                    onIssuesClick = when {
                        pendingMetadata > 0 -> {
                            { requestScan() }
                        }
                        failedCount > 0 -> {
                            {
                                val failedOnly = setOf(DOWNLOAD_STATUS_FAILED)
                                filter = filter.copy(
                                    statuses = if (filter.statuses == failedOnly) emptySet() else failedOnly,
                                )
                            }
                        }
                        else -> null
                    },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                )
                if (filter.isActive) {
                    ActiveFilterBar(
                        filter = filter,
                        onFilterChange = { filter = it },
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        visible.isEmpty() -> Column(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                s.downloads.noFilterResult,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = { filter = DownloadFilter() }) {
                                Text(s.downloads.filterClear)
                            }
                        }

                        else -> AnimatedContent(
                            targetState = grid,
                            transitionSpec = {
                                (fadeIn(tween(durationMillis = 220, delayMillis = 40)) +
                                    slideInVertically(animationSpec = MangaMotion.defaultSpatialOffset) { it / 16 })
                                    .togetherWith(
                                        fadeOut(tween(durationMillis = 120)) +
                                            scaleOut(targetScale = 0.97f),
                                    )
                            },
                            label = "downloadsViewMode",
                            modifier = Modifier.fillMaxSize(),
                        ) { isGrid ->
                            if (isGrid) {
                                DownloadGrid(
                                    buckets = buckets,
                                    state = gridState,
                                    onClick = openEntity,
                                    onToggle = toggleEntity,
                                    onReloadInfo = ::reloadInfo,
                                    onRemove = { entity -> pendingRemove = entity },
                                )
                            } else {
                                DownloadList(
                                    buckets = buckets,
                                    state = listState,
                                    onClick = openEntity,
                                    onToggle = toggleEntity,
                                    onReloadInfo = ::reloadInfo,
                                    onRemove = { entity -> pendingRemove = entity },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilter) {
        DownloadFilterSheet(
            filter = filter,
            downloads = downloads,
            onFilterChange = { filter = it },
            onDismiss = { showFilter = false },
        )
    }

    pendingRemove?.let { entity ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text(s.removeDownloadTitle(entity.title)) },
            text = {
                Text(
                    if (entity.isImported) {
                        s.removeImportedBody(entity.donePages, formatBytes(entity.bytes))
                    } else {
                        s.removeDownloadBody(entity.donePages, formatBytes(entity.bytes))
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = entity.galleryId
                    pendingRemove = null
                    container.downloads.remove(id)
                }) { Text(s.common.delete) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) { Text(s.common.cancel) }
            },
        )
    }
}

@Composable
private fun DownloadsEmptyState(
    scanRunning: Boolean,
    onScan: () -> Unit,
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = cs.primaryContainer,
            modifier = Modifier.size(96.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (scanRunning) s.downloads.scanning else s.downloads.empty,
            style = MaterialTheme.typography.bodyLarge,
            color = cs.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (!scanRunning) {
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(
                onClick = onScan,
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(s.downloads.scanLocal)
            }
        }
    }
}

private fun toggleDownload(container: AppContainer, foreground: Boolean, entity: DownloadEntity) {
    when (entity.status) {
        DOWNLOAD_STATUS_RUNNING, DOWNLOAD_STATUS_QUEUED -> container.downloads.pause(entity.galleryId)
        else -> {
            container.downloads.start(entity.galleryId)
            if (foreground) DownloadService.start(container.appContext)
        }
    }
}

@Composable
private fun DownloadList(
    buckets: List<DownloadBucket>,
    state: LazyListState,
    onClick: (DownloadEntity) -> Unit,
    onToggle: (DownloadEntity) -> Unit,
    onReloadInfo: (DownloadEntity) -> Unit,
    onRemove: (DownloadEntity) -> Unit,
) {
    val order = remember(buckets) {
        buckets.flatMap { it.items }.mapIndexed { index, entity -> entity.galleryId to index }.toMap()
    }
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        buckets.forEach { bucket ->
            item(key = "h-${bucket.key}") {
                BucketHeader(bucket)
            }
            items(bucket.items, key = { it.galleryId }) { entity ->
                EnterFromBottom(index = order[entity.galleryId] ?: 0) {
                    DownloadRow(
                        entity = entity,
                        onClick = { onClick(entity) },
                        onToggle = { onToggle(entity) },
                        onReloadInfo = { onReloadInfo(entity) },
                        onRemove = { onRemove(entity) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadGrid(
    buckets: List<DownloadBucket>,
    state: LazyGridState,
    onClick: (DownloadEntity) -> Unit,
    onToggle: (DownloadEntity) -> Unit,
    onReloadInfo: (DownloadEntity) -> Unit,
    onRemove: (DownloadEntity) -> Unit,
) {
    val order = remember(buckets) {
        buckets.flatMap { it.items }.mapIndexed { index, entity -> entity.galleryId to index }.toMap()
    }
    LazyVerticalGrid(
        state = state,
        columns = GridCells.Adaptive(140.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        buckets.forEach { bucket ->
            item(key = "h-${bucket.key}", span = { GridItemSpan(maxLineSpan) }) {
                BucketHeader(bucket)
            }
            gridItemsIndexed(bucket.items, key = { _, entity -> entity.galleryId }) { _, entity ->
                EnterFromBottom(index = order[entity.galleryId] ?: 0) {
                    DownloadGridCard(
                        entity = entity,
                        onClick = { onClick(entity) },
                        onToggle = { onToggle(entity) },
                        onReloadInfo = { onReloadInfo(entity) },
                        onRemove = { onRemove(entity) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BucketHeader(bucket: DownloadBucket) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(statusColor(bucket.key, cs)),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = bucket.label,
            style = MaterialTheme.typography.labelLarge,
            color = cs.onSurface,
            modifier = Modifier.weight(1f),
        )
        Surface(
            shape = CircleShape,
            color = cs.surfaceContainerHigh,
        ) {
            Text(
                text = bucket.items.size.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun ActiveFilterBar(
    filter: DownloadFilter,
    onFilterChange: (DownloadFilter) -> Unit,
) {
    val s = LocalStrings.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        if (filter.fromMillis != null || filter.toMillis != null) {
            item(key = "date") {
                InputChip(
                    selected = true,
                    onClick = { onFilterChange(filter.copy(fromMillis = null, toMillis = null)) },
                    label = { Text("${s.downloads.filterDate} · ${dateFilterLabel(filter, s)}") },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
        }
        filter.initial?.let { letter ->
            item(key = "initial") {
                InputChip(
                    selected = true,
                    onClick = { onFilterChange(filter.copy(initial = null)) },
                    label = { Text("${s.downloads.filterInitial} · $letter") },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
        }
        if (filter.artists.isNotEmpty()) {
            item(key = "artist") {
                InputChip(
                    selected = true,
                    onClick = { onFilterChange(filter.copy(artists = emptySet())) },
                    label = { Text("${s.downloads.filterArtist} · ${filter.artists.size}") },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
        }
        if (filter.categories.isNotEmpty()) {
            item(key = "category") {
                InputChip(
                    selected = true,
                    onClick = { onFilterChange(filter.copy(categories = emptySet())) },
                    label = { Text("${s.downloads.filterCategory} · ${filter.categories.size}") },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
        }
        if (filter.statuses.isNotEmpty()) {
            item(key = "status") {
                InputChip(
                    selected = true,
                    onClick = { onFilterChange(filter.copy(statuses = emptySet())) },
                    label = { Text("${s.downloads.filterStatus} · ${filter.statuses.size}") },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
        }
        item(key = "clear") {
            TextButton(onClick = { onFilterChange(DownloadFilter()) }) {
                Text(s.downloads.filterClear)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DownloadFilterSheet(
    filter: DownloadFilter,
    downloads: List<DownloadEntity>,
    onFilterChange: (DownloadFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDatePicker by remember { mutableStateOf(false) }
    val facets = remember(downloads) {
        FilterFacets(
            artists = downloads.flatMap { it.artists }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER),
            categories = downloads.flatMap { it.categories }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER),
            statusCounts = BUCKET_ORDER.mapNotNull { key ->
                val count = downloads.count { it.status == key }
                if (count == 0) null else key to count
            },
        )
    }
    val today = presetToday()
    val last7 = presetDays(7)
    val last30 = presetDays(30)
    val thisYear = presetYear()
    val customSelected = filter.fromMillis != null &&
        listOf(today, last7, last30, thisYear).none {
            filter.fromMillis == it.from && filter.toMillis == it.to
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 640.dp,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    s.downloads.filterTitle,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onFilterChange(DownloadFilter()) }) {
                    Text(s.downloads.reset)
                }
            }

            FilterSectionTitle(s.downloads.filterDate)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FilterChip(
                    selected = filter.fromMillis == null && filter.toMillis == null,
                    onClick = { onFilterChange(filter.copy(fromMillis = null, toMillis = null)) },
                    label = { Text(s.downloads.dateAll) },
                )
                DatePresetChip(
                    selected = filter.fromMillis == today.from && filter.toMillis == today.to,
                    label = s.downloads.dateToday,
                    onClick = { onFilterChange(filter.copy(fromMillis = today.from, toMillis = today.to)) },
                )
                DatePresetChip(
                    selected = filter.fromMillis == last7.from && filter.toMillis == last7.to,
                    label = s.downloads.date7,
                    onClick = { onFilterChange(filter.copy(fromMillis = last7.from, toMillis = last7.to)) },
                )
                DatePresetChip(
                    selected = filter.fromMillis == last30.from && filter.toMillis == last30.to,
                    label = s.downloads.date30,
                    onClick = { onFilterChange(filter.copy(fromMillis = last30.from, toMillis = last30.to)) },
                )
                DatePresetChip(
                    selected = filter.fromMillis == thisYear.from && filter.toMillis == thisYear.to,
                    label = s.downloads.dateYear,
                    onClick = { onFilterChange(filter.copy(fromMillis = thisYear.from, toMillis = thisYear.to)) },
                )
                FilterChip(
                    selected = customSelected,
                    onClick = { showDatePicker = true },
                    label = { Text(s.downloads.dateCustom) },
                    leadingIcon = {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                )
            }
            if (filter.fromMillis != null || filter.toMillis != null) {
                Text(
                    dateFilterLabel(filter, s),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            FilterDivider()
            FilterSectionTitle(s.downloads.filterInitial)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item(key = "all") {
                    FilterChip(
                        selected = filter.initial == null,
                        onClick = { onFilterChange(filter.copy(initial = null)) },
                        label = { Text(s.downloads.filterAll) },
                    )
                }
                items(INITIALS, key = { it }) { letter ->
                    FilterChip(
                        selected = filter.initial == letter,
                        onClick = {
                            onFilterChange(filter.copy(initial = if (filter.initial == letter) null else letter))
                        },
                        label = { Text(letter) },
                    )
                }
            }

            FilterDivider()
            FilterSectionTitle(s.downloads.filterArtist)
            if (facets.artists.isEmpty()) {
                FilterHint(s.downloads.filterNoArtists)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    facets.artists.forEach { artist ->
                        FilterChip(
                            selected = artist in filter.artists,
                            onClick = {
                                onFilterChange(filter.copy(artists = filter.artists.toggle(artist)))
                            },
                            label = { Text(artist) },
                        )
                    }
                }
            }

            FilterDivider()
            FilterSectionTitle(s.downloads.filterCategory)
            if (facets.categories.isEmpty()) {
                FilterHint(s.downloads.filterNoCategories)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    facets.categories.forEach { category ->
                        FilterChip(
                            selected = category in filter.categories,
                            onClick = {
                                onFilterChange(filter.copy(categories = filter.categories.toggle(category)))
                            },
                            label = { Text(category) },
                        )
                    }
                }
            }

            FilterDivider()
            FilterSectionTitle(s.downloads.filterStatus)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                facets.statusCounts.forEach { (key, count) ->
                    FilterChip(
                        selected = key in filter.statuses,
                        onClick = {
                            onFilterChange(filter.copy(statuses = filter.statuses.toggle(key)))
                        },
                        label = { Text("${bucketLabel(key, s)} · $count") },
                    )
                }
            }

            Button(
                onClick = onDismiss,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
            ) {
                Text(s.downloads.sheetDone)
            }
        }
    }

    if (showDatePicker) {
        FilterDateRangeDialog(
            title = s.downloads.filterDate,
            rangeTitle = s.downloads.dateRangeTitle,
            doneText = s.downloads.sheetDone,
            initialFrom = filter.fromMillis,
            initialTo = filter.toMillis,
            onDismiss = { showDatePicker = false },
            onConfirm = { from, to ->
                onFilterChange(filter.copy(fromMillis = from, toMillis = to))
                showDatePicker = false
            },
        )
    }
}

private data class FilterFacets(
    val artists: List<String>,
    val categories: List<String>,
    val statusCounts: List<Pair<String, Int>>,
)

private fun downloadDateLabels(s: UiStrings) = DateFilterLabels(
    all = s.downloads.dateAll,
    today = s.downloads.dateToday,
    days7 = s.downloads.date7,
    days30 = s.downloads.date30,
    year = s.downloads.dateYear,
    rangeLine = { from, to -> s.filterDateRange(from, to) },
)

private fun dateFilterLabel(filter: DownloadFilter, s: UiStrings): String =
    dateFilterLabel(filter.fromMillis, filter.toMillis, downloadDateLabels(s))

@Composable
private fun DownloadRow(
    entity: DownloadEntity,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onReloadInfo: () -> Unit,
    onRemove: () -> Unit,
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(24.dp)
    val active = entity.status == DOWNLOAD_STATUS_RUNNING || entity.status == DOWNLOAD_STATUS_QUEUED
    val progressColor = when (entity.status) {
        DOWNLOAD_STATUS_FAILED -> cs.error
        DOWNLOAD_STATUS_PAUSED -> cs.secondary
        DOWNLOAD_STATUS_DONE -> cs.tertiary
        else -> cs.primary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.97f)
            .clip(shape)
            .background(cs.surfaceContainerLow)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            GalleryThumb(
                path = entity.thumbPath,
                modifier = Modifier.size(width = 60.dp, height = 84.dp).clip(RoundedCornerShape(12.dp)),
            )
            if (entity.status == DOWNLOAD_STATUS_DONE) {
                Surface(
                    shape = CircleShape,
                    color = cs.surface,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp).size(20.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.DownloadDone,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            if (entity.isImported) {
                Surface(
                    shape = CircleShape,
                    color = cs.surface,
                    modifier = Modifier.align(Alignment.TopStart).padding(2.dp).size(20.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = s.downloads.imported,
                            tint = cs.primary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = entity.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (entity.status == DOWNLOAD_STATUS_FAILED) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = cs.error,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = "${entity.donePages}/${entity.totalPages} · ${DownloadRepository.statusLabel(entity.status)}" +
                        (entity.error?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (entity.status == DOWNLOAD_STATUS_FAILED) cs.error else cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (entity.isMissingMetadata) {
                    IconButton(onClick = onReloadInfo, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Filled.SyncProblem,
                            contentDescription = s.downloads.metadataMissing,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            if (entity.totalPages > 0) {
                WaveProgressBar(
                    progress = (entity.donePages.toFloat() / entity.totalPages).coerceIn(0f, 1f),
                    active = active,
                    height = 6.dp,
                    color = progressColor,
                    trackColor = cs.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }
        FilledTonalIconButton(
            onClick = onToggle,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = when (entity.status) {
                    DOWNLOAD_STATUS_DONE -> Icons.Filled.PlayArrow
                    DOWNLOAD_STATUS_PAUSED, DOWNLOAD_STATUS_FAILED -> Icons.Filled.Refresh
                    else -> Icons.Filled.Pause
                },
                contentDescription = when (entity.status) {
                    DOWNLOAD_STATUS_DONE -> s.downloads.read
                    DOWNLOAD_STATUS_PAUSED, DOWNLOAD_STATUS_FAILED -> s.downloads.resume
                    else -> s.downloads.pause
                },
            )
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Delete, contentDescription = s.common.delete)
        }
    }
}

@Composable
private fun DownloadGridCard(
    entity: DownloadEntity,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onReloadInfo: () -> Unit,
    onRemove: () -> Unit,
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val active = entity.status == DOWNLOAD_STATUS_RUNNING || entity.status == DOWNLOAD_STATUS_QUEUED
    val progressColor = when (entity.status) {
        DOWNLOAD_STATUS_FAILED -> cs.error
        DOWNLOAD_STATUS_PAUSED -> cs.secondary
        else -> cs.primary
    }
    Box(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cs.surfaceContainerLow)
                .combinedClickable(onClick = onClick, onLongClick = { menu = true })
                .padding(4.dp),
        ) {
            Box {
                GalleryThumb(
                    path = entity.thumbPath,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.70f)
                        .clip(RoundedCornerShape(20.dp)),
                    contentDescription = entity.title,
                )
                if (entity.totalPages > 0 && entity.status != DOWNLOAD_STATUS_DONE) {
                    WaveProgressBar(
                        progress = (entity.donePages.toFloat() / entity.totalPages).coerceIn(0f, 1f),
                        active = active,
                        height = 4.dp,
                        color = progressColor,
                        trackColor = cs.scrim.copy(alpha = 0.45f),
                        highlightColor = Color.White.copy(alpha = 0.4f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                    )
                }
                when (entity.status) {
                    DOWNLOAD_STATUS_DONE -> Surface(
                        shape = CircleShape,
                        color = cs.surface,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 10.dp).size(22.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.DownloadDone,
                                contentDescription = null,
                                tint = cs.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    DOWNLOAD_STATUS_FAILED -> Surface(
                        shape = CircleShape,
                        color = cs.surface,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 10.dp).size(22.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = cs.error,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                if (entity.isImported) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = cs.primaryContainer,
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                    ) {
                        Text(
                            text = s.downloads.imported,
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                if (entity.isMissingMetadata) {
                    Surface(
                        shape = CircleShape,
                        color = cs.surface.copy(alpha = 0.9f),
                        modifier = Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 10.dp).size(22.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.SyncProblem,
                                contentDescription = s.downloads.metadataMissing,
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
            Text(
                text = entity.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp, start = 6.dp, end = 6.dp),
            )
            Text(
                text = "${entity.donePages}/${entity.totalPages} · ${DownloadRepository.statusLabel(entity.status)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (entity.status == DOWNLOAD_STATUS_FAILED) cs.error else cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp, bottom = 6.dp),
            )
        }
        Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
            IconButton(
                onClick = { menu = true },
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(cs.surface.copy(alpha = 0.86f)),
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = s.moreActionsFor(entity.title),
                    modifier = Modifier.size(18.dp),
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(s.downloads.read) },
                    onClick = {
                        menu = false
                        onClick()
                    },
                )
                if (entity.status != DOWNLOAD_STATUS_DONE) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (entity.status == DOWNLOAD_STATUS_RUNNING ||
                                    entity.status == DOWNLOAD_STATUS_QUEUED
                                ) {
                                    s.downloads.pause
                                } else {
                                    s.downloads.resume
                                },
                            )
                        },
                        onClick = {
                            menu = false
                            onToggle()
                        },
                    )
                }
                if (entity.isMissingMetadata) {
                    DropdownMenuItem(
                        text = { Text(s.downloads.reloadInfo) },
                        onClick = {
                            menu = false
                            onReloadInfo()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(s.common.delete) },
                    onClick = {
                        menu = false
                        onRemove()
                    },
                )
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.1f MB".format(bytes / (1L shl 20).toDouble())
    bytes >= 1L shl 10 -> "%.0f KB".format(bytes / (1L shl 10).toDouble())
    else -> "$bytes B"
}
