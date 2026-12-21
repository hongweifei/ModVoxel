package dev.modvoxel.engine.block;

import java.util.Arrays;
import java.util.Objects;

/**
 * 存储在方块实体的 NBT 类数据映射中的类型化值。
 *
 * <p>支持的类型包括有符号整数、浮点值、字符串、布尔值和数值数组。数组值在构造和访问时被防御性地复制。每个标签都映射到二进制世界格式使用的稳定线路类型 ID。</p>
 */
public sealed interface DataTag {

    /** 标签的电线类型。Id 是稳定的并且是保存格式的一部分。 */
    enum Type {
        BYTE(1),
        SHORT(2),
        INT(3),
        LONG(4),
        FLOAT(5),
        DOUBLE(6),
        STRING(7),
        BOOLEAN(8),
        BYTE_ARRAY(9),
        INT_ARRAY(10),
        LONG_ARRAY(11);

        private final byte wireId;

        Type(int wireId) {
            this.wireId = (byte) wireId;
        }

        public byte wireId() {
            return wireId;
        }

        public static Type fromWireId(int wireId) {
            for (Type type : values()) {
                if (type.wireId == wireId) {
                    return type;
                }
            }
            throw new IllegalArgumentException("Unknown data tag wire type id " + wireId);
        }
    }

    Type type();

    record ByteTag(byte value) implements DataTag {
        @Override
        public Type type() {
            return Type.BYTE;
        }
    }

    record ShortTag(short value) implements DataTag {
        @Override
        public Type type() {
            return Type.SHORT;
        }
    }

    record IntTag(int value) implements DataTag {
        @Override
        public Type type() {
            return Type.INT;
        }
    }

    record LongTag(long value) implements DataTag {
        @Override
        public Type type() {
            return Type.LONG;
        }
    }

    record FloatTag(float value) implements DataTag {
        public FloatTag {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException("FloatTag value must be finite");
            }
        }

        @Override
        public Type type() {
            return Type.FLOAT;
        }
    }

    record DoubleTag(double value) implements DataTag {
        public DoubleTag {
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException("DoubleTag value must be finite");
            }
        }

        @Override
        public Type type() {
            return Type.DOUBLE;
        }
    }

    record StringTag(String value) implements DataTag {
        public StringTag {
            Objects.requireNonNull(value, "value");
            if (value.length() > 32_767) {
                throw new IllegalArgumentException("StringTag value must be at most 32767 characters");
            }
        }

        @Override
        public Type type() {
            return Type.STRING;
        }
    }

    record BooleanTag(boolean value) implements DataTag {
        @Override
        public Type type() {
            return Type.BOOLEAN;
        }
    }

    record ByteArrayTag(byte[] value) implements DataTag {
        public ByteArrayTag {
            Objects.requireNonNull(value, "value");
            value = value.clone();
        }

        @Override
        public byte[] value() {
            return value.clone();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof ByteArrayTag tag && Arrays.equals(value, tag.value);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(value);
        }

        @Override
        public Type type() {
            return Type.BYTE_ARRAY;
        }
    }

    record IntArrayTag(int[] value) implements DataTag {
        public IntArrayTag {
            Objects.requireNonNull(value, "value");
            value = value.clone();
        }

        @Override
        public int[] value() {
            return value.clone();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof IntArrayTag tag && Arrays.equals(value, tag.value);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(value);
        }

        @Override
        public Type type() {
            return Type.INT_ARRAY;
        }
    }

    record LongArrayTag(long[] value) implements DataTag {
        public LongArrayTag {
            Objects.requireNonNull(value, "value");
            value = value.clone();
        }

        @Override
        public long[] value() {
            return value.clone();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof LongArrayTag tag && Arrays.equals(value, tag.value);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(value);
        }

        @Override
        public Type type() {
            return Type.LONG_ARRAY;
        }
    }

    static DataTag ofByte(byte value) {
        return new ByteTag(value);
    }

    static DataTag ofShort(short value) {
        return new ShortTag(value);
    }

    static DataTag ofInt(int value) {
        return new IntTag(value);
    }

    static DataTag ofLong(long value) {
        return new LongTag(value);
    }

    static DataTag ofFloat(float value) {
        return new FloatTag(value);
    }

    static DataTag ofDouble(double value) {
        return new DoubleTag(value);
    }

    static DataTag ofString(String value) {
        return new StringTag(value);
    }

    static DataTag ofBoolean(boolean value) {
        return new BooleanTag(value);
    }

    static DataTag ofByteArray(byte[] value) {
        return new ByteArrayTag(value);
    }

    static DataTag ofIntArray(int[] value) {
        return new IntArrayTag(value);
    }

    static DataTag ofLongArray(long[] value) {
        return new LongArrayTag(value);
    }
}
