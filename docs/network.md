# ModVoxel 网络（`network` 模块）

`network` 为 ModVoxel 实现独立开发的 TCP 专用服务器与客户端。线路协议为
**`modvoxel:main`**，当前协议版本为 **2**；服务器对外声明的版本字符串为 **`0.1.0`**。
该协议与 Mojang/Minecraft 协议互不兼容，不提供加密或账户身份验证。

当前协议版本 2 提供内容指纹登录、权威玩家物品栏与方块编辑、服务器权威的玩家生存/装备/消耗品/坠落伤害与方块使用、
权威容器与工作站菜单交互、带组件负载的 `WireSlot`、实体同步、床重生点同步、经验/状态效果/进度/规则/命令同步、
实体交互/载具控制/骑乘同步、村民排队交易/拒绝/关闭、活动袭击同步以及按玩家划分的 `MVPL` v6 sidecar 持久化。协议 v2 不保留旧版兼容。

## 1. 架构

| 组件 | 包 | 职责 |
| --- | --- | --- |
| 协议编解码 | `dev.modvoxel.network.protocol` | `PacketCodec` 负责帧处理与分发；`Packet` 保存不可变的数据包目录；负载编解码器按类别拆分（`SessionPayloadCodec`、`WorldPayloadCodec`、`PlayerPayloadCodec`、`ContainerPayloadCodec`、`EntityPayloadCodec`），共享 `PayloadValidation` 与 `ChunkWireCodec`；原始类型 `PacketReader`/`PacketWriter`、边界检查、有界 zlib、`ContentFingerprint`、`InventoryCodec`、`ContainerClickMode`。 |
| 传输 | `dev.modvoxel.network.transport` | `PacketTransport`：带串行化写入的帧式套接字 I/O，由服务器会话与客户端共用。 |
| 专用服务器 | `dev.modvoxel.network.server` | `DedicatedServer` 门面与共享状态；`ServerLifecycle`（启动/接受连接/关闭）、`ServerLoop`（有界命令队列与 20 TPS tick 循环）、每连接 `ClientSession`，以及 tick 线程服务 `PlayerService`、`SurvivalService`、`ContainerService`（工作站菜单、共享容器会话、修订号与动作校验）、`BlockEditService`、`ChunkStreamService`、`EntitySyncService`、`ExperienceService`、`PotionService`、`MerchantService`、`RaidService`、`EntityInteractionService`、`CommandService`、`ServerCommands` 与 `AccessLists`；`PlayerPersistence` 与 `PlayerDataCodec`/`PlayerDataStore`（`MVPL` 版本 6）；`ServerConfig`、`PlayerSurvival`、`PlayerRespawnPoint`、`PlayerSnapshot`，命令行入口 `DedicatedServerMain`。 |
| 客户端 | `dev.modvoxel.network.client` | `NetworkClient` 门面、`ClientTransport`、`ClientStateStore`、`ClientPacketHandler`、不可变 `ClientState` 与状态记录（`BlockEditOutcome`、`SurvivalState`、`ItemUseState`、`BlockUseOutcome`、`RespawnPoint`、`OpenContainer`、`RemoteEntity`、`RemotePlayer`）、`ClientListener`、`ServerStatus`、`LoginRejectedException`，命令行入口 `NetworkClientMain`。 |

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
| `WireSlot` | `boolean present`；若非空，`ResourceLocation item` + `varint count` + `varint componentLength` + `byte[componentLength]` | 空槽无组件且 count 为 0；非空 count `>= 1`；组件负载使用 `DataComponentCodec` 格式版本 1，长度 `0..256 KiB`；解码时校验组件规范化、物品、最大堆叠数与最大耐久（`DAMAGE` 组件） |
| 物品栏 revision | 8 字节 `long` | 非负 |
| 容器 id | 8 字节 `long` | 正数（`> 0`）；`ContainerReject`/`ContainerClose` 允许 `0` |
| 手持槽 / 装备槽 | varint / byte | held `0..8`；装备槽序号 `0..5`（`EquipmentSlot` 顺序） |
| 实体 id / flags / 物品数量 | varint / byte / varint | id `>= 0`；flags `0..7`；物品数量 `0..1024` |

### 握手与生命周期

1. 登录前的第一个数据包必须是 `StatusRequest` 或 `Hello`（magic `0x4D564E50` `MVNP`，协议
   版本 `2`，用户名，内容指纹）。
2. 服务器在 tick 线程上校验协议版本、用户名、内容指纹、重复用户名、容量、封禁列表与白名单（开启时），
   拒绝时在 `LoginRejected` 中返回明确原因，然后发送 `LoginAccepted`、`InventorySnapshot`、
   `EquipmentUpdate`（自身快照）、`PlayerSurvivalUpdate`（自身快照）、`RespawnPointUpdate`（已有或空床重生点），
   随后发送 `CommandCatalog`、权威 `GameRuleUpdate`、`WorldTimeUpdate`、`AdvancementSnapshot`、
   `PlayerExperienceUpdate` 与 `PlayerEffectsUpdate`，以及已有玩家的 `PlayerJoin` + 生存快照；
   新玩家的加入/生存/装备信息会广播给其他人。已保存的 `MVPL` v6 sidecar 状态会在登录快照之前应用；
   新用户名获得全新默认值。
3. 区块以半径上限 8 流式发送；初始可见实体快照在第一批区块之后发送。
   `PlayerJoin`/`PlayerLeave`/`PlayerMove` 广播给所有已登录客户端。
4. 每 `keepaliveIntervalMillis`（默认 5 秒）发送 keepalive；客户端回显匹配的 token。空闲
   时间超过 `keepaliveTimeoutMillis`（默认 30 秒）的客户端（以及未认证连接）会收到
   `Disconnect(reason)` 并被断开。错误的 token 属于协议错误。
5. 断开连接会关闭套接字；服务器移除玩家，关闭其容器并将光标物品返回物品栏，写入该玩家的
   玩家数据记录（配置了持久化时），广播 `PlayerLeave`，并在停止时回复
   `Disconnect("Server shutting down")`。

## 4. 数据包表（协议 2）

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
| `0x0E` | `ClientMove` | C→S | `double x,y,z`、`float yaw,pitch`、`boolean onGround`、`boolean flying` | 有限值；`\|x\|,\|z\| <= 30,000,000`；`minY <= y < maxYExclusive`；pitch `[-90, 90]`；`onGround` 与 `flying` 不得同时为 true；否则断开连接。服务端独立检测支撑并更新权威落地/坠落状态，`flying` 用于坠落保护。 |
| `0x0F` | `ChatMessage` | S→C | `string sender`（≤64）、`string message`（≤256） | |
| `0x10` | `ChatSend` | C→S | `string message`（≤256） | 非空白。 |
| `0x11` | `InventorySnapshot` | S→C | `long revision`、`varint heldSlot`（0..8）、`varint slotCount`（1..128）、`WireSlot[slotCount]` | 登录/编辑时 36 个槽位；包含当前手持选择。 |
| `0x12` | `HeldSlot` | C→S | `varint index`（0..8） | 有效选择会递增 revision 并广播 `HeldSlotUpdate`。 |
| `0x13` | `HeldSlotUpdate` | S→C | `long playerId`、`long revision`、`varint heldSlot` | 广播给所有已登录客户端。 |
| `0x14` | `BlockEditRequest` | C→S | `long sequenceId`、`u8 action`（0 BREAK，1 PLACE）、`BlockPos target`、`varint face`（0..5）、`varint hotbarSlot`（0..8）、`boolean hasExpected`、可选 `WireBlockState expectedState` | 仅在 tick 线程处理（§7）。 |
| `0x15` | `BlockEditResult` | S→C | `long sequenceId`、`boolean accepted`、`string reason`（≤256，接受时为空）、`boolean hasCorrected`、可选 `WireBlockState correctedState` | 每个已处理请求都会发送。 |
| `0x16` | `InventoryUpdate` | S→C | `long revision`、`varint slotIndex`（0..127）、`WireSlot slot` | 单槽增量更新（`setPlayerSlot`）。 |
| `0x17` | `PlayerSurvivalUpdate` | S→C | `long playerId`、`long revision`、`double health`（0..20）、`int food`（0..20）、`float saturation`（0..20）、`float exhaustion`（>=0）、`int airSupply`（0..300）、`boolean dead` | health 为 0 时即死亡；自身/已有玩家登录时发送快照，之后仅变更时广播。 |
| `0x18` | `RespawnRequest` | C→S | 无 | 死亡时：优先在同维度有效床重生点重生，否则清除重生点并在世界出生点重生并恢复满生存值；死亡掉落按 `keepInventory` 规则处理，重生后保留存活物品栏/装备。 |
| `0x19` | `EquipRequest` | C→S | `u8 equipmentSlot`（0..5）、`varint inventorySlot`（0..35） | 原子移动/交换/卸下（§8）。 |
| `0x1A` | `EquipmentUpdate` | S→C | `long playerId`、`long revision`、`WireSlot[6]`（无 count；按 `EquipmentSlot` 顺序） | 登录时发送自身快照；变更时广播；无效请求时重新同步。 |
| `0x1B` | `ContainerOpenRequest` | C→S | `BlockPos position` | 触及距离 ≤6，存活，且目标可解析为工作站菜单或带物品栏容器（含临时附魔台与持久 5 槽酿造台）；失败时返回 `ContainerOpenRejected`。 |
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
| `0x26` | `UseItemRequest` | C→S | `long sequenceId`、`u8 action`（0 START，1 STOP，2 THROW）、`varint hotbarSlot`（0..8） | 消耗品使用或丢弃请求；`action=2` 丢弃整组，服务端 tick 线程校验死亡、已有使用、物品可消耗与食物未满。 |
| `0x27` | `UseItemResult` | S→C | `long playerId`（>=0）、`long sequenceId`、`varint hotbarSlot`（0..8）、`u8 status`（0 STARTED，1 CONSUMED，2 CANCELLED，3 FULL，4 REJECTED）、`varint ticksUsed`（>=0）、`varint requiredTicks`（>=0）、`string reason`（≤256） | 满足 `ticksUsed <= requiredTicks`；权威使用进度/结果。 |
| `0x28` | `UseBlockRequest` | C→S | `long sequenceId`、`BlockPos position` | 方块使用请求（例如床设置重生点）；校验存活、世界边界、触及距离与已加载目标。 |
| `0x29` | `UseBlockResult` | S→C | `long sequenceId`、`boolean accepted`、`string reason`（≤256） | 方块使用结果；失败不修改世界/玩家状态。 |
| `0x2A` | `RespawnPointUpdate` | S→C | `long playerId`（>=0）、`long revision`（>=0）、`boolean hasRespawnPoint`；若为 true 则 `ResourceLocation dimensionId`、`double x,y,z` | 仅当 `hasRespawnPoint=true` 编码维度与有限坐标（`\|x\|,\|z\| <= 30,000,000`）；客户端拒绝过期 revision。 |
| `0x2B` | `CONTAINER_DRAG` / `ContainerDrag` | C→S | `long containerId`（>0）、`long revision`（>=0）、`u8 button`（0/1）、`varint count`（1..64）、`varint[count] slots` | 每个槽位在 `0..4095` 且必须唯一；button 0 为左键均分、1 为右键逐个放置；角色/容量校验在服务端完成。 |
| `0x2C` | `CONTAINER_DROP` / `ContainerDrop` | C→S | `long containerId`（>0）、`long revision`（>=0）、`zigzag varint slotIndex`（-1 或 0..4095）、`boolean all` | `slotIndex=-1` 丢弃光标，否则丢弃指定槽位；`all` 为 true 丢弃整组，否则单件。 |
| `0x2D` | `CONTAINER_SELECT` / `ContainerSelect` | C→S | `long containerId`（>0）、`long revision`（>=0）、`ResourceLocation resultItem` | 选择切石机当前输入可产出的结果物品；仅切石机菜单有效，未知/不可用结果拒绝。 |
| `0x2E` | `CONTAINER_SWAP_HOTBAR` / `ContainerSwapHotbar` | C→S | `long containerId`（>0）、`long revision`（>=0）、`varint slotIndex`（0..4095）、`varint hotbarSlot`（0..8） | 将悬停槽位与玩家快捷栏槽位交换；光标必须为空，输出槽位拒绝交换。 |
| `0x2F` | `COMMAND_CATALOG` / `CommandCatalog` | S→C | `varlong revision`、`varint count`（0..512）、每条 `string name`（≤256）、`varint aliasCount`（0..16）、`string[aliasCount] aliases`（每条 ≤256）、`string usage`（≤256）、`string description`（≤256）、`varint permissionLevel`（0..4） | 登录后发送；服务端生成的命令与别名唯一且规范化，revision 非负；客户端保存目录并用于补全/帮助。 |
| `0x30` | `COMMAND_FEEDBACK` / `CommandFeedback` | S→C | `boolean success`、`string message`（≤256） | 命令执行结果，同时进入客户端聊天记录（`lastCommandFeedback`/`lastCommandSuccess`）。 |
| `0x31` | `COMMAND_SUGGEST_REQUEST` / `CommandSuggestRequest` | C→S | `varlong sequenceId`、`string input`（≤256） | 服务端按最后一段/上下文补全；未登录时拒绝请求。 |
| `0x32` | `COMMAND_SUGGEST_RESPONSE` / `CommandSuggestResponse` | S→C | `varlong sequenceId`、`string prefix`（≤256）、`varint count`（0..64）、`string[count] suggestions`（每条 ≤256） | 回显请求前缀与对应 sequenceId，建议列表数量有界。 |
| `0x33` | `GAME_RULE_UPDATE` / `GameRuleUpdate` | S→C | `varlong revision`、`varint count`（0..256）、每条 `string name`（≤64）、`string value`（≤64） | 名称必须唯一；服务端按键排序发送，客户端以完整规则表替换本地状态。 |
| `0x34` | `WORLD_TIME_UPDATE` / `WorldTimeUpdate` | S→C | `varlong timeOfDay`（0..23999）、`string weather`（≤32）、`varint weatherTicksRemaining`（0..1,000,000） | 服务端天气为 `CLEAR`/`RAIN`/`THUNDER`；非 CLEAR 的剩余刻为正，客户端保存对应状态。 |
| `0x35` | `ADVANCEMENT_UPDATE` / `AdvancementUpdate` | S→C | `varlong revision`、`ResourceLocation advancementId`、`boolean completed` | 进度授予/撤销；revision 非负，客户端只接受已定义 id。 |
| `0x36` | `ADVANCEMENT_SNAPSHOT` / `AdvancementSnapshot` | S→C | `varlong revision`、`varint count`（0..4096）、`ResourceLocation[count] completed` | 登录/同步时发送已完成集合；服务端排序且去重，客户端替换快照。 |
| `0x37` | `PLAYER_EXPERIENCE_UPDATE` / `PlayerExperienceUpdate` | S→C | `long playerId`（>=0）、`long revision`（>=0）、`long total`（<=`Experience.MAX_TOTAL`）、`varint level`（0..1,000,000）、`varint progress`、`varint requiredForNext` | `level`/`progress`/`requiredForNext` 必须与 `Experience` 曲线对 `total` 的结果一致；只向该玩家发送。 |
| `0x38` | `PLAYER_EFFECTS_UPDATE` / `PlayerEffectsUpdate` | S→C | `long playerId`（>=0）、`long revision`（>=0）、`varint count`（0..64）、每条 `ResourceLocation effectId`、`varint durationTicks`（1..1,000,000）、`varint amplifier`（0..255）、`boolean ambient`、`boolean showParticles` | 效果 id 不得重复；服务端按 id 排序发送完整快照，仅发给该玩家。 |
| `0x39` | `CONTAINER_ENCHANT` / `ContainerEnchant` | C→S | `long containerId`（>0）、`long revision`（>=0）、`varint offerIndex`（0..2） | 仅附魔台；选择当前候选，服务端重新校验等级/青金石/目标与 revision。 |
| `0x3A` | `CONTAINER_ENCHANT_OFFERS` / `ContainerEnchantOffers` | S→C | `long containerId`（>0）、`long revision`（>=0）、`varint count`（0..3）、每条 `ResourceLocation enchantment`、`varint level`（1..255）、`varint cost`（1..255）、`zigzag varint selectedIndex`（-1 或 0..count-1） | 发送当前附魔候选；附魔 id 唯一、`selectedIndex` 在 `[-1, count-1]` 内，等级/经验花费有效。 |
| `0x3B` | `ENTITY_INTERACT_REQUEST` / `EntityInteractRequest` | C→S | `long sequenceId`（>=0）、`varint entityId`、`u8 action`（1 INTERACT，2 MOUNT，3 DISMOUNT，4 OPEN_INVENTORY） | 服务端按距离/生存/载具座位校验；失败返回 `EntityInteractResult`。 |
| `0x3C` | `ENTITY_INTERACT_RESULT` / `EntityInteractResult` | S→C | `long sequenceId`（>=0）、`boolean accepted`、`string reason`（≤256） | 每个交互请求均返回结果。 |
| `0x3D` | `VEHICLE_CONTROL` / `VehicleControl` | C→S | `varint entityId`、`float forward`、`float strafe`、`boolean jumping` | 仅骑乘者有效；forward/strafe 限制在 `[-1, 1]`。 |
| `0x3E` | `PLAYER_MOUNT_UPDATE` / `PlayerMountUpdate` | S→C | `long playerId`（>=0）、`long revision`（>=0）、`varint vehicleEntityId`（0 表示未骑乘）、`varint seat`（0..1，未骑乘须为 0） | 玩家骑乘状态变化时定向发送；座位随实体同步。 |
| `0x3F` | `MERCHANT_OPEN_REQUEST` / `MerchantOpenRequest` | C→S | `varint entityId` | 存活、触及距离与职业（`villager`/`wandering_trader`）校验通过后打开交易会话；失败返回 `MerchantOpenRejected`。 |
| `0x40` | `MERCHANT_OPEN` / `MerchantOpen` | S→C | `long tradeId`（>0）、`varint entityId`、`ResourceLocation profession`、`varint level`（1..5）、`varint xp`（0..100000）、`varint reputation`（-10000..10000）、`long revision`（>=0）、`varint count`（0..32）、`MerchantOfferEntry[count]`、`zigzag varint selectedIndex`（-1 或 0..count-1） | `MerchantOfferEntry` 包含 `WireSlot inputA`、`costA`（1..999）、`WireSlot inputB`、`costB`（无第二输入须为 0）、`WireSlot output`、`maxUses`、`uses`、`xp`、`boolean outOfStock`（须与 uses 一致）；打开时关闭已有容器/交易。 |
| `0x41` | `MERCHANT_SELECT` / `MerchantSelect` | C→S | `long tradeId`（>0）、`long revision`（>=0）、`varint offerIndex`（0..31） | 选择当前报价，成功时广播 `MerchantUpdate`。 |
| `0x42` | `MERCHANT_TRADE` / `MerchantTrade` | C→S | `long tradeId`（>0）、`long revision`（>=0）、`varint offerIndex`（0..31）、`boolean shift` | 执行单次或 Shift 批量交易；服务端权威扣除输入、发放输出（溢出掉落）、经验/等级/声望/疲劳并广播更新；失败返回 `MerchantReject`。 |
| `0x43` | `MERCHANT_UPDATE` / `MerchantUpdate` | S→C | `long tradeId`（>0）、`long revision`（>=0）、`ResourceLocation profession`、`varint level`（1..5）、`varint xp`、`varint reputation`、`varint count`（0..32）、`MerchantOfferEntry[count]`、`zigzag varint selectedIndex`（-1 或 0..count-1） | 报价/选择变化的权威快照。 |
| `0x44` | `MERCHANT_CLOSE` / `MerchantClose` | 双向 | `long tradeId`（>0）、`string reason`（≤256） | 客户端关闭请求或服务器通知（死亡、断线、超距、打开其它界面、停止）。 |
| `0x45` | `MERCHANT_REJECT` / `MerchantReject` | S→C | `long tradeId`（>0）、`long revision`（>=0）、`zigzag varint offerIndex`（-1 或 0..31）、`string reason`（≤256） | 拒绝且不修改状态；过期 revision 触发重新同步。 |
| `0x46` | `RAID_UPDATE` / `RaidUpdate` | S→C | `long revision`（>=0）、`varint count`（0..8）、`RaidEntry[count]` | `RaidEntry` 包含 `raidId`、`BlockPos center`、`badOmenLevel`（1..5）、`currentWave`、`totalWaves`（1..16）、`status`（PREPARING/ACTIVE/VICTORY/DEFEAT）、`raidersAlive`、`defendersAlive`、`totalHealth`（>=0）、`durationTicks`（>=0）、`radius`（1..256）；空列表表示没有活动袭击，仅在变化时广播。 |
| `0x47` | `MERCHANT_OPEN_REJECTED` / `MerchantOpenRejected` | S→C | `varint entityId`、`string reason`（≤256） | 打开交易失败；已有界面保持打开。 |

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
5. 当 health 达到 0 时，将 health 设为 0、`dead=true`，取消活动消耗品使用、关闭任何已打开容器并处理死亡：
   默认将物品栏与装备作为物品实体掉落在 `(x, y + 0.5, z)`（清空物品栏/装备并递增 revision）；
   `DedicatedServer.setKeepInventory(true)` 时保留物品栏与装备且不生成死亡掉落。死亡玩家跳过生存规则，
   死亡期间拒绝方块编辑、装备变更、容器操作、消耗品使用与方块使用。死亡玩家的
   `RespawnRequest` 会清除活动消耗品使用并关闭容器，优先使用同维度且通过 `RespawnPoints.isSafeFeet` 校验的床重生点，
   否则清除无效重生点并回退到世界出生点（`8.5`、spawn Y、`8.5`）；随后重置位置/yaw/pitch、health/food 为 20、
   saturation 为 5、exhaustion 为 0、air 为 300、`dead=false`、飞行/落地状态，重置坠落跟踪器与区块订阅，
   更新生存/物品栏/装备快照并广播 `PlayerMove`。

生存更新是**仅变更时发送**：只要玩家的生存快照与上次广播的快照不同，其
`survivalRevision` 就会递增，并向所有已登录客户端广播 `PlayerSurvivalUpdate`。没有基于
墙上时钟的节流，未变化时也不会周期性重复发送。

### 服务端权威落地与坠落伤害

`ServerGeometry.hasSupportAt` 使用玩家脚部采样点与已加载方块碰撞形状检测支撑；`ClientMove`
的 `onGround`/`flying` 仅作为客户端输入标记，服务端独立计算权威落地状态并拒绝 `onGround && flying`。
`FallDamage.Tracker` 在移动时按最高脚部高度累计下落距离：`flying` 或接触液体/可攀爬方块/脚手架/细雪
（`settings.sinking()`）时重置并保护；落地时超过 3 格的部分按 `ceil(distance - 3)` 计算伤害，
绕过护甲并遵守死亡状态。服务器直接应用该权威伤害（原因为 `fall`），客户端不决定伤害结果。

### 消耗品使用

`UseItemRequest` 的 `START`/`STOP` 在 tick 线程处理：`START` 校验玩家存活、没有并发使用、快捷栏槽位
持有可消耗物品且 food < 20，创建 `Consumables.ConsumableUse` 后返回 `STARTED`；每个服务器 tick 推进一次，
槽位物品变化、玩家死亡或收到匹配的 `STOP` 时取消并发送 `CANCELLED`；完成时消耗 1 个物品、增加 nutrition 与
saturation（上限 20/新 food）、发送 `InventorySnapshot`、`UseItemResult(CONSUMED)` 与生存广播；食物在完成前
变满发送 `FULL`，非法请求发送 `REJECTED`。客户端通过 `ItemUseState`/`ClientState.usingItem()` 展示服务端进度，
本地 `PlayerBody` 提供预测使用进度与取消，最终物品消耗和生存数值仍以服务端结果为准。

### 方块使用与床重生点

`UseBlockRequest` 校验存活、坐标/世界高度、触及距离 `<= 6.0` 与已加载目标。若目标为床
（方块实体类型路径为 `bed` 或匹配 `modvoxel.base:beds` 标签），`RespawnPoints.bedRespawnPoint` 验证脚部位置
位于已加载区块、上方空间无碰撞方块且非液体；有效时设置当前维度重生点、递增 `respawnRevision`、发送
`RespawnPointUpdate`、取消活动物品使用并返回 `UseBlockResult(true)`，被阻挡返回 `Bed is obstructed`。
其他方块调用 `BlockActions.useBlock`，成功返回 `UseBlockResult(true)`，有物品栏变化时先发送
`InventorySnapshot`；无使用行为返回 `UseBlockResult(false, "Block has no use action")`。

### 玩家 sidecar（`MVPL` 版本 6）

`PlayerDataStore` 在 `GameRuntime.save` 对应世界存档旁写入 `<save>.players`，文件头为大端
magic `MVPL`（`0x4D56504C`）、格式版本 `6`、有效负载长度、对有效负载计算的 32 字节 SHA-256
摘要及有效负载；读取时严格校验 magic、版本、长度、摘要与尾部字节，任何非 `6` 的版本
均以 `Unsupported player data version` 拒绝，无兼容迁移。有效负载按小写用户名排序，
每个玩家保存位置/旋转/手持槽、生存字段（health/food/saturation/exhaustion/air/dead）、36 槽物品栏、
6 槽装备、可选床重生点（present 标志、维度、坐标）、进度快照、累计经验值、按效果 id 排序的活动状态效果与袭击胜利计数；
物品槽位使用 `WireSlot` 同构的 `int count` + `int componentLength` + `DataComponentCodec` 负载，
完整保留组件，并校验物品、堆叠、组件规范化、经验范围、效果持续时间/放大器与装备兼容性。有效负载与
解码错误快速失败，保存使用临时文件与原子替换。`PlayerSnapshot` 与 `DedicatedServer.playerRespawnPoint`
可读取当前重生点状态。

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
- `playerRespawnPoint(playerId)` → 可选 `PlayerRespawnPoint`。
- `setKeepInventory(boolean)` / `keepInventory()` → 死亡掉落策略，默认保留为 `false`。
- `playerSnapshot(playerId)` → 包含位置、角度、手持槽、物品栏、装备、生存状态与重生点的
  `PlayerSnapshot`。
- 访问控制：`setOperator`/`isOperator`/`operators`、`setBanned`/`isBanned`/`bannedPlayers`、
  `setWhitelisted`/`isWhitelisted`/`whitelist`、`whitelistEnabled`/`setWhitelistEnabled` 操作并持久化
  `ops.txt`、`banned-players.txt`、`whitelist.txt` 与 `whitelist-enabled.txt`；登录校验在协议/容量校验后、
  `LoginAccepted` 前执行。`reloadResources()` 严格重新读取进度定义等资源。
- 现有 `playerInventory`、`setPlayerSlot`、`registries`、`callOnServer`、`setBlock`、
  `awaitPlayerCount`、`awaitCondition`。
- Tick/测试同步：`serverTickCount()` 返回已执行的 tick 循环迭代次数，
  `awaitServerTicks(ticks, timeout)` 等待显式的 tick 推进。

## 6. 权威容器与工作站菜单

`ContainerService` 使用引擎 `WorkstationMenu`/`MenuSession` 为所有可达工作站与容器提供
服务端权威会话，主槽位不超过 `MAX_CONTAINER_SLOTS = 128`。箱子/木桶/潜影盒与熔炉族包装
持久 `BlockEntity` 库存（`ChestBlockEntity` 27 槽、`FurnaceBlockEntity` 3 槽并配置
`SMELTING`/`BLASTING`/`SMOKING`、`BrewingStandBlockEntity` 5 槽）；工作台、切石机、砂轮、铁砧、锻造台、
织布机、制图台、制箭台、讲台与附魔台按玩家创建临时 `WorkstationMenu`，并在关闭时回写未消耗输入。

### 打开 / 关闭生命周期

- `ContainerOpenRequest(position)` 在 tick 线程处理：要求玩家已登录且存活、位置在
  世界边界/坐标内、从眼睛到方块 AABB 的触及距离 `<= 6.0`、目标方块已加载，
  `WorkstationMenu.open` 成功解析工作站/容器且主槽位不超过 128（附魔台临时 3 槽、酿造台持久 5 槽）。
  失败时发送 `ContainerOpenRejected(position, reason)`，并保持之前打开的容器不变。
- 打开成功时先关闭玩家之前的容器（回写光标与临时输入），再分配新的正数 `containerId`
  （从 1 单调递增）和 `revision`（从 0 开始）。持久容器按位置共享句柄，最多
  `MAX_CONTAINER_VIEWERS = 8` 名查看者；临时工作站按玩家独立创建。每名玩家只能打开一个
  容器，并持有独立的 `MenuSession` 与光标；`ContainerOpen` 携带菜单类型（方块实体类型 id
  或方块 id）、槽位、共享 revision 与玩家光标快照（初始为空）。
- 每个 tick 校验已打开容器：死亡、超出触及距离、方块不再匹配、方块实体被替换、打开另一个
  容器或服务器停止时关闭；共享句柄在最后一个查看者离开后移除，并通知该位置所有查看者
  `ContainerClose(id, reason)`。客户端请求未打开的 id 会收到
  `ContainerClose(containerId, "Container is not open")`。
- 关闭时先尽可能把光标和临时菜单未消耗输入插入玩家物品栏，变化时递增玩家物品栏 revision
  并发送 `InventorySnapshot`；无法放入的溢出堆栈在玩家位置生成 `ItemEntity`（无法生成时记录
  日志并丢弃），持久容器内容保留原位。断开连接时执行静默分离，只回写光标与临时输入。

### 会话与动作语义

槽位索引：`0 .. slotCount-1` 为主菜单槽位；`slotCount .. slotCount+35` 映射到玩家 36 槽
物品栏（`slotIndex - slotCount`）。线路接受 `0..4095`，服务端按当前打开的 `MenuSession`
范围、角色、物品接受规则与容量逐项校验。每个请求都携带 `containerId` 与预期 `revision`：
未登录/未打开/会话不匹配/死亡/越权槽位/重复拖拽槽位/输出槽放置/角色不匹配/过期 revision
均在修改前被拒绝，返回 `ContainerReject(containerId, revision, slotIndex, reason)` 且不改变
世界、容器、光标或玩家物品栏；过期 revision 还会发送权威 `ContainerOpen` 重同步。所有校验
在同一 tick 线程中执行，玩家只能操作自己的会话与玩家库存。

- `ContainerClick`：支持 `CLICK`（左键，button 0）、`RIGHT_CLICK`（右键，button 1）与
  `SHIFT_CLICK`（button 0）。左键处理拾取/放置/合并/交换；右键处理半堆拾取、放置单件或合并
  单件；Shift 在菜单与玩家库存间移动或对虚拟结果执行批量合成（最多 64 批，满包即停）。
  输出槽位与虚拟结果槽位只读/只取，虚拟结果被取走时消耗对应输入；熔炉族输入槽匹配对应烹饪
  配方、燃料槽要求 `fuelTicks() > 0`、输出槽只取出。
- `ContainerDrag`（`0x2B`）：button 0 将光标尽量均分到有序槽位（余数优先靠前槽位），
  button 1 逐槽放置一个；最多 64 个唯一槽位，所有目标先统一校验角色/堆叠/容量，任一项失败
  即拒绝整个手势。`ContainerDrop`（`0x2C`）在 `slotIndex=-1` 时丢弃光标，否则仅光标为空时
  从指定槽位丢弃单件或整组，掉落物通过玩家位置的 `ItemEntity` 生成。`ContainerSwapHotbar`
  （`0x2E`）在光标为空时将悬停槽位与玩家快捷栏 `0..8` 交换，输出槽位拒绝。
  `ContainerSelect`（`0x2D`）仅对切石机有效，选择当前输入实际可产出的结果物品。
  `ContainerEnchant`（`0x39`）仅对附魔台有效，按 `offerIndex` 选择 0..2 的当前候选；服务端重新校验
  玩家经验等级、青金石与可附魔目标，取走所选结果时扣除候选等级并消耗青金石，并同步经验/物品栏与
  更新后的候选集合。
- 菜单变换复用 `WorkstationMenu`：工作台 3×3 合成；熔炉族按配置的烹饪方法推进并暴露
  燃烧/烹饪进度；切石机按结果排序并支持选择；砂轮修复/去附魔；铁砧合并耐久、附魔与自定义
  名称；锻造台支持下界合金升级与护甲纹饰 `CUSTOM_DATA`；织布机追加最多 20 条图案；制图台
  锁定/提升地图比例并写入 `MAP_ID`/`CUSTOM_DATA`；制箭台用燧石、木棍、羽毛产出箭；讲台管理书。
  附魔台槽位 0 为可附魔物品、槽位 1 为青金石、槽位 2 为虚拟结果，根据玩家等级与物品生成最多
  3 个候选并发送 `ContainerEnchantOffers`；酿造台 5 槽（材料 0、药水 1..3、烈焰粉燃料 4）由方块实体
  每 tick 推进，每瓶耗时 400 tick，完成时通过组件写入药水效果并发送槽位与效果更新。
- 成功动作对变更槽位广播 `ContainerSlotUpdate`（所有查看者共享新 revision）、仅向操作者
  发送 `ContainerCursorUpdate`，玩家物品栏变化时向操作者发送完整 `InventorySnapshot`；
   丢弃的溢出堆栈由服务端生成物品实体。持久方块实体内容随世界保存（MVXW v4）。经验/附魔消耗递增
   玩家经验 revision 并广播 `PlayerExperienceUpdate`，状态效果变化广播 `PlayerEffectsUpdate`；关闭
   附魔台时回写未消耗输入并发送权威经验快照。

客户端 `ClientState.openContainer` 持有
`OpenContainer(containerId, position, blockEntityType, revision, slots, cursor)`（仅主菜单
槽位；自身物品栏仍位于 `inventory`）。`ContainerOpenRejected`、`ContainerReject` 与
`ContainerClose` 通过监听器/默认方法投递；`onContainerOpened`/`onContainerUpdated`/
`onContainerClosed` 承载生命周期。共享容器只广播共享主槽位，每名玩家的光标与物品栏保持隔离。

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
  速度 `1e-3`、health `1e-6`、flags 或物品堆叠（`equals` 包含物品 id、数量与完整组件映射）。它携带
   `itemCount`（0 或 `ItemEntity.stack().count()`）。生成后的物品标识/组件变化不会由
   `EntityUpdate` 携带（仅数量）；消失/重新生成会发送新的 `EntitySpawn`。基础模组的生物
  通过同一同步路径进入客户端可见集合并随死亡移除。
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
int   version = 6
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
    int count, int componentLength (0..256 KiB), byte[componentLength] components
  6 equipment slots in EquipmentSlot order, same slot encoding
  byte hasRespawnPoint; if 1: string dimensionId, double x, y, z
  advancement progress: int count, repeat: ResourceLocation id, int criterionCount,
    repeat: string criterionName (<=64), int count; then int completedCount, repeat ResourceLocation
  long experienceTotal (0 .. Experience.MAX_TOTAL)
  int effectCount (0..64), repeat sorted by effect id: string effectId, int remainingTicks
    (1..1,000,000), int amplifier (0..effect.maxAmplifier)
```

`components` 使用与 `WireSlot`、MVXW v4 相同的 `DataComponentCodec` 规范化负载（版本字节、按类型
id 排序的组件条目与值树），读取时验证长度、组件类型、值域、物品、最大堆叠数、伤害组件与装备兼容性。
用户名以小写存储，登录时不区分大小写匹配（登录显示名称保留）。保存是确定性的（玩家按键
排序），先原子写入临时文件再移动到目标位置，在每次玩家断开连接以及服务器停止时执行（在关闭
容器并返回光标物品之后）。停止时先保存世界，再保存玩家 sidecar。

加载是严格的，服务器启动时会在以下任一情况下快速失败并抛出 `IOException`，其中包含文件
名和原因：文件过大/截断、magic/version 错误（仅接受版本 6）、长度不匹配、校验和错误、
负载尾部多余字节、无效/重复/非小写用户名、位置非有限/越界或世界 Y 边界错误、角度/手持槽/
生存值越界、死亡标志不一致、未知/未注册物品、堆叠数量/组件无效、物品栏槽位数错误、被
`Equipment.canEquip` 拒绝的装备堆叠、无效进度/经验或效果条目，或无法读取的物品/字符串。恢复的玩家会获得其位置、角度、手持槽、36 槽物品
栏、装备、生存状态、重生点、进度、累计经验与活动状态效果；会话本地 revision 从 0 重新开始，客户端在登录时收到新快照。新用户名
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

CLI `DedicatedServerMain`（选项相同；`--help` 退出码为 0，用法信息报告协议 2）：

```
--bind <host> --port <port> --mods <directory> --seed <long> --save <file>
--max-players <count> --chunk-radius <n> --help
```

错误/未知/重复/缺失/无效参数会以退出码 2 退出；启动失败（包括损坏的玩家 sidecar）以退出码
1 退出。启动行会报告绑定地址、协议 `modvoxel:main` v2、最大玩家数和区块半径。关闭钩子通过
`DedicatedServer.stop()` 处理 Interrupt/SIGTERM。

客户端状态 CLI：`NetworkClientMain status [--host 127.0.0.1] [--port 25565] [--timeout-ms 3000]`
会打印协议/版本/玩家数/MOTD。

## 11. 客户端 API

`NetworkClient` 暴露全部协议 2 操作，包括：

- `sendMove(x, y, z, yaw, pitch)` / `sendMove(x, y, z, yaw, pitch, onGround, flying)` — 发送
  `ClientMove`，后者携带落地/飞行标记。
- `respawn()` — 发送 `RespawnRequest`。
- `startUsingItem(int hotbarSlot)` / `useItem(int hotbarSlot)` — 开始消耗品使用并返回序列 id；
  `stopUsingItem()` 或 `stopUsingItem(long sequenceId[, int hotbarSlot])` 发送释放/取消请求。
- `useBlock(BlockPos position)` — 发送 `UseBlockRequest`（例如床设置重生点）。
 - `equip(EquipmentSlot slot, int inventorySlot)` — 发送 `EquipRequest`。
 - `throwItem(int hotbarSlot)` — 发送 `UseItemRequest(THROW)`，在玩家位置生成整组物品实体。
 - `openContainer(BlockPos position)` — 发送 `ContainerOpenRequest`。
 - `clickContainer(int slotIndex, int button, ContainerClickMode mode)` — 使用当前 revision
   点击当前打开的容器；若没有打开的容器则抛出 `IOException`。
 - `dragContainer(int button, List<Integer> slots)` — 发送拖拽分配（0 均分 / 1 逐个放置）。
 - `dropContainer(int slotIndex, boolean all)` — 丢弃光标（`-1`）或槽位物品。
  - `selectContainerResult(ResourceLocation resultItem)` — 选择切石机结果物品。
  - `selectContainerEnchant(int offerIndex)` — 选择附魔台 0..2 候选；非法索引抛出 `IllegalArgumentException`。
  - `swapContainerHotbar(int slotIndex, int hotbarSlot)` — 将悬停槽位与玩家快捷栏槽位交换。
  - `closeContainer()` — 为当前打开的容器发送 `ContainerClose`（服务器确认后状态清除）。
- `sendCommand(String command)` — 自动补 `/` 并通过 `ChatSend` 送到服务端命令执行器；`suggestCommand(String input)`
  返回 `CompletableFuture<List<String>>`，由汇总的 `CommandSuggestResponse` 完成，断开/超时由客户端清理。

`ClientState` 暴露：`survivalRevision`、`survival`（在首次 `PlayerSurvivalUpdate` 之前为 null）、所有已知玩家的 `playerSurvival` 映射、`equipmentRevision`、`equipment` 映射（全部六个槽位，默认为空）、`openContainer`（`OpenContainer` 或 null）、`itemUse`（`ItemUseState` 或 null）、`respawnPoint`（`RespawnPoint` 或 null）、`respawnRevision`、`lastBlockUse`（`BlockUseOutcome` 或 null）、`entities` 映射（上限 4096）、`commands`、`gameRules`/`gameRulesRevision`、`timeOfDay`/`weather`/`weatherTicksRemaining`、`completedAdvancements`/`advancementRevision`、`lastCommandFeedback`/`lastCommandSuccess`、`experienceRevision`/`experienceTotal`/`experienceLevel`/`experienceProgress`/`experienceRequiredForNext`、`effectsRevision`/`effects`；记录类型包括 `SurvivalState`、`ItemUseState`、`BlockUseOutcome`、`RespawnPoint`、`OpenContainer`、`RemoteEntity` 与 `EffectState`。便捷访问器包括 `usingItem()`、`dead()`、`health()` 与 `food()`；经验和效果只接受非负/合法 revision 与曲线一致快照。

`ClientListener` 共 **23 个方法**（18 个显式接口方法与 5 个默认回调）：
`onChunkReceived(ChunkColumn)`、`onBlockChanged(BlockPos, BlockState)`、
`onPlayersChanged(Map<Long, RemotePlayer>)`、`onChatMessage(String, String)`、
`onDisconnected(String)`、`onInventoryChanged(List<ItemStack>, long, int)`、
`onHeldSlotChanged(long, int)`、`onBlockEditResult(BlockEditOutcome)`、
`onSurvivalChanged(long, SurvivalState, long)`、`onEquipmentChanged(long, Map<EquipmentSlot, ItemStack>, long)`、
`onContainerOpened(OpenContainer)`、`onContainerUpdated(OpenContainer)`、
`onContainerClosed(long, String)`、`onContainerOpenRejected(BlockPos, String)`、
`onContainerClickRejected(long, int, String)`、`onEntitySpawn(RemoteEntity)`、
`onEntityUpdate(RemoteEntity)`、`onEntityRemove(int)`；默认回调为
`onItemUseChanged(ItemUseState)`、`onBlockUseResult(BlockUseOutcome)`、
`onRespawnPointChanged(long, RespawnPoint, long)`、`onExperienceChanged(long, long, int, int, int)` 与
`onEffectsChanged(long, List<ClientState.EffectState>, long)`。
所有回调都在客户端读取虚拟线程上、状态锁之外按数据包顺序运行；监听器异常会被捕获并写入
stderr。`await(Predicate<ClientState>, Duration)` 和 `awaitDisconnected(Duration)` 是
有界同步等待辅助方法。客户端缓存上限为：区块 4096、方块变更 65,536、聊天 256、编辑结果
128、实体 4096。

## 12. 测试覆盖

所有测试都使用回环临时端口、有界超时、try/finally 清理，不依赖外部网络，并将
`modvoxel.modJars` 中的所有捆绑内容模组 jar 复制到 `.work/network-tests/`
（`modvoxel.baseJar` 仍可用于聚焦的单模组检查）。

集成测试共享 `NetworkIntegrationTestBase`（工作区/模组 jar 夹具、服务器/客户端辅助方法、
`RecordingListener` 和原始帧连接），共 **31 项测试**：

- 集成测试：`ConnectionIntegrationTest`（2：状态/登录/区块/聊天/移动/断开与协议拒绝；流体流动级别/下落状态广播）、`InventoryAndBlockEditIntegrationTest`（3：物品栏快照/手持槽/权威同步、方块编辑与序列校验；放置替换水/岩浆源与流动状态；放置到水源后邻接流体更新与客户端区块重建）、`SurvivalIntegrationTest`（1：生存默认值/更新/护甲/死亡/重生/疲劳/溺水/再生）、`SurvivalActionIntegrationTest`（4：服务端权威消耗品完成/取消/食物已满拒绝；死亡掉落、床重生与重生点持久化；`keepInventory` 保留物品；权威坠落伤害与落地/飞行标志）、`ContainerIntegrationTest`（1：箱子与熔炉点击/查看者/拒绝/重同步，修订号敏感断言已避免燃料消耗导致的竞态）、`WorkstationIntegrationTest`（1：工作台合成、拖拽、丢弃、快捷栏交换、切石选择与组件同步）、`EntitySyncIntegrationTest`（1：实体生成/更新/移除/可见性）、`MobEntitySyncIntegrationTest`（1：基础模组生物生成可见与死亡移除）、`PersistenceIntegrationTest`（1：`MVPL` v6 sidecar 持久化/恢复、损坏或旧版本快速失败）、`ProgressionIntegrationTest`（3：附魔台扣经验并应用候选、经验与活动效果跨服务器重启持久化、经验球同步与药水饮用/丢弃权威状态）、`MerchantAndRaidIntegrationTest`（2：交易会话/拒绝/关闭/袭击同步）与 `DedicatedServerMainTest`（1：CLI/环境变量优先级、启动、状态 ping 与优雅停止）。
- 协议与编解码测试：`PrimitiveCodecTest`（2：含 `WireSlot` 数据组件往返与畸形拒绝）、`PacketRoundTripTest`（1：数据包往返与构造边界）、`MalformedFrameAndChunkCodecTest`（1）、`MalformedGameplayPacketsTest`（1：含 `ClientMove` 标志等非法值拒绝）、`ContentFingerprintTest`（1）与 `InventoryCodecTest`（2：含组件规范化与错误物品/堆叠拒绝）。
- 服务器 sidecar 测试：`PlayerDataCodecTest`（1：`MVPL` v6 严格组件与经验/效果/袭击次数负载往返、堆叠与效果值域校验、旧版本拒绝、畸形组件快速失败）；`ProgressionIntegrationTest` 另覆盖 `MVPL` v6 的经验/效果跨重启恢复。
- 默认配置资源测试：`ServerDefaultsTest`（1：`modvoxel:network/server-defaults.json` 的加载/缓存、与 `ServerConfig` 默认值一致性、缺失/尾随/重复键/未知字段/类型/范围错误快速失败）。

最终干净构建（JDK 25、Gradle 9.9.4）通过 `./gradlew clean build verifyContentPacks verifyThemeOwnership verifyVersionMetadata --console=plain`：
344 个可执行任务（333 executed、11 up-to-date）、459 项测试（0 失败 / 0 错误 / 0 跳过）、33/33 个模块资源校验通过、
Android lint 0 错误 / 7 警告；debug APK 为 **2,451,413 B**（SHA-256
`e47e8f22dcf2f3f99e14e6e96b856d32787d856b535acf61d4425b1b46526e53`），未签名 release APK 为
**1,666,604 B**（SHA-256 `7682bcb3e22d22b5c30d88ad9ef7dc58fb617a3388c7f1d25465567d91b21931`）；
水视图 30 帧通过（`Rendered 30 frames in 793 ms; chunks=169 meshes=53 visibleChunks=29 visibleTriangles=20278 uploads=38 particles=113`）。
证据位于 `.work/round4-final/`。

## 13. 限制与剩余缺口

- 仅支持原创协议 2；与 Mojang 协议互不兼容，不提供加密、身份验证/账户或
  注册表内容传输（仅指纹；要求模组匹配）。
- 服务器玩家使用独立于引擎 `Entity` 的服务器侧玩家记录：网络玩家不发布 `ArmorDamageEvent`
  和 `EquipmentChangeEvent`，服务器不运行玩家 AI/物理/碰撞，客户端移动由客户端处理；权威坠落伤害
  使用共享 `FallDamage` 累计与保护规则，但服务器玩家没有独立无敌帧事件模型。
- 生存覆盖 health/food/saturation/exhaustion/air/drowning/regeneration/starvation/armor/fall damage、
  消耗品使用、死亡掉落/`keepInventory`、床重生点与权威方块使用；经验、累计经验/等级、经验球磁吸拾取、
  经验修补、状态效果周期/药水饮用与 `PlayerExperienceUpdate`/`PlayerEffectsUpdate` 同步已接入。未实现
  以玩家为目标的 PvP/实体伤害、旁观者状态与所有原版数据驱动的特殊效果交互；网络会话未接入桌面/Android
  渲染器，服务端生存状态仅在 `NetworkClient` 状态与回调中同步。
- 容器与工作站菜单支持箱子/通用容器、熔炉族（按 `SMELTING`/`BLASTING`/`SMOKING` 配置）、工作台、
  切石机、砂轮、铁砧、锻造台、织布机、制图台、制箭台、讲台、附魔台与服务端权威酿造台；当前边界包括
  部分弓/三叉戟/重锤专属附魔行为、随机铁砧重铸、容器动画/历史记录，以及
  没有空闲槽位时光标/临时输入溢出生成的 `ItemEntity` 依赖已注册物品实体类型。高炉/烟熏炉通过配置烹饪方法工作。
- 实体同步覆盖 128 个方块范围内的生成/更新/移除可见性，以及 flags/health/物品堆叠生成 +
  物品数量更新；装备/效果/方块实体实体以及生成后的完整物品标识/组件更新不会同步。实体更新基于
  变化阈值并按 tick 发送，不做增量压缩；没有插值或客户端预测。
- 玩家数据 sidecar 以 `MVPL` 版本 6 保存小写用户名、位置/旋转、手持槽、生存字段、带组件负载的物品栏/装备、
  床重生点、进度、累计经验、活动状态效果与袭击胜利计数；任何非 6 版本直接拒绝且无兼容迁移。打开的容器、光标与实体归属不会保存。
  世界持久化使用引擎 MVXW v4 格式，不包含玩家记录；本地世界组可保存 3 个维度，网络会话仍使用单一维度。
- 没有桌面/Android 渲染器集成，没有加密/TLS，没有资源包注册表同步，没有显式的区块卸载
  数据包；固定出生列 `(8, 8)` 按 §10 所述抬升到干燥空气中。


## 14. 游戏规则、进度与命令同步

- 进度相关协议包为服务端到客户端 `CommandCatalog(0x2F)`、`CommandFeedback(0x30)`、
  `CommandSuggestResponse(0x32)`、`GameRuleUpdate(0x33)`、`WorldTimeUpdate(0x34)`、
  `AdvancementUpdate(0x35)`、`AdvancementSnapshot(0x36)`、`PlayerExperienceUpdate(0x37)`、
  `PlayerEffectsUpdate(0x38)` 与 `ContainerEnchantOffers(0x3A)`，以及客户端到服务端
  `CommandSuggestRequest(0x31)` 与 `ContainerEnchant(0x39)`；`UseItemRequest(0x26)` 增加 `THROW(2)`。
  新包均使用有界计数、字符串/组件长度、排序/唯一约束与严格版本号检查，未登录时请求命令或附魔选择被拒绝。
- 登录后服务端在发送 `InventorySnapshot`/装备/生存/重生点后依次发送 `CommandCatalog`、完整 `GameRuleUpdate`、
  `WorldTimeUpdate`、`AdvancementSnapshot`、`PlayerExperienceUpdate` 与 `PlayerEffectsUpdate`；
  `/time`、`/weather`、`/gamerule` 修改、`/experience`、进度解锁、效果变化与容器附魔候选会广播/定向对应更新，
  每 20 刻同步一次世界时间。`ChatSend` 以 `/` 开头时进入服务端命令执行器，`CommandFeedback` 同时进入客户端
  聊天记录（`lastCommandFeedback`/`lastCommandSuccess`），普通聊天继续广播。`NetworkClient.sendCommand`
  自动补 `/`；`suggestCommand` 返回对应 `CompletableFuture`，收到 `CommandSuggestResponse` 或断开时完成/清理。
- 服务端 `CommandService` 注册 28 条命令（`/help`、`/list`、`/seed`、`/time`、`/weather`、`/gamerule`、
  `/setblock`、`/fill`、`/clone`、`/tp`、`/give`、`/clear`、`/summon`、`/effect`、`/kill`、
  `/experience`(`/xp`)、`/advancement`、`/save`、`/stop`、`/kick`、`/ban`、`/pardon`、`/banlist`、`/op`、`/deop`、
  `/oplist`、`/whitelist`、`/reload`）；权限等级 0–4，普通网络玩家默认 2，操作员为 4，未知命令/越权/参数错误
  统一返回失败 `CommandFeedback`。封禁列表、白名单、白名单开关与操作员列表持久化在 `banned-players.txt`、
  `whitelist.txt`、`whitelist-enabled.txt` 与 `ops.txt`，登录时强制执行；拒绝原因通过 `LoginRejected` 返回。
- 服务端每 tick 的 `ExperienceService` 将 6 格内经验球磁吸至最近存活玩家，`collect` 后先结算经验修补，再写入
  玩家累计经验并递增 revision 发送 `PlayerExperienceUpdate`；`PotionService` 处理药水饮用效果、状态效果周期
  tick、死亡清理与生存广播，并发送 `PlayerEffectsUpdate`；`ContainerService` 完成附魔台候选选择与酿造台
  `brew_time` 推进。客户端 `ClientState` 保存命令/规则/时间天气/进度/经验/效果及 revision，
  `ClientListener` 的 `onExperienceChanged` 与 `onEffectsChanged` 默认回调在同步后触发。
- 进度定义资源 `modvoxel.base:data/advancements.tsv` 在 `GameRuntime`/服务端初始化时严格加载，`/reload` 重新校验；
  进度、规则、时间/天气、经验、效果与袭击胜利计数随 `MVXW v4` / `MVPL v6` 持久化；`/experience` 支持 `add`/`set`/`query`
  与 `points`/`levels`，经验扣除与奖励在服务端权威结算并同步客户端。
