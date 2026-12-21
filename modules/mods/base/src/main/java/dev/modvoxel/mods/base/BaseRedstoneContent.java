package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.block.BlockEntityFactory;
import dev.modvoxel.engine.redstone.RedstoneEngine;
import dev.modvoxel.mods.kit.Shapes;

import java.util.List;

/**
 * 基础模组红石与自动化内容注册。这里在 {@link ParityContent} 之前注册官方红石路径，使奇偶校验表不再
 * 生成无属性占位方块，同时保持全部官方 id、物品与战利品表数量不变。
 */
final class BaseRedstoneContent {

    static final String NS = BaseMod.NAMESPACE;

    static final BlockProperty<Integer> POWER = BlockProperty.integer("power", 0, 15, 0);
    static final BlockProperty<Integer> DELAY = BlockProperty.integer("delay", 1, 4, 1);
    static final BlockProperty<String> MODE = BlockProperty.of(
            "mode", String.class, List.of("compare", "subtract"), "compare");
    static final BlockProperty<String> FACE = BlockProperty.of(
            "face", String.class, List.of("floor", "wall", "ceiling"), "floor");
    static final BlockProperty<Direction> FACING_HORIZONTAL = Shapes.FACING;
    static final BlockProperty<Direction> FACING_ALL = Shapes.DIRECTIONAL_FACING;
    static final BlockProperty<Direction> FACING_HOPPER =
            BlockProperty.enumOf("facing", Direction.class, Direction.DOWN);
    static final BlockProperty<Boolean> POWERED = Shapes.POWERED;
    static final BlockProperty<Boolean> LIT = Shapes.LIT;
    static final BlockProperty<Boolean> TORCH_LIT = BlockProperty.bool("lit", true);
    static final BlockProperty<Boolean> LOCKED = BlockProperty.bool("locked", false);
    static final BlockProperty<String> PISTON_TYPE = BlockProperty.of(
            "type", String.class, List.of("normal", "sticky"), "normal");
    static final BlockProperty<Boolean> SHORT = BlockProperty.bool("short", false);
    static final BlockProperty<Boolean> TRIGGERED = BlockProperty.bool("triggered", false);
    static final BlockProperty<Boolean> ENABLED = BlockProperty.bool("enabled", true);
    static final BlockProperty<Boolean> EXTENDED = BlockProperty.bool("extended", false);
    static final BlockProperty<Boolean> INVERTED = BlockProperty.bool("inverted", false);
    static final BlockProperty<Boolean> ATTACHED = Shapes.ATTACHED;
    static final BlockProperty<Boolean> DISARMED = BlockProperty.bool("disarmed", false);
    static final BlockProperty<String> RAIL_SHAPE = BlockProperty.of("shape", String.class, List.of(
            "north_south", "east_west", "ascending_north", "ascending_south",
            "ascending_east", "ascending_west"), "north_south");
    static final BlockProperty<Boolean> NORTH = Shapes.NORTH;
    static final BlockProperty<Boolean> EAST = Shapes.EAST;
    static final BlockProperty<Boolean> SOUTH = Shapes.SOUTH;
    static final BlockProperty<Boolean> WEST = Shapes.WEST;

    private BaseRedstoneContent() {
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.of(NS, path);
    }

    static void register(ModContext context, RedstoneEngine engine) {
        registerBlockEntities(context);
        Block wire = registerBlock(context, "redstone_wire", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).breakable(true).hardness(0.0f)
                .collisionShape(VoxelShape.EMPTY)
                .outlineShape(BaseRedstoneShapes::wireOutline)
                .property(POWER).property(NORTH).property(EAST).property(SOUTH).property(WEST), false);
        registerBlock(context, "redstone_torch", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).hardness(0.0f).lightEmission(7)
                .collisionShape(VoxelShape.EMPTY)
                .outlineShape(BaseRedstoneShapes::torchOutline)
                .property(TORCH_LIT).property(NORTH).property(EAST).property(SOUTH).property(WEST), true);
        registerBlock(context, "redstone_wall_torch", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).hardness(0.0f).lightEmission(7)
                .collisionShape(VoxelShape.EMPTY)
                .outlineShape(BaseRedstoneShapes::wallTorchOutline)
                .property(FACING_HORIZONTAL).property(TORCH_LIT)
                .property(NORTH).property(EAST).property(SOUTH).property(WEST), false);
        registerBlock(context, "lever", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).hardness(0.5f)
                .collisionShape(VoxelShape.EMPTY)
                .outlineShape(BaseRedstoneShapes::leverOutline)
                .property(FACE).property(FACING_HORIZONTAL).property(POWERED)
                .property(NORTH).property(EAST).property(SOUTH).property(WEST), true);
        registerBlock(context, "repeater", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).breakable(true).hardness(0.0f)
                .collisionShape(VoxelShape.EMPTY)
                .outlineShape(BaseRedstoneShapes::plate)
                .property(FACING_HORIZONTAL).property(DELAY).property(LOCKED).property(POWERED)
                .property(NORTH).property(EAST).property(SOUTH).property(WEST), true);
        registerBlock(context, "comparator", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).breakable(true).hardness(0.0f)
                .blockEntityType(id("comparator"))
                .collisionShape(VoxelShape.EMPTY)
                .outlineShape(BaseRedstoneShapes::plate)
                .property(FACING_HORIZONTAL).property(MODE).property(POWERED).property(POWER)
                .property(NORTH).property(EAST).property(SOUTH).property(WEST), true);
        registerBlock(context, "redstone_lamp", BlockSettings.builder()
                .hardness(0.3f).lightEmission(15).property(LIT), true);
        registerBlock(context, "dispenser", BlockSettings.builder()
                .hardness(3.5f).requiredTool(ToolClass.PICKAXE)
                .blockEntityType(id("dispenser"))
                .property(FACING_ALL).property(TRIGGERED), true);
        registerBlock(context, "dropper", BlockSettings.builder()
                .hardness(3.5f).requiredTool(ToolClass.PICKAXE)
                .blockEntityType(id("dropper"))
                .property(FACING_ALL).property(TRIGGERED), true);
        registerBlock(context, "hopper", BlockSettings.builder()
                .fullCube(false).opaque(false).hardness(3.0f).requiredTool(ToolClass.PICKAXE)
                .blockEntityType(id("hopper"))
                .collisionShape(BaseRedstoneShapes::hopper)
                .outlineShape(BaseRedstoneShapes::hopper)
                .property(FACING_HOPPER).property(ENABLED), true);
        registerBlock(context, "observer", BlockSettings.builder()
                .hardness(3.0f).requiredTool(ToolClass.PICKAXE)
                .property(FACING_ALL).property(POWERED), true);
        registerBlock(context, "piston", BlockSettings.builder()
                .hardness(1.5f).requiredTool(ToolClass.PICKAXE)
                .blockEntityType(id("piston"))
                .property(FACING_ALL).property(EXTENDED), true);
        registerBlock(context, "sticky_piston", BlockSettings.builder()
                .hardness(1.5f).requiredTool(ToolClass.PICKAXE)
                .blockEntityType(id("piston"))
                .property(FACING_ALL).property(EXTENDED), true);
        registerBlock(context, "piston_head", BlockSettings.builder()
                .fullCube(false).opaque(false).hardness(1.5f)
                .collisionShape(BaseRedstoneShapes::pistonHead)
                .outlineShape(BaseRedstoneShapes::pistonHeadOutline)
                .property(FACING_ALL).property(PISTON_TYPE).property(SHORT), false);
        registerBlock(context, "moving_piston", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).hardness(0.0f).breakable(false)
                .collisionShape(VoxelShape.EMPTY).outlineShape(VoxelShape.EMPTY)
                .property(FACING_ALL).property(PISTON_TYPE), false);
        registerBlock(context, "daylight_detector", BlockSettings.builder()
                .fullCube(false).opaque(false).hardness(0.2f).requiredTool(ToolClass.AXE)
                .blockEntityType(id("daylight_detector"))
                .collisionShape(BaseRedstoneShapes::daylightDetector)
                .outlineShape(BaseRedstoneShapes::daylightDetector)
                .property(INVERTED).property(POWER), true);
        registerBlock(context, "tripwire", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).hardness(0.0f)
                .collisionShape(VoxelShape.EMPTY)
                .outlineShape(BaseRedstoneShapes::tripwire)
                .property(ATTACHED).property(DISARMED).property(POWERED), false);
        registerBlock(context, "tripwire_hook", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).hardness(0.0f)
                .collisionShape(VoxelShape.EMPTY)
                .outlineShape(BaseRedstoneShapes::tripwireHook)
                .property(FACING_HORIZONTAL).property(ATTACHED).property(POWERED), true);
        registerBlock(context, "rail", BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).hardness(0.7f)
                .collisionShape(VoxelShape.EMPTY)
                .outlineShape(BaseRedstoneShapes::rail)
                .property(RAIL_SHAPE), true);
        registerRailVariant(context, "powered_rail");
        registerRailVariant(context, "detector_rail");
        registerRailVariant(context, "activator_rail");
        registerBlock(context, "iron_door", Shapes.door(5.0f, ToolClass.PICKAXE), true);
        registerBlock(context, "iron_trapdoor", Shapes.trapdoor(5.0f, ToolClass.PICKAXE), true);
        registerBlock(context, "light_weighted_pressure_plate", BlockSettings.builder()
                .fullCube(false).opaque(false).hardness(0.5f)
                .collisionShape(BaseRedstoneShapes::pressurePlate)
                .outlineShape(BaseRedstoneShapes::pressurePlate)
                .property(POWERED).property(POWER), true);
        registerBlock(context, "heavy_weighted_pressure_plate", BlockSettings.builder()
                .fullCube(false).opaque(false).hardness(0.5f)
                .collisionShape(BaseRedstoneShapes::pressurePlate)
                .outlineShape(BaseRedstoneShapes::pressurePlate)
                .property(POWERED).property(POWER), true);

        engine.registerWire(wire, POWER, NORTH, EAST, SOUTH, WEST);
        RedstoneComponents.register(engine, context);
    }

    private static void registerRailVariant(ModContext context, String path) {
        registerBlock(context, path, BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).hardness(0.7f)
                .collisionShape(VoxelShape.EMPTY)
                .outlineShape(BaseRedstoneShapes::rail)
                .property(RAIL_SHAPE).property(POWERED), true);
    }

    private static Block registerBlock(
            ModContext context, String path, BlockSettings.Builder builder, boolean withItem) {
        ResourceLocation location = id(path);
        if (withItem) {
            builder.lootTable(id("blocks/" + path));
        }
        Block block = new Block(builder.build());
        context.registries().register(Registries.BLOCK, location, block);
        if (withItem) {
            context.registries().register(Registries.ITEM, location,
                    new Item(ItemSettings.builder().placeableBlock(location).build()));
            context.registries().register(Registries.LOOT_TABLE, id("blocks/" + path),
                    LootTable.single(location, 1));
        }
        return block;
    }

    private static void registerBlockEntities(ModContext context) {
        registerBlockEntity(context, "comparator", false, 0, null);
        registerBlockEntity(context, "daylight_detector", false, 0, null);
        registerBlockEntity(context, "dispenser", false, EjectorBlockEntity.SLOTS,
                (type, position) -> new EjectorBlockEntity(type, position));
        registerBlockEntity(context, "dropper", false, EjectorBlockEntity.SLOTS,
                (type, position) -> new EjectorBlockEntity(type, position));
        registerBlockEntity(context, "hopper", true, HopperBlockEntity.SLOTS,
                (type, position) -> new HopperBlockEntity(type, position));
        registerBlockEntity(context, "piston", false, 0, null);
    }

    private static void registerBlockEntity(
            ModContext context, String path, boolean ticking, int slots, BlockEntityFactory factory) {
        ResourceLocation location = id(path);
        context.registries().register(Registries.BLOCK_ENTITY_TYPE, location,
                new BlockEntityType(new BlockEntitySettings(ticking, slots)));
        if (factory != null) {
            context.registries().register(BlockEntityFactory.REGISTRY_TYPE, location, factory);
        }
    }
}
