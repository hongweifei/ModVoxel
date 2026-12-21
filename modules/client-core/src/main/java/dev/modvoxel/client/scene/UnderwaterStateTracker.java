package dev.modvoxel.client.scene;

import dev.modvoxel.client.world.LiquidAppearance;

import java.util.Objects;

/**
 * 将原始液体视图转换为稳定的水下显示状态。
 *
 * <p>水面附近使用滞回区间：浸入达到 {@link #ENTER_STRENGTH} 才进入水下状态，离开水面超过
 * {@link #EXIT_ABOVE_MARGIN} 才退出；退出后强度按 {@link #STRENGTH_STEP} 逐帧衰减，使雾、色调、
 * 天空可见性平滑过渡，避免上下浮动时逐帧翻转。</p>
 */
public final class UnderwaterStateTracker {

    /** 进入水下状态所需的最小原始浸没强度。 */
    public static final float ENTER_STRENGTH = 0.25f;

    /** 退出水面滞回所需的表面以上距离（方块）。 */
    public static final float EXIT_ABOVE_MARGIN = LiquidViewState.SURFACE_BLEND_DEPTH;

    /** 每帧最大强度变化量，用于确定性的平滑过渡。 */
    public static final float STRENGTH_STEP = 0.125f;

    private static final float EPSILON = 1.0e-4f;

    private boolean initialized;
    private boolean latched;
    private LiquidAppearance appearance;
    private float strength;
    private UnderwaterState cachedState;
    private EnvironmentState cachedEnvironment;
    private LiquidAppearance cachedAppearance;
    private float cachedStrength;

    /** 是否处于水面滞回锁存区间；仅在此期间需要探测表面以上偏移。 */
    public boolean latched() {
        return latched;
    }

    /** 退出水面滞回所需的表面以上距离。 */
    public float exitAboveMargin() {
        return EXIT_ABOVE_MARGIN;
    }

    /**
     * 推进一帧水下状态。
     *
     * @param environment 当前环境光照
     * @param liquid 原始液体视图
     * @param signedSurfaceOffset 眼睛相对附近液面的有符号偏移，仅当已锁存且原始视图未浸没时使用
     * @return 平滑后的不可变水下状态，无效果时为 {@link UnderwaterState#NONE}
     */
    public UnderwaterState update(
            EnvironmentState environment,
            LiquidViewState liquid,
            float signedSurfaceOffset) {
        LiquidViewState raw = liquid == null ? LiquidViewState.NONE : liquid;
        boolean rawSubmerged = raw.submerged() && raw.strength() > 0.0f;

        if (!initialized) {
            initialized = true;
            if (rawSubmerged) {
                latched = true;
                appearance = raw.appearance();
                strength = raw.strength();
            }
        } else if (rawSubmerged) {
            appearance = raw.appearance();
            if (!latched && raw.strength() >= ENTER_STRENGTH) {
                latched = true;
            }
        } else if (latched && leftSurface(signedSurfaceOffset)) {
            latched = false;
        }

        float target = latched && rawSubmerged ? raw.strength() : 0.0f;
        if (target > strength) {
            strength = Math.min(target, strength + STRENGTH_STEP);
        } else if (target < strength) {
            strength = Math.max(target, strength - STRENGTH_STEP);
        }

        if (strength <= EPSILON) {
            strength = 0.0f;
            if (!rawSubmerged) {
                latched = false;
            }
            if (!latched) {
                appearance = null;
            }
        }
        if (strength <= 0.0f || appearance == null) {
            cachedState = UnderwaterState.NONE;
            cachedEnvironment = null;
            cachedAppearance = null;
            cachedStrength = 0.0f;
            return UnderwaterState.NONE;
        }

        if (cachedState != null
                && Float.floatToIntBits(cachedStrength) == Float.floatToIntBits(strength)
                && Objects.equals(cachedAppearance, appearance)
                && Objects.equals(cachedEnvironment, environment)) {
            return cachedState;
        }
        cachedState = UnderwaterState.fromAppearance(environment, appearance, strength);
        cachedEnvironment = environment;
        cachedAppearance = appearance;
        cachedStrength = strength;
        return cachedState;
    }

    private static boolean leftSurface(float signedSurfaceOffset) {
        return !Float.isFinite(signedSurfaceOffset)
                || (signedSurfaceOffset < 0.0f && -signedSurfaceOffset > EXIT_ABOVE_MARGIN);
    }
}
