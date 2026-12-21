package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.engine.world.World;

import java.util.List;

/**
 * 可选的内容提供者，负责把 {@link EntityDeathEvent} 收集的掉落堆栈生成到世界中。
 * 引擎不硬编码物品实体类型；模组在 {@link #REGISTRY_TYPE} 下注册一个提供者即可让死亡自动掉落。
 */
@FunctionalInterface
public interface EntityDropSpawner {

    RegistryType<EntityDropSpawner> REGISTRY_TYPE =
            RegistryType.of("modvoxel", "entity_drop_spawner");

    void spawnDrops(World world, Vec3 position, List<ItemStack> drops);
}
