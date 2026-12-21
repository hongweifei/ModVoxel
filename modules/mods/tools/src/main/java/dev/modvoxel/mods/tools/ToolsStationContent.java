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
final class ToolsStationContent {

    private ToolsStationContent() {
    }

    static void registerStations(ContentCatalog catalog) {
        station(catalog, "crafting_table", 2.5f, ToolClass.AXE, true);
        catalog.registerRecipe("crafting_table", new ShapedRecipe(
                List.of("PP", "PP"),
                Map.of('P', new TagIngredient(ContentIds.PLANKS)),
                catalog.id("crafting_table"), 1));
        station(catalog, "bookshelf", 1.5f, ToolClass.AXE, true);
        catalog.registerRecipe("bookshelf", new ShapedRecipe(
                List.of("PPP", "BBB", "PPP"),
                Map.of('P', new TagIngredient(ContentIds.PLANKS),
                        'B', ItemIngredient.of(catalog.id("book"))),
                catalog.id("bookshelf"), 1));
        ToolsTags.BLOCK_TAGS.get("enchantment_power_provider").add("bookshelf");
        station(catalog, "stonecutter", 3.5f, ToolClass.PICKAXE, true);
        catalog.registerRecipe("stonecutter", new ShapedRecipe(
                List.of(" S ", "III"),
                Map.of('S', ItemIngredient.of(catalog.id("stone")),
                        'I', ItemIngredient.of(catalog.id("iron_ingot"))),
                catalog.id("stonecutter"), 1));
        station(catalog, "smithing_table", 2.5f, ToolClass.AXE, true);
        catalog.registerRecipe("smithing_table", new ShapedRecipe(
                List.of("II", "PP", "PP"),
                Map.of('I', ItemIngredient.of(catalog.id("iron_ingot")),
                        'P', new TagIngredient(ContentIds.PLANKS)),
                catalog.id("smithing_table"), 1));
        station(catalog, "fletching_table", 2.5f, ToolClass.AXE, true);
        catalog.registerRecipe("fletching_table", new ShapedRecipe(
                List.of("FF", "PP", "PP"),
                Map.of('F', ItemIngredient.of(catalog.id("flint")),
                        'P', new TagIngredient(ContentIds.PLANKS)),
                catalog.id("fletching_table"), 1));
        station(catalog, "cartography_table", 2.5f, ToolClass.AXE, true);
        catalog.registerRecipe("cartography_table", new ShapedRecipe(
                List.of("PP", "PP"),
                Map.of('P', ItemIngredient.of(catalog.id("paper"))),
                catalog.id("cartography_table"), 1));
        station(catalog, "loom", 2.5f, ToolClass.AXE, true);
        catalog.registerRecipe("loom", new ShapedRecipe(
                List.of("SS", "PP"),
                Map.of('S', ItemIngredient.of(catalog.id("string")),
                        'P', new TagIngredient(ContentIds.PLANKS)),
                catalog.id("loom"), 1));
        catalog.ensureBlock("barrel", () -> Shapes.full(2.5f, ToolClass.AXE)
                .blockEntityType(ContentIds.base("barrel")), null, "barrel", 1);
        catalog.registerRecipe("barrel", new ShapedRecipe(
                List.of("PSP", "P P", "PPP"),
                Map.of('P', new TagIngredient(ContentIds.PLANKS),
                        'S', new TagIngredient(ContentIds.STICKS)),
                catalog.id("barrel"), 1));
        catalog.ensureBlock("composter", () -> Shapes.nonFullSolid(0.6f, ToolClass.AXE)
                .property(dev.modvoxel.api.content.BlockProperty.integer("level", 0, 8, 0))
                .collisionShape(BaseBlockShapes::composter).outlineShape(BaseBlockShapes::composter),
                null, "composter", 1);
        catalog.registerRecipe("composter", new ShapedRecipe(
                List.of(" S ", "S S", "SSS"),
                Map.of('S', new TagIngredient(ContentIds.PLANKS)),
                catalog.id("composter"), 1));
        for (String anvil : List.of("anvil", "chipped_anvil", "damaged_anvil")) {
            catalog.ensureBlock(anvil, () -> Shapes.full(5.0f, ToolClass.PICKAXE)
                    .collisionShape(BaseBlockShapes::anvil).outlineShape(BaseBlockShapes::anvil), null, anvil, 1);
            ToolsTags.BLOCK_TAGS.get("anvil").add(anvil);
        }
        catalog.registerRecipe("anvil", new ShapedRecipe(
                List.of("III", " I ", "III"),
                Map.of('I', ItemIngredient.of(catalog.id("iron_block"))),
                catalog.id("anvil"), 1));
        catalog.ensureBlock("grindstone", () -> Shapes.nonFullSolid(2.0f, ToolClass.PICKAXE)
                .property(Shapes.FACING)
                .collisionShape(BaseBlockShapes::grindstone).outlineShape(BaseBlockShapes::grindstone),
                null, "grindstone", 1);
        catalog.registerRecipe("grindstone", new ShapedRecipe(
                List.of("S S", "STS"),
                Map.of('S', new TagIngredient(ContentIds.STICKS),
                        'T', ItemIngredient.of(catalog.id("stone_slab"))),
                catalog.id("grindstone"), 1));
        catalog.ensureBlock("blast_furnace", () -> Shapes.full(3.5f, ToolClass.PICKAXE)
                .blockEntityType(ContentIds.base("blast_furnace")), null, "blast_furnace", 1);
        catalog.registerRecipe("blast_furnace", new ShapedRecipe(
                List.of("III", "IFI", "III"),
                Map.of('I', ItemIngredient.of(catalog.id("iron_ingot")),
                        'F', ItemIngredient.of(catalog.id("furnace"))),
                catalog.id("blast_furnace"), 1));
        catalog.ensureBlock("smoker", () -> Shapes.full(3.5f, ToolClass.PICKAXE)
                .blockEntityType(ContentIds.base("smoker")), null, "smoker", 1);
        catalog.registerRecipe("smoker", new ShapedRecipe(
                List.of("LLL", "LFL", "LLL"),
                Map.of('L', ItemIngredient.of(ContentIds.base("oak_log")),
                        'F', ItemIngredient.of(catalog.id("furnace"))),
                catalog.id("smoker"), 1));
        catalog.ensureBlock("campfire", () -> Shapes.campfire(2.0f)
                .blockEntityType(ContentIds.base("campfire")), null, "campfire", 1);
        catalog.registerRecipe("campfire", new ShapedRecipe(
                List.of(" S ", "SCS", "LLL"),
                Map.of('S', new TagIngredient(ContentIds.STICKS),
                        'C', ItemIngredient.of(catalog.id("coal")),
                        'L', ItemIngredient.of(ContentIds.base("oak_log"))),
                catalog.id("campfire"), 1));
        catalog.ensureBlock("soul_campfire", () -> Shapes.campfire(2.0f)
                .blockEntityType(ContentIds.base("campfire")), null, "soul_campfire", 1);
        catalog.registerRecipe("soul_campfire", new ShapedRecipe(
                List.of(" S ", "SCS", "LLL"),
                Map.of('S', new TagIngredient(ContentIds.STICKS),
                        'C', ItemIngredient.of(catalog.id("charcoal")),
                        'L', ItemIngredient.of(ContentIds.base("oak_log"))),
                catalog.id("soul_campfire"), 1));
        ToolsTags.BLOCK_TAGS.get("campfires").addAll(catalog.existingBlocks("campfire", "soul_campfire"));
        catalog.ensureBlock("lantern", () -> Shapes.lantern(3.5f, 15), null, "lantern", 1);
        catalog.registerRecipe("lantern", new ShapedRecipe(
                List.of(" N ", "NTN", " N "),
                Map.of('N', ItemIngredient.of(catalog.id("iron_nugget")),
                        'T', ItemIngredient.of(catalog.id("torch"))),
                catalog.id("lantern"), 1));
        catalog.ensureBlock("soul_lantern", () -> Shapes.lantern(3.5f, 10), null, "soul_lantern", 1);
        catalog.registerRecipe("soul_lantern", new ShapedRecipe(
                List.of(" N ", "NTN", " N "),
                Map.of('N', ItemIngredient.of(catalog.id("iron_nugget")),
                        'T', ItemIngredient.of(catalog.id("torch"))),
                catalog.id("soul_lantern"), 1));
        ToolsTags.BLOCK_TAGS.get("lanterns").addAll(catalog.existingBlocks("lantern", "soul_lantern"));
        catalog.ensureBlock("ladder", () -> Shapes.ladder(0.4f), null, "ladder", 1);
        ToolsTags.BLOCK_TAGS.get("climbable").add("ladder");
        catalog.registerRecipe("ladder", new ShapedRecipe(
                List.of("S S", "SSS", "S S"),
                Map.of('S', new TagIngredient(ContentIds.STICKS)),
                catalog.id("ladder"), 3));
        catalog.ensureBlock("iron_bars", () -> Shapes.pane(5.0f, ToolClass.PICKAXE), null, "iron_bars", 1);
        catalog.registerRecipe("iron_bars", new ShapedRecipe(
                List.of("III", "III"),
                Map.of('I', ItemIngredient.of(catalog.id("iron_ingot"))),
                catalog.id("iron_bars"), 16));
        ToolsTags.BLOCK_TAGS.get("bars").add("iron_bars");
        ToolsTags.BLOCK_TAGS.get("mineable/axe").addAll(catalog.existingBlocks("crafting_table", "bookshelf", "smithing_table",
                "fletching_table", "cartography_table", "loom", "barrel", "composter", "campfire", "soul_campfire",
                "ladder"));
        ToolsTags.BLOCK_TAGS.get("mineable/pickaxe").addAll(catalog.existingBlocks("stonecutter", "grindstone", "anvil",
                "chipped_anvil", "damaged_anvil", "blast_furnace", "smoker", "iron_bars", "lantern", "soul_lantern"));
    }

    private static void station(ContentCatalog catalog, String path, float hardness, ToolClass tool, boolean hasItem) {
        if (hasItem) {
            catalog.ensureBlock(path, () -> Shapes.full(hardness, tool), null, path, 1);
        } else {
            catalog.ensureBlock(path, () -> Shapes.full(hardness, tool), null, path, 1);
        }
    }
}
