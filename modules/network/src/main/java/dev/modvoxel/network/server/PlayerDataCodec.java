package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.entity.Equipment;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.network.protocol.Protocol;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 播放器 sidecar 的二进制有效负载编解码器。有效负载不包含标头或校验和；这些由 {@link PlayerDataStore} 处理。读取验证用户名、边界、注册物品、设备兼容性和生存范围；编码强制执行相同的不变量。
 */
final class PlayerDataCodec {

    private PlayerDataCodec() {
    }

    static Map<String, SavedPlayer> decode(byte[] payload, World world) throws IOException {
        DataInputStream input = new DataInputStream(new ByteArrayInputStream(payload));
        int count = input.readInt();
        if (count < 0 || count > PlayerDataStore.MAX_PLAYERS) {
            throw new IOException("Invalid player count " + count);
        }
        Map<String, SavedPlayer> players = new TreeMap<>();
        for (int index = 0; index < count; index++) {
            String context = "player " + index;
            String rawName = readString(input, Protocol.MAX_USERNAME_LENGTH, context + " username");
            String key = PlayerNames.normalize(rawName);
            if (!rawName.equals(key)) {
                throw new IOException(context + " username must be stored lowercase: '" + rawName + "'");
            }
            PlayerNames.validateSaved(rawName);
            if (players.containsKey(key)) {
                throw new IOException("Duplicate saved player '" + rawName + "'");
            }
            SavedPlayer player = readPlayer(input, world, context);
            players.put(key, player);
        }
        if (input.available() != 0) {
            throw new IOException("Player data payload has " + input.available() + " trailing byte(s)");
        }
        return players;
    }

    static byte[] encode(Map<String, SavedPlayer> players, RegistryAccess registries) throws IOException {
        if (players.size() > PlayerDataStore.MAX_PLAYERS) {
            throw new IOException("Too many saved players: " + players.size());
        }
        ByteArrayOutputStream payloadBuffer = new ByteArrayOutputStream();
        DataOutputStream payload = new DataOutputStream(payloadBuffer);
        payload.writeInt(players.size());
        for (Map.Entry<String, SavedPlayer> entry : new TreeMap<>(players).entrySet()) {
            String key = entry.getKey();
            if (!key.equals(PlayerNames.normalize(key))) {
                throw new IOException("Saved player key must be normalized lowercase: '" + key + "'");
            }
            PlayerNames.validateSaved(key);
            writeString(payload, key, Protocol.MAX_USERNAME_LENGTH);
            writePlayer(payload, entry.getValue(), registries);
        }
        payload.flush();
        byte[] payloadBytes = payloadBuffer.toByteArray();
        if (payloadBytes.length > PlayerDataStore.MAX_PAYLOAD_BYTES) {
            throw new IOException("Player data payload too large: " + payloadBytes.length);
        }
        return payloadBytes;
    }

    private static SavedPlayer readPlayer(DataInputStream input, World world, String context)
            throws IOException {
        double x = input.readDouble();
        double y = input.readDouble();
        double z = input.readDouble();
        float yaw = input.readFloat();
        float pitch = input.readFloat();
        validatePosition(x, y, z, yaw, pitch, world, context);
        int heldSlot = input.readInt();
        if (heldSlot < 0 || heldSlot >= Protocol.HOTBAR_SIZE) {
            throw new IOException(context + " heldSlot " + heldSlot + " outside [0, 8]");
        }
        PlayerSurvival survival = readSurvival(input, context);
        List<ItemStack> inventory = new ArrayList<>(Protocol.PLAYER_INVENTORY_SIZE);
        for (int slot = 0; slot < Protocol.PLAYER_INVENTORY_SIZE; slot++) {
            inventory.add(readSlot(input, world, context + " inventory slot " + slot));
        }
        EnumMap<EquipmentSlot, ItemStack> equipment = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = readSlot(input, world, context + " equipment " + slot);
            if (!Equipment.canEquip(world, slot, stack)) {
                throw new IOException(context + " equipment " + slot + " is not allowed for stack " + stack);
            }
            equipment.put(slot, stack);
        }
        PlayerRespawnPoint respawnPoint = readRespawnPoint(input, world, context);
        return new SavedPlayer(
                x, y, z, yaw, pitch, heldSlot, List.copyOf(inventory),
                Map.copyOf(equipment), survival, respawnPoint);
    }

    private static PlayerRespawnPoint readRespawnPoint(
            DataInputStream input, World world, String context) throws IOException {
        int present = input.readUnsignedByte();
        if (present > 1) {
            throw new IOException(context + " respawn present flag must be 0 or 1");
        }
        if (present == 0) {
            return null;
        }
        String rawDimension = readString(
                input, Protocol.MAX_RESOURCE_LOCATION_LENGTH, context + " respawn dimension");
        ResourceLocation dimension;
        try {
            dimension = ResourceLocation.parse(rawDimension);
        } catch (IllegalArgumentException invalid) {
            throw new IOException(context + " invalid respawn dimension '" + rawDimension + "'", invalid);
        }
        double x = input.readDouble();
        double y = input.readDouble();
        double z = input.readDouble();
        validatePosition(x, y, z, 0.0f, 0.0f, world, context + " respawn point");
        return new PlayerRespawnPoint(dimension, x, y, z);
    }

    private static PlayerSurvival readSurvival(DataInputStream input, String context) throws IOException {
        double health = input.readDouble();
        if (!Double.isFinite(health) || health < 0.0 || health > Protocol.MAX_HEALTH) {
            throw new IOException(context + " health out of range: " + health);
        }
        int food = input.readInt();
        if (food < 0 || food > Protocol.MAX_FOOD) {
            throw new IOException(context + " food out of range: " + food);
        }
        float saturation = input.readFloat();
        if (!Float.isFinite(saturation) || saturation < 0.0f || saturation > Protocol.MAX_SATURATION) {
            throw new IOException(context + " saturation out of range: " + saturation);
        }
        float exhaustion = input.readFloat();
        if (!Float.isFinite(exhaustion) || exhaustion < 0.0f) {
            throw new IOException(context + " exhaustion out of range: " + exhaustion);
        }
        int airSupply = input.readInt();
        if (airSupply < 0 || airSupply > Protocol.MAX_AIR_SUPPLY) {
            throw new IOException(context + " airSupply out of range: " + airSupply);
        }
        int deadByte = input.readUnsignedByte();
        if (deadByte > 1) {
            throw new IOException(context + " dead flag must be 0 or 1");
        }
        boolean dead = deadByte == 1;
        if (dead != (health == 0.0)) {
            throw new IOException(context + " dead flag inconsistent with health " + health);
        }
        try {
            return new PlayerSurvival(health, food, saturation, exhaustion, airSupply, dead);
        } catch (IllegalArgumentException invalid) {
            throw new IOException(context + " invalid survival: " + invalid.getMessage(), invalid);
        }
    }

    private static void writePlayer(DataOutputStream payload, SavedPlayer player, RegistryAccess registries)
            throws IOException {
        payload.writeDouble(player.x());
        payload.writeDouble(player.y());
        payload.writeDouble(player.z());
        payload.writeFloat(player.yaw());
        payload.writeFloat(player.pitch());
        payload.writeInt(player.heldSlot());
        PlayerSurvival survival = player.survival();
        payload.writeDouble(survival.health());
        payload.writeInt(survival.food());
        payload.writeFloat(survival.saturation());
        payload.writeFloat(survival.exhaustion());
        payload.writeInt(survival.airSupply());
        payload.writeByte(survival.dead() ? 1 : 0);
        if (player.inventory().size() != Protocol.PLAYER_INVENTORY_SIZE) {
            throw new IOException("Saved inventory must have " + Protocol.PLAYER_INVENTORY_SIZE + " slots");
        }
        for (ItemStack stack : player.inventory()) {
            writeSlot(payload, stack, "inventory", registries);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = player.equipment().getOrDefault(slot, ItemStack.EMPTY);
            writeSlot(payload, stack, "equipment " + slot, registries);
        }
        PlayerRespawnPoint respawnPoint = player.respawnPoint();
        payload.writeByte(respawnPoint == null ? 0 : 1);
        if (respawnPoint != null) {
            writeString(payload, respawnPoint.dimensionId().toString(),
                    Protocol.MAX_RESOURCE_LOCATION_LENGTH);
            payload.writeDouble(respawnPoint.x());
            payload.writeDouble(respawnPoint.y());
            payload.writeDouble(respawnPoint.z());
        }
    }

    private static void validatePosition(
            double x, double y, double z, float yaw, float pitch, World world, String context)
            throws IOException {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IOException(context + " position is not finite");
        }
        if (Math.abs(x) > Protocol.MAX_WORLD_COORDINATE || Math.abs(z) > Protocol.MAX_WORLD_COORDINATE) {
            throw new IOException(context + " position outside world coordinate limit");
        }
        if (y < world.minY() || y >= world.maxYExclusive()) {
            throw new IOException(context + " Y " + y + " outside world bounds ["
                    + world.minY() + ", " + world.maxYExclusive() + ")");
        }
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || pitch < -90.0f || pitch > 90.0f) {
            throw new IOException(context + " rotation out of range");
        }
    }

    private static ItemStack readSlot(DataInputStream input, World world, String context) throws IOException {
        int present = input.readUnsignedByte();
        if (present > 1) {
            throw new IOException(context + " present flag must be 0 or 1");
        }
        if (present == 0) {
            return ItemStack.EMPTY;
        }
        String itemId = readString(input, Protocol.MAX_RESOURCE_LOCATION_LENGTH, context + " item id");
        ResourceLocation location;
        try {
            location = ResourceLocation.parse(itemId);
        } catch (IllegalArgumentException invalid) {
            throw new IOException(context + " invalid item id '" + itemId + "'", invalid);
        }
        int count = input.readInt();
        int damage = input.readInt();
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        Item item = items.get(location).orElseThrow(
                () -> new IOException(context + " references unknown item '" + location + "'"));
        try {
            return ItemStack.of(item, count, damage);
        } catch (IllegalArgumentException invalid) {
            throw new IOException(
                    context + " invalid stack for '" + location + "': " + invalid.getMessage(), invalid);
        }
    }

    private static void writeSlot(
            DataOutputStream output, ItemStack stack, String context, RegistryAccess registries)
            throws IOException {
        if (stack.isEmpty()) {
            output.writeByte(0);
            return;
        }
        Registry<Item> items = registries.registry(Registries.ITEM);
        RegistryKey<Item> key = items.keyOf(stack.item()).orElse(null);
        if (key == null) {
            throw new IOException("Cannot save unregistered item stack in " + context);
        }
        output.writeByte(1);
        writeString(output, key.location().toString(), Protocol.MAX_RESOURCE_LOCATION_LENGTH);
        output.writeInt(stack.count());
        output.writeInt(stack.damage());
    }

    private static void writeString(DataOutputStream output, String value, int maxChars) throws IOException {
        if (value == null || value.length() > maxChars) {
            throw new IOException("String exceeds limit " + maxChars);
        }
        byte[] encoded = value.getBytes(StandardCharsets.UTF_8);
        if (encoded.length > maxChars * 3) {
            throw new IOException("UTF-8 string exceeds byte limit");
        }
        output.writeInt(encoded.length);
        output.write(encoded);
    }

    private static String readString(DataInputStream input, int maxChars, String context)
            throws IOException {
        int length;
        try {
            length = input.readInt();
        } catch (EOFException truncated) {
            throw new IOException("Truncated " + context, truncated);
        }
        if (length < 0 || length > maxChars * 3) {
            throw new IOException(
                    context + " byte length " + length + " outside [0, " + (maxChars * 3) + "]");
        }
        if (length > input.available()) {
            throw new IOException("Truncated " + context);
        }
        byte[] bytes = new byte[length];
        input.readFully(bytes);
        String decoded;
        try {
            decoded = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException invalid) {
            throw new IOException(context + " is not valid UTF-8", invalid);
        }
        if (decoded.length() > maxChars) {
            throw new IOException(context + " exceeds character limit " + maxChars);
        }
        return decoded;
    }
}
