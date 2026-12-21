package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

/**
 * 物品/交互声音合成：盔甲装备、工具、骨粉、瓶子、刷子、水桶、捆绑、种植、染料、点火、角、蜡、剪刀、望远镜、图腾和翻页。
 * 路由与配方来自 {@code modvoxel:audio/synth/item.json}，执行由 {@link RecipeSynth} 完成。
 */
final class ItemSynth {

    private ItemSynth() {
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        return RecipeSynth.synthesize("item", kind, sampleRate, seed);
    }
}
