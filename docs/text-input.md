# Unicode 文本渲染与 IME 文本输入

ModVoxel 通过已安装的系统字体渲染普通 UI 文本；共享 `BitmapFont` 用作 5x7 ASCII 离线回退，告示牌编辑器、物品栏、暂停、调试和 toast 文本使用 Unicode 文本管线。

## 文本渲染

- **不捆绑字体。** 桌面端（`AwtGlyphSource`）在运行时枚举已安装字体家族，并从系统字体栅格化字形覆盖范围：Microsoft YaHei UI/YaHei、Noto Sans SC、SimSun、DengXian、Microsoft JhengHei、Yu Gothic、Malgun Gothic、Segoe UI 和 Arial，并以逻辑字体 `Dialog`/`SansSerif` 作为最终回退。桌面 Windows 路径使用 AWT 的 `TextLayout`/`GlyphVector`，并强制 AWT 以无头模式运行，从而不会在 GLFW 旁创建第二个显示。Android 的 `AndroidGlyphSource`/`PaintGlyphRasterizer` 使用 `Paint`、`Typeface` 和 `Canvas`/`Bitmap` 为同一 `GlyphAtlas` 生成灰度覆盖范围和步进宽度；HUD、暂停、物品栏和告示牌编辑器文本均通过共享 GLES 文本管线渲染。
- **逐码点回退。** 一个码点由字体链中第一个能显示它的家族渲染；拉丁文、中文、日文、韩文和组合标记簇都可在不附带字体文件的情况下覆盖。字素簇（基础码点 + 组合标记/选择器/ZWJ 链）作为一个单元塑形，代理对作为一个字形。
- **动态字形图集。** `GlyphAtlas` 以货架式方式打包 R8 覆盖页（默认 1024x1024，两像素间距），跟踪脏矩形，并在当前帧保留字形。`SceneRenderer` 通过增量的 `RenderDevice.updateTexture(...)` API 在 OpenGL 3.3、OpenGL ES 3.0、Vulkan 和 Android GLES 上上传新页面及脏区域。
- **纹理化文本管线。** 专用文本管线使用 `position(2) + uv(2) + color(4)`、Alpha 混合、无深度/剔除，并从 R8 图集进行 CLAMP_TO_EDGE 采样。着色器在 GLES/桌面 GLES 间共享，桌面端另有独立的 GLSL 330/Vulkan GLSL 450 源码。`UiMesh` 携带实体 UI 几何以及按页划分的文本网格，因此实体面板和文本在独立的绘制阶段渲染。
- **度量和布局。** `TextLayoutEngine` 使用逐字体面的 `FontMetrics`、塑形字素簇、处理硬换行、Unicode 换行机会、CJK 字符断行，以及在行边缘禁止出现的 CJK 标点。`TextRenderer` 支持左/中/右对齐、多行换行、省略号、阴影、选区高亮、插入符以及 IME 组合下划线。

## 桌面文本输入

### 输入法所有权与按键拦截设计

GLFW 的 Win32 IME 层与编辑器按键路由需要统一的所有权策略：

- GLFW 3.5.1 的 Win32 IME 模式会随 Windows 激活回调切换。本机运行时探针显示，创建后及第一次轮询后 `GLFW_IME` 模式为 `0`，Windows 激活回调会将其置为 `1`。`ImeFocusController` 在文本字段没有输入所有权时强制关闭 IME，防止原始字母进入隐藏的预编辑/候选窗口，并使 Shift、WASD 与其他游戏按键保持正常输入。
- 操作系统 IME 在同一帧内随候选提交/清除送达 Enter/Escape 按键，因此按键处理需要检查组合状态与输入所有权，并由 `SignEditorInput` 拦截编辑器动作。重新聚焦或切换告示牌行时会重置原生预编辑和候选矩形；候选矩形以帧缓冲像素重新计算时进行去重。

### 所有权策略与 GLFW 接线

`ClientWindow` 安装 LWJGL 3.4.3 暴露的 GLFW 回调，并在窗口生命周期内保留对每个回调 lambda 的强引用（LWJGL 3.4.3 将函数式回调作为本地 upcall 传递；setter 返回的包装器是之前的回调，通常为 `null`）。

- **IME 所有权 — `ImeFocusController`。** 仅当**同时**存在真实文本字段请求输入（`syncTextInputFocus(true)`，目前为告示牌编辑器）**且**窗口拥有焦点时，IME 才处于激活状态。游戏内、物品栏和暂停始终请求 `false`。Shift、WASD 和其他游戏按键绝不触碰该策略。窗口失焦会临时禁用 IME、重置预编辑并记住文本字段请求，以便重新获得焦点时恢复；如果没有字段拥有输入，重新获得焦点后 IME 保持禁用。
- **强制关闭优先。** 窗口创建时 `GLFW_IME` 被强制关闭。由于 GLFW/Windows 可能在窗口激活时重新激活 IME，`glfwSetIMEStatusCallback` 回调以及每帧的 `syncTextInputFocus(false)` 安全网会在 `ImeFocusController.shouldDisableIme(mode)` 为 true 时再次关闭该模式。状态回调**绝不启用** IME；它只在没有文本字段拥有输入时强制关闭。这样即使操作系统重新激活 IME，也能防止拼音候选窗口拦截游戏按键。
- `glfwSetCharCallback` 接收 UTF-32 码点；代理对作为一个码点到达，并作为单个字形插入。`glfwSetPreeditCallback` 接收码点、带属性的块大小和插入符位置（均以码点单位）；原生数组会立即复制并转换为 `TextPreedit` 事件。
- `glfwSetPreeditCandidateCallback` 已注册并保留；默认使用操作系统候选窗口。`glfwSetPreeditCursorRectangle` 会根据当前告示牌编辑器插入符定位它。`PreeditCursorTracker` 将帧缓冲像素转换为窗口内容区像素以支持 HiDPI，钳制负原点，并丢弃重复/退化矩形，因此只有插入符或字段实际移动时才会调用 GLFW。
- `glfwResetPreeditText` 在 Escape/取消、字段切换以及文本输入停用时中止组合。`GLFW_REPEAT` 与初始按下分开排队；剪贴板读写使用 `glfwGetClipboardString` / `glfwSetClipboardString`。

### 事件路由（`SignEditorInput`）

`InputState` 按回调顺序保存文本事件（`CommitCodePoint`、`Preedit`、`ImeStatus`），并将按键重复与初始按下分开。`InputRouter.handleInput` 每帧排空文本事件；文本字段之外的事件会被丢弃。告示牌编辑器打开时，`SignEditorController` 通过 `SignEditorInput` 路由它们，后者按顺序应用：

- `Preedit` 事件只更新编辑器的覆盖/下划线/插入符；绝不会写入已提交文本。其码点插入符/块由 `TextEditor` 映射为 UTF-16 偏移。
- `CommitCodePoint` 会恰好替换一次活动组合，然后追加。多码点提交、代理对和 C/J/K 文本绝不会重复插入，原始拉丁拼音字母在组合期间绝不会进入缓冲区。
- 如果帧开始时存在活动组合、收到文本预编辑，或提交替换了组合，则该帧的按键事件属于 IME：用于候选选择的 Enter/Space/方向键/Backspace 会被抑制，绝不会保存/关闭告示牌或插入原始字符。该帧中的 Escape 会取消组合（或作为 IME 自身的取消被消耗），而不会关闭编辑器；在没有组合时第二次按 Escape 才会关闭它。
- W/A/S/D/1-9/F3/Shift 等原始按键会被消耗并报告为已抑制；它们绝不会到达游戏快捷键或移动。编辑按键会路由到活动的 `TextEditor`（Backspace/Delete、方向键、Home/End、Shift 选择、Tab/Up/Down 行切换、Ctrl+方向键、Ctrl+A/C/X/V）。重复事件会在同一帧连同其按键一起排空，因此按住 Backspace/Delete/方向键不会丢失重复。
- 切换行（Tab/Up/Down 或鼠标）会取消旧字段和新获得焦点字段上的组合，重置原生预编辑，清除候选矩形，并将插入符移动到行尾/点击位置。

`--ime-debug` 向 stdout 打印 IME 诊断信息：模式变化及强制禁用、预编辑文本/插入符/块、已提交码点、已抑制的原始按键、行切换、丢弃的文本事件和候选矩形。它仅用于诊断，不会改变输入行为。

### Windows 拼音手动验证步骤

真实的操作系统候选 UI 组合无法在当前环境中确定性地脚本化（参见限制）；请在启用 Microsoft Pinyin 的桌面上执行以下步骤：

1. 在游戏内启动客户端（例如 `--screen debug --ime-debug`）。输入 WASD、Shift、数字和 F3：游戏必须收到所有按键，不得出现 IME 候选窗口，日志中可能显示 `ime-status mode=true requested=false`，紧接着 `enforced IME disabled`。
2. 空手右键告示牌方块。日志显示 `IME enabled reason=text-field-focus=true`，随后在活动字段插入符位置出现候选矩形。
3. 输入 `nihao`。拼音字母只会作为带下划线的预编辑出现；候选窗口锚定在插入符处。使用 Space/Enter/数字选择 `你好`：文本提交一次，预编辑清除，告示牌编辑器保持打开。再次按 Enter 保存。
4. 开始另一段组合并按一次 Escape：组合取消，编辑器保持打开。再按一次 Escape：编辑器关闭且内容不变。通过 Done 关闭以保存。
5. 按住 Backspace/Delete/方向键；测试鼠标与 Shift 选择、Ctrl+A/C/X/V、Home/End、Tab/Up/Down 行切换。关闭编辑器后，WASD/Shift 必须重新控制游戏，日志显示 IME disabled。

### 桌面告示牌编辑器

空手右键瞄准的告示牌方块会打开模态告示牌编辑器。它包含来自 `SignBlockEntity` 的四行、逐行码点限制、可聚焦字段、Tab/Up/Down 行切换、鼠标单击/拖拽选择、Ctrl+A/C/X/V、Home/End 和 Ctrl+方向键按词导航，以及 Done/Cancel 按钮。当没有 IME 组合或 IME 按键序列占用该帧时，`Enter` 保存；Escape 先取消组合，空闲时关闭编辑器并保持世界不变。打开编辑器会释放光标、请求 IME 所有权，并暂停世界刻和粒子；关闭时释放 IME 所有权、重置原生预编辑/候选状态并重新捕获光标。活动预编辑会以黄色下划线加插入符绘制。`--screen sign` 会在出生点附近打开一个真实告示牌方块，预填中文、日文、韩文和 Unicode 文本，并附带合成的 `nihao` 预编辑，用于确定性截图。

## Android 文本输入与告示牌编辑

Android 复用共享文本模型，并通过平台适配器接入：

- `AndroidGlyphSource` 和 `PaintGlyphRasterizer` 实现共享字形栅格化契约。它们使用 Android `Paint`、`Typeface` 和 `Canvas`/`Bitmap` 为 `GlyphAtlas` 生成灰度覆盖位图和步进宽度；`Paint.hasGlyph(String)` 报告覆盖范围，`TextRenderer` 通过 GLES 文本管线合成页面。该路径提供 HUD、暂停、物品栏和告示牌编辑器文本。
- `AndroidTextInputBridge` 拥有隐藏的一像素 `ImeEditText` 和自定义 `BaseInputConnection`。它将软键盘和硬件输入规范化为 `AndroidImeEvent` 值，覆盖提交、预编辑、组合区域、结束组合、删除周围内容、选择、全部替换、复制/剪切/粘贴、编辑器动作和硬件按键动作。隐藏编辑器的镜像会保持同步，事件通过 `GameRenderer.onImeEvent` 排队到 GL 线程。
- `AndroidTextInputController` 是一个纯 Java 适配器，将这些事件应用到单个 `TextEditor`，包括组合取消/提交规则、删除、选择、剪贴板和按键处理。它由不依赖 Android 的 JVM 测试 `AndroidTextInputControllerTest` 覆盖。
- 共享框架文本字段（`UiTextFieldWidget`，例如 WorldSelectScreen）使用相同的隐藏 `AndroidTextInputBridge` -> `GameRenderer` -> `UiHost.textInput`/`UiHost.key` 路由和聚焦插入符矩形路径。在模拟器上，点击世界选择文本字段会打开软键盘，`adb shell input text "Test123"` 提交了文本，Backspace/Left 产生了 `Test1X2`。
- `AndroidSignEditor` 为被瞄准的告示牌方块实体拥有共享 `SignEditor` 模型及其控制器。它聚焦各行、应用 IME 事件、复制/剪切/粘贴，并通过共享告示牌模型保存或取消。当放置操作瞄准告示牌时，`GameRenderer` 会打开它，使用 `SignEditorRenderer` 渲染模态界面，路由触摸插入符/字段选择，并通过 `MainActivity` 在 UI 线程上同步隐藏编辑器和软键盘焦点。
- 返回导航在 API 33+ 使用 `OnBackInvokedDispatcher` 路径，在 API < 33 使用 `onBackPressed()` 平台回退，二者均路由到 `GameRenderer.handleBackPressed()`。如果告示牌编辑器打开则关闭它，否则关闭活动的暂停、物品栏或设置界面，否则打开暂停。

### Android 验证状态

- 已在模拟器上验证：暂停/物品栏/合成/装备/标题/设置叠加层中的 Android 字形渲染、通过隐藏桥接的共享 UI 文本字段编辑（WorldSelect 输入 `Test123`，经 Backspace/Left 插入符编辑得到 `Test1X2`）、触摸 UI 以及 API 35 返回导航，证据位于 `.work/android-resize/` 下。隐藏桥接和告示牌编辑器已编译并打包，但未在模拟器上端到端演练完整的软键盘告示牌编辑会话，也未在最终调整大小/UI APK 上重新运行。
- 已单元测试：`AndroidTextInputControllerTest`（1 项测试）覆盖组合、提交、删除、选择、键盘动作和剪贴板语义。Android 测试计数、lint 状态以及规范干净构建调试 APK 的大小/SHA-256 记录在 [`android.md`](android.md) 中；最终干净构建任务/测试总数记录在 [`testing.md`](testing.md) 中。

## 验证

- 单元测试：`GlyphAtlasTest`（1 项）、`TextLayoutEngineTest`（2 项）、`TextEditorTest`（2 项）、`SignEditorTest`（1 项）、`TextRendererTest`（2 项）、`SignEditorRendererTest`（1 项）、`UiOverlayTest`（2 项）、`InventoryScreenViewTest`（3 项）、桌面端 `AwtGlyphSourceTest`（1 项）、`InputStateTextTest`（1 项）和着色器资源测试。
- IME 专用测试：`SignEditorInputTest`（3 项：IME 预编辑/提交路由、剪贴板/选择/行导航、组合 Escape 与原始按键抑制）、`ImeFocusControllerTest`（1 项：文本字段/窗口焦点所有权）、`PreeditCursorTrackerTest`（1 项：HiDPI 转换、钳制、重置与去重），以及 `SignEditorTest` 的行切换组合取消和 `ClientOptionsTest` 的 `--ime-debug` 覆盖。相关 JVM 测试在 JDK 25 上全部通过。
- 截图：`.work/text-expansion/gl-debug.png`、`gl-sign.png`、`vulkan-sign.png`、`gles-sign.png` 确认在 OpenGL、Vulkan 和 GLES（ANGLE）上 Unicode 渲染清晰。告示牌截图展示中文/日文/韩文文本行、合成的 `nihao` 预编辑以及插入符。
- `.work/ime-fix/` 下带 `--ime-debug` 的桌面冒烟测试：`gl-sign.png`、`vulkan-sign.png`、`gles-sign.png`（960x540，30 帧）以及 `gl-debug.png` 和匹配的 `.log` 文件。告示牌日志显示 `IME enabled reason=text-field-focus=true`、第 0 行插入符处的候选矩形（`x=397 y=184 w=2 h=25`）和第 1 行预编辑处的候选矩形（`x=409 y=228 w=2 h=25`），以及合成预编辑。`gl-debug.log` 显示 Win32 激活回调报告 `ime-status mode=true requested=false`，随后是 `enforced IME disabled: no text field owns input` 和 `ime-status mode=false`，确认游戏内 IME 被强制关闭。
- 真实 Windows 操作系统 IME 组合尚未手动演练。运行时 GLFW 探针观察到平台在窗口激活时重新激活 `GLFW_IME`，所有权测试和冒烟日志覆盖了强制关闭路径；合成的预编辑/提交回调顺序由 `SignEditorInputTest` 和上文手动步骤覆盖。
- Android：已在模拟器上演练字形渲染、共享暂停/物品栏/合成/装备/标题/设置叠加层、触摸 UI、API 35 返回导航以及通过隐藏 IME 桥接的共享文本字段编辑（WorldSelect 输入 `Test123` -> Backspace/Left -> `Test1X2`）；IME 控制器由 `AndroidTextInputControllerTest` JVM 测试覆盖。未在模拟器上端到端演练完整的软键盘告示牌编辑会话，也未在最终调整大小/UI APK 上重新运行。

## 限制

- Android 的隐藏 `EditText`/`InputConnection` 桥接和 `AndroidSignEditor` 已实现，`AndroidTextInputController` 已进行单元测试；共享框架文本字段路由已在模拟器上验证，但未在那里端到端演练完整的软键盘告示牌编辑会话，也未在最终调整大小/UI APK 上重新运行。
- 桌面和 Android 上的 R8 覆盖均为单色，不支持的码点回退到替代字形；Emoji 和其他彩色字形文字系统留待后续阶段。
- IME 候选窗口的自定义渲染有意留给操作系统；游戏内自定义候选 UI 是后续选项，可使用 `GLFW_MANAGE_PREEDIT_CANDIDATE` 和 `glfwGetPreeditCandidate`。
- 真实操作系统拼音/日文/韩文候选选择无法在此处自动化：合成的 `ImmSetCompositionStringW` 注入在研究探针中没有产生预编辑。GLFW 回调路径已通过单元测试中的真实事件序列覆盖，原生 IME 模式强制关闭在 `--ime-debug` 冒烟日志中得到观察，上文也提供了手动步骤。
