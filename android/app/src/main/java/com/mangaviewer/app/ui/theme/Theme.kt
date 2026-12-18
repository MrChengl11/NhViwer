package com.mangaviewer.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.mangaviewer.app.data.local.Settings

/**
 * Material 3 Expressive 主题：
 * - Android 12+ 且开启动态取色：系统壁纸色（Material You）；
 * - 否则使用 4 套预设种子色板（01 §2.3）的完整 ColorScheme；
 * - 完整 surfaceContainerLowest..Highest 层级、MangaShapes、MangaTypography 与扩展色。
 */
@Composable
fun MangaTheme(
    settings: Settings,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = if (settings.darkMode) true else systemDark
    val context = LocalContext.current
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme: ColorScheme = remember(
        settings.dynamicColor,
        settings.seedColor,
        darkTheme,
        supportsDynamic,
    ) {
        when {
            settings.dynamicColor && supportsDynamic ->
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            else -> seededColorScheme(settings.seedColor, darkTheme)
        }
    }
    val extended = remember(colorScheme, darkTheme) { ExtendedColors.from(colorScheme, darkTheme) }

    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = MangaMaterialShapes,
            typography = MangaTypography,
            content = content,
        )
    }
}
