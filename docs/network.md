# ModVoxel 网络（`network` 模块）

`network` 为 ModVoxel 实现独立开发的 TCP 专用服务器与客户端。线路协议为
**`modvoxel:main`**，当前协议版本为 **1**；服务器对外声明的版本字符串为 **`0.1.0`**。
该协议与 Mojang/Minecraft 协议互不兼容，不提供加密或账户身份验证。

当前协议版本 1 提供内容指纹登录、权威玩家物品栏与方块编辑、服务器权威的玩家生存与装备、
权威容器交互、实体同步以及按玩家划分的 sidecar 持久化。

## 1. 架构

| 组件 | 包 | 职责 |
| --- | --- | --- |
| 协议编解码 | `dev.modvoxel.network.protocol` | `PacketCodec` 负责帧处理与分发；`Packet` 保存不可变的数据包目录；负载编解码器按类别拆分（`SessionPayloadCodec`、`WorldPayloadCodec`、`PlayerPayloadCodec`、`ContainerPayloadCodec`、`EntityPayloadCodec`），共享 `PayloadValidation` 与 `ChunkWireCodec`；原始类型 `PacketReader`/`PacketWriter`、边界检查、有界 zlib、`ContentFingerprint`、`InventoryCodec`、`ContainerClickMode`。 |
| 传输 | `dev.modvoxel.network.transport` | `PacketTransport`：带串行化写入的帧式套接字 I/O，由服务器会话与客户端共用。 |
| 专用服务器 | `dev.modvoxel.network.server` | `DedicatedServer` 门面与共享状态；`ServerLifecycle`（启动/接受连接/关闭）、`ServerLoop`（有界命令队列与 20 TPS tick 循环）、每连接 `ClientSession`，以及 tick 线程服务 `PlayerService`、`SurvivalService`、`ContainerService`、`BlockEditService`、`ChunkStreamService`、`EntitySyncService`；`PlayerPersistence` 与 `PlayerDataCodec`/`PlayerDataStore`；`ServerConfig`、`PlayerSurvival`、`PlayerSnapshot`，命令行入口 `DedicatedServerMain`。 |
| 客户端 | `dev.modvoxel.network.client` | `NetworkClient` 门面、`ClientTransport`、`ClientStateStore`、`ClientPacketHandler`、不可变 `ClientState` 与状态记录（`BlockEditOutcome`、`SurvivalState`、`OpenContainer`、`RemoteEntity`、`RemotePlayer`）、`ClientListener`、`ServerStatus`、`LoginRejectedException`，命令行入口 `NetworkClientMain`。 |

`Packet` 仍是一个单独的文件，包含所有嵌套数据包记录的密封接口。Java 记录是 final 的，其
二进制名称绑定到外层类型（`Packet$Hello` 等），因此将它们移入持有者接口或单独文件会破坏
公共 `Packet.X` API。编码与解码已按数据包类别拆分到 `*PayloadCodec` 类中，并由
`PacketCodec` 分发。

服务器持有一个通过 `RuntimeOptions.of(modsDirectory, seed)` 打开的 `GameRuntime`（当配置的
存档文件已存在时，通过 `GameRuntime.load` 恢复），并且只使用公共引擎/API 契约（`World`、
`Inventory`、`BlockActions`、`BlockEntity`、`FurnaceBlockEntity`、`Equipment`、`Entity`、
`ItemEntity`、`Aabb`、`Direction`、注册表、事件）。

### 线程模型

- **服务器 tick 线程**（`modvoxel-server-tick`，平台线程，守护线程）：唯一访问 `World`、
  `GameRuntime`、每玩家 `Inventory`、生存字段、装备、容器状态、编辑序列跟踪、实体可见性状态、
  区块生成以及 `GameRuntime.tick()` 的线程。运行固定的 20 TPS 循环（周期 50 ms），带有有界
  追赶（每次迭代最多 5 个 tick；超出的 tick 会被丢弃），每次迭代最多取出 512 条排队命令。
- **接受线程**（`modvoxel-server-accept`，虚拟线程）：在连接数上限
  （`max(maxPlayers + 16, maxPlayers * 2)`）下接受 TCP 连接。
- **每连接读取虚拟线程**：读取帧，严格解码数据包，处理状态与 keepalive 回复，将所有游戏命令
  提交到有界命令队列，并在遇到格式错误/超大/带尾随字节的帧时以协议错误 `Disconnect`
  关闭连接。
- **每连接写入虚拟线程**：排空有界出站队列（`1024` 帧 / `32 MiB`）；超过任一预算的慢客户端
  会被关闭，tick 线程保持继续运行。
- **服务器命令队列**：有界 `LinkedBlockingQueue`（容量 `8192`）；每个会话最多可有 `256` 条
  待处理命令。单个异常客户端的异常会被捕获、记录，并且只移除该客户端。
- **客户端读取虚拟线程**（`modvoxel-client-reader-*`）：解码帧，在私有锁下更新状态，在锁外
  按数据包顺序调用 `ClientListener` 回调，响应 keepalive 请求，关联编辑结果并记录断开原因。
  客户端写入由写锁串行化，可从任意线程发起。

世界/玩家变更始终发生在服务器 tick 线程上。`ServerLifecycle` 以 `EventPriority.LOWEST` 订阅
`BlockStateChangedEvent`，把所有方块状态变化（包括放置/破坏、流体级别/下落变化以及岩浆/水反应）
统一广播到客户端；`DedicatedServer.setBlock` 同样通过 `World.setBlockState` 触发该状态事件广播。
在经校验的服务器方块编辑期间，tick 线程的抑制标志会防止重复广播（见 §7）。停止时会等待 tick 线程结束，分离已打开的容器（光标物品
返回物品栏），对在线玩家数据做快照，断开客户端，在配置了存档时通过
`GameRuntime.save(saveFile)` 保存世界，写入 `<save>.players` sidecar，并关闭运行时。
`stop`/`close` 是幂等的。

## 2. 内容兼容性协商

`ContentFingerprint.compute(RegistryAccess)` 要求注册表集合已冻结，并对以下规范化 UTF-8
文本（LF 换行）返回小写 64 字符 SHA-256 十六进制摘要：

```
modvoxel-content-v1
registry <namespace>:<path> <count>
id <namespace>:<path>
... one "id" line per entry, sorted ...
```

- 13 个规范 `Registries` 类型（`BIOME`、`BLOCK`、`BLOCK_ENTITY_TYPE`、`DIMENSION`、
  `ENCHANTMENT`、`ENTITY_TYPE`、`ITEM`、`LOOT_TABLE`、`MENU`、`MOB_EFFECT`、`PARTICLE`、
  `RECIPE`、`SOUND_EVENT`）按注册表 id 文本排序并始终包含（空注册表计为 0）。
- 条目按 `ResourceLocation.compareTo` 排序；只有 id/计数参与，因此注册顺序和对象标识不影响
  摘要。
- `Hello` 携带 64 字符指纹。不匹配时以 `LoginRejected` 拒绝，说明 `Content mismatch`，
  仅包含服务器指纹的 12 字符前缀、方块/物品计数和规范注册表计数。`NetworkClient.connect`
  根据其注册表计算指纹。格式错误的指纹属于线路错误（`ProtocolException`）。

## 3. 线路帧格式

每条消息为一帧：

```
u32 big-endian  bodyLength        (1 .. 2 MiB = 2,097,152 bytes)
u8[bodyLength]  body               (varint packetId + packet payload, consumed exactly)
```

原始类型使用大端序。`varint` 是有符号 32 位 LEB128（最多 5 字节；第 5 字节 `<= 0x0F`）；
`varlong` 是有符号 64 位 LEB128（最多 10 字节；第 10 字节 `<= 0x01`）。溢出/越界的
varint、截断的负载、未知数据包 id、尾随字节、无效 UTF-8 和超大帧会快速失败并抛出
`ProtocolException`，同时关闭连接。

| 原始类型 | 编码 | 限制 / 校验 |
| --- | --- | --- |
| `boolean` | `u8` 0/1 | 其他值属于协议错误 |
| `byte`、`int`、`long` | 1 / 4 / 8 字节大端序 | 已做边界检查 |
| `float`、`double` | 4 / 8 字节 IEEE-754 原始位 | 有限值变体会拒绝 NaN/Infinity |
| `string` | `varint byteLen` + UTF-8 | 字符数限制；`byteLen <= 3 * limit`；严格 UTF-8；解码长度 `<= limit` |
| `UUID` | 16 字节 | |
| `ResourceLocation` | `string` | 最多 257 字符，使用 `ResourceLocation.parse` 解析 |
| `BlockPos` | 3 个 zigzag varint | 有符号 32 位范围 |
| `WireBlockState` | `ResourceLocation block` + `varint variant` | variant `>= 0` |
| `WireSlot` | `boolean present`；若非空，`ResourceLocation item` + `varint count` + `varint damage` | 空槽 count/damage 为 0；非空 count `>= 1`、damage `>= 0`；解码时校验物品、最大堆叠数与最大耐久 |
| 物品栏 revision | 8 字节 `long` | 非负 |
| 容器 id | 8 字节 `long` | 正数（`> 0`）；`ContainerReject`/`ContainerClose` 允许 `0` |
| 手持槽 / 装备槽 | varint / byte | held `0..8`；装备槽序号 `0..5`（`EquipmentSlot` 顺序） |
| 实体 id / flags / 物品数量 | varint / byte / varint | id `>= 0`；flags `0..7`；物品数量 `0..1024` |

### 握手与生命周期

1. 登录前的第一个数据包必须是 `StatusRequest` 或 `Hello`（magic `0x4D564E50` `MVNP`，协议
   版本 `3`，用户名，内容指纹）。
2. 服务器在 tick 线程上校验协议版本、用户名、内容指纹、重复用户名和容量，然后发送
   `LoginAccepted`，随后发送 `InventorySnapshot`、`EquipmentUpdate`（自身快照）、
   `PlayerSurvivalUpdate`（自身快照），以及已有玩家的 `PlayerJoin` + 生存快照；新玩家的
   加入/生存/装备信息会广播给其他人。已保存的 sidecar 状态会在登录快照之前应用；新用户名
   获得全新默认值。
3. 区块以半径上限 8 流式发送；初始可见实体快照在第一批区块之后发送。
   `PlayerJoin`/`PlayerLeave`/`PlayerMove` 广播给所有已登录客户端。
4. 每 `keepaliveIntervalMillis`（默认 5 秒）发送 keepalive；客户端回显匹配的 token。空闲
   时间超过 `keepaliveTimeoutMillis`（默认 30 秒）的客户端（以及未认证连接）会收到
   `Disconnect(reason)` 并被断开。错误的 token 属于协议错误。
5. 断开连接会关闭套接字；服务器移除玩家，关闭其容器并将光标物品返回物品栏，写入该玩家的
   玩家数据记录（配置了持久化时），广播 `PlayerLeave`，并在停止时回复
   `Disconnect("Server shutting down")`。

## 4. 数据包表（协议 1）

`id` 在线路上是 varint；字段按负载顺序排列。

| Id | 名称 | 方向 | 负载 | 备注 / 限制 |
| --- | --- | --- | --- | --- |
| `0x00` | `StatusRequest` | C→S | 无 | 登录前后均允许。 |
| `0x01` | `StatusResponse` | S→C | `varint protocolVersion`（`1`）、`string serverVersion`（`0.1.0`，≤64）、`string motd`（≤256）、`varint players`、`varint maxPlayers` | 计数非负。 |
| `0x02` | `Hello` | C→S | `int magic`、`varint protocolVersion`、`string username`（线路 ≤64）、`string contentFingerprint`（64 个小写十六进制字符） | 语义用户名 1..16 个单元，不允许空白/控制字符。 |
| `0x03` | `LoginAccepted` | S→C | `long playerId`、`long seed`、`ResourceLocation dimensionId`、`double spawnX/spawnY/spawnZ` | 出生点（世界出生点）。 |
| `0x04` | `LoginRejected` | S→C | `string reason`（≤256） | 随后关闭连接。 |
| `0x05` | `KeepaliveRequest` | S→C | `long token` | |
| `0x06` | `KeepaliveResponse` | C→S | `long token` | 必须匹配待处理的 token。 |
| `0x07` | `Disconnect` | 双向 | `string reason`（≤256） | 关闭连接。 |
| `0x08` | `ChunkRequest` | C→S | `int chunkX`、`int chunkZ` | 与玩家所在区块的切比雪夫距离 ≤16。 |
| `0x09` | `ChunkData` | S→C | `int chunkX`、`int chunkZ`、`int minY`、`u8 compression=1`、`varint uncompressedLength`、`varint compressedLength`、`u8[compressedLength]` | Zlib 区段调色板负载（§6）；未压缩最大 4 MiB，帧最大 2 MiB。 |
| `0x0A` | `BlockChange` | S→C | `BlockPos`、`WireBlockState` | 每次权威变更广播一次。 |
| `0x0B` | `PlayerJoin` | S→C | `long playerId`、`string username`（≤64）、`double x,y,z`、`float yaw,pitch` | 有限值。 |
| `0x0C` | `PlayerLeave` | S→C | `long playerId` | |
| `0x0D` | `PlayerMove` | S→C | `long playerId`、`double x,y,z`、`float yaw,pitch` | 广播给除发送者外的所有人（也用于重生重置）。 |
| `0x0E` | `ClientMove` | C→S | `double x,y,z`、`float yaw,pitch` | 有限值；`\|x\|,\|z\| <= 30,000,000`；`minY <= y < maxYExclusive`；pitch `[-90, 90]`；否则断开连接。 |
| `0x0F` | `ChatMessage` | S→C | `string sender`（≤64）、`string message`（≤256） | |
| `0x10` | `ChatSend` | C→S | `string message`（≤256） | 非空白。 |
| `0x11` | `InventorySnapshot` | S→C | `long revision`、`varint heldSlot`（0..8）、`varint slotCount`（1..128）、`WireSlot[slotCount]` | 登录/编辑时 36 个槽位；包含当前手持选择。 |
| `0x12` | `HeldSlot` | C→S | `varint index`（0..8） | 有效选择会递增 revision 并广播 `HeldSlotUpdate`。 |
| `0x13` | `HeldSlotUpdate` | S→C | `long playerId`、`long revision`、`varint heldSlot` | 广播给所有已登录客户端。 |
| `0x14` | `BlockEditRequest` | C→S | `long sequenceId`、`u8 action`（0 BREAK，1 PLACE）、`BlockPos target`、`varint face`（0..5）、`varint hotbarSlot`（0..8）、`boolean hasExpected`、可选 `WireBlockState expectedState` | 仅在 tick 线程处理（§7）。 |
| `0x15` | `BlockEditResult` | S→C | `long sequenceId`、`boolean accepted`、`string reason`（≤256，接受时为空）、`boolean hasCorrected`、可选 `WireBlockState correctedState` | 每个已处理请求都会发送。 |
| `0x16` | `InventoryUpdate` | S→C | `long revision`、`varint slotIndex`（0..127）、`WireSlot slot` | 单槽增量更新（`setPlayerSlot`）。 |
| `0x17` | `PlayerSurvivalUpdate` | S→C | `long playerId`、`long revision`、`double health`（0..20）、`int food`（0..20）、`float saturation`（0..20）、`float exhaustion`（>=0）、`int airSupply`（0..300）、`boolean dead` | health 为 0 时即死亡；自身/已有玩家登录时发送快照，之后仅变更时广播。 |
| `0x18` | `RespawnRequest` | C→S | 无 | 死亡时：在出生点重生并恢复满生存值；物品栏/装备保留。 |
| `0x19` | `EquipRequest` | C→S | `u8 equipmentSlot`（0..5）、`varint inventorySlot`（0..35） | 原子移动/交换/卸下（§8）。 |
| `0x1A` | `EquipmentUpdate` | S→C | `long playerId`、`long revision`、`WireSlot[6]`（无 count；按 `EquipmentSlot` 顺序） | 登录时发送自身快照；变更时广播；无效请求时重新同步。 |
| `0x1B` | `ContainerOpenRequest` | C→S | `BlockPos position` | 触及距离 ≤6，存活，且方块实体带有物品栏。 |
| `0x1C` | `ContainerOpen` | S→C | `long containerId`（>0）、`ResourceLocation blockEntityType`、`BlockPos position`、`varint slotCount`（1..128）、`long revision`、`WireSlot[slotCount]`、`WireSlot cursor` | 权威打开快照与过期点击重同步。 |
| `0x1D` | `ContainerOpenRejected` | S→C | `BlockPos position`、`string reason`（≤256） | 打开失败；之前打开的容器保持打开。 |
| `0x1E` | `ContainerSlotUpdate` | S→C | `long containerId`、`varint slotIndex`（0..127）、`WireSlot slot`、`long revision` | 广播给共享容器的所有查看者。 |
| `0x1F` | `ContainerCursorUpdate` | S→C | `long containerId`、`WireSlot cursor` | 光标堆叠变化时发送给操作玩家。 |
| `0x20` | `ContainerClick` | C→S | `long containerId`、`long revision`、`varint slotIndex`（0..4095 线路值）、`u8 button`（0/1）、`u8 mode`（0 CLICK，1 RIGHT_CLICK，2 SHIFT_CLICK） | 按钮必须符合模式要求：CLICK 为 0，RIGHT_CLICK 为 1，SHIFT_CLICK 为 0。 |
| `0x21` | `ContainerReject` | S→C | `long containerId`（>=0）、`long revision`、`varint slotIndex`、`string reason`（≤256） | 拒绝且不修改；过期 revision 还会触发 `ContainerOpen` 重同步。 |
| `0x22` | `ContainerClose` | 双向 | `long containerId`（>=0）、`string reason`（≤256） | 客户端关闭请求或服务器关闭通知（死亡、超出触及距离、容器被移除、停止、打开了另一个容器）。 |
| `0x23` | `EntitySpawn` | S→C | `varint entityId`、`ResourceLocation entityType`、`double x,y,z`、`float yaw,pitch`、`double vx,vy,vz`、`double health`、`double maxHealth`、`u8 flags`、`WireSlot itemStack` | flags 位：1 onGround，2 dead，4 item entity；非物品实体的 item stack 为空。 |
| `0x24` | `EntityUpdate` | S→C | `varint entityId`、`double x,y,z`、`float yaw,pitch`、`double vx,vy,vz`、`double health`、`u8 flags`、`varint itemCount`（0..1024） | 对可见实体，在变化超过阈值时发送。 |
| `0x25` | `EntityRemove` | S→C | `varint entityId`、`string reason`（≤64） | 原因 `removed`（离开世界）或 `out_of_range`。 |

方向/状态不符合假设的数据包以及未知 id 均属于协议错误。

### 区块流式传输与编码

区块流式传输规则：登录和区块变化会按最近优先排队，切比雪夫半径最多 8，每个玩家
每 tick 最多 16 个区块，订阅上限 1024，超出半径 + 4 的订阅会被裁剪。`ChunkData` 在 zlib
之后的未压缩负载为：

```
varint sectionCount (1..64)
repeat:
  varint paletteSize (1..4096)
  palette: ResourceLocation blockId + varint variantIndex
  u8 bitsPerEntry (1..12)
  varint wordCount (must equal ceil(4096 / (64 / bitsPerEntry)))
  long[wordCount] packedWords (big-endian)
```

打包布局与 `ChunkSection` 一致（没有索引跨越 long；单元 `(y<<8)|(z<<4)|x`）。解码会校验
method 字节、声明的未压缩大小 `0..4 MiB`、压缩长度 `<= 2 MiB`、带一字节越界探测的有界
inflate、最终大小精确匹配、无尾随压缩字节、调色板/位限制、word 数量、索引和已注册方块。

## 5. 生存、装备与伤害

tick 线程上的每玩家字段：`health`（double，半颗心点数 `0..20`）、`food`（int `0..20`）、
`saturation`（float `0..20`）、`exhaustion`（有限 float `>= 0`，上限 `1000`）、
`airSupply`（int `0..300`）、`dead`（health 为 0 时为 `true`）、手持槽和 36 槽物品栏。
新登录时的默认值：health 20、food 20、saturation 5、exhaustion 0、air 300、存活。

### 确定性的每 tick 生存规则

在每个服务器 tick 上（在 `GameRuntime.tick()` 运行世界实体/方块实体之后）：

1. **移动疲劳**在 `ClientMove` 时累积：与上一位置的水平距离 `d`；当玩家存活、`d` 有限且
   `0 < d <= 8.0` 时，`exhaustion = min(1000, exhaustion + d * 0.1)`。类传送移动
   （`d > 8`）不增加疲劳（边界校验仍然适用）。
2. **疲劳消耗**：当 `exhaustion >= 4` 时，减去 4；如果 `saturation > 0`，减去 1 点
   saturation（下限 0），否则如果 `food > 0`，减去 1 点 food。
3. **再生 / 饥饿**在逻辑世界 tick 能被 80 整除时：如果 `food >= 18` 且 `health < 20`，
   则 `health = min(20, health + 1)` 且 `exhaustion = min(1000, exhaustion + 1)`；
   否则如果 `food == 0`，施加 1.0 点无视护甲的伤害（原因 `starvation`）。
4. **空气 / 溺水**：头部单元为 `floor(x)`、`floor(y + 1.8 * 0.85)`、`floor(z)`。如果已加载
   的单元持有带 `liquid` 设置的方块：空气为正时每次减 1；当空气为 0 且在能被 20 整除的 tick
   上，施加 2.0 点无视护甲的伤害（原因 `drowning`）。否则每 tick 恢复 5 点空气，最多 300。
   越界/未加载的头部单元视为未浸没。
5. 当 health 达到 0 时，将 health 设为 0、`dead=true`，标记玩家死亡并关闭任何已打开的容器。
   死亡玩家跳过生存规则；死亡期间会拒绝方块编辑、装备变更以及容器打开/点击操作。死亡玩家的
   `RespawnRequest` 会将位置重置到世界出生点（`8.5`、spawn Y、`8.5`），yaw/pitch 为 0，
   health/food 为 20，saturation 为 5，exhaustion 为 0，air 为 300，`dead=false`，关闭任何
   容器，保留物品栏/装备，更新玩家的区块订阅，广播生存更新并重置 `PlayerMove`。

生存更新是**仅变更时发送**：只要玩家的生存快照与上次广播的快照不同，其
`survivalRevision` 就会递增，并向所有已登录客户端广播 `PlayerSurvivalUpdate`。没有基于
墙上时钟的节流，未变化时也不会周期性重复发送。

### 伤害与护甲

`DedicatedServer.damagePlayer(playerId, amount, reason)` 会将负数量钳制为 0（非有限值会
抛出异常），并像引擎 `Combat` 一样，对装备在 `HEAD`、`CHEST`、`LEGS`、`FEET` 且
`armorPoints` 为正的物品计算护甲：

```
divisor = 2 + toughness / 4
effectiveArmor = max(armor * 0.2, min(20, armor - amount / divisor))
finalDamage = amount * (1 - effectiveArmor / 25)
```

每件可受损的护甲随后承受 `durabilityDamage = max(1, floor(amount / 4))`；若损坏后超过
`maxDamage`，则从槽位移除。装备变更会递增装备 revision 并广播 `EquipmentUpdate`。由于
服务器玩家使用独立于引擎 `Entity` 的服务器侧玩家记录，网络玩家不发布 `ArmorDamageEvent`/
`EquipmentChangeEvent`；减伤与耐久公式与 `Combat.applyArmor` 确定性一致。饥饿和溺水绕过
护甲与耐久。公共 `damagePlayer` 会使用护甲（内部生存伤害除外）；`setPlayerSurvival` 可设置
显式的测试状态。

### 装备规则

按 `EquipmentSlot` 顺序的六个槽位：`HEAD`、`CHEST`、`LEGS`、`FEET`、`MAIN_HAND`、
`OFF_HAND`。`EquipRequest(slot, inventorySlot)` 会将 `inventorySlot`（`0..35`）处的堆叠
移入 `slot`，并将该装备槽中已有的堆叠移回对应物品栏槽位（如果提供的堆叠为空并执行卸下，则该槽位
清空）。兼容性使用 `Equipment.canEquip(world, slot, stack)`：堆叠数量
`<= slotLimit()`（护甲 1，手部 64）；声明了 `equipmentSlot` 的物品必须匹配；护甲槽还接受
带有 `modvoxel:equipment/<slot>` 标签的物品；手部槽接受任何未声明槽位的物品。不兼容/死亡
请求不会产生变更，并会向请求者重新发送权威 `EquipmentUpdate` 和 `InventorySnapshot`，以便
客户端重新同步。成功变更会递增 `equipmentRevision`，向所有客户端广播 `EquipmentUpdate`，
并在物品栏发生变化时向操作者发送 `InventorySnapshot`（revision 递增）。自身装备位于
`ClientState.equipment`；登录时发送自身快照；`ClientListener.onEquipmentChanged` 会为所有
玩家的更新触发。

服务器 tick 线程辅助方法：

- `playerSurvival(playerId)` → `PlayerSurvival(health, food, saturation, exhaustion, airSupply, dead)`。
- `setPlayerSurvival(playerId, PlayerSurvival)`，以及带钳制的 7 参数
  `setPlayerSurvival(playerId, health, food, saturation, exhaustion, airSupply, dead)`。
- `damagePlayer(playerId, amount, reason)`。
- `respawnPlayer(playerId)`。
- `equipment(playerId)` → 全部六个槽位的映射。
- `playerSnapshot(playerId)` → 包含位置、角度、手持槽、物品栏、装备与生存状态的
  `PlayerSnapshot`。
- 现有 `playerInventory`、`setPlayerSlot`、`registries`、`callOnServer`、`setBlock`、
  `awaitPlayerCount`、`awaitCondition`。
- Tick/测试同步：`serverTickCount()` 返回已执行的 tick 循环迭代次数，
  `awaitServerTicks(ticks, timeout)` 等待显式的 tick 推进。

## 6. 权威容器

请求位置上任何带有非空 `BlockEntity.inventory()` 且槽位数不超过
`MAX_CONTAINER_SLOTS = 128` 的方块实体都可以打开。基础箱子/木桶/潜影盒使用 27 槽的
`ChestBlockEntity`；熔炉/高炉/烟熏炉使用 3 槽的 `FurnaceBlockEntity`；其他带物品栏的方块
实体按通用逻辑工作。

### 打开 / 关闭生命周期

- `ContainerOpenRequest(position)` 在 tick 线程处理：要求玩家已登录且存活、位置在世界边界/
  坐标内、从眼睛到方块 AABB 的触及距离 `<= 6.0`（与方块编辑相同）、该位置存在带物品栏的
  `BlockEntity`、方块实体类型 id 已注册，以及查看者容量
  （`MAX_CONTAINER_VIEWERS = 8`）。失败时发送
  `ContainerOpenRejected(position, reason)`，并保持之前打开的容器不变。
- 打开成功时，先关闭玩家之前的容器（返回光标物品），然后加入或创建按位置共享的句柄
  `(containerId, revision)`。句柄 id 在每次打开句柄会话中唯一（从 1 单调递增），由所有
  查看者共享；revision 从 0 开始，每次成功改变容器物品栏的点击递增一次。第一个查看者创建
  句柄；最后一个查看者关闭后，句柄被丢弃。
- 每个玩家只能打开一个容器。`ContainerOpen` 包含容器槽位、共享 revision 以及玩家的光标
  堆叠（初始为空）。`ContainerClose` 使用真实的正数 `containerId`（线路类型防御性地接受
  `>= 0`，但 `0` 从不作为哨兵值使用）；客户端请求一个未打开的 id 会收到
  `ContainerClose(containerId, "Container is not open")`。关闭时通过普通插入将光标堆叠
  返回玩家物品栏（若发生变化则发送带 revision 的 `InventorySnapshot`）；无法放入的剩余
  物品会丢弃并记录服务器日志（不假设存在物品实体类型）。服务器主动关闭（打开另一个容器、
  死亡、超出触及距离、方块实体被移除、停止）会发送 `ContainerClose(id, reason)`。
- 每个 tick 都会校验已打开的容器：玩家死亡、超出触及距离或方块实体被替换 => 带原因关闭。

### 点击语义

`ContainerClick` 中的槽位索引：`0 .. slotCount-1` 是容器物品栏槽位；`slotCount ..
slotCount+35` 映射到玩家的 36 个物品栏槽位（`slotIndex - slotCount`）。线路接受槽位索引
`0..4095`；服务器会拒绝超出当前打开容器语义范围的索引，并返回
`ContainerReject(..., "Slot index out of range")`。`ContainerClick` 携带预期的容器
revision；过期 revision 会以 `ContainerReject(..., "Stale container revision")` 拒绝，
随后发送权威 `ContainerOpen` 重同步快照。容器 id 不匹配或没有打开的容器时，以
`ContainerReject` 拒绝。拒绝操作永远不会修改世界、容器或物品栏。

模式/按钮：

- `CLICK`（button 0，左键点击）：
  - 光标为空且槽位非空：将整个槽位堆叠拾取到光标。
  - 光标非空且槽位为空：若槽位接受，则将整个光标堆叠放入槽位。
  - 两者均非空且兼容（`canStackWith`）：合并至最大堆叠数；若已满则拒绝。
  - 两者均非空且不兼容：若槽位接受光标堆叠，则交换槽位/光标。
- `RIGHT_CLICK`（button 1，右键点击）：
  - 光标为空且槽位非空：将 `ceil(count/2)` 拾取到光标，剩余留在槽位。
  - 光标非空且槽位为空：若槽位接受，则放入一个物品。
  - 光标非空且槽位非空且兼容：若槽位未满，则放入一个物品，否则拒绝。
  - 槽位非空且不兼容：拒绝 `Cannot place item in slot`。
- `SHIFT_CLICK`（button 0）：
  - 源为容器槽位：先合并兼容堆叠，再按索引顺序 0..35 填充空的玩家槽位；剩余留在源槽位；
    若未移动任何物品则拒绝。
  - 源为玩家槽位：按索引顺序合并/填充容器槽位，并遵守槽位接受规则；剩余留在源槽位；
    若未移动任何物品则拒绝 `Container does not accept this item`。

无法执行空槽拾取/合并/交换操作时，返回明确的拒绝原因。对于
`FurnaceBlockEntity`：输入槽 0 只接受匹配 `SMELTING` 配方的堆叠
（`world.recipes().findCooking(stack, SMELTING)`）；燃料槽 1 只接受 `fuelTicks() > 0`
的物品；输出槽 2 从不接受放置（光标/Shift/合并）。光标为空时，从任何槽位取出始终允许。
其他容器方块实体接受任何堆叠。

成功点击之后：

1. 统计发生变化的容器槽位；若有变化，`handle.revision++` 并向每个查看者广播
   `ContainerSlotUpdate(id, slot, wire, revision)`（每个变化的容器槽位一个数据包，全部
   共享新的 revision）。
2. 若操作者的光标发生变化，仅向该操作者发送 `ContainerCursorUpdate(id, wireCursor)`。
3. 若操作者的玩家物品栏发生变化，其物品栏 revision 递增，并向该操作者发送完整
   `InventorySnapshot`。
4. 容器方块实体物品栏的变更属于普通 `Inventory` 变更，由引擎的世界保存（MVXW v1）保存。

客户端 `ClientState.openContainer` 持有
`OpenContainer(containerId, position, blockEntityType, revision, slots, cursor)`（仅容器
槽位；自身物品栏仍位于 `inventory`）。额外数据包 `ContainerOpenRejected`、
`ContainerReject` 和 `ContainerClose` 通过默认监听器方法投递；
`onContainerOpened`/`onContainerUpdated`/`onContainerClosed` 承载生命周期。

## 7. 方块编辑

`BlockEditRequest` 仍在 tick 线程处理，语义相同：

- `sequenceId` 由客户端选择（`long`，客户端从 1 开始，并在 `Long.MAX_VALUE` 后回绕到
  `Long.MIN_VALUE`）。客户端允许 256 个待处理编辑；服务器为每个会话记住最近 1024 个序列
  id，并拒绝重复项且不做修改（`Duplicate sequence id`）。
- 通用校验：已登录、存活（`Player is dead`）、坐标 `|x|,|z| <= 30,000,000`、目标 Y 在世界
  边界内、从眼睛 `(x, y+1.62, z)` 到方块 AABB 的触及距离 `<= 6.0`、可选预期状态会被解析
  并与权威目标状态比较。目标区块通过 `World.getBlockState` 按需生成。
- **BREAK**：目标必须可破坏；调用
  `BlockActions.breakBlock(world, events, inventory, hotbarSlot, target)`；事件被取消则
  拒绝；成功时广播一次 `BlockChange`，在发送接受结果之前发送物品栏快照（若发生变化），
  并按引擎规则插入掉落物/消耗工具耐久。
- **PLACE**：`target` 是放置位置，`face` 是从被点击的支撑方块指向 `target` 的方向
  （`clicked = target.offset(direction.opposite())`）。校验当前目标可替换或为液体（源状态与流动状态）、
  被点击的支撑方块不可替换且不是液体且在边界内、手持堆叠非空且可放置、放置方块的 AABB 不与玩家 AABB
  （0.6 × 1.8）相交；判定与引擎 `BlockActions.canReplaceForPlacement` 一致。调用
  `BlockActions.tryPlace(world, events, inventory, hotbarSlot, target)`，在放置事件前后再次检查目标状态；
  事件被取消则拒绝；成功时广播一次 `BlockChange`，若物品栏发生变化则发送物品栏快照，然后发送接受结果。
  放置替换液体后，流体模拟重新调度邻接单元，后续级别/下落变化通过状态事件继续广播。
- 拒绝时在同一 tick 发送
  `BlockEditResult(sequenceId, false, reason, correctedState)`，且永不修改世界/物品栏。
  `correctedState` 在可用时（已加载/在触及距离内）为权威目标状态；对于越界、未加载且超出
  触及距离的目标以及重复请求，会省略该字段，因为读取会生成远处区块。客户端将修正状态应用
  到其 `blockChanges` 映射，并保存有界（128）的 `BlockEditOutcome` 映射以及
  `lastEditResult`。
- 事件抑制：`BlockPlaceEvent`/`BlockBreakEvent` 监听器会广播外部宿主/模组变更；在编辑处理
  器调用期间，监听器跳过排队，由处理器广播一次。

## 8. 实体同步

每个服务器 tick 都会为每位已登录玩家扫描 `World.entities()`，并维护每个客户端在
**128 个方块**范围内的实体快照（从玩家位置到实体位置的欧几里得距离）。初始快照在登录后
第一批区块发送之后发送。

- 新进入可见范围的实体会发送 `EntitySpawn`，包含 id、类型 id（`Registries.ENTITY_TYPE`
  位置）、位置、yaw/pitch、速度、health/maxHealth、flags 以及当前 `ItemEntity` 堆叠
  （非物品实体使用空 `WireSlot`）。
- Flags 位：`1` = onGround，`2` = dead，`4` = item entity。
- 当任一字段的变化超过以下阈值时发送 `EntityUpdate`：位置 `1e-3`、yaw/pitch `1e-2`、
  速度 `1e-3`、health `1e-6`、flags 或物品堆叠（`equals` 包含物品 id/数量/耐久）。它携带
  `itemCount`（0 或 `ItemEntity.stack().count()`）。生成后的物品标识/耐久变化不会由
  `EntityUpdate` 携带（仅数量）；消失/重新生成会发送新的 `EntitySpawn`。
- 当实体离开世界或可见范围时，发送
  `EntityRemove(id, "removed" | "out_of_range")`；重新进入范围时发送新的 `EntitySpawn`。

客户端将 `RemoteEntity` 快照缓存在 `ClientState.entities` 中，以实体 id 为键，上限 4096
项（淘汰最旧项），并通过 `ClientListener` 的显式回调 `onEntitySpawn`、`onEntityUpdate`、
`onEntityRemove` 通知调用方。客户端根据 `EntityUpdate.itemCount` 更新 `ItemEntity` 堆叠数量，并将过度/不一致的数量视为协议错误；不声明任何渲染/桌面集成。

## 9. 玩家数据持久化

配置了 `--save`/`saveFile` 时，服务器会将每玩家数据存储在世界存档旁的 sidecar 中：
`<saveFile>.players`（例如 `world.mvxw.players`）。没有存档文件时不会进行玩家持久化。
启动时，如果存档文件存在，则通过 `GameRuntime.load` 加载现有世界存档；sidecar 在世界
打开后加载，并针对世界进行校验。

### 文件格式

大端序二进制：

```
int   magic = 0x4D56504C ("MVPL")
int   version = 1
int   payloadLength (0 .. 16 MiB)
byte[32] SHA-256(payload)
byte[payloadLength] payload
```

负载：

```
int playerCount (0..4096)
repeat playerCount times (sorted by normalized username):
  string username (normalized lowercase, UTF-8: int byteLen + bytes, 1..16 chars)
  double x, y, z
  float yaw, pitch
  int heldSlot (0..8)
  double health (0..20), int food (0..20), float saturation (0..20),
  float exhaustion (finite >=0), int airSupply (0..300), byte dead (0/1)
  36 inventory slots, each: byte present; if present:
    string itemId (int byteLen + UTF-8, ResourceLocation)
    int count, int damage
  6 equipment slots in EquipmentSlot order, same slot encoding
```

用户名以小写存储，登录时不区分大小写匹配（登录显示名称保留）。保存是确定性的（玩家按键
排序），先原子写入临时文件再移动到目标位置，在每次玩家断开连接以及服务器停止时执行（在关闭
容器并返回光标物品之后）。停止时先保存世界，再保存玩家 sidecar。

加载是严格的，服务器启动时会在以下任一情况下快速失败并抛出 `IOException`，其中包含文件
名和原因：文件过大/截断、magic/version 错误、长度不匹配、校验和错误、负载尾部多余字节、
无效/重复/非小写用户名、位置非有限/越界或世界 Y 边界错误、角度/手持槽/生存值越界、死亡
标志不一致、未知/未注册物品、堆叠数量/耐久无效、物品栏槽位数错误、被 `Equipment.canEquip`
拒绝的装备堆叠，或无法读取的物品字符串。恢复的玩家会获得其位置、角度、手持槽、36 槽物品
栏、装备和生存状态；会话本地 revision 从 0 重新开始，客户端在登录时收到新快照。新用户名
获得全新默认值。打开的容器和光标堆叠不会持久化（光标物品在关闭/断开/停止时返回物品栏）。

## 10. 服务器配置与 CLI

 专用服务端默认配置由核心资源 `modvoxel:network/server-defaults.json` 提供，`ServerDefaults.load(ResourceManager)`
 通过 `ClasspathResourceManager.core()` 严格读取并缓存一次。资源必须且只能包含 `bindHost`、
 `cliBindHost`、`port`、`modsDirectory`、`seed`、`maxPlayers`、`chunkRadius`、`motd`、
 `keepaliveIntervalMillis`、`keepaliveTimeoutMillis` 与 `tickRate` 字段；`StrictJson` 拒绝重复键、
 未知/缺失字段、尾随内容与非法类型，缺失/语法/范围错误均携带 `modvoxel:network/server-defaults.json`
 快速失败。资源默认值为：构建器回环绑定 `127.0.0.1`、CLI 默认绑定 `0.0.0.0`、端口 `25565`、
 `mods` 目录、种子 `0`、16 名玩家、区块半径 `4`、MOTD `ModVoxel dedicated server`、
 keepalive 间隔 `5000 ms`、超时 `30000 ms`、tick rate `20`；限制为端口 `0..65535`、
 maxPlayers `1..1024`、chunkRadius `0..8`、keepalive 值 `>=1 ms`、tick rate `1..1000`。
 `ServerConfig.builder()` 从 `ServerDefaults.current()` 取得上述默认值；`DedicatedServerMain`
 按“资源默认值 → `MODVOXEL_SERVER_*` 环境变量 → 显式 CLI 选项”的优先级覆盖，环境变量包括
 `MODVOXEL_SERVER_BIND`、`PORT`、`MODS`、`SEED`、`SAVE`、`MAX_PLAYERS`、`CHUNK_RADIUS`、
 `MOTD`、`KEEPALIVE_INTERVAL_MS`、`KEEPALIVE_TIMEOUT_MS`、`TICK_RATE`。服务器版本字符串为 `0.1.0`。
 位于 `(8.5, spawnY, 8.5)` 的出生点从列 `(8, 8)` 最顶部的固体方块之上开始，并向上推进，直到
 玩家的脚部单元和头部单元（`floor(y + 1.8 * 0.85)`）均位于非液体、非固体的可站立空间，
 由此将出生点放在干燥空气中（在海洋列上位于水面之上）。

CLI `DedicatedServerMain`（选项相同；`--help` 退出码为 0，用法信息报告协议 1）：

```
--bind <host> --port <port> --mods <directory> --seed <long> --save <file>
--max-players <count> --chunk-radius <n> --help
```

错误/未知/重复/缺失/无效参数会以退出码 2 退出；启动失败（包括损坏的玩家 sidecar）以退出码
1 退出。启动行会报告绑定地址、协议 `modvoxel:main` v1、最大玩家数和区块半径。关闭钩子通过
`DedicatedServer.stop()` 处理 Interrupt/SIGTERM。

客户端状态 CLI：`NetworkClientMain status [--host 127.0.0.1] [--port 25565] [--timeout-ms 3000]`
会打印协议/版本/玩家数/MOTD。

## 11. 客户端 API

`NetworkClient` 暴露全部协议 1 操作，包括：

- `respawn()` — 发送 `RespawnRequest`。
- `equip(EquipmentSlot slot, int inventorySlot)` — 发送 `EquipRequest`。
- `openContainer(BlockPos position)` — 发送 `ContainerOpenRequest`。
- `clickContainer(int slotIndex, int button, ContainerClickMode mode)` — 使用当前 revision
  点击当前打开的容器；若没有打开的容器则抛出 `IOException`。
- `closeContainer()` — 为当前打开的容器发送 `ContainerClose`（服务器确认后状态清除）。

`ClientState` 暴露：`survivalRevision`、`survival`（在首次 `PlayerSurvivalUpdate` 之前为 null）、所有已知玩家的 `playerSurvival` 映射、`equipmentRevision`、`equipment` 映射（全部六个槽位，默认为空）、`openContainer`（`OpenContainer` 或 null）以及 `entities` 映射（上限 4096）；记录类型包括 `SurvivalState`、`OpenContainer` 与 `RemoteEntity`。

`ClientListener` 的全部 **18 个方法均为显式接口方法**：
`onChunkReceived(ChunkColumn)`、`onBlockChanged(BlockPos, BlockState)`、
`onPlayersChanged(Map<Long, RemotePlayer>)`、`onChatMessage(String, String)`、
`onDisconnected(String)`、`onInventoryChanged(List<ItemStack>, long, int)`、
`onHeldSlotChanged(long, int)`、`onBlockEditResult(BlockEditOutcome)`、
`onSurvivalChanged(long, SurvivalState, long)`、`onEquipmentChanged(long, Map<EquipmentSlot, ItemStack>, long)`、
`onContainerOpened(OpenContainer)`、`onContainerUpdated(OpenContainer)`、
`onContainerClosed(long, String)`、`onContainerOpenRejected(BlockPos, String)`、
`onContainerClickRejected(long, int, String)`、`onEntitySpawn(RemoteEntity)`、
`onEntityUpdate(RemoteEntity)`、`onEntityRemove(int)`。
所有回调都在客户端读取虚拟线程上、状态锁之外按数据包顺序运行；监听器异常会被捕获并写入
stderr。`await(Predicate<ClientState>, Duration)` 和 `awaitDisconnected(Duration)` 是
有界同步等待辅助方法。客户端缓存上限为：区块 4096、方块变更 65,536、聊天 256、编辑结果
128、实体 4096。

## 12. 测试覆盖

所有测试都使用回环临时端口、有界超时、try/finally 清理，不依赖外部网络，并将
`modvoxel.modJars` 中的所有捆绑内容模组 jar 复制到 `.work/network-tests/`
（`modvoxel.baseJar` 仍可用于聚焦的单模组检查）。

集成测试共享 `NetworkIntegrationTestBase`（工作区/模组 jar 夹具、服务器/客户端辅助方法、
`RecordingListener` 和原始帧连接），共 **17 项测试**：

- 集成测试：`ConnectionIntegrationTest`（2：状态/登录/区块/聊天/移动/断开与协议拒绝；流体流动级别/下落状态广播）、`InventoryAndBlockEditIntegrationTest`（3：物品栏快照/手持槽/权威同步、方块编辑与序列校验；放置替换水/岩浆源与流动状态；放置到水源后邻接流体更新与客户端区块重建）、`SurvivalIntegrationTest`（1：生存默认值/更新/护甲/死亡/重生/疲劳/溺水/再生）、`ContainerIntegrationTest`（1：箱子与熔炉点击/查看者/拒绝/重同步）、`EntitySyncIntegrationTest`（1：实体生成/更新/移除/可见性）、`PersistenceIntegrationTest`（1：玩家 sidecar 持久化/恢复/损坏快速失败）与 `DedicatedServerMainTest`（1：CLI/环境变量优先级、启动、状态 ping 与优雅停止）。
- 协议与编解码测试：`PrimitiveCodecTest`（1）、`PacketRoundTripTest`（1）、`MalformedFrameAndChunkCodecTest`（1）、`MalformedGameplayPacketsTest`（1）、`ContentFingerprintTest`（1）与 `InventoryCodecTest`（1）。
- 默认配置资源测试：`ServerDefaultsTest`（1：`modvoxel:network/server-defaults.json` 的加载/缓存、与 `ServerConfig` 默认值一致性、缺失/尾随/重复键/未知字段/类型/范围错误快速失败）。

## 13. 限制与剩余缺口

- 仅支持原创协议 1；与 Mojang 协议互不兼容，不提供加密、身份验证/账户或
  注册表内容传输（仅指纹；要求模组匹配）。
- 服务器玩家使用独立于引擎 `Entity` 的服务器侧玩家记录：网络玩家不发布 `ArmorDamageEvent`
  和 `EquipmentChangeEvent`，服务器不运行玩家 AI/物理/碰撞，客户端移动由客户端处理。未实现
  摔落伤害。
- 生存覆盖 health/food/saturation/exhaustion/air/drowning/regeneration/starvation/armor。
  未实现状态效果、消耗品/使用数据包、非移动动作产生的饥饿、以玩家为目标的 PvP/实体伤害，
  以及死亡掉落/旁观者状态。health/food 变化不会同步到桌面/client-core 渲染。
- 容器支持通用方块实体物品栏、类箱子 27 槽容器和类熔炉 3 槽站点限制；没有工作台/铁砧/
  切石机菜单，没有物品光标渲染 UI，没有容器动画/历史记录，超出物品栏容量的光标物品会被
  丢弃。`ContainerClick` 仅支持 CLICK/RIGHT_CLICK/SHIFT_CLICK（不支持数字键/与快捷栏交换/
  拖拽/丢到外部模式）。高炉/烟熏炉方块会 tick 并通过 `SMELTING` 配方索引接受物品，因为
  `FurnaceBlockEntity` 使用 `SMELTING`。
- 实体同步覆盖 128 个方块范围内的生成/更新/移除可见性，以及 flags/health/物品堆叠生成 +
  物品数量更新；装备/效果/方块实体实体以及生成后的完整物品标识更新不会同步。实体更新基于
  变化阈值并按 tick 发送，不做增量压缩；没有插值或客户端预测。
- 玩家数据 sidecar 以小写用户名为键，存储物品栏/装备/位置/生存/手持槽；打开的容器、光标、
  revision、激活效果和实体归属不会保存。世界持久化使用引擎 MVXW v1 格式，不包含玩家记录。
- 没有桌面/Android 渲染器集成，没有加密/TLS，没有资源包注册表同步，没有显式的区块卸载
  数据包，仅单一维度，固定出生列 `(8, 8)` 按 §10 所述抬升到干燥空气中。
