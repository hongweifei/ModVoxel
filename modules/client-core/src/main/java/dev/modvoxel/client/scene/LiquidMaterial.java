package dev.modvoxel.client.scene;

import static dev.modvoxel.client.scene.ScalarMath.clamp;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.client.world.LiquidAppearance;
import dev.modvoxel.client.world.LiquidConfig;

import java.util.Objects;

/**
 * 渲染器饰面材料描述符源自流体的 {@link LiquidAppearance} 和 {@link FluidSettings}。所有着色器效果均由数据驱动：调色板/不透明度/发射/雾位于 {@link LiquidAppearance}
 * 中，而流动运动、闪光、水下焦散、热闪光和可扩展功能标志均位于此处。因此，新的流体不需要渲染器编辑，只要其 {@code FluidSettings} 已注册。
 *
 * @param groupId 稳定图集物料组 ID
 * @param appearance 调色板、不透明度、发射和雾轮廓
 * @param flowScale 每方块世界-空间纹理瓷砖
 * @param flowSpeed 世界-每秒瓦片的空间流漂移
 * @param pulseStrength 发射脉冲幅度（0 禁用）
 * @param pulseSpeed 发射脉冲角速度
 * @param shimmerStrength 微妙的非发射表面闪光幅度
 * @param causticStrength 微妙的水下焦散调制幅度
 * @param heatHazeStrength 发射液体的微妙 UV 域热闪烁幅度
 * @param animationFps 确定性动画-帧播放速率
 * @param featureFlags {@code FEATURE_*} 功能的位掩码
 */
public record LiquidMaterial(
        ResourceLocation groupId,
        LiquidAppearance appearance,
        float flowScale,
        float flowSpeed,
        float pulseStrength,
        float pulseSpeed,
        float shimmerStrength,
        float causticStrength,
        float heatHazeStrength,
        float animationFps,
        int featureFlags) {

    /** 发射/全亮液体（例如熔岩或发光的模组流体）。 */
    public static final int FEATURE_EMISSIVE = 1;
    /** 半透明/混合液体；不透明液体使用 alpha 1 并跳过半透明效果。 */
    public static final int FEATURE_TRANSLUCENT = 1 << 1;
    /** 启用微妙的表面闪光。 */
    public static final int FEATURE_SHIMMER = 1 << 2;
    /** 启用水下焦散调制。 */
    public static final int FEATURE_CAUSTICS = 1 << 3;
    /** 启用发射 UV 域热闪光。 */
    public static final int FEATURE_HEAT_HAZE = 1 << 4;
    /** 距离渐变可产生闪光/脉冲/焦散效果，以保持远处液体稳定。 */
    public static final int FEATURE_DISTANCE_FADE = 1 << 5;

    public LiquidMaterial {
        Objects.requireNonNull(groupId, "groupId");
        Objects.requireNonNull(appearance, "appearance");
        requireNonNegativeFinite(flowScale, "flowScale");
        requireNonNegativeFinite(flowSpeed, "flowSpeed");
        requireNonNegativeFinite(pulseStrength, "pulseStrength");
        requireNonNegativeFinite(pulseSpeed, "pulseSpeed");
        requireNonNegativeFinite(shimmerStrength, "shimmerStrength");
        requireNonNegativeFinite(causticStrength, "causticStrength");
        requireNonNegativeFinite(heatHazeStrength, "heatHazeStrength");
        if (!Float.isFinite(animationFps) || animationFps <= 0.0f) {
            throw new IllegalArgumentException("animationFps must be finite and positive");
        }
    }

    /**
     * 从液体外观和可选注册的流体元数据中导出确定性材料描述符。粘度标度流速/标度；发射控制发射脉冲和热闪光；半透明度控制焦散；这里没有咨询具体的流体 ids 或水/熔岩分支。
     */
    public static LiquidMaterial from(LiquidAppearance appearance, Fluid fluid) {
        Objects.requireNonNull(appearance, "appearance");
        LiquidConfig.Material config = LiquidConfig.get().material();
        FluidSettings settings = fluid == null ? null : fluid.settings();
        float viscosity = settings == null
                ? (appearance.opaque() ? config.viscosityDefaultOpaque()
                        : config.viscosityDefaultTransparent())
                : clamp((float) settings.viscosity(), config.viscosityMin(), config.viscosityMax());
        // 液体瓷砖跨越多个方块，因此 16px 图集图案看起来宽阔、光滑
        // 采用波纹，不采用密集的重复网格。流速由相同的比例得出，因此
        // 世界-空间漂移保持温和，粘度仍然减慢稠度流体。
        float flowScale = clamp(
                config.flowScaleBase() - config.flowScaleViscosity() * viscosity,
                config.flowScaleMin(), config.flowScaleMax());
        float worldFlowSpeed = clamp(
                config.worldFlowBase()
                        / (config.worldFlowViscosityBase()
                        + config.worldFlowViscosityFactor() * viscosity),
                config.worldFlowMin(), config.worldFlowMax());
        float flowSpeed = flowScale * worldFlowSpeed;
        float emission = appearance.emission();
        boolean emissive = emission >= config.emissiveThreshold();
        boolean translucent = !appearance.opaque() && appearance.alpha() < config.alphaThreshold();
        float pulseStrength = emissive ? config.pulseStrengthEmissive() : 0.0f;
        float pulseSpeed = emissive ? config.pulseSpeedEmissive() : 0.0f;
        float shimmer = emissive ? 0.0f : config.shimmerNonEmissive();
        float caustics = translucent ? config.causticsTranslucent() : 0.0f;
        float heatHaze = emissive ? config.heatHazeEmissive() : 0.0f;
        int flags = FEATURE_DISTANCE_FADE;
        if (emissive) {
            flags |= FEATURE_EMISSIVE;
        }
        if (translucent) {
            flags |= FEATURE_TRANSLUCENT;
        }
        if (shimmer > 0.0f) {
            flags |= FEATURE_SHIMMER;
        }
        if (caustics > 0.0f) {
            flags |= FEATURE_CAUSTICS;
        }
        if (heatHaze > 0.0f) {
            flags |= FEATURE_HEAT_HAZE;
        }
        return new LiquidMaterial(
                appearance.groupId(), appearance, flowScale, flowSpeed,
                pulseStrength, pulseSpeed, shimmer, caustics, heatHaze,
                config.animationFps(), flags);
    }

    /** 当材质声明 {@code flag}（{@code FEATURE_*} 位之一）时为 true。 */
    public boolean hasFeature(int flag) {
        return (featureFlags & flag) == flag;
    }

    public boolean emissive() {
        return hasFeature(FEATURE_EMISSIVE);
    }

    public boolean translucent() {
        return hasFeature(FEATURE_TRANSLUCENT);
    }

    public boolean shimmerEnabled() {
        return hasFeature(FEATURE_SHIMMER);
    }

    public boolean causticsEnabled() {
        return hasFeature(FEATURE_CAUSTICS);
    }

    public boolean heatHazeEnabled() {
        return hasFeature(FEATURE_HEAT_HAZE);
    }

    public float opacity() {
        return appearance.alpha();
    }

    public float emission() {
        return appearance.emission();
    }

    private static void requireNonNegativeFinite(float value, String name) {
        if (!Float.isFinite(value) || value < 0.0f) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }

}
