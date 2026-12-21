package dev.modvoxel.engine.storage;

import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.WorldGenerationPipeline;

import java.nio.file.Path;

/**
 * 世界的持续边界。实现序列化加载的区块和世界设置；卸载的区块会根据需要确定性地重新生成。
 */
public interface WorldStorage {

    /**
     * 保存所有当前加载的区块和世界设置。世界不得在调用过程中同时发生变化。
     */
    void save(World world, Path file);

    /**
     * 使用冻结的注册表、事件总线和由运行时提供的生成管线加载世界。返回的世界恰好包含文件中存储的区块，并且在加载过程中不会生成额外的区块。
     */
    World load(Path file, RegistryAccess registries, EventBus events, WorldGenerationPipeline pipeline);
}
