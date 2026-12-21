# 更新日志

ModVoxel 的所有重要变更都记录在此文件中。

该格式基于 [Keep a Changelog](https://keepachangelog.com/en/1.1.0/)，并且项目
遵循 [Semantic Versioning 2.0.0](https://semver.org/spec/v2.0.0.html)。规范版本
与发布流程记录在 [`docs/versioning.md`](docs/versioning.md)。

## [未发布]

### 新增

- **独立开发、模组优先的运行时** — Java 25 多模块基础（`api`、`loader`、`engine`、
  `render-api`、`app`、`tools`），包含经过校验的资源位置、类型化注册表/标签、事件
  总线、模组描述符、依赖解析、隔离的模组类加载器、确定性
  模拟、区块存储、世界生成、物理、合成、战利品以及 MVXW v1 存档格式。
- **渲染器后端** — 共享渲染契约以及桌面 OpenGL 3.3、OpenGL ES 3.0 与 Vulkan
  后端，支持语义图集、贪心/异步区块网格构建、粒子、天空与选择
  渲染、实时调整尺寸以及后端冒烟捕获。
- **共享客户端体验** — 平台无关的用户界面框架、本地化屏幕与图标、
  Unicode 文本/已安装字体渲染、输入法与告示牌编辑、动画液体视觉效果以及
  水/熔岩渲染，另有程序化音频合成与低内存 Android 音频默认配置。
- **Android 客户端** — OpenGL ES 3.0 客户端，采用共享用户界面/图集/玩家栈、预加载与
  内置模组、程序化 `AudioTrack` 输出、Android 文本输入与告示牌编辑器、世界/玩家
  持久化、直接进行 SurfaceView 缓冲区缩放的画质预设以及模拟器证据。
- **网络协议 v1** — 独立开发的专用服务器与客户端（`modvoxel:main` 版本 1）
  支持内容指纹、权威容器、实体同步、物品栏/装备/生存
  流程、玩家持久化以及协议/安全限制。
- **模块化内容** — 共享的 `mods:kit` 创作工具包与 23 包内容架构（CORE `mods:base`、
  LIBRARY `mods:kit`、21 个内容家族主题包），通过公共 API 提供方块、物品、配方、战利品表、
  生物群系、维度、流体、实体、状态效果与玩法行为；完整主题目录与缺口见
  [`docs/content-themes.md`](docs/content-themes.md)，当前内容计数与对齐覆盖率以
  [`docs/content-parity-26.4.1.md`](docs/content-parity-26.4.1.md) 为规范来源。
- **主题内容家族迁移工作集** — 21 个内容家族包（`color`、`copper`、`wood`、`stone`、
  `deepslate`、`tuff`、`dripstone`、`nether_stone`、`sandstone`、`ocean_blocks`、
  `end_blocks`、`amethyst`、`sculk`、`earth`、`minerals`、`equipment`、`farming`、
  `flora`、`workstations`、`biomes`、`deepfreeze`）全部以 `status: partial` 迁移，
  共 22 个可加载模组描述符；`mods:base` 为 `partial`、`mods:kit` 为 `complete`。
  最终注册表含 1314 个方块、1691 个物品、
  1079 个配方（+95）、1209 个战利品表（+3）、69 个生物群系、52 个方块实体类型、
  164 个实体类型、42 个状态效果、44 个附魔、2051 个声音事件、129 个粒子类型、
  27 个菜单、1 个维度与 2 个流体；43 个官方附魔保留在 base 共享占位中。未建包玩法与
  系统主题保留在完整目录与缺口清单中。
- **23 包清单、目标 profile 与机器归属表** — 新增 `content/packs/*.json`（23 个包清单）、
  `content/targets/26.4.1.json`（`status: migration`）、`content/ownership/26.4.1.tsv`
  （2997 条官方路径：block 1311、item 1686；theme 2398 = block 1153 + item 1245；
  placeholder 599 = block 158 + item 441，owner `modvoxel.base`）与
  `content/ownership` 校验目标架构；实现 `verifyThemeOwnership`、`verifyContentPacks`、
  `verifyVersionMetadata` 对包状态、目标 migration/complete 选择规则、版本 pin、描述符、
  依赖环与归属表的校验；API `ContentProfile`/`ContentOwnership`、app `RuntimeBootstrap`
  与 Android `BundledMods` 接入运行期 profile 与归属校验。
- **最终集成验证** — `./gradlew clean build verifyContentPacks verifyThemeOwnership
  verifyVersionMetadata --console=plain` 通过：344 个可执行任务（333 executed、
  11 up-to-date）、381 项测试（0 失败 / 0 错误 / 0 跳过）、33/33 个模块资源校验通过，
  Android lint 0 错误 / 7 警告；最终 clean debug APK 2,072,718 B（SHA-256
  `29a50f43fb094c1e8b278cc5204197a633ee095f82000be97a50eaa45c1d1808`），未签名 release APK
  1,414,175 B（SHA-256 `4b2392ec20a7263c3f510b76f7c77f16967e286b5a627575ecf263095465a348`）；
  APK 资源 134 条/587,499 B；资源统计为 main 162 文件/465,344 B、test 1 文件/11 B、
  合计 163/465,355 B，模组资源 95/137,936 B；`:tools:run` 演示 22 模组与 1314/1691/1079
  注册表并完成存档往返，`--audio-test` 输出 `AUDIO-TEST OK`，OpenGL/Vulkan 3 帧、设置界面 5 帧
  与水视图 30 帧冒烟通过；证据位于 `.work/liquid-final-verify/`。
- **代码组织** — 为公共包提供包文档与 `package-info.java`；
  拆分加载器/应用/工具/命令行职责；共享内容校验辅助类；清理死代码
  与重复辅助函数；补充模块边界与架构文档。
- **版本管理、仓库规范与协作** — `.gitattributes`、`.editorconfig`、扩展的
  `.gitignore`、pre-commit 与 commit-msg 钩子及 POSIX shell 和 Windows 安装脚本、
  贡献指南/安全政策/行为准则、issue/PR 模板、CODEOWNERS、Dependabot
  配置、SemVer/发布政策、`modvoxel.version`/`modvoxel.versionCode` 版本源、
  `verifyVersionMetadata` 静态内置模组版本校验以及 Keep a Changelog 记录。
- **验证** — 完整 JVM 测试套件、聚焦模块/基准测试套件、Android 单元测试与
  lint、桌面后端冒烟捕获以及无头内置内容演示；详细信息和证据
  位置维护在 [`docs/testing.md`](docs/testing.md)。

### 变更

- **依赖与构建工具升级** — Gson 升级至 2.15.0，并由根版本目录统一管理；Gradle Wrapper
  升级至 9.9.4。
- **GitHub Actions 分组升级合并** — `actions/checkout`、`actions/setup-java`、
  `android-actions/setup-android`、`gradle/actions/setup-gradle` 与
  `actions/upload-artifact` 的新大版本已完成分组升级合并。
- **Dependabot 分组与 JUnit 策略** — Gradle 与 GitHub Actions 依赖按次要/补丁版本、
  主版本分别分组；暂缓 JUnit 6 主版本更新，保留 JUnit 5 的次版本与补丁更新。

### 修复

- **UI 提示框/Toast 文本遮挡与布局** — `UiCanvas`/`UiPainter` 支持多区域物理像素文本遮挡，
  `TextRenderer` 按遮挡矩形分割剔除字形；`UiOverlayPainter`/`UiHostPainter`/`UiOverlayComposer`
  统一 Toast/提示框布局与遮挡，提示框与 Toast 背景使用不透明主题底色，修正长文本换行、裁剪与
  视口边界；`UiOverlayOcclusionTest` 覆盖前景文本保留、底层文本排除、HUD 路径、背景不透明度与
  长文本边界；专项截图 `.work/ui-tooltip-fix/recipe-tooltip-hover.png` 已核验。
- **液体流动与服务端同步** — `FluidSimulation` 订阅 `ChunkLoadedEvent` 恢复已加载/生成区块流体模拟；
  `WorldScheduledTicks` 使用已加载状态查询，防止区块生成；待处理状态按世界存入 `WeakHashMap` 并在
  队列为空时移除；非流体变化不创建 pending 或邻接扫描。`ServerLifecycle` 订阅
  `BlockStateChangedEvent`（`LOWEST`）广播流体级别/下落/反应状态，`DedicatedServer.setBlock` 统一经
  状态事件广播。水保持 flowDistance 7/tickDelay 5/源级 8/无限源，熔岩保持 flowDistance 3/tickDelay 30/
  非无限源，水/熔岩反应保持。`GameRuntimeTest`、`WaterFluidTest`（6 项）、`LiquidPlacementTest`（2 项）
  与网络流体广播测试覆盖。
- **游泳速度** — 水 `swimUpAcceleration 0.045`、`swimDownAcceleration 0.02`，终端速度约为上浮 3.75、
  静止下沉 -0.75、下潜 -2.75 格/秒；熔岩 `swimUpAcceleration 0.06`、上浮约 1.08 格/秒；明显慢于陆地
  跳跃约 8.4 格/秒；`EntityPhysics`/`FluidPhysicsSupport`、`BaseFluidContent` 与测试内容配置同步。
- **水中放置** — `BlockActions.canReplaceForPlacement` 将可替换方块与液体统一视为可放置目标，
  `tryPlace` 在放置事件前后二次检查；`BlockEditService.handlePlaceEdit` 使用同一判定并拒绝液体/可替换
  方块作为支撑，客户端与服务端一致；`TargetingTest`、`LiquidPlacementTest` 与网络集成测试覆盖。
- **水下遮罩与流动水网格** — `HudMeshSink.fullScreen` 以裁剪空间全屏四边形绘制水下色调，
  `HudSceneMeshBuilder` 移除内缩边缘色带，使用单一全屏水下色调并让天空随浸没强度平滑淡出；
  `UnderwaterStateTracker` 使用进入阈值 0.25、离开滞回 0.125 与逐帧步进 0.125 平滑退出，
  `SceneRenderer` 连续混合清屏/雾/色调。流动水网格使用引擎 `FluidState` 高度/下落，`ChunkRenderer`
  订阅 `BlockStateChangeFastEvent` 自动重建所属及边界相邻区块；`UnderwaterOverlayTest`、
  `UnderwaterStateTrackerTest`、`SceneRendererResizeTest`、`ChunkRendererFluidUpdateTest` 与
  `ChunkMesherTest` 等覆盖。
- **液体水面视角与选中轮廓提交顺序** — `SceneRenderer` 将选中轮廓/裂纹提交移至不透明地形/实体
  之后、半透明水体之前；GL/GLES/Vulkan `terrain.frag` 在非水下视角按 `gl_FrontFacing` 丢弃
  水面背面、水下视角保留内侧面；Vulkan SPIR-V 已重建；`ChunkMesherTest`、`SceneRendererResizeTest`、
  `WaterShaderContractTest` 与 `WaterShaderResourcesTest` 覆盖岸线 culling/侧壁、提交顺序与背面
  剔除契约；GLES 运行期当前环境缺 EGL 库，GLES 着色器语法由 `glslangValidator` 校验。
