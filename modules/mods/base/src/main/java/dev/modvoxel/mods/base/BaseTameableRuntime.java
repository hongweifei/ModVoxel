package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.ai.FleeGoal;
import dev.modvoxel.engine.ai.LookAtGoal;
import dev.modvoxel.engine.ai.WanderGoal;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityDeathEvent;
import dev.modvoxel.engine.entity.EntityLoadedEvent;
import dev.modvoxel.engine.entity.EntitySpawnEvent;
import dev.modvoxel.engine.entity.animal.TameableEntity;
import dev.modvoxel.engine.entity.vehicle.BoatEntity;
import dev.modvoxel.engine.entity.vehicle.MinecartEntity;
import dev.modvoxel.engine.entity.vehicle.MountEntity;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.World;

import java.util.Set;

/**
 * 可驯服宠物、坐骑与载具的基础运行时配置：默认数据键、AI 目标、确定性的花纹/项圈颜色、死亡掉落。
 *
 * <p>驯服、喂食、鞍/箱子/马铠交互由服务端交互层调用实体的公开方法完成；内容包通过物品路径选择
 * 食物，不在此处硬编码物品实例。</p>
 */
final class BaseTameableRuntime {

    static final Set<String> PETS = Set.of("wolf", "cat", "ocelot", "parrot");
    static final Set<String> MOUNTS = Set.of(
            "horse", "donkey", "mule", "llama", "trader_llama", "skeleton_horse", "zombie_horse");
    private static final Set<String> VEHICLES = Set.of(
            "oak_boat", "oak_chest_boat", "spruce_boat", "spruce_chest_boat",
            "birch_boat", "birch_chest_boat", "jungle_boat", "jungle_chest_boat",
            "acacia_boat", "acacia_chest_boat", "dark_oak_boat", "dark_oak_chest_boat",
            "mangrove_boat", "mangrove_chest_boat", "cherry_boat", "cherry_chest_boat",
            "pale_oak_boat", "pale_oak_chest_boat", "bamboo_raft", "bamboo_chest_raft",
            "minecart", "chest_minecart", "hopper_minecart", "furnace_minecart",
            "tnt_minecart", "spawner_minecart", "command_block_minecart");
    private static final long DROP_SEED_MIX = 0x94D049BB133111EBL;

    private BaseTameableRuntime() {
    }

    static boolean isImplementedSpecies(String path) {
        return PETS.contains(path) || MOUNTS.contains(path) || VEHICLES.contains(path);
    }

    static void register(ModContext context) {
        context.events().subscribe(EntitySpawnEvent.class,
                event -> configure(event.world(), event.entity()));
        context.events().subscribe(EntityLoadedEvent.class,
                event -> configure(event.world(), event.entity()));
        context.events().subscribe(EntityDeathEvent.class, BaseTameableRuntime::addDrops);
    }

    private static void configure(World world, Entity entity) {
        String path = pathOf(world, entity);
        if (path == null) {
            return;
        }
        if (entity instanceof MountEntity mount) {
            configureMount(world, mount, path);
            entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "tamed"), mount.isTamed());
            entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "saddled"), mount.isSaddled());
            entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "chested"), mount.hasChest());
            entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "sitting"), mount.isSitting());
            return;
        }
        if (entity instanceof TameableEntity tameable && PETS.contains(path)) {
            configurePet(world, tameable, path);
            entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "tamed"), tameable.isTamed());
            entity.setVisualFlag(ResourceLocation.of("modvoxel.base", "sitting"), tameable.isSitting());
            return;
        }
        if (entity instanceof BoatEntity || entity instanceof MinecartEntity) {
            entity.putBoolean("vehicle", true);
        }
    }

    private static void configurePet(World world, TameableEntity pet, String path) {
        if (pet.data(TameableEntity.KEY_VARIANT).isEmpty()) {
            long hash = DeterministicRandom.mix(
                    world.seed() ^ ((long) pet.id() * 0x9E3779B97F4A7C15L));
            int variants = path.equals("cat") ? 11 : path.equals("parrot") ? 5 : 1;
            pet.setVariant((int) Long.remainderUnsigned(hash, variants));
        }
        if (pet.data(TameableEntity.KEY_COLLAR_COLOR).isEmpty()) {
            pet.setCollarColor(0);
        }
        pet.goals()
                .add(new LookAtGoal(0, 8.0, candidate -> candidate.id() != pet.id()))
                .add(new WanderGoal(1, Math.max(0.12, pet.type().settings().movementSpeed()),
                        8.0, 100, WanderGoal.Medium.LAND))
                .add(new FleeGoal(2, Math.max(0.2, pet.type().settings().movementSpeed() * 1.5),
                        7.0, 100, context -> context.entity().health()
                        < context.entity().maxHealth() * 0.75));
    }

    private static void configureMount(World world, MountEntity mount, String path) {
        if (mount.data(TameableEntity.KEY_VARIANT).isEmpty()) {
            long hash = DeterministicRandom.mix(
                    world.seed() ^ ((long) mount.id() * 0xC2B2AE3D27D4EB4FL));
            mount.setVariant((int) Long.remainderUnsigned(hash, 7));
        }
        mount.goals()
                .add(new WanderGoal(1, Math.max(0.14, mount.type().settings().movementSpeed()),
                        10.0, 80, WanderGoal.Medium.LAND))
                .add(new FleeGoal(2, Math.max(0.2, mount.type().settings().movementSpeed() * 1.5),
                        8.0, 100, context -> context.entity().health()
                        < context.entity().maxHealth() * 0.4));
    }

    private static void addDrops(EntityDeathEvent event) {
        World world = event.world();
        Entity entity = event.entity();
        String path = pathOf(world, entity);
        if (path == null) {
            return;
        }
        DeterministicRandom random = new DeterministicRandom(DeterministicRandom.mix(
                world.seed() ^ ((long) entity.id() * DROP_SEED_MIX) ^ world.currentTick()));
        if (PETS.contains(path)) {
            switch (path) {
                case "parrot" -> addDrop(event, world, "feather", 1, 2, random);
                case "cat" -> addDrop(event, world, "string", 0, 2, random);
                default -> {
                }
            }
            return;
        }
        if (MOUNTS.contains(path)) {
            switch (path) {
                case "skeleton_horse" -> addDrop(event, world, "bone", 0, 2, random);
                case "zombie_horse" -> addDrop(event, world, "rotten_flesh", 0, 2, random);
                default -> addDrop(event, world, "leather", 1, 2, random);
            }
            return;
        }
        if (VEHICLES.contains(path)) {
            addExactDrop(event, world, path);
        }
    }

    private static void addExactDrop(
            EntityDeathEvent event, World world, String itemPath) {
        ResourceLocation location = dev.modvoxel.mods.kit.ContentIds.locateItem(
                world.registries(), itemPath);
        if (location == null) {
            return;
        }
        Item item = world.registries().registry(Registries.ITEM).get(location).orElse(null);
        if (item != null) {
            event.addDrop(ItemStack.of(item, 1));
        }
    }

    private static void addDrop(
            EntityDeathEvent event, World world, String itemPath,
            int minimum, int maximum, DeterministicRandom random) {
        int count = minimum + random.nextInt(maximum - minimum + 1);
        if (count <= 0) {
            return;
        }
        ResourceLocation location = dev.modvoxel.mods.kit.ContentIds.locateItem(
                world.registries(), itemPath);
        if (location == null) {
            return;
        }
        Item item = world.registries().registry(Registries.ITEM).get(location).orElse(null);
        if (item != null) {
            event.addDrop(ItemStack.of(item, count));
        }
    }

    private static String pathOf(World world, Entity entity) {
        return world.registries().registry(Registries.ENTITY_TYPE)
                .keyOf(entity.type())
                .map(key -> key.location().path())
                .orElse(null);
    }
}
