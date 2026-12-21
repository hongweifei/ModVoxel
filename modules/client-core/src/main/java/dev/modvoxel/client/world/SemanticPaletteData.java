package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.resource.ResourceCondition;
import dev.modvoxel.client.resource.StrictJson;
import dev.modvoxel.client.world.SemanticTilePalette.Family;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static dev.modvoxel.client.world.SemanticTileMath.hashColor;
import static dev.modvoxel.client.world.SemanticTileMath.mix;
import static dev.modvoxel.client.world.SemanticTileMath.seedOf;
import static dev.modvoxel.client.world.SemanticTileMath.shade;
import static dev.modvoxel.client.world.SemanticTileMath.tokens;

/**
 * 语义图集材质族、分类规则和颜色调色板的只读资源快照。
 *
 * <p>一次性加载 {@code modvoxel:world/palettes/semantic.json} 并校验所有枚举族、分类规则、颜色表
 * 和谓词；程序化绘制、图案和确定性哈希由 {@code Semantic*} 画家保留。</p>
 */
final class SemanticPaletteData {

    static final String RESOURCE = "modvoxel:world/palettes/semantic.json";

    private static final Set<String> CLASSIFICATION_PREDICATES =
            Set.of("dyePresent", "isCropPath", "isMetal", "hasWoodToken");
    private static final SemanticPaletteData INSTANCE = load();

    private enum BaseMode {
        FIXED,
        WOOD,
        DYE,
        COPPER,
        METAL,
        HASH
    }

    private record TokenColor(String token, int color) {
    }

    private record TokenGroup(List<String> tokens, int color) {
    }

    private record LeafPalette(String token, int[] colors) {
    }

    private record Copper(
            List<String> oxidizedTokens,
            int oxidizedColor,
            String weatheredToken,
            int weatheredColor,
            String exposedToken,
            int exposedColor,
            int defaultColor,
            String waxedToken,
            int waxColor,
            float waxAmount) {
    }

    private record Wood(
            List<TokenColor> tokenColors,
            int fallbackDark,
            int fallbackLight,
            float variation,
            List<String> woodTokens) {
    }

    private record Metal(
            List<String> tokens,
            List<TokenGroup> tokenColors,
            int fallbackDark,
            int fallbackLight) {
    }

    private record OreBaseRule(ResourceCondition condition, Family family) {
    }

    private record Ore(
            List<OreBaseRule> baseRules,
            Family defaultBase,
            List<TokenGroup> fleckRules,
            int defaultFleck) {
    }

    private record BaseColor(BaseMode mode, int color, long seedXor) {
    }

    private record ClassificationRule(Family family, ResourceCondition condition) {
    }

    private record Crop(List<String> tokens, List<String> pathContains) {
    }

    private final List<LeafPalette> leafPalettes;
    private final int[] defaultLeafPalette;
    private final int dyeFallback;
    private final Crop crop;
    private final List<TokenColor> dyes;
    private final Copper copper;
    private final Wood wood;
    private final Metal metal;
    private final Ore ore;
    private final Map<Family, BaseColor> baseColors;
    private final List<ClassificationRule> classification;

    private SemanticPaletteData(
            List<LeafPalette> leafPalettes,
            int[] defaultLeafPalette,
            int dyeFallback,
            Crop crop,
            List<TokenColor> dyes,
            Copper copper,
            Wood wood,
            Metal metal,
            Ore ore,
            Map<Family, BaseColor> baseColors,
            List<ClassificationRule> classification) {
        this.leafPalettes = List.copyOf(leafPalettes);
        this.defaultLeafPalette = defaultLeafPalette;
        this.dyeFallback = dyeFallback;
        this.crop = crop;
        this.dyes = List.copyOf(dyes);
        this.copper = copper;
        this.wood = wood;
        this.metal = metal;
        this.ore = ore;
        this.baseColors = Map.copyOf(baseColors);
        this.classification = List.copyOf(classification);
    }

    static SemanticPaletteData get() {
        return INSTANCE;
    }

    int baseMaterialColor(Family family, ResourceLocation id, long seed) {
        BaseColor spec = baseColors.get(family);
        if (spec == null) {
            throw new IllegalStateException("Missing semantic base colour for family " + family);
        }
        return switch (spec.mode()) {
            case FIXED -> spec.color();
            case WOOD -> woodColor(id, seed ^ spec.seedXor());
            case DYE -> dyeColor(id.path());
            case COPPER -> copperColor(id);
            case METAL -> metalColor(id, seed);
            case HASH -> hashColor(seedOf("block/" + id));
        };
    }

    Family classify(ResourceLocation id) {
        String path = id.path().toLowerCase(Locale.ROOT);
        Set<String> pathTokens = tokens(path);
        for (ClassificationRule rule : classification) {
            if (rule.condition() == null
                    || rule.condition().matches(path, pathTokens, name -> switch (name) {
                        case "dyePresent" -> dyeColorOrNull(path) != null;
                        case "isCropPath" -> isCropPath(path, pathTokens);
                        case "isMetal" -> isMetal(id);
                        case "hasWoodToken" -> hasWoodToken(path);
                        default -> throw new IllegalStateException(
                                "Unsupported semantic classification predicate '" + name + "'");
                    })) {
                return rule.family();
            }
        }
        throw new IllegalStateException("Semantic classification rules must end in a fallback family");
    }

    boolean isCropPath(String path, Set<String> pathTokens) {
        for (String token : crop.tokens()) {
            if (pathTokens.contains(token)) {
                return true;
            }
        }
        for (String fragment : crop.pathContains()) {
            if (path.contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    boolean hasWoodToken(String path) {
        for (String word : wood.woodTokens()) {
            if (hasPathWord(path, word)) {
                return true;
            }
        }
        return false;
    }

    boolean hasPathWord(String path, String word) {
        if (path.equals(word)) {
            return true;
        }
        return path.startsWith(word + "_") || path.endsWith("_" + word)
                || path.contains("_" + word + "_");
    }

    Integer dyeColorOrNull(String path) {
        for (TokenColor entry : dyes) {
            if (hasPathWord(path, entry.token())) {
                return entry.color();
            }
        }
        return null;
    }

    int dyeColor(String path) {
        Integer value = dyeColorOrNull(path);
        return value == null ? dyeFallback : value;
    }

    int copperColor(ResourceLocation id) {
        String path = id.path().toLowerCase(Locale.ROOT);
        int base;
        boolean oxidized = false;
        for (String token : copper.oxidizedTokens()) {
            if (hasPathWord(path, token)) {
                oxidized = true;
                break;
            }
        }
        if (oxidized) {
            base = copper.oxidizedColor();
        } else if (hasPathWord(path, copper.weatheredToken())) {
            base = copper.weatheredColor();
        } else if (hasPathWord(path, copper.exposedToken())) {
            base = copper.exposedColor();
        } else {
            base = copper.defaultColor();
        }
        if (hasPathWord(path, copper.waxedToken())) {
            base = mix(base, copper.waxColor(), copper.waxAmount());
        }
        return base;
    }

    int[] leafPalette(ResourceLocation id) {
        String path = id.path().toLowerCase(Locale.ROOT);
        for (LeafPalette palette : leafPalettes) {
            if (hasPathWord(path, palette.token())) {
                return palette.colors().clone();
            }
        }
        return defaultLeafPalette.clone();
    }

    boolean isMetal(ResourceLocation id) {
        Set<String> idTokens = tokens(id.path());
        for (String token : metal.tokens()) {
            if (idTokens.contains(token)) {
                return true;
            }
        }
        return false;
    }

    int metalColor(ResourceLocation id, long seed) {
        Set<String> idTokens = tokens(id.path());
        for (TokenGroup rule : metal.tokenColors()) {
            for (String token : rule.tokens()) {
                if (idTokens.contains(token)) {
                    return rule.color();
                }
            }
        }
        return mix(metal.fallbackDark(), metal.fallbackLight(), (seed & 0xFF) / 255.0f);
    }

    Family oreBase(ResourceLocation id) {
        Set<String> idTokens = tokens(id.path());
        for (OreBaseRule rule : ore.baseRules()) {
            if (rule.condition().matches(id.path(), idTokens, name -> false)) {
                return rule.family();
            }
        }
        return ore.defaultBase();
    }

    int oreFleckColor(ResourceLocation id) {
        Set<String> idTokens = tokens(id.path());
        for (TokenGroup rule : ore.fleckRules()) {
            for (String token : rule.tokens()) {
                if (idTokens.contains(token)) {
                    return rule.color();
                }
            }
        }
        return ore.defaultFleck();
    }

    int woodColor(long seed) {
        return mix(wood.fallbackDark(), wood.fallbackLight(), (seed & 0xFF) / 255.0f);
    }

    int woodColor(ResourceLocation id, long seed) {
        String path = id.path().toLowerCase(Locale.ROOT);
        int base = -1;
        for (TokenColor entry : wood.tokenColors()) {
            if (hasPathWord(path, entry.token())) {
                base = entry.color();
                break;
            }
        }
        if (base < 0) {
            return mix(wood.fallbackDark(), wood.fallbackLight(), (seed & 0xFF) / 255.0f);
        }
        float variation = (((seed >>> 8) & 0xFF) / 255.0f - 0.5f) * wood.variation();
        return variation >= 0.0f ? mix(base, 0xFFFFFF, variation) : shade(base, 1.0f + variation);
    }

    private static SemanticPaletteData load() {
        StrictJson.JsonValue root = StrictJson.load(RESOURCE);
        root.requireOnly(
                "leafPalettes", "dyeFallback", "crop", "dyes", "copper", "wood", "metal", "ore",
                "baseColors", "classification");

        StrictJson.JsonValue leavesValue = root.field("leafPalettes");
        leavesValue.requireOnly("rules", "default");
        List<LeafPalette> leafPalettes = new ArrayList<>();
        for (StrictJson.JsonValue entry : leavesValue.field("rules").array()) {
            entry.requireOnly("token", "colors");
            leafPalettes.add(new LeafPalette(nonEmpty(entry.field("token")), parseThreeColors(entry.field("colors"))));
        }
        int[] defaultLeafPalette = parseThreeColors(leavesValue.field("default"));
        int dyeFallback = root.field("dyeFallback").color();

        StrictJson.JsonValue cropValue = root.field("crop");
        cropValue.requireOnly("tokens", "pathContains");
        Crop crop = new Crop(
                parseStringArray(cropValue.field("tokens")),
                parseStringArray(cropValue.field("pathContains")));

        List<TokenColor> dyes = parseTokenColors(root.field("dyes"));
        Copper copper = parseCopper(root.field("copper"));
        Wood wood = parseWood(root.field("wood"));
        Metal metal = parseMetal(root.field("metal"));
        Ore ore = parseOre(root.field("ore"));
        Map<Family, BaseColor> baseColors = parseBaseColors(root.field("baseColors"));
        List<ClassificationRule> classification = parseClassification(root.field("classification"));

        return new SemanticPaletteData(
                leafPalettes, defaultLeafPalette, dyeFallback, crop, dyes, copper, wood, metal,
                ore, baseColors, classification);
    }

    private static List<TokenColor> parseTokenColors(StrictJson.JsonValue arrayValue) {
        List<TokenColor> result = new ArrayList<>();
        for (StrictJson.JsonValue entry : arrayValue.array()) {
            entry.requireOnly("token", "color");
            result.add(new TokenColor(nonEmpty(entry.field("token")), entry.field("color").color()));
        }
        if (result.isEmpty()) {
            throw new IllegalStateException(arrayValue.path() + ": palette table must not be empty");
        }
        return result;
    }

    private static List<TokenGroup> parseTokenGroups(StrictJson.JsonValue arrayValue) {
        List<TokenGroup> result = new ArrayList<>();
        for (StrictJson.JsonValue entry : arrayValue.array()) {
            entry.requireOnly("tokens", "color");
            result.add(new TokenGroup(parseStringArray(entry.field("tokens")), entry.field("color").color()));
        }
        return result;
    }

    private static int[] parseThreeColors(StrictJson.JsonValue arrayValue) {
        List<StrictJson.JsonValue> items = arrayValue.array();
        if (items.size() != 3) {
            throw new IllegalStateException(arrayValue.path() + ": expected exactly 3 colours");
        }
        return new int[] {items.get(0).color(), items.get(1).color(), items.get(2).color()};
    }

    private static List<String> parseStringArray(StrictJson.JsonValue arrayValue) {
        List<String> result = new ArrayList<>();
        for (StrictJson.JsonValue item : arrayValue.array()) {
            result.add(nonEmpty(item));
        }
        if (result.isEmpty()) {
            throw new IllegalStateException(arrayValue.path() + ": array must not be empty");
        }
        return List.copyOf(result);
    }

    private static Copper parseCopper(StrictJson.JsonValue value) {
        value.requireOnly(
                "oxidizedTokens", "oxidizedColor", "weatheredToken", "weatheredColor",
                "exposedToken", "exposedColor", "defaultColor", "waxedToken", "waxColor",
                "waxAmount");
        return new Copper(
                parseStringArray(value.field("oxidizedTokens")),
                value.field("oxidizedColor").color(),
                nonEmpty(value.field("weatheredToken")),
                value.field("weatheredColor").color(),
                nonEmpty(value.field("exposedToken")),
                value.field("exposedColor").color(),
                value.field("defaultColor").color(),
                nonEmpty(value.field("waxedToken")),
                value.field("waxColor").color(),
                unit(value.field("waxAmount").decimal(), value.path() + ".waxAmount"));
    }

    private static Wood parseWood(StrictJson.JsonValue value) {
        value.requireOnly("tokenColors", "fallbackDark", "fallbackLight", "variation", "woodTokens");
        float variation = value.field("variation").decimal();
        if (!Float.isFinite(variation) || variation < 0.0f) {
            throw new IllegalStateException(value.path() + ".variation: must be finite and non-negative");
        }
        return new Wood(
                parseTokenColors(value.field("tokenColors")),
                value.field("fallbackDark").color(),
                value.field("fallbackLight").color(),
                variation,
                parseStringArray(value.field("woodTokens")));
    }

    private static Metal parseMetal(StrictJson.JsonValue value) {
        value.requireOnly("tokens", "tokenColors", "fallbackDark", "fallbackLight");
        return new Metal(
                parseStringArray(value.field("tokens")),
                parseTokenGroups(value.field("tokenColors")),
                value.field("fallbackDark").color(),
                value.field("fallbackLight").color());
    }

    private static Ore parseOre(StrictJson.JsonValue value) {
        value.requireOnly("baseRules", "defaultBase", "fleckRules", "defaultFleck");
        List<OreBaseRule> bases = new ArrayList<>();
        for (StrictJson.JsonValue entry : value.field("baseRules").array()) {
            entry.requireOnly("when", "family");
            bases.add(new OreBaseRule(
                    parseCondition(entry.field("when")),
                    parseFamily(entry.field("family"), entry.path())));
        }
        List<TokenGroup> flecks = parseTokenGroups(value.field("fleckRules"));
        return new Ore(
                bases,
                parseFamily(value.field("defaultBase"), value.path()),
                flecks,
                value.field("defaultFleck").color());
    }

    private static Map<Family, BaseColor> parseBaseColors(StrictJson.JsonValue value) {
        Map<String, StrictJson.JsonValue> entries = value.object();
        Map<Family, BaseColor> result = new EnumMap<>(Family.class);
        for (var entry : entries.entrySet()) {
            Family family;
            try {
                family = Family.valueOf(entry.getKey());
            } catch (IllegalArgumentException invalid) {
                throw new IllegalStateException(
                        "Invalid resource '" + value.resourceId() + "' at " + entry.getValue().path()
                                + ": unknown family '" + entry.getKey() + "'", invalid);
            }
            StrictJson.JsonValue spec = entry.getValue();
            String modeName = spec.field("mode").string();
            BaseColor base;
            switch (modeName) {
                case "fixed" -> {
                    spec.requireOnly("mode", "color");
                    base = new BaseColor(BaseMode.FIXED, spec.field("color").color(), 0L);
                }
                case "wood" -> {
                    var fields = spec.object();
                    long seedXor = 0L;
                    for (String key : fields.keySet()) {
                        if (!"mode".equals(key) && !"seedXor".equals(key)) {
                            throw new IllegalStateException(
                                    "Invalid resource '" + value.resourceId() + "' at " + spec.path()
                                            + ": unknown field '" + key + "'");
                        }
                    }
                    if (fields.containsKey("seedXor")) {
                        seedXor = spec.field("seedXor").longValue();
                    }
                    base = new BaseColor(BaseMode.WOOD, 0, seedXor);
                }
                case "dye" -> {
                    spec.requireOnly("mode");
                    base = new BaseColor(BaseMode.DYE, 0, 0L);
                }
                case "copper" -> {
                    spec.requireOnly("mode");
                    base = new BaseColor(BaseMode.COPPER, 0, 0L);
                }
                case "metal" -> {
                    spec.requireOnly("mode");
                    base = new BaseColor(BaseMode.METAL, 0, 0L);
                }
                case "hash" -> {
                    spec.requireOnly("mode");
                    base = new BaseColor(BaseMode.HASH, 0, 0L);
                }
                default -> throw new IllegalStateException(
                        "Invalid resource '" + value.resourceId() + "' at " + spec.path()
                                + ": unknown base colour mode '" + modeName + "'");
            }
            if (result.put(family, base) != null) {
                throw new IllegalStateException(
                        "Invalid resource '" + value.resourceId() + "' at " + spec.path()
                                + ": duplicate family '" + family + "'");
            }
        }
        for (Family family : Family.values()) {
            if (!result.containsKey(family)) {
                throw new IllegalStateException(
                        "Invalid resource '" + value.resourceId() + "': missing base colour for family " + family);
            }
        }
        return result;
    }

    private static List<ClassificationRule> parseClassification(StrictJson.JsonValue arrayValue) {
        List<ClassificationRule> result = new ArrayList<>();
        boolean sawFallback = false;
        for (StrictJson.JsonValue entry : arrayValue.array()) {
            var fields = entry.object();
            Family family = parseFamily(entry.field("family"), entry.path());
            if (fields.containsKey("when")) {
                entry.requireOnly("family", "when");
                if (sawFallback) {
                    throw new IllegalStateException(entry.path() + ": no rule may follow the fallback rule");
                }
                result.add(new ClassificationRule(
                        family,
                        ResourceCondition.parse(entry.field("when"), CLASSIFICATION_PREDICATES)));
            } else {
                entry.requireOnly("family");
                if (family != Family.FALLBACK) {
                    throw new IllegalStateException(
                            entry.path() + ": unconditional classification rule must be FALLBACK");
                }
                if (sawFallback) {
                    throw new IllegalStateException(entry.path() + ": duplicate fallback rule");
                }
                result.add(new ClassificationRule(family, null));
                sawFallback = true;
            }
        }
        if (!sawFallback) {
            throw new IllegalStateException(arrayValue.path() + ": classification requires a trailing fallback rule");
        }
        return result;
    }

    private static Family parseFamily(StrictJson.JsonValue value, String path) {
        String name = value.string();
        try {
            return Family.valueOf(name);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException(path + ": unknown family '" + name + "'", invalid);
        }
    }

    private static ResourceCondition parseCondition(StrictJson.JsonValue value) {
        return ResourceCondition.parse(value, Set.of());
    }

    private static String nonEmpty(StrictJson.JsonValue value) {
        String text = value.string();
        if (text.isEmpty()) {
            throw new IllegalStateException(value.path() + ": value must not be empty");
        }
        return text;
    }

    private static float unit(float value, String path) {
        if (!Float.isFinite(value) || value < 0.0f || value > 1.0f) {
            throw new IllegalStateException(path + ": expected value in [0, 1]");
        }
        return value;
    }
}
