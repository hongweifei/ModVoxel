package dev.modvoxel.mods.worldgen;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.mods.kit.ContentCatalog;
import dev.modvoxel.mods.kit.ResourceTsv;

import java.util.ArrayList;
import java.util.List;

/**
 * 官方路径主世界生物群系定义，包括由主世界内容系列驱动的表面、地下层、气候值、颜色和树种。
 *
 * <p>群系参数来自 {@code modvoxel.worldgen:data/biomes.tsv}，按文件顺序注册。</p>
 */
final class OverworldBiomes {

    private record BiomeRow(String path, String surface, String subsurface, int depth,
                            double temperature, double humidity, int grassColor, int fogColor,
                            String trunk, String leaves, double treeDensity) {

        boolean hasTrees() {
            return trunk != null;
        }
    }

    private OverworldBiomes() {
    }

    static void register(ContentCatalog catalog) {
        var registries = catalog.context().registries();
        ResourceLocation resource = ResourceLocation.of(catalog.namespace(), "data/biomes.tsv");
        for (BiomeRow row : loadBiomes(catalog, resource, registries)) {
            registerBiome(catalog, registries, row);
        }
    }

    private static List<BiomeRow> loadBiomes(ContentCatalog catalog, ResourceLocation resource,
                                             dev.modvoxel.api.registry.RegistryAccess registries) {
        List<BiomeRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(catalog.context().resources(), resource, 11)) {
            String path = validatePath(catalog, resource, row, row.column(0));
            String surface = validatePath(catalog, resource, row, row.column(1));
            String subsurface = validatePath(catalog, resource, row, row.column(2));
            int depth = parseInt(resource, row, row.column(3), "surface_depth");
            double temperature = parseDouble(resource, row, row.column(4), "temperature");
            double humidity = parseDouble(resource, row, row.column(5), "humidity");
            int grass = parseHex(resource, row, row.column(6), "grass_color");
            int fog = parseHex(resource, row, row.column(7), "fog_color");
            String trunkText = row.column(8);
            String leavesText = row.column(9);
            double density = parseDouble(resource, row, row.column(10), "tree_density");
            boolean noTrees = "-".equals(trunkText);
            if (noTrees != "-".equals(leavesText)) {
                throw invalid(resource, row, "tree columns must both be '-' or both be paths");
            }
            String trunk = noTrees ? null : validatePath(catalog, resource, row, trunkText);
            String leaves = noTrees ? null : validatePath(catalog, resource, row, leavesText);
            requireRange(resource, row, "surface_depth", depth, 1, 16);
            requireRange(resource, row, "temperature", temperature, -2.0, 2.0);
            requireRange(resource, row, "humidity", humidity, 0.0, 1.0);
            requireRange(resource, row, "tree_density", density, 0.0, 1.0);
            rows.add(new BiomeRow(path, surface, subsurface, depth, temperature, humidity,
                    grass, fog, trunk, leaves, density));
        }
        return List.copyOf(rows);
    }

    private static void registerBiome(ContentCatalog catalog,
                                      dev.modvoxel.api.registry.RegistryAccess registries,
                                      BiomeRow row) {
        ResourceLocation id = catalog.id(row.path());
        if (registries.registry(Registries.BIOME).contains(id)) {
            return;
        }
        if (!registries.registry(Registries.BLOCK).contains(catalog.id(row.surface()))
                || !registries.registry(Registries.BLOCK).contains(catalog.id(row.subsurface()))) {
            return;
        }
        BiomeSettings.Builder builder = BiomeSettings.builder()
                .surfaceBlock(catalog.id(row.surface()))
                .subsurfaceBlock(catalog.id(row.subsurface()))
                .surfaceDepth(row.depth())
                .temperature(row.temperature())
                .humidity(row.humidity())
                .grassColor(row.grassColor())
                .fogColor(row.fogColor());
        if (row.hasTrees()
                && registries.registry(Registries.BLOCK).contains(catalog.id(row.trunk()))
                && registries.registry(Registries.BLOCK).contains(catalog.id(row.leaves()))) {
            builder.trees(catalog.id(row.trunk()), catalog.id(row.leaves()), row.treeDensity());
        }
        registries.register(Registries.BIOME, id, new Biome(builder.build()));
    }

    private static String validatePath(ContentCatalog catalog, ResourceLocation resource,
                                       ResourceTsv.Row row, String value) {
        try {
            ResourceLocation.of(catalog.namespace(), value);
        } catch (IllegalArgumentException failure) {
            throw invalid(resource, row, "invalid path '" + value + "': " + failure.getMessage());
        }
        return value;
    }

    private static int parseInt(ResourceLocation resource, ResourceTsv.Row row, String value, String column) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException failure) {
            throw invalid(resource, row, "invalid integer column '" + column + "': '" + value + "'");
        }
    }

    private static double parseDouble(ResourceLocation resource, ResourceTsv.Row row, String value, String column) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException failure) {
            throw invalid(resource, row, "invalid number column '" + column + "': '" + value + "'");
        }
    }

    private static int parseHex(ResourceLocation resource, ResourceTsv.Row row, String value, String column) {
        if (!value.startsWith("0x") || value.length() != 8) {
            throw invalid(resource, row, "column '" + column + "' must be 0xRRGGBB, got '" + value + "'");
        }
        try {
            return Integer.parseInt(value.substring(2), 16);
        } catch (NumberFormatException failure) {
            throw invalid(resource, row, "column '" + column + "' must be 0xRRGGBB, got '" + value + "'");
        }
    }

    private static void requireRange(ResourceLocation resource, ResourceTsv.Row row, String column,
                                     double value, double min, double max) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw invalid(resource, row, "column '" + column + "' must be finite and in ["
                    + min + ", " + max + "], got " + value);
        }
    }

    private static ResourceException invalid(ResourceLocation resource, ResourceTsv.Row row, String detail) {
        return ResourceTsv.invalid(resource, row.lineNumber(), detail);
    }
}
