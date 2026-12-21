package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.resource.StrictJson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SemanticPaletteResourceTest {

    private static ResourceLocation id(String path) {
        return ResourceLocation.of("test", path);
    }

    @Test
    void semanticColoursAndClassificationMatchPaletteResource() {
        StrictJson.JsonValue raw = StrictJson.load(SemanticPaletteData.RESOURCE);
        assertEquals(raw.field("baseColors").field("STONE").field("color").color(),
                SemanticTilePalette.baseMaterialColor(
                        SemanticTilePalette.Family.STONE, id("stone"), 0L));
        assertEquals(raw.field("dyes").array().get(0).field("color").color(),
                SemanticTilePalette.dyeColor("light_blue_wool"));
        assertEquals(raw.field("copper").field("oxidizedColor").color(),
                SemanticTilePalette.copperColor(id("oxidized_copper")));
        int[] defaultLeaves = raw.field("leafPalettes").field("default").array().stream()
                .mapToInt(StrictJson.JsonValue::color).toArray();
        assertArrayEquals(defaultLeaves, SemanticTilePalette.leafPalette(id("unknown_leaves")));
        assertEquals(raw.field("ore").field("defaultFleck").color(),
                SemanticTilePalette.oreFleckColor(id("unknown_ore")));

        assertEquals(SemanticTilePalette.Family.COLOR, SemanticTilePalette.classify(id("red_wool")));
        assertEquals(SemanticTilePalette.Family.STONE, SemanticTilePalette.classify(id("stone")));
        assertEquals(SemanticTilePalette.Family.TUFF, SemanticTilePalette.classify(id("tuff")));
        assertEquals(SemanticTilePalette.Family.ORE, SemanticTilePalette.classify(id("redstone_ore")));
        assertEquals(SemanticTilePalette.Family.SAND, SemanticTilePalette.classify(id("red_sand")));
    }
}
