package dev.modvoxel.client.player;

import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.scene.SceneCamera;
import dev.modvoxel.client.ui.EquipmentHolder;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.fluid.FluidEvents;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.engine.inventory.Container;
import dev.modvoxel.engine.survival.Consumables;
import dev.modvoxel.engine.survival.FallDamage;
import dev.modvoxel.engine.survival.RespawnPoints;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.scene.Camera;

import java.util.Objects;
import java.util.Optional;

/**
 * 平台中立的物理第一人称玩家身体由桌面和其他客户端共享。运动使用引擎的扫掠 AABB 碰撞（{@link EntityPhysics}）以及重力、跳跃、地面探测、一方块升压、潜行边缘保护、冲刺和自由飞行切换。
 *
 * <p>脚的位置是玩家的 {@value #DEFAULT_WIDTH}x{@value #DEFAULT_HEIGHT} 碰撞箱的底部中心；{@link #eyePosition()} 为相机添加 {@value #EYE_HEIGHT} 方块。身体拥有合成的 {@link Entity}，未添加到世界，因此 {@link EntityPhysics} 可以解决碰撞并恢复正常的 {@code EntityStepEvent}（例如脆性冰裂纹）。</p>
 */
public final class PlayerBody implements EquipmentHolder {

    public static final double DEFAULT_WIDTH = 0.6;
    public static final double DEFAULT_HEIGHT = 1.8;
    public static final double EYE_HEIGHT = 1.62;
    public static final double WALK_SPEED = 4.3;
    public static final double SPRINT_SPEED = 6.2;
    public static final double SNEAK_SPEED = 1.5;
    public static final double FLY_SPEED = 8.0;
    public static final double GRAVITY = 28.0;
    public static final double JUMP_VELOCITY = 8.4;
    public static final double TERMINAL_FALL_SPEED = 50.0;
    /** 行走台阶高度；清理石板和楼梯，但未满方块。 */
    public static final double STEP_HEIGHT = 0.6;
    public static final float MAX_PITCH_DEGREES = 89.0f;

    private static final EntityType BODY_TYPE = new EntityType(new EntitySettings(
            20.0, DEFAULT_WIDTH, DEFAULT_HEIGHT, 0.0, EntityCategory.PASSIVE));

    /**
     * 每帧运动意图。
     *
     * @param forward 向前输入 {@code [-1, 1]}（沿着观察方向正向移动）
     * @param strafe 右输入 {@code [-1, 1]}
     * @param jump 按住跳跃/向上输入（地面跳跃，飞行上升）
     * @param descend 按住输入（飞行中下降）
     * @param sprint 冲刺意图（仅向前移动时生效，潜行时不生效）
     * @param sneak 潜行意图（边缘保护和缓慢移动；飞行中未使用）
     */
    public record MoveInput(
            float forward,
            float strafe,
            boolean jump,
            boolean descend,
            boolean sprint,
            boolean sneak) {

        public static final MoveInput NONE = new MoveInput(0.0f, 0.0f, false, false, false, false);

        public MoveInput {
            if (!Float.isFinite(forward) || !Float.isFinite(strafe)) {
                throw new IllegalArgumentException("Forward and strafe input must be finite");
            }
        }
    }

    private final World world;
    private final Entity entity;
    private final PlayerSurvival survival = new PlayerSurvival();
    private final FallDamage.Tracker fallTracker = new FallDamage.Tracker();
    private Vec3 velocity = Vec3.ZERO;
    private float yawDegrees;
    private float pitchDegrees;
    private boolean flying;
    private boolean sprinting;
    private boolean sneaking;
    private boolean creative;
    private boolean slowFalling;
    private Vec3 respawnPoint;
    private Vec3 lastDeathPosition;
    private Consumables.ConsumableUse activeItemUse;
    private Container itemUseContainer;
    private int itemUseSlot = -1;
    private Consumables.ConsumeStatus lastItemUseStatus;

    /**
     * 创建一个脚位于 {@code feetPosition} 的身体。调用者负责选择一个不重叠的生成（参见 {@link #spawn(World)}）。
     */
    public PlayerBody(World world, Vec3 feetPosition) {
        this.world = Objects.requireNonNull(world, "world");
        Objects.requireNonNull(feetPosition, "feetPosition");
        this.entity = new Entity(0, BODY_TYPE, feetPosition);
        if (!PlayerSupport.isFinite(feetPosition)) {
            throw new IllegalArgumentException("feetPosition must be finite");
        }
        this.entity.setOnGround(PlayerSupport.hasSupportAt(
                world, feetPosition.x(), feetPosition.z(), feetPosition.y()));
        this.fallTracker.observe(feetPosition.y(), this.entity.isOnGround(), false);
    }

    /** 在区块 （0, 0）处的最高碰撞形状上方找到确定性起始点生成。 */
    public static Vec3 findSpawnFeet(World world) {
        Objects.requireNonNull(world, "world");
        int spawnX = 8;
        int spawnZ = 8;
        double feetY = world.minY();
        for (int y = world.maxYExclusive() - 1; y >= world.minY(); y--) {
            BlockState state = world.getBlockState(spawnX, y, spawnZ);
            VoxelShape shape = state.collisionShape();
            if (shape.isEmpty()) {
                continue;
            }
            double top = Double.NEGATIVE_INFINITY;
            for (VoxelShape.Box box : shape.boxes()) {
                if (0.5 >= box.minX() && 0.5 <= box.maxX()
                        && 0.5 >= box.minZ() && 0.5 <= box.maxZ()) {
                    top = Math.max(top, y + box.maxY());
                }
            }
            if (top > Double.NEGATIVE_INFINITY) {
                feetY = top;
                break;
            }
        }
        return new Vec3(spawnX + 0.5, feetY, spawnZ + 0.5);
    }

    /** 在确定性起始点生成处使用默认的观察方向创建一个实体。 */
    public static PlayerBody spawn(World world) {
        PlayerBody body = new PlayerBody(world, findSpawnFeet(world));
        body.setYawDegrees(35.0f);
        body.setPitchDegrees(-18.0f);
        return body;
    }

    /** 将身体重置为 {@code feetPosition}，清除速度和飞行状态。 */
    public void teleport(Vec3 feetPosition) {
        Objects.requireNonNull(feetPosition, "feetPosition");
        if (!PlayerSupport.isFinite(feetPosition)) {
            throw new IllegalArgumentException("feetPosition must be finite");
        }
        entity.setPosition(feetPosition);
        entity.setOnGround(PlayerSupport.hasSupportAt(
                world, feetPosition.x(), feetPosition.z(), feetPosition.y()));
        velocity = Vec3.ZERO;
        sprinting = false;
        sneaking = false;
        fallTracker.reset(feetPosition.y());
    }

    public World world() {
        return world;
    }

    /** 引擎物品拾取查询和事件使用的底层物理实体。 */
    public Entity entity() {
        return entity;
    }

    @Override
    public ItemStack get(EquipmentSlot slot) {
        return entity.equipment(slot);
    }

    @Override
    public boolean set(EquipmentSlot slot, ItemStack stack) {
        try {
            entity.setEquipment(slot, stack);
            return true;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    /** 脚的位置（碰撞箱的底部中心）。 */
    public Vec3 feetPosition() {
        return entity.position();
    }

    /** 相机眼睛位置：脚位置加 {@link #EYE_HEIGHT}。 */
    public Vec3 eyePosition() {
        Vec3 feet = entity.position();
        return new Vec3(feet.x(), feet.y() + EYE_HEIGHT, feet.z());
    }

    public Vec3 velocity() {
        return velocity;
    }

    public boolean isOnGround() {
        return entity.isOnGround();
    }

    public boolean isFlying() {
        return flying;
    }

    public boolean isSprinting() {
        return sprinting;
    }

    public boolean isSneaking() {
        return sneaking;
    }

    /** 当前玩家的健康状况；溺水和破坏流体使用共同的生存规则。 */
    public double health() {
        return entity.health();
    }

    public double maxHealth() {
        return entity.maxHealth();
    }

    public int foodLevel() {
        return entity.foodLevel();
    }

    public float saturation() {
        return entity.saturation();
    }

    public float exhaustion() {
        return entity.exhaustion();
    }

    public boolean isCreative() {
        return creative;
    }

    public void setCreative(boolean creative) {
        this.creative = creative;
        if (creative) {
            fallTracker.reset(entity.position().y());
        }
    }

    public boolean isSlowFalling() {
        return slowFalling;
    }

    /** 缓降状态会阻止落地伤害并重置累计坠落距离。 */
    public void setSlowFalling(boolean slowFalling) {
        this.slowFalling = slowFalling;
        if (slowFalling) {
            fallTracker.reset(entity.position().y());
        }
    }

    /** 当前床重生点（脚部位置），不存在时为空。 */
    public Optional<Vec3> respawnPoint() {
        return Optional.ofNullable(respawnPoint);
    }

    /** 设置当前本地玩家的重生脚部位置。 */
    public void setRespawnPoint(Vec3 point) {
        Objects.requireNonNull(point, "point");
        if (!PlayerSupport.isFinite(point)) {
            throw new IllegalArgumentException("Respawn point must be finite");
        }
        this.respawnPoint = point;
    }

    public void clearRespawnPoint() {
        this.respawnPoint = null;
    }

    /** 最近一次死亡时的脚部位置，用于生成死亡掉落物。 */
    public Optional<Vec3> lastDeathPosition() {
        return Optional.ofNullable(lastDeathPosition);
    }

    /** 当前预测使用状态的归一化进度 {@code [0, 1]}。 */
    public float useProgress() {
        return activeItemUse == null ? 0.0f : activeItemUse.progress();
    }

    public float itemUseProgress() {
        return useProgress();
    }

    public boolean isUsingItem() {
        return activeItemUse != null && !activeItemUse.finished();
    }

    public int useTicks() {
        return activeItemUse == null ? 0 : activeItemUse.ticksUsed();
    }

    public int itemUseTicks() {
        return useTicks();
    }

    public int useRequiredTicks() {
        return activeItemUse == null ? 0 : activeItemUse.requiredTicks();
    }

    public int itemUseRequiredTicks() {
        return useRequiredTicks();
    }

    public int useSlot() {
        return activeItemUse == null ? -1 : itemUseSlot;
    }

    public Optional<dev.modvoxel.api.content.Item> itemInUse() {
        return activeItemUse == null ? Optional.empty() : Optional.of(activeItemUse.expectedItem());
    }

    /** 最近一次使用结果（未使用过时为 null）。 */
    public Consumables.ConsumeStatus lastItemUseStatus() {
        return lastItemUseStatus;
    }

    /**
     * 开始预测使用容器槽位中的消耗品。空槽、不可消耗物品、死亡或食物已满时返回 false。
     */
    public boolean startUsingItem(Container container, int slot) {
        Objects.requireNonNull(container, "container");
        if (activeItemUse != null) {
            stopUsingItem();
        }
        try {
            Consumables.ConsumableUse use = Consumables.begin(world, entity, container.getStack(slot));
            activeItemUse = use;
            itemUseContainer = container;
            itemUseSlot = slot;
            lastItemUseStatus = null;
            return true;
        } catch (IllegalArgumentException | IllegalStateException | IndexOutOfBoundsException rejected) {
            return false;
        }
    }

    /** 取消当前预测使用。 */
    public void stopUsingItem() {
        if (activeItemUse != null) {
            activeItemUse.cancel();
            lastItemUseStatus = Consumables.ConsumeStatus.CANCELLED;
        }
        activeItemUse = null;
        itemUseContainer = null;
        itemUseSlot = -1;
    }

    void tickItemUse() {
        if (activeItemUse == null) {
            return;
        }
        if (entity.isDead()) {
            activeItemUse.cancel();
            lastItemUseStatus = Consumables.ConsumeStatus.CANCELLED;
            activeItemUse = null;
            itemUseContainer = null;
            itemUseSlot = -1;
            return;
        }
        Consumables.ConsumeStatus status = activeItemUse.tick(itemUseContainer, itemUseSlot);
        lastItemUseStatus = status;
        if (status != Consumables.ConsumeStatus.IN_PROGRESS) {
            activeItemUse = null;
            itemUseContainer = null;
            itemUseSlot = -1;
        }
    }

    /** 剩余气源；当眼睛淹没在溺水流体中时，会排水。 */
    public int airSupply() {
        return entity.airSupply();
    }

    public void setAirSupply(int airSupply) {
        entity.setAirSupply(airSupply);
    }

    /** 因溺水或损坏而触发的自动重生次数流体。 */
    public int respawnCount() {
        return survival.respawnCount();
    }

    /** 流体在实际相机眼高处采样的接触。 */
    public FluidContact fluidContact() {
        return EntityPhysics.liquidContact(world, entity.boundingBox(), eyePosition());
    }

    /** 活动流体跟踪进入/退出事件，或在不接触流体时为空。 */
    public Optional<FluidState> activeFluidState() {
        return Optional.ofNullable(entity.activeFluidState());
    }

    public boolean isEyeSubmerged() {
        return fluidContact().eyeSubmerged();
    }

    public boolean isInFluid() {
        return fluidContact().touching();
    }

    /** 启用或禁用自由飞行模式；垂直速度在切换时被清除。 */
    public void setFlying(boolean flying) {
        if (this.flying != flying) {
            this.velocity = Vec3.ZERO;
            if (!flying) {
                entity.setOnGround(PlayerSupport.hasSupportAt(
                        world, entity.position().x(), entity.position().z(), entity.position().y()));
            }
            fallTracker.reset(entity.position().y());
        }
        this.flying = flying;
    }

    public void toggleFlying() {
        setFlying(!flying);
    }

    public float yawDegrees() {
        return yawDegrees;
    }

    public float pitchDegrees() {
        return pitchDegrees;
    }

    public void setYawDegrees(float yawDegrees) {
        if (!Float.isFinite(yawDegrees)) {
            throw new IllegalArgumentException("Yaw must be finite");
        }
        this.yawDegrees = yawDegrees;
    }

    public void setPitchDegrees(float pitchDegrees) {
        if (!Float.isFinite(pitchDegrees)) {
            throw new IllegalArgumentException("Pitch must be finite");
        }
        this.pitchDegrees = Math.max(-MAX_PITCH_DEGREES, Math.min(MAX_PITCH_DEGREES, pitchDegrees));
    }

    /** 添加以度为单位的外观增量（正偏航向左转，正俯仰向上看）。 */
    public void addLook(float yawDeltaDegrees, float pitchDeltaDegrees) {
        if (!Float.isFinite(yawDeltaDegrees) || !Float.isFinite(pitchDeltaDegrees)) {
            throw new IllegalArgumentException("Look deltas must be finite");
        }
        yawDegrees += yawDeltaDegrees;
        setPitchDegrees(pitchDegrees + pitchDeltaDegrees);
    }

    public double width() {
        return DEFAULT_WIDTH;
    }

    public double height() {
        return DEFAULT_HEIGHT;
    }

    /** 在给定方面/远平面的当前眼睛姿势下构建 render-api 相机。 */
    public Camera camera(float aspectRatio, float farPlane) {
        return new Camera(
                eyePosition(),
                yawDegrees,
                pitchDegrees,
                SceneCamera.DEFAULT_FOV_DEGREES,
                SceneCamera.DEFAULT_NEAR_PLANE,
                farPlane);
    }

    /**
     * 使用提供的运动意图将身体前进 1 帧。
     *
     * @param deltaSeconds 帧增量（以秒为单位），有限且非负
     * @param input 运动意图
     */
    public void update(float deltaSeconds, MoveInput input) {
        if (!Float.isFinite(deltaSeconds) || deltaSeconds < 0.0f) {
            throw new IllegalArgumentException("deltaSeconds must be finite and non-negative");
        }
        Objects.requireNonNull(input, "input");
        if (deltaSeconds == 0.0f) {
            return;
        }
        float forwardInput = Math.max(-1.0f, Math.min(1.0f, input.forward()));
        float strafeInput = Math.max(-1.0f, Math.min(1.0f, input.strafe()));
        double yaw = Math.toRadians(yawDegrees);
        double forwardX = -Math.sin(yaw);
        double forwardZ = -Math.cos(yaw);
        double rightX = Math.cos(yaw);
        double rightZ = -Math.sin(yaw);
        double moveX = forwardX * forwardInput + rightX * strafeInput;
        double moveZ = forwardZ * forwardInput + rightZ * strafeInput;
        double length = Math.sqrt(moveX * moveX + moveZ * moveZ);
        if (length > 1.0) {
            moveX /= length;
            moveZ /= length;
        }
        if (flying) {
            PlayerMotion.updateFlying(this, deltaSeconds, input, moveX, moveZ);
        } else {
            PlayerMotion.updateWalking(this, deltaSeconds, input, moveX, moveZ);
        }
        if (!entity.isDead()) {
            boolean protectedFall = flying || creative || slowFalling
                    || EntityPhysics.isInLiquid(world, entity)
                    || EntityPhysics.isInClimbable(world, entity)
                    || EntityPhysics.isInScaffolding(world, entity)
                    || EntityPhysics.isInSinking(world, entity);
            double fallDistance = fallTracker.observe(
                    entity.position().y(), entity.isOnGround(), protectedFall);
            if (fallDistance > 0.0) {
                FallDamage.apply(world, entity, fallDistance);
            }
        }
        survival.update(this, deltaSeconds);
    }

    void respawnAtSpawn() {
        stopUsingItem();
        lastDeathPosition = entity.position();
        Vec3 spawn = findSpawnFeet(world);
        if (respawnPoint != null) {
            if (RespawnPoints.isSafeFeet(world, respawnPoint)) {
                spawn = respawnPoint;
            } else {
                respawnPoint = null;
            }
        }
        FluidEvents.update(world, entity, FluidContact.NONE);
        entity.revive(entity.maxHealth());
        entity.setAirSupply(Entity.MAX_AIR_SUPPLY);
        entity.setFoodLevel(Entity.MAX_FOOD_LEVEL);
        entity.setSaturation(Entity.DEFAULT_SATURATION);
        entity.setExhaustion(0.0f);
        FluidEvents.reset(entity);
        flying = false;
        teleport(spawn);
        fallTracker.reset(spawn.y());
    }

    void setVelocityInternal(Vec3 velocity) {
        this.velocity = Objects.requireNonNull(velocity, "velocity");
    }

    void setSprintingInternal(boolean sprinting) {
        this.sprinting = sprinting;
    }

    void setSneakingInternal(boolean sneaking) {
        this.sneaking = sneaking;
    }
}
