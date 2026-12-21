package dev.modvoxel.mods.deepslate;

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

/** 深板岩及深板岩圆石、抛光、砖和瓦系列。 */
final class DeepslateContent {
    private static final List<String> SLABS = new ArrayList<>();
    private static final List<String> STAIRS = new ArrayList<>();
    private static final List<String> WALLS = new ArrayList<>();
    private static final List<String> PICKAXE = new ArrayList<>();

    private DeepslateContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        FamilySupport.simpleBlock(catalog, "deepslate", 3.0f, ToolClass.PICKAXE, "deepslate");
        PICKAXE.add("deepslate");
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/deepslate_families.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(context.resources(), location, 4)) {
            String base = row.column(0);
            String slab = row.column(1);
            String stairs = row.column(2);
            String wall = row.column(3);
            for (String path : List.of(base, slab, stairs, wall)) {
                FamilySupport.simpleBlock(catalog, path, 3.5f, ToolClass.PICKAXE, path);
                PICKAXE.add(path);
            }
            SLABS.add(slab);
            STAIRS.add(stairs);
            WALLS.add(wall);
            FamilySupport.set(catalog, base, slab, stairs, wall);
        }
        for (String path : List.of("cracked_deepslate_bricks", "cracked_deepslate_tiles", "chiseled_deepslate")) {
            FamilySupport.simpleBlock(catalog, path, 3.0f, ToolClass.PICKAXE, path);
            PICKAXE.add(path);
        }
        catalog.registerRecipe("polished_deepslate", new ShapedRecipe(
                List.of("DD", "DD"), Map.of('D', ItemIngredient.of(catalog.id("cobbled_deepslate"))),
                catalog.id("polished_deepslate"), 4));
        catalog.registerRecipe("deepslate_bricks", new ShapedRecipe(
                List.of("DD", "DD"), Map.of('D', ItemIngredient.of(catalog.id("polished_deepslate"))),
                catalog.id("deepslate_bricks"), 4));
        catalog.registerRecipe("deepslate_tiles", new ShapedRecipe(
                List.of("DD", "DD"), Map.of('D', ItemIngredient.of(catalog.id("deepslate_bricks"))),
                catalog.id("deepslate_tiles"), 4));
        catalog.registerRecipe("cracked_deepslate_bricks", new CookingRecipe(
                ItemIngredient.of(catalog.id("deepslate_bricks")), catalog.id("cracked_deepslate_bricks"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("cracked_deepslate_tiles", new CookingRecipe(
                ItemIngredient.of(catalog.id("deepslate_tiles")), catalog.id("cracked_deepslate_tiles"), 1, 200,
                CookingMethod.SMELTING));
        catalog.registerRecipe("chiseled_deepslate", new ShapedRecipe(
                List.of("D", "D"), Map.of('D', ItemIngredient.of(catalog.id("cobbled_deepslate_slab"))),
                catalog.id("chiseled_deepslate"), 1));
        catalog.bindBlockTag("slabs", SLABS);
        catalog.bindBlockTag("stairs", STAIRS);
        catalog.bindBlockTag("walls", WALLS);
        catalog.bindBlockTag("mineable/pickaxe", PICKAXE);
        catalog.bindBlockTag("deepslate_ore_replaceables", "deepslate");
        catalog.bindBlockTag("base_stone_overworld", "deepslate");
        catalog.bindItemTag("slabs", SLABS);
        catalog.bindItemTag("stairs", STAIRS);
        catalog.bindItemTag("walls", WALLS);
    }
}
