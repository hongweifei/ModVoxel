package dev.modvoxel.client.scene;

import dev.modvoxel.api.math.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnvironmentStateTest {

    @Test
    void dayCycleColorsTimeMappingAndValidationAreDeterministic() {
        dayDefaultsMatchOriginalSkyAndFogColors();
        nightDawnAndDuskProduceDistinctLighting();
        timeNormalizationAndWorldTimeMappingAreDeterministic();
    }

    private void dayDefaultsMatchOriginalSkyAndFogColors() {
        EnvironmentState day = EnvironmentState.DAY;
        assertEquals(0.25f, day.timeOfDay(), 1.0e-9f);
        EnvironmentState.Color sky = day.skyColor();
        EnvironmentState.Color fog = day.fogColor();
        assertEquals(0.62f, sky.red(), 1.0e-5f);
        assertEquals(0.78f, sky.green(), 1.0e-5f);
        assertEquals(0.92f, sky.blue(), 1.0e-5f);
        assertEquals(sky.red(), fog.red(), 1.0e-5f);
        assertEquals(sky.green(), fog.green(), 1.0e-5f);
        assertEquals(sky.blue(), fog.blue(), 1.0e-5f);
        assertEquals(1.0f, day.daylight(), 1.0e-5f);
        assertEquals(0.0f, day.starVisibility(), 1.0e-5f);
        assertEquals(1.0f, day.sunElevation(), 1.0e-5f);
        assertTrue(day.sunDirection().y() > 0.9);
        assertTrue(day.moonDirection().y() < -0.9);
    }

    private void nightDawnAndDuskProduceDistinctLighting() {
        EnvironmentState day = EnvironmentState.DAY;
        EnvironmentState night = EnvironmentState.NIGHT;
        EnvironmentState dawn = EnvironmentState.DAWN;
        EnvironmentState dusk = EnvironmentState.DUSK;

        assertTrue(night.skyColor().blue() < day.skyColor().blue() * 0.3f);
        assertTrue(night.fogColor().blue() < day.fogColor().blue() * 0.3f);
        assertTrue(night.daylight() < 0.2f);
        assertTrue(night.daylight() >= 0.12f);
        assertTrue(day.daylight() > night.daylight() + 0.7f);
        assertTrue(night.starVisibility() > 0.9f);
        assertTrue(dawn.starVisibility() < 0.2f);
        assertTrue(night.starVisibility() > dawn.starVisibility() + 0.7f);
        assertEquals(-1.0f, night.sunElevation(), 1.0e-5f);
        assertTrue(night.sunDirection().y() < -0.9);
        assertTrue(night.moonDirection().y() > 0.9);

        // 黎明/黄昏是温暖的暮光与红色和蓝色的混合。
        assertTrue(dawn.skyColor().red() > dawn.skyColor().blue() + 0.2f);
        assertTrue(dusk.skyColor().red() > dusk.skyColor().blue() + 0.2f);
        assertTrue(dawn.fogColor().red() > dawn.fogColor().blue() + 0.15f);
        assertNotEquals(day.skyColor(), dawn.skyColor());
        assertNotEquals(day.skyColor(), night.skyColor());
        assertEquals(dawn.skyColor(), dusk.skyColor(),
                "dawn and dusk share the horizon formula");
        // 白天的太阳圆盘苍白/高，黄昏的太阳更温暖。
        assertTrue(day.sunColor().green() > dawn.sunColor().green());
        assertEquals(0.80f, night.moonColor().red(), 1.0e-6f);
    }

    private void timeNormalizationAndWorldTimeMappingAreDeterministic() {
        assertEquals(0.25f, new EnvironmentState(1.25f).timeOfDay(), 1.0e-6f);
        assertEquals(0.75f, EnvironmentState.ofTimeOfDay(-0.25f).timeOfDay(), 1.0e-6f);
        assertEquals(0.25f, EnvironmentState.fromWorldTime(0, 24_000, 0.25f).timeOfDay(), 1.0e-6f);
        assertEquals(0.5f, EnvironmentState.fromWorldTime(6_000, 24_000, 0.25f).timeOfDay(), 1.0e-6f);
        assertEquals(0.75f, EnvironmentState.fromWorldTime(12_000, 24_000, 0.25f).timeOfDay(), 1.0e-6f);
        assertEquals(EnvironmentState.fromWorldTime(6_000, 24_000, 0.25f).skyColor(),
                EnvironmentState.fromWorldTime(30_000, 24_000, 0.25f).skyColor());
        assertEquals(EnvironmentState.NIGHT.skyColor(),
                EnvironmentState.fromWorldTime(12_000, 24_000, 0.25f).skyColor());
        Vec3 sun = EnvironmentState.DAY.sunDirection();
        assertEquals(1.0, sun.length(), 1.0e-9);

        assertThrows(IllegalArgumentException.class, () -> new EnvironmentState(Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> new EnvironmentState(Float.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> EnvironmentState.fromWorldTime(0, 0, 0.0f));
        assertThrows(IllegalArgumentException.class, () -> EnvironmentState.fromWorldTime(0, 24000, Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> new EnvironmentState.Color(1.2f, 0.0f, 0.0f));
        assertThrows(IllegalArgumentException.class, () -> new EnvironmentState.Color(0.0f, Float.NaN, 0.0f));
    }
}
