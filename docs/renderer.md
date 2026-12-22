# 桌面渲染器与共享客户端核心

ModVoxel 将 GPU 无关的客户端渲染、游戏玩法和 UI 模型与平台/窗口代码分离：

| 模块 | 依赖 | 内容 |
| --- | --- | --- |
| `client-core` | `api`, `engine`, `render-api`（`app` 与共享 `mods:kit`/22 个可加载内置模组 jar 仅用于测试；不包含 LWJGL、GLFW、AWT/ImageIO 或桌面类） | 语义化程序化图集，带动态水/熔岩/自定义液体材质条带与粒子精灵，属性驱动的方块形状，缓存/贪心/液体区块网格生成器，异步区块调度器，目标选取与破坏进度，Unicode 系统字体文本渲染（`dev.modvoxel.client.text`）以及 UI 模型/渲染器和原始 5x7 ASCII 位图字体回退，结构数组类型化粒子，物理玩家身体，昼夜与逐液体水下环境，`SceneRenderer`，`ClientRenderDevice` 契约以及共享 GLES 3.0 着色器资源。 |
| `desktop` | `client-core`, `render-api`, `api`, `engine`, `app`, LWJGL 3.4.3 | GLFW 窗口/输入，桌面玩家控制器，物品栏/调试/暂停接线，演示/水下展示，基准测试模式，OpenGL 3.3、OpenGL ES 3.0（EGL/ANGLE）和 Vulkan 后端，桌面着色器，截图写入器和帧循环。 |

Android GLES 客户端直接在 GLES 上实现 `ClientRenderDevice` 并从触摸输入提供 `SceneState`，从而复用 `client-core`。`ClientRenderDevice.FrameSession` 的 `setUnderwater`、`setWaterAnimation`、`setLiquidMaterials` 以及其余方法均为显式接口方法，由桌面 GL/GLES/Vulkan 与 Android GLES 实现分别实现。

## 依赖

- **LWJGL 3.4.3**（`org.lwjgl:lwjgl-bom:3.4.3`），2026-12-19 从 Maven Central 元数据查询到的最新稳定版。仅由 `desktop` 用于 GLFW、OpenGL、OpenGL ES 与 Vulkan 绑定。
- `modules/desktop/build.gradle.kts` 通过 OS/arch 检测为 Windows/Linux/macOS 添加匹配的 LWJGL 原生库。`lwjgl-vulkan` 仅为 macOS 提供原生库；Windows/Linux 使用系统 Vulkan 加载器/驱动。
- `client-core` 是纯 Java 25，带 JUnit 测试，不依赖平台运行时库。

## client-core 公共 API

- `dev.modvoxel.client.world`
  - `ProceduralAtlas`：为每个已注册方块 id 生成确定性的 16x16 RGBA 图块，使用语义化调色板/图案和哈希变化。方块主精灵保持在最前面的连续前缀；变体、实体/物品精灵、共享裂纹精灵、粒子精灵和动态液体帧紧随其后，不会移动方块索引。始终存在的粒子精灵：
    `modvoxel:particle/{smoke,flame,spark,bubble,splash,snow,dust,sparkle}`。每种液体材质获得 `LIQUID_FRAMES`（8）个连续的按行对齐的动态帧，共享一条水平图集条带：水使用 `modvoxel:water/frame0..7`，熔岩使用 `modvoxel:lava/frame0..7`，每种自定义模组液体使用 `<namespace>:<path>/frame0..7`。元数据通过 `LiquidAnimation`/`LiquidAtlas` 以及 `liquidAtlas()`、`liquidAnimations()`、`liquidAnimation(blockId)`、`liquidAnimationForGroup`、`liquidFrame0`/`liquidFrame` 和 `hasAnimatedLiquid` 暴露。帧图案由环面整数周期值噪声与周期域扭曲生成（水/自定义液体为自然的无方向波纹；自发光岩浆为湍流热核与暗色冷却壳脊），因此相邻图块无缝环绕，不会出现棋盘格或对角正弦条纹。`liquidMaterialTable()`、`liquidMaterial(groupId)` 和 `liquidMaterialForBlock(blockId)` 按条带顺序暴露着色器材质描述符。采用最近邻过滤并启用 mipmaps。
  - `BlockVisuals`：属性名驱动的形状（不硬编码方块 id；路径关键字仅作为回退）：台阶、楼梯、门、活板门、栅栏/栅栏门、墙、告示牌、柱子、冰锥、水晶、作物、植物、树苗/蘑菇/花、仙人掌/甘蔗/竹子、睡莲/海草/海带/藤蔓、地毯、压力板/按钮、雪层、锁链、灯笼、铁栏杆/窗格、蜡烛、床、箱子/木桶/切石机、液体和光源柱。液体状态从基于 `BlockSettings` 加上已注册 `FluidSettings`（雾色/密度、染色、半透明度与发光）构建的增量式 `LiquidAppearance` 获取高度、alpha、发光、材质组和调色板，并遵循流体声明的 `level`/`falling` 属性名。
  - `LiquidAppearance`：任意液体方块的确定性视觉配置。类水的 id 使用冷蓝色配置，高温 id（lava/magma/molten/ember/inferno/pyro）使用全亮橙/黄色熔岩配置，其他所有液体获得稳定的 HSV 派生自定义调色板并遵循 `FluidSettings.tint`；流体元数据驱动雾色/密度、染色 alpha、不透明度/混合 alpha 和发光强度。
  - `LiquidState`：通过 `BlockSettings.liquid()` 进行通用检测，可选状态属性 `level` 1..8（默认 8）和 `falling` 布尔值，另有接受流体声明的属性名的重载。液体表面高度以引擎 `FluidState` 为规范：下落柱为 `1.0`，水平流动为 `min(1, level / (sourceLevel + 1))`（由 `FluidSettings.sourceLevel()` 驱动）；`effectiveSurfaceHeight` 保持堆叠柱连续（上方有相同液体的单元使用全高）；同液体检查使用方块标识。`viewAt(world, visuals, eye)` 返回平台无关的 `LiquidViewState`，包含平滑的浸没强度。
  - `VoxelMesher`：使用 `VoxelMesher.BlockSource` 与 `ShapeLookup` 读取方块状态和 `BlockVisuals.VisualShape`（`BlockBox`/`FaceSprites`），输出 `POSITION_NORMAL_UV_LIGHT`（真实法线）参考面剔除网格，并用于精确网格契约测试。
  - `ChunkVisualTable`：预计算的逐 `BlockState` 标识查找，缓存形状标志（empty/liquid/fullCube/opaque/translucent/occludes/greedy-eligible）、面精灵和液体元数据（level、falling、表面高度、frame-0 精灵），并通过 `world::fluidStateOrNull` 消费引擎 `FluidState` 的高度/下落解析；在网格生成热路径中避免逐方块映射/属性查找。
  - `ChunkMesher`：使用预计算条目的工作线程网格生成器，具有可复用的逐工作线程暂存数组、垂直非空区段范围、精确的非贪心参考输出，以及对共面不透明完整立方体面在相同精灵/光照下的贪心合并。`normal.z == 2.0` 的贪心四边形在 `normal.xy` / `light.zw` 中编码其图集图块矩形，并在 `aUv` 中编码局部平铺 UV；地形着色器会解码它们（其他所有地形网格保留真实法线/UV）。通用液体网格生成在表面高度处发出暴露的顶/底/侧面，剔除相邻同液体单元之间的所有共享面（无论 level/falling），当相邻高度不同时恰好暴露一个台阶面，跳过与遮挡固体的侧面并剔除受支持的底面，保持暴露表面在水下可见，并将液体路由到半透明渲染流程。不透明/自发光液体（熔岩）发出顶点 alpha `1` 和全亮发光；半透明液体携带逐液体 alpha。
  - `ChunkSnapshot` / `ChunkSnapshot.Workspace`：引擎 `World.loadChunkSnapshot` 不可变值的 3x3 邻域，带逐工作线程的 32 条版体验证快照缓存。捕获不会与实时编辑竞争；引擎快照提供时间点一致的调色板/压缩区段。
  - `ChunkBuildScheduler`：有界且感知 CPU 核心的优先级工作线程池（`cores-1`，限制在 1..8），每个区块 key 有一个期望版本，最近优先的待处理/已完成队列，有界完成结果（`maxCompleted` 背压），陈旧版本丢弃，取消/保留操作，建议性取消检查以及有序的预算控制轮询。
  - `ChunkRenderer`：有界半径 6 网格；在渲染线程外调度新/脏区块，在替换网格构建期间保留现有网格，每帧最多应用 8 次上传或 2 ms 上传，丢弃陈旧结果，视锥剔除并按相机距离从远到近排序半透明区块，使用确定性的区块坐标平局决胜。构造函数显式接收 `greedy` 策略，并提供默认与显式 worker/上传预算两个重载；桌面使用增量贪心路径，Android 使用非贪心配置。订阅 `BlockStateChangeFastEvent`，将流体级别/下落变化对应的方块坐标去重加入脏队列，重建所在区块及边界相邻区块，使流动水表面高度与侧壁随模拟更新；`liquidView(eye)`/`isUnderwater(eye)` 通过引擎线程安全 API 读取已加载区块。指标：`uploadCount`、`meshNanos`、`uploadNanos`、`generatedCount`，以及待处理/就绪/丢弃计数。
  - `HudBuilder`/`HudSceneMeshBuilder`/`HudMeshSink`：准星、九槽快捷栏、堆叠数量与可选天空天体；水下遮罩通过 `HudMeshSink.fullScreen` 写入裁剪空间 `[-1, 1]` 全屏四边形，单一水下色调覆盖整个帧缓冲，不依赖逻辑尺寸/DPI/窗口分辨率，也不含内缩边缘色带；天空在完全浸入前按浸没强度平滑降低 alpha 后隐藏。`HudBuilder` 缓存帧几何与签名，`HudOverlayRenderer` 负责 HUD 增补。
- `dev.modvoxel.client.scene`
  - `EnvironmentState`：不可变的昼夜天空/雾/太阳/月亮/星星状态。
  - `LiquidMaterial`：不可变的渲染器材质描述符，由 `LiquidAppearance` 和可选 `FluidSettings` 派生（`flowScale` 0.06–0.175、`flowSpeed` 对应的世界空间漂移速度 ≤0.11 格/秒，不透明度、发光、脉动、微光、焦散、热浪闪烁、动画 FPS 以及可扩展的 `FEATURE_*` 标志均由数据推导）。着色器材质推导不使用水/熔岩分支：任何已注册流体都从数据获得描述符。
  - `LiquidMaterialTable`：按图集条带顺序排列的不可变着色器表，打包为三个 vec4 数组（`a = flowScale/flowSpeed/opacity/emission`、`b = pulseStrength/pulseSpeed/shimmer/caustic`、`c = heatHaze/animationFps/featureFlags/reserved`）以及一个包含数量的 Vulkan 头部。最多支持 `MAX_MATERIALS = 32` 个组，溢出时抛出诊断信息拒绝。
  - `LiquidAnimationClock`：根据帧索引和固定 FPS（默认 60）得出确定性动画时间，另外提供帧相位辅助方法；从不依赖墙钟或逐区块状态。
  - `LiquidViewState`：平台无关的活动液体视图（submerged 标志、液体 id、`LiquidAppearance`、strength），由桌面和 Android 共享；`LiquidViewState.NONE` 表示干燥视野，`submerged(...)` 在液面以下前 0.125 格内渐变强度。
  - `UnderwaterState`/`UnderwaterStateTracker`：从活动流体派生的增量式环境状态（`water` 深蓝、`lava` 浓稠橙/红，自定义流体使用其染色/雾设置），包含雾色/雾范围比例、染色 alpha、环境光缩放、`hideSky`、平滑 `strength` 以及 HUD 染色/边缘颜色；`UnderwaterState.of(EnvironmentState, LiquidViewState)` 生成原始状态，`UnderwaterStateTracker` 负责水面滞回（进入阈值 `0.25`，离开水面滞回 `0.125` 格）与每帧最多 `0.125` 的强度平滑，首次浸没样本直接同步以支持即时帧，退出逐帧淡出；`SceneRenderer` 用该连续强度混合清屏色、雾范围与色调，减少上下浮动时的闪烁。
- `dev.modvoxel.client.effect`
  - `ParticleSystem`：确定性 SplitMix64、固定容量 **2048**、用于位置/速度/年龄/寿命/大小/旋转/自旋/重力/阻力/颜色/类型/UV/alpha/碰撞的原始结构数组存储；通过 `ParticleType`（`BLOCK_DEBRIS`、`PLACE_PUFF`、`SMOKE`、`FLAME`、`SPARK`、`SPLASH`、`DROPLET`、`BUBBLE`、`SNOWFLAKE`、`DUST`、`PICKUP`）提供类型化精灵，可选方块精灵 UV 区域、淡入/淡出 alpha、廉价的世界碰撞反弹/停止，以及方块碎片（按硬度缩放）、放置烟雾、脚步/落地尘埃、拾取闪光、发光方块火焰/烟雾、水花/气泡和环境雪的发射器，并提供 `Particle` 视图和爆发方法。
- `dev.modvoxel.client.player`
  - `PlayerBody`：基于引擎 `EntityPhysics` 的物理身体；增量式 `entity()` 访问器用于 `ItemDrops.pickup` 事件。
- `dev.modvoxel.client.render`
  - `ParticleMeshBuilder`：为所有存活粒子构建一个批量、从远到近排序、朝向相机的图集纹理公告板网格，使用 `VoxelMesher.LAYOUT`；通过半透明地形管线渲染，启用深度测试和 alpha 混合。纯颜色粒子同样使用图集粒子精灵。
  - `OverlayMeshBuilder`：NDC 中的选择轮廓；通过 `update(width, height, viewProjection, target)` 构建，粒子渲染由 `ParticleMeshBuilder` 负责。
  - `TargetOverlayMeshBuilder`、`EntityMeshBuilder`：裂纹面与实体模型；实体类型/物品精灵解析按构建器缓存。
  - `SceneRenderer`：增量式 `translucentTerrainDescriptor()` 仍使用 `CullMode.NONE`，由地形片元着色器按水下状态执行水面背面剔除（非水下丢弃 `!gl_FrontFacing`，水下保留内侧面），使水面从水下视角可见。提交顺序为天空、不透明地形区块、不透明实体、选中目标的裂纹与选择轮廓、半透明地形/水体、半透明实体与粒子、HUD、UI 文本；选中轮廓/裂纹在 `chunks.renderOpaque` 与不透明实体之后、`chunks.renderTranslucent` 之前提交，按不透明方块表面正确受水体染色与遮挡。将经 `UnderwaterStateTracker` 平滑的活动 `UnderwaterState`、泛化液体条带元数据和 `LiquidMaterialTable` 传给帧会话；清屏色、雾范围与水下色调按连续强度混合，天空随强度淡出后隐藏。液体动画时间来自 `LiquidAnimationClock`（`frame.index() / 60`）。
  - `SceneShaders`、`ClientRenderDevice`：`ClientRenderDevice.FrameSession` 显式声明 `setUnderwater(UnderwaterState)`、`setWaterAnimation(time, originU, originV, tileU, tileV, frames)`、`setLiquidMaterials(LiquidMaterialTable)`、`beginText(pipeline, fontAtlas)` 与 `drawText(mesh)` 等接口方法，所有桌面与 Android 后端均直接实现。`SceneShaders` 携带带纹理文本着色器阶段。
- `dev.modvoxel.client.ui`：通过 `TextRenderer` 渲染带纹理的 Unicode UI 文本，并在 `UiCanvas`/`UiMesh` 中渲染纯色 UI 面板；告示牌编辑器、选择/插入符/预编辑装饰以及无分配的空白 UI 帧（`UiCanvas.EMPTY`）。文本渲染和 IME 行为记录在 `docs/text-input.md` 中。
- **渲染 API 新增内容**：`MeshData.owned(...)`、`MeshData.vertexDataUnsafe()/indexDataUnsafe()` 和 `MeshBuffer.updateRaw(...)` 允许单次复制/所有权转移以及无分配动态上传，同时公共构造函数/getter 保留现有的构造时复制语义。`RenderDevice.updateTexture(...)` 为动态 Unicode 字形图集新增 R8/RGBA8 区域上传。

### 视觉、液体与粒子资源

- `modvoxel:visual/environment.json`（`EnvironmentConfig`）：昼夜时间、天空/雾/太阳/月亮颜色、光照曲线、水下基础雾与天空 HUD 星星/天体几何参数；代码保留确定性插值与绘制算法。
- `modvoxel:visual/particles.json`（`ParticleConfig`）：粒子发射器颜色、数量、速度、寿命、尺寸、重力、阻力、旋转、碰撞与发射位置参数；`ParticleSystem` 保留模拟算法、RNG 顺序与固定容量。
- `modvoxel:world/liquid/{water,lava,custom,rules}.json`（`LiquidConfig`）：水/熔岩/自定义液体调色板、透明度、发光、雾、类别令牌、流体元数据投影与材质效果参数。
- `modvoxel:world/palettes/semantic.json`（`SemanticPaletteData`）：语义图集材质族、分类规则、颜色表与谓词；`ProceduralAtlas`/`Semantic*` 保留图案绘制、哈希与图集布局算法。
- 这些资源通过 `ClientResources` 以 `StrictJson` 严格解析（重复键、尾随内容、非法数字/转义和未知字段均拒绝），加载时校验枚举族、谓词、颜色、尺寸与值域，缺失、非法 UTF-8 或字段错误抛出带资源标识与字段路径的 `ResourceException`；解析结果按需加载一次并缓存为不可变快照。`./gradlew validateResources` 同时验证所有 JSON/GLSL/SPIR-V 资源的语法与结构。

## 运行桌面客户端

```bash
export JAVA_HOME=<path-to-jdk-25>
./gradlew :desktop:runClient
./gradlew :desktop:runClient --args="--backend opengl --mods .work/desktop-run/mods \
  --width 1280 --height 720 --frames 150 --demo --seed 42 --water-view \
  --screenshot .work/renderer-check/opengl-water.png"
./gradlew :desktop:runClient --args="--backend opengl --mods .work/desktop-run/mods \
  --width 1280 --height 720 --frames 240 --benchmark --demo --seed 42 --time-of-day 0.30"
```

`runClient` 会先运行 `prepareRunMods`，将所有已构建的捆绑内容模组 jar 复制到 `.work/desktop-run/mods`。`run` 任务的配置类似。

| 选项 | 含义 |
| --- | --- |
| `--mods <dir>` | `GameRuntime` 扫描的模组目录（`runClient` 中默认 `.work/desktop-run/mods`） |
| `--backend opengl\|gles\|vulkan` | 图形后端（默认 `opengl`） |
| `--width <px>` / `--height <px>` | 初始窗口尺寸（默认 960x540） |
| `--frames <count>` | 渲染这么多帧后退出；`0` 表示一直运行直到关闭（默认 0） |
| `--screenshot <file.png>` | 捕获最后渲染的帧；自动创建父目录 |
| `--seed <long>` | 世界生成种子（默认 0） |
| `--fly` | 以自由飞行模式启动 |
| `--time-of-day <0..1>` | 归一化时间（默认 0.25 正午；0 黎明、0.5 黄昏、0.75 午夜） |
| `--demo` | 形状/材质/实体展示，外加 4x4 水池、发光方块、雪地氛围和真实可破坏碎片基座 |
| `--screen none\|inventory\|pause\|debug\|sign` | 启动时显示模态界面/叠加层；`sign` 打开真实告示牌方块和 Unicode 告示牌编辑器（预填中文/日文/韩文文本和合成预编辑） |
| `--benchmark` | 除非被覆盖否则禁用 vsync，等待异步区块静默，打印稳态指标 |
| `--vsync` / `--no-vsync` | 显式交换间隔控制；基准测试默认禁用 vsync |
| `--underwater` | 与 `--demo` 一起使用：传送到水池中向上看（需要已注册液体） |
| `--water-view` | 与 `--demo` 一起使用：传送到平台边缘看向水池 |

未知/缺失/无效值会在创建窗口前失败并以退出状态 2 退出；后端失败以状态 1 和 `Render error:` 退出。`--help` 打印用法。

### 控制

窗口启动时光标处于释放状态；左键单击会捕获它。`--frames > 0` 的自动化运行会以捕获状态启动；捕获时按 `Esc` 打开暂停菜单。

- **鼠标**：视角。**W/A/S/D**、**Space**、**Left Ctrl**、**Shift**：移动/跳跃/冲刺/潜行（按 `F` 或双击 Space 切换飞行；`--fly` 以飞行状态启动）。
- **鼠标滚轮 / 1-9**：快捷栏选择。约定端到端一致：GLFW `yOffset` 向上滚动为正；`InputState` 原样存储；快捷栏循环减去四舍五入后的步长，因此向上滚动选择上一个槽位，向下滚动选择下一个槽位（循环）。不存在双重反转。测试断言回调符号和快捷栏映射。
- **按住左键**：形状感知的目标轮廓和裂纹叠加层；在硬度/工具时间结束后通过 `BlockActions.breakBlock` 破坏一次。右键通过 `BlockActions.tryPlace` 放置。
- **E**：物品栏/3x3 合成（左/右/Shift 点击语义、真实配方、光标返还）。
- **捕获时按 Esc**：暂停菜单（Resume、Fly 切换、Screenshot、Quit）；刻更新/玩家输入停止并释放光标。**F3**：调试叠加层。
- 行走使用 `PlayerBody` 物理；掉落物、事件、物品栏和合成使用引擎服务。模拟时钟以固定 20 TPS 累加器独立于渲染帧率运行。

## 渲染管线

- **图集**：在启动时根据已注册 id 生成一次；包含方块主前缀、变体、实体/物品精灵、裂纹精灵、8 个粒子精灵以及每种液体材质组 8 个动态帧（水、熔岩，以及每种自定义模组液体一个组）。所有液体组共享一条连续的水平条带。对输入顺序保持确定性。
- **方块形状与液体**：`BlockVisuals` 盒体/面精灵；`ChunkMesher` 使用 `level`/`falling` 高度处理通用液体（包括流体声明的属性名），生成暴露的顶/底/侧面，完全剔除相邻同液体单元之间的内部面而不管 level，在高度变化处生成单个台阶面，剔除受支持的底面，并进行双面半透明渲染。不透明/自发光液体（如熔岩）使用 alpha 1 和全亮发光。液体动画帧由 `SemanticLiquidTiles` 以闭合周期相位生成：帧相位沿 sin/cos 轨道推进，相邻帧以及第 7 帧到第 0 帧保持连续；非自发光液体采用低对比度小幅漂移，自发光液体保留稍强的纹理运动。所有液体方块都在着色器中采样其组的动态帧。
- **异步区块管线**：工作线程池获取 3x3 引擎区块快照，解析非空区段范围，使用缓存状态表和可复用缓冲区在渲染线程外生成网格，并返回 `ChunkMesh` 结果。渲染线程每帧最多上传 8 个结果或 2 ms，保留旧网格直到替换就绪，并在编辑/相机移动后丢弃陈旧版本。最近优先调度使用有界待处理队列和有界已完成队列背压。
- **网格生成优化**：非贪心时保持精确参考输出；贪心合并共面不透明完整立方体将可见三角形从 327,622 减少到约 80,738（约 75%）。贪心四边形在地形着色器中解码，并重复采样图集图块。非空垂直范围跳过空气区段。
- **液体/水下**：通用连续体积，带内部面剔除与半透明渲染；地形片元着色器在非水下视角按 `gl_FrontFacing` 丢弃水面背面、在水下视角保留内侧面，配合网格岸线 culling/侧壁生成避免从水面上方看到背面与水面重叠；通过各材质的 `flowScale`/`flowSpeed` 在世界空间采样环面有机动态条带（水、带暗色壳脉的自发光岩浆、自定义模组液体），使纹理跨方块边界连续流动，避免重复单个方块图块。采样在周期图块内进行局部双线性过滤（四个 LOD 0 纹素中心与图块内模环绕），使用静态 `flowUv` 的屏幕空间足迹在近距离细节与远端图块平均色之间平滑过渡，并在相邻帧之间交叉淡入；时间相位来自连续 `uTime * animationFps`。材质描述符驱动不透明度/发光、全亮脉动、带距离衰减的细微微光、焦散调制以及 UV 域热浪闪烁，另有逐流体水下雾/清屏色/密度、环境光/昏暗染色、热染色、HUD 染色/暗角并隐藏太阳/月亮/星星。引擎放置的交互方块（stone/obsidian/cobblestone）通过普通方块管线渲染；现有发光方块发射器提供熔岩火焰/热粒子以及入水/气泡粒子。`LiquidViewState`/`UnderwaterState` 对 Android 保持平台无关/增量式。
- **粒子**：SoA 2048 粒子模拟，带类型化纹理精灵、方块精灵碎片、旋转/自旋、淡入/淡出、重力/阻力，以及通过廉价碰撞器实现的地面/方块反弹/停止。所有存活粒子在一个朝向相机、带深度测试和 alpha 混合的批次中通过半透明地形管线渲染；没有无纹理方块路径。发射器：真实破坏/放置/脚步/落地/拾取/入水/水下气泡、发光方块火焰/烟雾（来自 `lightEmission`，不硬编码 id），以及寒冷生物群系中的环境雪。
- **实体/UI/环境**：确定性实体盒体、裂纹叠加层、选择轮廓、位图 UI/物品栏/暂停/调试/提示消息、太阳/月亮/星星；所有较小分配使用可复用暂存缓冲区和自有网格数组。太阳/月亮天空天体和方块选择轮廓/裂纹叠加层使用校正后的深度排序与深度测试状态，因此天空和目标几何体不会与地形和 UI 层错误裁剪或遮挡。
- **着色器**：GLSL 330 core（`modules/desktop/src/main/resources/modvoxel/shaders/gl`）、GLSL ES 300（`modules/client-core/src/main/resources/modvoxel/shaders/gles`，也与 Android 共享）、Vulkan GLSL 450 SPIR-V（源码位于 `modules/desktop/shaders/vulkan`，由 `modules/desktop/tools/compile-shaders.sh` 生成到 `modules/desktop/src/main/resources/modvoxel/shaders/vulkan`）。地形顶点着色器传递世界位置/法线；片元着色器按水下状态执行水面背面剔除（非水下 `!gl_FrontFacing` 丢弃，水下保留内侧面，GL/GLES/Vulkan 共享同一契约）；片元着色器解码贪心 UV，从 frame-0 UV 推导每个片元的液体组，在周期图块内进行局部双线性采样（四个 LOD 0 纹素中心与图块内模环绕），以静态 `flowUv` 的屏幕空间导数估算足迹，在近距离细节与基于 `averageLod` 的远端图块平均色（16 px 图块对应 LOD 4）之间平滑过渡，并交叉淡入相邻帧；时间相位由连续 `uTime * animationFps` 计算，相邻帧采样共用同一相位。液体材质参数从 `uLiquidA/B/C[32]`（GL/GLES）或 Vulkan 统一缓冲区绑定 2（`LiquidMaterials`）按组索引采样，应用材质特性标志以启用脉动/微光/焦散/UV 热浪闪烁（带距离衰减），并应用逐流体水下雾/热染色。Vulkan push constants 为 32 个 float（128 字节：视图-投影、相机/时间、雾/水原点、环境、水/帧/水下）；描述符集绑定 2 保存 1552 字节的液体材质表。

## 后端（桌面）

所有后端都实现 `RenderBackend`/`RenderDevice`/`RenderSurface`/`RenderFrame`、`MeshBuffer`、`Texture`、`ShaderModule` 和 `RenderPipeline`，以及 `ClientRenderDevice`。

- **OpenGL 3.3 core**（`GlfwGlBackend`）：GLFW 上下文、VAO/VBO/EBO、GLSL、RGBA8 图集、R8 文本图集、管线状态、用于动态/分阶段 `glBufferData` 上传的可复用原生暂存缓冲区（静态暂存使用后立即释放）、截图、干净关闭。通过 `glfwSwapInterval` 控制 vsync。
- **OpenGL ES 3.0**（`GlesBackend`）：通过 LWJGL `opengles`/GLSL ES 300 共享 GL 设备，并使用 GLFW EGL 上下文（`GLFW_EGL_CONTEXT_API`）。需要 EGL 提供者（Windows 上为 ANGLE `libEGL.dll`、`libGLESv2.dll`、D3D 编译器运行时）；否则会明确失败并提示 `GLFW error 0x10006: EGL: Library not found`。
- **Vulkan**（`VulkanBackend`/`VulkanDevice`）：实例、GLFW surface、物理设备/图形+呈现队列、交换链（关闭 vsync 时使用 IMMEDIATE/MAILBOX）、深度、渲染通道、帧缓冲、图集描述符、位于描述符集绑定 2 的 1552 字节主机可见液体材质统一缓冲区、128 字节 push constants、重建的 SPIR-V 管线（含水面背面剔除契约）、持久的主机可见一致性映射网格缓冲区（避免逐区块分阶段/队列空闲停顿）、尺寸调整重建、截图复制。描述符/管线重新绑定按帧缓存。

### 尺寸调整与可绘制区域大小

- `RenderSurface.resize(int width, int height)` 是尺寸调整入口；接口默认实现接受零尺寸（最小化/零可绘制区域）并拒绝负值（抛出 `IllegalArgumentException`），可调整尺寸的后端覆盖该方法。`width()`/`height()` 报告当前可绘制区域范围，`acquireFrame()` 可能返回零尺寸帧，调用方无需呈现即可关闭。
- `GlSurface`（OpenGL 3.3 与 GLES 3.0 共用）默认跟随实时 GLFW 帧缓冲，支持显式 `resize` 覆盖，直到真实窗口尺寸变化取代它；最小化时返回零尺寸 `GlFrame`，并根据每个获取的帧更新 GL 视口和截图范围。
- `VulkanSurface` 在 `resize`、窗口范围变化以及 acquire 或 present 返回 `VK_ERROR_OUT_OF_DATE_KHR`/`VK_SUBOPTIMAL_KHR` 时重建交换链。重建会等待 `vkDeviceWaitIdle`，销毁/重建交换链图像、图像视图、深度图像/视图和帧缓冲，在颜色格式未变时复用现有渲染通道/管线，并为每个交换链图像分配渲染完成信号量。零/最小化范围返回零尺寸帧，并在正范围恢复时重试；图像获取发生在 `acquireFrame` 中，因此过期重试和返回的帧尺寸始终与当前交换链匹配。管线、描述符和设备级缓冲区不受交换链重建影响。
- `SceneRenderer` 每帧读取帧范围：相机宽高比/投影/视锥、HUD 天空投影、叠加层 `UiCanvas`、文本网格、目标叠加层、截图尺寸和动态缓冲区槽位都跟随宽度/高度变化，并在再次访问某个尺寸时恢复到原始状态。零尺寸帧跳过渲染工作并直接关闭而不呈现。
- Android 的 `AndroidGlesSurface.resize(int, int)` 是从 `GameRenderer.onSurfaceChanged` 调用的平台钩子；它应遵循相同契约（接受零/最小化尺寸，并在正尺寸恢复前跳过渲染）。

### 着色器编译

提交的 SPIR-V 资源位于 `modules/desktop/src/main/resources/modvoxel/shaders/vulkan/*.spv`；源码位于 `modules/desktop/shaders/vulkan/`。使用以下命令重新生成：

```bash
modules/desktop/tools/compile-shaders.sh
# glslc --target-env=vulkan1.1 -O -o <out>.spv modules/desktop/shaders/vulkan/<name>
```

脚本使用 `$GLSLC`、`$VULKAN_SDK/Bin/glslc(.exe)` 或 PATH。不提交编译器。它编译地形/HUD/叠加层/文本的顶点+片元阶段。

## 测试

`./gradlew :client-core:test :desktop:test` 运行 JVM 测试（无窗口）：

- `client-core`：
  - `ProceduralAtlasTest`、`SemanticAtlasExpansionTest`、`ChunkMesherTest` - 确定性图集字节/前缀/水帧/粒子精灵，语义家族，裂纹/水帧连续性，参考与快速网格生成器的等价性，贪心缩减+表面积，液体 level/falling 高度，内部面剔除，熔岩池剔除/全亮发光，多流体边界，双面管线标志，水下状态/雾，以及岸线 culling/侧壁回归测试。
  - `LiquidAtlasTest` - 泛化的水/熔岩/自定义液体组位于一条连续条带中，帧 UV 边界，不同调色板/alpha，无缝环面帧边缘以及液体/熔岩访问器。
  - `LiquidAppearanceTest`、`LiquidFluidPropertyNamesTest`、`LiquidConfigTest` - 逐流体雾/染色/不透明度/发光，活动液体/平滑视图检测，逐流体水下/HUD 状态，以及通过形状、视觉表和眼睛检测识别流体声明的 level/falling 属性名；`LiquidConfigTest` 覆盖液体资源加载与非法配置失败。
  - `LiquidMaterialTest` - 来自 `FluidSettings` 的数据驱动流动/特性标志，打包的 GL/Vulkan 材质表布局与 32 组限制，确定性动画时钟，以及无需渲染器编辑即可渲染自定义半透明/自发光流体。
  - `ParticleConfigTest`、`EnvironmentConfigTest`、`SemanticPaletteResourceTest` - 粒子/环境/语义调色板资源的严格加载、确定性与非法配置快速失败。
  - `UnderwaterOverlayTest`、`UnderwaterStateTrackerTest` - 全屏水下色调在多种视口/DPI 缩放下严格覆盖裁剪空间且无内缩边缘色带、天空随浸没强度平滑淡出并在完全浸入时隐藏；进入阈值 `0.25`、退出滞回 `0.125`、逐帧强度步进 `0.125` 与水面上下浮动不闪烁。
  - `ChunkRendererFluidUpdateTest` - 流体状态变化触发区块网格自动重建并更新表面高度，跨区块边界的流体变化同时重建相邻区块。
  - `RedstoneBlockVisualTest` - 红石线/元件状态暴露功率、连接方向、发光与状态精灵。
  - `WaterAnimationStabilityTest`、`LavaAnimationStabilityTest` - 静态时间位稳定性，随时间平滑交叉淡入淡出，以及水与熔岩的 frame-7->0 连续环绕。
  - `ChunkRendererWaterOrderTest` - 确定性的从远到近半透明区块排序，以及带深度测试/无深度写入的 alpha 管线。
  - `WaterShaderContractTest` - GLES 泛化液体条带分组、图块局部双线性采样、静态 `flowUv` 足迹 LOD、远端图块平均色、连续时间相位、交叉淡入淡出、贪心保护、辉光脉动与热染色，以及非水下 `gl_FrontFacing` 水面背面剔除契约。
  - `ChunkBuildSchedulerTest` - 最近优先排序、陈旧版本丢弃、取消、轮询预算/最大结果数、完成背压、引擎快照与实时编辑隔离。
  - `ParticleSystemTest`、`ParticleOverhaulTest` - 确定性、2048 上限、淡入/淡出、生命周期、类型化精灵/UV、回退纹理、碰撞反弹/停止、水/火焰/雪发射器、带纹理的从后到前粒子批次、无方块路径。
  - `SceneRendererResizeTest` - 重复尺寸调整序列（1568x1056 -> 960x540 -> 1920x1080 -> 640x360 -> 1568x1056）、零/最小化帧、相机宽高比/投影失效、HUD 与叠加层画布尺寸、文本缓冲区重建、截图尺寸与槽位复用，以及不透明地形/实体后、半透明水体前的选中轮廓/裂纹提交顺序测试。
  - `VoxelMesherTest`、`BlockShapeTest`、`ExtendedBlockShapeTest`、`TargetingTest`、`BitmapFontTest`、`InventoryScreenTest`、`UiOverlayTest`、`EntityMeshBuilderTest`、`PlayerBodyTest`、`EnvironmentStateTest`、`HudSkyTest`、`SceneStateTest`、`SceneShadersTest`、`GlyphAtlasTest`、`TextLayoutEngineTest`、`TextEditorTest`、`SignEditorTest`、`TextRendererTest`、`SignEditorRendererTest`。
- `desktop`：
  - `ShaderResourcesTest`、`WaterShaderResourcesTest` - GL/GLES/文本头部、泛化液体着色器契约、背面剔除契约和 Vulkan SPIR-V 重建资源校验（magic/分辨率）。
  - `AwtGlyphSourceTest`、`InputStateTextTest` - 已安装系统的拉丁/中日韩/谚文光栅化，以及有序文本/IME/按键重复事件排队。
  - `ClientOptionsTest` - 统一 `ClientOptions.parse` 对所有 CLI 选项/默认值、基准测试/vsync/水标志与验证错误的校验。
  - `VulkanSwapchainSupportTest` - 已定义/未定义/零范围解析、帧缓冲钳制，以及针对 resize 标志或范围变化的交换链重建触发。
  - `ScrollConventionTest` - 正向 GLFW 滚轮符号通过 `InputState` 以及上一个/下一个快捷栏循环（无反转）。

实时尺寸调整覆盖使用 `--resize-test --no-config`，覆盖 `opengl`、`vulkan` 和 `gles`（将 ANGLE DLL 目录加入 `PATH`）；每次运行捕获 1568x1056、960x540、1920x1080、1280x720 和 640x360 五张截图，并打印 `RESIZE-TEST OK stages=5 screenshots=5`。Vulkan 可通过 `VK_INSTANCE_LAYERS=VK_LAYER_KHRONOS_validation` 强制启用 Khronos 验证层；尺寸调整和 present 计数路径不产生验证错误。直接的 `RenderSurface.resize` 探测还会检查正尺寸、零尺寸/最小化帧以及所有三个后端的自动恢复。

Android 源码编译与单元测试包含在最终干净构建验证中；完整结果见 [`testing.md`](testing.md)。

## 当前验证

最终干净构建与冒烟日志位于 `.work/round4-final/`；完整构建与测试计数见 [`testing.md`](testing.md)。最终 `client-core` 177 项（含 UI/水体/水下遮罩/红石状态视觉、工作站容器界面与植物视觉回归测试）、`desktop` 22 项测试全部通过，构建加载 22 个可加载内容包并冻结注册表。

- OpenGL 3.3：`opengl-smoke.log` / `opengl-smoke.png` — 640x360、种子 42、22 模组下 3 帧捕获通过（`Rendered 3 frames in 416 ms`）。
- Vulkan：`vulkan-smoke.log` / `vulkan-smoke.png` — 640x360、种子 42、22 模组下 3 帧捕获通过（`Rendered 3 frames in 573 ms`）。
- 设置界面：`opengl-settings.log` / `opengl-settings.png` — 960x540、22 模组下 5 帧捕获通过（`Rendered 5 frames in 349 ms`，`screen=SETTINGS`）。
- 水视图：`water-view-30.log` / `water-view-30.png` — 640x360、种子 42、22 模组下 30 帧捕获通过（`Rendered 30 frames in 793 ms; chunks=169 meshes=53 visibleChunks=29 visibleTriangles=20278 uploads=38 particles=113`）。
- 截图位于 `.work/round4-final/{opengl-smoke,vulkan-smoke,opengl-settings,water-view-30}.png`。
- 着色器与水面契约：`WaterShaderContractTest` 与 `WaterShaderResourcesTest` 验证 GL/GLES/Vulkan 地形片元着色器的图块局部双线性采样、静态 `flowUv` 足迹 LOD、远端图块平均色、连续时间相位与非水下 `gl_FrontFacing` 背面剔除契约；`ChunkMesherTest` 覆盖岸线 culling/侧壁，`SceneRendererResizeTest` 覆盖选中轮廓/裂纹先于半透明水体的提交顺序。GLES 运行期当前环境缺 EGL 库，GLES 着色器语法由 `glslangValidator` 校验，OpenGL/Vulkan 运行截图已核验。

## 液体材质扩展指南（面向未来）

### 数据流

1. 使用 `BlockSettings.liquid()`（可选 `level` 1..8 与 `falling` 布尔属性）注册液体方块，并在 `Registries.FLUID` 中注册带 `FluidSettings` 的 `Fluid`。
2. `LiquidAppearance` 从方块 + 流体元数据派生调色板/雾/不透明度/发光配置（类水和类熔岩 id 是内置预设；未知 id 获得由 `FluidSettings.tint` 驱动的确定性自定义调色板）。
3. `LiquidMaterial.from(appearance, fluid)` 从数据推导着色器材质参数：`viscosity` 映射到 `flowScale` 0.06–0.175 与 `flowSpeed` 对应的世界空间漂移速度 ≤0.11 格/秒；`translucency`/`lightEmission` 映射到不透明度/发光与特性标志；`fogColor`/`fogDensity`/`tint` 映射到水下/雾/HUD 状态。添加新模组流体不需要编辑渲染器或引擎。
4. `ProceduralAtlas` 在一条共享水平条带中为每个材质组生成 8 个周期帧：`SemanticLiquidTiles` 以闭合 sin/cos 相位轨迹生成低对比度漂移，并以相同组顺序构建不可变 `LiquidMaterialTable`。
5. `SceneRenderer` 通过显式接口方法 `ClientRenderDevice.FrameSession.setLiquidMaterials(LiquidMaterialTable)` 传递表。GL/GLES 上传 `uLiquidA/B/C[32]` + `uLiquidMaterialCount`；Vulkan 将 1552 字节统一缓冲区写入描述符集绑定 2。

### 着色器表与特性标志

- `a[i] = (flowScale, flowSpeed, opacity, emission)`
- `b[i] = (pulseStrength, pulseSpeed, shimmerStrength, causticStrength)`
- `c[i] = (heatHazeStrength, animationFps, featureFlags, reserved)`
- Vulkan 缓冲区：`vec4 header`（`header.x = material count`），后跟 `a[32]`、`b[32]`、`c[32]`。
- 标志：`1` 自发光/全亮，`2` 半透明，`4` 微光，`8` 焦散，`16` UV 热浪闪烁，`32` 距离衰减。这些标志在共享地形片元着色器中门控效果；每个片元无需水/熔岩分支。
- 液体 UV 在世界空间中根据 `vWorldPos`/`vNormal` 和各材质的 `flowScale`/`flowSpeed` 推导，因此纹理跨方块边界连续滚动。LOD 过渡仅使用静态 `flowUv` 的屏幕空间导数，时间变化的域扭曲与热浪不参与 LOD；微光、焦散、脉动与热浪闪烁使用基于世界坐标和流动坐标的低频确定性函数，并带距离衰减。

### 扩展规模与限制

- 当前限制：每个图集 **32 个液体材质组**（`LiquidMaterialTable.MAX_MATERIALS`），每组 8 个连续帧；溢出时抛出诊断信息并保持完整着色器效果。
- 图集布局保留一条对齐到 2 的幂行的连续水平条带；32 组 = 256 个图块 = 16 px 图块下 4096 px 行，处于 8192 px 图集上限内。当前完整内置内容图集为 `1024x1024`，共 **3432** 个精灵（水/熔岩组、粒子、变体、实体/物品与填充）。
- 若要提高组限制：增大 `LiquidMaterialTable.MAX_MATERIALS`，更新 GL/GLES/Vulkan 地形片元着色器中的 `uLiquidA/B/C` 数组大小，调整 Vulkan `LiquidMaterials` 结构与 `UNIFORM_BYTES` 打包，添加表限制测试，并重新生成 SPIR-V。
- 若要添加新的逐材质效果：将字段加入 `LiquidMaterial`，打包到 `LiquidMaterialTable` 的保留槽位/扩展数组中，添加 `FEATURE_*` 位，在三个地形片元着色器中暴露/应用该标志，更新 `LiquidMaterialTest` 和着色器契约测试，并在此记录布局变更。如果添加新后端，请覆盖 `setLiquidMaterials` 并绑定相同的打包数组。

### 确定性与分配预算

- `LiquidAnimationClock` 将 `frameIndex` 和固定 FPS 映射为确定性着色器时间；材质 `animationFps` 控制逐材质帧相位。截图和 3 帧稳定性检查无需墙钟输入即可复现。
- `LiquidMaterialTable` 及其打包 float 数组在图集生成时构建一次，并在约定上不可变（无逐帧分配）。GL/GLES 为每个地形管线复用表数组进行四次统一变量上传（并跳过上传未变化的表）；Vulkan 仅在表标识变化时复制 1552 字节缓冲区（罕见的图集重载；以后可用逐帧环形缓冲区替代一次性的 `waitIdle`）。帧会话仅保存表引用。片元着色器对液体执行固定成本的算术和一对交叉淡入的纹理采样，没有逐像素图集查找或循环。
- 共享稳态帧路径使用保留的 `UiCanvas`/`HudBuilder.Frame`/`UiPainter`/字形脏暂存缓冲区、带内容签名的原始数组上传、带原点平移的有界文本布局缓存、基于网格的区块渲染器、图元射线步进以及原始 desired-version 表。`ChunkRenderer` 调优构造函数允许 Android 质量预设进一步限制工作线程（共享默认上限为 4，为渲染线程留出余量）和上传预算，而不改变桌面上传默认值。

### 暂缓的扩展钩子

- 屏幕空间热浪/折射和泛光需要离屏场景通道；当前管线通过细微的 UV 域热浪闪烁表现热扰动。动态熔岩光对邻近几何体的贡献以及逐流体自定义着色器模块仍需后续扩展。
- 面向模组的描述符扩展 API（超出 `FluidSettings` 派生数据）以及多行液体条带分配器可以在现有材质表/帧会话钩子上叠加，而无需改变网格或图集契约。

## 限制

- 音频使用共享 `client-core` 程序化合成/混音器和 Java Sound 桌面输出（`--no-audio`、`--audio-test`、`--audio-device`）；参见 [`docs/audio.md`](audio.md)。没有骨骼动画。5x7 ASCII 位图字体作为离线回退可用，普通 UI 文本通过已安装的系统字体渲染 Unicode。桌面 IME 文本输入已为告示牌编辑器实现；Android 拥有共享文本管线和隐藏的 `EditText`/`InputConnection` 桥接。
- 贪心合并仅适用于发光为 0/alpha 为 1 的不透明完整立方体状态；多盒体、半透明、自发光和液体几何体使用逐面发光以保留精确形状/光照。
- 熔岩对邻近固体地形的光照贡献、屏幕空间热浪/折射以及可选的类泛光自发光辉光尚未实现为光照/后处理通道；熔岩本身为全亮，带细微着色器脉动和 UV 域热浪闪烁，现有发光方块发射器提供火焰/烟雾钩子。所有液体共享双面半透明地形管线（不透明/自发光流体使用顶点 alpha 1）；没有单独的不透明液体通道或跨流体折射。着色器材质表上限为 32 个液体材质组；Vulkan 材质统一缓冲区仅在图集材质表变化时更新，并带罕见 `waitIdle`。
- Vulkan 区块/动态网格缓冲区使用持久的主机可见一致性内存，消除逐区块传输停顿，并在集成测试 GPU 上有效；设备本地分阶段批次属于独立 GPU 后端的后续扩展。
- 区块流式加载是异步的；启动后的最初几帧可能显示新生成区块在 8 次上传/2 ms 预算内到达（编辑/重建期间始终保留旧网格）。基准测试预热会等待静默；捕获运行使用 150 帧（或 `--benchmark`）。
- 初始区块开始/完成顺序按距离优先，但工作线程完成顺序可能略有不同；给定世界快照的网格内容是确定性的。
- Android 与桌面共享地形/HUD 渲染器、液体材质表、水体动画和水下状态钩子；平台细节见 [`android.md`](android.md)。
- 程序化 UI 物品图标使用图集语义平均颜色加明暗，无需纹理采样；每个进程打开一个窗口/后端/设备和每个设备一个 surface。
- GLES 需要 EGL 提供者（Windows 上为 ANGLE）；Vulkan 需要系统加载器/驱动。
