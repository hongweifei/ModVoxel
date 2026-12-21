package dev.modvoxel.client.audio.data;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.client.audio.SoundIds;
import dev.modvoxel.client.audio.synth.MaterialKind;
import dev.modvoxel.client.audio.synth.ProceduralSoundLibrary;
import dev.modvoxel.client.audio.synth.SoundArchetype;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AudioResourceTest {

    @Test
    void resourceModelsLoadOnceAndExposeImmutableData() {
        assertSame(SoundRoutingData.get(), SoundRoutingData.get());
        assertSame(TrackData.get(), TrackData.get());
        assertSame(MaterialData.get(), MaterialData.get());
        assertSame(ArchetypeData.get(), ArchetypeData.get());
        assertSame(CatalogData.get(), CatalogData.get());
        assertSame(PresetData.get("ui"), PresetData.get("ui"));
        assertSame(PresetData.get("item"), PresetData.get("item"));
        assertSame(PresetData.get("combat"), PresetData.get("combat"));
        assertSame(PresetData.get("player"), PresetData.get("player"));
        assertSame(PresetData.get("event"), PresetData.get("event"));
        assertSame(PresetData.get("weather"), PresetData.get("weather"));

        assertThrows(UnsupportedOperationException.class,
                () -> TrackData.get().musicTracks().clear());
        assertThrows(UnsupportedOperationException.class,
                () -> MaterialData.get().profiles().clear());
        assertThrows(UnsupportedOperationException.class,
                () -> ArchetypeData.get().voices().clear());
        assertThrows(UnsupportedOperationException.class,
                () -> PresetData.get("ui").recipes().clear());
        assertThrows(UnsupportedOperationException.class,
                () -> SoundRoutingData.get().dispatch().handlers().clear());
    }

    @Test
    void resourceDataDrivesMappingsTracksMaterialsArchetypesAndCatalog() {
        assertEquals(0.3f, TrackData.get().musicNightDaylightThreshold(), 1.0e-6f);
        assertEquals(SoundIds.AMBIENT_WIND, TrackData.get().ambientBed("wind").sound());
        assertEquals("modvoxel:music/overworld_day", TrackData.get().musicBed("day").sound().toString());
        assertEquals(-1, TrackData.get().ambientBed("wind").priority());
        assertEquals(10, TrackData.get().musicBed("day").priority());
        assertInstanceOf(TrackData.ComposeTrack.class, TrackData.get().musicTrack("jukebox_1"));
        assertInstanceOf(TrackData.DeepfreezeTrack.class, TrackData.get().musicTrack("deepfreeze"));
        assertInstanceOf(TrackData.UnderwaterTrack.class, TrackData.get().musicTrack("underwater"));
        assertEquals("wind_like", TrackData.get().ambientLoop("wind").type());

        MaterialData.Profile stone = MaterialData.get().profile(MaterialKind.STONE);
        assertEquals(176.0, stone.modalFreqs()[0], 1.0e-9);
        assertEquals(0.5, stone.modalGains()[0], 1.0e-9);
        double[] frequencies = stone.modalFreqs();
        frequencies[0] = -1.0;
        assertEquals(176.0, MaterialData.get().profile(MaterialKind.STONE).modalFreqs()[0], 1.0e-9);
        assertFalse(MaterialData.get().interactiveMaterials().contains(MaterialKind.STONE));
        assertTrue(MaterialData.get().interactiveMaterials().contains(MaterialKind.CHEST));
        assertEquals(MaterialKind.DEEPSLATE, MaterialKind.classify("deepslate_bricks", false));
        assertEquals(MaterialKind.WATER, MaterialKind.classify("mystery", true));

        assertEquals(96.0, ArchetypeData.get().voice(SoundArchetype.HUMANOID_ZOMBIE).pitch(), 1.0e-9);
        assertEquals(0.6, ArchetypeData.get().voice(SoundArchetype.PIG).gain(), 1.0e-9);
        assertTrue(ArchetypeData.get().movement().heavyArchetypes().contains(SoundArchetype.GOLEM));
        assertTrue(ArchetypeData.get().movement().lightArchetypes().contains(SoundArchetype.PARROT));
        assertEquals(SoundArchetype.CREEPER, SoundArchetype.classify("baby_creeper"));
        assertEquals(SoundArchetype.GENERIC, SoundArchetype.classify("unknown_blob"));

        List<ResourceLocation> builtins = ProceduralSoundLibrary.builtinIds();
        assertTrue(builtins.size() > 500);
        assertTrue(builtins.contains(SoundIds.UI_CLICK));
        assertTrue(builtins.contains(SoundIds.entity(SoundArchetype.SULFUR_CUBE, "attack")));
        assertEquals(SoundRoutingData.get().gameplay().uiPlayback().get("PRESS").sound(), SoundIds.UI_CLICK);
    }

    @Test
    void presetSelectionAndDelegationFollowResourceRoutes() {
        PresetData ui = PresetData.get("ui");
        assertEquals(ui.recipe("open"), ui.select("ui.toast.in"));
        assertEquals(ui.recipe("click"), ui.select("unknown.button"));
        assertEquals(ui.recipe("toggle_off"), ui.select("toggle_off"));

        PresetData item = PresetData.get("item");
        assertEquals(item.recipe("bucket_lava"), item.select("bucket.fill_lava"));
        assertEquals(item.recipe("equip_metal"), item.select("armor/equip_copper"));
        assertInstanceOf(PresetData.DelegateRecipe.class, item.recipe("page_turn"));

        PresetData combat = PresetData.get("combat");
        assertInstanceOf(PresetData.DelegateRecipe.class, combat.recipe("armor_equip"));
        assertEquals(combat.recipe("swing"), combat.recipe("sword_swing"));

        PresetData player = PresetData.get("player");
        assertEquals(player.recipe("attack_sweep"), player.select("attack.sweep"));
        assertEquals(player.recipe("splash"), player.select("splash_high"));
        assertEquals(player.recipe("hurt_drown"), player.select("player.drown"));

        PresetData event = PresetData.get("event");
        assertInstanceOf(PresetData.OpsRecipe.class, event.select("raid.horn"));
        PresetData weather = PresetData.get("weather");
        assertInstanceOf(PresetData.OpsRecipe.class, weather.select("lightning"));
        assertInstanceOf(PresetData.OpsRecipe.class, weather.select("thunder"));
    }

    @Test
    void strictParsersRejectUnknownMissingDuplicateAndInvalidValues() {
        String mappingText = resource(SoundRoutingData.RESOURCE_ID);
        assertResourceFailure(() -> SoundRoutingData.parseText(injectRootField(mappingText, "\"unknownRoot\": true")),
                "unknown field 'unknownRoot'");

        String trackText = resource(TrackData.RESOURCE_ID);
        assertResourceFailure(() -> TrackData.parseText(injectRootField(trackText, "\"unknownRoot\": true")),
                "unknown field 'unknownRoot'");
        assertResourceFailure(() -> TrackData.parseText(trackText.replaceFirst(
                "\"musicNightDaylightThreshold\": 0.3", "\"musicNightDaylightThreshold\": 4.0")),
                "musicNightDaylightThreshold");

        String materialText = resource(MaterialData.RESOURCE_ID);
        assertResourceFailure(() -> MaterialData.parseText(injectRootField(materialText, "\"unknownRoot\": true")),
                "unknown field 'unknownRoot'");
        assertResourceFailure(() -> MaterialData.parseText(materialText.replaceFirst(
                "\"duration\": 0.32", "\"duration\": -1.0")), "duration");

        String archetypeText = resource(ArchetypeData.RESOURCE_ID);
        assertResourceFailure(() -> ArchetypeData.parseText(injectRootField(archetypeText, "\"unknownRoot\": true")),
                "unknown field 'unknownRoot'");
        assertResourceFailure(() -> ArchetypeData.parseText(archetypeText.replaceFirst(
                "\"pitch\": 96", "\"pitch\": 0")), "pitch");

        String catalogText = resource(CatalogData.RESOURCE_ID);
        assertResourceFailure(() -> CatalogData.parseText(injectRootField(catalogText, "\"unknownRoot\": true")),
                "unknown field 'unknownRoot'");

        String uiPresetId = "modvoxel:audio/synth/ui.json";
        String uiPresetText = resource(uiPresetId);
        assertResourceFailure(() -> PresetData.parseText(uiPresetId,
                injectRootField(uiPresetText, "\"unknownRoot\": true")), "unknown field 'unknownRoot'");
        assertResourceFailure(() -> PresetData.parseText(uiPresetId,
                uiPresetText.replaceFirst("\"defaultRecipe\": \"click\",", "")),
                "missing required field 'defaultRecipe'");
        assertResourceFailure(() -> PresetData.parseText(uiPresetId,
                uiPresetText.replaceFirst("\"defaultRecipe\": \"click\",",
                        "\"defaultRecipe\": \"click\", \"defaultRecipe\": \"click\",")),
                "duplicate object key 'defaultRecipe'");
        assertResourceFailure(() -> PresetData.parseText(uiPresetId,
                uiPresetText.replaceFirst("\"peakCeiling\": 0.6", "\"peakCeiling\": 2.5")),
                "peakCeiling");
        assertResourceFailure(() -> PresetData.parseText(uiPresetId,
                uiPresetText.replaceFirst("\"op\": \"modal\"", "\"op\": \"mystery\"")),
                "unknown operation 'mystery'");
        assertResourceFailure(() -> PresetData.parseText(uiPresetId, "{\"defaultRecipe\": \"click\","),
                "invalid JSON");
    }

    @Test
    void missingResourcesFailFastWithResourceException() {
        ResourceException missing = assertThrows(ResourceException.class,
                () -> AudioJson.read("modvoxel:audio/does-not-exist.json"));
        assertTrue(missing.getMessage().contains("classpath:modvoxel-core"));
        assertTrue(missing.getMessage().contains("Resource not found"));

        ResourceException invalidLocation = assertThrows(ResourceException.class,
                () -> AudioJson.read("not-a-location"));
        assertTrue(invalidLocation.getMessage().contains("Invalid resource location"));

        assertResourceFailure(() -> AudioJson.parse("modvoxel:audio/broken.json", "{invalid}"),
                "invalid JSON");

        assertResourceFailure(() -> PresetData.get("missing-family"), "Resource not found");
    }

    private static String resource(String resourceId) {
        return dev.modvoxel.client.resource.ClientResources.readUtf8(resourceId);
    }

    private static String injectRootField(String json, String field) {
        int open = json.indexOf('{');
        return json.substring(0, open + 1) + "\n  " + field + "," + json.substring(open + 1);
    }

    private static void assertResourceFailure(org.junit.jupiter.api.function.Executable executable,
            String messagePart) {
        ResourceException failure = assertThrows(ResourceException.class, executable);
        assertTrue(failure.getMessage().contains(messagePart),
                () -> "expected message containing '" + messagePart + "' but was: " + failure.getMessage());
    }
}
