package dev.modvoxel.api.registry;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 冻结前可变的标签集合。标签成员资格用 {@link RegistryKey} 值表示，因此标签绑定不能默默地混合注册表类型。
 *
 * <p>标签在模组初始化期间通过 {@code RegistryAccess.tags()} 进行绑定，并在所属的 {@link GameRegistry} 被冻结时变得不可变。</p>
 */
public final class TagRegistry {

    private final Map<TagKey<?>, LinkedHashSet<RegistryKey<?>>> tags = new LinkedHashMap<>();
    private boolean frozen;

    /** 如果标签存储被冻结，则返回 true。 */
    public synchronized boolean isFrozen() {
        return frozen;
    }

    /**
     * 将一名成员添加到标签，并根据需要创建标签。
     *
     * @throws RegistryFrozenException 如果标签存储被冻结
     * @throws IllegalArgumentException 如果该成员属于不同的注册表类型
     */
    public synchronized <T> void bind(TagKey<T> tag, RegistryKey<T> member) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(member, "member");
        if (frozen) {
            throw new RegistryFrozenException("Cannot bind tag '" + tag + "': registries are frozen");
        }
        if (!tag.registry().equals(member.registry())) {
            throw new IllegalArgumentException(
                    "Tag '" + tag + "' targets registry '" + tag.registry().id()
                            + "' but member '" + member + "' belongs to '" + member.registry().id() + "'");
        }
        tags.computeIfAbsent(tag, ignored -> new LinkedHashSet<>()).add(member);
    }

    /** 将每个成员添加到标签，验证所有成员都属于该标签的注册表。 */
    public synchronized <T> void bindAll(TagKey<T> tag, Collection<RegistryKey<T>> members) {
        Objects.requireNonNull(members, "members");
        for (RegistryKey<T> member : members) {
            bind(tag, member);
        }
    }

    /** 如果成员在标签中，则返回 true。两个参数必须针对相同的注册表类型。 */
    public synchronized <T> boolean isTagged(TagKey<T> tag, RegistryKey<T> member) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(member, "member");
        if (!tag.registry().equals(member.registry())) {
            throw new IllegalArgumentException(
                    "Tag '" + tag + "' and member '" + member + "' target different registry types");
        }
        Set<RegistryKey<?>> members = tags.get(tag);
        return members != null && members.contains(member);
    }

    /** 按插入顺序返回标签成员的不可变快照。 */
    public synchronized <T> Set<RegistryKey<T>> members(TagKey<T> tag) {
        Objects.requireNonNull(tag, "tag");
        LinkedHashSet<RegistryKey<?>> members = tags.get(tag);
        if (members == null || members.isEmpty()) {
            return Collections.emptySet();
        }
        LinkedHashSet<RegistryKey<T>> result = new LinkedHashSet<>();
        for (RegistryKey<?> member : members) {
            result.add(new RegistryKey<>(tag.registry(), member.location()));
        }
        return Collections.unmodifiableSet(result);
    }

    /**
     * 通过键返回标签查找，而不抛出丢失的标签。
     */
    public synchronized <T> Optional<Set<RegistryKey<T>>> lookup(TagKey<T> tag) {
        Objects.requireNonNull(tag, "tag");
        if (!tags.containsKey(tag)) {
            return Optional.empty();
        }
        return Optional.of(members(tag));
    }

    /**
     * 验证每个绑定标签成员是否存在于相应的注册表中。在冻结变得可见之前由 {@link GameRegistry#freeze()} 调用。
     */
    synchronized void validateMembers(java.util.function.Function<RegistryType<?>, Registry<?>> lookup) {
        for (Map.Entry<TagKey<?>, LinkedHashSet<RegistryKey<?>>> entry : tags.entrySet()) {
            TagKey<?> tag = entry.getKey();
            for (RegistryKey<?> member : entry.getValue()) {
                Registry<?> registry = lookup.apply(member.registry());
                if (registry == null || !registry.contains(member.location())) {
                    throw new IllegalStateException(
                            "Tag '" + tag + "' references unregistered entry '" + member + "'");
                }
            }
        }
    }

    /** 冻结该标签存储；进一步的绑定失败。幂等。 */
    public synchronized void freeze() {
        frozen = true;
    }
}
