package dev.modvoxel.engine.math;

/**
 * 二维连续噪声函数返回值约为 {@code [-1, 1]}。
 */
@FunctionalInterface
public interface Noise2D {

    /** 水平世界坐标处的样本。 */
    double sample(double x, double z);
}
