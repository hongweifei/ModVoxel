package dev.modvoxel.engine.world;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 按世界持久化的游戏规则集合。每条规则有严格名称、类型、默认值与值域；未知名称或类型/范围错误会立即拒绝。
 *
 * <p>规则由 { @link World } 拥有并在 {@link World#tick(long)}、生存、战斗、掉落和随机刻等系统中直接查询。
 * 修改规则会发布 {@link GameRuleChangedEvent}，供网络广播和派生状态刷新使用。</p>
 */
public final class GameRules {

    public enum Kind {
        BOOLEAN,
        INTEGER
    }

    /**
     * 规则元数据。
     */
    public record Definition(
            String name,
            Kind kind,
            String defaultValue,
            int min,
            int max,
            String description) {

        public Definition {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(defaultValue, "defaultValue");
            Objects.requireNonNull(description, "description");
            if (name.isBlank()) {
                throw new IllegalArgumentException("Game rule name must not be blank");
            }
            if (kind == Kind.INTEGER && (min > max || defaultValue.isEmpty())) {
                throw new IllegalArgumentException("Invalid integer range for game rule " + name);
            }
        }
    }

    private static final Map<String, Definition> DEFINITIONS;
    private static final Map<String, String> CANONICAL_NAMES = new LinkedHashMap<>();

    static {
        Map<String, Definition> defs = new LinkedHashMap<>();
        add(defs, booleanRule("doDaylightCycle", true, "推进昼夜时间"));
        add(defs, booleanRule("doWeatherCycle", true, "推进天气计时"));
        add(defs, booleanRule("doMobSpawning", true, "允许自然生物生成"));
        add(defs, booleanRule("keepInventory", false, "死亡时保留物品栏与装备"));
        add(defs, booleanRule("doFireTick", true, "允许火焰随机刻"));
        add(defs, integerRule("randomTickSpeed", 3, 0, 1000, "每个可随机刻区块部分的每刻抽样次数"));
        add(defs, booleanRule("naturalRegeneration", true, "饱食度足够时自然恢复生命"));
        add(defs, booleanRule("doEntityDrops", true, "生物死亡时生成掉落物"));
        add(defs, booleanRule("doTileDrops", true, "破坏方块时生成掉落物"));
        add(defs, booleanRule("mobGriefing", true, "允许生物修改方块"));
        add(defs, booleanRule("fallDamage", true, "允许坠落伤害"));
        add(defs, booleanRule("drowningDamage", true, "允许溺水伤害"));
        add(defs, booleanRule("freezeDamage", true, "允许冻结伤害"));
        add(defs, booleanRule("doImmediateRespawn", false, "死亡后立即重生"));
        add(defs, integerRule("spawnRadius", 10, 0, 128, "出生点安全搜索半径"));
        add(defs, integerRule("maxEntityCramming", 24, 0, 1000, "同一格最大实体挤压阈值"));
        DEFINITIONS = Collections.unmodifiableMap(defs);
        for (String name : DEFINITIONS.keySet()) {
            CANONICAL_NAMES.put(name.toLowerCase(Locale.ROOT), name);
        }
    }

    private final World world;
    private final Map<String, String> values = new LinkedHashMap<>();

    GameRules(World world) {
        this.world = Objects.requireNonNull(world, "world");
        for (Definition definition : DEFINITIONS.values()) {
            values.put(definition.name(), definition.defaultValue());
        }
    }

    private static Definition booleanRule(String name, boolean defaultValue, String description) {
        return new Definition(name, Kind.BOOLEAN, Boolean.toString(defaultValue), 0, 1, description);
    }

    private static Definition integerRule(String name, int defaultValue, int min, int max, String description) {
        return new Definition(name, Kind.INTEGER, Integer.toString(defaultValue), min, max, description);
    }

    private static void add(Map<String, Definition> definitions, Definition definition) {
        definitions.put(definition.name(), definition);
    }

    /** 所有内建规则定义，按声明顺序。 */
    public static Collection<Definition> definitions() {
        return DEFINITIONS.values();
    }

    public static Optional<Definition> definition(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(DEFINITIONS.get(name));
    }

    /** 规范规则名；未知规则返回空。 */
    public static Optional<String> canonicalName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(CANONICAL_NAMES.get(name.toLowerCase(Locale.ROOT)));
    }

    public boolean getBoolean(String name) {
        Definition definition = require(name, Kind.BOOLEAN);
        return Boolean.parseBoolean(values.get(definition.name()));
    }

    public int getInt(String name) {
        Definition definition = require(name, Kind.INTEGER);
        return Integer.parseInt(values.get(definition.name()));
    }

    public String getString(String name) {
        Definition definition = require(name, null);
        return values.get(definition.name());
    }

    /** 设置布尔规则；返回是否发生变化。 */
    public boolean setBoolean(String name, boolean value) {
        return setValue(name, Boolean.toString(value));
    }

    /** 设置整数规则；范围/类型非法时抛出。返回是否发生变化。 */
    public boolean setInt(String name, int value) {
        return setValue(name, Integer.toString(value));
    }

    /** 设置字符串形式的规则值，严格按注册类型和范围校验。 */
    public boolean set(String name, String value) {
        Objects.requireNonNull(value, "value");
        return setValue(name, value);
    }

    private boolean setValue(String name, String value) {
        Definition definition = require(name, null);
        String normalized = normalize(definition, value);
        String previous = values.put(definition.name(), normalized);
        if (Objects.equals(previous, normalized)) {
            return false;
        }
        world.events().post(new GameRuleChangedEvent(world, definition.name(), previous, normalized));
        return true;
    }

    private String normalize(Definition definition, String raw) {
        String text = raw.trim();
        if (definition.kind() == Kind.BOOLEAN) {
            if (text.equalsIgnoreCase("true")) {
                return "true";
            }
            if (text.equalsIgnoreCase("false")) {
                return "false";
            }
            throw new IllegalArgumentException(
                    "Game rule '" + definition.name() + "' expects true or false, got '" + raw + "'");
        }
        int value;
        try {
            value = Integer.parseInt(text);
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException(
                    "Game rule '" + definition.name() + "' expects an integer, got '" + raw + "'", invalid);
        }
        if (value < definition.min() || value > definition.max()) {
            throw new IllegalArgumentException(
                    "Game rule '" + definition.name() + "' must be in ["
                            + definition.min() + ", " + definition.max() + "], got " + value);
        }
        return Integer.toString(value);
    }

    private Definition require(String name, Kind requiredKind) {
        Objects.requireNonNull(name, "name");
        Definition definition = DEFINITIONS.get(name);
        if (definition == null) {
            throw new IllegalArgumentException("Unknown game rule '" + name + "'");
        }
        if (requiredKind != null && definition.kind() != requiredKind) {
            throw new IllegalArgumentException(
                    "Game rule '" + name + "' is " + definition.kind() + ", not " + requiredKind);
        }
        return definition;
    }

    /** 当前值的有序不可变快照，用于存档与网络同步。 */
    public Map<String, String> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    /** 以默认值重置所有规则，并逐条发布变化事件。 */
    public void reset() {
        for (Definition definition : DEFINITIONS.values()) {
            setValue(definition.name(), definition.defaultValue());
        }
    }

    /**
     * 从快照恢复规则；必须包含全部当前规则且不得包含未知名称/类型错误/超出范围的值。
     */
    public void restore(Map<String, String> snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        Map<String, String> normalized = new LinkedHashMap<>();
        for (Definition definition : DEFINITIONS.values()) {
            String raw = snapshot.get(definition.name());
            if (raw == null) {
                throw new IllegalArgumentException("Missing saved game rule '" + definition.name() + "'");
            }
            normalized.put(definition.name(), normalize(definition, raw));
        }
        for (String key : snapshot.keySet()) {
            if (!DEFINITIONS.containsKey(key)) {
                throw new IllegalArgumentException("Unknown saved game rule '" + key + "'");
            }
        }
        for (Definition definition : DEFINITIONS.values()) {
            setValue(definition.name(), normalized.get(definition.name()));
        }
    }
}
