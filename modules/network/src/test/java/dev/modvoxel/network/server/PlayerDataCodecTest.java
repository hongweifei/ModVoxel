package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Biome;
import dev.modvoxel.api.content.BiomeSettings;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.DataComponentValue;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.Dimension;
import dev.modvoxel.api.content.DimensionSettings;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.event.SimpleEventBus;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import dev.modvoxel.engine.worldgen.DefaultWorldPipeline;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerDataCodecTest {

    private static final ResourceLocation DIMENSION = ResourceLocation.of("test", "world");
    private static final ResourceLocation BIOME = ResourceLocation.of("test", "plains");
    private static final ResourceLocation AIR = ResourceLocation.of("test", "air");
    private static final ResourceLocation STONE = ResourceLocation.of("test", "stone");

    @TempDir
    Path tempDir;

    @Test
    void sidecarRoundTripsItemComponentsAndRejectsOldVersion() throws IOException {
        GameRegistry registries = new GameRegistry();
        SimpleEventBus events = new SimpleEventBus();
        Block air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false)
                .hardness(0.0f).build());
        Block stone = new Block(BlockSettings.builder().hardness(1.5f).build());
        Item item = new Item(ItemSettings.builder().maxStackSize(16).build());
        registries.register(Registries.BLOCK, AIR, air);
        registries.register(Registries.BLOCK, STONE, stone);
        registries.register(Registries.ITEM, STONE, item);
        registries.register(Registries.BIOME, BIOME, new Biome(BiomeSettings.builder()
                .surfaceBlock(STONE).subsurfaceBlock(STONE).surfaceDepth(1).build()));
        registries.register(Registries.DIMENSION, DIMENSION, new Dimension(DimensionSettings.builder()
                .emptyBlock(AIR).baseBlock(STONE).defaultBiome(BIOME)
                .minY(-64).height(128).seaLevel(0).build()));
        registries.freeze();
        World world = new World(
                new WorldSettings(DIMENSION, 5L), registries, events, new DefaultWorldPipeline(events));

        ItemStack stored = ItemStack.of(item, 3)
                .withComponent(DataComponents.CUSTOM_NAME, "Stored Stack")
                .withComponent(DataComponents.ENCHANTMENTS,
                        Map.of(ResourceLocation.of("test", "sharpness"), 4))
                .withComponent(DataComponents.SIGN_TEXT, List.of("top", "bottom"))
                .withComponent(DataComponents.CUSTOM_DATA, new DataComponentValue.MapValue(Map.of(
                        "tier", new DataComponentValue.IntValue(2))));
        List<ItemStack> inventory = new ArrayList<>(Collections.nCopies(36, ItemStack.EMPTY));
        inventory.set(0, stored);
        SavedPlayer player = new SavedPlayer(
                0.5, 0.5, 0.5, 10.0f, -5.0f, 0,
                List.copyOf(inventory),
                Map.of(EquipmentSlot.MAIN_HAND, ItemStack.EMPTY),
                PlayerSurvival.defaultState(),
                null);

        Path sidecar = tempDir.resolve("world.mvxw.players");
        PlayerDataStore.save(sidecar, Map.of("alice", player), registries);
        Map<String, SavedPlayer> loaded = PlayerDataStore.load(sidecar, world);
        SavedPlayer restored = loaded.get("alice");
        assertEquals(1, loaded.size());
        assertEquals(stored, restored.inventory().get(0));
        assertEquals("Stored Stack", restored.inventory().get(0)
                .getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
        assertEquals(4, restored.inventory().get(0)
                .getComponent(DataComponents.ENCHANTMENTS).orElseThrow()
                .get(ResourceLocation.of("test", "sharpness")));
        assertEquals(stored, restored.inventory().get(0));

        byte[] oldVersion = Files.readAllBytes(sidecar);
        oldVersion[7] = 2;
        Files.write(sidecar, oldVersion);
        IOException versionFailure = assertThrows(IOException.class, () -> PlayerDataStore.load(sidecar, world));
        assertTrue(versionFailure.getMessage().contains("Unsupported player data version 2"));

        byte[] malformedPayload = payloadWithMalformedSlotComponent();
        IOException componentFailure = assertThrows(
                IOException.class, () -> PlayerDataCodec.decode(malformedPayload, world));
        assertTrue(componentFailure.getMessage().contains("invalid data components"));
    }

    private static byte[] payloadWithMalformedSlotComponent() throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(buffer)) {
            output.writeInt(1);
            writeString(output, "alice");
            output.writeDouble(0.5);
            output.writeDouble(0.5);
            output.writeDouble(0.5);
            output.writeFloat(0.0f);
            output.writeFloat(0.0f);
            output.writeInt(0);
            output.writeDouble(20.0);
            output.writeInt(20);
            output.writeFloat(5.0f);
            output.writeFloat(0.0f);
            output.writeInt(300);
            output.writeByte(0);
            output.writeByte(1);
            writeString(output, STONE.toString());
            output.writeInt(1);
            output.writeInt(1);
            output.writeByte(2);
            for (int slot = 1; slot < 36; slot++) {
                output.writeByte(0);
            }
            for (EquipmentSlot ignored : EquipmentSlot.values()) {
                output.writeByte(0);
            }
            output.writeByte(0);
        }
        return buffer.toByteArray();
    }

    private static void writeString(DataOutputStream output, String value) throws IOException {
        byte[] encoded = value.getBytes(StandardCharsets.UTF_8);
        output.writeInt(encoded.length);
        output.write(encoded);
    }
}
