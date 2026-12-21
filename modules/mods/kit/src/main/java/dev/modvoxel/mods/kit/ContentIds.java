package dev.modvoxel.mods.kit;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.api.registry.TagKey;

import java.util.List;

/**
 * 捆绑内容模组共享稳定的内容标识符和跨模组查找助手。
 *
 * <p>每个捆绑的模组都拥有自己的方块、物品、配方、战利品表、生物群系和实体资源命名空间（与其描述符 id 匹配）。共享标签词汇和共享标识符保留在 {@link #NAMESPACE}
 * （{@code modvoxel.base}）命名空间中，而基于路径的查找则确定性地解析捆绑命名空间中的内容。</p>
 */
public final class ContentIds {

    /** 共享标签命名空间和核心基础模组命名空间。 */
    public static final String NAMESPACE = "modvoxel.base";
    public static final String BASE = "modvoxel.base";
    public static final String COLOR = "modvoxel.color";
    public static final String COPPER = "modvoxel.copper";
    public static final String WOOD = "modvoxel.wood";
    public static final String STONE = "modvoxel.stone";
    public static final String DEEPSLATE = "modvoxel.deepslate";
    public static final String TUFF = "modvoxel.tuff";
    public static final String DRIPSTONE = "modvoxel.dripstone";
    public static final String NETHER_STONE = "modvoxel.nether_stone";
    public static final String SANDSTONE = "modvoxel.sandstone";
    public static final String OCEAN_BLOCKS = "modvoxel.ocean_blocks";
    public static final String END_BLOCKS = "modvoxel.end_blocks";
    public static final String AMETHYST = "modvoxel.amethyst";
    public static final String SCULK = "modvoxel.sculk";
    public static final String EARTH = "modvoxel.earth";
    public static final String MINERALS = "modvoxel.minerals";
    public static final String EQUIPMENT = "modvoxel.equipment";
    public static final String FARMING = "modvoxel.farming";
    public static final String FLORA = "modvoxel.flora";
    public static final String WORKSTATIONS = "modvoxel.workstations";
    public static final String BIOMES = "modvoxel.biomes";
    public static final String DEEP_FREEZE = "modvoxel.deepfreeze";

    /** 按确定性查找顺序的内容命名空间。 */
    public static final List<String> CONTENT_NAMESPACES = List.of(
            BASE, DEEP_FREEZE, FLORA, EARTH, FARMING, WOOD, STONE, DEEPSLATE, TUFF,
            DRIPSTONE, MINERALS, COPPER, NETHER_STONE, SANDSTONE, OCEAN_BLOCKS, END_BLOCKS,
            AMETHYST, SCULK, EQUIPMENT, WORKSTATIONS, COLOR, BIOMES);

    /** 原版 26.4.1 主题模块命名空间，用于测试和诊断。 */
    public static final List<String> THEME_NAMESPACES = List.of(
            STONE, DEEPSLATE, TUFF, DRIPSTONE, NETHER_STONE, SANDSTONE, OCEAN_BLOCKS,
            END_BLOCKS, AMETHYST, SCULK, EARTH, MINERALS, EQUIPMENT, FARMING, FLORA,
            WORKSTATIONS, BIOMES, DEEP_FREEZE, COLOR, COPPER, WOOD);

    public static final TagKey<Item> PLANKS = itemTag("planks");
    public static final TagKey<Item> STICKS = itemTag("sticks");
    public static final TagKey<Block> SUPPORT_PLANTS = blockTag("support_plants");
    public static final TagKey<Block> AQUATIC_PLANTS = blockTag("aquatic_plants");
    public static final TagKey<Block> GRAVITY_BLOCKS = blockTag("gravity_blocks");
    public static final TagKey<Block> ORES = blockTag("ores");
    public static final TagKey<Block> STONE_ORES = blockTag("stone_ores");
    public static final TagKey<Block> DEEPSLATE_ORES = blockTag("deepslate_ores");
    public static final TagKey<Item> FUELS = itemTag("fuels");

    /** 由客户端实体渲染器消耗的共享视觉标志。 */
    public static final ResourceLocation FREEZING_SHAKING_FLAG =
            ResourceLocation.of(NAMESPACE, "freezing_shaking");

    private ContentIds() {
    }

    public static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.of(namespace, path);
    }

    public static ResourceLocation base(String path) {
        return ResourceLocation.of(NAMESPACE, path);
    }

    public static TagKey<Block> blockTag(String path) {
        return TagKey.of(Registries.BLOCK, NAMESPACE, path);
    }

    public static TagKey<Item> itemTag(String path) {
        return TagKey.of(Registries.ITEM, NAMESPACE, path);
    }

    public static TagKey<EntityType> entityTag(String path) {
        return TagKey.of(Registries.ENTITY_TYPE, NAMESPACE, path);
    }

    /**
     * 通过跨每个捆绑内容命名空间的路径查找现有资源，或返回 {@code null}。注册表按固定顺序检查（方块/物品在配方/战利品和其他内容之前），因此引用可以确定性地解析。
     */
    public static ResourceLocation locate(RegistryAccess registries, String path) {
        ResourceLocation found = locateBlock(registries, path);
        if (found != null) {
            return found;
        }
        found = locateItem(registries, path);
        if (found != null) {
            return found;
        }
        found = locateIn(registries.registry(Registries.RECIPE), path);
        if (found != null) {
            return found;
        }
        found = locateIn(registries.registry(Registries.LOOT_TABLE), path);
        if (found != null) {
            return found;
        }
        found = locateIn(registries.registry(Registries.BIOME), path);
        if (found != null) {
            return found;
        }
        found = locateIn(registries.registry(Registries.ENTITY_TYPE), path);
        if (found != null) {
            return found;
        }
        found = locateIn(registries.registry(Registries.MOB_EFFECT), path);
        if (found != null) {
            return found;
        }
        found = locateIn(registries.registry(Registries.SOUND_EVENT), path);
        if (found != null) {
            return found;
        }
        found = locateIn(registries.registry(Registries.BLOCK_ENTITY_TYPE), path);
        if (found != null) {
            return found;
        }
        found = locateIn(registries.registry(Registries.FLUID), path);
        if (found != null) {
            return found;
        }
        found = locateIn(registries.registry(Registries.DIMENSION), path);
        if (found != null) {
            return found;
        }
        found = locateIn(registries.registry(Registries.ENCHANTMENT), path);
        if (found != null) {
            return found;
        }
        found = locateIn(registries.registry(Registries.PARTICLE), path);
        if (found != null) {
            return found;
        }
        return locateIn(registries.registry(Registries.MENU), path);
    }

    /**
     * 将 {@code path} 解析为现有资源，优先选择 {@code ownNamespace}，并在尚未注册任何内容时回退到 {@code ownNamespace:path}。
     */
    public static ResourceLocation locateOrOwn(RegistryAccess registries, String ownNamespace, String path) {
        ResourceLocation exact = ResourceLocation.of(ownNamespace, path);
        // 物品/方块引用必须解析为物品/方块 id，即使模组已经拥有
        // 相同路径配方或战利品表（例如火炬物品与火炬配方）。
        if (containsBlockOrItem(registries, exact)) {
            return exact;
        }
        for (String namespace : CONTENT_NAMESPACES) {
            if (namespace.equals(ownNamespace)) {
                continue;
            }
            ResourceLocation candidate = ResourceLocation.of(namespace, path);
            if (containsBlockOrItem(registries, candidate)) {
                return candidate;
            }
        }
        if (containsOther(registries, exact)) {
            return exact;
        }
        for (String namespace : CONTENT_NAMESPACES) {
            if (namespace.equals(ownNamespace)) {
                continue;
            }
            ResourceLocation candidate = ResourceLocation.of(namespace, path);
            if (containsOther(registries, candidate)) {
                return candidate;
            }
        }
        return exact;
    }

    public static ResourceLocation locateBlock(RegistryAccess registries, String path) {
        return locateAny(registries, Registries.BLOCK, path);
    }

    public static ResourceLocation locateItem(RegistryAccess registries, String path) {
        return locateAny(registries, Registries.ITEM, path);
    }

    public static ResourceLocation locateBiome(RegistryAccess registries, String path) {
        return locateAny(registries, Registries.BIOME, path);
    }

    private static <T> ResourceLocation locateAny(
            RegistryAccess registries,
            dev.modvoxel.api.registry.RegistryType<T> type,
            String path) {
        Registry<T> registry = registries.registry(type);
        for (String namespace : CONTENT_NAMESPACES) {
            ResourceLocation candidate = ResourceLocation.of(namespace, path);
            if (registry.contains(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public static ResourceLocation locateIn(Registry<?> registry, String path) {
        for (String namespace : CONTENT_NAMESPACES) {
            ResourceLocation candidate = ResourceLocation.of(namespace, path);
            if (registry.contains(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean containsBlockOrItem(RegistryAccess registries, ResourceLocation location) {
        return registries.registry(Registries.BLOCK).contains(location)
                || registries.registry(Registries.ITEM).contains(location);
    }

    private static boolean containsOther(RegistryAccess registries, ResourceLocation location) {
        return registries.registry(Registries.RECIPE).contains(location)
                || registries.registry(Registries.LOOT_TABLE).contains(location)
                || registries.registry(Registries.BIOME).contains(location)
                || registries.registry(Registries.ENTITY_TYPE).contains(location)
                || registries.registry(Registries.MOB_EFFECT).contains(location)
                || registries.registry(Registries.SOUND_EVENT).contains(location)
                || registries.registry(Registries.BLOCK_ENTITY_TYPE).contains(location)
                || registries.registry(Registries.FLUID).contains(location)
                || registries.registry(Registries.DIMENSION).contains(location)
                || registries.registry(Registries.ENCHANTMENT).contains(location)
                || registries.registry(Registries.PARTICLE).contains(location)
                || registries.registry(Registries.MENU).contains(location);
    }

    public static RegistryKey<Block> blockKey(RegistryAccess registries, String path) {
        ResourceLocation location = locateBlock(registries, path);
        if (location == null) {
            throw new IllegalStateException("Block '" + path + "' is not registered");
        }
        return RegistryKey.of(Registries.BLOCK, location);
    }

    public static RegistryKey<Item> itemKey(RegistryAccess registries, String path) {
        ResourceLocation location = locateItem(registries, path);
        if (location == null) {
            throw new IllegalStateException("Item '" + path + "' is not registered");
        }
        return RegistryKey.of(Registries.ITEM, location);
    }
}
