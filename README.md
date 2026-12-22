<p align="center">
  <img src="docs/assets/banner.svg" alt="ModVoxel 横幅：原创实现、模组优先、跨平台体素引擎" width="100%">
</p>

<p align="center">
  <a href="https://github.com/hongweifei/ModVoxel"><img src="https://img.shields.io/badge/GitHub-hongweifei%2FModVoxel-181717?logo=github" alt="GitHub 仓库"></a>
  <a href="CHANGELOG.md"><img src="https://img.shields.io/badge/status-0.1.0%20dev-2f81f7" alt="0.1.0 开发阶段"></a>
  <img src="https://img.shields.io/badge/JDK-25-orange" alt="JDK 25">
  <a href="https://github.com/hongweifei/ModVoxel/actions/workflows/ci.yml"><img src="https://github.com/hongweifei/ModVoxel/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
</p>

ModVoxel 是一个用 Java 25 独立开发、模组优先的体素游戏与运行时，目标覆盖 Minecraft Java Edition 26.4.1 的特性面，同时让引擎内核只认识内容类型，全部方块、物品、配方、战利品表、生物群系、维度、实体类型与玩法行为都由模组通过公共 API 提供。

当前处于 **0.1.0** 开发阶段，尚未正式发布；项目长期保持 0.1 系列，待与目标版本完整对齐后再正式发布 0.1。项目采用语义化版本管理，版本来源、分支与标签规则、未来发布流程以及远程协作策略见 [`docs/versioning.md`](docs/versioning.md)。26.4.1 目标 profile 当前状态为 `migration`：23 个包由 CORE `mods:base`（`partial`）、LIBRARY `mods:kit`（`complete`）与 21 个 `THEME` 内容家族包（全部 `partial`，当前迁移工作集）组成；完整主题目录、三层维度、逐项实现状态、缺口与归属规则以 [`docs/content-themes.md`](docs/content-themes.md) 为唯一来源。当前内容注册计数、路径匹配覆盖率与逐家族状态只以 [`docs/content-parity-26.4.1.md`](docs/content-parity-26.4.1.md) 为准，已知功能与平台缺口见 [`docs/gaps.md`](docs/gaps.md)。

## 核心亮点

- **模组优先架构**：公共 API 位于 `api` 的增量式包中，提供 `modvoxel.mod.json` 描述符、语义版本依赖约束、类型化注册表与标签、事件总线、模组初始化器/上下文与日志工厂。引擎内核不包含硬编码的官方内容 ID 或资源；内容以 jar、解压目录或预加载类加载器来源加载，并由加载器完成依赖排序与类加载器隔离/共享。
- **三个桌面渲染后端**：桌面客户端基于 GLFW/LWJGL，支持 OpenGL 3.3、OpenGL ES 3.0（EGL/ANGLE）与 Vulkan，并共用 `render-api` 的后端无关渲染契约、`client-core` 的网格/图集/液体/文本逻辑与程序化音频运行时。
- **Android 客户端**：基于 OpenGL ES 3.0，复用共享 UI、图集、玩家身体、液体处理与程序化音频代码，支持质量预设与预加载的内置/运行时模组包；构建需要 Android SDK 37。
- **原创联机协议 v2**：`network` 提供专用服务端与客户端，使用协议 `modvoxel:main` 版本 2，完整数据包表覆盖 `0x00..0x47`，包含内容指纹登录、权威背包/装备/生存状态、附魔台/酿造台/16 条规则/进度/经验/状态效果同步、命令目录/补全/权限与访问控制列表、容器交互、实体交互与骑乘、村民交易与袭击同步、实体同步、区块/玩家/聊天/保活流程以及 `MVPL` v6 `.players` 侧车持久化；当前支持协议 v2，与 Mojang 协议互不兼容。
- **共享 UI、输入法、音频与液体管线**：平台无关的 `client-core` 提供共享 `UiHost` 屏幕栈、主题/布局/本地化、Unicode 文本与输入法所有权、多区域文本遮挡与不透明提示框/Toast 覆盖层、程序化声音合成与混音、通用液体材质/动画、水面视角背面剔除、流动水网格自动重建与全屏水下色调/滞回过渡；引擎提供确定性流体流动、游泳速度、水中放置、服务端流体状态同步，桌面与 Android 共同使用。
- **P0 生存闭环与红石自动化**：共享 `FallDamage`（3 格安全阈值、按超出距离取整并绕过护甲）、服务端权威消耗品/死亡掉落/`keepInventory`/床重生点与坠落伤害、`PlayerStateStore` 与网络 `MVPL` v6 持久化；`RedstoneEngine` 以 0..15 功率、弱/强充能、去重更新队列、计划刻、每刻预算与区块重算驱动红石线、火把、拉杆、中继器、比较器、红石灯、发射器/投掷器、漏斗、观察器、活塞、压力板、绊线、铁轨、门和阳光探测器。
- **第二波机制**：`ItemStack` 规范化数据组件（伤害/名称/附魔/药水/地图/告示牌/容器/自定义数据、补丁与二进制编解码）贯穿 MVXW v4 与 `MVPL` v6；`SpawnRule`/`NaturalSpawner` 与 `mods:base` 15 个基础物种的自然生成、繁殖幼体、敌对/被动/水生/飞行 AI、掉落、刷怪蛋与持久化；3 个维度、`PortalLink`/`PortalService`、`WorldGroup`/MVXG v1、洞穴/峡谷/湖泊/河流/植被/冰刺与 13 个原创结构模板/15 个结构战利品表；服务端权威工作站菜单覆盖工作台、熔炉族、切石、砂轮、铁砧、锻造、织布、制图、制箭与讲台，协议 `0x2B..0x2E` 提供拖拽/丢弃/切石选择/快捷栏交换。
- **第三波机制**：确定性经验曲线（0-15/16-30/31+ 分段）、经验球生成/磁吸/拾取/合并与经验修补；`mods:base` 15 个基础物种经验奖励与 `modvoxel.base:data/advancements.tsv` 中 7 条原创进度；`AdvancementManager`/`PlayerProgress` 父进度门控、奖励与网络同步；16 条类型化 `GameRules`（`MVXW` v4 持久化）、世界时间/天气、`CommandDispatcher`/28 条服务端命令与 18 条本地命令、引号/转义分词、补全、权限 0-4 与 `ops/banned/whitelist` 文件；48 个药水定义、29 种效果、44 个附魔与附魔台/5 槽 400 tick 酿造台、铁砧/砂轮/锻造/经验消耗；协议 `0x00..0x47` 覆盖会话、容器、命令、规则、进度、经验/效果、实体交互、骑乘、交易与袭击，玩家数据使用 `MVPL` v6。工作站/界面/桌面/Android 已接入附魔候选、酿造进度、经验条、进度 Toast/聊天、交易界面与本地命令桥。
- **第四波机制**：新增统一战斗/状态效果/弹射物与目标 AI、13 职业村民与流浪商人交易、可扩展波次袭击、船/矿车/坐骑/驯服与炼药锅交互；下界与末地具有专用群系源、地形生成器、扩展结构与战利品表（共 13 个原创结构模板）；世界存档升级至 `MVXW` v4，玩家数据使用 `MVPL` v6，网络协议升级至 v2（`0x00..0x47`）；修正花草等小型植物整格渲染与自然植被树冠误生成，新增植物视觉与自然植被放置测试。
- **23 包内容架构与迁移工作集**：`mods:base` 提供核心 starter、公共注册词汇、初始世界基础与官方路径占位基线（`partial`）；`mods:kit` 是共享内容编写工具包与共享库（`complete`）；21 个内容家族包（`color`、`copper`、`wood`、`stone`、`deepslate`、`tuff`、`dripstone`、`nether_stone`、`sandstone`、`ocean_blocks`、`end_blocks`、`amethyst`、`sculk`、`earth`、`minerals`、`equipment`、`farming`、`flora`、`workstations`、`biomes`、`deepfreeze`）全部 `partial`，组成当前迁移工作集。机器归属表 `content/ownership/26.4.1.tsv` 共 2997 条（block 1311、item 1686）：主题归属 2398 条（block 1153、item 1245），核心占位 599 条（block 158、item 441，owner 为 `modvoxel.base`）。`verifyThemeOwnership`、`verifyContentPacks`、`verifyVersionMetadata` 与运行期 `ContentOwnership`/`ContentProfile` 校验已接入构建、app 与 Android。完整主题目录、迁移范围、缺口与归属规则见 [`docs/content-themes.md`](docs/content-themes.md)；未建包玩法与系统主题保留在目录与缺口清单中，21 个包不构成完整主题集合。
- **统一资源系统**：核心与模组资源统一通过 `ResourceManager`/`ClientResources`/`ModContext.resources()` 读取，严格 JSON/TSV 解析与 `./gradlew validateResources` 校验覆盖各模块资源。当前主资源为 **163 个文件、467,745 B**（TSV 81、JSON 56、vert 8、frag 8、SPV 8、TXT 2），测试资源 1 个文件 11 B，合计 **164 个文件、467,756 B**；模组资源 **96 个文件、139,307 B**（22 个内容模组 95 个文件 137,582 B，`mods:kit` 1 个文件 1,725 B）。资源包含音频配置、UI 主题/布局/字体/43 字形/图标调色板与 1,035 个颜色字面量、视觉/液体/粒子参数、着色器、联机默认配置与内容模组资源表（含 `modvoxel.base:data/advancements.tsv` 7 条进度）；Android 生成 `assets/modvoxel/bundled-mods.json`（22 个可加载模组，10,672 B）汇总当前 profile 选中的内置包描述符。详细约定与清单见 [`docs/resources.md`](docs/resources.md)。

## 截图画廊

<p align="center">
  <img src="docs/assets/screenshots/desktop-day.png" alt="桌面客户端白天场景" width="49%">
  <img src="docs/assets/screenshots/desktop-night.png" alt="桌面客户端夜晚场景" width="49%">
</p>
<p align="center">
  <sub>桌面白天（左） · 桌面夜晚（右）</sub>
</p>

<p align="center">
  <img src="docs/assets/screenshots/inventory.png" alt="背包与合成界面" width="49%">
  <img src="docs/assets/screenshots/icons.png" alt="方块与物品图标" width="49%">
</p>
<p align="center">
  <sub>背包与合成（左） · 方块与物品图标（右）</sub>
</p>

<p align="center">
  <img src="docs/assets/screenshots/android.png" alt="Android 客户端启动画面" width="49%">
</p>
<p align="center">
  <sub>Android 客户端启动画面</sub>
</p>

## 快速开始

### 环境要求

- **JDK 25**：Gradle 工具链和 `--release` 目标均为 25。包装器可通过 Foojay 解析器自动获取工具链；如果网络受限，请设置 `JAVA_HOME`。
- **Gradle 9.9.4**：仓库自带 Gradle Wrapper，直接使用 `./gradlew`（Windows 下为 `gradlew.bat`）。
- **Android 构建**：需要 Android SDK 37，并设置 `ANDROID_HOME` 或 `ANDROID_SDK_ROOT`；AGP 9.5.3 配置位于 `modules/android/build.gradle.kts`。
- 已验证的 JDK 25 发行版为 Microsoft OpenJDK 25，路径 `C:/Program Files/Microsoft/jdk-25.0.5.103-hotspot`（`java`/`javac` 25.0.5.1）。

### 构建与测试

```bash
# 完整构建、版本/内容包/归属校验与资源校验（Java 25 工具链；最终验证 344 个可执行任务、459 项测试）
./gradlew clean build verifyContentPacks verifyThemeOwnership verifyVersionMetadata --console=plain

# 单独校验各模块资源（JSON/TSV/PNG/SVG/SPIR-V）
./gradlew validateResources

 # 聚焦客户端、桌面端与联机测试
./gradlew :client-core:test :desktop:test
./gradlew :network:test

# 内置核心包、代表主题包与运行时集成测试
./gradlew :mods:kit:test :mods:base:test :mods:biomes:test :mods:deepfreeze:test :app:test :tools:test

# Android 单元测试与调试 APK（需要 Android SDK 37 和 ANDROID_HOME）
./gradlew :app:test :android:testDebugUnitTest :android:assembleDebug

# 使用系统 Gradle 执行构建
gradle build
```

测试工作区和启动准备目录位于被 Git 忽略的根 `.work/` 目录，构建输出写入各模块的 `build/` 目录。测试矩阵、证据位置与基准测试说明见 [`docs/testing.md`](docs/testing.md)；内置模组的测试由各自模块维护，`mods:base` 通过共享 `testFixtures` 测试夹具提供跨模组集成与性能测试。

最终干净构建（JDK 25，Gradle 9.9.4）通过：`./gradlew clean build verifyContentPacks verifyThemeOwnership verifyVersionMetadata --console=plain` 成功；**344 个可执行任务**（333 executed、11 up-to-date）、**459 项测试**（0 失败 / 0 错误 / 0 跳过）、**33/33 个模块资源校验通过**、Android lint 0 错误 / 7 警告；最终注册表含 blocks 1314、items 1691、recipes 1079、loot 1224、block entities 56、dimensions 3。Android 调试 APK（`2,451,413 B`，SHA-256 `e47e8f22dcf2f3f99e14e6e96b856d32787d856b535acf61d4425b1b46526e53`）与未签名发布 APK（`1,666,604 B`，SHA-256 `7682bcb3e22d22b5c30d88ad9ef7dc58fb617a3388c7f1d25465567d91b21931`）的数据、资源条目与校验和见 [`docs/android.md`](docs/android.md)，构建与第四波机制/进度/经验/附魔/酿造/UI/水体冒烟证据位于 `.work/round4-final/`。


### 运行桌面客户端

```bash
# 使用准备好的内置模组启动 OpenGL 3.3 桌面客户端（960x540）
./gradlew :desktop:runClient

# 桌面帧捕获示例
./gradlew :desktop:runClient --args="--backend vulkan --mods .work/desktop-run/mods \
  --width 960 --height 540 --frames 30 --screenshot .work/render-smoke/vulkan.png"
```

桌面端参数、操作方式与会话架构见 [`docs/desktop.md`](docs/desktop.md)。

### 构建并启动 Android 客户端

```bash
./gradlew :android:assembleDebug
adb install -r modules/android/build/outputs/apk/debug/android-debug.apk
adb shell am start -n dev.modvoxel.android/.MainActivity
```

Android 端的构建、包结构、GLES 渲染、操作方式、模组加载与验证记录见 [`docs/android.md`](docs/android.md)。

### 启动专用服务端与状态查询

```bash
./gradlew :network:runServer
./gradlew :network:runClientStatus --args="status --host 127.0.0.1 --port 25565"
```

协议帧、服务端/客户端行为、配置项、安全边界与测试见 [`docs/network.md`](docs/network.md)。

### 无头演示与信息查询

```bash
./gradlew :tools:run
./gradlew :tools:run --args="info --mods .work/tools-run/mods"
```

## 模块

所有 Gradle 模块都位于 `modules/` 下，`settings.gradle.kts` 将稳定的 Gradle 项目路径映射到对应的 `modules/...` 目录；`build-logic/` 提供共享约定插件。模块边界、依赖策略与扩展点见 [`docs/architecture.md`](docs/architecture.md)。下表包含当前 23 个内容包模块（`mods:base`、`mods:kit` 与 21 个内容家族包）。`content/packs/*.json` 中 `mods:base` 为 `partial`、`mods:kit` 为 `complete`、21 个内容家族包均为 `partial`，共同属于 26.4.1 `migration` 工作集；各包范围、originUpdates、归属计数与剩余缺口以 [`docs/content-themes.md`](docs/content-themes.md) 为准。

| Gradle 项目 | 路径 | 状态 | 角色 |
| --- | --- | --- | --- |
| `build-logic` | `build-logic/` | 构建逻辑 | 共享 Gradle 约定：Java 25 工具链、测试配置与工作目录、`ValidateResourcesTask` 资源校验、内置模组暂存、版本资源生成与 Android GLES 着色器同步任务 |
| `api` | `modules/api` | 核心 | 公共模组 API：资源位置、语义版本与约束、类型化注册表/标签、事件总线、模组描述符/上下文、内容与声音契约 |
| `loader` | `modules/loader` | 核心 | 模组发现、`modvoxel.mod.json` 解析、依赖解析、类加载器隔离/共享、初始化顺序与日志接线 |
| `engine` | `modules/engine` | 核心 | 确定性模拟内核：区块与世界生成流水线、物理/碰撞、实体/AI/战斗、方块实体、流体、合成/战利品、自然生成/菜单、经验与附魔/酿造/状态效果/游戏规则/进度运行时、维度传送门与 MVXW v4 存储 |
| `render-api` | `modules/render-api` | 核心 | 后端无关渲染契约：设备、表面/帧、管线、网格、纹理、相机/视锥与着色器源 |
| `client-core` | `modules/client-core` | 核心 | 平台无关客户端：程序化图集/视觉、网格构建、粒子、目标选取、玩家身体、Unicode 文本/UI 框架与程序化音频运行时 |
| `desktop` | `modules/desktop` | 平台 | GLFW/LWJGL 桌面客户端，支持 OpenGL 3.3、OpenGL ES 3.0、Vulkan 与 Java Sound |
| `android` | `modules/android` | 平台 | Android GLES 3.0 客户端，使用 `AudioTrack`，复用共享 UI/图集/玩家代码并支持预加载内置与运行时模组 |
| `network` | `modules/network` | 核心 | 独立开发的专用服务器与客户端（`modvoxel:main` 协议版本 2） |
| `app` | `modules/app` | 核心 | `GameRuntime` 启动门面、`RuntimeOptions` 与无头 `Main` |
| `tools` | `modules/tools` | 工具 | 无头 CLI：内置内容演示与注册表/模组信息查询 |
| `mods:kit` | `modules/mods/kit` | `complete`（LIBRARY） | 共享内容编写工具包（目录、形状、ID、迁移辅助）与共享库；不注册主题内容 |
| `mods:base` | `modules/mods/base` | `partial`（CORE） | 核心基础包：starter、流体、共享类型/工厂、初始维度与世界基础，以及官方 Parity 注册占位基线 |
| `mods:color` | `modules/mods/color` | `partial`（THEME） | 十六色染色、建筑与装饰家族 |
| `mods:copper` | `modules/mods/copper` | `partial`（THEME） | 铜材料、氧化/打蜡与铜建筑装饰内容 |
| `mods:wood` | `modules/mods/wood` | `partial`（THEME） | 木材、树木与木制建筑/家具内容（船/运输船待迁移） |
| `mods:stone` | `modules/mods/stone` | `partial`（THEME） | 基础石材与砌体内容 |
| `mods:deepslate` | `modules/mods/deepslate` | `partial`（THEME） | 深板岩建筑与洞穴石材内容 |
| `mods:tuff` | `modules/mods/tuff` | `partial`（THEME） | 凝灰岩建筑内容 |
| `mods:dripstone` | `modules/mods/dripstone` | `partial`（THEME） | 滴水石与洞穴石质内容 |
| `mods:nether_stone` | `modules/mods/nether_stone` | `partial`（THEME） | 黑石/玄武岩/下界合金等下界岩石内容 |
| `mods:sandstone` | `modules/mods/sandstone` | `partial`（THEME） | 砂岩建筑内容 |
| `mods:ocean_blocks` | `modules/mods/ocean_blocks` | `partial`（THEME） | 海晶石/海绵/海晶灯等海洋建筑内容 |
| `mods:end_blocks` | `modules/mods/end_blocks` | `partial`（THEME） | 紫珀等末地建筑内容 |
| `mods:amethyst` | `modules/mods/amethyst` | `partial`（THEME） | 紫水晶方块与遮光玻璃内容 |
| `mods:sculk` | `modules/mods/sculk` | `partial`（THEME） | 幽匿方块内容 |
| `mods:earth` | `modules/mods/earth` | `partial`（THEME） | 土壤、沉积物与泥砖内容 |
| `mods:minerals` | `modules/mods/minerals` | `partial`（THEME） | 主世界矿物、材料与矿物块内容 |
| `mods:equipment` | `modules/mods/equipment` | `partial`（THEME） | 工具、武器、盔甲与附魔定义内容 |
| `mods:farming` | `modules/mods/farming` | `partial`（THEME） | 农业、作物、食物与烹饪内容 |
| `mods:flora` | `modules/mods/flora` | `partial`（THEME） | 野生植物、花卉与植物内容 |
| `mods:workstations` | `modules/mods/workstations` | `partial`（THEME） | 工作站、容器与实用方块内容 |
| `mods:biomes` | `modules/mods/biomes` | `partial`（THEME） | 主世界群系定义与气候群系源内容 |
| `mods:deepfreeze` | `modules/mods/deepfreeze` | `partial`（THEME） | Deep Freeze 内容：冷主题方块、生物/效果、唱片机与冰冻特征 |

## 文档索引

| 文档 | 内容 |
| --- | --- |
| [`docs/architecture.md`](docs/architecture.md) | 跨模块架构：模块边界、依赖策略、核心/主题包/共享库与 profile 架构、模组/内容流水线、客户端/渲染/UI/音频适配、联机与构建资源约定 |
| [`docs/content-themes.md`](docs/content-themes.md) | **完整主题目录与归属规则唯一来源**：三层维度、1.0.0–26.4.1 时间线、内容家族/更新主题/系统主题目录、当前实现状态、23 包迁移 profile（base `partial`、kit `complete`、21 主题 `partial`）、21 个工作集范围与归属计数、缺口、占位规则、26.4.1/未来 complete profile 与独立 SemVer |
| [`docs/resources.md`](docs/resources.md) | 资源目录约定、`ResourceManager`/`ClientResources` 契约、来源顺序、严格格式校验、当前资源清单与代码边界 |
| [`docs/desktop.md`](docs/desktop.md) | 桌面端包布局、会话拆分、线程与生命周期、CLI 参数、操作方式与边界 |
| [`docs/gameplay.md`](docs/gameplay.md) | 引擎/玩法运行时、内容模组、世界生成、流体、碰撞/物理、存档格式、测试与缺口 |
| [`docs/renderer.md`](docs/renderer.md) | 共享渲染器架构、着色器资源、液体、渲染后端、窗口缩放与基准测试 |
| [`docs/ui.md`](docs/ui.md) | 共享 UI 框架、主题/视口系统、屏幕、模组 UI API 与响应式验证 |
| [`docs/audio.md`](docs/audio.md) | 程序化音频契约、混音器/运行时、桌面与 Android 集成及验证 |
| [`docs/text-input.md`](docs/text-input.md) | Unicode 文本管线、输入法所有权、告示牌编辑器与验证 |
| [`docs/android.md`](docs/android.md) | Android 构建、包布局、GLES 渲染、UI/液体、操作方式、模组加载与证据 |
| [`docs/network.md`](docs/network.md) | `modvoxel:main` v2 协议（`0x00..0x47`）、服务端/客户端行为、持久化、安全限制与测试 |
| [`docs/testing.md`](docs/testing.md) | 构建/测试命令、测试套件与基准测试矩阵、证据位置 |
| [`docs/mod-quickstart.md`](docs/mod-quickstart.md) | 模组描述符、初始化器 API、`ModContext.resources()`、加载器/日志行为与世界生成钩子 |
| [`docs/gaps.md`](docs/gaps.md) | 已知功能与平台缺口汇总 |
| [`docs/content-parity-26.4.1.md`](docs/content-parity-26.4.1.md) | **当前内容计数权威来源**、路径匹配覆盖率、家族表与对齐验收标准 |
| [`docs/vanilla-26.4.1.md`](docs/vanilla-26.4.1.md) | Java Edition 26.4.1 目标清单、验证来源、Deep Freeze 规范与原创边界 |
| [`docs/versioning.md`](docs/versioning.md) | 语义化版本、产品与 Android 版本源、静态内置模组版本校验、发布清单、预发布、分支/标签规则、CI/发布流程与远程策略 |
| [`CHANGELOG.md`](CHANGELOG.md) | 0.1 开发阶段的未发布变更记录 |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | 原创开发规范、JDK 25/Android SDK 37 配置、hooks、分支/提交约定、PR 前检查与文档/变更日志规则 |
| [`SECURITY.md`](SECURITY.md) | 受支持版本、私密漏洞报告流程、范围与安全处理方式 |
| [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md) | 社区行为准则 |

## 项目状态与边界

ModVoxel 当前处于功能面逐步实现阶段，26.4.1 完整对齐仍在推进。官方路径标识符已覆盖不少内容类别，行为、配方、战利品表、标签、官方结构/进度/药水/规则/命令数据与部分专属行为仍在补齐；经验、附魔、酿造、状态效果、进度、16 条游戏规则与 28 条服务端命令已有共享运行时；所有定义、配方、战利品与视觉资源都是原创数据，官方路径匹配与自定义项分开统计。当前内容注册计数、路径匹配覆盖率与逐家族对齐状态只维护在 [`docs/content-parity-26.4.1.md`](docs/content-parity-26.4.1.md)；目标清单与原创边界见 [`docs/vanilla-26.4.1.md`](docs/vanilla-26.4.1.md)。

仓库不包含 Mojang 源代码、资源、音频、纹理、数据文件或硬编码的官方内容；引擎内核只认识内容类型与通用机制。已知玩法、渲染、UI、文本/输入法、音频、Android、网络与平台限制汇总在 [`docs/gaps.md`](docs/gaps.md)，并分别在各专题文档的限制章节中详细说明。当前已知的典型边界包括：Android 支持 OpenGL ES 3.0 后端，运行时模组必须预编译为 dex 包；联机支持原创协议 v2；程序化音频与图标/视觉资源均为原创内容，不使用 Mojang 素材；26.4.1 的完整生物名录、官方结构数据、部分专属附魔行为、资源包加载器、猪灵交易与完整村庄/载具细节等系统仍在实现中。

## 扩展模组

模组可以是 jar、解压目录或预加载类加载器来源。请从 [`docs/mod-quickstart.md`](docs/mod-quickstart.md) 开始了解 `modvoxel.mod.json`、`ModInitializer` API、日志约定、预加载来源与世界生成钩子；模块边界与依赖策略见 [`docs/architecture.md`](docs/architecture.md)，内置内容布局与官方路径补齐进度见 [`docs/content-parity-26.4.1.md`](docs/content-parity-26.4.1.md)。模组内容必须通过公共 API 注册，并保持原创内容与命名边界。

## 参与贡献与版本管理

当前处于 **0.1.0** 开发阶段，尚未正式发布；项目长期保持 0.1 系列，待与目标版本完整对齐后再正式发布 0.1。项目使用语义化版本 2.0.0，仓库根 `gradle.properties` 中的 `modvoxel.version` 是产品版本源，`modvoxel.versionCode` 是 Android versionCode 的单一来源并随发布手工递增；Gradle 项目版本、Android `versionName` 与运行时/服务端常量由 `modvoxel.version` 派生，内置模组的静态 `modvoxel.mod.json` 版本由 `verifyVersionMetadata` 校验一致。详情见 [`docs/versioning.md`](docs/versioning.md)，未发布变更记录在 [`CHANGELOG.md`](CHANGELOG.md)。

提交 Pull Request 前请阅读 [`CONTRIBUTING.md`](CONTRIBUTING.md)。请先安装仓库 hooks：POSIX 环境运行 [`scripts/install-git-hooks.sh`](scripts/install-git-hooks.sh)（命令 `./scripts/install-git-hooks.sh`），Windows 运行 `scripts\install-git-hooks.cmd`（对应 [`scripts/install-git-hooks.cmd`](scripts/install-git-hooks.cmd)）。开发使用短生命周期分支，提交遵循 Conventional Commits 并鼓励使用中文摘要，保持提交原子化，按需补充测试、文档与变更日志。发布流程、标签规则与热修复流程见 [`docs/versioning.md`](docs/versioning.md)，标签发布工作流位于 [`.github/workflows/release.yml`](.github/workflows/release.yml)。

漏洞请按 [`SECURITY.md`](SECURITY.md) 私下报告；社区规范见 [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md)。请勿提交生成文件、`.work/` 证据、构建输出、APK/AAB、日志、密钥或本地存档。
