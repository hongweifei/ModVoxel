package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockEntitySettings;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 绑定到一个世界位置的已注册 {@link BlockEntityType} 的运行时实例。
 *
 * <p>方块实体拥有一个可选的固定大小 {@link Inventory}（大小从 {@link BlockEntitySettings#inventorySlots()} 开始）和一个由短 ASCII 名称键控的 {@link DataTag} 值的类似类型 NBT 的数据映射。数据键使用 {@code [a-zA-Z0-9_.-]{1,128}}。引擎方块实体的引擎刻实例每世界刻键入一次，并在 {@link #tick(World, long)} 返回后发布 {@link BlockEntityTickEvent}。</p>
 *
 * <p>实例由模拟线程拥有。数据和清单内容以当前二进制世界格式（MVXW v4）保存。</p>
 */
public class BlockEntity {

    private static final Pattern DATA_KEY_PATTERN = Pattern.compile("[a-zA-Z0-9_.-]{1,128}");
    public static final int MAX_DATA_ENTRIES = 1024;

    private final BlockEntityType type;
    private final BlockPos position;
    private final Inventory inventory;
    private final Map<String, DataTag> data = new LinkedHashMap<>();

    public BlockEntity(BlockEntityType type, BlockPos position) {
        this.type = Objects.requireNonNull(type, "type");
        this.position = Objects.requireNonNull(position, "position");
        int slots = type.settings().inventorySlots();
        this.inventory = slots > 0 ? new Inventory(slots) : null;
    }

    public BlockEntityType type() {
        return type;
    }

    public BlockPos position() {
        return position;
    }

    public boolean hasInventory() {
        return inventory != null;
    }

    /** 当其类型声明至少一个槽位时，返回方块实体的库存。 */
    public Optional<Inventory> inventory() {
        return Optional.ofNullable(inventory);
    }

    /** 返回库存，或者当该类型没有库存槽位时抛出。 */
    public Inventory inventoryOrThrow() {
        if (inventory == null) {
            throw new IllegalStateException("Block entity at " + position + " has no inventory");
        }
        return inventory;
    }

    public boolean isTicking() {
        return type.settings().ticking();
    }

    /**
     * 当前二进制世界格式（MVXW v4）使用的持久引擎子类鉴别器。0 = 通用方块实体，1 = 箱子，2 = 熔炉。
     */
    public int persistenceKind() {
        return 0;
    }

    /** 可重写每个刻钩子；仅针对勾选方块实体类型调用。 */
    public void tick(World world, long currentTick) {
    }

    /** 存储键入的值，替换同一键下的任何先前值。 */
    public void putData(String key, DataTag value) {
        validateKey(key);
        Objects.requireNonNull(value, "value");
        if (!data.containsKey(key) && data.size() >= MAX_DATA_ENTRIES) {
            throw new IllegalStateException(
                    "Block entity at " + position + " cannot hold more than " + MAX_DATA_ENTRIES + " data entries");
        }
        data.put(key, value);
    }

    public Optional<DataTag> data(String key) {
        validateKey(key);
        return Optional.ofNullable(data.get(key));
    }

    public DataTag getDataOrDefault(String key, DataTag fallback) {
        validateKey(key);
        Objects.requireNonNull(fallback, "fallback");
        return data.getOrDefault(key, fallback);
    }

    public Optional<DataTag> removeData(String key) {
        validateKey(key);
        return Optional.ofNullable(data.remove(key));
    }

    public void clearData() {
        data.clear();
    }

    /** 插入顺序中所有数据条目的快照不可变。 */
    public Map<String, DataTag> dataSnapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }

    public Set<String> dataKeys() {
        return Collections.unmodifiableSet(new java.util.LinkedHashSet<>(data.keySet()));
    }

    public void putInt(String key, int value) {
        putData(key, DataTag.ofInt(value));
    }

    public int getInt(String key, int fallback) {
        DataTag tag = data.get(validateKey(key));
        return tag instanceof DataTag.IntTag intTag ? intTag.value() : fallback;
    }

    public void putLong(String key, long value) {
        putData(key, DataTag.ofLong(value));
    }

    public long getLong(String key, long fallback) {
        DataTag tag = data.get(validateKey(key));
        return tag instanceof DataTag.LongTag longTag ? longTag.value() : fallback;
    }

    public void putBoolean(String key, boolean value) {
        putData(key, DataTag.ofBoolean(value));
    }

    public boolean getBoolean(String key, boolean fallback) {
        DataTag tag = data.get(validateKey(key));
        return tag instanceof DataTag.BooleanTag booleanTag ? booleanTag.value() : fallback;
    }

    public void putString(String key, String value) {
        putData(key, DataTag.ofString(value));
    }

    public String getString(String key, String fallback) {
        DataTag tag = data.get(validateKey(key));
        return tag instanceof DataTag.StringTag stringTag ? stringTag.value() : fallback;
    }

    public void putDouble(String key, double value) {
        putData(key, DataTag.ofDouble(value));
    }

    public double getDouble(String key, double fallback) {
        DataTag tag = data.get(validateKey(key));
        return tag instanceof DataTag.DoubleTag doubleTag ? doubleTag.value() : fallback;
    }

    public static String validateKey(String key) {
        if (key == null || !DATA_KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException(
                    "Block entity data key '" + key + "' must match " + DATA_KEY_PATTERN.pattern());
        }
        return key;
    }

    @Override
    public String toString() {
        return "BlockEntity[type=" + type.settings() + ", position=" + position + ", data=" + data.keySet() + "]";
    }
}
