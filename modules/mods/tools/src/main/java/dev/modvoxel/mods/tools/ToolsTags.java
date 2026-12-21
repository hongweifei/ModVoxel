package dev.modvoxel.mods.tools;

import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.content.ToolSpec;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 工具内容系列的共享标签/类别收集器。 */
final class ToolsTags {

    static final List<String> ALL_FLOWERS = new ArrayList<>();
    static final List<String> ALL_CROPS = new ArrayList<>();
    static final List<String> ALL_PLANTS = new ArrayList<>();
    static final List<String> ALL_SMALL_FLOWERS = new ArrayList<>();
    static final List<String> ALL_TALL_FLOWERS = new ArrayList<>();
    static final Map<String, List<String>> ITEM_TAGS = new LinkedHashMap<>();
    static final Map<String, List<String>> BLOCK_TAGS = new LinkedHashMap<>();

    private ToolsTags() {
    }

    static void reset() {
        ALL_FLOWERS.clear();
        ALL_CROPS.clear();
        ALL_PLANTS.clear();
        ALL_SMALL_FLOWERS.clear();
        ALL_TALL_FLOWERS.clear();
        ITEM_TAGS.clear();
        BLOCK_TAGS.clear();
        for (String tag : List.of("axes", "pickaxes", "shovels", "hoes", "swords", "head_armor",
                "chest_armor", "leg_armor", "foot_armor", "arrows", "flowers", "small_flowers",
                "tall_flowers", "saplings", "leaves", "crops", "seeds", "coals", "beacon_payment_items")) {
            ITEM_TAGS.put(tag, new ArrayList<>());
        }
        for (String tag : List.of("crops", "flowers", "small_flowers", "tall_flowers", "maintains_farmland",
                "climbable", "bars", "lanterns", "campfires", "anvil", "mineable/axe", "mineable/hoe",
                "mineable/pickaxe", "mineable/shovel", "beacon_base_blocks", "enchantment_power_provider",
                "flowers")) {
            BLOCK_TAGS.put(tag, new ArrayList<>());
        }
    }

    static void bindTags(ContentCatalog catalog) {
        BLOCK_TAGS.get("crops").addAll(ALL_CROPS);
        BLOCK_TAGS.get("flowers").addAll(ALL_FLOWERS);
        BLOCK_TAGS.get("small_flowers").addAll(ALL_SMALL_FLOWERS);
        BLOCK_TAGS.get("tall_flowers").addAll(ALL_TALL_FLOWERS);
        ITEM_TAGS.get("flowers").addAll(ALL_FLOWERS);
        BLOCK_TAGS.get("beacon_base_blocks").addAll(catalog.existingBlocks("iron_block", "gold_block",
                "diamond_block", "emerald_block", "netherite_block"));
        ITEM_TAGS.get("beacon_payment_items").addAll(catalog.existingItems("iron_ingot", "gold_ingot", "diamond",
                "emerald", "netherite_ingot"));
        ITEM_TAGS.get("coals").addAll(catalog.existingItems("coal", "charcoal"));
        ITEM_TAGS.get("crops").addAll(catalog.existingItems("wheat", "wheat_seeds", "carrot", "potato",
                "beetroot", "beetroot_seeds", "melon", "pumpkin", "melon_slice", "sweet_berries"));
        ITEM_TAGS.get("axes").addAll(catalog.existingItems("wooden_axe", "stone_axe", "iron_axe", "copper_axe",
                "golden_axe", "diamond_axe", "netherite_axe"));
        ITEM_TAGS.get("pickaxes").addAll(catalog.existingItems("wooden_pickaxe", "stone_pickaxe", "iron_pickaxe",
                "copper_pickaxe", "golden_pickaxe", "diamond_pickaxe", "netherite_pickaxe"));
        ITEM_TAGS.get("shovels").addAll(catalog.existingItems("wooden_shovel", "stone_shovel", "iron_shovel",
                "copper_shovel", "golden_shovel", "diamond_shovel", "netherite_shovel"));
        ITEM_TAGS.get("hoes").addAll(catalog.existingItems("wooden_hoe", "stone_hoe", "iron_hoe", "copper_hoe",
                "golden_hoe", "diamond_hoe", "netherite_hoe"));
        ITEM_TAGS.get("swords").addAll(catalog.existingItems("wooden_sword", "stone_sword", "iron_sword",
                "copper_sword", "golden_sword", "diamond_sword", "netherite_sword"));
        ITEM_TAGS.get("head_armor").addAll(catalog.existingItems("leather_helmet", "chainmail_helmet",
                "iron_helmet", "copper_helmet", "golden_helmet", "diamond_helmet", "netherite_helmet"));
        ITEM_TAGS.get("chest_armor").addAll(catalog.existingItems("leather_chestplate", "chainmail_chestplate",
                "iron_chestplate", "copper_chestplate", "golden_chestplate", "diamond_chestplate",
                "netherite_chestplate"));
        ITEM_TAGS.get("leg_armor").addAll(catalog.existingItems("leather_leggings", "chainmail_leggings",
                "iron_leggings", "copper_leggings", "golden_leggings", "diamond_leggings",
                "netherite_leggings"));
        ITEM_TAGS.get("foot_armor").addAll(catalog.existingItems("leather_boots", "chainmail_boots",
                "iron_boots", "copper_boots", "golden_boots", "diamond_boots", "netherite_boots"));
        for (Map.Entry<String, List<String>> entry : BLOCK_TAGS.entrySet()) {
            catalog.bindBlockTag(entry.getKey(), entry.getValue());
        }
        for (Map.Entry<String, List<String>> entry : ITEM_TAGS.entrySet()) {
            catalog.bindItemTag(entry.getKey(), entry.getValue());
        }
    }
}
