package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.client.scene.LiquidMaterial;
import dev.modvoxel.client.scene.LiquidMaterialTable;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 将语义图块精灵和液体条打包到不可变的 {@link ProceduralAtlas} 中。 */
final class AtlasGenerator {

    private record LiquidGroup(
            ResourceLocation groupId,
            LiquidAppearance appearance,
            LiquidMaterial material) {
    }

    private record SpriteTile(ResourceLocation spriteId, byte[] pixels) {
    }

    private AtlasGenerator() {
    }

    static ProceduralAtlas generateInternal(
            List<ResourceLocation> blockIds,
            Map<ResourceLocation, Block> blocks,
            Map<ResourceLocation, Fluid> fluids,
            List<ResourceLocation> entityIds,
            Map<ResourceLocation, ResourceLocation> itemPlacement) {
        return generateInternal(blockIds, blocks, fluids, entityIds,
                sortedIds(itemPlacement.keySet()), itemPlacement);
    }

    static ProceduralAtlas generateInternal(
            List<ResourceLocation> blockIds,
            Map<ResourceLocation, Block> blocks,
            Map<ResourceLocation, Fluid> fluids,
            List<ResourceLocation> entityIds,
            List<ResourceLocation> itemIds,
            Map<ResourceLocation, ResourceLocation> itemPlacement) {
        List<SpriteTile> tiles = new ArrayList<>();
        Map<ResourceLocation, byte[]> blockTiles = new HashMap<>();
        for (ResourceLocation blockId : blockIds) {
            Block block = blocks.get(blockId);
            byte[] tile;
            if (block != null && block.settings().liquid()) {
                tile = SemanticTiles.liquidMain(appearanceFor(blockId, blocks, fluids));
            } else {
                tile = SemanticTiles.blockMain(blockId, block);
            }
            blockTiles.put(blockId, tile);
            tiles.add(new SpriteTile(ProceduralAtlas.spriteId(blockId), tile));
        }
        for (ResourceLocation blockId : blockIds) {
            Block block = blocks.get(blockId);
            for (SemanticTiles.Variant variant : SemanticTiles.blockVariants(blockId, block)) {
                tiles.add(new SpriteTile(
                        ProceduralAtlas.variantSpriteId(blockId, variant.suffix()), variant.pixels()));
            }
        }
        for (ResourceLocation entityId : entityIds) {
            tiles.add(new SpriteTile(ProceduralAtlas.entitySpriteId(entityId), SemanticTiles.entity(entityId)));
        }
        for (ResourceLocation itemId : itemIds) {
            ResourceLocation placeable = itemPlacement.get(itemId);
            byte[] blockTile = placeable == null ? null : blockTiles.get(placeable);
            tiles.add(new SpriteTile(
                    ProceduralAtlas.itemSpriteId(itemId),
                    SemanticTiles.item(itemId, placeable, blockTile)));
        }
        for (int stage = 1; stage <= ProceduralAtlas.CRACK_STAGES; stage++) {
            tiles.add(new SpriteTile(
                    ProceduralAtlas.crackSpriteId(stage), SemanticTiles.crackOverlay(stage)));
        }
        for (String name : ProceduralAtlas.PARTICLE_SPRITE_NAMES) {
            tiles.add(new SpriteTile(
                    ProceduralAtlas.particleSpriteId(name), SemanticTiles.particleSprite(name)));
        }
        List<ResourceLocation> liquidBlocks = new ArrayList<>();
        Map<ResourceLocation, LiquidGroup> groupsById = new LinkedHashMap<>();
        for (ResourceLocation blockId : blockIds) {
            Block block = blocks.get(blockId);
            boolean liquid = block != null ? block.settings().liquid() : LiquidAppearance.isLiquidLikeId(blockId);
            if (!liquid) {
                continue;
            }
            liquidBlocks.add(blockId);
            LiquidAppearance appearance = appearanceFor(blockId, blocks, fluids);
            LiquidMaterial material = LiquidMaterial.from(appearance, fluids.get(blockId));
            groupsById.putIfAbsent(appearance.groupId(),
                    new LiquidGroup(appearance.groupId(), appearance, material));
        }
        if (groupsById.size() > LiquidMaterialTable.MAX_MATERIALS) {
            throw new IllegalStateException(
                    "Atlas has " + groupsById.size() + " liquid material groups; the shader material table supports at most "
                            + LiquidMaterialTable.MAX_MATERIALS + " (increase LiquidMaterialTable.MAX_MATERIALS and shader array sizes)");
        }
        List<LiquidGroup> liquidGroups = new ArrayList<>(groupsById.values());
        liquidGroups.sort((first, second) -> {
            int priority = Integer.compare(groupPriority(first.groupId()), groupPriority(second.groupId()));
            return priority != 0 ? priority : first.groupId().compareTo(second.groupId());
        });
        int totalLiquidTiles = liquidGroups.size() * ProceduralAtlas.LIQUID_FRAMES;
        int blockCount = blockIds.size();
        int preWaterTotal = tiles.size();
        int layoutCount = blockCount > 0 ? blockCount : Math.max(1, preWaterTotal);
        int columns = nextPowerOfTwo(Math.max(1, (int) Math.ceil(Math.sqrt(layoutCount))));
        if (totalLiquidTiles > 0) {
            columns = nextPowerOfTwo(Math.max(columns, totalLiquidTiles));
            int padding = (columns - (tiles.size() % columns)) % columns;
            for (int pad = 0; pad < padding; pad++) {
                tiles.add(null);
            }
            for (LiquidGroup group : liquidGroups) {
                for (int frame = 0; frame < ProceduralAtlas.LIQUID_FRAMES; frame++) {
                    tiles.add(new SpriteTile(
                            ProceduralAtlas.liquidFrameSpriteId(group.groupId(), frame),
                            SemanticTiles.liquidFrame(group.appearance(), frame,
                                    ProceduralAtlas.LIQUID_FRAMES)));
                }
            }
        }
        int total = tiles.size();
        int rows = nextPowerOfTwo(Math.max(1, (total + columns - 1) / columns));
        if (total == 0) {
            columns = 1;
            rows = 1;
        }
        if (columns > ProceduralAtlas.MAX_ATLAS_SIZE / ProceduralAtlas.TILE_SIZE
                || rows > ProceduralAtlas.MAX_ATLAS_SIZE / ProceduralAtlas.TILE_SIZE) {
            throw new IllegalStateException(
                    "Too many atlas sprites (" + total + ") for a "
                            + ProceduralAtlas.MAX_ATLAS_SIZE + "px atlas");
        }
        int width = columns * ProceduralAtlas.TILE_SIZE;
        int height = rows * ProceduralAtlas.TILE_SIZE;
        byte[] pixels = new byte[width * height * 4];
        Map<ResourceLocation, AtlasSprite> sprites = new LinkedHashMap<>();
        Map<ResourceLocation, Integer> spriteColors = new LinkedHashMap<>();
        Map<ResourceLocation, Integer> blockColors = new LinkedHashMap<>();
        for (int index = 0; index < total; index++) {
            SpriteTile tile = tiles.get(index);
            if (tile == null) {
                continue;
            }
            if (sprites.containsKey(tile.spriteId())) {
                throw new IllegalStateException("Duplicate sprite id '" + tile.spriteId() + "'");
            }
            int column = index % columns;
            int row = index / columns;
            int originX = column * ProceduralAtlas.TILE_SIZE;
            int originY = row * ProceduralAtlas.TILE_SIZE;
            copyTile(tile.pixels(), pixels, width, originX, originY);
            float u0 = (float) originX / width;
            float v0 = (float) originY / height;
            float u1 = (float) (originX + ProceduralAtlas.TILE_SIZE) / width;
            float v1 = (float) (originY + ProceduralAtlas.TILE_SIZE) / height;
            sprites.put(tile.spriteId(), new AtlasSprite(tile.spriteId(), u0, v0, u1, v1));
            int average = averageColor(tile.pixels());
            spriteColors.put(tile.spriteId(), average);
            if (index < blockCount) {
                blockColors.put(blockIds.get(index), average);
            }
        }
        Map<ResourceLocation, ProceduralAtlas.LiquidAnimation> animationsByGroup = new LinkedHashMap<>();
        for (LiquidGroup group : liquidGroups) {
            AtlasSprite frame0 = sprites.get(ProceduralAtlas.liquidFrameSpriteId(group.groupId(), 0));
            if (frame0 == null) {
                throw new IllegalStateException("Missing liquid frame0 for group " + group.groupId());
            }
            animationsByGroup.put(group.groupId(), new ProceduralAtlas.LiquidAnimation(
                    group.groupId(),
                    frame0.u0(),
                    frame0.v0(),
                    frame0.u1() - frame0.u0(),
                    frame0.v1() - frame0.v0(),
                    ProceduralAtlas.LIQUID_FRAMES));
        }
        Map<ResourceLocation, ProceduralAtlas.LiquidAnimation> animationsByBlock = new LinkedHashMap<>();
        for (ResourceLocation blockId : liquidBlocks) {
            LiquidAppearance appearance = appearanceFor(blockId, blocks, fluids);
            ProceduralAtlas.LiquidAnimation animation = animationsByGroup.get(appearance.groupId());
            if (animation == null) {
                throw new IllegalStateException("Missing liquid animation for block " + blockId);
            }
            animationsByBlock.put(blockId, animation);
        }
        ProceduralAtlas.LiquidAtlas liquidAtlas = null;
        if (!animationsByGroup.isEmpty()) {
            ProceduralAtlas.LiquidAnimation first = animationsByGroup.values().iterator().next();
            liquidAtlas = new ProceduralAtlas.LiquidAtlas(
                    first.originU(),
                    first.originV(),
                    first.tileU(),
                    first.tileV(),
                    first.frameCount(),
                    animationsByGroup.size());
        }
        List<LiquidMaterial> liquidMaterialList = new ArrayList<>(liquidGroups.size());
        for (LiquidGroup group : liquidGroups) {
            liquidMaterialList.add(group.material());
        }
        LiquidMaterialTable liquidMaterialTable = new LiquidMaterialTable(liquidMaterialList);
        Map<String, AtlasSprite> particleSprites = new LinkedHashMap<>();
        for (String name : ProceduralAtlas.PARTICLE_SPRITE_NAMES) {
            AtlasSprite sprite = sprites.get(ProceduralAtlas.particleSpriteId(name));
            if (sprite != null) {
                particleSprites.put(name, sprite);
            }
        }
        return new ProceduralAtlas(
                width, height, columns, rows, pixels, sprites, blockColors, spriteColors,
                animationsByBlock, animationsByGroup, liquidMaterialTable,
                liquidAtlas, particleSprites);
    }

    static LiquidAppearance appearanceFor(
            ResourceLocation blockId,
            Map<ResourceLocation, Block> blocks,
            Map<ResourceLocation, Fluid> fluids) {
        Block block = blocks.get(blockId);
        if (block == null) {
            return LiquidAppearance.forBlockId(blockId);
        }
        return LiquidAppearance.forBlock(block, fluids.get(blockId), blockId);
    }

    private static int groupPriority(ResourceLocation groupId) {
        if (groupId.equals(LiquidAppearance.WATER_GROUP)) {
            return 0;
        }
        if (groupId.equals(LiquidAppearance.LAVA_GROUP)) {
            return 1;
        }
        return 2;
    }

    private static void copyTile(byte[] tile, byte[] pixels, int atlasWidth, int originX, int originY) {
        int rowBytes = ProceduralAtlas.TILE_SIZE * 4;
        for (int y = 0; y < ProceduralAtlas.TILE_SIZE; y++) {
            int src = y * rowBytes;
            int dst = ((originY + y) * atlasWidth + originX) * 4;
            System.arraycopy(tile, src, pixels, dst, rowBytes);
        }
    }

    private static int averageColor(byte[] tile) {
        long red = 0;
        long green = 0;
        long blue = 0;
        long weight = 0;
        for (int index = 0; index < tile.length; index += 4) {
            int alpha = tile[index + 3] & 0xFF;
            if (alpha == 0) {
                continue;
            }
            red += (tile[index] & 0xFF) * alpha;
            green += (tile[index + 1] & 0xFF) * alpha;
            blue += (tile[index + 2] & 0xFF) * alpha;
            weight += alpha;
        }
        if (weight == 0) {
            return 0;
        }
        int r = (int) (red / weight);
        int g = (int) (green / weight);
        int b = (int) (blue / weight);
        return (r << 16) | (g << 8) | b;
    }

    static List<ResourceLocation> sortedIds(Collection<ResourceLocation> ids) {
        List<ResourceLocation> sorted = new ArrayList<>(ids);
        sorted.sort(ResourceLocation::compareTo);
        for (ResourceLocation id : sorted) {
            Objects.requireNonNull(id, "ids must not contain null");
        }
        return sorted;
    }

    static int nextPowerOfTwo(int value) {
        int result = 1;
        while (result < value) {
            result <<= 1;
        }
        return result;
    }
}
