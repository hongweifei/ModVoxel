package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Aabb;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.BlockUseEvent;
import dev.modvoxel.engine.block.StationInteractions;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityStepEvent;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.entity.ProjectileHitEvent;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.redstone.RedstoneComponent;
import dev.modvoxel.engine.redstone.RedstoneContext;
import dev.modvoxel.engine.redstone.RedstoneEngine;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/** 基础模组红石元件实现；所有状态均写入方块属性或方块实体数据以便持久化。 */
final class RedstoneComponents {

    private static final int FULL_POWER = 15;
    private static final int MAX_PISTON_PUSH = 12;
    private static final int TORCH_BURNOUT_TOGGLES = 60;
    private static final int TORCH_BURNOUT_TICKS = 60;
    private static final int DAY_LENGTH_TICKS = 24_000;
    private static final ResourceLocation REDSTONE_BLOCK_ID =
            ResourceLocation.of("modvoxel.minerals", "redstone_block");

    private RedstoneComponents() {
    }

    static void register(RedstoneEngine engine, ModContext modContext) {
        TargetComponent target = new TargetComponent();
        engine.registerComponent(id("redstone_torch"), new TorchComponent());
        engine.registerComponent(id("redstone_wall_torch"), new TorchComponent());
        engine.registerComponent(id("lever"), new LeverComponent());
        engine.registerComponent(id("repeater"), new RepeaterComponent());
        engine.registerComponent(id("comparator"), new ComparatorComponent());
        engine.registerComponent(id("redstone_lamp"), new LampComponent());
        engine.registerComponent(id("dispenser"), new EjectorComponent(true));
        engine.registerComponent(id("dropper"), new EjectorComponent(false));
        engine.registerComponent(id("hopper"), new HopperComponent());
        engine.registerComponent(id("observer"), new ObserverComponent());
        engine.registerComponent(id("piston"), new PistonComponent());
        engine.registerComponent(id("sticky_piston"), new PistonComponent());
        engine.registerComponent(id("piston_head"), new PistonHeadComponent());
        engine.registerComponent(id("daylight_detector"), new DaylightDetectorComponent());
        engine.registerComponent(id("tripwire"), new TripwireComponent());
        engine.registerComponent(id("tripwire_hook"), new TripwireHookComponent());
        engine.registerComponent(id("powered_rail"), new PoweredRailComponent());
        engine.registerComponent(id("activator_rail"), new PoweredRailComponent());
        engine.registerComponent(id("detector_rail"), new DetectorRailComponent());
        engine.registerComponent(id("light_weighted_pressure_plate"), new PressurePlateComponent("", 1));
        engine.registerComponent(id("heavy_weighted_pressure_plate"), new PressurePlateComponent("", 10));
        engine.registerComponent(REDSTONE_BLOCK_ID, new RedstoneBlockComponent());
        engine.setComponentResolver((block, blockId) -> resolveGeneric(block, blockId, target));
        modContext.events().subscribe(ProjectileHitEvent.class, event -> {
            if (event.hit().blockPosition().isEmpty()) {
                return;
            }
            World world = event.world();
            BlockPos position = event.hit().blockPosition().get();
            BlockState state = world.getLoadedBlockStateOrNull(position.x(), position.y(), position.z());
            if (state == null) {
                return;
            }
            ResourceLocation id = world.registries().registry(Registries.BLOCK)
                    .keyOf(state.block()).map(key -> key.location()).orElse(null);
            if (id == null || !id.path().equals("target")) {
                return;
            }
            target.recordHit(world, position);
            engine.scheduleUpdate(world, position, state.block(), 20L);
            engine.notifyNeighbors(world, position);
        });
    }

    private static RedstoneComponent resolveGeneric(
            Block block, ResourceLocation blockId, TargetComponent target) {
        String path = blockId.path();
        if (blockId.equals(REDSTONE_BLOCK_ID)) {
            return new RedstoneBlockComponent();
        }
        if (path.equals("target")) {
            return target;
        }
        if (path.endsWith("_door") && block.hasProperty("open") && block.hasProperty("powered")) {
            return new DoorComponent();
        }
        if (path.endsWith("_trapdoor") && block.hasProperty("open") && block.hasProperty("powered")) {
            return new TrapdoorComponent();
        }
        if (path.endsWith("_fence_gate") && block.hasProperty("open")) {
            return new FenceGateComponent();
        }
        if (path.endsWith("_button") && block.hasProperty("powered")) {
            return new ButtonComponent(path);
        }
        if (path.endsWith("_pressure_plate") && block.hasProperty("powered")) {
            return new PressurePlateComponent(path, 0);
        }
        return null;
    }

    private static ResourceLocation id(String path) {
        return BaseRedstoneContent.id(path);
    }

    private static Block block(World world, String path) {
        return world.registries().registry(Registries.BLOCK).getOrThrow(id(path));
    }

    private static boolean isReplaceable(BlockState state) {
        return BlockActions.canReplaceForPlacement(state);
    }

    private static Direction[] perpendiculars(Direction facing) {
        if (facing == Direction.NORTH || facing == Direction.SOUTH) {
            return new Direction[] {Direction.EAST, Direction.WEST};
        }
        if (facing == Direction.EAST || facing == Direction.WEST) {
            return new Direction[] {Direction.NORTH, Direction.SOUTH};
        }
        return new Direction[0];
    }

    private static boolean anyEntityAt(World world, BlockPos position) {
        return plateSignal(world, position, 0) > 0;
    }

    /** 计算压板/测重压板的确定性实体信号；{@code weight == 0} 返回 15 或 0。 */
    private static int plateSignal(World world, BlockPos position, int weight) {
        Aabb box = Aabb.ofBlock(position);
        int signal = 0;
        for (Entity entity : world.entities()) {
            if (entity.isDead() || !entity.boundingBox().intersects(box)) {
                continue;
            }
            if (weight <= 0) {
                return FULL_POWER;
            }
            int units = entity instanceof ItemEntity item ? Math.max(1, item.stack().count()) : 1;
            signal += units * weight;
            if (signal >= FULL_POWER) {
                return FULL_POWER;
            }
        }
        return Math.min(FULL_POWER, signal);
    }

    private static int containerComparatorSignal(World world, BlockPos position) {
        BlockEntity blockEntity = world.getBlockEntity(position).orElse(null);
        if (blockEntity == null || !blockEntity.hasInventory()) {
            return 0;
        }
        Inventory inventory = blockEntity.inventoryOrThrow();
        double fullness = 0.0;
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (!stack.isEmpty()) {
                fullness += stack.count() / (double) stack.maxStackSize();
            }
        }
        if (fullness <= 0.0) {
            return 0;
        }
        double average = fullness / inventory.size();
        int signal = 1 + (int) Math.floor(average * 14.0);
        return Math.max(1, Math.min(FULL_POWER, signal));
    }

    private static boolean isDiodePointingInto(World world, BlockPos neighborPosition, BlockPos target) {
        BlockState neighbor = world.getLoadedBlockStateOrNull(
                neighborPosition.x(), neighborPosition.y(), neighborPosition.z());
        if (neighbor == null) {
            return false;
        }
        ResourceLocation id = world.registries().registry(Registries.BLOCK)
                .keyOf(neighbor.block()).map(key -> key.location()).orElse(null);
        if (id == null || !(id.path().equals("repeater") || id.path().equals("comparator")
                || id.path().endsWith("_repeater") || id.path().endsWith("_comparator"))) {
            return false;
        }
        if (!neighbor.values().containsKey("facing") || !neighbor.values().containsKey("powered")) {
            return false;
        }
        Direction facing = RedstoneState.direction(neighbor, "facing", Direction.NORTH);
        if (!neighborPosition.offset(facing).equals(target)) {
            return false;
        }
        if (RedstoneState.integer(neighbor, "power", 0) > 0) {
            return true;
        }
        return RedstoneState.bool(neighbor, "powered", false);
    }

    // ------------------------------------------------------------------ 火把与拉杆

    private static final class TorchComponent implements RedstoneComponent {
        private static final class BurnoutState {
            int toggles;
            long lastToggleTick = Long.MIN_VALUE;
            long burnoutUntil;
            boolean burnedOut;
        }

        private final Map<World, Map<BlockPos, BurnoutState>> states = new WeakHashMap<>();

        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return RedstoneState.bool(state, "lit", true) ? FULL_POWER : 0;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            if (!RedstoneState.bool(state, "lit", true)) {
                return 0;
            }
            return position.offset(side).equals(supportPosition(state, position)) ? FULL_POWER : 0;
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            World world = context.world();
            BlockPos support = supportPosition(state, position);
            BlockState supportState = context.loadedState(support);
            if (supportState == null || !supportState.block().settings().solid()) {
                world.setBlockState(position, world.emptyState());
                removeState(world, position);
                return;
            }
            long tick = context.currentTick();
            Map<BlockPos, BurnoutState> worldStates = states.computeIfAbsent(world, ignored -> new HashMap<>());
            BurnoutState burnout = worldStates.computeIfAbsent(position, ignored -> new BurnoutState());
            if (burnout.burnedOut) {
                if (tick >= burnout.burnoutUntil) {
                    burnout.burnedOut = false;
                    burnout.toggles = 0;
                    burnout.burnoutUntil = 0;
                } else {
                    if (RedstoneState.bool(state, "lit", true)) {
                        world.setBlockState(position, RedstoneState.with(state, "lit", false));
                    }
                    scheduleBurnout(context, position, state, burnout, tick);
                    return;
                }
            }
            boolean powered = context.inputPowerExcluding(support, position) > 0;
            boolean desiredLit = !powered;
            boolean currentLit = RedstoneState.bool(state, "lit", true);
            if (desiredLit == currentLit) {
                return;
            }
            if (burnout.lastToggleTick != Long.MIN_VALUE && tick - burnout.lastToggleTick <= 1L) {
                burnout.toggles++;
            } else {
                burnout.toggles = 1;
            }
            burnout.lastToggleTick = tick;
            if (burnout.toggles >= TORCH_BURNOUT_TOGGLES) {
                burnout.burnedOut = true;
                burnout.burnoutUntil = tick + TORCH_BURNOUT_TICKS;
                burnout.toggles = 0;
                desiredLit = false;
                scheduleBurnout(context, position, state, burnout, tick);
            }
            world.setBlockState(position, RedstoneState.with(state, "lit", desiredLit));
        }

        private static void scheduleBurnout(
                RedstoneContext context, BlockPos position, BlockState state, BurnoutState burnout, long tick) {
            long remaining = Math.max(1L, burnout.burnoutUntil - tick);
            if (!context.hasScheduledUpdate(position, state.block())) {
                context.scheduleUpdate(position, state.block(), remaining);
            }
        }

        @Override
        public void onScheduledUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            onUpdate(context, position, state);
        }

        private void removeState(World world, BlockPos position) {
            Map<BlockPos, BurnoutState> map = states.get(world);
            if (map != null) {
                map.remove(position);
            }
        }

        private static BlockPos supportPosition(BlockState state, BlockPos position) {
            if (state.values().containsKey("facing")) {
                return position.offset(RedstoneState.direction(state, "facing", Direction.NORTH));
            }
            return position.below();
        }
    }

    private static final class LeverComponent implements RedstoneComponent {
        @Override
        public boolean onUse(RedstoneContext context, BlockUseEvent event) {
            BlockState state = event.state();
            boolean powered = RedstoneState.bool(state, "powered", false);
            event.world().setBlockState(event.position(),
                    RedstoneState.with(state, "powered", !powered));
            return true;
        }

        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return RedstoneState.bool(state, "powered", false) ? FULL_POWER : 0;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return RedstoneState.bool(state, "powered", false) ? FULL_POWER : 0;
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            String face = RedstoneState.text(state, "face", "floor");
            BlockPos support = switch (face) {
                case "ceiling" -> position.above();
                case "wall" -> position.offset(RedstoneState.direction(state, "facing", Direction.NORTH));
                default -> position.below();
            };
            BlockState supportState = context.loadedState(support);
            if (supportState == null || !supportState.block().settings().solid()) {
                context.world().setBlockState(position, context.world().emptyState());
            }
        }
    }

    private static final class RedstoneBlockComponent implements RedstoneComponent {
        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return FULL_POWER;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return FULL_POWER;
        }
    }

    /** 标靶：被射弹命中后输出 20 刻脉冲；功率按世界刻瞬时保存，不改变无属性方块状态。 */
    private static final class TargetComponent implements RedstoneComponent {
        private final Map<World, Map<BlockPos, Long>> active = new WeakHashMap<>();

        void recordHit(World world, BlockPos position) {
            active.computeIfAbsent(world, ignored -> new HashMap<>())
                    .put(position, world.currentTick() + 20L);
        }

        private boolean isPowered(World world, BlockPos position) {
            Map<BlockPos, Long> map = active.get(world);
            if (map == null) {
                return false;
            }
            Long until = map.get(position);
            return until != null && world.currentTick() < until;
        }

        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return isPowered(context.world(), position) ? FULL_POWER : 0;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return isPowered(context.world(), position) ? FULL_POWER : 0;
        }

        @Override
        public void onScheduledUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            Map<BlockPos, Long> map = active.get(context.world());
            if (map != null) {
                Long until = map.get(position);
                if (until == null || context.currentTick() >= until) {
                    map.remove(position);
                }
            }
            context.notifyNeighbors(position);
        }
    }

    // ------------------------------------------------------------------ 中继器与比较器

    private static final class RepeaterComponent implements RedstoneComponent {
        @Override
        public boolean onUse(RedstoneContext context, BlockUseEvent event) {
            BlockState state = event.state();
            int delay = RedstoneState.integer(state, "delay", 1);
            int next = delay >= 4 ? 1 : delay + 1;
            event.world().setBlockState(event.position(), RedstoneState.with(state, "delay", next));
            return true;
        }

        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            return RedstoneState.bool(state, "powered", false) && side == facing ? FULL_POWER : 0;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            return RedstoneState.bool(state, "powered", false) && side == facing ? FULL_POWER : 0;
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            boolean locked = isLocked(context.world(), position, facing);
            BlockState updated = state;
            if (RedstoneState.bool(updated, "locked", false) != locked) {
                updated = RedstoneState.with(updated, "locked", locked);
                context.world().setBlockState(position, updated);
            }
            if (locked) {
                context.cancelScheduledUpdate(position, state.block());
                return;
            }
            boolean input = context.inputPowerFrom(position, facing.opposite()) > 0;
            boolean powered = RedstoneState.bool(updated, "powered", false);
            if (input == powered) {
                context.cancelScheduledUpdate(position, state.block());
                return;
            }
            if (!context.hasScheduledUpdate(position, state.block())) {
                int delay = Math.max(1, Math.min(4, RedstoneState.integer(updated, "delay", 1)));
                context.scheduleUpdate(position, state.block(), delay * 2L);
            }
        }

        @Override
        public void onScheduledUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            if (isLocked(context.world(), position, facing)) {
                return;
            }
            boolean input = context.inputPowerFrom(position, facing.opposite()) > 0;
            if (RedstoneState.bool(state, "powered", false) != input) {
                context.world().setBlockState(position, RedstoneState.with(state, "powered", input));
            }
        }

        private static boolean isLocked(World world, BlockPos position, Direction facing) {
            for (Direction side : perpendiculars(facing)) {
                BlockPos neighbor = position.offset(side);
                if (isDiodePointingInto(world, neighbor, position)) {
                    return true;
                }
            }
            return false;
        }
    }

    private static final class ComparatorComponent implements RedstoneComponent {
        @Override
        public boolean onUse(RedstoneContext context, BlockUseEvent event) {
            BlockState state = event.state();
            String mode = RedstoneState.text(state, "mode", "compare");
            String next = mode.equals("compare") ? "subtract" : "compare";
            event.world().setBlockState(event.position(), RedstoneState.with(state, "mode", next));
            return true;
        }

        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            return side == facing ? RedstoneState.integer(state, "power", 0) : 0;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            return side == facing ? RedstoneState.integer(state, "power", 0) : 0;
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            int desired = desiredPower(context, position, state);
            if (desired == RedstoneState.integer(state, "power", 0)
                    && RedstoneState.bool(state, "powered", false) == (desired > 0)) {
                context.cancelScheduledUpdate(position, state.block());
                return;
            }
            if (!context.hasScheduledUpdate(position, state.block())) {
                context.scheduleUpdate(position, state.block(), 2L);
            }
        }

        @Override
        public void onScheduledUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            int desired = desiredPower(context, position, state);
            BlockState updated = RedstoneState.with(state, "power", desired);
            updated = RedstoneState.with(updated, "powered", desired > 0);
            if (!updated.equals(state)) {
                context.world().setBlockState(position, updated);
            }
        }

        private static int desiredPower(RedstoneContext context, BlockPos position, BlockState state) {
            World world = context.world();
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            BlockPos back = position.offset(facing.opposite());
            int rear = context.inputPowerFrom(position, facing.opposite());
            rear = Math.max(rear, containerComparatorSignal(world, back));
            int side = 0;
            for (Direction direction : perpendiculars(facing)) {
                side = Math.max(side, context.inputPowerFrom(position, direction));
            }
            String mode = RedstoneState.text(state, "mode", "compare");
            int output = mode.equals("subtract")
                    ? Math.max(0, rear - side)
                    : (side > rear ? 0 : rear);
            return Math.max(0, Math.min(FULL_POWER, output));
        }
    }

    // ------------------------------------------------------------------ 灯、按钮、压板、门

    private static final class LampComponent implements RedstoneComponent {
        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            boolean lit = context.inputPower(position) > 0;
            if (RedstoneState.bool(state, "lit", false) != lit) {
                context.world().setBlockState(position, RedstoneState.with(state, "lit", lit));
            }
        }
    }

    private static final class ButtonComponent implements RedstoneComponent {
        private final int durationTicks;

        ButtonComponent(String path) {
            this.durationTicks = path.contains("stone") ? 10 : 30;
        }

        @Override
        public boolean onUse(RedstoneContext context, BlockUseEvent event) {
            BlockState state = event.state();
            if (RedstoneState.bool(state, "powered", false)) {
                return true;
            }
            event.world().setBlockState(event.position(), RedstoneState.with(state, "powered", true));
            context.scheduleUpdate(event.position(), state.block(), durationTicks);
            return true;
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            if (RedstoneState.bool(state, "powered", false)
                    && !context.hasScheduledUpdate(position, state.block())) {
                context.scheduleUpdate(position, state.block(), durationTicks);
            }
        }

        @Override
        public void onScheduledUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            if (RedstoneState.bool(state, "powered", false)) {
                context.world().setBlockState(position, RedstoneState.with(state, "powered", false));
            }
        }

        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return RedstoneState.bool(state, "powered", false) ? FULL_POWER : 0;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return RedstoneState.bool(state, "powered", false) ? FULL_POWER : 0;
        }

        @Override
        public void onEntityStep(RedstoneContext context, EntityStepEvent event) {
        }
    }

    private static final class PressurePlateComponent implements RedstoneComponent {
        private final int entityWeight;
        private final Map<World, Map<BlockPos, Long>> steppedAt = new WeakHashMap<>();

        PressurePlateComponent(String path, int entityWeight) {
            this.entityWeight = entityWeight;
        }

        @Override
        public void onEntityStep(RedstoneContext context, EntityStepEvent event) {
            BlockState state = event.state();
            steppedAt.computeIfAbsent(context.world(), ignored -> new HashMap<>())
                    .put(event.position(), context.currentTick());
            if (!RedstoneState.bool(state, "powered", false)) {
                context.world().setBlockState(event.position(),
                        RedstoneState.with(state, "powered", true));
            }
            if (!context.hasScheduledUpdate(event.position(), state.block())) {
                context.scheduleUpdate(event.position(), state.block(), 10L);
            }
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            Map<BlockPos, Long> steps = steppedAt.get(context.world());
            Long stepTick = steps == null ? null : steps.get(position);
            if (stepTick != null && stepTick == context.currentTick()) {
                int signal = Math.max(1, entityWeight > 0
                        ? plateSignal(context.world(), position, entityWeight) : FULL_POWER);
                BlockState updated = state;
                if (!RedstoneState.bool(updated, "powered", false)) {
                    updated = RedstoneState.with(updated, "powered", true);
                }
                if (updated.values().containsKey("power")) {
                    updated = RedstoneState.withIfChanged(updated, "power", signal);
                }
                if (!updated.equals(state)) {
                    context.world().setBlockState(position, updated);
                }
                if (!context.hasScheduledUpdate(position, state.block())) {
                    context.scheduleUpdate(position, state.block(), 10L);
                }
                return;
            }
            int signal = plateSignal(context.world(), position, entityWeight);
            BlockState updated = state;
            boolean powered = signal > 0;
            if (RedstoneState.bool(updated, "powered", false) != powered) {
                updated = RedstoneState.with(updated, "powered", powered);
            }
            if (updated.values().containsKey("power")) {
                int current = RedstoneState.integer(updated, "power", 0);
                int output = entityWeight > 0 ? signal : (powered ? FULL_POWER : 0);
                if (current != output) {
                    updated = RedstoneState.with(updated, "power", output);
                }
            }
            if (!updated.equals(state)) {
                context.world().setBlockState(position, updated);
            }
            if (powered) {
                if (!context.hasScheduledUpdate(position, state.block())) {
                    context.scheduleUpdate(position, state.block(), 10L);
                }
            } else {
                context.cancelScheduledUpdate(position, state.block());
            }
        }

        @Override
        public void onScheduledUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            onUpdate(context, position, state);
        }

        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            if (!RedstoneState.bool(state, "powered", false)) {
                return 0;
            }
            return state.values().containsKey("power")
                    ? RedstoneState.integer(state, "power", 0) : FULL_POWER;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return weakPower(context, position, state, side);
        }
    }

    private static final class DoorComponent implements RedstoneComponent {
        @Override
        public boolean onUse(RedstoneContext context, BlockUseEvent event) {
            if (event.state().values().containsKey("powered")
                    && RedstoneState.bool(event.state(), "powered", false)) {
                return true;
            }
            return isIron(event.world(), event.state());
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            if (!state.values().containsKey("powered")) {
                return;
            }
            BlockPos other = otherHalf(context, position, state);
            boolean shouldPower = context.inputPower(position) > 0
                    || (other != null && context.inputPower(other) > 0);
            boolean currentPowered = RedstoneState.bool(state, "powered", false);
            if (shouldPower == currentPowered) {
                return;
            }
            BlockState updated = RedstoneState.with(
                    RedstoneState.with(state, "powered", shouldPower), "open", shouldPower);
            context.world().setBlockState(position, updated);
            if (other != null) {
                BlockState otherState = context.loadedState(other);
                if (otherState != null && otherState.block() == state.block()) {
                    context.world().setBlockState(other, RedstoneState.with(
                            RedstoneState.with(otherState, "powered", shouldPower), "open", shouldPower));
                }
            }
        }

        private static BlockPos otherHalf(RedstoneContext context, BlockPos position, BlockState state) {
            if (!state.values().containsKey("half")) {
                return null;
            }
            String half = RedstoneState.text(state, "half", "bottom");
            BlockPos other = half.equals("top") ? position.below() : position.above();
            BlockState otherState = context.loadedState(other);
            return otherState != null && otherState.block() == state.block() ? other : null;
        }

        private static boolean isIron(World world, BlockState state) {
            ResourceLocation id = world.registries().registry(Registries.BLOCK)
                    .keyOf(state.block()).map(key -> key.location()).orElse(null);
            return id != null && id.path().startsWith("iron_");
        }
    }

    private static final class TrapdoorComponent implements RedstoneComponent {
        @Override
        public boolean onUse(RedstoneContext context, BlockUseEvent event) {
            if (event.state().values().containsKey("powered")
                    && RedstoneState.bool(event.state(), "powered", false)) {
                return true;
            }
            ResourceLocation id = event.world().registries().registry(Registries.BLOCK)
                    .keyOf(event.state().block()).map(key -> key.location()).orElse(null);
            return id != null && id.path().startsWith("iron_");
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            if (!state.values().containsKey("powered")) {
                return;
            }
            boolean shouldPower = context.inputPower(position) > 0;
            if (RedstoneState.bool(state, "powered", false) == shouldPower) {
                return;
            }
            BlockState updated = RedstoneState.with(state, "powered", shouldPower);
            if (updated.values().containsKey("open")) {
                updated = RedstoneState.with(updated, "open", shouldPower);
            }
            context.world().setBlockState(position, updated);
        }
    }

    private static final class FenceGateComponent implements RedstoneComponent {
        private final Map<World, Map<BlockPos, Boolean>> poweredStates = new WeakHashMap<>();

        @Override
        public boolean onUse(RedstoneContext context, BlockUseEvent event) {
            Map<BlockPos, Boolean> states = poweredStates.get(context.world());
            return states != null && Boolean.TRUE.equals(states.get(event.position()));
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            if (!state.values().containsKey("open")) {
                return;
            }
            boolean powered = context.inputPower(position) > 0;
            Map<BlockPos, Boolean> states = poweredStates.computeIfAbsent(
                    context.world(), ignored -> new HashMap<>());
            Boolean previous = states.put(position, powered);
            if (previous == null) {
                if (powered && !RedstoneState.bool(state, "open", false)) {
                    context.world().setBlockState(position, RedstoneState.with(state, "open", true));
                }
                return;
            }
            if (previous == powered) {
                return;
            }
            if (RedstoneState.bool(state, "open", false) != powered) {
                context.world().setBlockState(position, RedstoneState.with(state, "open", powered));
            }
        }
    }

    // ------------------------------------------------------------------ 发射器、投掷器与漏斗

    private static final class EjectorComponent implements RedstoneComponent {
        private final boolean dispenser;

        EjectorComponent(boolean dispenser) {
            this.dispenser = dispenser;
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            World world = context.world();
            boolean powered = context.inputPower(position) > 0;
            boolean triggered = RedstoneState.bool(state, "triggered", false);
            if (powered && !triggered) {
                eject(context, position, state);
                world.setBlockState(position, RedstoneState.with(state, "triggered", true));
            } else if (!powered && triggered) {
                world.setBlockState(position, RedstoneState.with(state, "triggered", false));
            }
        }

        private void eject(RedstoneContext context, BlockPos position, BlockState state) {
            World world = context.world();
            BlockEntity blockEntity = world.getBlockEntity(position).orElse(null);
            if (blockEntity == null || !(blockEntity instanceof EjectorBlockEntity) || !blockEntity.hasInventory()) {
                return;
            }
            Inventory inventory = blockEntity.inventoryOrThrow();
            int slot = firstOccupied(inventory);
            if (slot < 0) {
                return;
            }
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            BlockPos targetPosition = position.offset(facing);
            ItemStack stack = inventory.getStack(slot);
            ItemStack one = stack.withCount(1);
            if (!dispenser) {
                BlockEntity target = world.getBlockEntity(targetPosition).orElse(null);
                if (target != null && target != blockEntity && target.hasInventory()) {
                    ItemStack remainder = StationInteractions.insertIntoContainer(
                            target.inventoryOrThrow(), one);
                    if (remainder.isEmpty()) {
                        inventory.setStack(slot, stack.shrink(1));
                        return;
                    }
                }
            } else if (placeBlockItem(world, targetPosition, one)) {
                inventory.setStack(slot, stack.shrink(1));
                return;
            }
            BlockState targetState = world.getLoadedBlockStateOrNull(
                    targetPosition.x(), targetPosition.y(), targetPosition.z());
            Vec3 spawn = targetState != null && isReplaceable(targetState)
                    ? targetPosition.center()
                    : position.center().add(facing.stepX() * 0.6, facing.stepY() * 0.6, facing.stepZ() * 0.6);
            var itemType = world.registries().registry(Registries.ENTITY_TYPE)
                    .get(ResourceLocation.of(BaseMod.NAMESPACE, "item")).orElse(null);
            if (itemType == null) {
                return;
            }
            Optional<ItemEntity> spawned = ItemDrops.spawn(world, itemType, spawn, one, 0);
            if (spawned.isPresent()) {
                double speed = dispenser ? 0.5 : 0.2;
                spawned.get().setVelocity(new Vec3(
                        facing.stepX() * speed,
                        facing.stepY() * speed + 0.1,
                        facing.stepZ() * speed));
            }
            inventory.setStack(slot, stack.shrink(1));
        }

        private static boolean placeBlockItem(World world, BlockPos target, ItemStack stack) {
            Optional<ResourceLocation> placeable = stack.item().settings().placeableBlock();
            if (placeable.isEmpty() || !world.containsY(target.y())) {
                return false;
            }
            BlockState existing = world.getLoadedBlockStateOrNull(target.x(), target.y(), target.z());
            if (existing == null || !isReplaceable(existing)) {
                return false;
            }
            Block block = world.registries().registry(Registries.BLOCK).get(placeable.get()).orElse(null);
            if (block == null) {
                return false;
            }
            BlockState placed = block.defaultState();
            world.setBlockState(target, placed);
            if (placed.block().settings().blockEntityType().isPresent()
                    && world.getBlockEntity(target).isEmpty()) {
                world.createBlockEntity(placed.block().settings().blockEntityType().get(), target);
            }
            return true;
        }

        private static int firstOccupied(Inventory inventory) {
            for (int slot = 0; slot < inventory.size(); slot++) {
                if (!inventory.getStack(slot).isEmpty()) {
                    return slot;
                }
            }
            return -1;
        }
    }

    private static final class HopperComponent implements RedstoneComponent {
        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            boolean enabled = context.inputPower(position) <= 0;
            if (RedstoneState.bool(state, "enabled", true) != enabled) {
                context.world().setBlockState(position, RedstoneState.with(state, "enabled", enabled));
            }
        }
    }

    // ------------------------------------------------------------------ 侦测器、活塞与阳光探测器

    private static final class ObserverComponent implements RedstoneComponent {
        @Override
        public void onNeighborChanged(
                RedstoneContext context,
                BlockPos position,
                BlockState state,
                BlockPos neighborPosition,
                BlockState neighborState) {
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            if (!neighborPosition.equals(position.offset(facing))) {
                return;
            }
            if (RedstoneState.bool(state, "powered", false)) {
                return;
            }
            context.world().setBlockState(position, RedstoneState.with(state, "powered", true));
            context.scheduleUpdate(position, state.block(), 2L);
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            if (RedstoneState.bool(state, "powered", false)
                    && !context.hasScheduledUpdate(position, state.block())) {
                context.scheduleUpdate(position, state.block(), 2L);
            }
        }

        @Override
        public void onScheduledUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            if (RedstoneState.bool(state, "powered", false)) {
                context.world().setBlockState(position, RedstoneState.with(state, "powered", false));
            }
        }

        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            return RedstoneState.bool(state, "powered", false) && side == facing.opposite() ? FULL_POWER : 0;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return weakPower(context, position, state, side);
        }
    }

    private static final class PistonComponent implements RedstoneComponent {
        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            World world = context.world();
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            boolean powered = context.inputPowerExcluding(position, position.offset(facing)) > 0;
            boolean extended = RedstoneState.bool(state, "extended", false);
            if (powered && !extended) {
                if (extend(context, position, state, facing)) {
                    world.setBlockState(position, RedstoneState.with(state, "extended", true));
                }
            } else if (!powered && extended) {
                retract(context, position, state, facing);
                world.setBlockState(position, RedstoneState.with(state, "extended", false));
            } else if (extended) {
                BlockState head = context.loadedState(position.offset(facing));
                if (head == null || head.block() != block(world, "piston_head")
                        || RedstoneState.direction(head, "facing", Direction.NORTH) != facing) {
                    retract(context, position, state, facing);
                    world.setBlockState(position, RedstoneState.with(state, "extended", false));
                }
            }
        }

        private boolean extend(RedstoneContext context, BlockPos position, BlockState state, Direction facing) {
            World world = context.world();
            List<BlockPos> movingPositions = new ArrayList<>();
            List<BlockState> movingStates = new ArrayList<>();
            boolean destinationClear = false;
            for (int distance = 1; distance <= MAX_PISTON_PUSH + 1; distance++) {
                BlockPos candidate = position.offset(
                        facing.stepX() * distance, facing.stepY() * distance, facing.stepZ() * distance);
                BlockState candidateState = context.loadedState(candidate);
                if (candidateState == null) {
                    return false;
                }
                if (isReplaceable(candidateState)) {
                    destinationClear = true;
                    break;
                }
                if (isFragile(candidateState)) {
                    breakFragile(world, candidate);
                    destinationClear = true;
                    break;
                }
                if (distance > MAX_PISTON_PUSH || !isPushable(world, candidateState)) {
                    return false;
                }
                movingPositions.add(candidate);
                movingStates.add(candidateState);
            }
            if (!destinationClear) {
                return false;
            }
            for (int index = movingStates.size() - 1; index >= 0; index--) {
                BlockPos destination = movingPositions.get(index).offset(facing);
                world.setBlockState(destination, movingStates.get(index));
            }
            String sticky = world.registries().registry(Registries.BLOCK)
                    .keyOf(state.block()).map(key -> key.location().path()).orElse("");
            BlockState head = block(world, "piston_head").defaultState()
                    .with(BaseRedstoneContent.FACING_ALL, facing)
                    .with(BaseRedstoneContent.PISTON_TYPE, sticky.equals("sticky_piston") ? "sticky" : "normal")
                    .with(BaseRedstoneContent.SHORT, false);
            world.setBlockState(position.offset(facing), head);
            return true;
        }

        private void retract(RedstoneContext context, BlockPos position, BlockState state, Direction facing) {
            World world = context.world();
            BlockPos headPosition = position.offset(facing);
            BlockState head = context.loadedState(headPosition);
            boolean sticky = world.registries().registry(Registries.BLOCK)
                    .keyOf(state.block()).map(key -> key.location().path()).orElse("").equals("sticky_piston");
            if (head != null && head.block() == block(world, "piston_head")) {
                world.setBlockState(headPosition, world.emptyState());
            }
            if (!sticky) {
                return;
            }
            BlockPos pullPosition = position.offset(
                    facing.stepX() * 2, facing.stepY() * 2, facing.stepZ() * 2);
            BlockState pulled = context.loadedState(pullPosition);
            if (pulled == null || isReplaceable(pulled) || !isPushable(world, pulled)) {
                return;
            }
            BlockState destination = context.loadedState(headPosition);
            if (destination != null && !isReplaceable(destination)) {
                return;
            }
            world.setBlockState(headPosition, pulled);
            world.setBlockState(pullPosition, world.emptyState());
        }

        private static boolean isFragile(BlockState state) {
            return !state.block().settings().solid()
                    && state.block().settings().breakable()
                    && !state.block().settings().liquid();
        }

        private static void breakFragile(World world, BlockPos position) {
            var itemType = world.registries().registry(Registries.ENTITY_TYPE)
                    .get(ResourceLocation.of(BaseMod.NAMESPACE, "item")).orElse(null);
            if (itemType == null) {
                world.setBlockState(position, world.emptyState());
                return;
            }
            BlockActions.breakBlockAsItems(world, world.events(), new Inventory(1), -1, position, itemType);
        }

        private static boolean isPushable(World world, BlockState state) {
            if (state.block().settings().blockEntityType().isPresent()
                    || !state.block().settings().breakable()
                    || state.block().settings().liquid()
                    || !state.block().settings().solid()) {
                return false;
            }
            ResourceLocation id = world.registries().registry(Registries.BLOCK)
                    .keyOf(state.block()).map(key -> key.location()).orElse(null);
            if (id == null) {
                return false;
            }
            String path = id.path();
            if (path.equals("obsidian") || path.equals("crying_obsidian") || path.equals("bedrock")
                    || path.equals("barrier") || path.equals("end_portal") || path.equals("end_gateway")
                    || path.equals("end_portal_frame") || path.equals("command_block")
                    || path.equals("chain_command_block") || path.equals("repeating_command_block")
                    || path.equals("structure_block") || path.equals("jigsaw")
                    || path.equals("reinforced_deepslate") || path.equals("spawner")
                    || path.equals("trial_spawner") || path.equals("vault")
                    || path.equals("moving_piston") || path.equals("piston_head")) {
                return false;
            }
            if ((path.equals("piston") || path.equals("sticky_piston"))
                    && RedstoneState.bool(state, "extended", false)) {
                return false;
            }
            return true;
        }
    }

    private static final class PistonHeadComponent implements RedstoneComponent {
        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            BlockPos basePosition = position.offset(facing.opposite());
            BlockState base = context.loadedState(basePosition);
            World world = context.world();
            boolean valid = base != null
                    && (base.block() == block(world, "piston") || base.block() == block(world, "sticky_piston"))
                    && RedstoneState.direction(base, "facing", Direction.NORTH) == facing
                    && RedstoneState.bool(base, "extended", false);
            if (!valid) {
                world.setBlockState(position, world.emptyState());
            }
        }
    }

    private static final class DaylightDetectorComponent implements RedstoneComponent {
        @Override
        public boolean onUse(RedstoneContext context, BlockUseEvent event) {
            BlockState state = event.state();
            boolean inverted = RedstoneState.bool(state, "inverted", false);
            event.world().setBlockState(event.position(),
                    RedstoneState.with(state, "inverted", !inverted));
            return true;
        }

        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            apply(context, position, state);
        }

        @Override
        public void onScheduledUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            apply(context, position, state);
        }

        private void apply(RedstoneContext context, BlockPos position, BlockState state) {
            long wrapped = Math.floorMod(context.currentTick(), DAY_LENGTH_TICKS);
            double timeOfDay = wrapped / (double) DAY_LENGTH_TICKS;
            int day = (int) Math.round(FULL_POWER * Math.max(0.0, Math.sin(2.0 * Math.PI * timeOfDay)));
            day = Math.max(0, Math.min(FULL_POWER, day));
            int power = RedstoneState.bool(state, "inverted", false) ? FULL_POWER - day : day;
            if (RedstoneState.integer(state, "power", 0) != power) {
                context.world().setBlockState(position, RedstoneState.with(state, "power", power));
            }
            if (!context.hasScheduledUpdate(position, state.block())) {
                context.scheduleUpdate(position, state.block(), 20L);
            }
        }
    }

    private static final class TripwireComponent implements RedstoneComponent {
        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            boolean powered = anyEntityAt(context.world(), position);
            if (RedstoneState.bool(state, "powered", false) != powered) {
                context.world().setBlockState(position, RedstoneState.with(state, "powered", powered));
            }
            if (powered && !context.hasScheduledUpdate(position, state.block())) {
                context.scheduleUpdate(position, state.block(), 5L);
            }
        }

        @Override
        public void onEntityStep(RedstoneContext context, EntityStepEvent event) {
            context.scheduleUpdate(event.position(), event.state().block(), 0L);
        }

        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return RedstoneState.bool(state, "powered", false) ? FULL_POWER : 0;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return weakPower(context, position, state, side);
        }
    }

    private static final class TripwireHookComponent implements RedstoneComponent {
        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            Direction facing = RedstoneState.direction(state, "facing", Direction.NORTH);
            BlockState support = context.loadedState(position.offset(facing.opposite()));
            boolean attached = support != null && support.block().settings().solid();
            BlockState wire = context.loadedState(position.offset(facing));
            boolean powered = attached && wire != null
                    && wire.block() == block(context.world(), "tripwire")
                    && RedstoneState.bool(wire, "powered", false);
            BlockState updated = RedstoneState.withIfChanged(state, "attached", attached);
            updated = RedstoneState.withIfChanged(updated, "powered", powered);
            if (!updated.equals(state)) {
                context.world().setBlockState(position, updated);
            }
        }

        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return RedstoneState.bool(state, "powered", false) ? FULL_POWER : 0;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return weakPower(context, position, state, side);
        }
    }

    // ------------------------------------------------------------------ 铁轨

    private abstract static class InputRailComponent implements RedstoneComponent {
        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            if (!state.values().containsKey("powered")) {
                return;
            }
            boolean powered = context.inputPower(position) > 0;
            if (RedstoneState.bool(state, "powered", false) != powered) {
                context.world().setBlockState(position, RedstoneState.with(state, "powered", powered));
            }
        }
    }

    private static final class PoweredRailComponent extends InputRailComponent {
    }

    private static final class DetectorRailComponent implements RedstoneComponent {
        @Override
        public void onUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            boolean powered = anyEntityAt(context.world(), position);
            if (RedstoneState.bool(state, "powered", false) != powered) {
                context.world().setBlockState(position, RedstoneState.with(state, "powered", powered));
            }
            if (powered && !context.hasScheduledUpdate(position, state.block())) {
                context.scheduleUpdate(position, state.block(), 10L);
            }
        }

        @Override
        public void onScheduledUpdate(RedstoneContext context, BlockPos position, BlockState state) {
            onUpdate(context, position, state);
        }

        @Override
        public int weakPower(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return RedstoneState.bool(state, "powered", false) ? FULL_POWER : 0;
        }

        @Override
        public int directSignal(RedstoneContext context, BlockPos position, BlockState state, Direction side) {
            return weakPower(context, position, state, side);
        }
    }
}
