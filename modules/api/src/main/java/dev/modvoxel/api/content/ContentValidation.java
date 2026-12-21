package dev.modvoxel.api.content;

/**
 * 不可变内容设置的共享验证谓词。错误消息由调用契约提供，因此诊断保持特定于正在验证的字段。
 */
final class ContentValidation {

    private ContentValidation() {
    }

    static int rgb(int color, String name) {
        if (color < 0 || color > 0xFFFFFF) {
            throw new IllegalArgumentException(name + " must be in 0x000000..0xFFFFFF");
        }
        return color;
    }

    static int inRange(int value, int minInclusive, int maxInclusive, String name) {
        if (value < minInclusive || value > maxInclusive) {
            throw new IllegalArgumentException(
                    name + " must be in [" + minInclusive + ", " + maxInclusive + "]");
        }
        return value;
    }

    static double finite(double value, String message) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }

    static double finiteNonNegative(double value, String message) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }

    static double positiveFinite(double value, String message) {
        if (!Double.isFinite(value) || value <= 0.0) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }

    static double finiteInRange(double value, double min, double max, String message) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }

    static float finite(float value, String message) {
        if (!Float.isFinite(value)) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }

    static float finiteNonNegative(float value, String message) {
        if (!Float.isFinite(value) || value < 0.0f) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }

    static float positiveFinite(float value, String message) {
        if (!Float.isFinite(value) || value <= 0.0f) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }

    static float finiteInRange(float value, float min, float max, String message) {
        if (!Float.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }
}
