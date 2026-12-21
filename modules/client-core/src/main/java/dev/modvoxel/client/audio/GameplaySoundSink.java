package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.client.audio.data.SoundRoutingData;
import dev.modvoxel.client.audio.synth.MaterialKind;
import dev.modvoxel.client.ui.UiSound;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.engine.world.World;

import java.util.List;
import java.util.Locale;

/**
 * 确定性游戏/UI→由桌面和 Android 共享的声音触发路由器。支持扩展材质调色板、专用播放器/物品/战斗提示、实体原型事件、天气/氛围/音乐映射以及任何已注册声音事件 ID
 * 的每个实例覆盖。
 *
 * <p>热门游戏/UI 方法使用引擎的免分配池化原始游戏路径（游戏/刻线程上没有 {@code PositionalSound}、{@code Vec3}、句柄或构建器分配）。缓存的协作者保持触发路由便宜，并且内聚：{@link BlockMaterialCache}、{@link ItemPathCache}、{@link EntityCueCache}、{@link SoundMappingBook} 和
 * {@link SoundTriggerMath}。触发参数来自 {@code modvoxel:audio/sound-mappings.json}；{@code null} 的引擎使每次调用都成为无操作（无头 / {@code --no-audio}）。</p>
 *
 * <p><strong>线程：</strong>路由状态是可变/惰性缓存的，用于游戏或刻线程；底层的 {@link AudioEngine} 入队方法是线程安全的。</p>
 */
public final class GameplaySoundSink {

    private final AudioEngine engine;
    private final World world;
    private final SoundRoutingData routing;
    private final BlockMaterialCache materialCache;
    private final ItemPathCache itemPaths;
    private final EntityCueCache entityCues = new EntityCueCache();
    private final SoundMappingBook mappings = new SoundMappingBook();
    private final FootstepCadence footstepCadence = new FootstepCadence();

    public GameplaySoundSink(AudioEngine engine, World world) {
        this.engine = engine;
        this.world = world;
        this.routing = SoundRoutingData.get();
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
        SoundRoutingData.MaterialGameplay materialData = routing.gameplay().material();
        float variedPitch = Math.max(0.5f, Math.min(2.0f,
                pitch * SoundTriggerMath.variation(x, y, z, action.hashCode(),
                        materialData.pitchVariationSpread())));
        current.playSpatial(material.soundId(action), SoundCategory.BLOCK, x, y, z,
                volume, variedPitch, materialData.range(), priority, clampVoices(maxConcurrent),
                SoundTriggerMath.positionSeed(x, y, z));
    }

    private void playMaterialTrigger(MaterialKind material, String triggerName,
            double x, double y, double z) {
        SoundRoutingData.MaterialTrigger trigger = routing.gameplay().material().triggers().get(triggerName);
        playMaterial(material, trigger.action(), x, y, z, trigger.volume(), trigger.pitch(),
                trigger.priority(), trigger.maxConcurrent());
    }

    private void playMaterialUse(MaterialKind material, double x, double y, double z) {
        SoundRoutingData.BlockUseTrigger trigger = routing.gameplay().material().blockUse();
        String action = material.interactive() ? trigger.interactiveAction() : trigger.nonInteractiveAction();
        playMaterial(material, action, x, y, z, trigger.volume(), trigger.pitch(),
                trigger.priority(), trigger.maxConcurrent());
    }

    private void playCue(SoundRoutingData.PlaybackCue cue, double x, double y, double z) {
        AudioEngine current = engine;
        if (current != null) {
            current.playSpatial(cue.sound(), cue.category(), x, y, z, cue.volume(), cue.pitch(),
                    cue.range(), cue.priority(), clampVoices(cue.maxConcurrent()), cue.seed());
        }
    }

    private void playGlobalCue(SoundRoutingData.PlaybackCue cue) {
        AudioEngine current = engine;
        if (current != null) {
            current.playGlobal(cue.sound(), cue.category(), cue.volume(), cue.pitch(), cue.priority(),
                    clampVoices(cue.maxConcurrent()), cue.seed());
        }
    }

    private static int clampVoices(int maxConcurrent) {
        return Math.max(1, Math.min(64, maxConcurrent));
    }

    public void blockBreak(Vec3 position, BlockState state) {
        blockBreak(position.x(), position.y(), position.z(), state);
    }

    public void blockBreak(BlockPos position, BlockState state) {
        blockBreak(position.x() + 0.5, position.y() + 0.5, position.z() + 0.5, state);
    }

    public void blockBreak(double x, double y, double z, BlockState state) {
        playMaterialTrigger(materialCache.materialOf(state), "break", x, y, z);
    }

    public void blockPlace(Vec3 position, BlockState state) {
        blockPlace(position.x(), position.y(), position.z(), state);
    }

    public void blockPlace(BlockPos position, BlockState state) {
        blockPlace(position.x() + 0.5, position.y() + 0.5, position.z() + 0.5, state);
    }

    public void blockPlace(double x, double y, double z, BlockState state) {
        playMaterialTrigger(materialCache.materialOf(state), "place", x, y, z);
    }

    public void blockHit(Vec3 position, BlockState state) {
        blockHit(position.x(), position.y(), position.z(), state);
    }

    public void blockHit(double x, double y, double z, BlockState state) {
        playMaterialTrigger(materialCache.materialOf(state), "hit", x, y, z);
    }

    public void blockStep(Vec3 position, BlockState state, boolean sprinting) {
        blockStep(position.x(), position.y(), position.z(), state, sprinting);
    }

    public void blockStep(BlockPos position, BlockState state, boolean sprinting) {
        blockStep(position.x() + 0.5, position.y() + 0.5, position.z() + 0.5, state, sprinting);
    }

    public void blockStep(double x, double y, double z, BlockState state, boolean sprinting) {
        playMaterialTrigger(materialCache.materialOf(state), sprinting ? "stepSprint" : "stepWalk", x, y, z);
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
            playMaterialTrigger(materialCache.materialOf(groundState), "stepSneak", x, y, z);
        } else {
            blockStep(x, y, z, groundState, sprinting);
        }
        return true;
    }

    public void blockFall(Vec3 position, BlockState state) {
        blockFall(position.x(), position.y(), position.z(), state);
    }

    public void blockFall(double x, double y, double z, BlockState state) {
        playMaterialTrigger(materialCache.materialOf(state), "fall", x, y, z);
    }

    public void blockLand(Vec3 position, BlockState state) {
        blockLand(position.x(), position.y(), position.z(), state);
    }

    public void blockLand(double x, double y, double z, BlockState state) {
        playMaterialTrigger(materialCache.materialOf(state), "land", x, y, z);
    }

    public void blockUse(Vec3 position, BlockState state) {
        blockUse(position.x(), position.y(), position.z(), state);
    }

    public void blockUse(BlockPos position, BlockState state) {
        blockUse(position.x() + 0.5, position.y() + 0.5, position.z() + 0.5, state);
    }

    public void blockUse(double x, double y, double z, BlockState state) {
        playMaterialUse(materialCache.materialOf(state), x, y, z);
    }

    public void blockOpen(Vec3 position, BlockState state, boolean open) {
        blockOpen(position.x(), position.y(), position.z(), state, open);
    }

    public void blockOpen(double x, double y, double z, BlockState state, boolean open) {
        playMaterialTrigger(materialCache.materialOf(state), open ? "open" : "close", x, y, z);
    }

    public void itemPickup(Vec3 position) {
        itemPickup(position.x(), position.y(), position.z());
    }

    public void itemPickup(double x, double y, double z) {
        playCue(routing.gameplay().directCues().get("pickup"), x, y, z);
    }

    /** 为物品堆栈播放适当的吃/喝/装备/使用提示。 */
    public void itemUse(Vec3 position, ItemStack stack) {
        itemUse(position.x(), position.y(), position.z(), stack);
    }

    public void itemUse(double x, double y, double z, ItemStack stack) {
        SoundRoutingData.ItemUseData itemUse = routing.gameplay().itemUse();
        if (stack == null || stack.isEmpty()) {
            playCue(itemUse.emptyStack(), x, y, z);
            return;
        }
        String path = itemPaths.pathOf(stack);
        if (stack.item().settings().isConsumable()) {
            if (containsAny(path, itemUse.drinkKeywords())) {
                drink(x, y, z);
            } else {
                eat(x, y, z);
            }
            return;
        }
        if (stack.item().settings().isArmor() || containsAny(path, itemUse.armorKeywords())) {
            playCue(itemUse.equip(), x, y, z);
            return;
        }
        if (path.contains(itemUse.bucketKeyword())) {
            playCue(stack.item().settings().isFuel() ? itemUse.bucketFuel() : itemUse.bucketFill(), x, y, z);
            return;
        }
        playCue(itemUse.fallback(), x, y, z);
    }

    public void eat(Vec3 position) {
        eat(position.x(), position.y(), position.z());
    }

    public void eat(double x, double y, double z) {
        playCue(routing.gameplay().directCues().get("eat"), x, y, z);
    }

    public void drink(Vec3 position) {
        drink(position.x(), position.y(), position.z());
    }

    public void drink(double x, double y, double z) {
        playCue(routing.gameplay().directCues().get("drink"), x, y, z);
    }

    public void hurt(Vec3 position, double amount) {
        hurt(position.x(), position.y(), position.z(), amount);
    }

    public void hurt(double x, double y, double z, double amount) {
        AudioEngine current = engine;
        if (current != null) {
            SoundRoutingData.HurtData data = routing.gameplay().hurt();
            float volume = (float) Math.max(data.minVolume(),
                    Math.min(data.maxVolume(), data.baseVolume() + amount * data.amountFactor()));
            current.playSpatial(data.sound(), data.category(), x, y, z, volume, data.pitch(), data.range(),
                    data.priority(), clampVoices(data.maxConcurrent()), data.seed());
        }
    }

    public void death(Vec3 position) {
        death(position.x(), position.y(), position.z());
    }

    public void death(double x, double y, double z) {
        playCue(routing.gameplay().directCues().get("death"), x, y, z);
    }

    public void explosion(Vec3 position, float power) {
        explosion(position.x(), position.y(), position.z(), power);
    }

    public void explosion(double x, double y, double z, float power) {
        AudioEngine current = engine;
        if (current != null) {
            SoundRoutingData.ExplosionData data = routing.gameplay().explosion();
            float clamped = Math.max(data.minPower(), Math.min(data.maxPower(), power));
            float range = data.baseRange() + clamped * data.rangePerPower();
            current.playSpatial(data.sound(), data.category(), x, y, z, data.volume(), data.pitch(), range,
                    data.priority(), clampVoices(data.maxConcurrent()), data.seed());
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
        SoundRoutingData.FluidEnterData data = routing.gameplay().fluidEnter();
        if (material == data.lava().material()) {
            SoundRoutingData.FluidLavaData lava = data.lava();
            current.playSpatial(material.soundId(lava.action()), lava.category(), x, y, z,
                    lava.volume(), lava.pitch(), lava.range(), lava.priority(),
                    clampVoices(lava.maxConcurrent()), lava.seed());
        } else {
            playCue(data.other(), x, y, z);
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
        SoundRoutingData.GameplayData data = routing.gameplay();
        current.playAtEntity(cue.sound(), mapping.category(), entityId, x, y, z, true,
                mapping.volume(), mapping.pitch(), mapping.range(), data.entitySoundPriority(),
                clampVoices(data.entitySoundMaxConcurrent()), cue.seed());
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
        SoundRoutingData.GameplayData data = routing.gameplay();
        if (mapping.looping()) {
            // 环境/天气/音乐循环是非位置床；通过合并的原始数据入队
            // 路径（游戏线程上没有 PositionalSound/builder/handle 分配）。
            current.playGlobalLoop(mapping.sound(), mapping.category(), volume, pitch, mapping.range(),
                    data.loopingEventPriority(), clampVoices(data.loopingEventMaxConcurrent()), seed);
        } else {
            current.playSpatial(mapping.sound(), mapping.category(), x, y, z, volume, pitch,
                    mapping.range(), data.nonLoopingEventPriority(),
                    clampVoices(data.nonLoopingEventMaxConcurrent()), seed);
        }
    }

    public void playEvent(ResourceLocation eventId, Vec3 position, float volumeScale, float pitchScale) {
        playEvent(eventId, position.x(), position.y(), position.z(), volumeScale, pitchScale);
    }

    /** 将共享的 UI 声音映射到其程序提示（无分配）。 */
    public void ui(UiSound sound) {
        if (sound == null || engine == null) {
            return;
        }
        SoundRoutingData.PlaybackCue cue = routing.gameplay().uiPlayback().get(sound.name());
        playGlobalCue(cue);
    }

    public void uiConfirm() {
        playGlobalCue(routing.gameplay().uiPlayback().get("CONFIRM"));
    }

    public void uiTab() {
        playGlobalCue(routing.gameplay().uiPlayback().get("TAB"));
    }

    public void uiScroll() {
        playGlobalCue(routing.gameplay().uiPlayback().get("SCROLL"));
    }

    private static boolean containsAny(String value, List<String> keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
