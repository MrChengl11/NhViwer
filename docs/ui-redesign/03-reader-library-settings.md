# 03 · 阅读器 / 收藏 / 下载 / 历史 / 设置 / 门控与登录 · Material 3 Expressive 重设计方案

> **范围**：`ReaderScreen.kt`、`FavoritesScreen.kt`、`DownloadsScreen.kt`、`HistoryScreen.kt`、`SettingsScreen.kt`、`GateScreen.kt`、`LoginScreen.kt` 及它们依赖的共享组件（`Common.kt` 的升级在 `01`/`02` 中定义，本文件只描述本组页面如何消费）。
>
> **约束**：本阶段仅产出设计与实施规范，**不修改任何 Kotlin/XML/资源源码**；落地顺序、验证门禁与 i18n 流程遵循 `00-overview-and-roadmap.md`。所有格式参数、颜色、弹簧参数均以源码现状（`composeBom = 2026.09.00`、`material3`、`minSdk 26 / targetSdk 37`、`enableEdgeToEdge()`）为前提。
>
> **与 `01-design-system-and-motion.md` 的关系**：本文的 Token 名与数值已与 `01` 定稿对齐（`MangaMotion.fastSpatial/defaultSpatial/slowSpatial/fastEffects/defaultEffects/slowEffects`、`MangaShapes`、`MangaTypography`、`PALETTE_PRESETS` 四套种子），以 `01` 为唯一来源；本文只定义页面级映射。阅读器作为全屏沉浸路由，依赖 Phase 2 在 `MangaRoot` 中对 `reader/{id}` 去除外层 `padding` 并采用 `WindowInsets` 自行避让。

---

## 0. 设计总纲：本组页面的 M3 Expressive 语言

| 维度 | 本组页面的统一策略 |
| --- | --- |
| 色彩 | 不使用纯平铺背景：页面底色 `surface` / `surfaceContainerLowest`，内容承载面 `surfaceContainerLow`，悬浮 HUD 与底部面板 `surfaceContainerHigh`，最高层级 `surfaceContainerHighest`。阅读器保持纯黑画布（`Color.Black`），HUD 用深色半透明承载面。 |
| 形状 | 沿用 `01 §4.1` 的 `MangaShapes`：`extraSmall=4` / `small=8` / `medium=12` / `large=16` / `largeIncreased=20` / `extraLarge=28` / `extraLargeIncreased=32` / `extraExtraLarge=48` / `full=50%`；卡片主容器统一 24dp（`cardOuter`）、封面/内嵌主图 20dp 同心；设置分组容器 24dp + 内行 4dp（`01 §4.2` 规则 1）；阅读器顶部 HUD 胶囊 50%、底部多行 HUD 32dp、页码小胶囊 50%。 |
| 动效 | **空间变换**（位移/缩放/尺寸/共享形变）用 `MangaMotion` Spatial 弹簧（允许轻微过冲）；**视觉效果**（透明度/颜色）用 Effects 弹簧（不过冲）。列表项入场用 `fadeIn + slideInVertically`，stagger 上限 6 项、步进 20ms（总延迟 ≤100ms，同 `01`/`02`）。 |
| 触感 | 长按进入多选、进度条跨页刻度、双击缩放落定、主题色选中、门控确认：`HapticFeedbackType.LongPress` / `TextHandleMove`。 |
| 按压反馈 | 按 `01 §5.4`：卡片/胶囊按钮/颜色色块 `pressed` 缩放 `0.97f`（FAB `0.96f`、图标按钮 `0.94f`），使用 `MangaMotion.fastSpatial`，通过 `interactionSource.collectIsPressedAsState()` + `graphicsLayer` 实现，不改变布局尺寸。 |
| 无障碍 | 所有可点击元素触控区 ≥ `48dp`；阅读器 HUD、进度条、Switch、主题色色块、加载按钮补齐 `contentDescription` / `stateDescription` / `Role`；`FontScale 1.3x` 不裁切标题与按钮；尊重 `ANIMATOR_DURATION_SCALE == 0`（Reduce Motion）——自定义物理手势与无限动画降级为静态/淡入淡出。 |
| 自适应 | 手机竖屏为基准；`>= 600dp` 宽屏时 HUD 胶囊最大宽度 `560dp` 居中，底部面板 `sheetMaxWidth = 640dp`，Settings 内容 `widthIn(max = 720dp)` 居中，下载 Bento 切换为左右分栏。 |

### 0.1 复用动效 Token（与 `01 §5.2` 定稿一致）

```kotlin
object MangaMotion {
    // Spatial：位移/缩放/尺寸/形变，允许轻微过冲（MotionScheme.expressive）
    val fastSpatial    = spring<Float>(dampingRatio = 0.6f, stiffness = 800f)  // 按压、图标切换、选中/勾选弹入
    val defaultSpatial = spring<Float>(dampingRatio = 0.8f, stiffness = 380f)  // 卡片、进度条、平移归位
    val slowSpatial    = spring<Float>(dampingRatio = 0.8f, stiffness = 200f)  // 面板、HUD、大容器
    // Effects：颜色/透明度/遮罩，不过冲
    val fastEffects    = spring<Float>(dampingRatio = 0.8f, stiffness = 3800f) // 120ms 级颜色/淡入
    val defaultEffects = spring<Float>(dampingRatio = 0.8f, stiffness = 1600f) // 200ms 级淡入/遮罩
    val slowEffects    = spring<Float>(dampingRatio = 0.8f, stiffness = 200f)  // 大面积/主题过渡
}
```

> 需要 `Offset` 动画时使用 `Animatable(Offset.Zero, Offset.VectorConverter)`；若当前 Compose 版本无该 converter，退化为两个 `Animatable(0f)` 分别控制 `panX/panY`。全局使用 `MaterialExpressiveTheme(motionScheme = MotionScheme.expressive())`；需要固定短时长或 CSS/测试对齐时用 `tween`（fast≈120ms、default≈200ms）配合 `01 §5.3` 的 Emphasized easing，但命名仍引用 `MangaMotion` 同一套 token（不再另设旧别名）。

---

## 1. 阅读器 `ReaderScreen.kt`

### 1.1 现状行为契约（必须零回归）

现有 `ReaderScreen(container, galleryId, initialPage, navController)` 的隐藏逻辑较多，重设计只能改变「呈现与交互反馈」，以下行为必须原样保留：

| 行为 | 现状实现位置 / 细节 | 新设计中的承载 |
| --- | --- | --- |
| 起始页 | `initialPage >= 1` 用指定页；`0` 时按 `ReaderStartMode.RESUME` 查 `historyDao.find`，否则第 1 页 | 不变 |
| 离线优先 | 先查 `downloads.localPages(galleryId)` + `downloadDao.find`，本地页可读时直接用本地文件 / `content://`，不请求网络 | 不变，仍先于网络 |
| 进度落盘 | 翻页/滚动 400ms 防抖后 `history.record(ui, pageIndex, size)`；本地阅读用下载记录构造最小 `GalleryUi` | 不变；新 HUD 的拖拽与面板跳转也必须走 `recordPage` |
| 四种布局 | `PAGED_HORIZONTAL`、`PAGED_DOUBLE`（每屏两页按跨页推进）、`PAGED_VERTICAL`、`CONTINUOUS`（LazyColumn） | 不变，四套 Pager/Lazy 逻辑保留 |
| 阅读方向 | `settings.readerRtl`：横向 Pager `reverseLayout`，点击三分区左右映射交换 | 不变 |
| 点击分区 | 左 1/3 上一页、右 1/3 下一页、中间切换工具栏；放大后单击还原 | 放大时禁用翻页分区；单击还原改为弹簧动画；翻页/缩放动画中不响应区域点击 |
| 双击缩放 | 目标 `2.5x`，以双击点为中心平移；再次双击还原 | 改为弹簧动画驱动 `2.5x` 锚点缩放 + 边界钳制 |
| 双指缩放 | 放大层 `detectTransformGestures`，范围 `1x..5x`，接近 `1x` 自动归位 | 保留，松手后边界回弹 |
| 音量键翻页 | 根容器持焦点，`onPreviewKeyEvent` 拦 `VolumeUp/VolumeDown`，`settings.volumeKeyPaging` 可关 | 保留；打开底部面板时先释放/关闭再恢复焦点，沿用现有 `LaunchedEffect(pagePickerOpen)` |
| 底边上滑呼出面板 | `Initial` 阶段检测底边 `min(64dp, 15% 高度)` 起手、上滑 `24dp` 触发；`zoom > 1f`、面板已开、无页面时不触发 | 保留手势；新增按钮入口（HUD 网格按钮、底部页码胶囊点击） |
| 图片多图床回退 | `PageImage` 候选列表 `ImageProxyInterceptor.candidates(path, thumb=false)`，失败切下一主机，`t8` 兜底 | 保留；刷新态改为新 HUD 指示与淡入 |
| 刷新当前页 | `refreshTarget = stepRef.current()`，`refreshNonce++`，仅被点名页重建请求并叠加缓存 key | 保留；入口移入 HUD「更多」与快捷按钮（可保留原刷新按钮位置见 1.2） |
| 排版循环切换 | 双页 → 横滑 → 竖滑 → 连续 循环，写入 `settings.setLayout` | 保留；放 HUD 快捷按钮/更多菜单 |
| 页码显示 | `settings.showPageNumber` 控制原底部居中纯文本 | 改为可形变的底部页码胶囊，见 1.2/1.3 |
| 异常态 | 加载 `LoadingBox`、错误 `ErrorBox`（重试清空 paths 重载）、无页面 `noPages` 居中白字 | 改为暗色沉浸风格，功能不变 |
| 预加载 | `settings.preloadCount` 由 Pager/Lazy 相邻项 + `PageImage` 内窗口逻辑消费 | 保留；`beyondViewportPageCount` 可按 preload 上限收敛 |

### 1.2 视觉层级与两种状态

```
HUD 隐藏（默认）                          HUD 显示（点击屏幕中间 / 上滑面板后）
┌──────────────────────────────┐         ┌──────────────────────────────┐
│ [statusBar inset]            │         │  ╭────────────────────────╮  │  ← 顶部胶囊（滑入）
│                              │         │  │ ←   标题（单行省略）  ⋮ │  │
│                              │         │  ╰────────────────────────╯  │
│        全屏纯黑画布           │         │                              │
│        PageImage Fit         │         │        全屏纯黑画布           │
│                              │         │        PageImage Fit         │
│                              │         │                              │
│                              │         │  ╭────────────────────────╮  │  ← 底部胶囊（滑入）
│         ╭──────────╮         │         │  │ 12 / 48  ●──────────  ▦ │  │
│         │ 12 / 48  │ ← 页码胶囊        │  │  [＋]  [↻]  [⇄]  [⤢]   │  │
│         ╰──────────╯         │         │  ╰────────────────────────╯  │
│ [navBar inset]               │         │ [navBar inset]               │
└──────────────────────────────┘         └──────────────────────────────┘
```

- **纯黑画布**：始终 `Color.Black`，不受浅色主题影响；状态栏/导航栏图标在阅读器内保持浅色（由 `enableEdgeToEdge` + 页面 `SystemBarStyle` 或 `WindowInsetsControllerCompat` 处理；若 Phase 2 已统一则在 `MangaRoot` 处理）。
- **页码胶囊 ↔ 进度条胶囊的连续形变**：隐藏态底部居中的 `12 / 48` 小胶囊（`showPageNumber = true` 时存在，`48dp` 高点击区、视觉高度 `28dp`，`surface = Color.Black.copy(alpha = 0.35f)`、`labelMedium` 等宽数字 `FontFeatureSettings("tnum")`）点击可打开页码面板；HUD 显示时同一位置扩展为完整进度条胶囊（`AnimatedContent` / `animateContentSize` 或共享尺寸过渡）。`showPageNumber = false` 时隐藏态胶囊不存在，HUD 内进度条仍显示（不违背「阅读时不常驻页码」的意图，若希望严格隐藏可只在 HUD 显示时展示）。
- **顶部胶囊（HUD Top Capsule）**
  - 位置：`statusBarsPadding()` 后水平居中，距顶 `12dp`，宽 `fillMaxWidth().padding(horizontal = 16dp).widthIn(max = 560dp)`，高 `56dp`，`CircleShape`。
  - 底色：`surfaceContainerHigh.copy(alpha = 0.78f)`（深色主题下的深灰紫）；`API >= 31` 可叠加 `Modifier.blur` 实现背景模糊替代方案，低版本直接半透明 + 1dp 白色 12% 描边；投影使用低 elevation 或柔和阴影。
  - 内容：`[返回圆形 IconButton 40dp]` + `标题 titleSmall/bodyLarge 单行 Ellipsis` + `[更多 IconButton 40dp]`。标题过长时优先保标题，更多按钮固定右侧。
  - 更多菜单（`DropdownMenu`，圆角 `16dp`，`surfaceContainerHigh`）：`刷新当前页`、`切换排版（副标题显示当前布局名）`、`跳转页面`、`缩放/还原`（文案复用现有 `zoomIn/zoomOut`），必要时放「显示/隐藏页码」快捷入口（写入 `showPageNumber` 可选）。
- **底部胶囊（HUD Bottom Capsule）**
  - 位置：`navigationBarsPadding()` 后水平居中，距底 `12dp`，宽同顶部（`widthIn(max = 560dp)`），`RoundedCornerShape(32.dp)`，底色同顶部。
  - 第一行：`ReaderScrubber`（1.4 节），左侧页码 `12 / 48`，轨迹占满剩余宽度，右侧 `页码面板` 图标按钮（网格/图片图标，`48dp` 触控区）打开缩略图面板。
  - 第二行：4 个快捷操作，以 `FilledTonalIconButton`（或胶囊内透明 IconButton，40dp 视觉 / 48dp 触控）排布：`缩放（Icons.Filled.ZoomIn/ZoomOut）`、`刷新（Refresh）`、`切换排版（Autorenew 带轻微旋转过渡）`、`跳转页面（Grid/PhotoLibrary）`；可只保留前 3 个并把跳转页面放在进度条右侧。按钮间距 `4dp`，整行高度 `44dp`。
  - 放大状态（`zoom > 1.01f`）时，底部胶囊额外显示 `2.5×` 缩放 pill（可点击还原），快捷区「缩放」变为 `ZoomOut`。
- **遮罩层**：HUD 显示时不再需要整条 55% 黑条；改为顶部/底部局部 `Brush.verticalGradient` 渐隐（顶部 `Black 55% -> 透明` 高约 `120dp`，底部反向高约 `160dp`），透明度随 HUD 显隐做 `defaultEffects` 动画，避免中间画面被压暗。

### 1.3 自动显隐状态机与弹簧动效

```kotlin
// 阅读器 HUD 状态（放在 ReaderScreen 顶部，或提取为 ReaderHudState）
var hudVisible by remember { mutableStateOf(true) }       // 初始显示 1 次，随后自动隐藏
var lastInteraction by remember { mutableIntStateOf(0) }  // 任意交互 +1 重置计时
var hudPinned by remember { mutableStateOf(false) }        // 拖拽进度条 / 打开菜单 / 打开面板时暂停计时
```

- **回到隐藏的时机**
  1. 进入阅读器后默认 `hudVisible = true`，若 3 秒内无交互自动隐藏（`LaunchedEffect(hudVisible, lastInteraction, hudPinned)`：`if (hudVisible && !hudPinned) { delay(3000); hudVisible = false }`）。
  2. 单击屏幕中间（`zoom == 1f`）切换 `hudVisible`；单击左右 1/3 翻页时，若 HUD 处于显示态则先收起并执行翻页（或按现行为翻页同时保留 HUD？建议：翻页也重置计时并保持显示 1.2s 后隐藏，便于连续翻阅；隐藏态翻页不主动弹出 HUD，避免打扰）。
  3. 点击 HUD 外部任意区域（HUD 显示时）收起；HUD 内按钮点击不收起（`lastInteraction++` 重置计时）。
  4. 拖拽进度条、页码面板打开、更多菜单打开、`zoom > 1f` 时：暂停自动隐藏；结束后（拖拽松手 600ms 后）恢复计时。
  5. 音量键翻页：不主动弹出 HUD；若 HUD 可见则刷新计时并让页码数字做一次轻量 `scaleIn` tick。
- **弹簧动效参数**

| 元素 | 进入 | 退出 |
| --- | --- | --- |
| 顶部胶囊 | `slideInVertically(MangaMotion.slowSpatial) { -it }` + `fadeIn(tween(160, delayMillis = 40))` | `slideOutVertically(MangaMotion.fastSpatial) { -it }` + `fadeOut(tween(110))` |
| 底部胶囊 | `slideInVertically(MangaMotion.defaultSpatial) { it }` + `fadeIn(tween(160, delayMillis = 60))` | `slideOutVertically(MangaMotion.fastSpatial) { it }` + `fadeOut(tween(110))` |
| 底部页码胶囊（隐藏态） | `fadeIn(tween(180, delayMillis = 120)) + scaleIn(initialScale = 0.9f, animationSpec = MangaMotion.fastSpatial)` | `fadeOut(tween(100))` |
| 上下渐变遮罩 | `animateFloatAsState(if (hudVisible) 1f else 0f, MangaMotion.defaultEffects)` | 同左 |
| HUD 内数字跨页 | `AnimatedContent` 翻页方向 `slideInVertically + fadeIn`，`MangaMotion.fastSpatial` | `slideOutVertically + fadeOut` |

> 实现方式：用 `AnimatedVisibility(visible = hudVisible, enter = ..., exit = ...)` 包裹两个胶囊；`HUD` 的点击命中与手势层不冲突：HUD 作为独立子层叠在 Pager 之上，仅其自身区域消费点击。注意 HUD 的 `graphicsLayer` 位移动画不改变 `pointerInput` 根容器尺寸，避免手势区抖动。

### 1.4 可拖拽进度条 `ReaderScrubber`

**组件签名**

```kotlin
@Composable
fun ReaderScrubber(
    currentPage: Int,          // 0-based 当前页（双页为跨页首页）
    totalPages: Int,           // 总页数
    label: String,             // 当前页标签，如 "12 / 48" 或 "12-13 / 48"
    reversed: Boolean,         // RTL 时进度方向反转，与翻页方向一致
    onScrub: (Int) -> Unit,    // 拖拽中的预览页回调（可只更新气泡，不跳页）
    onScrubStart: () -> Unit,  // 暂停 HUD 自动隐藏
    onScrubEnd: (Int) -> Unit, // 松手：跳页 + 恢复计时
    modifier: Modifier = Modifier,
)
```

**视觉与尺寸**

- 容器高度 `40dp`（触控区 `48dp`），左侧页码文本宽 `72dp`（等宽数字 `tnum`），右侧图标按钮 `40dp`，中间轨迹可用宽度自适应。
- 轨道常态高 `4dp`、`RoundedCornerShape(50)`，未填充 `onSurface.copy(alpha = 0.28f)`，已填充 `primary`（深色 HUD 内用 `inversePrimary` 保证对比度，不硬编码色值）；拖拽/悬停时轨道高 `8dp`、`primaryContainer` 高亮。
- 滑块拇指常态 `12dp` 圆点（`primary`/白色），拖拽时通过 `animateDpAsState(fastSpatial)` 放大到 `20dp` 并带 `2dp` 外圈光晕；非拖拽且未聚焦时可隐藏拇指以保持简洁，仅在拖动时出现（但仍保持 `48dp` 触控区域）。
- 拖拽气泡：拇指正上方 `Surface(CircleShape, color = inverseSurface)` 显示目标页 `12 / 48`，`labelMedium`，`inverseOnSurface` 文本；随拇指位置水平移动并自动避开容器左右边界；气泡 `scaleIn(fastSpatial)` 出现。
- 拖动轨迹起始端可显示一枚 `2dp` 的当前页刻度（总页数 ≤ 60 时每隔页绘制短刻度，避免过密；`Canvas` 内按 `totalPages` 抽稀为最多 40 条）。
- RTL：`reversed = settings.readerRtl`（仅横向翻页布局与双页受 RTL 影响；竖滑/连续可不反转，与翻页方向一致即可）。进度计算 `fraction = if (reversed) 1f - p / lastIndex else p / lastIndex`。

**手势与交互**

- 使用 `pointerInput(totalPages, reversed)` + `detectHorizontalDragGestures`（或 `awaitEachGesture` 统一处理 tap + drag）：按下即进入 `dragging = true`，计算页面 `target = ((x / width) * lastIndex).roundToInt().coerceIn(0, lastIndex)`；拖动过程中**不**触发 `stepRef.jump`，仅通过 `onScrub(target)` 更新气泡；若 `target` 变化则 `haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)` 并可选让气泡/页码 tick 一次。
- 松手：`dragging = false`，调用 `onScrubEnd(target)`；`ReaderScreen` 中 `onScrubEnd` 调 `stepRef.jump(target)`，并 `lastInteraction++`。
- 轻点轨道（未拖动）：直接跳转到点击位置对应页，气泡闪一下随即消失。
- 双页布局：`targetPage` 映射到跨页 `spread = page / 2`；`onScrub` 预览标签显示 `12-13 / 48`；`stepRef.jump` 内部已做 `/2` 映射，保持不变。
- 连续滚动布局：`jump` 若目标距离当前页 `> 20` 页则 `scrollToItem` 直接定位，否则 `animateScrollToItem`（避免长距离飞行动画耗时）；其余布局统一 `animateScrollToPage`，动画规格用 `MangaMotion.defaultSpatial`（`PagerState.animateScrollToPage(page, animationSpec = ...)` 或通过 `stepRef` 的自定义实现）。
- 语义：`Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo(currentFraction, 0f..1f); contentDescription = s.reader.progress; setProgress { ... } }`，并支持 TalkBack 的左右滑增/减页（`CustomAccessibilityAction` 或 `setProgress` 回调）。
- 边界：`totalPages <= 1` 时禁用拖动并降透明度；`paths` 为空或错误态不渲染 HUD 内进度条。

**与现有 `stepRef` 的衔接**

`stepRef` 当前提供 `handler(Int)`、`jump(Int)`、`current(): Int`。新组件直接复用：
- `current()` 给出 `currentPage`（双页为跨页首页）；
- `onScrubEnd(target)` → `stepRef.jump(target)`；
- 进度条旁显示的数字由 `currentPage` 与布局推导（双页 `cur..end`，其余 `cur+1`）；
- 记录进度仍由各布局内 `LaunchedEffect(pagerState.currentPage)` 的 400ms 防抖完成，不新增写入路径。

### 1.5 底部缩略图页码面板 `PageThumbnailSheet`

将现有纯数字九宫格 `PagePickerSheet` 升级为带缩略图、页码胶囊和当前页定位的面板；继续使用 `ModalBottomSheet`（与收藏/下载筛选面板一致的圆角与 `sheetMaxWidth = 640.dp`）。

**结构与视觉**

```
╭──────────────────────────────────────────────╮
│              ▔▔▔ 拖拽把手 ▔▔▔                 │
│  跳转到页面                    共 48 页 · 当前 12  ✕ │
│  [ 12 / 48  ●────────────────────────── ]      │  ← 迷你 ReaderScrubber（可拖拽）
│  ┌─────┐ ┌─────┐ ┌─────┐ ┌─────┐             │
│  │ 01  │ │ 02  │ │ 03  │ │ 04  │  …          │  ← 2:3 缩略图网格
│  └─────┘ └─────┘ └─────┘ └─────┘             │
│  （当前页 2dp 主色描边 + 轻微放大 + 页码徽章）    │
│  [navBar inset + 12dp]                        │
╰──────────────────────────────────────────────╯
```

- **面板**：`ModalBottomSheet(onDismissRequest, sheetState, sheetMaxWidth = 640.dp)`；`sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)`，默认半展开（内容高于屏幕 60% 时），拖到全屏可浏览更多缩略图；`dragHandle` 使用 M3 默认（胶囊形把手）或自定义 `36dp × 4dp` 圆角。背景 `surfaceContainerLow`，顶部圆角 `28dp`。
- **头部行**：左侧 `跳转到页面`（`titleLarge`），右侧 `共 48 页 · 当前 12`（`labelMedium`，`onSurfaceVariant`）+ `关闭`图标按钮 `48dp`；头部在面板滚动时固定（放在 `LazyVerticalGrid` 外）。
- **迷你进度条**：复用 `ReaderScrubber` 的紧凑版本（无快捷按钮、高度 `36dp`、气泡可省略，直接显示页码），用于大总页数（> 200 页）时快速粗定位；松手后网格 `animateScrollToItem` 到目标页，不立即关面板（让用户确认后再点缩略图，或松手即跳并在面板保留——建议：拖拽只滚动网格定位，点缩略图才跳页关闭，避免误触退出阅读）。
- **缩略图网格**：`LazyVerticalGrid(columns = GridCells.Adaptive(minSize = 84.dp), contentPadding = PaddingValues(horizontal = 16.dp, bottom = 24.dp), horizontalArrangement = spacedBy(8.dp), verticalArrangement = spacedBy(10.dp))`；每个缩略图 `aspectRatio(0.70f)`、`RoundedCornerShape(12.dp)`，`key = { index }`。
  - 图片来源：本地页直接 `File(path)` / `content://`；在线页复用 `ImageProxyInterceptor.candidates(path, thumb = true)` 的首个候选（与 `GalleryThumb` 相同的候选策略，失败可静默用占位）。使用 Coil `ImageRequest.Builder(context).data(model).size(160, 224)` 降低解码内存；`AsyncImage(contentScale = ContentScale.Crop, crossfade(true))`。
  - 占位/错误：`surfaceContainerHighest` 柔色块 + 页码文本；加载成功后 `fadeIn`。
  - 页码徽章：左下角 `Surface(CircleShape/RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.62f))` 内白色 `labelSmall` 数字，点击热区是整个卡片（`>= 84dp` 宽）。
  - 当前页：外框 `2.dp` `primary` 描边 + `scale 1.04f`（`fastSpatial` 入场）+ 页码徽章变为 `primary` 底 `onPrimary` 字；其余页 `alpha 0.86f`，滚动时不做复杂变换以保持性能。
  - 点击：`haptic.performHapticFeedback(LongPress)` → `onPick(index)`（`pagePickerOpen = false; stepRef.jump(index)`）；面板随 `AnimatedVisibility`/Sheet 动画收起。
- **打开时定位**：`rememberLazyGridState(initialFirstVisibleItemIndex = (currentPage - 2).coerceAtLeast(0))`；`LaunchedEffect(Unit)` 内 `animateScrollToItem((currentPage - 2).coerceAtLeast(0))` 让当前页出现在可视区第二行附近，避免顶部被裁切。
- **触发入口**（保持并扩充）：
  1. 原有屏幕底边上滑手势（1.1 节细节保留，触发阈值 `24dp`，触发时 `haptic(LocalHapticFeedback)` 并 `pagePickerOpen = true`）；
  2. HUD 底部胶囊的页码面板按钮 / 进度条右侧网格按钮；
  3. 隐藏态页码胶囊点击（若存在）；
  4. 面板关闭后沿用 `LaunchedEffect(pagePickerOpen)` 把焦点还给阅读器根容器，音量键继续可用。
- **禁用条件**：`zoom > 1f` 时不触发底边上滑；`pagePickerOpen` 时不再触发；无页面/错误/加载中不显示入口；打开面板时暂停 HUD 自动隐藏。

### 1.6 双击缩放 / 双指缩放 / 平移

**目标**：替换 `zoom = target; panX = ...; panY = ...` 的瞬时跳变，改为物理弹簧驱动的锚点缩放，并修正平移越界。

**状态**

```kotlin
val zoomAnim = remember { Animatable(1f) }
val panAnim = remember { Animatable(Offset.Zero, Offset.VectorConverter) } // 或两个 Float Animatable
val zoom = zoomAnim.value
var gestureZooming by remember { mutableStateOf(false) } // 手势进行中直接写值，不播放弹簧
```

- **双击放大**（在 `detectTapGestures(onDoubleTap = { point -> ... })` 中）：
  - 若当前 `zoom > 1.01f`：`scope.launch { launch { zoomAnim.animateTo(1f, MangaMotion.slowSpatial) }; launch { panAnim.animateTo(Offset.Zero, MangaMotion.slowSpatial) } }`。
  - 否则：目标 `target = 2.5f`；先按点击点计算锚点偏移，再钳制：
    ```kotlin
    val center = Offset(size.width / 2f, size.height / 2f)
    val rawPan = Offset((center.x - point.x) * (target - 1f), (center.y - point.y) * (target - 1f))
    val maxX = size.width * (target - 1f) / 2f
    val maxY = size.height * (target - 1f) / 2f
    val pan = Offset(rawPan.x.coerceIn(-maxX, maxX), rawPan.y.coerceIn(-maxY, maxY))
    scope.launch {
        launch { zoomAnim.animateTo(target, MangaMotion.defaultSpatial) }
        launch { panAnim.animateTo(pan, MangaMotion.defaultSpatial) }
    }
    ```
  - 动画期间设置 `isTransformAnimating = true`，点击分区/双击暂时忽略（用 `zoomAnim.isRunning` 或状态标志）。
  - 缩放落定后 `haptic(LongPress)`；底部 HUD（若可见）显示 `2.5×` pill；`zoom > 1f` 时挂载手势拖动层（现状保留：仅放大后挂 `detectTransformGestures`，避免吞掉 Pager 滑动）。
- **双指缩放/平移**：`detectTransformGestures` 中：
  - `val next = (zoomAnim.value * gestureZoom).coerceIn(1f, 5f)`
  - 直接把新值写入 `zoomAnim` / `panAnim`（`snapTo`）避免每帧触发弹簧；`pan += panChange` 后立即用 `maxX/maxY` 钳制；`next <= 1.01f` 时归位到 `1f / Offset.Zero`。
  - 松手（`detectTransformGestures` 无 onEnd：可用 `awaitEachGesture` 或在手势循环结束后统一 settle）：若 `zoom <= 1f` 则 `animateTo(1f)` + pan 归零；否则把 pan 钳制到合法范围并 `animateTo(clampedPan, defaultSpatial)`；若超过 `5f` 被钳制到 `5f` 可直接保留。
- **单击**：`zoom > 1f` 时改为弹簧还原（`scope.launch` 两个 `animateTo`），不再瞬时设值；`zoom == 1f` 时维持三分区翻页/中间切 HUD。
- **渲染**：沿用单层 `graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y; transformOrigin = TransformOrigin.Center }` 包裹页面容器；`graphicsLayer` lambda 内读取 `zoomAnim.value` / `panAnim.value` 以跳过重组，只重绘。注意与现有一致：放大层叠在页面容器外层，`pointerInput(reverse)` 不应以 `zoom` 为 key 导致手势检测器在缩放动画中重启；改用 `rememberUpdatedState` 读取最新缩放/方向。
- **手势冲突**：缩放动画进行中或 `zoom > 1f` 时：底边上滑不触发面板；根点击层不响应三分区翻页；Pager 的横向滑动被放大后的拖动层消费（同理竖向/连续滚动）。缩放还原后自动恢复。
- **Reduce Motion**：`zoomAnim` 使用 `defaultSpatial` 或直接 `snapTo`；保持锚点计算不变。

### 1.7 翻页动效（四种布局）

**通用原则**：只对滚动容器内的页面内容做 `graphicsLayer` 变换（在 `draw`/`graphicsLayer` 块内读取偏移，避免重组）；`reverseLayout`/RTL 下取偏移绝对值，保证方向无关。

- **横向单页 `PAGED_HORIZONTAL`**：
  - `HorizontalPager(state, reverseLayout = reverse, key = { it }, beyondViewportPageCount = settings.preloadCount.coerceAtMost(2))`
  - 每页内容包裹：
    ```kotlin
    val absOffset = (((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue)
        .coerceIn(0f, 1f)
    Modifier.graphicsLayer {
        val scale = lerp(1f, 0.92f, absOffset)
        scaleX = scale; scaleY = scale
        alpha = lerp(1f, 0.45f, absOffset)
        translationX = -absOffset * size.width * 0.04f * sign // 轻视差，方向随偏移符号
    }
    ```
  - 翻页落定使用弹簧：`rememberPagerState` 搭配 `PagerDefaults.flingBehavior(state = pagerState, pagerSnapDistance = PagerSnapDistance.atMost(1), snapAnimationSpec = MangaMotion.defaultSpatial)`（具体参数名以当前 compose-foundation 版本为准）；快速甩动最多跨 1 页，避免长距离连翻丢失落点。
- **双页跨页 `PAGED_DOUBLE`**：同一套 `absOffset` 变换作用于跨页容器（缩放略小 `0.94f -> 1f`），左右两页分别在 `Row(weight 1f)` 内保持现有 `PageImage`；跨页动画不单独旋转/卷曲，保证阅读清晰。
- **竖向翻页 `PAGED_VERTICAL`**：`VerticalPager` 同样按偏移做 `alpha 1f -> 0.5f`、`translationY = offset * 24.dp.toPx()`、`scale 0.96f -> 1f`，观感更克制。
- **连续滚动 `CONTINUOUS`**：不逐项做缩放/透明度（大列表会掉帧且阅读干扰大）；保留 `LazyColumn(key = { index })`，仅对关键动态追加 `Modifier.animateItem()`（用于刷新重建/布局更新）；页面进入时保留 `PageImage` 的成功淡入。可对可见页加极轻的上下 `12dp` 视差（`graphicsLayer` 内基于 `state.layoutInfo` 计算，可选，默认关闭）。
- **图片加载过渡**：`AsyncImage` 加载成功时用 `animateFloatAsState(alpha 1f, defaultEffects)` 从 `0.0f -> 1f` 淡入（仅在首次成功时，避免快速滑动时闪烁）；刷新当前页时保持原有小转圈，但样式改为暗色 `CircularProgressIndicator(color = Color.White.copy(alpha = 0.85f), strokeWidth = 2.5.dp)`，并在 HUD 的刷新按钮上加旋转进度/禁用态。
- **Reduce Motion**：若系统动画缩放为 0，关闭页面缩放/位移变换，仅保留 `fadeIn(tween(0))` 式瞬时切换（`graphicsLayer` 参数保持默认值）。

### 1.8 加载 / 刷新 / 错误与页面细节

- **加载态**：纯黑背景 + 居中三颗 `6dp` 圆点脉冲（或 `CircularProgressIndicator` 弱化为白色 70%）；避免闪光白屏。首次加载时 HUD 仍可返回（顶部胶囊或系统返回）。
- **错误态**：沿用 `ErrorBox` 行为，在纯黑容器内以 `Surface(surfaceContainerHigh, 24dp)` 深色卡片呈现消息 + `重试` `FilledTonalButton`（点击清空 `paths` 重载，逻辑不变）；返回按钮保留。
- **无页面**：`noPages` 居中白字，`bodyLarge`，可加图标弱提示。
- **刷新当前页**：`refreshTarget = stepRef.current(); refreshNonce++` 逻辑不变；`PageImage` 内的 `refreshing` 只在 `refreshKey > 0` 时显示小转圈，位置居中；刷新完成淡入替换。
- **页码标签**：双页仍显示 `cur` 或 `cur-end`；横/竖/连续显示 `cur+1`；标签统一等宽数字 `tnum`。
- **内存与性能**：`PageImage` 的 `remember(path, isLocal, refreshKey)` 等逻辑不变；缩略图面板的 Coil 请求指定小尺寸；阅读器页面不持有缩略图模型。

### 1.9 组件拆分与落地位置

| 文件（新增） | 内容 |
| --- | --- |
| `ui/screens/reader/ReaderHud.kt` | `ReaderHudState`（或用 `rememberSaveable` 状态 holder）、`ReaderTopCapsule`、`ReaderBottomCapsule`、自动显隐 `LaunchedEffect` 与 `AnimatedVisibility` 规格 |
| `ui/screens/reader/ReaderScrubber.kt` | 可拖拽进度条 + 气泡 + 语义；`ReaderScrubberCompact` 供面板复用 |
| `ui/screens/reader/PageThumbnailSheet.kt` | 缩略图页码面板（替代 `PagePickerSheet`）；保留私有或迁入公共组件均可，需保证与 `ReaderScreen` 同包可见性 |
| `ui/screens/reader/ReaderTransformState.kt` | `zoomAnim`/`panAnim`、锚点计算、钳制与手势 settle 辅助函数（纯逻辑可单测） |
| `ReaderScreen.kt`（Phase 3 落地时再改） | 接入新组件，保留签名与 1.1 节契约；`overlay` 替换为 `hudVisible` + `lastInteraction`；`PagePickerSheet` 替换为 `PageThumbnailSheet` |

> 若希望阅读器状态更易测试，可把 `hudVisible/lastInteraction/zoomAnim/panAnim` 收进 `ReaderUiState` 类（`remember { ReaderUiState() }`），但不引入 ViewModel，不改数据层。

### 1.10 阅读器验收清单

- [ ] 四种布局均能正常翻页/滚动，RTL 方向与点击三分区一致。
- [ ] HUD 初始显示，3s 无操作自动隐藏；单击中间切换；拖拽进度条/打开面板/更多菜单/缩放时不会中途消失。
- [ ] 顶部/底部胶囊以弹簧滑入滑出，无硬切；上下渐变压暗不遮挡页面中心。
- [ ] 进度条可拖拽、可点击、RTL 方向正确；拖拽气泡页码准确；松手跳跃目标正确并写入历史进度；双页标签显示 `12-13 / 48`。
- [ ] 页码面板展示真实缩略图（本地页与在线页都正常），当前页有高亮且开面板时定位到当前页附近；点缩略图跳页并关闭面板；音量键焦点恢复。
- [ ] 底边上滑仍能呼出面板；放大状态、面板已开时不误触发。
- [ ] 双击以点击点为锚缩放至 2.5x（弹簧动画），越界方向被钳制；再次双击/单击还原；双指缩放 1x–5x 松手回弹；放大后拖动不露出黑边空白（在视口允许范围内）。
- [ ] 刷新当前页仍只重绘当前页；多图床失败自动切换；加载/错误/无页面三态正确。
- [ ] 系统动画关闭（Reduce Motion）时无异常卡顿/黑屏；TalkBack 可读出进度条与面板页码；1.3x 字体下 HUD 标题截断不撑破胶囊。

---

## 2. 收藏 `FavoritesScreen.kt`

### 2.1 现状契约

- 数据：`favorites.observeAll()`、`observeFolderCounts()`、`account.auth`、`settings.settingsFlow`；本地筛选 `Folder` + `FavoriteFilter`（日期/首字母/作者/分类），`rememberSaveable` 保留。
- 多选：长按进入多选；返回键退出（`BackHandler`）；多选时顶栏显示 `selectedCount`、批量下载（`downloadSelected` 逐本拉详情入队，按 `foregroundDownloads` 启 `DownloadService`）、批量取消收藏（确认弹窗 + 可选云同步推送）；`selecting = selectedEntries.isNotEmpty()`。
- 视图：`FavoritesViewMode.GRID`（默认）/`LIST`，持久化在 `settingsRepo.setFavoritesViewMode`。
- 顶栏：非多选时显示账号同步（已登录时）、筛选（带 activeCount Badge）、视图切换、账号入口；多选时只显示退出 + 批量操作。
- 空态：`favorites.empty`（无任何收藏）与 `noFilterResult`（筛选无结果 + 清除按钮）。
- 筛选面板：`ModalBottomSheet` 全部条件逻辑保留。

### 2.2 视觉与动效重设计

**网格卡片（`FavoriteCard`）**
- `Card`/`Surface` 颜色 `surfaceContainerLow` 或透明封面卡；外层圆角 `24dp`；封面 `aspectRatio(0.70f)`、`RoundedCornerShape(20.dp)`（与外层卡片 `4dp` 内边距形成 24/20 同心圆角，同 `GalleryCard`）。
- 标题 `bodyMedium`（2 行省略），元信息 `labelSmall` 使用 `onSurfaceVariant`；可用 `surfaceContainerHighest` 小圆角 tag 展示页数/收藏数，替代单调的纯文本行。
- 收藏状态不再只画一个 `10dp` 圆点：改为右上角 `32dp` 圆形徽章（`surfaceContainerHighest @ 92%` + `Icons.Filled.Favorite` `favoriteAccent`/`tertiary` 实心心形；`selected` 时优先显示勾选态），与 `01 §2.5` 及 `GalleryCard` 升级保持一致（可复用公共组件）。
- 按压缩放 `0.97f`（`fastSpatial`），长按 `haptic(LongPress)`。
- 选中态（对齐 `01 §2.5` / 02 §2.2）：卡片缩放到 `0.96f`，封面叠 `scrim @ 35%` 蒙层（alpha 0→1，`fastEffects`），右上角徽章形变为 `primary / onPrimary` 的 `32dp` 圆形勾选并从中心 `scaleIn(0f)` 弹入（`fastSpatial`）；列表行选中时背景过渡到 `primaryContainer` 并加 `1.5dp` `primary` 描边（`animateColorAsState` + `animateDpAsState` 不可行动画时用 `border` 宽度动画需谨慎，可用 `drawBehind` 画描边）。
- 入场：可见项 `fadeIn(tween(200, delayMillis = min(index, 6) * 20)) + slideInVertically(defaultSpatial) { it / 12 }`（stagger 上限 6 项、步进 20ms，总延迟 ≤100ms，同 `01`/`02`）；仅在视图切换或首次加载时触发，滚动回收复用项不重播（用 `key` + `remember` 标记）。

**列表行（`FavoriteRow`）**
- 卡片化：`Surface(shape = RoundedCornerShape(24.dp), color = surfaceContainerLow)`，`fillMaxWidth`，内边距 `12dp`；缩略图 `60dp × 84dp` 圆角 `12dp`（`24 − 12 = 12` 同心）；标题 `bodyLarge`/`bodyMedium` 强调，原名 `labelSmall onSurfaceVariant` 一行省略；元数据分两行（页数/收藏数、收藏日期 · 收藏夹）颜色弱化。
- 多选态：复选图标替换为 `AnimatedContent(targetState = selected)` 在 `RadioButtonUnchecked` 与 `CheckCircle` 之间缩放+淡入切换；整行在 `selectionActive` 时右侧预留 `32dp` 选中指示空间（用 `AnimatedVisibility` 展开，避免文字跳动）。
- 行入场同网格，延迟按 index 上限 6 项（20ms 步进）。

**视图切换（列表 ⇄ 网格）**
- 共用 `ViewModeToggle` 组件（收藏/下载复用）：图标按钮 `48dp`，图标用 `AnimatedContent(targetState = isGrid, transitionSpec = { (fadeIn(tween(160)) + scaleIn(spring(.7f, 320f))) togetherWith (fadeOut(tween(100)) + scaleOut(0.8f)) })` 做形变，切换时 `haptic` 轻微反馈。
- 内容容器切换：
  ```kotlin
  AnimatedContent(
      targetState = grid,
      transitionSpec = {
          (fadeIn(tween(220, delayMillis = 40)) +
              slideInVertically(MangaMotion.defaultSpatial) { it / 16 })
              .togetherWith(fadeOut(tween(120)) + scaleOut(0.97f))
              .using(SizeTransform(clip = false))
      },
      label = "favorites-view-mode",
  ) { isGrid -> if (isGrid) FavoriteGrid(...) else FavoriteList(...) }
  ```
- 状态：分别用 `rememberLazyGridState()` / `rememberLazyListState()`，切换前后保留各自滚动位置；`rememberSaveable` 持久化当前模式走现有 `settingsRepo`，不额外引入本地状态。
- 性能：`AnimatedContent` 切换只保留可见子项；避免对全部 item 加无限动画。

**多选态形变顶栏 `MorphingSelectionTopBar`**
- 非多选态：`TopAppBar`（大标题 `收藏（N）` 使用 `titleLarge`/`headlineSmall` 强调，`surface` 背景透明/随滚动 tonal） + 右侧操作：同步（仅已登录）、筛选（Badge 数字用 `scaleIn` 动画）、`ViewModeToggle`、账号。可切换 `sync` 加载时图标旋转/替换为小 `CircularProgressIndicator`。
- 进入多选：
  - 顶栏容器颜色 `animateColorAsState(if (selecting) surfaceContainerHigh else surface)`；高度/内边距保持 `TopAppBar` 稳定，内部内容用 `AnimatedContent(targetState = selecting)` 做横向形变：
    - 左侧：普通态无导航图标（或占位）→ 多选态 `Close` 圆形 `FilledTonalIconButton`（`surfaceContainerHighest`），`scaleIn(fastSpatial)`；
    - 标题：`收藏（N）` → `已选 3 项`，`slideInVertically + fadeIn` 以 `defaultSpatial` 交叉切换；
    - 右侧操作：普通操作组整体 `fadeOut + scaleOut(0.92f)`；`Download` 与 `Delete` 两个 `FilledTonalIconButton` 依次 `scaleIn(fastSpatial)` 入场（`Delete` 用 `errorContainer` 色调，`Download` 用 `primaryContainer`），批量下载进行中显示旋转指示并禁用。
  - 文件夹 `FilterChip` 行与活动筛选条：多选时用 `AnimatedVisibility(visible = !selecting, enter = fadeIn + expandVertically, exit = fadeOut + shrinkVertically)` 收起，把垂直空间让给列表（列表随之平滑上移，`animateContentSize` 或由 Column 自动布局 + 动画项位置过渡）。
  - 退出多选（点 Close / 返回 / 取消最后一项）：反向播放同一动效；顶栏背景色平滑恢复。
- 退出多选后 `selection = emptySet()`；列表项勾选态同步归零。
- 顶栏高度与状态栏避让保持 `TopAppBar` 规范；所有图标按钮 `48dp` 触控。

**筛选与文件夹**
- 文件夹 chip 行保留 `LazyRow`；选中 chip 使用 `FilterChip` 默认 M3 样式，folder 图标 `16dp`，chip 圆角 `8dp`；行尾加渐隐遮罩提示可横向滚动（`Brush.horizontalGradient` 或 `Modifier.drawWithContent`），无内容时不显示。
- 活动筛选条保留，`InputChip` 样式统一圆角 `8dp`；点击移除时列表平滑重排（`Modifier.animateItem()` 如可用）。
- 筛选面板：沿用现逻辑与 `FilterDateRangeDialog`；视觉套用新圆角（`sheetMaxWidth = 640.dp`，内部标题 `titleLarge`，分区标题 `titleSmall primary`，底部 `Done` 按钮 `52dp` 圆角 `full`/`16dp`）。
- 批量删除确认弹窗：`AlertDialog` 使用 M3 默认圆角与 `error` 确认文字；保留标题最多列 5 项逻辑。

**空态与加载**
- `favorites.empty`：渐变/柔色插图区（`Icons.Filled.FavoriteBorder` 64dp 放在 `primaryContainer` 大圆角底上）+ 文本；`noFilterResult`：文本 + `清除筛选` 按钮（保留当前重置逻辑）。可复用升级后的 `EmptyBox`（若 Phase 2 提供带图标版本，传入文案即可）。

### 2.3 收藏页验收清单

- [ ] 列表/网格切换有平滑过渡与图标形变；重启后保持上次模式；各自滚动位置尽量保留。
- [ ] 长按进入多选有触感；顶栏背景/标题/操作按钮形变顺滑，无布局跳动；返回键先退出多选。
- [ ] 多选时筛选/文件夹行收起，退出多选后恢复；选中蒙层与勾选弹簧动画正确。
- [ ] 批量下载、批量取消收藏（含云端推送失败容错）、Snackbar 文案与进度逻辑与现状一致。
- [ ] 文件夹筛选、日期/首字母/作者/分类筛选、活动筛选条清除、无结果重置全部保留。
- [ ] 同步失败提示、Badge 计数、账号入口跳转正常；空态/无筛选结果态正常。

---

## 3. 下载 `DownloadsScreen.kt`

### 3.1 现状契约

- 数据：`downloads.observeAll()`、`settings.settingsFlow`、`scanProgress`；筛选 `DownloadFilter`（日期/首字母/作者/分类/状态），按状态分桶顺序：`RUNNING → QUEUED → PAUSED → FAILED → DONE`。
- 汇总：`total`（全部）、`visible`（筛选后）、`active`（RUNNING+QUEUED 数量）、`visibleBytes`（筛选后字节和）、`pendingMetadata`（`isMissingMetadata` 数量）、`canResume = active == 0 && any PAUSED`；`SummaryBar` 提供暂停全部 / 继续全部。
- 扫描：进入页面 `autoScan()`（仓库 5 分钟节流）；手动扫描 `requestScan()`；`ScanProgressBar` 显示 `enriching` 或扫描中进度条；扫描结果 Snackbar（`scan.manual || changes > 0`）。
- 视图：`DownloadsViewMode.LIST`（默认）/`GRID`，`settingsRepo.setDownloadsViewMode`。
- 行为：点击已完成条目或点击阅读打开 `reader/{id}?page=max(1, donePages)`；未完成条目点击/按钮切换暂停/继续（按 `foregroundDownloads` 启 `DownloadService`）；删除确认弹窗区分普通下载与本地导入；网格卡片长按/更多菜单包含阅读、暂停/继续、重新获取信息（缺元数据时）、删除。
- 筛选面板与活动筛选条、无筛选结果状态保留。

### 3.2 顶部 Bento 概览卡 `DownloadBentoCard`

替代现有单行 `SummaryBar`（`surfaceContainerHigh` 灰条 + `InfoChip`），成为页面顶部的「Bento 格」数据卡，内容全部由现有数据计算，不新增数据层。

```
手机竖屏（默认）                               宽屏 >= 600dp
┌──────────────────────────────────────┐      ┌───────────────────────┬──────────────┐
│  进行中                       ▁▂▅▃▆  │      │  进行中        2      │ 占用空间      │
│  2 个任务  ·  当前显示 18/24          │      │  ▁▂▅▃▆  共 24 本     │ 512 MB       │
│  总进度 ●██████████░░░░  62%  [⏸]    │      │  ●██████████ 62% [⏸] │ ─────────────│
├───────────────────┬──────────────────┤      ├───────────────────────┤ 已完成 15     │
│ 占用空间           │ 待处理            │      │ 已完成 15 · 失败 1     │ 失败 1       │
│ 512 MB            │ 1  + 需补全 2      │      └───────────────────────┴──────────────┘
│ 全部/当前筛选       │ 点击筛选失败项      │
└───────────────────┴──────────────────┘
```

- **容器**：`Surface(shape = RoundedCornerShape(28.dp), color = surfaceContainerLow)`，外边距 `16dp`（与列表横向对齐），内边距 `8dp`，格子间距 `8dp`；每个单元格是独立 `Surface(shape = RoundedCornerShape(20.dp), color = surfaceContainerHigh / primaryContainer)`，形成 Bento 同心圆角（外 28 − padding 8 = 内 20）。
- **主格（Hero）**：
  - 标题 `进行中`（`labelMedium onSurfaceVariant`），大数字 `active`（`displaySmall`/32sp 强调，等宽 `tnum`，`animateIntAsState` 数字变化滚动/淡入），副标题 `当前显示 shown/total` 或 `共 total 本`（`labelSmall`）。
  - 聚合进度：所有 `totalPages > 0` 条目 `sum(donePages) / sum(totalPages)`，以 `WaveProgressBar`（大号 8dp）或环形 `Canvas` 展示并配百分比；无可计算数据时显示节律波形（若存在活动任务）。
  - 操作：复用 `SummaryBar` 逻辑，`canPause` 时显示 `暂停全部`（图标 + 文本胶囊 `FilledTonalButton`，高度 `36dp`，`Pause` 图标），`canResume` 时显示 `继续全部`（`PlayArrow`）；`active > 0` 时主格左侧可加动态波纹脉动。
  - 强调色：有活动任务时主格用 `primaryContainer` 浅色调或 `surfaceContainerHigh` + 主色波形；空闲时保持中性。
- **副格 A（占用空间）**：标题 `占用空间`，值 `formatBytes(visibleBytes)`（`titleLarge` 等宽），副标题：当 `filter.isActive` 时显示 `当前筛选`，否则 `全部下载`（用于解释数值口径与现状 `visibleBytes` 一致）；`visibleBytes` 变化时用 `AnimatedContent` 数字滑入。
- **副格 B（已完成 / 待处理）**：显示已完成数量 `doneCount = downloads.count { status == DONE }`、失败数量与 `pendingMetadata`；若 `failedCount > 0` 用 `errorContainer`/`error` 着色；有 `pendingMetadata > 0` 时整格可点击触发 `requestScan()`（复用 `fillInfo`/`pendingInfo` 文案），并显示 `SyncProblem` 图标；`failedCount > 0` 点击可应用状态筛选（只筛选 FAILED），再次点击取消（写入本地 `filter` 状态，不新增持久化）。若都无则保持中性并显示已完成数。
- **扫描态**：`scan.running` 时在主格下方展开一条 `AnimatedVisibility(expandVertically + fadeIn)` 扫描行：文本（`enriching` 或 `scanning`）+ 波浪线性进度条（有 `total > 0` 时 determinate，否则 indeterminate），复用现有百分比计算；扫描结束后平滑收起。
- **筛选提示**：当 `filter.isActive` 且 `visible.size != downloads.size` 时，Hero 的副标题显示 `shown/total`，副格 A 标注 `当前筛选`，避免用户误读数据口径。
- **响应式**：`BoxWithConstraints` 判断 `maxWidth >= 600.dp` → 左右分栏（左 Hero 占 `58%`，右列两个小格）；否则上方 Hero + 下方两半格。宽度上限 `widthIn(max = 720.dp)` 居中。
- **无障碍**：每个格子合并语义，读出「进行中 2 个任务，总进度 62%」；暂停/继续全部按钮保留 `contentDescription`。

### 3.3 波形 / 平滑进度条 `WaveProgressBar`

现有 `LinearProgressIndicator` 直接读取 `donePages/totalPages`，更新时数值跳变；新组件同时解决「平滑插值」与「下载中波形活动感」。

**签名**

```kotlin
@Composable
fun WaveProgressBar(
    progress: Float?,               // null = 不确定进度（排队/扫描无总量）
    active: Boolean,                // true = 波形流动（RUNNING / QUEUED / 扫描中）
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentDescription: String? = null,
)
```

**视觉状态**

| 状态 | 表现 |
| --- | --- |
| RUNNING（determinate） | 底层圆角轨道 `4dp`（`onSurface.copy(alpha=0.12f)`）；上层填充从 0 到进度比例，填充边缘是**正弦波形**（振幅 `2dp`、波长 `24dp`），波形相位随时间匀速流动（周期约 `1200ms`）；填充色 `primary`（失败用 `error`）。 |
| QUEUED / 扫描无总量（indeterminate） | 轨道上有一段 `30%` 宽度的柔和波浪光带从左到右循环（`800ms`），不展示百分比。 |
| PAUSED | 停用相位动画，波形定格为平滑弧线，颜色 `onSurfaceVariant` / `outline`，清晰可辨「已暂停」。 |
| FAILED | 定格波形 + `error`/`errorContainer` 色调，与错误文字/图标共同提示。 |
| DONE | 不使用波形：收敛为**平滑实心圆角条**（`defaultEffects` 填满），减少视觉噪音；在 Bento 与卡片中可省略或仅显示完成标识。 |

**进度平滑插值**

```kotlin
val animatedProgress by animateFloatAsState(
    targetValue = (progress ?: 0f).coerceIn(0f, 1f),
    animationSpec = spring(dampingRatio = 0.9f, stiffness = 120f),
    label = "wave-progress",
)
```

- 数据源每次更新 `donePages/totalPages`，进度条以弹簧平滑追赶，不出现瞬间跳格；从 `0 -> 完成` 不会突然 100% 硬切。

**绘制与性能**

- 使用 `Canvas` / `drawWithCache` 实现，不在组合期读取无限动画值：`rememberInfiniteTransition` 只在 `active == true` 时创建（或创建后读取 `phase.value` 放在 `drawBehind`/`Canvas` 的绘制 lambda 内，仅触发重绘，不触发重组）。
- 绘制路径：`clipPath(RoundedCornerShape(50))` 限制轨道；填充宽 `size.width * animatedProgress`；沿 x 步进 `2–4px` 生成 `Path`：`y = centerY + sin(x / wavelength * 2π + phase) * amplitude`；两段式闭合路径填充；`indeterminate` 用平移的圆角胶囊/波形光带实现。
- `Reduce Motion`：`phase` 固定为 0（不流动），进度弹簧改为快照或短 `tween`；仍能真实反映进度。
- 语义：`Modifier.progressSemantics` 或手写 `semantics { progressBarRangeInfo = if (progress != null) ProgressBarRangeInfo(animatedProgress, 0f..1f) else ProgressBarRangeInfo.Indeterminate; contentDescription = contentDescription }`，并保留文字 `12/48 · 正在下载` 作为辅助信息。

**应用位置**

1. `DownloadRow` 标题下方（原 `LinearProgressIndicator` 替换；`active = status == RUNNING || status == QUEUED`，`progress = donePages/totalPages`，`PAUSED/FAILED/DONE` 按上表）。
2. `DownloadGridCard` 封面底部叠加（原 `height(3.dp)` 细条替换为 `4dp` 波形，注意只覆盖封面底部并裁切圆角；`DONE` 时显示完成角标，不显示进度条；`FAILED` 显示错误色）。
3. `DownloadBentoCard` 主格聚合进度（`height = 8.dp`）。
4. `ScanProgressBar` / Bento 扫描行（有总量 determinate，无总量 indeterminate）。
5. 收藏页批量下载暂不展示每个任务的进度，但批量下载完成后 Snackbar 保持。

### 3.4 下载列表/网格与条目重设计

- **列表/网格切换**：复用收藏页的 `ViewModeToggle` + `AnimatedContent` 切换规格（3.2 节同款），持久化走 `downloadsViewMode`；列表/网格各自持有 `LazyListState` / `LazyGridState`；切换时显示平滑淡入位移，不做整页闪白。
- **分桶标题**：`BucketHeader` 改为「状态圆点 + 标签 + 数量徽章」：`Row` 内 `6dp` 圆点（RUNNING `primary`、QUEUED `secondary`、PAUSED `outline`、FAILED `error`、DONE `tertiary`/`onSurfaceVariant`）+ `labelLarge` + `Surface(surfaceContainerHigh, CircleShape)` 小计数徽章；`stickyHeader`（`LazyColumn`/`LazyVerticalGrid` 支持时）吸顶，背景 `surface.copy(alpha = 0.92f)` 加模糊/细分割避免文字叠在卡片上；标题上下内边距 `10dp`。分桶顺序、空桶过滤不变。
- **列表行 `DownloadRow`**：
  - `Surface(shape = RoundedCornerShape(24.dp), color = surfaceContainerLow)`，内边距 `12dp`；缩略图 `60dp × 84dp` 圆角 `12dp`（24 − 12 同心）。
  - 缩略图角标：`DONE` 用 `DownloadDone` 圆形徽章；`isImported` 用 `FolderOpen` 徽章（保留现有 `contentDescription = s.downloads.imported`）；`isMissingMetadata` 保留可点击的同步问题图标。
  - 标题 `bodyLarge` 2 行省略；状态行：失败显示 `ErrorOutline` + 错误文字（`error` 色），其余 `done/total · statusLabel`（`labelSmall onSurfaceVariant`）；状态标签可放在小圆角 `Surface` 中作 tonal 标签（失败 `errorContainer`，运行 `primaryContainer`，完成 `surfaceContainerHighest`）。
  - 进度：`WaveProgressBar`，高度 `6dp`，`padding(top = 8dp)`。
  - 操作区：主操作 `FilledTonalIconButton`（`40dp` 视觉 / `48dp` 触控）——`DONE` 为 `PlayArrow`（打开阅读），`PAUSED/FAILED` 为 `Refresh`（继续），其余为 `Pause`；删除收进 `IconButton(MoreVert)` 的 `DropdownMenu`（含阅读/暂停/继续/重新获取信息/删除），减少行尾按钮密度；若要求保留一键删除可同时保留 `IconButton(Delete)`，但推荐 overflow 以降低误触。逻辑与 `contentDescription` 对应现有字符串完全一致。
- **网格卡片 `DownloadGridCard`**：
  - 封面 `aspectRatio(0.70f)` 圆角 `20dp`，卡片外层 `Surface` 圆角 `24dp` `surfaceContainerLow`（24/20 同心）；标题 `bodyMedium` 2 行；状态 `labelSmall`；底部叠加 `WaveProgressBar`（仅非 DONE）；角标保留（`imported` 胶囊 `primaryContainer`、`DONE`/`FAILED` 小圆徽章、`metadataMissing` 左下角）；右上角更多按钮使用半透明 `surface` 圆形（`28dp`）保留 `moreActionsFor` 语义与菜单项；长按同样打开菜单。
  - 选中/按压缩放 `0.97f`；入场 stagger 同收藏页。
- **空态**：`downloads.empty` 时显示大图标（`DownloadForOffline`/`FolderOpen` 置于 `primaryContainer` 形状底）+ 文案；如果 `scan.running` 显示 `scanning` 文本与 indeterminate 波浪条；保留进入页面自动扫描。可加一个 `扫描本地目录` `FilledTonalButton` 触发 `requestScan()`（复用现有 `scanLocal` 字符串，不新增文案）。
- **`PendingInfoBar`**：`pendingMetadata > 0` 时原 `AssistChip` 可升级为 `Surface(surfaceContainerHigh)` 行内提示条（图标 + `pendingInfo(count)` + `fillInfo` 按钮文案），或直接由 Bento 副格 B 承担；若保留条形提示，用 `AnimatedVisibility` 展开/收起，避免与 Bento 重复信息（推荐：仅 Bento 副格 B 展示，不再单独放 `PendingInfoBar`）。
- **筛选面板/活动筛选条/删除确认弹窗**：逻辑不变，样式与收藏页统一（圆角、标题、按钮高度、状态 chip 可带状态圆点与计数）；`removeDownloadTitle/removeImportedBody` 弹窗保留，确认按钮使用 `error` 色文字。

### 3.5 下载页验收清单

- [ ] Bento 卡在手机竖屏与宽屏下布局正确；`total/visible/active/bytes/pendingMetadata` 与现状口径一致（筛选时明确标注）。
- [ ] 暂停全部 / 继续全部按钮的显示条件与行为（含 `DownloadService` 前台服务启动条件）与现状一致。
- [ ] 波形进度条：RUNNING 流动、PAUSED 定格、QUEUED/无总量 indeterminate、FAILED 错误色、DONE 平滑实心；进度变化平滑追赶，不硬跳。
- [ ] 列表/网格切换平滑且持久化；分桶顺序与数量正确；分组标题不遮挡内容。
- [ ] 点击条目/按钮打开阅读或暂停继续；删除弹窗文案区分导入目录；元数据缺失重新获取；扫描进度/结果 Snackbar 正常。
- [ ] 长按/更多菜单动作完整；所有图标语义与现有一致；Reduce Motion 下无流动波形（静态仍可读）。

---

## 4. 历史 `HistoryScreen.kt`

### 4.1 现状契约

- 数据：`container.history.observeRecent(200)`；时间格式 `MM-dd HH:mm`；`s.historyProgress(record.lastPage + 1, record.numPages, time)`。
- 顶栏：返回 + 标题 `历史` + 清空（`history.clear()` 立即执行，无确认）。
- 条目：缩略图 `48 × 66dp`，标题 + 进度/时间，右侧 `继续` 按钮跳 `reader/{id}?page=lastPage+1`。
- 空态 `history.empty`。

### 4.2 重设计

- **顶栏**：`TopAppBar` 返回 + 标题；右侧 `清空` 改为 `TextButton`（或图标按钮）并在 `records.isEmpty()` 时 `AnimatedVisibility` 收起；清空前弹出 `AlertDialog` 二次确认（标题 `清空阅读历史？`，正文「将删除全部 N 条阅读记录，不会删除已下载文件」，确认按钮 error 色），确认后调用原 `container.history.clear()` 并 Snackbar 提示。**只改确认流程，不改 DAO/Repository。**
- **按日期分组**：以 `updatedAt` 本地日期分组，标题依次为 `今天` / `昨天` / `更早`（更早可按 `MM月dd日` 或 `yyyy-MM-dd` 显示日期，由 `SimpleDateFormat` 生成，不新增多语言格式问题；分组标题文案走新增 i18n key）。使用 `LazyColumn` + `stickyHeader`（`surface` 背景）；无分组的空列表不渲染标题。分组仅影响呈现，数据顺序仍保留 `observeRecent` 的倒序。
- **卡片条目**：`Surface(RoundedCornerShape(24.dp), surfaceContainerLow)` 卡片，内边距 `12dp`，缩略图 `56 × 78dp` 圆角 `12dp`（24 − 12 同心）；右侧列：
  - 标题 `bodyLarge` 2 行；
  - 进度条（`WaveProgressBar` 静态平滑版或 M3 圆角 `LinearProgressIndicator`，高 `4dp`，`progress = (lastPage + 1) / numPages` 用 `animateFloatAsState(defaultSpatial)` 平滑），下方 `labelSmall onSurfaceVariant` 显示 `historyProgress(...)`；
  - `继续` 改为紧凑 `FilledTonalButton`（高度 `36dp`，`PlayArrow` 图标 + 文字 `继续`，`48dp` 触控高度）或圆形 `FilledTonalIconButton`；整卡点击也进入阅读（与按钮同一行为，保留 `continue` 语义）；卡片按压缩放 `0.97f`。
- **动效**：列表项入场 stagger 同收藏页；清空后列表项退出淡出 + 高度收缩（可用 `animateItem()` + `AnimatedVisibility` 或清空后 `Crossfade` 到空态）；分组标题随滚动吸顶。
- **空态**：`EmptyBox` 升级版（大 `History` 图标 + 文案），可保留置中。
- **不做的事**：不新增单条删除/撤销（需要修改 DAO 与仓库契约，超出本阶段）；只保留清空。

### 4.3 历史页验收清单

- [ ] 分组标题正确（今天/昨天/更早），时间与进度文案与现状一致。
- [ ] 点击卡片或「继续」跳到正确页（`lastPage + 1`）；进度条平滑且比例正确。
- [ ] 清空有确认弹窗，取消不删除，确认后清空并提示；空态无清空按钮。
- [ ] 200 条上限与数据顺序不变。

---

## 5. 设置 `SettingsScreen.kt`

### 5.1 现状契约与「缺 UI 的设置项」

现状是 `Column.verticalScroll` 平铺：`SectionTitle` + `FilterChip` 组 + `Button`。除视觉陈旧外，还有以下**已有数据字段但设置页未暴露**的项，本次一并补齐（只加 UI，不改 `Settings`/`SettingsRepository` 字段）：

| 字段 | 现状 | 新界面 |
| --- | --- | --- |
| `seedColor` | `SettingsRepository.setSeedColor` 已存在，但设置页没有入口 | 主题色预览器（5.4） |
| `showPageNumber` | 仅阅读器读取，设置页无开关 | 阅读组 Switch 行 |
| `preferJapaneseTitle` | 字段存在，设置页无开关 | 通用/阅读组 Switch 行（按语义放「阅读」或「通用」，建议阅读组） |
| `foregroundDownloads` | 仅在批量下载逻辑读取，设置页无开关 | 下载组 Switch 行 |
| `downloadTrees` | 历史目录记录，读取逻辑已存在 | 下载目录行可显示「历史目录 N 个」为副标题信息（不新增操作） |

### 5.2 Android 16 分组列表卡片（外圆内方）

遵循总览约定：**外圆角 `24.dp`、内圆角 `4.dp`、内部行间距 `2.dp`**，形成「外圆内方」的 Android 16 Settings 观感。

```
╭──────────────────────────────────────────╮  ← 组标题（组外，左侧 16dp，titleSmall primary）
│  ┌────────────────────────────────────┐  │
│  │ 🔑  深色模式                    (○) │  │  ← 内行：RoundedCornerShape(4.dp)，
│  └────────────────────────────────────┘  │     底色 surfaceContainerHigh/Low
│  ┌────────────────────────────────────┐  │     行间 2dp 露出外层容器 surfaceContainerLow
│  │ 🎨  动态取色（Android 12+）      (●) │  │
│  └────────────────────────────────────┘  │
│  ┌────────────────────────────────────┐  │
│  │ 🌈  主题色                         > │  │
│  └────────────────────────────────────┘  │
╰──────────────────────────────────────────╯  ← 外层 Surface：24dp 圆角，surfaceContainerLow
   辅助说明 footer（组外，labelSmall onSurfaceVariant，左 16dp）
```

- **分组容器**：`Surface(shape = RoundedCornerShape(24.dp), color = surfaceContainerLow)`，`Column(Modifier.padding(4.dp), verticalArrangement = spacedBy(2.dp))`，每个子行 `Surface(shape = RoundedCornerShape(4.dp), color = surfaceContainerHigh)`（按下时叠加 state layer）。组间距 `16dp`，组标题在组上方 `padding(start = 16dp, bottom = 6dp)`，组尾部辅助文本 `padding(start = 16dp, top = 6dp)`。
- **行组件 `SettingsRow`（统一基元）**
  - 最小高度 `56dp`（带 supporting text 或 Slider 时自适应 `72dp+`），水平内边距 `16dp`，垂直 `12dp`。
  - 结构：`[leading slot 40dp（tonal 圆形/圆角方形图标底，primaryContainer 或 surfaceContainerHighest）]` + `8dp` + `Column(weight 1f) { title bodyLarge；supporting labelMedium onSurfaceVariant }` + `[trailing slot]`（`Switch` / `Chevron` / 值文本 / Slider / Badge）。
  - 点击行：`Modifier.clickable(role = ...)` 且 `minimumInteractiveComponentSize()`；可点击行才有 ripple，纯展示行无。行内 `Switch` 的 `onCheckedChange = null`（由整行处理点击并合并语义 `Role.Switch`，避免读屏重复播报；或在 Switch 上保留回调并让行不可点，二者只选其一）。
  - 分隔：不使用贯穿全宽的硬线；由 `2dp` 缝隙 + 内层 `4dp` 圆角自身完成区分。若组内需要分组小标题，可在组内插入非交互 `labelMedium` 行。
- **内容容器**：`LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = spacedBy(16.dp))`，内容 `widthIn(max = 720.dp)` 居中；组作为一个 item；组内 Slider / TextField 状态由 `remember` 持有。`Scaffold` 的 `padding` + 底部导航由 `MangaRoot` 处理，列表底部额外 `16dp`。
- **入场**：首次进入各组 `fadeIn + slideInVertically(12dp)` stagger `40ms`（上限 6 组）；不做滚动视差。切换语言后 `LocalStrings` 变化触发重组，文案即时更新（现有行为保留）。

### 5.3 组划分与所有设置项映射

| 组（顺序） | 行 / 控件 | 绑定字段与行为（保持现有逻辑） |
| --- | --- | --- |
| **账户**（组标题复用 `sectionAccount`） | 账户卡：头像首字母圆形 + 用户名（或 `loggedOut`）+ 状态 chip（已登录 `primaryContainer`）；trailing `Chevron` 进入 `login` | `container.account.auth`；点击 `navController.navigate("login")`；已登录时下方提供行内 `同步收藏` 按钮（`同步中…` 变形 loading，逻辑复用现 `syncFavorites` + Snackbar） |
| **通用**（新增 `generalSection`） | `语言` 行：trailing 为 `SingleChoiceSegmentedButtonRow` / 两个 `SegmentedButton`（English / 简体中文），或点击展开 `DropdownMenu`；**建议**：行内右侧显示当前语言 + `Chevron`，点击弹出 `AlertDialog`/菜单选择（窄屏更稳），保留 `languageDesc` 作为 supporting text | `settingsRepo.setLanguage`；切中文立即生效 |
| **阅读**（`sectionReading`） | ① `起始位置` 行：右侧 `SegmentedButton`（`接着上次读` / `从头开始读`）或两行单选；supporting `readerBehaviorDesc` | `setReaderStartMode(RESUME/BEGINNING)` |
| | ② `布局` 行：组内独立子块，2×2 可选卡片（每张带迷你布局示意图 `Canvas`：左右分页 / 双页 / 上下 / 连续，选中 `primaryContainer` 描边）或 `FilterChip` FlowRow 升级版；保留 `layoutLabel` | `setLayout(layout)` |
| | ③ `翻页方向` 行：`Switch`（打开 = 日漫从右到左），supporting 显示当前方向 `rtl`/`ltr` 或两者说明 | `setRtl(true/false)` |
| | ④ `预加载页数` 行（Slider 行）：`Slider(1f..8f, steps = 6)` + 当前值气泡/后缀 `N 页`；**本地 draft，`onValueChangeFinished` 才提交**，避免连续写 DataStore | `setPreload(v.toInt())`；文案 `preloadPages` |
| | ⑤ `显示页码` 行：`Switch`，supporting 新增 `showPageNumberDesc` | `setShowPageNumber(!cfg.showPageNumber)` |
| | ⑥ `音量键翻页` 行：`Switch`，supporting `volumeKeysDesc` | `setVolumeKeyPaging(!cfg.volumeKeyPaging)` |
| | ⑦ `优先日文标题` 行：`Switch`，supporting 新增 `preferJapaneseTitleDesc` | `setPreferJapaneseTitle(!cfg.preferJapaneseTitle)` |
| **外观**（`sectionAppearance`） | ① `深色模式` 行：`Switch` | `setDarkMode(!cfg.darkMode)`（当前语义：开=强制深色，关=跟随系统；保留现状，不新增「跟随系统」第三态） |
| | ② `动态取色（Android 12+）` 行：`Switch`，`Build.VERSION.SDK_INT >= S` 才可用，低版本 disabled + supporting 说明 | `setDynamicColor(!cfg.dynamicColor)` |
| | ③ `主题色` 行：显示当前色圆点 + 色名/hex + `Chevron`，点击展开/进入主题色预览器（5.4）；或直接把预览器放在同组下方作为独立子区 | `setSeedColor(argb)` |
| **下载**（`sectionDownloads`） | ① `保存位置` 行：标题 `下载目录`，supporting 显示当前目录（`privateDir` 或 `customDir(treeLabel)`）与 `internalDirText()`（私有目录时），trailing `Chevron`；点击启动现有 `downloadDirLauncher.launch(null)`；`customDir` 为 true 时行下方/组尾提供 `恢复默认` 次级按钮（`OutlinedButton` 或 tonal text button） | `setDownloadTree` / SAF launcher；文案 `downloadDirHelp` 作为组 footer |
| | ② `并发下载` Slider 行：`1f..6f, steps = 4`，同上「松手提交」 | `setConcurrency(v.toInt())`；文案 `concurrentDownloads` |
| | ③ `后台继续下载` 行：`Switch`，supporting 新增 `foregroundDownloadsDesc` | `setForegroundDownloads(!cfg.foregroundDownloads)` |
| **网络**（`sectionNetwork`） | ① `连接方式` 行：`SegmentedButton`（`直连` / `开发者测试用`），supporting `networkHelp` 作为组 footer | `setDirectMode(false/true)` |
| | ② 直连时：说明行 `directNote(DIRECT_API_BASE)`（非交互 行/组 footer）；反代时：`代理地址` 行内展开 `OutlinedTextField`（`apiBaseDraft`）+ `proxyHelp` + 候选地址 `FilterChip`（`ALT_API_BASES` 去 `http://`）+ 操作行：`保存` 与 `检测连接` 按钮 | 保留 `setApiBase(apiBaseDraft)` + Snackbar `saved`；`checkConnection` 现有 OkHttp 逻辑不变，结果同时以行内状态行展示（成功 `CheckCircle` 绿/primary + 文案，失败 `ErrorOutline` error 色），并保留 Snackbar |
| | ③ 直连/反代切换使用 `AnimatedVisibility(expandVertically + fadeIn)` 展开/收起代理配置区域 | — |
| **关于**（`sectionAbout`） | ① 关于文本（`bodySmall onSurfaceVariant`）作为组 footer 或独立文本块 | `aboutText` |
| | ② `版本` 行：trailing 显示 `BuildConfig.VERSION_NAME`（只读） | 新增文案 `version` |
| | ③ `重新显示成人确认页` 行：点击执行 `setAdultConfirmed(false)`（会切回 `GateScreen`），按钮用 tonal/outlined 行内动作 | `showGate` |

> 移除所有用于布尔开关的 `FilterChip`（深色模式、动态取色、音量键翻页、连接方式保留为分段选择）；多选枚举仍然用分段/芯片/选择卡，但布尔一律 `Switch`。

### 5.4 Switch 与 Slider 交互规范

**`SettingsSwitchRow` / Switch 视觉**

- 布尔行整体可点（最小触控 `56dp`），右侧 `Switch`；点击行或 Switch 都触发同一个 `onCheckedChange`，`haptic` 轻反馈。
- 使用 M3 `Switch`（`thumbContent = { if (checked) Icon(Icons.Filled.Check, null, Modifier.size(SwitchDefaults.IconSize)) }`，关闭时可选 `Close` 或空）；Expressive 观感增强：按压时 thumb 直径从 `24dp` 弹簧放大到 `28dp`（通过 `interactionSource.collectIsPressedAsState` + `graphicsLayer`），松开回弹（`fastSpatial`）；颜色用 `SwitchDefaults.colors(checkedTrackColor = primary, checkedThumbColor = onPrimary, uncheckedTrackColor = surfaceContainerHighest, uncheckedBorderColor = outline)`。
- 禁用（如动态取色 on API < 31）时整行 `alpha 0.5f`、`clearAndSetSemantics` 保留说明；supporting 文本解释原因。
- 组件 `ExpressiveSwitch` 接受 `checked/onCheckedChange/enabled`，供所有行复用；保持 `androidx.compose.material3.Switch` 语义（不要自己画假 Switch，除非仅做按下缩放包裹）。

**Slider 行**

- 结构：标题 + 当前值（如 `预加载页数：3`，用 `animateIntAsState` 或在滑动时显示 draft）在行内，下面 `Slider` 占满行宽，滑块使用 M3 Expressive 样式（轨道 `4dp`、thumb `20dp`，按下 gap 放大），两端可加最小值/最大值标签（`1` / `8`）。
- **提交策略**：`var draft by remember(cfg.preloadCount) { mutableFloatStateOf(cfg.preloadCount.toFloat()) }`；`Slider(value = draft, onValueChange = { draft = it }, onValueChangeFinished = { scope.launch { settingsRepo.setPreload(draft.roundToInt()) } })`。语言切换或外部值更新时 `remember(cfg.preloadCount)` 同步 draft；滑动中不触发 DataStore 写入。并发下载数同理（`1..6`）。
- `Slider` 语义自带 `setProgress`；若需整行读屏合并，保留 `Slider` 自身的 `contentDescription`/`stateDescription` 或使用 `Modifier.semantics` 标注标题，避免双重朗读。

### 5.5 主题色预览器 `ThemeColorPreviewer`

现状 `seedColor` 已可持久化但无 UI，且 `Theme.kt` 里 `seededLight/seededDark` 是私有函数。方案：

1. **提取共享配色函数（Phase 1 在 `Theme.kt` 完成）**：把 `seededLight(seed)`/`seededDark(seed)` 拆成可复用（`internal`）的 `fun mangaColorScheme(seed: Long, dark: Boolean): ColorScheme`，`MangaTheme` 与主题预览器共用，保证「设置里预览 = 应用里效果」。
2. **预览卡**：位于「外观」组内，作为组内独立子块（`RoundedCornerShape(4.dp)` 行，内边距 `16dp`，高度自适应）：
   - 标题 `实时预览`（新增 `themePreview`），右侧小标签显示当前色名/hex。
   - 内容：`Surface(shape = RoundedCornerShape(16.dp), color = scheme.surfaceContainerLow)` 小场景，内部用 `MaterialTheme(colorScheme = if (previewDark) schemeDark else schemeLight)` 包裹：
     - 一行两个 chip（`primaryContainer` / `secondaryContainer`）；
     - 一个 `Button`（`primary`）+ 小 `Switch`（`primary`）；
     - 一段三色条：`primary` / `tertiary` / `error`；
     - 背景 `surface`。整体高度约 `120dp`，`animateColorAsState` 或 `AnimatedContent` 在切色/切深色时做 `220ms` 交叉淡入，避免颜色硬跳。
3. **色板选择**：`FlowRow` / `Row` **4 个**圆形色块（`40dp` 视觉 + `48dp` 触控；同一行排下），每块为 `Box(CircleShape, background(Color(seed)))`，来源为 `01 §2.3` 的 `PALETTE_PRESETS`（与 `preview.html` 的 `data-seed` 一一对应）：
   - 当前选中：外圈 `2.5dp` `primary` ring（`border` 或 `drawBehind`）+ 内部白色/对比色 `Check` 图标（`AnimatedVisibility(scaleIn(fastSpatial))`），选中态切换时旧选中 `scaleOut`/新选中弹入 + `haptic`。
   - 色板（定稿）：`#6750A4`（`violet` 紫藤 · 默认）、`#A6335D`（`sakura` 樱粉）、`#006874`（`teal` 青瓷）、`#3A691E`（`sage` 抹茶）。如需扩充必须先按 `01 §2.3` 同步更新 `PALETTE_PRESETS`、01 表格与 `preview.html` CSS。
   - 色块下方或选中后显示名称 `labelSmall`（可显示 hex 避免新增文案；或新增 4 条名称 key——列为可选）。
4. **与动态取色的联动**：`cfg.dynamicColor == true` 且设备支持时，色板整体降透明度并可交互；supporting 显示 `themeDynamicHint`（「动态取色开启中，选择主题色会关闭它」）。点击任一色块的行为：`settingsRepo.setSeedColor(seed); settingsRepo.setDynamicColor(false)`（连续调用或合并），使主题立即变化；Snackbar 提示 `themeColorApplied`（或即时预览已足够，可不弹）。若设备不支持动态取色，则 hint 不显示，色板直接可用。
5. **保存与重绘**：`settingsFlow` 更新触发 `MangaTheme` 重组；为保证 `seededLight/seededDark` 的完整色槽（`surfaceContainer*`、`tertiary` 等）随 seed 变化，依赖 Phase 1 补全色板；预览器只消费 `mangaColorScheme`，不自行推导颜色。
6. **无障碍**：每个色块 `contentDescription = "主题色 #6750A4"`（可复用 hex 字符串拼接）或新增色名；`Role.RadioButton` + `selected` 状态，`selectableGroup()` 包裹色板；TalkBack 可完成选择。

### 5.6 设置页验收清单

- [ ] 所有组采用外圆 `24dp` / 内圆 `4dp` / 间隙 `2dp`，浅色/深色/动态取色/自定义种子色下层级清晰；宽屏内容居中不拉伸过宽。
- [ ] 原设置项行为逐项等价（语言、账号、网络直连/反代、保存/检测、阅读方向/布局/预加载/起始方式/音量键、深色/动态取色、下载目录/恢复默认/并发），并新增 `showPageNumber`/`preferJapaneseTitle`/`foregroundDownloads` 三个开关。
- [ ] 布尔开关全部改为 `Switch` 行，整行可点且语义不重复；禁用态与低版本说明正确。
- [ ] Slider 松手才提交（不出现滑动期间大量 DataStore 写入）；语言切换立即刷新全部文案。
- [ ] 主题色预览器：4 色（`violet/sakura/teal/sage`，与 01 及 `preview.html` 一致）可选、选中态弹簧 + 触感、预览卡与全局主题一致、选色自动关闭动态取色并即时生效、动态取色低版本/不支持时降级正确。
- [ ] 代理地址输入、候选地址 chip、保存/检测连接状态行与 Snackbar 正常；SAF 目录选择授权失败提示保留。
- [ ] 重看成人确认页正常触发门控；1.3x 字体与中文/英文无截断。

---

## 6. 门控 `GateScreen.kt`

### 6.1 现状与目标

现状：`Surface` 内垂直居中 `headlineMedium` 标题 + `bodyMedium` 正文 + 全宽 `Button` 确认 + 禁用 `OutlinedButton` 离开。目标：保留法律文案与「确认后才进入应用」的语义，做成有仪式感、严肃但不吓人的 M3 Expressive 全屏页；不新增数据逻辑（仍调用 `onConfirm` → `settingsRepo.setAdultConfirmed(true)`）。

### 6.2 视觉与结构

```
┌──────────────────────────────────┐
│ [statusBar inset]                │
│                                  │
│        ╭──────────────╮          │  ← 大形状徽章：18+，112dp
│        │    18+       │          │     叠层柔和圆形氛围底
│        ╰──────────────╯          │
│        成人内容提醒               │  ← headlineMedium，居中，强调
│                                  │
│   ┌──────────────────────────┐   │  ← 提示卡（surfaceContainerLow，24dp）
│   │ 正文 body1 + body2        │   │     bodyMedium，行高舒展，居中
│   └──────────────────────────┘   │
│                                  │
│  ╭──────────────────────────╮    │
│  │      我已年满 18 周岁      │    │  ← 主按钮：52–56dp 高，全宽胶囊，bouncy 按压
│  ╰──────────────────────────╯    │
│  [ 未满 18 周岁请卸载 ]（禁用）      │  ← OutlinedButton 禁用态（保留现状）
│ [navBar inset + 16dp]            │
└──────────────────────────────────┘
```

- **背景**：`Surface(color = background)`，顶部/中央叠加 2–3 个柔和 tonal 装饰圆（`primaryContainer`/`secondaryContainer`/`tertiaryContainer`，透明度 0.35–0.5，`Canvas` 或 `Box` + `CircleShape`），不做强渐变，保持深浅色都可读；**不使用**高饱和红色吓人（法律文案足够严肃，视觉保持 Material 的克制）。
- **徽章**：`Surface(shape = RoundedCornerShape(36.dp) 或 MaterialShapes.Cookie/Clover 等 Expressive 形状，color = primaryContainer)`，`112dp` 见方，中央 `18+` 使用 `displaySmall`/`headlineLarge` `onPrimaryContainer` 强调；外圈可用 `2dp` `primary` 半透明描边与柔和光晕（`radialGradient` 或阴影，避免脏边）。
- **标题**：`s.gate.title`，`headlineMedium`（宽屏 `headlineLarge`），`textAlign = Center`，左右 `padding(horizontal = 24.dp)`，`fontWeight = SemiBold`。
- **正文卡**：`Surface(shape = RoundedCornerShape(24.dp), color = surfaceContainerLow)` 内 `padding(20.dp)`，合并展示 `s.gate.body1 + s.gate.body2`（保留现有拼接，正文 `bodyMedium`，`lineHeight` 略放大，`textAlign = Center` 或起始对齐——长文建议 `Start` 左对齐以利阅读，卡内 `widthIn(max = 460.dp)`）。正文颜色 `onSurface`，次要强调可分开两段（body1 常规，body2 `onSurfaceVariant`，但注意文案中含 `\n\n`，自然分段即可）。
- **按钮区**（底部固定或随内容，使用 `Column` 底部对齐）：
  - 主按钮 `Button`：全宽（`widthIn(max = 420.dp)`），高度 `56dp`，`shape = CircleShape`（或 `RoundedCornerShape(28.dp)`），`primary` + `onPrimary`，`titleMedium`；按压缩放 `0.97f`（`MangaMotion.fastSpatial`）；点击时先 `haptic` + 按钮快速弹一下再调用 `onConfirm`（父级切换页面，不强行延迟；可 `scope.launch { pressAnim.snapTo(...); delay(80); onConfirm() }`，但需注意页面切换及时性，建议不 delay，直接依赖全局过渡）。
  - 次级 `OutlinedButton`（`s.gate.leave`）保持 `enabled = false`，样式为 `OutlinedButton` 禁用态（`outlineVariant` 描边 + `onSurfaceVariant` 约 50% 文字），高度 `48dp`；保留其为不可点击的语义说明（与现状一致，不引入退出逻辑/新权限）。
- **防误触返回**：`BackHandler(enabled = true) { /* 消费返回，留在门控页 */ }`，避免返回键绕过确认（当前根路由下通常无返回栈，但显式声明更稳）。
- **滚动与适配**：根容器 `Modifier.fillMaxSize().verticalScroll(rememberScrollState())` + `statusBarsPadding/navigationBarsPadding`，内容 `verticalArrangement = Center`；小屏或 `1.3x` 字体下可滚动，主按钮仍可到达；横屏/平板 `widthIn(max = 520.dp)` 居中。
- **入场动效**：徽章 `scaleIn(0.8f, fastSpatial)` + 氛围圆 `fadeIn(400ms)`；标题 `fadeIn + slideInVertically(16dp)`；正文卡与按钮依次 +`60ms` 延迟滑入；整体不超过 `550ms`，Reduce Motion 下直接显示。
- **文案**：完全复用 `gate.title/body1/body2/confirm/leave`，不新增 key。

### 6.3 验收清单

- [ ] 浅/深色下正文、禁用按钮、主按钮对比度满足 WCAG AA（≥ 4.5:1）；正文完整不截断。
- [ ] 点击确认即写入 `adultConfirmed = true` 进入主界面，行为与现状一致；返回键被消费不会绕过。
- [ ] 小屏/横屏/1.3x 字体可滚动，按钮不被系统导航栏遮挡（edge-to-edge inset 正确）。
- [ ] 入场动效流畅；Reduce Motion 下无强动画。

---

## 7. 登录 `LoginScreen.kt`

### 7.1 现状与目标

仅 API Key 登录通道（不要重新引入密码/令牌登录）。保留全部逻辑：登录中 `busy`、`verifyKey`（`loginWithApiKey`）、已登录态展示用户名/`authApiKey`/UID、同步收藏、退出登录、为当前账号生成新 Key（只显示一次 `weCreatedKey`、`keyGeneratedOnce`、`keyNote`）。目标：把表单做成清晰的视觉焦点与状态反馈，错误不依赖 Snackbar 一闪而过。

### 7.2 布局与视觉

```
┌──────────────────────────────────────┐
│ ←  登录 / 账号                        │  ← TopAppBar（滚动时 tonal elevation）
│                                      │
│       ╭────────╮                     │  ← Hero 图标徽章（primaryContainer，64dp）
│       │  🔑    │                     │
│       ╰────────╯                     │
│  使用 API Key 登录                    │  ← headlineSmall 强调
│  help1（bodyMedium，onSurfaceVariant）│
│                                      │
│  ┌────────────────────────────────┐  │  ← 表单卡：24dp 圆角，surfaceContainerLow
│  │ API Key                    👁  │  │     OutlinedTextField → 定制圆角 16dp
│  │ help2（labelSmall，可折叠？）    │  │
│  └────────────────────────────────┘  │
│  ╭────────────────────────────────╮  │
│  │          登录 / 校验中…         │  │  ← 52–56dp 全宽主按钮，loading 内嵌
│  ╰────────────────────────────────╯  │
│  错误提示条（errorContainer，可选）    │
└──────────────────────────────────────┘
```

**未登录态**

- 顶部 `TopAppBar`（返回 + 标题）；页面 `LazyColumn`/`Column.verticalScroll` + `imePadding()` + `navigationBarsPadding()`，内容 `widthIn(max = 560.dp)` 居中，`padding(horizontal = 20.dp)`。
- Hero：`Surface(CircleShape, color = primaryContainer)` `64dp` + `Icons.Filled.Key`/`AccountCircle` `32dp onPrimaryContainer`；标题 `登录`/`账号` 保持 `s.account.login`，supporting 用 `s.account.help1`（较长的帮助文案放表单卡下方或折叠说明中，避免首屏信息过载；建议：Hero 下先放一句短引导复用 `help1` 的首句无法拆分，就直接完整显示 `help1`，`bodyMedium onSurfaceVariant`）。
- **API Key 输入卡**：`Surface(shape = RoundedCornerShape(24.dp), color = surfaceContainerLow)` 包 `OutlinedTextField` 或直接把 `OutlinedTextField` 圆角定制为 `16dp`：
  - `label = { Text("API Key") }`（复用现有字面量或新增 `loginKeyLabel` 可选 key）；
  - leading `Icons.Filled.Key`/`Password`；trailing `IconButton` 切换明文/密文（默认 `PasswordVisualTransformation()`，新增 `account.showKey`/`hideKey` 语义）；
  - `singleLine = true`，`keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)`，`keyboardActions = KeyboardActions(onDone = { if (canSubmit) submit() })`；
  - 支持粘贴：trailing 或 supporting 行加 `TextButton("粘贴")`（新增可选 key）读取剪贴板，失败/空剪贴板不动作；`onValueChange` 时清除旧错误状态；
  - supporting：`s.account.help2`（长说明可 `labelSmall onSurfaceVariant` 置于卡片内下方，默认全文显示或提供「为什么只有 API Key？」展开行——建议默认显示全文，避免隐藏重要说明；若担心过长，可用 `AnimatedVisibility` 展开按钮，文案已存在 key 复用 `help2` 标题可省略）。
- **主按钮**：高度 `52dp`、`RoundedCornerShape(26.dp)`/`CircleShape`，`enabled = !busy && keyDraft.isNotBlank()`；内容用 `AnimatedContent(targetState = busy)`：非 busy 显示 `登录`，busy 显示行内 `CircularProgressIndicator(18dp, strokeWidth 2dp)` + `校验中…`（复用 `verifying`）；点击后 `keyDraft` 不清空，失败可修改重试。
- **内联错误**：`var errorMessage by remember { mutableStateOf<String?>(null) }`；`runCatching { loginWithApiKey(keyDraft) }.onSuccess { errorMessage = null; snackbar(loginSuccess) }.onFailure { errorMessage = it.message ?: s.account.loginFailed; snackbar(...) }`。错误条：`Surface(shape = RoundedCornerShape(16.dp), color = errorContainer)`，`ErrorOutline` + 文本 `onErrorContainer`，`AnimatedVisibility(expandVertically + fadeIn)` 出现，失败时输入框 `isError = true` + `error` 描边（无输入错误时清除）。
- **帮助信息**：`help1`、`help2` 保留原文，`help2` 可放底部折叠；`syncDesc` 仅在已登录时展示。
- **状态反馈**：登录成功 `busy = false`、`auth.isLoggedIn` 变化自动切入已登录视图（现有逻辑）；Snackbar 保留；提交中防重复点击。

**已登录态**

- 页面顶部保留返回 + 标题 `账号`；Hero 区域切换为账号卡：
  - `Surface(shape = RoundedCornerShape(24.dp), color = surfaceContainerLow)`：左侧 `Surface(CircleShape, primaryContainer)` 首字母/`Person` 头像 `56dp`；右侧用户名（`username ?: noUsernameReturned`，`titleLarge`）与 `authApiKey` + `UID`（`labelMedium onSurfaceVariant`，UID 仅在 `userId > 0` 时显示）；已登录状态 chip `primaryContainer` + `loggedIn`。
- 操作区：
  - `同步收藏` 主按钮（`FilledTonalButton`/`Button` 全宽，52dp）：busy 时内容形变为 spinner + `同步中…`，成功后 Snackbar；`syncDesc` 作为 supporting 文本。
  - `weCreatedKey` 卡片：`Surface(shape = RoundedCornerShape(24.dp), color = tertiaryContainer)`，标题 `keyGeneratedOnce`，Key 使用 `SelectionContainer` + `FontFamily.Monospace` 展示，右侧/下方 `复制` `IconButton`（新增 `account.copyKey`/`keyCopied`），复制后 Snackbar；保留 `keyNote` 说明；该卡片 `AnimatedVisibility(expandVertically + fadeIn)` 弹出。
  - `为当前账号生成新 API Key`：`OutlinedButton`（或 `FilledTonalButton`），busy 时 loading；成功写入 `weCreatedKey` + Snackbar `keyGenerated`；失败保留现有 `generateFailed + message` 展示（可用内联错误条替代/补充 Snackbar）。
  - `退出登录`：`OutlinedButton` 使用 `error` 色描边/文字，点击弹出确认 `AlertDialog`（新增 `logoutConfirmTitle/Body`），确认后调用现有 `container.account.logout(); weCreatedKey = null; snackbar(loggedOutMsg)`；取消不动作。
  - 保留 `keyNote` 辅助说明（已登录且生成过 Key 时最相关，可常驻底部或仅 `weCreatedKey != null` 时显示；建议 `weCreatedKey != null` 时显示在卡片内，生成按钮旁常驻简版说明复用 `keyNote` 即可）。
- **布局**：已登录页较长时同样可滚动（`verticalScroll` + `imePadding`），按钮全宽（`widthIn(max = 560.dp)` 居中），卡片圆角 `20–24dp`，按压缩放 `0.98f`。
- **入场动效**：Hero 徽章/标题/卡片/按钮 stagger `fadeIn + slideInVertically(16dp)`（40ms 步进）；已登录切未登录（或反之）用 `AnimatedContent` 淡入 + 轻微上移，不要整页硬切；退出/登录成功即时响应，不延迟业务逻辑。
- **返回**：`TopAppBar` 返回 `navController.popBackStack()` 保留；IME 弹出时内容可滚动，不被键盘遮挡。

### 7.3 验收清单

- [ ] 未登录态：API Key 输入、密文显示/隐藏、键盘 Done 提交、按钮禁用逻辑、校验中状态与内联错误条正常；`loginWithApiKey` 行为与现状一致。
- [ ] 已登录态：用户名/UID/认证方式展示；同步、生成新 Key（只显示一次 + 复制）、退出确认均正常；生成失败有可见反馈。
- [ ] 所有新增/复用的 `contentDescription`、输入标签完整；1.3x 字体与小屏滚动无遮挡；浅/深色对比度达标。
- [ ] 不新增密码登录/令牌登录通道（现状注释中的策略保持不变）。

---

## 8. 共享组件与文件清单

| 组件 / 文件（新增或 Phase 落地时新增） | 使用页面 | 说明 |
| --- | --- | --- |
| `ui/theme/Motion.kt`（Phase 1，由 `01` 定义） | 全部 | `MangaMotion.fastSpatial/defaultSpatial/slowSpatial/fastEffects/defaultEffects/slowEffects` + `reduceMotion(context)`（见 01 §5.2/§5.7） |
| `ui/components/expressive/ExpressiveSwitch.kt` | 设置 | 基于 M3 `Switch` + 按压 thumb 放大 + 触感 |
| `ui/components/expressive/ViewModeToggle.kt` | 收藏、下载 | 列表/网格图标形变按钮 + `AnimatedContent` 容器切换规格（可拆 `SwitchingLazyContent`） |
| `ui/components/expressive/MorphingSelectionTopBar.kt` | 收藏（后续可扩展下载） | 多选态背景/标题/操作形变顶栏；保留 `BackHandler` 约定由调用方处理 |
| `ui/components/expressive/WaveProgressBar.kt` | 下载、Bento、历史（静态） | 波形/平滑进度条 + 语义 + Reduce Motion |
| `ui/components/expressive/DownloadBentoCard.kt` | 下载 | Bento 概览卡；数据仍由 `DownloadsScreen` 计算传入 |
| `ui/components/expressive/SettingsGroup.kt` | 设置 | 外圆 `24dp` 分组容器、内圆 `4dp` 行、`SettingsRow`、`SettingsSwitchRow`、`SettingsSliderRow` |
| `ui/components/expressive/ThemeColorPreviewer.kt` | 设置 | 色板 + 实时预览卡；消费 `mangaColorScheme` |
| `ui/screens/reader/ReaderHud.kt`、`ReaderScrubber.kt`、`PageThumbnailSheet.kt`、`ReaderTransformState.kt` | 阅读器 | 见 1.9 |
| `ui/theme/Theme.kt`（Phase 1） | 设置/全局 | 暴露 `internal fun mangaColorScheme(seed: Long, dark: Boolean): ColorScheme`；补全 `surfaceContainer*` 等色槽并随 seed 生成（否则主题色预览器无法与全局一致） |

> 上述组件都是「新文件 + 在 Phase 落地时替换 screen 内部实现」；本设计阶段不创建源码文件。组件需保证不改变 `MangaRoot` 导航签名与各 Screen 对外参数。

---

## 9. 新增 i18n 文案（必须改 `manga-app/tools/i18n/gen_strings.py`，禁止手改 `Strings.kt`）

现有可直接复用的关键 key：`reader.localReading/noPages/zoomIn/zoomOut/refreshPage/switchLayout/pageN/jumpToPage/pageOfTotal`；`favorites.*`（含 `selectedN`→`selectedCount` 辅助）；`downloads.*`（`title/pauseAll/resumeAll/empty/scanning/enriching/scanLocal/pendingInfo/fillInfo/imported/metadataMissing/reloadInfo/removeConfirmTitle/removeImportedBody` 等）；`history.title/clear/empty/progress/resume`；`settings.*`（含 `preloadPages/concurrentDownloads/directNote/customDir` 辅助）；`account.*`；`gate.*`。以下为设计新增 key 建议（需评审确认命名后写入 `gen_strings.py` 并运行 `python tools/i18n/gen_strings.py`；带 `%` 的模板同时在 `i18n/Format.kt` 增加可读辅助函数）：

| Section | Key | English | 简体中文 | 使用位置 |
| --- | --- | --- | --- | --- |
| reader | `hudMore` | More actions | 更多操作 | 阅读器顶部胶囊溢出按钮语义 |
| reader | `pagePanel` | Page overview | 页码面板 | 进度条右侧 / 快捷按钮语义 |
| reader | `progress` | Reading progress | 阅读进度 | 进度条语义 |
| downloads | `overviewActive` | Downloading | 进行中 | Bento 主格 |
| downloads | `overviewTotal` | %1$d titles | 共 %1$d 本 | Bento 主格副标题 |
| downloads | `overviewAggregate` | Overall progress | 总进度 | Bento 聚合进度语义 |
| downloads | `overviewStorage` | Storage used | 已占用空间 | Bento 副格 A |
| downloads | `overviewStorageFiltered` | Storage used (filtered) | 已占用空间（当前筛选） | Bento 副格 A |
| downloads | `overviewIssues` | Needs attention | 待处理 | Bento 副格 B |
| downloads | `overviewCompleted` | Completed | 已完成 | Bento 副格 B |
| history | `today` | Today | 今天 | 历史分组标题 |
| history | `yesterday` | Yesterday | 昨天 | 历史分组标题 |
| history | `earlier` | Earlier | 更早 | 历史分组标题 |
| history | `clearConfirmTitle` | Clear reading history? | 清空阅读历史？ | 历史清空确认弹窗标题 |
| history | `clearConfirmBody` | This removes all %1$d reading records. Downloaded files are not affected. | 将删除全部 %1$d 条阅读记录，不会删除已下载文件。 | 历史清空确认弹窗正文（加 Format 辅助） |
| history | `cleared` | Reading history cleared | 阅读历史已清空 | 清空后 Snackbar |
| settings | `generalSection` | General | 通用 | 设置分组标题 |
| settings | `showPageNumber` | Show page number | 显示页码 | 设置读取行 |
| settings | `showPageNumberDesc` | Show the current page indicator while reading. | 阅读时显示当前页页码指示。 | 上述行 supporting |
| settings | `preferJapaneseTitle` | Prefer Japanese title | 优先显示日文标题 | 设置读取行 |
| settings | `preferJapaneseTitleDesc` | Use the original Japanese title when available. | 有日文原标题时优先显示。 | 上述行 supporting |
| settings | `foregroundDownloads` | Keep downloading in background | 后台继续下载 | 设置下载行 |
| settings | `foregroundDownloadsDesc` | Runs a foreground service so downloads continue while the app is in the background or the screen is off. | 使用前台服务，切到后台或锁屏时仍继续下载。 | 上述行 supporting |
| settings | `themeColor` | Theme color | 主题色 | 外观组行 |
| settings | `themeColorDesc` | Used when dynamic color is off. | 关闭动态取色时生效。 | 外观组行 supporting |
| settings | `themePreview` | Live preview | 实时预览 | 主题色预览卡标题 |
| settings | `themeDynamicHint` | Dynamic color is on. Picking a color turns it off. | 动态取色开启中，选择主题色会关闭它。 | 色板辅助提示 |
| settings | `themeColorApplied` | Theme color updated | 主题色已更新 | 选色 Snackbar（可选） |
| settings | `version` | Version %1$s | 版本 %1$s | 关于组行（加 Format 辅助） |
| account | `showKey` | Show API key | 显示 API Key | 登录输入框 trailing 语义 |
| account | `hideKey` | Hide API key | 隐藏 API Key | 同上 |
| account | `copyKey` | Copy API key | 复制 API Key | 生成 Key 卡片 |
| account | `keyCopied` | API key copied | 已复制 API Key | 复制后 Snackbar |
| account | `pasteKey` | Paste | 粘贴 | 输入框粘贴操作（可选） |
| account | `logoutConfirmTitle` | Sign out? | 退出登录？ | 退出确认弹窗标题 |
| account | `logoutConfirmBody` | Local favorites and downloads stay on this device, but syncing stops. | 本地收藏和下载会保留，但将停止同步。 | 退出确认弹窗正文 |

> 如希望色板显示名称而非 hex，可再加 4 条 `settings.seedColorWisteria/Sakura/Teal/Sage`（对应 `01 §2.3` 的 4 套预设）；否则用 hex 文本即可（`#6750A4` 等不随语言变化，无需 i18n）。

---

## 10. 无障碍、性能与适配细则

1. **触控区**：HUD 图标、缩略图卡片（≥ 84dp 宽）、BottomSheet 关闭、筛选 chip、设置行、色块（≥ 48dp）、Switch 行整行、历史「继续」均满足 `48dp × 48dp` 最小热区；视觉尺寸可小于热区（用 `minimumInteractiveComponentSize()` 或外层 padding）。
2. **读屏与语义**：
   - 阅读器：进度条 `progressBarRangeInfo` + `contentDescription`；HUD 按钮沿用现有 `zoomIn/zoomOut/refreshPage/switchLayout/back` 文案；缩略图 `contentDescription = pageN(index+1)`（现有 `s.pageN` 可复用）或新增页码语义；底部面板打开时 TalkBack 焦点进入头部标题。
   - 收藏/下载：多选顶栏标题读出 `已选 N 项`；选中卡片 `selected` 状态；批量操作按钮保留 `exitSelection/bulkDownloadSelected/bulkDeleteSelected`；视图切换按钮 `viewList/viewGrid` 按目标态切换。
   - 下载：进度条 `progressBarRangeInfo`（不确定时 `Indeterminate`）+ 可见文字 `done/total · 状态`；Bento 每格合并语义。
   - 设置：Switch 行合并语义（`Role.Switch` + `stateDescription` 或让 M3 Switch 自己播报，避免双重播报）；Slider 自带语义；色块 `Role.RadioButton` + `selectableGroup` + hex/名称描述。
   - 门控/登录：所有图标按钮有语义；输入框有 `label`；错误条 `liveRegion` 或 `semantics { error(...) }` 让读屏感知失败原因。
3. **Reduce Motion**：自定义无限动画（波形相位、Bento 脉动）在系统动画关闭时停止流动；缩放/位移弹簧退化为短淡入或瞬时；进度条仍平滑更新数值（不用波形流动）。Compose 内置 `animate*AsState`/`AnimatedVisibility` 默认随系统动画缩放，自定义 Canvas 动画需自行读取 `Settings.Global.ANIMATOR_DURATION_SCALE`（可封装在 `MangaMotion.reduceMotion(context)`，Phase 1 提供）。
4. **性能**：
   - 阅读器：`graphicsLayer`/`Canvas` 绘制块中读取动画状态避免重组；HUD 显隐仅作用在 HUD 层；缩略图 `ImageRequest.size()` 限尺寸；面板关闭后释放缩略图组合（`ModalBottomSheet` 条件渲染已满足）。
   - 下载：波形相位状态只在绘制 lambda 读取；`LazyColumn/LazyVerticalGrid` 稳定 `key`；Bento 数据计算用 `remember(downloads, filter)` 保持；避免对每行无限动画（仅运行中条目）。
   - 设置：Slider 松手提交；`SettingsGroup` 内状态提升避免整页重组；切换主题/深浅色通过 `MaterialTheme` 重组，预览器局部使用 `MaterialTheme(colorScheme = ...)` 隔离，避免影响全局。
   - 列表切换：`AnimatedContent` 只影响可见项；stagger 上限 6 项（20ms 步进，总延迟 ≤100ms，同 `01`/`02`）。
5. **RTL 与布局方向**：阅读器 RTL 与进度条方向联动；其余页面使用 `start/end` 内边距（`padding(start=...)` 等）而非固定 left/right；中文/英文 `label` 长度差异下按钮不挤压（`maxLines`、`weight` 合理分配）。
6. **大字体（1.3x）与小屏**：HUD 标题省略、胶囊高度自适应上限；设置行支持文本换行并自适应高度；门控/登录可滚动；BottomSheet 内容可滚动到操作按钮；导航栏/状态栏 Insets 在 edge-to-edge 下正确避让。

---

## 11. 实施顺序、验证与回滚

本文件覆盖的页面位于总览 Phase 3（阅读器）与 Phase 4（收藏/下载/历史/设置/门控/登录），建议落地顺序：

1. **阅读器（Phase 3）**：先接入 `ReaderHudState` + 自动显隐 + 顶部/底部胶囊 + 渐变压暗 → 换 `ReaderScrubber` → 换 `PageThumbnailSheet` → 重写缩放动画 → 页面翻页变换与加载淡入。每步都保持 `stepRef`、布局与历史写入不变；先交付可编译版本再叠加动效。
2. **收藏/下载（Phase 4）**：先抽 `ViewModeToggle` 与共享切换容器 → 收藏多选形变顶栏 + 选中态 → 下载 Bento 卡 + `WaveProgressBar` → 下载条目与分组样式。
3. **历史/设置/门控/登录（Phase 4）**：历史分组与清空确认 → 设置分组组件 + Switch/Slider 行 → 主题色预览器（依赖 Phase 1 的 `mangaColorScheme`）→ 门控 → 登录。
4. **收尾**：i18n 新 key 通过 `gen_strings.py` 生成并全量检查中英文；无障碍抽检；Reduce Motion 抽检；性能（Profile）抽检。

**每步验证命令**（与总览一致）：

```bash
cd manga-app/android
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

**回归关注点**：数据层与 Repository 零改动；阅读器历史进度写入；本地/离线页面读取；多图床回退；下载前台服务与暂停/继续；收藏云同步推送；SAF 目录授权；主题色与动态取色的组合（暗色 + 自定义 seed + 动态取色关闭）；中英文切换与 RTL；系统动画关闭；TalkBack 关键路径。

**回滚策略**：所有新增组件放在独立新文件，屏幕文件改动集中在组合层；任一页面出现回归可按单个屏幕文件 + 其新组件回退，不影响数据与其它页面。本阶段（仅文档）**不触碰任何现有源码**。
