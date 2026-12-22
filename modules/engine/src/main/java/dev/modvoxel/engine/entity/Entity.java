package dev.modvoxel.engine.entity;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.ai.AiContext;
import dev.modvoxel.engine.ai.GoalScheduler;
import dev.modvoxel.engine.block.DataTag;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.fluid.FluidPhysics;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.engine.experience.Experience;
import dev.modvoxel.engine.survival.FallDamage;
import dev.modvoxel.engine.survival.Survival;
import dev.modvoxel.engine.world.World;

import java.util.Collections;
import java.util.LinkedHashMap;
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
    public static final int MAX_DATA_ENTRIES = 1024;

    /** 实体累计经验点数（持久数据键）。 */
    public static final String EXPERIENCE_TOTAL_KEY = "experience_total";
    /** 实体击杀/死亡时授予的经验奖励（持久数据键）。 */
    public static final String EXPERIENCE_REWARD_KEY = "experience_reward";
    /** 乘客实体保存的载具实体 id；缺省表示未骑乘。 */
    public static final String VEHICLE_ID_KEY = "vehicle_id";

    private final int id;
    private final EntityType type;
    private final EntityVitals vitals;
    private final EntityEquipmentStore equipment = new EntityEquipmentStore();
    private final EntityEffectStore effects = new EntityEffectStore();
    private final EntityVisualFlags visualFlags = new EntityVisualFlags();
    private final GoalScheduler goals = new GoalScheduler();
    private final Map<String, DataTag> data = new LinkedHashMap<>();
    private final FallDamage.Tracker fallTracker = new FallDamage.Tracker();
    private Vec3 position;
    private Vec3 velocity = Vec3.ZERO;
    private float yaw;
    private float pitch;
    private boolean onGround;
    private int portalCooldownTicks;
    private FluidState activeFluidState;
    private int targetEntityId = -1;
    private Entity vehicle;
    private final List<Entity> passengers = new java.util.ArrayList<>();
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

    /** 尚未衰减的传送冷却刻数；运行时状态，不写入单世界存档格式。 */
    public int portalCooldownTicks() {
        return portalCooldownTicks;
    }

    /** 设置传送冷却刻数；负数视为零。 */
    public void setPortalCooldownTicks(int ticks) {
        this.portalCooldownTicks = Math.max(0, ticks);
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
        fallTracker.reset();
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

    // ---------------------------------------------------------------- 经验

    /** 累计经验点数，持久化在实体数据键中。 */
    public long experienceTotal() {
        long total = getLong(EXPERIENCE_TOTAL_KEY, 0L);
        return Math.max(0L, Math.min(Experience.MAX_TOTAL, total));
    }

    public void setExperienceTotal(long total) {
        if (total < 0 || total > Experience.MAX_TOTAL) {
            throw new IllegalArgumentException(
                    "Experience total must be in [0, " + Experience.MAX_TOTAL + "], got " + total);
        }
        putLong(EXPERIENCE_TOTAL_KEY, total);
    }

    public int experienceLevel() {
        return Experience.levelForTotal(experienceTotal());
    }

    public int experienceProgress() {
        return Experience.progressForTotal(experienceTotal());
    }

    public int experienceToNextLevel() {
        return Experience.nextLevelCostForTotal(experienceTotal());
    }

    public float experienceFraction() {
        return Experience.fractionForTotal(experienceTotal());
    }

    /** 增加经验点数并返回新的累计点数。 */
    public long addExperience(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Experience amount must not be negative");
        }
        long next = Experience.add(experienceTotal(), amount);
        setExperienceTotal(next);
        return next;
    }

    /** 尝试扣除整等级；不足时返回 false 且不改变累计点数。 */
    public boolean spendExperienceLevels(int levels) {
        if (levels < 0) {
            throw new IllegalArgumentException("Experience levels must not be negative");
        }
        long total = experienceTotal();
        if (!Experience.canSpendLevels(total, levels)) {
            return false;
        }
        setExperienceTotal(Experience.spendLevels(total, levels));
        return true;
    }

    /** 死亡掉落经验奖励；未设置时为 0。 */
    public int experienceReward() {
        return Math.max(0, getInt(EXPERIENCE_REWARD_KEY, 0));
    }

    public void setExperienceReward(int reward) {
        if (reward < 0 || reward > 32_767) {
            throw new IllegalArgumentException("Experience reward must be in [0, 32767], got " + reward);
        }
        putInt(EXPERIENCE_REWARD_KEY, reward);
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
        setTargetEntityId(target == null ? -1 : target.id());
    }

    public void clearTarget() {
        this.targetEntityId = -1;
    }

    /** 直接设置攻击目标 id，用于从存档恢复尚未解析的目标。 */
    public void setTargetEntityId(int targetEntityId) {
        if (targetEntityId < -1) {
            throw new IllegalArgumentException("Target entity id must be -1 or non-negative");
        }
        this.targetEntityId = targetEntityId;
    }

    public int targetEntityId() {
        return targetEntityId;
    }

    // ---------------------------------------------------------------- 载具与乘客

    /** 当前乘坐的载具，或 {@code null}。 */
    public Entity vehicle() {
        return vehicle;
    }

    public boolean isRiding() {
        return vehicle != null;
    }

    /** 当前乘客的不可变快照。 */
    public List<Entity> passengers() {
        return List.copyOf(passengers);
    }

    public boolean isVehicle() {
        return !passengers.isEmpty();
    }

    /** 该实体可承载的乘客数量；普通实体默认 1。 */
    public int maxPassengers() {
        return 1;
    }

    /** 座位在世界中的脚部位置；默认位于载具中心。 */
    public Vec3 seatPosition(World world, int seatIndex) {
        Objects.requireNonNull(world, "world");
        if (seatIndex < 0 || seatIndex >= maxPassengers()) {
            throw new IllegalArgumentException("Seat index outside [0, " + maxPassengers() + ")");
        }
        return position;
    }

    /** 载具每刻接收控制输入；普通实体忽略。 */
    public void control(float forward, float strafe, boolean jumping) {
    }

    /**
     * 开始乘坐 {@code target}。校验自身、目标、循环和座位上限；成功时更新持久化关系并移动乘客到座位。
     */
    public boolean startRiding(World world, Entity target) {
        return startRiding(world, target, false);
    }

    /** 恢复关系时不重写持久化数据。 */
    public boolean startRiding(World world, Entity target, boolean restoring) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(target, "target");
        if (target == this || target.isDead() || !target.isAlive() || target.vehicle() != null) {
            return false;
        }
        Entity cursor = target;
        while (cursor != null) {
            if (cursor == this) {
                return false;
            }
            cursor = cursor.vehicle();
        }
        if (target.passengers.size() >= target.maxPassengers()) {
            return false;
        }
        if (vehicle != null) {
            stopRiding(world);
        }
        this.vehicle = target;
        target.passengers.add(this);
        if (!restoring) {
            putInt(VEHICLE_ID_KEY, target.id());
        }
        int seat = target.passengers.indexOf(this);
        setPosition(target.seatPosition(world, seat));
        setVelocity(target.velocity());
        setOnGround(false);
        return true;
    }

    /** 将一个乘客放到该载具的下一可用座位。 */
    public boolean addPassenger(World world, Entity passenger) {
        Objects.requireNonNull(passenger, "passenger");
        return passenger.startRiding(world, this);
    }

    /** 从该载具移除指定乘客。 */
    public boolean removePassenger(World world, Entity passenger) {
        Objects.requireNonNull(passenger, "passenger");
        if (passenger.vehicle() != this) {
            return false;
        }
        passenger.stopRiding(world);
        return true;
    }

    /** 离开当前载具并把实体放到载具位置。 */
    public void stopRiding(World world) {
        Entity old = vehicle;
        if (old == null) {
            return;
        }
        old.passengers.remove(this);
        this.vehicle = null;
        removeData(VEHICLE_ID_KEY);
        setPosition(old.position());
        setVelocity(old.velocity());
        setOnGround(false);
    }

    /** 在移除实体前清理双向关系。 */
    public void onEntityRemoved(World world) {
        if (vehicle != null) {
            stopRiding(world);
        }
        for (Entity passenger : new java.util.ArrayList<>(passengers)) {
            passenger.stopRiding(world);
        }
    }

    /** 乘客每刻被载具带动；默认对齐座位并复制载具速度。 */
    protected void tickRiding(World world, long currentTick) {
        Entity carrier = vehicle;
        if (carrier == null) {
            return;
        }
        int seat = carrier.passengers.indexOf(this);
        if (seat >= 0) {
            setPosition(carrier.seatPosition(world, Math.min(seat, carrier.maxPassengers() - 1)));
        }
        setVelocity(carrier.velocity());
        setYaw(carrier.yaw());
        setPitch(carrier.pitch());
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

    // ---------------------------------------------------------------- 模组持久化数据

    /** 存储键入值，替换同一键下的任何先前值。 */
    public void putData(String key, DataTag value) {
        validateDataKey(key);
        Objects.requireNonNull(value, "value");
        if (!data.containsKey(key) && data.size() >= MAX_DATA_ENTRIES) {
            throw new IllegalStateException(
                    "Entity " + id + " cannot hold more than " + MAX_DATA_ENTRIES + " data entries");
        }
        data.put(key, value);
    }

    public Optional<DataTag> data(String key) {
        validateDataKey(key);
        return Optional.ofNullable(data.get(key));
    }

    public DataTag getDataOrDefault(String key, DataTag fallback) {
        validateDataKey(key);
        Objects.requireNonNull(fallback, "fallback");
        return data.getOrDefault(key, fallback);
    }

    public Optional<DataTag> removeData(String key) {
        validateDataKey(key);
        return Optional.ofNullable(data.remove(key));
    }

    public void clearData() {
        data.clear();
    }

    /** 插入顺序中所有数据条目的不可变快照。 */
    public Map<String, DataTag> dataSnapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }

    public Set<String> dataKeys() {
        return Collections.unmodifiableSet(new java.util.LinkedHashSet<>(data.keySet()));
    }

    public void putInt(String key, int value) {
        putData(key, DataTag.ofInt(value));
    }

    public int getInt(String key, int fallback) {
        DataTag tag = data.get(validateDataKey(key));
        return tag instanceof DataTag.IntTag intTag ? intTag.value() : fallback;
    }

    public void putLong(String key, long value) {
        putData(key, DataTag.ofLong(value));
    }

    public long getLong(String key, long fallback) {
        DataTag tag = data.get(validateDataKey(key));
        return tag instanceof DataTag.LongTag longTag ? longTag.value() : fallback;
    }

    public void putBoolean(String key, boolean value) {
        putData(key, DataTag.ofBoolean(value));
    }

    public boolean getBoolean(String key, boolean fallback) {
        DataTag tag = data.get(validateDataKey(key));
        return tag instanceof DataTag.BooleanTag booleanTag ? booleanTag.value() : fallback;
    }

    public void putString(String key, String value) {
        putData(key, DataTag.ofString(value));
    }

    public String getString(String key, String fallback) {
        DataTag tag = data.get(validateDataKey(key));
        return tag instanceof DataTag.StringTag stringTag ? stringTag.value() : fallback;
    }

    public void putDouble(String key, double value) {
        putData(key, DataTag.ofDouble(value));
    }

    public double getDouble(String key, double fallback) {
        DataTag tag = data.get(validateDataKey(key));
        return tag instanceof DataTag.DoubleTag doubleTag ? doubleTag.value() : fallback;
    }

    public static String validateDataKey(String key) {
        if (key == null) {
            throw new IllegalArgumentException("Entity data key must not be null");
        }
        int length = key.length();
        if (length < 1 || length > 128) {
            throw new IllegalArgumentException(
                    "Entity data key '" + key + "' must be 1..128 characters of [a-zA-Z0-9_.-]");
        }
        for (int index = 0; index < length; index++) {
            char character = key.charAt(index);
            boolean valid = (character >= 'a' && character <= 'z')
                    || (character >= 'A' && character <= 'Z')
                    || (character >= '0' && character <= '9')
                    || character == '_' || character == '.' || character == '-';
            if (!valid) {
                throw new IllegalArgumentException(
                        "Entity data key '" + key + "' must be 1..128 characters of [a-zA-Z0-9_.-]");
            }
        }
        return key;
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
        if (vehicle != null) {
            if (vehicle.isDead()) {
                stopRiding(world);
            } else {
                tickRiding(world, currentTick);
                return;
            }
        }
        vitals.decrementInvulnerability();
        if (portalCooldownTicks > 0) {
            portalCooldownTicks--;
        }
        EffectRuntime.tickEntity(world, this, currentTick);
        if (isDead()) {
            return;
        }
        FluidContact contact = EntityPhysics.liquidContact(world, this);
        if (ticksSurvival()) {
            int fireTicks = getInt("fire_ticks", 0);
            if (fireTicks > 0) {
                if (contact.isFluid()) {
                    putInt("fire_ticks", 0);
                } else {
                    if (fireTicks % 20 == 0) {
                        Combat.damage(world, this, DamageSource.of(DamageKind.FIRE), 1.0, Vec3.ZERO);
                        if (isDead()) {
                            return;
                        }
                    }
                    putInt("fire_ticks", fireTicks - 1);
                }
            }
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
        if (!isDead() && ticksSurvival()) {
            tickFall(world, contact);
        }
    }

    private void tickFall(World world, FluidContact contact) {
        boolean fallImmune = contact.touching() || getBoolean("no_fall", false);
        double landedDistance = fallTracker.observe(position.y(), isOnGround(), fallImmune);
        if (landedDistance > 0.0) {
            FallDamage.apply(world, this, landedDistance);
        }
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
