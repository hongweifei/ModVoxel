package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.resource.StrictJson;

import java.util.ArrayList;
import java.util.List;

/**
 * 液体视觉外观、动画面板与着色器材质参数的只读资源快照。
 *
 * <p>水、熔岩、自定义液体生成、类别令牌、流体元数据投影和材质效果参数分别从
 * {@code modvoxel:world/liquid/{water,lava,custom,rules}.json} 加载一次并校验。
 * 着色器 uniform 布局与 feature 位契约仍由 {@code LiquidMaterialTable}/{@code LiquidMaterial} 保留。</p>
 */
public final class LiquidConfig {

    public static final String WATER_RESOURCE = "modvoxel:world/liquid/water.json";
    public static final String LAVA_RESOURCE = "modvoxel:world/liquid/lava.json";
    public static final String CUSTOM_RESOURCE = "modvoxel:world/liquid/custom.json";
    public static final String RULES_RESOURCE = "modvoxel:world/liquid/rules.json";

    private static final LiquidConfig INSTANCE = load();

    /** 归一化 RGB 颜色。 */
    public record Rgb(float red, float green, float blue) {
        public Rgb {
            requireUnit(red, "red");
            requireUnit(green, "green");
            requireUnit(blue, "blue");
        }
    }

    /** 液体四色调色板。 */
    public record Colors(int deep, int mid, int light, int glint) {
    }

    /** 水类液体轮廓。 */
    public record Water(
            ResourceLocation groupId,
            Colors colors,
            int textureAlpha,
            float alpha,
            float opaqueEmissionThreshold,
            Rgb fogColor,
            float fogStartFraction,
            float fogEndFraction,
            float tintAlpha,
            float ambientScale,
            boolean hideSky) {
    }

    /** 熔岩类液体轮廓。 */
    public record Lava(
            ResourceLocation groupId,
            Colors colors,
            int textureAlpha,
            float alpha,
            float emission,
            boolean opaque,
            Rgb fogColor,
            float fogStartFraction,
            float fogEndFraction,
            float tintAlpha,
            float ambientScale,
            boolean hideSky) {
    }

    /** 自定义液体 HSV 颜色分量。 */
    public record HsvColor(
            float hueOffset,
            float saturationOffset,
            float saturationMin,
            float saturationMax,
            float value) {
    }

    /** 自定义液体确定性生成参数。 */
    public record Custom(
            int hueShift,
            int hueMask,
            float hueDivisor,
            float hueRange,
            int saturationShift,
            int saturationMask,
            float saturationDivisor,
            float saturationBase,
            float saturationRange,
            HsvColor deep,
            HsvColor mid,
            HsvColor light,
            HsvColor glint,
            float glowThreshold,
            float alphaGlowing,
            float alphaNormal,
            int textureAlphaGlowing,
            int textureAlphaNormal,
            float fogRedScale,
            float fogGreenScale,
            float fogBlueScale,
            float fogRedOffset,
            float fogGreenOffset,
            float fogBlueOffset,
            float fogStartFraction,
            float fogEndFraction,
            float tintAlpha,
            float ambientScaleGlowing,
            float ambientScaleNormal,
            boolean hideSky) {
    }

    /** 液体类别与相似液体令牌。 */
    public record KindTokens(List<String> lava, List<String> water, List<String> liquidLike) {
        public KindTokens {
            lava = List.copyOf(lava);
            water = List.copyOf(water);
            liquidLike = List.copyOf(liquidLike);
        }
    }

    /** 从 {@code FluidSettings} 投影到液体外观的参数。 */
    public record FluidProjection(
            float lightEmissionDivisor,
            float fogColorWeight,
            float tintWeight,
            float densityScaleBase,
            float densityScaleFactor,
            float fogEndBase,
            float fogEndDensity,
            float fogEndMin,
            float fogEndMax,
            float fogStartFactor,
            float tintMin,
            float tintMax,
            float tintBase,
            float tintDensity,
            float translucentMaxAlpha,
            float opaqueAlpha,
            int opaqueTextureAlpha,
            float customDeepScale,
            float customLightAmount,
            float customGlintAmount,
            float fogDaylightDefault,
            float fogPassiveBase,
            float fogPassiveDaylight,
            float fogEmissiveBase,
            float fogEmissiveDaylight) {
    }

    /** 液体材质效果与动画参数。 */
    public record Material(
            float viscosityDefaultOpaque,
            float viscosityDefaultTransparent,
            float viscosityMin,
            float viscosityMax,
            float flowScaleBase,
            float flowScaleViscosity,
            float flowScaleMin,
            float flowScaleMax,
            float worldFlowBase,
            float worldFlowViscosityBase,
            float worldFlowViscosityFactor,
            float worldFlowMin,
            float worldFlowMax,
            float emissiveThreshold,
            float pulseStrengthEmissive,
            float pulseSpeedEmissive,
            float shimmerNonEmissive,
            float causticsTranslucent,
            float heatHazeEmissive,
            float alphaThreshold,
            float animationFps) {
    }

    private final Water water;
    private final Lava lava;
    private final Custom custom;
    private final KindTokens kindTokens;
    private final FluidProjection fluidProjection;
    private final Material material;

    private LiquidConfig(
            Water water,
            Lava lava,
            Custom custom,
            KindTokens kindTokens,
            FluidProjection fluidProjection,
            Material material) {
        this.water = water;
        this.lava = lava;
        this.custom = custom;
        this.kindTokens = kindTokens;
        this.fluidProjection = fluidProjection;
        this.material = material;
    }

    public static LiquidConfig get() {
        return INSTANCE;
    }

    public Water water() {
        return water;
    }

    public Lava lava() {
        return lava;
    }

    public Custom custom() {
        return custom;
    }

    public KindTokens kindTokens() {
        return kindTokens;
    }

    public FluidProjection fluidProjection() {
        return fluidProjection;
    }

    public Material material() {
        return material;
    }

    private static LiquidConfig load() {
        Water water = parseWater(StrictJson.load(WATER_RESOURCE));
        Lava lava = parseLava(StrictJson.load(LAVA_RESOURCE));
        Custom custom = parseCustom(StrictJson.load(CUSTOM_RESOURCE));
        StrictJson.JsonValue rules = StrictJson.load(RULES_RESOURCE);
        rules.requireOnly("kindTokens", "fluidProjection", "material");
        KindTokens kindTokens = parseKindTokens(rules.field("kindTokens"));
        FluidProjection projection = parseProjection(rules.field("fluidProjection"));
        Material material = parseMaterial(rules.field("material"));
        return new LiquidConfig(water, lava, custom, kindTokens, projection, material);
    }

    private static Water parseWater(StrictJson.JsonValue value) {
        value.requireOnly(
                "kind", "groupId", "colors", "textureAlpha", "alpha", "opaqueEmissionThreshold",
                "fogColor", "fogStartFraction", "fogEndFraction", "tintAlpha", "ambientScale",
                "hideSky");
        requireKind(value, "WATER");
        return new Water(
                resource(value.field("groupId")),
                parseColors(value.field("colors")),
                textureAlpha(value.field("textureAlpha")),
                unit(value.field("alpha").decimal(), value.field("alpha")),
                unit(value.field("opaqueEmissionThreshold").decimal(), value.field("opaqueEmissionThreshold")),
                parseRgb(value.field("fogColor")),
                fogStart(value.field("fogStartFraction"), value.field("fogEndFraction")),
                fogEnd(value.field("fogStartFraction"), value.field("fogEndFraction")),
                unit(value.field("tintAlpha").decimal(), value.field("tintAlpha")),
                positive(value.field("ambientScale")),
                value.field("hideSky").bool());
    }

    private static Lava parseLava(StrictJson.JsonValue value) {
        value.requireOnly(
                "kind", "groupId", "colors", "textureAlpha", "alpha", "emission", "opaque",
                "fogColor", "fogStartFraction", "fogEndFraction", "tintAlpha", "ambientScale",
                "hideSky");
        requireKind(value, "LAVA");
        return new Lava(
                resource(value.field("groupId")),
                parseColors(value.field("colors")),
                textureAlpha(value.field("textureAlpha")),
                unit(value.field("alpha").decimal(), value.field("alpha")),
                unit(value.field("emission").decimal(), value.field("emission")),
                value.field("opaque").bool(),
                parseRgb(value.field("fogColor")),
                fogStart(value.field("fogStartFraction"), value.field("fogEndFraction")),
                fogEnd(value.field("fogStartFraction"), value.field("fogEndFraction")),
                unit(value.field("tintAlpha").decimal(), value.field("tintAlpha")),
                positive(value.field("ambientScale")),
                value.field("hideSky").bool());
    }

    private static Custom parseCustom(StrictJson.JsonValue value) {
        value.requireOnly(
                "kind", "hue", "saturation", "colors", "glowThreshold", "alphaGlowing",
                "alphaNormal", "textureAlphaGlowing", "textureAlphaNormal", "fog",
                "fogStartFraction", "fogEndFraction", "tintAlpha", "ambientScaleGlowing",
                "ambientScaleNormal", "hideSky");
        requireKind(value, "CUSTOM");
        StrictJson.JsonValue hue = value.field("hue");
        hue.requireOnly("shift", "mask", "divisor", "range");
        StrictJson.JsonValue saturation = value.field("saturation");
        saturation.requireOnly("shift", "mask", "divisor", "base", "range");
        StrictJson.JsonValue colors = value.field("colors");
        colors.requireOnly("deep", "mid", "light", "glint");
        HsvColor deep = parseHsvColor(colors.field("deep"), false);
        HsvColor mid = parseHsvColor(colors.field("mid"), false);
        HsvColor light = parseHsvColor(colors.field("light"), false);
        HsvColor glint = parseHsvColor(colors.field("glint"), true);
        StrictJson.JsonValue fog = value.field("fog");
        fog.requireOnly(
                "redScale", "greenScale", "blueScale", "redOffset", "greenOffset", "blueOffset");
        return new Custom(
                nonNegativeInt(hue.field("shift"), "hue.shift"),
                positiveInt(hue.field("mask"), "hue.mask"),
                positiveFloat(hue.field("divisor"), "hue.divisor"),
                positiveFloat(hue.field("range"), "hue.range"),
                nonNegativeInt(saturation.field("shift"), "saturation.shift"),
                positiveInt(saturation.field("mask"), "saturation.mask"),
                positiveFloat(saturation.field("divisor"), "saturation.divisor"),
                finite(saturation.field("base"), "saturation.base"),
                nonNegativeFloat(saturation.field("range"), "saturation.range"),
                deep,
                mid,
                light,
                glint,
                unit(value.field("glowThreshold").decimal(), value.field("glowThreshold")),
                unit(value.field("alphaGlowing").decimal(), value.field("alphaGlowing")),
                unit(value.field("alphaNormal").decimal(), value.field("alphaNormal")),
                textureAlpha(value.field("textureAlphaGlowing")),
                textureAlpha(value.field("textureAlphaNormal")),
                finite(fog.field("redScale"), "fog.redScale"),
                finite(fog.field("greenScale"), "fog.greenScale"),
                finite(fog.field("blueScale"), "fog.blueScale"),
                finite(fog.field("redOffset"), "fog.redOffset"),
                finite(fog.field("greenOffset"), "fog.greenOffset"),
                finite(fog.field("blueOffset"), "fog.blueOffset"),
                fogStart(value.field("fogStartFraction"), value.field("fogEndFraction")),
                fogEnd(value.field("fogStartFraction"), value.field("fogEndFraction")),
                unit(value.field("tintAlpha").decimal(), value.field("tintAlpha")),
                positive(value.field("ambientScaleGlowing")),
                positive(value.field("ambientScaleNormal")),
                value.field("hideSky").bool());
    }

    private static HsvColor parseHsvColor(StrictJson.JsonValue value, boolean hueOffsetRequired) {
        if (hueOffsetRequired) {
            value.requireOnly("hueOffset", "saturationOffset", "saturationMin", "saturationMax", "value");
        } else {
            value.requireOnly("saturationOffset", "saturationMin", "saturationMax", "value");
        }
        float hueOffset = hueOffsetRequired ? finite(value.field("hueOffset"), "hueOffset") : 0.0f;
        float min = finite(value.field("saturationMin"), "saturationMin");
        float max = finite(value.field("saturationMax"), "saturationMax");
        if (min < 0.0f || max > 1.0f || min > max) {
            throw error(value, "saturation bounds must satisfy 0 <= min <= max <= 1");
        }
        float hsvValue = finite(value.field("value"), "value");
        if (hsvValue < 0.0f || hsvValue > 1.0f) {
            throw error(value.field("value"), "HSV value must be in [0, 1]");
        }
        return new HsvColor(
                hueOffset,
                finite(value.field("saturationOffset"), "saturationOffset"),
                min,
                max,
                hsvValue);
    }

    private static KindTokens parseKindTokens(StrictJson.JsonValue value) {
        value.requireOnly("lava", "water", "liquidLike");
        return new KindTokens(
                parseStringArray(value.field("lava")),
                parseStringArray(value.field("water")),
                parseStringArray(value.field("liquidLike")));
    }

    private static FluidProjection parseProjection(StrictJson.JsonValue value) {
        value.requireOnly(
                "lightEmissionDivisor", "fogColorWeight", "tintWeight", "densityScaleBase",
                "densityScaleFactor", "fogEndBase", "fogEndDensity", "fogEndMin", "fogEndMax",
                "fogStartFactor", "tintMin", "tintMax", "tintBase", "tintDensity",
                "translucentMaxAlpha", "opaqueAlpha", "opaqueTextureAlpha", "customDeepScale",
                "customLightAmount", "customGlintAmount", "fogDaylightDefault",
                "fogPassiveBase", "fogPassiveDaylight", "fogEmissiveBase", "fogEmissiveDaylight");
        float fogEndMin = finite(value.field("fogEndMin"), "fogEndMin");
        float fogEndMax = finite(value.field("fogEndMax"), "fogEndMax");
        if (fogEndMin < 0.0f || fogEndMax <= fogEndMin) {
            throw error(value, "fogEndMin/max must satisfy 0 <= min < max");
        }
        float tintMin = finite(value.field("tintMin"), "tintMin");
        float tintMax = finite(value.field("tintMax"), "tintMax");
        if (tintMin < 0.0f || tintMax > 1.0f || tintMin > tintMax) {
            throw error(value, "tintMin/max must satisfy 0 <= min <= max <= 1");
        }
        return new FluidProjection(
                positiveFloat(value.field("lightEmissionDivisor"), "lightEmissionDivisor"),
                finite(value.field("fogColorWeight"), "fogColorWeight"),
                finite(value.field("tintWeight"), "tintWeight"),
                finite(value.field("densityScaleBase"), "densityScaleBase"),
                finite(value.field("densityScaleFactor"), "densityScaleFactor"),
                finite(value.field("fogEndBase"), "fogEndBase"),
                finite(value.field("fogEndDensity"), "fogEndDensity"),
                fogEndMin,
                fogEndMax,
                finite(value.field("fogStartFactor"), "fogStartFactor"),
                tintMin,
                tintMax,
                finite(value.field("tintBase"), "tintBase"),
                finite(value.field("tintDensity"), "tintDensity"),
                unit(value.field("translucentMaxAlpha").decimal(), value.field("translucentMaxAlpha")),
                unit(value.field("opaqueAlpha").decimal(), value.field("opaqueAlpha")),
                textureAlpha(value.field("opaqueTextureAlpha")),
                nonNegativeFloat(value.field("customDeepScale"), "customDeepScale"),
                unit(value.field("customLightAmount").decimal(), value.field("customLightAmount")),
                unit(value.field("customGlintAmount").decimal(), value.field("customGlintAmount")),
                unit(value.field("fogDaylightDefault").decimal(), value.field("fogDaylightDefault")),
                nonNegativeFloat(value.field("fogPassiveBase"), "fogPassiveBase"),
                nonNegativeFloat(value.field("fogPassiveDaylight"), "fogPassiveDaylight"),
                nonNegativeFloat(value.field("fogEmissiveBase"), "fogEmissiveBase"),
                nonNegativeFloat(value.field("fogEmissiveDaylight"), "fogEmissiveDaylight"));
    }

    private static Material parseMaterial(StrictJson.JsonValue value) {
        value.requireOnly(
                "viscosityDefaultOpaque", "viscosityDefaultTransparent", "viscosityMin",
                "viscosityMax", "flowScaleBase", "flowScaleViscosity", "flowScaleMin",
                "flowScaleMax", "worldFlowBase", "worldFlowViscosityBase",
                "worldFlowViscosityFactor", "worldFlowMin", "worldFlowMax",
                "emissiveThreshold", "pulseStrengthEmissive", "pulseSpeedEmissive",
                "shimmerNonEmissive", "causticsTranslucent", "heatHazeEmissive",
                "alphaThreshold", "animationFps");
        float viscosityMin = finite(value.field("viscosityMin"), "viscosityMin");
        float viscosityMax = finite(value.field("viscosityMax"), "viscosityMax");
        if (viscosityMin <= 0.0f || viscosityMax < viscosityMin) {
            throw error(value, "viscosity bounds must satisfy 0 < min <= max");
        }
        float flowMin = finite(value.field("flowScaleMin"), "flowScaleMin");
        float flowMax = finite(value.field("flowScaleMax"), "flowScaleMax");
        if (flowMin < 0.0f || flowMax < flowMin) {
            throw error(value, "flow scale bounds must satisfy 0 <= min <= max");
        }
        float worldMin = finite(value.field("worldFlowMin"), "worldFlowMin");
        float worldMax = finite(value.field("worldFlowMax"), "worldFlowMax");
        if (worldMin < 0.0f || worldMax < worldMin) {
            throw error(value, "world flow bounds must satisfy 0 <= min <= max");
        }
        return new Material(
                positive(value.field("viscosityDefaultOpaque")),
                positive(value.field("viscosityDefaultTransparent")),
                viscosityMin,
                viscosityMax,
                finite(value.field("flowScaleBase"), "flowScaleBase"),
                finite(value.field("flowScaleViscosity"), "flowScaleViscosity"),
                flowMin,
                flowMax,
                finite(value.field("worldFlowBase"), "worldFlowBase"),
                positive(value.field("worldFlowViscosityBase")),
                finite(value.field("worldFlowViscosityFactor"), "worldFlowViscosityFactor"),
                worldMin,
                worldMax,
                unit(value.field("emissiveThreshold").decimal(), value.field("emissiveThreshold")),
                nonNegativeFloat(value.field("pulseStrengthEmissive"), "pulseStrengthEmissive"),
                nonNegativeFloat(value.field("pulseSpeedEmissive"), "pulseSpeedEmissive"),
                nonNegativeFloat(value.field("shimmerNonEmissive"), "shimmerNonEmissive"),
                nonNegativeFloat(value.field("causticsTranslucent"), "causticsTranslucent"),
                nonNegativeFloat(value.field("heatHazeEmissive"), "heatHazeEmissive"),
                unit(value.field("alphaThreshold").decimal(), value.field("alphaThreshold")),
                positiveFloat(value.field("animationFps"), "animationFps"));
    }

    private static Colors parseColors(StrictJson.JsonValue value) {
        value.requireOnly("deep", "mid", "light", "glint");
        return new Colors(
                value.field("deep").color(),
                value.field("mid").color(),
                value.field("light").color(),
                value.field("glint").color());
    }

    private static Rgb parseRgb(StrictJson.JsonValue value) {
        var items = value.array();
        if (items.size() != 3) {
            throw error(value, "colour must contain exactly 3 components");
        }
        return new Rgb(items.get(0).decimal(), items.get(1).decimal(), items.get(2).decimal());
    }

    private static ResourceLocation resource(StrictJson.JsonValue value) {
        String text = value.string();
        try {
            return ResourceLocation.parse(text);
        } catch (IllegalArgumentException invalid) {
            throw error(value, "invalid resource location '" + text + "'");
        }
    }

    private static void requireKind(StrictJson.JsonValue value, String expected) {
        String actual = value.field("kind").string();
        if (!expected.equals(actual)) {
            throw error(value.field("kind"), "expected kind '" + expected + "' but got '" + actual + "'");
        }
    }

    private static int textureAlpha(StrictJson.JsonValue value) {
        int alpha = value.integer();
        if (alpha < 0 || alpha > 255) {
            throw error(value, "texture alpha must be in [0, 255]");
        }
        return alpha;
    }

    private static float fogStart(StrictJson.JsonValue startValue, StrictJson.JsonValue endValue) {
        float start = startValue.decimal();
        float end = endValue.decimal();
        if (!Float.isFinite(start) || !Float.isFinite(end) || start < 0.0f || end <= start) {
            throw error(startValue, "fog fractions must satisfy 0 <= start < end");
        }
        return start;
    }

    private static float fogEnd(StrictJson.JsonValue startValue, StrictJson.JsonValue endValue) {
        float start = startValue.decimal();
        float end = endValue.decimal();
        if (!Float.isFinite(start) || !Float.isFinite(end) || start < 0.0f || end <= start) {
            throw error(endValue, "fog fractions must satisfy 0 <= start < end");
        }
        return end;
    }

    private static List<String> parseStringArray(StrictJson.JsonValue value) {
        List<String> result = new ArrayList<>();
        for (StrictJson.JsonValue item : value.array()) {
            String text = item.string();
            if (text.isEmpty()) {
                throw error(item, "token must not be empty");
            }
            result.add(text);
        }
        if (result.isEmpty()) {
            throw error(value, "token list must not be empty");
        }
        return List.copyOf(result);
    }

    private static float unit(float value, StrictJson.JsonValue source) {
        if (!Float.isFinite(value) || value < 0.0f || value > 1.0f) {
            throw error(source, "value must be finite and in [0, 1]");
        }
        return value;
    }

    private static float positive(StrictJson.JsonValue value) {
        return positiveFloat(value, value.path());
    }

    private static float positiveFloat(StrictJson.JsonValue value, String name) {
        float result = value.decimal();
        if (!Float.isFinite(result) || result <= 0.0f) {
            throw error(value, name + " must be finite and positive");
        }
        return result;
    }

    private static float nonNegativeFloat(StrictJson.JsonValue value, String name) {
        float result = value.decimal();
        if (!Float.isFinite(result) || result < 0.0f) {
            throw error(value, name + " must be finite and non-negative");
        }
        return result;
    }

    private static float finite(StrictJson.JsonValue value, String name) {
        float result = value.decimal();
        if (!Float.isFinite(result)) {
            throw error(value, name + " must be finite");
        }
        return result;
    }

    private static int nonNegativeInt(StrictJson.JsonValue value, String name) {
        int result = value.integer();
        if (result < 0) {
            throw error(value, name + " must be non-negative");
        }
        return result;
    }

    private static int positiveInt(StrictJson.JsonValue value, String name) {
        int result = value.integer();
        if (result <= 0) {
            throw error(value, name + " must be positive");
        }
        return result;
    }

    private static void requireUnit(float value, String name) {
        if (!Float.isFinite(value) || value < 0.0f || value > 1.0f) {
            throw new IllegalArgumentException(name + " must be finite and in [0, 1]");
        }
    }

    private static IllegalStateException error(StrictJson.JsonValue value, String detail) {
        return new IllegalStateException(
                "Invalid resource '" + value.resourceId() + "' at " + value.path() + ": " + detail);
    }
}
