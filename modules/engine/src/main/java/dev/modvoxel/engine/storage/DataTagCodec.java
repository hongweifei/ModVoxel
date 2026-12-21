package dev.modvoxel.engine.storage;

import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.block.DataTag;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Objects;

/**
 * 方块实体数据映射的二进制 {@link DataTag} 编码/解码。
 *
 * <p>由世界保存写入器和读取器共享的引擎内部编解码器。所有值都是大尾数并在读取时严格验证。</p>
 */
final class DataTagCodec {

    private DataTagCodec() {
    }

    static void write(DataOutputStream output, DataTag tag, String key, BlockPos position)
            throws IOException {
        write(output, tag, key, "Block entity at " + position);
    }

    static void write(DataOutputStream output, DataTag tag, String key, String where)
            throws IOException {
        Objects.requireNonNull(tag, "tag");
        output.writeByte(tag.type().wireId());
        switch (tag) {
            case DataTag.ByteTag value -> output.writeByte(value.value());
            case DataTag.ShortTag value -> output.writeShort(value.value());
            case DataTag.IntTag value -> output.writeInt(value.value());
            case DataTag.LongTag value -> output.writeLong(value.value());
            case DataTag.FloatTag value -> output.writeFloat(value.value());
            case DataTag.DoubleTag value -> output.writeDouble(value.value());
            case DataTag.StringTag value -> output.writeUTF(value.value());
            case DataTag.BooleanTag value -> output.writeBoolean(value.value());
            case DataTag.ByteArrayTag value -> {
                byte[] array = value.value();
                checkArrayLength(array.length, key, where);
                output.writeInt(array.length);
                output.write(array);
            }
            case DataTag.IntArrayTag value -> {
                int[] array = value.value();
                checkArrayLength(array.length, key, where);
                output.writeInt(array.length);
                for (int element : array) {
                    output.writeInt(element);
                }
            }
            case DataTag.LongArrayTag value -> {
                long[] array = value.value();
                checkArrayLength(array.length, key, where);
                output.writeInt(array.length);
                for (long element : array) {
                    output.writeLong(element);
                }
            }
        }
    }

    private static void checkArrayLength(int length, String key, String where) {
        if (length > BinaryWorldFormat.MAX_ARRAY_LENGTH) {
            throw new WorldStorageException(
                    where + " tag '" + key + "' exceeds maximum array length "
                            + BinaryWorldFormat.MAX_ARRAY_LENGTH);
        }
    }

    static DataTag read(DataInputStream input, String key, String where) throws IOException {
        int wireId = input.readUnsignedByte();
        DataTag.Type type;
        try {
            type = DataTag.Type.fromWireId(wireId);
        } catch (IllegalArgumentException invalid) {
            throw new WorldStorageException(
                    "Unknown tag type " + wireId + " for key '" + key + "' in " + where, invalid);
        }
        try {
            return switch (type) {
                case BYTE -> DataTag.ofByte(input.readByte());
                case SHORT -> DataTag.ofShort(input.readShort());
                case INT -> DataTag.ofInt(input.readInt());
                case LONG -> DataTag.ofLong(input.readLong());
                case FLOAT -> DataTag.ofFloat(input.readFloat());
                case DOUBLE -> DataTag.ofDouble(input.readDouble());
                case STRING -> DataTag.ofString(input.readUTF());
                case BOOLEAN -> DataTag.ofBoolean(input.readBoolean());
                case BYTE_ARRAY -> {
                    int length = readArrayLength(input, key, where);
                    byte[] value = new byte[length];
                    input.readFully(value);
                    yield DataTag.ofByteArray(value);
                }
                case INT_ARRAY -> {
                    int length = readArrayLength(input, key, where);
                    int[] value = new int[length];
                    for (int index = 0; index < length; index++) {
                        value[index] = input.readInt();
                    }
                    yield DataTag.ofIntArray(value);
                }
                case LONG_ARRAY -> {
                    int length = readArrayLength(input, key, where);
                    long[] value = new long[length];
                    for (int index = 0; index < length; index++) {
                        value[index] = input.readLong();
                    }
                    yield DataTag.ofLongArray(value);
                }
            };
        } catch (IllegalArgumentException invalid) {
            throw new WorldStorageException(
                    "Invalid tag value for key '" + key + "' in " + where + ": " + invalid.getMessage(), invalid);
        }
    }

    private static int readArrayLength(DataInputStream input, String key, String where) throws IOException {
        int length = input.readInt();
        if (length < 0 || length > BinaryWorldFormat.MAX_ARRAY_LENGTH) {
            throw new WorldStorageException(
                    "Invalid array length " + length + " for key '" + key + "' in " + where);
        }
        return length;
    }
}
