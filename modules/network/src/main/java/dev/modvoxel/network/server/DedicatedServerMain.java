package dev.modvoxel.network.server;

import dev.modvoxel.network.protocol.Protocol;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;

/**
 * 独立专用 ModVoxel 服务端的命令行入口点。
 */
public final class DedicatedServerMain {

    private static final String USAGE = """
            Usage: DedicatedServerMain [options]

            Options:
              --bind <host>           Interface address to bind (default: 0.0.0.0)
              --port <port>           TCP port, 0..65535 (default: 25565)
              --mods <directory>      Mod directory (default: mods)
              --seed <long>           World generation seed (default: 0)
              --save <file>           MVXW save file written on graceful stop
              --max-players <count>   Maximum logged-in players, 1..1024 (default: 16)
              --chunk-radius <n>      Chunk streaming radius, 0..8 (default: 4)
              --help                  Print this help and exit

            The server runs %s protocol version %d and stops gracefully on Interrupt/SIGTERM.
            """.formatted(Protocol.PROTOCOL_NAME, Protocol.VERSION);

    private DedicatedServerMain() {
    }

    public static void main(String[] args) {
        Parsed parsed;
        try {
            parsed = parse(args);
        } catch (IllegalArgumentException invalid) {
            System.err.println("Error: " + invalid.getMessage());
            System.err.println();
            System.err.println(USAGE);
            System.exit(2);
            return;
        }
        if (parsed.help) {
            System.out.println(USAGE);
            return;
        }
        ServerConfig config;
        try {
            config = parsed.toConfig();
        } catch (IllegalArgumentException invalid) {
            System.err.println("Error: " + invalid.getMessage());
            System.err.println();
            System.err.println(USAGE);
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

    static String usage() {
        return USAGE;
    }

    static Parsed parse(String[] args) {
        String bind = "0.0.0.0";
        int port = 25565;
        String mods = "mods";
        long seed = 0L;
        String save = null;
        int maxPlayers = 16;
        int chunkRadius = 4;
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
            String value;
            int equals = arg.indexOf('=');
            if (equals >= 0) {
                name = arg.substring(0, equals);
                value = arg.substring(equals + 1);
                if (value.isEmpty()) {
                    throw new IllegalArgumentException("Missing value for " + name);
                }
            } else {
                name = arg;
                if (index + 1 >= args.length) {
                    throw new IllegalArgumentException("Missing value for " + name);
                }
                value = args[++index];
            }
            if (!Set.of("--bind", "--port", "--mods", "--seed", "--save", "--max-players", "--chunk-radius")
                    .contains(name)) {
                throw new IllegalArgumentException("Unknown option '" + name + "'");
            }
            if (!seen.add(name)) {
                throw new IllegalArgumentException("Duplicate option '" + name + "'");
            }
            switch (name) {
                case "--bind" -> bind = value;
                case "--port" -> port = parseInt(name, value);
                case "--mods" -> mods = value;
                case "--seed" -> seed = parseLong(name, value);
                case "--save" -> save = value;
                case "--max-players" -> maxPlayers = parseInt(name, value);
                case "--chunk-radius" -> chunkRadius = parseInt(name, value);
                default -> throw new IllegalArgumentException("Unknown option '" + name + "'");
            }
        }
        return new Parsed(help, bind, port, mods, seed, save, maxPlayers, chunkRadius);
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
            int chunkRadius) {

        ServerConfig toConfig() {
            ServerConfig.Builder builder = ServerConfig.builder()
                    .bindHost(bind)
                    .port(port)
                    .modsDirectory(java.nio.file.Path.of(mods))
                    .seed(seed)
                    .maxPlayers(maxPlayers)
                    .chunkRadius(chunkRadius);
            if (save != null) {
                builder.saveFile(java.nio.file.Path.of(save));
            }
            return builder.build();
        }
    }
}
