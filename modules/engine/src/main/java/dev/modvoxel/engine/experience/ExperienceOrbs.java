package dev.modvoxel.engine.experience;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 经验球的确定性生成、合并、磁吸、拾取与掉落规则助手。
 */
public final class ExperienceOrbs {

    public static final double MERGE_RADIUS = 1.0;
    public static final double PICKUP_RADIUS = 1.25;
    public static final double MAGNET_RADIUS = 6.0;

    private ExperienceOrbs() {
    }

    /**
     * 在给定位置生成经验球；先合并到 {@value #MERGE_RADIUS} 格内的已有经验球，再创建新实体。
     * 当内容没有注册路径为 {@code experience_orb} 的实体类型时返回空。
     */
    public static Optional<ExperienceOrbEntity> spawn(World world, Vec3 position, int amount) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        if (amount <= 0) {
            return Optional.empty();
        }
        int remaining = amount;
        for (Entity entity : world.entities()) {
            if (!(entity instanceof ExperienceOrbEntity orb) || orb.isDead()) {
                continue;
            }
            if (orb.position().distanceTo(position) > MERGE_RADIUS) {
                continue;
            }
            int total = orb.amount() + remaining;
            if (total <= ExperienceOrbEntity.MAX_AMOUNT) {
                orb.setAmount(total);
                return Optional.of(orb);
            }
            orb.setAmount(ExperienceOrbEntity.MAX_AMOUNT);
            remaining = total - ExperienceOrbEntity.MAX_AMOUNT;
            if (remaining <= 0) {
                return Optional.of(orb);
            }
            break;
        }
        EntityType orbType = findOrbType(world).orElse(null);
        if (orbType == null) {
            return Optional.empty();
        }
        ExperienceOrbEntity first = null;
        while (remaining > 0) {
            int piece = Math.min(ExperienceOrbEntity.MAX_AMOUNT, remaining);
            remaining -= piece;
            int id = world.allocateEntityId();
            ExperienceOrbEntity orb = new ExperienceOrbEntity(id, orbType, position);
            orb.setAmount(piece);
            orb.setPickupDelay(0);
            orb.setVelocity(new Vec3(0.0, 0.08, 0.0));
            if (world.addEntity(orb) && first == null) {
                first = orb;
            }
        }
        return Optional.ofNullable(first);
    }

    /** 将经验球向目标位置磁吸；返回是否已进入拾取半径。 */
    public static boolean attract(World world, ExperienceOrbEntity orb, Vec3 target, double radius) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(orb, "orb");
        Objects.requireNonNull(target, "target");
        if (!Double.isFinite(radius) || radius < 0.0) {
            throw new IllegalArgumentException("Magnet radius must be finite and non-negative");
        }
        if (!orb.canBePickedUp()) {
            return false;
        }
        Vec3 delta = target.subtract(orb.position());
        double distance = delta.length();
        if (distance > radius) {
            return false;
        }
        if (distance <= PICKUP_RADIUS) {
            return true;
        }
        double step = Math.min(0.35, distance);
        Vec3 move = delta.normalize().scale(step);
        orb.setPosition(orb.position().add(move));
        orb.setVelocity(orb.velocity().scale(0.5));
        return false;
    }

    /** 移除经验球并返回其经验值。 */
    public static int collect(World world, ExperienceOrbEntity orb) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(orb, "orb");
        int amount = orb.amount();
        world.removeEntity(orb.id());
        return amount;
    }

    /** 按方块路径给予矿物/经验方块的破坏经验；未知方块返回 0。 */
    public static int defaultBlockExperience(String path) {
        if (path == null) {
            return 0;
        }
        if (path.equals("diamond_ore") || path.equals("deepslate_diamond_ore")
                || path.equals("emerald_ore") || path.equals("deepslate_emerald_ore")) {
            return 4 + (path.contains("deepslate") ? 1 : 0);
        }
        if (path.equals("lapis_ore") || path.equals("deepslate_lapis_ore")) {
            return 2 + (path.contains("deepslate") ? 1 : 0);
        }
        if (path.equals("redstone_ore") || path.equals("deepslate_redstone_ore")) {
            return 2 + (path.contains("deepslate") ? 1 : 0);
        }
        if (path.equals("coal_ore") || path.equals("deepslate_coal_ore")) {
            return 1;
        }
        if (path.equals("nether_quartz_ore")) {
            return 2;
        }
        if (path.equals("nether_gold_ore")) {
            return 1;
        }
        if (path.equals("ancient_debris")) {
            return 3;
        }
        return 0;
    }

    /** 熔炼完成产物的经验值：矿石产物与烹饪产物给出可验证的整数经验。 */
    public static int smeltingExperience(World world, ItemStack result) {
        Objects.requireNonNull(world, "world");
        if (result.isEmpty()) {
            return 0;
        }
        ResourceLocation location = world.registries().registry(Registries.ITEM)
                .keyOf(result.item())
                .map(key -> key.location())
                .orElse(null);
        if (location == null) {
            return 0;
        }
        String path = location.path();
        if (path.endsWith("_ingot") || path.equals("iron_ingot") || path.equals("gold_ingot")
                || path.equals("copper_ingot") || path.equals("netherite_ingot")) {
            return 1;
        }
        if (path.equals("charcoal") || path.equals("cooked_food") || path.endsWith("_cooked")
                || path.startsWith("cooked_")) {
            return 1;
        }
        if (path.equals("glass") || path.equals("stone") || path.equals("brick")) {
            return 1;
        }
        return 0;
    }

    private static Optional<EntityType> findOrbType(World world) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        for (ResourceLocation location : types.locations().stream().sorted().toList()) {
            if (location.path().equals("experience_orb")) {
                return types.get(location);
            }
        }
        return Optional.empty();
    }

}
