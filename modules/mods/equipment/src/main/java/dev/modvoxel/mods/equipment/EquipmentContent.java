package dev.modvoxel.mods.equipment;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Enchantment;
import dev.modvoxel.api.content.EnchantmentRarity;
import dev.modvoxel.api.content.EnchantmentSettings;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.content.ToolSpec;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.MigratedContent;
import dev.modvoxel.api.content.ShapelessRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 工具、武器、盔甲、装备配方和装备附魔。 */
final class EquipmentContent {
    private static final List<String> TOOLS = new ArrayList<>();
    private static final List<String> ARMOR = new ArrayList<>();

    private EquipmentContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        registerToolSet(context, catalog, "wooden", 60, 2.0f, 2.0f, 2.0f, 2.0f, 1.0f, "planks");
        registerToolSet(context, catalog, "golden", 32, 12.0f, 12.0f, 12.0f, 12.0f, 4.0f, "gold_ingot");
        registerToolSet(context, catalog, "diamond", 1561, 8.0f, 8.0f, 8.0f, 8.0f, 4.0f, "diamond");
        registerToolSet(context, catalog, "netherite", 2031, 9.0f, 9.0f, 9.0f, 9.0f, 4.0f, "netherite_ingot");
        registerToolSet(context, catalog, "stone", 131, 4.0f, 3.0f, 2.5f, 2.0f, 1.5f, "cobblestone");
        registerToolSet(context, catalog, "iron", 250, 6.0f, 5.0f, 4.0f, 2.0f, 1.5f, "iron_ingot");
        registerToolSet(context, catalog, "copper", 190, 5.0f, 4.0f, 3.0f, 2.0f, 1.2f, "copper_ingot");

        registerArmorSet(context, catalog, "leather", 55, 80, 75, 65, 1, 3, 2, 1, 0.0, "leather");
        registerArmorSet(context, catalog, "chainmail", 165, 240, 225, 195, 2, 5, 4, 1, 0.0, "iron_ingot");
        registerArmorSet(context, catalog, "golden", 77, 112, 105, 91, 2, 5, 3, 1, 0.0, "gold_ingot");
        registerArmorSet(context, catalog, "diamond", 363, 528, 495, 429, 3, 8, 6, 3, 2.0, "diamond");
        registerArmorSet(context, catalog, "netherite", 407, 592, 555, 481, 3, 8, 6, 3, 3.0, "netherite_ingot");
        registerArmorSet(context, catalog, "iron", 165, 240, 225, 195, 2, 6, 5, 2, 0.0, "iron_ingot");
        registerArmorSet(context, catalog, "copper", 100, 140, 125, 90, 2, 5, 4, 1, 0.0, "copper_ingot");

        catalog.ensureItem("shears", item -> item.maxStackSize(1).maxDamage(238));
        catalog.registerRecipe("shears", new ShapedRecipe(
                List.of(" I", "I "), Map.of('I', ItemIngredient.of(catalog.id("iron_ingot"))),
                catalog.id("shears"), 1));
        catalog.ensureItem("flint_and_steel", item -> item.maxStackSize(1).maxDamage(64));
        catalog.registerRecipe("flint_and_steel", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("iron_ingot")), ItemIngredient.of(catalog.id("flint"))),
                catalog.id("flint_and_steel"), 1));
        catalog.ensureItem("fishing_rod", item -> item.maxStackSize(1).maxDamage(64));
        catalog.registerRecipe("fishing_rod", new ShapedRecipe(
                List.of("  S", " ST", "S T"), Map.of('S', new TagIngredient(ContentIds.STICKS),
                        'T', ItemIngredient.of(catalog.id("string"))), catalog.id("fishing_rod"), 1));
        catalog.ensureItem("bow", item -> item.maxStackSize(1).maxDamage(384));
        catalog.registerRecipe("bow", new ShapedRecipe(
                List.of(" ST", "S T", " ST"), Map.of('S', new TagIngredient(ContentIds.STICKS),
                        'T', ItemIngredient.of(catalog.id("string"))), catalog.id("bow"), 1));
        catalog.ensureItem("arrow", null);
        catalog.registerRecipe("arrow", new ShapedRecipe(
                List.of("F", "S", "E"), Map.of('F', ItemIngredient.of(catalog.id("flint")),
                        'S', new TagIngredient(ContentIds.STICKS),
                        'E', ItemIngredient.of(catalog.id("feather"))), catalog.id("arrow"), 4));
        catalog.ensureItem("shield", item -> item.maxStackSize(1).maxDamage(336));
        catalog.registerRecipe("shield", new ShapedRecipe(
                List.of("PIP", "PPP", " P "), Map.of('P', new TagIngredient(ContentIds.PLANKS),
                        'I', ItemIngredient.of(catalog.id("iron_ingot"))), catalog.id("shield"), 1));

        registerCombatGear(context, catalog);
        MigratedContent.migrate(catalog, "migrated_blocks.tsv", "migrated_items.tsv");

        context.registries().register(Registries.ENCHANTMENT,
                ResourceLocation.of(context.modId(), "sure_grip"),
                new Enchantment(new EnchantmentSettings(3, EnchantmentRarity.UNCOMMON, 5, 35, false)));
        bindTags(catalog);
        dev.modvoxel.mods.kit.ContentManifest.requireItems(catalog, "items.tsv");
    }

    private static void registerCombatGear(ModContext context, ContentCatalog catalog) {
        catalog.ensureItem("turtle_scute", null);
        registerArmor(context, catalog, "turtle", "helmet", EquipmentSlot.HEAD, 2, 0.0, 275, "turtle_scute");
        registerGear(context, catalog, "wolf_armor", ItemSettings.builder().maxStackSize(1).maxDamage(64).build(),
                "chest_armor");
        catalog.registerRecipe("wolf_armor", new ShapedRecipe(
                List.of("S S", "SSS", "SSS"), Map.of('S', ItemIngredient.of(ContentIds.id(ContentIds.EQUIPMENT, "armadillo_scute"))),
                catalog.id("wolf_armor"), 1));
        registerGear(context, catalog, "crossbow", ItemSettings.builder().maxStackSize(1).maxDamage(465).build(),
                "crossbows");
        catalog.registerRecipe("crossbow", new ShapedRecipe(
                List.of("STS", "SSS", " S "), Map.of('S', new TagIngredient(ContentIds.STICKS),
                        'T', ItemIngredient.of(catalog.id("string"))), catalog.id("crossbow"), 1));
        registerGear(context, catalog, "spectral_arrow", ItemSettings.builder().build(), "arrows");
        registerGear(context, catalog, "tipped_arrow", ItemSettings.builder().build(), "arrows");
        catalog.registerRecipe("spectral_arrow", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("arrow")), ItemIngredient.of(ContentIds.base("glowstone_dust"))),
                catalog.id("spectral_arrow"), 2));
        registerGear(context, catalog, "mace", ItemSettings.builder().maxStackSize(1).maxDamage(500).build(),
                "maces");
        catalog.registerRecipe("mace", new ShapedRecipe(
                List.of("H", "B"), Map.of('H', ItemIngredient.of(ContentIds.base("heavy_core")),
                        'B', ItemIngredient.of(ContentIds.base("breeze_rod"))), catalog.id("mace"), 1));
        registerGear(context, catalog, "trident", ItemSettings.builder().maxStackSize(1).maxDamage(250)
                .tool(new ToolSpec(ToolClass.SWORD, 1.1f)).build(), "tridents");
        registerGear(context, catalog, "elytra", ItemSettings.builder().maxStackSize(1).maxDamage(432)
                .equipmentSlot(EquipmentSlot.CHEST).build(), "chest_armor");
        registerGear(context, catalog, "totem_of_undying", ItemSettings.builder().maxStackSize(1).build());
        registerGear(context, catalog, "lead", ItemSettings.builder().build());
        registerGear(context, catalog, "saddle", ItemSettings.builder().maxStackSize(1).build());
        registerGear(context, catalog, "name_tag", ItemSettings.builder().build());
        registerGear(context, catalog, "enchanted_book", ItemSettings.builder().maxStackSize(1).build());
        registerGear(context, catalog, "writable_book", ItemSettings.builder().maxStackSize(1).build());
        registerGear(context, catalog, "written_book", ItemSettings.builder().maxStackSize(1).build());
        registerGear(context, catalog, "knowledge_book", ItemSettings.builder().maxStackSize(1).build());
        catalog.registerRecipe("writable_book", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("book")), ItemIngredient.of(ContentIds.base("ink_sac")),
                        ItemIngredient.of(catalog.id("feather"))), catalog.id("writable_book"), 1));
        registerGear(context, catalog, "carrot_on_a_stick", ItemSettings.builder().maxStackSize(1).maxDamage(25).build());
        registerGear(context, catalog, "warped_fungus_on_a_stick",
                ItemSettings.builder().maxStackSize(1).maxDamage(25).build());
        catalog.registerRecipe("carrot_on_a_stick", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("fishing_rod")),
                        ItemIngredient.of(ContentIds.id(ContentIds.FARMING, "carrot"))),
                catalog.id("carrot_on_a_stick"), 1));
        catalog.registerRecipe("warped_fungus_on_a_stick", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("fishing_rod")),
                        ItemIngredient.of(ContentIds.id(ContentIds.WOOD, "warped_fungus"))),
                catalog.id("warped_fungus_on_a_stick"), 1));
        record SpearRow(String material, String ingredient, int durability, float speed) {
        }
        for (SpearRow row : List.of(
                new SpearRow("wooden", "planks", 60, 1.0f),
                new SpearRow("stone", "cobblestone", 131, 1.1f),
                new SpearRow("copper", "copper_ingot", 190, 1.2f),
                new SpearRow("iron", "iron_ingot", 250, 1.3f),
                new SpearRow("golden", "gold_ingot", 32, 1.5f),
                new SpearRow("diamond", "diamond", 1561, 1.5f),
                new SpearRow("netherite", "netherite_ingot", 2031, 1.6f))) {
            String path = row.material() + "_spear";
            registerGear(context, catalog, path, ItemSettings.builder().maxStackSize(1)
                    .maxDamage(row.durability()).tool(new ToolSpec(ToolClass.SWORD, row.speed())).build(), "spears");
            Ingredient ingredient = row.ingredient().equals("planks")
                    ? new TagIngredient(ContentIds.PLANKS) : ItemIngredient.of(catalog.id(row.ingredient()));
            catalog.registerRecipe(path, new ShapedRecipe(List.of(" X", "X ", "T "),
                    Map.of('X', ingredient, 'T', new TagIngredient(ContentIds.STICKS)),
                    catalog.id(path), 1));
        }
        for (String material : List.of("leather", "copper", "iron", "golden", "diamond", "netherite")) {
            String path = material + "_horse_armor";
            registerGear(context, catalog, path, ItemSettings.builder().maxStackSize(1).build(), "horse_armor");
            Ingredient ingredient = ItemIngredient.of(catalog.id(ingredientPath(material)));
            catalog.registerRecipe(path, new ShapedRecipe(List.of("L L", "LLL", "L L"),
                    Map.of('L', ingredient), catalog.id(path), 1));
        }
        for (String material : List.of("copper", "iron", "golden", "diamond", "netherite")) {
            String path = material + "_nautilus_armor";
            registerGear(context, catalog, path, ItemSettings.builder().maxStackSize(1).maxDamage(120).build(),
                    "nautilus_armor");
            Ingredient ingredient = ItemIngredient.of(catalog.id(ingredientPath(material)));
            catalog.registerRecipe(path, new ShapedRecipe(List.of("S S", "LLL", " L "),
                    Map.of('S', ItemIngredient.of(ContentIds.base("nautilus_shell")),
                            'L', ingredient), catalog.id(path), 1));
        }
    }

    private static String ingredientPath(String material) {
        if (material.equals("leather")) {
            return "leather";
        }
        if (material.equals("diamond")) {
            return "diamond";
        }
        return material.equals("golden") ? "gold_ingot" : material + "_ingot";
    }

    private static void registerGear(ModContext context, ContentCatalog catalog, String path,
                                     ItemSettings settings, String... tags) {
        if (!context.registries().registry(Registries.ITEM).contains(ResourceLocation.of(context.modId(), path))) {
            RegistryKey<Item> key = context.registries().register(Registries.ITEM,
                    ResourceLocation.of(context.modId(), path), new Item(settings));
            for (String tag : tags) {
                context.registries().tags().bind(ContentIds.itemTag(tag), key);
            }
        }
    }

    private static void registerToolSet(ModContext context, ContentCatalog catalog, String material, int durability,
            float pickaxe, float axe, float shovel, float hoe, float sword, String ingredientPath) {
        registerTool(context, catalog, material + "_pickaxe", durability, ToolClass.PICKAXE, pickaxe);
        registerTool(context, catalog, material + "_axe", durability, ToolClass.AXE, axe);
        registerTool(context, catalog, material + "_shovel", durability, ToolClass.SHOVEL, shovel);
        registerTool(context, catalog, material + "_hoe", durability, ToolClass.HOE, hoe);
        registerTool(context, catalog, material + "_sword", durability, ToolClass.SWORD, sword);
        Ingredient ingredient = ingredientPath.equals("planks")
                ? new TagIngredient(ContentIds.PLANKS)
                : ItemIngredient.of(catalog.id(ingredientPath));
        Map<Character, Ingredient> keys = Map.of('X', ingredient, 'T', new TagIngredient(ContentIds.STICKS));
        catalog.registerRecipe(material + "_pickaxe", new ShapedRecipe(
                List.of("XXX", " T ", " T "), keys, catalog.id(material + "_pickaxe"), 1));
        catalog.registerRecipe(material + "_axe", new ShapedRecipe(
                List.of("XX", "XT", " T"), keys, catalog.id(material + "_axe"), 1));
        catalog.registerRecipe(material + "_shovel", new ShapedRecipe(
                List.of("X", "T", "T"), keys, catalog.id(material + "_shovel"), 1));
        catalog.registerRecipe(material + "_hoe", new ShapedRecipe(
                List.of("XX", " T", " T"), keys, catalog.id(material + "_hoe"), 1));
        catalog.registerRecipe(material + "_sword", new ShapedRecipe(
                List.of("X", "X", "T"), keys, catalog.id(material + "_sword"), 1));
    }

    private static void registerTool(ModContext context, ContentCatalog catalog, String path, int durability,
            ToolClass toolClass, float speed) {
        RegistryKey<Item> key = context.registries().register(Registries.ITEM,
                ResourceLocation.of(context.modId(), path), new Item(ItemSettings.builder()
                        .maxStackSize(1).maxDamage(durability).tool(new ToolSpec(toolClass, speed)).build()));
        TOOLS.add(path);
        context.registries().tags().bind(toolClass == ToolClass.PICKAXE ? ContentIds.itemTag("pickaxes")
                : toolClass == ToolClass.AXE ? ContentIds.itemTag("axes")
                : toolClass == ToolClass.SHOVEL ? ContentIds.itemTag("shovels")
                : toolClass == ToolClass.HOE ? ContentIds.itemTag("hoes")
                : ContentIds.itemTag("swords"), key);
    }

    private static void registerArmorSet(ModContext context, ContentCatalog catalog, String material,
            int helmetDur, int chestDur, int legsDur, int bootsDur,
            int helmetPts, int chestPts, int legsPts, int bootsPts, double toughness, String ingredientPath) {
        registerArmor(context, catalog, material, "helmet", EquipmentSlot.HEAD, helmetPts, toughness, helmetDur, ingredientPath);
        registerArmor(context, catalog, material, "chestplate", EquipmentSlot.CHEST, chestPts, toughness, chestDur, ingredientPath);
        registerArmor(context, catalog, material, "leggings", EquipmentSlot.LEGS, legsPts, toughness, legsDur, ingredientPath);
        registerArmor(context, catalog, material, "boots", EquipmentSlot.FEET, bootsPts, toughness, bootsDur, ingredientPath);
    }

    private static void registerArmor(ModContext context, ContentCatalog catalog, String material, String piece,
            EquipmentSlot slot, int points, double toughness, int durability, String ingredientPath) {
        String path = material + "_" + piece;
        RegistryKey<Item> key = context.registries().register(Registries.ITEM,
                ResourceLocation.of(context.modId(), path), new Item(ItemSettings.builder()
                        .maxStackSize(1).maxDamage(durability).equipmentSlot(slot)
                        .armorPoints(points).armorToughness(toughness).build()));
        context.registries().tags().bind(slot.tag(), key);
        ARMOR.add(path);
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
        catalog.registerRecipe(path, new ShapedRecipe(pattern, Map.of('X', ingredient), catalog.id(path), 1));
    }

    private static void bindTags(ContentCatalog catalog) {
        catalog.bindItemTag("arrows", "arrow");
        catalog.bindItemTag("head_armor", ARMOR.stream().filter(p -> p.endsWith("_helmet")).toList());
        catalog.bindItemTag("chest_armor", ARMOR.stream().filter(p -> p.endsWith("_chestplate")).toList());
        catalog.bindItemTag("leg_armor", ARMOR.stream().filter(p -> p.endsWith("_leggings")).toList());
        catalog.bindItemTag("foot_armor", ARMOR.stream().filter(p -> p.endsWith("_boots")).toList());
    }
}
