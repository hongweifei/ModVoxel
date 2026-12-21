package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.world.BlockVisuals.FaceSprites;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;
import dev.modvoxel.client.world.BlockVisuals.VisualShape;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * 工作网格划分器使用的预计算的每 {@link BlockState} 视觉和液体元数据查找。用密集的开放寻址身份表和不可变条目标志替换每方块{@code BlockVisuals.shape()} 映射/哈希查找和属性映射解析。
 */
public final class ChunkVisualTable {

    /** 已注册的一个方块状态的缓存视觉标志和精灵数据。 */
    public static final class Entry {
        public final int id;
        public final BlockState state;
        public final VisualShape shape;
        public final boolean empty;
        public final boolean liquid;
        public final boolean falling;
        public final int liquidLevel;
        public final float liquidHeight;
        public final boolean occludes;
        public final boolean translucent;
        public final boolean fullCube;
        public final boolean greedyEligible;
        public final float alpha;
        public final float emission;
        public final FaceSprites faces;
        public final AtlasSprite liquidSprite;

        private Entry(int id, BlockState state, VisualShape shape) {
            this(id, state, shape, null, null, null);
        }

        private Entry(
                int id,
                BlockState state,
                VisualShape shape,
                AtlasSprite liquidSprite,
                Fluid fluid,
                FluidState fluidState) {
            this.id = id;
            this.state = state;
            this.shape = shape;
            if (state == null) {
                this.empty = true;
                this.liquid = false;
                this.falling = false;
                this.liquidLevel = 8;
                this.liquidHeight = 0.0f;
                this.occludes = false;
                this.translucent = false;
                this.fullCube = false;
                this.alpha = 1.0f;
                this.emission = 0.0f;
                this.faces = null;
                this.greedyEligible = false;
                this.liquidSprite = null;
                return;
            }
            this.empty = shape.empty() || shape.boxes().isEmpty();
            Block block = state.block();
            boolean isLiquid = block.settings().liquid() && !empty;
            this.liquid = isLiquid;
            if (isLiquid && fluidState != null) {
                this.falling = fluidState.falling();
                this.liquidLevel = fluidState.level();
                this.liquidHeight = (float) fluidState.surfaceHeight();
            } else {
                this.falling = isLiquid && LiquidState.falling(state, fluid);
                this.liquidLevel = isLiquid ? LiquidState.fluidLevel(state, fluid) : 8;
                this.liquidHeight = isLiquid ? LiquidState.surfaceHeight(state, fluid) : 0.0f;
            }
            this.occludes = !empty && shape.occludesNeighbors();
            this.translucent = shape.translucent();
            this.fullCube = shape.fullCube();
            this.alpha = shape.alpha();
            this.emission = shape.emission();
            List<ShapeBox> boxes = shape.boxes();
            this.faces = boxes.isEmpty() ? null : boxes.get(0).sprites();
            this.greedyEligible = !empty && !isLiquid && shape.fullCube() && shape.opaque()
                    && !shape.translucent() && boxes.size() == 1 && boxes.get(0).box().fullCube()
                    && shape.emission() == 0.0f && shape.alpha() == 1.0f;
            this.liquidSprite = liquidSprite;
        }

        public AtlasSprite sprite(Direction direction) {
            if (liquid && liquidSprite != null) {
                return liquidSprite;
            }
            return faces == null ? null : faces.forDirection(direction);
        }

        private static Entry emptyEntry() {
            VisualShape emptyShape = new VisualShape(
                    ResourceLocation.of("modvoxel", "empty"), List.of(), true, false, false, false, false, 1.0f, 0.0f);
            BlockState state = null;
            return new Entry(0, state, emptyShape);
        }
    }

    private final Entry[] entriesById;
    private final BlockState[] keys;
    private final Entry[] values;
    private final int mask;

    public ChunkVisualTable(Registry<Block> blocks, BlockVisuals visuals, ProceduralAtlas atlas) {
        this(blocks, null, visuals, atlas);
    }

    /**
     * 使用流体元数据创建表，因此注册的流体可以声明自定义级别/下降属性名称。
     */
    public ChunkVisualTable(
            Registry<Block> blocks,
            Registry<Fluid> fluids,
            BlockVisuals visuals,
            ProceduralAtlas atlas) {
        this(blocks, fluids, visuals, atlas, null);
    }

    /**
     * 使用 engine 的 {@link FluidState} 解析器创建表；解析器为 null 时按已注册 {@link Fluid} 设置计算同等规则的高度。
     * 网格工作线程只读取预计算的每状态条目。
     */
    public ChunkVisualTable(
            Registry<Block> blocks,
            Registry<Fluid> fluids,
            BlockVisuals visuals,
            ProceduralAtlas atlas,
            Function<BlockState, FluidState> fluidStates) {
        Objects.requireNonNull(blocks, "blocks");
        Objects.requireNonNull(visuals, "visuals");
        Objects.requireNonNull(atlas, "atlas");
        List<ResourceLocation> locations = new ArrayList<>(blocks.locations());
        locations.sort(ResourceLocation::compareTo);
        int stateCount = 0;
        for (ResourceLocation location : locations) {
            stateCount += blocks.getOrThrow(location).states().size();
        }
        int capacity = 16;
        while (capacity < stateCount * 2 + 1) {
            capacity <<= 1;
        }
        keys = new BlockState[capacity];
        values = new Entry[capacity];
        mask = capacity - 1;
        List<Entry> byId = new ArrayList<>(stateCount + 1);
        byId.add(Entry.emptyEntry());
        for (ResourceLocation location : locations) {
            Block block = blocks.getOrThrow(location);
            Fluid fluid = fluids == null || !block.settings().liquid()
                    ? null : LiquidAppearance.findFluid(fluids, location);
            for (BlockState state : block.states()) {
                VisualShape shape = visuals.shape(state);
                boolean liquid = block.settings().liquid();
                AtlasSprite liquidSprite = liquid ? atlas.liquidFrame0(location) : null;
                FluidState fluidState = liquid && fluidStates != null ? fluidStates.apply(state) : null;
                Entry entry = new Entry(byId.size(), state, shape, liquidSprite, fluid, fluidState);
                byId.add(entry);
                insert(state, entry);
            }
        }
        entriesById = byId.toArray(new Entry[0]);
    }

    private void insert(BlockState state, Entry entry) {
        int slot = hash(state) & mask;
        while (keys[slot] != null) {
            if (keys[slot] == state) {
                throw new IllegalStateException("Duplicate block state identity in visual table");
            }
            slot = (slot + 1) & mask;
        }
        keys[slot] = state;
        values[slot] = entry;
    }

    private static int hash(BlockState state) {
        int value = System.identityHashCode(state);
        value ^= value >>> 16;
        value *= 0x7feb352d;
        value ^= value >>> 15;
        return value;
    }

    /** 返回状态的密集条目 ID，或 {@code null} / 未知状态的 {@code 0}。 */
    public int idOf(BlockState state) {
        if (state == null) {
            return 0;
        }
        int slot = hash(state) & mask;
        while (true) {
            BlockState key = keys[slot];
            if (key == state) {
                return values[slot].id;
            }
            if (key == null) {
                return 0;
            }
            slot = (slot + 1) & mask;
        }
    }

    /** 返回密集 id 的条目；id {@code 0} 是共享的空/空气条目。 */
    public Entry entry(int id) {
        if (id < 0 || id >= entriesById.length) {
            throw new IllegalArgumentException("Visual entry id " + id + " outside [0, " + entriesById.length + ")");
        }
        return entriesById[id];
    }

    public int entryCount() {
        return entriesById.length;
    }
}
