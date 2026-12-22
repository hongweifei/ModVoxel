package dev.modvoxel.engine.world;

import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.BlockEntityTickEvent;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntitySpawnEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 世界-线程限制的实体和方块-实体存储加上确定性的每刻迭代。
 *
 * <p>{@link World} 的引擎内部合作者。映射保留插入/生成顺序，公开实时不可修改的集合视图以实现兼容性，并迭代可重用的快照缓冲区，因此实体删除或生成在刻期间永远不会干扰当前传递。</p>
 */
final class WorldEntityStore {

    private final World world;
    private final Map<Integer, Entity> entities = new LinkedHashMap<>();
    private final ArrayList<Entity> entityList = new ArrayList<>();
    private final Collection<Entity> entityView = Collections.unmodifiableCollection(entities.values());
    private final Map<BlockPos, BlockEntity> blockEntities = new LinkedHashMap<>();
    private final Collection<BlockEntity> blockEntityView =
            Collections.unmodifiableCollection(blockEntities.values());
    private final ArrayList<Entity> entityTickBuffer = new ArrayList<>();
    private final ArrayList<BlockEntity> blockEntityTickBuffer = new ArrayList<>();
    private int nextEntityId = 1;

    WorldEntityStore(World world) {
        this.world = Objects.requireNonNull(world, "world");
    }

    // ---------------------------------------------------------------- 实体

    int allocateEntityId() {
        while (entities.containsKey(nextEntityId)) {
            nextEntityId = Math.incrementExact(nextEntityId);
        }
        int id = nextEntityId;
        nextEntityId = Math.incrementExact(nextEntityId);
        return id;
    }

    boolean addEntity(Entity entity) {
        Objects.requireNonNull(entity, "entity");
        if (entities.containsKey(entity.id())) {
            throw new IllegalStateException("Entity id " + entity.id() + " is already present in this world");
        }
        EntitySpawnEvent event = new EntitySpawnEvent(world, entity);
        world.events().post(event);
        if (event.isCanceled()) {
            return false;
        }
        entities.put(entity.id(), entity);
        entityList.add(entity);
        nextEntityId = Math.max(nextEntityId, entity.id() + 1);
        return true;
    }

    void loadEntity(Entity entity) {
        Objects.requireNonNull(entity, "entity");
        if (entities.containsKey(entity.id())) {
            throw new IllegalStateException("Duplicate entity id " + entity.id() + " in world");
        }
        entities.put(entity.id(), entity);
        entityList.add(entity);
        nextEntityId = Math.max(nextEntityId, entity.id() + 1);
    }

    Optional<Entity> removeEntity(int entityId) {
        Entity removed = entities.remove(entityId);
        if (removed != null) {
            entityList.remove(removed);
            removed.onEntityRemoved(world);
        }
        return Optional.ofNullable(removed);
    }

    Optional<Entity> entity(int entityId) {
        return Optional.ofNullable(entities.get(entityId));
    }

    Entity entityOrNull(int entityId) {
        return entities.get(entityId);
    }

    Entity entityAt(int index) {
        return entityList.get(index);
    }

    Collection<Entity> entities() {
        return entityView;
    }

    int entityCount() {
        return entities.size();
    }

    void tickEntities(long currentTick) {
        if (entities.isEmpty()) {
            return;
        }
        ArrayList<Entity> snapshot = entityTickBuffer;
        snapshot.clear();
        snapshot.addAll(entities.values());
        for (int i = 0; i < snapshot.size(); i++) {
            Entity entity = snapshot.get(i);
            if (entities.get(entity.id()) != entity || entity.isDead()) {
                continue;
            }
            entity.tick(world, currentTick);
        }
    }

    // ---------------------------------------------------------------- 方块实体

    Optional<BlockEntity> getBlockEntity(BlockPos position) {
        Objects.requireNonNull(position, "position");
        return Optional.ofNullable(blockEntities.get(position));
    }

    void setBlockEntity(BlockEntity blockEntity) {
        Objects.requireNonNull(blockEntity, "blockEntity");
        BlockPos position = blockEntity.position();
        world.requireY(position.y());
        if (blockEntities.putIfAbsent(position, blockEntity) != null) {
            throw new IllegalStateException("A block entity already exists at " + position);
        }
    }

    Optional<BlockEntity> removeBlockEntity(BlockPos position) {
        Objects.requireNonNull(position, "position");
        return Optional.ofNullable(blockEntities.remove(position));
    }

    void removeBlockEntityAt(BlockPos position) {
        blockEntities.remove(position);
    }

    boolean hasBlockEntities() {
        return !blockEntities.isEmpty();
    }

    Collection<BlockEntity> blockEntities() {
        return blockEntityView;
    }

    int blockEntityCount() {
        return blockEntities.size();
    }

    void tickBlockEntities(long currentTick, WorldEventDispatch dispatch) {
        if (blockEntities.isEmpty()) {
            return;
        }
        ArrayList<BlockEntity> snapshot = blockEntityTickBuffer;
        snapshot.clear();
        snapshot.addAll(blockEntities.values());
        for (int i = 0; i < snapshot.size(); i++) {
            BlockEntity blockEntity = snapshot.get(i);
            if (blockEntities.get(blockEntity.position()) != blockEntity) {
                continue;
            }
            if (!blockEntity.type().settings().ticking()) {
                continue;
            }
            blockEntity.tick(world, currentTick);
            if (blockEntities.get(blockEntity.position()) == blockEntity
                    && dispatch.hasBlockEntityTickListeners()) {
                world.events().post(new BlockEntityTickEvent(world, blockEntity));
            }
        }
    }
}
