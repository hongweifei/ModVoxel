package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.DataComponentCodec;
import dev.modvoxel.api.content.DataComponentMap;
import dev.modvoxel.api.content.DataComponentType;
import dev.modvoxel.api.content.DataComponentValue;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemSettings;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryCodecTest {

    private static final ResourceLocation STICK_ID = ResourceLocation.parse("example:stick");
    private static final ResourceLocation TOOL_ID = ResourceLocation.parse("example:tool");

    private static GameRegistry registries() {
        GameRegistry registry = new GameRegistry();
        registry.register(Registries.ITEM, STICK_ID, new Item(ItemSettings.builder().maxStackSize(16).build()));
        registry.register(Registries.ITEM, TOOL_ID, new Item(ItemSettings.builder()
                .maxStackSize(1).maxDamage(10).build()));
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

    @Test
    void slotWirePreservesAllComponentsAndRejectsUnknownOnes() throws Exception {
        GameRegistry registry = registries();
        Item stick = registry.registry(Registries.ITEM).getOrThrow(STICK_ID);
        Item tool = registry.registry(Registries.ITEM).getOrThrow(TOOL_ID);
        DataComponentMap components = DataComponentMap.builder()
                .put(DataComponents.CUSTOM_NAME, "Bundled")
                .put(DataComponents.ENCHANTMENTS, Map.of(ResourceLocation.parse("example:sharpness"), 2))
                .put(DataComponents.SIGN_TEXT, List.of("top", "bottom"))
                .put(DataComponents.CUSTOM_DATA, new DataComponentValue.MapValue(Map.of(
                        "tier", new DataComponentValue.IntValue(3))))
                .build();
        ItemStack stack = ItemStack.of(stick, 12, components);
        WireSlot wire = InventoryCodec.toWire(registry, stack);
        assertEquals(components, wire.components());
        assertEquals(stack, InventoryCodec.fromWire(registry, wire));

        ItemStack damaged = ItemStack.of(tool, 1, 4)
                .withComponent(DataComponents.CUSTOM_NAME, "Worn");
        WireSlot damagedWire = InventoryCodec.toWire(registry, damaged);
        assertEquals(4, damagedWire.damage());
        assertEquals(damaged, InventoryCodec.fromWire(registry, damagedWire));

        DataComponentType<Integer> unregistered = new DataComponentType<>(
                ResourceLocation.parse("example:unregistered"),
                Integer.class,
                new DataComponentType.Codec<>() {
                    @Override
                    public DataComponentValue encode(Integer value) {
                        return new DataComponentValue.IntValue(value);
                    }

                    @Override
                    public Integer decode(DataComponentValue value) {
                        return ((DataComponentValue.IntValue) value).value();
                    }
                });
        DataComponentMap unknownMap = DataComponentMap.empty().with(unregistered, 1);
        WireSlot unknownWire = new WireSlot(STICK_ID, 1, unknownMap);
        ProtocolException direct = assertThrows(ProtocolException.class,
                () -> InventoryCodec.fromWire(registry, unknownWire));
        assertTrue(direct.getMessage().contains("Invalid slot stack"));
        ItemStack unknownStack = ItemStack.of(stick, 1, unknownMap);
        ProtocolException encodeFailure = assertThrows(ProtocolException.class,
                () -> InventoryCodec.toWire(registry, unknownStack));
        assertTrue(encodeFailure.getMessage().contains("Cannot encode item stack components"));
        assertEquals(DataComponentCodec.decode(DataComponentCodec.encode(components)), components);
    }
}
