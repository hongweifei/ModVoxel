package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.PcmBuffer;
import dev.modvoxel.api.sound.SoundGenerationContext;
import dev.modvoxel.api.sound.SoundRegistry;
import dev.modvoxel.api.sound.SoundSource;
import dev.modvoxel.client.audio.synth.MaterialKind;
import dev.modvoxel.client.audio.synth.ProceduralSoundLibrary;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProceduralSynthesisTest {

    @Test
    void builtInMaterialAndUiSoundsAreDeterministicAudibleAndDistinct() {
        builtInSoundsAreDeterministicAudibleAndDistinct();
        materialSoundsAreDistinctAcrossMaterials();
        seedChangesVariationDeterministically();
        uiAndMusicAndAmbientSoundsExistAndDiffer();
    }

    @Test
    void classificationBankOverridesAndWaveformQuality() {
        materialClassificationUsesKeywordsAndLiquidFlag();
        soundBankHonoursModAssetsGeneratorsAndBuiltinOverrides();
        stereoAndClickFreeAtBothCommonSampleRates();
    }

    private void builtInSoundsAreDeterministicAudibleAndDistinct() {
        List<ResourceLocation> ids = ProceduralSoundLibrary.builtinIds();
        assertTrue(ids.size() >= 60, "expected full built-in library");
        Set<String> signatures = new HashSet<>();
        for (ResourceLocation id : ids) {
            PcmBuffer first = ProceduralSoundLibrary.generateOrGeneric(id, 22_050, 0L);
            PcmBuffer second = ProceduralSoundLibrary.generateOrGeneric(id, 22_050, 0L);
            assertTrue(first.contentEquals(second), "non-deterministic synthesis for " + id);
            assertTrue(first.length() > 100, "too short: " + id);
            float peak = first.peakAbs();
            assertTrue(peak > 0.05f && peak <= 1.0f, "peak out of range for " + id + ": " + peak);
            assertTrue(first.rms() > 0.004f, "silent output for " + id);
            assertTrue(allFinite(first.toArray()), "non-finite samples in " + id);
            if (first.isStereo()) {
                assertTrue(allFinite(first.toRightArray()), "non-finite right samples in " + id);
            }
            signatures.add(signature(first));
        }
        assertTrue(signatures.size() >= ids.size() * 19 / 20,
                "expected distinct built-in sounds, got " + signatures.size() + "/" + ids.size());
    }

    private void materialSoundsAreDistinctAcrossMaterials() {
        Set<String> fingerprints = new HashSet<>();
        for (MaterialKind material : MaterialKind.values()) {
            for (String action : new String[] {"break", "place", "step", "hit", "fall", "land"}) {
                PcmBuffer buffer = ProceduralSoundLibrary.generateOrGeneric(material.soundId(action), 22_050, 0L);
                assertTrue(buffer.length() > 100);
                assertTrue(buffer.peakAbs() > 0.05f);
                assertTrue(buffer.rms() > 0.004f, "silent " + material + "/" + action);
                assertTrue(buffer.peakAbs() <= 0.94f, "unlimited peak " + material + "/" + action);
                fingerprints.add(signature(buffer));
            }
        }
        assertEquals(MaterialKind.values().length * 6, fingerprints.size());
    }

    private void seedChangesVariationDeterministically() {
        ResourceLocation id = MaterialKind.STONE.soundId("break");
        PcmBuffer a = ProceduralSoundLibrary.generateOrGeneric(id, 22_050, 11L);
        PcmBuffer b = ProceduralSoundLibrary.generateOrGeneric(id, 22_050, 11L);
        PcmBuffer c = ProceduralSoundLibrary.generateOrGeneric(id, 22_050, 12L);
        assertTrue(a.contentEquals(b));
        assertFalse(a.contentEquals(c));
    }

    private void materialClassificationUsesKeywordsAndLiquidFlag() {
        assertEquals(MaterialKind.DEEPSLATE, MaterialKind.classify("deepslate_bricks", false));
        assertEquals(MaterialKind.OAK, MaterialKind.classify("oak_planks", false));
        assertEquals(MaterialKind.GRASS, MaterialKind.classify("grass_block", false));
        assertEquals(MaterialKind.SAND, MaterialKind.classify("red_sand", false));
        assertEquals(MaterialKind.GLASS, MaterialKind.classify("glass_pane", false));
        assertEquals(MaterialKind.COPPER, MaterialKind.classify("copper_block", false));
        assertEquals(MaterialKind.WOOL, MaterialKind.classify("blue_wool", false));
        assertEquals(MaterialKind.WATER, MaterialKind.classify("water", true));
        assertEquals(MaterialKind.LAVA, MaterialKind.classify("lava", true));
        assertEquals(MaterialKind.SNOW, MaterialKind.classify("snow_block", false));
        assertEquals(MaterialKind.WATER, MaterialKind.classify("custom_liquid", true));
        assertEquals(MaterialKind.STONE, MaterialKind.classify("mystery", false));
    }

    private void soundBankHonoursModAssetsGeneratorsAndBuiltinOverrides() {
        SoundRegistry registry = new SoundRegistry();
        ResourceLocation custom = ResourceLocation.of("samplemod", "custom");
        PcmBuffer asset = new PcmBuffer(22_050, new float[] {0.25f, -0.25f, 0.5f, -0.5f});
        registry.registerAsset(custom, asset);
        SoundBank bank = new SoundBank(registry);
        assertSame(asset, bank.resolve(custom, 22_050, 0L));

        SoundGenerationContext[] observed = new SoundGenerationContext[1];
        ResourceLocation procedural = ResourceLocation.of("samplemod", "generated");
        registry.register(procedural, context -> {
            observed[0] = context;
            return new PcmBuffer(context.sampleRate(), new float[] {context.seed() * 0.01f});
        });
        PcmBuffer generated = bank.resolve(procedural, 16_000, 7L);
        assertEquals(16_000, observed[0].sampleRate());
        assertEquals(procedural, observed[0].id());
        assertEquals(7L, observed[0].seed());
        assertEquals(0.07f, generated.sample(0), 1.0e-6f);

        // 内置 ID 被模组资产覆盖。
        registry.overrideAsset(SoundIds.UI_CLICK, asset);
        assertSame(asset, bank.resolve(SoundIds.UI_CLICK, 22_050, 0L));
        // 未覆盖的内置仍会合成。
        PcmBuffer pickup = bank.resolve(SoundIds.PLAYER_PICKUP, 22_050, 0L);
        assertTrue(pickup.length() > 100);

        // 除非明确覆盖，否则重复注册将被拒绝。
        assertThrows(IllegalStateException.class,
                () -> registry.register(custom, SoundSource.silence()));
        registry.override(custom, SoundSource.of(asset));
        assertTrue(registry.ids().contains(custom));

        // 未知的 ID 仍然会获得确定性的通用提示。
        PcmBuffer unknown = bank.resolve(ResourceLocation.of("samplemod", "unknown_thing"), 22_050, 0L);
        assertTrue(unknown.length() > 100);
        assertTrue(unknown.peakAbs() > 0.05f);
        assertTrue(unknown.contentEquals(bank.resolve(ResourceLocation.of("samplemod", "unknown_thing"), 22_050, 0L)));
    }

    private void uiAndMusicAndAmbientSoundsExistAndDiffer() {
        PcmBuffer hover = ProceduralSoundLibrary.generateOrGeneric(SoundIds.UI_HOVER, 22_050, 0L);
        PcmBuffer click = ProceduralSoundLibrary.generateOrGeneric(SoundIds.UI_CLICK, 22_050, 0L);
        PcmBuffer confirm = ProceduralSoundLibrary.generateOrGeneric(SoundIds.UI_CONFIRM, 22_050, 0L);
        assertFalse(hover.contentEquals(click));
        assertFalse(click.contentEquals(confirm));
        PcmBuffer wind = ProceduralSoundLibrary.generateOrGeneric(SoundIds.AMBIENT_WIND, 22_050, 0L);
        PcmBuffer water = ProceduralSoundLibrary.generateOrGeneric(SoundIds.AMBIENT_WATER, 22_050, 0L);
        PcmBuffer music = ProceduralSoundLibrary.generateOrGeneric(SoundIds.MUSIC_OVERWORLD_DAY, 22_050, 0L);
        assertTrue(wind.durationSeconds() >= 2.0);
        assertTrue(water.durationSeconds() >= 2.0);
        assertTrue(music.durationSeconds() >= 6.0);
        assertFalse(wind.contentEquals(water));
        assertTrue(wind.isStereo() && water.isStereo() && music.isStereo());
        assertTrue(music.peakAbs() <= 0.94f);
    }

    private void stereoAndClickFreeAtBothCommonSampleRates() {
        for (int rate : new int[] {44_100, 48_000}) {
            for (ResourceLocation id : List.of(
                    MaterialKind.STONE.soundId("break"),
                    MaterialKind.METAL.soundId("hit"),
                    MaterialKind.CHEST.soundId("open"),
                    SoundIds.COMBAT_EXPLOSION,
                    SoundIds.UI_CONFIRM,
                    SoundIds.AMBIENT_WATER,
                    SoundIds.MUSIC_OVERWORLD_DAY)) {
                PcmBuffer buffer = ProceduralSoundLibrary.generateOrGeneric(id, rate, 0L);
                assertTrue(buffer.peakAbs() <= 0.94f, "peak ceiling violated for " + id);
                assertTrue(buffer.rms() > 0.005f, "too quiet: " + id);
                assertTrue(Math.abs(buffer.sample(0)) < 0.01f, "click-in on " + id);
                assertTrue(Math.abs(buffer.sample(buffer.length() - 1)) < 0.01f, "click-out on " + id);
                assertTrue(Math.abs(buffer.rightSample(0)) < 0.01f);
                assertTrue(Math.abs(buffer.rightSample(buffer.length() - 1)) < 0.01f);
                if (!id.equals(SoundIds.UI_CONFIRM)) {
                    assertTrue(buffer.isStereo(), "expected stereo: " + id);
                }
            }
        }
    }

    private static boolean allFinite(float[] values) {
        for (float value : values) {
            if (!Float.isFinite(value)) {
                return false;
            }
        }
        return true;
    }

    private static String signature(PcmBuffer buffer) {
        int leftHash = java.util.Arrays.hashCode(buffer.toArray());
        int rightHash = buffer.isStereo() ? java.util.Arrays.hashCode(buffer.toRightArray()) : 0;
        return buffer.length() + ":" + buffer.channels() + ":" + leftHash + ":" + rightHash;
    }
}
