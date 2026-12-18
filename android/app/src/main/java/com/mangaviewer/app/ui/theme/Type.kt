package com.mangaviewer.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle

/** M3 15 档基础字体；强调变体通过下方 extension（Emphasized 规则：字重 +、字距略收紧）提供。 */
val MangaTypography = Typography()

/** 页面 Hero 大标题（32/40, SemiBold）。 */
val Typography.headlineLargeExp: TextStyle
    get() = headlineLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = headlineLarge.letterSpacing * 0.85f)

val Typography.headlineMediumExp: TextStyle
    get() = headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = headlineMedium.letterSpacing * 0.88f)

val Typography.headlineSmallExp: TextStyle
    get() = headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = headlineSmall.letterSpacing * 0.9f)

val Typography.titleLargeExp: TextStyle
    get() = titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = titleLarge.letterSpacing * 0.9f)

val Typography.titleMediumExp: TextStyle
    get() = titleMedium.copy(fontWeight = FontWeight.SemiBold)

val Typography.labelLargeExp: TextStyle
    get() = labelLarge.copy(fontWeight = FontWeight.SemiBold)

val Typography.labelMediumExp: TextStyle
    get() = labelMedium.copy(fontWeight = FontWeight.SemiBold)

val Typography.labelSmallExp: TextStyle
    get() = labelSmall.copy(fontWeight = FontWeight.SemiBold)

val Typography.displayLargeExp: TextStyle
    get() = displayLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = displayLarge.letterSpacing * 0.85f)

val Typography.displayMediumExp: TextStyle
    get() = displayMedium.copy(fontWeight = FontWeight.SemiBold)

val Typography.displaySmallExp: TextStyle
    get() = displaySmall.copy(fontWeight = FontWeight.SemiBold)

val Typography.bodyLargeExp: TextStyle
    get() = bodyLarge.copy(fontWeight = FontWeight.Medium)

/** 等宽数字（页数、进度、计数）。 */
fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")

val DefaultLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)
