package dev.modvoxel.client.audio;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.sound.SoundCategory;

/**
 * UI、音乐/光盘、环境、天气和事件奇偶校验 ID 的映射规则。保持背景床、自动点唱机曲目和一次性提示的循环策略和频道/音量默认值一致。
 */
final class WorldSoundMapper {

    private WorldSoundMapper() {
    }

    static SoundMapping mapUi(String[] parts, ResourceLocation eventId, long hash) {
        String joined = SoundMapperTokens.join(parts, 1).replace('/', '.');
        if (joined.contains("toast.in")) {
            return new SoundMapping(SoundIds.UI_OPEN, SoundCategory.UI, 0.65f, 1.0f, 16.0f, false);
        }
        if (joined.contains("toast.out")) {
            return new SoundMapping(SoundIds.UI_CLOSE, SoundCategory.UI, 0.65f, 1.0f, 16.0f, false);
        }
        if (joined.contains("toast.challenge")) {
            return new SoundMapping(SoundIds.UI_CONFIRM, SoundCategory.UI, 0.75f, 1.0f, 16.0f, false);
        }
        if (joined.contains("bubble")) {
            return new SoundMapping(SoundIds.UI_POP, SoundCategory.UI, 0.6f, 1.0f, 16.0f, false);
        }
        if (joined.contains("page")) {
            return new SoundMapping(SoundIds.UI_PAGE_TURN, SoundCategory.UI, 0.6f, 1.0f, 16.0f, false);
        }
        if (joined.contains("select") || joined.contains("loom")) {
            return new SoundMapping(SoundIds.UI_TAB, SoundCategory.UI, 0.65f, 1.0f, 16.0f, false);
        }
        if (joined.contains("click") || joined.contains("take_result")) {
            return new SoundMapping(SoundIds.UI_CLICK, SoundCategory.UI, 0.7f, 1.0f, 16.0f, false);
        }
        return new SoundMapping(SoundIds.UI_NAVIGATE, SoundCategory.UI, 0.6f, 1.0f, 16.0f, false);
    }

    static SoundMapping mapDisc(long hash) {
        ResourceLocation[] tracks = {
                SoundIds.MUSIC_JUKEBOX_1, SoundIds.MUSIC_JUKEBOX_2,
                SoundIds.MUSIC_JUKEBOX_3, SoundIds.MUSIC_JUKEBOX_4};
        ResourceLocation track = tracks[(int) Math.floorMod(hash, tracks.length)];
        return new SoundMapping(track, SoundCategory.MUSIC, 0.42f, 1.0f, 64.0f, true);
    }

    static SoundMapping mapMusic(String[] parts, long hash) {
        String joined = SoundMapperTokens.join(parts, 1);
        ResourceLocation track;
        if (joined.contains("menu") || joined.contains("creative") || joined.equals("credits")) {
            track = SoundIds.MUSIC_MENU;
        } else if (joined.contains("under_water") || joined.contains("underwater")) {
            track = SoundIds.MUSIC_UNDERWATER;
        } else if (joined.contains("nether") || joined.contains("deep_dark") || joined.contains("frozen")
                || joined.contains("snowy") || joined.contains("grove") || joined.contains("jagged")
                || joined.contains("dripstone") || joined.contains("sulfur")) {
            track = SoundIds.MUSIC_DEEPFREEZE;
        } else if (joined.contains("swamp") || joined.contains("badlands") || joined.contains("end")
                || joined.contains("dragon") || joined.contains("old_growth")) {
            track = SoundIds.MUSIC_OVERWORLD_NIGHT;
        } else if (joined.contains("game") || joined.contains("overworld")) {
            track = SoundIds.MUSIC_OVERWORLD_DAY;
        } else {
            track = SoundIds.MUSIC_MENU;
        }
        return new SoundMapping(track, SoundCategory.MUSIC, 0.42f, 1.0f, 64.0f, true);
    }

    static SoundMapping mapAmbient(String[] parts, long hash) {
        String all = SoundMapperTokens.join(parts, 1);
        if (all.equals("cave")) {
            return new SoundMapping(SoundIds.AMBIENT_CAVE, SoundCategory.AMBIENT, 0.3f, 1.0f, 24.0f, true);
        }
        if (all.startsWith("underwater")) {
            if (all.contains("enter") || all.contains("exit")) {
                return new SoundMapping(SoundIds.PLAYER_SPLASH, SoundCategory.PLAYER, 0.6f, 0.9f, 16.0f, false);
            }
            return new SoundMapping(SoundIds.AMBIENT_UNDERWATER, SoundCategory.AMBIENT, 0.32f, 1.0f, 24.0f, true);
        }
        String subject = parts.length > 1 ? SoundMapperTokens.sanitize(parts[1]) : "wind";
        String action = parts.length > 2 ? SoundMapperTokens.join(parts, 2) : "loop";
        boolean looping = !action.contains("addition") && !action.equals("enter") && !action.equals("exit");
        ResourceLocation sound = ResourceLocation.of(ResourceLocation.DEFAULT_NAMESPACE,
                "ambient/" + subject + "/" + SoundMapperTokens.sanitize(action));
        return new SoundMapping(sound, SoundCategory.AMBIENT, 0.32f, 1.0f, 24.0f, looping);
    }

    static SoundMapping mapWeather(String[] parts, long hash) {
        String all = SoundMapperTokens.join(parts, 1);
        if (all.contains("end_flash")) {
            return new SoundMapping(SoundIds.WEATHER_LIGHTNING, SoundCategory.WEATHER, 0.9f, 1.0f, 48.0f, false);
        }
        if (all.contains("rain")) {
            return new SoundMapping(SoundIds.WEATHER_RAIN, SoundCategory.WEATHER, 0.4f, 1.0f, 24.0f, true);
        }
        return new SoundMapping(SoundIds.WEATHER_SNOW, SoundCategory.WEATHER, 0.32f, 1.0f, 24.0f, true);
    }

    static SoundMapping mapEvent(String[] parts, long hash) {
        String all = SoundMapperTokens.join(parts, 1);
        if (all.contains("horn")) {
            return new SoundMapping(SoundIds.EVENT_HORN, SoundCategory.UI, 0.8f, 1.0f, 32.0f, false);
        }
        float pitch = 0.9f + ((hash >>> 40) & 0xFF) / 255.0f * 0.2f;
        return new SoundMapping(SoundIds.EVENT_OMEN, SoundCategory.UI, 0.75f, pitch, 32.0f, false);
    }
}
