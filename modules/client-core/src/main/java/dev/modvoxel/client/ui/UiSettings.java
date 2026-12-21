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

    private static final UiSettingsDefaults.Data DEFAULTS = UiSettingsDefaults.data();
    private static final UiSettingsDefaults.Defaults DEFAULT_VALUES = DEFAULTS.defaults();
    private static final UiSettingsDefaults.Bounds BOUNDS = DEFAULTS.bounds();
    private static final WindowMode DEFAULT_WINDOW_MODE = WindowMode.valueOf(DEFAULT_VALUES.windowMode());

    public static final int MIN_RENDER_DISTANCE = BOUNDS.renderDistanceMin();
    public static final int MAX_RENDER_DISTANCE = BOUNDS.renderDistanceMax();
    public static final float MIN_FOV = BOUNDS.fovMin();
    public static final float MAX_FOV = BOUNDS.fovMax();
    public static final float UI_SCALE_AUTO = UiViewport.AUTO_SCALE;
    public static final float MIN_UI_SCALE = BOUNDS.uiScaleMin();
    public static final float MAX_UI_SCALE = BOUNDS.uiScaleMax();
    public static final float[] UI_SCALE_PRESETS = toFloatArray(BOUNDS.uiScalePresets());
    public static final int MAX_RESOLUTION = BOUNDS.maxResolution();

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

    private int renderDistance = DEFAULT_VALUES.renderDistance();
    private float fov = DEFAULT_VALUES.fov();
    private boolean vsync = DEFAULT_VALUES.vsync();
    private WindowMode windowMode = DEFAULT_WINDOW_MODE;
    private int resolutionWidth = DEFAULT_VALUES.resolutionWidth();
    private int resolutionHeight = DEFAULT_VALUES.resolutionHeight();
    private int particleLevel = DEFAULT_VALUES.particleLevel();
    private boolean smoothLighting = DEFAULT_VALUES.smoothLighting();
    private String themeId = DEFAULT_VALUES.themeId();
    private String nonContrastThemeId = DEFAULT_VALUES.themeId();
    private String languageCode = DEFAULT_VALUES.language();
    private float uiScale = DEFAULT_VALUES.uiScale();
    private boolean reducedMotion = DEFAULT_VALUES.reducedMotion();
    private boolean subtitles = DEFAULT_VALUES.subtitles();
    private float mouseSensitivity = DEFAULT_VALUES.mouseSensitivity();
    private boolean invertY = DEFAULT_VALUES.invertY();
    private boolean touchControls = DEFAULT_VALUES.touchControls();
    private float masterVolume = DEFAULT_VALUES.masterVolume();
    private float musicVolume = DEFAULT_VALUES.musicVolume();
    private float effectsVolume = DEFAULT_VALUES.effectsVolume();
    private float ambientVolume = DEFAULT_VALUES.ambientVolume();
    private boolean audioMuted = DEFAULT_VALUES.audioMuted();
    private String audioDeviceId = DEFAULT_VALUES.audioDeviceId();
    private String backendName = DEFAULT_VALUES.backendName();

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
        UiSettingsDefaults.Defaults defaults = DEFAULT_VALUES;
        boolean changed = renderDistance != defaults.renderDistance()
                || Math.abs(fov - defaults.fov()) > 1.0e-4f || vsync != defaults.vsync()
                || windowMode != DEFAULT_WINDOW_MODE
                || resolutionWidth != defaults.resolutionWidth() || resolutionHeight != defaults.resolutionHeight()
                || particleLevel != defaults.particleLevel() || smoothLighting != defaults.smoothLighting()
                || !defaults.themeId().equals(themeId)
                || !defaults.language().equals(languageCode)
                || Math.abs(uiScale - defaults.uiScale()) > 1.0e-4f
                || reducedMotion != defaults.reducedMotion() || subtitles != defaults.subtitles()
                || Math.abs(mouseSensitivity - defaults.mouseSensitivity()) > 1.0e-4f
                || invertY != defaults.invertY() || touchControls != defaults.touchControls()
                || Math.abs(masterVolume - defaults.masterVolume()) > 1.0e-4f
                || Math.abs(musicVolume - defaults.musicVolume()) > 1.0e-4f
                || Math.abs(effectsVolume - defaults.effectsVolume()) > 1.0e-4f
                || Math.abs(ambientVolume - defaults.ambientVolume()) > 1.0e-4f
                || audioMuted != defaults.audioMuted()
                || !defaults.audioDeviceId().equals(audioDeviceId);
        renderDistance = defaults.renderDistance();
        fov = defaults.fov();
        vsync = defaults.vsync();
        windowMode = DEFAULT_WINDOW_MODE;
        resolutionWidth = defaults.resolutionWidth();
        resolutionHeight = defaults.resolutionHeight();
        particleLevel = defaults.particleLevel();
        smoothLighting = defaults.smoothLighting();
        themeId = defaults.themeId();
        nonContrastThemeId = defaults.themeId();
        languageCode = defaults.language();
        uiScale = defaults.uiScale();
        reducedMotion = defaults.reducedMotion();
        subtitles = defaults.subtitles();
        mouseSensitivity = defaults.mouseSensitivity();
        invertY = defaults.invertY();
        touchControls = defaults.touchControls();
        masterVolume = defaults.masterVolume();
        musicVolume = defaults.musicVolume();
        effectsVolume = defaults.effectsVolume();
        ambientVolume = defaults.ambientVolume();
        audioMuted = defaults.audioMuted();
        audioDeviceId = defaults.audioDeviceId();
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
        WindowMode next = mode == null ? DEFAULT_WINDOW_MODE : mode;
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
        int clamped = Math.max(BOUNDS.particleMin(), Math.min(BOUNDS.particleMax(), value));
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
        String normalized = value == null || value.isBlank() ? DEFAULT_VALUES.themeId() : value.trim();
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
        String normalized = UiStrings.normalize(value == null ? DEFAULT_VALUES.language() : value);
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
            next = snap(clamp(value, MIN_UI_SCALE, MAX_UI_SCALE), BOUNDS.uiScaleStep());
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
        float clamped = snap(clamp(value, BOUNDS.mouseSensitivityMin(), BOUNDS.mouseSensitivityMax()),
                BOUNDS.mouseSensitivityStep());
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
        float clamped = clamp(value, BOUNDS.volumeMin(), BOUNDS.volumeMax());
        if (Math.abs(clamped - masterVolume) > 1.0e-4f) {
            masterVolume = clamped;
            fire();
        }
    }

    public float musicVolume() {
        return musicVolume;
    }

    public void setMusicVolume(float value) {
        float clamped = clamp(value, BOUNDS.volumeMin(), BOUNDS.volumeMax());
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
        float clamped = clamp(value, BOUNDS.volumeMin(), BOUNDS.volumeMax());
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
        float clamped = clamp(value, BOUNDS.volumeMin(), BOUNDS.volumeMax());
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
        this.mouseSensitivity = clamp(value, BOUNDS.mouseSensitivityMin(), BOUNDS.mouseSensitivityMax());
    }

    public void setFovSilently(float value) {
        this.fov = clamp(value, MIN_FOV, MAX_FOV);
    }

    public void setRenderDistanceSilently(int value) {
        this.renderDistance = Math.max(MIN_RENDER_DISTANCE, Math.min(MAX_RENDER_DISTANCE, value));
    }

    public void setThemeIdSilently(String value) {
        String normalized = value == null || value.isBlank() ? DEFAULT_VALUES.themeId() : value.trim();
        try {
            normalized = UiTheme.byId(normalized).id();
        } catch (IllegalArgumentException unknown) {
            normalized = DEFAULT_VALUES.themeId();
        }
        themeId = normalized;
        if (!UiTheme.HIGH_CONTRAST.id().equals(normalized)) {
            nonContrastThemeId = normalized;
        }
    }

    public void setLanguageCodeSilently(String value) {
        languageCode = UiStrings.normalize(value == null ? DEFAULT_VALUES.language() : value);
    }

    public void setUiScaleSilently(float value) {
        if (!Float.isFinite(value) || value <= UI_SCALE_AUTO) {
            uiScale = UI_SCALE_AUTO;
        } else {
            uiScale = snap(clamp(value, MIN_UI_SCALE, MAX_UI_SCALE), BOUNDS.uiScaleStep());
        }
    }

    public void setWindowModeSilently(WindowMode mode) {
        windowMode = mode == null ? DEFAULT_WINDOW_MODE : mode;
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
        particleLevel = Math.max(BOUNDS.particleMin(), Math.min(BOUNDS.particleMax(), value));
    }

    public void setSmoothLightingSilently(boolean value) {
        smoothLighting = value;
    }

    public void setVolumesSilently(float master, float music, float effects) {
        setAudioVolumesSilently(master, music, effects, ambientVolume);
    }

    public void setAudioVolumesSilently(float master, float music, float effects, float ambient) {
        masterVolume = clamp(master, BOUNDS.volumeMin(), BOUNDS.volumeMax());
        musicVolume = clamp(music, BOUNDS.volumeMin(), BOUNDS.volumeMax());
        effectsVolume = clamp(effects, BOUNDS.volumeMin(), BOUNDS.volumeMax());
        ambientVolume = clamp(ambient, BOUNDS.volumeMin(), BOUNDS.volumeMax());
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

    private static float[] toFloatArray(java.util.List<Float> values) {
        float[] result = new float[values.size()];
        for (int index = 0; index < values.size(); index++) {
            result[index] = values.get(index);
        }
        return result;
    }
}
