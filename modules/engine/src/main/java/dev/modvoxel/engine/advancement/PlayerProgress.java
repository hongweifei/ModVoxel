package dev.modvoxel.engine.advancement;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.gameplay.Advancement;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * 一个玩家的可持久化进度状态：记录每个进度各条件的累计次数和已解锁状态。
 */
public final class PlayerProgress {

    private final LinkedHashMap<ResourceLocation, LinkedHashMap<String, Integer>> criteria = new LinkedHashMap<>();
    private final LinkedHashSet<ResourceLocation> completed = new LinkedHashSet<>();

    /** 返回条件累计次数；未记录时为 0。 */
    public int criterionCount(ResourceLocation advancementId, String criterion) {
        Objects.requireNonNull(advancementId, "advancementId");
        Objects.requireNonNull(criterion, "criterion");
        LinkedHashMap<String, Integer> map = criteria.get(advancementId);
        return map == null ? 0 : map.getOrDefault(criterion, 0);
    }

    public boolean isCompleted(ResourceLocation advancementId) {
        Objects.requireNonNull(advancementId, "advancementId");
        return completed.contains(advancementId);
    }

    public Set<ResourceLocation> completed() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(completed));
    }

    Map<ResourceLocation, LinkedHashMap<String, Integer>> criteriaForWrite() {
        Map<ResourceLocation, LinkedHashMap<String, Integer>> copy = new TreeMap<>();
        for (Map.Entry<ResourceLocation, LinkedHashMap<String, Integer>> entry : criteria.entrySet()) {
            copy.put(entry.getKey(), new LinkedHashMap<>(entry.getValue()));
        }
        return copy;
    }

    void setCriterionCount(ResourceLocation advancementId, String criterion, int count) {
        criteria.computeIfAbsent(advancementId, ignored -> new LinkedHashMap<>()).put(criterion, count);
    }

    void clearAdvancement(ResourceLocation advancementId) {
        criteria.remove(advancementId);
        completed.remove(advancementId);
    }

    void markCompleted(ResourceLocation advancementId) {
        completed.add(advancementId);
    }

    void unmarkCompleted(ResourceLocation advancementId) {
        completed.remove(advancementId);
    }

    /** 生成可序列化的完整快照：已解锁集合 + 每个进度的条件累计计数。 */
    public Snapshot snapshot() {
        Map<ResourceLocation, Map<String, Integer>> criteriaCopy = new TreeMap<>();
        for (Map.Entry<ResourceLocation, LinkedHashMap<String, Integer>> entry : criteria.entrySet()) {
            criteriaCopy.put(entry.getKey(), Collections.unmodifiableMap(new LinkedHashMap<>(entry.getValue())));
        }
        return new Snapshot(Collections.unmodifiableSet(new LinkedHashSet<>(completed)),
                Collections.unmodifiableMap(criteriaCopy));
    }

    public record Snapshot(Set<ResourceLocation> completed, Map<ResourceLocation, Map<String, Integer>> criteria) {
        public Snapshot {
            completed = Collections.unmodifiableSet(new LinkedHashSet<>(Objects.requireNonNull(completed, "completed")));
            Map<ResourceLocation, Map<String, Integer>> copy = new TreeMap<>();
            for (Map.Entry<ResourceLocation, Map<String, Integer>> entry : Objects.requireNonNull(criteria, "criteria").entrySet()) {
                copy.put(Objects.requireNonNull(entry.getKey(), "criteria key"),
                        Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(entry.getValue(), "criteria value"))));
            }
            criteria = Collections.unmodifiableMap(copy);
        }
    }

    /** 从快照恢复；未知进度或未知条件由调用者通过 {@link AdvancementManager#restore} 严格校验。 */
    public void load(Snapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        criteria.clear();
        completed.clear();
        for (Map.Entry<ResourceLocation, Map<String, Integer>> entry : snapshot.criteria().entrySet()) {
            LinkedHashMap<String, Integer> map = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> criterion : entry.getValue().entrySet()) {
                if (criterion.getKey() == null || criterion.getValue() == null || criterion.getValue() < 0) {
                    throw new IllegalArgumentException("Invalid advancement criterion progress");
                }
                map.put(criterion.getKey(), criterion.getValue());
            }
            criteria.put(entry.getKey(), map);
        }
        completed.addAll(snapshot.completed());
    }

    public void clear() {
        criteria.clear();
        completed.clear();
    }

    public boolean isEmpty() {
        return criteria.isEmpty() && completed.isEmpty();
    }
}
