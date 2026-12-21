package dev.modvoxel.client.audio;

import dev.modvoxel.api.math.Vec3;

/**
 * 解析实体连接的声部的实体的实时世界位置。返回 {@code null} 意味着实体不再存在或已经死亡，这会停止附加的声部。
 */
@FunctionalInterface
public interface EntityPositionResolver {

    EntityPositionResolver NONE = entityId -> null;

    Vec3 resolve(int entityId);
}
