package dev.modvoxel.client.scene;

import dev.modvoxel.client.resource.StrictJson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EnvironmentConfigTest {

    @Test
    void configValuesMatchRawEnvironmentResource() {
        StrictJson.JsonValue raw = StrictJson.load(EnvironmentConfig.RESOURCE);
        EnvironmentConfig config = EnvironmentConfig.get();
        assertEquals(raw.field("dayLengthTicks").longValue(), config.dayLengthTicks());
        assertEquals(raw.field("times").field("day").decimal(), config.times().day(), 1.0e-6f);
        var rawSky = raw.field("sky");
        var sky = config.sky();
        var rawDaySky = rawSky.field("daySky").array();
        assertEquals(rawDaySky.get(0).decimal(), sky.daySky().red(), 1.0e-6f);
        assertEquals(rawDaySky.get(1).decimal(), sky.daySky().green(), 1.0e-6f);
        assertEquals(rawDaySky.get(2).decimal(), sky.daySky().blue(), 1.0e-6f);
        assertEquals(rawSky.field("daylight").field("floor").decimal(), sky.daylight().floor(), 1.0e-6f);
        var rawUnderwater = raw.field("underwater");
        assertEquals(rawUnderwater.field("surfaceBlendDepth").decimal(),
                config.underwater().surfaceBlendDepth(), 1.0e-6f);
        assertEquals(rawUnderwater.field("hudTintScale").decimal(),
                config.underwater().hudTintScale(), 1.0e-6f);
        var rawHud = raw.field("skyHud");
        assertEquals(rawHud.field("starSeed").longValue(), config.skyHud().starSeed());
        assertEquals(rawHud.field("starCount").integer(), config.skyHud().starCount());
        assertEquals(rawHud.field("moonSegments").integer(), config.skyHud().moonSegments());
    }
}
