package dev.modvoxel.mods.base;

import static dev.modvoxel.mods.base.ParityContent.id;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.CookingRecipe;
import dev.modvoxel.api.content.Enchantment;
import dev.modvoxel.api.content.EnchantmentRarity;
import dev.modvoxel.api.content.EnchantmentSettings;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemIngredient;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.Menu;
import dev.modvoxel.api.content.MenuSettings;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.MobEffectSettings;
import dev.modvoxel.api.content.Particle;
import dev.modvoxel.api.content.ParticleSettings;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.ShapedRecipe;
import dev.modvoxel.api.content.SoundEvent;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.block.BlockEntityFactory;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.block.SignBlockEntity;
import dev.modvoxel.mods.kit.Shapes;

import java.util.HashSet;
import java.util.Set;

/** 方块和物品奇偶校验方块注册（设置、工具、植物分类）。 */
final class ParityBlocks {

    private ParityBlocks() {
    }

    static void registerBlocksAndItems(ModContext context, ParityTables tables) {
        Registry<Block> blocks = context.registries().registry(Registries.BLOCK);
        Registry<Item> items = context.registries().registry(Registries.ITEM);
        Registry<LootTable> lootTables = context.registries().registry(Registries.LOOT_TABLE);
        Registry<BlockEntityType> blockEntityTypes =
                context.registries().registry(Registries.BLOCK_ENTITY_TYPE);
        Set<String> missingItems = new HashSet<>(tables.items());
        for (String path : tables.blocks()) {
            ResourceLocation location = id(path);
            if (blocks.contains(location)) {
                continue;
            }
            boolean willHaveItem = items.contains(location) || missingItems.contains(path);
            BlockSettings.Builder settings = settingsFor(path);
            ResourceLocation lootTable = id("blocks/" + path);
            if (willHaveItem) {
                settings.lootTable(lootTable);
            }
            String bePath = ParityBlockEntities.blockEntityPath(path);
            if (bePath != null && blockEntityTypes.contains(id(bePath))) {
                settings.blockEntityType(id(bePath));
            }
            context.registries().register(Registries.BLOCK, location, new Block(settings.build()));
            if (willHaveItem && !items.contains(location)) {
                context.registries().register(Registries.ITEM, location,
                        new Item(ItemSettings.builder().placeableBlock(location).build()));
            }
            if (willHaveItem && !lootTables.contains(lootTable)) {
                context.registries().register(Registries.LOOT_TABLE, lootTable, LootTable.single(location, 1));
            }
        }
        for (String path : tables.items()) {
            ResourceLocation location = id(path);
            if (items.contains(location)) {
                continue;
            }
            ItemSettings.Builder settings = ItemSettings.builder();
            if (blocks.contains(location)) {
                settings.placeableBlock(location);
            }
            if (path.endsWith("_spawn_egg")) {
                String entityPath = path.substring(0, path.length() - "_spawn_egg".length());
                if (BaseMobRuntime.isImplementedSpecies(entityPath)) {
                    settings.spawnEntity(id(entityPath));
                }
            }
            context.registries().register(Registries.ITEM, location, new Item(settings.build()));
        }
    }

    private static BlockSettings.Builder settingsFor(String path) {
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

    private static ToolClass toolFor(String path) {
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
