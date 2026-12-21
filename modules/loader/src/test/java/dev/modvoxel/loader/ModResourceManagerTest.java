package dev.modvoxel.loader;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.log.ModLog;
import dev.modvoxel.api.log.ModLogFactory;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.loader.fixtures.AlphaMod;
import dev.modvoxel.loader.fixtures.ResourceReadingMod;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModResourceManagerTest {

    private static final ResourceLocation CORE_PROBE = ResourceLocation.of("modvoxel", "test-core.txt");
    private static final ResourceLocation ALPHA_RESOURCE = ResourceLocation.of("alpha", "config/greeting.txt");

    @Test
    void exposesCoreAndModResourcesAndRejectsReadsAfterClose() throws Exception {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            Path modRoot = TestMods.exploded(work.modsDir(), "alpha",
                    TestMods.descriptorJson("alpha", "1.0.0", AlphaMod.class.getName(), List.of(), List.of()),
                    AlphaMod.class);
            Path resource = modRoot.resolve("alpha/config/greeting.txt");
            Files.createDirectories(resource.getParent());
            Files.writeString(resource, "hello from alpha", StandardCharsets.UTF_8);

            ModLoadResult result = new ModLoader(new GameRegistry(), new SimpleEventBus()).load(work.modsDir());
            try (result) {
                ResourceManager resources = result.resources();

                assertEquals("core probe\n", resources.readUtf8(CORE_PROBE));
                assertEquals("hello from alpha", resources.readUtf8(ALPHA_RESOURCE));
                assertEquals("hello from alpha", resources.readUtf8("alpha:config/greeting.txt"));
                assertTrue(resources.exists(ALPHA_RESOURCE));
                assertTrue(resources.exists(CORE_PROBE));

                ResourceLocation missing = ResourceLocation.of("alpha", "config/missing.txt");
                ResourceException failure = assertThrows(
                        ResourceException.class, () -> resources.readBytes(missing));
                assertEquals(missing.toString(), failure.resourceId());
                assertTrue(failure.source().contains("mod:alpha"));
                assertTrue(failure.source().contains("classpath:modvoxel-core"));
            }
            assertThrows(ResourceException.class, () -> result.resources().readUtf8(CORE_PROBE));
        }
    }

    @Test
    void initializerReadsOwnBundledResourcesThroughModContext() throws Exception {
        try (TestMods.WorkDir work = TestMods.workDir()) {
            Path modRoot = TestMods.exploded(work.modsDir(), "reader",
                    TestMods.descriptorJson("reader", "1.0.0", ResourceReadingMod.class.getName(),
                            List.of(), List.of()),
                    ResourceReadingMod.class);
            Path resource = modRoot.resolve("reader/data/message.txt");
            Files.createDirectories(resource.getParent());
            Files.writeString(resource, "from context", StandardCharsets.UTF_8);

            RecordingLoggerFactory loggerFactory = new RecordingLoggerFactory();
            ModLoadResult result = new ModLoader(
                    new GameRegistry(), new SimpleEventBus(), loggerFactory).load(work.modsDir());
            try (result) {
                assertTrue(loggerFactory.messages().contains("reader: from context"),
                        () -> "Captured logs: " + loggerFactory.messages());
            }
        }
    }

    private static final class RecordingLoggerFactory implements ModLogFactory {
        private final List<String> messages = new CopyOnWriteArrayList<>();

        List<String> messages() {
            return List.copyOf(messages);
        }

        @Override
        public ModLog create(String name) {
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
                    if (name.equals("modvoxel.mod.reader")) {
                        messages.add(ModLog.format(message, args));
                    }
                }
            };
        }
    }
}
