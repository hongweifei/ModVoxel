package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.BundledModsFixture;
import dev.modvoxel.client.world.BlockVisuals.VisualShape;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RedstoneBlockVisualTest {

    @Test
    void redstoneStatesExposePowerDirectionEmissionAndStateSprites() {
        try (BundledModsFixture fixture = BundledModsFixture.open("redstone-visual-", 77L)) {
            Registry<Block> blocks = fixture.runtime().registries().registry(Registries.BLOCK);
            ProceduralAtlas atlas = ProceduralAtlas.generate(blocks);
            BlockVisuals visuals = new BlockVisuals(blocks, atlas,
                    ResourceLocation.of("modvoxel.base", "air"));

            Block wire = blocks.getOrThrow(ResourceLocation.of("modvoxel.base", "redstone_wire"));
            BlockState poweredWire = wire.stateWith(Map.of(
                    "power", 15, "north", true, "east", true, "south", false, "west", false));
            VisualShape wireShape = visuals.shape(poweredWire);
            assertFalse(wireShape.fullCube());
            assertTrue(wireShape.boxes().size() >= 3, "wire arms render per connection state");
            assertTrue(wireShape.emission() > 0.0f);
            assertTrue(spriteContains(wireShape, "redstone_wire_power15"));
            VisualShape unpoweredWire = visuals.shape(wire.defaultState());
            assertEquals(0.0f, unpoweredWire.emission(), 1.0e-6f);
            assertTrue(spriteContains(unpoweredWire, "redstone_wire_off"));

            Block repeater = blocks.getOrThrow(ResourceLocation.of("modvoxel.base", "repeater"));
            BlockState poweredRepeater = repeater.stateWith(Map.of(
                    "facing", Direction.EAST, "delay", 2, "locked", false, "powered", true));
            VisualShape repeaterShape = visuals.shape(poweredRepeater);
            assertFalse(repeaterShape.fullCube());
            assertTrue(repeaterShape.boxes().size() >= 3);
            assertTrue(repeaterShape.emission() > 0.0f);
            assertTrue(spriteContains(repeaterShape, "repeater_on"));
            assertEquals(4, repeaterShape.boxes().size());

            Block comparator = blocks.getOrThrow(ResourceLocation.of("modvoxel.base", "comparator"));
            BlockState subtract = comparator.stateWith(Map.of(
                    "facing", Direction.WEST, "mode", "subtract", "powered", true, "power", 9));
            VisualShape comparatorShape = visuals.shape(subtract);
            assertTrue(comparatorShape.boxes().size() >= 4, "subtract comparator shows side torch");
            assertTrue(spriteContains(comparatorShape, "comparator_power9"));
            assertTrue(comparatorShape.emission() > 0.0f);

            Block lamp = blocks.getOrThrow(ResourceLocation.of("modvoxel.base", "redstone_lamp"));
            VisualShape lampOff = visuals.shape(lamp.defaultState());
            VisualShape lampOn = visuals.shape(lamp.stateWith(Map.of("lit", true)));
            assertEquals(0.0f, lampOff.emission(), 1.0e-6f);
            assertEquals(1.0f, lampOn.emission(), 1.0e-6f);
            assertTrue(spriteContains(lampOff, "redstone_lamp_off"));
            assertTrue(spriteContains(lampOn, "redstone_lamp_on"));

            Block torch = blocks.getOrThrow(ResourceLocation.of("modvoxel.base", "redstone_torch"));
            VisualShape torchOn = visuals.shape(torch.defaultState());
            VisualShape torchOff = visuals.shape(torch.stateWith(Map.of("lit", false)));
            assertTrue(torchOn.emission() > 0.0f);
            assertEquals(0.0f, torchOff.emission(), 1.0e-6f);
            assertTrue(spriteContains(torchOn, "redstone_torch_on"));

            Block hopper = blocks.getOrThrow(ResourceLocation.of("modvoxel.base", "hopper"));
            VisualShape hopperShape = visuals.shape(hopper.defaultState());
            assertFalse(hopperShape.fullCube());
            assertEquals(3, hopperShape.boxes().size());
            assertTrue(hopperShape.boxes().stream().anyMatch(box ->
                    box.box().minY() == 0.625f && box.box().maxY() == 1.0f));
            assertTrue(hopperShape.boxes().stream().anyMatch(box ->
                    box.box().minY() == 0.0f && box.box().maxY() == 0.25f));

            Block pistonHead = blocks.getOrThrow(ResourceLocation.of("modvoxel.base", "piston_head"));
            VisualShape eastHead = visuals.shape(pistonHead.stateWith(Map.of(
                    "facing", Direction.EAST, "type", "normal", "short", false)));
            assertFalse(eastHead.boxes().isEmpty());
            assertTrue(eastHead.boxes().stream().anyMatch(box -> box.box().maxX() == 1.0f));
            assertTrue(eastHead.boxes().stream().anyMatch(box -> box.box().minX() == 0.0f));

            Block piston = blocks.getOrThrow(ResourceLocation.of("modvoxel.base", "piston"));
            VisualShape extended = visuals.shape(piston.stateWith(Map.of(
                    "facing", Direction.EAST, "extended", true)));
            assertTrue(spriteContains(extended, "piston_extended"));

            Block dispenser = blocks.getOrThrow(ResourceLocation.of("modvoxel.base", "dispenser"));
            VisualShape triggered = visuals.shape(dispenser.stateWith(Map.of(
                    "facing", Direction.EAST, "triggered", true)));
            assertTrue(spriteContains(triggered, "dispenser_triggered"));
            assertTrue(triggered.emission() > 0.0f);

            Block rail = blocks.getOrThrow(ResourceLocation.of("modvoxel.base", "powered_rail"));
            VisualShape railShape = visuals.shape(rail.stateWith(Map.of(
                    "shape", "north_south", "powered", true)));
            assertFalse(railShape.fullCube());
            assertFalse(railShape.boxes().isEmpty());
            assertTrue(spriteContains(railShape, "powered_rail_on"));
        }
    }

    private static boolean spriteContains(VisualShape shape, String suffix) {
        return shape.boxes().stream().anyMatch(box ->
                box.sprites().up().id().toString().contains(suffix)
                        || box.sprites().north().id().toString().contains(suffix));
    }
}
