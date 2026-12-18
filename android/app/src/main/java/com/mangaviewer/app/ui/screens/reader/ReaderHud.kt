package com.mangaviewer.app.ui.screens.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.ui.components.expressive.tabularNumbers

/** 阅读器永远是纯黑画布：这里放一组固定深色语义色，避免浅色主题下 HUD 变浅导致对比度漂移。 */
object ReaderColors {
    val Backdrop = Color.Black
    val HudContainer = Color(0xFF1C1B1F).copy(alpha = 0.84f)
    val HudBorder = Color.White.copy(alpha = 0.12f)
    val TextPrimary = Color.White
    val TextSecondary = Color.White.copy(alpha = 0.72f)
    val Track = Color.White.copy(alpha = 0.24f)
    val Accent = Color(0xFFD0BCFF)
    val OnAccent = Color(0xFF1C1B1F)
    val PagePill = Color.Black.copy(alpha = 0.35f)
    val Scrim = Color.Black
    val Bubble = Color(0xFFE6E0E9)
    val BubbleText = Color(0xFF1C1B1F)
    val Card = Color(0xFF2B2930)
    val Error = Color(0xFFFFB4AB)
}

/** 顶部悬浮胶囊：返回 + 标题（单行省略）+ 更多操作菜单。 */
@Composable
fun ReaderTopCapsule(
    title: String,
    isZoomed: Boolean,
    layoutLabel: String,
    onBack: () -> Unit,
    onZoomToggle: () -> Unit,
    onRefresh: () -> Unit,
    onSwitchLayout: () -> Unit,
    onOpenPagePanel: () -> Unit,
    onMenuExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    var menuOpen by remember { mutableStateOf(false) }
    fun setMenu(open: Boolean) {
        menuOpen = open
        onMenuExpandedChange(open)
    }

    Surface(
        shape = CircleShape,
        color = ReaderColors.HudContainer,
        border = BorderStroke(1.dp, ReaderColors.HudBorder),
        modifier = modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
            .height(56.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = s.common.back,
                    tint = ReaderColors.TextPrimary,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = ReaderColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            Box(contentAlignment = Alignment.Center) {
                IconButton(
                    onClick = { setMenu(!menuOpen) },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = s.reader.hudMore,
                        tint = ReaderColors.TextPrimary,
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { setMenu(false) },
                    shape = RoundedCornerShape(16.dp),
                ) {
                    DropdownMenuItem(
                        text = { Text(s.reader.refreshPage) },
                        leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                        onClick = {
                            setMenu(false)
                            onRefresh()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(s.reader.switchLayout)
                                Text(
                                    text = layoutLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        leadingIcon = { Icon(Icons.Filled.AspectRatio, contentDescription = null) },
                        onClick = {
                            setMenu(false)
                            onSwitchLayout()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(s.reader.jumpToPage) },
                        leadingIcon = { Icon(Icons.Filled.GridView, contentDescription = null) },
                        onClick = {
                            setMenu(false)
                            onOpenPagePanel()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isZoomed) s.reader.zoomOut else s.reader.zoomIn) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isZoomed) Icons.Filled.ZoomOut else Icons.Filled.ZoomIn,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            setMenu(false)
                            onZoomToggle()
                        },
                    )
                }
            }
        }
    }
}

/** 底部悬浮多行胶囊（32dp 圆角）：进度条 + 页码面板入口 + 快捷操作。 */
@Composable
fun ReaderBottomCapsule(
    currentPage: Int,
    totalPages: Int,
    reversed: Boolean,
    labelForPage: (Int) -> String,
    isZoomed: Boolean,
    onScrubStart: () -> Unit,
    onScrubEnd: (Int) -> Unit,
    onZoomToggle: () -> Unit,
    onRefresh: () -> Unit,
    onSwitchLayout: () -> Unit,
    onOpenPagePanel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = ReaderColors.HudContainer,
        border = BorderStroke(1.dp, ReaderColors.HudBorder),
        modifier = modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures(onTap = {}) },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ReaderScrubber(
                    currentPage = currentPage,
                    totalPages = totalPages,
                    reversed = reversed,
                    labelForPage = labelForPage,
                    onScrubStart = onScrubStart,
                    onScrubEnd = onScrubEnd,
                    modifier = Modifier.weight(1f),
                    trackColor = ReaderColors.Track,
                    fillColor = ReaderColors.Accent,
                    thumbColor = ReaderColors.Accent,
                    textColor = ReaderColors.TextPrimary,
                    bubbleColor = ReaderColors.Bubble,
                    bubbleTextColor = ReaderColors.BubbleText,
                )
                IconButton(
                    onClick = onOpenPagePanel,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.GridView,
                        contentDescription = s.reader.pagePanel,
                        tint = ReaderColors.TextPrimary,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(44.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isZoomed) {
                    Surface(
                        shape = CircleShape,
                        color = ReaderColors.Accent.copy(alpha = 0.18f),
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .clickable(onClick = onZoomToggle),
                    ) {
                        Text(
                            text = "2.5×",
                            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                            color = ReaderColors.Accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                HudActionButton(
                    icon = if (isZoomed) Icons.Filled.ZoomOut else Icons.Filled.ZoomIn,
                    contentDescription = if (isZoomed) s.reader.zoomOut else s.reader.zoomIn,
                    onClick = onZoomToggle,
                )
                HudActionButton(
                    icon = Icons.Filled.Refresh,
                    contentDescription = s.reader.refreshPage,
                    onClick = onRefresh,
                )
                HudActionButton(
                    icon = Icons.Filled.AspectRatio,
                    contentDescription = s.reader.switchLayout,
                    onClick = onSwitchLayout,
                )
            }
        }
    }
}

@Composable
private fun HudActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = ReaderColors.TextPrimary,
        )
    }
}

/** 隐藏态底部页码小胶囊：点击打开缩略图页码面板。 */
@Composable
fun ReaderPagePill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = ReaderColors.PagePill,
            border = BorderStroke(1.dp, ReaderColors.HudBorder),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                color = ReaderColors.TextPrimary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}
