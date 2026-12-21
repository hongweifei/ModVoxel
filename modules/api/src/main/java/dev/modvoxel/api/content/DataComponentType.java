package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.Objects;

/**
 * 物品堆栈数据组件的类型标识与强类型值编解码器。
 *
 * <p>类型的身份由 {@link #id()} 决定；可序列化的组件类型必须通过
 * {@link DataComponents#register(DataComponentType)} 注册。{@link Codec} 负责在强类型值与
 * 规范化的 {@link DataComponentValue} 之间转换，并拒绝非法值。</p>
 *
 * @param <T> 组件 Java 值类型
 */
public final class DataComponentType<T> {

    /** 强类型组件值与规范值树之间的编解码器。 */
    public interface Codec<T> {
        DataComponentValue encode(T value);

        T decode(DataComponentValue value);
    }

    private final ResourceLocation id;
    private final Class<T> valueType;
    private final Codec<T> codec;

    /**
     * 创建一个尚未注册的组件类型。持久化与网络同步要求先调用
     * {@link DataComponents#register(DataComponentType)}。
     */
    public DataComponentType(ResourceLocation id, Class<T> valueType, Codec<T> codec) {
        this.id = Objects.requireNonNull(id, "id");
        this.valueType = Objects.requireNonNull(valueType, "valueType");
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    public ResourceLocation id() {
        return id;
    }

    public Class<T> valueType() {
        return valueType;
    }

    /** 校验并编码组件值。 */
    public DataComponentValue encode(T value) {
        Objects.requireNonNull(value, "value");
        DataComponentValue encoded;
        try {
            encoded = codec.encode(value);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException(
                    "Invalid value for data component '" + id + "': " + invalid.getMessage(), invalid);
        }
        if (encoded == null) {
            throw new IllegalStateException(
                    "Codec for data component '" + id + "' returned a null value");
        }
        return encoded;
    }

    /** 解码并校验组件值。 */
    public T decode(DataComponentValue value) {
        Objects.requireNonNull(value, "value");
        T decoded;
        try {
            decoded = codec.decode(value);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException(
                    "Invalid value for data component '" + id + "': " + invalid.getMessage(), invalid);
        }
        if (decoded == null) {
            throw new IllegalStateException(
                    "Codec for data component '" + id + "' decoded a null value");
        }
        if (!valueType.isInstance(decoded)) {
            throw new IllegalStateException(
                    "Codec for data component '" + id + "' returned "
                            + decoded.getClass().getName() + ", expected " + valueType.getName());
        }
        return decoded;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof DataComponentType<?> type && id.equals(type.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "DataComponentType[" + id + "]";
    }
}
