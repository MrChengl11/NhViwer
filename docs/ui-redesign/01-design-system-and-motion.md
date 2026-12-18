# 01 · Material 3 Expressive 视觉与动效设计系统规范

> 适用范围：`manga-app/android`（`compileSdk = 37` / `targetSdk = 37`，Compose BOM `2026.09.00`）。
> 本文只定义**设计系统与 Token 规范**，不修改任何现有 Kotlin / XML 源码；文中的 Kotlin 片段均为后续落地（Phase 1）时的参考实现，命名与现有 `Theme.kt`、`MangaRoot.kt`、`Common.kt` 对齐。
>
> 配套文档：`00-overview-and-roadmap.md`（总览与路线图）、`02-browse-detail-search.md`（浏览/详情/搜索）、`03-reader-library-settings.md`（阅读器/资料库/设置）。

---

## 0. 现状基线与问题清单

| 文件 | 现状 | 本规范的处理 |
| --- | --- | --- |
| `ui/theme/Theme.kt` | 仅 `seededLight/seededDark` 手写少数色槽（`primary*`、`secondaryContainer*`、`surface`、`background`），其余退回 `lightColorScheme()` 默认紫色基准，导致「种子色偏了、容器层级还是紫的」；`val dark = ...` 为无用变量；`lighten()` 用简单混白近似，浅色/深色不守恒；无 `Typography`、`Shapes`、`MotionScheme` | 定义完整角色表 + 固定 `surfaceContainer*` 层级 + 多套种子调色板生成规则；引入 `MangaTypography` / `MangaShapes` / `MangaMotion`；保留 `MangaTheme(settings, content)` 对外签名不变 |
| `ui/MangaRoot.kt` | 原生不透明 `NavigationBar`；`Scaffold(padding)` 统一约束所有路由（阅读器同样被内边距挤压）；`NavHost` 无转场、无 `SharedTransitionLayout`；未接预测性返回 | 引入 `SharedTransitionLayout`（Phase 2）；边到边悬浮胶囊导航栏（仅 5 个一级 Tab 显示）；全屏路由（`reader`）脱离底栏与系统栏 padding；预测性返回统一处理 |
| `ui/components/Common.kt` | `GalleryCard` 圆角 16/12dp、无背景容器、无按压动效、收藏仅 `10.dp` 圆点、选中蒙层硬切；`LoadingBox`/`ErrorBox`/`EmptyBox` 为默认居中样式 | 卡片容器/封面走同心圆角（24/20dp），按压缩放 `0.97f` 弹性，收藏角标改为带容器的徽章；加载用 Expressive 形态动效；空/错状态接入 `EmptyState` 视觉语言 |
| `MainActivity.kt` | 已 `enableEdgeToEdge()`，但 `themes.xml` 仍为普通 `Material.Light.NoActionBar`，未处理透明系统栏图标明暗、IME insets | 明确边到边方案：透明系统栏 + `SystemBarStyle.auto` + `WindowInsets` 分层消费 + `imePadding()` |
| `data/local/SettingsRepository.kt` | 已有 `darkMode`、`dynamicColor`（默认开）、`seedColor`（默认 `0xFF6750A4`） | 新增「种子调色板预设」仍复用 `seedColor: Long` 字段（无需改 DataStore schema/数据库） |

版本基线说明：Compose BOM `2026.09.00` 下的 `material3` 已包含 M3 Expressive 组件（`MaterialExpressiveTheme`、`MotionScheme`、`MaterialShapes`、Expressive `Typography`、`ButtonGroup`/`FloatingToolbar`/`LoadingIndicator` 等），`compose-animation` 已包含 `SharedTransitionLayout`；部分 API 仍需 `@OptIn(ExperimentalMaterial3ExpressiveApi::class)` 或 `@OptIn(ExperimentalSharedTransitionApi::class)`。落地时如遇具体版本符号差异，以编译期提示为准，Token 数值与层级原则不变。

---

## 1. 设计原则（Material 3 Expressive 语境）

面向一个「画廊浏览 + 深夜阅读」的工具型应用，Expressive 不等于花哨，而是四条可检验的原则：

1. **情感先于装饰（Emotion first）**：色彩与形态承担情绪——樱粉的活泼、青瓷的沉静、石墨的克制；动效带一点物理回弹，让点击「有回应」。
2. **焦点清晰（Focus）**：每个页面只有一个主焦点（首页搜索胶囊、详情页 Hero 封面、阅读器页面），其余元素降级到 `surfaceContainerLow/High` 层级。
3. **形态表达状态（Shape tells state）**：选中/按下/加载通过圆角、形变与指示器胶囊表达，而不是靠堆叠边框和阴影。
4. **内容让位于阅读（Reading is sacred）**：进入阅读器后，系统 UI 全部隐身：纯黑底、悬浮胶囊 HUD、半透明控件可淡出；任何动效都不得干扰翻页与缩放手势。

---

## 2. 色彩系统（Color Scheme）

### 2.1 完整角色色槽表

以 `ColorScheme` 全角色为准，全部由种子色（或动态壁纸）生成，**禁止在页面中硬编码色值**（除阅读器/遮罩等语义扩展见 2.6）。

#### 核心与容器

| 角色 | 浅色语义 | 深色语义 | 应用内典型用途 |
| --- | --- | --- | --- |
| `primary` | 品牌主色 | 提亮主色 | 主按钮、选中 Tab 指示器前景、链接、进度条 |
| `onPrimary` | 主色上的文字/图标 | 同上 | 主按钮文字 |
| `primaryContainer` | 主色柔容器 | 深主色容器 | Chip 选中态、徽章底、推荐标题底 |
| `onPrimaryContainer` | 容器上的文字/图标 | 同上 | 上述元素内容 |
| `secondary` / `onSecondary` | 辅助强调 | 同上 | 次级按钮、排序/视图切换激活 |
| `secondaryContainer` / `onSecondaryContainer` | 辅助容器 | 同上 | 搜索胶囊底、导航选中指示器、分段控件激活底 |
| `tertiary` / `onTertiary` | 第三强调色（与主色互补品牌色） | 同上 | 评分、下载中、收藏高亮、次要状态点 |
| `tertiaryContainer` / `onTertiaryContainer` | 第三容器 | 同上 | 下载进度底、收藏夹标签、Tag Chip 分组 |
| `error` / `onError` | 错误 | 同上 | 错误文案、删除操作、重试按钮 |
| `errorContainer` / `onErrorContainer` | 错误容器 | 同上 | ErrorBox 底、失败提示条 |
| `surface` | 默认页面底色 | 同上 | Scaffold 主背景（推荐与 `surfaceContainerLowest` 区分使用） |
| `onSurface` | 正文 | 同上 | 标题与正文 |
| `onSurfaceVariant` | 次要文字 | 同上 | 元数据、辅助说明、未选中图标 |
| `surfaceVariant` / `onSurfaceVariant` | 旧式低层容器（保留兼容） | 同上 | 压缩图占位底（`GalleryThumb`） |
| `surfaceDim` | 低亮度 surface | — | 浮层出现时被压暗的背景 |
| `surfaceBright` | 高亮度 surface | — | 高对比面板、底部配置区 |
| `outline` | 强轮廓 | 同上 | 输入框描边、小按钮边框、分隔焦点 |
| `outlineVariant` | 弱轮廓 | 同上 | 列表分隔线、卡片描边、悬浮栏细边 |
| `scrim` | 遮罩 | 同上 | ModalBottomSheet/Dialog 背景、阅读器蒙层底 |
| `inverseSurface` / `inverseOnSurface` | 反色提示条（Snackbar） | 同上 | Snackbar、Toast 式提示 |
| `inversePrimary` | 反色上的主色 | 同上 | Snackbar 动作按钮 |

#### surfaceContainer 海拔层级（M3 的核心：用色调而非阴影表达高度）

| 色槽 | 相对色调（浅色 / 深色） | 层级定位 | 本应用映射 |
| --- | --- | --- | --- |
| `surfaceContainerLowest` | 最低（近白 / 近黑 `#0B0A0D` 级） | 负一层，嵌入内容 | 阅读器周边留白、图片占位内凹区、骨架屏底色、列表间隙 |
| `surfaceContainerLow` | 低（`#F7F2FA` 级 / `#1D1B20` 级） | 一级卡片 | **画廊/收藏/下载卡片**、设置分组卡片、评论卡片 |
| `surfaceContainer` | 中（`#F3EDF7` 级 / `#211F26` 级） | 默认容器/悬浮控件 | 悬浮导航栏、搜索胶囊（未聚焦）、Toolbar 背景、Chip 底 |
| `surfaceContainerHigh` | 高（`#ECE6F0` 级 / `#2B2930` 级） | 二级悬浮、嵌套卡片 | 卡片内嵌信息条（下载进度行）、底部 Sheet 拖动区、对话框 |
| `surfaceContainerHighest` | 最高（`#E6E0E9` 级 / `#36343B` 级） | 最高层（停留界面） | 底部 Sheet 内容区、读者 HUD 胶囊、Dialog 主体、输入框聚焦底、Snackbar 底 |

> **层级使用规则（必须遵守）**
> 1. 同一屏最多同时出现 **3 个相邻层级**；不允许 `Lowest` 上直接叠 `Highest` 造成跳级（除非是模态浮层）。
> 2. Surface 层级只承担「容器归属」；可点击性靠 ripple + 按压弹簧 + 前景色表达，不靠阴影堆叠。
> 3. 模态浮层（Sheet/Dialog/NavBar）：容器用 `surfaceContainerHigh/Highest`，背后内容不加阴影，可叠 8%~12% `scrim`。
> 4. 分隔优先用 `outlineVariant`（alpha 0.5~1.0）或 4~8dp 背景间距（露出 `surfaceContainerLowest`），**禁止** `HorizontalDivider` 默认粗黑线贯穿内容。
> 5. 浅色主题页面底色：`surface`（或 `surfaceContainerLowest` 作为列表底 + `Low` 卡片）；深色主题统一 `surface`/`surfaceContainerLowest` 作底，卡片 `Low`，浮层 `High`。

#### 标题/正文对比度要求
- 正文：`onSurface` 对 `surface` ≥ 4.5:1；辅助文字 `onSurfaceVariant` ≥ 4.5:1。
- 禁用态：`onSurface` 38%，`surfaceVariant` 容器上 `onSurfaceVariant` 38%。
- 所有角色由 `material-color-utilities` 的 tone 保证对比度（默认对比度等级 0；设置页可选「高对比度」映射 `contrastLevel = 0.5f / 1.0f`）。

### 2.2 Dynamic Color（Material You）接入

```kotlin
object MangaColorScheme {
    fun resolve(context: Context, settings: Settings, dark: Boolean): ColorScheme {
        val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        return when {
            settings.dynamicColor && supportsDynamic ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            else -> SeededPalettes.scheme(settings.seedColor, dark)
        }
    }
}
```

| 规则 | 说明 |
| --- | --- |
| 优先级 | `dynamicColor = true` 且 API ≥ 31 → 动态取色；否则回落到用户选中的 Seed 调色板 |
| 深色判定 | `val darkTheme = if (settings.darkMode) true else isSystemInDarkTheme()`（删除现 `Theme.kt` 中冗余且易误读的 `val dark`） |
| 一致性 | 动态取色同样自动填充全部 `surfaceContainer*`、`outline*`、`tertiary*`，页面代码零分支 |
| 系统对比度 | Android 15+ 可读取 `Settings.Global` 对比度/系统 `UiModeManager` 建议：若开启高对比度，使用 `ColorScheme.withContrast(0.5f)` 或动态 scheme 的 `contrastLevel` 重载（API 34+ 的 `dynamic*ColorScheme(context, contrastLevel)`） |
| 预览与自检 | 设置页的调色板选择器在 `dynamicColor` 开启时显示「跟随系统壁纸」状态并隐藏具体种子选中态；关闭后恢复种子列表 |
| 降级 | API < 31 不显示动态取色 Switch（或置灰并提示「Android 12 及以上可用」） |

### 2.3 多套 Seeded 调色板

不引入新依赖的前提下，用 `material-color-utilities` 规则（`SchemeTonalSpot` 为默认风格，可选 `SchemeExpressive` 作为「活力」变体）由单个 `seedColor: Long` 生成完整 `ColorScheme`。浅色取 tone 40（`primary`）/90（`*Container`）/10（`on*Container`），深色取 tone 80/30/90/20；中性色由同种子低彩度 tonal palette 生成，`surfaceContainerLowest..Highest` 依次取 tone 100/96/94/92/90（深色 4/6/10/12/17/22/24/30）区间，**从而保证种子色变化时表面层级不再偏紫**。

#### 预设种子表（写入 `SettingsScreen` 的调色板选择器，值写入现有 `seedColor` 字段）

| 名称（中 / EN） | id（同 `preview.html` 的 `data-seed`） | 种子色 | 气质与适用 | 浅色 `primary` | 浅色 `primaryContainer` | 深色 `primary` | 深色 `primaryContainer` |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 紫藤 · Wisteria（默认，同 Web 版） | `violet` | `#6750A4` | 经典 M3，中性百搭 | `#6750A4` | `#EADDFF` | `#D0BCFF` | `#4F378B` |
| 樱粉 · Sakura | `sakura` | `#A6335D` | 活泼、情感化，适合收藏/社区氛围 | `#A6335D` | `#FFD9E2` | `#FFB1C8` | `#871945` |
| 青瓷 · Teal | `teal` | `#006874` | 沉静护眼，夜间阅读友好 | `#006874` | `#9EEFFD` | `#4FD8EB` | `#004F58` |
| 抹茶 · Sage | `sage` | `#3A691E` | 清新自然，低饱和耐看 | `#3A691E` | `#BAF296` | `#9FD57C` | `#245105` |

> 上表 4 套与 `preview.html` 的 4 组 CSS 变量（`data-seed="violet|sakura|teal|sage"`）逐值一致，为 `SchemeTonalSpot` 计算结果；`secondaryContainer` / `tertiary` / `surface` 及 `surfaceContainer*` 同表以原型中的值作为评审基准，落地时以运行时 `SchemeTonalSpot` 生成结果为准（偏差应 ≤2%）。后续如要新增预设，需同时更新 `PALETTE_PRESETS`、本表与 `preview.html` 的 CSS 变量后再评审，避免文档/原型/设置页三套色板漂移。

```kotlin
// 参考实现：字符串种子 → 完整 ColorScheme（落地时用 material-color-utilities）
// light: primary = tone40, onPrimary = tone100, primaryContainer = tone90, onPrimaryContainer = tone10
// dark : primary = tone80, onPrimary = tone20, primaryContainer = tone30, onPrimaryContainer = tone90
fun seededScheme(seed: Long, dark: Boolean, style: SchemeStyle = SchemeStyle.TonalSpot): ColorScheme
```

```kotlin
data class PalettePreset(
    val id: String,
    val labelZh: String,
    val labelEn: String,
    val seed: Long,
    val style: SchemeStyle = SchemeStyle.TonalSpot,
)

// id 与 preview.html 的 data-seed 一一对应
val PALETTE_PRESETS = listOf(
    PalettePreset("violet", "紫藤", "Wisteria", 0xFF6750A4),
    PalettePreset("sakura", "樱粉", "Sakura",   0xFFA6335D),
    PalettePreset("teal",   "青瓷", "Teal",     0xFF006874),
    PalettePreset("sage",   "抹茶", "Sage",     0xFF3A691E),
)
```

### 2.4 自定义语义扩展色（`ExtendedColors`）

`ColorScheme` 未覆盖、但本应用高频的场景，放入 `CompositionLocal` 提供（同样区分浅/深色，且尽量由主色派生）：

| Token | 浅色 | 深色 | 用途 |
| --- | --- | --- | --- |
| `readerBackdrop` | `#000000` | `#000000` | 阅读器页面底色（永远纯黑，不随主题） |
| `readerHudContainer` | `surfaceContainerHigh` @ 78%（可叠加轻模糊；不可用/降级时 ≥ 88%） | 同 | 阅读器顶部/底部悬浮 HUD 胶囊底 |
| `readerPagePill` | `#000000` @ 35% | 同 | 阅读器隐藏态底部页码小胶囊（纯黑画布上） |
| `readerScrim` | `#000000` @ 55% | 同 | HUD 上下渐变遮罩（顶 120dp / 底 160dp，55%→透明）、页数面板蒙层 |
| `imagePlaceholder` | `surfaceContainerLowest` | 同 | `GalleryThumb` 空路径/加载底 |
| `imageScrim` | `#000000` @ 0%→45% 底部渐变 | 同 | 封面底部文字可读性渐变、详情 Hero 文字 |
| `favoriteAccent` | `tertiary` | 同 | 收藏已选中（心形/书签）；不使用刺眼纯红 |
| `downloadActive` | `primary` | 同 | 下载进度条、活动状态 |
| `downloadPaused` | `secondary` | 同 | 暂停态进度条与文字 |
| `downloadError` | `error` | 同 | 失败态 |
| `gateBackdrop` | `primary` @ 12% 叠加 `surface` | 同 | 年龄门控页背景氛围 |
| `chipTint(index)` | 由 `primary/secondary/tertiary` 以 alpha 10% 叠 `surfaceContainer` | 同 | Tag Chip 按分组着色（不硬编码彩虹色） |

### 2.5 语义色使用约束

- **收藏**：未选中 `onSurfaceVariant`，已选中 `favoriteAccent`（`tertiary`）+ 可选的微缩放/形变动效；`GalleryCard` 角标改为 `surfaceContainerHighest`/`primary` 小圆角徽章（不再用一个裸露 `10.dp` 圆点）。
- **选中蒙层**：多选选中在封面叠 `scrim @ 35%` 蒙层（透明度切换用 `fastEffects`），右上角收藏/勾选徽章形变为 `primary / onPrimary` 的圆形勾选（32dp 圆形容器；`selected` 优先于 `favorite`，避免两个角标重叠），保证任意封面图上的对比度。
- **图片占位**：`imagePlaceholder` + 低对比度骨架（`surfaceContainerHigh` 扫光，见 §5.6）。
- **禁止**：`Color.White`/`Color.Black` 直接写死在页面（除阅读器纯黑底与透明度遮罩），全部走 `MaterialTheme.colorScheme` / `MangaTheme.extendedColors`。

---

## 3. 字体系统（Expressive Typography）

### 3.1 字体家族

| 用途 | 首选 | 回退 |
| --- | --- | --- |
| 拉丁 / 数字 | **Roboto Flex**（可变字重，支持 `wght`、`wdth` 轴，Android 系统自带变体） | Roboto |
| 中文 | 系统中文字体（MiSans / HarmonyOS Sans / Noto Sans CJK，`FontFamily.Default` 自动回退） | Noto Sans SC |
| 数字强调（页数、进度、收藏数） | Roboto Flex + `fontFeatureSettings = "tnum"`（等宽数字，防进度跳动） | — |

> 不额外打包字体文件，避免 APK 膨胀；若后续设计需要品牌感，仅打包一个 Roboto Flex 子集（拉丁+数字）约 120KB。中文完全跟随系统，保证中英混排基线一致。

### 3.2 完整 Type Scale（默认 15 档）

| Role | 字号 sp | 行高 sp | 字重 | 字距 tracking | 应用内用法 |
| --- | --- | --- | --- | --- | --- |
| `displayLarge` | 57 | 64 | 400 | -0.25 | 仅空状态数字/门控大标题（慎用） |
| `displayMedium` | 45 | 52 | 400 | 0.0 | 门控页「18+」标识、年度统计 |
| `displaySmall` | 36 | 44 | 400 | 0.0 | 登录页品牌标题 |
| `headlineLarge` | 32 | 40 | 400 | 0.0 | 详情页主标题（Hero 上） |
| `headlineMedium` | 28 | 36 | 400 | 0.0 | 首页区块标题、空状态标题 |
| `headlineSmall` | 24 | 32 | 400 | 0.0 | 详情页标题（常规布局）、对话框标题 |
| `titleLarge` | 22 | 28 | 400 | 0.0 | 顶栏标题、Setting 分组大标题 |
| `titleMedium` | 16 | 24 | 500 | 0.15 | 列表主标题、卡片标题（单行）、导航选中标签 |
| `titleSmall` | 14 | 20 | 500 | 0.1 | 区块小标题、Chip 文本、按钮次级文本 |
| `bodyLarge` | 16 | 24 | 400 | 0.5 | 正文：简介、评论内容、设置项标题 |
| `bodyMedium` | 14 | 20 | 400 | 0.25 | 常规说明、搜索框输入、对话框正文 |
| `bodySmall` | 12 | 16 | 400 | 0.4 | 卡片标题（两行截断）、辅助说明、时间戳 |
| `labelLarge` | 14 | 20 | 500 | 0.1 | 主按钮、Chip 标签、导航标签 |
| `labelMedium` | 12 | 16 | 500 | 0.5 | 徽章、页数进度、辅助标签 |
| `labelSmall` | 11 | 16 | 500 | 0.5 | 元数据（页数/收藏数）、极小的状态字 |

### 3.3 Expressive 强调变体（Emphasized）

Material 3 Expressive 在 15 档基础上提供 15 个 `*Emphasized` 样式（`Typography.displayLargeEmphasized` … `labelSmallEmphasized`）：**字号/行高不变，字重 +100~200（上限 700），字距收紧约 15%~25%**，视觉更「有声量」。

使用规则：
- ✅ Hero 标题（`headlineLargeEmphasized`）、空状态主标题（`headlineMediumEmphasized`）、页面大数字（`displayLargeEmphasized` 用于页数/进度）、选中导航标签（`labelMediumEmphasized`）、详情主按钮（`labelLargeEmphasized`）。
- ❌ 正文、辅助说明、长标题两行以上、CJK 小字号（<14sp）不使用强调体，避免中文过粗糊成一团。
- 中英混排：英文/数字走强调体，中文段回退常规 `wght 500`（用 `TextStyle` 组合或 `fontWeight` 覆盖中文）。

### 3.4 应用字号映射（各屏速查）

| 场景 | Style |
| --- | --- |
| 首页 App Bar 标题 / 搜索 | `headlineSmall` (expressive: `titleLargeEmphasized`) |
| 分段切换器（最新/最多收藏） | `titleSmall` / `labelLarge` |
| 卡片标题（2 行截断） | `bodySmall`（12/16），信息密集视图可 `labelMedium` |
| 卡片元数据（页数/收藏数） | `labelSmall`，`onSurfaceVariant` |
| 详情页标题 | `headlineSmall`→`headlineLargeEmphasized`（须允许 3 行） |
| 详情页 Tag Chip | `labelMedium` |
| 评论区正文 / 作者时间 | `bodyMedium` / `labelSmall` |
| 设置项标题 / 说明 | `bodyLarge` / `bodySmall` |
| 阅读器页码 HUD | `labelMedium` + `tnum`；大页码用 `displaySmall`/`headlineMedium` |
| 下载进度百分比 | `labelMedium` + `tnum` |
| 空状态标题/描述 | `headlineMediumEmphasized` / `bodyMedium`（`onSurfaceVariant`） |
| Bottom Sheet 标题 | `titleLarge` |
| Dialog 标题 / 正文 / 按钮 | `headlineSmall` / `bodyMedium` / `labelLarge` |

### 3.5 排版规则

- 最大字体缩放：支持系统 `fontScale` 到 `1.3x`；卡片标题 `maxLines = 2` 且 `TextOverflow.Ellipsis`；关键按钮/顶栏必须允许换行或自适应高度，禁止固定 `height` 截断文字。
- 行宽：详情简介单行最大约 72 字符宽度（`Modifier.widthIn(max = ...)` 可选），中文段落行高至少 1.4×。
- 数字等宽：阅读器页码、下载百分比、计数（`12/240`）统一 `tnum`。
- 对比度：`labelSmall` 及以上禁止 < 12sp 正文；次要文字用 `onSurfaceVariant`，不用 alpha 降透明度（会掉对比度）。

---

## 4. 圆角与形状系统（Shape）

### 4.1 Shape Scale Token（M3 Expressive）

| Token | 圆角 | 用途（本应用） |
| --- | --- | --- |
| `none` | 0dp | 阅读器页面、全屏图片 |
| `extraSmall` | 4dp | **分组圆角内角**、小徽章、选中蒙层内角、Checkbox 角、进度条圆头（可用 50%） |
| `small` | 8dp | 小标签底、输入框内元素、下载小图标容器 |
| `medium` | 12dp | 次级容器、列表项内缩略图（`56×78` 目前 8dp → 12dp）、小按钮 |
| `large` | 16dp | 卡片内部元素、Chip（可走胶囊）、SearchBar 内元素 |
| `largeIncreased` | 20dp | **封面图（GalleryCard 内封面）**、内嵌卡片 |
| `extraLarge` | 28dp | **卡片外容器（GalleryCard、评论卡、Bento 指标卡）**、Dialog、BottomSheet 顶部圆角 |
| `extraLargeIncreased` | 32dp | 大号容器/浮层、宽屏/平板 Hero 容器、阅读器底部多行 HUD 面板 |
| `extraExtraLarge` | 48dp | 悬浮面板、巨型容器、空状态插画底 |
| `full`（胶囊） | `RoundedCornerShape(50)` | 按钮、FilterChip、搜索胶囊、悬浮导航栏、指示器、头像、开关 |

> `largeIncreased` / `extraLargeIncreased` / `extraExtraLarge` 为 M3 Expressive 新增档位，可覆盖 `MaterialTheme.shapes`（`Shapes(extraSmall, small, medium, large, largeIncreased, extraLarge, extraLargeIncreased, extraExtraLarge)`）。现有 `Common.kt` 中 16/12dp 的写法全部替换为 **24dp 外框 + 20dp 封面**（见 §4.3 同心圆角；另在 `MangaShapes` 中以 `cardOuter = RoundedCornerShape(24.dp)`、`cardCover = RoundedCornerShape(20.dp)` 命名常用组合），`RoundedCornerShape(50)` 改为 `CircleShape` / `RoundedCornerShape(percent = 50)`。

### 4.2 Android 16 分组圆角（Grouped / Concentric Corners）

Android 16 系统设置与 M3 Expressive 推荐「分组卡片」：**一组相关条目共用一个大外圆角容器，组内相邻卡片在拼接处的内角收小**；嵌套子元素采用**同心圆角**（concentric radius）保持视觉同心。

#### 规则 1：分组外/内圆角（Grouped Cards）
- 组容器：`Surface(shape = RoundedCornerShape(24.dp), color = surfaceContainerLow)`，内部 `Column(padding = 4.dp, verticalArrangement = spacedBy(2.dp))`。
- 组内每个条目：独立 `Surface(shape = RoundedCornerShape(4.dp), color = surfaceContainerHigh)`，整行可点/带 ripple；条目之间间距 `2.dp`（露出容器底色作细分隔）。
- 组与组之间间距 `16.dp`；组标题在容器外上方 `padding(start = 16.dp, bottom = 6.dp)`。
- 视觉结果：外轮廓 24dp 大圆角（Android 16 设置分组感），内条目小圆角 4dp；单条目组同样保持「容器 24 + 内行 4」结构（不直接把单行做成 24dp）。
- 应用场景：`SettingsScreen` 所有分组（外观、网络、阅读、下载、隐私）；`DetailScreen` 评论区可按组聚合；`DownloadsScreen` 批量操作区。实现见 `03` §5.2 的 `SettingsGroup`。

```
╭──────────────────────────────╮  ← 容器 24dp 外圆角, padding 4dp
│ ╭──────────────────────────╮ │
│ │  分组条目 1（4dp 内圆角） │ │
│ ╰──────────────────────────╯ │  ← 条目间距 2dp
│ ╭──────────────────────────╮ │
│ │  分组条目 2（4dp 内圆角） │ │
│ ╰──────────────────────────╯ │
╰──────────────────────────────╯
```

#### 规则 2：同心圆角（Nested concentric）
- 公式：`内层圆角 = max(0.dp, 外层圆角 − 外层 padding)`。
- 示例（`GalleryCard`）：外层卡片 `24.dp`（`cardOuter`）、`padding = 4.dp` → 封面 `20.dp`（`largeIncreased` / `cardCover`），满足 `24 − 4 = 20`，两者严格同心；标题区不再加底。
- 示例（内嵌缩略图）：卡片 `16.dp` + padding `4.dp` → 内部缩略图 `12.dp`（`medium`）。
- 示例（悬浮导航栏）：外层胶囊全圆角（高度/2），内部选中指示器同样胶囊；内部图标不裁剪。
- 任何圆角容器内出现直角子元素（如 `AsyncImage` 无 clip、`Surface` 默认形状）都视为缺陷。

#### 规则 3：切口与异形/胶囊形态（Expressive Shapes）
使用 `androidx.graphics.shapes` + `MaterialShapes`（`material3` 1.4+）为局部元素提供表达力，**只用于装饰、状态与动效，不用于正文容器**：

| `MaterialShapes` | 形态描述 | 应用场景 |
| --- | --- | --- |
| `Pill` / `CircleShape` | 胶囊 | 主按钮、FilterChip、搜索胶囊、导航指示器、页码 HUD |
| `Cookie9Sided` | 9 瓣曲奇 | 加载中指示器外圈、空状态/加载重试插画底、下载完成庆祝微动效 |
| `Cookie12Sided` / `Clover4Leaf` | 12 瓣 / 四叶草 | 收藏/下载成功瞬间的图标容器形变（短暂 400ms 后回落圆形） |
| `Sunny` | 太阳/星芒 | 评分、精选/热门徽章底（首页「最多收藏」标题旁） |
| `Burst` / `SoftBurst` | 爆炸/柔爆 | 新内容提示点、下载完成提示 |
| `Slanted` / `Arch` | 斜切/拱形 | 阅读器进度条滑块、空状态背景装饰（大面积低透明度） |
| `Rounded`（基准） | 圆角矩形 | 其余全部常规容器（以 Shape Scale 控制大小） |

```kotlin
// 形态读取（material3 1.4+）
val shape: Shape = MaterialShapes.Cookie9Sided.toShape()
// 自定义圆角 Token（MangaShapes）
val MangaShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    largeIncreased = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp),
)
```

**形变（Shape Morph）**：状态切换时可对 `RoundedPolygon` 做插值（`androidx.graphics.shapes` 的 `morph`/`RoundedPolygon` 插值，配合 §5 的 `Spatial fast` 弹簧）；典型：FAB 按下 `Rounded(28) → Pill`；收藏点击 `Circle → Clover4Leaf → Circle`；加载指示器曲奇形旋转 + 形变。形变时长 ≤ 300ms，不可循环形变（持续加载用旋转而非高频 morph，省电）。

### 4.3 应用组件圆角映射表

| 组件 | 外圆角 | 内圆角 / 说明 |
| --- | --- | --- |
| `GalleryCard` 外容器 | 24dp | 封面 20dp（padding 4dp 同心）；hover/press 可微形变至 20dp |
| `GalleryCard` 封面（独立使用） | 20dp | 无外框时直接 20dp |
| `GalleryThumb` 占位/内嵌缩略图 | 继承父容器或 12dp | 空路径占位不再是直角 |
| 主按钮 / 次按钮 | 胶囊 50%（full） | 可变为 `Rounded(16)` 的柔和矩形？统一胶囊更 Expressive |
| FilterChip / AssistChip / Tag Chip | 胶囊 50% | 未选描边 `outlineVariant`，选中 `secondaryContainer` 无描边 |
| 搜索胶囊（未展开） | 胶囊 50%（高 56dp） | 展开态过渡为 28dp 卡片顶角 |
| 悬浮底部导航栏 | 胶囊 50%（高 64~72dp） | 内部选中指示器 50% |
| ModalBottomSheet | 顶部 28dp（`extraLarge`），底部 0 | 内部卡片 16~20dp |
| Dialog / AlertDialog | 28dp | 内部图片/按钮遵循同心 |
| 设置分组卡片 | 外 24dp / 内 4dp | 见 §4.2 规则 1 |
| 顶栏 / TopAppBar | 0（贴边）或悬浮态胶囊 24dp | 阅读器 HUD 用胶囊 |
| 评论卡片 | 24dp 外，16dp 内嵌引用 | 列表项间距 8dp |
| Snackbar | 16dp 或胶囊 | 跟随 M3 默认前可接受 |
| 阅读器页面 | 0dp | 全屏无圆角；顶部 HUD 用胶囊（`CircleShape`），底部多行 HUD 面板 32dp（`extraLargeIncreased`），页码小胶囊 50% |

---

## 5. 动效系统（Motion）

### 5.1 物理模型：Spatial vs Effects

Material 3 Expressive 把动效拆成两套弹簧家族，**不能混用**：

| 家族 | 作用对象 | 阻尼特性 | 体感 |
| --- | --- | --- | --- |
| **Spatial（空间）** | 位置、尺寸、旋转、缩放、形状形变、共享元素边界 | 默认阻尼比 `0.6~0.8`，**允许轻微过冲（overshoot）** | 有弹性、有生命力的「到位」 |
| **Effects（效果）** | 颜色、透明度、亮度/阴影、遮罩、内容淡入淡出 | 阻尼比固定 `0.8`，**不过冲，快速收敛** | 干净利落、不抢注意力 |

判断口诀：**元素「动了/变形了」用 Spatial；只是「变色/显隐」用 Effects。**

### 5.2 Spring Token 全表（Expressive MotionScheme）

对应 `MotionScheme.expressive()` 的内置 Token（`material3` 1.4+，数值来源于 AOSP Material 3 Expressive motion tokens；落地直接调用 `MotionScheme`，自定义场景直接取这些数值）：

| Token | stiffness | dampingRatio | 近似稳定时间（ms） | 典型用途 |
| --- | --- | --- | --- | --- |
| `fastSpatial` | 800f | 0.6f | ≈ 140–180 | 按钮/Chip 按压缩放（`0.94–0.96`）、图标切换、FAB 微形变、列表项小位移 |
| `defaultSpatial` | 380f | 0.8f | ≈ 280–340 | 卡片展开/收起、导航指示器滑动、Sheet 展开（中距）、共享元素（页内） |
| `slowSpatial` | 200f | 0.8f | ≈ 450–520 | 整页转场（详情↔首页）、阅读器 HUD 滑入滑出、大尺寸容器展开（搜索胶囊展开） |
| `fastEffects` | 3800f | 0.8f | ≈ 90–120 | 图标着色、ripple 后颜色切换、选中态颜色变化 |
| `defaultEffects` | 1600f | 0.8f | ≈ 160–200 | 卡片底色变化、Chip 底色、图片加载完成淡入 |
| `slowEffects` | 200f | 0.8f | ≈ 450–520 | 主题切换、整体遮罩淡入淡出、空状态/错误态内容切换 |

> `MotionScheme.standard()` 为更克制的无过冲版本（默认 `MaterialTheme` 行为）。**本应用统一在 `MaterialExpressiveTheme(motionScheme = MotionScheme.expressive())` 下运行**；当系统「移除动画 / 关闭动画」或低电量省电模式时切换到 `standard()` 或直接禁用位移。

### 5.3 Compose 接入方式

```kotlin
val motion = MaterialTheme.motionScheme

// Spatial：位移动画
val offset by animateDpAsState(
    targetValue = if (visible) 0.dp else 24.dp,
    animationSpec = motion.defaultSpatialSpec(),
)

// Effects：颜色/透明度
val alpha by animateFloatAsState(
    targetValue = if (visible) 1f else 0f,
    animationSpec = motion.fastEffectsSpec(),
)

// 需要自定义过冲强度时直接写 spring
val press = animateFloatAsState(
    targetValue = if (pressed) 0.96f else 1f,
    animationSpec = spring(dampingRatio = 0.6f, stiffness = 800f), // fastSpatial
)
```

`MangaMotion`（落地时新增，供非 Composable 动画与测试引用）：

```kotlin
object MangaMotion {
    val fastSpatial = spring<Float>(dampingRatio = 0.6f, stiffness = 800f)
    val defaultSpatial = spring<Float>(dampingRatio = 0.8f, stiffness = 380f)
    val slowSpatial = spring<Float>(dampingRatio = 0.8f, stiffness = 200f)
    val fastEffects = spring<Float>(dampingRatio = 0.8f, stiffness = 3800f)
    val defaultEffects = spring<Float>(dampingRatio = 0.8f, stiffness = 1600f)
    val slowEffects = spring<Float>(dampingRatio = 0.8f, stiffness = 200f)

    // 共享元素边界变换：默认用 defaultSpatial
    val sharedBounds: FiniteAnimationSpec<Rect> = defaultSpatial
}
```

**Tween 兜底（仅用于不支持 spring 的 API 或需要严格时长对齐的场合）**：使用 M3 Expressive easing：
- `Emphasized` / `EmphasizedDecelerate`：`CubicBezierEasing(0.2f, 0f, 0f, 1f)`（进入、展开）
- `EmphasizedAccelerate`：`CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)`（退出、收起）
- `Standard`：`CubicBezierEasing(0.2f, 0f, 0f, 1f)`
- 时长参考：短 100–150ms、中 250–350ms、长 400–500ms；退出比进入快约 30%。

### 5.4 交互 → Token 映射表（实现对照）

| 交互 | 类型 | 参数 | 说明 |
| --- | --- | --- | --- |
| 按钮 / 图标按钮按压 | Spatial | `fastSpatial`，scale `1 → 0.94`（图标按钮）/ `0.96`（FAB） | 松手回弹到 1（允许微过冲） |
| `GalleryCard` 按压 | Spatial | `fastSpatial`，scale `1 → 0.97`，同时圆角 `20 → 24`？保持 24 不变，仅缩放 | `graphicsLayer` 实现，避免重组 |
| 收藏心形点击 | Spatial + Effects | 图标 scale `1 → 1.25 → 1`（fastSpatial）；颜色 `onSurfaceVariant → tertiary`（fastEffects） | 可选形变 Circle→Clover4Leaf→Circle |
| Chip / 分段切换选中 | Spatial + Effects | 指示器位移 `defaultSpatial`；底色/文字色 `fastEffects` | 指示器用共享/滑动布局，不硬切 |
| 视图模式切换（网格↔列表） | Spatial | `defaultSpatial` + `AnimatedContent`（fade + scale 0.96→1） | 列表项 stagger 可选（每项延迟 20ms，最多 6 项） |
| 多选模式进入/退出 | Spatial | 顶栏 `AnimatedContent`：`slideInVertically(20dp) + fadeIn` / 退出更快 | 卡片选中蒙层 alpha `fastEffects` |
| 搜索胶囊展开（首页） | Spatial + Effects | 容器 shape/尺寸 `slowSpatial`；内容淡入 `fastEffects` | 展开后为独立页面/覆盖层，见 02 文档 |
| BottomSheet 展开/收起 | Spatial | `defaultSpatial`（2/3 程内收敛），遮罩 `slowEffects` | 遵循 M3 内置 sheet 弹簧，勿覆写为 tween |
| 页面转场（NavHost） | Spatial + Effects | 进入 `fadeIn(fastEffects) + slideInHorizontally(defaultSpatial, 起始 16~24dp)`；返回反向 | 若使用共享元素，由共享元素主导，FD 退化为 fade |
| 列表滚动顶栏收起/展开 | Spatial | `defaultSpatial`，位移+背景透明度 `fastEffects` | 与滚动位置可联动 |
| 阅读器 HUD 显隐 | Spatial + Effects | 上下 HUD `slideInVertically(slowSpatial)` + `fadeIn(fastEffects)`；隐藏更快 | 单击中间切换；不阻塞翻页 |
| 双击缩放（阅读器） | Spatial | scale `1 → 2.5 → 1`，`defaultSpatial`（过冲 ≤ 2%） | 手势跟随用 `Animatable` 直接 set，松手再 spring 吸附 |
| 图片加载完成 | Effects | alpha `0 → 1` `defaultEffects`；占位骨架自动退场 | 配合 `AsyncImage` placeholder/error |
| 加载指示器 | Spatial（持续） | Expressive `LoadingIndicator`：旋转 + 曲奇形 `MaterialShapes.Cookie9Sided` 伸缩 | 替代纯 `CircularProgressIndicator`；省电模式下退化为静态进度 |
| 空/错状态出现 | Effects + Spatial | 容器 `fadeIn(defaultEffects)`，插画/图标 `scaleIn(defaultSpatial, 0.9→1)` | 重试按钮同按压反馈 |
| 主题/深色切换 | Effects | 颜色 `slowEffects`（通过 `animateColorAsState` 或直接切换） | 避免整页闪白；可接受直接切换 + 300ms 交叉淡入 |
| 进度条数值更新（下载） | Effects | `animateFloatAsState(defaultEffects)` | 百分比用等宽数字 |

### 5.5 共享元素与预测性返回的动效归属

- 共享元素「容器变换」用 Spatial（`defaultSpatial` 或 `slowSpatial`，按距离）；文字/图标的内容切换用 Effects。
- 预测性返回预览（见 §6）：手势拖动进度必须 **1:1 跟随手指**（不做弹簧），松手取消时用 `defaultSpatial` 回弹，确认返回时用 `fastEffects` 完成收尾。

### 5.6 骨架屏与加载态

- 骨架 Shimmer：`surfaceContainerLow` 底 + 高光带 `surfaceContainerHighest` 从左到右 1200ms `linear` 循环（仅加载中）；关闭动画时显示静态 `surfaceContainerHigh` 块。
- 占位图（`GalleryThumb` path 为空）：`imagePlaceholder` + 居中 `NoImage` 图标（`onSurfaceVariant` 60%），不再显示裸文本。
- `LoadingBox`/`ErrorBox`/`EmptyBox`：
  - `LoadingBox` → Expressive `LoadingIndicator`（或 `LoadingIndicator` 胶囊形态）+ 可选文案；
  - `ErrorBox` → 图标（`MaterialShapes.Cookie9Sided` 底 + `error` 图标）+ 标题 `titleLarge` + 描述 `bodyMedium` + 主按钮（胶囊）；
  - `EmptyBox` → 装饰形态（`Cookie12Sided` 低透明度 `primary` 20%）+ 标题 `headlineSmall` + 描述 + 可选行动按钮。

### 5.7 减少动效与性能

- 尊重系统设置：`Settings.Global.ANIMATOR_DURATION_SCALE == 0f` 时，所有位移/缩放/形变动画时长为 0（Compose `spring` 受系统 animator scale 影响的部分自动生效；自定义 `Animatable`/手势需显式检查 `ValueAnimator.areAnimatorsEnabled()` 或读 `animator_duration_scale`，提供 `snap()` 回退）。
- 仅动画化 `alpha`、`translation`、`scale`、`clip`/shape，使用 `Modifier.graphicsLayer` 放入绘制阶段；避免在列表滚动中触发布局测量。
- 列表（LazyColumn/LazyVerticalGrid）中的 `animateItem()` 用 `defaultSpatial`；卡片按压 `animateFloatAsState` + `graphicsLayer`，数量大时用 `interactionSource` 局部化，避免整列表重组。
- 低端机/省电模式：关闭骨架 shimmer 与持续形变，保留 150ms 内颜色/透明度过渡。

---

## 6. 共享元素转场（SharedTransitionLayout）

### 6.1 依赖与作用域

Compose BOM `2026.09.00` 已管理 `androidx.compose.animation:animation`（包含 `SharedTransitionLayout`，实验 API：`@OptIn(ExperimentalSharedTransitionApi::class)`）。建议在 `MangaRoot.kt` 中把 `NavHost` 整体包进去，并通过 `CompositionLocal` 暴露 `SharedTransitionScope` 与 `AnimatedVisibilityScope`，避免改动所有 Screen 的签名（与 `00-overview-and-roadmap.md` Phase 2 一致）：

```kotlin
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MangaRoot(container: AppContainer) {
    // ...
    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalSharedTransitionScope provides this@SharedTransitionLayout,
        ) {
            NavHost(navController, startDestination = "home") {
                composable(
                    route = "home",
                    enterTransition = { fadeIn(MangaMotion.fastEffects) },
                    exitTransition = { fadeOut(MangaMotion.fastEffects) },
                ) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        HomeScreen(container, navController)
                    }
                }
                // 其余路由同样包裹 LocalNavAnimatedVisibilityScope
            }
        }
    }
}
```

> 备选（侵入更小）：若不想引入 CompositionLocal，可仅在 Home/Detail/Favorites 之间用 `AnimatedContent` 替代 NavHost 页面切换；但会失去 Navigation 2.10 的返回栈/deep link 能力，不推荐。

### 6.2 Key 命名规范（跨页面统一）

| 元素 | Key 模式 | 类型 |
| --- | --- | --- |
| 封面图 | `"cover-${id}"` | `sharedBounds`（尺寸/裁剪变化大） |
| 标题 | `"title-${id}"` | `sharedElement`（文字本身） |
| 收藏按钮 | `"favorite-${id}"` | `sharedElement`（图标） |
| 详情页封面内页/头像 | `"avatar-${id}"`、`"badge-${id}"` | `sharedElement` |
| Tag Chip | `"tag-${type}-${id}"` | `sharedElement`（仅首页→详情可取，跨页重复时加页面前缀避免冲突） |

Key 必须全局唯一且**同一时刻仅一个可见元素持有同一 key**（LazyGrid 复用项不可重复 key；用 `item.id` 保证唯一）。同一页面内出现同名封面（如详情页「相关推荐」也含当前作品时）至少一方不注册共享元素，或加前缀 `detail-`/`related-`。

### 6.3 场景与转场配置

| 转场 | 共享元素 | 动画配置 |
| --- | --- | --- |
| 首页/收藏/搜索/分类 → 详情 | 封面 `cover-${id}`（`sharedBounds`，`resizeMode = ScaleToBounds`，`boundsTransform = defaultSpatial`；**详情侧注册在 24dp 海报外容器上**，来源卡片封面 20dp → 详情海报外框 24dp 做形状插值，海报内图固定 `clip(20dp)` 且不重复注册 key）；标题 `title-${id}`（`sharedElement`）；收藏图标；背景从 `surface`→详情 Hero 遮罩 | 封面 spring `dampingRatio 0.8f, stiffness 380f`；文字 `sharedElement` 同 spec 或 `fastSpatial`；非共享元素内容 `fadeIn(fastEffects)` 延迟 80ms |
| 详情 → 返回列表 | 同上反向 | 返回时 `boundsTransform` 更短（`fastSpatial` 或 `defaultSpatial`），列表滚动位置保持（NavHost `saveState/restoreState` 已有） |
| 详情 → 阅读器 | 不使用 sharedBounds（全屏黑底材质不同）；用 `fadeIn/fadeOut` + 轻 `scaleIn(0.96→1, defaultSpatial)` | 阅读器立即接管，退出淡回详情 |
| 阅读器 → 九宫格页数面板 | 页码方块 `page-${index}` 可作为 sharedElement（可选） | `fastSpatial` |
| 首页搜索胶囊 → 搜索页 | 搜索栏容器 `search-bar`（`sharedBounds`） | `slowSpatial`，输入框自动请求焦点（延迟至转场完成后） |
| 收藏/下载卡片 → 对应条目操作 | 头像/缩略图 | 可选，低优先级 |
| 列表 → 图片大图预览（若后续新增） | 缩略图 `preview-${id}` | `sharedBounds` |

### 6.4 代码骨架

```kotlin
// HomeScreen / Common.kt（GalleryCard 增加可选共享作用域参数，不改变现有调用）
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GalleryCard(
    item: GalleryUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    // ...
    sharedScope: SharedTransitionScope? = LocalSharedTransitionScope.current,
    animatedVisibilityScope: AnimatedVisibilityScope? = LocalNavAnimatedVisibilityScope.current,
) {
    val transitionModifier = if (sharedScope != null && animatedVisibilityScope != null) {
        with(sharedScope) {
            Modifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "cover-${item.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> MangaMotion.defaultSpatial },
            )
        }
    } else Modifier

    // GalleryThumb(..., modifier = transitionModifier)
}
```

```kotlin
// DetailScreen 中 Hero 封面
with(sharedScope) {
    AsyncImage(
        model = ...,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.72f)
            .sharedBounds(
                sharedContentState = rememberSharedContentState("cover-${item.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                enter = fadeIn(MangaMotion.fastEffects),
                exit = fadeOut(MangaMotion.fastEffects),
                resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(),
                boundsTransform = { _, _ -> MangaMotion.defaultSpatial },
            ),
    )
}
```

### 6.5 注意事项

- **图片模型一致**：`GalleryThumb` 使用 `ImageProxyInterceptor.candidates(path, thumb = true).firstOrNull()`，详情页大图是不同 URL/裁剪比例；共享元素期间会经历缩略图→高清图切换。应让详情页先展示与卡片相同的 Coil 缓存模型再渐入高清图，避免共享元素过程中出现空窗。
- **裁剪冲突**：`sharedBounds` 的父容器不要同时 `clip` 不同圆角；共享元素负责转场过程的形状插值（详情海报外框 24dp ↔ 卡片封面 20dp），结束后由目标组件自身 `clip` 接管。`cover-${id}` 在详情侧只注册在 24dp 海报**外容器**上，内部 20dp 封面图不重复注册（避免双重裁剪/圆角跳变）。`ScaleToBounds` 在需要完整呈现图片时使用；封面统一 `Crop` 时用 `ScaleToBounds` + 图片自身 `ContentScale.Crop`。
- **状态栏/边到边**：共享元素在 `SharedTransitionLayout` 根坐标系内工作，`Scaffold` 的 insets `padding` 不应包裹 `SharedTransitionLayout` 根（否则返回手势/共享元素坐标偏移）；应包在每个页面内容内。
- **与预测性返回联动**：在列表页收到预测性返回进度时，降低 `SharedTransitionLayout` 自身转场（保持手势预览由页面级 `graphicsLayer` 处理），避免双重动画叠加。
- **性能**：共享元素期间避免同时执行 `ModalBottomSheet` 动画；转场 300ms 内不发起新的图片请求（`skipToLookaheadSize` 不适用于异步图，保持轻量）。

---

## 7. 预测性返回（Predictive Back）

### 7.1 系统开关与 API

- `AndroidManifest.xml` 的 `<application>` 上显式声明：
  `android:enableOnBackInvokedCallback="true"`（API 33+；`targetSdk 37` 下以系统默认开启为准，但显式声明避免 lint 与旧系统行为不一致）。
- 使用 `androidx.activity:activity-compose` 提供的 `PredictiveBackHandler`（`@OptIn(ExperimentalComposeUiApi::class)`）或 `OnBackPressedDispatcher` + `OnBackPressedCallback`（`handleOnBackProgressed/Committed/Cancelled`，API 34+）。推荐统一使用 `PredictiveBackHandler`：

```kotlin
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PredictiveBackPreview(
    enabled: Boolean,
    onBack: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var corner by remember { mutableStateOf(0.dp) }
    PredictiveBackHandler(enabled = enabled) { progressEvents ->
        try {
            progressEvents.collect { event ->
                val p = event.progress.coerceIn(0f, 1f)
                scale = lerp(1f, 0.92f, p)
                corner = (28.dp * p)  // 屏幕边缘圆角预览
            }
            onBack()
        } catch (e: CancellationException) {
            // 取消：defaultSpatial 回弹
            scale = 1f; corner = 0.dp
            throw e
        } finally {
            scale = 1f; corner = 0.dp
        }
    }
    // Modifier.graphicsLayer { scaleX = scale; scaleY = scale; shape = RoundedCornerShape(corner); clip = corner > 0.dp }
}
```

返回进度预览视觉规范：
- 页面内容 `scale`：`1 → 0.92`，`corner`：`0 → 28.dp`（系统返回预览圆角），`translationX` 轻微 0~8%（RTL 镜像）。
- 预览层后面露出上一页或桌面（系统处理），**预览下层不要主动绘制上一页内容**。
- 仅根导航层做缩放预览；手势过程中不使用弹簧（1:1 跟手），松手取消用 `defaultSpatial` 回弹，提交后用 `fastEffects` 收尾。

### 7.2 各页面返回行为与优先级

| 场景 | 返回动作 | 预测性预览 | 拦截点 |
| --- | --- | --- | --- |
| Tab 首页（`home` 等 5 个一级 Tab） | 返回至首页 Tab 或退出应用（按现有 Nav 逻辑：`popUpTo(startDestination)`）；预测性返回退出应用 | 根层由系统处理（缩放至桌面） | 无自定义回调 |
| `detail/{id}` | `navController.popBackStack()` 回列表 | 启用页面缩放预览 + 共享元素回落（退出动画走共享元素） | `PredictiveBackHandler(enabled = true)` |
| `reader/{id}` | 若 HUD/页数面板打开 → 先收起；否则返回详情 | 阅读器页面缩放淡出 | 面板优先消费 |
| `search`（非 Tab） | 输入框聚焦且为空时返回收起键盘并返回首页；有查询时返回上一页 | 是 | 键盘/焦点优先；`Clear focus` 先于 pop |
| `tag/{type}/{id}` | 返回上一页 | 是 | — |
| 多选模式（收藏/下载） | 先退出多选（清零 selected），不返回上一页 | 否（`enabled = false`）；多选退出用 `defaultSpatial` 顶栏恢复 | 页面内 BackHandler 先消费 |
| `ModalBottomSheet` 展开 | 优先收起 Sheet | Sheet 自带 predictive back 支持（M3 1.4） | Sheet 优先 |
| 对话框（删除确认/批量操作） | 关闭对话框 | 否 | Dialog 消费 |
| `GateScreen`（未确认 18+） | 退出应用（不可绕过门控） | 系统根行为 | 不注册回退 |

实现顺序：屏幕级 `BackHandler`/`PredictiveBackHandler` 应嵌套在组件内（Chip/Sheet 在内部先注册），Compose 的 `BackHandler` 后注册者优先；建议在 `MangaRoot` 对路由类型统一注册（Tab 根路由不注册、`reader` 和 `detail` 注册；页面内弹层各自注册）。

### 7.3 与返回手势冲突的手势检查

- 阅读器左/右 1/3 点击翻页、底边上滑唤出页数面板：底边上滑需从 `navigationBars` 之上开始（避免与系统手势导航冲突）；左右边缘 16dp 内不响应点击翻页（留给系统返回手势）。
- 阅读器内预测性返回手势进行时，禁用双击缩放/点击翻页，直到手势取消或完成。

---

## 8. 边到边（Edge-to-Edge）与悬浮半透明底部导航栏

### 8.1 边到边基础

- `MainActivity.onCreate` 已调用 `enableEdgeToEdge()`，保持并增强：

```kotlin
enableEdgeToEdge(
    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
)
```

- `themes.xml` / `values-night/themes.xml`：`android:statusBarColor`、`android:navigationBarColor` 保持 `@android:color/transparent`；API 29+ 由 `enableEdgeToEdge` 动态控制 `windowLightStatusBar` / `windowLightNavigationBar`（浅色主题深色图标、深色主题浅色图标），不要写死。
- API 35+（Android 15）强制边到边；API 36/37 不再允许 `setDecorFitsSystemWindows` 退化。因此**所有页面禁止假设系统栏占位**：
  - `Scaffold` 不传 `contentWindowInsets = WindowInsets(0)` 除非自行处理；
  - 顶栏使用 `TopAppBar` 默认 `windowInsets = TopAppBarDefaults.windowInsets`；自定义顶栏用 `Modifier.statusBarsPadding()`（或 `windowInsetsPadding(WindowInsets.statusBars)`）。
  - 底部内容：列表底部最后一项留出 `contentPadding = PaddingValues(bottom = 底部悬浮栏高度 + 16dp + navigationBars)`（悬浮栏自身已含 `navigationBarsPadding`，页面需再预留栏高约 80dp）。
  - 键盘：`imePadding()` 或 `Modifier.imeNestedScroll()`；`adjustResize` 在边到边下不可靠，输入框/搜索页/评论输入必须显式 `imePadding()`。设置 `android:windowSoftInputMode="adjustResize"` 可保留，但不能依赖。
  - 状态栏图标区域：详情 Hero 封面可绘制到状态栏下方，配合渐变遮罩保证图标可见（浅色封面时 `SystemBarStyle` 需改深色图标——可在详情页用 `DisposableEffect` + `WindowInsetsControllerCompat.isAppearanceLightStatusBars` 动态切换）。

### 8.2 路由与 Insets 分层（修正 `MangaRoot` 现结构）

现状 `Scaffold { padding -> Box(Modifier.fillMaxSize().padding(padding)) }` 会把 `bottomBar` 与系统栏内边距同时施加给**所有**路由，导致阅读器无法真正全屏。重构目标结构：

```kotlin
@Composable
fun MangaRoot(container: AppContainer) {
    // ...
    val showBar = route in TAB_ROUTES          // 仅 home / browse / favorites / downloads / settings
    val isImmersive = route?.startsWith("reader") == true

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        // 1) 内容永远不会被 bottomBar 挤压：NavHost 自己处理 insets 或由各 Screen 的 Scaffold 处理
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.fillMaxSize(),
        ) { /* ... */ }

        // 2) 悬浮导航栏叠在内容之上（不参与内容 padding）
        AnimatedVisibility(
            visible = showBar,
            enter = slideInVertically(MangaMotion.defaultSpatial) { it / 2 } + fadeIn(MangaMotion.fastEffects),
            exit = slideOutVertically(MangaMotion.fastEffects) { it / 2 } + fadeOut(MangaMotion.fastEffects),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            FloatingNavigationBar(route = route, tabs = TABS, onSelect = { tab ->
                navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            })
        }
    }
}
```

- `reader/{id}`：页面内使用 `Scaffold(containerColor = Color.Black, contentWindowInsets = WindowInsets(0))`，自己处理 `statusBarsPadding()`（仅 HUD 使用）与 `navigationBarsPadding()`（HUD 底部避让）；内容（图片/缩放画布）铺满全屏。
- `detail/{id}`：内容可绘制到顶栏与状态栏下方（Hero 封面），顶栏按钮悬浮于封面之上（`TopAppBar` 透明背景 + 圆形 `surfaceContainerHighest @ 90%` 返回按钮），底部 CTA 栏 `navigationBarsPadding()`。
- 一级 Tab 页面：每个 Screen 的 `Scaffold` 自行消费 `statusBarsPadding`；底部列表 `contentPadding` 需预留悬浮栏高度（约 `80.dp + navigationBars`）。

### 8.3 悬浮半透明底部导航栏（Floating Translucent Navigation Bar）

#### 视觉规格

| 属性 | 规格 |
| --- | --- |
| 容器形状 | 胶囊：`RoundedCornerShape(percent = 50)`（高度 68dp → 圆角 34dp） |
| 外边距 | 水平 16dp；底部 `12.dp + WindowInsets.navigationBars`；悬浮于内容之上 |
| 高度 | 68dp（含内边距 6dp；内容高 56dp） |
| 背景 | `colorScheme.surfaceContainer.copy(alpha = 0.88f)`；浅色可加 `Modifier.blur(20.dp)`（API 31+，`RenderEffect`；低版本降级为高 alpha `0.96f`） |
| 描边 | `BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f))` |
| 阴影 | `shadowElevation = 8.dp`（或仅用 tonal 层级，避免重阴影；统一 `8.dp` 轻投影） |
| 内边距 | `padding(horizontal = 8.dp, vertical = 6.dp)` |
| 条目数 | 5 个：`home / browse / favorites / downloads / settings`（不新增/不减少） |
| 图标 | 未选中 `outlined` 风格？当前使用 `Icons.Filled`，建议：未选中 `Icons.Outlined.*`（或 Filled 变灰），选中 `Icons.Filled.*`（需要引入 `material-icons-outlined` 或已有 `material-icons-extended` 提供 `Icons.Outlined`） |
| 标签 | 未选中不显示文字（仅图标 + contentDescription）；选中显示 `labelMediumEmphasized` 在指示器内（也可 5 项全显 `labelSmall`，按宽度自适应，默认仅选中显示以突出 Expressive 视觉焦点） |
| 选中指示器 | 胶囊，颜色 `secondaryContainer`，宽度自适应内容（选中项展开为「图标+标签」胶囊），高度 44~48dp；图标 `onSecondaryContainer` |
| 触控目标 | 每项最小 48×48dp；5 项均分宽度，避免仅靠图标难触达 |
| 未选中图标色 | `onSurfaceVariant`；选中图标色 `onSecondaryContainer` |

#### 动效

- 指示器在条目间移动：**不要每个 item 各自画背景**；用 `animateDpAsState(defaultSpatial)` 驱动单个指示器的 `offsetX`/宽度，或 `Modifier.animateBounds`/`SharedTransition` 同层实现；窗口尺寸变化用 `defaultSpatial` 重新定位。
- 选中图标切换：图标 `scale` `1 → 1.15 → 1`（`fastSpatial`），并做 `AnimatedContent`（`fadeIn/fadeOut(fastEffects)`）在 Filled/Outlined 间切换。
- 选中标签出现：`AnimatedVisibility(enter = fadeIn(fastEffects) + expandHorizontally(defaultSpatial), exit = ...)`。
- 按压反馈：item 按压 `scale 0.94`（`fastSpatial`）+ 局部 ripple。
- 导航栏显隐：进入二级页 `AnimatedVisibility` 滑出向下 + 淡出；返回滑入向上（`defaultSpatial`）。
- 滚动时可选隐藏（快滚隐藏、停止/上滑显示），但阅读器/详情不显示。默认推荐**不做滚动隐藏**（5 项常驻更稳），仅在 `LazyGrid` 快速滚动时可用 `NestedScrollConnection` 隐藏，阈值 48dp。

#### 半透明与可读性
- 内容滚到导航栏下方时透过 12% 可见；为确保可读性，导航栏下方的列表项不需额外遮罩，靠 `surfaceContainer @ 0.88` + `1dp outlineVariant` 边界足够；如视觉测试对比度不足，提高 alpha 到 0.92，禁止低于 0.80。
- 不采用 `Modifier.blur` 在低端机可用性能问题：提供 `LocalBlurEnabled` 开关（默认 API 31+ 且非省电模式启用，失败静默降级到纯 alpha）。
- 深色模式：`surfaceContainer` 自动为深色高纯度深灰，alpha 同上；避免使用 `Color.Black` 透明导致“脏”。

#### 代码骨架

```kotlin
@Composable
fun FloatingNavigationBar(
    route: String?,
    tabs: List<TabRoute>,
    onSelect: (TabRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme

    Surface(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp)
            .navigationBarsPadding(),
        shape = RoundedCornerShape(percent = 50),
        color = colors.surfaceContainer.copy(alpha = 0.88f),
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.height(68.dp).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = route == tab.route
                // 选中项展开：图标 + 标签胶囊；未选中：仅图标
                NavigationBarItem( ... ) // 或自绘 Row + Surface 指示器
            }
        }
    }
}
```

> 落地建议：初期可直接用 M3 `NavigationBar` 设 `containerColor = Color.Transparent` 放在悬浮 `Surface` 内，快速获得正确语义与无障碍；后续再替换为自绘胶囊指示器以获得完整 Expressive 视觉（选中项展开、弹性过冲）。

#### 内容避让
- 一级 Tab 的 `LazyColumn/LazyVerticalGrid` 需设置 `contentPadding = PaddingValues(bottom = 96.dp + navigationBarsBottom)`，保证最后一行不被悬浮栏遮挡。
- Snackbar 使用 `Scaffold`/自定义位置时，应位于悬浮栏上方（`bottom = 即可`），不遮挡导航栏。

---

## 9. Token 汇总（给出后续实现命名）

```kotlin
// 建议新增文件（均在 ui/theme/ 下，不覆盖现有文件结构）：
// Color.kt   -> MangaColorScheme、PALETTE_PRESETS、ExtendedColors
// Type.kt    -> MangaTypography（含 Emphasized 映射）
// Shape.kt   -> MangaShapes、分组圆角 helper
// Motion.kt  -> MangaMotion、MangaEasings
// Theme.kt   -> MangaTheme(settings, content) 接入 MaterialExpressiveTheme
```

```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MangaTheme(settings: Settings, content: @Composable () -> Unit) {
    val darkTheme = if (settings.darkMode) true else isSystemInDarkTheme()
    val context = LocalContext.current
    val colorScheme = remember(settings.seedColor, settings.dynamicColor, darkTheme) {
        resolveMangaScheme(context, settings, darkTheme)
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = MangaShapes,
        typography = MangaTypography,
        content = content,
    )
}
```

> 若 `MaterialExpressiveTheme` 在当前 BOM 中仍为实验 API 或参数名有差异，则以 `MaterialTheme(colorScheme, shapes, typography, content)` 为兼容基线，`motionScheme` 通过 `CompositionLocalProvider(LocalMotionScheme provides ...)` 或直接使用 `MangaMotion` 常量。

### 9.1 设计 Token 速查表

| 类别 | Token | 值 |
| --- | --- | --- |
| Color | `surfaceContainerLowest..Highest` | Lowest / Low / Default / High / Highest（见 §2.1） |
| Color | `surface` 页面底 | `surface`（浅）/ `surfaceContainerLowest`（深） |
| Color | 卡片底 | `surfaceContainerLow` |
| Color | 悬浮控件底 | `surfaceContainer`（alpha 0.88~0.92） |
| Color | 模态内容底 | `surfaceContainerHigh` / `Highest` |
| Shape | card outer / inner cover | 24dp / 20dp |
| Shape | grouped outer / inner | 24dp / 4dp（gap 2dp，组间距 16dp） |
| Shape | sheet / dialog | 28dp / 28dp |
| Shape | full / capsule | 50% |
| Type | card title | `bodySmall` 12/16 400 |
| Type | page title | `headlineSmall` 24/32；Hero `headlineLargeEmphasized` 32/40 600+ |
| Type | metadata | `labelSmall` 11/16 500, `onSurfaceVariant` |
| Motion | spatial fast/default/slow | 800/0.6 · 380/0.8 · 200/0.8 |
| Motion | effects fast/default/slow | 3800/0.8 · 1600/0.8 · 200/0.8 |
| Motion | press scale | 0.94（icon button）/ 0.96（FAB）/ 0.97（card） |
| Motion | shared bounds | `spring(0.8f, 380f)` |
| Layout | 悬浮导航栏 | 高 68dp，左右 16dp，底 12dp + navBars，胶囊 |
| Layout | 列表底部留白 | 96dp + navBarsBottom |

---

## 10. 验收清单（Phase 1/2 落地后逐项核对）

- [ ] 所有页面无硬编码 `Color(...)`（阅读器纯黑与透明遮罩除外）。
- [ ] 浅色/深色 × 4 套种子（`violet` / `sakura` / `teal` / `sage`）× 动态取色：`surfaceContainerLowest..Highest` 层级在视觉上可区分且不偏色；正文对比度 ≥ 4.5:1；`preview.html` 色板与 `PALETTE_PRESETS` 一致。
- [ ] 切换种子/深色/动态取色实时生效（无闪烁、无需重启）。
- [ ] `GalleryCard` 外 24dp / 封面 20dp 同心；存在 `padding = 4dp` 时内圆角 = 外 − 4。
- [ ] 设置页分组卡片外 24dp / 内 4dp / 间距 2dp / 组间距 16dp。
- [ ] 卡片按压有 0.97 缩放弹性；Chip/分段选中指示器滑动而非硬切；页面转场有过渡。
- [ ] 首页→详情→返回：封面 `cover-${id}` 共享元素连续，文字 `title-${id}` 同步；无空窗闪烁。
- [ ] 预测性返回：详情页可跟手缩放至 0.92 + 圆角 28dp；弹层/多选优先消费返回；取消可回弹。
- [ ] 边到边：状态栏透明、图标明暗正确；Hero 封面延伸到状态栏下且可读；输入框键盘弹出不被遮挡（`imePadding`）。
- [ ] 悬浮导航栏：5 项 Tab 正常切换、状态保存；内容最后一项不被遮挡；详情/阅读器不显示；选中项胶囊指示器动画流畅。
- [ ] 系统动画缩放为 0 时无位移/形变残留（仅即时切换）。
- [ ] 编译与单测通过：`cd manga-app/android && ./gradlew :app:testDebugUnitTest :app:assembleDebug`。

---

## 11. 与后续文档的衔接

- `02-browse-detail-search.md`：引用本文 §2（色彩）、§3（字体）、§4（圆角）、§5.4（动效映射）、§6（共享元素）定义卡片/搜索/详情/评论组件规范。
- `03-reader-library-settings.md`：引用本文 §2.4（阅读器扩展色）、§4.2（Android 16 分组圆角）、§7（预测性返回）、§8（边到边）定义阅读器 HUD、收藏/下载/设置页。
- `preview.html`：原型色板、圆角、弹簧参数与 Key 命名必须与本文一致，用于评审确认后再进入代码实现。
