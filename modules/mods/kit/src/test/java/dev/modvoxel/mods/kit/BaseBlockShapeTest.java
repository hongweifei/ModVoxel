package dev.modvoxel.mods.kit;

import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.Axis;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.ToolClass;
import dev.modvoxel.api.math.Direction;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BaseBlockShapeTest {

    private static Block block(java.util.function.Supplier<BlockSettings.Builder> builder) {
        return new Block(builder.get().build());
    }

    private static boolean hasBox(VoxelShape shape, double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ) {
        for (VoxelShape.Box box : shape.boxes()) {
            if (Math.abs(box.minX() - minX) < 1.0e-9 && Math.abs(box.minY() - minY) < 1.0e-9
                    && Math.abs(box.minZ() - minZ) < 1.0e-9 && Math.abs(box.maxX() - maxX) < 1.0e-9
                    && Math.abs(box.maxY() - maxY) < 1.0e-9 && Math.abs(box.maxZ() - maxZ) < 1.0e-9) {
                return true;
            }
        }
        return false;
    }

    @Test
    void buildingFamiliesExposeCollisionAndOutlineShapes() {
        slabsUseTypePropertyForBottomTopAndDoubleShapes();
        stairsExposeBaseHalfAndFacingStepHalf();
        fencesWallsGatesPanesAndDoorsUseConnectionProperties();
        plantsLaddersSignsTorchesAndCarpetsSeparateCollisionAndOutline();
    }

    @Test
    void utilityFamiliesAndHelpersStayInsideTheUnitCube() {
        furnitureAndUtilityBlocksHaveDetailedCollisionShapes();
        specialBlockHelpersExposeShapesAndPhysicsSettings();
        everyShapeHelperProducesBoxesInsideTheUnitCube();
    }

    private void slabsUseTypePropertyForBottomTopAndDoubleShapes() {
        Block slab = block(() -> Shapes.slab(1.0f, null));
        assertEquals(0.5, slab.defaultState().collisionShape().maxY(), 1.0e-9);
        BlockState top = slab.stateWith(Map.of("type", "top"));
        assertEquals(0.5, top.collisionShape().minY(), 1.0e-9);
        assertEquals(1.0, top.collisionShape().maxY(), 1.0e-9);
        assertTrue(slab.stateWith(Map.of("type", "double")).collisionShape().isFullCube());
        assertEquals(slab.defaultState().collisionShape(), slab.defaultState().outlineShape());
    }

    private void stairsExposeBaseHalfAndFacingStepHalf() {
        Block stairs = block(() -> Shapes.stairs(1.0f, null));
        BlockState east = stairs.stateWith(Map.of("facing", Direction.EAST, "half", "bottom"));
        assertTrue(hasBox(east.collisionShape(), 0, 0, 0, 1, 0.5, 1));
        assertTrue(hasBox(east.collisionShape(), 0.5, 0.5, 0, 1, 1, 1));
        BlockState westTop = stairs.stateWith(Map.of("facing", Direction.WEST, "half", "top"));
        assertTrue(hasBox(westTop.collisionShape(), 0, 0.5, 0, 1, 1, 1));
        assertTrue(hasBox(westTop.collisionShape(), 0, 0, 0, 0.5, 0.5, 1));
        BlockState inner = stairs.stateWith(Map.of("facing", Direction.EAST, "shape", "inner_left"));
        assertTrue(inner.collisionShape().boxCount() >= 3);
    }

    private void fencesWallsGatesPanesAndDoorsUseConnectionProperties() {
        Block fence = block(() -> Shapes.fence(1.0f, null));
        BlockState northFence = fence.stateWith(Map.of("north", true));
        assertTrue(northFence.collisionShape().boxCount() > fence.defaultState().collisionShape().boxCount());
        assertTrue(hasBox(northFence.collisionShape(), 0.4375, 0.3125, 0, 0.5625, 0.8125, 0.375));

        Block wall = block(() -> Shapes.wall(1.0f, null));
        BlockState fullWall = wall.stateWith(Map.of("up", true, "north", true, "east", true));
        assertEquals(3, fullWall.collisionShape().boxCount());
        assertTrue(hasBox(fullWall.collisionShape(), 0.375, 0, 0, 0.625, 1, 0.3125));

        Block gate = block(() -> Shapes.fenceGate(1.0f, null));
        assertFalse(gate.defaultState().collisionShape().isEmpty());
        BlockState openGate = gate.stateWith(Map.of("open", true));
        assertTrue(openGate.collisionShape().isEmpty());
        assertFalse(openGate.outlineShape().isEmpty());

        Block pane = block(() -> Shapes.pane(0.3f));
        assertEquals(1, pane.defaultState().collisionShape().boxCount());
        assertTrue(hasBox(pane.stateWith(Map.of("north", true)).collisionShape(),
                0.4375, 0, 0, 0.5625, 1, 1));

        Block door = block(() -> Shapes.door(1.0f, ToolClass.AXE));
        BlockState closedNorth = door.stateWith(Map.of("facing", Direction.NORTH, "open", false));
        assertTrue(hasBox(closedNorth.collisionShape(), 0, 0, 0, 1, 1, 0.1875));
        BlockState openNorth = door.stateWith(Map.of(
                "facing", Direction.NORTH, "open", true, "hinge", "right"));
        assertTrue(hasBox(openNorth.collisionShape(), 0.8125, 0, 0, 1, 1, 1));

        Block trapdoor = block(() -> Shapes.trapdoor(1.0f, ToolClass.AXE));
        assertTrue(hasBox(trapdoor.defaultState().collisionShape(), 0, 0, 0, 1, 0.1875, 1));
        assertTrue(hasBox(trapdoor.stateWith(Map.of("half", "top")).collisionShape(),
                0, 0.8125, 0, 1, 1, 1));
        assertTrue(hasBox(trapdoor.stateWith(Map.of("open", true, "facing", Direction.EAST)).collisionShape(),
                0.8125, 0, 0, 1, 1, 1));
    }

    private void plantsLaddersSignsTorchesAndCarpetsSeparateCollisionAndOutline() {
        Block poppy = block(() -> Shapes.plant(0.0f));
        assertTrue(poppy.defaultState().collisionShape().isEmpty());
        assertFalse(poppy.defaultState().outlineShape().isEmpty());

        Block ladder = block(() -> Shapes.ladder(0.4f));
        assertTrue(ladder.defaultState().collisionShape().isEmpty());
        assertFalse(ladder.defaultState().outlineShape().isEmpty());
        assertTrue(ladder.defaultState().block().settings().climbable());

        Block torch = block(() -> BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false)
                .outlineShape(BaseBlockShapes::torchOutline));
        assertTrue(torch.defaultState().collisionShape().isEmpty());
        assertFalse(torch.defaultState().outlineShape().isEmpty());

        Block sign = block(() -> Shapes.sign(1.0f));
        assertTrue(sign.defaultState().collisionShape().isEmpty());
        assertFalse(sign.defaultState().outlineShape().isEmpty());
        assertTrue(hasBox(sign.stateWith(Map.of("rotation", 0)).outlineShape(),
                0.4375, 0, 0.4375, 0.5625, 0.5, 0.5625));

        Block carpet = block(() -> Shapes.carpet(0.1f));
        assertEquals(0.0625, carpet.defaultState().collisionShape().maxY(), 1.0e-9);
        assertFalse(carpet.defaultState().collisionShape().isEmpty());
    }

    private void furnitureAndUtilityBlocksHaveDetailedCollisionShapes() {
        Block bed = block(() -> Shapes.bed(0.2f));
        assertEquals(0.5625, bed.defaultState().collisionShape().maxY(), 1.0e-9);
        Block farmland = block(() -> Shapes.farmland(0.6f));
        assertEquals(15.0 / 16.0, farmland.defaultState().collisionShape().maxY(), 1.0e-9);
        Block chain = block(() -> Shapes.copperChain(1.0f, null));
        assertTrue(hasBox(chain.stateWith(Map.of("axis", Axis.X)).collisionShape(),
                0, 0.4375, 0.4375, 1, 0.5625, 0.5625));
        Block dripstone = block(() -> Shapes.dripstone(1.5f, null));
        VoxelShape base = dripstone.stateWith(Map.of("thickness", "base")).collisionShape();
        VoxelShape tip = dripstone.stateWith(Map.of("thickness", "tip")).collisionShape();
        assertTrue(base.boxes()[0].width() > tip.boxes()[0].width());
        Block lantern = block(() -> Shapes.lantern(3.5f, 15));
        assertFalse(lantern.defaultState().collisionShape().isEmpty());
        Block campfire = block(() -> Shapes.campfire(2.0f));
        assertTrue(hasBox(campfire.defaultState().collisionShape(), 0, 0, 0, 1, 7.0 / 16.0, 1));
        Block pressurePlate = block(() -> Shapes.pressurePlate(0.5f, null));
        assertEquals(0.0625, pressurePlate.defaultState().collisionShape().maxY(), 1.0e-9);
        assertEquals(0.03125, pressurePlate.stateWith(Map.of("powered", true)).collisionShape().maxY(), 1.0e-9);
        Block snowLayer = block(() -> Shapes.snowLayer(0.1f));
        assertEquals(0.125, snowLayer.defaultState().collisionShape().maxY(), 1.0e-9);
        assertEquals(0.5, snowLayer.stateWith(Map.of("layers", 4)).collisionShape().maxY(), 1.0e-9);

        Block cactus = new Block(BlockSettings.builder()
                .collisionShape(BaseBlockShapes::cactus).outlineShape(BaseBlockShapes::cactus).build());
        assertTrue(hasBox(cactus.defaultState().collisionShape(), 0.0625, 0, 0.0625, 0.9375, 1, 0.9375));
        Block chest = new Block(BlockSettings.builder()
                .collisionShape(BaseBlockShapes::chest).outlineShape(BaseBlockShapes::chest).build());
        assertEquals(0.875, chest.defaultState().collisionShape().maxY(), 1.0e-9);
        assertEquals(0.5, new Block(BlockSettings.builder()
                .collisionShape(BaseBlockShapes::cake).build()).defaultState().collisionShape().maxY(), 1.0e-9);
        assertTrue(new Block(BlockSettings.builder()
                .collisionShape(BaseBlockShapes::anvil).build()).defaultState().collisionShape().boxCount() >= 3);
        assertTrue(new Block(BlockSettings.builder()
                .collisionShape(BaseBlockShapes::composter).build()).defaultState().collisionShape().boxCount() >= 4);
        assertTrue(new Block(BlockSettings.builder()
                .collisionShape(BaseBlockShapes::bamboo).build()).defaultState().collisionShape().minX() == 0.1875);
    }

    private void specialBlockHelpersExposeShapesAndPhysicsSettings() {
        Block soulSand = block(() -> Shapes.soulSand(0.5f, ToolClass.SHOVEL));
        assertEquals(14.0 / 16.0, soulSand.defaultState().collisionShape().maxY(), 1.0e-9);
        assertEquals(0.4, soulSand.defaultState().block().settings().speedFactor(), 1.0e-9);

        Block powderSnow = block(() -> Shapes.powderSnow(0.25f));
        assertTrue(powderSnow.defaultState().collisionShape().isEmpty());
        assertTrue(powderSnow.defaultState().outlineShape().isFullCube());
        assertTrue(powderSnow.defaultState().block().settings().sinking());

        Block cobweb = block(() -> Shapes.cobweb(4.0f));
        assertTrue(cobweb.defaultState().collisionShape().isEmpty());
        assertFalse(cobweb.defaultState().outlineShape().isEmpty());
        assertEquals(0.25, cobweb.defaultState().block().settings().speedFactor(), 1.0e-9);

        Block scaffolding = block(() -> Shapes.scaffolding(0.5f));
        assertEquals(14.0 / 16.0, scaffolding.defaultState().collisionShape().minY(), 1.0e-9);
        assertTrue(scaffolding.defaultState().block().settings().scaffolding());

        Block cauldron = block(() -> Shapes.cauldron(2.0f, ToolClass.PICKAXE));
        assertTrue(cauldron.defaultState().collisionShape().boxCount() >= 5);
        Block hopper = block(() -> Shapes.hopper(3.0f, ToolClass.PICKAXE));
        assertTrue(hopper.defaultState().collisionShape().boxCount() >= 3);
        Block rail = block(() -> Shapes.rail(0.7f));
        assertTrue(rail.defaultState().collisionShape().isEmpty());
        assertEquals(0.0625, rail.defaultState().outlineShape().maxY(), 1.0e-9);
    }

    private void everyShapeHelperProducesBoxesInsideTheUnitCube() {
        Block[] blocks = {
                block(() -> Shapes.full(1.0f, null)),
                block(() -> Shapes.transparentFull(1.0f, null)),
                block(() -> Shapes.leaves(0.2f)),
                block(() -> Shapes.plant(0.0f)),
                block(() -> Shapes.sapling(0.0f)),
                block(() -> Shapes.crop(0.0f)),
                block(() -> Shapes.slab(1.0f, null)),
                block(() -> Shapes.stairs(1.0f, null)),
                block(() -> Shapes.wall(1.0f, null)),
                block(() -> Shapes.fence(1.0f, null)),
                block(() -> Shapes.fenceGate(1.0f, null)),
                block(() -> Shapes.door(1.0f, null)),
                block(() -> Shapes.trapdoor(1.0f, null)),
                block(() -> Shapes.pressurePlate(0.5f, null)),
                block(() -> Shapes.button(0.5f, null)),
                block(() -> Shapes.sign(1.0f)),
                block(() -> Shapes.wallSign(1.0f)),
                block(() -> Shapes.hangingSign(1.0f)),
                block(() -> Shapes.pane(0.3f)),
                block(() -> Shapes.ladder(0.4f)),
                block(() -> Shapes.candle(0.1f)),
                block(() -> Shapes.banner(0.1f)),
                block(() -> Shapes.wallBanner(0.1f)),
                block(() -> Shapes.bed(0.2f)),
                block(() -> Shapes.carpet(0.1f)),
                block(() -> Shapes.copperChain(1.0f, null)),
                block(() -> Shapes.lightningRod(1.0f, null)),
                block(() -> Shapes.dripstone(1.5f, null)),
                block(() -> Shapes.lantern(3.5f, 15)),
                block(() -> Shapes.campfire(2.0f)),
                block(() -> Shapes.farmland(0.6f)),
                block(() -> Shapes.snowLayer(0.1f)),
                block(() -> Shapes.soulSand(0.5f, ToolClass.SHOVEL)),
                block(() -> Shapes.powderSnow(0.25f)),
                block(() -> Shapes.cobweb(4.0f)),
                block(() -> Shapes.scaffolding(0.5f)),
                block(() -> Shapes.cauldron(2.0f, ToolClass.PICKAXE)),
                block(() -> Shapes.hopper(3.0f, ToolClass.PICKAXE)),
                block(() -> Shapes.rail(0.7f))
        };
        for (Block block : blocks) {
            for (BlockState state : block.states()) {
                for (VoxelShape.Box box : state.collisionShape().boxes()) {
                    assertTrue(box.minX() >= 0.0 && box.maxX() <= 1.0);
                    assertTrue(box.minY() >= 0.0 && box.maxY() <= 1.0);
                    assertTrue(box.minZ() >= 0.0 && box.maxZ() <= 1.0);
                }
                for (VoxelShape.Box box : state.outlineShape().boxes()) {
                    assertTrue(box.minX() >= 0.0 && box.maxX() <= 1.0);
                    assertTrue(box.minY() >= 0.0 && box.maxY() <= 1.0);
                    assertTrue(box.minZ() >= 0.0 && box.maxZ() <= 1.0);
                }
            }
        }
    }
}
