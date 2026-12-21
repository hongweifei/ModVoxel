package dev.modvoxel.mods.base;

import static dev.modvoxel.mods.base.ParityContent.*;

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
import dev.modvoxel.mods.kit.ContentRegistrations;

/** 方块-实体奇偶校验方块的类型和工厂。 */
final class ParityBlockEntities {

    private ParityBlockEntities() {
    }

    static void registerBlockEntities(ModContext context) {
        Registry<BlockEntityType> types = context.registries().registry(Registries.BLOCK_ENTITY_TYPE);
        Registry<BlockEntityFactory> factories = context.registries().registry(BlockEntityFactory.REGISTRY_TYPE);
        for (String path : BLOCK_ENTITIES) {
            ResourceLocation location = id(path);
            if (types.contains(location)) {
                continue;
            }
            boolean ticking = path.equals("furnace") || path.equals("blast_furnace")
                    || path.equals("smoker") || path.equals("brewing_stand") || path.equals("hopper")
                    || path.equals("beehive") || path.equals("chiseled_bookshelf");
            int slots = switch (path) {
                case "hopper" -> 5;
                case "dispenser", "dropper" -> 9;
                case "chest", "trapped_chest", "ender_chest", "barrel", "shulker_box" -> 27;
                case "furnace", "blast_furnace", "smoker" -> 3;
                case "brewing_stand" -> 5;
                case "beacon" -> 1;
                default -> 0;
            };
            BlockEntityFactory factory = switch (path) {
                case "chest", "trapped_chest", "ender_chest", "barrel", "shulker_box",
                     "hopper", "dispenser", "dropper" -> chestFactory();
                case "furnace", "blast_furnace", "smoker" -> furnaceFactory();
                case "sign", "hanging_sign" -> signFactory();
                default -> null;
            };
            ContentRegistrations.blockEntityType(
                    context, BaseMod.NAMESPACE, path, new BlockEntitySettings(ticking, slots));
            if (factory != null && !factories.contains(location)) {
                context.registries().register(BlockEntityFactory.REGISTRY_TYPE, location, factory);
            }
        }
    }

    private static BlockEntityFactory chestFactory() {
        return new BlockEntityFactory() {
            @Override
            public dev.modvoxel.engine.block.BlockEntity create(
                    dev.modvoxel.api.content.BlockEntityType type,
                    dev.modvoxel.api.math.BlockPos position) {
                return new ChestBlockEntity(type, position);
            }
        };
    }

    private static BlockEntityFactory furnaceFactory() {
        return new BlockEntityFactory() {
            @Override
            public dev.modvoxel.engine.block.BlockEntity create(
                    dev.modvoxel.api.content.BlockEntityType type,
                    dev.modvoxel.api.math.BlockPos position) {
                return new FurnaceBlockEntity(type, position);
            }
        };
    }

    private static BlockEntityFactory signFactory() {
        return new BlockEntityFactory() {
            @Override
            public dev.modvoxel.engine.block.BlockEntity create(
                    dev.modvoxel.api.content.BlockEntityType type,
                    dev.modvoxel.api.math.BlockPos position) {
                return new SignBlockEntity(type, position);
            }
        };
    }

    static String blockEntityPath(String blockPath) {
        if (blockPath.equals("bee_nest")) {
            return "beehive";
        }
        if (blockPath.equals("suspicious_sand") || blockPath.equals("suspicious_gravel")) {
            return "brushable_block";
        }
        return blockPath;
    }
}
