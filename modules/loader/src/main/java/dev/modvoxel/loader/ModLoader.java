package dev.modvoxel.loader;

import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.log.ModLog;
import dev.modvoxel.api.log.ModLogFactory;
import dev.modvoxel.api.log.ModLogs;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.RegistryFrozenException;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ClasspathResourceSource;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.api.resource.ResourceSource;
import dev.modvoxel.api.sound.SoundRegistry;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * 发现、解析、隔离并初始化模组，然后冻结共享的注册表。
 *
 * <p>加载是一个单线程启动操作。每个模组接收自己的类加载句柄和 {@link ModContext}。文件支持模组使用隔离的子优先 {@link ModClassLoader}；预加载的模组从主机提供的 {@link ClassLoader}
 * 解析类。两种类型都可以在一次加载中混合，并遵循相同的依赖顺序、生命周期和注册表行为。初始化程序按依赖顺序运行。发生任何故障时，到目前为止创建的类加载句柄都会关闭，失败的模组被标记为
 * {@link ModState#FAILED}，并引发诊断异常。仅当每个初始化器成功返回后，注册表集才会被冻结。</p>
 */
public final class ModLoader {

    /** 默认加载程序记录器名称。 */
    public static final String LOADER_LOGGER_NAME = "dev.modvoxel.loader";

    private final GameRegistry registries;
    private final EventBus events;
    private final ClassLoader sharedClassLoader;
    private final ModResolver resolver = new ModResolver();
    private final ModLogFactory loggerFactory;
    private final ModLog logger;
    private final SoundRegistry sounds;

    /** 使用默认的 stderr 支持的记录器在 {@link ModLog.Level#INFO} 创建一个加载器。 */
    public ModLoader(GameRegistry registries, EventBus events) {
        this(registries, events, ModLogs.stderrFactory(ModLog.Level.INFO));
    }

    /**
     * 创建一个加载器，其加载器记录器和每模组记录器来自 {@code loggerFactory}。加载器记录器名为 {@link #LOADER_LOGGER_NAME}；每个模组记录器被命名为 {@code modvoxel.mod.<modId>}。
     */
    public ModLoader(GameRegistry registries, EventBus events, ModLogFactory loggerFactory) {
        this(registries, events, loggerFactory, new SoundRegistry());
    }

    /**
     * 创建一个加载程序，其中包含与客户端音频运行时共享的调用者拥有的声音注册表。如果没有显式的注册表，则会创建新的每个加载器注册表并通过 {@link #sounds()} 可用。
     */
    public ModLoader(
            GameRegistry registries,
            EventBus events,
            ModLogFactory loggerFactory,
            SoundRegistry sounds) {
        this.registries = Objects.requireNonNull(registries, "registries");
        this.events = Objects.requireNonNull(events, "events");
        if (registries.isFrozen()) {
            throw new RegistryFrozenException("Cannot load mods into an already frozen registry set");
        }
        ClassLoader loader = ModInitializer.class.getClassLoader();
        this.sharedClassLoader = loader != null ? loader : ClassLoader.getPlatformClassLoader();
        this.loggerFactory = Objects.requireNonNull(loggerFactory, "loggerFactory");
        this.logger = Objects.requireNonNull(loggerFactory.create(LOADER_LOGGER_NAME), "loader logger");
        this.sounds = Objects.requireNonNull(sounds, "sounds");
    }

    /** 声音注册表在加载期间由模组初始化器填充。 */
    public SoundRegistry sounds() {
        return sounds;
    }

    /** 发现 {@code modsDirectory} 中的模组并使用桌面文件加载器加载它们。 */
    public ModLoadResult load(Path modsDirectory) {
        return load(new DirectoryModLocator(modsDirectory));
    }

    /** 使用自定义定位器来发现模组并加载它们。 */
    public ModLoadResult load(ModLocator locator) {
        Objects.requireNonNull(locator, "locator");
        return loadSources(locator.discover());
    }

    /**
     * 解析并初始化提供的源。源可以是文件支持的、预加载的或两者的混合。
     *
     * @throws ModResolutionException 如果无法解决依赖关系
     * @throws ModInitializationException 如果无法构造或初始化入口点，
     * 或注册表最终确定失败
     */
    public ModLoadResult loadSources(Collection<ModSource> discovered) {
        List<ModSource> ordered = resolver.resolve(discovered);
        List<ModContainer> containers = new ArrayList<>(ordered.size());
        ResourceManager resourceManager = null;
        try {
            List<List<ModInitializer>> initializers = new ArrayList<>(ordered.size());
            for (ModSource source : ordered) {
                String modId = source.descriptor().id();
                logger.debug("Constructing mod {0} from {1}", modId, source.origin());
                ModClassHandle classHandle = source.openClassHandle(sharedClassLoader);
                ModContainer container = new ModContainer(source, classHandle);
                containers.add(container);
                List<ModInitializer> constructed;
                try {
                    constructed = ModInitializerFactory.constructInitializers(container);
                } catch (RuntimeException | Error failure) {
                    container.transition(ModState.FAILED);
                    throw failure;
                }
                initializers.add(constructed);
                container.transition(ModState.CONSTRUCTED);
            }
            List<ResourceSource> resourceSources = new ArrayList<>(containers.size() + 1);
            resourceSources.add(new ClasspathResourceSource("classpath:modvoxel-core", sharedClassLoader));
            for (ModContainer container : containers) {
                resourceSources.add(new ClasspathResourceSource("mod:" + container.id(), container.classLoader()));
            }
            resourceManager = new ClasspathResourceManager(resourceSources);

            for (int index = 0; index < containers.size(); index++) {
                ModContainer container = containers.get(index);
                container.transition(ModState.INITIALIZING);
                logger.debug("Initializing mod {0}", container.id());
                ModContext context = new LoaderModContext(
                        container.id(),
                        container.descriptor().version(),
                        registries,
                        events,
                        Objects.requireNonNull(
                                loggerFactory.create("modvoxel.mod." + container.id()),
                                "logger for mod " + container.id()),
                        sounds,
                        resourceManager);
                try {
                    for (ModInitializer initializer : initializers.get(index)) {
                        initializer.onInitialize(context);
                    }
                } catch (Exception | LinkageError failure) {
                    container.transition(ModState.FAILED);
                    throw new ModInitializationException(
                            container.id(),
                            "Mod '" + container.id() + "' failed during initialization: "
                                    + ModErrors.describe(failure),
                            failure);
                }
                container.transition(ModState.INITIALIZED);
            }

            try {
                registries.freeze();
            } catch (RuntimeException | LinkageError failure) {
                throw new ModInitializationException(
                        "", "Failed to finalize registries after mod initialization: "
                                + ModErrors.describe(failure), failure);
            }
            logger.info("Loaded {0} mod(s); registries are frozen", containers.size());
            return new ModLoadResult(containers, resourceManager);
        } catch (RuntimeException | Error failure) {
            closeAfterFailure(containers, resourceManager, failure);
            throw failure;
        }
    }

    private static void closeAfterFailure(
            List<ModContainer> containers,
            ResourceManager resourceManager,
            Throwable primary) {
        if (resourceManager != null) {
            try {
                resourceManager.close();
            } catch (RuntimeException closeFailure) {
                primary.addSuppressed(closeFailure);
            }
        }
        for (ModContainer container : containers) {
            try {
                container.classHandle().close();
            } catch (IOException closeFailure) {
                primary.addSuppressed(closeFailure);
            }
        }
    }
}
