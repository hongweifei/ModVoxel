package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * {@link EntityPhysics} 使用的液体检测、接触采样和确定性液体速度助手。所有查询仅加载区块，并且不会生成区块。
 */
final class FluidPhysicsSupport {

    private static final double EPSILON = 1.0e-9;

    private FluidPhysicsSupport() {
    }

    /**
     * 当与实体的边界框相交的任何加载的方块是绑定到已注册 {@link dev.modvoxel.api.content.Fluid} 的液体时，返回 true。不生成区块。
     */
    public static boolean isInLiquid(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Vec3 position = entity.position();
        double halfWidth = entity.type().settings().width() * 0.5;
        return isInLiquid(world,
                position.x() - halfWidth,
                position.y(),
                position.z() - halfWidth,
                position.x() + halfWidth,
                position.y() + entity.type().settings().height(),
                position.z() + halfWidth);
    }

    /** 当任何加载的与 {@code box} 相交的方块是注册液体时，返回 true。 */
    static boolean isInLiquid(World world, Aabb box) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(box, "box");
        return isInLiquid(world,
                box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    private static boolean isInLiquid(
            World world, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (maxX <= minX || maxY <= minY || maxZ <= minZ) {
            return false;
        }
        int minBlockX = floor(minX);
        int maxBlockX = floor(maxX - EPSILON);
        int minBlockY = floor(minY);
        int maxBlockY = floor(maxY - EPSILON);
        int minBlockZ = floor(minZ);
        int maxBlockZ = floor(maxZ - EPSILON);
        int worldMinY = world.minY();
        int worldMaxY = world.maxYExclusive();
        if (minBlockY < worldMinY) {
            minBlockY = worldMinY;
        }
        if (maxBlockY >= worldMaxY) {
            maxBlockY = worldMaxY - 1;
        }
        for (int blockY = minBlockY; blockY <= maxBlockY; blockY++) {
            for (int blockX = minBlockX; blockX <= maxBlockX; blockX++) {
                for (int blockZ = minBlockZ; blockZ <= maxBlockZ; blockZ++) {
                    BlockState state = world.getLoadedBlockStateOrNull(blockX, blockY, blockZ);
                    if (state != null && world.fluidStateOrNull(state) != null) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * 应用确定性液体阻力、减小的重力、浮力和可选的向上游泳输入。当实体不在液体中时，返回 {@code velocity} 不变，完全保持干运动。调用者通常将返回的向量分配给实体，然后调用 {@link #move(World, Entity, Vec3)}。
     *
     * @param gravity 实体的正常重力加速度
     * @param swimUpInput {@code [0, 1]} 内的向上游泳意图（值被固定）
     */
    static Vec3 applyLiquidPhysics(
            World world, Entity entity, Vec3 velocity, double gravity, double swimUpInput) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(velocity, "velocity");
        if (!Double.isFinite(gravity) || gravity < 0.0) {
            throw new IllegalArgumentException("gravity must be finite and non-negative");
        }
        if (!Double.isFinite(swimUpInput)) {
            throw new IllegalArgumentException("swimUpInput must be finite");
        }
        FluidContact contact = liquidContact(world, entity);
        if (!contact.touching()) {
            return velocity;
        }
        FluidSettings settings = contact.fluidState().settings();
        double swim = Math.max(0.0, Math.min(1.0, swimUpInput));
        double vx = velocity.x() * settings.drag();
        double vz = velocity.z() * settings.drag();
        double vy = velocity.y() * settings.drag()
                - gravity * settings.gravityFactor()
                + settings.buoyancy()
                + swim * settings.swimUpAcceleration();
        return new Vec3(vx, vy, vz);
    }

    /**
     * 使用流体配置的阻力、重力系数、浮力和游泳加速度应用确定性的每刻液体物理学。支持独立的向上和向下游泳意图；两者都被钳位到 {@code [0, 1]}。
     */
    static Vec3 applyLiquidPhysics(
            World world,
            Entity entity,
            Vec3 velocity,
            double gravity,
            double swimUpInput,
            double swimDownInput) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(velocity, "velocity");
        if (!Double.isFinite(gravity) || gravity < 0.0) {
            throw new IllegalArgumentException("gravity must be finite and non-negative");
        }
        if (!Double.isFinite(swimUpInput) || !Double.isFinite(swimDownInput)) {
            throw new IllegalArgumentException("swim inputs must be finite");
        }
        FluidContact contact = liquidContact(world, entity);
        if (!contact.touching()) {
            return velocity;
        }
        FluidSettings settings = contact.fluidState().settings();
        double swimUp = Math.max(0.0, Math.min(1.0, swimUpInput));
        double swimDown = Math.max(0.0, Math.min(1.0, swimDownInput));
        double vx = velocity.x() * settings.drag();
        double vz = velocity.z() * settings.drag();
        double vy = velocity.y() * settings.drag()
                - gravity * settings.gravityFactor()
                + settings.buoyancy()
                + swimUp * settings.swimUpAcceleration()
                - swimDown * settings.swimDownAcceleration();
        return new Vec3(vx, vy, vz);
    }

    /**
     * 帧-{@link #applyLiquidPhysics(World, Entity, Vec3, double, double, double)} 的时间变体，其中 {@code deltaSeconds} 是经过的模拟时间，{@code gravity} 是方块每平方秒。
     */
    static Vec3 applyLiquidPhysicsStep(
            World world,
            Entity entity,
            Vec3 velocity,
            double gravity,
            double swimUpInput,
            double swimDownInput,
            double deltaSeconds) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(velocity, "velocity");
        if (!Double.isFinite(gravity) || gravity < 0.0) {
            throw new IllegalArgumentException("gravity must be finite and non-negative");
        }
        if (!Double.isFinite(swimUpInput) || !Double.isFinite(swimDownInput)) {
            throw new IllegalArgumentException("swim inputs must be finite");
        }
        if (!Double.isFinite(deltaSeconds) || deltaSeconds < 0.0) {
            throw new IllegalArgumentException("deltaSeconds must be finite and non-negative");
        }
        FluidContact contact = liquidContact(world, entity);
        if (!contact.touching() || deltaSeconds == 0.0) {
            return velocity;
        }
        FluidSettings settings = contact.fluidState().settings();
        double ticks = deltaSeconds * 20.0;
        double dragFactor = Math.pow(settings.drag(), ticks);
        double swimUp = Math.max(0.0, Math.min(1.0, swimUpInput));
        double swimDown = Math.max(0.0, Math.min(1.0, swimDownInput));
        double vx = velocity.x() * dragFactor;
        double vz = velocity.z() * dragFactor;
        // FluidSettings 加速度按模拟刻 （方块/刻^2）表示；一个
        // 方块/第二步将每方块/刻转换为 20 方块/秒。
        double accelerationTicks = ticks * 20.0;
        double vy = velocity.y() * dragFactor
                - gravity * settings.gravityFactor() * deltaSeconds
                + settings.buoyancy() * accelerationTicks
                + swimUp * settings.swimUpAcceleration() * accelerationTicks
                - swimDown * settings.swimDownAcceleration() * accelerationTicks;
        return new Vec3(vx, vy, vz);
    }

    /**
     * 对与实体边界框和眼睛相交的流体进行采样。当没有加载的液体方块与盒子重叠时，返回 {@link FluidContact#NONE}。永远不会生成区块。
     */
    static FluidContact liquidContact(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Vec3 position = entity.position();
        double halfWidth = entity.type().settings().width() * 0.5;
        return liquidContact(world,
                position.x() - halfWidth,
                position.y(),
                position.z() - halfWidth,
                position.x() + halfWidth,
                position.y() + entity.type().settings().height(),
                position.z() + halfWidth,
                position.x(),
                position.y() + entity.type().settings().height() * 0.85,
                position.z());
    }

    /** 由 {@link #liquidContact(World, Aabb, Vec3)} 支持的浸入眼睛的查询。 */
    static boolean isEyeSubmerged(World world, Entity entity) {
        return liquidContact(world, entity).eyeSubmerged();
    }

    /**
     * 加载与 {@code box} 相交的流体个单元格的样品。选中的流体是垂直重叠最大的单元格；相同流体的重叠单元格求和为 {@link FluidContact#submergedHeight()}。
     */
    static FluidContact liquidContact(World world, Aabb box, Vec3 eye) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(box, "box");
        Objects.requireNonNull(eye, "eye");
        return liquidContact(world,
                box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ(),
                eye.x(), eye.y(), eye.z());
    }

    private static FluidContact liquidContact(
            World world,
            double minX,
            double minY,
            double minZ,
            double maxX,
            double maxY,
            double maxZ,
            double eyeX,
            double eyeY,
            double eyeZ) {
        if (maxX <= minX || maxY <= minY || maxZ <= minZ) {
            return FluidContact.NONE;
        }
        int minBlockX = floor(minX);
        int maxBlockX = floor(maxX - EPSILON);
        int minBlockY = floor(minY);
        int maxBlockY = floor(maxY - EPSILON);
        int minBlockZ = floor(minZ);
        int maxBlockZ = floor(maxZ - EPSILON);
        if (minBlockY < world.minY()) {
            minBlockY = world.minY();
        }
        if (maxBlockY >= world.maxYExclusive()) {
            maxBlockY = world.maxYExclusive() - 1;
        }
        FluidState bestState = null;
        double bestOverlap = 0.0;
        double bestSubmerged = 0.0;
        double bestSurfaceY = Double.NaN;
        for (int blockY = minBlockY; blockY <= maxBlockY; blockY++) {
            for (int blockX = minBlockX; blockX <= maxBlockX; blockX++) {
                for (int blockZ = minBlockZ; blockZ <= maxBlockZ; blockZ++) {
                    FluidState state = world.fluidStateAtOrNull(blockX, blockY, blockZ);
                    if (state == null) {
                        continue;
                    }
                    double top = blockY + state.surfaceHeight();
                    double overlap = Math.min(maxY, top) - Math.max(minY, blockY);
                    if (overlap <= 0.0) {
                        continue;
                    }
                    if (bestState == null || overlap > bestOverlap) {
                        bestState = state;
                        bestOverlap = overlap;
                        bestSubmerged = overlap;
                        bestSurfaceY = top;
                    } else if (bestState.fluid().block().equals(state.fluid().block())) {
                        bestSubmerged += overlap;
                    }
                }
            }
        }
        boolean eyeSubmerged = false;
        int eyeBlockX = floor(eyeX);
        int eyeBlockY = floor(eyeY);
        int eyeBlockZ = floor(eyeZ);
        FluidState eyeFluid = world.fluidStateAtOrNull(eyeBlockX, eyeBlockY, eyeBlockZ);
        if (eyeFluid != null) {
            eyeSubmerged = eyeY < eyeBlockY + eyeFluid.surfaceHeight();
        }
        if (bestState == null) {
            if (eyeSubmerged) {
                return new FluidContact(
                        java.util.Optional.of(eyeFluid),
                        false,
                        true,
                        0.0,
                        eyeBlockY + eyeFluid.surfaceHeight());
            }
            return FluidContact.NONE;
        }
        return new FluidContact(
                java.util.Optional.of(bestState),
                true,
                eyeSubmerged,
                bestSubmerged,
                bestSurfaceY);
    }

    /** 配置为流体接触实体的水平移动乘数。 */
    static double liquidSwimSpeed(World world, Entity entity) {
        FluidContact contact = liquidContact(world, entity);
        return contact.fluid().map(state -> state.settings().swimSpeed()).orElse(1.0);
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
