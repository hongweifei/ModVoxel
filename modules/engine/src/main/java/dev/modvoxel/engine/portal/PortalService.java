package dev.modvoxel.engine.portal;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldGroup;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 跨维度传送门服务。负责传送链接匹配、坐标缩放、目标安全落点、返回传送门构建、
 * 实体跨维度迁移以及传送冷却检查。
 */
public final class PortalService {

    /** 一次成功传送的结果，便于调用方同步客户端或记录状态。 */
    public record TravelResult(
            ResourceLocation sourceDimension,
            ResourceLocation targetDimension,
            BlockPos landing,
            PortalLink link) {
    }

    private final WorldGroup group;

    public PortalService(WorldGroup group) {
        this.group = Objects.requireNonNull(group, "group");
    }

    /** 按世界、维度和传送门方块查找适用的传送链接。 */
    public Optional<PortalLink> findLink(World world, BlockPos portalPosition) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(portalPosition, "portalPosition");
        if (!world.containsY(portalPosition.y())) {
            return Optional.empty();
        }
        BlockState state = world.getBlockState(portalPosition);
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        ResourceLocation blockId = blocks.keyOf(state.block()).map(key -> key.location()).orElse(null);
        if (blockId == null) {
            return Optional.empty();
        }
        return findLink(world.settings().dimensionId(), blockId);
    }

    /** 查找从指定源维度和传送门方块触发的链接。 */
    public Optional<PortalLink> findLink(ResourceLocation sourceDimension, ResourceLocation portalBlock) {
        Registry<PortalLink> links = group.registries().registry(PortalLink.REGISTRY_TYPE);
        List<ResourceLocation> keys = new ArrayList<>(links.locations());
        keys.sort(Comparator.naturalOrder());
        for (ResourceLocation key : keys) {
            PortalLink link = links.getOrThrow(key);
            if (link.sourceDimension().equals(sourceDimension) && link.portalBlock().equals(portalBlock)) {
                return Optional.of(link);
            }
        }
        return Optional.empty();
    }

    /** 查找目标维度中用于返回源维度的链接。 */
    public Optional<PortalLink> findReturnLink(World targetWorld, PortalLink incoming) {
        Registry<PortalLink> links = group.registries().registry(PortalLink.REGISTRY_TYPE);
        List<ResourceLocation> keys = new ArrayList<>(links.locations());
        keys.sort(Comparator.naturalOrder());
        PortalLink fallback = null;
        for (ResourceLocation key : keys) {
            PortalLink candidate = links.getOrThrow(key);
            if (!candidate.sourceDimension().equals(targetWorld.settings().dimensionId())
                    || !candidate.targetDimension().equals(incoming.sourceDimension())) {
                continue;
            }
            if (candidate.portalBlock().equals(incoming.portalBlock())) {
                return Optional.of(candidate);
            }
            if (fallback == null) {
                fallback = candidate;
            }
        }
        return Optional.ofNullable(fallback);
    }

    /**
     * 尝试把实体送入传送门。冷却中、已死亡或目标链接不存在时返回空。
     */
    public Optional<TravelResult> travel(Entity entity, PortalLink link) {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(link, "link");
        if (entity.isDead() || entity.portalCooldownTicks() > 0) {
            return Optional.empty();
        }
        World source = group.world(link.sourceDimension());
        if (source.entityOrNull(entity.id()) != entity) {
            throw new IllegalArgumentException(
                    "Entity " + entity.id() + " is not present in source dimension " + link.sourceDimension());
        }
        World target = group.createWorld(link.targetDimension());
        double scaledX = entity.position().x() * link.coordinateMultiplier();
        double scaledZ = entity.position().z() * link.coordinateMultiplier();
        double scaledY = entity.position().y();
        PortalLink returnLink = findReturnLink(target, link).orElse(null);
        ResourceLocation targetPortalBlock = returnLink == null ? link.portalBlock() : returnLink.portalBlock();
        ResourceLocation targetFrameBlock = returnLink == null ? link.frameBlock() : returnLink.frameBlock();

        BlockPos landing = null;
        Optional<BlockPos> existing = PortalBuilder.findPortalNear(
                target, scaledX, scaledY, scaledZ, link.searchRadius(), targetPortalBlock);
        if (existing.isPresent()) {
            landing = existing.get();
        } else {
            Optional<BlockPos> safe = findSafeLanding(target, scaledX, scaledY, scaledZ, 2);
            BlockPos bottom;
            if (safe.isPresent()) {
                bottom = safe.get();
            } else {
                bottom = buildFallbackPlatform(target, scaledX, scaledY, scaledZ, targetFrameBlock);
            }
            if (returnLink != null && returnLink.buildReturnPortal()) {
                try {
                    PortalBuilder.buildPortal(target, bottom, true, targetFrameBlock, targetPortalBlock);
                    landing = bottom;
                } catch (RuntimeException failure) {
                    landing = bottom;
                }
            } else {
                landing = bottom;
            }
        }

        BlockPos previous = BlockPos.ORIGIN;
        var oldPosition = entity.position();
        if (!source.removeEntity(entity.id()).isPresent()) {
            throw new IllegalStateException("Failed to remove entity " + entity.id() + " from source dimension");
        }
        entity.setPosition(new dev.modvoxel.api.math.Vec3(landing.x() + 0.5, landing.y(), landing.z() + 0.5));
        entity.setOnGround(false);
        try {
            boolean added = target.addEntity(entity);
            if (!added) {
                entity.setPosition(oldPosition);
                source.addEntity(entity);
                return Optional.empty();
            }
        } catch (RuntimeException failure) {
            entity.setPosition(oldPosition);
            source.addEntity(entity);
            throw failure;
        }
        entity.setPortalCooldownTicks(link.cooldownTicks());
        return Optional.of(new TravelResult(
                link.sourceDimension(), link.targetDimension(), landing, link));
    }

    /** 检查实体脚部所在的传送门方块并在允许时完成传送。 */
    public Optional<TravelResult> checkPortal(World source, Entity entity) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(entity, "entity");
        int x = (int) Math.floor(entity.position().x());
        int y = (int) Math.floor(entity.position().y() + 0.1);
        int z = (int) Math.floor(entity.position().z());
        if (!source.containsY(y)) {
            return Optional.empty();
        }
        BlockPos portalBlock = new BlockPos(x, y, z);
        Optional<PortalLink> link = findLink(source, portalBlock);
        return link.flatMap(value -> travel(entity, value));
    }

    /** 按确定性环形搜索安全落点：下方为固体地面，身体两格为可通行非液体空间。 */
    private static Optional<BlockPos> findSafeLanding(World world, double tx, double ty, double tz, int radius) {
        int baseX = (int) Math.floor(tx);
        int baseZ = (int) Math.floor(tz);
        int startY = Math.max(world.minY() + 2,
                Math.min(world.maxYExclusive() - 3, (int) Math.floor(ty)));
        for (int ring = 0; ring <= radius; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    int x = baseX + dx;
                    int z = baseZ + dz;
                    int lower = Math.max(world.minY() + 2, startY - 96);
                    for (int y = startY; y >= lower; y--) {
                        if (isSafeColumn(world, x, y, z)) {
                            return Optional.of(new BlockPos(x, y, z));
                        }
                    }
                    int upper = Math.min(world.maxYExclusive() - 3, startY + 96);
                    for (int y = startY + 1; y <= upper; y++) {
                        if (isSafeColumn(world, x, y, z)) {
                            return Optional.of(new BlockPos(x, y, z));
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static boolean isSafeColumn(World world, int x, int y, int z) {
        if (!world.containsY(y) || !world.containsY(y + 1) || !world.containsY(y - 1)) {
            return false;
        }
        BlockState floor = world.getBlockState(x, y - 1, z);
        BlockState feet = world.getBlockState(x, y, z);
        BlockState head = world.getBlockState(x, y + 1, z);
        return isFloor(floor) && isPassable(feet) && isPassable(head);
    }

    private static boolean isFloor(BlockState state) {
        return state.block().settings().solid() && !state.block().settings().liquid();
    }

    private static boolean isPassable(BlockState state) {
        return !state.block().settings().solid() && !state.block().settings().liquid();
    }

    private static BlockPos buildFallbackPlatform(
            World world, double tx, double ty, double tz, ResourceLocation frameBlockId) {
        DimensionSettings dimension = world.dimension().settings();
        int centerX = (int) Math.floor(tx);
        int centerZ = (int) Math.floor(tz);
        int platformY = Math.max(world.minY() + 3,
                Math.min(world.maxYExclusive() - 8, (int) Math.floor(ty)));
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Block platformBlock = blocks.get(frameBlockId)
                .or(() -> blocks.get(dimension.baseBlock()))
                .orElseThrow(() -> new IllegalStateException("No platform block available for portal landing"));
        for (int dx = -2; dx <= 3; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = centerX + dx;
                int z = centerZ + dz;
                if (world.containsY(platformY - 1)) {
                    world.setBlockState(x, platformY - 1, z, platformBlock.defaultState());
                }
                for (int y = platformY; y <= platformY + 4; y++) {
                    if (world.containsY(y)) {
                        world.setBlockState(x, y, z, world.emptyState());
                    }
                }
            }
        }
        return new BlockPos(centerX - 1, platformY, centerZ);
    }
}
