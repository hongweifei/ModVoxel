package dev.modvoxel.api.content;

/**
 * 与模拟相关的粒子参数。
 *
 * @param maxAge 生命周期在刻，在 {@code [1, 1200]}
 * @param speed 初始速度乘数，有限且非负
 * @param gravity 每刻平方方块的向下加速度，有限
 * @param fullBright 粒子是否忽略世界光照
 */
public record ParticleSettings(int maxAge, double speed, double gravity, boolean fullBright) {

    public ParticleSettings {
        ContentValidation.inRange(maxAge, 1, 1200, "Particle maxAge");
        ContentValidation.finiteNonNegative(speed, "Particle speed must be finite and non-negative");
        ContentValidation.finite(gravity, "Particle gravity must be finite");
    }
}
