package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.DataComponentMap;
import dev.modvoxel.api.content.DataComponentType;
import dev.modvoxel.api.content.DataComponentValue;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrimitiveCodecTest extends ProtocolCodecTestBase {
    @Test
    void primitiveCodecRoundTripsAndRejectsInvalidValues() throws Exception {
        varIntAndVarLongRoundTripAndRejectOverflow();
        stringsValidateLengthBytesAndUtf8();
        numericPositionAndIdentityPrimitivesRoundTrip();
        finiteWritersAndReadersRejectNonFiniteValues();
    }

    private void varIntAndVarLongRoundTripAndRejectOverflow() throws Exception {
        int[] ints = {0, 1, 2, 127, 128, 255, 16383, 16384, Integer.MAX_VALUE, -1, Integer.MIN_VALUE, 123456789, -123456789};
        PacketWriter writer = new PacketWriter();
        for (int value : ints) {
            writer.writeVarInt(value);
        }
        PacketReader reader = new PacketReader(writer.toByteArray());
        for (int value : ints) {
            assertEquals(value, reader.readVarInt());
        }
        reader.requireFullyConsumed();

        long[] longs = {0L, 1L, 127L, 128L, 16383L, 16384L, Long.MAX_VALUE, Long.MIN_VALUE, -1L, 0x0123456789ABCDEFL};
        PacketWriter longWriter = new PacketWriter();
        for (long value : longs) {
            longWriter.writeVarLong(value);
        }
        PacketReader longReader = new PacketReader(longWriter.toByteArray());
        for (long value : longs) {
            assertEquals(value, longReader.readVarLong());
        }
        longReader.requireFullyConsumed();

        ProtocolException overflowInt = assertThrows(ProtocolException.class,
                () -> new PacketReader(new byte[] {(byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x10})
                        .readVarInt());
        assertTrue(overflowInt.getMessage().contains("overflows") || overflowInt.getMessage().contains("exceeds"));
        ProtocolException overflowLong = assertThrows(ProtocolException.class,
                () -> new PacketReader(new byte[] {
                        (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80,
                        (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x02})
                        .readVarLong());
        assertTrue(overflowLong.getMessage().contains("overflows"));
        assertThrows(ProtocolException.class, () -> new PacketReader(new byte[0]).readVarInt());
    }

    private void stringsValidateLengthBytesAndUtf8() throws Exception {
        PacketWriter writer = new PacketWriter();
        writer.writeString("", 16);
        writer.writeString("hello", 5);
        writer.writeString("héllo 世界", 16);
        PacketReader reader = new PacketReader(writer.toByteArray());
        assertEquals("", reader.readString(16));
        assertEquals("hello", reader.readString(5));
        assertEquals("héllo 世界", reader.readString(16));
        reader.requireFullyConsumed();

        assertThrows(ProtocolException.class, () -> new PacketWriter().writeString("abcdef", 5));
        assertThrows(ProtocolException.class, () -> new PacketWriter().writeString(null, 5));
        assertThrows(ProtocolException.class, () -> new PacketWriter().writeString("a", -1));

        // 无效 UTF-8 字节（0xC3 没有连续字节）。
        PacketWriter invalid = new PacketWriter();
        invalid.writeVarInt(2);
        invalid.writeByte(0xC3);
        invalid.writeByte(0x28);
        ProtocolException utf8 = assertThrows(ProtocolException.class,
                () -> new PacketReader(invalid.toByteArray()).readString(8));
        assertTrue(utf8.getMessage().contains("UTF-8"));

        // 声明的字节长度超出剩余有效负载。
        PacketWriter truncated = new PacketWriter();
        truncated.writeVarInt(10);
        truncated.writeBytes(new byte[] {1, 2});
        assertThrows(ProtocolException.class, () -> new PacketReader(truncated.toByteArray()).readString(16));
        // 超过限制的解码字符数将被拒绝。
        PacketWriter overChars = new PacketWriter();
        overChars.writeString("abcdef", 16);
        assertThrows(ProtocolException.class,
                () -> new PacketReader(overChars.toByteArray()).readString(5));
    }

    private void numericPositionAndIdentityPrimitivesRoundTrip() throws Exception {
        UUID uuid = UUID.fromString("12345678-9abc-def0-1234-56789abcdef0");
        ResourceLocation location = ResourceLocation.parse("modvoxel.wood:oak_log");
        BlockPos[] positions = {
                new BlockPos(0, 0, 0),
                new BlockPos(-1, 63, -64),
                new BlockPos(Integer.MIN_VALUE, Integer.MAX_VALUE, -123456789)
        };
        WireBlockState state = new WireBlockState(location, 2);
        WireSlot slot = new WireSlot(STICK, 12, 4);
        PacketWriter writer = new PacketWriter();
        writer.writeBoolean(true);
        writer.writeBoolean(false);
        writer.writeByte(0xFE);
        writer.writeInt(Integer.MIN_VALUE);
        writer.writeLong(0xFEDCBA9876543210L);
        writer.writeFloat(-12.5f);
        writer.writeDouble(Math.PI);
        writer.writeUUID(uuid);
        writer.writeResourceLocation(location);
        writer.writeVec3(1.5, -64.25, 3.75e6);
        writer.writeBlockState(state);
        writer.writeSlot(WireSlot.EMPTY);
        writer.writeSlot(slot);
        for (BlockPos position : positions) {
            writer.writeBlockPos(position);
        }
        writer.writeFiniteDouble(0.0, "zero");
        writer.writeFiniteFloat(1.25f, "f");

        PacketReader reader = new PacketReader(writer.toByteArray());
        assertTrue(reader.readBoolean());
        assertFalse(reader.readBoolean());
        assertThrows(ProtocolException.class, () -> {
            PacketReader bad = new PacketReader(new byte[] {2});
            bad.readBoolean();
        });
        assertEquals(0xFE, reader.readUnsignedByte());
        assertEquals(Integer.MIN_VALUE, reader.readInt());
        assertEquals(0xFEDCBA9876543210L, reader.readLong());
        assertEquals(-12.5f, reader.readFloat());
        assertEquals(Math.PI, reader.readDouble());
        assertEquals(uuid, reader.readUUID());
        assertEquals(location, reader.readResourceLocation());
        assertEquals(1.5, reader.readFiniteDouble("x"));
        assertEquals(-64.25, reader.readFiniteDouble("y"));
        assertEquals(3.75e6, reader.readFiniteDouble("z"));
        assertEquals(state, reader.readBlockState());
        assertEquals(WireSlot.EMPTY, reader.readSlot());
        assertEquals(slot, reader.readSlot());
        for (BlockPos position : positions) {
            assertEquals(position, reader.readBlockPos());
        }
        assertEquals(0.0, reader.readFiniteDouble("zero"));
        assertEquals(1.25f, reader.readFiniteFloat("f"));
        reader.requireFullyConsumed();

        // 线路上的资源位置无效和负面变体。
        assertThrows(ProtocolException.class, () -> new PacketReader(encodedString("Not A Location")).readResourceLocation());
        PacketWriter negativeVariant = new PacketWriter();
        negativeVariant.writeResourceLocation(location);
        negativeVariant.writeVarInt(-1);
        assertThrows(ProtocolException.class, () -> new PacketReader(negativeVariant.toByteArray()).readBlockState());
        PacketWriter emptyPresentSlot = new PacketWriter();
        emptyPresentSlot.writeBoolean(true);
        emptyPresentSlot.writeResourceLocation(location);
        emptyPresentSlot.writeVarInt(0);
        emptyPresentSlot.writeVarInt(0);
        assertThrows(ProtocolException.class, () -> new PacketReader(emptyPresentSlot.toByteArray()).readSlot());
    }


    @Test
    void slotWireComponentsRoundTripAndRejectMalformedPayloads() throws Exception {
        DataComponentMap components = DataComponentMap.builder()
                .put(DataComponents.CUSTOM_NAME, "Frost Stick")
                .put(DataComponents.ENCHANTMENTS, Map.of(ResourceLocation.parse("test:sharpness"), 2))
                .put(DataComponents.CUSTOM_DATA, new DataComponentValue.MapValue(Map.of(
                        "uses", new DataComponentValue.IntValue(7))))
                .build();
        WireSlot rich = WireSlot.of(STICK, 3, components);
        PacketWriter writer = new PacketWriter();
        writer.writeSlot(WireSlot.EMPTY);
        writer.writeSlot(rich);
        PacketReader reader = new PacketReader(writer.toByteArray());
        assertEquals(WireSlot.EMPTY, reader.readSlot());
        WireSlot decoded = reader.readSlot();
        assertEquals(STICK, decoded.item());
        assertEquals(3, decoded.count());
        assertEquals(components, decoded.components());
        assertEquals("Frost Stick", decoded.components().get(DataComponents.CUSTOM_NAME).orElseThrow());
        reader.requireFullyConsumed();

        PacketWriter badVersion = new PacketWriter();
        badVersion.writeBoolean(true);
        badVersion.writeResourceLocation(STICK);
        badVersion.writeVarInt(1);
        badVersion.writeVarInt(1);
        badVersion.writeByte(2);
        ProtocolException versionFailure = assertThrows(ProtocolException.class,
                () -> new PacketReader(badVersion.toByteArray()).readSlot());
        assertTrue(versionFailure.getMessage().contains("Invalid slot components"));

        PacketWriter oversized = new PacketWriter();
        oversized.writeBoolean(true);
        oversized.writeResourceLocation(STICK);
        oversized.writeVarInt(1);
        oversized.writeVarInt(Protocol.MAX_SLOT_COMPONENT_BYTES + 1);
        ProtocolException sizeFailure = assertThrows(ProtocolException.class,
                () -> new PacketReader(oversized.toByteArray()).readSlot());
        assertTrue(sizeFailure.getMessage().contains("component payload length"));

        PacketWriter truncated = new PacketWriter();
        truncated.writeBoolean(true);
        truncated.writeResourceLocation(STICK);
        truncated.writeVarInt(1);
        truncated.writeVarInt(10);
        assertThrows(ProtocolException.class, () -> new PacketReader(truncated.toByteArray()).readSlot());

        DataComponentType<Integer> unregistered = new DataComponentType<>(
                ResourceLocation.parse("test:unregistered"),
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
        WireSlot unregisteredSlot = WireSlot.of(STICK, 1, DataComponentMap.empty().with(unregistered, 1));
        ProtocolException encodeFailure = assertThrows(ProtocolException.class,
                () -> new PacketWriter().writeSlot(unregisteredSlot));
        assertTrue(encodeFailure.getMessage().contains("Invalid slot components"));
    }

    private void finiteWritersAndReadersRejectNonFiniteValues() throws Exception {
        assertThrows(ProtocolException.class, () -> new PacketWriter().writeFiniteDouble(Double.NaN, "x"));
        assertThrows(ProtocolException.class, () -> new PacketWriter().writeFiniteFloat(Float.POSITIVE_INFINITY, "y"));
        assertThrows(ProtocolException.class, () -> new PacketWriter().writeVec3(0, Double.NEGATIVE_INFINITY, 0));
        PacketWriter raw = new PacketWriter();
        raw.writeDouble(Double.NaN);
        assertThrows(ProtocolException.class, () -> new PacketReader(raw.toByteArray()).readFiniteDouble("x"));
        PacketWriter rawFloat = new PacketWriter();
        rawFloat.writeFloat(Float.POSITIVE_INFINITY);
        assertThrows(ProtocolException.class, () -> new PacketReader(rawFloat.toByteArray()).readFiniteFloat("x"));
        // 原始 writeDouble/readDouble 仍然往返任意位模式。
        assertEquals(Double.NaN, new PacketReader(raw.toByteArray()).readDouble());
        assertThrows(IllegalArgumentException.class,
                () -> new Packet.ClientMove(Double.NaN, 0, 0, 0, 0, false, false));
    }

    // ---------------------------------------------------------------- 数据包和取景


}
