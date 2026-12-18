# Nhviwer

<img src="docs/icon.png" width="104" align="right" alt="Nhviwer 图标">

基于 **Kotlin + Jetpack Compose + Material Design 3** 构建的原生 Android 漫画阅读器，交互参考 [EhViewer_CN_SXJ](https://github.com/xiaojieonly/Ehviewer_CN_SXJ)，数据接口对接 [nhentai.net](https://nhentai.net/) v2 API。

> **免责与合规声明**
> 1. 仅用于 Android / Compose / M3 工程实践与技术研究，不托管、不分发任何漫画内容。
> 2. 所有在线数据与图片均来自公开第三方 API，请遵守当地法规与目标站点条款。
> 3. 启动含 18+ 门控确认；不绕过任何验证码（如 Turnstile）；内置请求限流（12 次/分钟）。

---

## 功能概览

- **浏览与检索**
  - 首页「最新 / 最多收藏」双榜，支持无限滚动自动翻页、随机本子与阅读历史入口。
  - 搜索支持 `tag:`、`artist:`、`language:` 等查询语法；清空按钮 `×` 仅清空输入与结果并留在搜索页，返回/取消才退出。
  - 分类页按 `#` + `A–Z` 索引浏览标签，详情页可按分组标签直接跳转检索，支持评论浏览、发表（含 PoW）与删除。
- **阅读器**
  - **四种布局**：横向翻页 / 双页跨页 / 竖向翻页 / 连续滚动，顶栏一键循环切换。
  - **交互与手势**：单击左/右 `1/3` 翻页（支持日漫 RTL 左右互换）、单击中间切换工具栏、双击放大 `2.5×` 并拖动平移、**从屏幕底边上滑**唤出九宫格页数跳转面板；支持音量键翻页（可关闭）。
  - **加载与进度**：原图直出、多图床自动回退、单页手动刷新、预加载页数可调（`1–8`）；支持「接着上次读 / 从头开始读」两种起始模式，离线下载优先读本地文件。
- **收藏与账号同步**
  - 本地 Room 分文件夹管理，支持列表 / 网格视图切换、长按多选批量下载或取消收藏，以及按日期 / 首字母 / 作者 / 分类筛选。
  - 支持 **API Key** 登录与收藏双向同步：云端拉取保留本地文件夹与加入时间，本地新增推送云端；同步时自动保留已有收藏量并对缺失条目按详情补全计数与标签。
- **下载与离线管理**
  - 基于前台服务（`DATA_SYNC`）与通知栏进度展示，支持 `1–6` 并发、断点续传、暂停/继续与删除前文件占用确认。
  - 支持应用私有目录与自定义 SAF 目录；自动扫描识别本地已有漫画目录并支持手动补全元数据。
- **外观、网络与隐私**
  - 默认 **English**，可在设置中即时切换 **简体中文**（无需重启）；支持深色模式与 Material You 动态取色。
  - 默认**直连** `https://nhentai.net`，也可切换至「开发者测试用」本地反代（`tools/nhentai-proxy.mjs`，默认 `http://127.0.0.1:8787`）并一键检测连通性。
  - 所有收藏、历史、下载与 API Key 凭证均仅存储于本机私有存储，无统计、无广告、无第三方 SDK。

---

## 技术栈与项目结构

| 模块 | 选型 |
| --- | --- |
| 语言与构建 | Kotlin 2.4.21 · AGP 9.4.1 · Gradle 9.6 · JDK 17（`minSdk 26` / `targetSdk 37`） |
| UI 与导航 | Jetpack Compose · Material 3（BOM `2026.09.00`）· Navigation Compose `2.10.2` |
| 状态与存储 | StateFlow · 手写 DI（`AppContainer`）· Room `2.8.5` · DataStore `1.1.7` |
| 网络与图片 | OkHttp `5.2.1` · Kotlinx Serialization `1.12.0` · Coil `3.6.3` |

```text
android/app/src/main/java/com/mangaviewer/app/
├── MainActivity.kt / MangaApp.kt    # 入口（通知权限申请）与 Application
├── data/
│   ├── AppContainer.kt              # 手写依赖容器
│   ├── db/                          # Room 实体、DAO 与 v1→v4 迁移
│   ├── local/SettingsRepository.kt  # DataStore 设置项
│   ├── model/                       # UI 模型与 DTO 映射
│   ├── remote/                      # NhentaiApi、AuthStore、ImageProxyInterceptor、PoW
│   └── repo/                        # 画廊 / 收藏 / 下载 / 历史 / 评论 / 标签 / 账号仓库
├── download/DownloadService.kt      # 下载前台服务与常驻通知控制
├── i18n/                            # 双语字符串表（tools/i18n/gen_strings.py 生成）
└── ui/                              # MangaRoot、各页面 Screen、通用组件与 M3 主题
```

---

## 下载与构建

- **最新版本**：前往 [GitHub Releases](https://github.com/MrChengl11/NhViwer/releases) 下载 `Nhviwer-1.1.3.apk`（`v1.1.3`，`versionCode 13`，`2,727,679` 字节，sha256 `aff4e028ed7dd7122e61c2fd0d53c36b33257660718a2dcd144c205b74aeb8f1`；release 包经 R8 压缩优化）。
- **升级提示**：v1.1.3 起使用固定发布签名；从 v1.1.0 及更早版本升级时因签名不同需先卸载旧版一次，之后可直接覆盖更新。
- **本地反代调试**（模拟器 / 需代理环境在设置切换「开发者测试用」时使用）：
  ```bash
  node tools/nhentai-proxy.mjs
  adb reverse tcp:8787 tcp:8787
  ```
- **源码构建与单测**：
  ```bash
  cd android
  ./gradlew :app:testDebugUnitTest :app:assembleDebug
  ```
