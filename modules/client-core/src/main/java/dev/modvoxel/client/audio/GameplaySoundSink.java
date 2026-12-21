package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.client.audio.synth.MaterialKind;
import dev.modvoxel.client.ui.UiSound;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.engine.world.World;

import java.util.Locale;

/**
 * 确定性游戏/UI→由桌面和 Android 共享的声音触发路由器。支持扩展材质调色板、专用播放器/物品/战斗提示、实体原型事件、天气/氛围/音乐映射以及任何已注册声音事件 ID
 * 的每个实例覆盖。
 *
 * <p>热门游戏/UI 方法使用引擎的免分配池化原始游戏路径（游戏/刻线程上没有 {@code PositionalSound}、{@code Vec3}、句柄或构建器分配）。缓存的协作者保持触发路由便宜，并且内聚：{@link BlockMaterialCache}、{@link ItemPathCache}、{@link EntityCueCache}、{@link SoundMappingBook} 和
 * {@link SoundTriggerMath}。{@code null} 的引擎使每次调用都成为无操作（无头 / {@code --no-audio}）。</p>
 *
 * <p><strong>线程：</strong>路由状态是可变/惰性缓存的，用于游戏或刻线程；底层的 {@link AudioEngine} 入队方法是线程安全的。</p>
 */
public final class GameplaySoundSink {

    private static final float WALK_STEP_VOLUME = 0.38f;
    private static final float SPRINT_STEP_VOLUME = 0.52f;
    private static final float SNEAK_STEP_VOLUME = 0.22f;

    private final AudioEngine engine;
    private final World world;
    private final BlockMaterialCache materialCache;
    private final ItemPathCache itemPaths;
    private final EntityCueCache entityCues = new EntityCueCache();
    private final SoundMappingBook mappings = new SoundMappingBook();
    private final FootstepCadence footstepCadence = new FootstepCadence();

    public GameplaySoundSink(AudioEngine engine, World world) {
        this.engine = engine;
        this.world = world;
        this.materialCache = new BlockMaterialCache(world);
        this.itemPaths = new ItemPathCache(world);
    }

    public AudioEngine engine() {
        return engine;
    }

    public boolean enabled() {
        return engine != null;
    }

    /** 覆盖已注册声音事件 id 的映射（也由 {@link #playEvent} 参考）。 */
    public GameplaySoundSink registerMapping(ResourceLocation eventId, SoundMapping mapping) {
        mappings.override(eventId, mapping);
        entityCues.clear();
        return this;
    }

    public GameplaySoundSink registerMapping(ResourceLocation eventId, ResourceLocation synthSound,
            SoundCategory category, float volume, float pitch, boolean looping) {
        return registerMapping(eventId, new SoundMapping(synthSound, category, volume, pitch, 16.0f, looping));
    }

    public void clearMappings() {
        mappings.clear();
        entityCues.clear();
    }

    public SoundMapping mappingFor(ResourceLocation eventId) {
        return mappings.mappingFor(eventId);
    }

    private void playMaterial(MaterialKind material, String action, double x, double y, double z,
            float volume, float pitch, int priority, int maxConcurrent) {
        AudioEngine current = engine;
        if (current == null) {
            return;
        }
        float variedPitch = Math.max(0.5f, Math.min(2.0f,
                pitch * SoundTriggerMath.variation(x, y, z, action.hashCode(), 0.12f)));
        current.playSpatial(material.soundId(action), SoundCategory.BLOCK, x, y, z,
                volume, variedPitch, 16.0f, priority, Math.max(1, Math.min(64, maxConcurrent)),
                SoundTriggerMath.positionSeed(x, y, z));
    }

    public void blockBreak(Vec3 position, BlockState state) {
        blockBreak(position.x(), position.y(), position.z(), state);
    }

    public void blockBreak(BlockPos position, BlockState state) {
        blockBreak(position.x() + 0.5, position.y() + 0.5, position.z() + 0.5, state);
    }

    public void blockBreak(double x, double y, double z, BlockState state) {
        playMaterial(materialCache.materialOf(state), "break", x, y, z, 0.9f, 1.0f, 2, 2);
    }

    public void blockPlace(Vec3 position, BlockState state) {
        blockPlace(position.x(), position.y(), position.z(), state);
    }

    public void blockPlace(BlockPos position, BlockState state) {
        blockPlace(position.x() + 0.5, position.y() + 0.5, position.z() + 0.5, state);
    }

    public void blockPlace(double x, double y, double z, BlockState state) {
        playMaterial(materialCache.materialOf(state), "place", x, y, z, 0.82f, 1.0f, 2, 2);
    }

    public void blockHit(Vec3 position, BlockState state) {
        blockHit(position.x(), position.y(), position.z(), state);
    }

    public void blockHit(double x, double y, double z, BlockState state) {
        playMaterial(materialCache.materialOf(state), "hit", x, y, z, 0.55f, 1.0f, 1, 2);
    }

    public void blockStep(Vec3 position, BlockState state, boolean sprinting) {
        blockStep(position.x(), position.y(), position.z(), state, sprinting);
    }

    public void blockStep(BlockPos position, BlockState state, boolean sprinting) {
        blockStep(position.x() + 0.5, position.y() + 0.5, position.z() + 0.5, state, sprinting);
    }

    public void blockStep(double x, double y, double z, BlockState state, boolean sprinting) {
        playMaterial(materialCache.materialOf(state), "step", x, y, z,
                sprinting ? SPRINT_STEP_VOLUME : WALK_STEP_VOLUME,
                sprinting ? 1.08f : 1.0f, 0, 3);
    }

    /**
     * 将本地玩家基于距离的脚步节奏提高 1 帧，并在跨步完成时触发实质性的脚步声。桌面版和 Android 版每次渲染都会调用一次帧。站立不动，空中/飞行帧和液体脚不会产生脚步；潜行使用较短的安静步幅。该方法在公共路径上不执行堆分配，并且每次调用最多发出一种声音。
     *
     * @return true 发出脚步声时
     */
    public boolean updatePlayerFootsteps(double x, double y, double z, boolean onGround,
            boolean flying, boolean sneaking, boolean sprinting) {
        AudioEngine current = engine;
        if (current == null || world == null) {
            return false;
        }
        if (!footstepCadence.update(x, z, onGround, flying, sneaking, sprinting)) {
            return false;
        }
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        int feetBlockY = (int) Math.floor(y + 0.08);
        BlockState feetState = world.getLoadedBlockStateOrNull(blockX, feetBlockY, blockZ);
        if (feetState != null && feetState.block().settings().liquid()) {
            return false;
        }
        int groundY = (int) Math.floor(y - 1.0e-4);
        BlockState groundState = world.getLoadedBlockStateOrNull(blockX, groundY, blockZ);
        if (groundState == null || groundState.block().settings().liquid()) {
            return false;
        }
        if (sneaking) {
            playMaterial(materialCache.materialOf(groundState), "step", x, y, z,
                    SNEAK_STEP_VOLUME, 0.94f, 0, 3);
        } else {
            blockStep(x, y, z, groundState, sprinting);
        }
        return true;
    }

    public void blockFall(Vec3 position, BlockState state) {
        blockFall(position.x(), position.y(), position.z(), state);
    }

    public void blockFall(double x, double y, double z, BlockState state) {
        playMaterial(materialCache.materialOf(state), "fall", x, y, z, 0.8f, 1.0f, 2, 2);
    }

    public void blockLand(Vec3 position, BlockState state) {
        blockLand(position.x(), position.y(), position.z(), state);
    }

    public void blockLand(double x, double y, double z, BlockState state) {
        playMaterial(materialCache.materialOf(state), "land", x, y, z, 0.85f, 1.0f, 2, 2);
    }

    public void blockUse(Vec3 position, BlockState state) {
        blockUse(position.x(), position.y(), position.z(), state);
    }

    public void blockUse(BlockPos position, BlockState state) {
        blockUse(position.x() + 0.5, position.y() + 0.5, position.z() + 0.5, state);
    }

    public void blockUse(double x, double y, double z, BlockState state) {
        MaterialKind material = materialCache.materialOf(state);
        playMaterial(material, material.interactive() ? "use" : "hit", x, y, z, 0.55f, 1.05f, 1, 2);
    }

    public void blockOpen(Vec3 position, BlockState state, boolean open) {
        blockOpen(position.x(), position.y(), position.z(), state, open);
    }

    public void blockOpen(double x, double y, double z, BlockState state, boolean open) {
        playMaterial(materialCache.materialOf(state), open ? "open" : "close", x, y, z, 0.65f, 1.0f, 2, 2);
    }

    public void itemPickup(Vec3 position) {
        itemPickup(position.x(), position.y(), position.z());
    }

    public void itemPickup(double x, double y, double z) {
        AudioEngine current = engine;
        if (current != null) {
            current.playSpatial(SoundIds.PLAYER_PICKUP, SoundCategory.PLAYER, x, y, z,
                    0.7f, 1.0f, 8.0f, 3, 2, 0L);
        }
    }

    /** 为物品堆栈播放适当的吃/喝/装备/使用提示。 */
    public void itemUse(Vec3 position, ItemStack stack) {
        itemUse(position.x(), position.y(), position.z(), stack);
    }

    public void itemUse(double x, double y, double z, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            AudioEngine current = engine;
            if (current != null) {
                current.playSpatial(SoundIds.UI_CLICK, SoundCategory.PLAYER, x, y, z,
                        0.45f, 1.0f, 8.0f, 1, 2, 0L);
            }
            return;
        }
        String path = itemPaths.pathOf(stack);
        if (stack.item().settings().isConsumable()) {
            if (path.contains("milk") || path.contains("honey") || path.contains("potion")
                    || path.contains("bottle") || path.contains("stew")) {
                drink(x, y, z);
            } else {
                eat(x, y, z);
            }
            return;
        }
        if (stack.item().settings().isArmor() || path.contains("armor") || path.contains("shield")) {
            AudioEngine current = engine;
            if (current != null) {
                current.playSpatial(SoundIds.ITEM_EQUIP, SoundCategory.PLAYER, x, y, z,
                        0.65f, 1.0f, 16.0f, 2, 2, 0L);
            }
            return;
        }
        if (path.contains("bucket")) {
            AudioEngine current = engine;
            if (current != null) {
                current.playSpatial(stack.item().settings().isFuel() ? SoundIds.ITEM_BUCKET_LAVA
                        : SoundIds.ITEM_BUCKET_FILL, SoundCategory.PLAYER, x, y, z,
                        0.7f, 1.0f, 16.0f, 2, 2, 0L);
            }
            return;
        }
        AudioEngine current = engine;
        if (current != null) {
            current.playSpatial(SoundIds.UI_CLICK, SoundCategory.PLAYER, x, y, z,
                    0.45f, 1.0f, 8.0f, 1, 2, 0L);
        }
    }

    public void eat(Vec3 position) {
        eat(position.x(), position.y(), position.z());
    }

    public void eat(double x, double y, double z) {
        AudioEngine current = engine;
        if (current != null) {
            current.playSpatial(SoundIds.PLAYER_EAT, SoundCategory.PLAYER, x, y, z,
                    0.68f, 1.0f, 8.0f, 2, 1, 0L);
        }
    }

    public void drink(Vec3 position) {
        drink(position.x(), position.y(), position.z());
    }

    public void drink(double x, double y, double z) {
        AudioEngine current = engine;
        if (current != null) {
            current.playSpatial(SoundIds.PLAYER_DRINK, SoundCategory.PLAYER, x, y, z,
                    0.68f, 1.0f, 8.0f, 2, 1, 0L);
        }
    }

    public void hurt(Vec3 position, double amount) {
        hurt(position.x(), position.y(), position.z(), amount);
    }

    public void hurt(double x, double y, double z, double amount) {
        AudioEngine current = engine;
        if (current != null) {
            float volume = (float) Math.max(0.5, Math.min(1.0, 0.65 + amount * 0.02));
            current.playSpatial(SoundIds.PLAYER_HURT, SoundCategory.PLAYER, x, y, z,
                    volume, 1.0f, 12.0f, 6, 1, 0L);
        }
    }

    public void death(Vec3 position) {
        death(position.x(), position.y(), position.z());
    }

    public void death(double x, double y, double z) {
        AudioEngine current = engine;
        if (current != null) {
            current.playSpatial(SoundIds.PLAYER_DEATH, SoundCategory.PLAYER, x, y, z,
                    0.95f, 1.0f, 16.0f, 8, 1, 0L);
        }
    }

    public void explosion(Vec3 position, float power) {
        explosion(position.x(), position.y(), position.z(), power);
    }

    public void explosion(double x, double y, double z, float power) {
        AudioEngine current = engine;
        if (current != null) {
            float clamped = Math.max(0.1f, Math.min(8.0f, power));
            current.playSpatial(SoundIds.COMBAT_EXPLOSION, SoundCategory.ENTITY, x, y, z,
                    1.0f, 1.0f, 24.0f + clamped * 4.0f, 9, 2, 0L);
        }
    }

    public void fluidEnter(Vec3 position, FluidState fluid) {
        fluidEnter(position.x(), position.y(), position.z(), fluid);
    }

    public void fluidEnter(double x, double y, double z, FluidState fluid) {
        if (fluid == null) {
            return;
        }
        String path = fluid.fluid().block().path().toLowerCase(Locale.ROOT);
        MaterialKind material = MaterialKind.classify(path, true);
        AudioEngine current = engine;
        if (current == null) {
            return;
        }
        if (material == MaterialKind.LAVA) {
            current.playSpatial(material.soundId("place"), SoundCategory.BLOCK, x, y, z,
                    0.85f, 0.65f, 16.0f, 3, 2, 0L);
        } else {
            current.playSpatial(SoundIds.PLAYER_SPLASH, SoundCategory.PLAYER, x, y, z,
                    0.8f, 1.0f, 12.0f, 3, 2, 0L);
        }
    }

    /** 播放实体环境/伤害/死亡/攻击/步骤提示，可选择附加到实体 id。 */
    public void entitySound(ResourceLocation entityTypeId, String action, int entityId, Vec3 position) {
        entitySound(entityTypeId, action, entityId, position.x(), position.y(), position.z());
    }

    public void entitySound(ResourceLocation entityTypeId, String action, int entityId,
            double x, double y, double z) {
        AudioEngine current = engine;
        if (current == null) {
            return;
        }
        EntityCueCache.EntityCue cue = entityCues.cue(entityTypeId, action, mappings);
        SoundMapping mapping = cue.mapping();
        current.playAtEntity(cue.sound(), mapping.category(), entityId, x, y, z, true,
                mapping.volume(), mapping.pitch(), mapping.range(), 1, 2, cue.seed());
    }

    /** 在世界位置映射并播放任何已注册的声音事件 id。 */
    public void playEvent(ResourceLocation eventId, Vec3 position) {
        playEvent(eventId, position.x(), position.y(), position.z(), 1.0f, 1.0f);
    }

    public void playEvent(ResourceLocation eventId, double x, double y, double z,
            float volumeScale, float pitchScale) {
        AudioEngine current = engine;
        if (current == null) {
            return;
        }
        SoundMapping mapping = mappings.mappingFor(eventId);
        long seed = eventId == null ? 0L : eventId.hashCode();
        float volume = Math.max(0.0f, mapping.volume() * volumeScale);
        float pitch = Math.max(0.01f, Math.min(8.0f, mapping.pitch() * pitchScale));
        if (mapping.looping()) {
            // 环境/天气/音乐循环是非位置床；通过合并的原始数据入队
            // 路径（游戏线程上没有 PositionalSound/builder/handle 分配）。
            current.playGlobalLoop(mapping.sound(), mapping.category(), volume, pitch, mapping.range(),
                    1, 1, seed);
        } else {
            current.playSpatial(mapping.sound(), mapping.category(), x, y, z, volume, pitch,
                    mapping.range(), 1, 4, seed);
        }
    }

    public void playEvent(ResourceLocation eventId, Vec3 position, float volumeScale, float pitchScale) {
        playEvent(eventId, position.x(), position.y(), position.z(), volumeScale, pitchScale);
    }

    /** 将共享的 UI 声音映射到其程序提示（无分配）。 */
    public void ui(UiSound sound) {
        if (sound == null) {
            return;
        }
        AudioEngine current = engine;
        if (current == null) {
            return;
        }
        switch (sound) {
            case HOVER -> current.playGlobal(SoundIds.UI_HOVER, SoundCategory.UI, 0.45f, 1.0f, 0, 4, 0L);
            case PRESS -> current.playGlobal(SoundIds.UI_CLICK, SoundCategory.UI, 0.72f, 1.0f, 0, 4, 0L);
            case NAVIGATE -> current.playGlobal(SoundIds.UI_NAVIGATE, SoundCategory.UI, 0.58f, 1.0f, 0, 4, 0L);
            case OPEN -> current.playGlobal(SoundIds.UI_OPEN, SoundCategory.UI, 0.62f, 1.0f, 0, 4, 0L);
            case CLOSE -> current.playGlobal(SoundIds.UI_CLOSE, SoundCategory.UI, 0.62f, 1.0f, 0, 4, 0L);
            case ERROR -> current.playGlobal(SoundIds.UI_ERROR, SoundCategory.UI, 0.68f, 1.0f, 0, 4, 0L);
        }
    }

    public void uiConfirm() {
        AudioEngine current = engine;
        if (current != null) {
            current.playGlobal(SoundIds.UI_CONFIRM, SoundCategory.UI, 0.72f, 1.0f, 0, 4, 0L);
        }
    }

    public void uiTab() {
        AudioEngine current = engine;
        if (current != null) {
            current.playGlobal(SoundIds.UI_TAB, SoundCategory.UI, 0.6f, 1.0f, 0, 4, 0L);
        }
    }

    public void uiScroll() {
        AudioEngine current = engine;
        if (current != null) {
            current.playGlobal(SoundIds.UI_SCROLL, SoundCategory.UI, 0.5f, 1.0f, 0, 4, 0L);
        }
    }
}
