package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.Aabb;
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
import dev.modvoxel.engine.alchemy.PotionRuntime;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityDamageEvent;
import dev.modvoxel.engine.entity.EntityDeathEvent;
import dev.modvoxel.engine.entity.EntityFactory;
import dev.modvoxel.engine.entity.EntityLoadedEvent;
import dev.modvoxel.engine.entity.EntitySpawnEvent;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.entity.Projectile;
import dev.modvoxel.engine.entity.ProjectileHit;
import dev.modvoxel.engine.entity.ProjectileProperties;
import dev.modvoxel.engine.entity.Projectiles;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.raid.RaidBuilder;
import dev.modvoxel.engine.raid.RaidCreateEvent;
import dev.modvoxel.engine.spawn.AnimalBreeding;
import dev.modvoxel.engine.spawn.NaturalSpawner;
import dev.modvoxel.engine.spawn.SpawnGroup;
import dev.modvoxel.engine.spawn.SpawnRule;
import dev.modvoxel.engine.trade.MerchantData;
import dev.modvoxel.engine.trade.TradeOffer;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldTickEvent;
import dev.modvoxel.mods.kit.ContentIds;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 村民、流浪商人、13 种普通职业、交易报价、工作站绑定、繁殖/幼年/夜间行为以及灾厄村民袭击内容。
 *
 * <p>实体类型与方块来自基础奇偶内容表；职业、工作站点匹配、报价与波次模板全部登记在
 * {@code modvoxel.base} 命名空间。运行时状态通过 {@link MerchantData} 与实体数据持久化，
 * 引擎袭击调度器通过 {@link RaidCreateEvent} 回调由本类填充波次。</p>
 */
public final class VillagerRuntime {

    public static final int RESTOCK_INTERVAL_TICKS = 6_000;
    public static final int WANDERING_TRADER_LIFETIME_TICKS = 48_000;
    public static final int WANDERING_TRADER_SPAWN_INTERVAL_TICKS = 24_000;
    public static final int WORKSTATION_SCAN_RADIUS = 12;
    public static final int WORKSTATION_SCAN_Y = 3;
    public static final int BREEDING_INTERVAL_TICKS = 200;
    public static final int TRADE_XP_PER_LEVEL_BASE = 1;

    private static final String NS = BaseMod.NAMESPACE;
    private static final String KEY_VILLAGER_INITIALIZED = "villager_initialized";
    private static final String KEY_TRADER_INITIALIZED = "wandering_trader_initialized";
    private static final String KEY_TRADER_AGE = "wandering_trader_age";
    private static final String KEY_PANIC_UNTIL = "panic_until";
    private static final String KEY_VILLAGER_SLEEPING = "sleeping";
    private static final String KEY_RAID_ALERT = "raid_alert";
    private static final String KEY_FANGS_OWNER = "fangs_owner";
    private static final String KEY_FANGS_AGE = "fangs_age";
    private static final String KEY_FANGS_DAMAGE = "fangs_damage";
    private static final String KEY_EVOKER_COOLDOWN = "evoker_cast_cooldown";
    private static final String KEY_WITCH_COOLDOWN = "witch_brew_cooldown";

    private static final ResourceLocation PROFESSION_NONE = id("none");
    private static final ResourceLocation PROFESSION_WANDERING = id("wandering_trader");
    private static final ResourceLocation FLAG_VILLAGER = id("villager");
    private static final ResourceLocation FLAG_TRADER = id("wandering_trader");
    private static final ResourceLocation FLAG_PANIC = id("panic");
    private static final ResourceLocation FLAG_RAID = id("raid_alert");
    private static final ResourceLocation FLAG_SLEEPING = id("sleeping");
    private static final ResourceLocation FLAG_SHAKING = id("shaking");
    private static final ResourceLocation FLAG_TRADER_AGE = id("trader");
    private static final ProjectileProperties ARROW_PROPERTIES =
            new ProjectileProperties(0.02, 0.99, 100);
    private static final long DEATH_SEED_MIX = 0xC2B2AE3D27D4EB4FL;

    private static final Set<String> VILLAGER_TYPES = Set.of("villager", "wandering_trader");
    private static final Set<String> RAIDER_TYPES = Set.of(
            "pillager", "vindicator", "evoker", "witch", "ravager");
    private static final Set<String> PROFESSIONS = Set.of(
            "armorer", "butcher", "cartographer", "cleric", "farmer", "fisherman", "fletcher",
            "leatherworker", "librarian", "mason", "shepherd", "toolsmith", "weaponsmith");
    private static final Map<String, String> WORKSTATION_PROFESSIONS = Map.ofEntries(
            Map.entry("blast_furnace", "armorer"),
            Map.entry("smoker", "butcher"),
            Map.entry("cartography_table", "cartographer"),
            Map.entry("brewing_stand", "cleric"),
            Map.entry("composter", "farmer"),
            Map.entry("barrel", "fisherman"),
            Map.entry("fletching_table", "fletcher"),
            Map.entry("cauldron", "leatherworker"),
            Map.entry("water_cauldron", "leatherworker"),
            Map.entry("lava_cauldron", "leatherworker"),
            Map.entry("powder_snow_cauldron", "leatherworker"),
            Map.entry("lectern", "librarian"),
            Map.entry("stonecutter", "mason"),
            Map.entry("loom", "shepherd"),
            Map.entry("smithing_table", "toolsmith"),
            Map.entry("grindstone", "weaponsmith"));
    private static final Map<String, String> PROFESSION_WORKSTATIONS = Map.ofEntries(
            Map.entry("armorer", "blast_furnace"),
            Map.entry("butcher", "smoker"),
            Map.entry("cartographer", "cartography_table"),
            Map.entry("cleric", "brewing_stand"),
            Map.entry("farmer", "composter"),
            Map.entry("fisherman", "barrel"),
            Map.entry("fletcher", "fletching_table"),
            Map.entry("leatherworker", "cauldron"),
            Map.entry("librarian", "lectern"),
            Map.entry("mason", "stonecutter"),
            Map.entry("shepherd", "loom"),
            Map.entry("toolsmith", "smithing_table"),
            Map.entry("weaponsmith", "grindstone"));

    private record OfferTemplate(
            String inputA, int countA,
            String inputB, int countB,
            String output, int countOut,
            int maxUses, int xp, double multiplier, int minLevel) {
    }

    private static final Map<String, List<OfferTemplate>> TEMPLATES = buildTemplates();

    private VillagerRuntime() {
    }

    public static void register(ModContext context) {
        context.events().subscribe(EntitySpawnEvent.class,
                event -> configure(event.world(), event.entity(), true));
        context.events().subscribe(EntityLoadedEvent.class,
                event -> configure(event.world(), event.entity(), false));
        context.events().subscribe(EntityDamageEvent.class, VillagerRuntime::onDamage);
        context.events().subscribe(EntityDeathEvent.class, VillagerRuntime::addDrops);
        context.events().subscribe(WorldTickEvent.class, event -> tickWorld(event.world()));
        context.events().subscribe(RaidCreateEvent.class, VillagerRuntime::configureRaid);
        registerEntityFactories(context);
        registerSpawnRules(context);
    }

    /** 是否为本模块实现的村民/流浪商人/灾厄村民路径。 */
    public static boolean isImplementedSpecies(String path) {
        return path != null && (VILLAGER_TYPES.contains(path) || RAIDER_TYPES.contains(path));
    }

    public static boolean isProfession(ResourceLocation profession) {
        return profession != null
                && (PROFESSIONS.contains(profession.path())
                || PROFESSION_NONE.equals(profession)
                || PROFESSION_WANDERING.equals(profession));
    }

    public static Optional<ResourceLocation> professionForWorkstation(
            World world, BlockPos position) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        var state = world.getLoadedBlockState(position).orElse(null);
        if (state == null) {
            return Optional.empty();
        }
        Registry<dev.modvoxel.api.content.Block> blocks = world.registries().registry(Registries.BLOCK);
        String path = blocks.keyOf(state.block())
                .map(key -> key.location().path()).orElse("");
        String profession = WORKSTATION_PROFESSIONS.get(path);
        return profession == null ? Optional.empty() : Optional.of(id(profession));
    }

    public static String workstationPathForProfession(ResourceLocation profession) {
        if (profession == null) {
            return null;
        }
        return PROFESSION_WORKSTATIONS.get(profession.path());
    }

    /** 为村民绑定工作站并转职；位置必须对应其职业工作站，且未被其他村民占用。 */
    public static boolean assignWorkstation(World world, Entity entity, BlockPos position) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(position, "position");
        if (!isPath(world, entity, "villager") || AnimalBreeding.isBaby(entity)) {
            return false;
        }
        Optional<ResourceLocation> profession = professionForWorkstation(world, position);
        if (profession.isEmpty()) {
            return false;
        }
        for (Entity other : world.entities()) {
            if (other == entity || other.id() == entity.id() || !isPath(world, other, "villager")) {
                continue;
            }
            Optional<BlockPos> claimed = MerchantData.of(other).workstation();
            if (claimed.isPresent() && claimed.get().equals(position)) {
                return false;
            }
        }
        MerchantData data = MerchantData.of(entity);
        data.setWorkstation(position);
        data.setProfession(profession.get());
        if (data.nextRestockTick() <= 0L) {
            data.setNextRestockTick(world.currentTick() + RESTOCK_INTERVAL_TICKS);
        }
        refreshOffers(world, entity, data);
        updateVillagerFlags(world, entity, data);
        return true;
    }

    public static void releaseWorkstation(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        MerchantData data = MerchantData.of(entity);
        data.setWorkstation(null);
        data.setProfession(PROFESSION_NONE);
        data.setOffers(List.of(), world.registries());
        updateVillagerFlags(world, entity, data);
    }

    /** 补货并按当前等级刷新报价；重置使用次数并衰减需求。 */
    public static boolean restock(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        if (!isPath(world, entity, "villager") && !isPath(world, entity, "wandering_trader")) {
            return false;
        }
        MerchantData data = MerchantData.of(entity);
        List<TradeOffer> current = rebuildOffers(world, entity, data);
        List<TradeOffer> refreshed = new ArrayList<>(current.size());
        for (TradeOffer offer : current) {
            refreshed.add(offer.restocked());
        }
        data.setOffers(refreshed, world.registries());
        data.setFatigueTicks(0);
        data.setNextRestockTick(world.currentTick() + RESTOCK_INTERVAL_TICKS);
        updateVillagerFlags(world, entity, data);
        return true;
    }

    /** 生成/刷新报价并返回当前列表。 */
    public static List<TradeOffer> offersFor(World world, Entity entity) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(entity, "entity");
        if (!isPath(world, entity, "villager") && !isPath(world, entity, "wandering_trader")) {
            return List.of();
        }
        MerchantData data = MerchantData.of(entity);
        List<TradeOffer> current = data.offers(world.registries());
        if (current.isEmpty()) {
            refreshOffers(world, entity, data);
            current = data.offers(world.registries());
        }
        return current;
    }

    public static Optional<Entity> breed(World world, Entity first, Entity second) {
        Objects.requireNonNull(world, "world");
        if (first == null || second == null || !isPath(world, first, "villager")
                || !isPath(world, second, "villager")) {
            return Optional.empty();
        }
        return AnimalBreeding.breed(world, first, second, AnimalBreeding.DEFAULT_GROWTH_TICKS);
    }

    /** 在世界中按给定坐标生成流浪商人并赋予确定性报价。 */
    public static Optional<Entity> spawnWanderingTrader(World world, Vec3 position) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        EntityType type = world.registries().registry(Registries.ENTITY_TYPE)
                .get(id("wandering_trader")).orElse(null);
        if (type == null) {
            return Optional.empty();
        }
        return world.spawnEntity(type, position);
    }

    private static void registerEntityFactories(ModContext context) {
        ResourceLocation fangs = id("evoker_fangs");
        if (context.registries().registry(Registries.ENTITY_TYPE).contains(fangs)) {
            context.registries().register(EntityFactory.REGISTRY_TYPE, fangs,
                    (entityId, type, position) -> new EvokerFangsEntity(entityId, type, position));
        }
    }

    private static void registerSpawnRules(ModContext context) {
        NaturalSpawner spawner = new NaturalSpawner(context.events());
        spawner.setGroupCap(SpawnGroup.CREATURE, 12);
        spawner.setInitialDelayTicks(240);
        spawner.setIntervalTicks(20);
        spawner.setAttemptsPerChunk(1);
        spawner.setInitialAttemptsPerChunk(2);
        spawner.setSpawnChance(1.0);
        spawner.addRule(SpawnRule.builder(id("villager")).group(SpawnGroup.CREATURE)
                .dimension(id("starter")).weight(3).groupSize(2, 4).light(9, 15)
                .medium(SpawnRule.Medium.LAND).build());
    }

    private static void configure(World world, Entity entity, boolean fresh) {
        String path = pathOf(world, entity);
        if (path == null) {
            return;
        }
        if (path.equals("villager")) {
            configureVillager(world, entity, fresh);
        } else if (path.equals("wandering_trader")) {
            configureTrader(world, entity, fresh);
        } else if (RAIDER_TYPES.contains(path)) {
            configureRaider(world, entity, path);
        }
    }

    private static void configureVillager(World world, Entity entity, boolean fresh) {
        MerchantData data = MerchantData.of(entity);
        if (fresh && entity.data(KEY_VILLAGER_INITIALIZED).isEmpty()) {
            entity.putBoolean(KEY_VILLAGER_INITIALIZED, true);
            data.setProfession(PROFESSION_NONE);
            data.setLevel(MerchantData.MIN_LEVEL);
            data.setXp(0);
            data.setReputation(0);
            data.setFatigueTicks(0);
            data.setWorkstation(null);
            data.setOffers(List.of(), world.registries());
            data.setNextRestockTick(world.currentTick() + RESTOCK_INTERVAL_TICKS);
            entity.putBoolean(AnimalBreeding.KEY_BABY, false);
            entity.putInt(AnimalBreeding.KEY_GROWTH_TICKS, 0);
            entity.putLong(AnimalBreeding.KEY_BREED_COOLDOWN, 0L);
        } else if (entity.data(KEY_VILLAGER_INITIALIZED).isEmpty()) {
            entity.putBoolean(KEY_VILLAGER_INITIALIZED, true);
            if (data.profession() == null) {
                data.setProfession(PROFESSION_NONE);
            }
            if (data.level() < MerchantData.MIN_LEVEL) {
                data.setLevel(MerchantData.MIN_LEVEL);
            }
            if (data.nextRestockTick() <= 0L) {
                data.setNextRestockTick(world.currentTick() + RESTOCK_INTERVAL_TICKS);
            }
        }
        if (!entity.goals().isEmpty()) {
            entity.goals().clear(new AiContext(world, entity, world.currentTick()));
        }
        entity.goals()
                .add(new LookAtGoal(0, 8.0, candidate -> candidate.id() != entity.id()))
                .add(new VillagerRoutineGoal(1, Math.max(0.12, entity.type().settings().movementSpeed())))
                .add(new FleeGoal(2, Math.max(0.2, entity.type().settings().movementSpeed() * 1.6),
                        8.0, 80, context -> isVillagerThreatened(context)));
        entity.setVisualFlag(FLAG_VILLAGER, true);
        if (!AnimalBreeding.isBaby(entity) && data.workstation().isEmpty()
                && data.profession() != null && PROFESSIONS.contains(data.profession().path())) {
            // 已恢复职业但工作站点数据缺失：保持职业并等待重新绑定。
        }
        if (!AnimalBreeding.isBaby(entity)) {
            claimNearbyWorkstation(world, entity, data);
        }
        if (data.profession() != null && PROFESSIONS.contains(data.profession().path())) {
            refreshOffers(world, entity, data);
        }
        updateVillagerFlags(world, entity, data);
    }

    private static void configureTrader(World world, Entity entity, boolean fresh) {
        MerchantData data = MerchantData.of(entity);
        if (fresh && entity.data(KEY_TRADER_INITIALIZED).isEmpty()) {
            entity.putBoolean(KEY_TRADER_INITIALIZED, true);
            data.setProfession(PROFESSION_WANDERING);
            data.setLevel(MerchantData.MIN_LEVEL);
            data.setXp(0);
            data.setReputation(0);
            data.setFatigueTicks(0);
            data.setWorkstation(null);
            data.setOffers(List.of(), world.registries());
            data.setNextRestockTick(world.currentTick() + RESTOCK_INTERVAL_TICKS);
            entity.putLong(KEY_TRADER_AGE, 0L);
            entity.putBoolean(AnimalBreeding.KEY_BABY, false);
            entity.putInt(AnimalBreeding.KEY_GROWTH_TICKS, 0);
        } else if (entity.data(KEY_TRADER_INITIALIZED).isEmpty()) {
            entity.putBoolean(KEY_TRADER_INITIALIZED, true);
            if (data.profession() == null) {
                data.setProfession(PROFESSION_WANDERING);
            }
            if (data.level() < MerchantData.MIN_LEVEL) {
                data.setLevel(MerchantData.MIN_LEVEL);
            }
            if (data.nextRestockTick() <= 0L) {
                data.setNextRestockTick(world.currentTick() + RESTOCK_INTERVAL_TICKS);
            }
        }
        if (!entity.goals().isEmpty()) {
            entity.goals().clear(new AiContext(world, entity, world.currentTick()));
        }
        double speed = Math.max(0.12, entity.type().settings().movementSpeed());
        entity.goals()
                .add(new LookAtGoal(0, 12.0, candidate -> candidate.id() != entity.id()))
                .add(new WanderGoal(2, speed, 8.0, 70, WanderGoal.Medium.LAND))
                .add(new FleeGoal(3, speed * 1.5, 6.0, 80,
                        context -> context.entity().getLong(KEY_PANIC_UNTIL, 0L) > context.currentTick()));
        entity.setVisualFlag(FLAG_TRADER, true);
        if (data.offers(world.registries()).isEmpty()) {
            refreshOffers(world, entity, data);
        }
    }

    private static void configureRaider(World world, Entity entity, String path) {
        double speed = entity.type().settings().movementSpeed();
        double attack = entity.type().settings().attackDamage();
        if (!entity.goals().isEmpty()) {
            entity.goals().clear(new AiContext(world, entity, world.currentTick()));
        }
        entity.goals()
                .add(new LookAtGoal(0, 16.0, candidate -> candidate.id() != entity.id()))
                .add(new TargetGoal(1, 24.0,
                        candidate -> validRaiderTarget(world, entity, candidate)));
        switch (path) {
            case "pillager" -> {
                EntityType arrowType = world.registries().registry(Registries.ENTITY_TYPE)
                        .get(id("arrow")).orElse(null);
                if (arrowType != null) {
                    entity.goals().add(new RangedAttackGoal(
                            2, 3.0, 16.0, speed * 0.65, 40,
                            attacker -> true,
                            (fireWorld, attacker, target) ->
                                    fireArrow(fireWorld, attacker, target, arrowType, 3.5)));
                }
                entity.goals().add(new MeleeAttackGoal(3, speed, 2.5, 16.0, 20,
                        (attacker, target) ->
                                attacker.position().distanceTo(target.position()) <= 3.5,
                        (attackWorld, attacker, target) -> melee(attackWorld, attacker, target, 2.5)));
            }
            case "vindicator" -> entity.goals().add(new MeleeAttackGoal(
                    2, speed, 2.5, 24.0, 20,
                    (attacker, target) -> true,
                    (attackWorld, attacker, target) ->
                            melee(attackWorld, attacker, target, Math.max(4.0, attack))));
            case "ravager" -> entity.goals().add(new MeleeAttackGoal(
                    2, speed, 3.0, 24.0, 25,
                    (attacker, target) -> true,
                    (attackWorld, attacker, target) ->
                            melee(attackWorld, attacker, target, Math.max(6.0, attack), 0.55)));
            case "evoker" -> entity.goals().add(new EvokerCastGoal(2, speed));
            case "witch" -> entity.goals().add(new WitchBrewGoal(2, speed));
            default -> {
            }
        }
    }

    private static void tickWorld(World world) {
        long tick = world.currentTick();
        for (Entity entity : new ArrayList<>(world.entities())) {
            if (entity == null || !entity.isAlive()) {
                continue;
            }
            if (entity.data(KEY_VILLAGER_INITIALIZED).isPresent()) {
                tickVillager(world, entity, tick);
            } else if (entity.data(KEY_TRADER_INITIALIZED).isPresent()) {
                tickTrader(world, entity, tick);
            }
        }
        if (tick > 0L && tick % WANDERING_TRADER_SPAWN_INTERVAL_TICKS == 0L) {
            tickWanderingTraderSpawn(world, tick);
        }
        if (tick > 0L && tick % BREEDING_INTERVAL_TICKS == 0L) {
            tickBreeding(world, tick);
        }
    }

    private static void tickVillager(World world, Entity entity, long tick) {
        MerchantData data = MerchantData.of(entity);
        if (AnimalBreeding.isBaby(entity)) {
            entity.setVisualFlag(FLAG_PANIC, false);
            entity.setVisualFlag(FLAG_SLEEPING, false);
            entity.setVisualFlag(FLAG_RAID, false);
            return;
        }
        long panicUntil = entity.getLong(KEY_PANIC_UNTIL, 0L);
        if (panicUntil > tick) {
            entity.setVisualFlag(FLAG_PANIC, true);
        } else if (panicUntil != 0L) {
            entity.putLong(KEY_PANIC_UNTIL, 0L);
            entity.setVisualFlag(FLAG_PANIC, false);
        }
        if (data.fatigueTicks() > 0) {
            data.setFatigueTicks(data.fatigueTicks() - 1);
        }
        if (tick % 20L == Math.floorMod(entity.id(), 20L)) {
            validateOrClaimWorkstation(world, entity, data);
            boolean night = world.timeOfDay() >= 13_000L && world.timeOfDay() < 23_000L;
            entity.setVisualFlag(FLAG_SLEEPING, night);
            boolean alert = raidNear(world, entity);
            entity.setVisualFlag(FLAG_RAID, alert);
            if (alert) {
                entity.putLong(KEY_PANIC_UNTIL, tick + 60L);
                entity.setVisualFlag(FLAG_PANIC, true);
            }
            if (data.nextRestockTick() > 0L && tick >= data.nextRestockTick()
                    && data.fatigueTicks() == 0 && data.profession() != null
                    && PROFESSIONS.contains(data.profession().path())) {
                restock(world, entity);
            }
            if (data.profession() != null && PROFESSIONS.contains(data.profession().path())
                    && data.offers(world.registries()).isEmpty()) {
                refreshOffers(world, entity, data);
            }
        }
        updateVillagerFlags(world, entity, data);
    }

    private static void tickTrader(World world, Entity entity, long tick) {
        MerchantData data = MerchantData.of(entity);
        long age = Math.max(0L, entity.getLong(KEY_TRADER_AGE, 0L)) + 1L;
        entity.putLong(KEY_TRADER_AGE, age);
        if (age > WANDERING_TRADER_LIFETIME_TICKS) {
            world.removeEntity(entity.id());
            return;
        }
        long panicUntil = entity.getLong(KEY_PANIC_UNTIL, 0L);
        if (panicUntil > tick) {
            entity.setVisualFlag(FLAG_PANIC, true);
        } else if (panicUntil != 0L) {
            entity.putLong(KEY_PANIC_UNTIL, 0L);
            entity.setVisualFlag(FLAG_PANIC, false);
        }
        if (data.fatigueTicks() > 0) {
            data.setFatigueTicks(data.fatigueTicks() - 1);
        }
        if (tick % 20L == Math.floorMod(entity.id(), 20L)) {
            if (data.offers(world.registries()).isEmpty()) {
                refreshOffers(world, entity, data);
            }
            if (data.nextRestockTick() <= 0L) {
                data.setNextRestockTick(tick + RESTOCK_INTERVAL_TICKS);
            } else if (tick >= data.nextRestockTick() && data.fatigueTicks() == 0) {
                restock(world, entity);
            }
        }
        entity.setVisualFlag(FLAG_TRADER_AGE, true);
    }

    private static void validateOrClaimWorkstation(
            World world, Entity entity, MerchantData data) {
        Optional<BlockPos> claimed = data.workstation();
        if (claimed.isPresent()) {
            BlockPos position = claimed.get();
            Optional<ResourceLocation> profession = professionForWorkstation(world, position);
            ResourceLocation current = data.profession();
            boolean matched = profession.isPresent() && current != null
                    && profession.get().path().equals(current.path());
            if (!matched) {
                releaseWorkstation(world, entity);
            } else if (data.offers(world.registries()).isEmpty()) {
                refreshOffers(world, entity, data);
            }
            return;
        }
        claimNearbyWorkstation(world, entity, data);
    }

    private static boolean claimNearbyWorkstation(World world, Entity entity, MerchantData data) {
        ResourceLocation profession = data.profession();
        if (profession == null) {
            profession = PROFESSION_NONE;
        }
        String requiredPath = WORKSTATION_PROFESSIONS.get(
                profession.equals(PROFESSION_NONE) ? "" : profession.path());
        if (requiredPath == null && !PROFESSION_NONE.equals(profession)) {
            requiredPath = null;
        }
        Vec3 origin = entity.position();
        int baseX = (int) Math.floor(origin.x());
        int baseY = (int) Math.floor(origin.y());
        int baseZ = (int) Math.floor(origin.z());
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dz = -WORKSTATION_SCAN_RADIUS; dz <= WORKSTATION_SCAN_RADIUS; dz++) {
            for (int dx = -WORKSTATION_SCAN_RADIUS; dx <= WORKSTATION_SCAN_RADIUS; dx++) {
                for (int dy = -WORKSTATION_SCAN_Y; dy <= WORKSTATION_SCAN_Y; dy++) {
                    int x = baseX + dx;
                    int y = baseY + dy;
                    int z = baseZ + dz;
                    if (!world.containsY(y)) {
                        continue;
                    }
                    var state = world.getLoadedBlockStateOrNull(x, y, z);
                    if (state == null) {
                        continue;
                    }
                    Registry<dev.modvoxel.api.content.Block> blocks =
                            world.registries().registry(Registries.BLOCK);
                    String blockPath = blocks.keyOf(state.block())
                            .map(key -> key.location().path()).orElse("");
                    String candidateProfession = WORKSTATION_PROFESSIONS.get(blockPath);
                    if (candidateProfession == null) {
                        continue;
                    }
                    if (requiredPath != null && !requiredPath.equals(blockPath)) {
                        continue;
                    }
                    BlockPos candidate = new BlockPos(x, y, z);
                    if (isWorkstationClaimed(world, entity, candidate)) {
                        continue;
                    }
                    double distance = origin.distanceTo(
                            new Vec3(x + 0.5, y + 0.5, z + 0.5));
                    if (distance < bestDistance
                            || (Math.abs(distance - bestDistance) < 1.0e-9 && best != null
                            && comparePositions(candidate, best) < 0)) {
                        bestDistance = distance;
                        best = candidate;
                    }
                }
            }
        }
        if (best == null) {
            return false;
        }
        return assignWorkstation(world, entity, best);
    }

    private static int comparePositions(BlockPos left, BlockPos right) {
        int byY = Integer.compare(left.y(), right.y());
        if (byY != 0) {
            return byY;
        }
        int byX = Integer.compare(left.x(), right.x());
        return byX != 0 ? byX : Integer.compare(left.z(), right.z());
    }

    private static boolean isWorkstationClaimed(World world, Entity claimant, BlockPos position) {
        for (Entity other : world.entities()) {
            if (other == null || other.id() == claimant.id() || !isPath(world, other, "villager")) {
                continue;
            }
            Optional<BlockPos> claimed = MerchantData.of(other).workstation();
            if (claimed.isPresent() && claimed.get().equals(position)) {
                return true;
            }
        }
        return false;
    }

    private static void updateVillagerFlags(World world, Entity entity, MerchantData data) {
        ResourceLocation profession = data.profession();
        for (ResourceLocation flag : entity.visualFlags()) {
            if (flag.path().startsWith("profession_")
                    && (profession == null
                    || !flag.path().equals("profession_" + profession.path()))) {
                entity.setVisualFlag(flag, false);
            }
            if (flag.path().startsWith("level_")
                    && !flag.path().equals("level_" + data.level())) {
                entity.setVisualFlag(flag, false);
            }
        }
        if (profession != null) {
            entity.setVisualFlag(id("profession_" + profession.path()), true);
        }
        entity.setVisualFlag(id("level_" + data.level()), true);
    }

    private static void refreshOffers(World world, Entity entity, MerchantData data) {
        List<TradeOffer> offers = rebuildOffers(world, entity, data);
        data.setOffers(offers, world.registries());
    }

    private static List<TradeOffer> rebuildOffers(World world, Entity entity, MerchantData data) {
        ResourceLocation profession = data.profession();
        if (profession == null || profession.equals(PROFESSION_NONE)) {
            return List.of();
        }
        List<TradeOffer> existing = data.offers(world.registries());
        // 已删除旧报价时重新计算；保持确定性顺序以便存档往返。
        if (profession.equals(PROFESSION_WANDERING)) {
            if (!existing.isEmpty()) {
                return existing;
            }
            return buildWanderingOffers(world, entity);
        }
        List<OfferTemplate> templates = TEMPLATES.get(profession.path());
        if (templates == null) {
            return existing;
        }
        int level = data.level();
        List<TradeOffer> result = new ArrayList<>();
        for (OfferTemplate template : templates) {
            if (template.minLevel() > level) {
                continue;
            }
            TradeOffer generated = materialize(world, template);
            if (generated == null) {
                continue;
            }
            TradeOffer preserved = findMatching(existing, generated);
            result.add(preserved != null ? preserved : generated);
        }
        if (result.isEmpty()) {
            return existing;
        }
        return List.copyOf(result);
    }

    private static TradeOffer findMatching(List<TradeOffer> existing, TradeOffer generated) {
        for (TradeOffer offer : existing) {
            if (offer.inputA().matches(generated.inputA())
                    && offer.inputA().count() == generated.inputA().count()
                    && offer.inputB().matches(generated.inputB())
                    && offer.inputB().count() == generated.inputB().count()
                    && offer.output().matches(generated.output())
                    && offer.output().count() == generated.output().count()
                    && offer.maxUses() == generated.maxUses()) {
                return offer;
            }
        }
        return null;
    }

    private static TradeOffer materialize(World world, OfferTemplate template) {
        Item inputA = item(world, template.inputA());
        Item output = item(world, template.output());
        if (inputA == null || output == null) {
            return null;
        }
        ItemStack inputB = ItemStack.EMPTY;
        if (template.inputB() != null && !template.inputB().isEmpty()) {
            Item itemB = item(world, template.inputB());
            if (itemB == null) {
                return null;
            }
            inputB = ItemStack.of(itemB, template.countB());
        }
        return new TradeOffer(
                ItemStack.of(inputA, template.countA()), inputB,
                ItemStack.of(output, template.countOut()),
                template.maxUses(), 0, template.xp(), template.multiplier(), 0);
    }

    private static List<TradeOffer> buildWanderingOffers(World world, Entity entity) {
        long seed = world.seed() ^ ((long) entity.id() * 0x9E3779B97F4A7C15L);
        DeterministicRandom random = new DeterministicRandom(seed ^ 0x51A7E5L);
        List<String> buyPool = List.of(
                "wheat", "potato", "carrot", "beetroot", "melon_slice", "egg", "paper", "book",
                "feather", "flint", "leather", "rabbit_hide", "honey_bottle");
        List<String> sellPool = List.of(
                "wheat_seeds", "pumpkin_seeds", "melon_seeds", "carrot", "potato",
                "bread", "apple", "pumpkin_pie", "cookie", "milk_bucket", "golden_carrot",
                "glass_bottle", "paper", "book");
        List<TradeOffer> offers = new ArrayList<>();
        List<String> used = new ArrayList<>();
        int attempts = 0;
        while (offers.size() < 5 && attempts++ < 64) {
            String inputPath = buyPool.get(random.nextInt(buyPool.size()));
            String outputPath = sellPool.get(random.nextInt(sellPool.size()));
            String key = inputPath + ">" + outputPath;
            if (used.contains(key)) {
                continue;
            }
            used.add(key);
            Item input = item(world, inputPath);
            Item output = item(world, outputPath);
            if (input == null || output == null) {
                continue;
            }
            int countIn = 4 + random.nextInt(7);
            int countOut = 1 + random.nextInt(3);
            offers.add(new TradeOffer(
                    ItemStack.of(input, countIn), ItemStack.EMPTY, ItemStack.of(output, countOut),
                    12, 0, 2, 0.05, 0));
        }
        // 补充稳定的绿宝石交易，使流浪商人始终具备可用报价。
        Item emerald = item(world, "emerald");
        Item fallbackOut = item(world, "bread");
        if (emerald != null && fallbackOut != null && offers.size() < 6) {
            offers.add(new TradeOffer(
                    ItemStack.of(emerald, 1), ItemStack.EMPTY, ItemStack.of(fallbackOut, 4),
                    12, 0, 2, 0.05, 0));
        }
        return List.copyOf(offers);
    }

    private static Item item(World world, String path) {
        ResourceLocation location = ContentIds.locateItem(world.registries(), path);
        if (location == null) {
            return null;
        }
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        return items.get(location).orElse(null);
    }

    private static void tickWanderingTraderSpawn(World world, long tick) {
        for (Entity entity : world.entities()) {
            if (isPath(world, entity, "wandering_trader") && entity.isAlive()) {
                return;
            }
        }
        for (var chunk : world.loadedChunks()) {
            int x = (chunk.chunkX() << 4) + 8;
            int z = (chunk.chunkZ() << 4) + 8;
            for (int y = world.maxYExclusive() - 2; y > world.minY(); y--) {
                var below = world.getLoadedBlockStateOrNull(x, y, z);
                var feet = world.getLoadedBlockStateOrNull(x, y + 1, z);
                var head = world.getLoadedBlockStateOrNull(x, y + 2, z);
                if (below != null && below.block().settings().solid()
                        && feet != null && !feet.block().settings().solid()
                        && head != null && !head.block().settings().solid()) {
                    spawnWanderingTrader(world, new Vec3(x + 0.5, y + 1.0, z + 0.5));
                    return;
                }
            }
        }
    }

    private static void tickBreeding(World world, long tick) {
        if (!world.raids().activeRaids().isEmpty()) {
            return;
        }
        long time = world.timeOfDay();
        if (time >= 13_000L && time < 23_000L) {
            return;
        }
        List<Entity> villagers = new ArrayList<>();
        for (Entity entity : world.entities()) {
            if (entity != null && entity.isAlive() && isPath(world, entity, "villager")
                    && !AnimalBreeding.isBaby(entity)) {
                villagers.add(entity);
            }
        }
        if (villagers.size() < 2) {
            return;
        }
        for (int first = 0; first < villagers.size(); first++) {
            for (int second = first + 1; second < villagers.size(); second++) {
                Entity a = villagers.get(first);
                Entity b = villagers.get(second);
                if (a.position().distanceTo(b.position()) <= 4.0
                        && a.getLong(AnimalBreeding.KEY_BREED_COOLDOWN, 0L) <= tick
                        && b.getLong(AnimalBreeding.KEY_BREED_COOLDOWN, 0L) <= tick) {
                    AnimalBreeding.breed(world, a, b, AnimalBreeding.DEFAULT_GROWTH_TICKS);
                    return;
                }
            }
        }
    }

    private static boolean isVillagerThreatened(AiContext context) {
        Entity entity = context.entity();
        if (entity.getLong(KEY_PANIC_UNTIL, 0L) > context.currentTick()) {
            return true;
        }
        return entity.hasVisualFlag(FLAG_RAID);
    }

    private static boolean raidNear(World world, Entity entity) {
        for (var raid : world.raids().activeRaids()) {
            Vec3 center = new Vec3(raid.center().x() + 0.5, raid.center().y(),
                    raid.center().z() + 0.5);
            if (entity.position().distanceTo(center) <= raid.radius()) {
                return true;
            }
        }
        Vec3 position = entity.position();
        for (Entity candidate : world.entities()) {
            if (candidate == null || candidate.id() == entity.id() || !candidate.isAlive()) {
                continue;
            }
            String path = pathOf(world, candidate);
            if (path != null && RAIDER_TYPES.contains(path)
                    && candidate.position().distanceTo(position) <= 16.0) {
                return true;
            }
        }
        return false;
    }

    private static void onDamage(EntityDamageEvent event) {
        World world = event.world();
        Entity entity = event.entity();
        String path = pathOf(world, entity);
        if (path == null || !VILLAGER_TYPES.contains(path)) {
            return;
        }
        entity.putLong(KEY_PANIC_UNTIL, world.currentTick() + 120L);
        entity.setVisualFlag(FLAG_PANIC, true);
        if (path.equals("villager")) {
            MerchantData data = MerchantData.of(entity);
            data.addReputation(-2);
        }
    }

    private static void addDrops(EntityDeathEvent event) {
        World world = event.world();
        Entity entity = event.entity();
        String path = pathOf(world, entity);
        if (path == null || !RAIDER_TYPES.contains(path)) {
            return;
        }
        DeterministicRandom random = new DeterministicRandom(DeterministicRandom.mix(
                world.seed() ^ ((long) entity.id() * DEATH_SEED_MIX) ^ world.currentTick()));
        switch (path) {
            case "pillager" -> {
                addDrop(event, world, "arrow", 0, 2, random);
                addDrop(event, world, "emerald", 0, 1, random);
            }
            case "vindicator" -> addDrop(event, world, "emerald", 0, 1, random);
            case "evoker" -> addDrop(event, world, "emerald", 1, 1, random);
            case "witch" -> {
                addDrop(event, world, "glowstone_dust", 0, 2, random);
                addDrop(event, world, "redstone", 0, 2, random);
            }
            case "ravager" -> addDrop(event, world, "saddle", 1, 1, random);
            default -> {
            }
        }
    }

    private static void addDrop(
            EntityDeathEvent event, World world, String itemPath,
            int minimum, int maximum, DeterministicRandom random) {
        Item item = item(world, itemPath);
        if (item == null) {
            return;
        }
        int count = minimum + random.nextInt(maximum - minimum + 1);
        if (count > 0) {
            event.addDrop(ItemStack.of(item, Math.min(count, item.maxStackSize())));
        }
    }

    private static void configureRaid(RaidCreateEvent event) {
        int level = Math.max(1, Math.min(5, event.badOmenLevel()));
        int totalWaves = Math.min(7, 2 + level);
        RaidBuilder builder = event.builder();
        builder.radius(48.0).addDefenderType(id("villager"));
        for (int wave = 0; wave < totalWaves; wave++) {
            List<ResourceLocation> raiders = new ArrayList<>();
            int pillagers = 1 + Math.min(3, level - 1) + (wave % 2);
            for (int index = 0; index < pillagers; index++) {
                raiders.add(id("pillager"));
            }
            if (wave >= 1 || level >= 2) {
                int vindicators = Math.min(3, 1 + (wave / 2));
                for (int index = 0; index < vindicators; index++) {
                    raiders.add(id("vindicator"));
                }
            }
            if (wave >= 2 || (level >= 3 && wave == totalWaves - 1)) {
                raiders.add(id("evoker"));
            }
            if (wave % 2 == 1 || level >= 4) {
                raiders.add(id("witch"));
            }
            if (wave == totalWaves - 1 && level >= 2) {
                raiders.add(id("ravager"));
                if (level >= 5) {
                    raiders.add(id("ravager"));
                }
            }
            builder.addWave(raiders);
        }
    }

    // ---------------------------------------------------------------- 灾厄村民战斗辅助

    private static boolean validRaiderTarget(World world, Entity owner, Entity candidate) {
        if (candidate == null || candidate.id() == owner.id() || !candidate.isAlive()
                || candidate instanceof ItemEntity || candidate instanceof Projectile) {
            return false;
        }
        String path = pathOf(world, candidate);
        if ("villager".equals(path) || "wandering_trader".equals(path) || "iron_golem".equals(path)) {
            return true;
        }
        return candidate.type().settings().category() == EntityCategory.PASSIVE
                && !"bat".equals(path);
    }

    private static void melee(World world, Entity attacker, Entity target, double damage) {
        melee(world, attacker, target, damage, 0.35);
    }

    private static void melee(
            World world, Entity attacker, Entity target, double damage, double knockback) {
        Vec3 from = attacker.position();
        Vec3 to = target.position();
        double dx = to.x() - from.x();
        double dz = to.z() - from.z();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        Vec3 impulse = horizontal > 1.0e-6
                ? new Vec3(dx / horizontal * knockback, 0.15, dz / horizontal * knockback)
                : new Vec3(0.0, 0.15, 0.0);
        Combat.damage(world, target,
                DamageSource.fromEntity(DamageKind.MELEE, attacker.id()), damage, impulse);
    }

    private static void fireArrow(
            World world, Entity attacker, Entity target, EntityType arrowType, double damage) {
        Vec3 from = attacker.position().add(
                0.0, attacker.type().settings().height() * 0.75, 0.0);
        Vec3 to = target.position().add(
                0.0, target.type().settings().height() * 0.5, 0.0);
        Vec3 delta = to.subtract(from);
        double horizontal = Math.sqrt(delta.x() * delta.x() + delta.z() * delta.z());
        if (horizontal < 1.0e-6) {
            return;
        }
        double speed = 0.85;
        int ticks = Math.max(1, (int) Math.ceil(horizontal / speed));
        double drag = ARROW_PROPERTIES.drag();
        double displacement = drag * (1.0 - Math.pow(drag, ticks)) / (1.0 - drag);
        double gravityFactor = (ticks - displacement) / (1.0 - drag);
        Vec3 velocity = new Vec3(
                delta.x() / displacement,
                (delta.y() + ARROW_PROPERTIES.gravity() * gravityFactor) / displacement,
                delta.z() / displacement);
        Projectiles.spawn(world, arrowType, from, velocity, ARROW_PROPERTIES, attacker.id(),
                (impactWorld, projectile, hit) -> {
                    Entity victim = hit.hitEntity().orElse(null);
                    if (victim != null && victim.isAlive()) {
                        Combat.damage(impactWorld, victim,
                                DamageSource.projectile(projectile.ownerId(), projectile.id()), damage);
                    }
                });
    }

    // ---------------------------------------------------------------- 目标与实体子类

    private static final class VillagerRoutineGoal implements Goal {
        private final int priority;
        private final double speed;
        private Vec3 anchor;
        private Vec3 wanderTarget;
        private long nextWanderTick;

        private VillagerRoutineGoal(int priority, double speed) {
            this.priority = priority;
            this.speed = speed;
        }

        @Override
        public int priority() {
            return priority;
        }

        @Override
        public boolean canStart(AiContext context) {
            return context.entity().isAlive();
        }

        @Override
        public void start(AiContext context) {
            anchor = context.entity().position();
            wanderTarget = null;
            nextWanderTick = 0L;
        }

        @Override
        public boolean shouldContinue(AiContext context) {
            return context.entity().isAlive();
        }

        @Override
        public void tick(AiContext context) {
            Entity entity = context.entity();
            World world = context.world();
            if (entity.hasVisualFlag(FLAG_SLEEPING) || entity.hasVisualFlag(FLAG_RAID)) {
                AiMovement.stop(world, entity);
                return;
            }
            MerchantData data = MerchantData.of(entity);
            Optional<BlockPos> station = data.workstation();
            if (station.isPresent()) {
                BlockPos target = station.get();
                Vec3 point = new Vec3(target.x() + 0.5, target.y() + 1.0, target.z() + 0.5);
                if (entity.position().distanceTo(point) > 2.0) {
                    AiMovement.travelToward(world, entity, point, speed);
                } else {
                    AiMovement.stop(world, entity);
                }
                return;
            }
            if (anchor == null) {
                anchor = entity.position();
            }
            long tick = context.currentTick();
            if (wanderTarget == null || tick >= nextWanderTick
                    || entity.position().distanceTo(wanderTarget) < 0.5) {
                long mixed = DeterministicRandom.mix(
                        world.seed() ^ ((long) entity.id() * 0x9E3779B97F4A7C15L)
                                ^ (tick * 0xBF58476D1CE4E5B9L));
                double angle = ((mixed >>> 11) & 0xFFFFL) / 65536.0 * Math.PI * 2.0;
                double distance = 2.0 + ((mixed >>> 35) & 0xFFL) / 255.0 * 4.0;
                wanderTarget = new Vec3(
                        anchor.x() + Math.cos(angle) * distance,
                        anchor.y(),
                        anchor.z() + Math.sin(angle) * distance);
                nextWanderTick = tick + 80L;
            }
            AiMovement.travelToward(world, entity, wanderTarget, speed);
        }

        @Override
        public void stop(AiContext context) {
            wanderTarget = null;
            AiMovement.stop(context.world(), context.entity());
        }
    }

    private static final class EvokerCastGoal implements Goal {
        private final int priority;
        private final double speed;
        private int cooldown;

        private EvokerCastGoal(int priority, double speed) {
            this.priority = priority;
            this.speed = speed;
        }

        @Override
        public int priority() {
            return priority;
        }

        @Override
        public boolean canStart(AiContext context) {
            Entity target = context.targetOrNull();
            return target != null && context.entity().position().distanceTo(target.position()) <= 16.0;
        }

        @Override
        public boolean shouldContinue(AiContext context) {
            Entity target = context.targetOrNull();
            return target != null && context.entity().position().distanceTo(target.position()) <= 20.0;
        }

        @Override
        public void tick(AiContext context) {
            Entity entity = context.entity();
            Entity target = context.targetOrNull();
            if (target == null) {
                return;
            }
            World world = context.world();
            cooldown = Math.max(0, cooldown - 1);
            double distance = entity.position().distanceTo(target.position());
            if (distance > 8.0) {
                AiMovement.travelToward(world, entity, target.position(), speed);
            } else {
                AiMovement.stop(world, entity);
            }
            if (cooldown <= 0 && distance <= 16.0) {
                EntityType fangsType = world.registries().registry(Registries.ENTITY_TYPE)
                        .get(id("evoker_fangs")).orElse(null);
                if (fangsType != null) {
                    world.spawnEntity(fangsType, target.position()).ifPresent(fangs -> {
                        fangs.putInt(KEY_FANGS_OWNER, entity.id());
                        fangs.putDouble(KEY_FANGS_DAMAGE, 6.0);
                    });
                }
                cooldown = 60;
            }
        }
    }

    private static final class WitchBrewGoal implements Goal {
        private final int priority;
        private final double speed;
        private int cooldown;

        private WitchBrewGoal(int priority, double speed) {
            this.priority = priority;
            this.speed = speed;
        }

        @Override
        public int priority() {
            return priority;
        }

        @Override
        public boolean canStart(AiContext context) {
            Entity target = context.targetOrNull();
            return target != null && context.entity().position().distanceTo(target.position()) <= 10.0;
        }

        @Override
        public boolean shouldContinue(AiContext context) {
            Entity target = context.targetOrNull();
            return target != null && context.entity().position().distanceTo(target.position()) <= 12.0;
        }

        @Override
        public void tick(AiContext context) {
            Entity entity = context.entity();
            Entity target = context.targetOrNull();
            if (target == null) {
                return;
            }
            World world = context.world();
            cooldown = Math.max(0, cooldown - 1);
            double distance = entity.position().distanceTo(target.position());
            if (distance > 7.0) {
                AiMovement.travelToward(world, entity, target.position(), speed);
            } else {
                AiMovement.stop(world, entity);
            }
            if (cooldown <= 0) {
                long tick = context.currentTick();
                if (entity.health() < entity.maxHealth() * 0.5) {
                    PotionRuntime.applyId(world, entity, id("instant_health"), 1, 0);
                } else if ((tick / 20L) % 3L == 0L) {
                    PotionRuntime.applyId(world, target, id("poison"), 200, 0);
                } else {
                    Combat.damage(world, target, DamageSource.of(DamageKind.MAGIC), 4.0);
                }
                cooldown = 60;
            }
        }
    }

    private static final class EvokerFangsEntity extends Entity {
        private EvokerFangsEntity(int id, EntityType type, Vec3 position) {
            super(id, type, position);
            putInt(KEY_FANGS_AGE, 0);
        }

        @Override
        protected boolean ticksSurvival() {
            return false;
        }

        @Override
        protected void tickBehavior(World world, long currentTick) {
            int age = getInt(KEY_FANGS_AGE, 0) + 1;
            putInt(KEY_FANGS_AGE, age);
            if (age == 1) {
                setVisualFlag(ResourceLocation.of(NS, "evoker_fangs_active"), true);
            }
            if (age == 20) {
                int ownerId = getInt(KEY_FANGS_OWNER, -1);
                double damage = getDouble(KEY_FANGS_DAMAGE, 6.0);
                Aabb area = Aabb.ofEntity(position(), 1.5, 1.25);
                for (Entity candidate : new ArrayList<>(world.entities())) {
                    if (candidate == null || candidate.id() == id() || candidate.id() == ownerId
                            || !candidate.isAlive()) {
                        continue;
                    }
                    if (intersects(area, candidate.boundingBox())) {
                        Combat.damage(world, candidate, DamageSource.of(DamageKind.MAGIC), damage);
                    }
                }
            }
            if (age >= 25) {
                world.removeEntity(id());
            }
        }

        private static boolean intersects(Aabb first, Aabb second) {
            return first.maxX() > second.minX() && first.minX() < second.maxX()
                    && first.maxY() > second.minY() && first.minY() < second.maxY()
                    && first.maxZ() > second.minZ() && first.minZ() < second.maxZ();
        }
    }

    // ---------------------------------------------------------------- 报价表

    private static Map<String, List<OfferTemplate>> buildTemplates() {
        Map<String, List<OfferTemplate>> all = new LinkedHashMap<>();
        all.put("farmer", List.of(
                t("wheat", 20, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("potato", 26, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("carrot", 22, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("beetroot", 15, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("emerald", 1, null, 0, "bread", 6, 12, 5, 0.05, 1),
                t("emerald", 3, null, 0, "pumpkin_pie", 4, 12, 10, 0.05, 2),
                t("emerald", 1, null, 0, "apple", 4, 12, 8, 0.05, 2),
                t("emerald", 1, null, 0, "golden_carrot", 2, 8, 12, 0.05, 3)));
        all.put("librarian", List.of(
                t("paper", 24, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("book", 4, null, 0, "emerald", 1, 12, 5, 0.05, 1),
                t("emerald", 1, null, 0, "book", 1, 12, 5, 0.05, 1),
                t("emerald", 5, null, 0, "bookshelf", 1, 12, 10, 0.05, 2),
                t("emerald", 2, null, 0, "glass_bottle", 4, 12, 8, 0.05, 2),
                t("emerald", 4, null, 0, "clock", 1, 8, 12, 0.05, 3),
                t("emerald", 4, null, 0, "compass", 1, 8, 12, 0.05, 3)));
        all.put("armorer", List.of(
                t("coal", 15, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("iron_ingot", 4, null, 0, "emerald", 1, 12, 5, 0.05, 1),
                t("emerald", 5, null, 0, "iron_helmet", 1, 12, 10, 0.05, 1),
                t("emerald", 7, null, 0, "iron_chestplate", 1, 12, 10, 0.05, 2),
                t("emerald", 4, null, 0, "iron_leggings", 1, 12, 10, 0.05, 2),
                t("emerald", 3, null, 0, "iron_boots", 1, 12, 10, 0.05, 2),
                t("emerald", 16, "diamond", 4, "diamond_chestplate", 1, 6, 20, 0.05, 4),
                t("emerald", 12, "diamond", 3, "diamond_helmet", 1, 6, 20, 0.05, 4)));
        all.put("butcher", List.of(
                t("chicken", 14, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("porkchop", 7, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("beef", 10, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("mutton", 7, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("emerald", 1, null, 0, "cooked_porkchop", 5, 12, 5, 0.05, 1),
                t("emerald", 1, null, 0, "cooked_chicken", 6, 12, 5, 0.05, 1),
                t("emerald", 1, null, 0, "cooked_beef", 5, 12, 5, 0.05, 2),
                t("emerald", 2, null, 0, "cooked_mutton", 6, 12, 5, 0.05, 2)));
        all.put("cartographer", List.of(
                t("paper", 24, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("emerald", 1, null, 0, "map", 1, 12, 5, 0.05, 1),
                t("emerald", 4, null, 0, "compass", 1, 12, 10, 0.05, 2),
                t("emerald", 2, null, 0, "glass_bottle", 4, 12, 8, 0.05, 2),
                t("emerald", 6, null, 0, "clock", 1, 8, 15, 0.05, 3),
                t("emerald", 8, null, 0, "shears", 1, 8, 15, 0.05, 3)));
        all.put("cleric", List.of(
                t("rotten_flesh", 32, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("gold_ingot", 3, null, 0, "emerald", 1, 12, 5, 0.05, 1),
                t("emerald", 1, null, 0, "redstone", 2, 12, 5, 0.05, 1),
                t("emerald", 1, null, 0, "lapis_lazuli", 2, 12, 5, 0.05, 2),
                t("emerald", 4, null, 0, "glowstone", 1, 8, 10, 0.05, 2),
                t("emerald", 1, null, 0, "glass_bottle", 4, 12, 8, 0.05, 2),
                t("emerald", 5, null, 0, "glowstone_dust", 3, 8, 12, 0.05, 3)));
        all.put("fisherman", List.of(
                t("string", 20, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("cod", 6, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("salmon", 6, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("tropical_fish", 4, null, 0, "emerald", 1, 12, 5, 0.05, 2),
                t("pufferfish", 4, null, 0, "emerald", 1, 12, 5, 0.05, 2),
                t("emerald", 1, null, 0, "cooked_cod", 6, 12, 5, 0.05, 1),
                t("emerald", 1, null, 0, "cooked_salmon", 6, 12, 5, 0.05, 2),
                t("emerald", 3, null, 0, "fishing_rod", 1, 8, 10, 0.05, 3)));
        all.put("fletcher", List.of(
                t("stick", 32, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("flint", 26, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("string", 14, null, 0, "emerald", 1, 12, 5, 0.05, 1),
                t("emerald", 1, null, 0, "arrow", 16, 12, 5, 0.05, 1),
                t("emerald", 1, null, 0, "feather", 4, 12, 5, 0.05, 2),
                t("emerald", 2, null, 0, "bow", 1, 8, 10, 0.05, 2),
                t("emerald", 3, null, 0, "crossbow", 1, 8, 10, 0.05, 3)));
        all.put("leatherworker", List.of(
                t("leather", 9, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("rabbit_hide", 4, null, 0, "emerald", 1, 12, 5, 0.05, 1),
                t("emerald", 1, null, 0, "leather_boots", 1, 12, 5, 0.05, 1),
                t("emerald", 3, null, 0, "leather_helmet", 1, 12, 8, 0.05, 2),
                t("emerald", 4, null, 0, "leather_chestplate", 1, 12, 8, 0.05, 2),
                t("emerald", 3, null, 0, "leather_leggings", 1, 12, 8, 0.05, 2),
                t("emerald", 2, null, 0, "saddle", 1, 6, 15, 0.05, 4)));
        all.put("mason", List.of(
                t("brick", 10, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("stone", 20, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("clay_ball", 10, null, 0, "emerald", 1, 12, 5, 0.05, 1),
                t("emerald", 1, null, 0, "stone_bricks", 4, 12, 5, 0.05, 1),
                t("emerald", 2, null, 0, "chiseled_stone_bricks", 1, 12, 8, 0.05, 2),
                t("emerald", 5, null, 0, "quartz_block", 1, 8, 12, 0.05, 3)));
        all.put("shepherd", List.of(
                t("white_wool", 18, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("white_carpet", 18, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("emerald", 1, null, 0, "white_carpet", 4, 12, 5, 0.05, 1),
                t("emerald", 2, null, 0, "white_wool", 4, 12, 5, 0.05, 2),
                t("emerald", 3, null, 0, "shears", 1, 8, 10, 0.05, 2),
                t("emerald", 4, null, 0, "white_banner", 1, 8, 12, 0.05, 3)));
        all.put("toolsmith", List.of(
                t("coal", 15, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("iron_ingot", 4, null, 0, "emerald", 1, 12, 5, 0.05, 1),
                t("emerald", 6, null, 0, "iron_pickaxe", 1, 12, 10, 0.05, 1),
                t("emerald", 6, null, 0, "iron_axe", 1, 12, 10, 0.05, 2),
                t("emerald", 5, null, 0, "iron_shovel", 1, 12, 10, 0.05, 2),
                t("emerald", 4, null, 0, "iron_hoe", 1, 12, 10, 0.05, 2),
                t("emerald", 12, "diamond", 3, "diamond_pickaxe", 1, 6, 20, 0.05, 4)));
        all.put("weaponsmith", List.of(
                t("coal", 15, null, 0, "emerald", 1, 16, 2, 0.05, 1),
                t("iron_ingot", 4, null, 0, "emerald", 1, 12, 5, 0.05, 1),
                t("emerald", 6, null, 0, "iron_sword", 1, 12, 10, 0.05, 1),
                t("emerald", 8, null, 0, "iron_axe", 1, 12, 10, 0.05, 2),
                t("emerald", 5, null, 0, "shield", 1, 12, 10, 0.05, 2),
                t("emerald", 12, "diamond", 3, "diamond_sword", 1, 6, 20, 0.05, 4),
                t("emerald", 16, "diamond", 4, "diamond_chestplate", 1, 6, 25, 0.05, 5)));
        return Map.copyOf(all);
    }

    private static OfferTemplate t(
            String inputA, int countA, String inputB, int countB,
            String output, int countOut, int maxUses, int xp, double multiplier, int minLevel) {
        return new OfferTemplate(inputA, countA, inputB, countB, output, countOut,
                maxUses, xp, multiplier, minLevel);
    }

    private static boolean isPath(World world, Entity entity, String path) {
        return path.equals(pathOf(world, entity));
    }

    private static String pathOf(World world, Entity entity) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        RegistryKey<EntityType> key = types.keyOf(entity.type()).orElse(null);
        return key == null ? null : key.location().path();
    }


    private static ResourceLocation id(String path) {
        return ResourceLocation.of(NS, path);
    }
}
