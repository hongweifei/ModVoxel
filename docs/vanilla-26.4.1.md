# Minecraft Java Edition 26.4.1 原版特性对齐清单

> 目标基准版本：**Java Edition 26.4.1**（2026 年 12 月 17 日发布，代号 Deep Freeze 热修复版本）
>
> 编制与核验日期：2026 年 12 月 19 日
>
> 用途：作为 ModVoxel 原创实现的事实规格、对齐矩阵、规模估算与许可边界说明。本文档只记录事实性标识符、计数、行为规格与官方链接，不包含 Mojang 代码、资源文件或者大段受版权保护的文本。

标记约定：

- **【已核验】**：来自 Mojang 官方版本清单、官方版本 JSON、官方发布说明、官方 jar 内的版本元数据或者官方数据生成器报告。
- **【维基】**：来自 Minecraft Wiki 的公开条目，可信度较高，但是属于社区整理内容。
- **【未验证】**：公开资料无法确认，或者不同来源存在差异，实施前必须进行实测或者进一步查证。
- **【估算】**：工程工作量或者规模估算，不代表承诺。

---

## 1. 目标版本与核验来源

### 1.1 版本标识（已核验）

| 字段 | 数值 | 来源 |
| --- | --- | --- |
| 版本名称 | `26.4.1` | 官方版本清单 |
| 版本类型 | `release` | 官方版本清单 |
| 发布时间（releaseTime） | `2026-12-17T14:36:40+00:00` | 官方版本清单 |
| 服务端构建时间（build_time） | `2026-12-17T14:34:37+00:00` | 服务端 `version.json` |
| 协议版本（protocol_version） | `779` | 服务端 `version.json` |
| 世界数据版本（world_version） | `5141` | 服务端 `version.json` |
| 资源包格式（resource） | `104.0` | 服务端 `version.json` |
| 数据包格式（data） | `129.0` | 服务端 `version.json` |
| Java 要求 | Java SE 25（组件名 `java-runtime-epsilon`） | 官方版本 JSON 与 `version.json` |
| 资源索引（assetIndex） | `36`，对象总数 `5404`，总大小 `485,393,412` 字节 | 官方版本 JSON 与索引 JSON |
| 启动器最低版本 | `21` | 官方版本 JSON |
| 合规等级（complianceLevel） | `1` | 官方版本 JSON |
| 客户端 jar SHA-1 / 大小 | `c51ee711a01fe08367403248f57ab6be85b372ac` / `42,629,497` 字节 | 官方版本 JSON，已核对 |
| 服务端 jar SHA-1 / 大小 | `20079a472e74225dc17f924ae69eb7710b372f58` / `64,187,408` 字节 | 官方版本 JSON，已核对 |
| 主类 | `net.minecraft.client.main.Main`（客户端） | 官方版本 JSON |

官方版本清单当前字段：`latest.release = 26.4.1`，`latest.snapshot = 26.4.1`。

### 1.2 官方来源清单

**官方版本与元数据**

- 版本清单：`https://piston-meta.mojang.com/mc/game/version_manifest_v2.json`
- 26.4.1 版本 JSON：`https://piston-meta.mojang.com/v1/packages/2e78ccd27d8b41f8450ba452a9d47689ee544578/26.4.1.json`
- 26.4.1 服务端 jar：`https://piston-data.mojang.com/v1/objects/20079a472e74225dc17f924ae69eb7710b372f58/server.jar`
- 26.4.1 客户端 jar：`https://piston-data.mojang.com/v1/objects/c51ee711a01fe08367403248f57ab6be85b372ac/client.jar`
- 资源索引 36：`https://piston-meta.mojang.com/v1/packages/0ce67b61b37acccf33b9851b92095c2b8343f9a9/36.json`

**Minecraft.net 官方发布说明**

- 26.4.1：`https://www.minecraft.net/en-us/article/minecraft-java-edition-26-4-1`
- 26.4（Deep Freeze）：`https://www.minecraft.net/en-us/article/minecraft-java-edition-26-4`
- 26.3（Wilderness Bound）：`https://www.minecraft.net/en-us/article/minecraft-java-edition-26-3`
- 26.2（Chaos Cubed）：`https://www.minecraft.net/en-us/article/minecraft-java-edition-26-2`
- 26.1（Tiny Takeover）：`https://www.minecraft.net/en-us/article/minecraft-java-edition-26-1`
- 1.21.11（Mounts of Mayhem）：`https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-11`
- 1.21.10：`https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-10`
- 1.21.9（The Copper Age）：`https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-9`
- 1.21.8：`https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-8`
- 1.21.7：`https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-7`
- 1.21.6（Chase the Skies）：`https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-6`

**Minecraft Wiki 核验页面**

- `https://minecraft.wiki/w/Java_Edition_26.4.1`
- `https://minecraft.wiki/w/Java_Edition_26.4`
- `https://minecraft.wiki/w/Deep_Freeze`
- `https://minecraft.wiki/w/Java_Edition_26.3`
- `https://minecraft.wiki/w/Java_Edition_26.2`
- `https://minecraft.wiki/w/Java_Edition_26.1`
- `https://minecraft.wiki/w/Java_Edition_26.1.1`
- `https://minecraft.wiki/w/Java_Edition_26.1.2`
- `https://minecraft.wiki/w/Java_Edition_1.21.11`
- `https://minecraft.wiki/w/Java_Edition_1.21.10`
- `https://minecraft.wiki/w/Java_Edition_1.21.9`
- `https://minecraft.wiki/w/Java_Edition_1.21.8`
- `https://minecraft.wiki/w/Java_Edition_1.21.7`
- `https://minecraft.wiki/w/Java_Edition_1.21.6`
- `https://minecraft.wiki/w/Freezing`
- `https://minecraft.wiki/w/Frostbite`

### 1.3 数据提取方式与核验结果（已核验）

1. 从官方版本清单取得 26.4.1 的版本 JSON，核对客户端与服务端 jar 的 SHA-1。
2. 从服务端与客户端 jar 中直接读取 `version.json`，确认协议版本、数据版本、资源包格式与数据包格式。
3. 在本地使用 OpenJDK 25 运行时（Azul Zulu 25.0.5.1）执行官方服务端 jar 自带的数据生成器：
   `java -DbundlerMainClass=net.minecraft.data.Main -jar server.jar --reports --output <目录>`。
   数据生成器写出 `1695` 个文件，其中报告目录包含：
   - `registries.json`（97 个注册表）
   - `blocks.json`（1311 个方块，共 37840 个方块状态）
   - `commands.json`（94 个根命令）
   - `packets.json`（按阶段与方向列出包名以及协议 ID）
   - `datapack.json`、`json-rpc-api-schema.json`、`loot_context_requirements.json`
   - `biome_parameters/` 与 `minecraft/components/item/`（1686 个物品默认组件文件）
4. 统计服务端 jar 内置 `data/minecraft/` 数据包文件，以及客户端 jar 与资源索引 36 的客户端资源。
5. 全程未进行反编译，未提取或者提交任何 Mojang 代码与资源文件。下载与提取物仅存放在被忽略目录 `.work/` 中。仓库 `.gitignore` 已包含 `.work/` 条目，本次工作没有修改 `.gitignore`。

---

## 2. 版本编号方案与发布时间线

### 2.1 版本编号方案（已核验）

- 自 2026 年起，Java Edition 采用“年份.掉落序号[.热修复序号]”的版本编号格式，例如 `26.1`、`26.4`、`26.4.1`。
- `26.1` 是第一个使用新年份编号格式的正式版本，也是第一个完全去除混淆的正式版本，并且是第一个要求 Java 25 的版本。
- `1.21.11` 是最后一个使用旧式 `1.x.y` 格式的正式版本，也是最后一个带混淆的版本，并且是最后一个要求 Java 21 的版本。
- 2026 年的四个正式游戏掉落依次为：26.1 Tiny Takeover、26.2 Chaos Cubed、26.3 Wilderness Bound、26.4 Deep Freeze。26.4.1 为 Deep Freeze 的热修复版本。
- 2025 年下半年的三个掉落依次为：1.21.9 The Copper Age、1.21.11 Mounts of Mayhem（1.21.10 为 1.21.9 的热修复）。2025 年中的 1.21.6 为 Chase the Skies。

### 2.2 发布时间线（已核验；数据版本、协议版本与包格式来自官方元数据、服务端 `version.json` 或者维基信息框）

| 版本 | 发布日期（UTC） | 官方名称 | 最低 Java | 协议 | 数据版本 | 资源包 | 数据包 | 性质 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1.21.6 | 2025-06-17 | Chase the Skies | 21 | 771 | 4435 | 63 | 80 | 2025 年中掉落 |
| 1.21.7 | 2025-06-30 | 热修复（含 Lava Chicken 唱片） | 21 | 772 | 4438 | 64 | 81 | 热修复 |
| 1.21.8 | 2025-07-17 | 热修复（图形与稳定性修复） | 21 | 772 | 4440 | 64 | 81 | 热修复 |
| 1.21.9 | 2025-09-30 | The Copper Age | 21 | 773 | 4554 | 69.0 | 88.0 | 2025 年第三季度掉落 |
| 1.21.10 | 2025-10-07 | 热修复 | 21 | 773 | 4556 | 69.0 | 88.0 | 热修复 |
| 1.21.11 | 2025-12-09 | Mounts of Mayhem | 21 | 774 | 4671 | 75.0 | 94.1 | 2025 年末掉落；最后旧格式版本 |
| 26.1 | 2026-03-24 | Tiny Takeover | 25 | 775 | 4786 | 84.0 | 101.1 | 首个新年份格式版本 |
| 26.1.1 | 2026-04-01 | 热修复（聊天举报修复） | 25 | 775 | 4788 | 84.0 | 101.1 | 热修复 |
| 26.1.2 | 2026-04-09 | 热修复（复选框提示与旁观者攻击漏洞） | 25 | 775 | 4790 | 84.0 | 101.1 | 热修复 |
| 26.2 | 2026-06-16 | Chaos Cubed | 25 | 776 | 4903 | 88.0 | 107.1 | 2026 年第二季度掉落 |
| 26.3 | 2026-09-15 | Wilderness Bound | 25 | 777 | 5023 | 97.1 | 121.0 | 2026 年第三季度掉落 |
| 26.4 | 2026-12-08 | Deep Freeze | 25 | 778 | 5136 | 104.0 | 129.0 | 2026 年末掉落 |
| **26.4.1** | **2026-12-17** | **Deep Freeze 热修复** | **25** | **779** | **5141** | **104.0** | **129.0** | **当前目标版本** |

补充说明：

- 26.4 的开发版本包含 10 个快照、3 个预发布版本与 2 个候选版本；26.4.1 的开发版本包含 4 个候选版本（rc-1 至 rc-4，发布于 2026-12-10 至 2026-12-16）【已核验：版本清单】。
- 维基导航栏把 `27.1` 列为下一个 Java Edition 版本，但是截至 2026-12-19 官方版本清单中没有 27.1，具体内容属于未发布信息【未验证】。
- 1.21.11 同时发布过实验性的“未混淆版本”（1.21.11 Unobfuscated）作为去除混淆的准备工作；26.1 起正式版本不再发布混淆变体【维基】。

### 2.3 Java 运行环境与默认 JVM 行为（已核验发布说明，部分为维基补充）

- 26.4.1 要求 Java SE 25，版本 JSON 中 `javaVersion.component = java-runtime-epsilon`、`majorVersion = 25`。官方启动器使用由 Mojang 维护的 `java-runtime-epsilon` 运行时组件；26.1 发布说明指出随游戏分发的 Java 发行版改为 Microsoft Build of OpenJDK 25。
- 26.1 将默认内存分配从 2 GB 提升到 4 GB，并把兼容设备上的垃圾回收器从 G1GC 改为 ZGC。
- 26.4 再次调整默认 JVM 选项：游戏根据系统内存自动设置 Java 堆大小，最多使用系统内存的 25%，上限为 4 GB；用户仍然可以通过启动参数覆盖。26.4 发布说明没有给出其余 JVM 参数的具体列表【未验证：完整默认参数表】。
- 1.21.11 要求 Java 21，1.21.9 要求 Java 21；更早版本不在本文档重点范围内。

---

## 3. 26.4.1 内容规模统计（已核验，来源为 26.4.1 官方 jar 的数据生成器报告与文件清单）

### 3.1 核心注册表计数（`registries.json`，共 97 个注册表）

| 注册表 | 条目数 | 注册表 | 条目数 |
| --- | ---: | --- | ---: |
| `minecraft:block` | 1311 | `minecraft:item` | 1686 |
| `minecraft:entity_type` | 163 | `minecraft:mob_effect` | 41 |
| `minecraft:potion` | 48 | `minecraft:sound_event` | 2049 |
| `minecraft:particle_type` | 128 | `minecraft:attribute` | 40 |
| `minecraft:game_rule` | 59 | `minecraft:command_argument_type` | 63 |
| `minecraft:enchantment_effect_component_type` | 31 | `minecraft:data_component_type` | 123 |
| `minecraft:menu` | 26 | `minecraft:block_entity_type` | 49 |
| `minecraft:memory_module_type` | 115 | `minecraft:environment_attribute` | 52 |
| `minecraft:villager_profession` | 15 | `minecraft:map_decoration_type` | 40 |
| `minecraft:incoming_rpc_methods` | 69 | `minecraft:outgoing_rpc_methods` | 21 |
| `minecraft:creative_mode_tab` | 14 | `minecraft:custom_stat` | 78 |
| `minecraft:trigger_type` | 58 | `minecraft:test_environment_definition_type` | 7 |

其余注册表包括世界生成相关类型（特征类型 59、放置修饰符 18、结构类型 16、结构池元素 5、处理器 11、树干放置器 10、树装饰器 11、密度函数类型 45、材料规则类型 5、噪声设置相关类型等）以及战利品、谓词、配方序列化器、粒子、调试等类型。完整的 97 项清单可由官方 26.4.1 服务端数据生成器复现。

**方块状态总数**：以 `blocks.json` 实测为准，共 **37840** 个方块状态，覆盖 1311 个方块。

### 3.2 数据驱动注册表与数据包文件计数（服务端 jar 内 `data/minecraft/`）

| 类别 | 文件数 | 类别 | 文件数 |
| --- | ---: | --- | ---: |
| 配方（`recipe`，JSON） | 2107 | 进度（`advancement`，JSON） | 1919 |
| 战利品表（`loot_table`，JSON） | 1473 | 结构模板（`structure`，NBT） | 1511 |
| 世界生成文件（`worldgen`，JSON） | 1195 | 标签（`tags`，JSON） | 917 |
| 村民交易定义（`villager_trade`） | 393 | 交易组（`trade_set`） | 68 |
| 方块音效集（`block_sound_set`） | 138 | 发射器行为（`dispense_behavior`） | 27 |
| 硫磺立方体原型（`sulfur_cube_archetype`） | 13 | 伤害类型（`damage_type`） | 51 |
| 画（`painting_variant`） | 51 | 附魔（`enchantment`） | 43 |
| 旗帜图案（`banner_pattern`） | 43 | 试炼刷怪笼配置（`trial_spawner`） | 28 |
| 唱片机曲目（`jukebox_song`） | 23 | 盔甲纹饰图案（`trim_pattern`） | 18 |
| 谓词（`predicate`） | 3 | 独立物品修饰器文件（`item_modifier`） | 0（原版以内联战利品函数为主） |

世界生成文件的构成（共 1195）：

| 类型 | 数量 | 类型 | 数量 |
| --- | ---: | --- | ---: |
| 放置特征（`placed_feature`） | 299 | 配置特征（`feature`） | 261 |
| 模板池（`template_pool`） | 245 | 生物群系（`biome`） | 68 |
| 噪声（`noise`） | 65 | 密度函数（`density_function`） | 55 |
| 结构（`structure`） | 52 | 材料规则（`material_rule`） | 44 |
| 处理器列表（`processor_list`） | 40 | 结构集（`structure_set`） | 21 |
| 超平坦预设（`flat_level_generator_preset`） | 9 | 方块状态提供器（`block_state_provider`） | 8 |
| 材料条件（`material_condition`） | 8 | 噪声设置（`noise_settings`） | 7 |
| 世界预设（`world_preset`） | 7 | 雕刻器（`carver`） | 4 |
| 多噪声生物群系源参数表 | 2 |  |  |

其他数据目录：`dimension_type` 4 个（`overworld`、`overworld_caves`、`the_end`、`the_nether`）；`world_clock` 2 个（`overworld`、`the_end`）；`timeline` 4 个（`day`、`early_game`、`moon`、`villager_schedule`）；`dialog` 3 个（`custom_options`、`quick_actions`、`server_links`）；`dispense_behavior` 27 个文件，对应 24 种行为类型；`block_transformer` 4 个（`axe`、`hoe`、`honeycomb`、`shovel`）；`trim_material` 11 个；`wolf_variant` 9 个；`cat_variant` 11 个；`frog_variant` 3 个。

配方按类型统计（前 15 类）：`crafting_shaped` 848、`stonecutting` 382、`crafting_shapeless` 375、`brewing` 292、`smelting` 73、`crafting_transmute` 33、`blasting` 25、`smithing_trim` 18、`crafting_special_bannerduplicate` 16、`smithing_transform` 12、`campfire_cooking` 9、`smoking` 9、`crafting_dye` 6，其余为特殊配方。与 26.4 冰冻相关的酿造配方文件共有 7 个，已定位在 `data/minecraft/recipe/brewing/`。

### 3.3 客户端资源、命令与协议计数

| 指标 | 数值 | 来源 |
| --- | ---: | --- |
| 方块状态文件（`blockstates`） | 1313 | 客户端 jar |
| 模型文件（`models`，包含方块与物品模型定义） | 4267 | 客户端 jar |
| 纹理文件（`textures`） | 4231 | 客户端 jar |
| 着色器文件（`shaders`） | 93 | 客户端 jar |
| 粒子类型数 | 128 | 注册表报告 |
| `en_us` 语言键数 | 8805 | 客户端 jar `lang/en_us.json` |
| 粒子纹理文件数（`textures/particle`） | 307 | 客户端 jar |
| 声音事件数（注册表） | 2049 | 注册表报告 |
| 资源索引 36 内音频文件数（`minecraft/sounds/` 下 ogg 等对象） | 5231 | 官方资源索引 36 |
| 资源索引 36 对象总数 | 5404 | 官方资源索引 36 |
| 根命令数 | 94 | `commands.json` |
| 游戏规则数（注册表） | 59 | 注册表报告 |
| 协议包总数 | 264 | `packets.json` |
| 其中：登录阶段（客户端→服务端 / 服务端→客户端） | 6 / 7 | `packets.json` |
| 其中：配置阶段（客户端→服务端 / 服务端→客户端） | 10 / 22 | `packets.json` |
| 其中：游戏阶段（客户端→服务端 / 服务端→客户端） | 69 / 145 | `packets.json` |
| 其中：状态查询阶段（双向各 2） | 2 / 2 | `packets.json` |
| 其中：握手阶段（客户端→服务端） | 1 | `packets.json` |

`packets.json` 为每个包给出了命名空间 ID 与协议 ID，例如游戏阶段客户端方向的 `minecraft:add_entity` 对应协议 ID 1。该报告是网络协议对齐的重要事实依据。

### 3.4 Deep Freeze（26.4）相关标识符（已核验）

- **新增方块标识符（共 25 个新方块；`minecraft:calcite` 为既有方块）**：
  `brittle_ice`、`ice_crystal`、`icicle`、`packed_ice_bricks`、`packed_ice_brick_slab`、`packed_ice_brick_stairs`、`packed_ice_brick_wall`、`chiseled_packed_ice`、`snow_bricks`、`snow_brick_slab`、`snow_brick_stairs`、`snow_brick_wall`、`calcite_pillar`、`calcite_slab`、`calcite_stairs`、`calcite_wall`、`polished_calcite`、`polished_calcite_slab`、`polished_calcite_stairs`、`polished_calcite_wall`、`polished_calcite_bricks`、`polished_calcite_brick_slab`、`polished_calcite_brick_stairs`、`polished_calcite_brick_wall`、`chiseled_soulshale`。
- **新增物品标识符（共 28 个新物品）**：以上 25 个新方块的方块物品，以及 `minecraft:frostbite_spawn_egg`、`minecraft:ice_ball`、`minecraft:music_disc_flurry`。
- **新增实体类型**：`minecraft:frostbite`。
- **新增状态效果**：`minecraft:freezing`。
- **新增药水效果条目**：`minecraft:freezing`、`minecraft:long_freezing`（在 48 个药水条目中）。
- **新增粒子类型**：`minecraft:freezing`；移除 `minecraft:item_snowball`。
- **新增唱片机曲目**：`minecraft:flurry`（23 首曲目之一）。
- **新增硫磺立方体原型**：`minecraft:cold`（13 个原型之一：`bouncy`、`cold`、`explosive`、`fast_flat`、`fast_sliding`、`high_resistance`、`hot`、`light`、`regular`、`slow_bouncy`、`slow_flat`、`slow_sliding`、`sticky`）。
- **新增生物群系**：`minecraft:ice_caves`（68 个生物群系之一；26.2 已加入 `minecraft:sulfur_caves`，26.3 已加入 `minecraft:dappled_forest`）。
- **新增伤害类型**：26.4 没有新增伤害类型；`minecraft:freezing` 效果复用既有伤害类型 `minecraft:freeze`。既有伤害类型总数为 51（其中 26.2 新增 `sulfur_cube_hot`，1.21.11 新增 `spear` 等）。

---

## 4. Deep Freeze（26.4）特性实现规格

以下内容根据 26.4 官方发布说明与维基对 26.4 的整理编写，面向实现层面归纳行为；未给出的内部数值（例如硬度、爆炸抗性、具体掉落表权重、方块状态属性名）应当以 26.4.1 官方数据包与实测为最终基准，或者通过独立开发方式设计等价数据表。

### 4.1 世界生成：冰洞（Ice Caves）与冰裂缝（Crevasse）

**冰洞生物群系（`minecraft:ice_caves`）**

- 类型：地下洞穴生物群系，生成于主世界较冷生物群系的下方，生成概率较低【官方发布说明与维基】。
- 组成：以浮冰（Packed Ice）与方解石（Calcite）为主；地面偶尔生成雪片；矿石生成在内嵌于冰洞的石质与深板岩斑块内部；不生成发光地衣（Glow Lichen）。
- 冰锥：天花板悬挂大量冰锥（Icicle）；大型冰锥（由浮冰构成）在地面与天花板生成。
- 冰晶：冰晶（Ice Crystal）偶尔在地面生成。
- 刷怪：除常规洞穴怪物之外，流浪者（Stray）与霜咬（Frostbite）可以生成。
- 冰洞 JSON 中可核验的属性值（26.4.1 数据包）：
  - 温度 `0.0`，降水 `has_precipitation = true`，`downfall = 0.0`；
  - 雾色 `#14559B`，天空色 `#7FA1FF`，水色 `#14559B`，水下雾色 `#14559B`；
  - 怪物生成权重（权重/组大小）：苦力怕 100/4、骷髅 90/4、流浪者 10/4、霜咬 50/4、史莱姆 100/4、蜘蛛 100/4、僵尸 50/4、末影人 10/1–4、女巫 5/1、僵尸村民 5/1；环境生物：蝙蝠 10/8；地下水生生物：发光鱿鱼 10/2–4。
  - 特征列表包含：`amethyst_geode`、`large_icicle`、`monster_room`、`monster_room_deep`、雪层、`ice_crystals`、`icicle_cluster`、`ice_crevasse`、水泉与熔岩泉、地下湖、表层冻结，以及 21 个 `ice_cave_ore_*` 矿石放置特征（覆盖煤、铁、金、红石、钻石、青金石、铜等矿石，以及砂砾、闪长岩、安山岩；具体清单见下节）。
  - 该生物群系 JSON 的背景音乐属性当前指向 `minecraft:music.overworld.sulfur_caves`，是否属于有意配置需要后续核对【未验证：设计意图】。
- 回溯生成：从 Caves and Cliffs 之前版本升级的世界，会在旧区块下方生成硫磺洞穴与冰洞；对应生物群系标签 `#generated_in_below_zero_retrogen` 以及 `#spawns_ice_variants_underground`【26.4 数据包说明】。
- 生物群系标签：新增 `#is_cave` 集合标签、`#generated_in_below_zero_retrogen`、`#spawns_ice_variants_underground`。

**冰裂缝（`minecraft:crevasse`）配置特征**

26.4 新增 `minecraft:crevasse` 特征类型：沿地表雕刻出蜿蜒、逐渐变窄的裂缝，从放置位置向相反方向延伸，要求满足最小连通足迹后才进行雕刻。字段：

| 字段 | 类型与范围 | 说明 |
| --- | --- | --- |
| `max_width` | 整数，2–8 | 最大横截面宽度 |
| `max_length` | 整数，4–16 | 最大端到端长度 |
| `min_footprint` | 整数，1–32 | 雕刻前所需的最小连通水平足迹 |
| `cursor_surface_search_range` | 正整数 | 游标向下搜索下一位置的扫描上限 |
| `column_surface_search_range` | 正整数 | 每列雕刻向下搜索可雕刻表面的上限 |
| `twistiness` | 浮点数，0–16 | 水平弯曲程度 |
| `tapering` | 浮点数，0–1 | 每一步生长的收窄程度 |
| `turn_factor` | 浮点数，0–1 | 每一步生长的旋转强度 |
| `carve_depth` | 整数提供器 | 相对原始地表的雕刻深度 |
| `fill_depth` | 整数提供器 | 相对原始地表的填充深度 |
| `surface_block` | 方块状态提供器 | 覆盖裂缝开口的方块（冰洞中为脆冰） |
| `fill_block` | 方块状态提供器 | 位于填充深度及其以下的方块（冰洞中为水） |
| `carvable_blocks` | 方块谓词 | 允许被移除的方块 |
| `acceptable_barrier` | 方块谓词 | 可接受作为屏障的既有方块 |

**相关世界生成改动（26.4 数据包 122.0–129.0）**

- 新增矿脉放置特征（21 个）：`ice_cave_ore_coal_upper`、`ice_cave_ore_coal_lower`、`ice_cave_ore_copper`、`ice_cave_ore_diamond`、`ice_cave_ore_diamond_medium`、`ice_cave_ore_diamond_large`、`ice_cave_ore_diamond_buried`、`ice_cave_ore_iron_upper`、`ice_cave_ore_iron_middle`、`ice_cave_ore_iron_small`、`ice_cave_ore_gold`、`ice_cave_ore_gold_lower`、`ice_cave_ore_lapis`、`ice_cave_ore_lapis_buried`、`ice_cave_ore_redstone`、`ice_cave_ore_redstone_lower`、`ice_cave_ore_andesite_upper`、`ice_cave_ore_andesite_lower`、`ice_cave_ore_diorite_upper`、`ice_cave_ore_diorite_lower`、`ice_cave_ore_gravel`。对应的配置特征文件共有 16 个（例如 `ice_cave_ore_coal`、`ice_cave_ore_coal_buried`、`ice_cave_ore_iron`、`ice_cave_ore_diamond_small` 等）。这些特征与普通矿脉相同，区别在于放置矿石前先放置一块石头或者深板岩（取决于 Y 层），并且可以替换冰与方解石；方块标签新增 `#ice_cave_ore_replaceables`。
- `minecraft:speleothem_cluster` 增加 `placement_options`：`placement_mode` 可取 `floor_and_ceiling`、`floor_only`、`ceiling_only`；`base_block_transformer` 可取 `none`、`set_attached`、`allow_water_placement`。
- `minecraft:large_dripstone` 重命名为 `minecraft:large_speleothem`，增加 `base_block` 字段。
- 新增噪声 `ice_cave_gradient`；`noise_settings.default_block` 字段移除（现在始终为空气）。
- 密度函数 `interpolated` 重命名为 `upscale`，支持 `nearest_neighbor`、`interpolate_linear`、`interpolate_cosine`、`interpolate_cubic`、`b_spline_cubic` 五种各轴模式；新增 `domain_warp`；`gradient` 在 Y 轴时支持垂直锚点。
- 结构池元素新增 `corner_constraint`；`cuboid` 的 `xz_size` 与 `y_size` 语义修正为实际尺寸；`fixed_placement.positions` 要求至少一个元素；放置特征纳入生物群系时校验 XZ 定义域只能落在 3×3 区块范围内；矿石与散矿特征因空气暴露被丢弃的方块不再进入下一条替换规则。

### 4.2 新增方块

#### 4.2.1 冰晶（`minecraft:ice_crystal`）

- 类似紫水晶簇的晶体方块；可以朝向任意方向放置，必须依附于完整面；支撑方块被移除时破坏。
- 发出光照等级 4 的光。
- 下方为浮冰时，有概率播放环境音（对应方块标签 `#triggers_ambient_ice_crystal_sounds`）。
- 自然生成于冰洞地面。

#### 4.2.2 冰锥（`minecraft:icicle`）

- 类似滴水石与硫磺尖刺的洞穴沉积物（speleothem）方块；具有底部（base）、中部（middle）、尖端（tip）变体，并可以任意方向放置，从而形成钟乳石与石笋形态。
- 向下悬挂时自然生长最长 5 个方块；仅在附近没有光源且不在下界时生长；通常由浮冰下方生成（大冰锥由浮冰构成）。
- 当悬挂冰锥除基部以外的任何部分暴露在等级 5 或更高的光照下，或者位于下界时，会融化或者脱落并坠落，对下方实体造成伤害；相关方块标签 `#melts_icicle_above`。
- 坠落的冰锥击中实体造成伤害，伤害随坠落距离增加；实体坠落到石笋形态的冰锥上时受到额外伤害；投掷的三叉戟可以破坏冰锥。
- 冰面相邻面剔除：冰、霜冰与脆冰彼此相邻时不再渲染内部面（标签 `#face_occluding_ice_blocks`）。
- 大型冰锥的替换方块标签：`#large_icicle_replaceable`。

#### 4.2.3 脆冰（`minecraft:brittle_ice`）

- 生成于冰洞的冰裂缝特征中，外观为脆弱的冰；不会像普通冰与霜冰那样融化。
- 玩家或者生物踩上后开始开裂（有多个开裂阶段纹理，`brittle_ice_0` 至 `brittle_ice_3`），最终破碎。
- 霜咬与流浪者可以在其上行走而不使其开裂（实体类型标签 `#does_not_break_brittle_ice`）；官方发布说明只明确提到霜咬，维基补充流浪者，实施时以标签为准。
- 仅可以使用精准采集（Silk Touch）获得；自然生成仅出现在冰洞的冰裂缝中。
- 获取方式：流动的水与蓝冰水平接触时，与该蓝冰水平相邻的任何水方块会转变为脆冰。
- 与其他冰类方块相邻时启用面剔除。

#### 4.2.4 浮冰砖集合（Packed Ice Bricks）

- 方块：`packed_ice_bricks`、`packed_ice_brick_slab`、`packed_ice_brick_stairs`、`packed_ice_brick_wall`、`chiseled_packed_ice`。
- 合成：2×2 浮冰合成浮冰砖；浮冰砖台阶、楼梯、墙以及錾制浮冰可以使用切石机加工；錾制浮冰也可由两个浮冰砖台阶合成（维基补充）。
- 与普通浮冰不同，浮冰砖不滑；方块属于“快速滑动”（Fast Sliding）硫磺立方体原型。
- 正确工具为镐，并且不像其他冰方块那样需要精准采集即可掉落自身。

#### 4.2.5 雪砖集合（Snow Bricks）

- 方块：`snow_bricks`、`snow_brick_slab`、`snow_brick_stairs`、`snow_brick_wall`。
- 合成：2×2 雪块合成雪砖；雪砖台阶、楼梯、墙不能使用切石机加工。
- 方块属于“快速滑动”（Fast Sliding）硫磺立方体原型。
- 正确工具为锹；只有使用锹挖掘才会掉落自身，使用其他工具或者徒手挖掘不会掉落。
- 26.4 允许雪放置在浮冰上（全局方块放置调整）。

#### 4.2.6 方解石集合（Calcite、Polished Calcite、Polished Calcite Bricks）

- 方解石（`minecraft:calcite`，既有方块）新增：`calcite_pillar`、`calcite_slab`、`calcite_stairs`、`calcite_wall`，均可使用切石机加工。
- 新增 `polished_calcite`，由 2×2 方解石合成；其台阶、楼梯、墙（`polished_calcite_slab`、`polished_calcite_stairs`、`polished_calcite_wall`）可使用切石机加工。
- 新增 `polished_calcite_bricks`，由 2×2 抛光方解石合成；其台阶、楼梯、墙（`polished_calcite_brick_slab`、`polished_calcite_brick_stairs`、`polished_calcite_brick_wall`）可使用切石机加工。
- 方解石、抛光方解石、抛光方解石砖均属于“缓慢弹跳”（Slow Bouncy）硫磺立方体原型。

#### 4.2.7 錾制灵魂页岩（`minecraft:chiseled_soulshale`）

- 26.4 新增装饰方块，仅在远古城市（Ancient City）的箱子中作为战利品出现。
- 徒手或者不使用工具即可获取；创造模式物品栏不显示，但可以通过命令获得。
- 维基记载其图案为“歌手（Singer）”的面部，是第一个“The Sift”主题方块，暗示后续内容；该后续内容截至目标版本尚未发布【未验证：The Sift 具体信息】。

#### 4.2.8 26.4 新增方块标签与音效集

- 方块标签：`#ice_cave_ore_replaceables`、`#melts_icicle_above`、`#jukebox_containers`、`#face_occluding_ice_blocks`、`#large_icicle_replaceable`、`#triggers_ambient_ice_block_sounds`、`#triggers_ambient_ice_crystal_sounds`、`#wall_side_shape_override`。
- 寻路方块标签（全部新增）：`#pathfinding/avoid_in_air`、`#pathfinding/damage_cautious`、`#pathfinding/damaging`、`#pathfinding/drop_down`、`#pathfinding/leaves`、`#pathfinding/open`、`#pathfinding/powder_snow`、`#pathfinding/rails`、`#pathfinding/sticky`。
- 流体质标签：`#swimmable`。
- 物品标签：`#frostbite_preferred_weapons`、`#knocks_back_players_even_with_zero_damage`、`#sheep_wool_dyes`、`#sulfur_cube_archetype/cold`。
- 实体类型标签：`#does_not_break_brittle_ice`、`#immune_to_wither`、`#immune_to_weakness`；`#freeze_immune_entity_types` 重命名为 `#immune_to_freezing`；原 `#ignores_poison_and_regen` 拆分为 `#immune_to_poison` 与 `#immune_to_regeneration`。
- 伤害类型标签：`#cannot_hurt_perching_ender_dragon`。
- 方块音效集标签：`#sounds_wooden`（马在踩踏时产生疾驰音效）。
- 新增数据驱动的 `block_sound_set` 注册表（138 个默认条目），字段：`volume`、`pitch`、`break_sound`、`step_sound`、`place_sound`、`hit_sound`、`fall_sound`，所有声音字段均可选。26.4.1 中已存在 `blue_ice`、`brittle_ice`、`calcite`、`frosted_ice` 等音效集文件。

### 4.3 物品、合成与方块交互变更

- **冰球（`minecraft:ice_ball`）**：详见 4.6 节；可作为酿造材料。
- **霜咬刷怪蛋（`minecraft:frostbite_spawn_egg`）**。
- **音乐唱片 Flurry（`minecraft:music_disc_flurry`）**：详见 4.8 节。
- **冰冻药水与冰冻之箭**：效果条目为 `minecraft:freezing` 与 `minecraft:long_freezing`；酿造配方 7 个文件（详见 4.5 节）。
- 配方与工具规则：见 4.2 节各集合；新增方块与物品对应的具体合成配方数量需要由实现方按照等价配方重新定义，26.4.1 数据包中已核验存在 7 个冰冻相关酿造配方。
- 其他 26.4 物品与方块调整：
  - 红蘑菇与棕蘑菇现在可以放置在任意顶部为实心面的方块上，不受光照条件限制；仍然只有在亮度低于 13 或者支持方块覆盖光照要求时才会扩散。
  - 雪可以放置在浮冰上。
  - 雪球现在可以对玩家施加击退（配合物品标签 `#knocks_back_players_even_with_zero_damage`）。
  - 霜冰状态改变时发出振动事件（可用于幽匿感测体）。
  - 冰、霜冰与脆冰相邻时不显示内部面。
  - 僵尸、溺尸与尸壳免疫冰冻，不会受到冰冻效果伤害。
  - 穿戴任意皮革护甲可以阻止僵尸与骷髅转化为霜咬或者流浪者。
  - 流浪者新增生成生物群系：深海冻洋、冻洋、冰封山峰、冻河、尖峭山峰、积雪山坡（除原本的冰洞与寒冷生物群系以外）。
  - 骑乘猪或者炽足兽时使用胡萝卜钓竿或者诡异菌钓竿的随机加速时间调整为 7–35 秒。

### 4.4 生物：霜咬（`minecraft:frostbite`）

**基础属性**（维基信息框与官方发布说明）：

| 属性 | 数值 |
| --- | --- |
| 生命值 | 24（12 颗心）；队长变体 48–120（维基） |
| 护甲值 | 2 |
| 移动速度 | 0.21（幼年 0.315） |
| 碰撞箱（成年） | 宽 0.6 × 高 1.95 格 |
| 碰撞箱（幼年） | 宽 0.49 × 高 0.98 格 |
| 类别 | 亡灵、怪物、敌对 |
| 经验值 | 成年 5，幼年 12（被玩家或者驯服狼击杀时） |
| 行为 | 近战与远程混合；受击/燃烧/日光等行为与僵尸一致 |

**生成与转化**

- 自然生成：寒冷生物群系的夜间/雷暴地表，以及冰洞的光照等级 0 处。维基给出的生成权重（Java Edition）：
  - 冰洞：权重 50/520（约 9.62%），组大小 4；
  - 冰刺之地：权重 25/540（约 4.63%），组大小 4；
  - 冰封山峰：25/635；冻河：25/636；深海冻洋与冻洋：各 25/640；积雪平原：10/530；尖峭山峰与积雪山坡：各 10/620；组大小均为 4。
- 转化：
  - 僵尸或者尸壳在细雪中停留足够时间后转化为霜咬（维基：22 秒）；转化时保留装备的工具与护甲；不能转化如果穿戴任意皮革护甲。
  - 霜咬在水下停留足够时间后转化为僵尸（维基：30 秒）。
  - 幼年霜咬占自然生成霜咬的 5%，拥有更快的移动速度与更小的碰撞箱，永久保持幼年，不能使用金蒲公英；幼年霜咬可以成为鸡骑士（维基：无鸡环境下每只幼年 4.75% 概率生成鸡骑士，每只成年/幼年霜咬总体约 0.2375%；环境中存在鸡时约 0.4875%）。

**战斗行为**

- 25% 的霜咬生成时手持冰球，可以执行远程攻击（维基）。
- 目标距离在 16 格以内并且拥有冰球时进行远程投掷并继续接近；距离缩短到 2 格以内或者在冰球耗尽/没有冰球时切换为近战。霜咬也可以捡起地面上的冰球物品并用于投掷。
- 近战攻击：简单 2.5、普通 3、困难 4.5（维基按生命值列示）；命中时施加 3 秒 Freezing；持武器时同样可以施加。
- 投掷冰球攻击：简单 2–2.5、普通 2–3、困难 3–4.5（受速度影响）；投掷间隔：简单 3.5 秒、普通 1.5 秒、困难 1.0 秒。
- 攻击对象：玩家、村民、流浪商人、铁傀儡、雪傀儡（仅基岩版）、幼年海龟。
- 免疫：霜咬免疫冰冻效果，不受细雪减速影响，可以在细雪顶部站立；不会使脆冰开裂；在阳光下燃烧（属于亡灵生物）；在水下转化为僵尸。
- 掉落（Java Edition）：腐肉 0–2（每级抢夺上限加 0–1）；冰球 0–3（每级抢夺上限加 0–1）；无论是否手持冰球都会掉落冰球（维基）。
- 音效：`entity.frostbite.ambient`、`entity.frostbite.death`、`entity.frostbite.hurt`、`entity.frostbite.step`、`entity.frostbite.throw`；鹦鹉模仿音效 `entity.parrot.imitate.frostbite`。

### 4.5 状态效果：冰冻（`minecraft:freezing`）

**效果机制**（维基 Freezing 页面；官方发布说明确认基本行为）：

- 受影响实体“逐渐冻结”，行为等同于处于细雪中：移动速度在 140 游戏刻（7 秒）内逐渐下降到正常速度的 50%，跳跃高度降低。
- 140 游戏刻之后，每 40 游戏刻（2 秒）造成一次冰冻伤害，直到效果结束。维基数值为 1.5 点生命值（标注 ×0.75），对冰冻易伤生物为 7.5 点生命值（标注 ×3.75）；具体生命值单位换算与伤害类型为 `minecraft:freeze`【已核验伤害类型存在；具体数值以实测为准，标记为待校准】。
- 易伤生物（受到 5 倍伤害）：烈焰人、岩浆怪、炽足兽。
- 抵消而不移除效果：穿戴任意皮革护甲（包括皮革马铠）；处于火焰或者熔岩中，或者正在燃烧。
- 完全免疫：所有亡灵生物（包括僵尸、溺尸、尸壳、霜咬等）、雪傀儡、北极熊、末影龙（官方发布说明与维基；26.4 快照后期把全部亡灵加入免疫列表）。
- 死亡消息：`<玩家> froze to death`（维基）。
- 相关进度：“A Furious Cocktail”与“How Did We Get Here?”现在要求同时拥有 Freezing 效果（维基；26.4 快照 6 修改）。

**来源与持续时间**（维基）：

| 来源 | 效果等级 | 持续时间 |
| --- | --- | --- |
| 冰冻药水（Potion of Freezing） | I | 0:45 |
| 延长版冰冻药水 | I | 1:30 |
| 喷溅型冰冻药水 | I | 0:45 |
| 延长版喷溅型冰冻药水 | I | 1:30 |
| 滞留型冰冻药水 | I | 0:11 |
| 延长版滞留型冰冻药水 | I | 0:22 |
| 冰冻之箭 | I | 0:05 |
| 延长版冰冻之箭 | I | 0:11 |
| 霜咬近战攻击 | I | 0:03 |

**酿造与合成**

- 冰冻药水：粗制的药水（Awkward Potion）+ 冰球。
- 延长版：加入红石；喷溅型：加入火药；滞留型：加入龙息。
- 冰冻之箭：以滞留型冰冻药水为中心，周围放置 8 支箭合成（官方发布说明）。
- 酿造配方文件已核验为 7 个，位于 `data/minecraft/recipe/brewing/`。

### 4.6 投射物：冰球（`minecraft:ice_ball`）

- 被霜咬投掷的远程投射物，也可以作为物品被投掷（行为类似雪球）；维基记载玩家投掷没有使用冷却，可以连续投掷。
- 命中实体造成 2 点基础伤害，并随速度增加；造成击退。
- 命中方块或者实体后破碎，产生粒子效果与破碎音效（`entity.ice_ball.break`、`entity.ice_ball.throw`）。
- 参与发射器默认投射物行为（`minecraft:default_projectile` 行为覆盖箭、鸡蛋、雪球与冰球）。
- 物品标签 `#knocks_back_players_even_with_zero_damage` 使其在伤害为 0 时仍然对玩家施加击退。
- 移除旧粒子 `minecraft:item_snowball`；雪球玩家击退为 26.4 全局调整。

### 4.7 寒冷硫磺立方体原型（`minecraft:cold` Sulfur Cube Archetype）

- 属于“特殊原型”类别，数据文件位于 `data/minecraft/sulfur_cube_archetype/cold.json`。
- 基础物理属性与“快速滑动”（Fast Sliding）原型相同。
- 特殊行为：移动时将其下方的水替换为圆盘状霜冰（Frosted Ice），效果类似冰霜行者附魔：
  - 要求水方块上方为空气方块，才允许放置霜冰；
  - 仅当硫磺立方体开始移动时位于地面，才会放置霜冰。
- 触发条件：硫磺立方体吸收蓝冰方块（通过物品标签 `#sulfur_cube_archetype/cold` 指定）。
- 26.4 对硫磺立方体原型的通用扩展：新增可选字段 `location_based_effects`（条目格式与基于位置的附魔效果相同，等级类数值始终按等级 1 求值）；`sound_settings` 中的 `hit_sound` 与 `push_sound` 字段变为可选。

### 4.8 唱片机播放列表（Jukebox Playlists）与音乐

**播放列表行为**（官方发布说明）：

- 在唱片机正上方放置单个箱子、陷阱箱或者任意铜箱子变体（标签 `#jukebox_containers`），即可把箱子中的音乐唱片作为播放列表。
- 唱片按照箱子槽位顺序播放，跳过空槽位与非音乐唱片物品，播放完毕后循环回到开头。
- 当前唱片播放结束后，唱片机会将其与箱子中的下一张唱片交换。
- 如果箱子中没有任何音乐唱片，则唱片机中的唱片重复播放。
- 玩家手动弹出当前唱片会跳到下一张可用唱片。
- 比较器输出：Flurry 唱片在唱片机中播放时输出 7；既有“Bounce”唱片输出 8（26.2 加入）。

**新音乐与音效**

- 新增唱片 Flurry（艺术家 Hyper Potions）：有概率在雪屋地下室箱子中发现（维基：30% 概率）；对应 `jukebox_song` 条目 `minecraft:flurry`。
- 新增冰、浮冰、蓝冰与霜冰方块的专用音效：
  - `block.ice.break`、`block.ice.fall`、`block.ice.hit`、`block.ice.place`、`block.ice.step`、`block.ice.ambient`；
  - `block.packed_ice.break`、`block.packed_ice.fall`、`block.packed_ice.hit`、`block.packed_ice.place`、`block.packed_ice.step`；
  - `block.blue_ice.break`、`block.blue_ice.fall`、`block.blue_ice.hit`、`block.blue_ice.place`、`block.blue_ice.step`；
  - `block.frosted_ice.break`、`block.frosted_ice.fall`、`block.frosted_ice.hit`、`block.frosted_ice.place`、`block.frosted_ice.step`；
  - `block.brittle_ice.break`、`block.brittle_ice.fall`、`block.brittle_ice.hit`、`block.brittle_ice.place`、`block.brittle_ice.step`、`block.brittle_ice.crack`；
  - `block.icicle.break`、`block.icicle.fall`、`block.icicle.hit`、`block.icicle.place`、`block.icicle.step`、`block.icicle.land`；
  - `block.ice_crystal.break`、`block.ice_crystal.fall`、`block.ice_crystal.hit`、`block.ice_crystal.place`、`block.ice_crystal.step`、`block.ice_crystal.ambient`；
  - `block.calcite.break`、`block.calcite.fall`、`block.calcite.hit`、`block.calcite.place`、`block.calcite.step`；
  - `entity.frostbite.ambient`、`entity.frostbite.death`、`entity.frostbite.hurt`、`entity.frostbite.step`、`entity.frostbite.throw`；
  - `entity.ice_ball.break`、`entity.ice_ball.throw`；
  - `entity.drowned.converted_to_zombie`、`entity.parrot.imitate.frostbite`；
  - 26.4 同时新增 `block.chiseled_soulshale.*` 音效集（位于方块音效集/资源包变化范围内）。
- 冰的环境音触发规则：当一个冰方块在东、西、南、北四个水平方向至少被 8 个冰方块包围，上方为 1 个空气方块且下方为 1 个水方块时，有概率发出环境音；受 `#triggers_ambient_ice_block_sounds` 标签控制。
- 冰晶的环境音触发规则：冰晶下方为浮冰时有概率播放环境音；受 `#triggers_ambient_ice_crystal_sounds` 标签控制。
- 新增粒子类型 `minecraft:freezing`（由受 Freezing 影响的实体发出）。粒子 `minecraft:current_down` 增加 `radius` 字段；`minecraft:bubble_column_up` 增加可选 `pop_chance`（0.0–1.0）。移除 `minecraft:item_snowball`。
- 移除声音事件 `minecraft:intentionally_empty`。
- 新增语言支持：爪哇语（Javanese）与查瓦卡诺语（Chavacano，Zamboanga 变体）。

### 4.9 进度

- 新增冒险进度 **What Goes Around Comes Around**：使用冰球击杀一只霜咬（接收击杀归因于冰球的霜咬击杀）。
- “A Furious Cocktail”与“How Did We Get Here?”的所需效果列表加入 Freezing【维基补充】。
- 26.4.1 中总进度文件数为 1919（含上述新增进度）。

### 4.10 辅助功能与界面（26.4 变更）

**玩法界面键盘导航与旁白（26.4 新增）**

- 合成台等玩法界面支持键盘导航与旁白播报：
  - `Tab` 在槽位组之间移动，方向键在组内槽位之间移动。
  - 切石机配方、织布机图案、附魔台选项、村民与流浪商人交易均作为一个组进行导航。
  - 槽位交互：`Enter`/`Space` 等效于鼠标左键；按住 `Control` 时按 `Enter`/`Space` 等效于右键；按住 `Shift` 时等效于 Shift 点击；双击 `Enter`/`Space` 收集匹配物品，等效于双击；按住 `Enter`/`Space` 并使用方向键移动，等效于按住左键拖动分发物品堆；快捷栏按键与“丢弃所选物品”按键作用于当前聚焦槽位。
  - 配方书支持键盘操作：`Tab` 在标签按钮、搜索框、筛选按钮、配方与翻页按钮之间移动；`Enter`/`Space` 将配方放入合成格，按住 `Shift` 尽可能多地放置；`Control + Enter` 打开备选配方弹窗，方向键移动，`Escape` 或 `Tab` 关闭。
  - 重复上一次选择的配方/交易的按键从 `Space`/`Enter` 改为新的“Repeat Recipe/Trade”按键（默认 `R`），按住 `Shift` 仍然尽可能多地放置；该按键也用于重复村民与流浪商人的上一次交易。
  - 创造模式物品栏支持键盘操作。
- 旁白：槽位播报内容包含内容物、物品提示以及特殊槽位名称（例如盔甲、燃料、药水槽位）；槽位位置按“9 个中的第 3 个”或者行列形式播报；切石机配方与织布机图案按行列播报，交易与附魔台选项按列表位置播报；聚焦组时旁白提示可用的方向键；配方书与创造模式物品栏同样支持旁白与位置播报。

**其他界面变更（26.4）**

- 主菜单背景全景图更新。
- 社交互动界面被新的“Other Players”界面取代；“Social Interactions”按键绑定重命名为“Other Players”；暂停菜单图标按钮顺序与主菜单保持一致。
- 点击朋友列表中的玩家图标可以打开“Player Options”界面；Player Options 汇总好友请求、接受/拒绝、屏蔽、举报等单人社交操作。
- 朋友列表重新设计：新图标、搜索、排序（在线优先、字母顺序）、改进请求与状态更新速度、“Remove Friend”移入 Player Options。
- 举报草稿界面重新设计；如果草稿可以稍后继续则退出世界时不提示丢弃（聊天举报除外）；主菜单退出游戏时如果存在无法保留的未发送草稿会给出警告。
- 物品提示支持自动换行以限制尺寸，正确识别 `\n`；物品可以通过新的 `tooltip_display` 组件的 `split_lines` 字段关闭自动换行（默认 `true`）。
- 调试界面（F3）重新设计：新增 `chunk_section_status` 调试项、拆分 `chunk_load_status`、`lightmap_texture` 可配置并归入 Light 组，可与 FPS/网络图表同时显示。
- 列表条目悬停时显示灰色轮廓；使用键盘导航时隐藏鼠标指针，移动鼠标后重新显示；使用 `Tab` 聚焦编辑框时直接可编辑，使用方向键聚焦时只高亮不可编辑，按 `Enter`/`Space` 进入编辑。
- 配方书按钮增加提示，配方书标签页显示分类提示，悬停或者聚焦时高亮配方。
- 当 Xbox 设置启用“仅好友聊天”时，打开聊天会显示提示。

### 4.11 图形、渲染与视频设置（26.4 变更）

- **Vulkan 成为默认图形后端**：Vulkan 后端不再要求动态渲染或者推送描述符扩展；当设备不支持 Vulkan 1.2 时回退到 OpenGL。
- **“Graphics API”设置调整**：“Prefer Vulkan”不再标记为实验性；“Default”行为等同于“Prefer Vulkan”；启动崩溃时游戏不再自动更改该设置。
- **“Improved Fog”（改进雾）视频设置（新增，默认开启）**：
  - 将天空背景融合到地形渲染距离雾中，使天空与地形的边界不明显。
  - 与“Improved Transparency”同时开启时，天空与云都融合到地形雾中；仅开启 Improved Fog 时只融合天空，不融合云。
  - 在“Fast”画质预设下禁用，在“Fancy”与“Fabulous”预设下启用；性能影响较小，但是低端硬件可能察觉。
  - 相关着色器：新增 `sky_occluder.vsh` 与 `sky_occluder.fsh`；`blit_clouds.fsh` 支持 OIT；`terrain.fsh` 适配该设置。
- **“Prefer DXGI Present”视频设置（新增，仅 Windows，实验性，默认关闭）**：
  - 尝试使用 DirectX 呈现游戏；仅部分硬件支持。
  - 启用后可能改善输入法（IME）支持、可变刷新率（VRR）支持以及全屏模式下更快的 Alt+Tab 切换。
- **天空遮挡**：
  - 新增环境属性 `minecraft:visual/has_sky_occluder`（布尔值；主世界默认 `true`，下界与末地默认 `false`；不插值），决定是否启用天空遮挡体，以雾色和柔和遮挡边界遮挡某个角度以内的天空盒。
  - 主世界天空盒下半部分现在遮挡太阳、月亮与星星等天体。
- **地形渲染管线变更**：
  - 地形顶点数据改为在 `terrain.vsh` 中通过纹理缓冲（texel buffer）获取，不再使用传统顶点缓冲；区块网格的地形顶点数据打包格式发生变化。
  - OIT（顺序无关透明）算法由小波算法改为基于深度分箱的累积算法，使用子通道（subpasses），减少浮点精度问题并略微提升平均性能；相关着色器与宏定义重命名与调整。
  - 船的水面遮罩改为渲染到独立纹理并在开启或者关闭 OIT 时都在地形渲染中采样。
  - `screenquad.vsh` 重命名为 `screentriangle.vsh`；移除 `core/blit_depth.fsh`。
- **主菜单**：背景全景图更新。

### 4.12 其他玩法变更（26.4）

- 末影龙战斗修复：解决导致末影龙不能正常移动的问题。
- 生物在冒险模式世界中可以用投射物破坏装饰陶罐、紫颂花与洞穴沉积物方块，除非 `mob_griefing` 游戏规则为 `false`；相应附魔效果（例如 `frost_walker`）在生物穿着时同样受 `mob_griefing` 约束。
- 生物穿过熔岩时在某些情况下受到的摔落伤害略微降低。
- 调试世界：
  - 可以像普通世界一样放置与破坏方块以及执行命令；方块不再自动更新。
  - 必须创建新的调试世界才能看到新方块。
  - 包含每种实体类型各一个；可以幼年的类型会在成年版本上方放置幼年版本。
  - 加载时处于刻冻结状态；难度为“普通”。
  - 以下游戏规则设为 `false`：`advance_time`、`advance_weather`、`spawn_wandering_traders`、`tnt_explodes`。
- 26.4.1 将“应用效果后最大 FOV”限制为 135。

### 4.13 网络协议与服务端属性（26.4 变更）

- 协议版本从 778 提升到 779；26.4.1 没有公开新的协议包变更说明，沿用 26.4 的协议。
- 服务端在数据包导致错误时更一致地断开客户端连接。
- 实体位置同步包包含完整精度的头部旋转。
- **登录协议修改**：
  - 加密与压缩必须由服务端通过发送携带连接选项的数据包显式应用。
  - 客户端必须通过匹配的数据包进行确认；确认之后所有发送与接收的数据包使用新设置。
  - 可携带选项的数据包：`minecraft:login_finished`（客户端方向）与 `minecraft:login_acknowledged`（服务端方向）；`minecraft:apply_options`（客户端方向）与 `minecraft:options_applied`（服务端方向）。
  - 加密密钥建立流程发生变化。
- **新增 `minecraft:mod_list` 自定义负载数据包**：用于向服务端告知客户端模组信息以便调试；原版客户端在配置阶段开始时发送空包；第三方模组平台负责填充。
- **`minecraft:intention` 数据包修改**：
  - 主机字段可以携带查询参数，格式类似 URI 查询字符串：`域名?key=value&key2`；空值可以省略等号；键与值按标准 URI 规则进行百分号编码；以下划线开头的键保留给原版使用。
  - 服务器列表中的服务器地址可以包含属性；`<id>@<host>` 解析为 `<host>?_id=<id>`。
  - 使用 SRV DNS 记录时，主机字段同时包含原始域名与解析域名；解析域名作为主域名，原始域名作为 `_o` 属性；示例：`<重定向域名>?_o=<原始域名>:<原始端口>`，端口字段为解析端口。
  - 字段大小扩展到 1024 字符；由于 `intention` 未加密，不得在属性中放入安全敏感信息。
- **`minecraft:transfer` 数据包修改**：新增字符串到字符串的属性映射 `properties`，传输到目标服务器时附加到 `intention` 的主机字段。
- **专用服务器属性新增**：
  - `allowed-connection-ids`：逗号分隔的 ID 列表；非空时匹配 `intention` 中的 `_id` 属性，未匹配则拒绝连接（同时作用于状态查询与登录）。
  - `status-contact-details`：非空时在 `minecraft:status_response` 的 JSON 负载 `contact` 字段中发送。
  - `enable-legacy-status`：是否启用 1.7 之前的旧版状态与延迟协议处理，默认 `true`；`enable-status` 仍然需要开启。
  - `key-rotation-period-seconds`：服务器密钥重建的最小间隔秒数；为 0 时每次连接使用临时密钥；默认 60。

### 4.14 数据包 129.0 与资源包 104.0 技术变更摘要（26.4）

**数据包 122.0–129.0（26.4 发布说明汇总）**

- 多噪声生物群系源中不同生物群系的条目不能再在所有噪声参数上以相同偏移完全重叠。
- 发射器行为数据化：新增 `dispense_behavior` 目录，每个文件是行为列表；新增大量行为类型（`brush_armadillo`、`charge_respawn_anchor`、`convert_to_mud`、`drop_item`、`empty_bucket`、`equip`、`equip_chest`、`equip_sulfur_cube`、`fill_bottle`、`fill_bucket`、`grow_plant`、`ignite`、`insert_into_container`、`place_armor_stand`、`place_block`、`place_boat`、`place_minecart`、`shear`、`shoot_projectile`、`spawn_golem_from_carved_pumpkin`、`spawn_mob`、`spawn_tnt`、`transform_block`、`spawn_wither_from_wither_skeleton_skull` 等）；新增 `minecraft:dispense_behavior` 物品组件。
- 校验规则调整：多数注册表元素的校验问题不再阻止加载，但是递归引用与缺失上下文值属于错误；新增报告 `loot_context_requirements.json`；命令上下文拆分为 `minecraft:command_predicate` 与 `minecraft:command_modifier`。
- 命令改动：
  - `fillbiome` 以方块精度填充生物群系；
  - 浮点类型到整数类型的 NBT 转换始终向负无穷取整到最近合法值；
  - `effect` 命令接受状态效果标签；
  - 时间参数超过 `2147483647` 刻时报错；
  - 命令报告格式变更：参数信息位于 `argument` 字段，新增建议信息；
  - 新增 `pattern` 命令参数类型，用于正则表达式匹配，便于服务端模组与插件命令；
  - 二维坐标命令支持局部坐标（`^left ^forwards`），适用于 `forceload` 区块坐标、`spreadplayers` 中心、`worldborder center`。
- 环境属性新增 `minecraft:visual/has_sky_occluder`。
- 移除声音事件 `minecraft:intentionally_empty`。
- 流体状态：移除 `flowing_water` 与 `flowing_lava` 流体类型；流体类型属性为 `level`（1–8）与 `source`（布尔值）。
- 谓词：新增 `below_heightmap`；`matching_fluids` 新增 `state` 属性匹配。
- 附魔：`explode` 效果的小粒子、大粒子与声音字段变为可选；`frost_walker` 在 `mob_griefing` 为 `false` 时不再改变生物装备所踩方块。
- 世界生成（详见 4.1 节）：新增 `crevasse`、`ice_cave_gradient`、`domain_warp`、`ice_cave_ore_*`、`corner_constraint` 等；`large_dripstone` 重命名为 `large_speleothem`；`speleothem_cluster` 增加 `placement_options`；`trunk_width` 等。
- 物品组件：`consumable.sound` 默认 `minecraft:entity.generic.eat`；`equippable.equip_sound` 默认 `minecraft:item.armor.equip_generic`，`shearing_sound` 默认 `minecraft:item.shears.snip`；船与矿车物品默认拥有 `entity_data` 组件；`tooltip_display` 新增 `split_lines`。
- 玩家界面/对话框：如果用户在对话框输入框中输入类似电子邮件地址的文本，游戏显示红色文字与警告提示。

**资源包 98.0–104.0（26.4 发布说明汇总）**

- 部分语言键不再允许被资源包替换：所有以 `menu.custom_options` 与 `menu.custom_screen_info` 开头的键。
- 方块纹理更新：`block/jukebox_side.png`、`block/jukebox_top.png`。
- 新增方块纹理：`brittle_ice_0/1/2/3`、`chiseled_packed_ice`、`ice_crystal`、`icicle_*`（8 个）、`jukebox_bottom`、`packed_ice_bricks`、`snow_bricks`、`calcite_pillar_side/top`、`polished_calcite`、`polished_calcite_bricks`、`polished_calcite_slab_side`。
- 新增物品纹理：`music_disc_flurry`、`frostbite_spawn_egg`、`ice_ball`、`ice_crystal`、`icicle`。
- 新增界面纹理：`mob_effect/freezing`、朋友列表相关纹理、`pause_menu/other_players`、配方书高亮相关纹理等；部分纹理重命名或者移除。
- 新增实体纹理：`entity/zombie/frostbite.png`、`frostbite_baby.png`、`frostbite_outer_layer.png`。
- 新增粒子纹理：`particle/freezing_0` 至 `freezing_5`。
- 模型变更：新增物品模型 `item/icicle`；新增方块模型 `block/icicle` 与 `block/icicle_base`；移除 `block/cube_top`。
- 着色器变更（详见 4.11 节）：`screenquad.vsh` 重命名为 `screentriangle.vsh`；地形顶点打包与纹理缓冲；OIT 子通道与深度分箱；船只水面遮罩；新增天空遮挡着色器；新增 `blit_clouds.fsh`。

### 4.15 26.4.1 热修复内容（已核验）

**变更**

- 修复某些图形设备上的崩溃。
- Realms 现在允许上传大于 5 GB 的世界。
- 修复重置 Realms 世界无法正常工作的问题。
- 应用状态效果后的最大 FOV 被限制为 135。

**修复的错误（来自 26.4）**

- MC-313856：从旧版本升级的世界中，洞穴内会下雨。
- MC-313891：在某些系统上实体不可见。
- MC-313903：穿着带有足够高等级灵魂疾行附魔的靴子、在灵魂土上贴着墙疾跑且 FOV 足够高时，会显示窒息遮罩。
- MC-313913：旧版本生成的区块中，敌对生物不再自然生成。
- MC-313926：在某些系统上随机出现不断闪烁的几何体。
- MC-314020：旧版本生成的地形在地图上显示为灰色。

**其他修复**

- 修复某些图形设备上的崩溃。
- 修复重置 Realms 世界无法正常工作的问题。

---

## 5. 26.1–26.3 与 2025 年第四季度版本内容归纳

以下内容为 26.4.1 的累积基线，逐项按系统归类；详细数值与实现细节应当以对应版本的官方数据包与后续实测为准。

### 5.1 26.1 Tiny Takeover（2026-03-24）

**内容与玩法**

- 幼年生物外观重制：牛、蘑菇牛、羊、猪、猫、豹猫、狼、鸡、兔子（成年与幼年新动画）、马、驴、骡、僵尸马、骷髅马、骆驼、羊驼、蜜蜂、狐狸、山羊、犰狳、北极熊、熊猫、嗅探幼兽、海豚、鱿鱼、发光鱿鱼、海龟、美西螈、炽足兽、疣猪兽、僵尸疣猪兽、僵尸、尸壳、溺尸、猪灵、僵尸猪灵、村民、僵尸村民等；幼年猫放大到与幼年豹猫相同尺寸；幼年马略微放大；幼年北极熊不再攻击狐狸；成年马的 Blackdot 斑纹更新；小盔甲架正确显示成年盔甲缩放；幼年狼不再渲染盔甲；幼年猪与骆驼不渲染鞍；骆驼尸壳没有幼年模型（骆驼尸壳为 1.21.11 加入）。
- 金蒲公英（Golden Dandelion）：由蒲公英与金粒合成，也可向流浪商人购买；对幼年生物使用可停止其成长（`AgeLocked = 1`），再次使用恢复成长（`AgeLocked = 0`）；停止/恢复分别显示向下/向上的绿色粒子；不能用于怪物（包括亡灵坐骑，但疣猪兽幼年除外）与村民；可以放置、盆栽、合成黄色染料与饱和可疑炖菜。
- 名称标签可以合成（纸 + 任意金属粒）；远古城市与林地府邸箱子不再掉落名称标签；流浪商人以 1 绿宝石出售名称标签；大师级图书管理员不再提供名称标签，改为提供红色与黄色蜡烛（3 绿宝石）并确保附魔书交易。
- 切石机配方扩展：深板岩可以直接切制圆石、磨制、砖与瓦变体；石头可以直接切制圆石变体。
- 生物音效变体：猫、猪、牛、鸡新增成体与幼年音效变体（数据驱动，通过 `cat_sound_variant`、`pig_sound_variant`、`cow_sound_variant`、`chicken_sound_variant` 注册表，默认变体名为 `classic`）；狼音效结构改为 `adult_sounds` 与 `baby_sounds`。
- 音符盒放置在铜块上时使用小号（trumpet）乐器，音色随铜块氧化等级变化。
- 生物与实体微调：炽足兽正确继承所站炽足兽的温度；僵尸马受伤时不再恐慌；长矛下马速度阈值与基岩版一致；绊线纹理改为透明裁剪（alpha cutout）。
- 主菜单全景图更新；移除“幼年 Herobrine”。

**技术基线变更（影响 26.4.1）**

- 数据包版本 101.1，资源包版本 84.0；要求 Java 25；正式版本不再混淆；随游戏分发的 Java 发行版改为 Microsoft Build of OpenJDK 25。
- 默认内存分配 4 GB，垃圾回收器改为 ZGC（兼容设备）；F3 调试条目与光照贴图调试渲染器更新。
- 世界存储格式重构：
  - 所有默认维度数据移至 `dimensions/` 子目录：主世界 `dimensions/minecraft/overworld`，下界 `dimensions/minecraft/the_nether`，末地 `dimensions/minecraft/the_end`；顶层 `data/` 只保存跨维度共享数据。
  - 玩家数据移至 `players/`：`players/advancements`、`players/data`、`players/stats`。
  - 世界资源包 `resources.zip` 移至 `resourcepacks/`；`data/` 下数据按命名空间分目录（例如 `data/minecraft/scoreboard.dat`）；命令存储改为命名空间子目录；`chunks.dat` 重命名为 `chunk_tickets.dat`；地图存储到 `data/minecraft/maps`，`idcounts.dat` 重命名为 `last_id.dat`；末地不再有 `raids_end.dat` 特例；结构方块保存的结构移至 `generated/<namespace>/structure`。
  - `level.dat`：`Player` 标签替换为 `singleplayer_uuid`；难度相关字段移入 `difficulty_settings`，难度改为字符串（`peaceful`、`easy`、`normal`、`hard`），`DifficultyLocked` 重命名为 `locked`；末影龙战斗数据移至 `dimensions/minecraft/the_end/data/minecraft/ender_dragon_fight.dat`；流浪商人、自定义 Boss 条、天气、计划事件、游戏规则、世界生成设置、世界时钟等移出到 `data/`；末影龙战斗状态机字段细化（`respawn_stage` 取值 `start`、`preparing_to_summon_pillars`、`summoning_pillars`、`summoning_dragon`、`end` 等）。
- 光照贴图算法完全重写：黑暗效果与凋灵战斗变暗在所有维度一致；夜视改为增加环境光；方块光照色调、环境光颜色、夜视颜色由环境属性数据驱动（`visual/block_light_tint`、`visual/ambient_light_color`、`visual/night_vision_color`）。
- 数据驱动世界时钟（`world_clock`）与时间线（`timeline`），时间标记（Time Marker）取代 `/time set day` 等硬编码名称；`minecraft:wake_up_from_sleep`、`minecraft:roll_village_siege` 等内置用途。
- 村民交易数据化（`villager_trade` 与 `trade_set`，共 101.1 引入）；交易生成使用世界种子决定的确定性随机序列。
- 命令：新增 `/swing`；`/time` 基于世界时钟并新增 `rate`、`pause`、`resume`、`of <clock>`、查询时间线等；`/fetchprofile entity`；村民与猪灵物品栏槽位只能通过 `mob.inventory.*` 访问。
- 数据组件：`additional_trade_cost`、`dye` 等；战利品函数扩展；配方类型 `crafting_dye`、`crafting_imbue` 等。
- 界面：世界升级进度界面；输入法候选框；独占全屏选项；世界选项界面与游戏规则搜索；聊天始终可打开并且显示限制说明；创造模式 Ctrl+选取与 `/fetchprofile` 一致。

### 5.2 26.1.1 与 26.1.2 热修复

- 26.1.1（2026-04-01）：修复 MC-307140，聊天开启时聊天消息无法被举报的问题；协议 775，数据版本 4788。
- 26.1.2（2026-04-09）：修复旁观者模式下玩家可以攻击其他玩家的漏洞；调整举报界面复选框提示与消息提示溢出显示；协议 775，数据版本 4790。

### 5.3 26.2 Chaos Cubed（2026-06-16）

**新内容**

- 硫磺洞穴（`minecraft:sulfur_caves`）生物群系：地下生成，带有硫磺与朱砂矿带；生成硫磺立方体与洞穴蜘蛛（代替普通蜘蛛）；包含硫磺池（含强效硫磺）；如果暴露于地表则生成完整地下硫磺洞穴特征并覆盖普通草方块。新增地表特征“硫磺泉”（`sulfur_spring`），由硫磺、强效硫磺与岩浆块组成，具有小、中、大、特大四种尺寸。
- 硫磺立方体（Sulfur Cube）：
  - 生成于硫磺洞穴，属于被动生物，但是按敌对生物方式生成（占用敌对生物上限并且与敌对生物竞争空间），远离玩家时消失；生命值 8。
  - 跳跃移动，类似史莱姆与岩浆怪；被杀后分裂成两个小型硫磺立方体。
  - 玩家手持方块与其交互时吸收方块并禁用 AI；吸收方块后成为物理对象，不受摔落、玩家或者爆炸伤害，可以被玩家击打与推动；手持剪刀交互可以移除吸收的方块并恢复 AI。
  - 会跟随手持可吸收方块物品的玩家，也会寻找附近掉落方块物品并靠近吸收。
  - 小型硫磺立方体可以用粘液球喂食成长为大型；大型硫磺立方体可以用空桶拾取为“硫磺立方体桶”。
  - 不能进入船，但是可以乘坐矿车；发射器可以放入/交换方块、用剪刀移除方块、从桶中生成硫磺立方体。
  - 原型（数据驱动 `sulfur_cube_archetype`，13 个条目）：`regular`、`bouncy`、`slow_bouncy`、`slow_flat`、`fast_flat`、`light`、`fast_sliding`、`slow_sliding`、`high_resistance`、`sticky`、`explosive`、`hot`，以及 26.4 新增的 `cold`。每个原型定义可吸收物品标签、浮力、爆炸、接触伤害、属性修饰器、击退修饰器与音效设置。
  - 吸收 TNT 后成为爆炸原型，可以被红石、火焰（包括发射器打火石）或者附近爆炸点燃，引信分别为 6 秒或者随机 0.75–3 秒；被点燃的 TNT 硫磺立方体不能用桶拾取、不能被剪切、不会分裂。
- 方块集合：硫磺（Sulfur）与朱砂（Cinnabar）各自拥有磨制、砖、錾制、台阶、楼梯、墙体变体；硫磺尖刺（Sulfur Spike）类似滴水石形态，生成在硫磺洞穴的硫磺块上，可以合并、生长与坠落伤害，投掷三叉戟可以破坏，4 个硫磺尖刺可以合成 1 个硫磺块。
- 强效硫磺（Potent Sulfur）：生成于硫磺洞穴内水池；产生气泡上升最多 4 格水源方块；放置于最多 4 格水源方块下方时在水面产生引起反胃的毒气云，最大扩散半径 3 格；下方为岩浆块且上方 1–4 格水源方块时形成间歇泉，按随机间隔喷发，对上方实体施加上冲量；下方为熔岩时持续喷发但是声音较闷；喷发开始与结束发出游戏事件，可被幽匿感测体检测；9 个硫磺块可以合成强效硫磺；具有 `causes_periodic_geyser_eruptions`、`causes_continuous_geyser_eruptions` 等方块标签。
- 音乐与音效：新增唱片“Bounce”（fingerspit），可在硫磺洞穴内的废弃矿井运输矿车中获得，唱片机比较器输出 8；新增 5 首 fingerspit 背景音乐“Shores”“Memories”“Nightly”“Home”“Ebb”；硫磺洞穴方块音效、硫磺立方体音效、间歇泉音效与相关粒子（`sulfur_cube_goo`、`geyser_base`、`geyser_poof`、`geyser_plume`、`geyser`）。
- 进度：“Uh-Oh”（让硫磺立方体吸收 TNT 方块）。
- 朋友列表：主界面与暂停菜单新增 Friends 按钮；支持好友请求、待处理请求、在线状态（离线、在线、局域网、世界、Realms、服务器）、通知徽标、每 1–5 分钟刷新、提示通知、Xbox 隐私设置入口；在线选项新增朋友列表可见性、游戏内通知、允许请求与可见性选项（Full、Hidden、Limited）。
- 渲染与其他：新增实验性 Vulkan 后端与“Graphics API”设置（当时为实验性，26.4 成为默认）；渲染采用反向深度缓冲；粒子过多时随机跳过部分粒子的渲染以维持粒子上限；移除触屏模式（Touchscreen Mode）；床与粘液块弹性调整；`bounciness`、`friction_modifier`、`air_drag_modifier`、`name_tag_distance`、`below_name_distance` 属性；实体接触弹性行为；`knockback_resistance` 最小值改为 -2.0。

**技术基线（数据包 107.1，资源包 88.0）**

- 新增 `sulfur_cube_archetype` 数据注册表、`sulfur_cube_content` 物品组件、`sulfur_cube_hot` 伤害类型；移除 `HurtByTimestamp` 实体标签与床方块实体。
- 实体谓词格式改为组件式子谓词（键为命名空间 ID；`type` 重命名为 `minecraft:entity_type`；`type_specific` 子谓词移至顶层并拆分 `type_specific/lightning`、`fishing_hook`、`player`、`raider`、`sheep`、`cube_mob`）；新增 `minecraft:entity_tags` 实体子谓词。
- 世界生成：新增 `matching_biomes` 方块谓词；`noise_threshold` 支持 `is_3d`；新增 `sequence`、`template`、`weighted_random_selector` 特征类型；`dripstone_cluster` 重命名为 `speleothem_cluster`；`pointed_dripstone` 重命名为 `speleothem`；`large_dripstone` 调整；`lake`、`geode`、`root_system`、`vegetation_patch` 等字段扩展；新增 `interval_select` 密度函数并移除 `weird_scaled_sampler`；维度类型 `infiniburn` 接受方块 ID 与列表。
- 方块、物品、伤害类型、实体标签与游戏事件 `minecraft:bounce` 扩充；世界预设新增 `flat_all_dimensions`。
- 资源包：床、告示牌与悬挂告示牌改用方块模型；移除 `minecraft:beds` 与 `minecraft:signs` 图集；硫磺、朱砂方块与物品纹理；文字着色器替换为 `core/text` 与 `core/text_background`；若干 UI 与朋友列表纹理。
- 服务端属性新增 `chat-spam-threshold-seconds` 与 `command-spam-threshold-seconds`（默认均为 10）；Minecraft Server Management Protocol 3.0.0（管理服务器先于主服务器启动，支持加载期间心跳）；遥测新增 `graphics_capabilities` 事件与 `server_session_id` 属性。
- 命令：新增 `/unpublish`；队伍颜色参数仅接受小写下划线名称；`execute on owner` 把恼鬼视为其唤魔者的拥有者；`/give` 等参数错误处理改进。

### 5.4 26.3 Wilderness Bound（2026-09-15）

**新内容**

- 斑驳森林（`minecraft:dappled_forest`）生物群系：生成在寒冷生物群系附近；包含杨树、倒下的杨树、货架蘑菇、红色灌木；被动与中立生物生成：羊、鸡、牛、猪、兔子、狐狸（使用寒冷变体）；包含特殊的废弃营地变体。
- 杨树（Poplar）：三种叶色（红、橙、黄）；每种有对应的落叶粒子；杨树叶掉落杨树苗，杨树苗随机长成三种颜色之一；杨树苗可以在流浪商人交易中获得；原木构成树干，可制作完整杨木套装（原木、去皮原木、木头、去皮木头、木板、楼梯、台阶、告示牌、悬挂告示牌、按钮、压力板、门、栅栏、栅栏门、活板门、货架、船、运输船）；杨树叶附着原木且水平四向至少三个同色树叶时发出环境音。
- 货架蘑菇（Shelf Mushroom）：生成于杨树与倒下的杨树上；有小、大两种尺寸；骨粉可以将小的长成大的；破坏大的掉落两个；可以用于蘑菇煲、可疑炖菜与兔肉煲；具有类似床的轻微弹性；可以作为流浪商人交易。
- 红色灌木（Red Shrub）：斑驳森林中的小型装饰植物；可以堆肥；骨粉可以在相邻空位长出新的红色灌木；不受生物群系着色影响。
- 废弃营地（Abandoned Camp）结构：可生成于 18 个生物群系（草甸、樱花林、森林、白桦森林、原始白桦森林、繁花森林、风袭森林、斑驳森林、针叶林、积雪针叶林、原始云杉针叶林、原始松木针叶林、稀疏丛林、竹林、沼泽、热带草原、疏林恶地、苍白花园）；每个生物群系拥有各自的变体（对应 26.4.1 数据包中 18 个 `worldgen/structure/abandoned_camp_*` 结构文件）；包含带战利品的箱子与木桶；新增 8 种废弃营地地图（对应 8 个生物群系）以及 4 种结构地图（埋藏远古城市、埋藏废弃矿井、沙漠神殿、暖水海洋废墟）。
- 垫子（Cushion）：16 种颜色，使用 3 个同色羊毛台阶合成；可以放置在任意平坦表面，水平对齐网格并适配垂直支撑面；不能被活塞移动；支撑方块被移除时破坏；没有碰撞，可以与其他物体重叠（垫子之间除外）；可以坐下。
- 稻草床（Straw Bed）：由 3 个干草块合成 4 个；可以度过夜晚但不设置出生点；使用一次后破坏；在下界与末地使用时直接破坏，不发生爆炸；可以堆叠到 16；新增统计“睡在稻草床上的次数”。
- 羊毛楼梯与台阶（16 色）、混凝土楼梯与台阶（16 色）：混凝土变体可以使用切石机。
- 探索者地图统一物品化与重命名：1.21.5 已开始将丛林、沼泽探索者地图与五种村庄地图（沙漠、平原、热带草原、积雪、针叶林）转为独立物品；26.3 完成其余探索者地图的物品化，使探索者地图全部成为独立物品类型，各自拥有图标（海洋神殿地图、林地府邸地图、埋藏试炼密室地图、丛林神庙地图、沼泽小屋地图、沙漠村庄地图、平原村庄地图、热带草原村庄地图、积雪村庄地图、针叶林村庄地图、埋藏宝藏地图、埋藏远古城市地图、埋藏废弃矿井地图、沙漠神殿地图、废弃营地地图、暖水海洋废墟地图）；同时将对应的探索者地图统一重命名，并新增废弃营地地图与 4 种埋藏结构地图；新物品不在创造模式物品栏中显示；旧世界中的探索者地图在加载时转换为对应新物品；地图不能再放大（只有 `#extendable_maps` 标签中的地图可以放大）；地图与空地图拥有新图标；玩家在地图上的图标始终显示朝向。
- Realms：领域所有者可以创建与管理邀请码（每个领域最多 5 个，可以启用/停用、删除、设置过期时间）；玩家可以通过“Join Realm”界面输入邀请码加入；Realms 配置新增渲染距离与模拟距离滑块。

**技术基线**

- 数据包版本 121.0，资源包版本 97.1。
- OIT（顺序无关透明）新算法取代旧的“Improved Transparency”实现：以深度分箱累积代替小波算法，使用子通道；性能开销高于旧实现，但是修复透明物体排序问题；可通过新的调试组合键 `F3 + X` 切换。
- 窗口与输入后端从 GLFW 切换到 SDL3；键盘输入使用 SDL 扫描码表示物理键位，使用 SDL 键码表示依赖布局的文本编辑快捷键。
- 界面与输入：移除“Raw Input”鼠标设置，游戏内始终使用相对鼠标模式；按键绑定使用物理键位；无边框全屏成为默认全屏模式；无边框与独占全屏切换不再需要重启；最小窗口尺寸 320×240；Linux 优先使用 Wayland；新增“Quit Shortcuts”选项；macOS 新增“Right Click Emulation”与“Menu/Dock Visibility”；多个调试功能按键可以重新绑定；调试叠加层支持独立 GUI 缩放；新增 `player_speed` 调试项与显示刷新率。
- 世界选项界面重构：分为“General”与“Multiplayer”两段，包含默认游戏模式、个人游戏模式、允许命令、难度、编辑游戏规则、限制、局域网范围、端口、命令权限、强制游戏模式；多人按钮始终显示在选项菜单中。
- 服务器属性：`white-list` 默认值改为 `true`。
- 命令：新增 `/posteffect`（添加、清除、列出、移除玩家屏幕后处理效果）；新增 `/compute` 与 `/data ... compute`；`/publish` 移除 `gamemode` 参数；`/give` 超过数量上限时报错；`/tellraw` NBT 组件解析次数限制为 64k；`/tick`、`/team`、`/item`、`/execute` 等命令的返回值和槽位语义更新（`/item fill`、`/item override`、槽位源、`/execute if slots`、`/execute if items` 等）；`/place feature` 支持内联特征定义；`/spreadplayers` 使用 `#entities_can_teleport_to` 方块标签；`/swing` 增加动画类型与持续时间参数并在作用于玩家时不重置攻击强度。
- 环境属性：新增 `gameplay/natural_mob_spawns`（按生物类别定义权重、数量与生成代价，世界生成期间只对维度与生物群系生效）、`gameplay/creature_world_gen_spawn_probability`（默认 0.1）、`gameplay/straw_bed_rule`；修改 `gameplay/bed_rule`（`explodes` 重命名为 `destroy_on_use`，新增 `destroy_on_leave`）、`visual/ambient_particles`（支持时间线插值与 `append` 修饰器）。
- 数据组件：新增 `provides_pottery_pattern`、`cooking_fuel`、`brewing_fuel`、`block_transformer`、`sign_text_front`、`sign_text_back`、`waxed`、`cushion/color`、`compostable`、`villager_food`、`mob_visibility`、`attack_animation`、`interact_animation`；移除 `swing_animation` 与 `map_color`；`pot_decorations` 改为四向物品堆对象；`trim_material` 改为 `palette`；酿造台与熔炉类方块实体的时间字段改为整数并新增总时间与速度倍率字段；告示牌默认不再执行点击事件（新字段 `allow_op_features` 默认 `false`）；考古陶片数据化（`provides_pottery_pattern` 与 `decorated_pot_pattern` 注册表）。
- 世界生成：`minecraft:tree` 的直干放置器新增 `trunk_width`（沿用或早于 26.4 的调整以各自版本为准）；`large_speleothem`、`crevasse` 等 26.4 进一步扩展；`root_system` 新增 `level_test_distance` 与 `max_level_deviation`；结构处理器 `block_rot` 使用前序处理器输出；`protected_blocks` 接受 ID 与列表。
- 资源包：望向相关的纹理、模型、声音与着色器调整（此处从略，实施时按 97.1 数据包与资源包核对）。

### 5.5 1.21.9 The Copper Age（2025-09-30）

- 铜制装备：铜粒、铜头盔/胸甲/护腿/靴子、铜斧/锄/镐/锹/剑；铜装备可修复、可熔炼为铜粒；铜盔甲耐久高于皮革与金，附魔能力略低于铁；铜工具伤害与石质相同、耐久更高、挖掘速度更快、附魔能力高于钻石但略低于铁；铜马铠（护甲韧性 4，战利品表与铁马铠相同）。
- 铜制装饰：铜火把（绿色火焰，功能等同火把）、铜栏杆（功能等同铁栏杆，会氧化）、铜锁链（铁锁链重命名为 Iron Chain）、铜灯笼（功能等同灯笼，会氧化）；避雷针现在也会氧化。
- 铜箱子：可由箱子与 8 个铜锭合成；具有氧化与打蜡变体，行为类似普通箱子。
- 铜傀儡：在铜块上放置南瓜灯或者雕刻南瓜生成；会随时间氧化，可以打蜡；完全氧化且未打蜡会变成铜傀儡雕像并掉落手持物；会帮助整理物品：从铜箱子（任意氧化/打蜡变体）中拾取最多 16 个物品，放入普通箱子或者陷阱箱（要求箱子为空或者装有同类物品），最多连续访问 10 个箱子，找不到时闲置 7 秒后重试，搜索范围为水平 32 格、垂直 8 格；铁傀儡偶尔会在铜傀儡头上放置花朵，可以用剪刀移除。
- 铜傀儡雕像：装饰方块，有氧化与打蜡变体；无氧化雕像用斧头交互可以变回铜傀儡；拥有站立、坐下、奔跑、星形四种姿势，交互可以切换姿势；每种姿势输出不同的比较器信号。
- 货架（Shelf）：12 种木材变体（橡木、云杉、白桦、丛林、金合欢、深色橡木、红树、樱花、苍白橡木、竹、绯红、诡异），6 个对应去皮原木/茎/竹块合成 6 个货架；可存储 3 组物品，交互时与主手物品交换；被红石充能时正面纹理改变，并且最多 3 个充能货架可以连接，交互时与玩家快捷栏最右侧的 3/6/9 个物品交换。
- 末地光照闪烁：末地现在拥有天空光；通常情况下不影响外观，但是会随机出现天空闪光并伴随隆隆声，提高天空光强度并产生紫色光照；末影龙迷雾激活时闪光不可见并且光照减弱；“Hide Sky Flashes”辅助功能选项可以禁用闪光对世界的光照影响（闪光光源与声音仍然存在）。
- 假人（Mannequins，数据包功能）：可自定义的 NPC 实体，具有玩家皮肤与档案；具体实现在 1.21.9 数据包 88.0 中，包含 `/fetchprofile` 命令等。
- 聊天草稿：聊天被外部原因强制关闭时保存未发送消息为草稿；重新打开聊天时预填；聊天设置中可以选择始终保存草稿。
- 服务器行为准则：服务器可以配置 `enable-code-of-conduct` 与 `codeofconduct/<language>.txt`，客户端连接时显示行为准则界面，接受后才能游玩。
- 服务端管理协议（Minecraft Server Management Protocol）：通过 WebSocket 上的 JSON-RPC 2.0 提供服务器管理 API，启用属性 `management-server-enabled`、`management-server-host`、`management-server-port`、`management-server-secret`（40 位字母数字）、TLS 配置等；支持玩家、允许列表、管理员、服务器状态与游戏规则等命名空间方法；数据生成器输出 `json-rpc-api-schema.json`。
- 启动与加载：取消固定“生成区块（Spawn Chunks）”；强制加载区块、传送门活动区块、投掷的末影珍珠（仅单人）、玩家周围小范围区块（仅单人）以及世界出生点分配所需区块在加入前完全加载；加载界面显示进度条。
- 服务器属性迁移到游戏规则：`allow-nether` → `allowEnteringNetherUsingPortals`，`spawn-monsters` → `spawnMonsters`，`enable-command-block` → `commandBlocksEnabled`，`pvp` → `pvp`；新增 `management-server-enabled`。
- 渲染与性能：OpenGL 最低要求从 3.2 提升到 3.3；实体渲染顺序改进；视野外粒子不再渲染。
- 其他：若干辅助功能选项（可切换的攻击/使用按键、鼠标 X 轴反转、疾跑窗口、多键位同键位共存、旁观者快捷栏按键可重新绑定）、铜相关音效与粒子、数据包 88.0 的文本组件 `object`、世界边界与实体数据调整等。

### 5.6 1.21.10 热修复（2025-10-07）

- 修复 7 个问题，包括 MC-211096（蜘蛛网中的实体穿过活塞）、MC-278182（物品穿过活塞头）、MC-301916（风弹与特定方块碰撞行为）、MC-302321（传送时区块不加载）、MC-302383（地毯房间中的物品展示框地图）、MC-302405（循环命令方块 `/tp` 异常）以及气泡柱上方实体被弹飞的问题。
- 与 1.21.9 兼容（协议 773，数据版本 4556）。

### 5.7 1.21.11 Mounts of Mayhem（2025-12-09）

- 鹦鹉螺（Nautilus）：中立水生生物，生成于所有海洋生物群系；被激怒时使用冲刺攻击；偶尔攻击范围内的河豚；在陆地上受到窒息伤害；可以使用河豚或者河豚桶繁殖与驯服；自然消失，但是被玩家交互后变为持久；掉落鹦鹉螺壳（抢夺提高概率）；驯服后可以装备鞍，具有鞍与盔甲物品栏界面；具有类似骆驼的冲刺技能；骑乘时给予玩家“鹦鹉螺之息”（Breath of the Nautilus）效果，暂停氧气消耗但不恢复氧气；装备鞍时活动限制 16 格，未装备鞍时 32 格。
- 僵尸鹦鹉螺（Zombie Nautilus）：由手持三叉戟的溺尸骑乘生成的水下敌对生物；只能由敌对生物骑乘时敌对；不能繁殖；掉落 0–3 腐肉（每级抢夺 0–1 额外）；具有珊瑚僵尸鹦鹉螺变体（暖水海洋）；变体数据驱动（`zombie_nautilus_variant`）。
- 鹦鹉螺盔甲：铜、金、铁、钻石、下界合金五个等级；装备于鹦鹉螺与僵尸鹦鹉螺；铜、铁、金、钻石变体可以在埋藏宝藏、海洋废墟与沉船箱子中找到；下界合金变体由钻石鹦鹉螺盔甲在锻造台升级。
- 长矛（Spear）：木质、石质、铜、铁、金、钻石与下界合金等级；具有近战刺击（Jab）与蓄力冲锋（Charge）两种攻击；最小攻击距离与更远的攻击距离；不破坏方块；可以被剑类附魔（除了横扫之刃）；专属附魔“突进”（Lunge，I–III 级，消耗饥饿值并水平推进，水中或者鞘翅飞行时无效）；僵尸、尸壳、僵尸猪灵与猪灵可以生成时手持长矛；猪灵偏好金长矛；各类长矛出现在不同结构的战利品箱中；长矛伤害、攻速与材料相关。
- 干枯者（Parched）：骷髅变体，在沙漠光照等级 0 处替换部分骷髅生成；不生成于洞穴；在阳光下不燃烧；射出虚弱之箭；免疫虚弱效果；射速慢于普通骷髅（类似沼泽骷髅）；掉落箭与骨头，被玩家击杀时掉落虚弱之箭。
- 骆驼尸壳（Camel Husk）：亡灵骆驼变体，在沙漠光照等级 0 处生成，骑乘尸壳（手持长矛）与干枯者；不在洞穴生成；在阳光下不燃烧；有敌对骑手时敌对，否则被动；可以用兔子脚治疗；不能繁殖；类似普通骆驼骑乘；掉落 2–3 腐肉（抢夺额外 0–1）。
- 僵尸马现在自然生成：在黑暗中生成，阳光下燃烧，计入敌对生物上限，与敌对生物一同生成；本身不主动攻击玩家；可以像普通马一样驯服、骑乘、装备鞍与马铠；马铠保护其免受阳光伤害；生命值 25；吃红蘑菇；平原与热带草原生物群系有概率生成带僵尸骑手的僵尸马。
- 下界合金马铠（Netherite Horse Armor）：新增下界合金等级马铠，可在锻造台用钻石马铠升级获得。
- 状态效果“鹦鹉螺之息”；“How Did We Get Here?”加入该效果；若干进度更新加入新生物。
- 图形与视觉：新增“Texture Filtering”（None、RGSS、Anisotropic）与“Anisotropic Filtering”（2x/4x/8x）设置；“Fast/Fancy/Fabulous!”改为图形预设并新增“Custom”预设；所有方块应用 mipmap；云层移动在所有玩家之间一致；水下生物群系雾色与雾距基于位置混合；下界环境雾固定为 10–96 格；日出日落天空颜色受雨与雷暴影响；移除视频设置中与辅助功能重复的选项，拆出 See-Through Leaves、Show Vignette、Weather Effect Radius、Improved Transparency。
- 辅助功能与输入：调试功能按键可重新绑定；macOS 上部分 Cmd 组合键改为 Ctrl；若干界面改进（滑块吸附、键盘调整滑块、单生物群系搜索框、语言搜索框、Music Toast 三态）；区块渐入。
- 数据包 94.1 / 资源包 75.0：新增 `/stopwatch`；游戏规则移至注册表并改为命名空间蛇形命名；世界边界时间参数默认刻并支持 `s` 与 `d` 后缀；环境属性体系大幅扩展（来源、修饰器、插值、时间线、属性表等）；大量物品组件（`use_effects`、`minimum_attack_charge`、`damage_type`、`attack_range`、`kinetic_weapon`、`piercing_weapon`、`swing_animation` 等）；生物变体与生物音效变体的数据化；服务端管理协议 2.0.0。

### 5.8 1.21.6–1.21.8 Chase the Skies 及热修复（2025 年中）

- 1.21.6（2025-06-17，协议 771，数据版本 4435，资源包 63，数据包 80）：快乐恶魂（Happy Ghast）、干燥恶魂方块、挽具、定位条（Locator Bar）、新音乐与“Tears”唱片、可合成鞍、环境雾与云层渲染改进等。
- 1.21.7（2025-06-30，协议 772，数据版本 4438，资源包 64，数据包 81）：新增“Lava Chicken”唱片（由鸡骑士中的幼年僵尸掉落，唱片机比较器输出 9）与 Dennis 画作。
- 1.21.8（2025-07-17，协议 772，数据版本 4440，资源包 64，数据包 81）：修复若干图形与稳定性问题（Intel 集成显卡花屏、AMD 显卡无效着色器崩溃等）。

### 5.9 对 26.4.1 的累积影响

- 26.4.1 的方块总数（1311）、物品总数（1686）、实体总数（163）、附魔（43）、药水（48）、状态效果（41）、伤害类型（51）、生物群系（68）、唱片曲目（23）、进度（1919 个文件）等内容规模，已经包含 2025 年下半年与 2026 年四个掉落的全部累积内容。
- 26.4.1 的世界存储沿用 26.1 重构后的格式（`dimensions/`、`players/`、命名空间化的 `data/`、`world_clock`、`timeline` 等）。
- 26.4.1 的网络协议基线为 779，建立在 26.4 的登录选项协商与 `mod_list` 负载之上；服务端管理协议为 3.1.0（26.3 起）。

---

## 6. 系统逐项对齐矩阵

优先级定义：P0 为核心玩法闭环或者目标版本新增特性；P1 为内容完整性与原版兼容性所需；P2 为外围系统与平台适配。

| 系统 | 26.4.1 原版范围（核验依据） | 原创实现要点 | 关键依赖与风险 | 优先级 |
| --- | --- | --- | --- | --- |
| 世界生成、维度、生物群系 | 4 种维度类型（主世界、主世界洞穴、下界、末地）；68 个生物群系；26.4 新增 `ice_caves`；世界生成文件 1195 个（特征 261、放置特征 299、噪声 65、密度函数 55、结构 52 等）；新增 `crevasse` 特征 | 实现数据驱动的多噪声生物群系源、密度函数求值器、特征与放置修饰符框架、结构模板与池系统；26.4 冰洞生成、矿石替换、冰裂缝与冰锥簇 | 世界生成确定性、性能（区块生成成本）、跨版本存档升级与回溯生成（`generated_in_below_zero_retrogen`） | P0 |
| 方块与流体 | 1311 个方块、37840 个方块状态；26.4 新增 25 个方块；3 种流体（含水、熔岩，以及移除 `flowing_water`/`flowing_lava` 流体类型后的新模型：`level` 1–8、`source` 布尔值）；方块音效集 138 个；流动水与蓝冰接触生成脆冰 | 方块状态调色板与 ID 映射、方块行为组件化、流体刻调度；冰、脆冰、冰锥、冰晶、方解石/浮冰/雪砖集合；方块音效集系统 | 状态数量大（37840）；方块更新顺序与红石/流体交互；渲染面剔除（`face_occluding_ice_blocks`） | P0 |
| 物品、装备与合成 | 1686 个物品；2107 个配方文件（有序 848、无序 375、切石 382、酿造 292、熔炼 73 等）；26.4 新增 28 个物品；合成配方书与切石机 | 物品堆与数据组件系统（123 种组件类型）；配方类型注册表；合成网格/切石机/熔炉/酿造/铁砧/砂轮/锻造台界面逻辑；工具等级与掉落规则 | 数据组件语义复杂；配方书与快捷合成；与创造模式物品栏分组一致 | P0 |
| 战斗、生命与状态效果 | 41 种状态效果；48 种药水；51 种伤害类型；26.4 新增 `freezing` 效果、冰冻易伤（×5）、皮革护甲/火焰抵消、亡灵/雪傀儡/北极熊/末影龙免疫；冰冻药水/喷溅/滞留/箭 | 伤害管线（伤害类型、护甲、附魔、击退、无敌帧）；状态效果 tick 与属性修饰器；冰冻减速与周期伤害；药水与效果数据驱动；死亡消息 | 属性修饰器叠加与顺序；易伤倍率与免疫标签；与骷髅/僵尸转化交互 | P0 |
| 生物、AI 与生成 | 163 种实体类型；26.4 新增 `frostbite`；生物生成权重、群系生成表、刷怪上限；AI 目标选择、近远程切换、转化（僵尸/尸壳↔霜咬）；硫磺立方体怪物原型（26.2） | 实体组件系统（ECS 或者等价架构）；寻路（A*，考虑 `pathfinding/*` 标签）；生成规则（光照、群系、维度、难度、上限）；近远程 AI、投射物与转化状态机 | 霜咬近远程切换与冰球管理；生成规则与旧世界区块兼容（MC-313913）；AI 性能 | P0 |
| 红石 | 电源、中继、比较器、活塞、粘性活塞、侦测器、漏斗、投掷器与发射器（26.4 发射器行为数据化，27 个行为文件、24 种行为类型）、阳光传感器、幽匿感测体（游戏事件 61 种）、铜灯与避雷针等 | 方块刻调度器与强/弱充能模型；红石线连接与更新顺序；活塞移动方块实体；比较器信号强度表；游戏事件振动系统；发射器行为数据驱动 | 更新顺序与原版一致性；活塞与方块实体交互；性能（红石高频电路） | P0 |
| 方块实体 | 49 种方块实体类型；26.1 起世界存档重构，26.3 熔炉/酿造时间字段改为整数并增加总时间与速度倍率；26.2 移除床方块实体；26.3 告示牌默认不执行点击事件 | 方块实体注册表与存档编解码（NBT 与数据组件）；箱子、熔炉、漏斗、投掷器、唱片机（26.4 播放列表）、告示牌、床（26.3 稻草床）、酿造台、附魔台、切石机、织布机、锻造台等 | 数据组件与方块实体的数据边界；存档升级；同步包 | P0 |
| 运输与骑乘 | 矿车（普通、箱子、漏斗、TNT、命令方块、刷怪笼）；船与运输船（含竹筏与运输竹筏）；鞍、挽具（快乐恶魂）；马、驴、骡、骷髅马、僵尸马、骆驼、骆驼尸壳、猪、炽足兽、鹦鹉螺与僵尸鹦鹉螺、快乐恶魂；骑乘 AI 与乘客同步 | 载具实体物理与碰撞；座位挂载与乘客同步；鞍/挽具/马铠装备槽；跳跃与冲刺技能；猪与炽足兽的钓竿加速（26.4 随机时间 7–35 秒） | 多乘客（骆驼、骆驼尸壳、快乐恶魂）；跨维度传送；骑乘状态同步 | P1 |
| 附魔、酿造与交易 | 43 种附魔（含 1.21.11 新增 `lunge`）；附魔台、铁砧、砂轮、切石机、锻造台；292 个酿造配方；393 个村民交易定义、68 个交易组、15 种职业、7 种村民类型；26.1 交易确定性随机与数据驱动 | 附魔效果组件与等级计算；铁砧与砂轮；酿造台配方与燃料（26.3 数据组件 `brewing_fuel`）；村民职业、等级、交易生成与声望；流浪商人 | 附魔效果的数据驱动建模；交易确定性序列需要与世界种子一致；测试复杂性 | P1 |
| 进度与统计 | 1919 个进度文件；78 个自定义统计；26.4 新增“What Goes Around Comes Around”；统计与进度同步协议 | 进度触发器注册表（58 种触发类型）；进度树与界面；统计文件与玩家存档；26.3 新增稻草床睡眠统计 | 触发器覆盖范围大；与数据包兼容；触发条件严格性 | P1 |
| 末地与下界 | 末地：末影龙战斗、末地水晶、返程传送门、末地城、末地船、末影人、潜影贝、末地石、紫珀块等；下界：下界要塞、堡垒遗迹、下界荒地、灵魂沙峡谷、绯红森林、诡异森林、玄武岩三角洲；26.4 末影龙战斗修复与天空遮挡；1.21.9 末地天空闪光 | 维度规则（坐标缩放、床/重生锚爆炸、水蒸发）；Boss 条与末影龙状态机（26.1 存档字段 `respawn_stage` 等）；末地闪光环境属性；下界传送门逻辑 | 末影龙 AI 与战斗状态机复杂；末地闪光与光照系统；跨维度实体与方块实体保存 | P1 |
| 天气与时间 | 天气状态（晴、雨、雷暴）；世界时钟 2 个（`overworld`、`the_end`）；时间线 4 个（`day`、`early_game`、`moon`、`villager_schedule`）；时间标记；26.4.1 修复旧世界洞穴下雨 | 世界时钟与时间线驱动方块刻与事件；天气状态机与客户端天气渲染同步；26.4.1 洞穴天气修复（旧世界升级时修正生物群系降水） | 世界时钟数据驱动与 `/time` 命令兼容；天气与生物群系判定 | P1 |
| 声音与音乐 | 2049 个声音事件；资源索引内 5231 个音频文件；23 首唱片曲目（含 Flurry、Bounce）；方块音效集 138 个；环境音与唱片机播放列表；旁白与字幕 | 音频后端抽象（OpenAL 或者平台音频 API）；声音事件注册表与分类音量；音乐管理器、唱片机播放与播放列表；环境音条件；字幕与旁白接口 | 移动端音频延迟与格式支持；音乐版权与原创音频制作；旁白语音引擎（操作系统 TTS 或者自研） | P1 |
| 界面与辅助功能 | 26.4 玩法界面键盘导航与旁白、配方书与创造模式物品栏键盘操作、物品提示换行、Other Players/Player Options/朋友列表、举报草稿；26.3 世界选项重构、SDL3 输入、无边框全屏；26.1 输入法候选框 | 立即模式或者保留模式 GUI 框架；焦点管理（Tab 与方向键、组内导航）；旁白适配层；输入法支持；高 DPI 与 GUI 缩放；屏幕阅读文本规范 | 旁白语言与平台差异；输入法（Windows/macOS 至少，移动端平台输入法）；键盘与手柄完整路径 | P1 |
| 多人游戏与协议 | 协议 779；264 个协议包（游戏阶段 145 个客户端方向、69 个服务端方向；配置阶段 22/10；登录阶段 7/6；状态 2/2；握手 1）；登录选项协商包；`mod_list` 负载；`intention` 查询参数与 SRV；Realms；服务端管理协议 3.1.0 | 独立网络协议实现（不能复制原版代码）；包编解码器与协议版本适配层；登录/配置/游戏状态机；服务器列表与状态查询；权限与命令权限等级 | 协议细节庞杂且需要逐包测试；Realms 为闭源服务，只能实现客户端接口兼容【未验证】；登录加密与密钥轮换 | P0 |
| 世界格式、资源包与数据包 | 26.1 重构的存档布局；数据包 129.0（97 个注册表，917 个标签文件，2107 个配方等）；资源包 104.0（8805 个语言键，4231 个纹理，93 个着色器，4267 个模型，1313 个方块状态） | 自有世界格式优先，同时提供 Anvil 区域文件（`.mca`）与 NBT 解析以支持导入；数据包加载器与资源包加载器；标签系统；组件与谓词系统；JSON 编解码 | 原版资源包/数据包格式复杂且版本迭代快；兼容性测试需要大量样本；禁止直接复制 Mojang 资源与数据 | P0 |
| 命令 | 94 个根命令；63 种命令参数类型；命令方块、函数、标签、记分板、Boss 条、队伍、世界边界、数据存储、计划事件 | 类似 Brigadier 的命令树解析器（原创实现）；参数类型与补全；权限等级（0–4）；命令方块与函数执行；`/execute` 子命令体系；命令报告 | 参数类型 63 种的语义细节；`/execute` 组合复杂度；命令输出与错误消息本地化 | P1 |
| 游戏规则 | 59 条游戏规则（26.1.11 起移入注册表）；例如 `mob_griefing`、`advance_time`、`advance_weather`、`spawn_wandering_traders`、`tnt_explodes`、`keep_inventory`、`pvp` 等 | 游戏规则注册表与类型化值；世界存档持久化；网络同步；游戏规则界面搜索 | 与 26.4 行为（`mob_griefing` 控制生物破坏与冰霜行者）联动；旧版本规则名迁移 | P1 |
| 权限与服务器运维 | 权限等级 0–4；白名单（26.3 起默认开启）；封禁；OP；专用服务器属性（含 26.4 新增的 4 个属性）；Minecraft Server Management Protocol 3.1.0（WebSocket + JSON-RPC 2.0，TLS，Bearer 密钥）；Realms | 专用服务器运行时；配置文件与属性解析；管理协议服务器；日志与性能分析接口；白名单/封禁/OP 管理 | 运维协议与 Realms 为闭源/服务端特性，只能按公开规范实现；安全（TLS、令牌） | P1 |
| 渲染与图形设置 | 26.4 默认 Vulkan 后端（不支持 Vulkan 1.2 时回退 OpenGL），OpenGL 3.3+（1.21.9 起最低要求）；Improved Fog、Improved Transparency/OIT、Prefer DXGI Present；地形顶点纹理缓冲、反向深度、MultiDrawIndirect（26.3）；93 个着色器文件；纹理过滤（RGSS、各向异性）与图形预设 | 渲染抽象层（RHI）：命令缓冲、管线缓存、资源屏障、子通道；桌面 Vulkan 1.2 与 OpenGL 4.x/3.3 后端；移动 OpenGL ES 3.2 后端；地形网格压缩与 GPU 缓冲；OIT 深度分箱；天空遮挡；后处理管线 | 移动端 GLES 能力差异（无计算着色器时 OIT 与雾融合需要降级路径）；着色器管线标准化；Vulkan 驱动兼容性 | P0 |
| 输入与平台一致性 | Windows、macOS、Linux 桌面；移动端（Java 版本身无官方移动端，本项目目标包含移动端）；SDL3 窗口与输入（26.3 起）；物理键位与扫描码；手柄支持情况【未验证】；IME；无边框/独占全屏 | 平台抽象层（窗口、键鼠、触摸、手柄）；SDL3 或者原生窗口后端；键位映射与冲突处理；IME；全屏模式；移动端触控 UI（原版 Java 已移除触屏模式，属于本项目扩展） | 移动端性能与内存限制；触控交互设计无原版参照；Java 25 在移动端的运行时可行性【未验证】 | P0 |

---

## 7. 规模估算与架构影响（面向 Java 25 的 Mod-first 引擎）

### 7.1 规模估算【估算】

下表中的工作量以“熟悉游戏引擎与 Minecraft 玩法机制的若干名工程师”为假设，仅用于架构与排期参考，不构成承诺；不包含原创美术与音频制作。

| 模块 | 规模指标（已核验或估算） | 估算工作量 | 说明 |
| --- | --- | --- | --- |
| 核心引擎（ECS、调度、数学、内存） | 20 TPS 刻循环、区块与实体规模 | 2–4 人月 | 需要确定性、并行安全与可测试性 |
| 注册表、数据包与资源包加载 | 97 个注册表；1919 进度、2107 配方、1473 战利品表、917 标签、1195 世界生成文件；资源包 4267 模型、4231 纹理、93 着色器 | 4–8 人月 | 包含组件、谓词、战利品表、标签等数据驱动系统；不能复制原版代码与资源 |
| 世界生成 | 68 个生物群系、261 特征、299 放置特征、55 密度函数、52 结构、245 模板池 | 6–12 人月 | 噪声、密度函数、多噪声群系源、结构模板、26.4 冰洞与冰裂缝 |
| 方块、流体与方块实体 | 1311 方块、37840 方块状态、3 种流体、49 种方块实体 | 6–12 人月 | 方块行为、状态更新、流体刻、容器与界面同步 |
| 物品、合成与战利品 | 1686 物品、123 种数据组件、2107 配方、1473 战利品表 | 4–8 人月 | 数据组件与物品修饰器是复杂点 |
| 生物与 AI | 163 种实体；其中数十种敌对/被动/中立 AI；生成规则 | 8–16 人月 | 实体行为数量多，需要组件化 AI 与寻路 |
| 战斗、状态效果与附魔 | 41 种效果、48 种药水、51 种伤害类型、43 种附魔 | 3–6 人月 | 属性修饰器与附魔效果组件 |
| 红石与命令 | 59 条游戏规则、94 个命令、63 种参数类型、61 种游戏事件 | 4–8 人月 | 红石更新顺序与命令解析器 |
| 网络与多人 | 264 个协议包；登录、配置、游戏阶段；服务器运维协议 | 5–10 人月 | 协议适配、加密、压缩、Realms 兼容边界 |
| 界面与辅助功能 | 数十个界面；旁白；键盘导航；输入法；本地化 | 4–8 人月 | 无障碍与本地化工作量大 |
| 渲染与 RHI | 3 个图形后端（Vulkan、OpenGL、OpenGL ES）；地形、OIT、雾、后处理、天空遮挡、区块网格 | 8–16 人月 | 移动端 GLES 降级路径与着色器适配是主要风险 |
| 音频 | 2049 声音事件；环境音、唱片机播放列表、字幕 | 2–4 人月 | 需要原创音频资产（不计入上述工程量） |
| 世界存档与格式兼容 | Anvil 区域文件、NBT、26.1 布局、数据修复 | 3–6 人月 | 兼容导入原版存档需要大量测试 |
| Mod 加载器与 API | 数据驱动注册、事件、资源加载、跨平台打包 | 4–8 人月 | Mod-first 的核心竞争力，需要稳定 API 契约 |
| **合计（不含资产制作）** |  | **约 63–122 人月** | 视团队规模、复用程度与移动端目标而波动 |

### 7.2 架构影响要点

1. **数据驱动优先**：26.4.1 中 97 个注册表、大量标签与数据组件、可数据化的方块音效、发射器行为、硫磺立方体原型、村民交易、时间线等，都要求引擎把“内容定义”放在数据层，避免硬编码。Mod-first 设计应当把注册表、数据包与资源包作为一级抽象，并且为每个数据格式提供版本与校验。
2. **协议版本适配层**：目标协议 779 与更早协议 775–778 的结构差异（登录选项协商、组件式子谓词、世界存储变化）要求网络层具有按协议版本分派的编解码器；不要将协议逻辑与游戏逻辑耦合。
3. **确定性与存档兼容**：26.1 世界存储重构、26.3 与 26.4 的字段类型变化（酿造与熔炼时间字段、告示牌点击事件、生物群系天气修复）说明数据修复（datafix）机制是必需的；世界生成与交易需要使用可复现的随机序列。
4. **渲染抽象层（RHI）**：Vulkan 1.2 为原版默认要求，26.4 去除了动态渲染与推送描述符的硬性依赖；但是移动端更可能使用 OpenGL ES 3.2。渲染层需要支持：
   - 地形顶点数据压缩与纹理缓冲（texel buffer）读取，或者提供等价的高带宽路径；
   - 反向深度缓冲（26.2 起）；
   - 地形绘制使用 MultiDrawIndirect（26.3 起，移动端需要扩展检测或者回退）；
   - 子通道/深度分箱 OIT（26.4 的 Improved Transparency）；
   - Improved Fog 与天空遮挡（`visual/has_sky_occluder`）；
   - 后处理效果（`/posteffect`、资源包后处理定义）；
   - 纹理过滤（RGSS、各向异性）与图形预设（Fast、Fancy、Fabulous、Custom）。
5. **输入与窗口**：SDL3 是原版 26.3 起的输入与窗口后端，支持 Wayland、无边框全屏、键盘物理扫描码与键码分离、IME。采用 SDL3 可以贴近原版行为，同时需要为移动端封装触摸与手柄。
6. **音频与旁白**：旁白与字幕是可访问性基石；音频事件数量大，但可以按分类流式加载。音乐与唱片必须使用原创曲目，不能使用原版音频。
7. **移动端约束**：Java 25 在 Android/iOS 上的运行时可行性、OpenGL ES 3.2 的能力、内存与发热、触控 UI 均无原版参照，需要在项目早期通过技术验证确定路线【未验证】。

### 7.3 性能与内存基线（事实参考）

- 客户端资源索引 36 约 485 MB（5404 个对象，其中 5231 个音频对象），客户端与服务端 jar 分别约 42.6 MB 与 64.2 MB；实际运行时内存主要受纹理图集、区块网格、实体与区块数据影响。
- 方块状态 37840 个，注册表 97 个，声音事件 2049 个，粒子类型 128 个：这些数量级要求注册表与状态表使用紧凑整数 ID 与缓存友好的数据结构。
- 游戏逻辑固定 20 TPS；渲染帧率与模拟刻解耦是跨平台目标的基础。

---

## 8. 原创实现与许可边界

### 8.1 可以作为事实规格使用的内容

- 官方版本号、发布时间、协议版本、数据版本、包格式版本、Java 要求、资源索引号、jar 校验值等元数据。
- 公开的行为规则、数值范围、生成条件、配方关系、效果持续时间、界面交互流程、协议字段与包名称、命令语法与参数类型、数据格式与注册表结构。
- 简短的事实性标识符（例如 `minecraft:frostbite`、`minecraft:freezing`、`minecraft:ice_caves`、`minecraft:sulfur_cube_archetype/cold`）与简短功能名称，用于互操作与数据包兼容。
- 计数统计与结构化的对齐矩阵。

### 8.2 必须原创的内容

- 全部源代码（客户端、服务端、渲染器、网络协议实现、工具链、Mod 加载器），即使参考了公开行为描述，也必须独立编写。
- 全部美术资产：纹理、模型、图标、界面元素、字体（除非使用合法开源字体）、粒子、着色器（可以依据公开的数学与渲染需求重新编写着色器，但是不得复制原版着色器源码）。
- 全部音频资产：音乐、唱片曲目（包括“Flurry”“Bounce”等曲目）、音效、环境音、旁白语音数据。
- 全部文本内容：语言文件、物品与方块名称（除必要的兼容性标识符外）、提示文本、进度名称与描述、死亡消息、教程文本；不得复制原版的本地化文本。
- 游戏名称、标志、品牌标识与宣传素材（见 8.4 节）。

### 8.3 隔离要求与禁止事项

- 不得将从官方 jar 提取的代码、资源文件、数据包 JSON、语言文件、贴图、模型、声音、音乐或者字体提交到仓库；本文档所依赖的 `.work/` 提取物必须保持忽略状态（`.gitignore` 已包含 `.work/`）。
- 不得反编译或者反混淆 Mojang 代码；如需确认行为，应当通过官方发布说明、官方数据报告（`--reports`）、游戏内实测或者公开社区文档进行黑盒验证。
- 不得直接复制原版数据包（配方、战利品表、世界生成 JSON、标签、进度等）到项目中；实现方应当根据规格自行设计并编写等价数据文件，或者要求用户自行提供合法来源的数据包与资源包。
- 不得使用原版的声音事件映射文件、着色器源码、字体文件或者翻译文件。
- 如果实现中需要兼容原版数据包与资源包格式，只能实现格式解析器与公开的字段语义，不能随项目分发原版内容。

### 8.4 标识符与商标注意事项

- “Minecraft”“Mojang”“Microsoft”等名称与标志属于其各自权利人；项目名称、图标与宣传不得暗示与 Mojang 或者 Microsoft 的官方关联。
- 数据包兼容所需的命名空间 ID（例如 `minecraft:` 前缀的标识符）属于接口性的短名称，可以作为互操作事实使用，但是应当注意不要以原版内容合集的形式大规模复制其数据文件。
- 官方美术、音乐与文本的版权归属 Mojang/Microsoft 或者其创作者（例如唱片曲目作者）；任何“Flurry”“Bounce”“Lava Chicken”等曲目只能作为功能规格中的曲目名称引用，不能复制其音频。

---

## 9. 未验证事项与开放问题

以下条目在公开资料中无法确认或者存在不确定性，实施前必须通过实测、进一步查证或者独立设计决策解决：

1. **Freezing 效果伤害数值的单位与精确结算**：维基写作“1.5HP × 0.75”与“7.5HP × 3.75”，其中倍率记法与生命值单位换算需要实测确认；伤害间隔 40 刻与 140 刻起效来自维基，官方发布说明只描述“逐渐变慢并最终造成伤害”。【未验证】
2. **冰洞生成的具体分布参数与阈值**：官方发布说明只描述“生成于较冷生物群系下方且概率较低”；具体生物群系列表、Y 层范围、噪声参数与冰洞之间的过渡权重需要从 26.4.1 世界生成数据与实测中确认（本文档只核验了 `ice_caves` 生物群系文件与特征列表）。【未验证：完整生成分布】
3. **冰洞背景音乐指向 `music.overworld.sulfur_caves`**：26.4.1 生物群系 JSON 中的该字段值已经核验，但是否为有意配置或者临时配置无法确认。【未验证：设计意图】
4. **Frostbite 的精确转化时间与部分战斗数值**：细雪中 22 秒、水下 30 秒、幼年霜咬鸡骑士概率、25% 手持冰球概率、近战与远程伤害范围来自维基；官方发布说明没有给出这些数值，需要实测确认。【未验证】
5. **霜咬的队长变体与增援机制**：维基信息框列出队长生命值 48–120 与增援生成，但官方发布说明未提及；需要实测确认是否沿用僵尸类增援规则。【未验证】
6. **冰洞中流浪者与霜咬的具体生成规则与权重**：本文档引用了 26.4.1 生物群系 JSON 中的生成权重，但是怪物的完整生成条件（光照、天空可访问性、Y 层、结构覆盖）需要进一步核对数据包与实测。【未验证：完整生成条件】
7. **26.4 新增方块的完整数值**：硬度、爆炸抗性、活塞行为、可燃性、判定箱、具体掉落表、精准采集与工具等级规则、附魔适用性等未在发布说明中完整给出，需要按 26.4.1 官方数据包字段核对，并通过独立开发方式录入等价数值。【未验证：完整方块属性表】
8. **新方块与物品的完整配方列表**：发布说明只列出集合级配方关系；配方数量与精确摆放需要核对 26.4.1 数据包（本文档已经核验冰冻相关 7 个酿造配方）。【未验证：完整配方表】
9. **“Prefer DXGI Present”的内部实现与兼容范围**：官方仅说明为 Windows 专属、实验性、默认关闭以及可能带来的输入法/VRR/Alt+Tab 改进；具体 DXGI 交换链配置、支持的硬件范围与降级行为未公开。【未验证】
10. **Improved Fog 与 OIT 的精确屏幕空间算法与参数**：发布说明描述行为与着色器名称，但没有给出完整公式与采样参数；实现方需要独立设计视觉等价方案。【未验证：精确算法】
11. **26.4 网络协议的完整包字段**：`packets.json` 提供了包名称与协议 ID，但是包内字段布局（特别是登录选项协商、`mod_list` 负载、`intention` 解析与加密密钥建立流程）需要结合公开协议文档与实测确认；官方没有发布 26.4 协议规范的完整文本。【未验证：逐字段布局】
12. **Realms 服务端行为与容量限制**：Realms 是闭源服务；26.4.1 只说明允许上传大于 5 GB 的世界并修复重置问题，服务端接口与限制需要独立设计或者通过公开客户端接口观察。【未验证】
13. **26.1.1 与 26.1.2、26.1.6–1.21.8 的完整热修复清单**：本文档对 26.1.1（MC-307140）、26.1.2（旁观者攻击漏洞、界面调整）、1.21.10（7 项）与 1.21.8（8 项）进行了归纳；1.21.7 与 1.21.8 的其他细节未逐项列举。【未验证：完整修复列表】
14. **26.2 与 26.3 的完整技术数据**：本文档按系统归纳了主要变更，但是两版本的数据包新增字段（例如 26.3 的槽位源、谓词、配方、玩家交易生成、环境属性数值等）没有逐字段展开；实施时应当查阅对应版本完整发布说明或者实测。【未验证：完整字段表】
15. **`27.1` 与 The Sift 等未来内容**：维基导航栏提及 27.1、The Sift、Throwing Disc 等未来或者计划内容，均未在 26.4.1 中实现，官方也没有发布；不得将其视为目标版本需求。【未验证】
16. **移动端 Java 25 运行时与平台适配**：原版 Java Edition 没有官方移动端；OpenGL ES 3.2 与 Vulkan 移动端能力、触控交互规范、性能预算均没有官方参照。【未验证】
17. **旁白与语音合成**：原版旁白使用操作系统或者内置语音引擎；具体引擎、语言支持与延迟行为没有公开规范，需要独立实现或者集成平台 TTS。【未验证】
18. **服务器运维协议的 3.1.0 完整方法集合**：26.3 引入 3.1.0 并添加世界升级通知；完整方法列表应当从 `json-rpc-api-schema.json` 报告核对（本文档未逐方法展开）。【未验证：完整方法表】

---

## 10. 参考来源汇总

1. Mojang 官方版本清单：`https://piston-meta.mojang.com/mc/game/version_manifest_v2.json`
2. Minecraft: Java Edition 26.4.1 版本元数据与发布说明：
   - `https://piston-meta.mojang.com/v1/packages/2e78ccd27d8b41f8450ba452a9d47689ee544578/26.4.1.json`
   - `https://www.minecraft.net/en-us/article/minecraft-java-edition-26-4-1`
3. Minecraft: Java Edition 26.4（Deep Freeze）发布说明：`https://www.minecraft.net/en-us/article/minecraft-java-edition-26-4`
4. Minecraft: Java Edition 26.3（Wilderness Bound）发布说明：`https://www.minecraft.net/en-us/article/minecraft-java-edition-26-3`
5. Minecraft: Java Edition 26.2（Chaos Cubed）发布说明：`https://www.minecraft.net/en-us/article/minecraft-java-edition-26-2`
6. Minecraft: Java Edition 26.1（Tiny Takeover）发布说明：`https://www.minecraft.net/en-us/article/minecraft-java-edition-26-1`
7. Minecraft: Java Edition 1.21.11（Mounts of Mayhem）发布说明：`https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-11`
8. Minecraft: Java Edition 1.21.10 发布说明：`https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-10`
9. Minecraft: Java Edition 1.21.9（The Copper Age）发布说明：`https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-9`
10. Minecraft: Java Edition 1.21.8、1.21.7、1.21.6 发布说明：`https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-8`、`.../1-21-7`、`.../1-21-6`
11. Minecraft Wiki 条目：`Java_Edition_26.4.1`、`Java_Edition_26.4`、`Deep_Freeze`、`Java_Edition_26.3`、`Java_Edition_26.2`、`Java_Edition_26.1`、`Java_Edition_26.1.1`、`Java_Edition_26.1.2`、`Java_Edition_1.21.11`、`Java_Edition_1.21.10`、`Java_Edition_1.21.9`、`Java_Edition_1.21.8`、`Java_Edition_1.21.7`、`Java_Edition_1.21.6`、`Freezing`、`Frostbite`
12. 官方 26.4.1 服务端 jar 数据生成器报告（`--reports`）：`registries.json`、`blocks.json`、`commands.json`、`packets.json`、`datapack.json`、`loot_context_requirements.json`、`minecraft/components/item/`
13. 官方资源索引 36：`https://piston-meta.mojang.com/v1/packages/0ce67b61b37acccf33b9851b92095c2b8343f9a9/36.json`
