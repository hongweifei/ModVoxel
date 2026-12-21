package dev.modvoxel.api.registry;

import dev.modvoxel.api.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.LinkedHashSet;

/**
 * {@link RegistryAccess} 的默认可变前冻结实现。
 *
 * <p>所有变异方法都是同步的。{@link #freeze()} 返回后，注册表集及其标签拒绝进一步的突变，并且对于并发读取是安全的。</p>
 */
public final class GameRegistry implements RegistryAccess {

    private final Map<ResourceLocation, Registry<?>> registriesById = new LinkedHashMap<>();
    private final TagRegistry tags = new TagRegistry();
    private volatile boolean frozen;

    @Override
    public synchronized <T> Registry<T> registry(RegistryType<T> type) {
        Objects.requireNonNull(type, "type");
        Registry<?> existing = registriesById.get(type.id());
        if (existing != null) {
            if (existing.type() != type) {
                throw new IllegalArgumentException(
                        "Registry type id '" + type.id()
                                + "' is already bound to a different RegistryType token");
            }
            return castRegistry(existing, type);
        }
        Registry<T> created = new Registry<>(type);
        if (!frozen) {
            registriesById.put(type.id(), created);
        }
        return created;
    }

    @Override
    public synchronized <T> RegistryKey<T> register(RegistryType<T> type, ResourceLocation location, T value) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(value, "value");
        if (frozen) {
            throw new RegistryFrozenException(
                    "Cannot register '" + location + "' in '" + type.id() + "': registries are frozen");
        }
        Registry<T> registry = registry(type);
        registry.put(location, value);
        return registry.keyOfOrThrow(value);
    }

    @Override
    public TagRegistry tags() {
        return tags;
    }

    @Override
    public boolean isFrozen() {
        return frozen;
    }

    /**
     * 冻结每个注册表和标签存储。幂等。在此调用之后，不能通过此实例添加新的注册表、条目或标签绑定。
     */
    public synchronized void freeze() {
        if (frozen) {
            return;
        }
        tags.validateMembers(type -> registriesById.get(type.id()));
        tags.freeze();
        frozen = true;
    }

    /** 返回创建的注册表类型的不可修改的快照（有用的诊断）。 */
    public synchronized Set<ResourceLocation> registryIds() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(registriesById.keySet()));
    }

    @SuppressWarnings("unchecked")
    private static <T> Registry<T> castRegistry(Registry<?> registry, RegistryType<T> type) {
        return (Registry<T>) registry;
    }
}
