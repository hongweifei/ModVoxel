package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.block.BlockEntityFactory;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.block.SignBlockEntity;
import dev.modvoxel.mods.kit.BaseBlockShapes;
import dev.modvoxel.mods.kit.ContentRegistrations;

import java.util.ArrayList;
import java.util.List;

/** 方块/方块实体站，基地模组的矿石、材料和食物物品。 */
final class ExpandedBlocks {

    private static final String NS = BaseMod.NAMESPACE;

    private ExpandedBlocks() {
    }

    record Tags(List<RegistryKey<Block>> stoneOres, List<RegistryKey<Block>> deepslateOres, List<RegistryKey<Block>> allOres) {
    }

    static Tags register(ModContext context, ExpandedTables tables) {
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

        ensureSharedBlockEntityTypes(context);

        RegistryKey<Block> cobblestone = block(context, "cobblestone", BlockSettings.builder()
                .hardness(2.0f).requiredTool(ToolClass.PICKAXE)
                .lootTable(id("blocks/cobblestone")).build());
        RegistryKey<Block> gravel = block(context, "gravel", BlockSettings.builder()
                .hardness(0.6f).requiredTool(ToolClass.SHOVEL)
                .lootTable(id("blocks/gravel")).build());
        RegistryKey<Block> deepslate = block(context, "deepslate", BlockSettings.builder()
                .hardness(3.0f).requiredTool(ToolClass.PICKAXE)
                .lootTable(id("blocks/deepslate")).build());
        RegistryKey<Block> chest = block(context, "chest", BlockSettings.builder()
                .hardness(2.5f).blockEntityType(chestType.location())
                .lootTable(id("blocks/chest"))
                .collisionShape(BaseBlockShapes::chest).outlineShape(BaseBlockShapes::chest).build());
        RegistryKey<Block> furnace = block(context, "furnace", BlockSettings.builder()
                .hardness(3.5f).requiredTool(ToolClass.PICKAXE)
                .blockEntityType(furnaceType.location())
                .lootTable(id("blocks/furnace")).build());

        blockItem(context, "cobblestone", cobblestone);
        blockItem(context, "gravel", gravel);
        blockItem(context, "deepslate", deepslate);
        blockItem(context, "chest", chest);
        blockItem(context, "furnace", furnace);
        loot(context, "cobblestone", "cobblestone");
        loot(context, "gravel", "gravel");
        loot(context, "deepslate", "deepslate");
        loot(context, "chest", "chest");
        loot(context, "furnace", "furnace");

        List<RegistryKey<Block>> stoneOres = new ArrayList<>();
        List<RegistryKey<Block>> deepslateOres = new ArrayList<>();
        List<RegistryKey<Block>> allOres = new ArrayList<>();
        for (ExpandedTables.OreRow ore : tables.ores()) {
            String stonePath = ore.stoneOre();
            String deepslatePath = ore.deepslateOre();
            RegistryKey<Block> stoneOre = block(context, stonePath, BlockSettings.builder()
                    .hardness(ore.stoneHardness()).requiredTool(ore.tool())
                    .lootTable(id("blocks/" + stonePath)).build());
            RegistryKey<Block> deepslateOre = block(context, deepslatePath, BlockSettings.builder()
                    .hardness(ore.deepslateHardness()).requiredTool(ore.tool())
                    .lootTable(id("blocks/" + deepslatePath)).build());
            blockItem(context, stonePath, stoneOre);
            blockItem(context, deepslatePath, deepslateOre);
            loot(context, stonePath, ore.dropItem());
            loot(context, deepslatePath, ore.dropItem());
            stoneOres.add(stoneOre);
            deepslateOres.add(deepslateOre);
            allOres.add(stoneOre);
            allOres.add(deepslateOre);
        }

        for (ExpandedTables.ItemRow row : tables.items()) {
            ItemSettings.Builder builder = ItemSettings.builder();
            if (row.fuelTicks() > 0) {
                builder.fuelTicks(row.fuelTicks());
            }
            if (row.nutrition() > 0) {
                builder.food(row.nutrition(), row.saturation(), row.useDurationTicks());
            }
            item(context, row.path(), builder.build());
        }

        return new Tags(List.copyOf(stoneOres), List.copyOf(deepslateOres), List.copyOf(allOres));
    }

    private static void ensureSharedBlockEntityTypes(ModContext context) {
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

    private static RegistryKey<Block> block(ModContext context, String path, BlockSettings settings) {
        return ContentRegistrations.block(context, NS, path, settings);
    }

    private static RegistryKey<Item> item(ModContext context, String path, ItemSettings settings) {
        return ContentRegistrations.item(context, NS, path, settings);
    }

    private static void blockItem(ModContext context, String path, RegistryKey<Block> block) {
        ContentRegistrations.blockItem(context, NS, path, block);
    }

    private static void loot(ModContext context, String path, String itemPath) {
        ContentRegistrations.loot(context, NS, "blocks/" + path, itemPath, 1);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(NS, path);
    }
}
