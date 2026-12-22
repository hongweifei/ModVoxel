package dev.modvoxel.desktop.player;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.effect.ParticleSystem;
import dev.modvoxel.client.player.PlayerBody;
import dev.modvoxel.client.player.PlayerDeathDrops;
import dev.modvoxel.client.scene.SceneCamera;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.target.BlockBreakProgress;
import dev.modvoxel.client.target.EntityTargeting;
import dev.modvoxel.client.target.Targeting;
import dev.modvoxel.client.ui.UiKeybindings;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.desktop.client.ClientWindow;
import dev.modvoxel.desktop.input.InputState;
import dev.modvoxel.desktop.input.UiInputMapping;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.action.BreakResult;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.survival.RespawnPoints;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.scene.Camera;
import dev.modvoxel.render.texture.AtlasSprite;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 桌面第一人称控制器：共享物理 {@link PlayerBody} 运动（重力、跳跃、加速、潜行、冲刺、F/双倍空间自由飞行切换）、鼠标外观、热键选择、通过 {@link Targeting}/{@link BlockBreakProgress} 按住即可打破进度、真实 {@link BlockActions} 放置/打破、粒子和
 * 36-槽位库存。
 */
public final class PlayerController {

    public static final int HOTBAR_SIZE = 9;
    public static final int INVENTORY_SIZE = 36;
    public static final float DEFAULT_REACH = 5.5f;
    private static final long DOUBLE_TAP_NANOS = 300_000_000L;

    private final World world;
    private final EventBus events;
    private final Inventory inventory;
    private final int hotbarSize;
    private final PlayerBody body;
    private final ParticleSystem particles;
    private final PlayerParticles particleEffects;
    private final PlayerSceneStateCache sceneStateCache = new PlayerSceneStateCache();
    private final BlockBreakProgress breakProgress = new BlockBreakProgress();
    private Targeting.RayHit currentTarget;
    private int selectedSlot;
    private int breakCount;
    private int placeCount;
    private long lastSpaceTapNanos;
    private UiKeybindings keybindings = new UiKeybindings();
    private float fovDegrees = SceneCamera.DEFAULT_FOV_DEGREES;
    private float lookMultiplier = 1.0f;
    private boolean invertY;
    private ItemStack lastPickedUp = ItemStack.EMPTY;
    private int lastRespawnCount;

    public PlayerController(World world, EventBus events, int hotbarSize) {
        this(world, events, hotbarSize, new ParticleSystem(Objects.requireNonNull(world, "world").seed()));
    }

    public PlayerController(World world, EventBus events, int hotbarSize, ParticleSystem particles) {
        this.world = Objects.requireNonNull(world, "world");
        this.events = Objects.requireNonNull(events, "events");
        this.particles = Objects.requireNonNull(particles, "particles");
        this.particleEffects = new PlayerParticles(this.world, this.particles);
        if (hotbarSize < 1 || hotbarSize > 18) {
            throw new IllegalArgumentException("hotbarSize must be in [1, 18], got " + hotbarSize);
        }
        this.hotbarSize = hotbarSize;
        int inventorySize = Math.max(INVENTORY_SIZE, hotbarSize);
        this.inventory = new Inventory(inventorySize);
        populateHotbar();
        this.body = PlayerBody.spawn(world);
    }

    private void populateHotbar() {
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        List<ItemEntry> entries = sortedItems(items);
        List<Item> placeables = new ArrayList<>();
        for (ItemEntry entry : entries) {
            if (entry.item().settings().placeableBlock().isPresent()) {
                placeables.add(entry.item());
            }
        }
        int hotbarFilled = 0;
        for (int index = 0; index < Math.min(hotbarSize, 9) && index < placeables.size(); index++) {
            Item item = placeables.get(index);
            inventory.setStack(index, ItemStack.of(item, Math.min(64, item.maxStackSize())));
            hotbarFilled++;
        }
        // 用剩余内容填充存储槽位，以便库存界面具有真实的物品。
        int storageSlot = 9;
        for (ItemEntry entry : entries) {
            if (storageSlot >= INVENTORY_SIZE) {
                break;
            }
            Item item = entry.item();
            boolean alreadyHotbar = false;
            for (int index = 0; index < hotbarFilled; index++) {
                if (inventory.getStack(index).item() == item) {
                    alreadyHotbar = true;
                    break;
                }
            }
            if (alreadyHotbar) {
                continue;
            }
            int count = item.isDamageable() ? 1 : Math.min(64, item.maxStackSize());
            inventory.setStack(storageSlot++, ItemStack.of(item, count));
        }
    }

    private record ItemEntry(ResourceLocation id, Item item) {
    }

    private static List<ItemEntry> sortedItems(Registry<Item> items) {
        List<ItemEntry> entries = new ArrayList<>(items.size());
        for (Item item : items.values()) {
            ResourceLocation id = items.keyOf(item).map(key -> key.location())
                    .orElse(ResourceLocation.of("modvoxel", "unknown"));
            entries.add(new ItemEntry(id, item));
        }
        entries.sort(Comparator.comparing(entry -> entry.id()));
        return entries;
    }

    public PlayerBody body() {
        return body;
    }

    /**
     * 将 GLFW 车轮偏移量映射到热键槽位：正偏移量为向上滚动（前一个槽位），负偏移量为向下滚动（下一个槽位）。
     */
    public static int cycleHotbarSlot(int selectedSlot, double scrollY, int hotbarSize) {
        if (hotbarSize < 1) {
            throw new IllegalArgumentException("hotbarSize must be positive, got " + hotbarSize);
        }
        if (!Double.isFinite(scrollY)) {
            throw new IllegalArgumentException("scrollY must be finite");
        }
        int steps = (int) Math.round(scrollY);
        return Math.floorMod(selectedSlot - steps, hotbarSize);
    }

    public ParticleSystem particles() {
        return particles;
    }

    public void setFlying(boolean flying) {
        body.setFlying(flying);
    }

    public boolean isFlying() {
        return body.isFlying();
    }

    public BlockBreakProgress breakProgress() {
        return breakProgress;
    }

    public Targeting.RayHit currentTarget() {
        return currentTarget;
    }

    /** 清除活动目标/中断进度（当模式 UI 打开时使用）。 */
    public void resetTargeting() {
        currentTarget = null;
        breakProgress.reset();
        particleEffects.resetWalkedDistance();
        body.stopUsingItem();
    }

    public boolean isUsingItem() {
        return body.isUsingItem();
    }

    /** 当前预测消耗品使用进度 {@code [0, 1]}。 */
    public float itemUseProgress() {
        return body.useProgress();
    }

    public int itemUseSlot() {
        return body.useSlot();
    }

    public void stopUsingItem() {
        body.stopUsingItem();
    }

    /** 使用方块图集进行粒子颜色的完整世界输入更新。 */
    public void update(ClientWindow window, float deltaSeconds, ChunkRenderer chunks, ProceduralAtlas atlas) {
        Objects.requireNonNull(window, "window");
        Objects.requireNonNull(chunks, "chunks");
        InputState input = window.input();
        double mouseDx = input.consumeMouseDx();
        double mouseDy = input.consumeMouseDy();
        if (window.isCaptured()) {
            float sensitivity = 0.12f * lookMultiplier;
            float pitchDelta = (float) (invertY ? mouseDy : -mouseDy) * sensitivity;
            body.addLook((float) -mouseDx * sensitivity, pitchDelta);
        }
        int previousSlot = selectedSlot;
        double scroll = input.consumeScroll();
        if (scroll != 0.0) {
            selectedSlot = cycleHotbarSlot(selectedSlot, scroll, hotbarSize);
        }
        int flyKey = UiInputMapping.toGlfw(keybindings.key(UiKeybindings.FLY));
        if (flyKey >= 0 && input.consumeKeyPress(flyKey)) {
            body.toggleFlying();
        }
        int jumpKey = UiInputMapping.toGlfw(keybindings.key(UiKeybindings.JUMP));
        boolean spacePressed = jumpKey >= 0 && input.consumeKeyPress(jumpKey);
        if (spacePressed) {
            long now = System.nanoTime();
            if (lastSpaceTapNanos != 0L && now - lastSpaceTapNanos <= DOUBLE_TAP_NANOS) {
                body.toggleFlying();
                lastSpaceTapNanos = 0L;
            } else {
                lastSpaceTapNanos = now;
            }
        }
        for (int index = 0; index < hotbarSize && index < 9; index++) {
            if (input.consumeKeyPress(GLFW.GLFW_KEY_1 + index)) {
                selectedSlot = index;
            }
        }

        boolean leftPress = input.consumeLeftPress();
        boolean rightPress = input.consumeRightPress();
        input.consumeLeftRelease();
        boolean rightRelease = input.consumeRightRelease();
        if (selectedSlot != previousSlot && body.isUsingItem()) {
            body.stopUsingItem();
        }

        if (!window.isCaptured()) {
            if (leftPress) {
                window.captureCursor(true);
            }
            resetTargeting();
            input.clearKeyPresses();
            return;
        }

        Camera camera = currentCamera();
        currentTarget = Targeting.raycast(world, body.eyePosition(), camera.forward(), DEFAULT_REACH);
        if (body.isUsingItem() && (!input.isRightDown() || rightRelease)) {
            body.stopUsingItem();
        }
        if (rightPress && !body.isUsingItem()) {
            if (currentTarget != null && RespawnPoints.isBed(world, currentTarget.block())) {
                RespawnPoints.bedRespawnPoint(world, currentTarget.block())
                        .ifPresent(body::setRespawnPoint);
            } else {
                ItemStack held = inventory.getStack(selectedSlot);
                boolean startedUse = !held.isEmpty()
                        && held.item().settings().isConsumable()
                        && body.startUsingItem(inventory, selectedSlot);
                if (!startedUse && currentTarget != null) {
                    placeTargeted(chunks, currentTarget, atlas);
                }
            }
        }
        if (input.isLeftDown() && currentTarget != null) {
            ItemStack held = inventory.getStack(selectedSlot);
            BlockBreakProgress.Status status = breakProgress.update(deltaSeconds, currentTarget, held);
            if (status == BlockBreakProgress.Status.COMPLETED) {
                breakTargeted(chunks, currentTarget, atlas);
                breakProgress.reset();
                currentTarget = null;
            }
        } else {
            breakProgress.reset();
        }

        float forwardInput = 0.0f;
        float strafeInput = 0.0f;
        if (held(window, keybindings.key(UiKeybindings.FORWARD))) {
            forwardInput += 1.0f;
        }
        if (held(window, keybindings.key(UiKeybindings.BACK))) {
            forwardInput -= 1.0f;
        }
        if (held(window, keybindings.key(UiKeybindings.RIGHT))) {
            strafeInput += 1.0f;
        }
        if (held(window, keybindings.key(UiKeybindings.LEFT))) {
            strafeInput -= 1.0f;
        }
        boolean jumpHeld = held(window, keybindings.key(UiKeybindings.JUMP));
        boolean shiftHeld = held(window, keybindings.key(UiKeybindings.SNEAK));
        boolean sprintHeld = held(window, keybindings.key(UiKeybindings.SPRINT));
        boolean flying = body.isFlying();
        PlayerBody.MoveInput movement = new PlayerBody.MoveInput(
                forwardInput,
                strafeInput,
                jumpHeld,
                shiftHeld,
                sprintHeld,
                shiftHeld && !flying);
        Vec3 before = body.feetPosition();
        boolean wasOnGround = body.isOnGround();
        double previousVerticalSpeed = body.velocity().y();
        body.update(deltaSeconds, movement);
        if (body.respawnCount() > lastRespawnCount) {
            lastRespawnCount = body.respawnCount();
            if (!body.isCreative()) {
                body.lastDeathPosition().ifPresent(position ->
                        PlayerDeathDrops.dropInventoryAndEquipment(world, position, inventory, body));
            }
        }
        particleEffects.emitMovementParticles(before, wasOnGround, previousVerticalSpeed,
                body.feetPosition(), body.isOnGround(), body.isFlying(), body.isSprinting(), atlas);
        particleEffects.emitWaterParticles(chunks, deltaSeconds, atlas, body.eyePosition());
        if (world.entityCount() > 0) {
            List<ItemStack> picked = ItemDrops.pickup(world, body.entity(), inventory, 1.6);
            if (!picked.isEmpty()) {
                ItemStack first = picked.get(0);
                int total = 0;
                for (ItemStack stack : picked) {
                    if (stack.item() == first.item()) {
                        total += stack.count();
                    }
                }
                lastPickedUp = ItemStack.of(first.item(), Math.max(1, total));
            }
            for (int index = 0; index < picked.size(); index++) {
                particles.spawnPickupSparkle(body.eyePosition().add(0.0, -0.55, 0.0), 0xFFD966);
            }
        }
        input.clearKeyPresses();
    }

    private static boolean held(ClientWindow window, String keyName) {
        int key = UiInputMapping.toGlfw(keyName);
        return key >= 0 && window.isKeyDown(key);
    }

    /** 返回并清除最近的物品拾取，以便 HUD 可以显示图标 toast。 */
    public ItemStack consumePickedUp() {
        ItemStack picked = lastPickedUp;
        lastPickedUp = ItemStack.EMPTY;
        return picked;
    }

    /** 应用在“设置”&gt;“控件”中编辑的用户键绑定。 */
    public void setKeybindings(UiKeybindings newKeybindings) {
        this.keybindings = Objects.requireNonNull(newKeybindings, "keybindings");
    }

    /** 应用垂直视野设置（度）。 */
    public void setFovDegrees(float newFovDegrees) {
        if (Float.isFinite(newFovDegrees) && newFovDegrees > 1.0f && newFovDegrees < 179.0f) {
            this.fovDegrees = newFovDegrees;
        }
    }

    /** 应用鼠标灵敏度乘数和反转 Y 首选项。 */
    public void setLookOptions(float sensitivityMultiplier, boolean invertYAxis) {
        this.lookMultiplier = Float.isFinite(sensitivityMultiplier)
                ? Math.max(0.1f, Math.min(5.0f, sensitivityMultiplier)) : 1.0f;
        this.invertY = invertYAxis;
    }

    private void breakTargeted(ChunkRenderer chunks, Targeting.RayHit hit, ProceduralAtlas atlas) {
        BreakResult result = BlockActions.breakBlock(world, events, inventory, selectedSlot, hit.block());
        if (result.broken()) {
            chunks.markDirty(hit.block().x(), hit.block().z());
            breakCount++;
            AtlasSprite sprite = null;
            if (atlas != null) {
                ResourceLocation blockId = world.registries().registry(Registries.BLOCK).keyOf(hit.state().block())
                        .map(key -> key.location())
                        .orElse(null);
                if (blockId != null) {
                    sprite = atlas.findSprite(ProceduralAtlas.spriteId(blockId)).orElse(null);
                }
            }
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
            particles.spawnPlacePuff(hit.adjacent().center(),
                    particleEffects.blockColor(placedState, atlas, 0xBFD9F0));
        }
    }

    /** 针对目标方块追踪相机前向光线。 */
    public Targeting.RayHit raycast() {
        Camera camera = currentCamera();
        return Targeting.raycast(world, body.eyePosition(), camera.forward(), DEFAULT_REACH);
    }

    /** 针对实体边界框追踪同一相机前向光线。 */
    public Optional<EntityTargeting.EntityHit> raycastEntity() {
        Camera camera = currentCamera();
        return EntityTargeting.raycast(world, body.eyePosition(), camera.forward(), DEFAULT_REACH);
    }

    public Camera camera(float aspectRatio, float farPlane) {
        return body.camera(aspectRatio, farPlane);
    }

    /** 当前所选热栏物品的注册表 id，或当槽位为空时为空。 */
    public String selectedSlotName() {
        ItemStack stack = inventory.getStack(selectedSlot);
        if (stack.isEmpty()) {
            return "";
        }
        return world.registries().registry(Registries.ITEM).keyOf(stack.item())
                .map(key -> key.location().toString())
                .orElse("item");
    }

    /**
     * 从此桌面播放器构建平台中立的每帧场景状态。热栏颜色使用与共享 HUD 相同的程序图集规则。
     */
    public SceneState sceneState(ProceduralAtlas atlas) {
        return sceneStateCache.sceneState(atlas, world, body, inventory, selectedSlot, hotbarSize, fovDegrees);
    }

    private Camera currentCamera() {
        return new Camera(body.eyePosition(), body.yawDegrees(), body.pitchDegrees(),
                fovDegrees, SceneCamera.DEFAULT_NEAR_PLANE, 160.0f);
    }

    public Inventory inventory() {
        return inventory;
    }

    public int selectedSlot() {
        return selectedSlot;
    }

    /** 眼睛位置（相机位置）。 */
    public Vec3 position() {
        return body.eyePosition();
    }

    public Vec3 feetPosition() {
        return body.feetPosition();
    }

    public float yawDegrees() {
        return body.yawDegrees();
    }

    public float pitchDegrees() {
        return body.pitchDegrees();
    }

    public int breakCount() {
        return breakCount;
    }

    public int placeCount() {
        return placeCount;
    }
}
