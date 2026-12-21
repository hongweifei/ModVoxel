package dev.modvoxel.client.render;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.world.TerrainVertexSink;
import dev.modvoxel.client.world.VoxelMesher;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.mesh.ChunkMesh;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 为 {@link World} 中的实体构建动态盒子模型。实体姿势/身体几何被委托给 {@link EntityMeshGeometry}；这个类拥有世界遍历、距离剔除、图集精灵分辨率和可重用的输出接收端。
 *
 * <p>输出使用 {@link VoxelMesher#LAYOUT}，因此它通过现有地形管线和 {@code FrameSession.drawOpaque/drawTranslucent} 进行渲染。构建器不是线程安全的，并且在调用之间重用 CPU scrap 缓冲区；GPU 缓冲区池化属于 {@link SceneRenderer}。</p>
 */
public final class EntityMeshBuilder {

    public static final float DEFAULT_MAX_DISTANCE = 128.0f;
    private static final ResourceLocation FALLBACK_ENTITY_ID = ResourceLocation.of("modvoxel", "entity");

    private static final class TypeVisual {
        private final String path;
        private final AtlasSprite entitySprite;
        private final AtlasSprite itemSprite;

        private TypeVisual(String path, AtlasSprite entitySprite, AtlasSprite itemSprite) {
            this.path = path;
            this.entitySprite = entitySprite;
            this.itemSprite = itemSprite;
        }
    }

    private final TerrainVertexSink opaque = new TerrainVertexSink();
    private final TerrainVertexSink translucent = new TerrainVertexSink();
    private final EntityMeshGeometry geometry = new EntityMeshGeometry();
    private final Map<EntityType, TypeVisual> typeVisuals = new IdentityHashMap<>();
    private final Map<Item, AtlasSprite> itemSprites = new IdentityHashMap<>();
    private ProceduralAtlas cachedAtlas;
    private long lastInputSignature;
    private boolean hasInputSignature;

    /** 为 {@code world} 中的所有实体构建实体几何图形（确定性，无距离剔除）。 */
    public ChunkMesh build(World world, ProceduralAtlas atlas) {
        return build(world, atlas, null, DEFAULT_MAX_DISTANCE);
    }

    /** 在 {@code cameraPosition} 的 {@code maxDistance} 内构建实体的实体几何图形。 */
    public ChunkMesh build(World world, ProceduralAtlas atlas, Vec3 cameraPosition) {
        return build(world, atlas, cameraPosition, DEFAULT_MAX_DISTANCE);
    }

    /**
     * 在 {@code world} 中为实体构建实体几何体，可选择按距 {@code cameraPosition} 的距离进行剔除。其类型没有匹配的图集精灵的实体将被跳过，因此在没有实体精灵的情况下生成的较旧的图集仍保持兼容。
     */
    public ChunkMesh build(
            World world,
            ProceduralAtlas atlas,
            Vec3 cameraPosition,
            float maxDistance) {
        validate(world, atlas, maxDistance);
        buildInto(world, atlas, cameraPosition, maxDistance);
        return new ChunkMesh(opaque.toMeshData(), translucent.toMeshData());
    }

    /**
     * 当世界/实体视觉状态更改时，将实体几何体重建到可重复使用的接收端中。当先前的原始几何图形仍然有效时，返回 false。
     */
    public boolean updateRaw(
            World world,
            ProceduralAtlas atlas,
            Vec3 cameraPosition,
            float maxDistance) {
        validate(world, atlas, maxDistance);
        long signature = inputSignature(world, atlas, cameraPosition, maxDistance);
        if (hasInputSignature && signature == lastInputSignature) {
            return false;
        }
        buildInto(world, atlas, cameraPosition, maxDistance);
        lastInputSignature = signature;
        hasInputSignature = true;
        return true;
    }

    /** 将实体几何体重建到可重复使用的接收端中，而不分配快照副本。 */
    public void buildRaw(
            World world,
            ProceduralAtlas atlas,
            Vec3 cameraPosition,
            float maxDistance) {
        validate(world, atlas, maxDistance);
        buildInto(world, atlas, cameraPosition, maxDistance);
    }

    private static void validate(World world, ProceduralAtlas atlas, float maxDistance) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(atlas, "atlas");
        if (!(maxDistance > 0.0f) || !Float.isFinite(maxDistance)) {
            throw new IllegalArgumentException("maxDistance must be finite and positive");
        }
    }

    private long inputSignature(
            World world,
            ProceduralAtlas atlas,
            Vec3 cameraPosition,
            float maxDistance) {
        long hash = 0xCBF29CE484222325L;
        hash = mix(hash, System.identityHashCode(atlas));
        hash = mix(hash, world.entityCount());
        hash = mix(hash, world.currentTick());
        hash = mix(hash, Float.floatToIntBits(maxDistance));
        if (cameraPosition != null) {
            hash = mix(hash, Double.doubleToLongBits(cameraPosition.x()));
            hash = mix(hash, Double.doubleToLongBits(cameraPosition.y()));
            hash = mix(hash, Double.doubleToLongBits(cameraPosition.z()));
        }
        for (Entity entity : world.entities()) {
            hash = hashEntity(hash, entity);
        }
        return hash;
    }

    private static long hashEntity(long hash, Entity entity) {
        if (entity == null) {
            return mix(hash, 0x9E3779B97F4A7C15L);
        }
        hash = mix(hash, entity.id());
        hash = mix(hash, System.identityHashCode(entity.type()));
        Vec3 position = entity.position();
        Vec3 velocity = entity.velocity();
        hash = mix(hash, Double.doubleToLongBits(position.x()));
        hash = mix(hash, Double.doubleToLongBits(position.y()));
        hash = mix(hash, Double.doubleToLongBits(position.z()));
        hash = mix(hash, Double.doubleToLongBits(velocity.x()));
        hash = mix(hash, Double.doubleToLongBits(velocity.y()));
        hash = mix(hash, Double.doubleToLongBits(velocity.z()));
        hash = mix(hash, Float.floatToIntBits(entity.yaw()));
        hash = mix(hash, Float.floatToIntBits(entity.pitch()));
        hash = mix(hash, entity.isDead() ? 1 : 0);
        hash = mix(hash, entity.invulnerabilityTicks());
        hash = mix(hash, entity.targetEntityId());
        for (ResourceLocation flag : entity.visualFlags()) {
            hash = mix(hash, flag.hashCode());
        }
        if (entity instanceof ItemEntity itemEntity) {
            ItemStack stack = itemEntity.stack();
            hash = mix(hash, System.identityHashCode(stack.item()));
            hash = mix(hash, stack.count());
        }
        return hash;
    }

    private static long mix(long hash, long value) {
        return (hash ^ value) * 0x100000001B3L;
    }

    private void buildInto(
            World world,
            ProceduralAtlas atlas,
            Vec3 cameraPosition,
            float maxDistance) {
        opaque.reset();
        translucent.reset();
        if (world.entityCount() == 0) {
            return;
        }
        if (cachedAtlas != atlas) {
            cachedAtlas = atlas;
            typeVisuals.clear();
            itemSprites.clear();
        }
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        long tick = world.currentTick();
        double maxDistanceSquared = (double) maxDistance * maxDistance;
        for (Entity entity : world.entities()) {
            if (entity == null) {
                continue;
            }
            if (!withinDistance(entity.position(), cameraPosition, maxDistanceSquared)) {
                continue;
            }
            TypeVisual typeVisual = resolveTypeVisual(entity, atlas, types);
            String path = typeVisual.path;
            AtlasSprite sprite;
            boolean itemVisual;
            if (entity instanceof ItemEntity itemEntity) {
                itemVisual = true;
                sprite = resolveItemSprite(itemEntity, atlas, items, typeVisual.entitySprite);
            } else {
                AtlasSprite itemSprite = typeVisual.itemSprite;
                itemVisual = itemSprite != null && (typeVisual.entitySprite == null || path.contains("item"));
                sprite = itemVisual ? itemSprite : typeVisual.entitySprite;
            }
            if (sprite == null) {
                continue;
            }
            geometry.emitEntity(opaque, translucent, entity, path, sprite, itemVisual, tick);
        }
    }

    private static boolean withinDistance(Vec3 position, Vec3 cameraPosition, double maxDistanceSquared) {
        if (cameraPosition == null) {
            return true;
        }
        double dx = position.x() - cameraPosition.x();
        double dy = position.y() - cameraPosition.y();
        double dz = position.z() - cameraPosition.z();
        return dx * dx + dy * dy + dz * dz <= maxDistanceSquared;
    }

    private TypeVisual resolveTypeVisual(
            Entity entity, ProceduralAtlas atlas, Registry<EntityType> types) {
        TypeVisual typeVisual = typeVisuals.get(entity.type());
        if (typeVisual != null) {
            return typeVisual;
        }
        ResourceLocation typeId = types.keyOf(entity.type())
                .map(key -> key.location())
                .orElse(FALLBACK_ENTITY_ID);
        String path = typeId.path().toLowerCase(Locale.ROOT);
        AtlasSprite entitySprite = atlas.findEntitySprite(typeId).orElse(null);
        AtlasSprite itemSprite = atlas.findItemSprite(typeId).orElse(null);
        typeVisual = new TypeVisual(path, entitySprite, itemSprite);
        typeVisuals.put(entity.type(), typeVisual);
        return typeVisual;
    }

    private AtlasSprite resolveItemSprite(
            ItemEntity itemEntity,
            ProceduralAtlas atlas,
            Registry<Item> items,
            AtlasSprite fallback) {
        Item stackItem = itemEntity.stack().item();
        if (itemSprites.containsKey(stackItem)) {
            AtlasSprite stackSprite = itemSprites.get(stackItem);
            return stackSprite != null ? stackSprite : fallback;
        }
        ResourceLocation stackItemId = items.keyOf(stackItem)
                .map(key -> key.location())
                .orElse(null);
        AtlasSprite stackSprite = stackItemId == null
                ? null
                : atlas.findItemSprite(stackItemId).orElse(null);
        itemSprites.put(stackItem, stackSprite);
        return stackSprite != null ? stackSprite : fallback;
    }

    public int opaqueVertexCount() {
        return opaque.vertexCount();
    }

    public int opaqueIndexCount() {
        return opaque.indexCount();
    }

    public float[] opaqueVertexDataUnsafe() {
        return opaque.vertexDataUnsafe();
    }

    public int[] opaqueIndexDataUnsafe() {
        return opaque.indexDataUnsafe();
    }

    public int translucentVertexCount() {
        return translucent.vertexCount();
    }

    public int translucentIndexCount() {
        return translucent.indexCount();
    }

    public float[] translucentVertexDataUnsafe() {
        return translucent.vertexDataUnsafe();
    }

    public int[] translucentIndexDataUnsafe() {
        return translucent.indexDataUnsafe();
    }
}
