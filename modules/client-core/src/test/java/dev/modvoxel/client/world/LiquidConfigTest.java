package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.resource.StrictJson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LiquidConfigTest {

    @Test
    void waterLavaCustomAndRuleParametersMatchResources() {
        StrictJson.JsonValue water = StrictJson.load(LiquidConfig.WATER_RESOURCE);
        StrictJson.JsonValue lava = StrictJson.load(LiquidConfig.LAVA_RESOURCE);
        StrictJson.JsonValue custom = StrictJson.load(LiquidConfig.CUSTOM_RESOURCE);
        StrictJson.JsonValue rules = StrictJson.load(LiquidConfig.RULES_RESOURCE);
        LiquidConfig config = LiquidConfig.get();
        assertEquals(water.field("colors").field("deep").color(), config.water().colors().deep());
        assertEquals(water.field("alpha").decimal(), config.water().alpha(), 1.0e-6f);
        assertEquals(lava.field("emission").decimal(), config.lava().emission(), 1.0e-6f);
        assertEquals(custom.field("glowThreshold").decimal(), config.custom().glowThreshold(), 1.0e-6f);
        assertEquals(rules.field("material").field("animationFps").decimal(),
                config.material().animationFps(), 1.0e-6f);
        assertEquals(rules.field("material").field("flowScaleBase").decimal(),
                config.material().flowScaleBase(), 1.0e-6f);

        ResourceLocation waterId = ResourceLocation.of("test", "water");
        LiquidAppearance waterAppearance = LiquidAppearance.forBlockId(waterId);
        assertEquals(config.water().colors().deep(), waterAppearance.deepColor());
        assertEquals(config.water().alpha(), waterAppearance.alpha(), 1.0e-6f);
        ResourceLocation customId = ResourceLocation.of("test", "acid");
        assertEquals(LiquidAppearance.Kind.CUSTOM, LiquidAppearance.forBlockId(customId).kind());
        assertEquals(config.custom().hideSky(), LiquidAppearance.forBlockId(customId).hideSky());
    }
}
