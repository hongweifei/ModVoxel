# ModVoxel 内容主题目录与归属规则

本文档是 ModVoxel **完整主题目录、内容分层与归属规则**的唯一来源。当前目标游戏版本为 **Minecraft Java Edition 26.4.1**；内容注册计数、路径匹配覆盖率与逐家族对齐指标见 [`content-parity-26.4.1.md`](content-parity-26.4.1.md)，官方版本事实与实现边界见 [`vanilla-26.4.1.md`](vanilla-26.4.1.md)，模块与 profile 集成架构见 [`architecture.md`](architecture.md)。

当前仓库包含 **23 个内容包**：CORE `mods:base`（`status: partial`）、LIBRARY `mods:kit`（`status: complete`）与 21 个 THEME 内容家族包（全部 `status: partial`：`color`、`copper`、`wood`、`stone`、`deepslate`、`tuff`、`dripstone`、`nether_stone`、`sandstone`、`ocean_blocks`、`end_blocks`、`amethyst`、`sculk`、`earth`、`minerals`、`equipment`、`farming`、`flora`、`workstations`、`biomes`、`deepfreeze`）。这 21 个 THEME 包是当前**内容家族迁移工作集**，全部标记为 `partial`，不构成 26.4.1 完整主题集合；`content/targets/26.4.1.json` 的 `status` 为 `migration`。完整主题目录按三层维度组织，见第 3 节；当前工作集的逐包核对、归属计数与剩余缺口见第 3.5 节。

---

## 1. 口径与分层维度

### 1.1 三层维度

内容组织分为三个相互独立、通过显式依赖协作的维度：

| 层级 | 类别值 | 说明 | 典型对象 |
| --- | --- | --- | --- |
| 核心/共享层 | `core`、`library` | 核心基础内容、公共注册基线、共享字典、共享能力与内容创作库。 | `mods:base`、`mods:kit`、注册表、标签词汇、资源/存档/网络/渲染契约 |
| 内容层 | `content-family`、`gameplay-theme` | 内容层包含两类不同粒度：**跨版本内容家族**按稳定材料/对象家族组织；**更新/玩法主题**按玩家可感知的完整更新体验组织。两者是不同 category，不互相替代。 | 内容家族：`color`、`wood`、`copper`、`stone`、`earth`、`minerals`、`equipment`；更新/玩法主题：`ocean`、`nether`、`deep_freeze`、`tricky_trials` |
| 系统主题层 | `system-theme` | 跨更新复用的完整玩法机制与平台能力；拥有自己的注册类型、行为契约、数据结构和验收标准。 | `redstone`、`brewing_enchanting`、`trading`、`structures`、`advancements`、`mobs_entities`、`vehicles_riding`、`commands_rules` |

层级关系：

- `core` 与 `library` 是全部内容包的基础；`library` 只提供共享代码与数据辅助，不注册主题内容。
- `content-family` 与 `gameplay-theme` 是内容分发单位，统一以内容包形式声明 `contentScopes`、`requires`、`libraries` 与 `originUpdates`。
- `system-theme` 可以是独立内容包，或者由核心提供契约、由主题包提供内容数据；完整系统主题具有独立分发与验收资格。
- 更新主题可以依赖内容家族与系统主题；内容家族不反向依赖某个更新主题。共享词汇与公共契约放在 `core` 或 `library`，不在多个主题重复复制。

### 1.2 核心与共享层边界

- **`core`（当前模块 `mods:base`，包 ID `modvoxel.base`）**
  - 核心 starter：`air`、`water`、`lava`、`stick`、`string`、基础自检实体/效果/音效/方块实体、默认 `meadow` 群系、默认 starter 维度与流体交互。
  - 公共注册契约：`Registries`、类型化 `Registry`、`RegistryKey`、标签键与共享标签词汇（如 `planks`、`sticks`、`logs`、`slabs`、`stairs`、`walls` 等）。
  - 共享字典与能力：配方、战利品、进度、标签、声音、粒子、菜单、状态效果、附魔、伤害类型、结构模板、规则、命令、流体、维度、资源管理、存储与网络等类型或系统契约。
  - 官方路径注册基线：未完成主题的官方标识符保留在核心基线占位表中；占位条目的 `themeOwner` 为空，标记 `placeholder`，不计入任何完整主题。
- **`library`（当前模块 `mods:kit`，包 ID `modvoxel.kit`）**
  - 共享内容创作库：内容目录、ID 解析、形状/碰撞模板、TSV 表解析、注册辅助、标签收集、数据目录与测试辅助。
  - 不提供 `modvoxel.mod.json`，不注册主题内容，不进入 `ModLoader` 模组源列表；以独立语义化版本记录版本，供所有内容包作为 `libraries` 依赖。
- **共享字典与能力清单**
  - 当前 API 已建模的注册类型：`block`、`item`、`entity_type`、`mob_effect`、`sound_event`、`block_entity_type`、`recipe`、`loot_table`、`biome`、`dimension`、`enchantment`、`particle`、`menu`、`fluid`。
  - 目标目录需要覆盖、部分尚待注册或系统化的类型：`advancement`、`structure`、`structure_template`、`damage_type`、`game_rule`、`command`、`tag`、`jukebox_song`、`sulfur_cube_archetype` 等扩展字典。当前 `deepfreeze` 已定义 `jukebox_song` 与 `sulfur_cube_archetype` 注册类型；`tag` 通过标签服务绑定；`damage_type` 目前只在玩法层有 `DamageKind`/`DamageSource`，尚未进入完整注册表；第三波已提供原创进度、16 条游戏规则、28 条命令、药水与附魔/酿造运行时，但尚未按官方路径建立完整扩展注册字典，结构与结构模板仍待建模。
  - 共享字典的具体条目按第 4 节归属规则由对应主题或核心占位持有；共享字典类型本身不属于任何一个内容主题。

### 1.3 更新来源、内容家族与更新主题

- **版本更新来源**记录内容首次出现、扩展或重做的官方版本；使用 `originUpdates` 多值字段，支持实验版本与正式版本并列、拆分版本并列、后续扩展版本累积。
- **内容家族**是跨版本持续扩展的稳定对象集合。家族成员保持统一结构、配方、标签与资源规则；更新可以扩展家族成员。
- **更新/玩法主题**是面向玩家的完整更新体验，包含更新机制、进度、实体、结构、配方与跨系统协作。更新主题与内容家族分属不同 `category`，更新主题通过 `requires` 依赖其使用的家族与系统主题。
- **完整主题**要求在其声明边界内完成注册、数据、资源、行为、测试与归属审计；更新来源存在不自动产生一个主题包，也不要求每个版本建立独立主题包。

### 1.4 实现状态定义

本文档中的“当前实现状态”以仓库当前 Java 源码、资源数据表与测试文件的实际存在内容为依据，不把候选模块或核心占位视为完整主题：

| 状态 | 判定规则 |
| --- | --- |
| **完整** | 主题声明的全部内容范围、对应注册类型、数据表、行为、测试与依赖闭包已经闭合，并通过归属审计；可以作为完整主题进入正式目标 profile。 |
| **部分实现** | 已有主题模块或迁移代码，覆盖了声明的部分内容；范围内仍有缺失成员、机制、注册类型、测试或跨系统依赖，不能作为完整主题交付。 |
| **仅占位** | 只有核心注册基线的占位标识符/默认属性，没有独立主题包或完整数据与行为；`themeOwner` 为空。 |
| **未实现** | 没有对应内容模块、注册条目或可用行为；该主题仅作为目录与缺口记录存在。 |

本文档状态是迁移审计的目录依据；发布判定仍须结合 [`content-parity-26.4.1.md`](content-parity-26.4.1.md) 的计数、路径、资源校验与构建测试门禁。

### 1.5 当前迁移工作集约束

- 当前 `content/targets/26.4.1.json` 的 `status` 为 `migration`，列有 1 个 CORE、1 个 LIBRARY 与 21 个 THEME 包，共 23 个包 pin；`content/packs/*.json` 共 23 个清单，其中 `base` 为 `partial`、`kit` 为 `complete`、21 个内容家族包全部为 `partial`；可加载模组描述符 22 个（`base` + 21 主题），`kit` 无描述符。
- `migration` 目标按实现规则必须选择全部非 `placeholder` 主题包并排除 `placeholder` 主题；主题清单同时声明 `status`（`complete` / `partial` / `placeholder`），`complete` 目标仅允许选择 `complete` 主题并必须选择全部 `complete` 主题。当前 21 个 `partial` 主题因此属于迁移工作集。
- `content/ownership/26.4.1.tsv` 当前包含 2997 条官方路径归属：block 1311、item 1686；其中主题归属 2398 条（block 1153、item 1245），核心占位 599 条（block 158、item 441，owner 为 `modvoxel.base`）。`verifyThemeOwnership`、`verifyContentPacks`、`verifyVersionMetadata` 与运行期 `ContentProfile`/`ContentOwnership` 校验均已接入。
- 未完成主题不创建空壳包；`partial` 主题处于迁移工作集，`placeholder` 主题不进入迁移 profile；未来 `complete` profile 仅选择 `complete` 主题。

---

## 2. 主时间线与更新关系

### 2.1 Java Edition 1.0.0–26.4.1 时间线

日期均为正式版发布日期（UTC）。主要来源：1.0.0–1.21.11 以 Minecraft Wiki 版本页面 Infobox/正文与版本历史为主；2025–2026 年版本以仓库 [`vanilla-26.4.1.md`](vanilla-26.4.1.md) 汇总的官方发布说明、版本清单、服务端数据生成器报告与 Minecraft Wiki 交叉核对。各版本核验说明见第 2.3 节与第 6 节。

| 版本 | 官方名称 / 性质 | 发布日期 | 核心内容与更新来源 |
| --- | --- | --- | --- |
| **1.0.0** | **Adventure Update (Part 2)**；首个正式版 | 2011-11-18 | 完成 Adventure Update：末地与末影龙/末地传送门、酿造台与药水、附魔台/附魔、极限模式、蘑菇群系与哞菇、雪傀儡、烈焰人与岩浆怪。 |
| 1.1 | 无官方主题名 | 2012-01-12 | 刷怪蛋、多语言、Superflat 世界类型、沙滩；快照发布方式。 |
| 1.2.1 | 无官方主题名 | 2012-03-01 | 丛林群系与丛林木；豹猫/猫、铁傀儡、僵尸围城；红石灯、火焰弹、附魔之瓶、錾制石砖。 |
| 1.3.1 | 无官方主题名 | 2012-08-01 | 绿宝石与村民交易、冒险模式、沙漠神殿/丛林神殿、末影箱、绊线、书与笔/成书；内置服务端。 |
| 1.4.2 | **Pretty Scary Update** | 2012-10-25 | 凋灵/凋灵骷髅、女巫/女巫小屋、蝙蝠、僵尸村民；信标、铁砧、命令方块、物品展示框、花盆、圆石墙、胡萝卜/马铃薯/南瓜派、夜视/隐身药水、生物头颅。 |
| 1.4.6 | 无官方主题名（Pretty Scary 周期补充） | 2012-12-20 | 烟花、附魔书、荆棘附魔。 |
| 1.5 | **Redstone Update** | 2013-03-13 | 漏斗、投掷器、比较器、阳光探测器、陷阱箱、测重压力板、红石块、激活铁轨、漏斗/TNT 矿车；石英与下界砖变体；计分板与资源包格式。 |
| 1.6.1 | **Horse Update** | 2013-07-01 | 马/驴/骡与马铠、拴绳、命名牌、干草块、地毯、硬化黏土/染色陶瓦、煤炭块；资源包与命令扩展。 |
| 1.7.2 | **The Update that Changed the World** | 2013-10-25 | 地形与群系大扩展（热带草原、黑森林、恶地等）；金合欢/深色橡木、红沙、染色玻璃/玻璃板、新花、钓鱼/鱼类系统、放大化世界。 |
| 1.8 | **Bountiful Update** | 2014-09-02 | 海底神殿、守卫者/远古守卫者、海晶石/海晶灯、海绵生存获取；花岗岩/闪长岩/安山岩、红砂岩、黏液块、旗帜、盔甲架、兔子/羊肉、铁活板门、木系建筑扩展；屏障/世界边界/旁观者模式。 |
| 1.9 | **Combat Update** | 2016-02-29 | 战斗重做（攻击冷却、双持、盾牌）；末地外岛、紫颂植物/果实、末地城/末地船、潜影贝、鞘翅、末地折跃门、紫珀、末影龙重生战；滞留药水/药箭、经验修补/冰霜行者、雪屋、甜菜根。 |
| 1.10 | **Frostburn Update** | 2016-06-08 | 北极熊、流浪者、尸壳；化石/骨块、岩浆块、下界疣块、红色下界砖；结构方块。 |
| 1.11 | **Exploration Update** | 2016-11-14 | 林地府邸、卫道士/唤魔者/恼鬼、不死图腾、制图师/探索者地图、潜影盒、羊驼、侦测器；鞘翅烟花加速。 |
| 1.12 | **World of Color Update** | 2017-06-07 | 混凝土/混凝土粉末、带釉陶瓦、彩色床与十六色家族扩展；鹦鹉、幻术师；进度系统、配方书、函数与命令扩展。 |
| 1.13 | **Update Aquatic** | 2018-07-18 | 海洋生态重做：珊瑚、海带/海草、海泡菜、海龟、海豚、鱼群/溺尸/幻翼、三叉戟、潮涌核心、埋藏宝藏/沉船/海底废墟、蓝冰；游泳与含水方块；数据包与标签体系。 |
| 1.14 | **Village & Pillage**（同步 Texture Update） | 2019-04-23 | 村庄按群系重做、掠夺者/袭击/劫掠兽/流浪商人/行商羊驼、狐狸/熊猫/猫变种、甜浆果/营火/灯笼/脚手架；烟熏炉、高炉、制图台、制箭台、织布机、堆肥桶、木桶、砂轮、切石机、钟、讲台；竹子/竹林与纹理更新。 |
| 1.15 | **Buzzy Bees** | 2019-12-10 | 蜜蜂、蜂巢/蜂箱、蜂蜜瓶/蜂蜜块/蜜脾块、蜂蜜与黏液块粘性机制及蜂相关交互。 |
| 1.16 | **Nether Update** | 2020-06-23 | 下界大修：绯红/诡异森林、灵魂沙峡谷、玄武岩三角洲；猪灵/疣猪兽/僵尸疣猪兽/炽足兽；下界合金装备与远古残骸；重生锚、黑石、玄武岩、灵魂土、绯红/诡异木、堡垒遗迹/废弃传送门、标靶、磁石、灵魂疾行。 |
| 1.17 | **Caves & Cliffs: Part I** | 2021-06-08 | 紫水晶洞、铜矿与铜块/避雷针、深板岩及变体、凝灰岩、滴水石、发光浆果/苔藓/杜鹃/繁茂洞穴；美西螈、发光鱿鱼、山羊；细雪、蜡烛、遮光玻璃、望远镜。 |
| 1.18 | **Caves & Cliffs: Part II** | 2021-11-30 | 主世界生成大修：世界高度扩展至 -64–320，更大洞穴与山脉、含水层、噪声洞穴；草甸、雪林、积雪山坡、尖峭/冰封/裸岩山峰、繁茂洞穴/滴水石洞穴等群系；Caves & Cliffs 主题跨两个正式版完成。 |
| 1.19 | **The Wild Update** | 2022-06-07 | 深暗之域/远古城市、幽匿家族、监守者；红树林沼泽/红树木/泥巴/泥砖、青蛙/蝌蚪/蛙明灯、悦灵；箱船、回响碎片/唱片碎片 5/山羊角/追溯指针、强化深板岩。 |
| 1.20 | **Trails & Tales** | 2023-06-07 | 考古系统（刷子、可疑沙/砂砾、陶片、饰纹陶罐）、嗅探兽、骆驼；樱花林/樱花木、竹木/竹马赛克/竹筏/悬挂告示牌；盔甲纹饰/锻造模板、校准幽匿感测体、猪灵头。 |
| 1.20.3 | **Bats and Pots**（后来追溯命名） | 2023-12-05 | 饰纹陶罐存储与漏斗/比较器交互；`/tick` 命令；盾牌/蝙蝠调整；聊天组件序列化等技术与 QoL；包含 1.21 实验开关。 |
| 1.20.5 | **Armored Paws** | 2024-04-23 | 犰狳、犰狳鳞甲、狼铠、狼变种；物品数据组件存储重做；更新 1.21 实验（沼泽骷髅、宝库、旋风棒、风弹、重锤、不祥事件等），构成试炼主题的实验前置节点。 |
| 1.21 | **Tricky Trials** | 2024-06-13 | 试炼密室、试炼刷怪笼、宝库、不祥事件/钥匙；旋风、风弹、重锤/沉重核心；合成器、铜灯/铜格栅/铜门/铜活板门、凝灰岩砖家族、沼泽骷髅；新药水效果/附魔（渗浆/盘丝/寄生/蓄风、破甲/致密/风爆）与 20 幅画。 |
| 1.21.2 | **Bundles of Bravery** | 2024-10-22 | 收纳袋、更多旗帜图案、物品稀有度重排；实验性加入 Winter Drop（苍白花园、嘎枝）与更多数据组件。 |
| 1.21.4 | **The Garden Awakens** | 2024-12-03 | 苍白花园、苍白橡木、树脂及树脂砖、嘎枝/嘎枝之心、闭眼/睁眼眼眸花、苍白苔藓/垂苔；完成 Winter Drop 主题。 |
| 1.21.5 | **Spring to Life** | 2025-03-25 | 鸡/牛/猪变种与新刷怪蛋纹理、棕/蓝蛋；落叶、野花、灌木、萤火虫灌木、仙人掌花、矮/高枯草；丛林/沼泽探索者地图与五种村庄地图开始物品化；测试方块与 Bedrock 对齐内容。 |
| 1.21.6 | **Chase the Skies** | 2025-06-17 | 快乐恶魂/干燥恶魂方块、染色挽具、定位条、可合成鞍、`Tears` 唱片与新音乐、环境雾；1.21.7 新增 `Lava Chicken` 唱片与 Dennis 画作，1.21.8 修复问题。 |
| 1.21.9 | **The Copper Age** | 2025-09-30 | 铜制工具/盔甲与铜马铠、铜傀儡及铜傀儡雕像、铜箱/铜火把/铜灯笼/铜链/铜栏杆等铜装饰；货架（12 木变体）、假人、末地天空闪烁、调试界面与运维/技术改动；1.21.10 修复。 |
| 1.21.11 | **Mounts of Mayhem** | 2025-12-09 | 鹦鹉螺/僵尸鹦鹉螺、5 种鹦鹉螺盔甲、7 种长矛与 `Lunge` 附魔、干枯者、骆驼尸壳、僵尸马自然生成/僵尸骑手、下界合金马铠、`Breath of the Nautilus` 状态效果。 |
| 26.1 | **Tiny Takeover** | 2026-03-24 | 幼年生物模型/纹理与动画重制；金蒲公英、可合成命名牌、村民交易调整、深板岩/圆石切石机扩展、猫/猪/牛/鸡音效变体；世界存储格式重构、Java 25 等技术基线；26.1.1/26.1.2 修复。 |
| 26.2 | **Chaos Cubed** | 2026-06-16 | 硫磺洞穴/硫磺泉、硫磺/朱砂建筑家族、硫磺立方体与 13 个原型、强效硫磺/间歇泉、硫磺尖刺、`Bounce` 唱片、朋友列表、实验性 Vulkan。 |
| 26.3 | **Wilderness Bound** | 2026-09-15 | 斑驳森林、杨木（红/橙/黄三叶色）、红色灌木、货架蘑菇、废弃营地（18 个生物群系变体）；16 色坐垫、稻草床、16 色羊毛/混凝土台阶楼梯；探索者地图完成统一物品化/重命名并新增 8 种营地地图与 4 种埋藏结构地图。 |
| 26.4 | **Deep Freeze** | 2026-12-08 | 冰洞与冰裂缝；25 个新方块/28 个新物品：脆冰、冰晶、冰锥、浮冰砖、雪砖、方解石建筑家族、錾制灵魂页岩；霜咬、冰球、冰冻效果/药水/粒子；`Flurry` 唱片与唱片机播放列表、`cold` 硫磺原型。 |
| 26.4.1 | 热修复（无独立主题名） | 2026-12-17 | Realms 支持大于 5 GB 世界上传、状态效果后 FOV 上限 135、缺陷修复；无新增方块/物品 ID；与 26.4 服务端不兼容。 |

### 2.2 更新关系与重构重组案例

更新在内容目录中按主题与内容家族关系组织；以下关系决定归属与迁移方式：

1. **拆分更新：Caves & Cliffs 1.17 / 1.18** — 1.17 Part I 引入深板岩、凝灰岩、滴水石、紫水晶、铜、美西螈、山羊、细雪等；1.18 Part II 完成世界高度、洞穴/山脉与群系生成。内容家族按材料归属（`deepslate`、`tuff`、`dripstone`、`amethyst`、`copper` 等），`caves_and_cliffs` 玩法主题以多值 `originUpdates: ["1.17", "1.18"]` 记录两个来源，避免拆成两个不完整主题。
2. **实验前置与正式完成：1.20.3/1.20.5 实验 → 1.21 Tricky Trials** — 1.20.5 更新 1.21 实验内容；1.21 正式加入试炼密室、宝库、旋风、重锤等。`tricky_trials` 主题以多值来源记录实验与正式版本；未完成前不因实验快照存在就建立空壳包。
3. **预览与正式完成：1.21.2 Winter Drop 实验 → 1.21.4 Pale Garden** — 1.21.2 实验性加入苍白花园与嘎枝，1.21.4 正式完成；`pale_garden` 主题来源记录两个版本，作为单一完整主题验收。
4. **分步物品化：1.21.5 → 26.3 探索者地图** — 1.21.5 开始将丛林、沼泽探索者地图与五种村庄地图转为独立物品；26.3 完成全部探索者地图物品化、统一重命名，并新增废弃营地地图与四种埋藏结构地图。地图物品与发现机制归 `archaeology_and_exploration` 主题统一持有，废弃营地结构与变体归 `wilderness_bound` 主题；地图条目只归属一次，`originUpdates` 同时记录 1.21.5 与 26.3。
5. **旧材料新变体：26.4 Deep Freeze** — 26.4 新增 25 个方块与 28 个物品，同时为方解石、浮冰、雪等既有材料增加建筑变体；`deep_freeze` 主题覆盖完整的冰/雪/方解石/灵魂页岩等 26.4 冷主题范围，来源元数据同时记录既有材料的首次引入版本与 26.4 变体来源。主题存量规模大于官方新增数量，统计时分别记录存量与增量。
6. **铜三阶段：1.17 → 1.21 → 1.21.9** — 1.17 铜矿、粗铜、铜锭/粒、氧化/打蜡方块与避雷针；1.21 铜灯、铜格栅、铜门、铜活板门；1.21.9 铜链、铜栏杆、铜工具/盔甲、铜马铠、铜傀儡/铜傀儡雕像、铜箱/铜火把/铜灯笼、假人与货架。铜材料与装饰方块（含铜箱/铜火把/铜灯笼/铜傀儡雕像）归 `copper` 内容家族，铜工具/盔甲/马铠归 `equipment` 内容家族，货架归 `wood` 内容家族；铜傀儡行为、铜箱/火把/灯笼交互、假人与装备/雕像完整玩法归 `copper_age` 玩法主题。各条目只登记一次。
7. **跨版本家族：木材与颜色** — 木材家族从 1.2.1 丛林木扩展到 1.13 去皮木、1.16 绯红/诡异木、1.19 红树、1.20 樱花/竹木、1.21.4 苍白橡木、1.21.9 货架、26.3 杨木共 13 族；颜色家族从 1.6 染色陶瓦/地毯扩展到 1.12 混凝土/带釉陶瓦/彩色床、1.14 颜色建筑、1.17 蜡烛、26.3 羊毛与混凝土台阶/楼梯及 16 色坐垫。家族成员在全族归属规则下统一管理，`originUpdates` 多值记录各版本扩展。
8. **更新内部再拆分：26.3 Wilderness Bound** — 杨木木族进入 `wood` 家族，16 色羊毛/混凝土台阶楼梯等进入 `color` 家族，斑驳森林/废弃营地/探索者地图/坐垫/稻草床等更新玩法进入 `wilderness_bound` 主题；一个更新可以同时扩展多个内容家族并建立独立玩法主题，不按版本整块复制。
9. **26.4.1 热修复** — 26.4.1 无新增方块/物品 ID，归属与 profile 沿用 26.4 目标内容，不建立 `26.4.1` 独立主题包；版本差异记录在目标版本与来源元数据中。

### 2.3 时间线核验说明

- **1.0.0**：Minecraft Wiki Infobox 主题名称为 `Adventure Update`，正文明确其为 Part 2；首个正式版完成 Adventure Update 后半部分。
- **1.1、1.2.1、1.3.1**：Minecraft Wiki Infobox 没有官方主题名，按版本号记录。
- **1.4.6**：无独立命名更新，加入烟花、附魔书与荆棘附魔，归入 Pretty Scary 周期补充。
- **1.20.3 / 1.20.5**：Minecraft Wiki 将两者记为 game drops；`Bats and Pots` 为后来追溯命名，`Armored Paws` 为正式名称。1.20.3 已包含 1.21 实验开关，1.20.5 更新 1.21 实验内容。
- **1.21.2 → 1.21.4**：1.21.2 实验性加入 Winter Drop，1.21.4 正式完成；按单一玩法主题记录两个来源版本。
- **1.21.5 → 26.3 地图**：1.21.5 将丛林、沼泽探索者地图与五种村庄地图转为独立物品；26.3 完成全部探索者地图物品化、统一重命名与新增营地/埋藏结构地图。
- **1.21.11**：官方发布说明列有下界合金马铠，可在锻造台用钻石马铠升级获得。
- **26.3 废弃营地**：官方发布说明与 26.4.1 数据包中 `worldgen/structure/abandoned_camp_*` 共 **18** 个结构文件/生物群系变体。
- **26.4.1**：发布日期 2026-12-17、协议 779、数据版本 5141；为 Deep Freeze 热修复版本，无新增方块/物品 ID。
- **点版本**：1.21.7、1.21.8、1.21.10、26.1.1、26.1.2 为热修复或小幅内容补充，来源并入所属版本与主题说明。
- **27.x**：尚未发布；当前只记录未来新增 profile 与主题包的扩展规则。

---

## 3. 完整主题目录

### 3.1 核心与共享层表

| 主题 / 包 ID | 类别 | 边界与职责 | 主要更新来源 | 当前实现状态与依据 | 缺口与依赖 |
| --- | --- | --- | --- | --- | --- |
| `base` / `modvoxel.base` | `core` | 核心 starter、公共注册契约、共享标签词汇、共享字典基线、官方路径 Parity 占位基线；不拆出 parity 主题模块。 | 1.0 基础世界与公共基线，以及各版本中尚未迁入主题的官方路径条目。 | **部分实现（`partial`）**：starter、`Registries`、事件、资源与流体等已存在；`content/ownership/26.4.1.tsv` 中 base 占位 599 条（block 158、item 441，owner `modvoxel.base`）；`modvoxel.base:data/parity/*.tsv` 保存未迁移占位表（blocks 155、items 433、block_entities 26、entities 160、effects 40、enchantments 43、menus 11、particles 127、sounds 2049 行）；43 个官方附魔保留 base 共享占位，`equipment` 另有自定义 `sure_grip`。 | 未建包玩法/系统主题的官方路径仍由 base 占位；占位条目随主题完整迁移继续清零。 |
| `kit` / `modvoxel.kit` | `library` | 共享内容创作工具包：目录、ID、形状/碰撞、TSV 解析、注册辅助、标签绑定与数据加载工具；不注册内容。 | 跨版本共享代码库，不记录版本内容。 | **完整（`complete`）**：`modules/mods/kit` 14 个 Java 类，含目录、形状、迁移与表解析辅助；无 `modvoxel.mod.json`。 | 保持无内容注册；所有内容包通过 `libraries` 依赖。 |
| 共享字典与能力 | 核心/共享契约 | 配方、战利品、进度、标签、声音、粒子、菜单、状态效果、附魔、伤害类型、结构模板、规则、命令、流体、维度、资源管理、存储与网络等基础能力与共享词汇。 | 跨版本公共契约。 | **部分实现**：注册/标签/配方/战利品/流体/维度/资源/存储/网络、经验/附魔/酿造/效果、原创进度/16 条规则/28 条命令运行时已有实现；`advancements`、`structures`、`damage_type` 的官方数据注册与完整扩展字典仍待补齐。 | 类型与字典规则见第 4.2 节；不得由多个主题重复定义。 |

### 3.2 跨版本内容家族目录（`content-family`）

| 主题 | 类别 | 玩家边界 | 主要更新来源（`originUpdates` 多值） | 当前实现状态与依据 | 缺口与依赖 |
| --- | --- | --- | --- | --- | --- |
| `color` | `content-family` | 16 色染色、建筑与装饰家族：羊毛、地毯、混凝土/粉末、未染色与 16 色陶瓦、带釉陶瓦、染色玻璃/板、蜡烛、旗帜/墙旗、床、潜影盒、16 种染料，以及 26.3 的羊毛/混凝土台阶楼梯、坐垫等颜色成员。 | 1.6、1.7、1.11、1.12、1.14、1.17、26.3 | **部分实现（`partial`）**：`mods:color` 归属 294 方块 / 278 物品（572 条），覆盖 16 色、17 个形状模板、染料/染色配方与标签（含羊毛/混凝土台阶楼梯与坐垫）。 | 依赖 `base`、`earth`、`workstations`；完整主题验收及床/旗帜/潜影盒等交互与未建系统主题协作待完成。 |
| `wood` | `content-family` | 13 个木材家族：橡木、云杉、白桦、丛林、金合欢、深色橡木、红树、樱花、苍白橡木、绯红、诡异、竹、杨木；包含原木/菌柄、去皮材、木板、楼梯/台阶、栅栏/门/告示牌、货架、树叶/树苗/菌类/根/菌岩及其配方、战利品与标签。 | 1.2.1、1.7、1.13、1.14、1.16、1.19、1.20、1.21.4、1.21.9、26.3 | **部分实现（`partial`）**：`mods:wood` 归属 270 方块 / 243 物品（513 条），覆盖 13 族方块/告示牌/货架/树叶种苗与配方标签。 | 依赖 `base`；船/运输船等载具物品与骑乘行为归 `vehicles_riding` 系统主题，完整主题验收待完成。 |
| `copper` | `content-family` | 铜材料与氧化/打蜡建筑装饰家族：铜矿/深层铜矿、粗铜与铜锭/铜粒、铜块、切制铜及台阶楼梯、錾制铜、铜格栅、铜灯、铜门/活板门、铜链/铜栏杆、避雷针，以及铜箱/铜火把/铜灯笼/铜傀儡雕像等铜材料装饰成员。 | 1.17、1.21、1.21.9 | **部分实现（`partial`）**：`mods:copper` 归属 99 方块 / 102 物品（201 条），覆盖矿/锭/粒、4 氧化阶段与打蜡、切制/格栅/灯/门/活板门/链/栏杆/避雷针及配方标签。 | 依赖 `base`、`stone`；铜箱/铜火把/铜灯笼/铜傀儡雕像等官方路径保留在 base 占位，铜工具/盔甲/马铠由 `equipment` 承接，完整 Copper Age 玩法归 `copper_age`。 |
| `stone` | `content-family` | 基础石材与砌体家族：石头、圆石/苔石、花岗岩/闪长岩/安山岩、平滑/砖/裂纹/錾制变体、红砖块与砖台阶/楼梯/墙、按钮/压力板等。 | 1.0、1.8、1.14 | **部分实现（`partial`）**：`mods:stone` 归属 50 方块 / 50 物品（100 条），覆盖石头/圆石/花岗岩/闪长岩/安山岩、砖石系列与配方标签。 | 依赖 `base`、`earth`；受侵染/部分特殊变体保留 base 占位；深板岩、凝灰岩、滴水石、下界石、砂岩、海晶石、末地石、紫水晶等按统一子族规则归属。 |
| `deepslate` | `content-family` | 深板岩与子族：深板岩、圆石深板岩、抛光深板岩、深板岩砖/瓦及其台阶/楼梯/墙、裂纹/錾制变体。 | 1.17 | **部分实现（`partial`）**：`mods:deepslate` 归属 20 方块 / 20 物品（40 条），覆盖深板岩、4 组子族、裂纹/錾制与配方标签。 | 依赖 `base`；强化/受侵染等跨主题条目保留 base 占位；石质子族拆分采用统一规则。 |
| `tuff` | `content-family` | 凝灰岩、抛光凝灰岩、凝灰岩砖及錾制变体，台阶/楼梯/墙与配方标签。 | 1.17、1.21 | **部分实现（`partial`）**：`mods:tuff` 归属 14 方块 / 14 物品（28 条），14 个方块路径及配方/标签与 `blocks.tsv` 一致；全族与跨系统验收待完成。 | 依赖 `base`；凝灰岩洞/试炼密室生成与玩法归 `caves_and_cliffs`/`tricky_trials`。 |
| `dripstone` | `content-family` | 滴水石块与滴水石锥方块族及互转配方。 | 1.17、26.2（数据命名重组） | **部分实现（`partial`）**：`mods:dripstone` 归属 2 方块 / 2 物品（4 条），覆盖 `dripstone_block`、`pointed_dripstone` 及配方标签。 | 依赖 `base`；滴落、生长、坠落与洞穴生成行为归 `caves_and_cliffs`；与 `deepfreeze` 冰锥/方解石边界分离。 |
| `nether_stone` | `content-family` | 下界岩石与下界合金材料：黑石、玄武岩、黑曜石、下界合金块/锭，黑石/玄武岩建筑变体及配方标签。 | 1.10、1.16 | **部分实现（`partial`）**：`mods:nether_stone` 归属 46 方块 / 47 物品（93 条），覆盖黑石/抛光黑石/黑石砖、玄武岩三态、黑曜石、下界合金材料。 | 依赖 `base`、`minerals`；下界岩、下界砖、灵魂沙/土等官方路径保留 base 占位；完整下界玩法与堡垒结构归 `nether`。 |
| `sandstone` | `content-family` | 砂岩与红砂岩家族：砂岩、红砂岩、切制/平滑/錾制、台阶/楼梯/墙及配方标签。 | 1.8、1.14 | **部分实现（`partial`）**：`mods:sandstone` 归属 20 方块 / 20 物品（40 条），以 `sandstone_families.tsv` 驱动两种材料及全部形状/配方标签。 | 依赖 `base`；`sand`/`red_sand` 由 `earth` 提供；沙漠结构玩法归更新主题；完整主题验收待完成。 |
| `ocean_blocks` | `content-family` | 海洋建筑方块：海晶石、海晶石砖、暗海晶石及台阶/楼梯/墙、海绵/湿海绵、海晶灯与配方标签。 | 1.8、1.13 | **部分实现（`partial`）**：`mods:ocean_blocks` 归属 13 方块 / 15 物品（28 条），覆盖海晶石/海绵/海晶灯与配方标签。 | 依赖 `base`；完整海洋玩法（生物、结构、装备）归 `ocean`；珊瑚与海洋植物由 `flora` 承接。 |
| `end_blocks` | `content-family` | 末地建筑方块：末地石/末地石砖、紫珀系列、末地烛、末地传送门框架等。 | 1.0、1.9、1.13 | **部分实现（`partial`）**：`mods:end_blocks` 归属 16 方块 / 16 物品（32 条），覆盖末地石、末地砖、紫珀、末地烛、传送门框架等末地建筑方块。 | 依赖 `base`；末地维度/Boss/末地城/鞘翅等完整玩法归 `end`；末地植物归 `flora`。 |
| `amethyst` | `content-family` | 紫水晶方块、母岩、芽、簇、碎片与遮光玻璃及配方标签。 | 1.17 | **部分实现（`partial`）**：`mods:amethyst` 归属 7 方块 / 8 物品（15 条），覆盖紫水晶方块/母岩/芽/簇、碎片与遮光玻璃配方标签。 | 依赖 `base`、`color`；紫水晶洞生成与洞穴主题玩法归 `caves_and_cliffs`；全族与跨系统验收待完成。 |
| `sculk` | `content-family` | 幽匿方块家族：幽匿块、脉络、催发体、感测体、尖啸体、校准感测体及菌床/深暗相关方块。 | 1.19、1.20 | **部分实现（`partial`）**：`mods:sculk` 归属 7 方块 / 10 物品（17 条），覆盖幽匿方块与标签。 | 依赖 `base`；幽匿传播/感测/尖啸机制、监守者与深暗之域归 `wilderness_and_sculk`；校准感测体关联 `tricky_trials`。 |
| `earth` | `content-family` | 土壤与地表沉积：泥土、草地、沙/红沙、砂砾、黏土、泥巴/泥坯/泥砖、耕地、苔藓等。 | 1.0、1.7、1.19、1.21 | **部分实现（`partial`）**：`mods:earth` 归属 19 方块 / 20 物品（39 条），覆盖土壤/沉积/泥砖方块、配方与标签。 | 依赖 `base`；可疑沙/砂砾与红树泥根等考古/荒野扩展按主题边界处理；`stone`、`farming`、`flora` 依赖；完整主题验收待完成。 |
| `minerals` | `content-family` | 非铜矿物与资源链：煤/铁/金/钻石/红石/青金石/绿宝石矿与深层变体、粗矿/锭/宝石、矿物块、烹饪与矿脉生成。 | 1.0、1.3.1、1.5、1.8、1.16、1.17 | **部分实现（`partial`）**：`mods:minerals` 归属 27 方块 / 42 物品（69 条），覆盖 7 组主世界矿、材料、矿物块、熔炼与矿脉特征。 | 依赖 `base`、`wood`、`stone`；下界矿/石英、远古残骸等官方路径保留 base 占位或归下界主题；完整矿物链与矿脉/依赖审计待完成。 |
| `flora` | `content-family` | 野生植物、花卉、蘑菇、水生植物、珊瑚、藤蔓、仙人掌、甘蔗、洞穴植物与支撑行为。 | 1.7、1.13、1.14、1.17、1.19、1.20、1.21.5、26.3 | **部分实现（`partial`）**：`mods:flora` 归属 156 方块 / 100 物品（256 条），覆盖花卉、草/蕨、蘑菇、水生植物、珊瑚、攀援/沙漠植物与洞穴植物。 | 依赖 `base`、`biomes`、`color`、`minerals`；海洋/洞穴/荒野主题玩法协作与完整主题验收待完成。 |
| `farming` | `content-family` | 农业、作物、食物与烹饪：小麦/胡萝卜/马铃薯/甜菜根等作物、甜浆果、南瓜/西瓜、蛋糕、食物与熔炼/烹饪配方、作物生长。 | 1.0、1.4.2、1.8、1.9、1.14、1.15、1.19 | **部分实现（`partial`）**：`mods:farming` 归属 15 方块 / 57 物品（72 条），覆盖作物/食物/烹饪内容。 | 依赖 `base`、`earth`、`flora`、`equipment`、`minerals`；完整作物/食物/烹饪交互、动物与交易系统归 `mobs_entities`/`trading`；完整主题验收待完成。 |
| `equipment` | `content-family` | 工具、武器、盔甲与装备：木/石/铁/金/钻石/下界合金/铜工具与盔甲、皮革/锁链、盾牌、弓/箭、剪刀、打火石、钓鱼竿、马铠等骑乘装备、装备配方/标签与装备附魔定义。 | 1.0、1.9、1.16、1.21.9、1.21.11 | **部分实现（`partial`）**：`mods:equipment` 归属 126 物品（工具/武器/盔甲/基础装备与装备附魔内容；另有 1 个自定义附魔 `sure_grip`）。 | 依赖 `base`、`wood`、`stone`、`minerals`、`copper`、`nether_stone`；附魔运行时归 `brewing_enchanting`；载具/骑乘归 `vehicles_riding`；`copper_age`/`mounts_of_mayhem` 依赖本家族。 |
| `workstations` | `content-family` | 工作站、容器、照明与实用方块：工作台、炉类、切石机、锻造/制箭/制图/织布台、铁砧、砂轮、堆肥桶、木桶、箱子、营火、灯笼、梯子、铁栏杆、目标/黏液/蜂蜜方块等。 | 1.0、1.14、1.20 | **部分实现（`partial`）**：`mods:workstations` 归属 46 方块 / 41 物品（87 条），覆盖工作站/容器/照明/功能方块、炼药锅方块实体与配方标签。 | 依赖 `base`、`stone`、`wood`、`minerals`、`nether_stone`；附魔/酿造/红石运行时、炼药锅交互与服务端菜单/交易已实现，完整动画/历史记录仍待补齐；颜色变体归 `color`。 |
| `biomes` | `content-family` | 生物群系与世界生成规则：官方主世界群系定义、温度/湿度/地表/树种/色彩参数、确定性气候 `BiomeSource` 与世界生成特征协作。 | 1.0、1.7、1.13、1.16、1.17、1.18、1.19、1.20、1.21.4、26.2、26.3 | **部分实现（`partial`）**：最终注册表共 69 个生物群系；`mods:biomes` 提供主世界群系数据、气候群系源、下界/末地专用群系源与地形生成器，`deepfreeze` 提供 `cold_peaks`/`ice_caves`，`base` 提供 starter 默认群系。 | 依赖 `base`、`wood`、`earth`、`stone`、`sandstone`、`deepslate`、`dripstone`、`nether_stone`、`end_blocks`、`color`、`deepfreeze`；原创进度/结构已提供运行时与 13 个结构模板，但完整官方群系进度/结构玩法与主题验收待完成。 |

### 3.3 更新/玩法主题目录（`gameplay-theme`）

| 主题 | 类别 | 玩家边界 | 主要更新来源（`originUpdates` 多值） | 当前实现状态与依据 | 缺口与依赖 |
| --- | --- | --- | --- | --- | --- |
| `ocean` | `gameplay-theme` | 海洋生态与探索：海洋生物、海底神殿/沉船/海底废墟/埋藏宝藏、潮涌核心、三叉戟、海洋装备与海洋玩法。 | 1.8、1.13、1.21.11（相关海洋扩展） | **部分实现**：`ocean_blocks`（28 条）与 `flora` 珊瑚/海洋植物已迁移；海洋生物、结构、装备与海洋群系玩法未建。 | 依赖 `ocean_blocks`、`flora`、`equipment`、`biomes`、`structures`、`mobs_entities`、`vehicles_riding`。 |
| `nether` | `gameplay-theme` | 下界玩法：下界群系、堡垒遗迹/废弃传送门、猪灵/疣猪兽/炽足兽、交易、下界合金与重生锚等。 | 1.0、1.10、1.16 | **部分实现**：`nether_stone`（93 条）、`wood` 下界木族与 `minerals` 部分内容已迁移；`mods:biomes` 已有下界群系源、熔岩海/顶棚/群系地形与下界要塞/堡垒残骸原创结构，`mods:base` 已提供村民/流浪商人交易运行时，猪灵交易与下界专属实体行为仍待补齐。 | 依赖 `nether_stone`、`wood`、`minerals`、`equipment`、`brewing_enchanting`、`trading`、`structures`、`mobs_entities`。 |
| `end` | `gameplay-theme` | 末地玩法：末地维度、末影龙、末地城/末地船、潜影贝、鞘翅、末地折跃门、紫颂植物与末地建筑。 | 1.0、1.9、1.13 | **部分实现**：`end_blocks`（32 条，含末地石/末地砖/紫珀/末地烛/传送门框架）已迁移；`mods:biomes` 已有末地主岛/外岛/黑曜石柱/返回传送门/紫颂植物与末地城/末地船原创结构，末影龙 Boss 与鞘翅未建。 | 依赖 `end_blocks`、`flora`、`equipment`、`structures`、`mobs_entities`、`commands_rules`。 |
| `village_and_pillage` | `gameplay-theme` | 村庄与掠夺玩法：村庄结构、村民职业与交易、袭击、掠夺者/劫掠兽、流浪商人/行商羊驼与工作站交互。 | 1.14、1.19（相关） | **部分实现**：`workstations`（87 条）已迁移工作站/容器等方块；`mods:base` 注册 13 职业工作站村民与流浪商人，提供确定性报价/补货/经验/声望/疲劳/交易执行、幼体繁殖与波次袭击运行时，桌面与 Android 已接入实体目标交易界面；完整村庄聚落结构与掠夺者变体仍待补齐。 | 依赖 `workstations`、`farming`、`trading`、`structures`、`mobs_entities`、`advancements`。 |
| `wilderness_and_sculk` | `gameplay-theme` | 荒野与幽匿玩法：深暗之域/远古城市、幽匿机制/监守者、红树林沼泽、青蛙/蝌蚪/悦灵与箱船等 1.19 玩法。 | 1.19 | **部分实现**：`sculk`（17 条）与 `flora`/`wood` 红树相关条目已迁移；幽匿行为、监守者、深暗之域、红树林生态与结构未建。 | 依赖 `sculk`、`flora`、`wood`、`earth`、`equipment`、`structures`、`mobs_entities`、`advancements`。 |
| `archaeology_and_exploration` | `gameplay-theme` | 考古与探索：刷子、可疑沙/砂砾、陶片、饰纹陶罐、嗅探兽、制图师/探索者地图、村庄地图、废弃营地/埋藏结构地图、藏宝图与发现机制。 | 1.11、1.20、1.21.5、26.3 | **仅占位**：只有核心 Parity 基线与部分地图/方块占位；考古交互、陶片/陶罐、嗅探兽与完整地图物品链未迁移。 | 依赖 `flora`、`earth`、`structures`、`mobs_entities`、`advancements`；全部地图物品归本主题，`wilderness_bound` 负责营地结构本体。 |
| `tricky_trials` | `gameplay-theme` | 试炼：试炼密室/试炼刷怪笼/宝库/不祥事件与钥匙、旋风/风弹/重锤、铜灯/铜格栅/铜门/活板门、凝灰岩砖、沼泽骷髅与试炼附魔。 | 1.20.3（实验）、1.20.5（实验）、1.21 | **部分实现**：`copper` 有铜灯/格栅/门/活板门，`tuff` 有凝灰岩砖，`sculk` 有校准感测体；附魔/酿造共享运行时已实现，但试炼密室、宝库、旋风/风弹/重锤与不祥事件、部分试炼专属附魔行为未实现。 | 依赖 `copper`、`tuff`、`sculk`、`equipment`、`brewing_enchanting`、`structures`、`mobs_entities`、`advancements`。 |
| `pale_garden` | `gameplay-theme` | 苍白花园：苍白花园群系、苍白橡木、树脂/树脂砖、嘎枝/嘎枝之心、眼眸花、苍白苔藓/垂苔与相关玩法。 | 1.21.2（实验）、1.21.4 | **部分实现**：`wood` 苍白橡木与 `biomes` 苍白花园条目已迁移；嘎枝、树脂、眼眸花等完整主题玩法与交互未建。 | 依赖 `wood`、`flora`、`biomes`、`mobs_entities`、`advancements`。 |
| `chaos_cubed` | `gameplay-theme` | Chaos Cubed：硫磺洞穴/硫磺泉、硫磺与朱砂建筑家族、硫磺立方体与 13 个原型、间歇泉/硫磺尖刺、`Bounce` 唱片、朋友列表与实验性 Vulkan。 | 26.2 | **仅占位**：`deepfreeze` 仅有 `cold` 原型扩展；硫磺洞穴、硫磺方块/立方体、间歇泉与完整版本玩法未迁移；Vulkan 属平台能力。 | 依赖 `deepfreeze`（cold 原型边界）、`structures`、`mobs_entities`、`biomes`、`audio`/核心平台能力。 |
| `wilderness_bound` | `gameplay-theme` | Wilderness Bound：斑驳森林、杨木生态、红色灌木、货架蘑菇、废弃营地（18 变体）、16 色坐垫、稻草床与 16 色羊毛/混凝土台阶楼梯；地图物品与发现机制由 `archaeology_and_exploration` 持有。 | 26.3（杨木/颜色成员在 1.21.9/26.3 家族扩展中另记来源） | **部分实现**：`wood` 杨木、`color` 羊毛/混凝土台阶楼梯与坐垫、`flora`/`biomes` 相关条目已迁移；废弃营地、稻草床、斑驳森林完整生成与交互、地图物品链未建。 | 依赖 `wood`、`color`、`flora`、`biomes`、`archaeology_and_exploration`、`structures`、`advancements`。 |
| `deep_freeze` | `gameplay-theme` | Deep Freeze：冰洞/冰裂缝、25 个新方块与相关物品、冰/雪/方解石/灵魂页岩家族、霜咬与冰球、冰冻效果/药水、`Flurry` 唱片与唱片机播放列表、`cold` 硫磺原型、冰洞群系与冰冻特征。 | 1.17（方解石/冰材料来源）、1.20（雪/冰族来源）、1.21、1.21.9、26.4 | **部分实现（`mods:deepfreeze` 为 partial）**：已有冰/雪/方解石/灵魂页岩等冷主题内容、霜咬/冰球、冻结、唱片机播放列表、`cold` 原型、`cold_peaks`/`ice_caves` 与冰柱/冰裂缝特征；共享酿造/药水/进度运行时已接入，但冰柱伤害、光照融化与完整跨系统行为仍待补齐。 | 依赖 `biomes`（群系选择器协作）、`stone`、`flora`、`audio`、`brewing_enchanting`、`advancements`；与 `chaos_cubed` 共享原型规则但主题独立。 |
| `copper_age` | `gameplay-theme` | Copper Age：1.21.9 铜傀儡实体与行为、铜傀儡雕像变换、铜箱/铜火把/铜灯笼交互、假人、铜装备/货架与既有铜家族的完整玩法；方块/物品本体分别归 `copper`/`equipment`/`wood`。 | 1.17、1.21、1.21.9 | **部分实现**：`copper` 铜材料/氧化/链/栏杆、`equipment` 铜工具/盔甲/马铠、`wood` 货架等条目已迁移；铜傀儡行为、铜箱/火把/灯笼/雕像交互、假人等完整玩法未建。 | 依赖 `copper`、`equipment`、`wood`、`workstations`、`mobs_entities`、`vehicles_riding`、`commands_rules`。 |
| `mounts_of_mayhem` | `gameplay-theme` | Mounts of Mayhem：鹦鹉螺/僵尸鹦鹉螺、5 种鹦鹉螺盔甲、7 种长矛与 `Lunge`、干枯者、骆驼尸壳、僵尸马生成/骑手、下界合金马铠与鹦鹉螺之息。 | 1.21.11 | **仅占位**：核心 Parity 表中有相关实体/物品占位；完整生物、骑乘、长矛与附魔行为未迁移。 | 依赖 `equipment`（长矛/马铠/盔甲条目）、`vehicles_riding`、`mobs_entities`、`brewing_enchanting`、`biomes`。 |
| `chase_the_skies` | `gameplay-theme` | Chase the Skies：快乐恶魂/干燥恶魂、染色挽具、定位条、可合成鞍、新音乐/唱片与环境雾。 | 1.21.6、1.21.7、1.21.8 | **仅占位**：核心基线有相关实体/物品占位；生物、挽具/骑乘、音乐与 UI 定位条未迁移。 | 依赖 `mobs_entities`、`vehicles_riding`、`audio`、核心 UI/网络能力。 |
| `armored_paws` | `gameplay-theme` | Armored Paws：犰狳、犰狳鳞甲、狼铠、狼变种与相关刷怪/交互。 | 1.20.5 | **仅占位**：仅有核心实体/物品占位；完整生物、装备与行为未迁移。 | 依赖 `mobs_entities`、`equipment`、`biomes`、`advancements`。 |
| `buzzy_bees` | `gameplay-theme` | Buzzy Bees：蜜蜂、蜂巢/蜂箱、蜂蜜瓶/蜂蜜块/蜜脾块、授粉与粘性交互。 | 1.15 | **部分实现**：`workstations` 有蜂蜜块方块，其余内容仍为占位；蜜蜂/蜂巢实体、授粉、繁殖与交互未迁移。 | 依赖 `workstations`、`mobs_entities`、`flora`、`advancements`。 |
| `caves_and_cliffs` | `gameplay-theme` | Caves & Cliffs：1.17/1.18 洞穴与山地生成、繁茂/滴水石洞穴、紫水晶洞、深板岩/凝灰岩/滴水石/铜/细雪/美西螈/山羊/发光鱿鱼与望远镜等。 | 1.17、1.18 | **部分实现**：`deepslate`、`tuff`、`dripstone`、`amethyst`、`copper`、`earth`、`flora` 有部分家族/内容；洞穴/山地世界生成、繁茂洞穴特性、实体与细雪/望远镜等未实现。 | 依赖上述内容家族、`biomes`、`mobs_entities`、`equipment`、`advancements`。 |
| `trails_and_tales` | `gameplay-theme` | Trails & Tales：考古系统、嗅探兽、骆驼、樱花木/竹木、盔甲纹饰/锻造模板、校准幽匿感测体、猪灵头与相关进度。 | 1.20 | **部分实现**：`wood` 有竹木/樱花木木族，`sculk` 有校准感测体，`farming`/`flora` 有少量作物/植物；考古、嗅探兽、骆驼、盔甲纹饰与完整进度未迁移。 | 依赖 `wood`、`sculk`、`farming`、`flora`、`archaeology_and_exploration`、`equipment`、`mobs_entities`、`structures`、`advancements`。 |
| `bundles_of_bravery` | `gameplay-theme` | Bundles of Bravery：收纳袋、更多旗帜图案、物品稀有度与相关 UI/物品行为。 | 1.21.2 | **仅占位**：核心基线保留物品占位，收纳袋存储与 UI 行为未迁移。 | 依赖核心物品/容器/UI/网络能力；不建立空壳包。 |
| `spring_to_life` | `gameplay-theme` | Spring to Life：鸡/牛/猪变种、落叶/野花/灌木/萤火虫灌木/仙人掌花/枯草、1.21.5 探索者地图物品化起步与测试方块。 | 1.21.5 | **仅占位**：核心基线有相关方块/物品占位；新植物/动物变种与地图物品化未完整迁移，探索者地图在 26.3 完成。 | 依赖 `flora`、`farming`、`earth`、`archaeology_and_exploration`、`wilderness_bound`；地图归属见 2.2。 |
| `tiny_takeover` | `gameplay-theme` | Tiny Takeover：幼年生物外观/动画重制、金蒲公英、可合成命名牌、村民交易调整、切石机扩展与音效变体；Java 25/存储重构等技术基线由平台与共享系统处理。 | 26.1 | **未实现**：内容主题没有对应模块；平台/技术基线按共享系统演进，幼年生物/物品/交易内容未迁移。 | 依赖 `mobs_entities`、`flora`、`trading`、`equipment` 与核心平台/存储能力。 |
| `bats_and_pots` | `gameplay-theme` | Bats and Pots：饰纹陶罐存储/比较器交互、`/tick` 命令、盾牌/蝙蝠调整与聊天组件序列化。 | 1.20.3 | **仅占位**：核心基线有陶罐等占位；陶罐交互与命令运行时未迁移，聊天组件属共享/网络能力。 | 依赖 `archaeology_and_exploration`、`commands_rules`、核心网络/存档能力；不单独建立空壳包。 |

### 3.4 系统主题目录（`system-theme`）

| 主题 | 类别 | 玩家边界与能力 | 主要更新来源（`originUpdates` 多值） | 当前实现状态与依据 | 缺口与依赖 |
| --- | --- | --- | --- | --- | --- |
| `redstone` | `system-theme` | 红石粉、活塞/粘性活塞、侦测器、比较器/中继器、漏斗、投掷器/发射器、合成器、红石块、压力板/按钮/绊线/感应与红石逻辑、矿车/轨道。 | 1.5、1.13、1.14、1.19、1.21 | **部分实现（无独立主题包）**：引擎 `RedstoneEngine` 已实现线路传播/充能、去重队列、计划刻、常见红石元件及服务端权威同步；部分动画/交互界面与官方数据行为仍待补齐。 | 依赖 `workstations`、`mobs_entities`、`vehicles_riding`、引擎方块刻系统；不从内容家族中取走功能性方块归属。 |
| `brewing_enchanting` | `system-theme` | 酿造台/酿造配方与燃料、药水/喷溅/滞留药水、附魔台/铁砧/砂轮/附魔效果与物品附魔运行时。 | 1.0、1.4.2、1.9、1.11、1.13、1.19、1.21 | **部分实现（无独立主题包）**：引擎已接入 48 个药水定义、29 种效果、44 个附魔、经验消耗、附魔台/铁砧/砂轮/锻造与 400 tick 酿造台，并完成 `MVPL` v6 持久化与网络同步，炼药锅交互已实现；剩余边界为部分弓/三叉戟/重锤专属附魔与随机铁砧重铸。 | 依赖 `workstations`、`equipment`、`farming`、`mobs_entities`；物品附魔定义归装备/系统边界。 |
| `trading` | `system-theme` | 村民职业/等级/交易表、交易组、流浪商人、猪灵交易与村庄/袭击经济交互。 | 1.3.1、1.14、1.16 | **部分实现（无独立主题包）**：引擎与 `mods:base` 已提供 13 职业工作站村民、流浪商人、确定性报价/补货/经验/声望/疲劳/交易执行、袭击运行时以及 `MVPL` v6 与协议 v2 同步，桌面/Android 已接入实体目标交易界面；猪灵交易、行商羊驼与完整村庄经济仍待补齐。 | 依赖 `village_and_pillage`、`nether`、`mobs_entities`、`structures`、`commands_rules`。 |
| `structures` | `system-theme` | 结构类型、结构集、结构池、模板、放置与单结构/拼图生成、结构方块与战利品挂接。 | 1.10、1.11、1.13、1.14、1.16、1.19、1.21、26.4 | **部分实现（无独立主题包）**：引擎 `StructureTemplate`/`StructurePlacement`/`StructureGenerator` 与 `mods:biomes` 的 13 个原创结构模板/15 个宝箱战利品表已存在（含下界要塞、堡垒残骸、末地城/末地船、海底神殿、沙漠/丛林神庙、废弃传送门与主世界基础结构）；官方结构注册表/结构集/模板管线仍为空，`content-parity` 结构覆盖率为零。 | 依赖世界生成管线、`biomes` 与各玩法主题；结构类型/模板由本系统统一持有，具体更新结构内容可按唯一归属依赖本系统。 |
| `advancements` | `system-theme` | 进度树、触发条件、展示、奖励、统计与进度文件。 | 1.12、各版本内容进度 | **部分实现（无独立主题包）**：`AdvancementManager`/`PlayerProgress` 与 7 条基础原创进度 `modvoxel.base:data/advancements.tsv` 已实现，支持父进度门控、奖励、`MVPL` v6 持久化与网络同步；官方进度覆盖仍为 0/1919，部分专属触发钩子与完整官方进度仍待补齐。 | 依赖 `commands_rules`、各内容主题触发点与网络同步。 |
| `mobs_entities` | `system-theme` | 通用实体/生物模型、AI 目标、寻路、刷怪、战斗/伤害、碰撞、物品/经验掉落与实体变种。 | 1.0 起各版本 | **部分实现**：引擎已有实体、物理/AI/战斗/伤害、经验球/状态效果与 `ParityMobRuntime`/`BaseMobRuntime` 共享行为；核心基线 160 个实体路径、`deepfreeze` 有霜咬/冰球；15 个基础物种已接入自然生成/AI/繁殖，完整官方生物名录与专用 AI 未实现。 | 依赖 `biomes`、`worldgen`、各内容主题、`advancements`、`structures`；伤害类型规则见第 4.2 节。 |
| `vehicles_riding` | `system-theme` | 船/箱船/竹筏、矿车、轨道、马/驴/骡/骆驼/鹦鹉螺等载具实体与骑乘行为、鞍/挽具/盔甲使用；船/矿车物品本体按材料家族或更新主题归属。 | 1.5、1.6、1.9、1.10、1.11、1.13、1.20、1.21.6、1.21.11 | **部分实现（无独立主题包）**：引擎提供 `Entity` 座位/乘客 API、`BoatEntity`（普通/箱子船）、`MinecartEntity`（普通/箱子/漏斗等）、`MountEntity` 与骑乘控制、实体交互、协议 v2 同步及 `MVXW` v4 持久化；完整铁轨物理、部分载具变体与挽具/盔甲细节仍待补齐。 | 依赖 `mobs_entities`、`equipment`、`workstations`、`chase_the_skies`、`mounts_of_mayhem`；船/矿车物品与 `wood`/`minerals` 协作。 |
| `commands_rules` | `system-theme` | 命令树/命令方块/函数/数据包命令、游戏规则、世界边界、计分板、队伍、Boss 条与命令反馈。 | 1.4.2、1.5、1.8、1.12、1.13、1.14、1.20.3、1.21 | **部分实现（无独立主题包）**：已实现 `CommandDispatcher`/28 条服务端命令与 18 条本地命令、权限 0–4/别名/补全、访问控制列表、16 条类型化游戏规则与 `MVXW` v4/`MVPL` v6 持久化及网络同步；官方 59 条规则/94 条根命令、命令方块/函数/数据包、计分板/队伍/Boss 条待补齐。 | 依赖核心 API、网络同步、存档与各内容主题；`commands_rules` 完整后供 `administrative`/进度/结构等依赖。 |

### 3.5 当前迁移工作集（21 个内容家族包）

下表记录最终迁移后的 21 个内容家族包：全部为 `content-family`、`status: partial`，属于当前 21 包迁移工作集；归属计数来自 `content/ownership/26.4.1.tsv`，范围与 `originUpdates` 来自 `content/packs/*.json`。这些包不构成 26.4 完整主题集合。

| 包 / 模块 | 类别 | 状态 | 迁移范围（`contentScopes`）与归属计数 | `originUpdates` | 剩余缺口 / 依赖 |
| --- | --- | --- | --- | --- | --- |
| `modvoxel.color` / `mods:color` | `content-family` | `partial` | color、dye、16 色家族（羊毛/地毯/混凝土/陶瓦/玻璃/蜡烛/旗帜/床/潜影盒）、羊毛与混凝土台阶/楼梯、cushion；block 294 / item 278（572） | 1.6、1.7、1.11、1.12、1.14、1.17、26.3 | 完整主题验收、床/旗帜/潜影盒等跨系统交互；依赖 base、earth、workstations |
| `modvoxel.copper` / `mods:copper` | `content-family` | `partial` | copper、oxidation、waxed、copper_decoration、lightning_rod；block 99 / item 102（201） | 1.17、1.21、1.21.9 | 铜箱/铜火把/铜灯笼/铜傀儡雕像等官方路径由 base 占位；Copper Age 完整玩法归 `copper_age`；依赖 base、stone |
| `modvoxel.wood` / `mods:wood` | `content-family` | `partial` | 13 个木材家族、overworld/nether wood、bamboo、poplar、shelf、leaves、sapling；block 270 / item 243（513） | 1.2.1、1.7、1.13、1.14、1.16、1.19、1.20、1.21.4、1.21.9、26.3 | 船/运输船等载具物品与骑乘行为归 `vehicles_riding` 系统主题；依赖 base |
| `modvoxel.stone` / `mods:stone` | `content-family` | `partial` | stone、cobblestone、granite、diorite、andesite、stone_bricks、bricks；block 50 / item 50（100） | 1.0、1.8、1.14 | 受侵染及部分特殊变体保留 base 占位；完整石质家族验收；依赖 base、earth |
| `modvoxel.deepslate` / `mods:deepslate` | `content-family` | `partial` | deepslate、cobbled/polished deepslate、deepslate bricks/tiles；block 20 / item 20（40） | 1.17 | 强化/受侵染等跨主题条目保留 base 占位；依赖 base |
| `modvoxel.tuff` / `mods:tuff` | `content-family` | `partial` | tuff、polished_tuff、tuff_bricks；block 14 / item 14（28） | 1.17、1.21 | 凝灰岩洞/试炼密室生成与玩法归 caves_and_cliffs/tricky_trials；依赖 base |
| `modvoxel.dripstone` / `mods:dripstone` | `content-family` | `partial` | dripstone、pointed_dripstone；block 2 / item 2（4） | 1.17、26.2 | 滴落/生长/坠落/洞穴生成行为归 caves_and_cliffs；依赖 base |
| `modvoxel.nether_stone` / `mods:nether_stone` | `content-family` | `partial` | nether_stone、blackstone、basalt、obsidian、netherite；block 46 / item 47（93） | 1.10、1.16 | 下界岩/下界砖/灵魂材料等保留 base 占位；完整下界玩法归 `nether`；依赖 base、minerals |
| `modvoxel.sandstone` / `mods:sandstone` | `content-family` | `partial` | sandstone、red_sandstone；block 20 / item 20（40） | 1.8、1.14 | 沙漠结构玩法归更新主题；完整主题验收；依赖 base |
| `modvoxel.ocean_blocks` / `mods:ocean_blocks` | `content-family` | `partial` | ocean、prismarine、sponge、sea_lantern；block 13 / item 15（28） | 1.8、1.13 | 海洋生物/结构/装备归 `ocean`；珊瑚与海洋植物由 `flora` 承接；依赖 base |
| `modvoxel.end_blocks` / `mods:end_blocks` | `content-family` | `partial` | end、end_stone、purpur、end_rod、end_portal_frame；block 16 / item 16（32） | 1.0、1.9、1.13 | 末地维度/Boss/末地城/鞘翅等完整玩法归 `end`；依赖 base |
| `modvoxel.amethyst` / `mods:amethyst` | `content-family` | `partial` | amethyst、budding_amethyst、amethyst_cluster、tinted_glass；block 7 / item 8（15） | 1.17 | 紫水晶洞生成与洞穴机制归 caves_and_cliffs；依赖 base、color |
| `modvoxel.sculk` / `mods:sculk` | `content-family` | `partial` | sculk、deep_dark、sculk_catalyst/sensor/shrieker/vein；block 7 / item 10（17） | 1.19、1.20 | 幽匿行为/监守者/深暗之域归 `wilderness_and_sculk`；依赖 base |
| `modvoxel.earth` / `mods:earth` | `content-family` | `partial` | earth、soil、farmland、mud、clay、moss；block 19 / item 20（39） | 1.0、1.7、1.19、1.21 | 考古可疑沙/砂砾与荒野红树泥根按主题边界另归；完整主题验收；依赖 base |
| `modvoxel.minerals` / `mods:minerals` | `content-family` | `partial` | minerals、ores、ore_veins、mineral_blocks、mining；block 27 / item 42（69） | 1.0、1.3.1、1.5、1.8、1.16、1.17 | 下界矿/远古残骸等归下界主题或 base 占位；完整矿物链与矿脉依赖审计；依赖 base、wood、stone |
| `modvoxel.equipment` / `mods:equipment` | `content-family` | `partial` | equipment、tools、weapons、armor、equipment_enchantments、mounts；block 0 / item 126（126） | 1.0、1.9、1.16、1.21.9、1.21.11 | 共享附魔运行时已由引擎提供；骑乘/载具归 `vehicles_riding`；Copper Age/Mounts 玩法未建；依赖 base、wood、stone、minerals、copper、nether_stone |
| `modvoxel.farming` / `mods:farming` | `content-family` | `partial` | farming、crops、food、cooking；block 15 / item 57（72） | 1.0、1.4.2、1.8、1.9、1.14、1.15、1.19 | 完整作物/食物/烹饪交互与动物/交易主题；依赖 base、earth、flora、equipment、minerals |
| `modvoxel.flora` / `mods:flora` | `content-family` | `partial` | flora、flowers、plants、coral、aquatic_plants、cave_plants、mushrooms；block 156 / item 100（256） | 1.7、1.13、1.14、1.17、1.19、1.20、1.21.5、26.3 | 海洋/洞穴/荒野主题玩法协作与完整主题验收；依赖 base、biomes、color、minerals |
| `modvoxel.workstations` / `mods:workstations` | `content-family` | `partial` | workstations、stations、containers、lighting、functional_blocks；block 46 / item 41（87） | 1.0、1.14、1.20 | 酿造/附魔/红石运行时、炼药锅交互、服务端菜单与交易运行时已实现；完整动画/历史记录仍待补齐；依赖 base、stone、wood、minerals、nether_stone |
| `modvoxel.biomes` / `mods:biomes` | `content-family` | `partial` | biomes、climate_biome_source、worldgen、features；全局注册 69 个生物群系（`biomes` 主世界群系/气候源 + `deepfreeze` 2 个冷群系 + `base` starter 默认群系） | 1.0、1.7、1.13、1.16、1.17、1.18、1.19、1.20、1.21.4、26.2、26.3 | 共享进度/结构运行时、下界/末地专用群系源与地形生成器以及 13 个原创结构模板/15 个结构宝箱战利品表已提供；完整官方结构/群系玩法验收待完成；依赖 base、wood、earth、stone、sandstone、deepslate、dripstone、nether_stone、end_blocks、color、deepfreeze |
| `modvoxel.deepfreeze` / `mods:deepfreeze` | `content-family`（更新主题内容） | `partial` | deepfreeze/deep_freeze、ice、snow、calcite、soulshale、frostbite、freezing、jukebox、jukebox_playlist、sulfur_archetype、features；block 32 / item 34（66） | 1.17、1.20、1.21、1.21.9、26.4 | 共享酿造/药水/进度运行时已接入；Deep Freeze 剩余引擎边界为冰柱伤害、光照融化与完整跨系统行为；依赖 base、stone、workstations |

补充说明：

- 归属计数来自 `content/ownership/26.4.1.tsv`（2997 条官方路径：theme 2398 = block 1153 + item 1245；placeholder 599 = block 158 + item 441，owner `modvoxel.base`）；上表 21 个主题计数合计 theme 2398 条，`biomes` 的生物群系注册不计入 ownership 的 block/item 表。
- `mods:base` 为 CORE `partial`（599 条占位）；`mods:kit` 为 LIBRARY `complete`（无模组描述符、无内容注册）；22 个可加载描述符由 `base` + 21 个主题组成。
- 以上 21 个包全部为 `partial`，均处于 `content/targets/26.4.1.json`（`status: migration`）迁移工作集；未建包玩法与系统主题覆盖 3.3/3.4 中其余条目（`ocean`、`nether`、`end`、`village_and_pillage`、`wilderness_and_sculk`、`archaeology_and_exploration`、`tricky_trials`、`pale_garden`、`chaos_cubed`、`wilderness_bound`、`copper_age`、`mounts_of_mayhem`、`chase_the_skies`、`armored_paws`、`buzzy_bees`、`caves_and_cliffs`、`trails_and_tales`、`bundles_of_bravery`、`spring_to_life`、`tiny_takeover`、`bats_and_pots` 及 8 个系统主题），其官方路径由 base 占位或留空，不能视为主题完成。

### 3.6 尚未建包主题与缺口汇总

**尚未建包或没有完整主题包的更新/玩法主题**（状态与边界见 3.3）：

- 仅占位或未实现：`archaeology_and_exploration`、`chaos_cubed`、`mounts_of_mayhem`、`chase_the_skies`、`armored_paws`、`bundles_of_bravery`、`spring_to_life`、`tiny_takeover`、`bats_and_pots`。
- 部分实现但尚无完整主题包：`ocean`、`nether`、`end`、`village_and_pillage`、`wilderness_and_sculk`、`tricky_trials`、`pale_garden`、`wilderness_bound`、`copper_age`、`buzzy_bees`、`caves_and_cliffs`、`trails_and_tales`；`deep_freeze` 有高覆盖候选 `mods:deepfreeze`，完整行为与跨系统验收仍待完成。
- 未建包的玩法缺口还包括：海洋生物/完整结构/装备、下界专属生物与猪灵交易、末影龙 Boss/鞘翅与完整末地城玩法、完整村庄聚落与掠夺者变体、试炼密室/宝库/旋风/重锤、苍白花园/嘎枝/树脂、Chaos Cubed 硫磺与立方体、Wilderness Bound 营地/坐垫/稻草床、Mounts of Mayhem 生物/长矛/骑乘、Chase the Skies 快乐恶魂/定位条、Armored Paws 狼铠/犰狳、Buzzy Bees 蜜蜂与蜂巢、Bundles of Bravery 收纳袋、Copper Age 铜傀儡/假人/铜箱交互等。

**尚未建包的系统主题**（状态见 3.4）：

- 红石与自动化、酿造/药水/附魔运行时、进度/统计、玩家经验与状态效果、16 条游戏规则/服务端与本地命令均已有共享或引擎/网络实现，但尚无独立主题包；村民/猪灵交易、完整官方结构数据、完整生物名录与刷怪、载具/骑乘、官方规则/命令/计分板/队伍/数据包仍待补齐。

**共享层与迁移缺口**：

- `advancements`、`structures`、`damage types` 官方数据注册与完整扩展字典仍待补齐；原创进度/规则/命令/经验/效果/药水运行时已存在。
- 43 个官方附魔保留在 base 共享占位；`equipment` 另有自定义附魔 `sure_grip`。未建包玩法与系统主题的官方 block/item 路径由 base 占位 599 条（block 158、item 441，owner `modvoxel.base`）；`content/ownership/26.4.1.tsv` 已完成路径级唯一归属，主题归属 2398 条（block 1153、item 1245）；`modvoxel.base:data/advancements.tsv` 提供 7 条基础原创进度。
- Deep Freeze 剩余引擎能力边界为冰柱伤害、光照融化与部分专属交互；酿造/药水/进度运行时已接入；这些边界登记在 `deep_freeze` 缺口并保留 base 占位或未建系统主题。
- `content/targets/26.4.1.json` 的 `status` 为 `migration`，23 个包清单均声明 `status`（`base: partial`、`kit: complete`、21 主题 `partial`）；`migration` 选择非 placeholder 主题，`complete` 规则仅选择完整主题并已实现。
- `ContentPackCatalogLoader` 支持包独立 SemVer（包版本、描述符、pin 三者一致）并与产品版本分离；Gradle 项目版本继续与产品版本 `0.1.0` 保持一致。

---

## 4. 主题包完整性、归属与核心基线规则

### 4.1 内容家族全族归属与粒度规则

1. **全族一体规则**：一个跨版本内容家族的全部成员在同一主题包中完整归属，不能把同一家族拆成多个只迁移部分条目的包。典型：
   - `color` 必须覆盖十六色家族的完整成员、配方与标签；不能只迁移部分颜色或部分形状。
   - `wood` 必须同时覆盖 `woods.tsv` 的全部 13 个木材家族及其对应方块、物品、配方、战利品与标签；不能按树种拆成多个半包。
   - `equipment` 按材料等级/装备类别完整归属，工具、武器、盔甲、基础装备与附魔定义在同一装备家族规则下统一；与材料主题通过显式依赖交互。
2. **石质材料家族统一拆分规则**：
   - 石质材料可以选择合并为一个 `stone` 家族包，或者按材料子族拆分；一旦选择子族拆分，所有子族遵循同一拆分维度（材料子族）和同一完整性规则：每个子族包必须覆盖该子族的全部形状、颜色/阶段、配方、战利品、标签与测试，不能出现某个子族只迁移一部分条目而另一个子族完整的情况。
   - 当前 21 个迁移工作集中的 `stone`、`deepslate`、`tuff`、`dripstone`、`nether_stone`、`sandstone`、`ocean_blocks`、`end_blocks`、`amethyst` 属于石质/材料子族，全部以 `status: partial` 记录；各子族的方块/物品归属计数见 3.5 节，完整验收与系统协作缺口保留在各自行内。跨主题的更新玩法（如 `tricky_trials`、`caves_and_cliffs`、`ocean`、`end`）依赖这些子族，不重复注册其方块/物品。
3. **更新主题与内容家族分层**：
   - 更新/玩法主题使用 `gameplay-theme` category；内容家族使用 `content-family` category；二者不得混用同一包名或重复登记同一批 ID。
   - 更新来源使用 `originUpdates` 多值字段记录；更新主题只拥有其非家族内容（机制、实体、结构、进度、特殊物品等）以及按规则完整覆盖的家族子域，依赖内容家族与系统主题。
   - 一个版本更新可以同时扩展多个内容家族并新增一个玩法主题（如 26.3 Wilderness Bound 同时扩展 `wood`、`color` 并新增 `wilderness_bound` 玩法主题）；家族成员进入家族包，玩法内容进入玩法主题包。
4. **跨主题依赖显式声明**：所有主题通过 `modvoxel.mod.json` 的 `dependencies` 与包清单 `requires` 声明运行时依赖，通过 `libraries` 声明 `modvoxel.kit` 约束；依赖图必须无环，profile 选择完整闭包；禁止主题之间通过内部类或隐式初始化顺序耦合。
5. **共享字典与系统主题**：共享字典类型与核心能力归 `core` 或系统主题；主题通过公共 API 使用，不复制共享标签键、配方/战利品字典或系统行为。共享标签键由 core 命名空间定义，成员绑定由内容包负责。
6. **未完成主题不进入正式 profile，不建空壳包**：`部分实现`、`仅占位`、`未实现` 主题不得作为完整主题进入正式活动 profile；主题包只有在完整验收后才建立/启用；迁移期间使用迁移工作集管理，不以空包、占位包或单条目包装作完整主题。

### 4.2 `base` 官方 Parity 补齐与单一主归属

**核心注册基线占位（`placeholder`）**：

- `mods:base` 的 `modvoxel.base:data/parity/*.tsv` 提供尚未迁入主题的官方路径注册基线/占位数据；`content/ownership/26.4.1.tsv` 是活动目标逐路径归属的机器事实表。未迁移官方路径在该表中标记 `placeholder` 且 owner 为 `modvoxel.base`，当前 599 条（block 158、item 441）；已迁移官方路径标记 `theme` 且 owner 为对应 THEME 包，当前 2398 条（block 1153、item 1245）；两张表合计 2997 条（block 1311、item 1686）。
- 基线条目具有 `placeholder` 语义：提供标识符、基础属性与必要共享注册，用于公共词汇、依赖和迁移期间的注册完整性；它们不构成完整主题，也不计入主题完整交付。43 个官方附魔保留在 `mods:base` 共享占位中；`equipment` 另有自定义 `sure_grip`。
- 主题包完整验收后，将对应官方路径从核心占位**原子迁出**到主题：`content/ownership/26.4.1.tsv` 的 owner/status 从 `modvoxel.base`/`placeholder` 切换为 `modvoxel.<theme>`/`theme`，核心基线移除对应占位条目，目标 profile/归属审计同步更新。`verifyThemeOwnership` 校验表结构、唯一性、占位 owner、主题 owner 选择、1311/1686 官方路径计数；API `ContentOwnership`、app `RuntimeBootstrap` 与 Android `BundledMods` 在运行期按 `ContentProfile` 校验归属与实际注册表一致。
- **ResourceLocation 与 canonical path 两个层面**：
  - 每个实际 `ResourceLocation`（`namespace:path`）只有一个注册所有者。主题内容使用自身 `modvoxel.<theme>` 命名空间；核心 starter/共享占位使用 `modvoxel.base` 命名空间。
  - 官方路径对齐与内容归属使用 `content/ownership/26.4.1.tsv` 的唯一 `(registry, path)` 行：当前 599 条 base 占位与 2398 条 theme 归属互斥，`verifyThemeOwnership` 拒绝重复项、错误 owner 与未选中的主题 owner。主题完整迁移时更新为唯一 theme owner，`themeOwner` 语义由 ownership 的 owner 列承载。
- **注册类型覆盖范围**（不得只处理方块/物品）：

| 注册/字典类型 | 当前承载与状态 | 归属与占位规则 |
| --- | --- | --- |
| `blocks` | API `Registries.BLOCK`；最终注册表 1314；ownership 2398 theme/placeholder 分拆为 block theme 1153、base placeholder 158。 | 方块由主归属主题/核心 starter 持有；方块物品同主；未迁移路径由 base 占位。 |
| `items` | API `Registries.ITEM`；最终注册表 1691（较官方路径多 5 个自定义/共享条目；ownership 1686 = theme 1245 + base placeholder 441）。 | 物品随其主结果/内容家族归属；方块物品跟随方块；材料/装备/工具按家族规则唯一归属。 |
| `entities` | API `ENTITY_TYPE`；最终注册表 164；base 占位表 160 行；`mobs_entities` 与更新主题使用。 | 实体类型注册可由更新主题（如霜咬/冰球）或系统主题 `mobs_entities` 持有；完整玩法主题补充 AI/生成/掉落；不得与 base 重复。 |
| `block entities` | API `BLOCK_ENTITY_TYPE`；最终注册表 56；base 占位表 26 行；工作站/木牌/唱片机/炼药锅等主题使用。 | 随所属方块/系统主题归属；核心只提供共享类型契约与占位；完整交互随主题迁入。 |
| `menus` | API `MENU`；最终注册表 27；base 占位表 11 行；主题菜单由所属工作站/容器/系统主题提供。 | 界面菜单随主交互方块/系统主题归属；纯共享 UI 契约归 `core`/客户端共享层。 |
| `sounds` | API `SOUND_EVENT`；最终注册表 2051；base 占位表 2049 行；声音集/事件按内容覆盖。 | 共享音效字典可由 core 持有；内容专用音效随主题；使用统一原创资源规则。 |
| `particles` | API `PARTICLE`；最终注册表 129；base 占位表 127 行；主题按需扩展。 | 粒子定义随主视觉内容主题或核心共享字典；跨主题复用进入 core 公共字典。 |
| `effects`（状态效果） | API `MOB_EFFECT`；最终注册表 42；base 占位表 40 行；`deepfreeze` 有 `freezing`，base starter 有 `steady_step`。 | 状态效果由主玩法/系统主题持有；药水酿造归 `brewing_enchanting`；核心保留共享 ID 占位。 |
| `enchantments` | API `ENCHANTMENT`；最终注册表 44；base 占位表 43 行（43 个官方附魔保留 base 共享占位），`equipment` 有自定义 `sure_grip`。 | 附魔定义归 `equipment`/`brewing_enchanting` 规则域；附魔运行时归系统主题；核心占位在主题完整后迁出。 |
| `recipes` | API `RECIPE`；核心有共享 starter/cooking 基线；候选主题各自注册局部配方。 | 配方随结果/主要方块的主归属主题或系统主题；跨主题输入通过标签/依赖引用；不得重复注册同一配方路径。 |
| `loot` | API `LOOT_TABLE`；核心基线生成普通方块掉落占位；主题注册完整掉落实例。 | 战利品表随被掉落方块/实体/结构的主题归属；共享占位仅存在于基线阶段。 |
| `advancements` | 运行时已提供 `AdvancementManager`/`PlayerProgress` 与 `modvoxel.base:data/advancements.tsv` 的 7 条原创进度；官方进度尚未注册，`content-parity` 记录 0/1919。 | 归系统主题 `advancements`；触发条件依赖内容主题；完整官方进度按官方 ID 归属系统主题。 |
| `tags` | API 标签服务与 `TagKey`；`core` 持有共享键与根词汇。 | 标签键与共享词汇归 `core`；成员绑定归各自内容主题；禁止多个主题定义同名共享标签语义。 |
| `biomes` | API `BIOME`；最终注册表 69；`biomes` 提供主世界群系数据与 `modvoxel.base:starter` 气候源，`deepfreeze` 持有 `cold_peaks`/`ice_caves`，base starter 提供默认 `meadow`。 | 官方群系由 `biomes` 与更新主题按规则分割；`deepfreeze` 自有群系归 deepfreeze，`biomes` 气候源通过依赖选择；核心 starter 保留最小默认群系。 |
| `structures` / `structure templates` | 13 个原创结构模板与 15 个结构宝箱战利品表已由 `mods:biomes` 加载并生成；官方结构注册表/结构模板管线尚未建立，`content-parity` 覆盖率仍为零。 | 结构类型、结构集、模板、结构池归系统主题 `structures`；具体更新结构内容和战利品依赖 `structures`，按 ID 唯一归属更新主题或系统主题。 |
| `damage types` | 只有玩法层 `DamageKind`/`DamageSource`；未完整注册。 | 伤害类型注册归 `mobs_entities`/核心共享字典规则；内容主题只声明关联伤害来源，不复制类型定义。 |
| `game rules` / `commands` | 运行时已提供 16 条类型化游戏规则、28 条服务端命令与 18 条本地命令、权限/补全/访问控制，官方 59 条规则/94 条根命令尚未注册为官方扩展字典。 | 归系统主题 `commands_rules`；官方命令/规则 ID 由该系统主题持有，内容主题通过公共 API 扩展规则或命令。 |
| `fluids` | API `FLUID`；`base` 提供 water/lava 与流体交互。 | 流体基础契约归 `core`；主题新增流体通过核心流体注册或对应玩法主题，ID 唯一归属；流体渲染/模拟由共享能力处理。 |
| `dimensions` | API `DIMENSION`；`base` 提供 starter 维度。 | 核心提供默认维度/starter；完整维度（下界/末地）由对应玩法主题或 `biomes`/世界生成依赖协作，不重复注册 starter 维度。 |
| `jukebox songs` / `sulfur archetypes` 等扩展字典 | `deepfreeze` 已定义 `JukeboxSong` 与 `SulfurCubeArchetype` 类型并注册 `flurry`/`cold`。 | 扩展字典类型由对应更新/系统主题声明；条目随主归属主题，`originUpdates` 多值记录；核心基线只保留迁移前占位。 |

### 4.3 完整性验收门禁

主题包进入正式目标 profile 前必须同时满足：

- **声明完整**：`content/packs/<id>.json` 声明 `kind`（`CORE`/`LIBRARY`/`THEME`）、`status`（`complete`/`partial`/`placeholder`）、`contentScopes`、`originUpdates`、依赖与 `libraries`；完整目录 category 由本文档维护；清单字段与实际模块/描述符/版本 pin 一致。
- **注册与归属完整**：声明范围内每个注册类型条目完整，单一 canonical owner；base 占位已完成原子迁出；无跨主题重复；无未处理占位条目。
- **数据与资源完整**：TSV/JSON 表、标签绑定、配方、战利品、进度引用、资源路径与命名空间严格校验通过，无缺失字段或悬空引用。
- **行为与测试完整**：主题的玩家行为、系统交互、存档/网络契约与边界条件有确定性测试；测试覆盖负例与迁移边界，不依靠其他主题隐式状态。
- **依赖与 profile 完整**：依赖图无环，`requires`/`libraries`/版本 pin 闭包满足；未完成主题不进入正式 profile；完整主题在活动 profile 中启用并通过审计。
- **审计完整**：按 [`content-parity-26.4.1.md`](content-parity-26.4.1.md) 记录当前计数与路径覆盖率，核对主题范围完整性与缺口；未达标主题保持迁移工作集状态。

---

## 5. 目标版本 profile 与版本关系

### 5.1 `26.4.1` profile

**规则**：`complete` 目标 profile 选择 **核心 `modvoxel.base` + 共享库 `modvoxel.kit` 记录 + 全部且仅 `complete` 状态的主题包**；`migration` 目标 profile 用于迁移工作集，必须选择全部非 `placeholder` 主题并排除 `placeholder` 主题。`ContentPackCatalogLoader` 已实现两种目标状态的选择规则，`verifyContentPacks`、`verifyThemeOwnership`、`verifyVersionMetadata` 执行对应校验。

**当前实际状态（迁移工作集）**：`content/targets/26.4.1.json` 的 `status` 为 `migration`，列出 23 个包 pin（`base`、`kit` 与 21 个内容家族主题）；`content/packs/` 共 23 个清单，其中 `base` 为 `partial`、`kit` 为 `complete`、21 个主题全部为 `partial`。`mods:base` 与 `mods:kit` 为必需包；22 个可加载模组描述符由 `base` 与 21 个主题组成，`kit` 无描述符。当前 23 包清单是迁移工作集，不构成 26.4 完整主题交付；完整主题验收缺口见第 3 节。

profile 生成与校验机制：

- 每个包在 `content/packs/<id>.json` 声明 `kind`（`CORE`/`LIBRARY`/`THEME`）、`status`（`complete`/`partial`/`placeholder`）、`version`、`summary`、`requires`、`libraries`、`contentScopes`、`originUpdates`、`gameVersions`；`mods:kit` 无 `modvoxel.mod.json`，以 library manifest 独立版本运行。
- `content/targets/26.4.1.json` 精确固定所选包版本 pin，声明 `productVersion`、`target`、`displayName` 与 `status`；`verifyContentPacks`、`verifyThemeOwnership`、`verifyVersionMetadata` 与 `generateContentProfileResource` 负责校验并生成 `modvoxel/content/profile.json` 供 `ContentProfile`、`app` 与 `android` 读取。
- `content/ownership/26.4.1.tsv` 校验 block 1311 / item 1686 共 2997 条路径的唯一 owner/status；`mods:kit` 不进入 `ModLoader` 模组源；Android 保持 `mods:kit` 为运行类路径依赖与共享类加载器包；`mods:base` 作为核心包始终参与 profile。

### 5.2 未来 `27.x` profile

- 未来官方版本发布后新增 `content/targets/<version>.json`（如 `27.x`），按目标完成度选择 `status: complete`（仅全部完整主题）或 `status: migration`（全部非 placeholder 主题）；`26.4.1` profile 保留为可复现目标。
- 新目标可以提升既有主题包 SemVer 或新增完整主题/系统主题包；新包依赖共享 core/kit 与已有主题，不复制既有内容 ID；一个内容只按第 4 节规则归属一次。
- 运行期读取构建生成的 active profile，不按游戏版本在代码中编写兼容分支；不同目标通过 profile 数据组合完整主题包；未发布版本不提前建立空壳包或 profile。

### 5.3 独立模组 SemVer 与产品版本 `0.1.0`

| 版本对象 | 当前值 | 规则 |
| --- | --- | --- |
| 产品版本 | `0.1.0`（`gradle.properties` 的 `modvoxel.version`） | ModVoxel 产品/引擎/客户端/服务端版本；当前处于 0.1.0 开发阶段，未正式发布，不创建发布标签；Android `versionName` 与运行时 `version` 沿用产品版本。 |
| 内容包版本 | 当前各包均为 `0.1.0` | 核心、共享库、内容家族、玩法主题与系统主题各自维护独立 SemVer；可加载包版本权威来自 `modvoxel.mod.json`，`modvoxel.kit` 版本来自 library manifest。后续按包变更独立升级，不求所有包与产品版本相等。 |
| profile pin | 当前各包均为 `0.1.0` | 目标 profile 精确固定每个所选包的 SemVer；包升级后同步 pin 并校验依赖/库闭包与目标版本。 |
| 兼容范围 | 当前目标清单声明 `productVersion: 0.1.0` | 目标规则使用显式运行时兼容范围（例如 `>=0.1.0 <0.2.0`）表达产品版本约束；当前 `content/targets/26.4.1.json` 尚无独立 `runtime` 字段，运行时兼容范围字段与校验属于待补齐项。 |

当前实现：`ContentPackCatalogLoader` 支持内容包独立 SemVer（`content/packs`、`modvoxel.mod.json` 与目标 pin 三者一致，可与 `productVersion` 不同）；Gradle 项目版本继续与产品版本 `0.1.0` 一致。`verifyVersionMetadata` 校验产品版本、Android versionCode、目标 `productVersion`、目标 pin/描述符/清单版本与模块项目版本的一致关系；当前所有包版本与产品版本均为 `0.1.0`。版本校验与发布流程参考 [`versioning.md`](versioning.md)；0.1.0 开发阶段未发布状态保持不变。

---

## 6. 参考来源与核验说明

### 6.1 仓库文档

- [`docs/vanilla-26.4.1.md`](vanilla-26.4.1.md)：26.4.1 官方版本元数据、发布时间线、26.4 Deep Freeze 规范、26.1–26.3 与 2025 年下半年内容归纳及原始来源索引。本文保留三处事实口径：废弃营地 **18 个生物群系变体**；1.21.5 开始探索者地图/村庄地图物品化、26.3 完成统一物品化与重命名；1.21.11 新增**下界合金马铠**（锻造台用钻石马铠升级）。
- [`docs/content-parity-26.4.1.md`](content-parity-26.4.1.md)：当前注册计数、官方内容清单、路径匹配覆盖率、家族表与验收门禁；已核对废弃营地、1.21.5/26.3 地图与 1.21.11 马铠条目，未发现需要同步的相同口径。
- [`docs/architecture.md`](architecture.md)：模块边界、内容包/共享库/profile 架构与平台集成。
- [`docs/versioning.md`](versioning.md)：产品版本、分支、标签与发布流程。
- 本地研究草稿：`.work/theme-research/minecraft-1.0-to-26.4.1.md`（被 Git 忽略的核验草稿，记录 1.0.0–26.4.1 时间线、主题起源/重构关系、差异核验与页面来源）。

### 6.2 外部来源与核验说明

- 1.0.0–1.21.11 的官方版本名称、发布日期与主要新增内容通过 Minecraft Wiki 各版本页面 `https://minecraft.wiki/w/Java_Edition_<版本>` 的 Infobox 与正文核对，并参考 `https://minecraft.wiki/w/Named_update`、`https://minecraft.wiki/w/Java_Edition_version_history` 与 `https://minecraft.wiki/w/Major_update`。
- 2025–2026 年版本的日期、官方名称、发布说明与 26.4.1 统计以仓库 [`vanilla-26.4.1.md`](vanilla-26.4.1.md) 中的官方页面、版本清单、服务端 jar 数据生成器报告为主，并与 Minecraft Wiki 交叉核对；本地官方页面副本位于 `.work/`，仅用于核验，不提交到仓库。
- 1.21.11 下界合金马铠来自官方发布说明与 Minecraft Wiki 新增列表；1.21.5 探索者地图与村庄地图物品化来自 Minecraft Wiki 1.21.5 新增列表；26.3 完成范围、重命名列表、废弃营地 18 个生物群系变体与 18 个结构文件来自官方 26.3 发布说明及 26.4.1 服务端数据包。
- 1.20.3 的 `Bats and Pots` 属于后来追溯命名；1.1、1.2.1、1.3.1 没有官方主题名；1.0.0 官方名称为 Adventure Update (Part 2)。
- 实现状态与最终验证：21 个内容家族包的范围与 `originUpdates` 来自 `content/packs/*.json`，归属计数来自 `content/ownership/26.4.1.tsv`（2997 条），最终注册表计数来自 `.work/round4-final/tools-info.log`（blocks 1314、items 1691、recipes 1079、loot 1224、biomes 69、BE 56、entities 164、effects 42、enchantments 44、sounds 2051、particles 129、menus 27、dimensions 3、fluids 2）；最终 clean 构建与冒烟证据位于 `.work/round4-final/`（344 个任务、459 项测试全部通过、33/33 个模块资源校验通过）。
- 最终构建命令：`./gradlew clean build verifyContentPacks verifyThemeOwnership verifyVersionMetadata --console=plain`；`verifyThemeOwnership`、`verifyContentPacks`、`verifyVersionMetadata` 全部通过；运行期 `ContentProfile`/`ContentOwnership`、app `RuntimeBootstrap` 与 Android `BundledMods` 校验已接入。
- 本仓库所有内容、数据、资源与代码均为原创实现，不包含 Mojang 源代码、资源、音频、纹理或数据文件；外部资料仅用于版本事实与行为规格核对。
