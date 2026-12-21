package dev.modvoxel.mods.stone;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.mods.kit.ResourceTsv;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 石材模组的严格资源表。 */
final class StoneTables {

    record OreRow(String stoneOre, String deepslateOre, String ensureDrop) {
    }

    record DeepslateFamilyRow(String base, String slab, String stairs, String wall) {
    }

    record StoneFamilyRow(String family, float hardness, ToolClass tool, List<String> members) {
    }

    record GraniteFamilyRow(String base, float hardness, ToolClass tool) {
    }

    record BlackstoneFamilyRow(String base, String slab, String stairs, String wall,
                               float hardness, ToolClass tool) {
    }

    record SandstoneFamilyRow(String prefix, String baseMaterial, float hardness, ToolClass tool) {
    }

    private final List<OreRow> ores;
    private final List<DeepslateFamilyRow> deepslateFamilies;
    private final List<StoneFamilyRow> stoneFamilies;
    private final List<GraniteFamilyRow> graniteFamilies;
    private final List<BlackstoneFamilyRow> blackstoneFamilies;
    private final List<SandstoneFamilyRow> sandstoneFamilies;

    private StoneTables(List<OreRow> ores, List<DeepslateFamilyRow> deepslateFamilies,
                        List<StoneFamilyRow> stoneFamilies, List<GraniteFamilyRow> graniteFamilies,
                        List<BlackstoneFamilyRow> blackstoneFamilies,
                        List<SandstoneFamilyRow> sandstoneFamilies) {
        this.ores = List.copyOf(ores);
        this.deepslateFamilies = List.copyOf(deepslateFamilies);
        this.stoneFamilies = List.copyOf(stoneFamilies);
        this.graniteFamilies = List.copyOf(graniteFamilies);
        this.blackstoneFamilies = List.copyOf(blackstoneFamilies);
        this.sandstoneFamilies = List.copyOf(sandstoneFamilies);
    }

    static StoneTables load(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        return new StoneTables(loadOres(resources), loadDeepslateFamilies(resources),
                loadStoneFamilies(resources), loadGraniteFamilies(resources),
                loadBlackstoneFamilies(resources), loadSandstoneFamilies(resources));
    }

    List<OreRow> ores() {
        return ores;
    }

    List<DeepslateFamilyRow> deepslateFamilies() {
        return deepslateFamilies;
    }

    List<StoneFamilyRow> stoneFamilies() {
        return stoneFamilies;
    }

    List<GraniteFamilyRow> graniteFamilies() {
        return graniteFamilies;
    }

    List<BlackstoneFamilyRow> blackstoneFamilies() {
        return blackstoneFamilies;
    }

    List<SandstoneFamilyRow> sandstoneFamilies() {
        return sandstoneFamilies;
    }

    private static List<StoneFamilyRow> loadStoneFamilies(ResourceManager resources) {
        ResourceLocation location = resource("stone_families.tsv");
        List<StoneFamilyRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 4)) {
            String family = validatePath(location, row, row.column(0));
            float hardness = parseFloat(location, row, row.column(1), "hardness");
            requirePositive(location, row, "hardness", hardness);
            ToolClass tool = parseEnum(location, row, row.column(2), ToolClass.class);
            String membersText = row.column(3);
            if (membersText.isEmpty()) {
                throw invalid(location, row, "members must not be empty");
            }
            String[] parts = membersText.split(",", -1);
            List<String> members = new ArrayList<>(parts.length);
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (String member : parts) {
                String path = validatePath(location, row, member);
                if (!seen.add(path)) {
                    throw invalid(location, row, "duplicate member '" + path + "'");
                }
                members.add(path);
            }
            rows.add(new StoneFamilyRow(family, hardness, tool, List.copyOf(members)));
        }
        return rows;
    }

    private static List<GraniteFamilyRow> loadGraniteFamilies(ResourceManager resources) {
        ResourceLocation location = resource("granite_families.tsv");
        List<GraniteFamilyRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 3)) {
            String base = validatePath(location, row, row.column(0));
            float hardness = parseFloat(location, row, row.column(1), "hardness");
            requirePositive(location, row, "hardness", hardness);
            ToolClass tool = parseEnum(location, row, row.column(2), ToolClass.class);
            rows.add(new GraniteFamilyRow(base, hardness, tool));
        }
        return rows;
    }

    private static List<BlackstoneFamilyRow> loadBlackstoneFamilies(ResourceManager resources) {
        ResourceLocation location = resource("blackstone_families.tsv");
        List<BlackstoneFamilyRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 6)) {
            String base = validatePath(location, row, row.column(0));
            String slab = validatePath(location, row, row.column(1));
            String stairs = validatePath(location, row, row.column(2));
            String wall = validatePath(location, row, row.column(3));
            float hardness = parseFloat(location, row, row.column(4), "hardness");
            requirePositive(location, row, "hardness", hardness);
            ToolClass tool = parseEnum(location, row, row.column(5), ToolClass.class);
            rows.add(new BlackstoneFamilyRow(base, slab, stairs, wall, hardness, tool));
        }
        return rows;
    }

    private static List<SandstoneFamilyRow> loadSandstoneFamilies(ResourceManager resources) {
        ResourceLocation location = resource("sandstone_families.tsv");
        List<SandstoneFamilyRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 4)) {
            String prefix = validatePath(location, row, row.column(0));
            String baseMaterial = validatePath(location, row, row.column(1));
            float hardness = parseFloat(location, row, row.column(2), "hardness");
            requirePositive(location, row, "hardness", hardness);
            ToolClass tool = parseEnum(location, row, row.column(3), ToolClass.class);
            rows.add(new SandstoneFamilyRow(prefix, baseMaterial, hardness, tool));
        }
        return rows;
    }

    private static List<OreRow> loadOres(ResourceManager resources) {
        ResourceLocation location = resource("ores.tsv");
        List<OreRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 3)) {
            String stone = validatePath(location, row, row.column(0));
            String deepslate = validatePath(location, row, row.column(1));
            String drop = row.column(2).equals("-") ? null : validatePath(location, row, row.column(2));
            rows.add(new OreRow(stone, deepslate, drop));
        }
        return rows;
    }

    private static List<DeepslateFamilyRow> loadDeepslateFamilies(ResourceManager resources) {
        ResourceLocation location = resource("deepslate_families.tsv");
        List<DeepslateFamilyRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 4)) {
            rows.add(new DeepslateFamilyRow(
                    validatePath(location, row, row.column(0)),
                    validatePath(location, row, row.column(1)),
                    validatePath(location, row, row.column(2)),
                    validatePath(location, row, row.column(3))));
        }
        return rows;
    }

    private static ResourceLocation resource(String file) {
        return ResourceLocation.of("modvoxel.stone", "data/" + file);
    }

    private static float parseFloat(ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException failure) {
            throw invalid(location, row, "invalid number column '" + column + "': '" + value + "'");
        }
    }

    private static <E extends Enum<E>> E parseEnum(
            ResourceLocation location, ResourceTsv.Row row, String value, Class<E> type) {
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException failure) {
            throw invalid(location, row, "unknown " + type.getSimpleName() + " value '" + value + "'");
        }
    }

    private static void requirePositive(ResourceLocation location, ResourceTsv.Row row,
                                        String column, float value) {
        if (!Float.isFinite(value) || value <= 0.0f) {
            throw invalid(location, row, "column '" + column + "' must be finite and positive, got " + value);
        }
    }

    private static String validatePath(ResourceLocation location, ResourceTsv.Row row, String value) {
        try {
            ResourceLocation.of("modvoxel.stone", value);
        } catch (IllegalArgumentException failure) {
            throw invalid(location, row, "invalid path '" + value + "': " + failure.getMessage());
        }
        return value;
    }

    private static ResourceException invalid(ResourceLocation location, ResourceTsv.Row row, String detail) {
        return ResourceTsv.invalid(location, row.lineNumber(), detail);
    }
}
