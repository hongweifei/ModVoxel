package dev.modvoxel.mods.stone;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.Ingredient;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.content.StonecuttingRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import static dev.modvoxel.mods.stone.StoneContent.*;

/** 石材含量部分。 */
final class StoneFamilySupport {

    private StoneFamilySupport() {
    }

    static void registerSimpleBlock(ContentCatalog catalog, String path, float hardness, ToolClass tool,
            String lootDrop) {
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

    static void registerFamily(ContentCatalog catalog, String base, float hardness, ToolClass tool,
            List<String> paths) {
        for (String path : paths) {
            if (path.contains("slab")) {
                catalog.ensureBlock(path, () -> Shapes.slab(hardness, tool), null, path, 1);
            } else if (path.contains("stairs")) {
                catalog.ensureBlock(path, () -> Shapes.stairs(hardness, tool), null, path, 1);
            } else if (path.endsWith("wall")) {
                catalog.ensureBlock(path, () -> Shapes.wall(hardness, tool), null, path, 1);
            } else if (path.endsWith("button")) {
                catalog.ensureBlock(path, () -> Shapes.button(0.5f, tool), null, path, 1);
            } else if (path.endsWith("pressure_plate")) {
                catalog.ensureBlock(path, () -> Shapes.pressurePlate(0.5f, tool), null, path, 1);
            } else {
                registerSimpleBlock(catalog, path, hardness, tool, path);
            }
        }
    }

    static void addSet(ContentCatalog catalog, String base, float hardness, ToolClass tool,
            boolean wall, boolean cuts) {
        if (!catalog.hasBlock(base)) {
            return;
        }
        String slab = base + "_slab";
        String stairs = base + "_stairs";
        String wallPath = base + "_wall";
        if (catalog.hasBlock(slab)) {
            ALL_SLABS.add(slab);
        }
        if (catalog.hasBlock(stairs)) {
            ALL_STAIRS.add(stairs);
        }
        if (wall && catalog.hasBlock(wallPath)) {
            ALL_WALLS.add(wallPath);
        }
        if (cuts) {
            ALL_STONE_LIKE.add(base);
        }
    }

    static void registerButtonPlate(ContentCatalog catalog, String base, ToolClass tool) {
        catalog.ensureBlock(base + "_button", () -> Shapes.button(0.5f, tool), null, base + "_button", 1);
        catalog.ensureBlock(base + "_pressure_plate", () -> Shapes.pressurePlate(0.5f, tool), null,
                base + "_pressure_plate", 1);
        BLOCK_TAGS.get("stone_buttons").add(base + "_button");
        BLOCK_TAGS.get("stone_pressure_plates").add(base + "_pressure_plate");
        ITEM_TAGS.get("stone_buttons").add(base + "_button");
        BLOCK_TAGS.get("buttons").add(base + "_button");
        BLOCK_TAGS.get("pressure_plates").add(base + "_pressure_plate");
        ITEM_TAGS.get("buttons").add(base + "_button");
        ITEM_TAGS.get("pressure_plates").add(base + "_pressure_plate");
        catalog.registerRecipe(base + "_button", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id(base))),
                catalog.id(base + "_button"), 1));
        catalog.registerRecipe(base + "_pressure_plate", new ShapedRecipe(
                List.of("BB"),
                Map.of('B', ItemIngredient.of(catalog.id(base))),
                catalog.id(base + "_pressure_plate"), 1));
    }

    static void slabStairsWallRecipes(ContentCatalog catalog, String base, String slab, String stairs,
            String wall) {
        slabStairsRecipes(catalog, base, slab, stairs);
        if (wall != null && catalog.hasBlock(wall)) {
            catalog.registerRecipe(wall, new ShapedRecipe(
                    List.of("WWW", "WWW"),
                    Map.of('W', ItemIngredient.of(catalog.id(base))),
                    catalog.id(wall), 6));
        }
    }

    static void slabStairsRecipes(ContentCatalog catalog, String base, String slab, String stairs) {
        if (slab != null && catalog.hasBlock(slab)) {
            catalog.registerRecipe(slab, new ShapedRecipe(
                    List.of("BBB"),
                    Map.of('B', ItemIngredient.of(catalog.id(base))),
                    catalog.id(slab), 6));
        }
        if (stairs != null && catalog.hasBlock(stairs)) {
            catalog.registerRecipe(stairs, new ShapedRecipe(
                    List.of("B  ", "BB ", "BBB"),
                    Map.of('B', ItemIngredient.of(catalog.id(base))),
                    catalog.id(stairs), 4));
        }
    }

    static void setRecipes(ContentCatalog catalog, String base, String slab, String stairs, String wall,
            String cooking) {
        slabStairsWallRecipes(catalog, base, slab, stairs, wall);
        if (cooking != null && catalog.hasBlock(cooking)) {
            // 烹饪按照家庭特定的方法进行注册；为了清楚起见，保留了这个钩子。
        }
    }

    static void stonecutSet(ContentCatalog catalog, String base, String slab, String stairs, String wall) {
        if (!catalog.hasItem(base)) {
            return;
        }
        if (slab != null && catalog.hasItem(slab)) {
            String id = slab + "_from_" + base + "_stonecutting";
            catalog.registerRecipe(id, new StonecuttingRecipe(
                    ItemIngredient.of(catalog.id(base)), catalog.id(slab), 2));
        }
        if (stairs != null && catalog.hasItem(stairs)) {
            String id = stairs + "_from_" + base + "_stonecutting";
            catalog.registerRecipe(id, new StonecuttingRecipe(
                    ItemIngredient.of(catalog.id(base)), catalog.id(stairs), 1));
        }
        if (wall != null && catalog.hasItem(wall)) {
            String id = wall + "_from_" + base + "_stonecutting";
            catalog.registerRecipe(id, new StonecuttingRecipe(
                    ItemIngredient.of(catalog.id(base)), catalog.id(wall), 1));
        }
    }

    static void blockFromNine(ContentCatalog catalog, String ingredient, String block) {
        if (!catalog.hasItem(ingredient) || !catalog.hasItem(block)) {
            return;
        }
        List<Ingredient> ingredients = new ArrayList<>();
        for (int index = 0; index < 9; index++) {
            ingredients.add(ItemIngredient.of(catalog.id(ingredient)));
        }
        catalog.registerRecipe(block, new ShapelessRecipe(ingredients, catalog.id(block), 1));
    }

    static void unblockRecipe(ContentCatalog catalog, String block, String result) {
        if (!catalog.hasItem(block) || !catalog.hasItem(result)) {
            return;
        }
        catalog.registerRecipe(result + "_from_" + block, new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id(block))), catalog.id(result), 9));
    }
}
