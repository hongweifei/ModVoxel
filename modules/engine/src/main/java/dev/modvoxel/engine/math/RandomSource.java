package dev.modvoxel.engine.math;

/**
 * 世界生成和战利品滚动使用的确定性伪随机源。实现不需要是线程安全的。
 */
public interface RandomSource {

    long nextLong();

    /**
     * 返回 {@code [0, bound)} 中均匀分布的值。
     *
     * @throws IllegalArgumentException 如果 {@code bound <= 0}
     */
    int nextInt(int bound);

    /** 返回 {@code [0.0, 1.0)} 中均匀分布的值。 */
    double nextDouble();

    default boolean nextBoolean() {
        return (nextLong() & 1L) != 0;
    }

    /** 返回 {@code [minInclusive, maxInclusive)} 中的值。 */
    default int nextInt(int minInclusive, int maxExclusive) {
        if (minInclusive >= maxExclusive) {
            throw new IllegalArgumentException("minInclusive must be less than maxExclusive");
        }
        long span = (long) maxExclusive - (long) minInclusive;
        if (span > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Range is too wide for int sampling");
        }
        return minInclusive + nextInt((int) span);
    }

    /** 返回 {@code [minInclusive, maxInclusive)} 中的值。 */
    default double nextDouble(double minInclusive, double maxExclusive) {
        if (!Double.isFinite(minInclusive) || !Double.isFinite(maxExclusive) || minInclusive >= maxExclusive) {
            throw new IllegalArgumentException("Bounds must be finite with minInclusive < maxExclusive");
        }
        return minInclusive + nextDouble() * (maxExclusive - minInclusive);
    }
}
