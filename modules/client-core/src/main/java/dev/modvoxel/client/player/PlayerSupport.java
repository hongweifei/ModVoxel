package dev.modvoxel.client.player;

import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.world.World;

/** 落脚点支撑、潜行边缘保护和单方块升压碰撞辅助工具。 */
final class PlayerSupport {
    private static final double SUPPORT_INSET = PlayerBody.DEFAULT_WIDTH * 0.15;
    private static final double SUPPORT_CORNER = PlayerBody.DEFAULT_WIDTH * 0.5 - SUPPORT_INSET;
    private static final double[] SUPPORT_SAMPLE_X = {
            0.0, SUPPORT_CORNER, SUPPORT_CORNER, -SUPPORT_CORNER, -SUPPORT_CORNER};
    private static final double[] SUPPORT_SAMPLE_Z = {
            0.0, SUPPORT_CORNER, -SUPPORT_CORNER, SUPPORT_CORNER, -SUPPORT_CORNER};

    private PlayerSupport() {
    }

    static boolean hasSupportAt(World world, double x, double z, double feetY) {
        return checkSupport(world, x, z, feetY, false);
    }

    /** 每个落脚点样本都必须由碰撞形状支撑，防止玩家在边缘潜行时跌落。 */
    static boolean hasFullSupportAt(World world, double x, double z, double feetY) {
        return checkSupport(world, x, z, feetY, true);
    }

    private static boolean checkSupport(
            World world, double x, double z, double feetY, boolean requireAll) {
        int blockY = (int) Math.floor(feetY - 0.02);
        if (!world.containsY(blockY)) {
            return false;
        }
        for (int index = 0; index < SUPPORT_SAMPLE_X.length; index++) {
            boolean supported = isSupportedAt(
                    world, x + SUPPORT_SAMPLE_X[index], z + SUPPORT_SAMPLE_Z[index], blockY, feetY);
            if (requireAll && !supported) {
                return false;
            }
            if (!requireAll && supported) {
                return true;
            }
        }
        return requireAll;
    }

    private static boolean isSupportedAt(
            World world, double x, double z, int blockY, double feetY) {
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        BlockState state = world.getLoadedBlockStateOrNull(blockX, blockY, blockZ);
        if (state == null) {
            return false;
        }
        VoxelShape shape = state.collisionShape();
        if (shape.isEmpty()) {
            return false;
        }
        double localX = x - blockX;
        double localZ = z - blockZ;
        for (VoxelShape.Box box : shape.boxes()) {
            double top = blockY + box.maxY();
            if (top >= feetY - 0.06 && top <= feetY + 0.02
                    && localX >= box.minX() - 1.0e-6 && localX <= box.maxX() + 1.0e-6
                    && localZ >= box.minZ() - 1.0e-6 && localZ <= box.maxZ() + 1.0e-6) {
                return true;
            }
        }
        return false;
    }

    static double[] guardEdge(World world, Entity entity, double dx, double dz) {
        Vec3 pos = entity.position();
        if (hasFullSupportAt(world, pos.x() + dx, pos.z() + dz, pos.y())) {
            return new double[] {dx, dz};
        }
        if (hasFullSupportAt(world, pos.x() + dx, pos.z(), pos.y())) {
            return new double[] {dx, 0.0};
        }
        if (hasFullSupportAt(world, pos.x(), pos.z() + dz, pos.y())) {
            return new double[] {0.0, dz};
        }
        return new double[] {0.0, 0.0};
    }

    static boolean tryStepUp(
            World world,
            Entity entity,
            Vec3 beforeHorizontal,
            double dx,
            double dz,
            EntityPhysics.MoveResult originalMove) {
        double originalProgress = Math.abs(originalMove.applied().x()) + Math.abs(originalMove.applied().z());
        entity.setPosition(beforeHorizontal);
        entity.setOnGround(true);
        EntityPhysics.MoveResult up = EntityPhysics.moveWithCollision(
                world, entity, new Vec3(0.0, PlayerBody.STEP_HEIGHT, 0.0));
        if (up.applied().y() < PlayerBody.STEP_HEIGHT * 0.5) {
            entity.setPosition(beforeHorizontal);
            return false;
        }
        EntityPhysics.MoveResult stepped = EntityPhysics.moveWithCollision(
                world, entity, new Vec3(dx, 0.0, dz));
        double steppedProgress = Math.abs(stepped.applied().x()) + Math.abs(stepped.applied().z());
        if (steppedProgress <= originalProgress + 1.0e-4) {
            entity.setPosition(beforeHorizontal);
            return false;
        }
        EntityPhysics.MoveResult drop = EntityPhysics.moveWithCollision(
                world, entity, new Vec3(0.0, -(PlayerBody.STEP_HEIGHT + 0.05), 0.0));
        // 如果升高的移动没有​​找到等于或高于原始脚高度的地板，则恢复原状。
        if (entity.position().y() < beforeHorizontal.y() - 1.0e-6) {
            entity.setPosition(beforeHorizontal);
            return false;
        }
        boolean grounded = drop.collidedY() || hasSupportAt(
                world, entity.position().x(), entity.position().z(), entity.position().y());
        if (!grounded) {
            entity.setPosition(beforeHorizontal);
            return false;
        }
        entity.setOnGround(true);
        return true;
    }

    static boolean isFinite(Vec3 vector) {
        return Double.isFinite(vector.x()) && Double.isFinite(vector.y()) && Double.isFinite(vector.z());
    }
}
