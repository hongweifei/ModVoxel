package dev.modvoxel.mods.tools;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
import java.util.List;

/** 工具内容部分。 */
final class ToolsEquipmentContent {

    private ToolsEquipmentContent() {
    }

    static void registerToolsAndArmor(ContentCatalog catalog, ToolsTables tables) {
        catalog.ensureItem("leather", null);
        catalog.ensureItem("iron_nugget", null);
        // 材料工具组。现有的石/铁/铜工具由幂等配方保留。
        for (ToolsTables.ToolSetRow row : tables.toolSets()) {
            toolSet(catalog, row.material(), row.durability(), row.pickaxeSpeed(),
                    row.axeSpeed(), row.shovelSpeed(), row.hoeSpeed(), row.swordSpeed(), row.ingredient());
        }
        for (ToolsTables.ArmorSetRow row : tables.armorSets()) {
            armorSet(catalog, row.material(), row.helmetDurability(), row.chestDurability(),
                    row.legsDurability(), row.bootsDurability(), row.helmetPoints(),
                    row.chestPoints(), row.legsPoints(), row.bootsPoints(), row.toughness(),
                    row.ingredient());
        }

        catalog.ensureItem("shears", item -> item.maxStackSize(1).maxDamage(238));
        catalog.registerRecipe("shears", new ShapedRecipe(
                List.of(" I", "I "),
                Map.of('I', ItemIngredient.of(catalog.id("iron_ingot"))),
                catalog.id("shears"), 1));
        catalog.ensureItem("flint_and_steel", item -> item.maxStackSize(1).maxDamage(64));
        catalog.registerRecipe("flint_and_steel", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("iron_ingot")),
                        ItemIngredient.of(catalog.id("flint"))),
                catalog.id("flint_and_steel"), 1));
        catalog.ensureItem("fishing_rod", item -> item.maxStackSize(1).maxDamage(64));
        catalog.registerRecipe("fishing_rod", new ShapedRecipe(
                List.of("  S", " ST", "S T"),
                Map.of('S', new TagIngredient(ContentIds.STICKS),
                        'T', ItemIngredient.of(catalog.id("string"))),
                catalog.id("fishing_rod"), 1));
        catalog.ensureItem("bow", item -> item.maxStackSize(1).maxDamage(384));
        catalog.registerRecipe("bow", new ShapedRecipe(
                List.of(" ST", "S T", " ST"),
                Map.of('S', new TagIngredient(ContentIds.STICKS),
                        'T', ItemIngredient.of(catalog.id("string"))),
                catalog.id("bow"), 1));
        catalog.ensureItem("arrow", null);
        catalog.registerRecipe("arrow", new ShapedRecipe(
                List.of("F", "S", "E"),
                Map.of('F', ItemIngredient.of(catalog.id("flint")),
                        'S', new TagIngredient(ContentIds.STICKS),
                        'E', ItemIngredient.of(catalog.id("feather"))),
                catalog.id("arrow"), 4));
        catalog.ensureItem("shield", item -> item.maxStackSize(1).maxDamage(336));
        catalog.registerRecipe("shield", new ShapedRecipe(
                List.of("PIP", "PPP", " P "),
                Map.of('P', new TagIngredient(ContentIds.PLANKS),
                        'I', ItemIngredient.of(catalog.id("iron_ingot"))),
                catalog.id("shield"), 1));
        ToolsTags.ITEM_TAGS.get("arrows").add("arrow");
    }

    private static void toolSet(ContentCatalog catalog, String material, int durability, float pickaxeSpeed,
            float axeSpeed, float shovelSpeed, float hoeSpeed, float swordSpeed, String ingredientPath) {
        String prefix = material;
        if (material.endsWith("_extra")) {
            prefix = material.substring(0, material.length() - "_extra".length());
        }
        boolean extra = material.endsWith("_extra");
        registerToolItem(catalog, prefix + "_pickaxe", durability, ToolClass.PICKAXE, pickaxeSpeed, extra);
        registerToolItem(catalog, prefix + "_axe", durability, ToolClass.AXE, axeSpeed, extra);
        registerToolItem(catalog, prefix + "_shovel", durability, ToolClass.SHOVEL, shovelSpeed, extra);
        registerToolItem(catalog, prefix + "_hoe", durability, ToolClass.HOE, hoeSpeed, extra);
        registerToolItem(catalog, prefix + "_sword", durability, ToolClass.SWORD, swordSpeed, extra);
        if (!catalog.hasItem(ingredientPath)) {
            return;
        }
        Ingredient ingredient = ingredientPath.equals("planks")
                ? new TagIngredient(ContentIds.PLANKS)
                : ItemIngredient.of(catalog.id(ingredientPath));
        Map<Character, Ingredient> keys = Map.of('X', ingredient, 'T', new TagIngredient(ContentIds.STICKS));
        catalog.registerRecipe(prefix + "_pickaxe", new ShapedRecipe(
                List.of("XXX", " T ", " T "), keys, catalog.id(prefix + "_pickaxe"), 1));
        catalog.registerRecipe(prefix + "_axe", new ShapedRecipe(
                List.of("XX", "XT", " T"), keys, catalog.id(prefix + "_axe"), 1));
        catalog.registerRecipe(prefix + "_shovel", new ShapedRecipe(
                List.of("X", "T", "T"), keys, catalog.id(prefix + "_shovel"), 1));
        catalog.registerRecipe(prefix + "_hoe", new ShapedRecipe(
                List.of("XX", " T", " T"), keys, catalog.id(prefix + "_hoe"), 1));
        catalog.registerRecipe(prefix + "_sword", new ShapedRecipe(
                List.of("X", "X", "T"), keys, catalog.id(prefix + "_sword"), 1));
    }

    private static void registerToolItem(ContentCatalog catalog, String path, int durability, ToolClass toolClass,
            float speed, boolean keepExisting) {
        if (catalog.hasItem(path)) {
            return;
        }
        catalog.context().registries().register(dev.modvoxel.api.registry.Registries.ITEM,
                catalog.id(path), new dev.modvoxel.api.content.Item(
                        dev.modvoxel.api.content.ItemSettings.builder()
                                .maxStackSize(1).maxDamage(durability)
                                .tool(new ToolSpec(toolClass, speed)).build()));
    }

    private static void armorSet(ContentCatalog catalog, String material, int helmetDurability,
            int chestDurability, int legsDurability, int bootsDurability, int helmetPoints, int chestPoints,
            int legsPoints, int bootsPoints, double toughness, String ingredientPath) {
        registerArmor(catalog, material, "helmet", EquipmentSlot.HEAD, helmetPoints, toughness, helmetDurability,
                ingredientPath);
        registerArmor(catalog, material, "chestplate", EquipmentSlot.CHEST, chestPoints, toughness, chestDurability,
                ingredientPath);
        registerArmor(catalog, material, "leggings", EquipmentSlot.LEGS, legsPoints, toughness, legsDurability,
                ingredientPath);
        registerArmor(catalog, material, "boots", EquipmentSlot.FEET, bootsPoints, toughness, bootsDurability,
                ingredientPath);
    }

    private static void registerArmor(ContentCatalog catalog, String material, String piece, EquipmentSlot slot,
            int points, double toughness, int durability, String ingredientPath) {
        String path = material + "_" + piece;
        if (!catalog.hasItem(path)) {
            var key = catalog.context().registries().register(dev.modvoxel.api.registry.Registries.ITEM,
                    catalog.id(path), new dev.modvoxel.api.content.Item(
                            dev.modvoxel.api.content.ItemSettings.builder()
                                    .maxStackSize(1).maxDamage(durability).equipmentSlot(slot)
                                    .armorPoints(points).armorToughness(toughness).build()));
            catalog.context().registries().tags().bind(slot.tag(), key);
        }
        if (!catalog.hasItem(ingredientPath)) {
            return;
        }
        Ingredient ingredient = ingredientPath.equals("planks")
                ? new TagIngredient(ContentIds.PLANKS)
                : ItemIngredient.of(catalog.id(ingredientPath));
        List<String> pattern = switch (piece) {
            case "helmet" -> List.of("XXX", "X X");
            case "chestplate" -> List.of("X X", "XXX", "XXX");
            case "leggings" -> List.of("XXX", "X X", "X X");
            case "boots" -> List.of("X X", "X X");
            default -> throw new IllegalArgumentException("Unknown armour piece " + piece);
        };
        catalog.registerRecipe(path, new ShapedRecipe(pattern, Map.of('X', ingredient),
                catalog.id(path), 1));
    }

}
