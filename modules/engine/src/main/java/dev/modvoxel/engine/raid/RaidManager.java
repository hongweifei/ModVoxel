package dev.modvoxel.engine.raid;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.block.DataTag;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 世界级的通用袭击调度器：保存活动袭击、波次配置、已生成灾厄村民 id、防守方统计与可消费结果。
 *
 * <p>引擎不硬编码生物路径；在创建袭击时发布 {@link RaidCreateEvent}，模组使用 {@link RaidBuilder}
 * 提供每波实体类型、受保护防守方类型与半径。状态以严格校验的 Base64 二进制写入世界持久数据
 * （随 MVXW 存档往返），重启后恢复活动波次。</p>
 */
public final class RaidManager {

    public static final String STATE_KEY = "raids.state";
    public static final int MAX_ACTIVE_RAIDS = 8;
    public static final int MAX_DURATION_TICKS = 36_000;
    public static final int WAVE_DELAY_TICKS = 20;
    private static final int MAX_STATE_TEXT_LENGTH = 48_000;
    private static final int MAX_STATE_BINARY_LENGTH = 32_768;

    private final World world;
    private final Map<Long, ActiveRaid> active = new LinkedHashMap<>();
    private final java.util.ArrayDeque<RaidOutcome> outcomes = new java.util.ArrayDeque<>();
    private long nextRaidId = 1L;
    private boolean loaded;
    private boolean dirty;

    public RaidManager(World world) {
        this.world = Objects.requireNonNull(world, "world");
    }

    public World world() {
        return world;
    }

    /**
     * 启动一次袭击。回调模组填充波次；没有模组配置或事件被取消时返回空。
     */
    public Optional<Long> startRaid(BlockPos center, int badOmenLevel) {
        Objects.requireNonNull(center, "center");
        if (badOmenLevel < 1 || badOmenLevel > 5) {
            throw new IllegalArgumentException("badOmenLevel must be in [1, 5], got " + badOmenLevel);
        }
        if (!world.containsY(center.y())) {
            throw new IllegalArgumentException("Raid center Y outside world bounds: " + center);
        }
        ensureLoaded();
        if (active.size() >= MAX_ACTIVE_RAIDS) {
            return Optional.empty();
        }
        RaidBuilder builder = new RaidBuilder();
        RaidCreateEvent event = new RaidCreateEvent(world, center, badOmenLevel, builder);
        world.events().post(event);
        if (event.isCanceled()) {
            return Optional.empty();
        }
        RaidBuilder frozen = builder.copy();
        if (frozen.waves().isEmpty()) {
            return Optional.empty();
        }
        validateConfiguredTypes(frozen);
        long id = nextRaidId++;
        ActiveRaid raid = new ActiveRaid(
                id, center, badOmenLevel, frozen.radius(), frozen.waves(), frozen.defenderTypes());
        raid.initialDefenders = countDefenders(raid);
        active.put(id, raid);
        spawnWave(raid, 0);
        dirty = true;
        persist();
        return Optional.of(id);
    }

    /** 强制结束某个活动袭击（作为失败处理）。 */
    public boolean stopRaid(long raidId) {
        ensureLoaded();
        ActiveRaid raid = active.get(raidId);
        if (raid == null) {
            return false;
        }
        finish(raid, false);
        persist();
        return true;
    }

    public List<Raid> activeRaids() {
        ensureLoaded();
        List<Raid> result = new ArrayList<>(active.size());
        for (ActiveRaid raid : active.values()) {
            result.add(snapshot(raid));
        }
        result.sort(Comparator.comparingLong(Raid::id));
        return List.copyOf(result);
    }

    public Optional<Raid> raid(long raidId) {
        ensureLoaded();
        ActiveRaid raid = active.get(raidId);
        return raid == null ? Optional.empty() : Optional.of(snapshot(raid));
    }

    /** 取走并清空已结束袭击结果，供网络/内容层发放奖励。 */
    public List<RaidOutcome> drainOutcomes() {
        if (outcomes.isEmpty()) {
            return List.of();
        }
        List<RaidOutcome> result = new ArrayList<>(outcomes);
        outcomes.clear();
        return List.copyOf(result);
    }

    /** 从世界持久数据重读袭击状态；供世界加载完成后调用。 */
    public void reloadFromStorage() {
        loaded = false;
        dirty = false;
        active.clear();
        outcomes.clear();
        nextRaidId = 1L;
        ensureLoaded();
    }

    /** 切换世界时清空运行时内存状态；持久数据仍由世界持有。 */
    public void clearRuntime() {
        active.clear();
        outcomes.clear();
        loaded = true;
        dirty = false;
        nextRaidId = 1L;
    }

    private void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        Optional<DataTag> stored = world.persistentData(STATE_KEY);
        if (stored.isEmpty()) {
            nextRaidId = 1L;
            return;
        }
        if (!(stored.get() instanceof DataTag.StringTag stringTag)) {
            throw new IllegalStateException("Persisted raid state must be a string tag");
        }
        decodeState(stringTag.value());
    }

    private void finish(ActiveRaid raid, boolean victory) {
        active.remove(raid.id);
        int defendersAlive = countDefenders(raid);
        int defendersLost = Math.max(0, raid.initialDefenders - defendersAlive);
        RaidOutcome outcome = new RaidOutcome(
                raid.id, raid.center, raid.radius, raid.badOmenLevel, victory,
                victory ? raid.waves.size() : Math.max(0, raid.waveIndex),
                raid.raidersDefeated, defendersLost, raid.durationTicks);
        outcomes.addLast(outcome);
        world.events().post(new RaidEndedEvent(outcome));
        dirty = true;
    }

    private void spawnWave(ActiveRaid raid, int waveIndex) {
        List<ResourceLocation> wave = raid.waves.get(waveIndex);
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        for (int index = 0; index < wave.size(); index++) {
            ResourceLocation typeId = wave.get(index);
            EntityType type = types.get(typeId).orElseThrow(() ->
                    new IllegalStateException("Raid references unregistered entity type '" + typeId + "'"));
            double angle = (double) index / wave.size() * Math.PI * 2.0
                    + raid.id * 0.37 + waveIndex * 0.53;
            double distance = 4.0 + (index % 4) * 1.5;
            int x = (int) Math.floor(raid.center.x() + 0.5 + Math.cos(angle) * distance);
            int z = (int) Math.floor(raid.center.z() + 0.5 + Math.sin(angle) * distance);
            int y = findSpawnY(x, raid.center.y(), z);
            world.spawnEntity(type, new Vec3(x + 0.5, y, z + 0.5))
                    .ifPresent(entity -> raid.activeRaiders.add(entity.id()));
        }
        raid.waveIndex = waveIndex;
        raid.pendingNextWave = -1;
        raid.nextWaveDelay = 0;
        dirty = true;
    }

    private int findSpawnY(int x, int baseY, int z) {
        for (int offset = 0; offset <= 8; offset++) {
            int y = baseY + offset;
            if (!world.containsY(y) || !world.containsY(y + 1)) {
                continue;
            }
            BlockState below = world.getLoadedBlockStateOrNull(x, y - 1, z);
            BlockState feet = world.getLoadedBlockStateOrNull(x, y, z);
            BlockState head = world.getLoadedBlockStateOrNull(x, y + 1, z);
            if (below != null && below.block().settings().solid()
                    && feet != null && !feet.block().settings().solid()
                    && head != null && !head.block().settings().solid()) {
                return y;
            }
        }
        return baseY;
    }

    private boolean tickRaid(ActiveRaid raid) {
        raid.durationTicks++;
        List<Integer> alive = new ArrayList<>(raid.activeRaiders.size());
        for (int entityId : raid.activeRaiders) {
            Entity entity = world.entityOrNull(entityId);
            if (entity != null && entity.isAlive()) {
                alive.add(entityId);
            } else {
                raid.raidersDefeated++;
            }
        }
        raid.activeRaiders.clear();
        raid.activeRaiders.addAll(alive);

        int defendersAlive = countDefenders(raid);
        if (raid.initialDefenders > 0 && defendersAlive == 0) {
            finish(raid, false);
            return false;
        }
        if (raid.durationTicks > MAX_DURATION_TICKS) {
            finish(raid, false);
            return false;
        }
        if (!raid.activeRaiders.isEmpty()) {
            return true;
        }
        if (raid.pendingNextWave >= 0) {
            if (raid.nextWaveDelay > 0) {
                raid.nextWaveDelay--;
            }
            if (raid.nextWaveDelay <= 0) {
                spawnWave(raid, raid.pendingNextWave);
            }
            return true;
        }
        if (raid.waveIndex + 1 < raid.waves.size()) {
            raid.pendingNextWave = raid.waveIndex + 1;
            raid.nextWaveDelay = WAVE_DELAY_TICKS;
            dirty = true;
            return true;
        }
        finish(raid, true);
        return false;
    }

    /**
     * 每世界刻推进：清理死亡灾厄村民、在波次间隔后生成下一波、判断胜利/失败并持久化状态。
     */
    public void tick() {
        ensureLoaded();
        if (active.isEmpty()) {
            if (dirty) {
                persist();
            }
            return;
        }
        boolean changed = false;
        for (ActiveRaid raid : new ArrayList<>(active.values())) {
            if (tickRaid(raid)) {
                changed = true;
            }
        }
        if (changed || dirty) {
            persist();
        }
    }

    private int countDefenders(ActiveRaid raid) {
        if (raid.defenderTypes.isEmpty()) {
            return 0;
        }
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        Vec3 center = new Vec3(raid.center.x() + 0.5, raid.center.y(), raid.center.z() + 0.5);
        int count = 0;
        for (Entity entity : world.entities()) {
            if (entity == null || !entity.isAlive()) {
                continue;
            }
            RegistryKey<EntityType> key = types.keyOf(entity.type()).orElse(null);
            if (key == null || !raid.defenderTypes.contains(key.location())) {
                continue;
            }
            if (entity.position().distanceTo(center) <= raid.radius) {
                count++;
            }
        }
        return count;
    }

    private Raid snapshot(ActiveRaid raid) {
        double totalHealth = 0.0;
        List<Integer> aliveIds = new ArrayList<>();
        for (int entityId : raid.activeRaiders) {
            Entity entity = world.entityOrNull(entityId);
            if (entity != null && entity.isAlive()) {
                aliveIds.add(entityId);
                totalHealth += entity.health();
            }
        }
        RaidStatus status = raid.pendingNextWave >= 0 || raid.nextWaveDelay > 0
                ? RaidStatus.PREPARING : RaidStatus.ACTIVE;
        return new Raid(
                raid.id, raid.center, raid.badOmenLevel, raid.waveIndex + 1, raid.waves.size(),
                status, aliveIds.size(), countDefenders(raid), totalHealth, raid.durationTicks,
                raid.radius, aliveIds);
    }

    private void validateConfiguredTypes(RaidBuilder builder) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        for (List<ResourceLocation> wave : builder.waves()) {
            for (ResourceLocation id : wave) {
                if (types.get(id).isEmpty()) {
                    throw new IllegalArgumentException("Raid references unregistered raider type '" + id + "'");
                }
            }
        }
        for (ResourceLocation id : builder.defenderTypes()) {
            if (types.get(id).isEmpty()) {
                throw new IllegalArgumentException("Raid references unregistered defender type '" + id + "'");
            }
        }
    }

    // ---------------------------------------------------------------- 持久化

    private void persist() {
        dirty = false;
        if (active.isEmpty()) {
            world.removePersistentData(STATE_KEY);
            return;
        }
        String encoded;
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream output = new DataOutputStream(bytes);
            output.writeByte(1);
            output.writeLong(nextRaidId);
            List<ActiveRaid> ordered = new ArrayList<>(active.values());
            ordered.sort(Comparator.comparingLong(raid -> raid.id));
            output.writeInt(ordered.size());
            for (ActiveRaid raid : ordered) {
                output.writeLong(raid.id);
                output.writeInt(raid.center.x());
                output.writeInt(raid.center.y());
                output.writeInt(raid.center.z());
                output.writeInt(raid.badOmenLevel);
                output.writeDouble(raid.radius);
                output.writeInt(raid.waveIndex);
                output.writeInt(raid.pendingNextWave);
                output.writeInt(raid.nextWaveDelay);
                output.writeInt(raid.initialDefenders);
                output.writeInt(raid.raidersDefeated);
                output.writeLong(raid.durationTicks);
                output.writeInt(raid.waves.size());
                for (List<ResourceLocation> wave : raid.waves) {
                    output.writeInt(wave.size());
                    for (ResourceLocation id : wave) {
                        writeLocation(output, id);
                    }
                }
                output.writeInt(raid.defenderTypes.size());
                for (ResourceLocation id : raid.defenderTypes) {
                    writeLocation(output, id);
                }
                output.writeInt(raid.activeRaiders.size());
                for (int entityId : raid.activeRaiders) {
                    output.writeInt(entityId);
                }
            }
            output.flush();
            byte[] binary = bytes.toByteArray();
            if (binary.length > MAX_STATE_BINARY_LENGTH) {
                throw new IllegalStateException("Raid state payload too large: " + binary.length);
            }
            encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(binary);
            if (encoded.length() > MAX_STATE_TEXT_LENGTH) {
                throw new IllegalStateException("Encoded raid state too large: " + encoded.length());
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Failed to encode raid state", failure);
        }
        world.putPersistentData(STATE_KEY, DataTag.ofString(encoded));
    }

    private void decodeState(String encoded) {
        if (encoded.isEmpty() || encoded.length() > MAX_STATE_TEXT_LENGTH) {
            throw new IllegalStateException("Persisted raid state length out of range");
        }
        byte[] binary;
        try {
            binary = Base64.getUrlDecoder().decode(encoded);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException("Persisted raid state is not valid base64url", invalid);
        }
        if (binary.length == 0 || binary.length > MAX_STATE_BINARY_LENGTH) {
            throw new IllegalStateException("Persisted raid state binary length out of range");
        }
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(binary))) {
            int version = input.readUnsignedByte();
            if (version != 1) {
                throw new IllegalStateException("Unsupported persisted raid state version " + version);
            }
            long storedNextId = input.readLong();
            if (storedNextId < 1L) {
                throw new IllegalStateException("Invalid persisted next raid id " + storedNextId);
            }
            int count = input.readInt();
            if (count < 0 || count > MAX_ACTIVE_RAIDS) {
                throw new IllegalStateException("Invalid persisted active raid count " + count);
            }
            Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
            Map<Long, ActiveRaid> decoded = new LinkedHashMap<>();
            for (int raidIndex = 0; raidIndex < count; raidIndex++) {
                long id = input.readLong();
                if (id <= 0L || id >= storedNextId || decoded.containsKey(id)) {
                    throw new IllegalStateException("Invalid or duplicate persisted raid id " + id);
                }
                int x = input.readInt();
                int y = input.readInt();
                int z = input.readInt();
                if (!world.containsY(y)) {
                    throw new IllegalStateException("Persisted raid center Y outside world bounds: " + y);
                }
                int badOmen = input.readInt();
                if (badOmen < 1 || badOmen > 5) {
                    throw new IllegalStateException("Persisted raid badOmenLevel out of range: " + badOmen);
                }
                double radius = input.readDouble();
                if (!Double.isFinite(radius) || radius < RaidBuilder.MIN_RADIUS
                        || radius > RaidBuilder.MAX_RADIUS) {
                    throw new IllegalStateException("Persisted raid radius out of range: " + radius);
                }
                int waveIndex = input.readInt();
                int pendingNextWave = input.readInt();
                int nextWaveDelay = input.readInt();
                int initialDefenders = input.readInt();
                int raidersDefeated = input.readInt();
                long durationTicks = input.readLong();
                if (initialDefenders < 0 || raidersDefeated < 0 || durationTicks < 0L
                        || nextWaveDelay < 0 || nextWaveDelay > WAVE_DELAY_TICKS
                        || pendingNextWave < -1 || pendingNextWave > RaidBuilder.MAX_WAVES) {
                    throw new IllegalStateException("Persisted raid counters out of range");
                }
                int waveCount = input.readInt();
                if (waveCount < 1 || waveCount > RaidBuilder.MAX_WAVES) {
                    throw new IllegalStateException("Persisted raid wave count out of range: " + waveCount);
                }
                if (waveIndex < 0 || waveIndex >= waveCount) {
                    throw new IllegalStateException("Persisted raid current wave out of range: " + waveIndex);
                }
                if (pendingNextWave != -1 && (pendingNextWave <= waveIndex || pendingNextWave >= waveCount)) {
                    throw new IllegalStateException("Persisted raid pending wave out of range: " + pendingNextWave);
                }
                List<List<ResourceLocation>> waves = new ArrayList<>(waveCount);
                int totalRaiders = 0;
                for (int waveOrdinal = 0; waveOrdinal < waveCount; waveOrdinal++) {
                    int raiderCount = input.readInt();
                    if (raiderCount < 1 || raiderCount > RaidBuilder.MAX_RAIDERS_PER_WAVE) {
                        throw new IllegalStateException("Persisted raid wave size out of range: " + raiderCount);
                    }
                    totalRaiders += raiderCount;
                    if (totalRaiders > RaidBuilder.MAX_TOTAL_RAIDERS) {
                        throw new IllegalStateException("Persisted raid total raiders exceed limit");
                    }
                    List<ResourceLocation> wave = new ArrayList<>(raiderCount);
                    for (int raiderIndex = 0; raiderIndex < raiderCount; raiderIndex++) {
                        ResourceLocation typeId = readLocation(input, "raider type");
                        if (types.get(typeId).isEmpty()) {
                            throw new IllegalStateException(
                                    "Persisted raid references unregistered raider type '" + typeId + "'");
                        }
                        wave.add(typeId);
                    }
                    waves.add(List.copyOf(wave));
                }
                int defenderCount = input.readInt();
                if (defenderCount < 0 || defenderCount > RaidBuilder.MAX_DEFENDER_TYPES) {
                    throw new IllegalStateException(
                            "Persisted raid defender type count out of range: " + defenderCount);
                }
                List<ResourceLocation> defenders = new ArrayList<>(defenderCount);
                for (int defenderIndex = 0; defenderIndex < defenderCount; defenderIndex++) {
                    ResourceLocation typeId = readLocation(input, "defender type");
                    if (types.get(typeId).isEmpty()) {
                        throw new IllegalStateException(
                                "Persisted raid references unregistered defender type '" + typeId + "'");
                    }
                    if (defenders.contains(typeId)) {
                        throw new IllegalStateException("Duplicate persisted defender type '" + typeId + "'");
                    }
                    defenders.add(typeId);
                }
                int activeCount = input.readInt();
                if (activeCount < 0 || activeCount > RaidBuilder.MAX_TOTAL_RAIDERS) {
                    throw new IllegalStateException(
                            "Persisted raid active raider count out of range: " + activeCount);
                }
                List<Integer> activeRaiders = new ArrayList<>(activeCount);
                for (int raiderIndex = 0; raiderIndex < activeCount; raiderIndex++) {
                    int entityId = input.readInt();
                    if (entityId < 0) {
                        throw new IllegalStateException("Persisted raid entity id must be non-negative");
                    }
                    if (activeRaiders.contains(entityId)) {
                        throw new IllegalStateException(
                                "Duplicate persisted raid entity id " + entityId);
                    }
                    activeRaiders.add(entityId);
                }
                ActiveRaid raid = new ActiveRaid(
                        id, new BlockPos(x, y, z), badOmen, radius, waves, defenders);
                raid.waveIndex = waveIndex;
                raid.pendingNextWave = pendingNextWave;
                raid.nextWaveDelay = nextWaveDelay;
                raid.initialDefenders = initialDefenders;
                raid.raidersDefeated = raidersDefeated;
                raid.durationTicks = durationTicks;
                raid.activeRaiders.addAll(activeRaiders);
                decoded.put(id, raid);
            }
            if (input.read() != -1) {
                throw new IllegalStateException("Persisted raid state has trailing bytes");
            }
            nextRaidId = storedNextId;
            active.clear();
            active.putAll(decoded);
        } catch (EOFException truncated) {
            throw new IllegalStateException("Persisted raid state is truncated", truncated);
        } catch (IOException failure) {
            throw new IllegalStateException("Failed to read persisted raid state", failure);
        }
    }

    private static void writeLocation(DataOutputStream output, ResourceLocation location) throws IOException {
        byte[] bytes = location.toString().getBytes(StandardCharsets.UTF_8);
        output.writeInt(bytes.length);
        output.write(bytes);
    }

    private static ResourceLocation readLocation(DataInputStream input, String field) throws IOException {
        int length = input.readInt();
        if (length < 1 || length > 257) {
            throw new IllegalStateException("Persisted raid " + field + " id length out of range: " + length);
        }
        if (length > input.available()) {
            throw new EOFException("Truncated persisted raid " + field);
        }
        byte[] bytes = new byte[length];
        input.readFully(bytes);
        try {
            return ResourceLocation.parse(new String(bytes, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException("Invalid persisted raid " + field + " id", invalid);
        }
    }

    private static final class ActiveRaid {
        final long id;
        final BlockPos center;
        final int badOmenLevel;
        final double radius;
        final List<List<ResourceLocation>> waves;
        final List<ResourceLocation> defenderTypes;
        int waveIndex;
        int pendingNextWave = -1;
        int nextWaveDelay;
        int initialDefenders;
        int raidersDefeated;
        long durationTicks;
        final List<Integer> activeRaiders = new ArrayList<>();

        ActiveRaid(
                long id,
                BlockPos center,
                int badOmenLevel,
                double radius,
                List<List<ResourceLocation>> waves,
                List<ResourceLocation> defenderTypes) {
            this.id = id;
            this.center = center;
            this.badOmenLevel = badOmenLevel;
            this.radius = radius;
            this.waves = waves;
            this.defenderTypes = defenderTypes;
            this.waveIndex = 0;
        }
    }
}
