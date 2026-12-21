package dev.modvoxel.engine.block;

import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.RegistryType;

/**
 * 在 {@link #REGISTRY_TYPE} 下注册的可选工厂，由方块实体类型位置键入，以在放置方块或加载世界时构造专门的方块实体 （例如引擎箱或熔炉实例）。
 */
@FunctionalInterface
public interface BlockEntityFactory {

    /** 注册表类型存储由方块实体类型位置键控的工厂。 */
    RegistryType<BlockEntityFactory> REGISTRY_TYPE =
            RegistryType.of("modvoxel", "block_entity_factory");

    BlockEntity create(BlockEntityType type, BlockPos position);
}
