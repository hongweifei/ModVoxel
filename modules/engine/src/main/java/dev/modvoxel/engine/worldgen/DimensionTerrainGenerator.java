package dev.modvoxel.engine.worldgen;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.RegistryType;
import dev.modvoxel.engine.world.World;

import java.util.Optional;

/**
 * 按维度注册的专用地形生成器。注册后默认 {@link TerrainStage}、{@link SurfaceStage} 与
 * {@link DecorationStage} 会把该维度的整代区块生成委托给此实现，而不是套用主世界通用阶段。
 *
 * <p>实现必须是确定性的、只写入当前 {@link WorldGenContext#chunk()}，且不请求相邻区块。
 * {@link #surfaceY(World, int, int)} 返回用于结构放置的实体地面顶端世界 Y；对于虚空列返回
 * {@link Integer#MIN_VALUE} 以阻止依赖地面的结构放置。</p>
 */
public interface DimensionTerrainGenerator {

    /** 维度 id 到专用生成器的注册表类型。 */
    RegistryType<DimensionTerrainGenerator> REGISTRY_TYPE =
            RegistryType.of("modvoxel", "dimension_terrain_generator");

    /** 基础地形：填充维度基底、流体与空腔结构。 */
    void generateTerrain(WorldGenContext context);

    /** 表面调整：按群系铺设表层方块、矿脉或地表细节。 */
    void generateSurface(WorldGenContext context);

    /** 装饰与地标：生成植被、植被群系点缀和固定地标。 */
    void generateDecoration(WorldGenContext context);

    /** 结构放置使用的实体地面顶端世界 Y，虚空返回 {@link Integer#MIN_VALUE}。 */
    int surfaceY(World world, int worldX, int worldZ);

    /** 查询维度专用生成器；没有注册时返回空。 */
    static Optional<DimensionTerrainGenerator> find(World world) {
        ResourceLocation dimensionId = world.settings().dimensionId();
        return world.registries().registry(REGISTRY_TYPE).get(dimensionId);
    }
}
