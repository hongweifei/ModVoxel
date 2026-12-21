package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.CookingMethod;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.mods.kit.ResourceTsv;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 基础模组扩展内容的数据表，全部来自 {@code modvoxel.base:data/expanded/*.tsv}。
 */
final class ExpandedTables {

    record OreRow(
            String stoneOre,
            String deepslateOre,
            String dropItem,
            float stoneHardness,
            float deepslateHardness,
            ToolClass tool) {
    }

    record ItemRow(String path, int fuelTicks, int nutrition, float saturation, int useDurationTicks) {
    }

    record ToolRow(String material, int durability, float pickaxeSpeed, float axeSpeed,
                   float shovelSpeed, float swordSpeed) {
    }

    record ArmorRow(String material,
                    int helmetDurability, int chestplateDurability, int leggingsDurability, int bootsDurability,
                    int helmetPoints, int chestplatePoints, int leggingsPoints, int bootsPoints) {
    }

    record CookingRow(String path, String ingredient, String result, int ticks, CookingMethod method) {
    }

    record BiomeRow(String path, ResourceLocation surface, ResourceLocation subsurface, int depth,
                    double temperature, double humidity, int grassColor, int fogColor,
                    ResourceLocation treeLog, ResourceLocation treeLeaves, double treeDensity) {

        boolean hasTrees() {
            return treeLog != null;
        }
    }

    private final List<OreRow> ores;
    private final List<ItemRow> items;
    private final List<ToolRow> tools;
    private final List<ArmorRow> armor;
    private final List<CookingRow> cooking;
    private final List<BiomeRow> biomes;

    private ExpandedTables(List<OreRow> ores, List<ItemRow> items, List<ToolRow> tools,
                           List<ArmorRow> armor, List<CookingRow> cooking, List<BiomeRow> biomes) {
        this.ores = List.copyOf(ores);
        this.items = List.copyOf(items);
        this.tools = List.copyOf(tools);
        this.armor = List.copyOf(armor);
        this.cooking = List.copyOf(cooking);
        this.biomes = List.copyOf(biomes);
    }

    static ExpandedTables load(ResourceManager resources) {
        Objects.requireNonNull(resources, "resources");
        return new ExpandedTables(
                loadOres(resources),
                loadItems(resources),
                loadTools(resources),
                loadArmor(resources),
                loadCooking(resources),
                loadBiomes(resources));
    }

    List<OreRow> ores() {
        return ores;
    }

    List<ItemRow> items() {
        return items;
    }

    List<ToolRow> tools() {
        return tools;
    }

    List<ArmorRow> armor() {
        return armor;
    }

    List<CookingRow> cooking() {
        return cooking;
    }

    List<BiomeRow> biomes() {
        return biomes;
    }

    private static List<OreRow> loadOres(ResourceManager resources) {
        ResourceLocation location = resource("ores.tsv");
        List<OreRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 6)) {
            String stone = validatePath(location, row, row.column(0));
            String deepslate = validatePath(location, row, row.column(1));
            String drop = validatePath(location, row, row.column(2));
            float stoneHardness = parseFloat(location, row, row.column(3), "stone_hardness");
            float deepslateHardness = parseFloat(location, row, row.column(4), "deepslate_hardness");
            requirePositive(location, row, "stone_hardness", stoneHardness);
            requirePositive(location, row, "deepslate_hardness", deepslateHardness);
            ToolClass tool = parseEnum(location, row, row.column(5), ToolClass.class);
            rows.add(new OreRow(stone, deepslate, drop, stoneHardness, deepslateHardness, tool));
        }
        return rows;
    }

    private static List<ItemRow> loadItems(ResourceManager resources) {
        ResourceLocation location = resource("items.tsv");
        List<ItemRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 5)) {
            String path = validatePath(location, row, row.column(0));
            int fuelTicks = parseInt(location, row, row.column(1), "fuel_ticks");
            int nutrition = parseInt(location, row, row.column(2), "nutrition");
            float saturation = parseFloat(location, row, row.column(3), "saturation");
            int useDurationTicks = parseInt(location, row, row.column(4), "use_duration_ticks");
            requireRange(location, row, "fuel_ticks", fuelTicks, 0, 1_000_000);
            requireRange(location, row, "nutrition", nutrition, 0, 20);
            requireRange(location, row, "saturation", saturation, 0.0, 20.0);
            requireRange(location, row, "use_duration_ticks", useDurationTicks, 0, 72_000);
            if ((nutrition == 0) != (useDurationTicks == 0) || (nutrition == 0) != (saturation == 0.0f)) {
                throw invalid(location, row, "nutrition, saturation and use_duration_ticks must be all zero or all positive");
            }
            rows.add(new ItemRow(path, fuelTicks, nutrition, saturation, useDurationTicks));
        }
        return rows;
    }

    private static List<ToolRow> loadTools(ResourceManager resources) {
        ResourceLocation location = resource("tools.tsv");
        List<ToolRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 6)) {
            String material = validatePath(location, row, row.column(0));
            int durability = parseInt(location, row, row.column(1), "durability");
            requirePositive(location, row, "durability", durability);
            float pickaxe = parseFloat(location, row, row.column(2), "pickaxe_speed");
            float axe = parseFloat(location, row, row.column(3), "axe_speed");
            float shovel = parseFloat(location, row, row.column(4), "shovel_speed");
            float sword = parseFloat(location, row, row.column(5), "sword_speed");
            requirePositive(location, row, "pickaxe_speed", pickaxe);
            requirePositive(location, row, "axe_speed", axe);
            requirePositive(location, row, "shovel_speed", shovel);
            requirePositive(location, row, "sword_speed", sword);
            rows.add(new ToolRow(material, durability, pickaxe, axe, shovel, sword));
        }
        return rows;
    }

    private static List<ArmorRow> loadArmor(ResourceManager resources) {
        ResourceLocation location = resource("armor.tsv");
        List<ArmorRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 9)) {
            String material = validatePath(location, row, row.column(0));
            int helmetDurability = parseInt(location, row, row.column(1), "helmet_durability");
            int chestplateDurability = parseInt(location, row, row.column(2), "chestplate_durability");
            int leggingsDurability = parseInt(location, row, row.column(3), "leggings_durability");
            int bootsDurability = parseInt(location, row, row.column(4), "boots_durability");
            int helmetPoints = parseInt(location, row, row.column(5), "helmet_points");
            int chestplatePoints = parseInt(location, row, row.column(6), "chestplate_points");
            int leggingsPoints = parseInt(location, row, row.column(7), "leggings_points");
            int bootsPoints = parseInt(location, row, row.column(8), "boots_points");
            requirePositive(location, row, "helmet_durability", helmetDurability);
            requirePositive(location, row, "chestplate_durability", chestplateDurability);
            requirePositive(location, row, "leggings_durability", leggingsDurability);
            requirePositive(location, row, "boots_durability", bootsDurability);
            requireRange(location, row, "helmet_points", helmetPoints, 0, 30);
            requireRange(location, row, "chestplate_points", chestplatePoints, 0, 30);
            requireRange(location, row, "leggings_points", leggingsPoints, 0, 30);
            requireRange(location, row, "boots_points", bootsPoints, 0, 30);
            rows.add(new ArmorRow(material, helmetDurability, chestplateDurability, leggingsDurability,
                    bootsDurability, helmetPoints, chestplatePoints, leggingsPoints, bootsPoints));
        }
        return rows;
    }

    private static List<CookingRow> loadCooking(ResourceManager resources) {
        ResourceLocation location = resource("cooking.tsv");
        List<CookingRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 5)) {
            String path = validatePath(location, row, row.column(0));
            String ingredient = validatePath(location, row, row.column(1));
            String result = validatePath(location, row, row.column(2));
            int ticks = parseInt(location, row, row.column(3), "ticks");
            requirePositive(location, row, "ticks", ticks);
            CookingMethod method = parseEnum(location, row, row.column(4), CookingMethod.class);
            rows.add(new CookingRow(path, ingredient, result, ticks, method));
        }
        return rows;
    }

    private static List<BiomeRow> loadBiomes(ResourceManager resources) {
        ResourceLocation location = resource("biomes.tsv");
        List<BiomeRow> rows = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(resources, location, 11)) {
            String path = validatePath(location, row, row.column(0));
            ResourceLocation surface = parseLocation(location, row, row.column(1));
            ResourceLocation subsurface = parseLocation(location, row, row.column(2));
            int depth = parseInt(location, row, row.column(3), "surface_depth");
            double temperature = parseDouble(location, row, row.column(4), "temperature");
            double humidity = parseDouble(location, row, row.column(5), "humidity");
            int grassColor = parseHex(location, row, row.column(6), "grass_color");
            int fogColor = parseHex(location, row, row.column(7), "fog_color");
            String treeLogText = row.column(8);
            String treeLeavesText = row.column(9);
            double treeDensity = parseDouble(location, row, row.column(10), "tree_density");
            boolean noTrees = "-".equals(treeLogText);
            if (noTrees != "-".equals(treeLeavesText)) {
                throw invalid(location, row, "tree columns must both be '-' or both be locations");
            }
            ResourceLocation treeLog = noTrees ? null : parseLocation(location, row, treeLogText);
            ResourceLocation treeLeaves = noTrees ? null : parseLocation(location, row, treeLeavesText);
            requireRange(location, row, "surface_depth", depth, 1, 16);
            requireRange(location, row, "temperature", temperature, -2.0, 2.0);
            requireRange(location, row, "humidity", humidity, 0.0, 1.0);
            requireRange(location, row, "tree_density", treeDensity, 0.0, 1.0);
            rows.add(new BiomeRow(path, surface, subsurface, depth, temperature, humidity,
                    grassColor, fogColor, treeLog, treeLeaves, treeDensity));
        }
        return rows;
    }

    private static ResourceLocation resource(String file) {
        return ResourceLocation.of(BaseMod.NAMESPACE, "data/expanded/" + file);
    }

    private static String validatePath(ResourceLocation location, ResourceTsv.Row row, String value) {
        try {
            ResourceLocation.of(BaseMod.NAMESPACE, value);
        } catch (IllegalArgumentException failure) {
            throw invalid(location, row, "invalid path '" + value + "': " + failure.getMessage());
        }
        return value;
    }

    private static ResourceLocation parseLocation(ResourceLocation location, ResourceTsv.Row row, String value) {
        try {
            return ResourceLocation.parse(value);
        } catch (IllegalArgumentException failure) {
            throw invalid(location, row, "invalid resource location '" + value + "': " + failure.getMessage());
        }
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

    private static int parseHex(ResourceLocation location, ResourceTsv.Row row, String value, String column) {
        if (!value.startsWith("0x") || value.length() != 8) {
            throw invalid(location, row, "column '" + column + "' must be 0xRRGGBB, got '" + value + "'");
        }
        try {
            return Integer.parseInt(value.substring(2), 16);
        } catch (NumberFormatException failure) {
            throw invalid(location, row, "column '" + column + "' must be 0xRRGGBB, got '" + value + "'");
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

    private static void requirePositive(ResourceLocation location, ResourceTsv.Row row, String column, float value) {
        if (!Float.isFinite(value) || value <= 0.0f) {
            throw invalid(location, row, "column '" + column + "' must be finite and positive, got " + value);
        }
    }

    private static void requirePositive(ResourceLocation location, ResourceTsv.Row row, String column, int value) {
        if (value <= 0) {
            throw invalid(location, row, "column '" + column + "' must be positive, got " + value);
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
