package dev.modvoxel.engine;

import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityPhysics;
import dev.modvoxel.engine.fluid.FluidContact;
import dev.modvoxel.engine.fluid.FluidState;
import dev.modvoxel.engine.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FluidContractTest {

    @Test
    void fluidSettingsAndRegisteredFluidContractsAreStrict() {
        fluidSettingsDefaultsAndValidationAreStrict();
        unregisteredLiquidYieldsNoFluidStateOrContactAndRegisteredFluidUsesSettings();
    }

    void fluidSettingsDefaultsAndValidationAreStrict() {
        FluidSettings defaults = FluidSettings.builder().build();
        assertEquals(7, defaults.flowDistance());
        assertEquals(5, defaults.tickDelay());
        assertEquals(8, defaults.sourceLevel());
        assertEquals("level", defaults.levelPropertyName());
        assertEquals("falling", defaults.fallingPropertyName());
        assertEquals(0.8, defaults.drag(), 0.0);
        assertEquals(0.0, defaults.damagePerSecond(), 0.0);
        assertFalse(defaults.drowns());

        assertThrows(IllegalArgumentException.class, () -> FluidSettings.builder().flowDistance(-1));
        assertThrows(IllegalArgumentException.class, () -> FluidSettings.builder().tickDelay(0));
        assertThrows(IllegalArgumentException.class, () -> FluidSettings.builder().lightEmission(16));
        assertThrows(IllegalArgumentException.class, () -> FluidSettings.builder().fogColor(0x1000000));
        assertThrows(IllegalArgumentException.class, () -> FluidSettings.builder().drag(1.1));
        assertThrows(IllegalArgumentException.class, () -> FluidSettings.builder().density(0.0));
        assertThrows(IllegalArgumentException.class, () -> FluidSettings.builder().viscosity(-1.0));
        assertThrows(IllegalArgumentException.class, () -> FluidSettings.builder().gravityFactor(1.5));
        assertThrows(IllegalArgumentException.class, () -> FluidSettings.builder().damageIntervalTicks(0));
        assertThrows(IllegalArgumentException.class, () -> FluidSettings.builder().levelPropertyName(""));
    }

    void unregisteredLiquidYieldsNoFluidStateOrContactAndRegisteredFluidUsesSettings() {
        TestContent content = TestContent.create();
        World world = content.newWorld(77L);
        world.setBlockState(2, 20, 2, content.unregisteredLiquid.defaultState());
        assertTrue(world.fluidFor(content.unregisteredLiquid).isEmpty());
        assertTrue(world.fluidStateFor(content.unregisteredLiquid.defaultState()).isEmpty());
        assertNull(world.fluidStateOrNull(content.unregisteredLiquid.defaultState()));
        assertTrue(world.fluidAt(2, 20, 2).isEmpty());
        Entity ignored = new Entity(1, content.walker, new Vec3(2.5, 20.0, 2.5));
        assertFalse(EntityPhysics.isInLiquid(world, ignored));
        assertEquals(FluidContact.NONE, EntityPhysics.liquidContact(world, ignored));
        Vec3 initial = new Vec3(1.0, 0.0, 0.0);
        assertSame(initial, EntityPhysics.applyLiquidPhysics(world, ignored, initial, 0.08, 0.0));

        world.setBlockState(2, 20, 2, content.water.defaultState());
        assertTrue(world.fluidFor(content.water).isPresent());
        FluidState water = world.fluidAt(2, 20, 2).orElseThrow();
        assertEquals(8, water.level());
        assertEquals(8.0 / 9.0, water.surfaceHeight(), 1.0e-9);
        Entity wet = new Entity(2, content.walker, new Vec3(2.5, 19.0, 2.5));
        Entity dry = new Entity(3, content.walker, new Vec3(6.5, 20.0, 6.5));
        FluidContact contact = EntityPhysics.liquidContact(world, wet);
        assertTrue(contact.touching());
        assertTrue(contact.eyeSubmerged());
        assertEquals(FluidContact.NONE, EntityPhysics.liquidContact(world, dry));
        Vec3 dryStep = EntityPhysics.applyLiquidPhysicsStep(world, dry,
                initial, 28.0, 1.0, 0.0, 0.05);
        assertSame(initial, dryStep, "dry step must return the input without allocation");
        assertEquals(1.0, dryStep.x(), 1.0e-9);
        Vec3 down = EntityPhysics.applyLiquidPhysics(world, wet, Vec3.ZERO, 0.08, 0.0, 1.0);
        assertTrue(down.y() < 0.0);
    }
}
