package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.client.audio.synth.MaterialKind;

/**
 * {@code modvoxel} 命名空间中专用内置 ID 的映射规则，具有斜杠分隔的路径。当 id 应落入奇偶校验样式系列映射时，返回 {@code null}。
 */
final class BuiltinSoundMapper {

    private BuiltinSoundMapper() {
    }

    static SoundMapping map(String[] parts, ResourceLocation eventId, long hash) {
        String prefix = parts[0];
        switch (prefix) {
            case "ui" -> {
                if (parts.length >= 2) {
                    return new SoundMapping(eventId, SoundCategory.UI, 0.65f, 1.0f, 16.0f, false);
                }
            }
            case "player" -> {
                if (parts.length >= 2) {
                    String family = parts[1];
                    float volume = family.contains("step") || family.contains("land") || family.contains("fall")
                            ? 0.45f : family.contains("death") || family.contains("hurt") ? 0.85f : 0.65f;
                    return new SoundMapping(eventId, SoundCategory.PLAYER, volume, 1.0f, 16.0f, false);
                }
            }
            case "item" -> {
                if (parts.length >= 2) {
                    return new SoundMapping(eventId, SoundCategory.PLAYER, 0.7f, 1.0f, 16.0f, false);
                }
            }
            case "combat" -> {
                if (parts.length >= 2) {
                    float volume = parts[1].contains("explosion") ? 1.0f : 0.8f;
                    float range = parts[1].contains("explosion") ? 32.0f : 16.0f;
                    return new SoundMapping(eventId, SoundCategory.ENTITY, volume, 1.0f, range, false);
                }
            }
            case "weather" -> {
                if (parts.length >= 2) {
                    boolean loop = parts[1].equals("rain") || parts[1].equals("snow") || parts[1].equals("wind");
                    return new SoundMapping(eventId, SoundCategory.WEATHER, loop ? 0.4f : 0.85f, 1.0f,
                            loop ? 24.0f : 48.0f, loop);
                }
            }
            case "ambient" -> {
                if (parts.length >= 2) {
                    boolean loop = !parts[1].equals("soul_escape");
                    return new SoundMapping(eventId, SoundCategory.AMBIENT, 0.32f, 1.0f, 24.0f, loop);
                }
            }
            case "music" -> {
                if (parts.length >= 2) {
                    return new SoundMapping(eventId, SoundCategory.MUSIC, 0.42f, 1.0f, 64.0f, true);
                }
            }
            case "event" -> {
                if (parts.length >= 2) {
                    return new SoundMapping(eventId, SoundCategory.UI, 0.75f, 1.0f, 32.0f, false);
                }
            }
            case "block" -> {
                if (parts.length >= 3) {
                    MaterialKind material = MaterialKind.parse(parts[1], null);
                    if (material != null) {
                        String action = parts[2];
                        float volume = switch (action) {
                            case "step" -> 0.45f;
                            case "hit" -> 0.6f;
                            case "open", "close", "click" -> 0.62f;
                            case "fall", "land" -> 0.7f;
                            default -> 0.85f;
                        };
                        return new SoundMapping(eventId, SoundCategory.BLOCK, volume, 1.0f, 16.0f, false);
                    }
                }
            }
            case "entity" -> {
                if (parts.length >= 3) {
                    return EntitySoundMapper.mapEntity(parts, hash);
                }
            }
            default -> {
                return null;
            }
        }
        return null;
    }
}
