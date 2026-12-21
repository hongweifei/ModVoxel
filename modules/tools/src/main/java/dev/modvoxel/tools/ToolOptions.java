package dev.modvoxel.tools;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code modvoxel-tools} 命令的命令行选项解析。
 */
final class ToolOptions {

    static final String USAGE = """
            Usage: modvoxel-tools <command> [options]

            Commands:
              demo [--mods <dir>] [--work-dir <dir>]   Run the bundled-content headless demonstration
              info [--mods <dir>]                      Print loaded mods and registry sizes

            Defaults: --mods mods, --work-dir .work/tools-demo
            """;

    private ToolOptions() {
    }

    /** 捆绑内容演示命令的选项。 */
    record Demo(Path modsDirectory, Path workDirectory) {

        static Demo parse(List<String> arguments) {
            Path mods = Path.of("mods");
            Path work = Path.of(".work", "tools-demo");
            List<String> remaining = new ArrayList<>(arguments);
            while (!remaining.isEmpty()) {
                String flag = remaining.remove(0);
                switch (flag) {
                    case "--mods" -> mods = Path.of(requireValue(remaining, flag));
                    case "--work-dir" -> work = Path.of(requireValue(remaining, flag));
                    default -> throw new IllegalArgumentException("Unknown demo option '" + flag + "'\n" + USAGE);
                }
            }
            return new Demo(mods, work);
        }
    }

    /** 注册表检查命令的选项。 */
    record Info(Path modsDirectory) {

        static Info parse(List<String> arguments) {
            Path mods = Path.of("mods");
            List<String> remaining = new ArrayList<>(arguments);
            while (!remaining.isEmpty()) {
                String flag = remaining.remove(0);
                if ("--mods".equals(flag)) {
                    mods = Path.of(requireValue(remaining, flag));
                } else {
                    throw new IllegalArgumentException("Unknown info option '" + flag + "'\n" + USAGE);
                }
            }
            return new Info(mods);
        }
    }

    private static String requireValue(List<String> remaining, String flag) {
        if (remaining.isEmpty()) {
            throw new IllegalArgumentException("Option " + flag + " requires a value\n" + USAGE);
        }
        return remaining.remove(0);
    }
}
