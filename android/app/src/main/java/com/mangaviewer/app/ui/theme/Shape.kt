package com.mangaviewer.app.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** 与 01 §4 对齐的圆角 / 形状 token。 */
object MangaShapes {
    val cardOuter = RoundedCornerShape(24.dp)
    val cardCover = RoundedCornerShape(20.dp)
    val groupContainer = RoundedCornerShape(24.dp)
    val groupRow = RoundedCornerShape(4.dp)
    val dialog = RoundedCornerShape(28.dp)
    val sheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val hudBottom = RoundedCornerShape(32.dp)
    val hudTop = RoundedCornerShape(32.dp)
    val capsule = CircleShape
    val small = RoundedCornerShape(8.dp)
    val medium = RoundedCornerShape(12.dp)
    val large = RoundedCornerShape(16.dp)
    val largeIncreased = RoundedCornerShape(20.dp)
}

/** 传给 MaterialTheme 的 Shapes（public 构造只有 5 档，其余走 MangaShapes 直接引用）。 */
val MangaMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
