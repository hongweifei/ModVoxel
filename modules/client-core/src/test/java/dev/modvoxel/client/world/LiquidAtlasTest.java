package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.scene.LiquidMaterial;
import dev.modvoxel.render.texture.AtlasSprite;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 覆盖通用每液体图集生成、多材料条和无缝瓷砖。 */
class LiquidAtlasTest {

    private ResourceLocation waterId;
    private ResourceLocation lavaId;
    private ResourceLocation acidId;
    private ProceduralAtlas atlas;

    @BeforeEach
    void setUp() {
        GameRegistry registry = new GameRegistry();
        BlockProperty<Integer> level = BlockProperty.integer("level", 1, 8, 8);
        BlockProperty<Boolean> falling = BlockProperty.bool("falling", false);
        Block air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        Block water = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .property(level).property(falling).build());
        Block lava = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .lightEmission(15).property(level).property(falling).build());
        Block acid = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .property(level).property(falling).build());
        registry.register(Registries.BLOCK, ResourceLocation.of("test", "air"), air);
        waterId = ResourceLocation.of("test", "water");
        lavaId = ResourceLocation.of("test", "lava");
        acidId = ResourceLocation.of("test", "acid");
        registry.register(Registries.BLOCK, waterId, water);
        registry.register(Registries.BLOCK, lavaId, lava);
        registry.register(Registries.BLOCK, acidId, acid);
        atlas = ProceduralAtlas.generate(registry.registry(Registries.BLOCK));
    }

    @Test
    void liquidGroupsPackContiguouslyAndResolvePerBlockAnimation() {
        multipleLiquidGroupsShareOneContiguousHorizontalStrip();
        everyLiquidBlockResolvesItsOwnGroupAnimation();
    }

    @Test
    void liquidFramesMatchPalettesAlphaAndWrapSeamlessly() {
        waterAndLavaFramesHaveDistinctMatchedPalettesAndAlpha();
        liquidFramesWrapSeamlesslyAcrossAdjacentBlockFaces();
    }

    private void multipleLiquidGroupsShareOneContiguousHorizontalStrip() {
        ProceduralAtlas.LiquidAtlas layout = atlas.liquidAtlas().orElseThrow();
        assertEquals(3, layout.groupCount());
        List<ProceduralAtlas.LiquidAnimation> groups = List.copyOf(atlas.liquidAnimations());
        assertEquals(3, groups.size());
        assertEquals(LiquidAppearance.WATER_GROUP, groups.get(0).groupId());
        assertEquals(LiquidAppearance.LAVA_GROUP, groups.get(1).groupId());
        assertEquals(acidId, groups.get(2).groupId());
        assertEquals(ProceduralAtlas.LIQUID_FRAMES, layout.frameCount());
        assertEquals(groups.get(0).originU(), layout.originU(), 1.0e-7f);
        assertEquals(groups.get(0).originV(), layout.originV(), 1.0e-7f);
        assertEquals(ProceduralAtlas.TILE_SIZE, Math.round(layout.tileU() * atlas.width()));
        assertEquals(ProceduralAtlas.TILE_SIZE, Math.round(layout.tileV() * atlas.height()));
        float expectedOrigin = layout.originU();
        for (ProceduralAtlas.LiquidAnimation group : groups) {
            assertEquals(expectedOrigin, group.originU(), 1.0e-6f,
                    "liquid groups must be contiguous without gaps");
            assertEquals(layout.originV(), group.originV(), 1.0e-7f,
                    "all liquid groups must share one atlas row");
            assertEquals(layout.tileU(), group.tileU(), 1.0e-7f);
            assertEquals(layout.tileV(), group.tileV(), 1.0e-7f);
            for (int frame = 0; frame < group.frameCount(); frame++) {
                AtlasSprite sprite = atlas.sprite(group.frameSpriteId(frame));
                assertEquals(group.originU() + frame * group.tileU(), sprite.u0(), 1.0e-6f);
                assertEquals(group.originV(), sprite.v0(), 1.0e-7f);
                assertEquals(group.tileU(), sprite.u1() - sprite.u0(), 1.0e-6f);
                assertEquals(ProceduralAtlas.TILE_SIZE,
                        Math.round((sprite.u1() - sprite.u0()) * atlas.width()),
                        "liquid frame tile width in pixels");
                assertEquals(ProceduralAtlas.TILE_SIZE,
                        Math.round((sprite.v1() - sprite.v0()) * atlas.height()),
                        "liquid frame tile height in pixels");
                float halfTexelU = 0.5f / atlas.width();
                float halfTexelV = 0.5f / atlas.height();
                assertTrue(sprite.u0() + halfTexelU < sprite.u1() - halfTexelU
                        && sprite.v0() + halfTexelV < sprite.v1() - halfTexelV,
                        "half-texel clamp bounds must remain non-empty");
                assertTrue(sprite.u0() >= 0 && sprite.u1() <= 1.0f && sprite.v1() <= 1.0f);
            }
            expectedOrigin += group.frameCount() * group.tileU();
        }
    }

    private void everyLiquidBlockResolvesItsOwnGroupAnimation() {
        assertNotNull(atlas.liquidFrame0(waterId));
        assertNotNull(atlas.liquidFrame0(lavaId));
        assertNotNull(atlas.liquidFrame0(acidId));
        assertTrue(atlas.hasAnimatedLiquid(waterId));
        assertTrue(atlas.hasAnimatedLiquid(lavaId));
        assertTrue(atlas.hasAnimatedLiquid(acidId));
        assertFalse(atlas.hasAnimatedLiquid(ResourceLocation.of("test", "air")));
        assertEquals(LiquidAppearance.WATER_GROUP,
                atlas.liquidAnimation(waterId).orElseThrow().groupId());
        assertEquals(LiquidAppearance.LAVA_GROUP, atlas.liquidAnimation(lavaId).orElseThrow().groupId());
        assertEquals(acidId, atlas.liquidAnimation(acidId).orElseThrow().groupId());
        assertEquals(atlas.liquidAnimation(lavaId).orElseThrow(),
                atlas.liquidAnimationForGroup(LiquidAppearance.LAVA_GROUP).orElseThrow());
        assertTrue(atlas.hasAnimatedLiquid(lavaId));
        assertTrue(atlas.hasAnimatedLiquid(waterId));
        assertEquals(atlas.liquidFrame0(lavaId), atlas.liquidFrame(lavaId, 0));
        assertEquals(atlas.sprite(ProceduralAtlas.liquidFrameSpriteId(LiquidAppearance.LAVA_GROUP, 3)),
                atlas.liquidFrame(lavaId, 3));
        assertNull(atlas.liquidFrame(lavaId, ProceduralAtlas.LIQUID_FRAMES));
        assertEquals(atlas.liquidAnimation(acidId).orElseThrow(),
                atlas.liquidAnimationForGroup(acidId).orElseThrow());
        assertEquals(3, atlas.liquidMaterialTable().size());
        assertEquals(LiquidAppearance.WATER_GROUP,
                atlas.liquidMaterialForBlock(waterId).orElseThrow().groupId());
        assertTrue(atlas.liquidMaterialForBlock(waterId).orElseThrow()
                .hasFeature(LiquidMaterial.FEATURE_CAUSTICS));
        assertTrue(atlas.liquidMaterialForBlock(lavaId).orElseThrow()
                .hasFeature(LiquidMaterial.FEATURE_EMISSIVE));
        assertTrue(atlas.liquidMaterialForBlock(acidId).orElseThrow()
                .hasFeature(LiquidMaterial.FEATURE_TRANSLUCENT));
        assertEquals(atlas.liquidMaterialForBlock(acidId),
                atlas.liquidMaterial(acidId));
    }

    private void waterAndLavaFramesHaveDistinctMatchedPalettesAndAlpha() {
        int waterAverage = averageFrame(atlas, atlas.liquidAnimation(waterId).orElseThrow().frameSpriteId(0));
        int lavaAverage = averageFrame(atlas, atlas.liquidAnimation(lavaId).orElseThrow().frameSpriteId(0));
        assertTrue(blue(waterAverage) > red(waterAverage) + 40 && blue(waterAverage) > green(waterAverage),
                "water frames stay cool blue");
        assertTrue(red(lavaAverage) > green(lavaAverage) && green(lavaAverage) > blue(lavaAverage),
                "lava frames stay orange/yellow");
        assertTrue(red(lavaAverage) > 140, "lava should be bright");
        assertNotEquals(waterAverage, lavaAverage);
        assertNotNull(atlas.spriteForBlock(lavaId));
        int lavaMain = atlas.averageColor(lavaId);
        assertTrue(red(lavaMain) > blue(lavaMain) + 60, "lava block base sprite is hot orange");
        ProceduralAtlas.LiquidAnimation waterAnimation = atlas.liquidAnimation(waterId).orElseThrow();
        ProceduralAtlas.LiquidAnimation lavaAnimation = atlas.liquidAnimation(lavaId).orElseThrow();
        assertTrue(tileAlpha(atlas, lavaAnimation.frameSpriteId(0)) == 255,
                "lava frames must be fully opaque");
        assertTrue(tileAlpha(atlas, waterAnimation.frameSpriteId(0)) >= 240,
                "water frames stay near-opaque with vertex alpha");
        for (int frame = 0; frame < ProceduralAtlas.LIQUID_FRAMES; frame++) {
            byte[] lava = tileBytes(atlas, lavaAnimation.frameSpriteId(frame));
            assertTrue(java.util.Arrays.stream(toInts(lava)).anyMatch(value -> value != 0));
            if (frame > 0) {
                byte[] previous = tileBytes(atlas, lavaAnimation.frameSpriteId(frame - 1));
                assertFalse(java.util.Arrays.equals(previous, lava), "lava animation frames must animate");
            }
        }
        for (int frame = 1; frame < ProceduralAtlas.LIQUID_FRAMES; frame++) {
            byte[] current = tileBytes(atlas, waterAnimation.frameSpriteId(frame));
            byte[] previous = tileBytes(atlas, waterAnimation.frameSpriteId(frame - 1));
            assertFalse(java.util.Arrays.equals(previous, current), "water animation frames must animate");
        }
    }

    private void liquidFramesWrapSeamlesslyAcrossAdjacentBlockFaces() {
        for (ResourceLocation group : List.of(LiquidAppearance.WATER_GROUP, LiquidAppearance.LAVA_GROUP,
                acidId)) {
            ProceduralAtlas.LiquidAnimation animation = atlas.liquidAnimation(
                    group.equals(LiquidAppearance.WATER_GROUP) ? waterId
                            : group.equals(LiquidAppearance.LAVA_GROUP) ? lavaId : acidId).orElseThrow();
            for (int frame : new int[] {0, 3, 6}) {
                byte[] tile = tileBytes(atlas, animation.frameSpriteId(frame));
                int maxInternalX = 0;
                int maxInternalY = 0;
                int maxSeamX = 0;
                int maxSeamY = 0;
                for (int y = 0; y < ProceduralAtlas.TILE_SIZE; y++) {
                    for (int x = 0; x < ProceduralAtlas.TILE_SIZE; x++) {
                        int nextX = (x + 1) % ProceduralAtlas.TILE_SIZE;
                        int deltaX = channelDelta(tile, x, y, nextX, y);
                        if (x == ProceduralAtlas.TILE_SIZE - 1) {
                            maxSeamX = Math.max(maxSeamX, deltaX);
                        } else {
                            maxInternalX = Math.max(maxInternalX, deltaX);
                        }
                        int nextY = (y + 1) % ProceduralAtlas.TILE_SIZE;
                        int deltaY = channelDelta(tile, x, y, x, nextY);
                        if (y == ProceduralAtlas.TILE_SIZE - 1) {
                            maxSeamY = Math.max(maxSeamY, deltaY);
                        } else {
                            maxInternalY = Math.max(maxInternalY, deltaY);
                        }
                    }
                }
                assertTrue(maxSeamX <= maxInternalX + 8,
                        group + " frame " + frame + " has a vertical tile seam: "
                                + maxSeamX + " vs internal " + maxInternalX);
                assertTrue(maxSeamY <= maxInternalY + 8,
                        group + " frame " + frame + " has a horizontal tile seam: "
                                + maxSeamY + " vs internal " + maxInternalY);
            }
        }
    }

    private static int channelDelta(byte[] tile, int x0, int y0, int x1, int y1) {
        int first = (y0 * ProceduralAtlas.TILE_SIZE + x0) * 4;
        int second = (y1 * ProceduralAtlas.TILE_SIZE + x1) * 4;
        int max = 0;
        for (int channel = 0; channel < 3; channel++) {
            max = Math.max(max, Math.abs((tile[first + channel] & 0xFF) - (tile[second + channel] & 0xFF)));
        }
        return max;
    }

    private int averageFrame(ProceduralAtlas source, ResourceLocation spriteId) {
        byte[] tile = tileBytes(source, spriteId);
        long red = 0;
        long green = 0;
        long blue = 0;
        int count = ProceduralAtlas.TILE_SIZE * ProceduralAtlas.TILE_SIZE;
        for (int index = 0; index < tile.length; index += 4) {
            red += tile[index] & 0xFF;
            green += tile[index + 1] & 0xFF;
            blue += tile[index + 2] & 0xFF;
        }
        return ((int) (red / count) << 16) | ((int) (green / count) << 8) | (int) (blue / count);
    }

    private static byte[] tileBytes(ProceduralAtlas source, ResourceLocation spriteId) {
        AtlasSprite sprite = source.sprite(spriteId);
        int originX = Math.round(sprite.u0() * source.width());
        int originY = Math.round(sprite.v0() * source.height());
        byte[] pixels = source.textureData().pixels();
        byte[] tile = new byte[ProceduralAtlas.TILE_SIZE * ProceduralAtlas.TILE_SIZE * 4];
        for (int y = 0; y < ProceduralAtlas.TILE_SIZE; y++) {
            System.arraycopy(pixels,
                    ((originY + y) * source.width() + originX) * 4,
                    tile, y * ProceduralAtlas.TILE_SIZE * 4,
                    ProceduralAtlas.TILE_SIZE * 4);
        }
        return tile;
    }

    private static int tileAlpha(ProceduralAtlas source, ResourceLocation spriteId) {
        byte[] tile = tileBytes(source, spriteId);
        return tile[3] & 0xFF;
    }

    private static int[] toInts(byte[] bytes) {
        int[] values = new int[bytes.length];
        for (int index = 0; index < bytes.length; index++) {
            values[index] = bytes[index] & 0xFF;
        }
        return values;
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
}
