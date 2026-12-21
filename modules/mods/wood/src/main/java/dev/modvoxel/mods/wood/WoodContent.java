package dev.modvoxel.mods.wood;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.TagIngredient;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.ResourceTsv;
import dev.modvoxel.mods.kit.Shapes;
import dev.modvoxel.mods.kit.MigratedContent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 具有匹配方块状态、物品、战利品表、配方和标签的官方路径木材系列。所有定义均为原创内容。
 */
final class WoodContent {

    enum Kind {
        OVERWORLD,
        NETHER,
        BAMBOO,
        POPLAR
    }

    record Wood(String name, Kind kind) {
    }

    private static final Map<String, List<String>> LOGS = new LinkedHashMap<>();
    private static final List<String> ALL_LOGS = new ArrayList<>();
    private static final List<String> ALL_BURNABLE_LOGS = new ArrayList<>();
    private static final List<String> ALL_OVERWORLD_LOGS = new ArrayList<>();
    private static final List<String> ALL_PLANKS = new ArrayList<>();
    private static final List<String> ALL_LEAVES = new ArrayList<>();
    private static final List<String> ALL_SAPLINGS = new ArrayList<>();
    private static final List<String> ALL_STAIRS = new ArrayList<>();
    private static final List<String> ALL_SLABS = new ArrayList<>();
    private static final List<String> ALL_FENCES = new ArrayList<>();
    private static final List<String> ALL_FENCE_GATES = new ArrayList<>();
    private static final List<String> ALL_DOORS = new ArrayList<>();
    private static final List<String> ALL_TRAPDOORS = new ArrayList<>();
    private static final List<String> ALL_BUTTONS = new ArrayList<>();
    private static final List<String> ALL_PRESSURE_PLATES = new ArrayList<>();
    private static final List<String> ALL_SIGNS = new ArrayList<>();
    private static final List<String> ALL_WALL_SIGNS = new ArrayList<>();
    private static final List<String> ALL_HANGING_SIGNS = new ArrayList<>();
    private static final List<String> ALL_WALL_HANGING_SIGNS = new ArrayList<>();
    private static final List<String> ALL_FUELS = new ArrayList<>();

    private WoodContent() {
    }

    static void register(ContentCatalog catalog) {
        LOGS.clear();
        ALL_LOGS.clear();
        ALL_BURNABLE_LOGS.clear();
        ALL_OVERWORLD_LOGS.clear();
        ALL_PLANKS.clear();
        ALL_LEAVES.clear();
        ALL_SAPLINGS.clear();
        ALL_STAIRS.clear();
        ALL_SLABS.clear();
        ALL_FENCES.clear();
        ALL_FENCE_GATES.clear();
        ALL_DOORS.clear();
        ALL_TRAPDOORS.clear();
        ALL_BUTTONS.clear();
        ALL_PRESSURE_PLATES.clear();
        ALL_SIGNS.clear();
        ALL_WALL_SIGNS.clear();
        ALL_HANGING_SIGNS.clear();
        ALL_WALL_HANGING_SIGNS.clear();
        ALL_FUELS.clear();
        MigratedContent.migrate(catalog, "migrated_blocks.tsv", "migrated_items.tsv");
        catalog.bindBlockTag("leaves", "mangrove_leaves");
        catalog.bindItemTag("leaves", "mangrove_leaves");
        catalog.bindBlockTag("mineable/axe", "mangrove_leaves", "muddy_mangrove_roots");
        catalog.bindBlockTag("mineable/hoe", "nether_wart_block", "shroomlight");
        catalog.bindBlockTag("nether_wart_block", "nether_wart_block");
        List<String> poplarLeafColors = loadPoplarLeafColors(catalog);
        for (Wood wood : loadWoods(catalog)) {
            registerWood(catalog, wood, poplarLeafColors);
        }
        bindTags(catalog);
    }

    private static List<Wood> loadWoods(ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/woods.tsv");
        List<Wood> woods = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (ResourceTsv.Row row : ResourceTsv.load(catalog.context().resources(), location, 2)) {
            String name = row.key();
            try {
                ResourceLocation.of(catalog.namespace(), name);
            } catch (IllegalArgumentException failure) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "invalid wood name '" + name + "': " + failure.getMessage());
            }
            if (!seen.add(name)) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "duplicate wood '" + name + "'");
            }
            Kind kind;
            try {
                kind = Kind.valueOf(row.column(1));
            } catch (IllegalArgumentException failure) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "unknown wood kind '" + row.column(1) + "'");
            }
            woods.add(new Wood(name, kind));
        }
        return List.copyOf(woods);
    }

    private static List<String> loadPoplarLeafColors(ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/poplar_leaves.tsv");
        List<ResourceTsv.Row> rows = ResourceTsv.load(catalog.context().resources(), location, 2);
        List<String> colors = new ArrayList<>(rows.size());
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
            String color = row.column(1);
            try {
                ResourceLocation.of(catalog.namespace(), color);
            } catch (IllegalArgumentException failure) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "invalid color '" + color + "': " + failure.getMessage());
            }
            if (!seen.add(color)) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "duplicate color '" + color + "'");
            }
            colors.add(color);
        }
        return List.copyOf(colors);
    }

    private static void registerWood(ContentCatalog catalog, Wood wood, List<String> poplarLeafColors) {
        String woodName = wood.name;
        List<String> woodLogs = new ArrayList<>();
        LOGS.put(woodName, woodLogs);

        if (wood.kind == Kind.BAMBOO) {
            registerBamboo(catalog, woodName, woodLogs);
        } else if (wood.kind == Kind.NETHER) {
            registerNether(catalog, woodName, woodLogs);
        } else {
            registerOverworldLike(catalog, wood, woodLogs, poplarLeafColors);
        }

        String planks = woodName + "_planks";
        String log = woodLogs.get(0);
        catalog.registerRecipe(planks, new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id(log))), catalog.id(planks), 4));
        registerStandardRecipes(catalog, wood, woodLogs.get(0), planks);
    }

    private static void registerOverworldLike(ContentCatalog catalog, Wood wood, List<String> woodLogs,
                                              List<String> poplarLeafColors) {
        String w = wood.name;
        String log = w + "_log";
        String bark = w + "_wood";
        String strippedLog = "stripped_" + w + "_log";
        String strippedBark = "stripped_" + w + "_wood";
        register(catalog, log, () -> Shapes.log(2.0f, ToolClass.AXE), 300, true);
        register(catalog, bark, () -> Shapes.log(2.0f, ToolClass.AXE), 300, true);
        register(catalog, strippedLog, () -> Shapes.log(2.0f, ToolClass.AXE), 300, true);
        register(catalog, strippedBark, () -> Shapes.log(2.0f, ToolClass.AXE), 300, true);
        woodLogs.add(log);
        woodLogs.add(bark);
        woodLogs.add(strippedLog);
        woodLogs.add(strippedBark);
        ALL_LOGS.addAll(woodLogs);
        ALL_BURNABLE_LOGS.addAll(woodLogs);
        ALL_OVERWORLD_LOGS.addAll(woodLogs);
        woodLogs.forEach(path -> ALL_FUELS.add(path));

        registerCommonPlanks(catalog, w);
        if (w.equals("mangrove")) {
            register(catalog, "mangrove_roots", () -> Shapes.nonFullSolid(0.7f, ToolClass.AXE), 300, true);
            register(catalog, "mangrove_propagule", () -> Shapes.sapling(0.0f), null, true, "mangrove_propagule");
            woodLogs.add("mangrove_roots");
            ALL_SAPLINGS.add("mangrove_propagule");
        } else if (w.equals("poplar")) {
            register(catalog, "poplar_sapling", () -> Shapes.sapling(0.0f), null, true, "poplar_sapling");
            ALL_SAPLINGS.add("poplar_sapling");
            for (String color : poplarLeafColors) {
                String leaves = color + "_poplar_leaves";
                catalog.ensureBlock(leaves, () -> Shapes.leaves(0.2f), item -> item.fuelTicks(100),
                        "poplar_sapling", 1);
                ALL_LEAVES.add(leaves);
                ALL_FUELS.add(leaves);
            }
        } else {
            String leaves = w + "_leaves";
            String sapling = w + "_sapling";
            register(catalog, sapling, () -> Shapes.sapling(0.0f), null, true, sapling);
            catalog.ensureBlock(leaves, () -> Shapes.leaves(0.2f), item -> item.fuelTicks(100), sapling, 1);
            ALL_LEAVES.add(leaves);
            ALL_SAPLINGS.add(sapling);
            ALL_FUELS.add(leaves);
        }
    }

    private static void registerNether(ContentCatalog catalog, String w, List<String> woodLogs) {
        String stem = w + "_stem";
        String hyphae = w + "_hyphae";
        String strippedStem = "stripped_" + w + "_stem";
        String strippedHyphae = "stripped_" + w + "_hyphae";
        register(catalog, stem, () -> Shapes.log(2.0f, ToolClass.AXE), 300, true);
        register(catalog, hyphae, () -> Shapes.log(2.0f, ToolClass.AXE), 300, true);
        register(catalog, strippedStem, () -> Shapes.log(2.0f, ToolClass.AXE), 300, true);
        register(catalog, strippedHyphae, () -> Shapes.log(2.0f, ToolClass.AXE), 300, true);
        woodLogs.add(stem);
        woodLogs.add(hyphae);
        woodLogs.add(strippedStem);
        woodLogs.add(strippedHyphae);
        ALL_LOGS.addAll(woodLogs);

        register(catalog, w + "_fungus", () -> Shapes.plantStage(0.0f).randomTickable(true), null, true, w + "_fungus");
        register(catalog, w + "_roots", () -> Shapes.plant(0.0f), null, true, w + "_roots");
        register(catalog, w + "_nylium", () -> Shapes.full(0.4f, ToolClass.PICKAXE), null, true, w + "_nylium");
        ALL_SAPLINGS.add(w + "_fungus");
        registerCommonPlanks(catalog, w);
        if (w.equals("warped")) {
            register(catalog, "warped_wart_block", () -> Shapes.full(1.0f, null), null, true, "warped_wart_block");
        }
    }

    private static void registerBamboo(ContentCatalog catalog, String w, List<String> woodLogs) {
        register(catalog, "bamboo_block", () -> Shapes.log(2.0f, ToolClass.AXE), 300, true);
        register(catalog, "stripped_bamboo_block", () -> Shapes.log(2.0f, ToolClass.AXE), 300, true);
        register(catalog, "bamboo", () -> Shapes.plantStage(1.0f)
                .collisionShape(BaseBlockShapes::bamboo).outlineShape(BaseBlockShapes::bamboo), null, true, "bamboo");
        register(catalog, "bamboo_sapling", () -> Shapes.plantStage(0.0f).randomTickable(true), null, false, "bamboo");
        woodLogs.add("bamboo_block");
        woodLogs.add("stripped_bamboo_block");
        ALL_LOGS.addAll(woodLogs);
        ALL_BURNABLE_LOGS.addAll(woodLogs);

        String planks = w + "_planks";
        register(catalog, planks, () -> Shapes.full(2.0f, ToolClass.AXE), 300, true);
        registerStandardBlockSet(catalog, w, planks, 2.0f, ToolClass.AXE);
        register(catalog, w + "_mosaic", () -> Shapes.full(2.0f, ToolClass.AXE), 300, true);
        register(catalog, w + "_mosaic_slab", () -> Shapes.slab(2.0f, ToolClass.AXE), 150, true);
        register(catalog, w + "_mosaic_stairs", () -> Shapes.stairs(2.0f, ToolClass.AXE), 300, true);
        ALL_SLABS.add(w + "_mosaic_slab");
        ALL_STAIRS.add(w + "_mosaic_stairs");
        catalog.registerRecipe(w + "_mosaic", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id(w + "_slab")),
                        ItemIngredient.of(catalog.id(w + "_slab"))),
                catalog.id(w + "_mosaic"), 1));
        registerSlabStairsRecipes(catalog, w + "_mosaic", w + "_mosaic_slab", w + "_mosaic_stairs");
        registerCommonFurniture(catalog, w, planks, "stripped_bamboo_block");
    }

    private static void registerCommonPlanks(ContentCatalog catalog, String w) {
        String planks = w + "_planks";
        register(catalog, planks, () -> Shapes.full(2.0f, ToolClass.AXE), 300, true);
        registerStandardBlockSet(catalog, w, planks, 2.0f, ToolClass.AXE);
        registerCommonFurniture(catalog, w, planks,
                w.equals("crimson") || w.equals("warped") ? "stripped_" + w + "_stem" : "stripped_" + w + "_log");
    }

    private static void registerStandardBlockSet(ContentCatalog catalog, String w, String planks, float hardness, ToolClass tool) {
        ALL_PLANKS.add(planks);
        register(catalog, w + "_stairs", () -> Shapes.stairs(hardness, tool), 300, true);
        register(catalog, w + "_slab", () -> Shapes.slab(hardness, tool), 150, true);
        register(catalog, w + "_fence", () -> Shapes.fence(hardness, tool), 300, true);
        register(catalog, w + "_fence_gate", () -> Shapes.fenceGate(hardness, tool), 300, true);
        ALL_STAIRS.add(w + "_stairs");
        ALL_SLABS.add(w + "_slab");
        ALL_FENCES.add(w + "_fence");
        ALL_FENCE_GATES.add(w + "_fence_gate");
    }

    private static void registerCommonFurniture(ContentCatalog catalog, String w, String planks, String strippedLog) {
        float hardness = 2.0f;
        ToolClass tool = ToolClass.AXE;
        register(catalog, w + "_door", () -> Shapes.door(3.0f, tool), 300, true);
        register(catalog, w + "_trapdoor", () -> Shapes.trapdoor(3.0f, tool), 300, true);
        register(catalog, w + "_pressure_plate", () -> Shapes.pressurePlate(0.5f, tool), 300, true);
        register(catalog, w + "_button", () -> Shapes.button(0.5f, tool), 100, true);
        String sign = w + "_sign";
        String wallSign = w + "_wall_sign";
        String hangingSign = w + "_hanging_sign";
        String wallHangingSign = w + "_wall_hanging_sign";
        register(catalog, sign, () -> Shapes.sign(1.0f).blockEntityType(ContentIds.base("sign")), 300, true);
        catalog.ensureWallBlock(wallSign, () -> Shapes.wallSign(1.0f).blockEntityType(ContentIds.base("sign")),
                sign);
        register(catalog, hangingSign, () -> Shapes.hangingSign(1.0f)
                .blockEntityType(ContentIds.base("hanging_sign")), 300, true);
        catalog.ensureWallBlock(wallHangingSign, () -> Shapes.wallHangingSign(1.0f)
                .blockEntityType(ContentIds.base("hanging_sign")), hangingSign);
        register(catalog, w + "_shelf", () -> Shapes.nonFullSolid(hardness, tool)
                .property(Shapes.FACING).property(Shapes.POWERED), 300, true);
        ALL_DOORS.add(w + "_door");
        ALL_TRAPDOORS.add(w + "_trapdoor");
        ALL_PRESSURE_PLATES.add(w + "_pressure_plate");
        ALL_BUTTONS.add(w + "_button");
        ALL_SIGNS.add(sign);
        ALL_WALL_SIGNS.add(wallSign);
        ALL_HANGING_SIGNS.add(hangingSign);
        ALL_WALL_HANGING_SIGNS.add(wallHangingSign);
        ALL_FUELS.add(planks);
        ALL_FUELS.add(w + "_stairs");
        ALL_FUELS.add(w + "_slab");
        ALL_FUELS.add(w + "_fence");
        ALL_FUELS.add(w + "_fence_gate");
        ALL_FUELS.add(w + "_door");
        ALL_FUELS.add(w + "_trapdoor");
        ALL_FUELS.add(w + "_pressure_plate");
        ALL_FUELS.add(w + "_button");
        ALL_FUELS.add(w + "_sign");
        ALL_FUELS.add(w + "_hanging_sign");
        ALL_FUELS.add(w + "_shelf");
    }

    private static void registerStandardRecipes(ContentCatalog catalog, Wood wood, String log, String planks) {
        String w = wood.name;
        String stripped = switch (wood.kind) {
            case NETHER -> "stripped_" + w + "_stem";
            case BAMBOO -> "stripped_bamboo_block";
            default -> "stripped_" + w + "_log";
        };
        registerSlabStairsRecipes(catalog, planks, w + "_slab", w + "_stairs");
        catalog.registerRecipe(w + "_fence", new ShapedRecipe(
                List.of("P P", "PSP"),
                Map.of('P', ItemIngredient.of(catalog.id(planks)),
                        'S', new TagIngredient(ContentIds.STICKS)),
                catalog.id(w + "_fence"), 3));
        catalog.registerRecipe(w + "_fence_gate", new ShapedRecipe(
                List.of("SPS", "SPS"),
                Map.of('P', ItemIngredient.of(catalog.id(planks)),
                        'S', new TagIngredient(ContentIds.STICKS)),
                catalog.id(w + "_fence_gate"), 1));
        catalog.registerRecipe(w + "_door", new ShapedRecipe(
                List.of("PP", "PP", "PP"),
                Map.of('P', ItemIngredient.of(catalog.id(planks))),
                catalog.id(w + "_door"), 3));
        catalog.registerRecipe(w + "_trapdoor", new ShapedRecipe(
                List.of("PPP", "PPP"),
                Map.of('P', ItemIngredient.of(catalog.id(planks))),
                catalog.id(w + "_trapdoor"), 2));
        catalog.registerRecipe(w + "_pressure_plate", new ShapedRecipe(
                List.of("PP"),
                Map.of('P', ItemIngredient.of(catalog.id(planks))),
                catalog.id(w + "_pressure_plate"), 1));
        catalog.registerRecipe(w + "_button", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id(planks))),
                catalog.id(w + "_button"), 1));
        catalog.registerRecipe(w + "_sign", new ShapedRecipe(
                List.of("PPP", "PPP", " S "),
                Map.of('P', ItemIngredient.of(catalog.id(planks)),
                        'S', new TagIngredient(ContentIds.STICKS)),
                catalog.id(w + "_sign"), 3));
        catalog.registerRecipe(w + "_hanging_sign", new ShapedRecipe(
                List.of("P P", "SSS", "SSS"),
                Map.of('P', ItemIngredient.of(catalog.id(planks)),
                        'S', ItemIngredient.of(catalog.id(stripped))),
                catalog.id(w + "_hanging_sign"), 6));
        catalog.registerRecipe(w + "_shelf", new ShapedRecipe(
                List.of("PPP", " S "),
                Map.of('P', ItemIngredient.of(catalog.id(planks)),
                        'S', new TagIngredient(ContentIds.STICKS)),
                catalog.id(w + "_shelf"), 1));
        if (wood.kind == Kind.NETHER) {
            catalog.registerRecipe(w + "_hyphae", new ShapedRecipe(
                    List.of("LL", "LL"),
                    Map.of('L', ItemIngredient.of(catalog.id(w + "_stem"))),
                    catalog.id(w + "_hyphae"), 3));
        } else if (wood.kind != Kind.BAMBOO) {
            catalog.registerRecipe(w + "_wood", new ShapedRecipe(
                    List.of("LL", "LL"),
                    Map.of('L', ItemIngredient.of(catalog.id(log))),
                    catalog.id(w + "_wood"), 3));
        }
        if (wood.kind == Kind.BAMBOO) {
            catalog.registerRecipe("bamboo_mosaic_slab", new ShapedRecipe(
                    List.of("MMM"),
                    Map.of('M', ItemIngredient.of(catalog.id("bamboo_mosaic"))),
                    catalog.id("bamboo_mosaic_slab"), 6));
            catalog.registerRecipe("bamboo_mosaic_stairs", new ShapedRecipe(
                    List.of("M  ", "MM ", "MMM"),
                    Map.of('M', ItemIngredient.of(catalog.id("bamboo_mosaic"))),
                    catalog.id("bamboo_mosaic_stairs"), 4));
        }
    }

    private static void registerSlabStairsRecipes(ContentCatalog catalog, String base, String slab, String stairs) {
        catalog.registerRecipe(slab, new ShapedRecipe(
                List.of("PPP"),
                Map.of('P', ItemIngredient.of(catalog.id(base))),
                catalog.id(slab), 6));
        catalog.registerRecipe(stairs, new ShapedRecipe(
                List.of("P  ", "PP ", "PPP"),
                Map.of('P', ItemIngredient.of(catalog.id(base))),
                catalog.id(stairs), 4));
    }

    private static void register(
            ContentCatalog catalog,
            String path,
            ContentCatalog.BlockSettingsBuilder settings,
            Integer fuelTicks,
            boolean hasItem) {
        register(catalog, path, settings, fuelTicks, hasItem, path);
    }

    private static void register(
            ContentCatalog catalog,
            String path,
            ContentCatalog.BlockSettingsBuilder settings,
            Integer fuelTicks,
            boolean hasItem,
            String lootDrop) {
        if (hasItem) {
            catalog.ensureBlock(path, settings, builder -> {
                if (fuelTicks != null) {
                    builder.fuelTicks(fuelTicks);
                }
            }, lootDrop, 1);
        } else {
            catalog.ensureWallBlock(path, settings, lootDrop);
        }
    }

    private static void bindTags(ContentCatalog catalog) {
        catalog.bindBlockTag("logs", ALL_LOGS);
        catalog.bindBlockTag("logs_that_burn", ALL_BURNABLE_LOGS);
        catalog.bindBlockTag("overworld_natural_logs", ALL_OVERWORLD_LOGS);
        catalog.bindBlockTag("planks", ALL_PLANKS);
        catalog.bindBlockTag("leaves", ALL_LEAVES);
        catalog.bindBlockTag("saplings", ALL_SAPLINGS);
        catalog.bindBlockTag("stairs", ALL_STAIRS);
        catalog.bindBlockTag("wooden_stairs", ALL_STAIRS);
        catalog.bindBlockTag("slabs", ALL_SLABS);
        catalog.bindBlockTag("wooden_slabs", ALL_SLABS);
        catalog.bindBlockTag("fences", ALL_FENCES);
        catalog.bindBlockTag("wooden_fences", ALL_FENCES);
        catalog.bindBlockTag("fence_gates", ALL_FENCE_GATES);
        catalog.bindBlockTag("wooden_fence_gates", ALL_FENCE_GATES);
        catalog.bindBlockTag("doors", ALL_DOORS);
        catalog.bindBlockTag("wooden_doors", ALL_DOORS);
        catalog.bindBlockTag("trapdoors", ALL_TRAPDOORS);
        catalog.bindBlockTag("wooden_trapdoors", ALL_TRAPDOORS);
        catalog.bindBlockTag("buttons", ALL_BUTTONS);
        catalog.bindBlockTag("wooden_buttons", ALL_BUTTONS);
        catalog.bindBlockTag("pressure_plates", ALL_PRESSURE_PLATES);
        catalog.bindBlockTag("wooden_pressure_plates", ALL_PRESSURE_PLATES);
        catalog.bindBlockTag("standing_signs", ALL_SIGNS);
        catalog.bindBlockTag("signs", ALL_SIGNS);
        catalog.bindBlockTag("wall_signs", ALL_WALL_SIGNS);
        catalog.bindBlockTag("all_signs", ALL_SIGNS);
        catalog.bindBlockTag("all_signs", ALL_WALL_SIGNS);
        catalog.bindBlockTag("all_hanging_signs", ALL_HANGING_SIGNS);
        catalog.bindBlockTag("all_hanging_signs", ALL_WALL_HANGING_SIGNS);
        catalog.bindBlockTag("ceiling_hanging_signs", ALL_HANGING_SIGNS);
        catalog.bindBlockTag("hanging_signs", ALL_HANGING_SIGNS);
        catalog.bindBlockTag("wall_hanging_signs", ALL_WALL_HANGING_SIGNS);
        catalog.bindBlockTag("bamboo_blocks", "bamboo_block", "stripped_bamboo_block");
        catalog.bindBlockTag("crimson_stems", LOGS.get("crimson"));
        catalog.bindBlockTag("warped_stems", LOGS.get("warped"));
        catalog.bindBlockTag("mineable/axe", ALL_LOGS);
        catalog.bindBlockTag("mineable/axe", ALL_PLANKS);
        for (Map.Entry<String, List<String>> entry : LOGS.entrySet()) {
            catalog.bindBlockTag(entry.getKey() + "_logs", entry.getValue());
        }
        catalog.bindItemTag("logs", ALL_LOGS);
        catalog.bindItemTag("logs_that_burn", ALL_BURNABLE_LOGS);
        catalog.bindItemTag("planks", ALL_PLANKS);
        catalog.bindItemTag("leaves", ALL_LEAVES);
        catalog.bindItemTag("saplings", ALL_SAPLINGS);
        catalog.bindItemTag("stairs", ALL_STAIRS);
        catalog.bindItemTag("wooden_stairs", ALL_STAIRS);
        catalog.bindItemTag("slabs", ALL_SLABS);
        catalog.bindItemTag("wooden_slabs", ALL_SLABS);
        catalog.bindItemTag("fences", ALL_FENCES);
        catalog.bindItemTag("wooden_fences", ALL_FENCES);
        catalog.bindItemTag("fence_gates", ALL_FENCE_GATES);
        catalog.bindItemTag("doors", ALL_DOORS);
        catalog.bindItemTag("wooden_doors", ALL_DOORS);
        catalog.bindItemTag("trapdoors", ALL_TRAPDOORS);
        catalog.bindItemTag("wooden_trapdoors", ALL_TRAPDOORS);
        catalog.bindItemTag("buttons", ALL_BUTTONS);
        catalog.bindItemTag("wooden_buttons", ALL_BUTTONS);
        catalog.bindItemTag("pressure_plates", ALL_PRESSURE_PLATES);
        catalog.bindItemTag("wooden_pressure_plates", ALL_PRESSURE_PLATES);
        catalog.bindItemTag("signs", ALL_SIGNS);
        catalog.bindItemTag("hanging_signs", ALL_HANGING_SIGNS);
        catalog.bindItemTag("bamboo_blocks", "bamboo_block", "stripped_bamboo_block");
        catalog.bindItemTag("crimson_stems", LOGS.get("crimson"));
        catalog.bindItemTag("warped_stems", LOGS.get("warped"));
        for (Map.Entry<String, List<String>> entry : LOGS.entrySet()) {
            catalog.bindItemTag(entry.getKey() + "_logs", entry.getValue());
        }
        catalog.bindItemTag("fuels", ALL_FUELS);
    }
}
