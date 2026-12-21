package dev.modvoxel.engine.redstone;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.engine.block.BlockUseEvent;
import dev.modvoxel.engine.entity.EntityStepEvent;

/**
 * 模组注册的红石元件契约。
 *
 * <p>所有功率查询都必须只依赖已持久化或同步更新的方块状态、方块实体与容器内容，禁止在查询中递归
 * 求值输入，避免反馈环路。方块状态变化、使用、实体踩踏与计划更新由 {@link RedstoneEngine} 统一
 * 调度并分派给对应元件。</p>
 */
public interface RedstoneComponent {

    /** 向 {@code side} 方向输出的弱充能功率，范围 {@code [0, 15]}。 */
    default int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
        return 0;
    }

    /** 向 {@code side} 方向输出的强充能功率，范围 {@code [0, 15]}。 */
    default int strongPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
        return 0;
    }

    /** 向 {@code side} 方向输出的直接信号（用于强充能相邻导电方块），范围 {@code [0, 15]}。 */
    default int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
        return 0;
    }

    /** 邻居变化或方块自身被标记时重新计算元件状态。 */
    default void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
    }

    /** 相邻方块状态变化时立即通知（用于侦测器等边沿检测元件）。 */
    default void onNeighborChanged(
            RedstoneContext context,
            BlockPos position,
            BlockState state,
            BlockPos neighborPosition,
            BlockState neighborState) {
    }

    /** 引擎计划更新到期时调用（已保证位置与方块类型仍匹配）。 */
    default void onScheduledUpdate(RedstoneContext context, BlockPos position, BlockState state) {
        onUpdate(context, position, state);
    }

    /** 玩家或发射器使用方块时调用；返回 true 表示已处理并取消后续交互。 */
    default boolean onUse(RedstoneContext context, BlockUseEvent event) {
        return false;
    }

    /** 实体踩上或经过方块时调用；默认转发到常规更新。 */
    default void onEntityStep(RedstoneContext context, EntityStepEvent event) {
        context.scheduleUpdate(event.position(), event.state().block(), 0L);
    }
}
