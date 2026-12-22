package dev.modvoxel.network.server;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.world.ChunkPos;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.Protocol;

/**
 * 方块编辑、容器、移动和生存共享的纯几何和边界助手。
 */
final class ServerGeometry {

    private static final double SUPPORT_HALF = ServerConstants.PLAYER_WIDTH * 0.5;
    private static final double SUPPORT_INSET = ServerConstants.PLAYER_WIDTH * 0.15;
    private static final double SUPPORT_CORNER = SUPPORT_HALF - SUPPORT_INSET;
    private static final double[] SUPPORT_SAMPLE_X = {
            0.0, SUPPORT_CORNER, SUPPORT_CORNER, -SUPPORT_CORNER, -SUPPORT_CORNER
    };
    private static final double[] SUPPORT_SAMPLE_Z = {
            0.0, SUPPORT_CORNER, -SUPPORT_CORNER, SUPPORT_CORNER, -SUPPORT_CORNER
    };

    private ServerGeometry() {
    }

    static boolean withinCoordinates(BlockPos position) {
        return Math.abs((long) position.x()) <= (long) Protocol.MAX_WORLD_COORDINATE
                && Math.abs((long) position.z()) <= (long) Protocol.MAX_WORLD_COORDINATE;
    }

    static boolean withinReach(ClientSession session, BlockPos target) {
        Vec3 eye = new Vec3(
                session.x, session.y + ServerConstants.PLAYER_EYE_HEIGHT, session.z);
        return distanceToBlock(eye, target) <= DedicatedServer.MAX_REACH;
    }

    static boolean withinReach(ClientSession session, Vec3 target) {
        Vec3 eye = new Vec3(
                session.x, session.y + ServerConstants.PLAYER_EYE_HEIGHT, session.z);
        double dx = eye.x() - target.x();
        double dy = eye.y() - target.y();
        double dz = eye.z() - target.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz) <= DedicatedServer.MAX_REACH;
    }

    static double distanceToBlock(Vec3 point, BlockPos block) {
        double dx = axisDistance(point.x(), block.x());
        double dy = axisDistance(point.y(), block.y());
        double dz = axisDistance(point.z(), block.z());
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    static double axisDistance(double coordinate, int blockCoordinate) {
        if (coordinate < blockCoordinate) {
            return blockCoordinate - coordinate;
        }
        if (coordinate > blockCoordinate + 1.0) {
            return coordinate - (blockCoordinate + 1.0);
        }
        return 0.0;
    }

    static boolean intersectsPlayer(ClientSession session, BlockPos target) {
        Aabb playerBox = Aabb.ofEntity(
                new Vec3(session.x, session.y, session.z),
                ServerConstants.PLAYER_WIDTH,
                ServerConstants.PLAYER_HEIGHT);
        return playerBox.intersects(Aabb.ofBlock(target));
    }

    static BlockState loadedStateOrNull(World world, BlockPos position) {
        if (!withinCoordinates(position) || !world.containsY(position.y())) {
            return null;
        }
        return world.getLoadedBlockState(position).orElse(null);
    }

    static ChunkPos chunkOf(double x, double z) {
        return new ChunkPos((int) Math.floor(x / 16.0), (int) Math.floor(z / 16.0));
    }

    static boolean isHeadSubmerged(World world, ClientSession session) {
        int blockX = (int) Math.floor(session.x);
        int blockY = (int) Math.floor(session.y + ServerConstants.PLAYER_HEIGHT * 0.85);
        int blockZ = (int) Math.floor(session.z);
        if (!world.containsY(blockY)) {
            return false;
        }
        BlockState state = world.getLoadedBlockStateOrNull(blockX, blockY, blockZ);
        return state != null && state.block().settings().liquid();
    }

    /** 根据已加载方块碰撞形状与玩家脚部采样点判断是否落地。 */
    static boolean hasSupportAt(World world, double x, double feetY, double z) {
        int blockY = (int) Math.floor(feetY - 0.02);
        if (!world.containsY(blockY)) {
            return false;
        }
        for (int index = 0; index < SUPPORT_SAMPLE_X.length; index++) {
            double sampleXPos = x + SUPPORT_SAMPLE_X[index];
            double sampleZPos = z + SUPPORT_SAMPLE_Z[index];
            int blockX = (int) Math.floor(sampleXPos);
            int blockZ = (int) Math.floor(sampleZPos);
            BlockState state = world.getLoadedBlockStateOrNull(blockX, blockY, blockZ);
            if (state == null || state.collisionShape().isEmpty()) {
                continue;
            }
            double localX = sampleXPos - blockX;
            double localZ = sampleZPos - blockZ;
            for (var box : state.collisionShape().boxes()) {
                double top = blockY + box.maxY();
                if (top >= feetY - 0.06 && top <= feetY + 0.02
                        && localX >= box.minX() - 1.0e-6 && localX <= box.maxX() + 1.0e-6
                        && localZ >= box.minZ() - 1.0e-6 && localZ <= box.maxZ() + 1.0e-6) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 玩家 AABB 是否接触液体、可攀爬、脚手架或细雪等坠落保护介质。 */
    static boolean isFallProtected(World world, double x, double y, double z) {
        double minX = x - ServerConstants.PLAYER_WIDTH / 2.0;
        double maxX = x + ServerConstants.PLAYER_WIDTH / 2.0;
        double maxY = y + ServerConstants.PLAYER_HEIGHT;
        double minZ = z - ServerConstants.PLAYER_WIDTH / 2.0;
        double maxZ = z + ServerConstants.PLAYER_WIDTH / 2.0;
        int blockMinX = (int) Math.floor(minX);
        int blockMaxX = (int) Math.floor(maxX);
        int blockMinY = (int) Math.floor(y);
        int blockMaxY = (int) Math.floor(maxY);
        int blockMinZ = (int) Math.floor(minZ);
        int blockMaxZ = (int) Math.floor(maxZ);
        for (int blockY = blockMinY; blockY <= blockMaxY; blockY++) {
            if (!world.containsY(blockY)) {
                continue;
            }
            for (int blockX = blockMinX; blockX <= blockMaxX; blockX++) {
                for (int blockZ = blockMinZ; blockZ <= blockMaxZ; blockZ++) {
                    BlockState state = world.getLoadedBlockStateOrNull(blockX, blockY, blockZ);
                    if (state == null) {
                        continue;
                    }
                    var settings = state.block().settings();
                    if (settings.liquid() || settings.climbable()
                            || settings.scaffolding() || settings.sinking()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
