package dev.modvoxel.app;

import dev.modvoxel.api.ResourceLocation;

import java.util.List;

/**
 * 默认无头入口点。从 {@code --mods}（默认 {@code mods}）加载模组，刻模拟并可选择保存世界。前端通常直接嵌入 {@link GameRuntime}，无需启动此类。
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        if (AppCommandLine.isHelp(args)) {
            System.out.println(AppCommandLine.USAGE);
            return;
        }
        AppCommandLine.Arguments arguments = AppCommandLine.parse(args);
        ResourceLocation dimension = arguments.dimension() != null
                ? arguments.dimension()
                : ResourceLocation.parse("modvoxel.base:starter");
        RuntimeOptions options = RuntimeOptions.of(arguments.modsDirectory(), arguments.seed())
                .withDimension(dimension);
        try (GameRuntime runtime = GameRuntime.open(options, List.of(), null)) {
            long tick = runtime.tick(arguments.ticks());
            if (arguments.save() != null) {
                runtime.save(arguments.save());
            }
            System.out.printf(
                    "Headless runtime ready: mods=%d dimension=%s seed=%d tick=%d chunks=%d%s%n",
                    runtime.mods().size(),
                    runtime.world().settings().dimensionId(),
                    runtime.world().settings().seed(),
                    tick,
                    runtime.world().loadedChunkCount(),
                    arguments.save() == null ? "" : " saved=" + arguments.save().toAbsolutePath());
        }
    }
}
