package dev.modvoxel.network.transport;

import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.PacketCodec;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 通过 TCP 插座进行框架数据包传输。读取和写入是独立的：{@link #readPacket} 适用于单个读取线程，而 {@link #writePacket}/{@link #writeFrame} 通过内部锁进行序列化，并且可以从任何线程调用。
 */
public final class PacketTransport implements AutoCloseable {

    private static final int IO_BUFFER_BYTES = 8192;

    private final Socket socket;
    private final DataInputStream input;
    private final DataOutputStream output;
    private final Object writeLock = new Object();
    private final AtomicBoolean closed = new AtomicBoolean();

    public PacketTransport(Socket socket) throws IOException {
        this.socket = Objects.requireNonNull(socket, "socket");
        this.input = new DataInputStream(new BufferedInputStream(socket.getInputStream(), IO_BUFFER_BYTES));
        this.output = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), IO_BUFFER_BYTES));
    }

    /** 读取下一个数据包，或在干净的帧边界 EOF 上返回 {@code null}。 */
    public Packet readPacket() throws IOException {
        return PacketCodec.readFrame(input);
    }

    /** 编码并写入一个数据包，刷新底层流。 */
    public void writePacket(Packet packet) throws IOException {
        writeFrame(PacketCodec.encodeFrame(packet));
    }

    /** 写入一个已编码的帧，刷新底层流。 */
    public void writeFrame(byte[] frame) throws IOException {
        Objects.requireNonNull(frame, "frame");
        synchronized (writeLock) {
            if (closed.get()) {
                throw new IOException("Connection is closed");
            }
            try {
                output.write(frame);
                output.flush();
            } catch (IOException failure) {
                close();
                throw failure;
            }
        }
    }

    public boolean isClosed() {
        return closed.get();
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // 没有更多可释放的了。
            }
        }
    }
}
