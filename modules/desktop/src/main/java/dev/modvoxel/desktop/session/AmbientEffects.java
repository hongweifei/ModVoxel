package dev.modvoxel.desktop.session;

import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.effect.ParticleSystem;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.World;

import java.util.Locale;
import java.util.Optional;

/**
 * 世界-空间环境粒子发射（寒冷的雪生物群系，周围点燃的火焰/烟雾方块）和粒子碰撞探测器。渲染线程上每未暂停帧，计时器就会前进一次。
 */
final class AmbientEffects {

    private final SessionContext ctx;
    private final ParticleSystem.Collider particleCollider = this::solidAt;
    private float ambientSnowTimer;
    private int ambientScanCounter;
    private int biomeCheckCounter;
    private boolean coldBiome;

    AmbientEffects(SessionContext ctx) {
        this.ctx = ctx;
    }

    ParticleSystem.Collider collider() {
        return particleCollider;
    }

    void prewarm() {
        synchronized (ctx.runtime.world()) {
            refreshColdBiome();
        }
        if (coldBiome && !ctx.chunks.isUnderwater(ctx.player.position())) {
            dev.modvoxel.render.texture.AtlasSprite snow = ctx.atlas.particleSpriteOrNull("snow");
            if (snow != null) {
                ctx.particles.spawnAmbientSnow(ctx.player.position(), snow, 24);
            }
        }
        emitLitBlockParticles(2);
    }

    void refreshColdBiome() {
        World world = ctx.runtime.world();
        Vec3 eye = ctx.player.position();
        Biome biome = world.biomeAt((int) Math.floor(eye.x()), (int) Math.floor(eye.z()));
        String path = ctx.runtime.registries().registry(Registries.BIOME).keyOf(biome)
                .map(key -> key.location().path().toLowerCase(Locale.ROOT))
                .orElse("");
        coldBiome = path.contains("cold") || path.contains("snow") || path.contains("ice")
                || path.contains("frozen") || path.contains("peak");
        biomeCheckCounter = 30;
    }

    void emit(float deltaSeconds) {
        if (biomeCheckCounter-- <= 0) {
            synchronized (ctx.runtime.world()) {
                refreshColdBiome();
            }
        }
        if (coldBiome && !ctx.chunks.isUnderwater(ctx.player.position())) {
            ambientSnowTimer += deltaSeconds;
            dev.modvoxel.render.texture.AtlasSprite snow = ctx.atlas.particleSpriteOrNull("snow");
            if (snow != null) {
                while (ambientSnowTimer >= 0.045f) {
                    ambientSnowTimer -= 0.045f;
                    ctx.particles.spawnAmbientSnow(ctx.player.position(), snow, 1);
                }
            }
        }
        ambientScanCounter++;
        if (ambientScanCounter % 4 == 0) {
            emitLitBlockParticles(1);
        }
    }

    void emitLitBlockParticles(int repeat) {
        dev.modvoxel.render.texture.AtlasSprite flame = ctx.atlas.particleSpriteOrNull("flame");
        dev.modvoxel.render.texture.AtlasSprite smoke = ctx.atlas.particleSpriteOrNull("smoke");
        int emitted = 0;
        Vec3 eye = ctx.player.position();
        int centerX = (int) Math.floor(eye.x());
        int centerY = (int) Math.floor(eye.y());
        int centerZ = (int) Math.floor(eye.z());
        World world = ctx.runtime.world();
        synchronized (world) {
            int minChunkX = Math.floorDiv(centerX - 7, 16);
            int maxChunkX = Math.floorDiv(centerX + 7, 16);
            int minChunkZ = Math.floorDiv(centerZ - 7, 16);
            int maxChunkZ = Math.floorDiv(centerZ + 7, 16);
            for (int chunkX = minChunkX; chunkX <= maxChunkX && emitted < 4; chunkX++) {
                for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ && emitted < 4; chunkZ++) {
                    Optional<ChunkColumn> optional = world.getLoadedChunk(chunkX, chunkZ);
                    if (optional.isEmpty()) {
                        continue;
                    }
                    ChunkColumn column = optional.get();
                    int originX = chunkX * 16;
                    int originZ = chunkZ * 16;
                    int x0 = Math.max(originX, centerX - 7);
                    int x1 = Math.min(originX + 15, centerX + 7);
                    int z0 = Math.max(originZ, centerZ - 7);
                    int z1 = Math.min(originZ + 15, centerZ + 7);
                    int y0 = Math.max(world.minY(), centerY - 5);
                    int y1 = Math.min(world.maxYExclusive() - 1, centerY + 5);
                    for (int y = y0; y <= y1 && emitted < 4; y++) {
                        for (int z = z0; z <= z1 && emitted < 4; z++) {
                            for (int x = x0; x <= x1 && emitted < 4; x++) {
                                BlockState state = column.getBlock(
                                        Math.floorMod(x, 16), y - world.minY(), Math.floorMod(z, 16));
                                if (state.block().settings().lightEmission() <= 0) {
                                    continue;
                                }
                                Object lit = state.values().get("lit");
                                if (Boolean.FALSE.equals(lit)) {
                                    continue;
                                }
                                emitted++;
                                Vec3 position = new Vec3(x + 0.5, y + 0.55, z + 0.5);
                                for (int burst = 0; burst < repeat; burst++) {
                                    ctx.particles.spawnFlameSmoke(position, flame, smoke);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean solidAt(double x, double y, double z) {
        World world = ctx.runtime.world();
        int blockY = (int) Math.floor(y);
        if (!world.containsY(blockY)) {
            return false;
        }
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        int chunkX = Math.floorDiv(blockX, 16);
        int chunkZ = Math.floorDiv(blockZ, 16);
        Optional<ChunkColumn> chunk = world.getLoadedChunk(chunkX, chunkZ);
        if (chunk.isEmpty()) {
            return false;
        }
        BlockState state = chunk.get().getBlock(
                Math.floorMod(blockX, 16),
                blockY - world.minY(),
                Math.floorMod(blockZ, 16));
        return state.block().settings().solid();
    }
}
