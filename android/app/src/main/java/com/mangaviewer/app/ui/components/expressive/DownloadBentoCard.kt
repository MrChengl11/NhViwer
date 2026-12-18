package com.mangaviewer.app.ui.components.expressive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mangaviewer.app.data.repo.ScanProgress
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.i18n.enriching
import com.mangaviewer.app.i18n.overviewTotal
import com.mangaviewer.app.i18n.pendingInfo

/**
 * 下载页顶部 Bento 概览卡：聚合主格 + 占用空间 / 待处理 两个小格。
 * 所有数值由 DownloadsScreen 按现有口径计算后传入，不改变任何仓库逻辑。
 */
@Composable
fun DownloadBentoCard(
    total: Int,
    shown: Int,
    active: Int,
    bytesText: String,
    doneCount: Int,
    failedCount: Int,
    pendingMetadata: Int,
    aggregateProgress: Float?,
    scan: ScanProgress?,
    filterActive: Boolean,
    canPause: Boolean,
    canResume: Boolean,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onIssuesClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val hasIssues = failedCount > 0 || pendingMetadata > 0

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(8.dp)) {
            val wide = maxWidth >= 600.dp
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroTile(
                        active = active,
                        total = total,
                        shown = shown,
                        aggregateProgress = aggregateProgress,
                        scan = scan,
                        canPause = canPause,
                        canResume = canResume,
                        onPauseAll = onPauseAll,
                        onResumeAll = onResumeAll,
                        modifier = Modifier.weight(1.35f),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StorageTile(
                            bytesText = bytesText,
                            shown = shown,
                            total = total,
                            filterActive = filterActive,
                        )
                        IssuesTile(
                        doneCount = doneCount,
                            failedCount = failedCount,
                            pendingMetadata = pendingMetadata,
                            hasIssues = hasIssues,
                            onClick = onIssuesClick,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroTile(
                        active = active,
                        total = total,
                        shown = shown,
                        aggregateProgress = aggregateProgress,
                        scan = scan,
                        canPause = canPause,
                        canResume = canResume,
                        onPauseAll = onPauseAll,
                        onResumeAll = onResumeAll,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StorageTile(
                            bytesText = bytesText,
                            shown = shown,
                            total = total,
                            filterActive = filterActive,
                            modifier = Modifier.weight(1f),
                        )
                        IssuesTile(
                        doneCount = doneCount,
                            failedCount = failedCount,
                            pendingMetadata = pendingMetadata,
                            hasIssues = hasIssues,
                            onClick = onIssuesClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroTile(
    active: Int,
    total: Int,
    shown: Int,
    aggregateProgress: Float?,
    scan: ScanProgress?,
    canPause: Boolean,
    canResume: Boolean,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val activeTone = active > 0
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (activeTone) cs.primaryContainer else cs.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = s.downloads.overviewActive,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (activeTone) cs.onPrimaryContainer else cs.onSurfaceVariant,
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = active.toString(),
                            style = MaterialTheme.typography.displaySmall.tabularNumbers(),
                            fontWeight = FontWeight.SemiBold,
                            color = if (activeTone) cs.onPrimaryContainer else cs.onSurface,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = s.overviewTotal(total),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeTone) cs.onPrimaryContainer.copy(alpha = 0.78f) else cs.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    if (shown != total) {
                        Text(
                            text = "$shown / $total",
                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                            color = if (activeTone) cs.onPrimaryContainer.copy(alpha = 0.78f) else cs.onSurfaceVariant,
                        )
                    }
                }
                aggregateProgress?.let { p ->
                    Surface(
                        shape = CircleShape,
                        color = if (activeTone) cs.surface.copy(alpha = 0.55f) else cs.surfaceContainerHighest,
                    ) {
                        Text(
                            text = "${(p * 100f).toInt().coerceIn(0, 100)}%",
                            style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                            fontWeight = FontWeight.SemiBold,
                            color = if (activeTone) cs.onPrimaryContainer else cs.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            WaveProgressBar(
                progress = aggregateProgress,
                active = active > 0,
                height = 8.dp,
                color = if (activeTone) cs.primary else cs.onSurfaceVariant,
                trackColor = if (activeTone) cs.onPrimaryContainer.copy(alpha = 0.14f) else cs.surfaceVariant,
                highlightColor = if (activeTone) cs.onPrimary.copy(alpha = 0.35f) else cs.surface.copy(alpha = 0.4f),
                contentDescription = s.downloads.overviewAggregate,
            )
            if (canPause || canResume) {
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = { if (canPause) onPauseAll() else onResumeAll() },
                    shape = CircleShape,
                    modifier = Modifier.height(36.dp),
                ) {
                    Icon(
                        imageVector = if (canPause) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (canPause) s.downloads.pauseAll else s.downloads.resumeAll,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            if (scan != null && scan.running) {
                Spacer(Modifier.height(10.dp))
                val scanProgress = if (scan.total > 0) {
                    (scan.processed.toFloat() / scan.total).coerceIn(0f, 1f)
                } else {
                    null
                }
                Text(
                    text = if (scan.enriching) {
                        s.enriching(scan.processed, scan.total)
                    } else {
                        s.downloads.scanning
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activeTone) cs.onPrimaryContainer else cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                WaveProgressBar(
                    progress = scanProgress,
                    active = true,
                    height = 6.dp,
                    color = if (activeTone) cs.primary else cs.primary,
                    trackColor = cs.onPrimaryContainer.copy(alpha = 0.14f),
                    highlightColor = cs.onPrimary.copy(alpha = 0.35f),
                    contentDescription = s.downloads.scanning,
                )
            }
        }
    }
}

@Composable
private fun StorageTile(
    bytesText: String,
    shown: Int,
    total: Int,
    filterActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceContainerHigh,
        modifier = modifier.heightIn(min = 88.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (filterActive) s.downloads.overviewStorageFiltered else s.downloads.overviewStorage,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = bytesText,
                style = MaterialTheme.typography.titleLarge.tabularNumbers(),
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 1,
            )
            if (filterActive && shown != total) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$shown / $total",
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun IssuesTile(
    doneCount: Int,
    failedCount: Int,
    pendingMetadata: Int,
    hasIssues: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val clickModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        shape = shape,
        color = if (hasIssues) cs.errorContainer else cs.surfaceContainerHigh,
        modifier = modifier.heightIn(min = 88.dp).then(clickModifier),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (hasIssues) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (hasIssues) cs.onErrorContainer else cs.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (hasIssues) s.downloads.overviewIssues else s.downloads.overviewCompleted,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasIssues) cs.onErrorContainer else cs.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            val primaryValue = if (hasIssues) failedCount + pendingMetadata else doneCount
            Text(
                text = primaryValue.toString(),
                style = MaterialTheme.typography.titleLarge.tabularNumbers(),
                fontWeight = FontWeight.SemiBold,
                color = if (hasIssues) cs.onErrorContainer else cs.onSurface,
                maxLines = 1,
            )
            val supporting = buildString {
                if (hasIssues) {
                    if (failedCount > 0) append(s.downloads.filterFailed).append(" ").append(failedCount)
                    if (pendingMetadata > 0) {
                        if (isNotEmpty()) append(" · ")
                        append(s.pendingInfo(pendingMetadata))
                    }
                } else {
                    append(s.downloads.overviewCompleted).append(" ").append(doneCount)
                }
            }
            if (supporting.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasIssues) cs.onErrorContainer.copy(alpha = 0.82f) else cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (pendingMetadata > 0 && onClick != null) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.SyncProblem,
                        contentDescription = null,
                        tint = cs.onErrorContainer,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = s.downloads.fillInfo,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onErrorContainer,
                    )
                }
            }
        }
    }
}
