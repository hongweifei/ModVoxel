package dev.modvoxel.network.server;

import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.engine.entity.Equipment;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.InventoryCodec;
import dev.modvoxel.network.protocol.Packet;
import dev.modvoxel.network.protocol.Protocol;
import dev.modvoxel.network.protocol.ProtocolException;
import dev.modvoxel.network.protocol.WireSlot;

import java.util.ArrayList;
import java.util.List;

/**
 * 刻-线程拥有的生存、伤害、护甲、重生和装备状态在线玩家的过渡。
 */
final class SurvivalService {

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private final DedicatedServer server;

    SurvivalService(DedicatedServer server) {
        this.server = server;
    }

    void sendSurvivalUpdate(ClientSession session) {
        session.sendPacket(new Packet.PlayerSurvivalUpdate(
                session.playerId, session.survivalRevision, session.health, session.food,
                session.saturation, session.exhaustion, session.airSupply, session.dead));
    }

    void broadcastSurvival(ClientSession subject, boolean excludeSubject) {
        Packet.PlayerSurvivalUpdate packet = new Packet.PlayerSurvivalUpdate(
                subject.playerId, subject.survivalRevision, subject.health, subject.food,
                subject.saturation, subject.exhaustion, subject.airSupply, subject.dead);
        for (ClientSession viewer : server.players.values()) {
            if (excludeSubject && viewer == subject) {
                continue;
            }
            viewer.sendPacket(packet);
        }
    }

    void updateSurvivalBroadcast(ClientSession session) {
        PlayerSurvival current = session.currentSurvival();
        if (current.equals(session.lastBroadcastSurvival)) {
            return;
        }
        session.lastBroadcastSurvival = current;
        session.survivalRevision++;
        broadcastSurvival(session, false);
    }

    private List<WireSlot> equipmentWire(ClientSession session) throws ProtocolException {
        GameRuntime current = server.runtime;
        if (current == null) {
            throw new ProtocolException("Server is not running");
        }
        List<WireSlot> slots = new ArrayList<>(Protocol.EQUIPMENT_SLOT_COUNT);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            slots.add(InventoryCodec.toWire(
                    current.registries(), session.equipment.getOrDefault(slot, ItemStack.EMPTY)));
        }
        return slots;
    }

    boolean sendEquipmentUpdate(ClientSession session) {
        try {
            return session.sendPacket(new Packet.EquipmentUpdate(
                    session.playerId, session.equipmentRevision, equipmentWire(session)));
        } catch (ProtocolException failure) {
            server.log("Failed to encode equipment update: " + failure.getMessage());
            return false;
        }
    }

    void broadcastEquipment(ClientSession subject, boolean excludeSubject) {
        List<WireSlot> slots;
        try {
            slots = equipmentWire(subject);
        } catch (ProtocolException failure) {
            server.log("Failed to encode equipment update: " + failure.getMessage());
            return;
        }
        Packet.EquipmentUpdate packet = new Packet.EquipmentUpdate(
                subject.playerId, subject.equipmentRevision, slots);
        for (ClientSession viewer : server.players.values()) {
            if (excludeSubject && viewer == subject) {
                continue;
            }
            viewer.sendPacket(packet);
        }
    }

    private void updateEquipmentBroadcast(ClientSession session) {
        session.equipmentRevision++;
        broadcastEquipment(session, false);
    }

    void applySurvivalState(ClientSession session, PlayerSurvival survival) {
        boolean wasDead = session.dead;
        session.health = survival.health();
        session.food = survival.food();
        session.saturation = survival.saturation();
        session.exhaustion = survival.exhaustion();
        session.airSupply = survival.airSupply();
        session.dead = survival.dead();
        if (session.dead && !wasDead) {
            server.containers.closeForPlayer(session, "Player died");
        }
        updateSurvivalBroadcast(session);
    }

    void handleRespawnRequest(ClientSession session) {
        if (!session.loggedIn || server.runtime == null || !session.dead) {
            return;
        }
        respawnSession(server.runtime.world(), session);
    }

    void respawnSession(World world, ClientSession session) {
        server.containers.closeForPlayer(session, "Player respawned");
        session.x = ServerConstants.SPAWN_X;
        session.y = server.spawnY;
        session.z = ServerConstants.SPAWN_Z;
        session.yaw = 0.0f;
        session.pitch = 0.0f;
        session.health = Protocol.MAX_HEALTH;
        session.food = Protocol.MAX_FOOD;
        session.saturation = 5.0f;
        session.exhaustion = 0.0f;
        session.airSupply = Protocol.MAX_AIR_SUPPLY;
        session.dead = false;
        session.lastChunk = ServerGeometry.chunkOf(session.x, session.z);
        server.chunks.queueAround(session);
        updateSurvivalBroadcast(session);
        server.playerService.broadcast(new Packet.PlayerMove(
                session.playerId, session.x, session.y, session.z, 0.0f, 0.0f), null);
        server.log("Player " + session.username + " (" + session.playerId + ") respawned");
    }

    void handleEquipRequest(ClientSession session, Packet.EquipRequest request) {
        GameRuntime current = server.runtime;
        if (!session.loggedIn || current == null) {
            return;
        }
        World world = current.world();
        EquipmentSlot slot = request.slot();
        int inventorySlot = request.inventorySlot();
        if (session.dead) {
            sendEquipmentUpdate(session);
            server.playerService.sendInventorySnapshot(session);
            return;
        }
        ItemStack offered = session.inventory.getStack(inventorySlot);
        ItemStack currentStack = session.equipment.getOrDefault(slot, ItemStack.EMPTY);
        boolean valid = offered.isEmpty()
                ? !currentStack.isEmpty()
                : Equipment.canEquip(world, slot, offered);
        if (!valid) {
            sendEquipmentUpdate(session);
            server.playerService.sendInventorySnapshot(session);
            return;
        }
        List<ItemStack> beforeInventory = session.inventory.snapshot();
        session.equipment.put(slot, offered);
        session.inventory.setStack(inventorySlot, currentStack);
        List<ItemStack> afterInventory = session.inventory.snapshot();
        if (!beforeInventory.equals(afterInventory)) {
            session.inventoryRevision++;
            server.playerService.sendInventorySnapshot(session);
        }
        updateEquipmentBroadcast(session);
    }

    void applyDamage(
            ClientSession session, World world, double amount, String reason, boolean bypassArmor) {
        if (!Double.isFinite(amount)) {
            throw new IllegalArgumentException("Damage amount must be finite");
        }
        double incoming = Math.max(0.0, amount);
        if (incoming == 0.0 || session.dead) {
            return;
        }
        double finalDamage = bypassArmor ? incoming : applyArmor(session, world, incoming);
        session.health = Math.max(0.0, session.health - finalDamage);
        if (session.health <= 0.0) {
            session.health = 0.0;
            session.dead = true;
            server.containers.closeForPlayer(session, "Player died");
        }
        server.log("Player " + session.username + " (" + session.playerId + ") took "
                + finalDamage + " damage (" + reason + "), health=" + session.health);
        updateSurvivalBroadcast(session);
    }

    private double applyArmor(ClientSession session, World world, double amount) {
        int armorPoints = 0;
        double toughness = 0.0;
        int equippedPieces = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = session.equipment.getOrDefault(slot, ItemStack.EMPTY);
            if (stack.isEmpty()) {
                continue;
            }
            int points = stack.item().settings().armorPoints();
            if (points <= 0) {
                continue;
            }
            armorPoints += points;
            toughness += stack.item().settings().armorToughness();
            equippedPieces++;
        }
        if (equippedPieces == 0 || armorPoints <= 0) {
            return amount;
        }
        double divisor = 2.0 + toughness / 4.0;
        double effectiveArmor = Math.max(
                armorPoints * 0.2,
                Math.min(20.0, armorPoints - amount / divisor));
        double reduced = Math.max(0.0, amount * (1.0 - effectiveArmor / 25.0));

        int durabilityDamage = Math.max(1, (int) Math.floor(amount / 4.0));
        boolean equipmentChanged = false;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = session.equipment.getOrDefault(slot, ItemStack.EMPTY);
            if (stack.isEmpty() || stack.item().settings().armorPoints() <= 0) {
                continue;
            }
            if (stack.item().maxDamage() <= 0) {
                continue;
            }
            int newDamage = stack.damage() + durabilityDamage;
            session.equipment.put(slot, newDamage > stack.item().maxDamage()
                    ? ItemStack.EMPTY : stack.withDamage(newDamage));
            equipmentChanged = true;
        }
        if (equipmentChanged) {
            updateEquipmentBroadcast(session);
        }
        return reduced;
    }

    void tickPlayersSurvival(World world, long currentTick) {
        for (ClientSession session : new ArrayList<>(server.players.values())) {
            if (session.dead) {
                continue;
            }
            boolean changed = false;
            if (session.exhaustion >= 4.0f) {
                while (session.exhaustion >= 4.0f) {
                    session.exhaustion -= 4.0f;
                    if (session.saturation > 0.0f) {
                        session.saturation = Math.max(0.0f, session.saturation - 1.0f);
                    } else if (session.food > 0) {
                        session.food--;
                    }
                }
                changed = true;
            }
            if (currentTick > 0 && currentTick % 80 == 0) {
                if (session.food >= 18 && session.health < Protocol.MAX_HEALTH) {
                    session.health = Math.min(Protocol.MAX_HEALTH, session.health + 1.0);
                    session.exhaustion = Math.min(
                            ServerConstants.MAX_EXHAUSTION, session.exhaustion + 1.0f);
                    changed = true;
                } else if (session.food == 0) {
                    applyDamage(session, world, 1.0, "starvation", true);
                    if (session.dead) {
                        continue;
                    }
                }
            }
            if (ServerGeometry.isHeadSubmerged(world, session)) {
                if (session.airSupply > 0) {
                    session.airSupply--;
                    changed = true;
                } else if (currentTick > 0 && currentTick % 20 == 0) {
                    applyDamage(session, world, 2.0, "drowning", true);
                    if (session.dead) {
                        continue;
                    }
                }
            } else if (session.airSupply < Protocol.MAX_AIR_SUPPLY) {
                session.airSupply = Math.min(
                        Protocol.MAX_AIR_SUPPLY, session.airSupply + 5);
                changed = true;
            }
            if (changed) {
                updateSurvivalBroadcast(session);
            }
        }
    }
}
