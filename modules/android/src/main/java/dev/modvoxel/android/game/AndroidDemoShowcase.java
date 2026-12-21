package dev.modvoxel.android.game;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.player.PlayerBody;
import dev.modvoxel.client.world.LiquidAppearance;
import dev.modvoxel.client.world.LiquidState;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 仅适用于 Android 的液体验证视觉演示设置。它通常从 {@code BlockSettings.liquid()}、{@code FluidSettings} 和 {@link LiquidAppearance} 发现液体方块（从不具体内容 ID 或计数），并在生成点附近构建盆地，以便可以在设备上捕获动画水/熔岩、水下雾和熔岩雾。
 */
public final class AndroidDemoShowcase {

    /** 相机/脚的姿势用于一个演示视图。 */
    public record View(Vec3 feet, float yawDegrees, float pitchDegrees) {
        public View {
            Objects.requireNonNull(feet, "feet");
            if (!Float.isFinite(yawDegrees) || !Float.isFinite(pitchDegrees)) {
                throw new IllegalArgumentException("Demo view angles must be finite");
            }
        }
    }

    /** 可用的演示视图以及用于构建它们的已发现的液体 ID。 */
    public record DemoLayout(
            View waterAbove,
            View waterInside,
            View lavaAbove,
            View lavaInside,
            List<ResourceLocation> liquidIds) {
        public DemoLayout {
            Objects.requireNonNull(liquidIds, "liquidIds");
            liquidIds = List.copyOf(liquidIds);
        }
    }

    private record Basin(Block block, LiquidAppearance.Kind kind, int minX, int maxX, int minZ, int maxZ) {
        Vec3 center(double y) {
            return new Vec3(minX + 3.0, y, minZ + 3.0);
        }
    }

    private AndroidDemoShowcase() {
    }

    /**
     * 在玩家的生成附近为第一个发现的类水和熔岩液体方块（如果存在则加上一种自定义液体）建造盆地，并返回每个可到达盆地的视图。
     */
    public static Optional<DemoLayout> populate(World world, AndroidPlayer player) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(player, "player");
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Registry<Fluid> fluids = world.registries().registry(Registries.FLUID);
        Map<LiquidAppearance.Kind, Block> byKind = new EnumMap<>(LiquidAppearance.Kind.class);
        List<ResourceLocation> locations = new ArrayList<>(blocks.locations());
        locations.sort(Comparator.naturalOrder());
        for (ResourceLocation id : locations) {
            Block block = blocks.getOrThrow(id);
            if (!block.settings().liquid()) {
                continue;
            }
            Fluid fluid = LiquidAppearance.findFluid(fluids, id);
            LiquidAppearance appearance = LiquidAppearance.forBlock(block, fluid, id);
            byKind.putIfAbsent(appearance.kind(), block);
        }
        List<Block> selected = new ArrayList<>();
        if (byKind.containsKey(LiquidAppearance.Kind.WATER)) {
            selected.add(byKind.get(LiquidAppearance.Kind.WATER));
        }
        if (byKind.containsKey(LiquidAppearance.Kind.LAVA)) {
            selected.add(byKind.get(LiquidAppearance.Kind.LAVA));
        }
        if (selected.size() < 2 && byKind.containsKey(LiquidAppearance.Kind.CUSTOM)) {
            selected.add(byKind.get(LiquidAppearance.Kind.CUSTOM));
        }
        if (selected.isEmpty()) {
            return Optional.empty();
        }

        Vec3 feet = player.feetPosition();
        double yaw = Math.toRadians(player.yawDegrees());
        double forwardX = -Math.sin(yaw);
        double forwardZ = -Math.cos(yaw);
        int baseY = (int) Math.floor(feet.y());
        int centerX = (int) Math.floor(feet.x() + forwardX * 6.0);
        int centerZ = (int) Math.floor(feet.z() + forwardZ * 6.0);
        Block support = world.getBlockState(
                (int) Math.floor(feet.x()), baseY - 1, (int) Math.floor(feet.z())).block();
        if (support.settings().liquid()) {
            support = firstSolidBlock(blocks);
        }
        BlockState platformState = support.defaultState();
        BlockState air = world.emptyState();

        List<Basin> basins = new ArrayList<>();
        int nextMinX = centerX + 6;
        for (Block block : selected) {
            ResourceLocation id = keyOf(blocks, block);
            Fluid fluid = id == null ? null : LiquidAppearance.findFluid(fluids, id);
            LiquidAppearance appearance = LiquidAppearance.forBlock(block, fluid, id);
            int minX = nextMinX;
            int maxX = minX + 5;
            int minZ = centerZ - 2;
            int maxZ = minZ + 5;
            basins.add(new Basin(block, appearance.kind(), minX, maxX, minZ, maxZ));
            nextMinX = maxX + 5;
        }

        int platformMinX = centerX - 4;
        int platformMaxX = basins.get(basins.size() - 1).maxX() + 1;
        int platformMinZ = centerZ - 4;
        int platformMaxZ = centerZ + 5;
        for (int x = platformMinX; x <= platformMaxX; x++) {
            for (int z = platformMinZ; z <= platformMaxZ; z++) {
                world.setBlockState(x, baseY, z, platformState);
                for (int y = baseY + 1; y <= baseY + 5; y++) {
                    world.setBlockState(x, y, z, air);
                }
            }
        }
        for (Basin basin : basins) {
            BlockState liquidState = fullLiquidState(basin.block());
            for (int x = basin.minX(); x <= basin.maxX(); x++) {
                for (int z = basin.minZ(); z <= basin.maxZ(); z++) {
                    world.setBlockState(x, baseY - 1, z, platformState);
                    boolean perimeter = x == basin.minX() || x == basin.maxX()
                            || z == basin.minZ() || z == basin.maxZ();
                    for (int y = baseY; y <= baseY + 5; y++) {
                        if (y > baseY + 1) {
                            world.setBlockState(x, y, z, air);
                        } else if (perimeter) {
                            world.setBlockState(x, y, z, platformState);
                        } else {
                            world.setBlockState(x, y, z, liquidState);
                        }
                    }
                }
            }
        }

        Basin primary = basins.get(0);
        Basin lava = basins.stream()
                .filter(basin -> basin.kind() == LiquidAppearance.Kind.LAVA)
                .findFirst()
                .orElse(null);
        View waterAbove = aboveView(primary, baseY);
        View waterInside = new View(primary.center(baseY), 0.0f, 0.0f);
        View lavaAbove = lava == null ? null : aboveView(lava, baseY);
        View lavaInside = lava == null ? null : new View(lava.center(baseY), 0.0f, 0.0f);
        List<ResourceLocation> liquidIds = new ArrayList<>(basins.size());
        for (Basin basin : basins) {
            ResourceLocation id = keyOf(blocks, basin.block());
            if (id != null) {
                liquidIds.add(id);
            }
        }
        return Optional.of(new DemoLayout(
                waterAbove, waterInside, lavaAbove, lavaInside, liquidIds));
    }

    /**
     * 将玩家传送到请求的演示视图。支持的视图有 {@code water}（主盆地上方）、{@code underwater}（主盆地内部）、{@code lava}（熔岩盆地上方）和
     * {@code lava-inside}（熔岩盆地内部）。未知或不可用的视图会回退到第一个可用的姿势；当没有可用的内容时，返回应用的视图名称或 null。
     */
    public static String applyView(AndroidPlayer player, DemoLayout layout, String requested) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(layout, "layout");
        String view = requested == null || requested.isBlank()
                ? "water" : requested.trim().toLowerCase(Locale.ROOT);
        View selected = switch (view) {
            case "underwater" -> layout.waterInside() != null ? layout.waterInside() : layout.waterAbove();
            case "lava" -> layout.lavaAbove() != null ? layout.lavaAbove() : layout.waterAbove();
            case "lava-inside", "lava_inside", "lava-underwater" ->
                    layout.lavaInside() != null ? layout.lavaInside() : layout.waterInside();
            default -> layout.waterAbove();
        };
        if (selected == null) {
            return null;
        }
        player.body().teleport(selected.feet());
        player.body().setYawDegrees(selected.yawDegrees());
        player.body().setPitchDegrees(selected.pitchDegrees());
        player.setFlying(false);
        return switch (view) {
            case "underwater" -> layout.waterInside() != null ? "underwater" : "water";
            case "lava" -> layout.lavaAbove() != null ? "lava" : "water";
            case "lava-inside", "lava_inside", "lava-underwater" ->
                    layout.lavaInside() != null ? "lava-inside" : "water";
            default -> "water";
        };
    }

    private static View aboveView(Basin basin, int baseY) {
        Vec3 feet = new Vec3(basin.minX() - 1.5, baseY + 1.0, basin.minZ() + 3.0);
        Vec3 target = basin.center(baseY + 1.875);
        double dx = target.x() - feet.x();
        double dz = target.z() - feet.z();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, -dz));
        double eyeY = feet.y() + PlayerBody.EYE_HEIGHT;
        float pitch = (float) Math.toDegrees(Math.atan2(target.y() - eyeY, Math.max(0.001, horizontal)));
        return new View(feet, yaw, pitch);
    }

    private static BlockState fullLiquidState(Block liquid) {
        for (BlockState state : liquid.states()) {
            if (LiquidState.level(state) == 8 && !LiquidState.falling(state)) {
                return state;
            }
        }
        return liquid.defaultState();
    }

    private static Block firstSolidBlock(Registry<Block> blocks) {
        List<ResourceLocation> locations = new ArrayList<>(blocks.locations());
        locations.sort(Comparator.naturalOrder());
        for (ResourceLocation id : locations) {
            Block block = blocks.getOrThrow(id);
            if (block.settings().solid() && !block.settings().liquid()) {
                return block;
            }
        }
        throw new IllegalStateException("No solid block available for Android demo platform");
    }

    private static ResourceLocation keyOf(Registry<Block> blocks, Block block) {
        return blocks.keyOf(block).map(key -> key.location()).orElse(null);
    }
}
