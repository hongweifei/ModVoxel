package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.SoundEvent;
import dev.modvoxel.api.mod.ModDescriptor;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.app.RuntimeOptions;
import dev.modvoxel.client.audio.synth.ProceduralSoundLibrary;
import dev.modvoxel.loader.ModDescriptorParser;
import dev.modvoxel.loader.ModSource;
import dev.modvoxel.mods.base.BaseMod;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundMappingCoverageTest {

    private static final String BASE_NAMESPACE = "modvoxel.base";

    private static final class BaseFixture implements AutoCloseable {
        final Path workDir;
        final GameRuntime runtime;
        final Registry<SoundEvent> sounds;
        final Registry<Item> items;

        private BaseFixture(Path workDir, GameRuntime runtime) {
            this.workDir = workDir;
            this.runtime = runtime;
            this.sounds = runtime.registries().registry(Registries.SOUND_EVENT);
            this.items = runtime.registries().registry(Registries.ITEM);
        }

        static BaseFixture create() {
            Path base = Path.of(System.getProperty("modvoxel.workDir", ".work"))
                    .toAbsolutePath().resolve("client-core-tests");
            try {
                Files.createDirectories(base);
                Path dir = Files.createTempDirectory(base, "soundmap-");
                Path mods = dir.resolve("mods");
                Files.createDirectories(mods);
                String json;
                try (InputStream stream = BaseMod.class.getClassLoader()
                        .getResourceAsStream("modvoxel.mod.json")) {
                    assertNotNull(stream, "base mod descriptor resource");
                    json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                }
                ModDescriptor descriptor = ModDescriptorParser.parse(json, "test-base");
                ModSource source = ModSource.preloaded(descriptor, BaseMod.class.getClassLoader());
                GameRuntime runtime = GameRuntime.open(RuntimeOptions.of(mods, 0L), java.util.List.of(source), null);
                return new BaseFixture(dir, runtime);
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }

        @Override
        public void close() {
            runtime.close();
            try (var walk = Files.walk(workDir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // 尽最大努力
                    }
                });
            } catch (IOException ignored) {
                // 尽最大努力
            }
        }
    }

    @Test
    void registeredSoundEventsMapToAudibleSynthCuesAndSemanticParity() {
        allRegisteredSoundEventsMapToRecognizedAudibleSynthIds();
        dedicatedParityMappingsAreSemantic();
    }

    private void allRegisteredSoundEventsMapToRecognizedAudibleSynthIds() {
        try (BaseFixture fixture = BaseFixture.create()) {
            Set<ResourceLocation> synthIds = new HashSet<>();
            for (ResourceLocation eventId : fixture.sounds.locations()) {
                SoundMapping mapping = SoundMapper.map(eventId);
                assertNotNull(mapping, "null mapping for " + eventId);
                assertNotNull(mapping.sound(), "null synth id for " + eventId);
                assertNotNull(mapping.category(), "null category for " + eventId);
                assertTrue(mapping.volume() > 0.05f && mapping.volume() <= 1.0f, "bad volume for " + eventId);
                assertTrue(mapping.pitch() >= 0.5f && mapping.pitch() <= 1.5f, "bad pitch for " + eventId);
                assertTrue(mapping.range() >= 8.0f, "bad range for " + eventId);
                synthIds.add(mapping.sound());
            }
            assertTrue(synthIds.size() >= 250, "expected richly varied synth mappings, got " + synthIds.size());
            int generated = 0;
            for (ResourceLocation synthId : synthIds) {
                Optional<PcmBuffer> buffer = ProceduralSoundLibrary.generate(synthId, 8_000, 0L);
                assertTrue(buffer.isPresent(), "mapping target not recognized by synthesizer: " + synthId);
                PcmBuffer pcm = buffer.get();
                assertTrue(pcm.length() > 8, "empty synthesis for " + synthId);
                assertTrue(pcm.peakAbs() > 0.01f, "silent synthesis for " + synthId);
                generated++;
            }
            assertTrue(generated >= 250);
        }
    }

    private void dedicatedParityMappingsAreSemantic() {
        assertEquals(SoundIds.entity("zombie", "hurt"),
                SoundMapper.map(id("entity.zombie.hurt")).sound());
        assertEquals(SoundIds.entity("creeper", "ambient"),
                SoundMapper.map(id("entity.creeper.ambient")).sound());
        assertEquals(SoundIds.entity("cow", "death"),
                SoundMapper.map(id("entity.cow.death")).sound());
        assertEquals(SoundIds.material(dev.modvoxel.client.audio.synth.MaterialKind.STONE, "break"),
                SoundMapper.map(id("block.stone.break")).sound());
        assertEquals(SoundIds.material(dev.modvoxel.client.audio.synth.MaterialKind.CHEST, "open"),
                SoundMapper.map(id("block.chest.open")).sound());
        assertEquals(SoundIds.COMBAT_CROSSBOW_SHOOT, SoundMapper.map(id("item.crossbow.shoot")).sound());
        assertEquals(SoundIds.ITEM_BUCKET_LAVA, SoundMapper.map(id("item.bucket.fill_lava")).sound());
        assertEquals(SoundIds.PLAYER_DRINK, SoundMapper.map(id("item.honey_bottle.drink")).sound());
        assertEquals(SoundIds.PLAYER_ATTACK_CRIT, SoundMapper.map(id("entity.player.attack.crit")).sound());
        assertEquals(SoundIds.PLAYER_DEATH, SoundMapper.map(id("entity.player.death")).sound());
        assertEquals(SoundIds.WEATHER_RAIN, SoundMapper.map(id("weather.rain")).sound());
        assertTrue(SoundMapper.map(id("weather.rain")).looping());
        assertEquals(SoundIds.AMBIENT_CAVE, SoundMapper.map(id("ambient.cave")).sound());
        assertTrue(SoundMapper.map(id("ambient.cave")).looping());
        assertEquals(SoundIds.UI_CLICK, SoundMapper.map(id("ui.button.click")).sound());
        assertEquals(SoundIds.UI_OPEN, SoundMapper.map(id("ui.toast.in")).sound());
        assertTrue(SoundMapper.map(id("music_disc.pigstep")).sound().path().startsWith("music/jukebox_"));
        assertTrue(SoundMapper.map(id("music_disc.pigstep")).looping());
        assertEquals(SoundIds.MUSIC_MENU, SoundMapper.map(id("music.menu")).sound());
        assertEquals(SoundIds.MUSIC_OVERWORLD_DAY, SoundMapper.map(id("music.overworld.forest")).sound());
        assertEquals(SoundIds.EVENT_HORN, SoundMapper.map(id("event.raid.horn")).sound());
        assertEquals(SoundIds.COMBAT_THORNS, SoundMapper.map(id("enchant.thorns.hit")).sound());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(BASE_NAMESPACE, path);
    }
}
