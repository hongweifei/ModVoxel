package dev.modvoxel.client.audio;

import dev.modvoxel.api.sound.AudioSettings;

/**
 * 自适应声部预算由每音频块混合时间驱动。持续过载会将预算削减为 {@link #MIN_VOICE_BUDGET}，因此音频永远不会导致游戏/渲染线程匮乏；持续的净空使其逐渐恢复到配置的 {@link AudioSettings#maxVoices()}。由音频线程拥有。
 */
final class VoiceBudgetGovernor {

    static final int MIN_VOICE_BUDGET = 8;

    private int voiceBudget = AudioSettings.DEFAULT_VOICES;
    private int overloadBlocks;
    private int underloadBlocks;
    private long lastMixNanos;

    int effectiveLimit(AudioSettings settings) {
        return Math.max(MIN_VOICE_BUDGET, Math.min(settings.maxVoices(), voiceBudget));
    }

    int voiceBudget() {
        return voiceBudget;
    }

    long lastMixNanos() {
        return lastMixNanos;
    }

    /**
     * 观察一个渲染的音频块。当持续过载减少声部预算时，返回 {@code true}，并且调用者应将活动声部削减到新的有效限制。
     */
    boolean observeLoad(long mixNanos, long blockBudgetNanos, AudioSettings settings) {
        lastMixNanos = mixNanos;
        if (blockBudgetNanos <= 0L) {
            return false;
        }
        double utilization = mixNanos / (double) blockBudgetNanos;
        if (utilization > 0.5) {
            overloadBlocks++;
            underloadBlocks = 0;
            if (overloadBlocks >= 3) {
                overloadBlocks = 0;
                int reduced = Math.max(MIN_VOICE_BUDGET, (int) Math.floor(voiceBudget * 0.8));
                if (reduced < voiceBudget) {
                    voiceBudget = reduced;
                    return true;
                }
            }
        } else if (utilization < 0.18) {
            underloadBlocks++;
            overloadBlocks = 0;
            if (underloadBlocks >= 30) {
                underloadBlocks = 0;
                int target = settings.maxVoices();
                if (voiceBudget < target) {
                    voiceBudget = Math.min(target, voiceBudget + 4);
                }
            }
        } else {
            overloadBlocks = 0;
            underloadBlocks = 0;
        }
        return false;
    }
}
