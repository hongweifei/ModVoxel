# 玩法系统、世界生成与内容

本文档介绍 `api`、`engine` 以及随附 `mods:*` 内容模块中的玩法运行时、它们的公共契约、当前 MVXW v4 世界存档格式（物品堆栈以规范化数据组件负载序列化）、MVXG v1 世界组清单和随附的原创内容。引擎保持内容无关：每个方块、物品、状态效果、实体类型、生物群系、配方和数据记录都由模组通过公共 API 注册。

## 1. 战斗与伤害

- `dev.modvoxel.api.gameplay.DamageKind` 对伤害进行分类（`GENERIC`、`MELEE`、`RANGED`、
  `FREEZE`、`FALL`、`CONTACT`、`STARVE`、`DROWNING`）。
- `dev.modvoxel.api.gameplay.DamageSource(kind, causingEntityId, directEntityId,
  bypassesInvulnerability, bypassesArmor)` 指定责任实体和直接实体（不存在时为 `-1`）；四参数重载
  `DamageSource(kind, causingEntityId, directEntityId, bypassesInvulnerability)` 将 `bypassesArmor` 设为 `false`。工厂入口包括
  `DamageSource.of`、`fromEntity`、`projectile`、`bypassingInvulnerability()` 和
  `bypassingArmor()`。
- `dev.modvoxel.engine.combat.Combat.damage(world, target, source, amount[, knockback])` 按以下顺序结算伤害：
  1. 伤害量为零、目标已死亡，以及命中处于有效无敌时间窗口内（10 tick，
     `Combat.INVULNERABILITY_TICKS`）的情况会被忽略且不触发事件。带有
     `bypassesInvulnerability` 的伤害来源会跳过该窗口。
  2. 发布可取消的 `EntityDamageEvent`。监听器可以取消事件或修改 `amount`。
  3. 除非设置了 `source.bypassesArmor()`，否则会使用已装备的 HEAD、CHEST、LEGS 和 FEET 槽位中 `armorPoints` 为正的护甲物品进行护甲减伤：
     `reduction = clamp(armor - damage / (2 + toughness / 4), armor * 0.2, 20) / 25`，因此最终伤害为
     `damage * (1 - reduction)`。每件可损耗护甲在可取消的 `ArmorDamageEvent`
     之后承受 `max(1, floor(incoming / 4))` 点耐久损伤（耐久损伤可被调整）。若某件护甲受到的损伤超过 `maxDamage`，则从对应槽位移除。
  4. 生命值按减伤后的数值减少，开始一个新的无敌时间窗口，并将击退向量加到目标的
     速度上（`Entity.applyKnockback`）。
  5. 生命值降至零时，发布可取消的 `EntityDeathEvent`。监听器可添加掉落物
     （`addDrop`）。取消死亡会让实体以 `min(1.0, maxHealth)` 的生命值存活。否则清除
     当前生效的状态效果（不调用 `onRemoved`），将实体标记为死亡并从世界中移除。
- `DamageResult` 报告 `damaged`、`appliedDamage`（护甲减伤后）、`killed`、`remainingHealth`
  以及监听器添加的死亡掉落物。
- 实体暴露 `health`、`maxHealth`、`setHealth`、`isAlive`、`isDead`、
  `invulnerabilityTicks`、`setInvulnerabilityTicks`、`applyKnockback` 和带命名空间的视觉标志。

### 坠落伤害

- `dev.modvoxel.engine.survival.FallDamage` 定义安全坠落阈值 `SAFE_FALL_DISTANCE = 3.0`：
  `damageFor(fallDistance)` 要求有限非负距离，超过 3 格的部分按 `ceil(distance - 3)` 计算伤害点数；
  3 格以内返回 0。
- `FallDamage.apply(world, entity, fallDistance)` 通过 `Combat.damage` 施加 `DamageKind.FALL` 且
  `bypassingArmor()` 的伤害：遵守 10 tick 无敌窗口与可取消的 `EntityDamageEvent`，跳过护甲，目标已死亡或
  伤害为 0 时忽略。
- `FallDamage.Tracker` 跟踪脚部 Y、是否离地与保护状态：离地时取最高脚部高度与当前高度之差累计最大下落距离，
  落地返回 `max(fallDistance, highestY - y)`；飞行/创造模式/缓降、液体、可攀爬、脚手架与细雪下沉
  （`isSinking`）等保护状态会重置累计值。`PlayerBody` 与网络服务端玩家移动均使用该跟踪器和阈值；
  服务端权威流程详见 [`network.md`](network.md)。

## 2. 状态效果

- `MobEffect` 持有 `MobEffectSettings` 以及可选的 `MobEffectBehavior`（默认为 `NONE`）。
- `MobEffectBehavior` 钩子：`onApplied`（新实例或倍率提升）、`onTick`（每个世界 tick 在持续时间递减前调用一次）和 `onRemoved`（显式移除或到期；死亡时不调用）。
- `MobEffectContext` 暴露 tick、实体 id、位置、速度、倍率、剩余 tick 数、已过 tick 数、存活状态、`damage(amount, source)`、`setVelocity`、`applyKnockback`、
  `setVisualFlag`/`hasVisualFlag` 以及 `isEntityTypeTagged(TagKey<EntityType>)`。
- `EffectRuntime.apply` 的叠加规则：新效果从已过 0 tick 开始并触发 `onApplied`；
  更高倍率会用传入的持续时间和已过 0 tick 替换实例，并对 ambient/particle 标志进行按位或合并，同时触发 `onApplied`；
  相同或更低倍率会保留倍率和已过 tick 数，并将持续时间延长到较大值，但不触发 `onApplied`。
- 每个 tick 先运行 `onTick`，然后持续时间递减、已过 tick 增加；降至零时移除实例并触发 `onRemoved`。

## 3. 实体、生存与 Tick 调度

- `EntitySettings` 提供 `maxHealth`、`width`、`height`、`movementSpeed`、`category` 以及战斗
  属性 `attackDamage`、`rangedDamage`、`rangedIntervalTicks`（默认值 2.0 / 2.0 / 40）。
- `Simulation.tick()` 推进调度器，并使用相同的逻辑 tick 调用 `world.tick(tick)`。`World.tick(newTick)` 按以下顺序运行：到期的已调度方块 tick、可 tick 的方块实体、
  实体，以及在存在监听器时执行确定性的随机方块 tick。
- `Entity.tick` 衰减无敌时间、tick 状态效果、对存活的玩法实体运行 `Survival.tick`，然后运行 AI 目标（`tickBehavior`）。物品实体和弹射物通过 `ticksSurvival()` 退出生存规则。
- `Entity` 上的生存字段：`foodLevel`（0..20，默认 20）、`saturation`（0..20，默认 5）、
  `exhaustion`（有限非负值，默认 0）、`airSupply`（0..300，默认 300）。
  `Survival.tick` 规则：
  1. 每累积 4.0 点消耗度，在饱和度为正时消耗 1 点饱和度，否则消耗 1 点食物值。
  2. 在可被 80 整除的 tick：食物值至少为 18 时恢复 1 点生命值（并增加 1 点消耗度）；
     食物值为零时造成 1 点饥饿伤害，绕过无敌时间和护甲。
  3. 实体头部单元格位于已加载区块中的 `liquid` 方块时，每 tick 消耗 1 点空气；空气为零时，
     在可被 20 整除的 tick 造成 2 点溺水伤害，绕过无敌时间和护甲。否则空气每 tick 恢复 5 点，上限为 300。
- `World` 拥有实体：`allocateEntityId`、`addEntity`（可取消的 `EntitySpawnEvent`）、
  `loadEntity`、`removeEntity`、`entity`、`entities`、`entityCount`。

## 4. 弹射物与 AI

- `Projectile` 继承 `Entity`，带有 `ProjectileProperties(gravity, drag, maxAgeTicks)`、`ownerId`、
  `age` 和 `ProjectileImpactHandler`。
- `Projectiles.spawn(world, type, position, velocity, properties, ownerId, handler)` 分配
  id、发布常规生成事件并返回弹射物（若被取消则为空）。
- 弹射物先施加重力再施加阻力，对实体（排除自身、所有者和其它弹射物）进行扫掠检测，
  并使用 `EntityPhysics` 的扫掠 AABB 碰撞移动。最早的碰撞获胜；时间相同时优先方块。命中时发布 `ProjectileHitEvent`，运行处理器，然后移除弹射物。达到 `maxAgeTicks` 或垂直离开世界时直接移除，不触发命中。
- `dev.modvoxel.engine.ai` 中的 AI：`Goal`、`GoalScheduler`、`AiContext`、`TargetGoal`、
  `MeleeAttackGoal`、`RangedAttackGoal`、`AiMovement`。目标先按优先级降序、再按注册顺序运行；更高优先级会打断；新激活的目标会立即 tick。
- 持久化的实体字段：id、类型、位置、速度、yaw、pitch、是否着地、生命值、效果、
  视觉标志、当前存档中的装备、生存字段、物品实体载荷、目标实体 id 以及排序后的类型化数据标签；
  `Entity` 提供 `putData`/`data`/`dataSnapshot` 以及有界基本类型读写辅助方法。

### 自然生成与基础生物运行时

- `dev.modvoxel.engine.spawn.SpawnRule` 是不可变刷怪规则，按实体类型配置 `SpawnGroup`
  权重、群体数量区间、高度区间、光照 `0..15`、生成介质（`LAND`/`WATER`/`AIR`）、维度、
  具体群系或群系标签/路径、温度区间以及可选位置谓词；规则内容全部由模组提供。
- `NaturalSpawner` 订阅 `ChunkLoadedEvent` 与 `WorldTickEvent`，由已加载区块驱动初始与周期尝试；
  随机数以世界种子、区块坐标、刻与尝试序号确定性派生，绝不生成新区块，并按 `SpawnGroup`
  容量上限快速停止。默认上限为 MONSTER 50、CREATURE 20、AMBIENT 15、WATER_CREATURE 12、
  WATER_AMBIENT 8；可配置间隔、每区块尝试数、初始尝试数、初始延迟与生成概率。
- `dev.modvoxel.engine.spawn.AnimalBreeding` 使用实体数据键 `baby`、`growth_ticks` 与
  `breed_cooldown`：同类型、存活、成年、冷却结束且距离不超过 4 格的双亲在两者中点生成
  半生命值幼体，默认生长 24,000 tick、繁殖冷却 600 tick；`tick` 推进幼体成长并同步视觉标志。
- `mods:base` 的 `BaseMobRuntime` 为 15 个基础物种配置运行时：敌对 `zombie`/`spider`
  使用目标与近战、`skeleton` 使用目标与远程箭矢并在弹药耗尽后近战、`creeper` 使用引信与
  范围爆炸；被动 `cow`/`pig`/`sheep`/`chicken`/`rabbit` 使用漫游与受击逃跑；
  `bat` 使用飞行漫游；`cod`/`salmon`/`tropical_fish`/`pufferfish`/`squid` 使用水生漫游、
  逃跑与不溺水规则。羊与兔子使用确定性变体数据；鸡与水生/飞行生物设置不摔落标志。
- `BaseMobRuntime` 在 `EntitySpawnEvent`/`EntityLoadedEvent` 重新挂接 AI 目标，在受伤时设置
  120 tick 逃跑窗口，在 `EntityDeathEvent` 按确定性掉落表生成物品实体（经由
  `EntityDropSpawner` 注册表与 `ItemDrops`）；物品实体按 `ItemDrops` 规则合并与拾取。
  仅已实现物种的刷怪蛋注册 `spawnEntity` 目标，右键使用生成对应生物并消耗一个刷怪蛋。
- 生物数据（类型、位置、健康、目标 id、变体、弹药、幼体/生长、引信/逃跑数据等）随 MVXW v4
  实体数据映射持久化；网络服务端通过 `EntitySpawn`/`EntityUpdate`/`EntityRemove` 在 128 格可见范围内
  同步生物及死亡移除，详见 [`network.md`](network.md)。

## 5. 装备、消耗品与物品实体

- `EquipmentSlot`（`HEAD`、`CHEST`、`LEGS`、`FEET`、`MAIN_HAND`、`OFF_HAND`）暴露
  `isArmorSlot()`、`slotLimit()`（护甲为 1，手部为 64）、`tag()`（接受的物品标签
  `modvoxel:equipment/<slot>`）和 `parse(String)`。
- `ItemSettings` 的增量字段（默认均关闭/为零，保持现有行为）：
  `equipmentSlot(EquipmentSlot)`、`armorPoints(int)`、`armorToughness(double)`、
  `food(nutrition, saturation, useDurationTicks)`、`fuelTicks(int)` 以及已有的
  `maxStackSize`/`maxDamage`。访问器：`equipmentSlot()`、`armorPoints()`、
  `armorToughness()`、`nutrition()`、`saturation()`、`useDurationTicks()`、`fuelTicks()`、
  `isArmor()`、`isConsumable()`、`isFuel()`。护甲物品必须声明护甲槽位、
  `maxStackSize` 为 1，且 armorPoints 在 `[0, 30]` 内；具有 nutrition 的食物至少需要 1 个使用 tick。
- `Equipment.canEquip(world, slot, stack)` 会校验槽位数量上限、已声明槽位匹配和
  槽位标签；`Equipment.equip(world, entity, slot, stack)` 发布可取消的
  `EquipmentChangeEvent` 并存储物品堆；`Equipment.unequip` 返回被移除的物品堆，空槽或取消时返回
  `ItemStack.EMPTY`。
- `Entity` 装备 API：`equipment(slot)`、`hasEquipment(slot)`、`setEquipment(slot, stack)`
  （原始操作，校验上限和声明槽位）、`equipmentSnapshot()`。
- `Consumables.begin(world, entity, stack)` 启动一个 `ConsumableUse`：空物品或不可消耗物品
  抛出 `IllegalArgumentException`；死亡实体或食物值已满时抛出
  `IllegalStateException`。每次 `ConsumableUse.tick(container, slot)` 推进一个 tick 并
  返回 `IN_PROGRESS`、`CONSUMED`、`CANCELLED`（槽位变化/实体死亡）或 `FULL`（完成前已变满）。
  完成时消耗一个物品，增加营养值（上限 20）并增加饱和度（上限为新的食物值）。食用不会改变消耗度。
- **服务端权威与客户端预测。** 网络服务端使用不绑定实体的 `Consumables.begin(stack)` 与
  `tick(container, slot, alive, foodLevel)` 接受 `UseItemRequest`、按服务器 tick 推进、发送
  `UseItemResult`（`STARTED`/`CONSUMED`/`CANCELLED`/`FULL`/`REJECTED`），完成时权威消耗物品、
  更新食物/饱和度并广播 `InventorySnapshot` 与生存状态；死亡、槽位物品变化、释放或切换槽位会取消。
  共享 `PlayerBody` 提供本地预测使用进度与取消（`startUsingItem`/`stopUsingItem`/`isUsingItem`），
  桌面 `PlayerController` 用右键按住/释放驱动同一预测与死亡掉落，Android `AndroidPlayer` 使用相同
  共享输入与状态恢复；网络客户端通过 `ItemUseState` 展示服务端进度和最终结果，本地不决定权威消耗。
- **死亡、重生与床重生点。** 共享 `PlayerBody.respawnAtSpawn` 在重生时记录死亡位置、用 `RespawnPoints.isSafeFeet`
  校验已设置的床重生点（无效则清除并回退世界出生点），恢复满生命/食物/空气并重置坠落与流体状态；
  非创造模式桌面控制器按死亡位置触发 `PlayerDeathDrops.dropInventoryAndEquipment`，服务端按
  `keepInventory` 决定是否掉落并清空物品栏/装备，随后在有效床重生点或世界出生点重生（详见
  [`network.md`](network.md)）。`RespawnPoints` 通过方块实体类型路径 `bed` 或共享标签 `modvoxel.base:beds`
  识别床，`bedRespawnPoint`/`isSafeFeet` 校验已加载区块、0.6×1.8 玩家高度空间无碰撞方块且非液体并计算床顶站立位置；
  Android `PlayerStateStore` 以版本 2 持久化生存字段与床重生点，网络玩家 sidecar 以 `MVPL` v6 持久化，
  桌面本地会话在运行时保留 `PlayerBody` 的重生点与生存状态。
- `ItemEntity extends Entity`：持有一个非空 `ItemStack`、`age` 和 `pickupDelay`；受重力/阻力下落，
  通过 `EntityPhysics` 碰撞，应用地面摩擦，并在
  `age > ItemDrops.DESPAWN_AGE_TICKS`（6000）时消失。`canBePickedUp()` 要求延迟 ≤ 0 且实体存活。
- `ItemDrops` 常量：`DEFAULT_PICKUP_DELAY_TICKS = 10`、`DESPAWN_AGE_TICKS = 6000`、
  `MERGE_RADIUS = 1.0`、`PICKUP_RADIUS = 1.25`。`spawn` 会按世界实体顺序合并到附近兼容的物品
  实体中，直至各物品堆达到最大堆叠数，然后生成剩余部分。
  `spawnAll`、`spawnBlockDrops` 和 `spawnDeathDrops` 是辅助方法。`pickup(world, picker,
  inventory[, radius])` 对每个物品实体发布可取消的 `ItemPickupEvent`，将尽可能多的物品放入物品栏，移除已完全拾取的实体并保留未拾取的剩余部分。
 - `BlockActions.breakBlockAsItems(world, events, inventory, toolSlot, position, itemEntityType)`
   行为类似 `breakBlock`，会在方块中心按默认拾取延迟生成掷骰得到的掉落物实体；物品栏用于工具耐久损伤。

### ItemStack 数据组件

- `DataComponentType<T>` 由 `ResourceLocation` id、值类型与 `Codec<T>` 组成，负责强类型值到
  `DataComponentValue` 值树的校验编解码；`DataComponents.register` 以唯一 id 注册扩展组件，
  持久化与网络解码会拒绝未注册类型。
- 内置组件为：`DAMAGE`（可损坏物品的正整数损伤）、`CUSTOM_NAME`（≤256 字符）、
  `ENCHANTMENTS`（附魔 id 到 `1..255` 等级，≤64 项）、`POTION`（药水 id）、`MAP_ID`（地图 id）、
  `SIGN_TEXT`（≤4 行、每行 ≤384 字符）、`CONTAINER`（≤128 个嵌套槽位，每槽位含物品 id、数量与组件）
  以及 `CUSTOM_DATA`（模组扩展的结构化值映射）。食物营养/使用时长等行为继续由物品设置读取，
  组件负责保存药水、自定义名称、附魔、容器、告示牌等可变化物品状态。
- `DataComponentMap` 是不可变、按组件类型 id 字典序规范化的映射，写入时立即校验值，上限 64 个组件，
  空映射规范化为单例；`DataComponentPatch` 将设置值与移除类型分开保存，同一类型不能同时设置与移除，
  应用顺序固定为先移除后设置，合并时后操作覆盖前操作。
- `DataComponentCodec`（组件负载格式版本 1）将组件按类型 id 字典序编码为二进制值树，支持布尔、整数、
  长整数、有限浮点/双精度、字符串、字节/整数/长整数数组、列表与字符串键映射；限制为每堆 64 个组件、
  编码 ≤256 KiB、嵌套深度 8、数组 65,536 项、集合 1,024 项、字符串 32,767 字符。未知类型、重复或乱序条目、
  截断、尾随字节、非有限数值与超限值均快速失败。
- `ItemStack` 的相等、哈希、`matches` 与 `canStackWith` 都包含完整组件映射；不同附魔、药水、容器、
  自定义名称或自定义数据不会合并。`of(item, count, 0)` 与 `withDamage(0)` 将零损伤规范化为无 `DAMAGE`
  组件；伤害值限制在物品 `maxDamage` 内，堆叠数量限制在 `maxStackSize` 内；拆分/增长/收缩保留组件。
- MVXW v4 中物品实体、实体装备与方块实体物品栏的物品堆栈统一编码为物品 id、数量、组件负载长度与
  `DataComponentCodec` 字节；读取校验长度上限、组件规范化和物品/伤害/堆叠约束。玩家 sidecar 版本 6
  同样以组件负载保存物品栏与装备，格式细节见 [`network.md`](network.md)。

### 经验、经验球与经验修补

- `dev.modvoxel.engine.experience.Experience` 提供确定性累计经验曲线：0–15 级每级 `2L+7`，
  16–30 级每级 `5L-38`，31 级以上每级 `9L-158`；等级上限 `1,000,000`，所有运算使用受约束的
  64 位整数并拒绝超界/负数。API 包括 `costForNextLevel`、`totalForLevel`、`levelForTotal`、
  `progressForTotal`、`nextLevelCostForTotal`、`fractionForTotal`、`add`、`canSpendLevels` 与
  `spendLevels`（扣除整等级时保留目标等级起点以内的剩余进度，不足则失败且不变更）。
- `Entity` 在数据键 `experience_total`/`experience_reward` 上暴露 `experienceTotal`、`experienceLevel`、
  `experienceProgress`、`experienceToNextLevel`、`experienceFraction`、`addExperience`、
  `spendExperienceLevels`、`experienceReward` 与 `setExperienceReward`，并随实体数据映射持久化。
- `ExperienceOrbEntity` 是独立实体（路径 `experience_orb`），数据键 `xp_amount`、`xp_age`、
  `xp_pickup_delay` 保存点数（1..32,767）、年龄（超过 6000 tick 消失）与拾取延迟；受重力/阻力/
  地面摩擦移动。`ExperienceOrbs.spawn` 先合并 1 格内经验球再创建新球；`attract` 以 6 格磁吸半径
  将球移向玩家，1.25 格内可拾取；`collect` 移除并返回点数。`ExperienceOrbs.defaultBlockExperience`
  按矿石路径给出 1..5 点，`smeltingExperience` 为常见熔炼产物给出 1 点。
- 方块破坏在 `BlockActions.breakBlock` 中先生成方块 `BlockSettings.experience()` 声明或矿石默认经验；
  生物死亡由 `BaseExperienceRuntime` 读取实体奖励或基础物种奖励生成经验球；熔炉完成烹饪时生成
  熔炼经验球。`BaseExperienceRuntime` 还为 `experience_orb` 注册 `EntityFactory`。
- 网络服务端 `ExperienceService` 在每 tick 对 6 格内最近存活玩家磁吸经验球，拾取后先执行经验修补
  （每 2 点经验修复 1 点耐久，优先遍历物品栏再遍历装备槽），剩余点数写入玩家累计经验并广播
  `PlayerExperienceUpdate`。`/experience`（别名 `/xp`）支持 `add`/`set`/`query` 与 `points`/`levels` 单位，
  经验与效果随 `MVPL` v6 sidecar 持久化；格式与同步细节见 [`network.md`](network.md)。

## 6. 工作站、烹饪与切石配方

- `Recipe` 由 `ShapedRecipe`、`ShapelessRecipe`、`CookingRecipe` 和
  `StonecuttingRecipe` 实现。
- `CookingMethod` = `SMELTING`、`BLASTING`、`SMOKING`。`CookingRecipe(ingredient, resultItem,
  resultCount, cookTicks, method)`（以及四参数的 `SMELTING` 构造函数）支持
  cookTicks 在 `[1, 24000]` 内。
- `StonecuttingRecipe(ingredient, resultItem, resultCount)`。
- `RecipeManager` 根据冻结的物品/标签注册表校验所有配方类型，并暴露：
  `size()`、`recipeIds()`、`cookingRecipeCount()`、`stonecuttingRecipeCount()`、
  `cookingRecipeIds()`、`stonecuttingRecipeIds()`、`findCooking(input[, method])`、
  `findCookingAll(input)`、`findStonecutting(input)` 和
  `findStonecutting(input, resultItem)`。匹配结果按配方 id 升序确定。
  合成 `find`/`craft` 会忽略非合成配方。
- `BlockEntityFactory`（`dev.modvoxel.engine.block`）是一个 `RegistryType` 注册表，以方块
  实体类型资源位置为键；`World.instantiateBlockEntity` 会优先使用它，否则回退到通用
  `BlockEntity`。`World.createBlockEntity`、`BlockActions.tryPlace` 以及当前存档中 kind-0 方块实体的加载都使用此路径。
- `ChestBlockEntity`（持久化 kind 1）要求恰好 27 个物品栏槽位。`fullness()` 对每个物品堆
  的堆叠数量占其最大堆叠数的比例求和后除以 27；`comparatorOutput()` 在空时返回 0，否则返回
  `clamp(1 + floor(14 * fullness), 1, 15)`。
- `FurnaceBlockEntity`（持久化 kind 2，可 tick，恰好 3 个槽位：输入 0、燃料 1、输出 2）
  将状态存储在数据键 `burn_time`、`burn_total`、`cook_progress` 中。确定性 tick 顺序：
  1. 为输入解析一个 `SMELTING` 配方并检查输出能否接受；若没有配方或输出无法接受结果，
     进度重置为零。
  2. 若燃烧时间为零且可以烹饪，则消耗一个 `fuelTicks` 为正的燃料物品，并设置剩余/总燃烧时间。
  3. 若正在燃烧：递减燃烧时间（归零时清除总燃烧时间）；若可以烹饪则增加进度。达到 `cookTicks` 时消耗一个输入物品，将结果合并到输出并重置进度。没有燃料时，进度会保留直到补充燃料。
- `BlockActions.useBlock` 发布 `BlockUseEvent`；当未被监听器取消时，
  `StationInteractions.dispatch` 处理引擎工作站：
  - 箱子：插入手中的物品堆；空手则取出箱子中第一个非空物品堆。
  - 熔炉：空手取出输出；燃料物品移入燃料槽；可熔炼输入（或输入为空时的任意物品）移入输入槽。
  - 暴露的辅助方法：`StationInteractions.insertIntoContainer`、`insertIntoSlot`、
    `stonecuttingOptions(recipeManager, input)` 和 `stonecut(recipeManager, input, resultItem)`。
 - 方块实体持久化在类型 id 后写入 kind 字节（0 通用/工厂、1 箱子、2 熔炉）；
   加载时构造匹配的引擎子类并校验槽位数量。

### 服务端权威工作站菜单

- `dev.modvoxel.engine.menu` 提供 `WorkstationType`、`MenuSlotRole`、`WorkstationMenu`、
  `MenuSession` 与 `MenuOpenException`。`WorkstationType` 按方块路径解析工作站类型：
  `CHEST`、`FURNACE`/`BLAST_FURNACE`/`SMOKER`、`CRAFTING_TABLE`、`STONECUTTER`、`GRINDSTONE`、
  `ANVIL`、`SMITHING_TABLE`、`LOOM`、`CARTOGRAPHY_TABLE`、`FLETCHING_TABLE`、`LECTERN`、
  `ENCHANTING_TABLE`、`BREWING_STAND` 与 `GENERIC_CONTAINER`；动态容器槽位为 1..256，
  网络会话上限为 128。`MenuSlotRole` 标明输出槽位与虚拟结果槽位、输入约束和关闭回写语义。
- 持久容器、熔炉系列与酿造台直接包装位置上的方块实体物品栏；工作台、切石机、砂轮、铁砧、锻造台、
  织布机、制图台、制箭台、讲台与附魔台按每次打开创建临时主槽位库存。`WorkstationMenu.open` 校验
  方块/方块实体类型与槽位数；不支持的工作站或非容器方块抛出携带原因的 `MenuOpenException`。
- 结果计算复用共享配方与组件规则：工作台解析 3×3 合成；熔炉族按 `SMELTING`/`BLASTING`/`SMOKING`
  配置 `FurnaceBlockEntity` 并提供燃烧/烹饪进度；切石机按配方 id 排序暴露可选结果；砂轮修复同类可损坏物品
  或移除附魔；铁砧调用 `EnchantmentRuntime.anvilMerge` 修复耐久、合并附魔/自定义名称并返回经验等级花费；
  锻造台支持钻石装备升级下界合金或为护甲写入 `CUSTOM_DATA` 纹饰；织布机追加最多 20 条旗帜图案；制图台
  锁定地图或提升比例并写入 `MAP_ID`/`CUSTOM_DATA`；制箭台用燧石、木棍与羽毛产出箭；讲台管理书输入；
  附魔台根据玩家等级、目标物品与青金石生成最多 3 个候选附魔并支持选择结果；酿造台 5 槽（材料 0、
  药水 1..3、烈焰粉燃料 4）每瓶耗时 400 tick，进度通过 `brew_time`/`brew_total` 数据键持久化。
- `MenuSession` 统一实现主槽位与玩家 36 槽库存的槽位索引：左键拾取/放置/交换/合并、右键半堆/单件、
  Shift 批量合成或快速移动、拖拽（左键均分且余数优先、右键逐个放置，最多 64 个目标槽位且禁止重复）、
  丢弃（光标或槽位、单件或整组）、数字键快捷栏交换（0..8），并在修改前完成全部角色/容量/槽位校验；
  拒绝操作不产生部分变更。虚拟结果被取走时消耗对应输入；关闭会话先回写光标，再回写临时菜单的未消耗输入，
  放不下的溢出堆栈返回给调用方生成物品实体或掉落；持久方块实体内容保留原位。
- 方块破坏 `BlockActions.breakBlock` 在同一原子流程中先计算战利品表，并在 `doTileDrops` 为真时追加
  方块实体物品栏内容，再移除方块与方块实体；生成物品栏溢出或 `breakBlockAsItems` 掉落。网络层
  `ContainerService` 与 `MenuSession` 共用这套规则，并通过协议 `0x2B..0x2E` 暴露拖拽、丢弃、切石选择和快捷栏交换。
  `MenuSession` 接收 `ExperienceAccount` 视图：附魔台结果与铁砧结果在取走时按候选/铁砧花费扣除玩家等级，
  余额不足返回 `Not enough experience`；网络服务端绑定权威玩家经验，本地/测试可使用 `unlimited()`。
  `ContainerEnchant(0x39)` 选择附魔候选，`ContainerEnchantOffers(0x3A)` 同步候选与选中项。

### 酿造、药水与效果

- `dev.modvoxel.engine.alchemy.Potions` 提供 48 个基础药水定义（水/平凡/浓稠/粗制、夜视、隐身、跳跃、
  火焰抗性、迅捷、缓慢、神龟、呼吸、治疗/伤害与强化、中毒、再生、力量、虚弱、幸运、缓降、
  风充能、织网、渗浆、蓄虫等及长/强变体），并包含 Deep Freeze 的 `modvoxel.deepfreeze:freezing`
  效果对应的 `freezing`/`long_freezing`。`PotionDefinition` 由 `(id, effects, color)` 组成，
  `PotionEffectSpec` 声明效果 id、持续 tick（1..1,000,000）与放大器（0..255）；`Potions.register`
  可扩展自定义药水并拒绝重复 id。
- `PotionRuntime` 解析物品 `POTION` 数据组件：饮用物品路径为 `potion`，可投掷为 `splash_potion`/
  `lingering_potion`/`tipped_arrow`；饮用耗时 32 tick。`apply`/`applyDefinition`/`applyArea` 按药水定义
  写入 `EffectRuntime`，即时治疗按 `4*(amplifier+1)` 恢复、即时伤害按 `3*(amplifier+1)` 结算；
  区域效果支持持续时间倍率与放大器加成，并排除指定源实体。
- `BrewingRecipes` 以物品路径与 `POTION` 组件为依据：水瓶 + 下界疣 → 粗制药水；粗制/药水 + 材料
  （糖、兔脚、闪烁西瓜、蜘蛛眼、恶魂之泪、烈焰粉、岩浆膏、河豚、金胡萝卜、海龟壳、幻翼膜、
  风能棒、蜘蛛网、黏液块、石头、冰球）→ 对应效果；红石/萤石生成长/强变体；发酵蛛眼转换；
  火药生成溅射药水、龙息生成滞留药水、滞留药水 + 箭生成药箭。
- `BrewingStandBlockEntity` 为 5 槽方块实体（槽 0 材料、槽 1..3 药水、槽 4 烈焰粉），每次酿造消耗
  1 个烈焰粉并耗时 400 tick，支持最多 3 瓶并行；`canStart`/`complete` 对每瓶独立应用 `BrewingRecipes`，
  进度与总时长写入方块实体数据映射并随 MVXW v4 持久化。
- 服务端 `PotionService` 在玩家登录与效果变化时广播 `PlayerEffectsUpdate`（包含 `ambient`/
  `showParticles` 标志），每 tick 递减持续时间并同步周期点；处理中毒（每 25 tick 0.5 伤害，仅生命 >1）、
  凋零（每 40 tick 1 伤害）、再生（每 50 tick 恢复 1）与抗性/火焰抗性减伤；投掷药水/药箭通过
  `UseItemRequest` 的 `THROW` 动作生成投掷物，飞溅药水命中以 4 格半径/0.75 时长倍率生效，
  滞留药水以 3 格半径/0.25 倍率生成 200 tick 区域云并每 20 tick 结算，药箭直接命中或小范围生效。

### 附魔运行时与工作站集成

- `dev.modvoxel.engine.enchant.EnchantmentRuntime` 从冻结的 `Registries.ENCHANTMENT` 与
  `DataComponents.ENCHANTMENTS` 计算全部附魔规则：`offers` 按物品路径、损伤、玩家等级与已有附魔的确定性
  种子生成最多 3 个非宝藏候选（排除不适用/冲突项）；`eligible` 校验盔甲/剑/斧/三叉戟/重锤/镐/铲/锄/
  剪刀/弓/弩/钓鱼竿与模组通用物品允许表；`conflicts` 处理锋利/亡灵杀手/节肢杀手/破甲、保护族、
  时运/精准采集、无限/经验修补、深海探索者/冰霜行者、多重射击/穿透、忠诚/激流冲突；`withEnchantment`
  强制等级上限与冲突检查并写回组件。
- 查询与战斗接入：`anvilMerge` 合并同物品/附魔书、修复耐久并返回等级花费；`weaponBonus` 为锋利/
  亡灵杀手/节肢杀手/力量提供伤害加成；`protectionReduction` 合并保护/火焰保护/弹射物保护/爆炸保护
  与摔落保护（上限 80%）；`miningSpeedMultiplier` 对应效率；`durabilitySaved` 对应耐久；
  `mend` 每 2 点经验修复 1 点耐久；`knockbackLevel`/`fireAspectLevel`/`lootingLevel` 接入 `Combat`
  的击退、火焰附加与抢夺掉落；`fortune`/`silk_touch` 接入 `BlockActions` 掉落；`respiration` 接入
  水下呼吸；`frostWalkerLevel`、`depthStriderLevel`、`swiftSneakLevel`、`soulSpeedLevel`、
  `featherFallingLevel` 及武器/工具查询供移动、环境与模组逻辑读取。经验修补由 `ExperienceService`
  在授予经验时自动触发并回写物品栏/装备及经验广播。
- 附魔台/铁砧/砂轮/锻造台与组件联动：附魔台在物品栏 0 放入可附魔物品、槽 1 放入青金石后显示候选项，
  槽 2 为所选附魔的虚拟结果，取走时扣除候选经验等级并消耗青金石/物品；`MenuSession` 在接受结果前
  统一校验经验余额。砂轮移除附魔或合并同物品修复；铁砧调用 `anvilMerge` 并扣除返回花费；锻造台
  保留组件并写入下界合金升级或护甲纹饰 `CUSTOM_DATA`。附魔书可作为附魔台目标并产出带组件附魔书。

## 7. 方块行为与引擎钩子

当前标准 `Registries` 类型保持稳定；方块、物品、流体、实体、配方、战利品表与数据记录均由模组注册，引擎不内置具体内容。

- `BlockStateChangedEvent` 在直接邻居通知完成后由 `World.setBlockState` 发布，携带变更前/后的状态。监听器可用它推导栅栏/墙连接、植物支撑和重力调度，而不会与原始状态变更竞态。
- `BlockStateHelper` 按名称提供带类型的属性访问（`has`、`value`、`with`、
  `withIfPresent`），供事件监听器使用。
- `World.triggerRandomTick(BlockPos)` 为一个已加载位置发布确定性的 `BlockRandomTickEvent`，
  而无需等待按区段的随机选择。正常世界 tick 每 tick 每个区块区段采样一个单元格，仅当至少存在一个监听器且该区段包含至少一个方块声明了 `BlockSettings.randomTickable(true)` 的状态时执行；没有合格单元格的区段会被跳过且不分发事件。世界随机 tick 分发每 tick 复用一个 `BlockRandomTickEvent` 实例，因此监听器必须同步消费它，且不得持有事件引用。
- `SignBlockEntity` 在常规的类型化方块实体数据映射中存储四行正面文本和一个颜色；`ToolClass.HOE` 扩展了工具家族枚举以支持锄类工具。
- 基础事件行为：
  - **门 / 活板门 / 栅栏门**：`BlockUseEvent` 切换 `open`；切换门时会同步更新成对的上/下半部分，前提是两个状态共享同一个门方块。
  - **按钮 / 压力板**：使用或 `EntityStepEvent` 设置 `powered = true`，并调度一个
    10 tick 的已调度方块 tick 将其重置为 `false`。
  - **栅栏 / 墙 / 玻璃板**：四个侧面属性（`north`、`east`、`south`、`west`）在
    邻居更新和状态变更时更新，连接到完整实心立方体以及栅栏/墙/门类方块。
  - **植物支撑**：作物、树苗、花、矮/高植物、蘑菇、水生植物、
    甘蔗、仙人掌和藤蔓在支撑方块被移除时破坏。
  - **作物生长**：带有 `crops` 标签且 `age` 为 0..7 的作物方块每次随机 tick 增加一个年龄，最高到 7；甘蔗和仙人掌推进 `age` 0..15。只有启用了
    `BlockSettings.randomTickable(true)` 的方块（作物、树苗/菌类/繁殖体、甘蔗和仙人掌）
    才会被采样；基础行为通过惰性 `IdentityHashMap` 缓存每个方块的元数据，避免在每次事件中重新查询注册表和标签。
  - **树苗生长**：树苗/菌类/繁殖体推进 `stage` 0→1，然后当上方已加载空间可替换时生长出确定性的树干/树冠（poplar 使用 `red_poplar_leaves`）。
  - **重力**：沙子、红沙、砂砾和滴水石锥在下方方块缺少完整实心立方体支撑时调度方块 tick，并向下移动到第一个受支撑位置。
  - **告示牌 / 容器 / 工作站**：告示牌使用 `SignBlockEntity`；木桶和潜影盒复用
    27 槽的 `ChestBlockEntity` 工厂；高炉和烟熏炉复用可 tick 的 3 槽
    `FurnaceBlockEntity`；床和营火使用通用方块实体。`StationInteractions`
    继续处理箱子/熔炉风格交互，包括通过这些子类处理的木桶/潜影盒和高炉/烟熏炉。
- **液体中放置**：`BlockActions.canReplaceForPlacement(BlockState)` 将可替换方块与液体（源状态与流动状态）统一视为可放置目标；`BlockActions.tryPlace` 在放置事件前后分别检查目标状态，避免事件监听器修改目标后的竞态；`BlockEditService.handlePlaceEdit` 使用同一判定并拒绝可替换/液体方块作为支撑，客户端与服务端行为一致。`TargetingTest`、`LiquidPlacementTest`（2 项）与网络集成测试覆盖。
- 方块属性约定：楼梯（`facing`、`half`、`shape`，40 个状态）、台阶（`type`，3 个）、
  栅栏（4 个侧面，16 个）、墙（`up` + 4 个侧面，32 个）、栅栏门（`facing`、`open`、`in_wall`，16 个）、
  门（`facing`、`half`、`hinge`、`open`、`powered`，64 个）、活板门（`facing`、`half`、`open`、
  `powered`，32 个）、原木/柱（`axis`，3 个）、树叶（`persistent`、`distance`，14 个）、树苗
  （`stage`，2 个）、作物（`age` 0..7）、告示牌（`rotation`/`waterlogged` 或墙上 `facing`/`waterlogged`）、
  悬挂告示牌（`attached`/`waterlogged`）、蜡烛（`candles` 1..4 + `lit`，8 个）、床（`facing`、
  `part`、`occupied`，16 个）、旗帜（`rotation`/墙上 `facing`）、玻璃板（4 个侧面，16 个）、
  滴水石（`vertical_direction`、`thickness`、`waterlogged`，16 个）、铜灯泡（`lit`、`powered`，4 个）。
- Deep Freeze 方块的属性定义稳定，状态排序保持一致以确保存档兼容性。

### 红石引擎与自动化

- **引擎模型。** `RedstoneEngine(EventBus[, maxUpdatesPerTick])` 是内容无关的确定性服务，订阅
  `BlockStateChangeFastEvent`、`BlockScheduledTickEvent`、`ChunkLoadedEvent`、`WorldTickEvent`、
  `BlockUseEvent` 与 `EntityStepEvent`；`registerWire(block, power, north, east, south, west)` 注册
  红石线，`registerComponent(blockId, RedstoneComponent)` 注册元件行为，`setComponentResolver` 为
  通用方块提供回退解析。红石线功率为 `0..15`，沿相邻线每格衰减 1，并传播弱充能、强充能与直接信号；
  实心完整且非液体/非可替换方块视为导电体，可被强充能并向相邻元件输出强充能。
- **队列、边界与重算。** 状态变化只入队受影响的线与元件，实际重算在 `WorldTickEvent` 末尾按队列顺序执行；
  每刻默认最多处理 `4096` 次（`DEFAULT_MAX_UPDATES_PER_TICK`），多余队列保留到下一 tick 并可通过
  `processedUpdatesThisTick`/`deferredUpdatesThisTick`/`pendingUpdates`/`lastProcessedTick` 查询。计划刻按
  “世界刻、序号”排序并去重，单世界上限 `65536`，超过抛出诊断；队列去重与每刻预算使反馈环保持有界。
  每世界状态存入 `WeakHashMap`；`ChunkLoadedEvent` 扫描区段调色板中的红石线/元件并重新入队，
  以恢复存档或加载区块中的线路与元件状态。
- **元件注册。** `BaseRedstoneContent` 注册 `redstone_wire`、`redstone_torch`/`wall_torch`、`lever`、
  `repeater`、`comparator`、`redstone_lamp`、`dispenser`、`dropper`、`hopper`、`observer`、`piston`/`sticky_piston`、
  `piston_head`、`moving_piston`、`daylight_detector`、`tripwire`/`tripwire_hook`、`rail` 与
  `powered_rail`/`detector_rail`/`activator_rail`、`iron_door`/`iron_trapdoor`、轻/重质测重压力板及通用
  门/活板门/栅栏门/按钮/压力板解析器；`mods:base` 提供对应方块实体/物品/战利品与属性定义。
- **已实现行为。** 红石火把反相并在快速振荡时烧尽后恢复；拉杆切换；中继器 1..4 tick 延迟与锁定；
  比较器 compare/subtract、容器满载度输出；红石灯、门/活板门/栅栏门、普通/测重压力板、绊线与绊线钩、
  探测/动力/激活铁轨、阳光探测器（含右键反相和周期更新）；发射器/投掷器弹出物品或投射物；
  漏斗在锁定/未锁定状态间传输物品；观察器脉冲；活塞/粘性活塞推动/拉动至多 12 格并拒绝不可推动方块、
  世界边界、方块实体及脆弱方块（脆弱方块按破坏掉落处理），活塞头失效会收回。
- **测试。** `mods:base` 的 `RedstoneSystemTest`（7 项）覆盖线路弱/强充能、功率衰减与循环有界；
  火把反相/烧尽恢复；中继器延迟/锁定与比较器 compare/subtract/容器输出；红石灯、门/活板门/栅栏门、
  压力板/测重压力板、绊线、铁轨与阳光探测器响应；活塞推拉、不可推动方块、12 格上限与持久化；
  漏斗锁定/容器传输；发射器/投掷器、观察器与反馈环有界。`client-core` 的 `RedstoneBlockVisualTest`
  验证红石状态的功率/连接方向、发光与状态精灵。`ChunkLoadedEvent` 重算与 `WorldTickEvent` 队列由测试
  世界 tick/保存往返覆盖。
- **剩余边界。** 音符盒及音频交互、活塞推动实体、`moving_piston` 位移动画、矿车/运输矿车/漏斗矿车及
  其铁路物理、红石比较器与潜影盒/各类容器的全部交互、红石粉信号强度在复杂斜向连接中的精确视觉与
  模拟器方块更新优先级仍未实现；这些边界按当前内容/引擎模型保留，不冒充完整原版红石。

## 8. 流体注册表、模拟、接触与生存

- **流体内容 API。** `dev.modvoxel.api.content.Fluid` 是不可变的 `(block, settings)` 定义，注册在 `Registries.FLUID` 中；`Fluid.block()` 是液体方块的 id。
  `FluidSettings` 通过 `FluidSettings.builder()` 构建并严格校验每个值：流动距离与
  tick 延迟、光照/雾/色调/半透明呈现、密度/黏度、阻力/浮力/重力因子、
  水平 `swimSpeed`、每 tick 的 `swimUpAcceleration`/`swimDownAcceleration`、每秒伤害与间隔、溺水/空气消耗、火焰标志、无限源和实体推动标志，以及整数
  `levelPropertyName`、布尔值 `fallingPropertyName` 和 `sourceLevel`。引擎不硬编码任何具体流体。
- **运行时查询。** `World.fluidAt(x, y, z)` / `fluidAt(BlockPos)` 仅对已加载单元格返回 `Optional<FluidState>`，绝不生成区块。`FluidState` 暴露已注册的 `Fluid`、具体
  `BlockState`、液位、下落标志以及 `[0, 1]` 范围内的表面高度；对于非下落且处于源等级的单元格，`source()` 恰好为 true。只有绑定到已注册 `Fluid` 的液体方块才会生成 `FluidState`；未注册的液体方块不产生流体状态，并被接触与物理查询忽略。
- **模拟。** `FluidSimulation` 是确定性的、事件驱动的服务，订阅
  `BlockStateChangeFastEvent`、`BlockScheduledTickEvent` 和 `ChunkLoadedEvent`。构造器签名为
  `FluidSimulation(EventBus, Block, FluidSettings, int)`，严格校验流体方块上
  `FluidSettings` 声明的液位/下落属性；`FluidSimulation.register(ModContext, Block, Fluid[, int])`
  直接从已注册的 `Fluid` 创建实例。已有流体状态变更会在 `FluidSettings.tickDelay()` tick 后调度更新；
  存档加载时已含流体的区块立即补排程（`ChunkLoadedEvent` 恢复已加载/生成区块流体），生成区块的加载事件排队到
  下一次世界 tick 开头分发，避免工作线程修改模拟状态；初始及边界扫描均不生成未加载区块。待处理位置按世界存放在
  `WeakHashMap` 中，队列为空时移除对应条目，避免世界对象保留泄漏；`WorldScheduledTicks` 使用已加载状态查询，
  跳过未加载区块且不触发生成；非流体状态变化不创建 pending 映射或邻接扫描。世界 `World.tick` 与 `GameRuntime.tick`
  驱动调度流体刻。规则：源方块向下以 falling 列扩散，并以
  `sourceLevel - 1` 向水平方向扩散；下落列在上方没有流体时排空，受阻时向水平方向扩散；
  流动单元格推导为 `max(neighbour effective level) - 1`，在 `sourceLevel - flowDistance`
  下限处停止，并会在低于该下限时排空。可选的无限源形成要求两个水平源，以及下方为实心或同种流体的源。固体/不可替换单元格永不被替换，所有读写都限定在已加载区块内。每 tick 处理受
  `maxUpdatesPerTick` 限制（默认 128），多余更新延迟一个 tick，并通过 `processedUpdatesThisTick()`、
  `deferredUpdatesThisTick()`、`lastProcessedTick()`、`pendingScheduledCount()` 与 `minSpreadLevel()` 报告。
- **接触与事件。** `EntityPhysics.liquidContact(world, entity)` 和
  `liquidContact(world, box, eye)` 采样已加载的流体单元格并返回 `FluidContact`（选中的
  `FluidState`、接触标志、眼睛是否实际位于流体表面下方、浸没高度和
  表面 Y）。`FluidEvents.update(world, entity, contact)` 在流体方块转换时发布观察性的 `FluidEnterEvent` 和
  `FluidExitEvent`，并将活动状态存储在实体的仅运行时状态中。
  `FluidPhysics.tickEntity(world, entity, tick)` 更新转换，并在可被伤害间隔整除的 tick 上施加配置的接触伤害；`FluidPhysics.updateContact` 是帧驱动的等价方法。`Survival` 仅当眼睛位于流体表面以下且该流体设置要求溺水时才会消耗空气并触发溺水。
- **物理辅助方法。** `EntityPhysics.isInLiquid` 是基于已加载区块的方块级液体检测。
  `applyLiquidPhysics(World, Entity, Vec3, double, double)`、
  五参数 `applyLiquidPhysics(..., swimDownInput)` 和计时重载
  `applyLiquidPhysicsStep(..., deltaSeconds)` 都读取接触流体的阻力、浮力、重力因子、游泳加速度设置与 `liquidSwimSpeed` 水平
  倍率；实体不在液体中时返回原速度。物品实体获得流体阻力、降低的重力和浮力。`PlayerBody` 使用相同的接触采样实现减速游泳、上/下游泳输入、空气/溺水、伤害性流体生命损失、进入/退出事件以及在世界出生点的自动重生；`health()`、`airSupply()`、
  `respawnCount()`、`fluidContact()`、`isEyeSubmerged()` 和 `activeFluidState()` 暴露这些状态。
- **游泳速度。** 水使用 `swimUpAcceleration = 0.045`、`swimDownAcceleration = 0.02`，终端速度约为上浮 `3.75`、
  静止下沉 `-0.75`、下潜 `-2.75` 格/秒；熔岩使用 `swimUpAcceleration = 0.06`，终端上浮约 `1.08` 格/秒，
  明显慢于陆地跳跃约 `8.4` 格/秒。`EntityPhysics`/`FluidPhysicsSupport`、`BaseFluidContent` 与测试内容配置同步。
- **基础流体。** `BaseMod` 注册 `modvoxel.base:water` 和 `modvoxel.base:lava` 流体及标签
  `BaseMod.WATER_FLUID_TAG` / `LAVA_FLUID_TAG`。液体方块使用 `level`（8..1，默认 8）和 `falling`
  属性；水具有 7 格流动距离、5 tick 延迟、无限源、溺水和浮力，垂直游泳加速度为上浮 `0.045`、
  下潜 `0.02` 每 tick；岩浆发光等级 15、距离 3、延迟 30、每秒 4 点伤害、非半透明且不溺水，
  垂直游泳加速度为上浮 `0.06`、下潜 `0.02`。`FluidInteractions`
  确定性地转换接触的水/岩浆单元格：岩浆源会产生黑曜石，流动岩浆接触水源会产生石头，流动岩浆接触流动水会产生圆石。`lava`、黑曜石
  方块/物品及自身战利品表均已注册；水的 16 个状态保持稳定排序，其中 variant 0 为完整源状态，MVXW v4 存档往返保持流动/下落状态。
 - **已知缺口。** `pushesEntities`、`extinguishesFire`/`ignites` 仅是数据设置（引擎
   尚无流场实体推动或火焰状态模型）。客户端查看器通过 `LiquidAppearance` 使用已注册的
   `FluidSettings` 雾/密度/色调/半透明度/光照；流动水网格通过 `ChunkVisualTable`/`LiquidState` 消费引擎
   `FluidState` 的表面高度与下落状态，并在流体状态变化时由 `ChunkRenderer` 自动重建所属及边界相邻区块。
- **测试。** `mods:base` 的 `WaterFluidTest`（6 项）覆盖水的状态/variant 0、确定性的水平流动距离与固体阻挡、
  双源稳定、下落/移除排空、已加载流体补排程且不生成区块、源移除回流与岩浆延迟/距离、
  有界 1000 单元格更新与延迟计数、受控的水中上浮/下潜/水面离开速度，以及当前 MVXW v4 流动/下落状态往返。
  `FluidSystemTest`（3 项）覆盖流体注册表/标签/设置、岩浆流动距离、确定性的
  水/岩浆反应、表面/眼部接触、溺水/岩浆伤害、进入/退出事件以及设置驱动的
  游泳/阻力。引擎 `FluidContractTest` 覆盖严格的设置校验以及已注册流体/未注册液体契约；
  `EntityPhysicsWaterTest`（4 项）覆盖仅限已加载区块的液体检测、干运动一致性、水中阻力、
  减速上浮与输入校验；`LiquidPlacementTest`（2 项）覆盖液体源/流动/未注册液体的放置替换与邻接流体更新；
  `GameRuntimeTest` 覆盖运行时刻驱动的水扩散/下落。`client-core` 的 `PlayerBodyTest`（3 项）覆盖减速水平游泳、
  上下游泳输入、眼部浸没时的空气消耗、流体进入/退出事件、岩浆伤害和自动出生点重生；`UnderwaterOverlayTest`、
  `UnderwaterStateTrackerTest` 与 `ChunkRendererFluidUpdateTest` 覆盖全屏水下遮罩、滞回过渡与流动水网格重建。

## 9. 区块快照、并发与性能

- `World.loadChunkSnapshot(chunkX, chunkZ)` 在必要时生成区块，并返回其区段调色板和打包数组的不可变 `ChunkSnapshot` 深拷贝。
  `World.snapshotLoadedChunk(chunkX, chunkZ)` 在未加载时返回空 Optional，且不触发生成。
  `World.chunkVersion(chunkX, chunkZ)` 从 1 开始，并在每次有效的方块状态
  编辑时递增。
- `ChunkSnapshot` 暴露区块 X/Z、`minY`、`height`、`sectionCount`、`version`、区段快照
  以及快照级调色板。`SectionSnapshot` 暴露其区段索引、`minY`、`palette`、
  `paletteStateId`、`bitsPerEntry`、`state`、`stateId` 和 `copyPackedData`。区块局部 X/Z 为
  `[0, 15]`；列局部 Y 为 `[0, height())`；`stateAtWorld` 接受绝对世界坐标。
  状态 id 只对生成它的快照有效。
- 快照不可变、带版本，并可安全供工作线程并发读取。世界线程编辑通过每个区块的锁与快照捕获
  同步；在生成线程上的生成重入是无锁的。`ChunkSnapshotTest` 覆盖不可变性、版本、
  并发生成/编辑/tick，以及并发请求同一区块时的单次生成行为。
- 支持热路径变更：在 `World` 中缓存区块持有者和世界边界；每区块轻量读写锁；
  `ChunkSection` 中的惰性小调色板查找与快速打包路径；缓存 `BlockState` 哈希与规范化
  `BlockState.with` 结果；可复用的地形/管线暂存数据；以及 `EntityPhysics` 中每次移动的方块查找缓存。
- 随机 tick 与方块更新热路径：`World.tickRandomBlocks` 跳过没有合格单元格的区段，
  每 tick 复用一个 `BlockRandomTickEvent`，迭代缓存的区块持有者数组快照，
  并使用打乱后的区块键哈希。`World` 维护一个 2048 槽的开放寻址区块
  持有者缓存，在 `getBlockState`/`getLoadedBlockStateOrNull`/邻居查找中消除按次查找的装箱 `Long` 键和临时 `ChunkCache` 对象。引擎和基础模块的热监听器使用
  可复用的原始坐标 `BlockStateChangeFastEvent` 分发（对嵌套重入变更进行深度池化），
  避免为每次方块更新分配 `BlockPos`、六个邻居事件和一个状态事件；公共的
  `BlockNeighborUpdateEvent`/`BlockStateChangedEvent` 快照仍可供订阅它们的模组使用。
  基础方块行为和流体调度由单次快速状态变更分发运行，并通过守卫对非支撑性的植物年龄变更
  跳过侧面/支撑/流体邻居扫描。`SimpleEventBus` 使用带索引的写时复制遍历进行分发，
  避免为每个事件分配迭代器。已调度方块 tick、方块实体和实体的 tick 快照复用缓冲区；
  `FluidSimulation` 的待处理位置使用原始开放寻址坐标存储并按世界放入 `WeakHashMap`，队列为空时移除条目；
  非流体状态变更不创建待处理映射节点或邻接扫描，并将生成区块的加载事件排队到世界 tick 线程分发；
  基础随机 tick 行为在 `IdentityHashMap` 中缓存每个方块的元数据。
- 世界生成热路径变更：`mods:biomes` 的 `ClimateBiomeSource` 将所有生物群系标识符预计算为
  常量，每个注册表解析一次 `Biome` 条目，并按工作线程/种子/区块缓存选中的 16x16 生物群系数组，
  使地表、装饰和特征阶段共享一次气候计算。
  `mods:deepfreeze` 的 `DeepFreezeFeatures` 缓存已解析的冷暖生物群系与冰/石状态，
  `mods:kit` 的 `OreVeinFeature` 缓存矿脉目标方块；特征阶段使用静态标识符、ResourceLocations 和偏移表，消除基础世界生成中的每区块 `ResourceLocation`
  正则校验、`Optional` 键查找和偏移数组分配。
- 当前性能验证由共享主机上的单线程基准工具执行，分配量保持稳定，耗时随主机负载波动；工作负载规模与当前内容注册计数保持一致。

 随机 tick 行使用确定性 `RandomTickPerformanceTest` 测试工具，在加载基础模组的情况下覆盖 169 个已加载
 区块。种子 4242 生成的地形不包含任何选择启用随机 tick 的方块，因此循环跳过每个区块的全部 24 个区段，且不分发事件；
 压力用例用 age-0 小麦填满每个区段，覆盖密集生长/邻居
 工作负载；当前在共享主机上约为 1.1–6.2 ms/tick 和 34–106 KB/tick，剩余分配来自一次性
 区段调色板增长。快速
 事件路径由 `FastBlockDispatchTest` 覆盖（嵌套分发、快照兼容性、区块
 缓存），`OverworldBehaviorTest.eligibleSectionDispatchesOneFilteredRandomTickPerWorldTick`
 验证填满的合格区段每 tick 仍恰好分发一个事件，并且
 `BlockHooksTest` 覆盖事件复用和区段资格统计。

 区块生成行使用确定性 `ChunkGenerationPerformanceTest` 测试工具：先完整生成一轮 13x13 区块网格
 （169 个区块，种子 4242），完成类加载、一次性标识符与生物群系表缓存以及 JIT 预热；随后在
 5 个独立世界中各生成完整网格，以 5 轮全网格平均耗时和每轮连续 16 区块最小稳定窗口的中位数
 作为抗并行调度抖动的测量指标，同时保留 20 ms/chunk 与每区块分配上限约束。测量覆盖主世界气候
 生物群系选择、地表、树木、冷暖洞穴、矿脉与沙漠仙人掌特征。当前设计通过预计算标识符与
 生物群系表缓存避免按列气候重算和按区块的 `ResourceLocation` 校验。同一测试还对
 `World.snapshotLoadedChunk` 测量 20 轮（3,380 个快照）作为网格化数据边界：本次每个不可变快照
  约 0.0279 ms 和 23,976.9 B。

### 一致性规模性能验证

`EnginePerformanceTest`（位于 `mods:base`）测量多模组工作负载的耗时与分配稳定性；当前工作负载规模与
[`content-parity-26.4.1.md`](content-parity-26.4.1.md) 中的合并内容计数一致。共享主机上的计时会随
并发构建波动，分配列保持确定。

当前热路径设计要点：

- `World` 在支持墓碑标记安全机制的原始缓存中对未加载区块探测进行负缓存，并使用
  SplitMix64 槽位混合；对缺失区块的重复查找避免装箱 `Long`。它还缓存
  实体/方块实体集合视图，暴露无分配的 `entityOrNull`/`entityAt`，
  按方块状态缓存 `FluidState`，并将事件监听器存在性缓存于单调递增的
  `EventBus.listenerVersion()` 之后，从而让状态变更避免重复探测监听器映射。
- `EntityPhysics` 使用原始数值计算实体边界，避免分配 `Aabb`；对完全受阻的移动返回
  共享零向量；采样流体状态时不使用 `Optional`；实体
  tick 采样一次流体接触，并在生存逻辑和流体物理之间共享。状态效果运行时
  对无效果的实体立即返回；AI 目标查找使用 `targetOrNull` 和
  `entityAt`，`TargetGoal` 避免重复的最近目标扫描，空目标调度器跳过上下文
  创建，移动使用原始轴 API。
- `RecipeManager` 按物品索引合成/烹饪/切石候选（包括标签成员），
  每次查找只预计算一次网格边界，并在尺寸
  不匹配时避免网格/存在列表分配。`LootTableRoller` 避免 `Optional` 物品查找，并避免单次
  掉落时的列表增长。`SimpleEventBus` 对 `hasListeners` 使用单次监听器映射查找，并直接分发监听器，
  不进行每次调用的 `Class.cast`。
- `ChunkSection` 在相等比较前检查调色板身份；`Block`/`BlockProperty` 对属性和值索引使用身份映射；
  `TerrainShape` 缓存每区块表面高度（地形、地表
  和装饰阶段共享一次处理）；`mods:kit` 的 `BlockBehaviorEngine` 预计算作物/树苗目标
  状态，并对同方块年龄更新跳过支撑重扫。`ModClassLoader` 在各模组加载器之间缓存共享 API
  和 kit 类；一致性生物运行时使用身份集合和原始
  漫游目标。

音频相关的引擎开销被限制在有订阅监听器的事件上：无监听器时不会分配
step、流体转换和方块实体 tick 事件，状态变更分发使用池化且每个事件零分配。客户端音频热路径（`GameplaySoundSink` →
`AudioEngine.playSpatial`/`playGlobal`）解析缓存的材质/动作 id，并将池化的
`RawPlay` 条目加入有界无锁队列，每次调用零分配
（`AudioPerformanceTest`），而模组/句柄播放仍使用 `PositionalSound`/`DeferredHandle`
路径。引擎侧仅暴露轻量事件和缓存监听器检查。
## 10. 世界生成与生物群系

- `BiomeSource`（`dev.modvoxel.engine.worldgen`）将 `(world, worldX, worldZ)` 映射到一个已注册的
  `Biome`；世界按维度 id 解析 `modvoxel:biome_source`，未安装来源时回退到默认生物群系。
  `World.biomeAt(x, z)` 重新计算该列的确定性生物群系。
- `SurfaceStage` 和 `DecorationStage` 读取选中列的生物群系，用于地表/地下方块
  以及每个生物群系的树干/树叶/密度。树木会被裁剪到正在生成的区块内。
- `ClimateBiomeSource`（`mods:biomes`）根据种子和列坐标使用三个确定性值噪声场：
  温度 `[-1, 1]`、湿度 `[0, 1]` 和大陆度 `[-1, 1]`。分段气候表
  在已注册的主世界生物群系中进行选择；起始维度默认生物群系为 `modvoxel.biomes:meadow`，
  `cold_peaks` 与 `ice_caves` 由 `mods:deepfreeze` 注册；`BiomesContent` 将气候源注册在
  `modvoxel.base:starter` 键并供 `mods:base` 的 `starter` 维度使用。选择使用预计算的
  生物群系标识符与每工作线程 16x16 区块生物群系缓存，选择结果与未缓存计算一致。
- 最终注册表包含 69 个生物群系（`mods:biomes` 提供主世界群系数据与 `modvoxel.base:starter`
  气候源，`mods:deepfreeze` 提供 `cold_peaks`/`ice_caves`，`mods:base` 提供默认维度与基础群系），
  涵盖 plains、forest、taiga、meadow、snowy_plains、snowy_taiga、snowy_slopes、frozen_peaks、
  jagged_peaks、grove、snowy_beach、ice_spikes、old_growth_pine_taiga、birch_forest、
  old_growth_birch_forest、dark_forest、flower_forest、pale_garden、windswept_hills、cherry_grove、
  swamp、mangrove_swamp、desert、badlands、savanna、savanna_plateau、jungle、bamboo_jungle、
  sparse_jungle、beach、river、ocean、warm_ocean、frozen_ocean、stony_shore、lush_caves、
  dripstone_caves、sulfur_caves、the_end、the_void、`cold_peaks`、`ice_caves` 等全部数据条目
  （完整计数见 [`content-parity-26.4.1.md`](content-parity-26.4.1.md)）。
- 生物群系地表使用已注册的官方方块：grass_block/dirt、sand/sandstone、red_sand/
  terracotta、mud/dirt、gravel/stone、snow_block/packed_ice/stone、moss_block/stone、
  dripstone_block/stone；生物群系树木使用已注册的 oak/spruce/birch/dark_oak/jungle/acacia/
  cherry/mangrove/pale_oak/poplar 等原木与树叶家族。
- 通用主世界方块行为由 `mods:kit` 的 `BlockBehaviorEngine` 提供，`mods:base` 初始化时注册监听器；
  矿脉特征由 `mods:kit` 的 `OreVeinFeature` 提供：
  - `mods:minerals` 在 `ChunkGeneratedEvent` 上按 7 组主世界矿与 `mods:copper` 的铜矿对生成
    2×2 矿脉（共 8 种石头/深板岩矿对），石头矿脉位于世界 Y 4..18，深板岩矿脉位于 Y -54..-13，
    替换基础石头。
  - `mods:deepfreeze` 的 `DeepFreezeFeatures` 在 `ChunkGeneratedEvent` 上确定性生成寒冷列冰洞
    （浮冰/方解石外壳、冰锥链、冰晶、脆冰裂缝和冰川矿石矿囊）与温暖列普通石头洞穴空腔，并处理
    冰锥生长/支撑/坠落与脆冰开裂行为；`mods:flora` 的 `FloraFeatures` 在沙漠生物群系地表上方确定性生成仙人掌。

### 结构与自然特征

- `dev.modvoxel.engine.worldgen.NaturalFeatureGenerator` 由配置与冻结注册表驱动，在单个
  `ChunkColumn` 内确定性生成洞穴口袋、峡谷、湖泊、河流、植被与冰刺；配置可限定维度、开关各特征、
  指定植被群系与植物方块列表、指定冰刺群系及冰/浮冰方块。生成器不读取邻接区块，适合挂接在
  `ChunkGeneratedEvent`；`mods:biomes` 为主世界注册了洞穴、峡谷、湖泊、河流、平原/草甸/稀树草原/
  樱花林植被与雪原/冰刺冰刺特征。
- `StructureTemplate` 声明有界尺寸（每轴 ≤64）的局部方块、容器标记与实体标记及锚点；
  `StructurePlacement` 声明模板 id、间距、间距保留、盐、允许群系与维度；`StructureGenerator`
  按放置 id 排序并在每个网格单元内以世界种子确定性选择模板与原点。跨区块结构由每个区块只裁剪
  写入自己的方块/容器/实体标记完成，不加载邻接区块；容器用 `LootTableRoller` 确定性填充战利品表，
  实体标记在区块内生成对应实体。
- `DimensionTerrainGenerator`（`modvoxel:dimension_terrain_generator`）允许模组按维度 id 注册专用
  地形/表面/装饰生成器；默认 `TerrainStage`（阶数 0）、`SurfaceStage`（100）与 `DecorationStage`（200）
  在存在对应生成器时完整委托，不再套用主世界通用地形阶段。`StructureGenerator` 通过同一接口取得
  `surfaceY` 并跳过虚空列，同时按 `StructurePlacement.underwater()` 区分陆地与水下放置条件。
- `mods:biomes` 注册 13 个原创结构模板与对应放置：主世界 5+3 个（`village_house`、`temple`、`ruin`、
  `camp`、`trial_entrance`、`desert_temple`、`jungle_temple`、`ruined_portal`）、下界 2 个
  （`nether_fortress`、`bastion_remnant`）与末地 2+1 个（`end_city` 含末地船、`end_ship`），以及
  海底神殿 `ocean_monument`（`underwater=true`，仅在液体海平面以下生成）。战利品表覆盖
  `chests/{village_house,temple,ruin,camp,trial_entrance,nether_bridge,bastion_bridge,bastion_treasure,bastion_hoglin_stable,end_city_treasure,end_ship_treasure,monument,desert_temple,jungle_temple,ruined_portal}`；
  每个模板都声明实际方块、战利品容器与实体标记（烈焰人、凋灵骷髅、岩浆怪、猪灵/猪灵蛮兵/疣猪兽、
  潜影贝/末影人、守卫者/远古守卫者、骷髅/僵尸等），无空壳模板。
  测试验证跨区块生成、确定性、与请求次序无关、容器/实体完整、战利品非空以及单区块生成不加载邻接区块。

### 维度、传送门与世界组

- `mods:biomes` 注册 `modvoxel.base:nether` 与 `modvoxel.base:the_end` 两个维度及其专用群系源：
  `NetherBiomeSource` 在 `nether_wastes`、`soul_sand_valley`、`basalt_deltas`、`crimson_forest`、
  `warped_forest` 间确定性选择；`EndBiomeSource` 在主岛 `the_end` 与外围 `end_highlands`、
  `end_midlands`、`end_barrens`、`small_end_islands` 间确定性选择。`NetherTerrainGenerator`
  生成下界岩地板、基岩顶棚、每区块保证可见的熔岩海洼地、按群系铺设的灵魂沙/灵魂土/玄武岩/黑石/
  绯红与诡异菌岩及下界石英/金/远古残骸矿脉，并点缀萤石簇、绯红/诡异菌树（菌木、疣块、菌光体）、
  菌索/菌类、下界疣、灵魂火与玄武岩柱。`EndTerrainGenerator` 生成末地石主岛、主岛与外岛之间的
  虚空隔离带、确定性噪声外岛、黑曜石柱与末影水晶、原点返回传送门平台（基岩/末地石砖/末地传送门/
  末地传送门框架/末地烛/龙蛋）、主岛边缘与外岛紫颂植物及紫颂花。下界要塞、堡垒残骸、末地城、
  末地船与海底神殿等结构通过模板放置层与专用地形表面 Y 协作生成。
- `PortalLink` 是有向维度链接记录并注册于 `PortalLink.REGISTRY_TYPE`，声明源/目标维度、传送门方块、
  框架方块、坐标倍率、冷却 tick、搜索半径与是否构建返回传送门；`PortalBuilder` 识别竖直 2×3 内部
  4×5 框架（沿 X 或 Z）与水平 3×3 末地风格框架并点燃；`PortalService` 按链接 id 确定性匹配，
  缩放目标坐标、复用附近既有传送门或搜索安全落点/构建返回平台与传送门，最后原子迁移实体并设置冷却。
  `mods:biomes` 注册 `starter↔nether`（倍率 0.125/8、黑曜石/下界传送门）与
  `starter↔the_end`（末地传送门框架/末地传送门）链接。
- `WorldGroup` 让多个维度共享冻结注册表、事件总线、生成管线与种子，每个维度拥有独立区块/实体/
  方块实体存储，并按逻辑刻推进各世界。`WorldGroupStorage` 使用 `MVXG` v1 清单 `group.mvxw`
  （魔数 `0x4D565847`、格式版本 1、种子、维度数量与排序后的维度 id/文件名），每个维度写入独立
  `dimension-N.mvxw` MVXW 文件；读取严格校验版本、重复维度、非法文件名、文件维度/种子不匹配、
  截断与尾部数据，并在返回前完成全部维度加载。

## 11. 世界存档格式版本 4

`BinaryWorldStorage` 写出并加载当前 MVXW 版本 `4`（文件魔数 `0x4D565857`，格式版本 `4`）。等价世界按稳定排序输出字节一致的存档，加载通过严格校验后返回世界；非版本 4（包括版本 3/2/1）直接拒绝。版本 4 在版本 3 的昼夜时间、天气/剩余刻与规则表之上，新增带库存实体（箱子船、运输矿车、漏斗矿车等）、实体装备/效果/数据的完整记录，以及容器方块实体与持久化世界数据（含进行中的袭击状态）。

- 文件头与区块：`magic`、`formatVersion`、UTF 维度 id、种子、昼夜时间、天气/剩余刻、规则表、区块数量、实体、方块实体与排序后的持久化世界数据；每个区块写入 `chunkX`、`chunkZ`、`sectionCount`，每个区段写入 `bitsPerEntry`、调色板（方块 id 与 `variantIndex`）以及打包后的 long 数据。
- 实体：id、类型 id、位置/速度/朝向/着地/生命值、状态效果、排序后的视觉标志、kind 字节（`0` 普通实体、`1` 物品实体、`3` 带库存载具；`2` 保留为无效）、物品实体载荷（物品 id、数量、规范化数据组件负载、`age`、`pickupDelay`）或实体库存槽位、生存字段（`foodLevel`、`saturation`、`exhaustion`、`airSupply`）、排序后的装备条目（槽位、物品 id、数量、组件负载）、目标实体 id 与按键排序的类型化数据标签（字节/短整型/整型/长整型/浮点/双精度/字符串/布尔/数组）。骑乘关系通过乘客的 `vehicle_id` 数据键保存并在加载后重新挂接。
- 方块实体：坐标、类型 id、kind 字节（`0` 通用/工厂、`1` 箱子、`2` 熔炉）、按键排序的数据标签以及可选物品栏。告示牌、炼药锅、唱片机等通过对应工厂恢复；木桶和潜影盒使用 kind `1`（`ChestBlockEntity`，27 个槽位）；高炉和烟熏炉使用 kind `2`（`FurnaceBlockEntity`，3 个槽位）；床和营火使用通用方块实体。
- 所有物品堆栈以物品 id、数量与 `DataComponentCodec` 负载保存；加载验证组件长度上限、未知/重复/乱序组件、值树范围、堆叠数量与物品最大耐久，组件错误以 `WorldStorageException` 快速失败。
- 严格校验以 `WorldStorageException` 拒绝不支持的格式版本、未知方块/物品/实体类型/效果/方块实体类型/视觉标志 id、无效的变体/数量/倍率/生命值/持续时间/生存值/实体或方块实体 kind、重复的 id/键/槽位/位置、不允许的装备物品堆、方块实体类型不匹配、畸形标签、数组上限、截断文件以及尾部多余字节。
- 验证：引擎 `BinaryWorldStorageTest` 覆盖方块/区块/设置往返以及损坏与截断文件快速失败；`WorldPersistenceTest`、`NaturalSpawnAndEntityDataTest` 覆盖装备/生存/物品实体/组件/目标/数据标签/箱子与熔炉/实体库存/骑乘与当前格式的严格诊断；`mods:base` 的 `BaseMobSystemTest` 覆盖生物数据、AI 重挂接以及村民/交易/袭击场景，`mods:biomes` 的 `WorldgenDimensionPortalTest` 覆盖 3 维度 MVXG v1 往返，`NetherEndWorldgenTest` 覆盖下界/末地地形、结构战利品/实体与跨维度存档往返；`OverworldContentTest` 与 `WaterFluidTest` 覆盖告示牌/木桶和流体状态。

## 12. 随附内容模组（`mods:*`）

`modules/mods/` 包含 CORE `mods:base`、LIBRARY `mods:kit` 与 21 个 THEME 内容家族包，
共 23 个包（22 个可加载模组描述符 + 无描述符的 kit）；`content/targets/26.4.1.json` 当前状态为
`migration`，`base: partial`、`kit: complete`、21 个主题全部 `partial`。每包 `kind`/`status`/
`contentScopes`/`originUpdates`/`requires` 记录在 `content/packs/*.json`，逐路径归属记录在
`content/ownership/26.4.1.tsv`（2997 条：block 1311、item 1686；theme 2398、placeholder 599）；
完整主题边界、迁移范围、缺口与依赖见 [`content-themes.md`](content-themes.md)。

- **`mods:base`（CORE，`partial`）**：starter（air/water/lava/stick/string、自检实体/效果/音效/方块实体）、
  水/熔岩流体与反应、共享方块实体类型/工厂、官方路径占位表、`starter` 维度、共享标签词汇表、
  默认群系注册，以及 `BaseMobRuntime` 的 15 个基础物种自然生成/AI/繁殖/掉落/刷怪蛋运行时。
- **`mods:kit`（LIBRARY，`complete`）**：共享内容目录、`ContentCatalog`、`Shape`/`FamilySupport`、
  迁移辅助、`BlockBehaviorEngine`、`OreVeinFeature`、`ResourceTsv`/`ShapeTable` 等；不注册内容。
- **21 个 THEME 内容家族包**：`color`、`copper`、`wood`、`stone`、`deepslate`、`tuff`、`dripstone`、
  `nether_stone`、`sandstone`、`ocean_blocks`、`end_blocks`、`amethyst`、`sculk`、`earth`、`minerals`、
  `equipment`、`farming`、`flora`、`workstations`、`biomes`、`deepfreeze`。各包的 `originUpdates`、
  归属计数与缺口见 `docs/content-themes.md` 第 3.5 节；`biomes` 提供 69 个生物群系中的主世界群系
  数据与气候源、下界/末地维度与传送门链接、自然特征及 13 个原创结构模板，`deepfreeze` 提供 Deep Freeze 冰/雪/方解石/灵魂页岩、Frostbite/ice_ball、冻结、
  `cold_peaks`/`ice_caves` 与唱片机播放列表等。

每个可加载包都在自己的描述符 id 命名空间中注册方块、物品、配方、战利品表、生物群系和实体；
共享标签词汇表、`modvoxel.base:starter` 维度与 `BiomeSource.REGISTRY_TYPE` 的
`modvoxel.base:starter` 气候源保留在公共基线上，`modvoxel.base` 同时作为未迁移官方路径的占位
owner。`mods:kit` 通过 `ModClassLoader` 共享工具类，模组之间不直接引用内部类。

内置内容的数据表位于各模组自身的资源命名空间 `modvoxel.<id>/data/` 下，通过
`ModContext.resources()` 与 `ResourceTsv`（或各模组的表加载器）在初始化阶段严格读取并缓存为
不可变记录；读取要求严格 UTF-8、固定列数、非空字段、无首尾空白与唯一首列，缺失或格式错误
立即抛出携带资源位置与行号的 `ResourceException`。完整资源文件清单见 [`resources.md`](resources.md)；
主要数据表包括：

- `modvoxel.base:data/parity/*.tsv`：未迁移占位基线（blocks 155、items 433、block_entities 26、
  entities 160、effects 40、enchantments 43、menus 11、particles 127、sounds 2049 行）。
- `modvoxel.base:data/advancements.tsv`：7 条基础进度定义（根、石龄、工作台、怪物猎人、面包、探索者、深度冻结）。
- `modvoxel.biomes:data/biomes.tsv`：主世界群系参数；`modvoxel.deepfreeze:data/*.tsv`：生物群系、
  实体、唱片机曲目、粒子、药水、进度、配方、切石与硫磺立方体原型。
- 内容家族表：`color`（color_blocks/colors/migrated_*/tag_names）、`copper`（block_kinds/
  oxidation_stages/waxed_suffixes）、`wood`（woods/poplar_leaves/migrated_*）、`stone`/
  `deepslate`/`nether_stone`/`sandstone` 等家族模板、`flora`/`farming`/`equipment`/`workstations`/
  `minerals` 等数据表；完整逐模块文件列表见 [`resources.md`](resources.md) 4.3 节。
- `modvoxel.kit:data/shapes.tsv`：`ShapeTable` 使用的 20 个声明式命名形状（9 列，按形状分组连续
  盒体并校验序号与坐标范围），供 `BaseBlockShapes` 的命名形状查询。

最终注册表计数为 **blocks 1314、items 1691、recipes 1079、loot 1224、biomes 69、block entities 56、
entities 164、effects 42、enchantments 44、sounds 2051、particles 129、menus 27、dimensions 3、
fluids 2**；详细家族计数、路径匹配覆盖与缺口见 [`content-parity-26.4.1.md`](content-parity-26.4.1.md)。
`mods:base` 的 `ParityContent` 保持占位注册基线，主题包按自身命名空间注册已迁移内容；
43 个官方附魔保留在 base 共享占位，`equipment` 另有自定义 `sure_grip`。归属表由
`verifyThemeOwnership`、`ContentOwnership`（app 与 Android）校验。官方 26.4.1 的结构类型/结构集/
数据模板、进度、药水与游戏规则的官方数据注册仍待补齐；原创经验/进度/规则/命令、附魔/酿造/药水运行时、
结构模板、3 个维度与传送门由引擎与 `mods:base`/`mods:biomes` 提供；伤害类型官方注册仍待补齐。

- **木材家族（13）**：oak、spruce、birch、jungle、acacia、dark_oak、mangrove、cherry、
  pale_oak、crimson、warped、bamboo 和 poplar。每个家族都有官方路径的原木/菌柄/菌核或
  竹方块变体、去皮变体、木板、楼梯、台阶、栅栏、栅栏门、门、
  活板门、压力板、按钮、告示牌、墙上告示牌、悬挂告示牌、墙上悬挂告示牌和架子，
  以及适用的树叶/树苗/菌类/根/菌岩或 poplar 彩色树叶。所有相关
  方块都带有方块物品、燃料值、自身/树叶战利品表、官方路径合成配方和
  标签（`logs`、`logs_that_burn`、`overworld_natural_logs`、按木材的 `*_logs`、`planks`、`leaves`、
  `saplings`、`stairs`、`slabs`、`fences`、`fence_gates`、`doors`、`trapdoors`、`buttons`、
  `pressure_plates`、`signs`/`hanging_signs`）。船/箱子船实体与物品由基础实体/物品注册提供。
- **石头、深板岩、凝灰岩和矿物家族**：石头/平滑石头/石砖/苔石/裂纹/
  錾制与圆石家族；花岗岩、闪长岩和安山岩及其磨制变体；砖块；
  深板岩、圆石/磨制/砖/瓦/裂纹/錾制变体；凝灰岩/磨制凝灰岩/凝灰岩砖/
  錾制凝灰岩；滴水石块和滴水石锥；黑石和磨制黑石砖
  家族；玄武岩/磨制/平滑玄武岩；砂岩和红砂岩的切制/平滑/錾制
  家族；海晶石/暗色/海晶石砖家族；紫珀；紫水晶块/芽/晶簇；幽匿
  基础方块；冰/蓝冰/霜冰；煤炭、铁、铜、金、钻石、红石、
  青金石、绿宝石、粗矿块和下界合金的矿物块；土壤/草方块/土径/耕地/灰化土/菌丝/
  缠根泥土/粗泥土；沙子/红沙/砂砾/黏土/泥巴/压实泥巴/泥砖；8 种石头和 8 种
  深板岩矿石变体。包含合成、熔炼和切石配方、战利品表和
  材质标签。
- **十六色家族**：羊毛、地毯、混凝土、混凝土粉末、陶瓦、带釉
  陶瓦、染色玻璃、染色玻璃板、蜡烛、旗帜 + 墙上旗帜、床、潜影盒，
  以及全部 16 种颜色的 26.3 羊毛台阶/楼梯和混凝土台阶/楼梯；16 种染料物品和
  用于给羊毛/地毯/床/潜影盒、混凝土粉末、彩色陶瓦/带釉
  陶瓦、染色玻璃/玻璃板、蜡烛、旗帜以及羊毛/混凝土建筑套件染色的配方。包含战利品表
  和颜色/功能标签。
- **铜家族**：横跨四个氧化阶段和涂蜡变体（8 个前缀）的 96 个方块，
  分为 12 种形状：铜块、切制铜、切制台阶、切制楼梯、錾制铜、铜格栅、铜
  灯泡（lit/powered）、铜门、铜活板门、铜链、铜栏杆和避雷针。
  包含合成、切石和蜜蜡涂蜡配方、方块物品、自身战利品表和
  铜标签。铜箱、灯笼、火把/墙上火把和魔像雕像由
  `ParityContent` 注册为通用一致性方块/物品，没有专门的铜魔像或箱子战利品
  行为。
- **工具和盔甲**：木、石、铁、铜、金、钻石和下界合金工具套件
  （镐、斧、锹、锄、剑），具有耐久度/挖掘设置；皮革、锁链、铁、
  铜、金、钻石和下界合金盔甲套件，具有槽位、点数、韧性和耐久度。
  实用物品 `shears`、`flint_and_steel`、`fishing_rod`、`bow`、`arrow` 和 `shield` 具有
  耐久设置和配方。`iron_nugget`、`leather`、`paper`、`book`、`feather`、`flint`、
  `gunpowder`、`bowl`、`prismarine_shard/crystals`、`amethyst_shard`、`popped_chorus_fruit`、
  `shulker_shell`、`honeycomb`、`copper_nugget` 和 `netherite_ingot` 是已注册材料。
- **作物、食物、植物和工作站**：小麦、胡萝卜、马铃薯、甜菜根、西瓜、南瓜、
  雕刻南瓜、甘蔗、仙人掌、甜浆果丛、矮草、蕨、高草、枯萎的灌木、
  16 种花、蘑菇、海草、海带、睡莲、藤蔓、苔藓块、杜鹃和盛开的杜鹃；
  食物包括面包、苹果、胡萝卜/马铃薯/烤马铃薯、甜菜根、西瓜片、南瓜派、
  曲奇、蛋糕、糖、鸡蛋、牛肉/猪排/鸡肉/鳕鱼及熟制变体、蘑菇煲和
  甜菜汤；工作站/实用方块包括工作台、书架、切石机、锻造台/
  制箭台/制图台、织布机、木桶、堆肥桶、铁砧变体、砂轮、高炉、
  烟熏炉、营火/灵魂营火、灯笼、梯子、铁栏杆、玻璃板、干草块、标靶、
  黏液块、蜂蜜块、海绵/湿海绵、海晶灯和遮光玻璃。这些家族都附带配方（合成、
  烹饪、切石）、战利品表和功能标签。
- **生物群系、世界生成和 Deep Freeze 内容**：所有已注册生物群系（所有官方路径加上
  `cold_peaks`）、第 10 节所述的 8 种矿石矿脉、洞穴、沙漠
  仙人掌和树木；Deep Freeze 方块家族、Frostbite/ice_ball/
  drift_cube/item 实体、Freezing 效果、唱片机播放列表、冷硫磺立方体原型和
  冰洞特征保持完整。
- **一致性家族与方块实体类型**：`ParityContent` 添加缺失的官方方块
  家族（硫磺/朱砂/石英/末地/下界/树脂、珊瑚、盆栽、蜡烛蛋糕、头颅、
  信标、工作站、技术性方块），使用独立设计的方块设置，并提供植物/台阶/
  楼梯/墙/栅栏/门/火把/蜡烛家族的形状提供器、自身战利品表和家族配方。所有
  官方方块实体路径均已注册；箱子/漏斗/发射器/投掷器风格类型使用
  箱子工厂，熔炉/烟熏炉/高炉类型使用熔炉工厂，告示牌/悬挂告示牌
  使用告示牌工厂，其它类型使用通用方块实体，并记录其 tick 行为/槽位数量。
- **一致性生物、生物群系、效果、附魔、菜单、粒子和声音**：官方实体
  类型注册时带有身体/战斗属性；敌对类型获得目标 + 近战目标
  （当 `rangedDamage > 0` 时额外获得远程箭矢目标），被动类型获得确定性的
  漫游目标。所有官方生物群系、效果、附魔、菜单、粒子和声音事件 id 均使用
  独立设计的设置注册；自定义 id（`drift_cube`、`steady_step`、
  `sure_grip`、`ember_mote`、`cache`、`disc_chest` 等）保持注册。音频播放仍
  委托给音频工作者的 `SoundRegistry`。当前计数见
  [`content-parity-26.4.1.md`](content-parity-26.4.1.md)。
- **测试**：`mods:base` 的集成 `testFixtures` 测试夹具（`BaseTestHarness`）按依赖顺序初始化全部
  22 个可加载内容包，并断言最终合并注册表总数与关键配方。行为测试按模块归属（全仓共 459 项）：
  `mods:base` 共 32 项，包含 `ParityContentTest`、`ExpandedContentTest`、`OverworldContentTest`、
  `BaseCollisionShapeTest`、`ResourceTableTest`、`FluidSystemTest`、`WaterFluidTest`（6 项）、
  `RedstoneSystemTest`（7 项）、`BaseMobSystemTest`（4 项）、`EnginePerformanceTest`、`ChunkGenerationPerformanceTest` 与 `RandomTickPerformanceTest`；
  `mods:deepfreeze` 共 9 项，包含 `DeepFreezeContentTest`、`DeepFreezeTablesTest`、
  `FrostbiteGameplayTest`、`FrozenFeaturesTest` 与 `JukeboxPlaylistTest`；`mods:biomes` 共 15 项
  （含 `WorldgenStructuresAndFeaturesTest` 4 项、`WorldgenDimensionPortalTest` 1 项、`NetherEndWorldgenTest` 6 项与 `NaturalVegetationPlacementTest` 1 项）；
  `mods:kit` 共 7 项（`BaseBlockShapeTest`、`ResourceTsvTest`、`ShapeTableTest`）；其余 19 个主题包
  各 1 项注册/归属测试。`app` 共 6 项（含 `ContentOwnershipTest` 运行期归属校验与 `GameRuntimeTest`
  的水扩散/下落、profile/注册表断言），`engine` 共 56 项（含 `ProgressionRuntimeTest` 4 项、
  `TradeAndRaidEngineTest` 3 项、`NaturalSpawnAndEntityDataTest` 4 项、`WorkstationMenuTest` 6 项、`FallDamageTest`、
  `LiquidPlacementTest` 2 项与红石/重生点/生存契约）；
  `api` 共 37 项（含 `DataComponentTest` 5 项），`client-core` 共 177 项（含 `WorkstationContainerUiTest` 2 项、
  `PlantBlockVisualTest` 2 项、`TradeUiTest` 2 项、`HudStateTest` 1 项、`PlayerBodyTest`、`PlayerBodySurvivalTest`、`RedstoneBlockVisualTest` 等），`network` 共 31 项
  （含 `ProgressionIntegrationTest` 3 项、`MerchantAndRaidIntegrationTest` 2 项、`WorkstationIntegrationTest`、`MobEntitySyncIntegrationTest`
  与 `PlayerDataCodecTest`）；
  `tools` 中的 `StartupPerformanceTest` 测量加载全部 22 个可加载模组
  jar 时的冷/热加载器启动。这些测试共同覆盖形状/标签/战利品一致性、资源表解析与失败诊断、
  存档往返、数据组件、生物群系选择、洞穴/峡谷/湖泊/河流/植被/冰刺、结构模板、维度传送门、
  自然生成、经验曲线/经验球/附魔台/酿造台、规则与 MVXW v4 持久化、库存菜单/工作站、行为钩子以及可复现的
  tick/实体/AI/碰撞/流体/配方/战利品/查询/区块基准；
  加载器测试还验证 `ModClassLoader` 共享 `dev.modvoxel.mods.kit.*`
  同时隔离模组类。完整测试矩阵见 [`testing.md`](testing.md)。

## 13. 碰撞形状、扫掠物理与目标选取

- **体素形状。** `dev.modvoxel.api.collision.VoxelShape` 是 `[0, 1]^3` 中
  方块局部包围盒的不可变并集，提供 `EMPTY`、`FULL_CUBE`、`of`/`box`/`pixels`、`builder().box(...)` 和
  `union(...)` 辅助方法。`BlockSettings.Builder` 接受常量形状或按状态的
  `BlockShapeProvider` 函数，分别用于碰撞和轮廓几何
  （`collisionShape(...)`、`outlineShape(...)`）。`BlockState` 惰性缓存 `collisionShape()` 和
  `outlineShape()`；自定义碰撞提供器优先，否则实心方块默认为
  完整立方体，非实心方块默认为空。未声明提供器时，轮廓会回退到碰撞形状。
- **基础内容形状。** `mods:kit` 的 `BaseBlockShapes` 提供属性驱动的形状，适用于
  台阶（bottom/top/double）、楼梯（facing、top/bottom、内角延伸）、墙、栅栏、
  栅栏门（打开的门无碰撞）、玻璃板、门（关闭/打开铰链面板）、活板门、
  压力板、按钮、梯子（空碰撞、细轮廓、可攀爬）、藤蔓/植物
  （空碰撞、植物轮廓）、告示牌/悬挂告示牌、旗帜、蜡烛、床（高度 9/16）、
  地毯（1/16）、耕地（15/16）、雪层、仙人掌（内缩 1/16）、竹子、锁链、避雷
  针、滴水石锥（依赖厚度）、灯笼、营火（7/16）、箱子（内缩 1/16、
  高度 14/16）、铁砧、蛋糕、堆肥桶、砂轮、火把、冰锥和冰晶。
  `Shapes` 按家族附加这些提供器。冰/蓝冰/霜冰声明滑度，
  黏液块声明弹性，蜂蜜声明黏性减速，梯子/藤蔓声明
  可攀爬。
- **扫掠 AABB 移动。** `EntityPhysics.move` / `moveWithCollision` 按 Y、X、Z 的顺序
  对每个相交方块形状的每个包围盒求解，使用精确最近命中裁剪、epsilon 接触
  处理和角落滑动。超过 8 个方块的移动会被拆分为有界子步，因此
  快速弹射物、物品和下落实体无法穿透薄形状。天花板/头部
  碰撞、部分形状支撑和方块命中报告都使用相同的裁剪结果。
  碰撞查询只读取已加载区块，绝不生成区块。线程局部的裁剪暂存状态会被
  复用，按状态的形状会被缓存。
- **玩法物理。** `EntityPhysics` 暴露 `groundSlipperiness`、`bounceBelow`、`speedFactor`、
  `isInClimbable`、`isInScaffolding`、`isInSinking`、`isInSticky`、感知形状的 `raycastBlocks`
  （碰撞或轮廓形状）以及水平 `pushApart`。共享的 `PlayerBody` 使用这些能力进行
  行走（`STEP_HEIGHT = 0.6`，因此台阶/楼梯可攀上，而完整方块需要跳跃）、
  感知形状的潜行边缘保护、冰面动量、黏液弹跳、蜂蜜减速、蜘蛛网/灵魂沙
  风格速度因子、细雪下沉、梯子/藤蔓攀爬、脚手架上升/下降以及
  实体互相推动。桌面端和 Android 均驱动 `PlayerBody`，因此两个客户端的移动与碰撞
  完全一致。物品实体和弹射物共享相同的扫掠形状碰撞。
- **目标选取。** `client-core` 的 `Targeting.raycast` 对每个状态的引擎轮廓形状使用 DDA 网格
  遍历，因此台阶、楼梯、植物和自定义模组形状会按其真实
  几何被选中，同时跳过空气、液体以及不可破坏且不可替换的方块。
- **测试。** 引擎 `VoxelCollisionTest` 覆盖形状模型、自定义/状态提供器、台阶、
  多包围盒形状、天花板、高速防穿透、角落滑动、射线检测碰撞/轮廓
  分离、物理属性查询、实体互相推动、确定性和仅查询已加载区块。
  `client-core` 的 `PlayerBodyCollisionTest` 覆盖台阶/完整方块步高、冰、
  梯子、黏液/蜂蜜、细雪、脚手架和实体互相推动。`mods:kit`
  的 `BaseBlockShapeTest` 覆盖每个形状家族，并校验所有生成状态的缓存
  形状。

## 14. 剩余缺口

- 船/箱子船、矿车（普通/箱子/漏斗/动力）与马/驴/骡/羊驼坐骑已具备实体运行时、座位、
  箱子库存持久化与网络交互；悬挂告示牌编辑 UI 以及门上半部分放置自动化仍未实现，门的两半/状态可通过状态 API 放置。
- 红石引擎已实现线路/元件自动化（见第 7 节“红石引擎与自动化”）；音符盒、活塞推动实体与
  `moving_piston` 动画仍属剩余边界；矿车提供实体与箱子/漏斗库存，但尚未接入完整铁轨物理。树叶腐烂未模拟。
- 作物生长是每个相关随机 tick 确定性推进一级年龄（没有光照/土壤/肥料
  变化）；树苗生长是一个紧凑的确定性树形。重力通过
  已调度 tick 移动方块状态，避免创建下落方块实体。
- 服务端权威工作站菜单覆盖工作台、熔炉族（按 `SMELTING`/`BLASTING`/`SMOKING` 配置）、切石、砂轮、
  铁砧、锻造、织布、制图、制箭、讲台、附魔台与 5 槽酿造台；附魔台候选/经验扣除与酿造台 400 tick 酿造已实现。
  铁砧/锻造/织布等使用确定性组件规则；炼药锅已支持水/熔岩/细雪/药水/染色/药箭与滴石补充，
  部分弓/三叉戟/重锤专属附魔行为、随机铁砧重铸与完整动画/历史记录仍属剩余边界。
- 自然生成与生物运行时覆盖 `mods:base` 的 15 个基础物种及其繁殖/幼体、敌对/被动/水生/飞行 AI、掉落、
  刷怪蛋与持久化；狼/猫/鹦鹉/豹猫可驯服、坐下、染色与繁殖，马/驴/骡/羊驼可驯服、装鞍/箱子/马铠并骑乘，
  船/箱子船与矿车支持座位、控制与库存持久化；拴绳与完整鱼群/水生行为待补齐。
  下界与末地分别使用 `NetherTerrainGenerator`/`EndTerrainGenerator` 与专用群系源，已覆盖熔岩海、顶棚、
  黑曜石柱/返回传送门/紫颂植物、下界要塞、堡垒残骸、末地城/末地船、海底神殿、沙漠/丛林神庙与废弃传送门；
  传送门与跨维度迁移在本地世界组可用，网络协议仍按单一维度会话运行。
- 13 个原创结构模板、15 个结构宝箱战利品表、自然特征与 3 个专用维度已实现；官方 26.4.1 的结构类型、
  结构集、1511 个结构模板数据、试炼密室/远古城市等其余专用内容仍待补齐（末地城/末地船、下界要塞、
  堡垒残骸、海底神殿、沙漠/丛林神庙与废弃传送门已具备原创模板和战利品/实体）。`ice_caves` 仍注册为数据，
  当前由 2D 地表气候源选择的范围不包含它；冰锥基于光照的融化/坠落命中伤害仍待补齐。
- 生物群系选择是按列的 2D 选择，区块列不存储按单元格区分的生物群系数组；
  `biomeAt` 会确定性地重新计算。深板岩生成是覆盖在石头上的矿石矿脉，未形成
  全局深板岩层。
- 官方路径覆盖包含补齐的方块/物品家族、生物群系、实体类型、
  效果、附魔、菜单、粒子和声音事件；大多数一致性方块/生物的行为有意保持通用
  （没有单独的方块实体处理、珊瑚生长或试炼密室专用生成）。药水、经验、附魔、酿造、游戏规则与进度已有
  共享运行时，官方 26.4.1 数据/触发钩子与剩余专属行为仍待补齐；伤害类型、官方结构类型与完整标签覆盖仍待补齐。
  当前标签/覆盖率计数见 [`content-parity-26.4.1.md`](content-parity-26.4.1.md)。所有定义和资源均为原创内容。
- 对于随附内容模组未注册的方块（例如脚手架、细雪、蜘蛛网、
  灵魂沙或基础家族之外的锁链），其碰撞形状通过
  `BlockSettings` 形状/物理提供器支持（一致性注册的技术/铜变体使用通用默认值）。实体对
  实体的推动由 `PlayerBody` 应用，并可通过 `EntityPhysics.pushApart` 供模组使用；
  通用生物 AI 尚未解析实体重叠。流体推动
  （`pushesEntities`）和气泡柱仍仅作为数据存在。

## 15. 音频事件触发

引擎和 API 保持音频输出无关：`dev.modvoxel.api.sound` 定义面向模组的
声音契约，`ModContext.sounds()` 与 `GameRuntime.sounds()` 共享一个 `SoundRegistry`。
客户端消费确定性的引擎事件来播放声音，无需修改引擎：

- `BlockBreakEvent` → 方块材质 `break` 提示音，位于方块中心（在移除前触发）。
- `BlockPlaceEvent` → 材质 `place` 提示音，位于放置方块的中心。
- `BlockUseEvent` → 材质 `use` 提示音，位于交互方块处。
- 本地玩家脚步 → 客户端每帧调用共享 `GameplaySoundSink.updatePlayerFootsteps`，按步行/疾跑/潜行步幅累计水平距离并触发材质 `step` 提示音；静止、腾空、飞行和液体环境抑制声音。引擎 `EntityStepEvent` 保留给方块行为（例如脆冰开裂）使用。
- `ItemPickupEvent` → 当拾取者是本地玩家时播放 `player/pickup`。
- `FluidEnterEvent` → 水类流体播放 `player/splash`，或播放低沉音高的岩浆提示音。
- 玩家生命值下降/重生 → `player/hurt`/`player/death` 提示音。
- `UiHost.setSoundSink` → UI 悬停/点击/导航/打开/关闭/错误提示音。
- 环境/天气/音乐循环通过 `AmbientController` 跟随实时环境。

方块材质按方块 id 关键词和液体标志分类（`stone`、`wood`、草方块、
`sand`、`glass`、`metal`、`wool`、`water`、`lava`、`snow`），因此模组方块无需硬编码 id
也能获得合适的提示音。`GameplaySoundSink` 还暴露 `blockHit`、`eat`、`drink` 和 `explosion`
钩子，用于基础客户端中目前尚未存在的玩法流程。参见 [`docs/audio.md`](audio.md)。


## 16. 游戏规则、进度与命令

- **游戏规则**：`dev.modvoxel.engine.world.GameRules` 与 `World.gameRules()` 提供 16 条类型化规则（布尔/整数，严格范围与大小写不敏感名称查询），完整集合为 `doDaylightCycle`、`doWeatherCycle`、`doMobSpawning`、`keepInventory`、`doFireTick`、`randomTickSpeed`、`naturalRegeneration`、`doEntityDrops`、`doTileDrops`、`mobGriefing`、`fallDamage`、`drowningDamage`、`freezeDamage`、`doImmediateRespawn`、`spawnRadius` 与 `maxEntityCramming`；默认值分别为 13 个布尔规则与 `randomTickSpeed=3`、`spawnRadius=10`、`maxEntityCramming=24`。修改会发布不可取消的 `GameRuleChangedEvent`，规则随 MVXW v4 世界存档严格往返；已接入随机刻、自然生成、伤害/保留、掉落、实体挤压和昼夜/天气推进。
- **世界时间与天气**：`World.timeOfDay()` 归一化到 `[0, 24000)`，`setTimeOfDay` 在 `doDaylightCycle` 开启时随世界 tick 推进；`WeatherState` 为 `CLEAR`/`RAIN`/`THUNDER`，`weatherTicksRemaining()` 与 `setWeather(state, ticks)` 管理天气（非清晰天气要求 1..1,000,000 tick，`doWeatherCycle` 递减并在归零时转晴）。服务端登录与命令修改时同步，游玩中每 20 tick 广播 `WorldTimeUpdate`。
- **进度**：`dev.modvoxel.api.gameplay.Advancement` 定义父进度、条件（`INVENTORY_CHANGED`、`CRAFTED`、`KILLED_ENTITY`、`CONSUMED_ITEM`、`VISITED_BIOME`、`ENTERED_DIMENSION`、`TRADED`、`IMPOSSIBLE`，可选目标与所需次数）、展示信息（标题、描述、图标、框架、隐藏）、物品与经验奖励；`AdvancementManager` 严格校验 id/父环/目标/奖励/图标，累计条件并在父进度完成后级联解锁，支持 `grant`/`revoke`/奖励堆栈/恢复校验，`PlayerProgress` 保存条件计数与完成集合。`modvoxel.base:data/advancements.tsv` 提供 7 个基础进度（根/石龄/工作台/怪物猎人/面包/探索者/深度冻结），运行时省略引用缺失可选内容的条目；网络服务端已接入物品栏变化、消耗品、维度和群系触发，本地运行时已接入物品栏变化与击杀触发，`CRAFTED`/`TRADED` 等剩余钩子待补齐。进度通过 `MVPL` v6 持久化并由 `AdvancementSnapshot`/`AdvancementUpdate` 同步。
- **命令**：`dev.modvoxel.engine.command.CommandDispatcher` 提供可注册命令表、别名、权限等级 0–4、引号/反斜杠转义分词、统一错误反馈和上下文补全。服务端 `CommandService` 提供 28 条命令：`/help`、`/list`、`/seed`、`/time`、`/weather`、`/gamerule`、`/setblock`、`/fill`、`/clone`、`/tp`、`/give`、`/clear`、`/summon`、`/effect`、`/kill`、`/experience`（别名 `/xp`）、`/advancement`、`/save`、`/stop`、`/kick`、`/ban`、`/pardon`、`/banlist`、`/op`、`/deop`、`/oplist`、`/whitelist`、`/reload`；网络客户端 `NetworkClient.sendCommand`/`suggestCommand` 与 `CommandCatalog`/`CommandFeedback`/`CommandSuggestRequest`/`CommandSuggestResponse` 同步目录、反馈和补全，`ChatSend` 以 `/` 开头时进入服务端命令执行器。普通网络玩家默认权限 2，操作员（`ops.txt`）为 4；封禁列表、白名单、白名单开关与操作员列表分别持久化于 `banned-players.txt`、`whitelist.txt`、`whitelist-enabled.txt` 与 `ops.txt` 并在登录时强制执行。桌面/Android 本地会话共用 `LocalCommandService`（18 条世界/玩家/进度/保存命令，接入 `ChatModel` 命令桥、建议、历史与错误提示），服务端专属的 `/experience` 与访问控制命令不在本地集合中。


## 17. 载具、驯服、繁殖与炼药锅

- **座位与骑乘 API。** `Entity.startRiding`/`stopRiding`、`addPassenger`/`removePassenger`、
  `passengers()`、`vehicle()`、`maxPassengers()`、`seatPosition()` 与 `control()` 提供确定性座位关系；
  乘客实体每刻对齐座位并随载具移动，关系通过 `vehicle_id` 数据键与 MVXW v4 实体库存记录持久化。
- **船与矿车。** `BoatEntity` 支持普通/箱子船（2 座位、水面浮力、箱子 27 槽），`MinecartEntity`
  支持普通/箱子/漏斗/动力矿车（漏斗矿车定时从上方容器收集）；移除时掉落库存。
- **驯服与坐骑。** `TameableEntity` 保存主人、坐下、项圈颜色与变体；`MountEntity` 额外提供鞍、
  箱子（驴/骡/羊驼 15 槽）与马铠槽位、控制移动/跳跃。`BaseTameableRuntime` 为宠物与坐骑配置目标与掉落；
  `AnimalBreeding.markInLove`/`breedInLove` 实现求偶、繁殖冷却、幼体生长与成年转换。
- **网络交互。** 协议新增 `EntityInteractRequest/Result`、`VehicleControl` 与 `PlayerMountUpdate`；
  服务端 `EntityInteractionService` 校验距离、驯服/装鞍/箱子/马铠、喂食繁殖与打开实体库存，
  骑乘时忽略客户端位置并同步座位。实体同步标志扩展为驯服/坐下/鞍/箱子/幼体位。
- **炼药锅。** `CauldronBlockEntity` 保存空/水/熔岩/细雪/药水内容、液位、药水 id 与 RGB 颜色；
  `StationInteractions` 支持桶装倒空、瓶装/倒回药水、药箭、染料混色、洗去皮革染色与熔岩灼伤；
  滴水石会缓慢补充水/熔岩，工作站的四种炼药锅方块共享该工厂并初始化对应内容。

## 18. 村民、交易与袭击

- **村民与流浪商人。** 13 种职业（盔甲匠、屠夫、制图师、牧师、农民、渔夫、制箭师、皮匠、图书管理员、石匠、牧羊人、工具匠、武器匠）通过工作站方块认领（`MerchantData.workstation()`），支持休息/恐慌/睡眠/危险反应、幼体成长与繁殖；流浪商人周期性出现在已加载区域并提供随机的交易列表。相关实体与刷怪蛋由 `mods:base` 注册，生物数据、工作站、报价、经验/等级、声望与疲劳均通过 `Entity` 类型化数据随 MVXW v4 持久化。
- **交易运行时。** `MerchantData` 管理市民职业、等级（经验阈值 0/10/70/150/250）、经验、声望、疲劳、工作站与报价列表；`TradeOffer` 为不可变记录，包含双输入、输出、最大/已用次数、需求与经验奖励，声望会降低非零输入数量并受限于至少 1；`MerchantOfferCodec` 对报价进行规范化编码。`TradeExecutor.trade(world, merchant, inventory, offerIndex, reputationBonus, shift)` 原子校验距离/库存/次数/声誉，扣除输入、发放输出（溢出返还为掉落物），更新使用次数/需求/经验/疲劳，并支持 Shift 批量交易；`Result` 报告成功、拒绝原因、消耗的经验/声望与溢出掉落。
- **服务端权威交易。** `MerchantService` 处理 `MerchantOpenRequest`、`MerchantSelect`、`MerchantTrade`、`MerchantUpdate`、`MerchantClose`、`MerchantReject`、`MerchantOpenRejected`（协议 id `0x3F..0x47`），校验登录/存活/距离/职业/revision，关闭冲突的容器会话，同步报价与玩家库存/经验/进度，处理英雄效果声望加成、输出溢出掉落、死亡/断线/超距自动关闭；客户端 `ClientState`/`NetworkClient` 与 `client-core` 的 `TradeModel`/`TradeScreen` 提供报价列表、可负担/库存状态、分页、确认与批量交易；桌面控制器和 Android 玩家支持实体目标射线选取并打开交易界面。
- **袭击。** 引擎 `RaidManager`/`RaidBuilder`/`Raid` 提供通用波次袭击：`startRaid(center, badOmenLevel)` 发布可取消的 `RaidCreateEvent`（模组通过 `RaidBuilder.addWave`/`addDefenderType`/`radius` 配置波次与防守者），`tick()` 在位置周围生成掠夺者、处理存活/波次推进/胜利或失败，`drainOutcomes()` 与 `RaidEndedEvent` 报告结果；进行中的袭击状态存入世界持久化数据。`mods:base` 的 `VillagerRuntime` 为不祥之兆等级配置 4–7 波袭击，包含掠夺者、卫道士、唤魔者、女巫与劫掠兽，并在胜利后向防守玩家授予英雄效果与袭击计数；`RaidService` 将活动袭击同步给客户端（`RaidUpdate`，节流为变更时广播），网络持久化在 `MVPL` v6 中保存玩家 `raidsWon`。
- **验证。** `mods:base` 的 `BaseMobSystemTest` 通过 `VillagerRaidScenarios` 覆盖 13 职业工作站映射与确定性报价、交易/补货/疲劳/恐慌/睡眠/流浪商人、繁殖与幼体成长、袭击波次/胜负与唤魔者尖牙；`engine` 的 `TradeAndRaidEngineTest` 覆盖交易原子性、报价编解码与袭击构建/生命周期；`network` 的 `MerchantAndRaidIntegrationTest` 覆盖权威交易会话与袭击同步；`client-core` 的 `TradeUiTest` 覆盖交易界面，`android` 的 `AndroidPlayerTest` 覆盖实体目标交互。
