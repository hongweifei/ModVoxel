package dev.modvoxel.client.ui.icon;

import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.client.resource.StrictJson;
import dev.modvoxel.client.ui.icon.block.BlockClassifier;
import dev.modvoxel.client.ui.icon.block.BlockPalette;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IconPaletteDataTest {

    @Test
    void paletteLookupsMatchResourceTablesAndClassifications() {
        StrictJson.JsonValue raw = StrictJson.load(IconPaletteData.RESOURCE);
        assertEquals(raw.field("dyeColors").array().get(0).field("color").color(),
                IconPixelOps.colorForName("light_blue_wool"));
        assertEquals(raw.field("coral").field("defaultColor").color(),
                BlockPalette.coralColor("unknown_coral"));
        assertEquals(raw.field("woodDefaults").field("log").color(),
                IconPixelOps.woodLogDefault());
        assertEquals(raw.field("woodDefaults").field("planks").color(),
                IconPixelOps.woodPlanksDefault());
        int[] defaultLeaves = colors(raw.field("leafPalettes").field("default"));
        assertArrayEquals(defaultLeaves, IconPixelOps.leafPalette("unknown_leaves"));
        assertEquals(raw.field("copper").field("defaultColor").color(),
                IconPixelOps.copperColor("copper_block"));
        assertEquals(raw.field("oreColors").field("defaultColor").color(),
                IconPixelOps.oreColor("unknown_ore"));
        assertEquals(raw.field("eggColors").field("defaultColor").color(),
                IconPixelOps.eggColor("unknown_egg"));
        assertEquals(raw.field("toolMaterials").field("fallbackColor").color(),
                IconPixelOps.toolMaterial("unknown_tool", null));
        assertEquals(raw.field("grassTints").field("grass").color(), IconPixelOps.grassTint("grass"));
        assertEquals(raw.field("bookshelfBooks").array().get(0).color(),
                IconPixelOps.bookshelfBooks()[0]);
        assertEquals(raw.field("dustColors").field("fallbackColor").color(),
                IconPixelOps.dustColor("unknown_dust", null));
        assertEquals(raw.field("bucketContents").field("emptyColor").color(),
                IconPixelOps.bucketEmptyColor());
        assertEquals(raw.field("bottleLiquids").field("emptyPath").string(),
                "glass_bottle");
        assertEquals(-1, IconPixelOps.bottleLiquidColor("glass_bottle"));
        assertEquals(raw.field("ingotOverrides").field("rules").array().get(0).field("color").color(),
                IconPixelOps.ingotMaterialOverride("netherite_ingot"));
        assertEquals(raw.field("rawOreColors").field("defaultColor").color(),
                IconPixelOps.rawOreColor("unknown_ore"));
    }

    @Test
    void blockRulesUseDataOrderAndClassificationTables() {
        int fallback = 0x123456;
        assertEquals(IconPixelOps.woodLogDefault(),
                BlockPalette.resolveBaseColor("oak_log", Set.of("oak", "log"), -1, -1, fallback));
        assertEquals(IconPixelOps.woodPlanksDefault(),
                BlockPalette.resolveBaseColor("oak_planks", Set.of("oak", "planks"), -1, -1, fallback));
        assertEquals(0xC94A3A,
                BlockPalette.resolveBaseColor("red_mushroom_block",
                        Set.of("red", "mushroom", "block"), -1, -1, fallback));
        assertEquals(0x4A9A6A,
                BlockPalette.resolveBaseColor("chain_command_block",
                        Set.of("chain", "command", "block"), -1, -1, fallback));
        assertEquals(0xB3261E,
                BlockPalette.resolveBaseColor("redstone_ore", Set.of("redstone", "ore"), -1, -1, fallback));
        assertEquals(0x7D8289,
                BlockPalette.resolveBaseColor("mossy_cobblestone",
                        Set.of("mossy", "cobblestone"), -1, -1, fallback));
        assertEquals(fallback,
                BlockPalette.resolveBaseColor("unknown_block", Set.of("unknown", "block"), -1, -1, fallback));

        assertTrue(BlockClassifier.isColorable("red_wool", Set.of("red", "wool")));
        assertFalse(BlockClassifier.isColorable("oak_log", Set.of("oak", "log")));
        assertTrue(IconPixelOps.isMineralBlock("copper_block"));
        assertFalse(IconPixelOps.isMineralBlock("copper_grate"));
        assertTrue(IconPixelOps.isLogPath("oak_log"));
        assertFalse(IconPixelOps.isLogPath("redstone"));
    }

    @Test
    void painterColorResourcesResolveEveryDeclaredColorAndSharedReference() {
        assertEquals(0xFFFFFF, IconPaletteData.color("shared.white"));
        assertEquals(IconPixelOps.colorForName("red_wool"), IconPaletteData.color("shared.crimson"));
        assertEquals(IconPixelOps.toolMaterial("amethyst_pickaxe", null),
                IconPaletteData.color("shared.amethyst"));
        assertEquals(0xC69A2E, IconPaletteData.color("block.BlockShapes.drawDoor.doorHandleGold"));
        assertEquals(0x8A6AB8, IconPaletteData.color("plant.BlockPlants.drawFlower.open"));

        StrictJson.JsonValue shared = StrictJson.load("modvoxel:ui/icon/shared-colors.json");
        shared.requireOnly("colors");
        for (var entry : shared.field("colors").object().entrySet()) {
            assertDoesNotThrow(() -> IconPaletteData.color("shared." + entry.getKey()),
                    "shared colour " + entry.getKey());
        }
        String[][] resources = {
                {"block-colors.json", "block"},
                {"plant-colors.json", "plant"},
                {"item-colors.json", "item"},
                {"food-colors.json", "food"},
                {"tool-colors.json", "tool"},
                {"object-colors.json", "object"},
                {"treasure-colors.json", "treasure"}
        };
        for (String[] resource : resources) {
            StrictJson.JsonValue root = StrictJson.load("modvoxel:ui/icon/" + resource[0]);
            root.requireOnly("palettes");
            for (var palette : root.field("palettes").object().entrySet()) {
                for (var color : palette.getValue().object().entrySet()) {
                    String key = resource[1] + "." + palette.getKey() + "." + color.getKey();
                    assertDoesNotThrow(() -> IconPaletteData.color(key), key);
                }
            }
        }
        assertThrows(IllegalArgumentException.class, () -> IconPaletteData.color("shared.unknown"));
        assertThrows(IllegalArgumentException.class,
                () -> IconPaletteData.color("block.BlockObjects.drawTorch.unknown"));
    }

    @Test
    void painterColorResourcesFailFastOnMissingMalformedOrUnknownFields() {
        assertThrows(ResourceException.class,
                () -> StrictJson.load("modvoxel:ui/icon/missing-colors.json"));
        StrictJson.JsonValue shared = StrictJson.load("modvoxel:ui/icon/shared-colors.json");
        assertThrows(IllegalStateException.class, () -> shared.requireOnly("palettes"));
        assertThrows(IllegalStateException.class, () -> shared.field("missing"));
        assertThrows(IllegalStateException.class,
                () -> StrictJson.parse("modvoxel:ui/icon/malformed.json",
                        "{\"palettes\":{\"x\":{\"a\":\"#FFFFFF\",\"a\":\"#000000\"}}}"));
        assertThrows(IllegalStateException.class,
                () -> StrictJson.parse("modvoxel:ui/icon/malformed.json", "{\"palettes\":"));
    }

    private static int[] colors(StrictJson.JsonValue array) {
        return array.array().stream().mapToInt(StrictJson.JsonValue::color).toArray();
    }
}
