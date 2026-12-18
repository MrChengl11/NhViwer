# NhViwer UI 与动效重设计总览及实施路线图

> **设计原则声明**：本阶段严格遵循「**先设计评审、不直接覆盖现有源码**」原则，所有产出均位于 `manga-app/docs/ui-redesign/`，现有 Kotlin 与 XML 源码保持原状，待方案与交互原型确认后再分阶段落地。

---

## 1. 设计目标：Material 3 Expressive（最新安卓审美）

当前工程已具备极佳的现代化底座（`compileSdk = 37`、`targetSdk = 37`、`composeBom = "2026.09.00"`、`navigation = "2.10.2"`、`coil = "3.6.3"`，且 `MainActivity.kt` 已启用 `enableEdgeToEdge()`），但界面仍停留在「功能可用、默认 M3 控件直出」的初级阶段。

本次重设计延续 **Material Design 3** 体系，向 **Android 15/16/17 Material 3 Expressive（M3E）** 演进：
1. **更丰富的层级感（Surface Tonal Hierarchy）**：利用 `surfaceContainerLowest` 至 `surfaceContainerHighest` 取代单一平铺背景与生硬分割线。
2. **有生命力的物理动效（Spring-driven Motion）**：区分**空间变换弹簧（Spatial Springs，带微弹性回弹）**与**视觉效果弹簧（Effects Springs，无过冲平滑过渡）**，告别状态硬切。
3. **连续的视线引导（Shared Element & Container Transform）**：从封面卡片到详情页 Hero、再到阅读器，以及首页搜索栏展开，建立连续的空间因果关系。
4. **最新安卓组件形态**：Android 16 分组设置卡片（外圆角 `24.dp` + 内圆角 `4.dp`）、胶囊悬浮阅读 HUD、连接式/分段式操作组、原生 `Switch` 替代布尔型 `FilterChip`。

---

## 2. 现有界面逐项诊断（基于源码审查）

| 模块 / 文件 | 现状问题 | 重设计方向 |
| --- | --- | --- |
| `ui/theme/Theme.kt` | 仅定义基础色槽（缺少 `surfaceContainer*`、`tertiary`、`outlineVariant` 等），无 `Typography`、`Shapes` 与 Motion 规范；未充分体现动态取色与自定义种子色的色阶丰度 | 补全 M3E 色彩层级、Expressive 排版（强调标题与等宽数字 `tnum`）、统一圆角家族与 Spring Motion Token |
| `ui/MangaRoot.kt` | `NavHost` 无定制过渡与共享元素上下文；`Scaffold(padding)` 统一包住所有路由，导致阅读器等全屏沉浸页无法完全摆脱外层约束 | 引入 `SharedTransitionLayout`；分离底栏主路由与全屏沉浸路由的 Insets 处理；优化底栏选中胶囊与弹跳动效 |
| `ui/components/Common.kt` | `GalleryCard` 静止无按压反馈，收藏标记仅是一个 `10.dp` 圆点；加载状态只有居中 `CircularProgressIndicator` | 增加按压微缩放弹簧（`0.97f`）、渐隐图片加载 + Shimmer 占位、更精致的角落收藏/页数徽章与多选形变蒙层 |
| `ui/screens/HomeScreen.kt` | 搜索展开通过 `if (fieldVisible)` 硬切替换 `TopAppBar` 为 `OutlinedTextField`；`TabRow` 视觉较传统；无滚动收起/展开节奏 | 引入 `SearchBar` / 平滑胶囊搜索展开动画、M3E 分段切换器、支持滚动联动顶栏与网格交错入场 |
| `ui/screens/DetailScreen.kt` | 封面与标题为朴素横向排布；主按钮与下载按钮为常规 `Button` + `OutlinedButton`；评论区仅用 `HorizontalDivider` 隔开 | 封面提取氛围模糊底图（Hero Backdrop）+ 共享元素封面、连接式 CTA 按钮组、分类着色 Tag Chip 与卡片化评论区 |
| `ui/screens/ReaderScreen.kt` | 顶栏为生硬半透明黑条（`alpha = 0.55f`），显隐无动画；双击放大（`2.5f`）瞬时跳变；`PagePickerSheet` 仅为纯数字方块网格 | 悬浮胶囊式上下 HUD（滑入+淡出弹簧）、可拖拽页码进度条、弹簧缩放动画、带页码/预览感的新版跳页面板 |
| `ui/screens/FavoritesScreen.kt` & `DownloadsScreen.kt` | 列表/网格切换与多选顶栏均为瞬时切换；下载 `SummaryBar` 信息密度高但视觉较扁平 | `AnimatedContent` 平滑过渡多选态与视图切换；下载概览升级为 Bento 指标卡 + 平滑/波浪式进度动画 |
| `ui/screens/SettingsScreen.kt` & `GateScreen.kt` & `LoginScreen.kt` | 设置页大量开关使用 `FilterChip`（如深色模式、动态取色、音量键翻页），排版为平铺 `Column`；门控/登录页较简陋 | 采用 Android 16 风格圆角分组列表卡片（Grouped Cards）+ 原生 `Switch` + 主题色实时预览条 |

---

## 3. 文档与交付物结构（`manga-app/docs/ui-redesign/`）

| 文件 | 负责人 | 核心内容 |
| --- | --- | --- |
| `00-overview-and-roadmap.md` | 鸥鹭（`agy`） | 本文件：全局现状诊断、协作结构、渐进迁移路线图与验证门禁 |
| `01-design-system-and-motion.md` | 梅花（`claude`） | M3 Expressive 色彩、字体、形状、Spring 动效参数表与共享元素架构 |
| `02-browse-detail-search.md` | 阳春（`codex`） | 发现流、搜索、标签浏览、详情页与评论区的组件级重设计规范 |
| `03-reader-library-settings.md` | 长清（`dsh`） | 阅读器 HUD、收藏/下载/历史、设置页（Android 16 分组风格）、门控与登录页设计 |
| `preview.html` | 鸥鹭（`agy`） | 可在浏览器直接交互体验的 M3 Expressive 高保真视觉与动效原型 |

---

## 4. 渐进式落地路线图（Non-breaking Migration）

为保证应用在迁移过程中始终可编译、可测试、核心业务逻辑零回归，建议按以下 4 个阶段逐步替换：

### Phase 1：设计系统地基（零界面破坏）
- **目标文件**：`ui/theme/Theme.kt`（及同包内新增 `Color.kt`、`Type.kt`、`Shape.kt`、`Motion.kt`）
- **做法**：
  - 保留 `MangaTheme(settings: Settings, content: @Composable () -> Unit)` 对外签名不变。
  - 完善 `seededLight` / `seededDark` 的完整 `ColorScheme`（含 `surfaceContainer*`、`tertiary`、`outlineVariant`）。
  - 定义 `MangaMotion` 单例对象（统一提供 `fastSpatial/defaultSpatial/slowSpatial` 与 `fastEffects/defaultEffects/slowEffects` 六档 Spring Token，以及 `reduceMotion` 降级开关）和 `MangaTypography`、`MangaShapes`、`PALETTE_PRESETS`（四套种子，与 `01` 及 `preview.html` 对齐）。
- **验收**：旧页面在不修改一行代码的情况下即可享受更协调的色调层级与圆角默认值，编译与现有单测全绿。

### Phase 2：导航骨架与共享组件（`MangaRoot.kt` + `Common.kt`）
- **目标文件**：`ui/MangaRoot.kt`、`ui/components/Common.kt`（可拆出 `MotionPrimitives.kt`）
- **做法**：
  - 在 `MangaRoot` 中包裹 `SharedTransitionLayout`，通过 `CompositionLocalProvider` 向下提供共享元素作用域（避免侵入所有函数签名，低耦合接入）。
  - 区分主 Tab 路由（带悬浮/渐变边到边 `NavigationBar`）与全屏沉浸路由（`reader/{id}`），确保阅读器彻底脱离底部系统栏与外层 `padding` 干扰。
  - 升级 `GalleryCard`、`GalleryThumb`、`LoadingBox`、`ErrorBox`、`EmptyBox`，加入按压反馈弹簧、图片渐隐与微骨架占位。

### Phase 3：核心阅读流（`HomeScreen` → `DetailScreen` → `ReaderScreen`）
- **目标文件**：`HomeScreen.kt`、`SearchScreen.kt`、`TagBrowseScreen.kt`、`TagScreen.kt`、`DetailScreen.kt`、`CommentSection.kt`、`ReaderScreen.kt`
- **做法**：
  - **不动 ViewModel 与 Repository 契约**（`HomeViewModel`、`TagViewModel` 状态字段与分页去重逻辑保持原样）。
  - 先改造 `HomeScreen` 的搜索展开动画与双榜胶囊切换，绑定封面共享元素 key（如 `"cover-${item.id}"`）。
  - 再改造 `DetailScreen` 沉浸式 Hero 区、连接式阅读/下载按钮与卡片化评论区。
  - 最后改造 `ReaderScreen` 悬浮胶囊 HUD、弹簧双击缩放（`animateFloatAsState`）、进度条与升级版 `PagePickerSheet`。

### Phase 4：资产管理与系统设置（`Favorites` / `Downloads` / `History` / `Settings` / `Gate` / `Login`）
- **目标文件**：`FavoritesScreen.kt`、`DownloadsScreen.kt`、`FilterSupport.kt`、`HistoryScreen.kt`、`SettingsScreen.kt`、`GateScreen.kt`、`LoginScreen.kt`
- **做法**：
  - 为 `FavoritesScreen` 与 `DownloadsScreen` 的多选顶栏、视图模式切换引入 `AnimatedContent`。
  - 重构 `DownloadsScreen` 顶部概览为 Bento 风格数据卡，平滑插值进度条进度。
  - 使用 Android 16 风格分组列表组件重构 `SettingsScreen`（外圆角 `24.dp`、内圆角 `4.dp`、`2.dp` 间距），将布尔开关统一迁移为 `Switch` 行组件，并增加主题预览条。

---

## 5. 跨模块约束与质量门禁

1. **双语国际化（i18n）保护**：
   - `app/src/main/java/com/mangaviewer/app/i18n/Strings.kt` 由 `manga-app/tools/i18n/gen_strings.py` 生成，**禁止直接手改 `Strings.kt`**。
   - 重设计应尽量复用现有 `LocalStrings.current` 中的文案 key；若确需新增按钮提示或无障碍标签，必须先更新 `gen_strings.py` 并重新生成。
2. **无障碍与减少动画（Reduce Motion）**：
   - 保留原有 `contentDescription` 与 `semantics` 语义节点（例如下载扫描按钮的无障碍描述）。
   - 所有卡片、Chip、图标按钮触控区域不小于 `48.dp × 48.dp`。
   - 动画系统需尊重系统 `ANIMATOR_DURATION_SCALE == 0` 场景（Compose 内置动画默认随系统缩放，自定义物理手势需提供平滑回退）。
3. **验证与回滚**：
   - 每次只迁移一个 Phase 或单个 Screen，完成后运行：
     ```bash
     cd manga-app/android
     ./gradlew :app:testDebugUnitTest :app:assembleDebug
     ```
   - 在真机/模拟器上抽检：浅色 / 深色、Material You 动态取色开启 / 关闭、英语 / 简体中文切换、RTL 与连续滚动阅读、大字体缩放（`1.3x`）无截断。
   - 由于 `ViewModel` 与数据层保持不变，任何界面出现回归均可单文件回退而不影响数据库与离线下载数据。
