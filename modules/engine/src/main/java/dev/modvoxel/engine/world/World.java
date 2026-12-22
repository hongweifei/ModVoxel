package dev.modvoxel.engine.world;

import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.gameplay.DamageKind;
import dev.modvoxel.api.gameplay.DamageSource;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.BlockEntityFactory;
import dev.modvoxel.engine.block.DataTag;
import dev.modvoxel.engine.combat.Combat;
import dev.modvoxel.engine.crafting.RecipeManager;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityFactory;
import dev.modvoxel.engine.entity.EntityLoadedEvent;
import dev.modvoxel.engine.entity.EntitySpawnEvent;
import dev.modvoxel.engine.experience.ExperienceOrbEntity;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.engine.raid.RaidManager;
import dev.modvoxel.engine.worldgen.BiomeSource;
import dev.modvoxel.engine.worldgen.WorldGenerationPipeline;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 方块世界由延迟生成的 {@link ChunkColumn} 支持。
 *
 * <p>一个世界绑定到一个冻结的注册表集和一个模组注册维度。该维度提供垂直边界、用于未触及单元格的空方块以及生成时使用的所有方块
 * id，因此引擎没有内置内容。区块是在第一次访问时通过配置的 {@link WorldGenerationPipeline} 生成的。</p>
 *
 * <p>模拟状态由世界线程拥有：实体、方块实体、事件和方块-刻 API 专用于该线程。区块访问和快照访问是线程安全的：{@link #loadChunkSnapshot(int, int)} 和 {@link #snapshotLoadedChunk(int, int)}
 * 可以从工作池同时运行，而世界线程编辑方块和刻。每区块{@link ChunkLock} 在生成和方块编辑期间保护部分调色板；快照复制读锁下的节，并且是不可变的时间点值。世界完全在记忆中；持久性由 {@code dev.modvoxel.engine.storage.BinaryWorldStorage} 提供。</p>
 */
public final class World {

    private static final Direction[] DIRECTIONS = Direction.values();
    public static final int MAX_PERSISTENT_DATA_ENTRIES = 1024;

    private final WorldSettings settings;
    private final RegistryAccess registries;
    private final EventBus events;
    private final WorldGenerationPipeline pipeline;
    private final Dimension dimension;
    private final Biome defaultBiome;
    private final BlockState emptyState;
    private final int sectionCount;
    private final int minY;
    private final int maxYExclusive;
    private BiomeSource biomeSource;
    private WorldChunkStore chunkStore;
    private WorldEventDispatch eventDispatch;
    private WorldEntityStore entityStore;
    private WorldFluidStates fluidStates;
    private WorldRandomTicks randomTicks;
    private RaidManager raids;
    private final Map<String, DataTag> persistentData = new java.util.LinkedHashMap<>();
    private final ConcurrentLinkedQueue<ChunkColumn> pendingChunkLoadEvents = new ConcurrentLinkedQueue<>();
    private final WorldScheduledTicks scheduledTicks = new WorldScheduledTicks();
    private final GameRules gameRules;
    private long currentTick;
    private long timeOfDay;
    private WeatherState weather = WeatherState.CLEAR;
    private int weatherTicksRemaining;
    private RecipeManager recipes;

    /**
     * 创建一个空的世界，验证维度及其引用的内容是否存在。
     *
     * @throws IllegalStateException 如果注册表集没有被冻结
     * @throws NoSuchElementException 如果它引用的尺寸或方块/生物群系丢失
     */
    public World(
            WorldSettings settings,
            RegistryAccess registries,
            EventBus events,
            WorldGenerationPipeline pipeline) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.registries = Objects.requireNonNull(registries, "registries");
        this.events = Objects.requireNonNull(events, "events");
        this.pipeline = Objects.requireNonNull(pipeline, "pipeline");
        if (!registries.isFrozen()) {
            throw new IllegalStateException("World requires a frozen registry set");
        }

        this.dimension = registries.registry(Registries.DIMENSION).getOrThrow(settings.dimensionId());
        DimensionSettings dimensionSettings = dimension.settings();
        this.sectionCount = dimensionSettings.sectionCount();
        this.minY = dimensionSettings.minY();
        this.maxYExclusive = dimensionSettings.maxYExclusive();

        Registry<Block> blocks = registries.registry(Registries.BLOCK);
        Block emptyBlock = getRequiredBlock(
                blocks, dimensionSettings.emptyBlock(), "emptyBlock", settings.dimensionId());
        getRequiredBlock(blocks, dimensionSettings.baseBlock(), "baseBlock", settings.dimensionId());
        if (dimensionSettings.fluidBlock() != null) {
            getRequiredBlock(blocks, dimensionSettings.fluidBlock(), "fluidBlock", settings.dimensionId());
        }
        Biome biome = registries.registry(Registries.BIOME).getOrThrow(dimensionSettings.defaultBiome());
        this.defaultBiome = biome;
        BiomeSettings biomeSettings = biome.settings();
        getRequiredBlock(blocks, biomeSettings.surfaceBlock(), "biome surfaceBlock", settings.dimensionId());
        getRequiredBlock(blocks, biomeSettings.subsurfaceBlock(), "biome subsurfaceBlock", settings.dimensionId());
        if (biomeSettings.hasTrees()) {
            getRequiredBlock(blocks, biomeSettings.treeTrunkBlock(), "biome treeTrunkBlock", settings.dimensionId());
            getRequiredBlock(blocks, biomeSettings.treeLeavesBlock(), "biome treeLeavesBlock", settings.dimensionId());
        }
        this.emptyState = emptyBlock.defaultState();
        this.fluidStates = new WorldFluidStates(registries, blocks);
        this.biomeSource = registries.registry(BiomeSource.REGISTRY_TYPE)
                .get(settings.dimensionId())
                .orElse(null);
        this.gameRules = new GameRules(this);
        this.eventDispatch = new WorldEventDispatch(this, events);
        this.chunkStore = new WorldChunkStore(this, sectionCount, minY, emptyState);
        this.entityStore = new WorldEntityStore(this);
        this.randomTicks = new WorldRandomTicks(this, chunkStore);
        this.raids = new RaidManager(this);
    }

    /** 世界的通用袭击调度器；状态保存在世界持久数据中。 */
    public RaidManager raids() {
        return raids;
    }

    /** 读取模组/引擎写入的持久世界数据；键必须匹配实体数据键语法。 */
    public Optional<DataTag> persistentData(String key) {
        Entity.validateDataKey(key);
        return Optional.ofNullable(persistentData.get(key));
    }

    /** 写入持久世界数据；随 MVXW v4 世界存档严格往返。 */
    public void putPersistentData(String key, DataTag value) {
        Entity.validateDataKey(key);
        Objects.requireNonNull(value, "value");
        if (!persistentData.containsKey(key) && persistentData.size() >= MAX_PERSISTENT_DATA_ENTRIES) {
            throw new IllegalStateException(
                    "World cannot hold more than " + MAX_PERSISTENT_DATA_ENTRIES
                            + " persistent data entries");
        }
        persistentData.put(key, value);
    }

    public Optional<DataTag> removePersistentData(String key) {
        Entity.validateDataKey(key);
        return Optional.ofNullable(persistentData.remove(key));
    }

    /** 插入顺序中全部持久世界数据的不可变快照。 */
    public Map<String, DataTag> persistentDataSnapshot() {
        return java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(persistentData));
    }

    private static Block getRequiredBlock(
            Registry<Block> blocks,
            dev.modvoxel.api.ResourceLocation blockId,
            String role,
            dev.modvoxel.api.ResourceLocation dimensionId) {
        return blocks.get(blockId).orElseThrow(() -> new NoSuchElementException(
                "Dimension '" + dimensionId + "' (" + role + ") references unregistered block '" + blockId
                        + "'; content must be registered by a mod"));
    }

    public WorldSettings settings() {
        return settings;
    }

    public RegistryAccess registries() {
        return registries;
    }

    public EventBus events() {
        return events;
    }

    public Dimension dimension() {
        return dimension;
    }

    public WorldGenerationPipeline pipeline() {
        return pipeline;
    }

    public long seed() {
        return settings.seed();
    }

    public int minY() {
        return minY;
    }

    public int maxYExclusive() {
        return maxYExclusive;
    }

    public int height() {
        return maxYExclusive - minY;
    }

    public int sectionCount() {
        return sectionCount;
    }

    public boolean containsY(int y) {
        return y >= minY && y < maxYExclusive;
    }

    /** 状态用于未触及的单元格，并且是删除方块而不进行替换的结果。 */
    public BlockState emptyState() {
        return emptyState;
    }

    /** 为此世界注册了生物群系源，或者当单生物群系生成处于活动状态时为空。 */
    public Optional<BiomeSource> biomeSource() {
        return Optional.ofNullable(biomeSource);
    }

    /**
     * 在加载任何区块之前安装生物群系源。
     *
     * @throws IllegalStateException 如果区块已被加载或生成
     */
    public void setBiomeSource(BiomeSource source) {
        Objects.requireNonNull(source, "source");
        if (!chunkStore.isEmpty()) {
            throw new IllegalStateException("Cannot change the biome source after chunks are loaded");
        }
        this.biomeSource = source;
    }

    /** 当没有配置生物群系源时使用生物群系。 */
    public Biome defaultBiome() {
        return defaultBiome;
    }

    /**
     * 返回世界列处的确定性生物群系。如果没有配置生物群系源，则始终返回维度的默认生物群系。
     */
    public Biome biomeAt(int worldX, int worldZ) {
        BiomeSource source = biomeSource;
        if (source == null) {
            return defaultBiome;
        }
        Biome biome = source.biomeAt(this, worldX, worldZ);
        if (biome == null) {
            throw new IllegalStateException(
                    "Biome source returned null for column (" + worldX + ", " + worldZ + ")");
        }
        return biome;
    }

    /**
     * 返回加载的区块坐标，或者生成并加载它。
     *
     * <p>新列在生成管线运行之前发布到世界，以便事件监听器可以检查它。如果某个阶段抛出异常，则该列将再次被删除并且异常会传播。</p>
     */
    public ChunkColumn getOrCreateChunk(int chunkX, int chunkZ) {
        return chunkStore.getOrCreateChunk(chunkX, chunkZ);
    }

    /**
     * 返回区块的不可变快照，如有必要，首先生成它。
     *
     * <p>当世界线程编辑方块和刻时，可以安全地从工作线程同时调用任意混合的区块坐标。不同的区块并行生成；对同一区块坐标的并发请求等待一代。返回的快照是部分调色板和打包数组的深层副本，并且永远不会因以后的编辑而失效。</p>
     */
    public ChunkSnapshot loadChunkSnapshot(int chunkX, int chunkZ) {
        return chunkStore.loadSnapshot(chunkX, chunkZ);
    }

    /**
     * 当区块已生成/加载时，返回不可变的快照，否则为空。此方法永远不会生成区块，并且对于并发快照工作人员来说是安全的。
     */
    public Optional<ChunkSnapshot> snapshotLoadedChunk(int chunkX, int chunkZ) {
        return chunkStore.snapshotLoaded(chunkX, chunkZ);
    }

    /**
     * 返回已加载的区块的突变版本，或者当区块未加载时返回 {@code -1}。版本在生成/加载后从 1 开始，并在每次有效的方块-状态编辑时增加。
     */
    public long chunkVersion(int chunkX, int chunkZ) {
        return chunkStore.chunkVersion(chunkX, chunkZ);
    }

    public Optional<ChunkColumn> getLoadedChunk(int chunkX, int chunkZ) {
        return chunkStore.getLoadedChunk(chunkX, chunkZ);
    }

    public boolean isChunkLoaded(int chunkX, int chunkZ) {
        return chunkStore.isChunkLoaded(chunkX, chunkZ);
    }

    /** 通过 {@link #tick(long)} 驱动的已完成逻辑刻的数量。 */
    public long currentTick() {
        return currentTick;
    }

    /** 本世界持久化的游戏规则集合。 */
    public GameRules gameRules() {
        return gameRules;
    }

    /** 0..23999 范围内的当前一天时间刻。 */
    public long timeOfDay() {
        return timeOfDay;
    }

    /** 直接设置一天时间刻（规范到 [0, 24000)）。 */
    public void setTimeOfDay(long timeOfDay) {
        this.timeOfDay = Math.floorMod(timeOfDay, 24_000L);
    }

    public WeatherState weather() {
        return weather;
    }

    public int weatherTicksRemaining() {
        return weatherTicksRemaining;
    }

    /** 设置天气与持续时间；CLEAR 会立即清除持续时间。 */
    public void setWeather(WeatherState state, int durationTicks) {
        Objects.requireNonNull(state, "state");
        if (durationTicks < 0 || durationTicks > 1_000_000) {
            throw new IllegalArgumentException(
                    "Weather duration must be in [0, 1000000], got " + durationTicks);
        }
        if (state != WeatherState.CLEAR && durationTicks <= 0) {
            throw new IllegalArgumentException("Non-clear weather duration must be positive");
        }
        this.weather = state;
        this.weatherTicksRemaining = state == WeatherState.CLEAR ? 0 : durationTicks;
    }

    /** 按加载顺序返回加载的区块的不可变快照。 */
    public Collection<ChunkColumn> loadedChunks() {
        return chunkStore.loadedChunks();
    }

    public int loadedChunkCount() {
        return chunkStore.loadedChunkCount();
    }

    /**
     * 插入预先构建的列，在加载保存的世界时使用。
     *
     * @throws IllegalArgumentException 如果列的节数与维度不匹配
     * @throws IllegalStateException 如果列位置已存在区块
     */
    public void loadChunk(ChunkColumn chunk) {
        chunkStore.loadChunk(chunk);
        events.post(new ChunkLoadedEvent(this, chunk));
    }

    /**
     * 返回世界坐标处的方块状态，如果需要，生成包含的区块。适用于世界螺纹；快照工人使用 {@link #loadChunkSnapshot(int, int)}。
     *
     * @throws IndexOutOfBoundsException 如果 Y 位于尺寸之外
     */
    public BlockState getBlockState(int x, int y, int z) {
        return chunkStore.getBlockState(x, y, z);
    }

    public BlockState getBlockState(BlockPos position) {
        Objects.requireNonNull(position, "position");
        return getBlockState(position.x(), position.y(), position.z());
    }

    /**
     * 在世界坐标处设置方块状态，而不触发游戏事件。{@code BlockActions}
     * 等更高级别的操作添加取消和删除。有效的编辑会保留每个区块写入锁定并增加区块版本，因此并发快照读者永远不会观察到部分更新的调色板。
     *
     * @return 上一个状态
     * @throws IndexOutOfBoundsException 如果 Y 位于尺寸之外
     */
    public BlockState setBlockState(int x, int y, int z, BlockState state) {
        Objects.requireNonNull(state, "state");
        requireY(y);
        BlockState previous = chunkStore.setBlockState(x, y, z, state);
        if (previous == state || previous.equals(state)) {
            return previous;
        }
        BlockPos position = null;
        if (previous.block() != state.block() && entityStore.hasBlockEntities()) {
            position = new BlockPos(x, y, z);
            entityStore.removeBlockEntityAt(position);
        }
        eventDispatch.refresh();
        boolean neighborFast = eventDispatch.neighborFast();
        boolean changedFast = eventDispatch.stateFast();
        boolean neighborListeners = eventDispatch.neighborSnapshot();
        boolean changedListeners = eventDispatch.stateSnapshot();
        if (neighborFast || changedFast || neighborListeners || changedListeners) {
            if ((neighborListeners || changedListeners) && position == null) {
                position = new BlockPos(x, y, z);
            }
            if (neighborFast || neighborListeners) {
                notifyNeighborChanges(x, y, z, position, state, neighborFast, neighborListeners);
            }
            if (changedFast) {
                eventDispatch.postFastStateChange(x, y, z, previous, state);
            }
            if (changedListeners) {
                eventDispatch.postStateChanged(position, previous, state);
            }
        }
        return previous;
    }

    private void notifyNeighborChanges(
            int x,
            int y,
            int z,
            BlockPos changed,
            BlockState state,
            boolean fastListeners,
            boolean snapshotListeners) {
        for (Direction direction : DIRECTIONS) {
            int neighborX = x + direction.stepX();
            int neighborY = y + direction.stepY();
            int neighborZ = z + direction.stepZ();
            if (!containsY(neighborY)) {
                continue;
            }
            ChunkHolder neighborHolder = chunkStore.holderAt(neighborX >> 4, neighborZ >> 4);
            if (neighborHolder == null || !neighborHolder.generated) {
                continue;
            }
            BlockState neighborState = neighborHolder.column.getBlockUnchecked(
                    neighborX & 15, neighborY - minY(), neighborZ & 15);
            if (fastListeners) {
                eventDispatch.postFastNeighborChange(
                        neighborX, neighborY, neighborZ, neighborState, x, y, z, state);
            }
            if (snapshotListeners) {
                eventDispatch.postNeighborSnapshot(
                        new BlockPos(neighborX, neighborY, neighborZ),
                        neighborState, changed, state);
            }
        }
    }

    /** 已缓存监听器-实体步骤事件的存在检查。 */
    public boolean hasEntityStepListeners() {
        return eventDispatch.hasEntityStepListeners();
    }

    /** 返回某个位置处的方块状态，而不生成区块；卸载时为空。 */
    public Optional<BlockState> getLoadedBlockState(BlockPos position) {
        Objects.requireNonNull(position, "position");
        return getLoadedBlockState(position.x(), position.y(), position.z());
    }

    /** {@link #getLoadedBlockState(BlockPos)} 的轻分配变体在卸载时返回空。 */
    public Optional<BlockState> getLoadedBlockState(int x, int y, int z) {
        return Optional.ofNullable(getLoadedBlockStateOrNull(x, y, z));
    }

    /** 已注册的流体绑定到 {@code block}，或者当方块不是已注册的流体时为空。 */
    public Optional<Fluid> fluidFor(Block block) {
        return fluidStates.fluidFor(block);
    }

    /**
     * 为混凝土方块状态构建流体状态。当方块不是液体或未绑定到已注册的 {@link Fluid} 时，返回空。
     */
    public Optional<FluidState> fluidStateFor(BlockState state) {
        return Optional.ofNullable(fluidStateOrNull(state));
    }

    /**
     * 缓存混凝土方块状态的流体状态，或当方块不是液体或没有注册 {@link Fluid} 时缓存 null。
     */
    public FluidState fluidStateOrNull(BlockState state) {
        return fluidStates.fluidStateOrNull(state);
    }

    /**
     * 在世界坐标处加载流体状态；当不存在、卸载、不是液体或未绑定到已注册的流体时为空。永远不会生成区块。
     */
    public Optional<FluidState> fluidAt(int x, int y, int z) {
        return Optional.ofNullable(fluidStateAtOrNull(x, y, z));
    }

    /**
     * 在世界坐标处加载流体状态，或在不存在、卸载、不是液体或未绑定到已注册的流体时为 null；永远不会生成。
     */
    public FluidState fluidStateAtOrNull(int x, int y, int z) {
        BlockState state = getLoadedBlockStateOrNull(x, y, z);
        return state == null ? null : fluidStateOrNull(state);
    }

    /** 在 {@code position} 加载流体状态；永远不会生成区块。 */
    public Optional<FluidState> fluidAt(BlockPos position) {
        Objects.requireNonNull(position, "position");
        return fluidAt(position.x(), position.y(), position.z());
    }

    /** 返回在世界坐标处加载的方块状态，或者当 Y 超出范围或已卸载时返回 null。 */
    public BlockState getLoadedBlockStateOrNull(int x, int y, int z) {
        return chunkStore.loadedBlockStateOrNull(x, y, z);
    }

    public BlockState setBlockState(BlockPos position, BlockState state) {
        Objects.requireNonNull(position, "position");
        return setBlockState(position.x(), position.y(), position.z(), state);
    }

    // ---------------------------------------------------------------- 实体

    /** 为此世界分配一个新的非负实体 id。 */
    public int allocateEntityId() {
        return entityStore.allocateEntityId();
    }

    /**
     * 按实体类型构造实体而不加入世界。优先查询类型位置对应的 {@link EntityFactory}，否则创建基础
     * {@link Entity}。调用者必须使用 {@link #allocateEntityId()} 或存档 id。
     */
    public Entity instantiateEntity(int id, EntityType type, dev.modvoxel.api.math.Vec3 position) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(position, "position");
        Registry<EntityType> entityTypes = registries.registry(Registries.ENTITY_TYPE);
        RegistryKey<EntityType> key = entityTypes.keyOf(type).orElse(null);
        if (key != null) {
            EntityFactory factory = registries.registry(EntityFactory.REGISTRY_TYPE)
                    .get(key.location())
                    .orElse(null);
            if (factory != null) {
                Entity created = factory.create(id, type, position);
                if (created == null) {
                    throw new IllegalStateException(
                            "Entity factory for '" + key.location() + "' returned null");
                }
                return created;
            }
        }
        if (key != null) {
            Entity specialty = dev.modvoxel.engine.entity.vehicle.VehicleFactory.createIfKnown(
                    id, type, position, key.location().path());
            if (specialty != null) {
                return specialty;
            }
        }
        if (key != null && "experience_orb".equals(key.location().path())) {
            return new ExperienceOrbEntity(id, type, position);
        }
        return new Entity(id, type, position);
    }

    /**
     * 分配 id、按工厂构造实体并加入世界，发布可取消的 {@link EntitySpawnEvent}。
     *
     * @return 新实体；生成被取消时为空
     */
    public Optional<Entity> spawnEntity(EntityType type, dev.modvoxel.api.math.Vec3 position) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(position, "position");
        int id = allocateEntityId();
        Entity entity = instantiateEntity(id, type, position);
        if (!addEntity(entity)) {
            return Optional.empty();
        }
        return Optional.of(entity);
    }

    /**
     * 将实体添加到世界，发布可取消的 {@link EntitySpawnEvent}。
     *
     * @return 如果添加了实体，则为 true；false 当监听器取消生成时
     * @throws IllegalStateException 如果具有相同 id 的实体已存在
     */
    public boolean addEntity(Entity entity) {
        return entityStore.addEntity(entity);
    }

    /**
     * 插入从存储恢复的实体，而不发布生成事件。
     *
     * @throws IllegalStateException 如果具有相同 id 的实体已存在
     */
    public void loadEntity(Entity entity) {
        entityStore.loadEntity(entity);
        events.post(new EntityLoadedEvent(this, entity));
    }

    public Optional<Entity> removeEntity(int entityId) {
        return entityStore.removeEntity(entityId);
    }

    /**
     * 读取存档后按乘客的 {@link Entity#VEHICLE_ID_KEY} 恢复乘坐关系。缺失或死亡的载具会清除关系；
     * 座位容量已满时跳过并清除，避免载入出非法状态。
     */
    public void restoreEntityRelationships() {
        for (Entity entity : new java.util.ArrayList<>(entityStore.entities())) {
            int vehicleId = entity.getInt(Entity.VEHICLE_ID_KEY, -1);
            if (vehicleId < 0) {
                continue;
            }
            Entity carrier = entityStore.entityOrNull(vehicleId);
            if (carrier == null || carrier == entity || carrier.isDead()
                    || !entity.startRiding(this, carrier, true)) {
                entity.removeData(Entity.VEHICLE_ID_KEY);
            }
        }
    }

    public Optional<Entity> entity(int entityId) {
        return entityStore.entity(entityId);
    }

    /** 热模拟路径的免分配实体查找；缺席时返回 null。 */
    public Entity entityOrNull(int entityId) {
        return entityStore.entityOrNull(entityId);
    }

    /**
     * 按生成顺序返回 {@code index} 处的实时实体。当实体集合未发生变异且与 {@link #entities()} 的迭代顺序匹配时，索引有效。
     */
    public Entity entityAt(int index) {
        return entityStore.entityAt(index);
    }

    /** 按生成顺序不可修改实时实体视图；在迭代过程中不要变异。 */
    public Collection<Entity> entities() {
        return entityStore.entities();
    }

    public int entityCount() {
        return entityStore.entityCount();
    }

    // ---------------------------------------------------------------- 方块实体

    public Optional<BlockEntity> getBlockEntity(BlockPos position) {
        return entityStore.getBlockEntity(position);
    }

    /**
     * 在某个位置创建并注册通用方块实体。
     *
     * @throws NoSuchElementException 如果方块实体类型未注册
     * @throws IndexOutOfBoundsException 如果位置的 Y 位于尺寸之外
     * @throws IllegalStateException 如果该位置已存在方块实体
     */
    public BlockEntity createBlockEntity(dev.modvoxel.api.ResourceLocation typeId, BlockPos position) {
        Objects.requireNonNull(typeId, "typeId");
        Objects.requireNonNull(position, "position");
        BlockEntity blockEntity = instantiateBlockEntity(typeId, position);
        setBlockEntity(blockEntity);
        return blockEntity;
    }

    /**
     * 为类型位置构造（不注册）方块实体，首先查询可选的 {@link BlockEntityFactory}注册表，然后回退到通用实例。
     */
    public BlockEntity instantiateBlockEntity(dev.modvoxel.api.ResourceLocation typeId, BlockPos position) {
        Objects.requireNonNull(typeId, "typeId");
        Objects.requireNonNull(position, "position");
        BlockEntityType type = registries.registry(Registries.BLOCK_ENTITY_TYPE).getOrThrow(typeId);
        return instantiateBlockEntity(type, position);
    }

    /** 为已解析类型构造（无需注册）方块实体。 */
    public BlockEntity instantiateBlockEntity(BlockEntityType type, BlockPos position) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(position, "position");
        requireY(position.y());
        Registry<BlockEntityType> blockEntityTypes = registries.registry(Registries.BLOCK_ENTITY_TYPE);
        RegistryKey<BlockEntityType> typeKey = blockEntityTypes.keyOf(type).orElse(null);
        if (typeKey != null) {
            BlockEntityFactory factory = registries.registry(BlockEntityFactory.REGISTRY_TYPE)
                    .get(typeKey.location())
                    .orElse(null);
            if (factory != null) {
                BlockEntity created = factory.create(type, position);
                if (created == null) {
                    throw new IllegalStateException(
                            "Block entity factory for '" + typeKey.location() + "' returned null");
                }
                return created;
            }
        }
        return new BlockEntity(type, position);
    }

    /** 为这个世界的冻结注册表懒惰地构建了经过验证的配方索引。 */
    public RecipeManager recipes() {
        if (recipes == null) {
            recipes = new RecipeManager(registries);
        }
        return recipes;
    }

    /**
     * 注册一个方块实体，包括模组子类。
     *
     * @throws IndexOutOfBoundsException 如果位置的 Y 位于尺寸之外
     * @throws IllegalStateException 如果该位置已存在方块实体
     */
    public void setBlockEntity(BlockEntity blockEntity) {
        entityStore.setBlockEntity(blockEntity);
    }

    public Optional<BlockEntity> removeBlockEntity(BlockPos position) {
        return entityStore.removeBlockEntity(position);
    }

    /** 插入顺序中方块实体的不可修改视图。 */
    public Collection<BlockEntity> blockEntities() {
        return entityStore.blockEntities();
    }

    public int blockEntityCount() {
        return entityStore.blockEntityCount();
    }

    // ---------------------------------------------------------------- 方块刻

    /**
     * 从现在开始安排方块刻{@code delayTicks}刻。仅当 {@code position} 处的方块到期时仍为 {@code expectedBlock} 时，事件才会触发；否则该条目将被默默丢弃。刻运行时安排的任务不会早于下一个刻运行。
     */
    public void scheduleBlockTick(BlockPos position, Block expectedBlock, long delayTicks) {
        scheduledTicks.schedule(this, position, expectedBlock, delayTicks);
    }

    public int pendingBlockTicks() {
        return scheduledTicks.pending();
    }

    /**
     * 使用世界的当前刻为一个加载位置触发确定性随机方块刻。这对于需要推进单个随机刻消费者而无需等待每个部分的随机选择的测试和模组服务非常有用。
     *
     * @return 加载位置并发布事件时的 true
     */
    public boolean triggerRandomTick(BlockPos position) {
        Objects.requireNonNull(position, "position");
        BlockState state = getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
        if (state == null) {
            return false;
        }
        if (eventDispatch.hasRandomTickListeners()) {
            eventDispatch.postRandomTick(position.x(), position.y(), position.z(), state, currentTick);
        }
        return true;
    }

    /**
     * 将世界推进到 {@code newTick}：处理预定的方块刻、刻刻方块实体、刻实体，并最终执行确定性随机方块刻监听器已订阅。
     *
     * @throws IllegalArgumentException 如果 {@code newTick} 不大于 {@link #currentTick()}
     */
    public void tick(long newTick) {
        if (newTick <= currentTick) {
            throw new IllegalArgumentException(
                    "World tick must advance forward; current=" + currentTick + ", requested=" + newTick);
        }
        long delta = newTick - currentTick;
        currentTick = newTick;
        if (gameRules.getBoolean("doDaylightCycle")) {
            timeOfDay = Math.floorMod(timeOfDay + delta, 24_000L);
        }
        if (gameRules.getBoolean("doWeatherCycle") && weatherTicksRemaining > 0) {
            weatherTicksRemaining = Math.max(0, weatherTicksRemaining - (int) Math.min(delta, Integer.MAX_VALUE));
            if (weatherTicksRemaining == 0) {
                weather = WeatherState.CLEAR;
            }
        }
        drainPendingChunkLoadEvents();
        processScheduledBlockTicks();
        tickBlockEntities();
        tickEntities();
        tickCramming();
        raids.tick();
        tickRandomBlocks();
        eventDispatch.postWorldTick(currentTick);
    }

    /** 按 maxEntityCramming 规则对同格过密实体施加周期性挤压伤害。 */
    private void tickCramming() {
        int limit = gameRules.getInt("maxEntityCramming");
        if (limit <= 0 || currentTick % 20L != 0L || entityStore.entityCount() <= limit) {
            return;
        }
        Map<Long, List<Entity>> buckets = new HashMap<>();
        for (Entity entity : new ArrayList<>(entityStore.entities())) {
            if (entity.isDead()) {
                continue;
            }
            long x = (long) Math.floor(entity.position().x());
            long y = (long) Math.floor(entity.position().y());
            long z = (long) Math.floor(entity.position().z());
            long key = (x << 42) ^ (y << 21) ^ (z & 0x1FFFFFL);
            buckets.computeIfAbsent(key, ignored -> new ArrayList<>()).add(entity);
        }
        for (List<Entity> bucket : buckets.values()) {
            if (bucket.size() <= limit) {
                continue;
            }
            for (Entity victim : bucket) {
                Combat.damage(
                        this,
                        victim,
                        DamageSource.of(DamageKind.GENERIC).bypassingInvulnerability(),
                        1.0);
            }
        }
    }

    private void drainPendingChunkLoadEvents() {
        ChunkColumn chunk;
        while ((chunk = pendingChunkLoadEvents.poll()) != null) {
            events.post(new ChunkLoadedEvent(this, chunk));
        }
    }

    void enqueueChunkLoaded(ChunkColumn chunk) {
        pendingChunkLoadEvents.add(Objects.requireNonNull(chunk, "chunk"));
    }

    private void processScheduledBlockTicks() {
        scheduledTicks.processDue(this, eventDispatch);
    }

    private void tickBlockEntities() {
        entityStore.tickBlockEntities(currentTick, eventDispatch);
    }

    private void tickEntities() {
        entityStore.tickEntities(currentTick);
    }

    private void tickRandomBlocks() {
        randomTicks.tick(currentTick, eventDispatch);
    }


    void requireY(int y) {
        if (!containsY(y)) {
            throw new IndexOutOfBoundsException(
                    "Y " + y + " is outside world bounds [" + minY() + ", " + maxYExclusive() + ")");
        }
    }
}
