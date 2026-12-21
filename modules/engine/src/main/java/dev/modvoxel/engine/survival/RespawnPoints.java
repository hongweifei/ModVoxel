package dev.modvoxel.engine.survival;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 床与安全重生点的共享规则。床按方块实体类型语义识别（类型路径为 {@code bed}）
 * 或共享的 {@code modvoxel.base:beds} 标签；重生位置必须位于已加载区块、上方空间
 * 不被碰撞方块或液体阻挡。
 */
public final class RespawnPoints {

    public static final TagKey<Block> BEDS_TAG = TagKey.of(
            Registries.BLOCK, ResourceLocation.of("modvoxel.base", "beds"));
    public static final double PLAYER_WIDTH = 0.6;
    public static final double PLAYER_HEIGHT = 1.8;

    private RespawnPoints() {
    }

    /** 当坐标位于世界高度内且已加载方块具有床语义时返回 true。 */
    public static boolean isBed(World world, BlockPos position) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        BlockState state = world.getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
        if (state == null) {
            return false;
        }
        Optional<ResourceLocation> blockEntity = state.block().settings().blockEntityType();
        if (blockEntity.isPresent() && "bed".equals(blockEntity.get().path())) {
            return true;
        }
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        RegistryKey<Block> key = blocks.keyOf(state.block()).orElse(null);
        return key != null && world.registries().tags().isTagged(BEDS_TAG, key);
    }

    /**
     * 校验床并给出可安全站立的脚部位置；床被阻挡、缺少空间或未加载时返回空。
     */
    public static Optional<Vec3> bedRespawnPoint(World world, BlockPos position) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        if (!isBed(world, position)) {
            return Optional.empty();
        }
        BlockState bedState = world.getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
        if (bedState == null) {
            return Optional.empty();
        }
        double top = bedTop(position, bedState);
        double feetY = position.y() + top;
        Vec3 feet = new Vec3(position.x() + 0.5, feetY, position.z() + 0.5);
        if (!isSafeFeet(world, feet)) {
            return Optional.empty();
        }
        return Optional.of(feet);
    }

    /** 校验候选重生脚部位置是否在已加载且无阻挡的区域。 */
    public static boolean isSafeFeet(World world, Vec3 feet) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(feet, "feet");
        if (!Double.isFinite(feet.x()) || !Double.isFinite(feet.y()) || !Double.isFinite(feet.z())) {
            return false;
        }
        if (Math.abs(feet.x()) > 30_000_000.0 || Math.abs(feet.z()) > 30_000_000.0
                || feet.y() < world.minY() || feet.y() >= world.maxYExclusive() + 64.0) {
            return false;
        }
        double minX = feet.x() - PLAYER_WIDTH / 2.0;
        double maxX = feet.x() + PLAYER_WIDTH / 2.0;
        double minZ = feet.z() - PLAYER_WIDTH / 2.0;
        double maxZ = feet.z() + PLAYER_WIDTH / 2.0;
        // 留出极小容差，允许脚部恰好站在床或地面碰撞顶面上。
        double minY = feet.y() + 1.0e-4;
        double maxY = feet.y() + PLAYER_HEIGHT - 1.0e-4;
        int blockMinX = (int) Math.floor(minX);
        int blockMaxX = (int) Math.floor(maxX);
        int blockMinY = (int) Math.floor(feet.y());
        int blockMaxY = (int) Math.floor(feet.y() + PLAYER_HEIGHT);
        int blockMinZ = (int) Math.floor(minZ);
        int blockMaxZ = (int) Math.floor(maxZ);
        for (int y = blockMinY; y <= blockMaxY; y++) {
            if (!world.containsY(y)) {
                return false;
            }
            for (int x = blockMinX; x <= blockMaxX; x++) {
                for (int z = blockMinZ; z <= blockMaxZ; z++) {
                    BlockState state = world.getLoadedBlockStateOrNull(x, y, z);
                    if (state == null) {
                        return false;
                    }
                    if (state.block().settings().liquid()) {
                        return false;
                    }
                    VoxelShape shape = state.collisionShape();
                    for (VoxelShape.Box box : shape.boxes()) {
                        if (box.maxX() + x <= minX || box.minX() + x >= maxX
                                || box.maxY() + y <= minY || box.minY() + y >= maxY
                                || box.maxZ() + z <= minZ || box.minZ() + z >= maxZ) {
                            continue;
                        }
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static double bedTop(BlockPos position, BlockState state) {
        double top = 0.5625;
        VoxelShape shape = state.collisionShape();
        for (VoxelShape.Box box : shape.boxes()) {
            double centerX = 0.5;
            double centerZ = 0.5;
            if (centerX >= box.minX() && centerX <= box.maxX()
                    && centerZ >= box.minZ() && centerZ <= box.maxZ()) {
                top = Math.max(top, box.maxY());
            }
        }
        return top;
    }
}
