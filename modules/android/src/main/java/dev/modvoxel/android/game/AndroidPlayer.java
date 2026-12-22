package dev.modvoxel.android.game;

import dev.modvoxel.android.input.TouchSnapshot;
import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.effect.ParticleSystem;
import dev.modvoxel.client.player.PlayerBody;
import dev.modvoxel.client.player.PlayerDeathDrops;
import dev.modvoxel.client.scene.HotbarSlot;
import dev.modvoxel.client.scene.SceneCamera;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.target.EntityTargeting;
import dev.modvoxel.client.target.Targeting;
import dev.modvoxel.client.ui.HudState;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.action.BreakResult;
import dev.modvoxel.engine.block.SignBlockEntity;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.experience.Experience;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.menu.WorkstationMenu;
import dev.modvoxel.engine.survival.RespawnPoints;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 使用共享物理 {@link PlayerBody} 的 Android 第一人称控制器：重力、跳跃、扫掠碰撞、单方块跳跃提升、潜行边缘保护和自由飞行切换。消耗平台中立的 {@link TouchSnapshot} 输入；方块破坏和放置操作会经过引擎的
 * {@link BlockActions} 并在共享 {@link ChunkRenderer} 中标记触摸区块脏。破坏/放置通过共享 {@link ParticleSystem} 发射纹理粒子，并使用 PLACE 定位已放置的标记，放置操作会请求 Android 告示牌编辑器，不会直接放置方块。
 */
public final class AndroidPlayer {

    /** 共享 HUD 显示的快捷栏槽位的数量。 */
    public static final int HOTBAR_SIZE = 9;
    /** 库存界面和世界/配方工作流程使用的完整库存大小。 */
    public static final int INVENTORY_SIZE = 36;
    /** 断开/放置射线到达方块。 */
    public static final float DEFAULT_REACH = 5.5f;
    /** 飞行速度为每秒方块（匹配 {@link PlayerBody#FLY_SPEED}）。 */
    public static final double FLIGHT_SPEED = PlayerBody.FLY_SPEED;
    /** 与共享主体和桌面控制器匹配的外观/俯仰限制。 */
    public static final float MAX_PITCH_DEGREES = PlayerBody.MAX_PITCH_DEGREES;
    private static final double MAX_HORIZONTAL_COORD = 29_000_000.0;

    /** 世界光线投射的结果。 */
    public record RayHit(BlockPos block, BlockPos adjacent, BlockState state) {
    }

    private final World world;
    private final EventBus events;
    private final Inventory inventory;
    private final int hotbarSize;
    private final PlayerBody body;
    private final ParticleSystem particles;
    private Targeting.RayHit currentTarget;
    private int selectedSlot;
    private static final long TARGET_REFRESH_TICKS = 10L;
    private boolean targetDirty = true;
    private long lastTargetTick = Long.MIN_VALUE;
    private final PlayerPoseCache poseCache = new PlayerPoseCache();
    private SceneState cachedSceneState;
    private ProceduralAtlas cachedSceneAtlas;
    private int cachedSceneSelected;
    private final ItemStack[] cachedHotbarStacks = new ItemStack[SceneState.HOTBAR_SLOTS];
    private boolean sceneCacheValid;
    private HudState cachedHudState;
    private ProceduralAtlas cachedHudAtlas;
    private int cachedHudSelected;
    private final ItemStack[] cachedHudStacks = new ItemStack[SceneState.HOTBAR_SLOTS];
    private ItemStack cachedOffhandStack;
    private float cachedHealth = Float.NaN;
    private float cachedAir = Float.NaN;
    private float cachedFood = Float.NaN;
    private float cachedArmor = Float.NaN;
    private long experienceTotal;
    private long cachedExperience = -1L;
    private boolean hudCacheValid;
    private int lastRespawnCount;
    private PlayerBody.MoveInput cachedMoveInput;
    private int breakCount;
    private int placeCount;
    private BlockPos signOpenRequest;
    private BlockPos workstationOpenRequest;
    private int tradeOpenRequest;
    private float fovDegrees = SceneCamera.DEFAULT_FOV_DEGREES;
    private float lookSensitivity = 1.0f;
    private boolean invertY;

    public AndroidPlayer(World world, EventBus events, int hotbarSize) {
        this(world, events, hotbarSize, new ParticleSystem(Objects.requireNonNull(world, "world").seed()));
    }

    /** 创建具有明确确定性粒子系统的玩家。 */
    public AndroidPlayer(World world, EventBus events, int hotbarSize, ParticleSystem particles) {
        this.world = Objects.requireNonNull(world, "world");
        this.events = Objects.requireNonNull(events, "events");
        this.particles = Objects.requireNonNull(particles, "particles");
        if (hotbarSize < 1 || hotbarSize > 18) {
            throw new IllegalArgumentException("hotbarSize must be in [1, 18], got " + hotbarSize);
        }
        this.hotbarSize = hotbarSize;
        int inventorySize = Math.max(INVENTORY_SIZE, hotbarSize);
        this.inventory = new Inventory(inventorySize);
        PlayerHotbarSeeder.populate(world, inventory, hotbarSize);
        this.body = PlayerBody.spawn(world);
        refreshPose();
    }

    /** 支持该玩家的共享身体。 */
    public PlayerBody body() {
        return body;
    }

    /** 共享确定性粒子系统。 */
    public ParticleSystem particles() {
        return particles;
    }

    /**
     * 应用 1 个帧触摸输入和帧增量。
     *
     * @param input 从 {@code TouchControls#snapshot()} 不变的快照
     * @param deltaSeconds 固定帧时间（以秒为单位）
     * @param chunks 区块渲染器，其受影响的区块在编辑后被标记为脏
     * @param atlas 程序图集用于解析方块/粒子精灵；可能是 null
     */
    public void update(TouchSnapshot input, float deltaSeconds, ChunkRenderer chunks, ProceduralAtlas atlas) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(chunks, "chunks");
        if (!Float.isFinite(deltaSeconds) || deltaSeconds < 0.0f) {
            throw new IllegalArgumentException("deltaSeconds must be finite and non-negative");
        }
        float pitchDirection = invertY ? -1.0f : 1.0f;
        body.addLook(input.lookYawDegrees() * lookSensitivity,
                input.lookPitchDegrees() * lookSensitivity * pitchDirection);
        int previousSlot = selectedSlot;
        if (input.flyToggled()) {
            body.toggleFlying();
        }
        if (input.selectedSlot() >= 0) {
            selectedSlot = Math.floorMod(input.selectedSlot(), hotbarSize);
        }
        if (input.cycleHotbar()) {
            selectedSlot = Math.floorMod(selectedSlot + 1, hotbarSize);
        }
        if (selectedSlot != previousSlot && body.isUsingItem()) {
            body.stopUsingItem();
        }

        boolean poseChanged = refreshPose();
        boolean action = input.breakPressed() || input.placePressed();
        long tick = world.currentTick();
        if (action || targetDirty || poseChanged
                || lastTargetTick != Long.MIN_VALUE
                && tick != lastTargetTick && tick - lastTargetTick >= TARGET_REFRESH_TICKS) {
            currentTarget = computeTargeting();
            targetDirty = false;
            lastTargetTick = tick;
        }
        Targeting.RayHit hit = currentTarget;
        boolean acted = false;
        if (input.breakPressed() && hit != null) {
            breakTargeted(chunks, hit, atlas);
            acted = true;
        }
        if (input.placePressed()) {
            ItemStack held = inventory.getStack(selectedSlot);
            Optional<Entity> merchant = targetedMerchant(hit);
            if (merchant.isPresent()) {
                tradeOpenRequest = merchant.get().id();
                acted = true;
            } else if (body.isUsingItem()) {
                body.stopUsingItem();
                acted = true;
            } else if (hit != null && RespawnPoints.isBed(world, hit.block())) {
                RespawnPoints.bedRespawnPoint(world, hit.block()).ifPresent(body::setRespawnPoint);
                acted = true;
            } else if (hit != null && WorkstationMenu.isWorkstationBlock(world, hit.block())) {
                workstationOpenRequest = hit.block();
                acted = true;
            } else if (!held.isEmpty() && held.item().settings().isConsumable()
                    && body.startUsingItem(inventory, selectedSlot)) {
                acted = true;
            } else if (hit != null) {
                if (signBlockEntityAt(hit.block())) {
                    signOpenRequest = hit.block();
                } else {
                    placeTargeted(chunks, hit, atlas);
                    acted = true;
                }
            }
        }
        if (acted) {
            targetDirty = true;
            currentTarget = null;
        }

        boolean flying = body.isFlying();
        boolean sneak = input.downHeld() && !flying;
        float forwardInput = clamp(input.forward(), -1.0f, 1.0f);
        float strafeInput = clamp(input.strafe(), -1.0f, 1.0f);
        PlayerBody.MoveInput movement = cachedMoveInput;
        if (movement == null
                || Float.compare(movement.forward(), forwardInput) != 0
                || Float.compare(movement.strafe(), strafeInput) != 0
                || movement.jump() != input.upHeld()
                || movement.descend() != input.downHeld()
                || movement.sneak() != sneak) {
            movement = new PlayerBody.MoveInput(
                    forwardInput, strafeInput, input.upHeld(), input.downHeld(), false, sneak);
            cachedMoveInput = movement;
        }
        body.update(deltaSeconds, movement);
        if (body.respawnCount() > lastRespawnCount) {
            lastRespawnCount = body.respawnCount();
            if (!body.isCreative()) {
                body.lastDeathPosition().ifPresent(position ->
                        PlayerDeathDrops.dropInventoryAndEquipment(world, position, inventory, body));
            }
            hudCacheValid = false;
            sceneCacheValid = false;
        }
        if (refreshPose()) {
            targetDirty = true;
        }
    }

    /** 应用以度为单位的外观增量（正偏航向左转，正俯仰向上看）。 */
    public void applyLook(float yawDeltaDegrees, float pitchDeltaDegrees) {
        body.addLook(yawDeltaDegrees, pitchDeltaDegrees);
        if (refreshPose()) {
            targetDirty = true;
        }
    }

    /** 将持续的客户端状态、夹紧位置和槽位恢复到安全的世界范围。 */
    public void restoreState(PlayerState state) {
        Objects.requireNonNull(state, "state");
        body.stopUsingItem();
        double x = clampCoord(state.x());
        double z = clampCoord(state.z());
        double minY = world.minY() + 0.25;
        double maxY = world.maxYExclusive() + 64.0;
        double y = Math.max(minY, Math.min(maxY, state.y()));
        body.teleport(new Vec3(x, y, z));
        body.setYawDegrees(state.yawDegrees());
        body.setPitchDegrees(state.pitchDegrees());
        body.setFlying(state.flying());
        if (state.dead()) {
            body.entity().markDead();
        } else {
            body.entity().revive(state.health());
        }
        body.entity().setFoodLevel(state.foodLevel());
        body.entity().setSaturation(state.saturation());
        body.entity().setExhaustion(state.exhaustion());
        body.entity().setAirSupply(state.airSupply());
        if (state.hasRespawnPoint()) {
            body.setRespawnPoint(new Vec3(state.respawnX(), state.respawnY(), state.respawnZ()));
        } else {
            body.clearRespawnPoint();
        }
        selectedSlot = Math.floorMod(state.selectedSlot(), hotbarSize);
        refreshPose();
        targetDirty = true;
        currentTarget = null;
        hudCacheValid = false;
    }

    /** 捕获当前玩家状态、生存字段与重生点以保持所提供的标准化时间。 */
    public PlayerState captureState(float timeOfDay) {
        Vec3 feet = body.feetPosition();
        var respawn = body.respawnPoint();
        return new PlayerState(
                feet.x(), feet.y(), feet.z(),
                body.yawDegrees(), body.pitchDegrees(),
                Math.floorMod(selectedSlot, SceneState.HOTBAR_SLOTS),
                body.isFlying(),
                timeOfDay,
                body.health(),
                body.foodLevel(),
                body.saturation(),
                body.exhaustion(),
                body.airSupply(),
                body.entity().isDead(),
                respawn.isPresent(),
                respawn.map(Vec3::x).orElse(0.0),
                respawn.map(Vec3::y).orElse(0.0),
                respawn.map(Vec3::z).orElse(0.0));
    }

    private void breakTargeted(ChunkRenderer chunks, Targeting.RayHit hit, ProceduralAtlas atlas) {
        BreakResult result = BlockActions.breakBlock(world, events, inventory, -1, hit.block());
        if (result.broken()) {
            chunks.markDirty(hit.block().x(), hit.block().z());
            breakCount++;
            AtlasSprite sprite = blockSprite(hit.state(), atlas);
            particles.spawnBlockDebris(
                    hit.block().center(), sprite, hit.state().block().settings().hardness());
        }
    }

    private void placeTargeted(ChunkRenderer chunks, Targeting.RayHit hit, ProceduralAtlas atlas) {
        boolean placed = BlockActions.tryPlace(world, events, inventory, selectedSlot, hit.adjacent());
        if (placed) {
            chunks.markDirty(hit.adjacent().x(), hit.adjacent().z());
            placeCount++;
            BlockState placedState = world.getBlockState(hit.adjacent().x(), hit.adjacent().y(),
                    hit.adjacent().z());
            particles.spawnPlacePuff(hit.adjacent().center(), blockColor(placedState, atlas, 0xBFD9F0));
        }
    }

    /** 针对非空气、非液体方块追踪相机前向光线。 */
    public RayHit raycast() {
        Targeting.RayHit hit = targeting();
        return hit == null ? null : new RayHit(hit.block(), hit.adjacent(), hit.state());
    }

    /** 用于选择和动作解析的共享目标命中。 */
    public Targeting.RayHit targeting() {
        return computeTargeting();
    }

    private Targeting.RayHit computeTargeting() {
        refreshPose();
        return Targeting.raycast(world, poseCache.eyePosition(), poseCache.lookVector(), DEFAULT_REACH);
    }

    /** 用于渲染叠加层的当前光线投射目标，或 null。 */
    public Targeting.RayHit currentTarget() {
        return currentTarget;
    }

    /** 在模态 UI 打开或关闭后重置定位。 */
    public void resetTargeting() {
        currentTarget = null;
        targetDirty = true;
        lastTargetTick = Long.MIN_VALUE;
        signOpenRequest = null;
        workstationOpenRequest = null;
        tradeOpenRequest = 0;
    }

    /** 返回并清除目标标志方块或 null 的标志打开请求。 */
    public BlockPos pollSignOpenRequest() {
        BlockPos requested = signOpenRequest;
        signOpenRequest = null;
        return requested;
    }

    /** 返回并清除待打开工作站菜单的位置或 null。 */
    public BlockPos pollWorkstationOpenRequest() {
        BlockPos requested = workstationOpenRequest;
        workstationOpenRequest = null;
        return requested;
    }

    /** 返回并清除待打开交易界面的实体 id，或 0 表示没有请求。 */
    public int pollTradeOpenRequest() {
        int requested = tradeOpenRequest;
        tradeOpenRequest = 0;
        return requested;
    }

    private Optional<Entity> targetedMerchant(Targeting.RayHit blockHit) {
        refreshPose();
        Vec3 eye = poseCache.eyePosition();
        Vec3 look = poseCache.lookVector();
        var entityHit = EntityTargeting.raycast(world, eye, look, DEFAULT_REACH);
        if (entityHit.isEmpty()) {
            return Optional.empty();
        }
        Entity entity = entityHit.get().entity();
        Registry<dev.modvoxel.api.content.EntityType> types =
                world.registries().registry(Registries.ENTITY_TYPE);
        String path = types.keyOf(entity.type())
                .map(key -> key.location().path()).orElse("");
        if (!"villager".equals(path) && !"wandering_trader".equals(path)) {
            return Optional.empty();
        }
        if (blockHit != null) {
            Vec3 blockCenter = new Vec3(
                    blockHit.block().x() + 0.5, blockHit.block().y() + 0.5,
                    blockHit.block().z() + 0.5);
            if (eye.distanceTo(blockCenter) < entityHit.get().distance()) {
                return Optional.empty();
            }
        }
        return Optional.of(entity);
    }

    /** 当 {@code pos} 处的方块有活体符号方块实体时为真。 */
    public boolean signBlockEntityAt(BlockPos pos) {
        Objects.requireNonNull(pos, "pos");
        return world.getBlockEntity(pos)
                .filter(SignBlockEntity.class::isInstance)
                .isPresent();
    }

    /**
     * 根据该玩家的姿势和库存构建平台中立的每帧场景状态。
     */
    public SceneState sceneState(ProceduralAtlas atlas) {
        Objects.requireNonNull(atlas, "atlas");
        boolean poseChanged = refreshPose();
        int displayedSlots = Math.min(hotbarSize, SceneState.HOTBAR_SLOTS);
        boolean hotbarChanged = !sceneCacheValid || cachedSceneAtlas != atlas
                || cachedSceneSelected != selectedSlot;
        if (!hotbarChanged) {
            for (int index = 0; index < displayedSlots; index++) {
                if (inventory.getStack(index) != cachedHotbarStacks[index]) {
                    hotbarChanged = true;
                    break;
                }
            }
        }
        if (!poseChanged && !hotbarChanged && cachedSceneState != null) {
            return cachedSceneState;
        }
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        List<HotbarSlot> slots = new ArrayList<>(displayedSlots);
        for (int index = 0; index < displayedSlots; index++) {
            ItemStack stack = inventory.getStack(index);
            cachedHotbarStacks[index] = stack;
            if (stack.isEmpty()) {
                slots.add(HotbarSlot.EMPTY);
            } else {
                String name = items.keyOf(stack.item())
                        .map(key -> key.location().toString())
                        .orElse("item");
                slots.add(HotbarSlot.fromStack(stack, atlas, name));
            }
        }
        for (int index = displayedSlots; index < cachedHotbarStacks.length; index++) {
            cachedHotbarStacks[index] = null;
        }
        SceneCamera camera = new SceneCamera(
                poseCache.eyePosition(), poseCache.yaw(), poseCache.pitch(),
                fovDegrees, SceneCamera.DEFAULT_NEAR_PLANE);
        cachedSceneState = new SceneState(camera, Math.floorMod(selectedSlot, SceneState.HOTBAR_SLOTS), slots);
        cachedSceneAtlas = atlas;
        cachedSceneSelected = selectedSlot;
        sceneCacheValid = true;
        return cachedSceneState;
    }

    /**
     * 根据真实玩家/库存数据构建共享添加剂 HUD 状态。健康和空气来自共同的生存体；饥饿和盔甲将不存在，直到共享游戏层暴露权威值（从未捏造）。
     */
    public HudState hudState(ProceduralAtlas atlas) {
        Objects.requireNonNull(atlas, "atlas");
        SceneState scene = sceneState(atlas);
        ItemStack offhandStack = body.get(EquipmentSlot.OFF_HAND);
        float healthScale = body.maxHealth() > 0.0
                ? (float) (HudState.HEALTH_MAX / body.maxHealth()) : 1.0f;
        float health = (float) (body.health() * healthScale);
        float air = (float) body.airSupply();
        float food = (float) body.foodLevel();
        int armorPoints = 0;
        for (EquipmentSlot slot : new EquipmentSlot[] {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack equipped = body.get(slot);
            if (equipped != null && !equipped.isEmpty()) {
                armorPoints += equipped.item().settings().armorPoints();
            }
        }
        float armor = Math.min(HudState.ARMOR_MAX, armorPoints);
        int selected = scene.selectedHotbarSlot();
        int displayedSlots = Math.min(hotbarSize, SceneState.HOTBAR_SLOTS);
        boolean changed = !hudCacheValid || cachedHudAtlas != atlas
                || cachedHudSelected != selected
                || cachedOffhandStack != offhandStack
                || Float.compare(cachedHealth, health) != 0
                || Float.compare(cachedAir, air) != 0
                || Float.compare(cachedFood, food) != 0
                || Float.compare(cachedArmor, armor) != 0
                || cachedExperience != experienceTotal;
        if (!changed) {
            for (int index = 0; index < displayedSlots; index++) {
                if (inventory.getStack(index) != cachedHudStacks[index]) {
                    changed = true;
                    break;
                }
            }
        }
        if (!changed && cachedHudState != null) {
            return cachedHudState;
        }
        List<HotbarSlot> hotbar = scene.hotbarSlots();
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        List<Float> durability = new ArrayList<>(hotbar.size());
        for (int index = 0; index < hotbar.size(); index++) {
            ItemStack stack = inventory.getStack(index);
            cachedHudStacks[index] = stack;
            float fraction = -1.0f;
            if (!stack.isEmpty() && stack.item().isDamageable()
                    && stack.item().maxDamage() > 0 && stack.damage() > 0) {
                fraction = Math.max(0.0f,
                        1.0f - stack.damage() / (float) stack.item().maxDamage());
            }
            durability.add(fraction);
        }
        for (int index = hotbar.size(); index < cachedHudStacks.length; index++) {
            cachedHudStacks[index] = null;
        }
        HotbarSlot offhand = offhandStack == null || offhandStack.isEmpty()
                ? HotbarSlot.EMPTY
                : HotbarSlot.fromStack(offhandStack, atlas, itemName(items, offhandStack.item()));
        HudState.Bars bars = new HudState.Bars(health, food, air, armor,
                experienceLevel(), experienceFraction());
        cachedHudState = new HudState(
                selected, hotbar, durability, offhand, bars,
                null, "", HudState.CrosshairStyle.DEFAULT, false,
                List.of(), null, 0.0f, 0.0f);
        cachedHudAtlas = atlas;
        cachedHudSelected = selected;
        cachedOffhandStack = offhandStack;
        cachedHealth = health;
        cachedAir = air;
        cachedFood = food;
        cachedArmor = armor;
        cachedExperience = experienceTotal;
        hudCacheValid = true;
        return cachedHudState;
    }

    private static String itemName(Registry<Item> items, Item item) {
        return items.keyOf(item).map(key -> key.location().toString()).orElse("item");
    }

    private boolean refreshPose() {
        boolean changed = poseCache.refresh(body, fovDegrees);
        if (changed) {
            sceneCacheValid = false;
        }
        return changed;
    }

    public Inventory inventory() {
        return inventory;
    }

    /** 累计经验点数。 */
    public long experienceTotal() {
        return experienceTotal;
    }

    /** 当前经验等级。 */
    public int experienceLevel() {
        return Experience.levelForTotal(experienceTotal);
    }

    /** 当前等级内经验进度。 */
    public int experienceProgress() {
        return Experience.progressForTotal(experienceTotal);
    }

    /** 当前等级内归一化经验进度。 */
    public float experienceFraction() {
        return Experience.fractionForTotal(experienceTotal);
    }

    /** 设置累计经验点数。 */
    public void setExperienceTotal(long total) {
        if (total < 0L || total > Experience.MAX_TOTAL) {
            throw new IllegalArgumentException("Experience total out of range: " + total);
        }
        experienceTotal = total;
        hudCacheValid = false;
    }

    /** 增加经验点数并返回新的累计值。 */
    public long addExperience(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Experience amount must not be negative");
        }
        experienceTotal = Experience.add(experienceTotal, amount);
        hudCacheValid = false;
        return experienceTotal;
    }

    public int selectedSlot() {
        return selectedSlot;
    }

    /** 眼睛位置（相机位置）。 */
    public Vec3 position() {
        refreshPose();
        return poseCache.eyePosition();
    }

    /** 脚的位置（碰撞箱的底部中心）。 */
    public Vec3 feetPosition() {
        return body.feetPosition();
    }

    public Vec3 velocity() {
        return body.velocity();
    }

    public boolean isOnGround() {
        return body.isOnGround();
    }

    public boolean isFlying() {
        return body.isFlying();
    }

    public void setFlying(boolean flying) {
        body.setFlying(flying);
    }

    public float yawDegrees() {
        return body.yawDegrees();
    }

    public float pitchDegrees() {
        return body.pitchDegrees();
    }

    public float fovDegrees() {
        return fovDegrees;
    }

    /** 应用共享 UI 设置中经过验证的垂直 FOV（以度为单位）。 */
    public void setFovDegrees(float newFovDegrees) {
        if (!Float.isFinite(newFovDegrees) || newFovDegrees <= 1.0f || newFovDegrees >= 179.0f) {
            throw new IllegalArgumentException("fovDegrees must be finite and in (1, 179)");
        }
        fovDegrees = newFovDegrees;
    }

    public float lookSensitivity() {
        return lookSensitivity;
    }

    public boolean invertY() {
        return invertY;
    }

    public void setLookOptions(float sensitivity, boolean newInvertY) {
        if (!Float.isFinite(sensitivity) || sensitivity <= 0.0f) {
            throw new IllegalArgumentException("Look sensitivity must be finite and positive");
        }
        lookSensitivity = sensitivity;
        invertY = newInvertY;
    }

    public int breakCount() {
        return breakCount;
    }

    public int placeCount() {
        return placeCount;
    }

    private AtlasSprite blockSprite(BlockState state, ProceduralAtlas atlas) {
        if (atlas == null || state == null) {
            return null;
        }
        ResourceLocation blockId = world.registries().registry(Registries.BLOCK)
                .keyOf(state.block())
                .map(key -> key.location())
                .orElse(null);
        if (blockId == null) {
            return null;
        }
        return atlas.findSprite(ProceduralAtlas.spriteId(blockId)).orElse(null);
    }

    private int blockColor(BlockState state, ProceduralAtlas atlas, int fallback) {
        if (atlas == null || state == null) {
            return fallback;
        }
        ResourceLocation blockId = world.registries().registry(Registries.BLOCK)
                .keyOf(state.block())
                .map(key -> key.location())
                .orElse(null);
        if (blockId != null && atlas.findSprite(ProceduralAtlas.spriteId(blockId)).isPresent()) {
            return atlas.averageColor(blockId);
        }
        return fallback;
    }

    private static double clampCoord(double value) {
        return Math.max(-MAX_HORIZONTAL_COORD, Math.min(MAX_HORIZONTAL_COORD, value));
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
