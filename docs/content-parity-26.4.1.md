# Minecraft Java Edition 26.4.1 内容对齐清单

> 基准版本：Minecraft Java Edition 26.4.1（Deep Freeze 热修复版本，协议 779，数据版本 5141）<br>
> 官方内容数据快照：2026-12-20T13:18:01Z（UTC）<br>
> 当前实现：内置内容由 CORE `mods:base`、LIBRARY `mods:kit` 与 21 个 THEME 内容家族包提供（共 23 个包，22 个可加载模组描述符），`mods:base` 的 `ParityContent` 补齐未迁移官方路径；22 个可加载包合计登记 1314 个方块、1691 个物品、1079 个配方（烹饪 51、切石 95）、1224 个战利品表、69 个生物群系、56 个方块实体类型、164 个实体类型、42 个状态效果、2051 个声音事件、44 个附魔、129 个粒子类型、27 个菜单、3 个原创维度、218 个标签键与 2728 条标签绑定。
>
> 用途：内容对齐基线、实现差距清单、机器可校验覆盖率口径与后续验收标准。

> 原创说明：本文档仅记录官方标识符、计数、分类与接口性事实；不包含 Mojang 源代码、资源文件或数据 JSON 内容。标识符与计数仅作为事实规格使用，详见第 6 节。

> **规范计数来源：** 本文件是当前内置内容模组合计注册计数、路径匹配覆盖率与家族表的唯一权威来源；README 与其他文档链接到本文件。最终干净构建的任务、测试与 APK 数字记录在 [`testing.md`](testing.md) 中。


## 1. 文档目标、口径与数据来源

### 1.1 官方数据文件与核验来源

官方数据来自 26.4.1 服务端 jar 的数据生成器报告（`--reports`）以及服务端/客户端 jar 内 `data/minecraft/`、`assets/minecraft/` 文件。以下文件均位于被忽略目录 `.work/`，属于本地验证副本，不提交到仓库。


| 数据文件/路径 | 字节数 | 用途 | 本清单提取的关键计数 |
| --- | --- | --- | --- |
| `.work/reports/reports/registries.json` | 548,086 | 97 个注册表的条目与协议 ID；官方数据生成器 `--reports` 输出 | 方块、物品、实体、效果、药水、声音、粒子、菜单、方块实体、游戏规则等 |
| `.work/reports/reports/blocks.json` | 7,808,960 | 方块及方块状态报告；官方数据生成器输出 | 1311 个方块、37840 个方块状态 |
| `.work/reports/reports/commands.json` | 1,003,443 | 根命令与参数树报告 | 94 个根命令 |
| `.work/reports/reports/packets.json` | 19,301 | 协议包与协议 ID 报告（非内容对齐指标） | 264 个协议包 |
| `.work/reports/reports/datapack.json` | 17,959 | 数据包注册表报告 | 数据包生成内容 |
| `.work/bundler/versions/26.4.1/server-26.4.1.jar` | 27,255,092 | 官方 26.4.1 服务端内层 jar；用于读取 `data/minecraft/` 数据文件 | 生物群系、附魔、伤害类型、配方、进度、战利品表、结构、标签等 |
| `.work/server-26.4.1.jar` | 64,187,408 | 官方 26.4.1 服务端外层 jar（bundler） | 版本与数据生成器来源 |
| `.work/client-26.4.1.jar` | 42,629,497 | 官方 26.4.1 客户端 jar；用于核对客户端资源计数 | 8805 个 `en_us` 语言键、4231 个纹理、4267 个模型、1313 个方块状态、93 个着色器 |

### 1.2 计数口径与匹配规则

1. **官方总量 O**：按上表来源直接读取注册表条目数或数据文件数；同一 ID 的路径按官方数据包相对路径确定（省略 `minecraft:` 命名空间前缀）。
2. **当前实现集合 B**：22 个可加载内置 `mods:*` 内容包（CORE `base` + 21 个 THEME 内容家族包；共享 `mods:kit` 不注册内容）在初始化阶段通过公共 API 注册到 `GameRegistry` 的内容 ID，省略命名空间前缀后取路径；数据注册表（唱片曲目、硫磺立方体原型）按各自 ID 计。
3. **路径匹配覆盖率**：`coverage = |O ∩ B| / |O|`。该指标只衡量**标识符/路径覆盖**，不等价于原版行为、数值、配方结构或资源完全一致。
4. **自定义内容**：`B − O` 为当前实现中不在官方路径集合内的独立自定义路径，单独列出，不计入覆盖率；官方路径匹配只按 `B ∩ O` 精确计算。
5. **标签口径**：官方标签文件位于 `data/minecraft/tags/`，按 `(标签类型, 路径)` 规范化（例如 `block/ores.json` → `block:ores`，`worldgen/biome/is_cave.json` → `worldgen/biome:is_cave`）；当前标签集合使用相同的 `类型:路径` 键比较。标签键数与 `tag → 成员` 标签绑定数分开统计，路径覆盖率只按标签键计算。
6. **声音事件与粒子**：声音事件数量巨大，本文档只给出总量与首段前缀分类汇总；粒子只给出总量。完整清单可通过 3.17.4 的提取命令筛选。

### 1.3 当前实现登记说明

本清单以 22 个可加载内置内容包全部初始化并冻结后的 `GameRegistry` 导出为依据（共享 `mods:kit` 无描述符且不注册内容）。22 个可加载包合计注册计数为 **1314 个方块、1691 个物品、1079 个配方（其中烹饪 51 个、切石 95 个）、1224 个战利品表、69 个生物群系、56 个方块实体类型、164 个实体类型、42 个状态效果、2051 个声音事件、44 个附魔、129 个粒子类型、27 个菜单、3 个原创维度、218 个标签键与 2728 条标签绑定、1 个唱片曲目与 1 个硫磺立方体原型**。路径匹配与自定义项清单见第 4.2 与 5.1 节；后续内容变更按第 5.4 节的指标更新本文档。


## 2. 官方登记内容总量


| 类别 | 官方数量 | 来源与筛选规则 | 备注 |
| --- | --- | --- | --- |
| 方块（block） | 1311 | `registries.json` → `minecraft:block.entries` | 全部命名空间均为 `minecraft` |
| 方块状态（block state） | 37840 | `blocks.json` 所有方块 `states` 之和 | 用于渲染、碰撞与数据包属性对齐 |
| 物品（item） | 1686 | `registries.json` → `minecraft:item.entries` | 包含方块物品、工具、刷怪蛋等 |
| 方块实体类型（block entity type） | 49 | `registries.json` → `minecraft:block_entity_type.entries` | — |
| 实体类型（entity type） | 163 | `registries.json` → `minecraft:entity_type.entries` | 含生物、投射物、载具、展示实体等 |
| 状态效果（mob effect） | 41 | `registries.json` → `minecraft:mob_effect.entries` | — |
| 药水（potion） | 48 | `registries.json` → `minecraft:potion.entries` | 酿造与效果组合的注册条目 |
| 附魔（enchantment） | 43 | 服务端 jar `data/minecraft/enchantment/**/*.json` | 数据驱动注册表，文件数等于条目数 |
| 伤害类型（damage type） | 51 | 服务端 jar `data/minecraft/damage_type/**/*.json` | 数据驱动注册表 |
| 粒子类型（particle type） | 128 | `registries.json` → `minecraft:particle_type.entries` | — |
| 声音事件（sound event） | 2049 | `registries.json` → `minecraft:sound_event.entries` | 分类汇总见 3.15；完整清单可由报告筛选 |
| 菜单（menu） | 26 | `registries.json` → `minecraft:menu.entries` | — |
| 生物群系（biome） | 68 | 服务端 jar `data/minecraft/worldgen/biome/**/*.json` | 世界生成动态注册表；完整列表见 3.1 |
| 维度类型（dimension_type） | 4 | 服务端 jar `data/minecraft/dimension_type/**/*.json` | `overworld`、`overworld_caves`、`the_end`、`the_nether` |
| 配方（recipe） | 2107 | 服务端 jar `data/minecraft/recipe/**/*.json` | 类型分布见 2.1 |
| 进度（advancement） | 1919 | 服务端 jar `data/minecraft/advancement/**/*.json` | — |
| 战利品表（loot table） | 1473 | 服务端 jar `data/minecraft/loot_table/**/*.json` | — |
| 结构类型（structure） | 52 | 服务端 jar `data/minecraft/worldgen/structure/*.json` | 配置结构类型；模板文件另计 |
| 结构模板（structure template） | 1511 | 服务端 jar `data/minecraft/structure/**/*.nbt` | NBT 模板文件数，文件路径即结构模板 ID |
| 结构集（structure set） | 21 | 服务端 jar `data/minecraft/worldgen/structure_set/*.json` | — |
| 硫磺立方体原型（sulfur cube archetype） | 13 | 服务端 jar `data/minecraft/sulfur_cube_archetype/*.json` | 完整列表见 3.7 |
| 唱片曲目（jukebox song） | 23 | 服务端 jar `data/minecraft/jukebox_song/*.json` | 完整列表见 3.8 |
| 游戏规则（game rule） | 59 | `registries.json` → `minecraft:game_rule.entries` | 完整列表见 3.11 |
| 根命令（root command） | 94 | `commands.json` → `children` | 完整列表见 3.12 |
| 标签文件（tag） | 917 | 服务端 jar `data/minecraft/tags/**/*.json` | 按目录分类的标签定义文件数 |
| 注册表总数 | 97 | `registries.json` 顶层键数量 | 含世界生成、战利品、谓词、粒子、配方序列化等类型 |
| 协议包（packet） | 264 | `packets.json` 所有阶段与方向之和 | 登录/配置/游戏/状态/握手阶段；用于网络对齐，不参与内容覆盖率 |


### 2.1 配方类型分布（2107 个配方文件）


| 配方类型 ID（省略命名空间） | 文件数 |
| --- | --- |
| crafting_shaped | 848 |
| stonecutting | 382 |
| crafting_shapeless | 375 |
| brewing | 292 |
| smelting | 73 |
| crafting_transmute | 33 |
| blasting | 25 |
| smithing_trim | 18 |
| crafting_special_bannerduplicate | 16 |
| smithing_transform | 12 |
| campfire_cooking | 9 |
| smoking | 9 |
| crafting_dye | 6 |
| crafting_special_bookcloning | 1 |
| crafting_decorated_pot | 1 |
| crafting_special_firework_rocket | 1 |
| crafting_special_firework_star | 1 |
| crafting_special_firework_star_fade | 1 |
| crafting_special_mapextending | 1 |
| crafting_special_repairitem | 1 |
| crafting_special_shielddecoration | 1 |
| crafting_imbue | 1 |


## 3. 官方完整标识符清单（高价值可管理类别）

下列清单均来自 26.4.1 官方报告与数据文件；ID 均省略 `minecraft:` 前缀。


### 3.1 生物群系（biomes，68）

共 **68** 项。

```text
badlands, bamboo_jungle, basalt_deltas, beach, birch_forest, cherry_grove, cold_ocean, crimson_forest, dappled_forest, dark_forest
deep_cold_ocean, deep_dark, deep_frozen_ocean, deep_lukewarm_ocean, deep_ocean, desert, dripstone_caves, end_barrens, end_highlands, end_midlands
eroded_badlands, flower_forest, forest, frozen_ocean, frozen_peaks, frozen_river, grove, ice_caves, ice_spikes, jagged_peaks
jungle, lukewarm_ocean, lush_caves, mangrove_swamp, meadow, mushroom_fields, nether_wastes, ocean, old_growth_birch_forest, old_growth_pine_taiga
old_growth_spruce_taiga, pale_garden, plains, river, savanna, savanna_plateau, small_end_islands, snowy_beach, snowy_plains, snowy_slopes
snowy_taiga, soul_sand_valley, sparse_jungle, stony_peaks, stony_shore, sulfur_caves, sunflower_plains, swamp, taiga, the_end
the_void, warm_ocean, warped_forest, windswept_forest, windswept_gravelly_hills, windswept_hills, windswept_savanna, wooded_badlands
```


### 3.2 实体类型（entity types，163）

共 **163** 项。

```text
acacia_boat, acacia_chest_boat, allay, area_effect_cloud, armadillo, armor_stand, arrow, axolotl, bamboo_chest_raft, bamboo_raft
bat, bee, birch_boat, birch_chest_boat, blaze, block_display, bogged, breeze, breeze_wind_charge, camel
camel_husk, cat, cave_spider, cherry_boat, cherry_chest_boat, chest_minecart, chicken, cod, command_block_minecart, copper_golem
cow, creaking, creeper, cushion, dark_oak_boat, dark_oak_chest_boat, dolphin, donkey, dragon_fireball, drowned
egg, elder_guardian, end_crystal, ender_dragon, ender_pearl, enderman, endermite, evoker, evoker_fangs, experience_bottle
experience_orb, eye_of_ender, falling_block, fireball, firework_rocket, fishing_bobber, fox, frog, frostbite, furnace_minecart
ghast, giant, glow_item_frame, glow_squid, goat, guardian, happy_ghast, hoglin, hopper_minecart, horse
husk, ice_ball, illusioner, interaction, iron_golem, item, item_display, item_frame, jungle_boat, jungle_chest_boat
leash_knot, lightning_bolt, lingering_potion, llama, llama_spit, magma_cube, mangrove_boat, mangrove_chest_boat, mannequin, marker
minecart, mooshroom, mule, nautilus, oak_boat, oak_chest_boat, ocelot, ominous_item_spawner, painting, pale_oak_boat
pale_oak_chest_boat, panda, parched, parrot, phantom, pig, piglin, piglin_brute, pillager, player
polar_bear, poplar_boat, poplar_chest_boat, pufferfish, rabbit, ravager, salmon, sheep, shulker, shulker_bullet
silverfish, skeleton, skeleton_horse, slime, small_fireball, sniffer, snow_golem, snowball, spawner_minecart, spectral_arrow
spider, splash_potion, spruce_boat, spruce_chest_boat, squid, stray, strider, sulfur_cube, tadpole, text_display
tnt, tnt_minecart, trader_llama, trident, tropical_fish, turtle, vex, villager, vindicator, wandering_trader
warden, wind_charge, witch, wither, wither_skeleton, wither_skull, wolf, zoglin, zombie, zombie_horse
zombie_nautilus, zombie_villager, zombified_piglin
```


### 3.3 状态效果（mob effects，41）

共 **41** 项。

```text
absorption, bad_omen, blindness, breath_of_the_nautilus, conduit_power, darkness, dolphins_grace, fire_resistance, freezing, glowing
haste, health_boost, hero_of_the_village, hunger, infested, instant_damage, instant_health, invisibility, jump_boost, levitation
luck, mining_fatigue, nausea, night_vision, oozing, poison, raid_omen, regeneration, resistance, saturation
slow_falling, slowness, speed, strength, trial_omen, unluck, water_breathing, weakness, weaving, wind_charged
wither
```


### 3.4 伤害类型（damage types，51）

共 **51** 项。

```text
arrow, bad_respawn_point, cactus, campfire, cramming, dragon_breath, drown, dry_out, ender_pearl, explosion
fall, falling_anvil, falling_block, falling_stalactite, fireball, fireworks, fly_into_wall, freeze, generic, generic_kill
hot_floor, in_fire, in_wall, indirect_magic, lava, lightning_bolt, mace_smash, magic, mob_attack, mob_attack_no_aggro
mob_projectile, on_fire, out_of_world, outside_border, player_attack, player_explosion, sonic_boom, spear, spit, stalagmite
starve, sting, sulfur_cube_hot, sweet_berry_bush, thorns, thrown, trident, unattributed_fireball, wind_charge, wither
wither_skull
```


### 3.5 附魔（enchantments，43）

共 **43** 项。

```text
aqua_affinity, bane_of_arthropods, binding_curse, blast_protection, breach, channeling, density, depth_strider, efficiency, feather_falling
fire_aspect, fire_protection, flame, fortune, frost_walker, impaling, infinity, knockback, looting, loyalty
luck_of_the_sea, lunge, lure, mending, multishot, piercing, power, projectile_protection, protection, punch
quick_charge, respiration, riptide, sharpness, silk_touch, smite, soul_speed, sweeping_edge, swift_sneak, thorns
unbreaking, vanishing_curse, wind_burst
```


### 3.6 药水（potions，48）

共 **48** 项。

```text
awkward, fire_resistance, freezing, harming, healing, infested, invisibility, leaping, long_fire_resistance, long_freezing
long_invisibility, long_leaping, long_night_vision, long_poison, long_regeneration, long_slow_falling, long_slowness, long_strength, long_swiftness, long_turtle_master
long_water_breathing, long_weakness, luck, mundane, night_vision, oozing, poison, regeneration, slow_falling, slowness
strength, strong_harming, strong_healing, strong_leaping, strong_poison, strong_regeneration, strong_slowness, strong_strength, strong_swiftness, strong_turtle_master
swiftness, thick, turtle_master, water, water_breathing, weakness, weaving, wind_charged
```


### 3.7 硫磺立方体原型（sulfur cube archetypes，13）

共 **13** 项。

```text
bouncy, cold, explosive, fast_flat, fast_sliding, high_resistance, hot, light, regular, slow_bouncy
slow_flat, slow_sliding, sticky
```


### 3.8 唱片曲目（jukebox songs，23）

共 **23** 项。

```text
11, 13, 5, blocks, bounce, cat, chirp, creator, creator_music_box, far
flurry, lava_chicken, mall, mellohi, otherside, pigstep, precipice, relic, stal, strad
tears, wait, ward
```


### 3.9 菜单（menus，26）

共 **26** 项。

```text
anvil, beacon, blast_furnace, brewing_stand, cartography_table, crafter_3x3, crafting, enchantment, furnace, generic_3x3
generic_9x1, generic_9x2, generic_9x3, generic_9x4, generic_9x5, generic_9x6, grindstone, hopper, jukebox, lectern
loom, merchant, shulker_box, smithing, smoker, stonecutter
```


### 3.10 方块实体类型（block entity types，49）

共 **49** 项。

```text
banner, barrel, beacon, beehive, bell, blast_furnace, brewing_stand, brushable_block, calibrated_sculk_sensor, campfire
chest, chiseled_bookshelf, command_block, comparator, conduit, copper_golem_statue, crafter, creaking_heart, daylight_detector, decorated_pot
dispenser, dropper, enchanting_table, end_gateway, end_portal, ender_chest, furnace, hanging_sign, hopper, jigsaw
jukebox, lectern, mob_spawner, piston, potent_sulfur, sculk_catalyst, sculk_sensor, sculk_shrieker, shelf, shulker_box
sign, skull, smoker, structure_block, test_block, test_instance_block, trapped_chest, trial_spawner, vault
```


### 3.11 游戏规则（game rules，59）

共 **59** 项。

```text
advance_time, advance_weather, allow_entering_nether_using_portals, block_drops, block_explosion_drop_decay, command_block_output, command_blocks_work, drowning_damage, elytra_movement_check, ender_pearls_vanish_on_death
entity_drops, fall_damage, fire_damage, fire_spread_radius_around_player, forgive_dead_players, freeze_damage, global_sound_events, immediate_respawn, keep_inventory, lava_source_conversion
limited_crafting, locator_bar, log_admin_commands, max_block_modifications, max_command_forks, max_command_sequence_length, max_entity_cramming, max_minecart_speed, max_snow_accumulation_height, mob_drops
mob_explosion_drop_decay, mob_griefing, natural_health_regeneration, player_movement_check, players_nether_portal_creative_delay, players_nether_portal_default_delay, players_sleeping_percentage, projectiles_can_break_blocks, pvp, raids
random_tick_speed, reduced_debug_info, respawn_radius, send_command_feedback, show_advancement_messages, show_death_messages, spawn_mobs, spawn_monsters, spawn_patrols, spawn_phantoms
spawn_wandering_traders, spawn_wardens, spawner_blocks_work, spectators_generate_chunks, spread_vines, tnt_explodes, tnt_explosion_drop_decay, universal_anger, water_source_conversion
```


### 3.12 根命令（root commands，94）

共 **94** 项。

```text
advancement, attribute, ban, ban-ip, banlist, bossbar, clear, clone, compute, damage
data, datapack, debug, defaultgamemode, deop, dialog, difficulty, effect, enchant, execute
experience, fetchprofile, fill, fillbiome, forceload, function, gamemode, gamerule, give, help
item, jfr, kick, kill, list, locate, loot, me, msg, op
pardon, pardon-ip, particle, perf, place, playsound, posteffect, publish, random, recipe
reload, return, ride, rotate, save-all, save-off, save-on, say, schedule, scoreboard
seed, setblock, setidletimeout, setworldspawn, spawnpoint, spectate, spreadplayers, stop, stopsound, stopwatch
summon, swing, tag, team, teammsg, teleport, tell, tellraw, test, tick
time, title, tm, tp, transfer, trigger, unpublish, version, w, waypoint
weather, whitelist, worldborder, xp
```


### 3.13 结构类型（configured structures，52）与结构模板说明

共 **52** 项。

```text
abandoned_camp_bamboo_jungle, abandoned_camp_birch_forest, abandoned_camp_cherry_grove, abandoned_camp_dappled_forest, abandoned_camp_flower_forest, abandoned_camp_forest, abandoned_camp_meadow, abandoned_camp_old_growth_birch_forest, abandoned_camp_old_growth_pine_taiga, abandoned_camp_old_growth_spruce_taiga
abandoned_camp_pale_garden, abandoned_camp_savanna, abandoned_camp_snowy_taiga, abandoned_camp_sparse_jungle, abandoned_camp_swamp, abandoned_camp_taiga, abandoned_camp_windswept_forest, abandoned_camp_wooded_badlands, ancient_city, bastion_remnant
buried_treasure, desert_pyramid, end_city, fortress, igloo, jungle_pyramid, mansion, mineshaft, mineshaft_mesa, monument
nether_fossil, ocean_ruin_cold, ocean_ruin_warm, pillager_outpost, ruined_portal, ruined_portal_desert, ruined_portal_jungle, ruined_portal_mountain, ruined_portal_nether, ruined_portal_ocean
ruined_portal_swamp, shipwreck, shipwreck_beached, stronghold, swamp_hut, trail_ruins, trial_chambers, village_desert, village_plains, village_savanna
village_snowy, village_taiga
```


结构模板共 **1511** 个 NBT 文件，位于 `data/minecraft/structure/**/*.nbt`；结构集共 **21** 个 JSON 文件，位于 `data/minecraft/worldgen/structure_set/*.json`。完整模板清单通过 `unzip -Z1` 或 3.17.4 脚本筛选 `data/minecraft/structure/` 前缀取得。


### 3.14 维度类型（dimension types，4）

共 **4** 项。

```text
overworld, overworld_caves, the_end, the_nether
```


### 3.15 声音事件（sound events，2049）按首段前缀分类汇总

声音事件完整清单共 2049 项；下表按 ID 首段（`entity`、`block`、`item` 等）统计。完整清单可从 `registries.json` 的 `minecraft:sound_event.entries` 直接筛选。


| 声音事件首段前缀 | 数量 | 占全部声音事件比例 |
| --- | --- | --- |
| entity | 941 | 45.92% |
| block | 894 | 43.63% |
| item | 117 | 5.71% |
| music | 32 | 1.56% |
| music_disc | 23 | 1.12% |
| ambient | 22 | 1.07% |
| ui | 10 | 0.49% |
| event | 5 | 0.24% |
| weather | 3 | 0.15% |
| enchant | 1 | 0.05% |
| particle | 1 | 0.05% |



部分二级分类规模示例：`entity.sulfur_cube` 31、`block.note_block` 26、`entity.player` 21、`entity.villager` 20、`entity.warden` 20、`music.overworld` 20、`entity.goat` 18、`block.trial_spawner` 16、`block.vault` 14、`item.armor` 14、`item.bucket` 14。


### 3.16 粒子类型（particle types，128）

粒子类型共 **128** 项，来源为 `registries.json` 的 `minecraft:particle_type.entries`。完整清单可通过 3.17.4 的提取脚本或直接读取该报告取得；本文档不内联完整清单。26.4 新增粒子 `freezing` 已随内置内容模组注册对应官方路径。


### 3.17 方块（1311）与物品（1686）：命名空间、家族聚合与掉落新增

#### 3.17.1 命名空间与家族聚合口径

- 官方 1311 个方块与 1686 个物品的命名空间均为 `minecraft`。
- 为避免内联 2842 个 ID，以下按家族聚合。家族是**本清单定义的分析分组**，与官方分类不同；规则依次为：
  1. 颜色前缀（16 种颜色）且后缀属于常见染色族（`wool`、`carpet`、`concrete`、`concrete_powder`、`terracotta`、`glazed_terracotta`、`stained_glass`、`stained_glass_pane`、`shulker_box`、`bed`、`banner`、`wall_banner`、`candle`、`wool_stairs`、`wool_slab`、`concrete_stairs`、`concrete_slab`、`cushion`、`dye`、`harness`）者归入 `color:<剩余后缀>`；
  2. 木材前缀（`oak`、`spruce`、`birch`、`jungle`、`acacia`、`dark_oak`、`mangrove`、`cherry`、`pale_oak`、`bamboo`、`crimson`、`warped`、`poplar`）归入 `wood:<木材>`；`stripped_<木材>_` 前缀同样归入对应木材家族；
  3. 路径含独立词 `copper` 者归入 `copper`；
  4. `potted_` 前缀归入 `potted`；
  5. 去掉前导修饰词（`polished`、`chiseled`、`smooth`、`cut`、`cracked`、`mossy`、`infested`、`stripped`、`dead`、`small`、`large`、`tall`）后取首个下划线分段。
- 按此规则共得到 **475** 个家族，方块合计 1311、物品合计 1686。主要家族（方块+物品 ≥ 16）如下；全部家族见附录 A。


| 家族键 | 方块数 | 物品数 |
| --- | --- | --- |
| copper | 117 | 132 |
| stone | 22 | 28 |
| deepslate | 24 | 24 |
| wood:poplar | 22 | 22 |
| wood:warped | 22 | 21 |
| wood:mangrove | 21 | 21 |
| wood:bamboo | 21 | 20 |
| wood:jungle | 20 | 21 |
| wood:acacia | 20 | 20 |
| wood:birch | 20 | 20 |
| wood:cherry | 20 | 20 |
| wood:crimson | 21 | 19 |
| wood:dark_oak | 20 | 20 |
| wood:oak | 20 | 20 |
| wood:pale_oak | 20 | 20 |
| wood:spruce | 20 | 20 |
| potted | 39 | 0 |
| nether | 17 | 18 |
| blackstone | 16 | 16 |
| color:banner | 16 | 16 |
| color:bed | 16 | 16 |
| color:candle | 16 | 16 |
| color:carpet | 16 | 16 |
| color:concrete | 16 | 16 |
| color:concrete_powder | 16 | 16 |
| color:concrete_slab | 16 | 16 |
| color:concrete_stairs | 16 | 16 |
| color:glazed_terracotta | 16 | 16 |
| color:shulker_box | 16 | 16 |
| color:stained_glass | 16 | 16 |
| color:stained_glass_pane | 16 | 16 |
| color:terracotta | 16 | 16 |
| color:wool | 16 | 16 |
| color:wool_slab | 16 | 16 |
| color:wool_stairs | 16 | 16 |
| sulfur | 14 | 16 |
| sandstone | 14 | 14 |
| tuff | 14 | 14 |
| iron | 6 | 21 |
| calcite | 13 | 13 |
| cinnabar | 13 | 13 |
| music | 0 | 23 |
| candle | 18 | 1 |
| quartz | 9 | 10 |
| cobblestone | 9 | 9 |
| bundle | 0 | 17 |
| diamond | 2 | 15 |
| end | 9 | 8 |
| netherite | 1 | 16 |
| color:cushion | 0 | 16 |
| color:dye | 0 | 16 |
| color:harness | 0 | 16 |
| color:wall_banner | 16 | 0 |
| fire | 9 | 7 |
| golden | 1 | 15 |
| prismarine | 7 | 9 |


完整提取规则与可执行代码见 3.17.4；附录 A 列出 475 个家族的精确方块/物品计数。


#### 3.17.2 26.4 Deep Freeze 新增内容清单

26.4 新增方块 **25** 个、新增物品 **28** 个。


**26.4 新增方块（25）**

```text
brittle_ice, calcite_pillar, calcite_slab, calcite_stairs, calcite_wall, chiseled_packed_ice, chiseled_soulshale, ice_crystal
icicle, packed_ice_brick_slab, packed_ice_brick_stairs, packed_ice_brick_wall, packed_ice_bricks, polished_calcite, polished_calcite_brick_slab, polished_calcite_brick_stairs
polished_calcite_brick_wall, polished_calcite_bricks, polished_calcite_slab, polished_calcite_stairs, polished_calcite_wall, snow_brick_slab, snow_brick_stairs, snow_brick_wall
snow_bricks
```

**26.4 新增物品（28）**

```text
brittle_ice, calcite_pillar, calcite_slab, calcite_stairs, calcite_wall, chiseled_packed_ice, chiseled_soulshale, frostbite_spawn_egg
ice_ball, ice_crystal, icicle, music_disc_flurry, packed_ice_brick_slab, packed_ice_brick_stairs, packed_ice_brick_wall, packed_ice_bricks
polished_calcite, polished_calcite_brick_slab, polished_calcite_brick_stairs, polished_calcite_brick_wall, polished_calcite_bricks, polished_calcite_slab, polished_calcite_stairs, polished_calcite_wall
snow_brick_slab, snow_brick_stairs, snow_brick_wall, snow_bricks
```

**26.4 其他注册类别新增**：

| 类别 | 26.4 新增内容 | 官方新增数 | 当前已匹配数 |
| --- | --- | --- | --- |
| 实体类型（entity_type） | `frostbite`、`ice_ball` | 2 | 2 |
| 状态效果（mob_effect） | `freezing` | 1 | 1 |
| 粒子类型（particle） | `freezing` | 1 | 1 |
| 生物群系（biome） | `ice_caves` | 1 | 1 |
| 硫磺立方体原型 | `cold` | 1 | 1 |
| 唱片曲目 | `flurry` | 1 | 1 |
| 进度（advancement） | `adventure/what_goes_around_comes_around` | 1 | 0 |
| 配方（recipe，命中 26.4 方块引用的官方配方 ID） | 52 个配方文件（含切石机变体） | 52 | 21 |


补充：26.4 新增 52 个与新增方块相关的官方配方文件（含切石机变体）；当前实现的 1079 个配方中有 994 个与官方配方路径匹配，其中 26.4 新增方块相关配方匹配 21 个，其余 85 个为自定义配方 ID。


#### 3.17.3 26.1–26.4 掉落新增内容汇总与 26.1–26.3 明细

2026 年 26.1–26.4 四个版本共新增方块 **145** 个、新增物品 **181** 个（26.1：2 方块/1 物品；26.2：28 方块/31 物品；26.3：90 方块/121 物品；26.4：25 方块/28 物品）。26.4 新增清单见 3.17.2；下表汇总逐版本官方新增与当前匹配数量，随后完整列出 26.1–26.3 新增方块与物品（ID 省略 `minecraft:` 前缀）。26.1.1 与 26.1.2 为热修复版本，没有新增方块或物品 ID。


| 掉落版本 | 官方新增方块 | 当前已匹配方块 | 官方新增物品 | 当前已匹配物品 |
| --- | --- | --- | --- | --- |
| 26.1 | 2 | 2 | 1 | 1 |
| 26.2 | 28 | 28 | 31 | 31 |
| 26.3 | 90 | 90 | 121 | 121 |
| 26.4 | 25 | 25 | 28 | 28 |



#### 26.1 新增方块（2 个）

```text
golden_dandelion, potted_golden_dandelion
```

#### 26.1 新增物品（1 个）

```text
golden_dandelion
```

#### 26.2 新增方块（28 个）

```text
chiseled_cinnabar, chiseled_sulfur, cinnabar, cinnabar_brick_slab, cinnabar_brick_stairs, cinnabar_brick_wall, cinnabar_bricks, cinnabar_slab
cinnabar_stairs, cinnabar_wall, polished_cinnabar, polished_cinnabar_slab, polished_cinnabar_stairs, polished_cinnabar_wall, polished_sulfur, polished_sulfur_slab
polished_sulfur_stairs, polished_sulfur_wall, potent_sulfur, sulfur, sulfur_brick_slab, sulfur_brick_stairs, sulfur_brick_wall, sulfur_bricks
sulfur_slab, sulfur_spike, sulfur_stairs, sulfur_wall
```

#### 26.2 新增物品（31 个）

```text
chiseled_cinnabar, chiseled_sulfur, cinnabar, cinnabar_brick_slab, cinnabar_brick_stairs, cinnabar_brick_wall, cinnabar_bricks, cinnabar_slab
cinnabar_stairs, cinnabar_wall, music_disc_bounce, polished_cinnabar, polished_cinnabar_slab, polished_cinnabar_stairs, polished_cinnabar_wall, polished_sulfur
polished_sulfur_slab, polished_sulfur_stairs, polished_sulfur_wall, potent_sulfur, sulfur, sulfur_brick_slab, sulfur_brick_stairs, sulfur_brick_wall
sulfur_bricks, sulfur_cube_bucket, sulfur_cube_spawn_egg, sulfur_slab, sulfur_spike, sulfur_stairs, sulfur_wall
```

#### 26.3 新增方块（90 个）

```text
black_concrete_slab, black_concrete_stairs, black_wool_slab, black_wool_stairs, blue_concrete_slab, blue_concrete_stairs, blue_wool_slab, blue_wool_stairs
brown_concrete_slab, brown_concrete_stairs, brown_wool_slab, brown_wool_stairs, cyan_concrete_slab, cyan_concrete_stairs, cyan_wool_slab, cyan_wool_stairs
gray_concrete_slab, gray_concrete_stairs, gray_wool_slab, gray_wool_stairs, green_concrete_slab, green_concrete_stairs, green_wool_slab, green_wool_stairs
light_blue_concrete_slab, light_blue_concrete_stairs, light_blue_wool_slab, light_blue_wool_stairs, light_gray_concrete_slab, light_gray_concrete_stairs, light_gray_wool_slab, light_gray_wool_stairs
lime_concrete_slab, lime_concrete_stairs, lime_wool_slab, lime_wool_stairs, magenta_concrete_slab, magenta_concrete_stairs, magenta_wool_slab, magenta_wool_stairs
orange_concrete_slab, orange_concrete_stairs, orange_poplar_leaves, orange_wool_slab, orange_wool_stairs, pink_concrete_slab, pink_concrete_stairs, pink_wool_slab
pink_wool_stairs, poplar_button, poplar_door, poplar_fence, poplar_fence_gate, poplar_hanging_sign, poplar_log, poplar_planks
poplar_pressure_plate, poplar_sapling, poplar_shelf, poplar_sign, poplar_slab, poplar_stairs, poplar_trapdoor, poplar_wall_hanging_sign
poplar_wall_sign, poplar_wood, potted_poplar_sapling, purple_concrete_slab, purple_concrete_stairs, purple_wool_slab, purple_wool_stairs, red_concrete_slab
red_concrete_stairs, red_poplar_leaves, red_shrub, red_wool_slab, red_wool_stairs, shelf_mushroom, straw_bed, stripped_poplar_log
stripped_poplar_wood, white_concrete_slab, white_concrete_stairs, white_wool_slab, white_wool_stairs, yellow_concrete_slab, yellow_concrete_stairs, yellow_poplar_leaves
yellow_wool_slab, yellow_wool_stairs
```

#### 26.3 新增物品（121 个）

```text
abandoned_camp_map, black_concrete_slab, black_concrete_stairs, black_cushion, black_wool_slab, black_wool_stairs, blue_concrete_slab, blue_concrete_stairs
blue_cushion, blue_wool_slab, blue_wool_stairs, brown_concrete_slab, brown_concrete_stairs, brown_cushion, brown_wool_slab, brown_wool_stairs
buried_ancient_city_map, buried_mineshaft_map, buried_treasure_map, buried_trial_chambers_map, cyan_concrete_slab, cyan_concrete_stairs, cyan_cushion, cyan_wool_slab
cyan_wool_stairs, desert_pyramid_map, desert_village_map, gray_concrete_slab, gray_concrete_stairs, gray_cushion, gray_wool_slab, gray_wool_stairs
green_concrete_slab, green_concrete_stairs, green_cushion, green_wool_slab, green_wool_stairs, jungle_pyramid_map, light_blue_concrete_slab, light_blue_concrete_stairs
light_blue_cushion, light_blue_wool_slab, light_blue_wool_stairs, light_gray_concrete_slab, light_gray_concrete_stairs, light_gray_cushion, light_gray_wool_slab, light_gray_wool_stairs
lime_concrete_slab, lime_concrete_stairs, lime_cushion, lime_wool_slab, lime_wool_stairs, magenta_concrete_slab, magenta_concrete_stairs, magenta_cushion
magenta_wool_slab, magenta_wool_stairs, ocean_monument_map, orange_concrete_slab, orange_concrete_stairs, orange_cushion, orange_poplar_leaves, orange_wool_slab
orange_wool_stairs, pink_concrete_slab, pink_concrete_stairs, pink_cushion, pink_wool_slab, pink_wool_stairs, plains_village_map, poplar_boat
poplar_button, poplar_chest_boat, poplar_door, poplar_fence, poplar_fence_gate, poplar_hanging_sign, poplar_log, poplar_planks
poplar_pressure_plate, poplar_sapling, poplar_shelf, poplar_sign, poplar_slab, poplar_stairs, poplar_trapdoor, poplar_wood
purple_concrete_slab, purple_concrete_stairs, purple_cushion, purple_wool_slab, purple_wool_stairs, red_concrete_slab, red_concrete_stairs, red_cushion
red_poplar_leaves, red_shrub, red_wool_slab, red_wool_stairs, savanna_village_map, shelf_mushroom, snowy_village_map, straw_bed
stripped_poplar_log, stripped_poplar_wood, swamp_hut_map, taiga_village_map, warm_ocean_ruins_map, white_concrete_slab, white_concrete_stairs, white_cushion
white_wool_slab, white_wool_stairs, woodland_mansion_map, yellow_concrete_slab, yellow_concrete_stairs, yellow_cushion, yellow_poplar_leaves, yellow_wool_slab
yellow_wool_stairs
```


#### 3.17.4 可复现提取命令与过滤器

以下脚本可从官方报告与 26.4.1 服务端内层 jar 复现 ID 清单、筛选任意家族或数据类别：


```python
import json, zipfile

# 官方报告与内层服务端 jar（本地验证副本位于被忽略目录 .work/ 下）
REG = json.load(open('.work/reports/reports/registries.json', encoding='utf-8'))
JAR = zipfile.ZipFile('.work/bundler/versions/26.4.1/server-26.4.1.jar')

def reg_paths(name):
    return sorted(k.split(':', 1)[1] for k in REG[name]['entries'])

def jar_rel(prefix, suffix):
    return sorted(n[len(prefix):-len(suffix)] for n in JAR.namelist()
                  if n.startswith(prefix) and n.endswith(suffix))

blocks = reg_paths('minecraft:block')
items = reg_paths('minecraft:item')
# 例：按家族前缀筛选（可替换为任意前缀/正则）
oak = [b for b in blocks if b.startswith('oak_')]
copper_items = [i for i in items if 'copper' in i.split('_')]
# 例：按官方数据文件筛选
biomes = jar_rel('data/minecraft/worldgen/biome/', '.json')
damage_types = jar_rel('data/minecraft/damage_type/', '.json')
recipes = jar_rel('data/minecraft/recipe/', '.json')

```

家族聚合函数（与附录 A 完全一致）：


```python
# 家族聚合规则（用于本清单“家族”口径，非官方分类）
COLORS = ['white','orange','magenta','light_blue','yellow','lime','pink','gray',
          'light_gray','cyan','purple','blue','brown','green','red','black']
COLOR_SUFFIX = {'wool','carpet','concrete','concrete_powder','terracotta','glazed_terracotta',
                'stained_glass','stained_glass_pane','shulker_box','bed','banner','wall_banner',
                'candle','wool_stairs','wool_slab','concrete_stairs','concrete_slab',
                'cushion','dye','harness'}
WOODS = ['dark_oak','pale_oak','oak','spruce','birch','jungle','acacia','mangrove',
         'cherry','bamboo','crimson','warped','poplar']
LEAD = {'polished','chiseled','smooth','cut','cracked','mossy','infested','stripped',
        'dead','small','large','tall'}

def family(p):
    for c in COLORS:
        if p.startswith(c + '_'):
            rest = p[len(c) + 1:]
            if rest in COLOR_SUFFIX:
                return 'color:' + rest
            p = rest
            break
    for w in WOODS:
        if p == w or p.startswith(w + '_') or p.startswith('stripped_' + w + '_'):
            return 'wood:' + w
    if 'copper' in p.split('_'):
        return 'copper'
    if p.startswith('potted_'):
        return 'potted'
    toks = p.split('_')
    while len(toks) > 1 and toks[0] in LEAD:
        toks = toks[1:]
    return toks[0]

```

按家族筛选官方方块/物品的示例：


```python
blocks = reg_paths('minecraft:block')
items = reg_paths('minecraft:item')
oak_blocks = [b for b in blocks if family(b) == 'wood:oak']
copper_items = [i for i in items if family(i) == 'copper']

```

按 `(类型, 路径)` 筛选官方标签的示例：


```python
def official_tags():
    out = set()
    for n in JAR.namelist():
        if not (n.startswith('data/minecraft/tags/') and n.endswith('.json')):
            continue
        seg = n[len('data/minecraft/tags/'):-5].split('/')
        if seg[0] == 'worldgen':
            out.add('worldgen/' + seg[1] + ':' + '/'.join(seg[2:]))
        else:
            out.add(seg[0] + ':' + '/'.join(seg[1:]))
    return out

ore_tags = sorted(t for t in official_tags() if t.startswith('block:') and 'ore' in t)

```


## 4. 当前仓库实现登记清单（内置 `mods:*`）

### 4.1 实现结构与命名空间

- 包结构与资源命名空间：`modvoxel.base`（CORE）、`modvoxel.kit`（LIBRARY，无描述符）与 21 个 THEME 内容家族 `modvoxel.color`、`modvoxel.copper`、`modvoxel.wood`、`modvoxel.stone`、`modvoxel.deepslate`、`modvoxel.tuff`、`modvoxel.dripstone`、`modvoxel.nether_stone`、`modvoxel.sandstone`、`modvoxel.ocean_blocks`、`modvoxel.end_blocks`、`modvoxel.amethyst`、`modvoxel.sculk`、`modvoxel.earth`、`modvoxel.minerals`、`modvoxel.equipment`、`modvoxel.farming`、`modvoxel.flora`、`modvoxel.workstations`、`modvoxel.biomes`、`modvoxel.deepfreeze`。各可加载包的方块、物品、配方、战利品表、生物群系与实体登记在其描述符 ID 命名空间下；共享标签词汇（如 `planks`、`ores`、`ice` 等）保留在 `modvoxel.base` 命名空间以保持跨模组配方与行为兼容。所有定义均由项目独立编写，不携带原版资源文件。
- 核心登记与内容家族文件：
  - `mods:base`（CORE，`partial`）：`BaseMod.java` 登记起始方块/物品（含 `lava`、`obsidian`）、水/熔岩 `Fluid` 与两条流体标签、`starter` 维度与共享标签词汇；`ParityContent.java` 在 `modvoxel.base` 命名空间保留未迁移官方路径的占位基线（blocks/items/block_entities/entities/effects/enchantments/menus/particles/sounds/cooking）；`FluidInteractions.java` 实现水/熔岩接触反应；`ParityBlockEntities.java` 提供共享方块实体类型/工厂。
  - `mods:kit`（LIBRARY，`complete`）：`ContentCatalog.java`、`Shapes.java`、`BaseBlockShapes.java`、`FamilySupport.java`、`ContentIds.java` 与 `MigrationHelpers.java` 提供幂等登记、形状/碰撞/轮廓约定和跨命名空间 ID 查询；`BlockBehaviorEngine` 提供门/活板门/栅栏门、按钮/压力板、连接状态、植物支撑、重力、作物/树苗生长等通用行为；`OreVeinFeature` 提供矿脉生成；`ResourceTsv`/`ShapeTable` 提供严格表解析；由 `ModClassLoader` 与文件/预加载模组共享，不引入模组间直接类引用。
  - `mods:color`：`ColorContent` 登记 16 种颜色的羊毛、地毯、混凝土、混凝土粉末、陶瓦、带釉陶瓦、染色玻璃与玻璃板、蜡烛、旗帜、床、潜影盒、羊毛/混凝土台阶楼梯与染料。
  - `mods:copper`：`CopperContent` 登记铜的 4 个氧化阶段与 4 个打蜡变体（96 方块）、铜矿脉对及合成/切石/打蜡配方。
  - `mods:wood`：`WoodContent` 登记 13 个木材家族（`oak`、`spruce`、`birch`、`jungle`、`acacia`、`dark_oak`、`mangrove`、`cherry`、`pale_oak`、`crimson`、`warped`、`bamboo`、`poplar`）。
  - `mods:stone`、`mods:deepslate`、`mods:tuff`、`mods:dripstone`、`mods:nether_stone`、`mods:sandstone`、`mods:ocean_blocks`、`mods:end_blocks`、`mods:amethyst`、`mods:sculk`、`mods:earth`：分别登记石质/深板岩/凝灰岩/滴水石/下界石材/砂岩/海洋/末地/紫水晶/幽匿/土壤内容家族。
  - `mods:minerals`、`mods:equipment`、`mods:farming`、`mods:flora`、`mods:workstations`：分别登记矿物与矿脉（7 组主世界矿）、工具/盔甲/装备、作物/食物/烹饪、植物/花卉、工作站/容器/实用方块。
  - `mods:biomes`：`BiomesContent`/`ClimateBiomeSource` 提供确定性二维气候生物群系源（注册键 `modvoxel.base:starter`）与主世界群系数据。
  - `mods:deepfreeze`：`DeepFreezeMod`/`DeepFreezeContent` 登记 Deep Freeze 主题内容、冰/方解石/雪家族、唱片机/唱片箱、Frostbite/ice_ball 实体、Freezing 状态效果、`cold_peaks`/`ice_caves` 生物群系与切石配方；`DeepFreezeFeatures` 生成冷暖洞穴/矿囊；定义 `modvoxel.deepfreeze:jukebox_song` 与 `modvoxel.deepfreeze:sulfur_cube_archetype` 两个自定义注册表类型；`FrostbiteRuntime`、`FreezingBehavior`、`JukeboxPlaylist` 提供运行时行为。
- 行为实现文件（不直接增加注册条目，供行为测试与事件挂钩使用）：`FreezingBehavior.java`、`FrostbiteEntity.java`、`FrostbiteRuntime.java`、`DeepFreezeFeatures.java`、`JukeboxPlaylist.java`、`mods:kit` 的 `BlockBehaviorEngine.java`、`OreVeinFeature.java`。

### 4.2 当前注册计数


| 当前注册表/类型 | 当前注册数 | 官方对应类别 | 官方分母 | 路径匹配数 | 覆盖率 |
| --- | --- | --- | --- | --- | --- |
| 方块 `Registries.BLOCK` | 1314 | 官方 `minecraft:block` | 1311 | 1311 | 100.00% |
| 物品 `Registries.ITEM` | 1691 | 官方 `minecraft:item` | 1686 | 1686 | 100.00% |
| 实体类型 `Registries.ENTITY_TYPE` | 164 | 官方 `minecraft:entity_type` | 163 | 163 | 100.00% |
| 状态效果 `Registries.MOB_EFFECT` | 42 | 官方 `minecraft:mob_effect` | 41 | 41 | 100.00% |
| 声音事件 `Registries.SOUND_EVENT` | 2051 | 官方 `minecraft:sound_event` | 2049 | 2049 | 100.00% |
| 方块实体类型 `Registries.BLOCK_ENTITY_TYPE` | 56 | 官方 `minecraft:block_entity_type` | 49 | 49 | 100.00% |
| 配方 `Registries.RECIPE` | 1079 | 官方配方文件 ID | 2107 | 994 | 47.18% |
| 战利品表 `Registries.LOOT_TABLE` | 1224 | 官方战利品表文件 ID | 1473 | 1158 | 78.62% |
| 生物群系 `Registries.BIOME` | 69 | 官方 `worldgen/biome` | 68 | 68 | 100.00% |
| 维度 `Registries.DIMENSION` | 3 | 官方维度类型 4 项（`the_end` 路径同名） | 4 | 1 | 25.00% |
| 附魔 `Registries.ENCHANTMENT` | 44 | 官方 `enchantment/*.json` | 43 | 43 | 100.00% |
| 粒子 `Registries.PARTICLE` | 129 | 官方 `minecraft:particle_type` | 128 | 128 | 100.00% |
| 菜单 `Registries.MENU` | 27 | 官方 `minecraft:menu` | 26 | 26 | 100.00% |
| 自定义 `jukebox_song` | 1 | 官方 `jukebox_song/*.json` | 23 | 1 | 4.35% |
| 自定义 `sulfur_cube_archetype` | 1 | 官方 `sulfur_cube_archetype/*.json` | 13 | 1 | 7.69% |
| 标签键 `TagRegistry` | 218 | 官方 tags 目录（`(类型, 路径)` 规范化） | 917 | 190 | 20.72% |
| 标签绑定（tag→成员） | 2728 | 辅助计数，不参与覆盖率分母 | — | — | — |


标签键共 **218** 个（20.72% 命中官方键），对应 **2728** 条标签绑定；按类型汇总如下：


| 标签类型 | 标签键数 | 官方键匹配数 | 自定义/未匹配数 | 绑定数 |
| --- | --- | --- | --- | --- |
| block | 106 | 97 | 9 | 1401 |
| entity_type | 2 | 2 | 0 | 2 |
| fluid | 2 | 2 | 0 | 2 |
| item | 108 | 89 | 19 | 1323 |
| 合计 | 218 | 190 | 28 | 2728 |


引擎扩展注册表：`modvoxel:block_entity_factory`（17 项）、`modvoxel:fluid`（2 项）、`modvoxel:biome_source`（1 项）、`modvoxel:dimension`（1 项）、`modvoxel.deepfreeze:jukebox_song`（1 项）、`modvoxel.deepfreeze:sulfur_cube_archetype`（1 项）。`modvoxel:block_entity_factory` 的 17 项对应 `chest`、`trapped_chest`、`ender_chest`、`barrel`、`shulker_box`、`hopper`、`dispenser`、`dropper`（箱式容器）、`furnace`、`blast_furnace`、`smoker`（炉式站点）、`sign`、`hanging_sign` 及 `cauldron`、`lava_cauldron`、`powder_snow_cauldron`、`water_cauldron`；`modvoxel:fluid` 的 2 项为 `water`、`lava`；`modvoxel:biome_source` 及 `modvoxel:dimension` 各一项为 `starter`。


### 4.3 当前注册内容摘要

当前方块与物品数量较大（1314 个方块、1691 个物品、1079 个配方、1224 个战利品表、218 个标签键与 2728 条标签绑定），本文档不内联全部 ID；以下按家族、生物群系、方块实体与标签类型给出摘要。任何家族的完整 ID 列表可按 3.17.4 的脚本从当前注册表导出或按 `family()` 规则筛选。

#### 4.3.1 方块与物品家族摘要


| 当前家族键（规则同 3.17.1） | 当前方块数 | 当前物品数 |
| --- | --- | --- |
| copper | 117 | 132 |
| deepslate | 24 | 24 |
| stone | 22 | 28 |
| wood:poplar | 22 | 22 |
| wood:warped | 22 | 21 |
| wood:mangrove | 21 | 21 |
| wood:bamboo | 21 | 20 |
| wood:jungle | 20 | 21 |
| wood:acacia | 20 | 20 |
| wood:birch | 20 | 20 |
| wood:cherry | 20 | 20 |
| wood:crimson | 21 | 19 |
| wood:dark_oak | 20 | 20 |
| wood:oak | 20 | 20 |
| wood:pale_oak | 20 | 20 |
| wood:spruce | 20 | 20 |
| potted | 39 | 0 |
| blackstone | 16 | 16 |
| nether | 17 | 18 |
| color:banner | 16 | 16 |
| color:bed | 16 | 16 |
| color:candle | 16 | 16 |
| color:carpet | 16 | 16 |
| color:concrete | 16 | 16 |
| color:concrete_powder | 16 | 16 |
| color:concrete_slab | 16 | 16 |
| color:concrete_stairs | 16 | 16 |
| color:glazed_terracotta | 16 | 16 |
| color:shulker_box | 16 | 16 |
| color:stained_glass | 16 | 16 |
| color:stained_glass_pane | 16 | 16 |
| color:terracotta | 16 | 16 |
| color:wool | 16 | 16 |
| color:wool_slab | 16 | 16 |
| color:wool_stairs | 16 | 16 |
| sulfur | 14 | 16 |
| sandstone | 14 | 14 |
| tuff | 14 | 14 |
| iron | 6 | 21 |
| calcite | 13 | 13 |
| cinnabar | 13 | 13 |
| music | 0 | 23 |
| candle | 18 | 1 |
| quartz | 9 | 10 |
| cobblestone | 9 | 9 |
| bundle | 0 | 17 |
| diamond | 2 | 15 |
| end | 9 | 8 |
| netherite | 1 | 16 |
| color:cushion | 0 | 16 |
| color:dye | 0 | 16 |
| color:harness | 0 | 16 |
| color:wall_banner | 16 | 0 |
| fire | 9 | 7 |
| golden | 1 | 15 |
| prismarine | 7 | 9 |
| 其余 420 个家族合计 | 401 | 687 |


当前共有 **476** 个家族（按 3.17.1 规则）；上表列出方块+物品 ≥ 16 的 56 个家族，其余 420 个家族合计方块 401、物品 687。


#### 4.3.2 生物群系（69 个）

```text
badlands, bamboo_jungle, basalt_deltas, beach, birch_forest, cherry_grove, cold_ocean, cold_peaks
crimson_forest, dappled_forest, dark_forest, deep_cold_ocean, deep_dark, deep_frozen_ocean, deep_lukewarm_ocean, deep_ocean
desert, dripstone_caves, end_barrens, end_highlands, end_midlands, eroded_badlands, flower_forest, forest
frozen_ocean, frozen_peaks, frozen_river, grove, ice_caves, ice_spikes, jagged_peaks, jungle
lukewarm_ocean, lush_caves, mangrove_swamp, meadow, mushroom_fields, nether_wastes, ocean, old_growth_birch_forest
old_growth_pine_taiga, old_growth_spruce_taiga, pale_garden, plains, river, savanna, savanna_plateau, small_end_islands
snowy_beach, snowy_plains, snowy_slopes, snowy_taiga, soul_sand_valley, sparse_jungle, stony_peaks, stony_shore
sulfur_caves, sunflower_plains, swamp, taiga, the_end, the_void, warm_ocean, warped_forest
windswept_forest, windswept_gravelly_hills, windswept_hills, windswept_savanna, wooded_badlands
```

#### 4.3.3 方块实体类型（56 个）

```text
banner, barrel, beacon, bed, beehive, bell, blast_furnace, brewing_stand
brushable_block, cache, calibrated_sculk_sensor, campfire, cauldron, chest, chiseled_bookshelf, command_block, comparator
conduit, copper_golem_statue, crafter, creaking_heart, daylight_detector, decorated_pot, disc_chest, dispenser
dropper, enchanting_table, end_gateway, end_portal, ender_chest, furnace, hanging_sign, hopper
jigsaw, jukebox, lava_cauldron, lectern, mob_spawner, piston, potent_sulfur, powder_snow_cauldron
sculk_catalyst, sculk_sensor, sculk_shrieker, shelf, shulker_box, sign, skull, smoker
structure_block, test_block, test_instance_block, trapped_chest, trial_spawner, vault, water_cauldron
```

#### 4.3.4 自定义/未匹配标签键（28 个）

`block:bamboo_logs`, `block:carpets`, `block:crimson_logs`, `block:deepslate_ores`, `block:hanging_signs`, `block:stone_ores`, `block:tall_flowers`, `block:warped_logs`, `block:wooden_fence_gates`, `item:bamboo_logs`, `item:carpets`, `item:crimson_logs`, `item:crops`, `item:deepslate_ores`, `item:equipment/chest`, `item:equipment/feet`, `item:equipment/head`, `item:equipment/legs`, `item:fuels`, `item:ice`, `item:mineable/pickaxe`, `item:music_discs`, `item:pressure_plates`, `item:seeds`, `item:sticks`, `item:stone_ores`, `item:tall_flowers`, `item:warped_logs`


#### 4.3.5 其它小型注册表

实体类型（164）：除自定义 `drift_cube` 外，`item`、`frostbite`、`ice_ball` 及 160 个官方路径实体均已注册；状态效果（42）：除自定义 `steady_step` 外，`freezing` 及 40 个官方路径效果均已注册；声音事件（2051）：`block_break`、`block_place` 及 2049 个官方路径声音事件；附魔（44）：自定义 `sure_grip` 及 43 个官方路径附魔；粒子（129）：自定义 `ember_mote` 及 128 个官方路径粒子；菜单（27）：自定义 `inventory` 及 26 个官方路径菜单；方块实体类型（56）：49 个官方路径及自定义 `bed`、`cache`、`disc_chest`、`cauldron`、`lava_cauldron`、`powder_snow_cauldron`、`water_cauldron`；维度（3）：`starter`、`nether`、`the_end`（`the_end` 路径匹配官方维度类型）；唱片曲目（1）：`flurry`；硫磺立方体原型（1）：`cold`；流体（2）：`lava`、`water`。

#### 4.3.6 配方与战利品表摘要

配方 1079 个（烹饪 51 个、切石 95 个，其余为有序/无序合成与特殊配方）；战利品表 1224 个；其中路径匹配官方分别为 994 个与 1158 个，未匹配自定义 ID 的完整清单见 5.1 节。



### 4.4 当前实现与 2026 年掉落的对应情况

1. **26.4 Deep Freeze（ID 路径层面）**：25/25 方块、28/28 物品、2/2 新增实体类型（`frostbite`、`ice_ball`）、1/1 状态效果（`freezing`）、1/1 生物群系（`ice_caves`）、1/1 硫磺立方体原型（`cold`）、1/1 唱片曲目（`flurry`）及粒子 `freezing` 均已注册对应官方路径；进度 `adventure/what_goes_around_comes_around` 未注册；26.4 相关 52 个官方配方中 21 个路径匹配。
2. **2026 年各掉落新增内容覆盖**：26.1：方块 2/2、物品 1/1；26.2：方块 28/28、物品 31/31；26.3：方块 90/90、物品 121/121；26.4：方块 25/25、物品 28/28。26.1–26.4 的新增方块与物品路径均已补齐；行为、配方与战利品表覆盖仍不完整。
3. **主世界与主题扩展内容**：当前注册总量为 1314 方块、1691 物品、1079 配方（烹饪 51、切石 95）、1224 战利品表、69 生物群系、56 方块实体类型、218 个标签键与 2728 条标签绑定；覆盖 13 个木材家族、16 色染色族、铜的 4 个氧化阶段与打蜡变体、石头/深板岩/凝灰岩/滴水石/黑石/玄武岩/砂岩/海晶石/紫珀/紫水晶/幽匿/矿物块与矿石、作物/花卉/食物/工作站点/工具/盔甲，以及 69 个生物群系（68 个命中官方路径，1 个自定义 `cold_peaks`）。23 个包在 `content/packs/*.json` 中显式声明 `kind`/`status`/`contentScopes`/`originUpdates`/`requires`，目标 `content/targets/26.4.1.json` 为 `migration`。
4. **当前匹配概况**：方块 1311/1311（100.00%）、物品 1686/1686（100.00%）、配方 994/2107（47.18%）、战利品表 1158/1473（78.62%）、生物群系 68/68（100.00%）、实体类型 163/163（100.00%）、方块实体类型 49/49（100.00%）、标签键 190/917（20.72%）。
5. **行为实现概况**：`mods:kit` 的 `BlockBehaviorEngine` 提供门/活板门/栅栏门开关、按钮与压力板复位、栅栏与墙体连接、植物支撑破坏、沙/红沙/砂砾/滴水石重力、作物与树苗随机刻生长；`mods:base` 提供 `sign`、`hanging_sign`、`barrel`、`shulker_box`、`bed`、`campfire`、`blast_furnace`、`smoker` 共享方块实体类型，`ParityBlockEntities` 补齐其余官方路径并与既有 `chest`、`furnace` 共同覆盖 49 个官方方块实体类型；`mods:workstations` 提供 `cauldron`、`lava_cauldron`、`powder_snow_cauldron`、`water_cauldron` 炼药锅方块实体类型，`mods:deepfreeze` 提供 `jukebox` 与自定义 `disc_chest`，另有自定义 `cache`，共同构成 56 个方块实体类型；`mods:biomes` 的 `ClimateBiomeSource` 与 `mods:deepfreeze` 的 `DeepFreezeFeatures` 提供确定性气候群系选择、69 个生物群系定义、冷暖洞穴与矿脉生成。
6. **自定义与官方路径的关系**：当前非官方路径包括 3 个方块（`disc_chest`、`glacial_ore`、`soulshale`）、5 个物品（`disc_chest`、`frosted_ice`、`glacial_ore`、`lava`、`soulshale`）、1 个实体类型（`drift_cube`）、1 个状态效果（`steady_step`）、1 个附魔（`sure_grip`）、1 个粒子类型（`ember_mote`）、2 个声音事件（`block_break`、`block_place`）、1 个菜单（`inventory`）、1 个生物群系（`cold_peaks`）、7 个方块实体类型（`bed`、`cache`、`disc_chest`、`cauldron`、`lava_cauldron`、`powder_snow_cauldron`、`water_cauldron`）、2 个维度（`starter`、`nether`；`the_end` 路径匹配官方维度类型）、85 个配方、66 个战利品表路径（含 `chests/camp`、`chests/ruin`、`chests/temple`、`chests/trial_entrance`、`chests/village_house`、`chests/desert_temple`、`chests/end_ship_treasure`、`chests/monument` 等）与 28 个自定义标签键；它们独立注册且不计入官方路径匹配。`jukebox_song:flurry` 与 `sulfur_cube_archetype:cold` 命中官方路径。
7. **官方路径仍为 0 的类别**：药水、伤害类型、进度、结构类型、结构模板、结构集、游戏规则、根命令；维度类型仅 `the_end` 路径匹配，其余官方维度类型未覆盖。第三波已在引擎/网络提供原创的药水定义、附魔/酿造运行时、进度、16 条游戏规则与 28 条命令运行时，但这些不是官方 ID/数据注册，官方路径计数仍为 0；伤害类型、结构与官方完整数据模型仍待补齐。


## 5. 覆盖对比、实现优先级与验收标准

### 5.1 官方与当前实现覆盖对比


| 类别 | 官方 O | 当前注册总数 | 路径匹配 M | 官方未覆盖（O−M） | 覆盖率 M/O | 官方来源/筛选 |
| --- | --- | --- | --- | --- | --- | --- |
| 方块 | 1311 | 1314 | 1311 | 0 | 100.00% | `registries.json` → `minecraft:block` |
| 方块实体类型 | 49 | 56 | 49 | 0 | 100.00% | `registries.json` → `minecraft:block_entity_type` |
| 物品 | 1686 | 1691 | 1686 | 0 | 100.00% | `registries.json` → `minecraft:item` |
| 实体类型 | 163 | 164 | 163 | 0 | 100.00% | `registries.json` → `minecraft:entity_type` |
| 状态效果 | 41 | 42 | 41 | 0 | 100.00% | `registries.json` → `minecraft:mob_effect` |
| 药水 | 48 | 0 | 0 | 48 | 0.00% | `registries.json` → `minecraft:potion` |
| 附魔 | 43 | 44 | 43 | 0 | 100.00% | 服务端 jar `data/minecraft/enchantment/*.json` |
| 伤害类型 | 51 | 0 | 0 | 51 | 0.00% | 服务端 jar `data/minecraft/damage_type/*.json` |
| 粒子类型 | 128 | 129 | 128 | 0 | 100.00% | `registries.json` → `minecraft:particle_type` |
| 声音事件 | 2049 | 2051 | 2049 | 0 | 100.00% | `registries.json` → `minecraft:sound_event` |
| 菜单 | 26 | 27 | 26 | 0 | 100.00% | `registries.json` → `minecraft:menu` |
| 生物群系 | 68 | 69 | 68 | 0 | 100.00% | 服务端 jar `data/minecraft/worldgen/biome/*.json` |
| 维度类型 | 4 | 1（`Registries.DIMENSION` 的 `the_end`；共 3 项） | 1 | 3 | 25.00% | 服务端 jar `data/minecraft/dimension_type/*.json` |
| 配方 | 2107 | 1079 | 994 | 1113 | 47.18% | 服务端 jar `data/minecraft/recipe/**/*.json` |
| 进度 | 1919 | 0 | 0 | 1919 | 0.00% | 服务端 jar `data/minecraft/advancement/**/*.json` |
| 战利品表 | 1473 | 1224 | 1158 | 315 | 78.62% | 服务端 jar `data/minecraft/loot_table/**/*.json` |
| 结构类型 | 52 | 0 | 0 | 52 | 0.00% | 服务端 jar `data/minecraft/worldgen/structure/*.json` |
| 结构模板 | 1511 | 0 | 0 | 1511 | 0.00% | 服务端 jar `data/minecraft/structure/**/*.nbt` |
| 结构集 | 21 | 0 | 0 | 21 | 0.00% | 服务端 jar `data/minecraft/worldgen/structure_set/*.json` |
| 硫磺立方体原型 | 13 | 1 | 1 | 12 | 7.69% | 服务端 jar `data/minecraft/sulfur_cube_archetype/*.json` |
| 唱片曲目 | 23 | 1 | 1 | 22 | 4.35% | 服务端 jar `data/minecraft/jukebox_song/*.json` |
| 游戏规则 | 59 | 0 | 0 | 59 | 0.00% | `registries.json` → `minecraft:game_rule` |
| 根命令 | 94 | 0 | 0 | 94 | 0.00% | `commands.json` → `children` |
| 标签（tag 键） | 917 | 218 | 190 | 727 | 20.72% | 服务端 jar `data/minecraft/tags/**/*.json`（按 `(类型, 路径)` 规范化） |


说明：标签另有 **2728** 条 `tag → 成员` 绑定，作为辅助计数记录，不改变标签键覆盖率分母。当前实现中不在官方路径集合内的自定义/未匹配 ID（标签行按标签键计数）：


| 类别 | 自定义/未匹配数量 | 当前实现中不在官方路径集合内的 ID |
| --- | --- | --- |
| 方块 | 3 | `disc_chest`, `glacial_ore`, `soulshale` |
| 方块实体类型 | 7 | `bed`, `cache`, `disc_chest`, `cauldron`, `lava_cauldron`, `powder_snow_cauldron`, `water_cauldron` |
| 物品 | 5 | `disc_chest`, `frosted_ice`, `glacial_ore`, `lava`, `soulshale` |
| 实体类型 | 1 | `drift_cube` |
| 状态效果 | 1 | `steady_step` |
| 附魔 | 1 | `sure_grip` |
| 粒子类型 | 1 | `ember_mote` |
| 声音事件 | 2 | `block_break`, `block_place` |
| 菜单 | 1 | `inventory` |
| 生物群系 | 1 | `cold_peaks` |
| 维度（`Registries.DIMENSION`） | 3 | `starter`, `nether`, `the_end` |
| 配方 | 85 | `ancient_debris_blasting`, `ancient_debris_smelting`, `blast_iron_ore`, `carved_pumpkin`, `chainmail_boots`, `chainmail_chestplate`, `chainmail_helmet`, `chainmail_leggings`, `chiseled_soulshale`, `clay_ball`, `coal_from_coal_block`, `copper_ingot_from_copper_block`, `diamond_from_diamond_block`, `dirt_path`, `disc_chest`, `emerald_from_emerald_block`, `exposed_copper_bars`, `exposed_copper_chain`, `exposed_copper_door`, `exposed_copper_trapdoor`, `exposed_lightning_rod`, `lapis_lazuli_from_lapis_block`, `leather_from_rotten_flesh`, `mossy_cobblestone`, `mossy_stone_bricks`, `nether_gold_ore_blasting`, `nether_gold_ore_smelting`, `nether_quartz_ore_blasting`, `nether_quartz_ore_smelting`, `netherite_axe`, `netherite_boots`, `netherite_chestplate`, `netherite_helmet`, `netherite_hoe`, `netherite_leggings`, `netherite_pickaxe`, `netherite_shovel`, `netherite_sword`, `oxidized_copper_bars`, `oxidized_copper_chain`, `oxidized_copper_door`, `oxidized_copper_trapdoor`, `oxidized_lightning_rod`, `pointed_dripstone`, `red_dye_from_red_tulip`, `redstone_from_redstone_block`, `smelt_cobblestone_stone`, `smelt_copper_ore`, `smelt_deepslate_copper_ore`, `smelt_deepslate_emerald_ore`, `smelt_deepslate_gold_ore`, `smelt_deepslate_iron_ore`, `smelt_emerald_ore`, `smelt_gold_ore`, `smelt_iron_ore`, `smelt_log_charcoal`, `smelt_raw_copper`, `smelt_raw_gold`, `smelt_raw_iron`, `smelt_sand_glass`, `smoke_beef`, `stick_from_planks`, `stonecut_calcite_pillar`, `stonecut_calcite_slab`, `stonecut_calcite_stairs`, `stonecut_calcite_wall`, `stonecut_packed_ice_bricks_chiseled`, `stonecut_packed_ice_bricks_slab`, `stonecut_packed_ice_bricks_stairs`, `stonecut_packed_ice_bricks_wall`, `stonecut_polished_calcite_bricks_slab`, `stonecut_polished_calcite_bricks_stairs`, `stonecut_polished_calcite_bricks_wall`, `stonecut_polished_calcite_slab`, `stonecut_polished_calcite_stairs`, `stonecut_polished_calcite_wall`, `sugar`, `torch_from_stick_and_planks`, `weathered_copper_bars`, `weathered_copper_chain`, `weathered_copper_door`, `weathered_copper_trapdoor`, `weathered_lightning_rod`, `white_dye_from_oxeye_daisy`, `white_dye_from_white_tulip` |
| 战利品表 | 66 | `blocks/acacia_wall_hanging_sign`, `blocks/acacia_wall_sign`, `blocks/bamboo_wall_hanging_sign`, `blocks/bamboo_wall_sign`, `blocks/barrier`, `blocks/bedrock`, `blocks/birch_wall_hanging_sign`, `blocks/birch_wall_sign`, `blocks/black_wall_banner`, `blocks/blue_wall_banner`, `blocks/brown_wall_banner`, `blocks/chain_command_block`, `blocks/cherry_wall_hanging_sign`, `blocks/cherry_wall_sign`, `blocks/command_block`, `blocks/crimson_wall_hanging_sign`, `blocks/crimson_wall_sign`, `blocks/cyan_wall_banner`, `blocks/dark_oak_wall_hanging_sign`, `blocks/dark_oak_wall_sign`, `blocks/disc_chest`, `blocks/end_portal_frame`, `blocks/glacial_ore`, `blocks/gray_wall_banner`, `blocks/green_wall_banner`, `blocks/jigsaw`, `blocks/jungle_wall_hanging_sign`, `blocks/jungle_wall_sign`, `blocks/lava`, `blocks/light`, `blocks/light_blue_wall_banner`, `blocks/light_gray_wall_banner`, `blocks/lime_wall_banner`, `blocks/magenta_wall_banner`, `blocks/mangrove_wall_hanging_sign`, `blocks/mangrove_wall_sign`, `blocks/oak_wall_hanging_sign`, `blocks/oak_wall_sign`, `blocks/orange_wall_banner`, `blocks/pale_oak_wall_hanging_sign`, `blocks/pale_oak_wall_sign`, `blocks/pink_wall_banner`, `blocks/poplar_wall_hanging_sign`, `blocks/poplar_wall_sign`, `blocks/purple_wall_banner`, `blocks/red_wall_banner`, `blocks/repeating_command_block`, `blocks/soulshale`, `blocks/spruce_wall_hanging_sign`, `blocks/spruce_wall_sign`, `blocks/structure_block`, `blocks/structure_void`, `blocks/test_block`, `blocks/test_instance_block`, `blocks/warped_wall_hanging_sign`, `blocks/warped_wall_sign`, `blocks/white_wall_banner`, `blocks/yellow_wall_banner`, `chests/camp`, `chests/desert_temple`, `chests/end_ship_treasure`, `chests/monument`, `chests/ruin`, `chests/temple`, `chests/trial_entrance`, `chests/village_house` |
| 标签键 | 28 | `block:bamboo_logs`, `block:carpets`, `block:crimson_logs`, `block:deepslate_ores`, `block:hanging_signs`, `block:stone_ores`, `block:tall_flowers`, `block:warped_logs`, `block:wooden_fence_gates`, `item:bamboo_logs`, `item:carpets`, `item:crimson_logs`, `item:crops`, `item:deepslate_ores`, `item:equipment/chest`, `item:equipment/feet`, `item:equipment/head`, `item:equipment/legs`, `item:fuels`, `item:ice`, `item:mineable/pickaxe`, `item:music_discs`, `item:pressure_plates`, `item:seeds`, `item:sticks`, `item:stone_ores`, `item:tall_flowers`, `item:warped_logs` |


### 5.2 未实现官方类别与缺口

1. **零匹配与低覆盖类别**：`potion`（0/48）、`damage_type`（0/51）、`dimension_type`（1/4，`the_end` 路径匹配）、`advancement`（0/1919）、`structure`（0/52）、`structure_template`（0/1511）、`structure_set`（0/21）、`game_rule`（0/59）、`root_command`（0/94）。引擎已提供原创药水/附魔/酿造/进度/效果运行时、16 条游戏规则与 28 条命令（`MVXW v4`/`MVPL` v6 持久化），但这些不计入官方路径覆盖；伤害类型、结构与官方完整数据模型仍待补齐。
2. **低覆盖类别**：`recipe` 994/2107（47.18%）、`loot_table` 1158/1473（78.62%）、`sulfur_cube_archetype` 1/13（7.69%）、`jukebox_song` 1/23（4.35%）、`tag` 190/917（20.72%）。
3. **官方未覆盖数量（O−M）**：方块 0、方块实体类型 0、物品 0、实体类型 0、状态效果 0、药水 48、附魔 0、伤害类型 51、粒子类型 0、声音事件 0、菜单 0、生物群系 0、维度类型 3、配方 1113、进度 1919、战利品表 315、结构类型 52、结构模板 1511、结构集 21、硫磺立方体原型 12、唱片曲目 22、游戏规则 59、根命令 94、标签（tag） 727。
4. **规范提示**：当前内置 `mods:*` 的自定义路径见 5.1 节表列；这些路径不自动计入官方路径匹配，但各自有独立的注册与测试。标签方面 `block:deepslate_ores`、`block:stone_ores`、`item:fuels`、`item:equipment/*` 等为当前自定义标签键。若未来将某个自定义路径对齐官方，应同步迁移全部引用与测试并更新本文档计数。

### 5.3 建议实现优先级（按阶段推进）

1. **阶段 1：核心世界、地形与生物群系（门禁已达标）** — 生物群系 68/68（100.00%）、方块 1311/1311（100.00%）、物品 1686/1686（100.00%）、战利品表 1158/1473（78.62%）均超过阶段 1 阈值；已有 69 个生物群系定义与确定性气候群系源、冷暖洞穴与矿脉生成。剩余工作：数据驱动多噪声生物群系源、密度函数、噪声设置、放置特征、流体/方块状态属性、4 个维度类型与更完整的区块生成管线。
2. **阶段 2：生存方块与物品（门禁已达标）** — 方块 1311/1311（100.00%）、物品 1686/1686（100.00%）、配方 994/2107（47.18%）、战利品表 1158/1473（78.62%）、方块实体类型 49/49（100.00%）、标签 190/917（20.72%）均超过阶段 2 阈值；已有木材、石材、深板岩、染色族、铜族、矿物/矿石、作物、食物、工作站、铁/铜工具与盔甲等家族。剩余工作：补齐配方/战利品表/标签的行为与数据覆盖（当前官方未覆盖配方 1113、战利品表 315、标签 727）。
3. **阶段 3：生物、AI 与实体（未达标）** — 实体类型 163/163（100.00%）、状态效果 41/41（100.00%）的路径覆盖已达 100%；基础物种 AI/自然生成、经验球、经验修补与状态效果运行时已实现，但伤害类型 0/51、官方药水 0/48 尚未注册；需要补齐官方数据、完整实体 AI 与属性修饰器行为。
4. **阶段 4：工作站与红石（未达标）** — 方块实体类型 49/49（100.00%）与菜单 26/26（100.00%）的路径覆盖已达 100%，配方 994/2107（47.18%）已超过 45% 阈值；已有 56 个方块实体类型（49 个官方路径及自定义 `bed`、`cache`、`disc_chest`、`cauldron`、`lava_cauldron`、`powder_snow_cauldron`、`water_cauldron`，含 `sign`、`hanging_sign`、`barrel`、`shulker_box`、`campfire`、`blast_furnace`、`smoker` 等）与工作站点内容；红石引擎已实现线路、活塞、侦测器、比较器/中继器、漏斗、投掷器/发射器、幽匿感测体等核心行为（见 `gameplay.md`），仍缺部分动画/交互界面与官方数据行为对齐。
5. **阶段 5：下界、末地与结构（未达标）** — 生物群系 68/68（100.00%）与物品 1686/1686（100.00%）的路径覆盖已达 100%；本地世界组已有 3 个原创维度与传送门链接，但官方结构类型 0/52、结构模板 0/1511、维度类型 0/4 仍未注册；需要补齐 52 个官方结构类型及结构集、1511 个官方结构模板、官方维度类型、Boss 与末影龙战斗、试炼密室与远古城市等官方数据。
6. **阶段 6：附魔、酿造、村民交易与进度（未达标）** — 附魔 43/43 的路径覆盖已达 100%，战利品表 1158/1473（78.62%）已超过阶段 6 的 75% 阈值；原创附魔效果、附魔台/酿造台、药水（48 定义）、13 职业村民/流浪商人交易、袭击与 7 条基础进度运行时已实现（见 `gameplay.md`），但官方药水 0/48、官方进度 0/1919、配方 994/2107（47.18%）仍低于门槛；需要补齐官方进度/药水数据、官方交易定义及剩余配方。
7. **阶段 7：声音、界面、命令与规则（未达标）** — 声音事件 2049/2049、菜单 26/26、粒子 128/128 的路径覆盖已达 100%；原创 16 条游戏规则、28 条服务端命令/本地命令与界面交互已实现，但官方游戏规则 0/59、根命令 0/94 尚未注册；需要补齐官方规则/命令数据与剩余参数/权限行为，并最终补齐全部官方标签，使第 2 节全部官方类别达到 100% 路径/键覆盖。


### 5.4 机器可校验指标与建议验收标准

#### 5.4.1 指标定义与官方分母

所有指标按 1.2 节定义计算：`M = |B ∩ O|`，`O` 为下表分母；`B` 为当前实现导出的同类别路径集合。指标计算不依赖内部类名或实现细节，只依赖注册表导出的 ID 路径列表、标签绑定列表与官方报告/ jar 数据。


| 指标 ID | 定义 | 官方分母 | 分母来源文件/筛选 |
| --- | --- | --- | --- |
| `block_cov` | 匹配官方路径的方块数 / 1311 | 1311 | `registries.json` → `minecraft:block` |
| `item_cov` | 匹配官方路径的物品数 / 1686 | 1686 | `registries.json` → `minecraft:item` |
| `recipe_cov` | 匹配官方配方路径的数量 / 2107 | 2107 | 服务端 jar `data/minecraft/recipe/**/*.json` |
| `loot_cov` | 匹配官方战利品表路径的数量 / 1473 | 1473 | 服务端 jar `data/minecraft/loot_table/**/*.json` |
| `biome_cov` | 匹配官方生物群系 ID 的数量 / 68 | 68 | 服务端 jar `data/minecraft/worldgen/biome/*.json` |
| `entity_cov` | 匹配官方实体类型路径的数量 / 163 | 163 | `registries.json` → `minecraft:entity_type` |
| `effect_cov` | 匹配官方状态效果路径的数量 / 41 | 41 | `registries.json` → `minecraft:mob_effect` |
| `block_entity_cov` | 匹配官方方块实体类型路径的数量 / 49 | 49 | `registries.json` → `minecraft:block_entity_type` |
| `menu_cov` | 匹配官方菜单路径的数量 / 26 | 26 | `registries.json` → `minecraft:menu` |
| `sound_cov` | 匹配官方声音事件路径的数量 / 2049 | 2049 | `registries.json` → `minecraft:sound_event` |
| `particle_cov` | 匹配官方粒子类型路径的数量 / 128 | 128 | `registries.json` → `minecraft:particle_type` |
| `enchant_cov` | 匹配官方附魔 ID 的数量 / 43 | 43 | 服务端 jar `data/minecraft/enchantment/*.json` |
| `damage_cov` | 匹配官方伤害类型 ID 的数量 / 51 | 51 | 服务端 jar `data/minecraft/damage_type/*.json` |
| `potion_cov` | 匹配官方药水路径的数量 / 48 | 48 | `registries.json` → `minecraft:potion` |
| `advancement_cov` | 匹配官方进度路径的数量 / 1919 | 1919 | 服务端 jar `data/minecraft/advancement/**/*.json` |
| `structure_cov` | 匹配官方结构类型路径的数量 / 52 | 52 | 服务端 jar `data/minecraft/worldgen/structure/*.json` |
| `structure_template_cov` | 匹配官方结构模板路径的数量 / 1511 | 1511 | 服务端 jar `data/minecraft/structure/**/*.nbt` |
| `structure_set_cov` | 匹配官方结构集路径的数量 / 21 | 21 | 服务端 jar `data/minecraft/worldgen/structure_set/*.json` |
| `game_rule_cov` | 匹配官方游戏规则路径的数量 / 59 | 59 | `registries.json` → `minecraft:game_rule` |
| `command_cov` | 匹配官方根命令名的数量 / 94 | 94 | `commands.json` → `children` |
| `archetype_cov` | 匹配官方硫磺立方体原型 ID 的数量 / 13 | 13 | 服务端 jar `data/minecraft/sulfur_cube_archetype/*.json` |
| `jukebox_song_cov` | 匹配官方唱片曲目 ID 的数量 / 23 | 23 | 服务端 jar `data/minecraft/jukebox_song/*.json` |
| `dimension_type_cov` | 匹配官方维度类型 ID 的数量 / 4 | 4 | 服务端 jar `data/minecraft/dimension_type/*.json` |
| `tag_cov` | 匹配官方标签数（按 `(类型, 路径)` 规范化）/ 917 | 917 | 服务端 jar `data/minecraft/tags/**/*.json` |


说明：官方标签文件共 917 个（按 `(类型, 路径)` 规范化后为 917 个唯一标签键，分布于 `block`、`item`、`entity_type`、`worldgen/biome` 等目录）；当前实现登记 **218** 个标签键（共 **2728** 条标签绑定），其中 190 个标签键与官方一致（20.72%）。


#### 5.4.2 单次变更门禁（每次提交/回合）

- 编译与现有测试通过，注册表冻结成功，无重复 ID 与非法跨注册表引用。
- 对新增的每个官方内容条目，至少一个路径匹配数在当前导出上严格增加（不得只增加自定义 ID 却声称官方覆盖）；若新增自定义内容，必须在变更说明中单独列出，不计入官方覆盖率。
- 覆盖率指标不得下降；如果官方路径需要调整，必须在同一变更中更新映射与全部引用/测试并说明原因。
- 每个新增机制（方块行为、实体、配方、菜单、命令等）至少有一个确定性行为测试；仅登记 ID 不视为行为完成。
- 仓库中不得提交官方 jar、官方数据包 JSON、官方资源包资源、音频或反编译产物；核验命令只能从本地 `.work/` 或用户自备合法数据运行。
- 机器校验产物：导出当前 `GameRegistry` 全部注册表及其路径、全部标签绑定（按 `类别<TAB>路径` 与 `类型<TAB>标签路径<TAB>成员数` 输出），与官方集合按 5.4.1 指标计算并记录分母版本（26.4.1，协议 779，数据版本 5141）。

#### 5.4.3 阶段门禁建议（路径覆盖率下限；分子为向上取整后的最少匹配数）

以下阈值为项目管理建议值，可根据实际排期调整；调整时必须保持分母与口径不变并在变更中记录。


| 阶段 | 主题 | 建议退出指标（路径匹配数/官方分母） |
| --- | --- | --- |
| 阶段 1 | 核心世界、地形与生物群系 | 生物群系 ≥ 14/68（20%）；方块 ≥ 105/1311（8%）；物品 ≥ 85/1686（5%）；战利品表 ≥ 74/1473（5%） |
| 阶段 2 | 生存方块与物品 | 方块 ≥ 459/1311（35%）；物品 ≥ 506/1686（30%）；配方 ≥ 422/2107（20%）；战利品表 ≥ 295/1473（20%）；方块实体类型 ≥ 10/49（20%）；标签（tag） ≥ 46/917（5%） |
| 阶段 3 | 生物、AI 与实体 | 实体类型 ≥ 66/163（40%）；状态效果 ≥ 21/41（50%）；伤害类型 ≥ 16/51（30%）；药水 ≥ 12/48（25%） |
| 阶段 4 | 工作站与红石 | 方块实体类型 ≥ 30/49（60%）；配方 ≥ 949/2107（45%）；方块 ≥ 722/1311（55%）；物品 ≥ 843/1686（50%） |
| 阶段 5 | 下界、末地与结构 | 生物群系 ≥ 41/68（60%）；方块 ≥ 918/1311（70%）；物品 ≥ 1096/1686（65%）；结构类型 ≥ 26/52（50%）；结构模板 ≥ 454/1511（30%）；维度类型 ≥ 3/4（75%） |
| 阶段 6 | 附魔、酿造、村民交易与进度 | 附魔 ≥ 31/43（70%）；药水 ≥ 34/48（70%）；进度 ≥ 480/1919（25%）；配方 ≥ 1581/2107（75%）；战利品表 ≥ 1105/1473（75%） |
| 阶段 7 | 声音、界面、命令与规则 | 声音事件 ≥ 820/2049（40%）；菜单 ≥ 21/26（80%）；游戏规则 ≥ 36/59（60%）；根命令 ≥ 57/94（60%）；粒子类型 ≥ 64/128（50%） |


**最终验收目标**：第 2 节列出的官方内容类别（方块、物品、实体类型、状态效果、药水、附魔、伤害类型、粒子、声音事件、菜单、生物群系、维度类型、配方、进度、战利品表、结构类型、结构模板、结构集、硫磺立方体原型、唱片曲目、游戏规则、根命令、标签）均达到 **100% 官方路径/键匹配**（`M = O`），并配合行为级测试通过；额外自定义内容单独存在且不替换官方 ID。


## 6. 原创实现与许可注意事项

1. 本文档中的标识符、数量、分类、文件路径与覆盖口径属于事实性规格，可用于互操作、数据包兼容与测试；不得将官方数据包 JSON、资源包文件、纹理、模型、声音、音乐、语言文本、着色器源码、服务端/客户端代码或反编译产物复制进仓库。
2. 当前内置 `mods:*` 中所有已登记内容均通过公共 API 与原创定义实现；后续实现应以官方 ID 与行为规格为准，独立编写代码、数据文件、资源与测试。
3. 官方数据仅作为本地核验输入放在 `.gitignore` 忽略的 `.work/` 目录中；本清单不包含任何官方数据 JSON 内容，只包含标识符清单、计数与聚合统计。
4. 允许在实现中注册与官方路径相同的 ID 以支持数据包/资源包兼容，但对应行为、数值、配方、文本与资源必须独立实现或由用户依法提供；项目名称、图标与宣传不得暗示 Mojang/Microsoft 官方关联。


## 附录 A：官方方块与物品家族计数全表（475 个家族）

格式：`family<TAB>blocks<TAB>items`。方块合计 1311，物品合计 1686。


```text
copper	117	132
stone	22	28
deepslate	24	24
wood:poplar	22	22
wood:warped	22	21
wood:mangrove	21	21
wood:bamboo	21	20
wood:jungle	20	21
wood:acacia	20	20
wood:birch	20	20
wood:cherry	20	20
wood:crimson	21	19
wood:dark_oak	20	20
wood:oak	20	20
wood:pale_oak	20	20
wood:spruce	20	20
potted	39	0
nether	17	18
blackstone	16	16
color:banner	16	16
color:bed	16	16
color:candle	16	16
color:carpet	16	16
color:concrete	16	16
color:concrete_powder	16	16
color:concrete_slab	16	16
color:concrete_stairs	16	16
color:glazed_terracotta	16	16
color:shulker_box	16	16
color:stained_glass	16	16
color:stained_glass_pane	16	16
color:terracotta	16	16
color:wool	16	16
color:wool_slab	16	16
color:wool_stairs	16	16
sulfur	14	16
sandstone	14	14
tuff	14	14
iron	6	21
calcite	13	13
cinnabar	13	13
music	0	23
candle	18	1
quartz	9	10
cobblestone	9	9
bundle	0	17
diamond	2	15
end	9	8
netherite	1	16
color:cushion	0	16
color:dye	0	16
color:harness	0	16
color:wall_banner	16	0
fire	9	7
golden	1	15
prismarine	7	9
bubble	9	6
resin	7	8
andesite	7	7
brain	8	6
diorite	7	7
granite	7	7
horn	8	6
packed	7	7
tube	8	6
snow	6	7
red	6	6
soul	7	5
mushroom	5	6
redstone	6	5
mud	5	5
sculk	5	5
amethyst	4	5
cobbled	4	4
purpur	4	4
tulip	4	4
waxed	4	4
brick	3	4
cooked	0	7
ice	3	4
wither	3	4
zombie	2	5
basalt	3	3
dark	3	3
dragon	3	3
glow	1	5
gold	2	4
leather	0	6
pale	3	3
piglin	2	4
raw	2	4
wooden	0	6
chorus	2	3
coal	2	3
creeper	2	3
dried	2	3
emerald	2	3
ender	1	4
glass	2	3
lapis	2	3
melon	2	3
pumpkin	2	3
rabbit	0	5
skeleton	2	3
suspicious	2	3
turtle	1	4
azalea	2	2
bone	1	3
bookshelf	2	2
buried	0	4
bush	2	2
cactus	2	2
cave	3	1
chainmail	0	4
dirt	2	2
fern	2	2
flowering	2	2
grass	2	2
heavy	2	2
light	2	2
lily	2	2
magma	1	3
moss	2	2
pitcher	2	2
sand	2	2
sea	2	2
short	2	2
shulker	1	3
slime	1	3
structure	2	2
test	2	2
torchflower	2	2
bee	1	2
beetroot	0	3
big	2	1
blaze	0	3
chest	1	2
clay	1	2
cod	0	3
command	1	2
creaking	1	2
egg	0	3
flow	0	3
flower	1	2
furnace	1	2
glowstone	1	2
honey	1	2
honeycomb	1	2
hopper	1	2
kelp	2	1
lava	2	1
piston	2	1
player	2	1
powder	2	1
pufferfish	0	3
salmon	0	3
seagrass	2	1
sniffer	1	2
sugar	1	2
tnt	1	2
trial	1	2
tripwire	2	1
tropical	0	3
twisting	2	1
water	2	1
weeping	2	1
wheat	1	2
activator	1	1
air	1	1
allium	1	1
ancient	1	1
anvil	1	1
armadillo	0	2
attached	2	0
axolotl	0	2
azure	1	1
barrel	1	1
barrier	1	1
beacon	1	1
bedrock	1	1
beehive	1	1
bell	1	1
blast	1	1
breeze	0	2
brewing	1	1
bricks	1	1
brittle	1	1
budding	1	1
cake	1	1
calibrated	1	1
camel	0	2
campfire	1	1
carrot	0	2
cartography	1	1
carved	1	1
cauldron	1	1
chain	1	1
chicken	0	2
chipped	1	1
closed	1	1
coarse	1	1
cobweb	1	1
cocoa	1	1
comparator	1	1
composter	1	1
conduit	1	1
cornflower	1	1
crafter	1	1
crafting	1	1
crying	1	1
damaged	1	1
dandelion	1	1
daylight	1	1
decorated	1	1
desert	0	2
detector	1	1
dispenser	1	1
dripleaf	1	1
dripstone	1	1
dropper	1	1
dry	1	1
enchanted	0	2
enchanting	1	1
exposed	1	1
farmland	1	1
firefly	1	1
firework	0	2
fletching	1	1
flint	0	2
frogspawn	1	1
ghast	0	2
gilded	1	1
goat	0	2
gravel	1	1
grindstone	1	1
guster	0	2
hanging	1	1
hay	1	1
heart	0	2
icicle	1	1
jack	1	1
jigsaw	1	1
jukebox	1	1
ladder	1	1
lantern	1	1
leaf	1	1
lectern	1	1
lever	1	1
lightning	1	1
lilac	1	1
lodestone	1	1
loom	1	1
medium	1	1
muddy	1	1
mycelium	1	1
nautilus	0	2
netherrack	1	1
note	1	1
observer	1	1
obsidian	1	1
ochre	1	1
ominous	0	2
open	1	1
orchid	1	1
oxeye	1	1
oxidized	1	1
pearlescent	1	1
peony	1	1
petals	1	1
petrified	1	1
phantom	0	2
podzol	1	1
pointed	1	1
poppy	1	1
potent	1	1
powered	1	1
rail	1	1
reinforced	1	1
repeater	1	1
repeating	1	1
respawn	1	1
rooted	1	1
rose	1	1
scaffolding	1	1
shelf	1	1
shroomlight	1	1
shrub	1	1
skull	0	2
smithing	1	1
smoker	1	1
soulshale	1	1
spawner	1	1
spider	0	2
sponge	1	1
spore	1	1
sticky	1	1
stonecutter	1	1
straw	1	1
sunflower	1	1
sweet	1	1
tadpole	0	2
target	1	1
terracotta	1	1
tinted	1	1
torch	1	1
trapped	1	1
vault	1	1
verdant	1	1
vex	0	2
vine	1	1
weathered	1	1
wet	1	1
wildflowers	1	1
wolf	0	2
abandoned	0	1
allay	0	1
angler	0	1
apple	0	1
archer	0	1
armor	0	1
arms	0	1
arrow	0	1
baked	0	1
bat	0	1
beef	0	1
blade	0	1
bogged	0	1
bolt	0	1
book	0	1
bordure	0	1
bow	0	1
bowl	0	1
bread	0	1
brewer	0	1
brush	0	1
bucket	0	1
burn	0	1
cat	0	1
charcoal	0	1
clock	0	1
coast	0	1
compass	0	1
cookie	0	1
cow	0	1
crossbow	0	1
danger	0	1
debug	0	1
disc	0	1
dolphin	0	1
donkey	0	1
drowned	0	1
dune	0	1
echo	0	1
elder	0	1
elytra	0	1
enderman	0	1
endermite	0	1
evoker	0	1
experience	0	1
explorer	0	1
eye	0	1
feather	0	1
fermented	0	1
field	0	1
filled	0	1
fishing	0	1
fox	0	1
friend	0	1
frog	0	1
frostbite	0	1
frosted	1	0
glistering	0	1
globe	0	1
guardian	0	1
gunpowder	0	1
happy	0	1
heartbreak	0	1
hoglin	0	1
horse	0	1
host	0	1
howl	0	1
husk	0	1
ink	0	1
item	0	1
knowledge	0	1
lead	0	1
lingering	0	1
llama	0	1
mace	0	1
map	0	1
milk	0	1
minecart	0	1
miner	0	1
mojang	0	1
mooshroom	0	1
mourner	0	1
moving	1	0
mule	0	1
mutton	0	1
name	0	1
ocean	0	1
ocelot	0	1
painting	0	1
panda	0	1
paper	0	1
parched	0	1
parrot	0	1
pig	0	1
pillager	0	1
plains	0	1
plenty	0	1
poisonous	0	1
polar	0	1
popped	0	1
porkchop	0	1
potato	0	1
potion	0	1
prize	0	1
raiser	0	1
ravager	0	1
recovery	0	1
rib	0	1
rotten	0	1
saddle	0	1
savanna	0	1
scrape	0	1
sentry	0	1
shaper	0	1
sheaf	0	1
shears	0	1
sheep	0	1
shelter	0	1
shield	0	1
silence	0	1
silverfish	0	1
snort	0	1
snout	0	1
snowball	0	1
snowy	0	1
spectral	0	1
spire	0	1
splash	0	1
spyglass	0	1
squid	0	1
stick	0	1
stray	0	1
strider	0	1
string	0	1
swamp	0	1
taiga	0	1
tide	0	1
tipped	0	1
totem	0	1
trader	0	1
trident	0	1
villager	0	1
vindicator	0	1
void	1	0
wall	1	0
wandering	0	1
ward	0	1
warden	0	1
warm	0	1
wayfinder	0	1
wild	0	1
wind	0	1
witch	0	1
woodland	0	1
writable	0	1
written	0	1
zoglin	0	1
zombified	0	1
```
