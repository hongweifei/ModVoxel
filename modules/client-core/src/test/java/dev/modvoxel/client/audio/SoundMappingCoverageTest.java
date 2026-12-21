package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.SoundEvent;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.client.BundledModsFixture;
import dev.modvoxel.client.audio.synth.ProceduralSoundLibrary;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundMappingCoverageTest {

    // 声音事件仍由核心模组注册在 modvoxel.base 命名空间。
    private static final String SOUND_NAMESPACE = "modvoxel.base";

    @Test
    void registeredSoundEventsMapToAudibleSynthCuesAndSemanticParity() {
        allRegisteredSoundEventsMapToRecognizedAudibleSynthIds();
        dedicatedParityMappingsAreSemantic();
    }

    private void allRegisteredSoundEventsMapToRecognizedAudibleSynthIds() {
        try (BundledModsFixture fixture = BundledModsFixture.open("soundmap-", 0L)) {
            Registry<SoundEvent> sounds = fixture.runtime().registries().registry(Registries.SOUND_EVENT);
            Set<ResourceLocation> synthIds = new HashSet<>();
            for (ResourceLocation eventId : sounds.locations()) {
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
        return ResourceLocation.of(SOUND_NAMESPACE, path);
    }
}
