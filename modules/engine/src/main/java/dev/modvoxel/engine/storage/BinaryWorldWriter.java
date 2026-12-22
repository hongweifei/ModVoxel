package dev.modvoxel.engine.storage;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockEntityType;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.DataComponentCodec;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.EquipmentSlot;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.content.MobEffect;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.DataTag;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityInventoryHolder;
import dev.modvoxel.engine.entity.ItemEntity;
import dev.modvoxel.engine.block.DataTag;
import dev.modvoxel.engine.entity.MobEffectInstance;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.ChunkColumn;
import dev.modvoxel.engine.world.ChunkSection;
import dev.modvoxel.engine.world.World;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 当前 MVXW 版本 4 世界格式的确定性序列化器。
 *
 * <p>{@link BinaryWorldStorage} 的引擎内部合作者。区块、实体和方块实体以稳定的排序顺序写入，因此等于世界会生成字节相同的文件。</p>
 */
final class BinaryWorldWriter {

    private BinaryWorldWriter() {
    }

    static void save(World world, Path file) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(file, "file");
        List<ChunkColumn> chunks = new ArrayList<>(world.loadedChunks());
        chunks.sort(Comparator
                .comparingInt(ChunkColumn::chunkX)
                .thenComparingInt(ChunkColumn::chunkZ));
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        Registry<EntityType> entityTypes = world.registries().registry(Registries.ENTITY_TYPE);
        Registry<MobEffect> effects = world.registries().registry(Registries.MOB_EFFECT);
        Registry<BlockEntityType> blockEntityTypes = world.registries().registry(Registries.BLOCK_ENTITY_TYPE);
        Registry<Item> items = world.registries().registry(Registries.ITEM);

        List<Entity> entities = new ArrayList<>(world.entities());
        entities.sort(Comparator.comparingInt(Entity::id));
        List<BlockEntity> blockEntities = new ArrayList<>(world.blockEntities());
        blockEntities.sort(Comparator
                .comparingInt((BlockEntity blockEntity) -> blockEntity.position().x())
                .thenComparingInt(blockEntity -> blockEntity.position().y())
                .thenComparingInt(blockEntity -> blockEntity.position().z()));

        if (entities.size() > BinaryWorldFormat.MAX_ENTITIES) {
            throw new WorldStorageException(
                    "Cannot save more than " + BinaryWorldFormat.MAX_ENTITIES + " entities");
        }
        if (blockEntities.size() > BinaryWorldFormat.MAX_BLOCK_ENTITIES) {
            throw new WorldStorageException(
                    "Cannot save more than " + BinaryWorldFormat.MAX_BLOCK_ENTITIES + " block entities");
        }

        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException failure) {
                throw new WorldStorageException("Failed to create save directory " + parent, failure);
            }
        }
        try (DataOutputStream output = new DataOutputStream(
                new BufferedOutputStream(Files.newOutputStream(file)))) {
            output.writeInt(BinaryWorldFormat.MAGIC);
            output.writeInt(BinaryWorldFormat.FORMAT_VERSION);
            output.writeUTF(world.settings().dimensionId().toString());
            output.writeLong(world.settings().seed());
            output.writeLong(world.timeOfDay());
            output.writeByte(world.weather().ordinal());
            output.writeInt(world.weatherTicksRemaining());
            Map<String, String> rules = new java.util.TreeMap<>(world.gameRules().snapshot());
            if (rules.size() > BinaryWorldFormat.MAX_GAME_RULES) {
                throw new WorldStorageException("Too many game rules: " + rules.size());
            }
            output.writeInt(rules.size());
            for (Map.Entry<String, String> rule : rules.entrySet()) {
                output.writeUTF(rule.getKey());
                output.writeUTF(rule.getValue());
            }
            output.writeInt(chunks.size());
            for (ChunkColumn chunk : chunks) {
                output.writeInt(chunk.chunkX());
                output.writeInt(chunk.chunkZ());
                output.writeInt(chunk.sectionCount());
                for (int sectionIndex = 0; sectionIndex < chunk.sectionCount(); sectionIndex++) {
                    writeSection(output, blocks, chunk.section(sectionIndex));
                }
            }
            writeEntities(output, entities, entityTypes, effects, items);
            writeBlockEntities(output, blockEntities, blockEntityTypes, items);
            writePersistentData(output, world);
        } catch (IOException failure) {
            throw new WorldStorageException("Failed to write world to " + file.toAbsolutePath(), failure);
        }
    }

    private static void writeSection(DataOutputStream output, Registry<Block> blocks, ChunkSection section)
            throws IOException {
        List<BlockState> palette = section.palette();
        long[] packed = section.copyPackedData();
        output.writeByte(section.bitsPerEntry());
        output.writeInt(palette.size());
        for (BlockState state : palette) {
            RegistryKey<Block> key = blocks.keyOf(state.block()).orElseThrow(() -> new WorldStorageException(
                    "Cannot save block state: its block is not registered in '" + Registries.BLOCK.id() + "'"));
            output.writeUTF(key.location().toString());
            output.writeInt(state.variantIndex());
        }
        output.writeInt(packed.length);
        for (long word : packed) {
            output.writeLong(word);
        }
    }

    private static void writeEntities(
            DataOutputStream output,
            List<Entity> entities,
            Registry<EntityType> entityTypes,
            Registry<MobEffect> effects,
            Registry<Item> items) throws IOException {
        output.writeInt(entities.size());
        for (Entity entity : entities) {
            if (entity.isDead()) {
                throw new WorldStorageException("Cannot save dead entity id " + entity.id());
            }
            RegistryKey<EntityType> typeKey = entityTypes.keyOf(entity.type()).orElseThrow(() ->
                    new WorldStorageException("Cannot save entity id " + entity.id()
                            + ": its type is not registered in '" + Registries.ENTITY_TYPE.id() + "'"));
            output.writeInt(entity.id());
            output.writeUTF(typeKey.location().toString());
            Vec3 position = entity.position();
            output.writeDouble(position.x());
            output.writeDouble(position.y());
            output.writeDouble(position.z());
            Vec3 velocity = entity.velocity();
            output.writeDouble(velocity.x());
            output.writeDouble(velocity.y());
            output.writeDouble(velocity.z());
            output.writeFloat(entity.yaw());
            output.writeFloat(entity.pitch());
            output.writeBoolean(entity.isOnGround());
            output.writeDouble(entity.health());

            List<MobEffectInstance> effectInstances = new ArrayList<>(entity.effects());
            effectInstances.sort(Comparator.comparing(instance -> effectLocation(entity, effects, instance)));
            output.writeInt(effectInstances.size());
            for (MobEffectInstance instance : effectInstances) {
                RegistryKey<MobEffect> key = effects.keyOf(instance.effect()).orElseThrow(() ->
                        new WorldStorageException("Cannot save entity id " + entity.id()
                                + ": its effect is not registered in '" + Registries.MOB_EFFECT.id() + "'"));
                output.writeUTF(key.location().toString());
                output.writeInt(instance.durationTicks());
                output.writeInt(instance.elapsedTicks());
                output.writeInt(instance.amplifier());
                output.writeBoolean(instance.ambient());
                output.writeBoolean(instance.showParticles());
            }

            List<String> flags = new ArrayList<>();
            for (ResourceLocation flag : entity.visualFlags()) {
                flags.add(flag.toString());
            }
            flags.sort(Comparator.naturalOrder());
            output.writeInt(flags.size());
            for (String flag : flags) {
                output.writeUTF(flag);
            }

            // 当前实体布局：0 普通、1 物品、3 带库存载具（2 保留为无效种类）。
            EntityInventoryHolder inventoryHolder = entity instanceof EntityInventoryHolder holder
                    && holder.hasInventory() ? holder : null;
            int entityKind = entity instanceof ItemEntity ? 1 : (inventoryHolder != null ? 3 : 0);
            output.writeByte(entityKind);
            if (entityKind == 1) {
                ItemEntity itemEntity = (ItemEntity) entity;
                writeStack(output, itemEntity.stack(), items, "item entity id " + entity.id());
                output.writeInt(itemEntity.age());
                output.writeInt(itemEntity.pickupDelay());
            } else if (entityKind == 3) {
                Inventory inventory = inventoryHolder.inventory();
                output.writeInt(inventory.size());
                for (int slot = 0; slot < inventory.size(); slot++) {
                    ItemStack stack = inventory.getStack(slot);
                    output.writeBoolean(!stack.isEmpty());
                    if (!stack.isEmpty()) {
                        writeStack(output, stack, items,
                                "entity id " + entity.id() + " inventory slot " + slot);
                    }
                }
            }
            output.writeInt(entity.foodLevel());
            output.writeFloat(entity.saturation());
            output.writeFloat(entity.exhaustion());
            output.writeInt(entity.airSupply());

            int equipmentCount = 0;
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (!entity.equipment(slot).isEmpty()) {
                    equipmentCount++;
                }
            }
            output.writeInt(equipmentCount);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack stack = entity.equipment(slot);
                if (stack.isEmpty()) {
                    continue;
                }
                output.writeUTF(slot.name());
                writeStack(output, stack, items, "entity id " + entity.id() + " equipment slot " + slot);
            }

            output.writeInt(entity.targetEntityId());
            Map<String, DataTag> data = entity.dataSnapshot();
            List<String> dataKeys = new ArrayList<>(data.keySet());
            dataKeys.sort(Comparator.naturalOrder());
            output.writeInt(dataKeys.size());
            String where = "Entity id " + entity.id();
            for (String key : dataKeys) {
                output.writeUTF(key);
                DataTagCodec.write(output, data.get(key), key, where);
            }
        }
    }

    private static String effectLocation(
            Entity entity, Registry<MobEffect> effects, MobEffectInstance instance) {
        return effects.keyOf(instance.effect())
                .orElseThrow(() -> new WorldStorageException("Cannot save entity id " + entity.id()
                        + ": its effect is not registered in '" + Registries.MOB_EFFECT.id() + "'"))
                .location()
                .toString();
    }

    private static void writePersistentData(DataOutputStream output, World world) throws IOException {
        Map<String, DataTag> data = new java.util.TreeMap<>(world.persistentDataSnapshot());
        if (data.size() > BinaryWorldFormat.MAX_WORLD_DATA_ENTRIES) {
            throw new WorldStorageException(
                    "Too many persistent world data entries: " + data.size());
        }
        output.writeInt(data.size());
        for (Map.Entry<String, DataTag> entry : data.entrySet()) {
            String key = entry.getKey();
            Entity.validateDataKey(key);
            output.writeUTF(key);
            DataTagCodec.write(output, entry.getValue(), key, "world persistent data");
        }
    }

    private static void writeBlockEntities(
            DataOutputStream output,
            List<BlockEntity> blockEntities,
            Registry<BlockEntityType> blockEntityTypes,
            Registry<Item> items) throws IOException {
        output.writeInt(blockEntities.size());
        for (BlockEntity blockEntity : blockEntities) {
            RegistryKey<BlockEntityType> typeKey = blockEntityTypes.keyOf(blockEntity.type()).orElseThrow(() ->
                    new WorldStorageException("Cannot save block entity at " + blockEntity.position()
                            + ": its type is not registered in '" + Registries.BLOCK_ENTITY_TYPE.id() + "'"));
            output.writeInt(blockEntity.position().x());
            output.writeInt(blockEntity.position().y());
            output.writeInt(blockEntity.position().z());
            output.writeUTF(typeKey.location().toString());
            output.writeByte(blockEntity.persistenceKind());

            Map<String, DataTag> dataSnapshot = blockEntity.dataSnapshot();
            List<String> keys = new ArrayList<>(dataSnapshot.keySet());
            keys.sort(Comparator.naturalOrder());
            output.writeInt(keys.size());
            for (String key : keys) {
                output.writeUTF(key);
                DataTagCodec.write(output, dataSnapshot.get(key), key, blockEntity.position());
            }

            if (blockEntity.inventory().isPresent()) {
                var inventory = blockEntity.inventory().get();
                output.writeInt(inventory.size());
                for (int slot = 0; slot < inventory.size(); slot++) {
                    int slotIndex = slot;
                    ItemStack stack = inventory.getStack(slot);
                    if (stack.isEmpty()) {
                        output.writeBoolean(false);
                        continue;
                    }
                    output.writeBoolean(true);
                    writeStack(output, stack, items,
                            "block entity at " + blockEntity.position() + " slot " + slotIndex);
                }
            } else {
                output.writeInt(0);
            }
        }
    }

    private static void writeStack(
            DataOutputStream output, ItemStack stack, Registry<Item> items, String context)
            throws IOException {
        RegistryKey<Item> itemKey = items.keyOf(stack.item()).orElseThrow(() ->
                new WorldStorageException("Cannot save " + context
                        + ": its item is not registered in '" + Registries.ITEM.id() + "'"));
        output.writeUTF(itemKey.location().toString());
        output.writeInt(stack.count());
        byte[] components;
        try {
            components = DataComponentCodec.encode(stack.components());
        } catch (IllegalArgumentException invalid) {
            throw new WorldStorageException(
                    "Cannot save " + context + " data components: " + invalid.getMessage(), invalid);
        }
        output.writeInt(components.length);
        output.write(components);
    }
}
