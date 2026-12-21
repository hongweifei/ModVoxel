package dev.modvoxel.mods.flora;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ShapelessRecipe;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.MigratedContent;
import dev.modvoxel.mods.kit.ResourceTsv;
import dev.modvoxel.mods.kit.Shapes;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 花卉、野生植物、珊瑚、蘑菇、水生植物、盆栽与支撑行为数据。 */
final class FloraContent {
    private static final List<String> FLOWERS = new ArrayList<>();
    private static final List<String> SMALL_FLOWERS = new ArrayList<>();
    private static final List<String> TALL_FLOWERS = new ArrayList<>();
    private static final List<String> SUPPORT = new ArrayList<>(List.of("short_grass", "fern", "tall_grass", "dead_bush"));
    private static final List<String> AQUATIC = new ArrayList<>(List.of("seagrass", "kelp", "kelp_plant", "lily_pad"));
    private static final List<String> CLIMBABLE = new ArrayList<>(List.of("vine"));
    private static final List<String> HOE_BLOCKS = new ArrayList<>(List.of("cactus"));

    private FloraContent() {
    }

    static void register(ModContext context) {
        ContentCatalog catalog = new ContentCatalog(context);
        catalog.ensureBlock("short_grass", () -> Shapes.plant(0.0f), null, "short_grass", 1);
        catalog.ensureBlock("fern", () -> Shapes.plant(0.0f), null, "fern", 1);
        catalog.ensureBlock("tall_grass", () -> Shapes.plant(0.0f), null, "tall_grass", 1);
        catalog.ensureBlock("dead_bush", () -> Shapes.plant(0.0f), null, "dead_bush", 1);
        ResourceLocation location = ResourceLocation.of(catalog.namespace(), "data/flowers.tsv");
        for (ResourceTsv.Row row : ResourceTsv.load(context.resources(), location, 2)) {
            String name = row.column(0);
            catalog.ensureBlock(name, () -> Shapes.plant(0.0f), null, name, 1);
            FLOWERS.add(name);
            SUPPORT.add(name);
            if (name.equals("sunflower") || name.equals("lilac") || name.equals("rose_bush") || name.equals("peony")) {
                TALL_FLOWERS.add(name);
            } else {
                SMALL_FLOWERS.add(name);
            }
            String dye = row.column(1);
            catalog.registerRecipe(dye + "_from_" + name, new ShapelessRecipe(
                    List.of(ItemIngredient.of(catalog.id(name))), catalog.id(dye), 1));
        }
        catalog.ensureBlock("brown_mushroom", () -> Shapes.plant(0.0f), null, "brown_mushroom", 1);
        catalog.ensureBlock("red_mushroom", () -> Shapes.plant(0.0f), null, "red_mushroom", 1);
        catalog.ensureBlock("seagrass", () -> Shapes.plant(0.0f), null, "seagrass", 1);
        catalog.ensureBlock("kelp", () -> Shapes.plant(0.0f), null, "kelp", 1);
        catalog.ensureWallBlock("kelp_plant", () -> Shapes.plant(0.0f), "kelp");
        catalog.ensureBlock("lily_pad", () -> Shapes.plant(0.0f), null, "lily_pad", 1);
        catalog.ensureBlock("vine", () -> Shapes.plant(0.0f).climbable(true), null, "vine", 1);
        catalog.ensureBlock("azalea", () -> Shapes.full(0.0f, null), null, "azalea", 1);
        catalog.ensureBlock("flowering_azalea", () -> Shapes.full(0.0f, null), null, "flowering_azalea", 1);
        catalog.ensureBlock("sugar_cane", () -> Shapes.plant(0.0f)
                .property(Shapes.AGE_15).randomTickable(true), null, "sugar_cane", 1);
        catalog.ensureBlock("cactus", () -> Shapes.full(0.4f, null).property(Shapes.AGE_15)
                .randomTickable(true)
                .collisionShape(BaseBlockShapes::cactus).outlineShape(BaseBlockShapes::cactus), null, "cactus", 1);
        SUPPORT.addAll(List.of("brown_mushroom", "red_mushroom", "seagrass", "kelp", "kelp_plant",
                "lily_pad", "vine", "sugar_cane", "cactus"));

        MigratedContent.migrate(catalog, "migrated_blocks.tsv", "migrated_items.tsv");
        expandMigratedTags(catalog);

        catalog.registerRecipe("flower_pot", new ShapedRecipe(
                List.of("B B", " B "), Map.of('B', ItemIngredient.of(catalog.id("brick"))),
                catalog.id("flower_pot"), 1));
        catalog.registerRecipe("golden_dandelion", new ShapelessRecipe(
                List.of(ItemIngredient.of(catalog.id("dandelion")),
                        ItemIngredient.of(catalog.id("gold_nugget"))),
                catalog.id("golden_dandelion"), 1));

        catalog.bindBlockTag("flowers", FLOWERS);
        catalog.bindBlockTag("small_flowers", SMALL_FLOWERS);
        catalog.bindBlockTag("tall_flowers", TALL_FLOWERS);
        catalog.bindItemTag("flowers", FLOWERS);
        catalog.bindItemTag("small_flowers", SMALL_FLOWERS);
        catalog.bindItemTag("tall_flowers", TALL_FLOWERS);
        catalog.bindBlockTag("support_plants", SUPPORT);
        catalog.bindBlockTag("aquatic_plants", AQUATIC);
        catalog.bindBlockTag("climbable", CLIMBABLE);
        catalog.bindBlockTag("mineable/hoe", HOE_BLOCKS);
        catalog.bindBlockTag("leaves", "azalea_leaves", "flowering_azalea_leaves");
        catalog.bindItemTag("leaves", "azalea_leaves", "flowering_azalea_leaves");
        FloraFeatures.registerEvents(context);
    }

    private static void expandMigratedTags(ContentCatalog catalog) {
        for (String path : dev.modvoxel.mods.kit.ContentManifest.paths(catalog, "migrated_blocks.tsv")) {
            if (path.startsWith("potted_")) {
                continue;
            }
            HOE_BLOCKS.add(path);
            if (path.endsWith("_coral") || path.endsWith("_coral_block") || path.endsWith("_coral_fan")
                    || path.endsWith("_coral_wall_fan")) {
                continue;
            }
            if (path.equals("tall_seagrass") || path.equals("sea_pickle")) {
                AQUATIC.add(path);
                continue;
            }
            if (path.equals("cave_vines") || path.equals("cave_vines_plant") || path.equals("twisting_vines")
                    || path.equals("twisting_vines_plant") || path.equals("weeping_vines")
                    || path.equals("weeping_vines_plant")) {
                CLIMBABLE.add(path);
                continue;
            }
            if (path.equals("golden_dandelion") || path.equals("closed_eyeblossom")
                    || path.equals("open_eyeblossom") || path.equals("torchflower")
                    || path.equals("wither_rose") || path.equals("cactus_flower")) {
                FLOWERS.add(path);
                SMALL_FLOWERS.add(path);
            }
            if (path.equals("large_fern") || path.equals("tall_seagrass")) {
                TALL_FLOWERS.add(path);
            }
            if (!path.endsWith("_coral") && !path.endsWith("_coral_fan")
                    && !path.endsWith("_coral_wall_fan") && !path.endsWith("_coral_block")
                    && !path.equals("flower_pot") && !path.endsWith("_mushroom_block")
                    && !path.equals("mushroom_stem") && !path.equals("azalea_leaves")
                    && !path.equals("flowering_azalea_leaves")) {
                SUPPORT.add(path);
            }
        }
    }
}
