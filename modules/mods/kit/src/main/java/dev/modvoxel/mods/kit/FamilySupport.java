package dev.modvoxel.mods.kit;

import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.StonecuttingRecipe;
import dev.modvoxel.api.content.ToolClass;

import java.util.List;
import java.util.Map;

/** 建筑石族共享注册助手，供各主题在不重复实现形状、配方和切石逻辑的情况下复用。 */
public final class FamilySupport {

    private FamilySupport() {
    }

    public static void simpleBlock(ContentCatalog catalog, String path, float hardness, ToolClass tool, String lootDrop) {
        if (path.endsWith("_slab")) {
            catalog.ensureBlock(path, () -> Shapes.slab(hardness, tool), null, lootDrop, 1);
        } else if (path.endsWith("_stairs")) {
            catalog.ensureBlock(path, () -> Shapes.stairs(hardness, tool), null, lootDrop, 1);
        } else if (path.endsWith("_wall")) {
            catalog.ensureBlock(path, () -> Shapes.wall(hardness, tool), null, lootDrop, 1);
        } else if (path.endsWith("_button")) {
            catalog.ensureBlock(path, () -> Shapes.button(0.5f, tool), null, lootDrop, 1);
        } else if (path.endsWith("_pressure_plate")) {
            catalog.ensureBlock(path, () -> Shapes.pressurePlate(0.5f, tool), null, lootDrop, 1);
        } else if (path.endsWith("_pillar")) {
            catalog.ensureBlock(path, () -> Shapes.pillar(hardness, tool), null, lootDrop, 1);
        } else if (path.equals("basalt") || path.equals("polished_basalt") || path.equals("hay_block")) {
            catalog.ensureBlock(path, () -> Shapes.log(hardness, tool), null, lootDrop, 1);
        } else {
            catalog.ensureBlock(path, () -> Shapes.full(hardness, tool), null, lootDrop, 1);
        }
    }

    public static void family(ContentCatalog catalog, float hardness, ToolClass tool, List<String> paths) {
        for (String path : paths) {
            simpleBlock(catalog, path, hardness, tool, path);
        }
    }

    public static void slabStairs(ContentCatalog catalog, String base, String slab, String stairs) {
        if (slab != null) {
            catalog.registerRecipe(slab, new ShapedRecipe(
                    List.of("BBB"), Map.of('B', ItemIngredient.of(catalog.id(base))), catalog.id(slab), 6));
        }
        if (stairs != null) {
            catalog.registerRecipe(stairs, new ShapedRecipe(
                    List.of("B  ", "BB ", "BBB"), Map.of('B', ItemIngredient.of(catalog.id(base))),
                    catalog.id(stairs), 4));
        }
    }

    public static void slabStairsWall(ContentCatalog catalog, String base, String slab, String stairs, String wall) {
        slabStairs(catalog, base, slab, stairs);
        if (wall != null) {
            catalog.registerRecipe(wall, new ShapedRecipe(
                    List.of("WWW", "WWW"), Map.of('W', ItemIngredient.of(catalog.id(base))),
                    catalog.id(wall), 6));
        }
    }

    public static void stonecut(ContentCatalog catalog, String base, String slab, String stairs, String wall) {
        if (slab != null) {
            catalog.registerRecipe(slab + "_from_" + base + "_stonecutting",
                    new StonecuttingRecipe(ItemIngredient.of(catalog.id(base)), catalog.id(slab), 2));
        }
        if (stairs != null) {
            catalog.registerRecipe(stairs + "_from_" + base + "_stonecutting",
                    new StonecuttingRecipe(ItemIngredient.of(catalog.id(base)), catalog.id(stairs), 1));
        }
        if (wall != null) {
            catalog.registerRecipe(wall + "_from_" + base + "_stonecutting",
                    new StonecuttingRecipe(ItemIngredient.of(catalog.id(base)), catalog.id(wall), 1));
        }
    }

    public static void buttonPlate(ContentCatalog catalog, String base, ToolClass tool) {
        catalog.ensureBlock(base + "_button", () -> Shapes.button(0.5f, tool), null, base + "_button", 1);
        catalog.ensureBlock(base + "_pressure_plate", () -> Shapes.pressurePlate(0.5f, tool), null,
                base + "_pressure_plate", 1);
        catalog.registerRecipe(base + "_button", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id(base))), catalog.id(base + "_button"), 1));
        catalog.registerRecipe(base + "_pressure_plate", new ShapedRecipe(
                List.of("BB"), Map.of('B', ItemIngredient.of(catalog.id(base))),
                catalog.id(base + "_pressure_plate"), 1));
    }

    public static void set(ContentCatalog catalog, String base, String slab, String stairs, String wall) {
        slabStairsWall(catalog, base, slab, stairs, wall);
        stonecut(catalog, base, slab, stairs, wall);
    }

    public static void blockFromNine(ContentCatalog catalog, String ingredient, String block) {
        java.util.ArrayList<dev.modvoxel.api.content.Ingredient> ingredients = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) {
            ingredients.add(ItemIngredient.of(catalog.id(ingredient)));
        }
        catalog.registerRecipe(block, new ShapelessRecipe(ingredients, catalog.id(block), 1));
    }

    public static void unblock(ContentCatalog catalog, String block, String result) {
        catalog.registerRecipe(result + "_from_" + block, new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id(block))), catalog.id(result), 9));
    }
}
