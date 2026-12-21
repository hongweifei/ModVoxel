package dev.modvoxel.client.scene;

import static dev.modvoxel.client.scene.ScalarMath.clamp01;
import static dev.modvoxel.client.scene.ScalarMath.smoothstep;

import dev.modvoxel.api.math.Vec3;

import java.util.Objects;

/**
 * 不可变的白天/夜间环境描述。{@code timeOfDay} 标准化为 {@code [0, 1)}，其中 {@code 0.0} 是日出/黎明，{@code 0.25} 是中午，{@code 0.5} 是日落/黄昏，{@code 0.75} 是午夜。
 *
 * <p>所有颜色和照明值都是根据一天中的时间确定性地得出的，因此桌面和其他平台可以共享天空/雾/光行为。{@link #DAY} 是中午，再现原始恒定的白天天空/雾颜色 {@code (0.62, 0.78, 0.92)}。</p>
 */
public record EnvironmentState(float timeOfDay) {

    /** {@code [0, 1]} 中的打包浮点 RGB 颜色。 */
    public record Color(float red, float green, float blue) {
        public Color {
            if (!Float.isFinite(red) || !Float.isFinite(green) || !Float.isFinite(blue)
                    || red < 0.0f || red > 1.0f || green < 0.0f || green > 1.0f || blue < 0.0f || blue > 1.0f) {
                throw new IllegalArgumentException("Color components must be finite and in [0, 1]");
            }
        }

        public Color mixed(Color other, float amount) {
            Objects.requireNonNull(other, "other");
            float t = Math.max(0.0f, Math.min(1.0f, amount));
            return new Color(
                    red + (other.red - red) * t,
                    green + (other.green - green) * t,
                    blue + (other.blue - blue) * t);
        }
    }

    /** 刻中桌面客户端使用的默认日长（20 TPS 为 20 分钟）。 */
    public static final long DEFAULT_DAY_LENGTH_TICKS = 24_000L;

    /** 中午：原始白天天空/雾的颜色。 */
    public static final EnvironmentState DAY = new EnvironmentState(0.25f);
    /** 午夜：深蓝色的天空和低日照。 */
    public static final EnvironmentState NIGHT = new EnvironmentState(0.75f);
    /** 日出。 */
    public static final EnvironmentState DAWN = new EnvironmentState(0.0f);
    /** 日落。 */
    public static final EnvironmentState DUSK = new EnvironmentState(0.5f);

    private static final Color NIGHT_SKY = new Color(0.030f, 0.045f, 0.115f);
    private static final Color DAY_SKY = new Color(0.62f, 0.78f, 0.92f);
    private static final Color TWILIGHT_SKY = new Color(0.86f, 0.47f, 0.34f);
    private static final Color NIGHT_FOG = new Color(0.040f, 0.060f, 0.145f);
    private static final Color DAY_FOG = new Color(0.62f, 0.78f, 0.92f);
    private static final Color TWILIGHT_FOG = new Color(0.78f, 0.46f, 0.35f);
    private static final Color WARM_SUN = new Color(1.0f, 0.55f, 0.30f);
    private static final Color HIGH_SUN = new Color(1.0f, 0.96f, 0.84f);
    private static final Color MOON = new Color(0.80f, 0.86f, 0.98f);

    public EnvironmentState {
        if (!Float.isFinite(timeOfDay)) {
            throw new IllegalArgumentException("timeOfDay must be finite");
        }
        timeOfDay = timeOfDay - (float) Math.floor(timeOfDay);
    }

    /** 在一天中给定的标准化（或任何有限的包装）时间创建环境。 */
    public static EnvironmentState ofTimeOfDay(float timeOfDay) {
        return new EnvironmentState(timeOfDay);
    }

    /**
     * 将世界刻映射到环境时间。
     *
     * @param worldTick 当前世界刻（任意长；以日长为模换算）
     * @param dayLengthTicks 刻在全天周期中，正数
     * @param timeOffset 添加到刻进度的标准化偏移量/一天中的时间
     */
    public static EnvironmentState fromWorldTime(long worldTick, long dayLengthTicks, float timeOffset) {
        if (dayLengthTicks <= 0) {
            throw new IllegalArgumentException("dayLengthTicks must be positive, got " + dayLengthTicks);
        }
        if (!Float.isFinite(timeOffset)) {
            throw new IllegalArgumentException("timeOffset must be finite");
        }
        long wrapped = Math.floorMod(worldTick, dayLengthTicks);
        double progress = (double) wrapped / (double) dayLengthTicks;
        return new EnvironmentState((float) (timeOffset + progress));
    }

    /** 太阳高度角：中午 {@code +1}，黎明/黄昏 {@code 0}，午夜 {@code -1}。 */
    public float sunElevation() {
        return (float) Math.sin(2.0 * Math.PI * timeOfDay);
    }

    /** 单位方向朝向太阳（夜间在地平线以下）。 */
    public Vec3 sunDirection() {
        double angle = 2.0 * Math.PI * timeOfDay;
        double x = Math.cos(angle);
        double y = Math.sin(angle);
        double z = 0.28;
        double length = Math.sqrt(x * x + y * y + z * z);
        return new Vec3(x / length, y / length, z / length);
    }

    /** 单位方向朝向月球（与太阳相反）。 */
    public Vec3 moonDirection() {
        Vec3 sun = sunDirection();
        return new Vec3(-sun.x(), -sun.y(), -sun.z());
    }

    /** {@code [0.12, 1.0]} 中的白天环境系数：中午 1，午夜 0.12。 */
    public float daylight() {
        float elevation = sunElevation();
        float day = smoothstep(-0.12f, 0.35f, elevation);
        return 0.12f + 0.88f * day;
    }

    /** 当前时间的天空/晴朗颜色（雾与地平线颜色匹配）。 */
    public Color skyColor() {
        float elevation = sunElevation();
        float day = smoothstep(-0.12f, 0.35f, elevation);
        float twilight = clamp01(1.0f - Math.abs(elevation) / 0.35f) * 0.85f;
        Color base = NIGHT_SKY.mixed(DAY_SKY, day);
        return base.mixed(TWILIGHT_SKY, twilight);
    }

    /** 远距离雾色混合了黎明/黄昏的温暖薄雾和夜蓝色。 */
    public Color fogColor() {
        float elevation = sunElevation();
        float day = smoothstep(-0.12f, 0.35f, elevation);
        float twilight = clamp01(1.0f - Math.abs(elevation) / 0.35f) * 0.75f;
        Color base = NIGHT_FOG.mixed(DAY_FOG, day);
        return base.mixed(TWILIGHT_FOG, twilight);
    }

    /** 太阳圆盘色调：地平线附近温暖，中午呈淡白色。 */
    public Color sunColor() {
        float day = smoothstep(-0.12f, 0.35f, sunElevation());
        return WARM_SUN.mixed(HIGH_SUN, day);
    }

    /** 月盘色调。 */
    public Color moonColor() {
        return MOON;
    }

    /** 星星能见度 {@code [0, 1]}；午夜最高，白天为零。 */
    public float starVisibility() {
        float elevation = sunElevation();
        return clamp01((-elevation + 0.05f) / 0.45f);
    }

}
