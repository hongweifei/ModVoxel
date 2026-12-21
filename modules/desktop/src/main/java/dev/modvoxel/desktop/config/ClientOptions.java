package dev.modvoxel.desktop.config;

import dev.modvoxel.client.ui.UiStrings;
import dev.modvoxel.client.ui.UiTheme;
import dev.modvoxel.render.BackendKind;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 解析桌面客户端命令行选项。
 *
 * @param modsDirectory 扫描目录中的模组 jar 与已解包模组
 * @param backend 使用 {@code --backend} 选择图形后端
 * @param width 初始窗口宽度（以像素为单位）
 * @param height 初始窗口高度（以像素为单位）
 * @param frames 退出前渲染的帧数量；0 运行直到窗口关闭
 * @param screenshot 可选 PNG 在最后渲染的帧上捕获的输出路径
 * @param seed 世界生成种子
 * @param fly 以自由飞行模式开始，不走步行模式
 * @param timeOfDay 一天中的标准化初始时间为 {@code [0, 1)}（0 黎明、0.25 中午、0.5 黄昏、0.75 午夜）
 * @param demo 在生成附近放置一个小展示柜，展示方块形状、材料和实体
 * @param screen 启动界面/覆盖（{@code none}、{@code inventory} 或
 * {@code inventory-crafting}/{@code inventory-equipment}、{@code pause} 或 {@code pause-confirm}、{@code debug}、{@code sign} 或 UI 画廊界面之一：{@code title}、{@code worlds}、{@code settings}、{@code settings-controls}、{@code settings-audio}、{@code settings-language}、{@code settings-accessibility}、{@code settings-mods}、{@code settings-about}、{@code chat}、{@code death}、{@code loading}、{@code hud}、{@code container}、{@code furnace}）
 * @param imeDebug 将 IME 焦点/预编辑/提交/候选矩形诊断记录到标准输出
 * @param theme 启动 UI 主题 id （{@code dark}，{@code light}，{@code high-contrast}）
 * @param uiScale 用户 UI 缩放倍数（0/自动以可读的虚拟画布为目标；1.0 =
 * 每个帧缓冲区像素一个虚拟单元）
 * @param language UI 语言代码（{@code en_us} 或 {@code zh_cn}）
 * @param noConfig 禁用加载/保存 {@code ~/.modvoxel/client.properties}
 * @param resizeTest 运行五阶段实时调整大小/DPI 烟雾超过 30 帧
 * @param noAudio 禁用音频输出和 VOICE/环境启动（无头/CI 运行）
 * @param audioTest 运行无头程序合成/混频器自检并退出
 * @param audioDevice 输出设备 ID 覆盖；空选择配置/默认设备
 */
public record ClientOptions(
        Path modsDirectory,
        BackendKind backend,
        int width,
        int height,
        int frames,
        Path screenshot,
        long seed,
        boolean fly,
        float timeOfDay,
        boolean demo,
        ScreenOption screen,
        boolean benchmark,
        boolean vsync,
        boolean underwater,
        boolean waterView,
        boolean imeDebug,
        String theme,
        float uiScale,
        String language,
        boolean noConfig,
        boolean resizeTest,
        boolean noAudio,
        boolean audioTest,
        String audioDevice,
        Path audioExport) {

    /** 启动界面或从命令行请求覆盖。 */
    public enum ScreenOption {
        NONE,
        INVENTORY,
        INVENTORY_CRAFTING,
        INVENTORY_EQUIPMENT,
        PAUSE,
        PAUSE_CONFIRM,
        DEBUG,
        SIGN,
        TITLE,
        WORLDS,
        SETTINGS,
        SETTINGS_CONTROLS,
        SETTINGS_AUDIO,
        SETTINGS_LANGUAGE,
        SETTINGS_ACCESSIBILITY,
        SETTINGS_MODS,
        SETTINGS_ABOUT,
        CHAT,
        DEATH,
        LOADING,
        HUD,
        CONTAINER,
        FURNACE,
        ICONS;

        public static ScreenOption parse(String value) {
            return switch (value) {
                case "none" -> NONE;
                case "inventory" -> INVENTORY;
                case "inventory-crafting" -> INVENTORY_CRAFTING;
                case "inventory-equipment" -> INVENTORY_EQUIPMENT;
                case "pause" -> PAUSE;
                case "pause-confirm" -> PAUSE_CONFIRM;
                case "debug" -> DEBUG;
                case "sign" -> SIGN;
                case "title" -> TITLE;
                case "worlds" -> WORLDS;
                case "settings" -> SETTINGS;
                case "settings-controls" -> SETTINGS_CONTROLS;
                case "settings-audio" -> SETTINGS_AUDIO;
                case "settings-language" -> SETTINGS_LANGUAGE;
                case "settings-accessibility" -> SETTINGS_ACCESSIBILITY;
                case "settings-mods" -> SETTINGS_MODS;
                case "settings-about" -> SETTINGS_ABOUT;
                case "chat" -> CHAT;
                case "death" -> DEATH;
                case "loading" -> LOADING;
                case "hud" -> HUD;
                case "container" -> CONTAINER;
                case "furnace" -> FURNACE;
                case "icons" -> ICONS;
                default -> throw new IllegalArgumentException(
                        "Unknown screen '" + value + "'; expected one of: none, inventory, inventory-crafting,"
                                + " inventory-equipment, pause, pause-confirm, debug, sign,"
                                + " title, worlds, settings, settings-controls, settings-audio,"
                                + " settings-language, settings-accessibility, settings-mods,"
                                + " settings-about, chat, death, loading, hud, container, furnace, icons");
            };
        }
    }

    public ClientOptions {
        Objects.requireNonNull(modsDirectory, "modsDirectory");
        Objects.requireNonNull(backend, "backend");
        Objects.requireNonNull(screen, "screen");
        if (theme == null || theme.isBlank()) {
            throw new IllegalArgumentException("--theme must not be blank");
        }
        try {
            theme = UiTheme.byId(theme).id();
        } catch (IllegalArgumentException unknown) {
            throw new IllegalArgumentException("Unknown theme '" + theme + "'; expected one of: dark, light, high-contrast");
        }
        if (language == null) {
            throw new IllegalArgumentException("--language must not be null");
        }
        language = UiStrings.of(language).languageCode();
        if (!Float.isFinite(uiScale) || (uiScale != 0.0f && (uiScale < 0.5f || uiScale > 3.0f))) {
            throw new IllegalArgumentException("--ui-scale must be 'auto' or finite in [0.5, 3.0]");
        }
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("Window dimensions must be positive, got " + width + "x" + height);
        }
        if (frames < 0) {
            throw new IllegalArgumentException("--frames must not be negative");
        }
        if (!Float.isFinite(timeOfDay) || timeOfDay < 0.0f || timeOfDay > 1.0f) {
            throw new IllegalArgumentException("--time-of-day must be finite and in [0, 1]");
        }
        modsDirectory = modsDirectory.toAbsolutePath().normalize();
        if (timeOfDay == 1.0f) {
            timeOfDay = 0.0f;
        }
        if (resizeTest) {
            frames = Math.max(frames, 30);
        }
        audioDevice = audioDevice == null ? "" : audioDevice.trim();
    }

    public static String usage() {
        return "Usage: modvoxel-desktop [--mods <dir>] [--backend opengl|gles|vulkan]"
                + " [--width <px>] [--height <px>] [--frames <count>] [--screenshot <file.png>]"
                + " [--seed <long>] [--fly] [--time-of-day <0..1>] [--demo]"
                + " [--screen none|inventory|inventory-crafting|inventory-equipment|pause|pause-confirm|debug|sign|"
                + "title|worlds|settings|settings-controls|settings-audio|settings-language|"
                + "settings-accessibility|settings-mods|settings-about|chat|death|loading|hud|container|furnace|icons]"
                + " [--theme dark|light|high-contrast] [--ui-scale auto|0.5..3.0] [--language en_us|zh_cn]"
                + " [--benchmark] [--vsync|--no-vsync] [--underwater] [--water-view] [--ime-debug]"
                + " [--resize-test] [--no-config] [--no-audio] [--audio-test] [--audio-device <id>]"
                + " [--audio-export <dir>]";
    }

    public static ClientOptions parse(String[] args) {
        Path mods = Path.of("mods");
        BackendKind backend = BackendKind.OPENGL;
        int width = 960;
        int height = 540;
        int frames = 0;
        Path screenshot = null;
        long seed = 0L;
        boolean fly = false;
        float timeOfDay = 0.25f;
        boolean demo = false;
        ScreenOption screen = ScreenOption.NONE;
        boolean benchmark = false;
        Boolean vsyncFlag = null;
        boolean underwater = false;
        boolean waterView = false;
        boolean imeDebug = false;
        String theme = "dark";
        float uiScale = 0.0f;
        String language = UiStrings.ENGLISH;
        boolean noConfig = false;
        boolean resizeTest = false;
        boolean noAudio = false;
        boolean audioTest = false;
        String audioDevice = "";
        Path audioExport = null;
        boolean widthSpecified = false;
        boolean heightSpecified = false;
        List<String> remaining = new ArrayList<>(List.of(args));
        while (!remaining.isEmpty()) {
            String flag = remaining.remove(0);
            switch (flag) {
                case "--mods" -> mods = Path.of(requireValue(remaining, flag));
                case "--backend" -> backend = parseBackend(requireValue(remaining, flag));
                case "--width" -> {
                    width = parseInt(requireValue(remaining, flag), flag);
                    widthSpecified = true;
                }
                case "--height" -> {
                    height = parseInt(requireValue(remaining, flag), flag);
                    heightSpecified = true;
                }
                case "--frames" -> frames = parseInt(requireValue(remaining, flag), flag);
                case "--screenshot" -> screenshot = Path.of(requireValue(remaining, flag));
                case "--seed" -> seed = parseLong(requireValue(remaining, flag), flag);
                case "--fly" -> fly = true;
                case "--time-of-day" -> timeOfDay = parseFloat(requireValue(remaining, flag), flag);
                case "--demo" -> demo = true;
                case "--screen" -> screen = ScreenOption.parse(requireValue(remaining, flag));
                case "--benchmark" -> benchmark = true;
                case "--vsync" -> vsyncFlag = true;
                case "--no-vsync" -> vsyncFlag = false;
                case "--underwater" -> underwater = true;
                case "--water-view" -> waterView = true;
                case "--ime-debug" -> imeDebug = true;
                case "--theme" -> theme = requireValue(remaining, flag).trim().toLowerCase(java.util.Locale.ROOT);
                case "--ui-scale" -> {
                    String value = requireValue(remaining, flag).trim();
                    uiScale = value.equalsIgnoreCase("auto") ? 0.0f : parseFloat(value, flag);
                }
                case "--language" -> language = requireValue(remaining, flag).trim().toLowerCase(java.util.Locale.ROOT);
                case "--resize-test" -> resizeTest = true;
                case "--no-config" -> noConfig = true;
                case "--no-audio" -> noAudio = true;
                case "--audio-test" -> audioTest = true;
                case "--audio-device" -> audioDevice = requireValue(remaining, flag).trim();
                case "--audio-export" -> audioExport = Path.of(requireValue(remaining, flag));
                default -> throw new IllegalArgumentException("Unknown option '" + flag + "'");
            }
        }
        if (resizeTest && !widthSpecified && !heightSpecified) {
            width = 1568;
            height = 1056;
        }
        boolean vsync = vsyncFlag != null ? vsyncFlag : !benchmark;
        return new ClientOptions(mods, backend, width, height, frames, screenshot, seed,
                fly, timeOfDay, demo, screen, benchmark, vsync, underwater, waterView, imeDebug,
                theme, uiScale, language, noConfig, resizeTest, noAudio, audioTest, audioDevice, audioExport);
    }

    public static BackendKind parseBackend(String value) {
        return switch (value) {
            case "opengl" -> BackendKind.OPENGL;
            case "gles" -> BackendKind.OPENGL_ES;
            case "vulkan" -> BackendKind.VULKAN;
            default -> throw new IllegalArgumentException(
                    "Unknown or unsupported backend '" + value + "'; expected one of: opengl, gles, vulkan");
        };
    }

    private static String requireValue(List<String> remaining, String flag) {
        if (remaining.isEmpty()) {
            throw new IllegalArgumentException("Option " + flag + " requires a value");
        }
        return remaining.remove(0);
    }

    private static int parseInt(String text, String flag) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Option " + flag + " expects an integer, got '" + text + "'", invalid);
        }
    }

    private static long parseLong(String text, String flag) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Option " + flag + " expects an integer, got '" + text + "'", invalid);
        }
    }

    private static float parseFloat(String text, String flag) {
        try {
            return Float.parseFloat(text);
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Option " + flag + " expects a number, got '" + text + "'", invalid);
        }
    }
}
