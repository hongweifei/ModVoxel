package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

/**
 * 玩家反馈合成：拾取铃声、受伤/死亡发声、攻击呼啸声、跌倒、着陆/重击声、吃/喝、溅水/游泳、升级/传送/装备/翅膀提示。
 * 路由与配方来自 {@code modvoxel:audio/synth/player.json}，执行由 {@link RecipeSynth} 完成。
 */
final class PlayerSynth {

    private PlayerSynth() {
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        return RecipeSynth.synthesize("player", kind, sampleRate, seed);
    }
}
