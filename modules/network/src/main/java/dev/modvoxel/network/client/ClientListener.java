package dev.modvoxel.network.client;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.ChunkColumn;

import java.util.List;
import java.util.Map;

/**
 * {@link NetworkClient} 的回调。所有回调都在客户端读取器虚拟线程上按数据包顺序调用，并且在持有客户端状态锁时永远不会调用，因此监听器可以安全地调用 {@link NetworkClient#state()}。监听器抛出的异常会被捕获并报告给
 * stderr，而不会终止阅读器。
 */
public interface ClientListener {

    void onChunkReceived(ChunkColumn chunk);

    void onBlockChanged(BlockPos position, BlockState state);

    void onPlayersChanged(Map<Long, RemotePlayer> players);

    void onChatMessage(String sender, String message);

    void onDisconnected(String reason);

    /** 在客户端应用权威清单快照或槽位更新后触发。 */
    void onInventoryChanged(List<ItemStack> slots, long revision, int heldSlot);

    /** 每次权威举行的-槽位广播都会被解雇，包括其他玩家。 */
    void onHeldSlotChanged(long playerId, int heldSlot);

    /** 将相关的方块编辑结果应用于客户端状态后触发。 */
    void onBlockEditResult(BlockEditOutcome outcome);

    /** 每次权威生存更新都会触发，包括本地播放器和遥控器。 */
    void onSurvivalChanged(long playerId, SurvivalState survival, long revision);

    /** 每次权威设备更新都会被解雇；本地玩家的快照在状态。 */
    void onEquipmentChanged(long playerId, Map<EquipmentSlot, ItemStack> equipment, long revision);

    void onContainerOpened(OpenContainer container);

    void onContainerUpdated(OpenContainer container);

    void onContainerClosed(long containerId, String reason);

    void onContainerOpenRejected(BlockPos position, String reason);

    void onContainerClickRejected(long containerId, int slotIndex, String reason);

    void onEntitySpawn(RemoteEntity entity);

    void onEntityUpdate(RemoteEntity entity);

    void onEntityRemove(int entityId);

    /** 在权威消耗品使用状态更新后触发。 */
    default void onItemUseChanged(ItemUseState state) {
    }

    /** 在权威方块使用请求完成后触发。 */
    default void onBlockUseResult(BlockUseOutcome outcome) {
    }

    /** 在实体交互请求完成后触发。 */
    default void onEntityInteractResult(long sequenceId, boolean accepted, String reason) {
    }

    /** 在权威重生点变化后触发；没有重生点时 {@code respawnPoint} 为 null。 */
    default void onRespawnPointChanged(long playerId, RespawnPoint respawnPoint, long revision) {
    }

    /** 玩家经验值/等级/进度同步后触发。 */
    default void onExperienceChanged(
            long playerId, long total, int level, int progress, int requiredForNext) {
    }

    /** 玩家活动状态效果快照同步后触发。 */
    default void onEffectsChanged(
            long playerId, List<ClientState.EffectState> effects, long revision) {
    }

    /** 玩家骑乘状态同步后触发；{@code vehicleEntityId == 0} 表示未骑乘。 */
    default void onMountChanged(
            long playerId, int vehicleEntityId, int seat, long revision) {
    }

    /** 商人交易界面打开后触发。 */
    default void onTradeOpened(OpenTrade trade) {
    }

    /** 商人报价、等级、经验或选中项更新后触发。 */
    default void onTradeUpdated(OpenTrade trade) {
    }

    /** 商人交易界面关闭后触发。 */
    default void onTradeClosed(long tradeId, String reason) {
    }

    /** 交易或选择被服务端拒绝后触发。 */
    default void onTradeRejected(long tradeId, int offerIndex, String reason) {
    }

    /** 打开交易界面被拒绝后触发。 */
    default void onTradeOpenRejected(int entityId, String reason) {
    }

    /** 活动袭击快照同步后触发；空列表表示没有活动袭击。 */
    default void onRaidsChanged(List<RaidState> raids) {
    }
}
