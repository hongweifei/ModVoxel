package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.render.mesh.BlockRenderModel;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 将每个注册的 {@link BlockState} 映射到其程序外观和源自方块设置和状态属性（平板、楼梯、墙壁、柱子、冰柱、晶体、裂缝阶段、液体和发光柱）的通用几何体。没有硬编码具体的方块 id；形状选择仅由状态属性名称/值驱动。
 *
 * <p>实例在构造后是不可变的，并且对于并发查找是安全的。</p>
 */
public final class BlockVisuals {

    /** 一个渲染的方块块的局部空间框边界。 */
    public record BlockBox(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        public BlockBox {
            if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(minZ)
                    || !Float.isFinite(maxX) || !Float.isFinite(maxY) || !Float.isFinite(maxZ)) {
                throw new IllegalArgumentException("Block box bounds must be finite");
            }
            if (minX < 0.0f || minY < 0.0f || minZ < 0.0f
                    || maxX > 1.0f || maxY > 1.0f || maxZ > 1.0f
                    || maxX < minX || maxY < minY || maxZ < minZ) {
                throw new IllegalArgumentException(
                        "Block box must be inside the unit cell: [" + minX + "," + minY + "," + minZ
                                + "]..[" + maxX + "," + maxY + "," + maxZ + "]");
            }
        }

        public boolean fullCube() {
            return minX == 0.0f && minY == 0.0f && minZ == 0.0f
                    && maxX == 1.0f && maxY == 1.0f && maxZ == 1.0f;
        }
    }

    /** 每个面图集精灵按 {@link Direction#ordinal()} 顺序。 */
    public record FaceSprites(
            AtlasSprite down,
            AtlasSprite up,
            AtlasSprite north,
            AtlasSprite south,
            AtlasSprite west,
            AtlasSprite east) {

        public FaceSprites {
            Objects.requireNonNull(down, "down");
            Objects.requireNonNull(up, "up");
            Objects.requireNonNull(north, "north");
            Objects.requireNonNull(south, "south");
            Objects.requireNonNull(west, "west");
            Objects.requireNonNull(east, "east");
        }

        public AtlasSprite forDirection(Direction direction) {
            return switch (direction) {
                case DOWN -> down;
                case UP -> up;
                case NORTH -> north;
                case SOUTH -> south;
                case WEST -> west;
                case EAST -> east;
            };
        }

        public List<AtlasSprite> asList() {
            return List.of(down, up, north, south, west, east);
        }
    }

    /** 一个方块形状的盒子，其面为精灵分配。 */
    public record ShapeBox(BlockBox box, FaceSprites sprites) {
        public ShapeBox {
            Objects.requireNonNull(box, "box");
            Objects.requireNonNull(sprites, "sprites");
        }
    }

    /** 状态完整形状的渲染器面模型（可能是多个盒子）。 */
    public record VisualShape(
            ResourceLocation blockId,
            List<ShapeBox> boxes,
            boolean empty,
            boolean fullCube,
            boolean opaque,
            boolean translucent,
            boolean occludesNeighbors,
            float alpha,
            float emission) {

        public VisualShape {
            Objects.requireNonNull(blockId, "blockId");
            boxes = List.copyOf(Objects.requireNonNull(boxes, "boxes"));
            if (translucent && alpha > 1.0f) {
                throw new IllegalArgumentException("Translucent alpha must be <= 1");
            }
        }

        public boolean hasBoxes() {
            return !boxes.isEmpty();
        }

        /** 所有盒子的并集 AABB，或者当没有盒子时为空零盒子。 */
        public BlockBox envelope() {
            if (boxes.isEmpty()) {
                return new BlockBox(0.0f, 0.0f, 0.0f, 1.0f, 1.0f, 1.0f);
            }
            float minX = 1.0f;
            float minY = 1.0f;
            float minZ = 1.0f;
            float maxX = 0.0f;
            float maxY = 0.0f;
            float maxZ = 0.0f;
            for (ShapeBox shapeBox : boxes) {
                BlockBox box = shapeBox.box();
                minX = Math.min(minX, box.minX());
                minY = Math.min(minY, box.minY());
                minZ = Math.min(minZ, box.minZ());
                maxX = Math.max(maxX, box.maxX());
                maxY = Math.max(maxY, box.maxY());
                maxZ = Math.max(maxZ, box.maxZ());
            }
            return new BlockBox(minX, minY, minZ, maxX, maxY, maxZ);
        }
    }

    private record BlockEntry(Block block, ResourceLocation blockId) {
    }

    private final ProceduralAtlas atlas;
    private final Map<BlockState, VisualShape> shapes;
    private final Map<BlockState, BlockRenderModel> renderModels;

    public BlockVisuals(Registry<Block> blocks, ProceduralAtlas atlas, ResourceLocation emptyBlockId) {
        this(blocks, null, atlas, emptyBlockId);
    }

    /**
     * 流体感知构造函数：注册的 {@link Fluid} 设置（雾/色调/半透明/光）适用于存在的液态；没有注册的流体的方块会回退到 id 派生的液体外观轮廓。
     */
    public BlockVisuals(
            Registry<Block> blocks,
            Registry<Fluid> fluids,
            ProceduralAtlas atlas,
            ResourceLocation emptyBlockId) {
        Objects.requireNonNull(blocks, "blocks");
        Objects.requireNonNull(atlas, "atlas");
        this.atlas = atlas;
        Objects.requireNonNull(emptyBlockId, "emptyBlockId");
        Map<BlockState, VisualShape> builtShapes = new LinkedHashMap<>();
        Map<BlockState, BlockRenderModel> builtRender = new LinkedHashMap<>();
        List<BlockEntry> entries = new ArrayList<>();
        List<ResourceLocation> locations = new ArrayList<>(blocks.locations());
        locations.sort(ResourceLocation::compareTo);
        for (ResourceLocation blockId : locations) {
            entries.add(new BlockEntry(blocks.getOrThrow(blockId), blockId));
        }
        for (BlockEntry entry : entries) {
            Block block = entry.block();
            ResourceLocation blockId = entry.blockId();
            BlockSettings settings = block.settings();
            AtlasSprite mainSprite = atlas.spriteForBlock(blockId);
            Fluid fluid = fluids == null || !settings.liquid()
                    ? null : LiquidAppearance.findFluid(fluids, blockId);
            LiquidAppearance liquidAppearance = settings.liquid()
                    ? LiquidAppearance.forBlock(block, fluid, blockId) : null;
            for (BlockState state : block.states()) {
                FaceSprites faceSprites = resolveFaceSprites(blockId, state, settings, atlas, mainSprite);
                boolean empty = blockId.equals(emptyBlockId);
                boolean liquid = settings.liquid();
                boolean lit = BlockShapeFactory.booleanValue(state.values().get("lit"), true);
                float emission = lit ? settings.lightEmission() / 15.0f : 0.0f;
                Object powerValue = state.values().get("power");
                if (powerValue instanceof Integer power && power > 0) {
                    emission = Math.max(emission, Math.min(1.0f, power / 15.0f) * 0.5f);
                }
                if (Boolean.TRUE.equals(state.values().get("powered"))
                        || Boolean.TRUE.equals(state.values().get("triggered"))) {
                    emission = Math.max(emission, 0.32f);
                }
                if (liquidAppearance != null) {
                    emission = Math.max(emission, liquidAppearance.emission());
                }
                List<ShapeBox> boxes = BlockShapeFactory.buildBoxes(
                        blockId, state, settings, empty, faceSprites, fluid);
                boolean geometryFullCube = boxes.size() == 1 && boxes.get(0).box().fullCube();
                boolean fullCube = !liquid && settings.fullCube() && geometryFullCube;
                boolean opaque = settings.opaque();
                boolean translucent = !empty && (liquid || (!opaque && fullCube));
                boolean occludesNeighbors = !empty && opaque && fullCube;
                float alpha = translucent ? (liquid ? liquidAppearance.alpha() : 0.78f) : 1.0f;
                VisualShape shape = new VisualShape(
                        blockId,
                        boxes,
                        empty,
                        fullCube,
                        opaque,
                        translucent,
                        occludesNeighbors,
                        alpha,
                        emission);
                builtShapes.put(state, shape);
                ResourceLocation modelId = ResourceLocation.of(
                        blockId.namespace(), "model/" + blockId.path());
                List<ResourceLocation> faceIds = new ArrayList<>(6);
                for (AtlasSprite faceSprite : faceSprites.asList()) {
                    faceIds.add(faceSprite.id());
                }
                builtRender.put(state, new BlockRenderModel(modelId, faceIds, translucent, occludesNeighbors));
            }
        }
        this.shapes = Collections.unmodifiableMap(builtShapes);
        this.renderModels = Collections.unmodifiableMap(builtRender);
    }

    private static FaceSprites resolveFaceSprites(
            ResourceLocation blockId,
            BlockState state,
            BlockSettings settings,
            ProceduralAtlas atlas,
            AtlasSprite main) {
        AtlasSprite top = atlas.findSprite(ProceduralAtlas.variantSpriteId(blockId, "top")).orElse(null);
        AtlasSprite bottom = atlas.findSprite(ProceduralAtlas.variantSpriteId(blockId, "bottom")).orElse(null);
        boolean hasAxis = state.values().containsKey("axis");
        String axis = hasAxis ? String.valueOf(state.values().get("axis")).toUpperCase(Locale.ROOT) : "Y";
        AtlasSprite down;
        AtlasSprite up;
        AtlasSprite north = main;
        AtlasSprite south = main;
        AtlasSprite west = main;
        AtlasSprite east = main;
        if (top != null || bottom != null) {
            AtlasSprite end = top != null ? top : main;
            AtlasSprite downEnd = bottom != null ? bottom : end;
            switch (axis) {
                case "X" -> {
                    down = main;
                    up = main;
                    west = end;
                    east = end;
                }
                case "Z" -> {
                    down = main;
                    up = main;
                    north = end;
                    south = end;
                }
                default -> {
                    down = downEnd;
                    up = end;
                }
            }
        } else {
            down = main;
            up = main;
        }
        Object ageValue = state.values().get("age");
        if (ageValue == null) {
            ageValue = state.values().get("stage");
        }
        if (ageValue instanceof Integer age && age > 0) {
            int max = age;
            var property = state.block().property(state.values().containsKey("age") ? "age" : "stage");
            if (property.isPresent()) {
                for (Object candidate : property.get().values()) {
                    if (candidate instanceof Integer number) {
                        max = Math.max(max, number);
                    }
                }
            }
            int stage = max <= 0 ? 0 : Math.max(1, Math.min(3,
                    (int) Math.ceil(age / (float) max * 3.0f)));
            AtlasSprite stageSprite = atlas.findSprite(
                    ProceduralAtlas.variantSpriteId(blockId, "stage" + stage)).orElse(null);
            if (stageSprite != null) {
                down = stageSprite;
                up = stageSprite;
                north = stageSprite;
                south = stageSprite;
                west = stageSprite;
                east = stageSprite;
            }
        }
        Object crackValue = state.values().get("crack");
        if (crackValue instanceof Integer crack && crack > 0) {
            AtlasSprite cracked = atlas.findSprite(
                    ProceduralAtlas.variantSpriteId(blockId, "crack" + crack)).orElse(null);
            if (cracked != null) {
                down = cracked;
                up = cracked;
                north = cracked;
                south = cracked;
                west = cracked;
                east = cracked;
            }
        }
        String suffix = stateVariantSuffix(state.values());
        if (suffix != null) {
            AtlasSprite variant = atlas.findSprite(
                    ProceduralAtlas.variantSpriteId(blockId, suffix)).orElse(null);
            if (variant != null) {
                down = variant;
                up = variant;
                north = variant;
                south = variant;
                west = variant;
                east = variant;
            }
        }
        return new FaceSprites(down, up, north, south, west, east);
    }

    private static String stateVariantSuffix(Map<String, Object> values) {
        if (values.get("power") instanceof Integer power) {
            int clamped = Math.max(0, Math.min(15, power));
            return clamped == 0 ? "off" : "power" + clamped;
        }
        if (values.get("lit") instanceof Boolean lit) {
            return lit ? "on" : "off";
        }
        if (values.get("powered") instanceof Boolean powered) {
            return powered ? "on" : "off";
        }
        if (values.get("triggered") instanceof Boolean triggered) {
            return triggered ? "triggered" : "idle";
        }
        if (values.get("extended") instanceof Boolean extended) {
            return extended ? "extended" : "retracted";
        }
        return null;
    }

    public ProceduralAtlas atlas() {
        return atlas;
    }

    /** 完整的盒子几何形状和面精灵状态（平板、楼梯、墙壁、冰柱、晶体……）。 */
    public VisualShape shape(BlockState state) {
        Objects.requireNonNull(state, "state");
        VisualShape shape = shapes.get(state);
        if (shape == null) {
            throw new IllegalArgumentException(
                    "No shape registered for block state " + state + " of " + state.block());
        }
        return shape;
    }

    public BlockRenderModel renderModel(BlockState state) {
        Objects.requireNonNull(state, "state");
        BlockRenderModel renderModel = renderModels.get(state);
        if (renderModel == null) {
            throw new IllegalArgumentException(
                    "No render model registered for block state " + state + " of " + state.block());
        }
        return renderModel;
    }

    /** 后端-所有映射状态的中性渲染模型。 */
    public Map<BlockState, BlockRenderModel> blockRenderModels() {
        return renderModels;
    }

    public Map<BlockState, VisualShape> stateShapes() {
        return shapes;
    }
}
