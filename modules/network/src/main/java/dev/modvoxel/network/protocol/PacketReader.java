package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.DataComponentCodec;
import dev.modvoxel.api.content.DataComponentMap;
import dev.modvoxel.api.math.BlockPos;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/**
 * 用于线路有效负载的边界检查大端二进制读取器。每次读取都会验证剩余字节、varint 长度、UTF-8 有效性和配置的限制，并在任何违规时抛出 {@link ProtocolException} 以及精确的消息。
 */
public final class PacketReader {

    private final byte[] data;
    private final int start;
    private final int end;
    private int position;

    public PacketReader(byte[] data) {
        this(data, 0, Objects.requireNonNull(data, "data").length);
    }

    public PacketReader(byte[] data, int offset, int length) {
        this.data = Objects.requireNonNull(data, "data");
        if (offset < 0 || length < 0 || offset + length > data.length) {
            throw new IllegalArgumentException("Reader range out of bounds");
        }
        this.start = offset;
        this.end = offset + length;
        this.position = offset;
    }

    public int remaining() {
        return end - position;
    }

    public int position() {
        return position - start;
    }

    public boolean readBoolean() throws ProtocolException {
        int value = readUnsignedByte();
        if (value != 0 && value != 1) {
            throw new ProtocolException("Invalid boolean value " + value + " at offset " + (position - 1));
        }
        return value == 1;
    }

    public int readUnsignedByte() throws ProtocolException {
        require(1, "unsigned byte");
        return data[position++] & 0xFF;
    }

    public int readByte() throws ProtocolException {
        return (byte) readUnsignedByte();
    }

    private int readIntBE() throws ProtocolException {
        require(4, "int");
        int value = ((data[position] & 0xFF) << 24)
                | ((data[position + 1] & 0xFF) << 16)
                | ((data[position + 2] & 0xFF) << 8)
                | (data[position + 3] & 0xFF);
        position += 4;
        return value;
    }

    public int readInt() throws ProtocolException {
        return readIntBE();
    }

    public long readLong() throws ProtocolException {
        long high = readIntBE() & 0xFFFFFFFFL;
        long low = readIntBE() & 0xFFFFFFFFL;
        return (high << 32) | low;
    }

    public float readFloat() throws ProtocolException {
        return Float.intBitsToFloat(readIntBE());
    }

    public double readDouble() throws ProtocolException {
        return Double.longBitsToDouble(readLong());
    }

    public float readFiniteFloat(String name) throws ProtocolException {
        float value = readFloat();
        if (!Float.isFinite(value)) {
            throw new ProtocolException(name + " must be finite: " + value);
        }
        return value;
    }

    public double readFiniteDouble(String name) throws ProtocolException {
        double value = readDouble();
        if (!Double.isFinite(value)) {
            throw new ProtocolException(name + " must be finite: " + value);
        }
        return value;
    }

    public int readVarInt() throws ProtocolException {
        int result = 0;
        for (int index = 0; index < 5; index++) {
            int value = readUnsignedByte();
            if (index == 4 && (value & 0xF0) != 0) {
                throw new ProtocolException("VarInt overflows 32 bits at offset " + (position - 1));
            }
            result |= (value & 0x7F) << (7 * index);
            if ((value & 0x80) == 0) {
                return result;
            }
        }
        throw new ProtocolException("VarInt exceeds 5 bytes at offset " + (position - 1));
    }

    public long readVarLong() throws ProtocolException {
        long result = 0;
        for (int index = 0; index < 10; index++) {
            int value = readUnsignedByte();
            if (index == 9 && (value & 0xFE) != 0) {
                throw new ProtocolException("VarLong overflows 64 bits at offset " + (position - 1));
            }
            result |= (long) (value & 0x7F) << (7 * index);
            if ((value & 0x80) == 0) {
                return result;
            }
        }
        throw new ProtocolException("VarLong exceeds 10 bytes at offset " + (position - 1));
    }

    public int readZigZagVarInt() throws ProtocolException {
        int raw = readVarInt();
        return (raw >>> 1) ^ -(raw & 1);
    }

    /**
     * 读取 UTF-8 字符串，前面带有其 varint 字节长度。
     *
     * @param maxChars 允许最大 UTF-16 个代码单元；字节长度以 3*maxChars 为界
     */
    public String readString(int maxChars) throws ProtocolException {
        if (maxChars < 0) {
            throw new ProtocolException("String limit must not be negative: " + maxChars);
        }
        int byteLength = readVarInt();
        int maxBytes = maxChars * 3;
        if (byteLength < 0) {
            throw new ProtocolException("Negative string byte length " + byteLength);
        }
        if (byteLength > maxBytes) {
            throw new ProtocolException(
                    "String byte length " + byteLength + " exceeds limit " + maxBytes);
        }
        require(byteLength, "string payload of " + byteLength + " bytes");
        String value;
        try {
            value = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data, position, byteLength))
                    .toString();
        } catch (CharacterCodingException invalid) {
            throw new ProtocolException("String payload is not valid UTF-8 at offset " + position, invalid);
        }
        position += byteLength;
        if (value.length() > maxChars) {
            throw new ProtocolException(
                    "Decoded string length " + value.length() + " exceeds limit " + maxChars);
        }
        return value;
    }

    public byte[] readBytes(int length) throws ProtocolException {
        if (length < 0) {
            throw new ProtocolException("Negative byte length " + length);
        }
        require(length, "byte array of " + length + " bytes");
        byte[] value = new byte[length];
        System.arraycopy(data, position, value, 0, length);
        position += length;
        return value;
    }

    public UUID readUUID() throws ProtocolException {
        long most = readLong();
        long least = readLong();
        return new UUID(most, least);
    }

    public ResourceLocation readResourceLocation() throws ProtocolException {
        String text = readString(Protocol.MAX_RESOURCE_LOCATION_LENGTH);
        try {
            return ResourceLocation.parse(text);
        } catch (IllegalArgumentException invalid) {
            throw new ProtocolException("Invalid resource location '" + text + "': " + invalid.getMessage(), invalid);
        }
    }

    public WireBlockState readBlockState() throws ProtocolException {
        ResourceLocation block = readResourceLocation();
        int variant = readVarInt();
        if (variant < 0) {
            throw new ProtocolException("Negative block variant " + variant);
        }
        return new WireBlockState(block, variant);
    }

    public BlockPos readBlockPos() throws ProtocolException {
        int x = readZigZagVarInt();
        int y = readZigZagVarInt();
        int z = readZigZagVarInt();
        return new BlockPos(x, y, z);
    }

    public WireSlot readSlot() throws ProtocolException {
        if (!readBoolean()) {
            return WireSlot.EMPTY;
        }
        ResourceLocation item = readResourceLocation();
        int count = readVarInt();
        if (count < 1) {
            throw new ProtocolException("Slot count must be positive, got " + count);
        }
        int componentLength = readVarInt();
        if (componentLength < 0 || componentLength > Protocol.MAX_SLOT_COMPONENT_BYTES) {
            throw new ProtocolException(
                    "Slot component payload length " + componentLength + " outside [0, "
                            + Protocol.MAX_SLOT_COMPONENT_BYTES + "]");
        }
        byte[] encoded = readBytes(componentLength);
        DataComponentMap components;
        try {
            components = DataComponentCodec.decode(encoded);
        } catch (IllegalArgumentException invalid) {
            throw new ProtocolException("Invalid slot components: " + invalid.getMessage(), invalid);
        }
        try {
            return new WireSlot(item, count, components);
        } catch (IllegalArgumentException invalid) {
            throw new ProtocolException("Invalid slot: " + invalid.getMessage(), invalid);
        }
    }

    /** 当仍有未读的有效负载字节时抛出。 */
    public void requireFullyConsumed() throws ProtocolException {
        if (position != end) {
            throw new ProtocolException(
                    "Packet payload has " + (end - position) + " trailing byte(s) at offset " + (position - start));
        }
    }

    private void require(int count, String what) throws ProtocolException {
        if (count > end - position) {
            throw new ProtocolException(
                    "Truncated " + what + ": need " + count + " byte(s), only "
                            + (end - position) + " remaining");
        }
    }
}
