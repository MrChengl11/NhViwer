package com.mangaviewer.app.ui.screens.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.mangaviewer.app.i18n.LocalStrings
import com.mangaviewer.app.ui.components.expressive.tabularNumbers
import com.mangaviewer.app.ui.theme.MangaMotion
import kotlin.math.roundToInt

/**
 * 阅读器可拖拽进度条：
 * - 左侧等宽数字页码，右侧轨迹；按下/拖动出现气泡与放大拇指，跨页时震动反馈；
 * - 松手通过 onScrubEnd 交给调用方跳页（Pager/List 统一走 stepRef）；
 * - 支持 TalkBack setProgress 与进度语义；totalPages <= 1 时禁用。
 */
@Composable
fun ReaderScrubber(
    currentPage: Int,
    totalPages: Int,
    reversed: Boolean,
    labelForPage: (Int) -> String,
    onScrubStart: () -> Unit,
    onScrubEnd: (Int) -> Unit,
    modifier: Modifier = Modifier,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    fillColor: Color = MaterialTheme.colorScheme.primary,
    thumbColor: Color = MaterialTheme.colorScheme.primary,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    bubbleColor: Color = MaterialTheme.colorScheme.inverseSurface,
    bubbleTextColor: Color = MaterialTheme.colorScheme.inverseOnSurface,
) {
    val s = LocalStrings.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val lastIndex = (totalPages - 1).coerceAtLeast(1)
    val enabled = totalPages > 1
    val safeCurrent = currentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))

    var dragPage by remember { mutableStateOf<Int?>(null) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val dragging = dragPage != null
    val currentFraction = if (totalPages <= 1) 0f else safeCurrent.toFloat() / lastIndex
    val labelText = labelForPage(dragPage ?: safeCurrent)

    val thumbScale = animateFloatAsState(
        targetValue = if (dragging) 1f else 0.55f,
        animationSpec = MangaMotion.fastSpatial,
        label = "scrubThumb",
    )

    fun pageFromX(x: Float): Int {
        if (!enabled) return 0
        val visual = (x / trackWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val logical = if (reversed) 1f - visual else visual
        return (logical * lastIndex).roundToInt().coerceIn(0, totalPages - 1)
    }

    Row(
        modifier = modifier.height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = labelText,
            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
            color = textColor,
            maxLines = 1,
            modifier = Modifier
                .width(78.dp)
                .padding(start = 4.dp, end = 4.dp),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1).toFloat() }
                .semantics {
                    this.contentDescription = s.reader.progress
                    progressBarRangeInfo = ProgressBarRangeInfo(currentFraction, 0f..1f)
                    if (enabled) {
                        setProgress { target ->
                            val visual = target.coerceIn(0f, 1f)
                            val logical = if (reversed) 1f - visual else visual
                            val page = (logical * lastIndex).roundToInt().coerceIn(0, totalPages - 1)
                            onScrubEnd(page)
                            true
                        }
                    }
                }
                .pointerInput(totalPages, reversed) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        onScrubStart()
                        val startTarget = pageFromX(down.position.x)
                        var lastTarget = startTarget
                        var lastBubblePage = startTarget
                        dragPage = startTarget
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val target = pageFromX(change.position.x)
                                if (target != lastTarget) {
                                    lastTarget = target
                                    dragPage = target
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (target != lastBubblePage) {
                                    lastBubblePage = target
                                }
                                change.consume()
                            }
                        } finally {
                            dragPage = null
                            onScrubEnd(lastTarget)
                        }
                    }
                },
        ) {
            val trackHeight = if (dragging) 8.dp else 4.dp
            val cyFraction = 0.66f
            val bubbleWidthPx = with(density) { 72.dp.toPx() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val cy = size.height * cyFraction
                val trackH = trackHeight.toPx()
                val radius = CornerRadius(trackH / 2f, trackH / 2f)
                // 轨道
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(w, trackH),
                    cornerRadius = radius,
                )
                if (!enabled) return@Canvas
                val visualFraction = if (reversed) 1f - currentFraction else currentFraction
                val targetFraction = dragPage?.let { page ->
                    val f = page.toFloat() / lastIndex
                    if (reversed) 1f - f else f
                } ?: visualFraction
                val thumbX = (w * targetFraction).coerceIn(0f, w)
                // 已读进度
                val fillLeft = if (reversed) thumbX else 0f
                val fillWidth = if (reversed) (w - thumbX).coerceAtLeast(0f) else thumbX
                if (fillWidth > 0f) {
                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(fillLeft, cy - trackH / 2f),
                        size = Size(fillWidth, trackH),
                        cornerRadius = radius,
                    )
                }
                // 当前页刻度
                val currentVisual = if (reversed) 1f - currentFraction else currentFraction
                val curX = (w * currentVisual).coerceIn(0f, w)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset((curX - 1.dp.toPx()).coerceAtLeast(0f), cy - trackH * 0.9f),
                    size = Size(2.dp.toPx(), trackH * 1.8f),
                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                )
                // 拇指
                val thumbRadius = 10.dp.toPx() * thumbScale.value.coerceAtLeast(0.5f)
                if (dragging) {
                    drawCircle(
                        color = fillColor.copy(alpha = 0.22f),
                        radius = thumbRadius * 1.9f,
                        center = Offset(thumbX, cy),
                    )
                }
                drawCircle(
                    color = thumbColor,
                    radius = thumbRadius,
                    center = Offset(thumbX, cy),
                )
            }
            if (dragPage != null) {
                val page = dragPage ?: 0
                val f = page.toFloat() / lastIndex
                val visual = if (reversed) 1f - f else f
                val x = (trackWidthPx * visual - bubbleWidthPx / 2f)
                    .coerceIn(0f, (trackWidthPx - bubbleWidthPx).coerceAtLeast(0f))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bubbleColor,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(x.roundToInt(), 0) },
                ) {
                    Box(
                        modifier = Modifier.width(72.dp).padding(horizontal = 6.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = labelForPage(page),
                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                            color = bubbleTextColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
