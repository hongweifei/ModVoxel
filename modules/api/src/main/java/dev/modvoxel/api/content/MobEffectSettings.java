package dev.modvoxel.api.content;

/**
 * 状态效果的不可变定义。
 *
 * @param color RGB {@code 0xRRGGBB} 中的颜色
 * @param maxAmplifier 允许的最高放大器（零表示仅限 I 级）
 * @param beneficial 效果是否对受影响者总体有帮助实体
 */
public record MobEffectSettings(int color, int maxAmplifier, boolean beneficial) {

    public MobEffectSettings {
        ContentValidation.rgb(color, "Mob effect colour");
        ContentValidation.inRange(maxAmplifier, 0, 255, "Mob effect maxAmplifier");
    }
}
