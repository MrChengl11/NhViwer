package com.mangaviewer.app.ui.components.expressive

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.tween
import com.mangaviewer.app.ui.theme.MangaMotion

/**
 * 统一的「减少动效」判断：系统动画缩放为 0 或动画器被禁用时返回 true。
 * 读一次即可，无需订阅系统设置变化（页面重建时会重新读取）。
 */
@Composable
fun rememberReduceMotion(): Boolean = remember { !ValueAnimator.areAnimatorsEnabled() }

/** 按压弹簧缩放：0.97f 卡片、0.96f FAB、0.94f 图标按钮。在绘制阶段读取动画值，避免页面重组。 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = MangaMotion.fastSpatial,
        label = "pressScale",
    )
    return this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * 列表项进入动效：fade + 上移，最多 6 项 stagger、每项 20ms（与 01/02/03 文档一致）。
 *
 * [animate] 传 false 时不创建 AnimatedVisibility/入场状态，直接渲染内容：
 * 供页面用可保存的「已播放条目」集合在返回/切回 Tab 时跳过重播，避免首帧内容被延后一帧再整屏渐入。
 */
@Composable
fun EnterFromBottom(
    index: Int,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (!animate) {
        Box(modifier) { content() }
        return
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(durationMillis = 200, delayMillis = index.coerceAtMost(6) * 20)) +
            slideInVertically(animationSpec = MangaMotion.defaultSpatialOffset) { it / 12 },
    ) {
        content()
    }
}

/** 让文本使用等宽数字（tnum），页码/进度/计数不跳动。 */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")

/** 图片加载完成时的轻微淡入。 */
@Composable
fun Modifier.loadFade(visible: Boolean): Modifier {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = MangaMotion.defaultEffects,
        label = "imageFade",
    )
    return this.alpha(alpha)
}

/** 弹簧缩放常量占位：0.94f 图标按钮、0.96f FAB、0.97f 卡片。 */
object PressScale {
    const val Icon = 0.94f
    const val Fab = 0.96f
    const val Card = 0.97f
    val Gap = 2.dp
}
