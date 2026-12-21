package dev.modvoxel.desktop.player;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.effect.ParticleConfig;
import dev.modvoxel.client.effect.ParticleSystem;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.render.texture.AtlasSprite;

/** 桌面播放器的脚步/着陆、进水/气泡和表面颜色发射。 */
final class PlayerParticles {

    private final World world;
    private final ParticleSystem particles;
    private final ParticleConfig.Player config = ParticleConfig.get().player();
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
            AtlasSprite splash = atlas == null ? null
                    : atlas.particleSpriteOrNull(config.splashSprite());
            AtlasSprite droplet = atlas == null ? null
                    : atlas.particleSpriteOrNull(config.dropletSprite());
            particles.spawnWaterSplash(eye.add(0.0, config.splashEyeOffsetY(), 0.0), splash, droplet);
        }
        if (underwater) {
            underwaterBubbleTimer += deltaSeconds;
            if (underwaterBubbleTimer >= config.bubbleInterval()) {
                underwaterBubbleTimer = 0.0f;
                AtlasSprite bubble = atlas == null ? null
                        : atlas.particleSpriteOrNull(config.bubbleSprite());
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
        if (!wasOnGround && onGround && previousVerticalSpeed < -config.landingMinFallSpeed()) {
            float impact = (float) Math.min(config.landingImpactMax(),
                    -previousVerticalSpeed * config.landingImpactScale());
            particles.spawnLandDust(after, impact, groundColor(after, atlas));
        }
        if (onGround && !flying) {
            double dx = after.x() - before.x();
            double dz = after.z() - before.z();
            walkedDistance += Math.sqrt(dx * dx + dz * dz);
            if (walkedDistance >= config.footstepDistance()) {
                walkedDistance = 0.0;
                particles.spawnFootstepDust(after, groundColor(after, atlas), sprinting);
            }
        } else {
            walkedDistance = 0.0;
        }
    }

    private int groundColor(Vec3 feet, ProceduralAtlas atlas) {
        if (atlas == null) {
            return config.groundFallbackColor();
        }
        int blockY = (int) Math.floor(feet.y() - config.groundSampleOffset());
        BlockState state = world.getBlockState((int) Math.floor(feet.x()), blockY, (int) Math.floor(feet.z()));
        return blockColor(state, atlas, config.groundFallbackColor());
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
