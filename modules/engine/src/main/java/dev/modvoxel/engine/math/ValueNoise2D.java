package dev.modvoxel.engine.math;

/**
 * 使用五次插值在单位晶格上独立实现确定性值噪声。值位于 {@code [-1, 1]} 内，仅取决于种子和坐标。
 */
public final class ValueNoise2D implements Noise2D {

    private final long seed;

    public ValueNoise2D(long seed) {
        this.seed = seed;
    }

    public long seed() {
        return seed;
    }

    @Override
    public double sample(double x, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Noise coordinates must be finite");
        }
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double fx = x - x0;
        double fz = z - z0;
        double u = fade(fx);
        double v = fade(fz);

        double n00 = lattice(x0, z0);
        double n10 = lattice(x0 + 1, z0);
        double n01 = lattice(x0, z0 + 1);
        double n11 = lattice(x0 + 1, z0 + 1);
        double bottom = n00 + (n10 - n00) * u;
        double top = n01 + (n11 - n01) * u;
        return bottom + (top - bottom) * v;
    }

    private double lattice(int x, int z) {
        long bits = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        long mixed = DeterministicRandom.mix(bits ^ seed);
        return ((mixed >>> 11) * 0x1.0p-53) * 2.0 - 1.0;
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }
}
