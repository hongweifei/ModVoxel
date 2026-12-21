package dev.modvoxel.engine.spawn;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.world.World;

import java.util.Objects;

/** 自然生成位置上下文，传递给规则谓词。 */
public record SpawnContext(
        World world,
        Vec3 position,
        Biome biome,
        ResourceLocation biomeId,
        int light,
        BlockState ground,
        BlockState feet,
        BlockState head) {

    public SpawnContext {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(biome, "biome");
        Objects.requireNonNull(biomeId, "biomeId");
        Objects.requireNonNull(ground, "ground");
        Objects.requireNonNull(feet, "feet");
        Objects.requireNonNull(head, "head");
    }
}
