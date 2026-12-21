package dev.modvoxel.client.audio.synth;

import java.util.Locale;

/**
 * 关键字/属性分类器将方块 id 映射到 {@link MaterialKind}。规则从特定的交互/液体族到广泛的表面/材料族进行排序，并回退到 {@link MaterialKind#STONE}（或 {@link MaterialKind#WATER} 对于非类型液体）。
 */
final class MaterialClassifier {

    private static final String[] LAVA_WORDS = {"lava", "magma", "molten", "ember", "inferno", "pyro"};
    private static final String[] WATER_WORDS = {"water", "bubble", "tide", "wave", "rain"};
    private static final String[] PORTAL_WORDS = {"portal", "gateway"};
    private static final String[] CHEST_WORDS = {"chest"};
    private static final String[] BARREL_WORDS = {"barrel"};
    private static final String[] FURNACE_WORDS = {"furnace", "smoker"};
    private static final String[] ANVIL_WORDS = {"anvil"};
    private static final String[] BREWING_WORDS = {"brewing_stand", "brewing", "potion", "still"};
    private static final String[] ENCHANTING_WORDS = {"enchanting", "enchant"};
    private static final String[] CROP_WORDS = {
            "crop", "wheat", "carrot", "potato", "beetroot", "nether_wart", "pumpkin_stem", "melon_stem",
            "cocoa", "sweet_berry", "torchflower_crop", "pitcher_crop"};
    private static final String[] LEAVES_WORDS = {"leaves", "leaf"};
    private static final String[] PLANT_WORDS = {
            "sapling", "flower", "fern", "vine", "lily", "seagrass", "kelp", "cactus", "mushroom", "fungus",
            "bush", "tulip", "daisy", "poppy", "orchid", "allium", "cornflower", "azalea", "cane", "blossom",
            "lichen", "roots", "sprouts", "pickle", "dripleaf", "chorus", "moss", "bamboo_sapling", "short_grass",
            "tall_grass", "dead_bush", "hanging_roots", "twisting_vines", "weeping_vines"};
    private static final String[] WOOD_CONTEXT = {
            "log", "wood", "plank", "stem", "fence", "sign", "ladder", "crafting_table", "bookshelf",
            "lectern", "composter", "beehive", "bee_nest", "campfire", "jukebox", "note_block", "door",
            "trapdoor", "chest", "barrel", "bamboo_block", "bamboo_mosaic"};
    private static final String[] METAL_WORDS = {
            "metal", "iron", "gold", "netherite", "chain", "bell", "rail", "lantern", "hopper", "cauldron",
            "grindstone", "smithing", "blast_furnace", "spawner", "beacon", "conduit"};
    private static final String[] SAND_WORDS = {
            "sand", "dirt", "soil", "mud", "clay", "silt", "loam", "farmland", "path", "podzol", "moss_block"};
    private static final String[] SNOW_WORDS = {"snow", "frost", "powder_snow"};
    private static final String[] GLASS_WORDS = {"glass", "crystal", "amethyst"};
    private static final String[] WOOL_WORDS = {"wool", "carpet", "cloth", "fabric"};
    private static final String[] STONE_WORDS = {
            "stone", "cobble", "brick", "tile", "granite", "diorite", "andesite", "basalt", "blackstone",
            "obsidian", "netherrack", "end_stone", "prismarine", "purpur", "dripstone", "sculk", "bedrock",
            "ore", "concrete_powder", "mud_brick", "resin", "bone_block", "shulker"};

    private MaterialClassifier() {
    }

    static MaterialKind classify(String path, boolean liquid) {
        if (path == null) {
            return liquid ? MaterialKind.WATER : MaterialKind.STONE;
        }
        String lower = path.toLowerCase(Locale.ROOT);
        if (matches(lower, LAVA_WORDS)) {
            return MaterialKind.LAVA;
        }
        if (matches(lower, PORTAL_WORDS)) {
            return MaterialKind.PORTAL;
        }
        if (lower.contains("copper_chest")) {
            return MaterialKind.COPPER_CHEST;
        }
        if (matches(lower, CHEST_WORDS)) {
            return MaterialKind.CHEST;
        }
        if (matches(lower, BARREL_WORDS)) {
            return MaterialKind.BARREL;
        }
        if (matches(lower, FURNACE_WORDS)) {
            return MaterialKind.FURNACE;
        }
        if (matches(lower, ANVIL_WORDS)) {
            return MaterialKind.ANVIL;
        }
        if (matches(lower, BREWING_WORDS)) {
            return MaterialKind.BREWING;
        }
        if (matches(lower, ENCHANTING_WORDS)) {
            return MaterialKind.ENCHANTING;
        }
        if (lower.contains("trapdoor")) {
            return MaterialKind.TRAPDOOR;
        }
        if (lower.contains("door")) {
            return MaterialKind.DOOR;
        }
        if (matches(lower, CROP_WORDS)) {
            return MaterialKind.CROP;
        }
        if (matches(lower, LEAVES_WORDS)) {
            return MaterialKind.LEAVES;
        }
        if (lower.contains("bamboo")) {
            return lower.contains("sapling") ? MaterialKind.PLANT : MaterialKind.BAMBOO;
        }
        if (matches(lower, PLANT_WORDS)) {
            return MaterialKind.PLANT;
        }
        if (lower.contains("grass_block") || lower.contains("grass_path")
                || lower.contains("mycelium")) {
            return MaterialKind.GRASS;
        }
        if (lower.contains("copper")) {
            return MaterialKind.COPPER;
        }
        if (lower.contains("deepslate")) {
            return MaterialKind.DEEPSLATE;
        }
        if (lower.contains("tuff")) {
            return MaterialKind.TUFF;
        }
        if (lower.contains("calcite")) {
            return MaterialKind.CALCITE;
        }
        if (lower.contains("ice")) {
            return MaterialKind.ICE;
        }
        if (matches(lower, SNOW_WORDS)) {
            return MaterialKind.SNOW;
        }
        if (matches(lower, GLASS_WORDS)) {
            return MaterialKind.GLASS;
        }
        if (matches(lower, WOOL_WORDS)) {
            return MaterialKind.WOOL;
        }
        if (lower.contains("terracotta") || lower.contains("glazed")) {
            return MaterialKind.TERRACOTTA;
        }
        if (lower.contains("concrete")) {
            return MaterialKind.CONCRETE;
        }
        if (lower.contains("gravel")) {
            return MaterialKind.GRAVEL;
        }
        if (matches(lower, METAL_WORDS)) {
            return MaterialKind.METAL;
        }
        if (matches(lower, SAND_WORDS)) {
            return MaterialKind.SAND;
        }
        MaterialKind species = woodSpecies(lower);
        if (species != null && matches(lower, WOOD_CONTEXT)) {
            return species;
        }
        if (matches(lower, WOOD_CONTEXT)) {
            return MaterialKind.WOOD;
        }
        if (matches(lower, WATER_WORDS) || liquid) {
            return MaterialKind.WATER;
        }
        if (matches(lower, STONE_WORDS)) {
            return MaterialKind.STONE;
        }
        return liquid ? MaterialKind.WATER : MaterialKind.STONE;
    }

    private static MaterialKind woodSpecies(String path) {
        if (path.contains("dark_oak")) {
            return MaterialKind.DARK_OAK;
        }
        if (path.contains("pale_oak")) {
            return MaterialKind.PALE_OAK;
        }
        if (path.contains("spruce")) {
            return MaterialKind.SPRUCE;
        }
        if (path.contains("birch")) {
            return MaterialKind.BIRCH;
        }
        if (path.contains("jungle")) {
            return MaterialKind.JUNGLE;
        }
        if (path.contains("acacia")) {
            return MaterialKind.ACACIA;
        }
        if (path.contains("cherry")) {
            return MaterialKind.CHERRY;
        }
        if (path.contains("crimson")) {
            return MaterialKind.CRIMSON;
        }
        if (path.contains("warped")) {
            return MaterialKind.WARPED;
        }
        if (path.contains("poplar")) {
            return MaterialKind.POPLAR;
        }
        if (path.contains("bamboo")) {
            return MaterialKind.BAMBOO;
        }
        if (path.contains("oak")) {
            return MaterialKind.OAK;
        }
        return null;
    }

    private static boolean matches(String path, String[] words) {
        for (String word : words) {
            if (path.contains(word)) {
                return true;
            }
        }
        return false;
    }
}
