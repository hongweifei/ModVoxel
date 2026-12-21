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
import dev.modvoxel.mods.kit.ContentRegistrations;

/** 方块-实体奇偶校验方块的类型和工厂。 */
final class ParityBlockEntities {

    private ParityBlockEntities() {
    }

    static void registerBlockEntities(ModContext context, ParityTables tables) {
        Registry<BlockEntityType> types = context.registries().registry(Registries.BLOCK_ENTITY_TYPE);
        Registry<BlockEntityFactory> factories = context.registries().registry(BlockEntityFactory.REGISTRY_TYPE);
        for (ParityTables.BlockEntityRow row : tables.blockEntities()) {
            String path = row.path();
            ResourceLocation location = id(path);
            if (types.contains(location)) {
                continue;
            }
            BlockEntityFactory factory = switch (row.factory()) {
                case "chest" -> chestFactory();
                case "furnace" -> furnaceFactory();
                case "sign" -> signFactory();
                case "none" -> null;
                default -> throw new IllegalStateException(
                        "Unknown block entity factory '" + row.factory() + "' for " + path);
            };
            ContentRegistrations.blockEntityType(
                    context, BaseMod.NAMESPACE, path,
                    new BlockEntitySettings(row.ticking(), row.inventorySlots()));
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
