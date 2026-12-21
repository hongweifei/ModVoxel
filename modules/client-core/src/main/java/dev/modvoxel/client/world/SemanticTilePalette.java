package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;

import java.util.Set;

/**
 * 语义图集材质族、分类、基色和调色板查询入口。
 *
 * <p>所有颜色族表、染料/木材/金属/矿石规则和分类条件都由
 * {@code modvoxel:world/palettes/semantic.json} 驱动；本类只保留稳定枚举和计算委托。</p>
 */
final class SemanticTilePalette {
    private SemanticTilePalette() {
    }

    enum Family {
        AIR,
        GRASS,
        LOG,
        PLANKS,
        LEAVES,
        WATER,
        LAVA,
        GLASS,
        TORCH,
        BRITTLE_ICE,
        PACKED_ICE,
        BLUE_ICE,
        FROSTED_ICE,
        ICE,
        ICICLE,
        SNOW,
        CALCITE,
        SOULSHALE,
        SNOW_BRICKS,
        ORE,
        CRYSTAL,
        AMETHYST,
        SULFUR,
        METAL,
        JUXEBOX,
        CHEST,
        BARREL,
        DIRT,
        SAND,
        SANDSTONE,
        STONE,
        DEEPSLATE,
        COBBLE,
        GRAVEL,
        CLAY,
        COLOR,
        BED,
        BANNER,
        COPPER,
        TUFF,
        BLACKSTONE,
        BASALT,
        CROP,
        FLOWER,
        PLANT,
        SAPLING,
        MUSHROOM,
        CACTUS,
        BAMBOO,
        LANTERN,
        BARS,
        FALLBACK
    }

    static int baseMaterialColor(Family family, ResourceLocation id, long seed) {
        return SemanticPaletteData.get().baseMaterialColor(family, id, seed);
    }

    static Family classify(ResourceLocation id) {
        return SemanticPaletteData.get().classify(id);
    }

    static boolean isCropPath(String path, Set<String> tokens) {
        return SemanticPaletteData.get().isCropPath(path, tokens);
    }

    static boolean hasWoodToken(String path) {
        return SemanticPaletteData.get().hasWoodToken(path);
    }

    static boolean hasPathWord(String path, String word) {
        return SemanticPaletteData.get().hasPathWord(path, word);
    }

    static Integer dyeColorOrNull(String path) {
        return SemanticPaletteData.get().dyeColorOrNull(path);
    }

    static int dyeColor(String path) {
        return SemanticPaletteData.get().dyeColor(path);
    }

    static int copperColor(ResourceLocation id) {
        return SemanticPaletteData.get().copperColor(id);
    }

    static int[] leafPalette(ResourceLocation id) {
        return SemanticPaletteData.get().leafPalette(id);
    }

    static boolean isMetal(ResourceLocation id) {
        return SemanticPaletteData.get().isMetal(id);
    }

    static int metalColor(ResourceLocation id, long seed) {
        return SemanticPaletteData.get().metalColor(id, seed);
    }

    static Family oreBase(ResourceLocation id) {
        return SemanticPaletteData.get().oreBase(id);
    }

    static int oreFleckColor(ResourceLocation id) {
        return SemanticPaletteData.get().oreFleckColor(id);
    }

    static int woodColor(long seed) {
        return SemanticPaletteData.get().woodColor(seed);
    }

    static int woodColor(ResourceLocation id, long seed) {
        return SemanticPaletteData.get().woodColor(id, seed);
    }
}
