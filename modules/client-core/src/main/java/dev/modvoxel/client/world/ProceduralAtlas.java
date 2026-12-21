package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.scene.LiquidMaterial;
import dev.modvoxel.client.scene.LiquidMaterialTable;
import dev.modvoxel.render.texture.AtlasSprite;
import dev.modvoxel.render.texture.Texture;
import dev.modvoxel.render.texture.TextureAtlas;
import dev.modvoxel.render.texture.TextureData;
import dev.modvoxel.render.texture.TextureDescriptor;
import dev.modvoxel.render.texture.TextureFilter;
import dev.modvoxel.render.texture.TextureFormat;
import dev.modvoxel.render.texture.TextureWrap;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 确定性、原始程序纹理图集在运行时处根据注册的内容 ID
 * 生成。方块图块使用由标识符族（石头、泥土、草、木材、树叶、水、玻璃、冰、雪、方解石、灵魂页岩、矿石、金属、水晶、火炬、自动点唱机/箱子、硫磺……）键控的语义调色板和图案，具有确定性哈希变化；未知的
 * ID 使用良好的哈希回退。不会读取或复制任何外部图像资源。
 *
 * <p>方块主精灵首先按方块-id 排序顺序占据图集索引，然后是面/裂纹变体，然后是实体精灵（{@code <namespace>:entity/<path>}）和物品精灵（{@code <namespace>:item/<path>}）。因此，添加实体/物品精灵永远不会改变方块主精灵索引。图块大小为 16x16 RGBA，包装在 2 的幂网格中。</p>
 */
public final class ProceduralAtlas {

    public static final int TILE_SIZE = 16;
    public static final int MAX_ATLAS_SIZE = 8192;
    public static final int CRACK_STAGES = 3;
    /** 每个液体材料的动画数量帧。 */
    public static final int LIQUID_FRAMES = 8;
    /** 原始粒子精灵名称始终出现在生成的图集中。 */
    public static final List<String> PARTICLE_SPRITE_NAMES = List.of(
            "smoke", "flame", "spark", "bubble", "splash", "snow", "dust", "sparkle");

    /**
     * 一种液体材料的连续水平动画条帧。该条带从 {@code originU}/{@code originV} 开始；帧 {@code n} 占据第 {@code originU + n * tileU} 列。
     */
    public record LiquidAnimation(
            ResourceLocation groupId,
            float originU,
            float originV,
            float tileU,
            float tileV,
            int frameCount) {
        public LiquidAnimation {
            Objects.requireNonNull(groupId, "groupId");
            validateRegion(originU, originV, tileU, tileV, frameCount, "Liquid");
        }

        /** 该液体材料中的帧的图集精灵 id。 */
        public ResourceLocation frameSpriteId(int frame) {
            return ProceduralAtlas.liquidFrameSpriteId(groupId, frame);
        }
    }

    /**
     * 全局液体图集剥离着色器使用的元数据。所有液体组占据一个连续的水平行：组 {@code g} 从列 {@code originU + g * frameCount * tileU} 开始，因此片段可以单独从帧-0UV 区域导出其液体组和局部 UV。
     */
    public record LiquidAtlas(
            float originU,
            float originV,
            float tileU,
            float tileV,
            int frameCount,
            int groupCount) {
        public LiquidAtlas {
            validateRegion(originU, originV, tileU, tileV, frameCount, "Liquid atlas");
            if (groupCount < 1) {
                throw new IllegalArgumentException("Liquid atlas needs at least one group");
            }
        }
    }

    private final int width;
    private final int height;
    private final int columns;
    private final int rows;
    private final byte[] pixels;
    private final TextureData textureData;
    private final Map<ResourceLocation, AtlasSprite> sprites;
    private final Map<ResourceLocation, Integer> blockColors;
    private final Map<ResourceLocation, Integer> spriteColors;
    private final Map<ResourceLocation, LiquidAnimation> liquidAnimationsByBlock;
    private final Map<ResourceLocation, LiquidAnimation> liquidAnimationsByGroup;
    private final LiquidMaterialTable liquidMaterialTable;
    private final LiquidAtlas liquidAtlas;
    private final Map<String, AtlasSprite> particleSprites;

    ProceduralAtlas(
            int width,
            int height,
            int columns,
            int rows,
            byte[] pixels,
            Map<ResourceLocation, AtlasSprite> sprites,
            Map<ResourceLocation, Integer> blockColors,
            Map<ResourceLocation, Integer> spriteColors,
            Map<ResourceLocation, LiquidAnimation> liquidAnimationsByBlock,
            Map<ResourceLocation, LiquidAnimation> liquidAnimationsByGroup,
            LiquidMaterialTable liquidMaterialTable,
            LiquidAtlas liquidAtlas,
            Map<String, AtlasSprite> particleSprites) {
        this.width = width;
        this.height = height;
        this.columns = columns;
        this.rows = rows;
        this.pixels = pixels;
        this.textureData = TextureData.owned(width, height, TextureFormat.RGBA8, pixels);
        this.sprites = Collections.unmodifiableMap(sprites);
        this.blockColors = Collections.unmodifiableMap(blockColors);
        this.spriteColors = Collections.unmodifiableMap(spriteColors);
        this.liquidAnimationsByBlock = Collections.unmodifiableMap(liquidAnimationsByBlock);
        this.liquidAnimationsByGroup = Collections.unmodifiableMap(liquidAnimationsByGroup);
        this.liquidMaterialTable = Objects.requireNonNull(liquidMaterialTable, "liquidMaterialTable");
        this.liquidAtlas = liquidAtlas;
        this.particleSprites = Collections.unmodifiableMap(particleSprites);
    }

    private static void validateRegion(
            float originU, float originV, float tileU, float tileV, int frameCount, String label) {
        if (frameCount < 2) {
            throw new IllegalArgumentException(label + " animation needs at least two frames");
        }
        if (!(tileU > 0.0f) || !(tileV > 0.0f) || !Float.isFinite(originU) || !Float.isFinite(originV)) {
            throw new IllegalArgumentException(label + " tile size must be positive and finite");
        }
    }

    /** 为每个方块（以及面/裂纹变体）构建一个带有语义图块的图集。 */
    public static ProceduralAtlas generate(Registry<Block> blocks) {
        Objects.requireNonNull(blocks, "blocks");
        List<ResourceLocation> blockIds = AtlasGenerator.sortedIds(blocks.locations());
        Map<ResourceLocation, Block> blockMap = new HashMap<>();
        for (ResourceLocation id : blockIds) {
            blockMap.put(id, blocks.getOrThrow(id));
        }
        return AtlasGenerator.generateInternal(blockIds, blockMap, Map.of(), List.of(), Map.of());
    }

    /** 仅为方块 id 构建图集；对于测试和无内容工具很有用。 */
    public static ProceduralAtlas generate(Collection<ResourceLocation> blockIds) {
        Objects.requireNonNull(blockIds, "blockIds");
        List<ResourceLocation> sorted = AtlasGenerator.sortedIds(blockIds);
        return AtlasGenerator.generateInternal(sorted, Map.of(), Map.of(), List.of(), Map.of());
    }

    /**
     * 构建完整的图集，包括实体（{@code entity/<path>}）和物品（{@code item/<path>}）精灵。桌面和 Android 客户端的较新集成等调用方应使用此重载，以便实体/物品渲染可以解析精灵。
     */
    public static ProceduralAtlas generate(
            Registry<Block> blocks,
            Registry<EntityType> entityTypes,
            Registry<Item> items) {
        return generate(blocks, null, entityTypes, items);
    }

    /**
     * 完成图集重载，包括注册的 {@link Fluid} 元数据。流体雾/色调和半透明度告知用于生成帧和方块精灵的液体外观轮廓；没有流体的方块会退回到 id 导出的液体剖面。
     */
    public static ProceduralAtlas generate(
            Registry<Block> blocks,
            Registry<Fluid> fluids,
            Registry<EntityType> entityTypes,
            Registry<Item> items) {
        Objects.requireNonNull(blocks, "blocks");
        Objects.requireNonNull(entityTypes, "entityTypes");
        Objects.requireNonNull(items, "items");
        List<ResourceLocation> blockIds = AtlasGenerator.sortedIds(blocks.locations());
        Map<ResourceLocation, Block> blockMap = new HashMap<>();
        Map<ResourceLocation, Fluid> fluidMap = new HashMap<>();
        for (ResourceLocation id : blockIds) {
            Block block = blocks.getOrThrow(id);
            blockMap.put(id, block);
            if (fluids != null && block.settings().liquid()) {
                Fluid fluid = LiquidAppearance.findFluid(fluids, id);
                if (fluid != null) {
                    fluidMap.put(id, fluid);
                }
            }
        }
        List<ResourceLocation> entityIds = AtlasGenerator.sortedIds(entityTypes.locations());
        List<ResourceLocation> itemIds = AtlasGenerator.sortedIds(items.locations());
        Map<ResourceLocation, ResourceLocation> itemPlacement = new HashMap<>();
        for (ResourceLocation itemId : itemIds) {
            Item item = items.getOrThrow(itemId);
            item.settings().placeableBlock().ifPresent(blockId -> itemPlacement.put(itemId, blockId));
        }
        return AtlasGenerator.generateInternal(blockIds, blockMap, fluidMap, entityIds, itemIds, itemPlacement);
    }

    /** 为显式方块、实体和物品 id 集合构建图集（无注册表元数据）。 */
    public static ProceduralAtlas generate(
            Collection<ResourceLocation> blockIds,
            Collection<ResourceLocation> entityTypeIds,
            Collection<ResourceLocation> itemIds) {
        Objects.requireNonNull(blockIds, "blockIds");
        Objects.requireNonNull(entityTypeIds, "entityTypeIds");
        Objects.requireNonNull(itemIds, "itemIds");
        List<ResourceLocation> sortedBlocks = AtlasGenerator.sortedIds(blockIds);
        Set<ResourceLocation> blockSet = new HashSet<>(sortedBlocks);
        Map<ResourceLocation, ResourceLocation> placement = new HashMap<>();
        for (ResourceLocation itemId : itemIds) {
            if (blockSet.contains(itemId)) {
                placement.put(itemId, itemId);
            }
        }
        return AtlasGenerator.generateInternal(sortedBlocks, Map.of(), Map.of(),
                AtlasGenerator.sortedIds(entityTypeIds), AtlasGenerator.sortedIds(itemIds), placement);
    }

    /** 用于给定注册表 id 的方块的主精灵 id。 */
    public static ResourceLocation spriteId(ResourceLocation blockId) {
        Objects.requireNonNull(blockId, "blockId");
        return ResourceLocation.of(blockId.namespace(), "block/" + blockId.path());
    }

    /** 方块面/纹理变体的辅助精灵 id，例如后缀 {@code top} 或 {@code crack2}。 */
    public static ResourceLocation variantSpriteId(ResourceLocation blockId, String suffix) {
        Objects.requireNonNull(blockId, "blockId");
        Objects.requireNonNull(suffix, "suffix");
        if (suffix.isBlank() || !suffix.matches("[a-z0-9_]+")) {
            throw new IllegalArgumentException("Invalid sprite variant suffix '" + suffix + "'");
        }
        return ResourceLocation.of(blockId.namespace(), "block/" + blockId.path() + "_" + suffix);
    }

    /** 用于实体类型的精灵 id：{@code <namespace>:entity/<path>}。 */
    public static ResourceLocation entitySpriteId(ResourceLocation typeId) {
        Objects.requireNonNull(typeId, "typeId");
        return ResourceLocation.of(typeId.namespace(), "entity/" + typeId.path());
    }

    /** 用于物品的精灵 ID：{@code <namespace>:item/<path>}。 */
    public static ResourceLocation itemSpriteId(ResourceLocation itemId) {
        Objects.requireNonNull(itemId, "itemId");
        return ResourceLocation.of(itemId.namespace(), "item/" + itemId.path());
    }

    /** 共享阶段 {@code 1..3} 的方块-破坏裂纹覆盖精灵 id。 */
    public static ResourceLocation crackSpriteId(int stage) {
        if (stage < 1 || stage > CRACK_STAGES) {
            throw new IllegalArgumentException(
                    "Crack stage must be in [1, " + CRACK_STAGES + "], got " + stage);
        }
        return ResourceLocation.of("modvoxel", "overlay/crack" + stage);
    }

    /**
     * 材质组的动画液体帧精灵 id 和帧。水和熔岩组使用 {@code modvoxel:water/frameN} 和 {@code modvoxel:lava/frameN}；自定义液体组使用 {@code <namespace>:<path>/frameN}。
     */
    public static ResourceLocation liquidFrameSpriteId(ResourceLocation groupId, int frame) {
        Objects.requireNonNull(groupId, "groupId");
        if (frame < 0 || frame >= LIQUID_FRAMES) {
            throw new IllegalArgumentException(
                    "Liquid frame must be in [0, " + LIQUID_FRAMES + "), got " + frame);
        }
        return ResourceLocation.of(groupId.namespace(), groupId.path() + "/frame" + frame);
    }

    /** {@link #PARTICLE_SPRITE_NAMES} 中名称的粒子精灵 id。 */
    public static ResourceLocation particleSpriteId(String name) {
        Objects.requireNonNull(name, "name");
        String key = name.toLowerCase(java.util.Locale.ROOT);
        if (!PARTICLE_SPRITE_NAMES.contains(key)) {
            throw new IllegalArgumentException("Unknown particle sprite '" + name + "'");
        }
        return ResourceLocation.of("modvoxel", "particle/" + key);
    }

    /** 为阶段 {@code 1..3} 共享方块-断裂裂缝覆盖精灵。 */
    public AtlasSprite spriteForCrack(int stage) {
        return sprite(crackSpriteId(stage));
    }

    /** 地形着色器使用的共享动画液体条元数据，或者当不存在液体时为空。 */
    public Optional<LiquidAtlas> liquidAtlas() {
        return Optional.ofNullable(liquidAtlas);
    }

    /** 着色器按图集条带顺序的材料表；当图集无液体物料时为空。 */
    public LiquidMaterialTable liquidMaterialTable() {
        return liquidMaterialTable;
    }

    /** 材料描述符用于液体材料组，或在不存在时为空。 */
    public Optional<LiquidMaterial> liquidMaterial(ResourceLocation groupId) {
        return liquidMaterialTable.find(groupId);
    }

    /** 材料描述符用于液体方块在 {@code blockId}，或者当不是液体时为空。 */
    public Optional<LiquidMaterial> liquidMaterialForBlock(ResourceLocation blockId) {
        LiquidAnimation animation = liquidAnimationsByBlock.get(blockId);
        return animation == null ? Optional.empty() : liquidMaterialTable.find(animation.groupId());
    }

    /** 液体方块的动画帧元数据，或者当方块不是动画液体时为空。 */
    public Optional<LiquidAnimation> liquidAnimation(ResourceLocation blockId) {
        Objects.requireNonNull(blockId, "blockId");
        return Optional.ofNullable(liquidAnimationsByBlock.get(blockId));
    }

    /** 液体材料组的动画帧元数据，或者当该组不存在时为空。 */
    public Optional<LiquidAnimation> liquidAnimationForGroup(ResourceLocation groupId) {
        Objects.requireNonNull(groupId, "groupId");
        return Optional.ofNullable(liquidAnimationsByGroup.get(groupId));
    }

    /** 所有液体材质动画均按条带顺序排列（水、熔岩，然后排序的自定义液体）。 */
    public Collection<LiquidAnimation> liquidAnimations() {
        return Collections.unmodifiableCollection(liquidAnimationsByGroup.values());
    }

    /** 对于任何液体方块，第一个动画液体帧，或者当方块不是液体时，null。 */
    public AtlasSprite liquidFrame0(ResourceLocation blockId) {
        LiquidAnimation animation = liquidAnimationsByBlock.get(blockId);
        return animation == null ? null : sprites.get(animation.frameSpriteId(0));
    }

    /** 动画液体帧用于液体方块，或 null 用于静态方块或超出范围帧。 */
    public AtlasSprite liquidFrame(ResourceLocation blockId, int frame) {
        LiquidAnimation animation = liquidAnimationsByBlock.get(blockId);
        if (animation == null || frame < 0 || frame >= animation.frameCount()) {
            return null;
        }
        return sprites.get(animation.frameSpriteId(frame));
    }

    /** 当方块 id 在该图集中有动画液体帧时为真。 */
    public boolean hasAnimatedLiquid(ResourceLocation blockId) {
        return liquidAnimationsByBlock.containsKey(blockId);
    }

    /** 粒子精灵按名称（烟雾、火焰、火花、气泡、飞溅、雪、灰尘、闪光）。 */
    public AtlasSprite particleSprite(String name) {
        String key = name.toLowerCase(java.util.Locale.ROOT);
        AtlasSprite sprite = particleSprites.get(key);
        if (sprite == null) {
            throw new IllegalArgumentException("Unknown particle sprite '" + name + "'");
        }
        return sprite;
    }

    /** 可选粒子精灵的名称。 */
    public Optional<AtlasSprite> findParticleSprite(String name) {
        return Optional.ofNullable(particleSprites.get(name.toLowerCase(java.util.Locale.ROOT)));
    }

    /** 无分配粒子精灵查找；对于未知名称返回 null。 */
    public AtlasSprite particleSpriteOrNull(String lowerName) {
        return particleSprites.get(lowerName);
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int columns() {
        return columns;
    }

    public int rows() {
        return rows;
    }

    public TextureData textureData() {
        return textureData;
    }

    public TextureDescriptor textureDescriptor() {
        return new TextureDescriptor(
                "modvoxel:blocks",
                TextureFormat.RGBA8,
                TextureFilter.NEAREST,
                TextureFilter.NEAREST,
                TextureWrap.CLAMP_TO_EDGE,
                true);
    }

    public AtlasSprite spriteForBlock(ResourceLocation blockId) {
        return sprite(spriteId(blockId));
    }

    public AtlasSprite spriteForEntity(ResourceLocation typeId) {
        return sprite(entitySpriteId(typeId));
    }

    public AtlasSprite spriteForItem(ResourceLocation itemId) {
        return sprite(itemSpriteId(itemId));
    }

    public AtlasSprite sprite(ResourceLocation spriteId) {
        AtlasSprite sprite = sprites.get(spriteId);
        if (sprite == null) {
            throw new IllegalArgumentException("Procedural atlas has no sprite '" + spriteId + "'");
        }
        return sprite;
    }

    public Optional<AtlasSprite> findSprite(ResourceLocation spriteId) {
        return Optional.ofNullable(sprites.get(spriteId));
    }

    public Optional<AtlasSprite> findEntitySprite(ResourceLocation typeId) {
        return findSprite(entitySpriteId(typeId));
    }

    public Optional<AtlasSprite> findItemSprite(ResourceLocation itemId) {
        return findSprite(itemSpriteId(itemId));
    }

    public Set<ResourceLocation> spriteIds() {
        return sprites.keySet();
    }

    /** 打包方块主图块的 {@code 0xRRGGBB} alpha 加权平均颜色。 */
    public int averageColor(ResourceLocation blockId) {
        Integer color = blockColors.get(blockId);
        if (color == null) {
            throw new IllegalArgumentException("Procedural atlas has no block '" + blockId + "'");
        }
        return color;
    }

    /**
     * 方块的平均颜色的无分配查找，当图集没有方块的图块时返回 {@code fallback}。由每个帧 hotbar 投影使用，无需构造派生的精灵 id。
     */
    public int averageColorOrDefault(ResourceLocation blockId, int fallback) {
        Integer color = blockColors.get(blockId);
        return color == null ? fallback : color;
    }

    /** 打包任意精灵 （方块/实体/物品）的 {@code 0xRRGGBB} alpha 加权平均颜色。 */
    public int averageSpriteColor(ResourceLocation spriteId) {
        Integer color = spriteColors.get(spriteId);
        if (color == null) {
            throw new IllegalArgumentException("Procedural atlas has no sprite '" + spriteId + "'");
        }
        return color;
    }

    /** 将此 CPU 图集绑定到上传的 GPU 纹理。 */
    public TextureAtlas bind(Texture texture) {
        Objects.requireNonNull(texture, "texture");
        if (texture.width() != width || texture.height() != height) {
            throw new IllegalArgumentException(
                    "Texture dimensions " + texture.width() + "x" + texture.height()
                            + " do not match atlas " + width + "x" + height);
        }
        return new BoundTextureAtlas(texture, sprites, width, height);
    }

    private static final class BoundTextureAtlas implements TextureAtlas {
        private final Texture texture;
        private final Map<ResourceLocation, AtlasSprite> sprites;
        private final int width;
        private final int height;
        private boolean closed;

        private BoundTextureAtlas(
                Texture texture, Map<ResourceLocation, AtlasSprite> sprites, int width, int height) {
            this.texture = texture;
            this.sprites = sprites;
            this.width = width;
            this.height = height;
        }

        @Override
        public int width() {
            return width;
        }

        @Override
        public int height() {
            return height;
        }

        @Override
        public Texture texture() {
            return texture;
        }

        @Override
        public Optional<AtlasSprite> find(ResourceLocation spriteId) {
            return Optional.ofNullable(sprites.get(spriteId));
        }

        @Override
        public Set<ResourceLocation> spriteIds() {
            return sprites.keySet();
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                texture.close();
            }
        }
    }
}
