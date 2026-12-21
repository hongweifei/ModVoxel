package dev.modvoxel.mods.base;

import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Direction;

import java.util.Map;

/** 基础红石与自动化方块的属性驱动物理形状和轮廓形状。 */
final class BaseRedstoneShapes {

    private static final VoxelShape TORCH_OUTLINE = VoxelShape.builder()
            .box(0.4375, 0.0, 0.4375, 0.5625, 0.625, 0.5625)
            .build();
    private static final VoxelShape WIRE_OUTLINE = VoxelShape.builder()
            .box(0.375, 0.0, 0.375, 0.625, 0.0625, 0.625)
            .build();
    private static final VoxelShape PLATE_OUTLINE = VoxelShape.box(0.0, 0.0, 0.0, 1.0, 0.125, 1.0);
    private static final VoxelShape PRESSURE_PLATE = VoxelShape.box(0.0625, 0.0, 0.0625, 0.9375, 0.0625, 0.9375);
    private static final VoxelShape HOPPER = VoxelShape.builder()
            .box(0.0, 0.625, 0.0, 1.0, 1.0, 1.0)
            .box(0.125, 0.25, 0.125, 0.875, 0.625, 0.875)
            .box(0.375, 0.0, 0.375, 0.625, 0.25, 0.625)
            .build();
    private static final VoxelShape RAIL = VoxelShape.builder()
            .box(0.0, 0.0, 0.4375, 1.0, 0.125, 0.5625)
            .box(0.4375, 0.0, 0.0, 0.5625, 0.125, 1.0)
            .build();
    private static final VoxelShape TRIPWIRE = VoxelShape.box(0.0, 0.0, 0.0, 1.0, 0.0625, 1.0);
    private static final VoxelShape DAYLIGHT_DETECTOR = VoxelShape.box(0.0, 0.0, 0.0, 1.0, 0.375, 1.0);
    private static final VoxelShape TRIPWIRE_HOOK = VoxelShape.builder()
            .box(0.375, 0.375, 0.375, 0.625, 0.625, 0.625)
            .build();

    private BaseRedstoneShapes() {
    }

    static VoxelShape wire(BlockState state) {
        Map<String, Object> values = state.values();
        VoxelShape.Builder builder = VoxelShape.builder().box(0.375, 0.0, 0.375, 0.625, 0.0625, 0.625);
        if (Boolean.TRUE.equals(values.get("north"))) {
            builder.box(0.4375, 0.0, 0.0, 0.5625, 0.0625, 0.375);
        }
        if (Boolean.TRUE.equals(values.get("east"))) {
            builder.box(0.625, 0.0, 0.4375, 1.0, 0.0625, 0.5625);
        }
        if (Boolean.TRUE.equals(values.get("south"))) {
            builder.box(0.4375, 0.0, 0.625, 0.5625, 0.0625, 1.0);
        }
        if (Boolean.TRUE.equals(values.get("west"))) {
            builder.box(0.0, 0.0, 0.4375, 0.375, 0.0625, 0.5625);
        }
        return builder.build();
    }

    static VoxelShape wireOutline(BlockState state) {
        return wire(state);
    }

    static VoxelShape torchOutline(BlockState state) {
        return TORCH_OUTLINE;
    }

    static VoxelShape wallTorchOutline(BlockState state) {
        Direction facing = direction(state, "facing", Direction.NORTH);
        return switch (facing) {
            // facing 指向墙壁附着方向，火把从该侧向格内伸出。
            case NORTH -> VoxelShape.box(0.375, 0.25, 0.0, 0.625, 0.75, 0.375);
            case SOUTH -> VoxelShape.box(0.375, 0.25, 0.625, 0.625, 0.75, 1.0);
            case WEST -> VoxelShape.box(0.0, 0.25, 0.375, 0.375, 0.75, 0.625);
            case EAST -> VoxelShape.box(0.625, 0.25, 0.375, 1.0, 0.75, 0.625);
            default -> TORCH_OUTLINE;
        };
    }

    static VoxelShape leverOutline(BlockState state) {
        String face = text(state, "face", "floor");
        Direction facing = direction(state, "facing", Direction.NORTH);
        VoxelShape.Builder builder = VoxelShape.builder();
        if (face.equals("ceiling")) {
            builder.box(0.25, 0.8125, 0.25, 0.75, 1.0, 0.75);
        } else if (face.equals("wall")) {
            builder.union(wallTorchOutline(state));
        } else {
            builder.box(0.25, 0.0, 0.25, 0.75, 0.1875, 0.75);
        }
        if (Boolean.TRUE.equals(state.values().get("powered"))) {
            builder.box(0.4375, 0.1875, 0.4375, 0.5625, 0.5, 0.5625);
        } else {
            builder.box(0.4375, 0.1875, 0.4375, 0.5625, 0.375, 0.5625);
        }
        return builder.build();
    }

    static VoxelShape plate(BlockState state) {
        return PLATE_OUTLINE;
    }

    static VoxelShape pressurePlate(BlockState state) {
        return PRESSURE_PLATE;
    }

    static VoxelShape hopper(BlockState state) {
        return HOPPER;
    }

    static VoxelShape pistonHead(BlockState state) {
        Direction facing = direction(state, "facing", Direction.NORTH);
        boolean sticky = "sticky".equals(text(state, "type", "normal"));
        VoxelShape plate = orientedBox(facing, 0.75, 1.0, 0.0, 1.0, 0.0, 1.0);
        VoxelShape rod = orientedBox(facing, 0.0, 0.75, sticky ? 0.25 : 0.375, sticky ? 0.75 : 0.625,
                sticky ? 0.25 : 0.375, sticky ? 0.75 : 0.625);
        return VoxelShape.of(unionBoxes(plate, rod));
    }

    static VoxelShape pistonHeadOutline(BlockState state) {
        return pistonHead(state);
    }

    static VoxelShape rail(BlockState state) {
        String shape = text(state, "shape", "north_south");
        if (shape.contains("east_west")) {
            return VoxelShape.box(0.0, 0.0, 0.4375, 1.0, 0.125, 0.5625);
        }
        if (shape.contains("north_south")) {
            return VoxelShape.box(0.4375, 0.0, 0.0, 0.5625, 0.125, 1.0);
        }
        return RAIL;
    }

    static VoxelShape tripwire(BlockState state) {
        return TRIPWIRE;
    }

    static VoxelShape daylightDetector(BlockState state) {
        return DAYLIGHT_DETECTOR;
    }

    static VoxelShape tripwireHook(BlockState state) {
        Direction facing = direction(state, "facing", Direction.NORTH);
        return switch (facing) {
            case NORTH -> VoxelShape.box(0.375, 0.375, 0.625, 0.625, 0.625, 1.0);
            case SOUTH -> VoxelShape.box(0.375, 0.375, 0.0, 0.625, 0.625, 0.375);
            case WEST -> VoxelShape.box(0.625, 0.375, 0.375, 1.0, 0.625, 0.625);
            case EAST -> VoxelShape.box(0.0, 0.375, 0.375, 0.375, 0.625, 0.625);
            default -> TRIPWIRE_HOOK;
        };
    }

    static VoxelShape button(BlockState state) {
        Direction facing = direction(state, "facing", Direction.NORTH);
        return switch (facing) {
            case NORTH -> VoxelShape.box(0.3125, 0.375, 0.0, 0.6875, 0.625, 0.125);
            case SOUTH -> VoxelShape.box(0.3125, 0.375, 0.875, 0.6875, 0.625, 1.0);
            case WEST -> VoxelShape.box(0.0, 0.375, 0.3125, 0.125, 0.625, 0.6875);
            case EAST -> VoxelShape.box(0.875, 0.375, 0.3125, 1.0, 0.625, 0.6875);
            case UP -> VoxelShape.box(0.3125, 0.0, 0.375, 0.6875, 0.125, 0.625);
            case DOWN -> VoxelShape.box(0.3125, 0.875, 0.375, 0.6875, 1.0, 0.625);
        };
    }

    private static VoxelShape orientedBox(
            Direction facing, double t0, double t1,
            double a0, double a1, double b0, double b1) {
        double f0 = Math.min(t0, t1);
        double f1 = Math.max(t0, t1);
        return switch (facing) {
            case DOWN -> VoxelShape.box(a0, 1.0 - f1, b0, a1, 1.0 - f0, b1);
            case UP -> VoxelShape.box(a0, f0, b0, a1, f1, b1);
            case EAST -> VoxelShape.box(f0, a0, b0, f1, a1, b1);
            case WEST -> VoxelShape.box(1.0 - f1, a0, b0, 1.0 - f0, a1, b1);
            case SOUTH -> VoxelShape.box(a0, b0, f0, a1, b1, f1);
            case NORTH -> VoxelShape.box(a0, b0, 1.0 - f1, a1, b1, 1.0 - f0);
        };
    }

    private static VoxelShape.Box[] unionBoxes(VoxelShape first, VoxelShape second) {
        VoxelShape.Box[] a = first.boxes();
        VoxelShape.Box[] b = second.boxes();
        VoxelShape.Box[] result = new VoxelShape.Box[a.length + b.length];
        System.arraycopy(a, 0, result, 0, a.length);
        System.arraycopy(b, 0, result, a.length, b.length);
        return result;
    }

    private static String text(BlockState state, String name, String fallback) {
        Object value = state.values().get(name);
        return value == null ? fallback : String.valueOf(value).toLowerCase(java.util.Locale.ROOT);
    }

    private static Direction direction(BlockState state, String name, Direction fallback) {
        Object value = state.values().get(name);
        if (value instanceof Direction direction) {
            return direction;
        }
        if (value != null) {
            try {
                return Direction.valueOf(String.valueOf(value).toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return fallback;
            }
        }
        return fallback;
    }
}
