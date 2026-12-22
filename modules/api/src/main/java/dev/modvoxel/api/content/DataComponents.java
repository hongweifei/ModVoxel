package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ModVoxel 物品数据组件的内置类型注册表与公共约束。
 *
 * <p>内置组件覆盖损伤、自定义名称、附魔、药水、地图 id、告示牌文本、容器内容和自定义数据。
 * 模组可通过 {@link #register(DataComponentType)} 注册额外类型；未知类型在持久化与网络解码时
 * 严格拒绝。</p>
 */
public final class DataComponents {

    /** 单个物品堆栈最多携带的组件数量。 */
    public static final int MAX_COMPONENTS_PER_STACK = 64;

    /** 单个组件映射规范化二进制编码的最大字节数（256 KiB）。 */
    public static final int MAX_ENCODED_BYTES = 256 * 1024;

    /** 组件字符串最大 UTF-16 长度。 */
    public static final int MAX_STRING_CHARS = 32_767;

    /** 组件数组值最大元素数量。 */
    public static final int MAX_ARRAY_LENGTH = 65_536;

    /** 组件列表/映射值最大元素数量。 */
    public static final int MAX_COLLECTION_SIZE = 1024;

    /** 组件值树最大嵌套深度。 */
    public static final int MAX_NESTING_DEPTH = 8;

    /** 容器组件最多槽位数量。 */
    public static final int MAX_CONTAINER_SLOTS = 128;

    /** 附魔组件最多条目数量。 */
    public static final int MAX_ENCHANTMENTS = 64;

    /** 自定义名称最大字符数。 */
    public static final int MAX_CUSTOM_NAME_CHARS = 256;

    /** 告示牌文本行数与每行最大字符数。 */
    public static final int MAX_SIGN_LINES = 4;
    public static final int MAX_SIGN_LINE_CHARS = 384;

    private static final Map<ResourceLocation, DataComponentType<?>> REGISTRY = new ConcurrentHashMap<>();

    /** 物品当前耐久损伤，仅出现在可损坏物品上；值为正整数。 */
    public static final DataComponentType<Integer> DAMAGE = registerBuiltin(
            "damage", Integer.class, intCodec(1, Integer.MAX_VALUE));

    /** 自定义物品名称。 */
    public static final DataComponentType<String> CUSTOM_NAME = registerBuiltin(
            "custom_name", String.class, stringCodec(MAX_CUSTOM_NAME_CHARS));

    /** 附魔 id 到等级的映射，等级范围 [1, 255]。 */
    @SuppressWarnings("unchecked")
    public static final DataComponentType<Map<ResourceLocation, Integer>> ENCHANTMENTS = registerBuiltin(
            "enchantments",
            (Class<Map<ResourceLocation, Integer>>) (Class<?>) Map.class,
            enchantmentMapCodec());

    /** 药水 id。 */
    public static final DataComponentType<ResourceLocation> POTION = registerBuiltin(
            "potion", ResourceLocation.class, resourceLocationCodec());

    /** 染色皮革盔甲的 RGB 颜色。 */
    public static final DataComponentType<Integer> DYED_COLOR = registerBuiltin(
            "dyed_color", Integer.class, intCodec(0, 0xFFFFFF));

    /** 地图 id。 */
    public static final DataComponentType<ResourceLocation> MAP_ID = registerBuiltin(
            "map_id", ResourceLocation.class, resourceLocationCodec());

    /** 告示牌文本行。 */
    public static final DataComponentType<List<String>> SIGN_TEXT = registerBuiltin(
            "sign_text",
            (Class<List<String>>) (Class<?>) List.class,
            signTextCodec());

    /** 容器内容槽位（按槽位顺序保存，空槽位可使用空组件占位或省略至较短列表）。 */
    public static final DataComponentType<List<ContainerSlot>> CONTAINER = registerBuiltin(
            "container",
            (Class<List<ContainerSlot>>) (Class<?>) List.class,
            containerCodec());

    /** 模组/扩展自定义结构化数据映射。 */
    public static final DataComponentType<DataComponentValue.MapValue> CUSTOM_DATA = registerBuiltin(
            "custom_data", DataComponentValue.MapValue.class, customDataCodec());

    /** 容器组件中的单个槽位。 */
    public record ContainerSlot(ResourceLocation item, int count, DataComponentMap components) {
        public ContainerSlot {
            Objects.requireNonNull(item, "item");
            if (count < 1 || count > ItemSettings.MAX_STACK_SIZE) {
                throw new IllegalArgumentException(
                        "Container slot count must be in [1, " + ItemSettings.MAX_STACK_SIZE
                                + "], got " + count);
            }
            Objects.requireNonNull(components, "components");
        }
    }

    private DataComponents() {
    }

    /** 注册一个组件类型；重复 id 立即失败。 */
    public static <T> DataComponentType<T> register(DataComponentType<T> type) {
        Objects.requireNonNull(type, "type");
        DataComponentType<?> existing = REGISTRY.putIfAbsent(type.id(), type);
        if (existing != null) {
            throw new IllegalArgumentException("Duplicate data component type '" + type.id() + "'");
        }
        return type;
    }

    /** 创建并注册一个组件类型。 */
    public static <T> DataComponentType<T> register(
            ResourceLocation id, Class<T> valueType, DataComponentType.Codec<T> codec) {
        return register(new DataComponentType<>(id, valueType, codec));
    }

    /** 按 id 查找组件类型。 */
    public static Optional<DataComponentType<?>> find(ResourceLocation id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(REGISTRY.get(id));
    }

    /** 按 id 获取组件类型；未知类型快速失败。 */
    public static DataComponentType<?> require(ResourceLocation id) {
        Objects.requireNonNull(id, "id");
        DataComponentType<?> type = REGISTRY.get(id);
        if (type == null) {
            throw new IllegalArgumentException("Unknown data component type '" + id + "'");
        }
        return type;
    }

    public static boolean isRegistered(DataComponentType<?> type) {
        Objects.requireNonNull(type, "type");
        return REGISTRY.get(type.id()) == type;
    }

    /** 返回按类型 id 字典序排列的已注册类型。 */
    public static List<DataComponentType<?>> registeredTypes() {
        List<DataComponentType<?>> types = new ArrayList<>(REGISTRY.values());
        types.sort((left, right) -> left.id().toString().compareTo(right.id().toString()));
        return List.copyOf(types);
    }

    private static <T> DataComponentType<T> registerBuiltin(
            String path, Class<T> valueType, DataComponentType.Codec<T> codec) {
        return register(ResourceLocation.of("modvoxel", path), valueType, codec);
    }

    private static DataComponentType.Codec<Integer> intCodec(int minimum, int maximum) {
        return new DataComponentType.Codec<>() {
            @Override
            public DataComponentValue encode(Integer value) {
                if (value < minimum || value > maximum) {
                    throw new IllegalArgumentException(
                            "Integer value " + value + " outside [" + minimum + ", " + maximum + "]");
                }
                return new DataComponentValue.IntValue(value);
            }

            @Override
            public Integer decode(DataComponentValue value) {
                if (!(value instanceof DataComponentValue.IntValue integer)) {
                    throw new IllegalArgumentException("Expected integer value");
                }
                return integer.value();
            }
        };
    }

    private static DataComponentType.Codec<String> stringCodec(int maxChars) {
        return new DataComponentType.Codec<>() {
            @Override
            public DataComponentValue encode(String value) {
                if (value.length() > maxChars) {
                    throw new IllegalArgumentException(
                            "String length " + value.length() + " exceeds limit " + maxChars);
                }
                return new DataComponentValue.StringValue(value);
            }

            @Override
            public String decode(DataComponentValue value) {
                if (!(value instanceof DataComponentValue.StringValue string)) {
                    throw new IllegalArgumentException("Expected string value");
                }
                if (string.value().length() > maxChars) {
                    throw new IllegalArgumentException(
                            "String length " + string.value().length() + " exceeds limit " + maxChars);
                }
                return string.value();
            }
        };
    }

    private static DataComponentType.Codec<ResourceLocation> resourceLocationCodec() {
        return new DataComponentType.Codec<>() {
            @Override
            public DataComponentValue encode(ResourceLocation value) {
                return new DataComponentValue.StringValue(value.toString());
            }

            @Override
            public ResourceLocation decode(DataComponentValue value) {
                if (!(value instanceof DataComponentValue.StringValue string)) {
                    throw new IllegalArgumentException("Expected resource location string");
                }
                return ResourceLocation.parse(string.value());
            }
        };
    }

    private static DataComponentType.Codec<Map<ResourceLocation, Integer>> enchantmentMapCodec() {
        return new DataComponentType.Codec<>() {
            @Override
            public DataComponentValue encode(Map<ResourceLocation, Integer> value) {
                if (value.size() > MAX_ENCHANTMENTS) {
                    throw new IllegalArgumentException(
                            "Enchantment count " + value.size() + " exceeds limit " + MAX_ENCHANTMENTS);
                }
                TreeMap<String, DataComponentValue> encoded = new TreeMap<>();
                for (Map.Entry<ResourceLocation, Integer> entry : value.entrySet()) {
                    ResourceLocation id = Objects.requireNonNull(entry.getKey(), "enchantment id");
                    Integer level = Objects.requireNonNull(entry.getValue(), "enchantment level");
                    if (level < 1 || level > 255) {
                        throw new IllegalArgumentException(
                                "Enchantment level " + level + " outside [1, 255] for '" + id + "'");
                    }
                    if (encoded.put(id.toString(), new DataComponentValue.IntValue(level)) != null) {
                        throw new IllegalArgumentException("Duplicate enchantment '" + id + "'");
                    }
                }
                return new DataComponentValue.MapValue(encoded);
            }

            @Override
            public Map<ResourceLocation, Integer> decode(DataComponentValue value) {
                if (!(value instanceof DataComponentValue.MapValue map)) {
                    throw new IllegalArgumentException("Expected enchantment map");
                }
                if (map.value().size() > MAX_ENCHANTMENTS) {
                    throw new IllegalArgumentException(
                            "Enchantment count " + map.value().size() + " exceeds limit " + MAX_ENCHANTMENTS);
                }
                LinkedHashMap<ResourceLocation, Integer> decoded = new LinkedHashMap<>();
                for (Map.Entry<String, DataComponentValue> entry : map.value().entrySet()) {
                    ResourceLocation id = ResourceLocation.parse(entry.getKey());
                    if (!(entry.getValue() instanceof DataComponentValue.IntValue level)) {
                        throw new IllegalArgumentException("Enchantment level for '" + id + "' must be integer");
                    }
                    if (level.value() < 1 || level.value() > 255) {
                        throw new IllegalArgumentException(
                                "Enchantment level " + level.value() + " outside [1, 255] for '" + id + "'");
                    }
                    if (decoded.put(id, level.value()) != null) {
                        throw new IllegalArgumentException("Duplicate enchantment '" + id + "'");
                    }
                }
                return Collections.unmodifiableMap(decoded);
            }
        };
    }

    private static DataComponentType.Codec<List<String>> signTextCodec() {
        return new DataComponentType.Codec<>() {
            @Override
            public DataComponentValue encode(List<String> value) {
                if (value.size() > MAX_SIGN_LINES) {
                    throw new IllegalArgumentException(
                            "Sign text line count " + value.size() + " exceeds limit " + MAX_SIGN_LINES);
                }
                List<DataComponentValue> lines = new ArrayList<>(value.size());
                for (String line : value) {
                    Objects.requireNonNull(line, "sign line");
                    if (line.length() > MAX_SIGN_LINE_CHARS) {
                        throw new IllegalArgumentException(
                                "Sign line length " + line.length() + " exceeds limit " + MAX_SIGN_LINE_CHARS);
                    }
                    lines.add(new DataComponentValue.StringValue(line));
                }
                return new DataComponentValue.ListValue(lines);
            }

            @Override
            public List<String> decode(DataComponentValue value) {
                if (!(value instanceof DataComponentValue.ListValue list)) {
                    throw new IllegalArgumentException("Expected sign text line list");
                }
                if (list.value().size() > MAX_SIGN_LINES) {
                    throw new IllegalArgumentException(
                            "Sign text line count " + list.value().size() + " exceeds limit " + MAX_SIGN_LINES);
                }
                List<String> lines = new ArrayList<>(list.value().size());
                for (DataComponentValue element : list.value()) {
                    if (!(element instanceof DataComponentValue.StringValue line)) {
                        throw new IllegalArgumentException("Sign line must be string");
                    }
                    if (line.value().length() > MAX_SIGN_LINE_CHARS) {
                        throw new IllegalArgumentException(
                                "Sign line length " + line.value().length()
                                        + " exceeds limit " + MAX_SIGN_LINE_CHARS);
                    }
                    lines.add(line.value());
                }
                return List.copyOf(lines);
            }
        };
    }

    private static DataComponentType.Codec<List<ContainerSlot>> containerCodec() {
        return new DataComponentType.Codec<>() {
            @Override
            public DataComponentValue encode(List<ContainerSlot> value) {
                if (value.size() > MAX_CONTAINER_SLOTS) {
                    throw new IllegalArgumentException(
                            "Container slot count " + value.size() + " exceeds limit " + MAX_CONTAINER_SLOTS);
                }
                List<DataComponentValue> encoded = new ArrayList<>(value.size());
                for (ContainerSlot slot : value) {
                    Objects.requireNonNull(slot, "container slot");
                    Map<String, DataComponentValue> entry = new LinkedHashMap<>();
                    entry.put("item", new DataComponentValue.StringValue(slot.item().toString()));
                    entry.put("count", new DataComponentValue.IntValue(slot.count()));
                    entry.put("components", DataComponentCodec.encodeMapValue(slot.components()));
                    encoded.add(new DataComponentValue.MapValue(entry));
                }
                return new DataComponentValue.ListValue(encoded);
            }

            @Override
            public List<ContainerSlot> decode(DataComponentValue value) {
                if (!(value instanceof DataComponentValue.ListValue list)) {
                    throw new IllegalArgumentException("Expected container slot list");
                }
                if (list.value().size() > MAX_CONTAINER_SLOTS) {
                    throw new IllegalArgumentException(
                            "Container slot count " + list.value().size()
                                    + " exceeds limit " + MAX_CONTAINER_SLOTS);
                }
                List<ContainerSlot> slots = new ArrayList<>(list.value().size());
                for (DataComponentValue element : list.value()) {
                    if (!(element instanceof DataComponentValue.MapValue entry)) {
                        throw new IllegalArgumentException("Container slot must be object");
                    }
                    Set<String> keys = entry.value().keySet();
                    if (!keys.equals(Set.of("item", "count", "components"))) {
                        throw new IllegalArgumentException(
                                "Container slot requires exactly item, count and components fields");
                    }
                    DataComponentValue itemValue = entry.value().get("item");
                    DataComponentValue countValue = entry.value().get("count");
                    DataComponentValue componentsValue = entry.value().get("components");
                    if (!(itemValue instanceof DataComponentValue.StringValue itemString)) {
                        throw new IllegalArgumentException("Container slot item must be string");
                    }
                    if (!(countValue instanceof DataComponentValue.IntValue countInt)) {
                        throw new IllegalArgumentException("Container slot count must be integer");
                    }
                    ResourceLocation item = ResourceLocation.parse(itemString.value());
                    DataComponentMap components = DataComponentCodec.decodeMapValue(componentsValue);
                    slots.add(new ContainerSlot(item, countInt.value(), components));
                }
                return List.copyOf(slots);
            }
        };
    }

    private static DataComponentType.Codec<DataComponentValue.MapValue> customDataCodec() {
        return new DataComponentType.Codec<>() {
            @Override
            public DataComponentValue encode(DataComponentValue.MapValue value) {
                return value;
            }

            @Override
            public DataComponentValue.MapValue decode(DataComponentValue value) {
                if (!(value instanceof DataComponentValue.MapValue map)) {
                    throw new IllegalArgumentException("Custom data must be a map value");
                }
                return map;
            }
        };
    }
}
