package dev.modvoxel.engine.spawn;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkLoadedEvent;
import dev.modvoxel.engine.world.ChunkPos;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * 确定性自然生成系统。
 *
 * <p>刷怪由已加载区块驱动：区块加载事件登记初始种群尝试，世界刻按配置的间隔扫描已加载/已生成区块。
 * 每个区块/尝试使用由世界种子、区块坐标、刻与尝试序号派生的确定性随机数，因此相同配置与种子得到相同
 * 结果。系统绝不会为候选位置生成新区块，并按 {@link SpawnGroup} 容量上限快速停止。</p>
 */
public final class NaturalSpawner {

    private static final long CHUNK_SEED_MIX = 0x9E3779B97F4A7C15L;
    private static final long TICK_SEED_MIX = 0xBF58476D1CE4E5B9L;
    private static final long ATTEMPT_SEED_MIX = 0x94D049BB133111EBL;
    private static final long SALT_SEED_MIX = 0xD6E8FEB86659FD93L;

    private final List<SpawnRule> rules = new ArrayList<>();
    private final Map<ResourceLocation, SpawnGroup> typeGroups = new HashMap<>();
    private final EnumMap<SpawnGroup, Integer> caps = new EnumMap<>(SpawnGroup.class);
    private final Map<World, LinkedHashSet<ChunkPos>> pendingInitialChunks = new WeakHashMap<>();

    private int intervalTicks = 1;
    private int attemptsPerChunk = 1;
    private int initialAttemptsPerChunk = 1;
    private int initialDelayTicks;
    private double spawnChance = 1.0;
    private boolean enabled = true;

    public NaturalSpawner(dev.modvoxel.api.event.EventBus events) {
        Objects.requireNonNull(events, "events");
        caps.put(SpawnGroup.MONSTER, 50);
        caps.put(SpawnGroup.CREATURE, 20);
        caps.put(SpawnGroup.AMBIENT, 15);
        caps.put(SpawnGroup.WATER_CREATURE, 12);
        caps.put(SpawnGroup.WATER_AMBIENT, 8);
        caps.put(SpawnGroup.MISC, 0);
        events.subscribe(ChunkLoadedEvent.class, this::onChunkLoaded);
        events.subscribe(WorldTickEvent.class, this::onWorldTick);
    }

    /** 添加一条刷怪规则。相同实体类型可以拥有多条按环境区分的规则。 */
    public NaturalSpawner addRule(SpawnRule rule) {
        Objects.requireNonNull(rule, "rule");
        rules.add(rule);
        typeGroups.put(rule.entityType(), rule.group());
        return this;
    }

    public List<SpawnRule> rules() {
        return List.copyOf(rules);
    }

    public NaturalSpawner setGroupCap(SpawnGroup group, int cap) {
        Objects.requireNonNull(group, "group");
        if (cap < 0) {
            throw new IllegalArgumentException("Spawn cap must not be negative");
        }
        caps.put(group, cap);
        return this;
    }

    public int groupCap(SpawnGroup group) {
        return caps.getOrDefault(Objects.requireNonNull(group, "group"), 0);
    }

    public NaturalSpawner setIntervalTicks(int intervalTicks) {
        if (intervalTicks < 1) {
            throw new IllegalArgumentException("Spawn interval must be positive");
        }
        this.intervalTicks = intervalTicks;
        return this;
    }

    public NaturalSpawner setAttemptsPerChunk(int attemptsPerChunk) {
        if (attemptsPerChunk < 0) {
            throw new IllegalArgumentException("Spawn attempts must not be negative");
        }
        this.attemptsPerChunk = attemptsPerChunk;
        return this;
    }

    public NaturalSpawner setInitialAttemptsPerChunk(int initialAttemptsPerChunk) {
        if (initialAttemptsPerChunk < 0) {
            throw new IllegalArgumentException("Initial spawn attempts must not be negative");
        }
        this.initialAttemptsPerChunk = initialAttemptsPerChunk;
        return this;
    }

    public NaturalSpawner setInitialDelayTicks(int initialDelayTicks) {
        if (initialDelayTicks < 0) {
            throw new IllegalArgumentException("Initial spawn delay must not be negative");
        }
        this.initialDelayTicks = initialDelayTicks;
        return this;
    }

    public NaturalSpawner setSpawnChance(double spawnChance) {
        if (!Double.isFinite(spawnChance) || spawnChance < 0.0 || spawnChance > 1.0) {
            throw new IllegalArgumentException("Spawn chance must be finite and in [0, 1]");
        }
        this.spawnChance = spawnChance;
        return this;
    }

    public NaturalSpawner setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /** 在当前已加载区块上立即执行一次确定性生成尝试，返回新增实体数。 */
    public int spawnNow(World world) {
        Objects.requireNonNull(world, "world");
        if (!enabled || rules.isEmpty() || !world.gameRules().getBoolean("doMobSpawning")) {
            return 0;
        }
        EnumMap<SpawnGroup, Integer> counts = countGroups(world);
        List<ChunkColumn> chunks = sortedLoadedChunks(world);
        int spawned = 0;
        for (ChunkColumn chunk : chunks) {
            spawned += attemptChunk(world, chunk, world.currentTick(), 0L, attemptsPerChunk, counts, true);
        }
        return spawned;
    }

    private void onChunkLoaded(ChunkLoadedEvent event) {
        if (!enabled || rules.isEmpty() || !event.world().gameRules().getBoolean("doMobSpawning")) {
            return;
        }
        pendingInitialChunks.computeIfAbsent(event.world(), ignored -> new LinkedHashSet<>())
                .add(new ChunkPos(event.chunk().chunkX(), event.chunk().chunkZ()));
    }

    private void onWorldTick(WorldTickEvent event) {
        if (!enabled || rules.isEmpty()) {
            return;
        }
        World world = event.world();
        if (!world.gameRules().getBoolean("doMobSpawning")) {
            return;
        }
        long tick = event.currentTick();
        if (tick < initialDelayTicks) {
            return;
        }
        EnumMap<SpawnGroup, Integer> counts = countGroups(world);
        LinkedHashSet<ChunkPos> pending = pendingInitialChunks.get(world);
        if (pending != null && !pending.isEmpty()) {
            List<ChunkPos> initial = new ArrayList<>(pending);
            pending.clear();
            for (ChunkPos pos : initial) {
                Optional<ChunkColumn> chunk = world.getLoadedChunk(pos.x(), pos.z());
                if (chunk.isPresent()) {
                    attemptChunk(world, chunk.get(), tick, 1L, initialAttemptsPerChunk, counts, false);
                }
            }
        }
        if ((tick - initialDelayTicks) % intervalTicks != 0L) {
            return;
        }
        for (ChunkColumn chunk : sortedLoadedChunks(world)) {
            attemptChunk(world, chunk, tick, 0L, attemptsPerChunk, counts, false);
        }
    }

    private static List<ChunkColumn> sortedLoadedChunks(World world) {
        List<ChunkColumn> chunks = new ArrayList<>(world.loadedChunks());
        chunks.sort(Comparator.comparingInt(ChunkColumn::chunkX).thenComparingInt(ChunkColumn::chunkZ));
        return chunks;
    }

    private EnumMap<SpawnGroup, Integer> countGroups(World world) {
        EnumMap<SpawnGroup, Integer> counts = new EnumMap<>(SpawnGroup.class);
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        for (Entity entity : world.entities()) {
            if (entity.isDead()) {
                continue;
            }
            ResourceLocation typeId = types.keyOf(entity.type()).map(key -> key.location()).orElse(null);
            if (typeId == null) {
                continue;
            }
            SpawnGroup group = typeGroups.get(typeId);
            if (group != null) {
                counts.merge(group, 1, Integer::sum);
            }
        }
        return counts;
    }

    private int attemptChunk(
            World world,
            ChunkColumn chunk,
            long tick,
            long salt,
            int attempts,
            EnumMap<SpawnGroup, Integer> counts,
            boolean forceChance) {
        if (attempts <= 0 || !world.isChunkLoaded(chunk.chunkX(), chunk.chunkZ())) {
            return 0;
        }
        int chunkX = chunk.chunkX();
        int chunkZ = chunk.chunkZ();
        long baseSeed = DeterministicRandom.mix(
                world.seed()
                        ^ ((long) chunkX * CHUNK_SEED_MIX)
                        ^ ((long) chunkZ * 0x517CC1B727220A95L)
                        ^ (tick * TICK_SEED_MIX)
                        ^ (salt * SALT_SEED_MIX));
        if (!forceChance && spawnChance < 1.0) {
            double roll = new DeterministicRandom(baseSeed).nextDouble();
            if (roll >= spawnChance) {
                return 0;
            }
        }
        int spawned = 0;
        for (int attempt = 0; attempt < attempts; attempt++) {
            long attemptSeed = DeterministicRandom.mix(baseSeed ^ ((attempt + 1L) * ATTEMPT_SEED_MIX));
            spawned += attemptSpawn(world, chunk, attemptSeed, counts);
        }
        return spawned;
    }

    private int attemptSpawn(
            World world,
            ChunkColumn chunk,
            long seed,
            EnumMap<SpawnGroup, Integer> counts) {
        DeterministicRandom random = new DeterministicRandom(seed);
        int localX = random.nextInt(16);
        int localZ = random.nextInt(16);
        int worldX = (chunk.chunkX() << 4) + localX;
        int worldZ = (chunk.chunkZ() << 4) + localZ;
        Column column = inspectColumn(world, worldX, worldZ);
        if (column == null) {
            return 0;
        }
        List<SpawnRule> eligible = new ArrayList<>();
        int totalWeight = 0;
        for (SpawnRule rule : rules) {
            if (!matchesMedium(rule, column) || isAtCapacity(rule.group(), counts)) {
                continue;
            }
            eligible.add(rule);
            totalWeight += rule.weight();
        }
        if (eligible.isEmpty() || totalWeight <= 0) {
            return 0;
        }
        int selection = random.nextInt(totalWeight);
        SpawnRule selected = null;
        for (SpawnRule rule : eligible) {
            selection -= rule.weight();
            if (selection < 0) {
                selected = rule;
                break;
            }
        }
        if (selected == null) {
            return 0;
        }
        int feetY = column.water ? column.topY
                : column.topY + (selected.medium() == SpawnRule.Medium.AIR ? 2 : 1);
        if (!world.containsY(feetY) || !world.containsY(feetY + 1)
                || feetY < selected.minY() || feetY > selected.maxY()) {
            return 0;
        }
        BlockState ground = column.top;
        BlockState feet = world.getLoadedBlockStateOrNull(worldX, feetY, worldZ);
        BlockState head = world.getLoadedBlockStateOrNull(worldX, feetY + 1, worldZ);
        if (feet == null || head == null) {
            return 0;
        }
        if (!supportsHeadroom(selected.medium(), column, feet, head)) {
            return 0;
        }
        Registry<Biome> biomes = world.registries().registry(Registries.BIOME);
        Biome biome = world.biomeAt(worldX, worldZ);
        RegistryKey<Biome> biomeKey = biomes.keyOf(biome).orElse(null);
        ResourceLocation biomeId = biomeKey == null ? null : biomeKey.location();
        if (!matchesEnvironment(world, selected, biome, biomeKey, biomeId)) {
            return 0;
        }
        int light = WorldLight.lightAt(world, worldX, feetY, worldZ);
        if (light < selected.minLight() || light > selected.maxLight()) {
            return 0;
        }
        Vec3 position = new Vec3(worldX + 0.5, feetY, worldZ + 0.5);
        SpawnContext context = new SpawnContext(
                world, position, biome, biomeId, light, ground, feet, head);
        if (selected.predicate() != null && !selected.predicate().test(context)) {
            return 0;
        }
        EntityType type = world.registries().registry(Registries.ENTITY_TYPE)
                .get(selected.entityType()).orElse(null);
        if (type == null) {
            return 0;
        }
        int capRemaining = groupCap(selected.group()) - counts.getOrDefault(selected.group(), 0);
        if (capRemaining <= 0) {
            return 0;
        }
        int groupSize = selected.minGroupSize()
                + random.nextInt(selected.maxGroupSize() - selected.minGroupSize() + 1);
        groupSize = Math.min(groupSize, capRemaining);
        int spawned = 0;
        for (int index = 0; index < groupSize; index++) {
            Optional<Entity> entity = world.spawnEntity(type, position);
            if (entity.isPresent()) {
                spawned++;
                counts.merge(selected.group(), 1, Integer::sum);
            }
        }
        return spawned;
    }

    private static boolean matchesMedium(SpawnRule rule, Column column) {
        return switch (rule.medium()) {
            case WATER -> column.water;
            case LAND, AIR -> !column.water;
        };
    }

    private static boolean supportsHeadroom(
            SpawnRule.Medium medium, Column column, BlockState feet, BlockState head) {
        if (medium == SpawnRule.Medium.WATER) {
            return feet.block().settings().liquid()
                    && !head.block().settings().solid()
                    && !head.block().settings().opaque();
        }
        if (!column.top.block().settings().solid() || column.top.block().settings().liquid()) {
            return false;
        }
        if (feet.block().settings().solid() || feet.block().settings().liquid()
                || head.block().settings().solid() || head.block().settings().liquid()) {
            return false;
        }
        return true;
    }

    private static boolean matchesEnvironment(
            World world,
            SpawnRule rule,
            Biome biome,
            RegistryKey<Biome> biomeKey,
            ResourceLocation biomeId) {
        if (!rule.dimensions().isEmpty()
                && !rule.dimensions().contains(world.settings().dimensionId())) {
            return false;
        }
        if (!rule.biomes().isEmpty() && (biomeId == null || !rule.biomes().contains(biomeId))) {
            return false;
        }
        if (!rule.biomePaths().isEmpty() && (biomeId == null
                || !rule.biomePaths().contains(biomeId.path()))) {
            return false;
        }
        if (!rule.biomeTags().isEmpty()) {
            if (biomeKey == null) {
                return false;
            }
            boolean tagged = false;
            for (dev.modvoxel.api.registry.TagKey<Biome> tag : rule.biomeTags()) {
                if (world.registries().tags().isTagged(tag, biomeKey)) {
                    tagged = true;
                    break;
                }
            }
            if (!tagged) {
                return false;
            }
        }
        double temperature = biome.settings().temperature();
        return temperature >= rule.minTemperature() && temperature <= rule.maxTemperature();
    }

    private boolean isAtCapacity(SpawnGroup group, EnumMap<SpawnGroup, Integer> counts) {
        return counts.getOrDefault(group, 0) >= groupCap(group);
    }

    private static Column inspectColumn(World world, int x, int z) {
        int chunkX = Math.floorDiv(x, 16);
        int chunkZ = Math.floorDiv(z, 16);
        if (!world.isChunkLoaded(chunkX, chunkZ)) {
            return null;
        }
        for (int y = world.maxYExclusive() - 1; y >= world.minY(); y--) {
            BlockState state = world.getLoadedBlockStateOrNull(x, y, z);
            if (state == null) {
                return null;
            }
            if (state.block().settings().liquid()) {
                return new Column(y, state, true);
            }
            if (state.block().settings().solid()) {
                return new Column(y, state, false);
            }
            if (!state.block().settings().replaceable()) {
                return null;
            }
        }
        return null;
    }

    private record Column(int topY, BlockState top, boolean water) {
    }
}
