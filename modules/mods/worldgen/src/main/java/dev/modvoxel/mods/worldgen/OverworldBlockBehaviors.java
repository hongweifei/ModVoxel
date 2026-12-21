package dev.modvoxel.mods.worldgen;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.engine.block.BlockRandomTickEvent;
import dev.modvoxel.engine.block.BlockScheduledTickEvent;
import dev.modvoxel.engine.block.BlockStateChangeFastEvent;
import dev.modvoxel.engine.block.BlockUseEvent;
import dev.modvoxel.engine.entity.EntityStepEvent;
import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.mods.kit.ContentIds;
import dev.modvoxel.mods.kit.ResourceTsv;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * 主世界内容的通用事件驱动的方块行为：门/活板门/栅栏门切换、按钮和压力板重置、栅栏/墙连接状态、植物支撑破坏、沙子/砾石重力、确定性作物生长和通过随机刻的树苗生长。
 *
 * <p>每个方块元数据（标签、路径派生的标志和属性句柄）每方块解析一次并缓存，因此刻/neighbor/random-刻处理程序不会在热路径上分配注册表选项、标签键、资源位置或字符串。</p>
 */
final class OverworldBlockBehaviors {

    private record BehaviorSets(Set<String> supportPlants, Set<String> aquaticPlants,
                                Set<String> gravityBlocks) {
    }

    private static final TagKey<Block> CROPS_TAG =
            TagKey.of(Registries.BLOCK, ContentIds.NAMESPACE, "crops");
    private static final TagKey<Block> SAPLINGS_TAG =
            TagKey.of(Registries.BLOCK, ContentIds.NAMESPACE, "saplings");
    private static final TagKey<Block> FLOWERS_TAG =
            TagKey.of(Registries.BLOCK, ContentIds.NAMESPACE, "flowers");

    private static final String[] SIDE_NAMES = {"north", "east", "south", "west"};
    private static final int[][] SIDE_OFFSETS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    private static final int RANDOM_NONE = 0;
    private static final int RANDOM_CROP = 1;
    private static final int RANDOM_CANE = 2;
    private static final int RANDOM_SAPLING = 3;

    private final IdentityHashMap<Block, Behavior> behaviors = new IdentityHashMap<>();
    private final Set<String> supportPlants;
    private final Set<String> aquaticPlants;
    private final Set<String> gravityBlocks;

    private OverworldBlockBehaviors(BehaviorSets sets) {
        this.supportPlants = sets.supportPlants();
        this.aquaticPlants = sets.aquaticPlants();
        this.gravityBlocks = sets.gravityBlocks();
    }

    static void registerEvents(ModContext context) {
        OverworldBlockBehaviors behaviors = new OverworldBlockBehaviors(loadBehaviorSets(context));
        context.events().subscribe(BlockUseEvent.class, behaviors::onUse);
        context.events().subscribe(BlockStateChangeFastEvent.class, behaviors::onStateChanged);
        context.events().subscribe(BlockScheduledTickEvent.class, behaviors::onScheduledTick);
        context.events().subscribe(EntityStepEvent.class, behaviors::onEntityStep);
        context.events().subscribe(BlockRandomTickEvent.class, behaviors::onRandomTick);
    }

    private static BehaviorSets loadBehaviorSets(ModContext context) {
        ResourceLocation resource = ResourceLocation.of(context.modId(), "data/block_behavior_sets.tsv");
        Set<String> support = new HashSet<>();
        Set<String> aquatic = new HashSet<>();
        Set<String> gravity = new HashSet<>();
        for (ResourceTsv.Row row : ResourceTsv.load(context.resources(), resource, 3)) {
            String group = row.column(1);
            String path = row.column(2);
            try {
                ResourceLocation.of(context.modId(), path);
            } catch (IllegalArgumentException failure) {
                throw ResourceTsv.invalid(resource, row.lineNumber(),
                        "invalid block path '" + path + "': " + failure.getMessage());
            }
            Set<String> target = switch (group) {
                case "support_plants" -> support;
                case "aquatic_plants" -> aquatic;
                case "gravity_blocks" -> gravity;
                default -> throw ResourceTsv.invalid(resource, row.lineNumber(),
                        "unknown behavior set '" + group + "'");
            };
            if (!target.add(path)) {
                throw ResourceTsv.invalid(resource, row.lineNumber(),
                        "duplicate path '" + path + "' in set '" + group + "'");
            }
        }
        return new BehaviorSets(Set.copyOf(support), Set.copyOf(aquatic), Set.copyOf(gravity));
    }

    private static final class Behavior {
        final String path;
        final boolean hasSides;
        final BlockProperty<Boolean>[] sideProperties;
        final boolean hinge;
        final boolean open;
        final boolean inWall;
        final boolean powered;
        final BlockProperty<Boolean> openProperty;
        final BlockProperty<Boolean> poweredProperty;
        final boolean button;
        final boolean pressurePlate;
        final boolean supportPlant;
        final boolean aquatic;
        final boolean gravity;
        final int randomKind;
        final BlockProperty<Integer> ageProperty;
        final BlockProperty<Integer> stageProperty;
        final BlockState[] ageStates;
        final BlockState grownStageState;
        Block trunkBlock;
        Block leavesBlock;
        boolean treeResolved;

        @SuppressWarnings("unchecked")
        Behavior(
                String path,
                boolean hasSides,
                BlockProperty<Boolean>[] sideProperties,
                boolean hinge,
                BlockProperty<Boolean> openProperty,
                boolean inWall,
                BlockProperty<Boolean> poweredProperty,
                boolean button,
                boolean pressurePlate,
                boolean supportPlant,
                boolean aquatic,
                boolean gravity,
                int randomKind,
                BlockProperty<Integer> ageProperty,
                BlockProperty<Integer> stageProperty,
                BlockState[] ageStates,
                BlockState grownStageState) {
            this.path = path;
            this.hasSides = hasSides;
            this.sideProperties = sideProperties;
            this.hinge = hinge;
            this.open = openProperty != null;
            this.openProperty = openProperty;
            this.inWall = inWall;
            this.powered = poweredProperty != null;
            this.poweredProperty = poweredProperty;
            this.button = button;
            this.pressurePlate = pressurePlate;
            this.supportPlant = supportPlant;
            this.aquatic = aquatic;
            this.gravity = gravity;
            this.randomKind = randomKind;
            this.ageProperty = ageProperty;
            this.stageProperty = stageProperty;
            this.ageStates = ageStates;
            this.grownStageState = grownStageState;
        }
    }

    private Behavior info(World world, Block block) {
        Behavior info = behaviors.get(block);
        if (info != null) {
            return info;
        }
        Registry<Block> registry = world.registries().registry(Registries.BLOCK);
        RegistryKey<Block> key = registry.keyOfOrThrow(block);
        String path = key.location().path();
        var tags = world.registries().tags();
        boolean cropTag = tags.isTagged(CROPS_TAG, key);
        boolean saplingTag = tags.isTagged(SAPLINGS_TAG, key);
        boolean flowerTag = tags.isTagged(FLOWERS_TAG, key);
        boolean hasSides = block.hasProperty("north") && block.hasProperty("east")
                && block.hasProperty("south") && block.hasProperty("west");
        @SuppressWarnings("unchecked")
        BlockProperty<Boolean>[] sides = hasSides
                ? new BlockProperty[] {
                        propertyOf(block, "north", Boolean.class),
                        propertyOf(block, "east", Boolean.class),
                        propertyOf(block, "south", Boolean.class),
                        propertyOf(block, "west", Boolean.class)
                }
                : null;
        BlockProperty<Boolean> openProperty = propertyOf(block, "open", Boolean.class);
        BlockProperty<Boolean> poweredProperty = propertyOf(block, "powered", Boolean.class);
        boolean inWall = propertyOf(block, "in_wall", Boolean.class) != null;
        BlockProperty<Integer> ageProperty = propertyOf(block, "age", Integer.class);
        BlockProperty<Integer> stageProperty = propertyOf(block, "stage", Integer.class);
        int randomKind;
        if (cropTag && ageProperty != null) {
            randomKind = RANDOM_CROP;
        } else if ((path.equals("sugar_cane") || path.equals("cactus")) && ageProperty != null) {
            randomKind = RANDOM_CANE;
        } else if (saplingTag || path.endsWith("_sapling")
                || path.endsWith("_propagule") || path.endsWith("_fungus")) {
            randomKind = RANDOM_SAPLING;
        } else {
            randomKind = RANDOM_NONE;
        }
        BlockState[] ageStates = null;
        BlockState grownStageState = null;
        if (block.properties().size() == 1) {
            if (ageProperty != null
                    && ageProperty.values().get(0) >= 0
                    && ageProperty.values().get(ageProperty.values().size() - 1) <= 64) {
                int max = ageProperty.values().get(ageProperty.values().size() - 1);
                ageStates = new BlockState[max + 1];
                BlockState defaultState = block.defaultState();
                for (int age : ageProperty.values()) {
                    ageStates[age] = defaultState.with(ageProperty, age);
                }
            }
            if (stageProperty != null && stageProperty.allows(1)) {
                grownStageState = block.defaultState().with(stageProperty, 1);
            }
        }
        info = new Behavior(
                path,
                hasSides,
                sides,
                block.hasProperty("hinge"),
                openProperty,
                inWall,
                poweredProperty,
                path.endsWith("_button"),
                path.endsWith("_pressure_plate"),
                supportPlants.contains(path) || cropTag || saplingTag || flowerTag,
                aquaticPlants.contains(path),
                gravityBlocks.contains(path),
                randomKind,
                ageProperty,
                stageProperty,
                ageStates,
                grownStageState);
        behaviors.put(block, info);
        return info;
    }

    @SuppressWarnings("unchecked")
    private static <T> BlockProperty<T> propertyOf(Block block, String name, Class<T> type) {
        BlockProperty<?> raw = block.property(name).orElse(null);
        return raw != null && raw.valueType().equals(type) ? (BlockProperty<T>) raw : null;
    }

    private void onUse(BlockUseEvent event) {
        World world = event.world();
        BlockPos pos = event.position();
        BlockState state = event.state();
        Block block = state.block();
        Behavior info = info(world, block);
        if (info.hinge && info.open) {
            toggleDoor(world, pos, state, info);
            event.cancel();
            return;
        }
        if (info.inWall && info.open) {
            boolean open = Boolean.TRUE.equals(state.values().get("open"));
            world.setBlockState(pos.x(), pos.y(), pos.z(), state.with(info.openProperty, !open));
            event.cancel();
            return;
        }
        if (info.open && info.powered) {
            boolean open = Boolean.TRUE.equals(state.values().get("open"));
            world.setBlockState(pos.x(), pos.y(), pos.z(), state.with(info.openProperty, !open));
            event.cancel();
            return;
        }
        if (info.button && info.powered) {
            if (!Boolean.TRUE.equals(state.values().get("powered"))) {
                world.setBlockState(pos.x(), pos.y(), pos.z(), state.with(info.poweredProperty, true));
                world.scheduleBlockTick(pos, block, 10);
            }
            event.cancel();
        }
    }

    private static void toggleDoor(World world, BlockPos pos, BlockState state, Behavior info) {
        boolean open = Boolean.TRUE.equals(state.values().get("open"));
        BlockState updated = state.with(info.openProperty, !open);
        world.setBlockState(pos.x(), pos.y(), pos.z(), updated);
        String half = String.valueOf(state.values().get("half"));
        int otherY = half.equals("top") ? pos.y() - 1 : pos.y() + 1;
        BlockState other = world.getLoadedBlockStateOrNull(pos.x(), otherY, pos.z());
        if (other != null && other.block() == state.block() && info.open) {
            world.setBlockState(pos.x(), otherY, pos.z(), other.with(info.openProperty, !open));
        }
    }

    private void onEntityStep(EntityStepEvent event) {
        World world = event.world();
        BlockState state = event.state();
        Block block = state.block();
        Behavior info = info(world, block);
        if (info.pressurePlate && info.powered
                && !Boolean.TRUE.equals(state.values().get("powered"))) {
            BlockPos pos = event.position();
            world.setBlockState(pos.x(), pos.y(), pos.z(), state.with(info.poweredProperty, true));
            world.scheduleBlockTick(pos, block, 10);
        }
    }

    private void onScheduledTick(BlockScheduledTickEvent event) {
        World world = event.world();
        BlockPos pos = event.position();
        BlockState state = event.state();
        Block block = state.block();
        Behavior info = info(world, block);
        if ((info.button || info.pressurePlate) && info.powered
                && Boolean.TRUE.equals(state.values().get("powered"))) {
            world.setBlockState(pos.x(), pos.y(), pos.z(), state.with(info.poweredProperty, false));
            return;
        }
        if (info.gravity) {
            moveGravity(world, pos.x(), pos.y(), pos.z(), state);
        }
    }

    private void onStateChanged(BlockStateChangeFastEvent event) {
        World world = event.world();
        int x = event.x();
        int y = event.y();
        int z = event.z();
        BlockState previous = event.previousState();
        BlockState state = event.newState();
        Behavior info = info(world, state.block());
        Behavior previousInfo = info(world, previous.block());
        if (info.hasSides) {
            updateConnections(world, x, y, z);
        }
        // 栅栏/墙壁/玻璃板邻居仅对可以连接或拥有其自身的方块做出反应
        // 自己的侧面属性。非固体植物年龄变化（主导随机-刻更新）跳过
        // 全部四个侧面查找。
        if (affectsConnections(previous.block(), previousInfo) || affectsConnections(state.block(), info)) {
            for (int index = 0; index < SIDE_NAMES.length; index++) {
                int neighborX = x + SIDE_OFFSETS[index][0];
                int neighborZ = z + SIDE_OFFSETS[index][1];
                BlockState sideState = world.getLoadedBlockStateOrNull(neighborX, y, neighborZ);
                if (sideState != null && info(world, sideState.block()).hasSides) {
                    updateConnections(world, neighborX, y, neighborZ);
                }
            }
        }
        if (info.supportPlant && previous.block() != state.block()) {
            checkSupport(world, x, y, z, state, info);
        }
        // 只有支撑力方块或液体才能改变其上方的植物支撑/重力。
        if (affectsSupport(previous) || affectsSupport(state)) {
            BlockState aboveState = world.getLoadedBlockStateOrNull(x, y + 1, z);
            if (aboveState != null) {
                Behavior aboveInfo = info(world, aboveState.block());
                if (aboveInfo.supportPlant) {
                    checkSupport(world, x, y + 1, z, aboveState, aboveInfo);
                }
                if (aboveInfo.gravity) {
                    scheduleGravity(world, x, y + 1, z, aboveState, aboveInfo);
                }
            }
        }
        if (info.gravity) {
            scheduleGravity(world, x, y, z, state, info);
        }
    }

    private static boolean affectsSupport(BlockState state) {
        var settings = state.block().settings();
        return settings.solid() || settings.liquid() || settings.fullCube();
    }

    private static boolean affectsConnections(Block block, Behavior info) {
        var settings = block.settings();
        return info.hasSides || info.inWall || (settings.solid() && settings.fullCube());
    }

    private void updateConnections(World world, int x, int y, int z) {
        BlockState state = world.getLoadedBlockStateOrNull(x, y, z);
        if (state == null) {
            return;
        }
        Behavior info = info(world, state.block());
        if (!info.hasSides) {
            return;
        }
        BlockState updated = state;
        for (int index = 0; index < SIDE_NAMES.length; index++) {
            BlockProperty<Boolean> property = info.sideProperties[index];
            if (property == null) {
                continue;
            }
            BlockState neighbor = world.getLoadedBlockStateOrNull(
                    x + SIDE_OFFSETS[index][0], y, z + SIDE_OFFSETS[index][1]);
            boolean connect = shouldConnect(world, neighbor);
            boolean current = Boolean.TRUE.equals(updated.values().get(SIDE_NAMES[index]));
            if (connect != current) {
                updated = updated.with(property, connect);
            }
        }
        if (!updated.equals(state)) {
            world.setBlockState(x, y, z, updated);
        }
    }

    private boolean shouldConnect(World world, BlockState neighbor) {
        if (neighbor == null) {
            return false;
        }
        Block block = neighbor.block();
        if (block.settings().solid() && block.settings().fullCube()) {
            return true;
        }
        Behavior info = info(world, block);
        return info.hasSides || info.inWall;
    }

    private void checkPlantAt(World world, int x, int y, int z, BlockState state) {
        Behavior info = info(world, state.block());
        if (info.supportPlant) {
            checkSupport(world, x, y, z, state, info);
        }
    }

    private static void checkSupport(World world, int x, int y, int z, BlockState state, Behavior info) {
        if (y <= world.minY()) {
            world.setBlockState(x, y, z, world.emptyState());
            return;
        }
        BlockState below = world.getLoadedBlockStateOrNull(x, y - 1, z);
        if (below == null) {
            return;
        }
        boolean supported = below.block().settings().solid()
                || (info.aquatic && below.block().settings().liquid());
        if (!supported) {
            world.setBlockState(x, y, z, world.emptyState());
        }
    }

    private static void scheduleGravity(World world, int x, int y, int z, BlockState state, Behavior info) {
        if (!info.gravity || y <= world.minY()) {
            return;
        }
        BlockState below = world.getLoadedBlockStateOrNull(x, y - 1, z);
        if (below != null && !isSupport(below)) {
            world.scheduleBlockTick(new BlockPos(x, y, z), state.block(), 1);
        }
    }

    private static void moveGravity(World world, int x, int y, int z, BlockState state) {
        if (y <= world.minY()) {
            return;
        }
        int targetY = y;
        while (targetY > world.minY()) {
            BlockState below = world.getLoadedBlockStateOrNull(x, targetY - 1, z);
            if (below == null || isSupport(below)) {
                break;
            }
            targetY--;
        }
        if (targetY == y) {
            return;
        }
        world.setBlockState(x, y, z, world.emptyState());
        world.setBlockState(x, targetY, z, state);
    }

    private static boolean isSupport(BlockState below) {
        return below.block().settings().solid() && below.block().settings().fullCube();
    }

    private void onRandomTick(BlockRandomTickEvent event) {
        World world = event.world();
        BlockState state = event.state();
        Behavior info = info(world, state.block());
        switch (info.randomKind) {
            case RANDOM_CROP -> {
                int age = (Integer) state.values().get("age");
                if (age < 7) {
                    BlockState next = info.ageStates != null && age + 1 < info.ageStates.length
                            ? info.ageStates[age + 1]
                            : state.with(info.ageProperty, age + 1);
                    world.setBlockState(event.x(), event.y(), event.z(), next);
                }
            }
            case RANDOM_CANE -> {
                int age = (Integer) state.values().get("age");
                if (age < 15) {
                    BlockState next = info.ageStates != null && age + 1 < info.ageStates.length
                            ? info.ageStates[age + 1]
                            : state.with(info.ageProperty, age + 1);
                    world.setBlockState(event.x(), event.y(), event.z(), next);
                }
            }
            case RANDOM_SAPLING -> {
                int stage = info.stageProperty != null
                        ? (Integer) state.values().get("stage") : 0;
                if (stage == 0) {
                    if (info.grownStageState != null) {
                        world.setBlockState(event.x(), event.y(), event.z(), info.grownStageState);
                    } else if (info.stageProperty != null) {
                        world.setBlockState(event.x(), event.y(), event.z(),
                                state.with(info.stageProperty, 1));
                    }
                    return;
                }
                growTree(world, event.x(), event.y(), event.z(), info);
            }
            default -> {
            }
        }
    }

    private static void resolveTree(World world, Behavior info) {
        if (info.treeResolved) {
            return;
        }
        info.treeResolved = true;
        String saplingPath = info.path;
        String wood;
        if (saplingPath.equals("mangrove_propagule")) {
            wood = "mangrove";
        } else if (saplingPath.equals("bamboo_sapling")) {
            wood = "bamboo";
        } else if (saplingPath.endsWith("_sapling")) {
            wood = saplingPath.substring(0, saplingPath.length() - "_sapling".length());
        } else if (saplingPath.endsWith("_fungus")) {
            wood = saplingPath.substring(0, saplingPath.length() - "_fungus".length());
        } else {
            return;
        }
        String trunkPath = wood.equals("bamboo") ? "bamboo_block"
                : (wood.equals("crimson") || wood.equals("warped") ? wood + "_stem" : wood + "_log");
        String leavesPath = wood.equals("bamboo") || wood.equals("crimson") || wood.equals("warped")
                ? null
                : (wood.equals("poplar") ? "red_poplar_leaves" : wood + "_leaves");
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        var trunkId = ContentIds.locateBlock(world.registries(), trunkPath);
        Block trunk = trunkId == null ? null : blocks.get(trunkId).orElse(null);
        var leavesId = leavesPath == null ? null : ContentIds.locateBlock(world.registries(), leavesPath);
        Block leaves = leavesId == null ? null : blocks.get(leavesId).orElse(null);
        if (trunk == null || leavesPath != null && leaves == null) {
            return;
        }
        info.trunkBlock = trunk;
        info.leavesBlock = leaves;
    }

    private static void growTree(World world, int x, int y, int z, Behavior info) {
        resolveTree(world, info);
        Block trunk = info.trunkBlock;
        Block leaves = info.leavesBlock;
        if (trunk == null) {
            return;
        }
        int height = 4;
        for (int offset = 1; offset <= height + 1; offset++) {
            BlockState existing = world.getLoadedBlockStateOrNull(x, y + offset, z);
            if (existing == null || !existing.block().settings().replaceable()) {
                return;
            }
        }
        for (int offset = 1; offset <= height; offset++) {
            world.setBlockState(x, y + offset, z, trunk.defaultState());
        }
        if (leaves != null) {
            int crown = y + height;
            for (int dy = 0; dy <= 2; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dy == 2 && Math.abs(dx) == 1 && Math.abs(dz) == 1) {
                            continue;
                        }
                        BlockState existing = world.getLoadedBlockStateOrNull(x + dx, crown + dy, z + dz);
                        if (existing != null && existing.block().settings().replaceable()) {
                            world.setBlockState(x + dx, crown + dy, z + dz, leaves.defaultState());
                        }
                    }
                }
            }
        }
        world.setBlockState(x, y, z, world.emptyState());
    }
}
