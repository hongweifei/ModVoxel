package dev.modvoxel.mods.ocean_blocks;

import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.FamilySupport;
import dev.modvoxel.mods.kit.Shapes;

import java.util.List;
import java.util.Map;

/** 海晶石、海绵与海晶灯内容。 */
final class OceanBlocksContent {
    private OceanBlocksContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        FamilySupport.simpleBlock(catalog, "prismarine", 1.5f, ToolClass.PICKAXE, "prismarine");
        FamilySupport.simpleBlock(catalog, "prismarine_slab", 1.5f, ToolClass.PICKAXE, "prismarine_slab");
        FamilySupport.simpleBlock(catalog, "prismarine_stairs", 1.5f, ToolClass.PICKAXE, "prismarine_stairs");
        FamilySupport.simpleBlock(catalog, "prismarine_wall", 1.5f, ToolClass.PICKAXE, "prismarine_wall");
        FamilySupport.simpleBlock(catalog, "prismarine_bricks", 1.5f, ToolClass.PICKAXE, "prismarine_bricks");
        FamilySupport.simpleBlock(catalog, "prismarine_brick_slab", 1.5f, ToolClass.PICKAXE, "prismarine_brick_slab");
        FamilySupport.simpleBlock(catalog, "prismarine_brick_stairs", 1.5f, ToolClass.PICKAXE, "prismarine_brick_stairs");
        FamilySupport.simpleBlock(catalog, "dark_prismarine", 1.5f, ToolClass.PICKAXE, "dark_prismarine");
        FamilySupport.simpleBlock(catalog, "dark_prismarine_slab", 1.5f, ToolClass.PICKAXE, "dark_prismarine_slab");
        FamilySupport.simpleBlock(catalog, "dark_prismarine_stairs", 1.5f, ToolClass.PICKAXE, "dark_prismarine_stairs");
        FamilySupport.slabStairsWall(catalog, "prismarine", "prismarine_slab", "prismarine_stairs", "prismarine_wall");
        FamilySupport.slabStairs(catalog, "prismarine_bricks", "prismarine_brick_slab", "prismarine_brick_stairs");
        FamilySupport.slabStairs(catalog, "dark_prismarine", "dark_prismarine_slab", "dark_prismarine_stairs");
        catalog.ensureItem("prismarine_shard", null);
        catalog.ensureItem("prismarine_crystals", null);
        catalog.registerRecipe("prismarine", new ShapedRecipe(
                List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id("prismarine_shard"))),
                catalog.id("prismarine"), 1));
        catalog.registerRecipe("prismarine_bricks", new ShapedRecipe(
                List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id("prismarine_shard"))),
                catalog.id("prismarine_bricks"), 1));
        catalog.registerRecipe("dark_prismarine", new ShapedRecipe(
                List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id("prismarine_crystals"))),
                catalog.id("dark_prismarine"), 1));
        catalog.ensureBlock("sponge", () -> Shapes.full(0.6f, null), null, "sponge", 1);
        catalog.ensureBlock("wet_sponge", () -> Shapes.full(0.6f, null), null, "wet_sponge", 1);
        catalog.ensureBlock("sea_lantern", () -> Shapes.transparentFull(0.3f, null).lightEmission(15), null,
                "sea_lantern", 1);
        catalog.bindBlockTag("slabs", List.of("prismarine_slab", "prismarine_brick_slab", "dark_prismarine_slab"));
        catalog.bindBlockTag("stairs", List.of("prismarine_stairs", "prismarine_brick_stairs", "dark_prismarine_stairs"));
        catalog.bindBlockTag("walls", "prismarine_wall");
        catalog.bindBlockTag("mineable/pickaxe", List.of("prismarine", "prismarine_slab", "prismarine_stairs",
                "prismarine_wall", "prismarine_bricks", "prismarine_brick_slab", "prismarine_brick_stairs",
                "dark_prismarine", "dark_prismarine_slab", "dark_prismarine_stairs", "sea_lantern"));
        catalog.bindItemTag("slabs", List.of("prismarine_slab", "prismarine_brick_slab", "dark_prismarine_slab"));
        catalog.bindItemTag("stairs", List.of("prismarine_stairs", "prismarine_brick_stairs", "dark_prismarine_stairs"));
        catalog.bindItemTag("walls", "prismarine_wall");
        dev.modvoxel.mods.kit.ContentManifest.requireBlocks(catalog, "blocks.tsv");
    }
}
