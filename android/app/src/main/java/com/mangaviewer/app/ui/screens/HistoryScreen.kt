package com.mangaviewer.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mangaviewer.app.data.AppContainer
import com.mangaviewer.app.data.db.HistoryEntity
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.clearHistoryBody
import com.mangaviewer.app.i18n.historyProgress
import com.mangaviewer.app.ui.components.EmptyBox
import com.mangaviewer.app.ui.components.GalleryThumb
import com.mangaviewer.app.ui.components.expressive.EnterFromBottom
import com.mangaviewer.app.ui.components.expressive.WaveProgressBar
import com.mangaviewer.app.ui.components.expressive.pressScale
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private data class HistoryGroup(
    val key: String,
    val label: String,
    val items: List<HistoryEntity>,
)

private fun groupHistory(
    records: List<HistoryEntity>,
    todayLabel: String,
    yesterdayLabel: String,
    earlierLabel: String,
): List<HistoryGroup> {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val cal = Calendar.getInstance()
    val todayKey = fmt.format(cal.time)
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterdayKey = fmt.format(cal.time)
    val result = mutableListOf<HistoryGroup>()
    for (record in records) {
        val key = fmt.format(Date(record.updatedAt))
        val label = when (key) {
            todayKey -> todayLabel
            yesterdayKey -> yesterdayLabel
            else -> "$earlierLabel · $key"
        }
        val last = result.lastOrNull()
        if (last != null && last.key == key) {
            result[result.lastIndex] = last.copy(items = last.items + record)
        } else {
            result.add(HistoryGroup(key, label, listOf(record)))
        }
    }
    return result
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(container: AppContainer, navController: NavController) {
    val records by container.history.observeRecent(200).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val s = LocalStrings.current
    val snackbar = remember { SnackbarHostState() }
    var confirmClear by remember { mutableStateOf(false) }
    val groups = remember(records, s.language) {
        groupHistory(records, s.history.today, s.history.yesterday, s.history.earlier)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(s.history.title) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.common.back)
                    }
                },
                actions = {
                    AnimatedVisibility(
                        visible = records.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        TextButton(onClick = { confirmClear = true }) { Text(s.history.clear) }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (records.isEmpty()) {
                EmptyBox(s.history.empty, Modifier.fillMaxSize())
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    groups.forEach { group ->
                        item(key = "header-${group.key}") {
                            Text(
                                text = group.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 2.dp),
                            )
                        }
                        itemsIndexed(group.items, key = { _, record -> record.galleryId }) { index, record ->
                            EnterFromBottom(index = index) {
                                HistoryCard(
                                    record = record,
                                    timeText = fmt.format(Date(record.updatedAt)),
                                    onOpen = {
                                        navController.navigate(
                                            "reader/${record.galleryId}?page=${record.lastPage + 1}",
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(s.history.clearConfirmTitle) },
            text = { Text(s.clearHistoryBody(records.size)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        scope.launch {
                            container.history.clear()
                            snackbar.showSnackbar(s.history.cleared)
                        }
                    },
                ) {
                    Text(s.history.clear, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(s.common.cancel) }
            },
        )
    }
}

@Composable
private fun HistoryCard(
    record: HistoryEntity,
    timeText: String,
    onOpen: () -> Unit,
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(24.dp)
    val pageNumber = (record.lastPage + 1).coerceIn(1, record.numPages.coerceAtLeast(1))
    val fraction = (pageNumber.toFloat() / record.numPages.coerceAtLeast(1)).coerceIn(0f, 1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.97f)
            .clip(shape)
            .background(cs.surfaceContainerLow)
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onOpen,
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GalleryThumb(
            path = record.thumbPath,
            modifier = Modifier.size(width = 56.dp, height = 78.dp).clip(RoundedCornerShape(12.dp)),
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = record.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.heightIn(min = 6.dp))
            if (record.numPages > 0) {
                WaveProgressBar(
                    progress = fraction,
                    active = false,
                    height = 4.dp,
                    color = cs.primary,
                    trackColor = cs.surfaceVariant,
                )
                Spacer(Modifier.heightIn(min = 4.dp))
            }
            Text(
                text = s.historyProgress(pageNumber, record.numPages, timeText),
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FilledTonalButton(
            onClick = onOpen,
            shape = CircleShape,
            modifier = Modifier.heightIn(min = 40.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = s.history.resume,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}
