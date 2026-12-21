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
}
