package com.mangaviewer.app.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import com.mangaviewer.app.ui.theme.MangaMotion

/** 由 MangaRoot 的 SharedTransitionLayout 提供；页面内可 `LocalSharedTransitionScope.current` 取用。 */
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** 当前导航目标的 AnimatedVisibilityScope（用于 sharedElement/sharedBounds 的 animatedVisibilityScope 参数）。 */
val LocalNavAnimatedVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * 共享元素边界（01 §6）：`ScaleToBounds` + fastEffects 淡入淡出 + 与页面转场等长的
 * 200ms 定点 boundsTransform（见 [MangaMotion.sharedBoundsSpec]）。
 * 作用域缺失（如预览/独立渲染）时自动退化为原 Modifier，不产生额外开销。
 */
@Composable
fun Modifier.mangaSharedBounds(
    key: Any,
    contentScale: ContentScale = ContentScale.Crop,
): Modifier {
    val transitionScope = LocalSharedTransitionScope.current ?: return this
    val navScope = LocalNavAnimatedVisibilityScope.current ?: return this
    val base = this
    return with(transitionScope) {
        base.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = navScope,
            enter = fadeIn(MangaMotion.fastEffectsSpec()),
            exit = fadeOut(MangaMotion.fastEffectsSpec()),
            boundsTransform = { _, _ -> MangaMotion.sharedBoundsSpec<Rect>() },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                contentScale = contentScale,
                alignment = Alignment.Center,
            ),
        )
    }
}
