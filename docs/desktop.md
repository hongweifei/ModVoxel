# 桌面客户端架构

`desktop` 模块是 ModVoxel 的 LWJGL/GLFW 宿主。它拥有窗口、GL/GLES/Vulkan 渲染后端、Java Sound 输出以及桌面帧循环；所有菜单、HUD 与文本布局均委托给平台无关的 `client-core` 框架（`UiHost`、`SceneRenderer`、`TextRenderer`）。

## 包布局 (`modules/desktop/src/main/java/dev/modvoxel/desktop`)

| 包 | 内容 |
| --- | --- |
| `desktop` | `DesktopMain` — CLI 入口点（`--help`、`--audio-test`、普通会话运行） |
| `desktop.config` | `ClientOptions`（统一 `ClientOptions.parse(String[])` 入口、参数校验、`ScreenOption`）、`ClientSettingsStore`（确定性的 `client.properties` 加载/保存） |
| `desktop.session` | `ClientSession` 门面以及共享 `SessionContext` 的会话协作者 |
| `desktop.input` | `InputState`（由回调累积的逐帧输入）、`UiInputMapping`（GLFW ↔ UI 键名）、`ImeFocusController`（IME 归属策略）、`PreeditCursorTracker`（HiDPI 候选框）、`SignEditorInput`（模态按键路由） |
| `desktop.client` | `ClientWindow`（GLFW 窗口 + 回调 + 光标捕获/剪贴板）、`WindowMetrics`（几何/DPI/边界缓存）、`WindowModeController`（实时窗口化/无边框/全屏）、`StartupActivation`（启动显示/聚焦与首帧补焦策略）、`WindowPlacement`（主显示器工作区居中与可见范围钳制）、`GlfwImeBinding`（IME/字符/预编辑/焦点回调）、`ShaderResources`（GL/Vulkan 着色器加载） |
| `desktop.player` | `PlayerController`（移动、视角、快捷栏、破坏/放置；使用 `Targeting.RayHit` 作为目标命中结果）、`PlayerParticles`（脚步声/水/颜色粒子发射）、`PlayerSceneStateCache`（缓存的 `SceneState`） |
| `desktop.text` | `AwtGlyphSource` — 系统字体字形光栅化（无头 AWT，不捆绑字体） |
| `desktop.demo` | `DemoShowcase` — `--demo` 平台、形状、液体、发光方块、实体、水/熔岩池 |
| `desktop.gl`, `desktop.vk`, `desktop.render` | OpenGL 3.3 / GLES 3.0 / Vulkan 后端与截图捕获 |
| `desktop.audio` | Java Sound `AudioBackend` 实现 |

## 会话拆分

`ClientSession`（`desktop.session`）保留公共 `open(ClientOptions)`、`run()`、`backend()`、`device()` 与 `close()` API，仅负责装配启动流程与有序关闭。各项职责拆分为共享 `SessionContext`、内聚且运行在渲染线程上的协作者：

- `WorldManager` — 运行时所有权、`replaceRuntime`（关闭当前区块/场景/运行时并重建图集、视觉、粒子、玩家、物品栏与区块）、保存/加载/重命名/删除/复制、`WorldAccess` 实现以及 `--demo` 碎块破坏。
- `UiSession` — `UiHost`、持久化的 `UiSettings`、主题/语言/渲染距离/vsync/窗口模式应用、视口/DPI 同步、框架文本字段的预编辑矩形、提示消息与游玩时长。
- `ScreenRouter` — 启动 `--screen` 分支与所有界面构造（标题、世界选择、设置标签页、暂停/确认、物品栏标签页、聊天、死亡、加载、图标库、容器）。
- `InputRouter` — 逐帧游戏/UI 路由、快捷键、F11 全屏、IME 焦点握手以及拾取/右键交互；将模态文本输入委托给 `SignEditorController`。
- `SignEditorController` — 告示牌编辑器的打开/关闭/保存/取消、栏位选择、光标点击测试、剪贴板、IME 预编辑几何以及 `--screen sign` 演示。
- `AudioController` — `AudioEngine`/`SoundBank`/`GameplaySoundSink`/`AmbientController` 生命周期、游戏事件订阅、监听器/生命值/环境音的逐帧更新、`--no-audio` 路径与 `BENCHMARK-AUDIO` 输出。
- `FrameRenderer` — 目标高亮叠加、HUD/调试/告示牌叠加合成、以图集/槽位/物品栏身份为键的 HUD 状态缓存以及 `SceneRenderer.render` 调用。
- `AmbientEffects` — 寒冷生物群系中的雪、发光方块周围的火焰/烟雾以及粒子碰撞器。
- `CursorManager` — 标准 GLFW 光标缓存与逐帧光标形状更新。
- `BenchmarkRecorder`、`ResizeSmoke` — 基准预热/阶段计时/汇总以及五阶段 `--resize-test` 序列（1568×1056 → 960×540 → 1920×1080 → 1280×720 → 640×360）。

## 线程与生命周期

- 所有会话协作者、窗口回调、UI 状态与世界变更均在渲染线程（调用 `ClientSession.run()` 的线程）上运行；可能与音频/实体回调竞争的世界读写继续放在 `synchronized (world)` 内。
- `AudioEngine` 拥有其设备/混音器工作线程，并通过 `GameplaySoundSink` 接收游戏音效请求；`close()` 取消事件订阅、停止环境音并关闭引擎。
- `ClientSession.open` 创建运行时并初始化窗口/后端/设备/表面、UI、音频与启动界面。失败时会关闭已部分构建的会话。`ClientSession.close` 是幂等的，并按逆序释放资源：音频、物品栏光标、OS 光标、区块渲染器、场景渲染器、表面、设备、后端、运行时。
- 窗口回调在窗口生命周期内由 `ClientWindow` 持有强引用，并在 `glfwDestroyWindow` 之后清空；当最后一个窗口关闭时终止 GLFW。
- 仅当告示牌编辑器或聚焦的框架文本字段请求输入且窗口处于聚焦状态时，IME 才会启用；游戏按键（包括 Shift）永远不会切换 IME。

### 启动激活与窗口位置

- `StartupActivation` 使用有限状态策略：窗口先隐藏创建，初始化完成后调用 `activate()` 执行一次 `show` 与 `focus`；首帧呈现后调用 `confirmPresented()`，若窗口仍未聚焦，再执行一次 `show`、`focus` 与 `requestAttention`。后续帧不重复请求焦点，用户主动切换窗口不会被覆盖。
- `WindowPlacement` 以主显示器工作区为基准（工作区查询不可用时回退到完整视频模式，无显示器时返回零工作区）：启动时在工作区内居中，超出工作区的窗口固定在原点以保证标题栏可见；恢复的离屏窗口位置钳制到工作区内，零尺寸工作区保持原位置。

## 默认配置资源

`ClientDefaults` 从核心资源 `modvoxel:config/client-defaults.tsv` 严格加载唯一的默认值与取值范围表（通过 `ClientResources` 读取，缺失、UTF-8 损坏或内容非法时快速失败）。表头为 `key	type	default	min	max	allowed	auto` 七列；键按前缀分为 `setting.`（属性设置）、`cli.`（命令行默认值）与 `window.`（窗口初始参数），分别对应 22、21、2 个规范条目。`setting.uiScale` 声明范围 `1.0..3.0` 与 `auto = 0.0`（对应 `UiSettings.UI_SCALE_AUTO`）；`setting.theme`/`setting.language`/`cli.backend`/`windowMode`/`screen` 的可选值、数值上下限与默认值均由该资源驱动。解析拒绝未知表头、未知/缺失/重复键、未知类型、越界默认值、无效枚举与非法 `auto` 声明，错误信息包含资源标识与行号。

## CLI 参数

`ClientOptions.parse(String[])` 是桌面参数的统一构造入口，解析并校验 `--mods`、`--backend opengl|gles|vulkan`、`--width/--height`、`--frames`、`--screenshot`、`--seed`、`--fly`、`--time-of-day`、`--demo`、`--screen`（none、inventory、inventory-crafting、inventory-equipment、pause、pause-confirm、debug、sign、title、worlds、settings + tabs、chat、death、loading、hud、container、furnace、icons）、`--theme`、`--ui-scale`、`--language`、`--benchmark`、`--vsync/--no-vsync`、`--underwater`、`--water-view`、`--ime-debug`、`--resize-test`、`--no-config`、`--no-audio`、`--audio-test`、`--audio-device`、`--audio-export`。`--help` 打印用法。

行为契约：自动限帧运行会捕获光标以支持目标叠加层，菜单启动界面会释放光标，`--resize-test` 强制至少 30 帧和五张分阶段截图，`--benchmark` 默认关闭 vsync 并打印 `BENCHMARK`/`BENCHMARK-PHASES`/`BENCHMARK-AUDIO`，`--audio-test` 无窗口无头运行，且 `--no-config`/限帧运行不会持久化设置。

## 进度、命令与反馈

- `WorldManager` 在会话初始化时为 `ChatModel` 安装 `LocalCommandService` 命令桥（18 条本地世界/玩家/进度/保存命令，含 `/help`、`/list`、`/seed`、`/time`、`/weather`、`/gamerule`、`/setblock`、`/fill`、`/clone`、`/tp`、`/give`、`/clear`、`/summon`、`/effect`、`/kill`、`/advancement`、`/save` 与可选 `/stop`），支持别名、上下文补全、历史与统一错误反馈；服务端专属 `/experience`、访问控制命令不在本地集合中，联机时由服务器命令目录提供。
- `WorldManager` 注册 `GameRuntime.setAdvancementListener`：进度解锁时向聊天写入提示并显示带状态色的 Toast，随后通过 `AdvancementManager.rewardStacks` 发放物品奖励到本地玩家物品栏；`GameRuntime` 已为本地 `INVENTORY_CHANGED` 与 `KILLED_ENTITY` 触发对应进度，`/reload` 重新加载定义。
- 桌面生产 HUD 仍以快捷栏/耐久度为主。完整生存/经验条在 `--screen hud` 演示与 Android 提供；桌面本地命令/进度反馈见 `docs/ui.md` 与 `docs/gameplay.md` 第 16 节。

## 边界与验证

- `client-core` 保持平台无关；仅桌面使用的辅助类（来自 `mods:kit` 的 `ContentIds.locateItem`）只用于桌面图标库解析内置内容 id 的场合。如果其他前端需要相同的查找能力，应将其提升为共享 API 辅助方法，避免重复实现。
- 测试：`./gradlew :desktop:test` 当前通过 **22 项测试**：`ClientOptionsTest` 3、`ClientSettingsStoreTest` 1、`ClientDefaultsTest` 2、`SignEditorInputTest` 3、`ImeFocusControllerTest` 1、`InputStateTextTest` 1、`PreeditCursorTrackerTest` 1、`ScrollConventionTest` 1、`StartupActivationTest` 1、`WindowPlacementTest` 1、`ShaderResourcesTest` 1、`WaterShaderResourcesTest` 1、`AwtGlyphSourceTest` 1、`UiInputMappingTest` 1、`VulkanSwapchainSupportTest` 1、`DesktopAudioIntegrationTest` 2。覆盖参数、资源化默认配置/`auto`/UI 缩放默认值、设置持久化、输入/IME 策略、告示牌编辑器路由、UI 按键映射、着色器资源加载、Java Sound 集成、启动前台激活与窗口位置工作区限制。GPU/实时检查按 `docs/ui.md`、`docs/renderer.md` 与 `docs/text-input.md` 中所述使用 `--frames`、`--screenshot`、`--resize-test`、`--benchmark`、`--screen <name>` 与 `--ime-debug`。

## 运行与控制

`runClient` 首先运行 `prepareRunMods`，将所有已构建的捆绑 mod jar 复制到 `.work/desktop-run/mods`（或通过 `bundledMods.runModsDir` 配置的路径）。`run` 任务使用其配置的参数执行相同操作。

```bash
# Default windowed OpenGL run
./gradlew :desktop:runClient

# Frame-captured demo and UI startup screen
./gradlew :desktop:runClient --args="--backend opengl --mods .work/desktop-run/mods \
  --width 960 --height 540 --frames 30 --seed 42 --time-of-day 0.30 --demo \
  --screenshot .work/render-smoke/opengl-demo.png"
./gradlew :desktop:runClient --args="--backend opengl --mods .work/desktop-run/mods \
  --width 960 --height 540 --frames 6 --seed 42 --demo \
  --screen title --screenshot .work/mechanics-final-verify/title-960.png"

# Benchmark, resize smoke, sign/IME demonstration and headless audio self-test
./gradlew :desktop:runClient --args="--backend opengl --mods .work/desktop-run/mods \
  --width 1280 --height 720 --frames 240 --benchmark --demo --seed 42 --time-of-day 0.30"
./gradlew :desktop:runClient --args="--backend opengl --mods .work/desktop-run/mods \
  --resize-test --no-config --screen title --screenshot .work/mechanics-final-verify/title-resize.png"
./gradlew :desktop:runClient --args="--backend vulkan --mods .work/desktop-run/mods \
  --width 1280 --height 720 --frames 30 --screen sign --screenshot .work/text-expansion/vulkan-sign.png"
./gradlew :desktop:runClient --args="--audio-test"
```

关键默认值：光标初始处于释放状态，点击后捕获（限帧运行为了目标叠加层初始即捕获）；`WASD`/Space/Ctrl/Shift 分别控制移动、跳跃、疾跑与潜行/飞行；`F` 或双击 Space 切换飞行；`F11` 切换全屏；滚轮或 `1`–`9` 选择快捷栏槽位；按住左键挖掘，右键放置或打开告示牌/容器；`E` 打开物品栏/合成/装备；`Esc` 打开暂停或关闭顶层界面；`F3` 切换调试；`/` 打开聊天。交互式会话将设置持久化到 `~/.modvoxel/client.properties`；限帧运行、`--no-config` 与测试不会读写用户文件。在 Windows 上 GLES 需要 EGL 提供者（例如 ANGLE）；Vulkan 使用系统加载器/驱动与提交的 SPIR-V 资源。更多选项见上文 CLI 参数章节以及 `docs/ui.md`、`docs/renderer.md` 与 `docs/text-input.md`。
