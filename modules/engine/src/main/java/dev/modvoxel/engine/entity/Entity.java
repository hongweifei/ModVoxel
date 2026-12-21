package dev.modvoxel.engine.entity;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.ai.AiContext;
import dev.modvoxel.engine.ai.GoalScheduler;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.fluid.FluidPhysics;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.engine.survival.Survival;
import dev.modvoxel.engine.world.World;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 基地实体具有不可变的 ID 和类型以及可变的运动、战斗/生存生命、状态效果、视觉标志、装备和 AI 目标调度程序。
 *
 * <p>实体是世界线程拥有的普通模拟对象。碰撞运动由 {@link EntityPhysics} 实现；{@link #tick(World, long)} 每世界刻被世界为每生成实体调用一次，并调度无敌衰减、状态效果钩子和 {@link #tickBehavior(World, long)}（默认运行 {@link #goals()}）。</p>
 *
 * <p>内聚引擎内部状态持有者将此类保持为稳定的外观：{@link EntityVitals}（健康，生存，空气，无敌），{@link EntityEquipmentStore}，{@link EntityEffectStore} 和 {@link EntityVisualFlags}。生命值、效果、速度、方向、地面状态、视觉旗帜、设备和生存场在二进制保存/加载中保存。目标调度程序状态和攻击目标仅限运行时，如果需要，必须在加载后由模组重新附加。{@link #tick(World, long)}
 * 还可以运行 {@link Survival} 来实现生动的游戏体验实体；物品实体，射弹通过 {@link #ticksSurvival()} 选择退出。</p>
 */
public class Entity {

    public static final int MAX_FOOD_LEVEL = 20;
    public static final float MAX_SATURATION = 20.0f;
    public static final float DEFAULT_SATURATION = 5.0f;
    public static final int MAX_AIR_SUPPLY = 300;

    private final int id;
    private final EntityType type;
    private final EntityVitals vitals;
    private final EntityEquipmentStore equipment = new EntityEquipmentStore();
    private final EntityEffectStore effects = new EntityEffectStore();
    private final EntityVisualFlags visualFlags = new EntityVisualFlags();
    private final GoalScheduler goals = new GoalScheduler();
    private Vec3 position;
    private Vec3 velocity = Vec3.ZERO;
    private float yaw;
    private float pitch;
    private boolean onGround;
    private FluidState activeFluidState;
    private int targetEntityId = -1;
    int lastStepX;
    int lastStepY;
    int lastStepZ;
    boolean hasLastStep;

    public Entity(int id, EntityType type, Vec3 position) {
        this(id, type, position, Vec3.ZERO);
    }

    /** 创建一个具有初始速度的实体而不调用可重写的方法。 */
    protected Entity(int id, EntityType type, Vec3 position, Vec3 velocity) {
        if (id < 0) {
            throw new IllegalArgumentException("Entity id must be non-negative, got " + id);
        }
        this.id = id;
        this.type = Objects.requireNonNull(type, "type");
        this.position = Objects.requireNonNull(position, "position");
        this.velocity = Objects.requireNonNull(velocity, "velocity");
        this.vitals = new EntityVitals(type.settings().maxHealth());
    }

    public int id() {
        return id;
    }

    public EntityType type() {
        return type;
    }

    /** 实体边界框底部中心的位置。 */
    public Vec3 position() {
        return position;
    }

    public void setPosition(Vec3 position) {
        this.position = Objects.requireNonNull(position, "position");
    }

    public Vec3 velocity() {
        return velocity;
    }

    public void setVelocity(Vec3 velocity) {
        this.velocity = Objects.requireNonNull(velocity, "velocity");
    }

    public float yaw() {
        return yaw;
    }

    public void setYaw(float yaw) {
        if (!Float.isFinite(yaw)) {
            throw new IllegalArgumentException("Yaw must be finite");
        }
        this.yaw = yaw;
    }

    public float pitch() {
        return pitch;
    }

    public void setPitch(float pitch) {
        if (!Float.isFinite(pitch)) {
            throw new IllegalArgumentException("Pitch must be finite");
        }
        this.pitch = pitch;
    }

    public boolean isOnGround() {
        return onGround;
    }

    public void setOnGround(boolean onGround) {
        this.onGround = onGround;
    }

    /** 当前碰撞盒源自实体类型的宽度和高度。 */
    public Aabb boundingBox() {
        return Aabb.ofEntity(position, type.settings().width(), type.settings().height());
    }

    // ---------------------------------------------------------------- 健康与战斗

    public double maxHealth() {
        return vitals.maxHealth();
    }

    public double health() {
        return vitals.health();
    }

    /**
     * 取代实体的生命值。
     *
     * @throws IllegalArgumentException 如果健康状况为非有限、负数或高于最大健康状况
     */
    public void setHealth(double health) {
        vitals.setHealth(health);
    }

    public boolean isDead() {
        return vitals.isDead();
    }

    public boolean isAlive() {
        return !isDead();
    }

    /**
     * 将实体标记为死亡并清除其活动效果，而不触发删除回调。通常由 {@code Combat} 调用；世界删除是调用者的责任。
     */
    public void markDead() {
        vitals.markDead();
        effects.clear();
        this.targetEntityId = -1;
    }

    /**
     * 使用所提供的生命值复活死去的实体，清除主动效果并达到目标状态。用于重生流；调用者决定将实体放置在何处，并清除仅限运行时的流体跟踪。
     *
     * @throws IllegalArgumentException 如果健康是非有限的或外部的
     * {@code [0, maxHealth()]}
     */
    public void revive(double health) {
        vitals.revive(health);
        effects.clear();
        this.targetEntityId = -1;
        this.activeFluidState = null;
    }

    //  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  -  设备

    /** 返回 {@code slot} 或 {@link ItemStack#EMPTY} 中的堆栈。 */
    public ItemStack equipment(EquipmentSlot slot) {
        return equipment.equipment(slot);
    }

    public boolean hasEquipment(EquipmentSlot slot) {
        return equipment.hasEquipment(slot);
    }

    /**
     * {@code Equipment} 使用的原始设备槽位 setter 以及验证后的持久性。
     *
     * @throws IllegalArgumentException 如果堆栈违反槽位限制或声明为槽位
     */
    public void setEquipment(EquipmentSlot slot, ItemStack stack) {
        equipment.setEquipment(slot, stack);
    }

    /** 装备堆栈的快照不变，由槽位决定。 */
    public Map<EquipmentSlot, ItemStack> equipmentSnapshot() {
        return equipment.snapshot();
    }

    // ---------------------------------------------------------------- 生存场

    public int foodLevel() {
        return vitals.foodLevel();
    }

    public void setFoodLevel(int foodLevel) {
        vitals.setFoodLevel(foodLevel);
    }

    public float saturation() {
        return vitals.saturation();
    }

    public void setSaturation(float saturation) {
        vitals.setSaturation(saturation);
    }

    public float exhaustion() {
        return vitals.exhaustion();
    }

    public void setExhaustion(float exhaustion) {
        vitals.setExhaustion(exhaustion);
    }

    public void addExhaustion(float amount) {
        vitals.addExhaustion(amount);
    }

    public int airSupply() {
        return vitals.airSupply();
    }

    public void setAirSupply(int airSupply) {
        vitals.setAirSupply(airSupply);
    }

    public int invulnerabilityTicks() {
        return vitals.invulnerabilityTicks();
    }

    public void setInvulnerabilityTicks(int ticks) {
        vitals.setInvulnerabilityTicks(ticks);
    }

    /** 将 {@code delta} 添加到实体的速度；负 Y 击退被钳制以保持有限。 */
    public void applyKnockback(Vec3 delta) {
        Objects.requireNonNull(delta, "delta");
        setVelocity(velocity.add(delta));
    }

    // ---------------------------------------------------------------- 状态效果

    /** 按应用程序顺序返回活动效果实例的不可变快照。 */
    public List<MobEffectInstance> effects() {
        return effects.snapshot();
    }

    public boolean hasEffect(MobEffect effect) {
        return effects.has(effect);
    }

    public Optional<MobEffectInstance> effect(MobEffect effect) {
        return effects.find(effect);
    }

    MobEffectInstance effectInstance(MobEffect effect) {
        return effects.instance(effect);
    }

    Map<MobEffect, MobEffectInstance> effectInstances() {
        return effects.map();
    }

    void putEffectInstance(MobEffectInstance instance) {
        effects.put(instance);
    }

    MobEffectInstance removeEffectInstance(MobEffect effect) {
        return effects.remove(effect);
    }

    // ---------------------------------------------------------------- 视觉标志

    public void setVisualFlag(ResourceLocation flag, boolean active) {
        visualFlags.set(flag, active);
    }

    public boolean hasVisualFlag(ResourceLocation flag) {
        return visualFlags.has(flag);
    }

    /** 活动视觉标志的不可变快照。 */
    public Set<ResourceLocation> visualFlags() {
        return visualFlags.snapshot();
    }

    /**
     * 运行时-仅流体当前由 {@link dev.modvoxel.engine.fluid.FluidEvents} 跟踪；null 干燥时。没有坚持。
     */
    public FluidState activeFluidState() {
        return activeFluidState;
    }

    public void setActiveFluidState(FluidState activeFluidState) {
        this.activeFluidState = activeFluidState;
    }

    // ---------------------------------------------------------------- AI 目标和目标

    public GoalScheduler goals() {
        return goals;
    }

    /** 设定攻击目标；null 清除它。 */
    public void setTarget(Entity target) {
        this.targetEntityId = target == null ? -1 : target.id();
    }

    public void clearTarget() {
        this.targetEntityId = -1;
    }

    public int targetEntityId() {
        return targetEntityId;
    }

    /** 通过世界解决当前目标；死亡或缺失的目标产生空。 */
    public Optional<Entity> target(World world) {
        return Optional.ofNullable(targetOrNull(world));
    }

    /** 热 AI 路径的免分配目标查找；失踪或死亡时返回 null。 */
    public Entity targetOrNull(World world) {
        Objects.requireNonNull(world, "world");
        if (targetEntityId < 0) {
            return null;
        }
        Entity target = world.entityOrNull(targetEntityId);
        return target != null && target.isAlive() ? target : null;
    }

    // ---------------------------------------------------------------- 刻作响

    /**
     * 将这个实体提前 1 世界刻。刀枪不入刻衰减，主动效果运行其钩子并 {@link #tickBehavior(World, long)} 执行（默认为 AI 目标）。已死亡的实体被跳过。
     */
    public final void tick(World world, long currentTick) {
        Objects.requireNonNull(world, "world");
        if (isDead()) {
            return;
        }
        vitals.decrementInvulnerability();
        EffectRuntime.tickEntity(world, this, currentTick);
        if (isDead()) {
            return;
        }
        FluidContact contact = EntityPhysics.liquidContact(world, this);
        if (ticksSurvival()) {
            Survival.tick(world, this, currentTick, contact);
            if (isDead()) {
                return;
            }
        }
        FluidPhysics.tickEntity(world, this, currentTick, contact);
        if (isDead()) {
            return;
        }
        tickBehavior(world, currentTick);
    }

    /** 这个实体是否参与食物、再生、饥饿和空气规则。 */
    protected boolean ticksSurvival() {
        return true;
    }

    /** 每个刻行为钩子；基本实现运行实体的 AI 目标调度程序。 */
    protected void tickBehavior(World world, long currentTick) {
        if (!goals.isEmpty()) {
            goals.tick(new AiContext(world, this, currentTick));
        }
    }

    @Override
    public String toString() {
        return "Entity[id=" + id + ", position=" + position + ", onGround=" + onGround
                + ", health=" + health() + ", dead=" + isDead() + "]";
    }
}
