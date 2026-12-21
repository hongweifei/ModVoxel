package dev.modvoxel.network.server;

import dev.modvoxel.network.protocol.Protocol;

import java.io.IOException;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CountDownLatch;

/**
 * 独立专用 ModVoxel 服务端的命令行入口点。
 */
public final class DedicatedServerMain {

    private static final String ENV_BIND = "MODVOXEL_SERVER_BIND";
    private static final String ENV_PORT = "MODVOXEL_SERVER_PORT";
    private static final String ENV_MODS = "MODVOXEL_SERVER_MODS";
    private static final String ENV_SEED = "MODVOXEL_SERVER_SEED";
    private static final String ENV_SAVE = "MODVOXEL_SERVER_SAVE";
    private static final String ENV_MAX_PLAYERS = "MODVOXEL_SERVER_MAX_PLAYERS";
    private static final String ENV_CHUNK_RADIUS = "MODVOXEL_SERVER_CHUNK_RADIUS";
    private static final String ENV_MOTD = "MODVOXEL_SERVER_MOTD";
    private static final String ENV_KEEPALIVE_INTERVAL_MS = "MODVOXEL_SERVER_KEEPALIVE_INTERVAL_MS";
    private static final String ENV_KEEPALIVE_TIMEOUT_MS = "MODVOXEL_SERVER_KEEPALIVE_TIMEOUT_MS";
    private static final String ENV_TICK_RATE = "MODVOXEL_SERVER_TICK_RATE";

    private static final Set<String> OPTIONS = Set.of(
            "--bind",
            "--port",
            "--mods",
            "--seed",
            "--save",
            "--max-players",
            "--chunk-radius",
            "--motd",
            "--keepalive-interval-ms",
            "--keepalive-timeout-ms",
            "--tick-rate");

    private DedicatedServerMain() {
    }

    static String usage() {
        ServerDefaults defaults = ServerDefaults.current();
        return """
                Usage: DedicatedServerMain [options]

                Options:
                  --bind <host>                    Interface address to bind (default: %s)
                  --port <port>                    TCP port, 0..65535 (default: %d)
                  --mods <directory>               Mod directory (default: %s)
                  --seed <long>                    World generation seed (default: %d)
                  --save <file>                    MVXW save file written on graceful stop
                  --max-players <count>            Maximum logged-in players, 1..1024 (default: %d)
                  --chunk-radius <n>               Chunk streaming radius, 0..8 (default: %d)
                  --motd <text>                    Server description shown in status responses (default: %s)
                  --keepalive-interval-ms <ms>     Keepalive request interval (default: %d)
                  --keepalive-timeout-ms <ms>      Idle timeout (default: %d)
                  --tick-rate <hz>                 Fixed server tick rate, 1..1000 (default: %d)
                  --help                           Print this help and exit

                Environment overrides: %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s

                The server runs %s protocol version %d and stops gracefully on Interrupt/SIGTERM.
                """.formatted(
                defaults.cliBindHost(),
                defaults.port(),
                defaults.modsDirectory(),
                defaults.seed(),
                defaults.maxPlayers(),
                defaults.chunkRadius(),
                defaults.motd(),
                defaults.keepaliveIntervalMillis(),
                defaults.keepaliveTimeoutMillis(),
                defaults.tickRate(),
                ENV_BIND,
                ENV_PORT,
                ENV_MODS,
                ENV_SEED,
                ENV_SAVE,
                ENV_MAX_PLAYERS,
                ENV_CHUNK_RADIUS,
                ENV_MOTD,
                ENV_KEEPALIVE_INTERVAL_MS,
                ENV_KEEPALIVE_TIMEOUT_MS,
                ENV_TICK_RATE,
                Protocol.PROTOCOL_NAME,
                Protocol.VERSION);
    }

    public static void main(String[] args) {
        Parsed parsed;
        try {
            parsed = parse(args);
        } catch (IllegalArgumentException invalid) {
            System.err.println("Error: " + invalid.getMessage());
            System.err.println();
            System.err.println(usage());
            System.exit(2);
            return;
        }
        if (parsed.help) {
            System.out.println(usage());
            return;
        }
        ServerConfig config;
        try {
            config = parsed.toConfig();
        } catch (IllegalArgumentException invalid) {
            System.err.println("Error: " + invalid.getMessage());
            System.err.println();
            System.err.println(usage());
            System.exit(2);
            return;
        }
        DedicatedServer server = new DedicatedServer(config);
        try {
            server.start();
        } catch (IOException | RuntimeException failure) {
            System.err.println("Failed to start server: " + failure.getMessage());
            System.exit(1);
            return;
        }
        CountDownLatch stopped = new CountDownLatch(1);
        Thread hook = new Thread(() -> {
            try {
                server.stop();
            } catch (RuntimeException failure) {
                System.err.println("Shutdown failed: " + failure.getMessage());
            } finally {
                stopped.countDown();
            }
        }, "modvoxel-server-shutdown");
        Runtime.getRuntime().addShutdownHook(hook);
        System.out.println("ModVoxel dedicated server listening on " + config.bindHost() + ":"
                + server.port() + " (protocol " + Protocol.PROTOCOL_NAME + " v" + Protocol.VERSION
                + ", maxPlayers=" + config.maxPlayers() + ", chunkRadius=" + config.chunkRadius() + ")");
        System.out.flush();
        try {
            stopped.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            server.stop();
        }
    }

    static Parsed parse(String[] args) {
        return parse(args, System.getenv());
    }

    static Parsed parse(String[] args, Map<String, String> environment) {
        Objects.requireNonNull(args, "args");
        Objects.requireNonNull(environment, "environment");
        ServerDefaults defaults = ServerDefaults.current();
        String bind = defaults.cliBindHost();
        int port = defaults.port();
        String mods = defaults.modsDirectory().toString();
        long seed = defaults.seed();
        String save = null;
        int maxPlayers = defaults.maxPlayers();
        int chunkRadius = defaults.chunkRadius();
        String motd = defaults.motd();
        long keepaliveIntervalMillis = defaults.keepaliveIntervalMillis();
        long keepaliveTimeoutMillis = defaults.keepaliveTimeoutMillis();
        int tickRate = defaults.tickRate();

        String value = environmentValue(environment, ENV_BIND);
        if (value != null) {
            bind = value;
        }
        value = environmentValue(environment, ENV_PORT);
        if (value != null) {
            port = parseInt(ENV_PORT, value);
        }
        value = environmentValue(environment, ENV_MODS);
        if (value != null) {
            mods = value;
        }
        value = environmentValue(environment, ENV_SEED);
        if (value != null) {
            seed = parseLong(ENV_SEED, value);
        }
        value = environmentValue(environment, ENV_SAVE);
        if (value != null) {
            save = value;
        }
        value = environmentValue(environment, ENV_MAX_PLAYERS);
        if (value != null) {
            maxPlayers = parseInt(ENV_MAX_PLAYERS, value);
        }
        value = environmentValue(environment, ENV_CHUNK_RADIUS);
        if (value != null) {
            chunkRadius = parseInt(ENV_CHUNK_RADIUS, value);
        }
        value = environmentValue(environment, ENV_MOTD);
        if (value != null) {
            motd = value;
        }
        value = environmentValue(environment, ENV_KEEPALIVE_INTERVAL_MS);
        if (value != null) {
            keepaliveIntervalMillis = parseLong(ENV_KEEPALIVE_INTERVAL_MS, value);
        }
        value = environmentValue(environment, ENV_KEEPALIVE_TIMEOUT_MS);
        if (value != null) {
            keepaliveTimeoutMillis = parseLong(ENV_KEEPALIVE_TIMEOUT_MS, value);
        }
        value = environmentValue(environment, ENV_TICK_RATE);
        if (value != null) {
            tickRate = parseInt(ENV_TICK_RATE, value);
        }

        Set<String> seen = new HashSet<>();
        boolean help = false;
        for (int index = 0; index < args.length; index++) {
            String arg = args[index];
            if (arg.equals("--help") || arg.equals("-h")) {
                help = true;
                continue;
            }
            if (!arg.startsWith("--")) {
                throw new IllegalArgumentException("Unexpected argument '" + arg + "'");
            }
            String name;
            String optionValue;
            int equals = arg.indexOf('=');
            if (equals >= 0) {
                name = arg.substring(0, equals);
                optionValue = arg.substring(equals + 1);
                if (optionValue.isEmpty()) {
                    throw new IllegalArgumentException("Missing value for " + name);
                }
            } else {
                name = arg;
                if (index + 1 >= args.length) {
                    throw new IllegalArgumentException("Missing value for " + name);
                }
                optionValue = args[++index];
            }
            if (!OPTIONS.contains(name)) {
                throw new IllegalArgumentException("Unknown option '" + name + "'");
            }
            if (!seen.add(name)) {
                throw new IllegalArgumentException("Duplicate option '" + name + "'");
            }
            switch (name) {
                case "--bind" -> bind = optionValue;
                case "--port" -> port = parseInt(name, optionValue);
                case "--mods" -> mods = optionValue;
                case "--seed" -> seed = parseLong(name, optionValue);
                case "--save" -> save = optionValue;
                case "--max-players" -> maxPlayers = parseInt(name, optionValue);
                case "--chunk-radius" -> chunkRadius = parseInt(name, optionValue);
                case "--motd" -> motd = optionValue;
                case "--keepalive-interval-ms" -> keepaliveIntervalMillis = parseLong(name, optionValue);
                case "--keepalive-timeout-ms" -> keepaliveTimeoutMillis = parseLong(name, optionValue);
                case "--tick-rate" -> tickRate = parseInt(name, optionValue);
                default -> throw new IllegalArgumentException("Unknown option '" + name + "'");
            }
        }
        return new Parsed(
                help,
                bind,
                port,
                mods,
                seed,
                save,
                maxPlayers,
                chunkRadius,
                motd,
                keepaliveIntervalMillis,
                keepaliveTimeoutMillis,
                tickRate);
    }

    private static String environmentValue(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null) {
            return null;
        }
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    private static int parseInt(String name, String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Invalid integer for " + name + ": '" + value + "'", invalid);
        }
    }

    private static long parseLong(String name, String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Invalid long for " + name + ": '" + value + "'", invalid);
        }
    }

    record Parsed(
            boolean help,
            String bind,
            int port,
            String mods,
            long seed,
            String save,
            int maxPlayers,
            int chunkRadius,
            String motd,
            long keepaliveIntervalMillis,
            long keepaliveTimeoutMillis,
            int tickRate) {

        ServerConfig toConfig() {
            ServerConfig.Builder builder = ServerConfig.builder()
                    .bindHost(bind)
                    .port(port)
                    .modsDirectory(java.nio.file.Path.of(mods))
                    .seed(seed)
                    .maxPlayers(maxPlayers)
                    .chunkRadius(chunkRadius)
                    .motd(motd)
                    .keepaliveIntervalMillis(keepaliveIntervalMillis)
                    .keepaliveTimeoutMillis(keepaliveTimeoutMillis)
                    .tickRate(tickRate);
            if (save != null) {
                builder.saveFile(java.nio.file.Path.of(save));
            }
            return builder.build();
        }
    }
}
