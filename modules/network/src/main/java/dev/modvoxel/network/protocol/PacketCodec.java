package dev.modvoxel.network.protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.util.List;

/**
 * 用于 {@code modvoxel:main} 线路协议的帧编解码器，版本 2。
 *
 * <p>线框：4 字节大端无符号帧长度 {@code N}，后跟 {@code N} 主体字节。主体以无符号变体数据包 id 开头，后跟数据包有效负载。帧长度必须在 {@code [1, MAX_FRAME_SIZE]}
 * 内，并且必须消耗每个有效负载字节。有效负载编码被委托给域 {@link PayloadCodec} 实现。</p>
 */
public final class PacketCodec {

    private static final List<PayloadCodec> PAYLOAD_CODECS = List.of(
            SessionPayloadCodec.INSTANCE,
            WorldPayloadCodec.INSTANCE,
            PlayerPayloadCodec.INSTANCE,
            ContainerPayloadCodec.INSTANCE,
            EntityPayloadCodec.INSTANCE,
            CommandPayloadCodec.INSTANCE,
            VillagePayloadCodec.INSTANCE);

    private PacketCodec() {
    }

    /** 将数据包编码为完整的长度前缀帧。 */
    public static byte[] encodeFrame(Packet packet) throws ProtocolException {
        if (packet == null) {
            throw new ProtocolException("Packet must not be null");
        }
        PacketWriter writer = new PacketWriter(64);
        writer.writeVarInt(packet.id());
        writePayload(writer, packet);
        byte[] body = writer.toByteArray();
        if (body.length == 0) {
            throw new ProtocolException("Encoded packet body must not be empty");
        }
        if (body.length > Protocol.MAX_FRAME_SIZE) {
            throw new ProtocolException(
                    "Encoded frame body length " + body.length + " exceeds maximum "
                            + Protocol.MAX_FRAME_SIZE);
        }
        byte[] frame = new byte[4 + body.length];
        frame[0] = (byte) (body.length >>> 24);
        frame[1] = (byte) (body.length >>> 16);
        frame[2] = (byte) (body.length >>> 8);
        frame[3] = (byte) body.length;
        System.arraycopy(body, 0, frame, 4, body.length);
        return frame;
    }

    /** 解码完整的长度前缀帧，准确验证声明的长度。 */
    public static Packet decodeFrame(byte[] frame) throws ProtocolException {
        if (frame == null) {
            throw new ProtocolException("Frame must not be null");
        }
        if (frame.length < 4) {
            throw new ProtocolException(
                    "Truncated frame header: need 4 bytes, got " + frame.length);
        }
        int declared = readLength(frame, 0);
        if (declared <= 0) {
            throw new ProtocolException("Invalid frame length " + declared + " (must be positive)");
        }
        if (declared > Protocol.MAX_FRAME_SIZE) {
            throw new ProtocolException(
                    "Frame length " + declared + " exceeds maximum " + Protocol.MAX_FRAME_SIZE);
        }
        int available = frame.length - 4;
        if (available < declared) {
            throw new ProtocolException(
                    "Truncated frame body: declared " + declared + " bytes, got " + available);
        }
        if (available > declared) {
            throw new ProtocolException(
                    "Frame has " + (available - declared) + " trailing byte(s) after declared length "
                            + declared);
        }
        return decodeBody(frame, 4, declared);
    }

    /**
     * 从流中读取一个帧。
     *
     * @return 当流处于干净的帧边界 EOF 时，解码的数据包或 {@code null}
     * @throws ProtocolException 畸形、截断或过大帧
     */
    public static Packet readFrame(DataInputStream input) throws IOException {
        int first = input.read();
        if (first < 0) {
            return null;
        }
        byte[] header = new byte[4];
        header[0] = (byte) first;
        try {
            input.readFully(header, 1, 3);
        } catch (EOFException truncated) {
            throw new ProtocolException("Truncated frame header: connection ended after 1 byte");
        }
        int declared = readLength(header, 0);
        if (declared <= 0) {
            throw new ProtocolException("Invalid frame length " + declared + " (must be positive)");
        }
        if (declared > Protocol.MAX_FRAME_SIZE) {
            throw new ProtocolException(
                    "Frame length " + declared + " exceeds maximum " + Protocol.MAX_FRAME_SIZE);
        }
        byte[] body = new byte[declared];
        try {
            input.readFully(body);
        } catch (EOFException truncated) {
            throw new ProtocolException(
                    "Truncated frame body: declared " + declared + " bytes");
        }
        return decodeBody(body, 0, declared);
    }

    /** 将一个帧写入流而不刷新。 */
    public static void writeFrame(DataOutputStream output, Packet packet) throws IOException {
        output.write(encodeFrame(packet));
    }

    static Packet decodeBody(byte[] body, int offset, int length) throws ProtocolException {
        PacketReader reader = new PacketReader(body, offset, length);
        int id = reader.readVarInt();
        Packet packet;
        try {
            packet = readPayload(reader, id);
            reader.requireFullyConsumed();
        } catch (IllegalArgumentException | IllegalStateException | IndexOutOfBoundsException invalid) {
            throw new ProtocolException(
                    "Invalid payload for packet 0x" + Integer.toHexString(id) + ": "
                            + invalid.getMessage(), invalid);
        }
        if (packet.id() != id) {
            throw new ProtocolException(
                    "Packet id mismatch: header 0x" + Integer.toHexString(id)
                            + " decoded as 0x" + Integer.toHexString(packet.id()));
        }
        return packet;
    }

    private static int readLength(byte[] bytes, int offset) {
        return ((bytes[offset] & 0xFF) << 24)
                | ((bytes[offset + 1] & 0xFF) << 16)
                | ((bytes[offset + 2] & 0xFF) << 8)
                | (bytes[offset + 3] & 0xFF);
    }

    private static PayloadCodec codecFor(int id) throws ProtocolException {
        for (PayloadCodec codec : PAYLOAD_CODECS) {
            if (codec.handles(id)) {
                return codec;
            }
        }
        throw new ProtocolException("Unknown packet id 0x" + Integer.toHexString(id));
    }

    private static void writePayload(PacketWriter writer, Packet packet) throws ProtocolException {
        codecFor(packet.id()).write(writer, packet);
    }

    private static Packet readPayload(PacketReader reader, int id) throws ProtocolException {
        return codecFor(id).read(reader, id);
    }
}
