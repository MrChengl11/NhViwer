package com.mangaviewer.app.ui.theme

import android.content.Context
import android.provider.Settings as AndroidSettings
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset

/**
 * M3 Expressive Spring 物理 Token（与 01 §5.2 一致）。
 * Spatial：位置/尺寸/缩放/形变（允许轻微过冲）；Effects：颜色/透明度/遮罩（不过冲）。
 *
 * 常用属性为 Float 弹簧（animateFloatAsState / animateColorAsState 等通用）；
 * 需要位移（IntOffset）时使用 `*Offset` 变体。
 */
object MangaMotion {
    // Spatial
    val fastSpatial: SpringSpec<Float> = spring(dampingRatio = 0.6f, stiffness = 800f)
    val defaultSpatial: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 380f)
    val slowSpatial: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 200f)

    // Effects
    val fastEffects: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 3800f)
    val defaultEffects: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 1600f)
    val slowEffects: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 200f)

    // 位移（IntOffset）变体，用于 slideInVertically / slideOutVertically 等
    val fastSpatialOffset: SpringSpec<IntOffset> = spring(dampingRatio = 0.6f, stiffness = 800f)
    val defaultSpatialOffset: SpringSpec<IntOffset> = spring(dampingRatio = 0.8f, stiffness = 380f)
    val slowSpatialOffset: SpringSpec<IntOffset> = spring(dampingRatio = 0.8f, stiffness = 200f)
    val fastEffectsOffset: SpringSpec<IntOffset> = spring(dampingRatio = 0.8f, stiffness = 3800f)
    val defaultEffectsOffset: SpringSpec<IntOffset> = spring(dampingRatio = 0.8f, stiffness = 1600f)

    // 泛型构造（Dp / Int size / 自定义 TwoWayConverter）
    fun <T> fastSpatialSpec(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 800f)
    fun <T> defaultSpatialSpec(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 380f)
    fun <T> slowSpatialSpec(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 200f)
    fun <T> fastEffectsSpec(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 3800f)
    fun <T> defaultEffectsSpec(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 1600f)
    fun <T> slowEffectsSpec(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 200f)

    /** 系统关闭动画（开发者选项 / 无障碍 Reduce Motion）时返回 true。 */
    fun reduceMotion(context: Context): Boolean = runCatching {
        AndroidSettings.Global.getFloat(
            context.contentResolver,
            AndroidSettings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)
}

@Composable
@ReadOnlyComposable
fun rememberReduceMotion(): Boolean = MangaMotion.reduceMotion(LocalContext.current)
