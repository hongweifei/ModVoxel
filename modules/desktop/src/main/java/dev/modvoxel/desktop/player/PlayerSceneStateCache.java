package dev.modvoxel.desktop.player;

import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.client.player.PlayerBody;
import dev.modvoxel.client.scene.HotbarSlot;
import dev.modvoxel.client.scene.SceneCamera;
import dev.modvoxel.client.scene.SceneState;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 缓存每个帧 {@link SceneState} 和热键槽位描述符直到输入发生变化。 */
final class PlayerSceneStateCache {

    private ProceduralAtlas cachedSceneAtlas;
    private final ItemStack[] cachedHotbarStacks = new ItemStack[SceneState.HOTBAR_SLOTS];
    private final HotbarSlot[] cachedHotbarSlots = new HotbarSlot[SceneState.HOTBAR_SLOTS];
    private final Map<Item, String> cachedItemNames = new IdentityHashMap<>();
    private List<HotbarSlot> cachedHotbarList = List.of();
    private boolean hotbarDirty = true;
    private SceneState cachedSceneState;
    private double cachedFeetX;
    private double cachedFeetY;
    private double cachedFeetZ;
    private float cachedYaw;
    private float cachedPitch;
    private float cachedFov;
    private int cachedSelected;

    SceneState sceneState(ProceduralAtlas atlas, World world, PlayerBody body, Inventory inventory,
            int selectedSlot, int hotbarSize, float fovDegrees) {
        Objects.requireNonNull(atlas, "atlas");
        if (cachedSceneAtlas != atlas) {
            cachedSceneAtlas = atlas;
            Arrays.fill(cachedHotbarStacks, null);
            hotbarDirty = true;
        }
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        int displayedSlots = Math.min(hotbarSize, SceneState.HOTBAR_SLOTS);
        for (int index = 0; index < displayedSlots; index++) {
            ItemStack stack = inventory.getStack(index);
            if (cachedHotbarStacks[index] == stack) {
                continue;
            }
            cachedHotbarStacks[index] = stack;
            hotbarDirty = true;
            if (stack.isEmpty()) {
                cachedHotbarSlots[index] = HotbarSlot.EMPTY;
            } else {
                Item item = stack.item();
                String name = cachedItemNames.get(item);
                if (name == null) {
                    name = items.keyOf(item)
                            .map(key -> key.location().toString())
                            .orElse("item");
                    cachedItemNames.put(item, name);
                }
                cachedHotbarSlots[index] = HotbarSlot.fromStack(stack, atlas, name);
            }
        }
        if (hotbarDirty) {
            cachedHotbarList = List.copyOf(Arrays.asList(cachedHotbarSlots).subList(0, displayedSlots));
            hotbarDirty = false;
        }
        int selected = Math.floorMod(selectedSlot, SceneState.HOTBAR_SLOTS);
        Vec3 feet = body.feetPosition();
        float yaw = body.yawDegrees();
        float pitch = body.pitchDegrees();
        if (cachedSceneState != null
                && cachedSelected == selected
                && cachedFeetX == feet.x() && cachedFeetY == feet.y() && cachedFeetZ == feet.z()
                && cachedYaw == yaw && cachedPitch == pitch && cachedFov == fovDegrees) {
            return cachedSceneState;
        }
        SceneCamera camera = new SceneCamera(
                body.eyePosition(), yaw, pitch, fovDegrees, SceneCamera.DEFAULT_NEAR_PLANE);
        cachedFeetX = feet.x();
        cachedFeetY = feet.y();
        cachedFeetZ = feet.z();
        cachedYaw = yaw;
        cachedPitch = pitch;
        cachedFov = fovDegrees;
        cachedSelected = selected;
        cachedSceneState = new SceneState(camera, selected, cachedHotbarList);
        return cachedSceneState;
    }
}
