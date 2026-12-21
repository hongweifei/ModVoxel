package dev.modvoxel.mods.copper;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.mods.kit.FamilySupport;
import dev.modvoxel.mods.kit.OreVeinFeature;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.ResourceTsv;
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 铜氧化和打蜡系列涵盖方块、切割方块、板、楼梯、凿刻方块、格栅、灯泡、门、活板门、链条、杆和避雷针，涵盖四个氧化阶段，包括未打蜡和打蜡形式。
 */
final class CopperContent {

    private record Stage(String plain, String waxed) {
    }

    private record BlockKind(String suffix, String shape) {
    }

    private static final List<String> ALL_COPPER_BLOCKS = new ArrayList<>();

    private CopperContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        ALL_COPPER_BLOCKS.clear();
        List<Stage> stages = loadStages(catalog);
        List<BlockKind> blockKinds = loadBlockKinds(catalog);
        List<String> waxedSuffixes = loadWaxedSuffixes(catalog);
        catalog.ensureItem("copper_nugget", null);
        catalog.ensureItem("raw_copper", null);
        catalog.ensureItem("copper_ingot", null);
        registerCopperOres(catalog);
        registerCopperCooking(catalog);
        OreVeinFeature.registerEvents(context, List.of(new OreVeinFeature.OrePair(
                ContentIds.id(ContentIds.COPPER, "copper_ore"),
                ContentIds.id(ContentIds.COPPER, "deepslate_copper_ore"))));
        // 基础铜锭方块及其装饰性切割。
        registerStage(catalog, 0, false, stages, blockKinds);
        registerRecipesForStage(catalog, 0, false, stages);
        registerBaseCopperRecipes(catalog);
        for (int stage = 1; stage < stages.size(); stage++) {
            registerStage(catalog, stage, false, stages, blockKinds);
            registerRecipesForStage(catalog, stage, false, stages);
        }
        for (int stage = 0; stage < stages.size(); stage++) {
            registerStage(catalog, stage, true, stages, blockKinds);
            registerWaxedRecipes(catalog, stage, stages, waxedSuffixes);
        }
        bindTags(catalog);
    }

    private static void registerCopperOres(ContentCatalog catalog) {
        catalog.ensureBlock("copper_ore", () -> Shapes.full(3.0f, ToolClass.PICKAXE), null, "raw_copper", 1);
        catalog.ensureBlock("deepslate_copper_ore", () -> Shapes.full(4.5f, ToolClass.PICKAXE),
                null, "raw_copper", 1);
        FamilySupport.simpleBlock(catalog, "raw_copper_block", 5.0f, ToolClass.PICKAXE, "raw_copper_block");
        FamilySupport.blockFromNine(catalog, "raw_copper", "raw_copper_block");
    }

    private static void registerCopperCooking(ContentCatalog catalog) {
        catalog.registerRecipe("smelt_raw_copper", new CookingRecipe(
                ItemIngredient.of(catalog.id("raw_copper")), catalog.id("copper_ingot"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("smelt_copper_ore", new CookingRecipe(
                ItemIngredient.of(catalog.id("copper_ore")), catalog.id("copper_ingot"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("smelt_deepslate_copper_ore", new CookingRecipe(
                ItemIngredient.of(catalog.id("deepslate_copper_ore")), catalog.id("copper_ingot"), 1, 200,
                CookingMethod.SMELTING));
    }

    private static List<Stage> loadStages(ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/oxidation_stages.tsv");
        List<ResourceTsv.Row> rows = ResourceTsv.load(catalog.context().resources(), location, 3);
        List<Stage> stages = new ArrayList<>(rows.size());
        for (int index = 0; index < rows.size(); index++) {
            ResourceTsv.Row row = rows.get(index);
            int declared;
            try {
                declared = Integer.parseInt(row.key());
            } catch (NumberFormatException failure) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "ordinal must be an integer");
            }
            if (declared != index) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "expected ordinal " + index + ", got " + declared);
            }
            String plain = prefixValue(location, row, row.column(1), "plain_prefix");
            String waxed = prefixValue(location, row, row.column(2), "waxed_prefix");
            if (waxed.isEmpty()) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "waxed_prefix must not be empty");
            }
            stages.add(new Stage(plain, waxed));
        }
        return List.copyOf(stages);
    }

    private static List<BlockKind> loadBlockKinds(ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/block_kinds.tsv");
        List<ResourceTsv.Row> rows = ResourceTsv.load(catalog.context().resources(), location, 2);
        List<BlockKind> kinds = new ArrayList<>(rows.size());
        for (ResourceTsv.Row row : rows) {
            String suffix = row.column(0);
            if (!suffix.matches("[a-z][a-z0-9_]*")) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "invalid suffix '" + suffix + "'");
            }
            String shape = row.column(1);
            if (!switch (shape) {
                case "full", "slab", "stairs", "bulb", "door", "trapdoor", "chain", "pane", "rod" -> true;
                default -> false;
            }) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "unknown shape '" + shape + "'");
            }
            kinds.add(new BlockKind(suffix, shape));
        }
        return List.copyOf(kinds);
    }

    private static List<String> loadWaxedSuffixes(ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/waxed_suffixes.tsv");
        List<ResourceTsv.Row> rows = ResourceTsv.load(catalog.context().resources(), location, 2);
        List<String> suffixes = new ArrayList<>(rows.size());
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int index = 0; index < rows.size(); index++) {
            ResourceTsv.Row row = rows.get(index);
            int declared;
            try {
                declared = Integer.parseInt(row.key());
            } catch (NumberFormatException failure) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "ordinal must be an integer");
            }
            if (declared != index) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "expected ordinal " + index + ", got " + declared);
            }
            String suffix = row.column(1);
            if (!suffix.matches("[a-z0-9_]+")) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "invalid suffix '" + suffix + "'");
            }
            if (!seen.add(suffix)) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "duplicate suffix '" + suffix + "'");
            }
            suffixes.add(suffix);
        }
        return List.copyOf(suffixes);
    }

    private static String prefixValue(
            ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        if (value.equals("-")) {
            return "";
        }
        if (!value.matches("[a-z0-9_]+")) {
            throw ResourceTsv.invalid(location, row.lineNumber(),
                    "column '" + column + "' has invalid prefix '" + value + "'");
        }
        return value;
    }

    private static String prefix(List<Stage> stages, int stage, boolean waxed) {
        Stage value = stages.get(stage);
        return waxed ? value.waxed() : value.plain();
    }

    private static void registerStage(ContentCatalog catalog, int stage, boolean waxed,
                                      List<Stage> stages, List<BlockKind> blockKinds) {
        String p = prefix(stages, stage, waxed);
        float hardness = 3.0f;
        ToolClass pickaxe = ToolClass.PICKAXE;
        String base = waxed && stage == 0 ? "waxed_copper_block" : (stage == 0 ? "copper_block" : p + "copper");
        registerCopperBlock(catalog, base, () -> Shapes.full(hardness, pickaxe), base);
        for (BlockKind kind : blockKinds) {
            String path = p + kind.suffix();
            registerCopperBlock(catalog, path, shape(kind.shape(), hardness, pickaxe), path);
        }
    }

    private static ContentCatalog.BlockSettingsBuilder shape(String shape, float hardness, ToolClass tool) {
        return () -> copperShape(shape, hardness, tool);
    }

    private static BlockSettings.Builder copperShape(String shape, float hardness, ToolClass tool) {
        return switch (shape) {
            case "full" -> Shapes.full(hardness, tool);
            case "slab" -> Shapes.slab(hardness, tool);
            case "stairs" -> Shapes.stairs(hardness, tool);
            case "bulb" -> Shapes.bulb(hardness, tool);
            case "door" -> Shapes.door(3.0f, tool);
            case "trapdoor" -> Shapes.trapdoor(3.0f, tool);
            case "chain" -> Shapes.copperChain(hardness, tool);
            case "pane" -> Shapes.pane(hardness, tool);
            case "rod" -> Shapes.lightningRod(hardness, tool);
            default -> throw new IllegalStateException("Unknown copper block shape '" + shape + "'");
        };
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

    private static void registerRecipesForStage(ContentCatalog catalog, int stage, boolean waxed, List<Stage> stages) {
        String p = prefix(stages, stage, waxed);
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

    private static void registerWaxedRecipes(ContentCatalog catalog, int stage, List<Stage> stages,
                                             List<String> suffixes) {
        Stage current = stages.get(stage);
        String wax = current.waxed();
        String plain = current.plain();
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
        catalog.bindBlockTag("ores", "copper_ore", "deepslate_copper_ore");
        catalog.bindBlockTag("stone_ores", "copper_ore");
        catalog.bindBlockTag("deepslate_ores", "deepslate_copper_ore");
        catalog.bindBlockTag("mineable/pickaxe", "copper_ore", "deepslate_copper_ore", "raw_copper_block");
        catalog.bindBlockTag("copper_ores", "copper_ore", "deepslate_copper_ore");
        catalog.bindItemTag("copper_ores", "copper_ore", "deepslate_copper_ore");
        catalog.bindItemTag("copper_tool_materials", "copper_ingot");
        catalog.bindItemTag("repairs_copper_armor", "copper_ingot");
        if (catalog.hasItem("copper_block")) {
            catalog.bindItemTag("copper", "copper_block", "cut_copper", "chiseled_copper", "copper_grate",
                    "copper_bulb", "copper_door", "copper_trapdoor", "copper_chain", "copper_bars",
                    "lightning_rod");
        }
    }
}
