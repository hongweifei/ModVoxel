package dev.modvoxel.client.world;

import static dev.modvoxel.client.scene.ScalarMath.clamp01;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.scene.EnvironmentState;

import java.util.Locale;
import java.util.Objects;

/**
 * 任何液体的确定性视觉轮廓方块。轮廓颜色、透明度、雾和发射来自
 * {@code modvoxel:world/liquid/{water,lava,custom}.json}，流体元数据投影来自
 * {@code modvoxel:world/liquid/rules.json}；代码只保留分类、调色算法和结果校验。
 *
 * <p>类水 id 获得凉爽的蓝色水材质，热/熔岩类 id 获得发光的橙色/黄色熔岩材质，所有其他液体 id
 * 获得稳定的 HSV 派生的自定义液体调色板。渲染代码中没有硬编码的具体方块 id；未知模组流体自动
 * 接收动画程序帧、水下雾/色调和半透明渲染。</p>
 */
public record LiquidAppearance(
        ResourceLocation id,
        Kind kind,
        int deepColor,
        int midColor,
        int lightColor,
        int glintColor,
        int textureAlpha,
        float alpha,
        float emission,
        boolean opaque,
        float fogRed,
        float fogGreen,
        float fogBlue,
        float fogStartFraction,
        float fogEndFraction,
        float tintAlpha,
        float ambientScale,
        boolean hideSky) {

    /** 广泛的液体视觉家族。 */
    public enum Kind {
        WATER,
        LAVA,
        CUSTOM
    }

    private static final LiquidConfig CONFIG = LiquidConfig.get();
    private static final LiquidConfig.Water WATER = CONFIG.water();
    private static final LiquidConfig.Lava LAVA = CONFIG.lava();
    private static final LiquidConfig.Custom CUSTOM = CONFIG.custom();
    private static final LiquidConfig.FluidProjection PROJECTION = CONFIG.fluidProjection();
    private static final LiquidConfig.KindTokens KIND_TOKENS = CONFIG.kindTokens();

    /** 类似水的液体使用的共享图集组 ID。 */
    public static final ResourceLocation WATER_GROUP = WATER.groupId();
    /** 热/熔岩类液体使用的共享图集组 ID。 */
    public static final ResourceLocation LAVA_GROUP = LAVA.groupId();

    public LiquidAppearance {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        if (!Float.isFinite(alpha) || alpha < 0.0f || alpha > 1.0f) {
            throw new IllegalArgumentException("Liquid alpha must be in [0, 1]");
        }
        if (!Float.isFinite(emission) || emission < 0.0f || emission > 1.0f) {
            throw new IllegalArgumentException("Liquid emission must be in [0, 1]");
        }
        if (!Float.isFinite(fogStartFraction) || !Float.isFinite(fogEndFraction)
                || fogStartFraction < 0.0f || fogEndFraction <= fogStartFraction) {
            throw new IllegalArgumentException("Liquid fog fractions must satisfy 0 <= start < end");
        }
        if (!Float.isFinite(tintAlpha) || tintAlpha < 0.0f || tintAlpha > 1.0f) {
            throw new IllegalArgumentException("Liquid tint alpha must be in [0, 1]");
        }
        if (!Float.isFinite(ambientScale) || ambientScale <= 0.0f) {
            throw new IllegalArgumentException("Liquid ambient scale must be finite and positive");
        }
    }

    /** 为已注册液体方块构建配置文件，包括其发光设置。 */
    public static LiquidAppearance forBlock(Block block, ResourceLocation id) {
        return forBlock(block, null, id);
    }

    /**
     * 为已注册的液体方块及其可选的 {@link Fluid} 元数据构建配置文件。流体雾颜色/密度、色调、半透明度和光发射会覆盖 id 派生的默认值，而程序图集调色板和热水/水分类保持稳定。
     */
    public static LiquidAppearance forBlock(Block block, Fluid fluid, ResourceLocation id) {
        Objects.requireNonNull(block, "block");
        Objects.requireNonNull(id, "id");
        float divisor = PROJECTION.lightEmissionDivisor();
        float emission = block.settings().lightEmission() / divisor;
        if (fluid != null) {
            emission = Math.max(emission, fluid.settings().lightEmission() / divisor);
        }
        LiquidAppearance base = create(id, kindOf(id), emission);
        return fluid == null ? base : applyFluid(base, fluid.settings());
    }

    /** 仅根据 id 构建配置文件；对于图集生成和测试很有用。 */
    public static LiquidAppearance forBlockId(ResourceLocation id) {
        Objects.requireNonNull(id, "id");
        Kind kind = kindOf(id);
        return create(id, kind, kind == Kind.LAVA ? LAVA.emission() : 0.0f);
    }

    /** 查找与液体方块 id 关联的流体，或者当未注册流体时查找 null。 */
    public static Fluid findFluid(Registry<Fluid> fluids, ResourceLocation blockId) {
        if (fluids == null || blockId == null) {
            return null;
        }
        for (Fluid fluid : fluids.values()) {
            if (fluid.block().equals(blockId)) {
                return fluid;
            }
        }
        return null;
    }

    /** 图集组由具有相同视觉材料的所有液体方块共享。 */
    public ResourceLocation groupId() {
        return switch (kind) {
            case WATER -> WATER_GROUP;
            case LAVA -> LAVA_GROUP;
            case CUSTOM -> id;
        };
    }

    /** 适用于熔岩等热/发射液体。 */
    public boolean hot() {
        return kind == Kind.LAVA;
    }

    /** 流体当前环境日光的雾颜色。 */
    public EnvironmentState.Color fogColor(EnvironmentState environment) {
        float daylight = environment == null ? PROJECTION.fogDaylightDefault()
                : Math.max(0.0f, Math.min(1.0f, environment.daylight()));
        float passiveBrightness = PROJECTION.fogPassiveBase()
                + PROJECTION.fogPassiveDaylight() * daylight;
        float emissiveBrightness = PROJECTION.fogEmissiveBase()
                + PROJECTION.fogEmissiveDaylight() * daylight;
        float glow = clamp01(emission);
        float brightness = passiveBrightness + (emissiveBrightness - passiveBrightness) * glow;
        return new EnvironmentState.Color(
                clamp01(fogRed * brightness),
                clamp01(fogGreen * brightness),
                clamp01(fogBlue * brightness));
    }

    /** 当没有方块注册表可用时，液体帧的命名启发式。 */
    public static boolean isLiquidLikeId(ResourceLocation id) {
        Objects.requireNonNull(id, "id");
        String path = id.path().toLowerCase(Locale.ROOT);
        if (kindOf(id) != Kind.CUSTOM) {
            return true;
        }
        for (String token : KIND_TOKENS.liquidLike()) {
            if (containsToken(path, token)) {
                return true;
            }
        }
        return false;
    }

    private static Kind kindOf(ResourceLocation id) {
        String path = id.path().toLowerCase(Locale.ROOT);
        for (String token : KIND_TOKENS.lava()) {
            if (containsToken(path, token)) {
                return Kind.LAVA;
            }
        }
        for (String token : KIND_TOKENS.water()) {
            if (containsToken(path, token)) {
                return Kind.WATER;
            }
        }
        return Kind.CUSTOM;
    }

    private static boolean containsToken(String path, String token) {
        return path.equals(token) || path.startsWith(token + "_") || path.endsWith("_" + token)
                || path.contains("_" + token + "_") || path.contains(token + "/")
                || path.endsWith("/" + token);
    }

    private static LiquidAppearance applyFluid(LiquidAppearance base, FluidSettings settings) {
        float fogR = ((settings.fogColor() >>> 16) & 0xFF) / 255.0f;
        float fogG = ((settings.fogColor() >>> 8) & 0xFF) / 255.0f;
        float fogB = (settings.fogColor() & 0xFF) / 255.0f;
        float tintR = ((settings.tint() >>> 16) & 0xFF) / 255.0f;
        float tintG = ((settings.tint() >>> 8) & 0xFF) / 255.0f;
        float tintB = (settings.tint() & 0xFF) / 255.0f;
        float density = (float) Math.max(0.0, Math.min(1.0, settings.fogDensity()));
        float scale = PROJECTION.densityScaleBase() + PROJECTION.densityScaleFactor() * density;
        float fogRed = clamp01((fogR * PROJECTION.fogColorWeight()
                + tintR * PROJECTION.tintWeight()) * scale);
        float fogGreen = clamp01((fogG * PROJECTION.fogColorWeight()
                + tintG * PROJECTION.tintWeight()) * scale);
        float fogBlue = clamp01((fogB * PROJECTION.fogColorWeight()
                + tintB * PROJECTION.tintWeight()) * scale);
        float fogEnd = clamp01(PROJECTION.fogEndBase() - PROJECTION.fogEndDensity() * density);
        fogEnd = Math.max(PROJECTION.fogEndMin(), Math.min(PROJECTION.fogEndMax(), fogEnd));
        float fogStart = fogEnd * PROJECTION.fogStartFactor();
        float tintAlpha = Math.max(PROJECTION.tintMin(), Math.min(PROJECTION.tintMax(),
                PROJECTION.tintBase() + density * PROJECTION.tintDensity()));
        boolean opaque = !settings.translucent()
                || base.opaque() || settings.lightEmission() >= PROJECTION.lightEmissionDivisor();
        float alpha = opaque ? PROJECTION.opaqueAlpha()
                : Math.min(base.alpha(), PROJECTION.translucentMaxAlpha());
        int textureAlpha = opaque ? PROJECTION.opaqueTextureAlpha() : base.textureAlpha();
        float emission = Math.max(base.emission(),
                settings.lightEmission() / PROJECTION.lightEmissionDivisor());
        int deepColor = base.deepColor();
        int midColor = base.midColor();
        int lightColor = base.lightColor();
        int glintColor = base.glintColor();
        if (base.kind() == Kind.CUSTOM) {
            int tint = settings.tint();
            deepColor = scaleColor(tint, PROJECTION.customDeepScale());
            midColor = tint;
            lightColor = lightenColor(tint, PROJECTION.customLightAmount());
            glintColor = lightenColor(tint, PROJECTION.customGlintAmount());
        }
        return new LiquidAppearance(
                base.id(),
                base.kind(),
                deepColor,
                midColor,
                lightColor,
                glintColor,
                textureAlpha,
                alpha,
                emission,
                opaque,
                fogRed,
                fogGreen,
                fogBlue,
                fogStart,
                fogEnd,
                tintAlpha,
                base.ambientScale(),
                base.hideSky());
    }

    private static LiquidAppearance create(ResourceLocation id, Kind kind, float settingEmission) {
        float clampedSetting = Math.max(0.0f, Math.min(1.0f, settingEmission));
        return switch (kind) {
            case WATER -> new LiquidAppearance(
                    id, kind,
                    WATER.colors().deep(), WATER.colors().mid(),
                    WATER.colors().light(), WATER.colors().glint(),
                    WATER.textureAlpha(), WATER.alpha(),
                    clampedSetting, clampedSetting >= WATER.opaqueEmissionThreshold(),
                    WATER.fogColor().red(), WATER.fogColor().green(), WATER.fogColor().blue(),
                    WATER.fogStartFraction(), WATER.fogEndFraction(),
                    WATER.tintAlpha(), WATER.ambientScale(), WATER.hideSky());
            case LAVA -> new LiquidAppearance(
                    id, kind,
                    LAVA.colors().deep(), LAVA.colors().mid(),
                    LAVA.colors().light(), LAVA.colors().glint(),
                    LAVA.textureAlpha(), LAVA.alpha(), LAVA.emission(), LAVA.opaque(),
                    LAVA.fogColor().red(), LAVA.fogColor().green(), LAVA.fogColor().blue(),
                    LAVA.fogStartFraction(), LAVA.fogEndFraction(),
                    LAVA.tintAlpha(), LAVA.ambientScale(), LAVA.hideSky());
            case CUSTOM -> custom(id, clampedSetting);
        };
    }

    private static LiquidAppearance custom(ResourceLocation id, float emission) {
        LiquidConfig.Custom config = CUSTOM;
        long seed = stableHash(id.toString());
        float hue = ((seed >>> config.hueShift()) & config.hueMask())
                / config.hueDivisor() * config.hueRange();
        float saturation = config.saturationBase()
                + ((seed >>> config.saturationShift()) & config.saturationMask())
                / config.saturationDivisor() * config.saturationRange();
        int deep = hsvColor(config.deep(), hue, saturation);
        int mid = hsvColor(config.mid(), hue, saturation);
        int light = hsvColor(config.light(), hue, saturation);
        int glint = hsvColor(config.glint(), hue, saturation);
        boolean glowing = emission >= config.glowThreshold();
        float alpha = glowing ? config.alphaGlowing() : config.alphaNormal();
        int textureAlpha = glowing ? config.textureAlphaGlowing() : config.textureAlphaNormal();
        float fr = ((deep >>> 16) & 0xFF) / 255.0f * config.fogRedScale() + config.fogRedOffset();
        float fg = ((deep >>> 8) & 0xFF) / 255.0f * config.fogGreenScale() + config.fogGreenOffset();
        float fb = (deep & 0xFF) / 255.0f * config.fogBlueScale() + config.fogBlueOffset();
        return new LiquidAppearance(
                id, Kind.CUSTOM, deep, mid, light, glint,
                textureAlpha, alpha, emission, glowing,
                fr, fg, fb,
                config.fogStartFraction(), config.fogEndFraction(), config.tintAlpha(),
                glowing ? config.ambientScaleGlowing() : config.ambientScaleNormal(),
                config.hideSky());
    }

    private static int hsvColor(LiquidConfig.HsvColor spec, float hue, float saturation) {
        float actualSaturation = Math.max(spec.saturationMin(),
                Math.min(spec.saturationMax(), saturation + spec.saturationOffset()));
        return hsv(hue + spec.hueOffset(), actualSaturation, spec.value());
    }

    private static long stableHash(String value) {
        long hash = 0xcbf29ce484222325L;
        for (int index = 0; index < value.length(); index++) {
            hash ^= value.charAt(index);
            hash *= 0x100000001b3L;
        }
        hash ^= hash >>> 33;
        hash *= 0xff51afd7ed558ccdL;
        hash ^= hash >>> 33;
        return hash;
    }

    private static int hsv(float hue, float saturation, float value) {
        float h = ((hue % 360.0f) + 360.0f) % 360.0f / 60.0f;
        int sector = (int) Math.floor(h) % 6;
        float f = h - (float) Math.floor(h);
        float p = value * (1.0f - saturation);
        float q = value * (1.0f - saturation * f);
        float t = value * (1.0f - saturation * (1.0f - f));
        float r;
        float g;
        float b;
        switch (sector) {
            case 0 -> { r = value; g = t; b = p; }
            case 1 -> { r = q; g = value; b = p; }
            case 2 -> { r = p; g = value; b = t; }
            case 3 -> { r = p; g = q; b = value; }
            case 4 -> { r = t; g = p; b = value; }
            default -> { r = value; g = p; b = q; }
        }
        int red = Math.round(clamp01(r) * 255.0f);
        int green = Math.round(clamp01(g) * 255.0f);
        int blue = Math.round(clamp01(b) * 255.0f);
        return (red << 16) | (green << 8) | blue;
    }

    private static int scaleColor(int rgb, float scale) {
        int red = Math.round(((rgb >>> 16) & 0xFF) * scale);
        int green = Math.round(((rgb >>> 8) & 0xFF) * scale);
        int blue = Math.round((rgb & 0xFF) * scale);
        return (Math.min(255, red) << 16) | (Math.min(255, green) << 8) | Math.min(255, blue);
    }

    private static int lightenColor(int rgb, float amount) {
        int red = (rgb >>> 16) & 0xFF;
        int green = (rgb >>> 8) & 0xFF;
        int blue = rgb & 0xFF;
        int r = Math.round(red + (255 - red) * amount);
        int g = Math.round(green + (255 - green) * amount);
        int b = Math.round(blue + (255 - blue) * amount);
        return (r << 16) | (g << 8) | b;
    }

}
