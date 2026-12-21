package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.engine.world.World;

/**
 * 从世界列坐标到注册的 {@link Biome} 的确定性映射。
 *
 * <p>世界在可选的 {@code modvoxel:biome_source} 注册表中查找由维度 id 键控的源。当未配置源时，{@link World#biomeAt(int, int)} 返回维度的默认生物群系，保留单生物群系生成。</p>
 */
@FunctionalInterface
public interface BiomeSource {

    /** 注册表 {@link BiomeSource} 实例的类型，由维度 id 键入。 */
    RegistryType<BiomeSource> REGISTRY_TYPE = RegistryType.of("modvoxel", "biome_source");

    /** 返回世界列的生物群系；必须是确定性的且非 null。 */
    Biome biomeAt(World world, int worldX, int worldZ);
}
