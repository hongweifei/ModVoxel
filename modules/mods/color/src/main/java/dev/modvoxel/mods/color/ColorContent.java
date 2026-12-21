package dev.modvoxel.mods.color;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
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
 * 十六色羊毛、地毯、混凝土、赤土、玻璃、蜡烛、横幅、床和潜影盒系列，配有方块物品、官方路径配方、战利品桌子和颜色标签。
 */
final class ColorContent {

    private record ColorBlockRow(String key, String suffix, String shape, float hardness,
                                 ToolClass tool, ResourceLocation blockEntity, int maxStack,
                                 String wallOf, List<String> blockTags, List<String> itemTags) {
    }

    private static final Map<String, List<String>> BLOCK_TAGS = new LinkedHashMap<>();
    private static final Map<String, List<String>> ITEM_TAGS = new LinkedHashMap<>();
    private static final List<String> ALL_DYES = new ArrayList<>();

    private ColorContent() {
    }

    static void register(ContentCatalog catalog) {
        BLOCK_TAGS.clear();
        ITEM_TAGS.clear();
        ALL_DYES.clear();
        for (String tag : loadTagNames(catalog)) {
            BLOCK_TAGS.put(tag, new ArrayList<>());
            ITEM_TAGS.put(tag, new ArrayList<>());
        }
        ensureBaseMaterials(catalog);
        MigratedContent.migrate(catalog, "migrated_blocks.tsv", "migrated_items.tsv");
        List<ColorBlockRow> colorBlocks = loadColorBlocks(catalog);
        for (String color : loadColors(catalog)) {
            registerColor(catalog, color, colorBlocks);
        }
        bindTags(catalog);
    }

    private static List<ColorBlockRow> loadColorBlocks(ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/color_blocks.tsv");
        List<ResourceTsv.Row> rows = ResourceTsv.load(catalog.context().resources(), location, 10);
        List<ColorBlockRow> blocks = new ArrayList<>(rows.size());
        java.util.Set<String> shapes = java.util.Set.of("full", "carpet", "transparent_full",
                "pane", "candle", "banner", "wall_banner", "bed", "slab", "stairs");
        for (ResourceTsv.Row row : rows) {
            String key = row.column(0);
            String suffix = row.column(1);
            String shape = row.column(2);
            if (!shapes.contains(shape)) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "unknown shape '" + shape + "'");
            }
            float hardness = parseFloat(location, row, row.column(3), "hardness");
            if (!Float.isFinite(hardness) || hardness < 0.0f) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "hardness must be finite and non-negative, got " + row.column(3));
            }
            ToolClass tool = parseTool(location, row, row.column(4));
            ResourceLocation blockEntity = row.column(5).equals("-")
                    ? null : parseLocation(location, row, row.column(5));
            int maxStack = row.column(6).equals("-") ? 0 : parseInt(location, row, row.column(6), "max_stack");
            if (row.column(6).equals("-") == false && maxStack != 1) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "max_stack must be 1 or -");
            }
            String wallOf = row.column(7).equals("-") ? null : row.column(7);
            List<String> blockTags = parseTags(location, row, row.column(8), key);
            List<String> itemTags = parseTags(location, row, row.column(9), key);
            if (!suffix.startsWith("_") || suffix.length() < 2) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "suffix must start with '_' and have content, got '" + suffix + "'");
            }
            blocks.add(new ColorBlockRow(key, suffix, shape, hardness, tool, blockEntity, maxStack,
                    wallOf, blockTags, itemTags));
        }
        return List.copyOf(blocks);
    }

    private static List<String> parseTags(ResourceLocation location, ResourceTsv.Row row,
                                          String field, String key) {
        if (field.equals("-")) {
            return List.of();
        }
        List<String> tags = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String tag : field.split("\\|", -1)) {
            if (tag.isBlank()) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "empty tag in row '" + key + "'");
            }
            if (!seen.add(tag)) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "duplicate tag '" + tag + "' for '" + key + "'");
            }
            tags.add(tag);
        }
        return List.copyOf(tags);
    }

    private static float parseFloat(ResourceLocation location, ResourceTsv.Row row,
                                    String value, String column) {
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException failure) {
            throw ResourceTsv.invalid(location, row.lineNumber(),
                    "invalid number column '" + column + "': '" + value + "'");
        }
    }

    private static int parseInt(ResourceLocation location, ResourceTsv.Row row,
                                String value, String column) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException failure) {
            throw ResourceTsv.invalid(location, row.lineNumber(),
                    "invalid integer column '" + column + "': '" + value + "'");
        }
    }

    private static ToolClass parseTool(ResourceLocation location, ResourceTsv.Row row, String value) {
        if (value.equals("-")) {
            return null;
        }
        try {
            return ToolClass.valueOf(value);
        } catch (IllegalArgumentException failure) {
            throw ResourceTsv.invalid(location, row.lineNumber(), "unknown tool '" + value + "'");
        }
    }

    private static ResourceLocation parseLocation(ResourceLocation location, ResourceTsv.Row row, String value) {
        try {
            return ResourceLocation.parse(value);
        } catch (IllegalArgumentException failure) {
            throw ResourceTsv.invalid(location, row.lineNumber(),
                    "invalid resource location '" + value + "': " + failure.getMessage());
        }
    }

    private static List<String> loadTagNames(ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/tag_names.tsv");
        List<ResourceTsv.Row> rows = ResourceTsv.load(catalog.context().resources(), location, 2);
        List<String> tags = new ArrayList<>(rows.size());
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
            String tag = row.column(1);
            try {
                ResourceLocation.of(catalog.namespace(), tag);
            } catch (IllegalArgumentException failure) {
                throw ResourceTsv.invalid(location, row.lineNumber(),
                        "invalid tag path '" + tag + "': " + failure.getMessage());
            }
            if (!seen.add(tag)) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "duplicate tag '" + tag + "'");
            }
            tags.add(tag);
        }
        return List.copyOf(tags);
    }

    private static List<String> loadColors(ContentCatalog catalog) {
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/colors.tsv");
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
                        "invalid color path '" + color + "': " + failure.getMessage());
            }
            if (!seen.add(color)) {
                throw ResourceTsv.invalid(location, row.lineNumber(), "duplicate color '" + color + "'");
            }
            colors.add(color);
        }
        return List.copyOf(colors);
    }

    private static void ensureBaseMaterials(ContentCatalog catalog) {
        catalog.ensureItem("shulker_shell", null);
        catalog.ensureBlock("glass", () -> BlockSettings.builder().opaque(false).hardness(0.3f), null, "glass", 1);
        catalog.registerRecipe("smelt_sand_glass", new CookingRecipe(
                ItemIngredient.of(catalog.id("sand")), catalog.id("glass"), 1, 200, CookingMethod.SMELTING));
        catalog.ensureBlock("terracotta", () -> Shapes.full(1.25f, ToolClass.PICKAXE), null, "terracotta", 1);
        catalog.ensureBlock("glass_pane", () -> Shapes.pane(0.3f), null, "glass_pane", 1);
        catalog.registerRecipe("glass_pane", new ShapedRecipe(
                List.of("GGG", "GGG"),
                Map.of('G', ItemIngredient.of(catalog.id("glass"))),
                catalog.id("glass_pane"), 16));
        catalog.ensureBlock("shulker_box", () -> Shapes.full(2.0f, null)
                .blockEntityType(ContentIds.base("shulker_box")), builder -> builder.maxStackSize(1),
                "shulker_box", 1);
        catalog.registerRecipe("shulker_box", new ShapedRecipe(
                List.of("S", "C", "S"),
                Map.of('S', ItemIngredient.of(catalog.id("shulker_shell")),
                        'C', ItemIngredient.of(catalog.id("chest"))),
                catalog.id("shulker_box"), 1));
    }

    private static void registerColor(ContentCatalog catalog, String color, List<ColorBlockRow> blocks) {
        catalog.ensureItem(color + "_dye", null);
        ALL_DYES.add(color + "_dye");
        for (ColorBlockRow row : blocks) {
            registerColorBlock(catalog, color, row);
        }
        registerRecipes(catalog, color);
    }

    private static void registerColorBlock(ContentCatalog catalog, String color, ColorBlockRow row) {
        String path = color + row.suffix();
        for (String tag : row.blockTags()) {
            if (!BLOCK_TAGS.containsKey(tag)) {
                throw new IllegalStateException("Unknown block tag '" + tag + "' in color_blocks.tsv row '"
                        + row.key() + "'");
            }
        }
        for (String tag : row.itemTags()) {
            if (!ITEM_TAGS.containsKey(tag)) {
                throw new IllegalStateException("Unknown item tag '" + tag + "' in color_blocks.tsv row '"
                        + row.key() + "'");
            }
        }
        if (row.maxStack() > 0 && row.itemTags().isEmpty() && row.wallOf() == null) {
            throw new IllegalStateException("Item max stack without item row in color_blocks.tsv: " + row.key());
        }
        if (row.wallOf() != null) {
            String drop = color + row.wallOf();
            catalog.ensureWallBlock(path, () -> shapeFor(row, row.hardness()), drop);
        } else {
            java.util.function.Consumer<dev.modvoxel.api.content.ItemSettings.Builder> customizer =
                    row.maxStack() > 0 ? builder -> builder.maxStackSize(row.maxStack()) : null;
            catalog.ensureBlock(path, () -> shapeFor(row, row.hardness()), customizer, path, 1);
        }
        for (String tag : row.blockTags()) {
            BLOCK_TAGS.get(tag).add(path);
        }
        if (row.wallOf() == null) {
            for (String tag : row.itemTags()) {
                ITEM_TAGS.get(tag).add(path);
            }
        }
    }

    private static BlockSettings.Builder shapeFor(ColorBlockRow row, float hardness) {
        BlockSettings.Builder builder = switch (row.shape()) {
            case "full" -> Shapes.full(hardness, row.tool());
            case "carpet" -> Shapes.carpet(hardness);
            case "transparent_full" -> Shapes.transparentFull(hardness, row.tool());
            case "pane" -> Shapes.pane(hardness, row.tool());
            case "candle" -> Shapes.candle(hardness);
            case "banner" -> Shapes.banner(hardness);
            case "wall_banner" -> Shapes.wallBanner(hardness);
            case "bed" -> Shapes.bed(hardness);
            case "slab" -> Shapes.slab(hardness, row.tool());
            case "stairs" -> Shapes.stairs(hardness, row.tool());
            default -> throw new IllegalStateException("Unknown color block shape '" + row.shape() + "'");
        };
        if (row.blockEntity() != null) {
            builder.blockEntityType(row.blockEntity());
        }
        return builder;
    }

    private static void registerRecipes(ContentCatalog catalog, String color) {
        String wool = color + "_wool";
        String dye = color + "_dye";
        String whiteWool = "white_wool";
        String whiteCarpet = "white_carpet";
        String whiteBed = "white_bed";
        if (color.equals("white")) {
            catalog.registerRecipe("white_wool_from_string", new ShapelessRecipe(
                    List.of(ItemIngredient.of(catalog.id("string")),
                            ItemIngredient.of(catalog.id("string")),
                            ItemIngredient.of(catalog.id("string")),
                            ItemIngredient.of(catalog.id("string"))),
                    catalog.id(whiteWool), 1));
        } else {
            catalog.registerRecipe("dye_" + color + "_wool", new ShapelessRecipe(
                    List.of(ItemIngredient.of(catalog.id(whiteWool)),
                            ItemIngredient.of(catalog.id(dye))),
                    catalog.id(wool), 1));
        }
        catalog.registerRecipe(color + "_carpet", new ShapedRecipe(
                List.of("WW"),
                Map.of('W', ItemIngredient.of(catalog.id(wool))),
                catalog.id(color + "_carpet"), 3));
        catalog.registerRecipe("dye_" + color + "_carpet", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id(whiteCarpet)),
                        ItemIngredient.of(catalog.id(dye))),
                catalog.id(color + "_carpet"), 1));
        catalog.registerRecipe(color + "_bed", new ShapedRecipe(
                List.of("WWW", "PPP"),
                Map.of('W', ItemIngredient.of(catalog.id(wool)),
                        'P', new TagIngredient(ContentIds.PLANKS)),
                catalog.id(color + "_bed"), 1));
        catalog.registerRecipe("dye_" + color + "_bed", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id(whiteBed)),
                        ItemIngredient.of(catalog.id(dye))),
                catalog.id(color + "_bed"), 1));
        catalog.registerRecipe(color + "_wool_slab", new ShapedRecipe(
                List.of("WWW"),
                Map.of('W', ItemIngredient.of(catalog.id(wool))),
                catalog.id(color + "_wool_slab"), 6));
        catalog.registerRecipe(color + "_wool_stairs", new ShapedRecipe(
                List.of("W  ", "WW ", "WWW"),
                Map.of('W', ItemIngredient.of(catalog.id(wool))),
                catalog.id(color + "_wool_stairs"), 4));
        catalog.registerRecipe(color + "_concrete_powder", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("sand")),
                        ItemIngredient.of(catalog.id("sand")),
                        ItemIngredient.of(catalog.id("sand")),
                        ItemIngredient.of(catalog.id("sand")),
                        ItemIngredient.of(catalog.id("gravel")),
                        ItemIngredient.of(catalog.id("gravel")),
                        ItemIngredient.of(catalog.id("gravel")),
                        ItemIngredient.of(catalog.id("gravel")),
                        ItemIngredient.of(catalog.id(dye))),
                catalog.id(color + "_concrete_powder"), 8));
        String concrete = color + "_concrete";
        catalog.registerRecipe(color + "_concrete_slab", new ShapedRecipe(
                List.of("CCC"),
                Map.of('C', ItemIngredient.of(catalog.id(concrete))),
                catalog.id(color + "_concrete_slab"), 6));
        catalog.registerRecipe(color + "_concrete_stairs", new ShapedRecipe(
                List.of("C  ", "CC ", "CCC"),
                Map.of('C', ItemIngredient.of(catalog.id(concrete))),
                catalog.id(color + "_concrete_stairs"), 4));
        List<Ingredient> terracottaIngredients = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            terracottaIngredients.add(ItemIngredient.of(catalog.id("terracotta")));
        }
        terracottaIngredients.add(ItemIngredient.of(catalog.id(dye)));
        catalog.registerRecipe(color + "_terracotta", new ShapelessRecipe(
                terracottaIngredients, catalog.id(color + "_terracotta"), 8));
        catalog.registerRecipe(color + "_glazed_terracotta", new CookingRecipe(
                ItemIngredient.of(catalog.id(color + "_terracotta")),
                catalog.id(color + "_glazed_terracotta"), 1, 200, CookingMethod.SMELTING));
        List<Ingredient> glassIngredients = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            glassIngredients.add(ItemIngredient.of(catalog.id("glass")));
        }
        glassIngredients.add(ItemIngredient.of(catalog.id(dye)));
        catalog.registerRecipe(color + "_stained_glass", new ShapelessRecipe(
                glassIngredients, catalog.id(color + "_stained_glass"), 8));
        catalog.registerRecipe(color + "_stained_glass_pane", new ShapedRecipe(
                List.of("SSS", "SSS"),
                Map.of('S', ItemIngredient.of(catalog.id(color + "_stained_glass"))),
                catalog.id(color + "_stained_glass_pane"), 16));
        catalog.registerRecipe(color + "_candle", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("string")),
                        ItemIngredient.of(catalog.id(dye))),
                catalog.id(color + "_candle"), 1));
        catalog.registerRecipe(color + "_banner", new ShapedRecipe(
                List.of("WWW", "WWW", " S "),
                Map.of('W', ItemIngredient.of(catalog.id(wool)),
                        'S', new TagIngredient(ContentIds.STICKS)),
                catalog.id(color + "_banner"), 1));
        catalog.registerRecipe(color + "_shulker_box", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("shulker_box")),
                        ItemIngredient.of(catalog.id(dye))),
                catalog.id(color + "_shulker_box"), 1));
    }

    private static void bindTags(ContentCatalog catalog) {
        for (Map.Entry<String, List<String>> entry : BLOCK_TAGS.entrySet()) {
            catalog.bindBlockTag(entry.getKey(), entry.getValue());
        }
        for (Map.Entry<String, List<String>> entry : ITEM_TAGS.entrySet()) {
            catalog.bindItemTag(entry.getKey(), entry.getValue());
        }
        catalog.bindItemTag("dyes", ALL_DYES);
        catalog.bindItemTag("cat_collar_dyes", ALL_DYES);
        catalog.bindItemTag("sheep_wool_dyes", ALL_DYES);
        catalog.bindItemTag("loom_dyes", ALL_DYES);
        catalog.bindItemTag("wolf_collar_dyes", ALL_DYES);
        catalog.bindItemTag("cauldron_can_remove_dye", ALL_DYES);
        catalog.bindBlockTag("candles", "candle");
        catalog.bindItemTag("candles", "candle");
        catalog.registerRecipe("candle", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("string")), ItemIngredient.of(catalog.id("honeycomb"))),
                catalog.id("candle"), 1));
        for (String color : loadColors(catalog)) {
            catalog.bindBlockTag("candle_cakes", color + "_candle_cake");
        }
        catalog.bindBlockTag("candle_cakes", "candle_cake");
    }
}
