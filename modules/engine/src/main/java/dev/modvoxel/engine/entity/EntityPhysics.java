package dev.modvoxel.engine.entity;

import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 扫掠 AABB 与固体方块碰撞实体，以及共享液体物理助手。
 *
 * <p>碰撞使用每个方块状态的缓存 {@link VoxelShape}（完整的立方体、平板、楼梯、栅栏、墙壁、门、窗格、植物和自定义模组形状）。使用精确扫描的最近命中分数，针对相交方块形状的每个框，按
 * Y、X、Z 顺序一次解析一个轴的运动。大的三角洲被分成有界的子台阶，因此快速射弹和物品无法穿过薄的形状。调用者应将任何剪切轴的速度组件归零。</p>
 *
 * <p>当实体在地面上结束移动并且其下方的地面方块与上一步不同时（或者实体在空中），{@link EntityStepEvent} 被发布。不生成区块只是为了传递步骤事件。</p>
 *
 * <p>液体助手是可选的，不会改变干运动或现有的呼叫者：呼叫者使用 {@link #isInLiquid(World, Entity)} 检测淹没，并在呼叫 {@link #move(World, Entity, Vec3)} 之前使用 {@link #applyLiquidPhysics(World, Entity, Vec3, double, double)} 应用确定性阻力、减小的重力、浮力和向上游泳加速度。</p>
 */
public final class EntityPhysics {

    private static final double EPSILON = 1.0e-9;
    private static final int MAX_BLOCKS_PER_AXIS = 4096;
    private static final double MAX_SUBSTEP_DISTANCE = 8.0;

    /** 在液体内部应用水平和垂直速度倍增器。 */
    public static final double WATER_DRAG = 0.8;
    /** 在液体内部施加的正常重力的分数。 */
    public static final double WATER_GRAVITY_FACTOR = 0.25;
    /** 在液体内部施加小的向上浮力加速度。 */
    public static final double WATER_BUOYANCY = 0.01;
    /** 在完全向上游泳输入时，每刻会产生额外的向上加速度。 */
    public static final double SWIM_UP_ACCELERATION = 0.045;

    enum Axis {
        X, Y, Z
    }

    /**
     * 横扫动作的结果。
     *
     * @param applied 实际施加的位移
     * @param collidedX X 运动是否被剪裁
     * @param collidedY Y 轴运动是否被剪裁
     * @param collidedZ Z 轴运动是否被剪裁
     * @param blockHit 限制运动的方块之一，或者没有发生碰撞时的 null
     */
    public record MoveResult(
            Vec3 applied,
            boolean collidedX,
            boolean collidedY,
            boolean collidedZ,
            BlockPos blockHit) {

        public MoveResult {
            Objects.requireNonNull(applied, "applied");
        }

        public boolean collided() {
            return collidedX || collidedY || collidedZ;
        }
    }

    /**
     * 形状感知方块光线投射的结果。
     *
     * @param block 击中方块位置
     * @param state 方块状态在该位置
     * @param point 精确射线交点
     * @param face 光线进入的面
     * @param distance 从原点到 {@code point} 的光线距离
     */
    public record BlockRayHit(
            BlockPos block, BlockState state, Vec3 point, Direction face, double distance) {
    }

    static final class Clip {
        double delta;
        boolean hit;
        int hitX;
        int hitY;
        int hitZ;
        boolean resultHit;
        int resultHitX;
        int resultHitY;
        int resultHitZ;
        boolean collidedX;
        boolean collidedY;
        boolean collidedZ;
        int cacheX0, cacheY0, cacheZ0;
        int cacheX1, cacheY1, cacheZ1;
        int cacheX2, cacheY2, cacheZ2;
        int cacheX3, cacheY3, cacheZ3;
        BlockState cacheState0, cacheState1, cacheState2, cacheState3;
        int cacheNext;
        boolean ignoreScaffolding;
        boolean inUse;

        void reset() {
            ignoreScaffolding = false;
            resultHit = false;
            resultHitX = 0;
            resultHitY = 0;
            resultHitZ = 0;
            collidedX = false;
            collidedY = false;
            collidedZ = false;
            cacheState0 = null;
            cacheState1 = null;
            cacheState2 = null;
            cacheState3 = null;
            cacheNext = 0;
        }
    }

    private static final ThreadLocal<Clip> SCRATCH_CLIP = ThreadLocal.withInitial(Clip::new);

    private static Clip acquireClip() {
        Clip scratch = SCRATCH_CLIP.get();
        if (scratch.inUse) {
            return new Clip();
        }
        scratch.reset();
        scratch.inUse = true;
        return scratch;
    }

    private static void releaseClip(Clip clip) {
        if (clip == SCRATCH_CLIP.get()) {
            clip.inUse = false;
        }
    }

    private EntityPhysics() {
    }

    /**
     * 将实体移动最多 {@code movement}，剪切实体方块，并更新其位置和地面标志。
     *
     * @return 实际施加的位移
     */
    public static Vec3 move(World world, Entity entity, Vec3 movement) {
        Objects.requireNonNull(movement, "movement");
        return move(world, entity, movement.x(), movement.y(), movement.z());
    }

    /**
     * {@link #move(World, Entity, Vec3)} 的基元轴变体，避免在每个刻 AI 路径上分配运动向量。
     */
    public static Vec3 move(World world, Entity entity, double movementX, double movementY, double movementZ) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        if (!Double.isFinite(movementX) || !Double.isFinite(movementY) || !Double.isFinite(movementZ)) {
            throw new IllegalArgumentException("Movement must be finite");
        }
        Clip clip = acquireClip();
        try {
            return performMove(world, entity, movementX, movementY, movementZ, clip);
        } finally {
            releaseClip(clip);
        }
    }

    /** 与 {@link #move} 类似，但还报告哪些轴或方块剪切了运动。 */
    public static MoveResult moveWithCollision(World world, Entity entity, Vec3 movement) {
        return moveWithCollision(world, entity, movement, false);
    }

    /**
     * 就像 {@link #moveWithCollision(World, Entity, Vec3)} 一样，在潜行或爬上脚手架时使用可选的脚手架通道。
     */
    public static MoveResult moveWithCollision(
            World world, Entity entity, Vec3 movement, boolean ignoreScaffolding) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(movement, "movement");
        Clip clip = acquireClip();
        try {
            clip.ignoreScaffolding = ignoreScaffolding;
            Vec3 applied = performMove(world, entity, movement.x(), movement.y(), movement.z(), clip);
            BlockPos blockHit = clip.resultHit
                    ? new BlockPos(clip.resultHitX, clip.resultHitY, clip.resultHitZ)
                    : null;
            return new MoveResult(applied, clip.collidedX, clip.collidedY, clip.collidedZ, blockHit);
        } finally {
            releaseClip(clip);
        }
    }


    private static Vec3 performMove(
            World world, Entity entity, double movementX, double movementY, double movementZ, Clip clip) {
        boolean wasOnGround = entity.isOnGround();
        Vec3 start = entity.position();
        double halfWidth = entity.type().settings().width() * 0.5;
        double startMinX = start.x() - halfWidth;
        double startMinY = start.y();
        double startMinZ = start.z() - halfWidth;
        double startMaxX = start.x() + halfWidth;
        double startMaxY = start.y() + entity.type().settings().height();
        double startMaxZ = start.z() + halfWidth;
        boolean movingDown = movementY < 0.0;
        double maxAbs = Math.max(Math.abs(movementX), Math.max(Math.abs(movementY), Math.abs(movementZ)));
        int steps = maxAbs <= MAX_SUBSTEP_DISTANCE ? 1 : (int) Math.ceil(maxAbs / MAX_SUBSTEP_DISTANCE);
        double totalX = 0.0;
        double totalY = 0.0;
        double totalZ = 0.0;
        boolean collidedX = false;
        boolean collidedY = false;
        boolean collidedZ = false;
        boolean resultHit = false;
        int resultHitX = 0;
        int resultHitY = 0;
        int resultHitZ = 0;
        boolean grounded = false;
        for (int step = 0; step < steps; step++) {
            int remaining = steps - step;
            double stepX = movementX / remaining;
            double stepY = movementY / remaining;
            double stepZ = movementZ / remaining;
            double minX = startMinX + totalX;
            double minY = startMinY + totalY;
            double minZ = startMinZ + totalZ;
            double maxX = startMaxX + totalX;
            double maxY = startMaxY + totalY;
            double maxZ = startMaxZ + totalZ;

            PhysicsClipper.clip(world, minX, minY, minZ, maxX, maxY, maxZ, stepY, Axis.Y, clip);
            double deltaY = clip.delta;
            boolean hitY = clip.hit;
            int hitYX = clip.hitX;
            int hitYY = clip.hitY;
            int hitYZ = clip.hitZ;
            minY += deltaY;
            maxY += deltaY;

            PhysicsClipper.clip(world, minX, minY, minZ, maxX, maxY, maxZ, stepX, Axis.X, clip);
            double deltaX = clip.delta;
            boolean hitX = clip.hit;
            int hitXX = clip.hitX;
            int hitXY = clip.hitY;
            int hitXZ = clip.hitZ;
            minX += deltaX;
            maxX += deltaX;

            PhysicsClipper.clip(world, minX, minY, minZ, maxX, maxY, maxZ, stepZ, Axis.Z, clip);
            double deltaZ = clip.delta;
            boolean hitZ = clip.hit;
            int hitZX = clip.hitX;
            int hitZY = clip.hitY;
            int hitZZ = clip.hitZ;

            collidedY |= PhysicsClipper.movedAndClipped(stepY, deltaY);
            collidedX |= PhysicsClipper.movedAndClipped(stepX, deltaX);
            collidedZ |= PhysicsClipper.movedAndClipped(stepZ, deltaZ);
            if (!resultHit) {
                if (hitY) {
                    resultHit = true;
                    resultHitX = hitYX;
                    resultHitY = hitYY;
                    resultHitZ = hitYZ;
                } else if (hitX) {
                    resultHit = true;
                    resultHitX = hitXX;
                    resultHitY = hitXY;
                    resultHitZ = hitXZ;
                } else if (hitZ) {
                    resultHit = true;
                    resultHitX = hitZX;
                    resultHitY = hitZY;
                    resultHitZ = hitZZ;
                }
            }
            totalX += deltaX;
            totalY += deltaY;
            totalZ += deltaZ;
            if (movingDown && stepY < 0.0 && deltaY != stepY) {
                grounded = true;
            }
            if (deltaY != stepY) {
                // 一旦垂直子台阶落地或碰撞，后面的子台阶就不能继续下落
                // 通过碰撞平面。
                movementY = deltaY * remaining;
            }
        }

        clip.collidedX = collidedX;
        clip.collidedY = collidedY;
        clip.collidedZ = collidedZ;
        if (resultHit) {
            clip.resultHit = true;
            clip.resultHitX = resultHitX;
            clip.resultHitY = resultHitY;
            clip.resultHitZ = resultHitZ;
        }

        if (totalX != 0.0 || totalY != 0.0 || totalZ != 0.0) {
            entity.setPosition(new Vec3(start.x() + totalX, start.y() + totalY, start.z() + totalZ));
        }
        entity.setOnGround(grounded);
        if (grounded) {
            PhysicsClipper.emitStepEvent(world, entity, wasOnGround);
        } else if (!(wasOnGround && movementY == 0.0)) {
            // 已经落地时的水平移动（球员的步行传球）不会
            // 离开地面；保留最后一个接地方块，以便下一个垂直探头发射
            // 仅当实体下的方块实际发生变化时。
            entity.hasLastStep = false;
        }
        if (totalX == 0.0 && totalY == 0.0 && totalZ == 0.0) {
            return Vec3.ZERO;
        }
        return new Vec3(totalX, totalY, totalZ);
    }

    // ---------------------------------------------------------------- 液体立面

    public static boolean isInLiquid(World world, Entity entity) {
        return FluidPhysicsSupport.isInLiquid(world, entity);
    }

    public static boolean isInLiquid(World world, Aabb box) {
        return FluidPhysicsSupport.isInLiquid(world, box);
    }

    public static Vec3 applyLiquidPhysics(
            World world, Entity entity, Vec3 velocity, double gravity, double swimUpInput) {
        return FluidPhysicsSupport.applyLiquidPhysics(world, entity, velocity, gravity, swimUpInput);
    }

    public static Vec3 applyLiquidPhysics(
            World world, Entity entity, Vec3 velocity, double gravity,
            double swimUpInput, double swimDownInput) {
        return FluidPhysicsSupport.applyLiquidPhysics(
                world, entity, velocity, gravity, swimUpInput, swimDownInput);
    }

    public static Vec3 applyLiquidPhysicsStep(
            World world, Entity entity, Vec3 velocity, double gravity,
            double swimUpInput, double swimDownInput, double deltaSeconds) {
        return FluidPhysicsSupport.applyLiquidPhysicsStep(
                world, entity, velocity, gravity, swimUpInput, swimDownInput, deltaSeconds);
    }

    public static FluidContact liquidContact(World world, Entity entity) {
        return FluidPhysicsSupport.liquidContact(world, entity);
    }

    public static boolean isEyeSubmerged(World world, Entity entity) {
        return FluidPhysicsSupport.isEyeSubmerged(world, entity);
    }

    public static FluidContact liquidContact(World world, Aabb box, Vec3 eye) {
        return FluidPhysicsSupport.liquidContact(world, box, eye);
    }

    public static double liquidSwimSpeed(World world, Entity entity) {
        return FluidPhysicsSupport.liquidSwimSpeed(world, entity);
    }

    // ---------------------------------------------------------------- 世界-查询门面

    public static Optional<BlockRayHit> raycastBlocks(
            World world, Vec3 origin, Vec3 direction, double maxDistance, boolean outline) {
        return PhysicsWorldQueries.raycastBlocks(world, origin, direction, maxDistance, outline)
                .map(hit -> new BlockRayHit(hit.block(), hit.state(), hit.point(), hit.face(), hit.distance()));
    }

    public static double groundSlipperiness(World world, Entity entity) {
        return PhysicsWorldQueries.groundSlipperiness(world, entity);
    }

    public static double bounceBelow(World world, Entity entity) {
        return PhysicsWorldQueries.bounceBelow(world, entity);
    }

    public static double speedFactor(World world, Entity entity) {
        return PhysicsWorldQueries.speedFactor(world, entity);
    }

    public static boolean isInClimbable(World world, Entity entity) {
        return PhysicsWorldQueries.isInClimbable(world, entity);
    }

    public static boolean isInScaffolding(World world, Entity entity) {
        return PhysicsWorldQueries.isInScaffolding(world, entity);
    }

    public static boolean isInSinking(World world, Entity entity) {
        return PhysicsWorldQueries.isInSinking(world, entity);
    }

    public static boolean isInSticky(World world, Entity entity) {
        return PhysicsWorldQueries.isInSticky(world, entity);
    }

    public static Vec3 pushApart(World world, Entity entity) {
        return PhysicsWorldQueries.pushApart(world, entity);
    }

}
