package dev.modvoxel.loader;

import java.util.List;

/**
 * 发现候选模组来源的策略。Discovery 读取描述符但不解析依赖关系或初始化代码。
 */
@FunctionalInterface
public interface ModLocator {

    /**
     * 按确定顺序返回发现的源。解析和 I/O 失败必须抛出 {@link ModLoadException} 或子类型。
     */
    List<ModSource> discover();
}
