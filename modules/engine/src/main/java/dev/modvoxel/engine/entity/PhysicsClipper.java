package dev.modvoxel.engine.entity;

import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.world.World;

/**
 * {@link EntityPhysics} 共享的内部扫掠形状裁剪助手：精确的最近命中框裁剪、步骤事件发射和每次移动的小方块-状态缓存。
 */
final class PhysicsClipper {

    static final double EPSILON = 1.0e-9;
    private static final int MAX_BLOCKS_PER_AXIS = 4096;

    private PhysicsClipper() {
    }

    static boolean movedAndClipped(double requested, double applied) {
        return requested != 0.0 && Math.abs(requested - applied) > EPSILON;
    }

    static void emitStepEvent(World world, Entity entity, boolean wasOnGround) {
        Vec3 position = entity.position();
        int blockX = floor(position.x());
        int blockY = floor(position.y() - EPSILON);
        int blockZ = floor(position.z());
        if (wasOnGround && entity.hasLastStep
                && entity.lastStepX == blockX && entity.lastStepY == blockY && entity.lastStepZ == blockZ) {
            return;
        }
        entity.hasLastStep = true;
        entity.lastStepX = blockX;
        entity.lastStepY = blockY;
        entity.lastStepZ = blockZ;
        if (!world.containsY(blockY) || !world.hasEntityStepListeners()) {
            return;
        }
        BlockState state = world.getLoadedBlockStateOrNull(blockX, blockY, blockZ);
        if (state == null) {
            return;
        }
        world.events().post(new EntityStepEvent(world, entity, new BlockPos(blockX, blockY, blockZ), state));
    }

    static void clip(
            World world,
            double boxMinX,
            double boxMinY,
            double boxMinZ,
            double boxMaxX,
            double boxMaxY,
            double boxMaxZ,
            double delta,
            EntityPhysics.Axis axis,
            EntityPhysics.Clip out) {
        out.hit = false;
        if (delta == 0.0) {
            out.delta = 0.0;
            return;
        }
        double sweptMinX = boxMinX + (axis == EntityPhysics.Axis.X ? Math.min(0.0, delta) : 0.0);
        double sweptMaxX = boxMaxX + (axis == EntityPhysics.Axis.X ? Math.max(0.0, delta) : 0.0);
        double sweptMinY = boxMinY + (axis == EntityPhysics.Axis.Y ? Math.min(0.0, delta) : 0.0);
        double sweptMaxY = boxMaxY + (axis == EntityPhysics.Axis.Y ? Math.max(0.0, delta) : 0.0);
        double sweptMinZ = boxMinZ + (axis == EntityPhysics.Axis.Z ? Math.min(0.0, delta) : 0.0);
        double sweptMaxZ = boxMaxZ + (axis == EntityPhysics.Axis.Z ? Math.max(0.0, delta) : 0.0);
        if (Math.abs(sweptMinX) > 30_000_000.0 || Math.abs(sweptMaxX) > 30_000_000.0
                || Math.abs(sweptMinY) > 30_000_000.0 || Math.abs(sweptMaxY) > 30_000_000.0
                || Math.abs(sweptMinZ) > 30_000_000.0 || Math.abs(sweptMaxZ) > 30_000_000.0) {
            throw new IllegalArgumentException("Entity position or movement is outside the supported coordinate range");
        }

        int minBlockX = floor(sweptMinX);
        int maxBlockX = floor(sweptMaxX - EPSILON);
        int minBlockY = floor(sweptMinY);
        int maxBlockY = floor(sweptMaxY - EPSILON);
        int minBlockZ = floor(sweptMinZ);
        int maxBlockZ = floor(sweptMaxZ - EPSILON);
        if ((long) (maxBlockX - minBlockX + 1) > MAX_BLOCKS_PER_AXIS
                || (long) (maxBlockY - minBlockY + 1) > MAX_BLOCKS_PER_AXIS
                || (long) (maxBlockZ - minBlockZ + 1) > MAX_BLOCKS_PER_AXIS) {
            throw new IllegalArgumentException("Entity movement delta is too large to resolve safely: " + delta);
        }

        double clipped = delta;
        for (int blockX = minBlockX; blockX <= maxBlockX; blockX++) {
            for (int blockY = minBlockY; blockY <= maxBlockY; blockY++) {
                if (!world.containsY(blockY)) {
                    continue;
                }
                for (int blockZ = minBlockZ; blockZ <= maxBlockZ; blockZ++) {
                    if (axis == EntityPhysics.Axis.X) {
                        if (!(boxMinY < blockY + 1 && boxMaxY > blockY
                                && boxMinZ < blockZ + 1 && boxMaxZ > blockZ)) {
                            continue;
                        }
                    } else if (axis == EntityPhysics.Axis.Y) {
                        if (!(boxMinX < blockX + 1 && boxMaxX > blockX
                                && boxMinZ < blockZ + 1 && boxMaxZ > blockZ)) {
                            continue;
                        }
                    } else {
                        if (!(boxMinX < blockX + 1 && boxMaxX > blockX
                                && boxMinY < blockY + 1 && boxMaxY > blockY)) {
                            continue;
                        }
                    }
                    BlockState state = cachedBlockState(world, blockX, blockY, blockZ, out);
                    if (state.block().settings().liquid()) {
                        continue;
                    }
                    VoxelShape shape = state.collisionShape();
                    if (shape.isEmpty()) {
                        continue;
                    }
                    if (state.block().settings().scaffolding()
                            && (out.ignoreScaffolding
                            || axis == EntityPhysics.Axis.Y && delta > 0.0 && boxMinY < blockY + 1.0)) {
                        // 脚手架可从下方攀爬；它的顶板仍然
                        // 支持从上方下降的实体。
                        continue;
                    }
                    for (VoxelShape.Box box : shape.boxes()) {
                        double shapeMinX = blockX + box.minX();
                        double shapeMinY = blockY + box.minY();
                        double shapeMinZ = blockZ + box.minZ();
                        double shapeMaxX = blockX + box.maxX();
                        double shapeMaxY = blockY + box.maxY();
                        double shapeMaxZ = blockZ + box.maxZ();
                        double allowed;
                        if (axis == EntityPhysics.Axis.X) {
                            if (!(boxMinY < shapeMaxY && boxMaxY > shapeMinY
                                    && boxMinZ < shapeMaxZ && boxMaxZ > shapeMinZ)) {
                                continue;
                            }
                            allowed = delta > 0.0 ? shapeMinX - boxMaxX : shapeMaxX - boxMinX;
                        } else if (axis == EntityPhysics.Axis.Y) {
                            if (!(boxMinX < shapeMaxX && boxMaxX > shapeMinX
                                    && boxMinZ < shapeMaxZ && boxMaxZ > shapeMinZ)) {
                                continue;
                            }
                            allowed = delta > 0.0 ? shapeMinY - boxMaxY : shapeMaxY - boxMinY;
                        } else {
                            if (!(boxMinX < shapeMaxX && boxMaxX > shapeMinX
                                    && boxMinY < shapeMaxY && boxMaxY > shapeMinY)) {
                                continue;
                            }
                            allowed = delta > 0.0 ? shapeMinZ - boxMaxZ : shapeMaxZ - boxMinZ;
                        }
                        if (delta > 0.0) {
                            if (allowed >= -EPSILON && allowed < clipped) {
                                double candidate = Math.max(0.0, allowed);
                                if (candidate < clipped) {
                                    clipped = candidate;
                                    out.hit = true;
                                    out.hitX = blockX;
                                    out.hitY = blockY;
                                    out.hitZ = blockZ;
                                }
                            }
                        } else {
                            if (allowed <= EPSILON && allowed > clipped) {
                                double candidate = Math.min(0.0, allowed);
                                if (candidate > clipped) {
                                    clipped = candidate;
                                    out.hit = true;
                                    out.hitX = blockX;
                                    out.hitY = blockY;
                                    out.hitZ = blockZ;
                                }
                            }
                        }
                    }
                }
            }
        }
        out.delta = clipped;
    }

    static BlockState cachedBlockState(World world, int x, int y, int z, EntityPhysics.Clip cache) {
        if (cache.cacheState0 != null && cache.cacheX0 == x && cache.cacheY0 == y && cache.cacheZ0 == z) {
            return cache.cacheState0;
        }
        if (cache.cacheState1 != null && cache.cacheX1 == x && cache.cacheY1 == y && cache.cacheZ1 == z) {
            return cache.cacheState1;
        }
        if (cache.cacheState2 != null && cache.cacheX2 == x && cache.cacheY2 == y && cache.cacheZ2 == z) {
            return cache.cacheState2;
        }
        if (cache.cacheState3 != null && cache.cacheX3 == x && cache.cacheY3 == y && cache.cacheZ3 == z) {
            return cache.cacheState3;
        }
        BlockState state = world.getLoadedBlockStateOrNull(x, y, z);
        if (state == null) {
            state = world.emptyState();
        }
        switch (cache.cacheNext) {
            case 0 -> {
                cache.cacheX0 = x;
                cache.cacheY0 = y;
                cache.cacheZ0 = z;
                cache.cacheState0 = state;
            }
            case 1 -> {
                cache.cacheX1 = x;
                cache.cacheY1 = y;
                cache.cacheZ1 = z;
                cache.cacheState1 = state;
            }
            case 2 -> {
                cache.cacheX2 = x;
                cache.cacheY2 = y;
                cache.cacheZ2 = z;
                cache.cacheState2 = state;
            }
            default -> {
                cache.cacheX3 = x;
                cache.cacheY3 = y;
                cache.cacheZ3 = z;
                cache.cacheState3 = state;
            }
        }
        cache.cacheNext = (cache.cacheNext + 1) & 3;
        return state;
    }

    static int floor(double value) {
        return (int) Math.floor(value);
    }
}
