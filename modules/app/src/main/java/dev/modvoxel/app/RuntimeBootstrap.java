package dev.modvoxel.app;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ContentOwnership;
import dev.modvoxel.api.content.ContentProfile;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.log.ModLog;
import dev.modvoxel.api.log.ModLogFactory;
import dev.modvoxel.api.log.ModLogs;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.sound.SoundRegistry;
import dev.modvoxel.engine.storage.BinaryWorldStorage;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import dev.modvoxel.loader.DirectoryModLocator;
import dev.modvoxel.loader.ModContainer;
import dev.modvoxel.loader.ModLoadResult;
import dev.modvoxel.loader.ModLoader;
import dev.modvoxel.loader.ModSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * {@link GameRuntime} 的内部引导协作者：加载模组，组装世界状态并拥有共享的二进制保存存储。保持包私有，因此公共运行时外观仍然是暴露给前端的唯一入口点。
 */
final class RuntimeBootstrap {

    private static final BinaryWorldStorage STORAGE = new BinaryWorldStorage();

    private RuntimeBootstrap() {
    }

    record LoadedMods(GameRegistry registry, EventBus events, ModLoadResult mods, SoundRegistry sounds) {
    }

    record WorldSession(DefaultWorldPipeline pipeline, World world) {
    }

    static LoadedMods loadMods(
            RuntimeOptions options, List<ModSource> preloadedMods, ModLogFactory loggerFactory) {
        Objects.requireNonNull(preloadedMods, "preloadedMods");
        GameRegistry registry = new GameRegistry();
        EventBus events = new SimpleEventBus();
        SoundRegistry sounds = new SoundRegistry();
        ModLoader loader = new ModLoader(
                registry, events,
                loggerFactory == null ? ModLogs.stderrFactory(ModLog.Level.INFO) : loggerFactory,
                sounds);
        List<ModSource> sources = new ArrayList<>(
                new DirectoryModLocator(options.modsDirectory()).discover());
        for (ModSource source : preloadedMods) {
            sources.add(Objects.requireNonNull(source, "preloadedMods must not contain null"));
        }
        ModLoadResult mods = loader.loadSources(sources);
        try {
            ContentProfile profile = ContentProfile.load();
            profile.validateLoadedMods(
                    mods.mods().stream().map(ModContainer::descriptor).toList());
            ContentOwnership.load().validate(profile, registry);
            return new LoadedMods(registry, events, mods, sounds);
        } catch (RuntimeException | Error failure) {
            closeAfterFailure(mods, failure);
            throw failure;
        }
    }

    static WorldSession openWorld(RuntimeOptions options, LoadedMods loaded) {
        ResourceLocation dimensionId = options.dimensionId().orElseGet(() -> selectDimension(loaded.registry()));
        DefaultWorldPipeline pipeline = new DefaultWorldPipeline(loaded.events());
        World world = new World(
                new WorldSettings(dimensionId, options.seed()),
                loaded.registry(),
                loaded.events(),
                pipeline);
        return new WorldSession(pipeline, world);
    }

    static WorldSession restoreWorld(Path saveFile, LoadedMods loaded) {
        DefaultWorldPipeline pipeline = new DefaultWorldPipeline(loaded.events());
        World world = STORAGE.load(saveFile, loaded.registry(), loaded.events(), pipeline);
        return new WorldSession(pipeline, world);
    }

    static void save(World world, Path file) {
        STORAGE.save(world, file);
    }

    static ResourceLocation selectDimension(RegistryAccess registries) {
        Registry<Dimension> dimensions = registries.registry(Registries.DIMENSION);
        if (dimensions.isEmpty()) {
            throw new IllegalStateException(
                    "No dimensions are registered; a mod must register a dimension before a world can be created");
        }
        if (dimensions.size() > 1) {
            throw new IllegalStateException(
                    "Multiple dimensions are registered " + dimensions.locations()
                            + "; select one with RuntimeOptions.withDimension(...) or --dimension");
        }
        return dimensions.locations().iterator().next();
    }

    static void closeAfterFailure(ModLoadResult mods, Throwable failure) {
        try {
            mods.close();
        } catch (RuntimeException closeFailure) {
            failure.addSuppressed(closeFailure);
        }
    }
}
