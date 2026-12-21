package dev.modvoxel.client.audio.synth;

import dev.modvoxel.api.sound.PcmBuffer;

/**
 * 战斗合成：材料/肉体打击、摆动、爆炸、弓/弩/三叉戟动作、盾牌音频块/破坏、狼牙棒粉碎、荆棘、烟花、风弹和药水投掷/破坏。
 * 路由与配方来自 {@code modvoxel:audio/synth/combat.json}，执行由 {@link RecipeSynth} 完成。
 */
final class CombatSynth {

    private CombatSynth() {
    }

    static PcmBuffer synthesize(String kind, int sampleRate, long seed) {
        return RecipeSynth.synthesize("combat", kind, sampleRate, seed);
    }
}
