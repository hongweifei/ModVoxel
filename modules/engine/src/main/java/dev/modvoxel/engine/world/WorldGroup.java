package dev.modvoxel.engine.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.portal.PortalService;
import dev.modvoxel.engine.worldgen.WorldGenerationPipeline;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

/**
 * 多维度世界组。所有维度共享同一冻结注册表集、事件总线、生成管线与种子；
 * 每个维度拥有独立的 {@link World} 区块/实体/方块实体存储。
 *
 * <p>传送门服务通过 {@link #portals()} 访问，按需创建目标维度并在维度间迁移实体。</p>
 */
public final class WorldGroup {

    private final RegistryAccess registries;
    private final EventBus events;
    private final WorldGenerationPipeline pipeline;
    private final long seed;
    private final Map<ResourceLocation, World> worlds = new LinkedHashMap<>();
    private final PortalService portals;

    public WorldGroup(
            RegistryAccess registries,
            EventBus events,
            WorldGenerationPipeline pipeline,
            long seed) {
        this.registries = Objects.requireNonNull(registries, "registries");
        this.events = Objects.requireNonNull(events, "events");
        this.pipeline = Objects.requireNonNull(pipeline, "pipeline");
        this.seed = seed;
        this.portals = new PortalService(this);
    }

    public RegistryAccess registries() {
        return registries;
    }

    public EventBus events() {
        return events;
    }

    public WorldGenerationPipeline pipeline() {
        return pipeline;
    }

    public long seed() {
        return seed;
    }

    public PortalService portals() {
        return portals;
    }

    /** 返回已创建的指定维度世界，不存在时按组种子创建。 */
    public synchronized World createWorld(ResourceLocation dimensionId) {
        Objects.requireNonNull(dimensionId, "dimensionId");
        World existing = worlds.get(dimensionId);
        if (existing != null) {
            return existing;
        }
        World created = new World(new WorldSettings(dimensionId, seed), registries, events, pipeline);
        worlds.put(dimensionId, created);
        return created;
    }

    /** 注册已经由存储或其他流程创建的维度世界。 */
    public synchronized void addWorld(World world) {
        Objects.requireNonNull(world, "world");
        if (world.seed() != seed) {
            throw new IllegalArgumentException(
                    "World dimension " + world.settings().dimensionId() + " seed " + world.seed()
                            + " does not match group seed " + seed);
        }
        ResourceLocation dimensionId = world.settings().dimensionId();
        if (worlds.putIfAbsent(dimensionId, world) != null) {
            throw new IllegalStateException("Dimension " + dimensionId + " is already present in world group");
        }
    }

    /** 返回指定维度世界；不存在时抛出。 */
    public synchronized World world(ResourceLocation dimensionId) {
        Objects.requireNonNull(dimensionId, "dimensionId");
        World world = worlds.get(dimensionId);
        if (world == null) {
            throw new NoSuchElementException("Dimension " + dimensionId + " is not created in world group");
        }
        return world;
    }

    /** 返回指定维度世界，不存在时为空。 */
    public synchronized Optional<World> findWorld(ResourceLocation dimensionId) {
        Objects.requireNonNull(dimensionId, "dimensionId");
        return Optional.ofNullable(worlds.get(dimensionId));
    }

    /** 返回当前已创建维度的不可变快照。 */
    public synchronized Map<ResourceLocation, World> worlds() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(worlds));
    }

    /** 按给定逻辑刻推进所有维度世界；已经达到或超过目标刻的世界被跳过。 */
    public synchronized void tick(long logicalTick) {
        for (World world : worlds.values()) {
            if (logicalTick > world.currentTick()) {
                world.tick(logicalTick);
            }
        }
    }
}
