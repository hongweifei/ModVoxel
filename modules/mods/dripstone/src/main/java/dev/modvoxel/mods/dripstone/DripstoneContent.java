package dev.modvoxel.mods.dripstone;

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

/** 滴水石块与滴水石锥。 */
final class DripstoneContent {
    private DripstoneContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        FamilySupport.simpleBlock(catalog, "dripstone_block", 1.5f, ToolClass.PICKAXE, "dripstone_block");
        catalog.ensureBlock("pointed_dripstone", () -> Shapes.dripstone(1.5f, ToolClass.PICKAXE), null,
                "pointed_dripstone", 1);
        catalog.registerRecipe("dripstone_block", new ShapedRecipe(
                List.of("PP", "PP"), Map.of('P', ItemIngredient.of(catalog.id("pointed_dripstone"))),
                catalog.id("dripstone_block"), 1));
        catalog.registerRecipe("pointed_dripstone", new ShapedRecipe(
                List.of("P", "P"), Map.of('P', ItemIngredient.of(catalog.id("dripstone_block"))),
                catalog.id("pointed_dripstone"), 4));
        catalog.bindBlockTag("mineable/pickaxe", "dripstone_block", "pointed_dripstone");
        catalog.bindBlockTag("dripstone_replaceable_blocks", "dripstone_block", "pointed_dripstone");
        catalog.bindBlockTag("gravity_blocks", "pointed_dripstone");
        dev.modvoxel.mods.kit.ContentManifest.requireBlocks(catalog, "blocks.tsv");
    }
}
