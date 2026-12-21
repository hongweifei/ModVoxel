package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * 用于容器打开/关闭、槽位/光标更新、点击请求和拒绝的有效负载编解码器。
 */
final class ContainerPayloadCodec implements PayloadCodec {

    static final ContainerPayloadCodec INSTANCE = new ContainerPayloadCodec();

    private ContainerPayloadCodec() {
    }

    @Override
    public boolean handles(int id) {
        return switch (id) {
            case PacketIds.CONTAINER_OPEN_REQUEST,
                    PacketIds.CONTAINER_OPEN,
                    PacketIds.CONTAINER_OPEN_REJECTED,
                    PacketIds.CONTAINER_SLOT_UPDATE,
                    PacketIds.CONTAINER_CURSOR_UPDATE,
                    PacketIds.CONTAINER_CLICK,
                    PacketIds.CONTAINER_REJECT,
                    PacketIds.CONTAINER_CLOSE,
                    PacketIds.CONTAINER_DRAG,
                    PacketIds.CONTAINER_DROP,
                    PacketIds.CONTAINER_SELECT,
                    PacketIds.CONTAINER_SWAP_HOTBAR,
                    PacketIds.CONTAINER_ENCHANT,
                    PacketIds.CONTAINER_ENCHANT_OFFERS -> true;
            default -> false;
        };
    }

    @Override
    public void write(PacketWriter writer, Packet packet) throws ProtocolException {
        switch (packet) {
            case Packet.ContainerOpenRequest request -> writer.writeBlockPos(request.position());
            case Packet.ContainerOpen open -> {
                writer.writeLong(open.containerId());
                writer.writeResourceLocation(open.blockEntityType());
                writer.writeBlockPos(open.position());
                writer.writeVarInt(open.slotCount());
                writer.writeLong(open.revision());
                for (WireSlot slot : open.slots()) {
                    writer.writeSlot(slot);
                }
                writer.writeSlot(open.cursor());
            }
            case Packet.ContainerOpenRejected rejected -> {
                writer.writeBlockPos(rejected.position());
                writer.writeString(rejected.reason(), Protocol.MAX_EDIT_REASON_LENGTH);
            }
            case Packet.ContainerSlotUpdate update -> {
                writer.writeLong(update.containerId());
                writer.writeVarInt(update.slotIndex());
                writer.writeSlot(update.slot());
                writer.writeLong(update.revision());
            }
            case Packet.ContainerCursorUpdate update -> {
                writer.writeLong(update.containerId());
                writer.writeSlot(update.cursor());
            }
            case Packet.ContainerClick click -> {
                writer.writeLong(click.containerId());
                writer.writeLong(click.revision());
                writer.writeVarInt(click.slotIndex());
                writer.writeByte(click.button());
                writer.writeByte(click.mode().wireId());
            }
            case Packet.ContainerReject reject -> {
                writer.writeLong(reject.containerId());
                writer.writeLong(reject.revision());
                writer.writeVarInt(reject.slotIndex());
                writer.writeString(reject.reason(), Protocol.MAX_EDIT_REASON_LENGTH);
            }
            case Packet.ContainerClose close -> {
                writer.writeLong(close.containerId());
                writer.writeString(close.reason(), Protocol.MAX_EDIT_REASON_LENGTH);
            }
            case Packet.ContainerDrag drag -> {
                writer.writeLong(drag.containerId());
                writer.writeLong(drag.revision());
                writer.writeByte(drag.button());
                writer.writeVarInt(drag.slots().size());
                for (int slot : drag.slots()) {
                    writer.writeVarInt(slot);
                }
            }
            case Packet.ContainerDrop drop -> {
                writer.writeLong(drop.containerId());
                writer.writeLong(drop.revision());
                writer.writeZigZagVarInt(drop.slotIndex());
                writer.writeBoolean(drop.all());
            }
            case Packet.ContainerSelect select -> {
                writer.writeLong(select.containerId());
                writer.writeLong(select.revision());
                writer.writeResourceLocation(select.resultItem());
            }
            case Packet.ContainerSwapHotbar swap -> {
                writer.writeLong(swap.containerId());
                writer.writeLong(swap.revision());
                writer.writeVarInt(swap.slotIndex());
                writer.writeVarInt(swap.hotbarSlot());
            }
            case Packet.ContainerEnchant enchant -> {
                writer.writeLong(enchant.containerId());
                writer.writeLong(enchant.revision());
                writer.writeVarInt(enchant.offerIndex());
            }
            case Packet.ContainerEnchantOffers offers -> {
                writer.writeLong(offers.containerId());
                writer.writeLong(offers.revision());
                writer.writeVarInt(offers.offers().size());
                for (Packet.ContainerEnchantOffers.OfferEntry offer : offers.offers()) {
                    writer.writeResourceLocation(offer.enchantment());
                    writer.writeVarInt(offer.level());
                    writer.writeVarInt(offer.cost());
                }
                writer.writeZigZagVarInt(offers.selectedIndex());
            }
            default -> throw new IllegalArgumentException(
                    "Packet " + packet.getClass().getSimpleName() + " is not a container packet");
        }
    }

    @Override
    public Packet read(PacketReader reader, int id) throws ProtocolException {
        return switch (id) {
            case PacketIds.CONTAINER_OPEN_REQUEST ->
                    new Packet.ContainerOpenRequest(reader.readBlockPos());
            case PacketIds.CONTAINER_OPEN -> readContainerOpen(reader);
            case PacketIds.CONTAINER_OPEN_REJECTED -> new Packet.ContainerOpenRejected(
                    reader.readBlockPos(),
                    reader.readString(Protocol.MAX_EDIT_REASON_LENGTH));
            case PacketIds.CONTAINER_SLOT_UPDATE -> readSlotUpdate(reader);
            case PacketIds.CONTAINER_CURSOR_UPDATE -> new Packet.ContainerCursorUpdate(
                    PayloadValidation.readContainerId(reader), reader.readSlot());
            case PacketIds.CONTAINER_CLICK -> readClick(reader);
            case PacketIds.CONTAINER_REJECT -> readReject(reader);
            case PacketIds.CONTAINER_CLOSE -> new Packet.ContainerClose(
                    PayloadValidation.readNonNegativeLong(reader, "containerId"),
                    reader.readString(Protocol.MAX_EDIT_REASON_LENGTH));
            case PacketIds.CONTAINER_DRAG -> readDrag(reader);
            case PacketIds.CONTAINER_DROP -> readDrop(reader);
            case PacketIds.CONTAINER_SELECT -> new Packet.ContainerSelect(
                    PayloadValidation.readContainerId(reader),
                    PayloadValidation.readRevision(reader),
                    reader.readResourceLocation());
            case PacketIds.CONTAINER_SWAP_HOTBAR -> readSwapHotbar(reader);
            case PacketIds.CONTAINER_ENCHANT -> new Packet.ContainerEnchant(
                    PayloadValidation.readContainerId(reader),
                    PayloadValidation.readRevision(reader),
                    readEnchantOfferIndex(reader));
            case PacketIds.CONTAINER_ENCHANT_OFFERS -> readEnchantOffers(reader);
            default -> throw new ProtocolException(
                    "Codec mismatch for container packet id 0x" + Integer.toHexString(id));
        };
    }

    private static Packet.ContainerOpen readContainerOpen(PacketReader reader)
            throws ProtocolException {
        long containerId = PayloadValidation.readContainerId(reader);
        ResourceLocation type = reader.readResourceLocation();
        BlockPos position = reader.readBlockPos();
        int slotCount = reader.readVarInt();
        if (slotCount < 1 || slotCount > Protocol.MAX_CONTAINER_SLOTS) {
            throw new ProtocolException(
                    "Container slotCount " + slotCount + " outside [1, "
                            + Protocol.MAX_CONTAINER_SLOTS + "]");
        }
        long revision = PayloadValidation.readRevision(reader);
        List<WireSlot> slots = new ArrayList<>(slotCount);
        for (int index = 0; index < slotCount; index++) {
            slots.add(reader.readSlot());
        }
        WireSlot cursor = reader.readSlot();
        return new Packet.ContainerOpen(containerId, type, position, slotCount, revision, slots, cursor);
    }

    private static Packet.ContainerSlotUpdate readSlotUpdate(PacketReader reader)
            throws ProtocolException {
        long containerId = PayloadValidation.readContainerId(reader);
        int slotIndex = reader.readVarInt();
        if (slotIndex < 0 || slotIndex >= Protocol.MAX_CONTAINER_SLOTS) {
            throw new ProtocolException(
                    "Container slotIndex " + slotIndex + " outside [0, "
                            + (Protocol.MAX_CONTAINER_SLOTS - 1) + "]");
        }
        WireSlot slot = reader.readSlot();
        long revision = PayloadValidation.readRevision(reader);
        return new Packet.ContainerSlotUpdate(containerId, slotIndex, slot, revision);
    }

    private static Packet.ContainerClick readClick(PacketReader reader) throws ProtocolException {
        long containerId = PayloadValidation.readContainerId(reader);
        long revision = PayloadValidation.readRevision(reader);
        int slotIndex = PayloadValidation.readContainerSlotIndex(reader, "Container click slotIndex");
        int button = reader.readUnsignedByte();
        if (button < 0 || button > 1) {
            throw new ProtocolException("Container click button " + button + " outside [0, 1]");
        }
        ContainerClickMode mode = ContainerClickMode.fromWire(reader.readUnsignedByte());
        if (button != mode.requiredButton()) {
            throw new ProtocolException(
                    "Container click button " + button + " is invalid for mode " + mode);
        }
        return new Packet.ContainerClick(containerId, revision, slotIndex, button, mode);
    }

    private static Packet.ContainerDrag readDrag(PacketReader reader) throws ProtocolException {
        long containerId = PayloadValidation.readContainerId(reader);
        long revision = PayloadValidation.readRevision(reader);
        int button = reader.readUnsignedByte();
        if (button > 1) {
            throw new ProtocolException("Container drag button " + button + " outside [0, 1]");
        }
        int count = reader.readVarInt();
        if (count < 1 || count > Protocol.MAX_CONTAINER_DRAG_SLOTS) {
            throw new ProtocolException(
                    "Container drag slot count " + count + " outside [1, "
                            + Protocol.MAX_CONTAINER_DRAG_SLOTS + "]");
        }
        List<Integer> slots = new ArrayList<>(count);
        java.util.HashSet<Integer> seen = new java.util.HashSet<>();
        for (int index = 0; index < count; index++) {
            int slot = PayloadValidation.readContainerSlotIndex(reader, "Container drag slot");
            if (!seen.add(slot)) {
                throw new ProtocolException("Duplicate container drag slot " + slot);
            }
            slots.add(slot);
        }
        return new Packet.ContainerDrag(containerId, revision, button, slots);
    }

    private static Packet.ContainerDrop readDrop(PacketReader reader) throws ProtocolException {
        long containerId = PayloadValidation.readContainerId(reader);
        long revision = PayloadValidation.readRevision(reader);
        int slotIndex = reader.readZigZagVarInt();
        if (slotIndex < -1 || slotIndex >= Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE) {
            throw new ProtocolException(
                    "Container drop slotIndex " + slotIndex + " outside [-1, "
                            + (Protocol.MAX_CONTAINER_CLICK_SLOT_WIRE - 1) + "]");
        }
        return new Packet.ContainerDrop(containerId, revision, slotIndex, reader.readBoolean());
    }

    private static Packet.ContainerSwapHotbar readSwapHotbar(PacketReader reader)
            throws ProtocolException {
        long containerId = PayloadValidation.readContainerId(reader);
        long revision = PayloadValidation.readRevision(reader);
        int slotIndex = PayloadValidation.readContainerSlotIndex(reader, "Container swap slotIndex");
        int hotbarSlot = reader.readVarInt();
        if (hotbarSlot < 0 || hotbarSlot >= Protocol.HOTBAR_SIZE) {
            throw new ProtocolException(
                    "Container swap hotbarSlot " + hotbarSlot + " outside [0, "
                            + (Protocol.HOTBAR_SIZE - 1) + "]");
        }
        return new Packet.ContainerSwapHotbar(containerId, revision, slotIndex, hotbarSlot);
    }

    private static Packet.ContainerEnchantOffers readEnchantOffers(PacketReader reader)
            throws ProtocolException {
        long containerId = PayloadValidation.readContainerId(reader);
        long revision = PayloadValidation.readRevision(reader);
        int count = reader.readVarInt();
        if (count < 0 || count > Protocol.MAX_ENCHANT_OFFERS) {
            throw new ProtocolException(
                    "enchant offer count " + count + " outside [0, " + Protocol.MAX_ENCHANT_OFFERS + "]");
        }
        List<Packet.ContainerEnchantOffers.OfferEntry> offers = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            ResourceLocation enchantment = reader.readResourceLocation();
            int level = PayloadValidation.readNonNegativeVarInt(reader, "enchant offer level");
            int cost = PayloadValidation.readNonNegativeVarInt(reader, "enchant offer cost");
            if (level < 1 || level > 255 || cost < 1 || cost > 255) {
                throw new ProtocolException("enchant offer level/cost out of range");
            }
            offers.add(new Packet.ContainerEnchantOffers.OfferEntry(enchantment, level, cost));
        }
        int selectedIndex = reader.readZigZagVarInt();
        if (selectedIndex < -1 || selectedIndex >= offers.size()) {
            throw new ProtocolException("enchant selectedIndex out of range: " + selectedIndex);
        }
        return new Packet.ContainerEnchantOffers(containerId, revision, offers, selectedIndex);
    }

    private static int readEnchantOfferIndex(PacketReader reader) throws ProtocolException {
        int offerIndex = reader.readVarInt();
        if (offerIndex < 0 || offerIndex >= Protocol.MAX_ENCHANT_OFFERS) {
            throw new ProtocolException(
                    "enchant offerIndex " + offerIndex + " outside [0, "
                            + (Protocol.MAX_ENCHANT_OFFERS - 1) + "]");
        }
        return offerIndex;
    }

    private static Packet.ContainerReject readReject(PacketReader reader) throws ProtocolException {
        long containerId = PayloadValidation.readNonNegativeLong(reader, "containerId");
        long revision = PayloadValidation.readRevision(reader);
        int slotIndex = PayloadValidation.readContainerSlotIndex(reader, "Container reject slotIndex");
        String reason = reader.readString(Protocol.MAX_EDIT_REASON_LENGTH);
        return new Packet.ContainerReject(containerId, revision, slotIndex, reason);
    }
}
