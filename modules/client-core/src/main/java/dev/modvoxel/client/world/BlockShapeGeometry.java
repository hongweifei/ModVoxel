package dev.modvoxel.client.world;

import dev.modvoxel.api.math.Direction;
import dev.modvoxel.client.world.BlockVisuals.BlockBox;
import dev.modvoxel.client.world.BlockVisuals.FaceSprites;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;

import java.util.Locale;

/** 共享方块形状谓词和盒子几何帮助器。 */
final class BlockShapeGeometry {
    private BlockShapeGeometry() {
    }

    static boolean isPlantPath(String path) {
        return path.contains("sapling") || path.contains("flower") || path.contains("tulip")
                || path.contains("poppy") || path.contains("dandelion") || path.contains("orchid")
                || path.contains("allium") || path.contains("bluet") || path.contains("daisy")
                || path.contains("cornflower") || path.contains("rose") || path.contains("peony")
                || path.contains("lilac") || path.contains("sunflower") || path.contains("pitcher")
                || path.contains("torchflower") || path.contains("azalea") || path.contains("crop")
                || path.contains("wheat") || path.contains("carrot") || path.contains("potato")
                || path.contains("beetroot") || path.contains("stem") || path.contains("sprout")
                || path.contains("fern") || path.contains("bush") || path.contains("mushroom")
                || path.contains("fungus") || path.contains("roots") || path.contains("lily_pad")
                || path.contains("seagrass") || path.contains("kelp") || path.contains("vine")
                || path.contains("cactus") || path.contains("sugar_cane") || path.contains("reed")
                || path.contains("bamboo") || path.contains("tall_grass") || path.contains("short_grass")
                || path.contains("dry_grass") || path.contains("leaf_litter")
                || path.contains("petals") || path.contains("eyeblossom")
                || path.contains("blossom") || path.contains("wart")
                || path.contains("dripleaf") || path.contains("shrub")
                || path.contains("lichen") || path.equals("cocoa")
                || path.contains("moss");
    }

    static boolean isIciclePart(Object value) {
        if (value == null) {
            return false;
        }
        String text = String.valueOf(value).toUpperCase(Locale.ROOT);
        return text.equals("BASE") || text.equals("MIDDLE") || text.equals("TIP");
    }

    static boolean hasToken(String path, String token) {
        if (path.equals(token)) {
            return true;
        }
        return path.startsWith(token + "_") || path.endsWith("_" + token)
                || path.contains("_" + token + "_");
    }

    static boolean isConnection(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        String text = String.valueOf(value).toUpperCase(Locale.ROOT);
        return !(text.equals("NONE") || text.equals("FALSE") || text.equals("OFF"));
    }

    static boolean booleanValue(Object value, boolean fallback) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        return fallback;
    }

    static Direction directionValue(Object value, Direction fallback) {
        if (value instanceof Direction direction) {
            return direction;
        }
        if (value != null) {
            try {
                return Direction.valueOf(String.valueOf(value).toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    static ShapeBox box(
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ,
            FaceSprites sprites) {
        return new ShapeBox(new BlockBox(minX, minY, minZ, maxX, maxY, maxZ), sprites);
    }

    /**
     * 沿着 {@code facing} 构建一个盒子。{@code t} 从与面向方向相反的单元边界处的 0 到面向方向的边界处的 1；{@code a}/{@code b} 是其余两个轴上的横截面范围。
     */
    static ShapeBox boxAlong(
            Direction facing,
            float t0, float t1,
            float a0, float a1,
            float b0, float b1,
            FaceSprites sprites) {
        float f0 = Math.min(t0, t1);
        float f1 = Math.max(t0, t1);
        return switch (facing) {
            case DOWN -> box(a0, 1.0f - f1, b0, a1, 1.0f - f0, b1, sprites);
            case UP -> box(a0, f0, b0, a1, f1, b1, sprites);
            case EAST -> box(f0, a0, b0, f1, a1, b1, sprites);
            case WEST -> box(1.0f - f1, a0, b0, 1.0f - f0, a1, b1, sprites);
            case SOUTH -> box(a0, b0, f0, a1, b1, f1, sprites);
            case NORTH -> box(a0, b0, 1.0f - f1, a1, b1, 1.0f - f0, sprites);
        };
    }
}
