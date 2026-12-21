package dev.modvoxel.mods.color;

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
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 十六色羊毛、地毯、混凝土、赤土、玻璃、蜡烛、横幅、床和潜影盒系列，配有方块物品、官方路径配方、战利品桌子和颜色标签。
 */
final class ColorContent {

    static final List<String> COLORS = List.of(
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");

    private static final Map<String, List<String>> BLOCK_TAGS = new LinkedHashMap<>();
    private static final Map<String, List<String>> ITEM_TAGS = new LinkedHashMap<>();
    private static final List<String> ALL_DYES = new ArrayList<>();

    private ColorContent() {
    }

    static void register(ContentCatalog catalog) {
        BLOCK_TAGS.clear();
        ITEM_TAGS.clear();
        ALL_DYES.clear();
        for (String tag : List.of("wool", "wool_carpets", "carpets", "concrete", "concrete_powders",
                "concrete_slabs", "concrete_stairs", "terracotta", "glazed_terracotta", "candles",
                "banners", "beds", "shulker_boxes", "wool_slabs", "wool_stairs", "impermeable")) {
            BLOCK_TAGS.put(tag, new ArrayList<>());
        }
        for (String tag : List.of("wool", "wool_carpets", "carpets", "concrete", "concrete_powders",
                "concrete_slabs", "concrete_stairs", "terracotta", "glazed_terracotta", "candles",
                "banners", "beds", "shulker_boxes", "wool_slabs", "wool_stairs", "impermeable")) {
            ITEM_TAGS.put(tag, new ArrayList<>());
        }
        ensureBaseMaterials(catalog);
        for (String color : COLORS) {
            registerColor(catalog, color);
        }
        bindTags(catalog);
    }

    private static void ensureBaseMaterials(ContentCatalog catalog) {
        catalog.ensureItem("string", null);
        catalog.ensureItem("shulker_shell", null);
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

    private static void registerColor(ContentCatalog catalog, String color) {
        catalog.ensureItem(color + "_dye", null);
        ALL_DYES.add(color + "_dye");

        String wool = color + "_wool";
        catalog.ensureBlock(wool, () -> Shapes.full(0.8f, null), null, wool, 1);
        BLOCK_TAGS.get("wool").add(wool);
        ITEM_TAGS.get("wool").add(wool);

        String carpet = color + "_carpet";
        catalog.ensureBlock(carpet, () -> Shapes.carpet(0.1f), null, carpet, 1);
        BLOCK_TAGS.get("carpets").add(carpet);
        BLOCK_TAGS.get("wool_carpets").add(carpet);
        ITEM_TAGS.get("carpets").add(carpet);
        ITEM_TAGS.get("wool_carpets").add(carpet);

        String concrete = color + "_concrete";
        catalog.ensureBlock(concrete, () -> Shapes.full(1.8f, ToolClass.PICKAXE), null, concrete, 1);
        BLOCK_TAGS.get("concrete").add(concrete);
        ITEM_TAGS.get("concrete").add(concrete);

        String powder = color + "_concrete_powder";
        catalog.ensureBlock(powder, () -> Shapes.full(0.5f, ToolClass.SHOVEL), null, powder, 1);
        BLOCK_TAGS.get("concrete_powders").add(powder);
        ITEM_TAGS.get("concrete_powders").add(powder);

        String terracotta = color + "_terracotta";
        catalog.ensureBlock(terracotta, () -> Shapes.full(1.25f, ToolClass.PICKAXE), null, terracotta, 1);
        BLOCK_TAGS.get("terracotta").add(terracotta);
        ITEM_TAGS.get("terracotta").add(terracotta);

        String glazed = color + "_glazed_terracotta";
        catalog.ensureBlock(glazed, () -> Shapes.full(1.4f, ToolClass.PICKAXE), null, glazed, 1);
        BLOCK_TAGS.get("glazed_terracotta").add(glazed);
        ITEM_TAGS.get("glazed_terracotta").add(glazed);

        String glass = color + "_stained_glass";
        catalog.ensureBlock(glass, () -> Shapes.transparentFull(0.3f, null), null, glass, 1);
        String pane = color + "_stained_glass_pane";
        catalog.ensureBlock(pane, () -> Shapes.pane(0.3f), null, pane, 1);

        String candle = color + "_candle";
        catalog.ensureBlock(candle, () -> Shapes.candle(0.1f), null, candle, 1);
        BLOCK_TAGS.get("candles").add(candle);
        ITEM_TAGS.get("candles").add(candle);

        String banner = color + "_banner";
        catalog.ensureBlock(banner, () -> Shapes.banner(0.1f), null, banner, 1);
        String wallBanner = color + "_wall_banner";
        catalog.ensureWallBlock(wallBanner, () -> Shapes.wallBanner(0.1f), banner);
        BLOCK_TAGS.get("banners").add(banner);
        BLOCK_TAGS.get("banners").add(wallBanner);
        ITEM_TAGS.get("banners").add(banner);

        String bed = color + "_bed";
        catalog.ensureBlock(bed, () -> Shapes.bed(0.2f).blockEntityType(ContentIds.base("bed")),
                builder -> builder.maxStackSize(1), bed, 1);
        BLOCK_TAGS.get("beds").add(bed);
        ITEM_TAGS.get("beds").add(bed);

        String shulker = color + "_shulker_box";
        catalog.ensureBlock(shulker, () -> Shapes.full(2.0f, null)
                .blockEntityType(ContentIds.base("shulker_box")),
                builder -> builder.maxStackSize(1), shulker, 1);
        BLOCK_TAGS.get("shulker_boxes").add(shulker);
        ITEM_TAGS.get("shulker_boxes").add(shulker);

        String woolSlab = color + "_wool_slab";
        String woolStairs = color + "_wool_stairs";
        catalog.ensureBlock(woolSlab, () -> Shapes.slab(0.8f, null), null, woolSlab, 1);
        catalog.ensureBlock(woolStairs, () -> Shapes.stairs(0.8f, null), null, woolStairs, 1);
        BLOCK_TAGS.get("wool_slabs").add(woolSlab);
        ITEM_TAGS.get("wool_slabs").add(woolSlab);
        BLOCK_TAGS.get("wool_stairs").add(woolStairs);
        ITEM_TAGS.get("wool_stairs").add(woolStairs);

        String concreteSlab = color + "_concrete_slab";
        String concreteStairs = color + "_concrete_stairs";
        catalog.ensureBlock(concreteSlab, () -> Shapes.slab(1.8f, ToolClass.PICKAXE), null, concreteSlab, 1);
        catalog.ensureBlock(concreteStairs, () -> Shapes.stairs(1.8f, ToolClass.PICKAXE), null, concreteStairs, 1);
        BLOCK_TAGS.get("concrete_slabs").add(concreteSlab);
        ITEM_TAGS.get("concrete_slabs").add(concreteSlab);
        BLOCK_TAGS.get("concrete_stairs").add(concreteStairs);
        ITEM_TAGS.get("concrete_stairs").add(concreteStairs);

        registerRecipes(catalog, color);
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
    }
}
