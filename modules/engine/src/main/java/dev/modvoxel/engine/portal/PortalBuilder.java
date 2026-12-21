package dev.modvoxel.engine.portal;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * 确定性传送门框架构建与点燃工具。标准传送门为竖直平面上的 2x3 内部空间，
 * 框架由 4x5 外沿方块组成；检测对 X 轴和 Z 轴两个方向都适用。
 */
public final class PortalBuilder {

    private PortalBuilder() {
    }

    /** 在包含 {@code pos} 的位置查找有效框架并点燃，返回是否成功。 */
    public static boolean tryIgnite(World world, BlockPos pos, PortalLink link) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(link, "link");
        if (tryIgniteHorizontal(world, pos, link)) {
            return true;
        }
        for (boolean alongX : new boolean[] {true, false}) {
            for (int bottomOffset = 0; bottomOffset >= -2; bottomOffset--) {
                for (int sideOffset = 0; sideOffset >= -1; sideOffset--) {
                    int bottomX = alongX ? pos.x() + sideOffset : pos.x();
                    int bottomZ = alongX ? pos.z() : pos.z() + sideOffset;
                    BlockPos bottom = new BlockPos(bottomX, pos.y() + bottomOffset, bottomZ);
                    if (hasValidFrame(world, bottom, alongX, link.frameBlock())
                            && interiorReplaceable(world, bottom, alongX, link.portalBlock())) {
                        fillPortal(world, bottom, alongX, link.portalBlock());
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 检查水平 5x5 外沿（四角空缺）的末地风格框架并点燃 3x3 传送门。 */
    private static boolean tryIgniteHorizontal(World world, BlockPos pos, PortalLink link) {
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Block frame = blocks.getOrThrow(link.frameBlock());
        Block portal = blocks.getOrThrow(link.portalBlock());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int centerX = pos.x() + dx;
                int centerZ = pos.z() + dz;
                boolean valid = true;
                for (int rx = -2; rx <= 2 && valid; rx++) {
                    for (int rz = -2; rz <= 2; rz++) {
                        int ax = Math.abs(rx);
                        int az = Math.abs(rz);
                        if (ax == 2 && az == 2) {
                            continue;
                        }
                        if (ax < 2 && az < 2) {
                            BlockState state = world.getBlockState(centerX + rx, pos.y(), centerZ + rz);
                            if (state.block() != portal && state.block().settings().solid()) {
                                valid = false;
                                break;
                            }
                        } else if (world.getBlockState(centerX + rx, pos.y(), centerZ + rz).block() != frame) {
                            valid = false;
                            break;
                        }
                    }
                }
                if (!valid) {
                    continue;
                }
                for (int px = -1; px <= 1; px++) {
                    for (int pz = -1; pz <= 1; pz++) {
                        world.setBlockState(new BlockPos(centerX + px, pos.y(), centerZ + pz), portal.defaultState());
                    }
                }
                return true;
            }
        }
        return false;
    }

    /** 检查给定底部内部坐标是否存在指定框架。 */
    public static boolean hasValidFrame(World world, BlockPos bottomInterior, boolean alongX, ResourceLocation frameBlock) {
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Block frame = blocks.getOrThrow(frameBlock);
        int width = 2;
        int height = 3;
        for (int along = -1; along <= width; along++) {
            for (int y = -1; y <= height; y++) {
                boolean boundary = y == -1 || y == height || along == -1 || along == width;
                if (!boundary) {
                    continue;
                }
                BlockPos position = framePosition(bottomInterior, alongX, along, y);
                if (!isBlock(world, position, frame)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** 在给定底部内部坐标构建框架并填充传送门方块。 */
    public static void buildPortal(
            World world,
            BlockPos bottomInterior,
            boolean alongX,
            ResourceLocation frameBlockId,
            ResourceLocation portalBlockId) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(bottomInterior, "bottomInterior");
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Block frame = blocks.getOrThrow(frameBlockId);
        Block portal = blocks.getOrThrow(portalBlockId);
        if (!world.containsY(bottomInterior.y() - 1) || !world.containsY(bottomInterior.y() + 3)) {
            throw new IllegalArgumentException("Portal frame at " + bottomInterior + " exceeds world bounds");
        }
        for (int along = -1; along <= 2; along++) {
            for (int y = -1; y <= 3; y++) {
                boolean boundary = y == -1 || y == 3 || along == -1 || along == 2;
                if (boundary) {
                    world.setBlockState(framePosition(bottomInterior, alongX, along, y), frame.defaultState());
                }
            }
        }
        for (int along = 0; along <= 1; along++) {
            for (int y = 0; y <= 2; y++) {
                world.setBlockState(framePosition(bottomInterior, alongX, along, y), portal.defaultState());
            }
        }
    }

    /** 判断某方块位置是否是指定传送门方块。 */
    public static boolean isPortal(World world, BlockPos pos, ResourceLocation portalBlockId) {
        if (!world.containsY(pos.y())) {
            return false;
        }
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Optional<Block> portal = blocks.get(portalBlockId);
        return portal.isPresent() && world.getBlockState(pos).block() == portal.get();
    }

    /** 在给定中心的可搜索立方体范围内寻找最近的传送门方块，找不到返回空。 */
    public static Optional<BlockPos> findPortalNear(
            World world, double centerX, double centerY, double centerZ, int radius, ResourceLocation portalBlockId) {
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Block portal = blocks.get(portalBlockId).orElse(null);
        if (portal == null || radius < 0) {
            return Optional.empty();
        }
        int cx = (int) Math.floor(centerX);
        int cy = (int) Math.floor(centerY);
        int cz = (int) Math.floor(centerZ);
        int minY = Math.max(world.minY(), cy - radius - 16);
        int maxY = Math.min(world.maxYExclusive() - 1, cy + radius + 16);
        BlockPos best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                for (int y = minY; y <= maxY; y++) {
                    BlockPos candidate = new BlockPos(x, y, z);
                    if (world.getBlockState(candidate).block() != portal) {
                        continue;
                    }
                    double distance = (x + 0.5 - centerX) * (x + 0.5 - centerX)
                            + (y - centerY) * (y - centerY)
                            + (z + 0.5 - centerZ) * (z + 0.5 - centerZ);
                    if (distance < bestDistance
                            || (distance == bestDistance && (best == null || candidate.compareTo(best) < 0))) {
                        bestDistance = distance;
                        best = candidate;
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean interiorReplaceable(World world, BlockPos bottomInterior, boolean alongX, ResourceLocation portalBlockId) {
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Block portal = blocks.getOrThrow(portalBlockId);
        for (int along = 0; along <= 1; along++) {
            for (int y = 0; y <= 2; y++) {
                BlockState state = world.getBlockState(framePosition(bottomInterior, alongX, along, y));
                if (state.block() != portal && state.block().settings().solid()) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void fillPortal(World world, BlockPos bottomInterior, boolean alongX, ResourceLocation portalBlockId) {
        Block portal = world.registries().registry(Registries.BLOCK).getOrThrow(portalBlockId);
        for (int along = 0; along <= 1; along++) {
            for (int y = 0; y <= 2; y++) {
                world.setBlockState(framePosition(bottomInterior, alongX, along, y), portal.defaultState());
            }
        }
    }

    private static boolean isBlock(World world, BlockPos position, Block expected) {
        return world.containsY(position.y()) && world.getBlockState(position).block() == expected;
    }

    private static BlockPos framePosition(BlockPos bottomInterior, boolean alongX, int along, int y) {
        int x = alongX ? bottomInterior.x() + along : bottomInterior.x();
        int z = alongX ? bottomInterior.z() : bottomInterior.z() + along;
        return new BlockPos(x, bottomInterior.y() + y, z);
    }
}
