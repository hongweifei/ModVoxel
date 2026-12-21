package dev.modvoxel.api.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 数据组件的规范化、不可变值树。
 *
 * <p>组件类型通过 {@link DataComponentType.Codec} 将强类型 Java 值编码/解码为该值树；
 * 世界存储、玩家 sidecar 与网络协议共享同一套二进制编码，保证确定性顺序与严格校验。</p>
 */
public sealed interface DataComponentValue {

    record BooleanValue(boolean value) implements DataComponentValue {
    }

    record IntValue(int value) implements DataComponentValue {
    }

    record LongValue(long value) implements DataComponentValue {
    }

    record FloatValue(float value) implements DataComponentValue {
        public FloatValue {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException("Float component value must be finite");
            }
        }
    }

    record DoubleValue(double value) implements DataComponentValue {
        public DoubleValue {
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException("Double component value must be finite");
            }
        }
    }

    record StringValue(String value) implements DataComponentValue {
        public StringValue {
            Objects.requireNonNull(value, "value");
            if (value.length() > DataComponents.MAX_STRING_CHARS) {
                throw new IllegalArgumentException(
                        "String component value exceeds limit " + DataComponents.MAX_STRING_CHARS);
            }
        }
    }

    record ByteArrayValue(byte[] value) implements DataComponentValue {
        public ByteArrayValue {
            Objects.requireNonNull(value, "value");
            if (value.length > DataComponents.MAX_ARRAY_LENGTH) {
                throw new IllegalArgumentException(
                        "Byte array component value exceeds limit " + DataComponents.MAX_ARRAY_LENGTH);
            }
            value = value.clone();
        }

        @Override
        public byte[] value() {
            return value.clone();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof ByteArrayValue array && java.util.Arrays.equals(value, array.value);
        }

        @Override
        public int hashCode() {
            return java.util.Arrays.hashCode(value);
        }
    }

    record IntArrayValue(int[] value) implements DataComponentValue {
        public IntArrayValue {
            Objects.requireNonNull(value, "value");
            if (value.length > DataComponents.MAX_ARRAY_LENGTH) {
                throw new IllegalArgumentException(
                        "Int array component value exceeds limit " + DataComponents.MAX_ARRAY_LENGTH);
            }
            value = value.clone();
        }

        @Override
        public int[] value() {
            return value.clone();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof IntArrayValue array && java.util.Arrays.equals(value, array.value);
        }

        @Override
        public int hashCode() {
            return java.util.Arrays.hashCode(value);
        }
    }

    record LongArrayValue(long[] value) implements DataComponentValue {
        public LongArrayValue {
            Objects.requireNonNull(value, "value");
            if (value.length > DataComponents.MAX_ARRAY_LENGTH) {
                throw new IllegalArgumentException(
                        "Long array component value exceeds limit " + DataComponents.MAX_ARRAY_LENGTH);
            }
            value = value.clone();
        }

        @Override
        public long[] value() {
            return value.clone();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof LongArrayValue array && java.util.Arrays.equals(value, array.value);
        }

        @Override
        public int hashCode() {
            return java.util.Arrays.hashCode(value);
        }
    }

    record ListValue(List<DataComponentValue> value) implements DataComponentValue {
        public ListValue {
            Objects.requireNonNull(value, "value");
            if (value.size() > DataComponents.MAX_COLLECTION_SIZE) {
                throw new IllegalArgumentException(
                        "List component value exceeds limit " + DataComponents.MAX_COLLECTION_SIZE);
            }
            List<DataComponentValue> copy = new ArrayList<>(value.size());
            for (DataComponentValue element : value) {
                copy.add(Objects.requireNonNull(element, "list element"));
            }
            value = List.copyOf(copy);
        }
    }

    record MapValue(Map<String, DataComponentValue> value) implements DataComponentValue {
        public MapValue {
            Objects.requireNonNull(value, "value");
            if (value.size() > DataComponents.MAX_COLLECTION_SIZE) {
                throw new IllegalArgumentException(
                        "Map component value exceeds limit " + DataComponents.MAX_COLLECTION_SIZE);
            }
            TreeMap<String, DataComponentValue> sorted = new TreeMap<>();
            for (Map.Entry<String, DataComponentValue> entry : value.entrySet()) {
                String key = Objects.requireNonNull(entry.getKey(), "map key");
                if (key.isEmpty() || key.length() > DataComponents.MAX_STRING_CHARS) {
                    throw new IllegalArgumentException("Invalid component map key length");
                }
                DataComponentValue previous = sorted.put(
                        key, Objects.requireNonNull(entry.getValue(), "map value"));
                if (previous != null) {
                    throw new IllegalArgumentException("Duplicate component map key '" + key + "'");
                }
            }
            value = Collections.unmodifiableMap(new LinkedHashMap<>(sorted));
        }
    }
}
