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
                        "Unknown screen '" + value + "'; expected one of: "
                                + String.join(", ", ClientDefaults.get().cli("screen").allowed()));
            };
        }
    }

    public ClientOptions {
        ClientDefaults defaults = ClientDefaults.get();
        Objects.requireNonNull(modsDirectory, "modsDirectory");
        Objects.requireNonNull(backend, "backend");
        Objects.requireNonNull(screen, "screen");
        if (theme == null || theme.isBlank()) {
            throw new IllegalArgumentException("--theme must not be blank");
        }
        try {
            theme = UiTheme.byId(theme).id();
        } catch (IllegalArgumentException unknown) {
            throw new IllegalArgumentException("Unknown theme '" + theme + "'; expected one of: "
                    + String.join(", ", defaults.setting("theme").allowed()));
        }
        if (language == null) {
            throw new IllegalArgumentException("--language must not be null");
        }
        language = UiStrings.of(language).languageCode();
        ClientDefaults.Spec uiScaleSpec = defaults.setting("uiScale");
        double uiScaleMin = uiScaleSpec.min();
        double uiScaleMax = uiScaleSpec.max();
        double uiScaleAuto = uiScaleSpec.requireAuto();
        if (!Float.isFinite(uiScale)
                || (uiScale != uiScaleAuto && (uiScale < uiScaleMin || uiScale > uiScaleMax))) {
            throw new IllegalArgumentException("--ui-scale must be 'auto' or finite in ["
                    + formatDecimalBound(uiScaleMin) + ", " + formatDecimalBound(uiScaleMax) + "]");
        }
        int minWidth = defaults.window("width").minInt();
        int minHeight = defaults.window("height").minInt();
        if (width < minWidth || height < minHeight) {
            throw new IllegalArgumentException("Window dimensions must be positive, got " + width + "x" + height);
        }
        if (frames < defaults.cli("frames").minInt()) {
            throw new IllegalArgumentException("--frames must not be negative");
        }
        ClientDefaults.Spec timeOfDaySpec = defaults.cli("timeOfDay");
        double minTime = timeOfDaySpec.min();
        double maxTime = timeOfDaySpec.max();
        if (!Float.isFinite(timeOfDay) || timeOfDay < minTime || timeOfDay > maxTime) {
            throw new IllegalArgumentException("--time-of-day must be finite and in ["
                    + formatBound(minTime) + ", " + formatBound(maxTime) + "]");
        }
        modsDirectory = modsDirectory.toAbsolutePath().normalize();
        if (timeOfDay == maxTime) {
            timeOfDay = (float) minTime;
        }
        if (resizeTest) {
            frames = Math.max(frames, defaults.resizeTestMinFrames());
        }
        audioDevice = audioDevice == null ? "" : audioDevice.trim();
    }

    private static String formatBound(double value) {
        return value == Math.rint(value) && Math.abs(value) < 1.0e15
                ? Long.toString((long) value) : Double.toString(value);
    }

    private static String formatDecimalBound(double value) {
        return Double.toString(value);
    }

    public static String usage() {
        ClientDefaults defaults = ClientDefaults.get();
        ClientDefaults.Spec timeOfDaySpec = defaults.cli("timeOfDay");
        ClientDefaults.Spec uiScaleSpec = defaults.setting("uiScale");
        return "Usage: modvoxel-desktop [--mods <dir>] [--backend "
                + String.join("|", defaults.cli("backend").allowed())
                + "] [--width <px>] [--height <px>] [--frames <count>] [--screenshot <file.png>]"
                + " [--seed <long>] [--fly] [--time-of-day <"
                + formatBound(timeOfDaySpec.min()) + ".." + formatBound(timeOfDaySpec.max()) + ">] [--demo]"
                + " [--screen " + String.join("|", defaults.cli("screen").allowed()) + "]"
                + " [--theme " + String.join("|", defaults.setting("theme").allowed())
                + "] [--ui-scale auto|" + formatDecimalBound(uiScaleSpec.min()) + ".."
                + formatDecimalBound(uiScaleSpec.max()) + "] [--language "
                + String.join("|", defaults.setting("language").allowed()) + "]"
                + " [--benchmark] [--vsync|--no-vsync] [--underwater] [--water-view] [--ime-debug]"
                + " [--resize-test] [--no-config] [--no-audio] [--audio-test] [--audio-device <id>]"
                + " [--audio-export <dir>]";
    }

    public static ClientOptions parse(String[] args) {
        ClientDefaults defaults = ClientDefaults.get();
        Path mods = Path.of(defaults.cliString("mods"));
        BackendKind backend = parseBackend(defaults.cliString("backend"));
        int width = defaults.windowWidth();
        int height = defaults.windowHeight();
        int frames = defaults.cliInt("frames");
        Path screenshot = null;
        long seed = defaults.cliLong("seed");
        boolean fly = defaults.cliBool("fly");
        float timeOfDay = defaults.cliFloat("timeOfDay");
        boolean demo = defaults.cliBool("demo");
        ScreenOption screen = ScreenOption.parse(defaults.cliString("screen"));
        boolean benchmark = defaults.cliBool("benchmark");
        boolean defaultVsync = defaults.cliBool("vsync");
        Boolean vsyncFlag = null;
        boolean underwater = defaults.cliBool("underwater");
        boolean waterView = defaults.cliBool("waterView");
        boolean imeDebug = defaults.cliBool("imeDebug");
        String theme = defaults.defaultTheme();
        float uiScale = defaults.defaultUiScale();
        String language = defaults.defaultLanguage();
        boolean noConfig = defaults.cliBool("noConfig");
        boolean resizeTest = defaults.cliBool("resizeTest");
        boolean noAudio = defaults.cliBool("noAudio");
        boolean audioTest = defaults.cliBool("audioTest");
        String audioDevice = defaults.cliString("audioDevice");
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
                    uiScale = value.equalsIgnoreCase("auto")
                            ? (float) defaults.setting("uiScale").requireAuto()
                            : parseFloat(value, flag);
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
            width = defaults.resizeTestWidth();
            height = defaults.resizeTestHeight();
        }
        boolean vsync = vsyncFlag != null ? vsyncFlag : defaultVsync && !benchmark;
        return new ClientOptions(mods, backend, width, height, frames, screenshot, seed,
                fly, timeOfDay, demo, screen, benchmark, vsync, underwater, waterView, imeDebug,
                theme, uiScale, language, noConfig, resizeTest, noAudio, audioTest, audioDevice, audioExport);
    }

    public static BackendKind parseBackend(String value) {
        ClientDefaults.Spec spec = ClientDefaults.get().cli("backend");
        if (!spec.allowed().contains(value)) {
            throw new IllegalArgumentException("Unknown or unsupported backend '" + value
                    + "'; expected one of: " + String.join(", ", spec.allowed()));
        }
        return switch (value) {
            case "opengl" -> BackendKind.OPENGL;
            case "gles" -> BackendKind.OPENGL_ES;
            case "vulkan" -> BackendKind.VULKAN;
            default -> throw new IllegalArgumentException("Unsupported backend '" + value + "'");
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
