package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.ContentRecipes;
import dev.modvoxel.mods.kit.ContentRegistrations;

import java.util.List;
import java.util.Map;

/** 铁/铜工具和盔甲套装及其制作和烹饪配方。 */
final class ExpandedEquipment {

    private static final String NS = BaseMod.NAMESPACE;
    private static final int SMELT_COOK_TICKS = 200;

    private ExpandedEquipment() {
    }

    static void register(ModContext context) {
        registerToolSet(context, "iron", 250, 6.0f, 5.0f, 4.0f, 1.5f);
        registerToolSet(context, "copper", 190, 5.0f, 4.0f, 3.0f, 1.2f);
        registerArmorSet(context, "iron", 165, 240, 225, 195, 2, 6, 5, 2);
        registerArmorSet(context, "copper", 100, 140, 125, 90, 2, 5, 4, 1);

        ContentRegistrations.recipe(context, NS, "chest", new ShapedRecipe(
                List.of("PPP", "P P", "PPP"),
                Map.of('P', new TagIngredient(BaseMod.PLANKS)),
                id("chest"), 1));
        ContentRegistrations.recipe(context, NS, "furnace", new ShapedRecipe(
                List.of("CCC", "C C", "CCC"),
                Map.of('C', ItemIngredient.of(id("cobblestone"))),
                id("furnace"), 1));

        for (String material : List.of("iron", "copper")) {
            ItemIngredient ingot = ItemIngredient.of(id(material + "_ingot"));
            ContentRegistrations.recipe(context, NS, material + "_pickaxe", new ShapedRecipe(
                    List.of("XXX", " T ", " T "),
                    Map.of('X', ingot, 'T', new TagIngredient(BaseMod.STICKS)),
                    id(material + "_pickaxe"), 1));
            ContentRegistrations.recipe(context, NS, material + "_axe", new ShapedRecipe(
                    List.of("XX", "XT", " T"),
                    Map.of('X', ingot, 'T', new TagIngredient(BaseMod.STICKS)),
                    id(material + "_axe"), 1));
            ContentRegistrations.recipe(context, NS, material + "_shovel", new ShapedRecipe(
                    List.of("X", "T", "T"),
                    Map.of('X', ingot, 'T', new TagIngredient(BaseMod.STICKS)),
                    id(material + "_shovel"), 1));
            ContentRegistrations.recipe(context, NS, material + "_sword", new ShapedRecipe(
                    List.of("X", "X", "T"),
                    Map.of('X', ingot, 'T', new TagIngredient(BaseMod.STICKS)),
                    id(material + "_sword"), 1));
            ContentRegistrations.recipe(context, NS, material + "_helmet", new ShapedRecipe(
                    List.of("XXX", "X X"),
                    Map.of('X', ingot), id(material + "_helmet"), 1));
            ContentRegistrations.recipe(context, NS, material + "_chestplate", new ShapedRecipe(
                    List.of("X X", "XXX", "XXX"),
                    Map.of('X', ingot), id(material + "_chestplate"), 1));
            ContentRegistrations.recipe(context, NS, material + "_leggings", new ShapedRecipe(
                    List.of("XXX", "X X", "X X"),
                    Map.of('X', ingot), id(material + "_leggings"), 1));
            ContentRegistrations.recipe(context, NS, material + "_boots", new ShapedRecipe(
                    List.of("X X", "X X"),
                    Map.of('X', ingot), id(material + "_boots"), 1));
        }

        cooking(context, "smelt_raw_iron", "raw_iron", "iron_ingot", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "smelt_iron_ore", "iron_ore", "iron_ingot", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "smelt_deepslate_iron_ore", "deepslate_iron_ore", "iron_ingot", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "blast_iron_ore", "iron_ore", "iron_ingot", 100, CookingMethod.BLASTING);
        cooking(context, "smelt_raw_copper", "raw_copper", "copper_ingot", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "smelt_copper_ore", "copper_ore", "copper_ingot", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "smelt_deepslate_copper_ore", "deepslate_copper_ore", "copper_ingot", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "smelt_raw_gold", "raw_gold", "gold_ingot", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "smelt_gold_ore", "gold_ore", "gold_ingot", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "smelt_deepslate_gold_ore", "deepslate_gold_ore", "gold_ingot", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "smelt_sand_glass", "sand", "glass", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "smelt_cobblestone_stone", "cobblestone", "stone", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "smelt_log_charcoal", "oak_log", "charcoal", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "cooked_beef", "beef", "cooked_beef", SMELT_COOK_TICKS, CookingMethod.SMELTING);
        cooking(context, "smoke_beef", "beef", "cooked_beef", 100, CookingMethod.SMOKING);
    }

    private static void registerToolSet(
            ModContext context, String material, int durability,
            float pickaxeSpeed, float axeSpeed, float shovelSpeed, float swordSpeed) {
        ContentRegistrations.tool(context, NS, material + "_pickaxe", durability, ToolClass.PICKAXE, pickaxeSpeed);
        ContentRegistrations.tool(context, NS, material + "_axe", durability, ToolClass.AXE, axeSpeed);
        ContentRegistrations.tool(context, NS, material + "_shovel", durability, ToolClass.SHOVEL, shovelSpeed);
        ContentRegistrations.tool(context, NS, material + "_sword", durability, ToolClass.SWORD, swordSpeed);
    }

    private static void registerArmorSet(
            ModContext context, String material,
            int helmetDurability, int chestplateDurability, int leggingsDurability, int bootsDurability,
            int helmetPoints, int chestplatePoints, int leggingsPoints, int bootsPoints) {
        registerArmor(context, material + "_helmet", EquipmentSlot.HEAD, helmetPoints, helmetDurability);
        registerArmor(context, material + "_chestplate", EquipmentSlot.CHEST, chestplatePoints, chestplateDurability);
        registerArmor(context, material + "_leggings", EquipmentSlot.LEGS, leggingsPoints, leggingsDurability);
        registerArmor(context, material + "_boots", EquipmentSlot.FEET, bootsPoints, bootsDurability);
    }

    private static void registerArmor(
            ModContext context, String path, EquipmentSlot slot, int points, int durability) {
        RegistryKey<Item> key = context.registries().register(Registries.ITEM, id(path), new Item(
                ItemSettings.builder()
                        .maxStackSize(1)
                        .maxDamage(durability)
                        .equipmentSlot(slot)
                        .armorPoints(points)
                        .armorToughness(0.0)
                        .build()));
        context.registries().tags().bind(slot.tag(), key);
    }

    private static void cooking(
            ModContext context, String path, String ingredient, String result, int ticks, CookingMethod method) {
        ContentRegistrations.recipe(context, NS, path,
                ContentRecipes.cooking(id(ingredient), id(result), 1, ticks, method));
    }

    private static ResourceLocation id(String path) {
        return ContentIds.id(NS, path);
    }
}
