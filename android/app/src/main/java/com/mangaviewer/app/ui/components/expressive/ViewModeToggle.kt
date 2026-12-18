package com.mangaviewer.app.ui.components.expressive

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mangaviewer.app.ui.theme.MangaMotion

/**
 * 列表 / 网格视图切换按钮：图标在 ViewList 与 GridView 之间弹性形变。
 *
 * @param isGrid 当前是否为网格模式（true 时按钮显示列表图标，表示「切到列表」）
 * @param contentDescription 目标模式的无障碍描述
 */
@Composable
fun ViewModeToggle(
    isGrid: Boolean,
    onToggle: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    IconButton(
        onClick = onToggle,
        modifier = modifier
            .size(48.dp)
            .pressScale(interaction, PressScale.Icon),
        interactionSource = interaction,
    ) {
        AnimatedContent(
            targetState = isGrid,
            transitionSpec = {
                (fadeIn(tween(160)) +
                    scaleIn(initialScale = 0.7f, animationSpec = MangaMotion.fastSpatial))
                    .togetherWith(fadeOut(tween(100)) + scaleOut(targetScale = 0.8f))
            },
            label = "viewModeIcon",
        ) { grid ->
            Icon(
                imageVector = if (grid) Icons.Filled.ViewList else Icons.Filled.GridView,
                contentDescription = contentDescription,
            )
        }
    }
}
