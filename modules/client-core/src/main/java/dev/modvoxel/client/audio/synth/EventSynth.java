package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

/**
 * 突袭/村庄/不祥事件 ids 使用的事件/预兆和黄铜角家族提示。
 * 路由与配方来自 {@code modvoxel:audio/synth/event.json}，执行由 {@link RecipeSynth} 完成。
 */
final class EventSynth {

    private EventSynth() {
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        return RecipeSynth.synthesize("event", kind, sampleRate, seed);
    }
}
