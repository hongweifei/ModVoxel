package dev.modvoxel.desktop.demo;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.desktop.player.PlayerController;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * {@code --demo} 使用的仅限桌面的视觉展示。在生成前面构建一个小型浮动平台，其中包含代表性语义材料、数据驱动的方块形状、裂纹阶段以及每个注册的实体类型之一，以便屏幕截图可以练习共享的渲染器。
 */
public final class DemoShowcase {

    /** 由演示群体生成的坐标，用于可选的水下摄像机和碎片捕获。 */
    public record DemoLayout(
            Vec3 underwaterFeet,
            BlockPos debrisTarget,
            Vec3 aboveWaterFeet,
            float aboveWaterYaw,
            float aboveWaterPitch) {
    }

    private DemoShowcase() {
    }

    public static DemoLayout populate(World world, ProceduralAtlas atlas, PlayerController player) {
        Vec3 feet = player.feetPosition();
        double yaw = Math.toRadians(player.yawDegrees());
        double forwardX = -Math.sin(yaw);
        double forwardZ = -Math.cos(yaw);
        int baseY = (int) Math.floor(feet.y());
        int centerX = (int) Math.floor(feet.x() + forwardX * 6.0);
        int centerZ = (int) Math.floor(feet.z() + forwardZ * 6.0);
        int minX = centerX - 4;
        int maxX = centerX + 4;
        int minZ = centerZ - 1;
        int maxZ = centerZ + 2;

        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Block platform = firstBlock(blocks, "snow_block", "stone", "calcite");
        if (platform == null) {
            platform = blocks.values().iterator().next();
        }
        BlockState air = world.emptyState();
        // 平台地板及其上方清晰的显示体积。
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                world.setBlockState(x, baseY, z, platform.defaultState());
                for (int y = baseY + 1; y <= baseY + 5; y++) {
                    world.setBlockState(x, y, z, air);
                }
            }
        }

        List<BlockState> showcase = new ArrayList<>();
        Block brittle = findPath(blocks, "brittle_ice");
        if (brittle != null) {
            for (String crack : new String[] {"0", "1", "2", "3"}) {
                BlockState state = stateWith(brittle, "crack", crack);
                if (state != null) {
                    showcase.add(state);
                }
            }
        }
        Block slab = findPathEnding(blocks, "_slab");
        if (slab != null) {
            for (String type : new String[] {"BOTTOM", "TOP", "DOUBLE"}) {
                BlockState state = stateWith(slab, "type", type);
                if (state != null) {
                    showcase.add(state);
                }
            }
        }
        Block stairs = findPathEnding(blocks, "_stairs");
        if (stairs != null) {
            for (String facing : new String[] {"NORTH", "EAST", "SOUTH", "WEST"}) {
                BlockState state = stateWith(stairs, "facing", facing);
                if (state != null) {
                    showcase.add(state);
                }
            }
            BlockState top = stateWith(stairs, "top", "true");
            if (top != null) {
                showcase.add(top);
            }
        }
        Block wall = findPathEnding(blocks, "_wall");
        if (wall != null) {
            showcase.add(wall.defaultState());
            BlockState low = stateWith(wall, "up", "false");
            if (low != null) {
                showcase.add(low);
            }
        }
        Block pillar = findPath(blocks, "pillar");
        if (pillar != null) {
            for (String axis : new String[] {"Y", "X", "Z"}) {
                BlockState state = stateWith(pillar, "axis", axis);
                if (state != null) {
                    showcase.add(state);
                }
            }
        }
        Block crystal = findPath(blocks, "ice_crystal");
        if (crystal == null) {
            crystal = findPath(blocks, "crystal");
        }
        if (crystal != null) {
            for (String facing : new String[] {"UP", "EAST", "NORTH", "SOUTH"}) {
                BlockState state = stateWith(crystal, "facing", facing);
                if (state != null) {
                    showcase.add(state);
                }
            }
        }
        for (String keyword : new String[] {
                "glacial_ore", "soulshale", "chiseled_soulshale", "polished_calcite",
                "calcite_bricks", "snow_bricks", "packed_ice_bricks", "jukebox", "disc_chest",
                "torch", "glass", "water", "oak_log", "oak_planks", "oak_leaves",
                "grass_block", "sand", "dirt", "stone", "packed_ice", "snow_block", "calcite"
        }) {
            Block block = findPathContaining(blocks, keyword);
            if (block != null && showcase.size() < 32) {
                showcase.add(block.defaultState());
            }
        }

        int cells = (maxX - minX + 1) * 3;
        int placed = 0;
        for (int z = minZ; z <= minZ + 2 && placed < showcase.size(); z++) {
            for (int x = minX; x <= maxX && placed < showcase.size(); x++) {
                if (placed == cells - 1) {
                    break;
                }
                world.setBlockState(x, baseY + 1, z, showcase.get(placed++));
            }
        }
        // 最后一柱悬挂着冰柱链。
        Block icicle = findPath(blocks, "icicle");
        Block icicleSupport = findPath(blocks, "packed_ice");
        if (icicle != null && icicleSupport != null && placed < cells) {
            int hangZ = minZ + 2;
            int hangX = maxX;
            BlockState base = stateWith(icicle, "part", "BASE");
            BlockState middle = stateWith(icicle, "part", "MIDDLE");
            BlockState tip = stateWith(icicle, "part", "TIP");
            if (base != null && middle != null && tip != null) {
                world.setBlockState(hangX, baseY + 5, hangZ, icicleSupport.defaultState());
                world.setBlockState(hangX, baseY + 4, hangZ, base);
                world.setBlockState(hangX, baseY + 3, hangZ, middle);
                world.setBlockState(hangX, baseY + 2, hangZ, tip);
            }
        }

        // 平台前缘上每个注册的实体类型中的生成之一。
        Registry<EntityType> entityTypes = world.registries().registry(Registries.ENTITY_TYPE);
        List<ResourceLocation> typeIds = new ArrayList<>(entityTypes.locations());
        typeIds.sort(Comparator.naturalOrder());
        int index = 0;
        for (ResourceLocation typeId : typeIds) {
            if (index >= 4) {
                break;
            }
            EntityType type = entityTypes.getOrThrow(typeId);
            double x = minX + 1.0 + index * 2.0;
            double z = maxZ + 0.5;
            double y = baseY + 1.0;
            if (typeId.path().toLowerCase(Locale.ROOT).contains("ball")) {
                y = baseY + 2.2;
            }
            Vec3 position = new Vec3(x, y, z);
            Entity entity;
            if (typeId.path().equals("item")) {
                ItemStack stack = ItemStack.of(demoItem(world.registries().registry(Registries.ITEM)), 3);
                entity = new ItemEntity(world.allocateEntityId(), type, position, stack);
            } else {
                entity = new Entity(world.allocateEntityId(), type, position);
            }
            entity.setYaw(index * 35.0f);
            if (typeId.path().toLowerCase(Locale.ROOT).contains("frostbite")) {
                entity.setPitch(12.0f);
            }
            world.addEntity(entity);
            index++;
        }

        // 水盆：6x6 地板/墙壁，平台旁边有 4x4x2 水源池。
        int basinMinX = centerX + 6;
        int basinMaxX = basinMinX + 5;
        int basinMinZ = centerZ - 2;
        int basinMaxZ = basinMinZ + 5;
        BlockState platformState = platform.defaultState();
        Block water = findPath(blocks, "water");
        Vec3 underwaterFeet = null;
        Vec3 aboveWaterFeet = null;
        float aboveWaterYaw = 0.0f;
        float aboveWaterPitch = 0.0f;
        if (water != null) {
            BlockState waterState = fullLiquidState(water);
            for (int x = basinMinX; x <= basinMaxX; x++) {
                for (int z = basinMinZ; z <= basinMaxZ; z++) {
                    world.setBlockState(x, baseY - 1, z, platformState);
                    boolean perimeter = x == basinMinX || x == basinMaxX
                            || z == basinMinZ || z == basinMaxZ;
                    for (int y = baseY; y <= baseY + 4; y++) {
                        if (perimeter && y <= baseY + 1) {
                            world.setBlockState(x, y, z, platformState);
                        } else if (!perimeter && y <= baseY + 1) {
                            world.setBlockState(x, y, z, waterState);
                        } else {
                            world.setBlockState(x, y, z, air);
                        }
                    }
                }
            }
            underwaterFeet = new Vec3(basinMinX + 3.0, baseY, basinMinZ + 3.0);
            aboveWaterFeet = new Vec3(maxX + 0.5, baseY + 1.0, centerZ + 0.5);
            double dx = (basinMinX + 3.0) - aboveWaterFeet.x();
            double dz = (basinMinZ + 3.0) - aboveWaterFeet.z();
            aboveWaterYaw = (float) Math.toDegrees(Math.atan2(-dx, -dz));
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            aboveWaterPitch = (float) Math.toDegrees(Math.atan2(
                    (baseY + 1.875) - (aboveWaterFeet.y() + 1.62), horizontal));
        }

        // 可选熔岩盆：当液体方块其 id 包含时放置在水盆旁边
        // “熔岩”已注册（基本内容或其他模组）；通用的渲染器不需要改变。
        Block lava = findPath(blocks, "lava");
        if (lava == null) {
            lava = findPathContaining(blocks, "lava");
        }
        if (lava != null && !lava.settings().liquid()) {
            lava = null;
        }
        if (lava != null) {
            BlockState lavaState = fullLiquidState(lava);
            int lavaMinX = basinMaxX + 4;
            int lavaMaxX = lavaMinX + 5;
            for (int x = lavaMinX; x <= lavaMaxX; x++) {
                for (int z = basinMinZ; z <= basinMaxZ; z++) {
                    world.setBlockState(x, baseY - 1, z, platformState);
                    boolean perimeter = x == lavaMinX || x == lavaMaxX
                            || z == basinMinZ || z == basinMaxZ;
                    for (int y = baseY; y <= baseY + 4; y++) {
                        if (perimeter && y <= baseY + 1) {
                            world.setBlockState(x, y, z, platformState);
                        } else if (!perimeter && y <= baseY + 1) {
                            world.setBlockState(x, y, z, lavaState);
                        } else {
                            world.setBlockState(x, y, z, air);
                        }
                    }
                }
            }
        }

        // Lit-方块在盆地边缘周围展示通用发光粒子发射器。
        List<ResourceLocation> sortedBlocks = new ArrayList<>(blocks.locations());
        sortedBlocks.sort(Comparator.naturalOrder());
        int litPlaced = 0;
        int[][] litSpots = {
                {basinMinX, baseY + 2, basinMinZ},
                {basinMaxX, baseY + 2, basinMaxZ},
                {minX, baseY + 1, maxZ}
        };
        for (ResourceLocation location : sortedBlocks) {
            Block block = blocks.getOrThrow(location);
            if (block.settings().lightEmission() <= 0 || block.settings().liquid()) {
                continue;
            }
            BlockState state = block.defaultState();
            BlockState lit = stateWith(block, "lit", "true");
            if (lit != null) {
                state = lit;
            }
            int[] spot = litSpots[Math.min(litPlaced, litSpots.length - 1)];
            world.setBlockState(spot[0], spot[1], spot[2], state);
            litPlaced++;
            if (litPlaced >= 3) {
                break;
            }
        }

        // 平台旁边的专用真实突破目标，用于通过 BlockActions 捕获碎片。
        Block dirt = findPath(blocks, "oak_log");
        if (dirt == null) {
            dirt = findPath(blocks, "dirt");
        }
        Block debrisBlock = dirt != null ? dirt : platform;
        int debrisX = centerX + 1;
        int debrisZ = maxZ;
        BlockPos debrisTarget = new BlockPos(debrisX, baseY + 1, debrisZ);
        world.setBlockState(debrisTarget, debrisBlock.defaultState());
        return new DemoLayout(underwaterFeet, debrisTarget, aboveWaterFeet, aboveWaterYaw, aboveWaterPitch);
    }

    private static Item demoItem(Registry<Item> items) {
        List<ResourceLocation> ids = new ArrayList<>(items.locations());
        ids.sort(Comparator.naturalOrder());
        for (ResourceLocation id : ids) {
            Item item = items.getOrThrow(id);
            if (item.settings().placeableBlock().isEmpty()) {
                return item;
            }
        }
        return items.getOrThrow(ids.getFirst());
    }

    private static BlockState fullLiquidState(Block liquid) {
        BlockState state = liquid.defaultState();
        for (BlockState candidate : liquid.states()) {
            if (dev.modvoxel.client.world.LiquidState.level(candidate) == 8
                    && !dev.modvoxel.client.world.LiquidState.falling(candidate)) {
                return candidate;
            }
        }
        return state;
    }

    private static BlockState stateWith(Block block, String propertyName, String valueText) {
        for (BlockState state : block.states()) {
            Object value = state.values().get(propertyName);
            if (value != null && value.toString().equalsIgnoreCase(valueText)) {
                return state;
            }
        }
        return null;
    }

    private static Block firstBlock(Registry<Block> blocks, String... paths) {
        for (String path : paths) {
            Block block = findPath(blocks, path);
            if (block != null) {
                return block;
            }
        }
        return null;
    }

    private static Block findPath(Registry<Block> blocks, String path) {
        for (ResourceLocation location : blocks.locations()) {
            if (location.path().equals(path)) {
                return blocks.getOrThrow(location);
            }
        }
        return null;
    }

    private static Block findPathEnding(Registry<Block> blocks, String suffix) {
        List<ResourceLocation> locations = new ArrayList<>(blocks.locations());
        locations.sort(Comparator.naturalOrder());
        for (ResourceLocation location : locations) {
            if (location.path().endsWith(suffix)) {
                return blocks.getOrThrow(location);
            }
        }
        return null;
    }

    private static Block findPathContaining(Registry<Block> blocks, String text) {
        List<ResourceLocation> locations = new ArrayList<>(blocks.locations());
        locations.sort(Comparator.naturalOrder());
        for (ResourceLocation location : locations) {
            if (location.path().contains(text)) {
                return blocks.getOrThrow(location);
            }
        }
        return null;
    }
}
