package dev.modvoxel.client.ui;

import java.util.List;

/**
 * 显示一个加载的模组的元数据，该元数据源自其描述符。
 *
 * @param id 模组标识符
 * @param name 人类可读的名称
 * @param version 版本字符串
 * @param description 描述文字
 * @param dependencies 所需的依赖 ID/约束；当没有时为空
 * @param state 运行时状态总结（这里的加载器是不可变的，所以是只读的）
 */
public record ModInfo(
        String id,
        String name,
        String version,
        String description,
        List<String> dependencies,
        String state) {

    public ModInfo(String id, String name, String version, String description) {
        this(id, name, version, description, List.of(), "Loaded");
    }

    public ModInfo {
        id = id == null ? "" : id;
        name = name == null || name.isBlank() ? id : name;
        version = version == null ? "" : version;
        description = description == null ? "" : description;
        dependencies = dependencies == null ? List.of() : List.copyOf(dependencies);
        state = state == null ? "" : state;
    }
}
