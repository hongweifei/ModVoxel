package dev.modvoxel.api.registry;

import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.Enchantment;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.LootTable;
import dev.modvoxel.api.content.Menu;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.content.Particle;
import dev.modvoxel.api.content.Recipe;
import dev.modvoxel.api.content.SoundEvent;
import dev.modvoxel.api.gameplay.Advancement;

/**
 * 规范注册表类型标记。仅这些名称引擎概念；它们从不包含内容。所有条目均由模组在运行时提供。
 */
public final class Registries {

    public static final RegistryType<Block> BLOCK = RegistryType.of("modvoxel", "block");
    public static final RegistryType<Item> ITEM = RegistryType.of("modvoxel", "item");
    public static final RegistryType<EntityType> ENTITY_TYPE = RegistryType.of("modvoxel", "entity_type");
    public static final RegistryType<MobEffect> MOB_EFFECT = RegistryType.of("modvoxel", "mob_effect");
    public static final RegistryType<SoundEvent> SOUND_EVENT = RegistryType.of("modvoxel", "sound_event");
    public static final RegistryType<BlockEntityType> BLOCK_ENTITY_TYPE =
            RegistryType.of("modvoxel", "block_entity_type");
    public static final RegistryType<Recipe> RECIPE = RegistryType.of("modvoxel", "recipe");
    public static final RegistryType<LootTable> LOOT_TABLE = RegistryType.of("modvoxel", "loot_table");
    public static final RegistryType<Biome> BIOME = RegistryType.of("modvoxel", "biome");
    public static final RegistryType<Dimension> DIMENSION = RegistryType.of("modvoxel", "dimension");
    public static final RegistryType<Enchantment> ENCHANTMENT = RegistryType.of("modvoxel", "enchantment");
    public static final RegistryType<Particle> PARTICLE = RegistryType.of("modvoxel", "particle");
    public static final RegistryType<Menu> MENU = RegistryType.of("modvoxel", "menu");
    public static final RegistryType<Fluid> FLUID = RegistryType.of("modvoxel", "fluid");
    public static final RegistryType<Advancement> ADVANCEMENT = RegistryType.of("modvoxel", "advancement");

    private Registries() {
    }
}
