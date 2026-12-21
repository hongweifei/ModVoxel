package dev.modvoxel.desktop.session;

import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.ui.UiViewport;
import dev.modvoxel.desktop.client.ClientWindow;
import dev.modvoxel.desktop.config.ClientDefaults;
import dev.modvoxel.render.RenderException;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 驱动五阶段实时调整大小/DPI 冒烟测试（{@code --resize-test}）：应用每个目标大小，验证帧缓冲区和视口，记录每个阶段捕获的诊断和名称。
 */
final class ResizeSmoke {

    static final int STAGES = 5;
    static final int STAGE_FRAMES = 6;

    private final SessionContext ctx;
    private final List<String> stageResults = new ArrayList<>();

    ResizeSmoke(SessionContext ctx) {
        this.ctx = ctx;
    }

    boolean enabled() {
        return ctx.options.resizeTest();
    }

    int stageForFrame(int renderedFrames) {
        return renderedFrames / STAGE_FRAMES;
    }

    int frameInStage(int renderedFrames) {
        return renderedFrames % STAGE_FRAMES;
    }

    void applyStage(int stage) {
        int[] target = target(stage);
        ClientWindow.WindowChangeResult result = ctx.window.applyWindowMode(
                UiSettings.WindowMode.WINDOWED, target[0], target[1]);
        if (!result.success()) {
            throw new RenderException("Resize stage " + stage + " failed: " + result.message());
        }
        ctx.window.pollEvents();
        ctx.ui.handleWindowResize();
        if (ctx.window.framebufferWidth() <= 0 || ctx.window.framebufferHeight() <= 0) {
            throw new RenderException("Resize stage " + stage + " produced an empty framebuffer");
        }
        UiViewport viewport = ctx.uiHost.viewport();
        String line = String.format(Locale.ROOT,
                "RESIZE stage=%d requested=%dx%d framebuffer=%dx%d virtual=%.0fx%.0f scale=%.2f contentScale=%.2f",
                stage, target[0], target[1], ctx.window.framebufferWidth(), ctx.window.framebufferHeight(),
                viewport.virtualWidth(), viewport.virtualHeight(), viewport.scale(), ctx.window.contentScale());
        stageResults.add(line);
        System.out.println(line);
        System.out.flush();
    }

    private int[] target(int stage) {
        ClientDefaults defaults = ClientDefaults.get();
        return switch (stage) {
            case 0 -> new int[] {ctx.options.width(), ctx.options.height()};
            case 1 -> new int[] {defaults.windowWidth(), defaults.windowHeight()};
            case 2 -> new int[] {1920, 1080};
            case 3 -> new int[] {1280, 720};
            default -> new int[] {640, 360};
        };
    }

    static Path screenshotPath(Path base, int stage, int width, int height) {
        String name = base.getFileName() == null ? "screen.png" : base.getFileName().toString();
        String stem = name.toLowerCase(Locale.ROOT).endsWith(".png")
                ? name.substring(0, name.length() - 4) : name;
        Path parent = base.getParent();
        String fileName = String.format(Locale.ROOT, "%s-%dm%d.png", stem, stage + 1, height);
        return parent == null ? Path.of(fileName) : parent.resolve(fileName);
    }

    void logScreenshot(int stage, Path capturePath) {
        System.out.printf(Locale.ROOT, "RESIZE-SHOT stage=%d framebuffer=%dx%d path=%s%n",
                stage, ctx.window.framebufferWidth(), ctx.window.framebufferHeight(),
                capturePath.toAbsolutePath());
        System.out.flush();
    }

    void verifyAndPrint(Path screenshot, int resizeScreenshots) {
        if (screenshot != null && resizeScreenshots != STAGES) {
            throw new RenderException("Resize test captured " + resizeScreenshots + " of "
                    + STAGES + " expected screenshots");
        }
        System.out.printf(Locale.ROOT, "RESIZE-TEST %s stages=%d screenshots=%d%n",
                stageResults.size() == STAGES ? "OK" : "INCOMPLETE",
                stageResults.size(), resizeScreenshots);
    }
}
