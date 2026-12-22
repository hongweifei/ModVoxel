# ModVoxel Android 客户端

本文档介绍 `android` 模块中的 Android OpenGL ES 3.0 客户端：模块依赖、构建与安装命令、运行时架构、通用液体处理、共享 UI 集成、控制方式、线程与上下文丢失处理、模组加载、验证证据以及限制。

## 1. 模块与依赖

`modules/android/` 是一个 `com.android.application` 模块，使用 Android Gradle Plugin 9.5.3、Gradle
9.9.4 和 Java 25 构建。它针对 `compileSdk = 37` 编译，目标 API 为 37，最低 SDK 为 26。
包名与命名空间为 `dev.modvoxel.android`。

Android 客户端依赖以下共享模块：

| 依赖 | 用途 |
| --- | --- |
| `:api` | 内容、流体、注册表、事件、数学与模组描述符类型 |
| `:engine` | 世界、流体模拟、存储、模拟、方块操作、物品栏与网格构建输入 |
| `:render-api` | 与后端无关的渲染契约（`RenderDevice`、`RenderFrame`、管线、网格、纹理） |
| `:client-core` | `SceneRenderer`、`ChunkRenderer`、`ProceduralAtlas`、`LiquidAppearance`、`LiquidViewState`、`BlockVisuals`、`HudBuilder`、共享 `UiHost` UI 框架、文本渲染以及共享 GLES 300 着色器 |
| `:app` | `GameRuntime` 的加载/刻/保存门面与 `RuntimeOptions` |
| `:mods:kit` | 共享内容编写套件（ContentCatalog/Shapes/BaseBlockShapes/ContentIds） |
| `:mods:base` | 作为预加载模组编译进 APK 的 CORE 基础包（`partial`，含占位基线） |
| `:mods:color` | 十六色家族内容包（`partial`） |
| `:mods:copper` | 铜材料/氧化/打蜡与铜装饰内容包（`partial`） |
| `:mods:wood` | 13 个木材家族内容包（`partial`） |
| `:mods:stone` | 基础石材与砌体内容包（`partial`） |
| `:mods:deepslate` | 深板岩内容包（`partial`） |
| `:mods:tuff` | 凝灰岩内容包（`partial`） |
| `:mods:dripstone` | 滴水石内容包（`partial`） |
| `:mods:nether_stone` | 黑石/玄武岩/下界合金等材料内容包（`partial`） |
| `:mods:sandstone` | 砂岩内容包（`partial`） |
| `:mods:ocean_blocks` | 海洋建筑方块内容包（`partial`） |
| `:mods:end_blocks` | 末地建筑方块内容包（`partial`） |
| `:mods:amethyst` | 紫水晶内容包（`partial`） |
| `:mods:sculk` | 幽匿方块内容包（`partial`） |
| `:mods:earth` | 土壤/沉积/泥砖内容包（`partial`） |
| `:mods:minerals` | 矿物与资源链内容包（`partial`） |
| `:mods:equipment` | 工具/盔甲/装备内容包（`partial`） |
| `:mods:farming` | 作物/食物/烹饪内容包（`partial`） |
| `:mods:flora` | 野生植物/花卉/水生植物内容包（`partial`） |
| `:mods:workstations` | 工作站/容器/实用方块内容包（`partial`） |
| `:mods:biomes` | 主世界群系与气候群系源内容包（`partial`） |
| `:mods:deepfreeze` | Deep Freeze 内容包（`partial`） |

当 `modules/android/build.gradle.kts` 存在时，根 `settings.gradle.kts` 会自动包含 `:android`。Java
25 用于编译和单元测试。`gradle.properties` 为 AGP 9.5 / JDK 25 设置
`android.builtInKotlin=false` 和 `android.lint.toolchain.languageVersion=25`。

Java 源码按职责组织：根包 `dev.modvoxel.android` 包含
`MainActivity` 和包文档（`package-info.java`）；每个子包负责一项关注点：
`client` 包含 GL 线程门面/协调器（`GameRenderer`、`ClientSession`、`FrameLoop`、
`GlRenderCoordinator`、`UiCoordinator` 及其 UI 协作者、`AudioCoordinator`、
`BenchmarkCoordinator`）和 `AndroidLaunchOptions`；`render` 是 GLES 3.0 后端（包括
`GameShaders`）；`game` 拥有
玩家、快捷栏初始化、姿态/状态缓存与演示展示；`input` 拥有触控映射、
快照与 20 TPS 时钟；`ui` 拥有宿主视图、覆盖层绘制/输入、菜单几何、窗口
装饰与视口度量；`text` 拥有 IME 桥接、编辑器控制器、字形光栅化器与
告示牌编辑器；`audio` 拥有 `AudioTrack` 后端、流式输出与线程 CPU
统计；`mods` 拥有内置/运行时模组打包；`perf` 拥有基准测试与自适应画质
计算；`log` 将模组日志映射到 logcat。

`syncGlesShaders` Gradle 任务将
`modules/client-core/src/main/resources/modvoxel/shaders/gles` 中的每个文件复制到生成的 Android 资源
`assets/modvoxel/shaders/gles` 下。`GameShaders` 通过 `AssetManager` 加载这些文件，并将 `SceneShaders` 传给
`SceneRenderer`。`generateBundledModsResource` 任务将 active profile 选中的 22 个可加载模组根描述符按依赖顺序汇总为
`assets/modvoxel/bundled-mods.json`（10,672 B），作为 `BundledMods` 的唯一描述符来源，并由 `ContentProfile` 校验包集合。Android 模块直接复用共享着色器内容与生成的内置模组描述符。

## 2. 构建与安装

将 `JAVA_HOME` 设置为 Java 25 工具链，并将 `ANDROID_HOME` / `ANDROID_SDK_ROOT` 设置为 Android SDK。
在 Windows PowerShell 中：

```powershell
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-25.0.5.103-hotspot"
$env:ANDROID_HOME = "C:\BuildTools\Android"
$env:ANDROID_SDK_ROOT = "C:\BuildTools\Android"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
Set-Location C:\Projects\ModVoxel
```

构建、测试、lint 与安装：

```powershell
.\gradlew.bat :android:compileDebugJavaWithJavac :android:testDebugUnitTest :android:lint :android:assembleDebug --console=plain
adb install -r modules\android\build\outputs\apk\debug\android-debug.apk
adb shell am start -n dev.modvoxel.android/.MainActivity
```

规范的可复现安装包通过 `.\gradlew.bat :android:clean :android:assembleDebug` 生成
（当前大小与 SHA-256 见第 7 节）。

debug APK 输出到：

```text
modules/android/build/outputs/apk/debug/android-debug.apk
```

日志输出使用 `ModVoxel` logcat 标签：

```powershell
adb logcat -s ModVoxel:V AndroidRuntime:E
```

用于验证与本地化的可选启动附加参数：

```powershell
# Start a fresh registry-driven liquid showcase (separate demo save paths; not loaded from disk)
adb shell am start -n dev.modvoxel.android/.MainActivity `
  --ez modvoxel.demo true --es modvoxel.demoView water
# Other demoView values: underwater, lava, lava-inside

# Start with a bundled UI locale (English is the default)
adb shell am start -n dev.modvoxel.android/.MainActivity --es modvoxel.language zh_cn

# Optional quality preset (high is the default; auto/medium/low are also valid)
adb shell am start -n dev.modvoxel.android/.MainActivity --es modvoxel.quality medium

# Optional EGL swap interval override (defaults to the shared vsync setting, on)
adb shell am start -n dev.modvoxel.android/.MainActivity --ez modvoxel.vsync false

# Enable per-frame glGetError checks for diagnostics (off by default)
adb shell am start -n dev.modvoxel.android/.MainActivity --ez modvoxel.glCheck true

# Audio profiles: default low-memory (6 MiB cache / 32 voices), audio opt-out, full profile,
# and opt-in bounded/delayed background prewarm (short cues only, 24-cue / 1.5 MiB budget)
adb shell am start -n dev.modvoxel.android/.MainActivity --ez modvoxel.audio false
adb shell am start -n dev.modvoxel.android/.MainActivity --ez modvoxel.audioLowMemory false
adb shell am start -n dev.modvoxel.android/.MainActivity --ez modvoxel.audioPrewarm true

# Frame benchmark: logs PERF startup/summary lines and writes files/benchmark-last.txt
adb shell am start -n dev.modvoxel.android/.MainActivity `
  --ez modvoxel.benchmark true --ez modvoxel.demo false `
  --ei modvoxel.benchmarkFrames 120 --ei modvoxel.benchmarkWarmup 30
# Optional benchmark view: terrain/default (normal world) or a demo liquid view
adb shell am start -n dev.modvoxel.android/.MainActivity `
  --ez modvoxel.benchmark true --es modvoxel.benchmarkView water

# Verification-only startup screen extra (gameplay is the production default):
# title, worlds, settings, settings-video, settings-controls, settings-audio,
# settings-language, settings-accessibility, settings-mods, settings-about,
# pause, inventory, inventory-crafting, inventory-equipment
adb shell am start -n dev.modvoxel.android/.MainActivity `
  --es modvoxel.language zh_cn --es modvoxel.screen worlds

# Live drawable resize, portrait geometry, rotation and density checks without restarting
adb shell wm size 1280x720
adb shell wm size 1600x2560
adb shell wm size reset
adb shell wm density 480
adb shell wm density reset
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
adb shell settings put system user_rotation 0
adb shell settings put system accelerometer_rotation 1
```

`modvoxel.screen` 是用于在多种分辨率下演练共享 `TitleScreen`、
`WorldSelectScreen`、`SettingsScreen` 以及物品栏标签页的验证/预览辅助参数。Android 玩法
会直接在当前活动世界中开始；由于 Android 客户端只维护一个存档
（`files/saves/world.mvxw`），世界选择为只读。

## 3. 运行时架构

### 3.1 Activity 与绘制表面

`MainActivity` 是一个轻量的启动器/宿主生命周期门面。它请求沉浸式边到边
全屏、保持屏幕常亮、通过 `AndroidLaunchOptions` 解析启动附加参数，并让
`GameHostViews` 构建根 `FrameLayout`。`HostWindowChrome` 负责沉浸式系统栏设置、
短边刘海屏布局与安全区内边距提取。根视图包含：

- `GameSurfaceView`，一个配置为 EGL 上下文版本 3、
  RGBA8888/depth24/Stencil0 配置、`RENDERMODE_CONTINUOUSLY` 以及
  `setPreserveEGLContextOnPause(true)` 的 `GLSurfaceView`。
- `TouchOverlayView`，一个透明宿主，将绘制委托给 `TouchOverlayRenderer`
  （摇杆、操作按钮、左上角菜单按钮），并将多触点路由委托给
  `TouchOverlayInputHandler`/`TouchControls`，包括向模态 UI 的转发。
- 一个由 `AndroidTextInputBridge` 拥有的单像素隐藏 `EditText`，用于告示牌编辑器
  以及共享 UI 文本字段（设置/物品栏配方搜索、世界选择、聊天、对话框）的 IME 输入。
- 一个全屏加载 `TextView`，立即显示直到首个玩法帧渲染完成；
  运行时/图集/玩家初始化在后台线程运行，期间以简单的清屏帧和
  加载标签保持应用响应。
- 一个全屏错误 `TextView`；初始化或帧失败会被记录日志并显示在那里，
  向用户展示明确错误状态。

Manifest 不请求不必要的权限：没有网络、存储、相机、位置或
音频权限。GLES 3.0 特性保持 `required=true`，而触摸屏为可选。

`GameRenderer` 在创建上下文以及共享 `UiSettings.vsync` 值变化时，
使用 `EGL14.eglSwapInterval` 显式应用 EGL 交换间隔；基准测试时可用
`modvoxel.vsync false` 覆盖。`GameSurfaceView` 请求 RGBA8888/depth24/Stencil0 配置，
在支持时于暂停期间保留 EGL
上下文，保持屏幕常亮并持续渲染。

`GLSurfaceView` 拥有 EGL 显示、配置、表面、上下文与缓冲区交换。
`AndroidGlesFrame` 中的 `RenderFrame.present()` 将活动的缩放宽高地形目标刷新到
原生表面并记录呈现；实际的缓冲区交换由 `GLSurfaceView`
在 `GameRenderer.onDrawFrame` 返回后执行。截图在 `onDrawFrame` 返回前
于帧会话内通过 `glReadPixels` 读取。

#### 尺寸变化、方向、多窗口与安全区

Activity 不锁定固定方向：Manifest 声明
`android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|keyboard|density|uiMode"`
和 `android:resizeableActivity="true"`，且不覆盖 `screenOrientation`。因此，
旋转、手机/平板宽高比变化、分屏/折叠屏尺寸变化和 DPI 变化都会实时更新当前 drawable，
而不会重建 Activity 或 GL 上下文。`windowSoftInputMode="stateAlwaysHidden|adjustNothing"`
防止软键盘打开时 IME 调整或重启 GL 表面。客户端
通过共享响应式 `UiViewport` 同时支持横屏和竖屏布局；旋转
不会旋转或翻滚玩家相机（世界位置、偏航和俯仰保持不变），3D 视图
会填满新的表面宽高比。

`MainActivity` 安装根 `WindowInsets` 监听器（并处理 `onConfigurationChanged`），
将 Android 显示密度和安全区内边距转发给 `GameRenderer.setHostMetrics(...)`。
在 API 30+ 上，安全区为 `systemBars() | displayCutout()`；在 API 26–29 上，
则将系统窗口内边距与 `DisplayCutout` 安全区组合。Activity 请求短边刘海屏
布局（`LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`），使边到边渲染填满屏幕，
同时交互式共享 UI 通过 `UiViewport.safeRect()` 避开刘海区域。

`GameRenderer.onSurfaceChanged` 是唯一的尺寸变化钩子：

- 它接受最小化/占位表面的零尺寸，调整 `AndroidGlesSurface`、记录
  新尺寸，并在 `surfaceWidth <= 0 || surfaceHeight <= 0` 时跳过渲染；排队的 GL
  命令仍会执行，因此保存/关闭仍可及时响应。
- 当尺寸恢复为正时，它更新 GL 视口与表面尺寸，通过
  `AndroidViewportMetrics.viewport(...)` + `UiHost.setViewport(...)` 重建
  自适应 `UiViewport`，使合成缓存失效并刷新 IME 光标矩形。使用直接 SurfaceView
  缓冲区缩放时，`createUiViewport` 按缓冲区/视图比例补偿显示密度与
  安全区内边距，使虚拟 UI 画布与全尺寸视图布局保持一致。
- `SceneRenderer` 每帧读取帧宽/高，因此相机宽高比/投影、HUD/UI 布局、
  字体字形像素大小和截图尺寸都会自动跟随新尺寸。
- 尺寸变化时会取消活动的触控/UI 指针（`TouchControls.cancel()`、
  `UiHost.pointerRelease`），`TouchOverlayView.onSizeChanged` 会清除覆盖层指针状态。
- 直接表面缩放（默认）：`GameRenderer.applyRenderScale` 将所选缩放
  通过 `MainActivity.setSurfaceBufferScale` 发布，后者调用 `GameSurfaceView.setBufferScale`
  （缩放低于 `1.0` 时调用 `SurfaceHolder.setFixedSize`，原生缩放时调用 `setSizeFromLayout`）
  以及 `TouchControls.setHudScale`，使快捷栏命中测试将缩小后的 HUD 缓冲区映射回覆盖层视图
  像素。IME 光标/选区矩形在回报 Android 之前会从缓冲区像素缩放到全视图像素。
- `GameRenderer.createUiViewport` 调用感知 DPI 的重载
  `UiViewport.auto(width, height, effectiveUiScale, density, safeLeft, safeTop, safeRight, safeBottom)`。
  在 Android 上 `effectiveUiScale` 默认为 `UiViewport.AUTO_SCALE`，因此 Auto 缩放同时
  由帧缓冲区和 Android 显示密度推导；固定的 1x/1.5x/2x/3x 设置仍作为用户
  可选项，并受到上限约束，使虚拟画布不会低于 640x360。
- 共享 `UiHost` 公开 `setViewport(UiViewport)` 以进行实时更新（不存在单独的
  `updateViewport` 方法）；Android 直接使用该 API。因为 `SettingsScreen` 在更改 UI 缩放后
  也会应用其视口，`GameRenderer.applyUiSettings` 会将视口标记为脏，并在后续 GL 帧
  重新应用感知密度/安全区的视口，防止共享屏幕覆盖感知 DPI 的 Auto 缩放。

在 API 33+ 上，`MainActivity` 在 `onCreate` 中通过 `OnBackInvokedDispatcher` 注册
`OnBackInvokedCallback`，并在 `onDestroy` 中注销。调度器回调与 API < 33 的
`onBackPressed()` 回退都会调用同一个 `dispatchBack()` 方法，后者将
`GameRenderer.handleBackPressed()` 投递到 GL 线程。`onBackPressed()` 重写仅带有平台
回退所需的窄作用域 `@SuppressLint("GestureBackNavigation")` 注解。返回
行为保持不变：若告示牌编辑器已打开则关闭它，否则关闭当前暂停、物品栏
或设置界面，否则打开暂停菜单。

### 3.2 GLES 3.0 后端

`android.render` 使用 `android.opengl.GLES30` 实现 `render-api` 与 `client-core` 契约：

| 类 | 契约与行为 |
| --- | --- |
| `AndroidGlesBackend` | 验证当前 OpenGL ES 3.0+ 上下文并查询驱动限制（`GL_MAX_TEXTURE_SIZE`）；每个上下文创建一个设备 |
| `AndroidGlesDevice` | 实现 `ClientRenderDevice`；创建表面、VAO/VBO/EBO 网格、纹理、着色器和管线；启动帧会话；管理上传计时与可选 GL 错误检查；`onSurfaceChanged` 更新表面尺寸并提供零尺寸保护 |
| `AndroidGlesSurface` / `AndroidGlesFrame` | 跟踪 drawable 尺寸与逐帧索引；接受最小化/零尺寸表面的零维度尺寸，并返回零尺寸帧，由 `SceneRenderer` 直接关闭而不渲染；在获取/呈现时检查设备/表面状态 |
| `AndroidGlesMeshBuffer` | 拥有 VAO、VBO 和 EBO；根据 `VertexLayout` 配置顶点属性，上传静态/动态顶点数据和 `UNSIGNED_INT` 索引数据，实现零分配的 `updateRaw`，复用动态暂存缓冲区，并跳过未发生变化的动态 `MeshData` 上传 |
| `AndroidGlesShaderModule` | 编译顶点/片段 GLSL ES 300 源码，并在失败时报告编译日志 |
| `AndroidGlesPipeline` | 链接程序、解析 HUD/文本 uniform，将地形 uniform 缓存委托给 `GlesTerrainUniformCache`，缓存未变化的 `LiquidMaterialTable` 上传和一次性字体采样器绑定，并将管线剔除/深度/混合/拓扑状态委托给 `GlesPipelineState` |
| `AndroidGlesTexture` | 创建 RGBA8/R8/RG8 纹理，设置过滤/环绕模式，上传像素与 mipmap，复用暂存直接缓冲区，并在不复制整页的情况下实现 `updateTextureRaw` |
| `AndroidGlesFrameSession` | 显式实现地形/HUD/覆盖层/文本绘制命令以及 `setUnderwater`、`setWaterAnimation`、`setLiquidMaterials`；记录 `clear`、环境/水/液体状态、不透明/半透明地形绘制与 HUD/覆盖层/文本绘制；在区块绘制间缓存程序/状态/VAO 绑定，并将 PNG 截图委托给 `GlScreenshotWriter` |
| `GlesTerrainUniformCache` | 每个程序解析一次地形 uniform 位置，并跳过未变化的视图投影、相机、雾、日光、图集、时间、水和水下 uniform |
| `GlesPipelineState` | 应用描述符中的剔除/深度/混合/深度掩码状态，并将拓扑映射到 GLES 图元 |
| `GlScreenshotWriter` | 以有界水平条带读取默认帧缓冲区，将 RGBA 行转换为 ARGB，并通过 `Bitmap.compress` 写出 PNG，不依赖 AWT |
| `GameShaders` | 从 `AssetManager` 将四个共享 GLES 300 着色器资源加载到 `SceneShaders`；Gradle `syncGlesShaders` 任务从 `client-core` 复制它们 |
| `GlesObjects` | 设备、管线、纹理和截图共用的 GL 错误名称与对象删除诊断工具 |

`SceneRenderer` 通过这一个后端驱动区块网格构建、实体/粒子/覆盖层 UI 网格、地形、通用液体、
HUD 和 Unicode 文本。正常运行时不会每帧调用 `glGetError`；
`modvoxel.glCheck true` 会在 `GameRenderer`、设备上传和帧呈现中启用诊断检查，
将错误转换为 `RenderException`。

`AndroidGlesFrameSession` 从获取到的 `AndroidGlesFrame` 读取帧宽/高，因此 GL 视口与 PNG 截图尺寸跟随实时尺寸变化。Android 统一使用GLES 设备渲染缩放 `1.0`，由 `GameSurfaceView.setBufferScale` 直接调整 SurfaceView 缓冲区为 `round(view * scale)`；地形、HUD 和 UI 渲染到该缓冲区，再由 SurfaceFlinger 放大到完整视图，截图捕获缓冲区帧缓冲。`AndroidGlesSurface.resize` 接受非负尺寸（拒绝负值），共享 `SceneRenderer` 在 `beginFrame` 前跳过零尺寸。

### 3.3 客户端状态与循环

`GameRenderer` 是运行时在 GL 线程上的所有者。在首个成功创建的表面上，它会创建：

1. `AndroidGlesBackend` / `AndroidGlesDevice` / `AndroidGlesSurface`。
2. 一个上下文哨兵纹理，用于区分保留的上下文与新上下文。
3. 随后启动守护线程 `ModVoxel-init`，并在构建 CPU 侧游戏状态时
   渲染轻量加载帧：
   - `GameRuntime`，若存在则加载 `world.mvxw`，否则创建种子为 0 的世界。
   - 生成图集的同时，由出生点区块预加载线程并行生成出生点区块：
     `ProceduralAtlas.generate(blocks, fluids, entityTypes, items)`。
   - `BlockVisuals`、`AndroidPlayer`、`DayNightClock`、`TextRenderer`、共享 `UiSettings` /
     `UiKeybindings` / `UiHost` / `UiRegistry` 以及 UI 模型。
4. 当后台任务完成时，排队的 GL 线程命令发布该状态，并创建
   启用贪心网格构建、使用画质所选 worker/上传预算的 `ChunkRenderer`，
   以及使用 `GameShaders` 的 `SceneRenderer`。首个玩法帧随后启动基准测试时钟
   并隐藏加载视图。
5. 在后续上下文重建时，CPU 游戏状态已存在，因此只需从保留状态同步重建
   GL 资源、`ChunkRenderer` 和 `SceneRenderer`。

每帧流程：

- `GameLoopClock` 将经过的墙钟时间转换为 20 TPS 下的有界刻数，以及经钳制的帧
  增量。除非暂停界面或告示牌编辑器已打开，否则 `GameRuntime.tick()` 执行
  得到的刻数；基准测试插桩会将引擎刻调用耗时与 Android 包装耗时分开测量。
- `TouchControls.snapshot()` 提供摇杆轴、视角增量、按住的行动按钮、排队的破坏/放置
  边沿事件以及快捷栏选择；未变化的中性快照复用同一个不可变实例，仅视角
  拖动不会请求覆盖层重绘。`AndroidPlayer` 更新 `PlayerBody`，通过
  引擎 `BlockActions` 应用破坏/放置，并在 `ChunkRenderer` 中将受影响的区块标记为脏。
- `AndroidPlayer` 缓存眼睛/视角姿态、`SceneState`/快捷栏状态、HUD 状态与射线检测目标；
  `sceneState(atlas)` 和 `hudState(atlas)` 在相机姿态、选中槽位、物品栏堆叠、生命值、饥饿、氧气、
  护甲或累计经验确实变化之前返回缓存的不可变对象。HUD 状态条从共享 `PlayerBody` 读取生命、食物、氧气，
  按 HEAD/CHEST/LEGS/FEET 装备槽的 `armorPoints` 汇总护甲，并通过 `Experience` 曲线提供等级与经验进度。
  快捷栏填充使用有界 top-k 选择，避免对所有已注册物品排序。
- `GameRenderer` 按世界刻缓存 `EnvironmentState`，按眼睛姿态/刻缓存 `LiquidViewState`，
  还缓存目标 `SceneOverlay`/`TargetOverlay` 以及 HUD/模态 `UiCanvas`/`UiMesh`；单个可复用的
  `HudOverlaySource` 报告内容版本，当除限频 1 Hz 选中槽脉冲更新外没有变化时跳过重建 HUD
  （模态/调试/toast 帧每帧重建）。
- `UiHost.update(deltaSeconds)` 推进共享界面转场、指针交互动画、
  toast 与 tooltip。
- `DayNightClock` 提供环境时间；`SceneRenderer` 渲染地形、粒子、通用
  液体、HUD、模态 UI 与文本。
- `PlayerState` 被捕获到 `files/saves/player.properties`（`PlayerStateStore.FORMAT_VERSION = 2`）；世界状态通过
  `GameRuntime.save` 保存到 `files/saves/world.mvxw`。v2 文件保存位置/朝向/快捷栏/飞行/时间、生存字段
  `health`、`food`、`saturation`、`exhaustion`、`airSupply`、`dead` 以及可选 `hasRespawnPoint` +
  `respawnX/Y/Z`；读取严格校验 `formatVersion == 2`、数值有限性与生存范围，其他版本、损坏字段或缺失值
  返回空状态与诊断警告（无版本兼容迁移），保存经临时文件原子替换且不遗留临时文件。
- 热路径日志仅限状态转换和周期摘要；粒子数量变化不逐帧记录，
  `DebugHistory` 仅在调试覆盖层打开时记录。

`AndroidPlayer` 使用确定性资源 ID 排序从已注册的基础模组物品中初始化可放置的快捷栏条目
（有界 top-k 选择保留相同的快捷栏/存储结果），并确保共享 HUD 绘制至少九个槽位。

### 3.3.1 音频

`GameRenderer` 在后台游戏初始化期间使用 `AndroidAudioBackend` 异步初始化共享 `client-core`
程序化音频引擎；`AndroidAudioBackend` 是一个 `AudioTrack` 流式输出（`USAGE_GAME`、
16 位 PCM、48 kHz 立体声、`PERF_MODE_LOW_LATENCY` 带后备回退、约 50 ms 目标缓冲区），
报告系统默认路由。引擎使用与桌面相同的合成库、混音器、有界
缓存和 `GameplaySoundSink`，但默认使用**低内存配置**（6 MiB / 40 项
LRU 缓存，32 声道上限，长循环不常驻，正常空闲/静音快速路径）且**后台预热关闭**；
启动附加参数：`modvoxel.audio=false`（选择关闭）、`modvoxel.audioLowMemory=false`
（完整 16 MiB / 40 声道配置）、`modvoxel.audioPrewarm=true`（启用有界、延迟 1.5 秒、
24 条 cue / 1.5 MiB 预热）。`PERF runtime` 报告 `audioProfile`、缓存字节数/上限、
预热数量、声道预算和音频线程 CPU；UI 声音通过
`UiHost.setSoundSink` 连接，数据包/实体声音事件通过 `GameplaySoundSink.playEvent`/
`playEntityEvent`/`playEntityAmbient` 路由，引擎事件（`BlockBreakEvent`、`BlockPlaceEvent`、
`BlockUseEvent`、`ItemPickupEvent`、`FluidEnterEvent`）以及玩家
生命值/重生变化驱动玩法提示音；脚步由共享 `GameplaySoundSink.updatePlayerFootsteps`
在每帧按距离步幅触发，`EntityStepEvent` 保留给引擎方块行为使用。监听器跟随 Android 玩家眼睛/视角姿态，
`AmbientController` 从实时环境循环播放环境氛围与昼夜音乐。
`MainActivity.onPause` 调用 `GameRenderer.pauseAudio()`（暂停 `AudioTrack` 和混音器），
`onResume` 调用 `resumeAudio()`；关闭/失败时异步关闭引擎。音量
滑块与静音从共享 `UiSettings` 实时流向 `AudioSettings`。若 `AudioTrack`
初始化失败，客户端记录警告并静音继续运行。`AndroidAudioPerformanceTest`
显示游戏线程音频开销约 0.7 µs/帧（相对关闭音频的增量 <0.7 µs）、异步初始化以及
低内存缓存/声道边界；完整契约和测量见 [`docs/audio.md`](audio.md)。

### 3.4 通用液体与流体物理

Android 使用与客户端其余部分相同的通用液体模型，不包含硬编码的
液体方块 ID 或内容总量统计：

- `ProceduralAtlas.generate(blocks, fluids, entityTypes, items)` 接收流体注册表，因此
  `LiquidAppearance.forBlock(block, fluid, id)` 从 `FluidSettings` 推导类水、类熔岩和
  自定义流体调色板、雾色、着色、半透明度、发光与动画条带。
- `SceneRenderer` 读取 `ChunkRenderer.liquidView(eye)`（其使用 `LiquidState.viewAt` 与
  `LiquidAppearance`），并使用当前流体的雾色、密度、着色、环境光缩放、天空遮蔽标志
  以及平滑浸没 `strength` 构建 `UnderwaterState`。
- `SceneRenderer` 将 `ProceduralAtlas.liquidAtlas()` 元数据传给
  `AndroidGlesFrameSession.setWaterAnimation`。共享地形着色器对通用液体
  条带采样：每个液体材质组占据连续的动画帧，片段着色器
  根据液体 UV 推导材质组并按时间在相邻帧间插值。因此水、
  熔岩和自定义液体组无需 Android 专用着色器代码即可动画。
- `SceneRenderer` 还将图集的 `LiquidMaterialTable` 通过
  `AndroidGlesFrameSession.setLiquidMaterials` 传入。`AndroidGlesPipeline` 上传
  `uLiquidMaterialCount`、`uLiquidA[32]`、`uLiquidB[32]` 和 `uLiquidC[32]` 到两个地形
  管线（首次使用时），并在传入相同不可变表实例时跳过上传。
  因此 `LiquidMaterial.from(LiquidAppearance, FluidSettings)` 可在共享地形着色器中
  驱动逐流体的流动缩放/速度、不透明度、发光、脉冲、闪烁、焦散、热浪标志与动画 FPS，
  无需 Android 着色器分支或内容 ID 检查。
- `AndroidGlesFrameSession.setUnderwater` 将 `UnderwaterState.strength` 应用到地形
  `uUnderwater` uniform，并用当前流体的 `fogColor` 替换雾 RGB（与
  桌面 GL/GLES/Vulkan 会话一致）。`HudBuilder` 使用相同的 `UnderwaterState` 生成屏幕色调
  与暗角，因此水和熔岩产生不同的雾/色调行为。
- 流体运动、游泳、浮力、阻力、氧气消耗、溺水伤害、伤害性流体伤害、坠落伤害、床重生点、
  消耗品使用与自动重生都来自共享 `PlayerBody` 和引擎生存/流体系统。`AndroidPlayer`
  只提供 `TouchSnapshot` 输入，并读取 `PlayerBody.health()`/`foodLevel()`/`airSupply()` 与装备护甲点
  供 HUD 使用；`captureState`/`restoreState` 会保存并恢复 `PlayerState` v2 的完整生存与重生点字段。

### 3.5 共享 UI 集成与扩展点

Android 驱动共享 `client-core/ui` 框架，复用统一界面实现：

- `GameRenderer` 拥有持久的 `UiHost`，包含 `UiViewport`、`UiTheme`、`UiStrings` 以及
  共享 `TextRenderer`。暂停、物品栏和设置作为共享 `PauseScreen`、
  `InventoryScreenView` 和 `SettingsScreen` 实例压入。`modvoxel.screen` 可打开共享
  `TitleScreen`、`WorldSelectScreen`、`SettingsScreen` 标签页、暂停界面和物品栏标签页以进行验证。
  指针输入使用虚拟视口坐标通过 `UiHost.pointerPress` / `pointerMove` /
  `pointerRelease` 路由；返回/Escape 通过 `UiHost.key` 路由。
  尺寸变化时以感知 DPI/共享安全区的视口调用 `UiHost.setViewport(...)`。
- `InventoryScreen` 使用 `runtime.registries()`（完整的五参数构造函数）构造，
  因此共享配方书会枚举真实配方注册表并显示真实条目；合成/装备/物品栏标签页、
  配方搜索、分类筛选、分页和存储槽位都操作实时 Android 物品栏模型。
- 玩法目标为 `WorkstationMenu.isWorkstationBlock` 时，`AndroidPlayer` 记录打开请求并在 GL 线程
  推入共享 `ContainerScreen`/`ContainerModel`，复用真实 `WorkstationMenu` 与 `MenuSession`
  处理工作台/熔炉族/切石/砂轮/铁砧/锻造/织布/制图/制箭/讲台、附魔台、酿造台及箱子/通用容器，支持拖拽、丢弃、
  数字键快捷栏交换、切石结果选择、附魔候选选择与酿造进度及光标/临时输入回写。
- HUD 新增元素与界面通过 `UiOverlayComposer.paint(canvas, uiHost, text,
  hudState, debugInfo, debugHistory, uiRegistry)` 组合到可复用的 `UiCanvas`。
  `GameRenderer` 中单一可复用的 `HudOverlaySource` 实现缓存生成的 `UiMesh`，
  通过 `HudOverlaySource.version()` 报告版本，并仅在 HUD/物品栏/主题/语言/视口/调试
  状态变化时重建，而模态/告示牌/调试/toast 帧每帧重建；空闲 HUD 帧以 1 Hz
  刷新选中槽脉冲。基础快捷栏、准星、天体与水下屏幕色调
  仍来自 `SceneRenderer` 内的共享 `HudBuilder`；`HudOverlayRenderer` 添加状态条、
  耐久条、选中槽脉冲、副手、toast 以及其他共享 HUD 组件。
  `DebugOverlayView` 使用 `DebugHistory` 渲染 F3 覆盖层。
- `UiRegistry` 按客户端创建并传给 `UiOverlayComposer`，为未来模组注册的界面、
  HUD 元素、主题和按键绑定提供扩展点，而无需修改 Android 渲染代码。
- `UiSettings` 驱动主题、语言、减少动态效果、GUI/UI 缩放、FOV、渲染距离、视角
  灵敏度和 Y 轴反转。设置界面使用共享控件；受支持的显示设置会实时应用到
  宿主、玩家和区块渲染器。Android 未暴露的平台能力要么由共享设置界面禁用，
  要么记录为限制。
- 适配器边界有意保持狭窄：
  - 触控：`TouchOverlayView` -> `OverlayActions` -> `GameRenderer.onUiPointer` / `TouchControls`。
    覆盖层仅在其摇杆/按钮/菜单视觉实际变化时重绘；视角拖动和
    模态指针移动（此时覆盖层不绘制任何内容）不会使其失效。
  - 键盘/手柄/遥控：`GameRenderer.onUiKeyEvent(UiKeyEvent)` 和
    `GameRenderer.onUiAction(UiAction)` 将逻辑事件路由到 `UiHost`，供未来硬件
    接入使用。
  - IME：`AndroidTextInputBridge` 将 Android `InputConnection`/按键输入规范化为
    `AndroidImeEvent`；`GameRenderer.onImeEvent` 在 GL 线程应用它。它同时面向
    模态告示牌编辑器和获得焦点的共享 `UiTextFieldWidget` 实例（通过
    `UiHost.textInput(TextInputEvent)` / `UiHost.key(UiKeyEvent)`），镜像字段文本/选区，
    而不保留过期的 `Editable` 引用。程序化初始聚焦会聚焦隐藏编辑器而不强制
    弹出键盘；点击字段时才显示 IME。`setPreeditCursorRectangle(...)`
    通过 `CursorAnchorInfo`/`InputMethodManager.updateCursorAnchorInfo` 以帧缓冲区坐标
    报告活动字段/告示牌光标矩形，并在光标、文本、尺寸、视口和焦点变化时刷新。
  - 主题/本地化：`UiSettings` + `UiTheme` + `UiStrings`；可选的 `modvoxel.language`
    启动附加参数在启动时选择内置语言环境，标题界面的语言/主题快捷切换通过
    `uiSettings` 监听器实时应用。
  - 字体/字形：`AndroidGlyphSource` 和 `PaintGlyphRasterizer` 使用 Android `Typeface`、`Paint`
    和 `Canvas` 覆盖率位图实现共享字形光栅化契约。平台
    后备字体链覆盖拉丁文、CJK 以及其他系统支持的书写系统，而无需打包
    字体文件。
- 告示牌编辑器使用共享 `SignEditor` 模型，由 Android `AndroidSignEditor` 所有者与
  `SignEditorRenderer` 覆盖层负责。它由 `AndroidTextInputBridge`
  和隐藏 IME 编辑器驱动，保持独立于 `UiHost` 屏幕路径并复用同一编辑器模型。
- `modvoxel.screen=worlds` 验证预览中的 `WorldSelectScreen` 使用只读 `WorldAccess`
  访问当前 Android 存档（`world`、种子、大小、修改时间）；创建/加载
  操作会报告明确错误，因为 Android 客户端仅维护单一世界存储。

### 3.6 演示展示

`AndroidDemoShowcase` 是可选的 Android 专用验证辅助工具。它通过
`BlockSettings.liquid()`、`FluidSettings` 和 `LiquidAppearance.Kind` 从方块注册表
发现液体方块，并使用来自 `LiquidState` 的通用源状态在出生点附近构建水池。
它从不引用具体内容 ID 或数量。演示模式使用独立的
`demo.mvxw` / `demo-player.properties` 路径，并始终启动全新的展示世界，使每个
`modvoxel.demoView`（`water`、`underwater`、`lava`、`lava-inside`）都具有确定性；普通模式
继续使用 `world.mvxw` / `player.properties`。

### 3.7 性能插桩、画质与分辨率缩放

#### 基准测试插桩

`GameRenderer.configureBenchmark(enabled, measuredFrames, warmupFrames)` 由启动附加参数
`modvoxel.benchmark`、`modvoxel.benchmarkFrames`、`modvoxel.benchmarkWarmup` 以及可选的
`modvoxel.benchmarkView` 驱动。`AndroidPerfRecorder` 为纯 Java，使用预分配原始类型
数组累计测量窗口，然后记录日志并写出 `files/benchmark-last.txt`：

- `PERF startup`：`totalToFirstFrameMs`、`loadingFirstFrameMs`、`backgroundInitMs`、`glFinishMs`、
  `runtimeModsMs`、`atlasMs`、`playerMs`（细分为 `visualsMs`、`playerCtorMs`、
  `inventoryScreenMs`）、`uiInitMs`、`stateInitMs`、`chunkCreateMs`、`sceneCreateMs` 以及
  `firstFrameWorkMs`。
- `PERF fps` 与 `PERF frameMs`：avg/p50/p95/max（以及 min FPS），由帧起始间隔推导。
- `PERF ticks`：ticks/frame、每 tick 总毫秒数、引擎 `GameRuntime.tick()` 每 tick 毫秒数以及 Android 包装
  每帧毫秒数，另有 tick 阶段 avg/p95/max。
- `PERF phasesMs`：tick、input/player、UI 构建与场景渲染的 avg/p95/max。
- `PERF nestedMs`：区块上传时间（来自 `ChunkRenderer.uploadNanos()` 差值）、全部 GL 缓冲区/纹理
  上传时间，以及交换/vsync/呈现余量（`frameInterval - work`）。
- `PERF allocBytesPerFrame` / `allocCountPerFrame`：使用每线程 `Debug` 分配计数器，
  并细分 tick、input、render 与 UI 构建字节数。
- `PERF counts`：chunks、visible chunks、triangles、uploads、particles、mods、blocks、items、recipes。

预热帧不计入摘要；首个玩法帧记录启动计时。
`modvoxel.glCheck true` 启用诊断性 `glGetError` 检查，不影响正常帧。

#### 画质预设与直接表面缓冲区缩放

`AndroidQualityPreset` 定义四个预设；默认是 `HIGH`，保持原生分辨率、
渲染距离 6 的视觉输出：

| 预设 | 渲染距离 | 地形渲染缩放 | 每帧最大区块上传数 | 上传预算 | Worker 上限 |
| --- | --- | --- | --- | --- | --- |
| `high` | 6 | 1.0 | 8 | 2.0 ms | 默认 |
| `medium` | 5 | 0.75 | 6 | 1.5 ms | 2 |
| `low` | 4 | 0.5 | 4 | 1.0 ms | 1 |
| `auto` | 用户设置（默认 6） | 从 1.0 开始，在 `[0.5, 1.0]` 内自适应 | 6 | 1.5 ms | 默认 |

默认情况下，`medium`、`low` 和降低后的 `auto` 缩放使用**直接 SurfaceView 缓冲区缩放**：
`GameRenderer.applyRenderScale` 将 GLES 设备渲染缩放保持为 `1.0`，并请求
`GameSurfaceView.setBufferScale` 使用 `SurfaceHolder.setFixedSize` 将 SurfaceView 缓冲区大小设为
`round(view * scale)`。地形、HUD 和共享 UI 按该较小缓冲区的原生尺寸渲染，
由 SurfaceFlinger 放大到整个视图。
`GameRenderer.createUiViewport` 按缓冲区/视图比例补偿显示密度和安全区内边距，
使虚拟 UI 尺寸和命中目标与原生分辨率时保持一致；
`MainActivity.setSurfaceBufferScale` 将相同缩放提供给 `TouchControls.setHudScale` 用于快捷栏
命中测试，IME 光标矩形也会缩放回全视图坐标。缩放为 `1.0` 时
（包括 `high`），SurfaceView 使用其布局尺寸，因此渲染和 UI 保持原生。

在 drawable 尺寸变化（`onSurfaceChanged`）或尺寸为零/最小化时，直接缩放会根据新视图尺寸重新计算 SurfaceView 固定缓冲区大小、更新虚拟 UI 视口并取消指针状态。`AndroidViewportMetrics` 测试覆盖多分辨率与密度下的视口计算和缩放后快捷栏命中测试；模拟器 Medium 运行已验证 `2560x1600` 视图通过 `1920x1200` 缓冲区渲染，以及实时竖屏调整为 `1600x2560` 后通过 `1200x1920` 渲染，包括快捷栏点击、视角/摇杆输入和共享物品栏模态触控，且无渲染器错误。

`AndroidQualityGovernor` 为纯 Java，并带有确定性测试。在 `auto` 模式下，
它会在 15 个宽限帧后按 12 帧窗口平均帧时间；当一个窗口的平均帧时间
高于 18 ms 时将缩放降低 0.125，当连续四个窗口低于 14 ms 时提高缩放，
并使用 1 个窗口的冷却。只有在缩放达到 0.5 下限后，持续缓慢才会
将渲染距离降低一格（最低 4 个区块，或若配置的初始距离更小则取该值），
并使用 1 个窗口的冷却；快速恢复需要更长的快速连续窗口。死区、
连续窗口要求与冷却时间可防止振荡。当前预设持久化在
`SharedPreferences`（`modvoxel_android/quality`）中。左上角 `Q` 按钮按
`High -> Medium -> Low -> Auto -> High` 循环并显示 toast；启动附加参数 `modvoxel.quality`
为单次运行选择预设。

#### Android 热路径优化

- **帧/UI**：复用 `UiCanvas`/`UiMesh`/`HudOverlaySource`/`SceneOverlay`/`TargetOverlay`，
  带 1 Hz 空闲脉冲节流的缓存 HUD/UI 网格，无逐帧匿名内部类，
  仅在调试可见时创建 `DebugInfo`，缓存环境/液体视图，并对 `glGetError` 进行门控；
  直接 SurfaceView 缓冲区缩放避免额外离屏合成。
- **玩家/输入**：缓存姿态、`SceneState`、`HudState`、`MoveInput` 与射线检测目标；有界
  top-k 快捷栏选择；中性 `TouchSnapshot` 复用；仅视觉变化的覆盖层失效；模态
  覆盖层转发而不重绘。
- **GLES**：跨区块绘制缓存程序/管线状态与 VAO；每帧一次矩阵转换；
  缓存未变化的地形 uniform（视图投影、相机、雾、日光、水与
  水下）；缓存 `LiquidMaterialTable` 标识；缓存字体采样器绑定；零分配的
  `updateRaw` 网格上传（复用动态暂存缓冲区，并为静态区块网格使用一个设备
  暂存上传缓冲区）；`updateTextureRaw` 字形更新复用字节暂存缓冲区；
  跳过未变化的动态网格上传；缓存 uniform 位置。
- **启动**：CPU 运行时/图集/玩家/UI 创建在可见加载标签后面的守护线程上运行；
  出生点区块预加载与图集生成并行执行；GL 线程只执行
  最终的 GL 资源/管线创建。初始化进行中会渲染首个加载帧；
  `onGameReady` 在首个玩法帧隐藏加载视图。
- **上下文/EGL**：显式应用交换间隔，在支持时保留上下文，使用哨兵纹理区分保留/丢失的上下文，并在尺寸/缩放变化时重新计算固定大小 SurfaceView 缓冲区与 UI 视口。

## 4. 控制

透明覆盖层提供所有控制；在沉浸式模式下，Android 系统状态栏和导航栏
会隐藏。

| 控制 | 操作 |
| --- | --- |
| 左侧虚拟摇杆 | 前进/后退/左右移动（飞行时水平飞行） |
| 右侧按钮外拖动 | 偏航与俯仰视角，俯仰受限 |
| `NEXT` | 循环切换选中的快捷栏槽位 |
| `PLACE` | 在目标方块的相邻面放置所选方块，或为告示牌方块打开告示牌编辑器 |
| `BREAK` | 通过 `BlockActions` 破坏目标方块 |
| `UP` | 跳跃/上升；双击切换飞行模式 |
| `DOWN` | 飞行时下降，地面时潜行 |
| `FLY` | 切换飞行模式 |
| 底部 HUD 快捷栏点击 | 选择对应槽位（0-8） |
| 左上角 `II` | 打开共享暂停界面（继续、设置、截图、切换飞行、保存并退出、退出） |
| 左上角 `INV` | 打开共享物品栏/合成/装备界面 |
| 左上角 `DBG` | 切换共享调试覆盖层 |
| 左上角 `Q` | 循环切换 Android 画质预设（`High -> Medium -> Low -> Auto -> High`），持久化并显示 toast |
| Android 返回键/Escape | 关闭当前界面/告示牌编辑器，或打开暂停界面 |

触控输入独立跟踪指针 ID，因此摇杆和视角拖动可以同时工作。
`ACTION_CANCEL` 释放所有指针绑定并取消待处理的边沿事件。当共享 `UiHost`
界面或告示牌编辑器打开时，`TouchOverlayView` 将指针 ID 和坐标转发给
模态 UI 适配器；玩法输入暂停。在竖屏/高视口中，行动按钮组
使用稍小的半径，并抬高到 HUD 快捷栏预留区域之上，使按钮命中圆与
快捷栏不重叠；`TouchOverlayView.onSizeChanged` 和 `GameRenderer` 在
drawable/方向变化时取消活动指针。视角灵敏度会在配置变化时按新的显示
密度重新缩放。触控坐标以归一化视图坐标从覆盖层出发，使用实时表面尺寸
转换为帧缓冲区像素，再通过当前 `UiViewport` 转换为虚拟 UI
单位，使尺寸变化后命中目标保持对齐。使用直接表面缓冲区缩放时，
归一化视图坐标通过缩放后的缓冲区尺寸与补偿后的 `UiViewport` 转换，
同时 `TouchControls.setHudScale` 将快捷栏命中从缩小后的 HUD 帧缓冲区映射回
覆盖层视图像素。

## 5. 线程与上下文丢失模型

初始化完成后，GL 线程拥有游戏运行时、世界、玩家、CPU 网格/图集、`UiHost` 以及每个 GL 对象。
在首次上下文上，守护线程 `ModVoxel-init` 创建运行时、
图集、`BlockVisuals`、玩家、文本渲染器和 `UiHost`，同时一个短生命周期出生点预加载线程
在图集生成期间生成出生点区块；通过命令队列发布回 GL 线程
会建立必要的 happens-before 关系。UI 线程拥有 Android 视图与隐藏 IME 编辑器。
跨线程操作使用单个 `ConcurrentLinkedQueue<Runnable>`，在每个 `onDrawFrame` 开头消费：

- 菜单按钮点击、模态指针点击、UI 按键/动作事件和返回按压都会作为命令入队。
- 来自 `AndroidTextInputBridge` 的 IME 事件会作为命令入队。
- `MainActivity.onPause` 调用 `GameRenderer.saveBlocking`，它排队一次保存并在
  有界超时内等待。完成时调用 `shutdownBlocking`，它会保存、关闭 GL 资源和运行时，
  并在有界超时内等待。
- 来自 GL 线程的 UI 更新通过 `Activity.runOnUiThread` 回传。

### 上下文处理

`onSurfaceCreated` 在每个新的 EGL 上下文上运行。如果之前的设备存在，`GameRenderer` 会用
`glIsTexture` 检查哨兵纹理：

- 相同的保留上下文：之前的 GL 对象按常规关闭。
- 新的/丢失的上下文：过期句柄会被丢弃，而不通过新上下文关闭；随后使用当前
  `UiSettings` 渲染距离和画质预设重建后端、设备、表面、`ChunkRenderer` 和 `SceneRenderer`。
- 首次后台初始化运行期间，加载帧清空原生表面并显示加载标签；
  当初始化命令在 GL 线程上运行时，创建 `ChunkRenderer` 和
  `SceneRenderer`，并在首个玩法帧后隐藏加载标签。如果初始化失败，会记录失败日志、
  隐藏加载标签并显示全屏错误视图。

`GameRuntime`、世界、`AndroidPlayer`、图集、文本渲染器、`UiHost` 与 UI 状态在
GL 资源重建后仍保留；`ChunkRenderer` 会在新上下文上重新上传地形网格。
存档文件和玩家状态独立于 GL 生命周期。截断或损坏的 `world.mvxw`
会导致记录 `WorldStorageException` 日志并显示可见错误界面；客户端拒绝静默
替换该存档。

`onSurfaceDestroyed` 将 drawable 标记为不可用、清除触控状态并排队取消 UI 指针；
`onSurfaceCreated` 仍负责上述哨兵/上下文丢失路径。在
`onSurfaceDestroyed` 与新的正尺寸 `onSurfaceChanged` 之间会跳过渲染；当正尺寸
恢复时，会刷新表面/设备/缓冲区缩放/视口/UI/IME 状态，而不会
重建运行时。旋转、`wm size`、折叠屏/分屏尺寸变化和 `wm density` 会作为实时
`onSurfaceChanged`/`onConfigurationChanged` 更新处理（Manifest `configChanges` 防止 Activity
重建），因此 GL 上下文和运行时保持存活。`onSurfaceChanged` 接受零尺寸，
在零尺寸时跳过渲染但仍消费排队命令，并在 EGL 上下文确实丢失时
通过已有的上下文哨兵路径重建 GPU 资源。单元测试覆盖
零尺寸 `AndroidGlesSurface` 帧与拒绝负尺寸；模拟器在单一持续进程中演练了实时
调整尺寸/旋转/密度，且无渲染器错误。

## 6. 模组加载与内容

22 个可加载内置内容包（`modvoxel.base` 与 21 个内容家族主题包：`color`、`copper`、`wood`、
`stone`、`deepslate`、`tuff`、`dripstone`、`nether_stone`、`sandstone`、`ocean_blocks`、
`end_blocks`、`amethyst`、`sculk`、`earth`、`minerals`、`equipment`、`farming`、`flora`、
`workstations`、`biomes`、`deepfreeze`）以及共享 `mods:kit` 库都作为普通依赖编译进 APK。
当前 23 包 profile 的 `status` 为 `migration`，`base` 为 `partial`、`kit` 为 `complete`、21 个
主题包全部为 `partial`。`generateBundledModsResource` 从 22 个模组的
`modvoxel.mod.json` 生成 `assets/modvoxel/bundled-mods.json`（10,672 B；校验版本、依赖顺序、
重复 id、未知字段与 `ContentProfile` 包集合），`BundledMods` 从该资源读取预加载
`ModDescriptor` 列表（按依赖顺序），并将每个 `PreloadedModSource` 包装在轻量 `ModSource` 适配器中，
使 origin 报告不调用 Android 启动类加载器不支持的 `ClassLoader.getName()`。描述符的唯一来源是
生成资源，Java 代码中不保存元数据副本。22 个内容包共提供 95 个资源文件（137,582 B，含 22 个
根描述符与 73 个数据表 TSV），`mods:kit` 另提供 `modvoxel.kit/data/shapes.tsv`（1,725 B）。
`AndroidMods` 首先返回所有内置源，为运行时包保留所有内置模组 ID，然后追加在 `files/mods` 中
发现的运行时包。

`AndroidModLogFactory` 将 `ModLog` 级别映射到 `ModVoxel` 标签下的
`android.util.Log`；共享模块不需要使用 `System.Logger`。app 入口点
`GameRuntime.open(options, sources, logFactory)` 和
`GameRuntime.load(options, saveFile, sources, logFactory)` 是增量重载，接受
预加载源与日志工厂，同时保留现有 JVM API。

运行时模组包由 `AndroidModPackageScanner` 验证，解压到 app 代码缓存，
并使用 `DexClassLoader` 按包加载；只接受包含 `classes*.dex` 的
预 dex 化包。每个包是 `files/mods` 的直接子项：一个非隐藏 `.mvmod` ZIP，或一个
包含恰好位于根目录的 `modvoxel.mod.json` 以及 `classes.dex`、`classes2.dex` 等条目的解包
目录；符号链接、嵌套路径、重复 ID 与内置 ID 都会被拒绝。验证采用快速失败
并指出包名与原因。被接受的包按 SHA-256 内容寻址存放在
`code_cache/mods/<id>-<fingerprint>`，并在 `code_cache/mods-opt` 下为每个版本建立
优化的 dex 目录；每次加载尝试都会打开新的 `DexClassLoader`，其父加载器是宿主
应用加载器。跨 22 个可加载内容包（`base` 与 21 个内容家族主题包）及共享 `mods:kit` 库的内置内容集合
（与桌面共享）包含水与熔岩流体以及 `lava`/`obsidian` 内容。当前合并注册统计、路径匹配覆盖率与各系列
表格维护在 [`content-parity-26.4.1.md`](content-parity-26.4.1.md) 中，完整主题目录与归属规则见
[`content-themes.md`](content-themes.md)。APK 加载全部 22 个可加载内容包及 `mods:kit` 库，
`BundledMods` 与 `ContentProfile`/`ContentOwnership` 运行期校验已接入；运行时从注册表记录实时
注册总量，不使用硬编码内容常量。

## 7. 验证证据

以下内容已在开发机上使用 JDK 25 工具链和 `ANDROID_HOME=C:\BuildTools\Android` 验证。

### 构建与测试

| 检查项 | 结果 |
| --- | --- |
| `./gradlew clean build verifyContentPacks verifyThemeOwnership verifyVersionMetadata --console=plain`（JDK 25，Gradle 9.9.4） | `BUILD SUCCESSFUL`；**344 个可执行任务**（333 executed、11 up-to-date）；**459 项测试**，0 失败 / 0 错误 / 0 跳过；Android **30 项测试**，0 失败；Android lint **0 错误 / 7 警告**；**33/33 个模块资源校验通过**；clean debug APK `modules/android/build/outputs/apk/debug/android-debug.apk`：**2,451,413 字节**，SHA-256 `e47e8f22dcf2f3f99e14e6e96b856d32787d856b535acf61d4425b1b46526e53`；未签名 release APK **1,666,604 字节**，SHA-256 `7682bcb3e22d22b5c30d88ad9ef7dc58fb617a3388c7f1d25465567d91b21931` |
| `./gradlew :android:testDebugUnitTest :android:lint :android:assembleDebug`（JDK 25，Gradle 9.9.4） | `BUILD SUCCESSFUL`；Android **30 项测试**，失败 0；lint **0 错误 / 7 警告**；clean debug APK **2,451,413 字节**，SHA-256 `e47e8f22dcf2f3f99e14e6e96b856d32787d856b535acf61d4425b1b46526e53` |
| `./gradlew :app:test`（增量运行时入口） | `BUILD SUCCESSFUL`；`AppCommandLineTest`（1）、`ContentOwnershipTest`（1）与 `GameRuntimeTest`（4）共 **6 项测试**，包含水扩散/下落、profile 与 ownership 运行期校验 |

Android 测试类：`BundledModsTest`（3）、`AndroidAudioBackendTest`（1）、
`AndroidAudioPerformanceTest`（1）、`AndroidPlayerTest`（6）、`DayNightClockTest`（1）、
`PlayerStateStoreTest`（1）、`GameLoopClockTest`（1）、`TouchControlsTest`（3）、
`TouchControlsCachingTest`（1）、`AndroidModPackageScannerTest`（3）、`ModPackageCacheTest`（2）、
`AndroidPerfRecorderTest`（1）、`AndroidQualityGovernorTest`（1）、`AndroidQualityPresetTest`（1）、
`AndroidTextInputControllerTest`（1）、`AndroidViewportMetricsTest`（2）以及
`AndroidGlesSurfaceTest`（1），共 **30 项测试**。Android 测试覆盖触控/指针映射与快照复用、固定步长刻进、快捷栏选择、玩家移动/动作/流体生存/消耗品/坠落伤害/床重生点/HUD（生命、饥饿、氧气、护甲）与状态缓存、共享工作站打开请求与容器/交易界面数据流、`PlayerStateStore` v2 往返及非 v2/损坏字段拒绝、生成的 bundled 模组资源读取/严格校验、运行时模组包验证/缓存、IME 文本控制器、DPI 安全区视口与坐标映射、零尺寸表面帧与负尺寸拒绝、音频后端与性能、基准摘要，以及画质预设/调速器的滞回、冷却、宽限帧和最小边界行为。内容数量与 ID 从注册表发现；Android 代码或测试中没有硬编码的基础内容总量或具体液体 ID。

### APK 检查

当前 clean debug APK（versionCode `1`，versionName `0.1.0`，内嵌 `modvoxel/version.properties` 为 `0.1.0`）：

- 路径：`modules/android/build/outputs/apk/debug/android-debug.apk`
- 大小：`2,451,413` 字节
- SHA-256：`e47e8f22dcf2f3f99e14e6e96b856d32787d856b535acf61d4425b1b46526e53`
- Debug 签名；**未签名 release APK：** `modules/android/build/outputs/apk/release/android-release-unsigned.apk` — **1,666,604 字节**，SHA-256 `7682bcb3e22d22b5c30d88ad9ef7dc58fb617a3388c7f1d25465567d91b21931`；versionCode `1`、versionName `0.1.0`、内嵌 `modvoxel/version.properties` 为 `0.1.0`。
- 复现：`./gradlew clean build verifyContentPacks verifyThemeOwnership verifyVersionMetadata --console=plain`（JDK 25，Gradle 9.9.4；证据位于 `.work/round4-final/`）；（30 项 Android 测试，0 失败，lint 0 错误 / 7 警告）。
- 组成：debug APK 含 25 个 DEX 文件，未签名 release APK 含 2 个 DEX 文件（`unzip -l`，已在当前 APK 上验证）；归档包含 135 个资源条目（589,900 B），其中包括 `assets/modvoxel/bundled-mods.json`（10,672 B，22 个模组）、`assets/modvoxel/shaders/gles/` 与 `modvoxel/shaders/gles/` 下的八个共享着色器文件（双路径共 16 个条目）、75 个模组/归属数据 TSV（74 个内容模组 TSV 与 1 个生成的归属表）、23 个 UI/图标/字形资源以及 `modvoxel/version.properties`（`0.1.0`）。全部 22 个可加载内容包及 `mods:kit` 类均已打包；内置模组描述符的唯一来源是 `generateBundledModsResource` 生成的 `assets/modvoxel/bundled-mods.json`，Java 代码中不保存描述符副本，`BundledMods` 结合 `ContentProfile` 与 `ContentOwnership` 校验包集合。

`clean` 构建是规范的打包结果，APK 包含所有必需的 Android、基础模组、文本/IME、
通用液体、共享 UI 与性能类，已通过 `dexdump` / `unzip -l` 检查。

`aapt2 dump badging` 报告：

```text
package: name='dev.modvoxel.android' versionCode='1' versionName='0.1.0'
compileSdkVersion='37'
minSdkVersion:'26'
targetSdkVersion:'37'
launchable-activity: name='dev.modvoxel.android.MainActivity'
uses-gl-es: '0x30000'
```

`dexdump`/DEX 字符串检查确认 APK 包含 `dev.modvoxel.mods.base.BaseMod`、Android 客户端类
（`MainActivity`、`AndroidModLogFactory`、`AndroidGlesPipeline`、`AndroidQualityGovernor`）
以及共享 UI/文本/液体类。`unzip -l` 确认 135 个资源条目（589,900 B）：
`assets/modvoxel/bundled-mods.json`（10,672 B，22 个模组）、`assets/modvoxel/shaders/gles/` 与
`modvoxel/shaders/gles/` 下的八个共享着色器文件（`terrain`、`hud`、`overlay` 和 `text`
顶点/片段阶段，双路径共 16 个条目）、75 个模组/归属数据 TSV（74 个内容模组 TSV 与 1 个生成的归属表）、23 个 UI/图标/字形资源以及 `modvoxel/version.properties`
（`0.1.0`）。`aapt2 dump badging` 确认包名、API 级别、可启动 Activity、
`uses-gl-es: '0x30000'` 以及可选触摸屏特性。

### 性能基准测试结果

以下为 API 35 `airlink-api35` x86_64 AVD 上的参考基准记录，使用 `-gpu swiftshader_indirect`，默认视口 2560x1600、预设 `high`（渲染距离 6、渲染缩放 1.0、原生渲染）、30 帧预热 / 240 帧测量；原始日志位于 `.work/android-perf-max/`。最终构建内容规模为 22 个可加载内容包、1314 个方块、1691 个物品、1079 个配方、1224 个战利品表、56 个方块实体类型；当前 clean APK 与最终构建/测试结果记录在上方以及 `docs/testing.md` 中。

| 配置 | FPS avg / p50 / p95 / max | 帧时间 ms avg / p50 / p95 / max | 场景 avg | 交换余量 avg | 分配 B/frame | 内容 |
| --- | --- | --- | --- | --- | --- | --- |
| High，2560x1600，30/240 | 25.01 / 24.67 / 28.57 / 30.03 | 40.23 / 40.51 / 45.22 / 57.25 | 2.71 ms | 36.47 ms | 8,107 | 169 chunks / 148 visible / 122,898 tris |
| High，2560x1600，稳定 120/180 | 25.20 / 24.98 / 28.02 / 28.88 | 39.87 / 39.98 / 43.39 / 65.46 | 1.36 ms | 37.61 ms | 3,031 | 169 / 148 / 122,898 |
| High，2560x1600，audio off | 25.26 / 24.98 / 28.96 / 33.44 | 39.86 / 40.01 / 44.99 / 50.92 | 2.53 ms | 36.21 ms | 7,922 | 169 / 148 / 122,898 |
| High，2560x1600，vsync off | 25.13 / 25.05 / 28.65 / 32.71 | 40.09 / 39.91 / 45.40 / 60.11 | 2.70 ms | 36.42 ms | 7,917 | 169 / 148 / 122,898 |
| Medium，2560x1600 | 34.49 / 33.74 / 45.43 / 50.95 | 29.47 / 29.64 / 35.92 / 41.50 | 1.95 ms | 26.67 ms | 2,844 | buffer 1920x1200; RD 5; 121 / 112 / 104,772 |
| Low，2560x1600 | 48.10 / 46.25 / 64.65 / 76.81 | 21.59 / 21.60 / 28.45 / 37.80 | 1.77 ms | 19.07 ms | 13,446 | buffer 1280x800; RD 4; 81 / 82 / 91,486 |
| Auto，2560x1600 | 44.73 / 42.11 / 61.91 / 170.20 | 26.61 / 23.72 / 33.01 / 493.28 | 4.30 ms | 21.55 ms | 40,226 | buffer 1280x800; RD 4; 81 / 82 / 91,486 |
| High，1280x720 | 46.31 / 44.72 / 61.82 / 76.95 | 22.43 / 22.33 / 28.74 / 37.18 | 2.64 ms | 18.98 ms | 6,961 | 169 / 155 / 133,222 |
| Medium，1280x720 | 53.55 / 54.44 / 69.20 / 84.28 | 19.36 / 18.36 / 26.33 / 39.76 | 2.55 ms | 16.00 ms | 13,385 | buffer 960x540; RD 5; 121 / 117 / 114,274 |
| High，1920x1080 | 35.08 / 34.69 / 43.92 / 51.51 | 28.89 / 28.82 / 34.16 / 38.13 | 2.31 ms | 25.79 ms | 7,383 | 169 / 155 / 133,222 |
| Low，1920x1080 | 56.38 / 56.59 / 74.76 / 98.27 | 18.31 / 17.64 / 25.30 / 31.98 | 2.07 ms | 15.51 ms | 5,972 | buffer 960x540; RD 4; 81 / 83 / 99,066 |
| Medium，1600x2560 竖屏 | 41.81 / 41.90 / 48.07 / 52.27 | 24.18 / 23.86 / 27.78 / 44.17 | 1.95 ms | 21.48 ms | 2,616 | buffer 1200x1920; RD 5; 121 / 69 / 62,214 |

直接表面缩放为 Medium、Low、Auto 提供当前 2560x1600 吞吐：
Medium 34.49 FPS，Low 48.10 FPS，Auto 44.73 FPS。High 保持原生分辨率并受模拟器合成器限制；
参考运行稳定 25.20 FPS、30/240 运行 25.01 FPS，High 在 1280x720 下为 46.31 FPS。Auto 运行记录了缩放步进
`1.0 -> 0.875 -> 0.75 -> 0.625 -> 0.5`，随后渲染距离 `6 -> 5 -> 4`，并包含一次
493 ms 宿主/存储异常值（5 次 GC，694 ms）；FPS 中位数为 42.11。

排除呈现的稳定 High 应用工作约为 **2.25 ms/帧**（tick 0.38 ms、
input 0.41 ms、UI 构建 0.10 ms、场景 1.36 ms；0.79 ticks/帧、0.48 ms/tick、引擎 0.39 ms/tick、
包装 0.07 ms/帧），分配 3,031 B/帧与 38 objects/帧，且零 GC。交换/呈现
余量在 2560x1600 下为 37.61 ms，在 1920x1080 下为 25.79 ms，在 1280x720 下为 18.98 ms；
这是 SwiftShader 模拟器合成器下限，并主导 High FPS。音频默认使用低内存
配置且后台预热关闭：开启音频的 High 运行在音频线程上测得约占单核 CPU 的
2.7-3.3%、堆内存约 57 MB、两次 GC 以及一次初始欠载（24.10-25.01 FPS）；关闭音频测得
25.26 FPS，因此剩余差异在运行间方差范围内。关闭 vsync 测得 25.13 FPS
（`EGL swap interval=0 requested=false applied=true`），确认模拟器下限与 vsync 量化无关。

High 2560 参考运行启动：加载帧可见 **151.94 ms**；到首个玩法帧总计
**7,700 ms**（后台初始化 7,371 ms：运行时/模组 4,324 ms、图集 1,094 ms、玩家/视觉
1,867 ms（其中 `BlockVisuals` 1,838 ms）、UI 40 ms、音频初始化 26 ms、区块渲染器 68 ms、场景
渲染器 47 ms、GL 完成 120 ms）。该宿主上其他最终运行范围为 5.2-7.7 秒；最大的
剩余项是共享运行时/模组初始化以及 `BlockVisuals`/图集构建。

### 模拟器运行时验证

`airlink-api35` x86_64 AVD 使用 SDK 模拟器以无窗口方式启动。宿主模拟器在反复长时间
SwiftShader 会话后偶尔以 `0xC0000005` 退出；每个记录的验证运行均在宿主重启前完成。

`.work/android-perf-max/` 下的参考基准与直接表面缩放验证：

- `final-clean-high-2560.log` / `final-clean-high.png`：debug APK 在 GLES 3.0
  （SwiftShader）上启动，加载内置内容与运行时模组，`renderScale=1.0`、`quality=high`，平均 25.01 FPS（30/240），无
  `FATAL`/渲染器错误。
- `final-medium-main.png`、`final-medium-slot1.png`、`final-medium-moved.png`、
  `final-medium-touch.log`：Medium 直接缓冲区 1920x1200 对应 2560x1600 视图（`UI viewport`
  虚拟 1280x800，缩放 1.5）。点击第二个 HUD 快捷栏槽位选中了槽位 1；右侧
  视角拖动将偏航从 `35.0 -> 14.315`、俯仰从 `-18.0 -> -12.09` 改变；左侧摇杆拖动将
  脚部 x/z 从 `8.5/8.5` 移动到 `7.97/7.3`，进程 PID 相同（`5254`）。
- `final-medium-inventory.png` / `final-medium-ui.log`：在视图坐标 `230,95`
  点击屏幕上的 `INV` 按钮，在直接缩放缓冲区下打开了共享物品栏模态（`modal=INVENTORY`）；
  屏幕渲染了完整的存储/快捷栏网格与中文标签。
- `final-medium-portrait.png` / `final-medium-resize.log`：同进程内实时执行
  `wm size 1600x2560`，将固定缓冲区重新计算为 1200x1920，虚拟视口为 800x1280（缩放
  1.5，REGULAR），触控布局保持完整且无渲染器错误。
- `final-*.log`：High/Medium/Low/Auto、1280x720、1920x1080、竖屏、
  audio-off 与 vsync-off 的参考基准记录，位于 `.work/android-perf-max/` 下。

当前尺寸变化/UI 模拟器验证使用同一 AVD 和 `-gpu host`（AMD Radeon 860M，
OpenGL ES 3.1 translator），证据位于 `.work/android-resize/`。以下验证覆盖共享 UI、IME、
尺寸变化与持久化路径：

- clean APK 以中文（`zh_cn`）启动，捕获了渲染后的中文玩法
  界面（`startup-2560x1600.png`）、存储/快捷栏物品栏、带分页/搜索/筛选与配方行的
  已填充本地化配方书（`inventory-crafting-zh-2560x1600.png`），以及
  无空白面板的合成/装备界面。
- 实时尺寸变化（`resize-1280x720.log`、`gameplay-1280x720.png`）记录了
  `Surface changed: 1280x720` 与 `UI viewport ... scale=2.0 virtual=640.0x360.0 COMPACT`，且无
  渲染器错误。`save.log` 记录了 `Saved world` 与 `Saved player state`；`cold-restart.log`
  记录了 `Loaded world` 与 `Restored player state`，位置/偏航/俯仰/槽位/时间相同。
  `apk-sha256.txt`、`install.log`、`startup-intent.log`、`inventory-open.log`、`crafting.log` 和
  `cold-restart.png` 位于 `.work/android-resize/`。

- 共享 `UiHost` 在原生 2560x1600 和实时调整尺寸下：暂停、物品栏、合成和
  装备界面均以中文渲染；通过将 `runtime.registries()` 传入 `InventoryScreen`
  修复了配方书，显示已填充的有序/无序配方书，滚动容器中带有搜索、筛选、
  分页与行，物品栏/存储与装备面板重新布局后无空白区域。截图/日志：
  `inventory-zh-2560x1600.png`、`inventory-zh-1280x720.png`、
  `inventory-crafting-zh-2560x1600.png`、`inventory-crafting-zh-1280x720.png`、
  `inventory-equipment-zh-1280x720.png`、`inventory-zh-portrait-1600x2560.png`、
  `inventory-portrait-tab-tap.png`、`final-inventory-1280x720.png`、
  `final-inventory-crafting-1280x720.png`、`final-inventory-equipment-1280x720.png`。
- 中文共享标题/世界选择/设置布局（`TitleScreen`、`WorldSelectScreen`、
  `SettingsScreen`）在 2560x1600、960x540 和 1600x2560 竖屏下捕获；全部通过
  `UiHost.setViewport` / `UiViewport.auto` 重新布局，无被裁剪/空白文本。截图：
  `title-zh-2560x1600.png`、`title-zh-960x540.png`、`title-zh-portrait.png`、
  `worlds-zh-960x540-nokeyboard.png`、`settings-zh-2560x1600.png`、
  `settings-zh-960x540.png`、`settings-zh-portrait.png`。
- Android 上的框架 IME 路径：点击共享 `WorldSelectScreen` 文本字段打开软
  键盘，`adb shell input text "Test123"` 提交文本，Backspace 与左光标移动
  产生 `Test1X2`，隐藏键盘后世界选择布局仍保持活动。这验证了
  `AndroidTextInputBridge` -> `GameRenderer` -> `UiHost.textInput`/`UiHost.key` 以及光标
  矩形路径无崩溃（`worlds-field-after-back.png`、`worlds-field-edited2.png`）。
- 不重建 Activity 或 GL 上下文的实时尺寸/方向/DPI 变化：
  `Surface changed: 2560x1600 -> 1280x720 -> 1600x2560` 与 `UI viewport` 日志显示
  1280x720 下 `scale=2.0 virtual=640.0x360.0 breakpoint=COMPACT`，以及
  1600x2560 下 `scale=2.0 virtual=800.0x1280.0 breakpoint=REGULAR`；`user_rotation 1`/`0`
  在同一进程中产生 1600x2560/2560x1600 表面，无新的 GL 初始化或运行时
  重建；`wm density 480` 将 `contentScale=3.0` 且视口缩放改为 `2.5`（虚拟
  640x1024 COMPACT），`wm density reset` 恢复 `contentScale=2.0`/缩放 `2.0`。未记录
  `AndroidRuntime` 崩溃或渲染器错误。证据：`rotate-user1.png`、
  `rotate-user0.png`、`final-portrait-controls.png`、`final-medium-portrait.png`。
- 竖屏触控控制已向上调整并缩小，使全部六个行动按钮保持在边界内
  并避开 HUD 快捷栏；`final-portrait-controls.png` 显示快捷栏未被遮挡。
- 直接 Surface 缓冲区缩放在 Medium 画质（`renderScale=0.75`）下于 2560x1600、1280x720 与 1600x2560 间调整尺寸并完成实时验证（`.work/android-perf-max/`）。
- 当前 APK 代码上的后台保存/冷重启：HOME 触发
  `Saved world`/`Saved player state`（触控视角输入后偏航 `58.903957`、俯仰 `-15.609613`），
  强制停止/重新启动记录了 `Loaded world` 和 `Restored player state`，位置/偏航/俯仰/槽位/时间相同；
  尺寸变化/IME 更改后触控视角输入仍然有效。最终 clean APK 过程的原始日志保存为
  `final-startup.log`、`final-resize-1280x720.log`、`final-resize-portrait.log`、
  `final-save.log` 和 `final-cold-restart.log`，位于 `.work/android-resize/` 下。
- 无窗口模拟器进程在 `swiftshader_indirect` 下仍偶发以宿主状态 `0xC0000005`
  退出；最终尺寸/UI 检查在新的 `-gpu host` 启动上完成。
- 最终 clean 验证（`.work/round4-final/`）：`./gradlew clean build verifyContentPacks verifyThemeOwnership verifyVersionMetadata --console=plain`（JDK 25，Gradle 9.9.4）完成
  **344 个可执行任务**（333 executed、11 up-to-date）、**459 项测试**、0 失败 / 0 错误 / 0 跳过，
  Android **30 项测试**、0 失败，Android lint **0 错误 / 7 警告**，33/33 个模块资源校验通过。
  当前 clean debug APK 为 **2,451,413 字节**，SHA-256
  `e47e8f22dcf2f3f99e14e6e96b856d32787d856b535acf61d4425b1b46526e53`；未签名 release APK 为
  **1,666,604 字节**，SHA-256 `7682bcb3e22d22b5c30d88ad9ef7dc58fb617a3388c7f1d25465567d91b21931`。
  两者均打包全部 22 个可加载内容包及 `mods:kit`，versionCode `1`、versionName `0.1.0`、内嵌
  `modvoxel/version.properties` 为 `0.1.0`，并各包含 135 个资源条目（589,900 B）；证据位于 `.work/round4-final/`。

- 完整软键盘告示牌编辑器会话、实体 Android 设备以及强制同进程 EGL
  上下文丢失仍未实际演练；共享告示牌编辑器和上下文哨兵重建代码
  仍在，单元/模拟器覆盖情况如下所述。

最终 clean APK 的 UI 字形/toast 回归在共享字体图集原始更新修复后，通过循环 `Q` 经历
High -> Medium -> Low -> Auto -> High 并打开暂停/物品栏单独验证（`:client-core` 中
`FontAtlasRegionUploadTest` 通过）。

当前运行时验证记录（`logcat -s ModVoxel:V AndroidRuntime:E`）：

- 最终 clean APK 加载全部 22 个可加载内容包加 `mods:kit` 并报告实时注册表
  总量；规范内容数量/覆盖率快照见
  [`content-parity-26.4.1.md`](content-parity-26.4.1.md)。
- GL 初始化：`OpenGL ES 3.0 (OpenGL ES 3.0 SwiftShader 4.0.0.1)`，渲染器
  `Android Emulator OpenGL ES Translator (Google SwiftShader)`、`maxTexture=8192`、
  `renderDistance=6`、`quality=high renderScale=1.0`；`EGL swap interval=1 requested=true
  applied=true`。
- 加载帧可见，运行时/图集/BlockVisuals 在后台初始化线程上完成，首个玩法帧随后渲染。
- 最终 clean APK：通过触控和返回键打开/关闭暂停与物品栏，调试覆盖层切换；最终
  clean 截图为 `pause-ui.png`、`inventory-ui.png`、`debug-ui.png`、`high-full.png` 和
  `high-gl.png`。在同源性能测试过程中，左上角 `Q` 按钮循环了
  High/Medium/Low/Auto/High（`Quality preset=...`、`Chunk renderer reconfigured: ...`），Medium/
  Low 在 `modvoxel.glCheck true` 下运行且无 GL 错误。
- 触控视角拖动与左侧摇杆移动将相机偏航从 35.0 变为 53.22，脚部从
  `(8.5, 75.0, 8.5)` 变为 `(6.98, 75.0, 7.36)`；后台化保存了世界和玩家状态，
  冷重启恢复了相同位置、偏航、俯仰、槽位、飞行状态与一天中时间
  （`final-save-restart.log`）。
- 普通地形使用共享 HUD 渲染；来自 `HudState` 的生命、饥饿、氧气、护甲与经验等级/进度在快捷栏上方由共享
  `HudOverlayRenderer` 绘制；Android `AndroidPlayer.hudState` 按真实数值与缓存失效路径生成该状态（经验条使用共享 `Experience` 曲线）。
  一次触控 `BREAK` 产生 20 个实时方块碎片粒子并更新了被破坏的区块。
- 共享 `UiHost` 暂停与物品栏界面通过 `UiOverlayComposer` 渲染；点击
  暂停界面 Resume 按钮关闭界面，返回导航同时关闭暂停和物品栏。
  启动附加参数 `zh_cn` 通过 `AndroidGlyphSource` 和共享文本管线渲染了中文暂停与物品栏标签，
  确认 Unicode 字形渲染。
- 通用液体演示（全新注册表驱动的演示世界；日志命名了发现的两个液体
  `modvoxel.base:water` 和 `modvoxel.base:lava`）：
  - `water`：动画水池渲染，远处熔岩池可见；间隔两秒的水与熔岩
    帧捕获不同，确认动画更新。
  - `underwater`：日志报告 `submerged=true liquid=modvoxel.base:water strength=1.0 kind=WATER`；
    截图显示蓝色水下雾/暗角，HUD 上的氧气条正在减少。
  - `lava`：动画熔岩池渲染，帧为明亮橙/黄色；间隔两秒的两次捕获
    不同。
  - `lava-inside`：日志报告 `submerged=true liquid=modvoxel.base:lava strength=1.0 kind=LAVA`；
    截图显示橙色熔岩雾/色调，生命值因伤害性流体生存伤害而降低。
- 最终 APK 上的普通保存/冷重启验证：后台化记录了 `Saved world` 和
  `Saved player state`；强制停止并重新启动记录了 `Loaded world` 和
  `Restored player state`，位置、偏航、俯仰、槽位、飞行状态与一天中时间均与保存时一致。
- 失败处理：故意截断的存档会产生记录的 `WorldStorageException`
  和可见错误状态，由用户明确处理。

当前直接缓冲区缩放构建的性能证据位于 `.work/android-perf-max/`：

- `.work/android-perf-max/`：`final-clean-high-2560.log`、`final-high-2560-steady.log`、
  `final-high-2560.log`、`final-high-2560-audio-off.log`、`final-high-2560-vsync-off.log`、
  `final-medium-2560.log`、`final-low-2560.log`、`final-auto-2560.log`、
  `final-high-1280x720.log`、`final-medium-1280x720.log`、`final-high-1920x1080.log`、
  `final-low-1920x1080.log`、`final-medium-1600x2560.log`、`final-medium-touch.log`、
  `final-medium-ui.log`、`final-medium-resize.log`，以及截图 `final-clean-high.png`、
  `final-medium-main.png`、`final-medium-slot1.png`、`final-medium-moved.png`、
  `final-medium-inventory.png`、`final-medium-portrait.png`。

#### 已在模拟器验证 vs. 仅单元测试

- 已在模拟器端到端验证：模块/运行时加载（全部 22 个可加载内容包及 `mods:kit`，含运行时模组包验证）、注册表
  统计与液体元数据、GLES 渲染、加载界面/后台启动、地形、通用
  水/熔岩动画帧、水/熔岩水下雾/色调、HUD 生命/氧气条、方块破坏
  粒子、共享 `UiHost` 暂停/物品栏/合成/装备/配方书触控交互、
  中文标题/世界选择/设置布局、通过 Android IME 桥接的共享文本字段聚焦/输入/Backspace/光标
  编辑、保留 GL 上下文/运行时的实时尺寸/旋转/密度变化、竖屏控制布局、
  2560x1600 和 1600x2560 下的 Medium 直接缓冲区缩放（快捷栏点击、视角/摇杆输入、
  共享物品栏模态触控）、调试覆盖层、画质按钮循环、
  触控视角/摇杆移动、中文 Unicode 文本、返回导航、后台保存/冷重启，以及上表中的
  参考基准配置。
- 仅单元测试：`AndroidTextInputController` 组合/提交/删除/选区/键盘/
  剪贴板语义；`AndroidPlayer` HUD 推导（含生命/饥饿/氧气/护甲）、状态缓存失效、消耗品/坠落/床重生点与 `PlayerStateStore` v2 持久化、共享流体
  游泳/溺水/伤害；`TouchControls` 快照复用/视觉失效以及竖屏目标
  几何与密度灵敏度；`AndroidViewportMetrics` DPI/安全区视口与指针
  映射；`AndroidGlesSurface` 零尺寸/负尺寸帧；`AndroidPerfRecorder` 预热/百分位/分解格式化；
  `AndroidQualityPreset`/`AndroidQualityGovernor` 滞回、冷却、宽限帧与最小
  边界；注册表驱动的动画液体元数据；通用演示液体发现。
  `AndroidGlyphSource` / `PaintGlyphRasterizer` 在模拟器上通过渲染中文/英文覆盖层
  得到演练。
- 已编译/打包但未作为完整模拟器流程演练：世界内告示牌编辑器
  软键盘会话、实际分屏/自由窗口/折叠屏铰链事件（尺寸变化已通过
  `wm size`/旋转/密度演练）、强制同进程 EGL 上下文丢失，以及实体 Android
  设备（`adb devices` 未连接任何设备）。

## 8. 限制

- 仅实现了 OpenGL ES 3.0。没有 Vulkan/NDK 后端、CMake 依赖或回退
  到 ES 2.0 路径；不支持 ES 3.0 的设备会显示初始化错误。
- HUD 状态条显示来自共享 `PlayerBody` 的真实生命、饥饿、氧气，以及按当前 HEAD/CHEST/LEGS/FEET 装备
  `armorPoints` 汇总的护甲，并按累计经验曲线显示 XP 等级/进度。
- 工作站/容器界面由共享 `ContainerScreen`/`ContainerModel` 与真实 `WorkstationMenu`/`MenuSession` 驱动，
  支持拖拽、丢弃、快捷栏交换、切石选择、附魔台候选与酿造进度；Android 本地会话通过 `LocalCommandService`
  执行本地命令并显示进度奖励日志（本轮模拟器流程未专门演练该命令/进度交互）；炼药锅交互、部分弓/三叉戟/重锤专属附魔行为与村民交易仍待补齐。
- 告示牌编辑器使用 Android `SignEditorRenderer` / 隐藏 IME 桥接渲染的共享模型，
  与 `UiHost` 界面路径并行；模拟器运行未演练完整软键盘告示牌编辑会话，
  尽管同一桥接/控制器路径已通过共享 UI 文本字段演练（输入、Backspace、
  光标移动、剪贴板/选区管线）。
- 客户端不锁定方向：玩法填充横屏和竖屏表面，并在旋转时
  保留相机姿态；没有单独的竖屏 3D 取景，且实际分屏/折叠屏铰链
  转换未在 `wm size`/旋转/密度变化之外演练。安全区内边距通过视口数学/
  单元测试演练；未连接带物理显示刘海的设备。
- SettingsScreen 显示设置（主题、语言环境、UI 缩放、减少动态效果、FOV、渲染距离、
  视角灵敏度/反转 Y）与音频音量/静音设置会应用到 Android
  宿主/玩家/区块渲染器和 `AudioTrack` 引擎；Android 通过
  `EGL14.eglSwapInterval` 应用共享 vsync 设置。Android 客户端未提供全屏窗口管理
  与实体手柄输入；共享界面会禁用或明确限制不支持的控件。
- `modvoxel.screen=worlds` 验证预览以只读活动世界访问暴露共享世界选择布局；
  Android 仍只拥有一个存档（`world.mvxw`），生产环境中没有多世界
  创建/加载/删除/重命名界面。创建/加载额外世界会返回明确
  错误，由调用方处理。
- 画质预设：`high`（默认）保持原生分辨率渲染；`medium`/`low` 与
  降低后的 `auto` 缩放会缩小 SurfaceView 缓冲区并让 SurfaceFlinger 放大整帧
  （地形、HUD 与共享 UI），同时为缩小后的缓冲区补偿虚拟 UI 布局与触控命中测试。
  在较低预设下，这有意以清晰度换吞吐。在 SwiftShader 模拟器上，交换/呈现占主导，
  缓冲区缩放提高了 Medium/Low/Auto FPS，但无法消除该宿主合成器下限；无法进行
  实体设备基准测试。`auto` 仅在达到 0.5 最小缩放后才降低渲染距离，最低
  为 4 个区块（或若配置的初始距离更小则取该值），且不会将渲染距离
  提高到初始设置以上。
- SwiftShader 模拟器上的游戏就绪启动仍约为 5.2-7.7 秒，因为共享运行时/模组
  加载和 `BlockVisuals`/图集构建（最终运行中 1.1-1.9 秒）仍以 CPU 为主；加载
  帧与标签消除了首帧冻结，进一步减少启动时间需要共享运行时/图集/视觉资源工作。
- 无窗口 SwiftShader 模拟器进程在反复长时间基准测试会话后偶尔以 Windows 状态
  `0xC0000005` 退出；这是宿主模拟器退出（没有记录 app 异常），每个记录的基准测试
  都在重启模拟器前由一次完成的运行收集。
- 演示模式始终启动新的展示世界，并仅写入独立的 `demo.mvxw` /
  `demo-player.properties` 路径；它是验证辅助工具，独立于普通持久化流程。
- 模拟器运行已验证保留 GL 上下文的实时尺寸/旋转/密度、保留上下文的暂停/恢复，
  以及进程死亡后的磁盘重载。强制同进程 EGL 上下文丢失无法通过
  无窗口模拟器运行触发；该情况的哨兵重建路径已实现，并由表面/设备生命周期单元
  测试覆盖，但未在模拟器上单独强制触发。
- APK 使用 debug 签名。未包含 release 签名配置或可上架打包。
- 运行时模组加载仅接受预 dex 化的 `.mvmod` 包或包含 `classes*.dex` 的解包目录；
  Android 客户端不会编译 Java/Kotlin 模组源码、运行资源包
  加载器，或提供模组浏览器/下载器。Android 14+ 设备上的动态 DEX 加载行为
  除模拟器/API 35 测试外未演练，运行时包必须通过 adb、app 私有文件操作或未来安装器
  放入 `files/mods`。
