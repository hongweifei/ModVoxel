package dev.modvoxel.api.mod;

import dev.modvoxel.api.event.EventBus;
import dev.modvoxel.api.log.ModLog;
import dev.modvoxel.api.registry.RegistryAccess;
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
     * 客户端声音注册表用于注册 PCM 资产或程序生成器并覆盖内置声音。运行时与所有模组及其客户端音频引擎共享一个注册表；无头/服务端-仅上下文返回分离的注册表。
     */
    default SoundRegistry sounds() {
        return SoundRegistry.create();
    }
}
