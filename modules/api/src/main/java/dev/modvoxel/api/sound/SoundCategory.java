package dev.modvoxel.api.sound;

import java.util.Locale;

/**
 * 用于按类别音量混合的逻辑音频通道。每个播放请求都属于一个类别；混音器将主音量乘以类别音量（音效类别共享效果滑块）。
 */
public enum SoundCategory {
    /** 主通道；很少直接被请求使用。 */
    MASTER,
    /** 背景音乐和自动点唱机曲目。 */
    MUSIC,
    /** 环境循环，例如水、熔岩和洞穴氛围。 */
    AMBIENT,
    /** 天气循环，例如风。 */
    WEATHER,
    /** 方块破坏、放置、步进、击中和使用效果。 */
    BLOCK,
    /** 实体，投射和战斗效果。 */
    ENTITY,
    /** 玩家反馈，例如伤害、死亡、拾取、饮食。 */
    PLAYER,
    /** 菜单点击、悬停、确认和错误反馈。 */
    UI;

    public static SoundCategory parse(String value, SoundCategory fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return SoundCategory.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            return fallback;
        }
    }
}
