package dev.modvoxel.mods.base;

import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.StationInteractions;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

/**
 * 5 槽位漏斗方块实体。每刻按确定性顺序先向朝向容器输送，再尝试从上方容器抽取；成功传输后进入
 * 8 刻冷却。冷却值保存于通用数据键 {@code cooldown}。
 */
final class HopperBlockEntity extends BlockEntity {

    static final int SLOTS = 5;
    static final int COOLDOWN_TICKS = 8;
    static final String KEY_COOLDOWN = "cooldown";

    HopperBlockEntity(BlockEntityType type, BlockPos position) {
        super(type, position);
        if (type.settings().inventorySlots() != SLOTS) {
            throw new IllegalArgumentException(
                    "HopperBlockEntity requires a block entity type with exactly " + SLOTS
                            + " inventory slots, got " + type.settings().inventorySlots());
        }
    }

    @Override
    public void tick(World world, long currentTick) {
        int cooldown = getInt(KEY_COOLDOWN, 0);
        if (cooldown > 0) {
            putInt(KEY_COOLDOWN, cooldown - 1);
            return;
        }
        BlockState state = world.getLoadedBlockStateOrNull(position().x(), position().y(), position().z());
        if (state == null || !RedstoneState.bool(state, "enabled", true)) {
            putInt(KEY_COOLDOWN, 0);
            return;
        }
        boolean moved = push(world, state) || pull(world) || collectItemEntities(world);
        putInt(KEY_COOLDOWN, moved ? COOLDOWN_TICKS : 0);
    }

    /** 收集漏斗正上方可拾取的物品实体，按实体 id 确定性选择第一个。 */
    private boolean collectItemEntities(World world) {
        Aabb area = Aabb.ofBlock(position().above());
        ItemEntity chosen = null;
        for (Entity entity : world.entities()) {
            if (!(entity instanceof ItemEntity candidate) || !candidate.canBePickedUp()) {
                continue;
            }
            if (!candidate.boundingBox().intersects(area)) {
                continue;
            }
            if (chosen == null || candidate.id() < chosen.id()) {
                chosen = candidate;
            }
        }
        if (chosen == null) {
            return false;
        }
        ItemStack remainder = StationInteractions.insertIntoContainer(inventoryOrThrow(), chosen.stack());
        if (remainder.count() == chosen.stack().count()) {
            return false;
        }
        if (remainder.isEmpty()) {
            world.removeEntity(chosen.id());
        } else {
            chosen.setStack(remainder);
        }
        return true;
    }

    private boolean push(World world, BlockState state) {
        Direction facing = RedstoneState.direction(state, "facing", Direction.DOWN);
        BlockPos targetPosition = position().offset(facing);
        BlockEntity target = world.getBlockEntity(targetPosition).orElse(null);
        if (target == null || target == this || !target.hasInventory()) {
            return false;
        }
        Inventory source = inventoryOrThrow();
        Inventory destination = target.inventoryOrThrow();
        for (int slot = 0; slot < source.size(); slot++) {
            ItemStack stack = source.getStack(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack candidate = stack.withCount(1);
            ItemStack remainder = StationInteractions.insertIntoContainer(destination, candidate);
            if (!remainder.isEmpty()) {
                continue;
            }
            source.setStack(slot, stack.shrink(1));
            return true;
        }
        return false;
    }

    private boolean pull(World world) {
        BlockEntity above = world.getBlockEntity(position().above()).orElse(null);
        if (above == null || above == this || !above.hasInventory()) {
            return false;
        }
        Inventory source = above.inventoryOrThrow();
        Inventory destination = inventoryOrThrow();
        for (int slot = 0; slot < source.size(); slot++) {
            ItemStack stack = source.getStack(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack candidate = stack.withCount(1);
            ItemStack remainder = destination.insert(candidate);
            if (!remainder.isEmpty()) {
                continue;
            }
            source.setStack(slot, stack.shrink(1));
            return true;
        }
        return false;
    }

    int cooldown() {
        return getInt(KEY_COOLDOWN, 0);
    }
}
