<div align="center">

# 拾刻 · Shike

**一本温润安静的私人手账 —— 拾起此刻的所行、所见与所思**

<sub>以「时间」与「自我」为轴，在 100% 本地优先的私密空间里，无感串联你的片段日记、灵感剪藏、行走足迹与人生成就。</sub>

<br />

![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-6B8370?style=flat-square)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-B88652?style=flat-square)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-6B8370?style=flat-square)
![Local-First](https://img.shields.io/badge/Storage-Room%20%2B%20SQLCipher-6E6578?style=flat-square)
![Version](https://img.shields.io/badge/Version-0.2.2-2C2925?style=flat-square)

<br />

[产品哲学](#产品哲学) · [核心能力](#核心能力) · [视觉色板](#视觉色板) · [架构与安全](#架构与安全) · [技术栈](#技术栈) · [工程结构](#工程结构) · [快速开始](#快速开始)

</div>

---

## 产品哲学

> 纸质手账之所以让人安心，是因为它只负责安静地接住此刻，从不催促你表现得更好。

拾刻遵循四条底线：

- **去仪表盘化**：轨迹、标签与成就只是手账的「页边注脚」与「邮戳」，不做充满压迫感的效率看板。
- **反焦虑、反社交**：无连续打卡断签惩罚，无字数指标，无红点催促，彻底零社交。
- **记录零摩擦**：碎片想法即开即写；在外部 App 刷到触动内容时，通过透明半屏纸卡快速收下，不打断原有浏览。
- **数据主权（Local-First）**：所有记录完全保存在本机，关闭系统云备份；普通日记随时导出为人类可读的 `Markdown + 图片` 归档，密匣独立加密隔离。

---

## 核心能力

### 1. 此刻（Today）—— 安静的日常时间流

- **碎片随记与多图排版**：支持记录文字片段、多张照片、自定义 `#标签` 与可选的 7 种心境（`平静` · `微喜` · `笃定` · `恍然` · `释然` · `倦怠` · `惆怅`）。
- **照片防膨胀存储**：后台读取 EXIF 方向与拍摄时间，按长边最大 `1600px`、`WebP (Quality = 80)` 压缩至私有目录 `files/media/yyyy/MM/`，同时保留原图 `MediaStore` URI 索引，兼顾清晰度与空间占用。
- **东方时间刻度**：内置 100% 离线的 **二十四节气**（天文近似算法，1900–2099）与 **农历**（2000–2050 查表），在页眉呈现节气诗句与倒数提示。
- **与旧我对话**：支持对任意过往记录写下追加式的「回响 / 追记」，并支持单次静默位置快照与带撤销（Undo）的软删除。
- **剪贴板轻提示**：回到应用时自动识别剪贴板中的分享链接，以可关闭的轻提示条询问是否收进此刻。

### 2. 万能剪藏（Share Sheet）—— 无打断半屏纸卡

通过独立的透明半屏 `ShareClipActivity` 承接系统分享（文本、单图与多图），保存后立即返回原 App：

| 解析层级 | 处理方式 |
| :--- | :--- |
| **本地正则清洗** | 提取 `http(s)` 链接，剥离平台分享口令噪音与追踪参数（`utm_*`、`xsec_token`、`vd_source`、`spm_id_from` 等） |
| **平台自动识别** | 识别抖音、小红书、知乎、B 站、微信公众号及普通网页 |
| **轻量标题补全** | 严格 2 秒超时读取 `og:title` / `<title>`；遇反爬、超时或离线静默降级，永不报错打断 |

### 3. 拾光（Reflect）—— 回望、足迹与自我认知

底部仅保留 **「此刻」** 与 **「拾光」** 两个主标签，拾光页内含四个克制的子视角：

- **回望**：全文搜索、标签筛选、个人档案与人生阶段管理，以及 **90 年岁月格子**（`1,080` 个月，`30 × 36` 点阵），直观呈现走过的光阴与下一个里程碑天数。
- **成就**：见下方人生成就印章册。
- **足迹**：支持当前地点打卡与基于前台服务 `WalkTrackService` 的 **漫步高精度轨迹** 录制，自动累计城市与行走里程。
- **剪藏**：集中管理外部收藏，支持待消化 / 已沉淀状态切换与手动补录链接。

### 4. 人生成就印章册 —— 71 枚印章 × 语境轻感应

内置 **7 大类共 71 枚** 成就印章，解锁或进阶时从顶部柔和滑出暖色印章横幅：

| 类别 | 数量 | 代表主题 |
| :--- | :---: | :--- |
| 进阶（`TIERED`） | 10 | 光阴成书、岁月有痕、字里乾坤、山河入怀、丈量大地、节气集邮、来到人间等 |
| 经历（`LIFE`） | 14 | 足下生根、四季同框、拂晓见日、离乡行客、千里来信、独自启程、山海之约等 |
| 成长（`GROWTH`） | 10 | 与旧我握手、隔年回音、情绪调色盘、暗夜微光、又长一岁、边界守护者等 |
| 成绩（`MILESTONE`） | 8 | 学海折桂、第一桶金、从零到一、突破肉身、习得一艺、掩卷长思等 |
| 历史（`HISTORY`） | 7 | 守岁跨年、闰日奇遇、岁月跨度、镜像重逢、时代坐标、天象目击者等 |
| 哲学（`PHILOSOPHY`） | 10 | 未经审视的人生、存在先于本质、忒修斯之船、沉默的重量、认识你自己等 |
| 隐藏（`HIDDEN`） | 12 | 守夜人、零点钟声、朝露拾荒者、长夜独白、秘密守护者、随时归来、数据主权等 |

> 除了自动感应与阶梯累计外，人生类印章还支持 **语境轻感应**（写下相关经历时轻声提醒，绝不强行误判）、**手动人生印证**、**自定义印章铸造** 以及 **记忆锚点挂载**。

### 5. 密匣（Vault）—— 物理隔离的本地加密保险箱

用于存放证件、账号、金融信息与私密备忘，与主日记库彻底分离：

- **独立加密库**：`vault.db` 使用 **SQLCipher 4.6.1** 全库加密，绝不与 `journal.db` 共享检索索引。
- **密钥派生与生物识别**：主密码通过 `PBKDF2WithHmacSHA256`（`120,000` 次迭代）派生 256-bit 数据密钥；开启生物识别后经 **Android Keystore（AES-256-GCM）** 封装，优先调用 `BIOMETRIC_STRONG` 快速解锁。
- **防窥与即锁**：进入密匣即启用 `FLAG_SECURE` 禁止截屏与多任务预览；切至后台（`onStop`）或关闭页面立即销毁会话并上锁；敏感字段默认脱敏，复制时在 Android 13+ 标记 `EXTRA_IS_SENSITIVE`。
- **离线加密备份（`.shikevault`）**：支持在密匣内一键导出/恢复 AES-256-GCM 独立加密的 `.shikevault` 文件，换机或重装时凭口令无损还原。

### 6. 归档备份与宣纸书签卡

- **可读归档包（`.zip`）**：一键导出包含 `manifest.json`、`data.json`（用于无损恢复）、按月生成的 `markdown/YYYY/YYYY-MM.md`（脱离 App 也能永久阅读）、开放空间格式 `footprints.geojson` 以及全部 WebP 照片；支持选择档案包无损恢复。
- **宣纸书签卡（PNG）**：将任意一条日记切片或成就印章渲染为 `1080px` 宽的宣纸双框书签卡，直接保存至手机相册 `Pictures/Shike`。

---

## 视觉色板

完全覆写 Material 3 默认配色，提供 **宣纸暖白**、**素笺羊皮纸** 与 **暖炭墨灰** 三套主题（并支持跟随系统）。日期与成就标题采用衬线体（Serif），正文采用 `16sp / 26sp` 舒展行高。

| 语义角色 | 宣纸暖白（`PAPER_LIGHT`） | 素笺羊皮纸（`PARCHMENT`） | 暖炭墨灰（`DARK_INK`） |
| :--- | :---: | :---: | :---: |
| 主画布 `canvas` | `#FBF9F5` | `#F6EFE2` | `#1A1816` |
| 卡片层 `surface` | `#F4EFE6` | `#ECE2CE` | `#24211E` |
| 细分割线 `hairline` | `#E7E0D3` | `#DCD0BA` | `#36312C` |
| 主文字 `textPrimary` | `#2C2925` | `#2B241C` | `#EBE5DB` |
| 鼠尾草绿 `accentSage` | `#6B8370` | `#5D7663` | `#849F8A` |
| 琥珀棕 `accentAmber` | `#B88652` | `#A8743E` | `#CCA06E` |
| 密匣灰紫 `accentVault` | `#6E6578` | `#665C71` | `#9A90A6` |

---

## 架构与安全

```mermaid
flowchart LR
    subgraph Entry["入口层"]
        Main["MainActivity<br/>（此刻 / 拾光 / 档案 / 密匣）"]
        Share["ShareClipActivity<br/>（透明半屏剪藏）"]
        Walk["WalkTrackService<br/>（前台定位轨迹）"]
    end

    subgraph Core["核心能力层"]
        Clip["ClipParser<br/>清洗 · 识别 · 标题补全"]
        Media["MediaStoreCompressor<br/>EXIF · WebP 压缩"]
        Ach["AchievementCatalog<br/>71 枚印章 · 节气历法"]
        Sec["VaultSecurityManager<br/>PBKDF2 · Keystore · AES-GCM"]
        Backup["BackupManager & BookmarkCardExporter"]
    end

    subgraph Storage["物理隔离本地存储"]
        JDB[("journal.db<br/>Room v3")]
        VDB[("vault.db<br/>SQLCipher v1")]
        Files["files/media/yyyy/MM/*.webp"]
    end

    Share --> Clip --> JDB
    Share --> Media --> Files
    Main --> Media
    Main --> Ach --> JDB
    Walk --> JDB
    Main --> Sec --> VDB
    Main --> Backup --> JDB
```

---

## 技术栈

| 领域 | 选型与版本 |
| :--- | :--- |
| 构建工具 | Gradle `9.6.1` · AGP `9.4.1` · KSP `2.2.10-2.0.2` · Java `17` |
| Android SDK | `compileSdk = 36` · `targetSdk = 35` · `minSdk = 26`（Android 8.0+） |
| 语言与 UI | Kotlin `2.2.10` · Jetpack Compose BOM `2025.09.00` · Material 3 · Navigation Compose `2.9.0` |
| 状态与异步 | Lifecycle `2.9.0` · Kotlinx Coroutines `1.10.2` |
| 数据持久化 | Room `2.7.2`（`room.generateKotlin = true`）· SQLite KTX `2.5.1` |
| 加密与认证 | SQLCipher for Android `4.6.1` · AndroidX Biometric `1.1.0` · Android Keystore |
| 媒体与地图 | Coil Compose `2.7.0` · ExifInterface `1.4.1` · Gson `2.11.0` · osmdroid `6.1.20` |
| 单元测试 | JUnit `4.13.2` · Kotlinx Coroutines Test `1.10.2` |

---

## 工程结构

```text
Shike/
├── .github/workflows/release.yml               # Tag 触发自动单测、签名打包并发布 GitHub Release
├── docs/
│   └── PRD.md                                  # 产品设计文档与视觉/模型蓝图
└── app/src/
    ├── main/java/com/shike/app/
    │   ├── MainActivity.kt                     # 轻量单 Activity 壳层、底部双导航与成就横幅
    │   ├── MainViewModel.kt                    # 应用级主题、后台成就评估流与归档编排
    │   ├── ShikeViewModelFactory.kt            # 轻量 ViewModel 工厂
    │   ├── ShikeApplication.kt                 # 轻量依赖容器（ShikeContainer）
    │   ├── core/
    │   │   ├── achievements/                   # 模型定义、71 枚印章静态目录与评估算法
    │   │   ├── backup/                         # .zip 归档（JSON + Markdown + GeoJSON + WebP）与恢复
    │   │   ├── calendar/                       # 离线二十四节气与农历计算
    │   │   ├── clip/                           # 链接提取、口令去噪、追踪参数剥离与平台识别
    │   │   ├── database/
    │   │   │   ├── journal/                    # 主库 journal.db 实体与 DAO
    │   │   │   └── vault/                      # 独立加密库 vault.db（SQLCipher）
    │   │   ├── designsystem/                   # 三套纸感主题、字体排版与基础组件
    │   │   ├── export/                         # 宣纸质感 PNG 书签卡渲染导出
    │   │   ├── location/                       # 位置解析与 WalkTrackService 前台轨迹服务
    │   │   ├── media/                          # EXIF 解析与 WebP 轻量化压缩
    │   │   ├── repository/                     # JournalRepository & VaultRepository
    │   │   └── security/                       # PBKDF2、Keystore 封装与纯 JVM AES-GCM 离线加解密
    │   └── feature/
    │       ├── today/                          # 「此刻」TodayViewModel 与拆分后的输入/卡片/月历组件
    │       ├── shareclip/                      # 系统分享透明半屏剪藏页
    │       ├── reflect/                        # 「拾光」ReflectViewModel 与回望/成就/足迹/剪藏子包
    │       ├── profile/                        # 个人档案与人生阶段管理
    │       └── vault/                          # 「密匣」VaultViewModel、锁屏门禁与 .shikevault 备份界面
    └── test/java/com/shike/app/core/
        ├── achievements/AchievementEngineTest.kt
        ├── backup/FootprintGeoJsonBuilderTest.kt
        ├── clip/ClipParserTest.kt
        └── security/VaultBackupCryptoTest.kt
```

---

## 快速开始

### 环境要求

- **JDK 17**
- **Android Studio**（支持 AGP `9.4.1` 与 Android SDK `36`）

### 常用命令

```bash
# 运行本地单元测试（成就引擎、剪藏解析、密匣加密与 GeoJSON）
./gradlew testDebugUnitTest

# 构建 Debug APK
./gradlew assembleDebug

# 构建 R8 混淆签名 Release APK（需先配置 keystore.properties 或签名环境变量）
./gradlew assembleRelease
```

Windows PowerShell 下请使用 `.\gradlew.bat`。

### 在模拟器或真机调试半屏剪藏

无需打开抖音或小红书，直接通过 `adb` 注入模拟分享 Intent：

```bash
adb shell am start -a android.intent.action.SEND -t text/plain \
  --es android.intent.extra.TEXT "为什么越努力越内耗？ https://www.xiaohongshu.com/explore/demo?xsec_token=abc123" \
  com.shike.app/.feature.shareclip.ShareClipActivity
```

---

## 隐私、权限与备份

应用已在 `AndroidManifest.xml` 中显式设置 `android:allowBackup="false"`，禁止系统自动将日记或密匣上传至云端。

| 权限 | 用途 |
| :--- | :--- |
| `INTERNET` / `ACCESS_NETWORK_STATE` | 剪藏网页标题补全、真实地图瓦片加载与缓存，以及多通道应用内检查与下载更新 |
| `REQUEST_INSTALL_PACKAGES` | 用户在应用内下载新版本 APK 并校验通过后，拉起系统安装器完成覆盖更新 |
| `USE_BIOMETRIC` | 密匣生物识别快速解锁 |
| `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION` | 可选的随记地点快照、打卡与漫步轨迹 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_LOCATION` | 手动开启漫步记录时的前台定位服务 |
| `POST_NOTIFICATIONS` | 漫步轨迹录制期间的常驻状态通知 |

导出的日记备份包结构如下：

```text
Shike_Journal_YYYY-MM-DD.zip
├── manifest.json            # 应用标识、schema 版本号、导出时间与条目统计
├── data.json                # 完整结构化快照（用于无损恢复）
├── footprints.geojson       # 开放 GeoJSON 地理归档（带坐标随记、停留足迹与漫步轨迹）
├── markdown/
│   └── YYYY/YYYY-MM.md      # 按月归档的纯文本日记（脱离 App 仍可阅读）
└── media/
    └── YYYY/MM/*.webp       # 本地轻压展示图
```

---

## 文档与演进

- 完整产品设计理念、交互线框与演进规划见 [docs/PRD.md](docs/PRD.md)。
- 后续计划持续打磨：极速语音输入与静默位置回填、负情绪「折页封存」、桌面速记与往日回响微件、100% 本地离线「跨时间共振」以及更细腻的温润月度切片。

<br />

<div align="center">

<sub>拾起此刻的光阴，慢慢写给未来的自己。</sub>

</div>
