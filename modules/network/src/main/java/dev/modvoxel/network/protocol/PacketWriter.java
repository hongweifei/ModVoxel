package dev.modvoxel.network.protocol;

import dev.modvoxel.api.content.DataComponentCodec;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/**
 * 用于线路有效负载的大端二进制编写器。写入时会强制执行每个长度和字符串限制，因此格式错误的数据包在到达套接字之前会被拒绝。
 */
public final class PacketWriter {

    private final ByteArrayOutputStream bytes;

    public PacketWriter() {
        this.bytes = new ByteArrayOutputStream();
    }

    public PacketWriter(int initialCapacity) {
        if (initialCapacity < 0) {
            throw new IllegalArgumentException("Initial capacity must not be negative");
        }
        this.bytes = new ByteArrayOutputStream(initialCapacity);
    }

    public int size() {
        return bytes.size();
    }

    public byte[] toByteArray() {
        return bytes.toByteArray();
    }

    public void writeByte(int value) {
        bytes.write(value & 0xFF);
    }

    public void writeBoolean(boolean value) {
        writeByte(value ? 1 : 0);
    }

    public void writeInt(int value) {
        bytes.write((value >>> 24) & 0xFF);
        bytes.write((value >>> 16) & 0xFF);
        bytes.write((value >>> 8) & 0xFF);
        bytes.write(value & 0xFF);
    }

    public void writeLong(long value) {
        writeInt((int) (value >>> 32));
        writeInt((int) value);
    }

    public void writeFloat(float value) {
        writeInt(Float.floatToRawIntBits(value));
    }

    public void writeDouble(double value) {
        writeLong(Double.doubleToRawLongBits(value));
    }

    public void writeFiniteFloat(float value, String name) throws ProtocolException {
        if (!Float.isFinite(value)) {
            throw new ProtocolException(name + " must be finite: " + value);
        }
        writeFloat(value);
    }

    public void writeFiniteDouble(double value, String name) throws ProtocolException {
        if (!Double.isFinite(value)) {
            throw new ProtocolException(name + " must be finite: " + value);
        }
        writeDouble(value);
    }

    public void writeBytes(byte[] value) {
        Objects.requireNonNull(value, "value");
        bytes.write(value, 0, value.length);
    }

    public void writeVarInt(int value) {
        int remaining = value;
        while ((remaining & ~0x7F) != 0) {
            bytes.write((remaining & 0x7F) | 0x80);
            remaining >>>= 7;
        }
        bytes.write(remaining);
    }

    public void writeVarLong(long value) {
        long remaining = value;
        while ((remaining & ~0x7FL) != 0) {
            bytes.write((int) ((remaining & 0x7F) | 0x80));
            remaining >>>= 7;
        }
        bytes.write((int) remaining);
    }

    /** 将 zigzag 编码的有符号 32 位整数写入为 varint。 */
    public void writeZigZagVarInt(int value) {
        writeVarInt((value << 1) ^ (value >> 31));
    }

    /**
     * 写入一个具有 varint 字节长度的 UTF-8 字符串。
     *
     * @param maxChars 允许最大 UTF-16 个代码单元（还将编码字节限制为 3*maxChars）
     * @throws ProtocolException 如果字符串是 null，超过 {@code maxChars} 或其 UTF-8 形式
     * 会超出字节限制
     */
    public void writeString(String value, int maxChars) throws ProtocolException {
        if (value == null) {
            throw new ProtocolException("String must not be null");
        }
        if (maxChars < 0) {
            throw new ProtocolException("String limit must not be negative: " + maxChars);
        }
        if (value.length() > maxChars) {
            throw new ProtocolException(
                    "String length " + value.length() + " exceeds limit " + maxChars);
        }
        byte[] encoded = value.getBytes(StandardCharsets.UTF_8);
        int maxBytes = maxChars * 3;
        if (encoded.length > maxBytes) {
            throw new ProtocolException(
                    "UTF-8 string byte length " + encoded.length + " exceeds limit " + maxBytes);
        }
        writeVarInt(encoded.length);
        writeBytes(encoded);
    }

    public void writeUUID(UUID value) {
        Objects.requireNonNull(value, "value");
        writeLong(value.getMostSignificantBits());
        writeLong(value.getLeastSignificantBits());
    }

    public void writeResourceLocation(dev.modvoxel.api.ResourceLocation value) throws ProtocolException {
        if (value == null) {
            throw new ProtocolException("Resource location must not be null");
        }
        writeString(value.toString(), Protocol.MAX_RESOURCE_LOCATION_LENGTH);
    }

    public void writeBlockState(WireBlockState value) throws ProtocolException {
        if (value == null) {
            throw new ProtocolException("Block state must not be null");
        }
        writeResourceLocation(value.block());
        writeVarInt(value.variant());
    }

    public void writeBlockPos(dev.modvoxel.api.math.BlockPos value) throws ProtocolException {
        if (value == null) {
            throw new ProtocolException("Block position must not be null");
        }
        writeZigZagVarInt(value.x());
        writeZigZagVarInt(value.y());
        writeZigZagVarInt(value.z());
    }

    public void writeVec3(double x, double y, double z) throws ProtocolException {
        writeFiniteDouble(x, "x");
        writeFiniteDouble(y, "y");
        writeFiniteDouble(z, "z");
    }

    public void writeSlot(WireSlot value) throws ProtocolException {
        if (value == null) {
            throw new ProtocolException("Slot must not be null");
        }
        if (value.isEmpty()) {
            writeBoolean(false);
            return;
        }
        writeBoolean(true);
        writeResourceLocation(value.item());
        writeVarInt(value.count());
        byte[] components;
        try {
            components = DataComponentCodec.encode(value.components());
        } catch (IllegalArgumentException invalid) {
            throw new ProtocolException("Invalid slot components: " + invalid.getMessage(), invalid);
        }
        if (components.length > Protocol.MAX_SLOT_COMPONENT_BYTES) {
            throw new ProtocolException(
                    "Slot component payload length " + components.length + " exceeds limit "
                            + Protocol.MAX_SLOT_COMPONENT_BYTES);
        }
        writeVarInt(components.length);
        writeBytes(components);
    }
}
