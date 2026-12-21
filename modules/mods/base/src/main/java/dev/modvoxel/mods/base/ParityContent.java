package dev.modvoxel.mods.base;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.mod.ModContext;

/**
 * 奇偶校验数据表与注册编排。
 *
 * <p>所有官方路径标识符和声明式属性均来自 {@code modvoxel.base:data/parity/*.tsv} 资源表，
 * 在初始化时一次性严格解析并传入各注册器；本类不保留 Java 标识符数组或默认回退表。</p>
 */
final class ParityContent {

    private ParityContent() {
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.of(BaseMod.NAMESPACE, path);
    }

    static void register(ModContext context) {
        ParityTables tables = ParityTables.load(context.resources());
        ParityBlockEntities.registerBlockEntities(context, tables);
        ParityBlocks.registerBlocksAndItems(context, tables);
        ParityBiomes.registerBiomes(context, tables);
        ParityEntities.registerEntityTypes(context, tables);
        ParityEffects.registerEffects(context, tables);
        ParityEffects.registerEnchantments(context, tables);
        ParityEffects.registerMenus(context, tables);
        ParityEffects.registerParticles(context, tables);
        ParityEffects.registerSounds(context, tables);
        ParityRecipes.registerRecipes(context, tables);
    }
}
