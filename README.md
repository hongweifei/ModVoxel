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

当前处于 **0.1.0** 开发阶段，尚未正式发布；项目长期保持 0.1 系列，待与目标版本完整对齐后再正式发布 0.1。项目采用语义化版本管理，版本来源、分支与标签规则、未来发布流程以及远程协作策略见 [`docs/versioning.md`](docs/versioning.md)。26.4.1 完整对齐仍在推进；当前内容注册计数、路径匹配覆盖率与逐家族状态只以 [`docs/content-parity-26.4.1.md`](docs/content-parity-26.4.1.md) 为准，已知功能与平台缺口见 [`docs/gaps.md`](docs/gaps.md)。

## 核心亮点

- **模组优先架构**：公共 API 位于 `api` 的增量式包中，提供 `modvoxel.mod.json` 描述符、语义版本依赖约束、类型化注册表与标签、事件总线、模组初始化器/上下文与日志工厂。引擎内核不包含硬编码的官方内容 ID 或资源；内容以 jar、解压目录或预加载类加载器来源加载，并由加载器完成依赖排序与类加载器隔离/共享。
- **三个桌面渲染后端**：桌面客户端基于 GLFW/LWJGL，支持 OpenGL 3.3、OpenGL ES 3.0（EGL/ANGLE）与 Vulkan，并共用 `render-api` 的后端无关渲染契约、`client-core` 的网格/图集/液体/文本逻辑与程序化音频运行时。
- **Android 客户端**：基于 OpenGL ES 3.0，复用共享 UI、图集、玩家身体、液体处理与程序化音频代码，支持质量预设与预加载的内置/运行时模组包；构建需要 Android SDK 37。
- **原创联机协议 v1**：`network` 提供专用服务端与客户端，使用协议 `modvoxel:main` 版本 1，包含内容指纹登录、权威背包/装备/生存状态、容器交互、实体同步、区块/玩家/聊天/保活流程与 `.players` 侧车持久化；当前支持协议 v1，与 Mojang 协议互不兼容。
- **共享 UI、输入法、音频与液体管线**：平台无关的 `client-core` 提供共享 `UiHost` 屏幕栈、主题/布局/本地化、Unicode 文本与输入法所有权、程序化声音合成与混音、通用液体材质/动画/渲染契约，桌面与 Android 共同使用。
- **8 个内置内容模组**：`mods:base`、`mods:deepfreeze`、`mods:worldgen`、`mods:color`、`mods:copper`、`mods:wood`、`mods:stone`、`mods:tools` 通过公共 API 提供内置内容；`mods:kit` 是共享内容编写工具包，以共享库形式供内容模组复用。
- **统一资源系统**：核心与模组资源统一通过 `ResourceManager`/`ClientResources`/`ModContext.resources()` 读取，严格 JSON/TSV 解析与 `./gradlew validateResources` 校验覆盖 19 个模块。当前主资源为 121 个文件（448,537 B：53 TSV、42 JSON、8 vert、8 frag、8 SPV、2 TXT），包含音频配置、UI 主题/布局/字体/43 字形/图标调色板与 1,035 个颜色字面量、视觉/液体/粒子参数、着色器、联机默认配置与八个内置模组的资源表；Android 生成 `assets/modvoxel/bundled-mods.json` 汇总八个模组描述符。详细约定与清单见 [`docs/resources.md`](docs/resources.md)。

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
 # 完整构建、版本元数据与资源校验（Java 25 工具链；最终验证 232 个可执行任务、323 项测试）
./gradlew clean build verifyVersionMetadata validateResources

# 单独校验各模块资源（JSON/TSV/PNG/SVG/SPIR-V；19 个模块）
./gradlew validateResources

 # 聚焦客户端、桌面端与联机测试
./gradlew :client-core:test :desktop:test
./gradlew :network:test

# 内置模组与运行时集成测试
./gradlew :mods:kit:test :mods:base:test :mods:deepfreeze:test :mods:worldgen:test :app:test :tools:test

# Android 单元测试与调试 APK（需要 Android SDK 37 和 ANDROID_HOME）
./gradlew :app:test :android:testDebugUnitTest :android:assembleDebug

# 使用系统 Gradle 执行构建
gradle build
```

测试工作区和启动准备目录位于被 Git 忽略的根 `.work/` 目录，构建输出写入各模块的 `build/` 目录。测试矩阵、证据位置与基准测试说明见 [`docs/testing.md`](docs/testing.md)；内置模组的测试由各自模块维护，`mods:base` 通过共享 `testFixtures` 测试夹具提供跨模组集成与性能测试。

最终干净构建（JDK 25，Gradle 9.9.4）通过：232 个可执行任务（223 executed、9 up-to-date）、323 项测试（0 失败/错误/跳过）、19 个模块资源校验通过、Android lint 0 错误 / 7 警告；Android 调试 APK 与未签名发布 APK 的数据、资源条目与校验和见 [`docs/android.md`](docs/android.md)，构建证据位于 `.work/pr-deps-verify/`。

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

所有 Gradle 模块都位于 `modules/` 下，`settings.gradle.kts` 将稳定的 Gradle 项目路径映射到对应的 `modules/...` 目录；`build-logic/` 提供共享约定插件。模块边界、依赖策略与扩展点见 [`docs/architecture.md`](docs/architecture.md)。

| Gradle 项目 | 路径 | 角色 |
| --- | --- | --- |
| `build-logic` | `build-logic/` | 共享 Gradle 约定：Java 25 工具链、测试配置与工作目录、`ValidateResourcesTask` 资源校验、内置模组暂存、版本资源生成与 Android GLES 着色器同步任务 |
| `api` | `modules/api` | 公共模组 API：资源位置、语义版本与约束、类型化注册表/标签、事件总线、模组描述符/上下文、内容与声音契约 |
| `loader` | `modules/loader` | 模组发现、`modvoxel.mod.json` 解析、依赖解析、类加载器隔离/共享、初始化顺序与日志接线 |
| `engine` | `modules/engine` | 确定性模拟内核：区块与世界生成流水线、物理/碰撞、实体/AI/战斗、方块实体、流体、合成/战利品与 MVXW v1 存储 |
| `render-api` | `modules/render-api` | 后端无关渲染契约：设备、表面/帧、管线、网格、纹理、相机/视锥与着色器源 |
| `client-core` | `modules/client-core` | 平台无关客户端：程序化图集/视觉、网格构建、粒子、目标选取、玩家身体、Unicode 文本/UI 框架与程序化音频运行时 |
| `desktop` | `modules/desktop` | GLFW/LWJGL 桌面客户端，支持 OpenGL 3.3、OpenGL ES 3.0、Vulkan 与 Java Sound |
| `android` | `modules/android` | Android GLES 3.0 客户端，使用 `AudioTrack`，复用共享 UI/图集/玩家代码并支持预加载内置与运行时模组 |
| `network` | `modules/network` | 独立开发的专用服务器与客户端（`modvoxel:main` 协议版本 1） |
| `app` | `modules/app` | `GameRuntime` 启动门面、`RuntimeOptions` 与无头 `Main` |
| `tools` | `modules/tools` | 无头 CLI：内置内容演示与注册表/模组信息查询 |
| `mods:kit` | `modules/mods/kit` | 共享内容编写工具包（目录、形状、ID）；以共享库形式复用 |
| `mods:base` | `modules/mods/base` | 核心内容模组：基础内容、流体、共享类型/工厂、初始维度与世界生成，以及官方路径内容补齐 |
| `mods:deepfreeze` | `modules/mods/deepfreeze` | Deep Freeze 内容、`Frostbite`/`ice_ball`、冻结效果、唱片机/唱片箱与寒冷生物群系 |
| `mods:worldgen` | `modules/mods/worldgen` | 主世界生物群系、确定性洞穴/矿脉、沙漠仙人掌与通用方块行为 |
| `mods:color` | `modules/mods/color` | 十六色系家族、染料、配方、战利品与标签 |
| `mods:copper` | `modules/mods/copper` | 铜氧化/涂蜡家族与配方 |
| `mods:wood` | `modules/mods/wood` | 主世界/下界/竹/杨木木质家族 |
| `mods:stone` | `modules/mods/stone` | 石头、深板岩、凝灰岩、黑石、玄武岩、砂岩、海晶石、紫珀、紫水晶、幽匿、矿物与土壤家族 |
| `mods:tools` | `modules/mods/tools` | 工具、盔甲、食物、作物、植物与工作站内容 |

## 文档索引

| 文档 | 内容 |
| --- | --- |
| [`docs/architecture.md`](docs/architecture.md) | 跨模块架构：模块边界、依赖策略、模组/内容流水线、客户端/渲染/UI/音频适配、联机与构建资源约定 |
| [`docs/resources.md`](docs/resources.md) | 资源目录约定、`ResourceManager`/`ClientResources` 契约、来源顺序、严格格式校验、当前资源清单与代码边界 |
| [`docs/desktop.md`](docs/desktop.md) | 桌面端包布局、会话拆分、线程与生命周期、CLI 参数、操作方式与边界 |
| [`docs/gameplay.md`](docs/gameplay.md) | 引擎/玩法运行时、内容模组、世界生成、流体、碰撞/物理、存档格式、测试与缺口 |
| [`docs/renderer.md`](docs/renderer.md) | 共享渲染器架构、着色器资源、液体、渲染后端、窗口缩放与基准测试 |
| [`docs/ui.md`](docs/ui.md) | 共享 UI 框架、主题/视口系统、屏幕、模组 UI API 与响应式验证 |
| [`docs/audio.md`](docs/audio.md) | 程序化音频契约、混音器/运行时、桌面与 Android 集成及验证 |
| [`docs/text-input.md`](docs/text-input.md) | Unicode 文本管线、输入法所有权、告示牌编辑器与验证 |
| [`docs/android.md`](docs/android.md) | Android 构建、包布局、GLES 渲染、UI/液体、操作方式、模组加载与证据 |
| [`docs/network.md`](docs/network.md) | `modvoxel:main` v1 协议、服务端/客户端行为、持久化、安全限制与测试 |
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

ModVoxel 当前处于功能面逐步实现阶段，26.4.1 完整对齐仍在推进。官方路径标识符已覆盖不少内容类别，行为、配方、战利品表、标签、进度、结构、药水、伤害类型、维度与游戏规则仍在补齐；所有定义、配方、战利品与视觉资源都是原创数据，官方路径匹配与自定义项分开统计。当前内容注册计数、路径匹配覆盖率与逐家族对齐状态只维护在 [`docs/content-parity-26.4.1.md`](docs/content-parity-26.4.1.md)；目标清单与原创边界见 [`docs/vanilla-26.4.1.md`](docs/vanilla-26.4.1.md)。

仓库不包含 Mojang 源代码、资源、音频、纹理、数据文件或硬编码的官方内容；引擎内核只认识内容类型与通用机制。已知玩法、渲染、UI、文本/输入法、音频、Android、网络与平台限制汇总在 [`docs/gaps.md`](docs/gaps.md)，并分别在各专题文档的限制章节中详细说明。当前已知的典型边界包括：Android 支持 OpenGL ES 3.0 后端，运行时模组必须预编译为 dex 包；联机支持原创协议 v1；程序化音频与图标/视觉资源均为原创内容，不使用 Mojang 素材；26.4.1 的生物、结构、维度、附魔、酿造、村民交易、资源包加载器等系统仍在实现中。

## 扩展模组

模组可以是 jar、解压目录或预加载类加载器来源。请从 [`docs/mod-quickstart.md`](docs/mod-quickstart.md) 开始了解 `modvoxel.mod.json`、`ModInitializer` API、日志约定、预加载来源与世界生成钩子；模块边界与依赖策略见 [`docs/architecture.md`](docs/architecture.md)，内置内容布局与官方路径补齐进度见 [`docs/content-parity-26.4.1.md`](docs/content-parity-26.4.1.md)。模组内容必须通过公共 API 注册，并保持原创内容与命名边界。

## 参与贡献与版本管理

当前处于 **0.1.0** 开发阶段，尚未正式发布；项目长期保持 0.1 系列，待与目标版本完整对齐后再正式发布 0.1。项目使用语义化版本 2.0.0，仓库根 `gradle.properties` 中的 `modvoxel.version` 是产品版本源，`modvoxel.versionCode` 是 Android versionCode 的单一来源并随发布手工递增；Gradle 项目版本、Android `versionName` 与运行时/服务端常量由 `modvoxel.version` 派生，内置模组的静态 `modvoxel.mod.json` 版本由 `verifyVersionMetadata` 校验一致。详情见 [`docs/versioning.md`](docs/versioning.md)，未发布变更记录在 [`CHANGELOG.md`](CHANGELOG.md)。

提交 Pull Request 前请阅读 [`CONTRIBUTING.md`](CONTRIBUTING.md)。请先安装仓库 hooks：POSIX 环境运行 [`scripts/install-git-hooks.sh`](scripts/install-git-hooks.sh)（命令 `./scripts/install-git-hooks.sh`），Windows 运行 `scripts\install-git-hooks.cmd`（对应 [`scripts/install-git-hooks.cmd`](scripts/install-git-hooks.cmd)）。开发使用短生命周期分支，提交遵循 Conventional Commits 并鼓励使用中文摘要，保持提交原子化，按需补充测试、文档与变更日志。发布流程、标签规则与热修复流程见 [`docs/versioning.md`](docs/versioning.md)，标签发布工作流位于 [`.github/workflows/release.yml`](.github/workflows/release.yml)。

漏洞请按 [`SECURITY.md`](SECURITY.md) 私下报告；社区规范见 [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md)。请勿提交生成文件、`.work/` 证据、构建输出、APK/AAB、日志、密钥或本地存档。
