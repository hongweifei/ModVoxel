package dev.modvoxel.desktop.player;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.effect.ParticleSystem;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.texture.AtlasSprite;

/** 桌面播放器的脚步/着陆、进水/气泡和表面颜色发射。 */
final class PlayerParticles {

    private static final double FOOTSTEP_DISTANCE = 1.4;

    private final World world;
    private final ParticleSystem particles;
    private double walkedDistance;
    private boolean wasUnderwater;
    private float underwaterBubbleTimer;

    PlayerParticles(World world, ParticleSystem particles) {
        this.world = world;
        this.particles = particles;
    }

    void resetWalkedDistance() {
        walkedDistance = 0.0;
    }

    void emitWaterParticles(ChunkRenderer chunks, float deltaSeconds, ProceduralAtlas atlas, Vec3 eye) {
        boolean underwater = chunks.isUnderwater(eye);
        if (underwater && !wasUnderwater) {
            AtlasSprite splash = atlas == null ? null : atlas.particleSpriteOrNull("splash");
            AtlasSprite droplet = atlas == null ? null : atlas.particleSpriteOrNull("splash");
            particles.spawnWaterSplash(eye.add(0.0, -0.35, 0.0), splash, droplet);
        }
        if (underwater) {
            underwaterBubbleTimer += deltaSeconds;
            if (underwaterBubbleTimer >= 0.10f) {
                underwaterBubbleTimer = 0.0f;
                AtlasSprite bubble = atlas == null ? null : atlas.particleSpriteOrNull("bubble");
                particles.spawnWaterBubble(eye, bubble);
            }
        } else {
            underwaterBubbleTimer = 0.0f;
        }
        wasUnderwater = underwater;
    }

    void emitMovementParticles(
            Vec3 before,
            boolean wasOnGround,
            double previousVerticalSpeed,
            Vec3 after,
            boolean onGround,
            boolean flying,
            boolean sprinting,
            ProceduralAtlas atlas) {
        if (!wasOnGround && onGround && previousVerticalSpeed < -3.5) {
            float impact = (float) Math.min(12.0, -previousVerticalSpeed * 0.25);
            particles.spawnLandDust(after, impact, groundColor(after, atlas));
        }
        if (onGround && !flying) {
            double dx = after.x() - before.x();
            double dz = after.z() - before.z();
            walkedDistance += Math.sqrt(dx * dx + dz * dz);
            if (walkedDistance >= FOOTSTEP_DISTANCE) {
                walkedDistance = 0.0;
                particles.spawnFootstepDust(after, groundColor(after, atlas), sprinting);
            }
        } else {
            walkedDistance = 0.0;
        }
    }

    private int groundColor(Vec3 feet, ProceduralAtlas atlas) {
        if (atlas == null) {
            return 0x9A958A;
        }
        int blockY = (int) Math.floor(feet.y() - 0.1);
        BlockState state = world.getBlockState((int) Math.floor(feet.x()), blockY, (int) Math.floor(feet.z()));
        return blockColor(state, atlas, 0x9A958A);
    }

    int blockColor(BlockState state, ProceduralAtlas atlas, int fallback) {
        if (atlas == null) {
            return fallback;
        }
        ResourceLocation id = world.registries().registry(Registries.BLOCK).keyOf(state.block())
                .map(key -> key.location())
                .orElse(null);
        if (id != null && atlas.findSprite(ProceduralAtlas.spriteId(id)).isPresent()) {
            return atlas.averageColor(id);
        }
        return fallback;
    }
}
