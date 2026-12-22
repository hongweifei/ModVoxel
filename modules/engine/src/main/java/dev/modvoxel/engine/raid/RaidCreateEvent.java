package dev.modvoxel.engine.raid;

import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/**
 * 在引擎准备启动一次村庄袭击时发布。模组监听并调用 {@link RaidBuilder#addWave} 等内容填充波次配置；
 * 取消事件或不添加任何波次会使 {@link RaidManager#startRaid} 不创建袭击。
 */
public final class RaidCreateEvent extends Event {

    private final World world;
    private final BlockPos center;
    private final int badOmenLevel;
    private final RaidBuilder builder;

    public RaidCreateEvent(World world, BlockPos center, int badOmenLevel, RaidBuilder builder) {
        super(true);
        this.world = Objects.requireNonNull(world, "world");
        this.center = Objects.requireNonNull(center, "center");
        this.badOmenLevel = badOmenLevel;
        this.builder = Objects.requireNonNull(builder, "builder");
    }

    public World world() {
        return world;
    }

    public BlockPos center() {
        return center;
    }

    public int badOmenLevel() {
        return badOmenLevel;
    }

    public RaidBuilder builder() {
        return builder;
    }
}
