package dev.modvoxel.loader;

import dev.modvoxel.api.mod.ModDependency;
import dev.modvoxel.api.mod.ModDescriptor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * 验证模组依赖性并计算确定性初始化顺序。
 *
 * <p>对于重复 ID、缺少所需依赖项、版本不匹配（对于必需依赖项和当前可选依赖项）和依赖项循环，解决方案会快速失败。由此产生的顺序将每个依赖项置于其依赖项之前；关系被模组 id 打破。</p>
 */
public final class ModResolver {

    private enum Visit {
        UNVISITED,
        VISITING,
        VISITED
    }

    /**
     * 解决发现的模组。
     *
     * @param discovered 以任意顺序发现模组来源
     * @return 模组按照初始化顺序，依赖关系优先
     * @throws ModResolutionException 如果发现为空或依赖项解析失败
     */
    public List<ModSource> resolve(Collection<ModSource> discovered) {
        Objects.requireNonNull(discovered, "discovered");
        if (discovered.isEmpty()) {
            throw new ModResolutionException("No mods were discovered");
        }

        List<ModSource> sortedSources = new ArrayList<>(discovered);
        sortedSources.sort((left, right) -> left.descriptor().id().compareTo(right.descriptor().id()));
        Map<String, ModSource> byId = new TreeMap<>();
        for (ModSource source : sortedSources) {
            ModSource previous = byId.putIfAbsent(source.descriptor().id(), source);
            if (previous != null) {
                throw new ModResolutionException(
                        "Duplicate mod id '" + source.descriptor().id() + "' provided by "
                                + previous.origin() + " and " + source.origin());
            }
        }

        for (ModSource source : byId.values()) {
            validateDependencies(source, byId);
        }

        Map<String, Visit> visits = new HashMap<>();
        Deque<String> path = new ArrayDeque<>();
        List<ModSource> ordered = new ArrayList<>(byId.size());
        for (String id : byId.keySet()) {
            visit(id, byId, visits, path, ordered);
        }
        return List.copyOf(ordered);
    }

    private static void validateDependencies(ModSource source, Map<String, ModSource> byId) {
        ModDescriptor descriptor = source.descriptor();
        for (ModDependency dependency : descriptor.dependencies()) {
            ModSource target = byId.get(dependency.modId());
            if (target == null) {
                throw new ModResolutionException(
                        "Mod '" + descriptor.id() + "' (" + source.origin() + ") requires missing dependency '"
                                + dependency.modId() + "' " + dependency.constraint());
            }
            requireVersion(descriptor.id(), dependency, target, "requires");
        }
        for (ModDependency dependency : descriptor.optionalDependencies()) {
            ModSource target = byId.get(dependency.modId());
            if (target != null) {
                requireVersion(descriptor.id(), dependency, target, "has incompatible optional dependency");
            }
        }
    }

    private static void requireVersion(String ownerId, ModDependency dependency, ModSource target, String verb) {
        if (!dependency.constraint().test(target.descriptor().version())) {
            throw new ModResolutionException(
                    "Mod '" + ownerId + "' " + verb + " '" + dependency.modId() + "' " + dependency.constraint()
                            + ", but " + target.origin() + " provides version " + target.descriptor().version());
        }
    }

    private static void visit(
            String id,
            Map<String, ModSource> byId,
            Map<String, Visit> visits,
            Deque<String> path,
            List<ModSource> ordered) {
        Visit state = visits.getOrDefault(id, Visit.UNVISITED);
        if (state == Visit.VISITED) {
            return;
        }
        if (state == Visit.VISITING) {
            List<String> cycle = new ArrayList<>();
            boolean inCycle = false;
            for (String node : path) {
                if (node.equals(id)) {
                    inCycle = true;
                }
                if (inCycle) {
                    cycle.add(node);
                }
            }
            cycle.add(id);
            throw new ModResolutionException("Mod dependency cycle detected: " + String.join(" -> ", cycle));
        }

        visits.put(id, Visit.VISITING);
        path.addLast(id);
        ModSource source = byId.get(id);
        Set<String> dependencyIds = new TreeSet<>();
        for (ModDependency dependency : source.descriptor().dependencies()) {
            dependencyIds.add(dependency.modId());
        }
        for (ModDependency dependency : source.descriptor().optionalDependencies()) {
            if (byId.containsKey(dependency.modId())) {
                dependencyIds.add(dependency.modId());
            }
        }
        for (String dependencyId : dependencyIds) {
            visit(dependencyId, byId, visits, path, ordered);
        }
        path.removeLast();
        visits.put(id, Visit.VISITED);
        ordered.add(source);
    }
}
