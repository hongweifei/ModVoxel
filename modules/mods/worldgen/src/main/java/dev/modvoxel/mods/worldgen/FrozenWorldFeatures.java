package dev.modvoxel.mods.worldgen;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.mods.kit.ResourceTsv;
import dev.modvoxel.engine.action.BlockPlaceEvent;
import dev.modvoxel.engine.block.BlockScheduledTickEvent;
import dev.modvoxel.engine.block.BlockStateChangeFastEvent;
import dev.modvoxel.engine.entity.EntityStepEvent;
import dev.modvoxel.engine.math.DeterministicRandom;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.worldgen.ChunkGeneratedEvent;
import dev.modvoxel.mods.kit.ContentIds;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Deep Freeze 世界和方块行为完全通过公共引擎挂钩实现：
 *
 * <ul>
 * <li>从选定的柱生物群系生成确定性的地下洞穴：冷柱（温度至多 {@link #COLD_BIOME_MAX_TEMPERATURE}）接收冰洞穴，其中包含填充的冰和方解石壳、冰晶体、冰柱、脆性冰裂缝和冰川矿囊；温暖的柱子有一个普通的小石洞。</li>
 * <li>七个石矿石变体（世界 Y 4..18）和七个深板岩矿石变体（世界 Y -54.。-13）的确定性矿脉，替换 2x2 矿脉中的基石。</li>
 * <li>支持检查冰柱和冰晶体，以及通过预定的方块刻直至 {@link #ICICLE_MAX_LENGTH} 段的冰柱生长。</li>
 * <li>脆性冰裂纹：实体踩在脆​​性冰上，在方块断裂之前通过阶段 0..3 启动预定的裂纹序列。标记为 {@code modvoxel.base:does_not_break_brittle_ice} 的实体类型将被忽略。</li>
 * </ul>
 *
 * <p>光基冰柱融化和掉落-冰柱冲击伤害不执行，因为引擎没有轻型引擎或掉落-方块实体；添加它们所需的标签和计划挂钩已就位。</p>
 */
final class FrozenWorldFeatures {

    static final double COLD_BIOME_MAX_TEMPERATURE = 0.15;
    static final int ICICLE_MAX_LENGTH = 5;
    static final int ICICLE_GROWTH_TICKS = 10;
    static final int BRITTLE_CRACK_INTERVAL_TICKS = 5;
    static final int BRITTLE_MAX_CRACK = 3;
    static final int ICE_CAVE_RADIUS = 3;

    private static final BlockProperty<Direction> FACING =
            BlockProperty.enumOf("facing", Direction.class, Direction.DOWN);
    private static final BlockProperty<Integer> CRACK =
            BlockProperty.integer("crack", 0, BRITTLE_MAX_CRACK, 0);
    private static final ResourceLocation ICICLE_ID = ContentIds.id(ContentIds.DEEP_FREEZE, "icicle");
    private static final ResourceLocation BRITTLE_ICE_ID = ContentIds.id(ContentIds.DEEP_FREEZE, "brittle_ice");
    private static final ResourceLocation ICE_CRYSTAL_ID = ContentIds.id(ContentIds.DEEP_FREEZE, "ice_crystal");
    private static final ResourceLocation PACKED_ICE_ID = ContentIds.id(ContentIds.DEEP_FREEZE, "packed_ice");
    private static final ResourceLocation CALCITE_ID = ContentIds.id(ContentIds.DEEP_FREEZE, "calcite");
    private static final ResourceLocation GLACIAL_ORE_ID = ContentIds.id(ContentIds.DEEP_FREEZE, "glacial_ore");
    private static final TagKey<EntityType> TAG_DOES_NOT_BREAK_BRITTLE_ICE =
            ContentIds.entityTag("does_not_break_brittle_ice");

    private record OrePair(String stoneOre, String deepslateOre) {
    }

    private final List<OrePair> orePairs;
    private final Set<BlockPos> pendingCracks = new HashSet<>();
    private Block icicleBlock;
    private Block brittleIceBlock;
    private Block iceCrystalBlock;
    private boolean worldgenResolved;
    private BlockState cactusState;
    private BlockState stoneState;
    private BlockState[] stoneOreStates;
    private BlockState[] deepslateOreStates;
    private Biome desertBiome;

    private FrozenWorldFeatures(List<OrePair> orePairs) {
        this.orePairs = List.copyOf(orePairs);
    }

    static void registerEvents(ModContext context) {
        FrozenWorldFeatures features = new FrozenWorldFeatures(loadOres(context));
        context.events().subscribe(ChunkGeneratedEvent.class,
                event -> features.generateChunkFeatures(event.world(), event.chunk()));
        context.events().subscribe(BlockPlaceEvent.class,
                features::onBlockPlaced);
        context.events().subscribe(BlockStateChangeFastEvent.class,
                features::onStateChanged);
        context.events().subscribe(BlockScheduledTickEvent.class,
                features::onScheduledTick);
        context.events().subscribe(EntityStepEvent.class,
                features::onEntityStep);
    }

    private static Block block(World world, ResourceLocation id) {
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        return blocks.getOrThrow(id);
    }

    private void ensureBlocks(World world) {
        if (icicleBlock != null) {
            return;
        }
        icicleBlock = block(world, ICICLE_ID);
        brittleIceBlock = block(world, BRITTLE_ICE_ID);
        iceCrystalBlock = block(world, ICE_CRYSTAL_ID);
    }

    // ------------------------------------------------------------------ 冰洞穴

    private static final int[][] ORE_VEIN_OFFSETS = {{0, 0, 0}, {1, 0, 0}, {0, 1, 0}, {1, 1, 0}};
    private static final int[][] ICE_CAVE_ORE_OFFSETS = {{0, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 0, 1}};

    static final int STONE_ORE_MIN_Y = 4;
    static final int STONE_ORE_SPAN = 15;
    static final int DEEPSLATE_ORE_MIN_Y = -54;
    static final int DEEPSLATE_ORE_SPAN = 42;
    static final int STONE_CAVE_RADIUS = 2;

    private void ensureWorldgenContent(World world) {
        if (worldgenResolved) {
            return;
        }
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        cactusState = resolveState(world, blocks, "cactus");
        stoneState = resolveState(world, blocks, "stone");
        stoneOreStates = resolveOreStates(world, blocks, false);
        deepslateOreStates = resolveOreStates(world, blocks, true);
        ResourceLocation desertId = ContentIds.locateBiome(world.registries(), "desert");
        desertBiome = desertId == null
                ? null
                : world.registries().registry(Registries.BIOME).get(desertId).orElse(null);
        worldgenResolved = true;
    }

    private static BlockState resolveState(World world, Registry<Block> blocks, String path) {
        ResourceLocation id = ContentIds.locateBlock(world.registries(), path);
        if (id == null) {
            return null;
        }
        Block block = blocks.get(id).orElse(null);
        return block == null ? null : block.defaultState();
    }

    private static List<OrePair> loadOres(ModContext context) {
        ResourceLocation resource = ResourceLocation.of(context.modId(), "data/ores.tsv");
        List<OrePair> pairs = new ArrayList<>();
        for (ResourceTsv.Row row : ResourceTsv.load(context.resources(), resource, 2)) {
            String stone = validatePath(context.modId(), resource, row, row.column(0));
            String deepslate = validatePath(context.modId(), resource, row, row.column(1));
            pairs.add(new OrePair(stone, deepslate));
        }
        return List.copyOf(pairs);
    }

    private static String validatePath(String namespace, ResourceLocation resource,
                                       ResourceTsv.Row row, String value) {
        try {
            ResourceLocation.of(namespace, value);
        } catch (IllegalArgumentException failure) {
            throw ResourceTsv.invalid(resource, row.lineNumber(),
                    "invalid ore path '" + value + "': " + failure.getMessage());
        }
        return value;
    }

    private BlockState[] resolveOreStates(World world, Registry<Block> blocks, boolean deepslate) {
        BlockState[] states = new BlockState[orePairs.size()];
        for (int index = 0; index < orePairs.size(); index++) {
            OrePair pair = orePairs.get(index);
            states[index] = resolveState(world, blocks, deepslate ? pair.deepslateOre() : pair.stoneOre());
        }
        return states;
    }

    private void generateChunkFeatures(World world, ChunkColumn chunk) {
        ensureWorldgenContent(world);
        DimensionSettings dimension = world.dimension().settings();
        long chunkSeed = DeterministicRandom.mix(
                world.seed()
                        ^ ((long) chunk.chunkX() << 32)
                        ^ (chunk.chunkZ() & 0xFFFFFFFFL)
                        ^ 0x51A7E5EEDL);
        DeterministicRandom random = new DeterministicRandom(chunkSeed);
        int centerX = 6 + random.nextInt(4);
        int centerZ = 6 + random.nextInt(4);
        int worldX = chunk.chunkX() * 16 + centerX;
        int worldZ = chunk.chunkZ() * 16 + centerZ;
        boolean cold = world.biomeAt(worldX, worldZ).settings().temperature()
                <= COLD_BIOME_MAX_TEMPERATURE;
        if (cold) {
            generateIceCave(world, chunk, dimension, chunkSeed, random, centerX, centerZ);
        } else {
            generateStoneCave(world, chunk, dimension, random, centerX, centerZ);
        }
        generateOreVeins(world, chunk, dimension, random);
        generateDesertCacti(world, chunk, random);
    }

    private void generateDesertCacti(World world, ChunkColumn chunk, DeterministicRandom random) {
        BlockState cactusState = this.cactusState;
        if (cactusState == null) {
            return;
        }
        BlockState air = world.emptyState();
        Biome desert = this.desertBiome;
        for (int attempt = 0; attempt < 12; attempt++) {
            int localX = random.nextInt(16);
            int localZ = random.nextInt(16);
            int worldX = chunk.chunkX() * 16 + localX;
            int worldZ = chunk.chunkZ() * 16 + localZ;
            if (desert == null || world.biomeAt(worldX, worldZ) != desert) {
                continue;
            }
            int topLocal = findTopSolidLocal(chunk, localX, localZ, air);
            if (topLocal < 0 || topLocal + 2 >= chunk.height()) {
                continue;
            }
            if (!chunk.getBlock(localX, topLocal + 1, localZ).equals(air)) {
                continue;
            }
            int height = 1 + random.nextInt(3);
            for (int offset = 1; offset <= height && topLocal + offset < chunk.height(); offset++) {
                if (chunk.getBlock(localX, topLocal + offset, localZ).equals(air)) {
                    chunk.setBlock(localX, topLocal + offset, localZ, cactusState);
                }
            }
        }
    }

    private void generateIceCave(
            World world,
            ChunkColumn chunk,
            DimensionSettings dimension,
            long chunkSeed,
            DeterministicRandom random,
            int centerX,
            int centerZ) {
        BlockState air = world.emptyState();
        BlockState packedIce = block(world, PACKED_ICE_ID).defaultState();
        BlockState calcite = block(world, CALCITE_ID).defaultState();
        BlockState iceCrystal = block(world, ICE_CRYSTAL_ID).defaultState();
        Block icicle = block(world, ICICLE_ID);
        BlockState icicleBase = icicleState(icicle, "BASE", Direction.DOWN);
        BlockState icicleMiddle = icicleState(icicle, "MIDDLE", Direction.DOWN);
        BlockState icicleTip = icicleState(icicle, "TIP", Direction.DOWN);
        BlockState brittleIce = block(world, BRITTLE_ICE_ID).defaultState();
        BlockState glacialOre = block(world, GLACIAL_ORE_ID).defaultState();
        int radius = ICE_CAVE_RADIUS;

        int topSolidLocal = findTopSolidLocal(chunk, centerX, centerZ, air);
        if (topSolidLocal < 2 * radius + 4) {
            return;
        }
        int desiredLocalY = (dimension.seaLevel() - 20) - dimension.minY()
                + random.nextInt(5) - 2;
        int centerLocalY = Math.min(desiredLocalY, topSolidLocal - radius - 4);
        if (centerLocalY - radius - 2 < 1 || centerLocalY + radius + 2 >= chunk.height()) {
            return;
        }

        // 雕刻椭球洞：内部空气，填充冰/方解石壳。
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double distance = (dx * dx + dy * dy + dz * dz) / (double) (radius * radius);
                    if (distance > 1.0) {
                        continue;
                    }
                    int localX = centerX + dx;
                    int localY = centerLocalY + dy;
                    int localZ = centerZ + dz;
                    if (distance <= 0.8) {
                        chunk.setBlock(localX, localY, localZ, air);
                    } else {
                        long cellMix = DeterministicRandom.mix(
                                chunkSeed
                                        ^ ((long) dx * 0x9E3779B97F4A7C15L)
                                        ^ ((long) dy * 0xC2B2AE3D27D4EB4FL)
                                        ^ ((long) dz * 0x165667B19E3779F9L));
                        BlockState shell = (cellMix & 3L) == 0L ? calcite : packedIce;
                        chunk.setBlock(localX, localY, localZ, shell);
                    }
                }
            }
        }

        // 保证天花板支撑和悬挂冰柱。
        int ceilingY = centerLocalY + radius;
        setIfInside(chunk, centerX, ceilingY, centerZ, packedIce);
        setIfInside(chunk, centerX, ceilingY - 1, centerZ, icicleBase);
        setIfInside(chunk, centerX, ceilingY - 2, centerZ, icicleMiddle);
        setIfInside(chunk, centerX, ceilingY - 3, centerZ, icicleTip);

        // 保证地板，冰水晶和方解石墙贴。
        int floorShellY = centerLocalY - radius;
        int floorInnerY = floorShellY + 1;
        setIfInside(chunk, centerX + 1, floorShellY, centerZ, packedIce);
        setIfInside(chunk, centerX + 1, floorInnerY, centerZ, iceCrystal);
        setIfInside(chunk, centerX + radius, centerLocalY, centerZ, calcite);
        setIfInside(chunk, centerX, centerLocalY, centerZ + radius, calcite);

        // 洞穴地面上有脆性冰裂缝带。
        int crevasseZ = centerZ - 1;
        for (int dx = -1; dx <= 1; dx++) {
            setIfInside(chunk, centerX + dx, floorShellY, crevasseZ, packedIce);
            setIfInside(chunk, centerX + dx, floorInnerY, crevasseZ, brittleIce);
        }

        // 冰川矿藏镶嵌在周围的石头中。
        int oreX = centerX + radius + 2;
        int oreY = centerLocalY + 1;
        int oreZ = centerZ;
        for (int[] offset : ICE_CAVE_ORE_OFFSETS) {
            int localX = oreX + offset[0];
            int localY = oreY + offset[1];
            int localZ = oreZ + offset[2];
            if (localX < 0 || localX >= 16 || localZ < 0 || localZ >= 16
                    || localY < 1 || localY >= chunk.height()) {
                continue;
            }
            BlockState existing = chunk.getBlock(localX, localY, localZ);
            if (existing.block().settings().solid() && !existing.equals(air)) {
                chunk.setBlock(localX, localY, localZ, glacialOre);
            }
        }
    }

    private void generateStoneCave(
            World world,
            ChunkColumn chunk,
            DimensionSettings dimension,
            DeterministicRandom random,
            int centerX,
            int centerZ) {
        BlockState air = world.emptyState();
        int radius = STONE_CAVE_RADIUS;
        int topSolidLocal = findTopSolidLocal(chunk, centerX, centerZ, air);
        if (topSolidLocal < 2 * radius + 4) {
            return;
        }
        int desiredLocalY = (dimension.seaLevel() - 35) - dimension.minY()
                + random.nextInt(5) - 2;
        int centerLocalY = Math.min(desiredLocalY, topSolidLocal - radius - 3);
        if (centerLocalY - radius - 2 < 1 || centerLocalY + radius + 2 >= chunk.height()) {
            return;
        }
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double distance = (dx * dx + dy * dy + dz * dz) / (double) (radius * radius);
                    if (distance <= 0.85) {
                        chunk.setBlock(centerX + dx, centerLocalY + dy, centerZ + dz, air);
                    }
                }
            }
        }
    }

    private void generateOreVeins(
            World world,
            ChunkColumn chunk,
            DimensionSettings dimension,
            DeterministicRandom random) {
        BlockState stone = stoneState;
        if (stone == null) {
            return;
        }
        for (int index = 0; index < orePairs.size(); index++) {
            int worldY = STONE_ORE_MIN_Y + random.nextInt(STONE_ORE_SPAN);
            BlockState ore = stoneOreStates[index];
            if (ore != null) {
                placeOreVein(chunk, dimension, random, stone, ore, worldY);
            }
        }
        for (int index = 0; index < orePairs.size(); index++) {
            int worldY = DEEPSLATE_ORE_MIN_Y + random.nextInt(DEEPSLATE_ORE_SPAN);
            BlockState ore = deepslateOreStates[index];
            if (ore != null) {
                placeOreVein(chunk, dimension, random, stone, ore, worldY);
            }
        }
    }

    private static void placeOreVein(
            ChunkColumn chunk,
            DimensionSettings dimension,
            DeterministicRandom random,
            BlockState stoneState,
            BlockState oreState,
            int worldY) {
        int localX = random.nextInt(15);
        int localZ = random.nextInt(15);
        int localY = worldY - dimension.minY();
        for (int[] offset : ORE_VEIN_OFFSETS) {
            int x = localX + offset[0];
            int y = localY + offset[1];
            int z = localZ + offset[2];
            if (x < 0 || x >= 16 || z < 0 || z >= 16 || y < 0 || y >= chunk.height()) {
                continue;
            }
            if (chunk.getBlock(x, y, z).equals(stoneState)) {
                chunk.setBlock(x, y, z, oreState);
            }
        }
    }

    private static void setIfInside(
            ChunkColumn chunk, int localX, int localY, int localZ, BlockState state) {
        if (localX < 0 || localX >= 16 || localZ < 0 || localZ >= 16
                || localY < 0 || localY >= chunk.height()) {
            return;
        }
        chunk.setBlock(localX, localY, localZ, state);
    }

    private static int findTopSolidLocal(ChunkColumn chunk, int localX, int localZ, BlockState air) {
        for (int localY = chunk.height() - 1; localY >= 0; localY--) {
            BlockState state = chunk.getBlock(localX, localY, localZ);
            if (!state.equals(air) && state.block().settings().solid()) {
                return localY;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ 安置和支持

    private void onBlockPlaced(BlockPlaceEvent event) {
        World world = event.world();
        ensureBlocks(world);
        pendingCracks.remove(event.position());
        BlockState placed = event.newState();
        Block icicle = icicleBlock;
        Block iceCrystal = iceCrystalBlock;
        if (placed.block() == icicle) {
            if (!isIcicleSupported(world, event.position(), placed)) {
                event.cancel();
                return;
            }
            if ("BASE".equals(partName(placed))) {
                world.scheduleBlockTick(event.position(), icicle, ICICLE_GROWTH_TICKS);
            }
        } else if (placed.block() == iceCrystal) {
            if (!isIceCrystalSupported(world, event.position(), placed)) {
                event.cancel();
            }
        }
    }

    private void onStateChanged(BlockStateChangeFastEvent event) {
        World world = event.world();
        ensureBlocks(world);
        BlockState previous = event.previousState();
        BlockState current = event.newState();
        if (!affectsSpeleothemSupport(previous) && !affectsSpeleothemSupport(current)) {
            return;
        }
        int x = event.x();
        int y = event.y();
        int z = event.z();
        for (Direction direction : Direction.values()) {
            int neighborX = x + direction.stepX();
            int neighborY = y + direction.stepY();
            int neighborZ = z + direction.stepZ();
            if (!world.containsY(neighborY)) {
                continue;
            }
            BlockState neighbor = world.getLoadedBlockStateOrNull(neighborX, neighborY, neighborZ);
            if (neighbor == null) {
                continue;
            }
            if (neighbor.block() == icicleBlock) {
                BlockPos position = new BlockPos(neighborX, neighborY, neighborZ);
                if (!isIcicleSupported(world, position, neighbor)) {
                    world.setBlockState(position, world.emptyState());
                }
            } else if (neighbor.block() == iceCrystalBlock) {
                BlockPos position = new BlockPos(neighborX, neighborY, neighborZ);
                if (!isIceCrystalSupported(world, position, neighbor)) {
                    world.setBlockState(position, world.emptyState());
                }
            }
        }
    }

    private boolean affectsSpeleothemSupport(BlockState state) {
        return state.block().settings().solid()
                || state.block() == icicleBlock
                || state.block() == iceCrystalBlock;
    }

    private static String partName(BlockState state) {
        Object part = state.values().get("part");
        return part == null ? "" : part.toString();
    }

    private static BlockState icicleState(Block icicle, String part, Direction facing) {
        for (BlockState state : icicle.states()) {
            if (part.equals(partName(state)) && state.values().get("facing") == facing) {
                return state;
            }
        }
        throw new IllegalStateException("Icicle block has no state for part=" + part + ", facing=" + facing);
    }

    private static boolean isIcicleSupported(World world, BlockPos position, BlockState state) {
        Direction facing = state.get(FACING);
        BlockPos supportPosition = position.offset(facing.opposite());
        if (!world.containsY(supportPosition.y())) {
            return false;
        }
        BlockState support = world.getBlockState(supportPosition);
        if ("BASE".equals(partName(state))) {
            return support.block().settings().solid();
        }
        return support.block() == state.block()
                && !"TIP".equals(partName(support))
                && support.values().get("facing") == facing;
    }

    private static boolean isIceCrystalSupported(World world, BlockPos position, BlockState state) {
        Direction facing = state.get(FACING);
        BlockPos supportPosition = position.offset(facing.opposite());
        if (!world.containsY(supportPosition.y())) {
            return false;
        }
        return world.getBlockState(supportPosition).block().settings().solid();
    }

    // ------------------------------------------------------------------ 预定刻

    private void onScheduledTick(BlockScheduledTickEvent event) {
        World world = event.world();
        ensureBlocks(world);
        BlockState state = event.state();
        if (state.block() == icicleBlock) {
            growIcicle(world, event.position(), state);
        } else if (state.block() == brittleIceBlock) {
            advanceBrittleCrack(world, event.position(), state);
        }
    }

    private void growIcicle(World world, BlockPos basePosition, BlockState baseState) {
        if (!"BASE".equals(partName(baseState))) {
            return;
        }
        Block icicle = baseState.block();
        Direction facing = baseState.get(FACING);
        BlockPos end = basePosition;
        int length = 1;
        while (length < ICICLE_MAX_LENGTH) {
            BlockPos next = end.offset(facing);
            if (!world.containsY(next.y())) {
                break;
            }
            BlockState nextState = world.getBlockState(next);
            if (nextState.block() != icicle) {
                break;
            }
            end = next;
            length++;
        }
        if (length >= ICICLE_MAX_LENGTH) {
            return;
        }
        BlockPos growPosition = end.offset(facing);
        if (!world.containsY(growPosition.y())) {
            return;
        }
        BlockState growState = world.getBlockState(growPosition);
        if (!growState.block().settings().replaceable()) {
            return;
        }
        BlockState endState = world.getBlockState(end);
        BlockState tipState = icicleState(icicle, "TIP", facing);
        if ("TIP".equals(partName(endState))) {
            world.setBlockState(end, icicleState(icicle, "MIDDLE", facing));
            world.setBlockState(growPosition, tipState);
        } else {
            world.setBlockState(growPosition, tipState);
        }
        if (length + 1 < ICICLE_MAX_LENGTH) {
            world.scheduleBlockTick(basePosition, icicle, ICICLE_GROWTH_TICKS);
        }
    }

    private void advanceBrittleCrack(
            World world, BlockPos position, BlockState state) {
        pendingCracks.remove(position);
        Block brittleIce = brittleIceBlock;
        if (state.block() != brittleIce) {
            return;
        }
        int crack = state.get(CRACK);
        if (crack >= BRITTLE_MAX_CRACK) {
            world.setBlockState(position, world.emptyState());
            return;
        }
        int next = crack + 1;
        world.setBlockState(position, state.with(CRACK, next));
        pendingCracks.add(position);
        world.scheduleBlockTick(position, brittleIce, BRITTLE_CRACK_INTERVAL_TICKS);
    }

    // ------------------------------------------------------------------ 实体步

    private void onEntityStep(EntityStepEvent event) {
        World world = event.world();
        ensureBlocks(world);
        BlockState state = event.state();
        if (state.block() != brittleIceBlock) {
            return;
        }
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        RegistryKey<EntityType> entityTypeKey = types.keyOf(event.entity().type()).orElse(null);
        if (entityTypeKey != null
                && world.registries().tags().isTagged(
                TAG_DOES_NOT_BREAK_BRITTLE_ICE, entityTypeKey)) {
            return;
        }
        BlockPos position = event.position();
        if (pendingCracks.add(position)) {
            world.scheduleBlockTick(position, state.block(), BRITTLE_CRACK_INTERVAL_TICKS);
        }
    }
}
