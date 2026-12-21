package dev.modvoxel.client.scene;

import static dev.modvoxel.client.scene.ScalarMath.clamp01;
import static dev.modvoxel.client.scene.ScalarMath.lerp;

import dev.modvoxel.client.world.LiquidAppearance;

/**
 * 来自相机视角和当前环境的不可变水下视图状态。所有客户端共享该视图状态，帧会话通过
 * {@code FrameSession.setUnderwater} 显式应用。
 *
 * <p>值由活动的 {@link LiquidAppearance}（水、熔岩或模组流体）及
 * {@code modvoxel:visual/environment.json} 的基础水下参数驱动，不依赖硬编码的水常数。使用
 * {@link #of(EnvironmentState, LiquidViewState)} 从活动液体视图导出状态。</p>
 */
public final class UnderwaterState {

    private static final EnvironmentConfig.Underwater CONFIG = EnvironmentConfig.get().underwater();
    private static final EnvironmentState.Color SURFACE_FOG = color(CONFIG.surfaceFog());

    /** 无水下效果。 */
    public static final UnderwaterState NONE = createNone(CONFIG.none());

    private final boolean underwater;
    private final EnvironmentState.Color fogColor;
    private final float fogStartFraction;
    private final float fogEndFraction;
    private final float tintAlpha;
    private final float ambientScale;
    private final boolean hideSky;
    private final float strength;

    private UnderwaterState(
            boolean underwater,
            EnvironmentState.Color fogColor,
            float fogStartFraction,
            float fogEndFraction,
            float tintAlpha,
            float ambientScale,
            boolean hideSky,
            float strength) {
        if (fogColor == null) {
            throw new IllegalArgumentException("fogColor must not be null");
        }
        if (!Float.isFinite(fogStartFraction) || !Float.isFinite(fogEndFraction)
                || fogStartFraction < 0.0f || fogEndFraction <= fogStartFraction) {
            throw new IllegalArgumentException("Underwater fog fractions must satisfy 0 <= start < end");
        }
        if (!Float.isFinite(tintAlpha) || tintAlpha < 0.0f || tintAlpha > 1.0f) {
            throw new IllegalArgumentException("Underwater tintAlpha must be in [0, 1]");
        }
        if (!Float.isFinite(ambientScale) || ambientScale <= 0.0f) {
            throw new IllegalArgumentException("Underwater ambientScale must be finite and positive");
        }
        if (!Float.isFinite(strength) || strength < 0.0f || strength > 1.0f) {
            throw new IllegalArgumentException("Underwater strength must be in [0, 1]");
        }
        if (!underwater && strength != 0.0f) {
            throw new IllegalArgumentException("Non-submerged underwater state must have zero strength");
        }
        this.underwater = underwater;
        this.fogColor = fogColor;
        this.fogStartFraction = fogStartFraction;
        this.fogEndFraction = fogEndFraction;
        this.tintAlpha = tintAlpha;
        this.ambientScale = ambientScale;
        this.hideSky = hideSky;
        this.strength = strength;
    }

    /**
     * 从活动液体视图构建水下状态。雾的颜色、密度、色调和天空处理来自活动的流体配置文件；强度平滑地混合表面以下第一个 {@link LiquidViewState#SURFACE_BLEND_DEPTH} 方块的效果。
     */
    public static UnderwaterState of(EnvironmentState environment, LiquidViewState liquid) {
        if (liquid == null || !liquid.submerged() || liquid.strength() <= 0.0f) {
            return NONE;
        }
        return fromAppearance(environment, liquid.appearance(), liquid.strength());
    }

    /** 从锁存液体外观与平滑后的有效强度构建状态。 */
    static UnderwaterState fromAppearance(
            EnvironmentState environment,
            LiquidAppearance appearance,
            float strength) {
        if (appearance == null || !Float.isFinite(strength) || strength <= 0.0f) {
            return NONE;
        }
        float clampedStrength = Math.min(1.0f, strength);
        EnvironmentState.Color fullFog = appearance.fogColor(environment);
        float fogRed = lerp(SURFACE_FOG.red(), fullFog.red(), clampedStrength);
        float fogGreen = lerp(SURFACE_FOG.green(), fullFog.green(), clampedStrength);
        float fogBlue = lerp(SURFACE_FOG.blue(), fullFog.blue(), clampedStrength);
        float fogStart = lerp(NONE.fogStartFraction, appearance.fogStartFraction(), clampedStrength);
        float fogEnd = lerp(NONE.fogEndFraction, appearance.fogEndFraction(), clampedStrength);
        float tintAlpha = appearance.tintAlpha() * clampedStrength;
        float ambientScale = lerp(NONE.ambientScale, appearance.ambientScale(), clampedStrength);
        return new UnderwaterState(
                true,
                new EnvironmentState.Color(fogRed, fogGreen, fogBlue),
                fogStart,
                fogEnd,
                tintAlpha,
                ambientScale,
                appearance.hideSky(),
                clampedStrength);
    }

    /** 眼睛是否浸入液体方块。 */
    public boolean underwater() {
        return underwater;
    }

    /** 浓密流体雾/清晰的颜色。 */
    public EnvironmentState.Color fogColor() {
        return fogColor;
    }

    /** 雾开始时是远距离地形的一部分。 */
    public float fogStartFraction() {
        return fogStartFraction;
    }

    /** 雾结束作为地形远距离的一部分。 */
    public float fogEndFraction() {
        return fogEndFraction;
    }

    /** 半透明 HUD 色调/晕影强度为 {@code [0, 1]}。 */
    public float tintAlpha() {
        return tintAlpha;
    }

    /** 倍增器应用于水下时的地形照明。 */
    public float ambientScale() {
        return ambientScale;
    }

    /** 日月星辰是否隐藏。 */
    public boolean hideSky() {
        return hideSky;
    }

    /** {@code [0, 1]} 中的浸没强度平滑传递到地形着色器。 */
    public float strength() {
        return strength;
    }

    /** 界面-空间 HUD 色调颜色源自活动流体雾色。 */
    public EnvironmentState.Color hudTintColor() {
        if (!underwater) {
            return new EnvironmentState.Color(0.0f, 0.0f, 0.0f);
        }
        return new EnvironmentState.Color(
                clamp01(fogColor.red() * CONFIG.hudTintScale()),
                clamp01(fogColor.green() * CONFIG.hudTintScale()),
                clamp01(fogColor.blue() * CONFIG.hudTintScale()));
    }

    /** 较暗的 HUD 小插图边缘颜色源自活动的流体雾颜色。 */
    public EnvironmentState.Color hudEdgeColor() {
        if (!underwater) {
            return new EnvironmentState.Color(0.0f, 0.0f, 0.0f);
        }
        return new EnvironmentState.Color(
                clamp01(fogColor.red() * CONFIG.hudEdgeScale()),
                clamp01(fogColor.green() * CONFIG.hudEdgeScale()),
                clamp01(fogColor.blue() * CONFIG.hudEdgeScale()));
    }

    private static UnderwaterState createNone(EnvironmentConfig.UnderwaterNone none) {
        return new UnderwaterState(
                none.underwater(),
                SURFACE_FOG,
                none.fogStartFraction(),
                none.fogEndFraction(),
                none.tintAlpha(),
                none.ambientScale(),
                none.hideSky(),
                none.strength());
    }

    private static EnvironmentState.Color color(EnvironmentConfig.Rgb rgb) {
        return new EnvironmentState.Color(rgb.red(), rgb.green(), rgb.blue());
    }
}
