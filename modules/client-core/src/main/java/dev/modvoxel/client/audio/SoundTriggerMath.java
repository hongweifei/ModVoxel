package dev.modvoxel.client.audio;

/**
 * 用于游戏声音触发器的无分配确定性哈希抖动/种子助手。位置变化在运行中是微妙且稳定的，因此重复的方块事件听起来有所不同但可再现。
 */
final class SoundTriggerMath {

    private SoundTriggerMath() {
    }

    static float variation(double x, double y, double z, long salt, float spread) {
        long hash = 0x9E3779B97F4A7C15L ^ salt;
        hash = mix(hash, Double.doubleToLongBits(x));
        hash = mix(hash, Double.doubleToLongBits(y));
        hash = mix(hash, Double.doubleToLongBits(z));
        float unit = (hash >>> 40) * 0x1.0p-24f;
        return 1.0f + (unit - 0.5f) * spread;
    }

    static long positionSeed(double x, double y, double z) {
        long hash = 0xCBF29CE484222325L;
        hash = mix(hash, Double.doubleToLongBits(Math.floor(x * 16.0)));
        hash = mix(hash, Double.doubleToLongBits(Math.floor(y * 16.0)));
        hash = mix(hash, Double.doubleToLongBits(Math.floor(z * 16.0)));
        return hash;
    }

    private static long mix(long hash, long value) {
        hash ^= value + 0x9E3779B97F4A7C15L + (hash << 6) + (hash >>> 2);
        hash *= 0xBF58476D1CE4E5B9L;
        return hash ^ (hash >>> 31);
    }
}
