package dev.modvoxel.mods.earth;

import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.FamilySupport;
import dev.modvoxel.mods.kit.Shapes;
import dev.modvoxel.mods.kit.ContentIds;

import java.util.List;
import java.util.Map;

/** 泥土、草地、沙、砂砾、黏土、泥、苔藓和地表土壤内容。 */
final class EarthContent {
    private EarthContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        catalog.ensureBlock("dirt", () -> Shapes.full(0.5f, null), null, "dirt", 1);
        catalog.ensureBlock("grass_block", () -> Shapes.full(0.6f, ToolClass.SHOVEL)
                .property(Shapes.SNOWY), null, "dirt", 1);
        catalog.ensureBlock("sand", () -> Shapes.full(0.5f, null), null, "sand", 1);
        catalog.ensureBlock("gravel", () -> Shapes.full(0.6f, ToolClass.SHOVEL), null, "gravel", 1);
        FamilySupport.simpleBlock(catalog, "coarse_dirt", 0.5f, ToolClass.SHOVEL, "dirt");
        FamilySupport.simpleBlock(catalog, "podzol", 0.5f, ToolClass.SHOVEL, "dirt");
        FamilySupport.simpleBlock(catalog, "mycelium", 0.6f, ToolClass.SHOVEL, "dirt");
        FamilySupport.simpleBlock(catalog, "rooted_dirt", 0.5f, ToolClass.SHOVEL, "dirt");
        FamilySupport.simpleBlock(catalog, "dirt_path", 0.65f, ToolClass.SHOVEL, "dirt");
        catalog.ensureBlock("farmland", () -> Shapes.farmland(0.6f), null, "dirt", 1);
        FamilySupport.simpleBlock(catalog, "red_sand", 0.5f, ToolClass.SHOVEL, "red_sand");
        catalog.ensureItem("clay_ball", null);
        FamilySupport.simpleBlock(catalog, "clay", 0.6f, ToolClass.SHOVEL, "clay_ball");
        FamilySupport.simpleBlock(catalog, "mud", 0.5f, ToolClass.SHOVEL, "mud");
        FamilySupport.simpleBlock(catalog, "packed_mud", 1.0f, ToolClass.SHOVEL, "packed_mud");
        FamilySupport.simpleBlock(catalog, "mud_bricks", 1.5f, ToolClass.PICKAXE, "mud_bricks");
        FamilySupport.simpleBlock(catalog, "mud_brick_slab", 1.5f, ToolClass.PICKAXE, "mud_brick_slab");
        FamilySupport.simpleBlock(catalog, "mud_brick_stairs", 1.5f, ToolClass.PICKAXE, "mud_brick_stairs");
        FamilySupport.simpleBlock(catalog, "mud_brick_wall", 1.5f, ToolClass.PICKAXE, "mud_brick_wall");
        FamilySupport.set(catalog, "mud_bricks", "mud_brick_slab", "mud_brick_stairs", "mud_brick_wall");
        catalog.ensureBlock("moss_block", () -> Shapes.full(0.1f, ToolClass.HOE), null, "moss_block", 1);
        catalog.registerRecipe("packed_mud", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("mud")),
                        ItemIngredient.of(ContentIds.id(ContentIds.FARMING, "wheat"))),
                catalog.id("packed_mud"), 1));
        catalog.registerRecipe("coarse_dirt", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("dirt")), ItemIngredient.of(catalog.id("gravel"))),
                catalog.id("coarse_dirt"), 2));
        catalog.registerRecipe("clay", new ShapedRecipe(
                List.of("CC", "CC"), Map.of('C', ItemIngredient.of(catalog.id("clay_ball"))),
                catalog.id("clay"), 1));
        catalog.registerRecipe("clay_ball", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("clay"))), catalog.id("clay_ball"), 4));
        catalog.registerRecipe("mud_bricks", new ShapedRecipe(
                List.of("MM", "MM"), Map.of('M', ItemIngredient.of(catalog.id("packed_mud"))),
                catalog.id("mud_bricks"), 4));
        catalog.registerRecipe("dirt_path", new ShapedRecipe(
                List.of("DD", "DD"), Map.of('D', ItemIngredient.of(catalog.id("dirt"))),
                catalog.id("dirt_path"), 4));
        catalog.bindBlockTag("dirt", "dirt", "grass_block", "coarse_dirt", "podzol", "mycelium",
                "rooted_dirt", "farmland", "dirt_path");
        catalog.bindBlockTag("sand", "sand", "red_sand");
        catalog.bindBlockTag("smelts_to_glass", "sand", "red_sand");
        catalog.bindBlockTag("gravity_blocks", "sand", "red_sand", "gravel");
        catalog.bindBlockTag("mineable/shovel", "dirt", "grass_block", "coarse_dirt", "podzol", "mycelium",
                "rooted_dirt", "dirt_path", "farmland", "sand", "red_sand", "gravel", "clay", "mud", "packed_mud");
        catalog.bindBlockTag("mineable/pickaxe", "mud_bricks", "mud_brick_slab", "mud_brick_stairs", "mud_brick_wall");
        catalog.bindBlockTag("slabs", "mud_brick_slab");
        catalog.bindBlockTag("stairs", "mud_brick_stairs");
        catalog.bindBlockTag("walls", "mud_brick_wall");
        catalog.bindItemTag("smelts_to_glass", "sand", "red_sand");
        catalog.bindItemTag("dirt", "dirt", "grass_block", "coarse_dirt", "podzol", "mycelium", "rooted_dirt");
        catalog.bindItemTag("sand", "sand", "red_sand");
        catalog.bindItemTag("slabs", "mud_brick_slab");
        catalog.bindItemTag("stairs", "mud_brick_stairs");
        catalog.bindItemTag("walls", "mud_brick_wall");
        dev.modvoxel.mods.kit.ContentManifest.requireBlocks(catalog, "blocks.tsv");
    }
}
