# 02 · 浏览、详情、检索与标签页重构设计

> **范围与状态**：本文件只给出设计、交互与实施约束，**不修改任何现有源码**。覆盖 `HomeScreen.kt`、`DetailScreen.kt`、`SearchScreen.kt`、`TagBrowseScreen.kt`、`TagScreen.kt`、`CommentSection.kt` 与 `Common.kt` 中的 `GalleryCard`。
>
> **设计系统依赖**：色彩、字体、形状、Spring Token、共享元素和边到边规则统一引用 `01-design-system-and-motion.md`。本文不再另立全局 Token；页面级参数均映射到 `MangaMotion`、`MangaShapes` 和 `MaterialExpressiveTheme`。

---

## 1. 目标、原则与页面动线

### 1.1 体验目标

把现有“功能正确的默认控件列表”升级为有编辑感、但不过度表演的 Material 3 Expressive 内容浏览体验：

1. **内容先行**：页面第一眼先看到作品、封面和标题，装饰不抢内容；无实质数据支撑的“猜你喜欢”、统计总数和搜索历史不凭空出现。
2. **连续因果**：从首页、搜索、标签列表点开的封面，原位放大成详情 Hero；返回时沿同一条路径回到原卡片和原滚动位置。
3. **有生命力的反馈**：按压、分段切换、搜索展开、收藏、入队与评论提交都有明确的前后状态；空间移动使用 Spatial Spring，文字和遮罩使用 Effects Spring。
4. **大而克制**：Expressive 体现在大标题、强字重对比、圆润形态和有节奏的布局，而不是全屏渐变、玻璃拟态或持续漂浮动画。
5. **状态不闪烁**：首次加载显示骨架；翻页保留现有内容；切换 Feed/排序优先淡切或留存旧内容；错误与空状态给出可执行动作，不让用户误以为内容真的为空。

### 1.2 页面与共享组件关系

```text
首页发现流 ──┐
搜索结果   ──┼─ GalleryCard / sharedBounds cover-{id} ─> 详情页
标签结果   ──┤                                              ├─ 标签详情
相关推荐   ──┘                                              ├─ 相关推荐
                                                             └─ 评论 / 阅读 / 下载

标签浏览 ── 字母胶囊轨 / 字母面板 ──> 标签结果
首页搜索胶囊 ── 展开 / 收起 ──> 发现内嵌搜索态
独立 search 路由 ── 复用同一套 SearchBar、快捷筛选与结果网格
```

建议抽出以下无业务状态组件，避免六个页面各自造轮子：

| 组件 | 责任 | 主要复用位置 |
| --- | --- | --- |
| `ExpressiveCollapsingHeader` | 大标题 ↔ 顶栏标题、滚动收起、顶栏背景渐显、可插槽 actions | 首页、标签浏览、标签结果 |
| `GalleryGrid` / `GalleryStateHost` | 自适应网格、首屏骨架、空/错/分页态、稳定 key | 首页、搜索、标签结果 |
| `GalleryCard` / `GalleryThumb` | 封面、收藏/多选状态、按压弹簧、入场、共享元素源 | 所有作品网格与相关推荐 |
| `SegmentedCapsuleSwitch` | 等宽双选项、滑动指示器、selectableGroup 语义 | 首页 Feed、标签排序 |
| `SearchExperience` | SearchBar、快捷筛选、结果与状态机 | 首页内嵌搜索、`SearchScreen` |
| `TagTone` / `TagChip` | 标签类型到动态色角色、胶囊与计数 | 详情分组、搜索快捷筛选 |
| `ConnectedActionGroup` | 阅读/下载两段式主操作 | 详情页 |
| `CommentComposer` / `CommentCard` | 评论输入、验证码展开、卡片与入场 | 详情页评论区 |

### 1.3 必须保留的现有业务语义

| 页面 | 现有行为 | 重设计约束 |
| --- | --- | --- |
| 首页 | `Feed.LATEST / POPULAR`；`switchFeed` 重载；距末尾 4 项自动续页；分页结果按 id 去重 | 不改变接口、顺序和去重；切换只改展示和缓存策略 |
| 首页搜索 | `clearSearch()` 只清空并留在搜索态；`exitSearch()` 才回发现流；返回键目前关闭搜索 | ×、取消、返回、键盘返回的语义必须保持；从详情返回不弹键盘 |
| 独立搜索 | `QUICK_FILTERS` 六种前缀；提交后只取首页结果、不分页 | 保留前缀与查询语法；不虚构搜索总量或新增分页接口 |
| 详情 | 收藏同步失败不回滚本地；下载先入队并提示；发评论成功后 `reload()` | 保留离线优先和提示语义；重载不得重播 Hero 入场 |
| 标签浏览 | 只列 `tag` 类型；`# + A..Z`；仓库按字母缓存 | 缓存与请求时机不改变；切换字母的旧请求结果必须丢弃 |
| 标签结果 | `date / popular` 两种排序；自动续页；ViewModel 跨详情保留 | 排序与滚动位置保留规则不退化 |
| 评论 | 草稿按 `galleryId` 自动保存；验证码可展开；提交中禁用按钮 | 草稿与提交状态不能因动画、重组或旋转丢失 |

---

## 2. 公共视觉与交互规范

### 2.1 大标题折叠栏

**初始态**：安全区下方保留充分的顶部留白，标题使用 `headlineSmall`（中文常规字重，英文可用 `titleLargeEmphasized`），左侧对齐；操作按钮在同一视觉行右侧。大标题栏不是一块永久占位的纯色工具条，其背景只在内容滚到下方时逐渐承托文字。

**收起态**：标题收缩为单行 `titleLargeEmphasized`（超过 1 行直接省略，完整文字保留语义描述），操作按钮由 40dp 视觉圆形容器渐变为透明图标按钮；背景从透明过渡到约 92% 的 `surface` + 极淡底部 `outlineVariant` 分隔。

**参数**：

- 优先使用当前 BOM 的 Expressive collapsing top app bar；若具体 API 签名不同，用 `NestedScrollConnection` + `graphicsLayer` 实现同样行为。
- 收起进度由滚动直接驱动，不额外套 tween 造成“追不上手指”；背景色、阴影和按钮容器使用 `fastEffects` 收敛。
- 顶部 action 的触控目标均为 `48.dp`；视觉圆形可保持 `40.dp`。
- 状态栏透明绘制，背景内容延伸到状态栏下；顶部文字与封面上的按钮必须叠加上方对比遮罩或 `surfaceContainerHighest` 容器。
- 不添加随滚动持续缩放的视差封面，减少滚动时的测量与重绘。

### 2.2 `GalleryCard`：质感、状态与反馈

沿用 01 的同心圆角：外容器 `24.dp`、封面 `20.dp`，外层 `padding = 4.dp`。卡片本体使用 `surfaceContainerLow`，不叠重阴影；若与背景对比不足，使用 `outlineVariant @ 45%` 的 1dp 内描边或提升到 `surfaceContainer`，不得同时叠加描边和明显阴影。

卡片结构（自上而下）：

1. **封面**：保持 `0.72` 竖版比例与 `ContentScale.Crop`。图片加载完成时用 `defaultEffects` 淡入；首帧即保留确定尺寸，避免网格跳动。空路径使用 `imagePlaceholder` + `NoImage` 图标，不再裸出文字。
2. **收藏角标**：右上角 `8.dp` 内缩，视觉容器 `32.dp` 圆形 `surfaceContainerHighest @ 92%`，使用 `favoriteAccent` 实心心形；不再用 10dp 裸色点。角标是状态指示，不单独抢占点击热区。
3. **标题**：按 01 §3.4 保持 `bodySmall` / 信息密集时 `labelMedium` 档位，最多 2 行，行高稳定；不使用会挤压中文小字的超粗字重。
4. **元数据**：`labelSmall`、`onSurfaceVariant`、等宽数字；沿用 `statsPages` 文案，不拆成未经本地化的裸数字。

交互状态：

- **按压**：`combinedClickable` 的交互源驱动 `graphicsLayer` 缩放 `1 → 0.97`，使用 `fastSpatial`；松手回 1。缩放只作用于视觉，不改变布局或点击边界。
- **默认水波**：裁切在 24dp 外轮廓内，颜色跟随 `primary`；不要用自定义长方形遮罩盖住系统触感。
- **选中**：以 `primary` 2dp 外描边 + 35% `scrim` 封面蒙层表达；右上角收藏徽章形变为 `primary / onPrimary` 的圆形勾选。`selected` 优先级高于 `favorite`，避免两个角标重叠。
- **长按**：保留 `onLongClick`；没有多选能力的页面不显示“可长按”的假入口。
- **收藏切换**（详情或后续支持独立点击处）：心形颜色使用 `fastEffects`，缩放 `1 → 1.15 → 1` 使用 `fastSpatial`；不要整张卡片弹跳。
- **语义**：卡片合并标题、页数、收藏状态与选中状态；长标题完整可被 TalkBack 读出，视觉省略不影响语义。触控区域至少覆盖整张卡片，不因 4dp padding 缩小命中区。

**首次入场与交错**：

- 仅在新内容批次首次进入视野时播放：透明度 `0 → 1`（`fastEffects`）、纵向 `12.dp → 0` 与缩放 `0.985 → 1`（`fastSpatial`）。
- 每项延迟 `20 ms`，最多 6 项，总延迟不超过 `100 ms`；第 2 页及以后只做约 `120 ms` 的淡入，不再逐项排队。
- 用批次 token + `item.id` 记录“已入场”，滚动出屏再回来、收藏变化、评论重载和配置变化均不重播。
- 系统关闭动画时取消位移、缩放与交错，只保留一次短淡入或直接显示。

### 2.3 网格与页面状态

- 列宽仍采用自适应网格；在 360dp 典型手机上保持双列，在 320dp 或 `fontScale ≥ 1.5` 时允许退为单列，而不是把标题压成难以辨读的多行。
- 标准边距建议 `16.dp`，列间距 `12.dp`、行间距 `16.dp`；相关推荐等横向轨道可使用 20/24dp 起始边距形成更舒展的编辑感。
- 一级 Tab 页面（首页、标签浏览）接入 01 的悬浮底部导航后，滚动容器使用 `contentPadding.bottom = 96.dp + navigationBarsBottom`，最后一行与分页提示不得被导航胶囊遮住；二级页面只按系统导航栏/IME 避让。
- 首屏加载使用 6 张同圆角骨架卡，不显示居中大转圈；骨架高光按 01 §5.6，关闭动画时变静态色块。
- 加载下一页时保留当前卡片，在底部显示胶囊式 `LoadingIndicator` 与固定高度容器；失败时原位替换为“重试本页”胶囊按钮，避免用户回到最顶部。
- 空/错状态使用 01 定义的 Expressive 形态底板 + 标题 + 描述 + 胶囊主按钮。错误显示真实错误原因，重试动作沿用原回调。

### 2.4 状态与列表连续性的统一规则

1. **列表 key 永远使用业务 id**；评论、标签分组、相关推荐使用带命名空间前缀的 key，禁止用索引充当动画身份。
2. **首屏加载**与**已有内容刷新**分开：首屏可用骨架；已有内容时不整屏替换成转圈。Feed 切换或排序变化若能保留旧快照，先淡出旧内容并加上刷新指示；首版若暂不缓存，则使用骨架且不得闪出错误空态。
3. **搜索结果绑定 `activeQuery`**：新关键词提交后不把旧关键词结果标成新结果；清空后进入提示态；请求完成时检查关键词/排序/字母 token，丢弃过期响应。
4. **跨页返回**：首页 Feed、标签排序、搜索关键词与滚动位置、详情评论输入草稿都要保留；只有显式切换排序/字母时才回到列表顶部。
5. **减少动画**：全局遵循 `ANIMATOR_DURATION_SCALE == 0`、系统 Reduce Motion 或应用省电降级；位移、缩放、交错和循环骨架退出，保留必要状态变化和焦点移动。

---

## 3. 首页发现流（`HomeScreen.kt`）

### 3.1 布局骨架

```text
┌──────────────────────────────────────┐
│ status bar                           │
│ 发现                         ⌕  ◷  ⚄  │  ← 大标题栏；滚动后收为紧凑顶栏
│                                      │
│  ╭─────── 分段胶囊轨道 ───────╮       │
│  │  最新        │   最多收藏   │       │  ← 两个等宽选项，指示器滑动
│  ╰────────────────────────────╯       │
│                                      │
│  ┌────────────┐  ┌────────────┐      │
│  │ GalleryCard│  │ GalleryCard│      │
│  │  24 / 20dp │  │  24 / 20dp │      │
│  └────────────┘  └────────────┘      │
│  … 自动续页 / LoadingIndicator       │
└──────────────────────────────────────┘
```

### 3.2 折叠大标题与顶栏操作

- 初始大标题只显示现有 `s.home.discover`；不硬编码“Today / 为你推荐”等新文案。若以后增加编辑性副标题，必须先更新 `gen_strings.py` 再生成 `Strings.kt`。
- 顶部三个操作保持现有顺序与含义：搜索、历史、随机。视觉采用 40dp 圆形 `surfaceContainerHigh` 容器；随机入口可用 `tertiaryContainer` 做温和强调，但仍保持同一尺寸。
- 滚动至约大标题剩余高度不足 56dp 时进入紧凑态：标题变为 `titleLargeEmphasized`、操作圆容器淡出。搜索、历史和随机始终可点，不因收起而移入溢出菜单。
- 顶栏状态变化使用 `fastEffects`，标题位置随滚动连续变化；不要让内容跳动或出现空白夹层。
- 从详情返回时恢复滚动位置和已收起状态；不要自动滚回顶部，也不要为了播放入场动画重新创建网格状态。

### 3.3 Feed 分段胶囊

使用 `SingleChoiceSegmentedButtonRow` 的语义或自绘等价物，视觉为两层胶囊：

- 外轨道：`surfaceContainerHighest`，全圆角，高 `48.dp`，左右与网格外边距对齐或略窄 8dp；轨道内 padding 4dp。
- 选中指示器：`secondaryContainer` 胶囊，高 40dp，宽度为轨道一半；位置由共享/滑动布局驱动，使用 `defaultSpatial`，不得用 `AnimatedVisibility` 做硬切或分别淡入两个背景。
- 标签文字：`labelLarge`，未选 `onSurfaceVariant`，选中 `onSecondaryContainer`；颜色使用 `fastEffects`。可选图标只保留一个方向性图标，避免两个选项同时堆图标。
- 只有两个选项时保持等宽；语义为互斥选项卡组（`Role.Tab` / selected state），整段可点，视觉胶囊不等于点击热区。
- 切换时：先移动指示器，再让旧内容淡出并滚到顶部。若目标 Feed 已有缓存，直接用其列表与上次滚动位置；若无缓存，显示骨架和轻量刷新指示，禁止短暂出现“暂无内容”。
- 连续快速切换以最后一次选择为准；旧请求结果不得覆盖当前 Feed。

### 3.4 网格与续页

- 保留 `GalleryCard` 的统一外观、`0.72` 封面比例和自动续页触发阈值（末尾前 4 项）。
- 首屏使用 6 张骨架卡；翻页显示底部胶囊加载态，保留已有卡片。
- 底部文案 `swipeUpLoadMore` / `endOfList` 保留为辅助信息；到列表末尾可换成细的居中小胶囊“已到底”，不要大块留白占据一整行。
- 从详情返回必须恢复 `HomeViewModel` 的 Feed、items 与网格滚动；搜索进入详情返回还应恢复搜索态，见 §4。

---

## 4. 搜索：展开、筛选与独立搜索页

### 4.1 统一结构，避免两套搜索体验漂移

当前存在两条搜索实现：首页内嵌搜索与 `SearchScreen.kt` 的独立搜索。两者视觉与行为已开始分叉。建议分两步收敛：

1. **首期**：抽出 `SearchBarSurface`、`QuickFilterRail`、`SearchResultsGrid` 与 `SearchStatusView`，Home 与 `SearchScreen` 共用；各自状态持有方式暂不变。
2. **完成期**：首页搜索和 `search` 路由共享同一 `SearchUiState` / 查询执行器，只有“覆盖层”与“普通路由”的外壳不同，避免重复写清空、提交、错误和结果持久化。

### 4.2 M3 SearchBar 展开动效

**收起入口**：首页顶栏搜索按钮的 40dp 圆形视觉，拥有共享元素 key `"search-bar"`（见 01 §6.2）。点击后：

1. 搜索按钮容器从原位置展开为靠近状态栏下方、左右各 16dp 的 56dp SearchBar；外轮廓由全胶囊过渡到 28dp 顶角卡片（展开态），使用 `slowSpatial`。
2. 大标题和顶栏其他操作向上退场/淡出，不与输入框抢焦点。
3. 搜索面板的 `surface` 背景从入口向外扩展，其他内容在 `fastEffects` 中淡出；不要用整屏不透明黑幕硬切。
4. 输入框在展开转场完成后请求焦点，焦点与 IME 不抢动画；只在用户主动唤起时弹键盘。从详情返回不主动抢焦点。
5. 展开态顶部固定 SearchBar：前置搜索图标、单行输入、有内容时显示 ×；右侧保留明确的“取消”文本按钮。取消恢复入口位置并回到原列表滚动处。

**收起**：按返回、取消或预测性返回时沿反路径收回 `"search-bar"` 并恢复首页标题；键盘先按系统规则退场，不抢动画。

**实现选择**：优先使用 BOM 中 Material 3 Expressive 的 `SearchBar` / 全屏展开能力；若组件内部无法与首页 `SharedTransitionLayout` 对齐，则保留相同尺寸、圆角、颜色和焦点时序，用共享 bounds 外壳包住真实输入框。不得为了追动画拆掉真实文本输入与 IME 能力。

### 4.3 搜索框内的完整状态机

沿用现有 Home 搜索状态，并明确每个动作：

| 状态 / 动作 | 视觉 | 数据与行为 |
| --- | --- | --- |
| 初始空查询 | 保留 SearchBar；下方展示提示语与快捷筛选胶囊 | 不弹键盘；不伪造最近搜索或热门词 |
| 输入中、未提交 | 输入文字、× 出现；提示区仍可见 | 只更新本地 query，不提前清掉当前结果态之外的内容 |
| 提交中 | 结果区骨架或从提示区平滑切入；搜索按钮进入忙碌态 | 提交 `vm.search(q)`；禁用重复提交；保留 query |
| 有结果 | 固定 SearchBar + 结果网格 | 复用 GalleryCard，无分页，保持当前接口限制 |
| 无结果 | 搜索图标形态底板 + `noResultFor` 文案 | 保留 query 与 SearchBar，用户能直接修改 |
| 请求失败 | 内联错误卡 + 重试胶囊 | 重试使用同一 query；不能误显示为空结果 |
| 点击 × | 清空输入与结果，仍停留在展开搜索态并重新聚焦 | 继续调用 `clearSearch()` 语义，绝不能意外退出搜索 |
| 取消 / 返回 | 收起并回发现流 | 对应现有 `closeSearch()` / `exitSearch()`；键盘可见时系统先处理键盘返回 |

从搜索结果进入详情再返回：保留展开态、query、结果和滚动位置；只有用户主动点搜索入口时才重新弹键盘。进程重建时至少恢复 query 与展开态；若结果无法恢复，显示该 query 的加载态而不是空结果。

### 4.4 快捷筛选胶囊

- 沿用六个现有前缀：`language:`、`tag:`、`artist:`、`parody:`、`character:`、`group:`。未验证服务端能力前不自行增加 `category:`。
- 使用横向可滚动胶囊轨道，视觉高 36dp、触控高至少 48dp；采用 `TagTone` 对应色，图标 + 类型名，不靠颜色单独区分。
- 点按将前缀插入当前查询并请求焦点：
  - 查询为空或末尾无内容时补一个空格再插入；
  - 相同前缀已出现时避免重复插入，只把光标移到该 token 末尾/请求焦点；
  - 选中语义表示“当前查询含该前缀”，而不是永久开启的过滤器。
- 胶囊按压使用 `fastSpatial`，底色变化使用 `fastEffects`；插入文本后光标与 IME 保持稳定。

### 4.5 独立 `SearchScreen`

- 用同一 56dp SearchBar 替换 `TopAppBar + OutlinedTextField`，作为页面顶部第一焦点；标题可从独立 TopAppBar 弱化为小号 eyebrow 或直接省略，避免再堆一层标题。
- 支持键盘 `ImeAction.Search` 与搜索按钮/输入框动作提交；空白查询禁用提交，不再发起无意义请求。
- 快捷筛选、结果网格、加载/空/错状态与 Home 搜索完全一致。
- 把 query、结果、提交状态与网格位置放入可保存状态或 ViewModel；进入详情再返回时不丢结果。并发提交使用查询 token 丢弃旧响应。
- `search` 路由遵循 01 的预测性返回：输入框聚焦为空时先收键盘/返回上一页；有结果时返回上一页。首页内嵌搜索是状态覆盖层，仍保持“返回一次回到发现流”的现有语义。

---

## 5. 详情页（`DetailScreen.kt`）

### 5.1 布局骨架与边到边层级

```text
┌──────────────────────────────────────┐
│ status bar                           │
│ [返回]                    [收藏]      │  ← 浮在氛围背景上的 48dp 控制
│                                      │
│       ╭────────────────────╮         │
│       │   High-res cover   │ 164×228 │  ← key 注册在 24dp 海报外框；20→24dp 过渡
│       │   sharedBounds     │         │
│       ╰────────────────────╯         │
│  blurred cover backdrop → surface    │
├──────────────────────────────────────┤
│ 标题（最多 3 行，完整语义）           │
│ 副标题 / 现有统计信息                 │
│ ╭──────────── 阅读 ─────┬── 下载 ──╮  │  ← 连接式 CTA
│ ╰────────────────────────┴──────────╯  │
│ [分类]  ╭────╮ ╭──────╮               │
│          ╰────╯ ╰──────╯               │
│ … 彩色分组标签（每组 24dp 容器）       │
│ 相关推荐 · n            → 横向轮播     │
│ 评论（n）                             │
│ ╭──────── 评论输入卡 ─────────╮        │
│ │ 评论卡片 1                  │        │
│ │ 评论卡片 2                  │        │
└──────────────────────────────────────┘
```

- 详情路由必须真正边到边：内容绘制到状态栏下，`MangaRoot` 不得再给该路由套一层系统栏 padding；内容底部按导航栏与 IME 分别避让。
- 顶部返回与收藏按钮位于 Hero 之上，使用 `surfaceContainerHighest @ 90%` 的 40dp 视觉圆形 + 48dp 触控；浅色封面与深色封面都要保证对比，并通过 `WindowInsetsControllerCompat` 随封面与遮罩亮度切换状态栏图标明暗，无法可靠计算时统一叠顶部 `scrim`。
- 当主内容向上滚过海报下沿后，顶部操作栏背景以 `fastEffects` 渐显为 `surface @ 92%`；不再保留一块固定不透明 Title TopAppBar。
- 收藏图标颜色从 `onSurfaceVariant` 到 `favoriteAccent` 用 `fastEffects`，轮廓/实形切换可用 `fastSpatial` 微缩放；保留现有本地收藏与账号同步失败提示，不在失败时回滚本地或丢失反馈。

### 5.2 沉浸式封面背景与共享元素 Hero

**背景层**

1. 使用当前作品的封面生成低分辨率模糊底图，铺满顶部约 `320–360dp` 的 Hero 舞台；底图建议先缩到约 64–96dp 宽再模糊并用 `ContentScale.Crop` 放大，避免对全分辨率图片实时模糊。
2. 在底图上叠三层：
   - 顶部到 32% 高度的 `scrim` 渐变，保证状态栏和白色返回/收藏图标可读；
   - 底部从透明过渡到 `surface` 的渐变，让海报和正文自然接到页面背景；
   - 极轻的 `primary @ 6%` 洗色，让非动态取色种子也能融入页面主题。
3. 不支持硬件模糊、图片仍加载或封面为空时，退回由封面平均色派生的静态色调或 `primaryContainer → surface` 渐变，不出现纯黑闪块。
4. 背景不做循环缩放、视差或旋转；只作为静态氛围层，避免掉帧和视觉疲劳。

**Hero 封面**

- 紧凑竖屏：海报约 `164 × 228dp`，水平居中，位于状态栏与顶部按钮下方的舞台中央偏下；正文在其下方左对齐。不要将长标题压在海报上。
- 展开宽屏 / 平板（可用宽度 ≥ 600dp）：左侧海报、右侧标题/副标/CTA 的双列 Hero；背景仍横跨整宽，正文起点与海报垂直居中对齐。
- 浮动海报使用 `24.dp` 外框、`4.dp` 内边距与 20dp 内图保持同心；若宽屏布局改为贴边展示，则外轮廓回到 0dp，不混用两套形态。上方叠一层极淡高光边缘可提升暗色封面的轮廓，但不加厚阴影。

**共享元素转场**

- 全局使用 01 的 `SharedTransitionLayout`。来源卡片的 20dp 封面节点注册 `cover-${id}`，详情把同一 key 注册在最外层 24dp 海报容器上（`sharedBounds`，`ScaleToBounds`，`defaultSpatial`）；内图不再注册第二个 key，其裁剪由外层海报容器统一承担，避免双重裁剪与圆角跳变。标题 `title-${id}` 与收藏 `favorite-${id}` 作为第二阶段的补充，长标题或会多行重排时先不注册 title，避免文字在两三行间扭动。
- 详情只保留一个主封面持有 `cover-${id}`；相关推荐若出现当前作品本身，该卡片不注册共享元素，避免同屏重复 key。
- 来源页在点击前把当前 `GalleryUi` 的轻量预览（id、title、subtitle、thumbPath、pages、favorites）写入临时预览缓存并随导航传递；详情尚未收到完整 API 响应时先用预览与同一 Coil 缩略图模型渲染同尺寸 Hero 和标题，待完整数据返回后再以 `defaultEffects` 渐入高清图，避免转场先消失再出现。
- 冷启动、通知直达或预览缓存不存在时，Hero 位置仍先保留带 key 的占位容器，封面与文字淡入，不把共享元素延迟到数据加载完成后才注册。
- 进入详情的非共享内容延后约 80ms 淡入（`fastEffects`）；返回列表走相同共享元素反路径，原列表位置与已加载卡片不重建。
- 详情因发表评论而 `reload()` 时，只在“首次无内容 → 有内容”时播放一次入场；后续刷新原地更新统计、标签和评论，**不得重播 Hero、背景淡入或触发共享元素**。

### 5.3 标题与连接式 CTA 按钮组

- 主标题使用 01 的 `headlineSmall → headlineLargeEmphasized` 规则：英文/短标题可用强调体，长标题或 CJK 超过 2 行时退回常规字重，最多 3 行；副标题与统计信息用 `bodyMedium` / `labelLarge`，保持现有 `statsDetail` 文案。
- 若后续补齐“页数 / 收藏 / 评论”三组本地化标签，可把统计信息升级成一行 3 个紧凑的 `surfaceContainerLow` 指标胶囊，数字使用 `tnum`；文案未补齐前保持单行现有格式，不显示无标签裸数字。
- 阅读与下载组成一个连接式胶囊组，统一高度 `56.dp`、外轮廓全圆角；两段间保留 `2.dp` 的页面背景色接缝，形成“相连但可辨”的物理分组：
  - **开始阅读**：占约 1.6 份宽度，`primary / onPrimary`，前置阅读图标，标签 `labelLargeEmphasized`；点击进入现有 `reader/{id}?page=0`，由阅读设置决定起点。
  - **下载**：占 1 份，`secondaryContainer / onSecondaryContainer`，前置下载图标；继续调用现有入队与前台服务逻辑，并保留 Snackbar 提示。
  - 如果 BOM 提供 Expressive `ButtonGroup`，优先使用其形变与状态能力；否则用 `Surface` 外壳 + 两个圆角适配的子按钮实现等价视觉，不能把两个动作合并成一个语义按钮。
  - 按压各自使用 `fastSpatial`；加载/入队中只在下载段内显示小型 `LoadingIndicator`，不能把整组锁死到阅读按钮也失效。
- 第一版不虚构下载百分比：当前详情没有订阅下载行状态。二期若接入 `downloads` 状态，再把下载段升级为“排队 / 下载中 / 已下载 / 失败重试”的图标与文案形变。
- 极窄屏或 `fontScale ≥ 1.5` 时退为上下两枚全宽胶囊按钮，保证标签不截断；RTL 下顺序镜像，阅读仍是逻辑首段。

### 5.4 彩色分组 Tag

分组来源仍是 `groupTags(d.ui.tags)` 的固定顺序（`category → language → parody → character → artist → group → tag → 其余`），不改变路由 `tag/{type}/{id}?name=...`。

**颜色角色**

`TagTone` 以当前 `ColorScheme` 动态派生，不写死会与 Material You 打架的彩虹色；容器必须解析成不透明色，再检查文字对比度：

| 标签类型 | 容器角色 | 内容 / 强调色 | 图标建议 |
| --- | --- | --- | --- |
| `category` | `primaryContainer` | `onPrimaryContainer` / `primary` | Bookmark / Category |
| `language` | `tertiaryContainer` | `onTertiaryContainer` / `tertiary` | Translate |
| `parody` | `secondaryContainer` | `onSecondaryContainer` / `secondary` | AutoStories |
| `character` | `primary @ 10%` 叠 `surfaceContainer` | `onSurface` / `primary` | Face |
| `artist` | `tertiary @ 10%` 叠 `surfaceContainer` | `onSurface` / `tertiary` | Brush |
| `group` | `secondary @ 10%` 叠 `surfaceContainer` | `onSurface` / `secondary` | Groups |
| `tag` | `surfaceContainerHighest` | `onSurfaceVariant` / `onSurfaceVariant` | Sell |
| 未知类型 | `surfaceContainerHigh` | `onSurfaceVariant` / `outline` | Label |

动态取色开启时，三种主要容器自动换色，三个 alpha 派生容器也随对应角色变化；深色模式使用同一算法在深色 surface 上求值。颜色只是辅助线索，每组仍有图标和文字标题。

**分组块**

- 每组是一个 `surfaceContainerLow`、24dp 圆角的横向容器，组间距 12dp；这是普通独立卡片组，不套用 Android 16 分组列表的 2dp 卡间 / 16dp 组间距。内部顶部行放 28dp 圆角底色图标、组名 `labelLarge` 与可选数量，下面放可横向滚动的胶囊 Tag。
- Tag 胶囊视觉高 36dp、触控热区 48dp，使用该组容器/内容色；名称 `labelMedium`，计数 `labelSmall` 并以小圆点或细分隔区分，沿用 `tag.count`。
- 长标签最大宽度约 240dp，最多 2 行后省略，TalkBack 读出完整名称与数量；点击整体进入标签结果。按压使用 `fastSpatial`，水波裁在胶囊内。
- 每组的横向滚动位置按组类型保存，评论刷新或重载不回到最左端。横向 `LazyRow` 内容边距与容器内边距对齐，首尾胶囊不被圆角裁掉。

### 5.5 相关推荐轮播

- 标题改为 `titleLarge`（或 Expressive emphasized，视字体长度），右侧显示小号数量胶囊；下方是横向吸附轮播。
- 卡片复用 `GalleryCard` 的 24/20dp 同心圆角、图片加载态、按压弹簧和收藏状态；宽度建议 `152–164dp`，屏幕两侧保留 20dp 起始边距与外边距，让下一张卡片自然露出作为可滚动提示。
- 使用 `LazyRow` + `rememberSnapFlingBehavior` 实现稳定吸附；若采用 BOM 的 Multi-Browse Carousel，必须保证焦点卡宽度一致、TalkBack 能逐项访问、低端机不掉帧。首期不循环、不自动播放。
- 主动画来自手指滚动与吸附；不要让所有卡片同时循环缩放。可选地让距视口中心更远的卡片轻微 0.97 缩放，但只在性能与 Reduce Motion 验收通过后开启。
- 当 `d.related` 更新时使用稳定 `item.id` + `animateItem()` 做淡入和位置迁移；不重播整条列表。当前详情自身 id 若出现在推荐里，跳过该卡片的共享元素注册。
- 点击进入 `detail/{id}` 时保留当前详情在返回栈与轮播滚动位置；返回后停留在原卡片。

### 5.6 评论区卡片化（`CommentSection.kt`）

**列表结构**

- 不能在详情 `LazyColumn` 里再嵌一个无限高的 `Column` 承载全部评论。将评论区拆成 `LazyListScope` 槽位：`CommentHeader`、`CommentComposer`、`items(comments, key = comment.id)` 的 `CommentCard`。这样长评论串只测量可见项，也支持逐项动画。
- 标题沿用 `commentsTitle(comments.size)`，使用可被 TalkBack 识别为 heading 的语义；数量变化使用 live region/轻提示，避免打断正在输入的用户。
- 布局顺序建议：标题 → 评论输入卡 → 评论卡片列表。评论为空时，输入卡下方显示一张带评论气泡图标的空态卡，继续沿用 `comments.empty`；不隐藏输入入口。

**评论卡片**

- 单卡使用 `surfaceContainerLow`、24dp 圆角、14–16dp 内边距，卡片间距 8dp；不加投影与重边框。
- 顶部行是 36dp 圆形头像占位（作者名首字符，缺失时用人物图标）与作者/时间两行信息；头像颜色从作者的稳定哈希映射到现有语义容器，不新增后台数据。
- 作者与时间使用 `labelSmall`（作者可加重字重），时间降级为 `onSurfaceVariant`。`postedAt != null` 时才显示分隔符与时间；建议在实现期统一为本地可读时间/相对时间，避免直接显示时间戳数字。
- 正文使用 `bodyMedium`、独立段落间距，允许选择与复制（若采用 `SelectionContainer`，不要破坏整页滚动）；不把正文套进带边框的小气泡，保持长文舒适度。
- 新发布评论以 `animateItem` 做 8dp 上移 + `fastEffects` 淡入，并由 Snackbar 告知成功；已有评论不因刷新重排动画。

**输入卡**

- 输入区是 `surfaceContainerHigh`、24dp 圆角的独立卡片；文本域采用 16–20dp 圆角填充样式，`minLines = 3`、最多增长到 6 行，内部或底部显示 `draft.length / MAX_LENGTH` 计数。
- 保留现有 `LocalStrings` 的标签与最小/最大长度约束；达到上限时不再接收字符并给出清晰反馈，不通过截断动画“吞字”。
- 验证码入口改为带图标和展开状态的 `FilterChip` / 胶囊按钮；验证码输入与 `tokenNote` 用 `AnimatedVisibility` 的展开 + `fastEffects` 淡入，不突然把下方按钮顶飞。
- 提交按钮为全宽 52–56dp 胶囊主按钮。使用 `AnimatedContent` 在“发表”和“验证中：spinner + 文案”之间切换；提交中禁用输入以外的重复提交，但不收起键盘或清空草稿。
- 成功时沿用草稿清空、Snackbar 与 `onPosted()` 刷新；失败保留正文、验证码与焦点。输入卡加 `imePadding()` / `BringIntoViewRequester`，键盘弹出时按钮始终可达。
- 现有按 `galleryId` 保存草稿的 effect 必须保留；评论 `reload()` 不重置正在编辑的 draft，也不重播卡片入场。

---

## 6. 标签浏览与标签结果页

### 6.1 `TagBrowseScreen.kt`：浏览大标题与字母导航

**页面层级**

- 顶部用与首页共享的 `ExpressiveCollapsingHeader`，大标题为 `s.tagBrowse.title`；原来的“已加载 X / 共 Y”移到标题旁或折叠栏下方的单个状态胶囊，加载时与小型 `LoadingIndicator` 组合，不再单独占一行。
- 字母导航放在标题区域下方、内容网格上方并随内容吸顶；不要继续叠在系统底部导航栏之上形成两条底部栏。
- 字母轨视觉为 `surfaceContainerHigh` 胶囊托盘，内部 `# A…Z` 均为至少 48dp 触控目标；选中字母形变为 `secondaryContainer / onSecondaryContainer` 胶囊（与 01 的选中指示器体系一致，`primary` 留给首字符徽章），指示器移动使用 `defaultSpatial`，文字颜色 `fastEffects`。
- 轨道自动把当前字母滚到可见区域；首尾保留内边距。可选在轨道末端提供“字母网格”入口，用 4 列 48dp 胶囊网格快速跳转，解决 27 个字母横向滑动过长的操作成本；该入口需要新增本地化标签并走 `gen_strings.py`。
- 默认字母继续为 `A`；切换、重建和从标签结果返回时恢复所选字母与网格位置。

**标签瓦片**

- 将 `AssistChip` 网格替换成 `surfaceContainerLow`、24dp 圆角的双列信息瓦片；瓦片始终可读、等宽，不用不规则瀑布流破坏字母扫描。
- 瓦片内左侧/顶部放 32–36dp 的 `primaryContainer` 首字符徽章，中间为 `titleMedium` 标签名（最多 2 行），下方为 `labelMedium` 的 `worksCount`。名称特别长时允许瓦片内容增高，不使用固定高度裁字。
- 按压与 `GalleryCard` 使用同一 `fastSpatial` 缩放（0.97），水波裁在瓦片圆角内；整块可点，进入原 `tag/{type}/{id}` 路由。
- 页面主体保持中性层级，不按标签名字随机铺满彩色底；颜色重点留给选中字母、首字符徽章与加载反馈。

**字母切换与数据状态**

- 请求前先读取 `cached(type, letter)`。若缓存命中立即显示并保留；后台刷新/首载未命中时显示 6 张瓦片骨架。
- 每次字母选择生成 request token，回调只在 token 仍为当前字母时写状态；`CancellationException` 必须继续抛出，不能被 `runCatching` 误当网络错误显示。
- 内容切换按字母索引方向轻微横移 12dp + 交叉淡入（`defaultSpatial` + `fastEffects`），同时把新列表滚到顶部；不要让旧字母结果在加载中残留到新字母标题下。
- 错误保留当前字母与已选胶囊，显示内联重试卡；空字母显示空态并允许直接切到其他字母。

### 6.2 `TagScreen.kt`：结果页

- 使用同一折叠标题栏展示 tag 名：初始最多 2 行，超过 2 行时改用常规字重，收起后固定 1 行省略；完整 tag 名保留给 TalkBack 与 Tooltip/长按语义。
- 标题下方展示现有返回按钮所在层级之外，不增加未经请求的“关注标签”等状态。返回沿用 `popBackStack()`。
- `FilterChip` 两个排序选项升级为与首页相同的 `SegmentedCapsuleSwitch`：最新 / 热门，视觉等宽、指示器 `defaultSpatial`、文字 `labelLarge`；语义为单选。
- 排序改变后列表滚到顶部。若已有同排序缓存，直接恢复该快照和位置；否则保留当前卡片并显示轻量刷新覆盖，或显示骨架，不能闪出空结果。请求必须绑定排序 token，旧响应不得覆盖新排序。
- 网格、GalleryCard、首屏骨架、分页加载/失败、到底提示全部复用 §2；自动续页阈值仍为末尾前 4 项。
- 从详情返回恢复当前排序、items 与滚动位置；共享元素 `cover-${id}` 直接由本页卡片发出。

---

## 7. 页面级动效与状态速查

所有参数继承 01；此处只列本模块的落地映射：

| 场景 | Spring / 属性 | 备注 |
| --- | --- | --- |
| GalleryCard 按压 | `fastSpatial`，`scale 1 → 0.97 → 1` | `graphicsLayer`，不改布局 |
| 卡片/标签瓦片入场 | `fastSpatial` 位移/缩放 + `fastEffects` alpha | 每项 20ms、最多 6 项 |
| Feed / 排序指示器 | `defaultSpatial` 位移；`fastEffects` 文字与底色 | 唯一选中指示器，不硬切 |
| 大标题 → 紧凑顶栏 | 滚动直接驱动；背景/按钮容器 `fastEffects` | 不允许内容追不上手指 |
| SearchBar 展开 / 收起 | `slowSpatial` 容器；内容 `fastEffects` | key `search-bar`；转场后聚焦 |
| 搜索/空/错态切换 | `fastEffects` 淡切；图标可 `defaultSpatial` 0.9→1 | 禁止整屏旋转大 spinner |
| 图片加载完成 | `defaultEffects` alpha | 保留确定占位尺寸 |
| 详情 Hero 封面 | `sharedBounds` + `defaultSpatial`；其余内容延迟 80ms `fastEffects` | 只覆盖首次进入 |
| 返回列表 | 同 key 反向共享转场 | 滚动位置与卡片不重建 |
| 背景/评论卡首次出现 | `fastEffects` alpha | 不循环、不自动播放 |
| CTA 按压 | `fastSpatial` 0.97；下载忙碌用 `LoadingIndicator` | 不锁死另一个动作 |
| 标签组/相关推荐内容变化 | `defaultEffects`/`fastEffects`；`animateItem()` | 稳定业务 id |
| 验证码展开 | `AnimatedVisibility` expand/shrink + `fastEffects` | 不突然顶飞提交按钮 |
| 骨架 shimmer | 01 §5.6：1200ms linear | 离屏、不可见或 Reduce Motion 时暂停 |

**输入期间禁止**：搜索输入、评论输入时不得因骨架 shimmer、标题折叠或结果加载重排输入框位置；焦点、IME 和光标必须稳定。

---

## 8. 无障碍、国际化与性能门禁

### 8.1 无障碍

- 所有可点元素触控热区 ≥ `48 × 48dp`，包括视觉 36dp 的 Tag 胶囊、40dp 字母钮与收藏角标所在卡片。
- 首页 Feed、标签排序、字母选择提供 `selectableGroup` / 正确 Role 与 selected 语义；搜索结果标题使用 heading 语义；评论数量变化可读。
- 收藏、选中、排序、验证码展开和加载不能只靠颜色/形状表达；同时提供图标、文案或状态描述。
- 图片提供标题作为 `contentDescription`；装饰性氛围背景置空；纯图标按钮保留现有本地化描述。
- 大字体 `fontScale = 2.0` 时：卡片与标签允许增高；双列可退为单列；CTA 可竖向堆叠；评论输入和提交按钮不被键盘遮挡；标题不出现截断后无法获知全文的情况。
- RTL 下所有横向轨道、轮播、CTA 顺序、方向性位移与搜索栏图标镜像；封面/tag 文本不镜像。

### 8.2 国际化与文案

- 复用 `LocalStrings.current` 现有 key：`home.discover`、`home.searchHint`、`common.cancel`、`detail.related`、`commentsTitle`、`loadedOf` 等，不在 Composable 中硬编码中文或英文。
- “页数 / 收藏 / 评论”指标标签、字母网格标题、若增加的 Tooltip/状态文案，必须先改 `manga-app/tools/i18n/gen_strings.py` 并重新生成 `Strings.kt`，不能手改生成文件。
- 不承诺搜索结果总数、搜索历史、热门搜索或下载百分比，因为当前数据层没有相应契约；方案中保留的是现有真实信息。

### 8.3 性能

- 模糊背景使用低分辨率图一次生成并按 id 缓存；不得在滚动中重复从网络下载或对原图反复模糊。内存不足时优先淘汰背景图缓存，保留封面。
- 共享元素只为可见卡片注册；LazyGrid 离屏项不持有全局动画或无限 `Transition`。
- 交错入场只作用于首批最多 6 项；滚动、翻页、收藏、草稿每次输入都不重播。
- 评论与详情原子项扁平进同一个 `LazyColumn`；相关推荐与 Tag 行使用独立横向 `LazyRow`，避免测量嵌套纵向无限列表。
- 所有按压动画放 `graphicsLayer` / 绘制阶段；不要在每帧动画中修改 `padding`、字体或列表项高度。
- 达到目录分页/首屏目标：滚动阶段不新增大范围模糊、重组或图片解码抖动；真机验收以 60fps 档位为基线，低端机退化时优先关闭相邻卡缩放与背景模糊。

---

## 9. 实施切片与验收

### 9.1 建议落地顺序

1. **切片 A · 共享外壳**：实现 `ExpressiveCollapsingHeader`、`GalleryGrid`/状态宿主、`SegmentedCapsuleSwitch`、升级 `GalleryCard`/`GalleryThumb`；建立预览缓存与 `SharedTransitionLayout` 接入点。此阶段先保持各 Screen 原业务 state 不变。
2. **切片 B · 首页与搜索**：接入大标题、Feed 胶囊、SearchBar 展开与卡片入场；抽出 `SearchExperience`，先让 Home 与 `SearchScreen` 视觉一致，再收敛状态。保留清空/取消/返回语义。
3. **切片 C · 详情与评论**：加入 Hero 背景/封面、连接式 CTA、TagTone 分组、相关推荐轮播；把评论区拆成 Lazy 槽位并做卡片化、验证码展开与提交态。使用预览缓存验证共享元素不闪断。
4. **切片 D · 标签浏览与标签结果**：替换字母底栏和 `AssistChip` 瓦片，接入排序胶囊、过期响应保护和统一网格状态；最后验证详情返回恢复。

每一切片都属于“先评审再实施”；正式改源码前，本文件与 `01-design-system-and-motion.md` 的 token 命名及原型交互应保持一致。

### 9.2 验收清单

**浏览与首页**

- [ ] 大标题从完整到紧凑连续收起，背景不突跳；返回详情时保持原滚动与 Feed。
- [ ] Feed 胶囊指示器滑动、快速连点只显示最后一次选择，无“无内容”闪屏。
- [ ] 首屏骨架、翻页保留旧卡、加载更多失败可原位重试、到底态不跳动。
- [ ] GalleryCard 在浅/深色、动态取色、选中、收藏、多选和长标题下均不重叠、不裁切。
- [ ] 入场动画只播一次；滚动、收藏、返回、旋转和减少动画模式不重播/不卡顿。

**搜索**

- [ ] 搜索胶囊沿原入口展开/收起，焦点在转场后进入；返回列表不主动弹键盘。
- [ ] × 只清空并留在搜索态；取消/返回回到发现流；上述行为在加载中、错误、空结果下均一致。
- [ ] 快捷筛选不重复插入前缀，不破坏已输入查询和光标；六个既有前缀均可用。
- [ ] 新查询、快速连续提交、清空与重试不会展示过期结果或旧关键词错误。
- [ ] 断网重试、空结果、从详情返回后的 query/结果/滚动位置正确恢复。

**详情**

- [ ] 从首页、搜索、标签结果和相关推荐进入均出现连续 Hero；返回回到原卡片。
- [ ] 首次响应慢、冷启动直达、无封面、关闭动画与返回手势中断时，没有黑块、重复 key 或闪回；评论发帖重载不重播 Hero。
- [ ] 深/浅色与动态色下，模糊背景、状态栏图标、顶部按钮和正文渐变都清晰可读。
- [ ] 阅读/下载两段动作独立可点、可读屏；入队提示、失败路径、窄屏/大字体堆叠与 RTL 正确。
- [ ] 七类 Tag（含未知类型）颜色、图标、计数与对比度正确；标签导航路由不变，横向滚动位置能保留。
- [ ] 相关推荐吸附自然、边缘有下一卡提示、不自动轮播；点开再返回仍停在原位置。
- [ ] 评论提交/验证码/错误提示不丢草稿，键盘不遮按钮；长评论列表流畅，新评论入场只播一次。

**标签浏览与结果**

- [ ] 字母轨所有目标 ≥ 48dp，选中指示器连续滑动，当前字母自动滚入视野。
- [ ] 快速切换字母、缓存命中/未命中、失败重试只呈现当前字母内容；方向动画与 RTL 正确。
- [ ] TagScreen 排序与首页 Feed 使用一致控件；切换排序不闪空态，返回详情保留排序/滚动。
- [ ] 最终依次复验：浅/深色、动态取色开/关、英语/简中、RTL、`fontScale 1.3 / 2.0`、TalkBack、Reduce Motion、离线与慢网、低端真机滚动。

### 9.3 明确不做

- 不修改任何 Repository / API 契约来凑“总数”“最近搜索”“热词”或无限轮播。
- 不增加自动播放、持续视差、循环漂浮、玻璃拟态或被裁切进圆角外的直角封面。
- 不用动画掩盖业务状态：加载、失败、离线、空结果和已到底必须有静态可读的最终呈现。
