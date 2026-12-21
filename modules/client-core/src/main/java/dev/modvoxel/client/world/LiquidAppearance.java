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
 * 任何液体的确定性视觉轮廓方块。配置文件源自已注册的 {@code BlockSettings.liquid()} 状态和方块 id：类水 id 获得凉爽的蓝色水材质，热
 * id（熔岩、岩浆、熔融、余烬、火、地狱）获得发光的橙色/黄色熔岩材质，所有其他液体 id 获得稳定的 HSV 派生的自定义液体调色板。渲染代码中没有硬编码具体的方块 id；未知模组流体自动接收动画程序帧、水下雾/色调和半透明渲染。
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

    /** 类似水的液体使用的共享图集组 ID。 */
    public static final ResourceLocation WATER_GROUP = ResourceLocation.of("modvoxel", "water");
    /** 热/熔岩类液体使用的共享图集组 ID。 */
    public static final ResourceLocation LAVA_GROUP = ResourceLocation.of("modvoxel", "lava");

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
        float emission = block.settings().lightEmission() / 15.0f;
        if (fluid != null) {
            emission = Math.max(emission, fluid.settings().lightEmission() / 15.0f);
        }
        LiquidAppearance base = create(id, kindOf(id), emission);
        return fluid == null ? base : applyFluid(base, fluid.settings());
    }

    /** 仅根据 id 构建配置文件；对于图集生成和测试很有用。 */
    public static LiquidAppearance forBlockId(ResourceLocation id) {
        Objects.requireNonNull(id, "id");
        Kind kind = kindOf(id);
        return create(id, kind, kind == Kind.LAVA ? 1.0f : 0.0f);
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
        float daylight = environment == null ? 1.0f : Math.max(0.0f, Math.min(1.0f, environment.daylight()));
        float passiveBrightness = 0.45f + 0.55f * daylight;
        float emissiveBrightness = 0.78f + 0.22f * daylight;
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
        return containsToken(path, "liquid") || containsToken(path, "fluid")
                || containsToken(path, "acid") || containsToken(path, "oil")
                || containsToken(path, "brew") || containsToken(path, "nectar");
    }

    private static Kind kindOf(ResourceLocation id) {
        String path = id.path().toLowerCase(Locale.ROOT);
        if (containsToken(path, "lava") || containsToken(path, "magma")
                || containsToken(path, "molten") || containsToken(path, "ember")
                || containsToken(path, "inferno") || containsToken(path, "pyro")) {
            return Kind.LAVA;
        }
        if (containsToken(path, "water") || containsToken(path, "river")
                || containsToken(path, "spring") || containsToken(path, "ocean")
                || containsToken(path, "sea")) {
            return Kind.WATER;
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
        float scale = 0.35f + 0.35f * density;
        float fogRed = clamp01((fogR * 0.65f + tintR * 0.35f) * scale);
        float fogGreen = clamp01((fogG * 0.65f + tintG * 0.35f) * scale);
        float fogBlue = clamp01((fogB * 0.65f + tintB * 0.35f) * scale);
        float fogEnd = clamp01(0.42f - 0.40f * density);
        fogEnd = Math.max(0.12f, Math.min(0.45f, fogEnd));
        float fogStart = fogEnd * 0.10f;
        float tintAlpha = Math.max(0.08f, Math.min(0.45f, 0.12f + density * 0.33f));
        boolean opaque = !settings.translucent()
                || base.opaque() || settings.lightEmission() >= 15;
        float alpha = opaque ? 1.0f : Math.min(base.alpha(), 0.62f);
        int textureAlpha = opaque ? 255 : base.textureAlpha();
        float emission = Math.max(base.emission(), settings.lightEmission() / 15.0f);
        int deepColor = base.deepColor();
        int midColor = base.midColor();
        int lightColor = base.lightColor();
        int glintColor = base.glintColor();
        if (base.kind() == Kind.CUSTOM) {
            int tint = settings.tint();
            deepColor = scaleColor(tint, 0.42f);
            midColor = tint;
            lightColor = lightenColor(tint, 0.58f);
            glintColor = lightenColor(tint, 0.84f);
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
                    0x2866AC, 0x4C97D6, 0xB2E0F6, 0xDFF4FF,
                    245, 0.62f, clampedSetting, clampedSetting >= 0.99f,
                    0.035f, 0.15f, 0.31f,
                    0.04f, 0.38f, 0.18f, 0.72f, true);
            case LAVA -> new LiquidAppearance(
                    id, kind,
                    0xA8240A, 0xEE5A0E, 0xFFD04A, 0xFFF2A0,
                    255, 1.0f, 1.0f, true,
                    0.52f, 0.105f, 0.02f,
                    0.012f, 0.18f, 0.30f, 0.95f, true);
            case CUSTOM -> custom(id, clampedSetting);
        };
    }

    private static LiquidAppearance custom(ResourceLocation id, float emission) {
        long seed = stableHash(id.toString());
        float hue = ((seed >>> 11) & 0xFFFF) / 65536.0f * 360.0f;
        float saturation = 0.56f + ((seed >>> 29) & 0xFF) / 255.0f * 0.24f;
        int deep = hsv(hue, Math.min(1.0f, saturation + 0.1f), 0.38f);
        int mid = hsv(hue, saturation, 0.62f);
        int light = hsv(hue, Math.max(0.2f, saturation - 0.18f), 0.92f);
        int glint = hsv((hue + 28.0f) % 360.0f, Math.max(0.12f, saturation - 0.35f), 1.0f);
        boolean glowing = emission >= 0.75f;
        float alpha = glowing ? 1.0f : 0.60f;
        int textureAlpha = glowing ? 255 : 246;
        float fr = ((deep >>> 16) & 0xFF) / 255.0f * 0.62f + 0.02f;
        float fg = ((deep >>> 8) & 0xFF) / 255.0f * 0.62f + 0.02f;
        float fb = (deep & 0xFF) / 255.0f * 0.62f + 0.03f;
        return new LiquidAppearance(
                id, Kind.CUSTOM, deep, mid, light, glint,
                textureAlpha, alpha, emission, glowing,
                fr, fg, fb,
                0.03f, 0.30f, 0.20f, glowing ? 0.92f : 0.82f, true);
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
