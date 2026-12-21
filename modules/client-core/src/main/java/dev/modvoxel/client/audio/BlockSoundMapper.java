package dev.modvoxel.client.audio;

import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.client.audio.synth.MaterialKind;

/**
 * 奇偶校验方块事件 ids （{@code block.<subject>.<action>}）的映射规则：将主题分类为 {@link MaterialKind}，标准化动作系列并导出音量/音高。
 */
final class BlockSoundMapper {

    private BlockSoundMapper() {
    }

    static SoundMapping mapBlock(String[] parts, long hash) {
        String subject = parts.length > 1 ? parts[1] : "stone";
        String actionTokens = parts.length > 2 ? SoundMapperTokens.join(parts, 2) : "break";
        MaterialKind material = MaterialKind.classify(subject, subject.contains("water") || subject.contains("lava"));
        String action = blockAction(actionTokens);
        float volume = switch (action) {
            case "step" -> 0.45f;
            case "hit" -> 0.6f;
            case "open", "close", "click", "use" -> 0.62f;
            case "fall", "land" -> 0.7f;
            case "chime" -> 0.7f;
            default -> 0.85f;
        };
        float pitch = 1.0f + (((hash >>> 32) & 0xFF) / 255.0f - 0.5f) * 0.04f;
        return new SoundMapping(material.soundId(action), SoundCategory.BLOCK, volume, pitch, 16.0f, false);
    }

    private static String blockAction(String tokens) {
        if (tokens.contains("break") || tokens.contains("destroy")) {
            return "break";
        }
        if (tokens.contains("place") || tokens.contains("spawn")) {
            return "place";
        }
        if (tokens.contains("fall")) {
            return "fall";
        }
        if (tokens.contains("land")) {
            return "land";
        }
        if (tokens.contains("step")) {
            return "step";
        }
        if (tokens.contains("hit") || tokens.contains("crack") || tokens.contains("catch")) {
            return "hit";
        }
        if (tokens.contains("open")) {
            return "open";
        }
        if (tokens.contains("close")) {
            return "close";
        }
        if (tokens.contains("chime") || tokens.contains("resonate")) {
            return "chime";
        }
        if (tokens.contains("click") || tokens.contains("press") || tokens.contains("toggle")
                || tokens.contains("lock") || tokens.contains("unlock") || tokens.contains("power")
                || tokens.contains("switch") || tokens.contains("tilt") || tokens.contains("trip")
                || tokens.contains("attach") || tokens.contains("detach") || tokens.contains("flick")) {
            return "click";
        }
        if (tokens.contains("fill")) {
            return "fill";
        }
        if (tokens.contains("empty") || tokens.contains("drain")) {
            return "empty";
        }
        if (tokens.contains("extinguish") || tokens.contains("fizz")) {
            return "use";
        }
        if (tokens.contains("ambient") || tokens.contains("loop") || tokens.contains("mood")
                || tokens.contains("bubble") || tokens.contains("crackle") || tokens.contains("idle")) {
            return "use";
        }
        return "use";
    }
}
