package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.loot.LootTableRoller;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 根据已注册的 {@link StructurePlacement} 与 {@link StructureTemplate} 在区块生成完成后确定性放置结构。
 *
 * <p>每个区块只读取已冻结的注册表与纯函数地形高度，不会为了寻找邻接结构而强制生成其他区块。
 * 结构跨越区块边界时，每个区块只负责裁剪写入自己的方块、容器和实体标记，因此加载顺序不影响结果。
 * 结构容器使用 {@link LootTableRoller} 和确定性随机数填充；结构实体按区块内标记生成。</p>
 */
public final class StructureGenerator {

    /** 模板中表示“清除为空方块”的哨兵 id，由世界当前维度的空方块解析。 */
    public static final ResourceLocation AIR = ResourceLocation.of("modvoxel", "air");

    private StructureGenerator() {
    }

    /**
     * 为给定区块放置所有匹配的结构片段。该方法可重复调用但同一世界同一区块通常只调用一次。
     */
    public static void generate(World world, ChunkColumn chunk) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(chunk, "chunk");
        Registry<StructurePlacement> placements = world.registries().registry(StructurePlacement.REGISTRY_TYPE);
        Registry<StructureTemplate> templates = world.registries().registry(StructureTemplate.REGISTRY_TYPE);
        if (placements.isEmpty() || templates.isEmpty()) {
            return;
        }

        List<PlacementEntry> entries = new ArrayList<>();
        for (var key : placements.keys()) {
            StructurePlacement placement = placements.getOrThrow(key);
            StructureTemplate template = templates.get(placement.template()).orElse(null);
            if (template == null) {
                continue;
            }
            if (!placement.allowsDimension(world.settings().dimensionId())) {
                continue;
            }
            entries.add(new PlacementEntry(key.location(), placement, template));
        }
        if (entries.isEmpty()) {
            return;
        }
        entries.sort(Comparator.comparing(entry -> entry.id().toString()));

        Map<GridKey, List<PlacementEntry>> groups = new LinkedHashMap<>();
        for (PlacementEntry entry : entries) {
            GridKey key = new GridKey(entry.placement().spacing(), entry.placement().separation());
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(entry);
        }

        TerrainShape shape = TerrainShape.forWorld(world);
        DimensionTerrainGenerator dedicated = DimensionTerrainGenerator.find(world).orElse(null);
        Registry<Biome> biomes = world.registries().registry(Registries.BIOME);
        for (Map.Entry<GridKey, List<PlacementEntry>> group : groups.entrySet()) {
            GridKey grid = group.getKey();
            List<PlacementEntry> candidates = group.getValue();
            int cellRadius = maxCellRadius(candidates);
            int minCellX = Math.floorDiv(chunk.chunkX(), grid.spacing()) - cellRadius;
            int maxCellX = Math.floorDiv(chunk.chunkX(), grid.spacing()) + cellRadius;
            int minCellZ = Math.floorDiv(chunk.chunkZ(), grid.spacing()) - cellRadius;
            int maxCellZ = Math.floorDiv(chunk.chunkZ(), grid.spacing()) + cellRadius;
            for (int cellX = minCellX; cellX <= maxCellX; cellX++) {
                for (int cellZ = minCellZ; cellZ <= maxCellZ; cellZ++) {
                    long cellHash = DeterministicRandom.mix(
                            world.seed()
                                    ^ ((long) cellX * 0x9E3779B97F4A7C15L)
                                    ^ ((long) cellZ * 0xC2B2AE3D27D4EB4FL)
                                    ^ 0x51A7E5EEDL);
                    int chosenIndex = Math.floorMod((int) (cellHash ^ (cellHash >>> 32)), candidates.size());
                    for (int attempt = 0; attempt < candidates.size(); attempt++) {
                        PlacementEntry entry = candidates.get((chosenIndex + attempt) % candidates.size());
                        if (!entry.placement().allowsDimension(world.settings().dimensionId())) {
                            continue;
                        }
                        StructureTemplate template = entry.template();
                        long saltHash = DeterministicRandom.mix(cellHash ^ entry.placement().salt());
                        int originChunkX = cellX * grid.spacing() + grid.separation()
                                + Math.floorMod((int) (saltHash ^ (saltHash >>> 32)),
                                grid.spacing() - grid.separation() * 2);
                        int originChunkZ = cellZ * grid.spacing() + grid.separation()
                                + Math.floorMod((int) ((saltHash >>> 16) ^ (saltHash >>> 43)),
                                grid.spacing() - grid.separation() * 2);
                        int originX = originChunkX * 16 + (int) (saltHash & 15L);
                        int originZ = originChunkZ * 16 + (int) ((saltHash >>> 8) & 15L);
                        Biome biome = world.biomeAt(originX, originZ);
                        ResourceLocation biomeId = biomes.keyOf(biome).map(key -> key.location()).orElse(null);
                        if (biomeId == null || !entry.placement().allowsBiome(biomeId)) {
                            continue;
                        }
                        int groundY = dedicated != null
                                ? dedicated.surfaceY(world, originX, originZ)
                                : shape.surfaceY(originX, originZ);
                        if (groundY < world.minY() + 1 || groundY >= world.maxYExclusive()) {
                            continue;
                        }
                        boolean belowSea = world.dimension().settings().fluidBlock() != null
                                && groundY <= world.dimension().settings().seaLevel();
                        if (entry.placement().underwater() != belowSea) {
                            continue;
                        }
                        int rotation = Math.floorMod((int) (saltHash >>> 24), 4);
                        if (!overlapsChunk(template, rotation, originX, originZ, chunk)) {
                            continue;
                        }
                        place(world, chunk, entry, template, rotation, originX, groundY, originZ,
                                DeterministicRandom.mix(saltHash ^ 0xD1B54A32D192ED03L));
                        break;
                    }
                }
            }
        }
    }

    private static int maxCellRadius(List<PlacementEntry> entries) {
        int maxExtent = 0;
        for (PlacementEntry entry : entries) {
            StructureTemplate template = entry.template();
            maxExtent = Math.max(maxExtent, Math.max(template.sizeX(), template.sizeZ()));
        }
        return Math.max(1, (maxExtent + 15) / 16 + 1);
    }

    private static boolean overlapsChunk(
            StructureTemplate template, int rotation, int originX, int originZ, ChunkColumn chunk) {
        int[] bounds = rotatedBounds(template, rotation);
        int minX = originX + bounds[0];
        int maxX = originX + bounds[1];
        int minZ = originZ + bounds[2];
        int maxZ = originZ + bounds[3];
        int chunkMinX = chunk.chunkX() * 16;
        int chunkMinZ = chunk.chunkZ() * 16;
        return maxX >= chunkMinX && minX <= chunkMinX + 15
                && maxZ >= chunkMinZ && minZ <= chunkMinZ + 15;
    }

    private static void place(
            World world,
            ChunkColumn chunk,
            PlacementEntry entry,
            StructureTemplate template,
            int rotation,
            int originX,
            int groundY,
            int originZ,
            long structureSeed) {
        int chunkMinX = chunk.chunkX() * 16;
        int chunkMinZ = chunk.chunkZ() * 16;
        int minimumY = world.minY();
        int maximumY = world.maxYExclusive();
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);

        for (StructureTemplate.BlockPlacement placement : template.blocks()) {
            int[] rotated = rotate(placement.x(), placement.z(), template, rotation);
            int worldX = originX + rotated[0];
            int worldZ = originZ + rotated[1];
            int worldY = groundY + (placement.y() - template.anchorY());
            if (worldY < minimumY || worldY >= maximumY) {
                continue;
            }
            int localX = worldX - chunkMinX;
            int localZ = worldZ - chunkMinZ;
            if (localX < 0 || localX >= 16 || localZ < 0 || localZ >= 16) {
                continue;
            }
            BlockState state;
            if (AIR.equals(placement.block())) {
                state = world.emptyState();
            } else {
                Block block = blocks.get(placement.block()).orElse(null);
                if (block == null) {
                    continue;
                }
                try {
                    state = placement.properties().isEmpty()
                            ? block.defaultState()
                            : block.stateWith(placement.properties());
                } catch (IllegalArgumentException invalid) {
                    state = block.defaultState();
                }
            }
            chunk.setBlock(localX, worldY - minimumY, localZ, state);
        }

        for (StructureTemplate.ContainerPlacement container : template.containers()) {
            int[] rotated = rotate(container.x(), container.z(), template, rotation);
            int worldX = originX + rotated[0];
            int worldZ = originZ + rotated[1];
            if (Math.floorDiv(worldX, 16) != chunk.chunkX() || Math.floorDiv(worldZ, 16) != chunk.chunkZ()) {
                continue;
            }
            int worldY = groundY + (container.y() - template.anchorY());
            if (worldY < minimumY || worldY >= maximumY) {
                continue;
            }
            populateContainer(world, chunk, new BlockPos(worldX, worldY, worldZ), container.lootTable(), structureSeed);
        }

        for (StructureTemplate.EntityPlacement marker : template.entities()) {
            int[] rotated = rotate(marker.x(), marker.z(), template, rotation);
            int worldX = originX + rotated[0];
            int worldZ = originZ + rotated[1];
            if (Math.floorDiv(worldX, 16) != chunk.chunkX() || Math.floorDiv(worldZ, 16) != chunk.chunkZ()) {
                continue;
            }
            int worldY = groundY + (marker.y() - template.anchorY());
            if (worldY < minimumY || worldY >= maximumY) {
                continue;
            }
            EntityType type = world.registries().registry(Registries.ENTITY_TYPE)
                    .get(marker.entityType()).orElse(null);
            if (type == null) {
                continue;
            }
            Entity entity = new Entity(world.allocateEntityId(), type,
                    new Vec3(worldX + 0.5, worldY, worldZ + 0.5));
            entity.setYaw((rotation * 90.0f) % 360.0f);
            world.addEntity(entity);
        }
    }

    private static void populateContainer(
            World world, ChunkColumn chunk, BlockPos position, ResourceLocation lootTableId, long structureSeed) {
        if (world.getBlockEntity(position).isPresent()) {
            return;
        }
        int localX = position.x() - chunk.chunkX() * 16;
        int localZ = position.z() - chunk.chunkZ() * 16;
        BlockState state = chunk.getBlock(localX, position.y() - world.minY(), localZ);
        ResourceLocation blockEntityTypeId = state.block().settings().blockEntityType().orElse(null);
        if (blockEntityTypeId == null) {
            return;
        }
        Registry<BlockEntityType> blockEntityTypes = world.registries().registry(Registries.BLOCK_ENTITY_TYPE);
        BlockEntityType type = blockEntityTypes.get(blockEntityTypeId).orElse(null);
        if (type == null || type.settings().inventorySlots() <= 0) {
            return;
        }
        LootTable table = world.registries().registry(Registries.LOOT_TABLE).get(lootTableId).orElse(null);
        if (table == null) {
            return;
        }
        BlockEntity blockEntity = world.instantiateBlockEntity(blockEntityTypeId, position);
        world.setBlockEntity(blockEntity);
        Inventory inventory = blockEntity.inventoryOrThrow();
        long containerSeed = DeterministicRandom.mix(
                structureSeed
                        ^ ((long) position.x() * 0x9E3779B97F4A7C15L)
                        ^ ((long) position.y() * 0xC2B2AE3D27D4EB4FL)
                        ^ ((long) position.z() * 0x165667B19E3779F9L));
        DeterministicRandom random = new DeterministicRandom(containerSeed);
        for (ItemStack stack : LootTableRoller.roll(table, world.registries(), random)) {
            inventory.insert(stack);
        }
    }

    private static int[] rotate(int x, int z, StructureTemplate template, int rotation) {
        int dx = x - template.anchorX();
        int dz = z - template.anchorZ();
        return switch (rotation & 3) {
            case 0 -> new int[] {dx, dz};
            case 1 -> new int[] {-dz, dx};
            case 2 -> new int[] {-dx, -dz};
            default -> new int[] {dz, -dx};
        };
    }

    private static int[] rotatedBounds(StructureTemplate template, int rotation) {
        int minDx = Integer.MAX_VALUE;
        int maxDx = Integer.MIN_VALUE;
        int minDz = Integer.MAX_VALUE;
        int maxDz = Integer.MIN_VALUE;
        int[] xs = {0, template.sizeX() - 1};
        int[] zs = {0, template.sizeZ() - 1};
        for (int x : xs) {
            for (int z : zs) {
                int[] rotated = rotate(x, z, template, rotation);
                minDx = Math.min(minDx, rotated[0]);
                maxDx = Math.max(maxDx, rotated[0]);
                minDz = Math.min(minDz, rotated[1]);
                maxDz = Math.max(maxDz, rotated[1]);
            }
        }
        return new int[] {minDx, maxDx, minDz, maxDz};
    }

    private record PlacementEntry(ResourceLocation id, StructurePlacement placement, StructureTemplate template) {
    }

    private record GridKey(int spacing, int separation) {
    }
}
