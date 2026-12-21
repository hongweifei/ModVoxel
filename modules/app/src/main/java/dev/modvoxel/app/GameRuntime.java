package dev.modvoxel.app;

import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.log.ModLogFactory;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.gameplay.Advancement;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.api.sound.SoundRegistry;
import dev.modvoxel.engine.advancement.AdvancementManager;
import dev.modvoxel.engine.advancement.PlayerProgress;
import dev.modvoxel.engine.crafting.RecipeManager;
import dev.modvoxel.engine.entity.EntityDeathEvent;
import dev.modvoxel.engine.entity.ItemPickedUpEvent;
import dev.modvoxel.engine.simulation.Simulation;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import dev.modvoxel.loader.ModLoadResult;
import dev.modvoxel.loader.ModSource;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 无头游戏运行时前端和工具的外观。
 *
 * <p>打开运行时会创建一个空的 {@link dev.modvoxel.api.registry.GameRegistry} 和 {@link dev.modvoxel.api.event.SimpleEventBus}，从配置的目录加载模组（冻结注册表），选择一个维度，构建世界并生成管线，验证配方并启动刻 {@link Simulation}。没有创建渲染器；图形前端可以附加到公开的世界和模拟。</p>
 *
 * <p>运行时方法不是线程安全的；从一个模拟线程驱动它们。{@link #close()} 关闭模组类加载器并且是幂等的。</p>
 */
public final class GameRuntime implements AutoCloseable {

    private final RuntimeOptions options;
    private final ModLoadResult mods;
    private final RegistryAccess registry;
    private final EventBus events;
    private final DefaultWorldPipeline pipeline;
    private final World world;
    private final RecipeManager recipes;
    private final Simulation simulation;
    private final SoundRegistry sounds;
    private volatile AdvancementManager advancements;
    private final PlayerProgress localProgress = new PlayerProgress();
    private volatile java.util.function.Consumer<Advancement> advancementListener = ignored -> { };
    private final AtomicBoolean closed = new AtomicBoolean();

    private GameRuntime(
            RuntimeOptions options,
            RuntimeBootstrap.LoadedMods loaded,
            DefaultWorldPipeline pipeline,
            World world,
            RecipeManager recipes,
            Simulation simulation) {
        this.options = options;
        this.mods = loaded.mods();
        this.registry = loaded.registry();
        this.events = loaded.events();
        this.pipeline = pipeline;
        this.world = world;
        this.recipes = recipes;
        this.simulation = simulation;
        this.sounds = loaded.sounds();
        this.advancements = loadAdvancements(loaded.registry(), loaded.mods().resources());
        subscribeAdvancementTriggers();
    }

    private static AdvancementManager loadAdvancements(
            RegistryAccess registry, ResourceManager resources) {
        ResourceLocation location = ResourceLocation.parse("modvoxel.base:data/advancements.tsv");
        if (resources.exists(location)) {
            return AdvancementManager.loadAvailableFromResource(resources, registry, location);
        }
        return new AdvancementManager(registry, java.util.List.of());
    }

    private void subscribeAdvancementTriggers() {
        events.subscribe(ItemPickedUpEvent.class, event -> {
            if (event.world() != world) {
                return;
            }
            ResourceLocation itemId = registry.registry(Registries.ITEM)
                    .keyOf(event.stack().item())
                    .map(key -> key.location())
                    .orElse(null);
            if (itemId == null) {
                return;
            }
            for (Advancement unlocked : advancements.trigger(
                    localProgress, Advancement.Trigger.INVENTORY_CHANGED, itemId, event.stack().count())) {
                advancementListener.accept(unlocked);
            }
        });
        events.subscribe(EntityDeathEvent.class, event -> {
            if (event.world() != world || event.source().causingEntityId() < 0) {
                return;
            }
            EntityType type = event.entity().type();
            ResourceLocation typeId = registry.registry(Registries.ENTITY_TYPE)
                    .keyOf(type)
                    .map(key -> key.location())
                    .orElse(null);
            if (typeId == null) {
                return;
            }
            for (Advancement unlocked : advancements.trigger(
                    localProgress, Advancement.Trigger.KILLED_ENTITY, typeId, 1)) {
                advancementListener.accept(unlocked);
            }
        });
    }

    /** 本运行时加载的进度定义。 */
    public AdvancementManager advancements() {
        return advancements;
    }

    /** 从资源重新加载并严格验证进度定义；当前本地进度不符合新定义时保持旧定义并抛出异常。 */
    public synchronized void reloadAdvancements() {
        requireOpen();
        AdvancementManager reloaded = loadAdvancements(registry, mods.resources());
        reloaded.restore(localProgress, localProgress.snapshot());
        this.advancements = reloaded;
    }

    /** 本地单人玩家的进度状态（桌面/Android 共用）。 */
    public PlayerProgress localProgress() {
        return localProgress;
    }

    public void setAdvancementListener(java.util.function.Consumer<Advancement> listener) {
        this.advancementListener = java.util.Objects.requireNonNull(listener, "listener");
    }

    /** 在本地进度上触发条件并通知监听器；返回新解锁的进度。 */
    public List<Advancement> triggerLocal(
            Advancement.Trigger trigger, ResourceLocation target, int amount) {
        requireOpen();
        List<Advancement> unlocked = advancements.trigger(localProgress, trigger, target, amount);
        for (Advancement advancement : unlocked) {
            advancementListener.accept(advancement);
        }
        return unlocked;
    }

    /**
     * 从 {@code options.modsDirectory()} 加载模组以及提供的预加载/捆绑源并创建一个新的世界。预加载的源解析来自主机类加载器的类（例如打包在 Android APK 中的模组类），并在一次加载中与文件模组混合。
     *
     * @param options 运行时选项；预加载源时，其模组目录可能会丢失
     * @param preloadedMods 额外来源，通常为 {@link ModSource#preloaded}；可能为空
     * @param loggerFactory 可选的平台记录器工厂；null 使用默认的 stderr 记录器
     * @throws IllegalStateException 如果没有注册维度，或者注册了多个维度
     * 已注册且未选择明确的维度
     */
    public static GameRuntime open(
            RuntimeOptions options, List<ModSource> preloadedMods, ModLogFactory loggerFactory) {
        Objects.requireNonNull(options, "options");
        RuntimeBootstrap.LoadedMods loaded = RuntimeBootstrap.loadMods(options, preloadedMods, loggerFactory);
        try {
            RuntimeBootstrap.WorldSession session = RuntimeBootstrap.openWorld(options, loaded);
            return assemble(options, loaded, session.pipeline(), session.world());
        } catch (RuntimeException | Error failure) {
            RuntimeBootstrap.closeAfterFailure(loaded.mods(), failure);
            throw failure;
        }
    }

    /**
     * 从 {@code options.modsDirectory()} 加载模组加上提供的预加载/捆绑源，并从 {@link #save(Path)} 创建的二进制保存文件恢复世界。使用保存文件中存储的维度和种子。
     */
    public static GameRuntime load(
            RuntimeOptions options,
            Path saveFile,
            List<ModSource> preloadedMods,
            ModLogFactory loggerFactory) {
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(saveFile, "saveFile");
        RuntimeBootstrap.LoadedMods loaded = RuntimeBootstrap.loadMods(options, preloadedMods, loggerFactory);
        try {
            RuntimeBootstrap.WorldSession session = RuntimeBootstrap.restoreWorld(saveFile, loaded);
            return assemble(options, loaded, session.pipeline(), session.world());
        } catch (RuntimeException | Error failure) {
            RuntimeBootstrap.closeAfterFailure(loaded.mods(), failure);
            throw failure;
        }
    }

    private static GameRuntime assemble(
            RuntimeOptions options,
            RuntimeBootstrap.LoadedMods loaded,
            DefaultWorldPipeline pipeline,
            World world) {
        RecipeManager recipes = new RecipeManager(loaded.registry());
        Simulation simulation = new Simulation(world, loaded.events());
        return new GameRuntime(options, loaded, pipeline, world, recipes, simulation);
    }

    public RuntimeOptions options() {
        return options;
    }

    public ModLoadResult mods() {
        return mods;
    }

    /** 按初始化顺序初始化模组描述符的便捷视图。 */
    public List<ModDescriptor> modDescriptors() {
        return mods.mods().stream().map(container -> container.descriptor()).toList();
    }

    public RegistryAccess registries() {
        return registry;
    }

    /** 共享只读资源管理器，按核心与模组加载顺序聚合类路径资源。 */
    public ResourceManager resources() {
        return mods.resources();
    }

    public EventBus events() {
        return events;
    }

    public World world() {
        return world;
    }

    public DefaultWorldPipeline pipeline() {
        return pipeline;
    }

    public RecipeManager recipes() {
        return recipes;
    }

    public Simulation simulation() {
        return simulation;
    }

    /** 共享声音注册表由模组初始化器填充；由客户端音频运行时消耗。 */
    public SoundRegistry sounds() {
        return sounds;
    }

    public long currentTick() {
        return simulation.currentTick();
    }

    /** 执行一个逻辑刻。 */
    public long tick() {
        requireOpen();
        return simulation.tick();
    }

    /** 执行 {@code ticks} 逻辑刻并返回结果刻值。 */
    public long tick(int ticks) {
        if (ticks < 0) {
            throw new IllegalArgumentException("Tick count must not be negative: " + ticks);
        }
        for (int index = 0; index < ticks; index++) {
            tick();
        }
        return simulation.currentTick();
    }

    /** 将所有加载的世界区块保存到二进制保存文件。 */
    public void save(Path file) {
        requireOpen();
        Objects.requireNonNull(file, "file");
        RuntimeBootstrap.save(world, file);
    }

    public boolean isClosed() {
        return closed.get();
    }

    private void requireOpen() {
        if (closed.get()) {
            throw new IllegalStateException("GameRuntime is closed");
        }
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            mods.close();
        }
    }
}
