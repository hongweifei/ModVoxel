package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.trade.MerchantData;
import dev.modvoxel.engine.trade.TradeExecutor;
import dev.modvoxel.engine.trade.TradeOffer;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.InventoryCodec;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.protocol.WireSlot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 刻线程权威交易会话服务：实体距离校验、报价快照与当前价格、选择/购买/Shift 批量交易、
 * 输入扣除与输出溢出掉落、经验与疲劳更新、断线/死亡/超距关闭以及全局报价同步。
 */
final class MerchantService {

    private static final ResourceLocation HERO_EFFECT = ResourceLocation.of("modvoxel.base", "hero_of_the_village");
    private static final ResourceLocation NONE_PROFESSION = ResourceLocation.of("modvoxel.base", "none");
    private static final int HERO_REPUTATION_BONUS = 100;
    private static final double MERCHANT_REACH = DedicatedServer.MAX_REACH + 1.0;

    private static final class TradeSession {
        final long id;
        final int entityId;
        final Set<ClientSession> viewers = new LinkedHashSet<>();
        long revision;
        List<TradeOffer> lastOffers = List.of();
        int lastLevel;
        int lastXp;
        int lastReputation;

        TradeSession(long id, int entityId) {
            this.id = id;
            this.entityId = entityId;
        }
    }

    private final DedicatedServer server;
    private final Map<Long, TradeSession> sessions = new HashMap<>();
    private long nextTradeId = 1L;

    MerchantService(DedicatedServer server) {
        this.server = server;
    }

    void clear() {
        sessions.clear();
    }

    void handleOpen(ClientSession session, Packet.MerchantOpenRequest request) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        if (session.dead) {
            rejectOpen(session, request.entityId(), "Player is dead");
            return;
        }
        World world = current.world();
        Entity merchant = world.entityOrNull(request.entityId());
        if (merchant == null || !merchant.isAlive()) {
            rejectOpen(session, request.entityId(), "Merchant is unavailable");
            return;
        }
        String path = pathOf(world, merchant);
        if (!"villager".equals(path) && !"wandering_trader".equals(path)) {
            rejectOpen(session, request.entityId(), "Entity is not a merchant");
            return;
        }
        if (!withinReach(session, merchant)) {
            rejectOpen(session, request.entityId(), "Merchant is out of reach");
            return;
        }
        if (session.openContainer != null) {
            server.containers.closeForPlayer(session, "Opened trade");
        }
        if (session.openTradeId != 0L) {
            closeForPlayer(session, "Opened another trade");
        }
        TradeSession handle = new TradeSession(nextTradeId++, merchant.id());
        handle.lastOffers = MerchantData.of(merchant).offers(world.registries());
        handle.lastLevel = MerchantData.of(merchant).level();
        handle.lastXp = MerchantData.of(merchant).xp();
        handle.lastReputation = MerchantData.of(merchant).reputation();
        sessions.put(handle.id, handle);
        session.openTradeId = handle.id;
        session.tradeSelectedOffer = handle.lastOffers.isEmpty() ? -1 : 0;
        handle.viewers.add(session);
        if (!sendOpen(session, handle, world, merchant)) {
            closeForPlayer(session, "Connection lost");
        }
    }

    void handleSelect(ClientSession session, Packet.MerchantSelect select) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        TradeSession handle = validate(session, select.tradeId(), select.revision(), select.offerIndex());
        if (handle == null) {
            return;
        }
        World world = current.world();
        Entity merchant = world.entityOrNull(handle.entityId);
        if (merchant == null || !merchant.isAlive()) {
            closeForPlayer(session, "Merchant is unavailable");
            return;
        }
        List<TradeOffer> offers = MerchantData.of(merchant).offers(world.registries());
        if (select.offerIndex() < 0 || select.offerIndex() >= offers.size()) {
            rejectAction(session, handle, select.offerIndex(), "Invalid trade offer");
            return;
        }
        session.tradeSelectedOffer = select.offerIndex();
        sendUpdate(session, handle, world, merchant);
    }

    void handleTrade(ClientSession session, Packet.MerchantTrade trade) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        TradeSession handle = validate(session, trade.tradeId(), trade.revision(), trade.offerIndex());
        if (handle == null) {
            return;
        }
        World world = current.world();
        Entity merchant = world.entityOrNull(handle.entityId);
        if (merchant == null || !merchant.isAlive()) {
            closeForPlayer(session, "Merchant is unavailable");
            return;
        }
        int bonus = heroBonus(session);
        TradeExecutor.Result result;
        try {
            result = TradeExecutor.trade(world, merchant, session.inventory,
                    trade.offerIndex(), bonus, trade.shift());
        } catch (IllegalArgumentException invalid) {
            rejectAction(session, handle, trade.offerIndex(), "Trade data is invalid");
            return;
        }
        if (result.rejected()) {
            rejectAction(session, handle, trade.offerIndex(), result.rejection());
            return;
        }
        if (result.playerExperience() > 0) {
            server.experience.grantExperience(session, world, result.playerExperience());
        }
        session.inventoryRevision++;
        server.playerService.sendInventorySnapshot(session);
        server.playerService.triggerInventoryAdvancements(session);
        if (!result.drops().isEmpty()) {
            spawnDrops(world, session, result.drops());
        }
        if (session.tradeSelectedOffer >= 0) {
            // 选择索引保持，但若报价因刷新减少则在广播时夹紧。
        }
        broadcastUpdate(handle, world, merchant);
    }

    void handleCloseRequest(ClientSession session, Packet.MerchantClose close) {
        if (!session.loggedIn) {
            return;
        }
        if (session.openTradeId != close.tradeId()) {
            session.sendPacket(new Packet.MerchantClose(close.tradeId(), "Trade is not open"));
            return;
        }
        closeForPlayer(session, close.reason().isEmpty() ? "Closed" : close.reason());
    }

    void maintainOpen(World world) {
        for (ClientSession session : new ArrayList<>(server.players.values())) {
            long tradeId = session.openTradeId;
            if (tradeId == 0L) {
                continue;
            }
            TradeSession handle = sessions.get(tradeId);
            if (handle == null) {
                session.openTradeId = 0L;
                session.tradeSelectedOffer = -1;
                continue;
            }
            if (session.dead) {
                closeForPlayer(session, "Player is dead");
                continue;
            }
            Entity merchant = world.entityOrNull(handle.entityId);
            if (merchant == null || !merchant.isAlive()) {
                closeForPlayer(session, "Merchant is unavailable");
                continue;
            }
            if (!withinReach(session, merchant)) {
                closeForPlayer(session, "Merchant is out of reach");
                continue;
            }
            syncIfChanged(handle, world, merchant);
        }
    }

    void detachSilently(ClientSession session) {
        long tradeId = session.openTradeId;
        session.openTradeId = 0L;
        session.tradeSelectedOffer = -1;
        if (tradeId == 0L) {
            return;
        }
        TradeSession handle = sessions.get(tradeId);
        if (handle != null) {
            handle.viewers.remove(session);
            if (handle.viewers.isEmpty()) {
                sessions.remove(tradeId);
            }
        }
    }

    void closeForPlayer(ClientSession session, String reason) {
        long tradeId = session.openTradeId;
        if (tradeId == 0L) {
            return;
        }
        session.openTradeId = 0L;
        session.tradeSelectedOffer = -1;
        TradeSession handle = sessions.get(tradeId);
        if (handle != null) {
            handle.viewers.remove(session);
            if (handle.viewers.isEmpty()) {
                sessions.remove(tradeId);
            }
        }
        session.sendPacket(new Packet.MerchantClose(tradeId, reason));
    }

    private TradeSession validate(
            ClientSession session, long tradeId, long revision, int offerIndex) {
        if (!session.loggedIn || session.openTradeId != tradeId) {
            rejectRaw(session, tradeId, revision, offerIndex, "Trade is not open");
            return null;
        }
        TradeSession handle = sessions.get(tradeId);
        if (handle == null) {
            rejectRaw(session, tradeId, revision, offerIndex, "Trade is not open");
            return null;
        }
        if (session.dead) {
            closeForPlayer(session, "Player is dead");
            return null;
        }
        if (revision != handle.revision) {
            rejectRaw(session, tradeId, revision, offerIndex, "Stale trade revision");
            GameRuntime current = server.runtime;
            Entity merchant = current == null ? null : current.world().entityOrNull(handle.entityId);
            if (current != null && merchant != null) {
                sendUpdate(session, handle, current.world(), merchant);
            }
            return null;
        }
        GameRuntime current = server.runtime;
        Entity merchant = current == null ? null : current.world().entityOrNull(handle.entityId);
        if (current == null || merchant == null || !merchant.isAlive()) {
            closeForPlayer(session, "Merchant is unavailable");
            return null;
        }
        if (!withinReach(session, merchant)) {
            closeForPlayer(session, "Merchant is out of reach");
            return null;
        }
        return handle;
    }

    private boolean sendOpen(ClientSession session, TradeSession handle, World world, Entity merchant) {
        try {
            MerchantData data = MerchantData.of(merchant);
            List<Packet.MerchantOfferEntry> entries = offers(session, world, merchant);
            ResourceLocation profession = data.profession();
            if (profession == null) {
                profession = NONE_PROFESSION;
            }
            return session.sendPacket(new Packet.MerchantOpen(
                    handle.id, handle.entityId, profession, data.level(), data.xp(),
                    data.reputation(), handle.revision, entries, session.tradeSelectedOffer));
        } catch (ProtocolException | IllegalArgumentException failure) {
            server.log("Failed to encode merchant open: " + failure.getMessage());
            return false;
        }
    }

    private void sendUpdate(ClientSession session, TradeSession handle, World world, Entity merchant) {
        try {
            MerchantData data = MerchantData.of(merchant);
            List<Packet.MerchantOfferEntry> entries = offers(session, world, merchant);
            if (session.tradeSelectedOffer < 0 && !entries.isEmpty()) {
                session.tradeSelectedOffer = 0;
            }
            if (session.tradeSelectedOffer >= entries.size()) {
                session.tradeSelectedOffer = entries.isEmpty() ? -1 : entries.size() - 1;
            }
            ResourceLocation profession = data.profession();
            if (profession == null) {
                profession = NONE_PROFESSION;
            }
            session.sendPacket(new Packet.MerchantUpdate(
                    handle.id, handle.revision, profession, data.level(), data.xp(),
                    data.reputation(), entries, session.tradeSelectedOffer));
            handle.lastOffers = data.offers(world.registries());
            handle.lastLevel = data.level();
            handle.lastXp = data.xp();
            handle.lastReputation = data.reputation();
        } catch (ProtocolException | IllegalArgumentException failure) {
            server.log("Failed to encode merchant update: " + failure.getMessage());
            closeForPlayer(session, "Merchant data is invalid");
        }
    }

    private void broadcastUpdate(TradeSession handle, World world, Entity merchant) {
        handle.revision++;
        for (ClientSession viewer : new ArrayList<>(handle.viewers)) {
            if (viewer.loggedIn && viewer.openTradeId == handle.id) {
                sendUpdate(viewer, handle, world, merchant);
            }
        }
    }

    private void syncIfChanged(TradeSession handle, World world, Entity merchant) {
        MerchantData data = MerchantData.of(merchant);
        List<TradeOffer> offers = data.offers(world.registries());
        if (!offers.equals(handle.lastOffers)
                || data.level() != handle.lastLevel
                || data.xp() != handle.lastXp
                || data.reputation() != handle.lastReputation) {
            broadcastUpdate(handle, world, merchant);
        }
    }

    private List<Packet.MerchantOfferEntry> offers(
            ClientSession session, World world, Entity merchant) throws ProtocolException {
        MerchantData data = MerchantData.of(merchant);
        List<TradeOffer> offers = data.offers(world.registries());
        int reputation = clampReputation(data.reputation() + heroBonus(session));
        List<Packet.MerchantOfferEntry> entries = new ArrayList<>(offers.size());
        for (TradeOffer offer : offers) {
            int costA = offer.adjustedInputA(reputation);
            int costB = offer.adjustedInputB(reputation);
            WireSlot inputA = InventoryCodec.toWire(world.registries(), offer.inputA());
            WireSlot inputB = InventoryCodec.toWire(world.registries(), offer.inputB());
            WireSlot output = InventoryCodec.toWire(world.registries(), offer.output());
            entries.add(new Packet.MerchantOfferEntry(
                    inputA, costA, inputB, costB, output,
                    offer.maxUses(), offer.uses(), offer.xp(), offer.isOutOfStock()));
        }
        return List.copyOf(entries);
    }

    private static int clampReputation(int reputation) {
        return Math.max(MerchantData.MIN_REPUTATION,
                Math.min(MerchantData.MAX_REPUTATION, reputation));
    }

    private static int heroBonus(ClientSession session) {
        return session.effects.containsKey(HERO_EFFECT) ? HERO_REPUTATION_BONUS : 0;
    }

    private static boolean withinReach(ClientSession session, Entity merchant) {
        Vec3 eye = new Vec3(session.x, session.y + ServerConstants.PLAYER_EYE_HEIGHT, session.z);
        double height = merchant.type().settings().height();
        double width = merchant.type().settings().width();
        Vec3 center = merchant.position().add(0.0, height * 0.5, 0.0);
        double distance = eye.distanceTo(center) - Math.max(width, height) * 0.5;
        return distance <= MERCHANT_REACH;
    }

    private void rejectOpen(ClientSession session, int entityId, String reason) {
        session.sendPacket(new Packet.MerchantOpenRejected(entityId, clampReason(reason)));
    }

    private void rejectAction(ClientSession session, TradeSession handle, int offerIndex, String reason) {
        rejectRaw(session, handle.id, handle.revision, offerIndex, reason);
    }

    private void rejectRaw(
            ClientSession session, long tradeId, long revision, int offerIndex, String reason) {
        if (tradeId <= 0L) {
            return;
        }
        session.sendPacket(new Packet.MerchantReject(
                tradeId, Math.max(0L, revision),
                Math.max(-1, Math.min(Protocol.MAX_MERCHANT_OFFERS - 1, offerIndex)),
                clampReason(reason)));
    }

    private static String clampReason(String reason) {
        String text = reason == null || reason.isBlank() ? "Trade rejected" : reason;
        return text.length() > Protocol.MAX_MERCHANT_REASON_LENGTH
                ? text.substring(0, Protocol.MAX_MERCHANT_REASON_LENGTH)
                : text;
    }

    private void spawnDrops(World world, ClientSession session, List<ItemStack> drops) {
        EntityType itemType = itemEntityType(world);
        if (itemType == null) {
            server.log("No item entity type registered for merchant overflow drops of "
                    + DedicatedServer.remoteName(session));
            return;
        }
        Vec3 dropPosition = new Vec3(session.x, session.y + 0.5, session.z);
        ItemDrops.spawnAll(world, itemType, dropPosition, drops,
                ItemDrops.DEFAULT_PICKUP_DELAY_TICKS);
    }

    private static String pathOf(World world, Entity entity) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        return types.keyOf(entity.type()).map(key -> key.location().path()).orElse("");
    }

    private static EntityType itemEntityType(World world) {
        Registry<EntityType> types = world.registries().registry(Registries.ENTITY_TYPE);
        for (ResourceLocation id : types.locations()) {
            if ("item".equals(id.path())) {
                return types.get(id).orElse(null);
            }
        }
        return null;
    }
}
