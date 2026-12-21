package dev.modvoxel.mods.minerals;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.ContentRegistrations;
import dev.modvoxel.mods.kit.MigratedContent;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.mods.kit.Shapes;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.mods.kit.FamilySupport;
import dev.modvoxel.mods.kit.ResourceTsv;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 矿石、金属、宝石、粗矿与矿物块。 */
final class MineralsContent {
    private static final List<String> STONE_ORES = new ArrayList<>();
    private static final List<String> DEEPSLATE_ORES = new ArrayList<>();
    private static final List<String> ALL_ORES = new ArrayList<>();
    private static final List<String> PICKAXE = new ArrayList<>();

    private MineralsContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        MigratedContent.migrate(catalog, "migrated_blocks.tsv", "migrated_items.tsv");
        registerNetherMinerals(context, catalog);
        registerMaterials(context, catalog);
        registerOres(context, catalog);
        registerBlocks(context, catalog);
        registerCooking(context, catalog);
        bindTags(catalog);
        registerOreFeature(context, catalog);
    }

    private static void registerNetherMinerals(ModContext context, ContentCatalog catalog) {
        FamilySupport.simpleBlock(catalog, "nether_gold_ore", 3.0f, ToolClass.PICKAXE, "gold_nugget");
        FamilySupport.simpleBlock(catalog, "nether_quartz_ore", 3.0f, ToolClass.PICKAXE, "quartz");
        catalog.ensureItem("netherite_ingot", null);
        FamilySupport.simpleBlock(catalog, "netherite_block", 50.0f, ToolClass.PICKAXE, "netherite_block");
        FamilySupport.blockFromNine(catalog, "netherite_ingot", "netherite_block");
        FamilySupport.unblock(catalog, "netherite_block", "netherite_ingot");
        FamilySupport.unblock(catalog, "raw_iron_block", "raw_iron");
        FamilySupport.unblock(catalog, "raw_gold_block", "raw_gold");
        catalog.registerRecipe("gold_ingot_from_nuggets", new ShapedRecipe(
                List.of("NNN", "NNN", "NNN"), Map.of('N', ItemIngredient.of(catalog.id("gold_nugget"))),
                catalog.id("gold_ingot"), 1));
        catalog.registerRecipe("gold_nugget", new dev.modvoxel.api.content.ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("gold_ingot"))), catalog.id("gold_nugget"), 9));
        catalog.registerRecipe("ancient_debris_smelting", new CookingRecipe(
                ItemIngredient.of(catalog.id("ancient_debris")), catalog.id("netherite_scrap"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("ancient_debris_blasting", new CookingRecipe(
                ItemIngredient.of(catalog.id("ancient_debris")), catalog.id("netherite_scrap"), 1, 100,
                CookingMethod.BLASTING));
        catalog.registerRecipe("nether_gold_ore_smelting", new CookingRecipe(
                ItemIngredient.of(catalog.id("nether_gold_ore")), catalog.id("gold_ingot"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("nether_gold_ore_blasting", new CookingRecipe(
                ItemIngredient.of(catalog.id("nether_gold_ore")), catalog.id("gold_ingot"), 1, 100,
                CookingMethod.BLASTING));
        catalog.registerRecipe("nether_quartz_ore_smelting", new CookingRecipe(
                ItemIngredient.of(catalog.id("nether_quartz_ore")), catalog.id("quartz"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("nether_quartz_ore_blasting", new CookingRecipe(
                ItemIngredient.of(catalog.id("nether_quartz_ore")), catalog.id("quartz"), 1, 100,
                CookingMethod.BLASTING));
        catalog.bindBlockTag("mineable/pickaxe", "nether_gold_ore", "nether_quartz_ore", "netherite_block");
        catalog.bindBlockTag("nether_gold_ores", "nether_gold_ore");
        catalog.bindBlockTag("nether_quartz_ores", "nether_quartz_ore");
        catalog.bindBlockTag("ores", "nether_gold_ore", "nether_quartz_ore");
        catalog.bindBlockTag("beacon_base_blocks", "netherite_block");
        catalog.bindItemTag("beacon_payment_items", "netherite_ingot");
        catalog.bindItemTag("ores", "nether_gold_ore", "nether_quartz_ore");
    }

    private static void registerOreFeature(ModContext context, ContentCatalog catalog) {
        java.util.List<dev.modvoxel.mods.kit.OreVeinFeature.OrePair> pairs = new java.util.ArrayList<>();
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/ores.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(context.resources(), location, 6)) {
            pairs.add(new dev.modvoxel.mods.kit.OreVeinFeature.OrePair(
                    dev.modvoxel.api.ResourceLocation.of(catalog.namespace(), row.column(0)),
                    dev.modvoxel.api.ResourceLocation.of(catalog.namespace(), row.column(1))));
        }
        dev.modvoxel.mods.kit.OreVeinFeature.registerEvents(context, pairs);
    }

    private static void registerMaterials(ModContext context, ContentCatalog catalog) {
        ContentRegistrations.item(context, "modvoxel.minerals", "coal",
                ItemSettings.builder().fuelTicks(1600).build());
        ContentRegistrations.item(context, "modvoxel.minerals", "charcoal",
                ItemSettings.builder().fuelTicks(1600).build());
        for (String path : List.of("raw_iron", "raw_gold", "iron_ingot", "gold_ingot", "diamond",
                "redstone", "lapis_lazuli", "emerald", "iron_nugget")) {
            catalog.ensureItem(path, null);
        }
    }

    private static void registerOres(ModContext context, ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/ores.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(context.resources(), location, 6)) {
            String stoneOre = row.column(0);
            String deepslateOre = row.column(1);
            String drop = row.column(2);
            float stoneHardness = Float.parseFloat(row.column(3));
            float deepslateHardness = Float.parseFloat(row.column(4));
            ToolClass tool = ToolClass.valueOf(row.column(5));
            FamilySupport.simpleBlock(catalog, stoneOre, stoneHardness, tool, drop);
            FamilySupport.simpleBlock(catalog, deepslateOre, deepslateHardness, tool, drop);
            STONE_ORES.add(stoneOre);
            DEEPSLATE_ORES.add(deepslateOre);
            ALL_ORES.add(stoneOre);
            ALL_ORES.add(deepslateOre);
            PICKAXE.add(stoneOre);
            PICKAXE.add(deepslateOre);
        }
    }

    private static void registerBlocks(ModContext context, ContentCatalog catalog) {
        record BlockRow(String path, float hardness, String ingredient) {
        }
        List<BlockRow> blocks = List.of(
                new BlockRow("coal_block", 5.0f, "coal"),
                new BlockRow("iron_block", 5.0f, "iron_ingot"),
                new BlockRow("gold_block", 3.0f, "gold_ingot"),
                new BlockRow("diamond_block", 5.0f, "diamond"),
                new BlockRow("redstone_block", 5.0f, "redstone"),
                new BlockRow("lapis_block", 3.0f, "lapis_lazuli"),
                new BlockRow("emerald_block", 5.0f, "emerald"),
                new BlockRow("raw_iron_block", 5.0f, "raw_iron"),
                new BlockRow("raw_gold_block", 5.0f, "raw_gold"));
        for (BlockRow row : blocks) {
            FamilySupport.simpleBlock(catalog, row.path(), row.hardness(), ToolClass.PICKAXE, row.path());
            FamilySupport.blockFromNine(catalog, row.ingredient(), row.path());
            PICKAXE.add(row.path());
        }
        for (String pair : List.of("iron_block:iron_ingot", "gold_block:gold_ingot", "diamond_block:diamond",
                "coal_block:coal", "redstone_block:redstone", "lapis_block:lapis_lazuli",
                "emerald_block:emerald")) {
            String[] parts = pair.split(":");
            FamilySupport.unblock(catalog, parts[0], parts[1]);
        }
    }

    private static void registerCooking(ModContext context, ContentCatalog catalog) {
        record CookRow(String path, String ingredient, String result, int ticks, CookingMethod method) {
        }
        List<CookRow> rows = List.of(
                new CookRow("smelt_raw_iron", "raw_iron", "iron_ingot", 200, CookingMethod.SMELTING),
                new CookRow("smelt_iron_ore", "iron_ore", "iron_ingot", 200, CookingMethod.SMELTING),
                new CookRow("smelt_deepslate_iron_ore", "deepslate_iron_ore", "iron_ingot", 200, CookingMethod.SMELTING),
                new CookRow("blast_iron_ore", "iron_ore", "iron_ingot", 100, CookingMethod.BLASTING),
                new CookRow("smelt_raw_gold", "raw_gold", "gold_ingot", 200, CookingMethod.SMELTING),
                new CookRow("smelt_gold_ore", "gold_ore", "gold_ingot", 200, CookingMethod.SMELTING),
                new CookRow("smelt_deepslate_gold_ore", "deepslate_gold_ore", "gold_ingot", 200, CookingMethod.SMELTING),
                new CookRow("smelt_emerald_ore", "emerald_ore", "emerald", 200, CookingMethod.SMELTING),
                new CookRow("smelt_deepslate_emerald_ore", "deepslate_emerald_ore", "emerald", 200, CookingMethod.SMELTING));
        for (CookRow row : rows) {
            catalog.registerRecipe(row.path(), new CookingRecipe(
                    ItemIngredient.of(catalog.id(row.ingredient())), catalog.id(row.result()), 1, row.ticks(),
                    row.method()));
        }
        catalog.registerRecipe("smelt_log_charcoal", new CookingRecipe(
                ItemIngredient.of(ContentIds.id(ContentIds.WOOD, "oak_log")), catalog.id("charcoal"), 1, 200,
                CookingMethod.SMELTING));
    }

    private static void bindTags(ContentCatalog catalog) {
        catalog.bindBlockTag("ores", ALL_ORES);
        catalog.bindBlockTag("stone_ores", STONE_ORES);
        catalog.bindBlockTag("deepslate_ores", DEEPSLATE_ORES);
        catalog.bindBlockTag("mineable/pickaxe", PICKAXE);
        catalog.bindBlockTag("beacon_base_blocks", "iron_block", "gold_block", "diamond_block", "emerald_block");
        catalog.bindItemTag("ores", ALL_ORES);
        catalog.bindItemTag("stone_ores", STONE_ORES);
        catalog.bindItemTag("deepslate_ores", DEEPSLATE_ORES);
        catalog.bindItemTag("beacon_payment_items", "iron_ingot", "gold_ingot", "diamond", "emerald");
        catalog.bindItemTag("coals", "coal", "charcoal");
        for (int index = 0; index < STONE_ORES.size(); index++) {
            String prefix = STONE_ORES.get(index).substring(0, STONE_ORES.get(index).length() - 4);
            catalog.bindBlockTag(prefix + "_ores", STONE_ORES.get(index), DEEPSLATE_ORES.get(index));
            catalog.bindItemTag(prefix + "_ores", STONE_ORES.get(index), DEEPSLATE_ORES.get(index));
        }
        catalog.bindItemTag("fuels", "coal", "charcoal");
        catalog.bindItemTag("stone_crafting_materials", "cobblestone");
    }
}
