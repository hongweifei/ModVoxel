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
  模拟、区块存储、世界生成、物理、合成、战利品以及 MVXW v3 存档格式（含数据组件、时间/天气与 16 条游戏规则）与 MVXG v1 世界组清单。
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
  1079 个配方（+95）、1214 个战利品表（+8）、69 个生物群系、52 个方块实体类型、
  164 个实体类型、42 个状态效果、44 个附魔、2051 个声音事件、129 个粒子类型、
  27 个菜单、3 个维度与 2 个流体；43 个官方附魔保留在 base 共享占位中。未建包玩法与
  系统主题保留在完整目录与缺口清单中。
- **23 包清单、目标 profile 与机器归属表** — 新增 `content/packs/*.json`（23 个包清单）、
  `content/targets/26.4.1.json`（`status: migration`）、`content/ownership/26.4.1.tsv`
  （2997 条官方路径：block 1311、item 1686；theme 2398 = block 1153 + item 1245；
  placeholder 599 = block 158 + item 441，owner `modvoxel.base`）与
  `content/ownership` 校验目标架构；实现 `verifyThemeOwnership`、`verifyContentPacks`、
  `verifyVersionMetadata` 对包状态、目标 migration/complete 选择规则、版本 pin、描述符、
  依赖环与归属表的校验；API `ContentProfile`/`ContentOwnership`、app `RuntimeBootstrap`
  与 Android `BundledMods` 接入运行期 profile 与归属校验。
- **第三波机制：经验、进度、规则、命令、附魔与酿造** — 新增确定性经验曲线（0-15 级 `2L+7`、
  16-30 级 `5L-38`、31+ 级 `9L-158`，上限 1,000,000）、`ExperienceOrbEntity`/`ExperienceOrbs`
  生成/合并/6 格磁吸/1.25 格拾取/剩余 6000 tick 消失、经验修补与 `BaseExperienceRuntime` 生物/熔炼经验；
  `Advancement`/`AdvancementManager`/`PlayerProgress` 父进度门控、条件累计/奖励/撤销/恢复校验与
  `modvoxel.base:data/advancements.tsv` 7 条原创进度；16 条类型化 `GameRules`（含 `doFireTick`/
  `mobGriefing`/`spawnRadius` 等，修改发布不可取消事件）与世界时间/天气状态；
  `CommandDispatcher`（引号/反斜杠分词、补全、权限 0–4、别名）与 28 条服务端命令（新增 `/experience`/`/xp`、
  `/advancement`、`/gamerule`、`/reload`、访问控制命令）及 18 条本地命令桥；`AccessLists` 持久化
  `ops.txt`/`banned-players.txt`/`whitelist.txt`/`whitelist-enabled.txt` 并登录强制执行。
  新增 `Potions` 48 个药水定义、29 种状态效果、`PotionService` 与 5 槽 `BrewingStandBlockEntity`
  （400 tick/瓶、`brew_time`/`brew_total` 持久化）、`EnchantmentRuntime` 附魔效果与 `enchantmentOffers`、
  附魔台候选/青金石/经验扣除、铁砧/砂轮/锻造/经验修补及 `WorkstationMenu` 附魔台/酿造台集成。
  `BinaryWorldStorage` 升级 MVXW v3（时间、天气、16 条游戏规则严格往返）；网络新增 `0x26 THROW`、
  `0x2F..0x3A`（命令目录/反馈/补全、规则/时间/进度/经验/效果快照、附魔选择/候选），服务端新增
  `ExperienceService`/`PotionService`/`CommandService`/访问控制，玩家 sidecar 升级 `MVPL` v5（进度/经验/效果，
  v4 及更旧版本拒绝）；UI/桌面/Android 接入附魔台候选、酿造进度、经验条/等级、进度 Toast/聊天与本地命令桥。
  测试新增 `ProgressionRuntimeTest`（4）、`ProgressionIntegrationTest`（3）并扩展引擎/网络测试套件。
- **最终集成验证** — `./gradlew clean build verifyContentPacks verifyThemeOwnership
  verifyVersionMetadata --console=plain` 通过：344 个可执行任务（333 executed、
  11 up-to-date）、441 项测试（0 失败 / 0 错误 / 0 跳过）、33/33 个模块资源校验通过，
  Android lint 0 错误 / 7 警告；最终 clean debug APK 2,341,561 B（SHA-256
  `14180b3c0f3cce434e263b9591701537c3b36cc3b38d97317f08e2769865a009`），未签名 release APK
  1,594,968 B（SHA-256 `744acc7e680d9bd2d3ed32d31bd65594e21fcf65e3e6e524cb6cea9aa9cc2db2`）；
  APK 资源 135 条/588,747 B；资源统计为 main 163 文件/466,592 B、test 1 文件/11 B、
  合计 164/466,603 B，模组资源 96/139,184 B（22 个内容包 95 文件/137,459 B，74 个 TSV）；
  `:tools:run` 演示 22 模组与 1314/1691/1079 注册表并完成存档往返，`--audio-test` 输出
  `AUDIO-TEST OK`，OpenGL/Vulkan 3 帧、设置界面 5 帧与水视图 30 帧（662 ms/205 meshes/88 chunks/
  177772 triangles/159 uploads/113 particles）冒烟通过；证据位于 `.work/mechanics-final-verify/`。
- **代码组织** — 为公共包提供包文档与 `package-info.java`；
  拆分加载器/应用/工具/命令行职责；共享内容校验辅助类；清理死代码
  与重复辅助函数；补充模块边界与架构文档。
- **版本管理、仓库规范与协作** — `.gitattributes`、`.editorconfig`、扩展的
  `.gitignore`、pre-commit 与 commit-msg 钩子及 POSIX shell 和 Windows 安装脚本、
  贡献指南/安全政策/行为准则、issue/PR 模板、CODEOWNERS、Dependabot
  配置、SemVer/发布政策、`modvoxel.version`/`modvoxel.versionCode` 版本源、
  `verifyVersionMetadata` 静态内置模组版本校验以及 Keep a Changelog 记录。
- **P0 生存闭环** — 新增共享 `FallDamage`（3 格阈值、`ceil(distance - 3)`、保护条件、事件/无敌帧与绕过护甲）、
  服务端权威消耗品（`UseItemRequest`/`UseItemResult` 与本地预测）、权威死亡掉落/`keepInventory`/重生、
  床与安全重生点（`RespawnPoints`）、权威落地/坠落伤害与 `UseBlockRequest`/`UseBlockResult`；
  协议 1 增加 `0x26..0x2A` 数据包与 `ClientMove` 的 `onGround`/`flying` 语义；玩家 sidecar 在第二波升级为
  `MVPL` 版本 3，并在第三波升级为版本 5（仅当前版本可读、无兼容迁移）；Android `PlayerStateStore` 升级为版本 2 并持久化生存与床重生点。
- **红石自动化** — 新增 `RedstoneEngine`（0..15 线路传播、弱/强充能、去重更新队列、计划刻、每刻 4096 预算、
  反馈环有界、区块加载重算与 `WorldTickEvent`）；`BaseRedstoneContent`/`RedstoneComponents` 实现红石线、
  火把、拉杆、中继器、比较器、红石灯、发射器/投掷器、漏斗、观察器、活塞、压力板、绊线、铁轨、门与阳光探测器；
  `RedstoneSystemTest`（7 项）与客户端 `RedstoneBlockVisualTest` 覆盖，剩余边界（音符盒、活塞推动实体、
  `moving_piston` 动画、矿车/漏斗矿车等）明确保留。
- **第二波机制与数据组件** — `ItemStack` 引入 `DataComponentType`/`DataComponentMap`/`DataComponentPatch`/
  `DataComponentCodec`/`DataComponents`：内置 `DAMAGE`、`CUSTOM_NAME`、`ENCHANTMENTS`、`POTION`、`MAP_ID`、
  `SIGN_TEXT`、`CONTAINER`、`CUSTOM_DATA`，支持不可变规范化映射、补丁后写覆盖、相等的堆叠判定、
  确定性二进制编解码与严格上限/未知/畸形拒绝；MVXW v2 与 `MVPL` v3 保存组件负载（第三波升级为 MVXW v3 与 `MVPL` v5）。
- **自然生成与生物运行时** — 新增 `SpawnRule`/`NaturalSpawner`/`AnimalBreeding` 与 `BaseMobRuntime`；
  15 个基础物种具备敌对/被动/水生/飞行 AI、繁殖/幼体、确定性掉落、刷怪蛋、目标/类型化数据持久化
  及 128 格网络同步；`BaseMobSystemTest`（4 项）与 `MobEntitySyncIntegrationTest` 覆盖。
- **结构、自然特征与维度** — 新增 `NaturalFeatureGenerator`（洞穴/峡谷/湖泊/河流/植被/冰刺）、
  `StructureTemplate`/`StructurePlacement`/`StructureGenerator`、`PortalLink`/`PortalBuilder`/`PortalService`、
  `WorldGroup`/`WorldGroupStorage`（`MVXG` v1）；`mods:biomes` 提供 5 个原创结构模板及战利品表、
  `modvoxel.base:nether`/`the_end` 维度与传送门链接；`mods:biomes` 测试增至 8 项。
- **服务端权威工作站菜单与协议** — 新增 `WorkstationType`/`MenuSlotRole`/`WorkstationMenu`/`MenuSession`，
  覆盖工作台、熔炉族、切石、砂轮、铁砧、锻造、织布、制图、制箭与讲台（第三波补齐附魔台与 5 槽酿造台）；
  方块破坏掉落容器内容；网络协议增加 `0x2B CONTAINER_DRAG`、`0x2C CONTAINER_DROP`、
  `0x2D CONTAINER_SELECT`、`0x2E CONTAINER_SWAP_HOTBAR`，`WireSlot` 携带数据组件，菜单会话校验修订号/
  距离/角色/越权与部分变更；共享 UI 支持工作站模型、拖拽与切石选项，Android 打开共享工作站界面。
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
  长文本边界。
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
