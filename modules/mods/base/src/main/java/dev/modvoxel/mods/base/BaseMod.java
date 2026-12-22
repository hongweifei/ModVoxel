package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockProperty;
import dev.modvoxel.api.content.Enchantment;
import dev.modvoxel.api.content.EnchantmentRarity;
import dev.modvoxel.api.content.EnchantmentSettings;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.Menu;
import dev.modvoxel.api.content.MenuSettings;
import dev.modvoxel.api.content.Particle;
import dev.modvoxel.api.content.ParticleSettings;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.mod.ModInitializer;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.TagKey;
import dev.modvoxel.engine.redstone.RedstoneEngine;

import java.util.List;

/**
 * 核心内容模组入口点：核心契约、流体与维度、共享方块实体契约、共享标签词汇、核心自检内容及官方路径注册基线。
 */
public final class BaseMod implements ModInitializer {

    public static final String NAMESPACE = "modvoxel.base";

    /** 物品标签包含木板状建筑物品；由木材主题绑定成员。 */
    public static final TagKey<Item> PLANKS = TagKey.of(Registries.ITEM, NAMESPACE, "planks");

    /** 物品包含棒状手柄的标签物品；由工具和合成配方使用。 */
    public static final TagKey<Item> STICKS = TagKey.of(Registries.ITEM, NAMESPACE, "sticks");

    public static final String WATER_LEVEL_PROPERTY = "level";
    public static final String WATER_FALLING_PROPERTY = "falling";
    public static final String LAVA_LEVEL_PROPERTY = "level";
    public static final String LAVA_FALLING_PROPERTY = "falling";

    public static final TagKey<Fluid> WATER_FLUID_TAG =
            TagKey.of(Registries.FLUID, NAMESPACE, "water");
    public static final TagKey<Fluid> LAVA_FLUID_TAG =
            TagKey.of(Registries.FLUID, NAMESPACE, "lava");

    /**
     * 水流水平属性。值首先按照默认源级别（8）排序，因此变体索引 0 在保存的世界数据中保留完整源状态。8 是源/完整方块；1 是最薄的水平流。
     */
    public static final BlockProperty<Integer> WATER_LEVEL =
            BlockProperty.of("level", Integer.class, List.of(8, 7, 6, 5, 4, 3, 2, 1), 8);

    /** 水单元是否是垂直落柱的一部分。 */
    public static final BlockProperty<Boolean> WATER_FALLING = BlockProperty.bool("falling", false);

    @Override
    public void onInitialize(ModContext context) {
        BaseStarterContent.register(context);
        BaseBlockEntities.register(context);
        BaseFluidContent.register(context);
        RedstoneEngine redstone = new RedstoneEngine(context.events());
        BaseRedstoneContent.register(context, redstone);
        ParityContent.register(context);
        BaseExperienceRuntime.register(context);
        BaseTameableRuntime.register(context);
        dev.modvoxel.mods.kit.BlockBehaviorEngine.registerEvents(context);

        context.registries().register(Registries.PARTICLE, id("ember_mote"),
                new Particle(new ParticleSettings(24, 0.06, -0.01, true)));
        context.registries().register(Registries.MENU, id("inventory"),
                new Menu(new MenuSettings(36, true, "menu.modvoxel.base.inventory")));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(NAMESPACE, path);
    }
}
