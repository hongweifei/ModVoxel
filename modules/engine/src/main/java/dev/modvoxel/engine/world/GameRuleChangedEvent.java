package dev.modvoxel.engine.world;

import dev.modvoxel.api.event.Event;

import java.util.Objects;

/**
 * 游戏规则值变化事件。仅当规则实际发生变化时发布，监听器可用于同步网络或刷新派生状态。
 */
public final class GameRuleChangedEvent extends Event {

    private final World world;
    private final String name;
    private final String previousValue;
    private final String newValue;

    public GameRuleChangedEvent(World world, String name, String previousValue, String newValue) {
        super(false);
        this.world = Objects.requireNonNull(world, "world");
        this.name = Objects.requireNonNull(name, "name");
        this.previousValue = Objects.requireNonNull(previousValue, "previousValue");
        this.newValue = Objects.requireNonNull(newValue, "newValue");
    }

    public World world() {
        return world;
    }

    public String name() {
        return name;
    }

    public String previousValue() {
        return previousValue;
    }

    public String newValue() {
        return newValue;
    }
}
