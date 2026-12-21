package dev.modvoxel.network.client;

import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.transport.PacketTransport;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Objects;

/**
 * 客户端侧 TCP 传输：拥有套接字并框架 {@link PacketTransport}。读取适用于客户端读者线程；写入由传输锁序列化。
 */
final class ClientTransport implements AutoCloseable {

    private final Socket socket;
    private final PacketTransport transport;
    private final int localPort;

    private ClientTransport(Socket socket, PacketTransport transport) {
        this.socket = socket;
        this.transport = transport;
        this.localPort = socket.getLocalPort();
    }

    static ClientTransport connect(String host, int port, int timeoutMillis, int readTimeoutMillis)
            throws IOException {
        Objects.requireNonNull(host, "host");
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), timeoutMillis);
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(readTimeoutMillis);
            return new ClientTransport(socket, new PacketTransport(socket));
        } catch (IOException | RuntimeException failure) {
            try {
                socket.close();
            } catch (IOException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    Packet readPacket() throws IOException {
        return transport.readPacket();
    }

    void writePacket(Packet packet) throws IOException {
        transport.writePacket(packet);
    }

    boolean isClosed() {
        return transport.isClosed();
    }

    int localPort() {
        return localPort;
    }

    @Override
    public void close() {
        transport.close();
    }
}
