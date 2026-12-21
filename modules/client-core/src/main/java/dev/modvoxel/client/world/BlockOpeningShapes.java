package dev.modvoxel.client.world;

import dev.modvoxel.api.math.Direction;
import dev.modvoxel.client.world.BlockVisuals.FaceSprites;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static dev.modvoxel.client.world.BlockShapeGeometry.*;

/** 门、活板门、大门、楼梯、墙壁和栅栏形状的家庭。 */
final class BlockOpeningShapes {
    private BlockOpeningShapes() {
    }

    static boolean isDoor(String path, Map<String, Object> values) {
        if (hasToken(path, "trapdoor") || path.contains("trapdoor")) {
            return false;
        }
        if (hasToken(path, "door")) {
            return true;
        }
        Object half = values.get("half");
        String text = half == null ? "" : String.valueOf(half).toUpperCase(Locale.ROOT);
        return (text.equals("UPPER") || text.equals("LOWER")) && values.containsKey("facing");
    }

    static boolean isTrapdoor(String path, Map<String, Object> values) {
        if (path.contains("trapdoor")) {
            return true;
        }
        Object half = values.get("half");
        String text = half == null ? "" : String.valueOf(half).toUpperCase(Locale.ROOT);
        return (text.equals("TOP") || text.equals("BOTTOM"))
                && values.containsKey("open") && values.containsKey("facing");
    }

    static boolean isFenceGate(String path, Map<String, Object> values) {
        return hasToken(path, "gate") || path.contains("fence_gate")
                || (values.containsKey("in_wall") && values.containsKey("open")
                && values.containsKey("facing"));
    }

    static boolean isStairs(String path, Map<String, Object> values) {
        if (hasToken(path, "stairs")) {
            return true;
        }
        if (!values.containsKey("facing")) {
            return false;
        }
        if (values.containsKey("top")) {
            return true;
        }
        Object half = values.get("half");
        if (half == null) {
            return false;
        }
        String text = String.valueOf(half).toUpperCase(Locale.ROOT);
        return text.equals("TOP") || text.equals("BOTTOM");
    }

    static boolean isWall(String path, Map<String, Object> values) {
        if (values.containsKey("up") && !isPlantPath(path)) {
            return true;
        }
        return hasToken(path, "wall") && hasHorizontalConnections(values);
    }

    static boolean isFence(String path, Map<String, Object> values) {
        if (hasToken(path, "fence")) {
            return true;
        }
        return hasHorizontalConnections(values)
                && !values.containsKey("up")
                && !hasToken(path, "pane")
                && !hasToken(path, "bars")
                && !hasToken(path, "vine");
    }

    static boolean hasHorizontalConnections(Map<String, Object> values) {
        return values.containsKey("north") || values.containsKey("south")
                || values.containsKey("east") || values.containsKey("west");
    }

    static List<ShapeBox> doorBoxes(Map<String, Object> values, FaceSprites sprites) {
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        boolean open = booleanValue(values.get("open"), false);
        boolean rightHinge = "RIGHT".equalsIgnoreCase(String.valueOf(values.get("hinge")));
        float thickness = 0.1875f;
        List<ShapeBox> boxes = new ArrayList<>(2);
        ShapeBox panel;
        ShapeBox handle;
        boolean verticalFacing = facing == Direction.NORTH || facing == Direction.SOUTH;
        if (!open) {
            panel = switch (facing) {
                case NORTH -> box(0, 0, 0, 1, 1, thickness, sprites);
                case SOUTH -> box(0, 0, 1.0f - thickness, 1, 1, 1, sprites);
                case WEST -> box(0, 0, 0, thickness, 1, 1, sprites);
                case EAST -> box(1.0f - thickness, 0, 0, 1, 1, 1, sprites);
                default -> box(0, 0, 0, 1, 1, thickness, sprites);
            };
            if (verticalFacing) {
                float handleX = rightHinge ? 0.0625f : 0.8125f;
                float z0 = facing == Direction.NORTH ? thickness : 1.0f - thickness - 0.0625f;
                handle = box(handleX, 0.40625f, z0, handleX + 0.125f, 0.53125f, z0 + 0.0625f, sprites);
            } else {
                float handleZ = rightHinge ? 0.0625f : 0.8125f;
                float x0 = facing == Direction.WEST ? thickness : 1.0f - thickness - 0.0625f;
                handle = box(x0, 0.40625f, handleZ, x0 + 0.0625f, 0.53125f, handleZ + 0.125f, sprites);
            }
        } else {
            if (verticalFacing) {
                float x0 = rightHinge ? 1.0f - thickness : 0.0f;
                panel = box(x0, 0, 0, x0 + thickness, 1, 1, sprites);
                float handleX = rightHinge ? 1.0f - thickness - 0.0625f : thickness;
                handle = box(handleX, 0.40625f, 0.8125f, handleX + 0.0625f, 0.53125f, 0.9375f, sprites);
            } else {
                float z0 = rightHinge ? 1.0f - thickness : 0.0f;
                panel = box(0, 0, z0, 1, 1, z0 + thickness, sprites);
                float handleZ = rightHinge ? 1.0f - thickness - 0.0625f : thickness;
                handle = box(0.8125f, 0.40625f, handleZ, 0.9375f, 0.53125f, handleZ + 0.0625f, sprites);
            }
        }
        boxes.add(panel);
        boxes.add(handle);
        return boxes;
    }

    static List<ShapeBox> trapdoorBoxes(Map<String, Object> values, FaceSprites sprites) {
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        boolean open = booleanValue(values.get("open"), false);
        Object half = values.get("half");
        String halfText = half == null ? "BOTTOM" : String.valueOf(half).toUpperCase(Locale.ROOT);
        float thickness = 0.1875f;
        if (!open) {
            if (halfText.equals("TOP")) {
                return List.of(box(0, 1.0f - thickness, 0, 1, 1, 1, sprites));
            }
            return List.of(box(0, 0, 0, 1, thickness, 1, sprites));
        }
        return List.of(switch (facing) {
            case NORTH -> box(0, 0, 0, 1, 1, thickness, sprites);
            case SOUTH -> box(0, 0, 1.0f - thickness, 1, 1, 1, sprites);
            case WEST -> box(0, 0, 0, thickness, 1, 1, sprites);
            case EAST -> box(1.0f - thickness, 0, 0, 1, 1, 1, sprites);
            default -> box(0, 0, 0, 1, 1, thickness, sprites);
        });
    }

    static List<ShapeBox> fenceGateBoxes(Map<String, Object> values, FaceSprites sprites) {
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        boolean open = booleanValue(values.get("open"), false);
        boolean inWall = booleanValue(values.get("in_wall"), false);
        boolean alongX = (facing == Direction.NORTH || facing == Direction.SOUTH) != open;
        float height = inWall ? 0.875f : 1.0f;
        List<ShapeBox> boxes = new ArrayList<>(4);
        if (alongX) {
            boxes.add(box(0, 0, 0.375f, 0.1875f, height, 0.625f, sprites));
            boxes.add(box(0.8125f, 0, 0.375f, 1, height, 0.625f, sprites));
            boxes.add(box(0.1875f, 0.3125f, 0.4375f, 0.8125f, 0.4375f, 0.5625f, sprites));
            boxes.add(box(0.1875f, 0.6875f, 0.4375f, 0.8125f, 0.8125f, 0.5625f, sprites));
        } else {
            boxes.add(box(0.375f, 0, 0, 0.625f, height, 0.1875f, sprites));
            boxes.add(box(0.375f, 0, 0.8125f, 0.625f, height, 1, sprites));
            boxes.add(box(0.4375f, 0.3125f, 0.1875f, 0.5625f, 0.4375f, 0.8125f, sprites));
            boxes.add(box(0.4375f, 0.6875f, 0.1875f, 0.5625f, 0.8125f, 0.8125f, sprites));
        }
        return boxes;
    }

    static List<ShapeBox> stairBoxes(Map<String, Object> values, FaceSprites sprites) {
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        boolean top = booleanValue(values.get("top"), false)
                || "TOP".equalsIgnoreCase(String.valueOf(values.getOrDefault("half", "")));
        float lowMin = top ? 0.5f : 0.0f;
        float lowMax = top ? 1.0f : 0.5f;
        float highMin = top ? 0.0f : 0.5f;
        float highMax = top ? 0.5f : 1.0f;
        List<ShapeBox> boxes = new ArrayList<>(2);
        boxes.add(box(0, lowMin, 0, 1, lowMax, 1, sprites));
        if (facing == Direction.EAST) {
            boxes.add(box(0.5f, highMin, 0, 1, highMax, 1, sprites));
        } else if (facing == Direction.WEST) {
            boxes.add(box(0, highMin, 0, 0.5f, highMax, 1, sprites));
        } else if (facing == Direction.SOUTH) {
            boxes.add(box(0, highMin, 0.5f, 1, highMax, 1, sprites));
        } else {
            boxes.add(box(0, highMin, 0, 1, highMax, 0.5f, sprites));
        }
        return boxes;
    }

    static List<ShapeBox> wallBoxes(Map<String, Object> values, FaceSprites sprites) {
        boolean up = booleanValue(values.get("up"), true);
        float height = up ? 1.0f : 0.8125f;
        List<ShapeBox> boxes = new ArrayList<>(5);
        boxes.add(box(0.3125f, 0, 0.3125f, 0.6875f, height, 0.6875f, sprites));
        if (isConnection(values.get("north"))) {
            boxes.add(box(0.375f, 0, 0, 0.625f, height, 0.3125f, sprites));
        }
        if (isConnection(values.get("south"))) {
            boxes.add(box(0.375f, 0, 0.6875f, 0.625f, height, 1, sprites));
        }
        if (isConnection(values.get("west"))) {
            boxes.add(box(0, 0, 0.375f, 0.3125f, height, 0.625f, sprites));
        }
        if (isConnection(values.get("east"))) {
            boxes.add(box(0.6875f, 0, 0.375f, 1, height, 0.625f, sprites));
        }
        return boxes;
    }

    static List<ShapeBox> fenceBoxes(Map<String, Object> values, FaceSprites sprites) {
        List<ShapeBox> boxes = new ArrayList<>(5);
        boxes.add(box(0.375f, 0, 0.375f, 0.625f, 1, 0.625f, sprites));
        if (isConnection(values.get("north"))) {
            boxes.add(box(0.4375f, 0.3125f, 0, 0.5625f, 0.8125f, 0.375f, sprites));
        }
        if (isConnection(values.get("south"))) {
            boxes.add(box(0.4375f, 0.3125f, 0.625f, 0.5625f, 0.8125f, 1, sprites));
        }
        if (isConnection(values.get("west"))) {
            boxes.add(box(0, 0.3125f, 0.4375f, 0.375f, 0.8125f, 0.5625f, sprites));
        }
        if (isConnection(values.get("east"))) {
            boxes.add(box(0.625f, 0.3125f, 0.4375f, 1, 0.8125f, 0.5625f, sprites));
        }
        return boxes;
    }

}
