# MonoRig（素装）— Android 极简装机比价与兼容性助手项目设计文档

> **文档状态**：定稿（v1.0 — 后续全部开发与验收的唯一指导基准）  
> **应用名称**：MonoRig（素装）  
> **目标平台**：Android（原生 Kotlin + Jetpack Compose）  
> **视觉风格**：黑白极简（Monochrome Swiss Minimalist，纯白默认 + OLED 纯黑深色切换）  
> **本地路径**：`F:\app`  
> **远程同步**：`https://github.com/earth34online/mono-rig`（Private 私有仓库，存放项目源码与文档）

---

## 1. 项目愿景与核心铁律

### 1.1 产品定位
**MonoRig（素装）** 是一款面向 PC DIY 玩家的黑白极简风 Android 装机助手。用户在搜索任意电脑主机配件（含常见“板U套装”）时，App 直接抓取京东（JD.com）当前**真实最低价**并在**极速模式**下自动填入合格最低价商品、**左侧展示高清商品主图**，严格筛选**京东自营、品牌官方旗舰店/授权专卖店与高口碑老店**（同时自动拦截定金、周边、翻新等干扰项），实时统计整机总价、预算进度与历史价格涨跌，并基于离线硬件规格库提供**多维兼容性冲突提醒与整机功耗评估**。

### 1.2 研发不可妥协的四条铁律
1. **100% 真实数据原则**：禁止任何写死、估算或模拟的京东商品价格。所有价格、店铺资质、评价数据、商品主图必须来自真实京东页面的实时抓取，并显式记录抓取时间戳。
2. **反假货与防错抓优先原则**：宁可少展示，绝不推荐三无小店、二手翻新或非本体低价引流件（如搜显卡抓到 19 元显卡支架）。默认仅在“合格商家”集合中取底价，同时完整保留被拦截原因日志供用户透明复查。
3. **合规风控交互原则**：绝不破解或自动绕过京东登录、滑块或验证码。当页面加载触发登录态失效或安全验证时，立即弹出可见内置 WebView 交由用户本人完成确认，确认后无缝恢复解析。
4. **本地与 GitHub 私有双存档原则**：全部项目源码、规格库与文档存放在本地 `F:\app`，并按里程碑推送至 `https://github.com/earth34online/mono-rig`（`private`）。App 端装机配置单数据纯本地 Room 离线持久化（支持手动 JSON 备份导出）。

---

## 2. 完整功能规格（含润色定稿项）

### 2.1 装机品类体系与「板U套装」支持
- **8 大核心品类（默认槽位）**：
  1. `CPU`（处理器）
  2. `MOTHERBOARD`（主板）
  3. `RAM`（内存，支持数量 ×N）
  4. `GPU`（显卡）
  5. `SSD`（固态硬盘，支持多块）
  6. `PSU`（电源）
  7. `CASE`（机箱）
  8. `COOLER`（散热器）
- **板U套装模式（`CPU_MB_BUNDLE`）**：
  - 装机单主页提供一键切换开关：「单买 CPU + 主板」⇄「板U套装」。
  - 切换为「板U套装」时，CPU 与主板合并为单个套装槽位（左侧显示套装商品主图，单条计入总价，契合京东板U捆绑优惠场景）。
  - 规格解析器自动从套装标题同时提取 **CPU 型号（含 TDP/插槽）** 与 **主板芯片组/版型/内存代际（DDR4/DDR5）**，确保套装仍完整参与内存、机箱、散热器与电源的兼容性及功耗校验。
- **可选扩展品类（按需添加）**：机械硬盘（HDD）、机箱风扇（FAN）、显示器（MONITOR）、外设（PERIPHERAL）。
- **自备 / 手动锁定配件**：允许手动录入型号、价格（可填 `¥0` 表示已有旧件）与关键参数，勾选“自备锁定”后自动跳过京东全单刷新，但继续参与总价统计、预算进度、兼容性与功耗计算。

### 2.2 京东真实底价抓取与「极速模式」选品流
- **抓取引擎原理（内置 WebView 页面解析）**：
  - 通过 Android 原生 `WebView` 加载真实京东移动端搜索结果页与商品详情页，等待核心商品列表渲染完成后，注入独立脚本 `assets/jd_parser.js` 提取结构化 JSON 并通过 `@JavascriptInterface` 回传 Kotlin 层。
  - 通过本机 `CookieManager` 持久化用户自己的京东登录态（仅存设备本地，不上传任何第三方）。
  - 提取字段：`skuId`、`title`、`priceCents`（精确到分）、`imageUrl`、`shopName`、`shopTags`、`goodRatePercent`、`commentCount`、`productUrl`、`fetchedAt`。
- **防风控与人工接管**：
  - 全单刷新采用**串行限速队列**（每件间隔 1.5s–2.5s 随机抖动）。
  - 若检测到跳转京东登录页、滑块或风控提示节点，自动暂停并弹出可见 WebView 面板引导用户手动完成验证，点击「继续抓取」无缝恢复。
- **极速模式选品交互（默认核心体验）**：
  1. 用户点击某槽位（或输入配件关键词，如 `RTX 4070 Super` / `i5 14600KF 板U套装`），可一键切换搜索策略：**「合格最低价优先」** 或 **「京东自营优先」**。
  2. 抓取并完成“异常周边 + 合格商家”双重过滤后，**自动将排名第 1 的最优合格商品直接填入配置单**，同步展示左侧商品图与实时价格，并返回配置单主页提示“已选入最低合格价 ¥X,XXX（已同步保存 N 个候选店）”。
  3. 本次抓取的 **Top 5~10 合格候选列表** 以及 **被拦截结果透明日志** 一并缓存到当前配件条目中；用户随时点开该配件卡片的底部弹窗，即可零延迟切换其他合格店铺（如“多花 40 元换京东自营”）或查看过滤详情，无需重复抓取。

### 2.3 “合格商家”四级认证与异常低价拦截引擎
建立**双重过滤管线**，严防假货、翻新件与引流周边：

#### 第一重：异常低价与非本体周边过滤
- **按品类定制负向关键词黑名单**：
  - 通用排除：`定金`、`订金`、`补差价`、`专拍`、`运费`、`空盒`、`包装盒`、`维修`、`代装`、`租用`、`二手`、`95新`、`99新`、`官翻`、`盲盒`
  - `GPU` 排除：`支架`、`延长线`、`转接线`、`显卡坞`、`散热贴`、`硅脂`、`替换风扇`、`背板`、`保护膜`
  - `CPU` 排除：`开盖器`、`防压扣具`、`扣具`、`模型`、`钥匙扣`、`散热膏`
  - `MOTHERBOARD` 排除：`挡板`、`主板电池`、`铜柱`、`螺丝`、`诊断卡`
  - `RAM` / `SSD` 排除：`散热马甲`（单卖）、`硬盘盒`、`转接卡`、`导热垫`
  - *注：CPU `散片` 默认拦截，可在设置中手动开启“允许高口碑老店 CPU 散片”。*
- **统计离群低价过滤**：
  - 对通过关键词过滤的有效候选计算价格中位数 $M$。
  - 当候选数 $\ge 4$ 且某商品价格 $< 0.35 \times M$ 时，判定为疑似定金或周边误标，自动归入已拦截列表并标注原因 `价格显著低于同类均价`。

#### 第二重：合格商家分级模型
| 商家等级 | 标识代码 | 判定标准 | 排序权重 |
| :--- | :--- | :--- | :--- |
| **T1 京东自营** | `JD_SELF` | 具备京东官方“自营”标签或店铺名含“京东自营 / 自营官方旗舰店” | 「自营优先」模式下置顶，否则与 T2/T3 按低价同排 |
| **T2 品牌旗舰 / 专卖** | `BRAND_OFFICIAL` | 店铺名含“官方旗舰店 / 旗舰店 / 授权专卖店 / 专卖店”且无负面黑名单 | 合格（好评率可见时需 $\ge 97\%$） |
| **T3 高口碑老店** | `TRUSTED_VETERAN` | 普通 POP 第三方店需同时满足：好评率 $\ge 98\%$（可调）且评价数 $\ge 200$（可调） | 合格（筛选栏可单独开关） |
| **T0 不合格 / 拦截** | `REJECTED` | 评价过少且非自营官方、好评率不达标、或命中翻新/周边/离群低价规则 | 自动拦截（在底部弹窗可展开查看拦截原因） |

### 2.4 装机总价、预算进度条与多配置单管理
- **实时总价与预算上限进度条**：
  - 每套配置单支持设置可选目标预算（如 `¥6,000`）。
  - 主页底部吸底汇总栏顶部嵌入一条 `2dp` 极简黑白细进度条：
    - 未超预算：实黑填充进度 + 右侧提示 `剩余 ¥640`
    - 超出预算：满格高对比警示描边/反白提示 + `超预算 ¥210`
- **多套配置单与 Diff 对比**：支持新建、复制、重命名、删除配置单；勾选任意两套配置单进入并排 Diff 对比页，高亮展示配件差异、功耗差异与总价差额。
- **一键导出**：
  - **极简黑白长图（PNG）**：高清排版海报，包含左侧商品缩略图、型号、店铺等级胶囊、单价、整机总价、预算达成情况、功耗与兼容性结论，支持直接保存系统相册或调起分享。
  - **纯文本 / Markdown 清单**：一键复制至剪贴板。

### 2.5 历史价格追踪、全单刷新与京东直达
- **本地价格历史**：每次搜索选中或刷新价格均写入 Room `price_history` 表（同 SKU 同日同价去重）。
- **涨跌直观显示**：紧凑卡片右侧单价下方展示较上次刷新的变动（如 `↓ ¥80`、`↑ ¥30`）；点开配件底部弹窗展示极简黑白价格走势折线图（Sparkline）。
- **一键全单刷新**：串行限速拉取当前配置单全部非锁定京东配件的最新价，完成后顶部极简 Toast 汇报总价涨跌差额。
- **一键直达京东**：底部弹窗提供「去京东查看 ↗」，优先通过 `openapp.jdmobile://` 唤起京东 App 直达对应 SKU，未安装时自动打开系统浏览器。

### 2.6 离线硬件规格库、兼容性引擎与功耗估算
- **双引擎离线解析**：
  1. **离线硬件规格知识库**（`assets/hardware_specs.json`）：预置主流 Intel（12/13/14代、Core Ultra）、AMD（AM4/AM5 Ryzen 5000/7000/8000/9000）、主流芯片组（H610/B660/B760/Z790/B860/A620/B650/X670/B850/X870）、主流显卡（RTX 30/40/50 系、RX 6000/7000/9000 系）核心参数（插槽、内存代际、满载功耗、推荐电源、典型尺寸）。
  2. **商品标题正则解析器**：提取 `DDR4`/`DDR5`、`ATX`/`MATX`/`ITX`、`360水冷`/`240水冷`、`750W`/`850W`、`ATX3.0`/`ATX3.1`、`PCIe 4.0`/`5.0`、以及“板U套装”中的双件型号。
- **分级提醒规则**：
  - **严重冲突（ERROR）**：CPU/主板插槽不匹配、DDR4/DDR5 内存代际不匹配、主板版型大于机箱支持上限、显卡长度/风冷高度/水冷冷排超出机箱限值、电源额定功率低于整机估算满载功耗。
  - **建议注意（WARNING）**：电源余量不足 20%、高端 40/50 系显卡未搭配 ATX 3.0/3.1 电源、高端 CPU 搭配入门供电主板（如 i7/i9 配 H610）、商品标题缺少关键物理尺寸（明确提醒用户去京东详情核对，绝不乱猜）。
- **整机功耗估算**：
  $$P_{\text{est}} = P_{\text{CPU}} + P_{\text{GPU}} + P_{\text{base}}\quad(P_{\text{base}} = 70\text{W} + 10\text{W} \times N_{\text{storage}})$$
  推荐电源瓦数：$P_{\text{rec}} = \lceil (P_{\text{est}} \times 1.25) / 50 \rceil \times 50\text{W}$。

---

## 3. 黑白极简 UI / UX 设计规范（紧凑高效版）

### 3.1 视觉系统（Monochrome Swiss Minimalist）
- **无彩色装饰与极简文案**：大留白、清晰 1dp 极细分割线、严谨网格对齐、字重层级；严格杜绝废话与多余引导文案，所有标签与提示控制在最精炼词组；数字金额强制开启等宽数字（`fontFeatureSettings = "tnum"`）。
- **主题双模式**：默认**纯白底黑字（Light）**，顶部一键切换**纯黑 OLED 深色（Dark）**，设置内支持「跟随系统」及「100% 严格无彩色模式」。

| 语义 Token | 浅色默认（Light） | 深色 OLED（Dark） | 说明 |
| :--- | :--- | :--- | :--- |
| `Background` | `#FFFFFF` | `#000000` | 页面主背景 |
| `Surface` | `#FAFAFA` | `#0D0D0D` | 卡片、弹窗、吸底汇总栏 |
| `Border` | `#E4E4E7` | `#242424` | 1dp 极细描边与分割线 |
| `TextPrimary` | `#09090B` | `#FAFAFA` | 标题、价格、主操作按钮 |
| `TextSecondary` | `#71717A` | `#A1A1AA` | 店铺名、评价数、辅助文案 |
| `InverseBg` | `#09090B` | `#FAFAFA` | 反白胶囊背景（如 `[京东自营]`） |
| `InverseText` | `#FFFFFF` | `#09090B` | 反白胶囊文字 |
| `AccentError` | `#B91C1C` | `#F87171` | 严重兼容冲突（无彩色模式下自动降级为粗黑反白框） |
| `AccentWarning` | `#B45309` | `#FBBF24` | 兼容性注意/功耗余量提醒（极克制使用） |

### 3.2 紧凑高效配件行卡片（一屏展示 5~6 项，含快捷数量步进）
```text
+-------------------------------------------------------------------+
| +--------+  [CPU] 京东自营                              ¥1,699    |
| | 64x64  |  Intel 酷睿 i5-14600KF 盒装处理器             ↓ ¥50    |
| | 原彩图  |  Intel京东自营旗舰店 · 99%好评        [ -  1  + ]     |
| +--------+                                                        |
+-------------------------------------------------------------------+
```
- **左侧商品图**：严格固定 `64dp × 64dp`，圆角 `8dp`，`1dp` 极细边框，保留商品真实原彩以便肉眼快速辨认硬件型号；未选状态显示极简线框图标 + 品类名（点击直达极速搜底价）。
- **右下角直调数量步进器（`- N +`）**：直接在卡片上提供紧凑的 `- 数量 +` 步进控件，一键增减数量并实时联动整机总价、预算进度条与兼容性校验（数量为 1 时 `-` 弱化禁用，避免误删）。
- **点击卡片交互（BottomSheet 详情面板）**：
  - 卡片本身保持极致清爽；点击任意已选卡片平滑弹出底部操作面板，集中呈现：
    1. 高清大图、完整标题、店铺资质与更新时间
    2. **切换候选店铺**（直接展示上次抓取缓存的 Top 5~10 合格店，一键换店零等待 + 可查看被拦截店铺原因）
    3. **历史价格迷你折线图**（Sparkline）
    4. 快捷操作行：`去京东 ↗`、`刷新`、`自备锁定`、`移除`

### 3.3 导航架构与页面结构
- **底部导航栏（屏幕最下方）**：极简 3 Tab（`配置` / `对比` / `设置`），顶部 1dp 细线分割，选中态使用高对比实黑图标与短文案。
- **顶部搜索栏（屏幕上方）**：配置页顶部固定简洁搜索条，随时输入型号极速抓底价；点击任意空槽位同样自动带入对应品类搜索。
- **页面布局**：
  1. **配置页**：TopBar（配置单切换 / 刷新 / 导出 / 黑白切换）→ 顶部搜索条 → 紧凑「兼容与功耗」状态条 +「单买 / 板U套装」胶囊 → 配件列表（左图右价 + 右下角 `- N +`）→ 吸底总价与 `2dp` 预算进度条 → 底部导航栏。
  2. **极速搜索页**：顶部搜索框 + 策略胶囊（`最低价` / `自营优先`）+ 商家过滤开关 + 抓取进度/验证接管面板 + 底部「手动录入」入口。
  3. **对比页**：多套配置单列表、预算设置、勾选两套方案并排 Diff 对比。
  4. **设置页**：主题/无彩色开关、商家筛选阈值、京东登录态管理、JSON 备份与恢复。

---

## 4. 系统架构与工程实现方案

### 4.1 分层架构图
```mermaid
flowchart TD
    UI["Jetpack Compose UI Layer\n(黑白极简 Design System / 紧凑卡片 / BottomSheet / 极速搜索 / 长图导出)"]
    VM["ViewModel & StateFlow Layer\n(BuildViewModel / SearchViewModel / CompareViewModel / SettingsViewModel)"]
    DOMAIN["Domain Layer (纯 Kotlin 离线引擎)\n• QualifiedShopFilter (四级商家 + 周边/离群低价过滤)\n• HardwareTitleParser (单品 + 板U套装双件标题解析)\n• CompatibilityEngine (多维兼容性规则校验)\n• PowerEstimator (整机峰值功耗与电源建议)"]
    DATA["Repository Layer\n• BuildRepository (配置单 / 候选缓存 / 历史价格)\n• HardwareSpecRepository (离线硬件知识库)\n• JdPriceRepository (极速抓取与限速刷新队列)"]
    WEB["JD WebView Scraper Engine\n(WebView + assets/jd_parser.js + CookieManager + 人工验证弹窗)"]
    DB["Local Persistence\n• Room SQLite (Build / BuildPart / CachedCandidate / PriceHistory)\n• DataStore Preferences (主题 / 筛选阈值 / 策略偏好)\n• assets/hardware_specs.json"]

    UI --> VM
    VM --> DOMAIN
    VM --> DATA
    DOMAIN --> DATA
    DATA --> WEB
    DATA --> DB
```

### 4.2 技术栈选型
- **核心栈**：Kotlin `2.1+`、AGP `8.7+`、Gradle Kotlin DSL + Version Catalog (`libs.versions.toml`)、`minSdk = 26`、`targetSdk = 35`。
- **UI**：Jetpack Compose BOM + Material 3（深度定制黑白极简主题）+ Navigation Compose。
- **异步与图片**：Coroutines + StateFlow、Coil 3（`coil-compose` + `coil-network-okhttp`）。
- **持久化与序列化**：Room (KSP) + DataStore Preferences + `kotlinx-serialization-json`。
- **依赖注入**：轻量透明的 `AppContainer` 手动依赖装配（零注解黑盒、编译速度快）。
- **测试**：JUnit 4 + Kotlin Coroutines Test（覆盖四级商家过滤、周边拦截、离群值拦截、单品与板U标题解析、兼容性规则、功耗估算）。

### 4.3 Room 数据库表结构
1. **`builds`**：`id`, `name`, `budgetCents: Long?`, `useCpuMbBundle: Boolean`, `note`, `createdAt`, `updatedAt`
2. **`build_parts`**：`id`, `buildId`, `category`（含 `CPU_MB_BUNDLE`）, `quantity`, `isCustomLocked`, `skuId`, `title`, `imageUrl`, `priceCents`, `previousPriceCents`, `shopName`, `shopTier`, `goodRatePercent`, `commentCount`, `productUrl`, `parsedSpecsJson`, `cachedCandidatesJson`（本次抓取的 Top 候选与过滤日志）, `updatedAt`
3. **`price_history`**：`id`, `skuId` (Indexed), `priceCents`, `shopName`, `recordedAt`

### 4.4 项目目录规划（`F:\app`）
```text
F:\app
├── README.md
├── .gitignore
├── docs/
│   └── PROJECT_SPEC.md
├── gradle/
│   └── libs.versions.toml
└── app/
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── assets/
        │   │   ├── hardware_specs.json
        │   │   └── jd_parser.js
        │   └── java/com/monorig/app/
        │       ├── MonoRigApp.kt
        │       ├── MainActivity.kt
        │       ├── di/
        │       ├── data/
        │       │   ├── local/
        │       │   ├── jd/
        │       │   └── repository/
        │       ├── domain/
        │       │   ├── model/
        │       │   ├── filter/
        │       │   ├── parser/
        │       │   └── compatibility/
        │       └── ui/
        │           ├── theme/
        │           ├── components/
        │           ├── build/
        │           ├── search/
        │           ├── compare/
        │           └── settings/
        └── test/
```

---

## 5. 开发环境与分阶段实施路线图

### 5.1 本机环境现状与准备
- ✅ 已就绪：`OpenJDK 21 LTS`、`Git 2.52`（`earth34online`）、`GitHub CLI 2.85`（已登录 `earth34online`）。
- 🔧 Phase 0 将自动配置：**Android SDK、Command-line Tools、Platform-Tools 与本机 Android 模拟器（AVD）**，满足「电脑模拟器预览 + 生成 APK 供实体手机安装」的双重验收目标。

### 5.2 分阶段开发计划
- **Phase 0：私有仓库同步 & Android SDK / 模拟器环境搭建**
  - 本地 `F:\app` 初始化 Git 并创建推送私有仓库 `https://github.com/earth34online/mono-rig` → 配置 Android SDK 与本机 AVD 模拟器 → 搭建可编译通过的 Gradle + Compose 工程骨架。
- **Phase 1：黑白极简 UI 框架与本地装机单核心**
  - 落地浅色/纯黑主题系统、Room 数据库、紧凑型 64dp 左图右价卡片、BottomSheet 详情面板、总价统计与 2dp 预算进度条、单买/板U套装切换、自备锁定与多套配置单管理。
- **Phase 2：京东内置 WebView 真实底价引擎与极速选品**
  - 实现 WebView + `jd_parser.js` 真实解析、登录态保持与风控人工接管、四级合格商家与周边/离群低价过滤、极速模式自动填入 + 候选列表缓存换店 + 透明过滤日志、合格最低价/自营优先一键切换，补齐完整单元测试。
- **Phase 3：离线硬件规格库与兼容性/功耗校验引擎**
  - 编写 `hardware_specs.json` 离线规格库、单品与板U套装双件标题解析器、多维兼容性冲突检测与功耗估算算法，集成主页顶部可折叠兼容性面板并补齐单测。
- **Phase 4：历史价格追踪、Diff 对比与导出**
  - 历史价格折线图（Sparkline）与涨跌微标、串行限速全单一键刷新、多方案 Diff 对比页、极简黑白长图（PNG）与 Markdown 清单导出、一键唤起京东 App、本地 JSON 备份与恢复。
- **Phase 5：模拟器预览验收、实体机 APK 打包与全量归档**
  - 执行全量单元测试与 APK 构建 → 在本机 Android 模拟器启动实测全链路与 UI 截屏核验 → 导出可直接安装至实体手机的 APK 产物 → 将全部源码与文档推送至 `https://github.com/earth34online/mono-rig`（`private`）。
