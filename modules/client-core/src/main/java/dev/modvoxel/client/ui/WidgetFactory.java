package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 模组的注册表 - 提供由命名空间类型 id 键控的自定义控件。创建者构建普通框架 {@link UiNode}，因此自定义控件继承布局、焦点、工具提示、可访问性和主题。排序是确定性的（按规范 ID 排序）。
 */
public final class WidgetFactory {

    /** 为注册的类型 id 构建控件节点。 */
    @FunctionalInterface
    public interface Creator {
        UiNode create(String id, String label);
    }

    private final Map<ResourceLocation, Creator> creators = new TreeMap<>(ResourceLocation::compareText);

    public void register(ResourceLocation typeId, Creator creator) {
        Objects.requireNonNull(typeId, "typeId");
        Objects.requireNonNull(creator, "creator");
        UiRegistry.requireModNamespace(typeId);
        if (creators.containsKey(typeId)) {
            throw new IllegalStateException("Widget type already registered: " + typeId);
        }
        creators.put(typeId, creator);
    }

    public boolean supports(ResourceLocation typeId) {
        return typeId != null && creators.containsKey(typeId);
    }

    public UiNode create(ResourceLocation typeId, String id, String label) {
        Objects.requireNonNull(typeId, "typeId");
        Creator creator = creators.get(typeId);
        if (creator == null) {
            throw new IllegalArgumentException("Unknown widget type: " + typeId);
        }
        UiNode node = Objects.requireNonNull(creator.create(Objects.requireNonNull(id, "id"),
                label == null ? "" : label), "creator returned null widget");
        return node;
    }

    /** 按确定顺序注册类型 ID。 */
    public List<ResourceLocation> types() {
        return Collections.unmodifiableList(new ArrayList<>(creators.keySet()));
    }

    public int size() {
        return creators.size();
    }
}
