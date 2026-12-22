package dev.modvoxel.client.world;

import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.client.world.BlockVisuals.FaceSprites;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static dev.modvoxel.client.world.BlockShapeGeometry.*;

/** 农作物、花卉、树苗、蘑菇、藤本植物、仙人掌和水生植物形状科。 */
final class BlockPlantShapes {
    private BlockPlantShapes() {
    }

    static List<ShapeBox> plantBoxes(
            String path,
            BlockState state,
            Map<String, Object> values,
            FaceSprites sprites) {
        if (path.contains("lily_pad")) {
            return List.of(box(0.0625f, 0, 0.0625f, 0.9375f, 0.0625f, 0.9375f, sprites));
        }
        if (path.contains("cactus")) {
            float height = 0.65f + 0.35f * ageFraction(state);
            return List.of(box(0.125f, 0, 0.125f, 0.875f, height, 0.875f, sprites));
        }
        if (path.contains("sugar_cane") || path.contains("reed")) {
            float height = 0.65f + 0.35f * ageFraction(state);
            return List.of(box(0.375f, 0, 0.375f, 0.625f, height, 0.625f, sprites));
        }
        if (path.contains("bamboo")) {
            List<ShapeBox> boxes = new ArrayList<>(3);
            float height = 0.7f + 0.3f * ageFraction(state);
            boxes.add(box(0.375f, 0, 0.375f, 0.625f, height, 0.625f, sprites));
            Object leaves = values.get("leaves");
            boolean hasLeaves = leaves != null && isConnection(leaves);
            if (hasLeaves) {
                boxes.add(box(0.25f, Math.max(0.2f, height - 0.25f), 0.4375f,
                        0.375f, Math.max(0.3f, height - 0.15f), 0.5625f, sprites));
                boxes.add(box(0.625f, Math.max(0.25f, height - 0.4f), 0.4375f,
                        0.75f, Math.max(0.35f, height - 0.3f), 0.5625f, sprites));
            }
            return boxes;
        }
        if (path.contains("vine")) {
            List<ShapeBox> boxes = new ArrayList<>(4);
            if (isConnection(values.get("north"))) {
                boxes.add(box(0, 0, 0, 1, 1, 0.0625f, sprites));
            }
            if (isConnection(values.get("south"))) {
                boxes.add(box(0, 0, 0.9375f, 1, 1, 1, sprites));
            }
            if (isConnection(values.get("west"))) {
                boxes.add(box(0, 0, 0, 0.0625f, 1, 1, sprites));
            }
            if (isConnection(values.get("east"))) {
                boxes.add(box(0.9375f, 0, 0, 1, 1, 1, sprites));
            }
            if (boxes.isEmpty()) {
                boxes.add(box(0, 0, 0, 1, 1, 0.0625f, sprites));
            }
            return boxes;
        }
        if (path.contains("seagrass") || path.contains("kelp")) {
            float height = 0.45f + 0.55f * ageFraction(state);
            return crossPlant(height, sprites);
        }
        if (path.contains("leaf_litter") || path.contains("petals") || path.contains("lichen")) {
            return List.of(box(0.0625f, 0, 0.0625f, 0.9375f, 0.0625f, 0.9375f, sprites));
        }
        if (path.contains("dry_grass")) {
            return crossPlant(path.contains("tall") ? 0.9f : 0.55f, sprites);
        }
        if (path.contains("eyeblossom") || path.contains("blossom")) {
            return crossPlant(0.6f, sprites);
        }
        if (path.contains("wart")) {
            return crossPlant(0.2f + 0.7f * ageFraction(state), sprites);
        }
        if (path.contains("dripleaf")) {
            return crossPlant(path.contains("big") ? 0.9f : 0.5f, sprites);
        }
        if (path.equals("cocoa")) {
            return List.of(box(0.25f, 0, 0.25f, 0.75f, 0.75f, 0.75f, sprites));
        }
        if (path.contains("mushroom") || path.contains("fungus")) {
            float height = path.contains("red") ? 0.625f : 0.5f;
            return List.of(box(0.3125f, 0, 0.3125f, 0.6875f, height, 0.6875f, sprites));
        }
        if (path.contains("sapling")) {
            return crossPlant(0.55f, sprites);
        }
        if (path.contains("crop") || path.contains("wheat") || path.contains("carrot")
                || path.contains("potato") || path.contains("beetroot") || path.contains("stem")) {
            float height = 0.2f + 0.7f * ageFraction(state);
            return crossPlant(height, sprites);
        }
        Object half = values.get("half");
        String halfText = half == null ? "" : String.valueOf(half).toUpperCase(Locale.ROOT);
        if (halfText.equals("UPPER") || halfText.equals("LOWER")) {
            return crossPlant(0.95f, sprites);
        }
        return crossPlant(0.75f, sprites);
    }

    static List<ShapeBox> crossPlant(float height, FaceSprites sprites) {
        return List.of(
                box(0.45f, 0, 0.08f, 0.55f, height, 0.92f, sprites),
                box(0.08f, 0, 0.45f, 0.92f, height, 0.55f, sprites));
    }

    static float ageFraction(BlockState state) {
        for (String name : new String[] {"age", "stage"}) {
            Object value = state.values().get(name);
            if (!(value instanceof Integer integer)) {
                continue;
            }
            int max = integer;
            var property = state.block().property(name);
            if (property.isPresent()) {
                for (Object candidate : property.get().values()) {
                    if (candidate instanceof Integer number) {
                        max = Math.max(max, number);
                    }
                }
            }
            if (max <= 0) {
                return 0.0f;
            }
            return Math.max(0.0f, Math.min(1.0f, integer / (float) max));
        }
        return 1.0f;
    }

}
