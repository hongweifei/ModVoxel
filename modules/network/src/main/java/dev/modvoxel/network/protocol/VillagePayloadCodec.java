package dev.modvoxel.network.protocol;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * 商人交易（版本 2 数据包 0x3F..0x45）与袭击状态（0x46）的严格有效负载编解码器。
 *
 * <p>所有数量、索引、范围与列表长度都在分配或构造数据包前验证；拒绝尾随字节由
 * {@link PacketCodec} 在读取后统一检查。</p>
 */
final class VillagePayloadCodec implements PayloadCodec {

    static final VillagePayloadCodec INSTANCE = new VillagePayloadCodec();
    private static final int MAX_RAID_STATUS_LENGTH = 16;

    private VillagePayloadCodec() {
    }

    @Override
    public boolean handles(int id) {
        return switch (id) {
            case PacketIds.MERCHANT_OPEN_REQUEST, PacketIds.MERCHANT_OPEN,
                    PacketIds.MERCHANT_SELECT, PacketIds.MERCHANT_TRADE,
                    PacketIds.MERCHANT_UPDATE, PacketIds.MERCHANT_CLOSE,
                    PacketIds.MERCHANT_REJECT, PacketIds.RAID_UPDATE,
                    PacketIds.MERCHANT_OPEN_REJECTED -> true;
            default -> false;
        };
    }

    @Override
    public void write(PacketWriter writer, Packet packet) throws ProtocolException {
        switch (packet) {
            case Packet.MerchantOpenRequest request -> writer.writeVarInt(request.entityId());
            case Packet.MerchantOpen open -> {
                writer.writeLong(open.tradeId());
                writer.writeVarInt(open.entityId());
                writer.writeResourceLocation(open.profession());
                writer.writeVarInt(open.level());
                writer.writeVarInt(open.xp());
                writer.writeZigZagVarInt(open.reputation());
                writer.writeLong(open.revision());
                writeOffers(writer, open.offers());
                writer.writeZigZagVarInt(open.selectedIndex());
            }
            case Packet.MerchantSelect select -> {
                writer.writeLong(select.tradeId());
                writer.writeLong(select.revision());
                writer.writeVarInt(select.offerIndex());
            }
            case Packet.MerchantTrade trade -> {
                writer.writeLong(trade.tradeId());
                writer.writeLong(trade.revision());
                writer.writeVarInt(trade.offerIndex());
                writer.writeBoolean(trade.shift());
            }
            case Packet.MerchantUpdate update -> {
                writer.writeLong(update.tradeId());
                writer.writeLong(update.revision());
                writer.writeResourceLocation(update.profession());
                writer.writeVarInt(update.level());
                writer.writeVarInt(update.xp());
                writer.writeZigZagVarInt(update.reputation());
                writeOffers(writer, update.offers());
                writer.writeZigZagVarInt(update.selectedIndex());
            }
            case Packet.MerchantClose close -> {
                writer.writeLong(close.tradeId());
                writer.writeString(close.reason(), Protocol.MAX_MERCHANT_REASON_LENGTH);
            }
            case Packet.MerchantReject reject -> {
                writer.writeLong(reject.tradeId());
                writer.writeLong(reject.revision());
                writer.writeZigZagVarInt(reject.offerIndex());
                writer.writeString(reject.reason(), Protocol.MAX_MERCHANT_REASON_LENGTH);
            }
            case Packet.MerchantOpenRejected rejected -> {
                writer.writeVarInt(rejected.entityId());
                writer.writeString(rejected.reason(), Protocol.MAX_MERCHANT_REASON_LENGTH);
            }
            case Packet.RaidUpdate update -> {
                writer.writeLong(update.revision());
                writer.writeVarInt(update.raids().size());
                for (Packet.RaidEntry raid : update.raids()) {
                    writer.writeLong(raid.raidId());
                    writer.writeBlockPos(raid.center());
                    writer.writeVarInt(raid.badOmenLevel());
                    writer.writeVarInt(raid.currentWave());
                    writer.writeVarInt(raid.totalWaves());
                    writer.writeString(raid.status(), MAX_RAID_STATUS_LENGTH);
                    writer.writeVarInt(raid.raidersAlive());
                    writer.writeVarInt(raid.defendersAlive());
                    writer.writeDouble(raid.totalHealth());
                    writer.writeLong(raid.durationTicks());
                    writer.writeDouble(raid.radius());
                }
            }
            default -> throw new IllegalArgumentException(
                    "Packet " + packet.getClass().getSimpleName() + " is not a village packet");
        }
    }

    @Override
    public Packet read(PacketReader reader, int id) throws ProtocolException {
        return switch (id) {
            case PacketIds.MERCHANT_OPEN_REQUEST ->
                    new Packet.MerchantOpenRequest(PayloadValidation.readEntityId(reader));
            case PacketIds.MERCHANT_OPEN -> {
                long tradeId = PayloadValidation.readContainerId(reader);
                int entityId = PayloadValidation.readEntityId(reader);
                ResourceLocation profession = reader.readResourceLocation();
                int level = PayloadValidation.readNonNegativeVarInt(reader, "merchant level");
                int xp = PayloadValidation.readNonNegativeVarInt(reader, "merchant xp");
                int reputation = reader.readZigZagVarInt();
                long revision = PayloadValidation.readRevision(reader);
                List<Packet.MerchantOfferEntry> offers = readOffers(reader);
                int selected = reader.readZigZagVarInt();
                yield new Packet.MerchantOpen(
                        tradeId, entityId, profession, level, xp, reputation, revision, offers, selected);
            }
            case PacketIds.MERCHANT_SELECT -> new Packet.MerchantSelect(
                    PayloadValidation.readContainerId(reader),
                    PayloadValidation.readRevision(reader),
                    readOfferIndex(reader));
            case PacketIds.MERCHANT_TRADE -> new Packet.MerchantTrade(
                    PayloadValidation.readContainerId(reader),
                    PayloadValidation.readRevision(reader),
                    readOfferIndex(reader),
                    reader.readBoolean());
            case PacketIds.MERCHANT_UPDATE -> new Packet.MerchantUpdate(
                    PayloadValidation.readContainerId(reader),
                    PayloadValidation.readRevision(reader),
                    reader.readResourceLocation(),
                    PayloadValidation.readNonNegativeVarInt(reader, "merchant level"),
                    PayloadValidation.readNonNegativeVarInt(reader, "merchant xp"),
                    reader.readZigZagVarInt(),
                    readOffers(reader),
                    reader.readZigZagVarInt());
            case PacketIds.MERCHANT_CLOSE -> new Packet.MerchantClose(
                    PayloadValidation.readContainerId(reader),
                    reader.readString(Protocol.MAX_MERCHANT_REASON_LENGTH));
            case PacketIds.MERCHANT_REJECT -> new Packet.MerchantReject(
                    PayloadValidation.readContainerId(reader),
                    PayloadValidation.readRevision(reader),
                    reader.readZigZagVarInt(),
                    reader.readString(Protocol.MAX_MERCHANT_REASON_LENGTH));
            case PacketIds.MERCHANT_OPEN_REJECTED -> new Packet.MerchantOpenRejected(
                    PayloadValidation.readEntityId(reader),
                    reader.readString(Protocol.MAX_MERCHANT_REASON_LENGTH));
            case PacketIds.RAID_UPDATE -> {
                long revision = PayloadValidation.readRevision(reader);
                int count = reader.readVarInt();
                if (count < 0 || count > Protocol.MAX_RAID_ENTRIES) {
                    throw new ProtocolException(
                            "RaidUpdate count " + count + " outside [0, " + Protocol.MAX_RAID_ENTRIES + "]");
                }
                List<Packet.RaidEntry> raids = new ArrayList<>(count);
                for (int index = 0; index < count; index++) {
                    long raidId = reader.readLong();
                    if (raidId <= 0L) {
                        throw new ProtocolException("Raid id must be positive, got " + raidId);
                    }
                    var center = reader.readBlockPos();
                    int badOmen = reader.readVarInt();
                    int currentWave = reader.readVarInt();
                    int totalWaves = reader.readVarInt();
                    String status = reader.readString(MAX_RAID_STATUS_LENGTH);
                    int raidersAlive = reader.readVarInt();
                    int defendersAlive = reader.readVarInt();
                    double totalHealth = reader.readDouble();
                    long durationTicks = reader.readLong();
                    double radius = reader.readDouble();
                    raids.add(new Packet.RaidEntry(
                            raidId, center, badOmen, currentWave, totalWaves, status,
                            raidersAlive, defendersAlive, totalHealth, durationTicks, radius));
                }
                yield new Packet.RaidUpdate(revision, raids);
            }
            default -> throw new ProtocolException(
                    "Codec mismatch for village packet id 0x" + Integer.toHexString(id));
        };
    }

    private static void writeOffers(PacketWriter writer, List<Packet.MerchantOfferEntry> offers)
            throws ProtocolException {
        writer.writeVarInt(offers.size());
        for (Packet.MerchantOfferEntry offer : offers) {
            writer.writeSlot(offer.inputA());
            writer.writeVarInt(offer.costA());
            writer.writeSlot(offer.inputB());
            writer.writeVarInt(offer.costB());
            writer.writeSlot(offer.output());
            writer.writeVarInt(offer.maxUses());
            writer.writeVarInt(offer.uses());
            writer.writeVarInt(offer.xp());
            writer.writeBoolean(offer.outOfStock());
        }
    }

    private static List<Packet.MerchantOfferEntry> readOffers(PacketReader reader)
            throws ProtocolException {
        int count = reader.readVarInt();
        if (count < 0 || count > Protocol.MAX_MERCHANT_OFFERS) {
            throw new ProtocolException(
                    "Merchant offer count " + count + " outside [0, " + Protocol.MAX_MERCHANT_OFFERS + "]");
        }
        List<Packet.MerchantOfferEntry> offers = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            WireSlot inputA = reader.readSlot();
            int costA = reader.readVarInt();
            WireSlot inputB = reader.readSlot();
            int costB = reader.readVarInt();
            WireSlot output = reader.readSlot();
            int maxUses = reader.readVarInt();
            int uses = reader.readVarInt();
            int xp = reader.readVarInt();
            boolean outOfStock = reader.readBoolean();
            offers.add(new Packet.MerchantOfferEntry(
                    inputA, costA, inputB, costB, output, maxUses, uses, xp, outOfStock));
        }
        return List.copyOf(offers);
    }

    private static int readOfferIndex(PacketReader reader) throws ProtocolException {
        int index = reader.readVarInt();
        if (index < 0 || index >= Protocol.MAX_MERCHANT_OFFERS) {
            throw new ProtocolException(
                    "Merchant offer index " + index + " outside [0, "
                            + (Protocol.MAX_MERCHANT_OFFERS - 1) + "]");
        }
        return index;
    }
}
