package dev.modvoxel.engine.entity.vehicle;

import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.animal.TameableEntity;

import java.util.Set;

/**
 * 依据注册路径构造内置的船、矿车和坐骑实体。内容模组仍可注册自己的 {@code EntityFactory}
 * 覆盖此回退；这里只提供核心机制的默认实现。
 */
public final class VehicleFactory {

    private static final Set<String> TAMEABLE_PETS = Set.of("wolf", "cat", "ocelot", "parrot");
    private static final Set<String> MOUNTS = Set.of(
            "horse", "donkey", "mule", "llama", "trader_llama", "skeleton_horse", "zombie_horse");

    private VehicleFactory() {
    }

    /** 对已知路径返回专门实体，否则返回 {@code null}。 */
    public static Entity createIfKnown(int id, EntityType type, Vec3 position, String path) {
        if (path == null || path.isEmpty()) {
            return null;
        }
        if (path.endsWith("_chest_boat") || path.equals("bamboo_chest_raft")) {
            return new BoatEntity(id, type, position, true);
        }
        if (path.endsWith("_boat") || path.endsWith("_raft")) {
            return new BoatEntity(id, type, position, false);
        }
        if (path.equals("chest_minecart") || path.equals("hopper_minecart")
                || path.equals("furnace_minecart") || path.equals("tnt_minecart")
                || path.equals("spawner_minecart") || path.equals("command_block_minecart")
                || path.equals("minecart")) {
            return new MinecartEntity(id, type, position, path);
        }
        if (TAMEABLE_PETS.contains(path)) {
            return new TameableEntity(id, type, position);
        }
        if (MOUNTS.contains(path)) {
            return new MountEntity(id, type, position, path);
        }
        return null;
    }
}
