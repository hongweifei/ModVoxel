# 资源系统

本文档说明 ModVoxel 的资源目录、读取契约、严格解析与校验规则、当前资源清单以及代码与资源的边界。资源位置使用带命名空间的 `ResourceLocation`，逻辑位置写成 `namespace:path`，类路径条目写成 `namespace/path`。

## 1. 资源目录约定

- 核心运行时资源位于各模块的 `modules/<module>/src/main/resources/modvoxel/<path>`，逻辑位置为 `modvoxel:<path>`；客户端、桌面、联机与渲染核心共享 `modvoxel` 命名空间。
- 模组资源位于模组 JAR 或解压目录根部的 `<modId>/<path>`，逻辑位置为 `<modId>:<path>`。内置内容模组使用 `modvoxel.<id>` 命名空间，数据表位于 `modvoxel.<id>/data/`。
- 模组描述符固定为模组 JAR 或解压目录根部的 `modvoxel.mod.json`。22 个可加载内置内容包（`base` + 21 个内容家族主题包）各自提供 `modvoxel.mod.json`，`mods:kit` 为共享库且无描述符；Android 构建将这些根描述符汇总为生成资源 `assets/modvoxel/bundled-mods.json`，并受 `ContentProfile` 与 `ContentOwnership` 约束。
- `api` 模块的产品版本资源由 `GenerateVersionResourceTask` 生成到 `modules/api/build/generated/version-resources/modvoxel/version.properties`，再进入核心类路径供 `modvoxel:version.properties` 读取；内容来自根 `gradle.properties` 的 `modvoxel.version`，当前为 `0.1.0`。
- Android 的 `syncGlesShaders` 任务将 `modules/client-core/src/main/resources/modvoxel/shaders/gles` 复制到 APK 资产目录 `assets/modvoxel/shaders/gles`；`generateBundledModsResource` 任务将 active profile 选中的 22 个可加载模组根描述符按依赖顺序汇总为 `assets/modvoxel/bundled-mods.json`。
- 测试资源位于模块的 `src/test/resources`，测试夹具资源位于 `src/testFixtures/resources`，与主资源使用同一套验证规则。

`ResourceLocation` 校验规则：

- 命名空间匹配 `[a-z0-9_.-]{1,64}`，不得为 `.` 或 `..`。
- 路径匹配 `[a-z0-9_./-]{1,192}`，不得以 `/` 开头或结尾，也不得包含空路径段、`.` 或 `..` 路径段。

## 2. 资源读取契约

### 2.1 `ResourceManager` 与类路径实现

`dev.modvoxel.api.resource.ResourceManager` 是只读资源访问契约：

| 方法 | 契约 |
| --- | --- |
| `open(ResourceLocation)` | 返回调用方拥有的新输入流。 |
| `readBytes(ResourceLocation)` | 读取完整字节并返回独立副本，调用方修改副本不会污染缓存。 |
| `readUtf8(ResourceLocation)` | 按严格 UTF-8 解码并返回文本，缓存解码结果。 |
| `exists(ResourceLocation)` | 仅在所有来源均不提供该位置时返回 `false`；来源打开失败时快速抛出异常。 |
| 文本重载与 `close()` | 接受 `namespace:path` 文本；`close()` 幂等并清理缓存。 |

`dev.modvoxel.api.resource.ClasspathResourceManager` 按有序 `ResourceSource` 列表实现该契约：

- 资源字节与严格 UTF-8 文本按需缓存；成功读取后复用，不重复访问底层来源。
- 资源缺失、来源 I/O 失败、非法 UTF-8 与关闭后的读取均抛出 `dev.modvoxel.api.resource.ResourceException`。
- `ResourceException.resourceId()` 返回失败的 `namespace:path`，`source()` 返回实际来源或缺失时查询过的来源名称；异常消息同时携带位置与来源信息。
- `ClasspathResourceManager.core()` 使用当前类加载器创建核心资源管理器，来源名为 `classpath:modvoxel-core`。
- `ClasspathResourceSource` 将 `namespace:path` 映射为类加载器条目 `namespace/path`，供核心与模组来源共同使用。

### 2.2 核心入口 `ClientResources`

`dev.modvoxel.client.resource.ClientResources` 持有共享核心管理器，通过 `modvoxel:<path>` 读取客户端、桌面与 Android 共享资源。它提供 `manager()`、`readUtf8`、`readBytes`、`open` 与 `exists` 的文本/位置重载；缺失、读取失败、非法 UTF-8 与关闭后访问均以 `ResourceException` 快速失败。着色器、音频配置、UI 表、视觉/液体参数与联机默认配置均通过该管理器读取并复用缓存。

### 2.3 模组上下文与加载结果

- `ModContext.resources()` 在模组初始化阶段返回加载会话的共享 `ResourceManager`，模组可读取自身随包资源与核心资源。
- `ModLoadResult.resources()` 返回同一会话的共享管理器。加载器先加入共享 API 类加载器上的 `classpath:modvoxel-core`，再按依赖解析后的初始化顺序加入每个模组的 `mod:<modId>` 来源。
- `GameRuntime.resources()` 暴露同一会话的 `ResourceManager`，供前端与工具读取已加载资源。
- `ModLoadResult.close()` 清空资源缓存并关闭模组类加载句柄；关闭后的资源读取抛出 `ResourceException`，类加载器随结果关闭。

### 2.4 `RuntimeVersion`

`dev.modvoxel.api.version.RuntimeVersion` 通过 `ClasspathResourceManager.core()` 读取 `modvoxel:version.properties`：

- 资源缺失、非法 UTF-8、读取失败抛出带资源位置与来源的 `ResourceException`。
- 文本支持文件开头可选的 UTF-8 BOM、空行以及以 `#`/`!` 开头的注释行；数据行格式为唯一的 `version=<semantic-version>` 条目，键与值两侧空白会被裁剪，未知键、重复条目、空键/空值、缺失 `version` 与非法语义版本均以带资源位置和行号的 `ResourceException` 快速失败。
- `RuntimeVersion.text()` 与 `semantic()` 返回该资源解析出的产品版本；当前为 `0.1.0`。`RuntimeVersionTest` 覆盖资源加载、缺失、非法 UTF-8 与格式错误。

### 2.5 来源覆盖顺序与快速失败

- 来源列表按低优先级到高优先级排列；同一 `ResourceLocation` 由多个来源提供时，靠后的来源覆盖靠前的来源。核心来源位于首位，后加载的模组按初始化顺序位于其后。
- 查找从高优先级向低优先级进行；高优先级来源打开、读取或 UTF-8 解码失败时立即抛出 `ResourceException`，不会改用低优先级内容。全部来源均不含该位置时抛出列出已查询来源的 `ResourceException`。
- 资源命名空间是内容归属约定；共享管理器按来源顺序解析位置，不将命名空间作为访问控制边界。模组使用自身命名空间发布内容，核心资源使用 `modvoxel`。

## 3. 严格解析与资源校验

### 3.1 构建期 `ValidateResourcesTask`

`build-logic/modvoxel-conventions` 提供 `ValidateResourcesTask`，在每个 Java 与 Android 模块注册 `validateResources` 并接入 `check` 与 `build`；根任务 `./gradlew validateResources` 遍历所有模块的 `src/main/resources`、`src/test/resources` 与 `src/testFixtures/resources`，汇总错误后以失败文件路径列表快速失败。当前 **33 个模块**通过验证。规则如下：

- **JSON**：严格 UTF-8 解码；允许文件开头可选的 UTF-8 BOM；使用严格 `JsonReader` 递归遍历，空文档、语法错误、重复对象键与尾随内容均拒绝。重复键按对象作用域检查，错误消息包含文件路径、读取器位置与 JSON 指针字段路径（例如 `/outer/key`）；构建期不执行具体资源的业务 schema 校验。
- **TSV**：严格 UTF-8 解码；允许文件开头可选的 UTF-8 BOM，拒绝内容内再次出现的 BOM；接受 LF、CRLF 与 CR 行结束符；空白行以及以 `#` 开头的行跳过；数据行至少包含两个制表符分隔字段，所有数据行列数必须与首行数据一致；首列键非空且唯一；显式空字段用于表达可选列的未设置值，非空字段不得仅含空白且不得包含首尾空白。仅含空行或注释的文件作为空表通过。错误包含文件路径与行号。
- **PNG**：检查 8 字节签名 `89 50 4E 47 0D 0A 1A 0A`。
- **SVG**：使用命名空间感知的 SAX 解析器，禁用 DOCTYPE、外部通用实体与外部参数实体，确认文档可解析且根元素本地名为 `svg`。
- **SPIR-V**：文件长度至少 20 字节且为 4 字节对齐，小端魔数为 `0x07230203`。
- 其他扩展名不参与自动格式校验。

`ValidateResourcesTaskTest` 覆盖重复 JSON 键与嵌套字段路径、JSON 尾随内容/空文档/非法 UTF-8、TSV 列数不一致/空键/重复键/无制表符行/空白字段/首尾空白/非法 UTF-8/内嵌 BOM/显式可选空列/空文件与仅注释文件、PNG 签名、SVG 根元素/语法与 SPIR-V 魔数/对齐。

### 3.2 运行时严格资源解析

- **UI**：`UiJson` 是主题、默认设置、布局与字形共用的严格 RFC 8259 解析器，拒绝重复键、尾随内容、非法转义、未转义控制字符与非标准数字，错误携带资源标识与 `$` 字段路径；`UiThemeLoader`、`UiSettingsDefaults`、`UiLayoutData` 与 `UiGlyphCatalog` 校验字段白名单、值域与几何范围。`IconPaletteData` 与绘制颜色资源、视觉/液体/粒子配置使用 `StrictJson` 执行严格解析，缺失/非法字段以资源标识和字段路径快速失败。
- **音频**：`AudioJson` 拒绝注释、尾随逗号、非有限数值、重复对象键、非法转义、尾随内容与过深嵌套；`SoundRoutingData`、`TrackData`、`MaterialData`、`ArchetypeData`、`CatalogData`、`PresetData` 按需加载一次并缓存不可变快照；`AudioResourceTest` 校验资源驱动数据、不可变性与严格失败。
- **桌面默认配置**：`ClientDefaults` 通过 `ClientResources` 读取 `modvoxel:config/client-defaults.tsv`，严格校验七列表格 `key	type	default	min	max	allowed	auto`、作用域（`setting.`/`cli.`/`window.`）、类型、范围、枚举与 `auto` 值；`setting.uiScale` 声明 `1.0..3.0` 与 `auto = 0.0`。
- **联机默认配置**：`ServerDefaults` 通过 `ResourceManager` 读取 `modvoxel:network/server-defaults.json`，使用 `StrictJson` 校验唯一的 11 个字段；缺失、尾随、重复键、未知字段、类型与范围错误快速失败。
- **模组数据与形状表**：模组使用 `ModContext.resources()` 读取 `modvoxel.<id>/data/*.tsv`；`mods:kit` 的 `ResourceTsv` 要求固定列数、非空字段、无首尾空白、唯一首列，并以带位置和行号的 `ResourceException` 拒绝错误。`ShapeTable` 严格读取 `modvoxel.kit:data/shapes.tsv`（9 列、连续盒体序号与坐标范围），提供 20 个声明式命名形状。
- **Android bundled 模组**：`GenerateBundledModsResourceTask` 校验 22 个可加载包根描述符的版本、未知字段、重复 id、依赖存在性与顺序，生成 `assets/modvoxel/bundled-mods.json`（10,672 B）；`BundledMods` 从该资源读取预加载描述符列表并结合 `ContentProfile` 校验 JSON、字节上限、字段、版本、依赖顺序、重复 id 与 profile 包集合，Java 代码中不保存描述符副本。`content/ownership/26.4.1.tsv` 由 `verifyThemeOwnership` 校验，运行期由 `ContentOwnership` 校验注册表路径归属。

## 4. 当前资源统计与清单

当前仓库资源核对结果：

- `modules/**/src/main/resources/**`：**163 个文件、467,745 B**（JSON 56、TSV 81、frag 8、vert 8、spv 8、txt 2）。
- `modules/**/src/test/resources/**`：**1 个文件、11 B**；合计主资源与测试资源 **164 个文件、467,756 B**。
- 模组资源：**96 个文件、139,307 B**；其中 22 个内容模组 **95 个文件、137,582 B**（22 个根描述符 + 73 个数据表 TSV，含 `base` + 21 个内容家族主题包），`mods:kit` 的 `shapes.tsv` **1 个文件、1,725 B**。
- Android 生成资源：`bundled-mods.json` **10,672 B**（22 个模组，受 `ContentProfile` 约束）。
- 最终 APK 资源条目：**135 个、589,900 B**，包括 `bundled-mods.json`、8 个 GLES 着色器（`assets/` 与 `modvoxel/` 双路径共 16 个条目）、75 个模组/归属数据 TSV、23 个 UI/图标/字形资源以及 `modvoxel/version.properties`（`0.1.0`）。

### 4.1 `client-core`（49 文件）

`modules/client-core/src/main/resources`：

- `modvoxel/audio/`：`sound-mappings.json`、`tracks.json`；`audio/synth/`：`archetypes.json`、`catalog.json`、`combat.json`、`event.json`、`item.json`、`materials.json`、`player.json`、`ui.json`、`weather.json`。
- `modvoxel/shaders/gles/`：`terrain.vert`、`terrain.frag`、`hud.vert`、`hud.frag`、`overlay.vert`、`overlay.frag`、`text.vert`、`text.frag`。
- `modvoxel/ui/`：`defaults.json`、`glyphs.json`（8,373 B，43 glyphs、158 命令）、`layout.json`、`icon/palettes.json`（19,444 B）、`icon/{block,food,item,object,plant,shared,tool,treasure}-colors.json`（8 文件共 20,081 B，1,035 个十六进制颜色字面量）、`fonts/bitmap5x7.tsv`、`fonts/desktop-families.txt`、`fonts/android-families.txt`、`names/zh_tokens.tsv`、`names/zh_whole.tsv`、`strings/en_us.tsv`、`strings/zh_cn.tsv`、`strings/languages.tsv`、`themes/dark.json`、`themes/light.json`、`themes/high-contrast.json`。
- `modvoxel/visual/`：`environment.json`、`particles.json`。
- `modvoxel/world/liquid/`：`custom.json`、`lava.json`、`rules.json`、`water.json`；`modvoxel/world/palettes/semantic.json`。

### 4.2 `desktop`（17 文件）

`modules/desktop/src/main/resources`：

- `modvoxel/config/client-defaults.tsv`。
- `modvoxel/shaders/gl/`：`terrain.vert`、`terrain.frag`、`hud.vert`、`hud.frag`、`overlay.vert`、`overlay.frag`、`text.vert`、`text.frag`。
- `modvoxel/shaders/vulkan/`：`terrain.vert.spv`、`terrain.frag.spv`、`hud.vert.spv`、`hud.frag.spv`、`overlay.vert.spv`、`overlay.frag.spv`、`text.vert.spv`、`text.frag.spv`。
- Vulkan GLSL 源文件位于 `modules/desktop/shaders/vulkan`，由 `modules/desktop/tools/compile-shaders.sh` 生成 SPIR-V 资源。

### 4.3 内置内容模组（96 文件，22 内容包 + kit）

22 个可加载内容包在各自 `modules/mods/<name>/src/main/resources/modvoxel.mod.json` 提供描述符；数据表位于 `modvoxel.<id>/data/`。各模块资源文件数如下（含根描述符，数据表均为 TSV）：

- `mods/base`（13 文件）：`modvoxel.base/data/parity/` 下 `biomes.tsv`、`block_entities.tsv`、`blocks.tsv`、`cooking.tsv`、`effects.tsv`、`enchantments.tsv`、`entities.tsv`、`items.tsv`、`menus.tsv`、`particles.tsv`、`sounds.tsv`；`modvoxel.base/data/advancements.tsv`（7 条原创进度）；根描述符。
- `mods/color`（6 文件）：`color_blocks.tsv`、`colors.tsv`、`migrated_blocks.tsv`、`migrated_items.tsv`、`tag_names.tsv`；根描述符。
- `mods/copper`（4 文件）：`block_kinds.tsv`、`oxidation_stages.tsv`、`waxed_suffixes.tsv`；根描述符。
- `mods/wood`（5 文件）：`migrated_blocks.tsv`、`migrated_items.tsv`、`poplar_leaves.tsv`、`woods.tsv`；根描述符。
- `mods/stone`（3 文件）：`granite_families.tsv`、`stone_families.tsv`；根描述符。
- `mods/deepslate`（4 文件）：`deepslate_families.tsv`、`migrated_blocks.tsv`、`migrated_items.tsv`；根描述符。
- `mods/tuff`（2 文件）：`blocks.tsv`；根描述符。
- `mods/dripstone`（2 文件）：`blocks.tsv`；根描述符。
- `mods/nether_stone`（4 文件）：`blackstone_families.tsv`、`migrated_blocks.tsv`、`migrated_items.tsv`；根描述符。
- `mods/sandstone`（2 文件）：`sandstone_families.tsv`；根描述符。
- `mods/ocean_blocks`（2 文件）：`blocks.tsv`；根描述符。
- `mods/end_blocks`（4 文件）：`blocks.tsv`、`migrated_blocks.tsv`、`migrated_items.tsv`；根描述符。
- `mods/amethyst`（2 文件）：`blocks.tsv`；根描述符。
- `mods/sculk`（5 文件）：`block_entities.tsv`、`blocks.tsv`、`migrated_blocks.tsv`、`migrated_items.tsv`；根描述符。
- `mods/earth`（2 文件）：`blocks.tsv`；根描述符。
- `mods/minerals`（4 文件）：`migrated_blocks.tsv`、`migrated_items.tsv`、`ores.tsv`；根描述符。
- `mods/equipment`（4 文件）：`items.tsv`、`migrated_blocks.tsv`、`migrated_items.tsv`；根描述符。
- `mods/farming`（5 文件）：`cooking.tsv`、`items.tsv`、`migrated_blocks.tsv`、`migrated_items.tsv`；根描述符。
- `mods/flora`（4 文件）：`flowers.tsv`、`migrated_blocks.tsv`、`migrated_items.tsv`；根描述符。
- `mods/workstations`（6 文件）：`block_entities.tsv`、`blocks.tsv`、`menus.tsv`、`migrated_blocks.tsv`、`migrated_items.tsv`；根描述符。
- `mods/biomes`（2 文件）：`biomes.tsv`；根描述符。
- `mods/deepfreeze`（10 文件）：`biomes.tsv`、`entities.tsv`、`jukebox_songs.tsv`、`particles.tsv`、`potions.tsv`、`progress.tsv`、`recipes.tsv`、`stonecutting.tsv`、`sulfur_archetypes.tsv`；根描述符。
- `mods/kit`（1 文件，无描述符）：`modvoxel.kit/data/shapes.tsv`（1,725 B，20 个声明式命名形状）。

### 4.4 其他模块、生成资源与测试资源

- `network`：`modules/network/src/main/resources/modvoxel/network/server-defaults.json`。
- `api` 生成资源：`modules/api/build/generated/version-resources/modvoxel/version.properties`（`modvoxel:version.properties`，内容为 `version=0.1.0`）。
- Android 生成资源：`modules/android/build/generated/bundled-mod-assets/modvoxel/bundled-mods.json`（打包为 `assets/modvoxel/bundled-mods.json`，10,672 B，22 个可加载模组）。
- 测试资源：`modules/loader/src/test/resources/modvoxel/test-core.txt`（11 B）；`src/testFixtures/resources` 当前无文件。

## 5. 代码与资源边界

- **资源承载**：数据表与配置（JSON/TSV）、本地化文本、主题/默认值/布局、字体家族、字形命令、图标调色板与 1,035 个颜色字面量、着色器源码与编译后的 SPIR-V、音频路由/材质/原型/配方表、环境与粒子参数、联机默认配置、模组描述符与生成的版本属性由资源文件承载。
- **代码承载**：确定性数学/噪声与随机序列、世界生成阶段、区块网格构建与视锥剔除、物理碰撞与流体模拟、合成匹配、音频 DSP 合成、图标与 UI 绘制、资源加载/缓存/校验算法、TSV/JSON 解析器与业务 schema 校验实现保留在 Java 代码中。
- **协议与标识符**：联机协议标识 `modvoxel:main`、协议版本、帧/包编码、指纹与序列化规则属于代码契约；联机默认值来自 `modvoxel:network/server-defaults.json`。内容注册表键、内容类型、公共 API 标识符（`dev.modvoxel.*`）、模组描述符 schema 与入口类名、`ResourceLocation` 校验规则、资源加载器读取的 JSON 字段名与 TSV 列/表头 schema 均为代码契约。
- **访问边界**：模组内容通过 `ModContext` 的注册表与事件 API 注册；资源文件提供数据，内容注册在模组初始化中完成。模组类加载器加载自身条目与共享 API/引擎/内容工具包；资源管理器提供按来源顺序的统一只读视图。

## 6. 测试与验证命令

```bash
# 完整构建、版本元数据与资源校验
./gradlew clean build verifyVersionMetadata validateResources

# 资源格式与校验器单元测试
./gradlew validateResources
./gradlew -p build-logic :modvoxel-conventions:test

# 版本资源与资源管理器测试
./gradlew :api:test

# 聚焦运行时资源读取测试
./gradlew :client-core:test :desktop:test :network:test :loader:test :android:testDebugUnitTest
```

最终验证结果记录在 [`testing.md`](testing.md)：`./gradlew clean build verifyContentPacks verifyThemeOwnership verifyVersionMetadata --console=plain` 通过，344 个可执行任务（333 executed、11 up-to-date）、459 项测试全部通过、33/33 个模块资源校验通过。关键资源测试覆盖：`ValidateResourcesTaskTest`（5）、`RuntimeVersionTest`（5）、`ClasspathResourceManagerTest`（5）、`ModResourceManagerTest`（2）、`UiJsonTest`（5）、`UiResourceCatalogTest`（10）、`UiGlyphsTest`（4）、`IconPaletteDataTest`（4）、`UiTsvTableTest`（2）、`AudioResourceTest`（5）、`ClientDefaultsTest`（2）、`ServerDefaultsTest`（1）、`ResourceTableTest`（2）、`ResourceTsvTest`（3）、`ShapeTableTest`（2）与 `BundledModsTest`（3）。证据位于 `.work/round4-final/`。
