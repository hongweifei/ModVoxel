package dev.modvoxel.client.scene;

import dev.modvoxel.client.resource.StrictJson;

/**
 * 环境、天空、雾、水下与天空 HUD 的只读视觉参数快照。
 *
 * <p>数据从 {@code modvoxel:visual/environment.json} 一次性加载；时间周期、日/夜/黎明/黄昏调色板、
 * 光照曲线、水下基础雾/混合深度、天空光盘几何和星空种子全部由资源定义，代码只保留确定性计算。</p>
 */
public final class EnvironmentConfig {

    public static final String RESOURCE = "modvoxel:visual/environment.json";

    private static final EnvironmentConfig INSTANCE = load();

    /** 归一化 RGB 颜色分量（0..1）。 */
    public record Rgb(float red, float green, float blue) {
        public Rgb {
            if (!unit(red) || !unit(green) || !unit(blue)) {
                throw new IllegalArgumentException("RGB components must be finite and in [0, 1]");
            }
        }
    }

    /** 一天中关键时刻的归一化时间。 */
    public record Times(float dawn, float day, float dusk, float night) {
    }

    /** 白天系数曲线。 */
    public record DaylightCurve(float floor, float range, float smoothMin, float smoothMax) {
    }

    /** 带暮光混合的颜色曲线。 */
    public record TwilightCurve(
            float daySmoothMin,
            float daySmoothMax,
            float twilightElevationRange,
            float twilightMax) {
    }

    /** 太阳色温曲线。 */
    public record SunCurve(float daySmoothMin, float daySmoothMax) {
    }

    /** 星星可见度曲线。 */
    public record StarCurve(float offset, float divisor) {
    }

    /** 天空、雾与天体调色板。 */
    public record Sky(
            Rgb nightSky,
            Rgb daySky,
            Rgb twilightSky,
            Rgb nightFog,
            Rgb dayFog,
            Rgb twilightFog,
            Rgb warmSun,
            Rgb highSun,
            Rgb moon,
            float sunDirectionZ,
            DaylightCurve daylight,
            TwilightCurve skyColor,
            TwilightCurve fogColor,
            SunCurve sunColor,
            StarCurve starVisibility) {
    }

    /** 非浸没水下状态参数。 */
    public record UnderwaterNone(
            boolean underwater,
            float fogStartFraction,
            float fogEndFraction,
            float tintAlpha,
            float ambientScale,
            boolean hideSky,
            float strength) {
    }

    /** 水下混合与 HUD 派生参数。 */
    public record Underwater(
            Rgb surfaceFog,
            float surfaceBlendDepth,
            UnderwaterNone none,
            float hudTintScale,
            float hudEdgeScale) {
    }

    /** 天空 HUD 的星星、太阳、月亮几何与颜色参数。 */
    public record SkyHud(
            float starVisibilityThreshold,
            long starSeed,
            int starCount,
            float starHeightFraction,
            float starSizeMin,
            float starSizeRange,
            float starAlphaMin,
            float starAlphaRange,
            Rgb starColor,
            float celestialCutoffY,
            float sunVisibilityRange,
            float sunRadiusFraction,
            float sunAlpha,
            int sunSegments,
            float moonVisibilityRange,
            float moonRadiusFraction,
            float moonAlpha,
            int moonSegments,
            float[] moonShadowOffset,
            float moonShadowRadiusFraction,
            float moonShadowAlpha,
            int moonShadowSegments,
            float celestialDistanceFraction,
            float projectionMinW,
            float projectionNdcLimit) {
        public SkyHud {
            moonShadowOffset = moonShadowOffset.clone();
        }

        @Override
        public float[] moonShadowOffset() {
            return moonShadowOffset.clone();
        }

        public float shadowOffsetX() {
            return moonShadowOffset[0];
        }

        public float shadowOffsetY() {
            return moonShadowOffset[1];
        }

        public float shadowOffsetZ() {
            return moonShadowOffset[2];
        }
    }

    private final long dayLengthTicks;
    private final Times times;
    private final Sky sky;
    private final Underwater underwater;
    private final SkyHud skyHud;

    private EnvironmentConfig(
            long dayLengthTicks,
            Times times,
            Sky sky,
            Underwater underwater,
            SkyHud skyHud) {
        this.dayLengthTicks = dayLengthTicks;
        this.times = times;
        this.sky = sky;
        this.underwater = underwater;
        this.skyHud = skyHud;
    }

    public static EnvironmentConfig get() {
        return INSTANCE;
    }

    public long dayLengthTicks() {
        return dayLengthTicks;
    }

    public Times times() {
        return times;
    }

    public Sky sky() {
        return sky;
    }

    public Underwater underwater() {
        return underwater;
    }

    public SkyHud skyHud() {
        return skyHud;
    }

    private static EnvironmentConfig load() {
        StrictJson.JsonValue root = StrictJson.load(RESOURCE);
        root.requireOnly("dayLengthTicks", "times", "sky", "underwater", "skyHud");
        long dayLengthTicks = root.field("dayLengthTicks").longValue();
        if (dayLengthTicks <= 0) {
            throw error(root.field("dayLengthTicks"), "dayLengthTicks must be positive");
        }
        Times times = parseTimes(root.field("times"));
        Sky sky = parseSky(root.field("sky"));
        Underwater underwater = parseUnderwater(root.field("underwater"));
        SkyHud skyHud = parseSkyHud(root.field("skyHud"));
        return new EnvironmentConfig(dayLengthTicks, times, sky, underwater, skyHud);
    }

    private static Times parseTimes(StrictJson.JsonValue value) {
        value.requireOnly("dawn", "day", "dusk", "night");
        return new Times(
                value.field("dawn").decimal(),
                value.field("day").decimal(),
                value.field("dusk").decimal(),
                value.field("night").decimal());
    }

    private static Sky parseSky(StrictJson.JsonValue value) {
        value.requireOnly(
                "nightSky", "daySky", "twilightSky", "nightFog", "dayFog", "twilightFog",
                "warmSun", "highSun", "moon", "sunDirectionZ", "daylight", "skyColor",
                "fogColor", "sunColor", "starVisibility");
        float sunDirectionZ = value.field("sunDirectionZ").decimal();
        if (!Float.isFinite(sunDirectionZ)) {
            throw error(value.field("sunDirectionZ"), "sunDirectionZ must be finite");
        }
        StrictJson.JsonValue daylight = value.field("daylight");
        daylight.requireOnly("floor", "range", "smoothMin", "smoothMax");
        float daylightFloor = nonNegative(daylight.field("floor"), "floor");
        float daylightRange = nonNegative(daylight.field("range"), "range");
        float daylightMin = daylight.field("smoothMin").decimal();
        float daylightMax = daylight.field("smoothMax").decimal();
        requireIncreasing(daylightMin, daylightMax, daylight, "daylight");
        StrictJson.JsonValue skyCurve = value.field("skyColor");
        skyCurve.requireOnly("daySmoothMin", "daySmoothMax", "twilightElevationRange", "twilightMax");
        StrictJson.JsonValue fogCurve = value.field("fogColor");
        fogCurve.requireOnly("daySmoothMin", "daySmoothMax", "twilightElevationRange", "twilightMax");
        StrictJson.JsonValue sunCurve = value.field("sunColor");
        sunCurve.requireOnly("daySmoothMin", "daySmoothMax");
        float sunMin = sunCurve.field("daySmoothMin").decimal();
        float sunMax = sunCurve.field("daySmoothMax").decimal();
        requireIncreasing(sunMin, sunMax, sunCurve, "sunColor");
        StrictJson.JsonValue starCurve = value.field("starVisibility");
        starCurve.requireOnly("offset", "divisor");
        float starDivisor = positiveFloat(starCurve.field("divisor"), "divisor");
        return new Sky(
                parseRgb(value.field("nightSky")),
                parseRgb(value.field("daySky")),
                parseRgb(value.field("twilightSky")),
                parseRgb(value.field("nightFog")),
                parseRgb(value.field("dayFog")),
                parseRgb(value.field("twilightFog")),
                parseRgb(value.field("warmSun")),
                parseRgb(value.field("highSun")),
                parseRgb(value.field("moon")),
                sunDirectionZ,
                new DaylightCurve(daylightFloor, daylightRange, daylightMin, daylightMax),
                parseTwilight(skyCurve),
                parseTwilight(fogCurve),
                new SunCurve(sunMin, sunMax),
                new StarCurve(
                        starCurve.field("offset").decimal(),
                        starDivisor));
    }

    private static TwilightCurve parseTwilight(StrictJson.JsonValue value) {
        float dayMin = value.field("daySmoothMin").decimal();
        float dayMax = value.field("daySmoothMax").decimal();
        requireIncreasing(dayMin, dayMax, value, "twilight day smooth bounds");
        float range = positiveFloat(value.field("twilightElevationRange"), "twilightElevationRange");
        float twilightMax = value.field("twilightMax").decimal();
        requireUnit(twilightMax, value.field("twilightMax"), "twilightMax");
        return new TwilightCurve(dayMin, dayMax, range, twilightMax);
    }

    private static Underwater parseUnderwater(StrictJson.JsonValue value) {
        value.requireOnly("surfaceFog", "surfaceBlendDepth", "none", "hudTintScale", "hudEdgeScale");
        Rgb surfaceFog = parseRgb(value.field("surfaceFog"));
        float blendDepth = value.field("surfaceBlendDepth").decimal();
        if (!Float.isFinite(blendDepth) || blendDepth <= 0.0f) {
            throw error(value.field("surfaceBlendDepth"), "surfaceBlendDepth must be finite and positive");
        }
        StrictJson.JsonValue none = value.field("none");
        none.requireOnly(
                "underwater", "fogStartFraction", "fogEndFraction", "tintAlpha",
                "ambientScale", "hideSky", "strength");
        boolean noneUnderwater = none.field("underwater").bool();
        float fogStart = none.field("fogStartFraction").decimal();
        float fogEnd = none.field("fogEndFraction").decimal();
        float tintAlpha = none.field("tintAlpha").decimal();
        float ambientScale = none.field("ambientScale").decimal();
        boolean hideSky = none.field("hideSky").bool();
        float strength = none.field("strength").decimal();
        if (noneUnderwater) {
            throw error(none.field("underwater"), "NONE underwater state must not be submerged");
        }
        if (!Float.isFinite(fogStart) || !Float.isFinite(fogEnd)
                || fogStart < 0.0f || fogEnd <= fogStart) {
            throw error(none, "fog fractions must satisfy 0 <= start < end");
        }
        requireUnit(tintAlpha, none.field("tintAlpha"), "tintAlpha");
        if (!Float.isFinite(ambientScale) || ambientScale <= 0.0f) {
            throw error(none.field("ambientScale"), "ambientScale must be finite and positive");
        }
        requireUnit(strength, none.field("strength"), "strength");
        if (strength != 0.0f) {
            throw error(none.field("strength"), "non-submerged underwater state must have zero strength");
        }
        float hudTintScale = value.field("hudTintScale").decimal();
        float hudEdgeScale = value.field("hudEdgeScale").decimal();
        if (!Float.isFinite(hudTintScale) || !Float.isFinite(hudEdgeScale)) {
            throw error(value, "HUD tint scales must be finite");
        }
        return new Underwater(
                surfaceFog,
                blendDepth,
                new UnderwaterNone(noneUnderwater, fogStart, fogEnd, tintAlpha, ambientScale, hideSky, strength),
                hudTintScale,
                hudEdgeScale);
    }

    private static SkyHud parseSkyHud(StrictJson.JsonValue value) {
        value.requireOnly(
                "starVisibilityThreshold", "starSeed", "starCount", "starHeightFraction",
                "starSizeMin", "starSizeRange", "starAlphaMin", "starAlphaRange", "starColor",
                "celestialCutoffY", "sunVisibilityRange", "sunRadiusFraction", "sunAlpha",
                "sunSegments", "moonVisibilityRange", "moonRadiusFraction", "moonAlpha",
                "moonSegments", "moonShadowOffset", "moonShadowRadiusFraction",
                "moonShadowAlpha", "moonShadowSegments", "celestialDistanceFraction",
                "projectionMinW", "projectionNdcLimit");
        int starCount = positiveInt(value.field("starCount"), "starCount");
        int sunSegments = positiveInt(value.field("sunSegments"), "sunSegments");
        int moonSegments = positiveInt(value.field("moonSegments"), "moonSegments");
        int moonShadowSegments = positiveInt(value.field("moonShadowSegments"), "moonShadowSegments");
        float sunVisibilityRange = positiveFloat(value.field("sunVisibilityRange"), "sunVisibilityRange");
        float moonVisibilityRange = positiveFloat(value.field("moonVisibilityRange"), "moonVisibilityRange");
        float projectionMinW = positiveFloat(value.field("projectionMinW"), "projectionMinW");
        float projectionNdcLimit = positiveFloat(value.field("projectionNdcLimit"), "projectionNdcLimit");
        float starVisibilityThreshold = value.field("starVisibilityThreshold").decimal();
        requireUnit(starVisibilityThreshold, value.field("starVisibilityThreshold"), "starVisibilityThreshold");
        float starHeightFraction = value.field("starHeightFraction").decimal();
        requireUnit(starHeightFraction, value.field("starHeightFraction"), "starHeightFraction");
        float starSizeMin = positiveFloat(value.field("starSizeMin"), "starSizeMin");
        float starSizeRange = nonNegative(value.field("starSizeRange"), "starSizeRange");
        float starAlphaMin = value.field("starAlphaMin").decimal();
        requireUnit(starAlphaMin, value.field("starAlphaMin"), "starAlphaMin");
        float starAlphaRange = nonNegative(value.field("starAlphaRange"), "starAlphaRange");
        float sunRadiusFraction = positiveFloat(value.field("sunRadiusFraction"), "sunRadiusFraction");
        float sunAlpha = value.field("sunAlpha").decimal();
        requireUnit(sunAlpha, value.field("sunAlpha"), "sunAlpha");
        float moonRadiusFraction = positiveFloat(value.field("moonRadiusFraction"), "moonRadiusFraction");
        float moonAlpha = value.field("moonAlpha").decimal();
        requireUnit(moonAlpha, value.field("moonAlpha"), "moonAlpha");
        float moonShadowRadiusFraction = positiveFloat(
                value.field("moonShadowRadiusFraction"), "moonShadowRadiusFraction");
        float moonShadowAlpha = value.field("moonShadowAlpha").decimal();
        requireUnit(moonShadowAlpha, value.field("moonShadowAlpha"), "moonShadowAlpha");
        float celestialDistanceFraction = positiveFloat(
                value.field("celestialDistanceFraction"), "celestialDistanceFraction");
        return new SkyHud(
                starVisibilityThreshold,
                value.field("starSeed").longValue(),
                starCount,
                starHeightFraction,
                starSizeMin,
                starSizeRange,
                starAlphaMin,
                starAlphaRange,
                parseRgb(value.field("starColor")),
                value.field("celestialCutoffY").decimal(),
                sunVisibilityRange,
                sunRadiusFraction,
                sunAlpha,
                sunSegments,
                moonVisibilityRange,
                moonRadiusFraction,
                moonAlpha,
                moonSegments,
                parseFloatTriple(value.field("moonShadowOffset")),
                moonShadowRadiusFraction,
                moonShadowAlpha,
                moonShadowSegments,
                celestialDistanceFraction,
                projectionMinW,
                projectionNdcLimit);
    }

    private static Rgb parseRgb(StrictJson.JsonValue value) {
        var items = value.array();
        if (items.size() != 3) {
            throw error(value, "colour must contain exactly 3 components");
        }
        return new Rgb(items.get(0).decimal(), items.get(1).decimal(), items.get(2).decimal());
    }

    private static float[] parseFloatTriple(StrictJson.JsonValue value) {
        var items = value.array();
        if (items.size() != 3) {
            throw error(value, "vector must contain exactly 3 components");
        }
        return new float[] {items.get(0).decimal(), items.get(1).decimal(), items.get(2).decimal()};
    }

    private static int positiveInt(StrictJson.JsonValue value, String field) {
        int result = value.integer();
        if (result <= 0) {
            throw error(value, field + " must be positive");
        }
        return result;
    }

    private static float positiveFloat(StrictJson.JsonValue value, String field) {
        float result = value.decimal();
        if (!Float.isFinite(result) || result <= 0.0f) {
            throw error(value, field + " must be finite and positive");
        }
        return result;
    }

    private static float nonNegative(StrictJson.JsonValue value, String field) {
        float result = value.decimal();
        if (!Float.isFinite(result) || result < 0.0f) {
            throw error(value, field + " must be finite and non-negative");
        }
        return result;
    }

    private static void requireIncreasing(
            float min, float max, StrictJson.JsonValue value, String field) {
        if (!Float.isFinite(min) || !Float.isFinite(max) || max <= min) {
            throw error(value, field + " bounds must satisfy min < max");
        }
    }

    private static void requireUnit(float value, StrictJson.JsonValue source, String field) {
        if (!Float.isFinite(value) || value < 0.0f || value > 1.0f) {
            throw error(source, field + " must be finite and in [0, 1]");
        }
    }

    private static boolean unit(float value) {
        return Float.isFinite(value) && value >= 0.0f && value <= 1.0f;
    }

    private static IllegalStateException error(StrictJson.JsonValue value, String detail) {
        return new IllegalStateException(
                "Invalid resource '" + value.resourceId() + "' at " + value.path() + ": " + detail);
    }
}
