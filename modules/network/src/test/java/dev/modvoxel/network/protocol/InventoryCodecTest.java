package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryCodecTest {

    private static final ResourceLocation STICK_ID = ResourceLocation.parse("example:stick");

    private static GameRegistry registries() {
        GameRegistry registry = new GameRegistry();
        registry.register(Registries.ITEM, STICK_ID, new Item(ItemSettings.builder().maxStackSize(16).build()));
        registry.freeze();
        return registry;
    }

    @Test
    void slotWireRoundTripAndLimits() throws Exception {
        GameRegistry registry = registries();
        Item stick = registry.registry(Registries.ITEM).getOrThrow(STICK_ID);
        ItemStack stack = ItemStack.of(stick, 16, 0);

        WireSlot wire = InventoryCodec.toWire(registry, stack);
        assertEquals(new WireSlot(STICK_ID, 16, 0), wire);
        assertEquals(ItemStack.EMPTY, InventoryCodec.fromWire(registry, WireSlot.EMPTY));
        ItemStack decoded = InventoryCodec.fromWire(registry, wire);
        assertEquals(stack, decoded);
        assertEquals(List.of(WireSlot.EMPTY, wire),
                InventoryCodec.toWire(registry, List.of(ItemStack.EMPTY, stack)));
        assertEquals(List.of(ItemStack.EMPTY, stack),
                InventoryCodec.fromWire(registry, List.of(WireSlot.EMPTY, wire)));

        ProtocolException unknown = assertThrows(ProtocolException.class,
                () -> InventoryCodec.fromWire(registry, new WireSlot(ResourceLocation.parse("example:missing"), 1, 0)));
        assertTrue(unknown.getMessage().contains("Unknown item"));
        ProtocolException overStack = assertThrows(ProtocolException.class,
                () -> InventoryCodec.fromWire(registry, new WireSlot(STICK_ID, 17, 0)));
        assertTrue(overStack.getMessage().contains("Invalid slot stack"));
        ProtocolException overDamage = assertThrows(ProtocolException.class,
                () -> InventoryCodec.fromWire(registry, new WireSlot(STICK_ID, 1, 1)));
        assertTrue(overDamage.getMessage().contains("Invalid slot stack"));
    }
}
