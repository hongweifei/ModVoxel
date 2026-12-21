package dev.modvoxel.mods.kit;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.resource.ClasspathResourceManager;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.HashSet;

/**
 * 从 {@code modvoxel.kit:data/shapes.tsv} 严格加载的声明式命名方块形状表。
 *
 * <p>每行描述一个盒体，列为 {@code key、shape、box、min_x、min_y、min_z、max_x、max_y、max_z}，
 * 坐标为方块单位 {@code [0, 1]}。同一形状的盒体必须连续出现且序号从 0 递增；形状名、盒体尺寸
 * 和坐标范围全部校验，重复形状组、重复键、非法或越界坐标会快速失败。加载结果不可变并按名称缓存，
 * 供 {@link BaseBlockShapes} 的纯声明式命名形状热路径直接返回。</p>
 */
final class ShapeTable {

    static final ResourceLocation RESOURCE = ResourceLocation.of("modvoxel.kit", "data/shapes.tsv");

    private final Map<String, VoxelShape> shapes;

    private ShapeTable(Map<String, VoxelShape> shapes) {
        this.shapes = Map.copyOf(shapes);
    }

    static ShapeTable loadBundled() {
        try (ResourceManager resources = new ClasspathResourceManager(
                "modvoxel-kit-resources", ShapeTable.class.getClassLoader())) {
            return load(resources);
        }
    }

    static ShapeTable load(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        List<ResourceTsv.Row> rows = ResourceTsv.load(resources, RESOURCE, 9);
        if (rows.isEmpty()) {
            throw new ResourceException(RESOURCE, "shape-validation", "Shape table must not be empty");
        }
        Map<String, VoxelShape.Builder> builders = new LinkedHashMap<>();
        Set<String> completedShapes = new HashSet<>();
        String currentShape = null;
        int expectedBox = 0;
        for (ResourceTsv.Row row : rows) {
            String shapeName = row.column(1);
            if (!shapeName.matches("[a-z][a-z0-9_]*")) {
                throw ResourceTsv.invalid(RESOURCE, row.lineNumber(),
                        "shape name must match [a-z][a-z0-9_]*, got '" + shapeName + "'");
            }
            int boxIndex = parseInt(row, row.column(2), "box");
            if (boxIndex < 0) {
                throw ResourceTsv.invalid(RESOURCE, row.lineNumber(), "box index must be non-negative");
            }
            String expectedKey = shapeName + "." + boxIndex;
            if (!row.key().equals(expectedKey)) {
                throw ResourceTsv.invalid(RESOURCE, row.lineNumber(),
                        "key must be '" + expectedKey + "', got '" + row.key() + "'");
            }
            if (currentShape == null || !currentShape.equals(shapeName)) {
                if (completedShapes.contains(shapeName)) {
                    throw ResourceTsv.invalid(RESOURCE, row.lineNumber(),
                            "shape '" + shapeName + "' boxes must be contiguous");
                }
                if (currentShape != null) {
                    completedShapes.add(currentShape);
                }
                if (boxIndex != 0) {
                    throw ResourceTsv.invalid(RESOURCE, row.lineNumber(),
                            "first box of shape '" + shapeName + "' must have index 0");
                }
                currentShape = shapeName;
                expectedBox = 0;
                builders.put(shapeName, VoxelShape.builder());
            }
            if (boxIndex != expectedBox) {
                throw ResourceTsv.invalid(RESOURCE, row.lineNumber(),
                        "expected box index " + expectedBox + " for shape '" + shapeName + "', got " + boxIndex);
            }
            double minX = parseCoordinate(row, row.column(3), "min_x");
            double minY = parseCoordinate(row, row.column(4), "min_y");
            double minZ = parseCoordinate(row, row.column(5), "min_z");
            double maxX = parseCoordinate(row, row.column(6), "max_x");
            double maxY = parseCoordinate(row, row.column(7), "max_y");
            double maxZ = parseCoordinate(row, row.column(8), "max_z");
            VoxelShape.Box box;
            try {
                box = new VoxelShape.Box(minX, minY, minZ, maxX, maxY, maxZ);
            } catch (IllegalArgumentException failure) {
                throw ResourceTsv.invalid(RESOURCE, row.lineNumber(), failure.getMessage());
            }
            builders.get(shapeName).box(box.minX(), box.minY(), box.minZ(),
                    box.maxX(), box.maxY(), box.maxZ());
            expectedBox++;
        }
        Map<String, VoxelShape> loaded = new LinkedHashMap<>();
        for (Map.Entry<String, VoxelShape.Builder> entry : builders.entrySet()) {
            loaded.put(entry.getKey(), entry.getValue().build());
        }
        return new ShapeTable(loaded);
    }

    VoxelShape shape(String name) {
        VoxelShape shape = shapes.get(name);
        if (shape == null) {
            throw new IllegalArgumentException("Unknown declarative shape '" + name + "'");
        }
        return shape;
    }

    boolean contains(String name) {
        return shapes.containsKey(name);
    }

    int size() {
        return shapes.size();
    }

    private static int parseInt(ResourceTsv.Row row, String value, String column) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException failure) {
            throw ResourceTsv.invalid(RESOURCE, row.lineNumber(),
                    "invalid integer column '" + column + "': '" + value + "'");
        }
    }

    private static double parseCoordinate(ResourceTsv.Row row, String value, String column) {
        double coordinate;
        try {
            coordinate = Double.parseDouble(value);
        } catch (NumberFormatException failure) {
            throw ResourceTsv.invalid(RESOURCE, row.lineNumber(),
                    "invalid coordinate column '" + column + "': '" + value + "'");
        }
        if (!Double.isFinite(coordinate) || coordinate < 0.0 || coordinate > 1.0) {
            throw ResourceTsv.invalid(RESOURCE, row.lineNumber(),
                    "column '" + column + "' must be finite and in [0, 1], got " + value);
        }
        return coordinate;
    }

}
