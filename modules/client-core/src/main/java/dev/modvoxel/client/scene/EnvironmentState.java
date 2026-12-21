package dev.modvoxel.client.scene;

import static dev.modvoxel.client.scene.ScalarMath.clamp01;
import static dev.modvoxel.client.scene.ScalarMath.smoothstep;

import dev.modvoxel.api.math.Vec3;

import java.util.Objects;

/**
 * 不可变的白天/夜间环境描述。{@code timeOfDay} 标准化为 {@code [0, 1)}，其中 {@code 0.0} 是日出/黎明，{@code 0.25} 是中午，{@code 0.5} 是日落/黄昏，{@code 0.75} 是午夜。
 *
 * <p>所有颜色和照明值都是根据一天中的时间确定性地得出的，数据与曲线由
 * {@code modvoxel:visual/environment.json} 定义，因此桌面和其他平台共享天空/雾/光行为。</p>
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

    private static final EnvironmentConfig CONFIG = EnvironmentConfig.get();
    private static final EnvironmentConfig.Sky SKY = CONFIG.sky();

    /** 刻中桌面客户端使用的默认日长（20 TPS 为 20 分钟）。 */
    public static final long DEFAULT_DAY_LENGTH_TICKS = CONFIG.dayLengthTicks();

    /** 中午：资源定义的白天天空/雾天气。 */
    public static final EnvironmentState DAY = new EnvironmentState(CONFIG.times().day());
    /** 午夜：深蓝色的天空和低日照。 */
    public static final EnvironmentState NIGHT = new EnvironmentState(CONFIG.times().night());
    /** 日出。 */
    public static final EnvironmentState DAWN = new EnvironmentState(CONFIG.times().dawn());
    /** 日落。 */
    public static final EnvironmentState DUSK = new EnvironmentState(CONFIG.times().dusk());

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
        double z = SKY.sunDirectionZ();
        double length = Math.sqrt(x * x + y * y + z * z);
        return new Vec3(x / length, y / length, z / length);
    }

    /** 单位方向朝向月球（与太阳相反）。 */
    public Vec3 moonDirection() {
        Vec3 sun = sunDirection();
        return new Vec3(-sun.x(), -sun.y(), -sun.z());
    }

    /** 白天环境系数：处于资源定义的白天强度区间。 */
    public float daylight() {
        float elevation = sunElevation();
        EnvironmentConfig.DaylightCurve curve = SKY.daylight();
        float day = smoothstep(curve.smoothMin(), curve.smoothMax(), elevation);
        return curve.floor() + curve.range() * day;
    }

    /** 当前时间的天空/晴朗颜色（雾与地平线颜色匹配）。 */
    public Color skyColor() {
        float elevation = sunElevation();
        EnvironmentConfig.TwilightCurve curve = SKY.skyColor();
        float day = smoothstep(curve.daySmoothMin(), curve.daySmoothMax(), elevation);
        float twilight = clamp01(1.0f - Math.abs(elevation) / curve.twilightElevationRange())
                * curve.twilightMax();
        Color base = color(SKY.nightSky()).mixed(color(SKY.daySky()), day);
        return base.mixed(color(SKY.twilightSky()), twilight);
    }

    /** 远距离雾色混合了黎明/黄昏的温暖薄雾和夜蓝色。 */
    public Color fogColor() {
        float elevation = sunElevation();
        EnvironmentConfig.TwilightCurve curve = SKY.fogColor();
        float day = smoothstep(curve.daySmoothMin(), curve.daySmoothMax(), elevation);
        float twilight = clamp01(1.0f - Math.abs(elevation) / curve.twilightElevationRange())
                * curve.twilightMax();
        Color base = color(SKY.nightFog()).mixed(color(SKY.dayFog()), day);
        return base.mixed(color(SKY.twilightFog()), twilight);
    }

    /** 太阳圆盘色调：地平线附近温暖，中午呈淡白色。 */
    public Color sunColor() {
        EnvironmentConfig.SunCurve curve = SKY.sunColor();
        float day = smoothstep(curve.daySmoothMin(), curve.daySmoothMax(), sunElevation());
        return color(SKY.warmSun()).mixed(color(SKY.highSun()), day);
    }

    /** 月盘色调。 */
    public Color moonColor() {
        return color(SKY.moon());
    }

    /** 星星能见度 {@code [0, 1]}；午夜最高，白天为零。 */
    public float starVisibility() {
        EnvironmentConfig.StarCurve curve = SKY.starVisibility();
        float elevation = sunElevation();
        return clamp01((-elevation + curve.offset()) / curve.divisor());
    }

    private static Color color(EnvironmentConfig.Rgb rgb) {
        return new Color(rgb.red(), rgb.green(), rgb.blue());
    }
}
