# 构建、测试与基准验证

本文档汇总测试命令、模块测试矩阵、证据位置与基准测试工具。最终干净构建验证结果记录如下，特定功能的测量结果位于链接的主题文档中。

## 最终干净构建验证（0.1.0）

证据目录：`.work/round4-final/`（构建日志、工具演示与信息导出、音频自检、OpenGL/Vulkan/设置界面/水视图截图与日志）。
验证环境：JDK 25（Microsoft OpenJDK 25.0.5.1）、Gradle 9.9.4、Gson 2.15.0、JUnit 5.14.5。

| 检查项 | 验证结果 |
| --- | --- |
| `./gradlew clean build verifyContentPacks verifyThemeOwnership verifyVersionMetadata --console=plain` | `BUILD SUCCESSFUL`；**344 个可执行任务**（333 executed、11 up-to-date）；**459 项测试**，0 失败 / 0 错误 / 0 跳过；**33/33 个模块资源校验通过** |
| 测试矩阵（459 项） | android 30、api 37、app 6、client-core 177、desktop 22、engine 56、loader 14、network 31、render-api 2、tools 2；mods:base 32、mods:deepfreeze 9、mods:kit 7、mods:biomes 15；其余 19 个主题包各 1 项（`color`、`copper`、`wood`、`stone`、`deepslate`、`tuff`、`dripstone`、`nether_stone`、`sandstone`、`ocean_blocks`、`end_blocks`、`amethyst`、`sculk`、`earth`、`minerals`、`equipment`、`farming`、`flora`、`workstations`）；第四波新增测试覆盖战斗状态/效果、载具与驯服、村民交易与袭击、`MVXW` v4 存储、协议 v2 实体交互/交易/袭击同步、`MVPL` v6 持久化、植物整格视觉修复与自然植被放置；既有覆盖保留经验/附魔/酿造/规则/进度、ItemStack 数据组件、自然生成与基础生物运行时、维度传送门/MVXG v1、服务端工作站菜单、红石自动化、Android 玩家状态 v2/HUD |
| Android lint | **0 错误 / 7 警告** |
| Android 调试 APK | `modules/android/build/outputs/apk/debug/android-debug.apk` — **2,451,413 字节**，SHA-256 `e47e8f22dcf2f3f99e14e6e96b856d32787d856b535acf61d4425b1b46526e53`；badging versionCode 1 / versionName 0.1.0；内嵌 `modvoxel/version.properties` 为 `0.1.0`；135 个 APK 资源条目（589,900 B），包含 `assets/modvoxel/bundled-mods.json`（10,672 B，22 个可加载模组）、8 个 GLES 着色器（`assets/` 与 `modvoxel/` 双路径共 16 个条目）、75 个模组/归属数据 TSV（74 个内容模组 TSV 与 1 个生成的归属表）与 23 个 UI/图标/字形资源；25 个 DEX 文件 |
| Android 发布 APK（未签名） | `modules/android/build/outputs/apk/release/android-release-unsigned.apk` — **1,666,604 字节**，SHA-256 `7682bcb3e22d22b5c30d88ad9ef7dc58fb617a3388c7f1d25465567d91b21931`；badging versionCode 1 / versionName 0.1.0；内嵌 `modvoxel/version.properties` 为 `0.1.0`；135 个资源条目（589,900 B），2 个 DEX 文件 |
| 资源统计 | `modules/**/src/main/resources/**` 共 **163 个文件、467,745 B**（JSON 56、TSV 81、frag 8、vert 8、spv 8、txt 2）；`src/test/resources` 1 个文件 11 B；合计 **164 个文件、467,756 B**；模组资源 96 个文件、139,307 B（22 个内容模组 95 个文件、137,582 B；`mods:kit` 1 个文件、1,725 B）；Android `bundled-mods.json` 10,672 B（22 个模组） |
| 最终注册表与归属 | blocks **1314**、items **1691**、recipes **1079**、loot **1224**、biomes 69、block entities 56、entities 164、effects 42、enchantments 44、sounds 2051、particles 129、menus 27、dimensions 3、fluids 2；ownership 2997 条（block 1311、item 1686；theme 2398、placeholder 599）；`verifyThemeOwnership` 通过 |
| 无头内置内容演示 | `:tools:run` — 通过：22 个模组、1314 个方块、1691 个物品、1079 个配方、维度 `modvoxel.base:starter`；挖掘/放置/合成/工具使用/保存往返 OK；`:tools:run --args="info --mods .work/tools-run/mods"` 输出完整注册表计数 |
| 音频与桌面冒烟 | `--audio-test` — `AUDIO-TEST OK`（sounds=610、distinctSignatures=603、coldSynthMs=1138.2）；OpenGL 与 Vulkan 在 640x360、种子 42 下 3 帧捕获通过（mods=22）；设置界面在 960x540 下 5 帧捕获通过（`Rendered 5 frames in 349 ms`，`screen=SETTINGS`）；水视图 30 帧通过（`Rendered 30 frames in 793 ms; chunks=169 meshes=53 visibleChunks=29 visibleTriangles=20278 uploads=38 particles=113`）；截图位于 `.work/round4-final/{opengl-smoke,vulkan-smoke,opengl-settings,water-view-30}.png`；GLES 运行期当前环境缺 EGL 库，GLES 着色器语法由 `glslangValidator` 校验，OpenGL/Vulkan 截图已核验 |

## 命令

```bash
# 完整构建、内容包/归属/版本校验（Java 25 工具链；最终验证 344 任务、459 测试）
./gradlew clean build verifyContentPacks verifyThemeOwnership verifyVersionMetadata --console=plain

# 单独执行资源、内容包、归属与版本校验
./gradlew validateResources verifyContentPacks verifyThemeOwnership verifyVersionMetadata
./gradlew -p build-logic :modvoxel-conventions:test

# 聚焦客户端/桌面端测试与网络测试
./gradlew :client-core:test :desktop:test
./gradlew :network:test

# 内置模组与运行时集成测试
./gradlew :mods:kit:test :mods:base:test :mods:deepfreeze:test :mods:biomes:test :app:test :tools:test

# Android 单元测试、lint 与调试 APK（需要 Android SDK 37 和 ANDROID_HOME）
./gradlew :android:testDebugUnitTest :android:lint :android:assembleDebug

# 无头内容演示与桌面冒烟
./gradlew :tools:run
./gradlew :tools:run --args="info --mods .work/tools-run/mods"
./gradlew :desktop:runClient --args="--audio-test"
```

测试工作区与启动准备目录创建在被 Git 忽略的根目录 `.work/` 下；构建输出写入各模块的 `build/` 目录。内置内容模组 jar 由共享的 `modvoxel.bundled-mods` 约定（`prepareRunMods`、`modvoxel.modJars`、`modvoxel.baseJar`）按 active profile 准备；Android 的 `generateBundledModsResource` 任务将 active profile 选中的 22 个可加载模组描述符汇总为 `assets/modvoxel/bundled-mods.json`。资源目录约定、读取契约与严格格式校验规则见 [`resources.md`](resources.md)。

## 各模块测试套件

| 模块 | 关注点 |
| --- | --- |
| `api`（37） | 资源位置、资源管理器缓存/来源/关闭、`RuntimeVersion` 严格读取、版本约束、注册表、标签、描述符、事件、`ContentProfile`/`ContentOwnership`、声音/内容契约、ItemStack 数据组件/补丁/规范化二进制编解码 |
| `loader`（14） | 发现、描述符解析、依赖解析、类加载器共享/隔离、模组资源聚合、生命周期、日志记录 |
| `engine`（56） | 区块/世界、物理/碰撞、实体/AI/战斗与状态效果（`CombatAndEffectsTest`）、经验曲线/经验球/附魔/酿造与药水（`ProgressionRuntimeTest`）、自然生成/繁殖、流体模拟与流动、游泳速度、液体中放置、坠落伤害 `FallDamage`、`Consumables`/`RespawnPoints`、`RedstoneEngine` 功率/队列/元件契约、合成/战利品、方块实体/动作、附魔台/酿造台/`WorkstationMenu`/`MenuSession`、载具/驯服/交易/袭击运行时（`TradeAndRaidEngineTest`）、16 条游戏规则与 MVXW v4 存储 |
| `render-api`（2） | 渲染契约、着色器源/阶段、表面/管线 |
| `app`（6） | `GameRuntime` 启动/加载/存档往返、运行时 profile 与 ownership 校验、水扩散/下落测试、命令入口 |
| `tools`（2） | 命令行选项解析与加载器启动基准 |
| `mods:kit`（7） | 共享形状/碰撞提供器、声明式形状表、`ResourceTsv`、内容迁移与创作辅助类 |
| `mods:base`（32） | 按依赖顺序初始化全部 22 个可加载模组的共享 `testFixtures` 测试工具（`BaseTestHarness`）；核心/占位内容、资源数据表、`WaterFluidTest`（6 项：流动/下落/已加载区块恢复/游泳速度）、`RedstoneSystemTest`（7 项：线路/元件/循环/活塞/漏斗/发射器与反馈有界）、`BaseMobSystemTest`（4 项：刷怪蛋/敌对 AI/被动繁殖逃跑/水生与自然生成）、跨模组一致性、存档往返与性能工具 |
| `mods:deepfreeze`（9） | Deep Freeze 内容与资源表、Frostbite 玩法、冻结方块/特性、冰洞/冰柱/冰裂缝与唱片机播放列表行为测试 |
| `mods:biomes`（15） | 主世界群系数据、气候群系源、群系选择、自然特征（洞穴/峡谷/湖泊/河流/植被/冰刺）、`NaturalVegetationPlacementTest` 覆盖自然植被放置与树冠隔离、13 个原创结构模板与容器/实体/战利品、3 维度传送门与 MVXG v1 往返、下界/末地专用群系源与地形生成器（熔岩海/顶棚/主岛/外岛/黑曜石柱/返回传送门/紫颂植物）、下界要塞/堡垒残骸/末地城与船/海底神殿/神庙/废弃传送门放置 |
| 其余 19 个主题包（各 1） | `color`、`copper`、`wood`、`stone`、`deepslate`、`tuff`、`dripstone`、`nether_stone`、`sandstone`、`ocean_blocks`、`end_blocks`、`amethyst`、`sculk`、`earth`、`minerals`、`equipment`、`farming`、`flora`、`workstations` 的注册、数据表、归属与关键行为测试 |
| `client-core`（177） | 资源管理器、严格 JSON/TSV 解析、UTF-8 音视频/视觉/UI 资源、网格/图集/粒子、玩家身体/消耗品/坠落/复活点（`PlayerBodySurvivalTest`）、目标选取、文本/输入法、UI 屏幕/布局与文本遮挡（`UiOverlayOcclusionTest` 4 项）、工作站容器模型/界面与切石选项（`WorkstationContainerUiTest` 2 项）、交易界面模型与视图（`TradeUiTest` 2 项）、HUD 状态（`HudStateTest`）、植物整格与低矮模型回归（`PlantBlockVisualTest` 2 项）、水下全屏色调/天空淡出（`UnderwaterOverlayTest`）、水下滞回与平滑退出（`UnderwaterStateTrackerTest`）、流动水网格自动重建（`ChunkRendererFluidUpdateTest`）、水体岸线/提交顺序/着色器背面剔除契约、红石状态视觉（`RedstoneBlockVisualTest`）、音频运行时 |
| `desktop`（22） | 选项/资源化默认值、设置、输入/IME 映射、着色器资源、尺寸调整契约、音频集成 |
| `network`（31） | 协议 v2 编解码/指纹/数据包表（`0x00..0x47`）、服务端默认资源、专用服务器/客户端集成、流体级别/下落状态广播、水中放置、`UseItem`/`UseBlock`/`RespawnPoint`/`THROW`、`keepInventory`、权威坠落伤害、工作站菜单/`ContainerDrag`/`ContainerDrop`/`ContainerSelect`/`ContainerEnchant`/`ContainerSwapHotbar`、容器交互（`ContainerIntegrationTest` 采用修订号敏感断言顺序，避免炉子燃料消耗推进修订号造成的陈旧点击）、实体交互/骑乘/商人交易/袭击同步（`MerchantAndRaidIntegrationTest` 2 项）、经验/效果/附魔候选同步、`WireSlot` 数据组件、生物同步、`MVPL` v6 持久化；`ProgressionIntegrationTest`（3 项）覆盖附魔扣经验、跨重启经验/效果持久化与经验球/药水/丢弃 |
| `android`（30） | bundled 模组资源与 profile 校验、模组打包、`PlayerStateStore` v2、玩家/游戏状态（`AndroidPlayerTest` 6 项）、HUD 饥饿/护甲（实现含经验条）、共享工作站容器界面与交易界面入口、GLES 资源/设备/表面、视口度量、音频、文本输入 |

以音频为重点的测试命令与计数见 [`audio.md`](audio.md)。UI、渲染器、玩法、网络与 Android 验证证据位于各自文档中。模组行为测试保留在其所属模块中；需要完整内置注册表测试替身的模块依赖 `:mods:base` 的 `testFixtures` 变体，无需复制模组初始化顺序。

## 证据位置

- 最终干净构建、资源校验、内容包/归属/版本校验、APK、工具演示与信息导出、音频自检与第四波机制/UI/水体回归冒烟：`.work/round4-final/`

- 各专题验证与截图：按 [`android.md`](android.md)、[`renderer.md`](renderer.md)、[`ui.md`](ui.md)、[`audio.md`](audio.md) 与 [`resources.md`](resources.md) 中的当前证据路径。

## 基准测试工具

- `EnginePerformanceTest`（位于 `mods:base`）— 覆盖所有已注册类型的实体刻、碰撞、方块/形状查询、配方/烹饪/切石机/战利品查询、事件分发、流体盆地以及进程内启动。
- `ChunkGenerationPerformanceTest` — 完整 169 区块预热后，以 5 轮独立世界的线程 CPU 时间中位数测量完整网格平均耗时（本次 `5.9172 ms/chunk`、`minStableWindowMsPerChunk=2.9297`、`medianBytesPerChunk=72802.6`）及 `snapshotLoadedChunk` 复制（`0.0279 ms`、`23,976.9 B`），并保留 20 ms/chunk 与分配上限约束。
- `RandomTickPerformanceTest` — 生成地形上的随机刻以及密集作物生长压力测试；满载压力循环采用线程 CPU 时间（本次 `9.3750 ms/tick`、`5,458.7 B/tick`）、生成地形循环保留墙钟断言（`0.0398 ms/tick`、`518.7 B/tick`），均取 5 轮中位数。
- `StartupPerformanceTest`（`tools`）— 覆盖所有 22 个可加载内置模组 jar 的冷/热加载器启动。
- `AudioPerformanceTest` / `AndroidAudioPerformanceTest` — 玩法音频入队开销与内存分配；Android 低内存音频配置默认值。
- 桌面 `--benchmark` 运行与 Android `modvoxel.benchmark*` 额外参数产生帧/阶段/内存分配摘要；参见 [`renderer.md`](renderer.md)、[`audio.md`](audio.md) 和 [`android.md`](android.md)。

## 验证政策

- 最终干净构建的计数记录在上方最终验证结果中；更改构建或测试配置时请重新运行完整干净构建，开发过程中使用聚焦模块测试。
- 保持 Android lint 零错误，并明确记录警告。当前已验证的 Android lint 为 0 错误 / 7 警告；干净调试 APK 与未签名发布 APK 的大小/哈希列于上方验证结果中。
- 当前合并内容计数与路径覆盖率的规范来源为 [`content-parity-26.4.1.md`](content-parity-26.4.1.md)；完整主题目录、21 包迁移工作集、缺口与归属规则见 [`content-themes.md`](content-themes.md)。

## 当前限制

- 26.4.1 内容目标以 `migration` profile 交付：22 个可加载包全部加载并通过结构与归属校验，但 `mods:base` 与 21 个主题包仍为 `partial`；原创经验/附魔/酿造/进度/规则/命令运行时已实现，但完整官方结构模板/结构集/进度/药水/伤害类型/游戏规则/命令等数据缺口及路径覆盖率见 [`content-themes.md`](content-themes.md) 与 [`content-parity-26.4.1.md`](content-parity-26.4.1.md)。
- Android 桌面/模拟器冒烟覆盖加载、GLES 渲染、UI/触摸与共享文本字段；完整软键盘告示牌编辑会话、实体设备以及强制同进程 EGL 上下文丢失仍只在公共代码/单元测试层覆盖，Android 设置界面未在模拟器上完整演练。GLES 运行期当前环境缺 EGL 库，本轮 GLES 地形/水体着色器语法由 `glslangValidator` 校验，OpenGL/Vulkan 运行截图已核验。详见 [`android.md`](android.md)、[`renderer.md`](renderer.md) 与 [`text-input.md`](text-input.md)。
- 网络为原创协议 2（无加密/账户，内容仅以指纹校验）；桌面/Android 渲染器不接入网络，部分系统主题行为与跨平台外设/全屏路径仍属后续实现。详见 [`network.md`](network.md)、[`renderer.md`](renderer.md) 与 [`gaps.md`](gaps.md)。
