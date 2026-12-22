package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.collision.VoxelShape;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.BundledModsFixture;
import dev.modvoxel.client.target.Targeting;
import dev.modvoxel.client.world.BlockVisuals.BlockBox;
import dev.modvoxel.client.world.BlockVisuals.VisualShape;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 真实捆绑内容中的小型植物必须使用非整格碰撞/轮廓与交叉几何。 */
class PlantBlockVisualTest {

    private static final List<String> SMALL_PLANTS = List.of(
            "wildflowers",
            "short_dry_grass",
            "tall_dry_grass",
            "bush",
            "firefly_bush",
            "red_shrub",
            "short_grass",
            "tall_grass",
            "fern",
            "large_fern",
            "dandelion",
            "poppy",
            "cornflower",
            "oxeye_daisy",
            "dead_bush",
            "closed_eyeblossom",
            "open_eyeblossom",
            "spore_blossom",
            "nether_wart",
            "small_dripleaf",
            "big_dripleaf",
            "cocoa",
            "leaf_litter",
            "pink_petals",
            "glow_lichen");

    private static final Set<String> GROUND_COVER = Set.of("leaf_litter", "pink_petals", "glow_lichen");
    private static final Set<String> SINGLE_BOX_PLANTS = Set.of("cocoa");

    @Test
    void smallPlantsUseCrossGeometryAndNonFullOutline() {
        try (BundledModsFixture fixture = BundledModsFixture.open("plant-visual-", 31L)) {
            Registry<Block> blocks = fixture.runtime().registries().registry(Registries.BLOCK);
            ProceduralAtlas atlas = ProceduralAtlas.generate(blocks);
            BlockVisuals visuals = new BlockVisuals(blocks, atlas,
                    fixture.runtime().world().dimension().settings().emptyBlock());

            for (String path : SMALL_PLANTS) {
                ResourceLocation id = BundledModsFixture.ownedId("block", path);
                Block block = blocks.getOrThrow(id);
                BlockState state = block.defaultState();
                assertFalse(block.settings().fullCube(), path + " must not be a full cube");
                assertFalse(block.settings().solid(), path + " must not collide as a full block");
                VoxelShape outline = state.outlineShape();
                assertFalse(outline.isFullCube(), path + " selection outline must not be 1x1x1");
                VisualShape shape = visuals.shape(state);
                assertNotNull(shape);
                assertFalse(shape.fullCube(), path + " render geometry must not be a full cube");
                BlockBox envelope = shape.envelope();
                BlockBox selection = Targeting.selectionBounds(visuals, state);
                assertEquals(envelope, selection);
                assertTrue(selection.maxX() - selection.minX() < 1.0f
                                || selection.maxZ() - selection.minZ() < 1.0f,
                        path + " selection outline must not be a full block");
                assertTrue(selection.maxY() - selection.minY() < 1.0f,
                        path + " selection outline must not be full height");
                String diagnostic = path + " id=" + id + " settings=" + block.settings()
                        + " boxes=" + shape.boxes().stream().map(box -> box.box().toString()).toList();
                assertTrue(envelope.maxX() - envelope.minX() <= 0.95f
                                || envelope.maxZ() - envelope.minZ() <= 0.95f,
                        diagnostic);
                assertTrue(envelope.maxY() - envelope.minY() <= 0.95f, diagnostic);
                if (GROUND_COVER.contains(path)) {
                    assertTrue(envelope.maxY() - envelope.minY() <= 0.125f,
                            path + " ground cover must stay flat");
                } else if (!SINGLE_BOX_PLANTS.contains(path)) {
                    assertTrue(shape.boxes().size() >= 2,
                            path + " small plants must use crossed or layered geometry");
                    assertCrossedPlanes(path, shape);
                }
            }
        }
    }

    @Test
    void everyNonFullPlantPathHasNonFullClientGeometry() {
        try (BundledModsFixture fixture = BundledModsFixture.open("plant-geometry-", 31L)) {
            Registry<Block> blocks = fixture.runtime().registries().registry(Registries.BLOCK);
            ProceduralAtlas atlas = ProceduralAtlas.generate(blocks);
            BlockVisuals visuals = new BlockVisuals(blocks, atlas,
                    fixture.runtime().world().dimension().settings().emptyBlock());
            for (ResourceLocation id : blocks.locations()) {
                Block block = blocks.getOrThrow(id);
                if (block.settings().fullCube()
                        || !BlockShapeGeometry.isPlantPath(id.path())) {
                    continue;
                }
                VisualShape shape = visuals.shape(block.defaultState());
                assertFalse(shape.fullCube(), id + " non-full plant fell back to a full cube: "
                        + shape.boxes());
            }
        }
    }

    private static void assertCrossedPlanes(String path, VisualShape shape) {
        boolean planeAlongX = false;
        boolean planeAlongZ = false;
        for (var box : shape.boxes()) {
            BlockBox value = box.box();
            float widthX = value.maxX() - value.minX();
            float widthZ = value.maxZ() - value.minZ();
            if (widthX <= 0.25f && widthZ >= 0.7f) {
                planeAlongX = true;
            }
            if (widthZ <= 0.25f && widthX >= 0.7f) {
                planeAlongZ = true;
            }
        }
        assertTrue(planeAlongX && planeAlongZ,
                path + " must render two perpendicular plant planes, boxes=" + shape.boxes());
    }
}
