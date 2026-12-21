package dev.modvoxel.engine.advancement;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.gameplay.Advancement;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.resource.ResourceManager;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 不可变的进度定义集合，负责严格校验父进度、条件目标、奖励物品并驱动玩家条件判定。
 *
 * <p>触发接口按条件累计次数；当某个进度的全部条件满足且父进度已解锁时解锁该进度。
 * 奖励（物品与经验）由调用者通过 {@link #grantRewards} 放入玩家库存并反馈。</p>
 */
public final class AdvancementManager {

    private final Map<ResourceLocation, Advancement> advancements;
    private final Map<ResourceLocation, List<Advancement>> children;

    public AdvancementManager(RegistryAccess registries, Collection<Advancement> definitions) {
        Objects.requireNonNull(registries, "registries");
        Objects.requireNonNull(definitions, "definitions");
        this.advancements = validate(registries, definitions);
        Map<ResourceLocation, List<Advancement>> childMap = new LinkedHashMap<>();
        for (Advancement advancement : advancements.values()) {
            if (advancement.parent() != null) {
                childMap.computeIfAbsent(advancement.parent(), ignored -> new ArrayList<>()).add(advancement);
            }
        }
        Map<ResourceLocation, List<Advancement>> frozenChildren = new LinkedHashMap<>();
        childMap.forEach((key, value) -> frozenChildren.put(key, List.copyOf(value)));
        this.children = Collections.unmodifiableMap(frozenChildren);
    }

    /**
     * 从 TSV 资源加载进度定义。格式（制表符分隔，忽略空行与 {@code #} 注释）：
     * {@code id parent trigger target requiredCount icon frame hidden rewardItem rewardCount experience title description}。
     * 同一 id 可分行声明多个条件；显示/奖励列仅在首行读取并保持后续行一致。
     */
    public static AdvancementManager loadFromResource(
            ResourceManager resources, RegistryAccess registries, ResourceLocation location) {
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(registries, "registries");
        Objects.requireNonNull(location, "location");
        String text = resources.readUtf8(location);
        List<Advancement> parsed = parseTsv(text, location);
        return new AdvancementManager(registries, parsed);
    }

    /**
     * 加载进度定义并省略引用了未加载内容（缺少目标模块/物品/生物群系等）的条目；语法错误仍严格拒绝。
     * 用于可选内容模块未安装时的运行时启动。
     */
    public static AdvancementManager loadAvailableFromResource(
            ResourceManager resources, RegistryAccess registries, ResourceLocation location) {
        Objects.requireNonNull(resources, "resources");
        Objects.requireNonNull(registries, "registries");
        Objects.requireNonNull(location, "location");
        List<Advancement> parsed = parseTsv(resources.readUtf8(location), location);
        Map<ResourceLocation, Advancement> retained = new LinkedHashMap<>();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Advancement advancement : parsed) {
                if (retained.containsKey(advancement.id())) {
                    continue;
                }
                if (advancement.parent() != null && !retained.containsKey(advancement.parent())) {
                    continue;
                }
                if (!available(registries, advancement)) {
                    continue;
                }
                retained.put(advancement.id(), advancement);
                changed = true;
            }
        }
        return new AdvancementManager(registries, retained.values());
    }

    private static boolean available(RegistryAccess registries, Advancement advancement) {
        Registry<Item> items = registries.registry(Registries.ITEM);
        if (items.get(advancement.icon()).isEmpty()) {
            return false;
        }
        for (Advancement.Reward reward : advancement.rewards()) {
            if (items.get(reward.item()).isEmpty()) {
                return false;
            }
        }
        for (Advancement.Criterion criterion : advancement.criteria()) {
            if (criterion.target() != null && !targetRegistryPresent(registries, criterion)) {
                return false;
            }
        }
        return true;
    }

    public static List<Advancement> parseTsv(String text, ResourceLocation source) {
        Map<ResourceLocation, Advancement.Builder> builders = new LinkedHashMap<>();
        Map<ResourceLocation, String> signatures = new LinkedHashMap<>();
        Map<ResourceLocation, Integer> criterionCounts = new LinkedHashMap<>();
        String[] lines = text.split("\\r?\\n");
        for (int lineIndex = 0; lineIndex < lines.length; lineIndex++) {
            String line = lines[lineIndex];
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] columns = line.split("\\t", -1);
            if (columns.length != 13) {
                throw new IllegalArgumentException(
                        "Invalid advancement row " + (lineIndex + 1) + " in " + source + ": expected 13 columns, got "
                                + columns.length);
            }
            ResourceLocation id = ResourceLocation.parse(columns[0].trim());
            String parentText = columns[1].trim();
            ResourceLocation parent = "-".equals(parentText) ? null : ResourceLocation.parse(parentText);
            Advancement.Trigger trigger = Advancement.Trigger.valueOf(columns[2].trim().toUpperCase(java.util.Locale.ROOT));
            String targetText = columns[3].trim();
            ResourceLocation target = "-".equals(targetText) ? null : ResourceLocation.parse(targetText);
            int required = Integer.parseInt(columns[4].trim());
            String iconText = columns[5].trim();
            ResourceLocation icon = "-".equals(iconText) ? null : ResourceLocation.parse(iconText);
            Advancement.Frame frame = Advancement.Frame.valueOf(columns[6].trim().toUpperCase(java.util.Locale.ROOT));
            String hiddenText = columns[7].trim();
            if (!hiddenText.equalsIgnoreCase("true") && !hiddenText.equalsIgnoreCase("false")) {
                throw new IllegalArgumentException(
                        "Invalid hidden flag '" + hiddenText + "' in advancement row " + (lineIndex + 1));
            }
            boolean hidden = Boolean.parseBoolean(hiddenText);
            String rewardItemText = columns[8].trim();
            ResourceLocation rewardItem = "-".equals(rewardItemText) ? null : ResourceLocation.parse(rewardItemText);
            int rewardCount = Integer.parseInt(columns[9].trim());
            int experience = Integer.parseInt(columns[10].trim());
            String title = columns[11].trim();
            String description = columns[12].trim();

            String signature = String.join("\t", parentText, iconText, frame.name(),
                    Boolean.toString(hidden), rewardItemText, Integer.toString(rewardCount),
                    Integer.toString(experience), title, description);
            Advancement.Builder builder = builders.get(id);
            String existingSignature = signatures.get(id);
            if (existingSignature == null) {
                builder = Advancement.builder(id);
                if (parent != null) {
                    builder.parent(parent);
                }
                if (icon != null) {
                    builder.icon(icon);
                }
                builder.frame(frame)
                        .hidden(hidden)
                        .title(title)
                        .description(description)
                        .experience(experience);
                if (rewardItem != null) {
                    builder.reward(rewardItem, rewardCount);
                }
                builders.put(id, builder);
                signatures.put(id, signature);
            } else if (!existingSignature.equals(signature)) {
                throw new IllegalArgumentException(
                        "Advancement '" + id + "' has inconsistent metadata across criteria rows");
            }
            int criterionIndex = criterionCounts.merge(id, 1, Integer::sum);
            builder.criterion("criterion_" + criterionIndex, trigger, target, required);
        }
        List<Advancement> result = new ArrayList<>(builders.size());
        for (Advancement.Builder builder : builders.values()) {
            result.add(builder.build());
        }
        return List.copyOf(result);
    }

    private static Map<ResourceLocation, Advancement> validate(
            RegistryAccess registries, Collection<Advancement> definitions) {
        Map<ResourceLocation, Advancement> byId = new LinkedHashMap<>();
        for (Advancement advancement : definitions) {
            Objects.requireNonNull(advancement, "advancement");
            if (byId.putIfAbsent(advancement.id(), advancement) != null) {
                throw new IllegalArgumentException("Duplicate advancement id '" + advancement.id() + "'");
            }
            Registry<Item> items = registries.registry(Registries.ITEM);
            if (items.get(advancement.icon()).isEmpty()) {
                throw new IllegalArgumentException(
                        "Advancement '" + advancement.id() + "' icon item is not registered: " + advancement.icon());
            }
            for (Advancement.Reward reward : advancement.rewards()) {
                if (items.get(reward.item()).isEmpty()) {
                    throw new IllegalArgumentException(
                            "Advancement '" + advancement.id() + "' reward item is not registered: " + reward.item());
                }
            }
            for (Advancement.Criterion criterion : advancement.criteria()) {
                if (criterion.target() == null) {
                    continue;
                }
                if (criterion.trigger() == Advancement.Trigger.IMPOSSIBLE) {
                    continue;
                }
                if (targetRegistryPresent(registries, criterion)) {
                    continue;
                }
                throw new IllegalArgumentException(
                        "Advancement '" + advancement.id() + "' criterion '" + criterion.name()
                                + "' target is not registered for " + criterion.trigger() + ": " + criterion.target());
            }
        }
        for (Advancement advancement : byId.values()) {
            if (advancement.parent() != null && !byId.containsKey(advancement.parent())) {
                throw new IllegalArgumentException(
                        "Advancement '" + advancement.id() + "' parent is not registered: " + advancement.parent());
            }
        }
        for (Advancement advancement : byId.values()) {
            Set<ResourceLocation> seen = new LinkedHashSet<>();
            Advancement cursor = advancement;
            while (cursor != null) {
                if (!seen.add(cursor.id())) {
                    throw new IllegalArgumentException("Advancement parent cycle involving '" + advancement.id() + "'");
                }
                cursor = cursor.parent() == null ? null : byId.get(cursor.parent());
            }
        }
        List<Advancement> sorted = new ArrayList<>(byId.values());
        sorted.sort(Comparator.comparing(Advancement::id));
        Map<ResourceLocation, Advancement> frozen = new LinkedHashMap<>();
        for (Advancement advancement : sorted) {
            frozen.put(advancement.id(), advancement);
        }
        return Collections.unmodifiableMap(frozen);
    }

    private static boolean targetRegistryPresent(RegistryAccess registries, Advancement.Criterion criterion) {
        boolean present = switch (criterion.trigger()) {
            case INVENTORY_CHANGED, CONSUMED_ITEM, TRADED ->
                    registries.registry(Registries.ITEM).get(criterion.target()).isPresent();
            case CRAFTED -> registries.registry(Registries.RECIPE).get(criterion.target()).isPresent();
            case KILLED_ENTITY -> registries.registry(Registries.ENTITY_TYPE).get(criterion.target()).isPresent();
            case VISITED_BIOME -> registries.registry(Registries.BIOME).get(criterion.target()).isPresent();
            case ENTERED_DIMENSION -> registries.registry(Registries.DIMENSION).get(criterion.target()).isPresent();
            case IMPOSSIBLE -> true;
        };
        return present;
    }

    public Collection<Advancement> advancements() {
        return advancements.values();
    }

    public Optional<Advancement> advancement(ResourceLocation id) {
        return Optional.ofNullable(advancements.get(Objects.requireNonNull(id, "id")));
    }

    public List<Advancement> childrenOf(ResourceLocation id) {
        return children.getOrDefault(id, List.of());
    }

    /**
     * 触发条件事件，累计所有匹配的未完成条件；自动解锁条件满足且父进度已解锁的进度。
     *
     * @return 本次新解锁的进度，按定义顺序排列
     */
    public List<Advancement> trigger(
            PlayerProgress progress, Advancement.Trigger trigger, ResourceLocation target, int amount) {
        Objects.requireNonNull(progress, "progress");
        Objects.requireNonNull(trigger, "trigger");
        if (amount <= 0) {
            return List.of();
        }
        List<Advancement> unlocked = new ArrayList<>();
        List<Advancement> remaining = new ArrayList<>(advancements.values());
        for (Advancement advancement : remaining) {
            if (advancement.criteria().stream().anyMatch(c -> c.trigger() == trigger
                    && (c.target() == null || c.target().equals(target)))) {
                // 仅在没有父阻塞时记录条件；有父进度时也记录计数，待父完成后由级联解锁。
                for (Advancement.Criterion criterion : advancement.criteria()) {
                    if (criterion.trigger() == trigger && (criterion.target() == null || criterion.target().equals(target))) {
                        int current = progress.criterionCount(advancement.id(), criterion.name());
                        if (current < criterion.requiredCount()) {
                            long next = Math.min((long) criterion.requiredCount(), (long) current + amount);
                            progress.setCriterionCount(advancement.id(), criterion.name(), (int) next);
                        }
                    }
                }
            }
        }
        boolean changed;
        do {
            changed = false;
            for (Advancement advancement : advancements.values()) {
                if (progress.isCompleted(advancement.id())) {
                    continue;
                }
                if (!criteriaMet(progress, advancement)) {
                    continue;
                }
                if (advancement.parent() != null && !progress.isCompleted(advancement.parent())) {
                    continue;
                }
                progress.markCompleted(advancement.id());
                unlocked.add(advancement);
                changed = true;
            }
        } while (changed);
        return List.copyOf(unlocked);
    }

    /** 命令/测试用途：直接完成一个进度（忽略未满足条件的计数，将全部条件补满）。 */
    public List<Advancement> grant(PlayerProgress progress, ResourceLocation id) {
        Objects.requireNonNull(progress, "progress");
        Advancement advancement = advancements.get(Objects.requireNonNull(id, "id"));
        if (advancement == null) {
            throw new IllegalArgumentException("Unknown advancement: " + id);
        }
        List<Advancement> unlocked = new ArrayList<>();
        if (progress.isCompleted(id)) {
            return unlocked;
        }
        fillCriteria(progress, advancement);
        progress.markCompleted(id);
        unlocked.add(advancement);
        cascadeCompleted(progress, unlocked);
        return List.copyOf(unlocked);
    }

    private void cascadeCompleted(PlayerProgress progress, List<Advancement> unlocked) {
        boolean changed;
        do {
            changed = false;
            for (Advancement child : advancements.values()) {
                if (progress.isCompleted(child.id()) || child.parent() == null
                        || !progress.isCompleted(child.parent())) {
                    continue;
                }
                if (criteriaMet(progress, child)) {
                    progress.markCompleted(child.id());
                    unlocked.add(child);
                    changed = true;
                }
            }
        } while (changed);
    }

    private static void fillCriteria(PlayerProgress progress, Advancement advancement) {
        for (Advancement.Criterion criterion : advancement.criteria()) {
            progress.setCriterionCount(advancement.id(), criterion.name(), criterion.requiredCount());
        }
    }

    /** 撤销一个进度：删除其完成记录与条件计数（不自动撤销子进度）。 */
    public boolean revoke(PlayerProgress progress, ResourceLocation id) {
        Objects.requireNonNull(progress, "progress");
        Advancement advancement = advancements.get(Objects.requireNonNull(id, "id"));
        if (advancement == null) {
            throw new IllegalArgumentException("Unknown advancement: " + id);
        }
        if (!progress.isCompleted(id)) {
            return false;
        }
        progress.clearAdvancement(id);
        return true;
    }

    private static boolean criteriaMet(PlayerProgress progress, Advancement advancement) {
        for (Advancement.Criterion criterion : advancement.criteria()) {
            if (progress.criterionCount(advancement.id(), criterion.name()) < criterion.requiredCount()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 严格校验并恢复玩家进度快照；未知进度/条件、越界计数或不一致的解锁集合会被拒绝。
     */
    public void restore(PlayerProgress progress, PlayerProgress.Snapshot snapshot) {
        Objects.requireNonNull(progress, "progress");
        Objects.requireNonNull(snapshot, "snapshot");
        PlayerProgress candidate = new PlayerProgress();
        candidate.load(snapshot);
        for (ResourceLocation completedId : candidate.completed()) {
            if (!advancements.containsKey(completedId)) {
                throw new IllegalArgumentException("Progress references unknown advancement: " + completedId);
            }
        }
        for (Map.Entry<ResourceLocation, LinkedHashMap<String, Integer>> entry
                : candidate.criteriaForWrite().entrySet()) {
            Advancement advancement = advancements.get(entry.getKey());
            if (advancement == null) {
                throw new IllegalArgumentException("Progress references unknown advancement: " + entry.getKey());
            }
            for (Map.Entry<String, Integer> criterionEntry : entry.getValue().entrySet()) {
                Advancement.Criterion criterion = advancement.criteria().stream()
                        .filter(c -> c.name().equals(criterionEntry.getKey()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Progress references unknown criterion '" + criterionEntry.getKey()
                                        + "' in advancement " + advancement.id()));
                if (criterionEntry.getValue() > criterion.requiredCount()) {
                    throw new IllegalArgumentException(
                            "Progress criterion count exceeds required count for " + advancement.id()
                                    + "/" + criterion.name());
                }
            }
        }
        for (ResourceLocation completedId : candidate.completed()) {
            Advancement advancement = advancements.get(completedId);
            if (!criteriaMet(candidate, advancement)) {
                throw new IllegalArgumentException(
                        "Progress marks advancement completed without satisfying criteria: " + completedId);
            }
        }
        progress.load(snapshot);
    }

    /** 生成奖励物品堆列表（物品查找失败时抛出异常；定义期已经校验）。 */
    public List<dev.modvoxel.api.content.ItemStack> rewardStacks(
            Advancement advancement, RegistryAccess registries) {
        Registry<Item> items = registries.registry(Registries.ITEM);
        List<dev.modvoxel.api.content.ItemStack> stacks = new ArrayList<>();
        for (Advancement.Reward reward : advancement.rewards()) {
            Item item = items.get(reward.item()).orElseThrow(
                    () -> new IllegalStateException("Missing reward item: " + reward.item()));
            int remaining = reward.count();
            while (remaining > 0) {
                int chunk = Math.min(remaining, item.settings().maxStackSize());
                stacks.add(dev.modvoxel.api.content.ItemStack.of(item, chunk));
                remaining -= chunk;
            }
        }
        return stacks;
    }
}
