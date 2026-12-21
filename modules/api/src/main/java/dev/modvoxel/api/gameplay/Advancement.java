package dev.modvoxel.api.gameplay;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 不可变的进度（Advancement）定义：父进度、全部条件、显示信息、奖励与隐藏标记。
 *
 * <p>条件默认采用“全部满足”语义；每个条件声明自己的触发器与可选目标注册表 id。
 * 定义本身只描述数据，条件满足判定和进度持久化由引擎运行时负责。</p>
 */
public final class Advancement {

    public enum Frame {
        TASK,
        GOAL,
        CHALLENGE
    }

    public enum Trigger {
        INVENTORY_CHANGED,
        CRAFTED,
        KILLED_ENTITY,
        CONSUMED_ITEM,
        VISITED_BIOME,
        ENTERED_DIMENSION,
        TRADED,
        IMPOSSIBLE
    }

    /**
     * 单个条件。
     *
     * @param name 条件名称（同一进度内唯一）
     * @param trigger 触发器类别
     * @param target 可选的注册表资源 id；{@code null} 表示任意目标
     * @param requiredCount 需要累计的次数，至少为 1
     */
    public record Criterion(String name, Trigger trigger, ResourceLocation target, int requiredCount) {
        public Criterion {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(trigger, "trigger");
            if (name.isBlank()) {
                throw new IllegalArgumentException("Advancement criterion name must not be blank");
            }
            if (requiredCount < 1) {
                throw new IllegalArgumentException(
                        "Advancement criterion requiredCount must be positive, got " + requiredCount);
            }
        }
    }

    public record Reward(ResourceLocation item, int count) {
        public Reward {
            Objects.requireNonNull(item, "item");
            if (count < 1 || count > 99) {
                throw new IllegalArgumentException("Advancement reward count must be in [1, 99], got " + count);
            }
        }
    }

    private final ResourceLocation id;
    private final ResourceLocation parent;
    private final List<Criterion> criteria;
    private final String title;
    private final String description;
    private final ResourceLocation icon;
    private final Frame frame;
    private final boolean hidden;
    private final List<Reward> rewards;
    private final int experience;

    private Advancement(Builder builder) {
        this.id = builder.id;
        this.parent = builder.parent;
        this.criteria = List.copyOf(builder.criteria);
        this.title = builder.title;
        this.description = builder.description;
        this.icon = builder.icon;
        this.frame = builder.frame;
        this.hidden = builder.hidden;
        this.rewards = List.copyOf(builder.rewards);
        this.experience = builder.experience;
    }

    public static Builder builder(ResourceLocation id) {
        return new Builder(id);
    }

    public ResourceLocation id() {
        return id;
    }

    /** 父进度；根进度为 {@code null}。 */
    public ResourceLocation parent() {
        return parent;
    }

    public List<Criterion> criteria() {
        return criteria;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    public ResourceLocation icon() {
        return icon;
    }

    public Frame frame() {
        return frame;
    }

    public boolean hidden() {
        return hidden;
    }

    public List<Reward> rewards() {
        return rewards;
    }

    public int experience() {
        return experience;
    }

    public static final class Builder {
        private final ResourceLocation id;
        private ResourceLocation parent;
        private final List<Criterion> criteria = new ArrayList<>();
        private String title = "";
        private String description = "";
        private ResourceLocation icon;
        private Frame frame = Frame.TASK;
        private boolean hidden;
        private final List<Reward> rewards = new ArrayList<>();
        private int experience;

        private Builder(ResourceLocation id) {
            this.id = Objects.requireNonNull(id, "id");
        }

        public Builder parent(ResourceLocation parent) {
            this.parent = parent;
            return this;
        }

        public Builder criterion(String name, Trigger trigger, ResourceLocation target, int requiredCount) {
            criteria.add(new Criterion(name, trigger, target, requiredCount));
            return this;
        }

        public Builder criterion(String name, Trigger trigger) {
            return criterion(name, trigger, null, 1);
        }

        public Builder title(String title) {
            this.title = Objects.requireNonNull(title, "title");
            return this;
        }

        public Builder description(String description) {
            this.description = Objects.requireNonNull(description, "description");
            return this;
        }

        public Builder icon(ResourceLocation icon) {
            this.icon = Objects.requireNonNull(icon, "icon");
            return this;
        }

        public Builder frame(Frame frame) {
            this.frame = Objects.requireNonNull(frame, "frame");
            return this;
        }

        public Builder hidden(boolean hidden) {
            this.hidden = hidden;
            return this;
        }

        public Builder reward(ResourceLocation item, int count) {
            rewards.add(new Reward(item, count));
            return this;
        }

        public Builder experience(int experience) {
            if (experience < 0) {
                throw new IllegalArgumentException("Advancement experience must not be negative");
            }
            this.experience = experience;
            return this;
        }

        public Advancement build() {
            if (criteria.isEmpty()) {
                throw new IllegalStateException("Advancement '" + id + "' requires at least one criterion");
            }
            if (icon == null) {
                throw new IllegalStateException("Advancement '" + id + "' requires an icon item id");
            }
            if (parent != null && parent.equals(id)) {
                throw new IllegalArgumentException("Advancement '" + id + "' cannot be its own parent");
            }
            java.util.Set<String> names = new java.util.HashSet<>();
            for (Criterion criterion : criteria) {
                if (!names.add(criterion.name())) {
                    throw new IllegalArgumentException(
                            "Duplicate advancement criterion '" + criterion.name() + "' in " + id);
                }
            }
            return new Advancement(this);
        }
    }
}
