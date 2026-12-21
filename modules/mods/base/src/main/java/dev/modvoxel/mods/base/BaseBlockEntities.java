package dev.modvoxel.mods.base;

import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.block.BlockEntityFactory;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.block.SignBlockEntity;
import dev.modvoxel.mods.kit.ContentRegistrations;

/**
 * 共享方块实体类型和工厂契约。具体方块由主题模组拥有并引用这些核心类型。
 */
final class BaseBlockEntities {

    private static final String NS = BaseMod.NAMESPACE;

    private BaseBlockEntities() {
    }

    static void register(ModContext context) {
        RegistryKey<BlockEntityType> chestType = context.registries().register(
                Registries.BLOCK_ENTITY_TYPE, id("chest"),
                new BlockEntityType(new BlockEntitySettings(false, 27)));
        RegistryKey<BlockEntityType> furnaceType = context.registries().register(
                Registries.BLOCK_ENTITY_TYPE, id("furnace"),
                new BlockEntityType(new BlockEntitySettings(true, 3)));
        context.registries().register(BlockEntityFactory.REGISTRY_TYPE, id("chest"),
                (type, position) -> new ChestBlockEntity(type, position));
        context.registries().register(BlockEntityFactory.REGISTRY_TYPE, id("furnace"),
                (type, position) -> new FurnaceBlockEntity(type, position));

        ensureType(context, "sign", false, 0, (type, position) -> new SignBlockEntity(type, position));
        ensureType(context, "hanging_sign", false, 0, (type, position) -> new SignBlockEntity(type, position));
        ensureType(context, "barrel", false, 27, (type, position) -> new ChestBlockEntity(type, position));
        ensureType(context, "shulker_box", false, 27, (type, position) -> new ChestBlockEntity(type, position));
        ensureType(context, "bed", false, 0, null);
        ensureType(context, "campfire", false, 4, null);
        ensureType(context, "blast_furnace", true, 3, (type, position) -> new FurnaceBlockEntity(type, position));
        ensureType(context, "smoker", true, 3, (type, position) -> new FurnaceBlockEntity(type, position));
    }

    private static void ensureType(
            ModContext context, String path, boolean ticking, int slots, BlockEntityFactory factory) {
        RegistryKey<BlockEntityType> typeKey = ContentRegistrations.blockEntityType(
                context, NS, path, new BlockEntitySettings(ticking, slots));
        if (factory != null) {
            context.registries().register(BlockEntityFactory.REGISTRY_TYPE, typeKey.location(), factory);
        }
    }

    private static dev.modvoxel.api.ResourceLocation id(String path) {
        return dev.modvoxel.api.ResourceLocation.of(NS, path);
    }
}
