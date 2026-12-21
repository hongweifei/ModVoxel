package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;

import java.util.Locale;
import java.util.Set;

import static dev.modvoxel.client.world.SemanticTileMath.*;

/** 方块-系列分类、基色采样和程序瓷砖的木质调色板。 */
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
        return switch (family) {
            case STONE -> 0x8A8F96;
            case DEEPSLATE -> 0x4A4D55;
            case COBBLE -> 0x7D8289;
            case GRASS -> 0x7A5538;
            case DIRT -> 0x7A5538;
            case SAND -> 0xD9C98A;
            case SANDSTONE -> 0xC8B577;
            case SNOW -> 0xEEF5FA;
            case SNOW_BRICKS -> 0xEEF5FA;
            case ORE -> 0x8A8F96;
            case CALCITE -> 0xE6E0D0;
            case SOULSHALE -> 0x3D3448;
            case PACKED_ICE -> 0x6FBFE0;
            case BLUE_ICE -> 0x3F84D6;
            case BRITTLE_ICE -> 0x9AD4EE;
            case ICE -> 0x8FCBE8;
            case FROSTED_ICE -> 0xC5E6F4;
            case LOG -> woodColor(id, seed);
            case PLANKS -> woodColor(id, seed ^ 0x51A7L);
            case LEAVES -> 0x3F7A32;
            case WATER -> 0x2E6FB5;
            case LAVA -> 0xD24A12;
            case SULFUR -> 0xE6D32E;
            case METAL -> metalColor(id, seed);
            case CRYSTAL -> 0x7AD6F0;
            case AMETHYST -> 0x9A6BE0;
            case JUXEBOX -> 0x6B4A2F;
            case CHEST -> 0x8A5E2D;
            case BARREL -> 0x7A5530;
            case GRAVEL -> 0x7F8285;
            case CLAY -> 0x9CA4B0;
            case TORCH -> 0xFFB347;
            case GLASS -> 0xBFE6F0;
            case ICICLE -> 0xB8E6F8;
            case COLOR -> dyeColor(id.path());
            case BED -> dyeColor(id.path());
            case BANNER -> dyeColor(id.path());
            case COPPER -> copperColor(id);
            case TUFF -> 0x6E6F66;
            case BLACKSTONE -> 0x322E36;
            case BASALT -> 0x4B4B52;
            case CROP -> 0x5E9C3B;
            case FLOWER -> 0x5E9C3B;
            case PLANT -> 0x4E8D3A;
            case SAPLING -> 0x4E8D3A;
            case MUSHROOM -> 0x9A4A45;
            case CACTUS -> 0x4F8B3B;
            case BAMBOO -> 0x7CA83E;
            case LANTERN -> 0xE8B84A;
            case BARS -> 0x5B5F66;
            case AIR, FALLBACK -> hashColor(seedOf("block/" + id));
        };
    }

    // ------------------------------------------------------------------ 家庭分类

    static Family classify(ResourceLocation id) {
        String path = id.path().toLowerCase(Locale.ROOT);
        Set<String> tokens = tokens(path);
        if (path.equals("air") || path.endsWith("_air")) {
            return Family.AIR;
        }
        if ((tokens.contains("tall") || tokens.contains("short")) && tokens.contains("grass")
                || tokens.contains("fern") || tokens.contains("dead") && tokens.contains("bush")) {
            return Family.PLANT;
        }
        if (tokens.contains("grass") || tokens.contains("turf") || tokens.contains("moss")) {
            if (tokens.contains("block") || tokens.contains("grass") || tokens.contains("moss")) {
                return Family.GRASS;
            }
        }
        if (tokens.contains("lantern")) {
            return Family.LANTERN;
        }
        if (tokens.contains("bars")) {
            return Family.BARS;
        }
        if (tokens.contains("torch") || tokens.contains("flame") || tokens.contains("candle")) {
            if (tokens.contains("candle") && dyeColorOrNull(path) != null) {
                return Family.COLOR;
            }
            return Family.TORCH;
        }
        if (tokens.contains("glass") || tokens.contains("pane")) {
            if (dyeColorOrNull(path) != null) {
                return Family.COLOR;
            }
            return Family.GLASS;
        }
        if (tokens.contains("lava") || tokens.contains("magma") || tokens.contains("molten")
                || tokens.contains("ember") || tokens.contains("inferno") || tokens.contains("pyro")) {
            return Family.LAVA;
        }
        if (tokens.contains("water") || tokens.contains("river") || tokens.contains("spring")
                || tokens.contains("ocean") || tokens.contains("sea")) {
            return Family.WATER;
        }
        if (tokens.contains("leaves") || tokens.contains("leaf") || tokens.contains("foliage")) {
            return Family.LEAVES;
        }
        if (isCropPath(path, tokens)) {
            return Family.CROP;
        }
        if (tokens.contains("sapling")) {
            return Family.SAPLING;
        }
        if (tokens.contains("mushroom") || tokens.contains("fungus")) {
            return Family.MUSHROOM;
        }
        if (tokens.contains("cactus")) {
            return Family.CACTUS;
        }
        if (tokens.contains("lily") && path.contains("lily_pad")
                || tokens.contains("seagrass") || tokens.contains("kelp") || tokens.contains("vine")
                || tokens.contains("fern") || tokens.contains("bush") || tokens.contains("roots")
                || tokens.contains("sprout") || tokens.contains("grass") && (tokens.contains("tall")
                || tokens.contains("short"))) {
            return Family.PLANT;
        }
        if (tokens.contains("flower") || tokens.contains("tulip") || tokens.contains("poppy")
                || tokens.contains("dandelion") || tokens.contains("orchid") || tokens.contains("allium")
                || tokens.contains("bluet") || tokens.contains("daisy") || tokens.contains("cornflower")
                || tokens.contains("rose") || tokens.contains("peony") || tokens.contains("lilac")
                || tokens.contains("sunflower") || tokens.contains("pitcher") || tokens.contains("torchflower")
                || tokens.contains("lily_of")) {
            return Family.FLOWER;
        }
        if (tokens.contains("jukebox") || tokens.contains("record_player")) {
            return Family.JUXEBOX;
        }
        if (tokens.contains("chest") || tokens.contains("crate") || tokens.contains("locker")) {
            return Family.CHEST;
        }
        if (tokens.contains("barrel") || tokens.contains("cask")) {
            return Family.BARREL;
        }
        if (tokens.contains("brittle") && tokens.contains("ice")) {
            return Family.BRITTLE_ICE;
        }
        if (tokens.contains("frosted") && tokens.contains("ice")) {
            return Family.FROSTED_ICE;
        }
        if (tokens.contains("blue") && tokens.contains("ice")) {
            return Family.BLUE_ICE;
        }
        if (tokens.contains("packed") && tokens.contains("ice")) {
            return Family.PACKED_ICE;
        }
        if (tokens.contains("icicle")) {
            return Family.ICICLE;
        }
        if (tokens.contains("crystal")) {
            return Family.CRYSTAL;
        }
        if (tokens.contains("amethyst")) {
            return Family.AMETHYST;
        }
        if (tokens.contains("ice")) {
            return Family.ICE;
        }
        if (tokens.contains("snow")) {
            return tokens.contains("brick") || tokens.contains("bricks") ? Family.SNOW_BRICKS : Family.SNOW;
        }
        if (tokens.contains("sulfur") || tokens.contains("brimstone")) {
            return Family.SULFUR;
        }
        if (tokens.contains("calcite")) {
            return Family.CALCITE;
        }
        if (tokens.contains("soulshale") || tokens.contains("soul")) {
            return Family.SOULSHALE;
        }
        if (tokens.contains("ore")) {
            return Family.ORE;
        }
        if (tokens.contains("bed")) {
            return Family.BED;
        }
        if (tokens.contains("banner")) {
            return Family.BANNER;
        }
        if (dyeColorOrNull(path) != null && !tokens.contains("sand") && !tokens.contains("sandstone")) {
            return Family.COLOR;
        }
        if (tokens.contains("log") || tokens.contains("wood") || tokens.contains("stem")
                || tokens.contains("trunk")) {
            if (tokens.contains("plank") || tokens.contains("planks")) {
                return Family.PLANKS;
            }
            return Family.LOG;
        }
        if (tokens.contains("planks") || tokens.contains("plank") || tokens.contains("boarding")) {
            return Family.PLANKS;
        }
        if (tokens.contains("bamboo") && !tokens.contains("planks") && !tokens.contains("mosaic")) {
            return Family.BAMBOO;
        }
        if (tokens.contains("sign") || tokens.contains("door") || tokens.contains("trapdoor")
                || tokens.contains("fence") || tokens.contains("gate") || tokens.contains("button")
                || tokens.contains("pressure") || tokens.contains("carpet")) {
            if (tokens.contains("copper")) {
                return Family.COPPER;
            }
            if (tokens.contains("iron")) {
                return Family.METAL;
            }
            if (tokens.contains("warden") || tokens.contains("steel")) {
                return Family.METAL;
            }
            if (hasWoodToken(path)) {
                return Family.PLANKS;
            }
            if (!(tokens.contains("stone") || tokens.contains("deepslate") || tokens.contains("cobble")
                    || tokens.contains("blackstone") || tokens.contains("tuff") || tokens.contains("basalt"))) {
                return Family.PLANKS;
            }
        }
        if (tokens.contains("copper")) {
            return Family.COPPER;
        }
        if (tokens.contains("tuff")) {
            return Family.TUFF;
        }
        if (tokens.contains("blackstone")) {
            return Family.BLACKSTONE;
        }
        if (tokens.contains("basalt")) {
            return Family.BASALT;
        }
        if (tokens.contains("stone") || tokens.contains("rock")) {
            return tokens.contains("deepslate") ? Family.DEEPSLATE : Family.STONE;
        }
        if (tokens.contains("deepslate")) {
            return Family.DEEPSLATE;
        }
        if (tokens.contains("cobble") || tokens.contains("cobblestone")) {
            return Family.COBBLE;
        }
        if (tokens.contains("gravel") || tokens.contains("pebble")) {
            return Family.GRAVEL;
        }
        if (tokens.contains("sandstone")) {
            return Family.SANDSTONE;
        }
        if (tokens.contains("sand")) {
            return Family.SAND;
        }
        if (tokens.contains("dirt") || tokens.contains("soil") || tokens.contains("mud")
                || tokens.contains("peat")) {
            return Family.DIRT;
        }
        if (tokens.contains("clay") || tokens.contains("terracotta")) {
            return Family.CLAY;
        }
        if (isMetal(id)) {
            return Family.METAL;
        }
        if (path.equals("stone") || tokens.contains("slate") || tokens.contains("basalt")
                || tokens.contains("granite") || tokens.contains("diorite") || tokens.contains("andesite")
                || tokens.contains("tuff") || tokens.contains("marble")) {
            return Family.STONE;
        }
        return Family.FALLBACK;
    }

    static boolean isCropPath(String path, Set<String> tokens) {
        if (tokens.contains("crop") || tokens.contains("wheat") || tokens.contains("carrot")
                || tokens.contains("potato") || tokens.contains("beetroot")) {
            return true;
        }
        return path.contains("melon_stem") || path.contains("pumpkin_stem")
                || path.contains("torchflower_crop") || path.contains("pitcher_crop");
    }

    static boolean hasWoodToken(String path) {
        for (String wood : new String[] {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
                "mangrove", "cherry", "pale_oak", "crimson", "warped", "timber", "bamboo", "wooden"}) {
            if (hasPathWord(path, wood)) {
                return true;
            }
        }
        return false;
    }

    static boolean hasPathWord(String path, String word) {
        if (path.equals(word)) {
            return true;
        }
        return path.startsWith(word + "_") || path.endsWith("_" + word)
                || path.contains("_" + word + "_");
    }

    static Integer dyeColorOrNull(String path) {
        String[][] colors = {
                {"light_blue", "3AB3DA"}, {"light_gray", "9D9D97"},
                {"white", "F9FFFE"}, {"orange", "F9801D"}, {"magenta", "C74EBD"},
                {"yellow", "FED83D"}, {"lime", "80C71F"}, {"pink", "F38BAA"},
                {"gray", "474F52"}, {"cyan", "169C9C"}, {"purple", "8932B8"},
                {"blue", "3C44AA"}, {"brown", "835432"}, {"green", "5E7C16"},
                {"red", "B02E26"}, {"black", "1D1D21"}
        };
        for (String[] entry : colors) {
            if (hasPathWord(path, entry[0])) {
                return Integer.parseInt(entry[1], 16);
            }
        }
        return null;
    }

    static int dyeColor(String path) {
        Integer value = dyeColorOrNull(path);
        return value == null ? 0xD8D8D8 : value;
    }

    static int copperColor(ResourceLocation id) {
        String path = id.path().toLowerCase(Locale.ROOT);
        int base;
        if (hasPathWord(path, "oxidized") || hasPathWord(path, "oxidised")) {
            base = 0x4E9C82;
        } else if (hasPathWord(path, "weathered")) {
            base = 0x6E9C7E;
        } else if (hasPathWord(path, "exposed")) {
            base = 0xA9704F;
        } else {
            base = 0xC57A45;
        }
        if (hasPathWord(path, "waxed")) {
            base = mix(base, 0xFFF0D0, 0.16f);
        }
        return base;
    }

    static int[] leafPalette(ResourceLocation id) {
        String path = id.path().toLowerCase(Locale.ROOT);
        if (hasPathWord(path, "cherry")) {
            return new int[] {0xD98FA4, 0xA95D76, 0xF3BDC9};
        }
        if (hasPathWord(path, "pale_oak")) {
            return new int[] {0x8C9A80, 0x5E6C56, 0xB8C2A6};
        }
        if (hasPathWord(path, "birch")) {
            return new int[] {0x6B9C49, 0x477233, 0x9AC868};
        }
        if (hasPathWord(path, "spruce")) {
            return new int[] {0x3F6B45, 0x274A31, 0x5C8C5E};
        }
        if (hasPathWord(path, "acacia")) {
            return new int[] {0x6E8F3D, 0x4A662A, 0x98B45A};
        }
        if (hasPathWord(path, "crimson")) {
            return new int[] {0x8A3B5A, 0x5F2239, 0xB85C7E};
        }
        if (hasPathWord(path, "warped")) {
            return new int[] {0x3C8C84, 0x28605B, 0x62B8AD};
        }
        return new int[] {0x3F7A32, 0x2A5323, 0x6FA84B};
    }

    static boolean isMetal(ResourceLocation id) {
        Set<String> tokens = tokens(id.path());
        for (String metal : new String[] {"iron", "gold", "golden", "copper", "tin", "silver",
                "bronze", "steel", "aluminum", "aluminium", "lead", "nickel", "platinum", "zinc",
                "titanium", "metal", "ingot"}) {
            if (tokens.contains(metal)) {
                return true;
            }
        }
        return false;
    }

    static int metalColor(ResourceLocation id, long seed) {
        Set<String> tokens = tokens(id.path());
        if (tokens.contains("gold") || tokens.contains("golden")) {
            return 0xE7C34A;
        }
        if (tokens.contains("copper")) {
            return 0xC57A45;
        }
        if (tokens.contains("iron") || tokens.contains("steel")) {
            return 0xB9C0C8;
        }
        if (tokens.contains("silver") || tokens.contains("tin") || tokens.contains("platinum")) {
            return 0xCFD6DE;
        }
        if (tokens.contains("bronze")) {
            return 0xB8874C;
        }
        return mix(0xAEB6C0, 0xD8B56A, (seed & 0xFF) / 255.0f);
    }

    static Family oreBase(ResourceLocation id) {
        Set<String> tokens = tokens(id.path());
        if (tokens.contains("deepslate")) {
            return Family.DEEPSLATE;
        }
        if (tokens.contains("packed") && tokens.contains("ice")) {
            return Family.PACKED_ICE;
        }
        if (tokens.contains("ice")) {
            return Family.ICE;
        }
        if (tokens.contains("soulshale")) {
            return Family.SOULSHALE;
        }
        if (tokens.contains("sand")) {
            return Family.SANDSTONE;
        }
        return Family.STONE;
    }

    static int oreFleckColor(ResourceLocation id) {
        Set<String> tokens = tokens(id.path());
        if (tokens.contains("glacial") || tokens.contains("ice") || tokens.contains("diamond")
                || tokens.contains("crystal")) {
            return 0xA8ECFF;
        }
        if (tokens.contains("sulfur")) {
            return 0xF2E04A;
        }
        if (tokens.contains("coal")) {
            return 0x2C2C30;
        }
        if (tokens.contains("iron")) {
            return 0xD8B392;
        }
        if (tokens.contains("copper")) {
            return 0xE08A52;
        }
        if (tokens.contains("gold")) {
            return 0xF5D34C;
        }
        if (tokens.contains("emerald")) {
            return 0x4BD98A;
        }
        if (tokens.contains("lapis")) {
            return 0x3E5FD6;
        }
        if (tokens.contains("redstone")) {
            return 0xE6463F;
        }
        if (tokens.contains("amethyst") || tokens.contains("purple")) {
            return 0xBC8CF2;
        }
        if (tokens.contains("quartz") || tokens.contains("white")) {
            return 0xF0EDE4;
        }
        return 0xE7C34A;
    }

    // ------------------------------------------------------------------ 方块图案画家


    static int woodColor(long seed) {
        return mix(0x6E4B2E, 0x9A6C40, (seed & 0xFF) / 255.0f);
    }

    static int woodColor(ResourceLocation id, long seed) {
        String path = id.path().toLowerCase(Locale.ROOT);
        int base;
        if (hasPathWord(path, "spruce")) {
            base = 0x6B4F32;
        } else if (hasPathWord(path, "birch")) {
            base = 0xD7C9A3;
        } else if (hasPathWord(path, "jungle")) {
            base = 0x9A7A4A;
        } else if (hasPathWord(path, "acacia")) {
            base = 0xB56A3A;
        } else if (hasPathWord(path, "dark_oak")) {
            base = 0x4A3320;
        } else if (hasPathWord(path, "mangrove")) {
            base = 0x7A463A;
        } else if (hasPathWord(path, "cherry")) {
            base = 0xC98A8E;
        } else if (hasPathWord(path, "pale_oak")) {
            base = 0xB8B0A0;
        } else if (hasPathWord(path, "crimson")) {
            base = 0x7A3B55;
        } else if (hasPathWord(path, "warped")) {
            base = 0x3A8C84;
        } else if (hasPathWord(path, "bamboo")) {
            base = 0xB6C46A;
        } else if (hasPathWord(path, "oak")) {
            base = 0x9C7A4B;
        } else {
            return mix(0x6E4B2E, 0x9A6C40, (seed & 0xFF) / 255.0f);
        }
        float variation = (((seed >>> 8) & 0xFF) / 255.0f - 0.5f) * 0.16f;
        return variation >= 0.0f ? mix(base, 0xFFFFFF, variation) : shade(base, 1.0f + variation);
    }

}
