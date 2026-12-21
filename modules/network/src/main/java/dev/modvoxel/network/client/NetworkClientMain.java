package dev.modvoxel.network.client;

import dev.modvoxel.network.protocol.Protocol;

import java.io.IOException;
import java.time.Duration;

/**
 * 小 CLI 对于状态 ping 很有用。
 *
 * <pre>
 * NetworkClientMain status --host 127.0.0.1 --port 25565 [--timeout-ms 3000]
 * </pre>
 */
public final class NetworkClientMain {

    private static final String USAGE = """
            Usage: NetworkClientMain status [--host <host>] [--port <port>] [--timeout-ms <ms>]

            Options:
              --host <host>          Server host (default: 127.0.0.1)
              --port <port>          Server port (default: 25565)
              --timeout-ms <ms>      Timeout in milliseconds (default: 3000)
            """;

    private NetworkClientMain() {
    }

    public static void main(String[] args) {
        if (args.length == 0 || args[0].equals("--help") || args[0].equals("-h")) {
            System.out.println(USAGE);
            return;
        }
        if (!args[0].equals("status")) {
            fail("Unknown command '" + args[0] + "'");
        }
        String host = "127.0.0.1";
        int port = 25565;
        int timeoutMs = 3000;
        for (int index = 1; index < args.length; index++) {
            String name = args[index];
            if (index + 1 >= args.length) {
                fail("Missing value for " + name);
            }
            String value = args[++index];
            switch (name) {
                case "--host" -> host = value;
                case "--port" -> port = parsePort(value);
                case "--timeout-ms" -> timeoutMs = parseTimeout(value);
                default -> fail("Unknown option '" + name + "'");
            }
        }
        try {
            ServerStatus status = NetworkClient.ping(host, port, Duration.ofMillis(timeoutMs));
            System.out.println("protocol=" + status.protocolVersion()
                    + " (" + Protocol.PROTOCOL_NAME + " v" + Protocol.VERSION + ")"
                    + " serverVersion=" + status.serverVersion()
                    + " players=" + status.players() + "/" + status.maxPlayers()
                    + " motd=" + status.motd());
        } catch (IOException failure) {
            fail("Ping failed: " + failure.getMessage());
        }
    }

    private static int parsePort(String value) {
        try {
            int port = Integer.parseInt(value);
            if (port < 1 || port > 65535) {
                fail("Port must be in [1, 65535]: " + value);
            }
            return port;
        } catch (NumberFormatException invalid) {
            fail("Invalid port: " + value);
            return 0;
        }
    }

    private static int parseTimeout(String value) {
        try {
            int timeout = Integer.parseInt(value);
            if (timeout < 1) {
                fail("Timeout must be positive: " + value);
            }
            return timeout;
        } catch (NumberFormatException invalid) {
            fail("Invalid timeout: " + value);
            return 0;
        }
    }

    private static void fail(String message) {
        System.err.println("Error: " + message);
        System.err.println(USAGE);
        System.exit(2);
    }
}
