package dev.modvoxel.api.mod;

import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.log.ModLog;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.resource.ResourceManager;
import dev.modvoxel.api.sound.SoundRegistry;
import dev.modvoxel.api.version.SemanticVersion;

/**
 * 在初始化期间暴露给模组的功能。
 *
 * <p>初始化后，注册表访问仍然有效，但一旦加载程序冻结注册表集，就变为只读。事件总线和记录器在运行时的使用寿命内保持可用。</p>
 */
public interface ModContext {

    /** 正在初始化的模组的标识符。 */
    String modId();

    /** 正在初始化的模组的版本。 */
    SemanticVersion modVersion();

    /** 为此运行时共享注册表访问权限。 */
    RegistryAccess registries();

    /** 为此运行时共享事件巴士。 */
    EventBus events();

    /** 平台中立记录器由此命名模组 （{@code modvoxel.mod.<id>}）。 */
    ModLog logger();

    /**
     * 为此运行时共享的只读资源管理器。
     *
     * <p>聚合核心命名空间 {@code modvoxel} 与已加载模组的资源来源；模组通过自己的命名空间读取
     * 自身随包资源，也按统一规则读取公共资源。来源顺序与覆盖规则由加载器固定，缺失或损坏资源
     * 以 {@link dev.modvoxel.api.resource.ResourceException} 快速失败。</p>
     */
    ResourceManager resources();

    /**
     * 客户端声音注册表用于注册 PCM 资产或程序生成器并覆盖内置声音。运行时与所有模组及其客户端音频引擎共享一个注册表；无头/服务端-仅上下文返回分离的注册表。
     */
    default SoundRegistry sounds() {
        return SoundRegistry.create();
    }
}
