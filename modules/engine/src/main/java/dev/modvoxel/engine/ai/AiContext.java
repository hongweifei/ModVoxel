package dev.modvoxel.engine.ai;

import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 每个刻上下文提供给 AI 目标及其调度程序。
 *
 * @param world 世界包含实体
 * @param entity 实体目标驱动
 * @param currentTick 逻辑世界刻
 */
public record AiContext(World world, Entity entity, long currentTick) {

    public AiContext {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
    }

    /** 当前攻击目标为实体，通过世界解决，或者为空。 */
    public Optional<Entity> target() {
        return entity.target(world);
    }

    /** 热目标路径的无分配当前目标查找；null 当缺席或死亡时。 */
    public Entity targetOrNull() {
        return entity.targetOrNull(world);
    }
}
