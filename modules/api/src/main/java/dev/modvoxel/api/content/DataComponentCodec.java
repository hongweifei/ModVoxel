package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 数据组件的规范化二进制编码。
 *
 * <p>格式版本为 {@value #FORMAT_VERSION}：首字节版本号，随后是组件数量以及按组件类型 id
 * 字典序排列的 {@code (类型 id, 值树)} 条目。每个组件的值由类型编解码器转换为
 * {@link DataComponentValue} 并递归编码。所有长度、数量、深度和总字节数都受严格上限约束；
 * 未知类型、重复或乱序条目、尾随字节和非法值都会被拒绝。</p>
 */
public final class DataComponentCodec {

    /** 当前组件二进制负载格式版本。 */
    public static final int FORMAT_VERSION = 1;

    private static final byte TAG_BOOLEAN = 1;
    private static final byte TAG_INT = 2;
    private static final byte TAG_LONG = 3;
    private static final byte TAG_FLOAT = 4;
    private static final byte TAG_DOUBLE = 5;
    private static final byte TAG_STRING = 6;
    private static final byte TAG_BYTE_ARRAY = 7;
    private static final byte TAG_INT_ARRAY = 8;
    private static final byte TAG_LONG_ARRAY = 9;
    private static final byte TAG_LIST = 10;
    private static final byte TAG_MAP = 11;

    private DataComponentCodec() {
    }

    /** 将组件映射编码为确定性的字节数组。 */
    public static byte[] encode(DataComponentMap components) {
        Objects.requireNonNull(components, "components");
        if (components.size() > DataComponents.MAX_COMPONENTS_PER_STACK) {
            throw new IllegalArgumentException(
                    "Data component count " + components.size()
                            + " exceeds limit " + DataComponents.MAX_COMPONENTS_PER_STACK);
        }
        ByteWriter writer = new ByteWriter();
        writer.writeByte(FORMAT_VERSION);
        Map<String, DataComponentValue> encoded = encodeMapEntries(components);
        writeValue(writer, new DataComponentValue.MapValue(encoded), 0);
        byte[] bytes = writer.toByteArray();
        if (bytes.length > DataComponents.MAX_ENCODED_BYTES) {
            throw new IllegalArgumentException(
                    "Encoded data components exceed limit " + DataComponents.MAX_ENCODED_BYTES + " bytes");
        }
        return bytes;
    }

    /** 严格解码组件映射；未知组件类型、格式错误、乱序、重复或尾随字节都会失败。 */
    public static DataComponentMap decode(byte[] payload) {
        if (payload == null) {
            throw new IllegalArgumentException("Data component payload must not be null");
        }
        if (payload.length == 0 || payload.length > DataComponents.MAX_ENCODED_BYTES) {
            throw new IllegalArgumentException(
                    "Data component payload length " + payload.length + " outside [1, "
                            + DataComponents.MAX_ENCODED_BYTES + "]");
        }
        ByteReader reader = new ByteReader(payload);
        int version = reader.readUnsignedByte();
        if (version != FORMAT_VERSION) {
            throw new IllegalArgumentException(
                    "Unsupported data component format version " + version
                            + " (supported " + FORMAT_VERSION + ")");
        }
        DataComponentValue value = readValue(reader, 0);
        if (reader.remaining() != 0) {
            throw new IllegalArgumentException(
                    "Data component payload has " + reader.remaining() + " trailing byte(s)");
        }
        if (!(value instanceof DataComponentValue.MapValue map)) {
            throw new IllegalArgumentException("Data component payload must encode a map");
        }
        return decodeMapValue(map);
    }

    static DataComponentValue.MapValue encodeMapValue(DataComponentMap components) {
        Objects.requireNonNull(components, "components");
        if (components.size() > DataComponents.MAX_COMPONENTS_PER_STACK) {
            throw new IllegalArgumentException(
                    "Data component count " + components.size()
                            + " exceeds limit " + DataComponents.MAX_COMPONENTS_PER_STACK);
        }
        return new DataComponentValue.MapValue(encodeMapEntries(components));
    }

    static DataComponentMap decodeMapValue(DataComponentValue value) {
        if (!(value instanceof DataComponentValue.MapValue map)) {
            throw new IllegalArgumentException("Expected data component map value");
        }
        Map<DataComponentType<?>, Object> decoded = new LinkedHashMap<>();
        for (Map.Entry<String, DataComponentValue> entry : map.value().entrySet()) {
            ResourceLocation id;
            try {
                id = ResourceLocation.parse(entry.getKey());
            } catch (IllegalArgumentException invalid) {
                throw new IllegalArgumentException(
                        "Invalid data component type id '" + entry.getKey() + "'", invalid);
            }
            DataComponentType<?> type = DataComponents.require(id);
            Object componentValue = decodeTyped(type, entry.getValue());
            if (decoded.put(type, componentValue) != null) {
                throw new IllegalArgumentException("Duplicate data component type '" + id + "'");
            }
        }
        return DataComponentMap.fromEntries(decoded);
    }

    private static Map<String, DataComponentValue> encodeMapEntries(DataComponentMap components) {
        TreeMap<String, DataComponentValue> encoded = new TreeMap<>();
        for (Map.Entry<DataComponentType<?>, Object> entry : components.asMap().entrySet()) {
            DataComponentType<?> type = entry.getKey();
            if (!DataComponents.isRegistered(type)) {
                throw new IllegalArgumentException(
                        "Unregistered data component type '" + type.id() + "'");
            }
            Object value = entry.getValue();
            DataComponentValue componentValue = encodeTyped(type, value);
            if (encoded.put(type.id().toString(), componentValue) != null) {
                throw new IllegalArgumentException("Duplicate data component type '" + type.id() + "'");
            }
        }
        return encoded;
    }

    @SuppressWarnings("unchecked")
    private static <T> DataComponentValue encodeTyped(DataComponentType<T> type, Object value) {
        if (!type.valueType().isInstance(value)) {
            throw new IllegalArgumentException(
                    "Value for data component '" + type.id() + "' must be "
                            + type.valueType().getName() + ", got " + value.getClass().getName());
        }
        return type.encode((T) value);
    }

    @SuppressWarnings("unchecked")
    private static <T> T decodeTyped(DataComponentType<T> type, DataComponentValue value) {
        return type.decode(value);
    }

    private static void writeValue(ByteWriter writer, DataComponentValue value, int depth) {
        if (depth > DataComponents.MAX_NESTING_DEPTH) {
            throw new IllegalArgumentException(
                    "Data component value nesting exceeds limit " + DataComponents.MAX_NESTING_DEPTH);
        }
        switch (value) {
            case DataComponentValue.BooleanValue booleanValue -> {
                writer.writeByte(TAG_BOOLEAN);
                writer.writeBoolean(booleanValue.value());
            }
            case DataComponentValue.IntValue intValue -> {
                writer.writeByte(TAG_INT);
                writer.writeInt(intValue.value());
            }
            case DataComponentValue.LongValue longValue -> {
                writer.writeByte(TAG_LONG);
                writer.writeLong(longValue.value());
            }
            case DataComponentValue.FloatValue floatValue -> {
                writer.writeByte(TAG_FLOAT);
                writer.writeInt(Float.floatToRawIntBits(floatValue.value()));
            }
            case DataComponentValue.DoubleValue doubleValue -> {
                writer.writeByte(TAG_DOUBLE);
                writer.writeLong(Double.doubleToRawLongBits(doubleValue.value()));
            }
            case DataComponentValue.StringValue stringValue -> {
                writer.writeByte(TAG_STRING);
                writer.writeString(stringValue.value());
            }
            case DataComponentValue.ByteArrayValue array -> {
                writer.writeByte(TAG_BYTE_ARRAY);
                byte[] bytes = array.value();
                writer.writeInt(bytes.length);
                writer.writeBytes(bytes);
            }
            case DataComponentValue.IntArrayValue array -> {
                writer.writeByte(TAG_INT_ARRAY);
                int[] values = array.value();
                writer.writeInt(values.length);
                for (int element : values) {
                    writer.writeInt(element);
                }
            }
            case DataComponentValue.LongArrayValue array -> {
                writer.writeByte(TAG_LONG_ARRAY);
                long[] values = array.value();
                writer.writeInt(values.length);
                for (long element : values) {
                    writer.writeLong(element);
                }
            }
            case DataComponentValue.ListValue list -> {
                writer.writeByte(TAG_LIST);
                writer.writeInt(list.value().size());
                for (DataComponentValue element : list.value()) {
                    writeValue(writer, element, depth + 1);
                }
            }
            case DataComponentValue.MapValue map -> {
                writer.writeByte(TAG_MAP);
                writer.writeInt(map.value().size());
                for (Map.Entry<String, DataComponentValue> entry : map.value().entrySet()) {
                    writer.writeString(entry.getKey());
                    writeValue(writer, entry.getValue(), depth + 1);
                }
            }
        }
    }

    private static DataComponentValue readValue(ByteReader reader, int depth) {
        if (depth > DataComponents.MAX_NESTING_DEPTH) {
            throw new IllegalArgumentException(
                    "Data component value nesting exceeds limit " + DataComponents.MAX_NESTING_DEPTH);
        }
        int tag = reader.readUnsignedByte();
        return switch (tag) {
            case TAG_BOOLEAN -> new DataComponentValue.BooleanValue(reader.readBoolean());
            case TAG_INT -> new DataComponentValue.IntValue(reader.readInt());
            case TAG_LONG -> new DataComponentValue.LongValue(reader.readLong());
            case TAG_FLOAT -> new DataComponentValue.FloatValue(Float.intBitsToFloat(reader.readInt()));
            case TAG_DOUBLE -> new DataComponentValue.DoubleValue(Double.longBitsToDouble(reader.readLong()));
            case TAG_STRING -> new DataComponentValue.StringValue(reader.readString(DataComponents.MAX_STRING_CHARS));
            case TAG_BYTE_ARRAY -> {
                int length = reader.readLength(DataComponents.MAX_ARRAY_LENGTH, "byte array");
                yield new DataComponentValue.ByteArrayValue(reader.readBytes(length));
            }
            case TAG_INT_ARRAY -> {
                int length = reader.readLength(DataComponents.MAX_ARRAY_LENGTH, "int array");
                int[] values = new int[length];
                for (int index = 0; index < length; index++) {
                    values[index] = reader.readInt();
                }
                yield new DataComponentValue.IntArrayValue(values);
            }
            case TAG_LONG_ARRAY -> {
                int length = reader.readLength(DataComponents.MAX_ARRAY_LENGTH, "long array");
                long[] values = new long[length];
                for (int index = 0; index < length; index++) {
                    values[index] = reader.readLong();
                }
                yield new DataComponentValue.LongArrayValue(values);
            }
            case TAG_LIST -> {
                int length = reader.readLength(DataComponents.MAX_COLLECTION_SIZE, "list");
                List<DataComponentValue> values = new ArrayList<>(length);
                for (int index = 0; index < length; index++) {
                    values.add(readValue(reader, depth + 1));
                }
                yield new DataComponentValue.ListValue(values);
            }
            case TAG_MAP -> {
                int length = reader.readLength(DataComponents.MAX_COLLECTION_SIZE, "map");
                LinkedHashMap<String, DataComponentValue> values = new LinkedHashMap<>();
                String previous = null;
                for (int index = 0; index < length; index++) {
                    String key = reader.readString(DataComponents.MAX_STRING_CHARS);
                    if (previous != null && key.compareTo(previous) <= 0) {
                        throw new IllegalArgumentException(
                                "Data component map keys must be strictly sorted and unique");
                    }
                    previous = key;
                    values.put(key, readValue(reader, depth + 1));
                }
                yield new DataComponentValue.MapValue(values);
            }
            default -> throw new IllegalArgumentException("Unknown data component value tag " + tag);
        };
    }

    private static final class ByteWriter {
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        void writeByte(int value) {
            bytes.write(value & 0xFF);
        }

        void writeBoolean(boolean value) {
            writeByte(value ? 1 : 0);
        }

        void writeInt(int value) {
            bytes.write((value >>> 24) & 0xFF);
            bytes.write((value >>> 16) & 0xFF);
            bytes.write((value >>> 8) & 0xFF);
            bytes.write(value & 0xFF);
        }

        void writeLong(long value) {
            writeInt((int) (value >>> 32));
            writeInt((int) value);
        }

        void writeBytes(byte[] value) {
            bytes.write(value, 0, value.length);
        }

        void writeString(String value) {
            byte[] encoded = value.getBytes(StandardCharsets.UTF_8);
            writeInt(encoded.length);
            writeBytes(encoded);
        }

        byte[] toByteArray() {
            return bytes.toByteArray();
        }
    }

    private static final class ByteReader {
        private final byte[] data;
        private int position;

        ByteReader(byte[] data) {
            this.data = data;
        }

        int remaining() {
            return data.length - position;
        }

        void require(int count, String what) {
            if (count < 0 || count > remaining()) {
                throw new IllegalArgumentException(
                        "Truncated " + what + ": need " + count + " byte(s), only " + remaining() + " remaining");
            }
        }

        int readUnsignedByte() {
            require(1, "byte");
            return data[position++] & 0xFF;
        }

        boolean readBoolean() {
            int value = readUnsignedByte();
            if (value != 0 && value != 1) {
                throw new IllegalArgumentException("Invalid boolean value " + value);
            }
            return value == 1;
        }

        int readInt() {
            require(4, "int");
            int value = ((data[position] & 0xFF) << 24)
                    | ((data[position + 1] & 0xFF) << 16)
                    | ((data[position + 2] & 0xFF) << 8)
                    | (data[position + 3] & 0xFF);
            position += 4;
            return value;
        }

        long readLong() {
            long high = readInt() & 0xFFFFFFFFL;
            long low = readInt() & 0xFFFFFFFFL;
            return (high << 32) | low;
        }

        int readLength(int max, String what) {
            int length = readInt();
            if (length < 0 || length > max) {
                throw new IllegalArgumentException(
                        "Invalid " + what + " length " + length + " outside [0, " + max + "]");
            }
            return length;
        }

        byte[] readBytes(int length) {
            require(length, "byte array");
            byte[] value = new byte[length];
            System.arraycopy(data, position, value, 0, length);
            position += length;
            return value;
        }

        String readString(int maxChars) {
            int byteLength = readInt();
            int maxBytes = maxChars * 3;
            if (byteLength < 0 || byteLength > maxBytes) {
                throw new IllegalArgumentException(
                        "Invalid string byte length " + byteLength + " outside [0, " + maxBytes + "]");
            }
            require(byteLength, "string");
            String value;
            try {
                value = StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(data, position, byteLength))
                        .toString();
            } catch (CharacterCodingException invalid) {
                throw new IllegalArgumentException("Data component string is not valid UTF-8", invalid);
            }
            position += byteLength;
            if (value.length() > maxChars) {
                throw new IllegalArgumentException(
                        "Decoded string length " + value.length() + " exceeds limit " + maxChars);
            }
            return value;
        }
    }
}
