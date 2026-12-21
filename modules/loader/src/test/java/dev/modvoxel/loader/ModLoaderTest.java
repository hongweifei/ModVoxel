package dev.modvoxel.loader;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.log.ModLog;
import dev.modvoxel.api.log.ModLogFactory;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.registry.DuplicateRegistrationException;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryFrozenException;
import dev.modvoxel.loader.fixtures.AlphaMod;
import dev.modvoxel.loader.fixtures.BetaMod;
import dev.modvoxel.loader.fixtures.ConflictMod;
import dev.modvoxel.loader.fixtures.FailingMod;
import dev.modvoxel.loader.fixtures.HookMod;
import dev.modvoxel.loader.fixtures.LoggingMod;
import dev.modvoxel.loader.fixtures.NotAnInitializer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModLoaderTest {

    @Test
    void loadsFileModsInDependencyOrderWithIsolationAndLifecycle() throws Exception {
        loadsExplodedAndJarModsInDependencyOrder();
        sharesPublicEngineHookContractsWithModsWhileIsolatingLoaderInternals();
    }

    @Test
    void rejectsResolutionFailuresBeforeFreezing() {
        failsOnMissingDependencyWithoutFreezing();
        failsOnIncompatibleDependencyVersion();
        preloadedModMissingDependencyFailsBeforeFreezing();
    }

    @Test
    void reportsInitializerEntrypointAndDuplicateRegistrationFailures() {
        failingInitializerIsReportedAndLeavesRegistriesUnfrozen();
        rejectsEntrypointThatDoesNotImplementInitializer();
        reportsDuplicateRegistrationAcrossMods();
    }

    @Test
    void rejectsMalformedSourcesAndEmptyDiscovery() throws Exception {
        rejectsJarWithoutDescriptor();
        emptyModsDirectoryFailsWithClearMessage();
    }

    @Test
    void loadsPreloadedAndMixedSourcesInDependencyOrder() throws Exception {
        loadsPreloadedModFromExistingClassLoaderWithoutFiles();
        loadsMixedPreloadedAndFileSourcesInDependencyOrder();
    }

    private void loadsExplodedAndJarModsInDependencyOrder() throws Exception {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            Path modsDir = work.modsDir();
            TestMods.jar(modsDir, "alpha.jar",
                    TestMods.descriptorJson("alpha", "1.0.0", AlphaMod.class.getName(), List.of(), List.of()),
                    AlphaMod.class);
            TestMods.exploded(modsDir, "beta-folder",
                    TestMods.descriptorJson("beta", "2.0.0", BetaMod.class.getName(),
                            List.of(TestMods.Dependency.of("alpha", ">=1.0.0")), List.of()),
                    BetaMod.class);

            GameRegistry registry = new GameRegistry();
            ModLoadResult result = new ModLoader(registry, new SimpleEventBus()).load(modsDir);

            assertEquals(2, result.size());
            assertEquals(List.of("alpha", "beta"),
                    result.mods().stream().map(ModContainer::id).toList());
            assertEquals(ModState.INITIALIZED, result.mods().get(0).state());
            assertEquals(ModState.INITIALIZED, result.mods().get(1).state());
            assertTrue(result.mods().get(0).origin().startsWith("jar "));
            assertTrue(result.mods().get(1).origin().startsWith("directory "));
            assertTrue(registry.isFrozen());
            assertTrue(registry.registry(Registries.BLOCK).contains(ResourceLocation.of("alpha", "alpha_block")));
            assertTrue(registry.registry(Registries.BLOCK).contains(ResourceLocation.of("beta", "beta_block")));
            assertThrows(RegistryFrozenException.class, () -> registry.register(
                    Registries.BLOCK, ResourceLocation.of("alpha", "late"),
                    new dev.modvoxel.api.content.Block(
                            dev.modvoxel.api.content.BlockSettings.builder().build())));

            ModClassLoader alphaLoader = assertInstanceOf(ModClassLoader.class, result.mods().get(0).classLoader());
            ModClassLoader betaLoader = assertInstanceOf(ModClassLoader.class, result.mods().get(1).classLoader());
            assertNotSame(alphaLoader, betaLoader);
            assertNotSame(alphaLoader, ModLoader.class.getClassLoader());
            assertEquals(ClassLoader.getPlatformClassLoader(), alphaLoader.getParent());

            result.close();
            assertTrue(result.isClosed());
            result.close();
            assertThrows(ClassNotFoundException.class, () -> alphaLoader.loadClass(NotAnInitializer.class.getName()));
        }
    }

    private void failsOnMissingDependencyWithoutFreezing() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            TestMods.exploded(work.modsDir(), "beta",
                    TestMods.descriptorJson("beta", "1.0.0", BetaMod.class.getName(),
                            List.of(TestMods.Dependency.of("ghost", ">=1.0.0")), List.of()),
                    BetaMod.class);
            GameRegistry registry = new GameRegistry();

            ModResolutionException failure = assertThrows(
                    ModResolutionException.class,
                    () -> new ModLoader(registry, new SimpleEventBus()).load(work.modsDir()));
            assertTrue(failure.getMessage().contains("Mod 'beta'"));
            assertTrue(failure.getMessage().contains("missing dependency 'ghost'"));
            assertFalse(registry.isFrozen());
        }
    }

    private void failsOnIncompatibleDependencyVersion() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            Path modsDir = work.modsDir();
            TestMods.jar(modsDir, "alpha.jar",
                    TestMods.descriptorJson("alpha", "1.0.0", AlphaMod.class.getName(), List.of(), List.of()),
                    AlphaMod.class);
            TestMods.exploded(modsDir, "beta",
                    TestMods.descriptorJson("beta", "1.0.0", BetaMod.class.getName(),
                            List.of(TestMods.Dependency.of("alpha", "^2.0.0")), List.of()),
                    BetaMod.class);
            GameRegistry registry = new GameRegistry();

            ModResolutionException failure = assertThrows(
                    ModResolutionException.class,
                    () -> new ModLoader(registry, new SimpleEventBus()).load(modsDir));
            assertTrue(failure.getMessage().contains("requires 'alpha' ^2.0.0"));
            assertTrue(failure.getMessage().contains("provides version 1.0.0"));
            assertFalse(registry.isFrozen());
        }
    }

    private void failingInitializerIsReportedAndLeavesRegistriesUnfrozen() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            Path modsDir = work.modsDir();
            TestMods.jar(modsDir, "alpha.jar",
                    TestMods.descriptorJson("alpha", "1.0.0", AlphaMod.class.getName(), List.of(), List.of()),
                    AlphaMod.class);
            TestMods.exploded(modsDir, "failing",
                    TestMods.descriptorJson("failing", "1.0.0", FailingMod.class.getName(),
                            List.of(TestMods.Dependency.of("alpha", "*")), List.of()),
                    FailingMod.class);
            GameRegistry registry = new GameRegistry();
            SimpleEventBus events = new SimpleEventBus();

            ModInitializationException failure = assertThrows(
                    ModInitializationException.class, () -> new ModLoader(registry, events).load(modsDir));

            assertEquals("failing", failure.modId());
            assertTrue(failure.getMessage().contains("Mod 'failing' failed during initialization"));
            assertTrue(failure.getMessage().contains("intentional initialization failure"));
            assertInstanceOf(IllegalStateException.class, failure.getCause());
            assertFalse(registry.isFrozen());
            assertTrue(registry.registry(Registries.BLOCK).contains(ResourceLocation.of("alpha", "alpha_block")));
            assertTrue(registry.registry(Registries.BLOCK).contains(ResourceLocation.of("failing", "partial_block")));
        }
    }

    private void rejectsEntrypointThatDoesNotImplementInitializer() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            TestMods.exploded(work.modsDir(), "bad-entry",
                    TestMods.descriptorJson("bad-entry", "1.0.0", NotAnInitializer.class.getName(), List.of(), List.of()),
                    NotAnInitializer.class);
            GameRegistry registry = new GameRegistry();

            ModInitializationException failure = assertThrows(
                    ModInitializationException.class,
                    () -> new ModLoader(registry, new SimpleEventBus()).load(work.modsDir()));
            assertEquals("bad-entry", failure.modId());
            assertTrue(failure.getMessage().contains("does not implement"));
            assertFalse(registry.isFrozen());
        }
    }

    private void reportsDuplicateRegistrationAcrossMods() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            Path modsDir = work.modsDir();
            TestMods.jar(modsDir, "alpha.jar",
                    TestMods.descriptorJson("alpha", "1.0.0", AlphaMod.class.getName(), List.of(), List.of()),
                    AlphaMod.class);
            TestMods.exploded(modsDir, "conflict",
                    TestMods.descriptorJson("conflict", "1.0.0", ConflictMod.class.getName(), List.of(), List.of()),
                    ConflictMod.class);
            GameRegistry registry = new GameRegistry();

            ModInitializationException failure = assertThrows(
                    ModInitializationException.class,
                    () -> new ModLoader(registry, new SimpleEventBus()).load(modsDir));
            assertEquals("conflict", failure.modId());
            assertInstanceOf(DuplicateRegistrationException.class, failure.getCause());
            assertTrue(failure.getCause().getMessage().contains("alpha:alpha_block"));
            assertFalse(registry.isFrozen());
        }
    }

    private void rejectsJarWithoutDescriptor() throws IOException {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            Path modsDir = work.modsDir();
            Files.createDirectories(modsDir);
            Path jar = modsDir.resolve("not-a-mod.jar");
            try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
                output.putNextEntry(new JarEntry("readme.txt"));
                output.write("hello".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                output.closeEntry();
            }
            GameRegistry registry = new GameRegistry();

            ModLoadException failure = assertThrows(
                    ModLoadException.class,
                    () -> new ModLoader(registry, new SimpleEventBus()).load(modsDir));
            assertTrue(failure.getMessage().contains("does not contain modvoxel.mod.json"));
            assertTrue(failure.getMessage().contains("not-a-mod.jar"));
        }
    }

    private void sharesPublicEngineHookContractsWithModsWhileIsolatingLoaderInternals() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            TestMods.exploded(work.modsDir(), "hook",
                    TestMods.descriptorJson("hook", "1.0.0", dev.modvoxel.loader.fixtures.HookMod.class.getName(),
                            List.of(), List.of()),
                    dev.modvoxel.loader.fixtures.HookMod.class);
            GameRegistry registry = new GameRegistry();
            SimpleEventBus events = new SimpleEventBus();

            ModLoadResult result = new ModLoader(registry, events).load(work.modsDir());

            assertTrue(events.hasListeners(dev.modvoxel.engine.action.BlockBreakEvent.class));
            assertThrows(ClassNotFoundException.class,
                    () -> result.mods().get(0).classLoader().loadClass("dev.modvoxel.loader.ModLoader"));
            result.close();
        }
    }

    private void loadsPreloadedModFromExistingClassLoaderWithoutFiles() throws Exception {
        ModDescriptor descriptor = TestMods.descriptor(
                "hook", "1.0.0", HookMod.class.getName(), List.of(), List.of());
        ModSource source = ModSource.preloaded(descriptor, HookMod.class.getClassLoader());
        GameRegistry registry = new GameRegistry();
        SimpleEventBus events = new SimpleEventBus();
        ClassLoader hostLoader = HookMod.class.getClassLoader();

        ModLoadResult result;
        try (ModLoadResult loaded = new ModLoader(registry, events).loadSources(List.of(source))) {
            result = loaded;
            assertEquals(1, loaded.size());
            ModContainer mod = loaded.mods().get(0);
            assertEquals("hook", mod.id());
            assertEquals(ModState.INITIALIZED, mod.state());
            assertTrue(mod.origin().startsWith("preloaded:hook"));
            assertSame(hostLoader, mod.classLoader());
            assertTrue(registry.isFrozen());
            assertTrue(registry.registry(Registries.BLOCK).contains(ResourceLocation.of("hook", "hook_block")));
            assertTrue(events.hasListeners(dev.modvoxel.engine.action.BlockBreakEvent.class));
        }
        assertTrue(result.isClosed());
        // 加载结果关闭后，主机拥有的类加载器必须保持可用。
        assertSame(HookMod.class, hostLoader.loadClass(HookMod.class.getName()));
    }

    private void loadsMixedPreloadedAndFileSourcesInDependencyOrder() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            Path modsDir = work.modsDir();
            TestMods.jar(modsDir, "alpha.jar",
                    TestMods.descriptorJson("alpha", "1.0.0", AlphaMod.class.getName(), List.of(), List.of()),
                    AlphaMod.class);
            ModDescriptor betaDescriptor = TestMods.descriptor(
                    "beta", "2.0.0", BetaMod.class.getName(),
                    List.of(TestMods.Dependency.of("alpha", ">=1.0.0")), List.of());
            ModSource preloadedBeta = ModSource.preloaded(betaDescriptor, BetaMod.class.getClassLoader());
            GameRegistry registry = new GameRegistry();
            Path modsDirForFile = modsDir;

            // 通过定位器解析文件源，然后将其与预加载的源混合。
            List<ModSource> discovered = new DirectoryModLocator(modsDirForFile).discover();
            List<ModSource> mixed = new ArrayList<>(discovered);
            mixed.add(preloadedBeta);

            ModLoadResult result = new ModLoader(registry, new SimpleEventBus()).loadSources(mixed);

            assertEquals(List.of("alpha", "beta"), result.mods().stream().map(ModContainer::id).toList());
            assertEquals(ModState.INITIALIZED, result.mods().get(0).state());
            assertEquals(ModState.INITIALIZED, result.mods().get(1).state());
            assertInstanceOf(ModClassLoader.class, result.mods().get(0).classLoader());
            assertSame(BetaMod.class.getClassLoader(), result.mods().get(1).classLoader());
            assertTrue(registry.registry(Registries.BLOCK).contains(ResourceLocation.of("beta", "beta_block")));
            result.close();
        }
    }

    private void preloadedModMissingDependencyFailsBeforeFreezing() {
        ModDescriptor betaDescriptor = TestMods.descriptor(
                "beta", "2.0.0", BetaMod.class.getName(),
                List.of(TestMods.Dependency.of("missing", "*")), List.of());
        ModSource preloadedBeta = ModSource.preloaded(betaDescriptor, BetaMod.class.getClassLoader());
        GameRegistry registry = new GameRegistry();

        ModResolutionException failure = assertThrows(
                ModResolutionException.class,
                () -> new ModLoader(registry, new SimpleEventBus()).loadSources(List.of(preloadedBeta)));
        assertTrue(failure.getMessage().contains("missing dependency 'missing'"));
        assertFalse(registry.isFrozen());
    }

    @Test
    void routesLoaderAndModLogsThroughInjectedFactory() {
        List<String> names = new ArrayList<>();
        List<String> entries = new ArrayList<>();
        ModLogFactory factory = name -> {
            names.add(name);
            return new ModLog() {
                @Override
                public String name() {
                    return name;
                }

                @Override
                public boolean isEnabled(Level level) {
                    return true;
                }

                @Override
                public void log(Level level, String message, Object... args) {
                    entries.add(name + "|" + level + "|" + ModLog.format(message, args));
                }
            };
        };
        ModDescriptor descriptor = TestMods.descriptor(
                "logging", "1.0.0", LoggingMod.class.getName(), List.of(), List.of());
        ModSource preloaded = ModSource.preloaded(descriptor, LoggingMod.class.getClassLoader());
        GameRegistry registry = new GameRegistry();

        ModLoadResult result = new ModLoader(registry, new SimpleEventBus(), factory).loadSources(List.of(preloaded));

        assertTrue(names.contains(ModLoader.LOADER_LOGGER_NAME));
        assertTrue(names.contains("modvoxel.mod.logging"));
        assertTrue(entries.contains("modvoxel.mod.logging|INFO|Hello from logging"), entries.toString());
        assertTrue(entries.contains("dev.modvoxel.loader|INFO|Loaded 1 mod(s); registries are frozen"), entries.toString());
        result.close();
    }

    private void emptyModsDirectoryFailsWithClearMessage() {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            GameRegistry registry = new GameRegistry();
            ModResolutionException failure = assertThrows(
                    ModResolutionException.class,
                    () -> new ModLoader(registry, new SimpleEventBus()).load(work.modsDir()));
            assertTrue(failure.getMessage().contains("No mods were discovered"));
        }
    }
}
