package dev.modvoxel.network.server;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.DataComponentCodec;
import dev.modvoxel.api.content.DataComponentMap;
import dev.modvoxel.api.content.DataComponents;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.advancement.PlayerProgress;
import dev.modvoxel.engine.entity.Equipment;
import dev.modvoxel.engine.experience.Experience;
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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
        PlayerProgress.Snapshot advancements = readAdvancements(input, context);
        long experience = input.readLong();
        if (experience < 0L || experience > Experience.MAX_TOTAL) {
            throw new IOException(context + " experience out of range: " + experience);
        }
        Map<ResourceLocation, ClientSession.SessionEffect> effects = readEffects(input, world, context);
        int raidsWon = input.readInt();
        if (raidsWon < 0 || raidsWon > 1_000_000) {
            throw new IOException(context + " raidsWon out of range: " + raidsWon);
        }
        return new SavedPlayer(
                x, y, z, yaw, pitch, heldSlot, List.copyOf(inventory),
                Map.copyOf(equipment), survival, respawnPoint, advancements, experience, effects, raidsWon);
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
        writeAdvancements(payload, player.advancements());
        if (player.experience() < 0L || player.experience() > Experience.MAX_TOTAL) {
            throw new IOException("Saved experience out of range: " + player.experience());
        }
        payload.writeLong(player.experience());
        writeEffects(payload, player.effects(), registries);
        if (player.raidsWon() < 0 || player.raidsWon() > 1_000_000) {
            throw new IOException("Saved raidsWon out of range: " + player.raidsWon());
        }
        payload.writeInt(player.raidsWon());
    }

    private static Map<ResourceLocation, ClientSession.SessionEffect> readEffects(
            DataInputStream input, World world, String context) throws IOException {
        int count = input.readInt();
        if (count < 0 || count > Protocol.MAX_PLAYER_EFFECTS) {
            throw new IOException(context + " effect count out of range: " + count);
        }
        Registry<dev.modvoxel.api.content.MobEffect> effects =
                world.registries().registry(Registries.MOB_EFFECT);
        Map<ResourceLocation, ClientSession.SessionEffect> result = new LinkedHashMap<>();
        String previous = null;
        for (int index = 0; index < count; index++) {
            String rawId = readString(input, Protocol.MAX_RESOURCE_LOCATION_LENGTH,
                    context + " effect id");
            ResourceLocation id;
            try {
                id = ResourceLocation.parse(rawId);
            } catch (IllegalArgumentException invalid) {
                throw new IOException(context + " invalid effect id '" + rawId + "'", invalid);
            }
            if (previous != null && previous.compareTo(rawId) >= 0) {
                throw new IOException(context + " effects must be unique and sorted by id");
            }
            previous = rawId;
            var effect = effects.get(id).orElseThrow(() ->
                    new IOException(context + " references unknown effect '" + id + "'"));
            int duration = input.readInt();
            int amplifier = input.readInt();
            if (duration < 1 || duration > Protocol.MAX_EFFECT_DURATION_TICKS) {
                throw new IOException(context + " effect duration out of range: " + duration);
            }
            if (amplifier < 0 || amplifier > effect.settings().maxAmplifier()) {
                throw new IOException(context + " effect amplifier out of range: " + amplifier);
            }
            result.put(id, new ClientSession.SessionEffect(amplifier, duration));
        }
        return Map.copyOf(result);
    }

    private static void writeEffects(
            DataOutputStream output,
            Map<ResourceLocation, ClientSession.SessionEffect> effects,
            RegistryAccess registries) throws IOException {
        Map<ResourceLocation, ClientSession.SessionEffect> sorted = new TreeMap<>();
        if (effects != null) {
            for (Map.Entry<ResourceLocation, ClientSession.SessionEffect> entry : effects.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    sorted.put(entry.getKey(), entry.getValue());
                }
            }
        }
        if (sorted.size() > Protocol.MAX_PLAYER_EFFECTS) {
            throw new IOException("Too many saved effects: " + sorted.size());
        }
        output.writeInt(sorted.size());
        Registry<dev.modvoxel.api.content.MobEffect> registered =
                registries.registry(Registries.MOB_EFFECT);
        for (Map.Entry<ResourceLocation, ClientSession.SessionEffect> entry
                : new java.util.TreeMap<>(sorted).entrySet()) {
            ResourceLocation id = entry.getKey();
            var effect = registered.get(id).orElseThrow(() ->
                    new IOException("Saved effect references unknown effect '" + id + "'"));
            ClientSession.SessionEffect state = entry.getValue();
            if (state.remainingTicks() < 1
                    || state.remainingTicks() > Protocol.MAX_EFFECT_DURATION_TICKS) {
                throw new IOException("Saved effect duration out of range: " + state.remainingTicks());
            }
            if (state.amplifier() < 0 || state.amplifier() > effect.settings().maxAmplifier()) {
                throw new IOException("Saved effect amplifier out of range: " + state.amplifier());
            }
            writeString(output, id.toString(), Protocol.MAX_RESOURCE_LOCATION_LENGTH);
            output.writeInt(state.remainingTicks());
            output.writeInt(state.amplifier());
        }
    }

    private static final int MAX_ADVANCEMENT_ENTRIES = 4096;
    private static final int MAX_CRITERIA_PER_ADVANCEMENT = 64;
    private static final int MAX_CRITERION_COUNT = 1_000_000;

    private static PlayerProgress.Snapshot readAdvancements(DataInputStream input, String context)
            throws IOException {
        int advancementCount = input.readInt();
        if (advancementCount < 0 || advancementCount > MAX_ADVANCEMENT_ENTRIES) {
            throw new IOException(context + " advancement progress count out of range: " + advancementCount);
        }
        Map<ResourceLocation, Map<String, Integer>> criteria = new LinkedHashMap<>();
        for (int entry = 0; entry < advancementCount; entry++) {
            ResourceLocation advancementId = readLocation(
                    input, context + " advancement progress id");
            if (criteria.containsKey(advancementId)) {
                throw new IOException(context + " duplicate advancement progress id '" + advancementId + "'");
            }
            int criterionCount = input.readInt();
            if (criterionCount < 0 || criterionCount > MAX_CRITERIA_PER_ADVANCEMENT) {
                throw new IOException(context + " advancement criterion count out of range: " + criterionCount);
            }
            Map<String, Integer> values = new LinkedHashMap<>();
            for (int index = 0; index < criterionCount; index++) {
                String name = readString(input, 64, context + " advancement criterion name");
                if (name.isBlank()) {
                    throw new IOException(context + " advancement criterion name must not be blank");
                }
                int value = input.readInt();
                if (value < 0 || value > MAX_CRITERION_COUNT) {
                    throw new IOException(context + " advancement criterion count out of range: " + value);
                }
                if (values.put(name, value) != null) {
                    throw new IOException(context + " duplicate advancement criterion '" + name + "'");
                }
            }
            criteria.put(advancementId, values);
        }
        int completedCount = input.readInt();
        if (completedCount < 0 || completedCount > MAX_ADVANCEMENT_ENTRIES) {
            throw new IOException(context + " completed advancement count out of range: " + completedCount);
        }
        Set<ResourceLocation> completed = new LinkedHashSet<>();
        for (int index = 0; index < completedCount; index++) {
            ResourceLocation id = readLocation(input, context + " completed advancement id");
            if (!completed.add(id)) {
                throw new IOException(context + " duplicate completed advancement id '" + id + "'");
            }
        }
        return new PlayerProgress.Snapshot(completed, criteria);
    }

    private static ResourceLocation readLocation(DataInputStream input, String context) throws IOException {
        String raw = readString(input, Protocol.MAX_RESOURCE_LOCATION_LENGTH, context);
        try {
            return ResourceLocation.parse(raw);
        } catch (IllegalArgumentException invalid) {
            throw new IOException(context + " invalid resource location '" + raw + "'", invalid);
        }
    }

    private static void writeAdvancements(DataOutputStream payload, PlayerProgress.Snapshot snapshot)
            throws IOException {
        Map<ResourceLocation, Map<String, Integer>> criteria = snapshot.criteria();
        payload.writeInt(criteria.size());
        for (Map.Entry<ResourceLocation, Map<String, Integer>> entry : criteria.entrySet()) {
            writeString(payload, entry.getKey().toString(), Protocol.MAX_RESOURCE_LOCATION_LENGTH);
            payload.writeInt(entry.getValue().size());
            for (Map.Entry<String, Integer> criterion : entry.getValue().entrySet()) {
                writeString(payload, criterion.getKey(), 64);
                payload.writeInt(criterion.getValue());
            }
        }
        payload.writeInt(snapshot.completed().size());
        for (ResourceLocation id : snapshot.completed()) {
            writeString(payload, id.toString(), Protocol.MAX_RESOURCE_LOCATION_LENGTH);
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
        int componentLength = input.readInt();
        if (componentLength < 0 || componentLength > DataComponents.MAX_ENCODED_BYTES) {
            throw new IOException(context + " data component length " + componentLength + " outside [0, "
                    + DataComponents.MAX_ENCODED_BYTES + "]");
        }
        byte[] encoded = new byte[componentLength];
        input.readFully(encoded);
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        Item item = items.get(location).orElseThrow(
                () -> new IOException(context + " references unknown item '" + location + "'"));
        DataComponentMap components;
        try {
            components = DataComponentCodec.decode(encoded);
        } catch (IllegalArgumentException invalid) {
            throw new IOException(
                    context + " invalid data components for '" + location + "': " + invalid.getMessage(), invalid);
        }
        try {
            return ItemStack.of(item, count, components);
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
        byte[] components;
        try {
            components = DataComponentCodec.encode(stack.components());
        } catch (IllegalArgumentException invalid) {
            throw new IOException(
                    "Cannot save " + context + " data components: " + invalid.getMessage(), invalid);
        }
        output.writeInt(components.length);
        output.write(components);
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
