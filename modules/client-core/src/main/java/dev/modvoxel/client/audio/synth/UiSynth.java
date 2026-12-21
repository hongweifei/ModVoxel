package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

/**
 * UI 提示合成：轻量级模态点击、响铃确认、翻页、切换、悬停/滚动刻和错误蜂鸣声。单声道、简短且标准化，用于即时菜单反馈。
 * 路由与配方来自 {@code modvoxel:audio/synth/ui.json}，执行由 {@link RecipeSynth} 完成。
 */
final class UiSynth {

    private UiSynth() {
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        return RecipeSynth.synthesize("ui", kind, sampleRate, seed);
    }
}
