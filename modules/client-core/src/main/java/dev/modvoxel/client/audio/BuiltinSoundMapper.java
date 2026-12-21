package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.client.audio.data.SoundRoutingData;
import dev.modvoxel.client.audio.synth.MaterialKind;

/**
 * {@code modvoxel} 命名空间中专用内置 ID 的映射规则，具有斜杠分隔的路径。规则数据加载自
 * {@code modvoxel:audio/sound-mappings.json}；当 id 应落入奇偶校验样式系列映射时返回 {@code null}。
 */
final class BuiltinSoundMapper {

    private BuiltinSoundMapper() {
    }

    static SoundMapping map(String[] parts, ResourceLocation eventId, long hash) {
        String prefix = parts[0];
        SoundRoutingData.Builtin data = SoundRoutingData.get().builtin();
        SoundRoutingData.EventIdRule eventRule = data.eventId().get(prefix);
        if (eventRule != null) {
            return parts.length >= eventRule.minParts()
                    ? eventRule.template().mapping(eventId) : null;
        }
        return switch (prefix) {
            case "player" -> mapPlayer(parts, eventId, data.player());
            case "combat" -> mapCombat(parts, eventId, data.combat());
            case "weather" -> mapWeather(parts, eventId, data.weather());
            case "ambient" -> mapAmbient(parts, eventId, data.ambient());
            case "block" -> mapBlock(parts, eventId, data.block());
            case "entity" -> parts.length >= 3 ? EntitySoundMapper.mapEntity(parts, hash) : null;
            default -> null;
        };
    }

    private static SoundMapping mapPlayer(String[] parts, ResourceLocation eventId,
            SoundRoutingData.PlayerBuiltin data) {
        if (parts.length < data.minParts()) {
            return null;
        }
        String family = parts[1];
        float volume = data.defaultVolume();
        for (SoundRoutingData.VolumeRule rule : data.volumeRules()) {
            if (containsAny(family, rule.matchAny())) {
                volume = rule.volume();
                break;
            }
        }
        return new SoundMapping(eventId, data.category(), volume, data.pitch(), data.range(), data.looping());
    }

    private static SoundMapping mapCombat(String[] parts, ResourceLocation eventId,
            SoundRoutingData.CombatBuiltin data) {
        if (parts.length < data.minParts()) {
            return null;
        }
        boolean explosion = containsAny(parts[1], data.explosionKeywords());
        SoundRoutingData.VolumeRange range = explosion ? data.explosion() : data.defaultRange();
        return new SoundMapping(eventId, data.category(), range.volume(), data.pitch(), range.range(), data.looping());
    }

    private static SoundMapping mapWeather(String[] parts, ResourceLocation eventId,
            SoundRoutingData.WeatherBuiltin data) {
        if (parts.length < data.minParts()) {
            return null;
        }
        SoundRoutingData.WeatherPart part = containsAny(parts[1], data.loopKeywords())
                ? data.loop() : data.defaultPart();
        return new SoundMapping(eventId, data.category(), part.volume(), data.pitch(), part.range(), part.looping());
    }

    private static SoundMapping mapAmbient(String[] parts, ResourceLocation eventId,
            SoundRoutingData.AmbientBuiltin data) {
        if (parts.length < data.minParts()) {
            return null;
        }
        boolean looping = data.loopingByDefault() && !data.nonLoopingSubjectExact().contains(parts[1]);
        return new SoundMapping(eventId, data.category(), data.volume(), data.pitch(), data.range(), looping);
    }

    private static SoundMapping mapBlock(String[] parts, ResourceLocation eventId,
            SoundRoutingData.BlockBuiltin data) {
        if (parts.length < data.minParts()) {
            return null;
        }
        MaterialKind material = MaterialKind.parse(parts[1], null);
        if (material == null) {
            return null;
        }
        float volume = data.actionVolumes().getOrDefault(parts[2], data.defaultVolume());
        return new SoundMapping(eventId, data.category(), volume, data.pitch(), data.range(), data.looping());
    }

    private static boolean containsAny(String value, java.util.List<String> keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
