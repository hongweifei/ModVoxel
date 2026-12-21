package dev.modvoxel.engine.entity;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.RegistryType;

import java.util.Objects;

/**
 * 在 {@link #REGISTRY_TYPE} 下注册的可选工厂，由实体类型位置键入，用于在生成、自然刷怪和读取存档时构造模组专用实体实例。
 */
@FunctionalInterface
public interface EntityFactory {

    /** 注册表类型存储由实体类型位置键控的工厂。 */
    RegistryType<EntityFactory> REGISTRY_TYPE =
            RegistryType.of("modvoxel", "entity_factory");

    /**
     * 构造并返回实体。工厂不得把实体加入世界；调用者负责发布生成事件并插入世界。
     */
    Entity create(int id, EntityType type, Vec3 position);

    /** 工厂必须返回非空实体。 */
    static EntityFactory require(EntityFactory factory) {
        Objects.requireNonNull(factory, "factory");
        return (id, type, position) -> Objects.requireNonNull(
                factory.create(id, type, position), "entity factory returned null");
    }
}
