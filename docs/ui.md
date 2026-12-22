# ModVoxel UI 架构与设计系统

本文档介绍 `modules/client-core/src/main/java/dev/modvoxel/client/ui` 中的共享 UI 框架、基于该框架构建的界面、`desktop` 中的桌面集成、公开的模组 UI 扩展 API，以及验证与截图工作流。`modules/client-core/.../ui` 下的所有内容均与平台无关，并可在无头环境中测试；桌面层只负责转换 GLFW 输入、将设置应用到运行时能力，并通过现有的 `UiCanvas`/`UiMesh` HUD+文本管线进行渲染。

## 渲染模型

- 所有 UI 都以**虚拟单位**绘制到 `UiCanvas`，并暴露为 `UiMesh`：HUD `position(2)+rgba(4)` 布局中的实体几何，加上按页划分的 Unicode 文本网格。`SceneRenderer` 和 `HudOverlaySource` 无需为各个界面添加特殊处理。
- `TextRenderer`（系统字体 Unicode 布局）是唯一的文本路径。字形尺寸以帧缓冲像素为单位测量，再换算回虚拟单位，因此按 1.5x/2x UI 缩放排版的文本仍占用与其测量结果相同的虚拟空间。
- 多行文本换行高度基于实际字体物理度量计算，确保标题、tooltip 与列表行在主题、语言、DPI 与缩放变化下完整显示；`UiTextClippingTest` 覆盖缩放换行高度、tooltip 多行正文、标题副标题/提示以及列表行边界。
- 文本管线在实心网格之后绘制，因此瞬态浮层（提示框、Toast、下拉弹层）通过 `UiCanvas`/`UiPainter` 多区域文本遮挡（虚拟单位矩形转换为帧缓冲区物理像素）将下层 HUD/界面/弹层文本分割剔除；`TextRenderer` 按遮挡矩形递归分割并剔除字形四边形，`UiOverlayPainter`/`UiHostPainter`/`UiOverlayComposer` 统一 Toast/提示框布局、遮挡与裁剪，提示框和 Toast 背景使用不透明主题底色并保留圆角、边框与阴影，长文本按物理字号换行、裁剪并保持在视口安全边界内。`UiOverlayOcclusionTest`（4 项）覆盖前景文本保留、底层文本排除、HUD 路径、背景不透明度与长文本边界裁切。
- `UiOverlayComposer` 每帧使用固定的绘制顺序：
  1. 叠加式 HUD 元素（`HudOverlayRenderer`）
  2. `UiRegistry` 中模组注册的 HUD 元素
  3. 常驻的 `UiHost` 界面、模态调暗、toast 和 tooltip
  4. 最上层的 F3 调试叠加层（`DebugOverlayView`）
- 桌面和 Android 均持有常驻 `UiHost`，用于动画、焦点、toast 与界面栈；叠加层状态由框架界面实时构建并组合到 `UiCanvas`/`UiMesh`。

## 设计系统（`UiTheme`）

`UiTheme` 是一个不可变的令牌包，包含三套内置的确定性主题：`dark`（默认）、`light` 和 `high-contrast`。主题可在运行时切换（通过 `UiHost.setTheme`、设置 > 视频 > 主题、设置 > 无障碍 > 高对比度，或模组主题的 `UiRegistry.applyTheme`）。

令牌：

| 领域 | 令牌 |
| --- | --- |
| 调色板 | `surface`, `surfaceRaised`, `surfaceSunken`, `surfaceOverlay`, `tooltipSurface`, `inputSurface`, `border`, `borderStrong`, `text`, `textMuted`, `textInverse`, `accent`, `accentHover`, `accentPressed`, `accentText`, `success`, `warning`, `danger`, `focus`, `scrim`, `shadow`, `selection`, `hover`, `pressed`, `disabledSurface`, `disabledText` |
| 间距 | `xxs`, `xs`, `sm`, `md`, `lg`, `xl`, `xxl`（虚拟单位） |
| 圆角半径 | `sm`, `md`, `lg`, `pill` |
| 边框 | `hairline`, `regular`, `strong` |
| 排版 | `displayPx`, `titlePx`, `headingPx`, `bodyPx`, `labelPx`, `captionPx`, `lineGap`, `boldHeadings` 映射到 `UiTextRole` |
| 阴影与层级 | 阴影偏移/透明度、遮罩透明度、阴影层 |
| 动效 | fast/normal/slow/tooltip/toast 持续时间、缓动（`LINEAR`, `OUT_CUBIC`, `IN_OUT_CUBIC`） |
| 控件 | `minTouchTarget`（44dp）、控件高度、焦点环宽度、滚动条宽度 |

数据驱动主题通过 `UiThemeLoader` 加载：JSON 文档指定一个 `extends` 基础主题，并深度合并调色板、间距、圆角半径、边框、排版、阴影与层级、动效及控件覆盖项（颜色接受 `#RRGGBB`、`0xRRGGBB` 或 24 位整数）。`UiThemeLoader.loadDirectory(path, registry)` 按确定性顺序加载每个 `*.json` 文件，并原地替换模组主题，因此编辑文件后再次调用即可得到确定性的热重载。当前公开 UI API 版本为 `1.0`，主题 JSON schema 为 `modvoxel-ui-theme/1`（`UiApi.VERSION`、`UiApi.THEME_JSON_SCHEMA`）。

`UiTheme.minimumTextContrast()` 计算核心文本与语义颜色对之间的最低 WCAG 对比度（不含禁用文本）。测试断言每个内置主题至少达到 4.5:1，高对比度主题至少达到 7:1。界面通过语义化的 `UiTone` 值（`DEFAULT`, `MUTED`, `ACCENT`, `SUCCESS`, `WARNING`, `DANGER`, `FOCUS`, ...）表达颜色，避免直接使用字面颜色值。

## 资源驱动配置与严格加载

UI 的主题、默认值、布局、语言、字体、字形与图标颜色全部来自 `modvoxel:ui/...` 核心资源：

- `modvoxel:ui/themes/{dark,light,high-contrast}.json`：完整独立的内置主题；`UiThemeLoader` 支持 `extends` 合并与目录热加载，并在加载时拒绝未知字段、缺失字段、非法颜色与类型错误。JSON 主题 schema 为 `modvoxel-ui-theme/1`。
- `modvoxel:ui/defaults.json`：`UiSettingsDefaults` 的默认用户设置值与数值边界（渲染距离、FOV、UI 缩放范围与预设、分辨率、音量、鼠标灵敏度、粒子等级等）。
- `modvoxel:ui/layout.json`：`UiLayoutData` 的视口最小画布、断点、缩放上限、目标画布与设置面板/搜索布局尺寸。
- `modvoxel:ui/strings/languages.tsv` 与 `modvoxel:ui/strings/{en_us,zh_cn}.tsv`：语言清单与框架本地化表；`UiStringCatalog`/`UiTsvTable` 严格读取 UTF-8、列数、非空键与唯一键。
- `modvoxel:ui/names/{zh_whole,zh_tokens}.tsv`：简体中文全名与组件令牌表。
- `modvoxel:ui/fonts/{desktop-families.txt,android-families.txt}` 与 `modvoxel:ui/fonts/bitmap5x7.tsv`：平台字体家族优先顺序与 5x7 ASCII 位图字形表。
- `modvoxel:ui/glyphs.json`（8,373 B）：`UiGlyphCatalog` 的 43 个字形与 158 条声明式命令（`rect`、`outline`、`circle`、`ring`、`line`、`polygon`），按枚举序缓存并校验坐标、参数数量与几何范围。
- `modvoxel:ui/icon/palettes.json`（19,444 B）与 `modvoxel:ui/icon/{block,food,item,object,plant,shared,tool,treasure}-colors.json`（8 个文件共 20,081 B，1,035 个十六进制颜色字面量）：图标共享调色板、分类规则与绘制颜色表；共享引用在加载时解析。

`UiJson` 是主题、默认值、布局与字形共用的严格 RFC 8259 解析器：拒绝重复对象键、尾随内容、非法转义、未转义控制字符、非标准数字（前导加号、前导零、缺失整数位、NaN/Infinity）与非法字面量；解析错误携带资源标识与 `$` 字段路径。图标、视觉与液体配置通过 `StrictJson` 执行同样的严格校验，缺失资源、非法 UTF-8 与字段/值域错误在加载时快速失败，错误携带资源位置与字段路径；解析结果缓存为不可变快照，绘制与布局算法保留在代码中。

核心 UI 资源当前共 **23 个文件**（6 个 TSV、15 个 JSON、2 个 TXT），均位于 `modules/client-core/src/main/resources/modvoxel/ui/`；Android APK 最终资源包含 135 个条目（589,900 B），其中 75 个模组/归属数据 TSV 与 23 个 UI 资源，22 个模组描述符汇总的 `assets/modvoxel/bundled-mods.json` 为 10,672 B。完整资源统计以 [`resources.md`](resources.md) 与最终验证记录为准。

## 视口、DPI 与响应式布局（`UiViewport`）

- 布局坐标使用虚拟单位；帧缓冲像素 = 虚拟单位 * `scale`。
- `UiViewport.auto(width, height, userScale, safe insets...)` 使用请求的缩放系数，并在必要时缩小该系数，使虚拟画布永远不会低于 `640x360`（例如 960x540 在 1.5x UI 缩放下会成为 640x360 虚拟画布，而 1920x1080 在 2x 下为 960x540）。
- 断点基于虚拟宽度：`COMPACT`（<720）、`REGULAR`（<1100）、`EXPANDED`。
- 安全区域边距（挖孔/刘海）以帧缓冲像素指定，并以虚拟 `safeRect()` 暴露；界面通过它为其交互内容留出边距。
- `snap`/`snapLength` 会舍入到完整物理像素，以保证边框和文本清晰；painter 会将矩形边缘和字形锚点吸附到帧缓冲像素。
- 设置中的视频页与无障碍页均提供 UI 缩放控件，写入同一个 `UiSettings.uiScale` 设置；测试与冒烟测试覆盖的尺寸包括 960x540、1280x720、1920x1080，以及紧凑的 640x360/手机宽高比布局。

## 框架（`UiHost`、`UiNode`、布局、控件）

### 界面栈、模态优先级与焦点

- `UiHost` 是公开外观以及输入/更新协调者；各职责由紧密相关的包级私有协作者承担：界面栈（`UiHostScreens`）、焦点恢复/遍历（`UiHostFocus`）、toast/tooltip 计时（`UiHostOverlays` + `UiOverlayPainter`）、环境/生命周期状态（`UiHostEnvironment`）以及层叠模态/不透明页面/叠加层绘制（`UiHostPainter`）。
- `UiHost` 拥有界面栈（`push`、`pushModal`、`pushImmediate`、`pop`、`clearScreens`）。`topScreen()`/`screenIds()` 会忽略正在关闭的条目；关闭动画会在退出持续时间结束后移除条目。
- 模态界面会捕获指针、滚轮和键盘输入，并在视觉上替换其下方的一切：`UiHost` 只绘制最上层模态层及其主题遮罩，覆盖在底层场景/HUD 之上，并完全跳过下方的界面条目。这避免了实体/文本分离管线产生的伪影：下层标签渗到模态面板上，或下层面板在文本抑制后留下空白幽灵卡片。不透明全屏页面同样会跳过最上层不透明条目下方的界面。`UiScreen.onBack` 处理内部取消（例如按键绑定捕获、下拉框），否则可关闭界面会在 Esc 时弹出。
- 焦点通过 `initialFocusId`/节点 id 解析；Tab 和 Shift+Tab 按视觉顺序遍历可聚焦控件，Up/Down 遍历行，Enter/Space 激活，方向键调整滑块/选项卡/单选项。重建界面时会按 id 恢复焦点；视口变化会在未拖拽时重建布局。
- 动画使用固定 60 Hz 时间步累积器，每帧最多执行 8 步。进入/退出、悬停/按下、模态淡入淡出、toast 滑入/淡出和微调旋转均为确定性。减少动态效果会绕过过渡/插值，并使卡片背景保持静态。

### UI 代码结构

共享 UI 位于 `dev.modvoxel.client.ui`;平台无关界面(标题、世界选择、暂停、设置、物品栏/容器、聊天、死亡、加载、断开连接、图标图鉴与 HUD/调试叠加层)均通过 `UiHost` 的保留模式节点树构建。`UiHost` 将职责拆分为包级私有协作者:`UiHostScreens`(界面栈与关闭动画)、`UiHostFocus`(焦点恢复与遍历)、`UiHostOverlays`(有界 Toast 队列与 tooltip 悬停计时)、`UiHostEnvironment`(主题/语言/视口环境)、`UiHostPainter`(模态/不透明层级与叠加层绘制);`internal.host` 下的 `UiToast`、`UiOverlayPainter` 与 `UiNodeNavigator` 负责覆盖层数据/绘制与 tooltip 查找。图标系统按渲染职责拆分为 `ui.icon` 核心入口、`ui.icon.block`(方块形状/材质/植物/物体)与 `ui.icon.item`(工具/盔甲/材料/食物/物品/珍宝),避免分发器膨胀。桌面 `UiSession` 持有常驻 `UiHost`/`UiSettings`/`UiRegistry` 并通过 `ScreenRouter` 构建界面;Android 复用同一共享 UI 包。

### 布局

`UiNode` 支持固定尺寸、`min`/`max`、`grow(weight)`、`stretch`、通过容器内边距实现的 padding/margin、gap、可见性、带原因的启用状态、tooltip 和无障碍元数据。

容器：

- `UiColumn` / `UiRow`：固定/弹性尺寸（弹性子项会增长或收缩以适配剩余主轴空间，因此滚动视图不会把页脚挤出屏幕）、主轴/交叉轴对齐、gap、padding、换行行布局（`wrap(true)`）；`UiStack` 中的固定尺寸子项在拉伸对齐下居中。
- `UiGrid`：固定列数、最小单元格宽度、gap、padding。
- `UiStack`：重叠层（界面根节点、光标覆盖层、模态面板）。
- `UiScrollView`：裁剪视口、滚轮/拖拽滚动、偏移限制、带滑块拖动的滚动条、`scrollTo/scrollBy/pinToBottom`，以及用于绑定虚拟列表的 `viewportHeight()`。
- `UiVirtualList`：面向滚动视图中长模组/注册表列表的固定行高回调虚拟化；只绘制被裁剪的行（带一行 overscan），支持指针选择、右键、键盘 Up/Down/Page/Home/End，以及通过 `bindScroll(...)` 自动显露选择项，且不会为每行分配节点。

控件：`UiButton`（primary/secondary/danger/ghost/icon、禁用原因、双击动作）、`UiCheckbox`、`UiRadioGroup`、`UiSlider`（步进吸附、值文本、键盘/指针）、`UiDropdown`、`UiTabBar`、`UiTextFieldWidget`（包装现有 `TextField`/`TextEditor`，以支持 Unicode、选择、插入符和 IME 预编辑，而不修改 IME 管线）、`UiProgressBar`、`UiSpinner`、`UiSeparator`、`UiSpacer`、`UiPanel`、`UiLabel`、`UiListRow`（可选右键回调）、`UiColorSwatch`、`UiInventorySlot`、`UiKeybindButton`、`UiScrollbar`、`UiModalDialog`、`UiConfirmDialog`。

`UiDropdown` 的选项列表由主机在最上层弹出层中绘制并命中测试，完整位于滚动容器和兄弟控件之上：支持鼠标/触摸选择、键盘高亮/确认、Esc 与外部点击关闭、滚轮与拖动滚动长列表；弹层在靠近视口底部时自动向上翻转，并始终保持在视口可见范围内。

### 圆角绘制与裁剪

- `UiCanvas.fillRoundedRect` 将圆角矩形绘制为单个凸多边形，`UiCanvas.strokeRoundedRect` 在内外边界之间绘制单层非重叠环；半透明填充与描边在每个角点和边段只合成一次，避免重叠区域双重混合。
- 两种圆角绘制均裁剪到当前 `UiCanvas` 裁剪矩形；`UiRoundedRenderingTest` 验证跨主题与缩放的单次覆盖、描边边界与角弧、活动裁剪，以及选中列表行的圆角填充。

### 交互、无障碍与平台钩子

- 指针：悬停、按下、释放、单击/双击、控件暴露右键的情况（`UiListRow.rightClick`）、滚轮和拖拽（滑块、滚动视图、滚动条）。禁用控件会通过 tooltip 和无障碍描述暴露禁用原因，且绝不会触发动作。
- 键盘：Tab/Shift+Tab、Up/Down 焦点、Left/Right 调整/选择、Enter/Space、滑块上的 Home/End/PageUp/PageDown、Esc 返回/关闭。
- 手柄/遥控就绪：`UiHost.button(UiAction)` 将 `UP/DOWN/LEFT/RIGHT/CONFIRM/CANCEL/
  NEXT_TAB/PREVIOUS_TAB/MENU` 映射到焦点、激活、滑块/选项卡/单选项和返回处理。
- 声音钩子：`UiHost.setSoundSink(UiSoundSink)` 接收 `HOVER`、`PRESS`、`NAVIGATE`、`OPEN`、`CLOSE`、`ERROR` 事件。框架本身不播放音频。
- 光标形状：`UiHost.cursorShape()` 报告 `ARROW`、`HAND`、`TEXT`、`CROSSHAIR`、`RESIZE_HORIZONTAL/VERTICAL`、`GRAB`、`GRABBING`、`NOT_ALLOWED`；桌面会话会将其映射到 GLFW 标准光标。
- 无障碍：`UiHost.accessibilityTree()` 将顶层界面展平为 `{id, role, label, description, bounds, enabled, focused, visible}` 节点。标签、按钮、复选框、滑块、文本字段、选项卡、进度条、物品栏槽位和列表行都会暴露角色/标签；禁用控件会将其原因作为描述暴露。
- 触摸目标使用主题的 44 单位最小值；窄选项卡条切换为说明文字排版，保持标签完整。

## 界面

- **标题**（`TitleScreen`，id `title`）：字标、版本（`ModVoxel <version> · UI`）、标语、继续/单人游戏、世界、禁用并显示本地化原因“客户端网络渲染尚未提供”的多玩家、设置、退出、世界/种子/模组数量摘要、确定性环境体素背景（减少动态效果时为静态）。重新设计的标题界面增加了等距体素徽标、带漂移云层的层叠体素地平线剪影、常规/扩展宽度下的世界摘要/更新日志/已加载模组卡片，以及用于语言和主题的页眉快捷切换。短/紧凑视口会切换为标题排版、更紧凑的间距和更小的间隙，使所有操作和页脚在 640x360 虚拟尺寸下仍然可见。
- **世界选择/创建**（`WorldSelectScreen`）：列出平台 `WorldAccess` 提供的存档，显示当前世界、种子/大小/模式/修改时间元数据，提供加载/游玩、通过带校验的 `UiTextPromptDialog` 重命名和复制（当前世界重命名被禁用并附带原因）、通过破坏性 `UiConfirmDialog` 确认删除（当前世界删除被禁用并附带原因）、带名称/种子校验的创建表单、空状态和行内错误。桌面实现（`SessionWorldAccess`）使用真实的 `GameRuntime.save/load` 二进制格式读写 `saves/<name>.mvw`，从二进制头部读取种子，并热切换运行时（重建图集、场景渲染器、区块、玩家和物品栏模型）。显示名称是经过文件名清理的存档名称。
- **暂停**（`PauseScreen`）：继续、设置、截图、飞行切换、保存并退出、退出（带确认），以及图标操作按钮和显示世界名称、种子、位置、游戏时长、模式、区块和维度的统计卡片。当暂停/设置/标题/世界/死亡/加载界面打开时，世界刻和粒子模拟会暂停。保存并退出会写入当前世界并关闭窗口。
- **设置**（`SettingsScreen`）：七个选项卡 — 视频（渲染距离、FOV、包括自动在内的 UI 缩放、带能力感知禁用原因的无边框全屏/全屏窗口模式、窗口化分辨率预设及显示器原生尺寸、主题、垂直同步、后端显示、只读粒子、禁用并附带原因的平滑光照）、控制（鼠标灵敏度、反转 Y 轴、滚轮方向约定显示、触摸控制、带捕获/重新绑定/重置的按键绑定列表，以及带行内错误的按键冲突拒绝）、音频（主音量、音乐、音效和环境音量滑块及静音；实时应用到音频引擎并持久化）、语言（English / 简体中文实时切换）、无障碍（UI 缩放、高对比度、减少动态效果、禁用并附带原因的字幕）、模组（已加载模组的 id、名称、版本、描述；只读并附带说明）、关于（客户端版本、JDK、后端、GPU/渲染器、已加载模组数量、许可证文本）。页眉提供对当前选项卡设置项的实时搜索过滤，页脚提供恢复默认值（设置 + 按键绑定）和完成。更改会立即应用到实时宿主，并在受支持时应用到运行时/窗口（渲染距离会重建 `ChunkRenderer`、垂直同步、FOV、鼠标视角、主题/语言/缩放/减少动态效果、实时窗口模式和分辨率）。不支持的窗口能力会移除相应选项并附带平台原因。
- **物品栏**（`InventoryScreenView`，基于现有 `InventoryScreen` 模型）：选项卡包括物品栏（27 个存储槽 + 9 个快捷栏，滚动区域外有固定的搜索/排序/过滤工具栏）、合成（3x3 网格、输出、配方提示、真实合成预览/合成，以及带搜索、分类过滤、当前可合成过滤、分页和单击填充/双击全部合成的配方书；缺少材料的配方行会禁用并显示明确的本地化原因）、装备（头盔/胸甲/护腿/靴子/副手，带真实已装备图标的人偶预览）。配方书通过 `RegistryAccess` 枚举真实配方注册表，使用本地化物品名称，并基于真实物品元数据对条目分类；按配方名称搜索也会匹配材料名称。左/右键单击、拆分、Shift/双击快速移动以及关闭时归还光标物品都会路由到 `InventoryScreen`；tooltip 显示本地化名称、数量、耐久度、可放置方块以及配方/背景描述，绝不显示原始 `namespace:path` 标识符。拖放（移动堆叠、右键拖拽分发）、右键拆分/放置一个、Shift/双击快速移动、槽位搜索和排序/过滤下拉均通过 `UiSlotDrag`/`InventoryScreen` 接入，缓存后的语义图标来自 `UiItemIcons`/`UiIconRegistry`（图集支持的方块剪影和物品家族精灵，按图集与命名空间物品 id 缓存；模组注册仍可覆盖）。在常规宽度下，合成页采用两栏布局：左栏放置合成卡片以及 27 个存储槽和 9 个快捷栏槽位，右栏为配方书；配方书在常规高度下每页显示六行，在紧凑/浅高度布局下每页显示四行。装备页使用紧凑的顶部行（较小的角色预览、五个装备槽磁贴和一个两列统计卡片），下方是居中的存储/快捷栏槽位。在 960x540、1280x720 和 1568x1056 下，两个选项卡均可无需滚动完整显示（槽位目标 >=44 单位）；窄/高布局（例如 589x1237）会堆叠面板并仅在确实必要时滚动，极短的 640x360 布局会滚动，同时保持所有内容可到达。配方书翻页保留当前滚动位置，分页栏保持在滚动视口内可见；到达首页或末页时，禁用的翻页按钮会把焦点移交给另一页按钮。
- **图标系统与图鉴**（`UiItemIcons` + `IconArt` + `IconGalleryScreen`）：图标生成被拆分为薄分发器 `IconBlockArt`/`IconItemArt` 后面的 `ui.icon.block`（样式、分类器、调色板、材质/物体纹理、结构形状、植物、物体）和 `ui.icon.item`（分类器、工具/盔甲、材料、食物/消耗品、物体、珍宝）。每个已注册方块和物品都有基于真实程序化图集与物品元数据生成的确定性 16x16 语义图标。方块使用等距立方体及家族剪影（台阶、楼梯、墙、栅栏、门、活板门、板条、火把、灯笼、蜡烛、告示牌、旗帜、床、地毯、按钮、压力板、铁轨、植物、作物、珊瑚、箱子、潜影盒、铁砧、炼药锅、营火、钟、漏斗、酿造台、潮涌核心、锁链、格栅、灯泡、杆、簇、玻璃、盆栽、雕像和铜氧化阶段）。物品使用专用绘制器处理工具/武器、盔甲与坐骑盔甲、锭/粒/矿石/宝石/粉尘、食物、鱼、桶、瓶、种子、染料、唱片、蛋和刷怪蛋（确定性颜色/斑点变化）、弓和弩、箭、盾牌、纸/书/地图、船/筏、矿车、旗帜与图案、锻造模板、陶片、收纳袋、坐垫、挽具、角、烟花、不死图腾、鞘翅和钥匙，并为模组新增内容提供图集感知回退。图标按图集和命名空间物品 id 缓存；内容 id 通过跨拆分包命名空间的真实物品/方块注册表解析（绝不硬编码到单一命名空间）。`--screen icons` 打开分页图鉴（每页 56 个图标，可用左右方向键或翻页键），覆盖完整注册表并使用本地化标签；精选图鉴种子使用 `ContentIds.locateItem`，因此拆分模组内容绝不会被遗漏。
- **本地化覆盖**：`UiNames` 会去除命名空间并本地化每个内置内容 id（物品、方块、实体/刷怪蛋、生物群系、效果、附魔、粒子、菜单和声音事件），支持英语与简体中文；中文词汇表结合 `modvoxel:ui/names/zh_whole.tsv` 中的全名覆盖与 `modvoxel:ui/names/zh_tokens.tsv` 令牌表，并确保未知的未来令牌不残留 ASCII。`modvoxel:ui/strings/en_us.tsv` 和 `modvoxel:ui/strings/zh_cn.tsv` 保存框架字符串。测试验证内置物品和方块具有自然的 `zh_cn` 名称，不含原始 id 或英文残留。
- **容器与工作站菜单**（`ContainerScreen` + `ContainerModel`）：模型支持由真实 `WorkstationMenu`/`MenuSession` 驱动的菜单，包括箱子/通用容器（27/动态槽位）、熔炉族（3 个输入/燃料/输出槽与实时燃烧/烹饪进度）、工作台 3×3 网格与虚拟结果、切石机结果选择、砂轮、铁砧、锻造台、织布机、制图台、制箭台、讲台、附魔台与 5 槽酿造台；支持左/右点击、Shift 批量合成/快速移动、拖拽分配、光标渲染、临时输入与光标回写及槽位角色/输出限制。附魔台暴露 `enchantingOffers()`、`selectedEnchantOffer()` 与 `selectEnchantOffer(index)`（与客户端 `ContainerEnchant` 同步），酿造台显示实时酿造进度；无法打开的工作站/目标显示只读不可用外壳并附带原因。在捕获游戏输入时右键工作站或容器方块打开对应界面；Android 使用同一模型/屏幕。`--screen container` / `--screen furnace` 仍放置真实方块及物品用于确定性截图。
- **聊天**（`ChatScreen` + `ChatModel`）：滚动历史（系统/玩家/错误色调、固定到底部）、Unicode 文本框（仅在框架文本字段获得焦点时路由 IME 预编辑/提交）、发送、Enter 提交、Tab 补全、输入以 `/` 开头时显示带描述的命令建议标签、Up/Down 召回已发送历史，以及命令桥接。共享框架不内置命令；平台可通过 `ChatModel.registerCommand` 注册名称/描述。`/help` 列出已注册命令（含描述）并支持 `/help <command>`；未知命令报告明确错误。桌面/Android 本地会话通过 `LocalCommandService` 接入 `ChatModel.CommandBridge`，执行本地世界/玩家/进度/保存命令并统一处理建议、历史与错误反馈；具体命令集合见 [`gameplay.md`](gameplay.md) 第 16 节。
- **死亡**（`DeathScreen`）：红色调遮罩、标题、可选原因详情、游戏时长以及“重生”/“返回标题”。`PlayerBody` 已提供生命/氧气与自动重生；桌面不会自动推入死亡界面，平台/测试可推入该界面（`--screen death` 用于展示）。
- **加载**（`LoadingScreen`）：标题、副标题、旋转指示器、带就绪/总数计数的确定进度条、真实阶段标签（准备/生成/完成）以及轮换提示。桌面端的供应器读取真实 `ChunkRenderer` 进度计数，并在显示期间每帧重建可见的 LoadingScreen。由于运行时加载/切换目前在渲染线程上同步执行，该界面目前用于展示和 `--screen loading`；异步世界加载管线可直接驱动它。
- **断开连接**（`DisconnectScreen`）：原因文本、可选重试操作和返回标题。桌面本地会话不自动触发致命网络断开界面；平台可在需要时推入该界面。
- **告示牌编辑器**：`SignEditorRenderer` 与 `SignEditor` 模型支持 IME/拼音输入；桌面端使用 GLFW 预编辑/插入符管线和 `SignEditorInput` 驱动它们。
- **HUD 增补**（`HudOverlayRenderer` + `HudState`）：选中槽位脉冲轮廓、每槽耐久度条、副手槽（提供时）、生命/饥饿/氧气/盔甲分段条和 XP 条/等级（提供时）、Boss 条、动作栏、上下文准星标记（攻击/交互）以及无状态 HUD 面板;Toast 由常驻 `UiHost` 在界面栈之上绘制。基础天空/快捷栏/准星仍位于 `SceneRenderer` 内的 `HudBuilder`；叠加层增补镜像其物理快捷栏几何，并通过视口缩放进行转换。桌面生产会话当前提供真实快捷栏/耐久度数据，Android 提供真实生命、饥饿、氧气、护甲、副手与经验数据；未由平台提供的状态条保持隐藏。进度解锁在桌面显示聊天提示与 Toast（奖励入库存后同步模型），Android 记录日志并发放奖励。`--screen hud` 演示会提供仅用于演示的状态条/副手/Boss/动作栏/攻击准星，用于截图展示。最小 HUD 模式（`HudState.minimal`）会抑制叠加式 HUD 元素（包括可选的模组元素），同时保留由 `SceneRenderer` 绘制的基础快捷栏/准星。
- **Toast 与瞬态覆盖层**:`UiHost.toast(message, status[, durationMs][, icon])` 将消息加入 `UiHostOverlays` 的有界队列(最多保留 4 条,超限淘汰最旧条目),默认时长取自当前主题 `motion().toastMs()`;`UiHost.clearToasts()` 可由平台/测试重置。`UiOverlayPainter.drawToasts` 在 `TOAST` 层绘制于界面栈与模态之上:右上角安全区内堆叠,支持自动换行、状态色条、可选 28 单位图标、弹出/退出缓动与滑入位移;减少动态效果时跳过过渡并保持静态不透明显示；提示框/Toast 背景使用不透明主题底色，其布局区域同步加入文本遮挡集合。桌面 `UiSession` 在切换快捷栏物品时显示带真实物品图标的 INFO Toast,拾取物品时显示 SUCCESS Toast;`ToastAccumulator` 在 900 ms 内合并相同拾取消息,避免快速拾取刷屏。工具提示仍遵循悬停延迟并在按下/视口变化时隐藏;`UiFrameworkTest` 与 `UiExtrasTest` 覆盖 Toast 计时、队列限量、图标/状态绘制、减少动态效果和本地化键。
- **调试叠加层**（`DebugOverlayView` + `DebugHistory`）：分区包括性能（FPS、帧时间、帧数、内存条、FPS/帧时间/粒子历史图表）、世界（位置、区块、生物群系、目标、实体、区块/可见/三角形、粒子、时间、种子）和渲染器（后端、渲染器字符串）。常规高度下使用完整布局，短视口或最小 HUD 下使用紧凑摘要，并提供单块最小摘要。

## 桌面集成与控制

`UiSession` 持有 `UiHost`、`UiSettings`，负责视口/主题/语言应用和 toast；`SessionContext` 持有 `ChatModel`、`DebugHistory` 和 `UiRegistry`；`ScreenRouter` 构建并推入界面。所有 GLFW 输入均在 `InputRouter.handleUiScreenInput` 中转换：

- 指针坐标通过视口从物理坐标转换为虚拟坐标；
- 按键/重复通过 `UiInputMapping` 映射；框架文本字段仅在获得焦点时接收排空后的 `TextInputEvent` 提交/预编辑；IME 焦点（`syncTextInputFocus`）在告示牌编辑器或获得焦点的框架文本字段上启用，其余情况禁用；获得焦点的框架字段会暴露帧缓冲空间的插入符矩形（`UiHost.focusedTextCaretRectangle`），并在焦点/文本/插入符/视口变化时转发给窗口预编辑跟踪器；
- Esc 在捕获输入时打开暂停，并通过 `onBack`/可关闭属性关闭菜单/栈内界面；
- 交互式会话（`--frames 0`，无启动界面）会打开标题界面；带帧数上限的运行（`--frames > 0`）从游戏内开始，因此自动化的水/IME/基准冒烟测试可继续工作；
- 设置 > 控制中的按键绑定通过 `UiInputMapping` 驱动 PlayerController 的移动/跳跃/潜行/冲刺/飞行以及 UI 操作（调试、物品栏、聊天、命令、暂停）；
- 右键方块实体会打开告示牌编辑器或容器界面；容器会释放光标，并在关闭时恢复捕获状态；
- 暂停菜单的保存并退出会保存到 `saves/<world>.mvw` 并请求关闭；截图会写入配置路径或 `screenshots/modvoxel-pause.png`；
- 对于交互式会话（`--frames 0`），`UiSettings` 会持久化到 `~/.modvoxel/client.properties`，涵盖主题、语言、UI/GUI 缩放、渲染距离、FOV、垂直同步、窗口模式/分辨率、粒子、平滑光照、减少动态效果、字幕、鼠标灵敏度、反转 Y 轴、触摸控制和音量滑块。损坏或缺失的值会确定性回退。带帧数上限的运行、`--no-config` 运行和测试绝不读写用户文件，保持截图确定性；
- 窗口模式变化通过 GLFW 实时应用（窗口化、无边框全屏、在存在显示器视频模式时使用全屏；全屏会选择与配置分辨率最接近的显示器视频模式），F11 在窗口化/全屏间切换。GLFW 帧缓冲尺寸、窗口尺寸、内容缩放、最大化和窗口位置回调，以及每轮轮询的指标刷新会更新虚拟视口、DPI 缩放、光标映射和 IME 插入符矩形，无需重启；
- `--theme <dark|light|high-contrast>`、`--ui-scale <auto|0.5..3.0>`（默认 `auto`）、`--language <en_us|zh_cn>` 设置初始设置；`--screen` 取值：`none`、`inventory`、`inventory-crafting`、`inventory-equipment`、`pause`、`pause-confirm`、`debug`、`sign`、`title`、`worlds`、`settings`、`settings-controls`、`settings-audio`、`settings-language`、`settings-accessibility`、`settings-mods`、`settings-about`、`chat`、`death`、`loading`、`hud`、`container`、`furnace`。`--resize-test` 在 30 帧内运行五个实时调整大小阶段（初始、960x540、1920x1080、1280x720、640x360），并在提供 `--screenshot` 时写入带编号的截图；`--no-config` 禁用持久化。

## 模组 UI API

公开扩展点位于 `dev.modvoxel.client.ui`：

- `UiRegistry` / `ScreenRegistry`（通过 `UiRegistry.screenRegistry()` 获取）：注册界面（`register`/`registerScreen`、`open`/`openScreen`、`create`/`createScreen`、`descriptors`）、按键绑定描述符（`registerKeybinding`）、HUD 元素（`registerHudElement`）、主题（`registerTheme`/`applyTheme`），并将控件类型委托给 `WidgetFactory`。
- `WidgetFactory`：注册带命名空间的控件类型 id，其创建器返回普通 `UiNode`，因此自定义控件会继承布局、焦点、tooltip、主题和无障碍能力。
- `UiStrings.withOverrides(Map<String,String>)` 按语言叠加模组本地化键（将结果传给 `UiHost.setStrings`）；`UiStrings.plural(key, count, args...)` 选择 `key.one` / `key.other`，其中 `{0}` = count。
- `UiThemeLoader` / `UiRegistry.registerOrReplaceTheme` 加载数据驱动的 JSON 主题并热重载模组主题，而不影响内置主题。
- `UiLayer` 定义有序的绘制层（`HUD`、`MOD_HUD`、`SCREEN`、`MODAL_SCRIM`、`MODAL`、`TOAST`、`TOOLTIP`、`DEBUG`）及其 `zIndex()`；`UiOverlayComposer`/`UiHost` 遵循该顺序。

验证与确定性：

- id 使用 `ResourceLocation`（`namespace:path`）；命名空间 `modvoxel` 和 `minecraft` 为内置 UI 保留，模组注册时会被拒绝。
- 重复的界面/按键绑定/HUD/控件/主题 id 会抛出异常（`IllegalStateException`）；空白/无效描述符会抛出异常（`IllegalArgumentException`）。
- `screens()` 和 `keybindings()` 按规范 id 排序；`hudElements()` 按 `order` 再按 id 排序；`themeNames()` 先列出内置主题，再列出排序后的模组主题。不存在静态可变注册表状态；每个平台/运行时拥有自己的 `UiRegistry`。
- 界面工厂在打开时校验（返回的 id 和 modal 标志必须与注册一致）。HUD 元素接收的 `HudContext` 包含视口、主题、字符串、HUD/调试状态、时间、减少动态效果标志以及解析后的锚点坐标（`TOP_LEFT/TOP_CENTER/TOP_RIGHT/
  CENTER/BOTTOM_LEFT/BOTTOM_CENTER/BOTTOM_RIGHT` 加偏移）。`visibleInMinimal=false` 的元素在最小 HUD 模式下会被跳过。
- 平台渲染在 HUD 可见时调用 `UiOverlayComposer.paint(canvas, host, text, hudState, debug, history, registry)`，以包含模组 HUD 元素。

示例（与 `UiRegistryModExtensionTest` 中的测试专用示例模组一致）：

```java
UiRegistry ui = new UiRegistry();

ResourceLocation badgeType = ResourceLocation.of("samplemod", "badge");
ui.registerWidget(badgeType, (id, label) -> {
    UiButton badge = UiButton.secondary(label, null);
    badge.id(id).enabled(false, "Read-only test widget");
    return badge;
});

ResourceLocation panelId = ResourceLocation.of("samplemod", "panel");
ui.registerScreen(panelId, "samplemod.panel.title", false, host -> new UiScreen(panelId.toString()) {
    @Override
    protected UiNode build() {
        UiColumn column = new UiColumn(host().theme().spacing().sm())
                .padding(host().theme().spacing().lg());
        column.add(new UiLabel(host().strings().text("samplemod.panel.title"), UiTextRole.HEADING));
        column.add(ui.widgets().create(badgeType, "samplemod.badge", "Sample badge"));
        return column;
    }
});

ui.registerKeybinding(ResourceLocation.of("samplemod", "open_panel"), "F9", "Open the sample mod panel");

ui.registerHudElement(ResourceLocation.of("samplemod", "status_badge"),
        UiRegistry.HudAnchor.TOP_RIGHT, 10, -8.0f, 8.0f, false, (painter, context) -> {
            painter.fill(new UiRect(context.anchorX() - 16.0f, context.anchorY(), 16.0f, 16.0f),
                    context.theme().palette().accent(), 1.0f);
        });

UiTheme midnight = ui.registerTheme("samplemod:midnight", UiTheme.DARK.withId("samplemod:midnight"));
// Platform handler: ui.openScreen(panelId, host); ui.applyTheme("samplemod:midnight", host);
```

## 验证

所有命令均使用 JDK 25（`JAVA_HOME=C:/Program Files/Microsoft/jdk-25.0.5.103-hotspot`）。

```bash
./gradlew :client-core:test :desktop:test
./gradlew :desktop:runClient --args="--mods .work/desktop-run/mods --backend opengl \
  --width 960 --height 540 --frames 24 --seed 42 --demo \
  --screen title --screenshot .work/round4-final/title-960.png"
```
使用 `--frames 24`（或更多）以获得稳定后的截图：界面进入/退出过渡最长需要 `motion().normalMs`（200 ms），因此 6 帧截图会捕捉到淡入淡出中途的半透明状态。
对于实时调整大小/DPI 冒烟测试，请运行：

```bash
./gradlew :desktop:runClient --args="--mods .work/desktop-run/mods --backend opengl \
  --resize-test --screen title --screenshot .work/round4-final/title-resize.png"
```

每个阶段打印一行 `RESIZE stage=...`（包含 `requested`、实际 `framebuffer`、虚拟画布尺寸、缩放和操作系统内容缩放），写入 `title-resize-{1..5}m{height}.png`，并以 `RESIZE-TEST OK stages=5 screenshots=5` 结束。

无头 UI 测试覆盖以下套件（`BitmapFontTest`、`TextRendererTest` 与 `SignEditorRendererTest` 见 [`text-input.md`](text-input.md)；各模块总计见 [`testing.md`](testing.md)）：

- `UiResourceCatalogTest`（10 项）— 内置主题完整资源与快照、独立主题不依赖代码默认值、主题缺失/未知/畸形字段失败、`defaults.json` 默认值与边界、`layout.json` 视口/面板尺寸、语言表与匹配消息表、字体家族资源、JSON 错误资源标识与字段路径、TSV BOM/空白/重复键、位图字形表加载与失败。
- `UiJsonTest`（5 项）— 严格 JSON 值/顺序、未转义控制字符、非标准数字、重复键/尾随内容/非 JSON 空白、语义辅助错误路径。
- `UiGlyphsTest`（4 项）— 43 个字形/158 条命令的加载与绘制、无效绘制无操作、未知/缺失/非法命令与几何错误、显式资源加载与缺失失败。
- `IconPaletteDataTest`（4 项）— 调色板值、方块规则与分类、全部绘制颜色资源与共享引用解析、缺失/畸形/未知字段快速失败。
- `UiTsvTableTest`（2 项）— BOM/注释/空行/行结束符解析，畸形行、空键与重复键的行号诊断。
- `UiVirtualListTest` — 虚拟化列表控件的仅绘制视口内行、滚动绑定、指针/右键选择以及键盘导航/显露。
- `UiFrameworkTest` — 视口缩放/DPI/吸附/安全区域/断点、弹性增长/收缩、主题对比度与运行时切换、黄金布局几何、焦点遍历、控件（按钮/复选框/滑块/下拉/单选/文本字段）、模态栈/焦点陷阱/调暗并替换下层（无幽灵卡片或文本渗漏）、滚动限制/滚轮/拖拽、动画时钟与减少动态效果绕过、toast 计时、tooltip/禁用原因/无障碍树、IME 文本路由与插入符矩形、声音钩子和手柄 `UiAction` 路由。
- `UiExtrasTest` — JSON 主题深度合并/校验/热重载、复数化、按键绑定冲突检测、设置搜索/重置/按键冲突拒绝、聊天历史与命令描述、世界重命名/复制提示流程、调试粒子历史、断开连接重试、死亡原因，以及新设置/配方/toast 键和显示名称的英/中本地化。
- `UiScreensTest` — 标题（包括禁用的多玩家原因、紧凑和中文高对比度布局）、世界选择/创建/加载/删除/空状态/当前世界保护、暂停操作与退出确认（包括以编程方式打开/取消确认）、全部七个设置选项卡 + 窗口模式和分辨率选项/能力行为 + 主题/高对比度/减少动态效果/语言/按键绑定捕获及设置钳制，以及标题/设置/世界选择/暂停确认在 589x1237、640x360、960x540、1280x720、1568x1056、1920x1080 和 2400x1080 宽高比下的表现、聊天发送/帮助/命令执行/命令建议/Tab 补全/关闭、容器模型转移/拆分/Shift/熔炉限制、箱子/熔炉/不支持容器的界面、死亡/加载/断开连接、物品栏选项卡/槽位/分辨率。
- `UiRegistryModExtensionTest` — 命名空间校验、保留命名空间、重复项、工厂不匹配处理、确定性排序、示例模组界面/控件/按键绑定/HUD/主题、带安全区域边距的 HUD 锚点解析和最小模式过滤、`WidgetFactory` 复用。
- `UiOverlayComponentsTest` — `DebugHistory` 环形缓冲区、1x/2x 和最小模式下的 HUD 状态条/Boss/动作栏/副手/耐久度/准星、调试完整/紧凑/最小渲染，以及合成器顺序与调整大小重新同步。
- `UiItemIconsTest` — 确定性非空白图标覆盖、缓存、模组覆盖以及工具、盔甲、食物、桶、瓶、船、矿车、花、作物、珊瑚、铜阶段、玻璃、墙、盆栽和对等物品种类的家族/方块区分；以及 `IconGalleryScreen` 在桌面和手机宽高比下的分页/无障碍。
- `UiDropdownTest` — 弹层可见与跨主题/缩放选项选择、逃逸滚动裁剪并在外部点击或 Esc 时关闭、键盘导航滚动与确认，以及靠近底部边缘时向上翻转并保持在视口内。
- `UiTextClippingTest` — 每个缩放与主题下的换行高度符合物理字体度量、tooltip 多行正文完整、标题多玩家副标题/提示跨主题语言 DPI 完整、列表行标题/副标题适配测量高度，以及文本遮挡不裁切弹出文本。
- `UiOverlayOcclusionTest` — 提示框/Toast 同时可见时底层文本按多个面板区域剔除且前景文本保留、HUD 经 `UiOverlayComposer` 绘制路径同样被遮挡、提示框与 Toast 背景不透明、长文本换行裁切并保持在视口边界内。
- `UiRoundedRenderingTest` — 圆角填充与描边保持在主题与缩放下的边界内、活动裁剪矩形裁剪，以及选中列表行角部单次混合。
- `InventoryModelTest`、`InventoryScreenViewTest`、`InventoryLocalizationTest` 和 `UiOverlayTest` — 物品栏模型、框架与 `UiOverlayComposer` 叠加层测试，覆盖物品栏模型/合成语义以及暂停/调试覆盖。`InventoryTestSupport` 持有共享的基础模组测试夹具和宿主辅助方法。模型测试覆盖槽位布局/点击/合成/装备语义；视图测试覆盖渲染、拖拽/右键拖拽分发、搜索/排序/过滤、配方书搜索/分类过滤、多页分页和点击填充、翻页保留滚动位置、分页栏可见与边界焦点回退，以及 589x1237/640x360/1920x1080 渲染；本地化测试验证每个基础物品和方块都具有本地化 zh_cn 名称，无 ASCII 残留或原始标识符。
- `WorkstationContainerUiTest`（2 项）— 真实工作台菜单的 3×3 合成、Shift 批量合成、光标/槽位点击与无障碍槽位 ID，以及切石机结果选项按钮和可用性。
- `UiInputMappingTest`（`desktop`，1 项）— GLFW↔UI 按键映射和默认按键绑定往返；`ClientOptionsTest`（3 项）覆盖所有 `--screen` 取值、`--theme/--ui-scale auto/--language`、`--resize-test` 和 `--no-config`；`ClientSettingsStoreTest`（1 项）覆盖持久化往返和损坏/缺失文件回退。

最终验证证据位于 `.work/round4-final/`：`client-core` 177 项、`desktop` 22 项测试通过；`:desktop:runClient` 以 `--backend opengl --width 960 --height 540 --frames 5 --seed 42 --screen settings` 在最终 22 模组构建上渲染 5 帧设置界面并通过（`Loaded 22 mod(s)`、`screen=SETTINGS`、`Rendered 5 frames in 349 ms`，截图 `opengl-settings.png`）；OpenGL 与 Vulkan 各完成 3 帧冒烟（22 模组、640x360、seed 42，分别 `Rendered 3 frames in 416 ms` 与 `573 ms`）；水视图 30 帧通过（`Rendered 30 frames in 793 ms; chunks=169 meshes=53 visibleChunks=29 visibleTriangles=20278 uploads=38 particles=113`，截图 `water-view-30.png`）。完整结果见 [`testing.md`](testing.md) 与 [`android.md`](android.md)；GLES 运行期当前环境缺 EGL 库，GLES 着色器语法由 `glslangValidator` 校验。

以下为可重新生成的界面画廊截图清单，覆盖 960x540、1280x720 以及（选定界面）1920x1080，并涵盖 OpenGL、Vulkan 与 GLES/ANGLE：

- `{title,worlds,pause,settings-video,settings-controls,settings-audio,settings-language,
  settings-accessibility,settings-mods,settings-about,inventory,chat,death,loading,container,
  furnace,hud,debug}-960.png`
- `{title,worlds,pause,settings-video,settings-controls,inventory,chat,death,loading,container,
  furnace,hud,debug,title-zh}-1280.png`
- `{title,inventory,settings-video,debug}-1920.png`
- `{title-gles-960,inventory-gles-960,title-gles-1280,settings-video-gles-960}` 和
  `{title-vulkan-960,inventory-vulkan-960,title-vulkan-1280}`
- 无障碍/语言变体：`title-hc-150-960.png`、`title-zh-150-960.png`、`settings-accessibility-hc-150-960.png`、`title-zh-960.png`、`inventory-zh-960.png`。
- 最终打磨截图：`inventory-crafting-960.png`、`inventory-equipment-960.png`、`inventory-crafting-1280.png`、`inventory-crafting-zh-1280.png`、`inventory-equipment-1280.png`、`inventory-equipment-zh-1280.png`、`inventory-crafting-1568x1056.png`、`inventory-equipment-1568x1056.png`、`inventory-crafting-1920.png`、`inventory-equipment-1920.png`、`inventory-crafting-640x360.png`、`inventory-equipment-640x360.png`、`inventory-crafting-589x1237-zh.png`、`inventory-equipment-589x1237-zh.png`、`pause-confirm-1280.png`、`pause-confirm-zh-1280.png`、`worlds-1280.png`、`worlds-zh-1280.png`、`worlds-640x360.png`、`worlds-589x1237.png`、`settings-video-1280.png`、`settings-video-zh-1280.png`、`settings-video-640x360.png`、`settings-video-589x1237.png`、`title-640x360.png`、`title-589x1237.png`、`title-hc-150-1280.png`、`title-vulkan-new-1280.png`、`inventory-crafting-vulkan-1280.png`、`title-gles-new-1280.png`、`inventory-crafting-gles-1280.png`、`inventory-equipment-gles-1280.png`、`inventory-equipment-vulkan-1280.png`，以及五个实时调整大小阶段 `title-resize-{1m1056,2m540,3m1080,4m720,5m360}.png`。

GLES 运行需要从 ANGLE 发行版暂存（临时复制到项目工作目录，然后移除）ANGLE `libEGL.dll` 和 `libGLESv2.dll`；缺少暂存的 EGL/ANGLE 提供程序时，GLFW 会报告 `EGL: Library not found`。本轮最终环境的 GLES 运行期缺少 EGL 库，因此 GLES 地形/水体着色器语法通过 `glslangValidator` 校验，OpenGL 与 Vulkan 完成运行冒烟及专项截图核验。

## 限制

- 基础 HUD 天空/快捷栏/准星来自 `SceneRenderer` 中的 `HudBuilder`；叠加层无法在 `HUD CrosshairStyle.HIDDEN` 时移除基础准星，也无法在最小 HUD 模式下隐藏基础快捷栏；它只添加选中脉冲、耐久度以及可选的生存/Boss/动作栏/副手/经验元素。
- 桌面本地会话的 HUD 仍以快捷栏/耐久度为主（完整生存条仅在演示/Android 显示），共享 UI 不接入网络会话；粒子密度控制、平滑光照开关、字幕来源与运行时模组启用/禁用仍为带明确原因的只读/禁用设置。音频音量/静音控件实时生效（参见 [`docs/audio.md`](audio.md)）。
- 窗口化实时调整大小/DPI 和分辨率更改由自动调整大小冒烟测试覆盖；无边框/独占全屏切换需要交互式桌面会话，不属于无头截图套件的一部分（设置选项/禁用原因路径已通过无头测试，自动化仅演练窗口化路径）。
- 世界加载/切换在渲染线程上同步执行；加载界面真实且可刷新，但尚未由异步加载管线驱动。
- 聊天命令通过共享 `ChatModel` 命令桥与 `LocalCommandService` 执行本地世界/玩家/进度命令，并接入建议、历史与反馈；具体命令集合见 [`gameplay.md`](gameplay.md) 第 16 节。
- 容器和物品栏槽位共享相同的单击/右键/拆分/Shift/双击快速移动以及拖拽/右键拖拽分发语义。
- Android 驱动相同的常驻 `UiHost`/`UiOverlayComposer` 和 `UiRegistry`；其余差异记录在 `docs/android.md` 中（共享告示牌编辑器路径缺少完整的软键盘端到端验证、SettingsScreen 未在模拟器上完整演练、仅 GLES）。
- 自动 UI 缩放旨在提供可读的虚拟画布，同时尊重操作系统内容缩放（例如 1920x1080 显示器在 175% 缩放下会产生约 1097x617 的虚拟画布；1280x720 在 175% 下会产生约 731x411 的紧凑画布）。当希望使用特定虚拟尺寸时，仍可使用固定 `--ui-scale`/UI 缩放预设。
- 在模态对话框下，下层界面栈被有意不绘制（模态遮罩使用调暗的实时场景/HUD）；这避免了分离管线中的文本渗漏和空白幽灵面板，代价是不显示被覆盖菜单的冻结快照。
