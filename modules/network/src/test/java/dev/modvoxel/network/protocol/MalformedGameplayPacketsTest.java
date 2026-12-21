package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.math.BlockPos;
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

class MalformedGameplayPacketsTest extends ProtocolCodecTestBase {
    @Test
    void malformedGameplayPacketsAreRejected() throws Exception {
        malformedInventoryAndBlockEditPacketsAreRejected();
        malformedPacketsAreRejected();
    }

    private void malformedInventoryAndBlockEditPacketsAreRejected() throws Exception {
        // Hello 中的内容指纹格式无效（大写/长度错误）。
        ProtocolException badFingerprint = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    writer.writeVarInt(PacketIds.HELLO);
                    writer.writeInt(Protocol.MAGIC);
                    writer.writeVarInt(Protocol.VERSION);
                    writer.writeString("alice", Protocol.MAX_USERNAME_WIRE_LENGTH);
                    writer.writeString("ABCDEF", 64);
                })));
        assertTrue(badFingerprint.getMessage().toLowerCase().contains("fingerprint"));

        // 槽位超出范围。
        ProtocolException badHeld = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    writer.writeVarInt(PacketIds.HELD_SLOT);
                    writer.writeVarInt(9);
                })));
        assertTrue(badHeld.getMessage().contains("heldSlot"));

        // 库存快照零槽位 / 太多槽位。
        ProtocolException emptySnapshot = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    writer.writeVarInt(PacketIds.INVENTORY_SNAPSHOT);
                    writer.writeLong(0L);
                    writer.writeVarInt(0);
                    writer.writeVarInt(0);
                })));
        assertTrue(emptySnapshot.getMessage().contains("slot count"));
        assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    writer.writeVarInt(PacketIds.INVENTORY_SNAPSHOT);
                    writer.writeLong(0L);
                    writer.writeVarInt(0);
                    writer.writeVarInt(Protocol.MAX_INVENTORY_SLOTS + 1);
                })));

        // 负面修正。
        ProtocolException negativeRevision = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    writer.writeVarInt(PacketIds.INVENTORY_UPDATE);
                    writer.writeLong(-1L);
                    writer.writeVarInt(0);
                    writer.writeSlot(WireSlot.EMPTY);
                })));
        assertTrue(negativeRevision.getMessage().contains("revision"));

        // 方块编辑请求中存在未知操作和无效热键槽位。
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.BLOCK_EDIT_REQUEST);
            writer.writeLong(1L);
            writer.writeByte(9);
        })));
        ProtocolException badHotbar = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    writer.writeVarInt(PacketIds.BLOCK_EDIT_REQUEST);
                    writer.writeLong(1L);
                    writer.writeByte(0);
                    writer.writeBlockPos(new BlockPos(0, 0, 0));
                    writer.writeVarInt(0);
                    writer.writeVarInt(9);
                })));
        assertTrue(badHotbar.getMessage().contains("hotbarSlot"));

        // 方块编辑结果后的尾随字节。
        ProtocolException trailing = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    writer.writeVarInt(PacketIds.BLOCK_EDIT_RESULT);
                    writer.writeLong(1L);
                    writer.writeBoolean(false);
                    writer.writeString("rejected", Protocol.MAX_EDIT_REASON_LENGTH);
                    writer.writeBoolean(false);
                    writer.writeByte(0x7F);
                })));
        assertTrue(trailing.getMessage().contains("trailing"));
    }

    private void malformedPacketsAreRejected() throws Exception {
        // 生存一致性和范围。
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.PLAYER_SURVIVAL_UPDATE);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeDouble(5.0);
            writer.writeVarInt(20);
            writer.writeFloat(5.0f);
            writer.writeFloat(0.0f);
            writer.writeVarInt(300);
            writer.writeBoolean(true); // 死亡且健康状况非零
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.PLAYER_SURVIVAL_UPDATE);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeDouble(20.0);
            writer.writeVarInt(21);
            writer.writeFloat(5.0f);
            writer.writeFloat(0.0f);
            writer.writeVarInt(300);
            writer.writeBoolean(false);
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.PLAYER_SURVIVAL_UPDATE);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeDouble(20.0);
            writer.writeVarInt(20);
            writer.writeFloat(5.0f);
            writer.writeFloat(-1.0f);
            writer.writeVarInt(300);
            writer.writeBoolean(false);
        })));

        // 装备请求无效槽位序数/库存槽位。
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.EQUIP_REQUEST);
            writer.writeByte(6);
            writer.writeVarInt(0);
        })));
        ProtocolException badInvSlot = assertThrows(ProtocolException.class,
                () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
                    writer.writeVarInt(PacketIds.EQUIP_REQUEST);
                    writer.writeByte(0);
                    writer.writeVarInt(36);
                })));
        assertTrue(badInvSlot.getMessage().contains("inventorySlot"));

        // 装备更新固定槽位计数和负修正。
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.EQUIPMENT_UPDATE);
            writer.writeLong(1L);
            writer.writeLong(-1L);
            for (int index = 0; index < Protocol.EQUIPMENT_SLOT_COUNT; index++) {
                writer.writeSlot(WireSlot.EMPTY);
            }
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.EQUIPMENT_UPDATE);
            writer.writeLong(1L);
            writer.writeLong(0L);
            for (int index = 0; index < Protocol.EQUIPMENT_SLOT_COUNT - 1; index++) {
                writer.writeSlot(WireSlot.EMPTY);
            }
        })));

        // 容器打开槽位计数和截断验证。
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_OPEN);
            writer.writeLong(1L);
            writer.writeResourceLocation(ResourceLocation.parse("modvoxel.base:chest"));
            writer.writeBlockPos(new BlockPos(0, 0, 0));
            writer.writeVarInt(0);
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_OPEN);
            writer.writeLong(1L);
            writer.writeResourceLocation(ResourceLocation.parse("modvoxel.base:chest"));
            writer.writeBlockPos(new BlockPos(0, 0, 0));
            writer.writeVarInt(Protocol.MAX_CONTAINER_SLOTS + 1);
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_SLOT_UPDATE);
            writer.writeLong(1L);
            writer.writeVarInt(Protocol.MAX_CONTAINER_SLOTS);
            writer.writeSlot(WireSlot.EMPTY);
            writer.writeLong(0L);
        })));

        // 容器点击：无效模式，按钮不匹配，槽位范围，容器 id 为负。
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_CLICK);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeVarInt(0);
            writer.writeByte(0);
            writer.writeByte(9);
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_CLICK);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeVarInt(0);
            writer.writeByte(0);
            writer.writeByte(ContainerClickMode.RIGHT_CLICK.wireId());
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_CLICK);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeVarInt(Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE);
            writer.writeByte(0);
            writer.writeByte(ContainerClickMode.CLICK.wireId());
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_CLOSE);
            writer.writeLong(-1L);
            writer.writeString("x", 16);
        })));
        // 新增容器动作：拖拽数量/重复槽位/按钮、丢弃槽位、选择资源位置与快捷栏范围。
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_DRAG);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeByte(0);
            writer.writeVarInt(0);
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_DRAG);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeByte(0);
            writer.writeVarInt(2);
            writer.writeVarInt(0);
            writer.writeVarInt(0);
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_DRAG);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeByte(2);
            writer.writeVarInt(1);
            writer.writeVarInt(0);
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_DROP);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeZigZagVarInt(-2);
            writer.writeBoolean(false);
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_SELECT);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeString("bad location", Protocol.MAX_RESOURCE_LOCATION_LENGTH);
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.CONTAINER_SWAP_HOTBAR);
            writer.writeLong(1L);
            writer.writeLong(0L);
            writer.writeVarInt(0);
            writer.writeVarInt(Protocol.HOTBAR_SIZE);
        })));

        // 实体数据包：无效标志，运行状况 > maxHealth，物品计数，负 id。
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.ENTITY_SPAWN);
            writer.writeVarInt(0);
            writer.writeResourceLocation(ResourceLocation.parse("modvoxel.base:item"));
            for (int index = 0; index < 3; index++) {
                writer.writeDouble(0.0);
            }
            writer.writeFloat(0.0f);
            writer.writeFloat(0.0f);
            for (int index = 0; index < 3; index++) {
                writer.writeDouble(0.0);
            }
            writer.writeDouble(25.0);
            writer.writeDouble(20.0);
            writer.writeByte(0);
            writer.writeSlot(WireSlot.EMPTY);
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.ENTITY_REMOVE);
            writer.writeVarInt(-1);
            writer.writeString("x", 16);
        })));
        assertThrows(ProtocolException.class, () -> PacketCodec.decodeFrame(frameWithBody(writer -> {
            writer.writeVarInt(PacketIds.ENTITY_UPDATE);
            writer.writeVarInt(1);
            for (int index = 0; index < 3; index++) {
                writer.writeDouble(0.0);
            }
            writer.writeFloat(0.0f);
            writer.writeFloat(0.0f);
            for (int index = 0; index < 3; index++) {
                writer.writeDouble(0.0);
            }
            writer.writeDouble(1.0);
            writer.writeByte(0);
            writer.writeVarInt(Protocol.MAX_ENTITY_ITEM_COUNT + 1);
        })));
    }


}
