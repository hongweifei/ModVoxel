package dev.modvoxel.mods.stone;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.StonecuttingRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import static dev.modvoxel.mods.stone.StoneContent.*;
import static dev.modvoxel.mods.stone.StoneFamilySupport.*;

/** 石材含量部分。 */
final class StoneTagContent {

    private StoneTagContent() {
    }

    static void bindTags(ContentCatalog catalog) {
        BLOCK_TAGS.get("stone_bricks").addAll(catalog.existingBlocks("stone_bricks", "mossy_stone_bricks",
                "cracked_stone_bricks", "chiseled_stone_bricks"));
        BLOCK_TAGS.get("base_stone_overworld").addAll(catalog.existingBlocks("stone", "granite", "diorite",
                "andesite", "deepslate", "tuff"));
        BLOCK_TAGS.get("stone_ore_replaceables").add("stone");
        BLOCK_TAGS.get("deepslate_ore_replaceables").add("deepslate");
        BLOCK_TAGS.get("height_specific_ore_replaceables").addAll(catalog.existingBlocks("stone", "deepslate",
                "tuff"));
        BLOCK_TAGS.get("ores").addAll(ALL_ORES);
        catalog.bindBlockTag("stone_ores", ALL_STONE_ORES);
        catalog.bindBlockTag("deepslate_ores", ALL_DEEPSLATE_ORES);
        catalog.bindItemTag("stone_ores", ALL_STONE_ORES);
        catalog.bindItemTag("deepslate_ores", ALL_DEEPSLATE_ORES);
        for (String ore : List.of("coal_ore", "iron_ore", "copper_ore", "gold_ore", "diamond_ore",
                "redstone_ore", "lapis_ore", "emerald_ore")) {
            String tagPrefix = ore.substring(0, ore.length() - "_ore".length());
            List<String> ores = List.of(ore, "deepslate_" + ore);
            BLOCK_TAGS.get(tagPrefix + "_ores").addAll(catalog.existingBlocks(ores.toArray(String[]::new)));
            ITEM_TAGS.get(tagPrefix + "_ores").addAll(catalog.existingBlocks(ores.toArray(String[]::new)));
        }
        ITEM_TAGS.get("ores").addAll(ALL_ORES);
        ITEM_TAGS.get("stone_bricks").addAll(catalog.existingBlocks("stone_bricks", "mossy_stone_bricks",
                "cracked_stone_bricks", "chiseled_stone_bricks"));
        ITEM_TAGS.get("stone_tool_materials").addAll(catalog.existingBlocks("cobblestone", "stone"));
        ITEM_TAGS.get("stone_crafting_materials").addAll(catalog.existingBlocks("cobblestone", "stone"));
        ITEM_TAGS.get("stairs").addAll(ALL_STAIRS);
        ITEM_TAGS.get("slabs").addAll(ALL_SLABS);
        ITEM_TAGS.get("walls").addAll(ALL_WALLS);
        for (Map.Entry<String, List<String>> entry : BLOCK_TAGS.entrySet()) {
            catalog.bindBlockTag(entry.getKey(), entry.getValue());
        }
        catalog.bindBlockTag("stairs", ALL_STAIRS);
        catalog.bindBlockTag("slabs", ALL_SLABS);
        catalog.bindBlockTag("walls", ALL_WALLS);
        catalog.bindBlockTag("mineable/pickaxe", ALL_STONE_LIKE);
        catalog.bindItemTag("stairs", ALL_STAIRS);
        catalog.bindItemTag("slabs", ALL_SLABS);
        catalog.bindItemTag("walls", ALL_WALLS);
        catalog.bindItemTag("mineable/pickaxe", ALL_STONE_LIKE);
        for (Map.Entry<String, List<String>> entry : ITEM_TAGS.entrySet()) {
            catalog.bindItemTag(entry.getKey(), entry.getValue());
        }
    }
}
