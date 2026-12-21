package dev.modvoxel.client.world;

import dev.modvoxel.api.math.Direction;
import dev.modvoxel.client.world.BlockVisuals.FaceSprites;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static dev.modvoxel.client.world.BlockShapeGeometry.*;

/** 标志、冰柱、水晶、按钮、链条、灯笼、窗格、蜡烛和床形状系列。 */
final class BlockFixtureShapes {
    private BlockFixtureShapes() {
    }

    static List<ShapeBox> signBoxes(
            String path,
            Map<String, Object> values,
            FaceSprites sprites) {
        boolean hanging = hasToken(path, "hanging");
        boolean wall = hasToken(path, "wall") || values.containsKey("attached")
                && values.containsKey("facing") && !values.containsKey("rotation");
        boolean thinZ;
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        Object rotation = values.get("rotation");
        if (rotation instanceof Integer rot) {
            int quarter = (Math.floorMod(rot, 16) + 2) / 4 % 4;
            thinZ = quarter % 2 == 0;
        } else {
            thinZ = facing == Direction.NORTH || facing == Direction.SOUTH;
        }
        if (hanging) {
            List<ShapeBox> boxes = new ArrayList<>(3);
            if (thinZ) {
                boxes.add(box(0.0625f, 0.3125f, 0.4375f, 0.9375f, 0.6875f, 0.5625f, sprites));
                boxes.add(box(0.125f, 0.6875f, 0.4375f, 0.1875f, 1, 0.5625f, sprites));
                boxes.add(box(0.8125f, 0.6875f, 0.4375f, 0.875f, 1, 0.5625f, sprites));
            } else {
                boxes.add(box(0.4375f, 0.3125f, 0.0625f, 0.5625f, 0.6875f, 0.9375f, sprites));
                boxes.add(box(0.4375f, 0.6875f, 0.125f, 0.5625f, 1, 0.1875f, sprites));
                boxes.add(box(0.4375f, 0.6875f, 0.8125f, 0.5625f, 1, 0.875f, sprites));
            }
            return boxes;
        }
        if (wall) {
            return List.of(switch (facing) {
                case NORTH -> box(0.125f, 0.25f, 0, 0.875f, 0.75f, 0.125f, sprites);
                case SOUTH -> box(0.125f, 0.25f, 0.875f, 0.875f, 0.75f, 1, sprites);
                case WEST -> box(0, 0.25f, 0.125f, 0.125f, 0.75f, 0.875f, sprites);
                case EAST -> box(0.875f, 0.25f, 0.125f, 1, 0.75f, 0.875f, sprites);
                default -> box(0.125f, 0.25f, 0, 0.875f, 0.75f, 0.125f, sprites);
            });
        }
        List<ShapeBox> boxes = new ArrayList<>(2);
        boxes.add(box(0.4375f, 0, 0.4375f, 0.5625f, 0.5f, 0.5625f, sprites));
        if (thinZ) {
            boxes.add(box(0.125f, 0.5f, 0.4375f, 0.875f, 0.875f, 0.5625f, sprites));
        } else {
            boxes.add(box(0.4375f, 0.5f, 0.125f, 0.5625f, 0.875f, 0.875f, sprites));
        }
        return boxes;
    }

    static List<ShapeBox> icicleBoxes(Map<String, Object> values, FaceSprites sprites) {
        String part = String.valueOf(values.getOrDefault("part", "BASE")).toUpperCase(Locale.ROOT);
        Direction facing = directionValue(values.get("facing"), Direction.DOWN);
        if (part.equals("TIP")) {
            return List.of(
                    boxAlong(facing, 0.0f, 0.5f, 0.30f, 0.70f, 0.30f, 0.70f, sprites),
                    boxAlong(facing, 0.5f, 1.0f, 0.43f, 0.57f, 0.43f, 0.57f, sprites));
        }
        if (part.equals("MIDDLE")) {
            return List.of(boxAlong(facing, 0.0f, 1.0f, 0.36f, 0.64f, 0.36f, 0.64f, sprites));
        }
        return List.of(boxAlong(facing, 0.0f, 1.0f, 0.30f, 0.70f, 0.30f, 0.70f, sprites));
    }

    static List<ShapeBox> crystalBoxes(Map<String, Object> values, FaceSprites sprites) {
        Direction facing = directionValue(values.get("facing"), Direction.UP);
        return List.of(
                boxAlong(facing, 0.30f, 0.95f, 0.38f, 0.62f, 0.38f, 0.62f, sprites),
                boxAlong(facing, 0.20f, 0.68f, 0.12f, 0.36f, 0.42f, 0.58f, sprites),
                boxAlong(facing, 0.25f, 0.62f, 0.64f, 0.88f, 0.42f, 0.58f, sprites));
    }

    static List<ShapeBox> buttonBoxes(Map<String, Object> values, FaceSprites sprites) {
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        String face = String.valueOf(values.getOrDefault("face",
                values.getOrDefault("attachment", "WALL"))).toUpperCase(Locale.ROOT);
        float thickness = 0.125f;
        if (face.equals("FLOOR")) {
            return List.of(box(0.3125f, 0, 0.375f, 0.6875f, thickness, 0.625f, sprites));
        }
        if (face.equals("CEILING")) {
            return List.of(box(0.3125f, 1.0f - thickness, 0.375f, 0.6875f, 1, 0.625f, sprites));
        }
        return List.of(switch (facing) {
            case NORTH -> box(0.3125f, 0.375f, 0, 0.6875f, 0.625f, thickness, sprites);
            case SOUTH -> box(0.3125f, 0.375f, 1.0f - thickness, 0.6875f, 0.625f, 1, sprites);
            case WEST -> box(0, 0.375f, 0.3125f, thickness, 0.625f, 0.6875f, sprites);
            case EAST -> box(1.0f - thickness, 0.375f, 0.3125f, 1, 0.625f, 0.6875f, sprites);
            default -> box(0.3125f, 0.375f, 0, 0.6875f, 0.625f, thickness, sprites);
        });
    }

    static List<ShapeBox> chainBoxes(Map<String, Object> values, FaceSprites sprites) {
        String axis = String.valueOf(values.getOrDefault("axis", "Y")).toUpperCase(Locale.ROOT);
        return List.of(switch (axis) {
            case "X" -> box(0, 0.4375f, 0.4375f, 1, 0.5625f, 0.5625f, sprites);
            case "Z" -> box(0.4375f, 0.4375f, 0, 0.5625f, 0.5625f, 1, sprites);
            default -> box(0.4375f, 0, 0.4375f, 0.5625f, 1, 0.5625f, sprites);
        });
    }

    static List<ShapeBox> lanternBoxes(Map<String, Object> values, FaceSprites sprites) {
        List<ShapeBox> boxes = new ArrayList<>(3);
        boxes.add(box(0.3125f, 0.25f, 0.3125f, 0.6875f, 0.75f, 0.6875f, sprites));
        boxes.add(box(0.375f, 0.75f, 0.375f, 0.625f, 0.8125f, 0.625f, sprites));
        if (booleanValue(values.get("hanging"), false)) {
            boxes.add(box(0.4375f, 0.8125f, 0.4375f, 0.5625f, 1, 0.5625f, sprites));
        } else {
            boxes.add(box(0.375f, 0, 0.375f, 0.625f, 0.25f, 0.625f, sprites));
        }
        return boxes;
    }

    static List<ShapeBox> paneBoxes(Map<String, Object> values, FaceSprites sprites) {
        boolean north = isConnection(values.get("north"));
        boolean south = isConnection(values.get("south"));
        boolean west = isConnection(values.get("west"));
        boolean east = isConnection(values.get("east"));
        if (!north && !south && !west && !east) {
            return List.of(box(0, 0, 0.4375f, 1, 1, 0.5625f, sprites));
        }
        List<ShapeBox> boxes = new ArrayList<>(2);
        if (north || south) {
            boxes.add(box(0.4375f, 0, 0, 0.5625f, 1, 1, sprites));
        }
        if (east || west || boxes.isEmpty()) {
            boxes.add(box(0, 0, 0.4375f, 1, 1, 0.5625f, sprites));
        }
        return boxes;
    }

    static List<ShapeBox> candleBoxes(Map<String, Object> values, FaceSprites sprites) {
        int count = values.get("candles") instanceof Integer candles
                ? Math.max(1, Math.min(4, candles)) : 1;
        float[][] positions = switch (count) {
            case 2 -> new float[][] {{0.3125f, 0.4375f}, {0.5625f, 0.4375f}};
            case 3 -> new float[][] {{0.3125f, 0.3125f}, {0.5625f, 0.3125f}, {0.4375f, 0.5625f}};
            case 4 -> new float[][] {
                    {0.3125f, 0.3125f}, {0.5625f, 0.3125f},
                    {0.3125f, 0.5625f}, {0.5625f, 0.5625f}};
            default -> new float[][] {{0.4375f, 0.4375f}};
        };
        List<ShapeBox> boxes = new ArrayList<>(count);
        for (float[] position : positions) {
            boxes.add(box(position[0], 0, position[1],
                    position[0] + 0.125f, 0.375f, position[1] + 0.125f, sprites));
        }
        return boxes;
    }

    static List<ShapeBox> bedBoxes(Map<String, Object> values, FaceSprites sprites) {
        Direction facing = directionValue(values.get("facing"), Direction.NORTH);
        String part = String.valueOf(values.getOrDefault("part", "FOOT")).toUpperCase(Locale.ROOT);
        List<ShapeBox> boxes = new ArrayList<>(2);
        boxes.add(box(0, 0, 0, 1, 0.5f, 1, sprites));
        if (part.equals("HEAD")) {
            ShapeBox pillow = switch (facing) {
                case NORTH -> box(0.125f, 0.5f, 0, 0.875f, 0.625f, 0.25f, sprites);
                case SOUTH -> box(0.125f, 0.5f, 0.75f, 0.875f, 0.625f, 1, sprites);
                case WEST -> box(0, 0.5f, 0.125f, 0.25f, 0.625f, 0.875f, sprites);
                case EAST -> box(0.75f, 0.5f, 0.125f, 1, 0.625f, 0.875f, sprites);
                default -> box(0.125f, 0.5f, 0, 0.875f, 0.625f, 0.25f, sprites);
            };
            boxes.add(pillow);
        }
        return boxes;
    }

}
