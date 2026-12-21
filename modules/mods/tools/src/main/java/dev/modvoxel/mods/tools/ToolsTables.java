package dev.modvoxel.mods.tools;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.mods.kit.ResourceTsv;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 工具模组的严格资源表。 */
final class ToolsTables {

    record ItemRow(String path, int nutrition, float saturation, int useDurationTicks) {
    }

    record ToolSetRow(String material, int durability, float pickaxeSpeed, float axeSpeed,
                      float shovelSpeed, float hoeSpeed, float swordSpeed, String ingredient) {
    }

    record ArmorSetRow(String material, int helmetDurability, int chestDurability,
                       int legsDurability, int bootsDurability, int helmetPoints,
                       int chestPoints, int legsPoints, int bootsPoints, double toughness,
                       String ingredient) {
    }

    record FlowerRow(String flower, String dye) {
    }

    record CookingRow(String path, String ingredient, String result, int ticks) {
    }

    private final List<ItemRow> items;
    private final List<ToolSetRow> toolSets;
    private final List<ArmorSetRow> armorSets;
    private final List<FlowerRow> flowers;
    private final List<CookingRow> cooking;

    private ToolsTables(List<ItemRow> items, List<ToolSetRow> toolSets,
                        List<ArmorSetRow> armorSets, List<FlowerRow> flowers,
                        List<CookingRow> cooking) {
        this.items = List.copyOf(items);
        this.toolSets = List.copyOf(toolSets);
        this.armorSets = List.copyOf(armorSets);
        this.flowers = List.copyOf(flowers);
        this.cooking = List.copyOf(cooking);
    }

    static ToolsTables load(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        return new ToolsTables(loadItems(resources), loadToolSets(resources),
                loadArmorSets(resources), loadFlowers(resources), loadCooking(resources));
    }

    List<ItemRow> items() {
        return items;
    }

    List<ToolSetRow> toolSets() {
        return toolSets;
    }

    List<ArmorSetRow> armorSets() {
        return armorSets;
    }

    List<FlowerRow> flowers() {
        return flowers;
    }

    List<CookingRow> cooking() {
        return cooking;
    }

    private static List<CookingRow> loadCooking(ResourceManager resources) {
        ResourceLocation location = resource("cooking.tsv");
        List<CookingRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 4)) {
            String path = validatePath(location, row, row.column(0));
            String ingredient = validatePath(location, row, row.column(1));
            String result = validatePath(location, row, row.column(2));
            int ticks = parseInt(location, row, row.column(3), "ticks");
            if (ticks < 1 || ticks > 72_000) {
                throw invalid(location, row, "ticks must be in [1, 72000]");
            }
            rows.add(new CookingRow(path, ingredient, result, ticks));
        }
        return rows;
    }

    private static List<ItemRow> loadItems(ResourceManager resources) {
        ResourceLocation location = resource("items.tsv");
        List<ItemRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 4)) {
            String path = validatePath(location, row, row.column(0));
            int nutrition = parseInt(location, row, row.column(1), "nutrition");
            float saturation = parseFloat(location, row, row.column(2), "saturation");
            int useDuration = parseInt(location, row, row.column(3), "use_duration_ticks");
            requireRange(location, row, "nutrition", nutrition, 0, 20);
            requireRange(location, row, "saturation", saturation, 0.0, 20.0);
            requireRange(location, row, "use_duration_ticks", useDuration, 0, 72_000);
            if ((nutrition == 0) != (useDuration == 0) || (nutrition == 0) != (saturation == 0.0f)) {
                throw invalid(location, row, "food columns must be all zero or all positive");
            }
            rows.add(new ItemRow(path, nutrition, saturation, useDuration));
        }
        return rows;
    }

    private static List<ToolSetRow> loadToolSets(ResourceManager resources) {
        ResourceLocation location = resource("tool_sets.tsv");
        List<ToolSetRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 8)) {
            String material = validatePath(location, row, row.column(0));
            int durability = parseInt(location, row, row.column(1), "durability");
            requirePositive(location, row, "durability", durability);
            float pickaxe = parseFloat(location, row, row.column(2), "pickaxe_speed");
            float axe = parseFloat(location, row, row.column(3), "axe_speed");
            float shovel = parseFloat(location, row, row.column(4), "shovel_speed");
            float hoe = parseFloat(location, row, row.column(5), "hoe_speed");
            float sword = parseFloat(location, row, row.column(6), "sword_speed");
            requirePositive(location, row, "pickaxe_speed", pickaxe);
            requirePositive(location, row, "axe_speed", axe);
            requirePositive(location, row, "shovel_speed", shovel);
            requirePositive(location, row, "hoe_speed", hoe);
            requirePositive(location, row, "sword_speed", sword);
            String ingredient = validatePath(location, row, row.column(7));
            rows.add(new ToolSetRow(material, durability, pickaxe, axe, shovel, hoe, sword, ingredient));
        }
        return rows;
    }

    private static List<ArmorSetRow> loadArmorSets(ResourceManager resources) {
        ResourceLocation location = resource("armor_sets.tsv");
        List<ArmorSetRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 11)) {
            String material = validatePath(location, row, row.column(0));
            int helmetDur = parseInt(location, row, row.column(1), "helmet_durability");
            int chestDur = parseInt(location, row, row.column(2), "chest_durability");
            int legsDur = parseInt(location, row, row.column(3), "legs_durability");
            int bootsDur = parseInt(location, row, row.column(4), "boots_durability");
            int helmetPts = parseInt(location, row, row.column(5), "helmet_points");
            int chestPts = parseInt(location, row, row.column(6), "chest_points");
            int legsPts = parseInt(location, row, row.column(7), "legs_points");
            int bootsPts = parseInt(location, row, row.column(8), "boots_points");
            double toughness = parseDouble(location, row, row.column(9), "toughness");
            String ingredient = validatePath(location, row, row.column(10));
            requirePositive(location, row, "helmet_durability", helmetDur);
            requirePositive(location, row, "chest_durability", chestDur);
            requirePositive(location, row, "legs_durability", legsDur);
            requirePositive(location, row, "boots_durability", bootsDur);
            requireRange(location, row, "helmet_points", helmetPts, 0, 30);
            requireRange(location, row, "chest_points", chestPts, 0, 30);
            requireRange(location, row, "legs_points", legsPts, 0, 30);
            requireRange(location, row, "boots_points", bootsPts, 0, 30);
            requireRange(location, row, "toughness", toughness, 0.0, 20.0);
            rows.add(new ArmorSetRow(material, helmetDur, chestDur, legsDur, bootsDur,
                    helmetPts, chestPts, legsPts, bootsPts, toughness, ingredient));
        }
        return rows;
    }

    private static List<FlowerRow> loadFlowers(ResourceManager resources) {
        ResourceLocation location = resource("flowers.tsv");
        List<FlowerRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 2)) {
            rows.add(new FlowerRow(validatePath(location, row, row.column(0)),
                    validatePath(location, row, row.column(1))));
        }
        return rows;
    }

    private static ResourceLocation resource(String file) {
        return ResourceLocation.of("modvoxel.tools", "data/" + file);
    }

    private static String validatePath(ResourceLocation location, ResourceTsv.Row row, String value) {
        try {
            ResourceLocation.of("modvoxel.tools", value);
        } catch (IllegalArgumentException failure) {
            throw invalid(location, row, "invalid path '" + value + "': " + failure.getMessage());
        }
        return value;
    }

    private static int parseInt(ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException failure) {
            throw invalid(location, row, "invalid integer column '" + column + "': '" + value + "'");
        }
    }

    private static float parseFloat(ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException failure) {
            throw invalid(location, row, "invalid number column '" + column + "': '" + value + "'");
        }
    }

    private static double parseDouble(ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException failure) {
            throw invalid(location, row, "invalid number column '" + column + "': '" + value + "'");
        }
    }

    private static void requirePositive(ResourceLocation location, ResourceTsv.Row row, String column, int value) {
        if (value <= 0) {
            throw invalid(location, row, "column '" + column + "' must be positive, got " + value);
        }
    }

    private static void requirePositive(ResourceLocation location, ResourceTsv.Row row, String column, float value) {
        if (!Float.isFinite(value) || value <= 0.0f) {
            throw invalid(location, row, "column '" + column + "' must be finite and positive, got " + value);
        }
    }

    private static void requireRange(ResourceLocation location, ResourceTsv.Row row, String column,
                                     double value, double min, double max) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw invalid(location, row, "column '" + column + "' must be finite and in ["
                    + min + ", " + max + "], got " + value);
        }
    }

    private static ResourceException invalid(ResourceLocation location, ResourceTsv.Row row, String detail) {
        return ResourceTsv.invalid(location, row.lineNumber(), detail);
    }
}
