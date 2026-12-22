package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.ai.AiContext;
import dev.modvoxel.engine.ai.AiMovement;
import dev.modvoxel.engine.ai.FleeGoal;
import dev.modvoxel.engine.ai.Goal;
import dev.modvoxel.engine.ai.LookAtGoal;
import dev.modvoxel.engine.ai.MeleeAttackGoal;
import dev.modvoxel.engine.ai.RangedAttackGoal;
import dev.modvoxel.engine.ai.TargetGoal;
import dev.modvoxel.engine.ai.WanderGoal;
import dev.modvoxel.engine.block.BlockUseEvent;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityDamageEvent;
import dev.modvoxel.engine.entity.EntityDeathEvent;
import dev.modvoxel.engine.entity.EntityDropSpawner;
import dev.modvoxel.engine.entity.EntityLoadedEvent;
import dev.modvoxel.engine.entity.EntitySpawnEvent;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.entity.Projectile;
import dev.modvoxel.engine.entity.ProjectileHit;
import dev.modvoxel.engine.entity.ProjectileProperties;
import dev.modvoxel.engine.entity.Projectiles;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.spawn.AnimalBreeding;
import dev.modvoxel.engine.spawn.NaturalSpawner;
import dev.modvoxel.engine.spawn.SpawnGroup;
import dev.modvoxel.engine.spawn.SpawnRule;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldTickEvent;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 基础模组可玩生物实现：为已实现的陆生/水生基础生物配置 AI 目标、逃跑、掉落、持久化数据键与自然刷怪规则。
 * 未列入 {@link #SPECIES} 的奇偶路径保持数据占位，不注册自然刷怪、AI 或掉落。
 */
final class BaseMobRuntime {

    static final Set<String> SPECIES = Set.of(
            "zombie", "skeleton", "creeper", "spider",
            "cow", "pig", "sheep", "chicken", "rabbit", "bat",
            "cod", "salmon", "tropical_fish", "pufferfish", "squid");

    static final String KEY_FUSE = "fuse";
    static final String KEY_AMMO = "ammo";
    static final String KEY_VARIANT = "variant";
    static final String KEY_PANIC_UNTIL = "panic_until";
    static final String KEY_BABY = "baby";
    static final String KEY_GROWTH_TICKS = "growth_ticks";

    private static final ProjectileProperties ARROW_PROPERTIES =
            new ProjectileProperties(0.02, 0.99, 100);
    private static final long DEATH_SEED_MIX = 0xC2B2AE3D27D4EB4FL;

    private BaseMobRuntime() {
    }

    static boolean isImplementedSpecies(String path) {
        return SPECIES.contains(path) || BaseTameableRuntime.isImplementedSpecies(path)
                || VillagerRuntime.isImplementedSpecies(path);
    }

    static void register(ModContext context) {
        context.events().subscribe(EntitySpawnEvent.class, event -> configureMob(event.world(), event.entity()));
        context.events().subscribe(EntityLoadedEvent.class, event -> configureMob(event.world(), event.entity()));
        context.events().subscribe(EntityDamageEvent.class, event -> {
            Entity entity = event.entity();
            if (isPassiveAnimal(pathOf(event.world(), entity))) {
                entity.putLong(KEY_PANIC_UNTIL, event.world().currentTick() + 120L);
            }
        });
        context.events().subscribe(EntityDeathEvent.class, event -> addDrops(event));
        context.events().subscribe(BlockUseEvent.class, dev.modvoxel.api.event.EventPriority.HIGH,
                BaseMobRuntime::useSpawnEgg);
        context.events().subscribe(WorldTickEvent.class, event -> tickBabyGrowth(event.world()));
        context.registries().register(EntityDropSpawner.REGISTRY_TYPE,
                ResourceLocation.of(BaseMod.NAMESPACE, "item_drops"),
                (world, position, drops) -> spawnDrops(world, position, drops));
        registerSpawnRules(context);
    }

    private static void registerSpawnRules(ModContext context) {
        NaturalSpawner spawner = new NaturalSpawner(context.events());
        ResourceLocation overworld = id("starter");
        spawner.setGroupCap(SpawnGroup.MONSTER, 40);
        spawner.setGroupCap(SpawnGroup.CREATURE, 20);
        spawner.setGroupCap(SpawnGroup.AMBIENT, 12);
        spawner.setGroupCap(SpawnGroup.WATER_CREATURE, 10);
        spawner.setGroupCap(SpawnGroup.WATER_AMBIENT, 8);
        spawner.setInitialDelayTicks(240);
        spawner.setIntervalTicks(20);
        spawner.setAttemptsPerChunk(1);
        spawner.setInitialAttemptsPerChunk(2);
        spawner.setSpawnChance(1.0);

        spawner.addRule(SpawnRule.builder(id("zombie")).group(SpawnGroup.MONSTER)
                .dimension(overworld).weight(95).groupSize(2, 4).light(0, 7)
                .medium(SpawnRule.Medium.LAND).build());
        spawner.addRule(SpawnRule.builder(id("skeleton")).group(SpawnGroup.MONSTER)
                .dimension(overworld).weight(60).groupSize(1, 2).light(0, 7)
                .medium(SpawnRule.Medium.LAND).build());
        spawner.addRule(SpawnRule.builder(id("creeper")).group(SpawnGroup.MONSTER)
                .dimension(overworld).weight(80).groupSize(1, 1).light(0, 7)
                .medium(SpawnRule.Medium.LAND).build());
        spawner.addRule(SpawnRule.builder(id("spider")).group(SpawnGroup.MONSTER)
                .dimension(overworld).weight(90).groupSize(1, 1).light(0, 7)
                .medium(SpawnRule.Medium.LAND).build());
        spawner.addRule(SpawnRule.builder(id("cow")).group(SpawnGroup.CREATURE)
                .dimension(overworld).weight(8).groupSize(2, 3).light(9, 15)
                .medium(SpawnRule.Medium.LAND).build());
        spawner.addRule(SpawnRule.builder(id("pig")).group(SpawnGroup.CREATURE)
                .dimension(overworld).weight(10).groupSize(1, 3).light(9, 15)
                .medium(SpawnRule.Medium.LAND).build());
        spawner.addRule(SpawnRule.builder(id("sheep")).group(SpawnGroup.CREATURE)
                .dimension(overworld).weight(12).groupSize(2, 4).light(9, 15)
                .medium(SpawnRule.Medium.LAND).build());
        spawner.addRule(SpawnRule.builder(id("chicken")).group(SpawnGroup.CREATURE)
                .dimension(overworld).weight(10).groupSize(2, 4).light(9, 15)
                .medium(SpawnRule.Medium.LAND).build());
        spawner.addRule(SpawnRule.builder(id("rabbit")).group(SpawnGroup.CREATURE)
                .dimension(overworld).weight(10).groupSize(2, 3).light(9, 15)
                .medium(SpawnRule.Medium.LAND).build());
        spawner.addRule(SpawnRule.builder(id("bat")).group(SpawnGroup.AMBIENT)
                .dimension(overworld).weight(10).groupSize(1, 2).light(0, 7)
                .medium(SpawnRule.Medium.AIR).build());
        spawner.addRule(SpawnRule.builder(id("cod")).group(SpawnGroup.WATER_CREATURE)
                .dimension(overworld).weight(10).groupSize(3, 6)
                .medium(SpawnRule.Medium.WATER).build());
        spawner.addRule(SpawnRule.builder(id("salmon")).group(SpawnGroup.WATER_CREATURE)
                .dimension(overworld).weight(8).groupSize(2, 4)
                .medium(SpawnRule.Medium.WATER).build());
        spawner.addRule(SpawnRule.builder(id("tropical_fish")).group(SpawnGroup.WATER_CREATURE)
                .dimension(overworld).weight(6).groupSize(2, 4)
                .medium(SpawnRule.Medium.WATER).build());
        spawner.addRule(SpawnRule.builder(id("pufferfish")).group(SpawnGroup.WATER_CREATURE)
                .dimension(overworld).weight(4).groupSize(1, 2)
                .medium(SpawnRule.Medium.WATER).build());
        spawner.addRule(SpawnRule.builder(id("squid")).group(SpawnGroup.WATER_AMBIENT)
                .dimension(overworld).weight(8).groupSize(1, 4)
                .medium(SpawnRule.Medium.WATER).build());
    }

    private static void configureMob(World world, Entity entity) {
        String path = pathOf(world, entity);
        if (path == null || !SPECIES.contains(path)) {
            return;
        }
        double speed = entity.type().settings().movementSpeed();
        switch (path) {
            case "zombie", "spider" -> configureMeleeHostile(world, entity, path, speed);
            case "skeleton" -> configureSkeleton(world, entity, speed);
            case "creeper" -> configureCreeper(world, entity, speed);
            case "cow", "pig", "sheep", "chicken", "rabbit" -> configureAnimal(world, entity, path, speed);
            case "bat" -> configureBat(world, entity, speed);
            case "cod", "salmon", "tropical_fish", "pufferfish", "squid" ->
                    configureAquatic(world, entity, path, speed);
            default -> {
            }
        }
    }

    private static void configureMeleeHostile(World world, Entity entity, String path, double speed) {
        entity.goals()
                .add(new LookAtGoal(0, 12.0, candidate -> candidate.id() != entity.id()))
                .add(new TargetGoal(1, 16.0, candidate -> validHostileTarget(entity, candidate)))
                .add(new MeleeAttackGoal(2, speed, 2.5, 16.0, 20,
                        (attacker, target) -> true,
                        (attackWorld, attacker, target) ->
                                melee(attackWorld, attacker, target, attacker.type().settings().attackDamage())));
    }

    private static void configureSkeleton(World world, Entity entity, double speed) {
        if (entity.data(KEY_AMMO).isEmpty()) {
            entity.putInt(KEY_AMMO, 12 + (entity.id() & 7));
        }
        EntityType arrowType = world.registries().registry(Registries.ENTITY_TYPE)
                .get(id("arrow")).orElse(null);
        entity.goals()
                .add(new LookAtGoal(0, 16.0, candidate -> candidate.id() != entity.id()))
                .add(new TargetGoal(1, 16.0, candidate -> validHostileTarget(entity, candidate)));
        if (arrowType != null) {
            entity.goals().add(new RangedAttackGoal(
                    2,
                    3.0,
                    16.0,
                    speed * 0.5,
                    entity.type().settings().rangedIntervalTicks(),
                    attacker -> attacker.getInt(KEY_AMMO, 0) > 0,
                    (fireWorld, attacker, target) -> {
                        if (attacker.getInt(KEY_AMMO, 0) <= 0) {
                            return;
                        }
                        attacker.putInt(KEY_AMMO, attacker.getInt(KEY_AMMO, 0) - 1);
                        fireArrow(fireWorld, attacker, target, arrowType,
                                attacker.type().settings().rangedDamage());
                    }));
        }
        entity.goals().add(new MeleeAttackGoal(3, speed, 2.5, 16.0, 20,
                (attacker, target) -> attacker.getInt(KEY_AMMO, 0) <= 0
                        || attacker.position().distanceTo(target.position()) <= 2.5,
                (attackWorld, attacker, target) ->
                        melee(attackWorld, attacker, target, attacker.type().settings().attackDamage())));
    }

    private static void configureCreeper(World world, Entity entity, double speed) {
        entity.putInt(KEY_FUSE, 0);
        entity.goals()
                .add(new LookAtGoal(0, 12.0, candidate -> candidate.id() != entity.id()))
                .add(new TargetGoal(1, 16.0, candidate -> validHostileTarget(entity, candidate)))
                .add(new CreeperGoal(2, speed));
    }

    private static void configureAnimal(World world, Entity entity, String path, double speed) {
        if (path.equals("sheep") && entity.data(KEY_VARIANT).isEmpty()) {
            long mixed = DeterministicRandom.mix(world.seed() ^ ((long) entity.id() * 0x9E3779B97F4A7C15L));
            entity.putInt(KEY_VARIANT, (int) ((mixed >>> 11) & 15L));
        }
        if (path.equals("rabbit") && entity.data(KEY_VARIANT).isEmpty()) {
            long mixed = DeterministicRandom.mix(world.seed() ^ ((long) entity.id() * 0x9E3779B97F4A7C15L));
            entity.putInt(KEY_VARIANT, (int) ((mixed >>> 11) % 6L));
        }
        if (path.equals("chicken")) {
            entity.putBoolean("no_fall", true);
        }
        if (entity.data(KEY_BABY).isEmpty()) {
            entity.putBoolean(KEY_BABY, false);
            entity.putInt(KEY_GROWTH_TICKS, 0);
        }
        entity.goals()
                .add(new WanderGoal(1, speed, 8.0, 80, WanderGoal.Medium.LAND))
                .add(new FleeGoal(3, speed * 1.6, 8.0, 120,
                        context -> context.entity().getLong(KEY_PANIC_UNTIL, 0L) > context.currentTick()));
    }

    private static void configureBat(World world, Entity entity, double speed) {
        entity.putBoolean("no_fall", true);
        entity.goals()
                .add(new WanderGoal(1, Math.max(0.12, speed), 10.0, 60, WanderGoal.Medium.FLYING));
    }

    private static void configureAquatic(World world, Entity entity, String path, double speed) {
        entity.putBoolean("no_fall", true);
        entity.putBoolean("aquatic", true);
        entity.goals()
                .add(new WanderGoal(1, Math.max(0.12, speed), 6.0, 70, WanderGoal.Medium.AQUATIC))
                .add(new FleeGoal(3, Math.max(0.25, speed * 1.8), 5.0, 60,
                        context -> context.entity().getLong(KEY_PANIC_UNTIL, 0L) > context.currentTick(),
                        WanderGoal.Medium.AQUATIC));
    }

    private static boolean isPassiveAnimal(String path) {
        return path != null && switch (path) {
            case "cow", "pig", "sheep", "chicken", "rabbit",
                    "cod", "salmon", "tropical_fish", "pufferfish", "squid" -> true;
            default -> false;
        };
    }

    private static boolean validHostileTarget(Entity owner, Entity candidate) {
        if (candidate == owner || candidate.id() == owner.id() || !candidate.isAlive()
                || candidate instanceof ItemEntity || candidate instanceof Projectile) {
            return false;
        }
        return candidate.type().settings().category() != EntityCategory.HOSTILE;
    }

    private static void melee(World world, Entity attacker, Entity target, double damage) {
        Vec3 from = attacker.position();
        Vec3 to = target.position();
        double dx = to.x() - from.x();
        double dz = to.z() - from.z();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        Vec3 knockback = horizontal > 1.0e-6
                ? new Vec3(dx / horizontal * 0.35, 0.15, dz / horizontal * 0.35)
                : new Vec3(0.0, 0.15, 0.0);
        Combat.damage(
                world,
                target,
                DamageSource.fromEntity(DamageKind.MELEE, attacker.id()),
                damage,
                knockback);
    }

    private static void fireArrow(
            World world, Entity attacker, Entity target, EntityType arrowType, double damage) {
        Vec3 from = attacker.position().add(0.0, attacker.type().settings().height() * 0.75, 0.0);
        Vec3 to = target.position().add(0.0, target.type().settings().height() * 0.5, 0.0);
        Vec3 delta = to.subtract(from);
        double horizontal = Math.sqrt(delta.x() * delta.x() + delta.z() * delta.z());
        if (horizontal < 1.0e-6) {
            return;
        }
        double speed = 0.8;
        int ticks = Math.max(1, (int) Math.ceil(horizontal / speed));
        double drag = ARROW_PROPERTIES.drag();
        double displacement = drag * (1.0 - Math.pow(drag, ticks)) / (1.0 - drag);
        double gravityFactor = (ticks - displacement) / (1.0 - drag);
        Vec3 velocity = new Vec3(
                delta.x() / displacement,
                (delta.y() + ARROW_PROPERTIES.gravity() * gravityFactor) / displacement,
                delta.z() / displacement);
        Projectiles.spawn(
                world,
                arrowType,
                from,
                velocity,
                ARROW_PROPERTIES,
                attacker.id(),
                (impactWorld, projectile, hit) -> applyArrowDamage(impactWorld, projectile, hit, damage));
    }

    private static void applyArrowDamage(
            World world, Projectile projectile, ProjectileHit hit, double damage) {
        Entity victim = hit.hitEntity().orElse(null);
        if (victim == null || !victim.isAlive()) {
            return;
        }
        Combat.damage(
                world,
                victim,
                DamageSource.projectile(projectile.ownerId(), projectile.id()),
                damage);
    }

    private static void addDrops(EntityDeathEvent event) {
        World world = event.world();
        Entity entity = event.entity();
        String path = pathOf(world, entity);
        if (path == null || !SPECIES.contains(path)) {
            return;
        }
        DeterministicRandom random = new DeterministicRandom(DeterministicRandom.mix(
                world.seed() ^ ((long) entity.id() * DEATH_SEED_MIX) ^ world.currentTick()));
        switch (path) {
            case "zombie" -> addDrop(event, world, "rotten_flesh", 1, 3, random);
            case "skeleton" -> {
                addDrop(event, world, "bone", 1, 2, random);
                addDrop(event, world, "arrow", 0, 2, random);
            }
            case "creeper" -> addDrop(event, world, "gunpowder", 1, 2, random);
            case "spider" -> addDrop(event, world, "string", 1, 2, random);
            case "cow" -> {
                addDrop(event, world, "leather", 1, 2, random);
                addDrop(event, world, "beef", 1, 3, random);
            }
            case "pig" -> addDrop(event, world, "porkchop", 1, 3, random);
            case "sheep" -> {
                addDrop(event, world, "white_wool", 1, 1, random);
                addDrop(event, world, "mutton", 1, 2, random);
            }
            case "chicken" -> {
                addDrop(event, world, "feather", 0, 2, random);
                addDrop(event, world, "chicken", 1, 1, random);
            }
            case "rabbit" -> {
                addDrop(event, world, "rabbit_hide", 0, 1, random);
                addDrop(event, world, "rabbit", 1, 1, random);
            }
            case "cod" -> addDrop(event, world, "cod", 1, 1, random);
            case "salmon" -> addDrop(event, world, "salmon", 1, 1, random);
            case "tropical_fish" -> addDrop(event, world, "tropical_fish", 1, 1, random);
            case "pufferfish" -> addDrop(event, world, "pufferfish", 1, 1, random);
            case "squid" -> addDrop(event, world, "ink_sac", 1, 3, random);
            default -> {
            }
        }
    }

    private static void addDrop(
            EntityDeathEvent event,
            World world,
            String itemPath,
            int minimum,
            int maximum,
            DeterministicRandom random) {
        int count = minimum + random.nextInt(maximum - minimum + 1);
        if (count <= 0) {
            return;
        }
        ResourceLocation itemId = dev.modvoxel.mods.kit.ContentIds.locateItem(world.registries(), itemPath);
        if (itemId == null) {
            return;
        }
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        Item item = items.get(itemId).orElse(null);
        if (item != null) {
            event.addDrop(ItemStack.of(item, count));
        }
    }

    private static void tickBabyGrowth(World world) {
        AnimalBreeding.tick(world);
    }

    private static void spawnDrops(World world, Vec3 position, List<ItemStack> drops) {
        EntityType itemType = world.registries().registry(Registries.ENTITY_TYPE)
                .get(id("item")).orElse(null);
        if (itemType == null) {
            return;
        }
        ItemDrops.spawnDeathDrops(world, itemType, position, drops);
    }

    private static void useSpawnEgg(BlockUseEvent event) {
        ItemStack held = event.held();
        if (held.isEmpty()) {
            return;
        }
        Optional<ResourceLocation> spawnId = held.item().settings().spawnEntity();
        if (spawnId.isEmpty()) {
            return;
        }
        World world = event.world();
        BlockPos feet = event.position().above();
        if (!world.containsY(feet.y()) || !world.containsY(feet.y() + 1)) {
            return;
        }
        var feetState = world.getLoadedBlockStateOrNull(feet.x(), feet.y(), feet.z());
        var headState = world.getLoadedBlockStateOrNull(feet.x(), feet.y() + 1, feet.z());
        if (feetState == null || headState == null
                || feetState.block().settings().solid() || feetState.block().settings().liquid()
                || headState.block().settings().solid() || headState.block().settings().liquid()) {
            return;
        }
        EntityType type = world.registries().registry(Registries.ENTITY_TYPE)
                .get(spawnId.get()).orElse(null);
        if (type == null) {
            return;
        }
        Vec3 position = new Vec3(feet.x() + 0.5, feet.y(), feet.z() + 0.5);
        if (world.spawnEntity(type, position).isEmpty()) {
            return;
        }
        if (event.container() != null && event.slot() >= 0) {
            event.container().setStack(event.slot(), held.shrink(1));
        }
        event.cancel();
    }

    private static String pathOf(World world, Entity entity) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        RegistryKey<EntityType> key = types.keyOf(entity.type()).orElse(null);
        return key == null ? null : key.location().path();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(BaseMod.NAMESPACE, path);
    }

    private static final class CreeperGoal implements Goal {
        private final int priority;
        private final double speed;
        private int fuse;

        private CreeperGoal(int priority, double speed) {
            this.priority = priority;
            this.speed = speed;
        }

        @Override
        public int priority() {
            return priority;
        }

        @Override
        public boolean canStart(AiContext context) {
            return context.targetOrNull() != null;
        }

        @Override
        public boolean shouldContinue(AiContext context) {
            Entity target = context.targetOrNull();
            return target != null && context.entity().position().distanceTo(target.position()) <= 16.0;
        }

        @Override
        public void tick(AiContext context) {
            Entity entity = context.entity();
            Entity target = context.targetOrNull();
            if (target == null) {
                return;
            }
            double distance = entity.position().distanceTo(target.position());
            if (distance <= 3.0) {
                fuse++;
                AiMovement.stop(context.world(), entity);
            } else {
                fuse = 0;
                AiMovement.travelToward(context.world(), entity, target.position(), speed);
            }
            entity.putInt(KEY_FUSE, fuse);
            entity.setVisualFlag(id("creeper_fuse"), fuse > 0);
            if (fuse >= 30) {
                explode(context, entity);
            }
        }

        private void explode(AiContext context, Entity entity) {
            World world = context.world();
            fuse = 0;
            entity.putInt(KEY_FUSE, 0);
            entity.setVisualFlag(id("creeper_fuse"), false);
            Vec3 center = entity.position();
            List<Entity> snapshot = new java.util.ArrayList<>(world.entities());
            for (Entity candidate : snapshot) {
                if (candidate == entity || candidate.id() == entity.id() || candidate.isDead()) {
                    continue;
                }
                double distance = candidate.position().distanceTo(center);
                if (distance > 4.0) {
                    continue;
                }
                double damage = Math.max(1.0, 8.0 - distance);
                Combat.damage(
                        world,
                        candidate,
                        DamageSource.fromEntity(DamageKind.GENERIC, entity.id()),
                        damage);
            }
            if (entity.isAlive()) {
                Combat.damage(
                        world,
                        entity,
                        DamageSource.of(DamageKind.GENERIC).bypassingInvulnerability(),
                        1000.0);
            }
        }

        @Override
        public void stop(AiContext context) {
            fuse = 0;
            if (context != null) {
                context.entity().putInt(KEY_FUSE, 0);
                context.entity().setVisualFlag(id("creeper_fuse"), false);
            }
        }
    }

}
