package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@link UiRegistry} 的界面桌子上的焦点立面。它共享注册表的存储、验证、命名空间规则和确定性排序；当模组想要注册或打开界面而不依赖于 {@link UiRegistry} 的其余部分时使用它。从 {@link UiRegistry#screenRegistry()} 获取实例。
 */
public final class ScreenRegistry {

    private final UiRegistry owner;

    ScreenRegistry(UiRegistry owner) {
        this.owner = Objects.requireNonNull(owner, "owner");
    }

    /** 注册界面工厂；重复的 ID 和保留的命名空间将被拒绝。 */
    public void register(ResourceLocation id, String titleKey, boolean modal, UiRegistry.ScreenFactory factory) {
        owner.registerScreen(id, titleKey, modal, factory);
    }

    /** 创建一个已注册的界面并根据注册验证其 id/modal 标志。 */
    public Optional<UiScreen> create(ResourceLocation id, UiHost host) {
        return owner.createScreen(id, host);
    }

    /** 创建并推送已注册的界面；当 id 未知时返回 false。 */
    public boolean open(ResourceLocation id, UiHost host) {
        return owner.openScreen(id, host);
    }

    /** 以确定性规范 ID 顺序注册界面描述符。 */
    public List<UiRegistry.ScreenDescriptor> descriptors() {
        return owner.screens();
    }

    public boolean contains(ResourceLocation id) {
        return owner.hasScreen(id);
    }
}
