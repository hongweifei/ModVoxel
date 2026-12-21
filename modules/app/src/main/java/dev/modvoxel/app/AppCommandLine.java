package dev.modvoxel.app;

import dev.modvoxel.api.ResourceLocation;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 无头应用程序入口点的命令行解析。
 */
final class AppCommandLine {

    static final String USAGE =
            "Usage: modvoxel-app [--mods <dir>] [--seed <long>] [--dimension <namespace:path>] "
                    + "[--ticks <count>] [--save <file>]";

    private AppCommandLine() {
    }

    record Arguments(
            Path modsDirectory,
            long seed,
            ResourceLocation dimension,
            int ticks,
            Path save) {
    }

    static boolean isHelp(String[] args) {
        List<String> arguments = List.of(args);
        return arguments.contains("--help") || arguments.contains("-h");
    }

    static Arguments parse(String[] args) {
        Path mods = Path.of("mods");
        long seed = 0L;
        ResourceLocation dimension = null;
        int ticks = 20;
        Path save = null;
        List<String> remaining = new ArrayList<>(List.of(args));
        while (!remaining.isEmpty()) {
            String flag = remaining.remove(0);
            switch (flag) {
                case "--mods" -> mods = Path.of(requireValue(remaining, flag));
                case "--seed" -> seed = parseLong(requireValue(remaining, flag), flag);
                case "--dimension" -> dimension = ResourceLocation.parse(requireValue(remaining, flag));
                case "--ticks" -> ticks = parseTicks(requireValue(remaining, flag));
                case "--save" -> save = Path.of(requireValue(remaining, flag));
                default -> throw new IllegalArgumentException("Unknown option '" + flag + "'\n" + USAGE);
            }
        }
        return new Arguments(mods, seed, dimension, ticks, save);
    }

    private static String requireValue(List<String> remaining, String flag) {
        if (remaining.isEmpty()) {
            throw new IllegalArgumentException("Option " + flag + " requires a value\n" + USAGE);
        }
        return remaining.remove(0);
    }

    private static long parseLong(String text, String flag) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Option " + flag + " expects an integer, got '" + text + "'", invalid);
        }
    }

    private static int parseTicks(String text) {
        int ticks = (int) parseLong(text, "--ticks");
        if (ticks < 0) {
            throw new IllegalArgumentException("--ticks must not be negative");
        }
        return ticks;
    }
}
