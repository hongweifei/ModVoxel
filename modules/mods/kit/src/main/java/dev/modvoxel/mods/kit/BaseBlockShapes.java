package dev.modvoxel.mods.kit;

import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Axis;
import dev.modvoxel.api.math.Direction;

import java.util.Locale;
import java.util.Map;

/**
 * 基本内容系列的属性驱动碰撞和轮廓形状。提供者由 {@link Shapes} 工厂助手附加并由家庭选择，因此不会咨询方块 id，自定义状态纯粹根据其属性值构建其形状。
 */
public final class BaseBlockShapes {

    private static final VoxelShape PLANT_OUTLINE = VoxelShape.pixels(4, 0, 4, 12, 14, 12);
    private static final VoxelShape CARPET = VoxelShape.pixels(0, 0, 0, 16, 1, 16);
    private static final VoxelShape CORAL_LIKE = VoxelShape.pixels(2, 0, 2, 14, 10, 14);

    private BaseBlockShapes() {
    }

    static VoxelShape empty(BlockState state) {
        return VoxelShape.EMPTY;
    }

    static VoxelShape full(BlockState state) {
        return VoxelShape.FULL_CUBE;
    }

    static VoxelShape plantOutline(BlockState state) {
        return PLANT_OUTLINE;
    }

    public static VoxelShape slab(BlockState state) {
        String type = text(state, "type", "bottom");
        if (type.equals("double")) {
            return VoxelShape.FULL_CUBE;
        }
        if (type.equals("top")) {
            return VoxelShape.box(0, 0.5, 0, 1, 1, 1);
        }
        return VoxelShape.box(0, 0, 0, 1, 0.5, 1);
    }

    public static VoxelShape stairs(BlockState state) {
        Map<String, Object> values = state.values();
        Direction facing = direction(values, "facing", Direction.NORTH);
        boolean top = bool(values, "top", false) || text(state, "half", "bottom").equals("top");
        double lowMin = top ? 0.5 : 0.0;
        double lowMax = top ? 1.0 : 0.5;
        double highMin = top ? 0.0 : 0.5;
        double highMax = top ? 0.5 : 1.0;
        VoxelShape.Builder builder = VoxelShape.builder().box(0, lowMin, 0, 1, lowMax, 1);
        switch (facing) {
            case EAST -> builder.box(0.5, highMin, 0, 1, highMax, 1);
            case WEST -> builder.box(0, highMin, 0, 0.5, highMax, 1);
            case SOUTH -> builder.box(0, highMin, 0.5, 1, highMax, 1);
            default -> builder.box(0, highMin, 0, 1, highMax, 0.5);
        }
        String shape = text(state, "shape", "straight");
        if (shape.startsWith("inner_")) {
            boolean right = shape.endsWith("right");
            switch (facing) {
                case EAST -> builder.box(0.5, highMin, right ? 0.5 : 0, 1, highMax, right ? 1 : 0.5);
                case WEST -> builder.box(0, highMin, right ? 0.5 : 0, 0.5, highMax, right ? 1 : 0.5);
                case SOUTH -> builder.box(right ? 0.5 : 0, highMin, 0.5, right ? 1 : 0.5, highMax, 1);
                default -> builder.box(right ? 0.5 : 0, highMin, 0, right ? 1 : 0.5, highMax, 0.5);
            }
        }
        return builder.build();
    }

    public static VoxelShape wall(BlockState state) {
        Map<String, Object> values = state.values();
        boolean up = bool(values, "up", true);
        double height = up ? 1.0 : 0.8125;
        VoxelShape.Builder builder = VoxelShape.builder()
                .box(0.3125, 0, 0.3125, 0.6875, height, 0.6875);
        if (bool(values, "north", false)) {
            builder.box(0.375, 0, 0, 0.625, height, 0.3125);
        }
        if (bool(values, "south", false)) {
            builder.box(0.375, 0, 0.6875, 0.625, height, 1);
        }
        if (bool(values, "west", false)) {
            builder.box(0, 0, 0.375, 0.3125, height, 0.625);
        }
        if (bool(values, "east", false)) {
            builder.box(0.6875, 0, 0.375, 1, height, 0.625);
        }
        return builder.build();
    }

    static VoxelShape fence(BlockState state) {
        Map<String, Object> values = state.values();
        VoxelShape.Builder builder = VoxelShape.builder()
                .box(0.375, 0, 0.375, 0.625, 1, 0.625);
        if (bool(values, "north", false)) {
            builder.box(0.4375, 0.3125, 0, 0.5625, 0.8125, 0.375);
        }
        if (bool(values, "south", false)) {
            builder.box(0.4375, 0.3125, 0.625, 0.5625, 0.8125, 1);
        }
        if (bool(values, "west", false)) {
            builder.box(0, 0.3125, 0.4375, 0.375, 0.8125, 0.5625);
        }
        if (bool(values, "east", false)) {
            builder.box(0.625, 0.3125, 0.4375, 1, 0.8125, 0.5625);
        }
        return builder.build();
    }

    static VoxelShape pane(BlockState state) {
        Map<String, Object> values = state.values();
        boolean north = bool(values, "north", false);
        boolean south = bool(values, "south", false);
        boolean west = bool(values, "west", false);
        boolean east = bool(values, "east", false);
        VoxelShape.Builder builder = VoxelShape.builder()
                .box(0.4375, 0, 0.4375, 0.5625, 1, 0.5625);
        if (north || south) {
            builder.box(0.4375, 0, 0, 0.5625, 1, 1);
        }
        if (east || west) {
            builder.box(0, 0, 0.4375, 1, 1, 0.5625);
        }
        return builder.build();
    }

    static VoxelShape fenceGate(BlockState state) {
        Map<String, Object> values = state.values();
        Direction facing = direction(values, "facing", Direction.NORTH);
        boolean open = bool(values, "open", false);
        if (open) {
            return VoxelShape.EMPTY;
        }
        boolean alongX = facing == Direction.NORTH || facing == Direction.SOUTH;
        double height = bool(values, "in_wall", false) ? 0.875 : 1.0;
        if (alongX) {
            return VoxelShape.builder()
                    .box(0, 0, 0.375, 1, height, 0.625)
                    .box(0, 0, 0.375, 0.1875, height, 0.625)
                    .box(0.8125, 0, 0.375, 1, height, 0.625)
                    .build();
        }
        return VoxelShape.builder()
                .box(0.375, 0, 0, 0.625, height, 1)
                .box(0.375, 0, 0, 0.625, height, 0.1875)
                .box(0.375, 0, 0.8125, 0.625, height, 1)
                .build();
    }

    static VoxelShape fenceGateOutline(BlockState state) {
        Map<String, Object> values = state.values();
        Direction facing = direction(values, "facing", Direction.NORTH);
        boolean open = bool(values, "open", false);
        boolean inWall = bool(values, "in_wall", false);
        boolean alongX = (facing == Direction.NORTH || facing == Direction.SOUTH) != open;
        double height = inWall ? 0.875 : 1.0;
        VoxelShape.Builder builder = VoxelShape.builder();
        if (alongX) {
            builder.box(0, 0, 0.375, 0.1875, height, 0.625)
                    .box(0.8125, 0, 0.375, 1, height, 0.625)
                    .box(0.1875, 0.3125, 0.4375, 0.8125, 0.4375, 0.5625)
                    .box(0.1875, 0.6875, 0.4375, 0.8125, 0.8125, 0.5625);
        } else {
            builder.box(0.375, 0, 0, 0.625, height, 0.1875)
                    .box(0.375, 0, 0.8125, 0.625, height, 1)
                    .box(0.4375, 0.3125, 0.1875, 0.5625, 0.4375, 0.8125)
                    .box(0.4375, 0.6875, 0.1875, 0.5625, 0.8125, 0.8125);
        }
        return builder.build();
    }

    static VoxelShape door(BlockState state) {
        Map<String, Object> values = state.values();
        Direction facing = direction(values, "facing", Direction.NORTH);
        boolean open = bool(values, "open", false);
        boolean rightHinge = text(state, "hinge", "left").equals("right");
        double thickness = 0.1875;
        boolean verticalFacing = facing == Direction.NORTH || facing == Direction.SOUTH;
        if (!open) {
            return switch (facing) {
                case NORTH -> VoxelShape.box(0, 0, 0, 1, 1, thickness);
                case SOUTH -> VoxelShape.box(0, 0, 1 - thickness, 1, 1, 1);
                case WEST -> VoxelShape.box(0, 0, 0, thickness, 1, 1);
                case EAST -> VoxelShape.box(1 - thickness, 0, 0, 1, 1, 1);
                default -> VoxelShape.box(0, 0, 0, 1, 1, thickness);
            };
        }
        if (verticalFacing) {
            double x0 = rightHinge ? 1 - thickness : 0.0;
            return VoxelShape.box(x0, 0, 0, x0 + thickness, 1, 1);
        }
        double z0 = rightHinge ? 1 - thickness : 0.0;
        return VoxelShape.box(0, 0, z0, 1, 1, z0 + thickness);
    }

    static VoxelShape trapdoor(BlockState state) {
        Map<String, Object> values = state.values();
        Direction facing = direction(values, "facing", Direction.NORTH);
        boolean open = bool(values, "open", false);
        boolean top = text(state, "half", "bottom").equals("top");
        double thickness = 0.1875;
        if (!open) {
            return top
                    ? VoxelShape.box(0, 1 - thickness, 0, 1, 1, 1)
                    : VoxelShape.box(0, 0, 0, 1, thickness, 1);
        }
        return switch (facing) {
            case NORTH -> VoxelShape.box(0, 0, 0, 1, 1, thickness);
            case SOUTH -> VoxelShape.box(0, 0, 1 - thickness, 1, 1, 1);
            case WEST -> VoxelShape.box(0, 0, 0, thickness, 1, 1);
            case EAST -> VoxelShape.box(1 - thickness, 0, 0, 1, 1, 1);
            default -> VoxelShape.box(0, 0, 0, 1, 1, thickness);
        };
    }

    static VoxelShape pressurePlate(BlockState state) {
        double height = bool(state.values(), "powered", false) ? 0.03125 : 0.0625;
        return VoxelShape.box(0.0625, 0, 0.0625, 0.9375, height, 0.9375);
    }

    static VoxelShape button(BlockState state) {
        Map<String, Object> values = state.values();
        if (values.containsKey("facing")) {
            Direction facing = direction(values, "facing", Direction.NORTH);
            double thickness = 0.125;
            return switch (facing) {
                case NORTH -> VoxelShape.box(0.3125, 0.375, 0, 0.6875, 0.625, thickness);
                case SOUTH -> VoxelShape.box(0.3125, 0.375, 1 - thickness, 0.6875, 0.625, 1);
                case WEST -> VoxelShape.box(0, 0.375, 0.3125, thickness, 0.625, 0.6875);
                case EAST -> VoxelShape.box(1 - thickness, 0.375, 0.3125, 1, 0.625, 0.6875);
                case UP -> VoxelShape.box(0.3125, 0, 0.375, 0.6875, thickness, 0.625);
                case DOWN -> VoxelShape.box(0.3125, 1 - thickness, 0.375, 0.6875, 1, 0.625);
            };
        }
        return VoxelShape.box(0.3125, 0, 0.375, 0.6875, 0.125, 0.625);
    }

    static VoxelShape ladder(BlockState state) {
        return VoxelShape.EMPTY;
    }

    static VoxelShape ladderOutline(BlockState state) {
        Direction facing = direction(state.values(), "facing", Direction.NORTH);
        double thickness = 0.0625;
        return switch (facing) {
            case NORTH -> VoxelShape.box(0, 0, 0, 1, 1, thickness);
            case SOUTH -> VoxelShape.box(0, 0, 1 - thickness, 1, 1, 1);
            case WEST -> VoxelShape.box(0, 0, 0, thickness, 1, 1);
            case EAST -> VoxelShape.box(1 - thickness, 0, 0, 1, 1, 1);
            default -> VoxelShape.box(0, 0, 0, 1, 1, thickness);
        };
    }

    static VoxelShape signOutline(BlockState state) {
        Map<String, Object> values = state.values();
        boolean hanging = values.containsKey("attached");
        Direction facing = direction(values, "facing", Direction.NORTH);
        boolean thinZ;
        Object rotation = values.get("rotation");
        if (rotation instanceof Number number) {
            int quarter = (Math.floorMod(number.intValue(), 16) + 2) / 4 % 4;
            thinZ = quarter % 2 == 0;
        } else {
            thinZ = facing == Direction.NORTH || facing == Direction.SOUTH;
        }
        if (hanging) {
            if (thinZ) {
                return VoxelShape.builder()
                        .box(0.0625, 0.3125, 0.4375, 0.9375, 0.6875, 0.5625)
                        .box(0.125, 0.6875, 0.4375, 0.1875, 1, 0.5625)
                        .box(0.8125, 0.6875, 0.4375, 0.875, 1, 0.5625)
                        .build();
            }
            return VoxelShape.builder()
                    .box(0.4375, 0.3125, 0.0625, 0.5625, 0.6875, 0.9375)
                    .box(0.4375, 0.6875, 0.125, 0.5625, 1, 0.1875)
                    .box(0.4375, 0.6875, 0.8125, 0.5625, 1, 0.875)
                    .build();
        }
        if (values.containsKey("facing") && !values.containsKey("rotation")) {
            return switch (facing) {
                case NORTH -> VoxelShape.box(0.125, 0.25, 0, 0.875, 0.75, 0.125);
                case SOUTH -> VoxelShape.box(0.125, 0.25, 0.875, 0.875, 0.75, 1);
                case WEST -> VoxelShape.box(0, 0.25, 0.125, 0.125, 0.75, 0.875);
                case EAST -> VoxelShape.box(0.875, 0.25, 0.125, 1, 0.75, 0.875);
                default -> VoxelShape.box(0.125, 0.25, 0, 0.875, 0.75, 0.125);
            };
        }
        VoxelShape.Builder builder = VoxelShape.builder()
                .box(0.4375, 0, 0.4375, 0.5625, 0.5, 0.5625);
        if (thinZ) {
            builder.box(0.125, 0.5, 0.4375, 0.875, 0.875, 0.5625);
        } else {
            builder.box(0.4375, 0.5, 0.125, 0.5625, 0.875, 0.875);
        }
        return builder.build();
    }

    static VoxelShape hangingSignOutline(BlockState state) {
        return signOutline(state);
    }

    static VoxelShape candleOutline(BlockState state) {
        int count = Math.max(1, Math.min(4, integer(state.values(), "candles", 1)));
        VoxelShape.Builder builder = VoxelShape.builder();
        double[][] positions = switch (count) {
            case 2 -> new double[][] {{0.3125, 0.4375}, {0.5625, 0.4375}};
            case 3 -> new double[][] {{0.3125, 0.3125}, {0.5625, 0.3125}, {0.4375, 0.5625}};
            case 4 -> new double[][] {
                    {0.3125, 0.3125}, {0.5625, 0.3125}, {0.3125, 0.5625}, {0.5625, 0.5625}};
            default -> new double[][] {{0.4375, 0.4375}};
        };
        for (double[] position : positions) {
            builder.box(position[0], 0, position[1], position[0] + 0.125, 0.375, position[1] + 0.125);
        }
        return builder.build();
    }

    static VoxelShape bannerOutline(BlockState state) {
        Map<String, Object> values = state.values();
        if (values.containsKey("facing") && !values.containsKey("rotation")) {
            Direction facing = direction(values, "facing", Direction.NORTH);
            return switch (facing) {
                case NORTH -> VoxelShape.box(0.0625, 0, 0, 0.9375, 1, 0.0625);
                case SOUTH -> VoxelShape.box(0.0625, 0, 0.9375, 0.9375, 1, 1);
                case WEST -> VoxelShape.box(0, 0, 0.0625, 0.0625, 1, 0.9375);
                case EAST -> VoxelShape.box(0.9375, 0, 0.0625, 1, 1, 0.9375);
                default -> VoxelShape.box(0.0625, 0, 0, 0.9375, 1, 0.0625);
            };
        }
        return VoxelShape.builder()
                .box(0.4375, 0, 0.4375, 0.5625, 0.75, 0.5625)
                .box(0.0625, 0.375, 0.4375, 0.9375, 1, 0.5625)
                .build();
    }

    static VoxelShape bed(BlockState state) {
        return VoxelShape.box(0, 0, 0, 1, 0.5625, 1);
    }

    static VoxelShape carpet(BlockState state) {
        return CARPET;
    }

    static VoxelShape chain(BlockState state) {
        Object axis = state.values().get("axis");
        String text = axis == null ? "y" : axis.toString().toLowerCase(Locale.ROOT);
        return switch (text) {
            case "x" -> VoxelShape.box(0, 0.4375, 0.4375, 1, 0.5625, 0.5625);
            case "z" -> VoxelShape.box(0.4375, 0.4375, 0, 0.5625, 0.5625, 1);
            default -> VoxelShape.box(0.4375, 0, 0.4375, 0.5625, 1, 0.5625);
        };
    }

    static VoxelShape rod(BlockState state) {
        Direction facing = direction(state.values(), "facing", Direction.UP);
        return switch (facing) {
            case EAST, WEST -> VoxelShape.box(0, 0.4375, 0.4375, 1, 0.5625, 0.5625);
            case NORTH, SOUTH -> VoxelShape.box(0.4375, 0.4375, 0, 0.5625, 0.5625, 1);
            default -> VoxelShape.box(0.4375, 0, 0.4375, 0.5625, 1, 0.5625);
        };
    }

    static VoxelShape dripstone(BlockState state) {
        String thickness = text(state, "thickness", "tip");
        double inset = switch (thickness) {
            case "base" -> 3.0 / 16.0;
            case "middle" -> 4.0 / 16.0;
            case "frustum" -> 5.0 / 16.0;
            default -> 6.0 / 16.0;
        };
        return VoxelShape.box(inset, 0, inset, 1 - inset, 1, 1 - inset);
    }

    static VoxelShape lantern(BlockState state) {
        boolean hanging = bool(state.values(), "hanging", false);
        VoxelShape.Builder builder = VoxelShape.builder()
                .box(0.3125, 0.25, 0.3125, 0.6875, 0.75, 0.6875)
                .box(0.375, 0.75, 0.375, 0.625, 0.8125, 0.625);
        if (hanging) {
            builder.box(0.4375, 0.8125, 0.4375, 0.5625, 1, 0.5625);
        } else {
            builder.box(0.375, 0, 0.375, 0.625, 0.25, 0.625);
        }
        return builder.build();
    }

    static VoxelShape campfire(BlockState state) {
        return VoxelShape.box(0, 0, 0, 1, 7.0 / 16.0, 1);
    }

    static VoxelShape farmland(BlockState state) {
        return VoxelShape.box(0, 0, 0, 1, 15.0 / 16.0, 1);
    }

    static VoxelShape snowLayer(BlockState state) {
        int layers = Math.max(1, Math.min(8, integer(state.values(), "layers", 1)));
        return VoxelShape.box(0, 0, 0, 1, layers / 8.0, 1);
    }

    public static VoxelShape cactus(BlockState state) {
        return VoxelShape.box(0.0625, 0, 0.0625, 0.9375, 1, 0.9375);
    }

    public static VoxelShape bamboo(BlockState state) {
        return VoxelShape.box(0.1875, 0, 0.1875, 0.8125, 1, 0.8125);
    }

    public static VoxelShape anvil(BlockState state) {
        return VoxelShape.builder()
                .box(0.125, 0, 0.125, 0.875, 0.25, 0.875)
                .box(0.25, 0.25, 0.25, 0.75, 0.625, 0.75)
                .box(0.125, 0.625, 0.125, 0.875, 1, 0.875)
                .build();
    }

    public static VoxelShape chest(BlockState state) {
        return VoxelShape.box(0.0625, 0, 0.0625, 0.9375, 0.875, 0.9375);
    }

    public static VoxelShape cake(BlockState state) {
        return VoxelShape.box(0.0625, 0, 0.0625, 0.9375, 0.5, 0.9375);
    }

    public static VoxelShape composter(BlockState state) {
        return VoxelShape.builder()
                .box(0, 0, 0, 1, 0.125, 1)
                .box(0, 0, 0, 0.125, 1, 1)
                .box(0.875, 0, 0, 1, 1, 1)
                .box(0, 0, 0, 1, 1, 0.125)
                .box(0, 0, 0.875, 1, 1, 1)
                .build();
    }

    public static VoxelShape grindstone(BlockState state) {
        return VoxelShape.box(0.125, 0, 0.375, 0.875, 0.75, 0.625);
    }

    public static VoxelShape torchOutline(BlockState state) {
        return VoxelShape.box(0.4375, 0, 0.4375, 0.5625, 0.625, 0.5625);
    }

    public static VoxelShape icicle(BlockState state) {
        String part = text(state, "part", "base");
        double inset = switch (part) {
            case "tip" -> 0.3;
            case "middle" -> 0.36;
            default -> 0.3;
        };
        return VoxelShape.box(inset, 0, inset, 1 - inset, 1, 1 - inset);
    }

    public static VoxelShape crystal(BlockState state) {
        return VoxelShape.box(0.25, 0, 0.25, 0.75, 0.95, 0.75);
    }

    /** 灵魂沙般的全足迹，碰撞高度为 14/16。 */
    public static VoxelShape soulSand(BlockState state) {
        return VoxelShape.box(0, 0, 0, 1, 14.0 / 16.0, 1);
    }

    /** 粉雪状方块：无实体碰撞，轮廓完整，可瞄准。 */
    public static VoxelShape powderSnow(BlockState state) {
        return VoxelShape.EMPTY;
    }

    /** 蛛网状方块：无碰撞，轮廓小。 */
    public static VoxelShape cobweb(BlockState state) {
        return VoxelShape.EMPTY;
    }

    public static VoxelShape cobwebOutline(BlockState state) {
        return VoxelShape.box(0, 0, 0, 1, 1, 1);
    }

    /** 脚手架顶板；实体可以从下面爬上去。 */
    public static VoxelShape scaffolding(BlockState state) {
        return VoxelShape.box(0, 14.0 / 16.0, 0, 1, 1, 1);
    }

    /** 空心釜壁和底座。 */
    public static VoxelShape cauldron(BlockState state) {
        return VoxelShape.builder()
                .box(0, 0, 0, 1, 0.125, 1)
                .box(0, 0, 0, 0.125, 1, 1)
                .box(0.875, 0, 0, 1, 1, 1)
                .box(0, 0, 0, 1, 1, 0.125)
                .box(0, 0, 0.875, 1, 1, 1)
                .build();
    }

    /** 料斗顶部边缘、漏斗体和喷嘴。 */
    public static VoxelShape hopper(BlockState state) {
        return VoxelShape.builder()
                .box(0, 0.625, 0, 1, 1, 1)
                .box(0.125, 0.25, 0.125, 0.875, 0.625, 0.875)
                .box(0.375, 0, 0.375, 0.625, 0.25, 0.625)
                .build();
    }

    /** 钢轨般的扁平轮廓，无碰撞。 */
    public static VoxelShape rail(BlockState state) {
        return VoxelShape.box(0, 0, 0, 1, 0.0625, 1);
    }

    private static String text(BlockState state, String key, String fallback) {
        Object value = state.values().get(key);
        return value == null ? fallback : value.toString().toLowerCase(Locale.ROOT);
    }

    private static boolean bool(Map<String, Object> values, String key, boolean fallback) {
        Object value = values.get(key);
        return value instanceof Boolean flag ? flag : fallback;
    }

    private static int integer(Map<String, Object> values, String key, int fallback) {
        Object value = values.get(key);
        return value instanceof Number number ? number.intValue() : fallback;
    }

    private static Direction direction(Map<String, Object> values, String key, Direction fallback) {
        Object value = values.get(key);
        if (value instanceof Direction direction) {
            return direction;
        }
        if (value != null) {
            try {
                return Direction.valueOf(value.toString().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private static Axis axis(Map<String, Object> values, String key, Axis fallback) {
        Object value = values.get(key);
        if (value instanceof Axis axis) {
            return axis;
        }
        return fallback;
    }
}
