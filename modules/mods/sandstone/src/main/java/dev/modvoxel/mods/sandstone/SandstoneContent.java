package dev.modvoxel.mods.sandstone;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.FamilySupport;
import dev.modvoxel.mods.kit.ResourceTsv;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 砂岩与红砂岩系列。 */
final class SandstoneContent {
    private static final List<String> SLABS = new ArrayList<>();
    private static final List<String> STAIRS = new ArrayList<>();
    private static final List<String> WALLS = new ArrayList<>();
    private static final List<String> PICKAXE = new ArrayList<>();

    private SandstoneContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/sandstone_families.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(context.resources(), location, 4)) {
            String prefix = row.column(0);
            String red = row.column(1);
            float hardness = Float.parseFloat(row.column(2));
            ToolClass tool = ToolClass.valueOf(row.column(3));
            for (String path : List.of(prefix, prefix + "_slab", prefix + "_stairs", prefix + "_wall",
                    "chiseled_" + prefix, "cut_" + prefix, "cut_" + prefix + "_slab",
                    "smooth_" + prefix, "smooth_" + prefix + "_slab", "smooth_" + prefix + "_stairs")) {
                FamilySupport.simpleBlock(catalog, path, hardness, tool, path);
                PICKAXE.add(path);
            }
            SLABS.add(prefix + "_slab");
            SLABS.add("cut_" + prefix + "_slab");
            SLABS.add("smooth_" + prefix + "_slab");
            STAIRS.add(prefix + "_stairs");
            STAIRS.add("smooth_" + prefix + "_stairs");
            WALLS.add(prefix + "_wall");
            catalog.registerRecipe(prefix, new ShapedRecipe(
                    List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id(red))),
                    catalog.id(prefix), 1));
            FamilySupport.set(catalog, prefix, prefix + "_slab", prefix + "_stairs", prefix + "_wall");
            catalog.registerRecipe("chiseled_" + prefix, new ShapedRecipe(
                    List.of("S", "S"), Map.of('S', ItemIngredient.of(catalog.id(prefix + "_slab"))),
                    catalog.id("chiseled_" + prefix), 1));
            catalog.registerRecipe("cut_" + prefix, new ShapedRecipe(
                    List.of("SS", "SS"), Map.of('S', ItemIngredient.of(catalog.id(prefix))),
                    catalog.id("cut_" + prefix), 4));
            catalog.registerRecipe("cut_" + prefix + "_slab", new ShapedRecipe(
                    List.of("SSS"), Map.of('S', ItemIngredient.of(catalog.id("cut_" + prefix))),
                    catalog.id("cut_" + prefix + "_slab"), 6));
            catalog.registerRecipe("smooth_" + prefix, new CookingRecipe(
                    ItemIngredient.of(catalog.id(prefix)), catalog.id("smooth_" + prefix), 1, 200,
                    CookingMethod.SMELTING));
            catalog.registerRecipe("smooth_" + prefix + "_slab", new ShapedRecipe(
                    List.of("SSS"), Map.of('S', ItemIngredient.of(catalog.id("smooth_" + prefix))),
                    catalog.id("smooth_" + prefix + "_slab"), 6));
            catalog.registerRecipe("smooth_" + prefix + "_stairs", new ShapedRecipe(
                    List.of("S  ", "SS ", "SSS"), Map.of('S', ItemIngredient.of(catalog.id("smooth_" + prefix))),
                    catalog.id("smooth_" + prefix + "_stairs"), 4));
            FamilySupport.stonecut(catalog, "cut_" + prefix, "cut_" + prefix + "_slab", null, null);
        }
        catalog.bindBlockTag("slabs", SLABS);
        catalog.bindBlockTag("stairs", STAIRS);
        catalog.bindBlockTag("walls", WALLS);
        catalog.bindBlockTag("mineable/pickaxe", PICKAXE);
        catalog.bindItemTag("slabs", SLABS);
        catalog.bindItemTag("stairs", STAIRS);
        catalog.bindItemTag("walls", WALLS);
    }
}
