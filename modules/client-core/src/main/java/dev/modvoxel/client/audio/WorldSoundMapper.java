package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;
import dev.modvoxel.client.audio.data.SoundRoutingData;

import java.util.List;

/**
 * UI、音乐/光盘、环境、天气和事件奇偶校验 ID 的映射规则。保持背景床、自动点唱机曲目和一次性提示的循环策略和频道/音量默认值一致。
 * 关键词顺序、曲目列表与默认值来自核心音频资源。
 */
final class WorldSoundMapper {

    private WorldSoundMapper() {
    }

    static SoundMapping mapUi(String[] parts, ResourceLocation eventId, long hash) {
        SoundRoutingData.UiData data = SoundRoutingData.get().worldMapper().ui();
        String joined = SoundMapperTokens.join(parts, 1).replace('/', '.');
        for (SoundRoutingData.UiRule rule : data.rules()) {
            if (containsAny(joined, rule.matchAny())) {
                return rule.mapping();
            }
        }
        return data.defaultMapping();
    }

    static SoundMapping mapDisc(long hash) {
        SoundRoutingData.DiscData data = SoundRoutingData.get().worldMapper().disc();
        ResourceLocation track = data.tracks().get(Math.floorMod(hash, data.tracks().size()));
        return new SoundMapping(track, data.category(), data.volume(), data.pitch(), data.range(), data.looping());
    }

    static SoundMapping mapMusic(String[] parts, long hash) {
        SoundRoutingData.MusicData data = SoundRoutingData.get().worldMapper().music();
        String joined = SoundMapperTokens.join(parts, 1);
        ResourceLocation track = data.defaultSound();
        for (SoundRoutingData.MusicRule rule : data.rules()) {
            if (containsAny(joined, rule.matchAny()) || exactAny(joined, rule.exactAny())) {
                track = rule.sound();
                break;
            }
        }
        return new SoundMapping(track, data.category(), data.volume(), data.pitch(), data.range(), data.looping());
    }

    static SoundMapping mapAmbient(String[] parts, long hash) {
        SoundRoutingData.AmbientData data = SoundRoutingData.get().worldMapper().ambient();
        String all = SoundMapperTokens.join(parts, 1);
        if (all.equals(data.caveExact())) {
            return data.cave();
        }
        if (all.startsWith(data.underwaterPrefix())) {
            if (containsAny(all, data.underwaterTransitionKeywords())) {
                return data.underwaterTransition();
            }
            return data.underwaterLoop();
        }
        String subject = parts.length > 1 ? SoundMapperTokens.sanitize(parts[1]) : data.defaultSubject();
        String action = parts.length > 2 ? SoundMapperTokens.join(parts, 2) : data.defaultAction();
        boolean looping = data.loopingByDefault() && !containsAny(action, data.nonLoopingActionContains())
                && !exactAny(action, data.nonLoopingActionExact());
        ResourceLocation sound = ResourceLocation.of(ResourceLocation.DEFAULT_NAMESPACE,
                data.soundPrefix() + subject + "/" + SoundMapperTokens.sanitize(action));
        return new SoundMapping(sound, data.category(), data.volume(), data.pitch(), data.range(), looping);
    }

    static SoundMapping mapWeather(String[] parts, long hash) {
        SoundRoutingData.WeatherData data = SoundRoutingData.get().worldMapper().weather();
        String all = SoundMapperTokens.join(parts, 1);
        for (SoundRoutingData.WeatherRule rule : data.rules()) {
            if (containsAny(all, rule.matchAny())) {
                return rule.mapping();
            }
        }
        return data.defaultMapping();
    }

    static SoundMapping mapEvent(String[] parts, long hash) {
        SoundRoutingData.EventData data = SoundRoutingData.get().worldMapper().event();
        String all = SoundMapperTokens.join(parts, 1);
        if (containsAny(all, data.hornKeywords())) {
            SoundRoutingData.EventHorn horn = data.horn();
            return new SoundMapping(horn.sound(), data.category(), horn.volume(), horn.pitch(),
                    data.range(), data.looping());
        }
        SoundRoutingData.EventOmen omen = data.omen();
        float pitch = omen.pitchBase()
                + (((hash >>> omen.hashShift()) & omen.hashMask()) / omen.hashDivisor()) * omen.pitchSpan();
        return new SoundMapping(omen.sound(), data.category(), omen.volume(), pitch,
                data.range(), data.looping());
    }

    private static boolean containsAny(String value, List<String> keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private static boolean exactAny(String value, List<String> values) {
        return values.contains(value);
    }
}
