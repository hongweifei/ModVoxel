package dev.modvoxel.client.scene;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.world.HudBuilder;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.scene.Camera;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SceneStateTest {

    private static MeshData hudMesh(int width, int height, SceneState state) {
        HudBuilder.Frame frame = new HudBuilder.Frame();
        frame.updateHud(width, height, state, UnderwaterState.NONE);
        return new MeshData(HudBuilder.LAYOUT,
                Arrays.copyOf(frame.vertexDataUnsafe(),
                        frame.vertexCount() * HudBuilder.LAYOUT.floatsPerVertex()),
                Arrays.copyOf(frame.indexDataUnsafe(), frame.indexCount()),
                PrimitiveTopology.TRIANGLES);
    }

    @Test
    void cameraHotbarAndImmutableSceneStateContracts() {
        sceneCameraMatchesRenderApiCameraAndValidatesInputs();
        hotbarSlotFromStackUsesAtlasColourAndFallback();
        sceneStateIsImmutableAndPadsMissingHotbarSlots();
    }

    @Test
    void hudGeometryReflectsSelectionAndOccupancy() {
        hudGeometryReflectsSelectionAndOccupiedSlots();
    }

    private void sceneCameraMatchesRenderApiCameraAndValidatesInputs() {
        SceneCamera pose = new SceneCamera(new Vec3(1.5, 76.2, -4.0), 35.0f, -18.0f, 70.0f, 0.1f);
        Camera camera = pose.toCamera(16.0f / 9.0f, 120.0f);

        assertEquals(pose.eyePosition(), camera.position());
        assertEquals(pose.yawDegrees(), camera.yawDegrees());
        assertEquals(pose.pitchDegrees(), camera.pitchDegrees());
        assertEquals(pose.fovDegrees(), camera.fovDegrees());
        assertEquals(pose.nearPlane(), camera.near());
        assertEquals(120.0f, camera.far());
        assertEquals(pose.forward(), camera.forward());
        assertEquals(pose.forward(), pose.withRotation(35.0f, -18.0f).forward());
        assertEquals(SceneCamera.DEFAULT_FOV_DEGREES, SceneCamera.defaults(Vec3.ZERO).fovDegrees());

        assertThrows(IllegalArgumentException.class,
                () -> new SceneCamera(Vec3.ZERO, 0.0f, 90.0f, 70.0f, 0.1f));
        assertThrows(IllegalArgumentException.class,
                () -> new SceneCamera(Vec3.ZERO, 0.0f, 0.0f, 1.0f, 0.1f));
        assertThrows(IllegalArgumentException.class,
                () -> new SceneCamera(Vec3.ZERO, 0.0f, 0.0f, 70.0f, 0.0f));
        assertThrows(IllegalArgumentException.class,
                () -> new SceneCamera(Vec3.ZERO, Float.NaN, 0.0f, 70.0f, 0.1f));
    }

    private void hotbarSlotFromStackUsesAtlasColourAndFallback() {
        GameRegistry registry = new GameRegistry();
        ResourceLocation stoneId = ResourceLocation.of("test", "stone");
        Block stoneBlock = new Block(BlockSettings.builder().build());
        registry.register(Registries.BLOCK, stoneId, stoneBlock);
        Item stoneItem = new Item(ItemSettings.builder().placeableBlock(stoneId).build());
        Item stickItem = new Item(ItemSettings.builder().build());
        registry.register(Registries.ITEM, ResourceLocation.of("test", "stone"), stoneItem);
        registry.register(Registries.ITEM, ResourceLocation.of("test", "stick"), stickItem);
        ProceduralAtlas atlas = ProceduralAtlas.generate(registry.registry(Registries.BLOCK));

        HotbarSlot stoneSlot = HotbarSlot.fromStack(ItemStack.of(stoneItem, 3), atlas, "test:stone");
        assertTrue(stoneSlot.occupied());
        assertEquals(atlas.averageColor(stoneId), stoneSlot.colorRgb());
        assertEquals("test:stone", stoneSlot.name());
        assertEquals(3, stoneSlot.count());

        HotbarSlot stickSlot = HotbarSlot.fromStack(ItemStack.of(stickItem, 2), atlas, "test:stick");
        assertTrue(stickSlot.occupied());
        assertEquals(HotbarSlot.DEFAULT_ICON_COLOR, stickSlot.colorRgb());
        assertEquals(2, stickSlot.count());

        assertSame(HotbarSlot.EMPTY, HotbarSlot.fromStack(ItemStack.EMPTY, atlas, "ignored"));
        assertThrows(IllegalArgumentException.class, () -> new HotbarSlot(-1, "x", 1));
        assertThrows(IllegalArgumentException.class, () -> new HotbarSlot(0x1000000, "x", 1));
        assertThrows(IllegalArgumentException.class, () -> new HotbarSlot(0xFFFFFF, "x", -1));
        assertThrows(IllegalArgumentException.class, () -> new HotbarSlot(0xFFFFFF, "x", 0));
    }

    private void sceneStateIsImmutableAndPadsMissingHotbarSlots() {
        SceneCamera camera = SceneCamera.defaults(new Vec3(0.0, 80.0, 0.0));
        List<HotbarSlot> slots = new ArrayList<>();
        slots.add(new HotbarSlot(0xFF0000, "test:red", 4));
        SceneState state = new SceneState(camera, 2, slots);
        assertEquals(1, state.hotbarSlots().size());
        assertEquals(0xFF0000, state.hotbarSlot(0).colorRgb());
        assertEquals(HotbarSlot.EMPTY, state.hotbarSlot(8));
        slots.set(0, HotbarSlot.EMPTY);
        assertEquals(0xFF0000, state.hotbarSlot(0).colorRgb());

        SceneState moved = state.withSelectedHotbarSlot(4);
        assertEquals(2, state.selectedHotbarSlot());
        assertEquals(4, moved.selectedHotbarSlot());
        assertSame(camera, moved.camera());
        assertEquals(9, SceneState.HOTBAR_SLOTS);
        assertEquals(0, SceneState.minimal(camera).hotbarSlots().size());
        assertEquals(HotbarSlot.EMPTY, SceneState.minimal(camera).hotbarSlot(0));

        assertThrows(IllegalArgumentException.class, () -> new SceneState(camera, -1, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new SceneState(camera, 9, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new SceneState(camera, 0, List.of(new HotbarSlot(0xFFFFFF, "a", 1),
                        new HotbarSlot(0xFFFFFF, "b", 1), new HotbarSlot(0xFFFFFF, "c", 1),
                        new HotbarSlot(0xFFFFFF, "d", 1), new HotbarSlot(0xFFFFFF, "e", 1),
                        new HotbarSlot(0xFFFFFF, "f", 1), new HotbarSlot(0xFFFFFF, "g", 1),
                        new HotbarSlot(0xFFFFFF, "h", 1), new HotbarSlot(0xFFFFFF, "i", 1),
                        new HotbarSlot(0xFFFFFF, "j", 1))));
        assertThrows(NullPointerException.class, () -> new SceneState(null, 0, List.of()));
        assertThrows(NullPointerException.class,
                () -> new SceneState(camera, 0, List.of((HotbarSlot) null)));
        assertThrows(IndexOutOfBoundsException.class, () -> state.hotbarSlot(9));
        assertThrows(IndexOutOfBoundsException.class, () -> state.hotbarSlot(-1));
    }

    private void hudGeometryReflectsSelectionAndOccupiedSlots() {
        SceneCamera camera = SceneCamera.defaults(new Vec3(0.0, 80.0, 0.0));
        List<HotbarSlot> empty = new ArrayList<>();
        for (int index = 0; index < SceneState.HOTBAR_SLOTS; index++) {
            empty.add(HotbarSlot.EMPTY);
        }
        SceneState base = new SceneState(camera, 0, empty);
        MeshData baseMesh = hudMesh(960, 540, base);
        assertEquals(HudBuilder.LAYOUT, baseMesh.layout());
        assertTrue(baseMesh.vertexCount() > 0);
        assertEquals(0, baseMesh.vertexCount() % 4);
        assertEquals(0, baseMesh.indexCount() % 6);

        List<HotbarSlot> occupied = new ArrayList<>(empty);
        occupied.set(0, new HotbarSlot(0xFF0000, "test:red", 1));
        SceneState withItem = new SceneState(camera, 0, occupied);
        MeshData itemMesh = hudMesh(960, 540, withItem);
        assertEquals(baseMesh.vertexCount() + 8, itemMesh.vertexCount());
        assertEquals(baseMesh.indexCount() + 12, itemMesh.indexCount());

        SceneState movedSelection = withItem.withSelectedHotbarSlot(1);
        MeshData movedMesh = hudMesh(960, 540, movedSelection);
        assertEquals(itemMesh.vertexCount(), movedMesh.vertexCount());
        assertFalse(java.util.Arrays.equals(itemMesh.vertexData(), movedMesh.vertexData()));
        assertArrayEquals(itemMesh.indexData(), movedMesh.indexData());

        MeshData zero = hudMesh(0, 0, base);
        assertEquals(0, zero.vertexCount());
        assertEquals(0, zero.indexCount());
        assertThrows(NullPointerException.class, () -> hudMesh(960, 540, null));
        assertNotEquals(0, baseMesh.triangleCount());
    }
}
