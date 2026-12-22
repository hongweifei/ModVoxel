package dev.modvoxel.mods.kit;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 主题内容迁移注册助手：从主题资源表读取从核心 parity 表迁出的方块与物品路径，
 * 按原注册规则在主题命名空间注册方块、方块物品、战利品表、台阶/楼梯/墙配方与基础工具标签。
 */
public final class MigratedContent {

    private MigratedContent() {
    }

    public static void migrate(ContentCatalog catalog, String blocksFile, String itemsFile) {
        ModContext context = catalog.context();
        Registry<Block> blocks = context.registries().registry(Registries.BLOCK);
        Registry<Item> items = context.registries().registry(Registries.ITEM);
        Registry<LootTable> loot = context.registries().registry(Registries.LOOT_TABLE);
        Registry<Recipe> recipes = context.registries().registry(Registries.RECIPE);
        List<String> migratedBlocks = loadPaths(catalog, blocksFile);
        Set<String> migratedItems = new HashSet<>(loadPaths(catalog, itemsFile));
        Set<String> migratedBlockSet = new HashSet<>(migratedBlocks);
        for (String item : migratedItems) {
            if (!migratedBlockSet.contains(item)) {
                catalog.ensureItem(item, null);
            }
        }
        for (String path : migratedBlocks) {
            ResourceLocation ownBlock = catalog.ownId(path);
            boolean hasItem = migratedItems.contains(path) || items.contains(ownBlock);
            if (!blocks.contains(ownBlock)) {
                BlockSettings.Builder builder = settingsFor(path);
                if (hasItem) {
                    ResourceLocation lootId = catalog.ownId("blocks/" + path);
                    builder.lootTable(lootId);
                    if (!loot.contains(lootId)) {
                        context.registries().register(Registries.LOOT_TABLE, lootId,
                                LootTable.single(ownBlock, 1));
                    }
                }
                String bePath = blockEntityPath(path);
                if (bePath != null) {
                    ResourceLocation ownBe = catalog.ownId(bePath);
                    ResourceLocation baseBe = ContentIds.base(bePath);
                    if (context.registries().registry(Registries.BLOCK_ENTITY_TYPE).contains(ownBe)) {
                        builder.blockEntityType(ownBe);
                    } else if (context.registries().registry(Registries.BLOCK_ENTITY_TYPE).contains(baseBe)) {
                        builder.blockEntityType(baseBe);
                    }
                }
                context.registries().register(Registries.BLOCK, ownBlock, new Block(builder.build()));
            }
            if (hasItem && !items.contains(ownBlock)) {
                context.registries().register(Registries.ITEM, ownBlock,
                        new Item(ItemSettings.builder().placeableBlock(ownBlock).build()));
            }
            bindBlockTags(catalog, path, hasItem);
            registerFamilyRecipe(catalog, path, items, recipes);
        }
        for (String path : migratedItems) {
            if (!blocks.contains(catalog.ownId(path))) {
                catalog.ensureItem(path, null);
            }
        }
    }

    private static List<String> loadPaths(ContentCatalog catalog, String file) {
        return ContentManifest.paths(catalog, file);
    }

    private static void bindBlockTags(ContentCatalog catalog, String path, boolean hasItem) {
        ToolClass tool = toolFor(path);
        if (tool == ToolClass.PICKAXE) {
            catalog.bindBlockTag("mineable/pickaxe", path);
        } else if (tool == ToolClass.AXE) {
            catalog.bindBlockTag("mineable/axe", path);
        } else if (tool == ToolClass.SHOVEL) {
            catalog.bindBlockTag("mineable/shovel", path);
        }
        String family = null;
        if (path.endsWith("_slab")) {
            family = "slabs";
        } else if (path.endsWith("_stairs")) {
            family = "stairs";
        } else if (path.endsWith("_wall")) {
            family = "walls";
        }
        if (family != null) {
            catalog.bindBlockTag(family, path);
            if (hasItem) {
                catalog.bindItemTag(family, path);
            }
        }
    }

    private static void registerFamilyRecipe(ContentCatalog catalog, String path, Registry<Item> items,
                                             Registry<Recipe> recipes) {
        String base;
        int count;
        if (path.endsWith("_slab")) {
            base = path.substring(0, path.length() - 5);
            count = 6;
        } else if (path.endsWith("_stairs")) {
            base = path.substring(0, path.length() - 7);
            count = 4;
        } else if (path.endsWith("_wall")) {
            base = path.substring(0, path.length() - 5);
            count = 6;
        } else {
            return;
        }
        ResourceLocation result = catalog.ownId(path);
        ResourceLocation input = catalog.id(base);
        if (!items.contains(result) || !items.contains(input)) {
            return;
        }
        if (recipes.contains(result) || ContentIds.locateIn(recipes, path) != null) {
            return;
        }
        List<String> pattern = switch (count) {
            case 6 -> path.endsWith("_wall") ? List.of("BBB", "BBB") : List.of("BBB");
            default -> List.of("B  ", "BB ", "BBB");
        };
        catalog.registerRecipe(path, new ShapedRecipe(
                pattern, Map.of('B', ItemIngredient.of(input)), result, count));
    }

    private static String blockEntityPath(String blockPath) {
        if (blockPath.equals("bee_nest")) {
            return "beehive";
        }
        if (blockPath.equals("suspicious_sand") || blockPath.equals("suspicious_gravel")) {
            return "brushable_block";
        }
        return blockPath;
    }

    public static BlockSettings.Builder settingsFor(String path) {
        if (path.equals("cauldron") || path.endsWith("_cauldron")) {
            var cauldron = Shapes.cauldron(2.0f, toolFor(path));
            if (path.equals("lava_cauldron")) {
                cauldron.lightEmission(15);
            }
            return cauldron;
        }
        if (path.startsWith("potted_")) {
            return Shapes.plant(0.0f);
        }
        if (path.equals("candle") || path.endsWith("_candle")) {
            return Shapes.candle(0.1f);
        }
        if (path.equals("candle_cake") || path.endsWith("_candle_cake")) {
            return Shapes.nonFullSolid(0.5f, null).lightEmission(3).property(Shapes.LIT);
        }
        if (path.endsWith("_wall_hanging_sign")) {
            return Shapes.wallHangingSign(1.0f);
        }
        if (path.endsWith("_hanging_sign")) {
            return Shapes.hangingSign(1.0f);
        }
        if (path.endsWith("_wall_sign")) {
            return Shapes.wallSign(1.0f);
        }
        if (path.endsWith("_sign")) {
            return Shapes.sign(1.0f);
        }
        if (path.endsWith("_wall_torch")) {
            return Shapes.plant(0.0f).lightEmission(14);
        }
        if (path.endsWith("_torch")) {
            return Shapes.plant(0.0f).lightEmission(14);
        }
        if (path.endsWith("_fence_gate")) {
            return Shapes.fenceGate(2.0f, ToolClass.AXE);
        }
        if (path.endsWith("_fence")) {
            return Shapes.fence(2.0f, ToolClass.AXE);
        }
        if (path.endsWith("_door")) {
            return Shapes.door(3.0f, ToolClass.AXE);
        }
        if (path.endsWith("_trapdoor")) {
            return Shapes.trapdoor(3.0f, ToolClass.AXE);
        }
        if (path.endsWith("_pressure_plate")) {
            return Shapes.pressurePlate(0.5f, null);
        }
        if (path.endsWith("_button")) {
            return Shapes.button(0.5f, null);
        }
        if (path.endsWith("_slab")) {
            return Shapes.slab(1.5f, toolFor(path));
        }
        if (path.endsWith("_stairs")) {
            return Shapes.stairs(1.5f, toolFor(path));
        }
        if (path.endsWith("_wall")) {
            return Shapes.wall(1.5f, toolFor(path));
        }
        if (path.equals("glass_pane") || path.endsWith("_pane") || path.equals("iron_bars")) {
            return Shapes.pane(0.3f, toolFor(path));
        }
        if (path.endsWith("_coral_block")) {
            return Shapes.full(1.5f, ToolClass.PICKAXE);
        }
        if (path.endsWith("_leaves")) {
            return Shapes.leaves(0.2f);
        }
        if (path.endsWith("_log") || path.endsWith("_wood") || path.endsWith("_stem")
                || path.endsWith("_hyphae") || path.endsWith("_pillar")) {
            return Shapes.pillar(1.5f, toolFor(path));
        }
        if (isPlantLike(path)) {
            BlockSettings.Builder builder = Shapes.plant(0.0f);
            if (path.equals("fire") || path.equals("torchflower")) {
                builder.lightEmission(15);
            } else if (path.equals("soul_fire")) {
                builder.lightEmission(10);
            } else if (path.equals("end_rod")) {
                builder.lightEmission(14);
            } else if (path.equals("light")) {
                builder.lightEmission(15);
            } else if (path.equals("sea_pickle")) {
                builder.lightEmission(6);
            }
            return builder;
        }
        if (path.equals("snow")) {
            return Shapes.nonFullSolid(0.1f, null);
        }
        if (path.equals("sulfur_spike") || path.equals("small_dripleaf") || path.equals("scaffolding")) {
            return Shapes.nonFullSolid(1.0f, ToolClass.PICKAXE);
        }
        BlockSettings.Builder full = Shapes.full(1.5f, toolFor(path));
        if (path.equals("fire")) {
            full.lightEmission(15);
        } else if (path.equals("glowstone") || path.equals("shroomlight") || path.equals("beacon")
                || path.equals("end_portal") || path.equals("end_gateway") || path.equals("lava_cauldron")) {
            full.lightEmission(15);
        } else if (path.equals("nether_portal")) {
            full.lightEmission(11);
        } else if (path.equals("crying_obsidian")) {
            full.lightEmission(10);
        } else if (path.equals("magma_block") || path.equals("redstone_lamp")) {
            full.lightEmission(3);
        } else if (path.equals("potent_sulfur")) {
            full.lightEmission(8);
        }
        return full;
    }

    public static ToolClass toolFor(String path) {
        if (path.contains("stone") || path.contains("ore") || path.contains("brick")
                || path.contains("deepslate") || path.contains("quartz") || path.contains("nether")
                || path.contains("basalt") || path.contains("blackstone") || path.contains("calcite")
                || path.contains("cinnabar") || path.contains("sulfur") || path.contains("copper")
                || path.contains("iron") || path.contains("gold") || path.contains("diamond")
                || path.contains("obsidian") || path.contains("magma") || path.contains("ancient_debris")
                || path.contains("beacon") || path.contains("bell") || path.contains("rail")
                || path.contains("hopper") || path.contains("dispenser") || path.contains("dropper")
                || path.contains("observer") || path.contains("piston") || path.contains("furnace")
                || path.contains("smoker") || path.contains("enchanting_table") || path.contains("lodestone")
                || path.contains("spawner") || path.contains("vault") || path.contains("heavy_core")
                || path.contains("conduit") || path.contains("structure_block") || path.contains("jigsaw")
                || path.contains("command_block")) {
            return ToolClass.PICKAXE;
        }
        if (path.contains("log") || path.contains("wood") || path.contains("planks")
                || path.contains("chest") || path.contains("crafting_table")) {
            return ToolClass.AXE;
        }
        return null;
    }

    private static boolean isPlantLike(String path) {
        if (path.equals("fire") || path.equals("soul_fire") || path.equals("nether_portal")
                || path.equals("end_portal") || path.equals("end_gateway") || path.equals("bubble_column")
                || path.equals("light") || path.equals("barrier") || path.equals("structure_void")
                || path.equals("cave_air") || path.equals("void_air") || path.equals("powder_snow")
                || path.equals("cobweb") || path.equals("redstone_wire") || path.equals("tripwire")
                || path.equals("tripwire_hook") || path.equals("rail") || path.equals("powered_rail")
                || path.equals("detector_rail") || path.equals("activator_rail") || path.equals("frogspawn")
                || path.equals("sea_pickle") || path.equals("cocoa") || path.equals("scaffolding")
                || path.equals("glow_lichen") || path.equals("hanging_roots") || path.equals("spore_blossom")
                || path.equals("cave_vines") || path.equals("cave_vines_plant") || path.equals("twisting_vines")
                || path.equals("twisting_vines_plant") || path.equals("weeping_vines")
                || path.equals("weeping_vines_plant") || path.equals("ladder") || path.equals("vine")
                || path.equals("short_dry_grass") || path.equals("tall_dry_grass") || path.equals("leaf_litter")
                || path.equals("pink_petals") || path.equals("wildflowers") || path.equals("moss_carpet")
                || path.equals("pale_moss_carpet") || path.equals("firefly_bush") || path.equals("bush")
                || path.equals("red_shrub") || path.equals("shelf_mushroom") || path.equals("straw_bed")
                || path.equals("closed_eyeblossom") || path.equals("open_eyeblossom")
                || path.equals("torchflower") || path.equals("torchflower_crop")
                || path.equals("pitcher_crop") || path.equals("pitcher_plant")
                || path.equals("nether_sprouts") || path.equals("nether_wart")
                || path.equals("small_dripleaf") || path.equals("big_dripleaf")
                || path.equals("big_dripleaf_stem") || path.equals("cactus_flower")
                || path.equals("golden_dandelion") || path.equals("wither_rose")
                || path.equals("tall_seagrass") || path.equals("lily_pad")
                || path.equals("end_rod") || path.equals("torchflower_seeds")) {
            return true;
        }
        return path.endsWith("_sapling") || path.endsWith("_propagule") || path.endsWith("_fungus")
                || path.endsWith("_roots") || path.endsWith("_sprouts") || path.endsWith("_vines")
                || path.endsWith("_vines_plant") || path.endsWith("_coral")
                || path.endsWith("_coral_fan") || path.endsWith("_coral_wall_fan")
                || path.endsWith("_grass") || path.endsWith("_fern") || path.endsWith("_flower")
                || path.endsWith("_tulip") || path.endsWith("_bush") || path.endsWith("_petals")
                || path.endsWith("_litter") || path.endsWith("_carpet") || path.endsWith("_wart")
                || path.endsWith("_dripleaf") || path.endsWith("_dripleaf_stem")
                || path.endsWith("_head") || path.endsWith("_skull") || path.endsWith("_wall_head")
                || path.endsWith("_wall_skull") || path.endsWith("_egg") || path.endsWith("_pickle")
                || path.endsWith("_seagrass") || path.endsWith("_kelp") || path.endsWith("_banner")
                || path.endsWith("_wall_banner") || path.equals("attached_melon_stem")
                || path.equals("attached_pumpkin_stem") || path.equals("melon_stem")
                || path.equals("pumpkin_stem");
    }
}
