package com.mangaviewer.app.ui.screens.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.mangaviewer.app.ui.theme.MangaMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 阅读器缩放/平移状态：
 * - 双击以点击点为锚点缩放到 2.5x（defaultSpatial 弹簧），再次双击/单击还原；
 * - 双指缩放 1x..5x 跟手（snap），平移始终钳制在视口允许范围内，避免放大后拖出黑边空白；
 * - 所有动画数值只在 graphicsLayer 绘制阶段读取，页面主体不因每帧动画重组。
 */
@Stable
class ReaderTransformState(private val scope: CoroutineScope) {
    val zoom = Animatable(1f)
    val panX = Animatable(0f)
    val panY = Animatable(0f)

    var isZoomed by mutableStateOf(false)
        private set
    var animating by mutableStateOf(false)
        private set

    private var job: Job? = null
    private var generation = 0
    private var latestZoom = 1f
    private var latestPanX = 0f
    private var latestPanY = 0f

    private data class Snap(val zoom: Float, val panX: Float, val panY: Float)

    private val snapChannel = Channel<Snap>(Channel.CONFLATED)

    init {
        scope.launch {
            for (snap in snapChannel) {
                zoom.snapTo(snap.zoom)
                panX.snapTo(snap.panX)
                panY.snapTo(snap.panY)
            }
        }
    }

    private fun clampPan(panX: Float, panY: Float, zoom: Float, width: Float, height: Float): Pair<Float, Float> {
        val maxX = (width * (zoom - 1f) / 2f).coerceAtLeast(0f)
        val maxY = (height * (zoom - 1f) / 2f).coerceAtLeast(0f)
        return panX.coerceIn(-maxX, maxX) to panY.coerceIn(-maxY, maxY)
    }

    private fun animateTo(
        targetZoom: Float,
        targetPanX: Float,
        targetPanY: Float,
        targetZoomed: Boolean,
    ) {
        val gen = ++generation
        job?.cancel()
        latestZoom = targetZoom
        latestPanX = targetPanX
        latestPanY = targetPanY
        if (targetZoom > 1.001f) isZoomed = true
        animating = true
        job = scope.launch {
            try {
                launch { zoom.animateTo(targetZoom, MangaMotion.defaultSpatial) }
                launch { panX.animateTo(targetPanX, MangaMotion.defaultSpatial) }
                launch { panY.animateTo(targetPanY, MangaMotion.defaultSpatial) }
            } finally {
                if (gen == generation) {
                    animating = false
                    isZoomed = targetZoomed
                    latestZoom = targetZoom
                    latestPanX = targetPanX
                    latestPanY = targetPanY
                }
            }
        }
    }

    /** 双击：未放大时以 point 为锚点放大到 2.5x；已放大时弹簧还原。 */
    fun onDoubleTap(point: Offset, width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        if (isZoomed || abs(latestZoom - 1f) > 0.01f) {
            reset()
            return
        }
        val target = 2.5f
        val centerX = width / 2f
        val centerY = height / 2f
        val rawPanX = (centerX - point.x) * (target - 1f)
        val rawPanY = (centerY - point.y) * (target - 1f)
        val (clampedX, clampedY) = clampPan(rawPanX, rawPanY, target, width, height)
        animateTo(target, clampedX, clampedY, targetZoomed = true)
    }

    /** 放大态单击：弹簧还原。 */
    fun reset() {
        animateTo(1f, 0f, 0f, targetZoomed = false)
    }

    /** 双指缩放/平移跟手更新（snap，不经过弹簧，避免拖拽延迟）。 */
    fun onTransform(pan: Offset, zoomChange: Float, width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        val nextZoomRaw = (latestZoom * zoomChange).coerceIn(1f, 5f)
        val collapsing = nextZoomRaw <= 1.01f
        val nextZoom = if (collapsing) 1f else nextZoomRaw
        val maxX = (width * (nextZoom - 1f) / 2f).coerceAtLeast(0f)
        val maxY = (height * (nextZoom - 1f) / 2f).coerceAtLeast(0f)
        val nextPanX = if (collapsing) 0f else (latestPanX + pan.x).coerceIn(-maxX, maxX)
        val nextPanY = if (collapsing) 0f else (latestPanY + pan.y).coerceIn(-maxY, maxY)

        latestZoom = nextZoom
        latestPanX = nextPanX
        latestPanY = nextPanY
        // 手势接管，取消任何正在进行的弹簧动画
        generation++
        job?.cancel()
        animating = false
        isZoomed = !collapsing
        snapChannel.trySend(Snap(nextZoom, nextPanX, nextPanY))
    }
}
