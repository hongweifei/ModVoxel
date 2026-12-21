package dev.modvoxel.app;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.log.ModLog;
import dev.modvoxel.api.log.ModLogFactory;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.action.BreakResult;
import dev.modvoxel.engine.crafting.CraftingGrid;
import dev.modvoxel.engine.crafting.CraftingResult;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.loader.ModDescriptorParser;
import dev.modvoxel.loader.ModResolutionException;
import dev.modvoxel.loader.ModSource;
import dev.modvoxel.loader.ModState;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameRuntimeTest {

    private static final class Workspace implements AutoCloseable {
        private final Path root;

        private Workspace(Path root) {
            this.root = root;
        }

        static Workspace create() {
            Path base = Path.of(System.getProperty("modvoxel.workDir", ".work"))
                    .toAbsolutePath().resolve("app-tests");
            try {
                Files.createDirectories(base);
                return new Workspace(Files.createTempDirectory(base, "case-"));
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }

        Path modsWithBundledJars() throws IOException {
            String jars = System.getProperty("modvoxel.modJars");
            assertNotNull(jars, "modvoxel.modJars system property must be set by the build");
            List<String> paths = List.of(jars.split(java.util.regex.Pattern.quote(File.pathSeparator)));
            assertEquals(8, paths.size(), "all bundled mod jars must be prepared");
            Path mods = root.resolve("mods");
            Files.createDirectories(mods);
            for (String jar : paths) {
                Path source = Path.of(jar);
                Files.copy(source, mods.resolve(source.getFileName()));
            }
            return mods;
        }

        @Override
        public void close() {
            try (var walk = Files.walk(root)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException failure) {
                        throw new UncheckedIOException(failure);
                    }
                });
            } catch (IOException failure) {
                throw new UncheckedIOException("Failed to clean app test workspace " + root, failure);
            }
        }
    }

    @Test
    void bootsTicksSavesRestoresAndRejectsMissingMods() throws IOException {
        bootsBaseModHeadlesslyTicksAndRoundTripsSave();
        openFailsWhenNoModsAreDiscovered();
    }

    private void bootsBaseModHeadlesslyTicksAndRoundTripsSave() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path modsDir = workspace.modsWithBundledJars();
            RuntimeOptions options = RuntimeOptions.of(modsDir, 77L);
            Path saveFile = workspace.root.resolve("runtime-world.mvxw");
            BlockPos placed = new BlockPos(8, 200, 8);
            BlockPos marker = new BlockPos(3, 201, 3);
            GameRuntime runtime = GameRuntime.open(options, List.of(), null);
            try {
                assertEquals(8, runtime.mods().size());
                assertEquals("modvoxel.base", runtime.mods().mods().get(0).id());
                assertEquals(ModState.INITIALIZED, runtime.mods().mods().get(0).state());
                assertTrue(runtime.mods().mods().get(0).origin().startsWith("jar "));
                assertEquals(List.of("modvoxel.base", "modvoxel.color", "modvoxel.copper",
                                "modvoxel.deepfreeze", "modvoxel.stone", "modvoxel.tools",
                                "modvoxel.wood", "modvoxel.worldgen"),
                        runtime.modDescriptors().stream().map(descriptor -> descriptor.id()).toList());
                assertTrue(runtime.registries().isFrozen());
                assertTrue(runtime.registries().tags().isFrozen());

                Registry<Block> blocks = runtime.registries().registry(Registries.BLOCK);
                assertEquals(1314, blocks.size());
                assertEquals(1694, runtime.registries().registry(Registries.ITEM).size());
                assertEquals(984, runtime.recipes().size());
                assertTrue(blocks.contains(ResourceLocation.parse("modvoxel.base:oak_log")));
                assertTrue(blocks.contains(ResourceLocation.parse("modvoxel.base:torch")));
                Block torch = blocks.getOrThrow(ResourceLocation.parse("modvoxel.base:torch"));
                assertEquals(14, torch.settings().lightEmission());
                assertEquals(2, torch.states().size());
                Block oakLog = blocks.getOrThrow(ResourceLocation.parse("modvoxel.base:oak_log"));
                assertEquals(3, oakLog.states().size());
                TagKey<dev.modvoxel.api.content.Item> planksTag =
                        TagKey.of(Registries.ITEM, ResourceLocation.parse("modvoxel.base:planks"));
                assertEquals(13, runtime.registries().tags().members(planksTag).size());
                assertTrue(runtime.registries().tags().members(planksTag).stream()
                        .anyMatch(key -> key.location().equals(ResourceLocation.parse("modvoxel.base:oak_planks"))));

                assertEquals(ResourceLocation.parse("modvoxel.base:starter"),
                        runtime.world().settings().dimensionId());
                assertEquals(77L, runtime.world().settings().seed());
                assertEquals(-64, runtime.world().minY());
                assertEquals(384, runtime.world().height());
                assertEquals(24, runtime.world().sectionCount());

                ChunkColumn chunk = runtime.world().getOrCreateChunk(0, 0);
                assertEquals(24, chunk.sectionCount());
                assertEquals(1, runtime.world().loadedChunkCount());
                Block air = blocks.getOrThrow(ResourceLocation.parse("modvoxel.base:air"));
                assertEquals(air, runtime.world().getBlockState(8, 250, 8).block());

                AtomicInteger scheduled = new AtomicInteger();
                runtime.simulation().scheduler().schedule(1, scheduled::incrementAndGet);
                runtime.tick(2);
                assertEquals(1, scheduled.get());
                assertEquals(2L, runtime.currentTick());

                // 通过行动和制作来锻炼真实的内容。
                Inventory inventory = new Inventory(36);
                dev.modvoxel.api.content.Item torchItem = runtime.registries().registry(Registries.ITEM)
                        .getOrThrow(ResourceLocation.parse("modvoxel.base:torch"));
                inventory.setStack(0, ItemStack.of(torchItem, 2));
                assertTrue(BlockActions.tryPlace(runtime.world(), runtime.events(), inventory, 0, placed));
                assertEquals(torch, runtime.world().getBlockState(placed).block());
                BreakResult mined = BlockActions.breakBlock(runtime.world(), runtime.events(), inventory, -1, placed);
                assertTrue(mined.broken());
                assertFalse(mined.drops().isEmpty());
                assertEquals(air, runtime.world().getBlockState(placed).block());

                CraftingGrid grid = new CraftingGrid(3, 3);
                dev.modvoxel.api.content.Item logItem = runtime.registries().registry(Registries.ITEM)
                        .getOrThrow(ResourceLocation.parse("modvoxel.base:oak_log"));
                grid.set(0, 0, ItemStack.of(logItem, 1));
                CraftingResult planks = runtime.recipes().craft(grid).orElseThrow();
                assertEquals(ResourceLocation.parse("modvoxel.base:oak_planks"), planks.recipeId());
                assertEquals(4, planks.result().count());

                Block planksBlock = blocks.getOrThrow(ResourceLocation.parse("modvoxel.base:oak_planks"));
                runtime.world().setBlockState(marker, planksBlock.defaultState());
                assertTrue(runtime.world().getBlockState(marker).block() == planksBlock);
                runtime.save(saveFile);
                assertTrue(Files.size(saveFile) > 0);
            } finally {
                runtime.close();
            }
            assertTrue(runtime.isClosed());
            runtime.close();
            assertThrows(IllegalStateException.class, runtime::tick);
            assertThrows(IllegalStateException.class, () -> runtime.save(saveFile));

            try (GameRuntime loaded = GameRuntime.load(options, saveFile, List.of(), null)) {
                assertEquals(8, loaded.mods().size());
                assertEquals(77L, loaded.world().settings().seed());
                assertEquals(ResourceLocation.parse("modvoxel.base:starter"),
                        loaded.world().settings().dimensionId());
                assertTrue(loaded.world().isChunkLoaded(0, 0));
                assertEquals(1, loaded.world().loadedChunkCount());
                Block planksBlock = loaded.registries().registry(Registries.BLOCK)
                        .getOrThrow(ResourceLocation.parse("modvoxel.base:oak_planks"));
                assertEquals(planksBlock.defaultState(), loaded.world().getBlockState(marker));
                Block air = loaded.registries().registry(Registries.BLOCK)
                        .getOrThrow(ResourceLocation.parse("modvoxel.base:air"));
                assertEquals(air.defaultState(), loaded.world().getBlockState(placed));
                assertEquals(984, loaded.recipes().size());
            }
        }
    }

    @Test
    void opensAndRestoresWithPreloadedModSourceAndCustomLoggerFactory() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            String baseJarText = System.getProperty("modvoxel.baseJar");
            assertNotNull(baseJarText, "modvoxel.baseJar system property must be set by the build");
            Path baseJar = Path.of(baseJarText);
            String descriptorJson;
            try (ZipFile zip = new ZipFile(baseJar.toFile())) {
                ZipEntry entry = zip.getEntry("modvoxel.mod.json");
                assertNotNull(entry, "base jar must contain modvoxel.mod.json");
                try (var input = zip.getInputStream(entry)) {
                    descriptorJson = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
            ModDescriptor descriptor = ModDescriptorParser.parse(descriptorJson, "base jar");
            List<String> loggerNames = new CopyOnWriteArrayList<>();
            List<String> messages = new CopyOnWriteArrayList<>();
            ModLogFactory loggerFactory = name -> {
                loggerNames.add(name);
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
                        messages.add(ModLog.format(message, args));
                    }
                };
            };
            Path missingModsDir = workspace.root.resolve("no-file-mods");
            Path saveFile = workspace.root.resolve("preloaded-world.mvxw");
            List<ModDescriptor> loadedDescriptors;
            try (URLClassLoader loader = new URLClassLoader(
                    new URL[] {baseJar.toUri().toURL()}, GameRuntimeTest.class.getClassLoader())) {
                ModSource source = ModSource.preloaded(descriptor, loader);
                RuntimeOptions options = RuntimeOptions.of(missingModsDir, 42L);
                try (GameRuntime runtime = GameRuntime.open(options, List.of(source), loggerFactory)) {
                    assertEquals(1, runtime.mods().size());
                    assertEquals("modvoxel.base", runtime.mods().mods().get(0).id());
                    assertEquals(ModState.INITIALIZED, runtime.mods().mods().get(0).state());
                    assertTrue(runtime.mods().mods().get(0).origin().startsWith("preloaded:modvoxel.base"));
                    assertEquals(408, runtime.registries().registry(Registries.BLOCK).size());
                    assertEquals(42L, runtime.world().settings().seed());
                    assertTrue(runtime.registries().isFrozen());
                    loadedDescriptors = runtime.modDescriptors();
                    runtime.save(saveFile);
                }
                try (GameRuntime restored = GameRuntime.load(
                        RuntimeOptions.of(missingModsDir, 0L), saveFile, List.of(source), loggerFactory)) {
                    assertEquals(loadedDescriptors, restored.modDescriptors());
                    assertEquals(42L, restored.world().settings().seed());
                }
            }
            assertTrue(loggerNames.contains("dev.modvoxel.loader"));
            assertTrue(loggerNames.contains("modvoxel.mod.modvoxel.base"));
            assertTrue(messages.stream().anyMatch(message -> message.contains("Loaded 1 mod(s)")));
        }
    }

    private void openFailsWhenNoModsAreDiscovered() throws IOException {
        try (Workspace workspace = Workspace.create()) {
            Path missing = workspace.root.resolve("missing-mods");
            ModResolutionException failure = assertThrows(
                    ModResolutionException.class,
                    () -> GameRuntime.open(RuntimeOptions.of(missing, 0L), List.of(), null));
            assertTrue(failure.getMessage().contains("No mods were discovered"));
        }
    }
}
