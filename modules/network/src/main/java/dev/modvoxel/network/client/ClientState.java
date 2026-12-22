package dev.modvoxel.network.client;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkPos;
import dev.modvoxel.network.protocol.Packet;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 客户端状态不可变的快照。地图、列表和区块是快照；缓存的 {@link ChunkColumn} 实例在发布后永远不会被客户端改变，并且应该被消费者视为只读。
 */
public record ClientState(
        boolean connected,
        long playerId,
        String username,
        long seed,
        ResourceLocation dimensionId,
        double spawnX,
        double spawnY,
        double spawnZ,
        Map<Long, RemotePlayer> players,
        Map<BlockPos, BlockState> blockChanges,
        Map<ChunkPos, ChunkColumn> chunks,
        List<ChatEntry> chatMessages,
        String disconnectReason,
        long inventoryRevision,
        int heldSlot,
        List<ItemStack> inventory,
        Map<Long, BlockEditOutcome> editResults,
        BlockEditOutcome lastEditResult,
        long survivalRevision,
        SurvivalState survival,
        Map<Long, SurvivalState> playerSurvival,
        long equipmentRevision,
        Map<EquipmentSlot, ItemStack> equipment,
        OpenContainer openContainer,
        Map<Integer, RemoteEntity> entities,
        ItemUseState itemUse,
        RespawnPoint respawnPoint,
        long respawnRevision,
        BlockUseOutcome lastBlockUse,
        List<Packet.CommandCatalog.CommandInfo> commands,
        Map<String, String> gameRules,
        long gameRulesRevision,
        long timeOfDay,
        String weather,
        int weatherTicksRemaining,
        List<ResourceLocation> completedAdvancements,
        long advancementRevision,
        String lastCommandFeedback,
        boolean lastCommandSuccess,
        long experienceRevision,
        long experienceTotal,
        int experienceLevel,
        int experienceProgress,
        int experienceRequiredForNext,
        long effectsRevision,
        List<EffectState> effects,
        long mountRevision,
        int mountedVehicleId,
        int mountSeat,
        OpenTrade openTrade,
        List<RaidState> raids) {

    public ClientState {
        Objects.requireNonNull(players, "players");
        Objects.requireNonNull(blockChanges, "blockChanges");
        Objects.requireNonNull(chunks, "chunks");
        Objects.requireNonNull(chatMessages, "chatMessages");
        Objects.requireNonNull(inventory, "inventory");
        Objects.requireNonNull(editResults, "editResults");
        Objects.requireNonNull(playerSurvival, "playerSurvival");
        Objects.requireNonNull(equipment, "equipment");
        Objects.requireNonNull(entities, "entities");
        Objects.requireNonNull(commands, "commands");
        Objects.requireNonNull(gameRules, "gameRules");
        Objects.requireNonNull(weather, "weather");
        Objects.requireNonNull(completedAdvancements, "completedAdvancements");
        Objects.requireNonNull(effects, "effects");
        Objects.requireNonNull(raids, "raids");
        raids = List.copyOf(raids);
        if (respawnRevision < 0) {
            throw new IllegalArgumentException("respawnRevision must not be negative");
        }
        if (mountRevision < 0 || mountedVehicleId < 0 || mountSeat < 0) {
            throw new IllegalArgumentException("Mount state must not be negative");
        }
        effects = List.copyOf(effects);
    }

    public boolean usingItem() {
        return itemUse != null && itemUse.active();
    }

    public boolean dead() {
        return survival != null && survival.dead();
    }

    public double health() {
        return survival == null ? 0.0 : survival.health();
    }

    public int food() {
        return survival == null ? 0 : survival.food();
    }

    public long experience() {
        return experienceTotal;
    }

    public int xpLevel() {
        return experienceLevel;
    }

    /** 单个活动状态效果的客户端只读快照。 */
    public record EffectState(
            ResourceLocation effectId,
            int durationTicks,
            int amplifier,
            boolean ambient,
            boolean showParticles) {
        public EffectState {
            Objects.requireNonNull(effectId, "effectId");
            if (durationTicks < 1) {
                throw new IllegalArgumentException("effect duration must be positive");
            }
            if (amplifier < 0) {
                throw new IllegalArgumentException("effect amplifier must not be negative");
            }
        }
    }
}
