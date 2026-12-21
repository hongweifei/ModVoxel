package dev.modvoxel.client.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 由 {@link SettingsScreen} 编辑的可变、平台中立的用户设置。Setters
 * 限制值，忽略无操作写入并通知监听器；桌面层订阅将值应用于实时主机（主题、区域设置、比例、简化运动、窗口模式/分辨率）和可用的引擎/窗口功能。
 */
public final class UiSettings {

    public static final int MIN_RENDER_DISTANCE = 2;
    public static final int MAX_RENDER_DISTANCE = 16;
    public static final float MIN_FOV = 50.0f;
    public static final float MAX_FOV = 110.0f;
    public static final float UI_SCALE_AUTO = UiViewport.AUTO_SCALE;
    public static final float MIN_UI_SCALE = 1.0f;
    public static final float MAX_UI_SCALE = 3.0f;
    public static final float[] UI_SCALE_PRESETS = {UI_SCALE_AUTO, 1.0f, 1.5f, 2.0f, 3.0f};
    public static final int MAX_RESOLUTION = 7680;

    /** 平台窗口层应用的窗口呈现模式。 */
    public enum WindowMode {
        WINDOWED,
        BORDERLESS,
        FULLSCREEN;

        public static WindowMode parse(String value, WindowMode fallback) {
            if (value == null) {
                return fallback;
            }
            try {
                return WindowMode.valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException invalid) {
                return fallback;
            }
        }
    }

    /** 帧缓冲区/窗口像素中的窗口分辨率请求。 */
    public record Resolution(int width, int height) {
        public Resolution {
            if (width < 1 || height < 1 || width > MAX_RESOLUTION || height > MAX_RESOLUTION) {
                throw new IllegalArgumentException("Resolution must be positive and <= " + MAX_RESOLUTION);
            }
        }
    }

    private int renderDistance = 6;
    private float fov = 70.0f;
    private boolean vsync = true;
    private WindowMode windowMode = WindowMode.WINDOWED;
    private int resolutionWidth = 1280;
    private int resolutionHeight = 720;
    private int particleLevel = 2;
    private boolean smoothLighting;
    private String themeId = UiTheme.DARK.id();
    private String nonContrastThemeId = UiTheme.DARK.id();
    private String languageCode = UiStrings.ENGLISH;
    private float uiScale = UI_SCALE_AUTO;
    private boolean reducedMotion;
    private boolean subtitles;
    private float mouseSensitivity = 1.0f;
    private boolean invertY;
    private boolean touchControls;
    private float masterVolume = 0.8f;
    private float musicVolume = 0.6f;
    private float effectsVolume = 0.8f;
    private float ambientVolume = 0.65f;
    private boolean audioMuted;
    private String audioDeviceId = "";
    private String backendName = "OPENGL";

    private final List<Runnable> listeners = new ArrayList<>(4);

    public void addListener(Runnable listener) {
        Objects.requireNonNull(listener, "listener");
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    /** 将每个设置恢复为其确定性默认值并通知监听器一次。 */
    public void resetDefaults() {
        boolean changed = renderDistance != 6 || Math.abs(fov - 70.0f) > 1.0e-4f || vsync != true
                || windowMode != WindowMode.WINDOWED || resolutionWidth != 1280 || resolutionHeight != 720
                || particleLevel != 2 || smoothLighting || !UiTheme.DARK.id().equals(themeId)
                || !UiStrings.ENGLISH.equals(languageCode) || Math.abs(uiScale - UI_SCALE_AUTO) > 1.0e-4f
                || reducedMotion || subtitles || Math.abs(mouseSensitivity - 1.0f) > 1.0e-4f
                || invertY || touchControls || Math.abs(masterVolume - 0.8f) > 1.0e-4f
                || Math.abs(musicVolume - 0.6f) > 1.0e-4f || Math.abs(effectsVolume - 0.8f) > 1.0e-4f
                || Math.abs(ambientVolume - 0.65f) > 1.0e-4f || audioMuted || !audioDeviceId.isEmpty();
        renderDistance = 6;
        fov = 70.0f;
        vsync = true;
        windowMode = WindowMode.WINDOWED;
        resolutionWidth = 1280;
        resolutionHeight = 720;
        particleLevel = 2;
        smoothLighting = false;
        themeId = UiTheme.DARK.id();
        nonContrastThemeId = UiTheme.DARK.id();
        languageCode = UiStrings.ENGLISH;
        uiScale = UI_SCALE_AUTO;
        reducedMotion = false;
        subtitles = false;
        mouseSensitivity = 1.0f;
        invertY = false;
        touchControls = false;
        masterVolume = 0.8f;
        musicVolume = 0.6f;
        effectsVolume = 0.8f;
        ambientVolume = 0.65f;
        audioMuted = false;
        audioDeviceId = "";
        if (changed) {
            fire();
        }
    }

    private void fire() {
        for (int index = 0; index < listeners.size(); index++) {
            listeners.get(index).run();
        }
    }

    public int renderDistance() {
        return renderDistance;
    }

    public void setRenderDistance(int value) {
        int clamped = Math.max(MIN_RENDER_DISTANCE, Math.min(MAX_RENDER_DISTANCE, value));
        if (clamped != renderDistance) {
            renderDistance = clamped;
            fire();
        }
    }

    public float fov() {
        return fov;
    }

    public void setFov(float value) {
        float clamped = clamp(value, MIN_FOV, MAX_FOV);
        if (Math.abs(clamped - fov) > 1.0e-4f) {
            fov = clamped;
            fire();
        }
    }

    public boolean vsync() {
        return vsync;
    }

    public void setVsync(boolean value) {
        if (value != vsync) {
            vsync = value;
            fire();
        }
    }

    public WindowMode windowMode() {
        return windowMode;
    }

    public void setWindowMode(WindowMode mode) {
        WindowMode next = mode == null ? WindowMode.WINDOWED : mode;
        if (next != windowMode) {
            windowMode = next;
            fire();
        }
    }

    public int resolutionWidth() {
        return resolutionWidth;
    }

    public int resolutionHeight() {
        return resolutionHeight;
    }

    public Resolution resolution() {
        return new Resolution(resolutionWidth, resolutionHeight);
    }

    public void setResolution(int width, int height) {
        int w = clampInt(width, 1, MAX_RESOLUTION);
        int h = clampInt(height, 1, MAX_RESOLUTION);
        if (w != resolutionWidth || h != resolutionHeight) {
            resolutionWidth = w;
            resolutionHeight = h;
            fire();
        }
    }

    public int particleLevel() {
        return particleLevel;
    }

    public void setParticleLevel(int value) {
        int clamped = Math.max(0, Math.min(3, value));
        if (clamped != particleLevel) {
            particleLevel = clamped;
            fire();
        }
    }

    public boolean smoothLighting() {
        return smoothLighting;
    }

    public void setSmoothLighting(boolean value) {
        if (value != smoothLighting) {
            smoothLighting = value;
            fire();
        }
    }

    public String themeId() {
        return themeId;
    }

    public void setThemeId(String value) {
        String normalized = value == null || value.isBlank() ? UiTheme.DARK.id() : value.trim();
        if (normalized.equals(themeId)) {
            return;
        }
        if (!normalized.equals(UiTheme.HIGH_CONTRAST.id())) {
            nonContrastThemeId = normalized;
        }
        themeId = normalized;
        fire();
    }

    public boolean isHighContrast() {
        return UiTheme.HIGH_CONTRAST.id().equals(themeId);
    }

    /** 切换到高对比度主题或恢复之前的非对比度主题。 */
    public void setHighContrast(boolean value) {
        setThemeId(value ? UiTheme.HIGH_CONTRAST.id() : nonContrastThemeId);
    }

    public String languageCode() {
        return languageCode;
    }

    public void setLanguageCode(String value) {
        String normalized = UiStrings.normalize(value == null ? UiStrings.ENGLISH : value);
        if (!normalized.equals(languageCode)) {
            languageCode = normalized;
            fire();
        }
    }

    /** 选定 UI 尺度；{@link #UI_SCALE_AUTO}（0）表示由分辨率/DPI 导出。 */
    public float uiScale() {
        return uiScale;
    }

    public boolean isUiScaleAuto() {
        return Math.abs(uiScale - UI_SCALE_AUTO) <= 1.0e-4f;
    }

    public void setUiScale(float value) {
        float next;
        if (!Float.isFinite(value) || value <= UI_SCALE_AUTO) {
            next = UI_SCALE_AUTO;
        } else {
            next = snap(clamp(value, MIN_UI_SCALE, MAX_UI_SCALE), 0.25f);
        }
        if (Math.abs(next - uiScale) > 1.0e-4f) {
            uiScale = next;
            fire();
        }
    }

    public boolean reducedMotion() {
        return reducedMotion;
    }

    public void setReducedMotion(boolean value) {
        if (value != reducedMotion) {
            reducedMotion = value;
            fire();
        }
    }

    public boolean subtitles() {
        return subtitles;
    }

    public void setSubtitles(boolean value) {
        if (value != subtitles) {
            subtitles = value;
            fire();
        }
    }

    public float mouseSensitivity() {
        return mouseSensitivity;
    }

    public void setMouseSensitivity(float value) {
        float clamped = snap(clamp(value, 0.2f, 3.0f), 0.05f);
        if (Math.abs(clamped - mouseSensitivity) > 1.0e-4f) {
            mouseSensitivity = clamped;
            fire();
        }
    }

    public boolean invertY() {
        return invertY;
    }

    public void setInvertY(boolean value) {
        if (value != invertY) {
            invertY = value;
            fire();
        }
    }

    public boolean touchControls() {
        return touchControls;
    }

    public void setTouchControls(boolean value) {
        if (value != touchControls) {
            touchControls = value;
            fire();
        }
    }

    public float masterVolume() {
        return masterVolume;
    }

    public void setMasterVolume(float value) {
        float clamped = clamp(value, 0.0f, 1.0f);
        if (Math.abs(clamped - masterVolume) > 1.0e-4f) {
            masterVolume = clamped;
            fire();
        }
    }

    public float musicVolume() {
        return musicVolume;
    }

    public void setMusicVolume(float value) {
        float clamped = clamp(value, 0.0f, 1.0f);
        if (Math.abs(clamped - musicVolume) > 1.0e-4f) {
            musicVolume = clamped;
            fire();
        }
    }

    public float effectsVolume() {
        return effectsVolume;
    }

    public float ambientVolume() {
        return ambientVolume;
    }

    public void setAmbientVolume(float value) {
        float clamped = clamp(value, 0.0f, 1.0f);
        if (Math.abs(clamped - ambientVolume) > 1.0e-4f) {
            ambientVolume = clamped;
            fire();
        }
    }

    public boolean audioMuted() {
        return audioMuted;
    }

    public void setAudioMuted(boolean value) {
        if (value != audioMuted) {
            audioMuted = value;
            fire();
        }
    }

    public String audioDeviceId() {
        return audioDeviceId;
    }

    public void setAudioDeviceId(String value) {
        String normalized = value == null ? "" : value.trim();
        if (!normalized.equals(audioDeviceId)) {
            audioDeviceId = normalized;
            fire();
        }
    }

    /** {@code AudioEngine} 的当前音频滑块/静音/设备的快照。 */
    public dev.modvoxel.api.sound.AudioSettings audioSettings() {
        return new dev.modvoxel.api.sound.AudioSettings(
                masterVolume, musicVolume, effectsVolume, ambientVolume,
                audioMuted, dev.modvoxel.api.sound.AudioSettings.DEFAULT_VOICES, audioDeviceId);
    }

    public void setEffectsVolume(float value) {
        float clamped = clamp(value, 0.0f, 1.0f);
        if (Math.abs(clamped - effectsVolume) > 1.0e-4f) {
            effectsVolume = clamped;
            fire();
        }
    }

    /**
     * 有效的虚拟画布比例：{@link UiViewport#AUTO_SCALE} 表示自动，否则选择固定比例（1x/1.5x/2x/3x）。
     */
    public float effectiveUiScale() {
        if (isUiScaleAuto()) {
            return UiViewport.AUTO_SCALE;
        }
        return Math.max(MIN_UI_SCALE, Math.min(MAX_UI_SCALE, uiScale));
    }

    public String backendName() {
        return backendName;
    }

    public void setBackendName(String value) {
        this.backendName = value == null ? "" : value;
    }

    public void setVsyncSilently(boolean value) {
        this.vsync = value;
    }

    public void setInvertYSilently(boolean value) {
        this.invertY = value;
    }

    public void setTouchControlsSilently(boolean value) {
        this.touchControls = value;
    }

    public void setMouseSensitivitySilently(float value) {
        this.mouseSensitivity = clamp(value, 0.2f, 3.0f);
    }

    public void setFovSilently(float value) {
        this.fov = clamp(value, MIN_FOV, MAX_FOV);
    }

    public void setRenderDistanceSilently(int value) {
        this.renderDistance = Math.max(MIN_RENDER_DISTANCE, Math.min(MAX_RENDER_DISTANCE, value));
    }

    public void setThemeIdSilently(String value) {
        String normalized = value == null || value.isBlank() ? UiTheme.DARK.id() : value.trim();
        try {
            normalized = UiTheme.byId(normalized).id();
        } catch (IllegalArgumentException unknown) {
            normalized = UiTheme.DARK.id();
        }
        themeId = normalized;
        if (!UiTheme.HIGH_CONTRAST.id().equals(normalized)) {
            nonContrastThemeId = normalized;
        }
    }

    public void setLanguageCodeSilently(String value) {
        languageCode = UiStrings.normalize(value == null ? UiStrings.ENGLISH : value);
    }

    public void setUiScaleSilently(float value) {
        if (!Float.isFinite(value) || value <= UI_SCALE_AUTO) {
            uiScale = UI_SCALE_AUTO;
        } else {
            uiScale = snap(clamp(value, MIN_UI_SCALE, MAX_UI_SCALE), 0.25f);
        }
    }

    public void setWindowModeSilently(WindowMode mode) {
        windowMode = mode == null ? WindowMode.WINDOWED : mode;
    }

    public void setResolutionSilently(int width, int height) {
        resolutionWidth = clampInt(width, 1, MAX_RESOLUTION);
        resolutionHeight = clampInt(height, 1, MAX_RESOLUTION);
    }

    public void setReducedMotionSilently(boolean value) {
        reducedMotion = value;
    }

    public void setSubtitlesSilently(boolean value) {
        subtitles = value;
    }

    public void setParticleLevelSilently(int value) {
        particleLevel = Math.max(0, Math.min(3, value));
    }

    public void setSmoothLightingSilently(boolean value) {
        smoothLighting = value;
    }

    public void setVolumesSilently(float master, float music, float effects) {
        setAudioVolumesSilently(master, music, effects, ambientVolume);
    }

    public void setAudioVolumesSilently(float master, float music, float effects, float ambient) {
        masterVolume = clamp(master, 0.0f, 1.0f);
        musicVolume = clamp(music, 0.0f, 1.0f);
        effectsVolume = clamp(effects, 0.0f, 1.0f);
        ambientVolume = clamp(ambient, 0.0f, 1.0f);
    }

    public void setAudioMutedSilently(boolean value) {
        audioMuted = value;
    }

    public void setAudioDeviceIdSilently(String value) {
        audioDeviceId = value == null ? "" : value.trim();
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp(float value, float min, float max) {
        if (!Float.isFinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    private static float snap(float value, float step) {
        return Math.round(value / step) * step;
    }
}
