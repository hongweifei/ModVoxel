package dev.modvoxel.network.client;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkPos;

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
        BlockUseOutcome lastBlockUse) {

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
        if (respawnRevision < 0) {
            throw new IllegalArgumentException("respawnRevision must not be negative");
        }
    }
}
