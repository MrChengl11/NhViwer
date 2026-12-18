package com.mangaviewer.app.ui.components.expressive

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mangaviewer.app.ui.theme.MangaMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * 下载 / 扫描 / 历史用进度条：
 * - progress == null：不确定进度，波形光带循环移动；
 * - active == true 且 progress != null：进度值用弹簧平滑追赶，填充内叠加流动正弦波；
 * - active == false：波形定格（暂停 / 失败 / 完成），完成态收敛为平滑实心条。
 *
 * Canvas 内读取动画 State，只触发重绘不触发重组；减少动效时相位固定为 0。
 */
@Composable
fun WaveProgressBar(
    progress: Float?,
    active: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    highlightColor: Color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f),
    contentDescription: String? = null,
) {
    val reduceMotion = rememberReduceMotion()
    val animatedProgress by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = if (reduceMotion) MangaMotion.fastEffects else MangaMotion.defaultEffects,
        label = "waveProgress",
    )
    val progressState = rememberUpdatedState(if (progress == null) null else animatedProgress)

    val phaseState: State<Float> = if (active && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "wavePhase")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavePhase",
        )
    } else {
        remember { mutableStateOf(0f) }
    }

    val semanticModifier = if (contentDescription != null) {
        Modifier.semantics {
            progressBarRangeInfo = if (progress == null) {
                ProgressBarRangeInfo.Indeterminate
            } else {
                ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
            }
            this.contentDescription = contentDescription
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(semanticModifier),
    ) {
        val h = size.height
        val w = size.width
        val radius = CornerRadius(h / 2f, h / 2f)
        // 轨道
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, 0f),
            size = Size(w, h),
            cornerRadius = radius,
        )

        val p = progressState.value
        val phase = phaseState.value
        if (p == null) {
            // 不确定进度：移动波形光带
            val segWidth = w * 0.32f
            val travel = if (active && !reduceMotion) {
                ((phase / (2f * PI).toFloat()) * (w + segWidth) - segWidth)
            } else {
                (w - segWidth) / 2f
            }
            clipPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, radius)) }) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(travel.coerceIn(-segWidth, w), 0f),
                    size = Size(segWidth, h),
                    cornerRadius = radius,
                )
                // 内部流动高光
                val highlight = Path().apply {
                    moveTo(travel.coerceIn(-segWidth, w), h / 2f)
                    var x = travel.coerceIn(-segWidth, w)
                    val endX = x + segWidth
                    while (x <= endX) {
                        val y = h / 2f + sin(x / (w.coerceAtLeast(1f) * 0.16f) * 2f * PI.toFloat() + phase) * h * 0.28f
                        lineTo(x, y)
                        x += 3f
                    }
                }
                drawPath(highlight, color = highlightColor, style = Stroke(width = h * 0.32f))
            }
            return@Canvas
        }

        if (p <= 0f) return@Canvas
        val filledWidth = (w * p).coerceIn(0f, w)
        val done = p >= 0.999f && !active
        val waveVisible = active && !done && !reduceMotion
        val amplitude = if (active && !done) h * 0.32f else 0f

        val fillPath = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, filledWidth, h, radius))
        }
        clipPath(fillPath) {
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, 0f),
                size = Size(filledWidth, h),
                cornerRadius = radius,
            )
            if (!done && (waveVisible || !reduceMotion)) {
                // 波形高光：不确定相位时用 0（定格弧线）
                val wavePhase = if (active && !reduceMotion) phase else 0f
                val wavelength = (w * 0.22f).coerceAtLeast(12f)
                val stroke = Stroke(width = h * 0.34f)
                val wave = Path().apply {
                    var x = 0f
                    var first = true
                    while (x <= filledWidth + 3f) {
                        val y = h / 2f + sin(x / wavelength * 2f * PI.toFloat() + wavePhase) * amplitude
                        if (first) {
                            moveTo(x, y)
                            first = false
                        } else {
                            lineTo(x, y)
                        }
                        x += 3f
                    }
                }
                drawPath(wave, color = highlightColor, style = stroke)
            }
            // 完成时给出一个柔和的端头高光
            if (done) {
                drawRoundRect(
                    color = highlightColor.copy(alpha = 0.35f),
                    topLeft = Offset((filledWidth - h * 1.6f).coerceAtLeast(0f), 0f),
                    size = Size(h * 1.6f, h),
                    cornerRadius = radius,
                )
            }
        }

        // 活动时在进度端头画一个亮点，强化「正在推进」
        if (waveVisible) {
            drawCircle(
                color = highlightColor.copy(alpha = 0.9f),
                radius = (h * 0.28f).coerceAtLeast(1f),
                center = Offset((filledWidth - h / 2f).coerceIn(0f, w), h / 2f),
            )
        }
        if (abs(amplitude) < 0.01f && !done && active) {
            // 极小振幅保护（高 DPI 下保持可见）
            drawRoundRect(
                color = highlightColor.copy(alpha = 0.25f),
                topLeft = Offset(0f, h * 0.25f),
                size = Size(filledWidth, h * 0.5f),
                cornerRadius = radius,
            )
        }
    }
}
