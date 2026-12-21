package dev.modvoxel.client.effect;

import dev.modvoxel.client.resource.StrictJson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ParticleConfigTest {

    @Test
    void emitterAndPlayerParametersMatchParticleResource() {
        StrictJson.JsonValue raw = StrictJson.load(ParticleConfig.RESOURCE);
        StrictJson.JsonValue emitters = raw.field("emitters");
        ParticleConfig config = ParticleConfig.get();
        assertEquals(emitters.field("place_puff").field("count").integer(),
                config.emitters().placePuff().count());
        assertEquals(emitters.field("place_puff").field("alpha").decimal(),
                config.emitters().placePuff().alpha(), 1.0e-6f);
        assertEquals(emitters.field("footstep_dust").field("countSprint").integer(),
                config.emitters().footstepDust().countSprint());
        assertEquals(emitters.field("flame_smoke").field("smoke").field("probability").decimal(),
                config.emitters().flameSmoke().smoke().probability(), 1.0e-6f);
        assertEquals(emitters.field("water_splash").field("typeOdd").string(),
                config.emitters().waterSplash().typeOdd().name());
        assertEquals(emitters.field("block_debris").field("shadeColor").color(),
                config.emitters().blockDebris().shadeColor());
        assertEquals(raw.field("player").field("footstepDistance").decimal(),
                (float) config.player().footstepDistance(), 1.0e-6f);
        assertEquals(raw.field("player").field("groundSampleOffset").decimal(),
                config.player().groundSampleOffset(), 1.0e-6f);
        assertEquals(raw.field("player").field("groundFallbackColor").color(),
                config.player().groundFallbackColor());
    }
}
