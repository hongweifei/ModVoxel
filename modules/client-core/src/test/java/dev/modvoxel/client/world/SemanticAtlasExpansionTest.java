package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.render.texture.AtlasSprite;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SemanticAtlasExpansionTest {

    private static final String[] DYE_COLORS = {
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
    };

    private static ResourceLocation id(String path) {
        return ResourceLocation.of("test", path);
    }

    private static int red(int rgb) {
        return (rgb >>> 16) & 0xFF;
    }

    private static int green(int rgb) {
        return (rgb >>> 8) & 0xFF;
    }

    private static int blue(int rgb) {
        return rgb & 0xFF;
    }

    private static double brightness(int rgb) {
        return (red(rgb) + green(rgb) + blue(rgb)) / 3.0;
    }

    private static byte[] tile(ProceduralAtlas atlas, ResourceLocation blockId) {
        AtlasSprite sprite = atlas.spriteForBlock(blockId);
        byte[] pixels = atlas.textureData().pixels();
        int originX = Math.round(sprite.u0() * atlas.width());
        int originY = Math.round(sprite.v0() * atlas.height());
        byte[] out = new byte[16 * 16 * 4];
        for (int y = 0; y < 16; y++) {
            System.arraycopy(pixels, ((originY + y) * atlas.width() + originX) * 4,
                    out, y * 16 * 4, 16 * 4);
        }
        return out;
    }

    private static int transparentPixels(byte[] tile) {
        int count = 0;
        for (int index = 3; index < tile.length; index += 4) {
            if ((tile[index] & 0xFF) < 250) {
                count++;
            }
        }
        return count;
    }

    @Test
    void dyeCopperWoodStoneAndCropPalettesAreDeterministicAndDistinct() {
        allSixteenDyeFamiliesAreDeterministicAndDistinct();
        copperOxidationWoodsAndStoneFamiliesAreSemanticallyDistinct();
        cropsHaveStageVariantsAndFlowersFoliageAndFurnitureUseAlphaPatterns();
    }

    private void allSixteenDyeFamiliesAreDeterministicAndDistinct() {
        List<ResourceLocation> ids = new ArrayList<>();
        for (String color : DYE_COLORS) {
            ids.add(id(color + "_wool"));
        }
        ProceduralAtlas atlas = ProceduralAtlas.generate(ids);
        Set<Integer> averages = new HashSet<>();
        for (String color : DYE_COLORS) {
            int average = atlas.averageColor(id(color + "_wool"));
            assertTrue(averages.add(average), "duplicate average color for " + color);
        }
        assertTrue(brightness(atlas.averageColor(id("white_wool"))) > 190);
        assertTrue(brightness(atlas.averageColor(id("black_wool"))) < 80);
        assertTrue(red(atlas.averageColor(id("red_wool"))) > blue(atlas.averageColor(id("red_wool"))) + 50);
        assertTrue(blue(atlas.averageColor(id("blue_wool"))) > red(atlas.averageColor(id("blue_wool"))) + 30);
        assertTrue(green(atlas.averageColor(id("green_wool"))) > red(atlas.averageColor(id("green_wool"))) + 15);
        assertTrue(red(atlas.averageColor(id("yellow_wool"))) > 180
                && green(atlas.averageColor(id("yellow_wool"))) > 160
                && blue(atlas.averageColor(id("yellow_wool"))) < 130);
        assertTrue(red(atlas.averageColor(id("orange_wool"))) > green(atlas.averageColor(id("orange_wool"))) + 35);
        assertTrue(blue(atlas.averageColor(id("light_blue_wool"))) > red(atlas.averageColor(id("light_blue_wool"))));
        assertTrue(green(atlas.averageColor(id("lime_wool"))) > blue(atlas.averageColor(id("lime_wool"))) + 40);
        assertTrue(red(atlas.averageColor(id("pink_wool"))) > green(atlas.averageColor(id("pink_wool"))));
        assertTrue(blue(atlas.averageColor(id("cyan_wool"))) > red(atlas.averageColor(id("cyan_wool"))));
        assertTrue(blue(atlas.averageColor(id("purple_wool"))) > green(atlas.averageColor(id("purple_wool"))));
        assertTrue(red(atlas.averageColor(id("brown_wool"))) > blue(atlas.averageColor(id("brown_wool"))));
        assertTrue(brightness(atlas.averageColor(id("light_gray_wool")))
                > brightness(atlas.averageColor(id("gray_wool"))) + 25);

        ProceduralAtlas repeated = ProceduralAtlas.generate(ids);
        assertArrayEquals(atlas.textureData().pixels(), repeated.textureData().pixels());
    }

    private void copperOxidationWoodsAndStoneFamiliesAreSemanticallyDistinct() {
        List<ResourceLocation> ids = List.of(
                id("copper_block"), id("exposed_copper"), id("weathered_copper"),
                id("oxidized_copper"), id("waxed_oxidized_copper"),
                id("oak_log"), id("spruce_log"), id("birch_log"), id("cherry_log"), id("dark_oak_log"),
                id("oak_planks"), id("spruce_planks"), id("birch_planks"), id("dark_oak_planks"),
                id("cherry_leaves"), id("oak_leaves"),
                id("stone"), id("tuff"), id("blackstone"), id("basalt"), id("calcite"), id("deepslate"),
                id("red_sand"), id("red_sandstone"), id("redstone_ore"));
        ProceduralAtlas atlas = ProceduralAtlas.generate(ids);
        Set<Integer> averages = new HashSet<>();
        for (ResourceLocation id : ids) {
            assertTrue(averages.add(atlas.averageColor(id)), "expected distinct tile for " + id);
        }

        int copper = atlas.averageColor(id("copper_block"));
        int exposed = atlas.averageColor(id("exposed_copper"));
        int weathered = atlas.averageColor(id("weathered_copper"));
        int oxidized = atlas.averageColor(id("oxidized_copper"));
        int waxed = atlas.averageColor(id("waxed_oxidized_copper"));
        assertTrue(red(copper) > green(copper) + 30);
        assertTrue(green(exposed) > blue(exposed) + 20);
        assertTrue(green(weathered) > red(weathered) + 10);
        assertTrue(green(oxidized) > red(oxidized) + 30);
        assertNotEquals(oxidized, waxed);

        assertTrue(brightness(atlas.averageColor(id("birch_log")))
                > brightness(atlas.averageColor(id("dark_oak_log"))) + 60);
        assertTrue(brightness(atlas.averageColor(id("birch_planks")))
                > brightness(atlas.averageColor(id("dark_oak_planks"))) + 50);
        int cherryLeaves = atlas.averageColor(id("cherry_leaves"));
        assertTrue(red(cherryLeaves) > green(cherryLeaves) + 20, "cherry leaves should be pink");
        assertTrue(green(atlas.averageColor(id("oak_leaves"))) > red(atlas.averageColor(id("oak_leaves"))));

        int stone = atlas.averageColor(id("stone"));
        assertTrue(brightness(atlas.averageColor(id("blackstone"))) < brightness(stone) - 60);
        assertTrue(brightness(atlas.averageColor(id("basalt"))) < brightness(stone) - 40);
        assertTrue(brightness(atlas.averageColor(id("calcite"))) > 180);
        assertTrue(brightness(atlas.averageColor(id("deepslate"))) < brightness(stone) - 25);
        // red_sand 仍属于沙族，不会被重新着色为染料方块。
        assertTrue(red(atlas.averageColor(id("red_sand"))) > 170
                && green(atlas.averageColor(id("red_sand"))) > 140);
        // redstone_ore 保留其矿石斑点，不采用通用红色染料调色板。
        assertTrue(red(atlas.averageColor(id("redstone_ore"))) > blue(atlas.averageColor(id("redstone_ore"))));
    }

    private void cropsHaveStageVariantsAndFlowersFoliageAndFurnitureUseAlphaPatterns() {
        GameRegistry registry = new GameRegistry();
        Block air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        Block crop = new Block(BlockSettings.builder().fullCube(false).opaque(false)
                .property(BlockProperty.integer("age", 0, 7, 0)).build());
        Block flower = new Block(BlockSettings.builder().fullCube(false).opaque(false).build());
        Block lantern = new Block(BlockSettings.builder().fullCube(false).opaque(false).lightEmission(12).build());
        Block pane = new Block(BlockSettings.builder().fullCube(false).opaque(false).build());
        Block bed = new Block(BlockSettings.builder().fullCube(false).opaque(false).build());
        Block banner = new Block(BlockSettings.builder().fullCube(false).opaque(false).build());
        registry.register(Registries.BLOCK, id("air"), air);
        registry.register(Registries.BLOCK, id("wheat_crop"), crop);
        registry.register(Registries.BLOCK, id("poppy"),
                new Block(BlockSettings.builder().fullCube(false).opaque(false).build()));
        registry.register(Registries.BLOCK, id("cornflower"),
                new Block(BlockSettings.builder().fullCube(false).opaque(false).build()));
        registry.register(Registries.BLOCK, id("dandelion"),
                new Block(BlockSettings.builder().fullCube(false).opaque(false).build()));
        registry.register(Registries.BLOCK, id("allium"),
                new Block(BlockSettings.builder().fullCube(false).opaque(false).build()));
        registry.register(Registries.BLOCK, id("lantern"), lantern);
        registry.register(Registries.BLOCK, id("glass_pane"), pane);
        registry.register(Registries.BLOCK, id("red_bed"), bed);
        registry.register(Registries.BLOCK, id("red_banner"), banner);
        ProceduralAtlas atlas = ProceduralAtlas.generate(registry.registry(Registries.BLOCK));

        byte[] base = tile(atlas, id("wheat_crop"));
        assertTrue(transparentPixels(base) > 150);
        byte[] previous = base;
        for (int stage = 1; stage <= 3; stage++) {
            AtlasSprite sprite = atlas.sprite(ProceduralAtlas.variantSpriteId(id("wheat_crop"), "stage" + stage));
            assertTrue(sprite.v1() > sprite.v0());
            byte[] stageTile = tile(atlas, id("wheat_crop"));
            // 通过其精灵矩形读取变体图块字节。
            byte[] variantTile = spriteTile(atlas, sprite);
            assertFalse(java.util.Arrays.equals(previous, variantTile));
            previous = variantTile;
            assertTrue(stageTile.length == variantTile.length);
        }

        int poppy = atlas.averageSpriteColor(ProceduralAtlas.spriteId(id("poppy")));
        int cornflower = atlas.averageSpriteColor(ProceduralAtlas.spriteId(id("cornflower")));
        int dandelion = atlas.averageSpriteColor(ProceduralAtlas.spriteId(id("dandelion")));
        int allium = atlas.averageSpriteColor(ProceduralAtlas.spriteId(id("allium")));
        Set<Integer> flowers = Set.of(poppy, cornflower, dandelion, allium);
        assertEquals(4, flowers.size());
        assertTrue(red(poppy) > blue(poppy) + 30);
        assertTrue(blue(cornflower) > red(cornflower) + 10);
        assertTrue(red(dandelion) > blue(dandelion) + 40);

        byte[] lanternTile = tile(atlas, id("lantern"));
        assertTrue(transparentPixels(lanternTile) > 50);
        boolean warm = false;
        for (int index = 0; index < lanternTile.length; index += 4) {
            int r = lanternTile[index] & 0xFF;
            int g = lanternTile[index + 1] & 0xFF;
            int b = lanternTile[index + 2] & 0xFF;
            int alpha = lanternTile[index + 3] & 0xFF;
            if (alpha > 200 && r > 200 && g > 140 && b < 160) {
                warm = true;
                break;
            }
        }
        assertTrue(warm, "lantern should contain warm glowing pixels");
        assertTrue(transparentPixels(tile(atlas, id("glass_pane"))) > 100);
        assertNotEquals(atlas.averageColor(id("red_bed")), atlas.averageColor(id("red_banner")));
        assertTrue(red(atlas.averageColor(id("red_bed"))) > blue(atlas.averageColor(id("red_bed"))));
    }

    private static byte[] spriteTile(ProceduralAtlas atlas, AtlasSprite sprite) {
        byte[] pixels = atlas.textureData().pixels();
        int originX = Math.round(sprite.u0() * atlas.width());
        int originY = Math.round(sprite.v0() * atlas.height());
        byte[] out = new byte[16 * 16 * 4];
        for (int y = 0; y < 16; y++) {
            System.arraycopy(pixels, ((originY + y) * atlas.width() + originX) * 4,
                    out, y * 16 * 4, 16 * 4);
        }
        return out;
    }

    @Test
    void crackOverlaysExistInBlockOnlyAndFullAtlases() {
        List<ResourceLocation> blocks = List.of(
                id("stone"), id("red_wool"), id("oak_door"), id("wheat_crop"), id("lantern"));
        ProceduralAtlas blocksOnly = ProceduralAtlas.generate(blocks);
        ProceduralAtlas full = ProceduralAtlas.generate(blocks,
                List.of(id("frostbite")), List.of(id("stone")));
        for (int stage = 1; stage <= ProceduralAtlas.CRACK_STAGES; stage++) {
            assertTrue(blocksOnly.findSprite(ProceduralAtlas.crackSpriteId(stage)).isPresent());
            assertTrue(full.findSprite(ProceduralAtlas.crackSpriteId(stage)).isPresent());
            assertTrue(transparentPixels(spriteTile(full, full.spriteForCrack(stage))) > 150);
        }
    }
}
