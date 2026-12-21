package dev.modvoxel.mods.amethyst;

import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.FamilySupport;
import dev.modvoxel.mods.kit.Shapes;

import java.util.List;
import java.util.Map;

/** 紫水晶方块、母岩、芽、簇与遮光玻璃。 */
final class AmethystContent {
    private AmethystContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        catalog.ensureItem("amethyst_shard", null);
        FamilySupport.simpleBlock(catalog, "amethyst_block", 1.5f, ToolClass.PICKAXE, "amethyst_block");
        FamilySupport.simpleBlock(catalog, "budding_amethyst", 1.5f, ToolClass.PICKAXE, "budding_amethyst");
        for (String cluster : List.of("small_amethyst_bud", "medium_amethyst_bud", "large_amethyst_bud",
                "amethyst_cluster")) {
            catalog.ensureBlock(cluster, () -> Shapes.plant(1.5f).lightEmission(3)
                    .property(Shapes.DIRECTIONAL_FACING).property(Shapes.WATERLOGGED), null, cluster, 1);
        }
        catalog.registerRecipe("amethyst_block", new ShapedRecipe(
                List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id("amethyst_shard"))),
                catalog.id("amethyst_block"), 1));
        catalog.ensureBlock("tinted_glass", () -> Shapes.transparentFull(0.3f, null), null, "tinted_glass", 1);
        catalog.registerRecipe("tinted_glass", new ShapedRecipe(
                List.of(" A ", "AGA", " A "),
                Map.of('A', ItemIngredient.of(catalog.id("amethyst_shard")),
                        'G', ItemIngredient.of(ContentIds.id(ContentIds.COLOR, "glass"))),
                catalog.id("tinted_glass"), 2));
        catalog.bindBlockTag("mineable/pickaxe", "amethyst_block", "budding_amethyst", "small_amethyst_bud",
                "medium_amethyst_bud", "large_amethyst_bud", "amethyst_cluster");
        dev.modvoxel.mods.kit.ContentManifest.requireBlocks(catalog, "blocks.tsv");
    }
}
