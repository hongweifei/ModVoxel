package dev.modvoxel.mods.stone;

import dev.modvoxel.mods.kit.ContentCatalog;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 协调石头、土壤、矿石、深板岩、凝灰岩、滴水石、黑石、玄武岩、砂岩、海晶石、紫珀、紫水晶、浮渣和矿物家族注册。
 */
final class StoneContent {

    static final Map<String, List<String>> BLOCK_TAGS = new LinkedHashMap<>();
    static final Map<String, List<String>> ITEM_TAGS = new LinkedHashMap<>();
    static final List<String> ALL_SLABS = new ArrayList<>();
    static final List<String> ALL_STAIRS = new ArrayList<>();
    static final List<String> ALL_WALLS = new ArrayList<>();
    static final List<String> ALL_STONE_LIKE = new ArrayList<>();
    static final List<String> ALL_ORES = new ArrayList<>();
    static final List<String> ALL_STONE_ORES = new ArrayList<>();
    static final List<String> ALL_DEEPSLATE_ORES = new ArrayList<>();

    private StoneContent() {
    }

    static void register(ContentCatalog catalog) {
        BLOCK_TAGS.clear();
        ITEM_TAGS.clear();
        ALL_SLABS.clear();
        ALL_STAIRS.clear();
        ALL_WALLS.clear();
        ALL_STONE_LIKE.clear();
        ALL_ORES.clear();
        ALL_STONE_ORES.clear();
        ALL_DEEPSLATE_ORES.clear();
        for (String tag : List.of("stairs", "slabs", "walls", "stone_bricks", "base_stone_overworld",
                "base_stone_nether", "dirt", "sand", "smelts_to_glass", "dripstone_replaceable_blocks",
                "stone_ore_replaceables", "deepslate_ore_replaceables", "height_specific_ore_replaceables",
                "mineable/pickaxe", "mineable/shovel", "needs_stone_tool", "needs_iron_tool",
                "needs_diamond_tool", "incorrect_for_wooden_tool", "incorrect_for_stone_tool",
                "incorrect_for_iron_tool", "incorrect_for_diamond_tool", "incorrect_for_gold_tool",
                "incorrect_for_netherite_tool", "incorrect_for_copper_tool", "stone_pressure_plates",
                "stone_buttons", "buttons", "pressure_plates", "ores", "coal_ores", "iron_ores",
                "copper_ores", "gold_ores", "diamond_ores", "redstone_ores", "lapis_ores",
                "emerald_ores", "ice")) {
            BLOCK_TAGS.put(tag, new ArrayList<>());
        }
        for (String tag : List.of("stairs", "slabs", "walls", "stone_bricks", "dirt", "sand",
                "smelts_to_glass", "stone_tool_materials", "stone_crafting_materials",
                "mineable/pickaxe", "mineable/shovel", "stone_buttons", "stone_pressure_plates",
                "buttons", "pressure_plates", "ores", "coal_ores", "iron_ores", "copper_ores",
                "gold_ores", "diamond_ores", "redstone_ores", "lapis_ores", "emerald_ores", "ice")) {
            ITEM_TAGS.put(tag, new ArrayList<>());
        }

        StoneTables tables = StoneTables.load(catalog.context().resources());
        StoneSoilAndOreContent.registerSoil(catalog);
        StoneSoilAndOreContent.registerMineralBlocks(catalog);
        StoneSoilAndOreContent.registerOres(catalog, tables);
        StoneFamilyContent.registerStoneFamilies(catalog, tables);
        StoneDeepslateContent.registerDeepslate(catalog, tables);
        StoneDeepslateContent.registerTuff(catalog);
        StoneMiscContent.registerDripstoneAndIce(catalog);
        StoneMiscContent.registerBlackstoneBasalt(catalog, tables);
        StoneMiscContent.registerSandstone(catalog, tables);
        StoneMiscContent.registerMiscStone(catalog);
        StoneTagContent.bindTags(catalog, tables);
    }
}
