package dev.modvoxel.client.scene;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.world.LiquidAppearance;

import java.util.Objects;
import java.util.Optional;

/**
 * 相机视角的平台中立活动液体视图状态。由桌面和 Android 客户端共享，因此水下雾、色调和 HUD 叠加可由实际液体材质（水、熔岩或模组流体）驱动，不依赖硬编码的水常数。
 *
 * @param submerged 眼睛是否位于其有效表面以下的液体内
 * @param liquidId 已注册活性液体的方块 id
 * @param appearance 活性液体的视觉/雾轮廓
 * @param strength 光滑浸没强度在 {@code [0, 1]}；比第一个有所增加
 * {@link #SURFACE_BLEND_DEPTH} 方块位于地表以下，以避免入口处出现硬雾
 */
public record LiquidViewState(
        boolean submerged,
        ResourceLocation liquidId,
        LiquidAppearance appearance,
        float strength) {

    /** 液面以下的深度，水下贡献达到最大；由环境资源定义。 */
    public static final float SURFACE_BLEND_DEPTH =
            EnvironmentConfig.get().underwater().surfaceBlendDepth();

    /** 无活性液体。 */
    public static final LiquidViewState NONE = new LiquidViewState(false, null, null, 0.0f);

    public LiquidViewState {
        if (!Float.isFinite(strength) || strength < 0.0f || strength > 1.0f) {
            throw new IllegalArgumentException("Liquid view strength must be in [0, 1]");
        }
        if (submerged) {
            Objects.requireNonNull(liquidId, "liquidId");
            Objects.requireNonNull(appearance, "appearance");
        } else if (strength != 0.0f) {
            throw new IllegalArgumentException("Non-submerged liquid view must have zero strength");
        }
    }

    /** 以最大平滑强度构建水下视图。 */
    public static LiquidViewState submerged(LiquidAppearance appearance) {
        return submerged(appearance, 1.0f);
    }

    /** 使用夹紧的平滑强度构建水下视图。 */
    public static LiquidViewState submerged(LiquidAppearance appearance, float strength) {
        Objects.requireNonNull(appearance, "appearance");
        float clamped = Math.max(0.0f, Math.min(1.0f, strength));
        if (clamped <= 0.0f) {
            return NONE;
        }
        return new LiquidViewState(true, appearance.id(), appearance, clamped);
    }

    /** 为需要检查活性液体材料的呼叫者提供可选外观。 */
    public Optional<LiquidAppearance> appearanceOptional() {
        return Optional.ofNullable(appearance);
    }
}
