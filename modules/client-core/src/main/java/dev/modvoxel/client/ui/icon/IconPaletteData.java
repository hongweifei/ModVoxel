package dev.modvoxel.client.ui.icon;

import dev.modvoxel.client.resource.ResourceCondition;
import dev.modvoxel.client.resource.StrictJson;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * 程序图标共享调色板与可数据化分类的只读资源快照。
 *
 * <p>数据从 {@code modvoxel:ui/icon/palettes.json} 一次性加载并校验；颜色表、叶子/木材/铜/珊瑚/
 * 花卉/工具材料/矿石/鸡蛋/唱片调色板和可数据化方块分类不保留代码内重复副本。绘制命令、几何形状、
 * 确定性哈希及布局算法仍由 {@code IconPixelOps} 与图标画家实现。</p>
 */
public final class IconPaletteData {

    /** 图标调色板资源位置。 */
    public static final String RESOURCE = "modvoxel:ui/icon/palettes.json";

    private static final Set<String> BLOCK_NAMED_PREDICATES =
            Set.of("isLogPath", "isLeavesPath", "dyePresent");
    private static final IconPaletteData INSTANCE = load();

    private enum BlockAction {
        FIXED,
        WOOD,
        LEAF_PRIMARY,
        DYE,
        COPPER,
        CORAL,
        FALLBACK
    }

    private record TokenColor(String token, int color) {
        TokenColor {
            if (token.isEmpty()) {
                throw new IllegalStateException("Palette token must not be empty");
            }
        }
    }

    private record LeafPalette(String token, int[] colors) {
        int[] primary() {
            return colors;
        }
    }

    private record ColorRule(ResourceCondition condition, int color) {
    }

    private record BlockRule(ResourceCondition condition, BlockAction action, int value) {
    }

    private record EggRule(ResourceCondition condition, boolean spawnHue, int color) {
    }

    private record SpawnHue(int multiplier, float saturation, float lightness) {
    }

    private record Disc(int multiplier, float saturation, float lightness) {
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

    private record Coral(
            List<TokenColor> rules,
            int defaultColor,
            String deadToken,
            int deadBlendColor,
            float deadBlendAmount) {
    }

    private record Classification(
            ResourceCondition log,
            ResourceCondition leaves,
            ResourceCondition wool,
            ResourceCondition mineral,
            ResourceCondition colorable) {
    }

    private final List<TokenColor> dyeColors;
    private final List<TokenColor> woodColors;
    private final Map<String, Integer> woodDefaults;
    private final List<LeafPalette> leafPalettes;
    private final int[] defaultLeafPalette;
    private final Copper copper;
    private final Coral coral;
    private final List<ColorRule> flowerRules;
    private final int flowerDefault;
    private final List<ColorRule> toolRules;
    private final int toolFallback;
    private final List<TokenColor> oreColors;
    private final int oreDefault;
    private final List<EggRule> eggRules;
    private final SpawnHue spawnHue;
    private final int eggDefault;
    private final Disc disc;
    private final Map<String, Integer> grassTints;
    private final int[] bookshelfBooks;
    private final List<ColorRule> dustRules;
    private final int dustFallback;
    private final List<ColorRule> bucketRules;
    private final int bucketEmptyColor;
    private final List<ColorRule> bottleRules;
    private final String bottleEmptyPath;
    private final int bottleFallback;
    private final List<ColorRule> ingotRules;
    private final List<ColorRule> rawOreRules;
    private final int rawOreDefault;
    private final Classification classification;
    private final List<BlockRule> blockRules;
    private final Map<String, Integer> painterColors;

    private IconPaletteData(
            List<TokenColor> dyeColors,
            List<TokenColor> woodColors,
            Map<String, Integer> woodDefaults,
            List<LeafPalette> leafPalettes,
            int[] defaultLeafPalette,
            Copper copper,
            Coral coral,
            List<ColorRule> flowerRules,
            int flowerDefault,
            List<ColorRule> toolRules,
            int toolFallback,
            List<TokenColor> oreColors,
            int oreDefault,
            List<EggRule> eggRules,
            SpawnHue spawnHue,
            int eggDefault,
            Disc disc,
            Map<String, Integer> grassTints,
            int[] bookshelfBooks,
            List<ColorRule> dustRules,
            int dustFallback,
            List<ColorRule> bucketRules,
            int bucketEmptyColor,
            List<ColorRule> bottleRules,
            String bottleEmptyPath,
            int bottleFallback,
            List<ColorRule> ingotRules,
            List<ColorRule> rawOreRules,
            int rawOreDefault,
            Classification classification,
            List<BlockRule> blockRules,
            Map<String, Integer> painterColors) {
        this.dyeColors = List.copyOf(dyeColors);
        this.woodColors = List.copyOf(woodColors);
        this.woodDefaults = Map.copyOf(woodDefaults);
        this.leafPalettes = List.copyOf(leafPalettes);
        this.defaultLeafPalette = defaultLeafPalette;
        this.copper = copper;
        this.coral = coral;
        this.flowerRules = List.copyOf(flowerRules);
        this.flowerDefault = flowerDefault;
        this.toolRules = List.copyOf(toolRules);
        this.toolFallback = toolFallback;
        this.oreColors = List.copyOf(oreColors);
        this.oreDefault = oreDefault;
        this.eggRules = List.copyOf(eggRules);
        this.spawnHue = spawnHue;
        this.eggDefault = eggDefault;
        this.disc = disc;
        this.grassTints = Map.copyOf(grassTints);
        this.bookshelfBooks = bookshelfBooks;
        this.dustRules = List.copyOf(dustRules);
        this.dustFallback = dustFallback;
        this.bucketRules = List.copyOf(bucketRules);
        this.bucketEmptyColor = bucketEmptyColor;
        this.bottleRules = List.copyOf(bottleRules);
        this.bottleEmptyPath = bottleEmptyPath;
        this.bottleFallback = bottleFallback;
        this.ingotRules = List.copyOf(ingotRules);
        this.rawOreRules = List.copyOf(rawOreRules);
        this.rawOreDefault = rawOreDefault;
        this.classification = classification;
        this.blockRules = List.copyOf(blockRules);
        this.painterColors = Map.copyOf(painterColors);
    }

    /** 返回已加载的不可变图标调色板。 */
    public static IconPaletteData get() {
        return INSTANCE;
    }

    /** 按资源路径读取图标画家颜色，例如 {@code shared.white} 或 {@code block.BlockObjects.drawTorch.wood}。 */
    public static int color(String key) {
        Objects.requireNonNull(key, "key");
        Integer color = INSTANCE.painterColors.get(key);
        if (color == null) {
            throw new IllegalArgumentException("Unknown icon colour '" + key + "'");
        }
        return color;
    }

    /** 按方块路径解析基础颜色，保持与旧有分支顺序完全一致。 */
    public int resolveBlockBase(String path, Set<String> tokens, int dye, int wood, int fallback) {
        Objects.requireNonNull(path, "path");
        Set<String> lookupTokens = tokens == null ? Set.of() : tokens;
        Predicate<String> named = name -> switch (name) {
            case "isLogPath" -> isLogPath(path);
            case "isLeavesPath" -> isLeavesPath(path);
            case "dyePresent" -> dye >= 0;
            default -> throw new IllegalStateException("Unsupported icon predicate '" + name + "'");
        };
        for (BlockRule rule : blockRules) {
            if (rule.action() != BlockAction.FALLBACK && !rule.condition().matches(path, lookupTokens, named)) {
                continue;
            }
            return switch (rule.action()) {
                case FIXED -> rule.value();
                case WOOD -> wood >= 0 ? wood : rule.value();
                case LEAF_PRIMARY -> leafPalette(path)[0];
                case DYE -> dye;
                case COPPER -> copperColor(path);
                case CORAL -> coralColor(path);
                case FALLBACK -> fallback;
            };
        }
        throw new IllegalStateException("Block palette rules must terminate in a fallback action");
    }

    /** 按路径包含关系返回珊瑚颜色；死珊瑚与灰褐混合。 */
    public int coralColor(String path) {
        int color = coral.defaultColor();
        for (TokenColor rule : coral.rules()) {
            if (path.contains(rule.token())) {
                color = rule.color();
                break;
            }
        }
        return path.contains(coral.deadToken())
                ? IconPixelOps.mix(color, coral.deadBlendColor(), coral.deadBlendAmount())
                : color;
    }

    /** 木材日志默认颜色。 */
    public int woodLogDefault() {
        return woodDefaults.get("log");
    }

    /** 木板默认颜色。 */
    public int woodPlanksDefault() {
        return woodDefaults.get("planks");
    }

    int toolMaterial(String path, int[] raw) {
        for (ColorRule rule : toolRules) {
            if (rule.condition().matches(path, IconPixelOps.tokens(path), name -> false)) {
                return rule.color();
            }
        }
        return raw != null ? IconPixelOps.average(raw, toolFallback) : toolFallback;
    }

    int colorForName(String path) {
        for (TokenColor entry : dyeColors) {
            if (path.contains(entry.token())) {
                return entry.color();
            }
        }
        return -1;
    }

    int flowerColor(String path) {
        Set<String> tokens = IconPixelOps.tokens(path);
        for (ColorRule rule : flowerRules) {
            if (rule.condition().matches(path, tokens, name -> false)) {
                return rule.color();
            }
        }
        return flowerDefault;
    }

    int woodColorFor(String path) {
        for (TokenColor entry : woodColors) {
            if (path.contains(entry.token())) {
                return entry.color();
            }
        }
        return -1;
    }

    boolean isLogPath(String path) {
        return classification.log().matches(path, IconPixelOps.tokens(path), name -> false);
    }

    boolean isLeavesPath(String path) {
        return classification.leaves().matches(path, IconPixelOps.tokens(path), name -> false);
    }

    int[] leafPalette(String path) {
        for (LeafPalette palette : leafPalettes) {
            if (path.contains(palette.token())) {
                return palette.primary();
            }
        }
        return defaultLeafPalette;
    }

    int copperColor(String path) {
        int base;
        boolean oxidized = false;
        for (String token : copper.oxidizedTokens()) {
            if (path.contains(token)) {
                oxidized = true;
                break;
            }
        }
        if (oxidized) {
            base = copper.oxidizedColor();
        } else if (path.contains(copper.weatheredToken())) {
            base = copper.weatheredColor();
        } else if (path.contains(copper.exposedToken())) {
            base = copper.exposedColor();
        } else {
            base = copper.defaultColor();
        }
        return path.contains(copper.waxedToken())
                ? IconPixelOps.mix(base, copper.waxColor(), copper.waxAmount())
                : base;
    }

    int oreColor(String path) {
        for (TokenColor entry : oreColors) {
            if (path.contains(entry.token())) {
                return entry.color();
            }
        }
        return oreDefault;
    }

    boolean isMineralBlock(String path) {
        return classification.mineral().matches(path, IconPixelOps.tokens(path), name -> false);
    }

    boolean isWoolPath(String path) {
        return classification.wool().matches(path, IconPixelOps.tokens(path), name -> false);
    }

    public boolean isColorable(String path, Set<String> tokens) {
        return classification.colorable().matches(path, tokens, name -> false);
    }

    int discColor(String path) {
        int hue = Math.floorMod(path.hashCode() * disc.multiplier(), 360);
        return IconPixelOps.hsl(hue / 360.0f, disc.saturation(), disc.lightness());
    }

    int eggColor(String path) {
        for (EggRule rule : eggRules) {
            if (rule.condition().matches(path, IconPixelOps.tokens(path), name -> false)) {
                if (rule.spawnHue()) {
                    int hue = Math.floorMod(path.hashCode() * spawnHue.multiplier(), 360);
                    return IconPixelOps.hsl(hue / 360.0f, spawnHue.saturation(), spawnHue.lightness());
                }
                return rule.color();
            }
        }
        return eggDefault;
    }

    /** 草地、菌丝、灰化土或泥土地表的共享色调。 */
    public int grassTint(String key) {
        Integer color = grassTints.get(key);
        if (color == null) {
            throw new IllegalArgumentException("Unknown grass tint '" + key + "'");
        }
        return color;
    }

    /** 书架书脊配色表。 */
    public int[] bookshelfBooks() {
        return bookshelfBooks.clone();
    }

    int dustColor(String path, int[] raw) {
        for (ColorRule rule : dustRules) {
            if (matches(rule, path)) {
                return rule.color();
            }
        }
        return raw != null ? IconPixelOps.average(raw, dustFallback) : dustFallback;
    }

    int bucketContentColor(String path) {
        for (ColorRule rule : bucketRules) {
            if (matches(rule, path)) {
                return rule.color();
            }
        }
        return -1;
    }

    int bucketEmptyColor() {
        return bucketEmptyColor;
    }

    int bottleLiquidColor(String path) {
        for (ColorRule rule : bottleRules) {
            if (matches(rule, path)) {
                return rule.color();
            }
        }
        return path.equals(bottleEmptyPath) ? -1 : bottleFallback;
    }

    int ingotOverrideColor(String path) {
        for (ColorRule rule : ingotRules) {
            if (matches(rule, path)) {
                return rule.color();
            }
        }
        return -1;
    }

    int rawOreColor(String path) {
        for (ColorRule rule : rawOreRules) {
            if (matches(rule, path)) {
                return rule.color();
            }
        }
        return rawOreDefault;
    }

    private static boolean matches(ColorRule rule, String path) {
        return rule.condition().matches(path, IconPixelOps.tokens(path), name -> false);
    }

    private static IconPaletteData load() {
        StrictJson.JsonValue root = StrictJson.load(RESOURCE);
        root.requireOnly(
                "dyeColors", "woodColors", "woodDefaults", "leafPalettes", "copper", "coral",
                "flowers", "toolMaterials", "oreColors", "eggColors", "disc", "grassTints",
                "bookshelfBooks", "dustColors", "bucketContents", "bottleLiquids",
                "ingotOverrides", "rawOreColors", "classification", "blockBase");

        List<TokenColor> dyeColors = parseTokenColors(root.field("dyeColors"));
        List<TokenColor> woodColors = parseTokenColors(root.field("woodColors"));
        Map<String, Integer> woodDefaults = parseWoodDefaults(root.field("woodDefaults"));

        StrictJson.JsonValue leavesValue = root.field("leafPalettes");
        leavesValue.requireOnly("rules", "default");
        List<LeafPalette> leafPalettes = new ArrayList<>();
        for (StrictJson.JsonValue entry : leavesValue.field("rules").array()) {
            entry.requireOnly("token", "colors");
            String token = entry.field("token").string();
            if (token.isEmpty()) {
                throw new IllegalStateException(entry.path() + ": leaf token must not be empty");
            }
            leafPalettes.add(new LeafPalette(token, parseThreeColors(entry.field("colors"))));
        }
        int[] defaultLeafPalette = parseThreeColors(leavesValue.field("default"));

        Copper copper = parseCopper(root.field("copper"));
        Coral coral = parseCoral(root.field("coral"));

        StrictJson.JsonValue flowersValue = root.field("flowers");
        flowersValue.requireOnly("rules", "defaultColor");
        List<ColorRule> flowerRules = parseColorRules(flowersValue.field("rules"));
        int flowerDefault = flowersValue.field("defaultColor").color();

        StrictJson.JsonValue toolsValue = root.field("toolMaterials");
        toolsValue.requireOnly("rules", "fallbackColor");
        List<ColorRule> toolRules = parseColorRules(toolsValue.field("rules"));
        int toolFallback = toolsValue.field("fallbackColor").color();

        StrictJson.JsonValue oresValue = root.field("oreColors");
        oresValue.requireOnly("rules", "defaultColor");
        List<TokenColor> oreColors = parseTokenColors(oresValue.field("rules"));
        int oreDefault = oresValue.field("defaultColor").color();

        StrictJson.JsonValue eggsValue = root.field("eggColors");
        eggsValue.requireOnly("rules", "spawnHue", "defaultColor");
        List<EggRule> eggRules = new ArrayList<>();
        for (StrictJson.JsonValue entry : eggsValue.field("rules").array()) {
            String action = entry.field("action").string();
            EggRule rule;
            switch (action) {
                case "fixed" -> {
                    entry.requireOnly("when", "action", "color");
                    rule = new EggRule(parseCondition(entry.field("when"), Set.of()), false,
                            entry.field("color").color());
                }
                case "spawn_hue" -> {
                    entry.requireOnly("when", "action");
                    rule = new EggRule(parseCondition(entry.field("when"), Set.of()), true, 0);
                }
                default -> throw new IllegalStateException(
                        entry.path() + ": unknown egg rule action '" + action + "'");
            }
            eggRules.add(rule);
        }
        StrictJson.JsonValue spawnValue = eggsValue.field("spawnHue");
        spawnValue.requireOnly("multiplier", "saturation", "lightness");
        SpawnHue spawnHue = new SpawnHue(
                toInt(spawnValue.field("multiplier").longValue()),
                unit(spawnValue.field("saturation").decimal(), spawnValue.path() + ".saturation"),
                unit(spawnValue.field("lightness").decimal(), spawnValue.path() + ".lightness"));
        int eggDefault = eggsValue.field("defaultColor").color();

        StrictJson.JsonValue discValue = root.field("disc");
        discValue.requireOnly("multiplier", "saturation", "lightness");
        Disc disc = new Disc(
                toInt(discValue.field("multiplier").longValue()),
                unit(discValue.field("saturation").decimal(), discValue.path() + ".saturation"),
                unit(discValue.field("lightness").decimal(), discValue.path() + ".lightness"));

        StrictJson.JsonValue grassTintsValue = root.field("grassTints");
        grassTintsValue.requireOnly("grass", "mycelium", "podzol", "dirt");
        Map<String, Integer> grassTints = new LinkedHashMap<>();
        grassTints.put("grass", grassTintsValue.field("grass").color());
        grassTints.put("mycelium", grassTintsValue.field("mycelium").color());
        grassTints.put("podzol", grassTintsValue.field("podzol").color());
        grassTints.put("dirt", grassTintsValue.field("dirt").color());
        int[] bookshelfBooks = parseColorArray(root.field("bookshelfBooks"));

        StrictJson.JsonValue dustValue = root.field("dustColors");
        dustValue.requireOnly("rules", "fallbackColor");
        List<ColorRule> dustRules = parseColorRules(dustValue.field("rules"));
        int dustFallback = dustValue.field("fallbackColor").color();

        StrictJson.JsonValue bucketValue = root.field("bucketContents");
        bucketValue.requireOnly("rules", "emptyColor");
        List<ColorRule> bucketRules = parseColorRules(bucketValue.field("rules"));
        int bucketEmptyColor = bucketValue.field("emptyColor").color();

        StrictJson.JsonValue bottleValue = root.field("bottleLiquids");
        bottleValue.requireOnly("rules", "emptyPath", "fallbackColor");
        List<ColorRule> bottleRules = parseColorRules(bottleValue.field("rules"));
        String bottleEmptyPath = nonEmpty(bottleValue.field("emptyPath"));
        int bottleFallback = bottleValue.field("fallbackColor").color();

        StrictJson.JsonValue ingotValue = root.field("ingotOverrides");
        ingotValue.requireOnly("rules");
        List<ColorRule> ingotRules = parseColorRules(ingotValue.field("rules"));

        StrictJson.JsonValue rawOreValue = root.field("rawOreColors");
        rawOreValue.requireOnly("rules", "defaultColor");
        List<ColorRule> rawOreRules = parseColorRules(rawOreValue.field("rules"));
        int rawOreDefault = rawOreValue.field("defaultColor").color();

        StrictJson.JsonValue classificationValue = root.field("classification");
        classificationValue.requireOnly("log", "leaves", "wool", "mineral", "colorable");
        Classification classification = new Classification(
                parseCondition(classificationValue.field("log"), Set.of()),
                parseCondition(classificationValue.field("leaves"), Set.of()),
                parseCondition(classificationValue.field("wool"), Set.of()),
                parseCondition(classificationValue.field("mineral"), Set.of()),
                parseCondition(classificationValue.field("colorable"), Set.of()));

        List<BlockRule> blockRules = parseBlockRules(root.field("blockBase"), woodDefaults);
        Map<String, Integer> painterColors = loadPainterColors(root);

        return new IconPaletteData(
                dyeColors, woodColors, woodDefaults, leafPalettes, defaultLeafPalette,
                copper, coral, flowerRules, flowerDefault, toolRules, toolFallback,
                oreColors, oreDefault, eggRules, spawnHue, eggDefault, disc,
                grassTints, bookshelfBooks, dustRules, dustFallback, bucketRules,
                bucketEmptyColor, bottleRules, bottleEmptyPath, bottleFallback,
                ingotRules, rawOreRules, rawOreDefault, classification, blockRules,
                painterColors);
    }

    private static Map<String, Integer> loadPainterColors(StrictJson.JsonValue paletteRoot) {
        StrictJson.JsonValue sharedRoot = StrictJson.load("modvoxel:ui/icon/shared-colors.json");
        sharedRoot.requireOnly("colors");
        StrictJson.JsonValue[] semanticHolder = new StrictJson.JsonValue[1];
        Map<String, Integer> shared = new LinkedHashMap<>();
        for (var entry : sharedRoot.field("colors").object().entrySet()) {
            String name = entry.getKey();
            if (name.isEmpty()) {
                throw new IllegalStateException(sharedRoot.path() + ": shared colour name must not be empty");
            }
            int color = resolveResourceColor(
                    entry.getValue(), paletteRoot, semanticHolder, "shared colour '" + name + "'");
            if (shared.put(name, color) != null) {
                throw new IllegalStateException(sharedRoot.path() + ": duplicate shared colour '" + name + "'");
            }
        }
        Map<String, Integer> result = new LinkedHashMap<>();
        for (var entry : shared.entrySet()) {
            result.put("shared." + entry.getKey(), entry.getValue());
        }
        String[][] resources = {
                {"block-colors.json", "block"},
                {"plant-colors.json", "plant"},
                {"item-colors.json", "item"},
                {"food-colors.json", "food"},
                {"tool-colors.json", "tool"},
                {"object-colors.json", "object"},
                {"treasure-colors.json", "treasure"}
        };
        for (String[] resource : resources) {
            StrictJson.JsonValue root = StrictJson.load("modvoxel:ui/icon/" + resource[0]);
            root.requireOnly("palettes");
            for (var paletteEntry : root.field("palettes").object().entrySet()) {
                String paletteName = paletteEntry.getKey();
                if (paletteName.isEmpty()) {
                    throw new IllegalStateException(root.path() + ": palette name must not be empty");
                }
                for (var colorEntry : paletteEntry.getValue().object().entrySet()) {
                    String colorKey = colorEntry.getKey();
                    if (colorKey.isEmpty()) {
                        throw new IllegalStateException(
                                colorEntry.getValue().path() + ": colour key must not be empty");
                    }
                    String value = colorEntry.getValue().string();
                    int color;
                    if (value.startsWith("@")) {
                        String sharedName = value.substring(1);
                        Integer resolved = shared.get(sharedName);
                        if (resolved == null) {
                            throw new IllegalStateException(colorEntry.getValue().path()
                                    + ": unknown shared colour '" + sharedName + "'");
                        }
                        color = resolved;
                    } else {
                        color = resolveResourceColor(colorEntry.getValue(), paletteRoot, semanticHolder,
                                "palette colour '" + colorKey + "'");
                    }
                    String fullKey = resource[1] + "." + paletteName + "." + colorKey;
                    if (result.put(fullKey, color) != null) {
                        throw new IllegalStateException(colorEntry.getValue().path()
                                + ": duplicate painter colour key '" + fullKey + "'");
                    }
                }
            }
        }
        return result;
    }

    private static int resolveResourceColor(
            StrictJson.JsonValue value,
            StrictJson.JsonValue paletteRoot,
            StrictJson.JsonValue[] semanticHolder,
            String context) {
        String text = value.string();
        if (text.startsWith("@palettes/")) {
            return pointerColor(paletteRoot, text.substring("@palettes".length()), value, context);
        }
        if (text.startsWith("@semantic/")) {
            if (semanticHolder[0] == null) {
                semanticHolder[0] = StrictJson.load("modvoxel:world/palettes/semantic.json");
            }
            return pointerColor(semanticHolder[0], text.substring("@semantic".length()), value, context);
        }
        if (text.length() != 7 || text.charAt(0) != '#') {
            throw new IllegalStateException("Invalid resource '" + value.resourceId() + "' at " + value.path()
                    + ": " + context + " must be #RRGGBB or a palette reference");
        }
        try {
            return Integer.parseInt(text.substring(1), 16);
        } catch (NumberFormatException invalid) {
            throw new IllegalStateException("Invalid resource '" + value.resourceId() + "' at " + value.path()
                    + ": invalid colour '" + text + "'", invalid);
        }
    }

    private static int pointerColor(
            StrictJson.JsonValue root, String pointer, StrictJson.JsonValue source, String context) {
        if (pointer.isEmpty() || pointer.charAt(0) != '/') {
            throw new IllegalStateException("Invalid resource '" + source.resourceId() + "' at " + source.path()
                    + ": invalid palette pointer '" + pointer + "'");
        }
        StrictJson.JsonValue current = root;
        for (String rawToken : pointer.substring(1).split("/", -1)) {
            String token = rawToken.replace("~1", "/").replace("~0", "~");
            if (current.isObject()) {
                current = current.object().get(token);
                if (current == null) {
                    throw new IllegalStateException("Invalid resource '" + source.resourceId() + "' at "
                            + source.path() + ": missing palette pointer field '" + token + "' for " + context);
                }
            } else if (current.isArray()) {
                try {
                    int index = Integer.parseInt(token);
                    List<StrictJson.JsonValue> items = current.array();
                    if (index < 0 || index >= items.size()) {
                        throw new IndexOutOfBoundsException();
                    }
                    current = items.get(index);
                } catch (NumberFormatException | IndexOutOfBoundsException invalid) {
                    throw new IllegalStateException("Invalid resource '" + source.resourceId() + "' at "
                            + source.path() + ": invalid palette pointer index '" + token + "'", invalid);
                }
            } else {
                throw new IllegalStateException("Invalid resource '" + source.resourceId() + "' at "
                        + source.path() + ": palette pointer traverses non-container for " + context);
            }
        }
        String color = current.string();
        if (color.length() != 7 || color.charAt(0) != '#') {
            throw new IllegalStateException("Invalid resource '" + source.resourceId() + "' at " + source.path()
                    + ": palette pointer does not resolve to #RRGGBB for " + context);
        }
        return Integer.parseInt(color.substring(1), 16);
    }

    private static List<TokenColor> parseTokenColors(StrictJson.JsonValue arrayValue) {
        List<TokenColor> result = new ArrayList<>();
        for (StrictJson.JsonValue entry : arrayValue.array()) {
            entry.requireOnly("token", "color");
            String token = entry.field("token").string();
            if (token.isEmpty()) {
                throw new IllegalStateException(entry.path() + ": token must not be empty");
            }
            result.add(new TokenColor(token, entry.field("color").color()));
        }
        if (result.isEmpty()) {
            throw new IllegalStateException(arrayValue.path() + ": palette table must not be empty");
        }
        return result;
    }

    private static Map<String, Integer> parseWoodDefaults(StrictJson.JsonValue value) {
        value.requireOnly("log", "planks");
        Map<String, Integer> result = new LinkedHashMap<>();
        result.put("log", value.field("log").color());
        result.put("planks", value.field("planks").color());
        return result;
    }

    private static int[] parseThreeColors(StrictJson.JsonValue arrayValue) {
        List<StrictJson.JsonValue> items = arrayValue.array();
        if (items.size() != 3) {
            throw new IllegalStateException(arrayValue.path() + ": expected exactly 3 colours");
        }
        return new int[] {
                items.get(0).color(), items.get(1).color(), items.get(2).color()
        };
    }

    private static int[] parseColorArray(StrictJson.JsonValue arrayValue) {
        List<StrictJson.JsonValue> items = arrayValue.array();
        if (items.isEmpty()) {
            throw new IllegalStateException(arrayValue.path() + ": colour array must not be empty");
        }
        int[] colors = new int[items.size()];
        for (int index = 0; index < items.size(); index++) {
            colors[index] = items.get(index).color();
        }
        return colors;
    }

    private static Copper parseCopper(StrictJson.JsonValue value) {
        value.requireOnly(
                "oxidizedTokens", "oxidizedColor", "weatheredToken", "weatheredColor",
                "exposedToken", "exposedColor", "defaultColor", "waxedToken", "waxColor",
                "waxAmount");
        List<String> tokens = new ArrayList<>();
        for (StrictJson.JsonValue token : value.field("oxidizedTokens").array()) {
            String text = token.string();
            if (text.isEmpty()) {
                throw new IllegalStateException(token.path() + ": copper token must not be empty");
            }
            tokens.add(text);
        }
        if (tokens.isEmpty()) {
            throw new IllegalStateException(value.path() + ".oxidizedTokens: must not be empty");
        }
        String weathered = nonEmpty(value.field("weatheredToken"));
        String exposed = nonEmpty(value.field("exposedToken"));
        String waxed = nonEmpty(value.field("waxedToken"));
        return new Copper(
                List.copyOf(tokens),
                value.field("oxidizedColor").color(),
                weathered,
                value.field("weatheredColor").color(),
                exposed,
                value.field("exposedColor").color(),
                value.field("defaultColor").color(),
                waxed,
                value.field("waxColor").color(),
                unit(value.field("waxAmount").decimal(), value.path() + ".waxAmount"));
    }

    private static Coral parseCoral(StrictJson.JsonValue value) {
        value.requireOnly("rules", "defaultColor", "deadToken", "deadBlendColor", "deadBlendAmount");
        List<TokenColor> rules = parseTokenColors(value.field("rules"));
        return new Coral(
                rules,
                value.field("defaultColor").color(),
                nonEmpty(value.field("deadToken")),
                value.field("deadBlendColor").color(),
                unit(value.field("deadBlendAmount").decimal(), value.path() + ".deadBlendAmount"));
    }

    private static List<ColorRule> parseColorRules(StrictJson.JsonValue arrayValue) {
        List<ColorRule> result = new ArrayList<>();
        for (StrictJson.JsonValue entry : arrayValue.array()) {
            entry.requireOnly("when", "color");
            result.add(new ColorRule(
                    parseCondition(entry.field("when"), Set.of()),
                    entry.field("color").color()));
        }
        return result;
    }

    private static List<BlockRule> parseBlockRules(
            StrictJson.JsonValue value, Map<String, Integer> woodDefaults) {
        value.requireOnly("rules");
        List<BlockRule> result = new ArrayList<>();
        boolean sawFallback = false;
        for (StrictJson.JsonValue entry : value.field("rules").array()) {
            String actionName = entry.field("action").string();
            BlockAction action;
            try {
                action = BlockAction.valueOf(actionName.toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException invalid) {
                throw new IllegalStateException(
                        entry.path() + ": unknown block palette action '" + actionName + "'", invalid);
            }
            if (sawFallback) {
                throw new IllegalStateException(entry.path() + ": no rule may follow the fallback rule");
            }
            BlockRule rule;
            switch (action) {
                case FIXED -> {
                    entry.requireOnly("when", "action", "color");
                    rule = new BlockRule(parseCondition(entry.field("when"), BLOCK_NAMED_PREDICATES),
                            action, entry.field("color").color());
                }
                case WOOD -> {
                    entry.requireOnly("when", "action", "fallbackKey");
                    String key = entry.field("fallbackKey").string();
                    Integer fallback = woodDefaults.get(key);
                    if (fallback == null) {
                        throw new IllegalStateException(
                                entry.path() + ".fallbackKey: unknown wood default '" + key + "'");
                    }
                    rule = new BlockRule(parseCondition(entry.field("when"), BLOCK_NAMED_PREDICATES),
                            action, fallback);
                }
                case FALLBACK -> {
                    entry.requireOnly("action");
                    rule = new BlockRule(null, action, 0);
                    sawFallback = true;
                }
                default -> {
                    entry.requireOnly("when", "action");
                    rule = new BlockRule(parseCondition(entry.field("when"), BLOCK_NAMED_PREDICATES),
                            action, 0);
                }
            }
            result.add(rule);
        }
        if (!sawFallback) {
            throw new IllegalStateException(value.path() + ": block palette rules require a fallback");
        }
        return result;
    }

    private static ResourceCondition parseCondition(
            StrictJson.JsonValue value, Set<String> namedPredicates) {
        return ResourceCondition.parse(value, namedPredicates);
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

    private static int toInt(long value) {
        if (value < Integer.MIN_VALUE || value > 0xFFFF_FFFFL) {
            throw new IllegalStateException("Colour hash multiplier out of 32-bit range: " + value);
        }
        return (int) value;
    }
}
