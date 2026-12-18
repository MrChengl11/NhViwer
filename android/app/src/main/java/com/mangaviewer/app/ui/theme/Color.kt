package com.mangaviewer.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** 四套预设计种子色板（与 docs/ui-redesign/01 · preview.html 的 data-seed 一一对应）。 */
data class PalettePreset(
    val id: String,
    val labelZh: String,
    val labelEn: String,
    val seed: Long,
)

val PALETTE_PRESETS = listOf(
    PalettePreset("violet", "紫藤", "Wisteria", 0xFF6750A4),
    PalettePreset("sakura", "樱粉", "Sakura", 0xFFA6335D),
    PalettePreset("teal", "青瓷", "Teal", 0xFF006874),
    PalettePreset("sage", "抹茶", "Sage", 0xFF3A691E),
)

fun presetForSeed(seed: Long): PalettePreset =
    PALETTE_PRESETS.firstOrNull { it.seed == seed } ?: PALETTE_PRESETS.first()

/** 自定义语义扩展色（不随动态取色覆盖）。 */
@Immutable
data class ExtendedColors(
    val readerBackdrop: Color = Color.Black,
    val readerHudContainer: Color = Color(0xC7241F29),
    val readerPagePill: Color = Color(0x59000000),
    val readerScrim: Color = Color(0x8C000000),
    val imagePlaceholder: Color = Color(0xFFF7F2FA),
    val imageScrimStart: Color = Color.Transparent,
    val imageScrimEnd: Color = Color(0x73000000),
    val favoriteAccent: Color = Color(0xFF7D5260),
    val gateBackdrop: Color = Color(0xFFF3EDF7),
) {
    companion object {
        fun from(scheme: ColorScheme, dark: Boolean): ExtendedColors = ExtendedColors(
            readerBackdrop = Color.Black,
            readerHudContainer = scheme.surfaceContainerHigh.copy(alpha = 0.80f),
            readerPagePill = Color.Black.copy(alpha = 0.35f),
            readerScrim = Color.Black.copy(alpha = 0.55f),
            imagePlaceholder = if (dark) scheme.surfaceContainerLowest else scheme.surfaceContainerLow,
            imageScrimStart = Color.Transparent,
            imageScrimEnd = Color.Black.copy(alpha = 0.45f),
            favoriteAccent = scheme.tertiary,
            gateBackdrop = scheme.surface,
        )
    }
}

val LocalExtendedColors = staticCompositionLocalOf { ExtendedColors() }

object MangaColors {
    val extended: ExtendedColors
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalExtendedColors.current
}

// ---------- 种子色板生成（无外部依赖，按 01 §2.3 的 SchemeTonalSpot 结果手写校准） ----------

fun seededColorScheme(seed: Long, dark: Boolean): ColorScheme {
    val id = PALETTE_PRESETS.firstOrNull { it.seed == seed }?.id ?: "violet"
    return if (dark) darkSchemeFor(id) else lightSchemeFor(id)
}

private fun lightSchemeFor(id: String): ColorScheme = when (id) {
    "sakura" -> lightColorScheme(
        primary = c(0xFFA6335D), onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFFFFD9E2), onPrimaryContainer = c(0xFF3E001D),
        inversePrimary = c(0xFFFFB1C8),
        secondary = c(0xFF74565F), onSecondary = c(0xFFFFFFFF),
        secondaryContainer = c(0xFFF5DCE2), onSecondaryContainer = c(0xFF2B151C),
        tertiary = c(0xFF7C5635), onTertiary = c(0xFFFFFFFF),
        tertiaryContainer = c(0xFFFFDCBE), onTertiaryContainer = c(0xFF2E1500),
        background = c(0xFFFFF8F8), onBackground = c(0xFF201A1B),
        surface = c(0xFFFFF8F8), onSurface = c(0xFF201A1B),
        surfaceVariant = c(0xFFF2DDE1), onSurfaceVariant = c(0xFF514347),
        surfaceTint = c(0xFFA6335D),
        inverseSurface = c(0xFF362F30), inverseOnSurface = c(0xFFFBEEEF),
        error = c(0xFFB3261E), onError = c(0xFFFFFFFF),
        errorContainer = c(0xFFF9DEDC), onErrorContainer = c(0xFF410E0B),
        outline = c(0xFF837377), outlineVariant = c(0xFFD5C2C6),
        scrim = c(0xFF000000),
        surfaceBright = c(0xFFFFF8F8), surfaceDim = c(0xFFE7D6D9),
        surfaceContainerLowest = c(0xFFFFFFFF),
        surfaceContainerLow = c(0xFFFDF1F3),
        surfaceContainer = c(0xFFF7EBEE),
        surfaceContainerHigh = c(0xFFF1E5E8),
        surfaceContainerHighest = c(0xFFECE0E3),
    )
    "teal" -> lightColorScheme(
        primary = c(0xFF006874), onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFF9EEFFD), onPrimaryContainer = c(0xFF001F24),
        inversePrimary = c(0xFF4FD8EB),
        secondary = c(0xFF4A6267), onSecondary = c(0xFFFFFFFF),
        secondaryContainer = c(0xFFCDE7EC), onSecondaryContainer = c(0xFF051F23),
        tertiary = c(0xFF525E7D), onTertiary = c(0xFFFFFFFF),
        tertiaryContainer = c(0xFFDAE2FF), onTertiaryContainer = c(0xFF0E1B37),
        background = c(0xFFF5FAFB), onBackground = c(0xFF171D1E),
        surface = c(0xFFF5FAFB), onSurface = c(0xFF171D1E),
        surfaceVariant = c(0xFFDBE4E6), onSurfaceVariant = c(0xFF3F484A),
        surfaceTint = c(0xFF006874),
        inverseSurface = c(0xFF2B3133), inverseOnSurface = c(0xFFECF2F3),
        error = c(0xFFBA1A1A), onError = c(0xFFFFFFFF),
        errorContainer = c(0xFFFFDAD6), onErrorContainer = c(0xFF410002),
        outline = c(0xFF6F797A), outlineVariant = c(0xFFBFC8CA),
        scrim = c(0xFF000000),
        surfaceBright = c(0xFFF5FAFB), surfaceDim = c(0xFFD5DBDC),
        surfaceContainerLowest = c(0xFFFFFFFF),
        surfaceContainerLow = c(0xFFEFF5F6),
        surfaceContainer = c(0xFFE9EFF0),
        surfaceContainerHigh = c(0xFFE3E9EA),
        surfaceContainerHighest = c(0xFFDDE3E4),
    )
    "sage" -> lightColorScheme(
        primary = c(0xFF3A691E), onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFFBAF296), onPrimaryContainer = c(0xFF0B2000),
        inversePrimary = c(0xFF9FD57C),
        secondary = c(0xFF55624C), onSecondary = c(0xFFFFFFFF),
        secondaryContainer = c(0xFFD9E7CB), onSecondaryContainer = c(0xFF131F0D),
        tertiary = c(0xFF386666), onTertiary = c(0xFFFFFFFF),
        tertiaryContainer = c(0xFFBCEBEB), onTertiaryContainer = c(0xFF002020),
        background = c(0xFFF7FBF1), onBackground = c(0xFF191D16),
        surface = c(0xFFF7FBF1), onSurface = c(0xFF191D16),
        surfaceVariant = c(0xFFDFE4D7), onSurfaceVariant = c(0xFF43483F),
        surfaceTint = c(0xFF3A691E),
        inverseSurface = c(0xFF2D322A), inverseOnSurface = c(0xFFEFF2E8),
        error = c(0xFFBA1A1A), onError = c(0xFFFFFFFF),
        errorContainer = c(0xFFFFDAD6), onErrorContainer = c(0xFF410002),
        outline = c(0xFF74796E), outlineVariant = c(0xFFC3C8BC),
        scrim = c(0xFF000000),
        surfaceBright = c(0xFFF7FBF1), surfaceDim = c(0xFFD7DBD2),
        surfaceContainerLowest = c(0xFFFFFFFF),
        surfaceContainerLow = c(0xFFF1F5EB),
        surfaceContainer = c(0xFFECEFE5),
        surfaceContainerHigh = c(0xFFE6E9DF),
        surfaceContainerHighest = c(0xFFE0E4DA),
    )
    else -> lightColorScheme(
        primary = c(0xFF6750A4), onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFFEADDFF), onPrimaryContainer = c(0xFF21005D),
        inversePrimary = c(0xFFD0BCFF),
        secondary = c(0xFF625B71), onSecondary = c(0xFFFFFFFF),
        secondaryContainer = c(0xFFE8DEF8), onSecondaryContainer = c(0xFF1D192B),
        tertiary = c(0xFF7D5260), onTertiary = c(0xFFFFFFFF),
        tertiaryContainer = c(0xFFFFD8E4), onTertiaryContainer = c(0xFF31111D),
        background = c(0xFFFDF8FD), onBackground = c(0xFF1D1B20),
        surface = c(0xFFFDF8FD), onSurface = c(0xFF1D1B20),
        surfaceVariant = c(0xFFE7E0EC), onSurfaceVariant = c(0xFF49454F),
        surfaceTint = c(0xFF6750A4),
        inverseSurface = c(0xFF322F35), inverseOnSurface = c(0xFFF5EFF7),
        error = c(0xFFB3261E), onError = c(0xFFFFFFFF),
        errorContainer = c(0xFFF9DEDC), onErrorContainer = c(0xFF410E0B),
        outline = c(0xFF79747E), outlineVariant = c(0xFFCAC4D0),
        scrim = c(0xFF000000),
        surfaceBright = c(0xFFFEF7FF), surfaceDim = c(0xFFDED8E1),
        surfaceContainerLowest = c(0xFFFFFFFF),
        surfaceContainerLow = c(0xFFF7F2FA),
        surfaceContainer = c(0xFFF3EDF7),
        surfaceContainerHigh = c(0xFFECE6F0),
        surfaceContainerHighest = c(0xFFE6E0E9),
    )
}

private fun darkSchemeFor(id: String): ColorScheme = when (id) {
    "sakura" -> darkColorScheme(
        primary = c(0xFFFFB1C8), onPrimary = c(0xFF65002E),
        primaryContainer = c(0xFF871945), onPrimaryContainer = c(0xFFFFD9E2),
        inversePrimary = c(0xFFA6335D),
        secondary = c(0xFFE3BDC6), onSecondary = c(0xFF422931),
        secondaryContainer = c(0xFF5B3F47), onSecondaryContainer = c(0xFFFFD9E2),
        tertiary = c(0xFFEEBE93), onTertiary = c(0xFF472A0B),
        tertiaryContainer = c(0xFF613F20), onTertiaryContainer = c(0xFFFFDCBE),
        background = c(0xFF191114), onBackground = c(0xFFEFE0E2),
        surface = c(0xFF191114), onSurface = c(0xFFEFE0E2),
        surfaceVariant = c(0xFF514347), onSurfaceVariant = c(0xFFD5C2C6),
        surfaceTint = c(0xFFFFB1C8),
        inverseSurface = c(0xFFEFE0E2), inverseOnSurface = c(0xFF362F30),
        error = c(0xFFF2B8B5), onError = c(0xFF601410),
        errorContainer = c(0xFF8C1D18), onErrorContainer = c(0xFFF9DEDC),
        outline = c(0xFF9E8C90), outlineVariant = c(0xFF514347),
        scrim = c(0xFF000000),
        surfaceBright = c(0xFF3F3739), surfaceDim = c(0xFF191114),
        surfaceContainerLowest = c(0xFF140C0E),
        surfaceContainerLow = c(0xFF22191C),
        surfaceContainer = c(0xFF261D20),
        surfaceContainerHigh = c(0xFF31282B),
        surfaceContainerHighest = c(0xFF3C3236),
    )
    "teal" -> darkColorScheme(
        primary = c(0xFF4FD8EB), onPrimary = c(0xFF00363D),
        primaryContainer = c(0xFF004F58), onPrimaryContainer = c(0xFF9EEFFD),
        inversePrimary = c(0xFF006874),
        secondary = c(0xFFB2CBCF), onSecondary = c(0xFF1C3438),
        secondaryContainer = c(0xFF334B4F), onSecondaryContainer = c(0xFFCDE7EC),
        tertiary = c(0xFFBAC6EA), onTertiary = c(0xFF24304D),
        tertiaryContainer = c(0xFF3B4664), onTertiaryContainer = c(0xFFDAE2FF),
        background = c(0xFF0E1415), onBackground = c(0xFFDDE3E4),
        surface = c(0xFF0E1415), onSurface = c(0xFFDDE3E4),
        surfaceVariant = c(0xFF3F484A), onSurfaceVariant = c(0xFFBFC8CA),
        surfaceTint = c(0xFF4FD8EB),
        inverseSurface = c(0xFFDDE3E4), inverseOnSurface = c(0xFF2B3133),
        error = c(0xFFFFB4AB), onError = c(0xFF690005),
        errorContainer = c(0xFF93000A), onErrorContainer = c(0xFFFFDAD6),
        outline = c(0xFF899393), outlineVariant = c(0xFF3F484A),
        scrim = c(0xFF000000),
        surfaceBright = c(0xFF343B3C), surfaceDim = c(0xFF0E1415),
        surfaceContainerLowest = c(0xFF090F10),
        surfaceContainerLow = c(0xFF171D1E),
        surfaceContainer = c(0xFF1B2122),
        surfaceContainerHigh = c(0xFF252B2C),
        surfaceContainerHighest = c(0xFF303637),
    )
    "sage" -> darkColorScheme(
        primary = c(0xFF9FD57C), onPrimary = c(0xFF173800),
        primaryContainer = c(0xFF245105), onPrimaryContainer = c(0xFFBAF296),
        inversePrimary = c(0xFF3A691E),
        secondary = c(0xFFBDCBB0), onSecondary = c(0xFF283420),
        secondaryContainer = c(0xFF3E4A35), onSecondaryContainer = c(0xFFD9E7CB),
        tertiary = c(0xFFA0CFCF), onTertiary = c(0xFF033737),
        tertiaryContainer = c(0xFF1E4E4E), onTertiaryContainer = c(0xFFBCEBEB),
        background = c(0xFF11140E), onBackground = c(0xFFE1E4DA),
        surface = c(0xFF11140E), onSurface = c(0xFFE1E4DA),
        surfaceVariant = c(0xFF43483F), onSurfaceVariant = c(0xFFC3C8BC),
        surfaceTint = c(0xFF9FD57C),
        inverseSurface = c(0xFFE1E4DA), inverseOnSurface = c(0xFF2D322A),
        error = c(0xFFFFB4AB), onError = c(0xFF690005),
        errorContainer = c(0xFF93000A), onErrorContainer = c(0xFFFFDAD6),
        outline = c(0xFF8D9286), outlineVariant = c(0xFF43483F),
        scrim = c(0xFF000000),
        surfaceBright = c(0xFF363A33), surfaceDim = c(0xFF11140E),
        surfaceContainerLowest = c(0xFF0C0F09),
        surfaceContainerLow = c(0xFF191D16),
        surfaceContainer = c(0xFF1D211A),
        surfaceContainerHigh = c(0xFF282B24),
        surfaceContainerHighest = c(0xFF32362E),
    )
    else -> darkColorScheme(
        primary = c(0xFFD0BCFF), onPrimary = c(0xFF381E72),
        primaryContainer = c(0xFF4F378B), onPrimaryContainer = c(0xFFEADDFF),
        inversePrimary = c(0xFF6750A4),
        secondary = c(0xFFCCC2DC), onSecondary = c(0xFF332D41),
        secondaryContainer = c(0xFF4A4458), onSecondaryContainer = c(0xFFE8DEF8),
        tertiary = c(0xFFEFB8C8), onTertiary = c(0xFF492532),
        tertiaryContainer = c(0xFF633B48), onTertiaryContainer = c(0xFFFFD8E4),
        background = c(0xFF141218), onBackground = c(0xFFE6E0E9),
        surface = c(0xFF141218), onSurface = c(0xFFE6E0E9),
        surfaceVariant = c(0xFF49454F), onSurfaceVariant = c(0xFFCAC4D0),
        surfaceTint = c(0xFFD0BCFF),
        inverseSurface = c(0xFFE6E0E9), inverseOnSurface = c(0xFF322F35),
        error = c(0xFFF2B8B5), onError = c(0xFF601410),
        errorContainer = c(0xFF8C1D18), onErrorContainer = c(0xFFF9DEDC),
        outline = c(0xFF938F99), outlineVariant = c(0xFF49454F),
        scrim = c(0xFF000000),
        surfaceBright = c(0xFF3B383E), surfaceDim = c(0xFF141218),
        surfaceContainerLowest = c(0xFF0F0D13),
        surfaceContainerLow = c(0xFF1D1B20),
        surfaceContainer = c(0xFF211F26),
        surfaceContainerHigh = c(0xFF2B2930),
        surfaceContainerHighest = c(0xFF36343B),
    )
}

private fun c(argb: Long): Color = Color(argb.toInt())
