package dev.modvoxel.mods.kit;

import dev.modvoxel.api.content.Axis;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.math.Direction;

import java.util.List;

/**
 * 捆绑内容系列的共享方块设置和属性约定。各个系列文件仅提供 ID、硬度、工具类别和工艺/战利品数据。
 */
public final class Shapes {

    public static final List<Direction> HORIZONTAL =
            List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);
    public static final List<Direction> VERTICAL = List.of(Direction.UP, Direction.DOWN);

    public static final BlockProperty<Direction> FACING =
            BlockProperty.of("facing", Direction.class, HORIZONTAL, Direction.NORTH);
    public static final BlockProperty<Direction> DIRECTIONAL_FACING =
            BlockProperty.enumOf("facing", Direction.class, Direction.NORTH);
    public static final BlockProperty<Direction> VERTICAL_DIRECTION =
            BlockProperty.of("vertical_direction", Direction.class, VERTICAL, Direction.UP);
    public static final BlockProperty<Axis> AXIS = BlockProperty.enumOf("axis", Axis.class, Axis.Y);
    public static final BlockProperty<Boolean> WATERLOGGED = BlockProperty.bool("waterlogged", false);
    public static final BlockProperty<String> HALF =
            BlockProperty.of("half", String.class, List.of("bottom", "top"), "bottom");
    public static final BlockProperty<String> SLAB_TYPE =
            BlockProperty.of("type", String.class, List.of("bottom", "top", "double"), "bottom");
    public static final BlockProperty<String> STAIR_SHAPE = BlockProperty.of(
            "shape", String.class,
            List.of("straight", "inner_left", "inner_right", "outer_left", "outer_right"), "straight");
    public static final BlockProperty<String> HINGE =
            BlockProperty.of("hinge", String.class, List.of("left", "right"), "left");
    public static final BlockProperty<String> BED_PART =
            BlockProperty.of("part", String.class, List.of("head", "foot"), "foot");
    public static final BlockProperty<String> THICKNESS = BlockProperty.of(
            "thickness", String.class, List.of("tip", "frustum", "middle", "base"), "tip");
    public static final BlockProperty<Boolean> OPEN = BlockProperty.bool("open", false);
    public static final BlockProperty<Boolean> POWERED = BlockProperty.bool("powered", false);
    public static final BlockProperty<Boolean> IN_WALL = BlockProperty.bool("in_wall", false);
    public static final BlockProperty<Boolean> UP = BlockProperty.bool("up", true);
    public static final BlockProperty<Boolean> NORTH = BlockProperty.bool("north", false);
    public static final BlockProperty<Boolean> EAST = BlockProperty.bool("east", false);
    public static final BlockProperty<Boolean> SOUTH = BlockProperty.bool("south", false);
    public static final BlockProperty<Boolean> WEST = BlockProperty.bool("west", false);
    public static final BlockProperty<Boolean> ATTACHED = BlockProperty.bool("attached", false);
    public static final BlockProperty<Boolean> LIT = BlockProperty.bool("lit", false);
    public static final BlockProperty<Boolean> SIGNAL_FIRE = BlockProperty.bool("signal_fire", false);
    public static final BlockProperty<Boolean> HANGING = BlockProperty.bool("hanging", false);
    public static final BlockProperty<Boolean> OCCUPIED = BlockProperty.bool("occupied", false);
    public static final BlockProperty<Boolean> PERSISTENT = BlockProperty.bool("persistent", false);
    public static final BlockProperty<Boolean> SNOWY = BlockProperty.bool("snowy", false);
    public static final BlockProperty<Integer> DISTANCE = BlockProperty.integer("distance", 1, 7, 7);
    public static final BlockProperty<Integer> STAGE = BlockProperty.integer("stage", 0, 1, 0);
    public static final BlockProperty<Integer> ROTATION = BlockProperty.integer("rotation", 0, 15, 0);
    public static final BlockProperty<Integer> AGE_7 = BlockProperty.integer("age", 0, 7, 0);
    public static final BlockProperty<Integer> AGE_15 = BlockProperty.integer("age", 0, 15, 0);
    public static final BlockProperty<Integer> MOISTURE = BlockProperty.integer("moisture", 0, 7, 0);
    public static final BlockProperty<Integer> CANDLES = BlockProperty.integer("candles", 1, 4, 1);

    private static final BlockProperty<Integer> SHAPES_SNOW = BlockProperty.integer("layers", 1, 8, 1);

    private Shapes() {
    }

    public static BlockSettings.Builder full(float hardness, ToolClass tool) {
        BlockSettings.Builder builder = BlockSettings.builder().hardness(hardness);
        if (tool != null) {
            builder.requiredTool(tool);
        }
        return builder;
    }

    public static BlockSettings.Builder gravity(float hardness, ToolClass tool) {
        return full(hardness, tool);
    }

    public static BlockSettings.Builder transparentFull(float hardness, ToolClass tool) {
        return full(hardness, tool).opaque(false);
    }

    public static BlockSettings.Builder plant(float hardness) {
        return BlockSettings.builder().solid(false).fullCube(false).opaque(false).hardness(hardness)
                .collisionShape(BaseBlockShapes::empty)
                .outlineShape(BaseBlockShapes::plantOutline);
    }

    public static BlockSettings.Builder nonFullSolid(float hardness, ToolClass tool) {
        BlockSettings.Builder builder = BlockSettings.builder().fullCube(false).opaque(false).hardness(hardness);
        if (tool != null) {
            builder.requiredTool(tool);
        }
        return builder;
    }

    public static BlockSettings.Builder log(float hardness, ToolClass tool) {
        return full(hardness, tool).property(AXIS);
    }

    public static BlockSettings.Builder pillar(float hardness, ToolClass tool) {
        return full(hardness, tool).property(AXIS);
    }

    public static BlockSettings.Builder leaves(float hardness) {
        return BlockSettings.builder()
                .fullCube(false).opaque(false).hardness(hardness)
                .property(PERSISTENT)
                .property(DISTANCE);
    }

    public static BlockSettings.Builder sapling(float hardness) {
        return plant(hardness).property(STAGE).randomTickable(true);
    }

    public static BlockSettings.Builder crop(float hardness) {
        return plant(hardness).property(AGE_7).randomTickable(true);
    }

    public static BlockSettings.Builder plantStage(float hardness) {
        return plant(hardness).property(STAGE);
    }

    public static BlockSettings.Builder slab(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool).property(SLAB_TYPE)
                .collisionShape(BaseBlockShapes::slab)
                .outlineShape(BaseBlockShapes::slab);
    }

    public static BlockSettings.Builder stairs(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool).property(FACING).property(HALF).property(STAIR_SHAPE)
                .collisionShape(BaseBlockShapes::stairs)
                .outlineShape(BaseBlockShapes::stairs);
    }

    public static BlockSettings.Builder wall(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool)
                .property(UP).property(NORTH).property(EAST).property(SOUTH).property(WEST)
                .collisionShape(BaseBlockShapes::wall)
                .outlineShape(BaseBlockShapes::wall);
    }

    public static BlockSettings.Builder fence(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool)
                .property(NORTH).property(EAST).property(SOUTH).property(WEST)
                .collisionShape(BaseBlockShapes::fence)
                .outlineShape(BaseBlockShapes::fence);
    }

    public static BlockSettings.Builder fenceGate(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool)
                .property(FACING).property(OPEN).property(IN_WALL)
                .collisionShape(BaseBlockShapes::fenceGate)
                .outlineShape(BaseBlockShapes::fenceGateOutline);
    }

    public static BlockSettings.Builder door(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool)
                .property(FACING).property(HALF).property(HINGE).property(OPEN).property(POWERED)
                .collisionShape(BaseBlockShapes::door)
                .outlineShape(BaseBlockShapes::door);
    }

    public static BlockSettings.Builder trapdoor(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool)
                .property(FACING).property(HALF).property(OPEN).property(POWERED)
                .collisionShape(BaseBlockShapes::trapdoor)
                .outlineShape(BaseBlockShapes::trapdoor);
    }

    public static BlockSettings.Builder pressurePlate(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool).property(POWERED)
                .collisionShape(BaseBlockShapes::pressurePlate)
                .outlineShape(BaseBlockShapes::pressurePlate);
    }

    public static BlockSettings.Builder button(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool).property(POWERED)
                .collisionShape(BaseBlockShapes::button)
                .outlineShape(BaseBlockShapes::button);
    }

    public static BlockSettings.Builder sign(float hardness) {
        return plant(hardness).property(ROTATION).property(WATERLOGGED)
                .outlineShape(BaseBlockShapes::signOutline);
    }

    public static BlockSettings.Builder wallSign(float hardness) {
        return plant(hardness).property(FACING).property(WATERLOGGED)
                .outlineShape(BaseBlockShapes::signOutline);
    }

    public static BlockSettings.Builder hangingSign(float hardness) {
        return plant(hardness).property(ROTATION).property(ATTACHED).property(WATERLOGGED)
                .outlineShape(BaseBlockShapes::hangingSignOutline);
    }

    public static BlockSettings.Builder wallHangingSign(float hardness) {
        return plant(hardness).property(FACING).property(WATERLOGGED)
                .outlineShape(BaseBlockShapes::hangingSignOutline);
    }

    public static BlockSettings.Builder pane(float hardness, ToolClass tool) {
        return BlockSettings.builder().fullCube(false).opaque(false).hardness(hardness)
                .property(NORTH).property(EAST).property(SOUTH).property(WEST)
                .collisionShape(BaseBlockShapes::pane)
                .outlineShape(BaseBlockShapes::pane);
    }

    public static BlockSettings.Builder pane(float hardness) {
        return pane(hardness, null);
    }

    public static BlockSettings.Builder ladder(float hardness) {
        return nonFullSolid(hardness, ToolClass.AXE).property(FACING).property(WATERLOGGED)
                .climbable(true)
                .collisionShape(BaseBlockShapes::empty)
                .outlineShape(BaseBlockShapes::ladderOutline);
    }

    public static BlockSettings.Builder candle(float hardness) {
        return plant(hardness).lightEmission(3).property(CANDLES).property(LIT)
                .outlineShape(BaseBlockShapes::candleOutline);
    }

    public static BlockSettings.Builder banner(float hardness) {
        return plant(hardness).property(ROTATION)
                .outlineShape(BaseBlockShapes::bannerOutline);
    }

    public static BlockSettings.Builder wallBanner(float hardness) {
        return plant(hardness).property(FACING)
                .outlineShape(BaseBlockShapes::bannerOutline);
    }

    public static BlockSettings.Builder bed(float hardness) {
        return nonFullSolid(hardness, null).property(FACING).property(BED_PART).property(OCCUPIED)
                .collisionShape(BaseBlockShapes::bed)
                .outlineShape(BaseBlockShapes::bed);
    }

    public static BlockSettings.Builder carpet(float hardness) {
        return nonFullSolid(hardness, null)
                .collisionShape(BaseBlockShapes::carpet)
                .outlineShape(BaseBlockShapes::carpet);
    }

    public static BlockSettings.Builder bulb(float hardness, ToolClass tool) {
        return full(hardness, tool).lightEmission(15).property(LIT).property(POWERED);
    }

    public static BlockSettings.Builder copperChain(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool).property(AXIS).property(WATERLOGGED)
                .collisionShape(BaseBlockShapes::chain)
                .outlineShape(BaseBlockShapes::chain);
    }

    public static BlockSettings.Builder lightningRod(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool).property(DIRECTIONAL_FACING).property(POWERED).property(WATERLOGGED)
                .collisionShape(BaseBlockShapes::rod)
                .outlineShape(BaseBlockShapes::rod);
    }

    public static BlockSettings.Builder dripstone(float hardness, ToolClass tool) {
        return nonFullSolid(hardness, tool)
                .property(VERTICAL_DIRECTION).property(THICKNESS).property(WATERLOGGED)
                .collisionShape(BaseBlockShapes::dripstone)
                .outlineShape(BaseBlockShapes::dripstone);
    }

    public static BlockSettings.Builder lantern(float hardness, int light) {
        return plant(hardness).lightEmission(light).property(HANGING).property(WATERLOGGED)
                .collisionShape(BaseBlockShapes::lantern)
                .outlineShape(BaseBlockShapes::lantern);
    }

    public static BlockSettings.Builder campfire(float hardness) {
        return nonFullSolid(hardness, ToolClass.AXE).lightEmission(15)
                .property(FACING).property(LIT).property(SIGNAL_FIRE).property(WATERLOGGED)
                .collisionShape(BaseBlockShapes::campfire)
                .outlineShape(BaseBlockShapes::campfire);
    }

    public static BlockSettings.Builder farmland(float hardness) {
        return nonFullSolid(hardness, ToolClass.SHOVEL).property(MOISTURE)
                .collisionShape(BaseBlockShapes::farmland)
                .outlineShape(BaseBlockShapes::farmland);
    }

    public static BlockSettings.Builder snowLayer(float hardness) {
        return plant(hardness).property(SHAPES_SNOW)
                .collisionShape(BaseBlockShapes::snowLayer)
                .outlineShape(BaseBlockShapes::snowLayer);
    }

    public static BlockSettings.Builder soulSand(float hardness, ToolClass tool) {
        return full(hardness, tool).speedFactor(0.4)
                .collisionShape(BaseBlockShapes::soulSand)
                .outlineShape(BaseBlockShapes::soulSand);
    }

    public static BlockSettings.Builder powderSnow(float hardness) {
        return BlockSettings.builder().solid(false).fullCube(false).opaque(false).hardness(hardness)
                .sinking(true).speedFactor(0.4)
                .collisionShape(BaseBlockShapes::powderSnow)
                .outlineShape(BaseBlockShapes::full);
    }

    public static BlockSettings.Builder cobweb(float hardness) {
        return BlockSettings.builder().solid(false).fullCube(false).opaque(false).hardness(hardness)
                .speedFactor(0.25).climbable(false)
                .collisionShape(BaseBlockShapes::cobweb)
                .outlineShape(BaseBlockShapes::cobwebOutline);
    }

    public static BlockSettings.Builder scaffolding(float hardness) {
        return nonFullSolid(hardness, null).scaffolding(true)
                .collisionShape(BaseBlockShapes::scaffolding)
                .outlineShape(BaseBlockShapes::full);
    }

    public static BlockSettings.Builder cauldron(float hardness, ToolClass tool) {
        return full(hardness, tool)
                .collisionShape(BaseBlockShapes::cauldron)
                .outlineShape(BaseBlockShapes::cauldron);
    }

    public static BlockSettings.Builder hopper(float hardness, ToolClass tool) {
        return full(hardness, tool)
                .collisionShape(BaseBlockShapes::hopper)
                .outlineShape(BaseBlockShapes::hopper);
    }

    public static BlockSettings.Builder rail(float hardness) {
        return BlockSettings.builder().solid(false).fullCube(false).opaque(false).hardness(hardness)
                .collisionShape(BaseBlockShapes::empty)
                .outlineShape(BaseBlockShapes::rail);
    }
}
