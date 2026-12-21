package dev.modvoxel.mods.copper;

import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 铜氧化和打蜡系列涵盖方块、切割方块、板、楼梯、凿刻方块、格栅、灯泡、门、活板门、链条、杆和避雷针，涵盖四个氧化阶段，包括未打蜡和打蜡形式。
 */
final class CopperContent {

    private static final String[] STAGE_PREFIX = {"", "exposed_", "weathered_", "oxidized_"};
    private static final String[] WAXED_PREFIX = {"waxed_", "waxed_exposed_", "waxed_weathered_", "waxed_oxidized_"};

    private static final List<String> ALL_COPPER_BLOCKS = new ArrayList<>();

    private CopperContent() {
    }

    static void register(ContentCatalog catalog) {
        ALL_COPPER_BLOCKS.clear();
        catalog.ensureItem("honeycomb", null);
        catalog.ensureItem("copper_nugget", null);
        // 基础铜锭方块及其装饰性切割。
        registerStage(catalog, 0, false);
        registerRecipesForStage(catalog, 0, false);
        registerBaseCopperRecipes(catalog);
        for (int stage = 1; stage < STAGE_PREFIX.length; stage++) {
            registerStage(catalog, stage, false);
            registerRecipesForStage(catalog, stage, false);
        }
        for (int stage = 0; stage < WAXED_PREFIX.length; stage++) {
            registerStage(catalog, stage, true);
            registerWaxedRecipes(catalog, stage);
        }
        bindTags(catalog);
    }

    private static String prefix(int stage, boolean waxed) {
        return waxed ? WAXED_PREFIX[stage] : STAGE_PREFIX[stage];
    }

    private static String baseBlockName(int stage, boolean waxed) {
        String prefix = prefix(stage, waxed);
        if (waxed && stage == 0) {
            return "waxed_copper_block";
        }
        return prefix + "copper";
    }

    private static String typeName(int stage, boolean waxed, String suffix) {
        return prefix(stage, waxed) + suffix;
    }

    private static void registerStage(ContentCatalog catalog, int stage, boolean waxed) {
        String p = prefix(stage, waxed);
        float hardness = 3.0f;
        ToolClass pickaxe = ToolClass.PICKAXE;
        String base = waxed && stage == 0 ? "waxed_copper_block" : (stage == 0 ? "copper_block" : p + "copper");
        registerCopperBlock(catalog, base, () -> Shapes.full(hardness, pickaxe), base);
        String cut = p + "cut_copper";
        registerCopperBlock(catalog, cut, () -> Shapes.full(hardness, pickaxe), cut);
        String slab = cut + "_slab";
        registerCopperBlock(catalog, slab, () -> Shapes.slab(hardness, pickaxe), slab);
        String stairs = cut + "_stairs";
        registerCopperBlock(catalog, stairs, () -> Shapes.stairs(hardness, pickaxe), stairs);
        String chiseled = p + "chiseled_copper";
        registerCopperBlock(catalog, chiseled, () -> Shapes.full(hardness, pickaxe), chiseled);
        String grate = p + "copper_grate";
        registerCopperBlock(catalog, grate, () -> Shapes.full(hardness, pickaxe), grate);
        String bulb = p + "copper_bulb";
        registerCopperBlock(catalog, bulb, () -> Shapes.bulb(hardness, pickaxe), bulb);
        String door = p + "copper_door";
        registerCopperBlock(catalog, door, () -> Shapes.door(3.0f, pickaxe), door);
        String trapdoor = p + "copper_trapdoor";
        registerCopperBlock(catalog, trapdoor, () -> Shapes.trapdoor(3.0f, pickaxe), trapdoor);
        String chain = p + "copper_chain";
        registerCopperBlock(catalog, chain, () -> Shapes.copperChain(hardness, pickaxe), chain);
        String bars = p + "copper_bars";
        registerCopperBlock(catalog, bars, () -> Shapes.pane(hardness, pickaxe), bars);
        String lightning = p + "lightning_rod";
        registerCopperBlock(catalog, lightning, () -> Shapes.lightningRod(hardness, pickaxe), lightning);
    }

    private static void registerCopperBlock(
            ContentCatalog catalog,
            String path,
            ContentCatalog.BlockSettingsBuilder settings,
            String lootDrop) {
        catalog.ensureBlock(path, settings, null, lootDrop, 1);
        ALL_COPPER_BLOCKS.add(path);
    }

    private static void registerBaseCopperRecipes(ContentCatalog catalog) {
        if (!catalog.hasItem("copper_ingot")) {
            return;
        }
        catalog.registerRecipe("copper_block", new ShapedRecipe(
                List.of("CCC", "CCC", "CCC"),
                Map.of('C', ItemIngredient.of(catalog.id("copper_ingot"))),
                catalog.id("copper_block"), 1));
        catalog.registerRecipe("copper_ingot_from_copper_block", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("copper_block"))),
                catalog.id("copper_ingot"), 9));
        catalog.registerRecipe("copper_ingot_from_nuggets", new ShapedRecipe(
                List.of("NNN", "NNN", "NNN"),
                Map.of('N', ItemIngredient.of(catalog.id("copper_nugget"))),
                catalog.id("copper_ingot"), 1));
        catalog.registerRecipe("copper_nugget", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("copper_ingot"))),
                catalog.id("copper_nugget"), 9));
    }

    private static void registerRecipesForStage(ContentCatalog catalog, int stage, boolean waxed) {
        String p = prefix(stage, waxed);
        String base = waxed && stage == 0 ? "waxed_copper_block" : (stage == 0 ? "copper_block" : p + "copper");
        if (!catalog.hasItem(base)) {
            return;
        }
        String cut = p + "cut_copper";
        String slab = cut + "_slab";
        String stairs = cut + "_stairs";
        String chiseled = p + "chiseled_copper";
        String grate = p + "copper_grate";
        String bulb = p + "copper_bulb";
        String door = p + "copper_door";
        String trapdoor = p + "copper_trapdoor";
        String chain = p + "copper_chain";
        String bars = p + "copper_bars";
        String lightning = p + "lightning_rod";
        if (!waxed) {
            catalog.registerRecipe(cut, new ShapedRecipe(
                    List.of("BB", "BB"),
                    Map.of('B', ItemIngredient.of(catalog.id(base))),
                    catalog.id(cut), 4));
        }
        catalog.registerRecipe(slab, new ShapedRecipe(
                List.of("CCC"),
                Map.of('C', ItemIngredient.of(catalog.id(cut))),
                catalog.id(slab), 6));
        catalog.registerRecipe(stairs, new ShapedRecipe(
                List.of("C  ", "CC ", "CCC"),
                Map.of('C', ItemIngredient.of(catalog.id(cut))),
                catalog.id(stairs), 4));
        catalog.registerRecipe(chiseled, new ShapedRecipe(
                List.of("S", "S"),
                Map.of('S', ItemIngredient.of(catalog.id(slab))),
                catalog.id(chiseled), 1));
        if (!waxed) {
            catalog.registerRecipe(grate, new ShapelessRecipe(
                    List.of(ItemIngredient.of(catalog.id("copper_ingot")),
                            ItemIngredient.of(catalog.id("copper_ingot")),
                            ItemIngredient.of(catalog.id("copper_ingot")),
                            ItemIngredient.of(catalog.id("copper_ingot"))),
                    catalog.id(grate), 1));
            catalog.registerRecipe(bulb, new ShapedRecipe(
                    List.of(" C ", "CCC", " C "),
                    Map.of('C', ItemIngredient.of(catalog.id("copper_ingot"))),
                    catalog.id(bulb), 1));
            catalog.registerRecipe(door, new ShapedRecipe(
                    List.of("CC", "CC", "CC"),
                    Map.of('C', ItemIngredient.of(catalog.id("copper_ingot"))),
                    catalog.id(door), 3));
            catalog.registerRecipe(trapdoor, new ShapedRecipe(
                    List.of("CC", "CC"),
                    Map.of('C', ItemIngredient.of(catalog.id("copper_ingot"))),
                    catalog.id(trapdoor), 1));
            catalog.registerRecipe(chain, new ShapedRecipe(
                    List.of(" C ", "C C", " C "),
                    Map.of('C', ItemIngredient.of(catalog.id("copper_ingot"))),
                    catalog.id(chain), 1));
            catalog.registerRecipe(bars, new ShapedRecipe(
                    List.of("C C", "CCC"),
                    Map.of('C', ItemIngredient.of(catalog.id("copper_ingot"))),
                    catalog.id(bars), 8));
            catalog.registerRecipe(lightning, new ShapedRecipe(
                    List.of("C", "C", "C"),
                    Map.of('C', ItemIngredient.of(catalog.id("copper_ingot"))),
                    catalog.id(lightning), 1));
        }
        for (String id : new String[] {slab, stairs}) {
            String baseForCut = p + "cut_copper";
            if (catalog.hasItem(baseForCut)) {
                catalog.registerRecipe(id + "_from_" + baseForCut + "_stonecutting",
                        new dev.modvoxel.api.content.StonecuttingRecipe(
                                ItemIngredient.of(catalog.id(baseForCut)), catalog.id(id),
                                id.equals(slab) ? 2 : 1));
            }
        }
    }

    private static void registerWaxedRecipes(ContentCatalog catalog, int stage) {
        String wax = WAXED_PREFIX[stage];
        String plain = STAGE_PREFIX[stage];
        String[] suffixes = {"copper_grate", "copper_bulb", "copper_door", "copper_trapdoor",
                "copper_chain", "copper_bars", "lightning_rod"};
        String plainBase = stage == 0 ? "copper_block" : plain + "copper";
        String waxBase = stage == 0 ? "waxed_copper_block" : wax + "copper";
        waxRecipe(catalog, waxBase, plainBase);
        waxRecipe(catalog, wax + "cut_copper", plain + "cut_copper");
        waxRecipe(catalog, wax + "cut_copper_slab", plain + "cut_copper_slab");
        waxRecipe(catalog, wax + "cut_copper_stairs", plain + "cut_copper_stairs");
        waxRecipe(catalog, wax + "chiseled_copper", plain + "chiseled_copper");
        for (String suffix : suffixes) {
            waxRecipe(catalog, wax + suffix, plain + suffix);
        }
    }

    private static void waxRecipe(ContentCatalog catalog, String waxed, String plain) {
        if (!catalog.hasItem(waxed) || !catalog.hasItem(plain) || !catalog.hasItem("honeycomb")) {
            return;
        }
        catalog.registerRecipe(waxed + "_from_honeycomb", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id(plain)),
                        ItemIngredient.of(catalog.id("honeycomb"))),
                catalog.id(waxed), 1));
    }

    private static void bindTags(ContentCatalog catalog) {
        if (!ALL_COPPER_BLOCKS.isEmpty()) {
            catalog.bindBlockTag("copper", ALL_COPPER_BLOCKS);
            catalog.bindBlockTag("mineable/pickaxe", ALL_COPPER_BLOCKS);
        }
        catalog.bindItemTag("copper_tool_materials", "copper_ingot");
        catalog.bindItemTag("repairs_copper_armor", "copper_ingot");
        if (catalog.hasItem("copper_block")) {
            catalog.bindItemTag("copper", "copper_block", "cut_copper", "chiseled_copper", "copper_grate",
                    "copper_bulb", "copper_door", "copper_trapdoor", "copper_chain", "copper_bars",
                    "lightning_rod");
        }
    }
}
