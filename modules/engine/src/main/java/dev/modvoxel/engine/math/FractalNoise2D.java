package dev.modvoxel.engine.math;

import java.util.Objects;

/**
 * 基本噪声函数的分形（分数布朗运动）和。结果通过总振幅归一化，因此样本保持在基本噪声的范围内。当基本噪声是线程安全的时，它是不可变的和线程安全的。
 */
public final class FractalNoise2D implements Noise2D {

    private final Noise2D base;
    private final int octaves;
    private final double frequency;
    private final double lacunarity;
    private final double persistence;
    private final double inverseAmplitude;

    /**
     * @param base 基本噪声函数
     * @param octaves 层数，以 {@code [1, 8]} 为单位
     * @param frequency 初始坐标乘数；有限且正的
     * @param lacunarity 每倍频程的倍频器；有限且至少 1
     * @param persistence 每倍频程的振幅乘数；有限且在 {@code (0, 1]}
     */
    public FractalNoise2D(Noise2D base, int octaves, double frequency, double lacunarity, double persistence) {
        this.base = Objects.requireNonNull(base, "base");
        if (octaves < 1 || octaves > 8) {
            throw new IllegalArgumentException("octaves must be in [1, 8]");
        }
        if (!Double.isFinite(frequency) || frequency <= 0.0) {
            throw new IllegalArgumentException("frequency must be finite and positive");
        }
        if (!Double.isFinite(lacunarity) || lacunarity < 1.0) {
            throw new IllegalArgumentException("lacunarity must be finite and at least 1");
        }
        if (!Double.isFinite(persistence) || persistence <= 0.0 || persistence > 1.0) {
            throw new IllegalArgumentException("persistence must be finite and in (0, 1]");
        }
        this.octaves = octaves;
        this.frequency = frequency;
        this.lacunarity = lacunarity;
        this.persistence = persistence;
        double amplitude = 1.0;
        double totalAmplitude = 0.0;
        for (int octave = 0; octave < octaves; octave++) {
            totalAmplitude += amplitude;
            amplitude *= persistence;
        }
        this.inverseAmplitude = 1.0 / totalAmplitude;
    }

    @Override
    public double sample(double x, double z) {
        double amplitude = 1.0;
        double currentFrequency = frequency;
        double sum = 0.0;
        for (int octave = 0; octave < octaves; octave++) {
            sum += base.sample(x * currentFrequency, z * currentFrequency) * amplitude;
            amplitude *= persistence;
            currentFrequency *= lacunarity;
        }
        return sum * inverseAmplitude;
    }
}
