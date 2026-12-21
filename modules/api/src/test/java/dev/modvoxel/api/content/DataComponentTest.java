package dev.modvoxel.api.content;

import dev.modvoxel.api.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataComponentTest {

    private static final ResourceLocation TEST_RANK_ID = ResourceLocation.of("test", "rank");
    private static final DataComponentType<Integer> TEST_RANK = DataComponents.find(TEST_RANK_ID)
            .map(type -> {
                @SuppressWarnings("unchecked")
                DataComponentType<Integer> cast = (DataComponentType<Integer>) type;
                return cast;
            })
            .orElseGet(() -> DataComponents.register(
                    TEST_RANK_ID,
                    Integer.class,
                    new DataComponentType.Codec<>() {
                        @Override
                        public DataComponentValue encode(Integer value) {
                            if (value < 0 || value > 100) {
                                throw new IllegalArgumentException("Rank outside [0, 100]");
                            }
                            return new DataComponentValue.IntValue(value);
                        }

                        @Override
                        public Integer decode(DataComponentValue value) {
                            if (!(value instanceof DataComponentValue.IntValue integer)) {
                                throw new IllegalArgumentException("Expected rank integer");
                            }
                            if (integer.value() < 0 || integer.value() > 100) {
                                throw new IllegalArgumentException("Rank outside [0, 100]");
                            }
                            return integer.value();
                        }
                    }));

    @Test
    void componentMapAndPatchAreImmutableNormalizedAndDeterministic() {
        DataComponentValue.MapValue custom = new DataComponentValue.MapValue(Map.of(
                "owner", new DataComponentValue.StringValue("alice"),
                "level", new DataComponentValue.IntValue(4)));
        DataComponentMap map = DataComponentMap.builder()
                .put(DataComponents.CUSTOM_NAME, "Frost Blade")
                .put(DataComponents.CUSTOM_DATA, custom)
                .build();

        assertEquals(2, map.size());
        assertEquals(List.of(DataComponents.CUSTOM_DATA, DataComponents.CUSTOM_NAME),
                new ArrayList<>(map.types()));
        assertEquals("Frost Blade", map.get(DataComponents.CUSTOM_NAME).orElseThrow());
        assertEquals(custom, map.get(DataComponents.CUSTOM_DATA).orElseThrow());
        assertTrue(map.contains(DataComponents.CUSTOM_NAME));
        assertFalse(map.contains(DataComponents.DAMAGE));

        DataComponentMap changed = map.with(DataComponents.DAMAGE, 3);
        assertEquals(3, changed.size());
        assertEquals(3, changed.get(DataComponents.DAMAGE).orElseThrow());
        assertFalse(map.contains(DataComponents.DAMAGE), "source map must stay immutable");
        assertEquals(map, changed.without(DataComponents.DAMAGE));
        assertSame(map, map.without(DataComponents.DAMAGE));
        assertEquals(changed, map.merge(changed));
        assertEquals(changed.hashCode(), map.merge(changed).hashCode());

        DataComponentPatch patch = DataComponentPatch.builder()
                .put(DataComponents.DAMAGE, 4)
                .remove(DataComponents.CUSTOM_NAME)
                .build();
        assertEquals(4, patch.get(DataComponents.DAMAGE).orElseThrow());
        assertTrue(patch.isRemoved(DataComponents.CUSTOM_NAME));
        DataComponentMap applied = patch.applyTo(map);
        assertEquals(4, applied.get(DataComponents.DAMAGE).orElseThrow());
        assertFalse(applied.contains(DataComponents.CUSTOM_NAME));
        assertEquals(custom, applied.get(DataComponents.CUSTOM_DATA).orElseThrow());

        DataComponentPatch override = DataComponentPatch.builder()
                .remove(DataComponents.DAMAGE)
                .put(DataComponents.CUSTOM_NAME, "Renamed")
                .build();
        DataComponentPatch merged = patch.merge(override);
        assertFalse(merged.get(DataComponents.DAMAGE).isPresent());
        assertTrue(merged.isRemoved(DataComponents.DAMAGE));
        assertFalse(merged.isRemoved(DataComponents.CUSTOM_NAME));
        assertEquals("Renamed", merged.get(DataComponents.CUSTOM_NAME).orElseThrow());

        assertEquals(applied, DataComponentCodec.decode(DataComponentCodec.encode(applied)));
        assertEquals(DataComponentMap.empty(), DataComponentMap.builder().put(DataComponents.CUSTOM_NAME, "x").remove(DataComponents.CUSTOM_NAME).build());
    }

    @Test
    void itemStackComponentReadWriteRemoveAndStackRules() {
        Item stackable = new Item(ItemSettings.builder().maxStackSize(16).build());
        Item tool = new Item(ItemSettings.builder().maxStackSize(1).maxDamage(10).build());
        Item custom = new Item(ItemSettings.builder().maxStackSize(4).build());
        Item metal = new Item(ItemSettings.builder().maxStackSize(1).maxDamage(10).build());

        assertTrue(ItemStack.EMPTY.isEmpty());
        assertTrue(ItemStack.EMPTY.components().isEmpty());
        assertEquals(0, ItemStack.EMPTY.damage());
        assertSame(ItemStack.EMPTY, ItemStack.EMPTY.withoutComponent(DataComponents.DAMAGE));
        assertThrows(IllegalStateException.class,
                () -> ItemStack.EMPTY.withComponent(DataComponents.CUSTOM_NAME, "bad"));
        assertThrows(IllegalStateException.class,
                () -> ItemStack.EMPTY.withComponents(DataComponentMap.empty().with(DataComponents.CUSTOM_NAME, "bad")));

        ItemStack plain = ItemStack.of(tool, 1);
        assertFalse(plain.hasComponent(DataComponents.DAMAGE));
        ItemStack damaged = ItemStack.of(tool, 1, 3);
        assertEquals(3, damaged.damage());
        assertEquals(3, damaged.components().get(DataComponents.DAMAGE).orElseThrow());
        assertNotEquals(plain, damaged);
        assertNotEquals(plain.hashCode(), damaged.hashCode());

        ItemStack named = damaged.withComponent(DataComponents.CUSTOM_NAME, "Pick");
        assertEquals(3, named.damage(), "unrelated component updates preserve durability");
        assertEquals("Pick", named.getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
        ItemStack repaired = named.withDamage(0);
        assertEquals(0, repaired.damage());
        assertFalse(repaired.hasComponent(DataComponents.DAMAGE));
        assertEquals("Pick", repaired.getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
        assertSame(ItemStack.EMPTY, named.withCount(0));
        assertEquals(3, named.withCount(1).damage());
        assertThrows(IllegalArgumentException.class, () -> named.withDamage(11));
        assertThrows(IllegalArgumentException.class, () -> ItemStack.of(tool, 1, 11));
        assertThrows(IllegalArgumentException.class, () -> ItemStack.of(stackable, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> ItemStack.of(stackable, 0));
        assertThrows(IllegalArgumentException.class, () -> ItemStack.of(stackable, 17));
        assertThrows(IllegalArgumentException.class,
                () -> ItemStack.of(stackable, 1, DataComponentMap.empty().with(DataComponents.DAMAGE, 1)));
        assertThrows(IllegalArgumentException.class, () -> ItemStack.of(custom, 5));
        assertThrows(IllegalArgumentException.class, () -> ItemStack.of(metal, 2));
        assertThrows(IllegalArgumentException.class,
                () -> ItemStack.of(tool, 1, 3, DataComponentMap.empty().with(DataComponents.DAMAGE, 2)));

        ItemStack first = ItemStack.of(stackable, 4, DataComponentMap.empty()
                .with(DataComponents.CUSTOM_NAME, "Batch")
                .with(TEST_RANK, 7));
        ItemStack second = ItemStack.of(stackable, 4, DataComponentMap.empty()
                .with(DataComponents.CUSTOM_NAME, "Batch")
                .with(TEST_RANK, 7));
        ItemStack differentRank = second.withComponent(TEST_RANK, 8);
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
        assertTrue(first.matches(second));
        assertTrue(first.canStackWith(second));
        assertFalse(first.canStackWith(differentRank));
        assertFalse(first.matches(differentRank));
        assertNotEquals(first, differentRank);
        assertTrue(first.grow(2).canStackWith(second));
        assertEquals(6, first.grow(2).count());
        assertEquals("Batch", first.grow(2).getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
        assertEquals("Batch", first.shrink(2).getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
        assertSame(ItemStack.EMPTY, first.shrink(4));
    }

    @Test
    void codecRoundTripsAllBuiltInAndCustomTypesDeterministically() {
        Map<ResourceLocation, Integer> enchants = new LinkedHashMap<>();
        enchants.put(ResourceLocation.of("modvoxel.equipment", "sharpness"), 5);
        enchants.put(ResourceLocation.of("modvoxel.equipment", "unbreaking"), 3);
        DataComponents.ContainerSlot slot = new DataComponents.ContainerSlot(
                ResourceLocation.of("modvoxel.stone", "stone"),
                12,
                DataComponentMap.empty().with(DataComponents.CUSTOM_NAME, "Stored"));
        DataComponentMap components = DataComponentMap.builder()
                .put(DataComponents.DAMAGE, 4)
                .put(DataComponents.CUSTOM_NAME, "Relic")
                .put(DataComponents.ENCHANTMENTS, enchants)
                .put(DataComponents.POTION, ResourceLocation.of("modvoxel.deepfreeze", "freezing"))
                .put(DataComponents.MAP_ID, ResourceLocation.of("modvoxel.base", "map_0"))
                .put(DataComponents.SIGN_TEXT, List.of("Line 1", "Line 2"))
                .put(DataComponents.CONTAINER, List.of(slot))
                .put(DataComponents.CUSTOM_DATA, new DataComponentValue.MapValue(Map.of(
                        "counts", new DataComponentValue.IntArrayValue(new int[] {1, 2, 3}),
                        "flags", new DataComponentValue.ListValue(List.of(
                                new DataComponentValue.BooleanValue(true),
                                new DataComponentValue.DoubleValue(2.5))))))
                .put(TEST_RANK, 99)
                .build();

        byte[] encoded = DataComponentCodec.encode(components);
        assertArrayEquals(encoded, DataComponentCodec.encode(components));
        assertEquals(components, DataComponentCodec.decode(encoded));

        Item tool = new Item(ItemSettings.builder().maxStackSize(1).maxDamage(10).build());
        ItemStack stack = ItemStack.of(tool, 1, components);
        byte[] stackPayload = DataComponentCodec.encode(stack.components());
        assertArrayEquals(encoded, stackPayload);
        ItemStack decoded = ItemStack.of(tool, 1, DataComponentCodec.decode(stackPayload));
        assertEquals(stack, decoded);
        assertEquals(4, decoded.damage());
        assertEquals(5, decoded.getComponent(DataComponents.ENCHANTMENTS).orElseThrow()
                .get(ResourceLocation.of("modvoxel.equipment", "sharpness")));
        assertEquals(slot, decoded.getComponent(DataComponents.CONTAINER).orElseThrow().get(0));
        assertEquals("Relic", decoded.getComponent(DataComponents.CUSTOM_NAME).orElseThrow());
    }

    @Test
    void strictCodecAndValueLimitsRejectUnknownMalformedAndOversizedData() {
        byte[] valid = DataComponentCodec.encode(
                DataComponentMap.empty().with(DataComponents.CUSTOM_NAME, "ok"));
        assertEquals(DataComponents.CUSTOM_NAME,
                DataComponentCodec.decode(valid).types().iterator().next());

        byte[] wrongVersion = valid.clone();
        wrongVersion[0] = 2;
        assertThrows(IllegalArgumentException.class, () -> DataComponentCodec.decode(wrongVersion));
        assertThrows(IllegalArgumentException.class, () -> DataComponentCodec.decode(new byte[0]));
        assertThrows(IllegalArgumentException.class,
                () -> DataComponentCodec.decode(java.util.Arrays.copyOf(valid, valid.length - 1)));
        assertThrows(IllegalArgumentException.class,
                () -> DataComponentCodec.decode(concat(valid, new byte[] {0})));

        DataComponentType<Integer> unregistered = new DataComponentType<>(
                ResourceLocation.of("test", "unregistered"),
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
        DataComponentMap unregisteredMap = DataComponentMap.empty().with(unregistered, 1);
        IllegalArgumentException unregisteredFailure = assertThrows(
                IllegalArgumentException.class, () -> DataComponentCodec.encode(unregisteredMap));
        assertTrue(unregisteredFailure.getMessage().contains("Unregistered data component type"));

        byte[] unknownType = payloadWithRawComponent("test:missing");
        IllegalArgumentException unknownFailure = assertThrows(
                IllegalArgumentException.class, () -> DataComponentCodec.decode(unknownType));
        assertTrue(unknownFailure.getMessage().contains("Unknown data component type 'test:missing'"));

        byte[] unsorted = payloadWithTwoRawComponents("modvoxel:damage", "modvoxel:custom_name");
        assertThrows(IllegalArgumentException.class, () -> DataComponentCodec.decode(unsorted));
        byte[] duplicate = payloadWithTwoRawComponents("modvoxel:damage", "modvoxel:damage");
        assertThrows(IllegalArgumentException.class, () -> DataComponentCodec.decode(duplicate));

        assertThrows(IllegalArgumentException.class,
                () -> new DataComponentValue.StringValue("x".repeat(DataComponents.MAX_STRING_CHARS + 1)));
        assertThrows(IllegalArgumentException.class,
                () -> new DataComponentValue.ByteArrayValue(new byte[DataComponents.MAX_ARRAY_LENGTH + 1]));
        assertThrows(IllegalArgumentException.class,
                () -> new DataComponentValue.FloatValue(Float.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> new DataComponentValue.DoubleValue(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class,
                () -> new DataComponentValue.MapValue(Map.of("", new DataComponentValue.IntValue(1))));

        DataComponentMap.Builder tooMany = DataComponentMap.builder();
        for (int index = 0; index <= DataComponents.MAX_COMPONENTS_PER_STACK; index++) {
            DataComponentType<Integer> type = index == 0 ? TEST_RANK : DataComponents.register(
                    ResourceLocation.of("test", "limit_" + index),
                    Integer.class,
                    simpleIntCodec());
            tooMany.put(type, 1);
        }
        IllegalArgumentException countFailure = assertThrows(IllegalArgumentException.class, tooMany::build);
        assertTrue(countFailure.getMessage().contains("exceeds limit"));

        Map<ResourceLocation, Integer> tooManyEnchants = new LinkedHashMap<>();
        for (int index = 0; index <= DataComponents.MAX_ENCHANTMENTS; index++) {
            tooManyEnchants.put(ResourceLocation.of("test", "enchant_" + index), 1);
        }
        assertThrows(IllegalArgumentException.class,
                () -> DataComponents.ENCHANTMENTS.encode(tooManyEnchants));
        assertThrows(IllegalArgumentException.class,
                () -> DataComponents.ENCHANTMENTS.encode(Map.of(
                        ResourceLocation.of("test", "bad_level"), 256)));
        assertThrows(IllegalArgumentException.class,
                () -> DataComponents.SIGN_TEXT.encode(List.of("1", "2", "3", "4", "5")));
        assertThrows(IllegalArgumentException.class,
                () -> DataComponents.SIGN_TEXT.encode(List.of("x".repeat(DataComponents.MAX_SIGN_LINE_CHARS + 1))));
        assertThrows(IllegalArgumentException.class,
                () -> DataComponents.CONTAINER.encode(List.of(new DataComponents.ContainerSlot(
                        ResourceLocation.of("test", "item"), 0, DataComponentMap.empty()))));

        Map<String, DataComponentValue> largeMap = new LinkedHashMap<>();
        for (int index = 0; index < 9; index++) {
            largeMap.put("key_" + index, new DataComponentValue.StringValue("x".repeat(30_000)));
        }
        DataComponentMap tooLarge = DataComponentMap.builder()
                .put(DataComponents.CUSTOM_DATA, new DataComponentValue.MapValue(largeMap))
                .build();
        IllegalArgumentException encodedLimit = assertThrows(
                IllegalArgumentException.class, () -> DataComponentCodec.encode(tooLarge));
        assertTrue(encodedLimit.getMessage().contains("exceed limit"));

        DataComponentValue nested = new DataComponentValue.IntValue(1);
        for (int index = 0; index <= DataComponents.MAX_NESTING_DEPTH + 1; index++) {
            nested = new DataComponentValue.ListValue(List.of(nested));
        }
        DataComponentValue deepValue = nested;
        DataComponentMap tooDeep = DataComponentMap.empty().with(
                DataComponents.CUSTOM_DATA,
                new DataComponentValue.MapValue(Map.of("nested", deepValue)));
        IllegalArgumentException depthFailure = assertThrows(
                IllegalArgumentException.class, () -> DataComponentCodec.encode(tooDeep));
        assertTrue(depthFailure.getMessage().contains("nesting"));

        assertThrows(IllegalArgumentException.class,
                () -> DataComponents.register(TEST_RANK));
        assertThrows(IllegalArgumentException.class,
                () -> DataComponents.require(ResourceLocation.of("test", "does_not_exist")));
    }

    @Test
    void patchBuilderResolvesSameTypeConflictByLastOperation() {
        DataComponentPatch putWins = DataComponentPatch.builder()
                .remove(DataComponents.DAMAGE)
                .put(DataComponents.DAMAGE, 2)
                .build();
        assertEquals(2, putWins.get(DataComponents.DAMAGE).orElseThrow());
        assertFalse(putWins.isRemoved(DataComponents.DAMAGE));
        DataComponentPatch removeWins = DataComponentPatch.builder()
                .put(DataComponents.DAMAGE, 2)
                .remove(DataComponents.DAMAGE)
                .build();
        assertFalse(removeWins.get(DataComponents.DAMAGE).isPresent());
        assertTrue(removeWins.isRemoved(DataComponents.DAMAGE));
        assertEquals(DataComponentMap.empty(), removeWins.applyTo(
                DataComponentMap.empty().with(DataComponents.DAMAGE, 5)));
    }

    private static DataComponentType.Codec<Integer> simpleIntCodec() {
        return new DataComponentType.Codec<>() {
            @Override
            public DataComponentValue encode(Integer value) {
                if (value < 0 || value > 100) {
                    throw new IllegalArgumentException("Limit test value outside [0, 100]");
                }
                return new DataComponentValue.IntValue(value);
            }

            @Override
            public Integer decode(DataComponentValue value) {
                return ((DataComponentValue.IntValue) value).value();
            }
        };
    }

    private static byte[] payloadWithRawComponent(String typeId) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(1);
        bytes.write(11);
        writeInt(bytes, 1);
        writeString(bytes, typeId);
        bytes.write(2);
        writeInt(bytes, 1);
        return bytes.toByteArray();
    }

    private static byte[] payloadWithTwoRawComponents(String firstType, String secondType) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(1);
        bytes.write(11);
        writeInt(bytes, 2);
        writeString(bytes, firstType);
        bytes.write(2);
        writeInt(bytes, 1);
        writeString(bytes, secondType);
        bytes.write(2);
        writeInt(bytes, 2);
        return bytes.toByteArray();
    }

    private static void writeString(ByteArrayOutputStream bytes, String value) {
        byte[] encoded = value.getBytes(StandardCharsets.UTF_8);
        writeInt(bytes, encoded.length);
        bytes.writeBytes(encoded);
    }

    private static void writeInt(ByteArrayOutputStream bytes, int value) {
        bytes.write((value >>> 24) & 0xFF);
        bytes.write((value >>> 16) & 0xFF);
        bytes.write((value >>> 8) & 0xFF);
        bytes.write(value & 0xFF);
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] result = new byte[first.length + second.length];
        System.arraycopy(first, 0, result, 0, first.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }
}
