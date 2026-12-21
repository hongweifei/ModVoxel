package dev.modvoxel.client.ui;

/**
 * 用于 UI 反馈的平台音频挂钩。共享框架本身从不播放音频；桌面或 Android 层可以附加输出端（或事件总线适配器）以将 {@link UiSound} 值映射到样本，同时保持无头测试静默。
 */
@FunctionalInterface
public interface UiSoundSink {
    void play(UiSound sound, UiNode source);
}
