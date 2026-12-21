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
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.TagKey;

import java.util.List;

/**
 * 内置基础内容模组入口点。入门方块/物品、扩展的世界内容、奇偶校验表和流体/世界定义仅使用公共 API 通过此包中的内聚帮助程序注册；没有捆绑任何原始资产或代码。
 */
public final class BaseMod implements ModInitializer {

    public static final String NAMESPACE = "modvoxel.base";

    /** 物品标签包含木板状建筑物品；用于制作配方。 */
    public static final TagKey<Item> PLANKS = TagKey.of(Registries.ITEM, NAMESPACE, "planks");

    /** 物品包含棒状手柄的标签物品；由工具配方使用。 */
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
        ExpandedContent.register(context);
        ParityContent.register(context);
        BaseFluidContent.register(context);

        RegistryAccess registries = context.registries();
        registries.register(Registries.ENCHANTMENT, id("sure_grip"),
                new Enchantment(new EnchantmentSettings(3, EnchantmentRarity.UNCOMMON, 5, 35, false)));
        registries.register(Registries.PARTICLE, id("ember_mote"),
                new Particle(new ParticleSettings(24, 0.06, -0.01, true)));
        registries.register(Registries.MENU, id("inventory"),
                new Menu(new MenuSettings(36, true, "menu.modvoxel.base.inventory")));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.of(NAMESPACE, path);
    }
}
