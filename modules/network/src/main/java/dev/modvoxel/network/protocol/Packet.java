package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.experience.Experience;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 数据包 {@code modvoxel:main} 协议版本 2 的集合。
 *
 * <p>每条记录上均注明了方向：{@code C->S} 客户端至服务端、{@code S->C} 服务端至客户端，或者对于数据包而言，两者都可以向任一方向流动。每个数据包都由 {@link PacketCodec} 构建和编码。</p>
 */
public sealed interface Packet
        permits Packet.StatusRequest, Packet.StatusResponse, Packet.Hello, Packet.LoginAccepted,
        Packet.LoginRejected, Packet.KeepaliveRequest, Packet.KeepaliveResponse, Packet.Disconnect,
        Packet.ChunkRequest, Packet.ChunkData, Packet.BlockChange, Packet.PlayerJoin,
        Packet.PlayerLeave, Packet.PlayerMove, Packet.ClientMove, Packet.ChatMessage, Packet.ChatSend,
        Packet.InventorySnapshot, Packet.HeldSlot, Packet.HeldSlotUpdate, Packet.BlockEditRequest,
        Packet.BlockEditResult, Packet.InventoryUpdate, Packet.PlayerSurvivalUpdate,
        Packet.RespawnRequest, Packet.EquipRequest, Packet.EquipmentUpdate,
        Packet.ContainerOpenRequest, Packet.ContainerOpen, Packet.ContainerOpenRejected,
        Packet.ContainerSlotUpdate, Packet.ContainerCursorUpdate, Packet.ContainerClick,
        Packet.ContainerReject, Packet.ContainerClose, Packet.ContainerDrag, Packet.ContainerDrop,
        Packet.ContainerSelect, Packet.ContainerSwapHotbar, Packet.EntitySpawn, Packet.EntityUpdate,
        Packet.EntityRemove, Packet.UseItemRequest, Packet.UseItemResult, Packet.UseBlockRequest,
        Packet.UseBlockResult, Packet.RespawnPointUpdate, Packet.CommandCatalog,
        Packet.CommandFeedback, Packet.CommandSuggestRequest, Packet.CommandSuggestResponse,
        Packet.GameRuleUpdate, Packet.WorldTimeUpdate, Packet.AdvancementUpdate,
        Packet.AdvancementSnapshot, Packet.PlayerExperienceUpdate, Packet.PlayerEffectsUpdate,
        Packet.ContainerEnchant, Packet.ContainerEnchantOffers, Packet.EntityInteractRequest,
        Packet.EntityInteractResult, Packet.VehicleControl, Packet.PlayerMountUpdate,
        Packet.MerchantOpenRequest, Packet.MerchantOpen, Packet.MerchantSelect,
        Packet.MerchantTrade, Packet.MerchantUpdate, Packet.MerchantClose,
        Packet.MerchantReject, Packet.RaidUpdate, Packet.MerchantOpenRejected {

    int id();

    /** {@code C->S} 请求服务端状态；登录前或登录后允许。 */
    record StatusRequest() implements Packet {
        @Override
        public int id() {
            return PacketIds.STATUS_REQUEST;
        }
    }

    /** {@code S->C}服务端状态快照。 */
    record StatusResponse(int protocolVersion, String serverVersion, String motd, int players, int maxPlayers)
            implements Packet {
        public StatusResponse {
            Objects.requireNonNull(serverVersion, "serverVersion");
            Objects.requireNonNull(motd, "motd");
            if (serverVersion.length() > Protocol.MAX_VERSION_STRING_LENGTH) {
                throw new IllegalArgumentException("Server version string too long");
            }
            if (motd.length() > Protocol.MAX_MOTD_LENGTH) {
                throw new IllegalArgumentException("MOTD too long");
            }
            if (players < 0 || maxPlayers < 0) {
                throw new IllegalArgumentException("Player counts must not be negative");
            }
        }

        @Override
        public int id() {
            return PacketIds.STATUS_RESPONSE;
        }
    }

    /** {@code C->S} 登录请求携带协议 magic、版本、用户名和内容指纹。 */
    record Hello(int protocolVersion, String username, String contentFingerprint) implements Packet {
        public Hello {
            Objects.requireNonNull(username, "username");
            Objects.requireNonNull(contentFingerprint, "contentFingerprint");
            if (!ContentFingerprint.isValid(contentFingerprint)) {
                throw new IllegalArgumentException(
                        "contentFingerprint must be 64 lowercase hexadecimal characters");
            }
        }

        @Override
        public int id() {
            return PacketIds.HELLO;
        }
    }

    /** {@code S->C} 接受指定玩家 ID、世界种子、维度和生成登录。 */
    record LoginAccepted(
            long playerId,
            long seed,
            ResourceLocation dimensionId,
            double spawnX,
            double spawnY,
            double spawnZ) implements Packet {
        public LoginAccepted {
            Objects.requireNonNull(dimensionId, "dimensionId");
            requireFinite(spawnX, "spawnX");
            requireFinite(spawnY, "spawnY");
            requireFinite(spawnZ, "spawnZ");
        }

        @Override
        public int id() {
            return PacketIds.LOGIN_ACCEPTED;
        }
    }

    /** {@code S->C} 登录被拒绝，原因是人类可读的。 */
    record LoginRejected(String reason) implements Packet {
        public LoginRejected {
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_MOTD_LENGTH) {
                throw new IllegalArgumentException("Rejection reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.LOGIN_REJECTED;
        }
    }

    /** {@code S->C} 使用必须回显的不透明令牌进行 Keepalive 探测。 */
    record KeepaliveRequest(long token) implements Packet {
        @Override
        public int id() {
            return PacketIds.KEEPALIVE_REQUEST;
        }
    }

    /** {@code C->S} {@link KeepaliveRequest} 令牌的回显。 */
    record KeepaliveResponse(long token) implements Packet {
        @Override
        public int id() {
            return PacketIds.KEEPALIVE_RESPONSE;
        }
    }

    /** {@code S->C} 优雅地断开连接是有原因的。 */
    record Disconnect(String reason) implements Packet {
        public Disconnect {
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_MOTD_LENGTH) {
                throw new IllegalArgumentException("Disconnect reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.DISCONNECT;
        }
    }

    /** {@code C->S} 请求一列区块。 */
    record ChunkRequest(int chunkX, int chunkZ) implements Packet {
        public ChunkRequest {
            requireChunkCoordinate(chunkX, "chunkX");
            requireChunkCoordinate(chunkZ, "chunkZ");
        }

        @Override
        public int id() {
            return PacketIds.CHUNK_REQUEST;
        }
    }

    /** {@code S->C} 完整区块列编码为调色板部分并压缩 zlib。 */
    record ChunkData(int chunkX, int chunkZ, int minY, List<SectionData> sections) implements Packet {
        public ChunkData {
            requireChunkCoordinate(chunkX, "chunkX");
            requireChunkCoordinate(chunkZ, "chunkZ");
            if (minY < -1_000_000 || minY > 1_000_000) {
                throw new IllegalArgumentException("minY out of range: " + minY);
            }
            Objects.requireNonNull(sections, "sections");
            if (sections.isEmpty() || sections.size() > 64) {
                throw new IllegalArgumentException(
                        "Chunk must contain 1..64 sections, got " + sections.size());
            }
            sections = List.copyOf(sections);
        }

        @Override
        public int id() {
            return PacketIds.CHUNK_DATA;
        }

        /** 压缩以西一个 16x16x16 部分的调色板和压缩字。 */
        public record SectionData(List<WireBlockState> palette, int bitsPerEntry, long[] words) {
            public SectionData {
                Objects.requireNonNull(palette, "palette");
                Objects.requireNonNull(words, "words");
                if (palette.isEmpty() || palette.size() > 4096) {
                    throw new IllegalArgumentException(
                            "Palette size must be in [1, 4096], got " + palette.size());
                }
                if (bitsPerEntry < 1 || bitsPerEntry > 12) {
                    throw new IllegalArgumentException(
                            "bitsPerEntry must be in [1, 12], got " + bitsPerEntry);
                }
                if (palette.size() > (1 << bitsPerEntry)) {
                    throw new IllegalArgumentException(
                            "Palette size " + palette.size() + " exceeds capacity for "
                                    + bitsPerEntry + " bits per entry");
                }
                int expectedWords = wordCount(bitsPerEntry);
                if (words.length != expectedWords) {
                    throw new IllegalArgumentException(
                            "Packed words length " + words.length + " does not match expected "
                                    + expectedWords + " for " + bitsPerEntry + " bits per entry");
                }
                palette = List.copyOf(palette);
                words = words.clone();
            }

            @Override
            public long[] words() {
                return words.clone();
            }

            public static int wordCount(int bitsPerEntry) {
                int valuesPerWord = Long.SIZE / bitsPerEntry;
                return (4096 + valuesPerWord - 1) / valuesPerWord;
            }
        }
    }

    /** {@code S->C} 单个方块状态在世界坐标处变化。 */
    record BlockChange(int x, int y, int z, WireBlockState state) implements Packet {
        public BlockChange {
            Objects.requireNonNull(state, "state");
        }

        @Override
        public int id() {
            return PacketIds.BLOCK_CHANGE;
        }
    }

    /** {@code S->C} 玩家加入且可见的通知。 */
    record PlayerJoin(long playerId, String username, double x, double y, double z, float yaw, float pitch)
            implements Packet {
        public PlayerJoin {
            Objects.requireNonNull(username, "username");
            requireFinite(x, "x");
            requireFinite(y, "y");
            requireFinite(z, "z");
            requireFinite(yaw, "yaw");
            requireFinite(pitch, "pitch");
        }

        @Override
        public int id() {
            return PacketIds.PLAYER_JOIN;
        }
    }

    /** {@code S->C} 玩家离开的通知。 */
    record PlayerLeave(long playerId) implements Packet {
        @Override
        public int id() {
            return PacketIds.PLAYER_LEAVE;
        }
    }

    /** {@code S->C} 广播玩家的位置和视线方向。 */
    record PlayerMove(long playerId, double x, double y, double z, float yaw, float pitch) implements Packet {
        public PlayerMove {
            requireFinite(x, "x");
            requireFinite(y, "y");
            requireFinite(z, "z");
            requireFinite(yaw, "yaw");
            requireFinite(pitch, "pitch");
        }

        @Override
        public int id() {
            return PacketIds.PLAYER_MOVE;
        }
    }

    /** {@code C->S} 更新发送玩家自己的位置、视线方向、落地与飞行状态。 */
    record ClientMove(
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            boolean onGround,
            boolean flying) implements Packet {
        public ClientMove {
            requireFinite(x, "x");
            requireFinite(y, "y");
            requireFinite(z, "z");
            requireFinite(yaw, "yaw");
            requireFinite(pitch, "pitch");
            if (onGround && flying) {
                throw new IllegalArgumentException("ClientMove cannot be both onGround and flying");
            }
        }

        @Override
        public int id() {
            return PacketIds.CLIENT_MOVE;
        }
    }

    /** {@code S->C} 使用发送者的用户名进行聊天广播。 */
    record ChatMessage(String sender, String message) implements Packet {
        public ChatMessage {
            Objects.requireNonNull(sender, "sender");
            Objects.requireNonNull(message, "message");
            if (sender.length() > Protocol.MAX_USERNAME_WIRE_LENGTH) {
                throw new IllegalArgumentException("Chat sender too long");
            }
            if (message.length() > Protocol.MAX_CHAT_LENGTH) {
                throw new IllegalArgumentException("Chat message too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.CHAT_MESSAGE;
        }
    }

    /** {@code C->S}客户端提交的聊天消息；发送者由服务端指定。 */
    record ChatSend(String message) implements Packet {
        public ChatSend {
            Objects.requireNonNull(message, "message");
            if (message.length() > Protocol.MAX_CHAT_LENGTH) {
                throw new IllegalArgumentException("Chat message too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.CHAT_SEND;
        }
    }

    /** {@code S->C} 完整权威玩家盘点快照。 */
    record InventorySnapshot(long revision, int heldSlot, List<WireSlot> slots) implements Packet {
        public InventorySnapshot {
            requireRevision(revision);
            requireHeldSlot(heldSlot);
            Objects.requireNonNull(slots, "slots");
            if (slots.isEmpty() || slots.size() > Protocol.MAX_INVENTORY_SLOTS) {
                throw new IllegalArgumentException(
                        "Inventory slot count must be in [1, " + Protocol.MAX_INVENTORY_SLOTS
                                + "], got " + slots.size());
            }
            slots = List.copyOf(slots);
        }

        @Override
        public int id() {
            return PacketIds.INVENTORY_SNAPSHOT;
        }
    }

    /** {@code C->S} 请求选择 {@code [0, 8]} 中的快捷栏槽位。 */
    record HeldSlot(int index) implements Packet {
        public HeldSlot {
            requireHeldSlot(index);
        }

        @Override
        public int id() {
            return PacketIds.HELD_SLOT;
        }
    }

    /** {@code S->C} 权威播放玩家选择的热键槽位。 */
    record HeldSlotUpdate(long playerId, long revision, int heldSlot) implements Packet {
        public HeldSlotUpdate {
            requireRevision(revision);
            requireHeldSlot(heldSlot);
        }

        @Override
        public int id() {
            return PacketIds.HELD_SLOT_UPDATE;
        }
    }

    /** {@code C->S} 请求中断或放置带有序列 id 的方块以进行结果关联。 */
    record BlockEditRequest(
            long sequenceId,
            BlockEditAction action,
            BlockPos target,
            int face,
            int hotbarSlot,
            WireBlockState expectedState) implements Packet {
        public BlockEditRequest {
            Objects.requireNonNull(action, "action");
            Objects.requireNonNull(target, "target");
            if (face < 0 || face > 5) {
                throw new IllegalArgumentException("face must be in [0, 5], got " + face);
            }
            if (hotbarSlot < 0 || hotbarSlot >= Protocol.HOTBAR_SIZE) {
                throw new IllegalArgumentException(
                        "hotbarSlot must be in [0, " + (Protocol.HOTBAR_SIZE - 1) + "], got " + hotbarSlot);
            }
        }

        @Override
        public int id() {
            return PacketIds.BLOCK_EDIT_REQUEST;
        }
    }

    /** {@code S->C} 方块编辑请求的结果，可选具有权威方块状态。 */
    record BlockEditResult(
            long sequenceId,
            boolean accepted,
            String reason,
            WireBlockState correctedState) implements Packet {
        public BlockEditResult {
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_EDIT_REASON_LENGTH) {
                throw new IllegalArgumentException("Block edit reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.BLOCK_EDIT_RESULT;
        }
    }

    /** {@code S->C} 增量权威变更一份库存槽位。 */
    record InventoryUpdate(long revision, int slotIndex, WireSlot slot) implements Packet {
        public InventoryUpdate {
            requireRevision(revision);
            if (slotIndex < 0 || slotIndex >= Protocol.MAX_INVENTORY_SLOTS) {
                throw new IllegalArgumentException(
                        "slotIndex must be in [0, " + (Protocol.MAX_INVENTORY_SLOTS - 1) + "], got " + slotIndex);
            }
            Objects.requireNonNull(slot, "slot");
        }

        @Override
        public int id() {
            return PacketIds.INVENTORY_UPDATE;
        }
    }

    /** {@code S->C} 权威玩家生存状态播出。 */
    record PlayerSurvivalUpdate(
            long playerId,
            long revision,
            double health,
            int food,
            float saturation,
            float exhaustion,
            int airSupply,
            boolean dead) implements Packet {
        public PlayerSurvivalUpdate {
            requireRevision(revision);
            requireFinite(health, "health");
            if (health < 0.0 || health > Protocol.MAX_HEALTH) {
                throw new IllegalArgumentException("health must be in [0, 20], got " + health);
            }
            if (food < 0 || food > Protocol.MAX_FOOD) {
                throw new IllegalArgumentException("food must be in [0, 20], got " + food);
            }
            requireFinite(saturation, "saturation");
            if (saturation < 0.0f || saturation > Protocol.MAX_SATURATION) {
                throw new IllegalArgumentException("saturation must be in [0, 20], got " + saturation);
            }
            requireFinite(exhaustion, "exhaustion");
            if (exhaustion < 0.0f) {
                throw new IllegalArgumentException("exhaustion must be non-negative, got " + exhaustion);
            }
            if (airSupply < 0 || airSupply > Protocol.MAX_AIR_SUPPLY) {
                throw new IllegalArgumentException("airSupply must be in [0, 300], got " + airSupply);
            }
            if (dead && health != 0.0) {
                throw new IllegalArgumentException("dead players must have health 0");
            }
            if (!dead && health == 0.0) {
                throw new IllegalArgumentException("health 0 requires dead=true");
            }
        }

        @Override
        public int id() {
            return PacketIds.PLAYER_SURVIVAL_UPDATE;
        }
    }

    /** {@code S->C} 玩家经验值、等级与进度同步。 */
    record PlayerExperienceUpdate(
            long playerId,
            long revision,
            long total,
            int level,
            int progress,
            int requiredForNext) implements Packet {
        public PlayerExperienceUpdate {
            if (playerId < 0) {
                throw new IllegalArgumentException("playerId must not be negative: " + playerId);
            }
            requireRevision(revision);
            if (total < 0 || total > Experience.MAX_TOTAL) {
                throw new IllegalArgumentException("experience total out of range: " + total);
            }
            if (level != Experience.levelForTotal(total)
                    || progress != Experience.progressForTotal(total)
                    || requiredForNext != Experience.nextLevelCostForTotal(total)) {
                throw new IllegalArgumentException(
                        "experience level/progress does not match total " + total);
            }
        }

        @Override
        public int id() {
            return PacketIds.PLAYER_EXPERIENCE_UPDATE;
        }
    }

    /** {@code S->C} 玩家当前活动状态效果的有序完整快照。 */
    record PlayerEffectsUpdate(long playerId, long revision, List<EffectEntry> effects) implements Packet {
        /** 单个活动状态效果条目。 */
        public record EffectEntry(
                ResourceLocation effectId,
                int durationTicks,
                int amplifier,
                boolean ambient,
                boolean showParticles) {
            public EffectEntry {
                Objects.requireNonNull(effectId, "effectId");
                if (durationTicks < 1 || durationTicks > Protocol.MAX_EFFECT_DURATION_TICKS) {
                    throw new IllegalArgumentException(
                            "effect duration out of range: " + durationTicks);
                }
                if (amplifier < 0 || amplifier > Protocol.MAX_EFFECT_AMPLIFIER) {
                    throw new IllegalArgumentException("effect amplifier out of range: " + amplifier);
                }
            }
        }

        public PlayerEffectsUpdate {
            if (playerId < 0) {
                throw new IllegalArgumentException("playerId must not be negative: " + playerId);
            }
            requireRevision(revision);
            Objects.requireNonNull(effects, "effects");
            if (effects.size() > Protocol.MAX_PLAYER_EFFECTS) {
                throw new IllegalArgumentException(
                        "effects count " + effects.size() + " exceeds "
                                + Protocol.MAX_PLAYER_EFFECTS);
            }
            List<EffectEntry> copy = new ArrayList<>(effects.size());
            java.util.HashSet<ResourceLocation> seen = new java.util.HashSet<>();
            for (EffectEntry entry : effects) {
                Objects.requireNonNull(entry, "effect entry");
                if (!seen.add(entry.effectId())) {
                    throw new IllegalArgumentException(
                            "effects must not contain duplicate effect ids");
                }
                copy.add(entry);
            }
            effects = List.copyOf(copy);
        }

        @Override
        public int id() {
            return PacketIds.PLAYER_EFFECTS_UPDATE;
        }
    }

    /** 死亡后 {@code C->S} 请求在世界生成重生。 */
    record RespawnRequest() implements Packet {
        @Override
        public int id() {
            return PacketIds.RESPAWN_REQUEST;
        }
    }

    /** {@code C->S} 开始或释放一次消耗品使用。 */
    record UseItemRequest(long sequenceId, UseItemAction action, int hotbarSlot) implements Packet {
        public UseItemRequest {
            Objects.requireNonNull(action, "action");
            requireHeldSlot(hotbarSlot);
        }

        @Override
        public int id() {
            return PacketIds.USE_ITEM_REQUEST;
        }
    }

    /** {@code S->C} 权威消耗品使用结果。 */
    record UseItemResult(
            long playerId,
            long sequenceId,
            int hotbarSlot,
            UseItemStatus status,
            int ticksUsed,
            int requiredTicks,
            String reason) implements Packet {
        public UseItemResult {
            if (playerId < 0) {
                throw new IllegalArgumentException("playerId must not be negative: " + playerId);
            }
            Objects.requireNonNull(status, "status");
            requireHeldSlot(hotbarSlot);
            if (ticksUsed < 0 || requiredTicks < 0 || ticksUsed > requiredTicks) {
                throw new IllegalArgumentException(
                        "ticksUsed " + ticksUsed + " and requiredTicks " + requiredTicks
                                + " must satisfy 0 <= ticksUsed <= requiredTicks");
            }
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_EDIT_REASON_LENGTH) {
                throw new IllegalArgumentException("use item reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.USE_ITEM_RESULT;
        }
    }

    /** {@code C->S} 使用或交互一个方块（例如床设置重生点）。 */
    record UseBlockRequest(long sequenceId, BlockPos position) implements Packet {
        public UseBlockRequest {
            Objects.requireNonNull(position, "position");
        }

        @Override
        public int id() {
            return PacketIds.USE_BLOCK_REQUEST;
        }
    }

    /** {@code S->C} 方块使用请求的结果。 */
    record UseBlockResult(long sequenceId, boolean accepted, String reason) implements Packet {
        public UseBlockResult {
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_EDIT_REASON_LENGTH) {
                throw new IllegalArgumentException("use block reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.USE_BLOCK_RESULT;
        }
    }

    /** {@code S->C} 玩家重生点更新；{@code present=false} 表示没有有效重生点。 */
    record RespawnPointUpdate(
            long playerId,
            long revision,
            boolean hasRespawnPoint,
            ResourceLocation dimensionId,
            double x,
            double y,
            double z) implements Packet {
        public RespawnPointUpdate {
            if (playerId < 0) {
                throw new IllegalArgumentException("playerId must not be negative: " + playerId);
            }
            requireRevision(revision);
            if (hasRespawnPoint) {
                Objects.requireNonNull(dimensionId, "dimensionId");
                requireFinite(x, "x");
                requireFinite(y, "y");
                requireFinite(z, "z");
                if (Math.abs(x) > Protocol.MAX_WORLD_COORDINATE
                        || Math.abs(z) > Protocol.MAX_WORLD_COORDINATE) {
                    throw new IllegalArgumentException("respawn coordinates exceed world limit");
                }
            } else if (dimensionId != null) {
                throw new IllegalArgumentException(
                        "dimensionId must be null when no respawn point is present");
            }
        }

        @Override
        public int id() {
            return PacketIds.RESPAWN_POINT_UPDATE;
        }
    }

    /** {@code C->S} 将库存堆栈移至设备槽位（与现有设备进行原子交换）。 */
    record EquipRequest(EquipmentSlot slot, int inventorySlot) implements Packet {
        public EquipRequest {
            Objects.requireNonNull(slot, "slot");
            if (inventorySlot < 0 || inventorySlot >= Protocol.PLAYER_INVENTORY_SIZE) {
                throw new IllegalArgumentException(
                        "inventorySlot must be in [0, " + (Protocol.PLAYER_INVENTORY_SIZE - 1)
                                + "], got " + inventorySlot);
            }
        }

        @Override
        public int id() {
            return PacketIds.EQUIP_REQUEST;
        }
    }

    /** 一名玩家可获得 {@code S->C} 权威装备快照（按 EquipmentSlot 顺序共六件槽位）。 */
    record EquipmentUpdate(long playerId, long revision, List<WireSlot> slots) implements Packet {
        public EquipmentUpdate {
            requireRevision(revision);
            Objects.requireNonNull(slots, "slots");
            if (slots.size() != Protocol.EQUIPMENT_SLOT_COUNT) {
                throw new IllegalArgumentException(
                        "EquipmentUpdate requires exactly " + Protocol.EQUIPMENT_SLOT_COUNT
                                + " slots, got " + slots.size());
            }
            slots = List.copyOf(slots);
        }

        @Override
        public int id() {
            return PacketIds.EQUIPMENT_UPDATE;
        }
    }

    /** {@code C->S} 请求在某个位置开设容器方块实体。 */
    record ContainerOpenRequest(BlockPos position) implements Packet {
        public ContainerOpenRequest {
            Objects.requireNonNull(position, "position");
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_OPEN_REQUEST;
        }
    }

    /** 打开的容器和玩家的光标堆栈的 {@code S->C} 权威快照。 */
    record ContainerOpen(
            long containerId,
            ResourceLocation blockEntityType,
            BlockPos position,
            int slotCount,
            long revision,
            List<WireSlot> slots,
            WireSlot cursor) implements Packet {
        public ContainerOpen {
            requireContainerId(containerId);
            Objects.requireNonNull(blockEntityType, "blockEntityType");
            Objects.requireNonNull(position, "position");
            if (slotCount < 1 || slotCount > Protocol.MAX_CONTAINER_SLOTS) {
                throw new IllegalArgumentException(
                        "slotCount must be in [1, " + Protocol.MAX_CONTAINER_SLOTS + "], got " + slotCount);
            }
            requireRevision(revision);
            Objects.requireNonNull(slots, "slots");
            if (slots.size() != slotCount) {
                throw new IllegalArgumentException(
                        "slots length " + slots.size() + " does not match slotCount " + slotCount);
            }
            Objects.requireNonNull(cursor, "cursor");
            slots = List.copyOf(slots);
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_OPEN;
        }
    }

    /** {@code S->C} 容器公开拒绝并给出理由。 */
    record ContainerOpenRejected(BlockPos position, String reason) implements Packet {
        public ContainerOpenRejected {
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_EDIT_REASON_LENGTH) {
                throw new IllegalArgumentException("Container rejection reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_OPEN_REJECTED;
        }
    }

    /** {@code S->C} 增量更新一个容器库存槽位。 */
    record ContainerSlotUpdate(long containerId, int slotIndex, WireSlot slot, long revision)
            implements Packet {
        public ContainerSlotUpdate {
            requireContainerId(containerId);
            if (slotIndex < 0 || slotIndex >= Protocol.MAX_CONTAINER_SLOTS) {
                throw new IllegalArgumentException(
                        "slotIndex must be in [0, " + (Protocol.MAX_CONTAINER_SLOTS - 1)
                                + "], got " + slotIndex);
            }
            Objects.requireNonNull(slot, "slot");
            requireRevision(revision);
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_SLOT_UPDATE;
        }
    }

    /** 为查看容器的玩家更新 {@code S->C} 光标堆栈。 */
    record ContainerCursorUpdate(long containerId, WireSlot cursor) implements Packet {
        public ContainerCursorUpdate {
            requireContainerId(containerId);
            Objects.requireNonNull(cursor, "cursor");
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_CURSOR_UPDATE;
        }
    }

    /** {@code C->S} 容器单击发件人当前打开的容器修订版。 */
    record ContainerClick(
            long containerId,
            long revision,
            int slotIndex,
            int button,
            ContainerClickMode mode) implements Packet {
        public ContainerClick {
            requireContainerId(containerId);
            requireRevision(revision);
            if (slotIndex < 0 || slotIndex >= Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE) {
                throw new IllegalArgumentException(
                        "slotIndex must be in [0, " + (Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE - 1)
                                + "], got " + slotIndex);
            }
            if (button < 0 || button > 1) {
                throw new IllegalArgumentException("button must be 0 or 1, got " + button);
            }
            Objects.requireNonNull(mode, "mode");
            if (button != mode.requiredButton()) {
                throw new IllegalArgumentException(
                        "button " + button + " is invalid for mode " + mode + " (expected "
                                + mode.requiredButton() + ")");
            }
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_CLICK;
        }
    }

    /** {@code S->C} 拒绝容器点击而不发生突变。 */
    record ContainerReject(
            long containerId,
            long revision,
            int slotIndex,
            String reason) implements Packet {
        public ContainerReject {
            if (containerId < 0) {
                throw new IllegalArgumentException("containerId must not be negative");
            }
            requireRevision(revision);
            if (slotIndex < 0 || slotIndex >= Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE) {
                throw new IllegalArgumentException(
                        "slotIndex must be in [0, " + (Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE - 1)
                                + "], got " + slotIndex);
            }
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_EDIT_REASON_LENGTH) {
                throw new IllegalArgumentException("Container rejection reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_REJECT;
        }
    }

    /** {@code both} 容器关闭请求或通知。 */
    record ContainerClose(long containerId, String reason) implements Packet {
        public ContainerClose {
            if (containerId < 0) {
                throw new IllegalArgumentException("containerId must not be negative");
            }
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_EDIT_REASON_LENGTH) {
                throw new IllegalArgumentException("Container close reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_CLOSE;
        }
    }

    /** {@code C->S} 一次拖拽手势分配光标物品到有序槽位集合。 */
    record ContainerDrag(long containerId, long revision, int button, List<Integer> slots)
            implements Packet {
        public ContainerDrag {
            requireContainerId(containerId);
            requireRevision(revision);
            if (button < 0 || button > 1) {
                throw new IllegalArgumentException("button must be 0 or 1, got " + button);
            }
            Objects.requireNonNull(slots, "slots");
            if (slots.isEmpty() || slots.size() > Protocol.MAX_CONTAINER_DRAG_SLOTS) {
                throw new IllegalArgumentException(
                        "slots size must be in [1, " + Protocol.MAX_CONTAINER_DRAG_SLOTS
                                + "], got " + slots.size());
            }
            Set<Integer> seen = new HashSet<>();
            for (Integer slot : slots) {
                if (slot == null || slot < 0 || slot >= Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE) {
                    throw new IllegalArgumentException(
                            "drag slot " + slot + " outside [0, "
                                    + (Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE - 1) + "]");
                }
                if (!seen.add(slot)) {
                    throw new IllegalArgumentException("Duplicate drag slot " + slot);
                }
            }
            slots = List.copyOf(slots);
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_DRAG;
        }
    }

    /** {@code C->S} 丢弃光标或某个槽位中的一件/整组物品。 */
    record ContainerDrop(long containerId, long revision, int slotIndex, boolean all)
            implements Packet {
        public ContainerDrop {
            requireContainerId(containerId);
            requireRevision(revision);
            if (slotIndex < -1 || slotIndex >= Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE) {
                throw new IllegalArgumentException(
                        "slotIndex must be -1 or in [0, "
                                + (Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE - 1)
                                + "], got " + slotIndex);
            }
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_DROP;
        }
    }

    /** {@code C->S} 选择切石机结果物品。 */
    record ContainerSelect(long containerId, long revision, ResourceLocation resultItem)
            implements Packet {
        public ContainerSelect {
            requireContainerId(containerId);
            requireRevision(revision);
            Objects.requireNonNull(resultItem, "resultItem");
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_SELECT;
        }
    }

    /** {@code C->S} 数字键快捷栏交换：把悬停槽位与玩家快捷栏槽位交换。 */
    record ContainerSwapHotbar(long containerId, long revision, int slotIndex, int hotbarSlot)
            implements Packet {
        public ContainerSwapHotbar {
            requireContainerId(containerId);
            requireRevision(revision);
            if (slotIndex < 0 || slotIndex >= Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE) {
                throw new IllegalArgumentException(
                        "slotIndex must be in [0, "
                                + (Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE - 1)
                                + "], got " + slotIndex);
            }
            if (hotbarSlot < 0 || hotbarSlot >= Protocol.HOTBAR_SIZE) {
                throw new IllegalArgumentException(
                        "hotbarSlot must be in [0, " + (Protocol.HOTBAR_SIZE - 1)
                                + "], got " + hotbarSlot);
            }
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_SWAP_HOTBAR;
        }
    }

    /** {@code S->C} 实体对客户端可见。 */
    record EntitySpawn(
            int entityId,
            ResourceLocation entityType,
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            double velocityX,
            double velocityY,
            double velocityZ,
            double health,
            double maxHealth,
            int flags,
            WireSlot itemStack) implements Packet {
        public EntitySpawn {
            requireEntityId(entityId);
            Objects.requireNonNull(entityType, "entityType");
            requireFinite(x, "x");
            requireFinite(y, "y");
            requireFinite(z, "z");
            requireFinite(yaw, "yaw");
            requireFinite(pitch, "pitch");
            requireFinite(velocityX, "velocityX");
            requireFinite(velocityY, "velocityY");
            requireFinite(velocityZ, "velocityZ");
            requireFinite(health, "health");
            requireFinite(maxHealth, "maxHealth");
            if (health < 0.0) {
                throw new IllegalArgumentException("health must not be negative");
            }
            if (!(maxHealth > 0.0)) {
                throw new IllegalArgumentException("maxHealth must be positive");
            }
            if (health > maxHealth) {
                throw new IllegalArgumentException("health must not exceed maxHealth");
            }
            requireEntityFlags(flags);
            Objects.requireNonNull(itemStack, "itemStack");
        }

        @Override
        public int id() {
            return PacketIds.ENTITY_SPAWN;
        }
    }

    /** {@code S->C} 将实体状态更改为已经的生成实体。 */
    record EntityUpdate(
            int entityId,
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            double velocityX,
            double velocityY,
            double velocityZ,
            double health,
            int flags,
            int itemCount) implements Packet {
        public EntityUpdate {
            requireEntityId(entityId);
            requireFinite(x, "x");
            requireFinite(y, "y");
            requireFinite(z, "z");
            requireFinite(yaw, "yaw");
            requireFinite(pitch, "pitch");
            requireFinite(velocityX, "velocityX");
            requireFinite(velocityY, "velocityY");
            requireFinite(velocityZ, "velocityZ");
            requireFinite(health, "health");
            if (health < 0.0) {
                throw new IllegalArgumentException("health must not be negative");
            }
            requireEntityFlags(flags);
            if (itemCount < 0 || itemCount > Protocol.MAX_ENTITY_ITEM_COUNT) {
                throw new IllegalArgumentException(
                        "itemCount must be in [0, " + Protocol.MAX_ENTITY_ITEM_COUNT + "], got " + itemCount);
            }
        }

        @Override
        public int id() {
            return PacketIds.ENTITY_UPDATE;
        }
    }

    /** {@code S->C} 实体已移除（消失或离开可见范围）。 */
    record EntityRemove(int entityId, String reason) implements Packet {
        public EntityRemove {
            requireEntityId(entityId);
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_ENTITY_REASON_LENGTH) {
                throw new IllegalArgumentException("Entity removal reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.ENTITY_REMOVE;
        }
    }

    /** {@code C->S} 请求与实体交互、骑乘、下马或打开其库存。 */
    record EntityInteractRequest(long sequenceId, int entityId, EntityInteractAction action)
            implements Packet {
        public EntityInteractRequest {
            if (sequenceId < 0) {
                throw new IllegalArgumentException("sequenceId must not be negative");
            }
            requireEntityId(entityId);
            Objects.requireNonNull(action, "action");
        }

        @Override
        public int id() {
            return PacketIds.ENTITY_INTERACT_REQUEST;
        }
    }

    /** {@code S->C} 实体交互请求结果。 */
    record EntityInteractResult(long sequenceId, boolean accepted, String reason) implements Packet {
        public EntityInteractResult {
            if (sequenceId < 0) {
                throw new IllegalArgumentException("sequenceId must not be negative");
            }
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_EDIT_REASON_LENGTH) {
                throw new IllegalArgumentException("Entity interact reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.ENTITY_INTERACT_RESULT;
        }
    }

    /** {@code C->S} 骑乘玩家每刻发送的载具控制输入；分量限制在 [-1, 1]。 */
    record VehicleControl(int entityId, float forward, float strafe, boolean jumping)
            implements Packet {
        public VehicleControl {
            requireEntityId(entityId);
            requireFinite(forward, "forward");
            requireFinite(strafe, "strafe");
            if (forward < -1.0f || forward > 1.0f || strafe < -1.0f || strafe > 1.0f) {
                throw new IllegalArgumentException(
                        "Vehicle control components must be in [-1, 1]");
            }
        }

        @Override
        public int id() {
            return PacketIds.VEHICLE_CONTROL;
        }
    }

    /**
     * {@code S->C} 玩家骑乘状态。{@code vehicleEntityId == 0} 表示未骑乘；{@code seat} 为座位序号。
     */
    record PlayerMountUpdate(
            long playerId, long revision, int vehicleEntityId, int seat) implements Packet {
        public PlayerMountUpdate {
            if (playerId < 0) {
                throw new IllegalArgumentException("playerId must not be negative");
            }
            requireRevision(revision);
            if (vehicleEntityId < 0) {
                throw new IllegalArgumentException("vehicleEntityId must not be negative");
            }
            if (seat < 0 || seat > 1) {
                throw new IllegalArgumentException("seat must be in [0, 1]");
            }
            if (vehicleEntityId == 0 && seat != 0) {
                throw new IllegalArgumentException("unmounted players must use seat 0");
            }
        }

        @Override
        public int id() {
            return PacketIds.PLAYER_MOUNT_UPDATE;
        }
    }


    /** {@code S->C} 命令目录（名称、用法、描述、权限等级及别名）。 */
    record CommandCatalog(long revision, List<CommandInfo> commands) implements Packet {
        public CommandCatalog {
            if (revision < 0) {
                throw new IllegalArgumentException("Command catalog revision must not be negative");
            }
            Objects.requireNonNull(commands, "commands");
            if (commands.size() > Protocol.MAX_COMMAND_ENTRIES) {
                throw new IllegalArgumentException("Too many command entries: " + commands.size());
            }
            commands = List.copyOf(commands);
        }

        public record CommandInfo(
                String name,
                List<String> aliases,
                String usage,
                String description,
                int permissionLevel) {
            public CommandInfo {
                Objects.requireNonNull(name, "name");
                Objects.requireNonNull(aliases, "aliases");
                Objects.requireNonNull(usage, "usage");
                Objects.requireNonNull(description, "description");
                if (name.isBlank() || name.length() > Protocol.MAX_COMMAND_TEXT_LENGTH) {
                    throw new IllegalArgumentException("Invalid command name");
                }
                if (aliases.size() > 16) {
                    throw new IllegalArgumentException("Too many command aliases");
                }
                for (String alias : aliases) {
                    if (alias == null || alias.isBlank() || alias.length() > Protocol.MAX_COMMAND_TEXT_LENGTH) {
                        throw new IllegalArgumentException("Invalid command alias");
                    }
                }
                aliases = List.copyOf(aliases);
                if (usage.length() > Protocol.MAX_COMMAND_TEXT_LENGTH
                        || description.length() > Protocol.MAX_COMMAND_TEXT_LENGTH) {
                    throw new IllegalArgumentException("Command usage or description too long");
                }
                if (permissionLevel < 0 || permissionLevel > 4) {
                    throw new IllegalArgumentException("Command permission level out of range: " + permissionLevel);
                }
            }

        }

        @Override
        public int id() {
            return PacketIds.COMMAND_CATALOG;
        }
    }

    /** {@code S->C} 一条命令执行反馈。 */
    record CommandFeedback(boolean success, String message) implements Packet {
        public CommandFeedback {
            Objects.requireNonNull(message, "message");
            if (message.length() > Protocol.MAX_CHAT_LENGTH) {
                throw new IllegalArgumentException("Command feedback too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.COMMAND_FEEDBACK;
        }
    }

    /** {@code C->S} 命令补全请求。 */
    record CommandSuggestRequest(long sequenceId, String input) implements Packet {
        public CommandSuggestRequest {
            Objects.requireNonNull(input, "input");
            if (input.length() > Protocol.MAX_CHAT_LENGTH) {
                throw new IllegalArgumentException("Command input too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.COMMAND_SUGGEST_REQUEST;
        }
    }

    /** {@code S->C} 命令补全响应。 */
    record CommandSuggestResponse(long sequenceId, String prefix, List<String> suggestions) implements Packet {
        public CommandSuggestResponse {
            Objects.requireNonNull(prefix, "prefix");
            Objects.requireNonNull(suggestions, "suggestions");
            if (prefix.length() > Protocol.MAX_CHAT_LENGTH) {
                throw new IllegalArgumentException("Command suggestion prefix too long");
            }
            if (suggestions.size() > Protocol.MAX_COMMAND_SUGGESTIONS) {
                throw new IllegalArgumentException("Too many command suggestions");
            }
            for (String suggestion : suggestions) {
                if (suggestion == null || suggestion.length() > Protocol.MAX_COMMAND_TEXT_LENGTH) {
                    throw new IllegalArgumentException("Invalid command suggestion");
                }
            }
            suggestions = List.copyOf(suggestions);
        }

        @Override
        public int id() {
            return PacketIds.COMMAND_SUGGEST_RESPONSE;
        }
    }

    /** {@code S->C} 完整游戏规则值快照。 */
    record GameRuleUpdate(long revision, Map<String, String> values) implements Packet {
        public GameRuleUpdate {
            if (revision < 0) {
                throw new IllegalArgumentException("Game rule revision must not be negative");
            }
            Objects.requireNonNull(values, "values");
            if (values.size() > Protocol.MAX_GAME_RULES) {
                throw new IllegalArgumentException("Too many game rules: " + values.size());
            }
            for (Map.Entry<String, String> entry : values.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isBlank()
                        || entry.getKey().length() > 64
                        || entry.getValue() == null || entry.getValue().length() > 64) {
                    throw new IllegalArgumentException("Invalid game rule entry");
                }
            }
            values = Map.copyOf(values);
        }

        @Override
        public int id() {
            return PacketIds.GAME_RULE_UPDATE;
        }
    }

    /** {@code S->C} 世界昼夜时间与天气同步。 */
    record WorldTimeUpdate(long timeOfDay, String weather, int weatherTicksRemaining) implements Packet {
        public WorldTimeUpdate {
            Objects.requireNonNull(weather, "weather");
            if (timeOfDay < 0 || timeOfDay >= 24_000L) {
                throw new IllegalArgumentException("timeOfDay must be in [0, 24000), got " + timeOfDay);
            }
            if (weatherTicksRemaining < 0 || weatherTicksRemaining > 1_000_000) {
                throw new IllegalArgumentException(
                        "weatherTicksRemaining must be in [0, 1000000], got " + weatherTicksRemaining);
            }
            if (weather.length() > 32) {
                throw new IllegalArgumentException("Weather name too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.WORLD_TIME_UPDATE;
        }
    }

    /** {@code S->C} 单个进度解锁/撤销更新。 */
    record AdvancementUpdate(long revision, ResourceLocation advancementId, boolean completed) implements Packet {
        public AdvancementUpdate {
            if (revision < 0) {
                throw new IllegalArgumentException("Advancement revision must not be negative");
            }
            Objects.requireNonNull(advancementId, "advancementId");
        }

        @Override
        public int id() {
            return PacketIds.ADVANCEMENT_UPDATE;
        }
    }

    /** {@code S->C} 当前玩家已完成进度快照。 */
    record AdvancementSnapshot(long revision, List<ResourceLocation> completed) implements Packet {
        public AdvancementSnapshot {
            if (revision < 0) {
                throw new IllegalArgumentException("Advancement revision must not be negative");
            }
            Objects.requireNonNull(completed, "completed");
            if (completed.size() > Protocol.MAX_ADVANCEMENT_ENTRIES) {
                throw new IllegalArgumentException("Too many completed advancements");
            }
            for (ResourceLocation id : completed) {
                Objects.requireNonNull(id, "completed advancement id");
            }
            completed = List.copyOf(completed);
        }

        @Override
        public int id() {
            return PacketIds.ADVANCEMENT_SNAPSHOT;
        }
    }

    private static void requireContainerId(long containerId) {
        if (containerId <= 0) {
            throw new IllegalArgumentException("containerId must be positive: " + containerId);
        }
    }

    private static void requireEntityId(int entityId) {
        if (entityId < 0) {
            throw new IllegalArgumentException("entityId must not be negative: " + entityId);
        }
    }

    private static void requireEntityFlags(int flags) {
        if (flags < 0 || flags > 0xFF) {
            throw new IllegalArgumentException("entity flags must be in [0, 255], got " + flags);
        }
    }

    private static void requireRevision(long revision) {
        if (revision < 0) {
            throw new IllegalArgumentException("Inventory revision must not be negative: " + revision);
        }
    }

    /** {@code S->C} 附魔台当前候选附魔与选中项的有序快照。 */
    record ContainerEnchantOffers(
            long containerId,
            long revision,
            List<OfferEntry> offers,
            int selectedIndex) implements Packet {
        public record OfferEntry(ResourceLocation enchantment, int level, int cost) {
            public OfferEntry {
                Objects.requireNonNull(enchantment, "enchantment");
                if (level < 1 || level > 255) {
                    throw new IllegalArgumentException("enchant offer level out of range: " + level);
                }
                if (cost < 1 || cost > 255) {
                    throw new IllegalArgumentException("enchant offer cost out of range: " + cost);
                }
            }
        }

        public ContainerEnchantOffers {
            requireContainerId(containerId);
            requireRevision(revision);
            Objects.requireNonNull(offers, "offers");
            if (offers.size() > Protocol.MAX_ENCHANT_OFFERS) {
                throw new IllegalArgumentException(
                        "offers count " + offers.size() + " exceeds " + Protocol.MAX_ENCHANT_OFFERS);
            }
            if (selectedIndex < -1 || selectedIndex >= offers.size()) {
                throw new IllegalArgumentException("selectedIndex out of range: " + selectedIndex);
            }
            offers = List.copyOf(offers);
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_ENCHANT_OFFERS;
        }
    }

    /** {@code C->S} 在附魔台菜单选择一个候选附魔。 */
    record ContainerEnchant(long containerId, long revision, int offerIndex) implements Packet {
        public ContainerEnchant {
            requireContainerId(containerId);
            requireRevision(revision);
            if (offerIndex < 0 || offerIndex >= Protocol.MAX_ENCHANT_OFFERS) {
                throw new IllegalArgumentException(
                        "offerIndex must be in [0, " + (Protocol.MAX_ENCHANT_OFFERS - 1)
                                + "], got " + offerIndex);
            }
        }

        @Override
        public int id() {
            return PacketIds.CONTAINER_ENCHANT;
        }
    }

    /** 一条商人交易报价的线上快照；计数为服务端按声望与需求计算后的当前价格。 */
    record MerchantOfferEntry(
            WireSlot inputA, int costA,
            WireSlot inputB, int costB,
            WireSlot output,
            int maxUses, int uses, int xp, boolean outOfStock) {
        public MerchantOfferEntry {
            Objects.requireNonNull(inputA, "inputA");
            Objects.requireNonNull(inputB, "inputB");
            Objects.requireNonNull(output, "output");
            if (inputA.isEmpty() || output.isEmpty()) {
                throw new IllegalArgumentException("Merchant offer inputs/output must not be empty");
            }
            if (costA < 1 || costA > Protocol.MAX_TRADE_INPUT_COUNT) {
                throw new IllegalArgumentException("Merchant offer costA out of range: " + costA);
            }
            if (inputB.isEmpty()) {
                if (costB != 0) {
                    throw new IllegalArgumentException("Empty second input must have costB 0");
                }
            } else if (costB < 1 || costB > Protocol.MAX_TRADE_INPUT_COUNT) {
                throw new IllegalArgumentException("Merchant offer costB out of range: " + costB);
            }
            if (maxUses < 1 || maxUses > Protocol.MAX_TRADE_USES) {
                throw new IllegalArgumentException("Merchant offer maxUses out of range: " + maxUses);
            }
            if (uses < 0 || uses > maxUses) {
                throw new IllegalArgumentException("Merchant offer uses out of range: " + uses);
            }
            if (xp < 0 || xp > Protocol.MAX_TRADE_XP) {
                throw new IllegalArgumentException("Merchant offer xp out of range: " + xp);
            }
            if (outOfStock != (uses >= maxUses)) {
                throw new IllegalArgumentException("Merchant offer outOfStock inconsistent with uses");
            }
        }
    }

    /** {@code C->S} 请求与实体商人打开交易界面。 */
    record MerchantOpenRequest(int entityId) implements Packet {
        public MerchantOpenRequest {
            requireEntityId(entityId);
        }

        @Override
        public int id() {
            return PacketIds.MERCHANT_OPEN_REQUEST;
        }
    }

    /** {@code S->C} 交易界面打开与完整报价快照。 */
    record MerchantOpen(
            long tradeId,
            int entityId,
            ResourceLocation profession,
            int level,
            int xp,
            int reputation,
            long revision,
            List<MerchantOfferEntry> offers,
            int selectedIndex) implements Packet {
        public MerchantOpen {
            requireContainerId(tradeId);
            requireEntityId(entityId);
            Objects.requireNonNull(profession, "profession");
            if (level < Protocol.MIN_MERCHANT_LEVEL || level > Protocol.MAX_MERCHANT_LEVEL) {
                throw new IllegalArgumentException("Merchant level out of range: " + level);
            }
            if (xp < 0 || xp > Protocol.MAX_MERCHANT_XP) {
                throw new IllegalArgumentException("Merchant xp out of range: " + xp);
            }
            if (reputation < -Protocol.MAX_MERCHANT_REPUTATION
                    || reputation > Protocol.MAX_MERCHANT_REPUTATION) {
                throw new IllegalArgumentException("Merchant reputation out of range: " + reputation);
            }
            requireRevision(revision);
            Objects.requireNonNull(offers, "offers");
            if (offers.size() > Protocol.MAX_MERCHANT_OFFERS) {
                throw new IllegalArgumentException("Too many merchant offers: " + offers.size());
            }
            if (selectedIndex < -1 || selectedIndex >= offers.size()) {
                throw new IllegalArgumentException("selectedIndex out of range: " + selectedIndex);
            }
            offers = List.copyOf(offers);
        }

        @Override
        public int id() {
            return PacketIds.MERCHANT_OPEN;
        }
    }

    /** {@code C->S} 选择交易列表中的报价。 */
    record MerchantSelect(long tradeId, long revision, int offerIndex) implements Packet {
        public MerchantSelect {
            requireContainerId(tradeId);
            requireRevision(revision);
            if (offerIndex < 0 || offerIndex >= Protocol.MAX_MERCHANT_OFFERS) {
                throw new IllegalArgumentException("offerIndex out of range: " + offerIndex);
            }
        }

        @Override
        public int id() {
            return PacketIds.MERCHANT_SELECT;
        }
    }

    /** {@code C->S} 执行选定报价的单次或 Shift 批量交易。 */
    record MerchantTrade(long tradeId, long revision, int offerIndex, boolean shift) implements Packet {
        public MerchantTrade {
            requireContainerId(tradeId);
            requireRevision(revision);
            if (offerIndex < 0 || offerIndex >= Protocol.MAX_MERCHANT_OFFERS) {
                throw new IllegalArgumentException("offerIndex out of range: " + offerIndex);
            }
        }

        @Override
        public int id() {
            return PacketIds.MERCHANT_TRADE;
        }
    }

    /** {@code S->C} 商人报价或选中项的权威更新。 */
    record MerchantUpdate(
            long tradeId,
            long revision,
            ResourceLocation profession,
            int level,
            int xp,
            int reputation,
            List<MerchantOfferEntry> offers,
            int selectedIndex) implements Packet {
        public MerchantUpdate {
            requireContainerId(tradeId);
            requireRevision(revision);
            Objects.requireNonNull(profession, "profession");
            if (level < Protocol.MIN_MERCHANT_LEVEL || level > Protocol.MAX_MERCHANT_LEVEL) {
                throw new IllegalArgumentException("Merchant level out of range: " + level);
            }
            if (xp < 0 || xp > Protocol.MAX_MERCHANT_XP) {
                throw new IllegalArgumentException("Merchant xp out of range: " + xp);
            }
            if (reputation < -Protocol.MAX_MERCHANT_REPUTATION
                    || reputation > Protocol.MAX_MERCHANT_REPUTATION) {
                throw new IllegalArgumentException("Merchant reputation out of range: " + reputation);
            }
            Objects.requireNonNull(offers, "offers");
            if (offers.size() > Protocol.MAX_MERCHANT_OFFERS) {
                throw new IllegalArgumentException("Too many merchant offers: " + offers.size());
            }
            if (selectedIndex < -1 || selectedIndex >= offers.size()) {
                throw new IllegalArgumentException("selectedIndex out of range: " + selectedIndex);
            }
            offers = List.copyOf(offers);
        }

        @Override
        public int id() {
            return PacketIds.MERCHANT_UPDATE;
        }
    }

    /** 双向交易界面关闭通知。 */
    record MerchantClose(long tradeId, String reason) implements Packet {
        public MerchantClose {
            requireContainerId(tradeId);
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_MERCHANT_REASON_LENGTH) {
                throw new IllegalArgumentException("Merchant close reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.MERCHANT_CLOSE;
        }
    }

    /** {@code S->C} 交易或选择请求被拒绝且未修改状态。 */
    record MerchantReject(long tradeId, long revision, int offerIndex, String reason) implements Packet {
        public MerchantReject {
            requireContainerId(tradeId);
            requireRevision(revision);
            if (offerIndex < -1 || offerIndex >= Protocol.MAX_MERCHANT_OFFERS) {
                throw new IllegalArgumentException("offerIndex out of range: " + offerIndex);
            }
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_MERCHANT_REASON_LENGTH) {
                throw new IllegalArgumentException("Merchant reject reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.MERCHANT_REJECT;
        }
    }

    /** {@code S->C} 打开交易界面被拒绝。 */
    record MerchantOpenRejected(int entityId, String reason) implements Packet {
        public MerchantOpenRejected {
            requireEntityId(entityId);
            Objects.requireNonNull(reason, "reason");
            if (reason.length() > Protocol.MAX_MERCHANT_REASON_LENGTH) {
                throw new IllegalArgumentException("Merchant open reason too long");
            }
        }

        @Override
        public int id() {
            return PacketIds.MERCHANT_OPEN_REJECTED;
        }
    }

    /** 活动袭击同步快照条目。 */
    record RaidEntry(
            long raidId,
            BlockPos center,
            int badOmenLevel,
            int currentWave,
            int totalWaves,
            String status,
            int raidersAlive,
            int defendersAlive,
            double totalHealth,
            long durationTicks,
            double radius) {
        public RaidEntry {
            if (raidId <= 0L) {
                throw new IllegalArgumentException("raidId must be positive");
            }
            Objects.requireNonNull(center, "center");
            if (badOmenLevel < 1 || badOmenLevel > 5) {
                throw new IllegalArgumentException("badOmenLevel out of range: " + badOmenLevel);
            }
            if (totalWaves < 1 || totalWaves > Protocol.MAX_RAID_WAVES) {
                throw new IllegalArgumentException("totalWaves out of range: " + totalWaves);
            }
            if (currentWave < 1 || currentWave > totalWaves) {
                throw new IllegalArgumentException("currentWave out of range: " + currentWave);
            }
            Objects.requireNonNull(status, "status");
            if (!Set.of("PREPARING", "ACTIVE", "VICTORY", "DEFEAT").contains(status)) {
                throw new IllegalArgumentException("Unknown raid status: " + status);
            }
            if (raidersAlive < 0 || raidersAlive > 512 || defendersAlive < 0 || defendersAlive > 4096) {
                throw new IllegalArgumentException("Raid counter out of range");
            }
            requireFinite(totalHealth, "totalHealth");
            if (totalHealth < 0.0) {
                throw new IllegalArgumentException("totalHealth must not be negative");
            }
            if (durationTicks < 0L) {
                throw new IllegalArgumentException("durationTicks must not be negative");
            }
            requireFinite(radius, "radius");
            if (radius < 1.0 || radius > Protocol.MAX_RAID_RADIUS) {
                throw new IllegalArgumentException("radius out of range: " + radius);
            }
        }
    }

    /** {@code S->C} 当前活动袭击列表快照；空列表表示没有活动袭击。 */
    record RaidUpdate(long revision, List<RaidEntry> raids) implements Packet {
        public RaidUpdate {
            requireRevision(revision);
            Objects.requireNonNull(raids, "raids");
            if (raids.size() > Protocol.MAX_RAID_ENTRIES) {
                throw new IllegalArgumentException("Too many raid entries: " + raids.size());
            }
            Set<Long> ids = new HashSet<>();
            for (RaidEntry raid : raids) {
                if (raid == null || !ids.add(raid.raidId())) {
                    throw new IllegalArgumentException("Duplicate or null raid entry");
                }
            }
            raids = List.copyOf(raids);
        }

        @Override
        public int id() {
            return PacketIds.RAID_UPDATE;
        }
    }

    private static void requireHeldSlot(int heldSlot) {
        if (heldSlot < 0 || heldSlot >= Protocol.HOTBAR_SIZE) {
            throw new IllegalArgumentException(
                    "heldSlot must be in [0, " + (Protocol.HOTBAR_SIZE - 1) + "], got " + heldSlot);
        }
    }

    private static void requireFinite(double value, String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite: " + value);
        }
    }

    private static void requireFinite(float value, String name) {
        if (!Float.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite: " + value);
        }
    }

    private static void requireChunkCoordinate(int value, String name) {
        if (Math.abs((long) value) > Protocol.MAX_CHUNK_COORDINATE) {
            throw new IllegalArgumentException(
                    name + " " + value + " exceeds maximum chunk coordinate "
                            + Protocol.MAX_CHUNK_COORDINATE);
        }
    }
}
