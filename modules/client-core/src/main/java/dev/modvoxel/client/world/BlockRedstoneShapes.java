package dev.modvoxel.client.world;

import dev.modvoxel.api.math.Direction;
import dev.modvoxel.client.world.BlockVisuals.FaceSprites;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static dev.modvoxel.client.world.BlockShapeGeometry.*;

/** 红石与自动化方块的多盒几何形状，按状态属性表达连接、方向、开合与活塞伸缩。 */
final class BlockRedstoneShapes {

    private BlockRedstoneShapes() {
    }

    static List<ShapeBox> build(String path, Map<String, Object> values, FaceSprites sprites) {
        return switch (path) {
            case "redstone_wire" -> wireBoxes(values, sprites);
            case "redstone_torch" -> List.of(box(0.4375f, 0.0f, 0.4375f, 0.5625f, 0.625f, 0.5625f, sprites));
            case "redstone_wall_torch" -> wallTorchBoxes(values, sprites);
            case "lever" -> leverBoxes(values, sprites);
            case "repeater", "comparator" -> diodeBoxes(path, values, sprites);
            case "hopper" -> List.of(
                    box(0.0f, 0.625f, 0.0f, 1.0f, 1.0f, 1.0f, sprites),
                    box(0.125f, 0.25f, 0.125f, 0.875f, 0.625f, 0.875f, sprites),
                    box(0.375f, 0.0f, 0.375f, 0.625f, 0.25f, 0.625f, sprites));
            case "piston_head" -> pistonHeadBoxes(values, sprites);
            case "moving_piston" -> List.of();
            case "daylight_detector" -> List.of(box(0.0f, 0.0f, 0.0f, 1.0f, 0.375f, 1.0f, sprites));
            case "tripwire" -> List.of(box(0.0f, 0.0f, 0.0f, 1.0f, 0.0625f, 1.0f, sprites));
            case "tripwire_hook" -> tripwireHookBoxes(values, sprites);
            case "rail", "powered_rail", "detector_rail", "activator_rail" -> railBoxes(values, sprites);
            default -> null;
        };
    }

    private static List<ShapeBox> wireBoxes(Map<String, Object> values, FaceSprites sprites) {
        List<ShapeBox> boxes = new ArrayList<>(5);
        boxes.add(box(0.375f, 0.0f, 0.375f, 0.625f, 0.0625f, 0.625f, sprites));
        if (isConnection(values.get("north"))) {
            boxes.add(box(0.4375f, 0.0f, 0.0f, 0.5625f, 0.0625f, 0.375f, sprites));
        }
        if (isConnection(values.get("east"))) {
            boxes.add(box(0.625f, 0.0f, 0.4375f, 1.0f, 0.0625f, 0.5625f, sprites));
        }
        if (isConnection(values.get("south"))) {
            boxes.add(box(0.4375f, 0.0f, 0.625f, 0.5625f, 0.0625f, 1.0f, sprites));
        }
        if (isConnection(values.get("west"))) {
            boxes.add(box(0.0f, 0.0f, 0.4375f, 0.375f, 0.0625f, 0.5625f, sprites));
        }
        return boxes;
    }

    private static List<ShapeBox> wallTorchBoxes(Map<String, Object> values, FaceSprites sprites) {
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        return List.of(switch (facing) {
            case NORTH -> box(0.375f, 0.25f, 0.0f, 0.625f, 0.75f, 0.375f, sprites);
            case SOUTH -> box(0.375f, 0.25f, 0.625f, 0.625f, 0.75f, 1.0f, sprites);
            case WEST -> box(0.0f, 0.25f, 0.375f, 0.375f, 0.75f, 0.625f, sprites);
            case EAST -> box(0.625f, 0.25f, 0.375f, 1.0f, 0.75f, 0.625f, sprites);
            default -> box(0.4375f, 0.0f, 0.4375f, 0.5625f, 0.625f, 0.5625f, sprites);
        });
    }

    private static List<ShapeBox> leverBoxes(Map<String, Object> values, FaceSprites sprites) {
        String face = String.valueOf(values.getOrDefault("face", "floor")).toLowerCase(Locale.ROOT);
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        boolean powered = booleanValue(values.get("powered"), false);
        List<ShapeBox> boxes = new ArrayList<>(2);
        if (face.equals("ceiling")) {
            boxes.add(box(0.25f, 0.8125f, 0.25f, 0.75f, 1.0f, 0.75f, sprites));
            boxes.add(box(0.4375f, powered ? 0.5f : 0.625f, 0.4375f, 0.5625f, 0.8125f, 0.5625f, sprites));
        } else if (face.equals("wall")) {
            boxes.addAll(wallTorchBoxes(values, sprites));
            boxes.add(box(0.4375f, 0.375f, 0.4375f, 0.5625f, powered ? 0.5f : 0.375f, 0.625f, sprites));
        } else {
            boxes.add(box(0.25f, 0.0f, 0.25f, 0.75f, 0.1875f, 0.75f, sprites));
            boxes.add(box(0.4375f, 0.1875f, 0.4375f, 0.5625f, powered ? 0.5f : 0.375f, 0.5625f, sprites));
        }
        return boxes;
    }

    private static List<ShapeBox> diodeBoxes(String path, Map<String, Object> values, FaceSprites sprites) {
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        List<ShapeBox> boxes = new ArrayList<>(4);
        boxes.add(box(0.0f, 0.0f, 0.0f, 1.0f, 0.125f, 1.0f, sprites));
        boxes.add(boxAlong(facing, 0.18f, 0.32f, 0.125f, 0.375f, 0.30f, 0.70f, sprites));
        boxes.add(boxAlong(facing, 0.68f, 0.82f, 0.125f, 0.375f, 0.30f, 0.70f, sprites));
        if ("comparator".equals(path)) {
            boxes.add(boxAlong(facing, 0.42f, 0.58f, 0.125f, 0.3125f, 0.30f, 0.70f, sprites));
            if ("subtract".equals(String.valueOf(values.getOrDefault("mode", "compare")).toLowerCase(Locale.ROOT))) {
                boxes.add(boxAlong(facing, 0.42f, 0.58f, 0.125f, 0.3125f, 0.10f, 0.30f, sprites));
            }
        } else if (values.get("delay") instanceof Integer delay) {
            float offset = 0.42f + Math.max(0, Math.min(3, delay - 1)) * 0.06f;
            boxes.add(boxAlong(facing, offset, offset + 0.12f, 0.125f, 0.3125f, 0.30f, 0.70f, sprites));
        }
        return boxes;
    }

    private static List<ShapeBox> pistonHeadBoxes(Map<String, Object> values, FaceSprites sprites) {
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        boolean sticky = "sticky".equals(String.valueOf(values.getOrDefault("type", "normal"))
                .toLowerCase(Locale.ROOT));
        List<ShapeBox> boxes = new ArrayList<>(2);
        boxes.add(boxAlong(facing, 0.75f, 1.0f, 0.0f, 1.0f, 0.0f, 1.0f, sprites));
        boxes.add(boxAlong(facing, 0.0f, 0.75f, sticky ? 0.25f : 0.375f, sticky ? 0.75f : 0.625f,
                sticky ? 0.25f : 0.375f, sticky ? 0.75f : 0.625f, sprites));
        return boxes;
    }

    private static List<ShapeBox> tripwireHookBoxes(Map<String, Object> values, FaceSprites sprites) {
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        return List.of(switch (facing) {
            case NORTH -> box(0.375f, 0.375f, 0.625f, 0.625f, 0.625f, 1.0f, sprites);
            case SOUTH -> box(0.375f, 0.375f, 0.0f, 0.625f, 0.625f, 0.375f, sprites);
            case WEST -> box(0.625f, 0.375f, 0.375f, 1.0f, 0.625f, 0.625f, sprites);
            case EAST -> box(0.0f, 0.375f, 0.375f, 0.375f, 0.625f, 0.625f, sprites);
            default -> box(0.375f, 0.375f, 0.375f, 0.625f, 0.625f, 0.625f, sprites);
        });
    }

    private static List<ShapeBox> railBoxes(Map<String, Object> values, FaceSprites sprites) {
        String shape = String.valueOf(values.getOrDefault("shape", "north_south")).toLowerCase(Locale.ROOT);
        boolean alongX = shape.contains("east_west");
        boolean ascending = shape.startsWith("ascending_");
        if (alongX) {
            return List.of(
                    box(0.0f, 0.0f, 0.4375f, 1.0f, 0.125f, 0.5625f, sprites),
                    box(0.0f, ascending ? 0.125f : 0.0f, 0.3125f, ascending ? 0.5f : 1.0f, 0.1875f, 0.6875f, sprites));
        }
        return List.of(
                box(0.4375f, 0.0f, 0.0f, 0.5625f, 0.125f, 1.0f, sprites),
                box(0.3125f, ascending ? 0.125f : 0.0f, 0.0f, 0.6875f, 0.1875f, ascending ? 0.5f : 1.0f, sprites));
    }

    private static boolean isConnection(Object value) {
        return booleanValue(value, false);
    }
}
