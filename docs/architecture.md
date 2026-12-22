# ModVoxel 架构

本文档描述横切架构：模块边界、扩展点、
平台适配器与构建约定。功能级细节位于下面链接的
主题文档中；内容主题边界、更新来源、归属规则与目标版本 profile 见
[`content-themes.md`](content-themes.md)，当前内容计数与路径覆盖率仅记录在
[`content-parity-26.4.1.md`](content-parity-26.4.1.md)。

## 模块边界与依赖策略

每个 Gradle 模块都位于 `modules/` 下；项目路径由 `settings.gradle.kts` 映射。
`build-logic/` 提供共享约定插件：

- `modvoxel.java-conventions` — 为 Java 模块提供 Java 25 工具链、编译器参数、UTF-8 与
  JUnit/测试日志默认配置。
- `modvoxel.test-conventions` — 为在本地保留平台专用编译器配置的模块（例如 Android）
  提供共享 JUnit/测试日志/`modvoxel.workDir` 设置。
- `modvoxel.bundled-mods` — 内置内容包项目与目标版本 profile 的单一事实来源，负责
  `prepareRunMods`、运行模组目录以及为 `app`、`desktop`、`network` 和 `tools` 提供
  测试期 `modvoxel.modJars`/`modvoxel.baseJar` 属性。内置包集合由 active profile 选中；
  当前 23 包迁移 profile 含 `base`、`kit` 与 21 个 `partial` 内容家族包，共 22 个可加载
  模组描述符；`complete` 目标规则仅选择完整主题包，状态与缺口以
  [`content-themes.md`](content-themes.md) 为准。

依赖策略：

- `api`、`engine`、`loader`、`render-api` 是平台无关基础；`engine` 与核心
  运行时只包含内容*类型*与机制，绝不包含原版标识符或素材。
- `client-core` 包含平台无关的客户端逻辑，仅依赖 `api`、`engine` 和
  `render-api`；`app` 仅作为客户端运行时测试使用的测试依赖。平台宿主
  （`desktop`、`android`）显式依赖 `client-core`、`app` 和 `render-api`。
- 内置内容按 [`content-themes.md`](content-themes.md) 的三层维度组织：核心/共享层
  （CORE `mods:base`、LIBRARY `mods:kit`）、内容层（`content-family` 内容家族与
  `gameplay-theme` 更新/玩法主题）、系统主题层（`system-theme`）。当前 21 个内容家族
  包（`mods:color`、`mods:copper`、`mods:wood`、`mods:stone`、`mods:deepslate`、
  `mods:tuff`、`mods:dripstone`、`mods:nether_stone`、`mods:sandstone`、
  `mods:ocean_blocks`、`mods:end_blocks`、`mods:amethyst`、`mods:sculk`、
  `mods:earth`、`mods:minerals`、`mods:equipment`、`mods:farming`、`mods:flora`、
  `mods:workstations`、`mods:biomes`、`mods:deepfreeze`）全部为 `status: partial`，
  组成当前迁移工作集；`mods:base` 为 `partial`、`mods:kit` 为 `complete`。这 21 个包
  不等同于完整主题集合，各主题范围、缺口、归属与依赖以该文档为唯一来源。
- `mods:kit` 是共享内容创作代码库，以共享库形式供内容模组使用。内容包针对 `api` 和
  `mods:kit` 编译（在使用引擎事件/世界契约时再加上 `engine`）。加载顺序与运行时模组
  依赖在各模块的 `modvoxel.mod.json` 中显式声明，无需从 Gradle 编译
  依赖推断。`ModClassLoader` 共享 `dev.modvoxel.api.*`、`dev.modvoxel.engine.*` 和
  `dev.modvoxel.mods.kit.*`。`mods:base` 保持 starter、核心公共注册基线与官方 Parity
  占位数据表的核心角色，不拆出 parity 主题模块。
- `desktop` 直接针对 `mods:kit` 编译以查询内容 ID；`app`、`network`、`tools`
  和 `android` 将 `mods:kit` 保留在运行类路径上，供已加载/预加载模组使用，而不将其视为
  编译依赖。
- `app`/`network`/`tools`/`desktop` 通过共享的 `modvoxel.bundled-mods` 约定，按
  active profile 暂存构建好的内置可加载包 jar；Android 将 active profile 选中的模组实现
  与描述符打包为普通依赖，并通过 `BundledMods`/`ModSource.preloaded` 提供。

## 内容主题、目标版本 profile 与归属

- 内容目录按 [`content-themes.md`](content-themes.md) 定义的三层维度组织：核心/共享层
  （`core`、`library`）、内容层（`content-family`、`gameplay-theme`）、系统主题层
  （`system-theme`）。版本更新来源使用 `originUpdates` 多值元数据；`content/packs` 声明
  `kind`（`CORE`/`LIBRARY`/`THEME`）、`status`（`complete`/`partial`/`placeholder`）、
  `contentScopes`、`requires`、`libraries`、`originUpdates` 与 `gameVersions`；完整目录
  category 由 [`content-themes.md`](content-themes.md) 分类维护。
- 当前 `content/targets/26.4.1.json` 的 `status` 为 `migration`，与 `content/packs/*.json`
  构成 23 个包的迁移工作集（`base: partial`、`kit: complete`、21 个内容家族包全部
  `partial`）。`ContentPackCatalogLoader` 已实现目标状态规则：`complete` 目标仅允许选择
  `complete` 主题并必须覆盖全部 `complete` 主题；`migration` 目标必须选择全部非
  `placeholder` 主题并排除 `placeholder` 主题。当前 23 包清单是迁移工作集，不构成完整
  26.4.1 主题交付；主题缺口以 [`content-themes.md`](content-themes.md) 为准。
- 每个包在 `content/packs/<id>.json` 中声明 `kind`、`status`、版本、摘要、
  `contentScopes`、`requires`、`libraries`、`originUpdates` 与 `gameVersions`；可加载包
  版本权威来自 `modvoxel.mod.json`，`modvoxel.kit` 的独立版本来自 library manifest。
  `content/targets/<version>.json` 精确固定所选包版本 pin 并声明 `status`、目标游戏版本
  与产品版本；`26.4.1` 为当前目标，未来 `27.x` 通过新增目标 profile 选择完整包集合，
  不按版本复制内容。
- `content/ownership/26.4.1.tsv` 是活动目标的逐路径归属机器事实表，共 2997 条官方路径：
  block 1311、item 1686；其中主题归属 2398 条（block 1153、item 1245），核心占位 599 条
  （block 158、item 441，owner `modvoxel.base`）。`modvoxel.base:data/parity/*.tsv`
  保存未迁移官方路径占位表；43 个官方附魔保留在 `mods:base` 共享占位中，`equipment`
  另有自定义 `sure_grip`。主题完整后按 ownership 行原子切换 owner/status 并移除核心占位；
  `verifyThemeOwnership` 校验表结构、唯一性、owner/status、选中关系与 1311/1686 路径计数。
  所有注册类型的归属规则详见 [`content-themes.md`](content-themes.md) 第 4 节。
- 构建校验 `verifyContentPacks`（依赖 `verifyThemeOwnership`）与 `verifyVersionMetadata`
  读取 `content/packs`、目标 profile 与 ownership，检查字段白名单、模块/描述符、版本 pin、
  依赖/库闭包、依赖环与归属一致性；`GenerateContentProfileResourceTask` 生成
  `modvoxel/content/profile.json` 供 `ContentProfile`、`app` 与 `android` 读取。
  `ContentProfile`/`ContentOwnership`、app `RuntimeBootstrap` 与 Android `BundledMods`
  在运行期校验 profile、已加载模组与注册表归属一致。当前目标清单没有独立 `runtime`
  兼容范围字段，`validateResources` 覆盖 33 个模块。
- `mods:kit` 作为共享库参与 profile 与版本约束，但不进入 `ModLoader` 模组源列表；
  Android 保持 `mods:kit` 为运行类路径依赖与共享类加载器包。
- 内容包通过公共 API 完成注册，统一经由冻结后的 `GameRegistry` 暴露；每个实际
  `ResourceLocation` 只有一个注册所有者，官方 canonical path 由 ownership 表唯一归属。
  归属规则、原子迁移与完整性验收标准见 [`content-themes.md`](content-themes.md)。
- 产品版本保持 `0.1.0` 开发阶段，Android `versionName` 与运行时 `version` 以
  `gradle.properties` 为单一来源。`ContentPackCatalogLoader` 支持内容包独立 SemVer
  （包清单、`modvoxel.mod.json` 与目标 pin 三者一致）并与产品版本分离；Gradle 项目版本
  继续与产品版本 `0.1.0` 一致，`verifyVersionMetadata` 校验版本元数据与目标 pin 一致。

## 模组平台与内容管线

- 公共契约位于增量的 `api` 包（`dev.modvoxel.api.*`）：`modvoxel.mod.json`
  模式版本 1（`ModDescriptor.CURRENT_SCHEMA_VERSION`）、语义化依赖约束、类型化
  `Registries`/`RegistryAccess`/标签、事件总线、模组初始化器/上下文/日志契约以及声音/
  内容描述符。
- 注册表在模组初始化期间可变，并在全部初始化器成功后由加载器冻结。
  `DirectoryModLocator`/`ModSource` 发现 jar、解包目录与预加载源；依赖
  解析确定初始化顺序；`ModLogFactory` 提供加载器与逐模组日志记录器。
- 内容由 `mods:base` 核心基线与 active profile 中的 21 个 `partial` 内容家族包通过公共 API
  注册；当前 `migration` profile 含 22 个可加载模组描述符，状态与缺口见
  [`content-themes.md`](content-themes.md)。最终注册表含 blocks 1314、items 1691、
  recipes 1079、loot 1224、biomes 69、BE 56、entities 164、effects 42、enchantments 44、
  sounds 2051、particles 129、menus 27、dimensions 3、fluids 2；方块、物品、配方、战利品表、
  生物群系、实体、状态效果、附魔、菜单、粒子与声音事件通过数据/API 类型描述。
- 引擎提供确定性经验曲线与经验球、进度/玩家进度、16 条类型化游戏规则与时间/天气状态、
  48 个药水定义/状态效果、44 个附魔与 `EnchantmentRuntime`、附魔台/5 槽 `BrewingStandBlockEntity`、
  铁砧/砂轮/锻造规则、交易/袭击/载具/驯服运行时、28 条服务端命令的 `CommandDispatcher`（权限/别名/补全），以及
  `BinaryWorldStorage` 的 MVXW v4（含时间/天气/16 条规则、实体/骑乘/容器与袭击状态）与 `WorldGroup` 的 MVXG v1 清单。
- 世界生成是由维度/生物群系内容驱动的有序 `WorldGenStage` 管线（默认包括
  `TerrainStage`、`SurfaceStage`、`DecorationStage`）。模组可以订阅区块
  生成以及方块/状态/刻事件。
- 通用流体通过 `Registries.FLUID` 中的 `Fluid`/`FluidSettings` 描述，并由
  `FluidSimulation`/`FluidPhysics`/`FluidInteractions` 模拟；参见 [`gameplay.md`](gameplay.md)。
- 当前合并内容计数、路径匹配覆盖率与分族表格维护在
  [`content-parity-26.4.1.md`](content-parity-26.4.1.md)；完整主题目录、实现状态、来源、
  缺口、占位迁移与归属规则以 [`content-themes.md`](content-themes.md) 为唯一来源。

## 客户端、渲染、用户界面与音频架构

- `render-api` 拥有后端无关的渲染契约：设备、表面/帧、管线、网格、
  纹理、相机/视锥体与着色器源。`client-core` 拥有语义图集、
  属性驱动的方块视觉、贪心/异步区块网格构建、粒子系统、目标选取、Unicode
  文本管线、共享用户界面框架以及平台无关音频运行时。
- `client-core` 通过 `LiquidAppearance`、`LiquidMaterialTable`、`LiquidAtlas`/`LiquidAnimation`、
  `LiquidViewState` 和 `LiquidAnimationClock` 从 `FluidSettings` 派生液体视觉效果；
  后端实现消费描述符并复用共享内容
  逻辑。参见 [`renderer.md`](renderer.md)。
- 桌面端（`desktop`）使用 GLFW/LWJGL 承载 OpenGL 3.3、GLES 3.0 与 Vulkan 后端以及 Java Sound；
  其会话分解为共享 `SessionContext` 的渲染线程协作者
  （`WorldManager`、`UiSession`、`ScreenRouter`、`InputRouter`、`SignEditorController`、
  `AudioController`、`FrameRenderer`、`AmbientEffects`、`CursorManager`、基准/尺寸调整辅助类），
  位于 `ClientSession` 门面之后，并通过共享 `LocalCommandService` 执行本地命令、进度奖励与
  `ChatModel` 命令桥；参见 [`desktop.md`](desktop.md)。
- Android（`android`）承载 GLES 3.0 客户端，包含 `AudioTrack`、共享 UI/图集/液体/玩家
  代码（含经验条、附魔台/酿造台容器界面与本地命令桥）以及预加载的内置/运行时模组。参见 [`android.md`](android.md)。
- 共享 `client-core/ui` 框架提供持久化的 `UiHost` 栈、主题/布局/
  视口系统、本地化表、界面（含附魔候选/酿造进度与经验 HUD）、扩展注册表与模组 UI 钩子；当前 UI API 版本为 `1.0`，
  主题 JSON schema 为 `modvoxel-ui-theme/1`；参见
  [`ui.md`](ui.md)。Unicode 文本/输入法所有权在各平台间共享；参见
  [`text-input.md`](text-input.md)。
- `api.sound` 定义面向模组的声音契约；`client-core/audio` 实现桌面端与 Android 共享的
  确定性程序化合成、混音与事件路由；参见
  [`audio.md`](audio.md)。

## 网络与专用服务器

`network` 实现原创网络协议 `modvoxel:main` 版本 2（数据包 `0x00..0x47`），支持内容指纹登录、
权威物品栏/装备/生存与容器处理（含附魔台/酿造台）、实体交互/骑乘/交易/袭击同步、
命令目录/反馈/补全/权限与访问控制、16 条规则与时间/天气/进度/经验/状态效果同步、
玩家 `MVPL` v6 附属文件持久化以及区块/玩家/聊天/保活流程。参见 [`network.md`](network.md)。

## 性能与质量架构

共享热路径使用原始类型数组、缓存表与事件过滤：过滤/复用的随机
刻、不可变区块快照、原始类型流体待处理队列、可复用刻缓冲区、缓存的
事件监听器存在性、无分配实体/流体采样以及带索引的配方/战利品查询。
`client-core`/`render-api` 结合贪心网格构建、有界异步区块调度、池化暂存
缓冲区、缓存快照、单拷贝自有网格数据与原始纹理/网格上传。桌面端增加
基准/垂直同步控制；Android 增加画质预设、自适应画质、加载画面后的后台初始化
以及启动扩展。基准测试工具与验证命令列于
[`testing.md`](testing.md)，详细表格见
[`gameplay.md`](gameplay.md)、[`renderer.md`](renderer.md)、[`audio.md`](audio.md) 和
[`android.md`](android.md)。

## 构建与资源约定

- 共享 Gradle 行为位于 `build-logic/modvoxel-conventions`；模块构建脚本应用
  约定插件，避免重复编写工具链、测试日志或内置模组暂存逻辑。
- 客户端、桌面与 Android 的共享运行时资源统一位于各模块的
  `src/main/resources/modvoxel/<path>`，通过逻辑命名空间键 `modvoxel:<path>` 读取；
  模组资源位于自身 JAR 或分解目录的 `<modId>/<path>`。只读访问统一经由
  `ResourceManager`/`ClasspathResourceManager`，核心入口为 `ClientResources`、
  模组入口为 `ModContext.resources()` 与 `ModLoadResult.resources()`；完整契约、
  来源覆盖顺序、校验规则与当前资源清单见 [`resources.md`](resources.md)。资源来源按
  核心类路径在前、模组依赖初始化顺序在后聚合，同一位置由靠后的来源覆盖；缺失、读取失败或
  非法 UTF-8 抛出携带 `namespace:path` 与来源的 `ResourceException`。
- Android 构建以 `generateBundledModsResource` 将 active profile 选中的 22 个可加载包根描述符
  汇总为 `assets/modvoxel/bundled-mods.json`（10,672 B），由 `BundledMods` 作为唯一的预加载
  描述符来源并结合 `ContentProfile` 校验；当前 26.4.1 迁移工作集包含 base 与 21 个 partial
  主题包，`complete` 目标规则仅选择完整主题包；`generateVersionResource` 生成
  `modvoxel/version.properties`（`0.1.0`），由 `RuntimeVersion` 通过统一
  `ClasspathResourceManager` 严格读取。
- 客户端用户界面本地化表位于
  `modules/client-core/src/main/resources/modvoxel/ui/names`（`zh_tokens.tsv`、`zh_whole.tsv`）和
  `modules/client-core/src/main/resources/modvoxel/ui/strings`（`en_us.tsv`、`zh_cn.tsv`），与
  `UiNameCatalog`/`UiStringCatalog` 匹配。
- 着色器资源使用类路径/资源键 `modvoxel:shaders/{gl,gles,vulkan}/...`：共享 GLES 3.0
  源文件位于 `modules/client-core/src/main/resources/modvoxel/shaders/gles`，并由
  `SyncGlesShadersTask` 复制到 Android 的 `assets/modvoxel/shaders/gles`；桌面 GL 与 Vulkan
  资源位于 `modules/desktop/src/main/resources/modvoxel/shaders/{gl,vulkan}`。Vulkan 源文件位于
  `modules/desktop/shaders/vulkan`，由编译脚本生成提交的 SPIR-V 资源。参见
  [`renderer.md`](renderer.md) 和 [`android.md`](android.md)。
- 验证任务 `./gradlew validateResources` 检查各模块的 `src/main/resources`、`src/test/resources`
  与 `src/testFixtures/resources` 下的可直接验证格式：JSON 严格语法、重复对象键与尾随内容、
  TSV 严格 UTF-8/列数/键唯一/空白与 BOM、PNG 签名、SVG 根元素与 XML 解析、SPIR-V 魔数与
  长度对齐；错误信息包含文件路径，并接入 `check` 与 `build`。UI、音频、桌面、网络、视觉与
  图标资源均在运行时继续执行自身的严格 JSON/TSV schema 与值域校验。规则细节、资源清单与
  测试命令见 [`resources.md`](resources.md)。
- 构建输出与启动/测试工作区位于各模块的 `build/` 以及被忽略的根目录
  `.work/` 下；模块本地 `.work/` 目录不属于该布局。
