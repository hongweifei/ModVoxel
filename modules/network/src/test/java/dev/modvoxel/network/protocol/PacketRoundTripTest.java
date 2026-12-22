package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.version.RuntimeVersion;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PacketRoundTripTest extends ProtocolCodecTestBase {
    @Test
    void packetCatalogAndConstructorsRoundTripAndValidateBounds() throws Exception {
        everyPacketRoundTripsThroughFrames();
        packetConstructorsValidateBounds();
    }

    private void everyPacketRoundTripsThroughFrames() throws Exception {
        List<Packet> packets = List.of(
                new Packet.StatusRequest(),
                new Packet.StatusResponse(Protocol.VERSION, RuntimeVersion.text(), "Test server", 3, 16),
                new Packet.Hello(Protocol.VERSION, "alice", FINGERPRINT),
                new Packet.LoginAccepted(42L, 987654321L, ResourceLocation.parse("modvoxel.base:starter"), 8.5, 70.0, 8.5),
                new Packet.LoginRejected("Server is full"),
                new Packet.KeepaliveRequest(0x1122334455667788L),
                new Packet.KeepaliveResponse(-1L),
                new Packet.Disconnect("bye"),
                new Packet.ChunkRequest(-3, 5),
                new Packet.BlockChange(-1, 64, 100, new WireBlockState(TORCH, 1)),
                new Packet.PlayerJoin(7L, "bob", 1.5, 64.0, -2.5, 90.0f, -30.0f),
                new Packet.PlayerLeave(7L),
                new Packet.PlayerMove(7L, 10.0, 65.0, -3.0, 180.0f, 0.0f),
                new Packet.ClientMove(10.0, 65.0, -3.0, 180.0f, 12.5f, false, false),
                new Packet.ClientMove(10.0, 65.0, -3.0, 180.0f, 12.5f, true, false),
                new Packet.ClientMove(10.0, 65.0, -3.0, 180.0f, 12.5f, false, true),
                new Packet.UseItemRequest(17L, UseItemAction.START, 2),
                new Packet.UseItemRequest(17L, UseItemAction.STOP, 2),
                new Packet.UseItemResult(7L, 17L, 2, UseItemStatus.STARTED, 0, 32, ""),
                new Packet.UseItemResult(7L, 17L, 2, UseItemStatus.CONSUMED, 32, 32, ""),
                new Packet.UseBlockRequest(21L, new BlockPos(1, 64, 2)),
                new Packet.UseBlockResult(21L, true, ""),
                new Packet.RespawnPointUpdate(7L, 2L, true,
                        ResourceLocation.parse("modvoxel.base:starter"), 8.5, 65.5625, 8.5),
                new Packet.RespawnPointUpdate(7L, 3L, false, null, 0.0, 0.0, 0.0),
                new Packet.ChatMessage("bob", "hello world"),
                new Packet.ChatSend("hello world"),
                new Packet.InventorySnapshot(0L, 0, List.of(WireSlot.EMPTY, WireSlot.of(STICK, 12, 4))),
                new Packet.HeldSlot(3),
                new Packet.HeldSlotUpdate(7L, 5L, 3),
                new Packet.BlockEditRequest(99L, BlockEditAction.BREAK, new BlockPos(1, 64, -3), 0, 0, null),
                new Packet.BlockEditRequest(100L, BlockEditAction.PLACE, new BlockPos(2, 65, -3), 5, 8,
                        new WireBlockState(AIR, 0)),
                new Packet.BlockEditResult(99L, true, "", null),
                new Packet.BlockEditResult(100L, false, "Target is out of reach", new WireBlockState(STONE, 0)),
                new Packet.InventoryUpdate(6L, 2, WireSlot.of(STICK, 1, 0)),
                new Packet.PlayerSurvivalUpdate(7L, 2L, 13.5, 15, 7.5f, 2.25f, 240, false),
                new Packet.PlayerSurvivalUpdate(7L, 3L, 0.0, 0, 0.0f, 0.0f, 0, true),
                new Packet.RespawnRequest(),
                new Packet.EquipRequest(EquipmentSlot.CHEST, 5),
                new Packet.EquipmentUpdate(7L, 4L, List.of(
                        WireSlot.EMPTY, WireSlot.of(STONE, 1, 0), WireSlot.EMPTY, WireSlot.EMPTY,
                        WireSlot.of(STICK, 3, 1), WireSlot.EMPTY)),
                new Packet.ContainerOpenRequest(new BlockPos(1, 64, 2)),
                new Packet.ContainerOpen(11L, ResourceLocation.parse("modvoxel.base:chest"),
                        new BlockPos(1, 64, 2), 2, 5L,
                        List.of(WireSlot.EMPTY, WireSlot.of(STICK, 4, 0)), WireSlot.of(STICK, 1, 0)),
                new Packet.ContainerOpenRejected(new BlockPos(1, 64, 2), "Container is out of reach"),
                new Packet.ContainerSlotUpdate(11L, 1, WireSlot.of(STICK, 2, 0), 6L),
                new Packet.ContainerCursorUpdate(11L, WireSlot.EMPTY),
                new Packet.ContainerClick(11L, 6L, 27, 0, ContainerClickMode.CLICK),
                new Packet.ContainerClick(11L, 6L, 0, 1, ContainerClickMode.RIGHT_CLICK),
                new Packet.ContainerClick(11L, 6L, 2, 0, ContainerClickMode.SHIFT_CLICK),
                new Packet.ContainerReject(11L, 6L, 99, "Slot index out of range"),
                new Packet.ContainerClose(11L, "closed"),
                new Packet.ContainerDrag(11L, 6L, 0, List.of(0, 1, 27, 28)),
                new Packet.ContainerDrag(11L, 6L, 1, List.of(2)),
                new Packet.ContainerDrop(11L, 6L, -1, true),
                new Packet.ContainerDrop(11L, 6L, 3, false),
                new Packet.ContainerSelect(11L, 6L, ResourceLocation.parse("modvoxel.stone:stone_slab")),
                new Packet.ContainerSwapHotbar(11L, 6L, 0, 8),
                new Packet.EntitySpawn(5, ResourceLocation.parse("modvoxel.base:item"),
                        1.5, 64.0, -2.5, 15.0f, -5.0f, 0.1, -0.2, 0.3, 20.0, 20.0, 5,
                        WireSlot.of(STICK, 2, 0)),
                new Packet.EntityUpdate(5, 1.6, 63.9, -2.4, 20.0f, -10.0f, 0.2, -0.3, 0.4,
                        19.5, 1, 2),
                new Packet.EntityRemove(5, "removed"));
        for (Packet packet : packets) {
            byte[] frame = PacketCodec.encodeFrame(packet);
            assertEquals(packet, PacketCodec.decodeFrame(frame), "packet " + packet);
        }

        Packet.ChunkData chunk = new Packet.ChunkData(-2, 3, -64, List.of(
                new Packet.ChunkData.SectionData(List.of(new WireBlockState(AIR, 0)), 1, new long[Packet.ChunkData.SectionData.wordCount(1)]),
                new Packet.ChunkData.SectionData(
                        List.of(new WireBlockState(STONE, 0), new WireBlockState(TORCH, 1)),
                        2,
                        new long[Packet.ChunkData.SectionData.wordCount(2)])));
        byte[] frame = PacketCodec.encodeFrame(chunk);
        Packet decodedPacket = PacketCodec.decodeFrame(frame);
        Packet.ChunkData decoded = assertInstanceOf(Packet.ChunkData.class, decodedPacket);
        assertEquals(chunk.chunkX(), decoded.chunkX());
        assertEquals(chunk.chunkZ(), decoded.chunkZ());
        assertEquals(chunk.minY(), decoded.minY());
        assertEquals(chunk.sections().size(), decoded.sections().size());
        for (int index = 0; index < chunk.sections().size(); index++) {
            Packet.ChunkData.SectionData expected = chunk.sections().get(index);
            Packet.ChunkData.SectionData actual = decoded.sections().get(index);
            assertEquals(expected.palette(), actual.palette());
            assertEquals(expected.bitsPerEntry(), actual.bitsPerEntry());
            assertArrayEquals(expected.words(), actual.words());
        }
        assertArrayEquals(frame, PacketCodec.encodeFrame(decoded));
    }


    private void packetConstructorsValidateBounds() {
        assertThrows(NullPointerException.class, () -> new Packet.Hello(1, null, FINGERPRINT));
        assertThrows(IllegalArgumentException.class, () -> new Packet.Hello(1, "alice", "abc"));
        assertThrows(IllegalArgumentException.class, () -> new Packet.Hello(1, "alice", FINGERPRINT.toUpperCase(java.util.Locale.ROOT)));
        assertThrows(IllegalArgumentException.class, () -> new Packet.HeldSlot(9));
        assertThrows(IllegalArgumentException.class, () -> new Packet.HeldSlotUpdate(1L, -1L, 0));
        assertThrows(IllegalArgumentException.class, () -> new Packet.InventorySnapshot(-1L, 0, List.of(WireSlot.EMPTY)));
        assertThrows(IllegalArgumentException.class, () -> new Packet.InventorySnapshot(0L, 9, List.of(WireSlot.EMPTY)));
        assertThrows(IllegalArgumentException.class, () -> new Packet.InventorySnapshot(0L, 0, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Packet.InventoryUpdate(0L, 128, WireSlot.EMPTY));
        assertThrows(IllegalArgumentException.class, () -> new Packet.BlockEditRequest(1L, BlockEditAction.BREAK,
                new BlockPos(0, 0, 0), 6, 0, null));
        assertThrows(IllegalArgumentException.class, () -> new Packet.BlockEditRequest(1L, BlockEditAction.PLACE,
                new BlockPos(0, 0, 0), 0, 9, null));
        assertThrows(IllegalArgumentException.class, () -> new Packet.BlockEditResult(1L, false,
                "x".repeat(Protocol.MAX_EDIT_REASON_LENGTH + 1), null));
        assertThrows(IllegalArgumentException.class, () -> new Packet.PlayerSurvivalUpdate(
                1L, 0L, 20.0, 20, 5.0f, 0.0f, 300, true));
        assertThrows(IllegalArgumentException.class, () -> new Packet.EquipRequest(EquipmentSlot.CHEST, 36));
        assertThrows(IllegalArgumentException.class, () -> new Packet.EquipmentUpdate(1L, 0L,
                List.of(WireSlot.EMPTY)));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ContainerOpen(0L,
                ResourceLocation.parse("modvoxel.base:chest"), new BlockPos(0, 0, 0), 1, 0L,
                List.of(WireSlot.EMPTY), WireSlot.EMPTY));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ContainerOpen(1L,
                ResourceLocation.parse("modvoxel.base:chest"), new BlockPos(0, 0, 0), 2, 0L,
                List.of(WireSlot.EMPTY), WireSlot.EMPTY));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ContainerClick(
                1L, 0L, 0, 0, ContainerClickMode.RIGHT_CLICK));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ContainerDrag(
                1L, 0L, 2, List.of(0)));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ContainerDrag(
                1L, 0L, 0, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ContainerDrag(
                1L, 0L, 0, List.of(0, 0)));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ContainerDrag(
                1L, 0L, 0, List.of(Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE)));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ContainerDrop(
                1L, 0L, -2, false));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ContainerSwapHotbar(
                1L, 0L, 0, Protocol.HOTBAR_SIZE));
        assertThrows(IllegalArgumentException.class, () -> new Packet.EntityRemove(-1, "x"));
        assertThrows(IllegalArgumentException.class, () -> new Packet.EntityUpdate(0, 0, 0, 0, 0, 0,
                0, 0, 0, 1.0, 256, 0));
        assertThrows(IllegalArgumentException.class, () -> new Packet.StatusResponse(1, "v", "m", -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ChunkRequest(Protocol.MAX_CHUNK_COORDINATE + 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ChunkData(0, 0, 0, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ChunkData.SectionData(
                List.of(new WireBlockState(AIR, 0)), 13, new long[0]));
        assertThrows(IllegalArgumentException.class, () -> new Packet.ChatSend("x".repeat(Protocol.MAX_CHAT_LENGTH + 1)));
        assertThrows(IllegalArgumentException.class, () -> new WireBlockState(AIR, -1));
        assertThrows(IllegalArgumentException.class, () -> new WireSlot(STICK, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new WireSlot(null, 1, 0));
    }


}
