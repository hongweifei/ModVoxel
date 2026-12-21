package dev.modvoxel.engine.storage;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.ChestBlockEntity;
import dev.modvoxel.engine.block.FurnaceBlockEntity;
import dev.modvoxel.engine.entity.EffectRuntime;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.Equipment;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.entity.MobEffectInstance;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkSection;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.engine.world.WorldSettings;
import dev.modvoxel.engine.worldgen.WorldGenerationPipeline;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * 当前 MVXW 版本 1 世界格式的严格、确定性读取器。
 *
 * <p>{@link BinaryWorldStorage} 的引擎内部合作者。当前完整的布局，包括实体，方块实体，生存场，装备和方块实体种类，被视为单一支持版本。在返回世界之前，会验证每个计数、id、变体、范围和尾随字节。</p>
 */
final class BinaryWorldReader {

    private BinaryWorldReader() {
    }

    static World load(
            Path file,
            RegistryAccess registries,
            EventBus events,
            WorldGenerationPipeline pipeline) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(registries, "registries");
        Objects.requireNonNull(events, "events");
        Objects.requireNonNull(pipeline, "pipeline");

        try (DataInputStream input = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(file)))) {
            int magic = input.readInt();
            if (magic != BinaryWorldFormat.MAGIC) {
                throw new WorldStorageException(
                        "Invalid world save magic 0x" + Integer.toHexString(magic) + " in " + file.toAbsolutePath());
            }
            int formatVersion = input.readInt();
            if (formatVersion != BinaryWorldFormat.FORMAT_VERSION) {
                throw new WorldStorageException(
                        "Unsupported world save format version " + formatVersion + " in " + file.toAbsolutePath()
                                + "; supported version is " + BinaryWorldFormat.FORMAT_VERSION);
            }
            ResourceLocation dimensionId = parseLocation(input.readUTF(), "dimension id", file);
            long seed = input.readLong();
            World world;
            try {
                world = new World(new WorldSettings(dimensionId, seed), registries, events, pipeline);
            } catch (NoSuchElementException missingContent) {
                throw new WorldStorageException(
                        "Save file " + file.toAbsolutePath() + " references unavailable content: "
                                + missingContent.getMessage(),
                        missingContent);
            }
            Registry<Block> blocks = registries.registry(Registries.BLOCK);
            int chunkCount = input.readInt();
            if (chunkCount < 0 || chunkCount > BinaryWorldFormat.MAX_CHUNKS) {
                throw new WorldStorageException(
                        "Invalid chunk count " + chunkCount + " in " + file.toAbsolutePath());
            }
            for (int chunkIndex = 0; chunkIndex < chunkCount; chunkIndex++) {
                int chunkX = input.readInt();
                int chunkZ = input.readInt();
                int sectionCount = input.readInt();
                if (sectionCount != world.sectionCount()) {
                    throw new WorldStorageException(
                            "Chunk (" + chunkX + ", " + chunkZ + ") in " + file.toAbsolutePath() + " has "
                                    + sectionCount + " sections; dimension requires " + world.sectionCount());
                }
                ChunkColumn chunk = new ChunkColumn(chunkX, chunkZ, sectionCount, world.emptyState());
                for (int sectionIndex = 0; sectionIndex < sectionCount; sectionIndex++) {
                    chunk.setSection(sectionIndex, readSection(input, blocks, chunkX, chunkZ, sectionIndex, file));
                }
                try {
                    world.loadChunk(chunk);
                } catch (IllegalArgumentException | IllegalStateException invalidChunk) {
                    throw new WorldStorageException(
                            "Invalid chunk (" + chunkX + ", " + chunkZ + ") in " + file.toAbsolutePath() + ": "
                                    + invalidChunk.getMessage(),
                            invalidChunk);
                }
            }
            readEntities(input, file, world, registries);
            readBlockEntities(input, file, world, registries);
            if (input.read() != -1) {
                throw new WorldStorageException(
                        "Save file " + file.toAbsolutePath() + " contains trailing data after " + chunkCount + " chunks");
            }
            return world;
        } catch (EOFException truncated) {
            throw new WorldStorageException("Unexpected end of world save " + file.toAbsolutePath(), truncated);
        } catch (IOException failure) {
            throw new WorldStorageException("Failed to read world save " + file.toAbsolutePath(), failure);
        }
    }

    private static ChunkSection readSection(
            DataInputStream input,
            Registry<Block> blocks,
            int chunkX,
            int chunkZ,
            int sectionIndex,
            Path file) throws IOException {
        String where = "chunk (" + chunkX + ", " + chunkZ + ") section " + sectionIndex + " in " + file.toAbsolutePath();
        int bitsPerEntry = input.readUnsignedByte();
        if (bitsPerEntry < 1 || bitsPerEntry > ChunkSection.MAX_BITS_PER_ENTRY) {
            throw new WorldStorageException("Invalid bitsPerEntry " + bitsPerEntry + " in " + where);
        }
        int paletteSize = input.readInt();
        int paletteCapacity = 1 << bitsPerEntry;
        if (paletteSize < 1 || paletteSize > paletteCapacity || paletteSize > ChunkSection.VOLUME) {
            throw new WorldStorageException("Invalid palette size " + paletteSize + " in " + where);
        }
        List<BlockState> palette = new ArrayList<>(paletteSize);
        for (int paletteIndex = 0; paletteIndex < paletteSize; paletteIndex++) {
            ResourceLocation blockId = parseLocation(input.readUTF(), "block id", file);
            int variantIndex = input.readInt();
            Block block = blocks.get(blockId).orElseThrow(() -> new WorldStorageException(
                    "Save file references unregistered block '" + blockId + "' in " + where));
            if (variantIndex < 0 || variantIndex >= block.states().size()) {
                throw new WorldStorageException(
                        "Block '" + blockId + "' variant " + variantIndex + " is outside [0, "
                                + block.states().size() + ") in " + where);
            }
            palette.add(block.state(variantIndex));
        }
        int wordCount = input.readInt();
        int valuesPerWord = Long.SIZE / bitsPerEntry;
        int expectedWords = (ChunkSection.VOLUME + valuesPerWord - 1) / valuesPerWord;
        if (wordCount != expectedWords) {
            throw new WorldStorageException(
                    "Packed word count " + wordCount + " does not match expected " + expectedWords + " in " + where);
        }
        long[] packed = new long[wordCount];
        for (int wordIndex = 0; wordIndex < wordCount; wordIndex++) {
            packed[wordIndex] = input.readLong();
        }
        try {
            return ChunkSection.fromPacked(palette, bitsPerEntry, packed);
        } catch (IllegalArgumentException invalid) {
            throw new WorldStorageException("Invalid section data in " + where + ": " + invalid.getMessage(), invalid);
        }
    }

    private record EquipmentEntry(EquipmentSlot slot, ItemStack stack) {
    }

    private static void readEntities(
            DataInputStream input,
            Path file,
            World world,
            RegistryAccess registries) throws IOException {
        Registry<EntityType> entityTypes = registries.registry(Registries.ENTITY_TYPE);
        Registry<MobEffect> effects = registries.registry(Registries.MOB_EFFECT);
        Registry<Item> items = registries.registry(Registries.ITEM);
        int entityCount = input.readInt();
        if (entityCount < 0 || entityCount > BinaryWorldFormat.MAX_ENTITIES) {
            throw new WorldStorageException(
                    "Invalid entity count " + entityCount + " in " + file.toAbsolutePath());
        }
        for (int entityIndex = 0; entityIndex < entityCount; entityIndex++) {
            int id = input.readInt();
            String where = "entity #" + entityIndex + " (id " + id + ") in " + file.toAbsolutePath();
            if (id < 0) {
                throw new WorldStorageException("Negative entity id " + id + " in " + where);
            }
            ResourceLocation typeId = parseLocation(input.readUTF(), "entity type id", file);
            EntityType type = entityTypes.get(typeId).orElseThrow(() -> new WorldStorageException(
                    "Unregistered entity type '" + typeId + "' for " + where));
            Vec3 position = vec(input.readDouble(), input.readDouble(), input.readDouble(), "position", where);
            Vec3 velocity = vec(
                    input.readDouble(), input.readDouble(), input.readDouble(), "velocity", where);
            float yaw = input.readFloat();
            float pitch = input.readFloat();
            if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) {
                throw new WorldStorageException("Non-finite orientation in " + where);
            }
            boolean onGround = input.readBoolean();
            double health = input.readDouble();
            if (!Double.isFinite(health) || health <= 0.0 || health > type.settings().maxHealth()) {
                throw new WorldStorageException(
                        "Invalid health " + health + " for entity type '" + typeId + "' in " + where);
            }

            int effectCount = input.readInt();
            if (effectCount < 0 || effectCount > BinaryWorldFormat.MAX_EFFECTS_PER_ENTITY) {
                throw new WorldStorageException("Invalid effect count " + effectCount + " in " + where);
            }
            List<MobEffect> seenEffects = new ArrayList<>(effectCount);
            List<MobEffectInstance> effectInstances = new ArrayList<>(effectCount);
            for (int effectIndex = 0; effectIndex < effectCount; effectIndex++) {
                ResourceLocation effectId = parseLocation(input.readUTF(), "effect id", file);
                MobEffect effect = effects.get(effectId).orElseThrow(() -> new WorldStorageException(
                        "Unregistered mob effect '" + effectId + "' in " + where));
                if (seenEffects.contains(effect)) {
                    throw new WorldStorageException("Duplicate effect '" + effectId + "' in " + where);
                }
                seenEffects.add(effect);
                int duration = input.readInt();
                int elapsed = input.readInt();
                int amplifier = input.readInt();
                boolean ambient = input.readBoolean();
                boolean showParticles = input.readBoolean();
                try {
                    effectInstances.add(new MobEffectInstance(
                            effect, duration, elapsed, amplifier, ambient, showParticles));
                } catch (IllegalArgumentException invalid) {
                    throw new WorldStorageException(
                            "Invalid effect '" + effectId + "' in " + where + ": " + invalid.getMessage(), invalid);
                }
            }

            int flagCount = input.readInt();
            if (flagCount < 0 || flagCount > BinaryWorldFormat.MAX_FLAGS_PER_ENTITY) {
                throw new WorldStorageException("Invalid visual flag count " + flagCount + " in " + where);
            }
            List<ResourceLocation> flags = new ArrayList<>(flagCount);
            for (int flagIndex = 0; flagIndex < flagCount; flagIndex++) {
                ResourceLocation flag = parseLocation(input.readUTF(), "visual flag", file);
                if (flags.contains(flag)) {
                    throw new WorldStorageException("Duplicate visual flag '" + flag + "' in " + where);
                }
                flags.add(flag);
            }

            int entityKind = input.readUnsignedByte();
            if (entityKind != 0 && entityKind != 1) {
                throw new WorldStorageException("Invalid entity kind " + entityKind + " in " + where);
            }
            ItemStack itemStack = null;
            int itemAge = 0;
            int itemPickupDelay = 0;
            if (entityKind == 1) {
                ResourceLocation itemId = parseLocation(input.readUTF(), "item entity item id", file);
                int count = input.readInt();
                int damage = input.readInt();
                itemAge = input.readInt();
                itemPickupDelay = input.readInt();
                if (itemAge < 0 || itemPickupDelay < 0) {
                    throw new WorldStorageException(
                            "Invalid item entity age or pickup delay in " + where);
                }
                Item item = items.get(itemId).orElseThrow(() -> new WorldStorageException(
                        "Unregistered item '" + itemId + "' for item entity in " + where));
                try {
                    itemStack = ItemStack.of(item, count, damage);
                } catch (IllegalArgumentException invalid) {
                    throw new WorldStorageException(
                            "Invalid item entity stack in " + where + ": " + invalid.getMessage(), invalid);
                }
            }
            int foodLevel = input.readInt();
            float saturation = input.readFloat();
            float exhaustion = input.readFloat();
            int airSupply = input.readInt();
            if (foodLevel < 0 || foodLevel > Entity.MAX_FOOD_LEVEL) {
                throw new WorldStorageException("Invalid food level " + foodLevel + " in " + where);
            }
            if (!Float.isFinite(saturation) || saturation < 0.0f || saturation > Entity.MAX_SATURATION) {
                throw new WorldStorageException("Invalid saturation " + saturation + " in " + where);
            }
            if (!Float.isFinite(exhaustion) || exhaustion < 0.0f) {
                throw new WorldStorageException("Invalid exhaustion " + exhaustion + " in " + where);
            }
            if (airSupply < 0 || airSupply > Entity.MAX_AIR_SUPPLY) {
                throw new WorldStorageException("Invalid air supply " + airSupply + " in " + where);
            }
            int equipmentCount = input.readInt();
            if (equipmentCount < 0 || equipmentCount > EquipmentSlot.values().length) {
                throw new WorldStorageException("Invalid equipment count " + equipmentCount + " in " + where);
            }
            List<EquipmentEntry> equipmentEntries = new ArrayList<>(equipmentCount);
            boolean[] seenSlots = new boolean[EquipmentSlot.values().length];
            for (int equipmentIndex = 0; equipmentIndex < equipmentCount; equipmentIndex++) {
                String slotName = input.readUTF();
                EquipmentSlot slot;
                try {
                    slot = EquipmentSlot.parse(slotName);
                } catch (IllegalArgumentException invalid) {
                    throw new WorldStorageException(
                            "Invalid equipment slot '" + slotName + "' in " + where, invalid);
                }
                if (seenSlots[slot.ordinal()]) {
                    throw new WorldStorageException("Duplicate equipment slot " + slot + " in " + where);
                }
                seenSlots[slot.ordinal()] = true;
                ResourceLocation itemId = parseLocation(input.readUTF(), "equipment item id", file);
                int count = input.readInt();
                int damage = input.readInt();
                Item item = items.get(itemId).orElseThrow(() -> new WorldStorageException(
                        "Unregistered equipment item '" + itemId + "' in " + where));
                ItemStack stack;
                try {
                    stack = ItemStack.of(item, count, damage);
                } catch (IllegalArgumentException invalid) {
                    throw new WorldStorageException(
                            "Invalid equipment stack in " + where + ": " + invalid.getMessage(), invalid);
                }
                if (!Equipment.canEquip(world, slot, stack)) {
                    throw new WorldStorageException(
                            "Item '" + itemId + "' is not allowed in equipment slot " + slot + " in " + where);
                }
                equipmentEntries.add(new EquipmentEntry(slot, stack));
            }

            Entity entity;
            if (entityKind == 1) {
                ItemEntity itemEntity = new ItemEntity(id, type, position, itemStack, itemPickupDelay);
                itemEntity.setAge(itemAge);
                entity = itemEntity;
            } else {
                entity = new Entity(id, type, position);
            }
            entity.setVelocity(velocity);
            entity.setYaw(yaw);
            entity.setPitch(pitch);
            entity.setOnGround(onGround);
            entity.setHealth(health);
            for (MobEffectInstance instance : effectInstances) {
                EffectRuntime.restore(entity, instance);
            }
            for (ResourceLocation flag : flags) {
                entity.setVisualFlag(flag, true);
            }
            entity.setFoodLevel(foodLevel);
            entity.setSaturation(saturation);
            entity.setExhaustion(exhaustion);
            entity.setAirSupply(airSupply);
            for (EquipmentEntry entry : equipmentEntries) {
                entity.setEquipment(entry.slot(), entry.stack());
            }
            try {
                world.loadEntity(entity);
            } catch (IllegalStateException | ArithmeticException invalid) {
                throw new WorldStorageException("Invalid entity in " + where + ": " + invalid.getMessage(), invalid);
            }
        }
    }

    private static void readBlockEntities(
            DataInputStream input,
            Path file,
            World world,
            RegistryAccess registries) throws IOException {
        Registry<BlockEntityType> blockEntityTypes = registries.registry(Registries.BLOCK_ENTITY_TYPE);
        Registry<Item> items = registries.registry(Registries.ITEM);
        int blockEntityCount = input.readInt();
        if (blockEntityCount < 0 || blockEntityCount > BinaryWorldFormat.MAX_BLOCK_ENTITIES) {
            throw new WorldStorageException(
                    "Invalid block entity count " + blockEntityCount + " in " + file.toAbsolutePath());
        }
        for (int blockEntityIndex = 0; blockEntityIndex < blockEntityCount; blockEntityIndex++) {
            int x = input.readInt();
            int y = input.readInt();
            int z = input.readInt();
            ResourceLocation typeId = parseLocation(input.readUTF(), "block entity type id", file);
            String where = "block entity at (" + x + ", " + y + ", " + z + ") type '" + typeId
                    + "' in " + file.toAbsolutePath();
            BlockPos position = new BlockPos(x, y, z);
            if (!world.containsY(y)) {
                throw new WorldStorageException("Position Y outside world bounds in " + where);
            }
            if (!world.isChunkLoaded(Math.floorDiv(x, 16), Math.floorDiv(z, 16))) {
                throw new WorldStorageException("Chunk is not loaded in " + where);
            }
            BlockState blockState = world.getLoadedBlockState(position).orElseThrow(() ->
                    new WorldStorageException("Missing block state in " + where));
            BlockEntityType type = blockEntityTypes.get(typeId).orElseThrow(() -> new WorldStorageException(
                    "Unregistered block entity type '" + typeId + "' in " + where));
            if (blockState.block().settings().blockEntityType().isPresent()
                    && !blockState.block().settings().blockEntityType().get().equals(typeId)) {
                throw new WorldStorageException(
                        "Block declares block entity type '"
                                + blockState.block().settings().blockEntityType().get()
                                + "' which does not match '" + typeId + "' in " + where);
            }
            int kind = input.readUnsignedByte();
            if (kind > 2) {
                throw new WorldStorageException("Invalid block entity kind " + kind + " in " + where);
            }
            BlockEntity blockEntity;
            try {
                blockEntity = switch (kind) {
                    case 1 -> new ChestBlockEntity(type, position);
                    case 2 -> new FurnaceBlockEntity(type, position);
                    default -> world.instantiateBlockEntity(type, position);
                };
            } catch (IllegalArgumentException | IllegalStateException invalid) {
                throw new WorldStorageException(
                        "Invalid block entity in " + where + ": " + invalid.getMessage(), invalid);
            }

            int dataCount = input.readInt();
            if (dataCount < 0 || dataCount > BlockEntity.MAX_DATA_ENTRIES) {
                throw new WorldStorageException("Invalid data entry count " + dataCount + " in " + where);
            }
            for (int dataIndex = 0; dataIndex < dataCount; dataIndex++) {
                String key = input.readUTF();
                try {
                    BlockEntity.validateKey(key);
                } catch (IllegalArgumentException invalid) {
                    throw new WorldStorageException("Invalid data key in " + where + ": " + invalid.getMessage(), invalid);
                }
                if (blockEntity.data(key).isPresent()) {
                    throw new WorldStorageException("Duplicate data key '" + key + "' in " + where);
                }
                blockEntity.putData(key, DataTagCodec.read(input, key, where));
            }

            int slotCount = input.readInt();
            int expectedSlots = type.settings().inventorySlots();
            if (slotCount != expectedSlots) {
                throw new WorldStorageException(
                        "Inventory slot count " + slotCount + " does not match block entity type slot count "
                                + expectedSlots + " in " + where);
            }
            for (int slot = 0; slot < slotCount; slot++) {
                boolean present = input.readBoolean();
                if (!present) {
                    continue;
                }
                int slotIndex = slot;
                ResourceLocation itemId = parseLocation(input.readUTF(), "item id", file);
                int count = input.readInt();
                int damage = input.readInt();
                Item item = items.get(itemId).orElseThrow(() -> new WorldStorageException(
                        "Unregistered item '" + itemId + "' in inventory slot " + slotIndex + " of " + where));
                try {
                    blockEntity.inventoryOrThrow().setStack(slot, ItemStack.of(item, count, damage));
                } catch (IllegalArgumentException invalid) {
                    throw new WorldStorageException(
                            "Invalid item stack in slot " + slotIndex + " of " + where + ": " + invalid.getMessage(),
                            invalid);
                }
            }
            try {
                world.setBlockEntity(blockEntity);
            } catch (IllegalArgumentException | IllegalStateException invalid) {
                throw new WorldStorageException("Invalid block entity in " + where + ": " + invalid.getMessage(), invalid);
            }
        }
    }

    private static Vec3 vec(double x, double y, double z, String role, String where) {
        try {
            return new Vec3(x, y, z);
        } catch (IllegalArgumentException invalid) {
            throw new WorldStorageException("Invalid " + role + " in " + where + ": " + invalid.getMessage(), invalid);
        }
    }

    private static ResourceLocation parseLocation(String text, String role, Path file) {
        try {
            return ResourceLocation.parse(text);
        } catch (IllegalArgumentException invalid) {
            throw new WorldStorageException(
                    "Invalid " + role + " '" + text + "' in " + file.toAbsolutePath() + ": " + invalid.getMessage(),
                    invalid);
        }
    }
}
