package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.client.TestWorld;
import dev.modvoxel.render.texture.AtlasSprite;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureFilter;
import dev.modvoxel.render.texture.TextureFormat;
import dev.modvoxel.render.texture.TextureWrap;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProceduralAtlasTest {

    private static final List<ResourceLocation> BLOCK_IDS = List.of(
            ResourceLocation.of("modvoxel.stone", "stone"),
            ResourceLocation.of("modvoxel.earth", "dirt"),
            ResourceLocation.of("modvoxel.earth", "grass_block"),
            ResourceLocation.of("modvoxel.wood", "oak_log"),
            ResourceLocation.of("modvoxel.base", "water"),
            ResourceLocation.of("example", "ruby_block"),
            ResourceLocation.of("example", "crystal"));

    private static byte[] tileBytes(ProceduralAtlas atlas, ResourceLocation spriteId) {
        AtlasSprite sprite = atlas.sprite(spriteId);
        byte[] pixels = atlas.textureData().pixels();
        int originX = Math.round(sprite.u0() * atlas.width());
        int originY = Math.round(sprite.v0() * atlas.height());
        byte[] tile = new byte[ProceduralAtlas.TILE_SIZE * ProceduralAtlas.TILE_SIZE * 4];
        for (int y = 0; y < ProceduralAtlas.TILE_SIZE; y++) {
            int source = ((originY + y) * atlas.width() + originX) * 4;
            System.arraycopy(pixels, source, tile, y * ProceduralAtlas.TILE_SIZE * 4,
                    ProceduralAtlas.TILE_SIZE * 4);
        }
        return tile;
    }

    private static double brightness(int rgb) {
        return (((rgb >>> 16) & 0xFF) + ((rgb >>> 8) & 0xFF) + (rgb & 0xFF)) / 3.0;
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

    private static double tileBrightness(byte[] tile) {
        double total = 0.0;
        for (int index = 0; index < tile.length; index += 4) {
            total += ((tile[index] & 0xFF) + (tile[index + 1] & 0xFF) + (tile[index + 2] & 0xFF)) / 3.0;
        }
        return total / (tile.length / 4);
    }

    private static int alphaPixels(byte[] tile) {
        int count = 0;
        for (int index = 3; index < tile.length; index += 4) {
            if ((tile[index] & 0xFF) < 255) {
                count++;
            }
        }
        return count;
    }

    @Test
    void atlasGenerationIsDeterministicOrderedAndUsesExpectedTextures() {
        atlasGenerationIsDeterministicAcrossInputOrder();
        blockMainSpritesStayAPrefixWhenEntityAndItemSpritesAreAdded();
        eachBlockGetsDistinctProceduralTileAndSprite();
        atlasTextureDescriptorUsesNearestFilteringAndMipmaps();
    }

    @Test
    void semanticPalettesAndEntityItemSpritesDifferentiateContent() {
        semanticPalettesDifferentiateMaterialFamilies();
        brittleIceHasDistinctProgressivelyDarkerCrackVariants();
        entityAndItemSpritesUseSemanticContent();
    }

    @Test
    void blockVisualsMapEveryStateToSpriteAndOcclusion() {
        blockVisualsMapEveryBlockStateToSpriteAndOcclusionFlags();
    }

    private void atlasGenerationIsDeterministicAcrossInputOrder() {
        List<ResourceLocation> reversed = new ArrayList<>(BLOCK_IDS);
        Collections.reverse(reversed);
        ProceduralAtlas first = ProceduralAtlas.generate(BLOCK_IDS);
        ProceduralAtlas second = ProceduralAtlas.generate(reversed);

        assertEquals(first.width(), second.width());
        assertEquals(first.height(), second.height());
        assertEquals(first.columns(), second.columns());
        assertEquals(first.rows(), second.rows());
        assertArrayEquals(first.textureData().pixels(), second.textureData().pixels());
        assertEquals(first.spriteIds(), second.spriteIds());

        TextureData data = first.textureData();
        assertEquals(TextureFormat.RGBA8, data.format());
        assertEquals(first.width() * first.height() * 4, data.pixels().length);
        assertEquals(16, ProceduralAtlas.TILE_SIZE);
        assertEquals(128, first.width());
        assertEquals(64, first.height());
        assertEquals(8, first.columns());
        assertEquals(4, first.rows());
        // 草提供顶部/底部变体，原木提供顶部变体。
        assertEquals(BLOCK_IDS.size() + 3 + ProceduralAtlas.CRACK_STAGES
                + ProceduralAtlas.PARTICLE_SPRITE_NAMES.size() + ProceduralAtlas.LIQUID_FRAMES,
                first.spriteIds().size());
        List<ResourceLocation> sortedBlocks = new ArrayList<>(BLOCK_IDS);
        sortedBlocks.sort(ResourceLocation::compareTo);
        List<ResourceLocation> ordered = new ArrayList<>(first.spriteIds());
        for (int index = 0; index < sortedBlocks.size(); index++) {
            assertEquals(ProceduralAtlas.spriteId(sortedBlocks.get(index)), ordered.get(index));
        }
    }

    private void blockMainSpritesStayAPrefixWhenEntityAndItemSpritesAreAdded() {
        ProceduralAtlas blocksOnly = ProceduralAtlas.generate(BLOCK_IDS);
        ProceduralAtlas full = ProceduralAtlas.generate(
                BLOCK_IDS,
                List.of(ResourceLocation.of("example", "frostbite")),
                List.of(ResourceLocation.of("modvoxel.stone", "stone"),
                        ResourceLocation.of("example", "item_stone")));
        List<ResourceLocation> sortedBlocks = new ArrayList<>(BLOCK_IDS);
        sortedBlocks.sort(ResourceLocation::compareTo);
        List<ResourceLocation> fullOrder = new ArrayList<>(full.spriteIds());
        assertTrue(fullOrder.size() > blocksOnly.spriteIds().size());
        for (int index = 0; index < sortedBlocks.size(); index++) {
            ResourceLocation mainId = ProceduralAtlas.spriteId(sortedBlocks.get(index));
            assertEquals(mainId, fullOrder.get(index));
            AtlasSprite before = blocksOnly.sprite(mainId);
            AtlasSprite after = full.sprite(mainId);
            assertEquals(Math.round(before.u0() * blocksOnly.width()),
                    Math.round(after.u0() * full.width()));
            assertEquals(Math.round(before.v0() * blocksOnly.height()),
                    Math.round(after.v0() * full.height()));
            assertEquals(blocksOnly.averageColor(sortedBlocks.get(index)),
                    full.averageColor(sortedBlocks.get(index)));
        }
        assertTrue(full.findEntitySprite(ResourceLocation.of("example", "frostbite")).isPresent());
        assertTrue(full.findItemSprite(ResourceLocation.of("modvoxel.stone", "stone")).isPresent());
        assertTrue(full.findItemSprite(ResourceLocation.of("example", "item_stone")).isPresent());
        // 未知的方块 ids 继续使用确定性回退。
        ProceduralAtlas unknownA = ProceduralAtlas.generate(List.of(ResourceLocation.of("example", "mystery_block")));
        ProceduralAtlas unknownB = ProceduralAtlas.generate(List.of(ResourceLocation.of("example", "mystery_block")));
        ProceduralAtlas unknownC = ProceduralAtlas.generate(List.of(ResourceLocation.of("example", "other_mystery")));
        assertArrayEquals(unknownA.textureData().pixels(), unknownB.textureData().pixels());
        assertNotEquals(unknownA.averageColor(ResourceLocation.of("example", "mystery_block")),
                unknownC.averageColor(ResourceLocation.of("example", "other_mystery")));
    }

    private void semanticPalettesDifferentiateMaterialFamilies() {
        List<ResourceLocation> ids = List.of(
                ResourceLocation.of("test", "stone"),
                ResourceLocation.of("test", "deepslate"),
                ResourceLocation.of("test", "cobblestone"),
                ResourceLocation.of("test", "dirt"),
                ResourceLocation.of("test", "grass_block"),
                ResourceLocation.of("test", "sand"),
                ResourceLocation.of("test", "oak_log"),
                ResourceLocation.of("test", "oak_planks"),
                ResourceLocation.of("test", "oak_leaves"),
                ResourceLocation.of("test", "water"),
                ResourceLocation.of("test", "glass"),
                ResourceLocation.of("test", "ice"),
                ResourceLocation.of("test", "packed_ice"),
                ResourceLocation.of("test", "blue_ice"),
                ResourceLocation.of("test", "frosted_ice"),
                ResourceLocation.of("test", "brittle_ice"),
                ResourceLocation.of("test", "snow_block"),
                ResourceLocation.of("test", "calcite"),
                ResourceLocation.of("test", "polished_calcite"),
                ResourceLocation.of("test", "soulshale"),
                ResourceLocation.of("test", "glacial_ore"),
                ResourceLocation.of("test", "coal_ore"),
                ResourceLocation.of("test", "iron_ore"),
                ResourceLocation.of("test", "gold_ore"),
                ResourceLocation.of("test", "sulfur"),
                ResourceLocation.of("test", "torch"),
                ResourceLocation.of("test", "jukebox"),
                ResourceLocation.of("test", "disc_chest"),
                ResourceLocation.of("test", "iron_block"),
                ResourceLocation.of("test", "ice_crystal"),
                ResourceLocation.of("test", "amethyst_crystal"),
                ResourceLocation.of("test", "calcite_pillar"));
        ProceduralAtlas atlas = ProceduralAtlas.generate(ids);
        for (ResourceLocation id : ids) {
            assertNotNull(atlas.spriteForBlock(id));
        }
        int stone = atlas.averageColor(ResourceLocation.of("test", "stone"));
        int deepslate = atlas.averageColor(ResourceLocation.of("test", "deepslate"));
        int dirt = atlas.averageColor(ResourceLocation.of("test", "dirt"));
        int sand = atlas.averageColor(ResourceLocation.of("test", "sand"));
        int leaves = atlas.averageColor(ResourceLocation.of("test", "oak_leaves"));
        int water = atlas.averageColor(ResourceLocation.of("test", "water"));
        int packedIce = atlas.averageColor(ResourceLocation.of("test", "packed_ice"));
        int snow = atlas.averageColor(ResourceLocation.of("test", "snow_block"));
        int calcite = atlas.averageColor(ResourceLocation.of("test", "calcite"));
        int soulshale = atlas.averageColor(ResourceLocation.of("test", "soulshale"));
        int sulfur = atlas.averageColor(ResourceLocation.of("test", "sulfur"));
        int grassTop = atlas.averageSpriteColor(ProceduralAtlas.variantSpriteId(
                ResourceLocation.of("test", "grass_block"), "top"));
        int grassBottom = atlas.averageSpriteColor(ProceduralAtlas.variantSpriteId(
                ResourceLocation.of("test", "grass_block"), "bottom"));
        int logSide = atlas.averageColor(ResourceLocation.of("test", "oak_log"));
        int logTop = atlas.averageSpriteColor(ProceduralAtlas.variantSpriteId(
                ResourceLocation.of("test", "oak_log"), "top"));
        int pillarSide = atlas.averageColor(ResourceLocation.of("test", "calcite_pillar"));
        int pillarTop = atlas.averageSpriteColor(ProceduralAtlas.variantSpriteId(
                ResourceLocation.of("test", "calcite_pillar"), "top"));

        // 石材/深板岩为中性灰色；深板岩颜色更深。
        assertTrue(Math.abs(red(stone) - blue(stone)) < 30);
        assertTrue(brightness(deepslate) < brightness(stone) - 20);
        // 泥土/沙子是温暖的大地色调；草的顶部是绿色的，底部是泥土。
        assertTrue(red(dirt) > green(dirt) && green(dirt) > blue(dirt));
        assertTrue(red(sand) > 170 && green(sand) > 140 && blue(sand) < red(sand));
        assertTrue(green(grassTop) > red(grassTop) + 20 && green(grassTop) > blue(grassTop) + 20);
        assertTrue(red(grassBottom) > green(grassBottom) && green(grassBottom) > blue(grassBottom));
        assertNotEquals(grassTop, grassBottom);
        // 叶子和水有不同的色调系列。
        assertTrue(green(leaves) > red(leaves) + 15 && green(leaves) > blue(leaves) + 15);
        assertTrue(blue(water) > red(water) + 40 && blue(water) > green(water));
        // 冰/雪/方解石/灵魂页岩/硫磺。
        assertTrue(blue(packedIce) > red(packedIce) + 40 && green(packedIce) > red(packedIce) + 20);
        assertTrue(brightness(snow) > 210);
        assertTrue(brightness(calcite) > 180);
        assertTrue(brightness(soulshale) < 110);
        assertTrue(red(sulfur) > 170 && green(sulfur) > 150 && blue(sulfur) < 110);
        // 原木树皮与环以及柱侧与端部变体。
        assertNotEquals(logSide, logTop);
        assertNotEquals(pillarSide, pillarTop);
        // 矿石斑点将冰川与煤/铁/金区分开来。
        int glacial = atlas.averageColor(ResourceLocation.of("test", "glacial_ore"));
        int coal = atlas.averageColor(ResourceLocation.of("test", "coal_ore"));
        int iron = atlas.averageColor(ResourceLocation.of("test", "iron_ore"));
        int gold = atlas.averageColor(ResourceLocation.of("test", "gold_ore"));
        assertTrue(blue(glacial) > blue(coal) + 10);
        assertTrue(blue(glacial) > blue(iron));
        assertTrue(red(gold) > red(coal) + 10);
        assertNotEquals(stone, iron);
        // 玻璃和手电筒具有非透明像素；水是具有顶点 alpha 的不透明瓷砖。
        assertTrue(alphaPixels(tileBytes(atlas, ProceduralAtlas.spriteId(ResourceLocation.of("test", "glass")))) > 20);
        assertTrue(alphaPixels(tileBytes(atlas, ProceduralAtlas.spriteId(ResourceLocation.of("test", "torch")))) > 20);
    }

    private void brittleIceHasDistinctProgressivelyDarkerCrackVariants() {
        ResourceLocation brittle = ResourceLocation.of("test", "brittle_ice");
        ProceduralAtlas atlas = ProceduralAtlas.generate(List.of(brittle));
        int base = atlas.averageColor(brittle);
        byte[] previous = tileBytes(atlas, ProceduralAtlas.spriteId(brittle));
        double previousBrightness = tileBrightness(previous);
        for (int stage = 1; stage <= 3; stage++) {
            AtlasSprite sprite = atlas.sprite(ProceduralAtlas.variantSpriteId(brittle, "crack" + stage));
            assertNotNull(sprite);
            byte[] tile = tileBytes(atlas, sprite.id());
            assertFalse(Arrays.equals(previous, tile));
            double tileBrightness = tileBrightness(tile);
            assertTrue(tileBrightness < previousBrightness, "stage " + stage + " should darken with cracks");
            previous = tile;
            previousBrightness = tileBrightness;
        }
    }

    private void entityAndItemSpritesUseSemanticContent() {
        TestWorld world = TestWorld.create();
        ProceduralAtlas atlas = ProceduralAtlas.generate(
                world.registries.registry(Registries.BLOCK),
                world.registries.registry(Registries.ENTITY_TYPE),
                world.registries.registry(Registries.ITEM));
        ResourceLocation frostbite = ResourceLocation.of("test", "frostbite");
        ResourceLocation iceBall = ResourceLocation.of("test", "ice_ball");
        ResourceLocation driftCube = ResourceLocation.of("test", "drift_cube");
        int frostColor = atlas.averageSpriteColor(ProceduralAtlas.entitySpriteId(frostbite));
        int ballColor = atlas.averageSpriteColor(ProceduralAtlas.entitySpriteId(iceBall));
        int cubeColor = atlas.averageSpriteColor(ProceduralAtlas.entitySpriteId(driftCube));
        assertTrue(blue(frostColor) > red(frostColor) + 50 && green(frostColor) > red(frostColor) + 25,
                "frostbite should be icy blue");
        assertTrue(blue(frostColor) > green(frostColor) + 10);
        assertTrue(red(ballColor) > 150 && green(ballColor) > 200 && blue(ballColor) > 220,
                "ice ball should be pale cyan");
        assertTrue(blue(ballColor) > red(ballColor) + 30);
        assertNotEquals(frostColor, ballColor);
        assertNotEquals(frostColor, cubeColor);
        assertNotEquals(ballColor, cubeColor);

        // 方块物品复制其方块图块；非方块物品使用自己的图标调色板。
        ResourceLocation stoneBlock = ResourceLocation.of("test", "stone");
        ResourceLocation stoneItem = ResourceLocation.of("test", "stone");
        ResourceLocation genericItem = ResourceLocation.of("test", "item_stone");
        assertEquals(atlas.averageColor(stoneBlock), atlas.averageSpriteColor(ProceduralAtlas.itemSpriteId(stoneItem)));
        assertNotEquals(
                atlas.averageSpriteColor(ProceduralAtlas.itemSpriteId(stoneItem)),
                atlas.averageSpriteColor(ProceduralAtlas.itemSpriteId(genericItem)));
        assertNotEquals(
                atlas.averageSpriteColor(ProceduralAtlas.entitySpriteId(ResourceLocation.of("test", "item_stone"))),
                atlas.averageSpriteColor(ProceduralAtlas.itemSpriteId(genericItem)));
    }

    private void eachBlockGetsDistinctProceduralTileAndSprite() {
        ProceduralAtlas atlas = ProceduralAtlas.generate(BLOCK_IDS);
        assertTrue(atlas.spriteIds().size() >= BLOCK_IDS.size());
        byte[] pixels = atlas.textureData().pixels();
        List<byte[]> tiles = new ArrayList<>();
        for (ResourceLocation blockId : BLOCK_IDS) {
            AtlasSprite sprite = atlas.spriteForBlock(blockId);
            assertTrue(sprite.u0() >= 0.0f && sprite.v0() >= 0.0f);
            assertTrue(sprite.u1() <= 1.0f && sprite.v1() <= 1.0f);
            assertTrue(sprite.u1() > sprite.u0() && sprite.v1() > sprite.v0());
            assertEquals(atlas.sprite(ProceduralAtlas.spriteId(blockId)), sprite);
            int originX = Math.round(sprite.u0() * atlas.width());
            int originY = Math.round(sprite.v0() * atlas.height());
            assertEquals(0, originX % ProceduralAtlas.TILE_SIZE);
            assertEquals(0, originY % ProceduralAtlas.TILE_SIZE);
            byte[] tile = tileBytes(atlas, sprite.id());
            for (byte[] other : tiles) {
                assertFalse(Arrays.equals(tile, other), "blocks must not share the exact same procedural tile");
            }
            tiles.add(tile);
            assertTrue(atlas.averageColor(blockId) != 0 || blockId.path().equals("air"));
        }
        assertNotEquals(atlas.averageColor(BLOCK_IDS.get(0)), atlas.averageColor(BLOCK_IDS.get(1)));
        assertThrows(IllegalArgumentException.class,
                () -> atlas.averageColor(ResourceLocation.of("example", "missing")));
        assertThrows(IllegalArgumentException.class,
                () -> atlas.sprite(ResourceLocation.of("example", "missing")));
        assertThrows(IllegalArgumentException.class,
                () -> ProceduralAtlas.variantSpriteId(BLOCK_IDS.get(0), "BAD SUFFIX"));
        assertTrue(pixels.length > 0);
    }

    private void atlasTextureDescriptorUsesNearestFilteringAndMipmaps() {
        ProceduralAtlas atlas = ProceduralAtlas.generate(BLOCK_IDS);
        var descriptor = atlas.textureDescriptor();
        assertEquals(TextureFormat.RGBA8, descriptor.format());
        assertEquals(TextureFilter.NEAREST, descriptor.magFilter());
        assertEquals(TextureFilter.NEAREST, descriptor.minFilter());
        assertEquals(TextureWrap.CLAMP_TO_EDGE, descriptor.wrap());
        assertTrue(descriptor.generateMipmaps());
    }

    private void blockVisualsMapEveryBlockStateToSpriteAndOcclusionFlags() {
        GameRegistry registry = new GameRegistry();
        ResourceLocation airId = ResourceLocation.of("test", "air");
        ResourceLocation stoneId = ResourceLocation.of("test", "stone");
        ResourceLocation glassId = ResourceLocation.of("test", "glass");
        ResourceLocation logId = ResourceLocation.of("test", "oak_log");
        Block air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        Block stone = new Block(BlockSettings.builder().build());
        Block glass = new Block(BlockSettings.builder().opaque(false).build());
        Block log = new Block(BlockSettings.builder()
                .property(BlockProperty.bool("glowing", false)).build());
        RegistryKey<Block> airKey = registry.register(Registries.BLOCK, airId, air);
        RegistryKey<Block> stoneKey = registry.register(Registries.BLOCK, stoneId, stone);
        RegistryKey<Block> glassKey = registry.register(Registries.BLOCK, glassId, glass);
        RegistryKey<Block> logKey = registry.register(Registries.BLOCK, logId, log);
        assertEquals(4, registry.registry(Registries.BLOCK).size());

        ProceduralAtlas atlas = ProceduralAtlas.generate(registry.registry(Registries.BLOCK));
        BlockVisuals visuals = new BlockVisuals(registry.registry(Registries.BLOCK), atlas, airId);

        BlockVisuals.VisualShape airShape = visuals.shape(air.defaultState());
        assertTrue(airShape.empty());
        assertFalse(airShape.occludesNeighbors());
        assertTrue(airShape.boxes().isEmpty());

        BlockVisuals.VisualShape stoneShape = visuals.shape(stone.defaultState());
        assertFalse(stoneShape.empty());
        assertTrue(stoneShape.occludesNeighbors());
        assertFalse(stoneShape.translucent());
        assertEquals(1.0f, stoneShape.alpha());
        assertEquals(0.0f, stoneShape.emission());

        BlockVisuals.VisualShape glassShape = visuals.shape(glass.defaultState());
        assertTrue(glassShape.translucent());
        assertFalse(glassShape.occludesNeighbors());
        assertFalse(glassShape.opaque());
        assertTrue(glassShape.alpha() < 1.0f);

        List<BlockState> logStates = log.states();
        assertEquals(2, logStates.size());
        for (BlockState state : logStates) {
            BlockVisuals.VisualShape shape = visuals.shape(state);
            assertTrue(shape.hasBoxes());
            for (BlockVisuals.ShapeBox shapeBox : shape.boxes()) {
                for (AtlasSprite sprite : shapeBox.sprites().asList()) {
                    assertNotNull(sprite);
                }
            }
            assertNotNull(visuals.renderModel(state));
            assertEquals(shape.translucent(), visuals.renderModel(state).translucent());
            assertEquals(shape.occludesNeighbors(), visuals.renderModel(state).occludesNeighbors());
        }
        assertEquals(1 + 1 + 1 + logStates.size(), visuals.stateShapes().size());
        assertEquals(airKey.location(), airId);
        assertEquals(stoneKey.location(), stoneId);
        assertEquals(glassKey.location(), glassId);
        assertEquals(logKey.location(), logId);
    }
}
