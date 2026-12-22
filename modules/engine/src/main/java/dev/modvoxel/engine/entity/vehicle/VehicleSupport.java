package dev.modvoxel.engine.entity.vehicle;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.List;

/** 载具共享辅助：路径解析、座位偏移和库存掉落。 */
public final class VehicleSupport {

    private VehicleSupport() {
    }

    public static String pathOf(World world, Entity entity) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        return types.keyOf(entity.type()).map(key -> key.location().path()).orElse("");
    }

    public static String itemPath(World world, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        Registry<dev.modvoxel.api.content.Item> items = world.registries().registry(Registries.ITEM);
        return items.keyOf(stack.item()).map(key -> key.location().path()).orElse("");
    }

    /** 按载具 yaw 计算局部座位偏移。 */
    public static Vec3 seatOffset(Vec3 origin, float yaw, double forward, double side, double height) {
        double radians = Math.toRadians(yaw);
        double sin = Math.sin(radians);
        double cos = Math.cos(radians);
        // yaw 0 面向 +Z；right 向量为 +X。
        double x = origin.x() + side * cos + forward * sin;
        double z = origin.z() - side * sin + forward * cos;
        return new Vec3(x, origin.y() + height, z);
    }

    public static void dropInventory(World world, Vec3 position, Inventory inventory) {
        if (inventory == null || inventory.isEmpty()) {
            return;
        }
        EntityType itemType = world.registries().registry(Registries.ENTITY_TYPE)
                .locations().stream()
                .filter(location -> location.path().equals("item"))
                .sorted()
                .findFirst()
                .flatMap(location -> world.registries().registry(Registries.ENTITY_TYPE).get(location))
                .orElse(null);
        if (itemType == null) {
            return;
        }
        List<ItemStack> drops = new ArrayList<>();
        for (ItemStack stack : inventory.snapshot()) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
        if (!drops.isEmpty()) {
            ItemDrops.spawnAll(world, itemType, position, drops, ItemDrops.DEFAULT_PICKUP_DELAY_TICKS);
        }
        inventory.clear();
    }

    public static EntityType itemEntityType(World world) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        for (ResourceLocation location : types.locations().stream().sorted().toList()) {
            if (location.path().equals("item")) {
                return types.get(location).orElse(null);
            }
        }
        return null;
    }
}
